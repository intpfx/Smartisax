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
