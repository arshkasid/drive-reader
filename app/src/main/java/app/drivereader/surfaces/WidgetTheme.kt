package app.drivereader.surfaces

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionSendBroadcast
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.drivereader.R
import app.drivereader.core.Actions

/**
 * Brand palette for Android 8 to 11. On Android 12+ the widgets follow the wallpaper
 * (dynamic color). Both have a light and a dark variant that follow the system theme.
 */
private val BrandColors = ColorProviders(
    light = lightColorScheme(
        primary = Color(0xFF006782),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFBBE9FF),
        onPrimaryContainer = Color(0xFF001F29),
        secondary = Color(0xFF4C616B),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFCFE6F1),
        onSecondaryContainer = Color(0xFF071E26),
        tertiary = Color(0xFF5C5B7D),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFE2DFFF),
        onTertiaryContainer = Color(0xFF191836),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        background = Color(0xFFF6FAFD),
        onBackground = Color(0xFF171C1F),
        surface = Color(0xFFF6FAFD),
        onSurface = Color(0xFF171C1F),
        surfaceVariant = Color(0xFFDCE4E9),
        onSurfaceVariant = Color(0xFF40484C),
        outline = Color(0xFF70787D),
        inverseSurface = Color(0xFF2C3134),
        inverseOnSurface = Color(0xFFEDF1F5),
        inversePrimary = Color(0xFF60D4FE),
    ),
    dark = darkColorScheme(
        primary = Color(0xFF60D4FE),
        onPrimary = Color(0xFF003545),
        primaryContainer = Color(0xFF004D62),
        onPrimaryContainer = Color(0xFFBBE9FF),
        secondary = Color(0xFFB3CAD5),
        onSecondary = Color(0xFF1E333C),
        secondaryContainer = Color(0xFF354A53),
        onSecondaryContainer = Color(0xFFCFE6F1),
        tertiary = Color(0xFFC5C2EA),
        onTertiary = Color(0xFF2E2D4D),
        tertiaryContainer = Color(0xFF444364),
        onTertiaryContainer = Color(0xFFE2DFFF),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        background = Color(0xFF0F1417),
        onBackground = Color(0xFFDEE3E6),
        surface = Color(0xFF0F1417),
        onSurface = Color(0xFFDEE3E6),
        surfaceVariant = Color(0xFF40484C),
        onSurfaceVariant = Color(0xFFC0C8CD),
        outline = Color(0xFF8A9297),
        inverseSurface = Color(0xFFDEE3E6),
        inverseOnSurface = Color(0xFF2C3134),
        inversePrimary = Color(0xFF006782),
    ),
)

/** GlanceTheme with dynamic color on Android 12+ and the brand palette before that. */
@Composable
internal fun DriveWidgetTheme(content: @Composable () -> Unit) {
    val colors = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) GlanceTheme.colors else BrandColors
    GlanceTheme(colors = colors, content = content)
}

/** Background and foreground colors for a state badge or a state colored widget. */
internal data class ModeColors(val container: ColorProvider, val content: ColorProvider)

@Composable
internal fun modeColors(mode: SurfaceMode): ModeColors {
    val c = GlanceTheme.colors
    return when (mode) {
        SurfaceMode.ON -> ModeColors(c.primary, c.onPrimary)
        SurfaceMode.PAUSED -> ModeColors(c.tertiaryContainer, c.onTertiaryContainer)
        SurfaceMode.OFF -> ModeColors(c.surfaceVariant, c.onSurfaceVariant)
    }
}

/**
 * Rounded widget surface. Android 12+ uses the launcher's widget corner radius; older versions
 * get a tinted rounded drawable because cornerRadius is not supported there.
 */
internal fun GlanceModifier.widgetSurface(color: ColorProvider): GlanceModifier =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        background(color).cornerRadius(android.R.dimen.system_app_widget_background_radius)
    } else {
        background(ImageProvider(R.drawable.widget_background), colorFilter = ColorFilter.tint(color))
    }

/** Explicit broadcast to app.drivereader.driving.ActionReceiver, which calls DrivingModeController. */
internal fun broadcast(ctx: Context, action: String, configure: (Intent.() -> Unit)? = null): Action {
    val intent = Actions.intent(ctx, action)
    configure?.invoke(intent)
    return actionSendBroadcast(intent)
}

/** Round icon button (circle drawable, so it stays round on every Android version). */
@Composable
internal fun RoundIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: Action,
    container: ColorProvider,
    content: ColorProvider,
    modifier: GlanceModifier = GlanceModifier,
    size: Dp = 40.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .background(ImageProvider(R.drawable.widget_circle), colorFilter = ColorFilter.tint(container))
            .clickable(onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(icon),
            contentDescription = null,
            colorFilter = ColorFilter.tint(content),
            modifier = GlanceModifier.size(size * 0.5f),
        )
    }
}

/** Pill shaped button with an icon and a short label. */
@Composable
internal fun PillButton(
    @DrawableRes icon: Int,
    label: String,
    contentDescription: String,
    onClick: Action,
    container: ColorProvider,
    content: ColorProvider,
    modifier: GlanceModifier = GlanceModifier,
    height: Dp = 36.dp,
) {
    Row(
        modifier = modifier
            .height(height)
            .background(ImageProvider(R.drawable.widget_pill), colorFilter = ColorFilter.tint(container))
            .clickable(onClick)
            .padding(horizontal = 10.dp)
            .semantics { this.contentDescription = contentDescription },
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            provider = ImageProvider(icon),
            contentDescription = null,
            colorFilter = ColorFilter.tint(content),
            modifier = GlanceModifier.size(18.dp),
        )
        Spacer(GlanceModifier.width(6.dp))
        Text(
            text = label,
            maxLines = 1,
            style = TextStyle(color = content, fontSize = 13.sp, fontWeight = FontWeight.Medium),
        )
    }
}
