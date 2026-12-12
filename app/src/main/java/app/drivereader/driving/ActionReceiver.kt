package app.drivereader.driving

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.drivereader.core.Actions
import app.drivereader.core.DrivingState
import app.drivereader.core.SpeechBus

/**
 * Handles every [Actions] intent: notification buttons, widget buttons and the pause alarm.
 * Not exported; intents reach it only through explicit PendingIntents built by this app.
 */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Actions.STOP_SPEAKING -> SpeechBus.handler?.stop()
            Actions.REPEAT_LAST -> SpeechBus.handler?.repeatLast()
            Actions.PAUSE -> {
                val minutes = intent.getIntExtra(Actions.EXTRA_MINUTES, Actions.DEFAULT_PAUSE_MINUTES)
                DrivingModeController.pause(context, minutes)
            }
            Actions.RESUME -> {
                val scheduledFor = intent.getLongExtra(DrivingModeController.EXTRA_SCHEDULED_FOR, 0L)
                if (DrivingLogic.isStaleResume(scheduledFor, DrivingState.pausedUntil(context))) return
                DrivingModeController.resume(context)
            }
            Actions.TOGGLE -> DrivingModeController.toggle(context)
            Actions.TURN_ON -> DrivingModeController.setEnabled(context, true)
            Actions.TURN_OFF -> DrivingModeController.setEnabled(context, false)
        }
    }
}
