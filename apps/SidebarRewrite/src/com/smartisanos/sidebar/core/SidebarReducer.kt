package com.smartisanos.sidebar.core

data class SidebarState(
    val serviceCreated: Boolean = false,
    val runtimeReady: Boolean = false,
    val windowsAttached: Boolean = false,
    val keyguardShowing: Boolean = false,
    val accessibilityServiceEnabled: Boolean = false,
    val mode: SidebarMode = SidebarMode.HIDDEN,
)

enum class SidebarMode(val wireValue: Int) {
    HIDDEN(-1),
    LEFT(1),
    RIGHT(2),
}

enum class ZoomRejection {
    RUNTIME_NOT_READY,
    ANIMATION_IN_PROGRESS,
    MODE_NOT_CHANGED,
    SIDEBAR_DISABLED,
    ACCESSIBILITY_ENABLED,
    THUMB_GESTURE_DISABLED,
    LANDSCAPE_UNSUPPORTED,
    SMART_SHORTCUT_DISABLED,
    SMART_KEY_DISABLED,
    KEYGUARD_SHOWING,
    POWER_SAVE_MODE,
    SETUP_WIZARD_SHOWING,
    BACKUP_ACTIVE,
    FINGERPRINT_ENROLLING,
    SMART_SHORTCUT_SIDE_SWITCH,
}

sealed interface SidebarEvent {
    data class ServiceCreated(val userUnlocked: Boolean) : SidebarEvent

    data object UserUnlocked : SidebarEvent

    data object RuntimeInitialized : SidebarEvent

    data class KeyguardChanged(val showing: Boolean) : SidebarEvent

    data class AccessibilityServicesChanged(val enabled: Boolean) : SidebarEvent

    data class ZoomRequested(
        val mode: SidebarMode,
        val reason: Int,
        val environment: ZoomEnvironment = ZoomEnvironment(),
    ) : SidebarEvent

    data class FrameworkEntered(
        val mode: SidebarMode,
        val animate: Boolean,
    ) : SidebarEvent

    data class FrameworkExited(val animate: Boolean) : SidebarEvent
}

sealed interface SidebarEffect {
    data class WriteGlobalInt(val key: String, val value: Int) : SidebarEffect

    data object RegisterUserUnlockReceiver : SidebarEffect

    data object UnregisterUserUnlockReceiver : SidebarEffect

    data object InitializeRuntime : SidebarEffect

    data class RecordZoomRejected(val reason: ZoomRejection) : SidebarEffect

    data class RequestMagnification(
        val mode: SidebarMode,
        val reason: Int,
        val animate: Boolean,
    ) : SidebarEffect

    data class RenderMode(
        val mode: SidebarMode,
        val animate: Boolean,
    ) : SidebarEffect

    data class SendPackageBroadcast(
        val action: String,
        val packageName: String,
    ) : SidebarEffect

    data object StopTransientObservers : SidebarEffect
}

data class SidebarTransition(
    val state: SidebarState,
    val effects: List<SidebarEffect>,
)

object SidebarReducer {
    fun reduce(state: SidebarState, event: SidebarEvent): SidebarTransition = when (event) {
        is SidebarEvent.ServiceCreated -> SidebarTransition(
            state = state.copy(serviceCreated = true),
            effects = listOf(
                SidebarEffect.WriteGlobalInt("side_bar_zoom_type", -1),
                if (event.userUnlocked) {
                    SidebarEffect.InitializeRuntime
                } else {
                    SidebarEffect.RegisterUserUnlockReceiver
                },
            ),
        )

        SidebarEvent.UserUnlocked -> SidebarTransition(
            state = state,
            effects = listOf(
                SidebarEffect.InitializeRuntime,
                SidebarEffect.UnregisterUserUnlockReceiver,
            ),
        )

        SidebarEvent.RuntimeInitialized -> SidebarTransition(
            state = state.copy(
                runtimeReady = true,
                windowsAttached = true,
            ),
            effects = emptyList(),
        )

        is SidebarEvent.KeyguardChanged -> SidebarTransition(
            state = state.copy(keyguardShowing = event.showing),
            effects = if (event.showing && state.mode != SidebarMode.HIDDEN) {
                listOf(
                    SidebarEffect.RequestMagnification(
                        mode = SidebarMode.HIDDEN,
                        reason = 0,
                        animate = false,
                    ),
                )
            } else {
                emptyList()
            },
        )

        is SidebarEvent.AccessibilityServicesChanged -> SidebarTransition(
            state = state.copy(accessibilityServiceEnabled = event.enabled),
            effects = if (event.enabled && state.mode != SidebarMode.HIDDEN) {
                listOf(
                    SidebarEffect.RequestMagnification(
                        mode = SidebarMode.HIDDEN,
                        reason = 0,
                        animate = true,
                    ),
                )
            } else {
                emptyList()
            },
        )

        is SidebarEvent.ZoomRequested -> {
            when (
                val decision = ZoomPolicy.evaluate(
                    state = state,
                    requestedMode = event.mode,
                    reason = event.reason,
                    environment = event.environment,
                )
            ) {
                ZoomDecision.Allowed -> SidebarTransition(
                    state = state,
                    effects = listOf(
                        SidebarEffect.RequestMagnification(
                            mode = event.mode,
                            reason = event.reason,
                            animate = true,
                        ),
                    ),
                )

                is ZoomDecision.Rejected -> SidebarTransition(
                    state = state,
                    effects = listOf(SidebarEffect.RecordZoomRejected(decision.reason)),
                )
            }
        }

        is SidebarEvent.FrameworkEntered -> {
            if (state.mode == event.mode) {
                SidebarTransition(state = state, effects = emptyList())
            } else {
                SidebarTransition(
                    state = state.copy(mode = event.mode),
                    effects = listOf(
                        SidebarEffect.RenderMode(event.mode, event.animate),
                        SidebarEffect.WriteGlobalInt("sidebar_switch_status", 1),
                        SidebarEffect.SendPackageBroadcast(
                            action = "smartisanos.intent.action.ENTER_SIDEBAR_MODE",
                            packageName = "com.android.email",
                        ),
                    ),
                )
            }
        }

        is SidebarEvent.FrameworkExited -> {
            if (state.mode == SidebarMode.HIDDEN) {
                SidebarTransition(state = state, effects = emptyList())
            } else {
                SidebarTransition(
                    state = state.copy(mode = SidebarMode.HIDDEN),
                    effects = listOf(
                        SidebarEffect.RenderMode(SidebarMode.HIDDEN, event.animate),
                        SidebarEffect.StopTransientObservers,
                        SidebarEffect.WriteGlobalInt("sidebar_switch_status", 0),
                        SidebarEffect.SendPackageBroadcast(
                            action = "smartisanos.intent.action.EXIT_SIDEBAR_MODE",
                            packageName = "com.android.email",
                        ),
                    ),
                )
            }
        }
    }
}
