package com.smartisanos.sidebar.core

const val MATCH_PARENT = -1

data class SidebarWindowMetrics(
    val screenWidthPx: Int,
    val screenHeightPx: Int,
    val sidebarWidthPx: Int,
    val sidebarHeightPx: Int,
    val topHeightPx: Int,
) {
    init {
        require(screenWidthPx > 0)
        require(screenHeightPx > 0)
        require(sidebarWidthPx in 0..screenWidthPx)
        require(sidebarHeightPx in 0..screenHeightPx)
        require(topHeightPx in 0..screenHeightPx)
    }
}

enum class SidebarWindowRole {
    TOP,
    CONTENT,
    SIDE,
    TASK_SUCK,
}

data class SidebarWindowSpec(
    val role: SidebarWindowRole,
    val title: String,
    val width: Int,
    val height: Int,
    val type: Int,
    val flags: Int,
    val gravity: Int,
)

object SidebarWindowContract {
    private const val TYPE_SIDEBAR = 2052
    private const val TYPE_SIDEBAR_STACK = 2051
    private const val FLAGS_SURFACE = 25_232_648
    private const val FLAGS_CONTENT = 25_232_672
    private const val GRAVITY_TOP_FILL_HORIZONTAL = 55
    private const val GRAVITY_BOTTOM_LEFT = 83
    private const val GRAVITY_BOTTOM_RIGHT = 85

    fun initial(
        metrics: SidebarWindowMetrics,
        activityStackEnabled: Boolean,
    ): List<SidebarWindowSpec> = listOf(
        SidebarWindowSpec(
            role = SidebarWindowRole.TOP,
            title = "sidebar_top_area",
            width = MATCH_PARENT,
            height = metrics.topHeightPx,
            type = TYPE_SIDEBAR,
            flags = FLAGS_SURFACE,
            gravity = GRAVITY_TOP_FILL_HORIZONTAL,
        ),
        SidebarWindowSpec(
            role = SidebarWindowRole.CONTENT,
            title = "sidebar_content_area",
            width = metrics.screenWidthPx - metrics.sidebarWidthPx,
            height = metrics.screenHeightPx - metrics.topHeightPx,
            type = TYPE_SIDEBAR,
            flags = FLAGS_CONTENT,
            gravity = GRAVITY_BOTTOM_LEFT,
        ),
        SidebarWindowSpec(
            role = SidebarWindowRole.SIDE,
            title = "sidebar_side_area_layout",
            width = if (activityStackEnabled) MATCH_PARENT else metrics.sidebarWidthPx,
            height = metrics.sidebarHeightPx,
            type = if (activityStackEnabled) TYPE_SIDEBAR_STACK else TYPE_SIDEBAR,
            flags = FLAGS_SURFACE,
            gravity = GRAVITY_BOTTOM_RIGHT,
        ),
        SidebarWindowSpec(
            role = SidebarWindowRole.TASK_SUCK,
            title = "sidebar_side_area_suck_view",
            width = MATCH_PARENT,
            height = MATCH_PARENT,
            type = TYPE_SIDEBAR,
            flags = FLAGS_SURFACE,
            gravity = GRAVITY_TOP_FILL_HORIZONTAL,
        ),
    )

    fun forMode(
        specs: List<SidebarWindowSpec>,
        mode: SidebarMode,
    ): List<SidebarWindowSpec> = specs.map { spec ->
        when (spec.role) {
            SidebarWindowRole.CONTENT -> spec.copy(
                gravity = if (mode == SidebarMode.LEFT) {
                    GRAVITY_BOTTOM_RIGHT
                } else {
                    GRAVITY_BOTTOM_LEFT
                },
            )

            SidebarWindowRole.SIDE -> spec.copy(
                gravity = if (mode == SidebarMode.LEFT) {
                    GRAVITY_BOTTOM_LEFT
                } else {
                    GRAVITY_BOTTOM_RIGHT
                },
            )

            SidebarWindowRole.TOP,
            SidebarWindowRole.TASK_SUCK,
            -> spec
        }
    }
}
