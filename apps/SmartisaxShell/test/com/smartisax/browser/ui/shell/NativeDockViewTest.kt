package com.smartisax.browser.ui.shell

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.smartisax.browser.R
import com.smartisax.browser.controls.ThemeState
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
        dock.findViewById<View>(R.id.native_dock_search_header).performClick()

        assertEquals(BottomSheetBehavior.STATE_HALF_EXPANDED, behavior.state)
    }

    @Test
    fun expandedSearchHeaderClickPreservesTheExpandedDockState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val host = CoordinatorLayout(context)
        val dock = NativeDockView(context)
        val behavior = dock.attachTo(host)

        behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dock.findViewById<View>(R.id.native_dock_search_header).performClick()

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
        dock.findViewById<View>(R.id.native_dock_search_header).performClick()

        assertEquals(listOf(DockIntent.SearchHeaderPressed), intents)
        assertEquals(BottomSheetBehavior.STATE_COLLAPSED, behavior.state)

        dock.render(DockUiState(sheetState = NativeDockSheetState.HALF_EXPANDED))

        assertEquals(BottomSheetBehavior.STATE_HALF_EXPANDED, behavior.state)
    }

    @Test
    fun nativeDockKeepsTheThemeLanguageWirelessAdbPortalAndAgentSectionsAvailableBeforeQuickControlsLoad() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dock = NativeDockView(context)

        val contentList = dock.findViewById<RecyclerView>(R.id.native_dock_content_list)

        assertEquals(6, contentList.adapter?.itemCount)
    }

    @Test
    fun nativeDockChangesItsSurfaceAndHeaderTextForTheTypedThemeState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dock = NativeDockView(context)
        val header = dock.findViewById<TextView>(R.id.native_dock_search_label)

        dock.render(DockUiState(theme = ThemeState(ok = true, mode = "light", nightMode = 1)))

        assertEquals(Color.rgb(247, 248, 250), dock.backgroundColor())
        assertEquals(Color.rgb(89, 91, 96), header.currentTextColor)

        dock.render(DockUiState(theme = ThemeState(ok = true, mode = "dark", nightMode = 2)))

        assertEquals(Color.rgb(17, 24, 22), dock.backgroundColor())
        assertEquals(Color.rgb(180, 188, 185), header.currentTextColor)
    }

    @Test
    fun nativeDockRestoresTheWebDockHandleSearchPillAndFloatingSheetChrome() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dock = NativeDockView(context)
        val density = context.resources.displayMetrics.density
        val handle = dock.findViewById<View>(R.id.native_dock_drag_bar)
        val search = dock.findViewById<FrameLayout>(R.id.native_dock_search_header)
        val searchIcon = dock.findViewById<TextView>(R.id.native_dock_search_icon)
        val searchLabel = dock.findViewById<TextView>(R.id.native_dock_search_label)
        val content = dock.findViewById<RecyclerView>(R.id.native_dock_content_list)

        assertEquals(42f, handle.layoutParams.width / density, 0.01f)
        assertEquals(5f, handle.layoutParams.height / density, 0.01f)
        assertEquals("✦", searchIcon.text)
        val oneSp = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            1f,
            context.resources.displayMetrics,
        )
        assertEquals(17f, searchLabel.textSize / oneSp, 0.01f)
        assertEquals(28f, (search.background as GradientDrawable).cornerRadius / density, 0.01f)
        assertEquals(16f, dock.elevation / density, 0.01f)
        assertEquals(12f, content.paddingLeft / density, 0.01f)
        assertTrue(content.clipToPadding.not())
    }

    @Test
    fun dragHandleCanExpandDockThroughAnAccessibleActionAndDescribesItsState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val host = CoordinatorLayout(context)
        val dock = NativeDockView(context)
        val behavior = dock.attachTo(host)
        val dragHandle = dock.findDescendantWithDescription(context.getString(R.string.native_dock_handle))

        assertEquals(
            context.getString(R.string.native_dock_state_half_expanded),
            ViewCompat.getStateDescription(dragHandle),
        )
        val info = AccessibilityNodeInfoCompat.wrap(dragHandle.createAccessibilityNodeInfo())
        val expandAction = info.actionList.single {
            it.label == context.getString(R.string.native_dock_action_expand)
        }

        assertTrue(dragHandle.performAccessibilityAction(expandAction.id, null))

        assertEquals(BottomSheetBehavior.STATE_EXPANDED, behavior.state)
        assertEquals(
            context.getString(R.string.native_dock_state_expanded),
            ViewCompat.getStateDescription(dragHandle),
        )
    }

    @Test
    fun dragHandleCanCollapseAndRestoreHalfDockThroughAccessibleActions() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val host = CoordinatorLayout(context)
        val dock = NativeDockView(context)
        val behavior = dock.attachTo(host)
        val dragHandle = dock.findDescendantWithDescription(context.getString(R.string.native_dock_handle))
        behavior.state = BottomSheetBehavior.STATE_EXPANDED

        val collapseAction = dragHandle.accessibilityActionNamed(
            context.getString(R.string.native_dock_action_collapse),
        )
        assertTrue(dragHandle.performAccessibilityAction(collapseAction.id, null))
        assertEquals(BottomSheetBehavior.STATE_COLLAPSED, behavior.state)
        assertEquals(
            context.getString(R.string.native_dock_state_collapsed),
            ViewCompat.getStateDescription(dragHandle),
        )

        val halfExpandAction = dragHandle.accessibilityActionNamed(
            context.getString(R.string.native_dock_action_half_expand),
        )
        assertTrue(dragHandle.performAccessibilityAction(halfExpandAction.id, null))
        assertEquals(BottomSheetBehavior.STATE_HALF_EXPANDED, behavior.state)
        assertEquals(
            context.getString(R.string.native_dock_state_half_expanded),
            ViewCompat.getStateDescription(dragHandle),
        )
    }

    @Test
    fun dragHandleActionIsForwardedAsAnIntentWhenStateIsViewModelOwned() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intents = mutableListOf<DockIntent>()
        val host = CoordinatorLayout(context)
        val dock = NativeDockView(context, intents::add)
        val behavior = dock.attachTo(host)
        val dragHandle = dock.findDescendantWithDescription(context.getString(R.string.native_dock_handle))
        val expandAction = dragHandle.accessibilityActionNamed(
            context.getString(R.string.native_dock_action_expand),
        )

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

    @Test
    fun quickControlsGridUsesThreeColumnsOnNarrowWidthsAndFourWhenItFits() {
        assertEquals(3, nativeDockQuickControlsColumnCount(359, 1f))
        assertEquals(4, nativeDockQuickControlsColumnCount(360, 1f))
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

    private fun View.backgroundColor(): Int =
        requireNotNull((background as GradientDrawable).color).defaultColor
}
