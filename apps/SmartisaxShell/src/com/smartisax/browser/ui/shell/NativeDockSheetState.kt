package com.smartisax.browser.ui.shell

internal enum class NativeDockSheetState {
    COLLAPSED,
    HALF_EXPANDED,
    EXPANDED,
}

internal enum class NativeDockSheetEvent {
    SEARCH_HEADER_REQUESTED,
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
    }
}
