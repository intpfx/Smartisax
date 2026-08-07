package com.smartisanos.sidebar.core

data class ZoomEnvironment(
    val animating: Boolean = false,
    val sidebarEnabled: Boolean = true,
    val thumbPushDownEnabled: Boolean = true,
    val smartShortcutEnabled: Boolean = true,
    val smartisanKeySidebarEnabled: Boolean = true,
    val landscape: Boolean = false,
    val keyguardLocked: Boolean = false,
    val featurePhoneMode: Boolean = false,
    val setupWizardShowing: Boolean = false,
    val backupMode: Boolean = false,
    val fingerprintEnrolling: Boolean = false,
)

sealed interface ZoomDecision {
    data object Allowed : ZoomDecision

    data class Rejected(val reason: ZoomRejection) : ZoomDecision
}

object ZoomPolicy {
    private const val REASON_THUMB_PUSH_DOWN = 102
    private const val REASON_THUMB_PUSH_UP = 103
    private const val REASON_SMART_SHORTCUT = 104
    private const val REASON_SMARTISAN_KEY = 105

    fun evaluate(
        state: SidebarState,
        requestedMode: SidebarMode,
        reason: Int,
        environment: ZoomEnvironment,
    ): ZoomDecision {
        if (!state.runtimeReady) return rejected(ZoomRejection.RUNTIME_NOT_READY)
        if (environment.animating) return rejected(ZoomRejection.ANIMATION_IN_PROGRESS)
        if (state.mode == requestedMode) return rejected(ZoomRejection.MODE_NOT_CHANGED)
        if (requestedMode != SidebarMode.HIDDEN && !environment.sidebarEnabled) {
            return rejected(ZoomRejection.SIDEBAR_DISABLED)
        }
        if (
            requestedMode != SidebarMode.HIDDEN &&
            state.accessibilityServiceEnabled
        ) {
            return rejected(ZoomRejection.ACCESSIBILITY_ENABLED)
        }

        when (reason) {
            REASON_THUMB_PUSH_DOWN,
            REASON_THUMB_PUSH_UP,
            -> {
                if (!environment.thumbPushDownEnabled) {
                    return rejected(ZoomRejection.THUMB_GESTURE_DISABLED)
                }
                if (environment.landscape) return rejected(ZoomRejection.LANDSCAPE_UNSUPPORTED)
            }

            REASON_SMART_SHORTCUT -> if (!environment.smartShortcutEnabled) {
                return rejected(ZoomRejection.SMART_SHORTCUT_DISABLED)
            }

            REASON_SMARTISAN_KEY -> {
                if (!environment.smartisanKeySidebarEnabled) {
                    return rejected(ZoomRejection.SMART_KEY_DISABLED)
                }
                if (environment.landscape) return rejected(ZoomRejection.LANDSCAPE_UNSUPPORTED)
            }
        }

        if (state.mode == SidebarMode.HIDDEN) {
            when {
                state.keyguardShowing || environment.keyguardLocked -> {
                    return rejected(ZoomRejection.KEYGUARD_SHOWING)
                }

                environment.featurePhoneMode -> return rejected(ZoomRejection.POWER_SAVE_MODE)
                environment.setupWizardShowing -> return rejected(ZoomRejection.SETUP_WIZARD_SHOWING)
                environment.backupMode -> return rejected(ZoomRejection.BACKUP_ACTIVE)
                environment.fingerprintEnrolling -> {
                    return rejected(ZoomRejection.FINGERPRINT_ENROLLING)
                }
            }
        }

        if (
            reason == REASON_SMART_SHORTCUT &&
            state.mode == SidebarMode.LEFT &&
            requestedMode == SidebarMode.RIGHT
        ) {
            return rejected(ZoomRejection.SMART_SHORTCUT_SIDE_SWITCH)
        }

        return ZoomDecision.Allowed
    }

    private fun rejected(reason: ZoomRejection): ZoomDecision = ZoomDecision.Rejected(reason)
}
