# Smartisax Kotlin Agent Config Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Characterize the Java-visible Agent configuration and SharedPreferences contract, then migrate `SmartisaxAgentConfig` to Kotlin without changing persistence, provider selection, secret handling, redaction, URL, JSON, or same-package Java behavior.

**Architecture:** Replace the package-private Java value/configuration class with one file-private top-level Kotlin class in its own `SmartisaxAgentConfig.kt`, matching the approved design tree. File-private Kotlin keeps the JVM class non-public while `@JvmField`, `@JvmStatic`, `const val`, explicit legacy trim, nullable secret fields and `@Throws` preserve the existing Java callers and runtime behavior. Do not edit the Agent runtime, provider implementations, Shell bridge, protocols, UI, Android services or device-control paths.

**Tech Stack:** Gradle 8.13, AGP 8.13.2, Kotlin 2.3.21, JDK 21, compileSdk 35, minSdk/targetSdk 30, Robolectric 4.16.1, AndroidX Test Core, JUnit 4, Android `SharedPreferences`, `org.json`, Python unittest.

## Global Constraints

- Work only in `${HOME}/Documents/Smartisax/.worktrees/smartisax-kotlin-platform-controls` on `codex/kotlin-platform-controls`.
- Tested starting commit is `d483af7186a0d8128d9a2d1bdd5ed344877e1405`; `main` and `origin/main` must remain untouched.
- Approved design: `docs/superpowers/specs/2026-07-21-smartisax-kotlin-native-dock-design.md`.
- Preceding reviewed slice: `docs/superpowers/plans/2026-07-22-smartisax-kotlin-agent-action.md`.
- Keep package `com.smartisax.browser`, versionName `0.7.19`, versionCode `70`, minSdk/targetSdk `30`, manifest, signing identity, WebRTC AAR, four packaged ABIs and generated shell assets unchanged.
- Preserve JVM class name `com.smartisax.browser.SmartisaxAgentConfig`, non-public/final boundary, private seven-String constructor, seven Java field names, provider/default constants, static `load(Context)` and `save(Context, JSONObject)`, instance method names and `redactedJson()` checked exception.
- Preserve preferences file `smartisax_agent`, keys `provider`, `mimo_api_key`, `deepseek_api_key`, `Context.MODE_PRIVATE`, application-context access and asynchronous `Editor.apply()`.
- Preserve save semantics exactly: missing secret leaves the stored value unchanged; Java-trimmed empty secret also leaves it unchanged; Java-trimmed `__clear__` removes it; any other secret is stored after Java `String.trim()` semantics; invalid provider normalizes to `auto`.
- Preserve provider selection order, literal API-key redaction order, JSON field order, default URLs/models and DeepSeek `/chat/completions` suffix behavior.
- Kotlin standard Unicode `trim()` is forbidden for migrated Java-trimmed values. Use an explicit UTF-16 `<= U+0020` trim helper so NBSP and other non-ASCII whitespace remain unchanged.
- Do not behavior-edit `SmartisaxAgentProvider.kt`, `SmartisaxAgentProviders.java`, `SmartisaxAgentRuntime.java`, `ShellBridge.java`, shell assets, Portal, WebRTC, projection, input, screen capture, quick controls or Android services.
- Do not add dependencies, coroutines, network calls, encryption/key-storage redesign, protocol fields, configuration keys, provider types, validation rules or UI changes.
- Production Java count intentionally changes from `14 / 9971 lines` to `13 / 9816 lines` only because the 155-line Java Config is deleted. Production Kotlin file count changes from `3` to `4` because `SmartisaxAgentConfig.kt` is a new design-owned file.
- Task 1 freezes the current Java behavior. Task 2 first changes source assertions and records an expected RED, then performs the minimal Kotlin conversion and records GREEN.
- Every implementation task uses a fresh subagent with model `gpt-5.6-sol` explicitly selected. Only one implementation subagent may write the shared worktree at a time.
- Each task must produce a fixed brief, base, logs, report and review package under `.superpowers/sdd/`. A fresh independent reviewer must separately conclude **Specification compliance** and **Code quality**. Repair and re-review every Critical or Important finding before continuing.
- Maintain `.superpowers/sdd/progress.md`; reconcile it with `git log --oneline d483af7..HEAD` after any compaction.
- Stay offline-only. Do not run ADB, fastboot, install, flash, reboot, erase, uninstall, clear-data, package queries, screenshots or any physical-device script.
- Enforce at least 50 GiB available before Task 1 and at the slice completion gate:

```bash
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
```

## File and Responsibility Map

Production:

- Delete: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentConfig.java` — remove only after the Java behavior suite passes.
- Create: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentConfig.kt` — Kotlin-equivalent value object, persistence, normalization, selection, redaction and URL logic.

Tests and gates:

- Create: `apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxAgentConfigCompatibilityTest.java` — same-package Java/Robolectric characterization, compiled unchanged against Java and Kotlin.
- Modify: `tests/test_r2_smartisax_kotlin_migration_baseline.py` — lock 13 Java files / 9816 lines / 4 Kotlin files and the Java-to-Kotlin Config move.
- Modify: `tools/r2-agent0-offline-tests.py` — read `SmartisaxAgentConfig.kt` after migration while retaining the existing default-model and URL policy checks.

## Execution and Review Loop

For each task, use `task-brief` to produce `.superpowers/sdd/config-task-N-brief.md`, record the exact base in `.superpowers/sdd/config-task-N-base.txt`, retain the named logs below, and use `review-package` to create `.superpowers/sdd/config-task-N-review.diff`.

1. Dispatch one fresh implementation subagent with explicit model `gpt-5.6-sol` and only the matching brief.
2. Inspect the commit and diff locally and rerun the focused verification.
3. Require `.superpowers/sdd/config-task-N-report.md` with starting/ending commits, changed files, RED or characterization evidence, GREEN/full-gate results, limits and an explicit no-device statement.
4. Dispatch a fresh read-only reviewer. Require separate `Specification compliance: APPROVED|CHANGES_REQUIRED` and `Code quality: APPROVED|CHANGES_REQUIRED` conclusions plus Critical/Important/Minor sections.
5. Return all Critical/Important findings to the same implementer in one fix wave, require a non-amended repair commit, regenerate the package and re-review.
6. Append the task commit(s), evidence and both review conclusions to `.superpowers/sdd/progress.md` before continuing.

---

### Task 1: Freeze the Java Agent Config contract

**Files:**

- Create: `apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxAgentConfigCompatibilityTest.java`

**Interfaces:**

- Consumes: Java `SmartisaxAgentConfig` at `d483af7` and Robolectric application preferences.
- Produces: a Java-compiled compatibility suite that must pass unchanged against the later Kotlin class.

- [ ] **Step 1: Record the task base and brief**

```bash
git rev-parse HEAD | tee .superpowers/sdd/config-task-1-base.txt
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/task-brief \
  docs/superpowers/plans/2026-07-22-smartisax-kotlin-agent-config.md 1 \
  .superpowers/sdd/config-task-1-brief.md
```

Expected: base is the reviewed plan commit and the brief contains only Task 1.

- [ ] **Step 2: Add the Java/Robolectric characterization suite**

Create `SmartisaxAgentConfigCompatibilityTest.java` exactly as follows:

```java
package com.smartisax.browser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.test.core.app.ApplicationProvider;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public final class SmartisaxAgentConfigCompatibilityTest {
    private Context context;
    private SharedPreferences preferences;

    @Before
    public void resetPreferences() {
        context = ApplicationProvider.getApplicationContext();
        preferences = context.getSharedPreferences("smartisax_agent", Context.MODE_PRIVATE);
        preferences.edit().clear().commit();
    }

    @Test
    public void jvmShapeConstantsFieldsAndMethodsStayJavaCompatible() throws Exception {
        Class<?> type = Class.forName("com.smartisax.browser.SmartisaxAgentConfig");
        assertFalse(Modifier.isPublic(type.getModifiers()));
        assertTrue(Modifier.isFinal(type.getModifiers()));
        Constructor<?> constructor = type.getDeclaredConstructor(
                String.class, String.class, String.class, String.class,
                String.class, String.class, String.class);
        assertTrue(Modifier.isPrivate(constructor.getModifiers()));
        for (String field : Arrays.asList(
                "providerPreference", "mimoApiKey", "deepSeekApiKey", "mimoChatUrl",
                "deepSeekBaseUrl", "mimoModel", "deepSeekModel")) {
            assertEquals(String.class, type.getDeclaredField(field).getType());
            assertTrue(Modifier.isFinal(type.getDeclaredField(field).getModifiers()));
            assertFalse(Modifier.isStatic(type.getDeclaredField(field).getModifiers()));
        }
        assertConstant(type, "PROVIDER_AUTO", "auto");
        assertConstant(type, "PROVIDER_MIMO", "mimo_v25_vision");
        assertConstant(type, "PROVIDER_DEEPSEEK", "deepseek_text");
        assertConstant(type, "PROVIDER_MOCK", "mock");
        assertConstant(type, "DEFAULT_MIMO_MODEL", "mimo-v2.5");
        assertConstant(type, "DEFAULT_DEEPSEEK_MODEL", "deepseek-v4-flash");
        assertConstant(type, "DEFAULT_MIMO_CHAT_URL", "https://api.xiaomimimo.com/v1/chat/completions");
        assertConstant(type, "DEFAULT_DEEPSEEK_BASE_URL", "https://api.deepseek.com");
        assertStaticMethod(type, "load", type, Context.class);
        assertStaticMethod(type, "save", void.class, Context.class, JSONObject.class);
        assertInstanceMethod(type, "selectedProviderId", String.class);
        assertInstanceMethod(type, "hasMimoKey", boolean.class);
        assertInstanceMethod(type, "hasDeepSeekKey", boolean.class);
        assertInstanceMethod(type, "deepSeekChatUrl", String.class);
        assertInstanceMethod(type, "redact", String.class, String.class);
        Method redacted = type.getDeclaredMethod("redactedJson");
        assertFalse(Modifier.isStatic(redacted.getModifiers()));
        assertEquals(JSONObject.class, redacted.getReturnType());
        assertEquals(Arrays.asList(JSONException.class), Arrays.asList(redacted.getExceptionTypes()));
    }

    @Test
    public void loadUsesExactPreferencesAndDefaults() throws Exception {
        SmartisaxAgentConfig config = SmartisaxAgentConfig.load(context);
        assertEquals("auto", config.providerPreference);
        assertEquals("", config.mimoApiKey);
        assertEquals("", config.deepSeekApiKey);
        assertEquals("https://api.xiaomimimo.com/v1/chat/completions", config.mimoChatUrl);
        assertEquals("https://api.deepseek.com", config.deepSeekBaseUrl);
        assertEquals("mimo-v2.5", config.mimoModel);
        assertEquals("deepseek-v4-flash", config.deepSeekModel);
        assertEquals("", config.selectedProviderId());
        assertEquals(
                "{\"provider\":\"auto\",\"selectedProvider\":\"\","
                        + "\"mimoKeySet\":false,\"deepSeekKeySet\":false,"
                        + "\"mimoModel\":\"mimo-v2.5\",\"deepSeekModel\":\"deepseek-v4-flash\","
                        + "\"mimoChatUrl\":\"https:\\/\\/api.xiaomimimo.com\\/v1\\/chat\\/completions\","
                        + "\"deepSeekBaseUrl\":\"https:\\/\\/api.deepseek.com\"}",
                config.redactedJson().toString());
    }

    @Test
    public void savePreservesMissingAndBlankSecretsAndClearsOnlySentinel() throws Exception {
        preferences.edit()
                .putString("provider", "mimo_v25_vision")
                .putString("mimo_api_key", "old-mimo")
                .putString("deepseek_api_key", "old-deep")
                .commit();
        SmartisaxAgentConfig.save(context, new JSONObject()
                .put("provider", " invalid ")
                .put("mimoApiKey", "   ")
                .put("deepSeekApiKey", "  __clear__  "));
        assertEquals("auto", preferences.getString("provider", null));
        assertEquals("old-mimo", preferences.getString("mimo_api_key", null));
        assertFalse(preferences.contains("deepseek_api_key"));

        SmartisaxAgentConfig.save(context, new JSONObject().put("provider", " mock "));
        assertEquals("mock", preferences.getString("provider", null));
        assertEquals("old-mimo", preferences.getString("mimo_api_key", null));

        SmartisaxAgentConfig.save(context, new JSONObject()
                .put("mimoApiKey", "\u001f new-mimo \u00a0")
                .put("deepSeekApiKey", "\u001fnew-deep\u0020"));
        assertEquals("auto", preferences.getString("provider", null));
        assertEquals("new-mimo \u00a0", preferences.getString("mimo_api_key", null));
        assertEquals("new-deep", preferences.getString("deepseek_api_key", null));

        SmartisaxAgentConfig.save(context, new JSONObject()
                .put("provider", JSONObject.NULL)
                .put("mimoApiKey", JSONObject.NULL)
                .put("deepSeekApiKey", "\u00a0__clear__\u00a0"));
        assertEquals("auto", preferences.getString("provider", null));
        assertEquals("null", preferences.getString("mimo_api_key", null));
        assertEquals("\u00a0__clear__\u00a0", preferences.getString("deepseek_api_key", null));
    }

    @Test
    public void selectionKeyDetectionAndProviderNormalizationStayExact() throws Exception {
        SmartisaxAgentConfig autoBoth = config("auto", "mimo", "deep", "https://mimo", "https://deep", "m", "d");
        assertEquals("mimo_v25_vision", autoBoth.selectedProviderId());
        assertTrue(autoBoth.hasMimoKey());
        assertTrue(autoBoth.hasDeepSeekKey());
        assertEquals(
                "deepseek_text",
                config("auto", "", "deep", "m", "d", "m", "d").selectedProviderId());
        assertEquals("deepseek_text", config("deepseek_text", "", "", "m", "d", "m", "d").selectedProviderId());
        assertEquals("mock", config("mock", "", "", "m", "d", "m", "d").selectedProviderId());
        assertFalse(config("auto", "\u001f \u0020", "", "m", "d", "m", "d").hasMimoKey());
        assertTrue(config("auto", "\u00a0", "", "m", "d", "m", "d").hasMimoKey());
        SmartisaxAgentConfig nullSecrets = config("auto", null, null, "m", "d", "m", "d");
        assertFalse(nullSecrets.hasMimoKey());
        assertFalse(nullSecrets.hasDeepSeekKey());
        assertEquals("", nullSecrets.selectedProviderId());
        assertEquals("unchanged", nullSecrets.redact("unchanged"));

        preferences.edit().putString("provider", "not-supported").commit();
        assertEquals("auto", SmartisaxAgentConfig.load(context).providerPreference);

        SmartisaxAgentConfig.save(context, new JSONObject().put("provider", "\u00a0mock\u00a0"));
        assertEquals("auto", preferences.getString("provider", null));
        assertEquals("auto", SmartisaxAgentConfig.load(context).providerPreference);
    }

    @Test
    public void deepSeekUrlRedactedJsonAndLiteralRedactionStayExact() throws Exception {
        SmartisaxAgentConfig config = config(
                "deepseek_text", "mimo-secret", "deep-secret",
                "https://mimo.example/chat", " https://deep.example/// ", "m-model", "d-model");
        assertEquals("https://deep.example/chat/completions", config.deepSeekChatUrl());
        assertEquals(
                "{\"provider\":\"deepseek_text\",\"selectedProvider\":\"deepseek_text\","
                        + "\"mimoKeySet\":true,\"deepSeekKeySet\":true,"
                        + "\"mimoModel\":\"m-model\",\"deepSeekModel\":\"d-model\","
                        + "\"mimoChatUrl\":\"https:\\/\\/mimo.example\\/chat\","
                        + "\"deepSeekBaseUrl\":\" https:\\/\\/deep.example\\/\\/\\/ \"}",
                config.redactedJson().toString());
        assertEquals(
                "x [mimo-api-key] y [deepseek-api-key] z",
                config.redact("x mimo-secret y deep-secret z"));
        assertEquals("", config.redact(null));
        assertEquals(
                "[mimo-api-key] [mimo-api-key]",
                config("auto", "same", "same", "m", "d", "m", "d").redact("same same"));
        assertEquals(
                "secret [mimo-api-key]",
                config("auto", " secret ", "", "m", "d", "m", "d").redact("secret  secret "));
        assertEquals(
                "https://api.deepseek.com/chat/completions",
                config("auto", "", "", "m", "   ", "m", "d").deepSeekChatUrl());
        assertEquals("/chat/completions", config("auto", "", "", "m", "/chat/completions", "m", "d").deepSeekChatUrl());
        assertEquals("//chat/completions", config("auto", "", "", "m", "/", "m", "d").deepSeekChatUrl());
        assertEquals(
                "\u00a0https://deep.example///\u00a0/chat/completions",
                config("auto", "", "", "m", "\u00a0https://deep.example///\u00a0", "m", "d")
                        .deepSeekChatUrl());
    }

    private static SmartisaxAgentConfig config(
            String provider, String mimoKey, String deepKey, String mimoUrl,
            String deepUrl, String mimoModel, String deepModel) throws Exception {
        Constructor<SmartisaxAgentConfig> constructor = SmartisaxAgentConfig.class.getDeclaredConstructor(
                String.class, String.class, String.class, String.class,
                String.class, String.class, String.class);
        constructor.setAccessible(true);
        return constructor.newInstance(provider, mimoKey, deepKey, mimoUrl, deepUrl, mimoModel, deepModel);
    }

    private static void assertConstant(Class<?> owner, String name, String expected) throws Exception {
        assertEquals(String.class, owner.getDeclaredField(name).getType());
        assertTrue(Modifier.isStatic(owner.getDeclaredField(name).getModifiers()));
        assertTrue(Modifier.isFinal(owner.getDeclaredField(name).getModifiers()));
        owner.getDeclaredField(name).setAccessible(true);
        assertEquals(expected, owner.getDeclaredField(name).get(null));
    }

    private static void assertStaticMethod(
            Class<?> owner, String name, Class<?> returnType, Class<?>... parameters) throws Exception {
        Method method = owner.getDeclaredMethod(name, parameters);
        assertTrue(Modifier.isStatic(method.getModifiers()));
        assertEquals(returnType, method.getReturnType());
        assertEquals(0, method.getExceptionTypes().length);
    }

    private static void assertInstanceMethod(
            Class<?> owner, String name, Class<?> returnType, Class<?>... parameters) throws Exception {
        Method method = owner.getDeclaredMethod(name, parameters);
        assertFalse(Modifier.isStatic(method.getModifiers()));
        assertEquals(returnType, method.getReturnType());
        assertEquals(0, method.getExceptionTypes().length);
    }
}
```

- [ ] **Step 3: Run characterization and the Task 1 gate**

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
bash -o pipefail -c './gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.SmartisaxAgentConfigCompatibilityTest \
  2>&1 | tee .superpowers/sdd/config-task-1-characterization.log'
bash -o pipefail -c '{
  ./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest &&
  python3 -m unittest \
    tests.test_r2_smartisax_kotlin_migration_baseline \
    tests.test_r2_smartisax_platform_controls_migration -v &&
  git diff --check
} 2>&1 | tee .superpowers/sdd/config-task-1-gate.log'
```

Expected: the focused Java test and full JVM suite pass against the Java Config; 10 Python migration tests pass.

- [ ] **Step 4: Commit, report and review package**

```bash
git add apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxAgentConfigCompatibilityTest.java
git commit -m "test(shell): characterize agent config contract"
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/review-package \
  "$(sed -n '1p' .superpowers/sdd/config-task-1-base.txt)" HEAD \
  .superpowers/sdd/config-task-1-review.diff
```

Create `.superpowers/sdd/config-task-1-report.md`, then obtain independent dual approval before Task 2.

---

### Task 2: Migrate Agent Config to its Kotlin file

**Files:**

- Modify: `tests/test_r2_smartisax_kotlin_migration_baseline.py`
- Modify: `tools/r2-agent0-offline-tests.py`
- Delete: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentConfig.java`
- Create: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentConfig.kt`

**Interfaces:**

- Consumes: Task 1's unchanged Java compatibility suite and existing Java callers.
- Produces: non-public final JVM class `SmartisaxAgentConfig` from Kotlin with the same fields, constants, methods and behavior.

- [ ] **Step 1: Record the task base and change source assertions first**

```bash
git rev-parse HEAD | tee .superpowers/sdd/config-task-2-base.txt
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/task-brief \
  docs/superpowers/plans/2026-07-22-smartisax-kotlin-agent-config.md 2 \
  .superpowers/sdd/config-task-2-brief.md
```

In `test_current_source_contract`, require:

```python
        self.assertEqual(baseline["java"]["file_count"], 13)
        self.assertEqual(baseline["java"]["line_count"], 9816)
        self.assertEqual(baseline["kotlin"]["file_count"], 4)
        self.assertGreater(baseline["kotlin"]["line_count"], 0)
```

In the existing `test_agent_action_and_provider_are_co_located_in_kotlin`, change its final
Java glob assertion from `14` to `13`. The Action/Provider migration remains valid; the count
changes only because this task removes Config Java.

Add this test immediately after the Action/Provider migration test:

```python
    def test_agent_config_is_kotlin_and_offline_guard_tracks_it(self):
        source = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
        config = source / "SmartisaxAgentConfig.kt"
        self.assertFalse((source / "SmartisaxAgentConfig.java").exists())
        self.assertTrue(config.exists())
        text = config.read_text("utf-8")
        self.assertEqual(text.count("private class SmartisaxAgentConfig"), 1)
        self.assertEqual(len(list(source.glob("*.java"))), 13)
        offline = (ROOT / "tools/r2-agent0-offline-tests.py").read_text("utf-8")
        self.assertIn('SRC / "SmartisaxAgentConfig.kt"', offline)
        self.assertNotIn('SRC / "SmartisaxAgentConfig.java"', offline)
```

- [ ] **Step 2: Run the specified RED**

```bash
bash -o pipefail -c 'set +e
python3 -m unittest \
  tests.test_r2_smartisax_kotlin_migration_baseline.SmartisaxKotlinMigrationBaselineTest.test_current_source_contract \
  tests.test_r2_smartisax_kotlin_migration_baseline.SmartisaxKotlinMigrationBaselineTest.test_agent_config_is_kotlin_and_offline_guard_tracks_it -v \
  2>&1 | tee .superpowers/sdd/config-task-2-red.log
status=${PIPESTATUS[0]}
set -e
test "$status" -ne 0'
```

Expected: both tests fail because Java still reports 14 / 9971, the Java Config exists, the Kotlin Config does not, and the offline guard still names the Java file.

- [ ] **Step 3: Replace the Java class with the complete Kotlin equivalent**

Delete `SmartisaxAgentConfig.java` and create `SmartisaxAgentConfig.kt` exactly:

```kotlin
package com.smartisax.browser

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONException
import org.json.JSONObject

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
```

In `tools/r2-agent0-offline-tests.py`, change only the Config source selection:

```python
    config = (SRC / "SmartisaxAgentConfig.kt").read_text(encoding="utf-8")
```

Keep the four existing default-model/API-URL `require(...)` checks unchanged.

- [ ] **Step 4: Run focused GREEN and inspect JVM shape**

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
bash -o pipefail -c '{
  python3 -m unittest \
    tests.test_r2_smartisax_kotlin_migration_baseline.SmartisaxKotlinMigrationBaselineTest.test_current_source_contract \
    tests.test_r2_smartisax_kotlin_migration_baseline.SmartisaxKotlinMigrationBaselineTest.test_agent_config_is_kotlin_and_offline_guard_tracks_it -v &&
  ./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
    --tests com.smartisax.browser.SmartisaxAgentConfigCompatibilityTest
} 2>&1 | tee .superpowers/sdd/config-task-2-green.log'
/opt/homebrew/opt/openjdk@21/bin/javap \
  -classpath apps/SmartisaxShell/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes:apps/SmartisaxShell/build/tmp/kotlin-classes/debug \
  -p com.smartisax.browser.SmartisaxAgentConfig \
  2>&1 | tee .superpowers/sdd/config-task-2-javap.log
```

Expected: source tests and unchanged Java characterization pass. `javap` shows a non-public final class, private seven-String constructor, seven Java-visible instance fields, outer static constants/methods and `redactedJson()` declaring `JSONException`.

- [ ] **Step 5: Run the Task 2 gate**

```bash
bash -o pipefail -c '{
  ./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
    :apps:SmartisaxShell:lintDebug &&
  python3 -m unittest \
    tests.test_r2_smartisax_kotlin_migration_baseline \
    tests.test_r2_smartisax_platform_controls_migration -v &&
  python3 tools/r2-agent0-offline-tests.py &&
  test "$(find apps/SmartisaxShell/src/com/smartisax/browser -maxdepth 1 -name "*.java" | wc -l | tr -d " ")" = 13 &&
  test "$(find apps/SmartisaxShell/src -name "*.kt" | wc -l | tr -d " ")" = 4 &&
  git diff --check
} 2>&1 | tee .superpowers/sdd/config-task-2-gate.log'
```

Expected: JVM/lint and 11 Python tests pass, `PASS_AGENT0_OFFLINE_TESTS` prints, and source-count/diff checks pass.

- [ ] **Step 6: Commit, report and review package**

```bash
git add \
  apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentConfig.java \
  apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentConfig.kt \
  tests/test_r2_smartisax_kotlin_migration_baseline.py \
  tools/r2-agent0-offline-tests.py
git commit -m "refactor(shell): migrate agent config to Kotlin"
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/review-package \
  "$(sed -n '1p' .superpowers/sdd/config-task-2-base.txt)" HEAD \
  .superpowers/sdd/config-task-2-review.diff
```

Create `.superpowers/sdd/config-task-2-report.md`, then obtain independent dual approval.

---

## Slice Completion Gate

After Task 2 review approval, run from the committed clean tree:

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
python3 tools/r2-verify-smartisax-apk.py hard-rom/build/apk/SmartisaxShell.apk --aapt2 "$AAPT2"
python3 tools/r2-compare-smartisax-manifests.py \
  hard-rom/build/apk/SmartisaxShell-legacy.apk hard-rom/build/apk/SmartisaxShell.apk --aapt2 "$AAPT2"
test "$(unzip -Z1 hard-rom/build/apk/SmartisaxShell.apk \
  | awk -F/ '$1 == "lib" && $3 == "libjingle_peerconnection_so.so" { print $2 }' \
  | sort -u | paste -sd, -)" = "arm64-v8a,armeabi-v7a,x86,x86_64"
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -maxdepth 1 -name '*.java' | wc -l | tr -d ' ')" = 13
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -maxdepth 1 -name '*.java' -print0 | xargs -0 wc -l | tail -n 1 | awk '{print $1}')" = 9816
test "$(find apps/SmartisaxShell/src -name '*.kt' | wc -l | tr -d ' ')" = 4
git diff --check d483af7..HEAD
test -z "$(git status --porcelain)"
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
df -Pk ${HOME}/Documents/Smartisax
} 2>&1 | tee .superpowers/sdd/agent-config-full-slice.log
test -s .superpowers/sdd/agent-config-full-slice.log
```

Generate `.superpowers/sdd/agent-config-full-slice-review.diff` with `review-package d483af7 HEAD`, and create `.superpowers/sdd/agent-config-full-slice-verification.md` recording the exact range, RED/GREEN/javap evidence, task reviews, APK and build-manifest hashes, manifest comparison, source counts, clean status, disk gate and explicit no-device statement.

Dispatch a fresh independent final reviewer. Require separate **Specification compliance** and **Code quality** approval with no unresolved Critical or Important finding. Record both conclusions in `.superpowers/sdd/progress.md`.

Do not use `finishing-a-development-branch`: the Kotlin-native migration branch continues with a separately scoped next slice. Stop after the review-approved Agent Config slice and do not begin Agent Runtime, Providers, ShellBridge, UI, Portal or device work from this plan.
