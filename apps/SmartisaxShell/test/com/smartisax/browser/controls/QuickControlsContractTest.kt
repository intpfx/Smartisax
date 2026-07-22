package com.smartisax.browser.controls

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class QuickControlsContractTest {
    @Test
    fun keepsExactOrderedKeysAndOnlyTwoMomentaryControls() {
        assertEquals(
            listOf(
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
            ),
            QuickControlsContract.ORDERED_KEYS,
        )
        assertEquals(setOf("screenshot", "lockScreen"), QuickControlsContract.MOMENTARY_KEYS)
        assertFalse(QuickControlsContract.MOMENTARY_KEYS.contains("recordScreen"))
    }

    @Test
    fun keepsExactSettingsKeys() {
        assertEquals("mobile_data", QuickControlsContract.MOBILE_DATA_SETTING)
        assertEquals("screen_brightness_mode", QuickControlsContract.SCREEN_BRIGHTNESS_MODE_SETTING)
        assertEquals("screen_brightness_float", QuickControlsContract.SCREEN_BRIGHTNESS_FLOAT_SETTING)
        assertEquals("location_mode", QuickControlsContract.LOCATION_MODE_SETTING)
        assertEquals("accelerometer_rotation", QuickControlsContract.ACCELEROMETER_ROTATION_SETTING)
        assertEquals("stay_on_alltime", QuickControlsContract.STAY_ON_ALLTIME_SETTING)
        assertEquals("screen_off_timeout", QuickControlsContract.SCREEN_OFF_TIMEOUT_SETTING)
        assertEquals("screen_off_timeout_back_up", QuickControlsContract.SCREEN_OFF_TIMEOUT_BACKUP_SETTING)
        assertEquals("protect_eyes_enable", QuickControlsContract.PROTECT_EYES_SETTING)
        assertEquals("read_mode_enable", QuickControlsContract.READ_MODE_SETTING)
        assertEquals(
            "accessibility_display_inversion_enabled",
            QuickControlsContract.COLOR_INVERSION_SETTING,
        )
        assertEquals("wifi_display_on", QuickControlsContract.WIFI_DISPLAY_SETTING)
        assertEquals("custom_key_wireless_cast_name", QuickControlsContract.WIRELESS_CAST_NAME_SETTING)
        assertEquals("NoDisturbOn", QuickControlsContract.DND_SETTING)
        assertEquals("low_power", QuickControlsContract.LOW_POWER_SETTING)
        assertEquals("feature_phone_mode", QuickControlsContract.FEATURE_PHONE_MODE_SETTING)
        assertEquals("global_vibration_enabled", QuickControlsContract.VIBRATION_SETTING)
        assertEquals("volume_panel_mute_enable", QuickControlsContract.MUTE_SETTING)
        assertEquals("airplane_mode_on", QuickControlsContract.AIRPLANE_MODE_SETTING)
        assertEquals("screen_recorder_status", QuickControlsContract.SCREEN_RECORDER_STATUS_SETTING)
        assertEquals("screen_recorder_show_status", QuickControlsContract.SCREEN_RECORDER_SHOW_STATUS_SETTING)
        assertEquals("screen_recorder_show_in_ext", QuickControlsContract.SCREEN_RECORDER_EXTERNAL_SETTING)
    }

    @Test
    fun keepsExactSmartisanComponentsProvidersBroadcastsAndExtras() {
        assertEquals("com.android.settings", QuickControlsContract.SETTINGS_PACKAGE)
        assertEquals("display", QuickControlsContract.DISPLAY_SERVICE)
        assertEquals("com.android.internal.view.RotationPolicy", QuickControlsContract.ROTATION_POLICY_CLASS)
        assertEquals(
            "android.net.TetheringManager\$StartTetheringCallback",
            QuickControlsContract.HOTSPOT_CALLBACK_CLASS,
        )
        assertEquals(
            "com.smartisanos.statusbar.switch_mobile_mode",
            QuickControlsContract.STATUSBAR_SWITCH_MOBILE_MODE,
        )
        assertEquals(
            "com.smartisanos.statusbar.switch_airplane_mode",
            QuickControlsContract.STATUSBAR_SWITCH_AIRPLANE_MODE,
        )
        assertEquals("com.smartisanos.disturbbutton.update", QuickControlsContract.DND_UPDATE_ACTION)
        assertEquals("com.smartisanos.action.PROTECT_EYES_TIMER", QuickControlsContract.PROTECT_EYES_ACTION)
        assertEquals(
            "com.android.settings.eyesprotection.EyesProtectionService",
            QuickControlsContract.PROTECT_EYES_COMPONENT,
        )
        assertEquals(
            "com.android.settings.wfd.WifiDisplaySettingsActivity",
            QuickControlsContract.WIRELESS_TNT_ACTIVITY,
        )
        assertEquals("com.smartisanos.screenrecorder", QuickControlsContract.SCREEN_RECORDER_PACKAGE)
        assertEquals(
            "com.smartisanos.screenrecorder.EmptyActivity",
            QuickControlsContract.SCREEN_RECORDER_ACTIVITY,
        )
        assertEquals("content://com.android.settings.apiprovider", QuickControlsContract.READ_MODE_URI)
        assertEquals("setReadMode", QuickControlsContract.READ_MODE_METHOD)
        assertEquals("state", QuickControlsContract.STATE_EXTRA)
        assertEquals("openEyesProtectFeature", QuickControlsContract.PROTECT_EYES_OPEN_EXTRA)
        assertEquals("timer_type", QuickControlsContract.PROTECT_EYES_TIMER_TYPE_EXTRA)
        assertEquals("show", QuickControlsContract.SCREEN_RECORDER_SHOW_EXTRA)
        assertEquals(1, QuickControlsContract.PROTECT_EYES_ENABLE_TIMER_TYPE)
        assertEquals(2, QuickControlsContract.PROTECT_EYES_DISABLE_TIMER_TYPE)
    }

    @Test
    fun keepsExactNotificationContractAndNumericPlatformConstants() {
        assertEquals("smartisax_quick_controls", QuickControlsContract.NOTIFICATION_CHANNEL)
        assertEquals("Smartisax 快捷开关", QuickControlsContract.NOTIFICATION_CHANNEL_NAME)
        assertEquals(790, QuickControlsContract.KEEP_SCREEN_ON_NOTIFICATION_ID)
        assertEquals(791, QuickControlsContract.READING_MODE_NOTIFICATION_ID)
        assertEquals("屏幕常亮已开启", QuickControlsContract.KEEP_SCREEN_ON_NOTIFICATION_TITLE)
        assertEquals(
            "在 Dock 中关闭屏幕常亮可恢复自动熄屏。",
            QuickControlsContract.KEEP_SCREEN_ON_NOTIFICATION_TEXT,
        )
        assertEquals("阅读模式已开启", QuickControlsContract.READING_MODE_NOTIFICATION_TITLE)
        assertEquals(
            "在 Dock 中关闭阅读模式可恢复正常显示。",
            QuickControlsContract.READING_MODE_NOTIFICATION_TEXT,
        )
        assertEquals(13, QuickControlsContract.HOTSPOT_ENABLED_STATE)
        assertEquals(30_000, QuickControlsContract.FALLBACK_SCREEN_TIMEOUT)
    }

    @Test
    fun keepsExactHiddenApiMethodNames() {
        assertEquals("getWifiState", QuickControlsContract.GET_WIFI_STATE_METHOD)
        assertEquals("setWifiEnabled", QuickControlsContract.SET_WIFI_ENABLED_METHOD)
        assertEquals("isDataEnabled", QuickControlsContract.IS_DATA_ENABLED_METHOD)
        assertEquals("setDataEnabled", QuickControlsContract.SET_DATA_ENABLED_METHOD)
        assertEquals("getWifiApState", QuickControlsContract.GET_WIFI_AP_STATE_METHOD)
        assertEquals("startTetheredHotspot", QuickControlsContract.START_TETHERED_HOTSPOT_METHOD)
        assertEquals("stopSoftAp", QuickControlsContract.STOP_SOFT_AP_METHOD)
        assertEquals("isRotationLocked", QuickControlsContract.IS_ROTATION_LOCKED_METHOD)
        assertEquals("setRotationLock", QuickControlsContract.SET_ROTATION_LOCK_METHOD)
        assertEquals("setTemporaryBrightness", QuickControlsContract.SET_TEMPORARY_BRIGHTNESS_METHOD)
        assertEquals("disconnectWifiDisplay", QuickControlsContract.DISCONNECT_WIFI_DISPLAY_METHOD)
        assertEquals("setPowerSaveModeEnabled", QuickControlsContract.SET_POWER_SAVE_ENABLED_METHOD)
        assertEquals("setAirplaneMode", QuickControlsContract.SET_AIRPLANE_MODE_METHOD)
        assertEquals("userActivity", QuickControlsContract.USER_ACTIVITY_METHOD)
    }

    @Test
    fun keepsOnlyNonMomentaryRootScripts() {
        assertEquals("svc wifi enable", QuickControlsContract.WIFI_ENABLE_SCRIPT)
        assertEquals("svc wifi disable", QuickControlsContract.WIFI_DISABLE_SCRIPT)
        assertEquals("svc data enable", QuickControlsContract.DATA_ENABLE_SCRIPT)
        assertEquals("svc data disable", QuickControlsContract.DATA_DISABLE_SCRIPT)
        assertEquals(
            "cmd power set-mode 1 >/dev/null 2>&1 || true; settings put global low_power 1; " +
                "settings put global feature_phone_mode 0; settings put system low_power 1; " +
                "settings put system feature_phone_mode 0",
            QuickControlsContract.POWER_SAVE_ON_SCRIPT,
        )
        assertEquals(
            "cmd power set-mode 0 >/dev/null 2>&1 || true; settings put global low_power 0; " +
                "settings put global feature_phone_mode 0; settings put system low_power 0; " +
                "settings put system feature_phone_mode 0",
            QuickControlsContract.POWER_SAVE_OFF_SCRIPT,
        )
        assertFalse(
            QuickControlsContract::class.java.declaredFields.any { field ->
                field.name in setOf(
                    "LOCK_SCREEN_DELAY_MS",
                    "SCREENSHOT_CHORD_DELAY_MS",
                    "SCREENSHOT_KEYGUARD_DELAY_MS",
                    "LOCK_SCREEN_SCRIPT",
                    "KEYEVENT_POWER_SCRIPT",
                )
            },
        )
    }
}
