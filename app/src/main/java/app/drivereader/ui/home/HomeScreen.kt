package app.drivereader.ui.home

import android.text.format.DateFormat
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ChecklistRtl
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.drivereader.R
import app.drivereader.core.Actions
import app.drivereader.core.DrivingState
import app.drivereader.core.Settings
import app.drivereader.driving.DrivingModeController
import app.drivereader.ui.components.BannerCard
import app.drivereader.ui.components.DriveReaderTopBar
import app.drivereader.ui.components.NavigationRow
import app.drivereader.ui.system.SystemStatus
import app.drivereader.ui.system.rememberIsPaused
import app.drivereader.ui.system.rememberResumeTick
import app.drivereader.ui.system.rememberTestVoice
import java.util.Date

/** Everything the home screen shows. */
data class HomeUiState(
    val drivingOn: Boolean,
    val paused: Boolean,
    /** Formatted local time the pause ends, when [paused]. */
    val pausedUntilText: String?,
    val lastSpoken: String?,
    val hasNotificationAccess: Boolean,
    val notificationsEnabled: Boolean,
)

/** Stateful entry point: reads driving state and system status, routes actions to the controller. */
@Composable
fun HomeRoute(
    onOpenApps: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSetup: () -> Unit,
) {
    val context = LocalContext.current
    val snapshot by DrivingState.snapshot.collectAsStateWithLifecycle()
    val resumeTick = rememberResumeTick()
    val hasAccess = remember(resumeTick) { SystemStatus.hasNotificationAccess(context) }
    val notificationsEnabled = remember(resumeTick) { SystemStatus.notificationsEnabled(context) }
    val pauseRunning = rememberIsPaused(snapshot.pausedUntil, resumeTick)
    val paused = snapshot.on && pauseRunning
    val pausedUntilText = remember(snapshot.pausedUntil, paused) {
        if (paused) DateFormat.getTimeFormat(context).format(Date(snapshot.pausedUntil)) else null
    }
    val voice = rememberTestVoice()
    val testText = stringResource(R.string.ui_test_voice_text)

    HomeScreen(
        state = HomeUiState(
            drivingOn = snapshot.on,
            paused = paused,
            pausedUntilText = pausedUntilText,
            lastSpoken = snapshot.lastSpoken,
            hasNotificationAccess = hasAccess,
            notificationsEnabled = notificationsEnabled,
        ),
        onDrivingModeChange = { on -> DrivingModeController.setEnabled(context, on) },
        onPause = { DrivingModeController.pause(context, Actions.DEFAULT_PAUSE_MINUTES) },
        onResume = { DrivingModeController.resume(context) },
        onTestVoice = { voice.speak(testText, Settings.speechRate(context)) },
        onOpenApps = onOpenApps,
        onOpenSettings = onOpenSettings,
        onOpenSetup = onOpenSetup,
        onOpenNotificationSettings = { SystemStatus.openAppNotificationSettings(context) },
    )
}

/** Stateless home screen. */
@Composable
fun HomeScreen(
    state: HomeUiState,
    onDrivingModeChange: (Boolean) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onTestVoice: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSetup: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
) {
    Scaffold(
        topBar = {
            DriveReaderTopBar(
                title = stringResource(R.string.app_name),
                onBack = null,
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.ui_settings_title))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (!state.hasNotificationAccess) {
                BannerCard(
                    icon = Icons.Filled.Warning,
                    title = stringResource(R.string.ui_home_access_banner_title),
                    message = stringResource(R.string.ui_home_access_banner_text),
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ) {
                    FilledTonalButton(onClick = onOpenSetup) { Text(stringResource(R.string.ui_home_access_banner_action)) }
                }
            } else if (state.drivingOn && !state.notificationsEnabled) {
                BannerCard(
                    icon = Icons.Filled.NotificationsOff,
                    title = stringResource(R.string.ui_home_notif_banner_title),
                    message = stringResource(R.string.ui_home_notif_banner_text),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    TextButton(onClick = onOpenNotificationSettings) { Text(stringResource(R.string.ui_open_settings)) }
                }
            }

            DrivingModeCard(
                on = state.drivingOn,
                paused = state.paused,
                pausedUntilText = state.pausedUntilText,
                onCheckedChange = onDrivingModeChange,
            )

            if (state.drivingOn) {
                if (state.paused) {
                    FilledTonalButton(onClick = onResume, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text(stringResource(R.string.ui_home_resume))
                    }
                } else {
                    OutlinedButton(onClick = onPause, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.Pause, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text(stringResource(R.string.ui_home_pause, Actions.DEFAULT_PAUSE_MINUTES))
                    }
                }
            }

            LastMessageCard(state.lastSpoken)

            FilledTonalButton(onClick = onTestVoice, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.ui_test_voice))
            }

            ElevatedCard(Modifier.fillMaxWidth()) {
                NavigationRow(
                    icon = Icons.Filled.Apps,
                    title = stringResource(R.string.ui_apps_title),
                    subtitle = stringResource(R.string.ui_home_apps_subtitle),
                    onClick = onOpenApps,
                )
                NavigationRow(
                    icon = Icons.Filled.Settings,
                    title = stringResource(R.string.ui_settings_title),
                    subtitle = stringResource(R.string.ui_home_settings_subtitle),
                    onClick = onOpenSettings,
                )
                NavigationRow(
                    icon = Icons.Filled.ChecklistRtl,
                    title = stringResource(R.string.ui_setup_title),
                    subtitle = stringResource(R.string.ui_home_setup_subtitle),
                    onClick = onOpenSetup,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** The big driving mode switch. The whole card is one large touch target. */
@Composable
private fun DrivingModeCard(
    on: Boolean,
    paused: Boolean,
    pausedUntilText: String?,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        targetValue = when {
            on && !paused -> colors.primaryContainer
            on -> colors.tertiaryContainer
            else -> colors.surfaceContainerHigh
        },
        label = "drivingCardColor",
    )
    val content = when {
        on && !paused -> colors.onPrimaryContainer
        on -> colors.onTertiaryContainer
        else -> colors.onSurface
    }
    val status = when {
        !on -> stringResource(R.string.ui_status_off)
        paused && pausedUntilText != null -> stringResource(R.string.ui_status_paused_until, pausedUntilText)
        else -> stringResource(R.string.ui_status_on)
    }
    val title = stringResource(R.string.ui_driving_mode)

    Card(
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 160.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 160.dp)
                .toggleable(value = on, role = Role.Switch, onValueChange = onCheckedChange)
                .semantics {
                    contentDescription = title
                    stateDescription = status
                }
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.DirectionsCar,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(4.dp))
                Text(status, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(if (on) R.string.ui_driving_mode_hint_on else R.string.ui_driving_mode_hint_off),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = on, onCheckedChange = null)
        }
    }
}

@Composable
private fun LastMessageCard(lastSpoken: String?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                stringResource(R.string.ui_last_message),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = lastSpoken ?: stringResource(R.string.ui_last_message_none),
                style = MaterialTheme.typography.bodyLarge,
                color = if (lastSpoken == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
