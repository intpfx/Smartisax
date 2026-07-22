package com.smartisax.browser.controls

import android.content.Context
import com.smartisax.browser.platform.AdbBinderGateway
import com.smartisax.browser.platform.AndroidAdbBinderGateway
import com.smartisax.browser.platform.AndroidSettingsGateway
import com.smartisax.browser.platform.AndroidWirelessNetworkGateway
import com.smartisax.browser.platform.KpRootCommandExecutor
import com.smartisax.browser.platform.RootCommandExecutor
import com.smartisax.browser.platform.SettingsGateway
import com.smartisax.browser.platform.WirelessAdbContract
import com.smartisax.browser.platform.WirelessNetworkGateway

class WirelessAdbController internal constructor(
    private val settings: SettingsGateway,
    private val adb: AdbBinderGateway,
    private val network: WirelessNetworkGateway,
    private val root: RootCommandExecutor,
    private val sleeper: (Long) -> Unit = { Thread.sleep(it) },
) {
    fun status(): WirelessAdbState = statusWithAction(null)

    fun enable(): WirelessAdbState {
        val privileged = tryEnablePrivileged()
        val action = if (privileged.exitCode == 0) {
            privileged
        } else {
            composeFallback(privileged, root.execute(WirelessAdbContract.ENABLE_SCRIPT))
        }
        return statusWithAction(action)
    }

    fun disable(): WirelessAdbState {
        val privileged = tryDisablePrivileged()
        val action = if (privileged.exitCode == 0) {
            privileged
        } else {
            composeFallback(privileged, root.execute(WirelessAdbContract.DISABLE_SCRIPT))
        }
        return statusWithAction(action)
    }

    private fun statusWithAction(action: ControlAction?): WirelessAdbState {
        val privileged = privilegedStatus()
        val status = if (privileged.ok) {
            privileged
        } else {
            val rootStatus = rootStatus()
            rootStatus.copy(
                log = "privileged[${privileged.statusExit}] ${privileged.log}\n" +
                    "root[${rootStatus.statusExit}] ${rootStatus.log}",
            )
        }
        return status.copy(action = action)
    }

    private fun privilegedStatus(): WirelessAdbState {
        return try {
            val enabled = settings.isWirelessAdbEnabled()
            val port = adb.wirelessPort()
            val ip = network.wlanIpv4()
            val bssid = statusBssid()
            WirelessAdbState(
                ok = true,
                backend = "privileged",
                enabled = enabled,
                ip = ip,
                bssid = bssid,
                port = port,
                rawPort = "direct",
                statusExit = 0,
                log = "",
            )
        } catch (error: Exception) {
            WirelessAdbState(
                ok = false,
                backend = "privileged",
                enabled = false,
                ip = "",
                bssid = "",
                port = 0,
                rawPort = "",
                statusExit = 125,
                log = error.toString(),
            )
        }
    }

    private fun statusBssid(): String {
        val direct = network.currentBssid()
        if (direct.isNotEmpty()) {
            return direct
        }
        return WirelessAdbContract.valueFor(
            root.execute(WirelessAdbContract.BSSID_SCRIPT).output,
            "bssid",
        )
    }

    private fun rootStatus(): WirelessAdbState {
        val result = root.execute(WirelessAdbContract.STATUS_SCRIPT)
        val rawPort = WirelessAdbContract.valueFor(result.output, "raw")
        return WirelessAdbState(
            ok = result.exitCode == 0,
            backend = "root",
            enabled = WirelessAdbContract.valueFor(result.output, "enabled") == "1",
            ip = WirelessAdbContract.valueFor(result.output, "ip"),
            bssid = WirelessAdbContract.valueFor(result.output, "bssid"),
            port = WirelessAdbContract.parsePort(rawPort),
            rawPort = rawPort,
            statusExit = result.exitCode,
            log = result.output,
        )
    }

    private fun tryEnablePrivileged(): ControlAction {
        val bssid = WirelessAdbContract.CURRENT_WIFI_BSSID_SENTINEL
        return try {
            adb.allowWirelessDebugging(true, bssid)
            settings.setWirelessAdbEnabled(true)
            sleepPreservingLegacyInterrupt(3_000L)
            ControlAction(
                "privileged",
                0,
                "enabled_bssid=$bssid port=${adb.wirelessPort()}",
            )
        } catch (error: Exception) {
            ControlAction("privileged", 125, error.toString())
        }
    }

    private fun tryDisablePrivileged(): ControlAction {
        return try {
            adb.denyWirelessDebugging()
            settings.setWirelessAdbEnabled(false)
            sleepPreservingLegacyInterrupt(1_000L)
            ControlAction("privileged", 0, "disabled=1")
        } catch (error: Exception) {
            ControlAction("privileged", 125, error.toString())
        }
    }

    private fun sleepPreservingLegacyInterrupt(millis: Long) {
        try {
            sleeper(millis)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    private fun composeFallback(privileged: ControlAction, root: ControlAction): ControlAction {
        return ControlAction(
            backend = root.backend,
            exitCode = root.exitCode,
            output = "privileged[${privileged.exitCode}] ${privileged.output}\n" +
                "root[${root.exitCode}] ${root.output}",
        )
    }

    companion object {
        @JvmStatic
        fun create(context: Context): WirelessAdbController {
            val applicationContext = context.applicationContext
            return WirelessAdbController(
                settings = AndroidSettingsGateway(applicationContext),
                adb = AndroidAdbBinderGateway(),
                network = AndroidWirelessNetworkGateway(applicationContext),
                root = KpRootCommandExecutor(),
            )
        }
    }
}
