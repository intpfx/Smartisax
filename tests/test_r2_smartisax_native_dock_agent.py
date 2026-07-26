import pathlib
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[1]
SOURCE = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
SHELL_BRIDGE = SOURCE / "ShellBridge.kt"
SHELL_ACTIVITY = SOURCE / "ShellActivity.kt"
DOCK_VIEW_MODEL = SOURCE / "ui/shell/ShellViewModel.kt"
DOCK_ADAPTER = SOURCE / "ui/shell/NativeQuickControlsAdapter.kt"
RUNTIME = SOURCE / "SmartisaxAgentProvider.kt"


class SmartisaxNativeDockAgentTest(unittest.TestCase):
    def test_native_dock_reuses_the_existing_agent_runtime_boundary_without_json_or_secret_projection(self):
        bridge = SHELL_BRIDGE.read_text("utf-8")
        activity = SHELL_ACTIVITY.read_text("utf-8")
        view_model = DOCK_VIEW_MODEL.read_text("utf-8")
        adapter = DOCK_ADAPTER.read_text("utf-8")
        runtime = RUNTIME.read_text("utf-8")

        self.assertIn("LegacyAgentDockGateway(legacy)", bridge)
        self.assertIn("internal fun nativeDockAgentGateway()", bridge)
        self.assertIn("agent = nativeBridge.nativeDockAgentGateway()", activity)
        self.assertIn("DockIntent.RefreshAgent", activity)
        self.assertIn("interface DockAgentGateway", view_model)
        self.assertNotIn("JSONObject", view_model)
        self.assertNotIn("ShellJsonAdapter", view_model)
        for forbidden in ("mimoApiKey", "deepSeekApiKey", "lastMessage", "nodeId", "summary"):
            self.assertNotIn(forbidden, adapter)
        self.assertIn("fun start(requestedGoal: String?): JSONObject", runtime)
        self.assertIn("fun stop(): JSONObject", runtime)
        self.assertIn("fun statusJson(): JSONObject", runtime)


if __name__ == "__main__":
    unittest.main()
