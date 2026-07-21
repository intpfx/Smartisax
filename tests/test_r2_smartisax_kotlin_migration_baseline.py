import importlib.util
import json
import pathlib
import re
import unittest
import xml.etree.ElementTree as ET


ROOT = pathlib.Path(__file__).resolve().parents[1]
SCRIPT = ROOT / "tools/r2-smartisax-kotlin-migration-baseline.py"
ANDROID = "{http://schemas.android.com/apk/res/android}"
GRADLE_VERIFICATION = "{https://schema.gradle.org/dependency-verification}"
PRERELEASE = re.compile(r"(?:^|[._-])(alpha|beta|rc|snapshot)(?:[._-]?\d*)?(?:$|[._-])", re.I)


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

    def test_gradle_toolchain_is_pinned(self):
        launcher = (ROOT / "gradlew").read_text("utf-8")
        wrapper = (ROOT / "gradle/wrapper/gradle-wrapper.properties").read_text("utf-8")
        catalog = (ROOT / "gradle/libs.versions.toml").read_text("utf-8")
        properties = (ROOT / "gradle.properties").read_text("utf-8")
        self.assertIn("gradle-8.13-bin.zip", wrapper)
        self.assertIn(
            "distributionSha256Sum=20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78",
            wrapper,
        )
        self.assertIn('agp = "8.13.2"', catalog)
        self.assertIn('kotlin = "2.3.21"', catalog)
        self.assertIn('material = "1.14.0"', catalog)
        self.assertNotRegex(catalog, r'version\s*=\s*"[^\"]*\+[^\"]*"')
        self.assertIn("org.gradle.java.home=/opt/homebrew/opt/openjdk@21", properties)
        fallback = '''if [ -z "$JAVA_HOME" ] && [ -x "/opt/homebrew/opt/openjdk@21/bin/java" ] ; then
    JAVA_HOME=/opt/homebrew/opt/openjdk@21
fi'''
        self.assertIn(fallback, launcher)
        self.assertLess(launcher.index(fallback), launcher.index('if [ -n "$JAVA_HOME" ] ; then'))

    def test_android_module_preserves_runtime_contract(self):
        build = (ROOT / "apps/SmartisaxShell/build.gradle.kts").read_text("utf-8")
        manifest = ET.parse(ROOT / "apps/SmartisaxShell/AndroidManifest.xml").getroot()
        for expected in (
            "compileSdk = 35", "minSdk = 30", "targetSdk = 30",
            'applicationId = "com.smartisax.browser"', 'java.srcDirs("src")',
            'kotlin.srcDir("src")', 'assets.srcDirs("assets")',
            "webrtc-sdk-android-125.6422.07.aar", "generateShellAssets",
            'baseline = file("lint-baseline.xml")',
        ):
            self.assertIn(expected, build)
        sdk = manifest.find("uses-sdk")
        self.assertIsNotNone(sdk)
        self.assertEqual(sdk.attrib[ANDROID + "minSdkVersion"], "30")
        self.assertEqual(sdk.attrib[ANDROID + "targetSdkVersion"], "30")
        self.assertTrue((ROOT / "apps/SmartisaxShell/gradle.lockfile").is_file())
        self.assertTrue((ROOT / "apps/SmartisaxShell/lint-baseline.xml").is_file())
        self.assertTrue((ROOT / "gradle/verification-metadata.xml").is_file())

    def test_locked_dependencies_have_sha256_verification(self):
        lock_lines = (ROOT / "apps/SmartisaxShell/gradle.lockfile").read_text("utf-8").splitlines()
        locked = {
            line.split("=", 1)[0]
            for line in lock_lines
            if line and not line.startswith("#") and not line.startswith("empty=")
        }
        self.assertTrue(locked)

        metadata = ET.parse(ROOT / "gradle/verification-metadata.xml").getroot()
        verified = {}
        for component in metadata.findall(f".//{GRADLE_VERIFICATION}component"):
            coordinate = ":".join(component.attrib[key] for key in ("group", "name", "version"))
            checksums = [
                sha.attrib.get("value", "")
                for sha in component.findall(f".//{GRADLE_VERIFICATION}sha256")
            ]
            self.assertTrue(checksums, f"missing SHA-256 verification for {coordinate}")
            for checksum in checksums:
                self.assertRegex(checksum, r"\A[0-9a-f]{64}\Z", coordinate)
            verified[coordinate] = checksums

        missing_verification = sorted(locked - verified.keys())
        self.assertEqual(missing_verification, [])

    def test_resolved_dependencies_are_stable(self):
        lock_lines = (ROOT / "apps/SmartisaxShell/gradle.lockfile").read_text("utf-8").splitlines()
        locked = {
            line.split("=", 1)[0]
            for line in lock_lines
            if line and not line.startswith("#") and not line.startswith("empty=")
        }
        metadata = ET.parse(ROOT / "gradle/verification-metadata.xml").getroot()
        verified = {
            ":".join(component.attrib[key] for key in ("group", "name", "version"))
            for component in metadata.findall(f".//{GRADLE_VERIFICATION}component")
        }

        unstable = sorted(
            coordinate
            for coordinate in locked | verified
            if "+" in coordinate.rsplit(":", 1)[-1]
            or PRERELEASE.search(coordinate.rsplit(":", 1)[-1])
        )
        self.assertEqual(unstable, [])
