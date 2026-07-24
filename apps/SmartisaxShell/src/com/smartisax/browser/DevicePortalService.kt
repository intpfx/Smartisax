@file:Suppress(
    "DEPRECATION",
)

package com.smartisax.browser

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Point
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.util.Range
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.lang.reflect.Method
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.Collections
import java.util.Locale
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class DevicePortalService : Service() {
    private interface PortalRuntime {
        fun wallTimeMillis(): Long

        fun elapsedRealtime(): Long

        fun sleep(millis: Long)

        fun nextBytes(bytes: ByteArray)

        fun nextInt(bound: Int): Int

        fun wlanIpv4(): String

        fun isAutoStartEnabled(context: Context): Boolean

        fun setAutoStartEnabled(context: Context, enabled: Boolean)

        fun startService(context: Context, intent: Intent)

        fun stopSelf(service: Service)
    }

    private interface SocketPort {
        @Throws(IOException::class)
        fun newServerSocket(): ServerSocket

        @Throws(IOException::class)
        fun setReuseAddress(socket: ServerSocket, enabled: Boolean)

        @Throws(IOException::class)
        fun bind(socket: ServerSocket, address: InetSocketAddress, backlog: Int)

        @Throws(IOException::class)
        fun accept(socket: ServerSocket): Socket

        @Throws(IOException::class)
        fun setSoTimeout(socket: Socket, timeoutMillis: Int)

        @Throws(IOException::class)
        fun input(socket: Socket): InputStream

        @Throws(IOException::class)
        fun output(socket: Socket): java.io.OutputStream
    }

    private interface ThreadPort {
        fun start(runnable: Runnable, name: String): Thread
    }

    private interface MediaCodecPort {
        fun codecInfos(): Array<MediaCodecInfo>

        fun createCodec(name: String): MediaCodec

        fun createVideoFormat(mime: String, width: Int, height: Int): MediaFormat

        fun setFormatInteger(format: MediaFormat, key: String, value: Int)

        fun configureCodec(codec: MediaCodec, format: MediaFormat, flags: Int)

        fun startCodec(codec: MediaCodec)

        fun newBufferInfo(): MediaCodec.BufferInfo

        fun dequeueInputBuffer(codec: MediaCodec, timeoutUs: Long): Int

        fun inputBuffer(codec: MediaCodec, index: Int): ByteBuffer?

        fun queueInputBuffer(
            codec: MediaCodec,
            index: Int,
            offset: Int,
            size: Int,
            presentationTimeUs: Long,
            flags: Int,
        )

        fun dequeueOutputBuffer(
            codec: MediaCodec,
            info: MediaCodec.BufferInfo,
            timeoutUs: Long,
        ): Int

        fun outputFormat(codec: MediaCodec): MediaFormat

        fun outputBuffer(codec: MediaCodec, index: Int): ByteBuffer?

        fun releaseOutputBuffer(codec: MediaCodec, index: Int, render: Boolean)

        fun formatByteBuffer(format: MediaFormat, key: String): ByteBuffer?

        fun copyBitmap(bitmap: Bitmap, config: Bitmap.Config, mutable: Boolean): Bitmap

        fun createScaledBitmap(
            bitmap: Bitmap,
            width: Int,
            height: Int,
            filter: Boolean,
        ): Bitmap

        fun getBitmapPixels(
            bitmap: Bitmap,
            pixels: IntArray,
            offset: Int,
            stride: Int,
            x: Int,
            y: Int,
            width: Int,
            height: Int,
        )

        fun recycleBitmap(bitmap: Bitmap)

        fun createMuxer(file: File): MediaMuxer

        fun addMuxerTrack(muxer: MediaMuxer, format: MediaFormat): Int

        fun startMuxer(muxer: MediaMuxer)

        fun writeMuxerSample(
            muxer: MediaMuxer,
            track: Int,
            buffer: ByteBuffer,
            info: MediaCodec.BufferInfo,
        )

        fun stopMuxer(muxer: MediaMuxer)

        fun releaseMuxer(muxer: MediaMuxer)
    }

    private interface ProcessAssetPort {
        fun startGetprop(name: String): Process

        fun destroyProcess(process: Process)

        fun cacheDirectory(service: Service): File

        fun createTempFile(prefix: String, suffix: String, directory: File): File

        fun fileLength(file: File): Long

        fun openAsset(service: Service, name: String): InputStream

        fun openFile(file: File): FileInputStream

        fun read(input: InputStream, buffer: ByteArray, offset: Int, length: Int): Int
    }

    private interface ResourceCloser {
        fun closeServerSocket(socket: ServerSocket?)

        fun closeSocket(socket: Socket?)

        fun closeStream(stream: InputStream?)

        fun stopAndReleaseCodec(codec: MediaCodec?)

        fun closeMuxer(state: Mp4MuxerState?)

        fun deleteFile(file: File?)
    }

    private object DefaultPortalRuntime : PortalRuntime {
        private val random = SecureRandom()

        override fun wallTimeMillis(): Long = System.currentTimeMillis()

        override fun elapsedRealtime(): Long = SystemClock.elapsedRealtime()

        override fun sleep(millis: Long) {
            SystemClock.sleep(millis)
        }

        override fun nextBytes(bytes: ByteArray) {
            random.nextBytes(bytes)
        }

        override fun nextInt(bound: Int): Int = random.nextInt(bound)

        override fun wlanIpv4(): String = DevicePortalService.wlanIpv4()

        override fun isAutoStartEnabled(context: Context): Boolean =
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(PREF_AUTO_START, false)

        override fun setAutoStartEnabled(context: Context, enabled: Boolean) {
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(PREF_AUTO_START, enabled)
                .apply()
        }

        override fun startService(context: Context, intent: Intent) {
            context.startService(intent)
        }

        override fun stopSelf(service: Service) {
            service.stopSelf()
        }
    }

    private object DefaultSocketPort : SocketPort {
        override fun newServerSocket(): ServerSocket = ServerSocket()

        override fun setReuseAddress(socket: ServerSocket, enabled: Boolean) {
            socket.reuseAddress = enabled
        }

        override fun bind(socket: ServerSocket, address: InetSocketAddress, backlog: Int) {
            socket.bind(address, backlog)
        }

        override fun accept(socket: ServerSocket): Socket = socket.accept()

        override fun setSoTimeout(socket: Socket, timeoutMillis: Int) {
            socket.soTimeout = timeoutMillis
        }

        override fun input(socket: Socket): InputStream = socket.getInputStream()

        override fun output(socket: Socket): java.io.OutputStream = socket.getOutputStream()
    }

    private object DefaultThreadPort : ThreadPort {
        override fun start(runnable: Runnable, name: String): Thread =
            Thread(runnable, name).also { it.start() }
    }

    private object DefaultMediaCodecPort : MediaCodecPort {
        override fun codecInfos(): Array<MediaCodecInfo> =
            MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos

        override fun createCodec(name: String): MediaCodec = MediaCodec.createByCodecName(name)

        override fun createVideoFormat(mime: String, width: Int, height: Int): MediaFormat =
            MediaFormat.createVideoFormat(mime, width, height)

        override fun setFormatInteger(format: MediaFormat, key: String, value: Int) {
            format.setInteger(key, value)
        }

        override fun configureCodec(codec: MediaCodec, format: MediaFormat, flags: Int) {
            codec.configure(format, null, null, flags)
        }

        override fun startCodec(codec: MediaCodec) {
            codec.start()
        }

        override fun newBufferInfo(): MediaCodec.BufferInfo = MediaCodec.BufferInfo()

        override fun dequeueInputBuffer(codec: MediaCodec, timeoutUs: Long): Int =
            codec.dequeueInputBuffer(timeoutUs)

        override fun inputBuffer(codec: MediaCodec, index: Int): ByteBuffer? =
            codec.getInputBuffer(index)

        override fun queueInputBuffer(
            codec: MediaCodec,
            index: Int,
            offset: Int,
            size: Int,
            presentationTimeUs: Long,
            flags: Int,
        ) {
            codec.queueInputBuffer(index, offset, size, presentationTimeUs, flags)
        }

        override fun dequeueOutputBuffer(
            codec: MediaCodec,
            info: MediaCodec.BufferInfo,
            timeoutUs: Long,
        ): Int = codec.dequeueOutputBuffer(info, timeoutUs)

        override fun outputFormat(codec: MediaCodec): MediaFormat = codec.outputFormat

        override fun outputBuffer(codec: MediaCodec, index: Int): ByteBuffer? =
            codec.getOutputBuffer(index)

        override fun releaseOutputBuffer(codec: MediaCodec, index: Int, render: Boolean) {
            codec.releaseOutputBuffer(index, render)
        }

        override fun formatByteBuffer(format: MediaFormat, key: String): ByteBuffer? =
            format.getByteBuffer(key)

        override fun copyBitmap(
            bitmap: Bitmap,
            config: Bitmap.Config,
            mutable: Boolean,
        ): Bitmap = bitmap.copy(config, mutable)

        override fun createScaledBitmap(
            bitmap: Bitmap,
            width: Int,
            height: Int,
            filter: Boolean,
        ): Bitmap = Bitmap.createScaledBitmap(bitmap, width, height, filter)

        override fun getBitmapPixels(
            bitmap: Bitmap,
            pixels: IntArray,
            offset: Int,
            stride: Int,
            x: Int,
            y: Int,
            width: Int,
            height: Int,
        ) {
            bitmap.getPixels(pixels, offset, stride, x, y, width, height)
        }

        override fun recycleBitmap(bitmap: Bitmap) {
            bitmap.recycle()
        }

        override fun createMuxer(file: File): MediaMuxer =
            MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

        override fun addMuxerTrack(muxer: MediaMuxer, format: MediaFormat): Int =
            muxer.addTrack(format)

        override fun startMuxer(muxer: MediaMuxer) {
            muxer.start()
        }

        override fun writeMuxerSample(
            muxer: MediaMuxer,
            track: Int,
            buffer: ByteBuffer,
            info: MediaCodec.BufferInfo,
        ) {
            muxer.writeSampleData(track, buffer, info)
        }

        override fun stopMuxer(muxer: MediaMuxer) {
            muxer.stop()
        }

        override fun releaseMuxer(muxer: MediaMuxer) {
            muxer.release()
        }
    }

    private object DefaultProcessAssetPort : ProcessAssetPort {
        override fun startGetprop(name: String): Process =
            ProcessBuilder("/system/bin/getprop", name).redirectErrorStream(true).start()

        override fun destroyProcess(process: Process) {
            process.destroy()
        }

        override fun cacheDirectory(service: Service): File = service.cacheDir

        override fun createTempFile(prefix: String, suffix: String, directory: File): File =
            File.createTempFile(prefix, suffix, directory)

        override fun fileLength(file: File): Long = file.length()

        override fun openAsset(service: Service, name: String): InputStream =
            service.assets.open(name)

        override fun openFile(file: File): FileInputStream = FileInputStream(file)

        override fun read(input: InputStream, buffer: ByteArray, offset: Int, length: Int): Int =
            input.read(buffer, offset, length)
    }

    private object DefaultResourceCloser : ResourceCloser {
        override fun closeServerSocket(socket: ServerSocket?) {
            try {
                socket?.close()
            } catch (_: IOException) {
            }
        }

        override fun closeSocket(socket: Socket?) {
            try {
                socket?.close()
            } catch (_: IOException) {
            }
        }

        override fun closeStream(stream: InputStream?) {
            try {
                stream?.close()
            } catch (_: IOException) {
            }
        }

        override fun stopAndReleaseCodec(codec: MediaCodec?) {
            if (codec == null) return
            try {
                codec.stop()
            } catch (_: Exception) {
            }
            try {
                codec.release()
            } catch (_: Exception) {
            }
        }

        override fun closeMuxer(state: Mp4MuxerState?) {
            state?.close()
        }

        override fun deleteFile(file: File?) {
            file?.delete()
        }
    }

    private var portalRuntime: PortalRuntime = DefaultPortalRuntime

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START
        if (ACTION_STOP == action) {
            stopPortal()
            portalRuntime.stopSelf(this)
            return START_NOT_STICKY
        }
        startPortal(intent?.getStringExtra(EXTRA_START_REASON))
        return START_STICKY
    }

    private class RootResult(
        @JvmField val exitCode: Int,
        @JvmField val bytes: ByteArray,
        output: String?,
    ) {
        @JvmField
        val output: String = output ?: ""
    }

    private class HttpRequest private constructor(
        @JvmField val method: String,
        @JvmField val path: String,
        @JvmField val query: String,
        @JvmField val headers: Map<String, String>,
        @JvmField val body: String,
    ) {
        companion object {
            @JvmStatic
            @Throws(IOException::class)
            fun read(input: InputStream): HttpRequest? {
                val reader = BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8))
                val requestLine = reader.readLine()
                if (requestLine.isNullOrEmpty()) return null
                val parts = requestLine.split(" ")
                if (parts.size < 2) return null
                val headers = HashMap<String, String>()
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                    val colon = line.indexOf(':')
                    if (colon <= 0) continue
                    headers[
                        line.substring(0, colon).trim().lowercase(Locale.US)
                    ] = line.substring(colon + 1).trim()
                }
                val length = try {
                    headers["content-length"]?.toInt() ?: 0
                } catch (_: Exception) {
                    0
                }
                val characters = CharArray(Math.max(0, Math.min(length, 65536)))
                var offset = 0
                while (offset < characters.size) {
                    val read = reader.read(characters, offset, characters.size - offset)
                    if (read < 0) break
                    offset += read
                }
                val rawPath = parts[1]
                val queryAt = rawPath.indexOf('?')
                val path = if (queryAt >= 0) rawPath.substring(0, queryAt) else rawPath
                val query = if (queryAt >= 0) rawPath.substring(queryAt + 1) else ""
                return HttpRequest(
                    parts[0].uppercase(Locale.US),
                    path,
                    query,
                    headers,
                    String(characters, 0, offset),
                )
            }
        }
    }

    private class H264EncoderChoice(
        @JvmField val name: String,
        @JvmField val colorFormat: Int,
    )

    private class Mp4MuxerState(
        private val file: File,
        private val mediaCodecPort: MediaCodecPort,
    ) {
        @JvmField
        var muxer: MediaMuxer? = null

        @JvmField
        var track: Int = -1

        @JvmField
        var started: Boolean = false

        @Throws(IOException::class)
        fun start(format: MediaFormat) {
            if (started) return
            val next = mediaCodecPort.createMuxer(file)
            muxer = next
            track = mediaCodecPort.addMuxerTrack(next, format)
            mediaCodecPort.startMuxer(next)
            started = true
        }

        fun close() {
            val current = muxer ?: return
            try {
                if (started) mediaCodecPort.stopMuxer(current)
            } catch (_: Exception) {
            }
            try {
                mediaCodecPort.releaseMuxer(current)
            } catch (_: Exception) {
            }
            muxer = null
            started = false
        }
    }

    private enum class SharedState {
        INSTANCE;

        val lock = Any()

        @Volatile
        var server: PortalServer? = null

        @Volatile
        var lastSnapshot: PortalSnapshot = snapshotStopped("")

        fun snapshotRunning(
            ip: String?,
            port: Int,
            pairingCode: String?,
            successfulPairs: Int,
            startedAtMs: Long,
            lastPairAtMs: Long,
            startReason: String?,
        ): PortalSnapshot = newSnapshot(
            true,
            ip,
            port,
            pairingCode,
            "",
            successfulPairs,
            startedAtMs,
            lastPairAtMs,
            startReason,
        )

        fun snapshotStopped(error: String?): PortalSnapshot = newSnapshot(
            false,
            "",
            0,
            "",
            error,
            0,
            0L,
            0L,
            "",
        )

        private fun newSnapshot(
            running: Boolean,
            ip: String?,
            port: Int,
            pairingCode: String?,
            error: String?,
            successfulPairs: Int,
            startedAtMs: Long,
            lastPairAtMs: Long,
            startReason: String?,
        ): PortalSnapshot {
            val constructor = PortalSnapshot::class.java.getDeclaredConstructor(
                Boolean::class.javaPrimitiveType,
                String::class.java,
                Int::class.javaPrimitiveType,
                String::class.java,
                String::class.java,
                Int::class.javaPrimitiveType,
                Long::class.javaPrimitiveType,
                Long::class.javaPrimitiveType,
                String::class.java,
            )
            constructor.isAccessible = true
            return constructor.newInstance(
                running,
                ip,
                port,
                pairingCode,
                error,
                successfulPairs,
                startedAtMs,
                lastPairAtMs,
                startReason,
            )
        }
    }

    companion object {
        const val ACTION_START: String = "com.smartisax.browser.portal.START"
        const val ACTION_STOP: String = "com.smartisax.browser.portal.STOP"
        const val EXTRA_START_REASON: String =
            "com.smartisax.browser.portal.START_REASON"
        const val PORT: Int = 37601

        private const val PORTAL_VERSION = "0.7.10"
        private const val PORTAL_VARIANT = "v0.agent0.10-finish-target-verify"
        private const val PORTAL_WEBRTC = "native-libwebrtc-dtls-srtp-screen"
        private const val PORTAL_PLAYBACK = "native-webrtc-default"
        private const val PREFS = "smartisax_portal"
        private const val PREF_AUTO_START = "auto_start"
        private const val MAX_BAD_PAIR_ATTEMPTS = 8
        private const val BAD_PAIR_LOCKOUT_MS = 30000L
        @JvmStatic
        fun snapshot(): PortalSnapshot = synchronized(SharedState.INSTANCE.lock) {
            SharedState.INSTANCE.lastSnapshot
        }

        @JvmStatic
        fun isAutoStartEnabled(context: Context): Boolean =
            isAutoStartEnabled(context, DefaultPortalRuntime)

        @JvmStatic
        fun setAutoStartEnabled(context: Context, enabled: Boolean) =
            setAutoStartEnabled(context, enabled, DefaultPortalRuntime)

        @JvmStatic
        fun requestStart(context: Context, reason: String?) =
            requestStart(context, reason, DefaultPortalRuntime)

        private fun isAutoStartEnabled(context: Context, runtime: PortalRuntime): Boolean =
            runtime.isAutoStartEnabled(context)

        private fun setAutoStartEnabled(
            context: Context,
            enabled: Boolean,
            runtime: PortalRuntime,
        ) {
            runtime.setAutoStartEnabled(context, enabled)
        }

        private fun requestStart(
            context: Context,
            reason: String?,
            runtime: PortalRuntime,
        ) {
            val intent = Intent(context, DevicePortalService::class.java)
            intent.action = ACTION_START
            intent.putExtra(
                EXTRA_START_REASON,
                reason?.takeIf { it.isNotEmpty() } ?: "external_start",
            )
            runtime.startService(context, intent)
        }

        @JvmStatic
        private fun stopPortal() {
            val state = SharedState.INSTANCE
            synchronized(state.lock) {
                state.server?.stop()
                state.server = null
                state.lastSnapshot = state.snapshotStopped("")
            }
        }

        @JvmStatic
        private fun randomToken(): String = randomToken(DefaultPortalRuntime)

        private fun randomToken(runtime: PortalRuntime): String {
            val bytes = ByteArray(24)
            runtime.nextBytes(bytes)
            return android.util.Base64.encodeToString(
                bytes,
                android.util.Base64.URL_SAFE or
                    android.util.Base64.NO_WRAP or
                    android.util.Base64.NO_PADDING,
            )
        }

        @JvmStatic
        private fun randomPairingCode(): String =
            randomPairingCode(DefaultPortalRuntime)

        private fun randomPairingCode(runtime: PortalRuntime): String =
            String.format(Locale.US, "%06d", runtime.nextInt(1000000))

        @JvmStatic
        private fun wlanIpv4(): String {
            try {
                for (networkInterface in Collections.list(NetworkInterface.getNetworkInterfaces())) {
                    if (networkInterface.name != "wlan0" || !networkInterface.isUp) continue
                    for (address in Collections.list(networkInterface.inetAddresses)) {
                        if (address is Inet4Address && !address.isLoopbackAddress) {
                            return address.hostAddress ?: ""
                        }
                    }
                }
            } catch (_: Exception) {
            }
            return ""
        }

        private fun closeQuietly(closeable: Any?) {
            if (closeable == null) return
            try {
                when (closeable) {
                    is ServerSocket -> closeable.close()
                    is Socket -> closeable.close()
                }
            } catch (_: IOException) {
            }
        }
    }

    override fun onDestroy() {
        stopPortal()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startPortal(reason: String?) {
        val state = SharedState.INSTANCE
        synchronized(state.lock) {
            val current = state.server
            if (current != null && current.isRunning()) {
                state.lastSnapshot = current.snapshot()
                return
            }
            val ip = portalRuntime.wlanIpv4()
            if (ip.isEmpty()) {
                state.lastSnapshot = state.snapshotStopped("no_wlan_ipv4")
                return
            }
            val next = PortalServer(
                this,
                ip,
                PORT,
                randomToken(portalRuntime),
                randomPairingCode(portalRuntime),
                reason?.takeIf { it.isNotEmpty() } ?: "service_start",
                portalRuntime,
                DefaultSocketPort,
                DefaultThreadPort,
                DefaultMediaCodecPort,
                DefaultProcessAssetPort,
                DefaultResourceCloser,
            )
            if (!next.start()) {
                state.lastSnapshot = state.snapshotStopped(next.lastError())
                return
            }
            state.server = next
            state.lastSnapshot = next.snapshot()
        }
    }

    class PortalSnapshot private constructor(
        running: Boolean,
        ip: String?,
        port: Int,
        pairingCode: String?,
        error: String?,
        successfulPairs: Int,
        startedAtMs: Long,
        lastPairAtMs: Long,
        startReason: String?,
    ) {
        @JvmField
        val running: Boolean = running

        @JvmField
        val ip: String = ip ?: ""

        @JvmField
        val port: Int = port

        @JvmField
        val url: String = if (running) "http://${this.ip}:$port" else ""

        @JvmField
        val pairingCode: String = pairingCode ?: ""

        @JvmField
        val error: String = error ?: ""

        @JvmField
        val successfulPairs: Int = successfulPairs

        @JvmField
        val startedAtMs: Long = startedAtMs

        @JvmField
        val lastPairAtMs: Long = lastPairAtMs

        @JvmField
        val startReason: String = startReason ?: ""

        @Throws(JSONException::class)
        private fun toJson(): JSONObject {
            val json = JSONObject()
            json.put("running", running)
            json.put("ip", ip)
            json.put("port", port)
            json.put("url", url)
            json.put("pairingCode", pairingCode)
            json.put("error", error)
            json.put("successfulPairs", successfulPairs)
            json.put("startedAtMs", startedAtMs)
            json.put("lastPairAtMs", lastPairAtMs)
            json.put("startReason", startReason)
            return json
        }

    }

    private class PortalServer(
        private val service: Service,
        private val ip: String,
        private val port: Int,
        private val token: String,
        pairingCode: String,
        private val startReason: String,
        private val runtime: PortalRuntime,
        private val socketPort: SocketPort,
        private val threadPort: ThreadPort,
        private val mediaCodecPort: MediaCodecPort,
        private val processAssetPort: ProcessAssetPort,
        private val resourceCloser: ResourceCloser,
    ) : Runnable {
        @Volatile
        private var pairingCode: String = pairingCode

        private val startedAtMs: Long = runtime.wallTimeMillis()
        private val startedElapsedMs: Long = runtime.elapsedRealtime()
        private val tokenIssuedAtMs: Long = startedAtMs

        @Volatile
        private var successfulPairs: Int = 0

        @Volatile
        private var badPairAttempts: Int = 0

        @Volatile
        private var badPairBlockedUntilElapsedMs: Long = 0L

        @Volatile
        private var lastPairAtMs: Long = 0L

        @Volatile
        private var running: Boolean = false

        @Volatile
        private var error: String = ""

        private var serverSocket: ServerSocket? = null
        private var thread: Thread? = null

        fun start(): Boolean {
            try {
                val socket = socketPort.newServerSocket()
                serverSocket = socket
                socketPort.setReuseAddress(socket, true)
                socketPort.bind(
                    socket,
                    InetSocketAddress(InetAddress.getByName(ip), port),
                    8,
                )
                running = true
                thread = threadPort.start(this, "SmartisaxDevicePortal")
                return true
            } catch (exception: Exception) {
                error = exception.toString()
                resourceCloser.closeServerSocket(serverSocket)
                serverSocket = null
                running = false
                return false
            }
        }

        fun isRunning(): Boolean = running

        fun lastError(): String = error

        fun snapshot(): PortalSnapshot {
            val state = SharedState.INSTANCE
            return if (running) {
                state.snapshotRunning(
                    ip,
                    port,
                    pairingCode,
                    successfulPairs,
                    startedAtMs,
                    lastPairAtMs,
                    startReason,
                )
            } else {
                state.snapshotStopped(error)
            }
        }

        fun stop() {
            running = false
            resourceCloser.closeServerSocket(serverSocket)
        }

        override fun run() {
            while (running) {
                try {
                    val socket = socketPort.accept(serverSocket!!)
                    threadPort.start(Runnable { handle(socket) }, "SmartisaxDevicePortalClient")
                } catch (exception: IOException) {
                    if (running) {
                        error = exception.toString()
                    }
                }
            }
        }

        private fun handle(socket: Socket) {
            try {
                socketPort.setSoTimeout(socket, 5000)
                val request = HttpRequest.read(socketPort.input(socket)) ?: return
                when {
                    request.method == "OPTIONS" -> {
                        writeText(socket, 204, "No Content", "text/plain; charset=utf-8", "")
                    }
                    request.method == "GET" && request.path == "/" -> {
                        writeText(socket, 200, "OK", "text/html; charset=utf-8", indexHtml())
                    }
                    route(request, "POST", "/api/pair") -> handlePair(socket, request)
                    route(request, "GET", "/api/status") -> {
                        if (!requireAuthorization(socket, request)) return
                        writeJson(socket, 200, "OK", statusJson())
                    }
                    route(request, "GET", "/api/agent/status") -> {
                        if (!requireAuthorization(socket, request)) return
                        writeJson(socket, 200, "OK", SmartisaxAgentRuntime.get(service).statusJson())
                    }
                    route(request, "GET", "/api/media/capabilities") -> {
                        if (!requireAuthorization(socket, request)) return
                        writeJson(socket, 200, "OK", mediaCapabilitiesJson())
                    }
                    route(request, "GET", "/api/screen.png") -> {
                        if (!requireAuthorization(socket, request)) return
                        writeBytes(socket, 200, "OK", "image/png", screenshotPng())
                    }
                    route(request, "GET", "/api/video/h264") -> {
                        if (!requireAuthorization(socket, request)) return
                        writeBytes(socket, 200, "OK", "video/avc", h264Video(request))
                    }
                    route(request, "GET", "/api/video/mp4") -> {
                        if (!requireAuthorization(socket, request)) return
                        writeBytes(socket, 200, "OK", "video/mp4", mp4Video(request))
                    }
                    route(request, "GET", "/api/rtp/h264") -> {
                        if (!requireAuthorization(socket, request)) return
                        writeBytes(
                            socket,
                            200,
                            "OK",
                            "application/x-smartisax-rtp-dump",
                            rtpH264(request),
                        )
                    }
                    route(request, "POST", "/api/webrtc/offer") -> {
                        if (!requireAuthorization(socket, request)) return
                        writeJson(socket, 200, "OK", webrtcOfferProbe(request))
                    }
                    route(request, "GET", "/api/webrtc/config") -> {
                        if (!requireAuthorization(socket, request)) return
                        writeJson(socket, 200, "OK", webrtcConfigJson())
                    }
                    route(request, "GET", "/api/webrtc/capture/probe") -> {
                        if (!requireAuthorization(socket, request)) return
                        writeJson(socket, 200, "OK", webrtcCaptureProbeJson())
                    }
                    route(request, "POST", "/api/webrtc/config") -> {
                        if (!requireAuthorization(socket, request)) return
                        writeJson(socket, 200, "OK", webrtcConfigUpdate(request))
                    }
                    route(request, "GET", "/api/webrtc/sessions") -> {
                        if (!requireAuthorization(socket, request)) return
                        writeJson(socket, 200, "OK", webrtcSessionsJson())
                    }
                    route(request, "POST", "/api/webrtc/close") -> {
                        if (!requireAuthorization(socket, request)) return
                        writeJson(socket, 200, "OK", webrtcClose(request))
                    }
                    else -> writeJson(socket, 404, "Not Found", errorJson("not_found"))
                }
            } catch (exception: Exception) {
                try {
                    writeJson(
                        socket,
                        500,
                        "Internal Server Error",
                        errorJson(exception.toString()),
                    )
                } catch (_: Exception) {
                }
            } finally {
                resourceCloser.closeSocket(socket)
            }
        }

        private fun route(request: HttpRequest, method: String, path: String): Boolean =
            request.method == method && request.path == path

        @Throws(IOException::class)
        private fun requireAuthorization(socket: Socket, request: HttpRequest): Boolean {
            if (authorized(request)) return true
            writeJson(socket, 401, "Unauthorized", errorJson("unauthorized"))
            return false
        }

        @Throws(IOException::class, JSONException::class)
        private fun handlePair(socket: Socket, request: HttpRequest) {
            var code = ""
            try {
                code = JSONObject(request.body).optString("code", "")
            } catch (_: JSONException) {
                code = formValue(request.body, "code")
            }
            val session: JSONObject
            synchronized(this) {
                val now = runtime.elapsedRealtime()
                if (now < badPairBlockedUntilElapsedMs) {
                    val response = errorJson("pairing_temporarily_locked")
                    response.put("retryAfterMs", badPairBlockedUntilElapsedMs - now)
                    writeJson(socket, 429, "Too Many Requests", response)
                    return
                }
                if (pairingCode != code) {
                    badPairAttempts += 1
                    if (badPairAttempts >= MAX_BAD_PAIR_ATTEMPTS) {
                        badPairBlockedUntilElapsedMs = now + BAD_PAIR_LOCKOUT_MS
                        badPairAttempts = 0
                    }
                    val response = errorJson("bad_pairing_code")
                    response.put("badPairAttempts", badPairAttempts)
                    if (badPairBlockedUntilElapsedMs > now) {
                        response.put("retryAfterMs", badPairBlockedUntilElapsedMs - now)
                    }
                    writeJson(socket, 403, "Forbidden", response)
                    return
                }
                badPairAttempts = 0
                badPairBlockedUntilElapsedMs = 0L
                successfulPairs += 1
                lastPairAtMs = runtime.wallTimeMillis()
                rotatePairingCodeLocked()
                session = sessionJsonLocked()
                publishSnapshot()
            }
            val response = JSONObject()
            response.put("token", token)
            response.put("session", session)
            response.put("status", statusJson())
            writeJson(socket, 200, "OK", response)
        }

        private fun rotatePairingCodeLocked() {
            var next = randomPairingCode(runtime)
            while (next == pairingCode) {
                next = randomPairingCode(runtime)
            }
            pairingCode = next
        }

        private fun publishSnapshot() {
            val state = SharedState.INSTANCE
            synchronized(state.lock) {
                if (state.server === this) {
                    state.lastSnapshot = snapshot()
                }
            }
        }

        private fun authorized(request: HttpRequest): Boolean {
            val authorization = request.headers["authorization"]
            return constantTimeEquals("Bearer $token", authorization)
        }

        @Throws(JSONException::class)
        private fun statusJson(): JSONObject {
            val json = JSONObject()
            json.put("device", Build.DEVICE)
            json.put("model", Build.MODEL)
            json.put("manufacturer", Build.MANUFACTURER)
            json.put("android", Build.VERSION.RELEASE)
            json.put("sdk", Build.VERSION.SDK_INT)
            json.put("slot", getprop("ro.boot.slot_suffix"))
            json.put("bootCompleted", getprop("sys.boot_completed"))
            json.put("portalUrl", "http://$ip:$port")
            json.put("portalIp", ip)
            json.put("portalPort", port)
            json.put("autoStartEnabled", runtime.isAutoStartEnabled(service))
            json.put("bootPolicy", "explicit-autostart-opt-in")
            json.put(
                "wirelessAdbEnabled",
                Settings.Global.getInt(service.contentResolver, "adb_wifi_enabled", 0) == 1,
            )
            json.put("screen", "privileged-surfacecontrol-png")
            json.put("display", displayJson())
            json.put("agent", SmartisaxAgentRuntime.get(service).statusJson())
            json.put("agentStatus", "/api/agent/status")
            json.put("input", "webrtc-datachannel-input")
            json.put("inputTransport", "RTCDataChannel")
            json.put("inputChannel", "smartisax-input")
            json.put("inputMoveChannel", "smartisax-input-move")
            json.put(
                "inputMoveStream",
                "touchStart-touchMoveBatch-touchEnd-low-retransmit+event-time-preserving-move-stream",
            )
            json.put("touchPhotonMarker", SmartisaxTouchMarker.statusJson())
            json.put(
                "webrtcAckJitterRepair",
                "dual-datachannel+compact-move-acks+batched-move-stream",
            )
            json.put(
                "chromePresentationGapRepair",
                "rvfc-marker-prediction+throttled-smoke-logging+dual-phase-input-frame-boost+" +
                    "marker-visible-burst-boost+marker-burst-reschedule-until-accepted+" +
                    "boost-token-retain+60-90hz+input-priority-frame+receiver-playout-delay-zero+" +
                    "motion-content-hint+rtc-playout-stats+quiet-presentation-surface+" +
                    "raf-mainthread-drift+canvas-presenter-mode+rvfc-vs-raf-vs-canvas+" +
                    "marker-draw-synced-capture-boost+draw-urgent-input-frame-boost+" +
                    "marker-visible-tail-presentation-cadence+rvfc-media-callback-tail-dephase",
            )
            json.put("httpInput", false)
            json.put("portalVersion", PORTAL_VERSION)
            json.put("variant", PORTAL_VARIANT)
            json.put("webrtc", PORTAL_WEBRTC)
            json.put("webrtcCodec", "H264-AV1-VP9-H265-latency-aware-browser-cascade")
            json.put("webrtcCodecPolicy", "latency-first-modern-fallback")
            json.put("webrtcCodecFallback", "H264")
            json.put("portalFrameBox", "visible-screenbox-stable-phone-aspect")
            json.put("portalDisplayWakeGuard", "webrtc-session-screen-wake-lock")
            json.put("webrtcDefault", true)
            json.put("webrtcRuntimeTuning", true)
            json.put("webrtcBitratePolicy", "runtime-tuning")
            json.put("webrtcMaxFrameWidth", 1080)
            json.put("webrtcMaxFps", 90)
            json.put("webrtcCaptureBackend", "projection-auto")
            json.put("webrtcCaptureProbe", "/api/webrtc/capture/probe")
            json.put("webrtcMinimumTarget", "1080p60")
            json.put("webrtcDefaultTarget", "1080p90")
            json.put(
                "webrtcFrameContinuityRepair",
                "surface-texture-helper-latest-frame-only+fresh-texture-timestamps",
            )
            json.put(
                "webrtcLatencyRepair",
                "latest-frame-only-queue-collapse+dual-move-datachannel+" +
                    "dual-phase-input-frame-boost+marker-visible-burst-boost+" +
                    "marker-burst-reschedule-until-accepted+boost-token-retain+60-90hz+" +
                    "event-time-input-priority+receiver-playout-delay-zero+" +
                    "quiet-presentation-surface+canvas-presenter-mode+" +
                    "marker-draw-synced-capture-boost+draw-urgent-input-frame-boost+" +
                    "display-wake-guard+marker-visible-tail-presentation-cadence+" +
                    "rvfc-media-callback-tail-dephase",
            )
            json.put("webrtcRefreshRateProfiles", "1080p60+1080p90")
            try {
                val runtimeStatus = SmartisaxWebRtcRuntime.statusJson()
                val runtimeConfigEnvelope = SmartisaxWebRtcRuntime.configJson()
                val runtimeConfig = runtimeConfigEnvelope.optJSONObject("config")
                val runtimeLimits = runtimeConfigEnvelope.optJSONObject("limits")
                json.put("nativeWebRtc", runtimeStatus)
                if (runtimeConfig != null) {
                    json.put("webrtcRuntimeConfig", runtimeConfig)
                    json.put(
                        "webrtcTargetBitrateBps",
                        runtimeConfig.optInt("targetBitrateBps", 1200000),
                    )
                }
                if (runtimeLimits != null) {
                    json.put("webrtcRuntimeLimits", runtimeLimits)
                }
            } catch (_: JSONException) {
            }
            json.put("browserPlayback", PORTAL_PLAYBACK)
            json.put("mediaCapabilities", "/api/media/capabilities")
            json.put("videoStream", "/api/video/h264")
            json.put("videoClip", "/api/video/mp4")
            json.put("rtpProbe", "/api/rtp/h264")
            json.put("webrtcOffer", "/api/webrtc/offer")
            json.put("webrtcConfig", "/api/webrtc/config")
            json.put("webrtcCaptureProbe", "/api/webrtc/capture/probe")
            json.put("webrtcSessions", "/api/webrtc/sessions")
            json.put("webrtcClose", "/api/webrtc/close")
            synchronized(this) {
                json.put("session", sessionJsonLocked())
            }
            return json
        }

        @Throws(JSONException::class)
        private fun sessionJsonLocked(): JSONObject {
            val json = JSONObject()
            json.put("accessControl", "bearer-token-pair-code-rotation")
            json.put("pairingCodeUse", "rotates-after-success")
            json.put("badPairLimit", MAX_BAD_PAIR_ATTEMPTS)
            json.put("badPairLockoutMs", BAD_PAIR_LOCKOUT_MS)
            json.put("badPairAttempts", badPairAttempts)
            json.put("successfulPairs", successfulPairs)
            json.put("lastPairAtMs", lastPairAtMs)
            json.put("tokenIssuedAtMs", tokenIssuedAtMs)
            json.put("startedAtMs", startedAtMs)
            json.put("uptimeMs", Math.max(0L, runtime.elapsedRealtime() - startedElapsedMs))
            val retryMs = Math.max(
                0L,
                badPairBlockedUntilElapsedMs - runtime.elapsedRealtime(),
            )
            json.put("pairingLocked", retryMs > 0L)
            json.put("pairingRetryAfterMs", retryMs)
            json.put("startReason", startReason)
            return json
        }

        @Throws(JSONException::class)
        private fun mediaCapabilitiesJson(): JSONObject {
            val json = JSONObject()
            json.put("ok", true)
            json.put("portalVersion", PORTAL_VERSION)
            json.put("variant", PORTAL_VARIANT)
            json.put("backend", "android-mediacodec-list")
            json.put("screen", displayJson())
            val runtimeConfigEnvelope = SmartisaxWebRtcRuntime.configJson()
            val runtimeConfig = runtimeConfigEnvelope.optJSONObject("config") ?: JSONObject()
            val runtimeLimits = runtimeConfigEnvelope.optJSONObject("limits") ?: JSONObject()
            val preferred = JSONObject()
            preferred.put("codec", "H264,AV1,VP9,H265")
            preferred.put("codecPolicy", "latency-first-modern-fallback")
            preferred.put("codecFallback", "H264")
            preferred.put("portalFrameBox", "visible-screenbox-stable-phone-aspect")
            preferred.put("mime", "webrtc-negotiated")
            preferred.put("fallbackMime", "video/avc")
            val preferredWidth = runtimeConfig.optInt("frameWidthPortrait", 540)
            preferred.put("width", preferredWidth)
            preferred.put("height", preferredVideoHeight(preferredWidth))
            preferred.put("fps", runtimeConfig.optInt("fps", 8))
            preferred.put("bitrateBps", runtimeConfig.optInt("targetBitrateBps", 1200000))
            preferred.put("minBitrateBps", runtimeConfig.optInt("minBitrateBps", 600000))
            preferred.put("targetBitrateBps", runtimeConfig.optInt("targetBitrateBps", 1200000))
            preferred.put("maxBitrateBps", runtimeConfig.optInt("maxBitrateBps", 1200000))
            preferred.put(
                "bitratePolicy",
                runtimeConfig.optString(
                    "bitratePolicy",
                    "runtime-tuning+presentation-transport-pacing+encoder-transport-burst-clamp",
                ),
            )
            preferred.put("runtimeTuning", true)
            preferred.put("maxFrameWidth", runtimeLimits.optInt("maxFrameWidth", 1080))
            preferred.put("maxFps", runtimeLimits.optInt("maxFps", 90))
            preferred.put(
                "captureBackend",
                runtimeConfig.optString("captureBackend", "projection-auto"),
            )
            preferred.put("captureProbe", "/api/webrtc/capture/probe")
            preferred.put("minimumTarget", "1080p60")
            preferred.put("defaultTarget", "1080p90-input-60fps-presentation")
            preferred.put(
                "frameContinuityRepair",
                "surface-texture-helper-latest-frame-only+fresh-texture-timestamps",
            )
            preferred.put("stream", "/api/video/h264")
            preferred.put("clip", "/api/video/mp4")
            preferred.put("rtpProbe", "/api/rtp/h264")
            preferred.put("webrtcOffer", "/api/webrtc/offer")
            preferred.put("webrtcConfig", "/api/webrtc/config")
            preferred.put("webrtcSessions", "/api/webrtc/sessions")
            preferred.put("webrtcClose", "/api/webrtc/close")
            preferred.put("input", "webrtc-datachannel-input")
            preferred.put("inputTransport", "RTCDataChannel")
            preferred.put("inputChannel", "smartisax-input")
            preferred.put("inputMoveChannel", "smartisax-input-move")
            preferred.put(
                "inputMoveStream",
                "touchStart-touchMoveBatch-touchEnd-low-retransmit+event-time-preserving-move-stream",
            )
            preferred.put("touchPhotonMarker", SmartisaxTouchMarker.MODE)
            preferred.put(
                "ackJitterRepair",
                "dual-datachannel+compact-move-acks+batched-move-stream",
            )
            preferred.put(
                "chromePresentationGapRepair",
                "rvfc-marker-prediction+throttled-smoke-logging+dual-phase-input-frame-boost+" +
                    "marker-visible-burst-boost+marker-burst-reschedule-until-accepted+" +
                    "boost-token-retain+60-90hz+input-priority-frame+" +
                    "receiver-playout-delay-zero+motion-content-hint+rtc-playout-stats+" +
                    "quiet-presentation-surface+raf-mainthread-drift+canvas-presenter-mode+" +
                    "rvfc-vs-raf-vs-canvas+presentation-transport-pacing+" +
                    "video-primary-roi-probe+raf-touch-photon-detect+" +
                    "marker-draw-synced-capture-boost+draw-urgent-input-frame-boost+" +
                    "marker-visible-tail-presentation-cadence+rvfc-media-callback-tail-dephase",
            )
            preferred.put(
                "browserReceiverPresentation",
                "receiver-playout-delay-zero+motion-content-hint+disable-remote-playback+" +
                    "quiet-presentation-surface+raf-mainthread-drift+video-primary-roi-probe+" +
                    "presentation-transport-pacing+rvfc-presentation-cadence-lite+" +
                    "rvfc-media-callback-tail-dephase",
            )
            preferred.put(
                "presentationProbe",
                "video-primary-roi-probe+raf-touch-photon-detect",
            )
            preferred.put(
                "transportPacing",
                "virtualdisplay-60fps-presentation-paced-90hz-input",
            )
            preferred.put(
                "encoderTransportBurstRepair",
                "1080p60-target-window-bitrate+late-start-frame-pump+maintain-framerate-sender",
            )
            preferred.put(
                "mediaCallbackTailRepair",
                "1080p60-rvfc-media-callback-tail-dephase+sender-59fps+7mbps-window+" +
                    "full-frame-forceFrame-spacing",
            )
            preferred.put(
                "inputFrameBoost",
                "touch-marker-injected-plus-draw-synced-visible-burst+" +
                    "retain-until-captured-frame+draw-urgent-bypass-half-interval+" +
                    "marker-visible-tail-full-frame-spacing",
            )
            preferred.put("refreshRateProfiles", "1080p60+1080p90")
            preferred.put("httpInput", false)
            preferred.put("browserPlayback", PORTAL_PLAYBACK)
            preferred.put("webRtc", "native-libwebrtc-dtls-srtp")
            preferred.put("defaultTransport", "WebRTC")
            preferred.put("webCodecs", "optional-secure-context-diagnostic")
            preferred.put("reason", "portal6g_rvfc_media_tail")
            preferred.put("displayWakeGuard", "webrtc-session-screen-wake-lock")
            preferred.put("displayWakeGuardReason", "portal6d_display_wake_guard")
            preferred.put("accessControl", "bearer-token-pair-code-rotation")
            json.put("preferred", preferred)
            json.put("webrtcRuntimeConfig", runtimeConfigEnvelope)
            try {
                json.put("encoders", encoderCapabilitiesJson())
            } catch (exception: Exception) {
                json.put("encoders", JSONArray())
                json.put("mediaCodecError", exception.toString())
            }
            return json
        }

        private fun preferredVideoHeight(width: Int): Int {
            val size = realDisplaySize()
            if (size.x <= 0 || size.y <= 0) return 1280
            return align(Math.round(width * (size.y / size.x.toFloat())), 16)
        }

        @Throws(JSONException::class)
        private fun displayJson(): JSONObject =
            SmartisaxScreenCapture.displayJson(service)

        private fun realDisplaySize(): Point =
            SmartisaxScreenCapture.realDisplaySize(service)

        private fun displayRotation(): Int =
            SmartisaxScreenCapture.displayRotation(service)

        @Throws(JSONException::class)
        private fun encoderCapabilitiesJson(): JSONArray {
            val encoders = JSONArray()
            val targetMimes = arrayOf("video/avc", "video/hevc")
            val codecInfos = mediaCodecPort.codecInfos()
            for (info in codecInfos) {
                if (!info.isEncoder) continue
                for (mime in targetMimes) {
                    if (!supportsMime(info, mime)) continue
                    val item = JSONObject()
                    item.put("name", info.name)
                    item.put("mime", mime)
                    item.put("encoder", true)
                    if (Build.VERSION.SDK_INT >= 29) {
                        item.put("hardwareAccelerated", info.isHardwareAccelerated)
                        item.put("softwareOnly", info.isSoftwareOnly)
                        item.put("vendor", info.isVendor)
                    }
                    try {
                        val caps = info.getCapabilitiesForType(mime)
                        item.put("colorFormats", intArray(caps.colorFormats))
                        item.put("profileLevels", profileLevels(caps.profileLevels))
                        try {
                            item.put("videoCapabilities", videoCapabilities(caps.videoCapabilities))
                        } catch (exception: RuntimeException) {
                            item.put("videoCapabilitiesError", exception.toString())
                        }
                    } catch (exception: RuntimeException) {
                        item.put("capabilitiesError", exception.toString())
                    }
                    encoders.put(item)
                }
            }
            return encoders
        }

        private fun screenshotPng(): ByteArray =
            SmartisaxScreenCapture.capturePng(service)

        private fun h264Video(request: HttpRequest): ByteArray {
            val width = align(queryInt(request, "width", 720, 160, 720), 16)
            val height = align(
                queryInt(request, "height", preferredVideoHeight(width), 160, 1600),
                16,
            )
            val fps = queryInt(request, "fps", 5, 1, 15)
            val frames = queryInt(request, "frames", 12, 1, 60)
            val bitrate = queryInt(request, "bitrate", 1200000, 250000, 4000000)
            return encodeH264Frames(width, height, fps, frames, bitrate)
        }

        private fun mp4Video(request: HttpRequest): ByteArray {
            val width = align(queryInt(request, "width", 720, 160, 720), 16)
            val height = align(
                queryInt(request, "height", preferredVideoHeight(width), 160, 1600),
                16,
            )
            val fps = queryInt(request, "fps", 6, 1, 15)
            val frames = queryInt(request, "frames", 12, 1, 60)
            val bitrate = queryInt(request, "bitrate", 1200000, 250000, 4000000)
            return encodeMp4Frames(width, height, fps, frames, bitrate)
        }

        private fun rtpH264(request: HttpRequest): ByteArray {
            val width = align(queryInt(request, "width", 720, 160, 720), 16)
            val height = align(
                queryInt(request, "height", preferredVideoHeight(width), 160, 1600),
                16,
            )
            val fps = queryInt(request, "fps", 6, 1, 15)
            val frames = queryInt(request, "frames", 8, 1, 30)
            val bitrate = queryInt(request, "bitrate", 1200000, 250000, 4000000)
            val payloadMax = queryInt(request, "payload", 1200, 400, 1400)
            return rtpDumpFromAnnexB(
                encodeH264Frames(width, height, fps, frames, bitrate),
                fps,
                payloadMax,
            )
        }

        @Throws(JSONException::class)
        private fun webrtcOfferProbe(request: HttpRequest): JSONObject {
            val body = try {
                JSONObject(request.body)
            } catch (_: JSONException) {
                JSONObject()
            }
            try {
                val json = SmartisaxWebRtcRuntime.answer(
                    service,
                    object : SmartisaxWebRtcRuntime.FrameProvider {
                        override fun capture(): Bitmap = screenshotBitmap()

                        override fun displaySize(): Point = realDisplaySize()
                    },
                    object : SmartisaxWebRtcRuntime.InputHandler {
                        override fun handle(payload: JSONObject?): JSONObject =
                            SmartisaxInputController.handle(payload)
                    },
                    body,
                )
                json.put("portalVersion", PORTAL_VERSION)
                json.put("variant", PORTAL_VARIANT)
                json.put("display", displayJson())
                json.put("hasVideo", body.optString("sdp", "").contains("m=video"))
                json.put(
                    "hasH264",
                    body.optString("sdp", "").lowercase(Locale.US).contains("h264"),
                )
                json.put("hasIceUfrag", body.optString("sdp", "").contains("a=ice-ufrag:"))
                json.put(
                    "hasFingerprint",
                    body.optString("sdp", "").contains("a=fingerprint:"),
                )
                json.put("fallback", "/api/video/mp4")
                return json
            } catch (throwable: Throwable) {
                val json = JSONObject()
                val sdp = body.optString("sdp", "")
                json.put("ok", false)
                json.put("mode", "native-libwebrtc-answer")
                json.put("portalVersion", PORTAL_VERSION)
                json.put("variant", PORTAL_VARIANT)
                json.put("offerType", body.optString("type", ""))
                json.put("sdpBytes", sdp.toByteArray(StandardCharsets.UTF_8).size)
                json.put("hasVideo", sdp.contains("m=video"))
                json.put("hasH264", sdp.lowercase(Locale.US).contains("h264"))
                json.put("hasIceUfrag", sdp.contains("a=ice-ufrag:"))
                json.put("hasFingerprint", sdp.contains("a=fingerprint:"))
                json.put("nativeWebRtcRuntime", true)
                json.put("dtlsSrtp", false)
                json.put("error", throwable.toString())
                json.put("fallback", "/api/video/mp4")
                return json
            }
        }

        @Throws(JSONException::class)
        private fun webrtcSessionsJson(): JSONObject {
            val json = SmartisaxWebRtcRuntime.statusJson()
            json.put("portalVersion", PORTAL_VERSION)
            json.put("variant", PORTAL_VARIANT)
            return json
        }

        @Throws(JSONException::class)
        private fun webrtcConfigJson(): JSONObject {
            val json = SmartisaxWebRtcRuntime.configJson()
            json.put("portalVersion", PORTAL_VERSION)
            json.put("variant", PORTAL_VARIANT)
            return json
        }

        @Throws(JSONException::class)
        private fun webrtcConfigUpdate(request: HttpRequest): JSONObject {
            val body = try {
                if (request.body.isEmpty()) JSONObject() else JSONObject(request.body)
            } catch (_: JSONException) {
                JSONObject()
            }
            val json = SmartisaxWebRtcRuntime.updateConfig(body)
            json.put("portalVersion", PORTAL_VERSION)
            json.put("variant", PORTAL_VARIANT)
            return json
        }

        @Throws(JSONException::class)
        private fun webrtcCaptureProbeJson(): JSONObject {
            val json = SmartisaxWebRtcRuntime.captureProbeJson(service, realDisplaySize())
            json.put("portalVersion", PORTAL_VERSION)
            json.put("variant", PORTAL_VARIANT)
            return json
        }

        @Throws(JSONException::class)
        private fun webrtcClose(request: HttpRequest): JSONObject {
            val body = try {
                if (request.body.isEmpty()) JSONObject() else JSONObject(request.body)
            } catch (_: JSONException) {
                JSONObject()
            }
            val json = SmartisaxWebRtcRuntime.closeSessions(body)
            json.put("portalVersion", PORTAL_VERSION)
            json.put("variant", PORTAL_VARIANT)
            return json
        }

        private fun encodeH264Frames(
            width: Int,
            height: Int,
            fps: Int,
            frames: Int,
            bitrate: Int,
        ): ByteArray {
            val choice = chooseH264Encoder(mediaCodecPort)
            var codec: MediaCodec? = null
            try {
                val format = mediaCodecPort.createVideoFormat("video/avc", width, height)
                mediaCodecPort.setFormatInteger(
                    format,
                    MediaFormat.KEY_COLOR_FORMAT,
                    choice.colorFormat,
                )
                mediaCodecPort.setFormatInteger(format, MediaFormat.KEY_BIT_RATE, bitrate)
                mediaCodecPort.setFormatInteger(format, MediaFormat.KEY_FRAME_RATE, fps)
                mediaCodecPort.setFormatInteger(format, MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                codec = mediaCodecPort.createCodec(choice.name)
                mediaCodecPort.configureCodec(codec, format, MediaCodec.CONFIGURE_FLAG_ENCODE)
                mediaCodecPort.startCodec(codec)
                val info = mediaCodecPort.newBufferInfo()
                val out = ByteArrayOutputStream(Math.max(256 * 1024, frames * 64 * 1024))
                val frameDurationUs = 1000000L / Math.max(1, fps)
                for (frame in 0 until frames) {
                    queueH264Frame(
                        codec,
                        width,
                        height,
                        choice.colorFormat,
                        frame * frameDurationUs,
                    )
                    drainH264(codec, info, out, false, mediaCodecPort)
                    if (frame + 1 < frames) {
                        runtime.sleep(Math.max(1, 1000 / Math.max(1, fps)).toLong())
                    }
                }
                queueH264Eos(codec, frames * frameDurationUs, mediaCodecPort)
                drainH264(codec, info, out, true, mediaCodecPort)
                val bytes = out.toByteArray()
                if (!containsStartCode(bytes)) {
                    throw IOException(
                        "h264_stream_missing_annexb_start_code encoder=${choice.name}",
                    )
                }
                return bytes
            } catch (exception: IOException) {
                throw exception
            } catch (exception: Exception) {
                throw IOException("h264_encode_failed", exception)
            } finally {
                resourceCloser.stopAndReleaseCodec(codec)
            }
        }

        private fun queueH264Frame(
            codec: MediaCodec,
            width: Int,
            height: Int,
            colorFormat: Int,
            ptsUs: Long,
        ) {
            val inputIndex = mediaCodecPort.dequeueInputBuffer(codec, 1000000)
            if (inputIndex < 0) throw IOException("h264_input_buffer_timeout")
            val input = mediaCodecPort.inputBuffer(codec, inputIndex)
                ?: throw IOException("h264_input_buffer_null")
            val yuv = screenshotYuv420(width, height, colorFormat)
            if (input.capacity() < yuv.size) {
                throw IOException(
                    "h264_input_buffer_too_small capacity=${input.capacity()} need=${yuv.size}",
                )
            }
            input.clear()
            input.put(yuv)
            mediaCodecPort.queueInputBuffer(codec, inputIndex, 0, yuv.size, ptsUs, 0)
        }

        private fun screenshotYuv420(width: Int, height: Int, colorFormat: Int): ByteArray {
            val raw = screenshotBitmap()
            var readable = raw
            if (raw.config == Bitmap.Config.HARDWARE) {
                readable = mediaCodecPort.copyBitmap(raw, Bitmap.Config.ARGB_8888, false)
            }
            val scaled = mediaCodecPort.createScaledBitmap(readable, width, height, true)
            try {
                return bitmapToYuv420(scaled, colorFormat, mediaCodecPort)
            } finally {
                if (scaled !== readable) mediaCodecPort.recycleBitmap(scaled)
                if (readable !== raw) mediaCodecPort.recycleBitmap(readable)
            }
        }

        private fun screenshotBitmap(): Bitmap {
            return SmartisaxScreenCapture.captureBitmap(service)
                ?: throw IOException("surfacecontrol_screenshot_returned_null")
        }

        private fun bitmapFromSurfaceResult(result: Any?): Bitmap? {
            if (result == null) return null
            if (result is Bitmap) return result
            try {
                val resultClass = result.javaClass
                val getGraphicBuffer = resultClass.getDeclaredMethod("getGraphicBuffer")
                val getColorSpace = resultClass.getDeclaredMethod("getColorSpace")
                val graphicBuffer = getGraphicBuffer.invoke(result) ?: return null
                val colorSpace = getColorSpace.invoke(result)
                val graphicBufferClass = Class.forName("android.graphics.GraphicBuffer")
                val colorSpaceClass = Class.forName("android.graphics.ColorSpace")
                try {
                    val wrap: Method = Bitmap::class.java.getDeclaredMethod(
                        "wrapHardwareBuffer",
                        graphicBufferClass,
                        colorSpaceClass,
                    )
                    val bitmap = wrap.invoke(null, graphicBuffer, colorSpace)
                    if (bitmap is Bitmap) return bitmap
                } catch (_: NoSuchMethodException) {
                    val hardwareBufferClass = Class.forName("android.hardware.HardwareBuffer")
                    val create = hardwareBufferClass.getDeclaredMethod(
                        "createFromGraphicBuffer",
                        graphicBufferClass,
                    )
                    val hardwareBuffer = create.invoke(null, graphicBuffer)
                    val wrap = Bitmap::class.java.getDeclaredMethod(
                        "wrapHardwareBuffer",
                        hardwareBufferClass,
                        colorSpaceClass,
                    )
                    val bitmap = wrap.invoke(null, hardwareBuffer, colorSpace)
                    if (bitmap is Bitmap) return bitmap
                }
                throw IOException("surfacecontrol_screenshot_unsupported_bitmap_result")
            } catch (exception: ReflectiveOperationException) {
                throw IOException(
                    "surfacecontrol_screenshot_buffer_convert_failed class=" +
                        result.javaClass.name,
                    exception,
                )
            }
        }

        private fun encodeMp4Frames(
            width: Int,
            height: Int,
            fps: Int,
            frames: Int,
            bitrate: Int,
        ): ByteArray {
            val choice = chooseH264Encoder(mediaCodecPort)
            val file = processAssetPort.createTempFile(
                "smartisax-portal-",
                ".mp4",
                processAssetPort.cacheDirectory(service),
            )
            var codec: MediaCodec? = null
            val muxer = Mp4MuxerState(file, mediaCodecPort)
            try {
                val format = mediaCodecPort.createVideoFormat("video/avc", width, height)
                mediaCodecPort.setFormatInteger(
                    format,
                    MediaFormat.KEY_COLOR_FORMAT,
                    choice.colorFormat,
                )
                mediaCodecPort.setFormatInteger(format, MediaFormat.KEY_BIT_RATE, bitrate)
                mediaCodecPort.setFormatInteger(format, MediaFormat.KEY_FRAME_RATE, fps)
                mediaCodecPort.setFormatInteger(format, MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                codec = mediaCodecPort.createCodec(choice.name)
                mediaCodecPort.configureCodec(codec, format, MediaCodec.CONFIGURE_FLAG_ENCODE)
                mediaCodecPort.startCodec(codec)
                val info = mediaCodecPort.newBufferInfo()
                val frameDurationUs = 1000000L / Math.max(1, fps)
                for (frame in 0 until frames) {
                    queueH264Frame(
                        codec,
                        width,
                        height,
                        choice.colorFormat,
                        frame * frameDurationUs,
                    )
                    drainMp4(codec, info, muxer, false, mediaCodecPort)
                    if (frame + 1 < frames) {
                        runtime.sleep(Math.max(1, 1000 / Math.max(1, fps)).toLong())
                    }
                }
                queueH264Eos(codec, frames * frameDurationUs, mediaCodecPort)
                drainMp4(codec, info, muxer, true, mediaCodecPort)
                resourceCloser.closeMuxer(muxer)
                return readFileLimited(
                    file,
                    16 * 1024 * 1024,
                    processAssetPort,
                    resourceCloser,
                )
            } catch (exception: IOException) {
                throw exception
            } catch (exception: Exception) {
                throw IOException("mp4_encode_failed", exception)
            } finally {
                resourceCloser.closeMuxer(muxer)
                resourceCloser.stopAndReleaseCodec(codec)
                resourceCloser.deleteFile(file)
            }
        }

        private fun indexHtml(): String {
            var input: InputStream? = null
            try {
                input = processAssetPort.openAsset(service, "portal/index.html")
                return readLimited(input, 256 * 1024, processAssetPort).toString("UTF-8")
            } catch (exception: Exception) {
                return "<!doctype html><html><head><meta charset=\"utf-8\">" +
                    "<title>Smartisax Portal</title></head><body>" +
                    "<h1>Smartisax Portal</h1><pre>portal_asset_load_failed: " +
                    exception.toString() +
                    "</pre></body></html>"
            } finally {
                if (input != null) {
                    try {
                        resourceCloser.closeStream(input)
                    } catch (_: IOException) {
                    }
                }
            }
        }

        private fun getprop(name: String): String =
            readGetprop(name, processAssetPort, resourceCloser)

        @Throws(IOException::class)
        private fun writeJson(
            socket: Socket,
            code: Int,
            reason: String,
            json: JSONObject,
        ) {
            writeText(
                socket,
                code,
                reason,
                "application/json; charset=utf-8",
                json.toString(),
            )
        }

        @Throws(IOException::class)
        private fun writeBytes(
            socket: Socket,
            code: Int,
            reason: String,
            contentType: String,
            body: ByteArray,
        ) {
            val output = socketPort.output(socket)
            val writer = BufferedWriter(OutputStreamWriter(output, StandardCharsets.UTF_8))
            writer.write("HTTP/1.1 $code $reason\r\n")
            writer.write("Content-Type: $contentType\r\n")
            writer.write("Content-Length: ${body.size}\r\n")
            writeSecurityHeaders(writer)
            writer.write("\r\n")
            writer.flush()
            output.write(body)
            output.flush()
        }

        @Throws(IOException::class)
        private fun writeText(
            socket: Socket,
            code: Int,
            reason: String,
            contentType: String,
            body: String,
        ) {
            val bytes = body.toByteArray(StandardCharsets.UTF_8)
            writeBytes(socket, code, reason, contentType, bytes)
        }

        private companion object {
            private fun supportsMime(info: MediaCodecInfo, mime: String): Boolean {
                for (type in info.supportedTypes) {
                    if (mime.equals(type, ignoreCase = true)) return true
                }
                return false
            }

            private fun intArray(values: IntArray?): JSONArray {
                val json = JSONArray()
                if (values != null) {
                    for (value in values) json.put(value)
                }
                return json
            }

            @Throws(JSONException::class)
            private fun profileLevels(
                values: Array<MediaCodecInfo.CodecProfileLevel>?,
            ): JSONArray {
                val json = JSONArray()
                if (values != null) {
                    for (value in values) {
                        val entry = JSONObject()
                        entry.put("profile", value.profile)
                        entry.put("level", value.level)
                        json.put(entry)
                    }
                }
                return json
            }

            @Throws(JSONException::class)
            private fun videoCapabilities(
                caps: MediaCodecInfo.VideoCapabilities?,
            ): JSONObject {
                val json = JSONObject()
                if (caps == null) return json
                json.put("widthAlignment", caps.widthAlignment)
                json.put("heightAlignment", caps.heightAlignment)
                val widths: Range<Int>? = caps.supportedWidths
                val heights: Range<Int>? = caps.supportedHeights
                if (widths != null) {
                    json.put("minWidth", widths.lower)
                    json.put("maxWidth", widths.upper)
                }
                if (heights != null) {
                    json.put("minHeight", heights.lower)
                    json.put("maxHeight", heights.upper)
                }
                return json
            }

            private fun clamp(value: Int, minimum: Int, maximum: Int): Int =
                Math.max(minimum, Math.min(maximum, value))

            private fun constantTimeEquals(expected: String?, actual: String?): Boolean {
                if (expected == null || actual == null) return false
                var difference = expected.length xor actual.length
                val maximum = Math.max(expected.length, actual.length)
                for (index in 0 until maximum) {
                    val left = if (index < expected.length) expected[index].code else 0
                    val right = if (index < actual.length) actual[index].code else 0
                    difference = difference or (left xor right)
                }
                return difference == 0
            }

            @Throws(IOException::class)
            private fun queueH264Eos(
                codec: MediaCodec,
                ptsUs: Long,
                mediaCodecPort: MediaCodecPort,
            ) {
                val inputIndex = mediaCodecPort.dequeueInputBuffer(codec, 1000000)
                if (inputIndex < 0) throw IOException("h264_eos_input_buffer_timeout")
                mediaCodecPort.queueInputBuffer(
                    codec,
                    inputIndex,
                    0,
                    0,
                    ptsUs,
                    MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                )
            }

            @Throws(IOException::class)
            private fun drainH264(
                codec: MediaCodec,
                info: MediaCodec.BufferInfo,
                out: ByteArrayOutputStream,
                waitForEos: Boolean,
                mediaCodecPort: MediaCodecPort,
            ) {
                while (true) {
                    val outputIndex = mediaCodecPort.dequeueOutputBuffer(
                        codec,
                        info,
                        if (waitForEos) 1000000 else 1000,
                    )
                    if (outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        if (!waitForEos) return
                        continue
                    }
                    if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val format = mediaCodecPort.outputFormat(codec)
                        appendCsd(out, format, "csd-0", mediaCodecPort)
                        appendCsd(out, format, "csd-1", mediaCodecPort)
                        continue
                    }
                    if (outputIndex < 0) continue
                    val output = mediaCodecPort.outputBuffer(codec, outputIndex)
                    if (output != null && info.size > 0) {
                        output.position(info.offset)
                        output.limit(info.offset + info.size)
                        appendAnnexB(out, output.slice())
                    }
                    val eos = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                    mediaCodecPort.releaseOutputBuffer(codec, outputIndex, false)
                    if (eos || !waitForEos) return
                }
            }

            private fun appendCsd(
                out: ByteArrayOutputStream,
                format: MediaFormat,
                key: String,
                mediaCodecPort: MediaCodecPort,
            ) {
                val csd = mediaCodecPort.formatByteBuffer(format, key)
                if (csd != null) appendAnnexB(out, csd.slice())
            }

            private fun bitmapToYuv420(
                bitmap: Bitmap,
                colorFormat: Int,
                mediaCodecPort: MediaCodecPort,
            ): ByteArray {
                val width = bitmap.width
                val height = bitmap.height
                val frameSize = width * height
                val pixels = IntArray(frameSize)
                val yuv = ByteArray(frameSize * 3 / 2)
                val planar =
                    colorFormat == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar
                var uIndex = frameSize
                var vIndex = frameSize + frameSize / 4
                var uvIndex = frameSize
                mediaCodecPort.getBitmapPixels(
                    bitmap,
                    pixels,
                    0,
                    width,
                    0,
                    0,
                    width,
                    height,
                )
                for (y in 0 until height) {
                    for (x in 0 until width) {
                        val argb = pixels[y * width + x]
                        val red = argb shr 16 and 0xff
                        val green = argb shr 8 and 0xff
                        val blue = argb and 0xff
                        val yy = clampByte(
                            ((66 * red + 129 * green + 25 * blue + 128) shr 8) + 16,
                        )
                        val uu = clampByte(
                            ((-38 * red - 74 * green + 112 * blue + 128) shr 8) + 128,
                        )
                        val vv = clampByte(
                            ((112 * red - 94 * green - 18 * blue + 128) shr 8) + 128,
                        )
                        yuv[y * width + x] = yy.toByte()
                        if (y and 1 == 0 && x and 1 == 0) {
                            if (planar) {
                                yuv[uIndex++] = uu.toByte()
                                yuv[vIndex++] = vv.toByte()
                            } else {
                                yuv[uvIndex++] = uu.toByte()
                                yuv[uvIndex++] = vv.toByte()
                            }
                        }
                    }
                }
                return yuv
            }

            @Throws(IOException::class)
            private fun chooseH264Encoder(
                mediaCodecPort: MediaCodecPort,
            ): H264EncoderChoice {
                val codecInfos = mediaCodecPort.codecInfos()
                var fallback: H264EncoderChoice? = null
                for (info in codecInfos) {
                    if (!info.isEncoder || !supportsMime(info, "video/avc")) continue
                    val caps = info.getCapabilitiesForType("video/avc")
                    for (color in caps.colorFormats) {
                        if (isPreferredYuv420(color)) {
                            return H264EncoderChoice(info.name, color)
                        }
                        if (
                            fallback == null &&
                            color != MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                        ) {
                            fallback = H264EncoderChoice(info.name, color)
                        }
                    }
                }
                return fallback ?: throw IOException("no_bytebuffer_h264_encoder")
            }

            private fun isPreferredYuv420(colorFormat: Int): Boolean {
                return colorFormat ==
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar ||
                    colorFormat ==
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar ||
                    colorFormat ==
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
            }

            private fun appendAnnexB(out: ByteArrayOutputStream, buffer: ByteBuffer) {
                val bytes = ByteArray(buffer.remaining())
                buffer.get(bytes)
                if (startsWithStartCode(bytes)) {
                    out.write(bytes, 0, bytes.size)
                    return
                }
                if (appendAvccAsAnnexB(out, bytes)) return
                out.write(0)
                out.write(0)
                out.write(0)
                out.write(1)
                out.write(bytes, 0, bytes.size)
            }

            private fun appendAvccAsAnnexB(
                out: ByteArrayOutputStream,
                bytes: ByteArray,
            ): Boolean {
                var offset = 0
                var wrote = false
                while (offset + 4 <= bytes.size) {
                    val length =
                        (bytes[offset].toInt() and 0xff shl 24) or
                            (bytes[offset + 1].toInt() and 0xff shl 16) or
                            (bytes[offset + 2].toInt() and 0xff shl 8) or
                            (bytes[offset + 3].toInt() and 0xff)
                    offset += 4
                    if (length <= 0 || offset + length > bytes.size) return false
                    out.write(0)
                    out.write(0)
                    out.write(0)
                    out.write(1)
                    out.write(bytes, offset, length)
                    offset += length
                    wrote = true
                }
                return wrote && offset == bytes.size
            }

            private fun containsStartCode(bytes: ByteArray): Boolean {
                for (index in 0..bytes.size - 4) {
                    if (
                        bytes[index].toInt() == 0 &&
                        bytes[index + 1].toInt() == 0 &&
                        (
                            bytes[index + 2].toInt() == 1 ||
                                (
                                    index + 3 < bytes.size &&
                                        bytes[index + 2].toInt() == 0 &&
                                        bytes[index + 3].toInt() == 1
                                )
                        )
                    ) {
                        return true
                    }
                }
                return false
            }

            private fun startsWithStartCode(bytes: ByteArray): Boolean {
                return bytes.size >= 4 &&
                    bytes[0].toInt() == 0 &&
                    bytes[1].toInt() == 0 &&
                    (
                        bytes[2].toInt() == 1 ||
                            (bytes[2].toInt() == 0 && bytes[3].toInt() == 1)
                    )
            }

            @Throws(IOException::class)
            private fun rtpDumpFromAnnexB(
                annexb: ByteArray,
                fps: Int,
                payloadMax: Int,
            ): ByteArray {
                val nals = splitAnnexBNals(annexb)
                if (nals.isEmpty()) throw IOException("rtp_packetizer_no_nals")
                val out = ByteArrayOutputStream(annexb.size + nals.size * 16)
                var sequence = 1
                var timestamp = 0x53584f53L
                val ssrc = 0x53585232
                val frameTicks = Math.max(1, 90000 / Math.max(1, fps))
                var sawVclForTimestamp = false
                for (nal in nals) {
                    if (nal.isEmpty()) continue
                    val nalType = nal[0].toInt() and 0x1f
                    val vcl = nalType == 1 || nalType == 5
                    if (vcl && sawVclForTimestamp) {
                        timestamp = (timestamp + frameTicks) and 0xffffffffL
                        sawVclForTimestamp = false
                    }
                    sequence = writeRtpNal(
                        out,
                        nal,
                        sequence,
                        timestamp,
                        ssrc,
                        vcl,
                        payloadMax,
                    )
                    if (vcl) sawVclForTimestamp = true
                }
                return out.toByteArray()
            }

            private fun splitAnnexBNals(bytes: ByteArray): List<ByteArray> {
                val starts = ArrayList<Int>()
                var index = 0
                while (index + 3 < bytes.size) {
                    val length = startCodeLength(bytes, index)
                    if (length > 0) {
                        starts.add(index)
                        index += length
                        continue
                    }
                    index += 1
                }
                val nals = ArrayList<ByteArray>()
                for (startIndex in starts.indices) {
                    val start = starts[startIndex]
                    val prefix = startCodeLength(bytes, start)
                    val nalStart = start + prefix
                    var nalEnd = if (startIndex + 1 < starts.size) {
                        starts[startIndex + 1]
                    } else {
                        bytes.size
                    }
                    while (nalEnd > nalStart && bytes[nalEnd - 1].toInt() == 0) {
                        nalEnd -= 1
                    }
                    if (nalEnd > nalStart) {
                        val nal = ByteArray(nalEnd - nalStart)
                        System.arraycopy(bytes, nalStart, nal, 0, nal.size)
                        nals.add(nal)
                    }
                }
                return nals
            }

            private fun startCodeLength(bytes: ByteArray, offset: Int): Int {
                if (
                    offset + 3 <= bytes.size &&
                    bytes[offset].toInt() == 0 &&
                    bytes[offset + 1].toInt() == 0 &&
                    bytes[offset + 2].toInt() == 1
                ) {
                    return 3
                }
                if (
                    offset + 4 <= bytes.size &&
                    bytes[offset].toInt() == 0 &&
                    bytes[offset + 1].toInt() == 0 &&
                    bytes[offset + 2].toInt() == 0 &&
                    bytes[offset + 3].toInt() == 1
                ) {
                    return 4
                }
                return 0
            }

            @Throws(IOException::class)
            private fun writeRtpNal(
                out: ByteArrayOutputStream,
                nal: ByteArray,
                initialSequence: Int,
                timestamp: Long,
                ssrc: Int,
                marker: Boolean,
                payloadMax: Int,
            ): Int {
                var sequence = initialSequence
                if (nal.size <= payloadMax) {
                    writeRtpDumpPacket(out, nal, sequence, timestamp, ssrc, marker)
                    return (sequence + 1) and 0xffff
                }
                val nalHeader = nal[0].toInt() and 0xff
                val fuIndicator = nalHeader and 0xe0 or 28
                val nalType = nalHeader and 0x1f
                var offset = 1
                val chunkMax = Math.max(2, payloadMax - 2)
                var start = true
                while (offset < nal.size) {
                    val chunk = Math.min(chunkMax, nal.size - offset)
                    val end = offset + chunk >= nal.size
                    val payload = ByteArray(chunk + 2)
                    payload[0] = fuIndicator.toByte()
                    payload[1] = (
                        (if (start) 0x80 else 0) or
                            (if (end) 0x40 else 0) or
                            nalType
                        ).toByte()
                    System.arraycopy(nal, offset, payload, 2, chunk)
                    writeRtpDumpPacket(
                        out,
                        payload,
                        sequence,
                        timestamp,
                        ssrc,
                        marker && end,
                    )
                    sequence = (sequence + 1) and 0xffff
                    offset += chunk
                    start = false
                }
                return sequence
            }

            @Throws(IOException::class)
            private fun writeRtpDumpPacket(
                out: ByteArrayOutputStream,
                payload: ByteArray,
                sequence: Int,
                timestamp: Long,
                ssrc: Int,
                marker: Boolean,
            ) {
                val length = 12 + payload.size
                if (length > 65535) throw IOException("rtp_packet_too_large")
                out.write(length shr 8 and 0xff)
                out.write(length and 0xff)
                out.write(0x80)
                out.write((if (marker) 0x80 else 0) or 96)
                out.write(sequence shr 8 and 0xff)
                out.write(sequence and 0xff)
                writeUint32(out, timestamp)
                writeUint32(out, ssrc.toLong() and 0xffffffffL)
                out.write(payload, 0, payload.size)
            }

            private fun writeUint32(out: ByteArrayOutputStream, value: Long) {
                out.write((value shr 24 and 0xff).toInt())
                out.write((value shr 16 and 0xff).toInt())
                out.write((value shr 8 and 0xff).toInt())
                out.write((value and 0xff).toInt())
            }

            @Throws(IOException::class)
            private fun drainMp4(
                codec: MediaCodec,
                info: MediaCodec.BufferInfo,
                muxer: Mp4MuxerState,
                waitForEos: Boolean,
                mediaCodecPort: MediaCodecPort,
            ) {
                while (true) {
                    val outputIndex = mediaCodecPort.dequeueOutputBuffer(
                        codec,
                        info,
                        if (waitForEos) 1000000 else 1000,
                    )
                    if (outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        if (!waitForEos) return
                        continue
                    }
                    if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        muxer.start(mediaCodecPort.outputFormat(codec))
                        continue
                    }
                    if (outputIndex < 0) continue
                    val output = mediaCodecPort.outputBuffer(codec, outputIndex)
                    if (
                        output != null &&
                        info.size > 0 &&
                        info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0
                    ) {
                        if (!muxer.started) {
                            throw IOException("mp4_muxer_not_started_before_sample")
                        }
                        output.position(info.offset)
                        output.limit(info.offset + info.size)
                        mediaCodecPort.writeMuxerSample(
                            muxer.muxer!!,
                            muxer.track,
                            output,
                            info,
                        )
                    }
                    val eos = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                    mediaCodecPort.releaseOutputBuffer(codec, outputIndex, false)
                    if (eos || !waitForEos) return
                }
            }

            @Throws(IOException::class)
            private fun readFileLimited(
                file: File,
                maxBytes: Int,
                processAssetPort: ProcessAssetPort,
                resourceCloser: ResourceCloser,
            ): ByteArray {
                if (processAssetPort.fileLength(file) > maxBytes) {
                    throw IOException("file_output_too_large")
                }
                var input: FileInputStream? = null
                try {
                    input = processAssetPort.openFile(file)
                    return readLimited(input, maxBytes, processAssetPort).toByteArray()
                } finally {
                    resourceCloser.closeStream(input)
                }
            }

            private fun queryInt(
                request: HttpRequest,
                key: String,
                defaultValue: Int,
                minimum: Int,
                maximum: Int,
            ): Int {
                val value = queryValue(request.query, key)
                if (value.isEmpty()) return defaultValue
                return try {
                    clamp(value.toInt(), minimum, maximum)
                } catch (_: NumberFormatException) {
                    defaultValue
                }
            }

            private fun queryValue(query: String?, key: String): String {
                if (query.isNullOrEmpty()) return ""
                try {
                    for (part in query.split("&")) {
                        val at = part.indexOf('=')
                        val name = if (at >= 0) part.substring(0, at) else part
                        if (key == URLDecoder.decode(name, "UTF-8")) {
                            return URLDecoder.decode(
                                if (at >= 0) part.substring(at + 1) else "",
                                "UTF-8",
                            )
                        }
                    }
                } catch (_: Exception) {
                }
                return ""
            }

            private fun align(value: Int, multiple: Int): Int =
                (Math.max(1, value) + multiple - 1) / multiple * multiple

            private fun clampByte(value: Int): Int = Math.max(0, Math.min(255, value))

            private fun isPng(bytes: ByteArray): Boolean {
                return bytes.size >= 8 &&
                    bytes[0].toInt() and 0xff == 0x89 &&
                    bytes[1].toInt() == 0x50 &&
                    bytes[2].toInt() == 0x4e &&
                    bytes[3].toInt() == 0x47 &&
                    bytes[4].toInt() == 0x0d &&
                    bytes[5].toInt() == 0x0a &&
                    bytes[6].toInt() == 0x1a &&
                    bytes[7].toInt() == 0x0a
            }

            @Throws(IOException::class)
            private fun readLimited(
                input: InputStream,
                maxBytes: Int,
                processAssetPort: ProcessAssetPort,
            ): ByteArrayOutputStream {
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = processAssetPort.read(input, buffer, 0, buffer.size)
                    if (read < 0) break
                    total += read
                    if (total > maxBytes) throw IOException("process_output_too_large")
                    out.write(buffer, 0, read)
                }
                return out
            }

            @Throws(JSONException::class)
            private fun errorJson(error: String): JSONObject {
                val json = JSONObject()
                json.put("ok", false)
                json.put("error", error)
                return json
            }

            private fun formValue(body: String, key: String): String {
                try {
                    for (part in body.split("&")) {
                        val at = part.indexOf('=')
                        if (at < 0) continue
                        val name = URLDecoder.decode(part.substring(0, at), "UTF-8")
                        if (key == name) {
                            return URLDecoder.decode(part.substring(at + 1), "UTF-8")
                        }
                    }
                } catch (_: Exception) {
                }
                return ""
            }

            private fun readGetprop(
                name: String,
                processAssetPort: ProcessAssetPort,
                resourceCloser: ResourceCloser,
            ): String {
                var process: Process? = null
                try {
                    process = processAssetPort.startGetprop(name)
                    val out = ByteArrayOutputStream()
                    val input = process.inputStream
                    val buffer = ByteArray(256)
                    while (true) {
                        val read = processAssetPort.read(input, buffer, 0, buffer.size)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                    }
                    return out.toString("UTF-8").trim()
                } catch (_: Exception) {
                    return ""
                } finally {
                    try {
                        if (process != null) processAssetPort.destroyProcess(process)
                    } finally {
                        resourceCloser.closeStream(process?.inputStream)
                    }
                }
            }

            @Throws(IOException::class)
            private fun writeJson(
                socket: Socket,
                code: Int,
                reason: String,
                json: JSONObject,
            ) {
                writeText(
                    socket,
                    code,
                    reason,
                    "application/json; charset=utf-8",
                    json.toString(),
                )
            }

            @Throws(IOException::class)
            private fun writeSecurityHeaders(writer: BufferedWriter) {
                writer.write("Cache-Control: no-store\r\n")
                writer.write("Connection: close\r\n")
                writer.write("X-Content-Type-Options: nosniff\r\n")
                writer.write("Referrer-Policy: no-referrer\r\n")
                writer.write("Cross-Origin-Resource-Policy: same-origin\r\n")
                writer.write("X-Frame-Options: DENY\r\n")
                writer.write(
                    "Content-Security-Policy: default-src 'self'; connect-src 'self'; " +
                        "img-src 'self' data: blob:; media-src 'self' blob:; " +
                        "style-src 'unsafe-inline'; script-src 'unsafe-inline'; " +
                        "object-src 'none'; base-uri 'none'; frame-ancestors 'none'\r\n",
                )
            }

            @Throws(IOException::class)
            private fun writeBytes(
                socket: Socket,
                code: Int,
                reason: String,
                contentType: String,
                body: ByteArray,
            ) {
                val writer = BufferedWriter(
                    OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8),
                )
                writer.write("HTTP/1.1 $code $reason\r\n")
                writer.write("Content-Type: $contentType\r\n")
                writer.write("Content-Length: ${body.size}\r\n")
                writeSecurityHeaders(writer)
                writer.write("\r\n")
                writer.flush()
                socket.getOutputStream().write(body)
                socket.getOutputStream().flush()
            }

            @Throws(IOException::class)
            private fun writeText(
                socket: Socket,
                code: Int,
                reason: String,
                contentType: String,
                body: String,
            ) {
                val bytes = body.toByteArray(StandardCharsets.UTF_8)
                val writer = BufferedWriter(
                    OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8),
                )
                writer.write("HTTP/1.1 $code $reason\r\n")
                writer.write("Content-Type: $contentType\r\n")
                writer.write("Content-Length: ${bytes.size}\r\n")
                writeSecurityHeaders(writer)
                writer.write("\r\n")
                writer.flush()
                socket.getOutputStream().write(bytes)
                socket.getOutputStream().flush()
            }
        }
    }
}
