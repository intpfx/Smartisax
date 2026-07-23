# Smartisax Kotlin Screen Capture Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use `superpowers:subagent-driven-development` to execute this plan task-by-task. Every implementation step follows `superpowers:test-driven-development`; every task uses a fresh explicitly selected model and an independent dual reviewer.

**Goal:** Freeze the complete Java-facing display, SurfaceControl, bitmap conversion, PNG/JPEG, visual-signature and `AgentObservation` contract of `SmartisaxScreenCapture`, then replace only that Java owner with one behavior-equivalent Kotlin owner.

**Architecture:** Keep `com.smartisax.browser.SmartisaxScreenCapture` in its current package and co-locate it at the end of the existing `SmartisaxAgentProvider.kt`; this is the only Kotlin source arrangement that keeps the outer class genuinely private while preserving the Java binary name, six static calls and nested `SmartisaxScreenCapture$AgentObservation` ABI. Task 2 proves the existing 29,747-byte/654-line Agent Provider prefix is byte-identical before accepting the appended Screen Capture owner. Private immutable dispatcher, conversion and encoder function seams let Robolectric execute the hidden reflection and byte-validation branches without public/internal API, mutable hooks or behavior changes.

**Tech Stack:** Gradle 8.13, AGP 8.13.2, Kotlin 2.3.21, JDK 21, compileSdk 35, minSdk/targetSdk 30, Robolectric 4.16.1, JUnit 4, Android `Bitmap`/`SurfaceControl` reflection, `org.json`, Python `unittest`.

## Global Constraints

- Work only in `${HOME}/Documents/Smartisax/.worktrees/smartisax-kotlin-platform-controls` on `codex/kotlin-platform-controls`. The reviewed source base is `e92a5d4234b8053b8113f32411cadd6266b824b1`; Task 1 starts from the later clean plan commit. Do not edit `main` or `origin/main`.
- Keep versionName `0.7.19`, versionCode `70`, minSdk/targetSdk `30`, manifests, Gradle versions/dependencies, signing identity, assets, WebRTC AAR, Portal/Agent/WebRTC protocols and all four packaged ABIs unchanged.
- Task 1 creates only `apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxScreenCaptureCompatibilityTest.java` and `tests/test_r2_smartisax_screen_capture_migration.py`. Production, Manifest, Gradle, lint baseline and tools remain byte-identical.
- Task 2 may append only the complete private Screen Capture owner to `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt`, delete only `SmartisaxScreenCapture.java`, extend the same compatibility suite by exactly ten methods, update the new checker, update ownership/count assertions in the eight existing migration/count modules, select the co-located Kotlin owner exactly once in `tools/r2-agent0-offline-tests.py`, and relocate exactly one ScreenCapture `PrivateApi` baseline location. No other production/build/tool change is allowed.
- Freeze these six neighbors byte-for-byte throughout both tasks: `SmartisaxAgentRuntime.java`, `DevicePortalService.java`, `SmartisaxWebRtcRuntime.java`, `SmartisaxProjectionCapture.java`, `AndroidManifest.xml`, and `apps/SmartisaxShell/build.gradle.kts`. In Task 2, `SmartisaxAgentProvider.kt` is the target container, not a frozen neighbor: its first 29,747 bytes must have SHA-256 `0c08a0990080e42e77e4a904d1233d763479134e599cc7c2c06beb813a73193f` and be byte-for-byte identical to the approved Task 1 file; only an EOF append is allowed.
- Preserve synchronous caller-thread execution. Do not introduce threads, coroutines, `suspend`, caching, stored Context, mutable test hooks or deferred exception delivery.
- Preserve six outer static descriptors: `(Context)AgentObservation throws IOException`, `(Context)[B throws IOException`, `(Context)Bitmap throws IOException`, `(Context)JSONObject throws JSONException`, `(Context)Point`, and `(Context)int`. Kotlin declares every caller-visible `Context` parameter and every private capture/display forwarding parameter as `Context?`: JVM descriptors remain identical, a real Java `null` reaches the existing fallback behavior, and capture entry points do not introduce an eager Kotlin null-check before SurfaceControl dispatch. Both unchanged Java callers must still emit `invokestatic`; they must not call `Companion` or `INSTANCE`.
- Preserve outer binary name/package, non-public final outer shape, private zero-argument constructor, nested binary name `com.smartisax.browser.SmartisaxScreenCapture$AgentObservation`, constructor descriptor `(IIIII[B[B)V`, five real int fields, and all eight observation method descriptors. Kotlin uses `@JvmField` for the five int fields and `@JvmStatic`/`@Throws` for Java linkage.
- Preserve display fallback `1080x2340`, rotation fallback `0`, and `displayJson` insertion order `width,height,rotation`.
- SurfaceControl lookup prefers exactly `screenshot(Rect,int,int,boolean,int)` and falls back to `screenshot(Rect,int,int,int)` only for `NoSuchMethodException`. If the 5-argument method exists but invocation fails, do not call the 4-argument method. Preserve reflection/runtime error strings and causes.
- Preserve `null` result, direct `Bitmap`, reflective `getGraphicBuffer`/`getColorSpace`, hidden `Bitmap.wrapHardwareBuffer(GraphicBuffer,ColorSpace)` first, `HardwareBuffer.createFromGraphicBuffer` plus public-shaped wrap only when the first overload is missing, unsupported/conversion errors, and current ownership. Do not add `HardwareBuffer.close()`.
- Preserve `Bitmap.Config.HARDWARE -> copy(ARGB_8888,false)`, software bitmap identity, PNG quality 100 and full 8-byte magic, Agent max width 720, `Math.round` height, scaling filter `true`, JPEG quality 72 and `FF D8` check.
- Preserve 12x12 sampling, `30/59/11` luma, unsigned byte distance, average threshold `14.0`, cell delta `28`, changed-cell threshold `18`, immediate SHA-256 fingerprint, `Base64.NO_WRAP`, summary order/values, cloned visual-signature input, and intentionally aliased JPEG input.
- Do not add PixelCopy, touch `MediaProjection`, change the default `projection-auto`/bitmap fallback graph, or claim JVM tests prove the R2 vendor SurfaceControl/GraphicBuffer/HARDWARE path.
- The machine-confirmed base is 40 Smartisax Python tests, 155 JVM tests in 28 XML suites, 10 Java owners / 7,308 Java physical lines / 24 Kotlin files, and 60 lint records. Task 1 adds exactly 3 Python and 12 JVM tests: 43 Python, 167 JVM in 29 suites, production still 10/7308/24. Task 2 adds exactly 10 more JVM tests: final 43 Python, 177 JVM in 29 suites, and exactly 9 Java / 6,969 Java lines / 24 Kotlin.
- Task 1 is an explicit characterization exception: create both complete test files before their first run, then record honest GREEN against untouched Java. A compilation/setup failure is not RED. Task 2 must first fail ownership/count assertions on the still-present Java owner, then fail the ten private-seam tests because `SmartisaxScreenCapture$Companion` does not exist before production is changed; parse JUnit XML and reject compilation/setup errors instead of grepping a guessed exception name.
- The lint baseline remains exactly 60 records. Leave 59 Task 1 records byte-semantically identical. For the one ScreenCapture `PrivateApi` record, keep `id` and `message` unchanged but replace `errorLine1`, `errorLine2`, and `<location file line column>` with fresh Kotlin lint evidence from the co-located Provider source. Add no suppression for hidden APIs. Suppress only the two mechanically confirmed `UseKtx` findings, locally on the private methods containing final Provider lines 824 (`createScaledBitmap`) and 1169 (`getPixel`); never suppress `PrivateApi`, another lint id, the class, file, or companion.
- Every Gradle invocation includes `--offline`. Do not run `adb`, `fastboot`, USB/device commands, install, flash, reboot, erase, uninstall, clear-data, live preflight, device screenshot, browser, or public-network command.
- Every fenced shell block begins with `set -euo pipefail`. Expected-RED blocks fail if the command unexpectedly passes. Shell variables use the `smartisax_` prefix and never repurpose `HOME`, `CODEX_HOME`, `path` or other shell/system option variables.
- Each task records base, brief, logs, report and review package under `.superpowers/sdd/`. One implementer writes at a time. Explicitly select `gpt-5.6-terra` for simple complete-code transcription/fixture/count edits; select `gpt-5.6-sol` for integration, ABI/lint judgment, every dual task review and the final whole-slice review. A fresh reviewer separately returns `Specification compliance: APPROVED|CHANGES_REQUIRED` and `Code quality: APPROVED|CHANGES_REQUIRED`; the same implementer fixes all Critical/Important findings in non-amended commits and repeats review until both are approved.
- Maintain ignored `.superpowers/sdd/progress.md`; reconcile it with `git log --oneline e92a5d4..HEAD` after compaction and never redispatch an approved task.
- Enforce 50 GiB before each task and at slice completion:

```bash
set -euo pipefail
smartisax_available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$smartisax_available_kib" -ge 52428800
```

If this fails, stop Gradle and delete only the two verified regenerable directories below; preserve `hard-rom/build/apk`, `.superpowers`, Gradle caches, source and unrelated worktrees. Stop if the second check fails.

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
SmartisaxScreenCapture.java       890a169837ea5eec20e76e22122f7a1df2b4446376a1fe97df099eac430c1d89
SmartisaxProjectionCapture.java   cd9111d2cbbe92504925dbd195bfa1eb39a866d1b42bb1311d11b6fc8f40417e
SmartisaxAgentRuntime.java        9cb61ab450ddf463d856d376f85cd51712066ab98a459a185a67d205d48e208f
DevicePortalService.java          7fd2bcc982e408759d97119b079521e2986d6fef32bbf81e66356d8dfaa863a3
SmartisaxWebRtcRuntime.java       0d5e03251d8f8d5af4971845ffcf75af9836ff33aaa027c908c11528df9b6daf
SmartisaxAgentProvider.kt prefix  0c08a0990080e42e77e4a904d1233d763479134e599cc7c2c06beb813a73193f
                                  29747 bytes / 654 lines
AndroidManifest.xml               652b6b7493038815829a2f18f7402b3f168cd3ef98f9b9603f194ceb8d90a22a
apps/SmartisaxShell/build.gradle.kts
                                  b3e4c2edd38ad923b3237fe13842a2fdd60b8f6165fd0f5e03712d36e8a28327
```

The target Java hash is a Task 1 constraint and disappears only in Task 2. The Agent Provider hash becomes the exact Task 2 prefix gate. The other six hashes remain exact through the full-slice gate.

## File and Responsibility Map

- Task 1 create, Task 2 extend: `apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxScreenCaptureCompatibilityTest.java`.
- Task 1 create, Task 2 update ownership/count expectations: `tests/test_r2_smartisax_screen_capture_migration.py`.
- Task 2 append production while preserving the exact existing prefix: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt`.
- Task 2 delete production: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxScreenCapture.java`.
- Task 2 update count/ownership only: `tests/test_r2_smartisax_kotlin_migration_baseline.py`, `tests/test_r2_smartisax_platform_controls_migration.py`, `tests/test_r2_smartisax_wireless_adb_migration.py`, `tests/test_r2_smartisax_quick_controls_migration.py`, `tests/test_r2_smartisax_theme_heading_migration.py`, `tests/test_r2_smartisax_momentary_bridge_migration.py`, `tests/test_r2_smartisax_input_controller_migration.py`, `tests/test_r2_smartisax_agent_providers_migration.py`.
- Task 2 select Kotlin target/tokens only: `tools/r2-agent0-offline-tests.py`.
- Task 2 relocate one existing record only: `apps/SmartisaxShell/lint-baseline.xml`.

## Execution and Review Loop

For Task N, write `.superpowers/sdd/screen-capture-task-N-base.txt`, generate `.superpowers/sdd/screen-capture-task-N-brief.md`, retain characterization/RED/GREEN/gate logs and `.superpowers/sdd/screen-capture-task-N-report.md`, then generate `.superpowers/sdd/screen-capture-task-N-review.diff` with `review-package BASE HEAD`. The report records commits, exact changed files, first-run result, focused/full totals, ABI/lint/hash/count evidence, known no-device limitation and explicit no-device/no-public-network statement. Review and repair loops complete before the next task.

---

### Task 1: Characterize the untouched Java Screen Capture contract

**Files:**

- Create: `apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxScreenCaptureCompatibilityTest.java`
- Create: `tests/test_r2_smartisax_screen_capture_migration.py`

**Interfaces:**

- Consumes: current Java six-static-method API, nested `AgentObservation`, real source/caller graph, lint baseline and source counts.
- Produces: exactly 12 Java characterization methods plus 3 Python contract methods that pass before production changes and remain immutable except the explicit Task 2 additions/ownership expectations.

- [ ] **Step 1: Preflight, record base and generate the Task 1 brief**

Dispatch one fresh `gpt-5.6-terra` implementer after this preflight; Task 1 is complete-code fixture transcription plus test execution. Use fresh `gpt-5.6-sol` agents for its dual review.

```bash
set -euo pipefail
test "$PWD" = "${HOME}/Documents/Smartisax/.worktrees/smartisax-kotlin-platform-controls"
test "$(git branch --show-current)" = "codex/kotlin-platform-controls"
test "$(git rev-parse e92a5d4234b8053b8113f32411cadd6266b824b1)" = "e92a5d4234b8053b8113f32411cadd6266b824b1"
test "$(git diff --name-only e92a5d4234b8053b8113f32411cadd6266b824b1..HEAD)" = "docs/superpowers/plans/2026-07-23-smartisax-kotlin-screen-capture.md"
test -z "$(git status --porcelain)"
smartisax_available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$smartisax_available_kib" -ge 52428800
git rev-parse HEAD | tee .superpowers/sdd/screen-capture-task-1-base.txt
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/task-brief \
  docs/superpowers/plans/2026-07-23-smartisax-kotlin-screen-capture.md 1 \
  .superpowers/sdd/screen-capture-task-1-brief.md
```

- [ ] **Step 2: Create the complete 12-method Java characterization before first run**

This is the approved characterization exception. Create the complete file below before running it; do not manufacture RED and do not add a production seam in Task 1.

Review-driven Task 1 repair keeps the total at exactly 12 methods while making the existing visual-signature method prove `30/59/11` with pure red/green/blue values `76/150/28` and an explicit 25x19 coordinate-encoded center-sampling map. The ABI helper must reject static observation methods and compare every declared exception array exactly; in particular, `summaryJson()` declares only `JSONException`. The Task 2 Kotlin fixture retains `@Throws(JSONException::class)` on `summaryJson()` so this Java contract remains link-compatible.

```java
package com.smartisax.browser;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Point;
import android.util.Base64;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowDisplay;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30)
public class SmartisaxScreenCaptureCompatibilityTest {
    private static final Class<?> OWNER = SmartisaxScreenCapture.class;

    @Test
    public void outerAndNestedJavaAbiStayCompatible() throws Exception {
        assertTrue(Modifier.isFinal(OWNER.getModifiers()));
        assertFalse(Modifier.isPublic(OWNER.getModifiers()));
        Constructor<?>[] outerConstructors = OWNER.getDeclaredConstructors();
        assertEquals(1, outerConstructors.length);
        assertEquals(0, outerConstructors[0].getParameterCount());
        assertTrue(Modifier.isPrivate(outerConstructors[0].getModifiers()));

        assertStaticMethod("captureForAgent", SmartisaxScreenCapture.AgentObservation.class,
                new Class<?>[] {Context.class}, IOException.class);
        assertStaticMethod("capturePng", byte[].class,
                new Class<?>[] {Context.class}, IOException.class);
        assertStaticMethod("captureBitmap", Bitmap.class,
                new Class<?>[] {Context.class}, IOException.class);
        assertStaticMethod("displayJson", JSONObject.class,
                new Class<?>[] {Context.class}, JSONException.class);
        assertStaticMethod("realDisplaySize", Point.class,
                new Class<?>[] {Context.class});
        assertStaticMethod("displayRotation", int.class,
                new Class<?>[] {Context.class});

        Class<?> observation = SmartisaxScreenCapture.AgentObservation.class;
        assertEquals("com.smartisax.browser.SmartisaxScreenCapture$AgentObservation",
                observation.getName());
        observation.getDeclaredConstructor(
                int.class, int.class, int.class, int.class, int.class,
                byte[].class, byte[].class);
        for (String fieldName : Arrays.asList(
                "originalWidth", "originalHeight", "scaledWidth", "scaledHeight", "rotation")) {
            Field field = observation.getDeclaredField(fieldName);
            assertEquals(int.class, field.getType());
            assertFalse(Modifier.isStatic(field.getModifiers()));
            assertTrue(Modifier.isFinal(field.getModifiers()));
        }
        assertObservationMethod("jpegDataUrl", String.class, new Class<?>[] {});
        assertObservationMethod("fingerprint", String.class, new Class<?>[] {});
        assertObservationMethod("canCompareVisual", boolean.class, new Class<?>[] {observation});
        assertObservationMethod("visualDistance", double.class, new Class<?>[] {observation});
        assertObservationMethod("visualChangedCells", int.class, new Class<?>[] {observation});
        assertObservationMethod("visualCellCount", int.class, new Class<?>[] {});
        assertObservationMethod("materiallyDifferent", boolean.class, new Class<?>[] {observation});
        assertObservationMethod("summaryJson", JSONObject.class, new Class<?>[] {}, JSONException.class);
        Set<String> methodNames = new HashSet<>();
        for (Method method : observation.getDeclaredMethods()) {
            methodNames.add(method.getName());
        }
        assertFalse(methodNames.contains("getOriginalWidth"));
        assertFalse(methodNames.contains("getOriginalHeight"));
        assertFalse(methodNames.contains("getScaledWidth"));
        assertFalse(methodNames.contains("getScaledHeight"));
        assertFalse(methodNames.contains("getRotation"));
    }

    @Test
    public void displaySuccessAndJsonPreserveValuesAndOrder() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        Point size = SmartisaxScreenCapture.realDisplaySize(context);
        int rotation = SmartisaxScreenCapture.displayRotation(context);
        assertTrue(size.x > 0);
        assertTrue(size.y > 0);

        JSONObject json = SmartisaxScreenCapture.displayJson(context);
        assertEquals(size.x, json.getInt("width"));
        assertEquals(size.y, json.getInt("height"));
        assertEquals(rotation, json.getInt("rotation"));
        JSONArray names = json.names();
        assertNotNull(names);
        assertEquals(3, names.length());
        assertEquals("width", names.getString(0));
        assertEquals("height", names.getString(1));
        assertEquals("rotation", names.getString(2));
    }

    @Test
    public void displayFallbackCoversNullInvalidAndRuntimeService() throws Exception {
        Context application = RuntimeEnvironment.getApplication();
        Context nullWindow = new ContextWrapper(application) {
            @Override
            public Object getSystemService(String name) {
                return Context.WINDOW_SERVICE.equals(name) ? null : super.getSystemService(name);
            }
        };
        Context throwingWindow = new ContextWrapper(application) {
            @Override
            public Object getSystemService(String name) {
                if (Context.WINDOW_SERVICE.equals(name)) {
                    throw new IllegalStateException("window_boom");
                }
                return super.getSystemService(name);
            }
        };

        assertEquals(new Point(1080, 2340), SmartisaxScreenCapture.realDisplaySize(null));
        assertEquals(0, SmartisaxScreenCapture.displayRotation(null));
        JSONObject nullJson = SmartisaxScreenCapture.displayJson(null);
        assertEquals(1080, nullJson.getInt("width"));
        assertEquals(2340, nullJson.getInt("height"));
        assertEquals(0, nullJson.getInt("rotation"));
        JSONArray nullNames = nullJson.names();
        assertNotNull(nullNames);
        assertEquals(3, nullNames.length());
        assertEquals("width", nullNames.getString(0));
        assertEquals("height", nullNames.getString(1));
        assertEquals("rotation", nullNames.getString(2));

        assertEquals(new Point(1080, 2340), SmartisaxScreenCapture.realDisplaySize(nullWindow));
        assertEquals(0, SmartisaxScreenCapture.displayRotation(nullWindow));
        assertEquals(new Point(1080, 2340), SmartisaxScreenCapture.realDisplaySize(throwingWindow));
        assertEquals(0, SmartisaxScreenCapture.displayRotation(throwingWindow));

        android.view.Display display = ShadowDisplay.getDefaultDisplay();
        Point original = new Point();
        display.getRealSize(original);
        ShadowDisplay shadowDisplay = Shadow.extract(display);
        try {
            shadowDisplay.setRealWidth(0);
            shadowDisplay.setRealHeight(-7);
            assertEquals(
                    new Point(1080, 2340),
                    SmartisaxScreenCapture.realDisplaySize(application));
        } finally {
            shadowDisplay.setRealWidth(original.x);
            shadowDisplay.setRealHeight(original.y);
        }
    }

    @Test
    public void bitmapResultNullDirectAndNullGraphicBufferStayExact() throws Exception {
        Bitmap direct = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888);
        assertNull(invokeHidden("bitmapFromSurfaceResult",
                new Class<?>[] {Object.class}, new Object[] {null}));
        assertSame(direct, invokeHidden("bitmapFromSurfaceResult",
                new Class<?>[] {Object.class}, direct));
        assertNull(invokeHidden("bitmapFromSurfaceResult",
                new Class<?>[] {Object.class}, new NullGraphicBufferResult()));
    }

    @Test
    public void missingResultAccessorsMapConversionErrorAndCause() throws Exception {
        IOException error = invokeHiddenIOException(
                "bitmapFromSurfaceResult", new Class<?>[] {Object.class}, new Object());
        assertEquals(
                "surfacecontrol_screenshot_buffer_convert_failed class=java.lang.Object",
                error.getMessage());
        assertTrue(error.getCause() instanceof NoSuchMethodException);
    }

    @Test
    public void throwingResultAccessorPreservesInvocationCause() throws Exception {
        IOException error = invokeHiddenIOException(
                "bitmapFromSurfaceResult",
                new Class<?>[] {Object.class},
                new ThrowingGraphicBufferResult());
        assertEquals(
                "surfacecontrol_screenshot_buffer_convert_failed class="
                        + ThrowingGraphicBufferResult.class.getName(),
                error.getMessage());
        assertTrue(error.getCause() instanceof InvocationTargetException);
        assertTrue(error.getCause().getCause() instanceof IllegalStateException);
        assertEquals("graphic_boom", error.getCause().getCause().getMessage());
    }

    @Test
    public void readableBitmapKeepsSoftwareAndCopiesHardware() throws Exception {
        Bitmap software = Bitmap.createBitmap(4, 3, Bitmap.Config.ARGB_8888);
        assertSame(software, invokeHidden(
                "readableBitmap", new Class<?>[] {Bitmap.class}, software));

        Bitmap hardware = software.copy(Bitmap.Config.HARDWARE, false);
        assertNotNull(hardware);
        Bitmap readable = (Bitmap) invokeHidden(
                "readableBitmap", new Class<?>[] {Bitmap.class}, hardware);
        assertNotNull(readable);
        assertNotSame(hardware, readable);
        assertEquals(Bitmap.Config.ARGB_8888, readable.getConfig());
        assertEquals(4, readable.getWidth());
        assertEquals(3, readable.getHeight());
    }

    @Test
    public void pngMagicRequiresAllEightBytes() throws Exception {
        byte[] png = new byte[] {
                (byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a
        };
        assertEquals(true, invokeHidden("isPng", new Class<?>[] {byte[].class}, png));
        for (int index = 0; index < png.length; index++) {
            byte[] changed = png.clone();
            changed[index] ^= 0x01;
            assertEquals(false, invokeHidden(
                    "isPng", new Class<?>[] {byte[].class}, changed));
        }
        assertEquals(false, invokeHidden(
                "isPng", new Class<?>[] {byte[].class}, new byte[7]));
    }

    @Test
    public void visualSignatureUsesTwelveByTwelveLumaSampling() throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(12, 12, Bitmap.Config.ARGB_8888);
        for (int row = 0; row < 12; row++) {
            for (int column = 0; column < 12; column++) {
                int value = row * 12 + column;
                bitmap.setPixel(column, row, Color.rgb(value, value, value));
            }
        }
        byte[] signature = (byte[]) invokeHidden(
                "visualSignature", new Class<?>[] {Bitmap.class}, bitmap);
        assertEquals(144, signature.length);
        for (int index = 0; index < signature.length; index++) {
            assertEquals(index, signature[index] & 0xff);
        }

        Bitmap colors = Bitmap.createBitmap(12, 12, Bitmap.Config.ARGB_8888);
        colors.eraseColor(Color.rgb(255, 0, 0));
        byte[] redSignature = (byte[]) invokeHidden(
                "visualSignature", new Class<?>[] {Bitmap.class}, colors);
        assertEquals(76, redSignature[0] & 0xff);
        colors.eraseColor(Color.rgb(0, 255, 0));
        byte[] greenSignature = (byte[]) invokeHidden(
                "visualSignature", new Class<?>[] {Bitmap.class}, colors);
        assertEquals(150, greenSignature[0] & 0xff);
        colors.eraseColor(Color.rgb(0, 0, 255));
        byte[] blueSignature = (byte[]) invokeHidden(
                "visualSignature", new Class<?>[] {Bitmap.class}, colors);
        assertEquals(28, blueSignature[0] & 0xff);

        Bitmap coordinateMap = Bitmap.createBitmap(25, 19, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < coordinateMap.getHeight(); y++) {
            for (int x = 0; x < coordinateMap.getWidth(); x++) {
                coordinateMap.setPixel(x, y, Color.rgb(x * 10, y * 10, 0));
            }
        }
        byte[] coordinateSignature = (byte[]) invokeHidden(
                "visualSignature", new Class<?>[] {Bitmap.class}, coordinateMap);
        int[] expectedXs = {1, 3, 5, 7, 9, 11, 13, 15, 17, 19, 21, 23};
        int[] expectedYs = {1, 2, 4, 5, 7, 8, 10, 11, 13, 14, 16, 17};
        for (int row = 0; row < expectedYs.length; row++) {
            for (int column = 0; column < expectedXs.length; column++) {
                int expected = ((expectedXs[column] * 10) * 30
                        + (expectedYs[row] * 10) * 59) / 100;
                assertEquals(expected, coordinateSignature[row * 12 + column] & 0xff);
            }
        }
    }

    @Test
    public void observationFingerprintSummaryCloneAndJpegAliasStayExact() throws Exception {
        byte[] jpeg = new byte[] {1, 2, 3};
        byte[] visual = new byte[] {4};
        String initialFingerprint = sha256(jpeg);
        SmartisaxScreenCapture.AgentObservation observation =
                new SmartisaxScreenCapture.AgentObservation(800, 400, 720, 360, 3, jpeg, visual);
        visual[0] = 99;
        jpeg[0] = 9;

        SmartisaxScreenCapture.AgentObservation sameVisual =
                new SmartisaxScreenCapture.AgentObservation(
                        1, 1, 1, 1, 0, new byte[] {7}, new byte[] {4});
        assertEquals(0.0, observation.visualDistance(sameVisual), 0.0);
        assertEquals(initialFingerprint, observation.fingerprint());
        assertEquals(
                "data:image/jpeg;base64,"
                        + Base64.encodeToString(new byte[] {9, 2, 3}, Base64.NO_WRAP),
                observation.jpegDataUrl());
        JSONObject summary = observation.summaryJson();
        assertEquals(800, summary.getInt("originalWidth"));
        assertEquals(400, summary.getInt("originalHeight"));
        assertEquals(720, summary.getInt("scaledWidth"));
        assertEquals(360, summary.getInt("scaledHeight"));
        assertEquals(3, summary.getInt("rotation"));
        assertEquals("image/jpeg", summary.getString("mime"));
        assertEquals(3, summary.getInt("jpegBytes"));
        assertEquals("12x12", summary.getString("visualSignature"));
        assertEquals(initialFingerprint.substring(0, 16), summary.getString("fingerprint"));
        assertFalse(summary.getBoolean("stored"));
        JSONArray names = summary.names();
        assertNotNull(names);
        assertEquals(10, names.length());
        String[] expectedNames = {
                "originalWidth", "originalHeight", "scaledWidth", "scaledHeight",
                "rotation", "mime", "jpegBytes", "visualSignature", "fingerprint", "stored"
        };
        for (int index = 0; index < expectedNames.length; index++) {
            assertEquals(expectedNames[index], names.getString(index));
        }
    }

    @Test
    public void visualComparisonUsesUnsignedDistanceAndSentinels() {
        SmartisaxScreenCapture.AgentObservation high = observation(new byte[] {(byte) 0xff});
        SmartisaxScreenCapture.AgentObservation low = observation(new byte[] {0});
        SmartisaxScreenCapture.AgentObservation mismatch = observation(new byte[] {0, 0});
        SmartisaxScreenCapture.AgentObservation empty = observation(null);

        assertTrue(high.canCompareVisual(low));
        assertEquals(255.0, high.visualDistance(low), 0.0);
        assertEquals(1, high.visualChangedCells(low));
        assertEquals(1, high.visualCellCount());
        assertFalse(high.canCompareVisual(null));
        assertFalse(high.canCompareVisual(mismatch));
        assertFalse(empty.canCompareVisual(observation(null)));
        assertEquals(-1.0, high.visualDistance(mismatch), 0.0);
        assertEquals(0, high.visualChangedCells(mismatch));
    }

    @Test
    public void materialThresholdsRemainFourteenTwentyEightAndEighteen() {
        byte[] zero = new byte[144];
        byte[] averageFourteen = new byte[144];
        Arrays.fill(averageFourteen, (byte) 14);
        byte[] seventeenCells = new byte[144];
        Arrays.fill(seventeenCells, 0, 17, (byte) 28);
        byte[] eighteenCells = new byte[144];
        Arrays.fill(eighteenCells, 0, 18, (byte) 28);

        SmartisaxScreenCapture.AgentObservation base = observation(zero);
        assertTrue(base.materiallyDifferent(observation(averageFourteen)));
        assertFalse(base.materiallyDifferent(observation(seventeenCells)));
        assertTrue(base.materiallyDifferent(observation(eighteenCells)));
        assertEquals(17, base.visualChangedCells(observation(seventeenCells)));
        assertEquals(18, base.visualChangedCells(observation(eighteenCells)));
    }

    private static SmartisaxScreenCapture.AgentObservation observation(byte[] signature) {
        return new SmartisaxScreenCapture.AgentObservation(
                1, 1, 1, 1, 0, new byte[] {1}, signature);
    }

    private static void assertStaticMethod(
            String name, Class<?> returnType, Class<?>[] parameterTypes,
            Class<?>... exceptionTypes) throws Exception {
        Method method = OWNER.getDeclaredMethod(name, parameterTypes);
        assertTrue(Modifier.isStatic(method.getModifiers()));
        assertEquals(returnType, method.getReturnType());
        assertArrayEquals(exceptionTypes, method.getExceptionTypes());
    }

    private static void assertObservationMethod(
            String name, Class<?> returnType, Class<?>[] parameterTypes,
            Class<?>... exceptionTypes) throws Exception {
        Method method = SmartisaxScreenCapture.AgentObservation.class
                .getDeclaredMethod(name, parameterTypes);
        assertEquals(returnType, method.getReturnType());
        assertFalse(Modifier.isStatic(method.getModifiers()));
        assertArrayEquals(exceptionTypes, method.getExceptionTypes());
    }

    private static Object invokeHidden(
            String name, Class<?>[] parameterTypes, Object... arguments) throws Exception {
        MethodTarget target = hiddenMethod(name, parameterTypes);
        try {
            return target.method.invoke(target.receiver, arguments);
        } catch (InvocationTargetException error) {
            throw error;
        }
    }

    private static IOException invokeHiddenIOException(
            String name, Class<?>[] parameterTypes, Object... arguments) throws Exception {
        try {
            invokeHidden(name, parameterTypes, arguments);
            fail("expected IOException from " + name);
            return null;
        } catch (InvocationTargetException error) {
            assertTrue(error.getCause() instanceof IOException);
            return (IOException) error.getCause();
        }
    }

    private static MethodTarget hiddenMethod(
            String name, Class<?>[] parameterTypes) throws Exception {
        try {
            Method method = OWNER.getDeclaredMethod(name, parameterTypes);
            method.setAccessible(true);
            return new MethodTarget(null, method);
        } catch (NoSuchMethodException javaShapeMissing) {
            Class<?> companionClass = Class.forName(OWNER.getName() + "$Companion");
            Method method = companionClass.getDeclaredMethod(name, parameterTypes);
            method.setAccessible(true);
            Field field = OWNER.getDeclaredField("Companion");
            field.setAccessible(true);
            return new MethodTarget(field.get(null), method);
        }
    }

    private static String sha256(byte[] bytes) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder builder = new StringBuilder(digest.length * 2);
        for (byte value : digest) {
            builder.append(String.format("%02x", value & 0xff));
        }
        return builder.toString();
    }

    public static final class NullGraphicBufferResult {
        public Object getGraphicBuffer() {
            return null;
        }

        public Object getColorSpace() {
            return null;
        }
    }

    public static final class ThrowingGraphicBufferResult {
        public Object getGraphicBuffer() {
            throw new IllegalStateException("graphic_boom");
        }

        public Object getColorSpace() {
            return null;
        }
    }

    private static final class MethodTarget {
        final Object receiver;
        final Method method;

        MethodTarget(Object receiver, Method method) {
            this.receiver = receiver;
            this.method = method;
        }
    }
}
```

- [ ] **Step 3: Add the complete three-method Python source/graph/lint checker**

```python
import hashlib
import pathlib
import re
import unittest
import xml.etree.ElementTree as ET


ROOT = pathlib.Path(__file__).resolve().parents[1]
SRC = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
TARGET_JAVA = SRC / "SmartisaxScreenCapture.java"
TARGET_KOTLIN = SRC / "SmartisaxScreenCapture.kt"
COMPAT = ROOT / "apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxScreenCaptureCompatibilityTest.java"
BASELINE = ROOT / "apps/SmartisaxShell/lint-baseline.xml"
FROZEN = {
    SRC / "SmartisaxProjectionCapture.java": "cd9111d2cbbe92504925dbd195bfa1eb39a866d1b42bb1311d11b6fc8f40417e",
    SRC / "SmartisaxAgentRuntime.java": "9cb61ab450ddf463d856d376f85cd51712066ab98a459a185a67d205d48e208f",
    SRC / "DevicePortalService.java": "7fd2bcc982e408759d97119b079521e2986d6fef32bbf81e66356d8dfaa863a3",
    SRC / "SmartisaxWebRtcRuntime.java": "0d5e03251d8f8d5af4971845ffcf75af9836ff33aaa027c908c11528df9b6daf",
    SRC / "SmartisaxAgentProvider.kt": "0c08a0990080e42e77e4a904d1233d763479134e599cc7c2c06beb813a73193f",
    ROOT / "apps/SmartisaxShell/AndroidManifest.xml": "652b6b7493038815829a2f18f7402b3f168cd3ef98f9b9603f194ceb8d90a22a",
    ROOT / "apps/SmartisaxShell/build.gradle.kts": "b3e4c2edd38ad923b3237fe13842a2fdd60b8f6165fd0f5e03712d36e8a28327",
}


def sha256(path: pathlib.Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


class SmartisaxScreenCaptureMigrationTest(unittest.TestCase):
    def test_java_owner_counts_and_frozen_hashes_match_reviewed_base(self):
        self.assertTrue(TARGET_JAVA.is_file())
        self.assertFalse(TARGET_KOTLIN.exists())
        self.assertEqual(
            "890a169837ea5eec20e76e22122f7a1df2b4446376a1fe97df099eac430c1d89",
            sha256(TARGET_JAVA),
        )
        self.assertEqual(10, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.java"))))
        self.assertEqual(
            7308,
            sum(len(path.read_text("utf-8").splitlines())
                for path in (ROOT / "apps/SmartisaxShell/src").rglob("*.java")),
        )
        self.assertEqual(24, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.kt"))))
        for path, expected in FROZEN.items():
            self.assertEqual(expected, sha256(path), path)

    def test_direct_call_graph_projection_split_and_no_reflection_caller_are_frozen(self):
        runtime = (SRC / "SmartisaxAgentRuntime.java").read_text("utf-8")
        portal = (SRC / "DevicePortalService.java").read_text("utf-8")
        webrtc = (SRC / "SmartisaxWebRtcRuntime.java").read_text("utf-8")
        projection = (SRC / "SmartisaxProjectionCapture.java").read_text("utf-8")
        owner = TARGET_JAVA.read_text("utf-8")
        for token in (
            "SmartisaxScreenCapture.captureForAgent(context)",
            "SmartisaxScreenCapture.displayJson(context)",
            "SmartisaxScreenCapture.realDisplaySize(context)",
            "SmartisaxScreenCapture.AgentObservation",
        ):
            self.assertIn(token, runtime)
        for token in (
            "SmartisaxScreenCapture.displayJson(service)",
            "SmartisaxScreenCapture.realDisplaySize(service)",
            "SmartisaxScreenCapture.displayRotation(service)",
            "SmartisaxScreenCapture.capturePng(service)",
            "SmartisaxScreenCapture.captureBitmap(service)",
            "new SmartisaxWebRtcRuntime.FrameProvider()",
            "return screenshotBitmap();",
        ):
            self.assertIn(token, portal)
        self.assertIn("new ScreenFramePump(frameProvider", webrtc)
        self.assertIn("SmartisaxProjectionCapture.createMediaProjection(context)", webrtc)
        self.assertIn('CAPTURE_BACKEND_AUTO = "projection-auto"', webrtc)
        self.assertIn('CAPTURE_BACKEND_BITMAP = "bitmap-i420"', webrtc)
        self.assertIn("static MediaProjection createMediaProjection(Context context)", projection)
        self.assertNotIn("SmartisaxScreenCapture", projection)
        self.assertNotIn("PixelCopy", owner)
        self.assertNotIn("MediaProjection", owner)
        reflection_needles = (
            'Class.forName("com.smartisax.browser.SmartisaxScreenCapture")',
            'loadClass("com.smartisax.browser.SmartisaxScreenCapture")',
        )
        for path in (ROOT / "apps/SmartisaxShell/src").rglob("*"):
            if path.suffix not in {".java", ".kt"} or path in {TARGET_JAVA, TARGET_KOTLIN}:
                continue
            text = path.read_text("utf-8")
            for needle in reflection_needles:
                self.assertNotIn(needle, text, path)

    def test_complete_characterization_and_java_lint_lineage_are_exact(self):
        test = COMPAT.read_text("utf-8")
        self.assertEqual(12, len(re.findall(r"(?m)^    @Test$", test)))
        for name in (
            "outerAndNestedJavaAbiStayCompatible",
            "displaySuccessAndJsonPreserveValuesAndOrder",
            "displayFallbackCoversNullInvalidAndRuntimeService",
            "bitmapResultNullDirectAndNullGraphicBufferStayExact",
            "missingResultAccessorsMapConversionErrorAndCause",
            "throwingResultAccessorPreservesInvocationCause",
            "readableBitmapKeepsSoftwareAndCopiesHardware",
            "pngMagicRequiresAllEightBytes",
            "visualSignatureUsesTwelveByTwelveLumaSampling",
            "observationFingerprintSummaryCloneAndJpegAliasStayExact",
            "visualComparisonUsesUnsignedDistanceAndSentinels",
            "materialThresholdsRemainFourteenTwentyEightAndEighteen",
        ):
            self.assertIn(f"void {name}(", test)

        required_coverage = (
            "assertEquals(76, redSignature[0] & 0xff);",
            "assertEquals(150, greenSignature[0] & 0xff);",
            "assertEquals(28, blueSignature[0] & 0xff);",
            "int[] expectedXs = {1, 3, 5, 7, 9, 11, 13, 15, 17, 19, 21, 23};",
            "int[] expectedYs = {1, 2, 4, 5, 7, 8, 10, 11, 13, 14, 16, 17};",
            "assertFalse(Modifier.isStatic(method.getModifiers()));",
            "assertArrayEquals(exceptionTypes, method.getExceptionTypes());",
            "assertObservationMethod(\"summaryJson\", JSONObject.class, new Class<?>[] {}, JSONException.class);",
        )
        missing = [token for token in required_coverage if token not in test]
        self.assertEqual([], missing, "screen_capture_characterization_coverage_missing")

        owner = TARGET_JAVA.read_text("utf-8")
        five = '"screenshot", Rect.class, int.class, int.class, boolean.class, int.class'
        four = '"screenshot", Rect.class, int.class, int.class, int.class'
        self.assertEqual(1, owner.count(five))
        self.assertEqual(1, owner.count(four))
        self.assertLess(owner.index(five), owner.index("catch (NoSuchMethodException ignored)"))
        self.assertLess(owner.index("catch (NoSuchMethodException ignored)"), owner.index(four))
        for token in (
            'Class.forName("android.graphics.GraphicBuffer")',
            '"wrapHardwareBuffer", graphicBufferClass, colorSpaceClass',
            '"createFromGraphicBuffer", graphicBufferClass',
            "surfacecontrol_screenshot_reflection_failed",
            "surfacecontrol_screenshot_runtime_failed",
            "surfacecontrol_screenshot_unsupported_bitmap_result",
            "surfacecontrol_screenshot_buffer_convert_failed class=",
            "Bitmap.Config.HARDWARE",
            "Bitmap.Config.ARGB_8888",
            "Bitmap.CompressFormat.PNG, 100",
            "Bitmap.CompressFormat.JPEG, AGENT_JPEG_QUALITY",
            "AGENT_MAX_IMAGE_WIDTH = 720",
            "AGENT_JPEG_QUALITY = 72",
            "VISUAL_SIGNATURE_COLUMNS = 12",
            "VISUAL_SIGNATURE_ROWS = 12",
            "MATERIAL_VISUAL_DISTANCE = 14.0d",
            "MATERIAL_VISUAL_CELL_DELTA = 28",
            "MATERIAL_VISUAL_CHANGED_CELLS = 18",
        ):
            self.assertIn(token, owner)

        issues = ET.parse(BASELINE).getroot().findall("issue")
        self.assertEqual(60, len(issues))
        screen = []
        for issue in issues:
            location = issue.find("location")
            if (issue.attrib.get("id") == "PrivateApi" and location is not None \
            and location.attrib.get("file", "").endswith("SmartisaxScreenCapture.java")):
                screen.append((issue, location))
        self.assertEqual(1, len(screen))
        issue, location = screen[0]
        self.assertEqual(("161", "43"), (location.attrib["line"], location.attrib["column"]))
        self.assertEqual(
            "Accessing internal APIs via reflection is not supported and may not work "
            "on all devices or in the future",
            issue.attrib["message"],
        )
        self.assertIn('Class.forName("android.graphics.GraphicBuffer")', issue.attrib["errorLine1"])


if __name__ == "__main__":
    unittest.main()
```

- [ ] **Step 4: Run the first complete characterization and record honest GREEN**

```bash
set -euo pipefail
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
bash -euo pipefail -c '{
  python3 -m unittest tests.test_r2_smartisax_screen_capture_migration -v &&
  ./gradlew --offline --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
    --tests com.smartisax.browser.SmartisaxScreenCaptureCompatibilityTest
} 2>&1 | tee .superpowers/sdd/screen-capture-task-1-characterization.log'
grep -q "OK" .superpowers/sdd/screen-capture-task-1-characterization.log
grep -q "BUILD SUCCESSFUL" .superpowers/sdd/screen-capture-task-1-characterization.log
```

Expected: Python 3/3 and Java compatibility 12/12 pass on the untouched Java owner. If the fixture does not compile or an assertion contradicts the reviewed source, repair the test before continuing and describe that as fixture repair, never RED.

For a review-driven Task 1 characterization repair, first add the `required_coverage` checker tokens and retain the resulting failed Python audit as a real RED. Then add the complete approved fixture/plan synchronization and run this single fail-closed, sequential joint evidence block; it must never claim an older JVM-only log proves a Python first run.

```bash
set -euo pipefail
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
{
  python3 -m unittest tests.test_r2_smartisax_screen_capture_migration -v
  ./gradlew --offline --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
    --tests com.smartisax.browser.SmartisaxScreenCaptureCompatibilityTest
} 2>&1 | tee .superpowers/sdd/screen-capture-task-1-review-repair.log
grep -q "Ran 3 tests" .superpowers/sdd/screen-capture-task-1-review-repair.log
grep -q "OK" .superpowers/sdd/screen-capture-task-1-review-repair.log
grep -q "BUILD SUCCESSFUL" .superpowers/sdd/screen-capture-task-1-review-repair.log
python3 - <<'PY'
import pathlib
import xml.etree.ElementTree as ET

files = sorted(pathlib.Path(
    "apps/SmartisaxShell/build/test-results/testDebugUnitTest"
).glob("*SmartisaxScreenCaptureCompatibilityTest*.xml"))
assert len(files) == 1, len(files)
root = ET.parse(files[0]).getroot()
assert int(root.attrib["tests"]) == 12
assert int(root.attrib["failures"]) + int(root.attrib["errors"]) == 0
PY
```

- [ ] **Step 5: Run the Task 1 full gate and preserve the lint snapshot**

```bash
set -euo pipefail
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
bash -euo pipefail -c '{
  python3 -m unittest discover -s tests -p "test_r2_smartisax_*.py" -v &&
  ./gradlew --offline --no-daemon :apps:SmartisaxShell:testDebugUnitTest --rerun-tasks &&
  ./gradlew --offline --no-daemon :apps:SmartisaxShell:lintDebug --rerun-tasks &&
  python3 tools/r2-agent0-offline-tests.py &&
  git diff --check
} 2>&1 | tee .superpowers/sdd/screen-capture-task-1-gate.log'
python3 - <<'PY'
import pathlib
import xml.etree.ElementTree as ET

files = sorted(pathlib.Path(
    "apps/SmartisaxShell/build/test-results/testDebugUnitTest"
).glob("TEST-*.xml"))
assert len(files) == 29, len(files)
roots = [ET.parse(path).getroot() for path in files]
assert sum(int(root.attrib["tests"]) for root in roots) == 167
assert sum(int(root.attrib["failures"]) + int(root.attrib["errors"]) for root in roots) == 0
PY
cp apps/SmartisaxShell/lint-baseline.xml \
  .superpowers/sdd/screen-capture-task-1-lint-baseline.xml
cp apps/SmartisaxShell/build/reports/lint-results-debug.xml \
  .superpowers/sdd/screen-capture-task-1-lint-report.xml
test -s .superpowers/sdd/screen-capture-task-1-lint-baseline.xml
test -s .superpowers/sdd/screen-capture-task-1-lint-report.xml
test "$(find apps/SmartisaxShell/src -name '*.java' | wc -l | tr -d ' ')" = 10
test "$(find apps/SmartisaxShell/src -name '*.java' -print0 | xargs -0 wc -l | tail -n 1 | awk '{print $1}')" = 7308
test "$(find apps/SmartisaxShell/src -name '*.kt' | wc -l | tr -d ' ')" = 24
test "$(shasum -a 256 apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxScreenCapture.java | awk '{print $1}')" = \
  "890a169837ea5eec20e76e22122f7a1df2b4446376a1fe97df099eac430c1d89"
smartisax_available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$smartisax_available_kib" -ge 52428800
```

Expected: 43/43 Smartisax Python, 167/167 JVM in 29 XML suites, lint `BUILD SUCCESSFUL`, `PASS_AGENT0_OFFLINE_TESTS`, unchanged 10/7308/24 production, unchanged target/frozen hashes, clean diff check and at least 50 GiB.

- [ ] **Step 6: Commit, report, package and obtain independent Task 1 approval**

```bash
set -euo pipefail
git add \
  apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxScreenCaptureCompatibilityTest.java \
  tests/test_r2_smartisax_screen_capture_migration.py
git commit -m "test(shell): characterize screen capture contract"
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/review-package \
  "$(sed -n '1p' .superpowers/sdd/screen-capture-task-1-base.txt)" HEAD \
  .superpowers/sdd/screen-capture-task-1-review.diff
```

Write `.superpowers/sdd/screen-capture-task-1-report.md` with characterization-first evidence, exact 3/3, 12/12, 43/43 and 167/167 totals, 29 suites, lint snapshot, offline checker, 10/7308/24, eight hashes, disk/diff gates and the no-device/no-public-network statement. Dispatch a fresh read-only reviewer with the brief, report and review package. If either verdict requires changes, send every Critical/Important finding to the same implementer, require a non-amended repair commit plus covering/full tests in the appended report, regenerate the package and re-review. Append the approved commit range and both approval verdicts to the ignored ledger only after review is clean.

---

### Task 2: Replace the single Java owner with behavior-equivalent Kotlin

**Files:**

- Modify by append only: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt`
- Delete: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxScreenCapture.java`
- Modify: `apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxScreenCaptureCompatibilityTest.java`
- Modify: `tests/test_r2_smartisax_screen_capture_migration.py`
- Modify counts/ownership only: the eight existing modules listed in the File and Responsibility Map
- Modify source selection/tokens only: `tools/r2-agent0-offline-tests.py`
- Modify one location only: `apps/SmartisaxShell/lint-baseline.xml`

**Interfaces:**

- Consumes: approved Task 1 compatibility suite and lint snapshot.
- Produces: one co-located non-public Kotlin owner with unchanged Java ABI/callers, an exact byte-identical Agent Provider prefix, and private immutable SurfaceControl, conversion and encoding seams used only by ten new Robolectric tests.

- [ ] **Step 1: Preflight, record approved Task 1 base and generate the Task 2 brief**

Dispatch one fresh `gpt-5.6-sol` implementer after this preflight because Task 2 coordinates Kotlin ABI, prefix, lint and multi-file count gates. Use a different fresh `gpt-5.6-sol` agent for dual review.

```bash
set -euo pipefail
test "$PWD" = "${HOME}/Documents/Smartisax/.worktrees/smartisax-kotlin-platform-controls"
test "$(git branch --show-current)" = "codex/kotlin-platform-controls"
test -z "$(git status --porcelain)"
test -s .superpowers/sdd/screen-capture-task-1-lint-baseline.xml
test -s .superpowers/sdd/screen-capture-task-1-lint-report.xml
smartisax_available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$smartisax_available_kib" -ge 52428800
git rev-parse HEAD | tee .superpowers/sdd/screen-capture-task-2-base.txt
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/task-brief \
  docs/superpowers/plans/2026-07-23-smartisax-kotlin-screen-capture.md 2 \
  .superpowers/sdd/screen-capture-task-2-brief.md
```

- [ ] **Step 2: Change ownership/count/checker expectations first and prove genuine RED**

Make these exact expectation changes while `SmartisaxScreenCapture.java` still exists and before creating Kotlin:

```python
# tests/test_r2_smartisax_screen_capture_migration.py
self.assertFalse(TARGET_JAVA.exists(), f"deleted Java owner still present: {TARGET_JAVA}")
self.assertFalse(TARGET_KOTLIN.exists(), f"standalone Kotlin owner is forbidden: {TARGET_KOTLIN}")
self.assertTrue(PROVIDER_KOTLIN.is_file(), f"co-located Kotlin container missing: {PROVIDER_KOTLIN}")
self.assertEqual(9, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.java"))))
self.assertEqual(
    6969,
    sum(len(path.read_text("utf-8").splitlines())
        for path in (ROOT / "apps/SmartisaxShell/src").rglob("*.java")),
)
self.assertEqual(24, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.kt"))))
```

For this RED only, delete the Java target-hash assertion from the first method, remove `SmartisaxAgentProvider.kt` from `FROZEN`, retain the other six hashes, and define `PROVIDER_KOTLIN = SRC / "SmartisaxAgentProvider.kt"`. Do not otherwise alter the second or third checker method: `owner` still reads `TARGET_JAVA`, the compatibility assertion remains exactly 12 methods, its tuple remains exactly the original 12 names, and the Java lint-lineage assertions remain active. Run the focused Python set now and require failure for ownership/count only:

```bash
set -euo pipefail
if python3 -m unittest \
  tests.test_r2_smartisax_screen_capture_migration \
  tests.test_r2_smartisax_kotlin_migration_baseline \
  tests.test_r2_smartisax_platform_controls_migration \
  tests.test_r2_smartisax_wireless_adb_migration \
  tests.test_r2_smartisax_quick_controls_migration \
  tests.test_r2_smartisax_theme_heading_migration \
  tests.test_r2_smartisax_momentary_bridge_migration \
  tests.test_r2_smartisax_input_controller_migration \
  tests.test_r2_smartisax_agent_providers_migration -v \
  > .superpowers/sdd/screen-capture-task-2-ownership-red.log 2>&1; then
  echo "error: ownership/count suite unexpectedly passed before Kotlin owner" >&2
  exit 1
fi
grep -Eq "deleted Java owner still present|co-located Kotlin|9 != 10|6969 != 7308" \
  .superpowers/sdd/screen-capture-task-2-ownership-red.log
if grep -Eq "22 != 12|fiveArgumentSurfacePathExercises|ClassNotFoundException" \
  .superpowers/sdd/screen-capture-task-2-ownership-red.log; then
  echo "error: ownership RED leaked seam/count/setup failure" >&2
  exit 1
fi
```

The following final checker edits are specified here for completeness but are **deferred until Step 4, after the Kotlin append exists**: add `import subprocess`, define `EXPECTED_LINT_LINE = "977"` and `EXPECTED_LINT_COLUMN = "29"`, read `owner = PROVIDER_KOTLIN.read_text("utf-8")` in the structural method, and prove the approved Provider content is an exact prefix before inspecting the appended owner:

```python
normalized_owner = re.sub(r"\s+", " ", owner)
base_provider = subprocess.check_output(
    ["git", "show", "e92a5d4234b8053b8113f32411cadd6266b824b1:"
     "apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt"],
    cwd=ROOT,
)
provider_bytes = PROVIDER_KOTLIN.read_bytes()
self.assertEqual(29747, len(base_provider))
self.assertEqual(
    "0c08a0990080e42e77e4a904d1233d763479134e599cc7c2c06beb813a73193f",
    hashlib.sha256(base_provider).hexdigest(),
)
self.assertTrue(provider_bytes.startswith(base_provider))
self.assertEqual(
    1,
    provider_bytes[len(base_provider):].decode("utf-8").count(
        "private class SmartisaxScreenCapture private constructor()"
    ),
)
five = '"screenshot", android.graphics.Rect::class.java, Int::class.javaPrimitiveType, ' \
       'Int::class.javaPrimitiveType, Boolean::class.javaPrimitiveType, ' \
       'Int::class.javaPrimitiveType'
four = '"screenshot", android.graphics.Rect::class.java, Int::class.javaPrimitiveType, ' \
       'Int::class.javaPrimitiveType, Int::class.javaPrimitiveType'
self.assertEqual(1, normalized_owner.count(five))
self.assertEqual(1, normalized_owner.count(four))
self.assertLess(
    normalized_owner.index(five),
    normalized_owner.index("catch (_: NoSuchMethodException)"),
)
self.assertLess(
    normalized_owner.index("catch (_: NoSuchMethodException)"),
    normalized_owner.index(four),
)
```

In Step 4, replace the Task 1 owner-token loop with this final Kotlin-normalized loop:

```python
for token in (
    'Class.forName("android.graphics.GraphicBuffer")',
    '"wrapHardwareBuffer", graphicBufferClass, colorSpaceClass',
    '"createFromGraphicBuffer", graphicBufferClass',
    "surfacecontrol_screenshot_reflection_failed",
    "surfacecontrol_screenshot_runtime_failed",
    "surfacecontrol_screenshot_unsupported_bitmap_result",
    "surfacecontrol_screenshot_buffer_convert_failed class=",
    "Bitmap.Config.HARDWARE",
    "Bitmap.Config.ARGB_8888",
    "Bitmap.CompressFormat.PNG, 100",
    "Bitmap.CompressFormat.JPEG, AGENT_JPEG_QUALITY",
    "AGENT_MAX_IMAGE_WIDTH = 720",
    "AGENT_JPEG_QUALITY = 72",
    "VISUAL_SIGNATURE_COLUMNS = 12",
    "VISUAL_SIGNATURE_ROWS = 12",
    "MATERIAL_VISUAL_DISTANCE = 14.0",
    "MATERIAL_VISUAL_CELL_DELTA = 28",
    "MATERIAL_VISUAL_CHANGED_CELLS = 18",
    "fun captureForAgent(context: Context?): AgentObservation",
    "fun capturePng(context: Context?): ByteArray",
    "fun captureBitmap(context: Context?): android.graphics.Bitmap?",
    "fun displayJson(context: Context?): JSONObject",
    "fun realDisplaySize(context: Context?): android.graphics.Point",
    "fun displayRotation(context: Context?): Int",
    'context?.getSystemService(Context.WINDOW_SERVICE)',
):
    self.assertIn(token, normalized_owner)
self.assertEqual(2, owner.count('@android.annotation.SuppressLint("UseKtx")'))
self.assertNotIn('@android.annotation.SuppressLint("PrivateApi")', owner)
self.assertIn(
    '@android.annotation.SuppressLint("UseKtx") private fun captureForAgent(',
    owner,
)
self.assertIn(
    '@android.annotation.SuppressLint("UseKtx") private fun visualSignature(',
    owner,
)
```

In Step 4, replace the Java lint-lineage selection/assertions in the third Python test with:

```python
screen = []
for issue in issues:
    location = issue.find("location")
    if issue.attrib.get("id") == "PrivateApi" and location is not None \
            and location.attrib.get("file", "").endswith("SmartisaxAgentProvider.kt"):
        screen.append((issue, location))
self.assertEqual(1, len(screen))
issue, location = screen[0]
self.assertEqual((EXPECTED_LINT_LINE, EXPECTED_LINT_COLUMN),
                 (location.attrib["line"], location.attrib["column"]))
self.assertEqual(
    "Accessing internal APIs via reflection is not supported and may not work "
    "on all devices or in the future",
    issue.attrib["message"],
)
self.assertIn('Class.forName("android.graphics.GraphicBuffer")', issue.attrib["errorLine1"])
self.assertNotIn("SmartisaxScreenCapture.java", BASELINE.read_text("utf-8"))
self.assertNotIn("SmartisaxScreenCapture.kt", BASELINE.read_text("utf-8"))
```

In all eight existing modules replace every Java file-count expectation `10` with `9` regardless of `assertEqual` argument order, replace every Java physical-line expectation `7308` with `6969`, and keep every Kotlin file-count expectation at `24`. In their frozen maps remove only the `SmartisaxScreenCapture.java` entry; do not freeze the now-appended Provider file.

In `test_r2_smartisax_agent_providers_migration.py`, keep its Provider-specific structural assertions scoped to the frozen prefix so the appended Screen Capture companion cannot falsify the existing Provider contract:

```python
base_provider = subprocess.check_output(
    ["git", "show", "e92a5d4234b8053b8113f32411cadd6266b824b1:"
     "apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt"],
    cwd=ROOT,
).decode("utf-8")
self.assertEqual(29747, len(base_provider.encode("utf-8")))
self.assertTrue(source.startswith(base_provider))
providers = base_provider[
    base_provider.index("private class SmartisaxAgentProviders private constructor()") :
]
self.assertEqual(1, providers.count("companion object"))
```

Add `import subprocess` to that module. In `test_r2_smartisax_kotlin_migration_baseline.py`, change all three Java file-count expectations to `9`, require both standalone Screen Capture paths absent, require the co-located private declaration exactly once, and use the same `git show` bytes to prove the 29,747-byte Provider prefix byte-identical.

In `tools/r2-agent0-offline-tests.py`, replace the hard-coded Java read with exactly-one selection and require Kotlin:

```python
capture_path = exactly_one_source(SRC, "SmartisaxAgentProvider")
require(capture_path.suffix == ".kt", "Kotlin SmartisaxAgentProvider container")
capture = capture_path.read_text(encoding="utf-8")
require(
    capture.count("private class SmartisaxScreenCapture private constructor()") == 1,
    "exactly one co-located private SmartisaxScreenCapture owner",
)
require(not (SRC / "SmartisaxScreenCapture.java").exists(), "deleted Java ScreenCapture owner")
require(not (SRC / "SmartisaxScreenCapture.kt").exists(), "no standalone Kotlin ScreenCapture owner")
```

Update only the three existing capture token checks for Kotlin syntax:

```python
require("image/jpeg" in capture and "Base64.NO_WRAP" in capture, "JPEG base64 observation")
require('MessageDigest.getInstance("SHA-256")' in capture, "observation fingerprint")
require("visualSignature" in capture and "materiallyDifferent" in capture,
        "visual signature material-change detector")
```

- [ ] **Step 3: Add ten executable private-seam tests and prove behavior RED**

Add these imports to the existing compatibility file:

```java
import android.graphics.Rect;
import java.io.OutputStream;
import java.lang.reflect.Proxy;
```

Add these exactly ten `@Test` methods before the existing helper methods:

```java
    @Test
    public void fiveArgumentSurfacePathExercisesPngAndAgentPipeline() throws Exception {
        FiveAndFourSurfaceControl.reset();
        Bitmap bitmap = Bitmap.createBitmap(800, 400, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Color.rgb(20, 80, 140));
        FiveAndFourSurfaceControl.bitmap = bitmap;
        Context context = RuntimeEnvironment.getApplication();

        byte[] png = (byte[]) invokeHidden(
                "capturePng",
                new Class<?>[] {Context.class, Class.class},
                context,
                FiveAndFourSurfaceControl.class);
        assertTrue(png.length >= 8);
        assertEquals((byte) 0x89, png[0]);
        assertEquals(0x50, png[1]);

        SmartisaxScreenCapture.AgentObservation observation =
                (SmartisaxScreenCapture.AgentObservation) invokeHidden(
                        "captureForAgent",
                        new Class<?>[] {Context.class, Class.class},
                        context,
                        FiveAndFourSurfaceControl.class);
        assertEquals(800, observation.originalWidth);
        assertEquals(400, observation.originalHeight);
        assertEquals(720, observation.scaledWidth);
        assertEquals(360, observation.scaledHeight);
        assertTrue(observation.jpegDataUrl().startsWith("data:image/jpeg;base64,/9j/"));
        assertEquals(2, FiveAndFourSurfaceControl.fiveCalls);
        assertEquals(0, FiveAndFourSurfaceControl.fourCalls);
    }

    @Test
    public void missingFiveArgumentSurfaceMethodFallsBackToFour() throws Exception {
        FourOnlySurfaceControl.reset();
        Bitmap bitmap = Bitmap.createBitmap(3, 2, Bitmap.Config.ARGB_8888);
        FourOnlySurfaceControl.bitmap = bitmap;

        Bitmap captured = (Bitmap) invokeHidden(
                "captureBitmap",
                new Class<?>[] {Context.class, Class.class},
                RuntimeEnvironment.getApplication(),
                FourOnlySurfaceControl.class);
        assertSame(bitmap, captured);
        assertEquals(1, FourOnlySurfaceControl.fourCalls);
    }

    @Test
    public void fiveArgumentInvokeFailureNeverFallsBackToFour() throws Exception {
        FiveThrowsSurfaceControl.reset();
        IOException error = invokeHiddenIOException(
                "captureBitmap",
                new Class<?>[] {Context.class, Class.class},
                RuntimeEnvironment.getApplication(),
                FiveThrowsSurfaceControl.class);
        assertEquals("surfacecontrol_screenshot_reflection_failed", error.getMessage());
        assertTrue(error.getCause() instanceof InvocationTargetException);
        assertTrue(error.getCause().getCause() instanceof IllegalStateException);
        assertEquals("five_boom", error.getCause().getCause().getMessage());
        assertEquals(1, FiveThrowsSurfaceControl.fiveCalls);
        assertEquals(0, FiveThrowsSurfaceControl.fourCalls);
    }

    @Test
    public void preferredGraphicBufferWrapReturnsBitmap() throws Exception {
        PreferredBitmapOwner.reset();
        FakeHardwareBuffer.reset();
        Bitmap expected = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888);
        PreferredBitmapOwner.result = expected;

        Bitmap actual = (Bitmap) invokeConversion(
                new FakeSurfaceResult(), PreferredBitmapOwner.class);

        assertSame(expected, actual);
        assertEquals(1, PreferredBitmapOwner.preferredCalls);
        assertEquals(0, FakeHardwareBuffer.createCalls);
    }

    @Test
    public void missingGraphicBufferWrapUsesHardwareBufferFallback() throws Exception {
        FallbackBitmapOwner.reset();
        FakeHardwareBuffer.reset();
        Bitmap expected = Bitmap.createBitmap(3, 2, Bitmap.Config.ARGB_8888);
        FallbackBitmapOwner.result = expected;

        Bitmap actual = (Bitmap) invokeConversion(
                new FakeSurfaceResult(), FallbackBitmapOwner.class);

        assertSame(expected, actual);
        assertEquals(1, FakeHardwareBuffer.createCalls);
        assertEquals(1, FallbackBitmapOwner.fallbackCalls);
    }

    @Test
    public void nonBitmapGraphicBufferWrapIsUnsupported() throws Exception {
        PreferredBitmapOwner.reset();
        FakeHardwareBuffer.reset();
        PreferredBitmapOwner.result = new Object();

        IOException error = invokeConversionIOException(
                new FakeSurfaceResult(), PreferredBitmapOwner.class);

        assertEquals(
                "surfacecontrol_screenshot_unsupported_bitmap_result",
                error.getMessage());
        assertNull(error.getCause());
        assertEquals(1, PreferredBitmapOwner.preferredCalls);
        assertEquals(0, FakeHardwareBuffer.createCalls);
    }

    @Test
    public void pngCompressFalsePreservesExactError() throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888);
        Object encoder = bitmapEncoder(
                Bitmap.CompressFormat.PNG, 100, false, new byte[0]);

        IOException error = invokeEncodingIOException("encodePng", bitmap, encoder);

        assertEquals("bitmap_png_compress_failed", error.getMessage());
    }

    @Test
    public void pngBadMagicPreservesExactError() throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888);
        Object encoder = bitmapEncoder(
                Bitmap.CompressFormat.PNG, 100, true, new byte[] {1, 2, 3});

        IOException error = invokeEncodingIOException("encodePng", bitmap, encoder);

        assertEquals("surfacecontrol_screenshot_not_png size=3", error.getMessage());
    }

    @Test
    public void jpegCompressFalsePreservesExactError() throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888);
        Object encoder = bitmapEncoder(
                Bitmap.CompressFormat.JPEG, 72, false, new byte[0]);

        IOException error = invokeEncodingIOException("encodeJpeg", bitmap, encoder);

        assertEquals("bitmap_jpeg_compress_failed", error.getMessage());
    }

    @Test
    public void jpegBadMagicPreservesExactError() throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888);
        Object encoder = bitmapEncoder(
                Bitmap.CompressFormat.JPEG, 72, true, new byte[] {0, 1, 2, 3});

        IOException error = invokeEncodingIOException("encodeJpeg", bitmap, encoder);

        assertEquals("agent_screenshot_not_jpeg size=4", error.getMessage());
    }
```

In the same Step 3 edit, change the checker method-count assertion from 12 to 22 and extend its compatibility-name tuple with these exact ten names. This synchronization happens only after all ten methods above exist:

```python
self.assertEqual(22, len(re.findall(r"(?m)^    @Test$", test)))
for name in (
    "fiveArgumentSurfacePathExercisesPngAndAgentPipeline",
    "missingFiveArgumentSurfaceMethodFallsBackToFour",
    "fiveArgumentInvokeFailureNeverFallsBackToFour",
    "preferredGraphicBufferWrapReturnsBitmap",
    "missingGraphicBufferWrapUsesHardwareBufferFallback",
    "nonBitmapGraphicBufferWrapIsUnsupported",
    "pngCompressFalsePreservesExactError",
    "pngBadMagicPreservesExactError",
    "jpegCompressFalsePreservesExactError",
    "jpegBadMagicPreservesExactError",
):
    self.assertIn("public void " + name + "(", test)
```

Add these complete helpers and public fixtures before `MethodTarget`:

```java
    private static Object invokeConversion(Object result, Class<?> bitmapOwner)
            throws Exception {
        Class<?> resolverType = privateNestedType("ClassResolver");
        Class<?> invokerType = privateNestedType("MethodInvoker");
        return invokeHidden(
                "bitmapFromSurfaceResult",
                new Class<?>[] {Object.class, Class.class, resolverType, invokerType},
                result,
                bitmapOwner,
                classResolver(resolverType),
                methodInvoker(invokerType));
    }

    private static IOException invokeConversionIOException(Object result, Class<?> bitmapOwner)
            throws Exception {
        try {
            invokeConversion(result, bitmapOwner);
            fail("expected conversion IOException");
            return null;
        } catch (InvocationTargetException error) {
            assertTrue(error.getCause() instanceof IOException);
            return (IOException) error.getCause();
        }
    }

    private static IOException invokeEncodingIOException(
            String methodName, Bitmap bitmap, Object encoder) throws Exception {
        Class<?> encoderType = privateNestedType("BitmapEncoder");
        return invokeHiddenIOException(
                methodName,
                new Class<?>[] {Bitmap.class, encoderType},
                bitmap,
                encoder);
    }

    private static Class<?> privateNestedType(String simpleName) throws Exception {
        return Class.forName(OWNER.getName() + "$" + simpleName);
    }

    private static Object classResolver(Class<?> resolverType) {
        return Proxy.newProxyInstance(
                OWNER.getClassLoader(),
                new Class<?>[] {resolverType},
                (proxy, method, arguments) -> {
                    String name = (String) arguments[0];
                    if ("android.graphics.GraphicBuffer".equals(name)) {
                        return FakeGraphicBuffer.class;
                    }
                    if ("android.graphics.ColorSpace".equals(name)) {
                        return FakeColorSpace.class;
                    }
                    if ("android.hardware.HardwareBuffer".equals(name)) {
                        return FakeHardwareBuffer.class;
                    }
                    throw new ClassNotFoundException(name);
                });
    }

    private static Object methodInvoker(Class<?> invokerType) {
        return Proxy.newProxyInstance(
                OWNER.getClassLoader(),
                new Class<?>[] {invokerType},
                (proxy, method, arguments) -> {
                    Method target = (Method) arguments[0];
                    Object receiver = arguments[1];
                    Object[] targetArguments = (Object[]) arguments[2];
                    return target.invoke(receiver, targetArguments);
                });
    }

    private static Object bitmapEncoder(
            Bitmap.CompressFormat expectedFormat,
            int expectedQuality,
            boolean result,
            byte[] bytes) throws Exception {
        Class<?> encoderType = privateNestedType("BitmapEncoder");
        return Proxy.newProxyInstance(
                OWNER.getClassLoader(),
                new Class<?>[] {encoderType},
                (proxy, method, arguments) -> {
                    assertSame(expectedFormat, arguments[1]);
                    assertEquals(expectedQuality, ((Integer) arguments[2]).intValue());
                    ((OutputStream) arguments[3]).write(bytes);
                    return result;
                });
    }

    public static final class FiveAndFourSurfaceControl {
        static Bitmap bitmap;
        static int fiveCalls;
        static int fourCalls;

        static void reset() {
            bitmap = null;
            fiveCalls = 0;
            fourCalls = 0;
        }

        public static Bitmap screenshot(
                Rect crop, int width, int height, boolean identityTransform, int rotation) {
            fiveCalls++;
            return bitmap;
        }

        public static Bitmap screenshot(Rect crop, int width, int height, int rotation) {
            fourCalls++;
            return bitmap;
        }
    }

    public static final class FourOnlySurfaceControl {
        static Bitmap bitmap;
        static int fourCalls;

        static void reset() {
            bitmap = null;
            fourCalls = 0;
        }

        public static Bitmap screenshot(Rect crop, int width, int height, int rotation) {
            fourCalls++;
            return bitmap;
        }
    }

    public static final class FiveThrowsSurfaceControl {
        static int fiveCalls;
        static int fourCalls;

        static void reset() {
            fiveCalls = 0;
            fourCalls = 0;
        }

        public static Bitmap screenshot(
                Rect crop, int width, int height, boolean identityTransform, int rotation) {
            fiveCalls++;
            throw new IllegalStateException("five_boom");
        }

        public static Bitmap screenshot(Rect crop, int width, int height, int rotation) {
            fourCalls++;
            return null;
        }
    }

    public static final class FakeSurfaceResult {
        private final FakeGraphicBuffer graphicBuffer = new FakeGraphicBuffer();
        private final FakeColorSpace colorSpace = new FakeColorSpace();

        public FakeGraphicBuffer getGraphicBuffer() {
            return graphicBuffer;
        }

        public FakeColorSpace getColorSpace() {
            return colorSpace;
        }
    }

    public static final class FakeGraphicBuffer {
    }

    public static final class FakeColorSpace {
    }

    public static final class FakeHardwareBuffer {
        static int createCalls;

        static void reset() {
            createCalls = 0;
        }

        public static FakeHardwareBuffer createFromGraphicBuffer(FakeGraphicBuffer buffer) {
            createCalls++;
            return new FakeHardwareBuffer();
        }
    }

    public static final class PreferredBitmapOwner {
        static Object result;
        static int preferredCalls;

        static void reset() {
            result = null;
            preferredCalls = 0;
        }

        public static Object wrapHardwareBuffer(
                FakeGraphicBuffer graphicBuffer, FakeColorSpace colorSpace) {
            preferredCalls++;
            return result;
        }
    }

    public static final class FallbackBitmapOwner {
        static Object result;
        static int fallbackCalls;

        static void reset() {
            result = null;
            fallbackCalls = 0;
        }

        public static Object wrapHardwareBuffer(
                FakeHardwareBuffer hardwareBuffer, FakeColorSpace colorSpace) {
            fallbackCalls++;
            return result;
        }
    }
```

Run just the ten new methods against Java. Require all ten selected testcases to execute and fail specifically because the old Java owner has neither `$Companion` nor the private nested seam types; compilation/setup failure is not acceptable RED:

```bash
set -euo pipefail
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
if ./gradlew --offline --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.SmartisaxScreenCaptureCompatibilityTest.fiveArgumentSurfacePathExercisesPngAndAgentPipeline \
  --tests com.smartisax.browser.SmartisaxScreenCaptureCompatibilityTest.missingFiveArgumentSurfaceMethodFallsBackToFour \
  --tests com.smartisax.browser.SmartisaxScreenCaptureCompatibilityTest.fiveArgumentInvokeFailureNeverFallsBackToFour \
  --tests com.smartisax.browser.SmartisaxScreenCaptureCompatibilityTest.preferredGraphicBufferWrapReturnsBitmap \
  --tests com.smartisax.browser.SmartisaxScreenCaptureCompatibilityTest.missingGraphicBufferWrapUsesHardwareBufferFallback \
  --tests com.smartisax.browser.SmartisaxScreenCaptureCompatibilityTest.nonBitmapGraphicBufferWrapIsUnsupported \
  --tests com.smartisax.browser.SmartisaxScreenCaptureCompatibilityTest.pngCompressFalsePreservesExactError \
  --tests com.smartisax.browser.SmartisaxScreenCaptureCompatibilityTest.pngBadMagicPreservesExactError \
  --tests com.smartisax.browser.SmartisaxScreenCaptureCompatibilityTest.jpegCompressFalsePreservesExactError \
  --tests com.smartisax.browser.SmartisaxScreenCaptureCompatibilityTest.jpegBadMagicPreservesExactError \
  > .superpowers/sdd/screen-capture-task-2-seam-red.log 2>&1; then
  echo "error: private-seam tests unexpectedly passed before Kotlin owner" >&2
  exit 1
fi
python3 - <<'PY'
import pathlib
import xml.etree.ElementTree as ET

expected = {
    "fiveArgumentSurfacePathExercisesPngAndAgentPipeline",
    "missingFiveArgumentSurfaceMethodFallsBackToFour",
    "fiveArgumentInvokeFailureNeverFallsBackToFour",
    "preferredGraphicBufferWrapReturnsBitmap",
    "missingGraphicBufferWrapUsesHardwareBufferFallback",
    "nonBitmapGraphicBufferWrapIsUnsupported",
    "pngCompressFalsePreservesExactError",
    "pngBadMagicPreservesExactError",
    "jpegCompressFalsePreservesExactError",
    "jpegBadMagicPreservesExactError",
}
results = pathlib.Path(
    "apps/SmartisaxShell/build/test-results/testDebugUnitTest"
)
files = list(results.glob(
    "TEST-com.smartisax.browser.SmartisaxScreenCaptureCompatibilityTest.xml"
))
assert len(files) == 1, files
root = ET.parse(files[0]).getroot()
cases = root.findall("testcase")
assert {case.attrib["name"] for case in cases} == expected
assert int(root.attrib["tests"]) == 10
assert int(root.attrib["failures"]) == 10
assert int(root.attrib["errors"]) == 0
for case in cases:
    failure = case.find("failure")
    assert failure is not None, case.attrib
    evidence = failure.attrib.get("message", "") + (failure.text or "")
    assert "ClassNotFoundException" in evidence, (case.attrib["name"], evidence)
    assert (
        "SmartisaxScreenCapture$Companion" in evidence
        or "SmartisaxScreenCapture$ClassResolver" in evidence
        or "SmartisaxScreenCapture$BitmapEncoder" in evidence
    ), (case.attrib["name"], evidence)
PY
```

- [ ] **Step 4: Append the complete private owner in four mechanical passes, then delete Java**

Use `apply_patch` against `SmartisaxAgentProvider.kt`; do not rewrite or format its existing bytes. Apply the complete append below as four 2–5 minute contiguous passes: (1) private seam interfaces plus `AgentObservation`, (2) outer display and SurfaceControl dispatch, (3) GraphicBuffer conversion plus PNG/JPEG encoding, and (4) visual signature and closing braces. Only after all four passes are present, delete `SmartisaxScreenCapture.java`. Then apply the Provider structural/token/lint checker edits explicitly deferred from Step 2; Step 3's 22-count and exact ten-name assertions stay unchanged. Do not change either caller, add imports above the prefix, or create a standalone Kotlin file.

```kotlin
private class SmartisaxScreenCapture private constructor() {
    private fun interface ClassResolver {
        @Throws(ReflectiveOperationException::class)
        fun resolve(className: String): Class<*>
    }

    private fun interface MethodInvoker {
        @Throws(ReflectiveOperationException::class)
        fun invoke(
            method: java.lang.reflect.Method,
            receiver: Any?,
            arguments: Array<out Any?>,
        ): Any?
    }

    private fun interface BitmapEncoder {
        @Throws(IOException::class)
        fun compress(
            bitmap: android.graphics.Bitmap,
            format: android.graphics.Bitmap.CompressFormat,
            quality: Int,
            output: java.io.OutputStream,
        ): Boolean
    }

    class AgentObservation(
        @JvmField val originalWidth: Int,
        @JvmField val originalHeight: Int,
        @JvmField val scaledWidth: Int,
        @JvmField val scaledHeight: Int,
        @JvmField val rotation: Int,
        private val jpegBytes: ByteArray,
        visualSignature: ByteArray?,
    ) {
        private val visualSignature = visualSignature?.clone() ?: ByteArray(0)
        private val fingerprint = sha256(jpegBytes)

        fun jpegDataUrl(): String =
            "data:image/jpeg;base64," +
                android.util.Base64.encodeToString(jpegBytes, android.util.Base64.NO_WRAP)

        fun fingerprint(): String = fingerprint

        fun canCompareVisual(other: AgentObservation?): Boolean =
            other != null &&
                visualSignature.isNotEmpty() &&
                visualSignature.size == other.visualSignature.size

        fun visualDistance(other: AgentObservation?): Double {
            if (!canCompareVisual(other)) {
                return -1.0
            }
            var total = 0
            for (index in visualSignature.indices) {
                total += kotlin.math.abs(
                    (visualSignature[index].toInt() and 0xff) -
                        (other!!.visualSignature[index].toInt() and 0xff),
                )
            }
            return total / visualSignature.size.toDouble()
        }

        fun visualChangedCells(other: AgentObservation?): Int {
            if (!canCompareVisual(other)) {
                return 0
            }
            var changed = 0
            for (index in visualSignature.indices) {
                val delta = kotlin.math.abs(
                    (visualSignature[index].toInt() and 0xff) -
                        (other!!.visualSignature[index].toInt() and 0xff),
                )
                if (delta >= MATERIAL_VISUAL_CELL_DELTA) {
                    changed++
                }
            }
            return changed
        }

        fun visualCellCount(): Int = visualSignature.size

        fun materiallyDifferent(other: AgentObservation?): Boolean =
            canCompareVisual(other) &&
                (
                    visualDistance(other) >= MATERIAL_VISUAL_DISTANCE ||
                        visualChangedCells(other) >= MATERIAL_VISUAL_CHANGED_CELLS
                )

        @Throws(JSONException::class)
        fun summaryJson(): JSONObject {
            val json = JSONObject()
            json.put("originalWidth", originalWidth)
            json.put("originalHeight", originalHeight)
            json.put("scaledWidth", scaledWidth)
            json.put("scaledHeight", scaledHeight)
            json.put("rotation", rotation)
            json.put("mime", "image/jpeg")
            json.put("jpegBytes", jpegBytes.size)
            json.put(
                "visualSignature",
                "$VISUAL_SIGNATURE_COLUMNS" + "x" + VISUAL_SIGNATURE_ROWS,
            )
            if (fingerprint.isNotEmpty()) {
                json.put("fingerprint", shortFingerprint(fingerprint))
            }
            json.put("stored", false)
            return json
        }

        companion object {
            private val HEX = "0123456789abcdef".toCharArray()
            private const val MATERIAL_VISUAL_DISTANCE = 14.0
            private const val MATERIAL_VISUAL_CELL_DELTA = 28
            private const val MATERIAL_VISUAL_CHANGED_CELLS = 18

            private fun sha256(bytes: ByteArray): String {
                return try {
                    val digest =
                        java.security.MessageDigest.getInstance("SHA-256")
                            .digest(bytes)
                    val builder = StringBuilder(digest.size * 2)
                    for (value in digest) {
                        builder.append(HEX[(value.toInt() shr 4) and 0x0f])
                        builder.append(HEX[value.toInt() and 0x0f])
                    }
                    builder.toString()
                } catch (_: java.security.NoSuchAlgorithmException) {
                    ""
                }
            }

            private fun shortFingerprint(value: String): String =
                if (value.length <= 16) value else value.substring(0, 16)
        }
    }

    companion object {
        const val AGENT_MAX_IMAGE_WIDTH = 720
        const val AGENT_JPEG_QUALITY = 72
        private const val VISUAL_SIGNATURE_COLUMNS = 12
        private const val VISUAL_SIGNATURE_ROWS = 12

        @JvmStatic
        @Throws(IOException::class)
        fun captureForAgent(context: Context?): AgentObservation =
            captureForAgent(context, null)

        @Throws(IOException::class)
        @android.annotation.SuppressLint("UseKtx") private fun captureForAgent(
            context: Context?,
            surfaceControlClass: Class<*>?,
        ): AgentObservation {
            val raw = captureBitmap(context, surfaceControlClass)
                ?: throw IOException("surfacecontrol_screenshot_returned_null")
            val readable = readableBitmap(raw)
            val originalWidth = Math.max(1, readable!!.width)
            val originalHeight = Math.max(1, readable.height)
            var scaledWidth = originalWidth
            var scaledHeight = originalHeight
            var scaled = readable
            if (originalWidth > AGENT_MAX_IMAGE_WIDTH) {
                scaledWidth = AGENT_MAX_IMAGE_WIDTH
                scaledHeight = Math.max(
                    1,
                    Math.round(
                        originalHeight * (AGENT_MAX_IMAGE_WIDTH / originalWidth.toFloat()),
                    ),
                )
                scaled = android.graphics.Bitmap.createScaledBitmap(
                    readable,
                    scaledWidth,
                    scaledHeight,
                    true,
                )
            }
            val visualSignature = visualSignature(scaled)
            val bytes = encodeJpeg(scaled)
            return AgentObservation(
                originalWidth,
                originalHeight,
                scaledWidth,
                scaledHeight,
                displayRotation(context),
                bytes,
                visualSignature,
            )
        }

        @JvmStatic
        @Throws(IOException::class)
        fun capturePng(context: Context?): ByteArray = capturePng(context, null)

        @Throws(IOException::class)
        private fun capturePng(
            context: Context?,
            surfaceControlClass: Class<*>?,
        ): ByteArray {
            val bitmap = captureBitmap(context, surfaceControlClass)
                ?: throw IOException("surfacecontrol_screenshot_returned_null")
            val pngBitmap = readableBitmap(bitmap)
            return encodePng(pngBitmap!!)
        }

        @JvmStatic
        @Throws(IOException::class)
        fun captureBitmap(context: Context?): android.graphics.Bitmap? =
            captureBitmap(context, null)

        @Throws(IOException::class)
        private fun captureBitmap(
            context: Context?,
            surfaceControlClass: Class<*>?,
        ): android.graphics.Bitmap? {
            try {
                val size = realDisplaySize(context)
                val rotation = displayRotation(context)
                val surfaceControl =
                    surfaceControlClass ?: Class.forName("android.view.SurfaceControl")
                return try {
                    val screenshot = surfaceControl.getDeclaredMethod(
                        "screenshot",
                        android.graphics.Rect::class.java,
                        Int::class.javaPrimitiveType,
                        Int::class.javaPrimitiveType,
                        Boolean::class.javaPrimitiveType,
                        Int::class.javaPrimitiveType,
                    )
                    bitmapFromSurfaceResult(
                        screenshot.invoke(
                            null,
                            android.graphics.Rect(),
                            size.x,
                            size.y,
                            false,
                            rotation,
                        ),
                    )
                } catch (_: NoSuchMethodException) {
                    val screenshot = surfaceControl.getDeclaredMethod(
                        "screenshot",
                        android.graphics.Rect::class.java,
                        Int::class.javaPrimitiveType,
                        Int::class.javaPrimitiveType,
                        Int::class.javaPrimitiveType,
                    )
                    bitmapFromSurfaceResult(
                        screenshot.invoke(
                            null,
                            android.graphics.Rect(),
                            size.x,
                            size.y,
                            rotation,
                        ),
                    )
                }
            } catch (error: ReflectiveOperationException) {
                throw IOException("surfacecontrol_screenshot_reflection_failed", error)
            } catch (error: RuntimeException) {
                throw IOException("surfacecontrol_screenshot_runtime_failed", error)
            }
        }

        @JvmStatic
        @Throws(JSONException::class)
        fun displayJson(context: Context?): JSONObject {
            val size = realDisplaySize(context)
            val json = JSONObject()
            json.put("width", size.x)
            json.put("height", size.y)
            json.put("rotation", displayRotation(context))
            return json
        }

        @JvmStatic
        @Suppress("DEPRECATION")
        fun realDisplaySize(context: Context?): android.graphics.Point {
            val size = android.graphics.Point()
            try {
                val windowManager =
                    context?.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager?
                val display = windowManager?.defaultDisplay
                display?.getRealSize(size)
            } catch (_: RuntimeException) {
            }
            if (size.x <= 0 || size.y <= 0) {
                size.x = 1080
                size.y = 2340
            }
            return size
        }

        @JvmStatic
        @Suppress("DEPRECATION")
        fun displayRotation(context: Context?): Int {
            return try {
                val windowManager =
                    context?.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager?
                windowManager?.defaultDisplay?.rotation ?: 0
            } catch (_: RuntimeException) {
                0
            }
        }

        private fun readableBitmap(
            bitmap: android.graphics.Bitmap,
        ): android.graphics.Bitmap? {
            return if (bitmap.config == android.graphics.Bitmap.Config.HARDWARE) {
                bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
            } else {
                bitmap
            }
        }

        @Throws(IOException::class)
        private fun bitmapFromSurfaceResult(result: Any?): android.graphics.Bitmap? =
            bitmapFromSurfaceResult(
                result,
                android.graphics.Bitmap::class.java,
                ClassResolver { className ->
                    when (className) {
                        "android.graphics.GraphicBuffer" ->
                            Class.forName("android.graphics.GraphicBuffer")
                        "android.graphics.ColorSpace" ->
                            Class.forName("android.graphics.ColorSpace")
                        "android.hardware.HardwareBuffer" ->
                            Class.forName("android.hardware.HardwareBuffer")
                        else -> Class.forName(className)
                    }
                },
                MethodInvoker { method, receiver, arguments ->
                    method.invoke(receiver, *arguments)
                },
            )

        @Throws(IOException::class)
        private fun bitmapFromSurfaceResult(
            result: Any?,
            bitmapOwner: Class<*>,
            resolver: ClassResolver,
            invoker: MethodInvoker,
        ): android.graphics.Bitmap? {
            if (result == null) {
                return null
            }
            if (result is android.graphics.Bitmap) {
                return result
            }
            try {
                val resultClass = result.javaClass
                val getGraphicBuffer = resultClass.getDeclaredMethod("getGraphicBuffer")
                val getColorSpace = resultClass.getDeclaredMethod("getColorSpace")
                val graphicBuffer =
                    invoker.invoke(getGraphicBuffer, result, emptyArray<Any?>())
                val colorSpace =
                    invoker.invoke(getColorSpace, result, emptyArray<Any?>())
                if (graphicBuffer == null) {
                    return null
                }
                val graphicBufferClass = resolver.resolve("android.graphics.GraphicBuffer")
                val colorSpaceClass = resolver.resolve("android.graphics.ColorSpace")
                try {
                    val wrap = bitmapOwner.getDeclaredMethod(
                        "wrapHardwareBuffer",
                        graphicBufferClass,
                        colorSpaceClass,
                    )
                    val bitmap = invoker.invoke(
                        wrap,
                        null,
                        arrayOf(graphicBuffer, colorSpace),
                    )
                    if (bitmap is android.graphics.Bitmap) {
                        return bitmap
                    }
                } catch (_: NoSuchMethodException) {
                    val hardwareBufferClass =
                        resolver.resolve("android.hardware.HardwareBuffer")
                    val create = hardwareBufferClass.getDeclaredMethod(
                        "createFromGraphicBuffer",
                        graphicBufferClass,
                    )
                    val hardwareBuffer = invoker.invoke(
                        create,
                        null,
                        arrayOf(graphicBuffer),
                    )
                    val wrap = bitmapOwner.getDeclaredMethod(
                        "wrapHardwareBuffer",
                        hardwareBufferClass,
                        colorSpaceClass,
                    )
                    val bitmap = invoker.invoke(
                        wrap,
                        null,
                        arrayOf(hardwareBuffer, colorSpace),
                    )
                    if (bitmap is android.graphics.Bitmap) {
                        return bitmap
                    }
                }
                throw IOException("surfacecontrol_screenshot_unsupported_bitmap_result")
            } catch (error: ReflectiveOperationException) {
                throw IOException(
                    "surfacecontrol_screenshot_buffer_convert_failed class=" +
                        result.javaClass.name,
                    error,
                )
            }
        }

        @Throws(IOException::class)
        private fun encodePng(bitmap: android.graphics.Bitmap): ByteArray =
            encodePng(
                bitmap,
                BitmapEncoder { value, format, quality, output ->
                    value.compress(format, quality, output)
                },
            )

        @Throws(IOException::class)
        private fun encodePng(
            bitmap: android.graphics.Bitmap,
            encoder: BitmapEncoder,
        ): ByteArray {
            val output = java.io.ByteArrayOutputStream(1024 * 1024)
            if (!encoder.compress(
                    bitmap,
                    android.graphics.Bitmap.CompressFormat.PNG,
                    100,
                    output,
                )
            ) {
                throw IOException("bitmap_png_compress_failed")
            }
            val bytes = output.toByteArray()
            if (!isPng(bytes)) {
                throw IOException("surfacecontrol_screenshot_not_png size=${bytes.size}")
            }
            return bytes
        }

        @Throws(IOException::class)
        private fun encodeJpeg(bitmap: android.graphics.Bitmap): ByteArray =
            encodeJpeg(
                bitmap,
                BitmapEncoder { value, format, quality, output ->
                    value.compress(format, quality, output)
                },
            )

        @Throws(IOException::class)
        private fun encodeJpeg(
            bitmap: android.graphics.Bitmap,
            encoder: BitmapEncoder,
        ): ByteArray {
            val output = java.io.ByteArrayOutputStream(256 * 1024)
            if (!encoder.compress(
                    bitmap,
                    android.graphics.Bitmap.CompressFormat.JPEG,
                    AGENT_JPEG_QUALITY,
                    output,
                )
            ) {
                throw IOException("bitmap_jpeg_compress_failed")
            }
            val bytes = output.toByteArray()
            if (
                bytes.size < 4 ||
                bytes[0] != 0xff.toByte() ||
                bytes[1] != 0xd8.toByte()
            ) {
                throw IOException("agent_screenshot_not_jpeg size=${bytes.size}")
            }
            return bytes
        }

        private fun isPng(bytes: ByteArray): Boolean =
            bytes.size >= 8 &&
                bytes[0] == 0x89.toByte() &&
                bytes[1] == 0x50.toByte() &&
                bytes[2] == 0x4e.toByte() &&
                bytes[3] == 0x47.toByte() &&
                bytes[4] == 0x0d.toByte() &&
                bytes[5] == 0x0a.toByte() &&
                bytes[6] == 0x1a.toByte() &&
                bytes[7] == 0x0a.toByte()

        @android.annotation.SuppressLint("UseKtx") private fun visualSignature(bitmap: android.graphics.Bitmap): ByteArray {
            val signature = ByteArray(VISUAL_SIGNATURE_COLUMNS * VISUAL_SIGNATURE_ROWS)
            val width = Math.max(1, bitmap.width)
            val height = Math.max(1, bitmap.height)
            var index = 0
            for (row in 0 until VISUAL_SIGNATURE_ROWS) {
                val y = Math.min(
                    height - 1,
                    Math.max(
                        0,
                        Math.round(
                            ((row + 0.5f) / VISUAL_SIGNATURE_ROWS) * (height - 1),
                        ),
                    ),
                )
                for (column in 0 until VISUAL_SIGNATURE_COLUMNS) {
                    val x = Math.min(
                        width - 1,
                        Math.max(
                            0,
                            Math.round(
                                ((column + 0.5f) / VISUAL_SIGNATURE_COLUMNS) *
                                    (width - 1),
                            ),
                        ),
                    )
                    val pixel = bitmap.getPixel(x, y)
                    val red = (pixel shr 16) and 0xff
                    val green = (pixel shr 8) and 0xff
                    val blue = pixel and 0xff
                    signature[index++] =
                        ((red * 30 + green * 59 + blue * 11) / 100).toByte()
                }
            }
            return signature
        }
    }
}
```

The private seams are immutable function parameters/interfaces only: three `(Context, Class<?>)` overloads for SurfaceControl dispatch, one resolver/invoker conversion overload, and two encoder overloads. Kotlin source uses `Context?` for all six caller-visible entries and all three private capture overloads, while the two display helpers dereference with `context?.getSystemService(...)`; this preserves the six JVM descriptors and lets Java `null` reach the existing `1080x2340`/rotation `0` fallback rather than an eager Kotlin null-check. They hold no state and are absent from the six caller-visible descriptors. The public path still performs `Class.forName("android.view.SurfaceControl")`; the default resolver keeps the direct GraphicBuffer class literal so the one existing `PrivateApi` lineage remains visible to lint. The only suppressions are the two method-local `@android.annotation.SuppressLint("UseKtx")` annotations written on the same lines as private `captureForAgent` and `visualSignature`, preserving the mechanically reviewed call sites at final Provider lines 824 and 1169; never suppress `PrivateApi` or annotate the class/file/companion. Do not close the fallback `HardwareBuffer`, add a null-copy error, or alter any error boundary in this language-equivalence slice.

Before any GREEN claim, prove the append-only boundary mechanically:

```bash
set -euo pipefail
python3 - <<'PY'
import hashlib
import pathlib
import subprocess

path = pathlib.Path(
    "apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt"
)
base = subprocess.check_output([
    "git",
    "show",
    "e92a5d4234b8053b8113f32411cadd6266b824b1:"
    "apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt",
])
current = path.read_bytes()
assert len(base) == 29747, len(base)
assert hashlib.sha256(base).hexdigest() == (
    "0c08a0990080e42e77e4a904d1233d763479134e599cc7c2c06beb813a73193f"
)
assert current.startswith(base)
append = current[len(base):].decode("utf-8")
assert append.startswith("\nprivate class SmartisaxScreenCapture private constructor()")
assert append.count("private class SmartisaxScreenCapture private constructor()") == 1
assert append.count('@android.annotation.SuppressLint("UseKtx")') == 2
assert '@android.annotation.SuppressLint("PrivateApi")' not in append
assert '@SuppressLint("PrivateApi")' not in append
assert (
    '@android.annotation.SuppressLint("UseKtx") private fun captureForAgent('
    in append
)
assert (
    '@android.annotation.SuppressLint("UseKtx") private fun visualSignature('
    in append
)
lines = current.decode("utf-8").splitlines()
assert "android.graphics.Bitmap.createScaledBitmap(" in lines[823], lines[823]
assert "bitmap.getPixel(x, y)" in lines[1168], lines[1168]
PY
```

- [ ] **Step 5: Relocate the one lint record from fresh evidence and compare all 60 records**

First use `apply_patch` to remove exactly the existing ScreenCapture issue block from `apps/SmartisaxShell/lint-baseline.xml`; do not touch any other record:

```xml
    <issue
        id="PrivateApi"
        message="Accessing internal APIs via reflection is not supported and may not work on all devices or in the future"
        errorLine1="            Class&lt;?> graphicBufferClass = Class.forName(&quot;android.graphics.GraphicBuffer&quot;);"
        errorLine2="                                          ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~">
        <location
            file="src/com/smartisax/browser/SmartisaxScreenCapture.java"
            line="161"
            column="43"/>
    </issue>
```

Run lint without that one baseline record. `PrivateApi` is a warning, so lint is allowed to exit zero; the report, not process failure, is the discovery oracle:

```bash
set -euo pipefail
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
./gradlew --offline --no-daemon :apps:SmartisaxShell:lintDebug --rerun-tasks \
  2>&1 | tee .superpowers/sdd/screen-capture-task-2-lint-discovery.log
test -s apps/SmartisaxShell/build/reports/lint-results-debug.xml
python3 - <<'PY'
import pathlib
import re
import xml.etree.ElementTree as ET

report = pathlib.Path("apps/SmartisaxShell/build/reports/lint-results-debug.xml")
issues = ET.parse(report).getroot().findall("issue")
matches = []
appended = []
for issue in issues:
    location = issue.find("location")
    if location is None:
        continue
    if location.attrib.get("file", "").endswith("SmartisaxAgentProvider.kt") \
            and int(location.attrib.get("line", "0")) > 654:
        appended.append((issue, location))
        if issue.attrib.get("id") == "PrivateApi" \
                and "GraphicBuffer" in issue.attrib.get("errorLine1", ""):
            matches.append((issue, location))
assert len(matches) == 1, matches
assert appended == matches, [
    (item.attrib.get("id"), location.attrib)
    for item, location in appended
]
issue, location = matches[0]
assert (location.attrib["line"], location.attrib["column"]) == ("977", "29"), location.attrib
assert issue.attrib["errorLine1"] == (
    '                            Class.forName("android.graphics.GraphicBuffer")'
)
assert issue.attrib["errorLine2"] == (
    "                            ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~"
)
source = pathlib.Path(
    "apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt"
).read_text("utf-8").splitlines()
assert source[976].index('Class.forName("android.graphics.GraphicBuffer")') + 1 == 29
assert "android.graphics.Bitmap.createScaledBitmap(" in source[823], source[823]
assert "bitmap.getPixel(x, y)" in source[1168], source[1168]
log = pathlib.Path(
    ".superpowers/sdd/screen-capture-task-2-lint-discovery.log"
).read_text("utf-8")
assert not re.search(
    r"SmartisaxAgentProvider\.kt:(?:824|1169).*UseKtx"
    r"|UseKtx.*SmartisaxAgentProvider\.kt:(?:824|1169)",
    log,
), log
PY
```

Now use `apply_patch` to restore the same issue with fresh Kotlin error lines and location. Keep only `id` and `message` byte-identical:

```xml
    <issue
        id="PrivateApi"
        message="Accessing internal APIs via reflection is not supported and may not work on all devices or in the future"
        errorLine1="                            Class.forName(&quot;android.graphics.GraphicBuffer&quot;)"
        errorLine2="                            ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~">
        <location
            file="src/com/smartisax/browser/SmartisaxAgentProvider.kt"
            line="977"
            column="29"/>
    </issue>
```

Rerun lint, then prove the Task 1 and Task 2 baseline XML differ only in that one record's two error-line attributes and location:

```bash
set -euo pipefail
./gradlew --offline --no-daemon :apps:SmartisaxShell:lintDebug --rerun-tasks \
  2>&1 | tee .superpowers/sdd/screen-capture-task-2-lint.log
cp apps/SmartisaxShell/build/reports/lint-results-debug.xml \
  .superpowers/sdd/screen-capture-task-2-lint-report.xml
python3 - <<'PY'
import collections
import pathlib
import re
import xml.etree.ElementTree as ET

before_path = pathlib.Path(".superpowers/sdd/screen-capture-task-1-lint-baseline.xml")
after_path = pathlib.Path("apps/SmartisaxShell/lint-baseline.xml")
before_report_path = pathlib.Path(
    ".superpowers/sdd/screen-capture-task-1-lint-report.xml"
)
after_report_path = pathlib.Path(
    ".superpowers/sdd/screen-capture-task-2-lint-report.xml"
)

def records(path):
    result = []
    for issue in ET.parse(path).getroot().findall("issue"):
        children = tuple(
            (child.tag, tuple(sorted(child.attrib.items())), child.text or "")
            for child in issue
        )
        result.append((tuple(sorted(issue.attrib.items())), children))
    return result

before = records(before_path)
after = records(after_path)
assert len(before) == 60, len(before)
assert len(after) == 60, len(after)
before_counter = collections.Counter(before)
after_counter = collections.Counter(after)
removed = list((before_counter - after_counter).elements())
added = list((after_counter - before_counter).elements())
assert len(removed) == 1, removed
assert len(added) == 1, added
old_attributes = dict(removed[0][0])
new_attributes = dict(added[0][0])
assert old_attributes["id"] == new_attributes["id"] == "PrivateApi"
assert old_attributes["message"] == new_attributes["message"]
assert old_attributes["errorLine1"] == (
    '            Class<?> graphicBufferClass = '
    'Class.forName("android.graphics.GraphicBuffer");'
)
assert old_attributes["errorLine2"] == (
    "                                          ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~"
)
assert new_attributes["errorLine1"] == (
    '                            Class.forName("android.graphics.GraphicBuffer")'
)
assert new_attributes["errorLine2"] == (
    "                            ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~"
)
for key in ("errorLine1", "errorLine2"):
    old_attributes[key] = new_attributes[key]
assert old_attributes == new_attributes
assert len(removed[0][1]) == len(added[0][1]) == 1
old_tag, old_items, old_text = removed[0][1][0]
new_tag, new_items, new_text = added[0][1][0]
assert (old_tag, old_text, new_tag, new_text) == ("location", "", "location", "")
old = dict(old_items)
new = dict(new_items)
assert old["file"].endswith("SmartisaxScreenCapture.java")
assert (old["line"], old["column"]) == ("161", "43")
assert new["file"].endswith("SmartisaxAgentProvider.kt")
assert (new["line"], new["column"]) == ("977", "29")
old.update(file=new["file"], line=new["line"], column=new["column"])
assert old == new

# The restored 60-record baseline must leave the fresh Task 2 report with no
# appended ScreenCapture finding, and no unapproved report delta from Task 1.
before_report = records(before_report_path)
after_report = records(after_report_path)
assert collections.Counter(after_report) == collections.Counter(before_report), (
    list((collections.Counter(before_report) -
          collections.Counter(after_report)).elements()),
    list((collections.Counter(after_report) -
          collections.Counter(before_report)).elements()),
)
for attributes, children in after_report:
    issue_id = dict(attributes).get("id")
    for tag, items, _ in children:
        location = dict(items)
        if tag == "location" \
                and location.get("file", "").endswith("SmartisaxAgentProvider.kt") \
                and int(location.get("line", "0")) > 654:
            raise AssertionError((issue_id, location))
lint_text = pathlib.Path(
    ".superpowers/sdd/screen-capture-task-2-lint.log"
).read_text("utf-8")
assert not re.search(
    r"SmartisaxAgentProvider\.kt:(?:824|1169).*UseKtx"
    r"|UseKtx.*SmartisaxAgentProvider\.kt:(?:824|1169)",
    lint_text,
), lint_text
PY
```

- [ ] **Step 6: Run focused GREEN and machine-check the complete Java ABI/caller linkage**

```bash
set -euo pipefail
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
bash -euo pipefail -c '{
  python3 -m unittest \
    tests.test_r2_smartisax_screen_capture_migration \
    tests.test_r2_smartisax_kotlin_migration_baseline \
    tests.test_r2_smartisax_platform_controls_migration \
    tests.test_r2_smartisax_wireless_adb_migration \
    tests.test_r2_smartisax_quick_controls_migration \
    tests.test_r2_smartisax_theme_heading_migration \
    tests.test_r2_smartisax_momentary_bridge_migration \
    tests.test_r2_smartisax_input_controller_migration \
    tests.test_r2_smartisax_agent_providers_migration -v &&
  ./gradlew --offline --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
    --tests com.smartisax.browser.SmartisaxScreenCaptureCompatibilityTest
} 2>&1 | tee .superpowers/sdd/screen-capture-task-2-green.log'
smartisax_classes="apps/SmartisaxShell/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes:apps/SmartisaxShell/build/tmp/kotlin-classes/debug"
/opt/homebrew/opt/openjdk@21/bin/javap -classpath "$smartisax_classes" -p -s -v \
  com.smartisax.browser.SmartisaxScreenCapture \
  'com.smartisax.browser.SmartisaxScreenCapture$AgentObservation' \
  2>&1 | tee .superpowers/sdd/screen-capture-task-2-javap.log
/opt/homebrew/opt/openjdk@21/bin/javap -classpath "$smartisax_classes" -p -c \
  com.smartisax.browser.SmartisaxAgentRuntime \
  'com.smartisax.browser.DevicePortalService$PortalServer' \
  2>&1 | tee .superpowers/sdd/screen-capture-task-2-callers-javap.log
python3 - <<'PY'
import pathlib
import re

text = pathlib.Path(".superpowers/sdd/screen-capture-task-2-javap.log").read_text()
parts = re.split(r"(?=^Classfile )", text, flags=re.M)

def block(suffix):
    matches = [
        part for part in parts
        if re.search(r"^Classfile .*" + re.escape(suffix) + r"$", part, re.M)
    ]
    assert len(matches) == 1, (suffix, len(matches))
    return matches[0]

outer = block("/SmartisaxScreenCapture.class")
nested = block("/SmartisaxScreenCapture$AgentObservation.class")
assert re.search(r"^final class com\.smartisax\.browser\.SmartisaxScreenCapture$", outer, re.M)
assert not re.search(r"^public .*class com\.smartisax\.browser\.SmartisaxScreenCapture$", outer, re.M)
assert re.search(
    r"(?ms)^  private com\.smartisax\.browser\.SmartisaxScreenCapture\(\);"
    r"\n    descriptor: \(\)V\n    flags: .*ACC_PRIVATE",
    outer,
)
assert len(re.findall(r"^  .*SmartisaxScreenCapture\(.*\);$", outer, re.M)) == 1

outer_methods = {
    "captureForAgent": r"\(Landroid/content/Context;\)Lcom/smartisax/browser/SmartisaxScreenCapture\$AgentObservation;",
    "capturePng": r"\(Landroid/content/Context;\)\[B",
    "captureBitmap": r"\(Landroid/content/Context;\)Landroid/graphics/Bitmap;",
    "displayJson": r"\(Landroid/content/Context;\)Lorg/json/JSONObject;",
    "realDisplaySize": r"\(Landroid/content/Context;\)Landroid/graphics/Point;",
    "displayRotation": r"\(Landroid/content/Context;\)I",
}
for name, descriptor in outer_methods.items():
    pattern = (
        r"(?ms)^  public static final .* " + name +
        r"\(.*?\)(?: throws [^;]+)?;"
        r"\n    descriptor: " + descriptor +
        r"\n    flags: .*ACC_PUBLIC.*ACC_STATIC.*ACC_FINAL"
    )
    assert len(re.findall(pattern, outer)) == 1, name
assert not re.search(r"^  .* INSTANCE;$", outer, re.M)

constructor = (
    r"(?ms)^  public com\.smartisax\.browser\.SmartisaxScreenCapture\$AgentObservation"
    r"\(int, int, int, int, int, byte\[\], byte\[\]\);"
    r"\n    descriptor: \(IIIII\[B\[B\)V"
)
assert re.search(constructor, nested)
for field in ("originalWidth", "originalHeight", "scaledWidth", "scaledHeight", "rotation"):
    assert re.search(
        r"(?ms)^  public final int " + field + r";\n    descriptor: I"
        r"\n    flags: .*ACC_PUBLIC.*ACC_FINAL",
        nested,
    ), field
for name, descriptor in {
    "jpegDataUrl": r"\(\)Ljava/lang/String;",
    "fingerprint": r"\(\)Ljava/lang/String;",
    "canCompareVisual": r"\(Lcom/smartisax/browser/SmartisaxScreenCapture\$AgentObservation;\)Z",
    "visualDistance": r"\(Lcom/smartisax/browser/SmartisaxScreenCapture\$AgentObservation;\)D",
    "visualChangedCells": r"\(Lcom/smartisax/browser/SmartisaxScreenCapture\$AgentObservation;\)I",
    "visualCellCount": r"\(\)I",
    "materiallyDifferent": r"\(Lcom/smartisax/browser/SmartisaxScreenCapture\$AgentObservation;\)Z",
    "summaryJson": r"\(\)Lorg/json/JSONObject;",
}.items():
    assert re.search(
        r"(?ms)^  public final .* " + name +
        r"\(.*?\)(?: throws [^;]+)?;"
        r"\n    descriptor: " + descriptor,
        nested,
    ), name
for getter in (
    "getOriginalWidth", "getOriginalHeight", "getScaledWidth",
    "getScaledHeight", "getRotation",
):
    assert getter not in nested

callers = pathlib.Path(
    ".superpowers/sdd/screen-capture-task-2-callers-javap.log"
).read_text()
for method, descriptor in outer_methods.items():
    if method == "captureForAgent":
        assert re.search(
            r"invokestatic .*// Method com/smartisax/browser/SmartisaxScreenCapture\."
            + method + ":" + descriptor,
            callers,
        ), method
    elif method in {"capturePng", "captureBitmap", "displayJson", "realDisplaySize", "displayRotation"}:
        assert re.search(
            r"invokestatic .*// Method com/smartisax/browser/SmartisaxScreenCapture\."
            + method + ":" + descriptor,
            callers,
        ), method
assert "SmartisaxScreenCapture$Companion." not in callers
assert "SmartisaxScreenCapture.INSTANCE" not in callers
PY
```

Expected: focused Python 33/33, compatibility 22/22, exact outer/nested ABI, and all six caller-visible methods linked by unchanged Java `invokestatic`. Private dispatch/conversion/encoding seams may appear only in `javap -p`; they are not caller-visible production API.

- [ ] **Step 7: Run the Task 2 full gate**

```bash
set -euo pipefail
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
bash -euo pipefail -c '{
  python3 -m unittest discover -s tests -p "test_r2_smartisax_*.py" -v &&
  ./gradlew --offline --no-daemon :apps:SmartisaxShell:testDebugUnitTest --rerun-tasks &&
  ./gradlew --offline --no-daemon :apps:SmartisaxShell:lintDebug --rerun-tasks &&
  python3 tools/r2-agent0-offline-tests.py &&
  test "$(find apps/SmartisaxShell/src -name "*.java" | wc -l | tr -d " ")" = 9 &&
  test "$(find apps/SmartisaxShell/src -name "*.java" -print0 | xargs -0 wc -l | tail -n 1 | awk "{print \$1}")" = 6969 &&
  test "$(find apps/SmartisaxShell/src -name "*.kt" | wc -l | tr -d " ")" = 24 &&
  test ! -e apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxScreenCapture.java &&
  test ! -e apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxScreenCapture.kt &&
  test -f apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt &&
  git diff --check
} 2>&1 | tee .superpowers/sdd/screen-capture-task-2-gate.log'
python3 - <<'PY'
import hashlib
import pathlib
import subprocess
import xml.etree.ElementTree as ET

provider = pathlib.Path(
    "apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt"
)
base = subprocess.check_output([
    "git",
    "show",
    "e92a5d4234b8053b8113f32411cadd6266b824b1:"
    "apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt",
])
current = provider.read_bytes()
assert len(base) == 29747
assert hashlib.sha256(base).hexdigest() == (
    "0c08a0990080e42e77e4a904d1233d763479134e599cc7c2c06beb813a73193f"
)
assert current.startswith(base)
assert current[len(base):].decode("utf-8").count(
    "private class SmartisaxScreenCapture private constructor()"
) == 1
files = sorted(pathlib.Path(
    "apps/SmartisaxShell/build/test-results/testDebugUnitTest"
).glob("TEST-*.xml"))
assert len(files) == 29, len(files)
roots = [ET.parse(path).getroot() for path in files]
assert sum(int(root.attrib["tests"]) for root in roots) == 177
assert sum(int(root.attrib["failures"]) + int(root.attrib["errors"]) for root in roots) == 0
assert len(ET.parse("apps/SmartisaxShell/lint-baseline.xml").getroot().findall("issue")) == 60
PY
while read -r smartisax_source_path smartisax_expected_sha; do
  test "$(shasum -a 256 "$smartisax_source_path" | awk '{print $1}')" = "$smartisax_expected_sha"
done <<'HASHES'
apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxProjectionCapture.java cd9111d2cbbe92504925dbd195bfa1eb39a866d1b42bb1311d11b6fc8f40417e
apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentRuntime.java 9cb61ab450ddf463d856d376f85cd51712066ab98a459a185a67d205d48e208f
apps/SmartisaxShell/src/com/smartisax/browser/DevicePortalService.java 7fd2bcc982e408759d97119b079521e2986d6fef32bbf81e66356d8dfaa863a3
apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxWebRtcRuntime.java 0d5e03251d8f8d5af4971845ffcf75af9836ff33aaa027c908c11528df9b6daf
apps/SmartisaxShell/AndroidManifest.xml 652b6b7493038815829a2f18f7402b3f168cd3ef98f9b9603f194ceb8d90a22a
apps/SmartisaxShell/build.gradle.kts b3e4c2edd38ad923b3237fe13842a2fdd60b8f6165fd0f5e03712d36e8a28327
HASHES
smartisax_available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$smartisax_available_kib" -ge 52428800
```

- [ ] **Step 8: Commit, report, package and obtain independent Task 2 approval**

```bash
set -euo pipefail
git add \
  apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt \
  apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxScreenCapture.java \
  apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxScreenCaptureCompatibilityTest.java \
  apps/SmartisaxShell/lint-baseline.xml \
  tests/test_r2_smartisax_screen_capture_migration.py \
  tests/test_r2_smartisax_kotlin_migration_baseline.py \
  tests/test_r2_smartisax_platform_controls_migration.py \
  tests/test_r2_smartisax_wireless_adb_migration.py \
  tests/test_r2_smartisax_quick_controls_migration.py \
  tests/test_r2_smartisax_theme_heading_migration.py \
  tests/test_r2_smartisax_momentary_bridge_migration.py \
  tests/test_r2_smartisax_input_controller_migration.py \
  tests/test_r2_smartisax_agent_providers_migration.py \
  tools/r2-agent0-offline-tests.py
git commit -m "refactor(shell): migrate screen capture to Kotlin"
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/review-package \
  "$(sed -n '1p' .superpowers/sdd/screen-capture-task-2-base.txt)" HEAD \
  .superpowers/sdd/screen-capture-task-2-review.diff
```

Write `.superpowers/sdd/screen-capture-task-2-report.md` with both genuine RED causes, focused/full GREEN, exact 33/33, 22/22, 43/43 and 177/177 totals, 29 suites, ABI/caller bytecode, lint 60 one-record migration proof, offline checker, 9/6969/24, six frozen hashes plus the exact Provider prefix gate, disk/diff gates, the remaining physical-R2 limitation and no-device/no-public-network statement. Dispatch a fresh read-only `gpt-5.6-sol` reviewer with the Task 2 brief, report and review package and require separate specification-compliance and code-quality verdicts. If either verdict requires changes, send the complete Critical/Important list to the Task 2 implementer, require non-amended repair commits plus covering and full-test evidence in the appended report, regenerate the package and repeat review until both verdicts are approved. Append the final approved range and both verdicts to the ignored ledger only after review is clean.

## Slice Completion Gate and Full-Slice Review

After Task 2 dual approval, run this complete release-level gate from the committed clean tree:

```bash
set -euo pipefail
{
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
export AAPT2="$PWD/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/aapt2"
test "$PWD" = "${HOME}/Documents/Smartisax/.worktrees/smartisax-kotlin-platform-controls"
test "$(git branch --show-current)" = "codex/kotlin-platform-controls"
test -z "$(git status --porcelain)"
smartisax_available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$smartisax_available_kib" -ge 52428800

python3 -m unittest discover -s tests -p 'test_r2_smartisax_*.py' -v
./gradlew --offline --no-daemon :apps:SmartisaxShell:testDebugUnitTest --rerun-tasks
python3 - <<'PY'
import pathlib
import xml.etree.ElementTree as ET

files = sorted(pathlib.Path(
    "apps/SmartisaxShell/build/test-results/testDebugUnitTest"
).glob("TEST-*.xml"))
assert len(files) == 29, len(files)
roots = [ET.parse(path).getroot() for path in files]
assert sum(int(root.attrib["tests"]) for root in roots) == 177
assert sum(int(root.attrib["failures"]) + int(root.attrib["errors"]) for root in roots) == 0
PY

smartisax_classes="apps/SmartisaxShell/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes:apps/SmartisaxShell/build/tmp/kotlin-classes/debug"
/opt/homebrew/opt/openjdk@21/bin/javap -classpath "$smartisax_classes" -p -s -v \
  com.smartisax.browser.SmartisaxScreenCapture \
  'com.smartisax.browser.SmartisaxScreenCapture$AgentObservation' \
  2>&1 | tee .superpowers/sdd/screen-capture-full-slice-javap.log
/opt/homebrew/opt/openjdk@21/bin/javap -classpath "$smartisax_classes" -p -c \
  com.smartisax.browser.SmartisaxAgentRuntime \
  'com.smartisax.browser.DevicePortalService$PortalServer' \
  2>&1 | tee .superpowers/sdd/screen-capture-full-slice-callers-javap.log
python3 - <<'PY'
import pathlib
import re

abi = pathlib.Path(".superpowers/sdd/screen-capture-full-slice-javap.log").read_text()
callers = pathlib.Path(
    ".superpowers/sdd/screen-capture-full-slice-callers-javap.log"
).read_text()
assert re.search(r"^final class com\.smartisax\.browser\.SmartisaxScreenCapture$", abi, re.M)
assert not re.search(r"^public .*class com\.smartisax\.browser\.SmartisaxScreenCapture$", abi, re.M)
assert re.search(
    r"(?ms)private com\.smartisax\.browser\.SmartisaxScreenCapture\(\);"
    r"\n    descriptor: \(\)V\n    flags: .*ACC_PRIVATE",
    abi,
)
descriptors = {
    "captureForAgent": r"\(Landroid/content/Context;\)Lcom/smartisax/browser/SmartisaxScreenCapture\$AgentObservation;",
    "capturePng": r"\(Landroid/content/Context;\)\[B",
    "captureBitmap": r"\(Landroid/content/Context;\)Landroid/graphics/Bitmap;",
    "displayJson": r"\(Landroid/content/Context;\)Lorg/json/JSONObject;",
    "realDisplaySize": r"\(Landroid/content/Context;\)Landroid/graphics/Point;",
    "displayRotation": r"\(Landroid/content/Context;\)I",
}
for name, descriptor in descriptors.items():
    assert re.search(
        r"(?ms)public static final .* " + name +
        r"\(.*?\)(?: throws [^;]+)?;"
        r"\n    descriptor: " + descriptor +
        r"\n    flags: .*ACC_PUBLIC.*ACC_STATIC.*ACC_FINAL",
        abi,
    ), name
    assert re.search(
        r"invokestatic .*// Method com/smartisax/browser/SmartisaxScreenCapture\."
        + name + ":" + descriptor,
        callers,
    ), name
assert re.search(
    r"(?ms)SmartisaxScreenCapture\$AgentObservation"
    r"\(int, int, int, int, int, byte\[\], byte\[\]\);"
    r"\n    descriptor: \(IIIII\[B\[B\)V",
    abi,
)
for field in ("originalWidth", "originalHeight", "scaledWidth", "scaledHeight", "rotation"):
    assert re.search(
        r"(?ms)public final int " + field + r";\n    descriptor: I"
        r"\n    flags: .*ACC_PUBLIC.*ACC_FINAL",
        abi,
    ), field
assert "SmartisaxScreenCapture$Companion." not in callers
assert "SmartisaxScreenCapture.INSTANCE" not in callers
PY

./gradlew --offline --no-daemon :apps:SmartisaxShell:lintDebug --rerun-tasks
python3 - <<'PY'
import xml.etree.ElementTree as ET

issues = ET.parse("apps/SmartisaxShell/lint-baseline.xml").getroot().findall("issue")
assert len(issues) == 60, len(issues)
matches = []
for issue in issues:
    location = issue.find("location")
    if issue.attrib.get("id") == "PrivateApi" and location is not None \
            and location.attrib.get("file", "").endswith("SmartisaxAgentProvider.kt"):
        matches.append((issue, location))
assert len(matches) == 1, matches
assert (matches[0][1].attrib["line"], matches[0][1].attrib["column"]) == ("977", "29")
assert matches[0][0].attrib["errorLine1"] == (
    '                            Class.forName("android.graphics.GraphicBuffer")'
)
PY

tools/r2-build-smartisax-shell.sh
python3 tools/r2-agent0-offline-tests.py
python3 tools/r2-verify-smartisax-apk.py \
  hard-rom/build/apk/SmartisaxShell.apk --aapt2 "$AAPT2"
python3 tools/r2-compare-smartisax-manifests.py \
  hard-rom/build/apk/SmartisaxShell-legacy.apk \
  hard-rom/build/apk/SmartisaxShell.apk \
  --aapt2 "$AAPT2"
test "$(unzip -Z1 hard-rom/build/apk/SmartisaxShell.apk \
  | awk -F/ '$1 == "lib" && $3 == "libjingle_peerconnection_so.so" { print $2 }' \
  | sort -u | paste -sd, -)" = "arm64-v8a,armeabi-v7a,x86,x86_64"
smartisax_manifest_apk_sha="$(awk -F= '$1 == "sha256.apk" { print $2 }' \
  hard-rom/build/apk/SmartisaxShell.SHA256SUMS.txt)"
smartisax_actual_apk_sha="$(shasum -a 256 hard-rom/build/apk/SmartisaxShell.apk \
  | awk '{print $1}')"
test -n "$smartisax_manifest_apk_sha"
test "$smartisax_manifest_apk_sha" = "$smartisax_actual_apk_sha"
shasum -a 256 hard-rom/build/apk/SmartisaxShell.SHA256SUMS.txt

test "$(find apps/SmartisaxShell/src -name '*.java' | wc -l | tr -d ' ')" = 9
test "$(find apps/SmartisaxShell/src -name '*.java' -print0 | xargs -0 wc -l \
  | tail -n 1 | awk '{print $1}')" = 6969
test "$(find apps/SmartisaxShell/src -name '*.kt' | wc -l | tr -d ' ')" = 24
test ! -e apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxScreenCapture.java
test ! -e apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxScreenCapture.kt
test -f apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt
python3 - <<'PY'
import hashlib
import pathlib
import subprocess

provider = pathlib.Path(
    "apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt"
)
base = subprocess.check_output([
    "git",
    "show",
    "e92a5d4234b8053b8113f32411cadd6266b824b1:"
    "apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt",
])
current = provider.read_bytes()
assert len(base) == 29747
assert hashlib.sha256(base).hexdigest() == (
    "0c08a0990080e42e77e4a904d1233d763479134e599cc7c2c06beb813a73193f"
)
assert current.startswith(base)
assert current[len(base):].decode("utf-8").count(
    "private class SmartisaxScreenCapture private constructor()"
) == 1
PY
while read -r smartisax_source_path smartisax_expected_sha; do
  test "$(shasum -a 256 "$smartisax_source_path" | awk '{print $1}')" = "$smartisax_expected_sha"
done <<'HASHES'
apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxProjectionCapture.java cd9111d2cbbe92504925dbd195bfa1eb39a866d1b42bb1311d11b6fc8f40417e
apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentRuntime.java 9cb61ab450ddf463d856d376f85cd51712066ab98a459a185a67d205d48e208f
apps/SmartisaxShell/src/com/smartisax/browser/DevicePortalService.java 7fd2bcc982e408759d97119b079521e2986d6fef32bbf81e66356d8dfaa863a3
apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxWebRtcRuntime.java 0d5e03251d8f8d5af4971845ffcf75af9836ff33aaa027c908c11528df9b6daf
apps/SmartisaxShell/AndroidManifest.xml 652b6b7493038815829a2f18f7402b3f168cd3ef98f9b9603f194ceb8d90a22a
apps/SmartisaxShell/build.gradle.kts b3e4c2edd38ad923b3237fe13842a2fdd60b8f6165fd0f5e03712d36e8a28327
HASHES

git diff --check e92a5d4234b8053b8113f32411cadd6266b824b1..HEAD
test -z "$(git status --porcelain)"
smartisax_available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$smartisax_available_kib" -ge 52428800
df -Pk ${HOME}/Documents/Smartisax
} 2>&1 | tee .superpowers/sdd/screen-capture-full-slice.log
test -s .superpowers/sdd/screen-capture-full-slice.log
```

Write `.superpowers/sdd/screen-capture-full-slice-verification.md` with the exact commands and evidence: 43/43 Python, 177/177 JVM in 29 suites, outer/nested/caller ABI, lint 60 with the one approved error-line/location migration, signed offline APK, `PASS_AGENT0_OFFLINE_TESTS`, APK verifier, semantic manifest equality, four exact ABIs, APK/checksum-manifest equality, 9/6969/24, six frozen hashes plus exact Provider prefix, clean tree, disk gate and no device/public-network command.

Generate the full review package and obtain fresh whole-slice dual approval:

```bash
set -euo pipefail
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/review-package \
  e92a5d4234b8053b8113f32411cadd6266b824b1 HEAD \
  .superpowers/sdd/screen-capture-full-slice-review.diff
```

Dispatch one fresh final reviewer with the plan, full verification report and package. Require separate specification and code-quality verdicts with zero unresolved Critical/Important findings. If findings exist, dispatch one fixer with the entire list, require non-amended commits and covering/full release evidence, regenerate the package and re-review. Record final approval in the ignored ledger.

This slice ends at offline/release evidence. Do not use `finishing-a-development-branch`, migrate Projection/Agent Runtime/Portal/WebRTC, or run the R2. Real SurfaceControl/GraphicBuffer/HARDWARE correctness, sustained Portal/WebRTC bitmap frames and resource behavior remain a later separately authorized physical-device gate.
