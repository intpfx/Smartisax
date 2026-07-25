from __future__ import annotations

import hashlib
import pathlib
import re
import unittest
import xml.etree.ElementTree as ET


ROOT = pathlib.Path(__file__).resolve().parents[1]
SRC = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
TEST = (
    ROOT
    / "apps/SmartisaxShell/test/com/smartisax/browser"
    / "PortalBootReceiverCompatibilityTest.java"
)
JAVA_OWNER = SRC / "PortalBootReceiver.java"
KOTLIN_OWNER = SRC / "PortalBootReceiver.kt"
MANIFEST = ROOT / "apps/SmartisaxShell/AndroidManifest.xml"
ANDROID = "{http://schemas.android.com/apk/res/android}"

EXPECTED_METHODS = [
    "outerJavaAbiStaysExact",
    "nullContextOrIntentIsIgnored",
    "nullOrUnknownActionIsIgnoredWhenEnabled",
    "acceptedActionsAreIgnoredWhenAutoStartIsDisabled",
    "bootCompletedStartsPortalWithExactReason",
    "packageReplacedStartsPortalWithExactReason",
    "runtimeFailureFromStartIsSwallowed",
    "receiverUsesApplicationContextForPortalStart",
]


def sha256(path: pathlib.Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


class PortalBootReceiverMigrationTest(unittest.TestCase):
    def test_java_owner_characterization_and_inventory_are_frozen(self) -> None:
        self.assertTrue(JAVA_OWNER.is_file())
        self.assertFalse(KOTLIN_OWNER.exists())
        self.assertEqual(
            "7cced1c5e53a1172a5cc4f833c8fb226401af959dd3faec432b99f8d666c91a7",
            sha256(JAVA_OWNER),
        )
        self.assertEqual(
            "f2ea655e8f76691cc96e2765ae58a17ed490fa05e02de2309187ca497989a6d9",
            sha256(TEST),
        )
        names = re.findall(r"@Test\s+public void\s+(\w+)\(", TEST.read_text("utf-8"))
        self.assertEqual(EXPECTED_METHODS, names)
        source_root = ROOT / "apps/SmartisaxShell/src"
        java = sorted(source_root.rglob("*.java"))
        kotlin = sorted(source_root.rglob("*.kt"))
        self.assertEqual(
            (6, 2432, 27),
            (
                len(java),
                sum(len(path.read_text("utf-8").splitlines()) for path in java),
                len(kotlin),
            ),
        )

    def test_manifest_permission_receiver_actions_and_export_policy_are_exact(self) -> None:
        manifest = ET.parse(MANIFEST).getroot()
        permissions = [
            node.attrib[ANDROID + "name"]
            for node in manifest.findall("uses-permission")
            if node.attrib.get(ANDROID + "name") == "android.permission.RECEIVE_BOOT_COMPLETED"
        ]
        self.assertEqual(["android.permission.RECEIVE_BOOT_COMPLETED"], permissions)
        receivers = [
            node
            for node in manifest.findall("./application/receiver")
            if node.attrib.get(ANDROID + "name") == ".PortalBootReceiver"
        ]
        self.assertEqual(1, len(receivers))
        receiver = receivers[0]
        self.assertEqual("true", receiver.attrib.get(ANDROID + "enabled"))
        self.assertEqual("false", receiver.attrib.get(ANDROID + "exported"))
        self.assertEqual(
            [
                "android.intent.action.BOOT_COMPLETED",
                "android.intent.action.MY_PACKAGE_REPLACED",
            ],
            [
                action.attrib[ANDROID + "name"]
                for action in receiver.findall("./intent-filter/action")
            ],
        )
        service = next(
            node
            for node in manifest.findall("./application/service")
            if node.attrib.get(ANDROID + "name") == ".DevicePortalService"
        )
        self.assertEqual("true", service.attrib.get(ANDROID + "enabled"))
        self.assertEqual("false", service.attrib.get(ANDROID + "exported"))

    def test_dependencies_manifest_and_build_configuration_are_frozen(self) -> None:
        expected = {
            SRC / "DevicePortalService.kt":
                "df38046e5fe4a851187f70ea09b30cc53e6cb8dfbf8b353ffe17ef30cb93fac9",
            MANIFEST:
                "652b6b7493038815829a2f18f7402b3f168cd3ef98f9b9603f194ceb8d90a22a",
            ROOT / "apps/SmartisaxShell/build.gradle.kts":
                "b3e4c2edd38ad923b3237fe13842a2fdd60b8f6165fd0f5e03712d36e8a28327",
        }
        self.assertEqual(
            {str(path.relative_to(ROOT)): digest for path, digest in expected.items()},
            {str(path.relative_to(ROOT)): sha256(path) for path in expected},
        )
        source = JAVA_OWNER.read_text("utf-8")
        self.assertIn("Intent.ACTION_BOOT_COMPLETED.equals(action)", source)
        self.assertIn("Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)", source)
        self.assertIn("DevicePortalService.isAutoStartEnabled(context)", source)
        self.assertIn("context.getApplicationContext()", source)
        self.assertIn("catch (RuntimeException ignored)", source)


if __name__ == "__main__":
    unittest.main()
