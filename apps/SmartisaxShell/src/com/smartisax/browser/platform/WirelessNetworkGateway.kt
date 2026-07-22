package com.smartisax.browser.platform

import android.content.Context
import android.net.wifi.WifiManager
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Collections

internal interface WirelessNetworkGateway {
    fun wlanIpv4(): String
    fun currentBssid(): String
}

@Suppress("DEPRECATION")
internal class AndroidWirelessNetworkGateway(
    private val bssidLookup: () -> String?,
    private val ipv4Lookup: () -> String,
) : WirelessNetworkGateway {
    constructor(context: Context) : this(
        bssidLookup = {
            val wifiManager = context.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            wifiManager?.connectionInfo?.bssid
        },
        ipv4Lookup = ::lookupWlanIpv4,
    )

    override fun wlanIpv4(): String = try {
        ipv4Lookup()
    } catch (_: Exception) {
        ""
    }

    override fun currentBssid(): String {
        val bssid = try {
            bssidLookup()?.trim { it <= '\u0020' }.orEmpty()
        } catch (_: Exception) {
            ""
        }
        return bssid.takeUnless { it.isEmpty() || it == PLACEHOLDER_BSSID }.orEmpty()
    }

    private companion object {
        const val PLACEHOLDER_BSSID = "REDACTED_WIFI_MAC"

        fun lookupWlanIpv4(): String {
            return try {
                val wlan = NetworkInterface.getByName("wlan0") ?: return ""
                Collections.list(wlan.inetAddresses)
                    .firstOrNull { address ->
                        address is Inet4Address && !address.isLoopbackAddress
                    }
                    ?.hostAddress
                    .orEmpty()
            } catch (_: Exception) {
                ""
            }
        }
    }
}
