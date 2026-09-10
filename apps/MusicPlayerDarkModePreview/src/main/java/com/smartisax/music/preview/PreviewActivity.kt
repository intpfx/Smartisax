package com.smartisax.music.preview

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import kotlin.math.abs

class PreviewActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureWindow()
        val screen = screenFromKey(intent?.getStringExtra(SCREEN_EXTRA))
        setContentView(MusicPlayerPreviewView(this, PreviewState(screen)))
    }

    @Suppress("DEPRECATION")
    private fun configureWindow() {
        window.setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
        )
        window.statusBarColor = Palette.surface
        window.navigationBarColor = Palette.surface
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }

    private companion object {
        const val SCREEN_EXTRA = "screen"
    }
}

private object Palette {
    val surface = Color.rgb(16, 17, 20)
    val elevated = Color.rgb(28, 29, 33)
    val pressed = Color.rgb(42, 43, 48)
    val divider = Color.rgb(48, 49, 55)
    val primary = Color.rgb(244, 244, 245)
    val secondary = Color.rgb(182, 183, 189)
    val tertiary = Color.rgb(139, 141, 148)
    val accent = Color.rgb(240, 92, 97)
    val accentMuted = Color.rgb(98, 44, 48)
}

private class MusicPlayerPreviewView(
    context: Context,
    initialState: PreviewState,
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val path = Path()
    private var state = initialState
    private var downX = 0f

    init {
        isClickable = true
        contentDescription = "音乐暗色预览：${state.screen.key}"
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Palette.surface)
        canvas.save()
        canvas.scale(width / REFERENCE_WIDTH, height / REFERENCE_HEIGHT)
        when (state.screen) {
            PreviewScreen.LIBRARY -> drawLibrary(canvas)
            PreviewScreen.ALBUM -> drawAlbum(canvas)
            PreviewScreen.QUEUE -> drawQueue(canvas)
            PreviewScreen.SETTINGS -> drawSettings(canvas)
            PreviewScreen.PLAYBACK -> drawPlayback(canvas)
            PreviewScreen.SEARCH -> drawSearch(canvas)
        }
        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> downX = event.x
            MotionEvent.ACTION_UP -> {
                val delta = event.x - downX
                if (abs(delta) > width * 0.12f) {
                    state = movePreview(state, if (delta < 0f) 1 else -1)
                    contentDescription = "音乐暗色预览：${state.screen.key}"
                    invalidate()
                } else {
                    performClick()
                }
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun drawLibrary(canvas: Canvas) {
        drawStatus(canvas)
        drawTitleBar(canvas, "歌曲", showSearch = true)
        fill(canvas, 0f, 232f, 1080f, 354f, Palette.elevated)
        drawText(canvas, "歌曲名", 95f, 309f, 33f, Palette.primary, bold = true)
        drawText(canvas, "添加时间", 385f, 309f, 30f, Palette.secondary)
        drawText(canvas, "艺术家", 710f, 309f, 30f, Palette.secondary)
        fill(canvas, 0f, 354f, 1080f, 468f, Palette.surface)
        drawPill(canvas, 22f, 372f, 516f, 450f, "▶  播放列表")
        drawPill(canvas, 544f, 372f, 1058f, 450f, "⤨  随机播放")
        drawSection(canvas, "A", 468f)
        val tracks = listOf(
            "爱的飞行日记" to "周杰伦 & 杨瑞代",
            "爱你没差" to "周杰伦",
            "爱情废柴" to "周杰伦",
            "暗号" to "周杰伦",
            "安静" to "周杰伦",
            "半岛铁盒" to "周杰伦",
            "白色风车" to "周杰伦",
            "爸，我回来了" to "周杰伦",
        )
        tracks.forEachIndexed { index, track -> drawSongRow(canvas, 528f + index * 154f, track.first, track.second, null) }
        drawMiniPlayer(canvas)
        drawBottomTabs(canvas, 3)
    }

    private fun drawAlbum(canvas: Canvas) {
        drawStatus(canvas)
        drawTitleBar(canvas, "哎呦，不错哦", showBack = true)
        fill(canvas, 0f, 232f, 1080f, 612f, Palette.elevated)
        fill(canvas, 30f, 266f, 354f, 576f, Color.rgb(61, 54, 53))
        drawText(canvas, "JAY", 192f, 440f, 74f, Color.rgb(222, 180, 82), bold = true, center = true)
        drawText(canvas, "哎呦，不错哦", 405f, 329f, 38f, Palette.primary, bold = true)
        drawText(canvas, "周杰伦", 405f, 382f, 29f, Palette.secondary)
        drawText(canvas, "2014 · 12 首歌曲", 405f, 431f, 26f, Palette.tertiary)
        drawText(canvas, "▣+", 408f, 544f, 42f, Palette.secondary)
        drawText(canvas, "▣▶", 560f, 544f, 42f, Palette.secondary)
        drawPill(canvas, 0f, 612f, 540f, 722f, "▶  全部播放", square = true)
        drawPill(canvas, 540f, 612f, 1080f, 722f, "⤨  随机播放", square = true)
        val tracks = listOf("阳明山", "窃爱", "算什么男人", "天涯过客", "怎么了", "一口气全念对", "我要夏天")
        tracks.forEachIndexed { index, title -> drawSongRow(canvas, 722f + index * 154f, title, "周杰伦", "%d:%02d".format(2 + index / 3, 32 + index * 3)) }
        drawMiniPlayer(canvas)
        drawBottomTabs(canvas, 2)
    }

    private fun drawQueue(canvas: Canvas) {
        drawStatus(canvas)
        drawTitleBar(canvas, "播放队列", showBack = true, showMore = true)
        fill(canvas, 0f, 232f, 1080f, 348f, Palette.elevated)
        drawText(canvas, "当前播放 · 18 首", 34f, 305f, 29f, Palette.secondary)
        drawText(canvas, "清空", 990f, 305f, 29f, Palette.accent, center = true)
        val tracks = listOf(
            Triple("不爱我就拉倒", "周杰伦 · 不爱我就拉倒", "3:05"),
            Triple("爱的飞行日记", "周杰伦 & 杨瑞代 · 跨时代", "4:14"),
            Triple("爱你没差", "周杰伦 · 十二新作", "4:40"),
            Triple("爱情废柴", "周杰伦 · 周杰伦的床边故事", "4:45"),
            Triple("暗号", "周杰伦 · 八度空间", "4:31"),
            Triple("安静", "周杰伦 · 范特西", "5:34"),
            Triple("白色风车", "周杰伦 · 依然范特西", "4:30"),
            Triple("半岛铁盒", "周杰伦 · 八度空间", "5:19"),
            Triple("爸，我回来了", "周杰伦 · 范特西", "3:55"),
            Triple("阳明山", "周杰伦 · 哎呦，不错哦", "2:32"),
            Triple("窃爱", "周杰伦 · 哎呦，不错哦", "3:24"),
            Triple("算什么男人", "周杰伦 · 哎呦，不错哦", "4:48"),
        )
        tracks.forEachIndexed { index, track ->
            val top = 348f + index * 158f
            if (index == 0) fill(canvas, 0f, top, 1080f, top + 158f, Color.rgb(31, 27, 30))
            drawText(canvas, "${index + 1}", 42f, top + 92f, 27f, if (index == 0) Palette.accent else Palette.tertiary)
            drawText(canvas, track.first, 104f, top + 65f, 36f, if (index == 0) Palette.accent else Palette.primary, bold = index == 0)
            drawText(canvas, track.second, 104f, top + 114f, 27f, Palette.secondary)
            drawText(canvas, track.third, 930f, top + 88f, 28f, Palette.secondary, center = true)
            drawText(canvas, "≡", 1035f, top + 92f, 36f, Palette.tertiary, center = true)
            divider(canvas, top + 157f)
        }
    }

    private fun drawSettings(canvas: Canvas) {
        drawStatus(canvas)
        drawTitleBar(canvas, "设置", showBack = true)
        roundRect(canvas, 34f, 282f, 1046f, 582f, 18f, Palette.elevated)
        drawText(canvas, "打碟", 80f, 376f, 34f, Palette.primary)
        drawSwitch(canvas, 882f, 327f, true)
        divider(canvas, 432f, 60f, 1020f)
        drawText(canvas, "隐藏唱机中轴", 80f, 526f, 34f, Palette.primary)
        drawSwitch(canvas, 882f, 477f, false)
        drawSettingsCard(canvas, 34f, 636f, "唱盘爆豆音", true)
        drawText(
            canvas,
            "播放时会模仿真实唱片磨损，产生类似雨点的“爆豆音”杂声",
            54f,
            840f,
            26f,
            Palette.secondary,
        )
        drawText(canvas, "预览夹具 · 不会修改真机设置", 54f, 914f, 23f, Palette.tertiary)
    }

    private fun drawPlayback(canvas: Canvas) {
        drawStatus(canvas)
        drawTitleBar(canvas, "不爱我就拉倒", "周杰伦", showBack = true, showMore = true)
        drawText(canvas, "1:44", 30f, 326f, 25f, Palette.secondary)
        drawText(canvas, "−2:21", 1045f, 326f, 25f, Palette.secondary, center = true)
        fill(canvas, 128f, 292f, 944f, 302f, Palette.divider)
        fill(canvas, 128f, 292f, 452f, 302f, Palette.accent)
        circle(canvas, 452f, 297f, 17f, Palette.primary)
        circle(canvas, 540f, 958f, 410f, Color.rgb(6, 6, 7))
        strokeCircle(canvas, 540f, 958f, 403f, Color.rgb(70, 71, 76), 14f)
        repeat(7) { index -> strokeCircle(canvas, 540f, 958f, 100f + index * 43f, Color.argb(32, 255, 255, 255), 2f) }
        circle(canvas, 540f, 958f, 198f, Color.rgb(43, 45, 50))
        drawText(canvas, "JAY", 540f, 976f, 52f, Palette.secondary, bold = true, center = true)
        strokeLine(canvas, 947f, 570f, 947f, 1290f, Palette.secondary, 13f)
        circle(canvas, 947f, 586f, 56f, Color.rgb(102, 103, 108))
        drawText(canvas, "•••", 91f, 641f, 34f, Palette.secondary, center = true)
        drawTransport(canvas, 1595f)
        drawText(canvas, "⇄", 145f, 1865f, 42f, Palette.secondary, center = true)
        drawText(canvas, "↻", 935f, 1865f, 46f, Palette.secondary, center = true)
        drawText(canvas, "向左或向右滑动切换预览页面", 540f, 2220f, 23f, Palette.tertiary, center = true)
    }

    private fun drawSearch(canvas: Canvas) {
        drawStatus(canvas)
        roundRect(canvas, 18f, 134f, 958f, 220f, 43f, Palette.elevated)
        strokeCircle(canvas, 58f, 176f, 18f, Palette.tertiary, 5f)
        strokeLine(canvas, 71f, 189f, 83f, 201f, Palette.tertiary, 5f)
        drawText(canvas, "Jay", 102f, 192f, 34f, Palette.primary)
        drawText(canvas, "×", 918f, 194f, 42f, Palette.secondary, center = true)
        drawText(canvas, "取消", 1020f, 190f, 28f, Palette.secondary, center = true)
        val tabs = listOf("全部", "歌曲", "专辑", "艺术家")
        tabs.forEachIndexed { index, label ->
            val left = index * 270f
            fill(canvas, left, 244f, left + 270f, 336f, if (index == 0) Palette.pressed else Palette.elevated)
            drawText(canvas, label, left + 135f, 304f, 30f, if (index == 0) Palette.primary else Palette.secondary, bold = index == 0, center = true)
        }
        drawSection(canvas, "建议结果", 336f)
        drawSearchResult(canvas, 404f, "Jay", "周杰伦", true)
        drawSection(canvas, "专辑", 550f)
        drawSearchResult(canvas, 618f, "Jay", "周杰伦", false)
        drawMiniPlayer(canvas)
        drawBottomTabs(canvas, 4)
    }

    private fun drawStatus(canvas: Canvas) {
        fill(canvas, 0f, 0f, 1080f, 112f, Palette.surface)
        strokeCircle(canvas, 54f, 56f, 22f, Palette.tertiary, 4f)
        drawText(canvas, "19:42", 122f, 72f, 34f, Palette.primary, bold = true)
        drawText(canvas, "Wi-Fi   ▮▮   100%", 1040f, 71f, 24f, Palette.secondary, right = true)
        divider(canvas, 111f)
    }

    private fun drawTitleBar(
        canvas: Canvas,
        title: String,
        subtitle: String? = null,
        showBack: Boolean = false,
        showSearch: Boolean = false,
        showMore: Boolean = false,
    ) {
        fill(canvas, 0f, 112f, 1080f, 232f, Palette.elevated)
        if (showBack) {
            strokeLine(canvas, 68f, 157f, 42f, 172f, Palette.secondary, 6f)
            strokeLine(canvas, 42f, 172f, 68f, 187f, Palette.secondary, 6f)
        }
        if (subtitle == null) {
            drawText(canvas, title, 540f, 188f, 40f, Palette.primary, bold = true, center = true)
        } else {
            drawText(canvas, title, 540f, 165f, 34f, Palette.primary, bold = true, center = true)
            drawText(canvas, subtitle, 540f, 205f, 24f, Palette.secondary, center = true)
        }
        if (showSearch) {
            strokeCircle(canvas, 1012f, 167f, 22f, Palette.secondary, 6f)
            strokeLine(canvas, 1027f, 184f, 1043f, 200f, Palette.secondary, 6f)
        }
        if (showMore) drawText(canvas, "≡", 1017f, 190f, 43f, Palette.secondary, bold = true, center = true)
        divider(canvas, 231f)
    }

    private fun drawSongRow(canvas: Canvas, top: Float, title: String, artist: String, duration: String?) {
        if (top >= MINI_PLAYER_TOP) return
        drawText(canvas, title, 40f, top + 65f, 35f, Palette.primary)
        drawText(canvas, artist, 40f, top + 113f, 27f, Palette.secondary)
        duration?.let { drawText(canvas, it, 945f, top + 87f, 28f, Palette.secondary, bold = true, center = true) }
        drawText(canvas, "•••", 1030f, top + 82f, 29f, Palette.tertiary, center = true)
        divider(canvas, top + 153f)
    }

    private fun drawSection(canvas: Canvas, title: String, top: Float) {
        fill(canvas, 0f, top, 1080f, top + 60f, Palette.elevated)
        drawText(canvas, title, 25f, top + 43f, 28f, Palette.secondary)
        divider(canvas, top + 59f)
    }

    private fun drawPill(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, label: String, square: Boolean = false) {
        roundRect(canvas, left + 14f, top + 8f, right - 14f, bottom - 8f, if (square) 0f else 18f, Palette.elevated)
        strokeRoundRect(canvas, left + 14f, top + 8f, right - 14f, bottom - 8f, if (square) 0f else 18f, Palette.divider, 2f)
        drawText(canvas, label, (left + right) / 2f, (top + bottom) / 2f + 13f, 29f, Palette.primary, bold = true, center = true)
    }

    private fun drawSettingsCard(
        canvas: Canvas,
        left: Float,
        top: Float,
        title: String,
        enabled: Boolean,
    ) {
        roundRect(canvas, left, top, 1046f, top + 150f, 18f, Palette.elevated)
        drawText(canvas, title, 80f, top + 94f, 34f, Palette.primary)
        drawSwitch(canvas, 882f, top + 45f, enabled)
    }

    private fun drawSwitch(canvas: Canvas, left: Float, top: Float, enabled: Boolean) {
        val track = if (enabled) Palette.accentMuted else Palette.pressed
        roundRect(canvas, left, top, left + 134f, top + 64f, 32f, track)
        circle(canvas, if (enabled) left + 100f else left + 34f, top + 32f, 25f, if (enabled) Palette.accent else Palette.secondary)
    }

    private fun drawTransport(canvas: Canvas, centerY: Float) {
        val centers = listOf(160f, 350f, 540f, 730f, 920f)
        centers.forEachIndexed { index, x ->
            circle(canvas, x, centerY, if (index == 2) 62f else 48f, Palette.elevated)
            strokeCircle(canvas, x, centerY, if (index == 2) 62f else 48f, Palette.divider, 2f)
        }
        drawText(canvas, "♡", centers[0], centerY + 17f, 42f, Palette.primary, center = true)
        drawText(canvas, "◀", centers[1], centerY + 14f, 37f, Palette.primary, center = true)
        drawTriangle(canvas, centers[2] - 14f, centerY - 24f, Palette.primary)
        drawText(canvas, "▶", centers[3], centerY + 14f, 37f, Palette.primary, center = true)
        drawText(canvas, "≡", centers[4], centerY + 14f, 38f, Palette.primary, center = true)
    }

    private fun drawMiniPlayer(canvas: Canvas) {
        fill(canvas, 0f, MINI_PLAYER_TOP, 1080f, BOTTOM_TABS_TOP, Color.rgb(18, 19, 22))
        fill(canvas, 28f, MINI_PLAYER_TOP + 20f, 144f, BOTTOM_TABS_TOP - 20f, Color.rgb(61, 54, 53))
        drawText(canvas, "J", 86f, MINI_PLAYER_TOP + 98f, 46f, Color.rgb(222, 180, 82), bold = true, center = true)
        drawText(canvas, "不爱我就拉倒", 178f, MINI_PLAYER_TOP + 71f, 34f, Palette.primary)
        drawText(canvas, "周杰伦", 178f, MINI_PLAYER_TOP + 116f, 26f, Palette.secondary)
        drawText(canvas, "♡", 631f, MINI_PLAYER_TOP + 91f, 41f, Palette.primary, center = true)
        drawText(canvas, "◀", 759f, MINI_PLAYER_TOP + 90f, 34f, Palette.primary, center = true)
        drawText(canvas, "▶", 883f, MINI_PLAYER_TOP + 90f, 34f, Palette.primary, center = true)
        drawText(canvas, "▶", 1007f, MINI_PLAYER_TOP + 90f, 34f, Palette.primary, center = true)
        divider(canvas, BOTTOM_TABS_TOP - 1f)
    }

    private fun drawBottomTabs(canvas: Canvas, selected: Int) {
        fill(canvas, 0f, BOTTOM_TABS_TOP, 1080f, REFERENCE_HEIGHT, Palette.elevated)
        val labels = listOf("播放列表", "艺术家", "专辑", "歌曲", "更多")
        labels.forEachIndexed { index, label ->
            val x = 108f + index * 216f
            val color = if (index == selected) Palette.accent else Palette.tertiary
            drawText(canvas, if (index == selected) "●" else "○", x, BOTTOM_TABS_TOP + 72f, 34f, color, center = true)
            drawText(canvas, label, x, BOTTOM_TABS_TOP + 137f, 25f, color, bold = index == selected, center = true)
        }
    }

    private fun drawSearchResult(canvas: Canvas, top: Float, title: String, subtitle: String, selected: Boolean) {
        fill(canvas, 24f, top + 10f, 114f, top + 100f, Color.rgb(61, 54, 53))
        drawText(canvas, "J", 69f, top + 72f, 36f, Color.rgb(222, 180, 82), bold = true, center = true)
        drawText(canvas, title, 145f, top + 55f, 36f, if (selected) Palette.accent else Palette.primary, bold = selected)
        drawText(canvas, subtitle, 145f, top + 101f, 27f, Palette.secondary)
        divider(canvas, top + 145f)
    }

    private fun drawText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        size: Float,
        color: Int,
        bold: Boolean = false,
        center: Boolean = false,
        right: Boolean = false,
    ) {
        paint.style = Paint.Style.FILL
        paint.color = color
        paint.textSize = size
        paint.typeface = Typeface.create("sans", if (bold) Typeface.BOLD else Typeface.NORMAL)
        paint.textAlign = when {
            right -> Paint.Align.RIGHT
            center -> Paint.Align.CENTER
            else -> Paint.Align.LEFT
        }
        canvas.drawText(text, x, y, paint)
    }

    private fun fill(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = color
        canvas.drawRect(left, top, right, bottom, paint)
    }

    private fun roundRect(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, radius: Float, color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = color
        canvas.drawRoundRect(RectF(left, top, right, bottom), radius, radius, paint)
    }

    private fun strokeRoundRect(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, radius: Float, color: Int, width: Float) {
        strokePaint.color = color
        strokePaint.strokeWidth = width
        canvas.drawRoundRect(RectF(left, top, right, bottom), radius, radius, strokePaint)
    }

    private fun circle(canvas: Canvas, x: Float, y: Float, radius: Float, color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = color
        canvas.drawCircle(x, y, radius, paint)
    }

    private fun strokeCircle(canvas: Canvas, x: Float, y: Float, radius: Float, color: Int, width: Float) {
        strokePaint.color = color
        strokePaint.strokeWidth = width
        canvas.drawCircle(x, y, radius, strokePaint)
    }

    private fun strokeLine(canvas: Canvas, startX: Float, startY: Float, endX: Float, endY: Float, color: Int, width: Float) {
        strokePaint.color = color
        strokePaint.strokeWidth = width
        canvas.drawLine(startX, startY, endX, endY, strokePaint)
    }

    private fun divider(canvas: Canvas, y: Float, left: Float = 0f, right: Float = 1080f) {
        fill(canvas, left, y, right, y + 2f, Palette.divider)
    }

    private fun drawTriangle(canvas: Canvas, left: Float, top: Float, color: Int) {
        path.reset()
        path.moveTo(left, top)
        path.lineTo(left, top + 48f)
        path.lineTo(left + 42f, top + 24f)
        path.close()
        paint.style = Paint.Style.FILL
        paint.color = color
        canvas.drawPath(path, paint)
    }

    private companion object {
        const val REFERENCE_WIDTH = 1080f
        const val REFERENCE_HEIGHT = 2340f
        const val MINI_PLAYER_TOP = 1970f
        const val BOTTOM_TABS_TOP = 2135f
    }
}
