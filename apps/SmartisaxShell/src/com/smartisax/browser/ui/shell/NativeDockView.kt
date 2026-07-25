package com.smartisax.browser.ui.shell

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.coordinatorlayout.widget.CoordinatorLayout
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.smartisax.browser.R

internal class NativeDockView(context: Context) : LinearLayout(context) {
    private val searchHeader = TextView(context).apply {
        id = R.id.native_dock_search_header
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(SEARCH_HEADER_MIN_HEIGHT_DP)
        text = context.getString(R.string.native_dock_preview)
        setPadding(dp(HORIZONTAL_PADDING_DP), 0, dp(HORIZONTAL_PADDING_DP), 0)
        setTextColor(Color.WHITE)
    }

    init {
        orientation = VERTICAL
        minimumHeight = dp(COLLAPSED_HEIGHT_DP)
        background = GradientDrawable().apply {
            setColor(Color.rgb(16, 17, 20))
            cornerRadii = floatArrayOf(
                dp(CORNER_RADIUS_DP).toFloat(), dp(CORNER_RADIUS_DP).toFloat(),
                dp(CORNER_RADIUS_DP).toFloat(), dp(CORNER_RADIUS_DP).toFloat(),
                0f, 0f, 0f, 0f,
            )
        }
        elevation = dp(ELEVATION_DP).toFloat()

        addView(
            TextView(context).apply {
                contentDescription = context.getString(R.string.native_dock_handle)
                gravity = Gravity.CENTER
                minimumHeight = dp(HANDLE_MIN_HEIGHT_DP)
                text = context.getString(R.string.native_dock_handle)
                setTextColor(Color.WHITE)
            },
            LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(HANDLE_MIN_HEIGHT_DP)),
        )
        addView(
            searchHeader,
            LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(SEARCH_HEADER_MIN_HEIGHT_DP),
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
            state = BottomSheetBehavior.STATE_HALF_EXPANDED
        }
        searchHeader.setOnClickListener {
            if (behavior.state == BottomSheetBehavior.STATE_COLLAPSED) {
                behavior.state = BottomSheetBehavior.STATE_HALF_EXPANDED
            }
        }
        return behavior
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private companion object {
        const val COLLAPSED_HEIGHT_DP = 104
        const val HANDLE_MIN_HEIGHT_DP = 48
        const val SEARCH_HEADER_MIN_HEIGHT_DP = 56
        const val CORNER_RADIUS_DP = 24
        const val ELEVATION_DP = 8
        const val HORIZONTAL_PADDING_DP = 20
        const val HALF_EXPANDED_RATIO = 0.68f
    }
}
