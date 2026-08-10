package com.smartisax.sidebar.preview

import android.widget.TextView
import com.smartisanos.sidebar.toparea.music.SidebarMusicView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class PreviewActivityTest {
    @Test
    fun activityShowsTheRealPlayerAtTheReferenceAspectRatio() {
        val activity = Robolectric.buildActivity(PreviewActivity::class.java).setup().visible().get()

        val player = activity.findViewById<SidebarMusicView>(R.id.preview_player)
        val fixtureLabel = activity.findViewById<TextView>(R.id.fixture_label)
        val expectedHeight = (activity.resources.displayMetrics.widthPixels * 437f / 1080f).roundToInt()

        assertNotNull(player)
        assertEquals(expectedHeight, player.layoutParams.height)
        assertEquals("播放中 · 常规歌词", fixtureLabel.text.toString())
    }
}
