package app.drivereader.reader

import app.drivereader.core.CodeHandling
import app.drivereader.core.ReadMode

/**
 * Framework free description of one posted notification.
 * Built from a StatusBarNotification by [NotificationExtractor] in the service.
 */
data class IncomingNotification(
    /** StatusBarNotification.key, stable across updates of the same notification. */
    val key: String,
    val packageName: String,
    val title: String?,
    /** Newest MessagingStyle message, else big text, else text. */
    val text: String?,
    val isOngoing: Boolean = false,
    val isGroupSummary: Boolean = false,
    /**
     * Timestamp of the MessagingStyle message [text] came from, or null. Part of the dedupe key,
     * so a new message with the same text as the previous one ("Ok") is still read.
     */
    val messageTime: Long? = null,
)

/** The user settings that influence what is said for one notification. */
data class ReaderConfig(
    val mode: ReadMode,
    val maxChars: Int,
    val codeHandling: CodeHandling,
    val hideCodes: Boolean,
)

/**
 * Spoken templates (positional String.format arguments). English defaults match
 * values/strings_reader.xml; the service loads the localized ones with [ReaderPhrasesLoader].
 */
data class Phrases(
    val appFallback: String = "an app",
    /** %1$s = app. */
    val announce: String = "Notification from %1\$s",
    /** %1$s = app. */
    val verificationCode: String = "%1\$s sent a verification code",
    /** %1$s = app, %2$s = title. */
    val codeSnippet: String = "%1\$s. %2\$s sent a code snippet",
    /** %1$s = app. */
    val codeSnippetNoTitle: String = "%1\$s sent a code snippet",
    /** %1$s = app, %2$s = title, %3$s = message. */
    val says: String = "%1\$s. %2\$s says: %3\$s",
    /** %1$s = app, %2$s = message. */
    val saysNoTitle: String = "%1\$s says: %2\$s",
    /** %1$s = app, %2$s = title. Used when there is a title but no message text. */
    val titleOnly: String = "%1\$s. %2\$s",
    /** Spoken in place of a URL. */
    val link: String = SpeechText.DEFAULT_LINK_WORD,
    /** Spoken after a shortened message, after " ... ". */
    val more: String = SpeechText.DEFAULT_MORE_WORDS,
) {
    companion object {
        val ENGLISH = Phrases()
    }
}

/** Why a notification was not spoken. */
enum class SkipReason {
    OWN_PACKAGE,
    ONGOING,
    GROUP_SUMMARY,
    EMPTY,
    MUTED,
    ANNOUNCE_COOLDOWN,
    DUPLICATE,
}

sealed interface Decision {
    data class Speak(val text: String) : Decision
    data class Skip(val reason: SkipReason) : Decision
}

/** Stateless checks. */
object NotificationFilter {

    /** Minimum time between two "Notification from X" announcements for the same app. */
    const val ANNOUNCE_COOLDOWN_MS: Long = 60_000L

    /**
     * Whether the reader should consider notifications at all right now.
     * [headphonesConnected] is only evaluated when [onlyWithHeadphones] is set.
     */
    fun isListening(
        on: Boolean,
        pausedUntil: Long,
        now: Long,
        onlyWithHeadphones: Boolean,
        headphonesConnected: () -> Boolean,
    ): Boolean {
        if (!on) return false
        if (pausedUntil > now) return false
        if (onlyWithHeadphones && !headphonesConnected()) return false
        return true
    }

    /** Reasons to skip that do not depend on the app's read mode, or null to continue. */
    fun basicSkipReason(n: IncomingNotification, ownPackage: String): SkipReason? = when {
        n.packageName == ownPackage -> SkipReason.OWN_PACKAGE
        n.isOngoing -> SkipReason.ONGOING
        n.isGroupSummary -> SkipReason.GROUP_SUMMARY
        n.title.isNullOrBlank() && n.text.isNullOrBlank() -> SkipReason.EMPTY
        else -> null
    }

    /**
     * Builds the sentence for a FULL mode notification. [title] and [body] are the raw
     * values; [appLabel] is already resolved (never blank).
     */
    fun fullText(
        appLabel: String,
        title: String?,
        body: String?,
        config: ReaderConfig,
        phrases: Phrases = Phrases.ENGLISH,
    ): String {
        val cleanTitle = title?.let { SpeechText.clean(it, phrases.link) }
            ?.takeIf { it.isNotEmpty() && !it.equals(appLabel, ignoreCase = true) }
        val rawBody = body?.takeIf { it.isNotBlank() }

        if (rawBody == null) {
            // Only a title: say it, or just announce if the title was the app name.
            return if (cleanTitle == null) phrases.announce.format(appLabel)
            else phrases.titleOnly.format(appLabel, cleanTitle)
        }

        if (config.hideCodes) {
            val combined = listOfNotNull(title, rawBody).joinToString(" ")
            if (SpeechText.isVerificationCode(combined)) {
                return phrases.verificationCode.format(appLabel)
            }
        }

        if (config.codeHandling == CodeHandling.SAY_SNIPPET && SpeechText.looksLikeCode(rawBody)) {
            return if (cleanTitle == null) phrases.codeSnippetNoTitle.format(appLabel)
            else phrases.codeSnippet.format(appLabel, cleanTitle)
        }

        val message = SpeechText.shorten(
            SpeechText.clean(rawBody, phrases.link),
            config.maxChars,
            phrases.more,
        )
        return if (cleanTitle == null) phrases.saysNoTitle.format(appLabel, message)
        else phrases.says.format(appLabel, cleanTitle, message)
    }
}

/**
 * Stateful part of the decision: the per app announce cooldown and the per key dedupe.
 * Thread safe. A [Decision.Speak] result records state immediately, so callers are expected
 * to actually speak it.
 */
class ReaderDecider(
    private val ownPackage: String,
    private val announceCooldownMs: Long = NotificationFilter.ANNOUNCE_COOLDOWN_MS,
    private val maxTrackedKeys: Int = 200,
) {
    private val lastAnnounceAt = HashMap<String, Long>()

    private val spokenByKey = object : LinkedHashMap<String, String>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
            size > maxTrackedKeys
    }

    /**
     * Decides what (if anything) to say for [n]. [appLabel] is only called when a sentence is
     * built; null or blank falls back to [Phrases.appFallback].
     */
    @Synchronized
    fun decide(
        n: IncomingNotification,
        config: ReaderConfig,
        now: Long,
        phrases: Phrases = Phrases.ENGLISH,
        appLabel: () -> String?,
    ): Decision {
        NotificationFilter.basicSkipReason(n, ownPackage)?.let { return Decision.Skip(it) }

        return when (config.mode) {
            ReadMode.SILENT -> Decision.Skip(SkipReason.MUTED)

            ReadMode.ANNOUNCE -> {
                val last = lastAnnounceAt[n.packageName]
                if (last != null && now - last in 0 until announceCooldownMs) {
                    Decision.Skip(SkipReason.ANNOUNCE_COOLDOWN)
                } else {
                    lastAnnounceAt[n.packageName] = now
                    Decision.Speak(phrases.announce.format(label(appLabel, phrases)))
                }
            }

            ReadMode.FULL -> {
                val raw = n.text?.takeIf { it.isNotBlank() } ?: n.title.orEmpty()
                val content = if (n.messageTime != null) "${n.messageTime}|$raw" else raw
                if (spokenByKey[n.key] == content) {
                    Decision.Skip(SkipReason.DUPLICATE)
                } else {
                    val text = NotificationFilter.fullText(
                        appLabel = label(appLabel, phrases),
                        title = n.title,
                        body = n.text,
                        config = config,
                        phrases = phrases,
                    )
                    spokenByKey[n.key] = content
                    Decision.Speak(text)
                }
            }
        }
    }

    /** Forgets what was spoken for [key], for example when that notification was dismissed. */
    @Synchronized
    fun forget(key: String) {
        spokenByKey.remove(key)
    }

    /** Forgets everything (for example when driving mode is turned off). */
    @Synchronized
    fun reset() {
        lastAnnounceAt.clear()
        spokenByKey.clear()
    }

    private fun label(appLabel: () -> String?, phrases: Phrases): String =
        appLabel()?.let { SpeechText.clean(it) }?.takeIf { it.isNotEmpty() } ?: phrases.appFallback
}
