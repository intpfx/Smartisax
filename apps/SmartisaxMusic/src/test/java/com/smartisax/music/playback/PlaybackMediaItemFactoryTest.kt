package com.smartisax.music.playback

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlaybackMediaItemFactoryTest {
    @Test
    fun `selected online track becomes a metadata-rich media item`() {
        val selection = OnlinePlaybackSelection(
            id = "track-7",
            title = "月亮",
            artists = listOf("Sia", "Guest"),
            album = "Night",
            pictureId = "picture-7",
            lyricId = "lyric-7",
            artworkUrl = "https://p1.music.126.net/cover.jpg",
        )

        val item = PlaybackMediaItemFactory.create(selection)

        assertEquals("track-7", item.mediaId)
        assertEquals(GdPlaybackUri.forTrack(selection.id), item.localConfiguration?.uri)
        assertEquals("月亮", item.mediaMetadata.title)
        assertEquals("Sia / Guest", item.mediaMetadata.artist)
        assertEquals("Night", item.mediaMetadata.albumTitle)
        assertEquals(Uri.parse(selection.artworkUrl), item.mediaMetadata.artworkUri)
        assertEquals("picture-7", item.mediaMetadata.extras?.getString(PlaybackMediaItemFactory.METADATA_PICTURE_ID))
        assertEquals("lyric-7", item.mediaMetadata.extras?.getString(PlaybackMediaItemFactory.METADATA_LYRIC_ID))
    }

    @Test
    fun `stable playback uri rejects authority and path confusion`() {
        val rejected = listOf(
            "smartisax-gd://attacker@netease/123",
            "smartisax-gd://netease:443/123",
            "smartisax-gd://netease/123?next=evil",
            "smartisax-gd://netease/123#fragment",
            "smartisax-gd://netease/123/456",
            "smartisax-gd://netease/%2E%2E",
        )

        rejected.forEach { assertNull(it, GdPlaybackUri.trackId(Uri.parse(it))) }
    }
}
