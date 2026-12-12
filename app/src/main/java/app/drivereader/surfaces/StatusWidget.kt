package app.drivereader.surfaces

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.drivereader.MainActivity
import app.drivereader.R
import app.drivereader.core.Actions
import app.drivereader.core.DrivingSnapshot
import app.drivereader.core.DrivingState

/**
 * 4x1 resizable status widget: status line, last message read (1 or 2 lines) and Stop,
 * Pause/Resume and On/Off buttons. Buttons send Actions broadcasts to the ActionReceiver, which
 * routes them through DrivingModeController. Tapping the text opens the app.
 */
class StatusWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(NARROW, WIDE, WIDEST, TALL))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val snapshot by DrivingState.snapshot.collectAsState()
            DriveWidgetTheme { StatusContent(snapshot) }
        }
    }

    internal companion object {
        /** 3x1: text plus the two most important buttons. */
        val NARROW = DpSize(180.dp, 40.dp)

        /** 4x1: text plus all buttons. */
        val WIDE = DpSize(250.dp, 40.dp)

        /** 5x1 and wider: adds the state badge in front of the text. */
        val WIDEST = DpSize(320.dp, 40.dp)

        /** 4x2 and taller: stacked layout with labeled buttons. */
        val TALL = DpSize(250.dp, 120.dp)

        /** Height from which the one row layout shows two lines of the last message. */
        val TWO_LINE_HEIGHT = 72.dp
    }
}

/** Everything the layouts need, resolved once per composition. */
private class StatusUi(
    val mode: SurfaceMode,
    val status: String,
    val message: String,
    val openApp: Action,
    val stop: Action,
    val pause: Action,
    val resume: Action,
    /** Explicit on and off (not toggle), so a stale rendering can never flip to the wrong state. */
    val turnOn: Action,
    val turnOff: Action,
)

@Composable
private fun StatusContent(snapshot: DrivingSnapshot) {
    val ctx = LocalContext.current
    val size = LocalSize.current
    val mode = SurfaceStatus.mode(snapshot, System.currentTimeMillis())
    val ui = StatusUi(
        mode = mode,
        status = statusLine(ctx, mode, snapshot.pausedUntil),
        message = SurfaceStatus.lastMessage(snapshot.lastSpoken) ?: hintLine(ctx, mode),
        openApp = actionStartActivity<MainActivity>(),
        stop = broadcast(ctx, Actions.STOP_SPEAKING),
        pause = broadcast(ctx, Actions.PAUSE) { putExtra(Actions.EXTRA_MINUTES, Actions.DEFAULT_PAUSE_MINUTES) },
        resume = broadcast(ctx, Actions.RESUME),
        turnOn = broadcast(ctx, Actions.TURN_ON),
        turnOff = broadcast(ctx, Actions.TURN_OFF),
    )
    val tall = size.height >= StatusWidget.TALL.height && size.width >= StatusWidget.TALL.width

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .widgetSurface(GlanceTheme.colors.widgetBackground)
            .padding(horizontal = 12.dp, vertical = if (tall) 12.dp else 6.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (tall) {
            TallLayout(ui)
        } else {
            RowLayout(
                ui = ui,
                allButtons = size.width >= StatusWidget.WIDE.width,
                badge = size.width >= StatusWidget.WIDEST.width,
                messageLines = if (size.height >= StatusWidget.TWO_LINE_HEIGHT) 2 else 1,
            )
        }
    }
}

/** One row: [badge] status and message, then round buttons. */
@Composable
private fun RowLayout(ui: StatusUi, allButtons: Boolean, badge: Boolean, messageLines: Int) {
    val ctx = LocalContext.current
    val colors = GlanceTheme.colors
    Row(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (badge) {
            StateBadge(ui)
            Spacer(GlanceModifier.width(10.dp))
        }
        TextBlock(ui, messageLines, GlanceModifier.defaultWeight())
        Spacer(GlanceModifier.width(6.dp))
        if (ui.mode == SurfaceMode.OFF) {
            if (allButtons) {
                PillButton(
                    icon = R.drawable.widget_ic_power,
                    label = ctx.getString(R.string.widget_action_turn_on),
                    contentDescription = ctx.getString(R.string.widget_cd_turn_on),
                    onClick = ui.turnOn,
                    container = colors.primary,
                    content = colors.onPrimary,
                )
            } else {
                RoundIconButton(
                    icon = R.drawable.widget_ic_power,
                    contentDescription = ctx.getString(R.string.widget_cd_turn_on),
                    onClick = ui.turnOn,
                    container = colors.primary,
                    content = colors.onPrimary,
                )
            }
        } else if (!allButtons && ui.mode == SurfaceMode.PAUSED) {
            // Narrow and paused: nothing is being read, so Resume replaces Stop.
            PauseResumeRound(ui)
        } else {
            RoundIconButton(
                icon = R.drawable.widget_ic_stop,
                contentDescription = ctx.getString(R.string.widget_cd_stop),
                onClick = ui.stop,
                container = colors.secondaryContainer,
                content = colors.onSecondaryContainer,
                size = 36.dp,
            )
            if (allButtons) {
                Spacer(GlanceModifier.width(4.dp))
                PauseResumeRound(ui)
            }
            Spacer(GlanceModifier.width(4.dp))
            RoundIconButton(
                icon = R.drawable.widget_ic_power,
                contentDescription = ctx.getString(R.string.widget_cd_turn_off),
                onClick = ui.turnOff,
                container = colors.primary,
                content = colors.onPrimary,
                size = 36.dp,
            )
        }
    }
}

@Composable
private fun PauseResumeRound(ui: StatusUi) {
    val ctx = LocalContext.current
    val colors = GlanceTheme.colors
    if (ui.mode == SurfaceMode.PAUSED) {
        RoundIconButton(
            icon = R.drawable.widget_ic_resume,
            contentDescription = ctx.getString(R.string.widget_cd_resume),
            onClick = ui.resume,
            container = colors.tertiaryContainer,
            content = colors.onTertiaryContainer,
            size = 36.dp,
        )
    } else {
        RoundIconButton(
            icon = R.drawable.widget_ic_pause,
            contentDescription = pauseDescription(ctx),
            onClick = ui.pause,
            container = colors.secondaryContainer,
            content = colors.onSecondaryContainer,
            size = 36.dp,
        )
    }
}

/** Stacked: status line, last message (up to 2 lines), row of labeled buttons. */
@Composable
private fun TallLayout(ui: StatusUi) {
    val ctx = LocalContext.current
    val colors = GlanceTheme.colors
    Column(modifier = GlanceModifier.fillMaxSize()) {
        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
                .clickable(ui.openApp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    provider = ImageProvider(stateIcon(ui.mode)),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(stateTint(ui.mode)),
                    modifier = GlanceModifier.size(20.dp),
                )
                Spacer(GlanceModifier.width(8.dp))
                Text(
                    text = ui.status,
                    maxLines = 1,
                    style = TextStyle(color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                )
            }
            Spacer(GlanceModifier.height(4.dp))
            Text(
                text = ui.message,
                maxLines = 2,
                style = TextStyle(color = colors.onSurfaceVariant, fontSize = 13.sp),
            )
        }
        Spacer(GlanceModifier.height(6.dp))
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (ui.mode == SurfaceMode.OFF) {
                PillButton(
                    icon = R.drawable.widget_ic_power,
                    label = ctx.getString(R.string.widget_action_turn_on),
                    contentDescription = ctx.getString(R.string.widget_cd_turn_on),
                    onClick = ui.turnOn,
                    container = colors.primary,
                    content = colors.onPrimary,
                    modifier = GlanceModifier.fillMaxWidth(),
                )
            } else {
                PillButton(
                    icon = R.drawable.widget_ic_stop,
                    label = ctx.getString(R.string.widget_action_stop),
                    contentDescription = ctx.getString(R.string.widget_cd_stop),
                    onClick = ui.stop,
                    container = colors.secondaryContainer,
                    content = colors.onSecondaryContainer,
                    modifier = GlanceModifier.defaultWeight(),
                )
                Spacer(GlanceModifier.width(6.dp))
                if (ui.mode == SurfaceMode.PAUSED) {
                    PillButton(
                        icon = R.drawable.widget_ic_resume,
                        label = ctx.getString(R.string.widget_action_resume),
                        contentDescription = ctx.getString(R.string.widget_cd_resume),
                        onClick = ui.resume,
                        container = colors.tertiaryContainer,
                        content = colors.onTertiaryContainer,
                        modifier = GlanceModifier.defaultWeight(),
                    )
                } else {
                    PillButton(
                        icon = R.drawable.widget_ic_pause,
                        label = ctx.getString(R.string.widget_action_pause),
                        contentDescription = pauseDescription(ctx),
                        onClick = ui.pause,
                        container = colors.secondaryContainer,
                        content = colors.onSecondaryContainer,
                        modifier = GlanceModifier.defaultWeight(),
                    )
                }
                Spacer(GlanceModifier.width(6.dp))
                PillButton(
                    icon = R.drawable.widget_ic_power,
                    label = ctx.getString(R.string.widget_action_turn_off),
                    contentDescription = ctx.getString(R.string.widget_cd_turn_off),
                    onClick = ui.turnOff,
                    container = colors.primary,
                    content = colors.onPrimary,
                    modifier = GlanceModifier.defaultWeight(),
                )
            }
        }
    }
}

/** Round badge showing the state; tapping it opens the app. */
@Composable
private fun StateBadge(ui: StatusUi) {
    val stateColors = modeColors(ui.mode)
    RoundIconButton(
        icon = stateIcon(ui.mode),
        contentDescription = LocalContext.current.getString(R.string.widget_cd_open_app),
        onClick = ui.openApp,
        container = stateColors.container,
        content = stateColors.content,
    )
}

/** Status line and last message; tapping it opens the app. */
@Composable
private fun TextBlock(ui: StatusUi, messageLines: Int, modifier: GlanceModifier) {
    val colors = GlanceTheme.colors
    Column(
        modifier = modifier.clickable(ui.openApp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = ui.status,
            maxLines = 1,
            style = TextStyle(color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold),
        )
        Text(
            text = ui.message,
            maxLines = messageLines,
            style = TextStyle(color = colors.onSurfaceVariant, fontSize = 12.sp),
        )
    }
}

/** Icon tint with good contrast on the widget background. */
@Composable
private fun stateTint(mode: SurfaceMode) = when (mode) {
    SurfaceMode.ON -> GlanceTheme.colors.primary
    SurfaceMode.PAUSED -> GlanceTheme.colors.tertiary
    SurfaceMode.OFF -> GlanceTheme.colors.onSurfaceVariant
}

private fun pauseDescription(ctx: Context): String = ctx.resources.getQuantityString(
    R.plurals.widget_cd_pause,
    Actions.DEFAULT_PAUSE_MINUTES,
    Actions.DEFAULT_PAUSE_MINUTES,
)

private fun stateIcon(mode: SurfaceMode): Int =
    if (mode == SurfaceMode.PAUSED) R.drawable.widget_ic_pause else R.drawable.widget_ic_car

class StatusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StatusWidget()
}
