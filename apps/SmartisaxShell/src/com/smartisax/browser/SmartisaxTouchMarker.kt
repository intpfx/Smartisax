package com.smartisax.browser

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import java.lang.ref.WeakReference
import java.util.Locale
import org.json.JSONException
import org.json.JSONObject

internal class SmartisaxTouchMarker private constructor() {
    private fun interface MainDispatcher {
        fun dispatch(block: Runnable)
    }

    private interface HideDispatcher {
        fun cancel(block: Runnable)

        fun schedule(block: Runnable, delayMs: Long)
    }

    private interface DrawBoostDispatcher {
        fun remember(
            drawGeneration: Long,
            shownElapsedMs: Long,
            drawnElapsedMs: Long,
            burstFrames: Int,
        )

        fun urgent(reason: String)

        fun burst(reason: String, frameCount: Int)
    }

    class MarkerView(context: android.content.Context) : View(context) {
        private val handler = Handler(Looper.getMainLooper())
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val hide = Runnable {
            active = false
            invalidate()
        }
        private var active = false
        private var activeGeneration = 0L
        private var visibleUntilElapsedMs = 0L
        private var activeColor = COLORS[0]
        private var inputX = 0
        private var inputY = 0
        private var activeType = ""
        private var drawBoostArmed = false
        private var drawBoostListener: ViewTreeObserver.OnDrawListener? = null

        init {
            setWillNotDraw(false)
            isClickable = false
            isFocusable = false
            ringPaint.style = Paint.Style.STROKE
            ringPaint.strokeWidth = Math.max(3f, resources.displayMetrics.density * 2f)
            ringPaint.color = Color.WHITE
        }

        fun show(
            generation: Long,
            color: Int,
            type: String?,
            seq: Long,
            x: Int,
            y: Int,
            shownElapsedMs: Long,
        ) {
            show(
                generation,
                color,
                type,
                seq,
                x,
                y,
                shownElapsedMs,
                MainDispatcher { block ->
                    post(block)
                },
                object : HideDispatcher {
                    override fun cancel(block: Runnable) {
                        handler.removeCallbacks(block)
                    }

                    override fun schedule(block: Runnable, delayMs: Long) {
                        handler.postDelayed(block, delayMs)
                    }
                },
            )
        }

        @Suppress("UNUSED_PARAMETER")
        private fun show(
            generation: Long,
            color: Int,
            type: String?,
            seq: Long,
            x: Int,
            y: Int,
            shownElapsedMs: Long,
            mainDispatcher: MainDispatcher,
            hideDispatcher: HideDispatcher,
        ) {
            mainDispatcher.dispatch(
                Runnable {
                    updateRegion()
                    active = true
                    activeGeneration = generation
                    activeColor = color
                    activeType = type ?: ""
                    inputX = x
                    inputY = y
                    visibleUntilElapsedMs = shownElapsedMs + MARKER_VISIBLE_MS
                    hideDispatcher.cancel(hide)
                    hideDispatcher.schedule(hide, MARKER_VISIBLE_MS)
                    armDrawSyncedBoost(generation, shownElapsedMs)
                    invalidate()
                },
            )
        }

        private fun armDrawSyncedBoost(generation: Long, shownElapsedMs: Long) {
            armDrawSyncedBoost(
                generation,
                shownElapsedMs,
                object : DrawBoostDispatcher {
                    override fun remember(
                        drawGeneration: Long,
                        shownElapsedMs: Long,
                        drawnElapsedMs: Long,
                        burstFrames: Int,
                    ) {
                        rememberDrawSyncedBoost(
                            drawGeneration,
                            shownElapsedMs,
                            drawnElapsedMs,
                            burstFrames,
                        )
                    }

                    override fun urgent(reason: String) {
                        SmartisaxWebRtcRuntime.requestUrgentInputFrameBoost(reason)
                    }

                    override fun burst(reason: String, frameCount: Int) {
                        SmartisaxWebRtcRuntime.requestInputFrameBoostBurst(reason, frameCount)
                    }
                },
            )
        }

        private fun armDrawSyncedBoost(
            generation: Long,
            shownElapsedMs: Long,
            dispatcher: DrawBoostDispatcher,
        ) {
            removeDrawBoostListener()
            drawBoostArmed = true
            val listenerRef = arrayOfNulls<ViewTreeObserver.OnDrawListener>(1)
            val listener = ViewTreeObserver.OnDrawListener {
                if (drawBoostArmed && activeGeneration == generation) {
                    drawBoostArmed = false
                    val drawnElapsedMs = SystemClock.elapsedRealtime()
                    dispatcher.remember(
                        generation,
                        shownElapsedMs,
                        drawnElapsedMs,
                        MARKER_VISIBLE_BURST_FRAMES,
                    )
                    dispatcher.urgent("touch-marker-drawn-urgent")
                    dispatcher.burst(
                        "touch-marker-drawn-burst-presentation-tail",
                        MARKER_VISIBLE_BURST_FRAMES,
                    )
                    post(
                        Runnable {
                            if (drawBoostListener === listenerRef[0]) {
                                removeDrawBoostListener()
                            }
                        },
                    )
                }
            }
            listenerRef[0] = listener
            drawBoostListener = listener
            val observer = viewTreeObserver
            if (observer.isAlive) {
                observer.addOnDrawListener(listener)
            }
        }

        private fun removeDrawBoostListener() {
            drawBoostArmed = false
            val listener = drawBoostListener
            drawBoostListener = null
            if (listener == null) {
                return
            }
            val observer = viewTreeObserver
            if (observer.isAlive) {
                try {
                    observer.removeOnDrawListener(listener)
                } catch (_: IllegalStateException) {
                }
            }
        }

        fun clear() {
            post(
                Runnable {
                    handler.removeCallbacks(hide)
                    removeDrawBoostListener()
                    active = false
                    invalidate()
                },
            )
        }

        fun updateRegion() {
            rememberRegion(this)
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            updateRegion()
        }

        override fun onDetachedFromWindow() {
            removeDrawBoostListener()
            super.onDetachedFromWindow()
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            updateRegion()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (!active || SystemClock.elapsedRealtime() > visibleUntilElapsedMs) {
                return
            }
            val width = width
            val height = height
            fillPaint.style = Paint.Style.FILL
            fillPaint.color = activeColor
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fillPaint)
            canvas.drawRect(2f, 2f, (width - 2).toFloat(), (height - 2).toFloat(), ringPaint)
            fillPaint.color = Color.BLACK
            val centerX = width * 0.5f
            val centerY = height * 0.5f
            canvas.drawCircle(
                centerX,
                centerY,
                Math.max(6f, Math.min(width, height) * 0.16f),
                fillPaint,
            )
            fillPaint.color = Color.WHITE
            canvas.drawCircle(
                centerX,
                centerY,
                Math.max(3f, Math.min(width, height) * 0.07f),
                fillPaint,
            )
        }
    }

    companion object {
        const val MODE = "touch-photon-marker"
        const val DRAW_SYNC_MODE = "marker-draw-synced-capture-boost"
        const val DRAW_URGENT_MODE = "draw-urgent-input-frame-boost"
        const val PRESENTATION_TAIL_MODE = "marker-visible-tail-presentation-cadence"

        private val LOCK = Any()
        private val COLORS = intArrayOf(
            Color.rgb(255, 0, 255),
            Color.rgb(0, 229, 255),
            Color.rgb(255, 224, 0),
            Color.rgb(0, 255, 128),
        )
        private const val MARKER_VISIBLE_BURST_FRAMES = 4
        private const val MARKER_VISIBLE_MS = 1200L
        private var markerRef = WeakReference<MarkerView?>(null)
        private var generation = 0L
        private var lastShownElapsedMs = 0L
        private var lastVisibleUntilElapsedMs = 0L
        private var lastColor = COLORS[0]
        private var lastLeft = 0
        private var lastTop = 0
        private var lastWidth = 0
        private var lastHeight = 0
        private var lastDisplayWidth = 1080
        private var lastDisplayHeight = 2340
        private var lastInputX = 0
        private var lastInputY = 0
        private var lastType = ""
        private var lastDrawGeneration = 0L
        private var lastDrawnElapsedMs = 0L
        private var lastDrawLatencyMs = 0L
        private var drawBoostRequests = 0L
        private var drawBoostBurstFrames = 0L

        @JvmStatic
        fun attach(root: FrameLayout?) {
            if (root == null) {
                return
            }
            val marker = MarkerView(root.context)
            val density = root.resources.displayMetrics.density
            val size = Math.max(96, Math.round(56 * density))
            val margin = Math.max(12, Math.round(12 * density))
            val params = FrameLayout.LayoutParams(size, size)
            params.gravity = Gravity.TOP or Gravity.LEFT
            params.leftMargin = margin
            params.topMargin = margin
            root.addView(marker, params)
            synchronized(LOCK) {
                markerRef = WeakReference(marker)
                lastWidth = size
                lastHeight = size
                lastLeft = margin
                lastTop = margin
                lastDisplayWidth = Math.max(1, root.resources.displayMetrics.widthPixels)
                lastDisplayHeight = Math.max(1, root.resources.displayMetrics.heightPixels)
            }
            marker.post(
                Runnable {
                    marker.updateRegion()
                },
            )
        }

        @JvmStatic
        fun detach() {
            val marker: MarkerView?
            synchronized(LOCK) {
                marker = markerRef.get()
                markerRef = WeakReference(null)
            }
            marker?.clear()
        }

        @JvmStatic
        @Throws(JSONException::class)
        @Suppress("UNUSED_PARAMETER")
        fun flash(
            type: String?,
            inputSeq: Long,
            inputX: Int,
            inputY: Int,
        ): JSONObject {
            val marker: MarkerView?
            val nextGeneration: Long
            val color: Int
            val shownElapsedMs = SystemClock.elapsedRealtime()
            synchronized(LOCK) {
                generation += 1
                nextGeneration = generation
                color = COLORS[(nextGeneration % COLORS.size).toInt()]
                lastColor = color
                lastShownElapsedMs = shownElapsedMs
                lastVisibleUntilElapsedMs = shownElapsedMs + MARKER_VISIBLE_MS
                lastInputX = inputX
                lastInputY = inputY
                lastType = type ?: ""
                marker = markerRef.get()
            }
            marker?.show(
                nextGeneration,
                color,
                type,
                inputSeq,
                inputX,
                inputY,
                shownElapsedMs,
            )
            return statusJson()
        }

        @JvmStatic
        @Throws(JSONException::class)
        fun statusJson(): JSONObject {
            val now = SystemClock.elapsedRealtime()
            val json = JSONObject()
            synchronized(LOCK) {
                json.put("mode", MODE)
                json.put("supported", markerRef.get() != null)
                json.put("generation", generation)
                json.put("visible", now <= lastVisibleUntilElapsedMs)
                json.put("shownElapsedMs", lastShownElapsedMs)
                json.put("visibleUntilElapsedMs", lastVisibleUntilElapsedMs)
                json.put("type", lastType)
                json.put("drawSync", DRAW_SYNC_MODE)
                json.put("drawUrgentBoost", DRAW_URGENT_MODE)
                json.put("presentationTailCadence", PRESENTATION_TAIL_MODE)
                json.put("visibleMs", MARKER_VISIBLE_MS)
                json.put("lastDrawGeneration", lastDrawGeneration)
                json.put("lastDrawnElapsedMs", lastDrawnElapsedMs)
                json.put("lastDrawLatencyMs", lastDrawLatencyMs)
                json.put("drawBoostRequests", drawBoostRequests)
                json.put("drawBoostBurstFrames", drawBoostBurstFrames)
                json.put("inputX", lastInputX)
                json.put("inputY", lastInputY)
                json.put("displayWidth", lastDisplayWidth)
                json.put("displayHeight", lastDisplayHeight)
                val region = JSONObject()
                region.put("left", lastLeft)
                region.put("top", lastTop)
                region.put("width", lastWidth)
                region.put("height", lastHeight)
                json.put("region", region)
                json.put("color", colorJson(lastColor))
            }
            return json
        }

        private fun rememberDrawSyncedBoost(
            drawGeneration: Long,
            shownElapsedMs: Long,
            drawnElapsedMs: Long,
            burstFrames: Int,
        ) {
            synchronized(LOCK) {
                lastDrawGeneration = drawGeneration
                lastDrawnElapsedMs = drawnElapsedMs
                lastDrawLatencyMs = Math.max(0L, drawnElapsedMs - shownElapsedMs)
                drawBoostRequests += 1
                drawBoostBurstFrames += Math.max(0, burstFrames)
            }
        }

        @Throws(JSONException::class)
        private fun colorJson(color: Int): JSONObject {
            val json = JSONObject()
            json.put("argb", String.format(Locale.US, "#%08X", color))
            json.put("r", Color.red(color))
            json.put("g", Color.green(color))
            json.put("b", Color.blue(color))
            return json
        }

        private fun rememberRegion(view: MarkerView?) {
            if (view == null) {
                return
            }
            val location = IntArray(2)
            view.getLocationOnScreen(location)
            val root = view.rootView
            synchronized(LOCK) {
                lastLeft = Math.max(0, location[0])
                lastTop = Math.max(0, location[1])
                lastWidth = Math.max(1, view.width)
                lastHeight = Math.max(1, view.height)
                if (root != null && root.width > 0 && root.height > 0) {
                    lastDisplayWidth = root.width
                    lastDisplayHeight = root.height
                }
            }
        }
    }
}
