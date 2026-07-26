import os
import pathlib
import subprocess
import tempfile
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[1]
PREFLIGHT = ROOT / "tools/r2-live-flash-preflight.sh"
FLASH = ROOT / "tools/r2-live-flash-v0.kg2-native-dock-phase1.sh"
DEVICE_VERIFY = ROOT / "tools/r2-verify-v0.kg2-native-dock-phase1-device.sh"
VARIANT = "v0.kg2-native-dock-phase1"
SHADOW_FLASH = ROOT / "tools/r2-live-flash-v0.kg2-native-dock-phase1-shadow-repair.sh"
SHADOW_DEVICE_VERIFY = ROOT / "tools/r2-verify-v0.kg2-native-dock-phase1-shadow-repair-device.sh"
SHADOW_VARIANT = "v0.kg2-native-dock-phase1-shadow-repair"
CANONICAL_TOOL_ROOT = ROOT.parents[1]


class NativeDockFlashGateTest(unittest.TestCase):
    def test_shadow_repair_has_an_independent_preflight_and_exact_flash_gate(self):
        with tempfile.TemporaryDirectory() as temporary:
            fake_bin = pathlib.Path(temporary)
            for command in ("adb", "fastboot"):
                fake = fake_bin / command
                fake.write_text("#!/bin/sh\nprintf 'List of devices attached\\n'\n", encoding="utf-8")
                fake.chmod(0o755)
            shasum = fake_bin / "shasum"
            shasum.write_text(
                "#!/bin/sh\n"
                "for argument in \"$@\"; do input=\"$argument\"; done\n"
                "case \"$input\" in\n"
                "  *super-otatrust-v0.kg2-native-dock-phase1-shadow-repair.sparse.img) "
                "echo 'bb3ed90f97a9c9f3c6a13989f1fe084cf518108adf506bc19c5407c2e22eace4  ' \"$input\" ;;\n"
                "  *super-otatrust-v0.4-debloat-exact-current.sparse.img) "
                "echo '313ec839f962a6ed5fddadc8c2180f40912b86da4c40f27f90bcb75e2fd4bfc5  ' \"$input\" ;;\n"
                "  *) exec /usr/bin/shasum \"$@\" ;;\n"
                "esac\n",
                encoding="utf-8",
            )
            shasum.chmod(0o755)
            environment = os.environ.copy()
            environment["PATH"] = f"{fake_bin}:{environment['PATH']}"
            environment["TOOL_ROOT"] = str(CANONICAL_TOOL_ROOT)
            result = subprocess.run(
                [str(PREFLIGHT), SHADOW_VARIANT],
                cwd=ROOT,
                env=environment,
                text=True,
                capture_output=True,
                check=False,
            )

        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn(f"variant={SHADOW_VARIANT}", result.stdout)
        self.assertIn(f"确认刷入 {SHADOW_VARIANT} B 槽", result.stdout)
        self.assertIn("This script did not flash, reboot, erase misc, or change /data.", result.stdout)
        for tool in (SHADOW_FLASH, SHADOW_DEVICE_VERIFY):
            help_result = subprocess.run(
                [str(tool), "--help"], cwd=ROOT, text=True, capture_output=True, check=False
            )
            self.assertEqual(help_result.returncode, 0, help_result.stdout + help_result.stderr)
            self.assertIn(SHADOW_VARIANT, help_result.stdout)

        self.assertIn(
            f'--confirm "确认刷入 {SHADOW_VARIANT} B 槽"',
            subprocess.run(
                [str(SHADOW_FLASH), "--help"], cwd=ROOT, text=True, capture_output=True, check=False
            ).stdout,
        )
        self.assertIn(
            'EXPECTED_VERSION_CODE="71"', SHADOW_DEVICE_VERIFY.read_text(encoding="utf-8")
        )
        self.assertIn(
            'EXPECTED_VERSION_NAME="0.7.20"', SHADOW_DEVICE_VERIFY.read_text(encoding="utf-8")
        )
        self.assertIn(
            'PASS_READ_ONLY_V0KG2_NATIVE_DOCK_PHASE1_SHADOW_REPAIR',
            SHADOW_DEVICE_VERIFY.read_text(encoding="utf-8"),
        )

    def test_preflight_accepts_the_offline_candidate_without_a_device(self):
        with tempfile.TemporaryDirectory() as temporary:
            fake_bin = pathlib.Path(temporary)
            for command in ("adb", "fastboot"):
                fake = fake_bin / command
                fake.write_text("#!/bin/sh\nprintf 'List of devices attached\\n'\n", encoding="utf-8")
                fake.chmod(0o755)
            shasum = fake_bin / "shasum"
            shasum.write_text(
                "#!/bin/sh\n"
                "for argument in \"$@\"; do input=\"$argument\"; done\n"
                "case \"$input\" in\n"
                "  *super-otatrust-v0.kg2-native-dock-phase1.sparse.img) "
                "echo 'a11ceca7664860f5261fced38738d438862dc4ca50fe1116862bc361a7c80ce6  ' \"$input\" ;;\n"
                "  *super-otatrust-v0.4-debloat-exact-current.sparse.img) "
                "echo '313ec839f962a6ed5fddadc8c2180f40912b86da4c40f27f90bcb75e2fd4bfc5  ' \"$input\" ;;\n"
                "  *) exec /usr/bin/shasum \"$@\" ;;\n"
                "esac\n",
                encoding="utf-8",
            )
            shasum.chmod(0o755)

            environment = os.environ.copy()
            environment["PATH"] = f"{fake_bin}:{environment['PATH']}"
            environment["TOOL_ROOT"] = str(CANONICAL_TOOL_ROOT)
            result = subprocess.run(
                [str(PREFLIGHT), VARIANT],
                cwd=ROOT,
                env=environment,
                text=True,
                capture_output=True,
                check=False,
            )

        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn(f"variant={VARIANT}", result.stdout)
        self.assertIn(f"OK   {VARIANT} evidence", result.stdout)
        self.assertIn("This script did not flash, reboot, erase misc, or change /data.", result.stdout)
        self.assertIn(f"确认刷入 {VARIANT} B 槽", result.stdout)

    def test_post_flash_tools_expose_the_exact_variant_without_contacting_a_device(self):
        for tool in (FLASH, DEVICE_VERIFY):
            result = subprocess.run(
                [str(tool), "--help"],
                cwd=ROOT,
                text=True,
                capture_output=True,
                check=False,
            )
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn(VARIANT, result.stdout)

        self.assertIn(f"确认刷入 {VARIANT} B 槽", subprocess.run(
            [str(FLASH), "--help"],
            cwd=ROOT,
            text=True,
            capture_output=True,
            check=False,
        ).stdout)
        self.assertIn("--read-only", subprocess.run(
            [str(DEVICE_VERIFY), "--help"],
            cwd=ROOT,
            text=True,
            capture_output=True,
            check=False,
        ).stdout)

    def test_device_verifier_rejects_a_locked_device_before_apk_read(self):
        with tempfile.TemporaryDirectory() as temporary:
            fake_bin = pathlib.Path(temporary)
            adb = fake_bin / "adb"
            adb.write_text(
                "#!/bin/sh\n"
                "case \"$*\" in\n"
                "  *wait-for-device*) exit 0 ;;\n"
                "  *'getprop sys.boot_completed'*) echo 1 ;;\n"
                "  *'getprop ro.boot.slot_suffix'*) echo _b ;;\n"
                "  *'getprop init.svc.bootanim'*) echo stopped ;;\n"
                "  *'cmd package resolve-activity'*) echo com.smartisax.browser/.ShellActivity ;;\n"
                "  *'dumpsys window'*) printf 'mCurrentFocus=Window{ com.smartisax.browser/.ShellActivity}\\nisKeyguardShowing=true\\n' ;;\n"
                "  *) exit 0 ;;\n"
                "esac\n",
                encoding="utf-8",
            )
            adb.chmod(0o755)
            root_helper = fake_bin / "root-helper"
            root_helper.write_text("#!/bin/sh\nprintf 'uid=0(root) gid=0(root)\\nEnforcing\\n'\n", encoding="utf-8")
            root_helper.chmod(0o755)
            for command in ("aapt2", "apksigner", "java"):
                fake = fake_bin / command
                fake.write_text("#!/bin/sh\nexit 0\n", encoding="utf-8")
                fake.chmod(0o755)

            environment = os.environ.copy()
            environment["PATH"] = f"{fake_bin}:{environment['PATH']}"
            environment["ROOT_HELPER"] = str(root_helper)
            environment["AAPT2"] = str(fake_bin / "aapt2")
            environment["APKSIGNER"] = str(fake_bin / "apksigner")
            environment["JAVA"] = str(fake_bin / "java")
            result = subprocess.run(
                [str(DEVICE_VERIFY), "--read-only"],
                cwd=ROOT,
                env=environment,
                text=True,
                capture_output=True,
                check=False,
            )

        self.assertNotEqual(result.returncode, 0)
        self.assertIn("keyguard is showing", result.stdout + result.stderr)

    def test_device_verifier_rejects_a_non_shell_current_focus_even_if_focused_app_is_shell(self):
        with tempfile.TemporaryDirectory() as temporary:
            fake_bin = pathlib.Path(temporary)
            adb = fake_bin / "adb"
            adb.write_text(
                "#!/bin/sh\n"
                "case \"$*\" in\n"
                "  *wait-for-device*) exit 0 ;;\n"
                "  *'getprop sys.boot_completed'*) echo 1 ;;\n"
                "  *'getprop ro.boot.slot_suffix'*) echo _b ;;\n"
                "  *'getprop init.svc.bootanim'*) echo stopped ;;\n"
                "  *'cmd package resolve-activity'*) echo com.smartisax.browser/.ShellActivity ;;\n"
                "  *'dumpsys window'*) printf 'mCurrentFocus=Window{ com.android.systemui/.SystemUIService}\\nmFocusedApp=AppWindowToken{ com.smartisax.browser/.ShellActivity}\\nisKeyguardShowing=false\\n' ;;\n"
                "  *) exit 0 ;;\n"
                "esac\n",
                encoding="utf-8",
            )
            adb.chmod(0o755)
            root_helper = fake_bin / "root-helper"
            root_helper.write_text("#!/bin/sh\nprintf 'uid=0(root) gid=0(root)\\nEnforcing\\n'\n", encoding="utf-8")
            root_helper.chmod(0o755)
            for command in ("aapt2", "apksigner", "java"):
                fake = fake_bin / command
                fake.write_text("#!/bin/sh\nexit 0\n", encoding="utf-8")
                fake.chmod(0o755)

            environment = os.environ.copy()
            environment["PATH"] = f"{fake_bin}:{environment['PATH']}"
            environment["ROOT_HELPER"] = str(root_helper)
            environment["AAPT2"] = str(fake_bin / "aapt2")
            environment["APKSIGNER"] = str(fake_bin / "apksigner")
            environment["JAVA"] = str(fake_bin / "java")
            result = subprocess.run(
                [str(DEVICE_VERIFY), "--read-only"],
                cwd=ROOT,
                env=environment,
                text=True,
                capture_output=True,
                check=False,
            )

        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Smartisax ShellActivity is not the current foreground", result.stdout + result.stderr)

    def test_device_verifier_rejects_a_data_shadow_package_with_stale_system_fields(self):
        with tempfile.TemporaryDirectory() as temporary:
            fake_bin = pathlib.Path(temporary)
            adb = fake_bin / "adb"
            adb.write_text(
                "#!/bin/sh\n"
                "case \"$*\" in\n"
                "  *wait-for-device*) exit 0 ;;\n"
                "  *'getprop sys.boot_completed'*) echo 1 ;;\n"
                "  *'getprop ro.boot.slot_suffix'*) echo _b ;;\n"
                "  *'getprop init.svc.bootanim'*) echo stopped ;;\n"
                "  *'cmd package resolve-activity'*) echo com.smartisax.browser/.ShellActivity ;;\n"
                "  *'dumpsys window'*) printf 'mCurrentFocus=Window{31bfcf7 u0 com.smartisax.browser/com.smartisax.browser.ShellActivity}\\nisKeyguardShowing=false\\n' ;;\n"
                "  *'pm path com.smartisax.browser'*) echo package:/data/app/com.smartisax.browser/base.apk ;;\n"
                "  *'dumpsys package com.smartisax.browser'*) printf 'versionCode=70 minSdk=30\\nversionName=0.7.19\\ncodePath=/data/app/com.smartisax.browser\\nresourcePath=/system/priv-app/SmartisaxShell\\n' ;;\n"
                "  *) exit 0 ;;\n"
                "esac\n",
                encoding="utf-8",
            )
            adb.chmod(0o755)
            root_helper = fake_bin / "root-helper"
            root_helper.write_text("#!/bin/sh\nprintf 'uid=0(root) gid=0(root)\\nEnforcing\\n'\n", encoding="utf-8")
            root_helper.chmod(0o755)
            for command in ("aapt2", "apksigner", "java"):
                fake = fake_bin / command
                fake.write_text("#!/bin/sh\nexit 0\n", encoding="utf-8")
                fake.chmod(0o755)

            environment = os.environ.copy()
            environment["PATH"] = f"{fake_bin}:{environment['PATH']}"
            environment["ROOT_HELPER"] = str(root_helper)
            environment["AAPT2"] = str(fake_bin / "aapt2")
            environment["APKSIGNER"] = str(fake_bin / "apksigner")
            environment["JAVA"] = str(fake_bin / "java")
            result = subprocess.run(
                [str(DEVICE_VERIFY), "--read-only"],
                cwd=ROOT,
                env=environment,
                text=True,
                capture_output=True,
                check=False,
            )

        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Smartisax active base APK is not the expected system APK", result.stdout + result.stderr)

    def test_confirmed_wrapper_resolves_the_canonical_rollback_before_any_reboot(self):
        with tempfile.TemporaryDirectory() as temporary:
            fake_bin = pathlib.Path(temporary)
            adb = fake_bin / "adb"
            adb.write_text(
                "#!/bin/sh\n"
                "case \"$*\" in\n"
                "  *devices*) printf 'List of devices attached\\n' ;;\n"
                "  *'reboot bootloader'*) echo 'fake reboot blocked' >&2; exit 73 ;;\n"
                "  *) exit 74 ;;\n"
                "esac\n",
                encoding="utf-8",
            )
            adb.chmod(0o755)
            fastboot = fake_bin / "fastboot"
            fastboot.write_text("#!/bin/sh\nprintf 'List of devices attached\\n'\n", encoding="utf-8")
            fastboot.chmod(0o755)
            shasum = fake_bin / "shasum"
            shasum.write_text(
                "#!/bin/sh\n"
                "for argument in \"$@\"; do input=\"$argument\"; done\n"
                "case \"$input\" in\n"
                "  *super-otatrust-v0.kg2-native-dock-phase1.sparse.img) "
                "echo 'a11ceca7664860f5261fced38738d438862dc4ca50fe1116862bc361a7c80ce6  ' \"$input\" ;;\n"
                "  *super-otatrust-v0.4-debloat-exact-current.sparse.img) "
                "echo '313ec839f962a6ed5fddadc8c2180f40912b86da4c40f27f90bcb75e2fd4bfc5  ' \"$input\" ;;\n"
                "  *) exit 75 ;;\n"
                "esac\n",
                encoding="utf-8",
            )
            shasum.chmod(0o755)

            environment = os.environ.copy()
            environment["PATH"] = f"{fake_bin}:{environment['PATH']}"
            environment.pop("TOOL_ROOT", None)
            result = subprocess.run(
                [str(FLASH), "--confirm", f"确认刷入 {VARIANT} B 槽"],
                cwd=ROOT,
                env=environment,
                text=True,
                capture_output=True,
                check=False,
            )

        self.assertNotEqual(result.returncode, 0)
        self.assertIn("OK   rollback sparse", result.stdout)
        self.assertIn("fake reboot blocked", result.stdout + result.stderr)

    def test_preflight_refuses_an_invalid_candidate_digest_before_device_checks(self):
        with tempfile.TemporaryDirectory() as temporary:
            fake_bin = pathlib.Path(temporary)
            for command in ("adb", "fastboot"):
                fake = fake_bin / command
                fake.write_text("#!/bin/sh\necho device-command-should-not-run >&2\nexit 91\n", encoding="utf-8")
                fake.chmod(0o755)
            shasum = fake_bin / "shasum"
            shasum.write_text(
                "#!/bin/sh\n"
                "for argument in \"$@\"; do input=\"$argument\"; done\n"
                "echo '0000000000000000000000000000000000000000000000000000000000000000  ' \"$input\"\n",
                encoding="utf-8",
            )
            shasum.chmod(0o755)

            environment = os.environ.copy()
            environment["PATH"] = f"{fake_bin}:{environment['PATH']}"
            environment["TOOL_ROOT"] = str(CANONICAL_TOOL_ROOT)
            result = subprocess.run(
                [str(PREFLIGHT), VARIANT],
                cwd=ROOT,
                env=environment,
                text=True,
                capture_output=True,
                check=False,
            )

        self.assertNotEqual(result.returncode, 0)
        self.assertIn("candidate sparse hash mismatch", result.stdout + result.stderr)
        self.assertNotIn("device-command-should-not-run", result.stdout + result.stderr)

    def test_flash_wrapper_refuses_an_inexact_confirmation_without_transport_access(self):
        with tempfile.TemporaryDirectory() as temporary:
            fake_bin = pathlib.Path(temporary)
            for command in ("adb", "fastboot"):
                fake = fake_bin / command
                fake.write_text("#!/bin/sh\necho transport-should-not-run >&2\nexit 92\n", encoding="utf-8")
                fake.chmod(0o755)
            environment = os.environ.copy()
            environment["PATH"] = f"{fake_bin}:{environment['PATH']}"
            result = subprocess.run(
                [str(FLASH), "--confirm", "确认刷入另一个变体 B 槽"],
                cwd=ROOT,
                env=environment,
                text=True,
                capture_output=True,
                check=False,
            )

        self.assertNotEqual(result.returncode, 0)
        self.assertIn("missing exact confirmation phrase", result.stdout + result.stderr)
        self.assertNotIn("transport-should-not-run", result.stdout + result.stderr)


if __name__ == "__main__":
    unittest.main()
