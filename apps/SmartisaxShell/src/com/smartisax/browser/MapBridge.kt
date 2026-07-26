package com.smartisax.browser

import android.webkit.JavascriptInterface

/** The only native capability reachable from the local MapLibre document. */
internal class MapBridge(private val shellBridge: ShellBridge) {
    @JavascriptInterface
    fun getHeadingStatus(): String = shellBridge.getHeadingStatus()

    fun startHeadingProvider() = shellBridge.startHeadingProvider()

    fun stopHeadingProvider() = shellBridge.stopHeadingProvider()
}
