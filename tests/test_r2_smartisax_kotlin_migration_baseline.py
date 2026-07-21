import importlib.util
import json
import pathlib
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[1]
SCRIPT = ROOT / "tools/r2-smartisax-kotlin-migration-baseline.py"


def load_module():
    spec = importlib.util.spec_from_file_location("smartisax_baseline", SCRIPT)
    module = importlib.util.module_from_spec(spec)
    assert spec.loader is not None
    spec.loader.exec_module(module)
    return module


class SmartisaxKotlinMigrationBaselineTest(unittest.TestCase):
    def test_current_source_contract(self):
        baseline = load_module().collect_baseline(ROOT)
        self.assertEqual(baseline["manifest"], {
            "package": "com.smartisax.browser", "version_name": "0.7.19",
            "version_code": 70, "min_sdk": 30, "target_sdk": 30,
        })
        self.assertEqual(baseline["java"]["file_count"], 16)
        self.assertEqual(baseline["java"]["line_count"], 10315)
        self.assertEqual(baseline["javascript_interfaces"], [
            "disablePortal", "disablePortalAutoStart", "disableWirelessAdb",
            "enablePortal", "enablePortalAutoStart", "enableWirelessAdb",
            "getAgentStatus", "getHeadingStatus", "getPortalStatus",
            "getQuickToggleStatus", "getSystemThemeStatus", "getWirelessAdbStatus",
            "saveAgentConfig", "setQuickBrightness", "setSystemThemeMode",
            "startAgent", "stopAgent", "toggleQuickControl",
        ])
        self.assertIn("apps/SmartisaxShell/assets-src/shell.ts", baseline["sha256"])
        json.dumps(baseline, sort_keys=True)
