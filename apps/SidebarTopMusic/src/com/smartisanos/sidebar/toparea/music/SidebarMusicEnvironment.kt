package com.smartisanos.sidebar.toparea.music

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.SystemClock
import com.smartisanos.sidebar.toparea.music.core.MusicSessionSnapshot
import com.smartisanos.sidebar.toparea.music.core.TimedLyricLine

interface SidebarMusicRuntime {
    fun start()
    fun stop()
    fun close()
    fun previous()
    fun playPause()
    fun next()
    fun seekTo(positionMs: Long)
}

interface SidebarMusicSessionCallback {
    fun onSessionChanged(snapshot: MusicSessionSnapshot?, artwork: Bitmap?)
}

interface SidebarLyricsRepository {
    fun load(snapshot: MusicSessionSnapshot, callback: SidebarLyricsCallback)
    fun cancel()
    fun close()
}

interface SidebarLyricsCallback {
    fun onLyricsLoaded(trackId: String, lyrics: List<TimedLyricLine>)
}

interface SidebarMusicEnvironment {
    fun elapsedRealtimeMs(): Long

    fun createRuntime(
        context: Context,
        mainHandler: Handler,
        callback: SidebarMusicSessionCallback,
    ): SidebarMusicRuntime

    fun createLyricsRepository(context: Context, mainHandler: Handler): SidebarLyricsRepository
}

internal object DeviceSidebarMusicEnvironment : SidebarMusicEnvironment {
    override fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()

    override fun createRuntime(
        context: Context,
        mainHandler: Handler,
        callback: SidebarMusicSessionCallback,
    ): SidebarMusicRuntime = MusicRuntime(context, mainHandler, callback)

    override fun createLyricsRepository(context: Context, mainHandler: Handler): SidebarLyricsRepository =
        LocalLrcRepository(context, mainHandler)
}
