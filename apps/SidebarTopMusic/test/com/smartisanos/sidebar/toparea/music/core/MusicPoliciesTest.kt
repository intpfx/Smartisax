package com.smartisanos.sidebar.toparea.music.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicPoliciesTest {
    private fun session(
        id: String,
        playing: Boolean = false,
        activity: Long = 0L,
        title: String = id,
    ) = MusicSessionSnapshot(
        sourceId = id,
        packageName = "player.$id",
        title = title,
        artist = "artist",
        isPlaying = playing,
        lastActivityElapsedRealtimeMs = activity,
        capabilities = MusicCapabilities(canPlayPause = true),
    )

    @Test
    fun playingSessionWinsOverMoreRecentPausedSession() {
        val selected = selectPrimarySession(
            listOf(session("paused", activity = 9_000L), session("playing", playing = true, activity = 1L)),
        )
        assertEquals("playing", selected?.sourceId)
    }

    @Test
    fun metadataEmptySessionsAreIgnored() {
        val empty = session("empty", title = "").copy(artist = "")
        assertNull(selectPrimarySession(listOf(empty)))
    }

    @Test
    fun projectedPositionAdvancesOnlyWhilePlayingAndClampsToDuration() {
        val playing = session("p", playing = true).copy(
            positionMs = 4_000L,
            durationMs = 5_000L,
            updatedElapsedRealtimeMs = 10_000L,
        )
        assertEquals(5_000L, projectPosition(playing, 12_000L))
        assertEquals(4_000L, projectPosition(playing.copy(isPlaying = false), 12_000L))
    }

    @Test
    fun compatibleBinderSnapshotRepairsStaleSmartisanTimingAndSeekCapability() {
        val mediaSession = session("media", playing = true, activity = 100L).copy(
            packageName = "com.smartisanos.music",
            title = "爱的飞行日记",
            artist = "周杰伦&杨瑞代",
            durationMs = 0L,
            positionMs = 0L,
            updatedElapsedRealtimeMs = 100L,
            capabilities = MusicCapabilities(canPlayPause = true, canSeek = false),
        )
        val binder = mediaSession.copy(
            sourceId = "binder",
            durationMs = 254_786L,
            positionMs = 125_598L,
            updatedElapsedRealtimeMs = 1_000L,
            lastActivityElapsedRealtimeMs = 1_000L,
            capabilities = MusicCapabilities(
                canPrevious = true,
                canPlayPause = true,
                canNext = true,
                canSeek = true,
            ),
        )

        val merged = mergeCompatibleSession(mediaSession, binder)

        assertEquals("media", merged.sourceId)
        assertEquals(254_786L, merged.durationMs)
        assertEquals(125_598L, merged.positionMs)
        assertEquals(1_000L, merged.updatedElapsedRealtimeMs)
        assertTrue(merged.capabilities.canSeek)
        assertTrue(merged.capabilities.canPrevious)
        assertTrue(merged.capabilities.canNext)
    }

    @Test
    fun staleBinderFromAnotherTrackIsNotMerged() {
        val mediaSession = session("media").copy(
            packageName = "com.smartisanos.music",
            title = "爱的飞行日记",
            artist = "周杰伦&杨瑞代",
        )
        val previousTrack = mediaSession.copy(
            sourceId = "binder",
            title = "爱你没差",
            capabilities = MusicCapabilities(canSeek = true),
        )

        assertEquals(mediaSession, mergeCompatibleSession(mediaSession, previousTrack))
    }

    @Test
    fun mediaCandidateSelectionUsesTitleThenArtistAndAlbum() {
        val snapshot = session("media").copy(
            title = "爱的飞行日记",
            artist = "周杰伦&杨瑞代",
            album = "跨时代",
        )
        val selected = selectBestAudioPath(
            snapshot,
            listOf(
                AudioFileCandidate("/wrong.flac", "爱的飞行日记", "其他歌手", "合集"),
                AudioFileCandidate("/right.flac", "爱的飞行日记", "周杰伦 / 杨瑞代", "跨时代"),
            ),
        )

        assertEquals("/right.flac", selected)
    }

    @Test
    fun lyricSelectionUsesLastTimestampAtOrBeforePosition() {
        val lines = listOf(
            TimedLyricLine(1_000L, "a"),
            TimedLyricLine(2_000L, "b"),
            TimedLyricLine(3_000L, "c"),
        )
        assertNull(selectLyricLine(lines, 999L))
        assertEquals(0, selectLyricLine(lines, 1_000L))
        assertEquals(1, selectLyricLine(lines, 2_999L))
        assertEquals(2, selectLyricLine(lines, 9_999L))
    }

    @Test
    fun longCurrentLyricShrinksToOneLineButKeepsReadableMinimum() {
        assertEquals(
            70f,
            fitSingleLineTextSizePx(
                measuredWidthAtMaxPx = 1_000f,
                maxTextSizePx = 100f,
                minTextSizePx = 60f,
                availableWidthPx = 700f,
            ),
            0.001f,
        )
        assertEquals(
            60f,
            fitSingleLineTextSizePx(
                measuredWidthAtMaxPx = 2_000f,
                maxTextSizePx = 100f,
                minTextSizePx = 60f,
                availableWidthPx = 700f,
            ),
            0.001f,
        )
    }

    @Test
    fun referenceLayoutProtectsHoleAndNeverCrossesTitleSlot() {
        val layout = planMusicLayout(widthPx = 1080, heightPx = 437, density = 2.5f)
        assertEquals(IntRect(0, 0, 1080, 437), layout.bounds)
        assertTrue(layout.punchCoreRadius > 0)
        assertTrue(layout.punchFadeRadius > layout.punchCoreRadius)
        assertEquals(437, layout.progressTrack.bottom)
        assertEquals(437, layout.progressTouchBounds.bottom)
        assertEquals(10, layout.progressTrack.height)
        assertEquals(120, layout.progressTouchBounds.height)
        assertTrue(layout.previousControl.bottom <= 437)
        assertTrue(layout.playPauseControl.bottom <= 437)
        assertTrue(layout.nextControl.bottom <= 437)
        assertTrue(layout.controlMetadataX < layout.controlTimeRight)
        assertEquals(layout.currentLyricX, layout.currentLyricSecondX)
        assertEquals(layout.currentLyricFirstBaseline, layout.currentLyricSecondBaseline)
    }

    @Test
    fun referenceLyricsUseTheCanvasWidthAndLeaveTheMetadataAreaClear() {
        val layout = planMusicLayout(widthPx = 1080, heightPx = 437, density = 2.5f)

        assertTrue(layout.currentLyricMaxWidth >= 950)
        assertTrue(layout.nextLyricBaseline < layout.controlTitleBaseline)
    }

    @Test
    fun referenceControlsAreCenteredAndUseLargeIndependentTouchTargets() {
        val layout = planMusicLayout(widthPx = 1080, heightPx = 437, density = 2.5f)

        assertEquals(310, (layout.previousControl.left + layout.previousControl.right) / 2)
        assertEquals(540, (layout.playPauseControl.left + layout.playPauseControl.right) / 2)
        assertEquals(770, (layout.nextControl.left + layout.nextControl.right) / 2)
        assertEquals(160, layout.previousControl.width)
        assertEquals(200, layout.playPauseControl.width)
        assertEquals(160, layout.nextControl.width)
    }
}
