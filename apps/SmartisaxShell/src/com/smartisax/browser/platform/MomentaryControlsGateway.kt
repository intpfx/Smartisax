package com.smartisax.browser.platform

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import android.os.UserManager
import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyEvent
import com.smartisax.browser.controls.ControlAction
import com.smartisax.browser.controls.MomentaryControlsContract
import com.smartisax.browser.controls.MomentaryKey
import com.smartisax.browser.controls.MomentaryKeyAction
import com.smartisax.browser.controls.MomentaryKeyRequest
import com.smartisax.browser.controls.MomentaryPlatformGateway
import java.lang.reflect.Method

internal interface MomentaryAndroidAccess {
    fun userUnlocked(): Boolean?
    fun keyguardLocked(): Boolean?
    fun powerManager(): PowerManager?
    fun uptimeMillis(): Long
    @Throws(InterruptedException::class) fun sleep(millis: Long)
    fun goToSleep(manager: PowerManager, uptime: Long, reason: Int, flags: Int)
    @Throws(Exception::class) fun injectInputEvent(event: InputEvent, mode: Int)
}

internal class ContextMomentaryAndroidAccess(context: Context) : MomentaryAndroidAccess {
    private val context = context.applicationContext
    override fun userUnlocked() = (context.getSystemService(Context.USER_SERVICE) as UserManager?)?.isUserUnlocked
    override fun keyguardLocked() = (context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager?)?.isKeyguardLocked
    override fun powerManager() = context.getSystemService(Context.POWER_SERVICE) as PowerManager?
    override fun uptimeMillis() = SystemClock.uptimeMillis()
    override fun sleep(millis: Long) = Thread.sleep(millis)
    override fun goToSleep(manager: PowerManager, uptime: Long, reason: Int, flags: Int) {
        method(manager.javaClass, "goToSleep", java.lang.Long.TYPE, Integer.TYPE, Integer.TYPE)
            .invoke(manager, uptime, reason, flags)
    }
    override fun injectInputEvent(event: InputEvent, mode: Int) {
        val inputManagerClass = Class.forName("android.hardware.input.InputManager")
        val getInstance = inputManagerClass.getDeclaredMethod("getInstance")
        val manager = getInstance.invoke(null)
        val inject = inputManagerClass.getDeclaredMethod(
            "injectInputEvent",
            InputEvent::class.java,
            Int::class.javaPrimitiveType,
        )
        inject.isAccessible = true
        inject.invoke(manager, event, mode)
    }
    private fun method(type: Class<*>, name: String, vararg parameters: Class<*>): Method {
        val result = try { type.getMethod(name, *parameters) } catch (_: NoSuchMethodException) {
            type.getDeclaredMethod(name, *parameters)
        }
        result.isAccessible = true
        return result
    }
}

internal class AndroidMomentaryControlsGateway(
    private val access: MomentaryAndroidAccess,
) : MomentaryPlatformGateway {
    internal constructor(context: Context) : this(ContextMomentaryAndroidAccess(context.applicationContext))
    override fun isUserUnlocked() = try { access.userUnlocked() ?: true } catch (_: Exception) { true }
    override fun isKeyguardLocked() = try { access.keyguardLocked() ?: false } catch (_: Exception) { false }
    override fun uptimeMillis() = access.uptimeMillis()
    override fun sleep(millis: Long) {
        try { access.sleep(millis) } catch (_: InterruptedException) { Thread.currentThread().interrupt() }
    }
    override fun startThread(name: String, block: () -> Unit) { Thread(block, name).start() }
    override fun injectKeyEvent(request: MomentaryKeyRequest) {
        val action = when (request.action) {
            MomentaryKeyAction.DOWN -> KeyEvent.ACTION_DOWN
            MomentaryKeyAction.UP -> KeyEvent.ACTION_UP
        }
        val code = when (request.key) {
            MomentaryKey.VOLUME_DOWN -> KeyEvent.KEYCODE_VOLUME_DOWN
            MomentaryKey.MENU -> KeyEvent.KEYCODE_MENU
            MomentaryKey.POWER -> KeyEvent.KEYCODE_POWER
        }
        var flags = request.flags
        val repeat = if (flags and KeyEvent.FLAG_LONG_PRESS != 0) 1 else 0
        if (request.applyDefaultFlags) flags = flags or KeyEvent.FLAG_FROM_SYSTEM or KeyEvent.FLAG_VIRTUAL_HARD_KEY
        val event = KeyEvent(request.downTime, request.eventTime, action, code, repeat, 0,
            0, 0, flags, InputDevice.SOURCE_KEYBOARD)
        access.injectInputEvent(event, MomentaryControlsContract.INPUT_INJECT_MODE_ASYNC)
    }
    override fun goToSleepForLockScreen() = try {
        val manager = access.powerManager() ?: throw IllegalStateException("power_manager_unavailable")
        access.goToSleep(manager, access.uptimeMillis(), MomentaryControlsContract.GO_TO_SLEEP_REASON, MomentaryControlsContract.GO_TO_SLEEP_FLAGS)
        ControlAction(MomentaryControlsContract.POWER_BACKEND, 0, "lock_screen=go_to_sleep")
    } catch (error: Exception) {
        ControlAction(MomentaryControlsContract.POWER_BACKEND, 125, error.toString())
    }
}
