package app.drivereader.ui.system

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay

/**
 * A counter that increases every time the host lifecycle resumes. Use it as a `remember` key
 * for system checks, so status shown on screen is re-read after the user comes back from a
 * system settings page or a permission dialog.
 */
@Composable
fun rememberResumeTick(): Int {
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    return tick
}

/**
 * True while [pausedUntil] (wall clock millis) is in the future. Flips to false by itself when
 * the pause ends, and is re-evaluated on every [resumeTick].
 */
@Composable
fun rememberIsPaused(pausedUntil: Long, resumeTick: Int): Boolean {
    var paused by remember(pausedUntil, resumeTick) {
        mutableStateOf(pausedUntil > System.currentTimeMillis())
    }
    LaunchedEffect(pausedUntil, resumeTick) {
        while (paused) {
            val wait = pausedUntil - System.currentTimeMillis()
            if (wait <= 0) {
                paused = false
            } else {
                // Wake at least once a minute: delay() can run late while the device sleeps.
                delay(wait.coerceAtMost(60_000L))
            }
        }
    }
    return paused
}
