package com.smartisax.browser.ui.shell

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.smartisax.browser.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
    fun explicitStateRenderingOwnsTheMaterialSheetWhenTheViewHasAnIntentSink() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intents = mutableListOf<DockIntent>()
        val host = CoordinatorLayout(context)
        val dock = NativeDockView(context, intents::add)
        val behavior = dock.attachTo(host)

        behavior.state = BottomSheetBehavior.STATE_COLLAPSED
        dock.findViewById<TextView>(R.id.native_dock_search_header).performClick()

        assertEquals(listOf(DockIntent.SearchHeaderPressed), intents)
        assertEquals(BottomSheetBehavior.STATE_COLLAPSED, behavior.state)

        dock.render(DockUiState(sheetState = NativeDockSheetState.HALF_EXPANDED))

        assertEquals(BottomSheetBehavior.STATE_HALF_EXPANDED, behavior.state)
    }

    @Test
    fun nativeDockKeepsOneStableSkeletonItemBeforeControlsAreLoaded() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dock = NativeDockView(context)

        val contentList = dock.findViewById<RecyclerView>(R.id.native_dock_content_list)

        assertEquals(1, contentList.adapter?.itemCount)
    }

    @Test
    fun dragHandleCanExpandDockThroughAnAccessibleActionAndDescribesItsState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val host = CoordinatorLayout(context)
        val dock = NativeDockView(context)
        val behavior = dock.attachTo(host)
        val dragHandle = dock.findDescendantWithDescription("Dock 拖动柄")

        assertEquals("Dock 已展开至半屏", ViewCompat.getStateDescription(dragHandle))
        val info = AccessibilityNodeInfoCompat.wrap(dragHandle.createAccessibilityNodeInfo())
        val expandAction = info.actionList.single { it.label == "完全展开 Dock" }

        assertTrue(dragHandle.performAccessibilityAction(expandAction.id, null))

        assertEquals(BottomSheetBehavior.STATE_EXPANDED, behavior.state)
        assertEquals("Dock 已完全展开", ViewCompat.getStateDescription(dragHandle))
    }

    @Test
    fun dragHandleCanCollapseAndRestoreHalfDockThroughAccessibleActions() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val host = CoordinatorLayout(context)
        val dock = NativeDockView(context)
        val behavior = dock.attachTo(host)
        val dragHandle = dock.findDescendantWithDescription("Dock 拖动柄")
        behavior.state = BottomSheetBehavior.STATE_EXPANDED

        val collapseAction = dragHandle.accessibilityActionNamed("收起 Dock")
        assertTrue(dragHandle.performAccessibilityAction(collapseAction.id, null))
        assertEquals(BottomSheetBehavior.STATE_COLLAPSED, behavior.state)
        assertEquals("Dock 已收起", ViewCompat.getStateDescription(dragHandle))

        val halfExpandAction = dragHandle.accessibilityActionNamed("展开至半屏")
        assertTrue(dragHandle.performAccessibilityAction(halfExpandAction.id, null))
        assertEquals(BottomSheetBehavior.STATE_HALF_EXPANDED, behavior.state)
        assertEquals("Dock 已展开至半屏", ViewCompat.getStateDescription(dragHandle))
    }

    @Test
    fun dragHandleActionIsForwardedAsAnIntentWhenStateIsViewModelOwned() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intents = mutableListOf<DockIntent>()
        val host = CoordinatorLayout(context)
        val dock = NativeDockView(context, intents::add)
        val behavior = dock.attachTo(host)
        val dragHandle = dock.findDescendantWithDescription("Dock 拖动柄")
        val expandAction = dragHandle.accessibilityActionNamed("完全展开 Dock")

        assertTrue(dragHandle.performAccessibilityAction(expandAction.id, null))

        assertEquals(listOf(DockIntent.ExpandSheet), intents)
        assertEquals(BottomSheetBehavior.STATE_HALF_EXPANDED, behavior.state)
    }

    @Test
    fun transientMaterialStatesHaveNoStableNativeDockState() {
        assertEquals(null, nativeDockStableState(BottomSheetBehavior.STATE_DRAGGING))
        assertEquals(null, nativeDockStableState(BottomSheetBehavior.STATE_SETTLING))
        assertTrue(isNativeDockTransientMaterialState(BottomSheetBehavior.STATE_DRAGGING))
        assertTrue(isNativeDockTransientMaterialState(BottomSheetBehavior.STATE_SETTLING))
    }

    private fun View.findDescendantWithDescription(description: String): View {
        if (contentDescription == description) return this
        if (this is ViewGroup) {
            for (index in 0 until childCount) {
                val child = getChildAt(index)
                runCatching { return child.findDescendantWithDescription(description) }
            }
        }
        error("No view with content description: $description")
    }

    private fun View.accessibilityActionNamed(label: String): AccessibilityNodeInfoCompat.AccessibilityActionCompat {
        val info = AccessibilityNodeInfoCompat.wrap(createAccessibilityNodeInfo())
        return info.actionList.single { it.label == label }
    }
}
