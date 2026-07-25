package com.smartisax.browser

import androidx.test.core.app.ApplicationProvider
import com.smartisax.browser.controls.AgentConfigUpdate
import org.json.JSONException
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ShellBridgeLegacyBehaviorTest {
    private val context = ApplicationProvider.getApplicationContext<android.app.Application>()
    @After fun clearInterrupt() { Thread.interrupted() }

    @Test fun portalStatusKeepsCompleteOrderAndValuesWithoutSleeping() {
        val gateway = FakeLegacyGateway()
        val bridge = ShellBridge(context, gateway)
        val output = JSONObject(bridge.getPortalStatus())
        assertEquals(listOf("ok", "action", "running", "ip", "port", "url", "pairingCode",
            "successfulPairs", "startedAtMs", "lastPairAtMs", "startReason", "autoStartEnabled", "error"),
            gateway.created.single().keys)
        assertEquals(true, output.getBoolean("ok")); assertEquals("", output.getString("action"))
        assertEquals(true, output.getBoolean("running")); assertEquals("192.0.2.2", output.getString("ip"))
        assertEquals(37601, output.getInt("port")); assertEquals("http://192.0.2.2:37601/", output.getString("url"))
        assertEquals("123456", output.getString("pairingCode")); assertEquals(3, output.getInt("successfulPairs"))
        assertEquals(11L, output.getLong("startedAtMs")); assertEquals(12L, output.getLong("lastPairAtMs"))
        assertEquals("test", output.getString("startReason")); assertEquals(true, output.getBoolean("autoStartEnabled"))
        assertEquals("", output.getString("error")); assertTrue(gateway.sleeps.isEmpty())
    }

    @Test fun portalJsonExceptionReturnsThePartialObject() {
        val gateway = FakeLegacyGateway().apply { nextPutFailure = 3 }
        val output = JSONObject(ShellBridge(context, gateway).getPortalStatus())
        assertEquals(setOf("ok", "action", "running"), output.keys().asSequence().toSet())
        assertFalse(output.has("ip"))
    }

    @Test fun portalActionsKeepCallsArgumentsDelaysAndNoSleepCases() {
        val gateway = FakeLegacyGateway(); val bridge = ShellBridge(context, gateway)
        assertEquals("start_requested", JSONObject(bridge.enablePortal()).getString("action"))
        assertEquals("stop_requested", JSONObject(bridge.disablePortal()).getString("action"))
        assertEquals("autostart_enabled", JSONObject(bridge.enablePortalAutoStart()).getString("action"))
        assertEquals("autostart_disabled", JSONObject(bridge.disablePortalAutoStart()).getString("action"))
        assertEquals(listOf("shell_enable", "shell_autostart_enable"), gateway.startReasons)
        assertEquals(1, gateway.stopCalls)
        assertEquals(listOf(true, false), gateway.autoStartWrites)
        assertEquals(listOf(500L, 200L, 500L), gateway.sleeps)
        assertEquals(listOf(
            "start:shell_enable", "sleep:500", "snapshot", "autoStartRead",
            "stop", "sleep:200", "snapshot", "autoStartRead",
            "autoStartWrite:true", "start:shell_autostart_enable", "sleep:500", "snapshot", "autoStartRead",
            "autoStartWrite:false", "snapshot", "autoStartRead",
        ), gateway.portalEvents)
    }

    @Test fun nativeDockPortalGatewayKeepsTheLegacyActionOrderWithoutProjectingPairingSecrets() {
        val gateway = FakeLegacyGateway()
        val portal = ShellBridge(context, gateway).nativeDockPortalGateway()

        assertEquals("http://192.0.2.2:37601/", portal.status().url)
        assertEquals("start_requested", portal.start().action)
        assertEquals("stop_requested", portal.stop().action)
        assertEquals("autostart_enabled", portal.setAutoStartEnabled(true).action)
        assertEquals("autostart_disabled", portal.setAutoStartEnabled(false).action)
        assertEquals(listOf("shell_enable", "shell_autostart_enable"), gateway.startReasons)
        assertEquals(1, gateway.stopCalls)
        assertEquals(listOf(true, false), gateway.autoStartWrites)
        assertEquals(listOf(500L, 200L, 500L), gateway.sleeps)
        assertEquals(listOf(
            "snapshot", "autoStartRead",
            "start:shell_enable", "sleep:500", "snapshot", "autoStartRead",
            "stop", "sleep:200", "snapshot", "autoStartRead",
            "autoStartWrite:true", "start:shell_autostart_enable", "sleep:500", "snapshot", "autoStartRead",
            "autoStartWrite:false", "snapshot", "autoStartRead",
        ), gateway.portalEvents)
    }

    @Test fun AndroidGatewayUsesActionStopAndRestoresInterruptedSleep() {
        val gateway = AndroidLegacyBridgeGateway(context)
        gateway.requestPortalStop()
        assertEquals(DevicePortalService.ACTION_STOP, shadowOf(context).nextStartedService.action)
        Thread.currentThread().interrupt(); gateway.sleep(1)
        assertTrue(Thread.currentThread().isInterrupted)
    }

    @Test fun agentStatusStartStopAndSuccessfulNullConfigStayExact() {
        val gateway = FakeLegacyGateway(); val bridge = ShellBridge(context, gateway)
        assertEquals("status", JSONObject(bridge.getAgentStatus()).getString("kind"))
        assertEquals("start:null", JSONObject(bridge.startAgent(null)).getString("kind"))
        assertEquals("stop", JSONObject(bridge.stopAgent()).getString("kind"))
        val saved = JSONObject(bridge.saveAgentConfig(null))
        assertEquals("{}", gateway.parsedRaw.single())
        assertEquals(1, gateway.saved.size)
        assertEquals(listOf("ok", "action", "status"), gateway.created.single().keys)
        assertTrue(saved.getBoolean("ok")); assertEquals("agent_config_saved", saved.getString("action"))
        assertEquals("status", saved.getJSONObject("status").getString("kind"))
    }

    @Test fun agentPrimaryAndSecondaryJsonExceptionsAreMappedAndSwallowed() {
        val primary = FakeLegacyGateway().apply { parseJsonFailure = JSONException("primary") }
        val mapped = JSONObject(ShellBridge(context, primary).saveAgentConfig("bad"))
        assertFalse(mapped.getBoolean("ok")); assertTrue(mapped.getString("error").contains("primary"))
        val saveFailure = FakeLegacyGateway().apply { saveJsonFailure = JSONException("save") }
        val saveMapped = JSONObject(ShellBridge(context, saveFailure).saveAgentConfig("{}"))
        assertFalse(saveMapped.getBoolean("ok")); assertTrue(saveMapped.getString("error").contains("save"))
        val secondary = FakeLegacyGateway().apply {
            parseJsonFailure = JSONException("primary"); nextPutFailure = 0
        }
        assertEquals("{}", ShellBridge(context, secondary).saveAgentConfig("bad"))
    }

    @Test fun agentNonJsonFailureStillPropagates() {
        val gateway = FakeLegacyGateway().apply { parseRuntimeFailure = IllegalStateException("runtime") }
        try { ShellBridge(context, gateway).saveAgentConfig("bad"); fail("runtime must escape") }
        catch (error: IllegalStateException) { assertEquals("runtime", error.message) }
    }

    @Test fun nativeDockAgentGatewayKeepsLegacySaveStartStopOrderWithoutProjectingSecrets() {
        val gateway = FakeLegacyGateway()
        val agent = ShellBridge(context, gateway).nativeDockAgentGateway()
        val config = AgentConfigUpdate(
            provider = "mock",
            mimoApiKey = "mimo-secret",
            deepSeekApiKey = null,
        )

        assertEquals("idle", agent.status().state)
        assertEquals("idle", agent.save(config).state)
        assertEquals("idle", agent.start("inspect settings", config).state)
        assertEquals("stopping", agent.stop().state)
        assertEquals(
            listOf(
                "status", "save:mock", "status", "save:mock", "start:inspect settings", "stop",
            ),
            gateway.agentEvents,
        )
        assertEquals("mimo-secret", gateway.saved[0].getString("mimoApiKey"))
        assertFalse(gateway.saved[0].has("deepSeekApiKey"))
    }

    @Test fun nativeDockAgentGatewayMapsOnlyLimitedTranscriptFieldsAndTypedStartRejections() {
        val gateway = FakeLegacyGateway().apply {
            agentTranscript = org.json.JSONArray().put(
                JSONObject()
                    .put("step", 2)
                    .put("status", "executed")
                    .put("action", JSONObject().put("type", "tap").put("x", 5000).put("y", 8437))
                    .put("observation", JSONObject().put("fingerprint", "sensitive-fingerprint"))
                    .put("result", JSONObject().put("input", "sensitive-input-result")),
            )
            agentStartMessage = "missing_mimo_api_key"
        }
        val agent = ShellBridge(context, gateway).nativeDockAgentGateway()
        val config = AgentConfigUpdate("mimo_v25_vision", null, null)

        val snapshot = agent.status()
        val rejected = agent.start("inspect settings", config)

        assertEquals(listOf("2:executed:tap"), snapshot.transcript.map { "${it.step}:${it.status}:${it.action}" })
        assertFalse(rejected.ok)
        assertEquals("missing_credentials", rejected.messageKind)
    }

    private class RecordingJson(private val failAt: Int?) : LegacyJsonObject {
        val keys = mutableListOf<String>(); private val values = linkedMapOf<String, Any?>()
        override fun put(key: String, value: Any?): LegacyJsonObject {
            if (keys.size == failAt) throw JSONException("put-$key")
            keys += key; values[key] = value; return this
        }
        override fun stringify(): String {
            val json = JSONObject(); values.forEach { (key, value) -> json.put(key, value) }; return json.toString()
        }
    }

    private class FakeLegacyGateway : LegacyBridgeGateway {
        val created = mutableListOf<RecordingJson>(); val startReasons = mutableListOf<String>()
        val autoStartWrites = mutableListOf<Boolean>(); val sleeps = mutableListOf<Long>()
        val parsedRaw = mutableListOf<String>(); val saved = mutableListOf<JSONObject>()
        val portalEvents = mutableListOf<String>()
        val agentEvents = mutableListOf<String>()
        var stopCalls = 0; var nextPutFailure: Int? = null
        var parseJsonFailure: JSONException? = null; var saveJsonFailure: JSONException? = null
        var parseRuntimeFailure: RuntimeException? = null
        var agentStartMessage = ""
        var agentTranscript = org.json.JSONArray()
        override fun newJsonObject() = RecordingJson(nextPutFailure).also { created += it; nextPutFailure = null }
        override fun parseJson(raw: String): JSONObject {
            parseRuntimeFailure?.let { throw it }; parseJsonFailure?.let { throw it }
            parsedRaw += raw; return JSONObject(raw)
        }
        override fun portalSnapshot(): LegacyPortalSnapshot {
            portalEvents += "snapshot"
            return LegacyPortalSnapshot(true, "192.0.2.2", 37601,
                "http://192.0.2.2:37601/", "123456", 3, 11, 12, "test", "")
        }
        override fun isPortalAutoStartEnabled(): Boolean { portalEvents += "autoStartRead"; return true }
        override fun requestPortalStart(reason: String) { portalEvents += "start:$reason"; startReasons += reason }
        override fun requestPortalStop() { portalEvents += "stop"; stopCalls++ }
        override fun setPortalAutoStartEnabled(enabled: Boolean) {
            portalEvents += "autoStartWrite:$enabled"; autoStartWrites += enabled
        }
        override fun sleep(millis: Long) { portalEvents += "sleep:$millis"; sleeps += millis }
        override fun agentStatusJson() = JSONObject()
            .put("kind", "status")
            .put("ok", true)
            .put("state", "idle")
            .put("running", false)
            .put("step", 0)
            .put("maxSteps", 5)
            .put("config", JSONObject().put("provider", "mock").put("selectedProvider", "mock"))
            .put("transcript", agentTranscript)
            .also { agentEvents += "status" }
        override fun saveAgentConfig(json: JSONObject) {
            saveJsonFailure?.let { throw it }; saved += json
            agentEvents += "save:${json.optString("provider")}"
        }
        override fun startAgent(goal: String?) = JSONObject()
            .put("kind", "start:$goal")
            .put("ok", true)
            .put("state", "idle")
            .put("running", false)
            .put("step", 0)
            .put("maxSteps", 5)
            .also { if (agentStartMessage.isNotEmpty()) it.put("lastMessage", agentStartMessage) }
            .also { agentEvents += "start:$goal" }
        override fun stopAgent() = JSONObject()
            .put("kind", "stop")
            .put("ok", true)
            .put("state", "stopping")
            .put("running", true)
            .put("step", 0)
            .put("maxSteps", 5)
            .also { agentEvents += "stop" }
    }
}
