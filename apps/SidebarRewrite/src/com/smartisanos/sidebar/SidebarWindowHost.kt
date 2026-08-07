package com.smartisanos.sidebar

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Point
import android.os.Build
import android.view.FooDisplayResultInfo
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import com.smartisanos.sidebar.content.ContentKind
import com.smartisanos.sidebar.content.SidebarContentView
import com.smartisanos.sidebar.content.SidebarSideAreaView
import com.smartisanos.sidebar.dictionary.DictionaryResultBridge
import com.smartisanos.sidebar.dictionary.DictionaryResultWindow
import com.smartisanos.sidebar.toparea.SidebarTopAreaView
import com.smartisanos.sidebar.toparea.SidebarToolController
import com.smartisanos.sidebar.toparea.TopToolKind
import com.smartisanos.sidebar.core.SidebarMode
import com.smartisanos.sidebar.core.SidebarWindowContract
import com.smartisanos.sidebar.core.SidebarWindowMetrics
import com.smartisanos.sidebar.core.SidebarWindowRole
import com.smartisanos.sidebar.core.SidebarWindowSpec
import com.smartisanos.sidebar.visual.SidebarVisualMetrics
import com.smartisanos.sidebar.visual.SidebarVisualPlanner
import smartisanos.api.LayoutParamsSmt

internal class SidebarWindowHost(context: Context) {
    private val appContext = context.applicationContext
    private val windowManager = appContext.getSystemService(WindowManager::class.java)
    private val views = linkedMapOf<SidebarWindowRole, View>()
    private val dictionaryResultWindow = DictionaryResultWindow(appContext)
    private val toolController = SidebarToolController(
        context = appContext,
        showRecentPhoto = { showContent(ContentKind.RECENT_PHOTO) },
        dismissContent = ::dismissContent,
        dismissDictionaryResult = ::dismissDictionaryResult,
        render = { state ->
            (views[SidebarWindowRole.TOP] as? SidebarTopAreaView)?.renderToolState(state)
        },
    )
    private var specs: List<SidebarWindowSpec> = emptyList()
    private lateinit var metrics: SidebarWindowMetrics
    private lateinit var visualMetrics: SidebarVisualMetrics

    fun attachHidden() {
        if (views.isNotEmpty()) return
        metrics = readWindowMetrics()
        visualMetrics = SidebarVisualMetrics(
            screenWidthPx = metrics.screenWidthPx,
            screenHeightPx = metrics.screenHeightPx,
            topAreaHeightPx = metrics.topHeightPx,
            topStripHeightPx = appContext.resources.getDimensionPixelSizeByName(
                "top_drag_view_height",
                150,
            ),
            topContentBottomPaddingPx = appContext.resources.getDimensionPixelSizeByName(
                "task_view_item_margin",
                5,
            ),
            sideAreaWidthPx = metrics.sidebarWidthPx,
            sideAreaHeightPx = metrics.sidebarHeightPx,
            taskItemWidthPx = appContext.resources.getDimensionPixelSizeByName(
                "side_area_item_width",
                267,
            ),
            taskItemHeightPx = appContext.resources.getDimensionPixelSizeByName(
                "side_area_item_height",
                579,
            ),
            taskItemSpacingPx = 6,
            taskCount = 3,
        )
        specs = SidebarWindowContract.initial(
            metrics = metrics,
            activityStackEnabled = Build.VERSION.SDK_INT >= 29,
        )
        try {
            specs.forEach { spec ->
                val view = createView(spec.role).apply { visibility = View.GONE }
                windowManager.addView(view, spec.toLayoutParams())
                views[spec.role] = view
            }
            (views[SidebarWindowRole.TOP] as? SidebarTopAreaView)?.start()
            DictionaryResultBridge.install(::showDictionaryResult, ::dismissDictionaryResult)
            toolController.start()
        } catch (failure: RuntimeException) {
            destroy()
            throw failure
        }
    }

    fun render(mode: SidebarMode) {
        specs = SidebarWindowContract.forMode(specs, mode)
        specs.forEach { spec ->
            val view = views[spec.role] ?: return@forEach
            val params = view.layoutParams as? WindowManager.LayoutParams ?: return@forEach
            if (params.gravity != spec.gravity) {
                params.gravity = spec.gravity
                windowManager.updateViewLayout(view, params)
            }
        }
        val visible = mode != SidebarMode.HIDDEN
        val visualLayout = if (visible) SidebarVisualPlanner.plan(visualMetrics, mode) else null
        views[SidebarWindowRole.TOP]?.visibility = if (visible) View.VISIBLE else View.GONE
        views[SidebarWindowRole.SIDE]?.visibility = if (visible) View.VISIBLE else View.GONE
        visualLayout?.let { layout ->
            (views[SidebarWindowRole.TOP] as? SidebarTopAreaView)?.applyVisualLayout(layout)
        }
        (views[SidebarWindowRole.SIDE] as? SidebarSideAreaView)?.apply {
            setMode(mode)
            visualLayout?.let(::applyVisualLayout)
            if (visible) start() else stop()
        }
        if (!visible) dismissContent()
    }

    fun dismissContent() {
        (views[SidebarWindowRole.CONTENT] as? SidebarContentView)?.stop()
        (views[SidebarWindowRole.SIDE] as? SidebarSideAreaView)?.stop()
        views[SidebarWindowRole.CONTENT]?.visibility = View.GONE
        views[SidebarWindowRole.TASK_SUCK]?.visibility = View.GONE
        toolController.contentVisibilityChanged(false)
    }

    fun setEnabled(enabled: Boolean) {
        views.values.forEach { it.isEnabled = enabled }
    }

    fun toggleTopArea() {
        views[SidebarWindowRole.TOP]?.let { top ->
            top.visibility = if (top.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
    }

    fun showGlobalShare(intent: Intent?) {
        if (intent == null) return
        val content = views[SidebarWindowRole.CONTENT] as? SidebarContentView ?: return
        content.showShare(intent)
        toolController.contentVisibilityChanged(true)
    }

    fun showDictionaryResult(result: FooDisplayResultInfo?) {
        dictionaryResultWindow.show(result)
        toolController.dictionaryVisibilityChanged(true)
    }

    fun dismissDictionaryResult() {
        dictionaryResultWindow.dismiss()
        toolController.dictionaryVisibilityChanged(false)
    }

    fun destroy() {
        toolController.stop()
        DictionaryResultBridge.clear()
        dictionaryResultWindow.dismiss()
        (views[SidebarWindowRole.TOP] as? SidebarTopAreaView)?.stop()
        (views[SidebarWindowRole.CONTENT] as? SidebarContentView)?.stop()
        views.values.toList().asReversed().forEach { view ->
            runCatching { windowManager.removeViewImmediate(view) }
        }
        views.clear()
        specs = emptyList()
    }

    private fun createView(role: SidebarWindowRole): View = when (role) {
        SidebarWindowRole.TOP -> SidebarTopAreaView(appContext, ::onToolSelected)

        SidebarWindowRole.CONTENT -> SidebarContentView(appContext, ::dismissContent)

        SidebarWindowRole.SIDE -> SidebarSideAreaView(
            context = appContext,
            panelWidthPx = metrics.sidebarWidthPx,
        )

        SidebarWindowRole.TASK_SUCK -> FrameLayout(appContext).apply {
            setBackgroundColor(Color.TRANSPARENT)
        }
    }

    private fun showContent(kind: ContentKind) {
        (views[SidebarWindowRole.CONTENT] as? SidebarContentView)?.show(kind)
        toolController.contentVisibilityChanged(true)
    }

    private fun onToolSelected(kind: TopToolKind) = toolController.click(kind)

    private fun label(text: String, sizeSp: Float): TextView = TextView(appContext).apply {
        this.text = text
        textSize = sizeSp
        setTextColor(Color.WHITE)
        setPadding(24, 20, 24, 20)
    }

    private fun SidebarWindowSpec.toLayoutParams(): WindowManager.LayoutParams =
        WindowManager.LayoutParams(width, height, type, flags, -3).apply {
            gravity = this@toLayoutParams.gravity
            setTitle(this@toLayoutParams.title)
            packageName = appContext.packageName
            configureOemFlags(this@toLayoutParams.role, this)
        }

    private fun configureOemFlags(
        role: SidebarWindowRole,
        params: WindowManager.LayoutParams,
    ) {
        if (role != SidebarWindowRole.CONTENT) addPrivateFlag(params, 64)
        if (role == SidebarWindowRole.TOP || role == SidebarWindowRole.CONTENT || role == SidebarWindowRole.SIDE) {
            LayoutParamsSmt.getInstance().add_smartisanPrivateFlag(params, 134_217_728)
        }
        if (role == SidebarWindowRole.TOP) {
            LayoutParamsSmt.getInstance().add_smartisanPrivateFlag(params, 536_870_912)
        }
        LayoutParamsSmt.getInstance().set_isEatHomeKey(
            params,
            role != SidebarWindowRole.TASK_SUCK,
        )
    }

    private fun addPrivateFlag(params: WindowManager.LayoutParams, flag: Int) {
        runCatching {
            val field = WindowManager.LayoutParams::class.java.getField("privateFlags")
            field.setInt(params, field.getInt(params) or flag)
        }
    }

    @Suppress("DEPRECATION")
    private fun readWindowMetrics(): SidebarWindowMetrics {
        val size = Point()
        windowManager.defaultDisplay.getRealSize(size)
        val screenWidth = minOf(size.x, size.y)
        val screenHeight = maxOf(size.x, size.y)
        return SidebarWindowMetrics(
            screenWidthPx = screenWidth,
            screenHeightPx = screenHeight,
            sidebarWidthPx = appContext.resources.getDimensionPixelSizeByName(
                "side_area_root_width",
                273,
            ),
            sidebarHeightPx = appContext.resources.getDimensionPixelSizeByName(
                "side_area_root_height",
                1748,
            ),
            topHeightPx = appContext.resources.getDimensionPixelSizeByName(
                "top_view_height",
                592,
            ),
        )
    }
}
