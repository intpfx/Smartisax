import importlib.util
import pathlib
import tempfile
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[1]
SCRIPT = ROOT / "tools/r2-smartisax-kotlin-migration-baseline.py"


def load_module():
    spec = importlib.util.spec_from_file_location("smartisax_baseline", SCRIPT)
    module = importlib.util.module_from_spec(spec)
    assert spec.loader is not None
    spec.loader.exec_module(module)
    return module


class SmartisaxPlatformControlsMigrationTest(unittest.TestCase):
    def test_javascript_interface_scanner_accepts_kotlin(self):
        module = load_module()
        source = '''
            @JavascriptInterface
            fun getWirelessAdbStatus(): String = "{}"
            @JavascriptInterface
            fun saveAgentConfig(rawConfig: String): String = rawConfig
        '''
        self.assertEqual(
            module.javascript_interfaces(source),
            ["getWirelessAdbStatus", "saveAgentConfig"],
        )

    def test_javascript_interface_scanner_does_not_hide_duplicates(self):
        module = load_module()
        source = """
            @JavascriptInterface fun getPortalStatus(): String = "{}"
            @JavascriptInterface fun getPortalStatus(raw: String): String = raw
        """
        self.assertEqual(
            module.javascript_interfaces(source),
            ["getPortalStatus", "getPortalStatus"],
        )

    def test_exactly_one_source_accepts_each_language_and_rejects_zero_or_both(self):
        module = load_module()
        with tempfile.TemporaryDirectory() as raw:
            directory = pathlib.Path(raw)
            java = directory / "ShellBridge.java"
            kotlin = directory / "ShellBridge.kt"
            with self.assertRaisesRegex(ValueError, "expected exactly one source"):
                module.exactly_one_source(directory, "ShellBridge")
            java.write_text("final class ShellBridge {}", "utf-8")
            self.assertEqual(java, module.exactly_one_source(directory, "ShellBridge"))
            java.unlink()
            kotlin.write_text("class ShellBridge", "utf-8")
            self.assertEqual(kotlin, module.exactly_one_source(directory, "ShellBridge"))
            java.write_text("final class ShellBridge {}", "utf-8")
            with self.assertRaisesRegex(ValueError, "expected exactly one source"):
                module.exactly_one_source(directory, "ShellBridge")

    def test_baseline_hashes_kotlin_production_sources(self):
        baseline = load_module().collect_baseline(ROOT)
        self.assertIn("kotlin", baseline)
        self.assertGreaterEqual(baseline["kotlin"]["file_count"], 1)
        provider = "apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt"
        self.assertIn(provider, baseline["sha256"])

    def test_repository_has_exactly_one_kotlin_shell_bridge(self):
        module = load_module()
        source = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
        selected = module.exactly_one_source(source, "ShellBridge")
        self.assertEqual(selected.name, "ShellBridge.kt")
        self.assertEqual(10, len(list(source.rglob("*.java"))))
        self.assertEqual(24, len(list(source.rglob("*.kt"))))
