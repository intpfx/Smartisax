package com.smartisax.browser.ui.shell

import org.junit.Assert.assertEquals
import org.junit.Test

class NativeDockSheetStateTest {
    @Test
    fun collapsedSearchHeaderRequestResolvesToHalfExpanded() {
        assertEquals(
            NativeDockSheetState.HALF_EXPANDED,
            NativeDockSheetReducer.reduce(
                NativeDockSheetState.COLLAPSED,
                NativeDockSheetEvent.SEARCH_HEADER_REQUESTED,
            ),
        )
    }

    @Test
    fun searchHeaderRequestPreservesAnAlreadyVisibleSheetState() {
        assertEquals(
            NativeDockSheetState.HALF_EXPANDED,
            NativeDockSheetReducer.reduce(
                NativeDockSheetState.HALF_EXPANDED,
                NativeDockSheetEvent.SEARCH_HEADER_REQUESTED,
            ),
        )
        assertEquals(
            NativeDockSheetState.EXPANDED,
            NativeDockSheetReducer.reduce(
                NativeDockSheetState.EXPANDED,
                NativeDockSheetEvent.SEARCH_HEADER_REQUESTED,
            ),
        )
    }

    @Test
    fun explicitSheetRequestsResolveToTheirRequestedStableState() {
        assertEquals(
            NativeDockSheetState.COLLAPSED,
            NativeDockSheetReducer.reduce(
                NativeDockSheetState.EXPANDED,
                NativeDockSheetEvent.COLLAPSE_REQUESTED,
            ),
        )
        assertEquals(
            NativeDockSheetState.HALF_EXPANDED,
            NativeDockSheetReducer.reduce(
                NativeDockSheetState.COLLAPSED,
                NativeDockSheetEvent.HALF_EXPAND_REQUESTED,
            ),
        )
        assertEquals(
            NativeDockSheetState.EXPANDED,
            NativeDockSheetReducer.reduce(
                NativeDockSheetState.HALF_EXPANDED,
                NativeDockSheetEvent.EXPAND_REQUESTED,
            ),
        )
    }
}
