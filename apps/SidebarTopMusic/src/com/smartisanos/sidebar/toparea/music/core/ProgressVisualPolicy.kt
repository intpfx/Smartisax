package com.smartisanos.sidebar.toparea.music.core

data class ProgressVisualStyle(
    val trackHeightDp: Float,
    val touchHeightDp: Float,
    val contrastVeilHeightDp: Float,
    val thumbVisible: Boolean,
)

fun sidebarProgressVisualStyle(): ProgressVisualStyle = ProgressVisualStyle(
    trackHeightDp = 8f,
    touchHeightDp = 48f,
    contrastVeilHeightDp = 12f,
    thumbVisible = false,
)
