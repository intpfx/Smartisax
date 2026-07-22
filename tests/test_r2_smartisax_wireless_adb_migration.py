import pathlib
import re
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[1]
SOURCE = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
SHELL_BRIDGE = SOURCE / "ShellBridge.java"
CONTROLLER = SOURCE / "controls/WirelessAdbController.kt"
PLATFORM_FILES = (
    SOURCE / "platform/RootCommandExecutor.kt",
    SOURCE / "platform/SettingsGateway.kt",
    SOURCE / "platform/AdbBinderGateway.kt",
    SOURCE / "platform/WirelessNetworkGateway.kt",
)
PRODUCTION_FILES = (*PLATFORM_FILES, CONTROLLER)
WIRELESS_ADB_CONTRACT = SOURCE / "platform/WirelessAdbContract.kt"


class SmartisaxWirelessAdbMigrationTest(unittest.TestCase):
    def test_kotlin_boundary_owns_wireless_adb_contract(self):
        for path in PRODUCTION_FILES:
            self.assertTrue(path.is_file(), f"missing Kotlin production file: {path}")

        platform = "\n".join(
            path.read_text("utf-8") for path in (*PLATFORM_FILES, WIRELESS_ADB_CONTRACT)
        )
        controller = CONTROLLER.read_text("utf-8")
        bridge = SHELL_BRIDGE.read_text("utf-8")

        for expected in (
            "adb_wifi_enabled",
            'ADB_SERVICE = "adb"',
            "android.debug.IAdbManager",
            "ADB_ALLOW_WIRELESS_DEBUGGING",
            "ADB_DENY_WIRELESS_DEBUGGING",
            "ADB_GET_WIRELESS_PORT",
            "__smartisax_current_wifi__",
            "/system/bin/kp",
            "STATUS_SCRIPT",
            "ENABLE_SCRIPT",
            "DISABLE_SCRIPT",
        ):
            self.assertIn(expected, platform + controller)
        for transaction in ("= 4", "= 5", "= 10"):
            self.assertIn(transaction, platform + controller)

        self.assertIn("WirelessAdbContract.STATUS_SCRIPT", controller)
        self.assertIn("WirelessAdbContract.ENABLE_SCRIPT", controller)
        self.assertIn("WirelessAdbContract.DISABLE_SCRIPT", controller)
        self.assertIn("ShellJsonAdapter.wirelessAdb(wirelessAdbController.status())", bridge)
        self.assertIn("ShellJsonAdapter.wirelessAdb(wirelessAdbController.enable())", bridge)
        self.assertIn("ShellJsonAdapter.wirelessAdb(wirelessAdbController.disable())", bridge)

    def test_shell_bridge_only_delegates_wireless_adb(self):
        bridge = SHELL_BRIDGE.read_text("utf-8")

        self.assertEqual(len(re.findall(r"\bWirelessAdbController\s+wirelessAdbController\b", bridge)), 1)
        self.assertEqual(bridge.count("WirelessAdbController.create(context)"), 1)
        self.assertEqual(bridge.count("ShellJsonAdapter.wirelessAdb("), 3)
        self.assertEqual(bridge.count("public String getWirelessAdbStatus()"), 1)
        self.assertEqual(bridge.count("public String enableWirelessAdb()"), 1)
        self.assertEqual(bridge.count("public String disableWirelessAdb()"), 1)

        for removed in (
            "ADB_DESCRIPTOR",
            "CURRENT_WIFI_BSSID_SENTINEL",
            "ADB_ALLOW_WIRELESS_DEBUGGING",
            "ADB_DENY_WIRELESS_DEBUGGING",
            "ADB_GET_WIRELESS_PORT",
            "STATUS_SCRIPT",
            "PORT_PATTERN",
            "private String statusJson(",
            "privilegedStatus(",
            "rootStatus(",
            "tryEnablePrivileged(",
            "tryDisablePrivileged(",
            "getAdbWirelessPortPrivileged(",
            "allowWirelessDebugging(",
            "denyWirelessDebugging(",
            "adbBinder(",
            "currentBssid(",
            "bssidFromWifiManager(",
            "wlanIpv4(",
            "valueFor(",
            "parsePort(",
            "private static final class Status",
        ):
            self.assertNotIn(removed, bridge)

        self.assertIn("RootCommandRunner.create()", bridge)
        self.assertIn('rootCommandRunner.execute("input keyevent 26")', bridge)
        self.assertNotIn("private static ActionResult runRootAction(String script)", bridge)
        self.assertNotIn("runRootAction(", bridge)


if __name__ == "__main__":
    unittest.main()
