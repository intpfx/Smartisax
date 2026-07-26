import pathlib
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[1]
BUILD_SCRIPT = ROOT / "tools/r2-hardrom-build-v0.kg2-native-dock-phase1.sh"
VERIFY_SCRIPT = ROOT / "tools/r2-verify-v0.kg2-native-dock-phase1.sh"
SHADOW_BUILD_SCRIPT = ROOT / "tools/r2-hardrom-build-v0.kg2-native-dock-phase1-shadow-repair.sh"
SHADOW_VERIFY_SCRIPT = ROOT / "tools/r2-verify-v0.kg2-native-dock-phase1-shadow-repair.sh"
GRADLE_PROPERTIES = ROOT / "gradle.properties"
GRADLE_BUILD_SCRIPT = ROOT / "tools/r2-build-smartisax-shell-gradle.sh"
SMARTISAX_BUILD = ROOT / "apps/SmartisaxShell/build.gradle.kts"
SMARTISAX_MANIFEST = ROOT / "apps/SmartisaxShell/AndroidManifest.xml"
SMARTISAX_SHELL_SOURCE = ROOT / "apps/SmartisaxShell/assets-src/shell.ts"


class NativeDockRomCandidateContractTest(unittest.TestCase):
    def test_release_apk_excludes_non_deterministic_sdk_dependency_metadata(self):
        properties = GRADLE_PROPERTIES.read_text("utf-8")

        self.assertIn("android.includeDependencyInfoInApks=false", properties)

    def test_release_builder_requires_the_reviewed_keystore(self):
        build = GRADLE_BUILD_SCRIPT.read_text("utf-8")

        self.assertIn('[ -f "$KEYSTORE" ] || { echo "error: missing release keystore: ${KEYSTORE}" >&2; exit 1; }', build)
        self.assertNotIn("-genkeypair", build)

    def test_v74_system_version_strictly_exceeds_the_live_v73_package(self):
        self.assertIn("versionCode = 74", SMARTISAX_BUILD.read_text("utf-8"))
        self.assertIn('versionName = "0.7.23"', SMARTISAX_BUILD.read_text("utf-8"))
        self.assertIn('android:versionCode="74"', SMARTISAX_MANIFEST.read_text("utf-8"))
        self.assertIn('android:versionName="0.7.23"', SMARTISAX_MANIFEST.read_text("utf-8"))
        self.assertNotIn("settings.readout.version", SMARTISAX_SHELL_SOURCE.read_text("utf-8"))

    def test_shadow_repair_has_a_distinct_image_identity_and_strict_apk_contract(self):
        build = SHADOW_BUILD_SCRIPT.read_text("utf-8")
        verify = SHADOW_VERIFY_SCRIPT.read_text("utf-8")

        self.assertIn('VARIANT="v0.kg2-native-dock-phase1-shadow-repair"', build)
        self.assertIn('RESULT_NAME="PASS_BUILD_V0KG2_NATIVE_DOCK_PHASE1_SHADOW_REPAIR"', build)
        self.assertIn('EXPECTED_SMARTISAX_APK_SHA256="c1b7b9d6171038c4e2a0a0a398f2e18b9ded4973c737fa9a57de68da9ed4f7b1"', build)
        self.assertIn('SMARTISAX_VERSION_CODE="71"', build)
        self.assertIn('SMARTISAX_VERSION_NAME="0.7.20"', build)
        self.assertIn('VARIANT="v0.kg2-native-dock-phase1-shadow-repair"', verify)
        self.assertIn('RESULT_NAME="PASS_OFFLINE_IMAGE_V0KG2_NATIVE_DOCK_PHASE1_SHADOW_REPAIR"', verify)
        self.assertIn('EXPECTED_SMARTISAX_APK_SHA256="c1b7b9d6171038c4e2a0a0a398f2e18b9ded4973c737fa9a57de68da9ed4f7b1"', verify)
        self.assertIn('SMARTISAX_VERSION_CODE="71"', verify)
        self.assertIn('SMARTISAX_VERSION_NAME="0.7.20"', verify)

    def test_candidate_preserves_the_accepted_kg2_baseline_and_expands_capacity_safely(self):
        build = BUILD_SCRIPT.read_text("utf-8")

        self.assertIn('VARIANT="${VARIANT:-v0.kg2-native-dock-phase1}"', build)
        self.assertIn('SOURCE_VARIANT="v0.kg2-torch-observer-null-guard"', build)
        self.assertIn('SOURCE_SYSTEM_B_SHA256="0efd2006a2569e1ddc4350aa18de162dfdb37d56ba3353557a5edb8b6771fffa"', build)
        self.assertIn('SOURCE_SPARSE_SHA256="160ce0055b33517db545e0c653d456b313f92c4449d0d22d9df56ccb50806362"', build)
        self.assertIn('SYSTEM_B_GROWTH_BYTES="${SYSTEM_B_GROWTH_BYTES:-67108864}"', build)
        self.assertIn('PACKAGE_DIR_MTIME_HEX="0x6a64dd80"', build)
        self.assertIn('add_hashtree_footer', build)
        self.assertIn('--fec_num_roots 2', build)
        self.assertIn('ln ${SMARTISAX_APK_PATH} ${HELD_STOCK_PATH}', build)
        self.assertIn('unlink ${SMARTISAX_APK_PATH}', build)
        self.assertIn('system_b=8306688:6217336', build)
        self.assertIn('lpmake', build.lower())
        self.assertIn('REQUIRED_FREE_BYTES=$((MIN_FREE_BYTES + 22 * 1024 * 1024 * 1024))', build)
        self.assertIn('raw_super_sha256=${raw_super_hash}', build)
        self.assertIn('dd if="$RAW_SUPER" bs=512', build)
        self.assertIn('r2-build-smartisax-shell-gradle.sh', build)
        self.assertIn('EXPECTED_SMARTISAX_APK_SHA256="${EXPECTED_SMARTISAX_APK_SHA256:-2530b995fc2d0d17ea55a92e0d9bb71b4d9ea3ef1c06208aec19acb402c2f137}"', build)
        self.assertIn('EXPECTED_SMARTISAX_SIGNER_SHA256="78d0cf96562b267e3498594278a9db14bdaa6d8e0b381a996f3b5729008af060"', build)
        self.assertIn('verify --verbose --print-certs', build)
        self.assertIn('Verified using v3 scheme (APK Signature Scheme v3): true', build)
        self.assertIn('Number of signers: 1', build)
        self.assertIn('verify_raw_retained_partition_hashes', build)
        self.assertIn('source_partition_hashes.tsv', build)
        self.assertIn('raw_retained_partition_hashes.tsv', build)
        self.assertIn('product_b', build)
        self.assertIn('source_${name}_sha256', build)
        self.assertIn('raw_${name}_slice_sha256', build)
        self.assertIn('set_inode_field ${SMARTISAX_APK_PATH} ctime ${PACKAGE_DIR_MTIME_HEX}', build)
        self.assertIn('set_inode_field ${SMARTISAX_APK_PATH} atime ${PACKAGE_DIR_MTIME_HEX}', build)
        self.assertIn('set_inode_field ${SMARTISAX_APK_PATH} mtime ${PACKAGE_DIR_MTIME_HEX}', build)
        self.assertIn('set_inode_field ${SMARTISAX_APK_PATH} crtime ${PACKAGE_DIR_MTIME_HEX}', build)
        self.assertIn('set_inode_field ${HELD_STOCK_PATH} ctime ${PACKAGE_DIR_MTIME_HEX}', build)
        self.assertIn('set_inode_field ${HELD_STOCK_PATH} atime ${PACKAGE_DIR_MTIME_HEX}', build)
        self.assertIn('set_inode_field ${HELD_STOCK_PATH} mtime ${PACKAGE_DIR_MTIME_HEX}', build)
        self.assertIn('set_inode_field ${HELD_STOCK_PATH} crtime ${PACKAGE_DIR_MTIME_HEX}', build)
        self.assertIn('verify_inode_times "$image" "$HELD_STOCK_PATH"', build)
        self.assertIn('verify_inode_times "$image" "$PACKAGE_DIR"', build)
        self.assertIn('verify_smartisax_inode_times', build)
        self.assertNotIn('adb -s ', build)
        self.assertNotIn('fastboot -s ', build)

    def test_offline_verifier_locks_the_new_apk_and_retained_kg2_payloads(self):
        verify = VERIFY_SCRIPT.read_text("utf-8")

        self.assertIn('PASS_OFFLINE_IMAGE_V0KG2_NATIVE_DOCK_PHASE1', verify)
        self.assertIn('tools/r2-verify-smartisax-apk.py', verify)
        self.assertIn('tools/r2-agent0-offline-tests.py', verify)
        self.assertIn('tests.test_r2_smartisax_native_dock_agent', verify)
        self.assertIn('KeyguardSmartisan.apk', verify)
        self.assertIn('Sidebar.apk', verify)
        self.assertIn('services.jar', verify)
        self.assertIn('raw_system_b_slice_sha256', verify)
        self.assertIn('raw_super_sha256', verify)
        self.assertIn('dd if="$RAW_VERIFY_SUPER" bs=512', verify)
        self.assertIn('EXPECTED_SMARTISAX_APK_SHA256="${EXPECTED_SMARTISAX_APK_SHA256:-2530b995fc2d0d17ea55a92e0d9bb71b4d9ea3ef1c06208aec19acb402c2f137}"', verify)
        self.assertIn('EXPECTED_SMARTISAX_SIGNER_SHA256="78d0cf96562b267e3498594278a9db14bdaa6d8e0b381a996f3b5729008af060"', verify)
        self.assertIn('verify --verbose --print-certs', verify)
        self.assertIn('Verified using v3 scheme (APK Signature Scheme v3): true', verify)
        self.assertIn('Number of signers: 1', verify)
        self.assertIn('verify_raw_retained_partition_hashes', verify)
        self.assertIn('product_b', verify)
        self.assertIn('source_${name}_sha256', verify)
        self.assertIn('raw_${name}_slice_sha256', verify)
        self.assertIn('SOURCE_RAW_VERIFY', verify)
        self.assertIn('source-retained-lpdump-slot1.txt', verify)
        self.assertIn('source_raw_retained_partition_hashes.tsv', verify)
        self.assertIn('frozen kg2 source retained partition mismatch', verify)
        self.assertIn('debugfs_time_hex', verify)
        self.assertIn('verify_inode_times "$SYSTEM_B_IMG" "$SMARTISAX_APK_PATH" "Smartisax public APK"', verify)
        self.assertIn('verify_inode_times "$SYSTEM_B_IMG" "$HELD_STOCK_PATH" "Smartisax held stock APK"', verify)
        self.assertIn('verify_inode_times "$SYSTEM_B_IMG" "$PACKAGE_DIR" "Smartisax package directory"', verify)
        self.assertNotIn('adb -s ', verify)
        self.assertNotIn('fastboot -s ', verify)


if __name__ == "__main__":
    unittest.main()
