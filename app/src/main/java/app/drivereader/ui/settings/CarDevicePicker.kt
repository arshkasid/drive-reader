package app.drivereader.ui.settings

import android.Manifest
import android.annotation.SuppressLint
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.drivereader.R
import app.drivereader.ui.system.SystemStatus
import app.drivereader.ui.system.rememberResumeTick
import app.drivereader.ui.system.rememberRuntimePermission
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Dialog listing paired Bluetooth devices. Asks for BLUETOOTH_CONNECT on Android 12+ first.
 * [onSelect] gets (null, null) for "No car".
 */
@SuppressLint("InlinedApi") // Permission name is a plain string; rememberRuntimePermission checks the SDK level.
@Composable
fun CarDevicePickerDialog(
    currentAddress: String?,
    onSelect: (address: String?, name: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val tick = rememberResumeTick()
    val permission = rememberRuntimePermission(
        permission = Manifest.permission.BLUETOOTH_CONNECT,
        sinceSdk = Build.VERSION_CODES.S,
        resumeTick = tick,
    )
    val result by produceState<PairedDevicesResult?>(initialValue = null, tick, permission.isGranted) {
        value = withContext(Dispatchers.IO) { PairedDevices.load(context) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.DirectionsCar, contentDescription = null) },
        title = { Text(stringResource(R.string.ui_car_picker_title)) },
        text = {
            val current = result
            when {
                current == null -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                current.availability == BluetoothAvailability.UNSUPPORTED ->
                    Text(stringResource(R.string.ui_car_picker_unsupported))
                current.availability == BluetoothAvailability.NEEDS_PERMISSION -> Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(R.string.ui_car_picker_permission))
                    FilledTonalButton(onClick = { permission.request() }) {
                        Text(
                            stringResource(
                                if (permission.isBlocked) R.string.ui_open_app_info else R.string.ui_allow,
                            ),
                        )
                    }
                }
                current.availability == BluetoothAvailability.OFF -> Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(R.string.ui_car_picker_bt_off))
                    FilledTonalButton(onClick = { SystemStatus.openBluetoothSettings(context) }) {
                        Text(stringResource(R.string.ui_car_picker_open_bt))
                    }
                }
                else -> DeviceList(
                    devices = current.devices,
                    currentAddress = currentAddress,
                    onSelect = onSelect,
                    onOpenBluetoothSettings = { SystemStatus.openBluetoothSettings(context) },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.ui_cancel)) }
        },
    )
}

@Composable
private fun DeviceList(
    devices: List<PairedDevice>,
    currentAddress: String?,
    onSelect: (String?, String?) -> Unit,
    onOpenBluetoothSettings: () -> Unit,
) {
    Column {
        if (devices.isEmpty()) {
            Text(stringResource(R.string.ui_car_picker_empty))
            TextButton(onClick = onOpenBluetoothSettings) { Text(stringResource(R.string.ui_car_picker_open_bt)) }
            return@Column
        }
        LazyColumn(
            modifier = Modifier
                .heightIn(max = 360.dp)
                .selectableGroup(),
        ) {
            item(key = "none") {
                DeviceRow(
                    name = stringResource(R.string.ui_car_none),
                    looksLikeCar = false,
                    showIcon = false,
                    selected = currentAddress == null,
                    onClick = { onSelect(null, null) },
                )
            }
            items(devices, key = { it.address }) { device ->
                DeviceRow(
                    name = device.name,
                    looksLikeCar = device.looksLikeCar,
                    showIcon = true,
                    selected = device.address.equals(currentAddress, ignoreCase = true),
                    onClick = { onSelect(device.address, device.name) },
                )
            }
        }
    }
}

@Composable
private fun DeviceRow(
    name: String,
    looksLikeCar: Boolean,
    showIcon: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        if (showIcon) {
            Icon(
                if (looksLikeCar) Icons.Filled.DirectionsCar else Icons.Filled.Bluetooth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(12.dp))
        }
        Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
    }
}
