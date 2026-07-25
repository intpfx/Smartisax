import pathlib
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[1]
SOURCE = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"


def shell_bridge_source(source):
    candidates = [source / "ShellBridge.java", source / "ShellBridge.kt"]
    existing = [path for path in candidates if path.is_file()]
    if len(existing) != 1:
        raise AssertionError(f"expected exactly one ShellBridge source, got {existing}")
    return existing[0]


SHELL_BRIDGE = shell_bridge_source(SOURCE)
CONTROLLER = SOURCE / "controls/WirelessAdbController.kt"
DOCK_VIEW_MODEL = SOURCE / "ui/shell/ShellViewModel.kt"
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
        self.assertIn("ShellJsonAdapter.wirelessAdb(wirelessAdbGateway.status())", bridge)
        self.assertIn("ShellJsonAdapter.wirelessAdb(wirelessAdbGateway.enable())", bridge)
        self.assertIn("ShellJsonAdapter.wirelessAdb(wirelessAdbGateway.disable())", bridge)
        gateway = DOCK_VIEW_MODEL.read_text("utf-8")
        self.assertIn("operationRunning.compareAndSet(false, true)", gateway)
        self.assertIn("future.get(WIRELESS_ADB_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)", gateway)
        self.assertIn("WIRELESS_ADB_TIMEOUT_MILLIS = 35_000L", gateway)
        self.assertIn("future.cancel(true)", gateway)

    def test_shell_bridge_only_delegates_wireless_adb(self):
        bridge = SHELL_BRIDGE.read_text("utf-8")
        self.assertEqual(SHELL_BRIDGE.suffix, ".kt")
        self.assertEqual(bridge.count("private val wirelessAdbController"), 1)
        self.assertEqual(bridge.count("WirelessAdbController.create(context)"), 1)
        self.assertEqual(bridge.count("WirelessAdbDockGateway(wirelessAdbController)"), 1)
        self.assertEqual(bridge.count("ShellJsonAdapter.wirelessAdb("), 3)
        self.assertIn("internal fun close()", bridge)
        self.assertNotIn("\n    fun close()", bridge)
        for signature in ("fun getWirelessAdbStatus()", "fun enableWirelessAdb()", "fun disableWirelessAdb()"):
            self.assertEqual(bridge.count(signature), 1)
        for removed in ("ADB_DESCRIPTOR", "CURRENT_WIFI_BSSID_SENTINEL", "ADB_ALLOW_WIRELESS_DEBUGGING",
                        "ADB_DENY_WIRELESS_DEBUGGING", "ADB_GET_WIRELESS_PORT", "STATUS_SCRIPT",
                        "PORT_PATTERN", "privilegedStatus(", "rootStatus(", "tryEnablePrivileged(",
                        "tryDisablePrivileged(", "allowWirelessDebugging(", "denyWirelessDebugging(",
                        "adbBinder(", "currentBssid(", "bssidFromWifiManager(", "wlanIpv4(", "parsePort("):
            self.assertNotIn(removed, bridge)
        momentary = (SOURCE / "controls/MomentaryControls.kt").read_text("utf-8")
        self.assertIn("root(MomentaryControlsContract.ROOT_POWER_SCRIPT)", momentary)
        self.assertNotIn('rootCommandRunner.execute("input keyevent 26")', bridge)
        self.assertEqual(0, len(list(SOURCE.rglob("*.java"))))
        self.assertEqual(37, len(list(SOURCE.rglob("*.kt"))))


if __name__ == "__main__":
    unittest.main()
