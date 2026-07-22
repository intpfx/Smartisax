package com.smartisax.browser.platform

import android.content.Context
import android.os.PowerManager
import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyEvent
import androidx.test.core.app.ApplicationProvider
import com.smartisax.browser.controls.ControlAction
import com.smartisax.browser.controls.MomentaryKey
import com.smartisax.browser.controls.MomentaryKeyAction
import com.smartisax.browser.controls.MomentaryKeyRequest
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MomentaryControlsGatewayTest {
    @After fun clearInterrupt() { Thread.interrupted() }

    @Test fun userAndKeyguardDefaultsAndExceptionsMatchLegacy() {
        val access = FakeAccess()
        val gateway = AndroidMomentaryControlsGateway(access)
        assertTrue(gateway.isUserUnlocked())
        assertFalse(gateway.isKeyguardLocked())
        access.userThrow = true
        access.keyguardThrow = true
        assertTrue(gateway.isUserUnlocked())
        assertFalse(gateway.isKeyguardLocked())
        access.userThrow = false
        access.keyguardThrow = false
        access.user = false
        access.keyguard = true
        assertFalse(gateway.isUserUnlocked())
        assertTrue(gateway.isKeyguardLocked())
    }

    @Test fun everyRequestBuildsAndInjectsAnIndependentExactKeyEvent() {
        val access = FakeAccess()
        val gateway = AndroidMomentaryControlsGateway(access)
        gateway.injectKeyEvent(MomentaryKeyRequest(MomentaryKeyAction.DOWN, MomentaryKey.VOLUME_DOWN, 0, 10, 10))
        gateway.injectKeyEvent(MomentaryKeyRequest(MomentaryKeyAction.UP, MomentaryKey.MENU, KeyEvent.FLAG_CANCELED, 10, 20))
        gateway.injectKeyEvent(MomentaryKeyRequest(MomentaryKeyAction.DOWN, MomentaryKey.POWER, 0, 30, 30))
        assertEquals(3, access.injected.size)
        val volume = access.injected[0]
        assertEquals(KeyEvent.ACTION_DOWN, volume.action)
        assertEquals(KeyEvent.KEYCODE_VOLUME_DOWN, volume.keyCode)
        assertEquals(InputDevice.SOURCE_KEYBOARD, volume.source)
        assertEquals(0, volume.repeatCount)
        assertTrue(volume.flags and KeyEvent.FLAG_FROM_SYSTEM != 0)
        assertTrue(volume.flags and KeyEvent.FLAG_VIRTUAL_HARD_KEY != 0)
        val menu = access.injected[1]
        assertEquals(KeyEvent.ACTION_UP, menu.action)
        assertEquals(KeyEvent.KEYCODE_MENU, menu.keyCode)
        assertTrue(menu.flags and KeyEvent.FLAG_CANCELED != 0)
        assertEquals(10L, menu.downTime)
        assertEquals(20L, menu.eventTime)
        assertEquals(KeyEvent.KEYCODE_POWER, access.injected[2].keyCode)
        assertEquals(listOf(0, 0, 0), access.modes)
    }

    @Test fun goToSleepUsesExactReasonFlagsAndMapsExceptions() {
        val access = FakeAccess()
        val gateway = AndroidMomentaryControlsGateway(access)
        assertEquals(ControlAction("native-power", 0, "lock_screen=go_to_sleep"), gateway.goToSleepForLockScreen())
        assertEquals(listOf(Triple(77L, 8, 0)), access.sleepCalls)
        access.powerFailure = IllegalStateException("power")
        val failed = gateway.goToSleepForLockScreen()
        assertEquals("native-power", failed.backend)
        assertEquals(125, failed.exitCode)
        assertTrue(failed.output.contains("power"))
        access.powerFailure = null
        access.managerAvailable = false
        assertEquals(125, gateway.goToSleepForLockScreen().exitCode)
    }

    @Test fun interruptedSleepRestoresCurrentThreadInterrupt() {
        val access = FakeAccess().apply { interruptSleep = true }
        AndroidMomentaryControlsGateway(access).sleep(120)
        assertTrue(Thread.currentThread().isInterrupted)
    }

    private class FakeAccess : MomentaryAndroidAccess {
        private val context = ApplicationProvider.getApplicationContext<Context>()
        var user: Boolean? = null
        var keyguard: Boolean? = null
        var userThrow = false
        var keyguardThrow = false
        var managerAvailable = true
        var interruptSleep = false
        var powerFailure: RuntimeException? = null
        val injected = mutableListOf<KeyEvent>()
        val modes = mutableListOf<Int>()
        val sleepCalls = mutableListOf<Triple<Long, Int, Int>>()
        override fun userUnlocked(): Boolean? {
            if (userThrow) throw IllegalStateException("user")
            return user
        }
        override fun keyguardLocked(): Boolean? {
            if (keyguardThrow) throw IllegalStateException("keyguard")
            return keyguard
        }
        override fun powerManager(): PowerManager? = if (managerAvailable) {
            context.getSystemService(Context.POWER_SERVICE) as PowerManager
        } else null
        override fun uptimeMillis() = 77L
        override fun sleep(millis: Long) {
            if (interruptSleep) throw InterruptedException("interrupt")
        }
        override fun goToSleep(manager: PowerManager, uptime: Long, reason: Int, flags: Int) {
            powerFailure?.let { throw it }
            sleepCalls += Triple(uptime, reason, flags)
        }
        override fun injectInputEvent(event: InputEvent, mode: Int) {
            injected += event as KeyEvent
            modes += mode
        }
    }
}
