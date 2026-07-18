package com.smartisax.browser;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;
import android.webkit.GeolocationPermissions;
import android.webkit.WebResourceRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.view.ViewGroup;
import android.widget.FrameLayout;

public final class ShellActivity extends Activity {
    private static final int LOCATION_PERMISSION_REQUEST = 2001;

    private String homeUrl;
    private WebView webView;
    private ShellBridge bridge;
    private boolean nativeBridgeAttached;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        homeUrl = "file:///android_asset/shell/index.html";

        WebView view = new WebView(this);
        webView = view;

        WebSettings settings = view.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        settings.setGeolocationEnabled(true);

        bridge = new ShellBridge(getApplicationContext());
        view.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                setBridgeForUrl(url);
                return false;
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                setBridgeForUrl(request == null || request.getUrl() == null ? "" : request.getUrl().toString());
                return false;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                setBridgeForUrl(url);
                super.onPageStarted(view, url, favicon);
            }
        });
        view.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onGeolocationPermissionsShowPrompt(
                    String origin,
                    GeolocationPermissions.Callback callback) {
                boolean allow = isShellOrigin(origin);
                callback.invoke(origin, allow, false);
            }
        });

        FrameLayout root = new FrameLayout(this);
        root.addView(view, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        SmartisaxTouchMarker.attach(root);

        setContentView(root);
        ensureLocationPermission();
        handleIntent(getIntent());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (bridge != null) {
            bridge.startHeadingProvider();
        }
        dispatchShellLifecycleEvent();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            dispatchShellLifecycleEvent();
        }
    }

    @Override
    protected void onPause() {
        if (bridge != null) {
            bridge.stopHeadingProvider();
        }
        super.onPause();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            if (nativeBridgeAttached) {
                webView.removeJavascriptInterface("SmartisaxNative");
                nativeBridgeAttached = false;
            }
            webView.destroy();
            webView = null;
        }
        if (bridge != null) {
            bridge.stopHeadingProvider();
        }
        SmartisaxTouchMarker.detach();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        WebView view = webView;
        if (view == null) {
            super.onBackPressed();
            return;
        }
        if (view.canGoBack()) {
            view.goBack();
            return;
        }
        if (!isShellUrl(view.getUrl())) {
            loadUrl(homeUrl);
            return;
        }
        moveTaskToBack(true);
    }

    private void handleIntent(Intent intent) {
        if (intent != null && Intent.ACTION_VIEW.equals(intent.getAction())) {
            String data = intent.getDataString();
            if (data != null && data.length() > 0) {
                loadUrl(data);
                return;
            }
        }
        loadUrl(homeUrl);
    }

    private void loadUrl(String url) {
        if (webView != null) {
            setBridgeForUrl(url);
            webView.loadUrl(url);
        }
    }

    private void setBridgeForUrl(String url) {
        if (webView == null) {
            return;
        }
        boolean allowNativeBridge = isShellUrl(url);
        if (allowNativeBridge && !nativeBridgeAttached) {
            webView.addJavascriptInterface(bridge, "SmartisaxNative");
            nativeBridgeAttached = true;
        } else if (!allowNativeBridge && nativeBridgeAttached) {
            webView.removeJavascriptInterface("SmartisaxNative");
            nativeBridgeAttached = false;
        }
    }

    private static boolean isShellUrl(String url) {
        return url != null && url.startsWith("file:///android_asset/shell/");
    }

    private void dispatchShellLifecycleEvent() {
        if (webView != null && isShellUrl(webView.getUrl())) {
            webView.post(() -> {
                if (webView != null && isShellUrl(webView.getUrl())) {
                    webView.evaluateJavascript(
                            "window.dispatchEvent(new Event('smartisax:resume'))",
                            null);
                }
            });
        }
    }

    private static boolean isShellOrigin(String origin) {
        return origin != null && origin.startsWith("file://");
    }

    private void ensureLocationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return;
        }
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            return;
        }
        requestPermissions(new String[] {
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
        }, LOCATION_PERMISSION_REQUEST);
    }
}
