import hashlib
import importlib.util
import json
import pathlib
import re
import subprocess
import unittest
import xml.etree.ElementTree as ET


ROOT = pathlib.Path(__file__).resolve().parents[1]
SCRIPT = ROOT / "tools/r2-smartisax-kotlin-migration-baseline.py"
ANDROID = "{http://schemas.android.com/apk/res/android}"
GRADLE_VERIFICATION = "{https://schema.gradle.org/dependency-verification}"
PRERELEASE = re.compile(r"(?:^|[._-])(alpha|beta|rc|snapshot)(?:[._-]?\d*)?(?:$|[._-])", re.I)
# Resolved from AGP 8.13.2: Jetifier is on the plugin buildEnvironment path;
# every UTP coordinate below is locked only to `_internal-unified-test-platform-*`.
AGP_8_13_2_INTERNAL_PRERELEASES = {
    "com.android.tools.build.jetifier:jetifier-core:1.0.0-beta10",
    "com.android.tools.build.jetifier:jetifier-processor:1.0.0-beta10",
    "com.google.testing.platform:android-device-provider-local:0.0.9-alpha03",
    "com.google.testing.platform:android-driver-instrumentation:0.0.9-alpha03",
    "com.google.testing.platform:android-test-plugin:0.0.9-alpha03",
    "com.google.testing.platform:core-proto:0.0.9-alpha03",
    "com.google.testing.platform:core:0.0.9-alpha03",
    "com.google.testing.platform:launcher:0.0.9-alpha03",
}
COLD_CACHE_REQUIRED_ARTIFACTS = {
    ("com.google.guava:guava-parent:33.3.1-jre", "guava-parent-33.3.1-jre.pom"),
    ("com.google.guava:guava-parent:33.4.8-jre", "guava-parent-33.4.8-jre.pom"),
    ("org.jetbrains.kotlinx:kotlinx-coroutines-bom:1.8.0", "kotlinx-coroutines-bom-1.8.0.pom"),
    ("org.junit:junit-bom:5.10.2", "junit-bom-5.10.2.module"),
}


def load_module():
    spec = importlib.util.spec_from_file_location("smartisax_baseline", SCRIPT)
    module = importlib.util.module_from_spec(spec)
    assert spec.loader is not None
    spec.loader.exec_module(module)
    return module


def shell_bridge_source(source):
    candidates = [source / "ShellBridge.java", source / "ShellBridge.kt"]
    existing = [path for path in candidates if path.is_file()]
    if len(existing) != 1:
        raise AssertionError(f"expected exactly one ShellBridge source, got {existing}")
    return existing[0]


class SmartisaxKotlinMigrationBaselineTest(unittest.TestCase):
    def test_current_source_contract(self):
        baseline = load_module().collect_baseline(ROOT)
        self.assertEqual(baseline["manifest"], {
            "package": "com.smartisax.browser", "version_name": "0.7.19",
            "version_code": 70, "min_sdk": 30, "target_sdk": 30,
        })
        self.assertEqual(baseline["java"]["file_count"], 6)
        self.assertEqual(baseline["java"]["line_count"], 5133)
        self.assertEqual(baseline["kotlin"]["file_count"], 26)
        bridge = shell_bridge_source(ROOT / "apps/SmartisaxShell/src/com/smartisax/browser")
        self.assertEqual(bridge.name, "ShellBridge.kt")
        self.assertFalse(bridge.with_suffix(".java").exists())
        controller = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxInputController.kt"
        self.assertTrue(controller.is_file())
        self.assertFalse(controller.with_suffix(".java").exists())
        self.assertGreater(baseline["kotlin"]["line_count"], 0)
        production = sorted(
            path.relative_to(ROOT).as_posix()
            for suffix in ("*.java", "*.kt")
            for path in (ROOT / "apps/SmartisaxShell/src").rglob(suffix)
        )
        self.assertTrue(all(path in baseline["sha256"] for path in production))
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

    def test_agent_action_config_and_providers_are_co_located_in_kotlin(self):
        source = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
        provider = source / "SmartisaxAgentProvider.kt"
        self.assertFalse((source / "SmartisaxAgentProvider.java").exists())
        self.assertFalse((source / "SmartisaxAgentAction.java").exists())
        self.assertTrue(provider.exists())
        self.assertFalse((source / "SmartisaxAgentConfig.kt").exists())
        self.assertFalse((source / "SmartisaxAgentProviders.java").exists())
        self.assertFalse((source / "SmartisaxAgentProviders.kt").exists())
        self.assertFalse((source / "SmartisaxScreenCapture.java").exists())
        self.assertFalse((source / "SmartisaxScreenCapture.kt").exists())
        text = provider.read_text("utf-8")
        self.assertEqual(text.count("private interface SmartisaxAgentProvider"), 1)
        self.assertEqual(text.count("private class SmartisaxAgentAction"), 1)
        self.assertEqual(text.count("internal class SmartisaxAgentConfig private constructor("), 1)
        self.assertEqual(text.count("internal object SmartisaxAgentConfigFacade"), 1)
        self.assertEqual(text.count("private class SmartisaxAgentProviders private constructor()"), 1)
        self.assertEqual(text.count("internal class SmartisaxScreenCapture private constructor()"), 1)
        base_provider = subprocess.check_output(
            [
                "git",
                "show",
                "e92a5d4234b8053b8113f32411cadd6266b824b1:"
                "apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt",
            ],
            cwd=ROOT,
        )
        self.assertEqual(29747, len(base_provider))
        self.assertEqual(
            "0c08a0990080e42e77e4a904d1233d763479134e599cc7c2c06beb813a73193f",
            hashlib.sha256(base_provider).hexdigest(),
        )
        legacy = text
        for migrated, original in (
            ("import android.graphics.Point\n", ""),
            ("import android.os.SystemClock\n", ""),
            ("internal class SmartisaxAgentConfig private constructor(",
             "private class SmartisaxAgentConfig private constructor("),
            ("request.observation!!.jpegDataUrl()", "request.observation.jpegDataUrl()"),
            ("internal class SmartisaxScreenCapture private constructor()",
             "private class SmartisaxScreenCapture private constructor()"),
        ):
            self.assertEqual(legacy.count(migrated), 1)
            legacy = legacy.replace(migrated, original, 1)
        self.assertTrue(legacy.encode("utf-8").startswith(base_provider))
        self.assertEqual(text.count("internal class SmartisaxAgentRuntime private constructor("), 1)
        self.assertFalse((source / "SmartisaxAgentRuntime.java").exists())
        self.assertEqual(len(list(source.glob("*.java"))), 6)

    def test_agent_config_and_providers_offline_guard_tracks_co_location(self):
        source = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
        provider = source / "SmartisaxAgentProvider.kt"
        self.assertFalse((source / "SmartisaxAgentConfig.java").exists())
        self.assertFalse((source / "SmartisaxAgentConfig.kt").exists())
        self.assertFalse((source / "SmartisaxAgentProviders.java").exists())
        self.assertFalse((source / "SmartisaxAgentProviders.kt").exists())
        self.assertTrue(provider.exists())
        text = provider.read_text("utf-8")
        self.assertEqual(text.count("internal class SmartisaxAgentConfig"), 1)
        self.assertEqual(text.count("private class SmartisaxAgentProviders"), 1)
        self.assertEqual(text.count("internal class SmartisaxAgentRuntime"), 1)
        self.assertEqual(len(list(source.glob("*.java"))), 6)
        offline = (ROOT / "tools/r2-agent0-offline-tests.py").read_text("utf-8")
        self.assertIn('SRC / "SmartisaxAgentProvider.kt"', offline)
        self.assertIn('not (SRC / "SmartisaxAgentConfig.kt").exists()', offline)
        self.assertIn('not (SRC / "SmartisaxAgentProviders.java").exists()', offline)
        self.assertIn('not (SRC / "SmartisaxAgentRuntime.java").exists()', offline)
        self.assertNotIn('SRC / "SmartisaxAgentConfig.java"', offline)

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
            "jniLibs.useLegacyPackaging = true",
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
        verified_artifacts = set()
        for component in metadata.findall(f".//{GRADLE_VERIFICATION}component"):
            coordinate = ":".join(component.attrib[key] for key in ("group", "name", "version"))
            artifacts = component.findall(f"{GRADLE_VERIFICATION}artifact")
            self.assertTrue(artifacts, f"missing artifacts for {coordinate}")
            verified[coordinate] = []
            for artifact in artifacts:
                artifact_name = artifact.attrib["name"]
                checksums = [
                    sha.attrib.get("value", "")
                    for sha in artifact.findall(f"{GRADLE_VERIFICATION}sha256")
                ]
                artifact_id = (coordinate, artifact_name)
                self.assertTrue(checksums, f"missing SHA-256 verification for {artifact_id}")
                for checksum in checksums:
                    self.assertRegex(checksum, r"\A[0-9a-f]{64}\Z", artifact_id)
                verified[coordinate].extend(checksums)
                verified_artifacts.add(artifact_id)

        missing_verification = sorted(locked - verified.keys())
        self.assertEqual(missing_verification, [])
        self.assertEqual(
            sorted(COLD_CACHE_REQUIRED_ARTIFACTS - verified_artifacts),
            [],
        )

    def test_resolved_dependencies_allow_only_agp_internal_prereleases(self):
        lock_lines = (ROOT / "apps/SmartisaxShell/gradle.lockfile").read_text("utf-8").splitlines()
        locked_configurations = {
            line.split("=", 1)[0]: line.split("=", 1)[1].split(",")
            for line in lock_lines
            if line and not line.startswith("#") and not line.startswith("empty=")
        }
        locked = set(locked_configurations)
        metadata = ET.parse(ROOT / "gradle/verification-metadata.xml").getroot()
        verified = {
            ":".join(component.attrib[key] for key in ("group", "name", "version"))
            for component in metadata.findall(f".//{GRADLE_VERIFICATION}component")
        }

        unstable = {
            coordinate
            for coordinate in locked | verified
            if "+" in coordinate.rsplit(":", 1)[-1]
            or PRERELEASE.search(coordinate.rsplit(":", 1)[-1])
        }
        self.assertEqual(unstable, AGP_8_13_2_INTERNAL_PRERELEASES)

        utp_prereleases = {
            coordinate
            for coordinate in AGP_8_13_2_INTERNAL_PRERELEASES
            if coordinate.startswith("com.google.testing.platform:")
        }
        for coordinate in utp_prereleases:
            self.assertIn(coordinate, locked_configurations)
            self.assertTrue(all(
                configuration.startswith("_internal-unified-test-platform-")
                for configuration in locked_configurations[coordinate]
            ), coordinate)

        jetifier_prereleases = (
            AGP_8_13_2_INTERNAL_PRERELEASES - utp_prereleases
        )
        self.assertLessEqual(jetifier_prereleases, verified - locked)

        application_dependencies = {
            line.split("=", 1)[0]
            for line in lock_lines
            if line
            and not line.startswith("#")
            and not line.startswith("empty=")
            and any(
                not configuration.startswith("_internal-")
                for configuration in line.split("=", 1)[1].split(",")
            )
        }
        unstable_application_dependencies = sorted(
            coordinate
            for coordinate in application_dependencies
            if "+" in coordinate.rsplit(":", 1)[-1]
            or PRERELEASE.search(coordinate.rsplit(":", 1)[-1])
        )
        self.assertEqual(unstable_application_dependencies, [])
