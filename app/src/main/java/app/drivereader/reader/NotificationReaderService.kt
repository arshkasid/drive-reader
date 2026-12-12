package app.drivereader.reader

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import app.drivereader.core.DrivingState
import app.drivereader.core.Settings
import app.drivereader.core.SpeechBus
import app.drivereader.core.SpeechHandler
import app.drivereader.core.Surfaces
import app.drivereader.driving.DrivingModeController
import app.drivereader.driving.DrivingNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Reads incoming notifications aloud while driving mode is on.
 *
 * Decisions are made by the pure [ReaderDecider] / [NotificationFilter]; this class only
 * extracts data from the framework, reads settings and talks to [Speaker].
 * The text to speech engine is created lazily on the first utterance and released again
 * when driving mode turns off, so the service costs nothing while not driving.
 */
class NotificationReaderService : NotificationListenerService(), SpeechHandler {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val speakerLock = Any()
    private var speaker: Speaker? = null
    private lateinit var decider: ReaderDecider
    private lateinit var phrases: Phrases

    override fun onCreate() {
        super.onCreate()
        decider = ReaderDecider(ownPackage = packageName)
        phrases = ReaderPhrasesLoader.load(this)
        SpeechBus.handler = this

        // Stop talking as soon as driving mode is turned off or paused, from any surface.
        scope.launch {
            DrivingState.snapshot
                .map { it.on to (it.pausedUntil > System.currentTimeMillis()) }
                .distinctUntilChanged()
                .collect { (on, paused) ->
                    if (!on) {
                        releaseSpeaker()
                        // Next drive starts fresh: no stale dedupe or announce cooldowns.
                        decider.reset()
                    } else if (paused) {
                        stop()
                    }
                }
        }
    }

    override fun onDestroy() {
        if (SpeechBus.handler === this) SpeechBus.handler = null
        scope.cancel()
        releaseSpeaker()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        try {
            handlePosted(sbn)
        } catch (e: RuntimeException) {
            // Never let one odd notification take the listener down.
            Log.w(TAG, "Failed to handle notification from ${sbn.packageName}", e)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        // Messaging apps reuse one key per conversation: once dismissed, the next message with
        // the same text (for example "Ok") must be read again.
        sbn?.key?.let { decider.forget(it) }
    }

    private fun handlePosted(sbn: StatusBarNotification) {
        val ctx = this
        val now = System.currentTimeMillis()
        val listening = NotificationFilter.isListening(
            on = DrivingState.isOn(ctx),
            pausedUntil = DrivingState.pausedUntil(ctx),
            now = now,
            onlyWithHeadphones = Settings.onlyWithHeadphones(ctx),
            headphonesConnected = { HeadphoneCheck.isHeadphoneConnected(ctx) },
        )
        if (!listening) return

        val info = NotificationExtractor.extract(sbn)
        val config = ReaderConfig(
            mode = Settings.mode(ctx, info.packageName),
            maxChars = Settings.maxLength(ctx).chars,
            codeHandling = Settings.codeHandling(ctx),
            hideCodes = Settings.hideCodes(ctx),
        )
        val decision = decider.decide(info, config, now, phrases) {
            NotificationExtractor.appLabel(ctx, info.packageName)
        }
        if (decision is Decision.Speak) {
            say(decision.text)
            clearExpiredPause(now)
            remember(decision.text)
        }
    }

    // SpeechHandler

    override fun stop() {
        synchronized(speakerLock) { speaker }?.stop()
    }

    override fun repeatLast() {
        val last = DrivingState.lastSpoken(this)
        if (!last.isNullOrBlank()) say(last)
    }

    /** Interrupts whatever is being read and says [text] right away. Not stored as last spoken. */
    override fun speakNow(text: String) {
        if (text.isBlank()) return
        stop()
        say(text)
    }

    // Internals

    private fun say(text: String) {
        val s = obtainSpeaker()
        s.setRate(Settings.speechRate(this))
        s.speak(text)
    }

    /**
     * The inexact auto-resume alarm can run late in Doze, while reading already resumed by the
     * clock. End the expired pause now so the notification, widgets and tile stop showing it.
     */
    private fun clearExpiredPause(now: Long) {
        val pausedUntil = DrivingState.pausedUntil(this)
        if (pausedUntil != 0L && pausedUntil <= now && DrivingState.isOn(this)) {
            DrivingModeController.resume(this)
        }
    }

    private fun remember(text: String) {
        DrivingState.setLastSpoken(this, text)
        // The ongoing driving notification shows the last message read.
        if (DrivingState.isOn(this)) DrivingNotification.show(this)
        Surfaces.refreshAll(this)
    }

    private fun obtainSpeaker(): Speaker = synchronized(speakerLock) {
        speaker ?: Speaker(this).also { speaker = it }
    }

    private fun releaseSpeaker() {
        val s = synchronized(speakerLock) {
            speaker.also { speaker = null }
        }
        s?.shutdown()
    }

    private companion object {
        const val TAG = "DriveReaderService"
    }
}
