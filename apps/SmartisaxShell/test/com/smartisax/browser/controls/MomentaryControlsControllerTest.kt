package com.smartisax.browser.controls

import org.junit.Assert.*
import org.junit.Test

class MomentaryControlsControllerTest {
    @Test fun screenshotGateOrderAndScheduledOutput() {
        val p = FakePlatform(userUnlocked = false)
        val c = MomentaryControlsController(p) { error("root") }
        assertEquals(ControlAction("native-inputmanager", 2, "user_locked"), c.scheduleScreenshot())
        assertTrue(p.threads.isEmpty())
        p.userUnlocked = true
        assertEquals(ControlAction("native-inputmanager", 0, "screenshot_chord_scheduled delay_ms=600"), c.scheduleScreenshot())
        assertEquals(listOf("SmartisaxScreenshotChord"), p.threads.map { it.first })
        assertEquals(ControlAction("native-inputmanager", 1, "screenshot_already_running"), c.scheduleScreenshot())
    }

    @Test fun screenshotUsesKeyguardDelayExactOrderFlagsAndFinallyCleanup() {
        val p = FakePlatform(userUnlocked = true, keyguardLocked = true, times = mutableListOf(10, 20))
        val c = MomentaryControlsController(p) { error("root") }
        assertEquals(0, c.scheduleScreenshot().exitCode)
        p.threads.single().second.invoke()
        assertEquals(listOf(1500L), p.sleeps)
        assertEquals(listOf(
            MomentaryKeyRequest(MomentaryKeyAction.DOWN, MomentaryKey.VOLUME_DOWN, 0, 10, 10),
            MomentaryKeyRequest(MomentaryKeyAction.DOWN, MomentaryKey.MENU, 0, 10, 10),
            MomentaryKeyRequest(MomentaryKeyAction.UP, MomentaryKey.VOLUME_DOWN, 32, 10, 20),
            MomentaryKeyRequest(MomentaryKeyAction.UP, MomentaryKey.MENU, 32, 10, 20),
        ), p.keys)
        assertEquals(0, c.scheduleScreenshot().exitCode)
    }

    @Test fun screenshotSwallowsWorkerExceptionAndStartFailureLeavesBusyStuck() {
        val p = FakePlatform(userUnlocked = true).apply { injectFailureAt = 1 }
        val c = MomentaryControlsController(p) { error("root") }
        c.scheduleScreenshot(); p.threads.single().second.invoke()
        assertEquals(0, c.scheduleScreenshot().exitCode)
        val startFail = FakePlatform(userUnlocked = true).apply { startFailure = IllegalStateException("start") }
        val stuck = MomentaryControlsController(startFail) { error("root") }
        try { stuck.scheduleScreenshot(); fail() } catch (_: IllegalStateException) {}
        startFail.startFailure = null
        assertEquals(1, stuck.scheduleScreenshot().exitCode)
    }

    @Test fun lockUsesSleepGoToSleepThenPowerAndRootsOnlyOnInjectionException() {
        val roots = mutableListOf<String>()
        val p = FakePlatform(userUnlocked = true, times = mutableListOf(30, 40))
        p.sleepResult = ControlAction("native-power", 125, "native failed")
        val c = MomentaryControlsController(p) { script -> roots += script; ControlAction("root", 0, "ok") }
        assertEquals(ControlAction("native-power", 0, "lock_screen_scheduled delay_ms=120"), c.scheduleLockScreen())
        assertEquals("SmartisaxLockScreen", p.threads.single().first)
        p.threads.single().second.invoke()
        assertEquals(listOf(120L, 80L), p.sleeps)
        assertEquals(listOf(
            MomentaryKeyRequest(MomentaryKeyAction.DOWN, MomentaryKey.POWER, 0, 30, 30),
            MomentaryKeyRequest(MomentaryKeyAction.UP, MomentaryKey.POWER, 0, 30, 40),
        ), p.keys)
        assertTrue(roots.isEmpty())

        val failing = FakePlatform(userUnlocked = true, times = mutableListOf(50)).apply {
            sleepResult = ControlAction("native-power", 125, "native failed")
            injectFailureAt = 1
        }
        val c2 = MomentaryControlsController(failing) { script -> roots += script; ControlAction("root", 0, "ok") }
        c2.scheduleLockScreen(); failing.threads.single().second.invoke()
        assertEquals(listOf("input keyevent 26"), roots)
    }

    @Test fun successfulGoToSleepShortCircuitsPowerAndRoot() {
        val p = FakePlatform(userUnlocked = true)
        p.sleepResult = ControlAction("native-power", 0, "lock_screen=go_to_sleep")
        val c = MomentaryControlsController(p) { error("root") }
        c.scheduleLockScreen(); p.threads.single().second.invoke()
        assertEquals(listOf(120L), p.sleeps)
        assertTrue(p.keys.isEmpty())
    }

    private class FakePlatform(
        var userUnlocked: Boolean,
        var keyguardLocked: Boolean = false,
        val times: MutableList<Long> = mutableListOf(1, 2),
    ) : MomentaryPlatformGateway {
        val threads = mutableListOf<Pair<String, () -> Unit>>()
        val sleeps = mutableListOf<Long>()
        val keys = mutableListOf<MomentaryKeyRequest>()
        var injectFailureAt = -1
        var startFailure: RuntimeException? = null
        var sleepResult = ControlAction("native-power", 0, "lock_screen=go_to_sleep")
        override fun isUserUnlocked() = userUnlocked
        override fun isKeyguardLocked() = keyguardLocked
        override fun uptimeMillis() = times.removeFirst()
        override fun sleep(millis: Long) { sleeps += millis }
        override fun startThread(name: String, block: () -> Unit) {
            startFailure?.let { throw it }
            threads += name to block
        }
        override fun injectKeyEvent(request: MomentaryKeyRequest) {
            if (keys.size + 1 == injectFailureAt) throw IllegalStateException("inject")
            keys += request
        }
        override fun goToSleepForLockScreen() = sleepResult
    }
}
