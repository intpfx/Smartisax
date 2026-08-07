package com.smartisanos.sidebar.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ZoomPolicyTest {
    @Test
    fun requestMustWaitForRuntimeAndIgnoreDuplicateMode() {
        assertRejected(
            ZoomRejection.RUNTIME_NOT_READY,
            state = SidebarState(),
            mode = SidebarMode.RIGHT,
        )
        assertRejected(
            ZoomRejection.MODE_NOT_CHANGED,
            state = readyState(mode = SidebarMode.RIGHT),
            mode = SidebarMode.RIGHT,
        )
    }

    @Test
    fun entryRespectsFeatureAndTriggerSpecificGates() {
        assertRejected(
            ZoomRejection.SIDEBAR_DISABLED,
            environment = ZoomEnvironment(sidebarEnabled = false),
        )
        assertRejected(
            ZoomRejection.ACCESSIBILITY_ENABLED,
            state = readyState().copy(accessibilityServiceEnabled = true),
        )
        assertRejected(
            ZoomRejection.THUMB_GESTURE_DISABLED,
            reason = 102,
            environment = ZoomEnvironment(thumbPushDownEnabled = false),
        )
        assertRejected(
            ZoomRejection.LANDSCAPE_UNSUPPORTED,
            reason = 102,
            environment = ZoomEnvironment(landscape = true),
        )
        assertRejected(
            ZoomRejection.SMART_SHORTCUT_DISABLED,
            reason = 104,
            environment = ZoomEnvironment(smartShortcutEnabled = false),
        )
        assertRejected(
            ZoomRejection.SMART_KEY_DISABLED,
            reason = 105,
            environment = ZoomEnvironment(smartisanKeySidebarEnabled = false),
        )
    }

    @Test
    fun environmentalBlockersRejectEntryButStillAllowExit() {
        val blockers = listOf(
            ZoomRejection.KEYGUARD_SHOWING to ZoomEnvironment(keyguardLocked = true),
            ZoomRejection.POWER_SAVE_MODE to ZoomEnvironment(featurePhoneMode = true),
            ZoomRejection.SETUP_WIZARD_SHOWING to ZoomEnvironment(setupWizardShowing = true),
            ZoomRejection.BACKUP_ACTIVE to ZoomEnvironment(backupMode = true),
            ZoomRejection.FINGERPRINT_ENROLLING to ZoomEnvironment(fingerprintEnrolling = true),
        )

        blockers.forEach { (expected, environment) ->
            assertRejected(expected, environment = environment)
            assertEquals(
                ZoomDecision.Allowed,
                ZoomPolicy.evaluate(
                    state = readyState(mode = SidebarMode.RIGHT),
                    requestedMode = SidebarMode.HIDDEN,
                    reason = 0,
                    environment = environment,
                ),
            )
        }
    }

    @Test
    fun smartShortcutCannotDirectlyFlipLeftToRight() {
        assertRejected(
            ZoomRejection.SMART_SHORTCUT_SIDE_SWITCH,
            state = readyState(mode = SidebarMode.LEFT),
            mode = SidebarMode.RIGHT,
            reason = 104,
        )
    }

    private fun assertRejected(
        expected: ZoomRejection,
        state: SidebarState = readyState(),
        mode: SidebarMode = SidebarMode.RIGHT,
        reason: Int = 0,
        environment: ZoomEnvironment = ZoomEnvironment(),
    ) {
        assertEquals(
            ZoomDecision.Rejected(expected),
            ZoomPolicy.evaluate(state, mode, reason, environment),
        )
    }

    private fun readyState(mode: SidebarMode = SidebarMode.HIDDEN): SidebarState = SidebarState(
        serviceCreated = true,
        runtimeReady = true,
        windowsAttached = true,
        mode = mode,
    )
}
