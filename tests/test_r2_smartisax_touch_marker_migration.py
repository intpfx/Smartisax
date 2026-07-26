#!/usr/bin/env python3
import hashlib
import pathlib
import re
import subprocess
import unittest
import xml.etree.ElementTree as ET


ROOT = pathlib.Path(__file__).resolve().parents[1]
SRC = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
TARGET_JAVA = SRC / "SmartisaxTouchMarker.java"
TARGET_KOTLIN = SRC / "SmartisaxTouchMarker.kt"
COMPAT = (
    ROOT
    / "apps/SmartisaxShell/test/com/smartisax/browser/"
    / "SmartisaxTouchMarkerCompatibilityTest.java"
)
BASELINE = ROOT / "apps/SmartisaxShell/lint-baseline.xml"
FROZEN = {
    SRC / "DevicePortalService.kt":
        "df38046e5fe4a851187f70ea09b30cc53e6cb8dfbf8b353ffe17ef30cb93fac9",
    SRC / "SmartisaxInputController.kt":
        "d049144c0ef78577d788d1927788972f5f4cb0ccd03e6b96473b0bbbc74d6b49",
    SRC / "SmartisaxWebRtcRuntime.kt":
        "ec5c994fd6077ba40df00ebb7fc7bdc249f729c9bef727a9244eca0722549d92",
    SRC / "SmartisaxAgentProvider.kt":
        "972f07ec4007d06bf789f2eb8927002945a5b77989d5469c9ea9e81135b5a79d",
    ROOT / "tools/r2-portal6a-marker-draw-sync-smoke.sh":
        "529db3525ff288cc8434b3a5b5556255de3c11b393afe433290c502b403b960c",
    ROOT / "tools/r2-portal6b-draw-urgent-boost-smoke.sh":
        "0a6546fd21dbee22ce86283361f64c0990bf859b54f9d975332ee823f55d5d09",
    ROOT / "tools/r2-portal5t-marker-burst-presentation-smoke.sh":
        "b4abc433fdfefd9bfacf61aba7aeb79d2e991011f62906573568bcaf27de14b0",
    ROOT / "tools/r2-portal5j2-projection-texture-smoke.sh":
        "ce105d330623a12af0b3314926b9682e94f25329b69f00778249c2035e906482",
}
CHARACTERIZATION = [
    "outerAndNestedJavaAbiStayCompatible",
    "attachNullAndDensityClampedGeometryStayExact",
    "flashUpdatesStateBeforeQueuedViewDispatchAndIgnoresSeq",
    "statusJsonHasExactTwentyTwoKeysAndNestedOrder",
    "visibilityDeadlineIsInclusive",
    "reflashCancelsPriorHideAndKeepsLatestTwelveHundredMs",
    "detachClearsWeakOwnershipHideAndDrawListener",
    "updateRegionClampsCoordinatesAndUsesRootBounds",
    "colorJsonUsesUppercaseArgbUsLocaleAndExactChannels",
    "drawTelemetryClampsLatencyAndNonnegativeBurstFrames",
    "canvasDrawKeepsFillRingAndTwoCenterCircles",
    "drawListenerIsOneShotAndGenerationGuarded",
]
PRIVATE_SEAMS = [
    "privateMainDispatcherDefersThenAppliesShowState",
    "privateHideDispatcherCancelsThenSchedulesExactDeadline",
    "privateDrawDispatcherOrdersTelemetryUrgentBurstAndGuardsGeneration",
]
STATUS_KEYS = [
    "mode",
    "supported",
    "generation",
    "visible",
    "shownElapsedMs",
    "visibleUntilElapsedMs",
    "type",
    "drawSync",
    "drawUrgentBoost",
    "presentationTailCadence",
    "visibleMs",
    "lastDrawGeneration",
    "lastDrawnElapsedMs",
    "lastDrawLatencyMs",
    "drawBoostRequests",
    "drawBoostBurstFrames",
    "inputX",
    "inputY",
    "displayWidth",
    "displayHeight",
    "region",
    "color",
]
EXPECT_KOTLIN = True


def sha256(path: pathlib.Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def normalized(text: str) -> str:
    return re.sub(r"\s+", " ", text)


def java_test_methods(text: str) -> list[str]:
    return re.findall(
        r"@Test\s+public void ([A-Za-z0-9_]+)\s*\(",
        text,
        flags=re.MULTILINE,
    )


class SmartisaxTouchMarkerMigrationTest(unittest.TestCase):
    def test_owner_shape_counts_and_frozen_neighbors(self) -> None:
        for path, expected in FROZEN.items():
            self.assertTrue(path.is_file(), path)
            self.assertEqual(expected, sha256(path), path)

        java_files = sorted((ROOT / "apps/SmartisaxShell/src").rglob("*.java"))
        kotlin_files = sorted((ROOT / "apps/SmartisaxShell/src").rglob("*.kt"))
        java_lines = sum(
            len(path.read_text(encoding="utf-8").splitlines())
            for path in java_files
        )
        if not EXPECT_KOTLIN:
            self.assertTrue(TARGET_JAVA.is_file())
            self.assertFalse(TARGET_KOTLIN.exists())
            self.assertEqual(
                "7aacc6fea710fb5b9fe763cecbb3868d817dfb91d97d503246a696bf06e4af1e",
                sha256(TARGET_JAVA),
            )
            self.assertEqual((9, 6969, 24), (
                len(java_files), java_lines, len(kotlin_files)
            ))
        else:
            self.assertFalse(TARGET_JAVA.exists())
            self.assertTrue(TARGET_KOTLIN.is_file())
            self.assertEqual((0, 0, 39), (
                len(java_files), java_lines, len(kotlin_files)
            ))

    def test_behavior_and_caller_contracts(self) -> None:
        callers = {
            "ShellActivity.kt": [
                "SmartisaxTouchMarker.attach(root)",
                "SmartisaxTouchMarker.detach()",
            ],
            "DevicePortalService.kt": [
                "SmartisaxTouchMarker.statusJson()",
                "SmartisaxTouchMarker.MODE",
            ],
            "SmartisaxInputController.kt": [
                "SmartisaxTouchMarker.flash(",
                "SmartisaxTouchMarker.statusJson()",
            ],
            "SmartisaxWebRtcRuntime.kt": [
                "fun requestUrgentInputFrameBoost(reason: String?)",
                "fun requestInputFrameBoostBurst(",
                "frameCount: Int",
            ],
        }
        for name, needles in callers.items():
            text = (SRC / name).read_text(encoding="utf-8")
            for needle in needles:
                self.assertIn(needle, text, (name, needle))

        if TARGET_JAVA.exists():
            self.assertEqual(
                "7aacc6fea710fb5b9fe763cecbb3868d817dfb91d97d503246a696bf06e4af1e",
                sha256(TARGET_JAVA),
            )
            return

        text = TARGET_KOTLIN.read_text(encoding="utf-8")
        flat = normalized(text)
        required = [
            "internal class SmartisaxTouchMarker private constructor()",
            "private fun interface MainDispatcher",
            "private interface HideDispatcher",
            "private interface DrawBoostDispatcher",
            "class MarkerView(context: android.content.Context) : View(context)",
            "private val handler = Handler(Looper.getMainLooper())",
            "private val LOCK = Any()",
            "private var markerRef = WeakReference<MarkerView?>(null)",
            "params.gravity = Gravity.TOP or Gravity.LEFT",
            "private const val MARKER_VISIBLE_MS = 1200L",
            "private const val MARKER_VISIBLE_BURST_FRAMES = 4",
            "fun attach(root: FrameLayout?)",
            "fun flash( type: String?, inputSeq: Long, inputX: Int, inputY: Int, ): JSONObject",
            'dispatcher.urgent("touch-marker-drawn-urgent")',
            'dispatcher.burst( "touch-marker-drawn-burst-presentation-tail", MARKER_VISIBLE_BURST_FRAMES, )',
            "handler.removeCallbacks(hide)",
            "handler.postDelayed(block, delayMs)",
            "canvas.drawRect(",
            "canvas.drawCircle(",
            "if (drawBoostArmed && activeGeneration == generation)",
            "lastDrawLatencyMs = Math.max(0L, drawnElapsedMs - shownElapsedMs)",
            "drawBoostBurstFrames += Math.max(0, burstFrames)",
            'String.format(Locale.US, "#%08X", color)',
        ]
        for needle in required:
            self.assertIn(needle, flat, needle)
        self.assertLess(flat.index("generation += 1"), flat.index("color = COLORS["))
        self.assertLess(flat.index("synchronized(LOCK) { generation += 1"),
                        flat.index("marker?.show("))
        self.assertIn("json.put(\"visible\", now <= lastVisibleUntilElapsedMs)", flat)
        self.assertIn("lastType = type ?: \"\"", flat)
        puts = re.findall(r'json\.put\("([^"]+)"', text)
        self.assertEqual(STATUS_KEYS, puts[:22])
        self.assertEqual(
            ["left", "top", "width", "height"],
            re.findall(r'region\.put\("([^"]+)"', text),
        )
        self.assertEqual(["argb", "r", "g", "b"], puts[22:26])
        self.assertEqual(4, text.count("@JvmStatic"))
        self.assertEqual(3, text.count("@Throws(JSONException::class)"))

    def test_fixture_lint_and_lane_scope_contracts(self) -> None:
        self.assertTrue(COMPAT.is_file())
        methods = java_test_methods(COMPAT.read_text(encoding="utf-8"))
        expected = CHARACTERIZATION + ([] if TARGET_JAVA.exists() else PRIVATE_SEAMS)
        self.assertEqual(sorted(expected), sorted(methods))
        self.assertEqual(len(expected), len(methods))

        root = ET.parse(BASELINE).getroot()
        records = root.findall("issue")
        marker_records = []
        for issue in records:
            location = issue.find("location")
            if location is not None and location.attrib.get("file", "").endswith(
                ("SmartisaxTouchMarker.java", "SmartisaxTouchMarker.kt")
            ):
                marker_records.append((issue, location))
        if TARGET_JAVA.exists():
            self.assertEqual(60, len(records))
            self.assertEqual(1, len(marker_records))
            self.assertTrue(marker_records[0][1].attrib["file"].endswith(".java"))
        elif len(records) == 60:
            self.assertTrue(TARGET_KOTLIN.is_file())
            self.assertEqual(1, len(marker_records))
            self.assertTrue(marker_records[0][1].attrib["file"].endswith(".java"))
        else:
            self.assertTrue(TARGET_KOTLIN.is_file())
            self.assertEqual(53, len(records))
            self.assertEqual(2, len(marker_records))
            self.assertTrue(all(
                location.attrib["file"].endswith(".kt")
                for _, location in marker_records
            ))
            self.assertEqual(1, len({
                (
                    tuple(sorted(issue.attrib.items())),
                    tuple(sorted(location.attrib.items())),
                )
                for issue, location in marker_records
            }))
        for issue, location in marker_records:
            self.assertEqual("RtlHardcoded", issue.attrib["id"])
            self.assertEqual(
                'Use "`Gravity.START`" instead of "`Gravity.LEFT`" '
                "to ensure correct behavior in right-to-left locales",
                issue.attrib["message"],
            )
            if location.attrib["file"].endswith(".java"):
                self.assertEqual(
                    "        params.gravity = Gravity.TOP | Gravity.LEFT;",
                    issue.attrib["errorLine1"],
                )
                self.assertEqual(
                    "                                               ~~~~",
                    issue.attrib["errorLine2"],
                )
                self.assertEqual("64", location.attrib["line"])
                self.assertEqual("48", location.attrib["column"])
                continue
            self.assertEqual("322", location.attrib["line"])
            self.assertEqual("53", location.attrib["column"])
            self.assertEqual(
                "            params.gravity = Gravity.TOP or Gravity.LEFT",
                issue.attrib["errorLine1"],
            )
            self.assertEqual(
                "                                                    ~~~~",
                issue.attrib["errorLine2"],
            )

        changed = subprocess.check_output(
            ["git", "diff", "HEAD", "--name-only"],
            cwd=ROOT,
            text=True,
        ).splitlines()
        changed += subprocess.check_output(
            ["git", "ls-files", "--others", "--exclude-standard"],
            cwd=ROOT,
            text=True,
        ).splitlines()
        allowed = {
            "apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxTouchMarker.java",
            "apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxTouchMarker.kt",
            "apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxTouchMarkerCompatibilityTest.java",
            "tests/test_r2_smartisax_touch_marker_migration.py",
        }
        shared = {
            "tests/test_r2_smartisax_kotlin_migration_baseline.py",
            "tests/test_r2_smartisax_platform_controls_migration.py",
            "tests/test_r2_smartisax_wireless_adb_migration.py",
            "tests/test_r2_smartisax_quick_controls_migration.py",
            "tests/test_r2_smartisax_theme_heading_migration.py",
            "tests/test_r2_smartisax_momentary_bridge_migration.py",
            "tests/test_r2_smartisax_input_controller_migration.py",
            "tests/test_r2_smartisax_agent_providers_migration.py",
            "tests/test_r2_smartisax_screen_capture_migration.py",
            "apps/SmartisaxShell/lint-baseline.xml",
            "tools/r2-agent0-offline-tests.py",
        }
        integration_shared = {
            "apps/SmartisaxShell/AndroidManifest.xml",
            "apps/SmartisaxShell/build.gradle.kts",
            "docs/hard-rom-ota-trust.md",
            "docs/index/hard-rom-log-toc.md",
            "apps/SmartisaxShell/privapp-permissions-com.smartisax.browser.xml",
            "apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxWebRtcRuntimeCompatibilityTest.java",
            "apps/SmartisaxShell/test/com/smartisax/browser/DevicePortalServiceCompatibilityTest.java",
            "apps/SmartisaxShell/test/com/smartisax/browser/ShellBridgeLegacyBehaviorTest.kt",
            "apps/SmartisaxShell/test/com/smartisax/browser/platform/SystemThemeGatewayTest.kt",
            "apps/SmartisaxShell/test/com/smartisax/browser/platform/SystemLanguageGatewayTest.kt",
            "apps/SmartisaxShell/res/values/strings.xml",
            "apps/SmartisaxShell/res/values-en/strings.xml",
            "apps/SmartisaxShell/res/values/styles.xml",
            "apps/SmartisaxShell/res/values-night/styles.xml",
            "apps/SmartisaxShell/src/com/smartisax/browser/ShellActivity.java",
            "apps/SmartisaxShell/src/com/smartisax/browser/ShellActivity.kt",
            "apps/SmartisaxShell/src/com/smartisax/browser/MapBridge.kt",
            "apps/SmartisaxShell/src/com/smartisax/browser/ShellBridge.kt",
            "apps/SmartisaxShell/assets-src/shell.ts",
            "apps/SmartisaxShell/assets/shell/index.html",
            "apps/SmartisaxShell/assets/shell/shell.css",
            "apps/SmartisaxShell/assets/shell/shell.js",
            "apps/SmartisaxShell/src/com/smartisax/browser/controls/ControlModels.kt",
            "apps/SmartisaxShell/src/com/smartisax/browser/controls/LanguageController.kt",
            "apps/SmartisaxShell/src/com/smartisax/browser/platform/SystemLanguageGateway.kt",
            "apps/SmartisaxShell/src/com/smartisax/browser/ui/shell/NativeDockDiagnostic.kt",
            "apps/SmartisaxShell/src/com/smartisax/browser/ui/shell/NativeDockSheetState.kt",
            "apps/SmartisaxShell/src/com/smartisax/browser/ui/shell/NativeDockView.kt",
            "apps/SmartisaxShell/src/com/smartisax/browser/ui/shell/NativeQuickControlsAdapter.kt",
            "apps/SmartisaxShell/test/com/smartisax/browser/ui/shell/NativeDockDiagnosticTest.kt",
            "apps/SmartisaxShell/test/com/smartisax/browser/ui/shell/NativeDockViewTest.kt",
            "apps/SmartisaxShell/test/com/smartisax/browser/ui/shell/NativeQuickControlsAdapterTest.kt",
            "apps/SmartisaxShell/src/com/smartisax/browser/ui/shell/ShellViewModel.kt",
            "apps/SmartisaxShell/test/com/smartisax/browser/ui/shell/ShellViewModelTest.kt",
            "apps/SmartisaxShell/test/com/smartisax/browser/controls/LanguageControllerTest.kt",
            "tests/test_r2_smartisax_accessibility_service_migration.py",
            "tests/test_r2_smartisax_agent_providers_migration.py",
            "tests/test_r2_smartisax_agent_runtime_migration.py",
            "tests/test_r2_smartisax_shell_activity_migration.py",
            "tests/test_r2_smartisax_device_portal_service_migration.py",
            "tests/test_r2_smartisax_input_controller_migration.py",
            "tests/test_r2_smartisax_kotlin_migration_baseline.py",
            "tests/test_r2_smartisax_momentary_bridge_migration.py",
            "tests/test_r2_smartisax_one_step_controller_migration.py",
            "tests/test_r2_smartisax_platform_controls_migration.py",
            "tests/test_r2_smartisax_portal_boot_receiver_migration.py",
            "tests/test_r2_smartisax_projection_capture_migration.py",
            "tests/test_r2_smartisax_quick_controls_migration.py",
            "tests/test_r2_smartisax_screen_capture_migration.py",
            "tests/test_r2_smartisax_theme_heading_migration.py",
            "tests/test_r2_smartisax_native_dock_theme.py",
            "tests/test_r2_smartisax_native_dock_language.py",
            "tests/test_r2_smartisax_native_dock_portal.py",
            "tests/test_r2_smartisax_native_dock_agent.py",
            "tests/test_r2_native_dock_v74_production.py",
            "tests/test_r2_native_dock_flash_gate.py",
            "tests/test_r2_native_dock_rom_candidate.py",
            "tests/test_r2_smartisax_build_manifest.py",
            "tests/test_r2_compare_smartisax_manifests.py",
            "tests/test_r2_smartisax_touch_marker_migration.py",
            "tests/test_r2_smartisax_webrtc_runtime_migration.py",
            "tests/test_r2_smartisax_wireless_adb_migration.py",
            "apps/SmartisaxShell/lint-baseline.xml",
            "tools/r2-agent0-offline-tests.py",
            "tools/r2-build-smartisax-shell-gradle.sh",
            "tools/r2-live-flash-preflight.sh",
            "tools/r2-hardrom-build-v0.kg2-native-dock-visual-restoration-v74.sh",
            "tools/r2-verify-v0.kg2-native-dock-visual-restoration-v74.sh",
            "tools/r2-verify-v0.kg2-native-dock-visual-restoration-v74-device.sh",
            "tools/test-r2-native-dock-visual-restoration-v74-preparation.sh",
            "tools/r2-generate-smartisax-build-manifest.py",
        }
        actual = set(changed)
        permitted = (
            allowed | shared | integration_shared
            if actual & integration_shared
            else allowed
        )
        self.assertTrue(actual.issubset(permitted), changed)


if __name__ == "__main__":
    unittest.main()
