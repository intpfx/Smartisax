package com.smartisax.browser

import android.content.Context
import android.webkit.JavascriptInterface
import com.smartisax.browser.controls.HeadingController
import com.smartisax.browser.controls.LanguageController
import com.smartisax.browser.controls.MomentaryControlsController
import com.smartisax.browser.controls.PortalState
import com.smartisax.browser.controls.QuickControlsController
import com.smartisax.browser.controls.ShellJsonAdapter
import com.smartisax.browser.controls.ThemeController
import com.smartisax.browser.controls.WirelessAdbController
import com.smartisax.browser.platform.RootCommandRunner
import com.smartisax.browser.ui.shell.DockQuickControlsGateway
import com.smartisax.browser.ui.shell.QuickControlsDockGateway
import com.smartisax.browser.ui.shell.DockThemeGateway
import com.smartisax.browser.ui.shell.DockLanguageGateway
import com.smartisax.browser.ui.shell.DockPortalGateway
import com.smartisax.browser.ui.shell.LanguageDockGateway
import com.smartisax.browser.ui.shell.ThemeDockGateway
import com.smartisax.browser.ui.shell.DockWirelessAdbGateway
import com.smartisax.browser.ui.shell.WirelessAdbDockGateway
import org.json.JSONException
import org.json.JSONObject

internal data class LegacyPortalSnapshot(
    val running: Boolean, val ip: String, val port: Int, val url: String,
    val pairingCode: String, val successfulPairs: Int, val startedAtMs: Long,
    val lastPairAtMs: Long, val startReason: String, val error: String,
)

internal interface LegacyJsonObject {
    @Throws(JSONException::class) fun put(key: String, value: Any?): LegacyJsonObject
    fun stringify(): String
}

internal class AndroidLegacyJsonObject(private val json: JSONObject = JSONObject()) : LegacyJsonObject {
    override fun put(key: String, value: Any?) = apply { json.put(key, value) }
    override fun stringify() = json.toString()
}

internal interface LegacyBridgeGateway {
    fun newJsonObject(): LegacyJsonObject
    @Throws(JSONException::class) fun parseJson(raw: String): JSONObject
    fun portalSnapshot(): LegacyPortalSnapshot
    fun isPortalAutoStartEnabled(): Boolean
    fun requestPortalStart(reason: String)
    fun requestPortalStop()
    fun setPortalAutoStartEnabled(enabled: Boolean)
    fun sleep(millis: Long)
    fun agentStatusJson(): JSONObject
    fun saveAgentConfig(json: JSONObject)
    fun startAgent(goal: String?): JSONObject
    fun stopAgent(): JSONObject
}

internal class AndroidLegacyBridgeGateway(context: Context) : LegacyBridgeGateway {
    private val context = context.applicationContext
    override fun newJsonObject(): LegacyJsonObject = AndroidLegacyJsonObject()
    override fun parseJson(raw: String) = JSONObject(raw)
    override fun portalSnapshot(): LegacyPortalSnapshot = DevicePortalService.snapshot().let {
        LegacyPortalSnapshot(it.running, it.ip, it.port, it.url, it.pairingCode,
            it.successfulPairs, it.startedAtMs, it.lastPairAtMs, it.startReason, it.error)
    }
    override fun isPortalAutoStartEnabled() = DevicePortalService.isAutoStartEnabled(context)
    override fun requestPortalStart(reason: String) = DevicePortalService.requestStart(context, reason)
    override fun requestPortalStop() {
        val intent = android.content.Intent(context, DevicePortalService::class.java)
        intent.action = DevicePortalService.ACTION_STOP
        context.startService(intent)
    }
    override fun setPortalAutoStartEnabled(enabled: Boolean) = DevicePortalService.setAutoStartEnabled(context, enabled)
    override fun sleep(millis: Long) {
        try { Thread.sleep(millis) } catch (_: InterruptedException) { Thread.currentThread().interrupt() }
    }
    override fun agentStatusJson() = SmartisaxAgentRuntime.get(context).statusJson()
    override fun saveAgentConfig(json: JSONObject) = SmartisaxAgentConfigFacade.save(context, json)
    override fun startAgent(goal: String?) = SmartisaxAgentRuntime.get(context).start(goal)
    override fun stopAgent() = SmartisaxAgentRuntime.get(context).stop()
}

internal class LegacyPortalDockGateway(
    private val legacy: LegacyBridgeGateway,
) : DockPortalGateway {
    override fun status(): PortalState = snapshot("")

    override fun start(): PortalState {
        legacy.requestPortalStart("shell_enable")
        legacy.sleep(500)
        return snapshot("start_requested")
    }

    override fun stop(): PortalState {
        legacy.requestPortalStop()
        legacy.sleep(200)
        return snapshot("stop_requested")
    }

    override fun setAutoStartEnabled(enabled: Boolean): PortalState {
        legacy.setPortalAutoStartEnabled(enabled)
        if (enabled) {
            legacy.requestPortalStart("shell_autostart_enable")
            legacy.sleep(500)
        }
        return snapshot(if (enabled) "autostart_enabled" else "autostart_disabled")
    }

    private fun snapshot(action: String): PortalState {
        val snapshot = legacy.portalSnapshot()
        return PortalState(
            ok = snapshot.error.isEmpty(),
            running = snapshot.running,
            autoStartEnabled = legacy.isPortalAutoStartEnabled(),
            url = safeEndpoint(snapshot.url),
            action = action,
            error = snapshot.error,
        )
    }

    private fun safeEndpoint(url: String): String {
        val pathSeparator = "/" + "/"
        return url.takeIf {
            (it.startsWith("http:" + pathSeparator) || it.startsWith("https:" + pathSeparator)) &&
                !it.contains("@") && !it.contains("?") && !it.contains("#")
        }.orEmpty()
    }
}

class ShellBridge internal constructor(context: Context, private val legacy: LegacyBridgeGateway) {
    constructor(context: Context) : this(context, AndroidLegacyBridgeGateway(context))
    private val wirelessAdbController = WirelessAdbController.create(context)
    private val wirelessAdbGateway = WirelessAdbDockGateway(wirelessAdbController)
    private val rootCommandRunner = RootCommandRunner.create()
    private val momentaryControlsController = MomentaryControlsController.create(context, rootCommandRunner)
    private val quickControlsController = QuickControlsController.create(context, momentaryControlsController)
    private val themeController = ThemeController.create(context)
    private val languageController = LanguageController.create(context)
    private val headingController = HeadingController.create(context)

    @JavascriptInterface
    fun getWirelessAdbStatus() = ShellJsonAdapter.wirelessAdb(wirelessAdbGateway.status())

    @JavascriptInterface
    fun enableWirelessAdb() = ShellJsonAdapter.wirelessAdb(wirelessAdbGateway.enable())

    @JavascriptInterface
    fun disableWirelessAdb() = ShellJsonAdapter.wirelessAdb(wirelessAdbGateway.disable())

    @JavascriptInterface
    fun getPortalStatus() = portalStatusJson("")

    @JavascriptInterface
    fun enablePortal(): String {
        legacy.requestPortalStart("shell_enable")
        legacy.sleep(500)
        return portalStatusJson("start_requested")
    }

    @JavascriptInterface
    fun disablePortal(): String {
        legacy.requestPortalStop()
        legacy.sleep(200)
        return portalStatusJson("stop_requested")
    }

    @JavascriptInterface
    fun enablePortalAutoStart(): String {
        legacy.setPortalAutoStartEnabled(true)
        legacy.requestPortalStart("shell_autostart_enable")
        legacy.sleep(500)
        return portalStatusJson("autostart_enabled")
    }

    @JavascriptInterface
    fun disablePortalAutoStart(): String {
        legacy.setPortalAutoStartEnabled(false)
        return portalStatusJson("autostart_disabled")
    }

    @JavascriptInterface
    fun getAgentStatus() = legacy.agentStatusJson().toString()

    @JavascriptInterface
    fun saveAgentConfig(rawConfig: String?): String {
        val result = legacy.newJsonObject()
        try {
            val json = legacy.parseJson(rawConfig ?: "{}")
            legacy.saveAgentConfig(json)
            result.put("ok", true)
            result.put("action", "agent_config_saved")
            result.put("status", legacy.agentStatusJson())
        } catch (error: JSONException) {
            try {
                result.put("ok", false)
                result.put("error", error.toString())
            } catch (_: JSONException) {
            }
        }
        return result.stringify()
    }

    @JavascriptInterface
    fun startAgent(goal: String?) = legacy.startAgent(goal).toString()

    @JavascriptInterface
    fun stopAgent() = legacy.stopAgent().toString()

    @JavascriptInterface
    fun getSystemThemeStatus() = ShellJsonAdapter.theme(themeController.status())

    @JavascriptInterface
    fun getHeadingStatus(): String {
        headingController.start()
        return ShellJsonAdapter.heading(headingController.status())
    }

    @JavascriptInterface
    fun setSystemThemeMode(mode: String?) = ShellJsonAdapter.theme(themeController.setMode(mode))

    @JavascriptInterface
    fun getQuickToggleStatus() = ShellJsonAdapter.quickControls(quickControlsController.status())

    @JavascriptInterface
    fun toggleQuickControl(key: String?) = ShellJsonAdapter.quickControls(quickControlsController.toggle(key))

    @JavascriptInterface
    fun setQuickBrightness(value: String?) = ShellJsonAdapter.quickControls(quickControlsController.setBrightness(value))

    internal fun nativeDockQuickControlsGateway(): DockQuickControlsGateway =
        QuickControlsDockGateway(quickControlsController)

    internal fun nativeDockWirelessAdbGateway(): DockWirelessAdbGateway =
        wirelessAdbGateway

    internal fun nativeDockThemeGateway(): DockThemeGateway =
        ThemeDockGateway(themeController)

    internal fun nativeDockLanguageGateway(): DockLanguageGateway =
        LanguageDockGateway(languageController)

    internal fun nativeDockPortalGateway(): DockPortalGateway =
        LegacyPortalDockGateway(legacy)

    internal fun close() = wirelessAdbGateway.close()

    fun startHeadingProvider() = headingController.start()

    fun stopHeadingProvider() = headingController.stop()

    private fun portalStatusJson(action: String): String {
        val snapshot = legacy.portalSnapshot()
        val json = legacy.newJsonObject()
        try {
            json.put("ok", true)
                .put("action", action)
                .put("running", snapshot.running)
                .put("ip", snapshot.ip)
                .put("port", snapshot.port)
                .put("url", snapshot.url)
                .put("pairingCode", snapshot.pairingCode)
                .put("successfulPairs", snapshot.successfulPairs)
                .put("startedAtMs", snapshot.startedAtMs)
                .put("lastPairAtMs", snapshot.lastPairAtMs)
                .put("startReason", snapshot.startReason)
                .put("autoStartEnabled", legacy.isPortalAutoStartEnabled())
                .put("error", snapshot.error)
        } catch (_: JSONException) {
        }
        return json.stringify()
    }
}
