package com.smartisanos.sidebar.toparea

import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.view.DragEvent
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import com.smartisanos.sidebar.getDimensionPixelSizeByName
import com.smartisanos.sidebar.visual.SidebarVisualLayout
import java.util.concurrent.atomic.AtomicBoolean

internal class SidebarTopAreaView(
    context: Context,
    private val onToolSelected: (TopToolKind) -> Unit,
) : FrameLayout(context) {
    private val repository = LegacyAppRepository(context.applicationContext)
    private val loading = AtomicBoolean(false)
    private val strip = FrameLayout(context).apply {
        setNamedBackground("sidebar_topview_bottom_bg", Color.TRANSPARENT)
    }
    private val scrollView = HorizontalScrollView(context).apply {
        isFillViewport = false
        isHorizontalScrollBarEnabled = false
        isVerticalScrollBarEnabled = false
        overScrollMode = View.OVER_SCROLL_ALWAYS
    }
    private val container = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.TOP
        addView(View(context), LinearLayout.LayoutParams(dp(4), ViewGroup.LayoutParams.MATCH_PARENT))
    }
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = refresh()
    }
    private var observing = false
    private var renderedEntries = emptyList<AppStripEntry>()
    private var toolState = TopToolState()
    private val toolButtons = mutableMapOf<TopToolKind, ImageView>()

    init {
        setBackgroundColor(Color.BLACK)
        scrollView.addView(
            container,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        strip.addView(
            scrollView,
            LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(45),
                Gravity.TOP,
            ).apply { topMargin = dp(8) },
        )
        addView(
            strip,
            LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                resources.getDimensionPixelSizeByName("top_drag_view_height", dp(60)),
                Gravity.TOP,
            ),
        )
    }

    fun start() {
        if (!observing) {
            context.contentResolver.registerContentObserver(
                LegacyAppRepository.APPS_URI,
                true,
                observer,
            )
            observing = true
        }
        refresh()
    }

    fun stop() {
        if (observing) context.contentResolver.unregisterContentObserver(observer)
        observing = false
    }

    fun applyVisualLayout(layout: SidebarVisualLayout) {
        val params = strip.layoutParams as LayoutParams
        if (params.height != layout.topStrip.height || params.topMargin != layout.topStrip.top) {
            params.height = layout.topStrip.height
            params.topMargin = layout.topStrip.top
            strip.layoutParams = params
        }
    }

    fun renderToolState(state: TopToolState) {
        toolState = state
        toolButtons.forEach { (kind, button) ->
            button.setImageResource(toolDrawable(kind, state))
        }
    }

    private fun refresh() {
        if (!loading.compareAndSet(false, true)) return
        Thread(
            {
                val entries = runCatching(repository::load).getOrDefault(emptyList())
                post {
                    loading.set(false)
                    render(entries)
                }
            },
            "SidebarAppStrip",
        ).start()
    }

    private fun render(entries: List<AppStripEntry>) {
        renderedEntries = entries
        container.removeAllViews()
        toolButtons.clear()
        container.addView(View(context), LinearLayout.LayoutParams(dp(4), ViewGroup.LayoutParams.MATCH_PARENT))
        addStockToolButtons()
        entries.forEachIndexed { index, entry ->
            resolveEntry(entry, index)?.let(container::addView)
        }
    }

    private fun resolveEntry(entry: AppStripEntry, targetIndex: Int): View? = runCatching {
        val userContext = if (entry.userId == 0) {
            context
        } else {
            createContextForUser(entry.userId)
        }
        val component = ComponentName(entry.packageName, entry.componentName)
        val activityInfo = userContext.packageManager.getActivityInfo(component, 0)
        val label = activityInfo.loadLabel(userContext.packageManager)
        appButton(
            icon = activityInfo.loadIcon(userContext.packageManager),
            label = label,
            onClick = {
                userContext.startActivity(
                    Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_LAUNCHER)
                        .setComponent(component)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            },
            onLongClick = { view ->
                val launchIntent = Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(component)
                view.startDragAndDrop(
                    ClipData.newIntent(label, launchIntent),
                    View.DragShadowBuilder(view),
                    entry,
                    View.DRAG_FLAG_GLOBAL,
                )
            },
            onInternalDrop = { dragged -> reorder(dragged, targetIndex) },
        )
    }.getOrNull()

    private fun reorder(dragged: AppStripEntry, targetIndex: Int) {
        val reordered = AppStripModel.move(renderedEntries, dragged, targetIndex)
        if (reordered == renderedEntries) return
        render(reordered)
        Thread(
            {
                val saved = runCatching { repository.saveOrder(reordered) }.getOrDefault(false)
                if (!saved) post(::refresh)
            },
            "SidebarAppStripOrder",
        ).start()
    }

    private fun createContextForUser(userId: Int): Context {
        val userHandleClass = Class.forName("android.os.UserHandle")
        val userHandle = userHandleClass
            .getDeclaredMethod("of", Int::class.javaPrimitiveType)
            .invoke(null, userId)
        return Context::class.java
            .getDeclaredMethod("createContextAsUser", userHandleClass, Int::class.javaPrimitiveType)
            .invoke(context, userHandle, 0) as Context
    }

    private fun addStockToolButtons() {
        toolButton(TopToolKind.PIN, "钉住应用")
        toolButton(TopToolKind.RECENT, "最近项目")
        toolButton(TopToolKind.DICTIONARY, "查词")
    }

    private fun toolButton(
        kind: TopToolKind,
        description: CharSequence,
    ) {
        val identifier = toolDrawable(kind, toolState)
        if (identifier == 0) return
        val drawable = context.getDrawable(identifier) ?: return
        val button = iconButton(
            icon = drawable,
            description = description,
            onClick = { onToolSelected(kind) },
            onLongClick = { false },
            onInternalDrop = null,
        )
        toolButtons[kind] = button
        container.addView(button)
    }

    private fun appButton(
        icon: android.graphics.drawable.Drawable,
        label: CharSequence,
        onClick: () -> Unit,
        onLongClick: (View) -> Boolean,
        onInternalDrop: ((AppStripEntry) -> Unit)?,
    ): View = iconButton(
        icon = icon,
        description = label,
        onClick = onClick,
        onLongClick = onLongClick,
        onInternalDrop = onInternalDrop,
    )

    private fun iconButton(
        icon: Drawable,
        description: CharSequence,
        onClick: () -> Unit,
        onLongClick: (View) -> Boolean,
        onInternalDrop: ((AppStripEntry) -> Unit)?,
    ): ImageView = ImageView(context).apply {
        val frame = AppStripVisualPolicy.forDensity(resources.displayMetrics.density)
        layoutParams = LinearLayout.LayoutParams(frame.slotSizePx, frame.slotSizePx)
        setPadding(
            frame.paddingLeftPx,
            frame.paddingTopPx,
            frame.paddingRightPx,
            frame.paddingBottomPx,
        )
        isClickable = true
        isFocusable = true
        contentDescription = description
        setImageDrawable(icon)
        scaleType = ImageView.ScaleType.FIT_CENTER
        setOnClickListener { onClick() }
        setOnLongClickListener { view -> onLongClick(view) }
        if (onInternalDrop != null) {
            setOnDragListener { view, event ->
                val dragged = event.localState as? AppStripEntry
                when (event.action) {
                    DragEvent.ACTION_DRAG_STARTED -> dragged != null
                    DragEvent.ACTION_DRAG_ENTERED -> {
                        view.alpha = DRAG_TARGET_ALPHA
                        true
                    }

                    DragEvent.ACTION_DRAG_EXITED -> {
                        view.alpha = 1f
                        true
                    }

                    DragEvent.ACTION_DROP -> {
                        view.alpha = 1f
                        dragged?.let(onInternalDrop)
                        dragged != null
                    }

                    DragEvent.ACTION_DRAG_ENDED -> {
                        view.alpha = 1f
                        true
                    }

                    else -> dragged != null
                }
            }
        }
    }

    private fun toolDrawable(kind: TopToolKind, state: TopToolState): Int {
        val name = when (kind) {
            TopToolKind.PIN -> if (state.pinned) "pin_btn_checked_icon" else "pin_btn_icon"
            TopToolKind.RECENT -> if (state.recentVisible) {
                "onestep_history_down"
            } else {
                "onestep_history_normal"
            }

            TopToolKind.DICTIONARY -> if (state.dictionaryVisible) {
                "onestep_dict_entry_down"
            } else {
                "onestep_dict_entry"
            }
        }
        return resources.getIdentifier(name, "drawable", context.packageName)
    }

    private fun View.setNamedBackground(name: String, fallbackColor: Int) {
        val identifier = resources.getIdentifier(name, "drawable", context.packageName)
        if (identifier == 0) setBackgroundColor(fallbackColor) else setBackgroundResource(identifier)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

    private companion object {
        const val DRAG_TARGET_ALPHA = 0.65f
    }
}
