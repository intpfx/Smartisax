import importlib.util
import pathlib
import re
import tempfile
import unittest
import zipfile


ROOT = pathlib.Path(__file__).resolve().parents[1]
APK = ROOT / "hard-rom/build/apk/SmartisaxShell.apk"
MANIFEST = ROOT / "hard-rom/build/apk/SmartisaxShell.SHA256SUMS.txt"
GENERATOR = ROOT / "tools/r2-generate-smartisax-build-manifest.py"
SHA256 = re.compile(r"\A[0-9a-f]{64}\Z")
REQUIRED_REPO_PATHS = {
    "apps/SmartisaxShell/AndroidManifest.xml",
    "apps/SmartisaxShell/assets-src/shell.ts",
    "apps/SmartisaxShell/build.gradle.kts",
    "apps/SmartisaxShell/gradle.lockfile",
    "apps/SmartisaxShell/lint-baseline.xml",
    "apps/SmartisaxShell/proguard-rules.pro",
    "apps/SmartisaxShell/src/gradle/AndroidManifest.xml",
    "build.gradle.kts",
    "gradle.properties",
    "gradle/libs.versions.toml",
    "gradle/verification-metadata.xml",
    "gradle/wrapper/gradle-wrapper.jar",
    "gradle/wrapper/gradle-wrapper.properties",
    "gradlew",
    "gradlew.bat",
    "settings.gradle.kts",
    "third_party/webrtc-sdk/android/125.6422.07/webrtc-sdk-android-125.6422.07.aar",
    "tools/r2-build-smartisax-shell-gradle.sh",
    "tools/r2-generate-smartisax-build-manifest.py",
    "tools/r2-verify-smartisax-apk.py",
}
REQUIRED_TOOLS = {"aapt2", "apksigner", "bun", "jdk-java", "zipalign"}


def load_generator():
    spec = importlib.util.spec_from_file_location("smartisax_build_manifest", GENERATOR)
    module = importlib.util.module_from_spec(spec)
    assert spec.loader is not None
    spec.loader.exec_module(module)
    return module


def read_key_values(path: pathlib.Path) -> dict[str, str]:
    values = {}
    for line in path.read_text("utf-8").splitlines():
        if not line or "=" not in line:
            continue
        key, value = line.split("=", 1)
        if key in values:
            raise AssertionError(f"duplicate manifest key: {key}")
        values[key] = value
    return values


class SmartisaxCanonicalBuildManifestContractTest(unittest.TestCase):
    def test_manifest_uses_only_stable_non_sensitive_keys(self):
        text = MANIFEST.read_text("utf-8")
        self.assertNotIn(str(ROOT), text)
        self.assertNotRegex(text.lower(), r"(?:password|storepass|keypass|private[_-]?key)")
        for line in text.splitlines():
            self.assertRegex(line, r"\A[A-Za-z0-9][A-Za-z0-9._/-]*=[^\r\n]+\Z")

    def test_manifest_covers_apk_signer_and_every_required_zip_entry(self):
        values = read_key_values(MANIFEST)
        required = {"sha256.apk", "sha256.signer-certificate"}
        with zipfile.ZipFile(APK) as archive:
            required.update(
                "sha256.zip/" + name
                for name in archive.namelist()
                if re.fullmatch(r"classes(?:\d+)?\.dex", name)
                or name.startswith("assets/shell/") and not name.endswith("/")
            )
        self.assertEqual(sorted(required - values.keys()), [])

    def test_manifest_covers_reproducible_repo_inputs_and_tools(self):
        values = read_key_values(MANIFEST)
        required = {"sha256.repo/" + path for path in REQUIRED_REPO_PATHS}
        required.update("sha256.tool/" + tool for tool in REQUIRED_TOOLS)
        self.assertEqual(sorted(required - values.keys()), [])

    def test_manifest_records_explicit_toolchain_versions_and_valid_hashes(self):
        values = read_key_values(MANIFEST)
        for key in ("version.gradle", "version.agp", "version.kotlin", "version.jdk"):
            with self.subTest(key=key):
                self.assertRegex(values.get(key, ""), r"\A[0-9]+(?:\.[0-9]+)+(?:[+._-][0-9A-Za-z.-]+)?\Z")
        hashes = {key: value for key, value in values.items() if key.startswith("sha256.")}
        self.assertTrue(hashes)
        for key, value in hashes.items():
            with self.subTest(key=key):
                self.assertRegex(value, SHA256)


class SmartisaxBuildManifestGeneratorTest(unittest.TestCase):
    def test_fails_closed_on_missing_required_repo_input(self):
        module = load_generator()
        with self.assertRaisesRegex(ValueError, "missing required repo input"):
            module.hash_repo_inputs(ROOT, ("does/not/exist",))

    def test_fails_closed_when_apk_lacks_dex_or_shell_assets(self):
        module = load_generator()
        with tempfile.TemporaryDirectory() as directory:
            apk = pathlib.Path(directory) / "incomplete.apk"
            with zipfile.ZipFile(apk, "w") as archive:
                archive.writestr("AndroidManifest.xml", b"manifest")
            with self.assertRaisesRegex(ValueError, r"classes\*\.dex"):
                module.hash_apk_entries(apk)

            with zipfile.ZipFile(apk, "a") as archive:
                archive.writestr("classes.dex", b"dex")
            with self.assertRaisesRegex(ValueError, "assets/shell"):
                module.hash_apk_entries(apk)

    def test_signer_digest_parser_requires_one_valid_sha256(self):
        module = load_generator()
        valid = "Signer #1 certificate SHA-256 digest: " + "ab" * 32
        self.assertEqual(module.parse_signer_certificate_sha256(valid), "ab" * 32)
        for output in ("", "Signer #1 certificate SHA-256 digest: xyz", valid + "\n" + valid):
            with self.subTest(output=output):
                with self.assertRaisesRegex(ValueError, "signer certificate SHA-256"):
                    module.parse_signer_certificate_sha256(output)


if __name__ == "__main__":
    unittest.main()
