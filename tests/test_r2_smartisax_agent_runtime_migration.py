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
FROZEN = {
    JAVA:
        "9cb61ab450ddf463d856d376f85cd51712066ab98a459a185a67d205d48e208f",
    TARGET:
        "c8b035a7187458378310674c6736ffd72daaeef5d8e5ab36ade702e19af0d09a",
    SRC / "SmartisaxOneStepController.kt":
        "efee35b65d8723035bde5acb562da1da63f147c1de162aa5b7c1aa09879049e7",
    SRC / "SmartisaxAccessibilityService.kt":
        "de76a45235882874d7d7e84d8b48f32c2a6946ba932ecadd31487515323520e1",
    SRC / "SmartisaxInputController.kt":
        "0c51a676a5a4806913c45ab59ba91c76a971d69e67d3c271f4647e73134ccfe2",
    SRC / "ShellBridge.kt":
        "b95a18ec3dcf9799bf3160bf1ed6c85c6a950e11ccad17db733415d19ad0cee1",
    SRC / "DevicePortalService.java":
        "7fd2bcc982e408759d97119b079521e2986d6fef32bbf81e66356d8dfaa863a3",
    SRC / "SmartisaxProjectionCapture.java":
        "cd9111d2cbbe92504925dbd195bfa1eb39a866d1b42bb1311d11b6fc8f40417e",
    SRC / "SmartisaxWebRtcRuntime.java":
        "0d5e03251d8f8d5af4971845ffcf75af9836ff33aaa027c908c11528df9b6daf",
    SRC / "SmartisaxTouchMarker.java":
        "7aacc6fea710fb5b9fe763cecbb3868d817dfb91d97d503246a696bf06e4af1e",
    SRC / "PortalBootReceiver.java":
        "7cced1c5e53a1172a5cc4f833c8fb226401af959dd3faec432b99f8d666c91a7",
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


def member_record(text, declaration):
    matches = re.findall(
        rf"(?m)^  {re.escape(declaration)}\n"
        rf"    descriptor: ([^\n]+)\n"
        rf"    flags: \([^)]+\)([^\n]*)$",
        text,
    )
    if len(matches) != 1:
        raise AssertionError(
            f"expected one javap member record for {declaration!r}, got {matches!r}"
        )
    descriptor, raw_flags = matches[0]
    return descriptor, set(re.findall(r"ACC_[A-Z_]+", raw_flags))


class SmartisaxAgentRuntimeMigrationTest(unittest.TestCase):
    def test_task1_java_owner_fixture_and_twelve_methods_are_exact(self):
        self.assertTrue(JAVA.is_file(), f"missing Java owner: {JAVA}")
        for path in (JAVA, TARGET):
            self.assertEqual(FROZEN[path], sha256(path), path)
        fixture = FIXTURE.read_text("utf-8")
        names = re.findall(r"@Test public void (\w+)\(", fixture)
        self.assertEqual(list(LEGACY), names)
        self.assertEqual(12, len(names))
        for token in (
            'setStatic("instance", null)',
            "assertSame(application, field(\"context\").get(first));",
            'assertEquals("missing_goal", missing.getString("lastMessage"));',
            'assertBefore(h.events, "newWorker", "worker.start");',
            "configureMockProvider(application);",
            "assertNotEquals(Thread.State.NEW, worker.getState());",
            'assertTrue(awaitTranscriptStatus(runtime, "planning", 5000L));',
            "assertTrue(awaitThreadState(worker, Thread.State.TIMED_WAITING, 5000L));",
            'assertEquals("interrupted", finalStatus.getString("lastMessage"));',
            'invoke(runtime, "recordStep"',
            'assertEquals("not_sent", fallback.getString("vision"));',
            'assertEquals("unsupported_runtime_action_other"',
            'new AssertionError("token=secret-key")',
            'runLegacyLoop(exceptionRuntime, "exception-terminal", unknownConfig);',
            'throw new AssertionError("token=secret-key");',
            'assertEquals("java.lang.AssertionError: token=[mimo-api-key]",',
            'assertEquals("agent_worker_not_alive"',
        ):
            self.assertIn(token, fixture)

    def test_task1_runtime_call_graph_tokens_and_frozen_neighbors_are_exact(self):
        for path, expected in FROZEN.items():
            self.assertEqual(expected, sha256(path), path)
        portal = (SRC / "DevicePortalService.java").read_text("utf-8")
        bridge = (SRC / "ShellBridge.kt").read_text("utf-8")
        self.assertEqual(
            2,
            len(
                re.findall(
                    r"SmartisaxAgentRuntime\.get\(service\)\.statusJson\(\)",
                    portal,
                )
            ),
        )
        self.assertEqual(3, bridge.count("SmartisaxAgentRuntime.get(context)"))
        self.assertEqual(
            1,
            bridge.count("SmartisaxAgentRuntime.get(context).statusJson()"),
        )
        self.assertEqual(
            1,
            bridge.count("SmartisaxAgentRuntime.get(context).start(goal)"),
        )
        self.assertEqual(
            1,
            bridge.count("SmartisaxAgentRuntime.get(context).stop()"),
        )
        self.assertEqual(7, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.java"))))
        self.assertEqual(
            6125,
            sum(
                len(path.read_text("utf-8").splitlines())
                for path in (ROOT / "apps/SmartisaxShell/src").rglob("*.java")
            ),
        )
        self.assertEqual(26, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.kt"))))

    def test_task1_counts_lint_and_legacy_abi_fixture_are_exact(self):
        self.assertEqual(
            "c0d1d0b4f6a00c09fa96f5e57561a67e2b3279e08286c11cff75817d77440942",
            sha256(BASELINE),
        )
        root = ET.parse(BASELINE).getroot()
        self.assertEqual(60, len(root.findall("issue")))
        runtime_records = []
        for issue in root.findall("issue"):
            location = issue.find("location")
            if (
                issue.attrib.get("id") == "DefaultLocale"
                and location is not None
                and location.attrib.get("file", "").endswith("SmartisaxAgentRuntime.java")
            ):
                runtime_records.append((issue, location))
        self.assertEqual(1, len(runtime_records))
        issue, location = runtime_records[0]
        self.assertEqual(
            '        String value = error == null ? "" : error.toLowerCase();',
            issue.attrib["errorLine1"],
        )
        self.assertEqual(("355", "51"), (location.attrib["line"], location.attrib["column"]))

        runtime_flags, runtime = class_flags(
            "com.smartisax.browser.SmartisaxAgentRuntime"
        )
        self.assertIn("ACC_FINAL", runtime_flags)
        self.assertNotIn("ACC_PUBLIC", runtime_flags)
        get_descriptor, get_flags = member_record(
            runtime,
            "static com.smartisax.browser.SmartisaxAgentRuntime "
            "get(android.content.Context);",
        )
        self.assertEqual(
            "(Landroid/content/Context;)"
            "Lcom/smartisax/browser/SmartisaxAgentRuntime;",
            get_descriptor,
        )
        self.assertEqual({"ACC_STATIC"}, get_flags)
        for declaration, descriptor in (
            (
                "org.json.JSONObject start(java.lang.String);",
                "(Ljava/lang/String;)Lorg/json/JSONObject;",
            ),
            (
                "org.json.JSONObject stop();",
                "()Lorg/json/JSONObject;",
            ),
            (
                "org.json.JSONObject statusJson();",
                "()Lorg/json/JSONObject;",
            ),
        ):
            actual_descriptor, start_flags = member_record(runtime, declaration)
            self.assertEqual(descriptor, actual_descriptor)
            self.assertEqual(set(), start_flags)

        request_flags, request = class_flags(
            "com.smartisax.browser.SmartisaxAgentRuntime$StepRequest"
        )
        self.assertIn("ACC_FINAL", request_flags)
        self.assertNotIn("ACC_PUBLIC", request_flags)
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
        field_types = {
            "goal": "java.lang.String",
            "stepIndex": "int",
            "providerId": "java.lang.String",
            "config": "com.smartisax.browser.SmartisaxAgentConfig",
            "observation":
                "com.smartisax.browser.SmartisaxScreenCapture$AgentObservation",
            "displayJson": "org.json.JSONObject",
            "systemState": "org.json.JSONObject",
            "accessibilityTree": "org.json.JSONObject",
            "history": "org.json.JSONArray",
            "lastResult": "java.lang.String",
        }
        for field, descriptor in expected_fields.items():
            actual_descriptor, field_flags = member_record(
                request, f"final {field_types[field]} {field};"
            )
            self.assertEqual(descriptor, actual_descriptor, field)
            self.assertEqual({"ACC_FINAL"}, field_flags, field)
        constructor_descriptor, constructor_flags = member_record(
            request,
            "com.smartisax.browser.SmartisaxAgentRuntime$StepRequest("
            "java.lang.String, int, java.lang.String, "
            "com.smartisax.browser.SmartisaxAgentConfig, "
            "com.smartisax.browser.SmartisaxScreenCapture$AgentObservation, "
            "org.json.JSONObject, org.json.JSONObject, org.json.JSONObject, "
            "org.json.JSONArray, java.lang.String);",
        )
        self.assertEqual(
            "(Ljava/lang/String;ILjava/lang/String;"
            "Lcom/smartisax/browser/SmartisaxAgentConfig;"
            "Lcom/smartisax/browser/SmartisaxScreenCapture$AgentObservation;"
            "Lorg/json/JSONObject;Lorg/json/JSONObject;Lorg/json/JSONObject;"
            "Lorg/json/JSONArray;Ljava/lang/String;)V",
            constructor_descriptor,
        )
        self.assertEqual(set(), constructor_flags)


if __name__ == "__main__":
    unittest.main()
