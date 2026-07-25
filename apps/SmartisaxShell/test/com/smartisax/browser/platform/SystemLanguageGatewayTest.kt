package com.smartisax.browser.platform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemLanguageGatewayTest {
    private class RecordingLanguageAndroidAccess(
        var tags: List<String> = listOf("zh-Hans-CN", "en-US"),
    ) : LanguageAndroidAccess {
        val calls = mutableListOf<String>()

        override fun localeTags(): List<String> = tags.also { calls += "localeTags" }

        override fun openSystemLanguageSettings() {
            calls += "openSettings"
        }
    }

    @Test
    fun snapshotUsesTheCurrentConfigurationLocaleOrder() {
        val access = RecordingLanguageAndroidAccess()

        val snapshot = AndroidSystemLanguageGateway(access).snapshot()

        assertEquals("zh-Hans-CN", snapshot.primaryTag)
        assertEquals(listOf("zh-Hans-CN", "en-US"), snapshot.localeTags)
        assertEquals(listOf("localeTags"), access.calls)
    }

    @Test
    fun openingLanguageSettingsUsesThePublicRouteWithoutWritingConfiguration() {
        val access = RecordingLanguageAndroidAccess()

        assertTrue(AndroidSystemLanguageGateway(access).openSystemLanguageSettings())
        assertEquals(listOf("openSettings"), access.calls)
    }
}
