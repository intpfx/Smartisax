# Smartisax Kotlin Agent Providers Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use `superpowers:subagent-driven-development` to execute this plan task-by-task. Every implementation step follows `superpowers:test-driven-development`; every task uses a fresh implementer with model `gpt-5.6-sol` explicitly selected and an independent dual reviewer.

**Goal:** Freeze the complete Java-facing factory, provider-selection, prompt/envelope, response-parsing, HTTP/error, default-locale and helper contract of `SmartisaxAgentProviders`, then migrate that 309-line Java owner into the existing Kotlin provider file without changing callers or protocol behavior.

**Architecture:** Keep the private top-level `SmartisaxAgentProvider` interface and `SmartisaxAgentAction` in `SmartisaxAgentProvider.kt`, and append one file-private `SmartisaxAgentProviders` class to that same file so no source visibility widens. A private constructor plus companion `@JvmStatic @Throws(IOException::class) create(String?)` preserves the same-package Java factory call while private nested providers and helpers remain implementation details. Task 1 characterizes the untouched Java owner through same-package Java tests, reflection and loopback-only HTTP; Task 2 changes only ownership/count/offline/lint metadata and performs a minimal Kotlin transliteration.

**Tech Stack:** Gradle 8.13, AGP 8.13.2, Kotlin 2.3.21, JDK 21, compileSdk 35, minSdk/targetSdk 30, Robolectric 4.16.1, JUnit 4, `org.json`, `HttpURLConnection`, loopback `ServerSocket`, Python `unittest`.

## Global Constraints

- Work only in `${HOME}/Documents/Smartisax/.worktrees/smartisax-kotlin-platform-controls` on `codex/kotlin-platform-controls`. The reviewed source base is `0c546aed2dd19bc8d17baf20cf7897b27a461bf3`; Task 1 starts from the later clean plan commit. Do not edit `main` or `origin/main`.
- Keep the real package `com.smartisax.browser`. The Phase 4 audit's isolated `com.android.shell` phrase is a documentation error contradicted by the source, Manifest and compiled ABI; do not propagate it.
- Keep versionName `0.7.19`, versionCode `70`, minSdk/targetSdk `30`, manifests, signing identity, assets, WebRTC AAR and all four packaged ABIs unchanged.
- Task 2 may modify production only in `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt` and delete only `SmartisaxAgentProviders.java`. Do not modify `SmartisaxAgentRuntime`, `SmartisaxAgentConfig`, `SmartisaxAgentAction`, `StepRequest`, `SmartisaxScreenCapture`, `DevicePortalService`, `ShellBridge`, `SmartisaxInputController`, One Step, Accessibility, WebRTC, Projection, Activity or any other production owner.
- Keep `SmartisaxAgentProvider` and `SmartisaxAgentProviders` non-public. Do not change the private provider interface to `internal` or public, do not create a second Kotlin provider file, and do not add a caller-visible `INSTANCE` path.
- Preserve the Java call `SmartisaxAgentProviders.create(String)` returning `SmartisaxAgentProvider`, true static dispatch, descriptor `(Ljava/lang/String;)Lcom/smartisax/browser/SmartisaxAgentProvider;`, and declared `IOException`. `SmartisaxAgentRuntime.java` must compile byte-identically unchanged.
- Preserve provider IDs, exact errors, JSON insertion order, prompt text, response fallback behavior, transport settings, exception types/causes, default-locale behavior and helper boundaries. This is language equivalence, not protocol cleanup.
- Task 1 adds exactly 12 JUnit methods and exactly 3 Python methods. The machine-confirmed base is 143 JVM tests in 27 XML files and 37 Smartisax Python tests in eight modules; after Task 1 and Task 2 the exact totals are 155 JVM tests and 40 Smartisax Python tests.
- Production counts remain `11 Java / 7,617 Java lines / 25 Kotlin files` after Task 1 and become exactly `10 Java / 7,308 Java lines / 25 Kotlin files` after Task 2.
- The lint baseline currently contains exactly 60 `<issue>` elements and one provider-owned `DefaultLocale` lineage record. Final Kotlin must use `request.goal.lowercase(Locale.getDefault())`, retain Turkish/default-JVM-locale behavior, move only that record's path/source position to the final Kotlin expression, remove the deleted Java path, add no suppression and retain exactly 60 records.
- Every command pipeline uses `set -euo pipefail` or `bash -o pipefail`; an expected RED command explicitly fails if tests unexpectedly pass. Shell variables use the `smartisax_` prefix and never repurpose `HOME`, `CODEX_HOME` or system-option names.
- Every task records a base, generated brief, RED/characterization and GREEN logs, report and review package under `.superpowers/sdd/`. Only one implementer writes the shared worktree at a time.
- After each task, a fresh independent read-only reviewer must separately conclude `Specification compliance: APPROVED|CHANGES_REQUIRED` and `Code quality: APPROVED|CHANGES_REQUIRED`. The same implementer fixes every Critical/Important issue in a non-amended repair commit, regenerates the package and obtains re-review before the next task.
- Maintain `.superpowers/sdd/progress.md`; after compaction reconcile it with `git log --oneline 0c546ae..HEAD` and do not repeat approved work.
- Offline only. Do not run `adb`, `fastboot`, USB/device commands, install, flash, reboot, erase, uninstall, clear-data, device screenshots, live preflight or any script that can touch a physical phone. Loopback tests bind only `127.0.0.1`; `.invalid` is the only DNS-failure name and no public network is contacted.
- Enforce 50 GiB before each task and at slice completion:

```bash
smartisax_available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$smartisax_available_kib" -ge 52428800
```

- If the gate fails, stop Gradle and remove only the two verified regenerable build directories below; preserve `hard-rom/build/apk`, `.superpowers`, Gradle caches, sources and unrelated worktrees. Stop if the second check still fails.

```bash
set -euo pipefail
test "$PWD" = "${HOME}/Documents/Smartisax/.worktrees/smartisax-kotlin-platform-controls"
./gradlew --stop || true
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

`SmartisaxAgentProvider.kt` is the sole intentional production modification. The other seven neighbors remain byte-identical. The Python slice test freezes all nine base hashes in Task 1 and retains the seven neighbor hashes after Task 2.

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

- Run `networkPreflight` before opening provider HTTP. `hostOf` uses `URL.getHost`; malformed URL maps to `provider_network_invalid_url` with cause, empty host maps to `provider_network_invalid_host`, and `.invalid` maps to `provider_network_dns_unavailable host=<host>` with the original `UnknownHostException`.
- POST, `doOutput=true`, connect timeout 6000 ms, read timeout 20000 ms, headers `Authorization: Bearer <key>` and `Content-Type: application/json; charset=utf-8`, UTF-8 bytes, fixed-length streaming, closed output, 2xx input stream/non-2xx error stream and `disconnect()` in `finally` remain exact.
- Non-2xx is `provider_http_<status> <body-prefix-280>`. `UnknownHostException`, `SocketTimeoutException` and `SocketException` map respectively to DNS, timeout and network-unavailable messages while retaining causes; other `IOException` instances pass through unchanged.
- `readBody(null)==""`; UTF-8 lines concatenate without newline reinsertion; exactly 131072 characters pass, 131073 throws `provider_response_too_large`; the reader/input closes on success and failure. `limit(null,n)==""`, short/equal values remain whole and long values use exact prefix truncation.

## File and Responsibility Map

- Task 1 create: `apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxAgentProvidersCompatibilityTest.java`.
- Task 1 create, Task 2 update ownership/count expectations: `tests/test_r2_smartisax_agent_providers_migration.py`.
- Task 2 modify production: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt`.
- Task 2 delete production: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProviders.java`.
- Task 2 update counts/ownership only: `tests/test_r2_smartisax_kotlin_migration_baseline.py`, `tests/test_r2_smartisax_platform_controls_migration.py`, `tests/test_r2_smartisax_wireless_adb_migration.py`, `tests/test_r2_smartisax_quick_controls_migration.py`, `tests/test_r2_smartisax_theme_heading_migration.py`, `tests/test_r2_smartisax_momentary_bridge_migration.py`, `tests/test_r2_smartisax_input_controller_migration.py`.
- Task 2 update provider source selection/tokens only: `tools/r2-agent0-offline-tests.py`.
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

- [ ] **Step 2: Write the first transport characterization before its fixture and prove RED**

Create the Java test class skeleton and the complete `mimoLoopbackRequestPreservesHeadersMultipartEnvelopeAndResponse` method first, referencing the not-yet-created `LoopbackHttpServer`, `newConfig` and `newRequest` helpers. Do not edit production. Run:

```bash
set +e
bash -o pipefail -c '{
  ./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
    --tests com.smartisax.browser.SmartisaxAgentProvidersCompatibilityTest.mimoLoopbackRequestPreservesHeadersMultipartEnvelopeAndResponse
} 2>&1 | tee .superpowers/sdd/agent-providers-task-1-red.log'
smartisax_red_status=$?
set -e
test "$smartisax_red_status" -ne 0
grep -Eq 'cannot find symbol|unresolved reference' .superpowers/sdd/agent-providers-task-1-red.log
grep -Eq 'LoopbackHttpServer|newConfig|newRequest' .superpowers/sdd/agent-providers-task-1-red.log
```

Expected: compilation RED only because the test-owned fixture/helper is missing. A production compile error, Gradle setup error or unexpectedly passing test is invalid RED.

- [ ] **Step 3: Add the minimal exact same-package fixtures without a production seam**

The Java test uses `RobolectricTestRunner`. Add helpers with these exact responsibilities:

- Helper `newConfig` reflects the private seven-String `SmartisaxAgentConfig` constructor.
- Helper `newRequest` directly constructs same-package `SmartisaxAgentRuntime.StepRequest`; use ordered `JSONObject`/`JSONArray` fixtures and `new SmartisaxScreenCapture.AgentObservation(1080, 2400, 540, 1200, 0, new byte[]{1,2,3}, new byte[]{4,5,6})` for MiMo.
- `invokePrivate(name, parameterTypes, arguments)` unwraps `InvocationTargetException` so tests assert the original exception and cause.
- `LoopbackHttpServer implements AutoCloseable` binds `new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))`, uses daemon threads, parses request line/headers/content-length/UTF-8 body, returns queued status/body responses, records requests and closes all sockets in `close()`. A hang response accepts and reads the request but sends no bytes until close, deterministically exercising the 20000 ms read timeout. It never binds wildcard or contacts a remote host.
- `CloseTrackingInputStream` records `close()` and can serve exact UTF-8 boundary bodies.
- Locale tests restore the previous JVM default in `finally`; server tests use try-with-resources and bounded joins.

- [ ] **Step 4: Complete exactly these 12 JUnit tests**

The MiMo method written in Step 2 is item 6 below; retain it rather than adding a duplicate. Add the other eleven methods test-first, running the selected method after each fixture/assertion addition. Once the shared fixture exists, characterization assertions are expected to pass against the reviewed Java implementation; no production change is permitted in Task 1.

1. `factoryAbiAndNonPublicTypesStayJavaCompatible` — non-public/final outer, private constructor, static `create(String)`, exact return descriptor and `IOException`; non-public interface with exact `id`, `needsVision`, and `plan(StepRequest) throws Exception`; no outer `INSTANCE` or alternate create overload.
2. `factorySelectionVisionAndUnknownErrorsStayExact` — all three IDs/classes, vision flags, null and unknown exact messages.
3. `missingKeysAndMockBranchesPreserveExactDefaultLocaleBehavior` — missing-key checks occur before transport; wait/finish fields exact; step 2 always finishes; Turkish `FINISH` waits while `FİNİSH` finishes; default locale is restored.
4. `chatEnvelopeAndSystemMessagesPreserveExactTextAndOrder` — reflect `chatEnvelope` and `systemMessage`; assert exact keys/values/order, both capability sentences and the complete unchanged safety/action/Accessibility/One Step/Settings/finish guidance.
5. `stepPromptPreservesFieldOrderNullsAndInstructionText` — both vision modes, all 12 ordered fields, `MAX_STEPS=5`, nested identity-by-value, optional/null encoding and exact instruction string.
6. `mimoLoopbackRequestPreservesHeadersMultipartEnvelopeAndResponse` — loopback 200; exact POST path, headers, content length/UTF-8, model/envelope/message order, text then JPEG data URL, parsed action; no remote network.
7. `deepSeekLoopbackRequestPreservesHeadersTextEnvelopeAndResponse` — exact `/chat/completions` normalization, POST/headers/model/system-user order, plain string prompt, no image node and parsed action.
8. `chatResponsePrefersContentThenFallsBackToToolArguments` — content wins when both exist; empty content falls back to first function arguments; delegation produces exact `SmartisaxAgentAction` fields.
9. `chatResponseMissingMalformedAndNestedToolCallFailuresStayExact` — malformed JSON/empty choices/missing message/empty action surfaces and exact messages; non-object first tool call retains the current `NullPointerException`.
10. `httpTransportPreservesSuccessHttpFailureTruncationAndDisconnectPaths` — reflect `postJson`; 200 body exact, 500 body prefix exactly 280, 131073-char response passes the generic `provider_response_too_large` unchanged, output is fully read and server resources close.
11. `networkFailuresPreserveInvalidUrlHostDnsSocketTimeoutMessagesAndCauses` — malformed URL, empty-host URL, RFC `.invalid`, a closed loopback port for `SocketException`, and a hanging loopback response for the exact 20000 ms timeout; assert exact mapped prefix/suffix and original cause classes. No public hostname/IP is used.
12. `readBodyAndLimitPreserveUtf8LineCloseAndExactSizeBoundaries` — null, multibyte UTF-8, newline removal, close-on-success/error, 131072 pass/131073 fail, and null/short/equal/long limit semantics.

- [ ] **Step 5: Add exactly three Python characterization tests**

`tests/test_r2_smartisax_agent_providers_migration.py` defines the nine hashes above, production/test paths and exactly:

1. `test_task1_java_owner_counts_hashes_and_neighbors_are_frozen` — Java exists, no separate Kotlin providers owner exists, nine hashes match, counts are 11/7617/25, Runtime contains the sole factory call and no caller rewrite.
2. `test_task1_provider_contract_and_transport_tokens_are_frozen` — assert IDs/errors, exact prompt fragments/order, envelope keys/order, response fallback, URL/HTTP/timeouts/headers/fixed length/final disconnect, read limit, default-locale Java call and helper ordering.
3. `test_task1_target_ownership_suite_and_lint_policy_are_exact` — co-location target hash, private interface/action counts, exact 12 Java test names, loopback-only tokens/no public URL fixture, 60 lint issues and exactly one Java-provider `DefaultLocale` record.

- [ ] **Step 6: Run characterization GREEN and the complete baseline**

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
bash -o pipefail -c '{
  python3 -m unittest tests.test_r2_smartisax_agent_providers_migration -v &&
  python3 -m unittest discover -s tests -p "test_r2_smartisax_*.py" -v &&
  ./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
    --tests com.smartisax.browser.SmartisaxAgentProvidersCompatibilityTest &&
  ./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest --rerun-tasks
} 2>&1 | tee .superpowers/sdd/agent-providers-task-1-characterization.log'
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

- [ ] **Step 7: Commit, report, package and obtain independent dual approval**

```bash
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
- Modify: `tests/test_r2_smartisax_agent_providers_migration.py`
- Modify: the seven existing migration/count modules listed in the File Map
- Modify: `tools/r2-agent0-offline-tests.py`
- Modify: `apps/SmartisaxShell/lint-baseline.xml`

**Interfaces:**

- The Task 1 Java compatibility suite is immutable and must compile/pass unchanged.
- The seven frozen neighbors remain byte-identical; Runtime/Config/Action/StepRequest are not edited.
- Only owner/count/source-selection and the one provider lint-lineage location change outside production.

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

Update the new Python module to require Java absent, one file-private `SmartisaxAgentProviders` co-located in `SmartisaxAgentProvider.kt`, private constructor, one companion, `@JvmStatic`, `@Throws(IOException::class)`, no separate provider `.kt`, counts 10/7308/25 and seven frozen neighbors. Update baseline/co-location and all seven existing count modules from 11/7617/25 to 10/7308/25; leave the `FROZEN` maps in the Momentary and Input modules unchanged because neither map contains either provider owner. In `tools/r2-agent0-offline-tests.py`, read the provider implementation from the already-loaded `SmartisaxAgentProvider.kt`; keep every existing provider behavioral requirement but accept the exact Kotlin spellings (`6000`, `20000`, `lowercase(Locale.getDefault())`, Kotlin string/HTTP calls) and reject the deleted Java path. Update the one lint lineage record to point to the future Kotlin expression and keep 60 records.

Run before production migration:

```bash
set +e
bash -o pipefail -c '{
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
grep -Eq 'SmartisaxAgentProviders.java|10 != 11|7308 != 7617|SmartisaxAgentProviders' \
  .superpowers/sdd/agent-providers-task-2-red.log
```

Expected: nonzero solely because old Java ownership/counts remain; syntax/import/setup failures are invalid RED.

- [ ] **Step 3: Perform the minimal same-file Kotlin transliteration**

Append after `SmartisaxAgentAction` in `SmartisaxAgentProvider.kt`:

```kotlin
private class SmartisaxAgentProviders private constructor() {
    companion object {
        @JvmStatic
        @Throws(IOException::class)
        fun create(id: String?): SmartisaxAgentProvider = when (id) {
            SmartisaxAgentConfig.PROVIDER_MIMO -> MimoVisionProvider()
            SmartisaxAgentConfig.PROVIDER_DEEPSEEK -> DeepSeekTextProvider()
            SmartisaxAgentConfig.PROVIDER_MOCK -> MockProvider()
            else -> throw IOException("unknown_agent_provider_$id")
        }

        // Keep MimoVisionProvider, DeepSeekTextProvider, MockProvider and every
        // private helper in this companion. Their bodies are direct translations
        // of the characterized Java branches and use no new abstraction.
    }
}
```

Complete every provider/helper body before deleting Java. Mandatory translation rules:

- Use the exact contract sections and unchanged Task 1 tests as the implementation oracle. No endpoint/model/auth/prompt/order/error improvement is allowed.
- Use `request.goal.lowercase(Locale.getDefault()).contains("finish")`; do not cache the locale, use `Locale.ROOT`, no-arg `lowercase()`, or widen visibility.
- Keep `JSONObject`/`JSONArray` statement order explicit. Do not replace them with maps/builders/serialization libraries.
- Preserve nullable/platform behavior in malformed `tool_calls`: do not add safe calls that remove the characterized `NullPointerException`.
- Keep `HttpURLConnection?`, `try/finally disconnect`, nested output `try/finally close`, exact catches in order, and rethrow unrecognized `IOException` unchanged. Do not add retries, redirects, coroutines, clients, DNS caches, logging or dependency injection.
- Use a loop (not `readText`) for `readBody` so line removal, exact `>` 128 KiB boundary and close-in-finally remain visible.
- Do not modify the existing interface/action declarations or imports except adding imports used by the transliteration. Delete `SmartisaxAgentProviders.java` only after the Kotlin body is complete.

- [ ] **Step 4: Synchronize the one lint lineage record and machine-check the frozen baseline**

Run lint once with the final explicit `Locale.getDefault()` expression and capture `.superpowers/sdd/agent-providers-task-2-lint.log`. With `apply_patch`, change only the old provider record's file from `SmartisaxAgentProviders.java` to `SmartisaxAgentProvider.kt` and its source line/line/column to the final expression. Do not regenerate the baseline or add `@SuppressLint`/`@Suppress`. Then assert exactly 60 issues, exactly one provider `DefaultLocale` record, Kotlin path present, deleted Java path absent, and `lowercase(Locale.getDefault())` in the recorded source line. Explicit locale means lint need not emit a new warning; the retained record is lineage metadata and must not conceal another issue.

```bash
./gradlew --no-daemon :apps:SmartisaxShell:lintDebug \
  2>&1 | tee .superpowers/sdd/agent-providers-task-2-lint.log
python3 - <<'PY'
import pathlib, xml.etree.ElementTree as ET
path = pathlib.Path('apps/SmartisaxShell/lint-baseline.xml')
root = ET.parse(path).getroot()
issues = root.findall('issue')
assert len(issues) == 60, len(issues)
matches = []
for issue in issues:
    location = issue.find('location')
    if issue.attrib.get('id') == 'DefaultLocale' and location is not None:
        if location.attrib.get('file', '').endswith('SmartisaxAgentProvider.kt'):
            matches.append((issue, location))
assert len(matches) == 1, matches
text = path.read_text('utf-8')
assert 'SmartisaxAgentProviders.java' not in text
assert 'lowercase(Locale.getDefault())' in matches[0][0].attrib['errorLine1']
PY
```

- [ ] **Step 5: Run focused GREEN and fresh ABI inspection**

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
bash -o pipefail -c '{
  python3 -m unittest \
    tests.test_r2_smartisax_agent_providers_migration \
    tests.test_r2_smartisax_kotlin_migration_baseline \
    tests.test_r2_smartisax_platform_controls_migration \
    tests.test_r2_smartisax_wireless_adb_migration \
    tests.test_r2_smartisax_quick_controls_migration \
    tests.test_r2_smartisax_theme_heading_migration \
    tests.test_r2_smartisax_momentary_bridge_migration \
    tests.test_r2_smartisax_input_controller_migration -v &&
  ./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
    --tests com.smartisax.browser.SmartisaxAgentProvidersCompatibilityTest
} 2>&1 | tee .superpowers/sdd/agent-providers-task-2-green.log'
smartisax_classes="apps/SmartisaxShell/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes:apps/SmartisaxShell/build/tmp/kotlin-classes/debug"
bash -o pipefail -c '/opt/homebrew/opt/openjdk@21/bin/javap -classpath "$1" -p -s \
  com.smartisax.browser.SmartisaxAgentProviders \
  com.smartisax.browser.SmartisaxAgentProviders\$Companion \
  com.smartisax.browser.SmartisaxAgentProvider \
  2>&1 | tee .superpowers/sdd/agent-providers-task-2-javap.log' _ "$smartisax_classes"
python3 - <<'PY'
import pathlib, re
text = pathlib.Path('.superpowers/sdd/agent-providers-task-2-javap.log').read_text()
assert re.search(r'^final class com\.smartisax\.browser\.SmartisaxAgentProviders \{', text, re.M)
assert 'private com.smartisax.browser.SmartisaxAgentProviders();' in text
assert text.count(' create(java.lang.String)') == 1
assert 'descriptor: (Ljava/lang/String;)Lcom/smartisax/browser/SmartisaxAgentProvider;' in text
assert 'throws java.io.IOException;' in text
assert re.search(r'^interface com\.smartisax\.browser\.SmartisaxAgentProvider \{', text, re.M)
assert ' INSTANCE;' not in text
assert 'create$default' not in text
PY
```

Expected: focused Python 30/30 (3 new + existing 27), unchanged 12/12 JUnit, and machine-checked effective factory/interface ABI.

- [ ] **Step 6: Run the Task 2 full gate**

```bash
bash -o pipefail -c '{
  ./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest --rerun-tasks &&
  ./gradlew --no-daemon :apps:SmartisaxShell:lintDebug &&
  python3 -m unittest discover -s tests -p "test_r2_smartisax_*.py" -v &&
  python3 tools/r2-agent0-offline-tests.py &&
  test "$(find apps/SmartisaxShell/src -name "*.java" | wc -l | tr -d " ")" = 10 &&
  test "$(find apps/SmartisaxShell/src -name "*.java" -print0 | xargs -0 wc -l | tail -n 1 | awk "{print \$1}")" = 7308 &&
  test "$(find apps/SmartisaxShell/src -name "*.kt" | wc -l | tr -d " ")" = 25 &&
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
git add \
  apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt \
  apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProviders.java \
  apps/SmartisaxShell/lint-baseline.xml \
  tests/test_r2_smartisax_agent_providers_migration.py \
  tests/test_r2_smartisax_kotlin_migration_baseline.py \
  tests/test_r2_smartisax_platform_controls_migration.py \
  tests/test_r2_smartisax_wireless_adb_migration.py \
  tests/test_r2_smartisax_quick_controls_migration.py \
  tests/test_r2_smartisax_theme_heading_migration.py \
  tests/test_r2_smartisax_momentary_bridge_migration.py \
  tests/test_r2_smartisax_input_controller_migration.py \
  tools/r2-agent0-offline-tests.py
git commit -m "refactor(shell): migrate agent providers to Kotlin"
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/review-package \
  "$(sed -n '1p' .superpowers/sdd/agent-providers-task-2-base.txt)" HEAD \
  .superpowers/sdd/agent-providers-task-2-review.diff
```

Create `.superpowers/sdd/agent-providers-task-2-report.md` with RED cause, focused/full tests, `javap`, lint 60, offline checker, 10/7308/25, seven frozen hashes and no-device/no-public-network statement. Repair and re-review every Critical/Important item before slice completion.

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
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest --rerun-tasks
python3 - <<'PY'
import pathlib, xml.etree.ElementTree as ET
files = list(pathlib.Path('apps/SmartisaxShell/build/test-results/testDebugUnitTest').glob('TEST-*.xml'))
assert len(files) == 28, len(files)
roots = [ET.parse(path).getroot() for path in files]
assert sum(int(root.attrib['tests']) for root in roots) == 155
assert sum(int(root.attrib['failures']) + int(root.attrib['errors']) for root in roots) == 0
PY
smartisax_classes="apps/SmartisaxShell/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes:apps/SmartisaxShell/build/tmp/kotlin-classes/debug"
bash -o pipefail -c '/opt/homebrew/opt/openjdk@21/bin/javap -classpath "$1" -p -s \
  com.smartisax.browser.SmartisaxAgentProviders \
  com.smartisax.browser.SmartisaxAgentProviders\$Companion \
  com.smartisax.browser.SmartisaxAgentProvider \
  2>&1 | tee .superpowers/sdd/agent-providers-full-slice-javap.log' _ "$smartisax_classes"
python3 - <<'PY'
import pathlib, re
text = pathlib.Path('.superpowers/sdd/agent-providers-full-slice-javap.log').read_text()
assert re.search(r'^final class com\.smartisax\.browser\.SmartisaxAgentProviders \{', text, re.M)
assert 'private com.smartisax.browser.SmartisaxAgentProviders();' in text
assert text.count(' create(java.lang.String)') == 1
assert 'descriptor: (Ljava/lang/String;)Lcom/smartisax/browser/SmartisaxAgentProvider;' in text
assert 'throws java.io.IOException;' in text
assert re.search(r'^interface com\.smartisax\.browser\.SmartisaxAgentProvider \{', text, re.M)
assert ' INSTANCE;' not in text
assert 'create$default' not in text
PY
./gradlew --no-daemon :apps:SmartisaxShell:lintDebug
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
test "$(find apps/SmartisaxShell/src -name '*.kt' | wc -l | tr -d ' ')" = 25
while read -r smartisax_source_path smartisax_expected_sha; do
  test "$(shasum -a 256 "$smartisax_source_path" | awk '{print $1}')" = "$smartisax_expected_sha"
done <<'HASHES'
apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentConfig.kt 34c05fadb47a1acb2a884e692f59aafea1ad6726a497a9f3939776ce210f442d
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

Expected evidence: 40/40 Smartisax Python, 155/155 JVM, lint, signed release build, `PASS_AGENT0_OFFLINE_TESTS`, APK verifier, semantic manifest comparison, four exact ABIs, APK/checksum-manifest equality, fresh provider/interface `javap`, 10/7308/25, frozen neighbors, clean tree, at least 50 GiB and no device/public-network command.

Generate `.superpowers/sdd/agent-providers-full-slice-review.diff` with `review-package 0c546aed2dd19bc8d17baf20cf7897b27a461bf3 HEAD` and `.superpowers/sdd/agent-providers-full-slice-verification.md`. Dispatch a fresh independent full-slice reviewer and require separate Specification compliance and Code quality approvals with no unresolved Critical/Important issue; record both in the ledger.

Do not use `finishing-a-development-branch`: the Kotlin-native migration continues through separately planned Phase 4 slices. Stop after full-slice approval; do not migrate Screen Capture, Projection, Agent Runtime, One Step, Portal, Accessibility, WebRTC or Activity from this plan.
