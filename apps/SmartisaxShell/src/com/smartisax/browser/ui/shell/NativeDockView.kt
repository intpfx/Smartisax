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
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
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
    private val contentList = RecyclerView(context).apply {
        id = R.id.native_dock_content_list
        layoutManager = LinearLayoutManager(context)
        adapter = DockSkeletonAdapter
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
            state = NativeDockSheetState.HALF_EXPANDED.toMaterialState()
        }
        searchHeader.setOnClickListener {
            behavior.state = NativeDockSheetReducer.reduce(
                behavior.toNativeDockSheetState(),
                NativeDockSheetEvent.SEARCH_HEADER_REQUESTED,
            ).toMaterialState()
        }
        return behavior
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun BottomSheetBehavior<NativeDockView>.toNativeDockSheetState(): NativeDockSheetState =
        when (state) {
            BottomSheetBehavior.STATE_COLLAPSED -> NativeDockSheetState.COLLAPSED
            BottomSheetBehavior.STATE_EXPANDED -> NativeDockSheetState.EXPANDED
            else -> NativeDockSheetState.HALF_EXPANDED
        }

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
        const val SKELETON_MIN_HEIGHT_DP = 160
        const val HALF_EXPANDED_RATIO = 0.68f
    }

    private object DockSkeletonAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemCount(): Int = 1

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder =
            object : RecyclerView.ViewHolder(
                TextView(parent.context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    minimumHeight = (
                        SKELETON_MIN_HEIGHT_DP * resources.displayMetrics.density
                    ).toInt()
                    text = context.getString(R.string.native_dock_loading)
                    setPadding(
                        (HORIZONTAL_PADDING_DP * resources.displayMetrics.density).toInt(),
                        0,
                        (HORIZONTAL_PADDING_DP * resources.displayMetrics.density).toInt(),
                        0,
                    )
                    setTextColor(Color.LTGRAY)
                },
            ) {}

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) = Unit
    }
}
