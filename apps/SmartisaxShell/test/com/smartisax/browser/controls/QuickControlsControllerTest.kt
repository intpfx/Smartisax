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
    fun nativeAndSettingsRoutesReturnGoldenActionsAndCallExactGateways() {
        val wifi = Harness()
        assertEquals(
            ControlAction("native-wifi", 0, "wifi=true"),
            wifi.controller.toggle("wifi").action,
        )
        assertTrue(wifi.events.contains("action:wifi:true"))

        data class SettingsCase(
            val key: String,
            val expected: ControlAction,
            val requiredEvents: List<String>,
        )

        val cases = listOf(
            SettingsCase(
                "location",
                ControlAction("native-settings", 0, "location=true"),
                listOf("action:location:true"),
            ),
            SettingsCase(
                "autoBrightness",
                ControlAction("native-settings", 0, "auto_brightness=true"),
                listOf("action:autoBrightness:true"),
            ),
            SettingsCase(
                "keepScreenOn",
                ControlAction("native-settings", 0, "keep_screen_on=true"),
                listOf("action:keepScreenOn:true", "notification:790"),
            ),
            SettingsCase(
                "protectEyes",
                ControlAction("native-settings-service", 0, "protect_eyes=true"),
                listOf("action:protectEyes:true"),
            ),
            SettingsCase(
                "readingMode",
                ControlAction("native-settings", 0, "reading_mode=true"),
                listOf("action:readingMode:true", "provider:true", "inversion:off", "notification:791"),
            ),
            SettingsCase(
                "dnd",
                ControlAction("native-settings", 0, "dnd=true"),
                listOf("action:dnd:true", "broadcast:${QuickControlsContract.DND_UPDATE_ACTION}"),
            ),
            SettingsCase(
                "vibrate",
                ControlAction("native-settings", 0, "vibrate=true"),
                listOf("action:vibrate:true"),
            ),
            SettingsCase(
                "mute",
                ControlAction("native-settings", 0, "mute=true"),
                listOf("action:mute:true"),
            ),
        )

        for (case in cases) {
            val harness = Harness()
            assertEquals(case.key, case.expected, harness.controller.toggle(case.key).action)
            for (event in case.requiredEvents) assertTrue("${case.key}: $event", harness.events.contains(event))
        }
    }

    @Test
    fun hardwareAndSystemBranchesReturnGoldenActionsAndCallExactGateways() {
        val mobileKeyguard = Harness().also { it.system.secureKeyguard = true }
        assertEquals(
            ControlAction("native-systemui-broadcast", 0, "mobile_data_keyguard_broadcast=true"),
            mobileKeyguard.controller.toggle("mobileData").action,
        )
        assertTrue(
            mobileKeyguard.events.contains(
                "broadcastState:${QuickControlsContract.STATUSBAR_SWITCH_MOBILE_MODE}:true",
            ),
        )

        for ((accepted, expected) in listOf(
            null to ControlAction("native-bluetooth", 2, "bluetooth_adapter_unavailable"),
            true to ControlAction("native-bluetooth", 0, "bluetooth=true accepted=true"),
            false to ControlAction("native-bluetooth", 1, "bluetooth=true accepted=false"),
        )) {
            val bluetooth = Harness().also { it.hardware.bluetoothAccepted = accepted }
            assertEquals(expected, bluetooth.controller.toggle("bluetooth").action)
            assertTrue(bluetooth.events.contains("action:bluetooth:true"))
        }

        val hotspotGate = Harness().also { it.settings.airplane = true }
        assertEquals(
            ControlAction("native-wifi", 2, "airplane_mode_on"),
            hotspotGate.controller.toggle("hotspot").action,
        )
        assertFalse(hotspotGate.events.contains("action:hotspot:true"))
        val hotspotNative = Harness()
        assertEquals(
            ControlAction("native-wifi", 0, "hotspot=true"),
            hotspotNative.controller.toggle("hotspot").action,
        )
        assertTrue(hotspotNative.events.contains("action:hotspot:true"))
        val hotspotError = Harness().also {
            it.hardware.hotspotWriteFailure = IllegalStateException("hotspot")
        }
        assertEquals(
            ControlAction("native-wifi", 125, "java.lang.IllegalStateException: hotspot"),
            hotspotError.controller.toggle("hotspot").action,
        )

        val tntEnable = Harness()
        assertEquals(
            ControlAction("native-settings-activity", 0, "wireless_tnt_settings_opened"),
            tntEnable.controller.toggle("wirelessTnt").action,
        )
        assertTrue(tntEnable.events.contains("action:wirelessTnt:true"))
        val tntDisable = Harness().also {
            it.settings.prime("wirelessTnt", true)
            it.hardware.prime("wifi", true)
        }
        assertEquals(
            ControlAction("native-settings", 0, "wireless_tnt=false"),
            tntDisable.controller.toggle("wirelessTnt").action,
        )
        assertTrue(tntDisable.events.contains("action:wirelessDisplay:disconnect"))
        assertTrue(tntDisable.events.contains("action:wirelessCastName:clear"))
        assertTrue(tntDisable.events.contains("action:wirelessTnt:false"))

        val rotationNative = Harness()
        assertEquals(
            ControlAction("native-rotation-policy", 0, "auto_rotate=true"),
            rotationNative.controller.toggle("autoRotate").action,
        )
        assertTrue(rotationNative.events.contains("action:autoRotate:true"))
        val rotationFallback = Harness().also {
            it.hardware.rotationWriteFailure = IllegalStateException("rotation")
        }
        assertEquals(
            ControlAction(
                "native-settings",
                0,
                "auto_rotate=true\nrotation_policy_fallback=java.lang.IllegalStateException: rotation",
            ),
            rotationFallback.controller.toggle("autoRotate").action,
        )
        assertTrue(rotationFallback.events.contains("action:autoRotate:true"))

        val flashlight = Harness()
        assertEquals(
            ControlAction("native-camera", 0, "flashlight=true"),
            flashlight.controller.toggle("flashlight").action,
        )
        assertTrue(flashlight.events.contains("action:flashlight:true"))
        val flashlightError = Harness().also {
            it.hardware.torchWriteFailure = IllegalStateException("torch")
        }
        assertEquals(
            ControlAction("native-camera", 125, "java.lang.IllegalStateException: torch"),
            flashlightError.controller.toggle("flashlight").action,
        )

        val airplaneKeyguard = Harness().also { it.system.secureKeyguard = true }
        assertEquals(
            ControlAction("native-systemui-broadcast", 0, "airplane_keyguard_broadcast=true"),
            airplaneKeyguard.controller.toggle("airplane").action,
        )
        assertTrue(
            airplaneKeyguard.events.contains(
                "broadcastState:${QuickControlsContract.STATUSBAR_SWITCH_AIRPLANE_MODE}:true",
            ),
        )
        val airplaneNative = Harness()
        assertEquals(
            ControlAction("native-connectivity", 0, "airplane=true"),
            airplaneNative.controller.toggle("airplane").action,
        )
        assertTrue(airplaneNative.events.contains("action:airplane:true"))
        val airplaneFallback = Harness().also {
            it.hardware.airplaneWriteFailure = IllegalStateException("connectivity")
        }
        assertEquals(
            ControlAction(
                "native-settings",
                0,
                "airplane=true\nconnectivity_fallback=java.lang.IllegalStateException: connectivity",
            ),
            airplaneFallback.controller.toggle("airplane").action,
        )
        assertTrue(airplaneFallback.events.contains("action:airplane:true"))
        assertTrue(airplaneFallback.events.contains("broadcastAirplaneChanged:true"))
    }

    @Test
    fun recorderMomentaryAndDefensiveBranchesPreserveExactActionsAndCalls() {
        data class RecorderCase(
            val configure: (Harness) -> Unit,
            val expected: ControlAction,
            val launchExpected: Boolean,
        )
        val recorderCases = listOf(
            RecorderCase(
                { it.system.userUnlocked = false },
                ControlAction("native-activity", 2, "user_locked"),
                false,
            ),
            RecorderCase(
                { it.system.packageInstalled = false },
                ControlAction("native-activity", 2, "screen_recorder_not_installed"),
                false,
            ),
            RecorderCase(
                { it.settings.recorderExternal = true },
                ControlAction("native-activity", 2, "screen_recorder_external_mode"),
                false,
            ),
            RecorderCase(
                { it.settings.recorderStatus = true },
                ControlAction("native-activity", 0, "screen_recorder_already_running"),
                false,
            ),
            RecorderCase(
                {},
                ControlAction("native-activity", 0, "record_screen=true"),
                true,
            ),
        )
        for (case in recorderCases) {
            val harness = Harness().also(case.configure)
            assertEquals(case.expected, harness.controller.toggle("recordScreen").action)
            assertEquals(case.launchExpected, harness.events.contains("action:recordScreen:true"))
        }

        val momentary = Harness()
        val expectedMomentary = mapOf(
            "screenshot" to ControlAction("native-inputmanager", 1, "screenshot_gate"),
            "lockScreen" to ControlAction("native-power", 125, "lock_failed"),
        )
        momentary.momentary.screenshotAnswer = expectedMomentary.getValue("screenshot")
        momentary.momentary.lockAnswer = expectedMomentary.getValue("lockScreen")
        for ((key, expected) in expectedMomentary) {
            momentary.events.clear()
            val state = momentary.controller.toggle(key)
            assertEquals(expected, state.action)
            assertEquals("action:$key", momentary.events.first())
            assertEquals(QuickControlsContract.ORDERED_KEYS, state.toggles.map { it.key })
            assertTrue(momentary.events.drop(1).contains("state:wifi"))
            assertTrue(momentary.events.drop(1).contains("state:recordScreen"))
        }

        val generic = Harness().also { it.settings.writeFailureKey = "location" }
        assertEquals(
            ControlAction("native-settings", 125, "java.lang.IllegalStateException: setting location"),
            generic.controller.toggle("location").action,
        )
        assertTrue(generic.events.contains("action:location:true"))

        @Suppress("UNCHECKED_CAST")
        val orderedKeys = QuickControlsContract.ORDERED_KEYS as MutableList<String>
        val original = orderedKeys[0]
        orderedKeys[0] = "knownButUnhandled"
        try {
            assertEquals(
                ControlAction("native-settings", 2, "unhandled_quick_toggle=knownButUnhandled"),
                Harness().controller.toggle("knownButUnhandled").action,
            )
        } finally {
            orderedKeys[0] = original
        }
    }

    @Test
    fun recorderShowStatusControlsTileButDoesNotTriggerAlreadyRunningActionGate() {
        val harness = Harness().also {
            it.settings.recorderStatus = false
            it.settings.recorderShowStatus = true
        }

        val state = harness.controller.toggle("recordScreen")

        assertEquals(
            ControlAction("native-activity", 0, "record_screen=false"),
            state.action,
        )
        assertTrue(harness.events.contains("action:recordScreen:false"))
        assertTrue(state.toggles.single { it.key == "recordScreen" }.enabled)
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
        running.settings.recorderStatus = true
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
        var screenshotAnswer = ControlAction("native-inputmanager", 0, "momentary:screenshot")
        var lockAnswer = ControlAction("native-power", 0, "momentary:lockScreen")
        override fun scheduleScreenshot() = screenshotAnswer.also {
            calls += "screenshot"; events += "action:screenshot"
        }
        override fun scheduleLockScreen() = lockAnswer.also {
            calls += "lockScreen"; events += "action:lockScreen"
        }
    }

    private class FakeSettings(private val events: MutableList<String>) : QuickControlsSettingsGateway {
        var airplane = false
        var powerSynchronized = false
        val powerSyncCalls = mutableListOf<Boolean>()
        var recorderExternal = false
        var recorderStatus = false
        var recorderShowStatus = false
        var writeFailureKey: String? = null
        private val states = mutableMapOf<String, Boolean>()
        fun prime(key: String, enabled: Boolean) { states[key] = enabled }
        private fun read(key: String): Boolean { events += "state:$key"; return states[key] ?: false }
        private fun write(key: String, value: Boolean) {
            events += "action:$key:$value"
            if (writeFailureKey == key) throw IllegalStateException("setting $key")
            states[key] = value
        }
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
        override fun clearWirelessCastName() { events += "action:wirelessCastName:clear" }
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
        override fun isRecorderTileEnabled(): Boolean {
            events += "state:recordScreen"
            return recorderStatus || recorderShowStatus || read("recordScreen")
        }
        override fun isRecorderActionActive() = recorderStatus
        override fun isRecorderExternalMode() = recorderExternal
    }

    private class FakeHardware(private val events: MutableList<String>) : QuickControlsHardwareGateway, BrightnessHardwareGateway {
        var wifiFailure: RuntimeException? = null
        var wifiWriteFailure: RuntimeException? = null
        var mobileWriteFailure: RuntimeException? = null
        var powerWriteFailure: RuntimeException? = null
        var hotspotWriteFailure: RuntimeException? = null
        var rotationWriteFailure: RuntimeException? = null
        var torchWriteFailure: RuntimeException? = null
        var airplaneWriteFailure: RuntimeException? = null
        var bluetoothAccepted: Boolean? = true
        private val states = mutableMapOf<String, Boolean>()
        fun prime(key: String, enabled: Boolean) { states[key] = enabled }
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
        override fun setHotspotEnabled(enabled: Boolean) {
            action("hotspot", enabled)
            hotspotWriteFailure?.let { throw it }
        }
        override fun autoRotateNativeEnabled() = state("autoRotate")
        override fun setAutoRotateNativeEnabled(enabled: Boolean) { action("autoRotate", enabled); rotationWriteFailure?.let { throw it } }
        override fun setTemporaryBrightness(value: Float) = Unit
        override fun disconnectWirelessDisplay() { events += "action:wirelessDisplay:disconnect" }
        override fun setPowerSaveEnabled(enabled: Boolean) { action("powerSave", enabled); powerWriteFailure?.let { throw it } }
        override fun torchState() = TorchPlatformState(state("flashlight"), true)
        override fun setTorchEnabled(enabled: Boolean) {
            action("flashlight", enabled)
            torchWriteFailure?.let { throw it }
        }
        override fun setAirplaneModeEnabled(enabled: Boolean) { action("airplane", enabled); airplaneWriteFailure?.let { throw it } }
        override fun userActivity() = Unit
    }

    private class FakeSystem(private val events: MutableList<String>) : QuickControlsSystemGateway {
        var userUnlocked = true
        var secureKeyguard = false
        var packageInstalled = true
        override fun isSecureKeyguardLocked() = secureKeyguard
        override fun isUserUnlocked() = userUnlocked
        override fun isPackageInstalled(packageName: String): Boolean {
            events += "package:$packageName"
            return packageInstalled
        }
        override fun broadcastState(action: String, enabled: Boolean) { events += "broadcastState:$action:$enabled" }
        override fun broadcast(action: String) { events += "broadcast:$action" }
        override fun broadcastAirplaneChanged(enabled: Boolean) { events += "broadcastAirplaneChanged:$enabled" }
        override fun startProtectEyes(enabled: Boolean) { events += "action:protectEyes:$enabled" }
        override fun callReadMode(enabled: Boolean) { events += "provider:$enabled" }
        override fun setColorInversionDisabled() { events += "inversion:off" }
        override fun showNotification(id: Int, title: String, text: String) { events += "notification:$id" }
        override fun cancelNotification(id: Int) { events += "cancel:$id" }
        override fun openWirelessDisplaySettings() { events += "action:wirelessTnt:true" }
        override fun startScreenRecorder(enabled: Boolean) { events += "action:recordScreen:$enabled" }
    }
}
