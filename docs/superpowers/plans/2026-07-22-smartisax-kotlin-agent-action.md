# Smartisax Kotlin Agent Action Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Characterize the Java-visible Agent action contract, then migrate `SmartisaxAgentAction` into Kotlin without changing parsing, validation, JSON, checked-exception, or same-package Java behavior.

**Architecture:** Keep the already-migrated private `SmartisaxAgentProvider` interface and the new private Kotlin `SmartisaxAgentAction` in the same source file. Co-location is deliberate: Kotlin has no package-private source modifier, while file-private top-level declarations compile to non-public JVM classes that remain callable by existing Java sources in `com.smartisax.browser`. Leave the network provider implementations, config, runtime, Web bridge, Android services and device control paths unchanged.

**Tech Stack:** Gradle 8.13, AGP 8.13.2, Kotlin 2.3.21, JDK 21, compileSdk 35, minSdk/targetSdk 30, Robolectric 4.16.1, JUnit 4, `org.json`, Python unittest.

## Global Constraints

- Work only in `${HOME}/Documents/Smartisax/.worktrees/smartisax-kotlin-platform-controls` on `codex/kotlin-platform-controls`.
- Tested starting commit is `285281474ad15c0bb2430a0141068a68a9dbd769`; `main` and `origin/main` must remain untouched.
- Approved design: `docs/superpowers/specs/2026-07-21-smartisax-kotlin-native-dock-design.md`.
- Preceding tested slice: `docs/superpowers/plans/2026-07-22-smartisax-kotlin-platform-controls.md`.
- Keep package `com.smartisax.browser`, versionName `0.7.19`, versionCode `70`, minSdk/targetSdk `30`, manifest, signing identity, WebRTC AAR, four packaged ABIs and generated shell assets unchanged.
- Preserve the current non-public/final `SmartisaxAgentAction` JVM class boundary, private constructor, Java field names, static method names, checked exceptions, exact error strings, aliases, sentinels, clamping, US-locale case conversion, Java `String.trim()` boundary semantics, JSON field order and schema text.
- Preserve the current non-public `SmartisaxAgentProvider` JVM interface and Java-callable `id()`, `needsVision()` and checked-exception `plan(StepRequest)` methods.
- Do not behavior-edit `SmartisaxAgentProviders.java`, `SmartisaxAgentConfig.java`, `SmartisaxAgentRuntime.java`, `ShellBridge.java`, `SmartisaxAccessibilityService.java`, `SmartisaxOneStepController.java`, Portal, WebRTC, projection, input, screen capture, quick controls or Android services.
- Do not add coroutines, network calls, dependencies, timeouts, protocol fields, action types or validation rules.
- Production Java count intentionally changes from `15 / 10306 lines` to `14 / 9971 lines` only because the 335-line `SmartisaxAgentAction.java` is deleted. Production Kotlin file count remains exactly `3` because its implementation is added to the existing provider file.
- Use TDD for the production migration: Task 1 freezes the current Java behavior; Task 2 first changes the source-migration assertions and records the expected RED, then performs the minimal Kotlin conversion and records GREEN.
- Every task uses a fresh implementation subagent with model `gpt-5.6-sol` explicitly selected. Only one implementation subagent may write the shared worktree at a time.
- Task 1 produces `.superpowers/sdd/task-1-report.md` and `.superpowers/sdd/task-1-review.diff`; Task 2 produces `.superpowers/sdd/task-2-report.md` and `.superpowers/sdd/task-2-review.diff`. A fresh independent reviewer must return separate **Specification compliance** and **Code quality** conclusions. Repair and re-review every Critical or Important finding before continuing.
- Maintain `.superpowers/sdd/progress.md`; reconcile it with `git log --oneline 2852814..HEAD` before dispatching work after any compaction.
- Stay offline-only. Do not run ADB, fastboot, install, flash, reboot, erase, uninstall, clear-data, package queries, screenshots or any physical-device script.
- Enforce at least 50 GiB available before Task 1 and at the slice completion gate:

```bash
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
```

## File and Responsibility Map

Production files:

- Delete: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentAction.java` — replaced only after its complete behavior is characterized.
- Modify: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt` — retains the Provider interface and gains the co-located private Action model/parser/serializer.

Test files:

- Create: `apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxAgentActionCompatibilityTest.java` — same-package Java compilation, reflection and behavior characterization across both source languages.
- Modify: `apps/SmartisaxShell/test/com/smartisax/browser/KotlinMigrationContractTest.kt` — use reflection for the file-private Action return type after Kotlin co-location.
- Modify: `tests/test_r2_smartisax_kotlin_migration_baseline.py` — locks the intentional Java deletion and Kotlin co-location.

The factory and HTTP implementation remain in `SmartisaxAgentProviders.java`. This slice does not migrate them: they contain networking and provider-envelope behavior, whereas the approved Phase 2 boundary for this plan is the pure Action model/parser plus the already-Kotlin Provider interface.

## Execution and Review Loop

For Task 1, record its starting commit in `.superpowers/sdd/task-1-base.txt`, write the
scope to `.superpowers/sdd/task-1-brief.md`, retain command output in the exact Task 1 log
paths below, and generate `.superpowers/sdd/task-1-review.diff`. For Task 2, use the same
sequence with `.superpowers/sdd/task-2-base.txt`, `.superpowers/sdd/task-2-brief.md`, the
exact Task 2 log paths below, and `.superpowers/sdd/task-2-review.diff`.

For both tasks:

1. Dispatch one fresh implementation subagent with explicit model `gpt-5.6-sol` and only the matching brief.
2. Inspect the commit and diff locally and rerun the focused verification; do not rely only on the implementer's report.
3. Use `apply_patch` to create the exact report path. Record starting/ending commits, changed files, RED or characterization evidence, GREEN evidence, full gate, known limits and an explicit no-device statement.
4. Dispatch a fresh read-only reviewer against the fixed review diff. Require exactly separate `Specification compliance: APPROVED|CHANGES_REQUIRED` and `Code quality: APPROVED|CHANGES_REQUIRED` conclusions.
5. Return all Critical/Important findings to the same implementer, require a non-amended repair commit, regenerate the same fixed review diff and re-review.
6. Use `apply_patch` to append the task commit(s), evidence paths and both review conclusions to `.superpowers/sdd/progress.md` before continuing.

---

### Task 1: Freeze the same-package Java Agent Action contract

**Files:**

- Create: `apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxAgentActionCompatibilityTest.java`

**Interfaces:**

- Consumes: the current Java `SmartisaxAgentAction` at commit `2852814`.
- Produces: a Java-compiled characterization suite that must pass unchanged against both the Java implementation and the later Kotlin implementation.

- [ ] **Step 0: Prepare fixed Task 1 evidence paths**

```bash
mkdir -p .superpowers/sdd
git rev-parse HEAD | tee .superpowers/sdd/task-1-base.txt
```

Expected: the file contains the reviewed plan commit. Use `apply_patch` to create
`.superpowers/sdd/task-1-brief.md` with the Task 1 goal, allowed file, starting commit,
TDD/characterization command, commit message, review requirements and explicit offline-only
boundary stated in this task.

- [ ] **Step 1: Add the Java compatibility test**

Create the following file exactly. Robolectric supplies the real `org.json` behavior that Android's local stub does not implement.

```java
package com.smartisax.browser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public final class SmartisaxAgentActionCompatibilityTest {
    @Test
    public void jvmShapeAndSchemaStayJavaCompatible() throws Exception {
        Class<?> type = Class.forName("com.smartisax.browser.SmartisaxAgentAction");
        assertFalse(Modifier.isPublic(type.getModifiers()));
        assertTrue(Modifier.isFinal(type.getModifiers()));
        Constructor<?> constructor = type.getDeclaredConstructor(
                String.class,
                int.class, int.class, int.class, int.class, int.class, int.class, int.class,
                String.class, String.class, String.class, String.class, String.class,
                double.class);
        assertTrue(Modifier.isPrivate(constructor.getModifiers()));
        assertInstanceField(type, "type", String.class);
        assertInstanceField(type, "x", int.class);
        assertInstanceField(type, "y", int.class);
        assertInstanceField(type, "x1", int.class);
        assertInstanceField(type, "y1", int.class);
        assertInstanceField(type, "x2", int.class);
        assertInstanceField(type, "y2", int.class);
        assertInstanceField(type, "durationMs", int.class);
        assertInstanceField(type, "key", String.class);
        assertInstanceField(type, "operation", String.class);
        assertInstanceField(type, "nodeId", String.class);
        assertInstanceField(type, "message", String.class);
        assertInstanceField(type, "summary", String.class);
        assertInstanceField(type, "confidence", double.class);
        assertEquals(double.class, type.getDeclaredField("LOW_CONFIDENCE_THRESHOLD").getType());
        assertTrue(Modifier.isStatic(type.getDeclaredField("LOW_CONFIDENCE_THRESHOLD").getModifiers()));
        assertTrue(Modifier.isFinal(type.getDeclaredField("LOW_CONFIDENCE_THRESHOLD").getModifiers()));
        assertEquals(0.35d, SmartisaxAgentAction.LOW_CONFIDENCE_THRESHOLD, 0.0d);
        Method parse = type.getDeclaredMethod("parseModelText", String.class);
        assertTrue(Modifier.isStatic(parse.getModifiers()));
        assertEquals(type, parse.getReturnType());
        assertEquals(
                Arrays.asList(IOException.class, JSONException.class),
                Arrays.asList(parse.getExceptionTypes()));
        Method fromJson = type.getDeclaredMethod("fromJson", JSONObject.class);
        assertTrue(Modifier.isStatic(fromJson.getModifiers()));
        assertEquals(type, fromJson.getReturnType());
        assertEquals(Arrays.asList(IOException.class), Arrays.asList(fromJson.getExceptionTypes()));
        Method lowConfidence = type.getDeclaredMethod("isLowConfidence");
        assertFalse(Modifier.isStatic(lowConfidence.getModifiers()));
        assertEquals(boolean.class, lowConfidence.getReturnType());
        assertEquals(0, lowConfidence.getExceptionTypes().length);
        Method toJson = type.getDeclaredMethod("toJson");
        assertFalse(Modifier.isStatic(toJson.getModifiers()));
        assertEquals(JSONObject.class, toJson.getReturnType());
        assertEquals(Arrays.asList(JSONException.class), Arrays.asList(toJson.getExceptionTypes()));
        Method schema = type.getDeclaredMethod("schemaText");
        assertTrue(Modifier.isStatic(schema.getModifiers()));
        assertEquals(String.class, schema.getReturnType());
        assertEquals(0, schema.getExceptionTypes().length);
        assertEquals(
                "{\"type\":\"click_node|tap|swipe|key|wait|one_step|finish|ask_user\","
                        + "\"confidence\":0.0-1.0,\"summary\":\"short reason\","
                        + "\"nodeId\":\"nodeId from accessibilityTree.nodes, for click_node\","
                        + "\"x\":0-10000,\"y\":0-10000,"
                        + "\"x1\":0-10000,\"y1\":0-10000,\"x2\":0-10000,\"y2\":0-10000,"
                        + "\"durationMs\":250-5000,\"key\":\"BACK|HOME\","
                        + "\"operation\":\"enter|exit\","
                        + "\"message\":\"only for finish or ask_user\"}",
                SmartisaxAgentAction.schemaText());
    }

    @Test
    public void tapAndSwipeParsingPreserveFieldsSentinelsClampsAndJsonOrder() throws Exception {
        SmartisaxAgentAction tap = from("{\"type\":\"tap\",\"x\":0,\"y\":10000,"
                + "\"confidence\":0.8,\"summary\":\" tap target \"}");
        assertEquals("tap", tap.type);
        assertEquals(0, tap.x);
        assertEquals(10000, tap.y);
        assertEquals(-1, tap.x1);
        assertEquals(0.8d, tap.confidence, 0.0d);
        assertFalse(tap.isLowConfidence());
        assertEquals(
                "{\"type\":\"tap\",\"confidence\":0.8,\"summary\":\"tap target\",\"x\":0,\"y\":10000}",
                tap.toJson().toString());

        SmartisaxAgentAction swipeLow = from("{\"type\":\"swipe\",\"x1\":1,\"y1\":2,"
                + "\"x2\":3,\"y2\":4,\"duration\":1,\"confidence\":0.34}");
        assertEquals(50, swipeLow.durationMs);
        assertTrue(swipeLow.isLowConfidence());
        assertEquals(
                "{\"type\":\"swipe\",\"confidence\":0.34,\"x1\":1,\"y1\":2,"
                        + "\"x2\":3,\"y2\":4,\"durationMs\":50}",
                swipeLow.toJson().toString());
        SmartisaxAgentAction swipeHigh = from("{\"type\":\"swipe\",\"x1\":1,\"y1\":2,"
                + "\"x2\":3,\"y2\":4,\"durationMs\":9000}");
        assertEquals(1500, swipeHigh.durationMs);
        assertEquals(0.5d, swipeHigh.confidence, 0.0d);
        SmartisaxAgentAction swipeDefault = from(
                "{\"type\":\"swipe\",\"x1\":1,\"y1\":2,\"x2\":3,\"y2\":4}");
        assertEquals(240, swipeDefault.durationMs);
        assertFalse(from("{\"type\":\"wait\",\"confidence\":0.35}").isLowConfidence());
        assertTrue(from("{\"type\":\"wait\",\"confidence\":0.349999}").isLowConfidence());
    }

    @Test
    public void aliasesAndActionSpecificNormalizationStayExact() throws Exception {
        SmartisaxAgentAction key = from("{\"action\":\"press-key\",\"key\":\" back \"}");
        assertEquals("key", key.type);
        assertEquals("BACK", key.key);
        assertEquals("{\"type\":\"key\",\"confidence\":0.5,\"key\":\"BACK\"}", key.toJson().toString());

        assertEquals(750, from("{\"type\":\"wait\"}").durationMs);
        assertEquals(250, from("{\"type\":\"wait\",\"duration\":2}").durationMs);
        assertEquals(5000, from("{\"type\":\"wait\",\"durationMs\":9000}").durationMs);
        for (String type : Arrays.asList("onestep", "one-step-mode", "sidebar")) {
            assertEquals("one_step", from("{\"type\":\"" + type + "\",\"operation\":\"enter\"}").type);
        }
        for (String operation : Arrays.asList("open", "show", "right", "enter-right", "enter", "start")) {
            assertEquals("enter", from("{\"type\":\"one_step\",\"operation\":\""
                    + operation + "\"}").operation);
        }
        for (String operation : Arrays.asList("close", "hide", "leave", "reset", "off", "exit", "stop")) {
            assertEquals("exit", from("{\"type\":\"one_step\",\"operation\":\""
                    + operation + "\"}").operation);
        }

        SmartisaxAgentAction node = from("{\"type\":\"node-click\",\"node_id\":\"n0123456789\"}");
        assertEquals("click_node", node.type);
        assertEquals("n0123456789", node.nodeId);
        assertEquals(
                "{\"type\":\"click_node\",\"confidence\":0.5,\"nodeId\":\"n0123456789\"}",
                node.toJson().toString());
        assertEquals(
                "click_node",
                from("{\"type\":\"accessibility-click\",\"nodeId\":\"nabcdef0123\"}").type);
        assertEquals("finish", from("{\"type\":\"done\"}").type);
    }

    @Test
    public void finishAskUserAndLegacyTrimBoundariesStayExact() throws Exception {
        SmartisaxAgentAction finish = from("{\"type\":\"complete\",\"confidence\":0.1,"
                + "\"reason\":\" reason \",\"message\":\" done \"}");
        assertEquals("finish", finish.type);
        assertEquals(0.5d, finish.confidence, 0.0d);
        assertEquals("reason", finish.summary);
        assertEquals("done", finish.message);

        SmartisaxAgentAction ask = from("{\"type\":\"ask_user\",\"message\":\"\u001f question \u00a0\"}");
        assertEquals("question \u00a0", ask.message);
        assertEquals("{\"type\":\"ask_user\",\"confidence\":0.5,\"message\":\"question  \"}", ask.toJson().toString());
        assertEquals(
                "Need user input before continuing.",
                from("{\"type\":\"ask_user\"}").message);

        String longMessage = "x".repeat(230);
        SmartisaxAgentAction limited = from(new JSONObject()
                .put("type", "finish")
                .put("message", longMessage)
                .toString());
        assertEquals(220, limited.message.length());
        SmartisaxAgentAction summaryLimited = from(new JSONObject()
                .put("type", "wait")
                .put("summary", "s".repeat(170))
                .toString());
        assertEquals(160, summaryLimited.summary.length());
    }

    @Test
    public void wrappedModelJsonAndStringActionFormsStayExact() throws Exception {
        SmartisaxAgentAction nested = SmartisaxAgentAction.parseModelText(
                "prefix ```json {\"action\":{\"type\":\"tap\",\"x\":12,\"y\":34,"
                        + "\"summary\":\"brace } and \\\"quote\\\"\"}} ``` suffix");
        assertEquals("tap", nested.type);
        assertEquals(12, nested.x);
        assertEquals(34, nested.y);
        assertEquals("brace } and \"quote\"", nested.summary);

        SmartisaxAgentAction stringAction = SmartisaxAgentAction.parseModelText(
                "{\"action\":\"done\",\"message\":\"complete\"}");
        assertEquals("finish", stringAction.type);
        assertEquals("complete", stringAction.message);
    }

    @Test
    public void invalidInputsKeepExactIOExceptionMessages() throws Exception {
        assertIOException("empty_model_response", () -> SmartisaxAgentAction.parseModelText(null));
        assertIOException("model_response_missing_json_object", () -> SmartisaxAgentAction.parseModelText("none"));
        assertIOException("model_response_unclosed_json_object", () -> SmartisaxAgentAction.parseModelText("{\"type\":\"tap\""));
        assertIOException("missing_coordinate_x", () -> from("{\"type\":\"tap\",\"y\":1}"));
        assertIOException("coordinate_out_of_range_x", () -> from("{\"type\":\"tap\",\"x\":-1,\"y\":1}"));
        assertIOException("coordinate_out_of_range_y", () -> from("{\"type\":\"tap\",\"x\":1,\"y\":10001}"));
        assertIOException("unsupported_key_POWER", () -> from("{\"type\":\"key\",\"key\":\"power\"}"));
        assertIOException("unsupported_one_step_operation_middle", () -> from("{\"type\":\"one_step\",\"operation\":\"middle\"}"));
        assertIOException("invalid_accessibility_node_id", () -> from("{\"type\":\"click_node\",\"nodeId\":\"n123\"}"));
        assertIOException("unsupported_agent_action_launch", () -> from("{\"type\":\"launch\"}"));
    }

    private static SmartisaxAgentAction from(String json) throws Exception {
        return SmartisaxAgentAction.fromJson(new JSONObject(json));
    }

    private static void assertInstanceField(Class<?> owner, String name, Class<?> expectedType)
            throws Exception {
        assertEquals(expectedType, owner.getDeclaredField(name).getType());
        assertTrue(Modifier.isFinal(owner.getDeclaredField(name).getModifiers()));
        assertFalse(Modifier.isStatic(owner.getDeclaredField(name).getModifiers()));
    }

    private static void assertIOException(String expected, ThrowingRunnable runnable) throws Exception {
        try {
            runnable.run();
            fail("expected IOException: " + expected);
        } catch (IOException error) {
            assertEquals(expected, error.getMessage());
        }
    }

    private interface ThrowingRunnable {
        void run() throws Exception;
    }
}
```

The exact primary-constructor lookup is the compatibility assertion. Kotlin may emit an
additional synthetic bridge constructor for private companion access; that compiler artifact is
allowed, but it must not replace or widen the exact private 14-parameter constructor.

- [ ] **Step 2: Run the characterization test against the Java implementation**

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
bash -o pipefail -c './gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.SmartisaxAgentActionCompatibilityTest \
  2>&1 | tee .superpowers/sdd/task-1-characterization.log'
```

Expected: `BUILD SUCCESSFUL`; all six characterization methods pass against `SmartisaxAgentAction.java`. This is a GREEN characterization baseline, not the production-migration RED.

- [ ] **Step 3: Run the task gate**

```bash
bash -o pipefail -c '{
  ./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest &&
  python3 -m unittest \
    tests.test_r2_smartisax_kotlin_migration_baseline \
    tests.test_r2_smartisax_platform_controls_migration -v &&
  git diff --check
} 2>&1 | tee .superpowers/sdd/task-1-gate.log'
```

Expected: JVM and Python tests pass, the production tree remains unchanged, and `git diff --check` exits 0.

- [ ] **Step 4: Commit**

```bash
git add apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxAgentActionCompatibilityTest.java
git commit -m "test(shell): characterize agent action contract"
```

- [ ] **Step 5: Retain the Task 1 report and review package**

```bash
git diff --binary "$(sed -n '1p' .superpowers/sdd/task-1-base.txt)"..HEAD \
  | tee .superpowers/sdd/task-1-review.diff >/dev/null
test -s .superpowers/sdd/task-1-characterization.log
test -s .superpowers/sdd/task-1-gate.log
test -s .superpowers/sdd/task-1-review.diff
```

Use `apply_patch` to create `.superpowers/sdd/task-1-report.md`. Record the two exact commit
IDs, the single test file, six characterization methods, both log paths, gate results, known
limits and the explicit statement that no device command ran. Dispatch the independent reviewer
with the brief, report and fixed review diff; after approval, use `apply_patch` to append both
review conclusions to `.superpowers/sdd/progress.md`.

---

### Task 2: Migrate Agent Action into the private Kotlin provider module

**Files:**

- Modify: `tests/test_r2_smartisax_kotlin_migration_baseline.py`
- Delete: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentAction.java`
- Modify: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt`
- Modify: `apps/SmartisaxShell/test/com/smartisax/browser/KotlinMigrationContractTest.kt`

**Interfaces:**

- Consumes: Task 1's Java compatibility suite and the existing Java callers in `SmartisaxAgentProviders` and `SmartisaxAgentRuntime`.
- Produces: non-public JVM classes `SmartisaxAgentAction` and `SmartisaxAgentProvider`, with the Action implementation entirely in Kotlin and no Java caller edits.

- [ ] **Step 0: Prepare fixed Task 2 evidence paths**

```bash
mkdir -p .superpowers/sdd
git rev-parse HEAD | tee .superpowers/sdd/task-2-base.txt
```

Expected: the file contains the independently approved Task 1 head. Use `apply_patch` to create
`.superpowers/sdd/task-2-brief.md` with the Task 2 goal, four allowed files, starting commit,
required RED/GREEN commands, commit message, review requirements and offline-only boundary.

- [ ] **Step 1: Change the source-migration assertions first**

In `test_current_source_contract`, replace the Java/Kotlin count assertions with:

```python
        self.assertEqual(baseline["java"]["file_count"], 14)
        self.assertEqual(baseline["java"]["line_count"], 9971)
        self.assertEqual(baseline["kotlin"]["file_count"], 3)
        self.assertGreater(baseline["kotlin"]["line_count"], 0)
```

Replace `test_first_production_interface_is_kotlin` with:

```python
    def test_agent_action_and_provider_are_co_located_in_kotlin(self):
        source = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
        provider = source / "SmartisaxAgentProvider.kt"
        self.assertFalse((source / "SmartisaxAgentProvider.java").exists())
        self.assertFalse((source / "SmartisaxAgentAction.java").exists())
        self.assertTrue(provider.exists())
        text = provider.read_text("utf-8")
        self.assertEqual(text.count("private interface SmartisaxAgentProvider"), 1)
        self.assertEqual(text.count("private class SmartisaxAgentAction"), 1)
        self.assertEqual(len(list(source.glob("*.java"))), 14)
```

Then replace the direct Kotlin reference in `agentProviderRetainsJavaVisibleContract`:

```kotlin
        val actionType = Class.forName("com.smartisax.browser.SmartisaxAgentAction")
        assertFalse(Modifier.isPublic(actionType.modifiers))
        assertTrue(Modifier.isFinal(actionType.modifiers))
        val plan = type.getMethod("plan", SmartisaxAgentRuntime.StepRequest::class.java)
        assertEquals(actionType, plan.returnType)
        assertTrue(plan.exceptionTypes.contains(Exception::class.java))
```

This replaces the existing block that compares `plan.returnType` with
`SmartisaxAgentAction::class.java`. File-private Kotlin declarations are intentionally invisible
to other Kotlin source files even though their package-private JVM classes remain callable from
same-package Java.

- [ ] **Step 2: Run the source test and capture RED**

```bash
bash -o pipefail -c 'set +e
python3 -m unittest \
  tests.test_r2_smartisax_kotlin_migration_baseline.SmartisaxKotlinMigrationBaselineTest.test_current_source_contract \
  tests.test_r2_smartisax_kotlin_migration_baseline.SmartisaxKotlinMigrationBaselineTest.test_agent_action_and_provider_are_co_located_in_kotlin -v \
  2>&1 | tee .superpowers/sdd/task-2-red.log
status=${PIPESTATUS[0]}
set -e
test "$status" -ne 0'
```

Expected: both tests fail because Java still reports `15 / 10306`, `SmartisaxAgentAction.java` still exists, and the Kotlin provider file does not yet declare the Action class. Record the failing assertion output in `.superpowers/sdd/task-2-report.md`.

- [ ] **Step 3: Delete the Java Action and replace the provider file with the complete Kotlin module**

Delete `SmartisaxAgentAction.java`, then replace `SmartisaxAgentProvider.kt` with:

```kotlin
package com.smartisax.browser

import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

private interface SmartisaxAgentProvider {
    fun id(): String

    fun needsVision(): Boolean

    @Throws(Exception::class)
    fun plan(request: SmartisaxAgentRuntime.StepRequest): SmartisaxAgentAction
}

private class SmartisaxAgentAction private constructor(
    @JvmField val type: String,
    @JvmField val x: Int,
    @JvmField val y: Int,
    @JvmField val x1: Int,
    @JvmField val y1: Int,
    @JvmField val x2: Int,
    @JvmField val y2: Int,
    @JvmField val durationMs: Int,
    @JvmField val key: String,
    @JvmField val operation: String,
    @JvmField val nodeId: String,
    @JvmField val message: String,
    @JvmField val summary: String,
    @JvmField val confidence: Double,
) {
    fun isLowConfidence(): Boolean = confidence < LOW_CONFIDENCE_THRESHOLD

    @Throws(JSONException::class)
    fun toJson(): JSONObject {
        val json = JSONObject()
            .put("type", type)
            .put("confidence", confidence)
        if (summary.isNotEmpty()) {
            json.put("summary", summary)
        }
        when (type) {
            "tap" -> json.put("x", x).put("y", y)
            "swipe" -> json
                .put("x1", x1)
                .put("y1", y1)
                .put("x2", x2)
                .put("y2", y2)
                .put("durationMs", durationMs)
            "key" -> json.put("key", key)
            "wait" -> json.put("durationMs", durationMs)
            "one_step" -> json.put("operation", operation)
            "click_node" -> json.put("nodeId", nodeId)
            "ask_user", "finish" -> json.put("message", message)
        }
        return json
    }

    companion object {
        const val LOW_CONFIDENCE_THRESHOLD = 0.35

        @JvmStatic
        @Throws(IOException::class, JSONException::class)
        fun parseModelText(text: String?): SmartisaxAgentAction {
            val root = JSONObject(extractJsonObject(text))
            val actionValue = root.opt("action")
            val actionJson = if (actionValue is JSONObject) actionValue else root
            if (actionValue is String && !actionJson.has("type")) {
                actionJson.put("type", actionValue)
            }
            return fromJson(actionJson)
        }

        @JvmStatic
        @Throws(IOException::class)
        fun fromJson(json: JSONObject): SmartisaxAgentAction {
            val rawType = json.optString("type", json.optString("action", "")).trimLegacy()
            val type = when (val normalized = rawType.lowercase(Locale.US).replace('-', '_')) {
                "press_key" -> "key"
                "onestep", "one_step_mode", "sidebar" -> "one_step"
                "done", "complete" -> "finish"
                else -> normalized
            }
            val confidence = if (json.has("confidence")) json.optDouble("confidence", 0.0) else 0.5
            val summary = trimForModel(json.optString("summary", json.optString("reason", "")), 160)
            return when (type) {
                "tap" -> action(
                    type = type,
                    x = normalized(json, "x"),
                    y = normalized(json, "y"),
                    summary = summary,
                    confidence = confidence,
                )
                "swipe" -> action(
                    type = type,
                    x1 = normalized(json, "x1"),
                    y1 = normalized(json, "y1"),
                    x2 = normalized(json, "x2"),
                    y2 = normalized(json, "y2"),
                    durationMs = clamp(json.optInt("durationMs", json.optInt("duration", 240)), 50, 1500),
                    summary = summary,
                    confidence = confidence,
                )
                "key" -> {
                    val key = json.optString("key", "").trimLegacy().uppercase(Locale.US)
                    if (key != "BACK" && key != "HOME") {
                        throw IOException("unsupported_key_$key")
                    }
                    action(type = type, key = key, summary = summary, confidence = confidence)
                }
                "wait" -> action(
                    type = type,
                    durationMs = clamp(json.optInt("durationMs", json.optInt("duration", 750)), 250, 5000),
                    summary = summary,
                    confidence = confidence,
                )
                "one_step" -> action(
                    type = type,
                    operation = normalizedOperation(json),
                    summary = summary,
                    confidence = confidence,
                )
                "click_node", "node_click", "accessibility_click" -> action(
                    type = "click_node",
                    nodeId = normalizedNodeId(json),
                    summary = summary,
                    confidence = confidence,
                )
                "finish" -> action(
                    type = type,
                    message = trimForModel(json.optString("message", summary), 220),
                    summary = summary,
                    confidence = java.lang.Math.max(confidence, 0.5),
                )
                "ask_user" -> action(
                    type = type,
                    message = trimForModel(
                        json.optString("message", "Need user input before continuing."),
                        220,
                    ),
                    summary = summary,
                    confidence = confidence,
                )
                else -> throw IOException("unsupported_agent_action_$rawType")
            }
        }

        @JvmStatic
        fun schemaText(): String = "{" +
            "\"type\":\"click_node|tap|swipe|key|wait|one_step|finish|ask_user\"," +
            "\"confidence\":0.0-1.0," +
            "\"summary\":\"short reason\"," +
            "\"nodeId\":\"nodeId from accessibilityTree.nodes, for click_node\"," +
            "\"x\":0-10000,\"y\":0-10000," +
            "\"x1\":0-10000,\"y1\":0-10000,\"x2\":0-10000,\"y2\":0-10000," +
            "\"durationMs\":250-5000," +
            "\"key\":\"BACK|HOME\"," +
            "\"operation\":\"enter|exit\"," +
            "\"message\":\"only for finish or ask_user\"" +
            "}"

        private fun action(
            type: String,
            x: Int = -1,
            y: Int = -1,
            x1: Int = -1,
            y1: Int = -1,
            x2: Int = -1,
            y2: Int = -1,
            durationMs: Int = 0,
            key: String = "",
            operation: String = "",
            nodeId: String = "",
            message: String = "",
            summary: String,
            confidence: Double,
        ): SmartisaxAgentAction = SmartisaxAgentAction(
            type,
            x,
            y,
            x1,
            y1,
            x2,
            y2,
            durationMs,
            key,
            operation,
            nodeId,
            message,
            summary,
            confidence,
        )

        @Throws(IOException::class)
        private fun normalizedNodeId(json: JSONObject): String {
            val value = json.optString("nodeId", json.optString("node_id", "")).trimLegacy()
            if (!value.matches(Regex("n[0-9a-fA-F]{10}"))) {
                throw IOException("invalid_accessibility_node_id")
            }
            return value
        }

        @Throws(IOException::class)
        private fun normalizedOperation(json: JSONObject): String {
            val raw = json.optString(
                "operation",
                json.optString("mode", json.optString("state", "")),
            ).trimLegacy()
            return when (raw.lowercase(Locale.US).replace('-', '_')) {
                "open", "show", "right", "enter_right", "enter", "start" -> "enter"
                "close", "hide", "leave", "reset", "off", "exit", "stop" -> "exit"
                else -> throw IOException("unsupported_one_step_operation_$raw")
            }
        }

        @Throws(IOException::class)
        private fun normalized(json: JSONObject, key: String): Int {
            if (!json.has(key)) {
                throw IOException("missing_coordinate_$key")
            }
            val value = json.optInt(key, -1)
            if (value < 0 || value > 10000) {
                throw IOException("coordinate_out_of_range_$key")
            }
            return value
        }

        private fun clamp(value: Int, minimum: Int, maximum: Int): Int =
            max(minimum, min(maximum, value))

        private fun trimForModel(value: String?, maximum: Int): String {
            val trimmed = value.orEmpty().trimLegacy()
            return if (trimmed.length <= maximum) trimmed else trimmed.substring(0, maximum)
        }

        private fun String.trimLegacy(): String {
            var start = 0
            var end = length
            while (start < end && this[start].code <= 0x20) start += 1
            while (end > start && this[end - 1].code <= 0x20) end -= 1
            return substring(start, end)
        }

        @Throws(IOException::class)
        private fun extractJsonObject(text: String?): String {
            if (text == null) {
                throw IOException("empty_model_response")
            }
            val start = text.indexOf('{')
            if (start < 0) {
                throw IOException("model_response_missing_json_object")
            }
            var inString = false
            var escaped = false
            var depth = 0
            for (index in start until text.length) {
                val character = text[index]
                if (escaped) {
                    escaped = false
                    continue
                }
                if (character == '\\') {
                    escaped = inString
                    continue
                }
                if (character == '"') {
                    inString = !inString
                    continue
                }
                if (inString) continue
                if (character == '{') {
                    depth += 1
                } else if (character == '}') {
                    depth -= 1
                    if (depth == 0) {
                        return text.substring(start, index + 1)
                    }
                }
            }
            throw IOException("model_response_unclosed_json_object")
        }
    }
}
```

The explicit ASCII/control trim helper is mandatory. Kotlin's standard Unicode `trim()` does not match Java `String.trim()` for NBSP and other characters, which would change model text, summaries and messages.

- [ ] **Step 4: Run focused GREEN tests**

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
bash -o pipefail -c '{
  python3 -m unittest \
    tests.test_r2_smartisax_kotlin_migration_baseline.SmartisaxKotlinMigrationBaselineTest.test_current_source_contract \
    tests.test_r2_smartisax_kotlin_migration_baseline.SmartisaxKotlinMigrationBaselineTest.test_agent_action_and_provider_are_co_located_in_kotlin -v &&
  ./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
    --tests com.smartisax.browser.SmartisaxAgentActionCompatibilityTest \
    --tests com.smartisax.browser.KotlinMigrationContractTest
} 2>&1 | tee .superpowers/sdd/task-2-green.log'
```

Expected: both Python tests pass; the same six Java characterization tests pass without modification; the Provider reflection test passes.

- [ ] **Step 5: Verify compiled JVM shape and Java callers**

```bash
bash -o pipefail -c '/opt/homebrew/opt/openjdk@21/bin/javap \
  -classpath \
  apps/SmartisaxShell/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes:apps/SmartisaxShell/build/tmp/kotlin-classes/debug \
  -p \
  com.smartisax.browser.SmartisaxAgentAction \
  com.smartisax.browser.SmartisaxAgentProvider \
  2>&1 | tee .superpowers/sdd/task-2-javap.log'
```

Expected evidence:

- both top-level types are non-public;
- `SmartisaxAgentAction` is final and its constructor is private;
- all 14 Java field names remain directly visible to same-package Java callers;
- `parseModelText(String)` declares `IOException, JSONException`;
- `fromJson(JSONObject)` declares `IOException`;
- `toJson()` declares `JSONException`;
- `SmartisaxAgentProvider.plan(StepRequest)` declares `Exception` and returns `SmartisaxAgentAction`.

- [ ] **Step 6: Run the task gate**

```bash
bash -o pipefail -c '{
  ./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
    :apps:SmartisaxShell:lintDebug &&
  python3 -m unittest \
    tests.test_r2_smartisax_kotlin_migration_baseline \
    tests.test_r2_smartisax_platform_controls_migration -v &&
  python3 tools/r2-agent0-offline-tests.py &&
  test "$(find apps/SmartisaxShell/src/com/smartisax/browser -maxdepth 1 -name "*.java" | wc -l | tr -d " ")" = 14 &&
  git diff --check
} 2>&1 | tee .superpowers/sdd/task-2-gate.log'
```

Expected: all tests pass, lint has no active errors, `PASS_AGENT0_OFFLINE_TESTS` is printed, Java count is exactly 14 and the diff check exits 0.

- [ ] **Step 7: Commit**

```bash
git add \
  apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentAction.java \
  apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt \
  apps/SmartisaxShell/test/com/smartisax/browser/KotlinMigrationContractTest.kt \
  tests/test_r2_smartisax_kotlin_migration_baseline.py
git commit -m "refactor(shell): migrate agent action to Kotlin"
```

- [ ] **Step 8: Retain the Task 2 report and review package**

```bash
git diff --binary "$(sed -n '1p' .superpowers/sdd/task-2-base.txt)"..HEAD \
  | tee .superpowers/sdd/task-2-review.diff >/dev/null
test -s .superpowers/sdd/task-2-red.log
test -s .superpowers/sdd/task-2-green.log
test -s .superpowers/sdd/task-2-javap.log
test -s .superpowers/sdd/task-2-gate.log
test -s .superpowers/sdd/task-2-review.diff
```

Use `apply_patch` to create `.superpowers/sdd/task-2-report.md`. Record both exact commit IDs,
the four changed files, expected non-zero RED, GREEN results, JVM shape, full gate, known limits
and explicit no-device statement. Dispatch the independent reviewer with the brief, report and
fixed review diff; after approval, use `apply_patch` to append both conclusions to
`.superpowers/sdd/progress.md`.

---

## Slice Completion Gate

After Task 2 is committed and independently approved, run from the committed clean tree:

```bash
set -euo pipefail
{
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
export AAPT2="$PWD/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/aapt2"
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
python3 -m unittest \
  tests.test_r2_smartisax_kotlin_migration_baseline \
  tests.test_r2_smartisax_platform_controls_migration \
  tests.test_r2_verify_smartisax_apk \
  tests.test_r2_compare_smartisax_manifests \
  tests.test_r2_smartisax_build_manifest -v
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest
./gradlew --no-daemon :apps:SmartisaxShell:lintDebug
tools/r2-build-smartisax-shell.sh
python3 tools/r2-agent0-offline-tests.py
python3 tools/r2-verify-smartisax-apk.py \
  hard-rom/build/apk/SmartisaxShell.apk \
  --aapt2 "$AAPT2"
python3 tools/r2-compare-smartisax-manifests.py \
  hard-rom/build/apk/SmartisaxShell-legacy.apk \
  hard-rom/build/apk/SmartisaxShell.apk \
  --aapt2 "$AAPT2"
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -maxdepth 1 -name '*.java' | wc -l | tr -d ' ')" = 14
test "$(find apps/SmartisaxShell/src -name '*.kt' | wc -l | tr -d ' ')" = 3
git diff --check 2852814..HEAD
git status --short --branch
test -z "$(git status --porcelain)"
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
df -Pk ${HOME}/Documents/Smartisax
} 2>&1 | tee .superpowers/sdd/agent-action-full-slice.log
test -s .superpowers/sdd/agent-action-full-slice.log
```

Expected:

- all Python and JVM tests pass, including unchanged Java characterization tests;
- lint reports no active errors;
- canonical APK package/version/signing/ZIP/alignment/ABI/assets checks pass;
- compiled manifest semantics remain equal to the retained legacy APK;
- `PASS_AGENT0_OFFLINE_TESTS` is printed;
- production counts are exactly 14 Java files / 9971 Java lines and 3 Kotlin files;
- branch is clean and available space remains at least 50 GiB;
- no ADB, fastboot, install, flash, reboot, erase, uninstall, clear-data or other device command has run.

Generate the fixed full-slice package:

```bash
git diff --binary 2852814..HEAD \
  | tee .superpowers/sdd/agent-action-full-slice-review.diff >/dev/null
test -s .superpowers/sdd/agent-action-full-slice-review.diff
```

Use `apply_patch` to create
`.superpowers/sdd/agent-action-full-slice-verification.md` from the retained logs. Record the
exact range, RED/GREEN logs, `javap` output, characterization output, APK/build-manifest hashes,
manifest comparison, source counts, clean status, disk gate and explicit no-device statement.
The independent full-slice reviewer receives that document plus the fixed full-slice diff and
must separately approve **Specification compliance** and **Code quality**, with no unresolved
Critical or Important finding. Record both conclusions in `.superpowers/sdd/progress.md` using
`apply_patch`.

Do not use `finishing-a-development-branch`: this branch intentionally continues with the separately reviewed `smartisax-kotlin-agent-config` plan. Stop after the review-approved Agent Action slice; do not start Config implementation from this plan.
