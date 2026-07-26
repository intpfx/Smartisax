package com.smartisax.browser

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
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
    private val homeUrl = "file:///android_asset/shell/index.html"
    private var webView: WebView? = null
    private var bridge: ShellBridge? = null
    private var mapBridge: MapBridge? = null
    private var mapBridgeAttached = false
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
        mapBridge = MapBridge(bridge!!)
        view.webViewClient = object : WebViewClient() {
            @Deprecated("Deprecated in the Android WebView API")
            override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean = !isMapUrl(url)

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest?,
            ): Boolean = !isMapUrl(request?.url?.toString())

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                setMapBridgeForUrl(url)
                super.onPageStarted(view, url, favicon)
            }
        }
        view.webChromeClient = object : WebChromeClient() {
            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback,
            ) {
                callback.invoke(origin, isMapOrigin(origin), false)
            }
        }

        val root = FrameLayout(this)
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
        val nativeBridge = bridge!!
        val viewModel = ShellViewModel(
            quickControls = nativeBridge.nativeDockQuickControlsGateway(),
            wirelessAdb = nativeBridge.nativeDockWirelessAdbGateway(),
            theme = nativeBridge.nativeDockThemeGateway(),
            language = nativeBridge.nativeDockLanguageGateway(),
            portal = nativeBridge.nativeDockPortalGateway(),
            agent = nativeBridge.nativeDockAgentGateway(),
            initialSheetState = savedDockSheetState(savedInstanceState),
        )
        val dock = NativeDockView(this, viewModel::dispatch)
        nativeDockViewModel = viewModel
        dock.attachTo(content)
        nativeDockScope.launch {
            viewModel.uiState.collect(dock::render)
        }
        refreshNativeDock(viewModel)
        SmartisaxTouchMarker.attach(root)

        setContentView(root)
        ensureLocationPermission()
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        mapBridge?.startHeadingProvider()
        nativeDockViewModel?.let(::refreshNativeDock)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        nativeDockViewModel?.let(::refreshNativeDock)
        val nextNightMode = nightMode(newConfig)
        if (nextNightMode != renderedNightMode) {
            renderedNightMode = nextNightMode
            recreate()
        }
    }

    override fun onPause() {
        mapBridge?.stopHeadingProvider()
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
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
            if (mapBridgeAttached) {
                view.removeJavascriptInterface("SmartisaxMap")
                mapBridgeAttached = false
            }
            view.destroy()
            webView = null
        }
        mapBridge?.stopHeadingProvider()
        mapBridge = null
        bridge?.close()
        bridge = null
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
        if (!isMapUrl(view.url)) {
            loadMapHome()
            return
        }
        moveTaskToBack(true)
    }

    private fun handleIntent(@Suppress("UNUSED_PARAMETER") intent: Intent?) = loadMapHome()

    private fun loadMapHome() {
        webView?.let { view ->
            setMapBridgeForUrl(homeUrl)
            view.loadUrl(homeUrl)
        }
    }

    private fun setMapBridgeForUrl(url: String?) {
        val view = webView ?: return
        val nativeMapBridge = mapBridge
        if (isMapUrl(url) && !mapBridgeAttached && nativeMapBridge != null) {
            view.addJavascriptInterface(nativeMapBridge, "SmartisaxMap")
            mapBridgeAttached = true
        } else if (!isMapUrl(url) && mapBridgeAttached) {
            view.removeJavascriptInterface("SmartisaxMap")
            mapBridgeAttached = false
        }
    }

    private fun refreshNativeDock(viewModel: ShellViewModel) {
        viewModel.dispatch(com.smartisax.browser.ui.shell.DockIntent.RefreshQuickControls)
        viewModel.dispatch(com.smartisax.browser.ui.shell.DockIntent.RefreshWirelessAdb)
        viewModel.dispatch(com.smartisax.browser.ui.shell.DockIntent.RefreshTheme)
        viewModel.dispatch(com.smartisax.browser.ui.shell.DockIntent.RefreshLanguage)
        viewModel.dispatch(com.smartisax.browser.ui.shell.DockIntent.RefreshPortal)
        viewModel.dispatch(com.smartisax.browser.ui.shell.DockIntent.RefreshAgent)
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

    private fun isMapUrl(url: String?): Boolean = url == homeUrl

    private fun isMapOrigin(origin: String?): Boolean = origin == "file://"

    private fun savedDockSheetState(savedInstanceState: Bundle?): NativeDockSheetState =
        savedInstanceState?.getString(NATIVE_DOCK_SHEET_STATE)
            ?.let { saved -> NativeDockSheetState.entries.firstOrNull { it.name == saved } }
            ?: NativeDockSheetState.HALF_EXPANDED

    private companion object {
        const val LOCATION_PERMISSION_REQUEST = 2001
        const val NATIVE_DOCK_SHEET_STATE = "smartisax.native_dock.sheet_state"
    }
}
