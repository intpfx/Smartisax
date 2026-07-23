package com.smartisax.browser

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Point
import android.hardware.display.VirtualDisplay
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.PowerManager
import android.os.SystemClock
import android.view.Surface
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.util.Collections
import java.util.LinkedHashMap
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.webrtc.CapturerObserver
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.JavaI420Buffer
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpParameters
import org.webrtc.RtpSender
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoFrame
import org.webrtc.VideoSink
import org.webrtc.VideoSource
import org.webrtc.VideoTrack

internal class SmartisaxWebRtcRuntime private constructor() {
    internal interface FrameProvider {
        @Throws(IOException::class)
        fun capture(): Bitmap?

        fun displaySize(): Point?
    }

    internal fun interface InputHandler {
        @Throws(IOException::class, JSONException::class)
        fun handle(payload: JSONObject?): JSONObject?
    }

    private interface FactoryRuntime {
        fun initialize(context: Context?)
    }

    private interface PeerConnectionRuntime {
        @Throws(JSONException::class, IOException::class)
        fun answer(remoteSdp: String): NativeAnswer
    }

    private interface SdpWaitRuntime {
        @Throws(IOException::class)
        fun await(label: String)
    }

    private interface DataChannelRuntime {
        @Throws(JSONException::class)
        fun inputJson(): JSONObject

        fun closeDataChannel()
    }

    private interface SessionRuntime {
        @Throws(JSONException::class)
        fun sessionJson(now: Long): JSONObject

        fun close()
    }

    private object AndroidFactoryRuntime : FactoryRuntime {
        override fun initialize(context: Context?) {
            val options =
                PeerConnectionFactory.InitializationOptions
                    .builder(context!!.applicationContext)
                    .setEnableInternalTracer(false)
                    .setFieldTrials("WebRTC-H264HighProfile/Enabled/")
                    .setNativeLibraryName("jingle_peerconnection_so")
                    .createInitializationOptions()
            PeerConnectionFactory.initialize(options)
            eglBase = EglBase.create()
            val factoryOptions = PeerConnectionFactory.Options()
            factoryOptions.disableEncryption = false
            factoryOptions.disableNetworkMonitor = false
            factory =
                PeerConnectionFactory
                    .builder()
                    .setOptions(factoryOptions)
                    .setVideoEncoderFactory(
                        DefaultVideoEncoderFactory(
                            eglBase!!.eglBaseContext,
                            true,
                            true,
                        ),
                    )
                    .setVideoDecoderFactory(DefaultVideoDecoderFactory(eglBase!!.eglBaseContext))
                    .createPeerConnectionFactory()
        }
    }

    @Suppress("DEPRECATION")
    private class ProjectionDisplayGuard private constructor(reasonValue: String?) {
        private val policy = DISPLAY_WAKE_POLICY
        private val reason = if (reasonValue.isNullOrEmpty()) "webrtc-session" else reasonValue
        private val acquiredElapsedMs = SystemClock.elapsedRealtime()
        private var releasedElapsedMs = 0L
        private var wakeLock: PowerManager.WakeLock? = null
        private var acquired = false
        private var error = ""

        fun release() {
            releasedElapsedMs = SystemClock.elapsedRealtime()
            val lock = wakeLock ?: return
            try {
                if (lock.isHeld) {
                    lock.release()
                }
            } catch (runtimeError: RuntimeException) {
                error = runtimeError.toString()
            } finally {
                wakeLock = null
            }
        }

        @Throws(JSONException::class)
        fun toJson(): JSONObject {
            val json = JSONObject()
            json.put("policy", policy)
            json.put("reason", reason)
            json.put("acquired", acquired)
            json.put("held", wakeLock?.isHeld == true)
            json.put("acquiredElapsedMs", acquiredElapsedMs)
            json.put("releasedElapsedMs", releasedElapsedMs)
            json.put("error", error)
            return json
        }

        companion object {
            fun acquire(
                context: Context?,
                reason: String?,
            ): ProjectionDisplayGuard {
                val guard = ProjectionDisplayGuard(reason)
                try {
                    val powerManager =
                        context!!.getSystemService(Context.POWER_SERVICE) as? PowerManager
                    if (powerManager == null) {
                        guard.error = "power_manager_unavailable"
                        return guard
                    }
                    val lock =
                        powerManager.newWakeLock(
                            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                                PowerManager.ACQUIRE_CAUSES_WAKEUP or
                                PowerManager.ON_AFTER_RELEASE,
                            "Smartisax:PortalWebRtc",
                        )
                    lock.setReferenceCounted(false)
                    lock.acquire(SESSION_TTL_MS + 30000L)
                    guard.wakeLock = lock
                    guard.acquired = lock.isHeld
                } catch (runtimeError: RuntimeException) {
                    guard.error = runtimeError.toString()
                }
                return guard
            }
        }
    }

    private data class NativeAnswer(
        val sdp: String,
        val iceGatheringState: String,
        val candidates: JSONArray,
    )

    companion object {
        private val LOCK = Any()
        private const val MAX_SESSIONS = 2
        private const val SESSION_TTL_MS = 10 * 60 * 1000L
        private const val MIN_FRAME_WIDTH = 240
        private const val MAX_FRAME_WIDTH = 1080
        private const val MIN_FRAME_FPS = 1
        private const val MAX_FRAME_FPS = 90
        private const val DEFAULT_FRAME_WIDTH_PORTRAIT = 1080
        private const val DEFAULT_FRAME_HEIGHT_PORTRAIT = 1170
        private const val DEFAULT_FRAME_WIDTH_LANDSCAPE = 1080
        private const val DEFAULT_FRAME_FPS = 60
        private const val PRESENTATION_TRANSPORT_MAX_FPS = 60
        private const val BITRATE_MIN_BPS = 250000
        private const val BITRATE_MAX_BPS = 18000000
        private const val ENCODER_BURST_MIN_VIDEO_BITRATE_BPS = 4000000
        private const val ENCODER_BURST_TARGET_VIDEO_BITRATE_BPS = 8000000
        private const val ENCODER_BURST_MAX_VIDEO_BITRATE_BPS = 9000000
        private const val RVFC_TAIL_60HZ_TARGET_VIDEO_BITRATE_BPS = 7000000
        private const val RVFC_TAIL_60HZ_MAX_VIDEO_BITRATE_BPS = 7000000
        private const val RVFC_TAIL_60HZ_SENDER_MAX_FRAMERATE = 59
        private const val PACED_90_MIN_VIDEO_BITRATE_BPS = ENCODER_BURST_MIN_VIDEO_BITRATE_BPS
        private const val PACED_90_TARGET_VIDEO_BITRATE_BPS =
            ENCODER_BURST_TARGET_VIDEO_BITRATE_BPS
        private const val PACED_90_MAX_VIDEO_BITRATE_BPS = ENCODER_BURST_MAX_VIDEO_BITRATE_BPS
        private const val DEFAULT_MIN_VIDEO_BITRATE_BPS = ENCODER_BURST_MIN_VIDEO_BITRATE_BPS
        private const val DEFAULT_TARGET_VIDEO_BITRATE_BPS =
            ENCODER_BURST_TARGET_VIDEO_BITRATE_BPS
        private const val DEFAULT_MAX_VIDEO_BITRATE_BPS = ENCODER_BURST_MAX_VIDEO_BITRATE_BPS
        private const val BITRATE_POLICY =
            "runtime-tuning+presentation-transport-pacing+encoder-transport-burst-clamp+rvfc-media-tail-60hz-window"
        private const val TRANSPORT_PACING_POLICY =
            "virtualdisplay-60fps-presentation-paced-90hz-input"
        private const val ENCODER_TRANSPORT_BURST_POLICY =
            "1080p60-target-window-bitrate+late-start-frame-pump+maintain-framerate-sender"
        private const val MEDIA_CALLBACK_TAIL_POLICY =
            "1080p60-rvfc-media-callback-tail-dephase+sender-59fps+7mbps-window+full-frame-forceFrame-spacing"
        private const val CAPTURE_BACKEND_AUTO = "projection-auto"
        private const val CAPTURE_BACKEND_PROJECTION = "projection-texture"
        private const val CAPTURE_BACKEND_BITMAP = "bitmap-i420"
        private const val DISPLAY_WAKE_POLICY = "webrtc-session-screen-wake-lock"
        private const val PROJECTION_MAX_PENDING_CONTINUITY_FRAMES = 1
        private const val PROJECTION_FORCE_FRAME_EARLY_MARGIN_MS = 1L
        private const val PROJECTION_INPUT_BOOST_MIN_INTERVAL_DIVISOR = 2L
        private const val PROJECTION_INPUT_BOOST_BURST_MAX_FRAMES = 4
        private const val PRESENTATION_TAIL_CADENCE_POLICY =
            "marker-visible-tail-presentation-cadence+full-frame-spacing-after-draw-urgent+rvfc-media-callback-tail-dephase"
        private const val LATENCY_MODE =
            "latest-frame-only-queue-collapse+dual-phase-input-frame-boost+marker-visible-burst-boost+marker-burst-reschedule-until-accepted+boost-token-retain+60-90hz+event-time-input-priority+receiver-playout-delay-zero+quiet-presentation-surface+canvas-presenter-mode+presentation-transport-pacing+video-primary-roi-probe+raf-touch-photon-detect+marker-draw-synced-capture-boost+draw-urgent-input-frame-boost+encoder-transport-burst-clamp+marker-visible-tail-presentation-cadence+rvfc-media-callback-tail-dephase"
        private const val FRAME_QUEUE_POLICY =
            "skip-forceFrame-when-captured-frame-is-fresh+coalesce-pending-forceFrame-after-input-marker+retain-boost-token-until-captured-frame+input-boost-half-interval-capture+marker-burst-input-priority+marker-burst-reschedule-until-accepted+marker-draw-synced-capture-boost+draw-urgent-bypass-half-interval+marker-tail-full-frame-spacing+virtualdisplay-60fps-presentation-paced-90hz-input+rvfc-tail-full-frame-forceFrame-spacing"
        private val SESSIONS = LinkedHashMap<String, RuntimeSession>()
        private var currentConfig = RuntimeConfig.defaults()
        private var initialized = false
        private var eglBase: EglBase? = null
        private var factory: PeerConnectionFactory? = null

        @JvmStatic
        @Throws(JSONException::class)
        fun statusJson(): JSONObject {
            val config = configSnapshot()
            val json = JSONObject()
            json.put("available", true)
            json.put("backend", "io.github.webrtc-sdk:android")
            json.put("artifactVersion", "125.6422.07")
            json.put("nativeLibrary", "jingle_peerconnection_so")
            json.put("mode", "native-libwebrtc")
            json.put("dtlsSrtp", true)
            json.put("codecPolicy", "latency-first-modern-fallback")
            json.put("codecPreference", "H264,AV1,VP9,H265")
            json.put("codecFallback", "H264")
            json.put("input", "webrtc-datachannel-input")
            json.put("inputChannel", "smartisax-input")
            json.put("inputMoveChannel", "smartisax-input-move")
            json.put(
                "inputMoveStream",
                "touchStart-touchMoveBatch-touchEnd-low-retransmit+event-time-preserving-move-stream",
            )
            json.put(
                "touchPhotonMarker",
                "touch-photon-marker+predictive-status+dual-phase-input-frame-boost+marker-visible-burst-boost+marker-burst-reschedule-until-accepted+marker-draw-synced-capture-boost+draw-urgent-input-frame-boost+boost-token-retain+60-90hz+input-priority-frame+marker-visible-tail-presentation-cadence",
            )
            json.put("ackJitterRepair", "dual-datachannel+compact-move-acks+batched-move-stream")
            json.put(
                "chromePresentationGapRepair",
                "rvfc-marker-prediction+throttled-smoke-logging+dual-phase-input-frame-boost+marker-visible-burst-boost+marker-burst-reschedule-until-accepted+marker-draw-synced-capture-boost+draw-urgent-input-frame-boost+boost-token-retain+60-90hz+receiver-playout-delay-zero+motion-content-hint+rtc-playout-stats+quiet-presentation-surface+raf-mainthread-drift+canvas-presenter-mode+rvfc-vs-raf-vs-canvas+presentation-transport-pacing+video-primary-roi-probe+raf-touch-photon-detect+marker-visible-tail-presentation-cadence+rvfc-media-callback-tail-dephase",
            )
            json.put("displayWakeGuard", DISPLAY_WAKE_POLICY)
            json.put("presentationProbe", "video-primary-roi-probe+raf-touch-photon-detect")
            json.put("refreshRateProfiles", "1080p60+1080p90")
            json.put("transportPacing", TRANSPORT_PACING_POLICY)
            json.put("encoderTransportBurstRepair", ENCODER_TRANSPORT_BURST_POLICY)
            json.put("mediaCallbackTailRepair", MEDIA_CALLBACK_TAIL_POLICY)
            json.put("httpInput", false)
            val framePump = JSONObject()
            framePump.put("widthPortrait", config.frameWidthPortrait)
            framePump.put("heightPortrait", DEFAULT_FRAME_HEIGHT_PORTRAIT)
            framePump.put("widthLandscape", config.frameWidthLandscape)
            framePump.put("fps", config.presentationFps)
            framePump.put("requestedFps", config.fps)
            framePump.put("presentationFps", config.presentationFps)
            framePump.put("transportFps", config.presentationFps)
            framePump.put("inputRefreshHz", config.inputRefreshHz)
            framePump.put("minVideoBitrateBps", config.minBitrateBps)
            framePump.put("targetVideoBitrateBps", config.targetBitrateBps)
            framePump.put("maxVideoBitrateBps", config.maxBitrateBps)
            framePump.put("bitratePolicy", config.bitratePolicy)
            framePump.put("captureBackend", config.captureBackend)
            framePump.put("latency", "low-latency-screencast")
            framePump.put(
                "copyPath",
                "projection-texture avoids Java Bitmap/I420 conversion when available",
            )
            framePump.put("latencyMode", LATENCY_MODE)
            framePump.put("queuePolicy", FRAME_QUEUE_POLICY)
            framePump.put("transportPacing", TRANSPORT_PACING_POLICY)
            framePump.put("encoderTransportBurstRepair", ENCODER_TRANSPORT_BURST_POLICY)
            framePump.put("mediaCallbackTailRepair", MEDIA_CALLBACK_TAIL_POLICY)
            framePump.put("presentationTailCadence", PRESENTATION_TAIL_CADENCE_POLICY)
            framePump.put("senderMinVideoBitrateBps", config.senderMinBitrateBps())
            framePump.put("senderTargetVideoBitrateBps", config.senderTargetBitrateBps())
            framePump.put("senderMaxVideoBitrateBps", config.senderMaxBitrateBps())
            framePump.put("senderMaxFramerate", config.senderMaxFramerate())
            framePump.put("senderDegradationPreference", "MAINTAIN_FRAMERATE")
            framePump.put("framePumpStartPolicy", "late-start-after-local-sdp")
            framePump.put(
                "maxPendingContinuityFrames",
                PROJECTION_MAX_PENDING_CONTINUITY_FRAMES,
            )
            json.put("framePumpDefaults", framePump)
            json.put("runtimeTuning", true)
            json.put("targetMinimum", "1080p60")
            json.put("targetDefault", "1080p90-input-60fps-presentation")
            json.put("runtimeConfig", config.toJson())
            json.put("runtimeConfigLimits", RuntimeConfig.limitsJson())
            synchronized(LOCK) {
                cleanupSessionsLocked(false)
                json.put("initialized", initialized)
                json.put("activeSessions", SESSIONS.size)
                json.put("sessions", sessionsJsonLocked())
            }
            return json
        }

        @JvmStatic
        fun requestInputFrameBoost(reason: String?) {
            synchronized(LOCK) {
                cleanupSessionsLocked(false)
                for (session in SESSIONS.values) {
                    session.requestInputFrameBoost(reason)
                }
            }
        }

        @JvmStatic
        fun requestUrgentInputFrameBoost(reason: String?) {
            synchronized(LOCK) {
                cleanupSessionsLocked(false)
                for (session in SESSIONS.values) {
                    session.requestUrgentInputFrameBoost(reason)
                }
            }
        }

        @JvmStatic
        fun requestInputFrameBoostBurst(
            reason: String?,
            frameCount: Int,
        ) {
            synchronized(LOCK) {
                cleanupSessionsLocked(false)
                for (session in SESSIONS.values) {
                    session.requestInputFrameBoostBurst(reason, frameCount)
                }
            }
        }

        @JvmStatic
        @Throws(JSONException::class)
        fun configJson(): JSONObject {
            val json = JSONObject()
            synchronized(LOCK) {
                cleanupSessionsLocked(false)
                json.put("ok", true)
                json.put("mode", "native-libwebrtc-config")
                json.put("config", currentConfig.toJson())
                json.put("limits", RuntimeConfig.limitsJson())
                json.put("activeSessions", SESSIONS.size)
                json.put("appliesTo", "new-webrtc-sessions")
                json.put("volatile", true)
            }
            return json
        }

        @JvmStatic
        @Throws(JSONException::class)
        fun captureProbeJson(
            context: Context?,
            display: Point?,
        ): JSONObject {
            val json = SmartisaxProjectionCapture.probe(context!!.applicationContext, display)
            json.put("activeRuntimeConfig", configSnapshot().toJson())
            json.put("bitmapFallback", CAPTURE_BACKEND_BITMAP)
            json.put("preferredBackend", CAPTURE_BACKEND_PROJECTION)
            json.put("autoBackend", CAPTURE_BACKEND_AUTO)
            return json
        }

        @JvmStatic
        @Throws(JSONException::class)
        fun updateConfig(body: JSONObject?): JSONObject {
            var source = body?.optJSONObject("config")
            if (source == null) {
                source = body ?: JSONObject()
            }
            val json = JSONObject()
            synchronized(LOCK) {
                cleanupSessionsLocked(false)
                val before = currentConfig
                val after = RuntimeConfig.fromJson(source, before)
                currentConfig = after
                json.put("ok", true)
                json.put("mode", "native-libwebrtc-config")
                json.put("before", before.toJson())
                json.put("config", after.toJson())
                json.put("limits", RuntimeConfig.limitsJson())
                json.put("changed", !before.equalsConfig(after))
                json.put("activeSessions", SESSIONS.size)
                json.put("appliesTo", "new-webrtc-sessions")
                json.put("volatile", true)
            }
            return json
        }

        @JvmStatic
        @Throws(JSONException::class)
        fun closeSessions(body: JSONObject?): JSONObject {
            val requestedId = body?.optString("sessionId", "") ?: ""
            var closed = 0
            synchronized(LOCK) {
                val before = SESSIONS.size
                if (requestedId.isEmpty() || requestedId == "all") {
                    val iterator = SESSIONS.entries.iterator()
                    while (iterator.hasNext()) {
                        iterator.next().value.close()
                        iterator.remove()
                        closed += 1
                    }
                } else {
                    val session = SESSIONS.remove(requestedId)
                    if (session != null) {
                        session.close()
                        closed = 1
                    }
                }
                val json = JSONObject()
                json.put("ok", true)
                json.put("mode", "native-libwebrtc-close")
                json.put("requestedSessionId", requestedId)
                json.put("before", before)
                json.put("closed", closed)
                json.put("activeSessions", SESSIONS.size)
                json.put("sessions", sessionsJsonLocked())
                return json
            }
        }

        @JvmStatic
        @Throws(JSONException::class, IOException::class)
        fun answer(
            context: Context?,
            frameProvider: FrameProvider?,
            inputHandler: InputHandler?,
            body: JSONObject?,
        ): JSONObject {
            val type = body!!.optString("type", "")
            val sdp = body.optString("sdp", "")
            if (!type.equals("offer", ignoreCase = true) || sdp.isEmpty()) {
                val error = JSONObject()
                error.put("ok", false)
                error.put("mode", "native-libwebrtc-answer")
                error.put("error", "missing_offer_sdp")
                return error
            }
            val started = SystemClock.elapsedRealtime()
            ensureInitialized(context)
            cleanupSessions(false)
            val config = configSnapshot()
            val session =
                RuntimeSession(
                    context!!.applicationContext,
                    frameProvider,
                    inputHandler,
                    config,
                )
            val nativeAnswer = session.answer(sdp)
            synchronized(LOCK) {
                SESSIONS[session.id] = session
                cleanupSessionsLocked(false)
            }
            val json = JSONObject()
            json.put("ok", true)
            json.put("mode", "native-libwebrtc-answer")
            json.put("nativeWebRtcRuntime", true)
            json.put("dtlsSrtp", true)
            json.put("srtp", true)
            json.put("ice", "host-candidates-no-stun-direct-lan")
            json.put("sessionId", session.id)
            json.put("elapsedMs", SystemClock.elapsedRealtime() - started)
            json.put("offerType", type)
            json.put("offerSdpBytes", sdp.length)
            json.put("answerSdpBytes", nativeAnswer.sdp.length)
            json.put("selectedCodec", selectedVideoCodec(nativeAnswer.sdp))
            json.put("iceGatheringState", nativeAnswer.iceGatheringState)
            json.put("iceCandidates", nativeAnswer.candidates)
            json.put("localCandidateCount", nativeAnswer.candidates.length())
            json.put("framePump", session.framePumpJson())
            json.put("bitrate", session.bitrateJson())
            json.put("runtimeConfig", config.toJson())
            json.put("input", "webrtc-datachannel-input")
            json.put("inputChannel", "smartisax-input")
            json.put("httpInput", false)
            val answerJson = JSONObject()
            answerJson.put("type", "answer")
            answerJson.put("sdp", nativeAnswer.sdp)
            json.put("answer", answerJson)
            return json
        }

        private fun configSnapshot(): RuntimeConfig = synchronized(LOCK) { currentConfig }

        private fun ensureInitialized(context: Context?) {
            ensureInitialized(context, AndroidFactoryRuntime)
        }

        private fun ensureInitialized(
            context: Context?,
            runtime: FactoryRuntime,
        ) {
            synchronized(LOCK) {
                if (initialized) {
                    return
                }
                runtime.initialize(context)
                initialized = true
            }
        }

        private fun cleanupSessions(force: Boolean) {
            synchronized(LOCK) {
                cleanupSessionsLocked(force)
            }
        }

        private fun cleanupSessionsLocked(force: Boolean) {
            val now = SystemClock.elapsedRealtime()
            val iterator = SESSIONS.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (force || now - entry.value.createdElapsedMs > SESSION_TTL_MS) {
                    entry.value.close()
                    iterator.remove()
                }
            }
            while (SESSIONS.size > MAX_SESSIONS) {
                val oldest = SESSIONS.entries.iterator()
                if (!oldest.hasNext()) {
                    break
                }
                oldest.next().value.close()
                oldest.remove()
            }
        }

        private fun optIntAny(
            json: JSONObject?,
            fallback: Int,
            vararg keys: String,
        ): Int {
            if (json == null) {
                return fallback
            }
            for (key in keys) {
                if (json.has(key)) {
                    return json.optInt(key, fallback)
                }
            }
            return fallback
        }

        private fun optStringAny(
            json: JSONObject?,
            fallback: String,
            vararg keys: String,
        ): String {
            if (json == null) {
                return fallback
            }
            for (key in keys) {
                if (json.has(key)) {
                    return json.optString(key, fallback)
                }
            }
            return fallback
        }

        private fun normalizeCaptureBackend(value: String?): String {
            return if (
                value == CAPTURE_BACKEND_PROJECTION ||
                    value == CAPTURE_BACKEND_BITMAP ||
                    value == CAPTURE_BACKEND_AUTO
            ) {
                value
            } else {
                CAPTURE_BACKEND_AUTO
            }
        }

        private fun clampValue(
            value: Int,
            min: Int,
            max: Int,
        ): Int = kotlin.math.max(min, kotlin.math.min(max, value))

        private fun readableArgb8888(source: Bitmap): Bitmap {
            if (source.config == Bitmap.Config.ARGB_8888) {
                return source
            }
            return source.copy(Bitmap.Config.ARGB_8888, false)
                ?: throw IllegalStateException("bitmap_copy_argb8888_returned_null")
        }

        private fun bitmapToI420(bitmap: Bitmap): JavaI420Buffer {
            val width = even(bitmap.width)
            val height = even(bitmap.height)
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            val buffer = JavaI420Buffer.allocate(width, height)
            val yPlane = buffer.dataY
            val uPlane = buffer.dataU
            val vPlane = buffer.dataV
            val strideY = buffer.strideY
            val strideU = buffer.strideU
            val strideV = buffer.strideV
            for (y in 0 until height) {
                val row = y * width
                for (x in 0 until width) {
                    val color = pixels[row + x]
                    val red = color shr 16 and 0xff
                    val green = color shr 8 and 0xff
                    val blue = color and 0xff
                    yPlane.put(
                        y * strideY + x,
                        clamp(((66 * red + 129 * green + 25 * blue + 128) shr 8) + 16)
                            .toByte(),
                    )
                }
            }
            var y = 0
            while (y < height) {
                var x = 0
                while (x < width) {
                    var redSum = 0
                    var greenSum = 0
                    var blueSum = 0
                    for (dy in 0 until 2) {
                        for (dx in 0 until 2) {
                            val color = pixels[(y + dy) * width + x + dx]
                            redSum += color shr 16 and 0xff
                            greenSum += color shr 8 and 0xff
                            blueSum += color and 0xff
                        }
                    }
                    val red = redSum shr 2
                    val green = greenSum shr 2
                    val blue = blueSum shr 2
                    val u = ((-38 * red - 74 * green + 112 * blue + 128) shr 8) + 128
                    val v = ((112 * red - 94 * green - 18 * blue + 128) shr 8) + 128
                    val uvX = x shr 1
                    val uvY = y shr 1
                    uPlane.put(uvY * strideU + uvX, clamp(u).toByte())
                    vPlane.put(uvY * strideV + uvX, clamp(v).toByte())
                    x += 2
                }
                y += 2
            }
            return buffer
        }

        @Throws(JSONException::class)
        private fun candidatesJson(candidates: List<IceCandidate>): JSONArray {
            val array = JSONArray()
            synchronized(candidates) {
                for (candidate in candidates) {
                    val json = JSONObject()
                    json.put("sdpMid", candidate.sdpMid)
                    json.put("sdpMLineIndex", candidate.sdpMLineIndex)
                    json.put("candidate", candidate.sdp)
                    array.put(json)
                }
            }
            return array
        }

        @Throws(JSONException::class)
        private fun sessionsJsonLocked(): JSONArray {
            val array = JSONArray()
            val now = SystemClock.elapsedRealtime()
            for (session in SESSIONS.values) {
                array.put(session.sessionJson(now))
            }
            return array
        }

        private fun selectedVideoCodec(sdp: String?): String {
            if (sdp == null) {
                return ""
            }
            var videoLine = ""
            val rtpmap = LinkedHashMap<String, String>()
            for (line in sdp.split(Regex("\\r?\\n"))) {
                if (line.startsWith("m=video ")) {
                    videoLine = line
                } else if (line.startsWith("a=rtpmap:")) {
                    val space = line.indexOf(' ')
                    if (space > 9) {
                        val payload = line.substring(9, space)
                        val codec = line.substring(space + 1)
                        val slash = codec.indexOf('/')
                        rtpmap[payload] = if (slash >= 0) codec.substring(0, slash) else codec
                    }
                }
            }
            if (videoLine.isEmpty()) {
                return ""
            }
            val parts = videoLine.split(Regex("\\s+"))
            return if (parts.size > 3) rtpmap.getOrDefault(parts[3], "") else ""
        }

        private fun even(value: Int): Int = kotlin.math.max(2, value and 1.inv())

        private fun clamp(value: Int): Int = kotlin.math.max(0, kotlin.math.min(255, value))
    }

    private class RuntimeSession(
        val context: Context?,
        val frameProvider: FrameProvider?,
        val inputHandler: InputHandler?,
        val config: RuntimeConfig,
    ) : PeerConnectionRuntime, SessionRuntime {
        val id: String = UUID.randomUUID().toString()
        val createdElapsedMs: Long = SystemClock.elapsedRealtime()
        private val candidates: MutableList<IceCandidate> =
            Collections.synchronizedList(ArrayList())
        private var peerObserver: PeerObserver? = null
        private var peerConnection: PeerConnection? = null
        private var videoSource: VideoSource? = null
        private var videoTrack: VideoTrack? = null
        private var videoSender: RtpSender? = null
        private var framePump: CapturePump? = null
        private var displayGuard: ProjectionDisplayGuard? = null
        private var videoBitratePolicy = config.bitratePolicy
        private var videoBitrateStage = ""
        private var videoBitrateError = ""
        private var videoBitrateEncodingCount = 0
        private var videoSenderMinBitrateBps = 0
        private var videoSenderTargetBitrateBps = 0
        private var videoSenderMaxBitrateBps = 0
        private var videoSenderMaxFramerate = 0
        private var videoSenderDegradationPreference = ""
        private var videoBitrateApplied = false

        @Throws(JSONException::class, IOException::class)
        override fun answer(remoteSdp: String): NativeAnswer {
            try {
                val configuration =
                    PeerConnection.RTCConfiguration(
                        Collections.emptyList<PeerConnection.IceServer>(),
                    )
                configuration.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
                configuration.bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
                configuration.rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE
                configuration.tcpCandidatePolicy = PeerConnection.TcpCandidatePolicy.DISABLED
                configuration.continualGatheringPolicy =
                    PeerConnection.ContinualGatheringPolicy.GATHER_ONCE
                configuration.iceTransportsType = PeerConnection.IceTransportsType.ALL
                configuration.candidateNetworkPolicy = PeerConnection.CandidateNetworkPolicy.ALL
                configuration.keyType = PeerConnection.KeyType.ECDSA
                val observer = PeerObserver(candidates, inputHandler)
                peerObserver = observer
                val peer = factory!!.createPeerConnection(configuration, observer)
                    ?: throw IOException("create_peer_connection_failed")
                peerConnection = peer
                val source = factory!!.createVideoSource(true)
                videoSource = source
                source.setIsScreencast(true)
                val display = frameProvider!!.displaySize()
                source.adaptOutputFormat(
                    config.targetWidth(display),
                    config.targetHeight(display),
                    config.videoFps(),
                )
                val track = factory!!.createVideoTrack("smartisax-r2-screen", source)
                videoTrack = track
                track.setEnabled(true)
                videoSender = peer.addTrack(track, Collections.singletonList("smartisax-screen"))
                applyVideoSenderParameters("after-addTrack")
                awaitSetRemote(SessionDescription(SessionDescription.Type.OFFER, remoteSdp))
                val nativeAnswer = awaitCreateAnswer()
                awaitSetLocal(nativeAnswer)
                applyVideoSenderParameters("after-setLocal")
                observer.awaitIceComplete(2200)
                val local = peer.localDescription
                val sdp = local?.description ?: nativeAnswer.description
                displayGuard = ProjectionDisplayGuard.acquire(context, "webrtc-session")
                startFramePump(source.capturerObserver)
                return NativeAnswer(sdp, observer.iceGatheringState(), candidatesJson(candidates))
            } catch (jsonError: JSONException) {
                close()
                throw jsonError
            } catch (ioError: IOException) {
                close()
                throw ioError
            } catch (runtimeError: RuntimeException) {
                close()
                throw runtimeError
            }
        }

        @Throws(JSONException::class)
        fun framePumpJson(): JSONObject {
            val json = JSONObject()
            val pump = framePump
            if (pump == null) {
                json.put("running", false)
                return json
            }
            json.put("running", pump.running())
            json.put("backend", pump.backend())
            json.put("copyPath", pump.copyPath())
            json.put("width", pump.width())
            json.put("height", pump.height())
            json.put("fps", pump.fps())
            json.put("requestedFps", config.fps)
            json.put("presentationFps", config.presentationFps)
            json.put("transportFps", config.presentationFps)
            json.put("inputRefreshHz", config.inputRefreshHz)
            json.put("capturedFrames", pump.capturedFrames())
            json.put("lastError", pump.lastError())
            json.put("startedElapsedMs", pump.startedElapsedMs())
            json.put("lastFrameElapsedMs", pump.lastFrameElapsedMs())
            json.put("fallbackError", pump.fallbackError())
            json.put(
                "displayWakeGuard",
                displayGuard?.toJson() ?: JSONObject.NULL,
            )
            if (pump is ProjectionTextureFramePump) {
                json.put("continuityMode", pump.continuityMode())
                json.put("latencyMode", pump.latencyMode())
                json.put("queuePolicy", pump.queuePolicy())
                json.put("maxPendingContinuityFrames", pump.maxPendingContinuityFrames())
                json.put("sourceFrames", pump.sourceFrames())
                json.put("droppedFrames", pump.droppedFrames())
                json.put("continuityFrameRequests", pump.continuityFrameRequests())
                json.put("continuityFrameSkips", pump.continuityFrameSkips())
                json.put("continuityFrames", pump.continuityFrames())
                json.put("inputFrameBoostRequests", pump.inputFrameBoostRequests())
                json.put("inputFrameBoostSkips", pump.inputFrameBoostSkips())
                json.put("inputFrameBoostFrames", pump.inputFrameBoostFrames())
                json.put("inputFrameBoostUrgentRequests", pump.inputFrameBoostUrgentRequests())
                json.put("inputFrameBoostUrgentSkips", pump.inputFrameBoostUrgentSkips())
                json.put("inputFrameBoostUrgentFrames", pump.inputFrameBoostUrgentFrames())
                json.put("inputFrameBoostBurstRequests", pump.inputFrameBoostBurstRequests())
                json.put("inputFrameBoostBurstFrames", pump.inputFrameBoostBurstFrames())
                json.put("inputFrameBoostBurstSkips", pump.inputFrameBoostBurstSkips())
                json.put("inputFrameBoostBurstRetries", pump.inputFrameBoostBurstRetries())
                json.put(
                    "inputFrameBoostBurstPendingFrames",
                    pump.inputFrameBoostBurstPendingFrames(),
                )
                json.put(
                    "inputFrameBoostBurstActiveFrames",
                    pump.inputFrameBoostBurstActiveFrames(),
                )
                json.put("inputFrameBoostBurstMaxFrames", pump.inputFrameBoostBurstMaxFrames())
                json.put("inputFrameBoostBurstCadenceMs", pump.inputFrameBoostBurstCadenceMs())
                json.put("mediaCallbackTailRepair", pump.mediaCallbackTailRepair())
                json.put(
                    "mediaCallbackTailFrameSpacingMs",
                    pump.mediaCallbackTailFrameSpacingMs(),
                )
                json.put("presentationTailCadence", pump.presentationTailCadence())
                json.put("inputFrameBoostMinIntervalMs", pump.inputFrameBoostMinIntervalMs())
                json.put("timestampRewriteFrames", pump.timestampRewriteFrames())
                json.put("lastSourceFrameElapsedMs", pump.lastSourceFrameElapsedMs())
                json.put(
                    "lastContinuityFrameRequestElapsedMs",
                    pump.lastContinuityFrameRequestElapsedMs(),
                )
                json.put(
                    "lastContinuityFrameSkipElapsedMs",
                    pump.lastContinuityFrameSkipElapsedMs(),
                )
                json.put("lastContinuityFrameElapsedMs", pump.lastContinuityFrameElapsedMs())
                json.put(
                    "lastInputFrameBoostRequestElapsedMs",
                    pump.lastInputFrameBoostRequestElapsedMs(),
                )
                json.put(
                    "lastInputFrameBoostSkipElapsedMs",
                    pump.lastInputFrameBoostSkipElapsedMs(),
                )
                json.put("lastInputFrameBoostElapsedMs", pump.lastInputFrameBoostElapsedMs())
                json.put(
                    "lastInputFrameBoostUrgentRequestElapsedMs",
                    pump.lastInputFrameBoostUrgentRequestElapsedMs(),
                )
                json.put(
                    "lastInputFrameBoostUrgentSkipElapsedMs",
                    pump.lastInputFrameBoostUrgentSkipElapsedMs(),
                )
                json.put(
                    "lastInputFrameBoostUrgentFrameElapsedMs",
                    pump.lastInputFrameBoostUrgentFrameElapsedMs(),
                )
                json.put(
                    "lastInputFrameBoostBurstRequestElapsedMs",
                    pump.lastInputFrameBoostBurstRequestElapsedMs(),
                )
                json.put(
                    "lastInputFrameBoostBurstFrameElapsedMs",
                    pump.lastInputFrameBoostBurstFrameElapsedMs(),
                )
                json.put(
                    "lastInputFrameBoostBurstRetryElapsedMs",
                    pump.lastInputFrameBoostBurstRetryElapsedMs(),
                )
                json.put("lastTimestampRewriteElapsedMs", pump.lastTimestampRewriteElapsedMs())
            }
            json.put("bitratePolicy", videoBitratePolicy)
            json.put("transportPacing", TRANSPORT_PACING_POLICY)
            json.put("encoderTransportBurstRepair", ENCODER_TRANSPORT_BURST_POLICY)
            json.put("mediaCallbackTailRepair", MEDIA_CALLBACK_TAIL_POLICY)
            json.put("presentationTailCadence", PRESENTATION_TAIL_CADENCE_POLICY)
            json.put("minBitrateBps", config.minBitrateBps)
            json.put("targetBitrateBps", config.targetBitrateBps)
            json.put("maxBitrateBps", config.maxBitrateBps)
            json.put("senderMinBitrateBps", videoSenderMinBitrateBps)
            json.put("senderTargetBitrateBps", videoSenderTargetBitrateBps)
            json.put("senderMaxBitrateBps", videoSenderMaxBitrateBps)
            json.put("senderMaxFramerate", videoSenderMaxFramerate)
            json.put("senderDegradationPreference", videoSenderDegradationPreference)
            json.put("framePumpStartPolicy", "late-start-after-local-sdp")
            json.put("bitrateApplied", videoBitrateApplied)
            json.put("bitrateStage", videoBitrateStage)
            json.put("bitrateError", videoBitrateError)
            json.put("bitrateEncodingCount", videoBitrateEncodingCount)
            json.put("runtimeConfig", config.toJson())
            return json
        }

        @Throws(JSONException::class)
        fun bitrateJson(): JSONObject {
            val json = JSONObject()
            json.put("policy", videoBitratePolicy)
            json.put("minBitrateBps", config.minBitrateBps)
            json.put("targetBitrateBps", config.targetBitrateBps)
            json.put("maxBitrateBps", config.maxBitrateBps)
            json.put("senderMinBitrateBps", videoSenderMinBitrateBps)
            json.put("senderTargetBitrateBps", videoSenderTargetBitrateBps)
            json.put("senderMaxBitrateBps", videoSenderMaxBitrateBps)
            json.put("senderMaxFramerate", videoSenderMaxFramerate)
            json.put("senderDegradationPreference", videoSenderDegradationPreference)
            json.put("encoderTransportBurstRepair", ENCODER_TRANSPORT_BURST_POLICY)
            json.put("mediaCallbackTailRepair", MEDIA_CALLBACK_TAIL_POLICY)
            json.put("framePumpStartPolicy", "late-start-after-local-sdp")
            json.put("maxFramerate", config.senderMaxFramerate())
            json.put("captureFramerate", config.videoFps())
            json.put("requestedFramerate", config.fps)
            json.put("presentationFps", config.presentationFps)
            json.put("inputRefreshHz", config.inputRefreshHz)
            json.put("applied", videoBitrateApplied)
            json.put("stage", videoBitrateStage)
            json.put("encodingCount", videoBitrateEncodingCount)
            json.put("error", videoBitrateError)
            json.put("runtimeConfig", config.toJson())
            return json
        }

        @Throws(JSONException::class)
        override fun sessionJson(now: Long): JSONObject {
            val json = JSONObject()
            json.put("id", id)
            json.put("ageMs", kotlin.math.max(0L, now - createdElapsedMs))
            json.put("hasPeerConnection", peerConnection != null)
            json.put("framePump", framePumpJson())
            json.put("input", peerObserver?.inputJson())
            return json
        }

        override fun close() {
            framePump?.stop()
            framePump = null
            displayGuard?.release()
            displayGuard = null
            peerObserver?.closeDataChannel()
            peerConnection?.close()
            peerConnection?.dispose()
            peerConnection = null
            videoTrack?.dispose()
            videoTrack = null
            videoSource?.dispose()
            videoSource = null
        }

        fun requestInputFrameBoost(reason: String?) {
            (framePump as? ProjectionTextureFramePump)?.requestInputFrameBoost(reason)
        }

        fun requestUrgentInputFrameBoost(reason: String?) {
            (framePump as? ProjectionTextureFramePump)?.requestUrgentInputFrameBoost(reason)
        }

        fun requestInputFrameBoostBurst(
            reason: String?,
            frameCount: Int,
        ) {
            (framePump as? ProjectionTextureFramePump)?.requestInputFrameBoostBurst(
                reason,
                frameCount,
            )
        }

        @Throws(IOException::class)
        private fun startFramePump(observer: CapturerObserver) {
            if (config.captureBackend == CAPTURE_BACKEND_BITMAP) {
                framePump = ScreenFramePump(frameProvider, observer, config, "", "")
                framePump!!.start()
                return
            }
            try {
                framePump = ProjectionTextureFramePump(context, frameProvider, observer, config)
                framePump!!.start()
            } catch (failure: Throwable) {
                if (config.captureBackend == CAPTURE_BACKEND_AUTO) {
                    framePump =
                        ScreenFramePump(
                            frameProvider,
                            observer,
                            config,
                            CAPTURE_BACKEND_PROJECTION,
                            failure.toString(),
                        )
                    framePump!!.start()
                    return
                }
                throw IOException("projection_texture_frame_pump_unavailable", failure)
            }
        }

        @Throws(IOException::class)
        private fun awaitSetRemote(description: SessionDescription) {
            val observer = AwaitSdpObserver()
            peerConnection!!.setRemoteDescription(observer, description)
            observer.await("set_remote_description")
        }

        @Throws(IOException::class)
        private fun awaitCreateAnswer(): SessionDescription {
            val observer = AwaitSdpObserver()
            peerConnection!!.createAnswer(observer, MediaConstraints())
            observer.await("create_answer")
            return observer.description ?: throw IOException("create_answer_returned_null")
        }

        @Throws(IOException::class)
        private fun awaitSetLocal(description: SessionDescription) {
            val observer = AwaitSdpObserver()
            peerConnection!!.setLocalDescription(observer, description)
            observer.await("set_local_description")
        }

        private fun applyVideoSenderParameters(stage: String) {
            videoBitrateStage = stage
            videoBitratePolicy = config.bitratePolicy
            videoBitrateError = ""
            val sender = videoSender
            if (sender == null) {
                videoBitrateApplied = false
                videoBitrateEncodingCount = 0
                videoSenderMinBitrateBps = 0
                videoSenderTargetBitrateBps = 0
                videoSenderMaxBitrateBps = 0
                videoSenderMaxFramerate = 0
                videoSenderDegradationPreference = ""
                videoBitrateError = "video_sender_unavailable"
                return
            }
            try {
                val parameters = sender.parameters
                if (parameters.encodings == null || parameters.encodings.isEmpty()) {
                    videoBitrateApplied = false
                    videoBitrateEncodingCount = 0
                    videoSenderMinBitrateBps = 0
                    videoSenderTargetBitrateBps = 0
                    videoSenderMaxBitrateBps = 0
                    videoSenderMaxFramerate = 0
                    videoSenderDegradationPreference = ""
                    videoBitrateError = "sender_parameters_no_encodings"
                    return
                }
                parameters.degradationPreference =
                    RtpParameters.DegradationPreference.MAINTAIN_FRAMERATE
                videoSenderMinBitrateBps = config.senderMinBitrateBps()
                videoSenderTargetBitrateBps = config.senderTargetBitrateBps()
                videoSenderMaxBitrateBps = config.senderMaxBitrateBps()
                videoSenderMaxFramerate = config.senderMaxFramerate()
                videoSenderDegradationPreference = parameters.degradationPreference.toString()
                videoBitrateEncodingCount = parameters.encodings.size
                for (encoding in parameters.encodings) {
                    if (encoding == null) {
                        continue
                    }
                    encoding.active = true
                    encoding.minBitrateBps = videoSenderMinBitrateBps
                    encoding.maxBitrateBps = videoSenderMaxBitrateBps
                    encoding.maxFramerate = videoSenderMaxFramerate
                }
                videoBitrateApplied = sender.setParameters(parameters)
                if (!videoBitrateApplied) {
                    videoBitrateError = "set_parameters_returned_false"
                }
            } catch (failure: Throwable) {
                videoBitrateApplied = false
                videoBitrateError = failure.toString()
            }
        }
    }

    private class PeerObserver(
        private val candidates: MutableList<IceCandidate>,
        private val inputHandler: InputHandler?,
    ) : PeerConnection.Observer, DataChannelRuntime {
        private val iceComplete = CountDownLatch(1)

        @Volatile
        private var iceGatheringState = ""

        @Volatile
        private var inputChannel: DataChannel? = null

        @Volatile
        private var moveChannel: DataChannel? = null

        @Volatile
        private var inputChannelLabel = ""

        @Volatile
        private var inputChannelState = ""

        @Volatile
        private var moveChannelLabel = ""

        @Volatile
        private var moveChannelState = ""

        @Volatile
        private var lastInputJson = ""

        fun awaitIceComplete(timeoutMs: Long) {
            try {
                iceComplete.await(timeoutMs, TimeUnit.MILLISECONDS)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }

        fun iceGatheringState(): String = iceGatheringState

        @Throws(JSONException::class)
        override fun inputJson(): JSONObject {
            val json = JSONObject()
            json.put("transport", "RTCDataChannel")
            json.put("label", inputChannelLabel)
            json.put("state", inputChannelState)
            json.put("ready", inputChannelState == "OPEN")
            json.put("moveLabel", moveChannelLabel)
            json.put("moveState", moveChannelState)
            json.put("moveReady", moveChannelState == "OPEN")
            json.put(
                "last",
                if (lastInputJson.isEmpty()) JSONObject.NULL else JSONObject(lastInputJson),
            )
            return json
        }

        override fun closeDataChannel() {
            val input = inputChannel
            val move = moveChannel
            inputChannel = null
            moveChannel = null
            inputChannelState = "CLOSED"
            moveChannelState = "CLOSED"
            closeChannel(input)
            closeChannel(move)
        }

        override fun onSignalingChange(state: PeerConnection.SignalingState?) = Unit

        override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) = Unit

        override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit

        override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {
            iceGatheringState = state.toString()
            if (state == PeerConnection.IceGatheringState.COMPLETE) {
                iceComplete.countDown()
            }
        }

        override fun onIceCandidate(candidate: IceCandidate?) {
            if (candidate != null) {
                candidates.add(candidate)
            }
        }

        override fun onIceCandidatesRemoved(removed: Array<out IceCandidate>?) = Unit

        override fun onAddStream(stream: MediaStream?) = Unit

        override fun onRemoveStream(stream: MediaStream?) = Unit

        @Suppress("DEPRECATION", "DEPRECATION_ERROR")
        override fun onDataChannel(dataChannel: DataChannel?) {
            if (dataChannel == null) {
                return
            }
            val label = safeLabel(dataChannel)
            val isMoveChannel = label.toLowerCase().contains("move")
            if (isMoveChannel) {
                moveChannel = dataChannel
                moveChannelLabel = label
                moveChannelState = dataChannel.state().toString()
            } else {
                inputChannel = dataChannel
                inputChannelLabel = label
                inputChannelState = dataChannel.state().toString()
            }
            dataChannel.registerObserver(
                object : DataChannel.Observer {
                    override fun onBufferedAmountChange(previousAmount: Long) = Unit

                    override fun onStateChange() {
                        updateChannelState(dataChannel)
                    }

                    override fun onMessage(buffer: DataChannel.Buffer?) {
                        handleDataChannelMessage(dataChannel, buffer)
                    }
                },
            )
        }

        override fun onRenegotiationNeeded() = Unit

        override fun onAddTrack(
            receiver: RtpReceiver?,
            streams: Array<out MediaStream>?,
        ) = Unit

        override fun onTrack(transceiver: RtpTransceiver?) = Unit

        private fun handleDataChannelMessage(
            dataChannel: DataChannel,
            buffer: DataChannel.Buffer?,
        ) {
            val ack = JSONObject()
            val receivedElapsedMs = SystemClock.elapsedRealtime()
            try {
                if (buffer == null || buffer.binary) {
                    throw IOException("input_message_must_be_text_json")
                }
                val payload = JSONObject(bufferToString(buffer.data))
                val type = payload.optString("type", "")
                val result =
                    if (type == "ping") {
                        JSONObject()
                            .put("ok", true)
                            .put("type", "ping")
                            .put("transport", "webrtc-datachannel-input")
                    } else if (inputHandler != null) {
                        inputHandler.handle(payload)
                    } else {
                        throw IOException("input_handler_unavailable")
                    }
                ack.put("ok", true)
                ack.put("mode", "webrtc-datachannel-input")
                ack.put("receivedElapsedMs", receivedElapsedMs)
                ack.put("ackElapsedMs", SystemClock.elapsedRealtime())
                if (payload.has("seq")) {
                    ack.put("seq", payload.optLong("seq"))
                }
                if (payload.has("clientElapsedMs")) {
                    ack.put("clientElapsedMs", payload.optDouble("clientElapsedMs"))
                }
                ack.put("type", result!!.optString("type", type))
                ack.put("result", result)
            } catch (failure: Throwable) {
                try {
                    ack.put("ok", false)
                    ack.put("mode", "webrtc-datachannel-input")
                    ack.put("receivedElapsedMs", receivedElapsedMs)
                    ack.put("ackElapsedMs", SystemClock.elapsedRealtime())
                    ack.put("error", failure.toString())
                } catch (_: JSONException) {
                }
            }
            sendAck(dataChannel, ack)
        }

        private fun sendAck(
            dataChannel: DataChannel,
            ack: JSONObject,
        ) {
            lastInputJson = ack.toString()
            try {
                val bytes = ack.toString().toByteArray(StandardCharsets.UTF_8)
                dataChannel.send(DataChannel.Buffer(ByteBuffer.wrap(bytes), false))
            } catch (_: RuntimeException) {
            }
        }

        private fun updateChannelState(dataChannel: DataChannel) {
            val state = dataChannel.state().toString()
            if (dataChannel === moveChannel) {
                moveChannelState = state
            } else if (dataChannel === inputChannel) {
                inputChannelState = state
            }
        }

        companion object {
            private fun closeChannel(channel: DataChannel?) {
                if (channel == null) {
                    return
                }
                try {
                    channel.close()
                } catch (_: RuntimeException) {
                }
                try {
                    channel.unregisterObserver()
                } catch (_: RuntimeException) {
                }
            }

            private fun safeLabel(dataChannel: DataChannel): String {
                return try {
                    dataChannel.label()
                } catch (_: RuntimeException) {
                    ""
                }
            }

            private fun bufferToString(source: ByteBuffer): String {
                val data = source.asReadOnlyBuffer()
                val bytes = ByteArray(data.remaining())
                data.get(bytes)
                return String(bytes, StandardCharsets.UTF_8)
            }
        }
    }

    private class AwaitSdpObserver : SdpObserver, SdpWaitRuntime {
        private val latch = CountDownLatch(1)

        @Volatile
        var description: SessionDescription? = null

        @Volatile
        private var error = ""

        override fun onCreateSuccess(description: SessionDescription?) {
            this.description = description
            latch.countDown()
        }

        override fun onSetSuccess() {
            latch.countDown()
        }

        override fun onCreateFailure(error: String?) {
            this.error = error ?: "create_failure"
            latch.countDown()
        }

        override fun onSetFailure(error: String?) {
            this.error = error ?: "set_failure"
            latch.countDown()
        }

        @Throws(IOException::class)
        override fun await(label: String) {
            try {
                if (!latch.await(4500, TimeUnit.MILLISECONDS)) {
                    throw IOException("${label}_timeout")
                }
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                throw IOException("${label}_interrupted")
            }
            if (error.isNotEmpty()) {
                throw IOException("${label}_$error")
            }
        }
    }

    private interface CapturePump {
        @Throws(IOException::class)
        fun start()

        fun stop()

        fun running(): Boolean

        fun backend(): String

        fun copyPath(): String

        fun width(): Int

        fun height(): Int

        fun fps(): Int

        fun capturedFrames(): Long

        fun startedElapsedMs(): Long

        fun lastFrameElapsedMs(): Long

        fun lastError(): String

        fun fallbackError(): String
    }

    private interface BitmapRuntime : CapturePump

    private interface ProjectionRuntime : CapturePump, VideoSink

    private class ScreenFramePump(
        private val frameProvider: FrameProvider?,
        private val observer: CapturerObserver,
        private val config: RuntimeConfig,
        fallbackFromValue: String?,
        fallbackErrorValue: String?,
    ) : BitmapRuntime, Runnable {
        private val fps = config.videoFps()
        private val fallbackFrom = fallbackFromValue ?: ""
        private val fallbackError = fallbackErrorValue ?: ""
        private val thread = Thread(this, "SmartisaxWebRtcScreenFrames")

        @Volatile
        private var running = false

        @Volatile
        private var width = 360

        @Volatile
        private var height = DEFAULT_FRAME_HEIGHT_PORTRAIT

        @Volatile
        private var capturedFrames = 0L

        @Volatile
        private var startedElapsedMs = 0L

        @Volatile
        private var lastFrameElapsedMs = 0L

        @Volatile
        private var lastError = ""

        override fun start() {
            running = true
            startedElapsedMs = SystemClock.elapsedRealtime()
            observer.onCapturerStarted(true)
            thread.start()
        }

        override fun stop() {
            running = false
            try {
                thread.join(800)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
            observer.onCapturerStopped()
        }

        override fun running(): Boolean = running

        override fun backend(): String =
            if (fallbackFrom.isEmpty()) {
                CAPTURE_BACKEND_BITMAP
            } else {
                "$CAPTURE_BACKEND_BITMAP-fallback"
            }

        override fun copyPath(): String =
            "SurfaceControl Bitmap -> scale -> Bitmap.copy(ARG8888) -> Java ARGB to I420"

        override fun width(): Int = width

        override fun height(): Int = height

        override fun fps(): Int = fps

        override fun capturedFrames(): Long = capturedFrames

        override fun startedElapsedMs(): Long = startedElapsedMs

        override fun lastFrameElapsedMs(): Long = lastFrameElapsedMs

        override fun lastError(): String = lastError

        override fun fallbackError(): String = fallbackError

        override fun run() {
            val intervalMs = 1000L / fps
            while (running) {
                val started = SystemClock.elapsedRealtime()
                try {
                    val source = frameProvider!!.capture()
                    if (source != null) {
                        emit(source)
                    }
                } catch (failure: Throwable) {
                    lastError = failure.toString()
                }
                val elapsed = SystemClock.elapsedRealtime() - started
                val sleep = kotlin.math.max(10L, intervalMs - elapsed)
                try {
                    Thread.sleep(sleep)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return
                }
            }
        }

        @SuppressLint("UseKtx")
        private fun emit(source: Bitmap) {
            val display = frameProvider!!.displaySize()
            val targetWidth = even(config.targetWidth(display))
            val targetHeight = config.targetHeight(display)
            val scaled = Bitmap.createScaledBitmap(source, targetWidth, targetHeight, false)
            val readable = readableArgb8888(scaled)
            try {
                val buffer = bitmapToI420(readable)
                val frame = VideoFrame(buffer, 0, System.nanoTime())
                observer.onFrameCaptured(frame)
                frame.release()
            } finally {
                if (readable !== scaled) {
                    readable.recycle()
                }
                if (scaled !== source) {
                    scaled.recycle()
                }
            }
            width = targetWidth
            height = targetHeight
            capturedFrames += 1
            lastFrameElapsedMs = SystemClock.elapsedRealtime()
            lastError = ""
        }
    }

    private class ProjectionTextureFramePump(
        private val context: Context?,
        private val frameProvider: FrameProvider?,
        private val observer: CapturerObserver,
        private val config: RuntimeConfig,
    ) : ProjectionRuntime {
        private val fps = config.videoFps()
        private val frameIntervalMs = kotlin.math.max(1L, 1000L / kotlin.math.max(1, fps))
        private val width: Int
        private val height: Int

        @Volatile private var running = false
        @Volatile private var observerStarted = false
        @Volatile private var capturedFrames = 0L
        @Volatile private var sourceFrames = 0L
        @Volatile private var droppedFrames = 0L
        @Volatile private var continuityFrameRequests = 0L
        @Volatile private var continuityFrameSkips = 0L
        @Volatile private var continuityFrames = 0L
        @Volatile private var inputFrameBoostRequests = 0L
        @Volatile private var inputFrameBoostSkips = 0L
        @Volatile private var inputFrameBoostFrames = 0L
        @Volatile private var inputFrameBoostUrgentRequests = 0L
        @Volatile private var inputFrameBoostUrgentSkips = 0L
        @Volatile private var inputFrameBoostUrgentFrames = 0L
        @Volatile private var inputFrameBoostBurstRequests = 0L
        @Volatile private var inputFrameBoostBurstSkips = 0L
        @Volatile private var inputFrameBoostBurstFrames = 0L
        @Volatile private var inputFrameBoostBurstRetries = 0L
        @Volatile private var timestampRewriteFrames = 0L
        @Volatile private var startedElapsedMs = 0L
        @Volatile private var lastFrameElapsedMs = 0L
        @Volatile private var lastSourceFrameElapsedMs = 0L
        @Volatile private var lastContinuityFrameRequestElapsedMs = 0L
        @Volatile private var lastContinuityFrameSkipElapsedMs = 0L
        @Volatile private var lastContinuityFrameElapsedMs = 0L
        @Volatile private var lastInputFrameBoostRequestElapsedMs = 0L
        @Volatile private var lastInputFrameBoostSkipElapsedMs = 0L
        @Volatile private var lastInputFrameBoostElapsedMs = 0L
        @Volatile private var lastInputFrameBoostUrgentRequestElapsedMs = 0L
        @Volatile private var lastInputFrameBoostUrgentSkipElapsedMs = 0L
        @Volatile private var lastInputFrameBoostUrgentFrameElapsedMs = 0L
        @Volatile private var lastInputFrameBoostBurstRequestElapsedMs = 0L
        @Volatile private var lastInputFrameBoostBurstFrameElapsedMs = 0L
        @Volatile private var lastInputFrameBoostBurstRetryElapsedMs = 0L
        @Volatile private var lastTimestampRewriteElapsedMs = 0L
        @Volatile private var lastError = ""
        private var mediaProjection: MediaProjection? = null
        private var virtualDisplay: VirtualDisplay? = null
        private var surfaceTextureHelper: SurfaceTextureHelper? = null
        private var surface: Surface? = null
        private var continuityTicker: Runnable? = null
        private var pendingContinuityFrames = 0
        private var pendingInputFrameBoostFrames = 0
        private var pendingUrgentInputFrameBoostFrames = 0
        private var pendingInputFrameBoostBurstFrames = 0
        private var activeInputFrameBoostBurstFrames = 0
        private var inputFrameBoostScheduled = false
        private var inputFrameBoostBurstRetryScheduled = false
        private var inputFrameBoostScheduleToken = 0
        private var inputFrameBoostBurstReason = ""

        init {
            val display = frameProvider!!.displaySize()
            width = config.targetWidth(display)
            height = config.targetHeight(display)
        }

        @Throws(IOException::class)
        override fun start() {
            running = true
            startedElapsedMs = SystemClock.elapsedRealtime()
            try {
                val projection = SmartisaxProjectionCapture.createMediaProjection(context)
                mediaProjection = projection
                val helper =
                    SurfaceTextureHelper.create(
                        "SmartisaxWebRtcProjection",
                        eglBase!!.eglBaseContext,
                    ) ?: throw IOException("surface_texture_helper_create_returned_null")
                surfaceTextureHelper = helper
                helper.setTextureSize(width, height)
                helper.startListening(this)
                val outputSurface = Surface(helper.surfaceTexture)
                surface = outputSurface
                val display =
                    projection.createVirtualDisplay(
                        "SmartisaxWebRtcProjection",
                        width,
                        height,
                        400,
                        3,
                        outputSurface,
                        null,
                        helper.handler,
                    ) ?: throw IOException("projection_create_virtual_display_returned_null")
                virtualDisplay = display
                projection.registerCallback(
                    object : MediaProjection.Callback() {
                        override fun onStop() {
                            running = false
                            lastError = "media_projection_stopped"
                        }
                    },
                    helper.handler,
                )
                observer.onCapturerStarted(true)
                observerStarted = true
                startContinuityTicker()
            } catch (failure: Throwable) {
                lastError = failure.toString()
                stop()
                if (failure is IOException) {
                    throw failure
                }
                throw IOException("projection_texture_start_failed", failure)
            }
        }

        override fun onFrame(frame: VideoFrame?) {
            if (!running || frame == null) {
                return
            }
            val now = SystemClock.elapsedRealtime()
            val continuity = pendingContinuityFrames > 0
            val inputBoost = pendingInputFrameBoostFrames > 0
            val urgentInputBoost = pendingUrgentInputFrameBoostFrames > 0
            val burstInputBoost = activeInputFrameBoostBurstFrames > 0
            sourceFrames += 1
            lastSourceFrameElapsedMs = now
            val minimumFrameSpacingMs =
                if (inputBoost) {
                    if (urgentInputBoost) {
                        0L
                    } else if (burstInputBoost) {
                        markerTailFrameSpacingMs()
                    } else {
                        inputBoostMinimumFrameSpacingMs()
                    }
                } else {
                    continuityForceFrameMinimumSpacingMs()
                }
            if (lastFrameElapsedMs != 0L && now - lastFrameElapsedMs < minimumFrameSpacingMs) {
                droppedFrames += 1
                return
            }
            if (continuity) {
                pendingContinuityFrames -= 1
            }
            if (inputBoost) {
                pendingInputFrameBoostFrames -= 1
                if (urgentInputBoost) {
                    pendingUrgentInputFrameBoostFrames -= 1
                }
                if (activeInputFrameBoostBurstFrames > 0) {
                    activeInputFrameBoostBurstFrames -= 1
                }
            }
            try {
                val outboundFrame = wrapWithFreshTimestamp(frame)
                try {
                    observer.onFrameCaptured(outboundFrame)
                } finally {
                    outboundFrame.release()
                }
                capturedFrames += 1
                lastFrameElapsedMs = now
                if (inputBoost) {
                    inputFrameBoostFrames += 1
                    lastInputFrameBoostElapsedMs = now
                    if (urgentInputBoost) {
                        inputFrameBoostUrgentFrames += 1
                        lastInputFrameBoostUrgentFrameElapsedMs = now
                    }
                    if (burstInputBoost) {
                        inputFrameBoostBurstFrames += 1
                        lastInputFrameBoostBurstFrameElapsedMs = now
                        scheduleNextInputFrameBoostBurst()
                    }
                } else if (continuity) {
                    continuityFrames += 1
                    lastContinuityFrameElapsedMs = now
                }
                lastError = ""
            } catch (failure: Throwable) {
                lastError = failure.toString()
            }
        }

        private fun wrapWithFreshTimestamp(frame: VideoFrame): VideoFrame {
            frame.buffer.retain()
            timestampRewriteFrames += 1
            lastTimestampRewriteElapsedMs = SystemClock.elapsedRealtime()
            return VideoFrame(frame.buffer, frame.rotation, System.nanoTime())
        }

        override fun stop() {
            running = false
            val helper = surfaceTextureHelper
            val handler = helper?.handler
            val ticker = continuityTicker
            if (handler != null && ticker != null) {
                try {
                    handler.removeCallbacks(ticker)
                } catch (_: RuntimeException) {
                }
            }
            if (helper != null) {
                try {
                    helper.stopListening()
                } catch (_: RuntimeException) {
                }
            }
            val display = virtualDisplay
            if (display != null) {
                try {
                    display.release()
                } catch (_: RuntimeException) {
                }
                virtualDisplay = null
            }
            val outputSurface = surface
            if (outputSurface != null) {
                try {
                    outputSurface.release()
                } catch (_: RuntimeException) {
                }
                surface = null
            }
            val projection = mediaProjection
            if (projection != null) {
                try {
                    projection.stop()
                } catch (_: RuntimeException) {
                }
                mediaProjection = null
            }
            if (helper != null) {
                try {
                    helper.dispose()
                } catch (_: RuntimeException) {
                }
                surfaceTextureHelper = null
            }
            if (observerStarted) {
                observerStarted = false
                observer.onCapturerStopped()
            }
        }

        private fun startContinuityTicker() {
            continuityTicker =
                Runnable {
                    if (!running) {
                        return@Runnable
                    }
                    val now = SystemClock.elapsedRealtime()
                    val elapsedSinceFrame =
                        if (lastFrameElapsedMs == 0L) Long.MAX_VALUE else now - lastFrameElapsedMs
                    val minimumForceInterval = continuityForceFrameMinimumSpacingMs()
                    val cadenceMs = mediaCallbackTailFrameSpacingMs()
                    if (pendingContinuityFrames > 0) {
                        val pendingAgeMs =
                            if (lastContinuityFrameRequestElapsedMs == 0L) {
                                0L
                            } else {
                                now - lastContinuityFrameRequestElapsedMs
                            }
                        if (
                            pendingAgeMs <
                            kotlin.math.max(cadenceMs * 2L, cadenceMs + 1L)
                        ) {
                            continuityFrameSkips += 1
                            lastContinuityFrameSkipElapsedMs = now
                            postContinuityTick(cadenceMs)
                            return@Runnable
                        }
                        pendingContinuityFrames = 0
                    }
                    if (elapsedSinceFrame < minimumForceInterval) {
                        continuityFrameSkips += 1
                        lastContinuityFrameSkipElapsedMs = now
                        postContinuityTick(
                            kotlin.math.max(1L, minimumForceInterval - elapsedSinceFrame),
                        )
                        return@Runnable
                    }
                    val helper = surfaceTextureHelper
                    if (helper != null) {
                        try {
                            if (
                                pendingContinuityFrames <
                                PROJECTION_MAX_PENDING_CONTINUITY_FRAMES
                            ) {
                                pendingContinuityFrames += 1
                            }
                            continuityFrameRequests += 1
                            lastContinuityFrameRequestElapsedMs = now
                            helper.forceFrame()
                        } catch (runtimeError: RuntimeException) {
                            lastError = runtimeError.toString()
                            if (pendingContinuityFrames > 0) {
                                pendingContinuityFrames -= 1
                            }
                        }
                    }
                    postContinuityTick(cadenceMs)
                }
            postContinuityTick(mediaCallbackTailFrameSpacingMs())
        }

        fun requestInputFrameBoost(reason: String?) {
            val handler = surfaceTextureHelper?.handler ?: return
            try {
                handler.post { scheduleInputFrameBoost(reason) }
            } catch (runtimeError: RuntimeException) {
                lastError = runtimeError.toString()
            }
        }

        fun requestUrgentInputFrameBoost(reason: String?) {
            val handler = surfaceTextureHelper?.handler ?: return
            try {
                handler.post { scheduleUrgentInputFrameBoost(reason) }
            } catch (runtimeError: RuntimeException) {
                lastError = runtimeError.toString()
            }
        }

        fun requestInputFrameBoostBurst(
            reason: String?,
            frameCount: Int,
        ) {
            val handler = surfaceTextureHelper?.handler ?: return
            try {
                handler.post { scheduleInputFrameBoostBurst(reason, frameCount) }
            } catch (runtimeError: RuntimeException) {
                lastError = runtimeError.toString()
            }
        }

        private fun scheduleInputFrameBoost(reason: String?): Boolean =
            scheduleInputFrameBoost(reason, true)

        private fun scheduleInputFrameBoost(
            reason: String?,
            countSkip: Boolean,
        ): Boolean {
            val helper = surfaceTextureHelper
            if (!running || helper == null) {
                return false
            }
            val now = SystemClock.elapsedRealtime()
            if (pendingInputFrameBoostFrames > 0 || inputFrameBoostScheduled) {
                if (countSkip) {
                    inputFrameBoostSkips += 1
                    lastInputFrameBoostSkipElapsedMs = now
                }
                return false
            }
            if (pendingContinuityFrames > 0) {
                pendingInputFrameBoostFrames += 1
                inputFrameBoostRequests += 1
                lastInputFrameBoostRequestElapsedMs = now
                return true
            }
            val elapsedSinceFrame =
                if (lastFrameElapsedMs == 0L) Long.MAX_VALUE else now - lastFrameElapsedMs
            val minimumForceInterval = inputBoostMinimumFrameSpacingMs()
            val delayMs =
                if (elapsedSinceFrame < minimumForceInterval) {
                    kotlin.math.max(1L, minimumForceInterval - elapsedSinceFrame)
                } else {
                    1L
                }
            inputFrameBoostScheduled = true
            val handler = helper.handler
            return try {
                val scheduleToken = ++inputFrameBoostScheduleToken
                handler.postDelayed(
                    {
                        if (scheduleToken != inputFrameBoostScheduleToken) {
                            return@postDelayed
                        }
                        inputFrameBoostScheduled = false
                        requestInputFrameBoostNow(reason)
                    },
                    delayMs,
                )
                true
            } catch (runtimeError: RuntimeException) {
                inputFrameBoostScheduled = false
                lastError = runtimeError.toString()
                false
            }
        }

        private fun scheduleUrgentInputFrameBoost(reason: String?): Boolean {
            if (!running || surfaceTextureHelper == null) {
                return false
            }
            val now = SystemClock.elapsedRealtime()
            if (pendingInputFrameBoostFrames > 0) {
                if (pendingUrgentInputFrameBoostFrames < pendingInputFrameBoostFrames) {
                    pendingUrgentInputFrameBoostFrames += 1
                    inputFrameBoostUrgentRequests += 1
                    lastInputFrameBoostUrgentRequestElapsedMs = now
                    return true
                }
                inputFrameBoostUrgentSkips += 1
                lastInputFrameBoostUrgentSkipElapsedMs = now
                return false
            }
            if (inputFrameBoostScheduled) {
                inputFrameBoostScheduleToken += 1
                inputFrameBoostScheduled = false
            }
            return requestInputFrameBoostNow(reason, true)
        }

        private fun scheduleInputFrameBoostBurst(
            reason: String?,
            frameCount: Int,
        ) {
            if (!running || surfaceTextureHelper == null) {
                return
            }
            val now = SystemClock.elapsedRealtime()
            val requestedFrames =
                kotlin.math.max(
                    1,
                    kotlin.math.min(PROJECTION_INPUT_BOOST_BURST_MAX_FRAMES, frameCount),
                )
            val burstReason = if (reason.isNullOrEmpty()) "touch-marker-burst" else reason
            pendingInputFrameBoostBurstFrames =
                kotlin.math.max(pendingInputFrameBoostBurstFrames, requestedFrames)
            inputFrameBoostBurstReason = burstReason
            inputFrameBoostBurstRequests += requestedFrames.toLong()
            lastInputFrameBoostBurstRequestElapsedMs = now
            scheduleNextInputFrameBoostBurst(markerTailFrameSpacingMs())
        }

        private fun scheduleNextInputFrameBoostBurst() {
            scheduleNextInputFrameBoostBurst(markerTailFrameSpacingMs())
        }

        private fun scheduleNextInputFrameBoostBurst(delayMs: Long) {
            val helper = surfaceTextureHelper
            if (!running || helper == null || pendingInputFrameBoostBurstFrames <= 0) {
                return
            }
            val handler = helper.handler
            if (delayMs <= 0L) {
                requestNextInputFrameBoostBurst()
                return
            }
            if (inputFrameBoostBurstRetryScheduled) {
                return
            }
            inputFrameBoostBurstRetryScheduled = true
            try {
                handler.postDelayed(
                    {
                        inputFrameBoostBurstRetryScheduled = false
                        if (running) {
                            requestNextInputFrameBoostBurst()
                        }
                    },
                    kotlin.math.max(1L, delayMs),
                )
            } catch (runtimeError: RuntimeException) {
                inputFrameBoostBurstRetryScheduled = false
                inputFrameBoostBurstSkips += 1
                lastInputFrameBoostBurstRetryElapsedMs = SystemClock.elapsedRealtime()
                lastError = runtimeError.toString()
            }
        }

        private fun requestNextInputFrameBoostBurst() {
            if (
                !running ||
                surfaceTextureHelper == null ||
                pendingInputFrameBoostBurstFrames <= 0
            ) {
                return
            }
            val baseReason =
                if (inputFrameBoostBurstReason.isEmpty()) {
                    "touch-marker-burst"
                } else {
                    inputFrameBoostBurstReason
                }
            val accepted = scheduleInputFrameBoost("$baseReason-accepted", false)
            if (accepted) {
                pendingInputFrameBoostBurstFrames -= 1
                activeInputFrameBoostBurstFrames += 1
                return
            }
            inputFrameBoostBurstRetries += 1
            inputFrameBoostBurstSkips += 1
            lastInputFrameBoostBurstRetryElapsedMs = SystemClock.elapsedRealtime()
            scheduleNextInputFrameBoostBurst(markerTailFrameSpacingMs())
        }

        private fun requestInputFrameBoostNow(reason: String?): Boolean =
            requestInputFrameBoostNow(reason, false)

        private fun requestInputFrameBoostNow(
            @Suppress("UNUSED_PARAMETER") reason: String?,
            urgent: Boolean,
        ): Boolean {
            val helper = surfaceTextureHelper
            if (!running || helper == null) {
                return false
            }
            val now = SystemClock.elapsedRealtime()
            if (pendingContinuityFrames >= PROJECTION_MAX_PENDING_CONTINUITY_FRAMES) {
                if (pendingInputFrameBoostFrames == 0) {
                    pendingInputFrameBoostFrames += 1
                    if (urgent) {
                        pendingUrgentInputFrameBoostFrames += 1
                        inputFrameBoostUrgentRequests += 1
                        lastInputFrameBoostUrgentRequestElapsedMs = now
                    }
                    inputFrameBoostRequests += 1
                    lastInputFrameBoostRequestElapsedMs = now
                    return true
                }
                inputFrameBoostSkips += 1
                lastInputFrameBoostSkipElapsedMs = now
                if (urgent) {
                    inputFrameBoostUrgentSkips += 1
                    lastInputFrameBoostUrgentSkipElapsedMs = now
                }
                return false
            }
            return try {
                pendingContinuityFrames += 1
                pendingInputFrameBoostFrames += 1
                if (urgent) {
                    pendingUrgentInputFrameBoostFrames += 1
                    inputFrameBoostUrgentRequests += 1
                    lastInputFrameBoostUrgentRequestElapsedMs = now
                }
                inputFrameBoostRequests += 1
                continuityFrameRequests += 1
                lastInputFrameBoostRequestElapsedMs = now
                lastContinuityFrameRequestElapsedMs = now
                helper.forceFrame()
                true
            } catch (runtimeError: RuntimeException) {
                lastError = runtimeError.toString()
                if (pendingContinuityFrames > 0) pendingContinuityFrames -= 1
                if (pendingInputFrameBoostFrames > 0) pendingInputFrameBoostFrames -= 1
                if (urgent && pendingUrgentInputFrameBoostFrames > 0) {
                    pendingUrgentInputFrameBoostFrames -= 1
                }
                if (urgent) {
                    inputFrameBoostUrgentSkips += 1
                    lastInputFrameBoostUrgentSkipElapsedMs = now
                }
                false
            }
        }

        private fun postContinuityTick(delayMs: Long) {
            val handler = surfaceTextureHelper?.handler
            val ticker = continuityTicker
            if (handler == null || ticker == null) {
                return
            }
            try {
                handler.postDelayed(ticker, kotlin.math.max(1L, delayMs))
            } catch (runtimeError: RuntimeException) {
                lastError = runtimeError.toString()
            }
        }

        override fun running(): Boolean = running
        override fun backend(): String = CAPTURE_BACKEND_PROJECTION
        override fun copyPath(): String =
            "MediaProjection VirtualDisplay -> latest-frame-only SurfaceTextureHelper cadence -> fresh-timestamp retained texture frames -> WebRTC encoder"
        fun continuityMode(): String = "surface-texture-helper-latest-frame-only+fresh-texture-timestamps"
        fun latencyMode(): String = LATENCY_MODE
        fun queuePolicy(): String = FRAME_QUEUE_POLICY
        fun presentationTailCadence(): String = PRESENTATION_TAIL_CADENCE_POLICY
        fun maxPendingContinuityFrames(): Int = PROJECTION_MAX_PENDING_CONTINUITY_FRAMES
        override fun width(): Int = width
        override fun height(): Int = height
        override fun fps(): Int = fps
        override fun capturedFrames(): Long = capturedFrames
        fun sourceFrames(): Long = sourceFrames
        fun droppedFrames(): Long = droppedFrames
        fun continuityFrameRequests(): Long = continuityFrameRequests
        fun continuityFrameSkips(): Long = continuityFrameSkips
        fun continuityFrames(): Long = continuityFrames
        fun inputFrameBoostRequests(): Long = inputFrameBoostRequests
        fun inputFrameBoostSkips(): Long = inputFrameBoostSkips
        fun inputFrameBoostFrames(): Long = inputFrameBoostFrames
        fun inputFrameBoostUrgentRequests(): Long = inputFrameBoostUrgentRequests
        fun inputFrameBoostUrgentSkips(): Long = inputFrameBoostUrgentSkips
        fun inputFrameBoostUrgentFrames(): Long = inputFrameBoostUrgentFrames
        fun inputFrameBoostBurstRequests(): Long = inputFrameBoostBurstRequests
        fun inputFrameBoostBurstSkips(): Long = inputFrameBoostBurstSkips
        fun inputFrameBoostBurstFrames(): Long = inputFrameBoostBurstFrames
        fun inputFrameBoostBurstRetries(): Long = inputFrameBoostBurstRetries
        fun inputFrameBoostBurstPendingFrames(): Int = pendingInputFrameBoostBurstFrames
        fun inputFrameBoostBurstActiveFrames(): Int = activeInputFrameBoostBurstFrames
        fun inputFrameBoostBurstMaxFrames(): Int = PROJECTION_INPUT_BOOST_BURST_MAX_FRAMES
        fun inputFrameBoostBurstCadenceMs(): Long = markerTailFrameSpacingMs()
        fun mediaCallbackTailRepair(): String =
            if (config.mediaCallbackTailRepair) MEDIA_CALLBACK_TAIL_POLICY else ""

        fun mediaCallbackTailFrameSpacingMs(): Long {
            if (!config.mediaCallbackTailRepair) {
                return kotlin.math.max(1L, frameIntervalMs)
            }
            return kotlin.math.max(
                1L,
                java.lang.Math.round(1000.0 / kotlin.math.max(1, config.videoFps())),
            )
        }

        fun inputFrameBoostMinIntervalMs(): Long = inputBoostMinimumFrameSpacingMs()
        fun timestampRewriteFrames(): Long = timestampRewriteFrames
        override fun startedElapsedMs(): Long = startedElapsedMs
        override fun lastFrameElapsedMs(): Long = lastFrameElapsedMs
        fun lastSourceFrameElapsedMs(): Long = lastSourceFrameElapsedMs
        fun lastContinuityFrameRequestElapsedMs(): Long = lastContinuityFrameRequestElapsedMs
        fun lastContinuityFrameSkipElapsedMs(): Long = lastContinuityFrameSkipElapsedMs
        fun lastContinuityFrameElapsedMs(): Long = lastContinuityFrameElapsedMs
        fun lastInputFrameBoostRequestElapsedMs(): Long = lastInputFrameBoostRequestElapsedMs
        fun lastInputFrameBoostSkipElapsedMs(): Long = lastInputFrameBoostSkipElapsedMs
        fun lastInputFrameBoostElapsedMs(): Long = lastInputFrameBoostElapsedMs
        fun lastInputFrameBoostUrgentRequestElapsedMs(): Long =
            lastInputFrameBoostUrgentRequestElapsedMs
        fun lastInputFrameBoostUrgentSkipElapsedMs(): Long =
            lastInputFrameBoostUrgentSkipElapsedMs
        fun lastInputFrameBoostUrgentFrameElapsedMs(): Long =
            lastInputFrameBoostUrgentFrameElapsedMs
        fun lastInputFrameBoostBurstRequestElapsedMs(): Long =
            lastInputFrameBoostBurstRequestElapsedMs
        fun lastInputFrameBoostBurstFrameElapsedMs(): Long =
            lastInputFrameBoostBurstFrameElapsedMs
        fun lastInputFrameBoostBurstRetryElapsedMs(): Long =
            lastInputFrameBoostBurstRetryElapsedMs
        fun lastTimestampRewriteElapsedMs(): Long = lastTimestampRewriteElapsedMs
        override fun lastError(): String = lastError
        override fun fallbackError(): String = ""

        private fun inputBoostMinimumFrameSpacingMs(): Long =
            kotlin.math.max(
                1L,
                frameIntervalMs / PROJECTION_INPUT_BOOST_MIN_INTERVAL_DIVISOR,
            )

        private fun continuityForceFrameMinimumSpacingMs(): Long {
            val earlyMargin =
                if (config.mediaCallbackTailRepair) 0L else PROJECTION_FORCE_FRAME_EARLY_MARGIN_MS
            return kotlin.math.max(1L, frameIntervalMs - earlyMargin)
        }

        private fun markerTailFrameSpacingMs(): Long = mediaCallbackTailFrameSpacingMs()
    }

    private class RuntimeConfig(
        frameWidthPortraitValue: Int,
        frameWidthLandscapeValue: Int,
        fpsValue: Int,
        presentationFpsValue: Int,
        inputRefreshHzValue: Int,
        minBitrateBpsValue: Int,
        targetBitrateBpsValue: Int,
        maxBitrateBpsValue: Int,
        captureBackendValue: String?,
    ) {
        val frameWidthPortrait =
            even(clampValue(frameWidthPortraitValue, MIN_FRAME_WIDTH, MAX_FRAME_WIDTH))
        val frameWidthLandscape =
            even(clampValue(frameWidthLandscapeValue, MIN_FRAME_WIDTH, MAX_FRAME_WIDTH))
        val fps = clampValue(fpsValue, MIN_FRAME_FPS, MAX_FRAME_FPS)
        val presentationFps =
            clampValue(
                kotlin.math.min(presentationFpsValue, PRESENTATION_TRANSPORT_MAX_FPS),
                MIN_FRAME_FPS,
                PRESENTATION_TRANSPORT_MAX_FPS,
            )
        val inputRefreshHz =
            clampValue(inputRefreshHzValue, MIN_FRAME_FPS, MAX_FRAME_FPS)
        val minBitrateBps: Int
        val targetBitrateBps: Int
        val maxBitrateBps: Int
        val encoderTransportBurstClamped: Boolean
        val mediaCallbackTailRepair: Boolean
        val bitratePolicy = BITRATE_POLICY
        val captureBackend: String

        init {
            val transportPaced = isTransportPaced(fps, presentationFps, inputRefreshHz)
            var target =
                clampValue(targetBitrateBpsValue, BITRATE_MIN_BPS, BITRATE_MAX_BPS)
            var minimum = clampValue(minBitrateBpsValue, BITRATE_MIN_BPS, BITRATE_MAX_BPS)
            var maximum = clampValue(maxBitrateBpsValue, BITRATE_MIN_BPS, BITRATE_MAX_BPS)
            if (transportPaced) {
                target = kotlin.math.min(target, PACED_90_TARGET_VIDEO_BITRATE_BPS)
                minimum = kotlin.math.min(minimum, PACED_90_MIN_VIDEO_BITRATE_BPS)
                maximum = kotlin.math.min(maximum, PACED_90_MAX_VIDEO_BITRATE_BPS)
            }
            val burstClamped =
                isEncoderTransportBurstClamped(frameWidthPortrait, fps, presentationFps)
            if (burstClamped) {
                target = kotlin.math.min(target, ENCODER_BURST_TARGET_VIDEO_BITRATE_BPS)
                minimum = kotlin.math.min(minimum, ENCODER_BURST_MIN_VIDEO_BITRATE_BPS)
                maximum = kotlin.math.min(maximum, ENCODER_BURST_MAX_VIDEO_BITRATE_BPS)
            }
            val tailRepair =
                isMediaCallbackTailRepair(frameWidthPortrait, fps, presentationFps)
            if (tailRepair) {
                target = kotlin.math.min(target, RVFC_TAIL_60HZ_TARGET_VIDEO_BITRATE_BPS)
                maximum = kotlin.math.min(maximum, RVFC_TAIL_60HZ_MAX_VIDEO_BITRATE_BPS)
            }
            targetBitrateBps = target
            if (minimum > target) minimum = target
            if (maximum < target) maximum = target
            minBitrateBps = minimum
            maxBitrateBps = maximum
            encoderTransportBurstClamped = burstClamped
            mediaCallbackTailRepair = tailRepair
            captureBackend = normalizeCaptureBackend(captureBackendValue)
        }

        @Throws(JSONException::class)
        fun toJson(): JSONObject {
            val json = JSONObject()
            json.put("frameWidthPortrait", frameWidthPortrait)
            json.put("frameWidthLandscape", frameWidthLandscape)
            json.put("widthPortrait", frameWidthPortrait)
            json.put("widthLandscape", frameWidthLandscape)
            json.put("fps", fps)
            json.put("requestedFps", fps)
            json.put("presentationFps", presentationFps)
            json.put("transportFps", presentationFps)
            json.put("inputRefreshHz", inputRefreshHz)
            json.put("minBitrateBps", minBitrateBps)
            json.put("targetBitrateBps", targetBitrateBps)
            json.put("maxBitrateBps", maxBitrateBps)
            json.put("minVideoBitrateBps", minBitrateBps)
            json.put("targetVideoBitrateBps", targetBitrateBps)
            json.put("maxVideoBitrateBps", maxBitrateBps)
            json.put("bitratePolicy", bitratePolicy)
            json.put("captureBackend", captureBackend)
            json.put("transportPacing", TRANSPORT_PACING_POLICY)
            json.put("encoderTransportBurstRepair", ENCODER_TRANSPORT_BURST_POLICY)
            json.put("encoderTransportBurstClamped", encoderTransportBurstClamped)
            json.put("mediaCallbackTailRepair", mediaCallbackTailRepair)
            json.put("mediaCallbackTailPolicy", MEDIA_CALLBACK_TAIL_POLICY)
            json.put(
                "mediaCallbackTailFrameSpacingMs",
                if (mediaCallbackTailRepair) {
                    kotlin.math.max(
                        1L,
                        java.lang.Math.round(1000.0 / kotlin.math.max(1, videoFps())),
                    )
                } else {
                    kotlin.math.max(1L, 1000L / kotlin.math.max(1, videoFps()))
                },
            )
            json.put("senderMinBitrateBps", senderMinBitrateBps())
            json.put("senderTargetBitrateBps", senderTargetBitrateBps())
            json.put("senderMaxBitrateBps", senderMaxBitrateBps())
            json.put("senderMaxFramerate", senderMaxFramerate())
            json.put("senderDegradationPreference", "MAINTAIN_FRAMERATE")
            json.put("framePumpStartPolicy", "late-start-after-local-sdp")
            json.put(
                "presentationTransportPacing",
                isTransportPaced(fps, presentationFps, inputRefreshHz),
            )
            json.put("runtimeTuning", true)
            json.put("maxFrameWidth", MAX_FRAME_WIDTH)
            json.put("maxFps", MAX_FRAME_FPS)
            json.put("maxPresentationFps", PRESENTATION_TRANSPORT_MAX_FPS)
            return json
        }

        fun videoFps(): Int = presentationFps
        fun senderMinBitrateBps(): Int = minBitrateBps
        fun senderTargetBitrateBps(): Int = targetBitrateBps
        fun senderMaxBitrateBps(): Int =
            if (encoderTransportBurstClamped) targetBitrateBps else maxBitrateBps
        fun senderMaxFramerate(): Int =
            if (mediaCallbackTailRepair) RVFC_TAIL_60HZ_SENDER_MAX_FRAMERATE else videoFps()

        fun targetWidth(display: Point?): Int =
            if (
                display != null &&
                display.x > 0 &&
                display.y > 0 &&
                display.x < display.y
            ) {
                frameWidthPortrait
            } else {
                frameWidthLandscape
            }

        fun targetHeight(display: Point?): Int {
            val width = targetWidth(display)
            return if (display != null && display.x > 0 && display.y > 0) {
                even(java.lang.Math.round(width * (display.y / display.x.toFloat())))
            } else {
                DEFAULT_FRAME_HEIGHT_PORTRAIT
            }
        }

        fun equalsConfig(other: RuntimeConfig?): Boolean =
            other != null &&
                frameWidthPortrait == other.frameWidthPortrait &&
                frameWidthLandscape == other.frameWidthLandscape &&
                fps == other.fps &&
                presentationFps == other.presentationFps &&
                inputRefreshHz == other.inputRefreshHz &&
                minBitrateBps == other.minBitrateBps &&
                targetBitrateBps == other.targetBitrateBps &&
                maxBitrateBps == other.maxBitrateBps &&
                encoderTransportBurstClamped == other.encoderTransportBurstClamped &&
                mediaCallbackTailRepair == other.mediaCallbackTailRepair &&
                captureBackend == other.captureBackend

        companion object {
            fun defaults(): RuntimeConfig =
                RuntimeConfig(
                    DEFAULT_FRAME_WIDTH_PORTRAIT,
                    DEFAULT_FRAME_WIDTH_LANDSCAPE,
                    DEFAULT_FRAME_FPS,
                    DEFAULT_FRAME_FPS,
                    DEFAULT_FRAME_FPS,
                    DEFAULT_MIN_VIDEO_BITRATE_BPS,
                    DEFAULT_TARGET_VIDEO_BITRATE_BPS,
                    DEFAULT_MAX_VIDEO_BITRATE_BPS,
                    CAPTURE_BACKEND_AUTO,
                )

            fun fromJson(
                json: JSONObject?,
                fallback: RuntimeConfig?,
            ): RuntimeConfig {
                val base = fallback ?: defaults()
                val requestedFps =
                    optIntAny(json, base.fps, "fps", "frameFps", "requestedFps")
                val inputRefreshHz =
                    optIntAny(
                        json,
                        kotlin.math.max(requestedFps, base.inputRefreshHz),
                        "inputRefreshHz",
                        "refreshHz",
                        "inputHz",
                    )
                val presentationFps =
                    optIntAny(
                        json,
                        defaultPresentationFps(requestedFps),
                        "presentationFps",
                        "transportFps",
                        "captureFps",
                        "sendFps",
                    )
                val target =
                    optIntAny(
                        json,
                        base.targetBitrateBps,
                        "targetBitrateBps",
                        "targetVideoBitrateBps",
                        "bitrateBps",
                        "bitrate",
                    )
                return RuntimeConfig(
                    optIntAny(
                        json,
                        base.frameWidthPortrait,
                        "frameWidthPortrait",
                        "widthPortrait",
                        "width",
                    ),
                    optIntAny(
                        json,
                        base.frameWidthLandscape,
                        "frameWidthLandscape",
                        "widthLandscape",
                    ),
                    requestedFps,
                    presentationFps,
                    inputRefreshHz,
                    optIntAny(
                        json,
                        kotlin.math.min(base.minBitrateBps, target),
                        "minBitrateBps",
                        "minVideoBitrateBps",
                    ),
                    target,
                    optIntAny(
                        json,
                        kotlin.math.max(base.maxBitrateBps, target),
                        "maxBitrateBps",
                        "maxVideoBitrateBps",
                    ),
                    optStringAny(
                        json,
                        base.captureBackend,
                        "captureBackend",
                        "backend",
                        "capture",
                    ),
                )
            }

            @Throws(JSONException::class)
            fun limitsJson(): JSONObject {
                val json = JSONObject()
                json.put("minFrameWidth", MIN_FRAME_WIDTH)
                json.put("maxFrameWidth", MAX_FRAME_WIDTH)
                json.put("minFps", MIN_FRAME_FPS)
                json.put("maxFps", MAX_FRAME_FPS)
                json.put("maxPresentationFps", PRESENTATION_TRANSPORT_MAX_FPS)
                json.put("minBitrateBps", BITRATE_MIN_BPS)
                json.put("maxBitrateBps", BITRATE_MAX_BPS)
                json.put(
                    "encoderTransportBurstMinBitrateBps",
                    ENCODER_BURST_MIN_VIDEO_BITRATE_BPS,
                )
                json.put(
                    "encoderTransportBurstTargetBitrateBps",
                    ENCODER_BURST_TARGET_VIDEO_BITRATE_BPS,
                )
                json.put(
                    "encoderTransportBurstMaxBitrateBps",
                    ENCODER_BURST_MAX_VIDEO_BITRATE_BPS,
                )
                json.put(
                    "mediaCallbackTailTargetBitrateBps",
                    RVFC_TAIL_60HZ_TARGET_VIDEO_BITRATE_BPS,
                )
                json.put(
                    "mediaCallbackTailMaxBitrateBps",
                    RVFC_TAIL_60HZ_MAX_VIDEO_BITRATE_BPS,
                )
                json.put(
                    "mediaCallbackTailSenderMaxFramerate",
                    RVFC_TAIL_60HZ_SENDER_MAX_FRAMERATE,
                )
                json.put("maxResolutionLabel", "1080p")
                json.put("defaultTarget", "1080p90-input-60fps-presentation")
                json.put("minimumTarget", "1080p60")
                json.put("refreshRateProfiles", "1080p60+1080p90")
                json.put("transportPacing", TRANSPORT_PACING_POLICY)
                val captureBackends = JSONArray()
                captureBackends.put(CAPTURE_BACKEND_AUTO)
                captureBackends.put(CAPTURE_BACKEND_PROJECTION)
                captureBackends.put(CAPTURE_BACKEND_BITMAP)
                json.put("captureBackends", captureBackends)
                return json
            }

            private fun defaultPresentationFps(requestedFps: Int): Int =
                kotlin.math.min(
                    clampValue(requestedFps, MIN_FRAME_FPS, MAX_FRAME_FPS),
                    PRESENTATION_TRANSPORT_MAX_FPS,
                )

            private fun isTransportPaced(
                requestedFps: Int,
                presentationFps: Int,
                inputRefreshHz: Int,
            ): Boolean =
                requestedFps > presentationFps || inputRefreshHz > presentationFps

            private fun isEncoderTransportBurstClamped(
                widthPortrait: Int,
                requestedFps: Int,
                presentationFps: Int,
            ): Boolean =
                widthPortrait >= 1080 && requestedFps >= 60 && presentationFps >= 60

            private fun isMediaCallbackTailRepair(
                widthPortrait: Int,
                requestedFps: Int,
                presentationFps: Int,
            ): Boolean =
                widthPortrait >= 1080 && requestedFps == 60 && presentationFps == 60
        }
    }
}
