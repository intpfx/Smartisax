package com.smartisax.browser

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.GeolocationPermissions
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.coordinatorlayout.widget.CoordinatorLayout
import com.smartisax.browser.ui.shell.NativeDockDiagnostic
import com.smartisax.browser.ui.shell.NativeDockView

class ShellActivity : Activity() {
    private var homeUrl = "file:///android_asset/shell/index.html"
    private var webView: WebView? = null
    private var bridge: ShellBridge? = null
    private var nativeBridgeAttached = false

    @SuppressLint("SetJavaScriptEnabled")
    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val view = WebView(this)
        webView = view
        view.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            setGeolocationEnabled(true)
        }

        bridge = ShellBridge(applicationContext)
        view.webViewClient = object : WebViewClient() {
            @Deprecated("Deprecated in the Android WebView API")
            override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
                setBridgeForUrl(url)
                return false
            }

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest?,
            ): Boolean {
                setBridgeForUrl(request?.url?.toString().orEmpty())
                return false
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                setBridgeForUrl(url.orEmpty())
                super.onPageStarted(view, url, favicon)
            }
        }
        view.webChromeClient = object : WebChromeClient() {
            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback,
            ) {
                callback.invoke(origin, isShellOrigin(origin), false)
            }
        }

        val root = FrameLayout(this)
        if (NativeDockDiagnostic.isEnabled(applicationInfo, intent)) {
            val content = CoordinatorLayout(this)
            root.addView(
                content,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
            content.addView(
                view,
                CoordinatorLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
            NativeDockView(this).attachTo(content)
        } else {
            root.addView(
                view,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
        }
        SmartisaxTouchMarker.attach(root)

        setContentView(root)
        ensureLocationPermission()
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        bridge?.startHeadingProvider()
        dispatchShellLifecycleEvent()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            dispatchShellLifecycleEvent()
        }
    }

    override fun onPause() {
        bridge?.stopHeadingProvider()
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onDestroy() {
        webView?.let { view ->
            if (nativeBridgeAttached) {
                view.removeJavascriptInterface("SmartisaxNative")
                nativeBridgeAttached = false
            }
            view.destroy()
            webView = null
        }
        bridge?.stopHeadingProvider()
        SmartisaxTouchMarker.detach()
        super.onDestroy()
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        val view = webView
        if (view == null) {
            super.onBackPressed()
            return
        }
        if (view.canGoBack()) {
            view.goBack()
            return
        }
        if (!isShellUrl(view.url)) {
            loadUrl(homeUrl)
            return
        }
        moveTaskToBack(true)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.dataString?.takeIf { it.isNotEmpty() }?.let { url ->
                loadUrl(url)
                return
            }
        }
        loadUrl(homeUrl)
    }

    private fun loadUrl(url: String) {
        webView?.let { view ->
            setBridgeForUrl(url)
            view.loadUrl(url)
        }
    }

    private fun setBridgeForUrl(url: String?) {
        val view = webView ?: return
        val allowNativeBridge = isShellUrl(url)
        val nativeBridge = bridge
        if (allowNativeBridge && !nativeBridgeAttached && nativeBridge != null) {
            view.addJavascriptInterface(nativeBridge, "SmartisaxNative")
            nativeBridgeAttached = true
        } else if (!allowNativeBridge && nativeBridgeAttached) {
            view.removeJavascriptInterface("SmartisaxNative")
            nativeBridgeAttached = false
        }
    }

    private fun dispatchShellLifecycleEvent() {
        val currentWebView = webView
        if (currentWebView != null && isShellUrl(currentWebView.url)) {
            currentWebView.post {
                webView?.takeIf { isShellUrl(it.url) }?.evaluateJavascript(
                    "window.dispatchEvent(new Event('smartisax:resume'))",
                    null,
                )
            }
        }
    }

    private fun ensureLocationPermission() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            return
        }
        requestPermissions(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
            LOCATION_PERMISSION_REQUEST,
        )
    }

    private fun isShellUrl(url: String?): Boolean =
        url != null && url.startsWith("file:///android_asset/shell/")

    private fun isShellOrigin(origin: String?): Boolean = origin?.startsWith("file://") == true

    private companion object {
        const val LOCATION_PERMISSION_REQUEST = 2001
    }
}
