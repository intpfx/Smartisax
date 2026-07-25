package com.smartisax.browser.ui.shell

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.smartisax.browser.R
import com.smartisax.browser.controls.ThemeHeadingContract

internal data class NativeDockPalette(
    val surface: Int,
    val primaryText: Int,
    val secondaryText: Int,
)

internal fun nativeDockPalette(mode: String?): NativeDockPalette = when (mode) {
    ThemeHeadingContract.LIGHT -> NativeDockPalette(
        surface = Color.rgb(247, 248, 250),
        primaryText = Color.rgb(28, 29, 32),
        secondaryText = Color.rgb(89, 91, 96),
    )
    else -> NativeDockPalette(
        surface = Color.rgb(16, 17, 20),
        primaryText = Color.WHITE,
        secondaryText = Color.LTGRAY,
    )
}

internal fun nativeDockQuickControlsColumnCount(availableWidthPx: Int, density: Float): Int =
    if (density > 0f && availableWidthPx / density >= QUICK_CONTROLS_FOUR_COLUMN_MIN_WIDTH_DP) {
        4
    } else {
        3
    }

internal class NativeDockView(context: Context) : LinearLayout(context) {
    private var onIntent: ((DockIntent) -> Unit)? = null
    private var attachedBehavior: BottomSheetBehavior<NativeDockView>? = null
    private var renderedUiState = DockUiState()
    private var palette = nativeDockPalette(null)

    constructor(context: Context, onIntent: (DockIntent) -> Unit) : this(context) {
        this.onIntent = onIntent
    }
    private val dragHandle = TextView(context).apply {
        contentDescription = context.getString(R.string.native_dock_handle)
        gravity = Gravity.CENTER
        minimumHeight = dp(HANDLE_MIN_HEIGHT_DP)
        text = context.getString(R.string.native_dock_handle)
        setTextColor(palette.primaryText)
    }
    private val searchHeader = TextView(context).apply {
        id = R.id.native_dock_search_header
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(SEARCH_HEADER_MIN_HEIGHT_DP)
        text = context.getString(R.string.native_dock_preview)
        setPadding(dp(HORIZONTAL_PADDING_DP), 0, dp(HORIZONTAL_PADDING_DP), 0)
        setTextColor(palette.primaryText)
    }
    private val quickControlsAdapter = NativeQuickControlsAdapter { intent -> onIntent?.invoke(intent) }
    private val contentList = RecyclerView(context).apply {
        id = R.id.native_dock_content_list
        layoutManager = GridLayoutManager(context, MIN_GRID_COLUMNS).apply {
            spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                override fun getSpanSize(position: Int): Int =
                    if (quickControlsAdapter.isFullWidth(position)) spanCount else 1
            }
        }
        adapter = quickControlsAdapter
    }

    init {
        orientation = VERTICAL
        minimumHeight = dp(COLLAPSED_HEIGHT_DP)
        applyPalette(palette)
        elevation = dp(ELEVATION_DP).toFloat()

        addView(
            dragHandle,
            LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(HANDLE_MIN_HEIGHT_DP)),
        )
        addView(
            searchHeader,
            LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(SEARCH_HEADER_MIN_HEIGHT_DP),
            ),
        )
        addView(
            contentList,
            LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f,
            ),
        )
    }

    internal fun attachTo(host: CoordinatorLayout): BottomSheetBehavior<NativeDockView> {
        check(parent == null) { "NativeDockView is already attached" }
        val behavior = BottomSheetBehavior<NativeDockView>()
        host.addView(
            this,
            CoordinatorLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ).apply {
                gravity = Gravity.BOTTOM
                this.behavior = behavior
            },
        )
        behavior.apply {
            isHideable = false
            skipCollapsed = false
            isFitToContents = false
            peekHeight = dp(COLLAPSED_HEIGHT_DP)
            halfExpandedRatio = HALF_EXPANDED_RATIO
            state = renderedUiState.sheetState.toMaterialState()
        }
        attachedBehavior = behavior
        searchHeader.setOnClickListener {
            requestSheetEvent(
                NativeDockSheetEvent.SEARCH_HEADER_REQUESTED,
                DockIntent.SearchHeaderPressed,
            )
        }
        bindDragHandleAccessibility(behavior)
        return behavior
    }

    internal fun render(state: DockUiState) {
        renderedUiState = state
        val nextPalette = nativeDockPalette(state.theme?.mode)
        if (nextPalette != palette) applyPalette(nextPalette)
        quickControlsAdapter.render(
            quickControls = state.quickControls,
            busyKeys = state.busyQuickControlKeys,
            error = state.quickControlsError,
            theme = state.theme,
            themeBusy = state.themeBusy,
            themeStale = state.themeStale,
            themeActionSucceeded = state.themeActionSucceeded,
            themeError = state.themeError,
            language = state.language,
            languageBusy = state.languageBusy,
            languageStale = state.languageStale,
            languageActionSucceeded = state.languageActionSucceeded,
            languageError = state.languageError,
            wirelessAdb = state.wirelessAdb,
            wirelessAdbBusy = state.wirelessAdbBusy,
            wirelessAdbStale = state.wirelessAdbStale,
            wirelessAdbActionSucceeded = state.wirelessAdbActionSucceeded,
            wirelessAdbError = state.wirelessAdbError,
            portal = state.portal,
            portalBusy = state.portalBusy,
            portalStale = state.portalStale,
            portalActionSucceeded = state.portalActionSucceeded,
            portalError = state.portalError,
            agent = state.agent,
            agentBusy = state.agentBusy,
            agentStale = state.agentStale,
            agentKnownInactive = state.agentKnownInactive,
            agentActionSucceeded = state.agentActionSucceeded,
            agentError = state.agentError,
            palette = palette,
        )
        val behavior = attachedBehavior ?: return
        val materialState = state.sheetState.toMaterialState()
        if (!isNativeDockTransientMaterialState(behavior.state) && behavior.state != materialState) {
            behavior.state = materialState
        }
        nativeDockStableState(behavior.state)?.let { stableState ->
            updateDragHandleStateDescription(stableState.toMaterialState())
        }
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        if (width <= 0) return
        val grid = contentList.layoutManager as? GridLayoutManager ?: return
        val columns = nativeDockQuickControlsColumnCount(width, resources.displayMetrics.density)
        if (grid.spanCount != columns) {
            grid.spanCount = columns
        }
    }

    private fun bindDragHandleAccessibility(behavior: BottomSheetBehavior<NativeDockView>) {
        ViewCompat.setAccessibilityDelegate(
            dragHandle,
            object : AccessibilityDelegateCompat() {
                override fun onInitializeAccessibilityNodeInfo(
                    host: View,
                    info: AccessibilityNodeInfoCompat,
                ) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.addAction(
                        AccessibilityNodeInfoCompat.AccessibilityActionCompat(
                            R.id.native_dock_action_collapse,
                            context.getString(R.string.native_dock_action_collapse),
                        ),
                    )
                    info.addAction(
                        AccessibilityNodeInfoCompat.AccessibilityActionCompat(
                            R.id.native_dock_action_half_expand,
                            context.getString(R.string.native_dock_action_half_expand),
                        ),
                    )
                    info.addAction(
                        AccessibilityNodeInfoCompat.AccessibilityActionCompat(
                            R.id.native_dock_action_expand,
                            context.getString(R.string.native_dock_action_expand),
                        ),
                    )
                }

                override fun performAccessibilityAction(
                    host: View,
                    action: Int,
                    args: android.os.Bundle?,
                ): Boolean = when (action) {
                    R.id.native_dock_action_collapse -> {
                        requestSheetEvent(
                            NativeDockSheetEvent.COLLAPSE_REQUESTED,
                            DockIntent.CollapseSheet,
                        )
                        true
                    }
                    R.id.native_dock_action_half_expand -> {
                        requestSheetEvent(
                            NativeDockSheetEvent.HALF_EXPAND_REQUESTED,
                            DockIntent.HalfExpandSheet,
                        )
                        true
                    }
                    R.id.native_dock_action_expand -> {
                        requestSheetEvent(
                            NativeDockSheetEvent.EXPAND_REQUESTED,
                            DockIntent.ExpandSheet,
                        )
                        true
                    }
                    else -> super.performAccessibilityAction(host, action, args)
                }
            },
        )
        behavior.addBottomSheetCallback(
            object : BottomSheetBehavior.BottomSheetCallback() {
                override fun onStateChanged(bottomSheet: View, newState: Int) {
                    val state = nativeDockStableState(newState) ?: return
                    updateDragHandleStateDescription(newState)
                    if (state != renderedUiState.sheetState) {
                        onIntent?.invoke(DockIntent.SheetStateChanged(state))
                            ?: run { renderedUiState = renderedUiState.copy(sheetState = state) }
                    }
                }

                override fun onSlide(bottomSheet: View, slideOffset: Float) = Unit
            },
        )
        updateDragHandleStateDescription(behavior.state)
    }

    private fun requestSheetEvent(
        event: NativeDockSheetEvent,
        intent: DockIntent,
    ) {
        val sink = onIntent
        if (sink != null) {
            sink(intent)
            return
        }
        val currentState = attachedBehavior?.toNativeDockSheetState() ?: renderedUiState.sheetState
        render(
            renderedUiState.copy(
                sheetState = NativeDockSheetReducer.reduce(currentState, event),
            ),
        )
    }

    private fun updateDragHandleStateDescription(state: Int) {
        val description = when (state) {
            BottomSheetBehavior.STATE_EXPANDED -> R.string.native_dock_state_expanded
            BottomSheetBehavior.STATE_COLLAPSED -> R.string.native_dock_state_collapsed
            else -> R.string.native_dock_state_half_expanded
        }
        ViewCompat.setStateDescription(dragHandle, context.getString(description))
    }

    private fun applyPalette(nextPalette: NativeDockPalette) {
        palette = nextPalette
        dragHandle.setTextColor(nextPalette.primaryText)
        searchHeader.setTextColor(nextPalette.primaryText)
        background = GradientDrawable().apply {
            setColor(nextPalette.surface)
            cornerRadii = floatArrayOf(
                dp(CORNER_RADIUS_DP).toFloat(), dp(CORNER_RADIUS_DP).toFloat(),
                dp(CORNER_RADIUS_DP).toFloat(), dp(CORNER_RADIUS_DP).toFloat(),
                0f, 0f, 0f, 0f,
            )
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun BottomSheetBehavior<NativeDockView>.toNativeDockSheetState(): NativeDockSheetState =
        nativeDockStableState(state) ?: renderedUiState.sheetState

    private fun NativeDockSheetState.toMaterialState(): Int = when (this) {
        NativeDockSheetState.COLLAPSED -> BottomSheetBehavior.STATE_COLLAPSED
        NativeDockSheetState.HALF_EXPANDED -> BottomSheetBehavior.STATE_HALF_EXPANDED
        NativeDockSheetState.EXPANDED -> BottomSheetBehavior.STATE_EXPANDED
    }

    private companion object {
        const val COLLAPSED_HEIGHT_DP = 104
        const val HANDLE_MIN_HEIGHT_DP = 48
        const val SEARCH_HEADER_MIN_HEIGHT_DP = 56
        const val CORNER_RADIUS_DP = 24
        const val ELEVATION_DP = 8
        const val HORIZONTAL_PADDING_DP = 20
        const val HALF_EXPANDED_RATIO = 0.68f
        const val MIN_GRID_COLUMNS = 3
    }
}

private const val QUICK_CONTROLS_FOUR_COLUMN_MIN_WIDTH_DP = 360f
