package com.smartisax.browser.controls

import android.content.Context
import com.smartisax.browser.platform.AndroidMomentaryControlsGateway
import com.smartisax.browser.platform.RootCommandRunner

interface MomentaryActionGateway {
    fun scheduleScreenshot(): ControlAction
    fun scheduleLockScreen(): ControlAction
}

internal enum class MomentaryKey { VOLUME_DOWN, MENU, POWER }

internal enum class MomentaryKeyAction { DOWN, UP }

internal data class MomentaryKeyRequest(
    val action: MomentaryKeyAction,
    val key: MomentaryKey,
    val flags: Int,
    val downTime: Long,
    val eventTime: Long,
    val applyDefaultFlags: Boolean = true,
)

internal object MomentaryControlsContract {
    const val INPUT_INJECT_MODE_ASYNC = 0
    const val SCREENSHOT_CHORD_DELAY_MS = 600L
    const val SCREENSHOT_KEYGUARD_DELAY_MS = 1_500L
    const val LOCK_SCREEN_DELAY_MS = 120L
    const val POWER_KEY_DELAY_MS = 80L
    const val GO_TO_SLEEP_REASON = 8
    const val GO_TO_SLEEP_FLAGS = 0
    const val SCREENSHOT_THREAD = "SmartisaxScreenshotChord"
    const val LOCK_THREAD = "SmartisaxLockScreen"
    const val INPUT_BACKEND = "native-inputmanager"
    const val POWER_BACKEND = "native-power"
    const val USER_LOCKED = "user_locked"
    const val SCREENSHOT_BUSY = "screenshot_already_running"
    const val ROOT_POWER_SCRIPT = "input keyevent 26"
}

internal interface MomentaryPlatformGateway {
    fun isUserUnlocked(): Boolean
    fun isKeyguardLocked(): Boolean
    fun uptimeMillis(): Long
    fun sleep(millis: Long)
    fun startThread(name: String, block: () -> Unit)
    @Throws(Exception::class)
    fun injectKeyEvent(request: MomentaryKeyRequest)
    fun goToSleepForLockScreen(): ControlAction
}

internal class MomentaryControlsController(
    private val platform: MomentaryPlatformGateway,
    private val root: (String) -> ControlAction,
) : MomentaryActionGateway {
    @Volatile private var screenshoting = false

    override fun scheduleScreenshot(): ControlAction {
        if (!platform.isUserUnlocked()) return ControlAction(MomentaryControlsContract.INPUT_BACKEND, 2, MomentaryControlsContract.USER_LOCKED)
        if (screenshoting) return ControlAction(MomentaryControlsContract.INPUT_BACKEND, 1, MomentaryControlsContract.SCREENSHOT_BUSY)
        screenshoting = true
        val delay = if (platform.isKeyguardLocked()) MomentaryControlsContract.SCREENSHOT_KEYGUARD_DELAY_MS else MomentaryControlsContract.SCREENSHOT_CHORD_DELAY_MS
        platform.startThread(MomentaryControlsContract.SCREENSHOT_THREAD) {
            try {
                val downTime = platform.uptimeMillis()
                platform.injectKeyEvent(MomentaryKeyRequest(MomentaryKeyAction.DOWN, MomentaryKey.VOLUME_DOWN, 0, downTime, downTime))
                platform.injectKeyEvent(MomentaryKeyRequest(MomentaryKeyAction.DOWN, MomentaryKey.MENU, 0, downTime, downTime))
                platform.sleep(delay)
                val upTime = platform.uptimeMillis()
                platform.injectKeyEvent(MomentaryKeyRequest(MomentaryKeyAction.UP, MomentaryKey.VOLUME_DOWN, 32, downTime, upTime))
                platform.injectKeyEvent(MomentaryKeyRequest(MomentaryKeyAction.UP, MomentaryKey.MENU, 32, downTime, upTime))
            } catch (_: Exception) {
            } finally { screenshoting = false }
        }
        return ControlAction(MomentaryControlsContract.INPUT_BACKEND, 0, "screenshot_chord_scheduled delay_ms=$delay")
    }

    override fun scheduleLockScreen(): ControlAction {
        platform.startThread(MomentaryControlsContract.LOCK_THREAD) {
            platform.sleep(MomentaryControlsContract.LOCK_SCREEN_DELAY_MS)
            if (platform.goToSleepForLockScreen().exitCode == 0) return@startThread
            try {
                val downTime = platform.uptimeMillis()
                platform.injectKeyEvent(MomentaryKeyRequest(MomentaryKeyAction.DOWN, MomentaryKey.POWER, 0, downTime, downTime))
                platform.sleep(MomentaryControlsContract.POWER_KEY_DELAY_MS)
                platform.injectKeyEvent(MomentaryKeyRequest(MomentaryKeyAction.UP, MomentaryKey.POWER, 0, downTime, platform.uptimeMillis()))
            } catch (_: Exception) {
                root(MomentaryControlsContract.ROOT_POWER_SCRIPT)
            }
        }
        return ControlAction(MomentaryControlsContract.POWER_BACKEND, 0, "lock_screen_scheduled delay_ms=${MomentaryControlsContract.LOCK_SCREEN_DELAY_MS}")
    }

    companion object {
        @JvmStatic
        fun create(context: Context, root: RootCommandRunner) = MomentaryControlsController(
            AndroidMomentaryControlsGateway(context),
            root::execute,
        )
    }
}
