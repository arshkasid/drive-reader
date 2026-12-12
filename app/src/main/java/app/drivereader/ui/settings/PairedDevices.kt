package app.drivereader.ui.settings

import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothManager
import android.content.Context
import android.util.Log
import app.drivereader.ui.system.SystemStatus

/** A bonded (paired) Bluetooth device. */
data class PairedDevice(
    val address: String,
    val name: String,
    /** Reports itself as car audio or a hands-free kit. */
    val looksLikeCar: Boolean,
)

/** Why the paired device list may be unavailable. */
enum class BluetoothAvailability { UNSUPPORTED, NEEDS_PERMISSION, OFF, READY }

data class PairedDevicesResult(val availability: BluetoothAvailability, val devices: List<PairedDevice>)

object PairedDevices {
    private const val TAG = "DriveReaderBt"

    /** Lists bonded devices, likely car devices first. Safe on every API level 26 to 35. */
    @SuppressLint("MissingPermission") // BLUETOOTH_CONNECT is checked via SystemStatus right below.
    fun load(ctx: Context): PairedDevicesResult {
        val adapter = ctx.getSystemService(BluetoothManager::class.java)?.adapter
            ?: return PairedDevicesResult(BluetoothAvailability.UNSUPPORTED, emptyList())
        if (!SystemStatus.hasBluetoothConnect(ctx)) {
            return PairedDevicesResult(BluetoothAvailability.NEEDS_PERMISSION, emptyList())
        }
        return try {
            if (!adapter.isEnabled) {
                return PairedDevicesResult(BluetoothAvailability.OFF, emptyList())
            }
            val devices = adapter.bondedDevices.orEmpty().mapNotNull { device ->
                val address = device.address ?: return@mapNotNull null
                val deviceClass = device.bluetoothClass?.deviceClass
                PairedDevice(
                    address = address,
                    name = device.name?.takeIf { it.isNotBlank() } ?: address,
                    looksLikeCar = deviceClass == BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO ||
                        deviceClass == BluetoothClass.Device.AUDIO_VIDEO_HANDSFREE,
                )
            }
            PairedDevicesResult(BluetoothAvailability.READY, sortDevices(devices))
        } catch (e: SecurityException) {
            Log.w(TAG, "Bluetooth permission missing", e)
            PairedDevicesResult(BluetoothAvailability.NEEDS_PERMISSION, emptyList())
        }
    }

    /** Likely car devices first, then by name. */
    fun sortDevices(devices: List<PairedDevice>): List<PairedDevice> =
        devices.sortedWith(
            compareBy<PairedDevice> { if (it.looksLikeCar) 0 else 1 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                .thenBy { it.address },
        )
}
