package com.smartisax.browser.controls

import android.content.Context
import com.smartisax.browser.platform.AndroidQuickControlsHardwareGateway
import com.smartisax.browser.platform.AndroidQuickControlsSettingsGateway
import com.smartisax.browser.platform.AndroidQuickControlsSystemGateway
import com.smartisax.browser.platform.KpRootCommandExecutor
import com.smartisax.browser.platform.QuickControlsHardwareGateway
import com.smartisax.browser.platform.QuickControlsSettingsGateway
import com.smartisax.browser.platform.QuickControlsSystemGateway
import com.smartisax.browser.platform.RootCommandExecutor

interface MomentaryActionGateway {
    fun scheduleScreenshot(): ControlAction
    fun scheduleLockScreen(): ControlAction
}

class QuickControlsController internal constructor(
    private val brightness: BrightnessController,
    private val settings: QuickControlsSettingsGateway,
    private val hardware: QuickControlsHardwareGateway,
    private val system: QuickControlsSystemGateway,
    private val root: RootCommandExecutor,
    private val momentary: MomentaryActionGateway,
) {
    fun status(): QuickControlsState = snapshot()

    fun toggle(rawKey: String?): QuickControlsState {
        val key = legacyTrim(rawKey)
        val action = try {
            performToggle(key)
        } catch (error: Exception) {
            ControlAction(
                QuickControlsContract.BACKEND_NATIVE_SETTINGS,
                QuickControlsContract.EXIT_ERROR,
                error.toString(),
            )
        }
        return snapshot(actionKey = key, action = action)
    }

    fun setBrightness(rawValue: String?): QuickControlsState = snapshot(
        actionKey = "brightness",
        action = brightness.set(rawValue),
    )

    private fun snapshot(
        actionKey: String = "",
        action: ControlAction? = null,
    ): QuickControlsState = QuickControlsState(
        brightness = brightness.state(),
        toggles = QuickControlsContract.ORDERED_KEYS.map(::toggleState),
        actionKey = actionKey,
        action = action,
    )

    private fun toggleState(key: String): QuickToggleState = try {
        when (key) {
            "wifi" -> available(key, hardware.wifiStateEnabled(), hardware.wifiLabel())
            "mobileData" -> {
                val airplane = settings.isAirplaneModeEnabled()
                val enabled = try {
                    hardware.mobileDataNativeEnabled()
                } catch (_: Exception) {
                    settings.mobileDataFallbackEnabled()
                }
                available(key, enabled && !airplane, if (airplane) QuickControlsContract.AIRPLANE_MODE_ON_OUTPUT else "")
            }
            "bluetooth" -> available(key, hardware.bluetoothEnabled())
            "location" -> available(key, settings.isLocationEnabled())
            "autoBrightness" -> available(key, settings.isAutoBrightnessEnabled())
            "keepScreenOn" -> available(key, settings.isKeepScreenOnEnabled())
            "protectEyes" -> available(key, settings.isProtectEyesEnabled())
            "readingMode" -> available(key, settings.isReadingModeEnabled())
            "hotspot" -> available(
                key,
                hardware.hotspotEnabled(),
                if (settings.isAirplaneModeEnabled()) QuickControlsContract.AIRPLANE_MODE_ON_OUTPUT else "",
            )
            "wirelessTnt" -> available(
                key,
                settings.isWirelessDisplayEnabled() && hardware.wifiStateEnabled(),
                settings.wirelessCastName(),
            )
            "autoRotate" -> available(
                key,
                try {
                    hardware.autoRotateNativeEnabled()
                } catch (_: Exception) {
                    settings.autoRotateFallbackEnabled()
                },
            )
            "dnd" -> available(key, settings.isDndEnabled())
            "powerSave" -> available(key, settings.isPowerSaveEnabled())
            "vibrate" -> available(key, settings.isVibrateEnabled())
            "mute" -> available(key, settings.isMuteEnabled())
            "flashlight" -> hardware.torchState().let { state ->
                available(key, state.enabled, isAvailable = state.available)
            }
            "airplane" -> available(key, settings.isAirplaneModeEnabled())
            "recordScreen" -> available(key, settings.isRecorderTileEnabled())
            "screenshot", "lockScreen" -> available(key, false)
            else -> unavailable(key, "unknown_quick_toggle")
        }
    } catch (error: Exception) {
        unavailable(key, error.toString())
    }

    private fun performToggle(key: String): ControlAction {
        if (key !in QuickControlsContract.ORDERED_KEYS) {
            return action(
                QuickControlsContract.BACKEND_NATIVE_SETTINGS,
                QuickControlsContract.EXIT_USAGE,
                QuickControlsContract.unknownQuickToggle(key),
            )
        }
        if (key == "screenshot") return momentary.scheduleScreenshot()
        if (key == "lockScreen") return momentary.scheduleLockScreen()
        val enabled = !toggleState(key).enabled
        return when (key) {
            "wifi" -> setWifi(enabled)
            "mobileData" -> setMobileData(enabled)
            "bluetooth" -> setBluetooth(enabled)
            "location" -> settingsAction(enabled, settings::setLocationEnabled, QuickControlsContract::locationOutput)
            "autoBrightness" -> settingsAction(
                enabled,
                settings::setAutoBrightnessEnabled,
                QuickControlsContract::autoBrightnessOutput,
            )
            "keepScreenOn" -> setKeepScreenOn(enabled)
            "protectEyes" -> setProtectEyes(enabled)
            "readingMode" -> setReadingMode(enabled)
            "hotspot" -> setHotspot(enabled)
            "wirelessTnt" -> setWirelessTnt(enabled)
            "autoRotate" -> setAutoRotate(enabled)
            "dnd" -> setDnd(enabled)
            "powerSave" -> setPowerSave(enabled)
            "vibrate" -> settingsAction(enabled, settings::setVibrateEnabled, QuickControlsContract::vibrateOutput)
            "mute" -> settingsAction(enabled, settings::setMuteEnabled, QuickControlsContract::muteOutput)
            "flashlight" -> setFlashlight(enabled)
            "airplane" -> setAirplane(enabled)
            "recordScreen" -> setRecordScreen(enabled)
            else -> action(
                QuickControlsContract.BACKEND_NATIVE_SETTINGS,
                QuickControlsContract.EXIT_USAGE,
                QuickControlsContract.unhandledQuickToggle(key),
            )
        }
    }

    private fun setWifi(enabled: Boolean): ControlAction = try {
        hardware.setWifiEnabled(enabled)
        action(QuickControlsContract.BACKEND_NATIVE_WIFI, output = QuickControlsContract.wifiOutput(enabled))
    } catch (nativeError: Exception) {
        mergeFallback(QuickControlsContract.BACKEND_NATIVE_WIFI, nativeError, root.execute(wifiScript(enabled)))
    }

    private fun setMobileData(enabled: Boolean): ControlAction {
        if (enabled && settings.isAirplaneModeEnabled()) {
            return action(
                QuickControlsContract.BACKEND_NATIVE_TELEPHONY,
                QuickControlsContract.EXIT_USAGE,
                QuickControlsContract.AIRPLANE_MODE_ON_OUTPUT,
            )
        }
        if (system.isSecureKeyguardLocked()) {
            system.broadcastState(QuickControlsContract.STATUSBAR_SWITCH_MOBILE_MODE, enabled)
            return action(
                QuickControlsContract.BACKEND_NATIVE_SYSTEMUI_BROADCAST,
                output = QuickControlsContract.mobileDataKeyguardOutput(enabled),
            )
        }
        return try {
            hardware.setMobileDataEnabled(enabled)
            action(QuickControlsContract.BACKEND_NATIVE_TELEPHONY, output = QuickControlsContract.mobileDataOutput(enabled))
        } catch (nativeError: Exception) {
            mergeFallback(
                QuickControlsContract.BACKEND_NATIVE_TELEPHONY,
                nativeError,
                root.execute(dataScript(enabled)),
            )
        }
    }

    private fun setBluetooth(enabled: Boolean): ControlAction {
        val accepted = hardware.setBluetoothEnabled(enabled) ?: return action(
            QuickControlsContract.BACKEND_NATIVE_BLUETOOTH,
            QuickControlsContract.EXIT_USAGE,
            QuickControlsContract.BLUETOOTH_UNAVAILABLE_OUTPUT,
        )
        return action(
            QuickControlsContract.BACKEND_NATIVE_BLUETOOTH,
            if (accepted) QuickControlsContract.EXIT_SUCCESS else QuickControlsContract.EXIT_REJECTED,
            QuickControlsContract.bluetoothOutput(enabled, accepted),
        )
    }

    private fun setKeepScreenOn(enabled: Boolean): ControlAction {
        settings.setKeepScreenOnEnabled(enabled)
        if (enabled) {
            system.showNotification(
                QuickControlsContract.KEEP_SCREEN_ON_NOTIFICATION_ID,
                QuickControlsContract.KEEP_SCREEN_ON_NOTIFICATION_TITLE,
                QuickControlsContract.KEEP_SCREEN_ON_NOTIFICATION_TEXT,
            )
        } else {
            system.cancelNotification(QuickControlsContract.KEEP_SCREEN_ON_NOTIFICATION_ID)
            try {
                hardware.userActivity()
            } catch (_: Exception) {
                // Legacy userActivity failure is ignored.
            }
        }
        return action(
            QuickControlsContract.BACKEND_NATIVE_SETTINGS,
            output = QuickControlsContract.keepScreenOnOutput(enabled),
        )
    }

    private fun setProtectEyes(enabled: Boolean): ControlAction {
        system.startProtectEyes(enabled)
        return action(
            QuickControlsContract.BACKEND_NATIVE_SETTINGS_SERVICE,
            output = QuickControlsContract.protectEyesOutput(enabled),
        )
    }

    private fun setReadingMode(enabled: Boolean): ControlAction {
        settings.setReadingModeEnabled(enabled)
        system.callReadMode(enabled)
        if (enabled) {
            system.setColorInversionDisabled()
            system.showNotification(
                QuickControlsContract.READING_MODE_NOTIFICATION_ID,
                QuickControlsContract.READING_MODE_NOTIFICATION_TITLE,
                QuickControlsContract.READING_MODE_NOTIFICATION_TEXT,
            )
        } else {
            system.cancelNotification(QuickControlsContract.READING_MODE_NOTIFICATION_ID)
        }
        return action(
            QuickControlsContract.BACKEND_NATIVE_SETTINGS,
            output = QuickControlsContract.readingModeOutput(enabled),
        )
    }

    private fun setHotspot(enabled: Boolean): ControlAction {
        if (enabled && settings.isAirplaneModeEnabled()) {
            return action(
                QuickControlsContract.BACKEND_NATIVE_WIFI,
                QuickControlsContract.EXIT_USAGE,
                QuickControlsContract.AIRPLANE_MODE_ON_OUTPUT,
            )
        }
        return try {
            hardware.setHotspotEnabled(enabled)
            action(QuickControlsContract.BACKEND_NATIVE_WIFI, output = QuickControlsContract.hotspotOutput(enabled))
        } catch (error: Exception) {
            action(QuickControlsContract.BACKEND_NATIVE_WIFI, QuickControlsContract.EXIT_ERROR, error.toString())
        }
    }

    private fun setWirelessTnt(enabled: Boolean): ControlAction {
        if (enabled) {
            system.openWirelessDisplaySettings()
            settings.setWirelessDisplayEnabled(true)
            return action(
                QuickControlsContract.BACKEND_NATIVE_SETTINGS_ACTIVITY,
                output = QuickControlsContract.WIRELESS_TNT_OPENED_OUTPUT,
            )
        }
        try {
            hardware.disconnectWirelessDisplay()
        } catch (_: Exception) {
            // Legacy disconnect failure is ignored.
        }
        settings.clearWirelessCastName()
        settings.setWirelessDisplayEnabled(false)
        return action(
            QuickControlsContract.BACKEND_NATIVE_SETTINGS,
            output = QuickControlsContract.WIRELESS_TNT_DISABLED_OUTPUT,
        )
    }

    private fun setAutoRotate(enabled: Boolean): ControlAction = try {
        hardware.setAutoRotateNativeEnabled(enabled)
        action(
            QuickControlsContract.BACKEND_NATIVE_ROTATION_POLICY,
            output = QuickControlsContract.autoRotateOutput(enabled),
        )
    } catch (nativeError: Exception) {
        settings.setAutoRotateFallbackEnabled(enabled)
        action(
            QuickControlsContract.BACKEND_NATIVE_SETTINGS,
            output = QuickControlsContract.autoRotateFallbackOutput(enabled, nativeError.toString()),
        )
    }

    private fun setDnd(enabled: Boolean): ControlAction {
        settings.setDndEnabled(enabled)
        system.broadcast(QuickControlsContract.DND_UPDATE_ACTION)
        return action(QuickControlsContract.BACKEND_NATIVE_SETTINGS, output = QuickControlsContract.dndOutput(enabled))
    }

    private fun setPowerSave(enabled: Boolean): ControlAction = try {
        hardware.setPowerSaveEnabled(enabled)
        settings.synchronizePowerSave(enabled)
        action(QuickControlsContract.BACKEND_NATIVE_POWER, output = QuickControlsContract.powerSaveOutput(enabled))
    } catch (nativeError: Exception) {
        val rootAction = root.execute(powerScript(enabled))
        if (rootAction.exitCode == QuickControlsContract.EXIT_SUCCESS) settings.synchronizePowerSave(enabled)
        mergeFallback(QuickControlsContract.BACKEND_NATIVE_POWER, nativeError, rootAction)
    }

    private fun setFlashlight(enabled: Boolean): ControlAction = try {
        hardware.setTorchEnabled(enabled)
        action(QuickControlsContract.BACKEND_NATIVE_CAMERA, output = QuickControlsContract.flashlightOutput(enabled))
    } catch (error: Exception) {
        action(QuickControlsContract.BACKEND_NATIVE_CAMERA, QuickControlsContract.EXIT_ERROR, error.toString())
    }

    private fun setAirplane(enabled: Boolean): ControlAction {
        if (system.isSecureKeyguardLocked()) {
            system.broadcastState(QuickControlsContract.STATUSBAR_SWITCH_AIRPLANE_MODE, enabled)
            return action(
                QuickControlsContract.BACKEND_NATIVE_SYSTEMUI_BROADCAST,
                output = QuickControlsContract.airplaneKeyguardOutput(enabled),
            )
        }
        return try {
            hardware.setAirplaneModeEnabled(enabled)
            action(QuickControlsContract.BACKEND_NATIVE_CONNECTIVITY, output = QuickControlsContract.airplaneOutput(enabled))
        } catch (nativeError: Exception) {
            settings.setAirplaneModeEnabled(enabled)
            system.broadcastAirplaneChanged(enabled)
            action(
                QuickControlsContract.BACKEND_NATIVE_SETTINGS,
                output = QuickControlsContract.airplaneFallbackOutput(enabled, nativeError.toString()),
            )
        }
    }

    private fun setRecordScreen(enabled: Boolean): ControlAction {
        if (!system.isUserUnlocked()) return recorderGate(QuickControlsContract.USER_LOCKED_OUTPUT)
        if (!system.isPackageInstalled(QuickControlsContract.SCREEN_RECORDER_PACKAGE)) {
            return recorderGate(QuickControlsContract.RECORDER_NOT_INSTALLED_OUTPUT)
        }
        if (settings.isRecorderActionActive()) {
            return action(
                QuickControlsContract.BACKEND_NATIVE_ACTIVITY,
                output = QuickControlsContract.RECORDER_ALREADY_RUNNING_OUTPUT,
            )
        }
        if (settings.isRecorderExternalMode()) return recorderGate(QuickControlsContract.RECORDER_EXTERNAL_MODE_OUTPUT)
        system.startScreenRecorder(enabled)
        return action(
            QuickControlsContract.BACKEND_NATIVE_ACTIVITY,
            output = QuickControlsContract.recordScreenOutput(enabled),
        )
    }

    private fun recorderGate(output: String) = action(
        QuickControlsContract.BACKEND_NATIVE_ACTIVITY,
        QuickControlsContract.EXIT_USAGE,
        output,
    )

    private fun settingsAction(
        enabled: Boolean,
        setter: (Boolean) -> Unit,
        output: (Boolean) -> String,
    ): ControlAction {
        setter(enabled)
        return action(QuickControlsContract.BACKEND_NATIVE_SETTINGS, output = output(enabled))
    }

    private fun mergeFallback(backend: String, error: Exception, rootAction: ControlAction) = ControlAction(
        rootAction.backend,
        rootAction.exitCode,
        QuickControlsContract.mergeFallbackOutput(backend, error.toString(), rootAction.exitCode, rootAction.output),
    )

    private fun available(
        key: String,
        enabled: Boolean,
        detail: String = "",
        isAvailable: Boolean = true,
    ) = QuickToggleState(
        key = key,
        enabled = enabled,
        available = isAvailable,
        momentary = key in QuickControlsContract.MOMENTARY_KEYS,
        detail = detail,
    )

    private fun unavailable(key: String, error: String) = QuickToggleState(
        key = key,
        enabled = false,
        available = false,
        momentary = key in QuickControlsContract.MOMENTARY_KEYS,
        error = error,
    )

    private fun action(
        backend: String,
        exitCode: Int = QuickControlsContract.EXIT_SUCCESS,
        output: String,
    ) = ControlAction(backend, exitCode, output)

    private fun wifiScript(enabled: Boolean) = if (enabled) {
        QuickControlsContract.WIFI_ENABLE_SCRIPT
    } else {
        QuickControlsContract.WIFI_DISABLE_SCRIPT
    }

    private fun dataScript(enabled: Boolean) = if (enabled) {
        QuickControlsContract.DATA_ENABLE_SCRIPT
    } else {
        QuickControlsContract.DATA_DISABLE_SCRIPT
    }

    private fun powerScript(enabled: Boolean) = if (enabled) {
        QuickControlsContract.POWER_SAVE_ON_SCRIPT
    } else {
        QuickControlsContract.POWER_SAVE_OFF_SCRIPT
    }

    companion object {
        @JvmStatic
        fun create(context: Context, momentary: MomentaryActionGateway): QuickControlsController {
            val settings = AndroidQuickControlsSettingsGateway(context)
            val hardware = AndroidQuickControlsHardwareGateway(context)
            return QuickControlsController(
                brightness = BrightnessController(settings, hardware),
                settings = settings,
                hardware = hardware,
                system = AndroidQuickControlsSystemGateway(context),
                root = KpRootCommandExecutor(),
                momentary = momentary,
            )
        }
    }
}
