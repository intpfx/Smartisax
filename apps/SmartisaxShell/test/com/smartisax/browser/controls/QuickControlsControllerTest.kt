package com.smartisax.browser.controls

import com.smartisax.browser.platform.RootCommandExecutor
import com.smartisax.browser.platform.QuickControlsHardwareGateway
import com.smartisax.browser.platform.QuickControlsSettingsGateway
import com.smartisax.browser.platform.QuickControlsSystemGateway
import com.smartisax.browser.platform.TorchPlatformState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickControlsControllerTest {
    @Test
    fun statusAggregatesExactOrderAndIsolatesTileFailure() {
        val harness = Harness()
        harness.hardware.wifiFailure = IllegalStateException("wifi state")

        val state = harness.controller.status()

        assertEquals(QuickControlsContract.ORDERED_KEYS, state.toggles.map { it.key })
        assertFalse(state.toggles.first().available)
        assertEquals("java.lang.IllegalStateException: wifi state", state.toggles.first().error)
        assertTrue(state.toggles.drop(1).all { it.available })
        assertEquals(setOf("screenshot", "lockScreen"), state.toggles.filter { it.momentary }.map { it.key }.toSet())
    }

    @Test
    fun unknownNullAndNbspUseLegacyTrimAndExitTwo() {
        val harness = Harness()
        for ((raw, clean) in listOf(null to "", "  nope\t" to "nope", " nope " to " nope ")) {
            val state = harness.controller.toggle(raw)
            assertEquals(clean, state.actionKey)
            assertEquals(ControlAction("native-settings", 2, "unknown_quick_toggle=$clean"), state.action)
        }
    }

    @Test
    fun everyNonMomentaryToggleUsesCurrentStateThenImmediatelyRereadsFullStatus() {
        val harness = Harness()
        QuickControlsContract.ORDERED_KEYS.filterNot(QuickControlsContract.MOMENTARY_KEYS::contains).forEach { key ->
            harness.events.clear()
            val state = harness.controller.toggle(key)
            assertEquals(key, state.actionKey)
            assertTrue(harness.events.any { it.startsWith("action:$key:true") })
            val actionIndex = harness.events.indexOfFirst { it.startsWith("action:$key:true") }
            assertTrue(harness.events.take(actionIndex).contains("state:$key"))
            val afterAction = harness.events.drop(actionIndex + 1)
            assertTrue(afterAction.contains("state:wifi"))
            assertTrue(afterAction.contains("state:recordScreen"))
            assertEquals(20, state.toggles.size)
        }
    }

    @Test
    fun wifiMobileAndPowerFallbackKeepExactBackendExitAndComposition() {
        val harness = Harness()
        harness.hardware.wifiWriteFailure = IllegalStateException("wifi")
        harness.root.answer = ControlAction("root", 7, "root failed\n")
        assertEquals(
            ControlAction("root", 7, "native-wifi[125] java.lang.IllegalStateException: wifi\nroot[7] root failed\n"),
            harness.controller.toggle("wifi").action,
        )

        harness.hardware.mobileWriteFailure = IllegalStateException("data")
        harness.root.answer = ControlAction("root", 124, "partial\ntimeout")
        assertEquals("root", harness.controller.toggle("mobileData").action?.backend)
        assertEquals(124, harness.controller.toggle("mobileData").action?.exitCode)

        harness.hardware.powerWriteFailure = IllegalStateException("power")
        harness.root.answer = ControlAction("root", 0, "")
        harness.controller.toggle("powerSave")
        assertTrue(harness.settings.powerSynchronized)
        assertEquals(QuickControlsContract.POWER_SAVE_ON_SCRIPT, harness.root.scripts.last())
    }

    @Test
    fun mobileNativeAndEveryRootExitKeepExactScriptBackendExitAndOutput() {
        val native = Harness()
        assertEquals(
            ControlAction("native-telephony", 0, "mobile_data=true"),
            native.controller.toggle("mobileData").action,
        )
        assertEquals(emptyList<String>(), native.root.scripts)

        for ((exit, rootOutput) in listOf(0 to "", 7 to "failed\n", 124 to "partial\ntimeout", 125 to "java.io.IOException: kp")) {
            val harness = Harness()
            harness.hardware.mobileWriteFailure = IllegalStateException("data")
            harness.root.answer = ControlAction("root", exit, rootOutput)

            val action = harness.controller.toggle("mobileData").action

            assertEquals(listOf(QuickControlsContract.DATA_ENABLE_SCRIPT), harness.root.scripts)
            assertEquals(
                ControlAction(
                    "root",
                    exit,
                    "native-telephony[125] java.lang.IllegalStateException: data\nroot[$exit] $rootOutput",
                ),
                action,
            )
        }
    }

    @Test
    fun powerNativeAndEveryRootExitResynchronizeOnlyOnSuccess() {
        val native = Harness()
        assertEquals(
            ControlAction("native-power", 0, "power_save=true"),
            native.controller.toggle("powerSave").action,
        )
        assertEquals(listOf(true), native.settings.powerSyncCalls)
        assertEquals(emptyList<String>(), native.root.scripts)

        for ((exit, rootOutput) in listOf(0 to "", 7 to "failed\n", 124 to "partial\ntimeout", 125 to "java.io.IOException: kp")) {
            val harness = Harness()
            harness.hardware.powerWriteFailure = IllegalStateException("power")
            harness.root.answer = ControlAction("root", exit, rootOutput)

            val action = harness.controller.toggle("powerSave").action

            assertEquals(listOf(QuickControlsContract.POWER_SAVE_ON_SCRIPT), harness.root.scripts)
            assertEquals(if (exit == 0) listOf(true) else emptyList(), harness.settings.powerSyncCalls)
            assertEquals(
                ControlAction(
                    "root",
                    exit,
                    "native-power[125] java.lang.IllegalStateException: power\nroot[$exit] $rootOutput",
                ),
                action,
            )
        }
    }

    @Test
    fun airplaneGatesBluetoothHotspotTntAndRecorderBranchesRemainExact() {
        val harness = Harness()
        harness.settings.airplane = true
        assertEquals(ControlAction("native-telephony", 2, "airplane_mode_on"), harness.controller.toggle("mobileData").action)
        assertEquals(ControlAction("native-wifi", 2, "airplane_mode_on"), harness.controller.toggle("hotspot").action)

        harness.settings.airplane = false
        harness.hardware.bluetoothAccepted = false
        assertEquals(1, harness.controller.toggle("bluetooth").action?.exitCode)
        assertEquals("wireless_tnt_settings_opened", harness.controller.toggle("wirelessTnt").action?.output)

        harness.system.userUnlocked = false
        assertEquals("user_locked", harness.controller.toggle("recordScreen").action?.output)
    }

    @Test
    fun screenshotAndLockDelegateOnlyToMomentaryAndStillRereadFullStatus() {
        val harness = Harness()
        for (key in listOf("screenshot", "lockScreen")) {
            harness.events.clear()
            val state = harness.controller.toggle(key)
            assertEquals("momentary:$key", state.action?.output)
            assertEquals("action:$key", harness.events.first())
            assertTrue(harness.events.drop(1).contains("state:wifi"))
            assertTrue(harness.events.drop(1).contains("state:recordScreen"))
            assertEquals(20, state.toggles.size)
        }
        assertEquals(listOf("screenshot", "lockScreen"), harness.momentary.calls)
    }

    @Test
    fun brightnessParseFailureStillReturnsCompleteFreshStatus() {
        val harness = Harness()
        val state = harness.controller.setBrightness(" 128")
        assertEquals("brightness", state.actionKey)
        assertEquals(125, state.action?.exitCode)
        assertEquals(20, state.toggles.size)
    }

    @Test
    fun settingsProviderNotificationAndBroadcastActionsKeepLegacyOrder() {
        val keep = Harness()
        keep.controller.toggle("keepScreenOn")
        assertTrue(keep.events.indexOf("action:keepScreenOn:true") < keep.events.indexOf("notification:790"))

        val reading = Harness()
        reading.controller.toggle("readingMode")
        assertTrue(reading.events.indexOf("action:readingMode:true") < reading.events.indexOf("provider:true"))
        assertTrue(reading.events.indexOf("provider:true") < reading.events.indexOf("inversion:off"))
        assertTrue(reading.events.indexOf("inversion:off") < reading.events.indexOf("notification:791"))

        val dnd = Harness()
        dnd.controller.toggle("dnd")
        assertTrue(dnd.events.indexOf("action:dnd:true") < dnd.events.indexOf("broadcast:${QuickControlsContract.DND_UPDATE_ACTION}"))

        val eyes = Harness()
        assertEquals("protect_eyes=true", eyes.controller.toggle("protectEyes").action?.output)
        assertTrue(eyes.events.contains("action:protectEyes:true"))
    }

    @Test
    fun rotationAirplaneAndRecorderFallbackBranchesKeepExactActions() {
        val rotation = Harness()
        rotation.hardware.rotationWriteFailure = IllegalStateException("rotation")
        assertEquals(
            ControlAction(
                "native-settings",
                0,
                "auto_rotate=true\nrotation_policy_fallback=java.lang.IllegalStateException: rotation",
            ),
            rotation.controller.toggle("autoRotate").action,
        )

        val keyguard = Harness()
        keyguard.system.secureKeyguard = true
        assertEquals(
            ControlAction("native-systemui-broadcast", 0, "airplane_keyguard_broadcast=true"),
            keyguard.controller.toggle("airplane").action,
        )

        val fallback = Harness()
        fallback.hardware.airplaneWriteFailure = IllegalStateException("connectivity")
        assertEquals(
            "airplane=true\nconnectivity_fallback=java.lang.IllegalStateException: connectivity",
            fallback.controller.toggle("airplane").action?.output,
        )

        val missing = Harness()
        missing.system.packageInstalled = false
        assertEquals("screen_recorder_not_installed", missing.controller.toggle("recordScreen").action?.output)
        val external = Harness()
        external.settings.recorderExternal = true
        assertEquals("screen_recorder_external_mode", external.controller.toggle("recordScreen").action?.output)
        val running = Harness()
        running.settings.recorderRunning = true
        assertEquals("screen_recorder_already_running", running.controller.toggle("recordScreen").action?.output)
    }

    private class Harness {
        val events = mutableListOf<String>()
        val settings = FakeSettings(events)
        val hardware = FakeHardware(events)
        val system = FakeSystem(events)
        val root = FakeRoot()
        val momentary = FakeMomentary(events)
        val brightness = BrightnessController(settings, hardware)
        val controller = QuickControlsController(brightness, settings, hardware, system, root, momentary)
    }

    private class FakeRoot : RootCommandExecutor {
        var answer = ControlAction("root", 0, "")
        val scripts = mutableListOf<String>()
        override fun execute(script: String): ControlAction { scripts += script; return answer }
    }

    private class FakeMomentary(private val events: MutableList<String>) : MomentaryActionGateway {
        val calls = mutableListOf<String>()
        override fun scheduleScreenshot() = ControlAction("native-inputmanager", 0, "momentary:screenshot").also {
            calls += "screenshot"; events += "action:screenshot"
        }
        override fun scheduleLockScreen() = ControlAction("native-power", 0, "momentary:lockScreen").also {
            calls += "lockScreen"; events += "action:lockScreen"
        }
    }

    private class FakeSettings(private val events: MutableList<String>) : QuickControlsSettingsGateway {
        var airplane = false
        var powerSynchronized = false
        val powerSyncCalls = mutableListOf<Boolean>()
        var recorderExternal = false
        var recorderRunning = false
        private val states = mutableMapOf<String, Boolean>()
        private fun read(key: String): Boolean { events += "state:$key"; return states[key] ?: false }
        private fun write(key: String, value: Boolean) { events += "action:$key:$value"; states[key] = value }
        override fun brightnessFloat() = .45f
        override fun putBrightnessFloat(value: Float) = true
        override fun isAutoBrightnessEnabled() = read("autoBrightness")
        override fun setAutoBrightnessEnabled(enabled: Boolean) = write("autoBrightness", enabled)
        override fun isLocationEnabled() = read("location")
        override fun setLocationEnabled(enabled: Boolean) = write("location", enabled)
        override fun isKeepScreenOnEnabled() = read("keepScreenOn")
        override fun setKeepScreenOnEnabled(enabled: Boolean) = write("keepScreenOn", enabled)
        override fun isProtectEyesEnabled() = read("protectEyes")
        override fun isReadingModeEnabled() = read("readingMode")
        override fun setReadingModeEnabled(enabled: Boolean) = write("readingMode", enabled)
        override fun wirelessCastName() = "cast"
        override fun isWirelessDisplayEnabled() = read("wirelessTnt")
        override fun setWirelessDisplayEnabled(enabled: Boolean) = write("wirelessTnt", enabled)
        override fun clearWirelessCastName() = Unit
        override fun isDndEnabled() = read("dnd")
        override fun setDndEnabled(enabled: Boolean) = write("dnd", enabled)
        override fun isPowerSaveEnabled() = read("powerSave")
        override fun synchronizePowerSave(enabled: Boolean) {
            powerSynchronized = true
            powerSyncCalls += enabled
            write("powerSave", enabled)
        }
        override fun isVibrateEnabled() = read("vibrate")
        override fun setVibrateEnabled(enabled: Boolean) = write("vibrate", enabled)
        override fun isMuteEnabled() = read("mute")
        override fun setMuteEnabled(enabled: Boolean) = write("mute", enabled)
        override fun isAirplaneModeEnabled(): Boolean { events += "state:airplane"; return airplane }
        override fun mobileDataFallbackEnabled() = read("mobileData")
        override fun autoRotateFallbackEnabled() = read("autoRotate")
        override fun setAutoRotateFallbackEnabled(enabled: Boolean) = write("autoRotate", enabled)
        override fun setAirplaneModeEnabled(enabled: Boolean) { airplane = enabled; events += "action:airplane:$enabled" }
        override fun isRecorderRunning(): Boolean { events += "state:recordScreen"; return recorderRunning || read("recordScreen") }
        override fun isRecorderExternalMode() = recorderExternal
    }

    private class FakeHardware(private val events: MutableList<String>) : QuickControlsHardwareGateway, BrightnessHardwareGateway {
        var wifiFailure: RuntimeException? = null
        var wifiWriteFailure: RuntimeException? = null
        var mobileWriteFailure: RuntimeException? = null
        var powerWriteFailure: RuntimeException? = null
        var rotationWriteFailure: RuntimeException? = null
        var airplaneWriteFailure: RuntimeException? = null
        var bluetoothAccepted: Boolean? = true
        private val states = mutableMapOf<String, Boolean>()
        private fun state(key: String): Boolean { events += "state:$key"; return states[key] ?: false }
        private fun action(key: String, enabled: Boolean) { events += "action:$key:$enabled"; states[key] = enabled }
        override fun wifiStateEnabled(): Boolean { events += "state:wifi"; wifiFailure?.let { throw it }; return states["wifi"] ?: false }
        override fun wifiLabel() = "wifi"
        override fun setWifiEnabled(enabled: Boolean) { action("wifi", enabled); wifiWriteFailure?.let { throw it } }
        override fun mobileDataNativeEnabled() = state("mobileData")
        override fun setMobileDataEnabled(enabled: Boolean) { action("mobileData", enabled); mobileWriteFailure?.let { throw it } }
        override fun bluetoothEnabled() = state("bluetooth")
        override fun setBluetoothEnabled(enabled: Boolean): Boolean? { action("bluetooth", enabled); return bluetoothAccepted }
        override fun hotspotEnabled() = state("hotspot")
        override fun setHotspotEnabled(enabled: Boolean) = action("hotspot", enabled)
        override fun autoRotateNativeEnabled() = state("autoRotate")
        override fun setAutoRotateNativeEnabled(enabled: Boolean) { action("autoRotate", enabled); rotationWriteFailure?.let { throw it } }
        override fun setTemporaryBrightness(value: Float) = Unit
        override fun disconnectWirelessDisplay() = Unit
        override fun setPowerSaveEnabled(enabled: Boolean) { action("powerSave", enabled); powerWriteFailure?.let { throw it } }
        override fun torchState() = TorchPlatformState(state("flashlight"), true)
        override fun setTorchEnabled(enabled: Boolean) = action("flashlight", enabled)
        override fun setAirplaneModeEnabled(enabled: Boolean) { action("airplane", enabled); airplaneWriteFailure?.let { throw it } }
        override fun userActivity() = Unit
    }

    private class FakeSystem(private val events: MutableList<String>) : QuickControlsSystemGateway {
        var userUnlocked = true
        var secureKeyguard = false
        var packageInstalled = true
        override fun isSecureKeyguardLocked() = secureKeyguard
        override fun isUserUnlocked() = userUnlocked
        override fun isPackageInstalled(packageName: String) = packageInstalled
        override fun broadcastState(action: String, enabled: Boolean) { events += "action:broadcast:$enabled" }
        override fun broadcast(action: String) { events += "broadcast:$action" }
        override fun broadcastAirplaneChanged(enabled: Boolean) = Unit
        override fun startProtectEyes(enabled: Boolean) { events += "action:protectEyes:$enabled" }
        override fun callReadMode(enabled: Boolean) { events += "provider:$enabled" }
        override fun setColorInversionDisabled() { events += "inversion:off" }
        override fun showNotification(id: Int, title: String, text: String) { events += "notification:$id" }
        override fun cancelNotification(id: Int) { events += "cancel:$id" }
        override fun openWirelessDisplaySettings() { events += "action:wirelessTnt:true" }
        override fun startScreenRecorder(enabled: Boolean) { events += "action:recordScreen:$enabled" }
    }
}
