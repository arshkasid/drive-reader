package app.drivereader.reader

import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationCompat
import app.drivereader.R

/** Turns a StatusBarNotification into the framework free [IncomingNotification]. */
object NotificationExtractor {

    private const val TAG = "DriveReaderExtract"

    fun extract(sbn: StatusBarNotification): IncomingNotification {
        val n = sbn.notification
        val extras = n?.extras
        val flags = n?.flags ?: 0

        var title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
        var text: String? = null
        var messageTime: Long? = null

        if (n != null) {
            try {
                val style = NotificationCompat.MessagingStyle
                    .extractMessagingStyleFromNotification(n)
                val messages = style?.messages.orEmpty()
                val userName = style?.user?.name?.toString()
                // Prefer the newest message from someone else: a null person, or the device
                // user, means the message was sent by the user (for example an inline reply).
                val newest = messages.lastOrNull { msg ->
                    val sender = msg.person?.name?.toString()
                    sender != null && sender != userName
                } ?: messages.lastOrNull()
                val messageText = newest?.text?.toString()?.trim()
                if (!messageText.isNullOrEmpty()) {
                    text = messageText
                    messageTime = newest.timestamp.takeIf { it > 0L }
                    if (title.isNullOrBlank()) {
                        title = newest.person?.name?.toString()
                            ?: style?.conversationTitle?.toString()
                    }
                }
            } catch (e: RuntimeException) {
                // Malformed extras from another app must never crash the listener.
                Log.w(TAG, "Could not read MessagingStyle from ${sbn.packageName}", e)
            }
        }

        if (text.isNullOrEmpty()) {
            text = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
        }

        val ongoing = sbn.isOngoing ||
            (flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
            (flags and Notification.FLAG_FOREGROUND_SERVICE) != 0

        return IncomingNotification(
            key = sbn.key,
            packageName = sbn.packageName,
            title = title?.takeIf { it.isNotEmpty() },
            text = text?.takeIf { it.isNotEmpty() },
            isOngoing = ongoing,
            isGroupSummary = (flags and Notification.FLAG_GROUP_SUMMARY) != 0,
            messageTime = messageTime,
        )
    }

    /** User visible app name, or null if the package cannot be resolved. */
    fun appLabel(context: Context, packageName: String): String? = try {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getApplicationInfo(packageName, 0)
        }
        pm.getApplicationLabel(info).toString().trim().takeIf { it.isNotEmpty() }
    } catch (e: PackageManager.NameNotFoundException) {
        null
    } catch (e: RuntimeException) {
        null
    }
}

/** Loads the localized spoken templates from values/strings_reader.xml. */
object ReaderPhrasesLoader {
    fun load(context: Context): Phrases {
        val r = context.resources
        return Phrases(
            appFallback = r.getString(R.string.reader_app_fallback),
            announce = r.getString(R.string.reader_announce),
            verificationCode = r.getString(R.string.reader_verification_code),
            codeSnippet = r.getString(R.string.reader_code_snippet),
            codeSnippetNoTitle = r.getString(R.string.reader_code_snippet_no_title),
            says = r.getString(R.string.reader_says),
            saysNoTitle = r.getString(R.string.reader_says_no_title),
            titleOnly = r.getString(R.string.reader_title_only),
            link = r.getString(R.string.reader_link),
            more = r.getString(R.string.reader_more),
        )
    }
}
