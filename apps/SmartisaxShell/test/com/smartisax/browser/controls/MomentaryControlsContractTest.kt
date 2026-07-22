package com.smartisax.browser.controls

import org.junit.Assert.assertEquals
import org.junit.Test

class MomentaryControlsContractTest {
    @Test
    fun freezesDelaysThreadsOutputsAndPowerArguments() {
        assertEquals(600L, MomentaryControlsContract.SCREENSHOT_CHORD_DELAY_MS)
        assertEquals(1_500L, MomentaryControlsContract.SCREENSHOT_KEYGUARD_DELAY_MS)
        assertEquals(120L, MomentaryControlsContract.LOCK_SCREEN_DELAY_MS)
        assertEquals(80L, MomentaryControlsContract.POWER_KEY_DELAY_MS)
        assertEquals("SmartisaxScreenshotChord", MomentaryControlsContract.SCREENSHOT_THREAD)
        assertEquals("SmartisaxLockScreen", MomentaryControlsContract.LOCK_THREAD)
        assertEquals("native-inputmanager", MomentaryControlsContract.INPUT_BACKEND)
        assertEquals("native-power", MomentaryControlsContract.POWER_BACKEND)
        assertEquals("user_locked", MomentaryControlsContract.USER_LOCKED)
        assertEquals("screenshot_already_running", MomentaryControlsContract.SCREENSHOT_BUSY)
        assertEquals("input keyevent 26", MomentaryControlsContract.ROOT_POWER_SCRIPT)
        assertEquals(8, MomentaryControlsContract.GO_TO_SLEEP_REASON)
        assertEquals(0, MomentaryControlsContract.GO_TO_SLEEP_FLAGS)
        assertEquals(0, MomentaryControlsContract.INPUT_INJECT_MODE_ASYNC)
    }

    @Test
    fun keyRequestDefaultsAndEnumsArePlatformNeutral() {
        val request = MomentaryKeyRequest(
            MomentaryKeyAction.DOWN,
            MomentaryKey.VOLUME_DOWN,
            flags = 0,
            downTime = 11,
            eventTime = 12,
        )
        assertEquals(true, request.applyDefaultFlags)
        assertEquals(listOf("VOLUME_DOWN", "MENU", "POWER"), MomentaryKey.entries.map { it.name })
        assertEquals(listOf("DOWN", "UP"), MomentaryKeyAction.entries.map { it.name })
    }
}
