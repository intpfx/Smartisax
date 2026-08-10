package com.smartisax.sidebar.preview

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.smartisanos.sidebar.toparea.music.SidebarMusicSessionCallback
import com.smartisanos.sidebar.toparea.music.SidebarLyricsCallback
import com.smartisanos.sidebar.toparea.music.core.MusicSessionSnapshot
import com.smartisanos.sidebar.toparea.music.core.TimedLyricLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class PreviewMusicEnvironmentTest {
    @Test
    fun startingRuntimePublishesTheDefaultPlayingFixture() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val callback = RecordingCallback()
        val environment = PreviewMusicEnvironment()
        val runtime = environment.createRuntime(context, Handler(Looper.getMainLooper()), callback)

        runtime.start()

        assertEquals("爱在西元前", callback.snapshot?.title)
        assertEquals(true, callback.snapshot?.isPlaying)
        assertEquals(true, callback.snapshot?.capabilities?.canSeek)
        assertNotNull(callback.artwork)
    }

    @Test
    fun selectingFixturePublishesItsSnapshotAndLyrics() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val handler = Handler(Looper.getMainLooper())
        val sessionCallback = RecordingCallback()
        val lyricsCallback = RecordingLyricsCallback()
        val environment = PreviewMusicEnvironment()
        val runtime = environment.createRuntime(context, handler, sessionCallback)
        runtime.start()

        environment.selectFixture(PreviewFixtureId.LONG_LYRIC)
        val snapshot = requireNotNull(sessionCallback.snapshot)
        environment.createLyricsRepository(context, handler).load(snapshot, lyricsCallback)

        assertEquals(PreviewFixtureId.LONG_LYRIC, sessionCallback.snapshot?.sourceId)
        assertEquals(false, sessionCallback.snapshot?.isPlaying)
        assertEquals(true, lyricsCallback.lyrics.single().text.length > 28)
    }

    @Test
    fun seekingPublishesTheRequestedPreviewPosition() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val callback = RecordingCallback()
        val environment = PreviewMusicEnvironment()
        val runtime = environment.createRuntime(context, Handler(Looper.getMainLooper()), callback)
        runtime.start()

        runtime.seekTo(180_000L)

        assertEquals(180_000L, callback.snapshot?.positionMs)
        assertEquals(true, callback.snapshot?.isPlaying)
    }

    @Test
    fun playPauseTogglesThePublishedPlaybackState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val callback = RecordingCallback()
        val environment = PreviewMusicEnvironment()
        val runtime = environment.createRuntime(context, Handler(Looper.getMainLooper()), callback)
        runtime.start()

        runtime.playPause()
        assertEquals(false, callback.snapshot?.isPlaying)

        runtime.playPause()
        assertEquals(true, callback.snapshot?.isPlaying)
    }

    @Test
    fun noArtworkFixtureExercisesTheFallbackBackdrop() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val callback = RecordingCallback()
        val environment = PreviewMusicEnvironment()
        val runtime = environment.createRuntime(context, Handler(Looper.getMainLooper()), callback)
        runtime.start()

        environment.selectFixture(PreviewFixtureId.NO_ARTWORK)

        assertEquals(PreviewFixtureId.NO_ARTWORK, callback.snapshot?.sourceId)
        assertEquals(null, callback.artwork)
    }

    @Test
    fun noSessionFixtureExercisesTheWaitingState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val callback = RecordingCallback()
        val environment = PreviewMusicEnvironment()
        val runtime = environment.createRuntime(context, Handler(Looper.getMainLooper()), callback)
        runtime.start()

        environment.selectFixture(PreviewFixtureId.NO_SESSION)

        assertEquals(null, callback.snapshot)
        assertEquals(null, callback.artwork)
    }

    @Test
    fun previousAndNextCycleThroughPreviewFixtures() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val callback = RecordingCallback()
        val environment = PreviewMusicEnvironment()
        var selectedFixtureId: String? = null
        environment.onFixtureChanged = { id -> selectedFixtureId = id }
        val runtime = environment.createRuntime(context, Handler(Looper.getMainLooper()), callback)
        runtime.start()

        runtime.next()
        assertEquals(PreviewFixtureId.LONG_LYRIC, callback.snapshot?.sourceId)
        assertEquals(PreviewFixtureId.LONG_LYRIC, selectedFixtureId)

        runtime.previous()
        assertEquals(PreviewFixtureId.PLAYING, callback.snapshot?.sourceId)
    }

    private class RecordingCallback : SidebarMusicSessionCallback {
        var snapshot: MusicSessionSnapshot? = null
        var artwork: Bitmap? = null

        override fun onSessionChanged(snapshot: MusicSessionSnapshot?, artwork: Bitmap?) {
            this.snapshot = snapshot
            this.artwork = artwork
        }
    }

    private class RecordingLyricsCallback : SidebarLyricsCallback {
        var lyrics: List<TimedLyricLine> = emptyList()

        override fun onLyricsLoaded(trackId: String, lyrics: List<TimedLyricLine>) {
            this.lyrics = lyrics
        }
    }
}
