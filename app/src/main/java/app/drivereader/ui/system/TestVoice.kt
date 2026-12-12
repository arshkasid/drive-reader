package app.drivereader.ui.system

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.drivereader.R
import app.drivereader.reader.Speaker

/**
 * Lazily created [Speaker] for "Test voice" and speed previews. The text to speech engine is
 * only started on the first [speak] and is shut down by [release].
 */
class TestVoice(private val context: Context) {
    private var speaker: Speaker? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    /** Speaks [text] at [rate], replacing anything this voice was still saying. */
    fun speak(text: String, rate: Float) {
        // An engine that failed to start stays silent: drop it so the next tap tries again.
        speaker?.takeIf { it.isUnavailable }?.let { release() }
        val s = speaker ?: Speaker(context) { showUnavailable() }.also { speaker = it }
        s.stop()
        s.setRate(rate)
        s.speak(text)
    }

    private fun showUnavailable() {
        mainHandler.post {
            Toast.makeText(context, R.string.ui_tts_unavailable, Toast.LENGTH_LONG).show()
        }
    }

    fun release() {
        speaker?.shutdown()
        speaker = null
    }
}

/**
 * A [TestVoice] bound to the calling screen: released when the screen leaves composition and
 * when the app goes to the background (it is recreated on the next tap).
 */
@Composable
fun rememberTestVoice(): TestVoice {
    val appContext = LocalContext.current.applicationContext
    val voice = remember { TestVoice(appContext) }
    DisposableEffect(voice) {
        onDispose { voice.release() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { voice.release() }
    return voice
}
