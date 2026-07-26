import pathlib
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[1]
SOURCE = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
SHELL_BRIDGE = SOURCE / "ShellBridge.kt"
SHELL_ACTIVITY = SOURCE / "ShellActivity.kt"
DOCK_VIEW_MODEL = SOURCE / "ui/shell/ShellViewModel.kt"
DOCK_ADAPTER = SOURCE / "ui/shell/NativeQuickControlsAdapter.kt"


class SmartisaxNativeDockPortalTest(unittest.TestCase):
    def test_native_dock_reuses_the_existing_portal_seam_without_exposing_pairing_material_or_changing_service_abi(self):
        bridge = SHELL_BRIDGE.read_text("utf-8")
        activity = SHELL_ACTIVITY.read_text("utf-8")
        view_model = DOCK_VIEW_MODEL.read_text("utf-8")
        adapter = DOCK_ADAPTER.read_text("utf-8")

        self.assertIn("LegacyPortalDockGateway(legacy)", bridge)
        self.assertIn("internal fun nativeDockPortalGateway()", bridge)
        self.assertIn("portal = nativeBridge.nativeDockPortalGateway()", activity)
        self.assertIn("DockIntent.RefreshPortal", activity)
        self.assertIn("interface DockPortalGateway", view_model)
        self.assertNotIn("JSONObject", view_model)
        self.assertNotIn("ShellJsonAdapter", view_model)
        self.assertNotIn("pairingCode", adapter)
        self.assertNotIn("startReason", adapter)
        self.assertNotIn("DevicePortalService", adapter)


if __name__ == "__main__":
    unittest.main()
