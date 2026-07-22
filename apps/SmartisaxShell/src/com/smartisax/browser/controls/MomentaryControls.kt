package com.smartisax.browser.controls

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
