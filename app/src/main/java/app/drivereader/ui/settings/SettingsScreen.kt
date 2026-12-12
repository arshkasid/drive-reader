package app.drivereader.ui.settings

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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ChecklistRtl
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.drivereader.R
import app.drivereader.core.CodeHandling
import app.drivereader.core.MaxLength
import app.drivereader.core.Settings
import app.drivereader.ui.components.DriveReaderTopBar
import app.drivereader.ui.components.NavigationRow
import app.drivereader.ui.components.SectionHeader
import app.drivereader.ui.components.SwitchRow
import app.drivereader.ui.system.SystemStatus
import app.drivereader.ui.system.rememberResumeTick
import app.drivereader.ui.system.rememberTestVoice
import kotlin.math.roundToInt

/** Everything the Settings screen shows. */
data class SettingsUiState(
    val maxLength: MaxLength,
    val codeHandling: CodeHandling,
    val speechRate: Float,
    val hideCodes: Boolean,
    val onlyWithHeadphones: Boolean,
    val autoStartWithCar: Boolean,
    val carName: String?,
    val carAddress: String?,
    val notificationAccess: Boolean,
)

/** Stateful Settings screen: reads core Settings, writes changes straight back. */
@Composable
fun SettingsRoute(onBack: () -> Unit, onOpenApps: () -> Unit, onOpenSetup: () -> Unit) {
    val context = LocalContext.current
    val version by Settings.changes.collectAsStateWithLifecycle()
    val tick = rememberResumeTick()
    val notificationAccess = remember(tick) { SystemStatus.hasNotificationAccess(context) }
    val state = remember(version, notificationAccess) {
        SettingsUiState(
            maxLength = Settings.maxLength(context),
            codeHandling = Settings.codeHandling(context),
            speechRate = Settings.speechRate(context),
            hideCodes = Settings.hideCodes(context),
            onlyWithHeadphones = Settings.onlyWithHeadphones(context),
            autoStartWithCar = Settings.autoStartWithCar(context),
            carName = Settings.carDeviceName(context),
            carAddress = Settings.carDeviceAddress(context),
            notificationAccess = notificationAccess,
        )
    }
    val voice = rememberTestVoice()
    val previewText = stringResource(R.string.ui_speed_preview_text)
    var showCarPicker by rememberSaveable { mutableStateOf(false) }

    SettingsScreen(
        state = state,
        onMaxLengthChange = { Settings.setMaxLength(context, it) },
        onCodeHandlingChange = { Settings.setCodeHandling(context, it) },
        onSpeechRateChange = { Settings.setSpeechRate(context, it) },
        onPreviewSpeech = { rate -> voice.speak(previewText, rate) },
        onHideCodesChange = { Settings.setHideCodes(context, it) },
        onOnlyWithHeadphonesChange = { Settings.setOnlyWithHeadphones(context, it) },
        onAutoStartWithCarChange = { Settings.setAutoStartWithCar(context, it) },
        onPickCar = { showCarPicker = true },
        onOpenApps = onOpenApps,
        onOpenNotificationAccess = { SystemStatus.openNotificationAccessSettings(context) },
        onOpenSetup = onOpenSetup,
        onBack = onBack,
    )

    if (showCarPicker) {
        CarDevicePickerDialog(
            currentAddress = state.carAddress,
            onSelect = { address, name ->
                Settings.setCarDevice(context, address, name)
                showCarPicker = false
            },
            onDismiss = { showCarPicker = false },
        )
    }
}

/** Stateless Settings screen. */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onMaxLengthChange: (MaxLength) -> Unit,
    onCodeHandlingChange: (CodeHandling) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onPreviewSpeech: (Float) -> Unit,
    onHideCodesChange: (Boolean) -> Unit,
    onOnlyWithHeadphonesChange: (Boolean) -> Unit,
    onAutoStartWithCarChange: (Boolean) -> Unit,
    onPickCar: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onOpenSetup: () -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = { DriveReaderTopBar(title = stringResource(R.string.ui_settings_title), onBack = onBack) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            SectionHeader(stringResource(R.string.ui_section_reading))
            MaxLengthSetting(state.maxLength, onMaxLengthChange)
            CodeHandlingSetting(state.codeHandling, onCodeHandlingChange)
            SwitchRow(
                icon = Icons.Filled.Password,
                title = stringResource(R.string.ui_hide_codes),
                subtitle = stringResource(R.string.ui_hide_codes_text),
                checked = state.hideCodes,
                onCheckedChange = onHideCodesChange,
            )
            SwitchRow(
                icon = Icons.Filled.Headphones,
                title = stringResource(R.string.ui_only_headphones),
                subtitle = stringResource(R.string.ui_only_headphones_text),
                checked = state.onlyWithHeadphones,
                onCheckedChange = onOnlyWithHeadphonesChange,
            )

            HorizontalDivider(Modifier.padding(top = 8.dp))
            SectionHeader(stringResource(R.string.ui_section_voice))
            SpeechRateSetting(state.speechRate, onSpeechRateChange, onPreviewSpeech)

            HorizontalDivider(Modifier.padding(top = 8.dp))
            SectionHeader(stringResource(R.string.ui_section_car))
            NavigationRow(
                icon = Icons.Filled.DirectionsCar,
                title = stringResource(R.string.ui_car_device),
                subtitle = state.carName ?: state.carAddress ?: stringResource(R.string.ui_car_device_none),
                onClick = onPickCar,
            )
            SwitchRow(
                icon = Icons.Filled.PowerSettingsNew,
                title = stringResource(R.string.ui_auto_start),
                subtitle = stringResource(
                    if (state.carAddress == null) R.string.ui_auto_start_text_no_car else R.string.ui_auto_start_text,
                ),
                checked = state.autoStartWithCar,
                onCheckedChange = onAutoStartWithCarChange,
            )

            HorizontalDivider(Modifier.padding(top = 8.dp))
            SectionHeader(stringResource(R.string.ui_section_apps_access))
            NavigationRow(
                icon = Icons.Filled.Apps,
                title = stringResource(R.string.ui_apps_title),
                subtitle = stringResource(R.string.ui_home_apps_subtitle),
                onClick = onOpenApps,
            )
            NavigationRow(
                icon = Icons.Filled.NotificationsActive,
                title = stringResource(R.string.ui_notification_access),
                subtitle = stringResource(
                    if (state.notificationAccess) R.string.ui_notification_access_on else R.string.ui_notification_access_off,
                ),
                onClick = onOpenNotificationAccess,
            )
            NavigationRow(
                icon = Icons.Filled.ChecklistRtl,
                title = stringResource(R.string.ui_setup_title),
                subtitle = stringResource(R.string.ui_home_setup_subtitle),
                onClick = onOpenSetup,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun MaxLength.labelRes(): Int = when (this) {
    MaxLength.SHORT -> R.string.ui_length_short
    MaxLength.MEDIUM -> R.string.ui_length_medium
    MaxLength.LONG -> R.string.ui_length_long
}

@Composable
private fun MaxLengthSetting(value: MaxLength, onChange: (MaxLength) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(stringResource(R.string.ui_max_length), style = MaterialTheme.typography.bodyLarge)
        Text(
            pluralStringResource(R.plurals.ui_max_length_text, value.chars, value.chars),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        val options = MaxLength.entries
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = option == value,
                    onClick = { onChange(option) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                ) {
                    Text(stringResource(option.labelRes()), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun CodeHandlingSetting(value: CodeHandling, onChange: (CodeHandling) -> Unit) {
    Column(Modifier.padding(top = 8.dp)) {
        Text(
            stringResource(R.string.ui_code_messages),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Text(
            stringResource(R.string.ui_code_messages_text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Column(Modifier.selectableGroup()) {
            CodeHandling.entries.forEach { option ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .selectable(selected = option == value, role = Role.RadioButton, onClick = { onChange(option) })
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = option == value, onClick = null)
                    Spacer(Modifier.width(16.dp))
                    Text(
                        stringResource(
                            when (option) {
                                CodeHandling.SAY_SNIPPET -> R.string.ui_code_say_snippet
                                CodeHandling.READ_ANYWAY -> R.string.ui_code_read_anyway
                            },
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
    }
}

/** Rounds to one decimal, the slider step. */
private fun Float.toRateStep(): Float = (this * 10f).roundToInt() / 10f

@Composable
private fun SpeechRateSetting(
    rate: Float,
    onRateChange: (Float) -> Unit,
    onPreview: (Float) -> Unit,
) {
    // Local slider value while dragging; saved and previewed when the finger lifts.
    var sliderValue by remember(rate) { mutableFloatStateOf(rate) }
    val valueText = stringResource(R.string.ui_speed_value, sliderValue)
    val speedLabel = stringResource(R.string.ui_speed)
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(speedLabel, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = sliderValue,
            onValueChange = { sliderValue = it.toRateStep() },
            onValueChangeFinished = {
                onRateChange(sliderValue)
                onPreview(sliderValue)
            },
            valueRange = Settings.MIN_SPEECH_RATE..Settings.MAX_SPEECH_RATE,
            // 0.5 to 2.0 in 0.1 steps: 15 intervals, 14 stops between the ends.
            steps = 14,
            modifier = Modifier.semantics {
                contentDescription = speedLabel
                stateDescription = valueText
            },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.ui_speed_slow), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.ui_speed_fast), style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { onPreview(sliderValue) }) {
            Icon(
                Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.IconSize),
            )
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.ui_speed_preview))
        }
    }
}

