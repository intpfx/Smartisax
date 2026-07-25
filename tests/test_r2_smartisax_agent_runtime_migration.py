import hashlib
import pathlib
import re
import subprocess
import unittest
import xml.etree.ElementTree as ET


ROOT = pathlib.Path(__file__).resolve().parents[1]
SRC = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
JAVA = SRC / "SmartisaxAgentRuntime.java"
TARGET = SRC / "SmartisaxAgentProvider.kt"
FIXTURE = (
    ROOT
    / "apps/SmartisaxShell/test/com/smartisax/browser"
    / "SmartisaxAgentRuntimeCompatibilityTest.java"
)
BASELINE = ROOT / "apps/SmartisaxShell/lint-baseline.xml"
LEGACY = (
    "outerStepRequestDescriptorsAndLegacyVisibilityStayRecorded",
    "singletonApplicationContextAndStartValidationOrderStayExact",
    "startPublishesWorkerBeforeLaunchAndStopInterruptsStayExact",
    "planningAndProviderFailureEnvelopesStayExact",
    "freshnessCoordinateAndReobserveGuardsStayExact",
    "finishGateAndTargetVerificationStayExact",
    "oneStepAndAccessibilityFailureGuardsStayExact",
    "screenDiffRepeatAndFingerprintHelpersStayExact",
    "actionDispatchCoordinateMappingAndUnsupportedActionStayExact",
    "transcriptSnapshotFallbackObservationAndOrderingStayExact",
    "statusPolicyOrderingAndDeadWorkerReconciliationStayExact",
    "interruptExceptionAndThrowableTerminalStatesStayExact",
)
SEAM = (
    "seamSingletonClockThreadStartAndStopOrdering",
    "seamStartValidationConfigAndWorkerPublication",
    "seamPlanRequestPlanningTranscriptAndProviderFailure",
    "seamPreActionFreshnessAndCoordinateReobserveLimits",
    "seamFinishTargetVerificationAndAskUserTerminalStates",
    "seamExecutesEveryAllowedActionAndNormalizesFailures",
    "seamPostActionObservationAndRepeatedNoChangePauses",
    "seamStopInterruptMaxStepsAndThrowableRedaction",
    "seamTranscriptSnapshotFallbackObservationAndTiming",
    "seamStatusPolicyConfigAccessibilityAndDeadWorkerReconciliation",
)
FROZEN = {
    SRC / "SmartisaxOneStepController.kt":
        "efee35b65d8723035bde5acb562da1da63f147c1de162aa5b7c1aa09879049e7",
    SRC / "SmartisaxAccessibilityService.kt":
        "de76a45235882874d7d7e84d8b48f32c2a6946ba932ecadd31487515323520e1",
    SRC / "SmartisaxInputController.kt":
        "d049144c0ef78577d788d1927788972f5f4cb0ccd03e6b96473b0bbbc74d6b49",
    SRC / "ShellBridge.kt":
        "b95a18ec3dcf9799bf3160bf1ed6c85c6a950e11ccad17db733415d19ad0cee1",
    SRC / "DevicePortalService.kt":
        "df38046e5fe4a851187f70ea09b30cc53e6cb8dfbf8b353ffe17ef30cb93fac9",
    SRC / "SmartisaxProjectionCapture.kt":
        "90a31e59263d896fb3af40008339eb71c2cda127d5cea98cda09273e80b515b8",
    SRC / "SmartisaxWebRtcRuntime.kt":
        "ec5c994fd6077ba40df00ebb7fc7bdc249f729c9bef727a9244eca0722549d92",
    SRC / "SmartisaxTouchMarker.kt":
        "ff5d8cf4edd8c2e6e5af237de1fe0a135af944615de75cf0c20e69f4bb632b78",
    SRC / "PortalBootReceiver.kt":
        "8a9952e5485e439317461540d610403389089d4fed4606e9e09885ed79f414d7",
    ROOT / "apps/SmartisaxShell/AndroidManifest.xml":
        "652b6b7493038815829a2f18f7402b3f168cd3ef98f9b9603f194ceb8d90a22a",
    ROOT / "apps/SmartisaxShell/res/xml/smartisax_accessibility_service.xml":
        "3bb1b6decfed28d75376235e4b495ed6edf08bf74f1b91ab9d04d1ba65ac7699",
    ROOT / "apps/SmartisaxShell/build.gradle.kts":
        "b3e4c2edd38ad923b3237fe13842a2fdd60b8f6165fd0f5e03712d36e8a28327",
}
JAVAP = pathlib.Path("/opt/homebrew/opt/openjdk@21/bin/javap")
KOTLIN_CLASSES = ROOT / "apps/SmartisaxShell/build/tmp/kotlin-classes/debug"
JAVA_CLASSES = (
    ROOT
    / "apps/SmartisaxShell/build/intermediates/javac/debug"
    / "compileDebugJavaWithJavac/classes"
)
PUBLIC_MEMBERS = {
    "com.smartisax.browser.SmartisaxAgentRuntime": {
        (
            "public static final com.smartisax.browser.SmartisaxAgentRuntime$Companion Companion;",
            "Lcom/smartisax/browser/SmartisaxAgentRuntime$Companion;",
        ),
        ("public static final int MAX_STEPS;", "I"),
        (
            "public final org.json.JSONObject start(java.lang.String);",
            "(Ljava/lang/String;)Lorg/json/JSONObject;",
        ),
        ("public final org.json.JSONObject stop();", "()Lorg/json/JSONObject;"),
        ("public final org.json.JSONObject statusJson();", "()Lorg/json/JSONObject;"),
        (
            "public static final com.smartisax.browser.SmartisaxAgentRuntime get(android.content.Context);",
            "(Landroid/content/Context;)Lcom/smartisax/browser/SmartisaxAgentRuntime;",
        ),
        (
            "public static final java.lang.Object access$getINSTANCE_LOCK$cp();",
            "()Ljava/lang/Object;",
        ),
        (
            "public static final com.smartisax.browser.SmartisaxAgentRuntime access$getInstance$cp();",
            "()Lcom/smartisax/browser/SmartisaxAgentRuntime;",
        ),
        (
            "public com.smartisax.browser.SmartisaxAgentRuntime(android.content.Context, com.smartisax.browser.SmartisaxAgentRuntime$Runtime, kotlin.jvm.internal.DefaultConstructorMarker);",
            "(Landroid/content/Context;Lcom/smartisax/browser/SmartisaxAgentRuntime$Runtime;Lkotlin/jvm/internal/DefaultConstructorMarker;)V",
        ),
        (
            "public static final void access$setInstance$cp(com.smartisax.browser.SmartisaxAgentRuntime);",
            "(Lcom/smartisax/browser/SmartisaxAgentRuntime;)V",
        ),
    },
    "com.smartisax.browser.SmartisaxAgentRuntime$StepRequest": {
        ("public final java.lang.String goal;", "Ljava/lang/String;"),
        ("public final int stepIndex;", "I"),
        ("public final java.lang.String providerId;", "Ljava/lang/String;"),
        (
            "public final com.smartisax.browser.SmartisaxAgentConfig config;",
            "Lcom/smartisax/browser/SmartisaxAgentConfig;",
        ),
        (
            "public final com.smartisax.browser.SmartisaxScreenCapture$AgentObservation observation;",
            "Lcom/smartisax/browser/SmartisaxScreenCapture$AgentObservation;",
        ),
        ("public final org.json.JSONObject displayJson;", "Lorg/json/JSONObject;"),
        ("public final org.json.JSONObject systemState;", "Lorg/json/JSONObject;"),
        (
            "public final org.json.JSONObject accessibilityTree;",
            "Lorg/json/JSONObject;",
        ),
        ("public final org.json.JSONArray history;", "Lorg/json/JSONArray;"),
        ("public final java.lang.String lastResult;", "Ljava/lang/String;"),
        (
            "public com.smartisax.browser.SmartisaxAgentRuntime$StepRequest(java.lang.String, int, java.lang.String, com.smartisax.browser.SmartisaxAgentConfig, com.smartisax.browser.SmartisaxScreenCapture$AgentObservation, org.json.JSONObject, org.json.JSONObject, org.json.JSONObject, org.json.JSONArray, java.lang.String);",
            "(Ljava/lang/String;ILjava/lang/String;Lcom/smartisax/browser/SmartisaxAgentConfig;Lcom/smartisax/browser/SmartisaxScreenCapture$AgentObservation;Lorg/json/JSONObject;Lorg/json/JSONObject;Lorg/json/JSONObject;Lorg/json/JSONArray;Ljava/lang/String;)V",
        ),
    },
    "com.smartisax.browser.SmartisaxAgentConfig": {
        (
            "public static final com.smartisax.browser.SmartisaxAgentConfig$Companion Companion;",
            "Lcom/smartisax/browser/SmartisaxAgentConfig$Companion;",
        ),
        ("public final java.lang.String providerPreference;", "Ljava/lang/String;"),
        ("public final java.lang.String mimoApiKey;", "Ljava/lang/String;"),
        ("public final java.lang.String deepSeekApiKey;", "Ljava/lang/String;"),
        ("public final java.lang.String mimoChatUrl;", "Ljava/lang/String;"),
        ("public final java.lang.String deepSeekBaseUrl;", "Ljava/lang/String;"),
        ("public final java.lang.String mimoModel;", "Ljava/lang/String;"),
        ("public final java.lang.String deepSeekModel;", "Ljava/lang/String;"),
        ("public static final java.lang.String PROVIDER_AUTO;", "Ljava/lang/String;"),
        ("public static final java.lang.String PROVIDER_MIMO;", "Ljava/lang/String;"),
        (
            "public static final java.lang.String PROVIDER_DEEPSEEK;",
            "Ljava/lang/String;",
        ),
        ("public static final java.lang.String PROVIDER_MOCK;", "Ljava/lang/String;"),
        (
            "public static final java.lang.String DEFAULT_MIMO_MODEL;",
            "Ljava/lang/String;",
        ),
        (
            "public static final java.lang.String DEFAULT_DEEPSEEK_MODEL;",
            "Ljava/lang/String;",
        ),
        (
            "public static final java.lang.String DEFAULT_MIMO_CHAT_URL;",
            "Ljava/lang/String;",
        ),
        (
            "public static final java.lang.String DEFAULT_DEEPSEEK_BASE_URL;",
            "Ljava/lang/String;",
        ),
        ("public final java.lang.String selectedProviderId();", "()Ljava/lang/String;"),
        ("public final boolean hasMimoKey();", "()Z"),
        ("public final boolean hasDeepSeekKey();", "()Z"),
        ("public final java.lang.String deepSeekChatUrl();", "()Ljava/lang/String;"),
        (
            "public final org.json.JSONObject redactedJson() throws org.json.JSONException;",
            "()Lorg/json/JSONObject;",
        ),
        (
            "public final java.lang.String redact(java.lang.String);",
            "(Ljava/lang/String;)Ljava/lang/String;",
        ),
        (
            "public static final com.smartisax.browser.SmartisaxAgentConfig load(android.content.Context);",
            "(Landroid/content/Context;)Lcom/smartisax/browser/SmartisaxAgentConfig;",
        ),
        (
            "public static final void save(android.content.Context, org.json.JSONObject);",
            "(Landroid/content/Context;Lorg/json/JSONObject;)V",
        ),
        (
            "public com.smartisax.browser.SmartisaxAgentConfig(java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, kotlin.jvm.internal.DefaultConstructorMarker);",
            "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Lkotlin/jvm/internal/DefaultConstructorMarker;)V",
        ),
    },
    "com.smartisax.browser.SmartisaxScreenCapture": {
        (
            "public static final com.smartisax.browser.SmartisaxScreenCapture$Companion Companion;",
            "Lcom/smartisax/browser/SmartisaxScreenCapture$Companion;",
        ),
        ("public static final int AGENT_MAX_IMAGE_WIDTH;", "I"),
        ("public static final int AGENT_JPEG_QUALITY;", "I"),
        (
            "public static final com.smartisax.browser.SmartisaxScreenCapture$AgentObservation captureForAgent(android.content.Context) throws java.io.IOException;",
            "(Landroid/content/Context;)Lcom/smartisax/browser/SmartisaxScreenCapture$AgentObservation;",
        ),
        (
            "public static final byte[] capturePng(android.content.Context) throws java.io.IOException;",
            "(Landroid/content/Context;)[B",
        ),
        (
            "public static final android.graphics.Bitmap captureBitmap(android.content.Context) throws java.io.IOException;",
            "(Landroid/content/Context;)Landroid/graphics/Bitmap;",
        ),
        (
            "public static final org.json.JSONObject displayJson(android.content.Context) throws org.json.JSONException;",
            "(Landroid/content/Context;)Lorg/json/JSONObject;",
        ),
        (
            "public static final android.graphics.Point realDisplaySize(android.content.Context);",
            "(Landroid/content/Context;)Landroid/graphics/Point;",
        ),
        (
            "public static final int displayRotation(android.content.Context);",
            "(Landroid/content/Context;)I",
        ),
    },
}


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def javap(name, *options):
    return subprocess.check_output(
        [
            str(JAVAP),
            *options,
            "-classpath",
            f"{KOTLIN_CLASSES}:{JAVA_CLASSES}",
            name,
        ],
        cwd=ROOT,
        text=True,
    )


def class_flags(name):
    text = javap(name, "-p", "-s", "-v")
    match = re.search(r"(?m)^  flags: .*ACC_", text)
    if not match:
        raise AssertionError(f"missing class flags: {name}")
    return match.group(0), text


def public_members(name):
    lines = javap(name, "-p", "-s").splitlines()
    members = set()
    for index, line in enumerate(lines):
        if not line.startswith("  public "):
            continue
        descriptor = lines[index + 1].strip()
        if not descriptor.startswith("descriptor: "):
            raise AssertionError(f"missing public descriptor: {name}: {line}")
        members.add((line.strip(), descriptor.removeprefix("descriptor: ")))
    return members


class SmartisaxAgentRuntimeMigrationTest(unittest.TestCase):
    def test_final_kotlin_owner_fixture_and_twenty_two_methods_are_exact(self):
        self.assertFalse(JAVA.exists(), f"deleted Java owner remains: {JAVA}")
        fixture = FIXTURE.read_text("utf-8")
        names = re.findall(r"@Test public void (\w+)\(", fixture)
        self.assertEqual(list(LEGACY + SEAM), names)
        self.assertEqual(22, len(names))
        for token in (
            'Class.forName(OWNER.getName() + "$" + simpleName)',
            'OWNER.getDeclaredConstructor(Context.class, runtimeType)',
            'Proxy.newProxyInstance(OWNER.getClassLoader()',
            'assertEquals("provider_network_dns_unavailable"',
            'assertEquals("coordinate_edge_guard"',
            'assertEquals("finish_requires_verified_screen_change"',
            'assertEquals("one_step_state_guard"',
            'assertEquals("accessibility_action_guard"',
            'assertEquals("unsupported_runtime_action_other"',
            'assertEquals("agent_worker_not_alive"',
            'assertEquals("v0.agent0.10-finish-target-verify"',
            'new SmartisaxScreenCapture.AgentObservation(',
            "h.runBody();",
            'invokeAndroidRuntime("reflectionSuccess")',
            'assertReflectionCause("reflectionIOException"',
            'assertReflectionCause("reflectionJSONException"',
            'assertReflectionCause("reflectionRuntimeException"',
            'assertReflectionCause("reflectionError"',
            'invokeAndroidRuntime("reflectionOtherChecked")',
            '"screen_changed_before_action_reobserve_limit"',
            '"paused_repeated_tap_no_screen_change"',
            '"max_steps_reached"',
            '"interrupted"',
        ):
            self.assertIn(token, fixture)
        source = TARGET.read_text("utf-8")
        self.assertEqual(1, source.count("internal class SmartisaxAgentRuntime private constructor("))
        self.assertEqual(1, source.count("private interface Runtime"))
        self.assertEqual(1, source.count("private interface Worker"))
        self.assertNotIn("@VisibleForTesting", source)

    def test_final_runtime_call_graph_tokens_and_frozen_neighbors_are_exact(self):
        for path, expected in FROZEN.items():
            self.assertEqual(expected, sha256(path), path)
        source = TARGET.read_text("utf-8")
        self.assertEqual(1, source.count("internal class SmartisaxAgentConfig private constructor("))
        self.assertEqual(1, source.count("internal class SmartisaxScreenCapture private constructor()"))
        self.assertEqual(1, source.count("private interface SmartisaxAgentProvider"))
        self.assertEqual(1, source.count("private class SmartisaxAgentAction"))
        self.assertEqual(1, source.count("private class SmartisaxAgentProviders private constructor()"))
        self.assertEqual(
            2,
            source.count('"com.smartisax.browser.SmartisaxOneStepController"'),
        )
        self.assertEqual(
            1,
            source.count('"com.smartisax.browser.SmartisaxInputController"'),
        )
        self.assertIn("val type = Class.forName(owner)", source)
        self.assertIn('"systemStateJson"', source)
        self.assertIn('"handle"', source)
        self.assertEqual(1, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.java"))))
        self.assertEqual(
            217,
            sum(
                len(path.read_text("utf-8").splitlines())
                for path in (ROOT / "apps/SmartisaxShell/src").rglob("*.java")
            ),
        )
        self.assertEqual(31, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.kt"))))

        runtime_flags, runtime = class_flags("com.smartisax.browser.SmartisaxAgentRuntime")
        self.assertIn("ACC_PUBLIC", runtime_flags)
        self.assertIn("ACC_FINAL", runtime_flags)
        for descriptor in (
            "(Landroid/content/Context;)Lcom/smartisax/browser/SmartisaxAgentRuntime;",
            "(Ljava/lang/String;)Lorg/json/JSONObject;",
            "()Lorg/json/JSONObject;",
        ):
            self.assertIn(f"descriptor: {descriptor}", runtime)
        request_flags, request = class_flags(
            "com.smartisax.browser.SmartisaxAgentRuntime$StepRequest"
        )
        self.assertIn("ACC_PUBLIC", request_flags)
        expected_fields = {
            "goal": "Ljava/lang/String;",
            "stepIndex": "I",
            "providerId": "Ljava/lang/String;",
            "config": "Lcom/smartisax/browser/SmartisaxAgentConfig;",
            "observation": "Lcom/smartisax/browser/SmartisaxScreenCapture$AgentObservation;",
            "displayJson": "Lorg/json/JSONObject;",
            "systemState": "Lorg/json/JSONObject;",
            "accessibilityTree": "Lorg/json/JSONObject;",
            "history": "Lorg/json/JSONArray;",
            "lastResult": "Ljava/lang/String;",
        }
        for field, descriptor in expected_fields.items():
            self.assertRegex(
                request,
                rf"(?s)public final .* {field};.*?descriptor: {re.escape(descriptor)}",
            )
        for name in (
            "com.smartisax.browser.SmartisaxAgentConfig",
            "com.smartisax.browser.SmartisaxScreenCapture",
        ):
            flags, _ = class_flags(name)
            self.assertIn("ACC_PUBLIC", flags)
        for name in (
            "com.smartisax.browser.SmartisaxAgentProvider",
            "com.smartisax.browser.SmartisaxAgentAction",
            "com.smartisax.browser.SmartisaxAgentProviders",
            "com.smartisax.browser.SmartisaxOneStepController",
        ):
            flags, _ = class_flags(name)
            self.assertNotIn("ACC_PUBLIC", flags, name)
        input_flags, _ = class_flags("com.smartisax.browser.SmartisaxInputController")
        self.assertIn("ACC_PUBLIC", input_flags)
        for name, expected in PUBLIC_MEMBERS.items():
            self.assertEqual(expected, public_members(name), name)

        synthetic_accessors = {}
        for match in re.finditer(
            r"(?m)^  public static final (.*?) (access\$[^ (]+)\((.*?)\);\n"
            r"    descriptor: ([^\n]+)\n"
            r"    flags: \([^)]*\) ([^\n]+)",
            runtime,
        ):
            synthetic_accessors[match.group(2)] = (
                match.group(4),
                match.group(5),
            )
        self.assertEqual(
            {
                "access$getINSTANCE_LOCK$cp": (
                    "()Ljava/lang/Object;",
                    "ACC_PUBLIC, ACC_STATIC, ACC_FINAL, ACC_SYNTHETIC",
                ),
                "access$getInstance$cp": (
                    "()Lcom/smartisax/browser/SmartisaxAgentRuntime;",
                    "ACC_PUBLIC, ACC_STATIC, ACC_FINAL, ACC_SYNTHETIC",
                ),
                "access$setInstance$cp": (
                    "(Lcom/smartisax/browser/SmartisaxAgentRuntime;)V",
                    "ACC_PUBLIC, ACC_STATIC, ACC_FINAL, ACC_SYNTHETIC",
                ),
            },
            synthetic_accessors,
        )
        marker_descriptor = (
            "(Landroid/content/Context;"
            "Lcom/smartisax/browser/SmartisaxAgentRuntime$Runtime;"
            "Lkotlin/jvm/internal/DefaultConstructorMarker;)V"
        )
        self.assertRegex(
            runtime,
            re.escape(
                "public com.smartisax.browser.SmartisaxAgentRuntime("
                "android.content.Context, "
                "com.smartisax.browser.SmartisaxAgentRuntime$Runtime, "
                "kotlin.jvm.internal.DefaultConstructorMarker);"
            )
            + r"\n    descriptor: "
            + re.escape(marker_descriptor)
            + r"\n    flags: \(0x1001\) ACC_PUBLIC, ACC_SYNTHETIC",
        )
        _, config_abi = class_flags("com.smartisax.browser.SmartisaxAgentConfig")
        config_marker = (
            "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;"
            "Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;"
            "Ljava/lang/String;Lkotlin/jvm/internal/DefaultConstructorMarker;)V"
        )
        self.assertRegex(
            config_abi,
            r"(?s)public com\.smartisax\.browser\.SmartisaxAgentConfig"
            r"\(java\.lang\.String, java\.lang\.String, java\.lang\.String, "
            r"java\.lang\.String, java\.lang\.String, java\.lang\.String, "
            r"java\.lang\.String, kotlin\.jvm\.internal\.DefaultConstructorMarker\);"
            + r".*?descriptor: "
            + re.escape(config_marker)
            + r"\n    flags: \(0x1001\) ACC_PUBLIC, ACC_SYNTHETIC",
        )

        portal = javap(
            "com.smartisax.browser.DevicePortalService$PortalServer", "-p", "-c", "-s"
        )
        self.assertEqual(2, portal.count("SmartisaxAgentRuntime$Companion.get:"))
        self.assertEqual(2, portal.count("SmartisaxAgentRuntime.statusJson:"))
        bridge = javap("com.smartisax.browser.AndroidLegacyBridgeGateway", "-p", "-c", "-s")
        self.assertEqual(3, bridge.count("SmartisaxAgentRuntime$Companion.get:"))
        self.assertEqual(1, bridge.count("SmartisaxAgentRuntime.statusJson:"))
        self.assertEqual(1, bridge.count("SmartisaxAgentRuntime.start:"))
        self.assertEqual(1, bridge.count("SmartisaxAgentRuntime.stop:"))

    def test_final_counts_lint_and_abi_surface_are_exact(self):
        root = ET.parse(BASELINE).getroot()
        self.assertEqual(52, len(root.findall("issue")))
        runtime_records = []
        for issue in root.findall("issue"):
            location = issue.find("location")
            if (
                issue.attrib.get("id") == "DefaultLocale"
                and location is not None
                and issue.attrib.get("errorLine1")
                == "        val value = error.orEmpty().toLowerCase()"
            ):
                runtime_records.append((issue, location))
        self.assertEqual(1, len(runtime_records))
        issue, location = runtime_records[0]
        lines = TARGET.read_text("utf-8").splitlines()
        matches = [
            (number, line)
            for number, line in enumerate(lines, 1)
            if "val value = error.orEmpty().toLowerCase()" in line
        ]
        self.assertEqual(1, len(matches))
        number, line = matches[0]
        column = line.index("toLowerCase") + 1
        self.assertEqual(str(number), location.attrib["line"])
        self.assertEqual(str(column), location.attrib["column"])
        self.assertEqual(line, issue.attrib["errorLine1"])
        self.assertEqual(
            " " * (column - 1) + "~" * len("toLowerCase"),
            issue.attrib["errorLine2"],
        )
        self.assertNotIn("SmartisaxAgentRuntime.java", BASELINE.read_text("utf-8"))
        source = TARGET.read_text("utf-8")
        self.assertEqual(1, source.count('@Suppress("DEPRECATION", "DEPRECATION_ERROR")'))
        self.assertEqual(1, source.count('@android.annotation.SuppressLint("StaticFieldLeak")'))
        self.assertEqual(1, source.count("private fun trimLegacy(value: String): String"))


if __name__ == "__main__":
    unittest.main()
