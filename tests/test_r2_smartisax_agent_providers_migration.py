import hashlib
import pathlib
import re
import unittest
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parents[1]
SRC = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
JAVA = SRC / "SmartisaxAgentProviders.java"
TARGET = SRC / "SmartisaxAgentProvider.kt"
RUNTIME = SRC / "SmartisaxAgentRuntime.java"
JVM_TEST = ROOT / "apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxAgentProvidersCompatibilityTest.java"
BASELINE = ROOT / "apps/SmartisaxShell/lint-baseline.xml"
FROZEN = {
    JAVA: "aab527b5945af38e2e10a4e768ed9d28846c4eec1d49f815fb699059d614ba39",
    TARGET: "864b5d9ea0c4f60aa7cd5f067700fe6ced360dc8a98afccaa39dfe2fa7b90f74",
    SRC / "SmartisaxAgentConfig.kt": "34c05fadb47a1acb2a884e692f59aafea1ad6726a497a9f3939776ce210f442d",
    RUNTIME: "9cb61ab450ddf463d856d376f85cd51712066ab98a459a185a67d205d48e208f",
    SRC / "SmartisaxScreenCapture.java": "890a169837ea5eec20e76e22122f7a1df2b4446376a1fe97df099eac430c1d89",
    SRC / "DevicePortalService.java": "7fd2bcc982e408759d97119b079521e2986d6fef32bbf81e66356d8dfaa863a3",
    SRC / "ShellBridge.kt": "b95a18ec3dcf9799bf3160bf1ed6c85c6a950e11ccad17db733415d19ad0cee1",
    SRC / "SmartisaxInputController.kt": "0c51a676a5a4806913c45ab59ba91c76a971d69e67d3c271f4647e73134ccfe2",
    ROOT / "apps/SmartisaxShell/AndroidManifest.xml": "652b6b7493038815829a2f18f7402b3f168cd3ef98f9b9603f194ceb8d90a22a",
}
TEST_NAMES = (
    "factoryAbiAndNonPublicTypesStayJavaCompatible", "factorySelectionVisionAndUnknownErrorsStayExact",
    "missingKeysAndMockBranchesPreserveExactDefaultLocaleBehavior", "chatEnvelopeAndSystemMessagesPreserveExactTextAndOrder",
    "stepPromptPreservesFieldOrderNullsAndInstructionText", "mimoLoopbackRequestPreservesHeadersMultipartEnvelopeAndResponse",
    "deepSeekLoopbackRequestPreservesHeadersTextEnvelopeAndResponse", "chatResponsePrefersContentThenFallsBackToToolArguments",
    "chatResponseMissingMalformedAndNestedToolCallFailuresStayExact", "httpTransportPreservesSuccessHttpFailureTruncationAndDisconnectPaths",
    "networkFailuresPreserveInvalidUrlHostDnsSocketTimeoutMessagesAndCauses", "readBodyAndLimitPreserveUtf8LineCloseAndExactSizeBoundaries",
)

class SmartisaxAgentProvidersMigrationTest(unittest.TestCase):
    def test_task1_java_owner_counts_hashes_and_neighbors_are_frozen(self):
        self.assertTrue(JAVA.is_file()); self.assertFalse((SRC / "SmartisaxAgentProviders.kt").exists())
        for path, expected in FROZEN.items():
            self.assertEqual(expected, hashlib.sha256(path.read_bytes()).hexdigest(), path)
        self.assertEqual(11, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.java"))))
        self.assertEqual(7617, sum(len(path.read_text("utf-8").splitlines()) for path in (ROOT / "apps/SmartisaxShell/src").rglob("*.java")))
        self.assertEqual(25, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.kt"))))
        runtime = RUNTIME.read_text("utf-8")
        self.assertEqual(1, runtime.count("SmartisaxAgentProviders.create("))

    def test_task1_provider_contract_and_transport_tokens_are_frozen(self):
        source = JAVA.read_text("utf-8")
        for token in ("SmartisaxAgentConfig.PROVIDER_MIMO", "SmartisaxAgentConfig.PROVIDER_DEEPSEEK",
                      "unknown_agent_provider_", "missing_mimo_api_key",
                      "missing_deepseek_api_key", "toLowerCase().contains(\"finish\")", "setConnectTimeout(6000)",
                      "setReadTimeout(20000)", "setFixedLengthStreamingMode", "disconnect()",
                      "provider_response_missing_choices", "provider_response_missing_message",
                      "provider_response_too_large", "128 * 1024", "limit(response, 280)"):
            self.assertIn(token, source)
        for ordered in (("body.put(\"model\"", "body.put(\"temperature\"", "body.put(\"max_tokens\"",
                         "body.put(\"response_format\""),
                        ("json.put(\"goal\"", "json.put(\"step\"", "json.put(\"maxSteps\"",
                         "json.put(\"provider\"", "json.put(\"vision\"", "json.put(\"display\"",
                         "json.put(\"systemState\"", "json.put(\"accessibilityTree\"", "json.put(\"lastResult\"",
                         "json.put(\"history\"", "json.put(\"actionSchema\"", "json.put(\"instruction\"")):
            positions = [source.index(token) for token in ordered]
            self.assertEqual(sorted(positions), positions)

    def test_task1_target_ownership_suite_and_lint_policy_are_exact(self):
        target = TARGET.read_text("utf-8"); test = JVM_TEST.read_text("utf-8")
        self.assertEqual(1, target.count("private interface SmartisaxAgentProvider"))
        self.assertEqual(1, target.count("private class SmartisaxAgentAction"))
        names = re.findall(r"@Test\s+public void\s+(\w+)\(", test)
        self.assertEqual(list(TEST_NAMES), names)
        required_coverage = (
            'assertEquals("mimo-model", body.getString("model"));',
            'assertEquals(expectedSystem(true), messages.getJSONObject(0).getString("content"));',
            'assertEquals(expectedSystem(false), messages.getJSONObject(0).getString("content"));',
            'assertEquals(stepPrompt(request, true), content.getJSONObject(0).getString("text"));',
            'assertEquals(stepPrompt(request, false), messages.getJSONObject(1).getString("content"));',
            'if (!hasCompanion && resolverType == null) return;',
            'assertNotNull("Kotlin Companion missing HostResolver seam", resolverType);',
            'assertEquals(0, resolverCalls[0]);',
            'assertEquals(1, resolverCalls[0]);',
            'assertEquals(2, resolverCalls[0]);',
            'SmartisaxAgentProviders.create("mimo_v25_vision").plan(newRequest("dns", 1, config))',
            'SmartisaxAgentProviders.create("deepseek_text").plan(newRequest("dns", 1, config))',
        )
        missing = [token for token in required_coverage if token not in test]
        self.assertEqual([], missing, "provider_characterization_coverage_missing")
        self.assertEqual(2, test.count('assertEquals(2, messages.length());'))
        self.assertEqual(2, test.count(
            'assertEquals("user", messages.getJSONObject(1).getString("role"));'))
        self.assertEqual(2, test.count(
            'SmartisaxAgentRuntime.StepRequest request = newRequest("inspect", 1, config);'))
        self.assertIn('InetAddress.getByName("127.0.0.1")', test)
        self.assertIn('"http://127.0.0.1:1/mimo"', test)
        self.assertIn('"http://127.0.0.1:1/deep"', test)
        self.assertNotIn(".invalid", test); self.assertNotIn("https://api.", test)
        root = ET.parse(BASELINE).getroot(); self.assertEqual(60, len(root.findall("issue")))
        provider = [issue for issue in root.findall("issue") if issue.attrib.get("id") == "DefaultLocale"
                    and (issue.find("location") is not None)
                    and issue.find("location").attrib.get("file", "").endswith("SmartisaxAgentProviders.java")]
        self.assertEqual(1, len(provider))
