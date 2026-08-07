package com.smartisanos.sidebar.content

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.graphics.Color
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.atomic.AtomicInteger

internal class SidebarContentView(
    context: Context,
    private val onDismiss: () -> Unit,
) : LinearLayout(context) {
    private val repository = AndroidContentRepository(context)
    private val generation = AtomicInteger()
    private val titleView = TextView(context)
    private val itemContainer = LinearLayout(context).apply {
        orientation = VERTICAL
    }
    private val clipboard = context.getSystemService(ClipboardManager::class.java)
    private val clipboardListener = ClipboardManager.OnPrimaryClipChangedListener(::refresh)
    private val contentObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = refresh()
    }
    private var selectedKind = ContentKind.CLIPBOARD
    private var observing = false

    init {
        orientation = VERTICAL
        setBackgroundColor(Color.argb(246, 28, 30, 34))
        addView(header(), LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(
            ScrollView(context).apply { addView(itemContainer) },
            LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f),
        )
    }

    fun show(kind: ContentKind) {
        selectedKind = kind
        titleView.text = kind.title()
        visibility = VISIBLE
        start()
        refresh()
    }

    fun showShare(intent: Intent) {
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
        @Suppress("DEPRECATION")
        val stream = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
        val item = RawContentItem(
            sourceId = "share:${text.hashCode()}:${stream.hashCode()}",
            kind = ContentKind.CLIPBOARD,
            primaryText = text ?: stream?.lastPathSegment.orEmpty(),
            timestamp = System.currentTimeMillis(),
            text = text,
            contentUri = stream?.toString(),
            mimeType = intent.type,
        )
        titleView.text = "分享"
        visibility = VISIBLE
        render(ContentModel.build(ContentKind.CLIPBOARD, listOf(item)))
    }

    fun stop() {
        generation.incrementAndGet()
        if (!observing) return
        clipboard.removePrimaryClipChangedListener(clipboardListener)
        context.contentResolver.unregisterContentObserver(contentObserver)
        observing = false
    }

    private fun start() {
        if (observing) return
        clipboard.addPrimaryClipChangedListener(clipboardListener)
        context.contentResolver.registerContentObserver(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            true,
            contentObserver,
        )
        context.contentResolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            true,
            contentObserver,
        )
        context.contentResolver.registerContentObserver(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            true,
            contentObserver,
        )
        context.contentResolver.registerContentObserver(
            Uri.parse("content://com.smartisanos.sidebar.idea_pills_sync"),
            true,
            contentObserver,
        )
        observing = true
    }

    private fun refresh() {
        val request = generation.incrementAndGet()
        val kind = selectedKind
        Thread(
            {
                val items = runCatching { repository.load(kind) }.getOrDefault(emptyList())
                post {
                    if (request == generation.get() && kind == selectedKind) render(items)
                }
            },
            "SidebarContent-${kind.name}",
        ).start()
    }

    private fun render(items: List<ContentItem>) {
        itemContainer.removeAllViews()
        if (items.isEmpty()) {
            itemContainer.addView(textView("暂无内容", 16f, Color.LTGRAY))
            return
        }
        items.forEach { item -> itemContainer.addView(itemView(item)) }
    }

    private fun header(): View = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(18), dp(12), dp(12), dp(8))
        addView(titleView.apply {
            text = selectedKind.title()
            textSize = 20f
            setTextColor(Color.WHITE)
        }, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        addView(Button(context).apply {
            text = "关闭"
            setOnClickListener { onDismiss() }
        })
    }

    private fun itemView(item: ContentItem): View = LinearLayout(context).apply {
        orientation = VERTICAL
        isClickable = true
        isFocusable = true
        setPadding(dp(18), dp(13), dp(18), dp(13))
        addView(textView(item.title, 16f, Color.WHITE).apply { maxLines = 3 })
        val detail = listOf(
            item.subtitle,
            item.timestamp.takeIf { it > 0L }?.let { DateFormat.getDateTimeInstance().format(Date(it)) }.orEmpty(),
        ).filter(String::isNotBlank).joinToString(" · ")
        if (detail.isNotEmpty()) addView(textView(detail, 11f, Color.LTGRAY).apply { maxLines = 1 })
        setOnClickListener { activate(item) }
        setOnLongClickListener { view -> startItemDrag(view, item) }
    }

    private fun activate(item: ContentItem) {
        item.text?.let {
            clipboard.setPrimaryClip(ClipData.newPlainText(item.title, it))
            return
        }
        item.contentUri?.let { rawUri ->
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(rawUri)).apply {
                setDataAndType(Uri.parse(rawUri), item.mimeType ?: "*/*")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    private fun startItemDrag(view: View, item: ContentItem): Boolean {
        val uri = item.contentUri?.let(Uri::parse)
        val data = when {
            item.text != null -> ClipData.newPlainText(item.title, item.text)
            uri != null -> ClipData.newUri(context.contentResolver, item.title, uri)
            else -> return false
        }
        val flags = View.DRAG_FLAG_GLOBAL or if (uri != null) {
            View.DRAG_FLAG_GLOBAL_URI_READ
        } else {
            0
        }
        return view.startDragAndDrop(data, View.DragShadowBuilder(view), item, flags)
    }

    private fun textView(text: String, sizeSp: Float, color: Int): TextView = TextView(context).apply {
        this.text = text
        textSize = sizeSp
        setTextColor(color)
        setPadding(0, dp(3), 0, dp(3))
    }

    private fun ContentKind.title(): String = when (this) {
        ContentKind.CLIPBOARD -> "剪贴板"
        ContentKind.RECENT_PHOTO -> "最近图片"
        ContentKind.RECENT_FILE -> "最近文件"
        ContentKind.QUICK_SNIPPET -> "快捷短语"
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()
}
