package com.smartisax.music.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicPagePolicyTest {
    @Test fun `native bridge is available only to the packaged entry page`() {
        assertTrue(MusicPagePolicy.isEntry("https://appassets.androidplatform.net/assets/music/index.html"))
        listOf(
            "https://appassets.androidplatform.net.evil.test/assets/music/index.html",
            "https://appassets.androidplatform.net/assets/music/index.html?remote=1",
            "https://evil.test/", "file:///android_asset/music/index.html",
            "http://appassets.androidplatform.net/assets/music/index.html",
        ).forEach { assertFalse(it, MusicPagePolicy.isEntry(it)) }
    }

    @Test fun `asset routing cannot traverse into other app files`() {
        assertTrue(MusicPagePolicy.isAssetPath("/assets/music/music.js"))
        assertTrue(MusicPagePolicy.isAssetPath("/assets/music/fonts/momo.woff2"))
        listOf("/assets/music/../secrets", "/assets/music/%2e%2e/secrets", "/assets/music/a\\b", "/private/audio").forEach {
            assertFalse(it, MusicPagePolicy.isAssetPath(it))
        }
    }
}
