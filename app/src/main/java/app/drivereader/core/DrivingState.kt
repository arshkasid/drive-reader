package app.drivereader.core

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * @param on driving mode enabled
 * @param pausedUntil wall clock millis, 0 = not paused
 * @param lastSpoken last text read aloud, if any
 */
data class DrivingSnapshot(
    val on: Boolean,
    val pausedUntil: Long,
    val lastSpoken: String?,
) {
    /** True while a pause is still running at [now]. */
    fun isPaused(now: Long = System.currentTimeMillis()): Boolean = pausedUntil > now
}

/**
 * Driving mode state, stored in the "state" SharedPreferences file and mirrored in [snapshot].
 * Setters ONLY store state and emit. Side effects (notification, alarms, surfaces) belong to
 * app.drivereader.driving.DrivingModeController.
 */
object DrivingState {
    private const val PREFS = "state"
    private const val KEY_ON = "on"
    private const val KEY_PAUSED_UNTIL = "paused_until"
    private const val KEY_LAST_SPOKEN = "last_spoken"

    private val _snapshot = MutableStateFlow(DrivingSnapshot(on = false, pausedUntil = 0L, lastSpoken = null))
    val snapshot: StateFlow<DrivingSnapshot> = _snapshot.asStateFlow()

    @Volatile
    private var initialized = false

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun read(p: SharedPreferences) = DrivingSnapshot(
        on = p.getBoolean(KEY_ON, false),
        pausedUntil = p.getLong(KEY_PAUSED_UNTIL, 0L),
        lastSpoken = p.getString(KEY_LAST_SPOKEN, null),
    )

    /** Loads the stored state into [snapshot]. Called from DriveReaderApp.onCreate. */
    @Synchronized
    fun init(ctx: Context) {
        _snapshot.value = read(prefs(ctx))
        initialized = true
    }

    private fun ensureInit(ctx: Context) {
        if (!initialized) init(ctx)
    }

    fun isOn(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_ON, false)

    fun pausedUntil(ctx: Context): Long = prefs(ctx).getLong(KEY_PAUSED_UNTIL, 0L)

    fun isPaused(ctx: Context): Boolean = pausedUntil(ctx) > System.currentTimeMillis()

    fun lastSpoken(ctx: Context): String? = prefs(ctx).getString(KEY_LAST_SPOKEN, null)

    @Synchronized
    fun setOn(ctx: Context, on: Boolean) = write(ctx) { putBoolean(KEY_ON, on) }

    @Synchronized
    fun setPausedUntil(ctx: Context, millis: Long) = write(ctx) { putLong(KEY_PAUSED_UNTIL, millis) }

    @Synchronized
    fun setLastSpoken(ctx: Context, text: String?) = write(ctx) {
        if (text == null) remove(KEY_LAST_SPOKEN) else putString(KEY_LAST_SPOKEN, text)
    }

    private inline fun write(ctx: Context, block: SharedPreferences.Editor.() -> Unit) {
        ensureInit(ctx)
        val p = prefs(ctx)
        p.edit().apply(block).apply()
        _snapshot.value = read(p)
    }
}
