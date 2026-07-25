package com.smartisax.browser.ui.shell

internal enum class NativeDockSheetState {
    COLLAPSED,
    HALF_EXPANDED,
    EXPANDED,
}

internal enum class NativeDockSheetEvent {
    SEARCH_HEADER_REQUESTED,
    COLLAPSE_REQUESTED,
    HALF_EXPAND_REQUESTED,
    EXPAND_REQUESTED,
}

internal object NativeDockSheetReducer {
    fun reduce(
        current: NativeDockSheetState,
        event: NativeDockSheetEvent,
    ): NativeDockSheetState = when (event) {
        NativeDockSheetEvent.SEARCH_HEADER_REQUESTED -> when (current) {
            NativeDockSheetState.COLLAPSED -> NativeDockSheetState.HALF_EXPANDED
            NativeDockSheetState.HALF_EXPANDED,
            NativeDockSheetState.EXPANDED,
            -> current
        }
        NativeDockSheetEvent.COLLAPSE_REQUESTED -> NativeDockSheetState.COLLAPSED
        NativeDockSheetEvent.HALF_EXPAND_REQUESTED -> NativeDockSheetState.HALF_EXPANDED
        NativeDockSheetEvent.EXPAND_REQUESTED -> NativeDockSheetState.EXPANDED
    }
}
