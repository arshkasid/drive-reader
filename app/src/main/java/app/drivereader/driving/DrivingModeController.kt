package app.drivereader.driving

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import app.drivereader.core.Actions
import app.drivereader.core.DrivingState
import app.drivereader.core.SpeechBus
import app.drivereader.core.Surfaces
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Single entry point for changing driving mode. Every surface (app screens, widgets, tile,
 * notification buttons, car Bluetooth) goes through here so side effects stay consistent:
 * state, ongoing notification, auto-resume alarm, speech, and finally [Surfaces.refreshAll].
 */
object DrivingModeController {
    /** Long extra on the auto-resume alarm intent: the pause end it was scheduled for. */
    const val EXTRA_SCHEDULED_FOR = "app.drivereader.extra.SCHEDULED_FOR"

    private const val RC_RESUME_ALARM = 2001

    private val attached = AtomicBoolean(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** Turns driving mode on or off. Turning on (or off) always ends any pause. */
    @Synchronized
    fun setEnabled(ctx: Context, on: Boolean) {
        val app = ctx.applicationContext
        cancelResumeAlarm(app)
        DrivingState.setPausedUntil(app, 0L)
        DrivingState.setOn(app, on)
        if (on) {
            DrivingNotification.show(app)
        } else {
            SpeechBus.handler?.stop()
            DrivingNotification.cancel(app)
        }
        Surfaces.refreshAll(app)
    }

    fun toggle(ctx: Context) = setEnabled(ctx, !DrivingState.isOn(ctx))

    /**
     * Stops reading for [minutes] (clamped to 1 minute .. 1 day). Ignored while driving mode is off.
     * An inexact alarm resumes reading afterwards; reading itself also resumes on time because
     * the reader compares the pause end with the clock.
     */
    @Synchronized
    fun pause(ctx: Context, minutes: Int = Actions.DEFAULT_PAUSE_MINUTES) {
        val app = ctx.applicationContext
        if (!DrivingState.isOn(app)) {
            Surfaces.refreshAll(app)
            return
        }
        val until = DrivingLogic.pauseEnd(System.currentTimeMillis(), minutes)
        DrivingState.setPausedUntil(app, until)
        SpeechBus.handler?.stop()
        scheduleResumeAlarm(app, until)
        DrivingNotification.show(app)
        Surfaces.refreshAll(app)
    }

    /** Ends a pause right away. */
    @Synchronized
    fun resume(ctx: Context) {
        val app = ctx.applicationContext
        cancelResumeAlarm(app)
        DrivingState.setPausedUntil(app, 0L)
        if (DrivingState.isOn(app)) DrivingNotification.show(app) else DrivingNotification.cancel(app)
        Surfaces.refreshAll(app)
    }

    /**
     * Called once per process (from [DrivingNotification.createChannel], which the Application
     * calls in onCreate). Restores the auto-resume alarm after a reboot, drops an expired pause,
     * and keeps the ongoing notification in sync with [DrivingState] (for example when the reader
     * stores a new last message). Safe to call more than once.
     */
    internal fun attach(ctx: Context) {
        if (!attached.compareAndSet(false, true)) return
        val app = ctx.applicationContext
        restorePause(app)
        scope.launch {
            // StateFlow emits the current value first, which also restores the notification
            // after the process was restarted while driving mode was on.
            DrivingState.snapshot.collect { DrivingNotification.sync(app) }
        }
    }

    private fun restorePause(app: Context) {
        val pausedUntil = DrivingState.pausedUntil(app)
        when (DrivingLogic.restoreDecision(DrivingState.isOn(app), pausedUntil, System.currentTimeMillis())) {
            DrivingLogic.Restore.NOTHING -> Unit
            DrivingLogic.Restore.RESCHEDULE_ALARM -> scheduleResumeAlarm(app, pausedUntil)
            DrivingLogic.Restore.CLEAR_PAUSE -> {
                cancelResumeAlarm(app)
                DrivingState.setPausedUntil(app, 0L)
            }
        }
    }

    private fun resumeAlarmIntent(ctx: Context, scheduledFor: Long): PendingIntent =
        Actions.pendingBroadcast(ctx, Actions.RESUME, RC_RESUME_ALARM) {
            putExtra(EXTRA_SCHEDULED_FOR, scheduledFor)
        }

    private fun scheduleResumeAlarm(ctx: Context, at: Long) {
        val alarms = ctx.getSystemService(AlarmManager::class.java) ?: return
        try {
            // Inexact on purpose: no exact-alarm permission needed. AllowWhileIdle so Doze
            // does not hold the resume back for too long while the phone sits in a car mount.
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, resumeAlarmIntent(ctx, at))
        } catch (_: SecurityException) {
            // Some OEM builds cap alarms per app; the reader still resumes on time by the clock.
        }
    }

    private fun cancelResumeAlarm(ctx: Context) {
        val alarms = ctx.getSystemService(AlarmManager::class.java) ?: return
        // PendingIntent matching ignores extras, so this matches whatever was scheduled.
        alarms.cancel(resumeAlarmIntent(ctx, 0L))
    }
}
