import hashlib
import importlib.util
import pathlib
import subprocess
import tempfile
import unittest
import zipfile
import xml.etree.ElementTree as ET


ROOT = pathlib.Path(__file__).resolve().parents[1]
AAPT2 = (
    ROOT
    / "third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/aapt2"
)
LEGACY_APK = ROOT / "hard-rom/build/apk/SmartisaxShell-legacy.apk"
GRADLE_APK = ROOT / "hard-rom/build/apk/SmartisaxShell-gradle.apk"
LEGACY_MANIFEST = ROOT / "apps/SmartisaxShell/AndroidManifest.xml"
GRADLE_OVERLAY = ROOT / "apps/SmartisaxShell/src/gradle/AndroidManifest.xml"
COMPARATOR = ROOT / "tools/r2-compare-smartisax-manifests.py"
ANDROID = "{http://schemas.android.com/apk/res/android}"
TOOLS = "{http://schemas.android.com/tools}"
LEGACY_MANIFEST_SHA256 = (
    "652b6b7493038815829a2f18f7402b3f168cd3ef98f9b9603f194ceb8d90a22a"
)
GRADLE_ONLY_NODES = (
    "DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
    "androidx.core.app.CoreComponentFactory",
    "androidx.startup.InitializationProvider",
    "androidx.emoji2.text.EmojiCompatInitializer",
    "androidx.lifecycle.ProcessLifecycleInitializer",
    "androidx.profileinstaller.ProfileInstallerInitializer",
    "androidx.profileinstaller.ProfileInstallReceiver",
    "androidx.profileinstaller.action.INSTALL_PROFILE",
    "androidx.profileinstaller.action.SKIP_FILE",
    "androidx.profileinstaller.action.SAVE_PROFILE",
    "androidx.profileinstaller.action.BENCHMARK_OPERATION",
)


def dump_compiled_manifest(apk: pathlib.Path) -> str:
    return subprocess.check_output(
        [str(AAPT2), "dump", "xmltree", "--file", "AndroidManifest.xml", str(apk)],
        text=True,
    )


def load_comparator():
    spec = importlib.util.spec_from_file_location("smartisax_manifest_compare", COMPARATOR)
    module = importlib.util.module_from_spec(spec)
    assert spec.loader is not None
    spec.loader.exec_module(module)
    return module


class SmartisaxCompiledManifestRegressionTest(unittest.TestCase):
    def test_one_exact_overlay_is_applied_to_debug_and_release(self):
        build = (ROOT / "apps/SmartisaxShell/build.gradle.kts").read_text("utf-8")
        self.assertIn('val gradleManifestOverlay = file("src/gradle/AndroidManifest.xml")', build)
        self.assertIn(
            'sourceSets["debug"].manifest.srcFile(gradleManifestOverlay)', build
        )
        self.assertIn(
            'sourceSets["release"].manifest.srcFile(gradleManifestOverlay)', build
        )

        root = ET.parse(GRADLE_OVERLAY).getroot()
        permission = root.find("permission")
        uses_permission = root.find("uses-permission")
        application = root.find("application")
        self.assertIsNotNone(permission)
        self.assertIsNotNone(uses_permission)
        self.assertIsNotNone(application)
        dynamic_permission = "${applicationId}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
        self.assertEqual(permission.attrib, {
            ANDROID + "name": dynamic_permission,
            TOOLS + "node": "remove",
        })
        self.assertEqual(uses_permission.attrib, {
            ANDROID + "name": dynamic_permission,
            TOOLS + "node": "remove",
        })
        self.assertEqual(
            application.attrib,
            {TOOLS + "remove": "android:appComponentFactory"},
        )
        self.assertEqual(
            application.find("provider").attrib,
            {
                ANDROID + "name": "androidx.startup.InitializationProvider",
                TOOLS + "ignore": "MissingClass",
                TOOLS + "node": "remove",
            },
        )
        self.assertEqual(
            application.find("receiver").attrib,
            {
                ANDROID + "name": "androidx.profileinstaller.ProfileInstallReceiver",
                TOOLS + "ignore": "MissingClass",
                TOOLS + "node": "remove",
            },
        )
        self.assertEqual([child.tag for child in root], [
            "permission", "uses-permission", "application",
        ])

    def test_normalization_allows_only_declared_compiler_differences(self):
        module = load_comparator()
        legacy_xmltree = """\
  E: manifest (line=2)
    A: package=\"com.smartisax.browser\" (Raw: \"com.smartisax.browser\")
      E: application (line=3)
        A: http://schemas.android.com/apk/res/android:label(0x01010001)=@0x7f020000
          E: activity (line=4)
            A: http://schemas.android.com/apk/res/android:name(0x01010003)=\".ShellActivity\" (Raw: \".ShellActivity\")
            A: http://schemas.android.com/apk/res/android:exported(0x01010010)=true
      E: uses-permission (line=5)
        A: http://schemas.android.com/apk/res/android:name(0x01010003)=\"android.permission.INTERNET\" (Raw: \"android.permission.INTERNET\")
"""
        gradle_xmltree = """\
  E: manifest (line=20)
    A: platformBuildVersionName=15
    A: http://schemas.android.com/apk/res/android:compileSdkVersion(0x01010572)=35
    A: package=\"com.smartisax.browser\" (Raw: \"com.smartisax.browser\")
      E: uses-permission (line=50)
        A: http://schemas.android.com/apk/res/android:name(0x01010003)=\"android.permission.INTERNET\" (Raw: \"android.permission.INTERNET\")
      E: application (line=30)
          E: activity (line=40)
            A: http://schemas.android.com/apk/res/android:exported(0x01010010)=true
            A: http://schemas.android.com/apk/res/android:name(0x01010003)=\"com.smartisax.browser.ShellActivity\" (Raw: \"com.smartisax.browser.ShellActivity\")
        A: http://schemas.android.com/apk/res/android:label(0x01010001)=@0x7f0e001c
"""
        legacy_resources = "resource 0x7f020000 string/app_name\n  () \"Smartisax\"\n"
        gradle_resources = "resource 0x7f0e001c string/app_name\n  () \"Smartisax\"\n"
        self.assertEqual(
            module.normalize_manifest_xmltree(legacy_xmltree, legacy_resources),
            module.normalize_manifest_xmltree(gradle_xmltree, gradle_resources),
        )

    def test_normalization_detects_component_attribute_drift(self):
        module = load_comparator()
        baseline = """\
  E: manifest (line=2)
    A: package=\"com.smartisax.browser\" (Raw: \"com.smartisax.browser\")
      E: application (line=3)
          E: service (line=4)
            A: http://schemas.android.com/apk/res/android:name(0x01010003)=\".DevicePortalService\" (Raw: \".DevicePortalService\")
            A: http://schemas.android.com/apk/res/android:exported(0x01010010)=false
"""
        changed = baseline.replace("exported(0x01010010)=false", "exported(0x01010010)=true")
        self.assertNotEqual(
            module.normalize_manifest_xmltree(baseline, ""),
            module.normalize_manifest_xmltree(changed, ""),
        )

    def test_normalization_detects_changed_value_for_same_resource_symbol(self):
        module = load_comparator()
        xmltree = """\
  E: manifest (line=2)
    A: package=\"com.smartisax.browser\" (Raw: \"com.smartisax.browser\")
      E: application (line=3)
        A: http://schemas.android.com/apk/res/android:label(0x01010001)=@0x7f020000
"""
        original = "resource 0x7f020000 string/app_name\n  () \"Smartisax\"\n"
        changed = "resource 0x7f020000 string/app_name\n  () \"Not Smartisax\"\n"
        self.assertNotEqual(
            module.normalize_manifest_xmltree(xmltree, original),
            module.normalize_manifest_xmltree(xmltree, changed),
        )

    def test_normalization_detects_changed_configuration_specific_resource_value(self):
        module = load_comparator()
        xmltree = """\
  E: manifest (line=2)
    A: package=\"com.smartisax.browser\" (Raw: \"com.smartisax.browser\")
      E: application (line=3)
        A: http://schemas.android.com/apk/res/android:label(0x01010001)=@0x7f020000
"""
        original = """\
resource 0x7f020000 string/app_name
  () \"Smartisax\"
  (zh-rCN) \"锤科\"
"""
        changed = original.replace("锤科", "锤子")
        self.assertNotEqual(
            module.normalize_manifest_xmltree(xmltree, original),
            module.normalize_manifest_xmltree(xmltree, changed),
        )

    def test_normalization_rejects_malformed_attribute_record(self):
        module = load_comparator()
        malformed = """\
  E: manifest (line=2)
    A: package=\"com.smartisax.browser\" (Raw: \"com.smartisax.browser\")
    A: this record has no equals sign
"""
        with self.assertRaisesRegex(ValueError, "unrecognized.*AAPT2.*A:"):
            module.normalize_manifest_xmltree(malformed, "")

    def test_normalization_rejects_malformed_element_record(self):
        module = load_comparator()
        malformed = """\
  E: manifest (line=2)
    A: package=\"com.smartisax.browser\" (Raw: \"com.smartisax.browser\")
      E: activity (line=3) trailing-garbage
"""
        with self.assertRaisesRegex(ValueError, "unrecognized.*AAPT2.*E:"):
            module.normalize_manifest_xmltree(malformed, "")

    def test_numeric_and_symbolic_resource_references_normalize_recursively(self):
        module = load_comparator()
        xmltree = """\
  E: manifest (line=2)
    A: package=\"com.smartisax.browser\" (Raw: \"com.smartisax.browser\")
      E: application (line=3)
        A: http://schemas.android.com/apk/res/android:theme(0x01010000)=@0x7f030000
"""
        numeric = """\
resource 0x7f020000 string/app_name
  () \"Smartisax\"
resource 0x7f030000 style/AppTheme
  () @0x7f020000
"""
        symbolic = numeric.replace("@0x7f020000", "@string/app_name")
        self.assertEqual(
            module.normalize_manifest_xmltree(xmltree, numeric),
            module.normalize_manifest_xmltree(xmltree, symbolic),
        )

        bare_numeric = numeric.replace("() @0x7f020000", "() parent=0x7f020000")
        named = numeric.replace("() @0x7f020000", "() parent=@string/app_name")
        self.assertEqual(
            module.normalize_manifest_xmltree(xmltree, bare_numeric),
            module.normalize_manifest_xmltree(xmltree, named),
        )

    def test_manifest_contract_mutations_remain_unequal(self):
        module = load_comparator()
        baseline = """\
  E: manifest (line=2)
    A: package=\"com.smartisax.browser\" (Raw: \"com.smartisax.browser\")
    A: http://schemas.android.com/apk/res/android:versionCode(0x0101021b)=70
    A: http://schemas.android.com/apk/res/android:versionName(0x0101021c)=\"0.7.19\" (Raw: \"0.7.19\")
      E: uses-sdk (line=3)
        A: http://schemas.android.com/apk/res/android:minSdkVersion(0x0101020c)=30
        A: http://schemas.android.com/apk/res/android:targetSdkVersion(0x01010270)=30
      E: uses-permission (line=4)
        A: http://schemas.android.com/apk/res/android:name(0x01010003)=\"android.permission.INTERNET\" (Raw: \"android.permission.INTERNET\")
      E: uses-feature (line=5)
        A: http://schemas.android.com/apk/res/android:name(0x01010003)=\"android.hardware.camera\" (Raw: \"android.hardware.camera\")
        A: http://schemas.android.com/apk/res/android:required(0x0101028e)=false
      E: application (line=6)
        A: http://schemas.android.com/apk/res/android:enabled(0x0101000e)=true
          E: service (line=7)
            A: http://schemas.android.com/apk/res/android:name(0x01010003)=\".DevicePortalService\" (Raw: \".DevicePortalService\")
            A: http://schemas.android.com/apk/res/android:exported(0x01010010)=false
              E: intent-filter (line=8)
                  E: action (line=9)
                    A: http://schemas.android.com/apk/res/android:name(0x01010003)=\"com.smartisax.PORTAL\" (Raw: \"com.smartisax.PORTAL\")
              E: meta-data (line=10)
                A: http://schemas.android.com/apk/res/android:name(0x01010003)=\"mode\" (Raw: \"mode\")
                A: http://schemas.android.com/apk/res/android:value(0x01010024)=\"safe\" (Raw: \"safe\")
"""
        mutations = {
            "package": ("com.smartisax.browser", "com.smartisax.changed"),
            "version": ("0.7.19", "0.7.20"),
            "sdk": ("minSdkVersion(0x0101020c)=30", "minSdkVersion(0x0101020c)=29"),
            "permission": ("android.permission.INTERNET", "android.permission.CAMERA"),
            "feature": ("android.hardware.camera", "android.hardware.location"),
            "application": ("enabled(0x0101000e)=true", "enabled(0x0101000e)=false"),
            "component": (".DevicePortalService", ".OtherService"),
            "exported": ("exported(0x01010010)=false", "exported(0x01010010)=true"),
            "filter": ("com.smartisax.PORTAL", "com.smartisax.CHANGED"),
            "metadata": ('\"safe\"', '\"unsafe\"'),
        }
        normalized = module.normalize_manifest_xmltree(baseline, "")
        for label, (old, new) in mutations.items():
            with self.subTest(label=label):
                changed = baseline.replace(old, new)
                self.assertNotEqual(
                    normalized,
                    module.normalize_manifest_xmltree(changed, ""),
                )

    def test_packaged_xml_content_change_is_not_hidden_by_resource_symbol(self):
        module = load_comparator()
        with tempfile.TemporaryDirectory() as directory:
            mutated_apk = pathlib.Path(directory) / "mutated.apk"
            target = "res/drawable/ic_smartisax_browser.xml"
            with zipfile.ZipFile(LEGACY_APK) as source, zipfile.ZipFile(mutated_apk, "w") as output:
                for entry in source.infolist():
                    data = source.read(entry.filename)
                    if entry.filename == target:
                        self.assertIn(b"M31,27", data)
                        data = data.replace(b"M31,27", b"M32,27", 1)
                    output.writestr(entry, data)
            with self.assertRaisesRegex(ValueError, "compiled manifest semantics differ"):
                module.compare_apks(LEGACY_APK, mutated_apk, AAPT2)

    def test_legacy_manifest_source_bytes_are_unchanged(self):
        self.assertEqual(
            hashlib.sha256(LEGACY_MANIFEST.read_bytes()).hexdigest(),
            LEGACY_MANIFEST_SHA256,
        )

    def test_current_gradle_apk_has_no_dependency_injected_manifest_nodes(self):
        self.assertTrue(LEGACY_APK.is_file(), LEGACY_APK)
        self.assertTrue(GRADLE_APK.is_file(), GRADLE_APK)
        legacy = dump_compiled_manifest(LEGACY_APK)
        gradle = dump_compiled_manifest(GRADLE_APK)
        for forbidden in GRADLE_ONLY_NODES:
            with self.subTest(forbidden=forbidden):
                self.assertNotIn(forbidden, legacy)
                self.assertNotIn(forbidden, gradle)

    def test_retained_legacy_and_gradle_apks_have_equal_manifest_semantics(self):
        module = load_comparator()
        result = module.compare_apks(LEGACY_APK, GRADLE_APK, AAPT2)
        self.assertEqual(result["status"], "equal")


if __name__ == "__main__":
    unittest.main()
