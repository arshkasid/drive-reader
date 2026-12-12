package app.drivereader.ui.setup

import android.Manifest
import android.annotation.SuppressLint
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.drivereader.R
import app.drivereader.ui.components.DriveReaderTopBar
import app.drivereader.ui.system.SystemStatus
import app.drivereader.ui.system.rememberResumeTick
import app.drivereader.ui.system.rememberRuntimePermission

/** Status of one setup step. */
enum class StepStatus { DONE, NEEDED, OPTIONAL }

/** Live status of every setup step. */
data class SetupUiState(
    val notificationAccess: Boolean,
    val notificationsEnabled: Boolean,
    /** POST_NOTIFICATIONS exists as a runtime permission on this Android version. */
    val notificationsIsRuntime: Boolean,
    /** The notification permission dialog will not show again; the button opens app info. */
    val notificationsBlocked: Boolean,
    val bluetoothGranted: Boolean,
    /** BLUETOOTH_CONNECT exists as a runtime permission on this Android version. */
    val bluetoothIsRuntime: Boolean,
    /** The Bluetooth permission dialog will not show again; the button opens app info. */
    val bluetoothBlocked: Boolean,
    val batteryUnrestricted: Boolean,
    /** Android 13+ may block notification access for sideloaded apps ("restricted settings"). */
    val showRestrictedSettingsHint: Boolean,
)

/**
 * Stateful setup flow. Re-checks every step whenever the screen resumes, so the cards update
 * as soon as the user comes back from a system settings page.
 */
@SuppressLint("InlinedApi") // Permission names are plain strings; rememberRuntimePermission checks the SDK level.
@Composable
fun SetupRoute(onBack: (() -> Unit)?, onFinish: () -> Unit) {
    val context = LocalContext.current
    val tick = rememberResumeTick()
    val notificationAccess = remember(tick) { SystemStatus.hasNotificationAccess(context) }
    val notificationsEnabled = remember(tick) { SystemStatus.notificationsEnabled(context) }
    val battery = remember(tick) { SystemStatus.isIgnoringBatteryOptimizations(context) }
    val postNotifications = rememberRuntimePermission(
        permission = Manifest.permission.POST_NOTIFICATIONS,
        sinceSdk = Build.VERSION_CODES.TIRAMISU,
        resumeTick = tick,
    )
    val bluetooth = rememberRuntimePermission(
        permission = Manifest.permission.BLUETOOTH_CONNECT,
        sinceSdk = Build.VERSION_CODES.S,
        resumeTick = tick,
    )

    SetupScreen(
        state = SetupUiState(
            notificationAccess = notificationAccess,
            notificationsEnabled = notificationsEnabled && postNotifications.isGranted,
            notificationsIsRuntime = postNotifications.isRuntime,
            notificationsBlocked = postNotifications.isBlocked,
            bluetoothGranted = bluetooth.isGranted,
            bluetoothIsRuntime = bluetooth.isRuntime,
            bluetoothBlocked = bluetooth.isBlocked,
            batteryUnrestricted = battery,
            showRestrictedSettingsHint = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
        ),
        onOpenNotificationAccess = { SystemStatus.openNotificationAccessSettings(context) },
        onOpenAppInfo = { SystemStatus.openAppDetails(context) },
        onAllowNotifications = {
            // Permission first (Android 13+); if it is granted but notifications are switched
            // off for the app, only the system page can turn them back on.
            if (!postNotifications.isGranted) postNotifications.request()
            else SystemStatus.openAppNotificationSettings(context)
        },
        onAllowBluetooth = { bluetooth.request() },
        onOpenBatterySettings = { SystemStatus.openBatteryOptimizationSettings(context) },
        onBack = onBack,
        onFinish = onFinish,
    )
}

/** Stateless setup screen. */
@Composable
fun SetupScreen(
    state: SetupUiState,
    onOpenNotificationAccess: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onAllowNotifications: () -> Unit,
    onAllowBluetooth: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onBack: (() -> Unit)?,
    onFinish: () -> Unit,
) {
    Scaffold(
        topBar = { DriveReaderTopBar(title = stringResource(R.string.ui_setup_title), onBack = onBack) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.ui_setup_intro),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            StepCard(
                number = 1,
                title = stringResource(R.string.ui_setup_access_title),
                description = stringResource(R.string.ui_setup_access_text),
                status = if (state.notificationAccess) StepStatus.DONE else StepStatus.NEEDED,
                actionLabel = stringResource(R.string.ui_setup_access_action),
                onAction = onOpenNotificationAccess,
            ) {
                if (!state.notificationAccess && state.showRestrictedSettingsHint) {
                    Text(
                        stringResource(R.string.ui_setup_access_restricted_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = onOpenAppInfo) { Text(stringResource(R.string.ui_open_app_info)) }
                }
            }

            StepCard(
                number = 2,
                title = stringResource(R.string.ui_setup_notif_title),
                description = stringResource(R.string.ui_setup_notif_text),
                status = if (state.notificationsEnabled) StepStatus.DONE else StepStatus.NEEDED,
                actionLabel = stringResource(
                    when {
                        state.notificationsBlocked -> R.string.ui_open_app_info
                        state.notificationsIsRuntime -> R.string.ui_allow
                        else -> R.string.ui_open_settings
                    },
                ),
                onAction = onAllowNotifications,
            )

            StepCard(
                number = 3,
                title = stringResource(R.string.ui_setup_bt_title),
                description = stringResource(
                    if (state.bluetoothIsRuntime) R.string.ui_setup_bt_text else R.string.ui_setup_bt_text_legacy,
                ),
                status = if (state.bluetoothGranted) StepStatus.DONE else StepStatus.OPTIONAL,
                actionLabel = stringResource(if (state.bluetoothBlocked) R.string.ui_open_app_info else R.string.ui_allow),
                onAction = onAllowBluetooth,
            )

            StepCard(
                number = 4,
                title = stringResource(R.string.ui_setup_battery_title),
                description = stringResource(R.string.ui_setup_battery_text),
                status = if (state.batteryUnrestricted) StepStatus.DONE else StepStatus.OPTIONAL,
                actionLabel = stringResource(R.string.ui_open_settings),
                onAction = onOpenBatterySettings,
            )

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onFinish,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(
                    stringResource(
                        if (state.notificationAccess) R.string.ui_setup_done else R.string.ui_setup_later,
                    ),
                )
            }
            if (!state.notificationAccess) {
                Text(
                    stringResource(R.string.ui_setup_later_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** One numbered step with a live status line and an action button (hidden once done). */
@Composable
private fun StepCard(
    number: Int,
    title: String,
    description: String,
    status: StepStatus,
    actionLabel: String,
    onAction: () -> Unit,
    extra: @Composable () -> Unit = {},
) {
    val done = status == StepStatus.DONE
    val body: @Composable () -> Unit = {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StepBadge(number = number, done = done)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = stringResource(
                            when (status) {
                                StepStatus.DONE -> R.string.ui_step_done
                                StepStatus.NEEDED -> R.string.ui_step_needed
                                StepStatus.OPTIONAL -> R.string.ui_step_optional
                            },
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = when (status) {
                            StepStatus.DONE -> MaterialTheme.colorScheme.primary
                            StepStatus.NEEDED -> MaterialTheme.colorScheme.error
                            StepStatus.OPTIONAL -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
            Text(description, style = MaterialTheme.typography.bodyMedium)
            extra()
            if (!done) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    FilledTonalButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(actionLabel)
                    }
                }
            }
        }
    }
    if (status == StepStatus.NEEDED) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        ) { body() }
    } else {
        OutlinedCard(modifier = Modifier.fillMaxWidth()) { body() }
    }
}

@Composable
private fun StepBadge(number: Int, done: Boolean) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(32.dp)
            .background(if (done) colors.primary else colors.secondaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (done) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(20.dp))
        } else {
            Text(number.toString(), style = MaterialTheme.typography.labelLarge, color = colors.onSecondaryContainer)
        }
    }
}
