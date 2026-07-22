import hashlib
import pathlib
import re
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[1]
SOURCE = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
CONTROLS = SOURCE / "controls/MomentaryControls.kt"
QUICK = SOURCE / "controls/QuickControlsController.kt"
FROZEN = {
    "ShellActivity.java": "9086655f3031c25647d64aee55540c96c8d0f225ad6610c3c2665cfb5585c478",
    "SmartisaxInputController.java": "8f7521d02d33527768ab8f497575eab27a9ec7da37b4ff91512ed298d59de62f",
    "SmartisaxScreenCapture.java": "890a169837ea5eec20e76e22122f7a1df2b4446376a1fe97df099eac430c1d89",
}


class SmartisaxMomentaryBridgeMigrationTest(unittest.TestCase):
    def test_task1_contract_and_seams_stay_exact(self):
        self.assertTrue(CONTROLS.is_file())
        contract = CONTROLS.read_text("utf-8")
        quick = QUICK.read_text("utf-8")
        for expected in (
            "interface MomentaryActionGateway",
            "internal enum class MomentaryKey",
            "internal enum class MomentaryKeyAction",
            "internal data class MomentaryKeyRequest",
            "internal object MomentaryControlsContract",
            "internal interface MomentaryPlatformGateway",
            'const val SCREENSHOT_THREAD = "SmartisaxScreenshotChord"',
            'const val LOCK_THREAD = "SmartisaxLockScreen"',
            'const val ROOT_POWER_SCRIPT = "input keyevent 26"',
        ):
            self.assertIn(expected, contract)
        self.assertNotIn("interface MomentaryActionGateway", quick)

    def test_frozen_neighbor_sources_keep_exact_hashes(self):
        for name, expected in FROZEN.items():
            actual = hashlib.sha256((SOURCE / name).read_bytes()).hexdigest()
            self.assertEqual(expected, actual, name)

    def test_task2_kotlin_owns_momentary_bridge_and_preserves_boundaries(self):
        kotlin = SOURCE / "ShellBridge.kt"
        java = SOURCE / "ShellBridge.java"
        gateway = SOURCE / "platform/MomentaryControlsGateway.kt"
        config_path = SOURCE / "SmartisaxAgentConfig.kt"
        self.assertTrue(kotlin.is_file())
        self.assertFalse(java.exists())
        self.assertTrue(gateway.is_file())
        bridge = kotlin.read_text("utf-8")
        platform = gateway.read_text("utf-8")
        momentary = CONTROLS.read_text("utf-8")
        config = config_path.read_text("utf-8")
        for expected in (
            "class MomentaryControlsController(",
            "@Volatile private var screenshoting = false",
            "if (!platform.isUserUnlocked())",
            "if (screenshoting)",
            "screenshoting = true",
            "finally { screenshoting = false }",
            "platform.goToSleepForLockScreen()",
            "root(MomentaryControlsContract.ROOT_POWER_SCRIPT)",
        ):
            self.assertIn(expected, momentary)
        for expected in (
            'Class.forName("android.hardware.input.InputManager")',
            'getDeclaredMethod("getInstance")',
            "Thread(block, name).start()",
            "Thread.currentThread().interrupt()",
        ):
            self.assertIn(expected, platform)
        inject_pattern = (
            r'getDeclaredMethod\(\s*"injectInputEvent"\s*,\s*'
            r'InputEvent::class\.java\s*,\s*Int::class\.javaPrimitiveType\s*,?\s*\)'
        )
        self.assertEqual(1, len(re.findall(inject_pattern, platform)))
        for forbidden in ("inputManagerInstance", "injectInputEventMethod", "lazy"):
            self.assertNotIn(forbidden, platform)
        for expected in (
            "class ShellBridge internal constructor(context: Context, private val legacy: LegacyBridgeGateway)",
            "MomentaryControlsController.create(context, rootCommandRunner)",
            "QuickControlsController.create(context, momentaryControlsController)",
            "legacy.saveAgentConfig(json)",
            "headingController.start()",
            "ShellJsonAdapter.heading(headingController.status())",
        ):
            self.assertIn(expected, bridge)
        self.assertEqual(1, bridge.count("private val context = context.applicationContext"))
        self.assertIn("internal object SmartisaxAgentConfigFacade", config)
        self.assertEqual(12, len(list(SOURCE.rglob("*.java"))))
        self.assertEqual(24, len(list(SOURCE.rglob("*.kt"))))
        self.assertEqual(8062, sum(len(p.read_text("utf-8").splitlines()) for p in SOURCE.rglob("*.java")))

    def test_portal_agent_and_heading_source_order_is_frozen(self):
        bridge = (SOURCE / "ShellBridge.kt").read_text("utf-8")
        for ordered in (
            ('legacy.requestPortalStart("shell_enable")', "legacy.sleep(500)", 'portalStatusJson("start_requested")'),
            ("legacy.requestPortalStop()", "legacy.sleep(200)", 'portalStatusJson("stop_requested")'),
            ("legacy.setPortalAutoStartEnabled(true)", 'legacy.requestPortalStart("shell_autostart_enable")', "legacy.sleep(500)", 'portalStatusJson("autostart_enabled")'),
            ("headingController.start()", "ShellJsonAdapter.heading(headingController.status())"),
        ):
            positions = []
            cursor = 0
            for value in ordered:
                cursor = bridge.index(value, cursor)
                positions.append(cursor)
                cursor += len(value)
            self.assertEqual(sorted(positions), positions, ordered)
        portal_keys = [
            'put("ok", true)', 'put("action", action)', 'put("running", snapshot.running)',
            'put("ip", snapshot.ip)', 'put("port", snapshot.port)', 'put("url", snapshot.url)',
            'put("pairingCode", snapshot.pairingCode)', 'put("successfulPairs", snapshot.successfulPairs)',
            'put("startedAtMs", snapshot.startedAtMs)', 'put("lastPairAtMs", snapshot.lastPairAtMs)',
            'put("startReason", snapshot.startReason)',
            'put("autoStartEnabled", legacy.isPortalAutoStartEnabled())',
            'put("error", snapshot.error)',
        ]
        positions = [bridge.index(value) for value in portal_keys]
        self.assertEqual(sorted(positions), positions)
        self.assertIn('legacy.parseJson(rawConfig ?: "{}")', bridge)
        self.assertIn('put("action", "agent_config_saved")', bridge)
        self.assertRegex(bridge, r"catch \(_:\s*JSONException\)")
