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

    @Test
    fun keepsEveryNonMomentaryBackendAndExitCode() {
        assertEquals("native-settings", QuickControlsContract.BACKEND_NATIVE_SETTINGS)
        assertEquals("native-wifi", QuickControlsContract.BACKEND_NATIVE_WIFI)
        assertEquals("native-telephony", QuickControlsContract.BACKEND_NATIVE_TELEPHONY)
        assertEquals("native-systemui-broadcast", QuickControlsContract.BACKEND_NATIVE_SYSTEMUI_BROADCAST)
        assertEquals("native-bluetooth", QuickControlsContract.BACKEND_NATIVE_BLUETOOTH)
        assertEquals("native-settings-service", QuickControlsContract.BACKEND_NATIVE_SETTINGS_SERVICE)
        assertEquals("native-settings-activity", QuickControlsContract.BACKEND_NATIVE_SETTINGS_ACTIVITY)
        assertEquals("native-rotation-policy", QuickControlsContract.BACKEND_NATIVE_ROTATION_POLICY)
        assertEquals("native-power", QuickControlsContract.BACKEND_NATIVE_POWER)
        assertEquals("native-camera", QuickControlsContract.BACKEND_NATIVE_CAMERA)
        assertEquals("native-connectivity", QuickControlsContract.BACKEND_NATIVE_CONNECTIVITY)
        assertEquals("native-activity", QuickControlsContract.BACKEND_NATIVE_ACTIVITY)
        assertEquals("root", QuickControlsContract.BACKEND_ROOT)
        assertEquals(0, QuickControlsContract.EXIT_SUCCESS)
        assertEquals(1, QuickControlsContract.EXIT_REJECTED)
        assertEquals(2, QuickControlsContract.EXIT_USAGE)
        assertEquals(124, QuickControlsContract.EXIT_TIMEOUT)
        assertEquals(125, QuickControlsContract.EXIT_ERROR)
    }

    @Test
    fun keepsGoldenActionMatrixBackendExitAndOutputTogether() {
        val exception = "java.lang.IllegalStateException: boom"
        val actual = linkedMapOf(
            "unknown" to Triple(
                QuickControlsContract.BACKEND_NATIVE_SETTINGS,
                QuickControlsContract.EXIT_USAGE,
                QuickControlsContract.unknownQuickToggle("unknown"),
            ),
            "unhandled" to Triple(
                QuickControlsContract.BACKEND_NATIVE_SETTINGS,
                QuickControlsContract.EXIT_USAGE,
                QuickControlsContract.unhandledQuickToggle("wifi"),
            ),
            "wifi-native" to Triple(
                QuickControlsContract.BACKEND_NATIVE_WIFI,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.wifiOutput(true),
            ),
            "mobile-native" to Triple(
                QuickControlsContract.BACKEND_NATIVE_TELEPHONY,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.mobileDataOutput(true),
            ),
            "mobile-airplane" to Triple(
                QuickControlsContract.BACKEND_NATIVE_TELEPHONY,
                QuickControlsContract.EXIT_USAGE,
                QuickControlsContract.AIRPLANE_MODE_ON_OUTPUT,
            ),
            "mobile-keyguard" to Triple(
                QuickControlsContract.BACKEND_NATIVE_SYSTEMUI_BROADCAST,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.mobileDataKeyguardOutput(true),
            ),
            "bluetooth-missing" to Triple(
                QuickControlsContract.BACKEND_NATIVE_BLUETOOTH,
                QuickControlsContract.EXIT_USAGE,
                QuickControlsContract.BLUETOOTH_UNAVAILABLE_OUTPUT,
            ),
            "bluetooth-accepted" to Triple(
                QuickControlsContract.BACKEND_NATIVE_BLUETOOTH,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.bluetoothOutput(true, true),
            ),
            "bluetooth-rejected" to Triple(
                QuickControlsContract.BACKEND_NATIVE_BLUETOOTH,
                QuickControlsContract.EXIT_REJECTED,
                QuickControlsContract.bluetoothOutput(true, false),
            ),
            "location" to Triple(
                QuickControlsContract.BACKEND_NATIVE_SETTINGS,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.locationOutput(true),
            ),
            "auto-brightness" to Triple(
                QuickControlsContract.BACKEND_NATIVE_SETTINGS,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.autoBrightnessOutput(true),
            ),
            "keep-screen" to Triple(
                QuickControlsContract.BACKEND_NATIVE_SETTINGS,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.keepScreenOnOutput(true),
            ),
            "protect-eyes" to Triple(
                QuickControlsContract.BACKEND_NATIVE_SETTINGS_SERVICE,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.protectEyesOutput(true),
            ),
            "reading" to Triple(
                QuickControlsContract.BACKEND_NATIVE_SETTINGS,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.readingModeOutput(true),
            ),
            "hotspot-airplane" to Triple(
                QuickControlsContract.BACKEND_NATIVE_WIFI,
                QuickControlsContract.EXIT_USAGE,
                QuickControlsContract.AIRPLANE_MODE_ON_OUTPUT,
            ),
            "hotspot-native" to Triple(
                QuickControlsContract.BACKEND_NATIVE_WIFI,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.hotspotOutput(true),
            ),
            "hotspot-error" to Triple(
                QuickControlsContract.BACKEND_NATIVE_WIFI,
                QuickControlsContract.EXIT_ERROR,
                exception,
            ),
            "tnt-enable" to Triple(
                QuickControlsContract.BACKEND_NATIVE_SETTINGS_ACTIVITY,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.WIRELESS_TNT_OPENED_OUTPUT,
            ),
            "tnt-disable" to Triple(
                QuickControlsContract.BACKEND_NATIVE_SETTINGS,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.WIRELESS_TNT_DISABLED_OUTPUT,
            ),
            "rotate-native" to Triple(
                QuickControlsContract.BACKEND_NATIVE_ROTATION_POLICY,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.autoRotateOutput(true),
            ),
            "rotate-fallback" to Triple(
                QuickControlsContract.BACKEND_NATIVE_SETTINGS,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.autoRotateFallbackOutput(true, exception),
            ),
            "dnd" to Triple(
                QuickControlsContract.BACKEND_NATIVE_SETTINGS,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.dndOutput(true),
            ),
            "power-native" to Triple(
                QuickControlsContract.BACKEND_NATIVE_POWER,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.powerSaveOutput(true),
            ),
            "vibrate" to Triple(
                QuickControlsContract.BACKEND_NATIVE_SETTINGS,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.vibrateOutput(true),
            ),
            "mute" to Triple(
                QuickControlsContract.BACKEND_NATIVE_SETTINGS,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.muteOutput(true),
            ),
            "flashlight-native" to Triple(
                QuickControlsContract.BACKEND_NATIVE_CAMERA,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.flashlightOutput(true),
            ),
            "flashlight-error" to Triple(
                QuickControlsContract.BACKEND_NATIVE_CAMERA,
                QuickControlsContract.EXIT_ERROR,
                exception,
            ),
            "airplane-keyguard" to Triple(
                QuickControlsContract.BACKEND_NATIVE_SYSTEMUI_BROADCAST,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.airplaneKeyguardOutput(true),
            ),
            "airplane-native" to Triple(
                QuickControlsContract.BACKEND_NATIVE_CONNECTIVITY,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.airplaneOutput(true),
            ),
            "airplane-fallback" to Triple(
                QuickControlsContract.BACKEND_NATIVE_SETTINGS,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.airplaneFallbackOutput(true, exception),
            ),
            "recorder-locked" to Triple(
                QuickControlsContract.BACKEND_NATIVE_ACTIVITY,
                QuickControlsContract.EXIT_USAGE,
                QuickControlsContract.USER_LOCKED_OUTPUT,
            ),
            "recorder-missing" to Triple(
                QuickControlsContract.BACKEND_NATIVE_ACTIVITY,
                QuickControlsContract.EXIT_USAGE,
                QuickControlsContract.RECORDER_NOT_INSTALLED_OUTPUT,
            ),
            "recorder-external" to Triple(
                QuickControlsContract.BACKEND_NATIVE_ACTIVITY,
                QuickControlsContract.EXIT_USAGE,
                QuickControlsContract.RECORDER_EXTERNAL_MODE_OUTPUT,
            ),
            "recorder-running" to Triple(
                QuickControlsContract.BACKEND_NATIVE_ACTIVITY,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.RECORDER_ALREADY_RUNNING_OUTPUT,
            ),
            "recorder-launch" to Triple(
                QuickControlsContract.BACKEND_NATIVE_ACTIVITY,
                QuickControlsContract.EXIT_SUCCESS,
                QuickControlsContract.recordScreenOutput(true),
            ),
            "uncaught-controller" to Triple(
                QuickControlsContract.BACKEND_NATIVE_SETTINGS,
                QuickControlsContract.EXIT_ERROR,
                exception,
            ),
        )

        assertEquals(
            linkedMapOf(
                "unknown" to Triple("native-settings", 2, "unknown_quick_toggle=unknown"),
                "unhandled" to Triple("native-settings", 2, "unhandled_quick_toggle=wifi"),
                "wifi-native" to Triple("native-wifi", 0, "wifi=true"),
                "mobile-native" to Triple("native-telephony", 0, "mobile_data=true"),
                "mobile-airplane" to Triple("native-telephony", 2, "airplane_mode_on"),
                "mobile-keyguard" to Triple(
                    "native-systemui-broadcast",
                    0,
                    "mobile_data_keyguard_broadcast=true",
                ),
                "bluetooth-missing" to Triple("native-bluetooth", 2, "bluetooth_adapter_unavailable"),
                "bluetooth-accepted" to Triple("native-bluetooth", 0, "bluetooth=true accepted=true"),
                "bluetooth-rejected" to Triple("native-bluetooth", 1, "bluetooth=true accepted=false"),
                "location" to Triple("native-settings", 0, "location=true"),
                "auto-brightness" to Triple("native-settings", 0, "auto_brightness=true"),
                "keep-screen" to Triple("native-settings", 0, "keep_screen_on=true"),
                "protect-eyes" to Triple("native-settings-service", 0, "protect_eyes=true"),
                "reading" to Triple("native-settings", 0, "reading_mode=true"),
                "hotspot-airplane" to Triple("native-wifi", 2, "airplane_mode_on"),
                "hotspot-native" to Triple("native-wifi", 0, "hotspot=true"),
                "hotspot-error" to Triple("native-wifi", 125, exception),
                "tnt-enable" to Triple("native-settings-activity", 0, "wireless_tnt_settings_opened"),
                "tnt-disable" to Triple("native-settings", 0, "wireless_tnt=false"),
                "rotate-native" to Triple("native-rotation-policy", 0, "auto_rotate=true"),
                "rotate-fallback" to Triple(
                    "native-settings",
                    0,
                    "auto_rotate=true\nrotation_policy_fallback=$exception",
                ),
                "dnd" to Triple("native-settings", 0, "dnd=true"),
                "power-native" to Triple("native-power", 0, "power_save=true"),
                "vibrate" to Triple("native-settings", 0, "vibrate=true"),
                "mute" to Triple("native-settings", 0, "mute=true"),
                "flashlight-native" to Triple("native-camera", 0, "flashlight=true"),
                "flashlight-error" to Triple("native-camera", 125, exception),
                "airplane-keyguard" to Triple(
                    "native-systemui-broadcast",
                    0,
                    "airplane_keyguard_broadcast=true",
                ),
                "airplane-native" to Triple("native-connectivity", 0, "airplane=true"),
                "airplane-fallback" to Triple(
                    "native-settings",
                    0,
                    "airplane=true\nconnectivity_fallback=$exception",
                ),
                "recorder-locked" to Triple("native-activity", 2, "user_locked"),
                "recorder-missing" to Triple("native-activity", 2, "screen_recorder_not_installed"),
                "recorder-external" to Triple("native-activity", 2, "screen_recorder_external_mode"),
                "recorder-running" to Triple("native-activity", 0, "screen_recorder_already_running"),
                "recorder-launch" to Triple("native-activity", 0, "record_screen=true"),
                "uncaught-controller" to Triple("native-settings", 125, exception),
            ),
            actual,
        )
    }

    @Test
    fun keepsExactExceptionAndRootFallbackComposition() {
        val exception = "java.lang.IllegalStateException: boom"
        assertEquals(
            "auto_rotate=true\nrotation_policy_fallback=$exception",
            QuickControlsContract.autoRotateFallbackOutput(true, exception),
        )
        assertEquals(
            "airplane=false\nconnectivity_fallback=$exception",
            QuickControlsContract.airplaneFallbackOutput(false, exception),
        )
        assertEquals(
            "native-wifi[125] $exception\nroot[7] fallback failed\n",
            QuickControlsContract.mergeFallbackOutput(
                nativeBackend = QuickControlsContract.BACKEND_NATIVE_WIFI,
                nativeError = exception,
                rootExit = 7,
                rootOutput = "fallback failed\n",
            ),
        )
        assertEquals(
            "native-power[125] $exception\nroot[124] partial\ntimeout",
            QuickControlsContract.mergeFallbackOutput(
                nativeBackend = QuickControlsContract.BACKEND_NATIVE_POWER,
                nativeError = exception,
                rootExit = QuickControlsContract.EXIT_TIMEOUT,
                rootOutput = "partial\ntimeout",
            ),
        )
    }
}
