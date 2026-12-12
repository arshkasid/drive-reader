package app.drivereader.core

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/** Broadcast actions handled by app.drivereader.driving.ActionReceiver. */
object Actions {
    const val PREFIX = "app.drivereader.action."

    const val STOP_SPEAKING = "app.drivereader.action.STOP_SPEAKING"
    const val REPEAT_LAST = "app.drivereader.action.REPEAT_LAST"
    /** Optional int extra [EXTRA_MINUTES], default [DEFAULT_PAUSE_MINUTES]. */
    const val PAUSE = "app.drivereader.action.PAUSE"
    const val RESUME = "app.drivereader.action.RESUME"
    const val TOGGLE = "app.drivereader.action.TOGGLE"
    const val TURN_ON = "app.drivereader.action.TURN_ON"
    const val TURN_OFF = "app.drivereader.action.TURN_OFF"

    const val EXTRA_MINUTES = "app.drivereader.extra.MINUTES"
    const val DEFAULT_PAUSE_MINUTES = 15

    const val RECEIVER_CLASS = "app.drivereader.driving.ActionReceiver"

    /** Explicit intent for [action] aimed at the ActionReceiver. */
    fun intent(ctx: Context, action: String): Intent =
        Intent(action).setComponent(ComponentName(ctx.packageName, RECEIVER_CLASS))

    /**
     * Immutable broadcast PendingIntent targeting the ActionReceiver explicitly.
     * Use a distinct [requestCode] per action (and per extras) so PendingIntents do not collide.
     * [configure] can add extras, for example `{ putExtra(EXTRA_MINUTES, 30) }`.
     */
    fun pendingBroadcast(
        ctx: Context,
        action: String,
        requestCode: Int,
        configure: (Intent.() -> Unit)? = null,
    ): PendingIntent {
        val intent = intent(ctx, action)
        configure?.invoke(intent)
        return PendingIntent.getBroadcast(
            ctx,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
