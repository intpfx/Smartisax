package com.smartisax.browser.ui.shell

import android.content.Context
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.smartisax.browser.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NativeDockViewTest {
    @Test
    fun diagnosticDockStartsHalfExpandedButRemainsCollapsibleAndVisible() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val host = CoordinatorLayout(context)
        val dock = NativeDockView(context)

        val behavior = dock.attachTo(host)

        assertFalse(behavior.isHideable)
        assertFalse(behavior.skipCollapsed)
        assertFalse(behavior.isFitToContents)
        assertEquals(0.68f, behavior.halfExpandedRatio, 0.001f)
        assertEquals(104f, behavior.peekHeight / context.resources.displayMetrics.density, 0.01f)
        assertEquals(BottomSheetBehavior.STATE_HALF_EXPANDED, behavior.state)
    }

    @Test
    fun collapsedSearchHeaderClickRestoresTheDockToHalfExpanded() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val host = CoordinatorLayout(context)
        val dock = NativeDockView(context)
        val behavior = dock.attachTo(host)

        behavior.state = BottomSheetBehavior.STATE_COLLAPSED
        dock.findViewById<TextView>(R.id.native_dock_search_header).performClick()

        assertEquals(BottomSheetBehavior.STATE_HALF_EXPANDED, behavior.state)
    }

    @Test
    fun expandedSearchHeaderClickPreservesTheExpandedDockState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val host = CoordinatorLayout(context)
        val dock = NativeDockView(context)
        val behavior = dock.attachTo(host)

        behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dock.findViewById<TextView>(R.id.native_dock_search_header).performClick()

        assertEquals(BottomSheetBehavior.STATE_EXPANDED, behavior.state)
    }

    @Test
    fun nativeDockKeepsOneStableSkeletonItemBeforeControlsAreLoaded() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dock = NativeDockView(context)

        val contentList = dock.findViewById<RecyclerView>(R.id.native_dock_content_list)

        assertEquals(1, contentList.adapter?.itemCount)
    }
}
