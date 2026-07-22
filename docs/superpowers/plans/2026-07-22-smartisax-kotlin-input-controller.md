# Smartisax Kotlin Input Controller Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use `superpowers:subagent-driven-development` to execute this plan task-by-task. Every implementation step follows `superpowers:test-driven-development`; every task uses a fresh implementer and an independent dual reviewer.

**Goal:** Freeze the complete Java-visible, JSON, privileged `InputManager`, streaming-pointer, client-timing, marker and failure contract of `SmartisaxInputController`, then migrate that controller from Java to one behavior-equivalent Kotlin file without changing its three Java callers, Portal/Agent protocols, screen capture, WebRTC, touch-marker behavior or any device state.

**Architecture:** Keep `SmartisaxInputController` as a package-local source responsibility and preserve its existing same-package static Java call shape with a file-private top-level Kotlin class, private constructor and one companion containing `@JvmStatic @Throws(IOException::class, JSONException::class) fun handle(JSONObject?)`. File-private Kotlin compiles the outer class package-private, so the caller-visible class does not widen to public. All process-wide locks, cached reflection objects, stream state and helpers remain in the same Kotlin file; compiler placement in the outer class versus `Companion` is allowed when `javap` proves the required named static state and effective ABI. This slice is a language-equivalent move only; it does not introduce a controller/gateway split, dependency injection, coroutines or caller edits.

**Tech Stack:** Gradle 8.13, AGP 8.13.2, Kotlin 2.3.21, JDK 21, compileSdk 35, minSdk/targetSdk 30, Robolectric 4.16.1, AndroidX Test Core, JUnit 4, Android `InputManager`/`MotionEvent`/`KeyEvent`, `org.json`, Python `unittest`.

## Global Constraints

- Work only in `${HOME}/Documents/Smartisax/.worktrees/smartisax-kotlin-platform-controls` on `codex/kotlin-platform-controls`.
- Tested slice base is `bb363545848d092178f09ebd6a18cc9ef105a7b2`. The reviewed plan must be committed before Task 1, so the actual Task 1 base is that later clean plan commit. `main` and `origin/main` remain untouched.
- Approved design: `docs/superpowers/specs/2026-07-21-smartisax-kotlin-native-dock-design.md`. This is the first separately planned Phase 4 language-equivalence slice after reviewed Phase 3.
- Keep package `com.smartisax.browser`, versionName `0.7.19`, versionCode `70`, minSdk/targetSdk `30`, manifests, signing identity, WebRTC AAR, generated shell assets and the four packaged ABIs unchanged.
- Migrate and delete only production `SmartisaxInputController.java`; create only production `SmartisaxInputController.kt`. Do not edit `DevicePortalService`, `SmartisaxAgentRuntime`, `SmartisaxOneStepController`, `ShellBridge`, `SmartisaxScreenCapture`, `SmartisaxProjectionCapture`, `SmartisaxTouchMarker`, `SmartisaxWebRtcRuntime`, `ShellActivity`, any other production source or any asset.
- Preserve the effective same-package Java caller ABI `com.smartisax.browser.SmartisaxInputController.handle(org.json.JSONObject): org.json.JSONObject`, static dispatch and declared `IOException, JSONException`. The three existing same-package call sites must compile unchanged. The outer class remains package-private/final with a private constructor, so its public-static bridge does not create a new cross-package API.
- Allowed Kotlin compiler differences are Kotlin metadata and private/package-contained helper layout for `Companion`, `MoveResult`, accessors and compiler delegates. Named process state may reside in the outer class or companion as the compiler chooses, but it must remain static/process-wide with the last-motion field volatile. Do not generate `INSTANCE`, add alternate outer `handle` overloads/default-argument bridges or add a second controller owner. A generated null-parameter check is forbidden because it would run before the legacy elapsed-time sample.
- Preserve two distinct locks: `TOUCH_LOCK` owns all stream state transitions and calls made inside those transitions; `INJECT_LOCK` owns only lazy cache initialization. Preserve cached `inputManagerInstance` and `injectInputEventMethod`, invocation outside `INJECT_LOCK`, process-wide stream state and `@Volatile` last successful motion event time.
- Preserve every action, alias, default, clamp, timestamp, event field, output field/order, marker rule, partial side effect, state-reset point and exception mapping specified below. Do not “simplify” short-circuit expressions, loops or `finally` blocks.
- Use `java.lang.Math.round` for Java numeric parity. Do not replace it with Kotlin `roundToInt`/`roundToLong`. Do not replace Java case-insensitive key matching with locale-sensitive normalization.
- Production counts remain `12 Java / 8062 Java lines / 24 Kotlin` after Task 1. Task 2 must end at exactly `11 Java / 7617 Java lines / 25 Kotlin`; the 445-line Java controller is the only production Java deletion.
- The new compatibility suite contains exactly 12 JUnit tests and the new Python module contains exactly 3 tests. The authoritative full result is exactly 143 JVM tests and 37 Smartisax migration Python tests.
- Every command pipeline that creates evidence uses `set -euo pipefail` or `bash -o pipefail`; never accept a successful `tee` after an earlier failure. Expected RED commands must explicitly fail if the selected tests unexpectedly pass.
- Every implementation task uses a fresh subagent with model `gpt-5.6-sol` explicitly selected. Only one implementation subagent may write the shared worktree at a time.
- Each task produces a fixed brief, base, RED/characterization and GREEN logs, report and review package under `.superpowers/sdd/`. A fresh independent reviewer must separately conclude **Specification compliance** and **Code quality**. The same implementer fixes every Critical/Important finding in a non-amended repair commit; regenerate the package and re-review before continuing.
- Maintain `.superpowers/sdd/progress.md`; after compaction reconcile it with `git log --oneline bb36354..HEAD` and never repeat an approved task.
- Offline only. Do not run `adb`, `fastboot`, install, flash, reboot, erase, uninstall, clear-data, device package queries, screenshots, live preflight or any script that can touch the physical phone.
- Enforce at least 50 GiB before each task and at slice completion:

```bash
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
```

- If that gate fails, stop Gradle and remove only these two validated, regenerable build directories, then recheck. Preserve `hard-rom/build/apk`, `.superpowers`, Gradle caches, source and all unrelated worktrees. If the second check still fails, stop as a real blocker rather than broadening cleanup.

```bash
set -euo pipefail
test "$PWD" = "${HOME}/Documents/Smartisax/.worktrees/smartisax-kotlin-platform-controls"
./gradlew --stop || true
for target in \
  "$PWD/build" \
  "$PWD/apps/SmartisaxShell/build"
do
  case "$target" in
    "$PWD/build"|"$PWD/apps/SmartisaxShell/build") rm -rf -- "$target" ;;
    *) exit 1 ;;
  esac
done
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
```

## Frozen Neighbor Sources

Task 1 Python characterization and both task gates freeze these nine sources byte-for-byte. They include all three callers and all adjacent marker/capture/runtime boundaries:

```text
ShellActivity.java              9086655f3031c25647d64aee55540c96c8d0f225ad6610c3c2665cfb5585c478
ShellBridge.kt                  b95a18ec3dcf9799bf3160bf1ed6c85c6a950e11ccad17db733415d19ad0cee1
DevicePortalService.java        7fd2bcc982e408759d97119b079521e2986d6fef32bbf81e66356d8dfaa863a3
SmartisaxAgentRuntime.java      9cb61ab450ddf463d856d376f85cd51712066ab98a459a185a67d205d48e208f
SmartisaxOneStepController.java a5d1df9e1d5595543c398dd90bd81e4dd8ea5b3c18a296b0237b923b64ea17a7
SmartisaxScreenCapture.java     890a169837ea5eec20e76e22122f7a1df2b4446376a1fe97df099eac430c1d89
SmartisaxProjectionCapture.java cd9111d2cbbe92504925dbd195bfa1eb39a866d1b42bb1311d11b6fc8f40417e
SmartisaxTouchMarker.java       7aacc6fea710fb5b9fe763cecbb3868d817dfb91d97d503246a696bf06e4af1e
SmartisaxWebRtcRuntime.java     0d5e03251d8f8d5af4971845ffcf75af9836ff33aaa027c908c11528df9b6daf
```

## Exact Input Contract

### Requests, aliases and normalization

| Request `type` | Accepted aliases | Normalized response `type` | Required request data | Injection |
| --- | --- | --- | --- | --- |
| `tap` | none | `tap` | `x`, `y` | DOWN then UP at `+40 ms`; second call is short-circuited if DOWN fails |
| `swipe` | none | `swipe` | `x1`, `y1`, `x2`, `y2`; default duration `240` | duration clamped `50..1500`; steps `max(2,min(12,duration/50))`; DOWN, `steps-1` MOVE samples, UP; all remaining samples are attempted after an individual failure; return zero if any failed |
| `key` | none | `key` | `key=BACK` or `HOME`, case-insensitive | DOWN then UP at `+40 ms`; UP is short-circuited if DOWN fails |
| stream start | `touchStart`, `pointerDown`, `down` | `touchStart` | `x`, `y`; pointer default `1` | if a stream is active, attempt CANCEL at current coordinates and ignore its result, then start a new DOWN |
| stream move | `touchMove`, `pointerMove`, `move` | `touchMove` | any nonempty `JSONArray points`, otherwise top-level `x`,`y`; pointer default is the active `streamPointerId` | every move alias calls the same `injectTouchMove`: a nonempty array skips non-objects, attempts every object, counts successes and retains only the last successful coordinates; absent/empty/wrong-type `points` uses one top-level MOVE. Response remains `touchMove` and never includes `pointCount` |
| stream batch | `touchMoveBatch`, `moveBatch` | `touchMoveBatch` | any nonempty `JSONArray points`, otherwise top-level `x`,`y`; pointer default is the active `streamPointerId` | identical `injectTouchMove` behavior to ordinary move, but response is `touchMoveBatch` and includes original array length as `pointCount` (zero for absent/empty/wrong-type) |
| stream end | `touchEnd`, `pointerUp`, `up` | `touchEnd` | `x`, `y` | one UP, then clear stream state even if injection returns false |
| stream cancel | `touchCancel`, `pointerCancel`, `cancel` | `touchCancel` | optional `x`,`y` | missing coordinates use current stream coordinates; one CANCEL, then clear state even if injection returns false |

- Every coordinate must exist when required, use `optInt(key, -1)` and clamp to `0..10000`. Missing fields throw `IOException("missing_coordinate_<key>")` before injection. Duration also uses `optInt("duration", 240)`; every pointer uses `optLong`, with move aliases defaulting to the current stream pointer and start/end/cancel defaulting to `1`.
- Unsupported request types throw `IOException("unsupported_input_type")`; unsupported keys throw `IOException("unsupported_key_<original>")`.
- Inactive move/end/cancel throws `IOException("touch_stream_not_active")`; a nonmatching pointer throws `IOException("touch_stream_pointer_mismatch")` before injection.
- Any completed action whose boolean result is false throws `IOException("input_injection_failed")`. Preserve side effects already performed before that throw.
- A failed replacement/start DOWN leaves the newly assigned pointer, coordinates and timing bases in process state with `streamActive=false`; it does not run end/cancel cleanup. An all-failed batch leaves the stream active and retains its prior last coordinates. A malformed later batch object stops at that object while preserving earlier successful injections. These partial states are compatibility behavior, not cleanup opportunities.

### Exact events and reflection

- Motion: `MotionEvent.obtain(downTime,eventTime,action,x,y,0)`, source `InputDevice.SOURCE_TOUCHSCREEN`, inject mode `0`, and recycle in `finally`. Update `lastInjectedMotionEventTimeUptimeMs` only after a successful motion injection.
- Key: `KeyCharacterMap.VIRTUAL_KEYBOARD`, repeat `0`, meta `0`, device flags `KeyEvent.FLAG_FROM_SYSTEM`, source `InputDevice.SOURCE_KEYBOARD`, inject mode `0`. Key injections never change the last-motion diagnostic.
- Resolve `android.hardware.input.InputManager`, `getInstance`, and `injectInputEvent(InputEvent,int)` lazily. Cache instance/method together under `INJECT_LOCK`; invoke outside it. `Boolean.TRUE` is the only success value.
- `ReflectiveOperationException`, including an `InvocationTargetException`, maps to `IOException("inputmanager_reflection_failed", cause)`. A direct `RuntimeException` such as an invalid cached receiver maps to `IOException("inputmanager_runtime_failed", cause)`.

### Client event timing and static state

- Client time precedence is `clientEventElapsedMs`, then `eventElapsedMs`, then compact `e`; presence of an earlier key wins even if it parses as non-finite. Missing/null body helper input is `Double.NaN`.
- Start records client base and device uptime base. Client timing activates only for a finite start value.
- Each later event uses current uptime unless both timing is active and the selected client value is finite. Otherwise compute `java.lang.Math.round(client-base)`, clamp delta to `0..60000`, add the device base, clamp the result to `streamDownTime..now`, then enforce non-decreasing `streamLastEventTimeUptimeMs`.
- On end/cancel, update last coordinates, then clear active, pointer, down-time, timing-active/base/device-base/last-event-time fields. Do not clear last coordinates or the volatile process-wide last successful motion diagnostic.
- Starting a new stream after an active one keeps the same `TOUCH_LOCK` for old CANCEL, new state initialization and new DOWN.
- `currentX()` and `currentY()` each read under `TOUCH_LOCK`; do not replace them with unlocked property reads or merge their separate calls outside the existing cancel path.

### Response JSON, marker and boost side effects

Successful responses insert fields in this exact order:

```text
ok, type, requestType, backend, transport, stream, eventTimeMode,
injectedEvents, lastMotionEventTimeUptimeMs,
[pointCount for batch],
inputReceiveElapsedMs, injectionDoneElapsedMs, injectionElapsedMs,
[seq when present], [clientElapsedMs when present], [marker when produced]
```

Exact values are `ok=true`, `backend="privileged-inputmanager"`, `transport="webrtc-datachannel-input"`, `stream="down-move-up"` for normalized stream types and `"legacy-gesture"` otherwise, and `eventTimeMode="client-event-elapsed-relative-uptime"`. `injectionElapsedMs` is `max(0,done-received)`. Preserve `requestType` as supplied. Batch `pointCount` is the original array length, including skipped non-objects. Echo `seq` with `optLong` and top-level `clientElapsedMs` with `optDouble` only when each key is present.

Declare Kotlin `handle(body: JSONObject?)`. Sample `receivedElapsedMs` first, then explicitly dereference once (`val request = body!!`) before reading `type` with `request.optString("type", "")`; use `request` thereafter. This preserves the legacy null-body failure after elapsed-time sampling and prevents a generated entry check from moving the failure earlier. Sample `injectionDoneElapsedMs` immediately after the selected injection branch and before the false-result exception check. Do not catch or remap `JSONException`; injection side effects that precede a JSON error remain performed.

- Key never flashes a marker, even with `marker=true`.
- Marker default is true for tap/swipe/start/end/cancel and false for move/batch. Explicit `marker` overrides those non-key defaults.
- If flashing, insert `SmartisaxTouchMarker.flash(normalizedType, seq-or--1, markerX, markerY)` and then call `SmartisaxWebRtcRuntime.requestInputFrameBoost("touch-marker-injected")`.
- If not flashing, call `requestInputFrameBoost("input-" + normalizedType)` first; only when `markerStatus=true` insert `SmartisaxTouchMarker.statusJson()` afterward.
- Marker/boost calls occur only after successful injection and response construction. Any injection failure produces neither marker nor boost. Existing static marker generation and last-motion values remain process-wide across calls.

## File and Responsibility Map

Production:

- Task 2 delete: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxInputController.java`.
- Task 2 create: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxInputController.kt`.

Tests and gates:

- Task 1 create, Task 2 leave source-unchanged: `apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxInputControllerCompatibilityTest.java`.
- Task 1 create, Task 2 update ownership/count assertions: `tests/test_r2_smartisax_input_controller_migration.py`.
- Task 2 update counts/ownership only: `tests/test_r2_smartisax_kotlin_migration_baseline.py`, `tests/test_r2_smartisax_platform_controls_migration.py`, `tests/test_r2_smartisax_wireless_adb_migration.py`, `tests/test_r2_smartisax_quick_controls_migration.py`, `tests/test_r2_smartisax_theme_heading_migration.py`, `tests/test_r2_smartisax_momentary_bridge_migration.py`.
- Task 2 update source selection/ownership only: `tools/r2-agent0-offline-tests.py`.
- Task 2 update only the two controller `DiscouragedPrivateApi` entries: `apps/SmartisaxShell/lint-baseline.xml`.

## Execution and Review Loop

For each task, generate the matching brief with the SDD `task-brief` script, record exact base in `.superpowers/sdd/input-task-N-base.txt`, retain named logs, and generate `.superpowers/sdd/input-task-N-review.diff` with `review-package BASE HEAD`.

1. Dispatch one fresh implementation subagent with explicit model `gpt-5.6-sol` and only the task brief.
2. Inspect its commit/diff locally; rerun focused verification rather than trusting the report.
3. Require `.superpowers/sdd/input-task-N-report.md` with exact commits, changed files, RED/characterization and GREEN commands/results, counts, limits and explicit no-device statement.
4. Dispatch a fresh read-only reviewer with brief, report and package. Require separate `Specification compliance: APPROVED|CHANGES_REQUIRED` and `Code quality: APPROVED|CHANGES_REQUIRED`, plus Critical/Important/Minor sections.
5. Return all Critical/Important items to the same implementer in one fix wave. Require covering test command/output in the appended report, a non-amended repair commit, regenerated package and re-review.
6. Append approved commits/evidence and both conclusions to `.superpowers/sdd/progress.md` before the next task.

---

### Task 1: Freeze Java input behavior through the real reflection boundary

**Files:**

- Create: `apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxInputControllerCompatibilityTest.java`
- Create: `tests/test_r2_smartisax_input_controller_migration.py`

**Interfaces:**

- Consumes the Java controller at the reviewed base without changing production.
- Uses a string-named Robolectric hidden-class shadow selected at SDK 30. Test source must not import or directly type-reference `android.hardware.input.InputManager`; the production controller must still use its real `Class.forName`/reflected methods and no production test seam is allowed.
- Produces exactly 12 Java/JUnit characterization tests and exactly 3 Python source-contract tests that pass against Java and, after Task 2 ownership-only Python edits, the Kotlin facade.

Use this complete, compilable test import/runner/shadow/recording infrastructure; there is deliberately no hidden `InputManager` import or typed reference. Add the twelve test methods and their ordinary request/assertion helpers inside the outer class without changing this infrastructure:

```java
package com.smartisax.browser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.os.SystemClock;
import android.view.Display;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.MotionEvent;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowSystemClock;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30, shadows = SmartisaxInputControllerCompatibilityTest.RecordingInputManagerShadow.class)
public final class SmartisaxInputControllerCompatibilityTest {
    @Implements(className = "android.hardware.input.InputManager", isInAndroidSdk = false)
    public static final class RecordingInputManagerShadow {
        private static Object instance;
        private static final List<RecordedEvent> EVENTS =
                Collections.synchronizedList(new ArrayList<>());
        private static final Queue<Boolean> RESULTS = new ArrayDeque<>();
        private static final AtomicInteger GET_INSTANCE_CALLS = new AtomicInteger();
        private static volatile RuntimeException getInstanceFailure;
        private static volatile RuntimeException injectionFailure;
        private static volatile CountDownLatch getInstanceEntered;
        private static volatile CountDownLatch releaseGetInstance;
        private static volatile CountDownLatch injectEntered;
        private static volatile CountDownLatch releaseInject;

        private static Class<?> inputManagerClass() {
            try {
                return Class.forName("android.hardware.input.InputManager");
            } catch (ClassNotFoundException error) {
                throw new AssertionError(error);
            }
        }

        @SuppressWarnings({"rawtypes", "unchecked"})
        private static Object newInputManager() {
            return Shadow.newInstanceOf((Class) inputManagerClass());
        }

        @Implementation
        protected static Object getInstance() {
            GET_INSTANCE_CALLS.incrementAndGet();
            signal(getInstanceEntered);
            await(releaseGetInstance);
            if (getInstanceFailure != null) throw getInstanceFailure;
            if (instance == null) instance = newInputManager();
            return instance;
        }

        @Implementation
        protected boolean injectInputEvent(InputEvent event, int mode) {
            EVENTS.add(RecordedEvent.capture(event, mode));
            signal(injectEntered);
            await(releaseInject);
            if (injectionFailure != null) throw injectionFailure;
            Boolean result;
            synchronized (RESULTS) {
                result = RESULTS.poll();
            }
            return result == null || result;
        }

        private static void signal(CountDownLatch latch) {
            if (latch != null) latch.countDown();
        }

        private static void await(CountDownLatch latch) {
            if (latch == null) return;
            try {
                if (!latch.await(2, TimeUnit.SECONDS)) fail("timed out waiting for test latch");
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                throw new AssertionError(error);
            }
        }

        private static void reset() {
            instance = null;
            EVENTS.clear();
            synchronized (RESULTS) {
                RESULTS.clear();
            }
            GET_INSTANCE_CALLS.set(0);
            getInstanceFailure = null;
            injectionFailure = null;
            getInstanceEntered = null;
            releaseGetInstance = null;
            injectEntered = null;
            releaseInject = null;
        }
    }

    private static final class RecordedEvent {
        final int mode;
        final int action;
        final long downTime;
        final long eventTime;
        final float x;
        final float y;
        final int source;
        final int displayId;
        final int deviceId;
        final int metaState;
        final int buttonState;
        final int edgeFlags;
        final int flags;
        final int pointerCount;
        final int pointerId;
        final float pressure;
        final float size;
        final float xPrecision;
        final float yPrecision;
        final int keyCode;
        final int scanCode;
        final int repeatCount;

        private RecordedEvent(
                int mode, int action, long downTime, long eventTime, float x, float y,
                int source, int displayId, int deviceId, int metaState, int buttonState,
                int edgeFlags, int flags, int pointerCount, int pointerId, float pressure,
                float size, float xPrecision, float yPrecision, int keyCode, int scanCode,
                int repeatCount) {
            this.mode = mode;
            this.action = action;
            this.downTime = downTime;
            this.eventTime = eventTime;
            this.x = x;
            this.y = y;
            this.source = source;
            this.displayId = displayId;
            this.deviceId = deviceId;
            this.metaState = metaState;
            this.buttonState = buttonState;
            this.edgeFlags = edgeFlags;
            this.flags = flags;
            this.pointerCount = pointerCount;
            this.pointerId = pointerId;
            this.pressure = pressure;
            this.size = size;
            this.xPrecision = xPrecision;
            this.yPrecision = yPrecision;
            this.keyCode = keyCode;
            this.scanCode = scanCode;
            this.repeatCount = repeatCount;
        }

        static RecordedEvent capture(InputEvent event, int mode) {
            if (event instanceof MotionEvent) {
                MotionEvent motion = (MotionEvent) event;
                return new RecordedEvent(
                        mode, motion.getAction(), motion.getDownTime(), motion.getEventTime(),
                        motion.getX(), motion.getY(), motion.getSource(), motion.getDisplayId(),
                        motion.getDeviceId(), motion.getMetaState(), motion.getButtonState(),
                        motion.getEdgeFlags(), motion.getFlags(), motion.getPointerCount(),
                        motion.getPointerId(0), motion.getPressure(), motion.getSize(),
                        motion.getXPrecision(), motion.getYPrecision(), 0, 0, 0);
            }
            KeyEvent key = (KeyEvent) event;
            return new RecordedEvent(
                    mode, key.getAction(), key.getDownTime(), key.getEventTime(), 0f, 0f,
                    key.getSource(), key.getDisplayId(), key.getDeviceId(), key.getMetaState(),
                    0, 0, key.getFlags(), 0, 0, 0f, 0f, 0f, 0f, key.getKeyCode(),
                    key.getScanCode(), key.getRepeatCount());
        }
    }
}
```

Do not replace the string class name or raw generic bridge with a direct hidden-class reference. `@Config(sdk = 30, shadows = ...)`, `Class.forName(...)`, and `Shadow.newInstanceOf((Class) ...)` are mandatory: the test must exercise production's real reflection boundary while compiling without the hidden class on its source API.

- [ ] **Step 1: Preflight, base and brief**

```bash
set -euo pipefail
test "$PWD" = "${HOME}/Documents/Smartisax/.worktrees/smartisax-kotlin-platform-controls"
test "$(git branch --show-current)" = "codex/kotlin-platform-controls"
test "$(git rev-parse bb363545848d092178f09ebd6a18cc9ef105a7b2)" = "bb363545848d092178f09ebd6a18cc9ef105a7b2"
test "$(git diff --name-only bb363545848d092178f09ebd6a18cc9ef105a7b2..HEAD)" = \
  "docs/superpowers/plans/2026-07-22-smartisax-kotlin-input-controller.md"
test -z "$(git status --porcelain)"
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
git rev-parse HEAD | tee .superpowers/sdd/input-task-1-base.txt
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/task-brief \
  docs/superpowers/plans/2026-07-22-smartisax-kotlin-input-controller.md 1 \
  .superpowers/sdd/input-task-1-brief.md
```

- [ ] **Step 2: Build the recording `InputManager` shadow without a production seam**

The Java test remains in package `com.smartisax.browser` and uses `RobolectricTestRunner`. Its nested public static recording shadow must:

1. Shadow `android.hardware.input.InputManager.getInstance()` and return one cached untyped instance made with `Class.forName(...)` plus `Shadow.newInstanceOf((Class) inputManagerClass())`; do not call the context service and risk recursively entering `getInstance()`.
2. Shadow `injectInputEvent(InputEvent,int)`; before the production `finally` recycles a `MotionEvent`, copy all fields in `RecordedEvent`. Motion assertions cover display/device/meta/button/edge/flags/pointer-count/pointer-id/pressure/size/x/y precision/source as well as action/times/coordinates/mode. Key assertions cover display/scan/meta/repeat/device/flags/source as well as action/times/key-code/mode.
3. Keep a FIFO of boolean results, defaulting to true, an optional `getInstance` exception, and an optional injected exception.
4. Reset all shadow state plus all controller private static fields before each test. Resolve each named field first on `SmartisaxInputController`, then on `Class.forName("com.smartisax.browser.SmartisaxInputController$Companion")`; this deliberately permits compiler-selected outer/companion private layout while requiring the same named process-wide state. Reset stream values to their Java defaults, clear both cached reflection fields and set last motion time to zero. Do not add reset hooks to production.
5. Provide helpers to call the package-visible static `handle` directly, expect exact `IOException` messages/causes, list JSON keys in insertion order, and snapshot marker generation through `SmartisaxTouchMarker.statusJson()`.

- [ ] **Step 3: Add exactly these 12 compatibility tests**

Use these exact test method names and assertions:

1. `staticJavaHandleAbiAndPrivateConstructionStayCompatible` — direct Java call compiles; reflection sees the effective same-package ABI: a non-public final outer class, private constructor, one outer static `handle(JSONObject): JSONObject`, descriptor and declared `IOException` then `JSONException`. Named process state is found on outer or companion, remains static/process-wide, and the last-motion field is volatile. Permit private/package-contained `Companion`, `MoveResult`, delegates and accessors without freezing their byte-for-byte layout; prove no `INSTANCE`, outer overload or default bridge. Call `handle(null)` and assert its `NullPointerException` occurs with no event/marker side effect after the source-ordered uptime sample (the Python test freezes sample-before-`body!!`).
2. `tapClampsCoordinatesAndReturnsExactOrderedAck` — `x=-9,y=10001,marker=false,markerStatus=true,seq=7,clientElapsedMs=4.5`; record exact DOWN/UP and `+40`. Assert every frozen motion field: default display, device/meta/button/edge/flags zero, pointer count one/id zero, pressure/size/precision `1f`, touchscreen source and mode 0, plus clamped coordinates. Assert base JSON order plus optional fields/marker status, literals, nonnegative elapsed values and last motion equal to UP time. Add numeric conversion subcases: numeric string `x="12"`, decimal `y=12.9`, invalid coordinate to clamped zero, and string `seq="9"`/`clientElapsedMs="4.5"` preserve legacy `optInt`/`optLong`/`optDouble` results.
3. `swipeClampsDurationInterpolatesAndAttemptsEverySample` — verify `duration=1` clamps to 50 and records 3 events; `duration=9999` clamps to 1500 and records 13 events; default/malformed duration uses 240 and records 5; numeric string `"50"`, floating `99.9`, and `Long.MAX_VALUE` follow legacy `optInt` conversion (50, 99, and wrapped `-1` before clamping). Check integer interpolation uses Java `Math.round`, exact first/last points/down-time/event-times and that a failed middle MOVE still allows later MOVE/UP attempts before `input_injection_failed`. A throwing `Number.intValue()` propagates before any injection.
4. `backAndHomeKeysKeepExactEventsAndUnsupportedKeyFailsEarly` — case-insensitive `back`/`HoMe` are accepted, while missing, `JSONObject.NULL`, numeric, and whitespace-padded `" BACK "` retain the exact legacy `optString` text and fail with exact `unsupported_key_<original>` without trimming. Assert key display/scan/meta/repeat/device/flags/source, `+40`, legacy response stream and unchanged last-motion time. Also assert type is case-sensitive/untrimmed: `"Tap"`, `" tap "`, missing, `JSONObject.NULL` and numeric type all produce the exact `unsupported_input_type` path with zero events.
5. `allMoveAliasesSharePointsInjectionButKeepResponseShape` — for each of `touchMove`, `pointerMove`, `move`, `touchMoveBatch`, and `moveBatch`, supply a nonempty `JSONArray points` and prove all five enter the same per-point loop: non-object entries skip, every object is attempted, success count and last-success coordinates match. Ordinary aliases normalize to `touchMove`, preserve their original `requestType`, never add `pointCount`, and ignore any top-level `x`,`y` while the array is nonempty. Batch aliases normalize to `touchMoveBatch`, preserve request type, and add original array length (including skipped entries) as `pointCount`. For both ordinary and batch aliases, separately prove missing, empty, and wrong-type `points` fall back to exactly one top-level `x`,`y` MOVE; batch reports `pointCount=0`, ordinary move still has no `pointCount`. Verify exact output order and `down-move-up` throughout.
6. `touchLockSerializesStreamsAndTwoChannelsShareGlobalState` — retain the replacement-start CANCEL/new-DOWN and failed-new-DOWN partial-state assertions. Then use a first injection latch to hold one thread inside `TOUCH_LOCK`; start a second logical channel/executor, prove its stream action cannot reach the shadow until release, and prove that its later move observes the same global pointer/coordinates. Use only `CountDownLatch`, bounded futures/joins and state assertions—never `Thread.sleep`.
7. `inactiveMismatchPointerDefaultsAndNumericConversionsStayExact` — cover move/end/cancel inactive and move/end pointer mismatch. Omitted pointer on every move alias defaults to the active `streamPointerId`, including a non-`1` stream; omitted start/end/cancel pointer defaults exactly to `1`, so omitted end/cancel mismatches a non-`1` stream. Pointer parsing uses `optLong`: numeric string `"9.9"` and floating `9.9` truncate to `9`, malformed text falls back to the action-specific default, an overflowing numeric string such as `"1e100"` saturates to `Long.MAX_VALUE` and mismatches, and a test `Number` whose `longValue()` throws propagates that runtime exception before injection/state mutation. Coordinate and duration parsing use `optInt`: decimals truncate, malformed text uses the supplied default, `Long.MAX_VALUE.intValue()` wraps to `-1` (coordinate clamps to zero; duration clamps to 50), and a test `Number` whose `intValue()` throws propagates before injection. Assert all missing required-coordinate errors happen before injection with no state mutation.
8. `moveBatchPreservesCountsTimingCoordinatesAndPartialState` — include object success, string skip, object injection failure and final success; assert original array count, success count, every object attempt and last successful coordinates. Explicitly cover absent `points`, empty `points`, wrong-type `points` fallback to top-level single MOVE; all-failed batch retaining active/prior coordinates; malformed later object preserving earlier successful injection/time/coordinates before exact missing-coordinate error; and failed injection advancing stream event timing but not coordinates, followed by a non-regressing successful point that does update coordinates.
9. `touchEndAndCancelSeparateFalseFromThrownCleanup` — false UP and false CANCEL both surface `input_injection_failed` after clearing pointer/timing state while retaining final coordinates/diagnostic. Separately make the shadow throw during UP/CANCEL: `streamEventTime` has already advanced, but statements after `injectMotion` do not run, so the stream stays active and pointer/down-time/coordinates remain; a following matching move succeeds. This explicitly freezes the exception path as distinct from boolean false.
10. `clientTimingPrecedenceClampsNaNAndNeverRegresses` — control Robolectric uptime; prove precedence `clientEventElapsedMs` > `eventElapsedMs` > `e`, a present `JSONObject.NULL`/non-finite earlier key blocks fallback, negative delta clamps to zero, over-60000 delta then clamps to current uptime, and event times never decrease. Also pass `clientElapsedMs=JSONObject.NULL`: injection completes, then the NaN JSON echo throws `JSONException`, proving post-injection partial side effects. Exercise wrong-typed marker values/default fallback after successful injection as the corresponding post-injection marker path.
11. `injectLockOnlyInitializesAndConcurrentTapKeyInvocationsOverlap` — use `getInstanceEntered/releaseGetInstance` latches to force concurrent first use, proving cache initialization occurs once under `INJECT_LOCK`. Then use an `injectEntered` latch with count two and one release latch so concurrent tap and key calls both enter the shadow before either returns, proving invocation is outside `INJECT_LOCK`. No sleeps. Retain exact reflection/runtime exception mappings and cause identity, plus tap/key short-circuit behavior.
12. `markerDefaultsOverridesStatusAndProcessDiagnosticsStayExact` — compare marker generation deltas: default tap/start/end/cancel flash, default move/batch do not, explicit booleans override non-key defaults, key never flashes; non-flash `markerStatus` adds status after boost selection. Freeze post-injection failures: `clientElapsedMs=JSONObject.NULL` produces JSON NaN failure only after recorded injection, while marker wrong types/defaults are evaluated only after successful injection. A first/only motion injection returning false leaves marker generation and last-motion time unchanged. Separately, tap DOWN true followed by UP false makes the whole action fail with no marker/boost, but last-motion advances to the successful DOWN time. A successful key preserves the prior last-motion value.

- [ ] **Step 4: Add exactly three Python characterization tests**

`tests/test_r2_smartisax_input_controller_migration.py` must define `SOURCE`, the nine frozen hashes, the base input hash `8f7521d02d33527768ab8f497575eab27a9ec7da37b4ff91512ed298d59de62f`, balanced-brace/method-order helpers and exactly:

1. `test_task1_java_owner_callers_and_nine_neighbors_are_frozen` — Java exists, Kotlin absent, input/base and all nine neighbor hashes match, the three callers contain the exact static call and no alternate controller/gateway.
2. `test_task1_source_contract_freezes_actions_state_json_timing_and_errors` — assert all aliases/literals/constants, two locks, cached fields, volatile diagnostic, exact response put order, event constructor/source/mode details, client-time precedence/clamps, marker/boost order, reset points, short-circuit tap/key and non-short-circuit swipe structure.
3. `test_task1_counts_and_recording_suite_are_exact` — 12 Java, 8062 Java lines, 24 Kotlin, compatibility file has exactly 12 `@Test` methods with the exact names above and contains the recording shadow/reflection reset but no production seam.

- [ ] **Step 5: Run characterization GREEN and the complete test baseline**

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
bash -o pipefail -c '{
  python3 -m unittest tests.test_r2_smartisax_input_controller_migration -v &&
  python3 -m unittest \
    tests.test_r2_smartisax_input_controller_migration \
    tests.test_r2_smartisax_momentary_bridge_migration \
    tests.test_r2_smartisax_kotlin_migration_baseline \
    tests.test_r2_smartisax_platform_controls_migration \
    tests.test_r2_smartisax_wireless_adb_migration \
    tests.test_r2_smartisax_quick_controls_migration \
    tests.test_r2_smartisax_theme_heading_migration -v &&
  python3 -m unittest discover -s tests -p 'test_r2_smartisax_*.py' -v &&
  ./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
    --tests com.smartisax.browser.SmartisaxInputControllerCompatibilityTest &&
  ./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest --rerun-tasks
} 2>&1 | tee .superpowers/sdd/input-task-1-characterization.log'
python3 - <<'PY'
import pathlib, xml.etree.ElementTree as ET
files = pathlib.Path('apps/SmartisaxShell/build/test-results/testDebugUnitTest').glob('TEST-*.xml')
total = sum(int(ET.parse(path).getroot().attrib['tests']) for path in files)
assert total == 143, total
PY
```

Expected: 3/3 new-module Python, 27/27 focused seven-module Python, 37/37 full-discovery Python, 12/12 focused JVM and 143/143 full JVM pass; production remains 12 Java / 8062 lines / 24 Kotlin.

- [ ] **Step 6: Commit, report and independent dual review**

```bash
git add \
  apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxInputControllerCompatibilityTest.java \
  tests/test_r2_smartisax_input_controller_migration.py
git commit -m "test(shell): characterize input controller"
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/review-package \
  "$(sed -n '1p' .superpowers/sdd/input-task-1-base.txt)" HEAD \
  .superpowers/sdd/input-task-1-review.diff
```

Create `.superpowers/sdd/input-task-1-report.md`; record exact command output, 12/12, 3/3, 27/27 focused, 37/37 discovery, 143/143, counts, hashes and no-device statement. Obtain both review approvals before Task 2.

---

### Task 2: Migrate the controller to one Kotlin file

**Files:**

- Delete: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxInputController.java`
- Create: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxInputController.kt`
- Modify: `tests/test_r2_smartisax_input_controller_migration.py`
- Modify: `tests/test_r2_smartisax_kotlin_migration_baseline.py`
- Modify: `tests/test_r2_smartisax_platform_controls_migration.py`
- Modify: `tests/test_r2_smartisax_wireless_adb_migration.py`
- Modify: `tests/test_r2_smartisax_quick_controls_migration.py`
- Modify: `tests/test_r2_smartisax_theme_heading_migration.py`
- Modify: `tests/test_r2_smartisax_momentary_bridge_migration.py`
- Modify: `tools/r2-agent0-offline-tests.py`
- Modify: `apps/SmartisaxShell/lint-baseline.xml`

**Interfaces:**

- The Task 1 Java compatibility file is not edited; it must compile and pass unchanged against Kotlin.
- The nine neighbors and all production callers remain byte-identical.
- Only source-ownership/count expectations and the two lint-baseline locations move from Java to Kotlin.

- [ ] **Step 1: Preflight, base and brief**

```bash
set -euo pipefail
test -z "$(git status --porcelain)"
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
git rev-parse HEAD | tee .superpowers/sdd/input-task-2-base.txt
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/task-brief \
  docs/superpowers/plans/2026-07-22-smartisax-kotlin-input-controller.md 2 \
  .superpowers/sdd/input-task-2-brief.md
```

- [ ] **Step 2: Change ownership/count assertions first and prove genuine RED**

Update the new Python module to require `.kt`, forbid `.java`, require exactly one file-private `SmartisaxInputController` class, private constructor, single companion and `@JvmStatic @Throws` nullable-handle structure, and freeze `SystemClock.elapsedRealtime()` immediately before the one explicit `body!!` dereference with all subsequent body reads through `request`; forbid a generated/non-null entry contract. Expect 11 Java / 7617 lines / 25 Kotlin. Update the six preceding migration modules to those same counts; remove `SmartisaxInputController.java` from the momentary slice `FROZEN` map while retaining its ShellActivity and ScreenCapture hashes. Update baseline ownership/count assertions. In the offline checker select exactly one source with `exactly_one_source(SRC, "SmartisaxInputController")`, require suffix `.kt`, and leave the existing BACK/HOME policy check intact.

Run before creating Kotlin or deleting Java:

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
set +e
bash -o pipefail -c '{
  python3 -m unittest \
    tests.test_r2_smartisax_input_controller_migration \
    tests.test_r2_smartisax_momentary_bridge_migration \
    tests.test_r2_smartisax_kotlin_migration_baseline \
    tests.test_r2_smartisax_platform_controls_migration \
    tests.test_r2_smartisax_wireless_adb_migration \
    tests.test_r2_smartisax_quick_controls_migration \
    tests.test_r2_smartisax_theme_heading_migration -v
} 2>&1 | tee .superpowers/sdd/input-task-2-red.log'
status=$?
set -e
test "$status" -ne 0
grep -Eq "SmartisaxInputController.kt|12 != 11|24 != 25|8062 != 7617" \
  .superpowers/sdd/input-task-2-red.log
```

Expected: non-zero only because Kotlin ownership/counts are not implemented. A syntax/import/setup error is not acceptable RED.

- [ ] **Step 3: Perform the single-file Kotlin transliteration**

Create `SmartisaxInputController.kt` in package `com.smartisax.browser` with exactly one file-private outer declaration `private class SmartisaxInputController private constructor()`. Its only companion is `companion object`; inside it, expose exactly one Java entry point declared `@JvmStatic @Throws(IOException::class, JSONException::class) fun handle(body: JSONObject?): JSONObject`. Its first statements are exactly the elapsed sample followed by explicit dereference (`val receivedElapsedMs = SystemClock.elapsedRealtime()` then `val request = body!!`), and every later access uses `request`. Keep `private class MoveResult` nested in the outer class and implement every helper/state member privately in the companion. Mandatory construction rules:

- `private val TOUCH_LOCK = Any()` and `private val INJECT_LOCK = Any()` are different objects.
- Keep the named fields `inputManagerInstance`, `injectInputEventMethod`, `streamActive`, `streamDownTime`, `streamPointerId`, `streamLastX`, `streamLastY`, `streamClientBaseElapsedMs`, `streamDeviceBaseUptimeMs`, `streamLastEventTimeUptimeMs`, `streamClientTimingActive`; declare `@Volatile private var lastInjectedMotionEventTimeUptimeMs = 0L`. Kotlin may place private backing fields on the outer class or companion, but `javap` plus the Java reflection helper must prove they are one process-wide state set and the last-motion backing field is volatile.
- Preserve `handle` branch order and set `injectedEvents` to the existing nominal values before result checking. Use ordinary mutable locals so JSON insertion order stays visibly identical.
- Keep tap/key `&&` short-circuiting. Keep swipe’s loop and UP attempt independent after prior failures. In the shared `injectTouchMove` path, every move alias keeps nonempty-array null-object skip/continue and updates last coordinates only on successful points; normalization controls only response type/`pointCount`, not injection selection.
- Keep `synchronized(TOUCH_LOCK)` scopes exactly around stream transitions, including injected calls; keep cache-only `synchronized(INJECT_LOCK)` and invoke after leaving it.
- Use `java.lang.Math.round(...)`, `java.lang.Math.max/min` where necessary for Java overload parity, `String.equals(other, ignoreCase=true)` only for BACK/HOME, and explicit `Double.isNaN/isInfinite` equivalence.
- Catch `ReflectiveOperationException` before `RuntimeException`; preserve exact messages and original cause objects.
- Do not add any object/class beyond the one file-private outer class, its one companion and existing private `MoveResult`; do not add a gateway, interface, coroutine, executor, logging, timeout or alternate backend.

Delete the Java file only after the Kotlin source exists.

- [ ] **Step 4: Synchronize lint baseline without admitting new suppressions**

Do not regenerate the whole inherited baseline: it still contains unrelated historical entries and a broad regeneration would exceed this slice. First temporarily remove only the two old controller records from a working copy of the baseline and run `:apps:SmartisaxShell:lintDebug` expecting exactly the two focused `DiscouragedPrivateApi` reports. Capture their real Kotlin line/column, `errorLine1` source line, and `errorLine2` underline made of spaces plus lint's `~` span; `errorLine2` must come from that focused lint output and must not duplicate the source line. Restore the baseline and, with `apply_patch`, change only those two old controller records to the captured Kotlin path/location/source/underline. Use `rg -n 'getDeclaredMethod\("(getInstance|injectInputEvent)"' apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxInputController.kt` only to cross-check the reported source positions.

Then machine-check that `lint-baseline.xml` still has exactly 60 `<issue>` elements, exactly two controller `DiscouragedPrivateApi` records (the existing `getInstance` and `injectInputEvent` messages), both point to `src/com/smartisax/browser/SmartisaxInputController.kt`, both `errorLine2` values contain `~`, and no Java controller path remains. The Python migration test enforces the same count/message/path/underline rule; no new issue ID/message may be accepted. Preserve the focused failing lint output in `.superpowers/sdd/input-task-2-lint-focused.log` and the final passing lint in the task gate log.

- [ ] **Step 5: Run focused GREEN, unchanged Java suite and JVM ABI inspection**

```bash
bash -o pipefail -c '{
  python3 -m unittest \
    tests.test_r2_smartisax_input_controller_migration \
    tests.test_r2_smartisax_momentary_bridge_migration \
    tests.test_r2_smartisax_kotlin_migration_baseline \
    tests.test_r2_smartisax_platform_controls_migration \
    tests.test_r2_smartisax_wireless_adb_migration \
    tests.test_r2_smartisax_quick_controls_migration \
    tests.test_r2_smartisax_theme_heading_migration -v &&
  ./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
    --tests com.smartisax.browser.SmartisaxInputControllerCompatibilityTest
} 2>&1 | tee .superpowers/sdd/input-task-2-green.log'
classes="apps/SmartisaxShell/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes:apps/SmartisaxShell/build/tmp/kotlin-classes/debug"
bash -o pipefail -c '/opt/homebrew/opt/openjdk@21/bin/javap -classpath "$1" -p -s \
  com.smartisax.browser.SmartisaxInputController \
  com.smartisax.browser.SmartisaxInputController\$Companion \
  com.smartisax.browser.SmartisaxInputController\$MoveResult \
  2>&1 | tee .superpowers/sdd/input-task-2-javap.log' _ "$classes"
python3 - <<'PY'
import pathlib, re
text = pathlib.Path('.superpowers/sdd/input-task-2-javap.log').read_text()
outer = text.split('Compiled from', 2)[1]
class_line = next(line for line in outer.splitlines() if 'class com.smartisax.browser.SmartisaxInputController' in line)
assert re.search(r'^final class com\.smartisax\.browser\.SmartisaxInputController \{', class_line.strip()), class_line
assert 'private com.smartisax.browser.SmartisaxInputController();' in outer
assert outer.count(' handle(') == 1, outer
assert 'public static final org.json.JSONObject handle(org.json.JSONObject) throws java.io.IOException, org.json.JSONException;' in outer
assert 'descriptor: (Lorg/json/JSONObject;)Lorg/json/JSONObject;' in outer
assert 'handle$default' not in outer
assert ' INSTANCE;' not in text
for name in (
    'inputManagerInstance', 'injectInputEventMethod', 'streamActive', 'streamDownTime',
    'streamPointerId', 'streamLastX', 'streamLastY', 'streamClientBaseElapsedMs',
    'streamDeviceBaseUptimeMs', 'streamLastEventTimeUptimeMs',
    'streamClientTimingActive', 'lastInjectedMotionEventTimeUptimeMs'):
    assert name in text, name
assert re.search(r'private static volatile long lastInjectedMotionEventTimeUptimeMs;', text), text
PY
```

Expected: 27/27 focused seven-module Python tests and unchanged 12/12 Java compatibility tests pass. Fresh `javap -p -s` output records the outer, companion and `MoveResult`; the machine check enforces the effective same-package outer ABI, private constructor, unique outer handle descriptor/throws, named process state, volatile diagnostic, and no `INSTANCE`/outer default bridge. Compiler-private companion/helper/accessor layout is recorded for review but otherwise deliberately not frozen.

- [ ] **Step 6: Run Task 2 full gate**

```bash
bash -o pipefail -c '{
  ./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest --rerun-tasks &&
  ./gradlew --no-daemon :apps:SmartisaxShell:lintDebug &&
  python3 -m unittest \
    tests.test_r2_smartisax_input_controller_migration \
    tests.test_r2_smartisax_momentary_bridge_migration \
    tests.test_r2_smartisax_kotlin_migration_baseline \
    tests.test_r2_smartisax_platform_controls_migration \
    tests.test_r2_smartisax_wireless_adb_migration \
    tests.test_r2_smartisax_quick_controls_migration \
    tests.test_r2_smartisax_theme_heading_migration -v &&
  python3 -m unittest discover -s tests -p 'test_r2_smartisax_*.py' -v &&
  python3 tools/r2-agent0-offline-tests.py &&
  test "$(find apps/SmartisaxShell/src -name "*.java" | wc -l | tr -d " ")" = 11 &&
  test "$(find apps/SmartisaxShell/src -name "*.java" -print0 | xargs -0 wc -l | tail -n 1 | awk "{print \$1}")" = 7617 &&
  test "$(find apps/SmartisaxShell/src -name "*.kt" | wc -l | tr -d " ")" = 25 &&
  git diff --check
} 2>&1 | tee .superpowers/sdd/input-task-2-gate.log'
python3 - <<'PY'
import pathlib, xml.etree.ElementTree as ET
files = pathlib.Path('apps/SmartisaxShell/build/test-results/testDebugUnitTest').glob('TEST-*.xml')
total = sum(int(ET.parse(path).getroot().attrib['tests']) for path in files)
assert total == 143, total
PY
```

- [ ] **Step 7: Commit, report and independent dual review**

```bash
git add \
  apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxInputController.java \
  apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxInputController.kt \
  apps/SmartisaxShell/lint-baseline.xml \
  tests/test_r2_smartisax_input_controller_migration.py \
  tests/test_r2_smartisax_kotlin_migration_baseline.py \
  tests/test_r2_smartisax_platform_controls_migration.py \
  tests/test_r2_smartisax_wireless_adb_migration.py \
  tests/test_r2_smartisax_quick_controls_migration.py \
  tests/test_r2_smartisax_theme_heading_migration.py \
  tests/test_r2_smartisax_momentary_bridge_migration.py \
  tools/r2-agent0-offline-tests.py
git commit -m "refactor(shell): migrate input controller to Kotlin"
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/review-package \
  "$(sed -n '1p' .superpowers/sdd/input-task-2-base.txt)" HEAD \
  .superpowers/sdd/input-task-2-review.diff
```

Create `.superpowers/sdd/input-task-2-report.md`; include RED cause, GREEN/full results, fresh machine-checked `javap`, 27/27 focused, 37/37 discovery, 143/143, 11/7617/25, lint-baseline audit, nine hashes and no-device statement. Obtain both approvals before the slice gate.

## Slice Completion Gate

After Task 2 dual approval, run from the committed clean tree:

```bash
set -euo pipefail
{
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
export AAPT2="$PWD/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/aapt2"
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
python3 -m unittest \
  tests.test_r2_smartisax_input_controller_migration \
  tests.test_r2_smartisax_momentary_bridge_migration \
  tests.test_r2_smartisax_kotlin_migration_baseline \
  tests.test_r2_smartisax_platform_controls_migration \
  tests.test_r2_smartisax_wireless_adb_migration \
  tests.test_r2_smartisax_quick_controls_migration \
  tests.test_r2_smartisax_theme_heading_migration -v
python3 -m unittest discover -s tests -p 'test_r2_smartisax_*.py' -v
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest --rerun-tasks
python3 - <<'PY'
import pathlib, xml.etree.ElementTree as ET
files = list(pathlib.Path('apps/SmartisaxShell/build/test-results/testDebugUnitTest').glob('TEST-*.xml'))
assert files, 'fresh JVM XML is missing'
total = sum(int(ET.parse(path).getroot().attrib['tests']) for path in files)
assert total == 143, total
PY
classes="apps/SmartisaxShell/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes:apps/SmartisaxShell/build/tmp/kotlin-classes/debug"
bash -o pipefail -c '/opt/homebrew/opt/openjdk@21/bin/javap -classpath "$1" -p -s \
  com.smartisax.browser.SmartisaxInputController \
  com.smartisax.browser.SmartisaxInputController\$Companion \
  com.smartisax.browser.SmartisaxInputController\$MoveResult \
  2>&1 | tee .superpowers/sdd/input-controller-full-slice-javap.log' _ "$classes"
python3 - <<'PY'
import pathlib, re
text = pathlib.Path('.superpowers/sdd/input-controller-full-slice-javap.log').read_text()
outer = text.split('Compiled from', 2)[1]
class_line = next(line for line in outer.splitlines() if 'class com.smartisax.browser.SmartisaxInputController' in line)
assert re.search(r'^final class com\.smartisax\.browser\.SmartisaxInputController \{', class_line.strip()), class_line
assert 'private com.smartisax.browser.SmartisaxInputController();' in outer
assert outer.count(' handle(') == 1, outer
assert 'public static final org.json.JSONObject handle(org.json.JSONObject) throws java.io.IOException, org.json.JSONException;' in outer
assert 'descriptor: (Lorg/json/JSONObject;)Lorg/json/JSONObject;' in outer
assert 'handle$default' not in outer
assert ' INSTANCE;' not in text
for name in (
    'inputManagerInstance', 'injectInputEventMethod', 'streamActive', 'streamDownTime',
    'streamPointerId', 'streamLastX', 'streamLastY', 'streamClientBaseElapsedMs',
    'streamDeviceBaseUptimeMs', 'streamLastEventTimeUptimeMs',
    'streamClientTimingActive', 'lastInjectedMotionEventTimeUptimeMs'):
    assert name in text, name
assert re.search(r'private static volatile long lastInjectedMotionEventTimeUptimeMs;', text), text
PY
# From this point onward lint and the canonical release build may clean or replace debug outputs;
# the fresh 143-test count and ABI evidence above are already captured and are not read again.
./gradlew --no-daemon :apps:SmartisaxShell:lintDebug
tools/r2-build-smartisax-shell.sh
python3 tools/r2-agent0-offline-tests.py
python3 tools/r2-verify-smartisax-apk.py \
  hard-rom/build/apk/SmartisaxShell.apk --aapt2 "$AAPT2"
python3 tools/r2-compare-smartisax-manifests.py \
  hard-rom/build/apk/SmartisaxShell-legacy.apk \
  hard-rom/build/apk/SmartisaxShell.apk --aapt2 "$AAPT2"
test "$(unzip -Z1 hard-rom/build/apk/SmartisaxShell.apk \
  | awk -F/ '$1 == "lib" && $3 == "libjingle_peerconnection_so.so" { print $2 }' \
  | sort -u | paste -sd, -)" = "arm64-v8a,armeabi-v7a,x86,x86_64"
manifest_apk_sha="$(awk -F= '$1 == "sha256.apk" { print $2 }' hard-rom/build/apk/SmartisaxShell.SHA256SUMS.txt)"
actual_apk_sha="$(shasum -a 256 hard-rom/build/apk/SmartisaxShell.apk | awk '{print $1}')"
test -n "$manifest_apk_sha"
test "$manifest_apk_sha" = "$actual_apk_sha"
shasum -a 256 hard-rom/build/apk/SmartisaxShell.SHA256SUMS.txt
test "$(find apps/SmartisaxShell/src -name '*.java' | wc -l | tr -d ' ')" = 11
test "$(find apps/SmartisaxShell/src -name '*.java' -print0 | xargs -0 wc -l | tail -n 1 | awk '{print $1}')" = 7617
test "$(find apps/SmartisaxShell/src -name '*.kt' | wc -l | tr -d ' ')" = 25
while read -r source_path expected
do
  test "$(shasum -a 256 "$source_path" | awk '{print $1}')" = "$expected"
done <<'HASHES'
apps/SmartisaxShell/src/com/smartisax/browser/ShellActivity.java 9086655f3031c25647d64aee55540c96c8d0f225ad6610c3c2665cfb5585c478
apps/SmartisaxShell/src/com/smartisax/browser/ShellBridge.kt b95a18ec3dcf9799bf3160bf1ed6c85c6a950e11ccad17db733415d19ad0cee1
apps/SmartisaxShell/src/com/smartisax/browser/DevicePortalService.java 7fd2bcc982e408759d97119b079521e2986d6fef32bbf81e66356d8dfaa863a3
apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentRuntime.java 9cb61ab450ddf463d856d376f85cd51712066ab98a459a185a67d205d48e208f
apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxOneStepController.java a5d1df9e1d5595543c398dd90bd81e4dd8ea5b3c18a296b0237b923b64ea17a7
apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxScreenCapture.java 890a169837ea5eec20e76e22122f7a1df2b4446376a1fe97df099eac430c1d89
apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxProjectionCapture.java cd9111d2cbbe92504925dbd195bfa1eb39a866d1b42bb1311d11b6fc8f40417e
apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxTouchMarker.java 7aacc6fea710fb5b9fe763cecbb3868d817dfb91d97d503246a696bf06e4af1e
apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxWebRtcRuntime.java 0d5e03251d8f8d5af4971845ffcf75af9836ff33aaa027c908c11528df9b6daf
HASHES
git diff --check bb363545848d092178f09ebd6a18cc9ef105a7b2..HEAD
test -z "$(git status --porcelain)"
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
df -Pk ${HOME}/Documents/Smartisax
} 2>&1 | tee .superpowers/sdd/input-controller-full-slice.log
test -s .superpowers/sdd/input-controller-full-slice.log
```

Expected evidence:

- exactly 27/27 focused seven-module and 37/37 full-discovery Smartisax migration Python tests, plus 143/143 fresh JVM tests;
- lint, canonical signed release build and `PASS_AGENT0_OFFLINE_TESTS`;
- APK verifier, semantic manifest comparison, exact four ABI set and APK checksum-manifest equality;
- exact 11 Java / 7617 Java lines / 25 Kotlin boundary;
- unchanged Java compatibility suite, fresh machine-checked outer/companion/helper `javap`, effective same-package caller ABI and all nine frozen hashes;
- clean tree and at least 50 GiB free;
- no physical-device command.

Generate `.superpowers/sdd/input-controller-full-slice-review.diff` with `review-package bb363545848d092178f09ebd6a18cc9ef105a7b2 HEAD` and create `.superpowers/sdd/input-controller-full-slice-verification.md` recording task reviews, exact range, RED/GREEN, test counts, `javap`, lint-baseline audit, APK/build-manifest hashes, semantic manifest/ABI results, source counts, nine hashes, clean/disk gates and explicit no-device statement.

Dispatch a fresh independent full-slice reviewer using the most capable available model explicitly. Require separate **Specification compliance** and **Code quality** approval and no unresolved Critical/Important issue. Record both conclusions in `.superpowers/sdd/progress.md`.

Do not use `finishing-a-development-branch`: the approved Kotlin-native migration continues with separately planned Phase 4 slices. Stop after review approval; do not migrate screen capture, projection, Agent Runtime, One Step, Portal, Accessibility, WebRTC or Activity from this plan.
