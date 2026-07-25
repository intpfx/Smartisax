package com.smartisax.browser.controls

import com.smartisax.browser.platform.LanguageSnapshot
import com.smartisax.browser.platform.SystemLanguageGateway
import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageControllerTest {
    private class RecordingLanguageGateway(
        var openResult: Boolean = true,
        var snapshotValue: LanguageSnapshot = LanguageSnapshot("zh-Hans-CN", listOf("zh-Hans-CN", "en-US")),
    ) : SystemLanguageGateway {
        val calls = mutableListOf<String>()

        override fun snapshot(): LanguageSnapshot = snapshotValue.also { calls += "snapshot" }

        override fun openSystemLanguageSettings(): Boolean = openResult.also { calls += "open" }
    }

    @Test
    fun statusReadsTheTypedSystemLocaleSnapshotWithoutLaunchingSettings() {
        val gateway = RecordingLanguageGateway()

        assertEquals(
            LanguageState(true, "zh-Hans-CN", listOf("zh-Hans-CN", "en-US")),
            LanguageController(gateway).status(),
        )
        assertEquals(listOf("snapshot"), gateway.calls)
    }

    @Test
    fun openingLanguageSettingsReturnsTheObservedLocaleInsteadOfOptimisticallyChangingIt() {
        val gateway = RecordingLanguageGateway(
            snapshotValue = LanguageSnapshot("en-US", listOf("en-US", "zh-Hans-CN")),
        )

        assertEquals(
            LanguageState(
                ok = true,
                primaryTag = "en-US",
                localeTags = listOf("en-US", "zh-Hans-CN"),
                action = LanguageContract.OPEN_SETTINGS_ACTION,
            ),
            LanguageController(gateway).openSystemLanguageSettings(),
        )
        assertEquals(listOf("snapshot", "open"), gateway.calls)
    }

    @Test
    fun unavailableSettingsRouteKeepsTheSnapshotButReportsAStableErrorCode() {
        val gateway = RecordingLanguageGateway(openResult = false)

        val result = LanguageController(gateway).openSystemLanguageSettings()

        assertEquals("zh-Hans-CN", result.primaryTag)
        assertEquals(false, result.ok)
        assertEquals(LanguageContract.SETTINGS_UNAVAILABLE, result.error)
    }
}
