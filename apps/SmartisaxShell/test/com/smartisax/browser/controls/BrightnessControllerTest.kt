package com.smartisax.browser.controls

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrightnessControllerTest {
    @Test
    fun setClampsLowAndHighAndWritesFloatBeforeTemporaryDisplayAttempt() {
        val harness = Harness()
        assertEquals("brightness=1", harness.controller.set("-8").output)
        assertEquals(listOf("put:${1f / 255f}", "temporary:${1f / 255f}"), harness.events)

        harness.events.clear()
        assertEquals("brightness=255", harness.controller.set("999").output)
        assertEquals(listOf("put:1.0", "temporary:1.0"), harness.events)
    }

    @Test
    fun temporaryDisplayFailureIsIgnoredAfterPersistentWrite() {
        val harness = Harness(temporaryFailure = IllegalStateException("display"))

        val action = harness.controller.set("128")

        assertEquals(0, action.exitCode)
        assertEquals("brightness=128", action.output)
        assertEquals(2, harness.events.size)
    }

    @Test
    fun parseOrPersistentWriteFailureReturns125AndStillBuildsFullStatus() {
        val parse = Harness().controller.set(" 128 ")
        assertEquals(125, parse.exitCode)
        assertTrue(parse.output.contains("NumberFormatException"))

        val write = Harness(writeFailure = IllegalStateException("write"))
        val action = write.controller.set("128")
        assertEquals(125, action.exitCode)
        assertEquals("java.lang.IllegalStateException: write", action.output)
        assertEquals(listOf("put:${128f / 255f}"), write.events)
    }

    @Test
    fun stateUsesSystemOrGlobalAutoModeAndLevelBounds() {
        assertEquals(BrightnessState(1, automatic = false), Harness(value = Float.NaN).controller.state())
        assertEquals(BrightnessState(1, automatic = true), Harness(value = -2f, automatic = true).controller.state())
        assertEquals(BrightnessState(255, automatic = false), Harness(value = 4f).controller.state())
        assertEquals(BrightnessState(115, automatic = false), Harness(value = .45f).controller.state())
        assertEquals(BrightnessState(127, automatic = false), Harness(value = 126.5f / 255f).controller.state())
    }

    @Test
    fun asciiEdgeWhitespaceParsesButNbspNullEmptyAndOverflowReturn125() {
        val controller = Harness().controller
        assertEquals(0, controller.set(" \t128\r\n").exitCode)
        for (bad in listOf<String?>(" 128", "128 ", null, "", "999999999999999999999")) {
            assertEquals(125, controller.set(bad).exitCode)
        }
    }

    @Test
    fun ignoredPutFloatFalseStillAttemptsTemporaryDisplayButThrownWriteDoesNot() {
        val ignored = Harness(putResult = false)
        assertEquals(0, ignored.controller.set("64").exitCode)
        assertEquals(2, ignored.events.size)

        val thrown = Harness(writeFailure = IllegalStateException("write"))
        assertEquals(125, thrown.controller.set("64").exitCode)
        assertEquals(1, thrown.events.size)
        assertFalse(thrown.events.any { it.startsWith("temporary:") })
    }

    private class Harness(
        value: Float = .45f,
        automatic: Boolean = false,
        putResult: Boolean = true,
        writeFailure: RuntimeException? = null,
        temporaryFailure: RuntimeException? = null,
    ) {
        val events = mutableListOf<String>()
        val settings = object : BrightnessSettingsGateway {
            override fun brightnessFloat(): Float = value
            override fun putBrightnessFloat(value: Float): Boolean {
                events += "put:$value"
                writeFailure?.let { throw it }
                return putResult
            }
            override fun isAutoBrightnessEnabled(): Boolean = automatic
        }
        val hardware = BrightnessHardwareGateway { value: Float ->
            events += "temporary:$value"
            temporaryFailure?.let { throw it }
        }
        val controller = BrightnessController(settings, hardware)
    }
}
