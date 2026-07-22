import hashlib
import pathlib
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[1]
SOURCE = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
CONTROLS = SOURCE / "controls/MomentaryControls.kt"
QUICK = SOURCE / "controls/QuickControlsController.kt"
BRIDGE_JAVA = SOURCE / "ShellBridge.java"
FROZEN = {
    "ShellActivity.java": "9086655f3031c25647d64aee55540c96c8d0f225ad6610c3c2665cfb5585c478",
    "SmartisaxInputController.java": "8f7521d02d33527768ab8f497575eab27a9ec7da37b4ff91512ed298d59de62f",
    "SmartisaxScreenCapture.java": "890a169837ea5eec20e76e22122f7a1df2b4446376a1fe97df099eac430c1d89",
}


class SmartisaxMomentaryBridgeMigrationTest(unittest.TestCase):
    def test_task1_unwired_contract_and_seams_exist(self):
        self.assertTrue(CONTROLS.is_file())
        contract = CONTROLS.read_text("utf-8")
        quick = QUICK.read_text("utf-8")
        bridge = BRIDGE_JAVA.read_text("utf-8")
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
        self.assertNotIn("MomentaryControlsContract", bridge)
        self.assertNotIn("MomentaryControlsController", bridge)
        self.assertEqual(13, len(list(SOURCE.rglob("*.java"))))
        self.assertEqual(22, len(list(SOURCE.rglob("*.kt"))))

    def test_frozen_neighbor_sources_keep_exact_hashes(self):
        for name, expected in FROZEN.items():
            actual = hashlib.sha256((SOURCE / name).read_bytes()).hexdigest()
            self.assertEqual(expected, actual, name)
