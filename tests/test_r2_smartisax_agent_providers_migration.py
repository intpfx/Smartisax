import hashlib
import pathlib
import re
import subprocess
import unittest
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parents[1]
SRC = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
JAVA = SRC / "SmartisaxAgentProviders.java"
TARGET = SRC / "SmartisaxAgentProvider.kt"
JVM_TEST = ROOT / "apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxAgentProvidersCompatibilityTest.java"
BASELINE = ROOT / "apps/SmartisaxShell/lint-baseline.xml"
FROZEN = {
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
    def test_task2_kotlin_owner_counts_and_neighbors_are_exact(self):
        self.assertFalse(JAVA.exists(), f"deleted Java owner still present: {JAVA}")
        self.assertFalse((SRC / "SmartisaxAgentRuntime.java").exists())
        self.assertFalse((SRC / "SmartisaxAgentConfig.kt").exists())
        self.assertFalse((SRC / "SmartisaxAgentProviders.kt").exists())
        for path, expected in FROZEN.items():
            self.assertEqual(expected, hashlib.sha256(path.read_bytes()).hexdigest(), path)
        source = TARGET.read_text("utf-8")
        self.assertEqual(1, source.count("private interface SmartisaxAgentProvider"))
        self.assertEqual(1, source.count("private class SmartisaxAgentAction"))
        self.assertEqual(1, source.count("internal class SmartisaxAgentConfig private constructor("))
        self.assertEqual(1, source.count("internal object SmartisaxAgentConfigFacade"))
        self.assertEqual(1, source.count("private class SmartisaxAgentProviders private constructor()"))
        base_provider = subprocess.check_output(
            [
                "git",
                "show",
                "e92a5d4234b8053b8113f32411cadd6266b824b1:"
                "apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt",
            ],
            cwd=ROOT,
        ).decode("utf-8")
        self.assertEqual(29747, len(base_provider.encode("utf-8")))
        legacy_source = source
        for migrated, legacy in (
            ("import android.graphics.Point\n", ""),
            ("import android.os.SystemClock\n", ""),
            ("internal class SmartisaxAgentConfig private constructor(",
             "private class SmartisaxAgentConfig private constructor("),
            ("request.observation!!.jpegDataUrl()", "request.observation.jpegDataUrl()"),
            ("internal class SmartisaxScreenCapture private constructor()",
             "private class SmartisaxScreenCapture private constructor()"),
        ):
            self.assertEqual(1, legacy_source.count(migrated), migrated)
            legacy_source = legacy_source.replace(migrated, legacy, 1)
        self.assertTrue(legacy_source.startswith(base_provider))
        providers = base_provider[
            base_provider.index("private class SmartisaxAgentProviders private constructor()") :
        ]
        self.assertEqual(1, providers.count("companion object"))
        self.assertRegex(source, r"@JvmStatic\s+@Throws\(IOException::class\)\s+fun create\(id: String\?\)")
        self.assertEqual(6, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.java"))))
        self.assertEqual(5133, sum(len(path.read_text("utf-8").splitlines()) for path in (ROOT / "apps/SmartisaxShell/src").rglob("*.java")))
        self.assertEqual(26, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.kt"))))
        runtime = source[source.index("internal class SmartisaxAgentRuntime private constructor("):]
        self.assertEqual(1, runtime.count("SmartisaxAgentProviders.create("))

    def test_task2_provider_contract_and_transport_tokens_are_exact(self):
        source = TARGET.read_text("utf-8")
        for token in ("SmartisaxAgentConfig.PROVIDER_MIMO", "SmartisaxAgentConfig.PROVIDER_DEEPSEEK",
                      "unknown_agent_provider_", "missing_mimo_api_key",
                      "missing_deepseek_api_key", "lowercase(Locale.getDefault()).contains(\"finish\")",
                      "connectTimeout = 6000", "readTimeout = 20000", "setFixedLengthStreamingMode",
                      "connection?.disconnect()",
                      "provider_response_missing_choices", "provider_response_missing_message",
                      "provider_response_too_large", "128 * 1024", "limit(response, 280)",
                      "hostResolver.resolve(host)"):
            self.assertIn(token, source)
        for ordered in (("body.put(\"model\"", "body.put(\"temperature\"", "body.put(\"max_tokens\"",
                         "body.put(\"response_format\""),
                        ("json.put(\"goal\"", "json.put(\"step\"", "json.put(\"maxSteps\"",
                         "json.put(\"provider\"", "json.put(\"vision\"", "json.put(\"display\"",
                         "json.put(\"systemState\"", "json.put(\"accessibilityTree\"", "json.put(\"lastResult\"",
                         "json.put(\"history\"", "json.put(\"actionSchema\"", "json.put(\"instruction\"")):
            positions = [source.index(token) for token in ordered]
            self.assertEqual(sorted(positions), positions)

    def test_task2_target_ownership_suite_and_lint_lineage_are_exact(self):
        target = TARGET.read_text("utf-8")
        test = JVM_TEST.read_text("utf-8")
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
        self.assertNotIn(".invalid", test)
        self.assertNotIn("https://api.", test)
        root = ET.parse(BASELINE).getroot()
        self.assertEqual(60, len(root.findall("issue")))
        provider = []
        for issue in root.findall("issue"):
            location = issue.find("location")
            if (issue.attrib.get("id") == "DefaultLocale" and location is not None
                    and location.attrib.get("file", "").endswith("SmartisaxAgentProvider.kt")
                    and issue.attrib.get("errorLine1")
                    == '                    !request.goal.lowercase(Locale.getDefault()).contains("finish")'):
                provider.append((issue, location))
        self.assertEqual(1, len(provider))
        issue, location = provider[0]
        legacy_target = target.replace("import android.graphics.Point\n", "", 1)
        legacy_target = legacy_target.replace("import android.os.SystemClock\n", "", 1)
        lines = legacy_target.splitlines()
        matches = [(number, line) for number, line in enumerate(lines, 1)
                   if 'request.goal.lowercase(Locale.getDefault()).contains("finish")' in line]
        self.assertEqual(1, len(matches))
        number, line = matches[0]
        column = line.index("lowercase") + 1
        self.assertEqual(str(number), location.attrib["line"])
        self.assertEqual(str(column), location.attrib["column"])
        self.assertEqual(line, issue.attrib["errorLine1"])
        self.assertEqual(" " * (column - 1) + "~" * len("lowercase"), issue.attrib["errorLine2"])
        self.assertNotIn("SmartisaxAgentProviders.java", BASELINE.read_text("utf-8"))
