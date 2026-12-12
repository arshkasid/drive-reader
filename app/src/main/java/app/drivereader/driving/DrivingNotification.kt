package app.drivereader.driving

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.drivereader.MainActivity
import app.drivereader.R
import app.drivereader.core.Actions
import app.drivereader.core.DrivingSnapshot
import app.drivereader.core.DrivingState
import java.util.Date

/**
 * Ongoing "Driving mode on" notification with Stop reading, Repeat last, Pause 15 min (or
 * Resume) and Turn off buttons. The body shows the last message read.
 *
 * Android renders at most three standard action buttons, so the four buttons live in a custom
 * expanded view (DecoratedCustomViewStyle keeps the system header and theming). The collapsed
 * view (also used on the lock screen, without the message text) has compact Stop, Pause or
 * Resume, and Off buttons so the main controls work without expanding. The same actions are
 * also attached as invisible actions for assistants and companion devices.
 */
object DrivingNotification {
    const val CHANNEL_ID = "driving_mode"
    const val NOTIFICATION_ID = 1001

    private const val RC_CONTENT = 1100
    private const val RC_STOP = 1101
    private const val RC_REPEAT = 1102
    private const val RC_PAUSE = 1103
    private const val RC_RESUME = 1104
    private const val RC_TURN_OFF = 1105

    /** What is currently posted (null = nothing), so state echoes do not repost identical content. */
    @Volatile
    private var posted: DrivingSnapshot? = null

    /**
     * Creates the low importance, silent channel. Called from Application.onCreate; also starts
     * [DrivingModeController.attach], which keeps the notification in sync with [DrivingState].
     */
    fun createChannel(ctx: Context) {
        val app = ctx.applicationContext
        ensureChannel(app)
        DrivingModeController.attach(app)
    }

    private fun ensureChannel(app: Context) {
        val manager = app.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            app.getString(R.string.driving_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = app.getString(R.string.driving_channel_description)
            setSound(null, null)
            enableVibration(false)
            enableLights(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }
        // Idempotent: updates name and description only, user choices are kept.
        manager.createNotificationChannel(channel)
    }

    /** Posts (or updates) the ongoing notification. Cancels it instead when driving mode is off. */
    @Synchronized
    fun show(ctx: Context) {
        val app = ctx.applicationContext
        val snapshot = currentSnapshot(app)
        if (!snapshot.on) {
            cancel(app)
            return
        }
        // Missing POST_NOTIFICATIONS (API 33+) or notifications blocked: driving mode still works,
        // only the notification is missing. The UI asks for the permission.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            posted = null
            return
        }
        val manager = NotificationManagerCompat.from(app)
        if (!manager.areNotificationsEnabled()) {
            posted = null
            return
        }
        ensureChannel(app)
        try {
            manager.notify(NOTIFICATION_ID, build(app, snapshot))
            posted = snapshot
        } catch (_: SecurityException) {
            posted = null
        }
    }

    /** Removes the ongoing notification. */
    @Synchronized
    fun cancel(ctx: Context) {
        NotificationManagerCompat.from(ctx.applicationContext).cancel(NOTIFICATION_ID)
        posted = null
    }

    /** Brings the notification in line with the stored state, skipping identical reposts. */
    @Synchronized
    internal fun sync(ctx: Context) {
        val app = ctx.applicationContext
        val snapshot = currentSnapshot(app)
        when {
            !snapshot.on -> if (posted != null) cancel(app)
            snapshot != posted -> show(app)
        }
    }

    /** Stored state, with an expired pause normalised to "not paused". */
    private fun currentSnapshot(app: Context): DrivingSnapshot {
        val pausedUntil = DrivingState.pausedUntil(app)
        return DrivingSnapshot(
            on = DrivingState.isOn(app),
            pausedUntil = if (pausedUntil > System.currentTimeMillis()) pausedUntil else 0L,
            lastSpoken = DrivingState.lastSpoken(app),
        )
    }

    /** "10:45" or "10:45 AM", following the user's 12/24 hour setting and locale. */
    fun formatTime(ctx: Context, millis: Long): String =
        DateFormat.getTimeFormat(ctx).format(Date(millis))

    private fun build(app: Context, snapshot: DrivingSnapshot): Notification {
        val paused = snapshot.pausedUntil > 0L
        val title = if (paused) {
            app.getString(R.string.driving_notification_title_paused, formatTime(app, snapshot.pausedUntil))
        } else {
            app.getString(R.string.driving_notification_title_on)
        }
        val body = DrivingLogic.bodyText(
            lastSpoken = snapshot.lastSpoken,
            paused = paused,
            idleText = app.getString(R.string.driving_notification_text_idle),
            pausedText = app.getString(R.string.driving_notification_text_paused),
        )

        val stopLabel = app.getString(R.string.driving_action_stop)
        val repeatLabel = app.getString(R.string.driving_action_repeat)
        val pauseLabel = app.getString(R.string.driving_action_pause, Actions.DEFAULT_PAUSE_MINUTES)
        val resumeLabel = app.getString(R.string.driving_action_resume)
        val turnOffLabel = app.getString(R.string.driving_action_turn_off)

        val stopIntent = Actions.pendingBroadcast(app, Actions.STOP_SPEAKING, RC_STOP)
        val repeatIntent = Actions.pendingBroadcast(app, Actions.REPEAT_LAST, RC_REPEAT)
        val pauseIntent = Actions.pendingBroadcast(app, Actions.PAUSE, RC_PAUSE) {
            putExtra(Actions.EXTRA_MINUTES, Actions.DEFAULT_PAUSE_MINUTES)
        }
        val resumeIntent = Actions.pendingBroadcast(app, Actions.RESUME, RC_RESUME)
        val turnOffIntent = Actions.pendingBroadcast(app, Actions.TURN_OFF, RC_TURN_OFF)

        val expanded = RemoteViews(app.packageName, R.layout.driving_notification_expanded).apply {
            setTextViewText(R.id.driving_notification_title, title)
            setTextViewText(R.id.driving_notification_text, body)
            setTextViewText(R.id.driving_notification_stop, stopLabel)
            setTextViewText(R.id.driving_notification_repeat, repeatLabel)
            setTextViewText(R.id.driving_notification_pause, if (paused) resumeLabel else pauseLabel)
            setTextViewText(R.id.driving_notification_turn_off, turnOffLabel)
            setOnClickPendingIntent(R.id.driving_notification_stop, stopIntent)
            setOnClickPendingIntent(R.id.driving_notification_repeat, repeatIntent)
            setOnClickPendingIntent(R.id.driving_notification_pause, if (paused) resumeIntent else pauseIntent)
            setOnClickPendingIntent(R.id.driving_notification_turn_off, turnOffIntent)
        }

        val compactButtons = CompactButtons(
            stopLabel = app.getString(R.string.driving_action_stop_short),
            stopDescription = stopLabel,
            stopIntent = stopIntent,
            pauseLabel = app.getString(
                if (paused) R.string.driving_action_resume else R.string.driving_action_pause_short,
            ),
            pauseDescription = if (paused) resumeLabel else pauseLabel,
            pauseIntent = if (paused) resumeIntent else pauseIntent,
            offLabel = app.getString(R.string.driving_action_turn_off_short),
            offDescription = turnOffLabel,
            offIntent = turnOffIntent,
        )
        val collapsed = collapsedView(app, title, body, compactButtons)
        // Lock screen: same controls, but never the message text.
        val publicBody = DrivingLogic.bodyText(
            lastSpoken = null,
            paused = paused,
            idleText = app.getString(R.string.driving_notification_text_idle),
            pausedText = app.getString(R.string.driving_notification_text_paused),
        )
        val publicVersion = NotificationCompat.Builder(app, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_action_driving)
            .setContentTitle(title)
            .setContentText(publicBody)
            .setContentIntent(contentIntent(app))
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(collapsedView(app, title, publicBody, compactButtons))
            .setShowWhen(false)
            .build()

        return NotificationCompat.Builder(app, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_action_driving)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(contentIntent(app))
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(collapsed)
            .setCustomBigContentView(expanded)
            .addInvisibleAction(R.drawable.ic_action_stop, stopLabel, stopIntent)
            .addInvisibleAction(R.drawable.ic_action_repeat, repeatLabel, repeatIntent)
            .addInvisibleAction(
                if (paused) R.drawable.ic_action_resume else R.drawable.ic_action_pause,
                if (paused) resumeLabel else pauseLabel,
                if (paused) resumeIntent else pauseIntent,
            )
            .addInvisibleAction(R.drawable.ic_action_power, turnOffLabel, turnOffIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setLocalOnly(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .build()
    }

    private class CompactButtons(
        val stopLabel: String,
        val stopDescription: String,
        val stopIntent: PendingIntent,
        val pauseLabel: String,
        val pauseDescription: String,
        val pauseIntent: PendingIntent,
        val offLabel: String,
        val offDescription: String,
        val offIntent: PendingIntent,
    )

    private fun collapsedView(app: Context, title: String, body: String, b: CompactButtons): RemoteViews =
        RemoteViews(app.packageName, R.layout.driving_notification_collapsed).apply {
            setTextViewText(R.id.driving_notification_title, title)
            setTextViewText(R.id.driving_notification_text, body)
            setTextViewText(R.id.driving_notification_stop, b.stopLabel)
            setTextViewText(R.id.driving_notification_pause, b.pauseLabel)
            setTextViewText(R.id.driving_notification_turn_off, b.offLabel)
            setContentDescription(R.id.driving_notification_stop, b.stopDescription)
            setContentDescription(R.id.driving_notification_pause, b.pauseDescription)
            setContentDescription(R.id.driving_notification_turn_off, b.offDescription)
            setOnClickPendingIntent(R.id.driving_notification_stop, b.stopIntent)
            setOnClickPendingIntent(R.id.driving_notification_pause, b.pauseIntent)
            setOnClickPendingIntent(R.id.driving_notification_turn_off, b.offIntent)
        }

    private fun contentIntent(app: Context): PendingIntent {
        val intent = Intent(app, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            app,
            RC_CONTENT,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
