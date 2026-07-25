package com.smartisax.browser

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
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
import com.smartisax.browser.ui.shell.NativeDockSheetState
import com.smartisax.browser.ui.shell.NativeDockView
import com.smartisax.browser.ui.shell.ShellViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class ShellActivity : Activity() {
    private var homeUrl = "file:///android_asset/shell/index.html"
    private var webView: WebView? = null
    private var bridge: ShellBridge? = null
    private var nativeBridgeAttached = false
    private var nativeDockEnabled = false
    private var renderedNightMode = Configuration.UI_MODE_NIGHT_UNDEFINED
    private val nativeDockScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var nativeDockViewModel: ShellViewModel? = null

    @SuppressLint("SetJavaScriptEnabled")
    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        renderedNightMode = nightMode(resources.configuration)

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
        nativeDockEnabled = NativeDockDiagnostic.isEnabled(applicationInfo, intent)
        if (nativeDockEnabled) {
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
            val viewModel = ShellViewModel(
                quickControls = bridge!!.nativeDockQuickControlsGateway(),
                wirelessAdb = bridge!!.nativeDockWirelessAdbGateway(),
                theme = bridge!!.nativeDockThemeGateway(),
                language = bridge!!.nativeDockLanguageGateway(),
                portal = bridge!!.nativeDockPortalGateway(),
                agent = bridge!!.nativeDockAgentGateway(),
                initialSheetState = savedDockSheetState(savedInstanceState),
            )
            val dock = NativeDockView(this, viewModel::dispatch)
            nativeDockViewModel = viewModel
            dock.attachTo(content)
            nativeDockScope.launch {
                viewModel.uiState.collect(dock::render)
            }
            viewModel.dispatch(com.smartisax.browser.ui.shell.DockIntent.RefreshQuickControls)
            viewModel.dispatch(com.smartisax.browser.ui.shell.DockIntent.RefreshWirelessAdb)
            viewModel.dispatch(com.smartisax.browser.ui.shell.DockIntent.RefreshTheme)
            viewModel.dispatch(com.smartisax.browser.ui.shell.DockIntent.RefreshLanguage)
            viewModel.dispatch(com.smartisax.browser.ui.shell.DockIntent.RefreshPortal)
            viewModel.dispatch(com.smartisax.browser.ui.shell.DockIntent.RefreshAgent)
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
        nativeDockViewModel?.dispatch(com.smartisax.browser.ui.shell.DockIntent.RefreshQuickControls)
        nativeDockViewModel?.dispatch(com.smartisax.browser.ui.shell.DockIntent.RefreshWirelessAdb)
        nativeDockViewModel?.dispatch(com.smartisax.browser.ui.shell.DockIntent.RefreshTheme)
        nativeDockViewModel?.dispatch(com.smartisax.browser.ui.shell.DockIntent.RefreshLanguage)
        nativeDockViewModel?.dispatch(com.smartisax.browser.ui.shell.DockIntent.RefreshPortal)
        nativeDockViewModel?.dispatch(com.smartisax.browser.ui.shell.DockIntent.RefreshAgent)
        dispatchShellLifecycleEvent()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        nativeDockViewModel?.dispatch(com.smartisax.browser.ui.shell.DockIntent.RefreshTheme)
        nativeDockViewModel?.dispatch(com.smartisax.browser.ui.shell.DockIntent.RefreshLanguage)
        dispatchShellLifecycleEvent()
        val nextNightMode = nightMode(newConfig)
        if (nextNightMode != renderedNightMode) {
            renderedNightMode = nextNightMode
            recreate()
        }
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
        if (NativeDockDiagnostic.modeChanged(nativeDockEnabled, applicationInfo, intent)) {
            recreate()
            return
        }
        handleIntent(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        nativeDockViewModel?.uiState?.value?.sheetState?.let { state ->
            outState.putString(NATIVE_DOCK_SHEET_STATE, state.name)
        }
        super.onSaveInstanceState(outState)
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
        bridge?.close()
        nativeDockScope.cancel()
        nativeDockViewModel?.close()
        nativeDockViewModel = null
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

    private fun nightMode(configuration: Configuration): Int =
        configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK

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

    private fun savedDockSheetState(savedInstanceState: Bundle?): NativeDockSheetState =
        savedInstanceState?.getString(NATIVE_DOCK_SHEET_STATE)
            ?.let { saved -> NativeDockSheetState.entries.firstOrNull { it.name == saved } }
            ?: NativeDockSheetState.HALF_EXPANDED

    private companion object {
        const val LOCATION_PERMISSION_REQUEST = 2001
        const val NATIVE_DOCK_SHEET_STATE = "smartisax.native_dock.sheet_state"
    }
}
