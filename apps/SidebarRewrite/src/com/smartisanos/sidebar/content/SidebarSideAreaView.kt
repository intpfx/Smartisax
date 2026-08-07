package com.smartisanos.sidebar.content

import android.app.ActivityManager
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Region
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.smartisanos.sidebar.getDimensionPixelSizeByName
import com.smartisanos.sidebar.core.SidebarMode
import com.smartisanos.sidebar.sidearea.TaskSlot
import com.smartisanos.sidebar.sidearea.TaskSlotModel
import com.smartisanos.sidebar.sidearea.TaskSlotPersistence
import com.smartisanos.sidebar.visual.SidebarVisualLayout
import java.lang.reflect.Proxy
import smartisanos.view.ActivityStackView

internal class SidebarSideAreaView(
    context: Context,
    private val panelWidthPx: Int,
) : FrameLayout(context) {
    private val persistence = TaskSlotPersistence(context)
    private val activityManager = context.getSystemService(ActivityManager::class.java)
    private val taskViews = ArrayList<ActivityStackView>(TASK_COUNT)
    private val taskSlots = ArrayList<FrameLayout>(TASK_COUNT)
    private val taskItemWidthPx = resources.getDimensionPixelSizeByName(
        "side_area_item_width",
        267,
    )
    private val taskItemHeightPx = resources.getDimensionPixelSizeByName(
        "side_area_item_height",
        579,
    )
    private var slots = persistence.load()
    private var mode = SidebarMode.RIGHT
    private var internalInsetsProxy: Any? = null
    private val panel = FrameLayout(context).apply {
        // Keep the stock 6px geometry, but paint the underlay with the retained
        // task surface so an empty slot does not expose a solid-black seam.
        setNamedBackground("task_view_bg", Color.rgb(23, 24, 27))
        repeat(TASK_COUNT) { index ->
            addView(taskSlotView(index), taskSlotLayoutParams(index, mode))
        }
    }

    init {
        setBackgroundColor(Color.TRANSPARENT)
        addView(
            panel,
            LayoutParams(panelWidthPx, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END),
        )
    }

    fun setMode(mode: SidebarMode) {
        this.mode = mode
        val params = panel.layoutParams as LayoutParams
        params.gravity = if (mode == SidebarMode.LEFT) Gravity.START else Gravity.END
        panel.layoutParams = params
        taskSlots.forEachIndexed { index, slot ->
            slot.layoutParams = taskSlotLayoutParams(index, mode)
        }
    }

    fun applyVisualLayout(layout: SidebarVisualLayout) {
        taskSlots.forEachIndexed { index, slot ->
            val cell = layout.taskCells[index]
            slot.layoutParams = LayoutParams(
                cell.width,
                cell.height,
                if (mode == SidebarMode.LEFT) Gravity.START else Gravity.END,
            ).apply { topMargin = cell.top - layout.sideArea.top }
        }
    }

    fun start() {
        installTouchRegion()
        renderTasks()
    }

    fun stop() {
        removeTouchRegion()
    }

    private fun taskSlotView(index: Int): View = FrameLayout(context).apply {
        setNamedBackground("task_view_bg", Color.rgb(23, 24, 27))
        val stack = ActivityStackView(context).apply {
            setLaunchBound(Rect(0, 0, 1080, 1920))
            setLaunchNotTouchable(true)
            setLaunchWithoutStatusBar(false)
            setSyncLoad(false)
        }
        addView(stack, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        isClickable = true
        isFocusable = true
        contentDescription = "空任务窗口 ${index + 1}"
        setOnClickListener { onTaskSlotClicked(index) }
        setOnLongClickListener {
            releaseTask(index, animate = false)
            true
        }
        taskViews.add(stack)
        taskSlots.add(this)
    }

    private fun taskSlotLayoutParams(index: Int, mode: SidebarMode): LayoutParams = LayoutParams(
        taskItemWidthPx,
        taskItemHeightPx,
        if (mode == SidebarMode.LEFT) Gravity.START else Gravity.END,
    ).apply { topMargin = index * (taskItemHeightPx + TASK_ITEM_SPACING_PX) }

    private fun onTaskSlotClicked(index: Int) {
        val current = slots.firstOrNull { it.index == index }
        if (current != null) {
            releaseTask(index, animate = true)
            return
        }
        val candidate = readSuckedTask() ?: readFocusedTask() ?: return
        slots = TaskSlotModel.insert(
            current = slots,
            taskId = candidate.first,
            rotation = candidate.second,
            preferredIndex = index,
        )
        persistence.save(slots)
        renderTasks()
    }

    private fun renderTasks() {
        taskViews.forEachIndexed { index, stack ->
            val slot = slots.firstOrNull { it.index == index }
            if (slot == null) {
                stack.visibility = INVISIBLE
                taskSlots[index].contentDescription = "空任务窗口 ${index + 1}"
            } else {
                stack.visibility = VISIBLE
                stack.setLaunchRotation(slot.rotation)
                stack.startTask(slot.taskId)
                taskSlots[index].contentDescription = "任务 ${slot.taskId}"
            }
        }
    }

    private fun releaseTask(index: Int, animate: Boolean) {
        val slot = slots.firstOrNull { it.index == index } ?: return
        runCatching {
            val facade = Class.forName("smartisanos.api.ActivityManagerSmt")
                .getMethod("getInstance")
                .invoke(null)
            facade.javaClass.getMethod(
                "moveSmtFreeFormTaskToFullsreenStack",
                ActivityManager::class.java,
                Int::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType,
            ).invoke(facade, activityManager, slot.taskId, animate)
        }
        taskViews[index].clearContent(false)
        slots = TaskSlotModel.remove(slots, index)
        persistence.save(slots)
        renderTasks()
    }

    private fun readSuckedTask(): Pair<Int, Int>? = runCatching {
        val result = context.contentResolver.call(
            Uri.parse("content://com.android.recentspsp.provider.call"),
            "add_task_to_sidebar",
            null,
            null,
        ) ?: Bundle.EMPTY
        result.getInt("id", -1) to result.getInt("rotation", 0)
    }.getOrNull()?.takeIf { it.first > 0 }

    private fun readFocusedTask(): Pair<Int, Int>? = runCatching {
        val facade = Class.forName("smartisanos.api.ActivityManagerSmt")
            .getMethod("getInstance")
            .invoke(null)
        val info = facade.javaClass.getMethod(
            "getFocusedTaskInfoExt",
            ActivityManager::class.java,
            Int::class.javaPrimitiveType,
        ).invoke(facade, activityManager, 0) ?: return@runCatching null
        val taskId = info.javaClass.getField("id").getInt(info)
        val packageName = listOf("baseActivity", "realActivity", "topActivity")
            .firstNotNullOfOrNull { field ->
                runCatching {
                    val component = info.javaClass.getField(field).get(info)
                    component?.javaClass?.getMethod("getPackageName")?.invoke(component) as? String
                }.getOrNull()
            }
        if (taskId <= 0 || packageName == context.packageName) return@runCatching null
        @Suppress("DEPRECATION")
        taskId to context.display.rotation
    }.getOrNull()

    private fun installTouchRegion() {
        if (internalInsetsProxy != null) return
        runCatching {
            val listenerClass = Class.forName(
                "android.view.ViewTreeObserver\$OnComputeInternalInsetsListener",
            )
            val proxy = Proxy.newProxyInstance(
                listenerClass.classLoader,
                arrayOf(listenerClass),
            ) { _, method, args ->
                if (method.name == "onComputeInternalInsets") {
                    args?.firstOrNull()?.let(::setTouchableRegion)
                }
                null
            }
            viewTreeObserver.javaClass
                .getMethod("addOnComputeInternalInsetsListener", listenerClass)
                .invoke(viewTreeObserver, proxy)
            internalInsetsProxy = proxy
        }
    }

    private fun removeTouchRegion() {
        val proxy = internalInsetsProxy ?: return
        runCatching {
            val listenerClass = Class.forName(
                "android.view.ViewTreeObserver\$OnComputeInternalInsetsListener",
            )
            viewTreeObserver.javaClass
                .getMethod("removeOnComputeInternalInsetsListener", listenerClass)
                .invoke(viewTreeObserver, proxy)
        }
        internalInsetsProxy = null
    }

    private fun setTouchableRegion(info: Any) {
        runCatching {
            info.javaClass.getMethod("setTouchableInsets", Int::class.javaPrimitiveType)
                .invoke(info, 3)
            val region = info.javaClass.getField("touchableRegion").get(info) as Region
            val rootWidth = width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
            val left = if (mode == SidebarMode.LEFT) 0 else rootWidth - panelWidthPx
            region.set(left, 0, left + panelWidthPx, height)
        }
    }

    private fun View.setNamedBackground(name: String, fallbackColor: Int) {
        val identifier = resources.getIdentifier(name, "drawable", context.packageName)
        if (identifier == 0) setBackgroundColor(fallbackColor) else setBackgroundResource(identifier)
    }

    private companion object {
        const val TASK_COUNT = 3
        const val TASK_ITEM_SPACING_PX = 6
    }
}
