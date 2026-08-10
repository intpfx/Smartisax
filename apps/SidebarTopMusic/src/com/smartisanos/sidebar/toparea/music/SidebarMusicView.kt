package com.smartisanos.sidebar.toparea.music

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.text.TextPaint
import android.text.TextUtils
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import com.smartisanos.sidebar.toparea.music.core.IntRect
import com.smartisanos.sidebar.toparea.music.core.MusicEvent
import com.smartisanos.sidebar.toparea.music.core.MusicInteractionEvent
import com.smartisanos.sidebar.toparea.music.core.MusicInteractionState
import com.smartisanos.sidebar.toparea.music.core.MusicLayout
import com.smartisanos.sidebar.toparea.music.core.MusicPresentationMode
import com.smartisanos.sidebar.toparea.music.core.MusicSessionSnapshot
import com.smartisanos.sidebar.toparea.music.core.MusicUiState
import com.smartisanos.sidebar.toparea.music.core.TimedLyricLine
import com.smartisanos.sidebar.toparea.music.core.blurArgb
import com.smartisanos.sidebar.toparea.music.core.fitSingleLineTextSizePx
import com.smartisanos.sidebar.toparea.music.core.lyricProgressFraction
import com.smartisanos.sidebar.toparea.music.core.planMusicLayout
import com.smartisanos.sidebar.toparea.music.core.progressFraction
import com.smartisanos.sidebar.toparea.music.core.projectPosition
import com.smartisanos.sidebar.toparea.music.core.reduceMusicInteraction
import com.smartisanos.sidebar.toparea.music.core.reduceMusicState
import com.smartisanos.sidebar.toparea.music.core.seekPositionMs
import com.smartisanos.sidebar.toparea.music.core.selectLyricLine
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class SidebarMusicView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val density = resources.displayMetrics.density
    private val scaledDensity = density * resources.configuration.fontScale
    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val glyphFacePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val glyphShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(118, 0, 0, 0)
        style = Paint.Style.FILL
    }
    private val glyphHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(118, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = max(1f, density * 0.45f)
    }
    private val glyphPath = Path()
    private var state = MusicUiState()
    private var interaction = MusicInteractionState()
    private var layout: MusicLayout? = null
    private var environment: SidebarMusicEnvironment = DeviceSidebarMusicEnvironment
    private var runtime: SidebarMusicRuntime? = null
    private var lrcRepository: SidebarLyricsRepository? = null
    private var artwork: Bitmap? = null
    private var runtimeStarted = false
    private var trackingProgress = false

    private val tick = object : Runnable {
        override fun run() {
            if (!shouldRun() || state.snapshot?.isPlaying != true) return
            dispatch(MusicEvent.ClockTick(environment.elapsedRealtimeMs()))
            mainHandler.postDelayed(this, TICK_INTERVAL_MS)
        }
    }

    private val hideControls = Runnable {
        dispatchInteraction(MusicInteractionEvent.Timeout(environment.elapsedRealtimeMs()))
    }

    init {
        setWillNotDraw(false)
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        isClickable = true
        isFocusable = false
        contentDescription = "一步音乐播放器"
    }

    fun installEnvironment(environment: SidebarMusicEnvironment) {
        check(!isAttachedToWindow && runtime == null) {
            "SidebarMusicEnvironment must be installed before the view is attached"
        }
        this.environment = environment
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        dispatch(MusicEvent.Attached)
        dispatch(MusicEvent.VisibilityChanged(visibility == VISIBLE && windowVisibility == VISIBLE))
        if (runtime == null) {
            lrcRepository = environment.createLyricsRepository(context, mainHandler)
            runtime = environment.createRuntime(
                context,
                mainHandler,
                object : SidebarMusicSessionCallback {
                    override fun onSessionChanged(snapshot: MusicSessionSnapshot?, artwork: Bitmap?) {
                        this@SidebarMusicView.onSessionChanged(snapshot, artwork)
                    }
                },
            )
        }
        updateRuntime()
    }

    override fun onDetachedFromWindow() {
        mainHandler.removeCallbacks(tick)
        mainHandler.removeCallbacks(hideControls)
        runtime?.close()
        runtime = null
        runtimeStarted = false
        lrcRepository?.close()
        lrcRepository = null
        artwork?.recycle()
        artwork = null
        interaction = MusicInteractionState()
        trackingProgress = false
        dispatch(MusicEvent.Detached)
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        dispatch(MusicEvent.VisibilityChanged(visibility == VISIBLE))
        updateRuntime()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (changedView === this) {
            dispatch(MusicEvent.VisibilityChanged(visibility == VISIBLE && windowVisibility == VISIBLE))
            updateRuntime()
        }
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        if (width > 0 && height > 0) {
            layout = planMusicLayout(width, height, density)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val currentLayout = layout ?: return
        val save = canvas.save()
        canvas.clipRect(
            currentLayout.bounds.left,
            currentLayout.bounds.top,
            currentLayout.bounds.right,
            currentLayout.bounds.bottom,
        )
        drawBackground(canvas, currentLayout)
        val controlsVisible = interaction.mode == MusicPresentationMode.CONTROLS
        if (controlsVisible) drawControlScrim(canvas, currentLayout)
        drawLyrics(canvas, currentLayout, controlsVisible)
        if (controlsVisible) {
            drawControlMode(canvas, currentLayout)
        } else {
            drawImmersiveMetadata(canvas, currentLayout)
        }
        drawProgress(canvas, currentLayout)
        canvas.restoreToCount(save)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val currentLayout = layout ?: return false
        val snapshot = state.snapshot
        val canScrub = snapshot?.capabilities?.canSeek == true && snapshot.durationMs > 0L
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (canScrub && currentLayout.progressTouchBounds.contains(event.x, event.y)) {
                    trackingProgress = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                    dispatchInteraction(MusicInteractionEvent.ScrubStarted(scrubFraction(event.x)))
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (trackingProgress) {
                    dispatchInteraction(MusicInteractionEvent.ScrubMoved(scrubFraction(event.x)))
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (trackingProgress) {
                    val fraction = scrubFraction(event.x)
                    dispatchInteraction(MusicInteractionEvent.ScrubMoved(fraction))
                    runtime?.seekTo(seekPositionMs(fraction, snapshot?.durationMs ?: 0L))
                    trackingProgress = false
                    parent?.requestDisallowInterceptTouchEvent(false)
                    dispatchInteraction(MusicInteractionEvent.ScrubFinished)
                    performClick()
                    return true
                }

                if (interaction.mode == MusicPresentationMode.CONTROLS) {
                    val capabilities = snapshot?.capabilities
                    val handled = when {
                        currentLayout.previousControl.contains(event.x, event.y) -> {
                            if (capabilities?.canPrevious == true) runtime?.previous()
                            true
                        }
                        currentLayout.playPauseControl.contains(event.x, event.y) -> {
                            if (capabilities?.canPlayPause == true) runtime?.playPause()
                            true
                        }
                        currentLayout.nextControl.contains(event.x, event.y) -> {
                            if (capabilities?.canNext == true) runtime?.next()
                            true
                        }
                        else -> false
                    }
                    if (handled) {
                            dispatchInteraction(MusicInteractionEvent.ControlUsed(environment.elapsedRealtimeMs()))
                    } else {
                        dispatchInteraction(MusicInteractionEvent.SurfaceTapped(environment.elapsedRealtimeMs()))
                    }
                } else {
                    dispatchInteraction(MusicInteractionEvent.SurfaceTapped(environment.elapsedRealtimeMs()))
                }
                performClick()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                if (trackingProgress) {
                    trackingProgress = false
                    parent?.requestDisallowInterceptTouchEvent(false)
                    dispatchInteraction(MusicInteractionEvent.ScrubFinished)
                }
                return false
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun onSessionChanged(snapshot: MusicSessionSnapshot?, newArtwork: Bitmap?) {
        val oldTrack = state.snapshot?.let { it.packageName + '\u0000' + it.title + '\u0000' + it.artist }
        dispatch(MusicEvent.SessionChanged(snapshot))
        artwork?.recycle()
        artwork = newArtwork?.let { bitmap -> buildBlurredArtwork(bitmap) }
        val newTrack = snapshot?.let { it.packageName + '\u0000' + it.title + '\u0000' + it.artist }
        if (snapshot != null && oldTrack != newTrack) {
            lrcRepository?.load(
                snapshot,
                object : SidebarLyricsCallback {
                    override fun onLyricsLoaded(
                        trackId: String,
                        lyrics: List<TimedLyricLine>,
                    ) {
                        dispatch(MusicEvent.LyricsChanged(trackId, lyrics))
                    }
                },
            )
        } else if (snapshot == null) {
            lrcRepository?.cancel()
        }
        scheduleTick()
    }

    private fun updateRuntime() {
        val run = shouldRun()
        if (run && !runtimeStarted) {
            runtimeStarted = true
            runtime?.start()
        } else if (!run && runtimeStarted) {
            runtimeStarted = false
            mainHandler.removeCallbacks(tick)
            mainHandler.removeCallbacks(hideControls)
            lrcRepository?.cancel()
            runtime?.stop()
            interaction = reduceMusicInteraction(interaction, MusicInteractionEvent.Reset)
            trackingProgress = false
        }
        scheduleTick()
        scheduleControlTimeout()
    }

    private fun shouldRun(): Boolean =
        state.attached && state.visible && isShown && windowVisibility == VISIBLE

    private fun scheduleTick() {
        mainHandler.removeCallbacks(tick)
        if (shouldRun() && state.snapshot?.isPlaying == true) {
            mainHandler.postDelayed(tick, TICK_INTERVAL_MS)
        }
    }

    private fun scheduleControlTimeout() {
        mainHandler.removeCallbacks(hideControls)
        val deadline = interaction.controlsHideAtElapsedRealtimeMs ?: return
        if (!shouldRun() || interaction.mode != MusicPresentationMode.CONTROLS || interaction.scrubFraction != null) return
        val delay = max(0L, deadline - environment.elapsedRealtimeMs())
        mainHandler.postDelayed(hideControls, delay)
    }

    private fun dispatch(event: MusicEvent) {
        state = reduceMusicState(state, event)
        invalidate()
    }

    private fun dispatchInteraction(event: MusicInteractionEvent) {
        interaction = reduceMusicInteraction(interaction, event)
        scheduleControlTimeout()
        invalidate()
    }

    private fun scrubFraction(x: Float): Float =
        if (width <= 0) 0f else (x / width.toFloat()).coerceIn(0f, 1f)

    private fun drawBackground(canvas: Canvas, currentLayout: MusicLayout) {
        val bounds = RectF(
            currentLayout.bounds.left.toFloat(),
            currentLayout.bounds.top.toFloat(),
            currentLayout.bounds.right.toFloat(),
            currentLayout.bounds.bottom.toFloat(),
        )
        val currentArtwork = artwork
        if (currentArtwork != null && !currentArtwork.isRecycled) {
            backgroundPaint.shader = null
            backgroundPaint.alpha = 238
            backgroundPaint.isFilterBitmap = true
            canvas.drawBitmap(currentArtwork, null, bounds, backgroundPaint)
            backgroundPaint.alpha = 255
        } else {
            backgroundPaint.shader = LinearGradient(
                0f,
                0f,
                width.toFloat(),
                height.toFloat(),
                intArrayOf(Color.rgb(4, 5, 5), Color.rgb(39, 26, 16), Color.rgb(10, 8, 7)),
                floatArrayOf(0f, 0.68f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(bounds, backgroundPaint)
            backgroundPaint.shader = null
        }

        overlayPaint.style = Paint.Style.FILL
        overlayPaint.shader = RadialGradient(
            width * 0.79f,
            height * 0.17f,
            width * 0.58f,
            intArrayOf(Color.argb(92, 191, 127, 61), Color.argb(24, 118, 43, 28), Color.TRANSPARENT),
            floatArrayOf(0f, 0.54f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(bounds, overlayPaint)

        overlayPaint.shader = LinearGradient(
            0f,
            0f,
            width.toFloat(),
            height.toFloat(),
            intArrayOf(Color.argb(220, 0, 0, 0), Color.argb(66, 0, 0, 0), Color.argb(148, 0, 0, 0)),
            floatArrayOf(0f, 0.57f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(bounds, overlayPaint)
        overlayPaint.shader = null

        drawPunchHoleGuard(canvas, currentLayout)
    }

    private fun drawPunchHoleGuard(canvas: Canvas, currentLayout: MusicLayout) {
        val centerX = currentLayout.punchCoreCenterX.toFloat()
        val centerY = currentLayout.punchCoreCenterY.toFloat()
        val coreRadius = currentLayout.punchCoreRadius.toFloat()
        val fadeRadius = currentLayout.punchFadeRadius.toFloat()
        overlayPaint.style = Paint.Style.FILL
        overlayPaint.shader = RadialGradient(
            centerX,
            centerY,
            fadeRadius,
            intArrayOf(Color.BLACK, Color.BLACK, Color.argb(224, 0, 0, 0), Color.argb(82, 0, 0, 0), Color.TRANSPARENT),
            floatArrayOf(0f, coreRadius / fadeRadius, 0.64f, 0.82f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(centerX, centerY, fadeRadius, overlayPaint)
        overlayPaint.shader = null

        overlayPaint.style = Paint.Style.STROKE
        overlayPaint.strokeWidth = max(1f, density * 0.35f)
        overlayPaint.color = Color.argb(12, 255, 246, 230)
        listOf(0.66f, 0.82f, 0.98f).forEach { scale ->
            canvas.drawCircle(centerX, centerY, coreRadius * scale, overlayPaint)
        }
        overlayPaint.style = Paint.Style.FILL
    }

    private fun drawControlScrim(canvas: Canvas, currentLayout: MusicLayout) {
        overlayPaint.shader = LinearGradient(
            0f,
            0f,
            0f,
            currentLayout.bounds.bottom.toFloat(),
            intArrayOf(Color.argb(22, 0, 0, 0), Color.argb(72, 0, 0, 0), Color.argb(172, 0, 0, 0)),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(
            currentLayout.bounds.left.toFloat(),
            currentLayout.bounds.top.toFloat(),
            currentLayout.bounds.right.toFloat(),
            currentLayout.bounds.bottom.toFloat(),
            overlayPaint,
        )
        overlayPaint.shader = null
    }

    private fun drawLyrics(canvas: Canvas, currentLayout: MusicLayout, controlsVisible: Boolean) {
        val snapshot = state.snapshot
        val now = currentElapsedRealtime()
        val position = displayedPosition(now)
        val index = selectLyricLine(state.lyrics, position)
        val current = index?.let { state.lyrics.getOrNull(it)?.text }
            ?: snapshot?.title
            ?: "尚未播放"
        val previous = index?.let { state.lyrics.getOrNull(it - 1)?.text }.orEmpty()
        val next = index?.let { state.lyrics.getOrNull(it + 1)?.text }.orEmpty()
        val highlightFraction = if (index == null) {
            progressFraction(snapshot, now, interaction.scrubFraction)
        } else {
            lyricProgressFraction(state.lyrics, index, position, snapshot?.durationMs ?: 0L)
        }

        textPaint.maskFilter = if (controlsVisible) {
            BlurMaskFilter(7f * density, BlurMaskFilter.Blur.NORMAL)
        } else {
            null
        }
        textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        textPaint.textSize = 18f * scaledDensity
        textPaint.color = Color.argb(if (controlsVisible) 34 else 78, 255, 255, 255)
        drawEllipsized(
            canvas,
            previous,
            currentLayout.previousLyricX.toFloat(),
            currentLayout.previousLyricBaseline.toFloat(),
            currentLayout.previousLyricMaxWidth.toFloat(),
        )

        textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        val maxWidth = currentLayout.currentLyricMaxWidth.toFloat()
        val maximumTextSize = 42f * scaledDensity
        textPaint.textSize = maximumTextSize
        textPaint.textSize = fitSingleLineTextSizePx(
            measuredWidthAtMaxPx = textPaint.measureText(current),
            maxTextSizePx = maximumTextSize,
            minTextSizePx = 30f * scaledDensity,
            availableWidthPx = maxWidth,
        )
        val ellipsizedCurrent = ellipsized(current, maxWidth)
        textPaint.color = Color.argb(if (controlsVisible) 58 else 116, 247, 244, 236)
        canvas.drawText(
            ellipsizedCurrent,
            0,
            ellipsizedCurrent.length,
            currentLayout.currentLyricX.toFloat(),
            currentLayout.currentLyricFirstBaseline.toFloat(),
            textPaint,
        )
        if (!controlsVisible && ellipsizedCurrent.isNotEmpty()) {
            val textWidth = textPaint.measureText(ellipsizedCurrent, 0, ellipsizedCurrent.length)
            val clipRight = currentLayout.currentLyricX + textWidth * highlightFraction
            val save = canvas.save()
            canvas.clipRect(
                currentLayout.currentLyricX.toFloat(),
                currentLayout.currentLyricFirstBaseline - textPaint.textSize * 1.15f,
                clipRight,
                currentLayout.currentLyricFirstBaseline + textPaint.textSize * 0.25f,
            )
            textPaint.color = Color.rgb(255, 253, 247)
            canvas.drawText(
                ellipsizedCurrent,
                0,
                ellipsizedCurrent.length,
                currentLayout.currentLyricX.toFloat(),
                currentLayout.currentLyricFirstBaseline.toFloat(),
                textPaint,
            )
            canvas.restoreToCount(save)
        }

        if (next.isNotEmpty()) {
            textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textPaint.textSize = 18f * scaledDensity
            textPaint.color = Color.argb(if (controlsVisible) 28 else 76, 255, 255, 255)
            drawEllipsized(
                canvas,
                next,
                currentLayout.nextLyricX.toFloat(),
                currentLayout.nextLyricBaseline.toFloat(),
                currentLayout.nextLyricMaxWidth.toFloat(),
            )
        }
        textPaint.maskFilter = null
    }

    private fun drawImmersiveMetadata(canvas: Canvas, currentLayout: MusicLayout) {
        val metadata = compactMetadata(state.snapshot)
        val lineStart = currentLayout.immersiveMetadataX.toFloat()
        val baseline = currentLayout.immersiveMetadataBaseline.toFloat()
        overlayPaint.shader = null
        overlayPaint.style = Paint.Style.STROKE
        overlayPaint.strokeWidth = max(1f, density * 0.45f)
        overlayPaint.color = Color.argb(94, 245, 241, 232)
        canvas.drawLine(lineStart, baseline - 5f * density, lineStart + 28f * density, baseline - 5f * density, overlayPaint)
        overlayPaint.style = Paint.Style.FILL

        textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        textPaint.textSize = 12f * scaledDensity
        textPaint.color = Color.argb(112, 245, 241, 232)
        drawEllipsized(
            canvas,
            metadata,
            lineStart + 40f * density,
            baseline,
            currentLayout.immersiveMetadataMaxWidth.toFloat() - 40f * density,
        )
    }

    private fun drawControlMode(canvas: Canvas, currentLayout: MusicLayout) {
        val snapshot = state.snapshot
        val title = snapshot?.title?.takeIf { it.isNotBlank() } ?: "等待播放"
        val artistAlbum = listOf(snapshot?.artist.orEmpty(), snapshot?.album.orEmpty())
            .filter { value -> value.isNotBlank() }
            .joinToString(" · ")

        textPaint.textAlign = Paint.Align.LEFT
        textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        textPaint.textSize = 17f * scaledDensity
        textPaint.color = Color.rgb(255, 253, 248)
        drawEllipsized(
            canvas,
            title,
            currentLayout.controlMetadataX.toFloat(),
            currentLayout.controlTitleBaseline.toFloat(),
            currentLayout.controlMetadataMaxWidth.toFloat(),
        )

        textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        textPaint.textSize = 11f * scaledDensity
        textPaint.color = Color.argb(128, 245, 241, 232)
        drawEllipsized(
            canvas,
            artistAlbum,
            currentLayout.controlMetadataX.toFloat(),
            currentLayout.controlArtistBaseline.toFloat(),
            currentLayout.controlMetadataMaxWidth.toFloat(),
        )

        textPaint.textAlign = Paint.Align.RIGHT
        textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        textPaint.textSize = 11f * scaledDensity
        textPaint.color = Color.argb(108, 245, 241, 232)
        canvas.drawText(
            "${formatTime(displayedPosition(currentElapsedRealtime()))} / ${formatTime(snapshot?.durationMs ?: 0L)}",
            currentLayout.controlTimeRight.toFloat(),
            currentLayout.controlTimeBaseline.toFloat(),
            textPaint,
        )
        textPaint.textAlign = Paint.Align.LEFT

        drawPrevious(canvas, currentLayout.previousControl, snapshot?.capabilities?.canPrevious == true)
        drawPlayPause(
            canvas,
            currentLayout.playPauseControl,
            snapshot?.isPlaying == true,
            snapshot?.capabilities?.canPlayPause == true,
        )
        drawNext(canvas, currentLayout.nextControl, snapshot?.capabilities?.canNext == true)
    }

    private fun drawProgress(canvas: Canvas, currentLayout: MusicLayout) {
        val fraction = progressFraction(state.snapshot, currentElapsedRealtime(), interaction.scrubFraction)
        val track = currentLayout.progressTrack
        progressPaint.style = Paint.Style.FILL
        progressPaint.shader = null
        progressPaint.color = Color.argb(66, 255, 255, 255)
        canvas.drawRect(track.left.toFloat(), track.top.toFloat(), track.right.toFloat(), track.bottom.toFloat(), progressPaint)

        val progressRight = width * fraction
        progressPaint.shader = LinearGradient(
            0f,
            track.top.toFloat(),
            width.toFloat(),
            track.bottom.toFloat(),
            intArrayOf(Color.argb(230, 245, 241, 232), Color.rgb(216, 180, 122)),
            null,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, track.top.toFloat(), progressRight, track.bottom.toFloat(), progressPaint)
        progressPaint.shader = null

        if (state.snapshot?.durationMs ?: 0L > 0L) {
            val radius = max(track.height * 0.72f, 3f * density)
            progressPaint.color = Color.rgb(255, 253, 248)
            canvas.drawCircle(progressRight, height - radius, radius, progressPaint)
        }
    }

    private fun drawPrevious(canvas: Canvas, bounds: IntRect, enabled: Boolean) {
        val centerX = bounds.centerX()
        val centerY = bounds.centerY()
        val barWidth = 5f * density
        val barHeight = 25f * density
        drawGlyphRoundRect(
            canvas,
            RectF(centerX - 17f * density, centerY - barHeight / 2f, centerX - 17f * density + barWidth, centerY + barHeight / 2f),
            barWidth / 2f,
            enabled,
        )
        roundedTrianglePath(
            centerX + 4f * density,
            centerY,
            24f * density,
            27f * density,
            pointingRight = false,
        )
        drawGlyphPath(canvas, glyphPath, centerY - 14f * density, centerY + 14f * density, enabled)
    }

    private fun drawNext(canvas: Canvas, bounds: IntRect, enabled: Boolean) {
        val centerX = bounds.centerX()
        val centerY = bounds.centerY()
        roundedTrianglePath(
            centerX - 4f * density,
            centerY,
            24f * density,
            27f * density,
            pointingRight = true,
        )
        drawGlyphPath(canvas, glyphPath, centerY - 14f * density, centerY + 14f * density, enabled)
        val barWidth = 5f * density
        val barHeight = 25f * density
        drawGlyphRoundRect(
            canvas,
            RectF(centerX + 17f * density - barWidth, centerY - barHeight / 2f, centerX + 17f * density, centerY + barHeight / 2f),
            barWidth / 2f,
            enabled,
        )
    }

    private fun drawPlayPause(canvas: Canvas, bounds: IntRect, playing: Boolean, enabled: Boolean) {
        val centerX = bounds.centerX()
        val centerY = bounds.centerY()
        if (playing) {
            val barWidth = 8f * density
            val barHeight = 36f * density
            val gap = 5f * density
            drawGlyphRoundRect(
                canvas,
                RectF(centerX - gap - barWidth, centerY - barHeight / 2f, centerX - gap, centerY + barHeight / 2f),
                barWidth / 2f,
                enabled,
            )
            drawGlyphRoundRect(
                canvas,
                RectF(centerX + gap, centerY - barHeight / 2f, centerX + gap + barWidth, centerY + barHeight / 2f),
                barWidth / 2f,
                enabled,
            )
        } else {
            roundedTrianglePath(centerX, centerY, 35f * density, 39f * density, pointingRight = true)
            drawGlyphPath(canvas, glyphPath, centerY - 20f * density, centerY + 20f * density, enabled)
        }
    }

    private fun roundedTrianglePath(
        centerX: Float,
        centerY: Float,
        width: Float,
        height: Float,
        pointingRight: Boolean,
    ) {
        val left = centerX - width / 2f
        val right = centerX + width / 2f
        val top = centerY - height / 2f
        val bottom = centerY + height / 2f
        val corner = min(width, height) * 0.16f
        glyphPath.reset()
        if (pointingRight) {
            glyphPath.moveTo(left + corner, top)
            glyphPath.quadTo(left, top, left, top + corner)
            glyphPath.lineTo(left, bottom - corner)
            glyphPath.quadTo(left, bottom, left + corner, bottom)
            glyphPath.lineTo(right - corner, centerY + corner * 0.58f)
            glyphPath.quadTo(right, centerY, right - corner, centerY - corner * 0.58f)
        } else {
            glyphPath.moveTo(right - corner, top)
            glyphPath.quadTo(right, top, right, top + corner)
            glyphPath.lineTo(right, bottom - corner)
            glyphPath.quadTo(right, bottom, right - corner, bottom)
            glyphPath.lineTo(left + corner, centerY + corner * 0.58f)
            glyphPath.quadTo(left, centerY, left + corner, centerY - corner * 0.58f)
        }
        glyphPath.close()
    }

    private fun drawGlyphPath(canvas: Canvas, path: Path, top: Float, bottom: Float, enabled: Boolean) {
        val alpha = if (enabled) 255 else 62
        glyphShadowPaint.alpha = if (enabled) 118 else 32
        val shadowSave = canvas.save()
        canvas.translate(0f, 2.4f * density)
        canvas.drawPath(path, glyphShadowPaint)
        canvas.restoreToCount(shadowSave)

        glyphFacePaint.alpha = alpha
        glyphFacePaint.shader = glyphGradient(top, bottom)
        canvas.drawPath(path, glyphFacePaint)
        glyphFacePaint.shader = null

        glyphHighlightPaint.alpha = if (enabled) 118 else 28
        canvas.drawPath(path, glyphHighlightPaint)
    }

    private fun drawGlyphRoundRect(canvas: Canvas, bounds: RectF, radius: Float, enabled: Boolean) {
        glyphShadowPaint.alpha = if (enabled) 118 else 32
        val shadowSave = canvas.save()
        canvas.translate(0f, 2.4f * density)
        canvas.drawRoundRect(bounds, radius, radius, glyphShadowPaint)
        canvas.restoreToCount(shadowSave)

        glyphFacePaint.alpha = if (enabled) 255 else 62
        glyphFacePaint.shader = glyphGradient(bounds.top, bounds.bottom)
        canvas.drawRoundRect(bounds, radius, radius, glyphFacePaint)
        glyphFacePaint.shader = null

        glyphHighlightPaint.alpha = if (enabled) 118 else 28
        canvas.drawRoundRect(bounds, radius, radius, glyphHighlightPaint)
    }

    private fun glyphGradient(top: Float, bottom: Float): Shader = LinearGradient(
        0f,
        top,
        0f,
        bottom,
        intArrayOf(Color.rgb(255, 254, 250), Color.rgb(233, 227, 217), Color.rgb(169, 158, 144)),
        floatArrayOf(0f, 0.46f, 1f),
        Shader.TileMode.CLAMP,
    )

    private fun compactMetadata(snapshot: MusicSessionSnapshot?): String =
        if (snapshot == null) {
            "音乐 · 等待播放"
        } else {
            listOf(snapshot.title, snapshot.artist)
                .filter { value -> value.isNotBlank() }
                .joinToString(" · ")
        }

    private fun currentElapsedRealtime(): Long =
        if (state.nowElapsedRealtimeMs > 0L) state.nowElapsedRealtimeMs else environment.elapsedRealtimeMs()

    private fun displayedPosition(elapsedRealtimeMs: Long): Long {
        val snapshot = state.snapshot ?: return 0L
        val scrub = interaction.scrubFraction
        return if (scrub != null) {
            seekPositionMs(scrub, snapshot.durationMs)
        } else {
            projectPosition(snapshot, elapsedRealtimeMs)
        }
    }

    private fun IntRect.centerX(): Float = (left + right) / 2f

    private fun IntRect.centerY(): Float = (top + bottom) / 2f

    private fun ellipsized(text: String, maxWidth: Float): CharSequence =
        TextUtils.ellipsize(text, textPaint, maxWidth, TextUtils.TruncateAt.END)

    private fun drawEllipsized(canvas: Canvas, text: String, x: Float, baseline: Float, maxWidth: Float) {
        if (text.isEmpty() || maxWidth <= 0f) return
        val value = ellipsized(text, maxWidth)
        canvas.drawText(value, 0, value.length, x, baseline, textPaint)
    }

    private fun buildBlurredArtwork(source: Bitmap): Bitmap {
        val target = Bitmap.createBitmap(BACKDROP_WIDTH, BACKDROP_HEIGHT, Bitmap.Config.ARGB_8888)
        val samplingPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = 255
            isFilterBitmap = true
        }
        val sourceAspect = source.width.toFloat() / source.height.coerceAtLeast(1)
        val targetAspect = BACKDROP_WIDTH.toFloat() / BACKDROP_HEIGHT
        val crop = if (sourceAspect > targetAspect) {
            val cropWidth = (source.height * targetAspect).roundToInt().coerceIn(1, source.width)
            val left = (source.width - cropWidth) / 2
            Rect(left, 0, left + cropWidth, source.height)
        } else {
            val cropHeight = (source.width / targetAspect).roundToInt().coerceIn(1, source.height)
            val top = (source.height - cropHeight) / 2
            Rect(0, top, source.width, top + cropHeight)
        }
        Canvas(target).drawBitmap(
            source,
            crop,
            Rect(0, 0, BACKDROP_WIDTH, BACKDROP_HEIGHT),
            samplingPaint,
        )
        val pixels = IntArray(BACKDROP_WIDTH * BACKDROP_HEIGHT)
        target.getPixels(pixels, 0, BACKDROP_WIDTH, 0, 0, BACKDROP_WIDTH, BACKDROP_HEIGHT)
        val blurred = blurArgb(
            pixels = pixels,
            width = BACKDROP_WIDTH,
            height = BACKDROP_HEIGHT,
            radius = BACKDROP_BLUR_RADIUS,
            passes = BACKDROP_BLUR_PASSES,
        )
        target.setPixels(blurred, 0, BACKDROP_WIDTH, 0, 0, BACKDROP_WIDTH, BACKDROP_HEIGHT)
        return target
    }

    private fun formatTime(milliseconds: Long): String {
        if (milliseconds <= 0L) return "00:00"
        val totalSeconds = milliseconds / 1_000L
        return "%02d:%02d".format(totalSeconds / 60L, totalSeconds % 60L)
    }

    companion object {
        private const val TICK_INTERVAL_MS = 500L
        private const val BACKDROP_WIDTH = 96
        private const val BACKDROP_HEIGHT = 39
        private const val BACKDROP_BLUR_RADIUS = 6
        private const val BACKDROP_BLUR_PASSES = 2
    }
}
