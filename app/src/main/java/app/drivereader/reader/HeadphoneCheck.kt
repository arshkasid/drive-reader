package app.drivereader.reader

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build

/**
 * Tells whether audio would go to a private output (earbuds, headset, hearing aids or a
 * Bluetooth car kit) rather than the phone speaker.
 */
object HeadphoneCheck {

    fun isHeadphoneConnected(context: Context): Boolean {
        val am = context.applicationContext.getSystemService(AudioManager::class.java) ?: return false
        return try {
            am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { isHeadphoneType(it.type) }
        } catch (e: RuntimeException) {
            false
        }
    }

    /** True for output device types that count as headphones on this API level. */
    fun isHeadphoneType(type: Int, sdkInt: Int = Build.VERSION.SDK_INT): Boolean = when (type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        -> true
        TYPE_HEARING_AID -> sdkInt >= Build.VERSION_CODES.P
        TYPE_BLE_HEADSET, TYPE_BLE_SPEAKER -> sdkInt >= Build.VERSION_CODES.S
        TYPE_BLE_BROADCAST -> sdkInt >= Build.VERSION_CODES.TIRAMISU
        else -> false
    }

    // AudioDeviceInfo constants added after minSdk, kept local so older API levels never
    // reference them.

    /** TYPE_HEARING_AID (API 28): Bluetooth hearing aids (ASHA). */
    private const val TYPE_HEARING_AID = 23

    /** TYPE_BLE_HEADSET (API 31). */
    private const val TYPE_BLE_HEADSET = 26

    /** TYPE_BLE_SPEAKER (API 31): LE Audio speakers, including some car head units. */
    private const val TYPE_BLE_SPEAKER = 27

    /** TYPE_BLE_BROADCAST (API 33): LE Audio broadcast to earbuds or hearing aids. */
    private const val TYPE_BLE_BROADCAST = 30
}
