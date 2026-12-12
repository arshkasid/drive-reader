package app.drivereader.surfaces

import android.content.Context
import android.text.format.DateFormat
import app.drivereader.R
import app.drivereader.core.DrivingSnapshot
import java.util.Date

/** What the widgets and the tile show. */
internal enum class SurfaceMode { OFF, ON, PAUSED }

/** Pure helpers shared by the widgets and the Quick Settings tile (unit tested). */
internal object SurfaceStatus {
    /** Longest last message text pushed into a widget; RemoteViews only shows 1 or 2 lines anyway. */
    const val MAX_MESSAGE_CHARS = 280

    private val WHITESPACE = Regex("\\s+")

    fun mode(snapshot: DrivingSnapshot, now: Long): SurfaceMode = when {
        !snapshot.on -> SurfaceMode.OFF
        snapshot.isPaused(now) -> SurfaceMode.PAUSED
        else -> SurfaceMode.ON
    }

    /** Last message on one line, capped at [MAX_MESSAGE_CHARS]; null when there is nothing to show. */
    fun lastMessage(raw: String?): String? {
        val text = raw?.replace(WHITESPACE, " ")?.trim()
        if (text.isNullOrEmpty()) return null
        if (text.length <= MAX_MESSAGE_CHARS) return text
        return text.take(MAX_MESSAGE_CHARS - 3).trimEnd() + "..."
    }
}

/** Clock time in the user's 12 or 24 hour format, for example "10:45" or "10:45 AM". */
internal fun formatClock(ctx: Context, millis: Long): String =
    DateFormat.getTimeFormat(ctx).format(Date(millis))

/** "Driving mode on", "Off" or "Paused until 10:45". */
internal fun statusLine(ctx: Context, mode: SurfaceMode, pausedUntil: Long): String = when (mode) {
    SurfaceMode.ON -> ctx.getString(R.string.widget_status_on)
    SurfaceMode.OFF -> ctx.getString(R.string.widget_status_off)
    SurfaceMode.PAUSED -> ctx.getString(R.string.widget_status_paused, formatClock(ctx, pausedUntil))
}

/** Second line when no message has been read yet. */
internal fun hintLine(ctx: Context, mode: SurfaceMode): String = when (mode) {
    SurfaceMode.ON -> ctx.getString(R.string.widget_hint_on)
    SurfaceMode.OFF -> ctx.getString(R.string.widget_hint_off)
    SurfaceMode.PAUSED -> ctx.getString(R.string.widget_hint_paused)
}
