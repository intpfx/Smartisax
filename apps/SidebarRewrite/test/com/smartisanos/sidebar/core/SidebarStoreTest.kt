package com.smartisanos.sidebar.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SidebarStoreTest {
    @Test
    fun effectDispatchedEventsRunAfterCurrentTransitionEffects() {
        val handledEffects = mutableListOf<SidebarEffect>()
        val store = SidebarStore(
            initialState = SidebarState(serviceCreated = true),
            effectHandler = SidebarEffectHandler { effect, dispatch ->
                handledEffects += effect
                if (effect == SidebarEffect.InitializeRuntime) {
                    dispatch(SidebarEvent.RuntimeInitialized)
                }
            },
        )

        store.dispatch(SidebarEvent.UserUnlocked)

        assertEquals(
            listOf(
                SidebarEffect.InitializeRuntime,
                SidebarEffect.UnregisterUserUnlockReceiver,
            ),
            handledEffects,
        )
        assertEquals(
            SidebarState(
                serviceCreated = true,
                runtimeReady = true,
                windowsAttached = true,
            ),
            store.state,
        )
    }

    @Test
    fun frameworkCallbackFromMagnificationEffectCommitsModeSerially() {
        val handledEffects = mutableListOf<SidebarEffect>()
        val store = SidebarStore(
            initialState = SidebarState(runtimeReady = true, windowsAttached = true),
            effectHandler = SidebarEffectHandler { effect, dispatch ->
                handledEffects += effect
                if (effect is SidebarEffect.RequestMagnification) {
                    dispatch(
                        SidebarEvent.FrameworkEntered(
                            mode = effect.mode,
                            animate = effect.animate,
                        ),
                    )
                }
            },
        )

        store.dispatch(
            SidebarEvent.ZoomRequested(
                mode = SidebarMode.LEFT,
                reason = 42,
            ),
        )

        assertEquals(SidebarMode.LEFT, store.state.mode)
        assertEquals(
            listOf(
                SidebarEffect.RequestMagnification(
                    mode = SidebarMode.LEFT,
                    reason = 42,
                    animate = true,
                ),
                SidebarEffect.RenderMode(SidebarMode.LEFT, animate = true),
                SidebarEffect.WriteGlobalInt("sidebar_switch_status", 1),
                SidebarEffect.SendPackageBroadcast(
                    action = "smartisanos.intent.action.ENTER_SIDEBAR_MODE",
                    packageName = "com.android.email",
                ),
            ),
            handledEffects,
        )
    }

    @Test
    fun sidebarCanEnterExitAndReenterOnTheOppositeSide() {
        val handledEffects = mutableListOf<SidebarEffect>()
        val store = SidebarStore(
            initialState = SidebarState(runtimeReady = true, windowsAttached = true),
            effectHandler = SidebarEffectHandler { effect, dispatch ->
                handledEffects += effect
                if (effect is SidebarEffect.RequestMagnification) {
                    if (effect.mode == SidebarMode.HIDDEN) {
                        dispatch(SidebarEvent.FrameworkExited(effect.animate))
                    } else {
                        dispatch(SidebarEvent.FrameworkEntered(effect.mode, effect.animate))
                    }
                }
            },
        )

        store.dispatch(SidebarEvent.ZoomRequested(SidebarMode.RIGHT, reason = 100))
        store.dispatch(SidebarEvent.ZoomRequested(SidebarMode.HIDDEN, reason = 0))
        store.dispatch(SidebarEvent.ZoomRequested(SidebarMode.LEFT, reason = 100))

        assertEquals(SidebarMode.LEFT, store.state.mode)
        assertEquals(
            listOf(SidebarMode.RIGHT, SidebarMode.HIDDEN, SidebarMode.LEFT),
            handledEffects.filterIsInstance<SidebarEffect.RequestMagnification>().map { it.mode },
        )
        assertEquals(
            listOf(1, 0, 1),
            handledEffects
                .filterIsInstance<SidebarEffect.WriteGlobalInt>()
                .filter { it.key == "sidebar_switch_status" }
                .map { it.value },
        )
        assertEquals(
            listOf(SidebarMode.RIGHT, SidebarMode.HIDDEN, SidebarMode.LEFT),
            handledEffects.filterIsInstance<SidebarEffect.RenderMode>().map { it.mode },
        )
    }
}
