package com.smartisax.browser.controls

import com.smartisax.browser.platform.AdbBinderGateway
import com.smartisax.browser.platform.AndroidWirelessNetworkGateway
import com.smartisax.browser.platform.RootCommandExecutor
import com.smartisax.browser.platform.SettingsGateway
import com.smartisax.browser.platform.WirelessAdbContract
import com.smartisax.browser.platform.WirelessNetworkGateway
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WirelessAdbControllerTest {
    @Test
    fun enableUsesPrivilegedOrderThenRequeriesStatus() {
        val harness = ControllerHarness()

        val state = harness.controller.enable()

        assertEquals(
            listOf(
                "adb.allow:true:${WirelessAdbContract.CURRENT_WIFI_BSSID_SENTINEL}",
                "settings.set:true",
                "sleep:3000",
                "adb.port",
                "settings.get",
                "adb.port",
                "network.ip",
                "network.bssid",
            ),
            harness.events,
        )
        assertEquals("privileged", state.backend)
        assertTrue(state.enabled)
        assertEquals(37_099, state.port)
        assertEquals(
            ControlAction(
                "privileged",
                0,
                "enabled_bssid=${WirelessAdbContract.CURRENT_WIFI_BSSID_SENTINEL} port=37099",
            ),
            state.action,
        )
    }

    @Test
    fun enableInterruptedSleepReinterruptsAndContinuesPrivilegedFlow() {
        Thread.interrupted()
        try {
            val harness = ControllerHarness(
                sleepFailure = InterruptedException("sleep interrupted"),
            )

            val state = harness.controller.enable()

            assertEquals(
                listOf(
                    "adb.allow:true:${WirelessAdbContract.CURRENT_WIFI_BSSID_SENTINEL}",
                    "settings.set:true",
                    "sleep:3000",
                    "adb.port",
                    "settings.get",
                    "adb.port",
                    "network.ip",
                    "network.bssid",
                ),
                harness.events,
            )
            assertEquals(
                ControlAction(
                    "privileged",
                    0,
                    "enabled_bssid=${WirelessAdbContract.CURRENT_WIFI_BSSID_SENTINEL} port=37099",
                ),
                state.action,
            )
            assertTrue(harness.root.scripts.isEmpty())
            assertTrue(Thread.currentThread().isInterrupted)
        } finally {
            Thread.interrupted()
        }
    }

    @Test
    fun enableFailureUsesExactRootFallbackAndComposesActionLog() {
        val harness = ControllerHarness()
        harness.adb.allowFailure = IllegalStateException("allow failed")
        harness.root.responses[WirelessAdbContract.ENABLE_SCRIPT] =
            ControlAction("root", 7, "fallback failed\n")

        val state = harness.controller.enable()

        assertEquals(listOf(WirelessAdbContract.ENABLE_SCRIPT), harness.root.scripts)
        assertEquals(
            ControlAction(
                "root",
                7,
                "privileged[125] java.lang.IllegalStateException: allow failed\n" +
                    "root[7] fallback failed\n",
            ),
            state.action,
        )
        assertEquals("privileged", state.backend)
        assertEquals("aa:bb:cc:dd:ee:ff", state.bssid)
    }

    @Test
    fun disableUsesPrivilegedOrderThenRequeriesStatus() {
        val harness = ControllerHarness(enabled = true)

        val state = harness.controller.disable()

        assertEquals(
            listOf(
                "adb.deny",
                "settings.set:false",
                "sleep:1000",
                "settings.get",
                "adb.port",
                "network.ip",
                "network.bssid",
            ),
            harness.events,
        )
        assertFalse(state.enabled)
        assertEquals(ControlAction("privileged", 0, "disabled=1"), state.action)
    }

    @Test
    fun disableInterruptedSleepReinterruptsAndContinuesPrivilegedFlow() {
        Thread.interrupted()
        try {
            val harness = ControllerHarness(
                enabled = true,
                sleepFailure = InterruptedException("sleep interrupted"),
            )

            val state = harness.controller.disable()

            assertEquals(
                listOf(
                    "adb.deny",
                    "settings.set:false",
                    "sleep:1000",
                    "settings.get",
                    "adb.port",
                    "network.ip",
                    "network.bssid",
                ),
                harness.events,
            )
            assertEquals(ControlAction("privileged", 0, "disabled=1"), state.action)
            assertTrue(harness.root.scripts.isEmpty())
            assertTrue(Thread.currentThread().isInterrupted)
        } finally {
            Thread.interrupted()
        }
    }

    @Test
    fun privilegedStatusFailureDiscardsPartialValuesAndUsesRootStatus() {
        val harness = ControllerHarness(enabled = true)
        harness.adb.portFailure = IllegalStateException("port failed")
        harness.root.responses[WirelessAdbContract.STATUS_SCRIPT] = ControlAction(
            "root",
            0,
            "enabled=0\nip=198.51.100.4\nbssid=11:22:33:44:55:66\nraw=Parcel(000090eb)\n",
        )

        val state = harness.controller.status()

        assertEquals(
            listOf(
                "settings.get",
                "adb.port",
                "root:${WirelessAdbContract.STATUS_SCRIPT}",
            ),
            harness.events,
        )
        assertEquals("root", state.backend)
        assertEquals(0, state.statusExit)
        assertFalse(state.enabled)
        assertEquals("198.51.100.4", state.ip)
        assertEquals("11:22:33:44:55:66", state.bssid)
        assertEquals(37_099, state.port)
        assertEquals(
            "privileged[125] java.lang.IllegalStateException: port failed\n" +
                "root[0] enabled=0\nip=198.51.100.4\nbssid=11:22:33:44:55:66\n" +
                "raw=Parcel(000090eb)\n",
            state.log,
        )
    }

    @Test
    fun statusParsesFirstValuesAndOnlyFourHexDigitsAfter0000() {
        val harness = ControllerHarness()
        harness.settings.readFailure = IllegalStateException("settings failed")
        harness.root.responses[WirelessAdbContract.STATUS_SCRIPT] = ControlAction(
            "root",
            0,
            "enabled=1\nenabled=0\nip= 203.0.113.8 \nip=second\n" +
                "bssid= aa:bb:cc:dd:ee:ff \nbssid=second\n" +
                "raw=Parcel(000090ebffff 00001234)\nraw=Parcel(00000000)\n",
        )

        val state = harness.controller.status()

        assertTrue(state.enabled)
        assertEquals("203.0.113.8", state.ip)
        assertEquals("aa:bb:cc:dd:ee:ff", state.bssid)
        assertEquals("Parcel(000090ebffff 00001234)", state.rawPort)
        assertEquals(37_099, state.port)

        harness.root.responses[WirelessAdbContract.STATUS_SCRIPT] = ControlAction(
            "root",
            0,
            "enabled=1\nip=203.0.113.8\nbssid=aa\nraw=Parcel(00000000 000090eb)\n",
        )
        assertEquals(0, harness.controller.status().port)
    }

    @Test
    fun enablePassesCurrentWifiSentinelDirectlyToPrivilegedBinder() {
        val harness = ControllerHarness()
        harness.network.bssid = "12:34:56:78:9a:bc"

        harness.controller.enable()

        assertEquals(
            listOf(true to WirelessAdbContract.CURRENT_WIFI_BSSID_SENTINEL),
            harness.adb.allowCalls,
        )
        assertFalse(harness.root.scripts.contains(WirelessAdbContract.ENABLE_SCRIPT))
        assertTrue(
            harness.events.indexOf("adb.allow:true:${WirelessAdbContract.CURRENT_WIFI_BSSID_SENTINEL}") <
                harness.events.indexOf("network.bssid"),
        )
    }

    @Test
    fun statusBssidPlaceholderFallsBackToRootLookup() {
        listOf<String?>(null, "", "  ", "REDACTED_WIFI_MAC").forEach { wifiBssid ->
            val events = mutableListOf<String>()
            val settings = FakeSettings(events, enabled = true)
            val adb = FakeAdb(events)
            val root = FakeRoot(events).apply {
                responses[WirelessAdbContract.BSSID_SCRIPT] =
                    ControlAction("root", 0, "bssid=de:ad:be:ef:00:01\n")
            }
            val network = AndroidWirelessNetworkGateway(
                bssidLookup = { wifiBssid },
                ipv4Lookup = { "192.0.2.7" },
            )
            val controller = WirelessAdbController(settings, adb, network, root) { millis: Long ->
                events += "sleep:$millis"
            }

            val state = controller.status()

            assertEquals("de:ad:be:ef:00:01", state.bssid)
            assertEquals(listOf(WirelessAdbContract.BSSID_SCRIPT), root.scripts)
            assertFalse(root.scripts.contains(WirelessAdbContract.ENABLE_SCRIPT))
        }
    }

    @Test
    fun jsonParityKeepsNullEmptyAndTrimmedFields() {
        val harness = ControllerHarness()
        harness.network.bssid = ""
        harness.root.responses[WirelessAdbContract.BSSID_SCRIPT] = ControlAction("root", 0, "")

        val status = JSONObject(ShellJsonAdapter.wirelessAdb(harness.controller.status()))

        assertTrue(status.isNull("actionExit"))
        assertEquals("", status.getString("actionBackend"))
        assertEquals("", status.getString("action"))
        assertEquals("", status.getString("bssid"))
        assertEquals("", status.getString("log"))

        harness.adb.allowFailure = IllegalStateException("allow failed")
        harness.root.responses[WirelessAdbContract.ENABLE_SCRIPT] =
            ControlAction("root", 2, "  root failed  \n")
        val enabled = JSONObject(ShellJsonAdapter.wirelessAdb(harness.controller.enable()))
        assertEquals(2, enabled.getInt("actionExit"))
        assertEquals("root", enabled.getString("actionBackend"))
        assertEquals(
            "privileged[125] java.lang.IllegalStateException: allow failed\nroot[2]   root failed",
            enabled.getString("action"),
        )
    }

    private class ControllerHarness(
        enabled: Boolean = true,
        private val sleepFailure: InterruptedException? = null,
    ) {
        val events = mutableListOf<String>()
        val settings = FakeSettings(events, enabled)
        val adb = FakeAdb(events)
        val network = FakeNetwork(events)
        val root = FakeRoot(events)
        val controller = WirelessAdbController(settings, adb, network, root) { millis: Long ->
            events += "sleep:$millis"
            sleepFailure?.let { throw it }
        }
    }

    private class FakeSettings(
        private val events: MutableList<String>,
        var enabled: Boolean,
    ) : SettingsGateway {
        var readFailure: RuntimeException? = null
        var writeFailure: RuntimeException? = null

        override fun isWirelessAdbEnabled(): Boolean {
            events += "settings.get"
            readFailure?.let { throw it }
            return enabled
        }

        override fun setWirelessAdbEnabled(enabled: Boolean) {
            events += "settings.set:$enabled"
            writeFailure?.let { throw it }
            this.enabled = enabled
        }
    }

    private class FakeAdb(
        private val events: MutableList<String>,
    ) : AdbBinderGateway {
        var port = 37_099
        var portFailure: RuntimeException? = null
        var allowFailure: RuntimeException? = null
        var denyFailure: RuntimeException? = null
        val allowCalls = mutableListOf<Pair<Boolean, String>>()

        override fun wirelessPort(): Int {
            events += "adb.port"
            portFailure?.let { throw it }
            return port
        }

        override fun allowWirelessDebugging(alwaysAllow: Boolean, bssid: String) {
            events += "adb.allow:$alwaysAllow:$bssid"
            allowCalls += alwaysAllow to bssid
            allowFailure?.let { throw it }
        }

        override fun denyWirelessDebugging() {
            events += "adb.deny"
            denyFailure?.let { throw it }
        }
    }

    private class FakeNetwork(
        private val events: MutableList<String>,
    ) : WirelessNetworkGateway {
        var ip = "192.0.2.3"
        var bssid = "aa:bb:cc:dd:ee:ff"

        override fun wlanIpv4(): String {
            events += "network.ip"
            return ip
        }

        override fun currentBssid(): String {
            events += "network.bssid"
            return bssid
        }
    }

    private class FakeRoot(
        private val events: MutableList<String>,
    ) : RootCommandExecutor {
        val scripts = mutableListOf<String>()
        val responses = mutableMapOf<String, ControlAction>()

        override fun execute(script: String): ControlAction {
            events += "root:$script"
            scripts += script
            return responses[script] ?: ControlAction("root", 0, "")
        }
    }
}
