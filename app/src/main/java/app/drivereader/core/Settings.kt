package app.drivereader.core

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Maximum spoken length of one message body. */
enum class MaxLength(val chars: Int) { SHORT(120), MEDIUM(250), LONG(500) }

/** What to do with messages that look like source code. */
enum class CodeHandling { SAY_SNIPPET, READ_ANYWAY }

/**
 * User settings, stored in the "settings" SharedPreferences file.
 * Every write bumps [changes] so Compose screens can recompose.
 */
object Settings {
    private const val PREFS = "settings"

    private const val KEY_MODE_PREFIX = "mode_"
    private const val KEY_MAX_LENGTH = "max_length"
    private const val KEY_CODE_HANDLING = "code_handling"
    private const val KEY_SPEECH_RATE = "speech_rate"
    private const val KEY_HIDE_CODES = "hide_codes"
    private const val KEY_ONLY_WITH_HEADPHONES = "only_with_headphones"
    private const val KEY_AUTO_START_WITH_CAR = "auto_start_with_car"
    private const val KEY_CAR_ADDRESS = "car_device_address"
    private const val KEY_CAR_NAME = "car_device_name"
    private const val KEY_DEFAULTS_APPLIED = "defaults_applied"

    val DEFAULT_MODE: ReadMode = ReadMode.ANNOUNCE
    val DEFAULT_MAX_LENGTH: MaxLength = MaxLength.MEDIUM
    val DEFAULT_CODE_HANDLING: CodeHandling = CodeHandling.SAY_SNIPPET
    const val DEFAULT_SPEECH_RATE: Float = 1.0f
    const val MIN_SPEECH_RATE: Float = 0.5f
    const val MAX_SPEECH_RATE: Float = 2.0f

    /** Messaging and phone apps that are set to [ReadMode.FULL] on first launch. */
    val DEFAULT_FULL_PACKAGES: List<String> = listOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "org.telegram.messenger",
        "org.thoughtcrime.securesms",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
    )

    private val _changes = MutableStateFlow(0)

    /** Version counter, bumped on every write. */
    val changes: StateFlow<Int> = _changes.asStateFlow()

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private inline fun write(ctx: Context, block: SharedPreferences.Editor.() -> Unit) {
        prefs(ctx).edit().apply(block).apply()
        _changes.update { it + 1 }
    }

    private inline fun <reified T : Enum<T>> readEnum(ctx: Context, key: String, default: T): T {
        val raw = prefs(ctx).getString(key, null) ?: return default
        return enumValues<T>().firstOrNull { it.name == raw } ?: default
    }

    // Per-app read mode

    fun mode(ctx: Context, pkg: String): ReadMode =
        readEnum(ctx, KEY_MODE_PREFIX + pkg, DEFAULT_MODE)

    fun setMode(ctx: Context, pkg: String, mode: ReadMode) =
        write(ctx) { putString(KEY_MODE_PREFIX + pkg, mode.name) }

    // Max length

    fun maxLength(ctx: Context): MaxLength = readEnum(ctx, KEY_MAX_LENGTH, DEFAULT_MAX_LENGTH)

    fun setMaxLength(ctx: Context, value: MaxLength) =
        write(ctx) { putString(KEY_MAX_LENGTH, value.name) }

    // Code handling

    fun codeHandling(ctx: Context): CodeHandling =
        readEnum(ctx, KEY_CODE_HANDLING, DEFAULT_CODE_HANDLING)

    fun setCodeHandling(ctx: Context, value: CodeHandling) =
        write(ctx) { putString(KEY_CODE_HANDLING, value.name) }

    // Speech rate (0.5 .. 2.0)

    fun speechRate(ctx: Context): Float =
        prefs(ctx).getFloat(KEY_SPEECH_RATE, DEFAULT_SPEECH_RATE)
            .coerceIn(MIN_SPEECH_RATE, MAX_SPEECH_RATE)

    fun setSpeechRate(ctx: Context, rate: Float) =
        write(ctx) { putFloat(KEY_SPEECH_RATE, rate.coerceIn(MIN_SPEECH_RATE, MAX_SPEECH_RATE)) }

    // Hide verification (OTP) codes

    fun hideCodes(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_HIDE_CODES, true)

    fun setHideCodes(ctx: Context, value: Boolean) =
        write(ctx) { putBoolean(KEY_HIDE_CODES, value) }

    // Only read with headphones

    fun onlyWithHeadphones(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_ONLY_WITH_HEADPHONES, false)

    fun setOnlyWithHeadphones(ctx: Context, value: Boolean) =
        write(ctx) { putBoolean(KEY_ONLY_WITH_HEADPHONES, value) }

    // Auto start with car Bluetooth

    fun autoStartWithCar(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_AUTO_START_WITH_CAR, true)

    fun setAutoStartWithCar(ctx: Context, value: Boolean) =
        write(ctx) { putBoolean(KEY_AUTO_START_WITH_CAR, value) }

    // Car Bluetooth device

    fun carDeviceAddress(ctx: Context): String? = prefs(ctx).getString(KEY_CAR_ADDRESS, null)

    fun carDeviceName(ctx: Context): String? = prefs(ctx).getString(KEY_CAR_NAME, null)

    fun setCarDevice(ctx: Context, address: String?, name: String?) = write(ctx) {
        if (address == null) remove(KEY_CAR_ADDRESS) else putString(KEY_CAR_ADDRESS, address)
        if (name == null) remove(KEY_CAR_NAME) else putString(KEY_CAR_NAME, name)
    }

    // First run defaults

    /** On the very first call, sets [ReadMode.FULL] for well known messaging and phone apps. */
    @Synchronized
    fun applyDefaultsIfNeeded(ctx: Context) {
        val p = prefs(ctx)
        if (p.getBoolean(KEY_DEFAULTS_APPLIED, false)) return
        write(ctx) {
            for (pkg in DEFAULT_FULL_PACKAGES) {
                if (!p.contains(KEY_MODE_PREFIX + pkg)) {
                    putString(KEY_MODE_PREFIX + pkg, ReadMode.FULL.name)
                }
            }
            putBoolean(KEY_DEFAULTS_APPLIED, true)
        }
    }
}
