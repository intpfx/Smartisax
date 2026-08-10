package com.smartisanos.sidebar.toparea.music

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.graphics.Bitmap
import android.os.Handler
import android.os.IBinder
import android.os.Parcel
import android.os.SystemClock
import com.smartisanos.sidebar.toparea.music.core.MusicCapabilities
import com.smartisanos.sidebar.toparea.music.core.MusicSessionSnapshot
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

internal class SmartisanMusicBridge(
    context: Context,
    private val mainHandler: Handler,
    private val onSnapshot: (MusicSessionSnapshot?, Bitmap?) -> Unit,
) {
    private val appContext = context.applicationContext
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "SidebarMusicBinder").apply { isDaemon = true }
    }
    private val generation = AtomicInteger()
    private var binder: IBinder? = null
    private var bound = false

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            binder = service
            refresh()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            binder = null
            onSnapshot(null, null)
        }

        override fun onBindingDied(name: ComponentName?) {
            binder = null
            onSnapshot(null, null)
        }

        override fun onNullBinding(name: ComponentName?) {
            binder = null
            onSnapshot(null, null)
        }
    }

    fun start() {
        if (bound) return
        val intent = Intent(SERVICE_ACTION).setComponent(
            ComponentName(SMARTISAN_MUSIC_PACKAGE, SERVICE_CLASS),
        )
        bound = runCatching {
            appContext.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        }.getOrDefault(false)
    }

    fun stop() {
        generation.incrementAndGet()
        binder = null
        if (bound) {
            runCatching { appContext.unbindService(connection) }
        }
        bound = false
    }

    fun close() {
        stop()
        executor.shutdownNow()
    }

    fun refresh() {
        val currentBinder = binder ?: return
        val requestGeneration = generation.incrementAndGet()
        executor.execute {
            val result = runCatching { readSnapshot(currentBinder) }.getOrNull()
            mainHandler.post {
                if (result != null && requestGeneration == generation.get() && binder === currentBinder) {
                    onSnapshot(result.first, result.second)
                }
            }
        }
    }

    fun previous(): Boolean = sendOneWay(TRANSACTION_PREVIOUS)

    fun playPause(isPlaying: Boolean): Boolean =
        sendOneWay(if (isPlaying) TRANSACTION_PAUSE else TRANSACTION_PLAY)

    fun next(): Boolean = sendOneWay(TRANSACTION_NEXT)

    fun seekTo(positionMs: Long): Boolean {
        val accepted = sendLongOneWay(TRANSACTION_SEEK_TO, positionMs.coerceAtLeast(0L))
        if (accepted) {
            mainHandler.postDelayed({ refresh() }, SEEK_REFRESH_DELAY_MS)
        }
        return accepted
    }

    private fun readSnapshot(service: IBinder): Pair<MusicSessionSnapshot, Bitmap?> {
        val title = readString(service, TRANSACTION_TRACK_NAME).orEmpty().trim()
        val artist = readString(service, TRANSACTION_ARTIST_NAME).orEmpty().trim()
        val album = readString(service, TRANSACTION_ALBUM_NAME).orEmpty().trim()
        val playing = readBoolean(service, TRANSACTION_IS_PLAYING)
        val duration = readLong(service, TRANSACTION_DURATION).coerceAtLeast(0L)
        val position = readLong(service, TRANSACTION_POSITION).coerceAtLeast(0L)
        val artwork = runCatching { readBitmap(service, TRANSACTION_ALBUM_BITMAP) }.getOrNull()
        val now = SystemClock.elapsedRealtime()
        return MusicSessionSnapshot(
            sourceId = "$SMARTISAN_MUSIC_PACKAGE:binder",
            packageName = SMARTISAN_MUSIC_PACKAGE,
            title = title,
            artist = artist,
            album = album,
            durationMs = duration,
            positionMs = position,
            updatedElapsedRealtimeMs = now,
            lastActivityElapsedRealtimeMs = now,
            isPlaying = playing,
            capabilities = MusicCapabilities(
                canPrevious = true,
                canPlayPause = true,
                canNext = true,
                canSeek = true,
            ),
        ) to artwork
    }

    private fun sendOneWay(code: Int): Boolean {
        val service = binder ?: return false
        return runCatching {
            val data = Parcel.obtain()
            try {
                data.writeInterfaceToken(DESCRIPTOR)
                service.transact(code, data, null, IBinder.FLAG_ONEWAY)
            } finally {
                data.recycle()
            }
        }.getOrDefault(false)
    }

    private fun sendLongOneWay(code: Int, value: Long): Boolean {
        val service = binder ?: return false
        return runCatching {
            val data = Parcel.obtain()
            try {
                data.writeInterfaceToken(DESCRIPTOR)
                data.writeLong(value)
                service.transact(code, data, null, IBinder.FLAG_ONEWAY)
            } finally {
                data.recycle()
            }
        }.getOrDefault(false)
    }

    private fun readString(service: IBinder, code: Int): String? =
        transact(service, code) { reply -> reply.readString() }

    private fun readLong(service: IBinder, code: Int): Long =
        transact(service, code) { reply -> reply.readLong() }

    private fun readBoolean(service: IBinder, code: Int): Boolean =
        transact(service, code) { reply -> reply.readInt() != 0 }

    private fun readBitmap(service: IBinder, code: Int): Bitmap? = transact(service, code) { reply ->
        if (reply.readInt() != 0) Bitmap.CREATOR.createFromParcel(reply) else null
    }

    private fun <T> transact(service: IBinder, code: Int, read: (Parcel) -> T): T {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(DESCRIPTOR)
            check(service.transact(code, data, reply, 0)) { "Smartisan Music transaction rejected: $code" }
            reply.readException()
            return read(reply)
        } finally {
            reply.recycle()
            data.recycle()
        }
    }

    companion object {
        private const val SMARTISAN_MUSIC_PACKAGE = "com.smartisanos.music"
        private const val SERVICE_CLASS = "com.smartisanos.music.service.SmartisanMusicService"
        private const val SERVICE_ACTION = "com.smartisanos.music.action"
        private const val DESCRIPTOR = "com.smartisanos.music.ISmartisanosMusicService"

        private const val TRANSACTION_IS_PLAYING = 4
        private const val TRANSACTION_PAUSE = 6
        private const val TRANSACTION_PLAY = 7
        private const val TRANSACTION_PREVIOUS = 8
        private const val TRANSACTION_NEXT = 9
        private const val TRANSACTION_DURATION = 10
        private const val TRANSACTION_POSITION = 11
        private const val TRANSACTION_SEEK_TO = 12
        private const val TRANSACTION_TRACK_NAME = 13
        private const val TRANSACTION_ALBUM_NAME = 14
        private const val TRANSACTION_ARTIST_NAME = 16
        private const val TRANSACTION_ALBUM_BITMAP = 35
        private const val SEEK_REFRESH_DELAY_MS = 180L
    }
}
