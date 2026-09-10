package com.smartisax.sidebar.preview

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Handler
import android.os.SystemClock
import com.smartisanos.sidebar.toparea.music.SidebarLyricsCallback
import com.smartisanos.sidebar.toparea.music.SidebarLyricsRepository
import com.smartisanos.sidebar.toparea.music.SidebarMusicEnvironment
import com.smartisanos.sidebar.toparea.music.SidebarMusicRuntime
import com.smartisanos.sidebar.toparea.music.SidebarMusicSessionCallback
import com.smartisanos.sidebar.toparea.music.core.MusicCapabilities
import com.smartisanos.sidebar.toparea.music.core.MusicSessionSnapshot
import com.smartisanos.sidebar.toparea.music.core.TimedLyricLine
import com.smartisanos.sidebar.toparea.music.core.projectPosition
import com.smartisanos.sidebar.toparea.music.core.trackId

class PreviewMusicEnvironment : SidebarMusicEnvironment {
    private val fixtureOrder = listOf(
        PreviewFixture.playing,
        PreviewFixture.longLyric,
        PreviewFixture.noArtwork,
        PreviewFixture.noSession,
    )
    private val fixtures = fixtureOrder.associateBy { fixture -> fixture.id }
    private var currentFixture = requireNotNull(fixtures[PreviewFixtureId.PLAYING])
    private var runtime: PreviewMusicRuntime? = null
    var onFixtureChanged: ((String) -> Unit)? = null

    fun selectFixture(id: String) {
        val fixture = requireNotNull(fixtures[id]) { "Unknown preview fixture: $id" }
        currentFixture = fixture
        onFixtureChanged?.invoke(fixture.id)
        runtime?.publish(fixture)
    }

    override fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()

    override fun createRuntime(
        context: Context,
        mainHandler: Handler,
        callback: SidebarMusicSessionCallback,
    ): SidebarMusicRuntime = PreviewMusicRuntime(callback) { delta ->
        selectAdjacent(delta)
    }.also { createdRuntime ->
        runtime = createdRuntime
        createdRuntime.publish(currentFixture)
    }

    override fun createLyricsRepository(context: Context, mainHandler: Handler): SidebarLyricsRepository =
        PreviewLyricsRepository(fixtures)

    private fun selectAdjacent(delta: Int) {
        val currentIndex = fixtureOrder.indexOfFirst { fixture -> fixture.id == currentFixture.id }
        val targetIndex = (currentIndex + delta).mod(fixtureOrder.size)
        selectFixture(fixtureOrder[targetIndex].id)
    }
}

object PreviewFixtureId {
    const val PLAYING: String = "playing"
    const val LONG_LYRIC: String = "long-lyric"
    const val NO_ARTWORK: String = "no-artwork"
    const val NO_SESSION: String = "no-session"
}

private data class PreviewFixture(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val positionMs: Long,
    val isPlaying: Boolean,
    val lyrics: List<TimedLyricLine>,
    val hasArtwork: Boolean = true,
    val hasSession: Boolean = true,
) {
    fun snapshot(nowMs: Long): MusicSessionSnapshot? = if (!hasSession) null else MusicSessionSnapshot(
        sourceId = id,
        packageName = "com.smartisax.sidebar.preview",
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        positionMs = positionMs,
        updatedElapsedRealtimeMs = nowMs,
        lastActivityElapsedRealtimeMs = nowMs,
        isPlaying = isPlaying,
        capabilities = MusicCapabilities(
            canPrevious = true,
            canPlayPause = true,
            canNext = true,
            canSeek = true,
        ),
    )

    companion object {
        val playing = PreviewFixture(
            id = PreviewFixtureId.PLAYING,
            title = "爱在西元前",
            artist = "周杰伦",
            album = "范特西",
            durationMs = 256_000L,
            positionMs = 127_000L,
            isPlaying = true,
            lyrics = listOf(
                TimedLyricLine(124_000L, "我们在时间之外重逢"),
                TimedLyricLine(128_000L, "风穿过旧城的拱门"),
                TimedLyricLine(132_000L, "记忆沿着唱针缓缓发亮"),
                TimedLyricLine(136_000L, "让所有未说完的故事继续"),
                TimedLyricLine(140_000L, "今夜仍在同一颗星下"),
            ),
        )

        val longLyric = PreviewFixture(
            id = PreviewFixtureId.LONG_LYRIC,
            title = "一首用来验证极端排版和溢出边界的长标题",
            artist = "预览夹具",
            album = "边界测试",
            durationMs = 318_000L,
            positionMs = 96_000L,
            isPlaying = false,
            lyrics = listOf(
                TimedLyricLine(84_000L, "这一行歌词被刻意写得非常非常长，用于确认它不会侵入底部控制区或越过播放器边界"),
            ),
        )

        val noArtwork = PreviewFixture(
            id = PreviewFixtureId.NO_ARTWORK,
            title = "去见你",
            artist = "房东的猫",
            album = "没有封面",
            durationMs = 224_000L,
            positionMs = 42_000L,
            isPlaying = true,
            lyrics = listOf(
                TimedLyricLine(34_000L, "沿着熟悉的街道"),
                TimedLyricLine(46_000L, "风从很远的地方吹来"),
            ),
            hasArtwork = false,
        )

        val noSession = PreviewFixture(
            id = PreviewFixtureId.NO_SESSION,
            title = "",
            artist = "",
            album = "",
            durationMs = 0L,
            positionMs = 0L,
            isPlaying = false,
            lyrics = emptyList(),
            hasArtwork = false,
            hasSession = false,
        )
    }
}

private class PreviewMusicRuntime(
    private val callback: SidebarMusicSessionCallback,
    private val navigate: (Int) -> Unit,
) : SidebarMusicRuntime {
    private var started = false
    private var fixture: PreviewFixture? = null
    private var snapshot: MusicSessionSnapshot? = null

    override fun start() {
        started = true
        fixture?.let { current -> emitFixture(current) }
    }

    override fun stop() {
        started = false
        callback.onSessionChanged(null, null)
    }

    override fun close() = stop()
    override fun previous() {
        navigate(-1)
    }
    override fun playPause() {
        val current = snapshot ?: return
        val now = SystemClock.elapsedRealtime()
        val updated = current.copy(
            positionMs = projectPosition(current, now),
            updatedElapsedRealtimeMs = now,
            lastActivityElapsedRealtimeMs = now,
            isPlaying = !current.isPlaying,
        )
        snapshot = updated
        callback.onSessionChanged(updated, createArtwork())
    }
    override fun next() {
        navigate(1)
    }
    override fun seekTo(positionMs: Long) {
        val current = snapshot ?: return
        val now = SystemClock.elapsedRealtime()
        val updated = current.copy(
            positionMs = positionMs.coerceIn(0L, current.durationMs),
            updatedElapsedRealtimeMs = now,
            lastActivityElapsedRealtimeMs = now,
        )
        snapshot = updated
        callback.onSessionChanged(updated, createArtwork())
    }

    fun publish(fixture: PreviewFixture) {
        this.fixture = fixture
        if (started) emitFixture(fixture)
    }

    private fun emitFixture(fixture: PreviewFixture) {
        val updated = fixture.snapshot(SystemClock.elapsedRealtime())
        snapshot = updated
        callback.onSessionChanged(updated, if (updated == null) null else createArtwork())
    }

    private fun createArtwork(): Bitmap? {
        if (fixture?.hasSession == false || fixture?.hasArtwork == false) return null
        val bitmap = Bitmap.createBitmap(320, 320, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f,
            0f,
            320f,
            320f,
            intArrayOf(Color.rgb(26, 16, 12), Color.rgb(153, 93, 43), Color.rgb(21, 42, 36)),
            null,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, 320f, 320f, paint)
        return bitmap
    }
}

private class PreviewLyricsRepository(
    private val fixtures: Map<String, PreviewFixture>,
) : SidebarLyricsRepository {
    override fun load(snapshot: MusicSessionSnapshot, callback: SidebarLyricsCallback) {
        callback.onLyricsLoaded(trackId(snapshot), fixtures[snapshot.sourceId]?.lyrics.orEmpty())
    }

    override fun cancel() = Unit
    override fun close() = Unit
}
