package app.drivereader.driving

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import app.drivereader.core.DrivingState
import app.drivereader.core.Settings

/**
 * Turns driving mode on when the chosen car Bluetooth device connects and off when it
 * disconnects (only with "Auto-start with car" enabled). ACL_CONNECTED / ACL_DISCONNECTED are
 * protected system broadcasts and exempt from the implicit broadcast limits, so a manifest
 * receiver works on every supported Android version.
 */
class CarBluetoothReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val connected = when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> true
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> false
            else -> return
        }
        if (!hasBluetoothPermission(context)) return

        val carAddress = Settings.carDeviceAddress(context) ?: return
        if (!Settings.autoStartWithCar(context)) return

        val device = IntentCompat.getParcelableExtra(
            intent,
            BluetoothDevice.EXTRA_DEVICE,
            BluetoothDevice::class.java,
        ) ?: return
        val address = try {
            device.address
        } catch (_: SecurityException) {
            return
        }

        val decision = DrivingLogic.carDecision(
            connected = connected,
            deviceAddress = address,
            carAddress = carAddress,
            autoStartWithCar = true,
            currentlyOn = DrivingState.isOn(context),
        ) ?: return
        DrivingModeController.setEnabled(context, decision)
    }

    private fun hasBluetoothPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED
}
