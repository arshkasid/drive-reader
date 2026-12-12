package app.drivereader.driving

/**
 * Pure decision helpers for driving mode, kept free of Android types so they can be unit tested.
 */
internal object DrivingLogic {
    /** Shortest pause accepted by [DrivingModeController.pause]. */
    const val MIN_PAUSE_MINUTES = 1

    /** Longest pause accepted by [DrivingModeController.pause] (one day). */
    const val MAX_PAUSE_MINUTES = 24 * 60

    private const val MINUTE_MILLIS = 60_000L

    fun clampMinutes(minutes: Int): Int = minutes.coerceIn(MIN_PAUSE_MINUTES, MAX_PAUSE_MINUTES)

    /** Wall clock millis at which a pause of [minutes] started at [now] ends. */
    fun pauseEnd(now: Long, minutes: Int): Long = now + clampMinutes(minutes) * MINUTE_MILLIS

    /**
     * What the car Bluetooth receiver should do.
     * @return true to turn driving mode on, false to turn it off, null to do nothing.
     */
    fun carDecision(
        connected: Boolean,
        deviceAddress: String?,
        carAddress: String?,
        autoStartWithCar: Boolean,
        currentlyOn: Boolean,
    ): Boolean? {
        if (!autoStartWithCar) return null
        if (deviceAddress.isNullOrBlank() || carAddress.isNullOrBlank()) return null
        if (!deviceAddress.trim().equals(carAddress.trim(), ignoreCase = true)) return null
        return when {
            connected && !currentlyOn -> true
            !connected && currentlyOn -> false
            else -> null
        }
    }

    /**
     * True when an auto-resume alarm that was scheduled for [scheduledFor] should be ignored,
     * because the pause it belongs to was already ended or replaced by another one.
     * [scheduledFor] <= 0 means the intent did not come from the alarm (a button), never stale.
     */
    fun isStaleResume(scheduledFor: Long, storedPausedUntil: Long): Boolean =
        scheduledFor > 0L && scheduledFor != storedPausedUntil

    enum class Restore { NOTHING, RESCHEDULE_ALARM, CLEAR_PAUSE }

    /**
     * What to do with a stored pause when the process starts (alarms do not survive a reboot).
     */
    fun restoreDecision(on: Boolean, pausedUntil: Long, now: Long): Restore = when {
        pausedUntil <= 0L -> Restore.NOTHING
        !on -> Restore.CLEAR_PAUSE
        pausedUntil > now -> Restore.RESCHEDULE_ALARM
        else -> Restore.CLEAR_PAUSE
    }

    /** Text shown in the notification body. */
    fun bodyText(lastSpoken: String?, paused: Boolean, idleText: String, pausedText: String): String {
        val last = lastSpoken?.trim()
        return when {
            !last.isNullOrEmpty() -> last
            paused -> pausedText
            else -> idleText
        }
    }
}
