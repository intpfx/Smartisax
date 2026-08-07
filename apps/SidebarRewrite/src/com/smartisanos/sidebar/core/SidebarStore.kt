package com.smartisanos.sidebar.core

import java.util.ArrayDeque

fun interface SidebarEffectHandler {
    fun handle(effect: SidebarEffect, dispatch: (SidebarEvent) -> Unit)
}

/**
 * Small deterministic event loop. Callers own thread confinement; the Android
 * shell confines it to the service main thread.
 */
class SidebarStore(
    initialState: SidebarState = SidebarState(),
    private val effectHandler: SidebarEffectHandler,
) {
    private val pendingEvents = ArrayDeque<SidebarEvent>()
    private var isDispatching = false

    var state: SidebarState = initialState
        private set

    fun dispatch(event: SidebarEvent) {
        pendingEvents.addLast(event)
        if (isDispatching) return

        isDispatching = true
        try {
            while (pendingEvents.isNotEmpty()) {
                val transition = SidebarReducer.reduce(state, pendingEvents.removeFirst())
                state = transition.state
                transition.effects.forEach { effect ->
                    effectHandler.handle(effect, ::dispatch)
                }
            }
        } finally {
            isDispatching = false
        }
    }
}
