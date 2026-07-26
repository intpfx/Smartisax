import importlib.util
import pathlib
import struct
import tempfile
import unittest
from unittest import mock
import zipfile


ROOT = pathlib.Path(__file__).resolve().parents[1]
SCRIPT = ROOT / "tools/r2-verify-smartisax-apk.py"


def load_module():
    spec = importlib.util.spec_from_file_location("smartisax_apk_verify", SCRIPT)
    module = importlib.util.module_from_spec(spec)
    assert spec.loader is not None
    spec.loader.exec_module(module)
    return module


class SmartisaxApkVerifierTest(unittest.TestCase):
    @staticmethod
    def badging(min_sdk_line: str, version_code: int = 70, version_name: str = "0.7.19") -> str:
        return "\n".join(
            (
                f"package: name='com.smartisax.browser' versionCode='{version_code}' versionName='{version_name}'",
                min_sdk_line,
                "targetSdkVersion:'30'",
                "launchable-activity: name='com.smartisax.browser.ShellActivity'",
            )
        )

    def test_rejects_compressed_resources_arsc(self):
        module = load_module()
        with tempfile.TemporaryDirectory() as directory:
            apk = pathlib.Path(directory) / "bad.apk"
            with zipfile.ZipFile(apk, "w") as archive:
                archive.writestr("resources.arsc", b"arsc", zipfile.ZIP_DEFLATED)
                archive.writestr("classes.dex", b"dex")
                archive.writestr("assets/shell/index.html", b"html")
                archive.writestr("assets/shell/shell.js", b"js")
                archive.writestr(
                    "lib/arm64-v8a/libjingle_peerconnection_so.so", b"so"
                )
                archive.writestr(
                    "lib/armeabi-v7a/libjingle_peerconnection_so.so", b"so"
                )
            with self.assertRaisesRegex(ValueError, "resources.arsc must be STORED"):
                module.verify_zip_contract(apk)

    def test_requires_both_webrtc_abis(self):
        module = load_module()
        with tempfile.TemporaryDirectory() as directory:
            apk = pathlib.Path(directory) / "missing.apk"
            with zipfile.ZipFile(apk, "w") as archive:
                archive.writestr("resources.arsc", b"arsc", zipfile.ZIP_STORED)
                archive.writestr("classes.dex", b"dex")
                archive.writestr("assets/shell/index.html", b"html")
                archive.writestr("assets/shell/shell.js", b"js")
                archive.writestr(
                    "lib/arm64-v8a/libjingle_peerconnection_so.so", b"so"
                )
            with self.assertRaisesRegex(ValueError, "armeabi-v7a"):
                module.verify_zip_contract(apk)

    def test_rejects_local_header_compression_mismatch(self):
        module = load_module()
        with tempfile.TemporaryDirectory() as directory:
            apk = pathlib.Path(directory) / "local-method-mismatch.apk"
            with zipfile.ZipFile(apk, "w") as archive:
                archive.writestr("resources.arsc", b"arsc", zipfile.ZIP_STORED)
                archive.writestr("classes.dex", b"dex")
                archive.writestr("assets/shell/index.html", b"html")
                archive.writestr("assets/shell/shell.js", b"js")
                archive.writestr(
                    "lib/arm64-v8a/libjingle_peerconnection_so.so", b"so"
                )
                archive.writestr(
                    "lib/armeabi-v7a/libjingle_peerconnection_so.so", b"so"
                )
            with zipfile.ZipFile(apk) as archive:
                arsc = archive.getinfo("resources.arsc")
                self.assertEqual(arsc.compress_type, zipfile.ZIP_STORED)
                with apk.open("rb") as stream:
                    self.assertEqual(module.data_offset(stream, arsc) % 4, 0)
            with apk.open("r+b") as stream:
                stream.seek(arsc.header_offset + 8)
                stream.write(struct.pack("<H", zipfile.ZIP_DEFLATED))

            with self.assertRaisesRegex(ValueError, "local header.*STORED"):
                module.verify_zip_contract(apk)

    def test_accepts_exact_min_sdk_badging(self):
        module = load_module()
        with (
            mock.patch.object(module, "verify_zip_contract", return_value={}),
            mock.patch.object(
                module.subprocess,
                "check_output",
                return_value=self.badging("minSdkVersion:'30'"),
            ),
        ):
            result = module.verify_apk(pathlib.Path("shell.apk"), pathlib.Path("aapt2"))
        self.assertEqual(result["package"], "com.smartisax.browser")

    def test_accepts_an_explicit_shadow_repair_version_contract(self):
        module = load_module()
        with (
            mock.patch.object(module, "verify_zip_contract", return_value={}),
            mock.patch.object(module.subprocess, "check_output", return_value=self.badging("minSdkVersion:'30'", 71, "0.7.20")),
        ):
            result = module.verify_apk(pathlib.Path("shell.apk"), pathlib.Path("aapt2"), 71, "0.7.20")
        self.assertEqual(result["version_code"], 71)

    def test_rejects_incorrect_or_missing_min_sdk_badging(self):
        module = load_module()
        for min_sdk_line in ("sdkVersion:'30'", "minSdkVersion:'29'", ""):
            with self.subTest(min_sdk_line=min_sdk_line):
                with (
                    mock.patch.object(module, "verify_zip_contract", return_value={}),
                    mock.patch.object(
                        module.subprocess,
                        "check_output",
                        return_value=self.badging(min_sdk_line),
                    ),
                ):
                    with self.assertRaisesRegex(ValueError, "minSdkVersion"):
                        module.verify_apk(
                            pathlib.Path("shell.apk"), pathlib.Path("aapt2")
                        )
