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
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.drivereader.R
import app.drivereader.core.Actions
import app.drivereader.core.DrivingSnapshot
import app.drivereader.core.DrivingState

/**
 * 1x1 widget: car icon colored by state (on, paused, off) with a short label. A tap toggles
 * driving mode through the ActionReceiver, which calls DrivingModeController.toggle.
 */
class ToggleWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(ICON_ONLY, WITH_LABEL))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val snapshot by DrivingState.snapshot.collectAsState()
            DriveWidgetTheme { ToggleContent(snapshot) }
        }
    }

    internal companion object {
        /** Very small cells: icon only. */
        val ICON_ONLY = DpSize(40.dp, 40.dp)

        /** Typical 1x1 cell: icon and state label. */
        val WITH_LABEL = DpSize(56.dp, 56.dp)
    }
}

@Composable
private fun ToggleContent(snapshot: DrivingSnapshot) {
    val ctx = LocalContext.current
    val size = LocalSize.current
    val mode = SurfaceStatus.mode(snapshot, System.currentTimeMillis())
    val colors = modeColors(mode)
    val showLabel = size.width >= ToggleWidget.WITH_LABEL.width && size.height >= ToggleWidget.WITH_LABEL.height
    val description = ctx.getString(
        R.string.widget_cd_toggle,
        statusLine(ctx, mode, snapshot.pausedUntil),
    )
    val label = ctx.getString(
        when (mode) {
            SurfaceMode.ON -> R.string.widget_toggle_state_on
            SurfaceMode.OFF -> R.string.widget_toggle_state_off
            SurfaceMode.PAUSED -> R.string.widget_toggle_state_paused
        },
    )
    val icon = if (mode == SurfaceMode.PAUSED) R.drawable.widget_ic_pause else R.drawable.widget_ic_car

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .widgetSurface(colors.container)
            .clickable(broadcast(ctx, Actions.TOGGLE))
            .semantics { contentDescription = description }
            .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                provider = ImageProvider(icon),
                contentDescription = null,
                colorFilter = ColorFilter.tint(colors.content),
                modifier = GlanceModifier.size(if (showLabel) 28.dp else 24.dp),
            )
            if (showLabel) {
                Spacer(GlanceModifier.height(2.dp))
                Text(
                    text = label,
                    maxLines = 1,
                    style = TextStyle(color = colors.content, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                )
            }
        }
    }
}

class ToggleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ToggleWidget()
}
