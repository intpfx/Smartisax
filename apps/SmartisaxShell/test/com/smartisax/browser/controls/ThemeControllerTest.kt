package com.smartisax.browser.controls

import com.smartisax.browser.platform.SystemThemeGateway
import com.smartisax.browser.platform.ThemeSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class ThemeControllerTest {
    private class RecordingThemeGateway(
        var requestResult: Boolean = true,
        var snapshotValue: ThemeSnapshot = ThemeSnapshot("light", 1),
    ) : SystemThemeGateway {
        val calls = mutableListOf<String>()
        var requestFailure: Exception? = null
        var snapshotFailure: Exception? = null
        val snapshotSteps = java.util.ArrayDeque<Result<ThemeSnapshot>>()

        override fun requestNightMode(dark: Boolean): Boolean {
            calls += "request:$dark"
            requestFailure?.let { throw it }
            return requestResult
        }

        override fun snapshot(): ThemeSnapshot {
            calls += "snapshot"
            if (snapshotSteps.isNotEmpty()) return snapshotSteps.removeFirst().getOrThrow()
            snapshotFailure?.let { throw it }
            return snapshotValue
        }
    }

    @Test fun getSnapshotsWithoutWritingAndManagerMissingStillSucceeds() {
        val fake = RecordingThemeGateway(snapshotValue = ThemeSnapshot("light", -1))
        assertEquals(ThemeState(true, "light", -1), ThemeController(fake).status())
        assertEquals(listOf("snapshot"), fake.calls)
    }

    @Test fun exactDarkRequestsDarkAndSetSnapshotsInsteadOfEchoingRequest() {
        val fake = RecordingThemeGateway(snapshotValue = ThemeSnapshot("light", 2))
        val result = ThemeController(fake).setMode("dark")
        assertEquals(listOf("request:true", "snapshot"), fake.calls)
        assertEquals(ThemeState(true, "light", 2, action = "set_system_theme"), result)
        listOf<String?>(null, "", "Dark", " dark ").forEach { raw ->
            val lightFake = RecordingThemeGateway()
            ThemeController(lightFake).setMode(raw)
            assertEquals("request:false", lightFake.calls.first())
        }
    }

    @Test fun missingManagerAndRequestExceptionTakeImmediateErrorSnapshot() {
        val missing = RecordingThemeGateway(false, ThemeSnapshot("light", -1))
        assertEquals("ui_mode_manager_unavailable", ThemeController(missing).setMode("dark").error)
        val failed = RecordingThemeGateway(snapshotValue = ThemeSnapshot("dark", 2)).apply {
            requestFailure = IllegalStateException(" untrimmed ")
        }
        assertEquals("java.lang.IllegalStateException:  untrimmed ", ThemeController(failed).setMode("dark").error)
        assertEquals(listOf("request:true", "snapshot"), failed.calls)
    }

    @Test fun secondSnapshotFailureFromCatchPropagates() {
        val second = IllegalArgumentException("second snapshot")
        val fake = object : SystemThemeGateway {
            override fun requestNightMode(dark: Boolean): Boolean = throw IllegalStateException("request")
            override fun snapshot(): ThemeSnapshot = throw second
        }
        assertSame(second, assertThrows(IllegalArgumentException::class.java) {
            ThemeController(fake).setMode("dark")
        })
    }

    @Test fun firstPostSetSnapshotFailureIsReportedFromSecondSnapshot() {
        val first = IllegalStateException("first snapshot")
        val fake = RecordingThemeGateway().apply {
            snapshotSteps.add(Result.failure(first))
            snapshotSteps.add(Result.success(ThemeSnapshot("dark", 2)))
        }
        val result = ThemeController(fake).setMode("dark")
        assertEquals(first.toString(), result.error)
        assertEquals(listOf("request:true", "snapshot", "snapshot"), fake.calls)
    }

    @Test fun statusSnapshotFailurePropagatesUnchanged() {
        val failure = IllegalStateException("status snapshot")
        val fake = RecordingThemeGateway().apply { snapshotFailure = failure }
        assertSame(failure, assertThrows(IllegalStateException::class.java) {
            ThemeController(fake).status()
        })
        assertEquals(listOf("snapshot"), fake.calls)
    }
}
