package com.smartisax.music.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.os.Looper
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.core.view.isVisible
import com.smartisax.music.core.MoonScrubMapper
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * A native, texture-free moon visual for the Now Playing screen.
 *
 * Playback state may be supplied from any thread. Scrub callbacks are dispatched on the view
 * thread because they originate from [onTouchEvent]. The renderer owns no Android resources,
 * which keeps EGL context recreation deterministic after an Activity pause/resume cycle.
 */
class MoonSurfaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : GLSurfaceView(context, attrs) {

    fun interface OnScrubListener {
        fun onScrub(targetProgress: Float, cumulativeDegrees: Float, phase: ScrubPhase)
    }

    enum class ScrubPhase {
        START,
        MOVE,
        END,
        CANCEL,
    }

    private val moonRenderer = MoonRenderer()
    private val progressLock = Any()
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()

    @Volatile
    private var playing = false

    @Volatile
    private var playbackProgress = 0f

    @Volatile
    private var displayedProgress = 0f

    @Volatile
    private var scrubbing = false

    @Volatile
    private var scrubListener: OnScrubListener? = null

    private var surfaceResumed = true
    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var previousTouchAngleRadians = 0.0
    private var cumulativeTouchDegrees = 0f
    private var scrubStartProgress = 0f
    private var downX = 0f
    private var downY = 0f
    private var touchMoved = false

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 0, 0)
        setPreserveEGLContextOnPause(true)
        setRenderer(moonRenderer)
        renderMode = RENDERMODE_WHEN_DIRTY
        isClickable = true
        requestRender()
    }

    /** Enables the subtle lunar drift and star shimmer while playback is active. */
    fun setPlaying(isPlaying: Boolean) {
        if (playing == isPlaying) return
        playing = isPlaying
        moonRenderer.setPlaying(isPlaying)
        moonRenderer.resetAnimationClock()
        syncRenderMode()
    }

    /** Updates playback progress in the inclusive 0..1 range. Non-finite values become zero. */
    fun setProgress(progress: Float) {
        val normalized = normalizeProgress(progress)
        val shouldRender = synchronized(progressLock) {
            playbackProgress = normalized
            if (scrubbing) {
                false
            } else {
                displayedProgress = normalized
                moonRenderer.setProgress(normalized)
                true
            }
        }
        if (shouldRender) requestRenderSafely()
    }

    /** Applies an opaque RGB accent to the halo, progress ring, and lunar rim. */
    fun setAccentColor(color: Int) {
        moonRenderer.setAccentColor(Color.rgb(Color.red(color), Color.green(color), Color.blue(color)))
        requestRenderSafely()
    }

    fun setOnScrubListener(listener: OnScrubListener?) {
        scrubListener = listener
    }

    override fun onPause() {
        finishScrub(cancelled = true)
        surfaceResumed = false
        moonRenderer.resetAnimationClock()
        renderMode = RENDERMODE_WHEN_DIRTY
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        surfaceResumed = true
        moonRenderer.resetAnimationClock()
        syncRenderMode()
        requestRender()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        syncRenderMode()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false

        return when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> beginScrub(event)
            MotionEvent.ACTION_MOVE -> updateScrub(event)
            MotionEvent.ACTION_POINTER_UP -> {
                if (event.getPointerId(event.actionIndex) == activePointerId) {
                    finishScrub(cancelled = false)
                    true
                } else {
                    activePointerId != MotionEvent.INVALID_POINTER_ID
                }
            }
            MotionEvent.ACTION_UP -> {
                updateScrub(event)
                finishScrub(cancelled = false)
                true
            }
            MotionEvent.ACTION_CANCEL -> {
                finishScrub(cancelled = true)
                true
            }
            else -> activePointerId != MotionEvent.INVALID_POINTER_ID
        }
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun beginScrub(event: MotionEvent): Boolean {
        if (!isTouchInMoonRegion(event.x, event.y)) return false

        activePointerId = event.getPointerId(0)
        previousTouchAngleRadians = touchAngleRadians(event.x, event.y)
        cumulativeTouchDegrees = 0f
        downX = event.x
        downY = event.y
        touchMoved = false
        scrubStartProgress = synchronized(progressLock) {
            scrubbing = true
            displayedProgress
        }

        parent?.requestDisallowInterceptTouchEvent(true)
        moonRenderer.setScrubbing(true)
        requestRenderSafely()
        scrubListener?.onScrub(scrubStartProgress, 0f, ScrubPhase.START)
        return true
    }

    private fun updateScrub(event: MotionEvent): Boolean {
        val pointerId = activePointerId
        if (pointerId == MotionEvent.INVALID_POINTER_ID) return false
        val pointerIndex = event.findPointerIndex(pointerId)
        if (pointerIndex < 0) return false

        val x = event.getX(pointerIndex)
        val y = event.getY(pointerIndex)
        val currentAngle = touchAngleRadians(x, y)
        val deltaRadians = MoonScrubMapper.unwrapDeltaRadians(
            currentAngle = currentAngle,
            previousAngle = previousTouchAngleRadians,
        )
        previousTouchAngleRadians = currentAngle
        cumulativeTouchDegrees += Math.toDegrees(deltaRadians).toFloat()

        if (!touchMoved && hypot(x - downX, y - downY) >= touchSlop) {
            touchMoved = true
        }

        val targetProgress = MoonScrubMapper.progressForRotation(
            startProgress = scrubStartProgress,
            cumulativeDegrees = cumulativeTouchDegrees,
        )
        synchronized(progressLock) {
            displayedProgress = targetProgress
            moonRenderer.setProgress(targetProgress)
        }
        requestRenderSafely()
        scrubListener?.onScrub(targetProgress, cumulativeTouchDegrees, ScrubPhase.MOVE)
        return true
    }

    private fun finishScrub(cancelled: Boolean) {
        if (activePointerId == MotionEvent.INVALID_POINTER_ID) return

        val finalProgress = synchronized(progressLock) {
            scrubbing = false
            if (cancelled) {
                displayedProgress = playbackProgress
            } else {
                playbackProgress = displayedProgress
            }
            displayedProgress.also(moonRenderer::setProgress)
        }
        val finalPhase = if (cancelled) ScrubPhase.CANCEL else ScrubPhase.END
        moonRenderer.setScrubbing(false)
        scrubListener?.onScrub(finalProgress, cumulativeTouchDegrees, finalPhase)

        val shouldClick = !cancelled && !touchMoved
        activePointerId = MotionEvent.INVALID_POINTER_ID
        cumulativeTouchDegrees = 0f
        parent?.requestDisallowInterceptTouchEvent(false)
        requestRenderSafely()
        if (shouldClick) performClick()
    }

    private fun isTouchInMoonRegion(x: Float, y: Float): Boolean {
        val radius = hypot(x - width * 0.5f, y - height * 0.5f)
        val shortEdge = minOf(width, height).toFloat()
        return radius in (shortEdge * 0.07f)..(shortEdge * 0.39f)
    }

    private fun touchAngleRadians(x: Float, y: Float): Double =
        atan2((y - height * 0.5f).toDouble(), (x - width * 0.5f).toDouble())

    private fun syncRenderMode() {
        runOnViewThread {
            val shouldAnimate = playing &&
                surfaceResumed &&
                isVisible &&
                windowVisibility == View.VISIBLE
            val requestedMode = if (shouldAnimate) RENDERMODE_CONTINUOUSLY else RENDERMODE_WHEN_DIRTY
            if (renderMode != requestedMode) renderMode = requestedMode
            requestRender()
        }
    }

    private fun requestRenderSafely() {
        runOnViewThread(::requestRender)
    }

    private fun runOnViewThread(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            post { block() }
        }
    }

    private fun normalizeProgress(value: Float): Float =
        if (value.isFinite()) value.coerceIn(0f, 1f) else 0f
}

private class MoonRenderer : GLSurfaceView.Renderer {
    private val vertices: FloatBuffer = ByteBuffer
        .allocateDirect(FULL_SCREEN_QUAD.size * Float.SIZE_BYTES)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(FULL_SCREEN_QUAD)
            position(0)
        }

    @Volatile
    private var playing = false

    @Volatile
    private var scrubbing = false

    @Volatile
    private var progress = 0f

    @Volatile
    private var accentColor = Color.rgb(190, 158, 255)

    @Volatile
    private var resetClock = true

    private var program = 0
    private var positionHandle = 0
    private var resolutionHandle = 0
    private var timeHandle = 0
    private var progressHandle = 0
    private var playingHandle = 0
    private var scrubbingHandle = 0
    private var accentHandle = 0
    private var surfaceWidth = 1
    private var surfaceHeight = 1
    private var elapsedSeconds = 0f
    private var lastFrameNanos = 0L

    fun setPlaying(value: Boolean) {
        playing = value
    }

    fun setScrubbing(value: Boolean) {
        scrubbing = value
    }

    fun setProgress(value: Float) {
        progress = value
    }

    fun setAccentColor(value: Int) {
        accentColor = value
    }

    fun resetAnimationClock() {
        resetClock = true
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        positionHandle = requireLocation(GLES20.glGetAttribLocation(program, "aPosition"), "aPosition")
        resolutionHandle = requireLocation(GLES20.glGetUniformLocation(program, "uResolution"), "uResolution")
        timeHandle = requireLocation(GLES20.glGetUniformLocation(program, "uTime"), "uTime")
        progressHandle = requireLocation(GLES20.glGetUniformLocation(program, "uProgress"), "uProgress")
        playingHandle = requireLocation(GLES20.glGetUniformLocation(program, "uPlaying"), "uPlaying")
        scrubbingHandle = requireLocation(GLES20.glGetUniformLocation(program, "uScrubbing"), "uScrubbing")
        accentHandle = requireLocation(GLES20.glGetUniformLocation(program, "uAccent"), "uAccent")

        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glClearColor(0.006f, 0.007f, 0.012f, 1f)
        resetAnimationClock()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
    }

    override fun onDrawFrame(gl: GL10?) {
        updateElapsedTime()

        val color = accentColor
        val red = Color.red(color) / 255f
        val green = Color.green(color) / 255f
        val blue = Color.blue(color) / 255f

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glUseProgram(program)
        GLES20.glUniform2f(resolutionHandle, surfaceWidth.toFloat(), surfaceHeight.toFloat())
        GLES20.glUniform1f(timeHandle, elapsedSeconds)
        GLES20.glUniform1f(progressHandle, progress)
        GLES20.glUniform1f(playingHandle, if (playing) 1f else 0f)
        GLES20.glUniform1f(scrubbingHandle, if (scrubbing) 1f else 0f)
        GLES20.glUniform3f(accentHandle, red, green, blue)

        vertices.position(0)
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glVertexAttribPointer(
            positionHandle,
            POSITION_COMPONENTS,
            GLES20.GL_FLOAT,
            false,
            0,
            vertices,
        )
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, VERTEX_COUNT)
        GLES20.glDisableVertexAttribArray(positionHandle)
    }

    private fun updateElapsedTime() {
        val now = System.nanoTime()
        if (resetClock || lastFrameNanos == 0L) {
            lastFrameNanos = now
            resetClock = false
            return
        }

        val deltaSeconds = ((now - lastFrameNanos) / NANOS_PER_SECOND).toFloat().coerceIn(0f, MAX_FRAME_STEP)
        lastFrameNanos = now
        if (playing) elapsedSeconds = (elapsedSeconds + deltaSeconds) % TIME_WRAP_SECONDS
    }

    private fun createProgram(vertexSource: String, fragmentSource: String): Int {
        val vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fragmentShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        return GLES20.glCreateProgram().also { linkedProgram ->
            GLES20.glAttachShader(linkedProgram, vertexShader)
            GLES20.glAttachShader(linkedProgram, fragmentShader)
            GLES20.glLinkProgram(linkedProgram)

            val linkStatus = IntArray(1)
            GLES20.glGetProgramiv(linkedProgram, GLES20.GL_LINK_STATUS, linkStatus, 0)
            if (linkStatus[0] == 0) {
                val log = GLES20.glGetProgramInfoLog(linkedProgram)
                GLES20.glDeleteProgram(linkedProgram)
                GLES20.glDeleteShader(vertexShader)
                GLES20.glDeleteShader(fragmentShader)
                throw IllegalStateException("Moon shader link failed: $log")
            }
            GLES20.glDetachShader(linkedProgram, vertexShader)
            GLES20.glDetachShader(linkedProgram, fragmentShader)
            GLES20.glDeleteShader(vertexShader)
            GLES20.glDeleteShader(fragmentShader)
        }
    }

    private fun compileShader(type: Int, source: String): Int =
        GLES20.glCreateShader(type).also { shader ->
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
            val compileStatus = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compileStatus, 0)
            if (compileStatus[0] == 0) {
                val log = GLES20.glGetShaderInfoLog(shader)
                GLES20.glDeleteShader(shader)
                throw IllegalStateException("Moon shader compile failed: $log")
            }
        }

    private fun requireLocation(location: Int, name: String): Int {
        check(location >= 0) { "Moon shader location missing: $name" }
        return location
    }

    private companion object {
        const val POSITION_COMPONENTS = 2
        const val VERTEX_COUNT = 4
        const val NANOS_PER_SECOND = 1_000_000_000.0
        const val MAX_FRAME_STEP = 0.05f
        const val TIME_WRAP_SECONDS = 4_096f

        val FULL_SCREEN_QUAD = floatArrayOf(
            -1f, -1f,
            1f, -1f,
            -1f, 1f,
            1f, 1f,
        )

        val VERTEX_SHADER = """
            attribute vec2 aPosition;
            varying vec2 vUv;

            void main() {
                vUv = aPosition * 0.5 + 0.5;
                gl_Position = vec4(aPosition, 0.0, 1.0);
            }
        """.trimIndent()

        // Original SmartisaxMusic procedural shader. It does not reuse Gift's licensed shader.
        val FRAGMENT_SHADER = """
            precision highp float;

            uniform vec2 uResolution;
            uniform float uTime;
            uniform float uProgress;
            uniform float uPlaying;
            uniform float uScrubbing;
            uniform vec3 uAccent;
            varying vec2 vUv;

            const float PI = 3.14159265359;
            const float TAU = 6.28318530718;

            float hash21(vec2 point) {
                float seed = dot(point, vec2(47.13, 313.71));
                return fract(sin(seed) * 45271.349);
            }

            float valueNoise(vec2 point) {
                vec2 cell = floor(point);
                vec2 local = fract(point);
                vec2 curve = local * local * (3.0 - 2.0 * local);
                float bottom = mix(hash21(cell), hash21(cell + vec2(1.0, 0.0)), curve.x);
                float top = mix(hash21(cell + vec2(0.0, 1.0)), hash21(cell + vec2(1.0)), curve.x);
                return mix(bottom, top, curve.y);
            }

            float lunarTerrain(vec2 point) {
                float total = 0.0;
                float weight = 0.55;
                mat2 turn = mat2(0.80, -0.60, 0.60, 0.80);
                for (int octave = 0; octave < 4; octave++) {
                    total += valueNoise(point) * weight;
                    point = turn * point * 2.03 + vec2(5.7, 11.9);
                    weight *= 0.48;
                }
                return total;
            }

            float craterLayer(vec2 point, float scale) {
                vec2 field = point * scale;
                vec2 cell = floor(field);
                vec2 local = fract(field) - 0.5;
                vec2 offset = vec2(hash21(cell + 2.4), hash21(cell + 8.1)) - 0.5;
                offset *= 0.48;
                float radius = mix(0.10, 0.29, hash21(cell + 17.0));
                float distanceToCenter = length(local - offset);
                float bowl = 1.0 - smoothstep(radius * 0.30, radius, distanceToCenter);
                float rim = smoothstep(radius * 0.62, radius, distanceToCenter) -
                    smoothstep(radius, radius * 1.35, distanceToCenter);
                return rim * 0.75 - bowl * 0.62;
            }

            float starDust(vec2 pixel) {
                vec2 grid = pixel / 8.0;
                vec2 cell = floor(grid);
                vec2 local = fract(grid) - 0.5;
                float randomValue = hash21(cell);
                vec2 offset = vec2(hash21(cell + 3.7), hash21(cell + 9.2)) - 0.5;
                float point = 1.0 - smoothstep(0.0, 0.14, length(local - offset * 0.76));
                float rareStar = step(0.982, randomValue);
                float shimmer = 0.76 + 0.24 * sin(uTime * 1.3 + randomValue * TAU);
                return point * rareStar * shimmer;
            }

            void main() {
                float shortEdge = max(min(uResolution.x, uResolution.y), 1.0);
                vec2 point = (gl_FragCoord.xy - uResolution * 0.5) * (2.0 / shortEdge);

                float moonRadius = 0.57;
                float distanceFromCenter = length(point);
                float pixelWidth = 2.3 / shortEdge;
                float moonMask = 1.0 - smoothstep(
                    moonRadius - pixelWidth,
                    moonRadius + pixelWidth,
                    distanceFromCenter
                );

                float edgeDistance = max(distanceFromCenter - moonRadius, 0.0);
                float breathing = 0.90 + 0.10 * sin(uTime * 1.15) * uPlaying;
                float halo = exp(-edgeDistance * 8.2) * (1.0 - moonMask) * breathing;
                vec3 background = vec3(0.006, 0.008, 0.016);
                background += uAccent * halo * 0.075;

                float vignette = 1.0 - smoothstep(0.18, 1.45, length(point));
                background += vec3(0.006, 0.008, 0.015) * vignette;
                float stars = starDust(gl_FragCoord.xy) * (1.0 - moonMask);
                background += mix(vec3(0.40, 0.48, 0.62), uAccent, 0.24) * stars * 0.75;

                vec3 color = background;
                if (moonMask > 0.001) {
                    vec2 sphereXY = point / moonRadius;
                    float sphereZ = sqrt(max(0.0, 1.0 - dot(sphereXY, sphereXY)));
                    vec3 normal = normalize(vec3(sphereXY, sphereZ));

                    float rotation = uProgress * TAU + uTime * 0.018 * uPlaying;
                    float cosine = cos(rotation);
                    float sine = sin(rotation);
                    vec3 rotatedNormal = vec3(
                        normal.x * cosine + normal.z * sine,
                        normal.y,
                        normal.z * cosine - normal.x * sine
                    );
                    // Continuous oblique projection avoids the longitude wrap seam of atan mapping.
                    vec2 lunarCoordinates = vec2(
                        dot(rotatedNormal, normalize(vec3(0.82, 0.37, -0.44))),
                        dot(rotatedNormal, normalize(vec3(0.21, 0.91, 0.35)))
                    ) * 0.5 + 0.5;

                    float terrain = lunarTerrain(lunarCoordinates * vec2(13.0, 8.0));
                    float craters = craterLayer(lunarCoordinates, 18.0) +
                        craterLayer(lunarCoordinates + vec2(0.31, 0.17), 31.0) * 0.42;
                    float relief = (terrain - 0.48) * 0.62 + craters * 0.32;

                    vec3 keyLight = normalize(vec3(-0.48, 0.62, 0.66));
                    float diffuse = max(dot(normal, keyLight), 0.0);
                    float shadow = 0.16 + pow(diffuse, 0.72) * 0.84;
                    vec3 stone = mix(vec3(0.055, 0.061, 0.076), vec3(0.35, 0.36, 0.40), terrain);
                    vec3 moonColor = stone * shadow * (1.0 + relief);

                    float rim = pow(1.0 - max(normal.z, 0.0), 2.4);
                    float accentRim = rim * (0.08 + 0.12 * uPlaying);
                    moonColor += uAccent * accentRim;
                    moonColor += vec3(0.035, 0.038, 0.046) * max(relief, 0.0);
                    color = mix(background, moonColor, moonMask);
                }

                float ringRadius = moonRadius + 0.105;
                float ringShape = 1.0 - smoothstep(
                    0.010 + pixelWidth,
                    0.021 + pixelWidth,
                    abs(distanceFromCenter - ringRadius)
                );
                float ringAngle = mod(1.25 - atan(point.y, point.x) / TAU, 1.0);
                float filled = step(ringAngle, uProgress);
                float ringEmphasis = 0.62 + 0.38 * uScrubbing;
                color += vec3(0.10, 0.11, 0.15) * ringShape * (1.0 - filled) * 0.42;
                color += uAccent * ringShape * filled * ringEmphasis;

                float headAngle = (0.25 - uProgress) * TAU;
                vec2 headPosition = vec2(cos(headAngle), sin(headAngle)) * ringRadius;
                float head = 1.0 - smoothstep(0.016, 0.032, length(point - headPosition));
                color += uAccent * head * (0.52 + uScrubbing * 0.48);

                gl_FragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
            }
        """.trimIndent()
    }
}
