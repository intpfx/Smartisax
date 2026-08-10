package com.smartisax.sidebar.preview

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.smartisanos.sidebar.toparea.music.SidebarMusicView
import kotlin.math.roundToInt

class PreviewActivity : Activity() {
    private val environment = PreviewMusicEnvironment()
    private lateinit var fixtureLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureWindow()
        setContentView(buildContent())
    }

    @Suppress("DEPRECATION")
    private fun configureWindow() {
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }

    private fun buildContent(): View {
        val screenWidth = resources.displayMetrics.widthPixels.coerceAtLeast(1)
        val playerHeight = (screenWidth * PLAYER_REFERENCE_HEIGHT / PLAYER_REFERENCE_WIDTH).roundToInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
        }
        val player = SidebarMusicView(this).apply {
            id = R.id.preview_player
            installEnvironment(environment)
        }
        root.addView(
            player,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, playerHeight),
        )
        root.addView(
            MockSidebarContextView(this),
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (screenWidth * SIDEBAR_CONTEXT_REFERENCE_HEIGHT / PLAYER_REFERENCE_WIDTH).roundToInt(),
            ),
        )
        root.addView(
            buildHarnessPanel(screenWidth, playerHeight),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f),
        )
        return root
    }

    private fun buildHarnessPanel(screenWidth: Int, playerHeight: Int): View {
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(Color.rgb(8, 8, 9))
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(28))
        }
        content.addView(label("SIDEBAR TOP MUSIC", 11f, Color.rgb(135, 126, 113)).apply {
            letterSpacing = 0.18f
        })
        content.addView(label("一步播放器 · 模拟器预览", 24f, Color.WHITE).apply {
            setPadding(0, dp(5), 0, 0)
        })
        content.addView(label("真实 Canvas View + 可控媒体夹具", 13f, Color.rgb(157, 153, 146)).apply {
            setPadding(0, dp(4), 0, dp(14))
        })

        fixtureLabel = label("播放中 · 常规歌词", 15f, Color.rgb(245, 241, 232)).apply {
            id = R.id.fixture_label
            setPadding(0, 0, 0, dp(10))
        }
        environment.onFixtureChanged = { id -> fixtureLabel.text = fixtureLabelFor(id) }
        content.addView(fixtureLabel)

        val fixtureScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
        }
        val fixtureRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        fixtureRow.addView(fixtureButton("播放中", PreviewFixtureId.PLAYING))
        fixtureRow.addView(fixtureButton("长歌词", PreviewFixtureId.LONG_LYRIC))
        fixtureRow.addView(fixtureButton("无封面", PreviewFixtureId.NO_ARTWORK))
        fixtureRow.addView(fixtureButton("无会话", PreviewFixtureId.NO_SESSION))
        fixtureScroll.addView(fixtureRow)
        content.addView(fixtureScroll)

        val metrics = "画布 ${screenWidth} × ${playerHeight}px  ·  参考 1080 × 437  ·  密度 ${"%.2f".format(resources.displayMetrics.density)}"
        content.addView(label(metrics, 12f, Color.rgb(136, 132, 126)).apply {
            setPadding(0, dp(16), 0, dp(6))
        })
        content.addView(
            label(
                "交互提示：轻触播放器进入控制模式；拖动播放器最底部进度条；控制层会在 4.2 秒后自动退回歌词沉浸模式。",
                13f,
                Color.rgb(183, 178, 169),
            ).apply {
                setLineSpacing(0f, 1.28f)
            },
        )
        content.addView(label("本应用不访问 MediaSession、Smartisan Binder、一步 Provider 或真机数据。", 12f, Color.rgb(113, 108, 101)).apply {
            setPadding(0, dp(10), 0, 0)
        })
        scroll.addView(
            content,
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        return scroll
    }

    private fun fixtureButton(label: String, id: String): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 13f
            setTextColor(Color.rgb(239, 234, 224))
            gravity = Gravity.CENTER
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            setPadding(dp(18), dp(10), dp(18), dp(10))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18).toFloat()
                setColor(Color.rgb(33, 31, 29))
                setStroke(dp(1), Color.rgb(72, 67, 61))
            }
            setOnClickListener {
                environment.selectFixture(id)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                marginEnd = dp(8)
            }
        }

    private fun fixtureLabelFor(id: String): String = when (id) {
        PreviewFixtureId.PLAYING -> "播放中 · 常规歌词"
        PreviewFixtureId.LONG_LYRIC -> "暂停 · 超长歌词边界"
        PreviewFixtureId.NO_ARTWORK -> "播放中 · 无封面回退背景"
        PreviewFixtureId.NO_SESSION -> "空状态 · 等待播放"
        else -> "未知夹具"
    }

    private fun label(text: String, sizeSp: Float, color: Int): TextView = TextView(this).apply {
        this.text = text
        textSize = sizeSp
        setTextColor(color)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    private companion object {
        const val PLAYER_REFERENCE_WIDTH = 1080f
        const val PLAYER_REFERENCE_HEIGHT = 437f
        const val SIDEBAR_CONTEXT_REFERENCE_HEIGHT = 215f
    }
}

private class MockSidebarContextView(context: android.content.Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val statusOutline = RectF()
    private var backgroundShader: Shader? = null
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(36, 255, 255, 255)
        strokeWidth = 1f
    }
    private val iconColors = intArrayOf(
        Color.rgb(234, 78, 70),
        Color.rgb(75, 120, 222),
        Color.rgb(224, 198, 158),
        Color.rgb(44, 160, 113),
        Color.rgb(177, 75, 74),
        Color.rgb(56, 126, 212),
        Color.rgb(236, 236, 233),
        Color.rgb(109, 211, 72),
    )

    init {
        contentDescription = "一步上下文预览"
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        backgroundShader = LinearGradient(
            0f,
            0f,
            0f,
            height.toFloat(),
            intArrayOf(Color.rgb(25, 26, 28), Color.rgb(37, 39, 42), Color.rgb(30, 32, 35)),
            null,
            Shader.TileMode.CLAMP,
        )
        val stripBottom = height * 0.59f
        statusOutline.set(
            width * 0.02f,
            stripBottom + height * 0.08f,
            width * 0.09f,
            height * 0.93f,
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        paint.shader = backgroundShader
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null

        val stripBottom = height * 0.59f
        canvas.drawLine(0f, stripBottom, width.toFloat(), stripBottom, linePaint)
        val step = width / iconColors.size.toFloat()
        val radius = (stripBottom * 0.26f).coerceAtMost(step * 0.28f)
        iconColors.forEachIndexed { index, color ->
            val centerX = step * (index + 0.5f)
            val centerY = stripBottom * 0.48f
            paint.color = Color.argb(92, 0, 0, 0)
            canvas.drawCircle(centerX, centerY + radius * 0.12f, radius * 1.12f, paint)
            paint.color = color
            canvas.drawCircle(centerX, centerY, radius, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = (radius * 0.08f).coerceAtLeast(1f)
            paint.color = Color.argb(118, 255, 255, 255)
            canvas.drawCircle(centerX, centerY, radius * 0.88f, paint)
            paint.style = Paint.Style.FILL
        }

        paint.color = Color.rgb(210, 212, 214)
        paint.textSize = (height * 0.12f).coerceAtLeast(12f)
        paint.isFakeBoldText = true
        canvas.drawText("11:40", width * 0.13f, height * 0.86f, paint)
        paint.isFakeBoldText = false
        paint.color = Color.rgb(176, 180, 184)
        paint.textSize *= 0.82f
        canvas.drawText("●  Wi-Fi   ▥▥   100%", width * 0.64f, height * 0.86f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.color = Color.argb(28, 255, 255, 255)
        canvas.drawRoundRect(
            statusOutline,
            height * 0.05f,
            height * 0.05f,
            paint,
        )
        paint.style = Paint.Style.FILL
    }
}
