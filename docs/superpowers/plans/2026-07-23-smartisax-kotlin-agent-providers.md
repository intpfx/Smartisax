# Smartisax Kotlin Agent Providers Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use `superpowers:subagent-driven-development` to execute this plan task-by-task. Every implementation step follows `superpowers:test-driven-development`; every task uses a fresh implementer with model `gpt-5.6-sol` explicitly selected and an independent dual reviewer.

**Goal:** Freeze the complete Java-facing factory, provider-selection, prompt/envelope, response-parsing, HTTP/error, default-locale and helper contract of `SmartisaxAgentProviders`, then co-locate the private Config, Provider, Action and Providers types in the existing Kotlin provider file without changing callers or protocol behavior.

**Architecture:** Move the complete private top-level `SmartisaxAgentConfig` and its existing facade from `SmartisaxAgentConfig.kt` into `SmartisaxAgentProvider.kt`, keep the existing private Provider/Action declarations there, and append one private `SmartisaxAgentProviders` class. This is required because Kotlin file-private Config cannot be referenced from a different Kotlin file; co-location preserves the non-public JVM class and unchanged Java callers without widening it to `internal`. A private constructor plus companion `@JvmStatic @Throws(IOException::class) create(String?)` preserves the same-package Java call. Kotlin emits one outer static bridge and one Companion instance helper; tests and `javap -v` inspect those blocks separately. A private injectable resolver seam makes the DNS exception branch deterministic with `127.0.0.1` and no DNS packet. Task 1 adds a complete characterization suite for the untouched Java owner; because no production behavior is introduced, it uses the explicit characterization exception instead of manufacturing a failing test. Task 2 first proves a genuine ownership/count RED, then performs the minimal co-located Kotlin migration.

**Tech Stack:** Gradle 8.13, AGP 8.13.2, Kotlin 2.3.21, JDK 21, compileSdk 35, minSdk/targetSdk 30, Robolectric 4.16.1, JUnit 4, `org.json`, `HttpURLConnection`, loopback `ServerSocket`, Python `unittest`.

## Global Constraints

- Work only in `${HOME}/Documents/Smartisax/.worktrees/smartisax-kotlin-platform-controls` on `codex/kotlin-platform-controls`. The reviewed source base is `0c546aed2dd19bc8d17baf20cf7897b27a461bf3`; Task 1 starts from the later clean plan commit. Do not edit `main` or `origin/main`.
- Keep the real package `com.smartisax.browser`. The Phase 4 audit's isolated `com.android.shell` phrase is a documentation error contradicted by the source, Manifest and compiled ABI; do not propagate it.
- Keep versionName `0.7.19`, versionCode `70`, minSdk/targetSdk `30`, manifests, signing identity, assets, WebRTC AAR and all four packaged ABIs unchanged.
- Task 2 may modify production only in `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt` and delete only `SmartisaxAgentProviders.java` plus `SmartisaxAgentConfig.kt`. The complete Config class/facade moves byte-for-byte except imports/package into the provider file; do not change their declarations or behavior. The only additional tool edit is adding `--offline` to the existing Gradle command in `tools/r2-build-smartisax-shell-gradle.sh`; no other build-script line changes. Do not modify `SmartisaxAgentRuntime`, `SmartisaxAgentAction`, `StepRequest`, `SmartisaxScreenCapture`, `DevicePortalService`, `ShellBridge`, `SmartisaxInputController`, One Step, Accessibility, WebRTC, Projection, Activity or any other production owner.
- Keep `SmartisaxAgentProvider` and `SmartisaxAgentProviders` non-public. Do not change the private provider interface to `internal` or public, do not create a second Kotlin provider file, and do not add a caller-visible `INSTANCE` path.
- Preserve the Java call `SmartisaxAgentProviders.create(String)` returning `SmartisaxAgentProvider`, true outer static dispatch, descriptor `(Ljava/lang/String;)Lcom/smartisax/browser/SmartisaxAgentProvider;`, and declared `IOException`. The Kotlin outer remains non-public/final, so its compiler-public static bridge is still only source-accessible to the package, matching the effective accessibility of the original package-private Java class/factory. The public Companion class and its instance `create` are accepted compiler helpers, not a caller path. `SmartisaxAgentRuntime.java` must remain byte-identical and compile unchanged.
- Preserve provider IDs, exact errors, JSON insertion order, prompt text, response fallback behavior, transport settings, exception types/causes, default-locale behavior and helper boundaries. This is language equivalence, not protocol cleanup.
- Task 1 adds exactly 12 JUnit methods and exactly 3 Python methods. The machine-confirmed base is 143 JVM tests in 27 XML files and 37 Smartisax Python tests in eight modules; after Task 1 and Task 2 the exact totals are 155 JVM tests and 40 Smartisax Python tests.
- Production counts remain `11 Java / 7,617 Java lines / 25 Kotlin files` after Task 1 and become exactly `10 Java / 7,308 Java lines / 24 Kotlin files` after Task 2.
- The lint baseline currently contains exactly 60 `<issue>` elements and one provider-owned `DefaultLocale` lineage record. Final Kotlin must use `request.goal.lowercase(Locale.getDefault())`, retain Turkish/default-JVM-locale behavior, move only that record's path/source position to the final Kotlin expression, remove the deleted Java path, add no suppression and retain exactly 60 records.
- Every fenced shell block begins with `set -euo pipefail`; a block that pipes through `tee` must run with pipefail in that same shell. An expected RED command explicitly fails if tests unexpectedly pass. Shell variables use the `smartisax_` prefix and never repurpose `HOME`, `CODEX_HOME` or system-option names.
- Task 1 is an explicit characterization exception to the production TDD rule: write the complete test class, fixtures and assertions before the first run, then prove they pass against the reviewed Java owner. A missing test helper/fixture is a test compilation error, not a genuine RED, and must never be reported as one. Task 2 retains a genuine source-ownership RED before production migration.
- Do not freeze private Java provider nested-class names. Reflection of implementation helpers must resolve either a Java outer static method with a `null` receiver or the Kotlin Companion instance method with the Companion receiver, unwrap `InvocationTargetException`, and assert the original exception/cause.
- The Providers outer has exactly one private zero-argument constructor. It has no `DefaultConstructorMarker` constructor, usable public constructor, outer `INSTANCE`, default-argument bridge or caller rewrite.
- Every task records a base, generated brief, RED/characterization and GREEN logs, report and review package under `.superpowers/sdd/`. Only one implementer writes the shared worktree at a time.
- After each task, a fresh independent read-only reviewer must separately conclude `Specification compliance: APPROVED|CHANGES_REQUIRED` and `Code quality: APPROVED|CHANGES_REQUIRED`. The same implementer fixes every Critical/Important issue in a non-amended repair commit, regenerates the package and obtains re-review before the next task.
- Maintain `.superpowers/sdd/progress.md`; after compaction reconcile it with `git log --oneline 0c546ae..HEAD` and do not repeat approved work.
- Offline only. Every Gradle invocation includes `--offline`. Do not run `adb`, `fastboot`, USB/device commands, install, flash, reboot, erase, uninstall, clear-data, device screenshots, live preflight or any script that can touch a physical phone. HTTP tests bind only `127.0.0.1`; DNS failure is injected through the private resolver seam while the URL host remains `127.0.0.1`. Do not resolve `.invalid`, any public hostname or any non-loopback test host.
- Enforce 50 GiB before each task and at slice completion:

```bash
set -euo pipefail
smartisax_available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$smartisax_available_kib" -ge 52428800
```

- If the gate fails, stop Gradle and remove only the two verified regenerable build directories below; preserve `hard-rom/build/apk`, `.superpowers`, Gradle caches, sources and unrelated worktrees. Stop if the second check still fails.

```bash
set -euo pipefail
test "$PWD" = "${HOME}/Documents/Smartisax/.worktrees/smartisax-kotlin-platform-controls"
./gradlew --offline --stop || true
for smartisax_target in "$PWD/build" "$PWD/apps/SmartisaxShell/build"; do
  case "$smartisax_target" in
    "$PWD/build"|"$PWD/apps/SmartisaxShell/build") rm -rf -- "$smartisax_target" ;;
    *) exit 1 ;;
  esac
done
smartisax_available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$smartisax_available_kib" -ge 52428800
```

## Frozen Source Evidence

```text
SmartisaxAgentProviders.java    aab527b5945af38e2e10a4e768ed9d28846c4eec1d49f815fb699059d614ba39
SmartisaxAgentProvider.kt       864b5d9ea0c4f60aa7cd5f067700fe6ced360dc8a98afccaa39dfe2fa7b90f74
SmartisaxAgentConfig.kt         34c05fadb47a1acb2a884e692f59aafea1ad6726a497a9f3939776ce210f442d
SmartisaxAgentRuntime.java      9cb61ab450ddf463d856d376f85cd51712066ab98a459a185a67d205d48e208f
SmartisaxScreenCapture.java     890a169837ea5eec20e76e22122f7a1df2b4446376a1fe97df099eac430c1d89
DevicePortalService.java        7fd2bcc982e408759d97119b079521e2986d6fef32bbf81e66356d8dfaa863a3
ShellBridge.kt                  b95a18ec3dcf9799bf3160bf1ed6c85c6a950e11ccad17db733415d19ad0cee1
SmartisaxInputController.kt     0c51a676a5a4806913c45ab59ba91c76a971d69e67d3c271f4647e73134ccfe2
AndroidManifest.xml             652b6b7493038815829a2f18f7402b3f168cd3ef98f9b9603f194ceb8d90a22a
```

`SmartisaxAgentProvider.kt` is the sole modified production file; `SmartisaxAgentProviders.java` and `SmartisaxAgentConfig.kt` are deleted after their complete implementations are co-located there. The other six neighbors remain byte-identical. The Python slice test freezes all nine base hashes in Task 1 and retains the six unchanged neighbor hashes after Task 2.

## Exact Compatibility Contract

### Factory and providers

- `mimo_v25_vision` creates MiMo, reports the same ID and `needsVision=true`; `deepseek_text` and `mock` report their IDs and `needsVision=false`.
- Null and unknown IDs throw `IOException("unknown_agent_provider_" + id)`, including exact messages `unknown_agent_provider_null` and `unknown_agent_provider_other`.
- MiMo checks the key before DNS and throws `missing_mimo_api_key`; DeepSeek likewise throws `missing_deepseek_api_key`.
- Mock waits only when `stepIndex <= 1` and `goal.lowercase(Locale.getDefault())` does not contain `finish`. Wait is type `wait`, duration 500, confidence 0.8 and summary `mock first step`. Otherwise it finishes with confidence 0.9, message `Mock provider completed the task.` and summary `mock finish`.
- The Turkish fixture saves/restores `Locale.getDefault()`: under `tr-TR`, step-1 goal `FINISH` lowercases to `fınısh` and therefore waits; `FİNİSH` lowercases to `finish` and therefore finishes. This prevents accidental `Locale.ROOT` or Kotlin locale-invariant behavior.

### Prompt, envelope and parsing

- Envelope insertion order is `model`, `temperature`, `max_tokens`, `response_format`, then `messages`; values remain 0.1, 600 and `{type:"json_object"}`.
- Both message arrays put the system message before the user message. MiMo user content is an array with text first and image second; image URL is exactly `data:image/jpeg;base64,<NO_WRAP bytes>`. DeepSeek user content is the plain step-prompt string and contains no image node.
- System content keeps every sentence and ordering from the base, including strict one-object output, action schema, Accessibility `click_node`, One Step enter/exit, Settings/foreground completion, observe-before-finish and the final prohibition on shell/root/adb/fastboot/deletion/data-clear/privileged commands. Vision and non-vision differ only in their exact first capability sentence.
- Step-prompt object order is exactly `goal`, `step`, `maxSteps`, `provider`, `vision`, `display`, `systemState`, `accessibilityTree`, `lastResult`, `history`, `actionSchema`, `instruction`. Preserve `JSONObject.NULL`, optional values, original nested objects/arrays and exact instruction text.
- Response parsing requires nonempty `choices`, choice 0 `message`, prefers nonempty `message.content`, otherwise uses `tool_calls[0].function.arguments`, then delegates unchanged to `SmartisaxAgentAction.parseModelText`.
- Preserve `provider_response_missing_choices`, `provider_response_missing_message`, downstream empty/malformed action exceptions, and the current `NullPointerException` when `tool_calls[0]` is not a JSONObject. Do not repair malformed nested tool calls in this slice.

### HTTP and pure helpers

- Run `networkPreflight` before opening provider HTTP. `hostOf` uses `URL.getHost`; malformed URL maps to `provider_network_invalid_url` with cause and empty host maps to `provider_network_invalid_host`. Production resolution still delegates to `InetAddress.getByName`; the private HostResolver seam defaults to that exact delegate. Tests inject `UnknownHostException` while resolving `127.0.0.1`, then restore the system delegate in `finally`, proving `provider_network_dns_unavailable host=127.0.0.1` and the original cause without a DNS lookup. The fixture reaches this branch through real MiMo and DeepSeek `plan()` calls, and a counting resolver separately proves both missing-key branches return before resolver invocation.
- POST, `doOutput=true`, connect timeout 6000 ms, read timeout 20000 ms, headers `Authorization: Bearer <key>` and `Content-Type: application/json; charset=utf-8`, UTF-8 bytes, fixed-length streaming, closed output, 2xx input stream/non-2xx error stream and `disconnect()` in `finally` remain exact.
- Non-2xx is `provider_http_<status> <body-prefix-280>`. `UnknownHostException`, `SocketTimeoutException` and `SocketException` map respectively to DNS, timeout and network-unavailable messages while retaining causes; other `IOException` instances pass through unchanged.
- `readBody(null)==""`; UTF-8 lines concatenate without newline reinsertion; exactly 131072 characters pass, 131073 throws `provider_response_too_large`; the reader/input closes on success and failure. `limit(null,n)==""`, short/equal values remain whole and long values use exact prefix truncation.

## File and Responsibility Map

- Task 1 create: `apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxAgentProvidersCompatibilityTest.java`.
- Task 1 create, Task 2 update ownership/count expectations: `tests/test_r2_smartisax_agent_providers_migration.py`.
- Task 2 modify production: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt`.
- Task 2 delete production: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProviders.java` and `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentConfig.kt` after both implementations are present in the target.
- Task 2 update counts/ownership only: `tests/test_r2_smartisax_kotlin_migration_baseline.py`, `tests/test_r2_smartisax_platform_controls_migration.py`, `tests/test_r2_smartisax_wireless_adb_migration.py`, `tests/test_r2_smartisax_quick_controls_migration.py`, `tests/test_r2_smartisax_theme_heading_migration.py`, `tests/test_r2_smartisax_momentary_bridge_migration.py`, `tests/test_r2_smartisax_input_controller_migration.py`.
- Task 2 update provider source selection/tokens only: `tools/r2-agent0-offline-tests.py`.
- Task 2 add the mandatory flag to the existing Gradle invocation only: `tools/r2-build-smartisax-shell-gradle.sh`.
- Task 2 relocate one provider lineage record only: `apps/SmartisaxShell/lint-baseline.xml`.

## Execution and Review Loop

For Task N, generate `.superpowers/sdd/agent-providers-task-N-brief.md`, record `.superpowers/sdd/agent-providers-task-N-base.txt`, retain logs/report, and create `.superpowers/sdd/agent-providers-task-N-review.diff` with `review-package BASE HEAD`. Inspect the commit and rerun focused verification before review. The report records commits, changed files, RED/characterization and GREEN commands/results, counts/hashes/limits and an explicit no-device/no-public-network statement. Append approved evidence and both review conclusions to the ignored ledger before proceeding.

---

### Task 1: Characterize the untouched Java provider contract

**Files:**

- Create: `apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxAgentProvidersCompatibilityTest.java`
- Create: `tests/test_r2_smartisax_agent_providers_migration.py`

**Interfaces:**

- Consumes the reviewed Java providers and existing Kotlin interface/action/config without production changes.
- Uses package `com.smartisax.browser`, reflection only for private helpers/config construction, and a test-owned `ServerSocket` bound to `127.0.0.1`; no dependency or production seam is added.
- Produces exactly 12 JUnit characterizations and exactly 3 Python source/ownership tests.

- [ ] **Step 1: Preflight, record base and generate the task brief**

```bash
set -euo pipefail
test "$PWD" = "${HOME}/Documents/Smartisax/.worktrees/smartisax-kotlin-platform-controls"
test "$(git branch --show-current)" = "codex/kotlin-platform-controls"
test "$(git rev-parse 0c546aed2dd19bc8d17baf20cf7897b27a461bf3)" = "0c546aed2dd19bc8d17baf20cf7897b27a461bf3"
test "$(git diff --name-only 0c546aed2dd19bc8d17baf20cf7897b27a461bf3..HEAD)" = "docs/superpowers/plans/2026-07-23-smartisax-kotlin-agent-providers.md"
test -z "$(git status --porcelain)"
smartisax_available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$smartisax_available_kib" -ge 52428800
git rev-parse HEAD | tee .superpowers/sdd/agent-providers-task-1-base.txt
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/task-brief \
  docs/superpowers/plans/2026-07-23-smartisax-kotlin-agent-providers.md 1 \
  .superpowers/sdd/agent-providers-task-1-brief.md
```

- [ ] **Step 2: Add the complete Java characterization file before its first run**

Task 1 changes no production code, so use the approved characterization exception: create the whole file below, including all fixtures and exactly 12 `@Test` methods, before running it. Do not manufacture a missing-fixture compilation failure and do not call this step RED.

Review-driven Task 1 repair keeps the method totals fixed while strengthening the two loopback envelope assertions and the future Kotlin resolver seam contract. The legacy Java owner may skip injected DNS only when it has neither `Companion` nor `HostResolver`; a Kotlin shape without the seam must fail, and an available seam is exercised through real provider `plan()` calls.

```java
package com.smartisax.browser;

import static org.junit.Assert.*;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public final class SmartisaxAgentProvidersCompatibilityTest {
    private static final Class<?> OWNER = SmartisaxAgentProviders.class;
    private static final String[] TEST_NAMES = {
            "factoryAbiAndNonPublicTypesStayJavaCompatible",
            "factorySelectionVisionAndUnknownErrorsStayExact",
            "missingKeysAndMockBranchesPreserveExactDefaultLocaleBehavior",
            "chatEnvelopeAndSystemMessagesPreserveExactTextAndOrder",
            "stepPromptPreservesFieldOrderNullsAndInstructionText",
            "mimoLoopbackRequestPreservesHeadersMultipartEnvelopeAndResponse",
            "deepSeekLoopbackRequestPreservesHeadersTextEnvelopeAndResponse",
            "chatResponsePrefersContentThenFallsBackToToolArguments",
            "chatResponseMissingMalformedAndNestedToolCallFailuresStayExact",
            "httpTransportPreservesSuccessHttpFailureTruncationAndDisconnectPaths",
            "networkFailuresPreserveInvalidUrlHostDnsSocketTimeoutMessagesAndCauses",
            "readBodyAndLimitPreserveUtf8LineCloseAndExactSizeBoundaries",
    };

    @Test public void factoryAbiAndNonPublicTypesStayJavaCompatible() throws Exception {
        assertFalse(Modifier.isPublic(OWNER.getModifiers()));
        assertTrue(Modifier.isFinal(OWNER.getModifiers()));
        assertEquals(1, OWNER.getDeclaredConstructors().length);
        Constructor<?> real = OWNER.getDeclaredConstructor();
        assertTrue(Modifier.isPrivate(real.getModifiers()));
        List<Method> outerCreate = methodsNamed(OWNER, "create");
        assertEquals(1, outerCreate.size());
        Method create = outerCreate.get(0);
        assertTrue(Modifier.isStatic(create.getModifiers()));
        assertFalse(Modifier.isPrivate(create.getModifiers()));
        assertEquals(SmartisaxAgentProvider.class, create.getReturnType());
        assertArrayEquals(new Class<?>[]{String.class}, create.getParameterTypes());
        assertArrayEquals(new Class<?>[]{IOException.class}, create.getExceptionTypes());
        assertFalse(Modifier.isPublic(SmartisaxAgentProvider.class.getModifiers()));
        assertEquals(Arrays.asList("id", "needsVision", "plan"),
                sortedMethodNames(SmartisaxAgentProvider.class));
        assertArrayEquals(new Class<?>[]{Exception.class},
                SmartisaxAgentProvider.class.getDeclaredMethod("plan",
                        SmartisaxAgentRuntime.StepRequest.class).getExceptionTypes());
        assertNoField(OWNER, "INSTANCE");
    }

    @Test public void factorySelectionVisionAndUnknownErrorsStayExact() throws Throwable {
        SmartisaxAgentProvider mimo = SmartisaxAgentProviders.create("mimo_v25_vision");
        SmartisaxAgentProvider deep = SmartisaxAgentProviders.create("deepseek_text");
        SmartisaxAgentProvider mock = SmartisaxAgentProviders.create("mock");
        assertEquals("mimo_v25_vision", mimo.id()); assertTrue(mimo.needsVision());
        assertEquals("deepseek_text", deep.id()); assertFalse(deep.needsVision());
        assertEquals("mock", mock.id()); assertFalse(mock.needsVision());
        assertEquals("unknown_agent_provider_null",
                expectThrows(IOException.class, () -> SmartisaxAgentProviders.create(null)).getMessage());
        assertEquals("unknown_agent_provider_other",
                expectThrows(IOException.class, () -> SmartisaxAgentProviders.create("other")).getMessage());
    }

    @Test public void missingKeysAndMockBranchesPreserveExactDefaultLocaleBehavior() throws Throwable {
        SmartisaxAgentConfig empty = newConfig("", "", "http://127.0.0.1:1/mimo",
                "http://127.0.0.1:1/deep", "mimo-model", "deep-model");
        assertMissingKeysBeforeResolver(empty);
        SmartisaxAgentProvider mock = SmartisaxAgentProviders.create("mock");
        assertWait(mock.plan(newRequest("continue", 1, empty)));
        assertFinish(mock.plan(newRequest("continue", 2, empty)));
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            assertWait(mock.plan(newRequest("FINISH", 1, empty)));
            assertFinish(mock.plan(newRequest("FİNİSH", 1, empty)));
        } finally { Locale.setDefault(previous); }
        assertEquals(previous, Locale.getDefault());
    }

    @Test public void chatEnvelopeAndSystemMessagesPreserveExactTextAndOrder() throws Throwable {
        JSONObject envelope = (JSONObject) invokeImplementation("chatEnvelope",
                new Class<?>[]{String.class}, "model-x");
        assertEquals(Arrays.asList("model", "temperature", "max_tokens", "response_format"), keys(envelope));
        assertEquals("model-x", envelope.getString("model"));
        assertEquals(0.1d, envelope.getDouble("temperature"), 0.0d);
        assertEquals(600, envelope.getInt("max_tokens"));
        assertEquals("json_object", envelope.getJSONObject("response_format").getString("type"));
        JSONObject vision = (JSONObject) invokeImplementation("systemMessage", new Class<?>[]{boolean.class}, true);
        JSONObject text = (JSONObject) invokeImplementation("systemMessage", new Class<?>[]{boolean.class}, false);
        assertEquals(Arrays.asList("role", "content"), keys(vision));
        assertEquals("system", vision.getString("role"));
        assertEquals(expectedSystem(true), vision.getString("content"));
        assertEquals(expectedSystem(false), text.getString("content"));
    }

    @Test public void stepPromptPreservesFieldOrderNullsAndInstructionText() throws Throwable {
        SmartisaxAgentConfig config = newConfig("m", "d", "http://127.0.0.1:1/m", "http://127.0.0.1:1/d",
                "mm", "dd");
        SmartisaxAgentRuntime.StepRequest request = newRequest("goal", 3, config);
        JSONObject vision = new JSONObject((String) invokeImplementation("stepPrompt",
                new Class<?>[]{SmartisaxAgentRuntime.StepRequest.class, boolean.class}, request, true));
        assertEquals(Arrays.asList("goal", "step", "maxSteps", "provider", "vision", "display",
                "systemState", "accessibilityTree", "lastResult", "history", "actionSchema", "instruction"), keys(vision));
        assertEquals("goal", vision.getString("goal")); assertEquals(3, vision.getInt("step"));
        assertEquals(5, vision.getInt("maxSteps")); assertEquals("mock", vision.getString("provider"));
        assertEquals("screenshot_attached", vision.getString("vision"));
        assertTrue(vision.getJSONObject("display").isNull("optional"));
        assertEquals("last", vision.getString("lastResult"));
        assertEquals(expectedInstruction(), vision.getString("instruction"));
        JSONObject noVision = new JSONObject((String) invokeImplementation("stepPrompt",
                new Class<?>[]{SmartisaxAgentRuntime.StepRequest.class, boolean.class}, request, false));
        assertEquals("not_available", noVision.getString("vision"));
    }

    @Test public void mimoLoopbackRequestPreservesHeadersMultipartEnvelopeAndResponse() throws Throwable {
        try (LoopbackHttpServer server = LoopbackHttpServer.respond(200, chatResponse("finish"))) {
            SmartisaxAgentConfig config = newConfig("mimo-key", "", server.url("/v1/chat/completions"),
                    server.url("/deep"), "mimo-model", "deep-model");
            SmartisaxAgentRuntime.StepRequest request = newRequest("inspect", 1, config);
            SmartisaxAgentAction action = SmartisaxAgentProviders.create("mimo_v25_vision")
                    .plan(request);
            assertFinish(action);
            RecordedRequest recorded = server.awaitRequest();
            assertEquals("POST /v1/chat/completions HTTP/1.1", recorded.requestLine);
            assertEquals("Bearer mimo-key", recorded.headers.get("authorization"));
            assertEquals("application/json; charset=utf-8", recorded.headers.get("content-type"));
            assertEquals(recorded.body.getBytes(StandardCharsets.UTF_8).length,
                    Integer.parseInt(recorded.headers.get("content-length")));
            JSONObject body = new JSONObject(recorded.body);
            assertEquals(Arrays.asList("model", "temperature", "max_tokens", "response_format", "messages"), keys(body));
            assertEquals("mimo-model", body.getString("model"));
            JSONArray messages = body.getJSONArray("messages");
            assertEquals(2, messages.length());
            assertEquals("system", messages.getJSONObject(0).getString("role"));
            assertEquals(expectedSystem(true), messages.getJSONObject(0).getString("content"));
            assertEquals("user", messages.getJSONObject(1).getString("role"));
            JSONArray content = messages.getJSONObject(1).getJSONArray("content");
            assertEquals(2, content.length());
            assertEquals("text", content.getJSONObject(0).getString("type"));
            assertEquals(stepPrompt(request, true), content.getJSONObject(0).getString("text"));
            assertEquals("image_url", content.getJSONObject(1).getString("type"));
            assertEquals("data:image/jpeg;base64,AQID",
                    content.getJSONObject(1).getJSONObject("image_url").getString("url"));
            server.awaitClientClose();
        }
    }

    @Test public void deepSeekLoopbackRequestPreservesHeadersTextEnvelopeAndResponse() throws Throwable {
        try (LoopbackHttpServer server = LoopbackHttpServer.respond(200, chatResponse("finish"))) {
            SmartisaxAgentConfig config = newConfig("", "deep-key", server.url("/mimo"),
                    server.url("/api"), "mimo-model", "deep-model");
            SmartisaxAgentRuntime.StepRequest request = newRequest("inspect", 1, config);
            assertFinish(SmartisaxAgentProviders.create("deepseek_text").plan(request));
            RecordedRequest recorded = server.awaitRequest();
            assertEquals("POST /api/chat/completions HTTP/1.1", recorded.requestLine);
            assertEquals("Bearer deep-key", recorded.headers.get("authorization"));
            JSONObject body = new JSONObject(recorded.body);
            assertEquals("deep-model", body.getString("model"));
            JSONArray messages = body.getJSONArray("messages");
            assertEquals(2, messages.length());
            assertEquals("system", messages.getJSONObject(0).getString("role"));
            assertEquals(expectedSystem(false), messages.getJSONObject(0).getString("content"));
            assertEquals("user", messages.getJSONObject(1).getString("role"));
            assertTrue(messages.getJSONObject(1).get("content") instanceof String);
            assertEquals(stepPrompt(request, false), messages.getJSONObject(1).getString("content"));
            assertFalse(recorded.body.contains("image_url"));
            server.awaitClientClose();
        }
    }

    @Test public void chatResponsePrefersContentThenFallsBackToToolArguments() throws Throwable {
        String content = "{\"type\":\"finish\",\"message\":\"content\",\"summary\":\"c\",\"confidence\":0.8}";
        String tool = "{\"type\":\"wait\",\"durationMs\":500,\"summary\":\"tool\",\"confidence\":0.7}";
        JSONObject message = new JSONObject().put("content", content).put("tool_calls", new JSONArray().put(
                new JSONObject().put("function", new JSONObject().put("arguments", tool))));
        SmartisaxAgentAction preferred = parseChat(new JSONObject().put("choices", new JSONArray().put(
                new JSONObject().put("message", message))).toString());
        assertEquals("finish", preferred.type); assertEquals("content", preferred.message);
        message.put("content", "");
        SmartisaxAgentAction fallback = parseChat(new JSONObject().put("choices", new JSONArray().put(
                new JSONObject().put("message", message))).toString());
        assertEquals("wait", fallback.type); assertEquals(500, fallback.durationMs);
        assertEquals(0.7d, fallback.confidence, 0.0d); assertEquals("tool", fallback.summary);
    }

    @Test public void chatResponseMissingMalformedAndNestedToolCallFailuresStayExact() throws Throwable {
        expectThrows(JSONException.class, () -> parseChat("not-json"));
        assertEquals("provider_response_missing_choices", expectThrows(IOException.class,
                () -> parseChat("{\"choices\":[]}" )).getMessage());
        assertEquals("provider_response_missing_message", expectThrows(IOException.class,
                () -> parseChat("{\"choices\":[{}]}" )).getMessage());
        assertEquals("model_response_missing_json_object", expectThrows(IOException.class,
                () -> parseChat("{\"choices\":[{\"message\":{\"content\":\"\"}}]}" )).getMessage());
        assertEquals("model_response_missing_json_object", expectThrows(IOException.class,
                () -> parseChat("{\"choices\":[{\"message\":{\"content\":\"plain\"}}]}" )).getMessage());
        expectThrows(NullPointerException.class, () -> parseChat(
                "{\"choices\":[{\"message\":{\"content\":\"\",\"tool_calls\":[\"bad\"]}}]}"));
    }

    @Test public void httpTransportPreservesSuccessHttpFailureTruncationAndDisconnectPaths() throws Throwable {
        try (LoopbackHttpServer server = LoopbackHttpServer.respond(200, "ok")) {
            assertEquals("ok", postJson(server.url("/ok"), "k", new JSONObject().put("x", "✓")));
            assertTrue(server.awaitRequest().body.contains("✓")); server.awaitClientClose();
        }
        String longBody = repeat('x', 300);
        try (LoopbackHttpServer server = LoopbackHttpServer.respond(500, longBody)) {
            IOException error = expectThrows(IOException.class,
                    () -> postJson(server.url("/fail"), "k", new JSONObject()));
            assertEquals("provider_http_500 " + repeat('x', 280), error.getMessage());
            server.awaitClientClose();
        }
        try (LoopbackHttpServer server = LoopbackHttpServer.respond(200, repeat('z', 131073))) {
            assertEquals("provider_response_too_large", expectThrows(IOException.class,
                    () -> postJson(server.url("/large"), "k", new JSONObject())).getMessage());
            server.awaitClientClose();
        }
    }

    @Test public void networkFailuresPreserveInvalidUrlHostDnsSocketTimeoutMessagesAndCauses() throws Throwable {
        IOException invalid = expectThrows(IOException.class,
                () -> invokeImplementation("hostOf", new Class<?>[]{String.class}, "not a url"));
        assertEquals("provider_network_invalid_url", invalid.getMessage()); assertNotNull(invalid.getCause());
        assertEquals("provider_network_invalid_host", expectThrows(IOException.class,
                () -> invokeImplementation("networkPreflight", new Class<?>[]{String.class}, "file:/empty")).getMessage());
        assertInjectedDnsFailureIfSupported();
        int closedPort; try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            closedPort = socket.getLocalPort();
        }
        IOException refused = expectThrows(IOException.class,
                () -> postJson("http://127.0.0.1:" + closedPort + "/", "k", new JSONObject()));
        assertTrue(refused.getCause() instanceof SocketException);
        assertEquals("provider_network_unavailable host=127.0.0.1 error="
                + limit(refused.getCause().getMessage(), 120), refused.getMessage());
        try (LoopbackHttpServer server = LoopbackHttpServer.hang()) {
            long started = System.nanoTime();
            IOException timeout = expectThrows(IOException.class,
                    () -> postJson(server.url("/hang"), "k", new JSONObject()));
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
            assertEquals("provider_request_timeout host=127.0.0.1", timeout.getMessage());
            assertTrue(timeout.getCause() instanceof SocketTimeoutException);
            assertTrue("elapsed=" + elapsedMs, elapsedMs >= 19000 && elapsedMs < 30000);
            server.awaitClientClose();
        }
    }

    @Test public void readBodyAndLimitPreserveUtf8LineCloseAndExactSizeBoundaries() throws Throwable {
        assertEquals("", invokeImplementation("readBody", new Class<?>[]{InputStream.class}, new Object[]{null}));
        CloseTrackingInputStream utf8 = new CloseTrackingInputStream("你\n好".getBytes(StandardCharsets.UTF_8));
        assertEquals("你好", invokeImplementation("readBody", new Class<?>[]{InputStream.class}, utf8));
        assertTrue(utf8.closed);
        CloseTrackingInputStream exact = new CloseTrackingInputStream(repeat('a', 131072).getBytes(StandardCharsets.UTF_8));
        assertEquals(131072, ((String) invokeImplementation("readBody", new Class<?>[]{InputStream.class}, exact)).length());
        assertTrue(exact.closed);
        CloseTrackingInputStream tooLarge = new CloseTrackingInputStream(repeat('a', 131073).getBytes(StandardCharsets.UTF_8));
        assertEquals("provider_response_too_large", expectThrows(IOException.class,
                () -> invokeImplementation("readBody", new Class<?>[]{InputStream.class}, tooLarge)).getMessage());
        assertTrue(tooLarge.closed);
        assertEquals("", limit(null, 3)); assertEquals("ab", limit("ab", 3));
        assertEquals("abc", limit("abc", 3)); assertEquals("abc", limit("abcd", 3));
    }

    private static SmartisaxAgentConfig newConfig(String mimoKey, String deepKey, String mimoUrl,
            String deepBase, String mimoModel, String deepModel) throws Exception {
        Constructor<SmartisaxAgentConfig> constructor = SmartisaxAgentConfig.class.getDeclaredConstructor(
                String.class, String.class, String.class, String.class, String.class, String.class, String.class);
        constructor.setAccessible(true);
        return constructor.newInstance("mock", mimoKey, deepKey, mimoUrl, deepBase, mimoModel, deepModel);
    }

    private static SmartisaxAgentRuntime.StepRequest newRequest(String goal, int step,
            SmartisaxAgentConfig config) throws JSONException {
        JSONObject display = new JSONObject().put("width", 1080).put("height", 2400)
                .put("optional", JSONObject.NULL);
        JSONObject state = new JSONObject().put("foreground", new JSONObject().put("package", "com.smartisax.browser"));
        JSONObject tree = new JSONObject().put("nodes", new JSONArray());
        JSONArray history = new JSONArray().put(new JSONObject().put("type", "wait"));
        SmartisaxScreenCapture.AgentObservation observation = new SmartisaxScreenCapture.AgentObservation(
                1080, 2400, 540, 1200, 0, new byte[]{1, 2, 3}, new byte[]{4, 5, 6});
        return new SmartisaxAgentRuntime.StepRequest(goal, step, "mock", config, observation,
                display, state, tree, history, "last");
    }

    private static Object invokeImplementation(String name, Class<?>[] types, Object... arguments) throws Throwable {
        Method method; Object receiver;
        try {
            method = OWNER.getDeclaredMethod(name, types); receiver = null;
        } catch (NoSuchMethodException missingOuter) {
            Field field = OWNER.getDeclaredField("Companion"); field.setAccessible(true);
            receiver = field.get(null); method = receiver.getClass().getDeclaredMethod(name, types);
        }
        method.setAccessible(true);
        try { return method.invoke(receiver, arguments); }
        catch (InvocationTargetException wrapped) { throw wrapped.getCause(); }
    }

    private static SmartisaxAgentAction parseChat(String response) throws Throwable {
        return (SmartisaxAgentAction) invokeImplementation("actionFromChatResponse",
                new Class<?>[]{String.class}, response);
    }
    private static String postJson(String url, String key, JSONObject body) throws Throwable {
        return (String) invokeImplementation("postJson",
                new Class<?>[]{String.class, String.class, JSONObject.class}, url, key, body);
    }
    private static String stepPrompt(SmartisaxAgentRuntime.StepRequest request, boolean hasVision) throws Throwable {
        return (String) invokeImplementation("stepPrompt",
                new Class<?>[]{SmartisaxAgentRuntime.StepRequest.class, boolean.class}, request, hasVision);
    }
    private static String limit(String value, int maximum) throws Throwable {
        return (String) invokeImplementation("limit", new Class<?>[]{String.class, int.class}, value, maximum);
    }
    private static void assertMissingKeysBeforeResolver(SmartisaxAgentConfig empty) throws Throwable {
        Class<?> resolverType = hostResolverType();
        boolean hasCompanion = hasDeclaredField(OWNER, "Companion");
        if (!hasCompanion && resolverType == null) {
            assertMissingKeyErrors(empty);
            return;
        }
        assertNotNull("Kotlin Companion missing HostResolver seam", resolverType);
        int[] resolverCalls = {0};
        Object resolver = Proxy.newProxyInstance(resolverType.getClassLoader(), new Class<?>[]{resolverType},
                (proxy, method, arguments) -> {
                    if (method.getName().equals("resolve")) resolverCalls[0] += 1;
                    if (method.getName().equals("toString")) return "CountingHostResolver";
                    return null;
                });
        invokeImplementation("setHostResolverForTests", new Class<?>[]{resolverType}, resolver);
        try {
            assertMissingKeyErrors(empty);
            assertEquals(0, resolverCalls[0]);
        } finally {
            invokeImplementation("setHostResolverForTests", new Class<?>[]{resolverType}, new Object[]{null});
        }
    }
    private static void assertMissingKeyErrors(SmartisaxAgentConfig empty) throws Throwable {
        assertEquals("missing_mimo_api_key", expectThrows(IOException.class,
                () -> SmartisaxAgentProviders.create("mimo_v25_vision").plan(newRequest("x", 1, empty))).getMessage());
        assertEquals("missing_deepseek_api_key", expectThrows(IOException.class,
                () -> SmartisaxAgentProviders.create("deepseek_text").plan(newRequest("x", 1, empty))).getMessage());
    }
    private static void assertInjectedDnsFailureIfSupported() throws Throwable {
        Class<?> resolverType = hostResolverType();
        boolean hasCompanion = hasDeclaredField(OWNER, "Companion");
        if (!hasCompanion && resolverType == null) return;
        assertNotNull("Kotlin Companion missing HostResolver seam", resolverType);
        int[] resolverCalls = {0};
        Object resolver = Proxy.newProxyInstance(resolverType.getClassLoader(), new Class<?>[]{resolverType},
                (proxy, method, arguments) -> {
                    if (method.getName().equals("resolve")) {
                        resolverCalls[0] += 1;
                        throw new UnknownHostException("injected_test_dns_" + resolverCalls[0]);
                    }
                    if (method.getName().equals("toString")) return "InjectedHostResolver";
                    return null;
                });
        invokeImplementation("setHostResolverForTests", new Class<?>[]{resolverType}, resolver);
        try {
            SmartisaxAgentConfig config = newConfig("mimo-key", "deep-key",
                    "http://127.0.0.1:1/mimo", "http://127.0.0.1:1/deep",
                    "mimo-model", "deep-model");
            IOException mimo = expectThrows(IOException.class, () ->
                    SmartisaxAgentProviders.create("mimo_v25_vision").plan(newRequest("dns", 1, config)));
            assertDnsFailure(mimo, "injected_test_dns_1");
            assertEquals(1, resolverCalls[0]);
            IOException deepSeek = expectThrows(IOException.class, () ->
                    SmartisaxAgentProviders.create("deepseek_text").plan(newRequest("dns", 1, config)));
            assertDnsFailure(deepSeek, "injected_test_dns_2");
            assertEquals(2, resolverCalls[0]);
        } finally {
            invokeImplementation("setHostResolverForTests", new Class<?>[]{resolverType}, new Object[]{null});
        }
    }
    private static void assertDnsFailure(IOException error, String causeMessage) {
        assertEquals("provider_network_dns_unavailable host=127.0.0.1", error.getMessage());
        assertTrue(error.getCause() instanceof UnknownHostException);
        assertEquals(causeMessage, error.getCause().getMessage());
    }
    private static Class<?> hostResolverType() {
        for (Class<?> nested : OWNER.getDeclaredClasses()) {
            if (nested.getSimpleName().equals("HostResolver")) return nested;
        }
        return null;
    }
    private static boolean hasDeclaredField(Class<?> type, String name) {
        try { type.getDeclaredField(name); return true; }
        catch (NoSuchFieldException expected) { return false; }
    }
    private static void assertWait(SmartisaxAgentAction action) {
        assertEquals("wait", action.type); assertEquals(500, action.durationMs);
        assertEquals(0.8d, action.confidence, 0.0d); assertEquals("mock first step", action.summary);
    }
    private static void assertFinish(SmartisaxAgentAction action) {
        assertEquals("finish", action.type); assertEquals(0.9d, action.confidence, 0.0d);
        assertEquals("Mock provider completed the task.", action.message); assertEquals("mock finish", action.summary);
    }
    private static List<String> keys(JSONObject json) { List<String> result = new ArrayList<>();
        json.keys().forEachRemaining(result::add); return result; }
    private static List<Method> methodsNamed(Class<?> type, String name) { List<Method> result = new ArrayList<>();
        for (Method method : type.getDeclaredMethods()) if (method.getName().equals(name)) result.add(method); return result; }
    private static List<String> sortedMethodNames(Class<?> type) { List<String> result = new ArrayList<>();
        for (Method method : type.getDeclaredMethods()) result.add(method.getName()); Collections.sort(result); return result; }
    private static void assertNoField(Class<?> type, String name) { try { type.getDeclaredField(name); fail(name); }
        catch (NoSuchFieldException expected) { } }
    private static String repeat(char value, int count) { char[] chars = new char[count]; Arrays.fill(chars, value); return new String(chars); }
    private static String chatResponse(String type) throws JSONException { String action = new JSONObject()
        .put("type", type).put("message", "Mock provider completed the task.")
        .put("summary", "mock finish").put("confidence", 0.9d).toString();
        return new JSONObject().put("choices", new JSONArray().put(new JSONObject().put("message",
                new JSONObject().put("content", action)))).toString(); }
    private static <T extends Throwable> T expectThrows(Class<T> type, ThrowingRunnable work) throws Throwable {
        try { work.run(); } catch (Throwable error) { assertTrue(error.toString(), type.isInstance(error)); return type.cast(error); }
        fail("expected " + type.getName()); return null;
    }
    private interface ThrowingRunnable { void run() throws Throwable; }

    private static String expectedSystem(boolean vision) {
        String capability = vision ? "You can inspect the attached phone screenshot directly."
                : "You cannot see the screen image. If the next action requires visual context, return ask_user.";
        return "You are Smartisax Agent running on a Smartisan R2 phone. " + capability
                + " Return exactly one strict JSON object and no markdown. Allowed action schema: "
                + SmartisaxAgentAction.schemaText() + ". If accessibilityTree has a suitable enabled clickable node, prefer click_node with that nodeId over tap. "
                + "Only use tap when no reliable accessibility node exists for the target. Coordinates are normalized integers from 0 to 10000 over the whole phone screen. "
                + "When tapping a visible icon or control, choose the visual center of that target. Avoid tap y coordinates in the top or bottom 10 percent unless the goal explicitly targets a system edge. "
                + "Use one_step with operation enter to open Smartisan One Step/right sidebar; use one_step with operation exit to close it. Prefer this semantic action over guessing edge swipes. "
                + "If systemState.oneStep.visible is true and the goal does not need One Step, exit it before normal app taps. Smartisax Shell may be the phone HOME app; if foreground.isSmartisaxShell is true, pressing HOME can keep the same Shell screen. "
                + "If foreground.isSettings is true for a Settings goal, the target app is already visible and finish is allowed. For goals that open the Settings app from Smartisax Shell, use a Settings accessibility node if present; otherwise use one_step enter and then tap the gear-shaped Settings icon in the One Step top app strip. "
                + "After any tap, swipe, key, one_step, or click_node action, wait for the next screenshot observation before returning finish, unless the latest foreground/accessibility state already confirms the target app is visible. "
                + "Never request shell, root, adb, fastboot, file deletion, data clearing, or privileged commands.";
    }
    private static String expectedInstruction() {
        return "Choose exactly one safe next action. Prefer finish when the goal is already satisfied. Prefer click_node for enabled clickable accessibilityTree.nodes that match the intended target. "
                + "Use tap only when the target has no reliable accessibility node. Use one_step enter/exit for Smartisan One Step mode instead of inventing screen-edge coordinates. "
                + "If systemState.oneStep.visible=true and the goal is unrelated to One Step, use one_step exit first. If the goal is to open Settings and foreground.isSmartisaxShell=true, do not press HOME repeatedly; "
                + "if foreground.isSettings=true, return finish. use a Settings accessibility node if present, otherwise enter One Step and tap the gear-shaped Settings icon in the top app strip. "
                + "If history shows key(HOME) with postActionCheck.screenChanged=false, never return HOME again. If history shows a tap/swipe/key/one_step/click_node action without postActionCheck.screenChanged=true, do not finish; "
                + "try a better grounded action or ask_user, unless systemState.foreground or accessibilityTree confirms the target app is already visible. Use ask_user when the safe next step is ambiguous.";
    }

    private static final class CloseTrackingInputStream extends ByteArrayInputStream {
        boolean closed; CloseTrackingInputStream(byte[] bytes) { super(bytes); }
        @Override public void close() throws IOException { closed = true; super.close(); }
    }
    private static final class RecordedRequest {
        final String requestLine; final Map<String, String> headers; final String body;
        RecordedRequest(String line, Map<String, String> headers, String body) {
            this.requestLine = line; this.headers = headers; this.body = body;
        }
    }
    private static final class LoopbackHttpServer implements AutoCloseable {
        private final ServerSocket server; private final boolean hang; private final int status; private final byte[] response;
        private final CountDownLatch requestReady = new CountDownLatch(1); private final CountDownLatch clientClosed = new CountDownLatch(1);
        private final Thread worker; private volatile Socket active; private volatile RecordedRequest request; private volatile Throwable failure;
        static LoopbackHttpServer respond(int status, String body) throws IOException { return new LoopbackHttpServer(false, status, body); }
        static LoopbackHttpServer hang() throws IOException { return new LoopbackHttpServer(true, 0, ""); }
        private LoopbackHttpServer(boolean hang, int status, String body) throws IOException {
            this.hang = hang; this.status = status; this.response = body.getBytes(StandardCharsets.UTF_8);
            this.server = new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"));
            this.worker = new Thread(this::serve, "SmartisaxAgentProvidersLoopback"); worker.setDaemon(true); worker.start();
        }
        String url(String path) { return "http://127.0.0.1:" + server.getLocalPort() + path; }
        RecordedRequest awaitRequest() throws Exception { assertTrue(requestReady.await(5, TimeUnit.SECONDS));
            if (failure != null) throw new AssertionError(failure); return request; }
        void awaitClientClose() throws Exception { assertTrue(clientClosed.await(5, TimeUnit.SECONDS));
            if (failure != null) throw new AssertionError(failure); }
        private void serve() {
            try (Socket socket = server.accept()) {
                active = socket; BufferedInputStream input = new BufferedInputStream(socket.getInputStream());
                String line = readLine(input); LinkedHashMap<String, String> headers = new LinkedHashMap<>();
                String header; while (!(header = readLine(input)).isEmpty()) { int colon = header.indexOf(':');
                    headers.put(header.substring(0, colon).trim().toLowerCase(Locale.ROOT), header.substring(colon + 1).trim()); }
                int length = Integer.parseInt(headers.getOrDefault("content-length", "0")); byte[] body = new byte[length];
                int offset = 0; while (offset < length) { int read = input.read(body, offset, length - offset); if (read < 0) throw new IOException("short request"); offset += read; }
                request = new RecordedRequest(line, headers, new String(body, StandardCharsets.UTF_8)); requestReady.countDown();
                if (!hang) { OutputStream output = socket.getOutputStream(); String reason = status >= 200 && status < 300 ? "OK" : "ERROR";
                    output.write(("HTTP/1.1 " + status + " " + reason + "\r\nContent-Length: " + response.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                    output.write(response); output.flush(); socket.shutdownOutput(); }
                while (input.read() != -1) { } clientClosed.countDown();
            } catch (Throwable error) { if (!server.isClosed()) failure = error; requestReady.countDown(); clientClosed.countDown(); }
        }
        private static String readLine(InputStream input) throws IOException { ByteArrayOutputStream out = new ByteArrayOutputStream();
            int previous = -1; for (;;) { int value = input.read(); if (value < 0) throw new IOException("eof");
                if (previous == '\r' && value == '\n') { byte[] bytes = out.toByteArray(); return new String(bytes, 0, Math.max(0, bytes.length - 1), StandardCharsets.US_ASCII); }
                out.write(value); previous = value; } }
        @Override public void close() throws Exception { server.close(); Socket socket = active; if (socket != null) socket.close();
            worker.join(3000); assertFalse("loopback worker leaked", worker.isAlive()); }
    }
}
```

- [ ] **Step 3: Add the complete three-method Python characterization module**

Create `tests/test_r2_smartisax_agent_providers_migration.py` with exactly the following three test methods. The `TEST_NAMES` tuple must match the Java fixture above exactly.

```python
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
```

- [ ] **Step 4: Run the complete characterization once and record honest GREEN evidence**

The first run occurs only after both complete files exist. It is characterization GREEN, not RED; any compile/setup failure must be fixed in the test fixture and rerun without changing production.

- [ ] **Step 5: Run characterization GREEN and the complete baseline**

```bash
set -euo pipefail
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
bash -euo pipefail -c '{
  python3 -m unittest tests.test_r2_smartisax_agent_providers_migration -v &&
  python3 -m unittest discover -s tests -p "test_r2_smartisax_*.py" -v &&
  ./gradlew --offline --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
    --tests com.smartisax.browser.SmartisaxAgentProvidersCompatibilityTest &&
  ./gradlew --offline --no-daemon :apps:SmartisaxShell:testDebugUnitTest --rerun-tasks &&
  ./gradlew --offline --no-daemon :apps:SmartisaxShell:lintDebug --rerun-tasks
} 2>&1 | tee .superpowers/sdd/agent-providers-task-1-characterization.log'
cp apps/SmartisaxShell/build/reports/lint-results-debug.xml \
  .superpowers/sdd/agent-providers-task-1-lint-results.xml
test -s .superpowers/sdd/agent-providers-task-1-lint-results.xml
python3 - <<'PY'
import pathlib, xml.etree.ElementTree as ET
files = list(pathlib.Path('apps/SmartisaxShell/build/test-results/testDebugUnitTest').glob('TEST-*.xml'))
assert len(files) == 28, len(files)
roots = [ET.parse(path).getroot() for path in files]
assert sum(int(root.attrib['tests']) for root in roots) == 155
assert sum(int(root.attrib['failures']) + int(root.attrib['errors']) for root in roots) == 0
PY
```

Expected: new 3/3 Python, full 40/40 Smartisax Python, focused 12/12 JVM and full 155/155 JVM; production remains 11/7617/25.

- [ ] **Step 6: Commit, report, package and obtain independent dual approval**

```bash
set -euo pipefail
git add \
  apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxAgentProvidersCompatibilityTest.java \
  tests/test_r2_smartisax_agent_providers_migration.py
git commit -m "test(shell): characterize agent providers"
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/review-package \
  "$(sed -n '1p' .superpowers/sdd/agent-providers-task-1-base.txt)" HEAD \
  .superpowers/sdd/agent-providers-task-1-review.diff
```

Create `.superpowers/sdd/agent-providers-task-1-report.md` with exact results, counts, nine hashes, 20-second loopback timeout evidence, and no-device/no-public-network statement. Do not begin Task 2 before both review conclusions are APPROVED and every Critical/Important item is repaired/re-reviewed.

---

### Task 2: Co-locate the Kotlin providers and close Java ownership

**Files:**

- Modify: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt`
- Delete: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProviders.java`
- Delete: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentConfig.kt`
- Modify: `tests/test_r2_smartisax_agent_providers_migration.py`
- Modify: the seven existing migration/count modules listed in the File Map
- Modify: `tools/r2-agent0-offline-tests.py`
- Modify: `tools/r2-build-smartisax-shell-gradle.sh`
- Modify: `apps/SmartisaxShell/lint-baseline.xml`

**Interfaces:**

- The Task 1 Java compatibility suite is immutable and must compile/pass unchanged.
- The six frozen neighbors remain byte-identical; Runtime/Action/StepRequest are not edited. Config moves complete and unchanged into the target before its old file is deleted.
- Only owner/count/source-selection, the one provider lint-lineage location and the mandatory `--offline` build-script flag change outside production.

- [ ] **Step 1: Preflight, record base and generate a fresh Task 2 brief**

```bash
set -euo pipefail
test -z "$(git status --porcelain)"
smartisax_available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$smartisax_available_kib" -ge 52428800
git rev-parse HEAD | tee .superpowers/sdd/agent-providers-task-2-base.txt
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/task-brief \
  docs/superpowers/plans/2026-07-23-smartisax-kotlin-agent-providers.md 2 \
  .superpowers/sdd/agent-providers-task-2-brief.md
```

- [ ] **Step 2: Change ownership/count/checker expectations first and prove genuine RED**

In `FROZEN`, delete only the `JAVA`, `TARGET` and `SRC / "SmartisaxAgentConfig.kt"` entries so the remaining six neighbor hashes stay exact. Replace the first two Python methods with the executable bodies below; leave the third Task 1 lint-lineage method byte-identical until Step 4 so the RED is not caused by a future baseline edit.

```python
    def test_task2_kotlin_owner_counts_and_neighbors_are_exact(self):
        self.assertFalse(JAVA.exists(), f"deleted Java owner still present: {JAVA}")
        self.assertFalse((SRC / "SmartisaxAgentConfig.kt").exists())
        self.assertFalse((SRC / "SmartisaxAgentProviders.kt").exists())
        for path, expected in FROZEN.items():
            self.assertEqual(expected, hashlib.sha256(path.read_bytes()).hexdigest(), path)
        source = TARGET.read_text("utf-8")
        self.assertEqual(1, source.count("private interface SmartisaxAgentProvider"))
        self.assertEqual(1, source.count("private class SmartisaxAgentAction"))
        self.assertEqual(1, source.count("private class SmartisaxAgentConfig private constructor("))
        self.assertEqual(1, source.count("internal object SmartisaxAgentConfigFacade"))
        self.assertEqual(1, source.count("private class SmartisaxAgentProviders private constructor()"))
        providers = source[source.index("private class SmartisaxAgentProviders private constructor()") :]
        self.assertEqual(1, providers.count("companion object"))
        self.assertRegex(source, r"@JvmStatic\s+@Throws\(IOException::class\)\s+fun create\(id: String\?\)")
        self.assertEqual(10, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.java"))))
        self.assertEqual(7308, sum(len(path.read_text("utf-8").splitlines()) for path in (ROOT / "apps/SmartisaxShell/src").rglob("*.java")))
        self.assertEqual(24, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.kt"))))
        runtime = RUNTIME.read_text("utf-8")
        self.assertEqual(1, runtime.count("SmartisaxAgentProviders.create("))

    def test_task2_provider_contract_and_transport_tokens_are_exact(self):
        source = TARGET.read_text("utf-8")
        for token in ("SmartisaxAgentConfig.PROVIDER_MIMO", "SmartisaxAgentConfig.PROVIDER_DEEPSEEK",
                      "unknown_agent_provider_", "missing_mimo_api_key",
                      "missing_deepseek_api_key", "lowercase(Locale.getDefault()).contains(\"finish\")",
                      "connectTimeout = 6000", "readTimeout = 20000", "setFixedLengthStreamingMode",
                      "connection?.disconnect()", "provider_response_missing_choices",
                      "provider_response_missing_message", "provider_response_too_large",
                      "128 * 1024", "limit(response, 280)", "hostResolver.resolve(host)"):
            self.assertIn(token, source)
        for ordered in (("body.put(\"model\"", "body.put(\"temperature\"", "body.put(\"max_tokens\"",
                         "body.put(\"response_format\""),
                        ("json.put(\"goal\"", "json.put(\"step\"", "json.put(\"maxSteps\"",
                         "json.put(\"provider\"", "json.put(\"vision\"", "json.put(\"display\"",
                         "json.put(\"systemState\"", "json.put(\"accessibilityTree\"", "json.put(\"lastResult\"",
                         "json.put(\"history\"", "json.put(\"actionSchema\"", "json.put(\"instruction\"")):
            positions = [source.index(token) for token in ordered]
            self.assertEqual(sorted(positions), positions)
```

Update the baseline/co-location module and all seven existing count modules from 11/7617/25 to 10/7308/24. In the baseline module, require both Config and Providers exactly once in `SmartisaxAgentProvider.kt`, and require the old Config/Providers files absent. In the Momentary module, read the Config/facade contract from `SmartisaxAgentProvider.kt`. Leave the `FROZEN` maps in the Momentary and Input modules unchanged because neither map contains any moved owner. In `tools/r2-agent0-offline-tests.py`, read both `config` and `providers` from the already-loaded `SmartisaxAgentProvider.kt`, reject both deleted paths, and change only the exact syntax tokens needed for Kotlin: `6000`, `20000`, `lowercase(Locale.getDefault())`, Kotlin string/HTTP calls. Keep all existing Config/provider behavioral assertions. Do not edit `lint-baseline.xml` in this RED step.

Run before production migration:

```bash
set -euo pipefail
set +e
bash -euo pipefail -c '{
  python3 -m unittest \
    tests.test_r2_smartisax_agent_providers_migration \
    tests.test_r2_smartisax_kotlin_migration_baseline \
    tests.test_r2_smartisax_platform_controls_migration \
    tests.test_r2_smartisax_wireless_adb_migration \
    tests.test_r2_smartisax_quick_controls_migration \
    tests.test_r2_smartisax_theme_heading_migration \
    tests.test_r2_smartisax_momentary_bridge_migration \
    tests.test_r2_smartisax_input_controller_migration -v
} 2>&1 | tee .superpowers/sdd/agent-providers-task-2-red.log'
smartisax_red_status=$?
set -e
test "$smartisax_red_status" -ne 0
grep -F 'deleted Java owner still present:' .superpowers/sdd/agent-providers-task-2-red.log
grep -F 'SmartisaxAgentProviders.java' .superpowers/sdd/agent-providers-task-2-red.log
grep -Eq '10 != 11|7308 != 7617|24 != 25' .superpowers/sdd/agent-providers-task-2-red.log
```

Expected: nonzero solely because old Java ownership/counts remain; syntax/import/setup failures are invalid RED.

- [ ] **Step 3: Perform the minimal same-file Kotlin transliteration**

Add exactly these imports beside the existing imports, move the complete Config/facade block below before the existing interface, append the complete Providers class after `SmartisaxAgentAction`, then delete `SmartisaxAgentConfig.kt` and `SmartisaxAgentProviders.java`. The explicit `!!` on the malformed first tool call is intentional legacy-NPE preservation.

```kotlin
import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.URL
import java.nio.charset.StandardCharsets
```

Insert this complete Config/facade block immediately after imports and before the existing `SmartisaxAgentProvider` interface. It is the exact current implementation moved without visibility or behavior changes:

```kotlin
private class SmartisaxAgentConfig private constructor(
    @JvmField val providerPreference: String,
    @JvmField val mimoApiKey: String?,
    @JvmField val deepSeekApiKey: String?,
    @JvmField val mimoChatUrl: String,
    @JvmField val deepSeekBaseUrl: String,
    @JvmField val mimoModel: String,
    @JvmField val deepSeekModel: String,
) {
    fun selectedProviderId(): String = when {
        providerPreference != PROVIDER_AUTO -> providerPreference
        hasMimoKey() -> PROVIDER_MIMO
        hasDeepSeekKey() -> PROVIDER_DEEPSEEK
        else -> ""
    }

    fun hasMimoKey(): Boolean = mimoApiKey?.trimLegacy()?.isNotEmpty() == true

    fun hasDeepSeekKey(): Boolean = deepSeekApiKey?.trimLegacy()?.isNotEmpty() == true

    fun deepSeekChatUrl(): String {
        val base = trimTrailingSlash(deepSeekBaseUrl)
        return if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
    }

    @Throws(JSONException::class)
    fun redactedJson(): JSONObject = JSONObject()
        .put("provider", providerPreference)
        .put("selectedProvider", selectedProviderId())
        .put("mimoKeySet", hasMimoKey())
        .put("deepSeekKeySet", hasDeepSeekKey())
        .put("mimoModel", mimoModel)
        .put("deepSeekModel", deepSeekModel)
        .put("mimoChatUrl", mimoChatUrl)
        .put("deepSeekBaseUrl", deepSeekBaseUrl)

    fun redact(value: String?): String {
        var result = value.orEmpty()
        if (hasMimoKey()) result = result.replace(mimoApiKey!!, "[mimo-api-key]")
        if (hasDeepSeekKey()) result = result.replace(deepSeekApiKey!!, "[deepseek-api-key]")
        return result
    }

    companion object {
        const val PROVIDER_AUTO = "auto"
        const val PROVIDER_MIMO = "mimo_v25_vision"
        const val PROVIDER_DEEPSEEK = "deepseek_text"
        const val PROVIDER_MOCK = "mock"
        const val DEFAULT_MIMO_MODEL = "mimo-v2.5"
        const val DEFAULT_DEEPSEEK_MODEL = "deepseek-v4-flash"
        const val DEFAULT_MIMO_CHAT_URL = "https://api.xiaomimimo.com/v1/chat/completions"
        const val DEFAULT_DEEPSEEK_BASE_URL = "https://api.deepseek.com"
        private const val PREFS = "smartisax_agent"
        private const val KEY_PROVIDER = "provider"
        private const val KEY_MIMO_API_KEY = "mimo_api_key"
        private const val KEY_DEEPSEEK_API_KEY = "deepseek_api_key"

        @JvmStatic
        fun load(context: Context): SmartisaxAgentConfig {
            val preferences = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return SmartisaxAgentConfig(
                normalizeProvider(preferences.getString(KEY_PROVIDER, PROVIDER_AUTO)),
                preferences.getString(KEY_MIMO_API_KEY, ""),
                preferences.getString(KEY_DEEPSEEK_API_KEY, ""),
                DEFAULT_MIMO_CHAT_URL,
                DEFAULT_DEEPSEEK_BASE_URL,
                DEFAULT_MIMO_MODEL,
                DEFAULT_DEEPSEEK_MODEL,
            )
        }

        @JvmStatic
        fun save(context: Context, json: JSONObject) {
            val preferences = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val editor = preferences.edit()
            editor.putString(KEY_PROVIDER, normalizeProvider(json.optString("provider", PROVIDER_AUTO)))
            updateSecret(editor, KEY_MIMO_API_KEY, optionalString(json, "mimoApiKey"))
            updateSecret(editor, KEY_DEEPSEEK_API_KEY, optionalString(json, "deepSeekApiKey"))
            editor.apply()
        }

        private fun optionalString(json: JSONObject, key: String): String? =
            if (json.has(key)) json.optString(key, "") else null

        private fun updateSecret(editor: SharedPreferences.Editor, key: String, value: String?) {
            if (value == null) return
            val trimmed = value.trimLegacy()
            if (trimmed == "__clear__") {
                editor.remove(key)
            } else if (trimmed.isNotEmpty()) {
                editor.putString(key, trimmed)
            }
        }

        private fun normalizeProvider(provider: String?): String {
            val value = provider?.trimLegacy() ?: PROVIDER_AUTO
            return if (value == PROVIDER_MIMO || value == PROVIDER_DEEPSEEK ||
                value == PROVIDER_MOCK || value == PROVIDER_AUTO
            ) value else PROVIDER_AUTO
        }

        private fun trimTrailingSlash(value: String?): String {
            var result = value?.trimLegacy().orEmpty()
            while (result.endsWith('/') && result.length > 1) result = result.dropLast(1)
            return result.ifEmpty { DEFAULT_DEEPSEEK_BASE_URL }
        }

        private fun String.trimLegacy(): String {
            var start = 0
            var end = length
            while (start < end && this[start].code <= 0x20) start += 1
            while (end > start && this[end - 1].code <= 0x20) end -= 1
            return substring(start, end)
        }
    }
}

internal object SmartisaxAgentConfigFacade {
    fun save(context: Context, json: JSONObject) = SmartisaxAgentConfig.save(context, json)
}
```

Delete `SmartisaxAgentConfig.kt` only after this complete block and the existing Config compatibility tests compile from the target file.

In `tools/r2-build-smartisax-shell-gradle.sh`, change exactly the existing Gradle line to:

```bash
set -euo pipefail
"${ROOT_DIR}/gradlew" --offline --no-daemon \
  :apps:SmartisaxShell:clean :apps:SmartisaxShell:assembleRelease
```

```kotlin
private class SmartisaxAgentProviders private constructor() {
    private fun interface HostResolver {
        @Throws(UnknownHostException::class)
        fun resolve(host: String)
    }

    companion object {
        private val systemHostResolver = HostResolver { host -> InetAddress.getByName(host) }
        @Volatile private var hostResolver = systemHostResolver

        private fun setHostResolverForTests(resolver: HostResolver?) {
            hostResolver = resolver ?: systemHostResolver
        }

        @JvmStatic
        @Throws(IOException::class)
        fun create(id: String?): SmartisaxAgentProvider = when (id) {
            SmartisaxAgentConfig.PROVIDER_MIMO -> MimoVisionProvider()
            SmartisaxAgentConfig.PROVIDER_DEEPSEEK -> DeepSeekTextProvider()
            SmartisaxAgentConfig.PROVIDER_MOCK -> MockProvider()
            else -> throw IOException("unknown_agent_provider_$id")
        }

        private class MimoVisionProvider : SmartisaxAgentProvider {
            override fun id() = SmartisaxAgentConfig.PROVIDER_MIMO
            override fun needsVision() = true
            override fun plan(request: SmartisaxAgentRuntime.StepRequest): SmartisaxAgentAction {
                if (!request.config.hasMimoKey()) throw IOException("missing_mimo_api_key")
                networkPreflight(request.config.mimoChatUrl)
                val body = chatEnvelope(request.config.mimoModel)
                val messages = JSONArray()
                messages.put(systemMessage(true))
                val content = JSONArray()
                content.put(JSONObject().put("type", "text").put("text", stepPrompt(request, true)))
                content.put(JSONObject().put("type", "image_url").put("image_url",
                    JSONObject().put("url", request.observation.jpegDataUrl())))
                messages.put(JSONObject().put("role", "user").put("content", content))
                body.put("messages", messages)
                return actionFromChatResponse(postJson(
                    request.config.mimoChatUrl, request.config.mimoApiKey!!, body))
            }
        }

        private class DeepSeekTextProvider : SmartisaxAgentProvider {
            override fun id() = SmartisaxAgentConfig.PROVIDER_DEEPSEEK
            override fun needsVision() = false
            override fun plan(request: SmartisaxAgentRuntime.StepRequest): SmartisaxAgentAction {
                if (!request.config.hasDeepSeekKey()) throw IOException("missing_deepseek_api_key")
                networkPreflight(request.config.deepSeekChatUrl())
                val body = chatEnvelope(request.config.deepSeekModel)
                val messages = JSONArray()
                messages.put(systemMessage(false))
                messages.put(JSONObject().put("role", "user").put("content", stepPrompt(request, false)))
                body.put("messages", messages)
                return actionFromChatResponse(postJson(
                    request.config.deepSeekChatUrl(), request.config.deepSeekApiKey!!, body))
            }
        }

        private class MockProvider : SmartisaxAgentProvider {
            override fun id() = SmartisaxAgentConfig.PROVIDER_MOCK
            override fun needsVision() = false
            override fun plan(request: SmartisaxAgentRuntime.StepRequest): SmartisaxAgentAction {
                val json = JSONObject()
                if (request.stepIndex <= 1 &&
                    !request.goal.lowercase(Locale.getDefault()).contains("finish")
                ) {
                    json.put("type", "wait")
                    json.put("durationMs", 500)
                    json.put("confidence", 0.8)
                    json.put("summary", "mock first step")
                } else {
                    json.put("type", "finish")
                    json.put("confidence", 0.9)
                    json.put("message", "Mock provider completed the task.")
                    json.put("summary", "mock finish")
                }
                return SmartisaxAgentAction.fromJson(json)
            }
        }

        @Throws(JSONException::class)
        private fun chatEnvelope(model: String): JSONObject {
            val body = JSONObject()
            body.put("model", model)
            body.put("temperature", 0.1)
            body.put("max_tokens", 600)
            body.put("response_format", JSONObject().put("type", "json_object"))
            return body
        }

        @Throws(JSONException::class)
        private fun systemMessage(hasVision: Boolean): JSONObject {
            val vision = if (hasVision) {
                "You can inspect the attached phone screenshot directly."
            } else {
                "You cannot see the screen image. If the next action requires visual context, return ask_user."
            }
            return JSONObject().put("role", "system").put("content",
                "You are Smartisax Agent running on a Smartisan R2 phone. " + vision +
                    " Return exactly one strict JSON object and no markdown. " +
                    "Allowed action schema: " + SmartisaxAgentAction.schemaText() + ". " +
                    "If accessibilityTree has a suitable enabled clickable node, prefer click_node with that nodeId over tap. " +
                    "Only use tap when no reliable accessibility node exists for the target. " +
                    "Coordinates are normalized integers from 0 to 10000 over the whole phone screen. " +
                    "When tapping a visible icon or control, choose the visual center of that target. " +
                    "Avoid tap y coordinates in the top or bottom 10 percent unless the goal explicitly targets a system edge. " +
                    "Use one_step with operation enter to open Smartisan One Step/right sidebar; " +
                    "use one_step with operation exit to close it. Prefer this semantic action over guessing edge swipes. " +
                    "If systemState.oneStep.visible is true and the goal does not need One Step, exit it before normal app taps. " +
                    "Smartisax Shell may be the phone HOME app; if foreground.isSmartisaxShell is true, pressing HOME can keep the same Shell screen. " +
                    "If foreground.isSettings is true for a Settings goal, the target app is already visible and finish is allowed. " +
                    "For goals that open the Settings app from Smartisax Shell, use a Settings accessibility node if present; otherwise use one_step enter and then tap the gear-shaped Settings icon in the One Step top app strip. " +
                    "After any tap, swipe, key, one_step, or click_node action, wait for the next screenshot observation before returning finish, unless the latest foreground/accessibility state already confirms the target app is visible. " +
                    "Never request shell, root, adb, fastboot, file deletion, data clearing, or privileged commands.")
        }

        @Throws(JSONException::class)
        private fun stepPrompt(request: SmartisaxAgentRuntime.StepRequest, hasVision: Boolean): String {
            val json = JSONObject()
            json.put("goal", request.goal)
            json.put("step", request.stepIndex)
            json.put("maxSteps", SmartisaxAgentRuntime.MAX_STEPS)
            json.put("provider", request.providerId)
            json.put("vision", if (hasVision) "screenshot_attached" else "not_available")
            json.put("display", request.displayJson)
            json.put("systemState", request.systemState)
            json.put("accessibilityTree", request.accessibilityTree)
            json.put("lastResult", request.lastResult)
            json.put("history", request.history)
            json.put("actionSchema", SmartisaxAgentAction.schemaText())
            json.put("instruction",
                "Choose exactly one safe next action. Prefer finish when the goal is already satisfied. " +
                    "Prefer click_node for enabled clickable accessibilityTree.nodes that match the intended target. " +
                    "Use tap only when the target has no reliable accessibility node. " +
                    "Use one_step enter/exit for Smartisan One Step mode instead of inventing screen-edge coordinates. " +
                    "If systemState.oneStep.visible=true and the goal is unrelated to One Step, use one_step exit first. " +
                    "If the goal is to open Settings and foreground.isSmartisaxShell=true, do not press HOME repeatedly; " +
                    "if foreground.isSettings=true, return finish. " +
                    "use a Settings accessibility node if present, otherwise enter One Step and tap the gear-shaped Settings icon in the top app strip. " +
                    "If history shows key(HOME) with postActionCheck.screenChanged=false, never return HOME again. " +
                    "If history shows a tap/swipe/key/one_step/click_node action without postActionCheck.screenChanged=true, do not finish; " +
                    "try a better grounded action or ask_user, unless systemState.foreground or accessibilityTree confirms the target app is already visible. " +
                    "Use ask_user when the safe next step is ambiguous.")
            return json.toString()
        }

        @Throws(IOException::class, JSONException::class)
        private fun actionFromChatResponse(response: String): SmartisaxAgentAction {
            val root = JSONObject(response)
            val choices = root.optJSONArray("choices")
            if (choices == null || choices.length() == 0) throw IOException("provider_response_missing_choices")
            val choice = choices.optJSONObject(0)
            val message = choice?.optJSONObject("message")
                ?: throw IOException("provider_response_missing_message")
            var content = message.optString("content", "")
            if (content.isEmpty()) {
                val toolCalls = message.optJSONArray("tool_calls")
                if (toolCalls != null && toolCalls.length() > 0) {
                    val function = toolCalls.optJSONObject(0)!!.optJSONObject("function")
                    content = function?.optString("arguments", "") ?: ""
                }
            }
            return SmartisaxAgentAction.parseModelText(content)
        }

        @Throws(IOException::class)
        private fun postJson(url: String, apiKey: String, body: JSONObject): String {
            var connection: HttpURLConnection? = null
            val host = hostOf(url)
            try {
                connection = URL(url).openConnection() as HttpURLConnection
                connection.requestMethod = "POST"
                connection.connectTimeout = 6000
                connection.readTimeout = 20000
                connection.doOutput = true
                connection.setRequestProperty("Authorization", "Bearer $apiKey")
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                val data = body.toString().toByteArray(StandardCharsets.UTF_8)
                connection.setFixedLengthStreamingMode(data.size)
                val out = connection.outputStream
                try { out.write(data) } finally { out.close() }
                val code = connection.responseCode
                val response = readBody(if (code in 200..299) connection.inputStream else connection.errorStream)
                if (code !in 200..299) throw IOException("provider_http_$code ${limit(response, 280)}")
                return response
            } catch (error: UnknownHostException) {
                throw IOException("provider_network_dns_unavailable host=$host", error)
            } catch (error: SocketTimeoutException) {
                throw IOException("provider_request_timeout host=$host", error)
            } catch (error: SocketException) {
                throw IOException("provider_network_unavailable host=$host error=${limit(error.message, 120)}", error)
            } finally { connection?.disconnect() }
        }

        @Throws(IOException::class)
        private fun networkPreflight(url: String) {
            val host = hostOf(url)
            if (host.isEmpty()) throw IOException("provider_network_invalid_host")
            try { hostResolver.resolve(host) }
            catch (error: UnknownHostException) {
                throw IOException("provider_network_dns_unavailable host=$host", error)
            }
        }

        @Throws(IOException::class)
        private fun hostOf(url: String): String = try { URL(url).host }
        catch (error: Exception) { throw IOException("provider_network_invalid_url", error) }

        @Throws(IOException::class)
        private fun readBody(stream: InputStream?): String {
            if (stream == null) return ""
            val reader = BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8))
            val builder = StringBuilder()
            try {
                while (true) {
                    val line = reader.readLine() ?: break
                    if (builder.length + line.length > 128 * 1024) {
                        throw IOException("provider_response_too_large")
                    }
                    builder.append(line)
                }
            } finally { reader.close() }
            return builder.toString()
        }

        private fun limit(value: String?, maximum: Int): String = when {
            value == null -> ""
            value.length <= maximum -> value
            else -> value.substring(0, maximum)
        }
    }
}
```

No endpoint/model/auth/prompt/order/error improvement is permitted. Keep explicit JSON insertion order, `HttpURLConnection` lifecycle, catch order and the `readBody` loop exactly as shown. Do not modify the existing interface/action declarations beyond imports.

- [ ] **Step 4: Synchronize the one lint lineage record and machine-check the frozen baseline**

First derive the lineage position from the final source, never from this plan or a guessed line number:

```bash
set -euo pipefail
python3 - <<'PY'
import pathlib
path = pathlib.Path('apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt')
needle = 'request.goal.lowercase(Locale.getDefault()).contains("finish")'
matches = [(number, line) for number, line in enumerate(path.read_text('utf-8').splitlines(), 1)
           if needle in line]
assert len(matches) == 1, matches
number, line = matches[0]
column = line.index('lowercase') + 1
print(f'line={number}')
print(f'column={column}')
print(f'errorLine1={line}')
print(f'errorLine2={" " * (column - 1)}{"~" * len("lowercase")}')
PY
```

Using those printed values, use `apply_patch` to change only the provider-owned `DefaultLocale` issue: file `src/com/smartisax/browser/SmartisaxAgentProviders.java` becomes `src/com/smartisax/browser/SmartisaxAgentProvider.kt`, and `line`, `column`, `errorLine1` and `errorLine2` become the computed values. Keep all 60 issue elements, the original issue ID/message, and every unrelated record byte-for-byte. Do not regenerate the baseline and do not add `@SuppressLint` or `@Suppress`.

Replace the third Python method with this final executable body; together with the two Step 2 bodies, the module still has exactly three tests:

```python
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
                    and location.attrib.get("file", "").endswith("SmartisaxAgentProvider.kt")):
                provider.append((issue, location))
        self.assertEqual(1, len(provider))
        issue, location = provider[0]
        lines = target.splitlines()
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
```

Now run fresh lint fail-closed. The report comparison excludes only lint's two baseline-summary hints, whose count text legitimately changes because the explicitly-localized expression no longer emits `DefaultLocale`. It then permits exactly two duplicate `UseKtx` locations to move with the complete Config block from `SmartisaxAgentConfig.kt:82:26` to `SmartisaxAgentProvider.kt:97:26`; the issue ID, message, severity and every other attribute remain exact, and no other finding may change. The separate baseline assertions prove the frozen 60-record lineage.

```bash
set -euo pipefail
test -s .superpowers/sdd/agent-providers-task-1-lint-results.xml
./gradlew --offline --no-daemon :apps:SmartisaxShell:lintDebug --rerun-tasks \
  2>&1 | tee .superpowers/sdd/agent-providers-task-2-lint.log
test -s apps/SmartisaxShell/build/reports/lint-results-debug.xml
python3 - <<'PY'
import collections
import pathlib
import xml.etree.ElementTree as ET

baseline = pathlib.Path('apps/SmartisaxShell/lint-baseline.xml')
root = ET.parse(baseline).getroot()
issues = root.findall('issue')
assert len(issues) == 60, len(issues)
provider = []
for issue in issues:
    location = issue.find('location')
    if (issue.attrib.get('id') == 'DefaultLocale' and location is not None
            and location.attrib.get('file', '').endswith('SmartisaxAgentProvider.kt')):
        provider.append((issue, location))
assert len(provider) == 1, provider
assert 'SmartisaxAgentProviders.java' not in baseline.read_text('utf-8')

def findings(path):
    found = []
    for issue in ET.parse(path).getroot().findall('issue'):
        if issue.attrib.get('id') in {'LintBaseline', 'LintBaselineFixed'}:
            continue
        children = tuple((child.tag, tuple(sorted(child.attrib.items())), child.text or '')
                         for child in issue)
        found.append((tuple(sorted(issue.attrib.items())), children))
    return sorted(found)

before = findings('.superpowers/sdd/agent-providers-task-1-lint-results.xml')
after = findings('apps/SmartisaxShell/build/reports/lint-results-debug.xml')
before_counter = collections.Counter(before)
after_counter = collections.Counter(after)
removed = list((before_counter - after_counter).elements())
added = list((after_counter - before_counter).elements())
assert len(removed) == 2, removed
assert len(added) == 2, added

def issue_attributes(item):
    return dict(item[0])

def only_location(item):
    assert len(item[1]) == 1, item
    tag, attributes, text = item[1][0]
    assert tag == 'location' and text == '', item
    return dict(attributes)

for item in removed:
    attributes = issue_attributes(item)
    location = only_location(item)
    assert attributes.get('id') == 'UseKtx', item
    assert location.get('file', '').endswith('SmartisaxAgentConfig.kt'), item
    assert (location.get('line'), location.get('column')) == ('82', '26'), item
for item in added:
    attributes = issue_attributes(item)
    location = only_location(item)
    assert attributes.get('id') == 'UseKtx', item
    assert location.get('file', '').endswith('SmartisaxAgentProvider.kt'), item
    assert (location.get('line'), location.get('column')) == ('97', '26'), item
assert collections.Counter(item[0] for item in removed) == collections.Counter(item[0] for item in added)

def relocate_config_use_ktx(item):
    attributes, children = item
    issue = dict(attributes)
    if issue.get('id') != 'UseKtx' or len(children) != 1:
        return item
    tag, raw_location, text = children[0]
    location = dict(raw_location)
    if (tag == 'location' and text == ''
            and location.get('file', '').endswith('SmartisaxAgentConfig.kt')
            and (location.get('line'), location.get('column')) == ('82', '26')):
        location['file'] = location['file'][:-len('SmartisaxAgentConfig.kt')] + 'SmartisaxAgentProvider.kt'
        location['line'] = '97'
        return attributes, ((tag, tuple(sorted(location.items())), text),)
    return item

assert collections.Counter(relocate_config_use_ktx(item) for item in before) == after_counter
PY
```

- [ ] **Step 5: Run focused GREEN and fresh ABI inspection**

```bash
set -euo pipefail
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
bash -euo pipefail -c '{
  python3 -m unittest \
    tests.test_r2_smartisax_agent_providers_migration \
    tests.test_r2_smartisax_kotlin_migration_baseline \
    tests.test_r2_smartisax_platform_controls_migration \
    tests.test_r2_smartisax_wireless_adb_migration \
    tests.test_r2_smartisax_quick_controls_migration \
    tests.test_r2_smartisax_theme_heading_migration \
    tests.test_r2_smartisax_momentary_bridge_migration \
    tests.test_r2_smartisax_input_controller_migration -v &&
  ./gradlew --offline --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
    --tests com.smartisax.browser.SmartisaxAgentProvidersCompatibilityTest \
    --tests com.smartisax.browser.SmartisaxAgentConfigCompatibilityTest
} 2>&1 | tee .superpowers/sdd/agent-providers-task-2-green.log'
smartisax_classes="apps/SmartisaxShell/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes:apps/SmartisaxShell/build/tmp/kotlin-classes/debug"
/opt/homebrew/opt/openjdk@21/bin/javap -classpath "$smartisax_classes" -p -s -v \
  com.smartisax.browser.SmartisaxAgentProviders \
  'com.smartisax.browser.SmartisaxAgentProviders$Companion' \
  com.smartisax.browser.SmartisaxAgentProvider \
  2>&1 | tee .superpowers/sdd/agent-providers-task-2-javap.log
python3 - <<'PY'
import pathlib, re
text = pathlib.Path('.superpowers/sdd/agent-providers-task-2-javap.log').read_text()
parts = re.split(r'(?=^Classfile )', text, flags=re.M)
def block(suffix):
    matches = [part for part in parts if re.search(r'^Classfile .*' + re.escape(suffix) + r'$', part, re.M)]
    assert len(matches) == 1, (suffix, len(matches))
    return matches[0]

outer = block('/SmartisaxAgentProviders.class')
companion = block('/SmartisaxAgentProviders$Companion.class')
provider = block('/SmartisaxAgentProvider.class')
descriptor = r'\(Ljava/lang/String;\)Lcom/smartisax/browser/SmartisaxAgentProvider;'

assert re.search(r'^final class com\.smartisax\.browser\.SmartisaxAgentProviders$', outer, re.M)
assert not re.search(r'^public .*class com\.smartisax\.browser\.SmartisaxAgentProviders$', outer, re.M)
assert re.search(r'(?ms)^  private com\.smartisax\.browser\.SmartisaxAgentProviders\(\);\n    descriptor: \(\)V\n    flags: .*ACC_PRIVATE', outer)
assert len(re.findall(r'^  .*SmartisaxAgentProviders\(.*\);$', outer, re.M)) == 1
assert not re.search(r'^  .*SmartisaxAgentProviders\(kotlin\.jvm\.internal\.DefaultConstructorMarker\);$', outer, re.M)
outer_create = re.findall(r'(?ms)^  public static final com\.smartisax\.browser\.SmartisaxAgentProvider create\(java\.lang\.String\) throws java\.io\.IOException;\n    descriptor: ' + descriptor + r'\n    flags: .*ACC_PUBLIC.*ACC_STATIC.*ACC_FINAL', outer)
companion_create = re.findall(r'(?ms)^  public final com\.smartisax\.browser\.SmartisaxAgentProvider create\(java\.lang\.String\) throws java\.io\.IOException;\n    descriptor: ' + descriptor + r'\n    flags: .*ACC_PUBLIC.*ACC_FINAL', companion)
assert len(outer_create) == 1, len(outer_create)
assert len(companion_create) == 1, len(companion_create)
assert len(re.findall(r'^  .* create\(java\.lang\.String\) throws java\.io\.IOException;$', outer + companion, re.M)) == 2
assert re.search(r'^interface com\.smartisax\.browser\.SmartisaxAgentProvider$', provider, re.M)
assert not re.search(r'^public interface com\.smartisax\.browser\.SmartisaxAgentProvider$', provider, re.M)
assert not re.search(r'^  .* INSTANCE;$', outer, re.M)
assert 'create$default' not in outer + companion
PY
```

Expected: focused Python 30/30 (3 new + existing 27), unchanged Providers 12/12 plus Config 5/5 JUnit, and machine-checked effective factory/interface ABI. The outer is non-public, so its compiler-public static bridge retains the original effective package access; the Companion method is a compiler helper, not a second Java caller contract.

- [ ] **Step 6: Run the Task 2 full gate**

```bash
set -euo pipefail
bash -euo pipefail -c '{
  ./gradlew --offline --no-daemon :apps:SmartisaxShell:testDebugUnitTest --rerun-tasks &&
  ./gradlew --offline --no-daemon :apps:SmartisaxShell:lintDebug &&
  python3 -m unittest discover -s tests -p "test_r2_smartisax_*.py" -v &&
  python3 tools/r2-agent0-offline-tests.py &&
  test "$(find apps/SmartisaxShell/src -name "*.java" | wc -l | tr -d " ")" = 10 &&
  test "$(find apps/SmartisaxShell/src -name "*.java" -print0 | xargs -0 wc -l | tail -n 1 | awk "{print \$1}")" = 7308 &&
  test "$(find apps/SmartisaxShell/src -name "*.kt" | wc -l | tr -d " ")" = 24 &&
  git diff --check
} 2>&1 | tee .superpowers/sdd/agent-providers-task-2-gate.log'
python3 - <<'PY'
import pathlib, xml.etree.ElementTree as ET
files = list(pathlib.Path('apps/SmartisaxShell/build/test-results/testDebugUnitTest').glob('TEST-*.xml'))
assert len(files) == 28, len(files)
roots = [ET.parse(path).getroot() for path in files]
assert sum(int(root.attrib['tests']) for root in roots) == 155
assert sum(int(root.attrib['failures']) + int(root.attrib['errors']) for root in roots) == 0
PY
```

- [ ] **Step 7: Commit, report, package and obtain independent dual approval**

```bash
set -euo pipefail
git add \
  apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt \
  apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProviders.java \
  apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentConfig.kt \
  apps/SmartisaxShell/lint-baseline.xml \
  tests/test_r2_smartisax_agent_providers_migration.py \
  tests/test_r2_smartisax_kotlin_migration_baseline.py \
  tests/test_r2_smartisax_platform_controls_migration.py \
  tests/test_r2_smartisax_wireless_adb_migration.py \
  tests/test_r2_smartisax_quick_controls_migration.py \
  tests/test_r2_smartisax_theme_heading_migration.py \
  tests/test_r2_smartisax_momentary_bridge_migration.py \
  tests/test_r2_smartisax_input_controller_migration.py \
  tools/r2-agent0-offline-tests.py \
  tools/r2-build-smartisax-shell-gradle.sh
git commit -m "refactor(shell): migrate agent providers to Kotlin"
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/review-package \
  "$(sed -n '1p' .superpowers/sdd/agent-providers-task-2-base.txt)" HEAD \
  .superpowers/sdd/agent-providers-task-2-review.diff
```

Create `.superpowers/sdd/agent-providers-task-2-report.md` with RED cause, focused/full tests, `javap`, lint 60, offline checker, 10/7308/24, six frozen hashes and no-device/no-public-network statement. Repair and re-review every Critical/Important item before slice completion.

## Slice Completion Gate and Full-Slice Review

After Task 2 dual approval, run from the committed clean tree:

```bash
set -euo pipefail
{
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
export AAPT2="$PWD/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/aapt2"
smartisax_available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$smartisax_available_kib" -ge 52428800
python3 -m unittest discover -s tests -p 'test_r2_smartisax_*.py' -v
./gradlew --offline --no-daemon :apps:SmartisaxShell:testDebugUnitTest --rerun-tasks
python3 - <<'PY'
import pathlib, xml.etree.ElementTree as ET
files = list(pathlib.Path('apps/SmartisaxShell/build/test-results/testDebugUnitTest').glob('TEST-*.xml'))
assert len(files) == 28, len(files)
roots = [ET.parse(path).getroot() for path in files]
assert sum(int(root.attrib['tests']) for root in roots) == 155
assert sum(int(root.attrib['failures']) + int(root.attrib['errors']) for root in roots) == 0
PY
smartisax_classes="apps/SmartisaxShell/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes:apps/SmartisaxShell/build/tmp/kotlin-classes/debug"
/opt/homebrew/opt/openjdk@21/bin/javap -classpath "$smartisax_classes" -p -s -v \
  com.smartisax.browser.SmartisaxAgentProviders \
  'com.smartisax.browser.SmartisaxAgentProviders$Companion' \
  com.smartisax.browser.SmartisaxAgentProvider \
  2>&1 | tee .superpowers/sdd/agent-providers-full-slice-javap.log
python3 - <<'PY'
import pathlib, re
text = pathlib.Path('.superpowers/sdd/agent-providers-full-slice-javap.log').read_text()
parts = re.split(r'(?=^Classfile )', text, flags=re.M)
def block(suffix):
    matches = [part for part in parts if re.search(r'^Classfile .*' + re.escape(suffix) + r'$', part, re.M)]
    assert len(matches) == 1, (suffix, len(matches))
    return matches[0]
outer = block('/SmartisaxAgentProviders.class')
companion = block('/SmartisaxAgentProviders$Companion.class')
provider = block('/SmartisaxAgentProvider.class')
descriptor = r'\(Ljava/lang/String;\)Lcom/smartisax/browser/SmartisaxAgentProvider;'
assert re.search(r'^final class com\.smartisax\.browser\.SmartisaxAgentProviders$', outer, re.M)
assert not re.search(r'^public .*class com\.smartisax\.browser\.SmartisaxAgentProviders$', outer, re.M)
assert re.search(r'(?ms)^  private com\.smartisax\.browser\.SmartisaxAgentProviders\(\);\n    descriptor: \(\)V\n    flags: .*ACC_PRIVATE', outer)
assert len(re.findall(r'^  .*SmartisaxAgentProviders\(.*\);$', outer, re.M)) == 1
assert not re.search(r'^  .*SmartisaxAgentProviders\(kotlin\.jvm\.internal\.DefaultConstructorMarker\);$', outer, re.M)
outer_create = re.findall(r'(?ms)^  public static final com\.smartisax\.browser\.SmartisaxAgentProvider create\(java\.lang\.String\) throws java\.io\.IOException;\n    descriptor: ' + descriptor + r'\n    flags: .*ACC_PUBLIC.*ACC_STATIC.*ACC_FINAL', outer)
companion_create = re.findall(r'(?ms)^  public final com\.smartisax\.browser\.SmartisaxAgentProvider create\(java\.lang\.String\) throws java\.io\.IOException;\n    descriptor: ' + descriptor + r'\n    flags: .*ACC_PUBLIC.*ACC_FINAL', companion)
assert len(outer_create) == 1, len(outer_create)
assert len(companion_create) == 1, len(companion_create)
assert len(re.findall(r'^  .* create\(java\.lang\.String\) throws java\.io\.IOException;$', outer + companion, re.M)) == 2
assert re.search(r'^interface com\.smartisax\.browser\.SmartisaxAgentProvider$', provider, re.M)
assert not re.search(r'^public interface com\.smartisax\.browser\.SmartisaxAgentProvider$', provider, re.M)
assert not re.search(r'^  .* INSTANCE;$', outer, re.M)
assert 'create$default' not in outer + companion
PY
./gradlew --offline --no-daemon :apps:SmartisaxShell:lintDebug --rerun-tasks
tools/r2-build-smartisax-shell.sh
python3 tools/r2-agent0-offline-tests.py
python3 tools/r2-verify-smartisax-apk.py hard-rom/build/apk/SmartisaxShell.apk --aapt2 "$AAPT2"
python3 tools/r2-compare-smartisax-manifests.py \
  hard-rom/build/apk/SmartisaxShell-legacy.apk hard-rom/build/apk/SmartisaxShell.apk --aapt2 "$AAPT2"
test "$(unzip -Z1 hard-rom/build/apk/SmartisaxShell.apk | awk -F/ '$1 == "lib" && $3 == "libjingle_peerconnection_so.so" { print $2 }' | sort -u | paste -sd, -)" = "arm64-v8a,armeabi-v7a,x86,x86_64"
smartisax_manifest_apk_sha="$(awk -F= '$1 == "sha256.apk" { print $2 }' hard-rom/build/apk/SmartisaxShell.SHA256SUMS.txt)"
smartisax_actual_apk_sha="$(shasum -a 256 hard-rom/build/apk/SmartisaxShell.apk | awk '{print $1}')"
test -n "$smartisax_manifest_apk_sha"
test "$smartisax_manifest_apk_sha" = "$smartisax_actual_apk_sha"
shasum -a 256 hard-rom/build/apk/SmartisaxShell.SHA256SUMS.txt
test "$(find apps/SmartisaxShell/src -name '*.java' | wc -l | tr -d ' ')" = 10
test "$(find apps/SmartisaxShell/src -name '*.java' -print0 | xargs -0 wc -l | tail -n 1 | awk '{print $1}')" = 7308
test "$(find apps/SmartisaxShell/src -name '*.kt' | wc -l | tr -d ' ')" = 24
while read -r smartisax_source_path smartisax_expected_sha; do
  test "$(shasum -a 256 "$smartisax_source_path" | awk '{print $1}')" = "$smartisax_expected_sha"
done <<'HASHES'
apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentRuntime.java 9cb61ab450ddf463d856d376f85cd51712066ab98a459a185a67d205d48e208f
apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxScreenCapture.java 890a169837ea5eec20e76e22122f7a1df2b4446376a1fe97df099eac430c1d89
apps/SmartisaxShell/src/com/smartisax/browser/DevicePortalService.java 7fd2bcc982e408759d97119b079521e2986d6fef32bbf81e66356d8dfaa863a3
apps/SmartisaxShell/src/com/smartisax/browser/ShellBridge.kt b95a18ec3dcf9799bf3160bf1ed6c85c6a950e11ccad17db733415d19ad0cee1
apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxInputController.kt 0c51a676a5a4806913c45ab59ba91c76a971d69e67d3c271f4647e73134ccfe2
apps/SmartisaxShell/AndroidManifest.xml 652b6b7493038815829a2f18f7402b3f168cd3ef98f9b9603f194ceb8d90a22a
HASHES
git diff --check 0c546aed2dd19bc8d17baf20cf7897b27a461bf3..HEAD
test -z "$(git status --porcelain)"
smartisax_available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$smartisax_available_kib" -ge 52428800
df -Pk ${HOME}/Documents/Smartisax
} 2>&1 | tee .superpowers/sdd/agent-providers-full-slice.log
test -s .superpowers/sdd/agent-providers-full-slice.log
```

Expected evidence: 40/40 Smartisax Python, 155/155 JVM, lint, signed release build, `PASS_AGENT0_OFFLINE_TESTS`, APK verifier, semantic manifest comparison, four exact ABIs, APK/checksum-manifest equality, fresh provider/interface `javap`, 10/7308/24, six frozen neighbors, clean tree, at least 50 GiB and no device/public-network command.

Generate `.superpowers/sdd/agent-providers-full-slice-review.diff` with `review-package 0c546aed2dd19bc8d17baf20cf7897b27a461bf3 HEAD` and `.superpowers/sdd/agent-providers-full-slice-verification.md`. Dispatch a fresh independent full-slice reviewer and require separate Specification compliance and Code quality approvals with no unresolved Critical/Important issue; record both in the ledger.

Do not use `finishing-a-development-branch`: the Kotlin-native migration continues through separately planned Phase 4 slices. Stop after full-slice approval; do not migrate Screen Capture, Projection, Agent Runtime, One Step, Portal, Accessibility, WebRTC or Activity from this plan.
