package com.smartisanos.sidebar.toparea.music

import android.app.Activity
import android.content.Context
import android.os.Handler
import androidx.test.core.app.ApplicationProvider
import com.smartisanos.sidebar.toparea.music.core.MusicSessionSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [30])
class SidebarMusicViewEnvironmentTest {
    @Test
    fun installedEnvironmentCreatesRuntimeWhenViewIsAttached() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val runtime = RecordingRuntime()
        val environment = RecordingEnvironment(runtime)
        val activity = Robolectric.buildActivity(Activity::class.java).setup().visible().get()
        val view = SidebarMusicView(context).apply {
            installEnvironment(environment)
        }

        activity.setContentView(view)

        assertEquals(1, environment.runtimeCreations)
        assertEquals(1, environment.lyricsCreations)
    }

    private class RecordingEnvironment(
        private val runtime: RecordingRuntime,
    ) : SidebarMusicEnvironment {
        var runtimeCreations: Int = 0
        var lyricsCreations: Int = 0

        override fun elapsedRealtimeMs(): Long = 1_000L

        override fun createRuntime(
            context: Context,
            mainHandler: Handler,
            callback: SidebarMusicSessionCallback,
        ): SidebarMusicRuntime {
            runtimeCreations += 1
            return runtime
        }

        override fun createLyricsRepository(context: Context, mainHandler: Handler): SidebarLyricsRepository {
            lyricsCreations += 1
            return object : SidebarLyricsRepository {
                override fun load(snapshot: MusicSessionSnapshot, callback: SidebarLyricsCallback) = Unit
                override fun cancel() = Unit
                override fun close() = Unit
            }
        }
    }

    private class RecordingRuntime : SidebarMusicRuntime {
        override fun start() = Unit
        override fun stop() = Unit
        override fun close() = Unit
        override fun previous() = Unit
        override fun playPause() = Unit
        override fun next() = Unit
        override fun seekTo(positionMs: Long) = Unit
    }
}
