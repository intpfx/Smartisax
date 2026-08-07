package com.smartisanos.sidebar.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SidebarReducerTest {
    @Test
    fun serviceCreationWhileUserLockedDefersInitialization() {
        val transition = SidebarReducer.reduce(
            SidebarState(),
            SidebarEvent.ServiceCreated(userUnlocked = false),
        )

        assertEquals(
            SidebarState(serviceCreated = true),
            transition.state,
        )
        assertEquals(
            listOf(
                SidebarEffect.WriteGlobalInt("side_bar_zoom_type", -1),
                SidebarEffect.RegisterUserUnlockReceiver,
            ),
            transition.effects,
        )
    }

    @Test
    fun serviceCreationWhileUserUnlockedStartsRuntimeInitialization() {
        val transition = SidebarReducer.reduce(
            SidebarState(),
            SidebarEvent.ServiceCreated(userUnlocked = true),
        )

        assertEquals(
            SidebarState(serviceCreated = true),
            transition.state,
        )
        assertEquals(
            listOf(
                SidebarEffect.WriteGlobalInt("side_bar_zoom_type", -1),
                SidebarEffect.InitializeRuntime,
            ),
            transition.effects,
        )
    }

    @Test
    fun userUnlockStartsRuntimeAndRemovesOneShotReceiver() {
        val transition = SidebarReducer.reduce(
            SidebarState(serviceCreated = true),
            SidebarEvent.UserUnlocked,
        )

        assertEquals(
            SidebarState(serviceCreated = true),
            transition.state,
        )
        assertEquals(
            listOf(
                SidebarEffect.InitializeRuntime,
                SidebarEffect.UnregisterUserUnlockReceiver,
            ),
            transition.effects,
        )
    }

    @Test
    fun keyguardRejectsEntryFromHiddenState() {
        val state = SidebarState(
            runtimeReady = true,
            keyguardShowing = true,
        )

        val transition = SidebarReducer.reduce(
            state,
            SidebarEvent.ZoomRequested(
                mode = SidebarMode.RIGHT,
                reason = 0,
            ),
        )

        assertEquals(state, transition.state)
        assertEquals(
            listOf(
                SidebarEffect.RecordZoomRejected(ZoomRejection.KEYGUARD_SHOWING),
            ),
            transition.effects,
        )
    }

    @Test
    fun eligibleEntryRequestsFrameworkMagnificationWithoutMutatingVisibleState() {
        val state = SidebarState(runtimeReady = true)

        val transition = SidebarReducer.reduce(
            state,
            SidebarEvent.ZoomRequested(
                mode = SidebarMode.RIGHT,
                reason = 0,
            ),
        )

        assertEquals(state, transition.state)
        assertEquals(
            listOf(
                SidebarEffect.RequestMagnification(
                    mode = SidebarMode.RIGHT,
                    reason = 0,
                    animate = true,
                ),
            ),
            transition.effects,
        )
    }

    @Test
    fun accessibilityEnabledAfterStartupBlocksLaterEntry() {
        val ready = SidebarState(runtimeReady = true)

        val changed = SidebarReducer.reduce(
            ready,
            SidebarEvent.AccessibilityServicesChanged(enabled = true),
        )
        val entry = SidebarReducer.reduce(
            changed.state,
            SidebarEvent.ZoomRequested(
                mode = SidebarMode.RIGHT,
                reason = 0,
            ),
        )

        assertEquals(
            ready.copy(accessibilityServiceEnabled = true),
            changed.state,
        )
        assertEquals(emptyList<SidebarEffect>(), changed.effects)
        assertEquals(changed.state, entry.state)
        assertEquals(
            listOf(
                SidebarEffect.RecordZoomRejected(ZoomRejection.ACCESSIBILITY_ENABLED),
            ),
            entry.effects,
        )
    }

    @Test
    fun accessibilityEnabledAfterStartupForcesVisibleSidebarToExit() {
        val visible = SidebarState(
            runtimeReady = true,
            windowsAttached = true,
            mode = SidebarMode.RIGHT,
        )

        val transition = SidebarReducer.reduce(
            visible,
            SidebarEvent.AccessibilityServicesChanged(enabled = true),
        )

        assertEquals(
            visible.copy(accessibilityServiceEnabled = true),
            transition.state,
        )
        assertEquals(
            listOf(
                SidebarEffect.RequestMagnification(
                    mode = SidebarMode.HIDDEN,
                    reason = 0,
                    animate = true,
                ),
            ),
            transition.effects,
        )
    }

    @Test
    fun frameworkEnterCallbackCommitsVisibleModeAndPublicStatus() {
        val state = SidebarState(
            runtimeReady = true,
            windowsAttached = true,
        )

        val transition = SidebarReducer.reduce(
            state,
            SidebarEvent.FrameworkEntered(
                mode = SidebarMode.RIGHT,
                animate = true,
            ),
        )

        assertEquals(
            state.copy(mode = SidebarMode.RIGHT),
            transition.state,
        )
        assertEquals(
            listOf(
                SidebarEffect.RenderMode(SidebarMode.RIGHT, animate = true),
                SidebarEffect.WriteGlobalInt("sidebar_switch_status", 1),
                SidebarEffect.SendPackageBroadcast(
                    action = "smartisanos.intent.action.ENTER_SIDEBAR_MODE",
                    packageName = "com.android.email",
                ),
            ),
            transition.effects,
        )
    }

    @Test
    fun frameworkExitCallbackHidesAllSurfacesAndClearsPublicStatus() {
        val state = SidebarState(
            runtimeReady = true,
            windowsAttached = true,
            mode = SidebarMode.LEFT,
        )

        val transition = SidebarReducer.reduce(
            state,
            SidebarEvent.FrameworkExited(animate = false),
        )

        assertEquals(
            state.copy(mode = SidebarMode.HIDDEN),
            transition.state,
        )
        assertEquals(
            listOf(
                SidebarEffect.RenderMode(SidebarMode.HIDDEN, animate = false),
                SidebarEffect.StopTransientObservers,
                SidebarEffect.WriteGlobalInt("sidebar_switch_status", 0),
                SidebarEffect.SendPackageBroadcast(
                    action = "smartisanos.intent.action.EXIT_SIDEBAR_MODE",
                    packageName = "com.android.email",
                ),
            ),
            transition.effects,
        )
    }

    @Test
    fun runtimeInitializationCompletionMarksFrameworkAndWindowsReady() {
        val state = SidebarState(serviceCreated = true)

        val transition = SidebarReducer.reduce(
            state,
            SidebarEvent.RuntimeInitialized,
        )

        assertEquals(
            state.copy(
                runtimeReady = true,
                windowsAttached = true,
            ),
            transition.state,
        )
        assertEquals(emptyList<SidebarEffect>(), transition.effects)
    }

    @Test
    fun keyguardAppearanceForcesVisibleSidebarToExitWithoutAnimation() {
        val state = SidebarState(
            runtimeReady = true,
            windowsAttached = true,
            mode = SidebarMode.RIGHT,
        )

        val transition = SidebarReducer.reduce(
            state,
            SidebarEvent.KeyguardChanged(showing = true),
        )

        assertEquals(state.copy(keyguardShowing = true), transition.state)
        assertEquals(
            listOf(
                SidebarEffect.RequestMagnification(
                    mode = SidebarMode.HIDDEN,
                    reason = 0,
                    animate = false,
                ),
            ),
            transition.effects,
        )
    }

    @Test
    fun duplicateFrameworkCallbacksAreIdempotent() {
        val visible = SidebarState(
            runtimeReady = true,
            windowsAttached = true,
            mode = SidebarMode.RIGHT,
        )

        val duplicateEnter = SidebarReducer.reduce(
            visible,
            SidebarEvent.FrameworkEntered(SidebarMode.RIGHT, animate = true),
        )
        val duplicateExit = SidebarReducer.reduce(
            visible.copy(mode = SidebarMode.HIDDEN),
            SidebarEvent.FrameworkExited(animate = true),
        )

        assertEquals(visible, duplicateEnter.state)
        assertEquals(emptyList<SidebarEffect>(), duplicateEnter.effects)
        assertEquals(visible.copy(mode = SidebarMode.HIDDEN), duplicateExit.state)
        assertEquals(emptyList<SidebarEffect>(), duplicateExit.effects)
    }
}
