package com.smartisax.browser.platform

import org.junit.Assert.assertEquals
import org.junit.Test

class WirelessAdbContractTest {
    @Test
    fun privateConstantsAndParsersStayExact() {
        assertEquals("android.debug.IAdbManager", WirelessAdbContract.ADB_DESCRIPTOR)
        assertEquals("adb", WirelessAdbContract.ADB_SERVICE)
        assertEquals("adb_wifi_enabled", WirelessAdbContract.SETTING_KEY)
        assertEquals("__smartisax_current_wifi__", WirelessAdbContract.CURRENT_WIFI_BSSID_SENTINEL)
        assertEquals(4, WirelessAdbContract.ADB_ALLOW_WIRELESS_DEBUGGING)
        assertEquals(5, WirelessAdbContract.ADB_DENY_WIRELESS_DEBUGGING)
        assertEquals(10, WirelessAdbContract.ADB_GET_WIRELESS_PORT)
        assertEquals(
            "echo enabled=\$(settings get global adb_wifi_enabled 2>/dev/null); echo ip=\$(ip -o -4 addr show wlan0 2>/dev/null | awk '{print \$4}' | cut -d/ -f1 | head -n1); echo bssid=\$(cmd wifi status 2>/dev/null | sed -n 's/.*BSSID: \\([^,]*\\).*/\\1/p' | head -n1); echo raw=\$(service call adb 10 2>/dev/null)",
            WirelessAdbContract.STATUS_SCRIPT,
        )
        assertEquals(
            "bssid=\$(cmd wifi status 2>/dev/null | sed -n 's/.*BSSID: \\([^,]*\\).*/\\1/p' | head -n1); if [ -z \"\$bssid\" ]; then echo error=no_wifi_bssid; exit 2; fi; service call adb 4 i32 1 s16 \"\$bssid\" >/dev/null; settings put global adb_wifi_enabled 1; sleep 3; echo enabled_bssid=\$bssid",
            WirelessAdbContract.ENABLE_SCRIPT,
        )
        assertEquals(
            "service call adb 5 >/dev/null 2>&1 || true; settings put global adb_wifi_enabled 0; sleep 1; echo disabled=1",
            WirelessAdbContract.DISABLE_SCRIPT,
        )
        assertEquals(
            "cmd wifi status 2>/dev/null | sed -n 's/.*BSSID: \\([^,]*\\).*/bssid=\\1/p' | head -n1",
            WirelessAdbContract.BSSID_SCRIPT,
        )
        assertEquals("first", WirelessAdbContract.valueFor("x=1\nk= first \nk=second", "k"))
        assertEquals("", WirelessAdbContract.valueFor("prefix-k=no", "k"))
        assertEquals(0, WirelessAdbContract.parsePort("Result: Parcel(00000000 000090eb   '........')"))
        assertEquals(37099, WirelessAdbContract.parsePort("Parcel(000090eb)"))
        assertEquals(0, WirelessAdbContract.parsePort("Parcel(0000zzzz)"))
    }
}
