package app.drivereader.reader

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.os.HandlerCompat
import app.drivereader.core.Settings

/**
 * Text to speech wrapper used by the reader service and by the UI ("Test voice").
 *
 * - Speech uses navigation guidance audio attributes, so it plays like turn by turn directions
 *   (through the car or earbuds, ducking music).
 * - Audio focus (AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK) is requested before each utterance and
 *   abandoned when the queue runs empty or on [stop].
 * - Text passed before the engine is ready is queued and spoken once init completes.
 * - A watchdog releases audio focus if the engine never reports an utterance as finished (for
 *   example when the engine process dies mid sentence), and a failed speak() restarts the engine.
 *
 * Safe to call from any thread. Call [shutdown] when done.
 */
class Speaker(
    context: Context,
    /** Called (on the thread of the engine callback) when no text to speech engine could be started. */
    private val onUnavailable: (() -> Unit)? = null,
) {

    private val appContext: Context = context.applicationContext
    private val audioManager: AudioManager? = appContext.getSystemService(AudioManager::class.java)

    private val lock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())

    private val audioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private val focusRequest: AudioFocusRequest =
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(audioAttributes)
            .setOnAudioFocusChangeListener { change -> onFocusChange(change) }
            .build()

    // All of the following are guarded by [lock].
    private var tts: TextToSpeech? = null
    private var ready = false
    private var initFailed = false
    private var isShutdown = false
    private var hasFocus = false
    /** Ids of utterances handed to the engine and not yet finished. Its size never goes below zero. */
    private val active = HashSet<String>()
    private var utteranceCounter = 0L
    private var rate: Float = Settings.DEFAULT_SPEECH_RATE
    private val pending = ArrayDeque<String>()
    /** Estimated elapsedRealtime at which everything handed to the engine has been spoken. */
    private var estimatedQueueEnd = 0L
    /** elapsedRealtime of the last engine restart, 0 = never. */
    private var lastRestartAt = 0L
    /** Incremented on every engine (re)creation so late callbacks of an old engine are ignored. */
    private var generation = 0

    init {
        // Created under the lock so an init callback on another thread always sees [tts] set.
        synchronized(lock) {
            tts = TextToSpeech(appContext) { status -> onInit(status, 0) }
        }
    }

    private fun onInit(status: Int, engineGeneration: Int) {
        val toSpeak: List<String>
        synchronized(lock) {
            if (isShutdown || engineGeneration != generation) return
            if (status != TextToSpeech.SUCCESS) {
                Log.w(TAG, "Text to speech init failed: $status")
                initFailed = true
                pending.clear()
                toSpeak = emptyList()
            } else {
                val engine = tts ?: return
                engine.setAudioAttributes(audioAttributes)
                engine.setSpeechRate(rate)
                engine.setOnUtteranceProgressListener(progressListener)
                ready = true
                toSpeak = pending.toList()
                pending.clear()
            }
        }
        if (status != TextToSpeech.SUCCESS) {
            onUnavailable?.invoke()
            return
        }
        toSpeak.forEach { speak(it) }
    }

    /** Adds [text] to the end of the speech queue (QUEUE_ADD). */
    fun speak(text: String) {
        if (text.isBlank()) return
        synchronized(lock) {
            if (isShutdown || initFailed) return
            val engine = tts
            if (!ready || engine == null) {
                if (pending.size >= MAX_PENDING) pending.removeFirst()
                pending.addLast(text)
                return
            }
            if (!requestFocusLocked()) {
                // Another app holds exclusive audio (for example a phone call): do not talk over it.
                Log.i(TAG, "Audio focus denied, dropping utterance")
                return
            }
            val id = "drivereader-${++utteranceCounter}"
            // No KEY_PARAM_STREAM: it would override the navigation guidance audio attributes.
            val result = try {
                engine.speak(text, TextToSpeech.QUEUE_ADD, Bundle.EMPTY, id)
            } catch (e: RuntimeException) {
                Log.w(TAG, "Text to speech speak() threw", e)
                TextToSpeech.ERROR
            }
            if (result == TextToSpeech.SUCCESS) {
                active.add(id)
                scheduleWatchdogLocked(id, text)
            } else {
                // Usually the engine process died or was updated: its pending callbacks will never
                // arrive, so release focus now and start a fresh engine for this text.
                Log.w(TAG, "Text to speech speak() failed, restarting the engine")
                clearActiveLocked()
                abandonFocusLocked()
                restartEngineLocked(text)
            }
        }
    }

    /**
     * Releases focus for [id] if no completion callback arrived well after the estimated end of
     * the queue. The estimate is generous so focus is not dropped while still talking.
     */
    private fun scheduleWatchdogLocked(id: String, text: String) {
        val now = SystemClock.elapsedRealtime()
        val speakMs = ((WATCHDOG_BASE_MS + text.length * WATCHDOG_MS_PER_CHAR) / rate).toLong()
        estimatedQueueEnd = maxOf(now, estimatedQueueEnd) + speakMs
        val delay = estimatedQueueEnd - now + WATCHDOG_SLACK_MS
        HandlerCompat.postDelayed(mainHandler, { watchdogExpired(id) }, id, delay)
    }

    private fun watchdogExpired(id: String) {
        synchronized(lock) {
            if (!active.remove(id)) return
            Log.w(TAG, "No completion callback for $id, releasing audio focus")
            if (active.isEmpty()) {
                estimatedQueueEnd = 0L
                abandonFocusLocked()
            }
        }
    }

    /** Replaces a broken engine. At most once per [RESTART_MIN_INTERVAL_MS] to avoid loops. */
    private fun restartEngineLocked(text: String) {
        val now = SystemClock.elapsedRealtime()
        if (lastRestartAt != 0L && now - lastRestartAt < RESTART_MIN_INTERVAL_MS) return
        lastRestartAt = now
        val old = tts
        tts = null
        ready = false
        initFailed = false
        pending.clear()
        pending.addLast(text)
        val gen = ++generation
        try {
            old?.shutdown()
        } catch (e: RuntimeException) {
            Log.w(TAG, "Text to speech shutdown failed", e)
        }
        val engine = TextToSpeech(appContext) { status -> onInit(status, gen) }
        // The constructor can report a failure synchronously; only keep the engine if it is current.
        if (gen == generation && !isShutdown) tts = engine else engine.shutdown()
    }

    /** Stops the current utterance, clears the queue and releases audio focus. */
    fun stop() {
        synchronized(lock) {
            pending.clear()
            if (ready) {
                try {
                    tts?.stop()
                } catch (e: RuntimeException) {
                    Log.w(TAG, "Text to speech stop failed", e)
                }
            }
            clearActiveLocked()
            abandonFocusLocked()
        }
    }

    private fun clearActiveLocked() {
        active.forEach { mainHandler.removeCallbacksAndMessages(it) }
        active.clear()
        estimatedQueueEnd = 0L
    }

    /** Speech rate, 1.0 is normal. Clamped to the range the settings allow. */
    fun setRate(rate: Float) {
        val clamped = rate.coerceIn(Settings.MIN_SPEECH_RATE, Settings.MAX_SPEECH_RATE)
        synchronized(lock) {
            if (this.rate == clamped) return
            this.rate = clamped
            if (ready) tts?.setSpeechRate(clamped)
        }
    }

    /** True when no text to speech engine could be started; nothing will be spoken. */
    val isUnavailable: Boolean
        get() = synchronized(lock) { initFailed }

    /** True while something is queued or being spoken. */
    val isSpeaking: Boolean
        get() = synchronized(lock) { active.isNotEmpty() || pending.isNotEmpty() }

    /** Releases the engine. The Speaker cannot be used afterwards. */
    fun shutdown() {
        val engine: TextToSpeech?
        synchronized(lock) {
            if (isShutdown) return
            isShutdown = true
            pending.clear()
            clearActiveLocked()
            mainHandler.removeCallbacksAndMessages(null)
            abandonFocusLocked()
            engine = tts
            tts = null
            ready = false
        }
        try {
            engine?.stop()
            engine?.shutdown()
        } catch (e: RuntimeException) {
            Log.w(TAG, "Text to speech shutdown failed", e)
        }
    }

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = Unit

        override fun onDone(utteranceId: String?) = utteranceFinished(utteranceId)

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) = utteranceFinished(utteranceId)

        override fun onError(utteranceId: String?, errorCode: Int) = utteranceFinished(utteranceId)

        override fun onStop(utteranceId: String?, interrupted: Boolean) = utteranceFinished(utteranceId)
    }

    private fun utteranceFinished(utteranceId: String?) {
        synchronized(lock) {
            // Late callbacks for utterances cleared by stop() are ignored by id.
            // Handler tokens match by identity, so cancel the watchdog with the stored instance.
            val stored = active.firstOrNull { it == utteranceId } ?: return
            active.remove(stored)
            mainHandler.removeCallbacksAndMessages(stored)
            if (active.isEmpty()) {
                estimatedQueueEnd = 0L
                abandonFocusLocked()
            }
        }
    }

    private fun onFocusChange(change: Int) {
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            -> {
                // Something important took over (call, voice assistant): stop talking. stop()
                // abandons the request while hasFocus is still true, so the system does not hand
                // focus back to this app (and keep music ducked) once the other app is done.
                stop()
            }
            else -> Unit
        }
    }

    private fun requestFocusLocked(): Boolean {
        if (hasFocus) return true
        val am = audioManager ?: return true
        val result = am.requestAudioFocus(focusRequest)
        hasFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return hasFocus
    }

    private fun abandonFocusLocked() {
        if (!hasFocus) return
        hasFocus = false
        audioManager?.abandonAudioFocusRequest(focusRequest)
    }

    private companion object {
        const val TAG = "DriveReaderSpeaker"
        const val MAX_PENDING = 20
        const val WATCHDOG_BASE_MS = 3_000.0
        const val WATCHDOG_MS_PER_CHAR = 150.0
        const val WATCHDOG_SLACK_MS = 15_000L
        const val RESTART_MIN_INTERVAL_MS = 30_000L
    }
}
