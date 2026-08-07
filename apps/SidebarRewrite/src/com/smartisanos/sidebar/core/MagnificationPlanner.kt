package com.smartisanos.sidebar.core

import kotlin.math.roundToInt

data class ScreenGeometry(
    val widthPx: Int,
    val heightPx: Int,
    val sidebarWidthPx: Int,
) {
    init {
        require(widthPx > 0)
        require(heightPx > 0)
        require(sidebarWidthPx in 0..widthPx)
    }
}

data class ScreenCrop(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

data class MagnificationPlan(
    val mode: SidebarMode,
    val offsetX: Float,
    val offsetY: Float,
    val scale: Float,
    val animate: Boolean,
    val durationMillis: Long,
    val crop: ScreenCrop,
)

object MagnificationPlanner {
    private const val ANIMATION_DURATION_MILLIS = 300L

    fun plan(
        geometry: ScreenGeometry,
        mode: SidebarMode,
        animate: Boolean,
    ): MagnificationPlan {
        val sidebarRatio = (
            (geometry.sidebarWidthPx.toFloat() / geometry.widthPx) * 10_000f
        ).roundToInt() / 10_000f
        val crop = ScreenCrop(0, 0, geometry.widthPx, geometry.heightPx)

        if (mode == SidebarMode.HIDDEN) {
            return MagnificationPlan(
                mode = mode,
                offsetX = 0f,
                offsetY = 0f,
                scale = 1f,
                animate = animate,
                durationMillis = ANIMATION_DURATION_MILLIS,
                crop = crop,
            )
        }

        return MagnificationPlan(
            mode = mode,
            offsetX = if (mode == SidebarMode.LEFT) geometry.widthPx * sidebarRatio else 0f,
            offsetY = geometry.heightPx * sidebarRatio,
            scale = 1f - sidebarRatio,
            animate = animate,
            durationMillis = ANIMATION_DURATION_MILLIS,
            crop = crop,
        )
    }
}
