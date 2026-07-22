package com.smartisax.browser.platform

internal object WirelessAdbContract {
    const val ADB_DESCRIPTOR = "android.debug.IAdbManager"
    const val ADB_SERVICE = "adb"
    const val SETTING_KEY = "adb_wifi_enabled"
    const val CURRENT_WIFI_BSSID_SENTINEL = "__smartisax_current_wifi__"
    const val ADB_ALLOW_WIRELESS_DEBUGGING = 4
    const val ADB_DENY_WIRELESS_DEBUGGING = 5
    const val ADB_GET_WIRELESS_PORT = 10

    const val STATUS_SCRIPT =
        "echo enabled=\$(settings get global adb_wifi_enabled 2>/dev/null); echo ip=\$(ip -o -4 addr show wlan0 2>/dev/null | awk '{print \$4}' | cut -d/ -f1 | head -n1); echo bssid=\$(cmd wifi status 2>/dev/null | sed -n 's/.*BSSID: \\([^,]*\\).*/\\1/p' | head -n1); echo raw=\$(service call adb 10 2>/dev/null)"
    const val ENABLE_SCRIPT =
        "bssid=\$(cmd wifi status 2>/dev/null | sed -n 's/.*BSSID: \\([^,]*\\).*/\\1/p' | head -n1); if [ -z \"\$bssid\" ]; then echo error=no_wifi_bssid; exit 2; fi; service call adb 4 i32 1 s16 \"\$bssid\" >/dev/null; settings put global adb_wifi_enabled 1; sleep 3; echo enabled_bssid=\$bssid"
    const val DISABLE_SCRIPT =
        "service call adb 5 >/dev/null 2>&1 || true; settings put global adb_wifi_enabled 0; sleep 1; echo disabled=1"
    const val BSSID_SCRIPT =
        "cmd wifi status 2>/dev/null | sed -n 's/.*BSSID: \\([^,]*\\).*/bssid=\\1/p' | head -n1"

    private val portPattern = Regex("0000([0-9a-fA-F]{4})")

    fun valueFor(text: String, key: String): String {
        val prefix = "$key="
        for (line in text.split(Regex("\\r?\\n"))) {
            if (line.startsWith(prefix)) {
                return line.substring(prefix.length).trimLegacyEdges()
            }
        }
        return ""
    }

    fun parsePort(raw: String): Int {
        return portPattern.find(raw)?.groupValues?.get(1)?.toIntOrNull(16) ?: 0
    }

    private fun String.trimLegacyEdges(): String {
        var start = 0
        var end = length
        while (start < end && this[start] <= '\u0020') {
            start += 1
        }
        while (end > start && this[end - 1] <= '\u0020') {
            end -= 1
        }
        return substring(start, end)
    }
}
