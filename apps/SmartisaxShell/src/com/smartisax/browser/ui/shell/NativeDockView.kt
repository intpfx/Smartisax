package com.smartisax.browser.ui.shell

import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.smartisax.browser.R
import com.smartisax.browser.controls.ThemeHeadingContract

internal data class NativeDockPalette(
    val surface: Int,
    val cardSurface: Int,
    val line: Int,
    val accent: Int,
    val accentSoft: Int,
    val iconSurface: Int,
    val momentary: Int,
    val momentarySoft: Int,
    val primaryText: Int,
    val secondaryText: Int,
)

internal fun nativeDockPalette(mode: String?): NativeDockPalette = when (mode) {
    ThemeHeadingContract.LIGHT -> NativeDockPalette(
        surface = Color.rgb(247, 248, 250),
        cardSurface = Color.WHITE,
        line = Color.rgb(218, 221, 224),
        accent = Color.rgb(47, 125, 225),
        accentSoft = Color.rgb(220, 233, 248),
        iconSurface = Color.rgb(232, 235, 237),
        momentary = Color.rgb(45, 143, 99),
        momentarySoft = Color.rgb(222, 239, 232),
        primaryText = Color.rgb(28, 29, 32),
        secondaryText = Color.rgb(89, 91, 96),
    )
    else -> NativeDockPalette(
        surface = Color.rgb(17, 24, 22),
        cardSurface = Color.rgb(29, 36, 34),
        line = Color.rgb(61, 70, 67),
        accent = Color.rgb(84, 157, 244),
        accentSoft = Color.rgb(35, 67, 103),
        iconSurface = Color.rgb(48, 56, 53),
        momentary = Color.rgb(79, 184, 134),
        momentarySoft = Color.rgb(31, 74, 57),
        primaryText = Color.WHITE,
        secondaryText = Color.rgb(180, 188, 185),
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
    private val dragHandle = FrameLayout(context).apply {
        contentDescription = context.getString(R.string.native_dock_handle)
        minimumHeight = dp(HANDLE_MIN_HEIGHT_DP)
        addView(
            View(context).apply {
                id = R.id.native_dock_drag_bar
                background = roundedBackground(
                    color = Color.argb(72, 36, 42, 47),
                    radiusDp = DRAG_BAR_RADIUS_DP,
                )
            },
            FrameLayout.LayoutParams(
                dp(DRAG_BAR_WIDTH_DP),
                dp(DRAG_BAR_HEIGHT_DP),
                Gravity.CENTER,
            ),
        )
    }
    private val searchIcon = TextView(context).apply {
        id = R.id.native_dock_search_icon
        gravity = Gravity.CENTER
        text = "✦"
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
        setTypeface(typeface, Typeface.BOLD)
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private val searchLabel = TextView(context).apply {
        id = R.id.native_dock_search_label
        gravity = Gravity.CENTER_VERTICAL
        text = context.getString(R.string.native_dock_preview)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
        setTypeface(typeface, Typeface.BOLD)
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private val searchHeader = FrameLayout(context).apply {
        id = R.id.native_dock_search_header
        minimumHeight = dp(SEARCH_HEADER_MIN_HEIGHT_DP)
        contentDescription = context.getString(R.string.native_dock_preview)
        addView(
            searchIcon,
            FrameLayout.LayoutParams(
                dp(SEARCH_ICON_SIZE_DP),
                dp(SEARCH_HEADER_MIN_HEIGHT_DP),
                Gravity.START,
            ),
        )
        addView(
            searchLabel,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(SEARCH_HEADER_MIN_HEIGHT_DP),
            ).apply {
                marginStart = dp(SEARCH_ICON_SIZE_DP)
                marginEnd = dp(SEARCH_HORIZONTAL_INSET_DP)
            },
        )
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
        clipToPadding = false
        setPadding(
            dp(CONTENT_HORIZONTAL_PADDING_DP),
            dp(CONTENT_TOP_PADDING_DP),
            dp(CONTENT_HORIZONTAL_PADDING_DP),
            dp(CONTENT_BOTTOM_PADDING_DP),
        )
        addItemDecoration(NativeDockSpacingDecoration(dp(GRID_GAP_DP)))
        itemAnimator = DefaultItemAnimator().apply {
            addDuration = CONTENT_MOTION_DURATION_MS
            changeDuration = CONTENT_MOTION_DURATION_MS
            moveDuration = CONTENT_MOTION_DURATION_MS
            removeDuration = CONTENT_MOTION_DURATION_MS
        }
        overScrollMode = View.OVER_SCROLL_NEVER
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
            ).apply {
                marginStart = dp(SEARCH_HORIZONTAL_MARGIN_DP)
                marginEnd = dp(SEARCH_HORIZONTAL_MARGIN_DP)
                bottomMargin = dp(SEARCH_BOTTOM_MARGIN_DP)
            },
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
        updateSheetChrome(behavior.state)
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
                    updateSheetChrome(newState)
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
        searchIcon.setTextColor(nextPalette.secondaryText)
        searchLabel.setTextColor(nextPalette.secondaryText)
        searchHeader.background = roundedBackground(
            color = nextPalette.cardSurface,
            radiusDp = SEARCH_RADIUS_DP,
            strokeColor = nextPalette.line,
        )
        updateSheetChrome(attachedBehavior?.state ?: renderedUiState.sheetState.toMaterialState())
    }

    private fun updateSheetChrome(materialState: Int) {
        val expanded = materialState == BottomSheetBehavior.STATE_EXPANDED
        background = roundedTopBackground(
            color = palette.surface,
            radiusDp = if (expanded) 0 else CORNER_RADIUS_DP,
            strokeColor = if (expanded) Color.TRANSPARENT else palette.line,
        )
        elevation = dp(if (expanded) 0 else ELEVATION_DP).toFloat()
        (layoutParams as? CoordinatorLayout.LayoutParams)?.let { params ->
            val margin = dp(if (expanded) 0 else FLOATING_MARGIN_DP)
            if (
                params.leftMargin != margin ||
                params.rightMargin != margin ||
                params.bottomMargin != margin
            ) {
                params.leftMargin = margin
                params.rightMargin = margin
                params.bottomMargin = margin
                layoutParams = params
            }
        }
    }

    private fun roundedBackground(
        color: Int,
        radiusDp: Int,
        strokeColor: Int? = null,
    ): GradientDrawable = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
        strokeColor?.let { setStroke(dp(1), it) }
    }

    private fun roundedTopBackground(
        color: Int,
        radiusDp: Int,
        strokeColor: Int,
    ): GradientDrawable = GradientDrawable().apply {
        setColor(color)
        val radius = dp(radiusDp).toFloat()
        cornerRadii = floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f)
        if (strokeColor != Color.TRANSPARENT) setStroke(dp(1), strokeColor)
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
        const val CORNER_RADIUS_DP = 22
        const val ELEVATION_DP = 16
        const val DRAG_BAR_WIDTH_DP = 42
        const val DRAG_BAR_HEIGHT_DP = 5
        const val DRAG_BAR_RADIUS_DP = 3
        const val SEARCH_RADIUS_DP = 28
        const val SEARCH_ICON_SIZE_DP = 48
        const val SEARCH_HORIZONTAL_INSET_DP = 14
        const val SEARCH_HORIZONTAL_MARGIN_DP = 12
        const val SEARCH_BOTTOM_MARGIN_DP = 10
        const val CONTENT_HORIZONTAL_PADDING_DP = 12
        const val CONTENT_TOP_PADDING_DP = 2
        const val CONTENT_BOTTOM_PADDING_DP = 24
        const val GRID_GAP_DP = 7
        const val FLOATING_MARGIN_DP = 10
        const val HALF_EXPANDED_RATIO = 0.68f
        const val MIN_GRID_COLUMNS = 3
        const val CONTENT_MOTION_DURATION_MS = 160L
    }
}

private class NativeDockSpacingDecoration(
    private val spacing: Int,
) : RecyclerView.ItemDecoration() {
    override fun getItemOffsets(
        outRect: Rect,
        view: View,
        parent: RecyclerView,
        state: RecyclerView.State,
    ) {
        val half = spacing / 2
        outRect.set(half, half, spacing - half, spacing - half)
    }
}

private const val QUICK_CONTROLS_FOUR_COLUMN_MIN_WIDTH_DP = 360f
