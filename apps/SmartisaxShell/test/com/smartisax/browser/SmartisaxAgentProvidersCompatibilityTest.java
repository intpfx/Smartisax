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
