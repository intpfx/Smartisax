package com.smartisanos.sidebar.visual

import com.smartisanos.sidebar.core.SidebarMode

internal data class PixelRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

internal data class SidebarVisualMetrics(
    val screenWidthPx: Int,
    val screenHeightPx: Int,
    val topAreaHeightPx: Int,
    val topStripHeightPx: Int,
    val topContentBottomPaddingPx: Int,
    val sideAreaWidthPx: Int,
    val sideAreaHeightPx: Int,
    val taskItemWidthPx: Int,
    val taskItemHeightPx: Int,
    val taskItemSpacingPx: Int,
    val taskCount: Int,
)

internal data class SidebarVisualLayout(
    val topReserved: PixelRect,
    val topStrip: PixelRect,
    val sideArea: PixelRect,
    val taskCells: List<PixelRect>,
)

internal object SidebarVisualPlanner {
    fun plan(
        metrics: SidebarVisualMetrics,
        mode: SidebarMode,
    ): SidebarVisualLayout {
        require(mode != SidebarMode.HIDDEN) { "A hidden sidebar has no visible layout" }
        require(metrics.screenWidthPx > metrics.sideAreaWidthPx)
        require(metrics.screenHeightPx >= metrics.sideAreaHeightPx)
        require(
            metrics.topAreaHeightPx >=
                metrics.topStripHeightPx + metrics.topContentBottomPaddingPx,
        )
        require(metrics.topContentBottomPaddingPx >= 0)
        require(metrics.taskItemWidthPx in 1..metrics.sideAreaWidthPx)
        require(metrics.taskItemHeightPx > 0)
        require(metrics.taskItemSpacingPx >= 0)
        require(metrics.taskCount > 0)

        val sideTop = metrics.screenHeightPx - metrics.sideAreaHeightPx
        val sideLeft = if (mode == SidebarMode.LEFT) {
            0
        } else {
            metrics.screenWidthPx - metrics.sideAreaWidthPx
        }
        val sideArea = PixelRect(
            left = sideLeft,
            top = sideTop,
            right = sideLeft + metrics.sideAreaWidthPx,
            bottom = metrics.screenHeightPx,
        )
        val taskLeft = if (mode == SidebarMode.LEFT) {
            sideArea.left
        } else {
            sideArea.right - metrics.taskItemWidthPx
        }
        val taskRight = taskLeft + metrics.taskItemWidthPx
        val taskCells = List(metrics.taskCount) { index ->
            val top = sideTop + index * (metrics.taskItemHeightPx + metrics.taskItemSpacingPx)
            PixelRect(taskLeft, top, taskRight, top + metrics.taskItemHeightPx)
        }

        val topStripBottom = metrics.topAreaHeightPx - metrics.topContentBottomPaddingPx
        val topStrip = PixelRect(
            left = 0,
            top = topStripBottom - metrics.topStripHeightPx,
            right = metrics.screenWidthPx,
            bottom = topStripBottom,
        )
        return SidebarVisualLayout(
            topReserved = PixelRect(0, 0, metrics.screenWidthPx, topStrip.top),
            topStrip = topStrip,
            sideArea = sideArea,
            taskCells = taskCells,
        )
    }
}
