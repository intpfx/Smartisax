package com.smartisanos.sidebar.toparea

import kotlin.math.roundToInt

internal data class AppStripIconFrame(
    val slotSizePx: Int,
    val shadowFrameSizePx: Int,
    val contentSizePx: Int,
    val paddingLeftPx: Int,
    val paddingTopPx: Int,
    val paddingRightPx: Int,
    val paddingBottomPx: Int,
) {
    val visualGapPx: Int get() = slotSizePx - contentSizePx
}

/**
 * Reproduces the retained Sidebar icon geometry without coupling tests to Android.
 *
 * The stock view is a 45dp slot containing a 41dp, 246px shadow bitmap whose
 * opaque application artwork occupies the original 192px square. The rewrite
 * loads the raw icon, so it must reserve the same transparent frame itself.
 */
internal object AppStripVisualPolicy {
    private const val SLOT_DP = 45
    private const val SHADOW_FRAME_DP = 41
    private const val STOCK_ICON_ORIGIN_PX = 192
    private const val STOCK_ICON_WITH_SHADOW_PX = 246

    fun forDensity(density: Float): AppStripIconFrame {
        require(density > 0f)
        val slot = (SLOT_DP * density).roundToInt()
        val shadowFrame = (SHADOW_FRAME_DP * density).roundToInt()
        val content = (
            shadowFrame.toFloat() * STOCK_ICON_ORIGIN_PX / STOCK_ICON_WITH_SHADOW_PX
        ).roundToInt()
        val horizontalRemainder = slot - content
        val verticalRemainder = slot - content
        val left = horizontalRemainder / 2
        val top = verticalRemainder / 2
        return AppStripIconFrame(
            slotSizePx = slot,
            shadowFrameSizePx = shadowFrame,
            contentSizePx = content,
            paddingLeftPx = left,
            paddingTopPx = top,
            paddingRightPx = horizontalRemainder - left,
            paddingBottomPx = verticalRemainder - top,
        )
    }
}
