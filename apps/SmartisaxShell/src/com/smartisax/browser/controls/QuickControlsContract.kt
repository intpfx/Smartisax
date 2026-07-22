package com.smartisax.browser.controls

internal object QuickControlsContract {
    val ORDERED_KEYS: List<String> = listOf(
        "wifi",
        "mobileData",
        "bluetooth",
        "location",
        "autoBrightness",
        "keepScreenOn",
        "protectEyes",
        "readingMode",
        "hotspot",
        "wirelessTnt",
        "autoRotate",
        "dnd",
        "powerSave",
        "vibrate",
        "mute",
        "flashlight",
        "airplane",
        "recordScreen",
        "screenshot",
        "lockScreen",
    )

    val MOMENTARY_KEYS: Set<String> = setOf("screenshot", "lockScreen")

    const val EXIT_SUCCESS = 0
    const val EXIT_REJECTED = 1
    const val EXIT_USAGE = 2
    const val EXIT_TIMEOUT = 124
    const val EXIT_ERROR = 125

    const val BACKEND_NATIVE_SETTINGS = "native-settings"
    const val BACKEND_NATIVE_WIFI = "native-wifi"
    const val BACKEND_NATIVE_TELEPHONY = "native-telephony"
    const val BACKEND_NATIVE_SYSTEMUI_BROADCAST = "native-systemui-broadcast"
    const val BACKEND_NATIVE_BLUETOOTH = "native-bluetooth"
    const val BACKEND_NATIVE_SETTINGS_SERVICE = "native-settings-service"
    const val BACKEND_NATIVE_SETTINGS_ACTIVITY = "native-settings-activity"
    const val BACKEND_NATIVE_ROTATION_POLICY = "native-rotation-policy"
    const val BACKEND_NATIVE_POWER = "native-power"
    const val BACKEND_NATIVE_CAMERA = "native-camera"
    const val BACKEND_NATIVE_CONNECTIVITY = "native-connectivity"
    const val BACKEND_NATIVE_ACTIVITY = "native-activity"
    const val BACKEND_ROOT = "root"

    const val MOBILE_DATA_SETTING = "mobile_data"
    const val SCREEN_BRIGHTNESS_MODE_SETTING = "screen_brightness_mode"
    const val SCREEN_BRIGHTNESS_FLOAT_SETTING = "screen_brightness_float"
    const val LOCATION_MODE_SETTING = "location_mode"
    const val ACCELEROMETER_ROTATION_SETTING = "accelerometer_rotation"
    const val STAY_ON_ALLTIME_SETTING = "stay_on_alltime"
    const val SCREEN_OFF_TIMEOUT_SETTING = "screen_off_timeout"
    const val SCREEN_OFF_TIMEOUT_BACKUP_SETTING = "screen_off_timeout_back_up"
    const val PROTECT_EYES_SETTING = "protect_eyes_enable"
    const val READ_MODE_SETTING = "read_mode_enable"
    const val COLOR_INVERSION_SETTING = "accessibility_display_inversion_enabled"
    const val WIFI_DISPLAY_SETTING = "wifi_display_on"
    const val WIRELESS_CAST_NAME_SETTING = "custom_key_wireless_cast_name"
    const val DND_SETTING = "NoDisturbOn"
    const val LOW_POWER_SETTING = "low_power"
    const val FEATURE_PHONE_MODE_SETTING = "feature_phone_mode"
    const val VIBRATION_SETTING = "global_vibration_enabled"
    const val MUTE_SETTING = "volume_panel_mute_enable"
    const val AIRPLANE_MODE_SETTING = "airplane_mode_on"
    const val SCREEN_RECORDER_STATUS_SETTING = "screen_recorder_status"
    const val SCREEN_RECORDER_SHOW_STATUS_SETTING = "screen_recorder_show_status"
    const val SCREEN_RECORDER_EXTERNAL_SETTING = "screen_recorder_show_in_ext"

    const val SETTINGS_PACKAGE = "com.android.settings"
    const val DISPLAY_SERVICE = "display"
    const val ROTATION_POLICY_CLASS = "com.android.internal.view.RotationPolicy"
    const val HOTSPOT_CALLBACK_CLASS = "android.net.TetheringManager\$StartTetheringCallback"
    const val STATUSBAR_SWITCH_MOBILE_MODE = "com.smartisanos.statusbar.switch_mobile_mode"
    const val STATUSBAR_SWITCH_AIRPLANE_MODE = "com.smartisanos.statusbar.switch_airplane_mode"
    const val DND_UPDATE_ACTION = "com.smartisanos.disturbbutton.update"
    const val PROTECT_EYES_ACTION = "com.smartisanos.action.PROTECT_EYES_TIMER"
    const val PROTECT_EYES_COMPONENT = "com.android.settings.eyesprotection.EyesProtectionService"
    const val WIRELESS_TNT_ACTIVITY = "com.android.settings.wfd.WifiDisplaySettingsActivity"
    const val SCREEN_RECORDER_PACKAGE = "com.smartisanos.screenrecorder"
    const val SCREEN_RECORDER_ACTIVITY = "com.smartisanos.screenrecorder.EmptyActivity"
    const val READ_MODE_URI = "content://com.android.settings.apiprovider"
    const val READ_MODE_METHOD = "setReadMode"
    const val STATE_EXTRA = "state"
    const val PROTECT_EYES_OPEN_EXTRA = "openEyesProtectFeature"
    const val PROTECT_EYES_TIMER_TYPE_EXTRA = "timer_type"
    const val SCREEN_RECORDER_SHOW_EXTRA = "show"
    const val PROTECT_EYES_ENABLE_TIMER_TYPE = 1
    const val PROTECT_EYES_DISABLE_TIMER_TYPE = 2

    const val NOTIFICATION_CHANNEL = "smartisax_quick_controls"
    const val NOTIFICATION_CHANNEL_NAME = "Smartisax 快捷开关"
    const val KEEP_SCREEN_ON_NOTIFICATION_ID = 790
    const val READING_MODE_NOTIFICATION_ID = 791
    const val KEEP_SCREEN_ON_NOTIFICATION_TITLE = "屏幕常亮已开启"
    const val KEEP_SCREEN_ON_NOTIFICATION_TEXT = "在 Dock 中关闭屏幕常亮可恢复自动熄屏。"
    const val READING_MODE_NOTIFICATION_TITLE = "阅读模式已开启"
    const val READING_MODE_NOTIFICATION_TEXT = "在 Dock 中关闭阅读模式可恢复正常显示。"
    const val HOTSPOT_ENABLED_STATE = 13
    const val FALLBACK_SCREEN_TIMEOUT = 30_000

    const val GET_WIFI_STATE_METHOD = "getWifiState"
    const val SET_WIFI_ENABLED_METHOD = "setWifiEnabled"
    const val IS_DATA_ENABLED_METHOD = "isDataEnabled"
    const val SET_DATA_ENABLED_METHOD = "setDataEnabled"
    const val GET_WIFI_AP_STATE_METHOD = "getWifiApState"
    const val START_TETHERED_HOTSPOT_METHOD = "startTetheredHotspot"
    const val STOP_SOFT_AP_METHOD = "stopSoftAp"
    const val IS_ROTATION_LOCKED_METHOD = "isRotationLocked"
    const val SET_ROTATION_LOCK_METHOD = "setRotationLock"
    const val SET_TEMPORARY_BRIGHTNESS_METHOD = "setTemporaryBrightness"
    const val DISCONNECT_WIFI_DISPLAY_METHOD = "disconnectWifiDisplay"
    const val SET_POWER_SAVE_ENABLED_METHOD = "setPowerSaveModeEnabled"
    const val SET_AIRPLANE_MODE_METHOD = "setAirplaneMode"
    const val USER_ACTIVITY_METHOD = "userActivity"

    const val AIRPLANE_MODE_ON_OUTPUT = "airplane_mode_on"
    const val BLUETOOTH_UNAVAILABLE_OUTPUT = "bluetooth_adapter_unavailable"
    const val WIRELESS_TNT_OPENED_OUTPUT = "wireless_tnt_settings_opened"
    const val WIRELESS_TNT_DISABLED_OUTPUT = "wireless_tnt=false"
    const val USER_LOCKED_OUTPUT = "user_locked"
    const val RECORDER_NOT_INSTALLED_OUTPUT = "screen_recorder_not_installed"
    const val RECORDER_EXTERNAL_MODE_OUTPUT = "screen_recorder_external_mode"
    const val RECORDER_ALREADY_RUNNING_OUTPUT = "screen_recorder_already_running"

    const val WIFI_ENABLE_SCRIPT = "svc wifi enable"
    const val WIFI_DISABLE_SCRIPT = "svc wifi disable"
    const val DATA_ENABLE_SCRIPT = "svc data enable"
    const val DATA_DISABLE_SCRIPT = "svc data disable"
    const val POWER_SAVE_ON_SCRIPT =
        "cmd power set-mode 1 >/dev/null 2>&1 || true; settings put global low_power 1; " +
            "settings put global feature_phone_mode 0; settings put system low_power 1; " +
            "settings put system feature_phone_mode 0"
    const val POWER_SAVE_OFF_SCRIPT =
        "cmd power set-mode 0 >/dev/null 2>&1 || true; settings put global low_power 0; " +
            "settings put global feature_phone_mode 0; settings put system low_power 0; " +
            "settings put system feature_phone_mode 0"

    fun unknownQuickToggle(key: String): String = "unknown_quick_toggle=$key"

    fun unhandledQuickToggle(key: String): String = "unhandled_quick_toggle=$key"

    fun wifiOutput(enabled: Boolean): String = "wifi=$enabled"

    fun mobileDataOutput(enabled: Boolean): String = "mobile_data=$enabled"

    fun mobileDataKeyguardOutput(enabled: Boolean): String = "mobile_data_keyguard_broadcast=$enabled"

    fun bluetoothOutput(enabled: Boolean, accepted: Boolean): String =
        "bluetooth=$enabled accepted=$accepted"

    fun locationOutput(enabled: Boolean): String = "location=$enabled"

    fun autoBrightnessOutput(enabled: Boolean): String = "auto_brightness=$enabled"

    fun keepScreenOnOutput(enabled: Boolean): String = "keep_screen_on=$enabled"

    fun protectEyesOutput(enabled: Boolean): String = "protect_eyes=$enabled"

    fun readingModeOutput(enabled: Boolean): String = "reading_mode=$enabled"

    fun hotspotOutput(enabled: Boolean): String = "hotspot=$enabled"

    fun autoRotateOutput(enabled: Boolean): String = "auto_rotate=$enabled"

    fun autoRotateFallbackOutput(enabled: Boolean, nativeError: String): String =
        "${autoRotateOutput(enabled)}\nrotation_policy_fallback=$nativeError"

    fun dndOutput(enabled: Boolean): String = "dnd=$enabled"

    fun powerSaveOutput(enabled: Boolean): String = "power_save=$enabled"

    fun vibrateOutput(enabled: Boolean): String = "vibrate=$enabled"

    fun muteOutput(enabled: Boolean): String = "mute=$enabled"

    fun flashlightOutput(enabled: Boolean): String = "flashlight=$enabled"

    fun airplaneKeyguardOutput(enabled: Boolean): String = "airplane_keyguard_broadcast=$enabled"

    fun airplaneOutput(enabled: Boolean): String = "airplane=$enabled"

    fun airplaneFallbackOutput(enabled: Boolean, nativeError: String): String =
        "${airplaneOutput(enabled)}\nconnectivity_fallback=$nativeError"

    fun recordScreenOutput(enabled: Boolean): String = "record_screen=$enabled"

    fun mergeFallbackOutput(
        nativeBackend: String,
        nativeError: String,
        rootExit: Int,
        rootOutput: String,
    ): String = "$nativeBackend[$EXIT_ERROR] $nativeError\nroot[$rootExit] $rootOutput"
}
