package com.smartisax.browser.platform

import android.content.Context
import android.provider.Settings
import com.smartisax.browser.controls.BrightnessSettingsGateway
import com.smartisax.browser.controls.QuickControlsContract

internal interface QuickControlsSettingsGateway : BrightnessSettingsGateway {
    fun setAutoBrightnessEnabled(enabled: Boolean)
    fun isLocationEnabled(): Boolean
    fun setLocationEnabled(enabled: Boolean)
    fun isKeepScreenOnEnabled(): Boolean
    fun setKeepScreenOnEnabled(enabled: Boolean)
    fun isProtectEyesEnabled(): Boolean
    fun isReadingModeEnabled(): Boolean
    fun setReadingModeEnabled(enabled: Boolean)
    fun wirelessCastName(): String
    fun isWirelessDisplayEnabled(): Boolean
    fun setWirelessDisplayEnabled(enabled: Boolean)
    fun clearWirelessCastName()
    fun isDndEnabled(): Boolean
    fun setDndEnabled(enabled: Boolean)
    fun isPowerSaveEnabled(): Boolean
    fun synchronizePowerSave(enabled: Boolean)
    fun isVibrateEnabled(): Boolean
    fun setVibrateEnabled(enabled: Boolean)
    fun isMuteEnabled(): Boolean
    fun setMuteEnabled(enabled: Boolean)
    fun isAirplaneModeEnabled(): Boolean
    fun mobileDataFallbackEnabled(): Boolean
    fun autoRotateFallbackEnabled(): Boolean
    fun setAutoRotateFallbackEnabled(enabled: Boolean)
    fun setAirplaneModeEnabled(enabled: Boolean)
    fun isRecorderTileEnabled(): Boolean
    fun isRecorderActionActive(): Boolean
    fun isRecorderExternalMode(): Boolean
}

internal class AndroidQuickControlsSettingsGateway(context: Context) : QuickControlsSettingsGateway {
    private val resolver = context.applicationContext.contentResolver

    override fun brightnessFloat(): Float = Settings.System.getFloat(
        resolver,
        QuickControlsContract.SCREEN_BRIGHTNESS_FLOAT_SETTING,
        0.45f,
    )

    override fun putBrightnessFloat(value: Float): Boolean = Settings.System.putFloat(
        resolver,
        QuickControlsContract.SCREEN_BRIGHTNESS_FLOAT_SETTING,
        value,
    )

    override fun isAutoBrightnessEnabled(): Boolean =
        systemInt(QuickControlsContract.SCREEN_BRIGHTNESS_MODE_SETTING) == 1 ||
            globalInt(QuickControlsContract.SCREEN_BRIGHTNESS_MODE_SETTING) == 1

    override fun setAutoBrightnessEnabled(enabled: Boolean) {
        val value = enabled.intValue
        Settings.System.putInt(resolver, QuickControlsContract.SCREEN_BRIGHTNESS_MODE_SETTING, value)
        Settings.Global.putInt(resolver, QuickControlsContract.SCREEN_BRIGHTNESS_MODE_SETTING, value)
    }

    override fun isLocationEnabled(): Boolean = secureInt(QuickControlsContract.LOCATION_MODE_SETTING) != 0

    override fun setLocationEnabled(enabled: Boolean) {
        Settings.Secure.putInt(resolver, QuickControlsContract.LOCATION_MODE_SETTING, if (enabled) 3 else 0)
    }

    override fun isKeepScreenOnEnabled(): Boolean =
        globalInt(QuickControlsContract.STAY_ON_ALLTIME_SETTING) == 1 ||
            systemInt(QuickControlsContract.SCREEN_OFF_TIMEOUT_SETTING) == Int.MAX_VALUE

    override fun setKeepScreenOnEnabled(enabled: Boolean) {
        if (enabled) {
            val timeout = systemInt(
                QuickControlsContract.SCREEN_OFF_TIMEOUT_SETTING,
                QuickControlsContract.FALLBACK_SCREEN_TIMEOUT,
            )
            if (timeout > 0 && timeout != Int.MAX_VALUE) {
                Settings.Secure.putInt(resolver, QuickControlsContract.SCREEN_OFF_TIMEOUT_BACKUP_SETTING, timeout)
            }
            Settings.Global.putInt(resolver, QuickControlsContract.STAY_ON_ALLTIME_SETTING, 1)
            return
        }
        Settings.Global.putInt(resolver, QuickControlsContract.STAY_ON_ALLTIME_SETTING, 0)
        if (systemInt(QuickControlsContract.SCREEN_OFF_TIMEOUT_SETTING) == Int.MAX_VALUE) {
            val backup = secureInt(
                QuickControlsContract.SCREEN_OFF_TIMEOUT_BACKUP_SETTING,
                QuickControlsContract.FALLBACK_SCREEN_TIMEOUT,
            )
            Settings.System.putInt(resolver, QuickControlsContract.SCREEN_OFF_TIMEOUT_SETTING, backup)
        }
    }

    override fun isProtectEyesEnabled(): Boolean = globalInt(QuickControlsContract.PROTECT_EYES_SETTING) == 1
    override fun isReadingModeEnabled(): Boolean = globalInt(QuickControlsContract.READ_MODE_SETTING) == 1
    override fun setReadingModeEnabled(enabled: Boolean) {
        Settings.Global.putInt(resolver, QuickControlsContract.READ_MODE_SETTING, enabled.intValue)
    }

    override fun wirelessCastName(): String =
        Settings.Global.getString(resolver, QuickControlsContract.WIRELESS_CAST_NAME_SETTING).orEmpty()

    override fun isWirelessDisplayEnabled(): Boolean =
        globalInt(QuickControlsContract.WIFI_DISPLAY_SETTING) == 1

    override fun setWirelessDisplayEnabled(enabled: Boolean) {
        Settings.Global.putInt(resolver, QuickControlsContract.WIFI_DISPLAY_SETTING, enabled.intValue)
    }

    override fun clearWirelessCastName() {
        Settings.Global.putString(resolver, QuickControlsContract.WIRELESS_CAST_NAME_SETTING, null)
    }

    override fun isDndEnabled(): Boolean = secureInt(QuickControlsContract.DND_SETTING) == 1
    override fun setDndEnabled(enabled: Boolean) {
        Settings.Secure.putInt(resolver, QuickControlsContract.DND_SETTING, enabled.intValue)
    }

    override fun isPowerSaveEnabled(): Boolean =
        globalInt(QuickControlsContract.LOW_POWER_SETTING) == 1 ||
            systemInt(QuickControlsContract.LOW_POWER_SETTING) == 1 ||
            globalInt(QuickControlsContract.FEATURE_PHONE_MODE_SETTING) == 1 ||
            systemInt(QuickControlsContract.FEATURE_PHONE_MODE_SETTING) == 1

    override fun synchronizePowerSave(enabled: Boolean) {
        Settings.Global.putInt(resolver, QuickControlsContract.LOW_POWER_SETTING, enabled.intValue)
        Settings.System.putInt(resolver, QuickControlsContract.LOW_POWER_SETTING, enabled.intValue)
        Settings.Global.putInt(resolver, QuickControlsContract.FEATURE_PHONE_MODE_SETTING, 0)
        Settings.System.putInt(resolver, QuickControlsContract.FEATURE_PHONE_MODE_SETTING, 0)
    }

    override fun isVibrateEnabled(): Boolean = globalInt(QuickControlsContract.VIBRATION_SETTING) == 1
    override fun setVibrateEnabled(enabled: Boolean) {
        Settings.Global.putInt(resolver, QuickControlsContract.VIBRATION_SETTING, enabled.intValue)
    }

    override fun isMuteEnabled(): Boolean =
        globalInt(QuickControlsContract.MUTE_SETTING) == 1 || systemInt(QuickControlsContract.MUTE_SETTING) == 1

    override fun setMuteEnabled(enabled: Boolean) {
        Settings.Global.putInt(resolver, QuickControlsContract.MUTE_SETTING, enabled.intValue)
        Settings.System.putInt(resolver, QuickControlsContract.MUTE_SETTING, enabled.intValue)
    }

    override fun isAirplaneModeEnabled(): Boolean = globalInt(QuickControlsContract.AIRPLANE_MODE_SETTING) == 1
    override fun mobileDataFallbackEnabled(): Boolean = globalInt(QuickControlsContract.MOBILE_DATA_SETTING) == 1
    override fun autoRotateFallbackEnabled(): Boolean =
        systemInt(QuickControlsContract.ACCELEROMETER_ROTATION_SETTING) == 1
    override fun setAutoRotateFallbackEnabled(enabled: Boolean) {
        Settings.System.putInt(resolver, QuickControlsContract.ACCELEROMETER_ROTATION_SETTING, enabled.intValue)
    }
    override fun setAirplaneModeEnabled(enabled: Boolean) {
        Settings.Global.putInt(resolver, QuickControlsContract.AIRPLANE_MODE_SETTING, enabled.intValue)
    }

    override fun isRecorderTileEnabled(): Boolean =
        isRecorderActionActive() ||
            globalInt(QuickControlsContract.SCREEN_RECORDER_SHOW_STATUS_SETTING) == 1

    override fun isRecorderActionActive(): Boolean =
        globalInt(QuickControlsContract.SCREEN_RECORDER_STATUS_SETTING) == 1

    override fun isRecorderExternalMode(): Boolean =
        globalInt(QuickControlsContract.SCREEN_RECORDER_EXTERNAL_SETTING) == 1

    private fun globalInt(key: String, default: Int = 0) = Settings.Global.getInt(resolver, key, default)
    private fun systemInt(key: String, default: Int = 0) = Settings.System.getInt(resolver, key, default)
    private fun secureInt(key: String, default: Int = 0) = Settings.Secure.getInt(resolver, key, default)
    private val Boolean.intValue: Int get() = if (this) 1 else 0
}
