package com.smartisax.browser;

import static org.junit.Assert.*;

import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Point;
import androidx.test.core.app.ApplicationProvider;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import kotlin.jvm.functions.Function0;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public final class SmartisaxAgentRuntimeCompatibilityTest {
    private static final Class<?> OWNER = SmartisaxAgentRuntime.class;
    private static final String[] LEGACY_NAMES = {
            "outerStepRequestDescriptorsAndLegacyVisibilityStayRecorded",
            "singletonApplicationContextAndStartValidationOrderStayExact",
            "startPublishesWorkerBeforeLaunchAndStopInterruptsStayExact",
            "planningAndProviderFailureEnvelopesStayExact",
            "freshnessCoordinateAndReobserveGuardsStayExact",
            "finishGateAndTargetVerificationStayExact",
            "oneStepAndAccessibilityFailureGuardsStayExact",
            "screenDiffRepeatAndFingerprintHelpersStayExact",
            "actionDispatchCoordinateMappingAndUnsupportedActionStayExact",
            "transcriptSnapshotFallbackObservationAndOrderingStayExact",
            "statusPolicyOrderingAndDeadWorkerReconciliationStayExact",
            "interruptExceptionAndThrowableTerminalStatesStayExact",
    };
    private static final String[] SEAM_NAMES = {
            "seamSingletonClockThreadStartAndStopOrdering",
            "seamStartValidationConfigAndWorkerPublication",
            "seamPlanRequestPlanningTranscriptAndProviderFailure",
            "seamPreActionFreshnessAndCoordinateReobserveLimits",
            "seamFinishTargetVerificationAndAskUserTerminalStates",
            "seamExecutesEveryAllowedActionAndNormalizesFailures",
            "seamPostActionObservationAndRepeatedNoChangePauses",
            "seamStopInterruptMaxStepsAndThrowableRedaction",
            "seamTranscriptSnapshotFallbackObservationAndTiming",
            "seamStatusPolicyConfigAccessibilityAndDeadWorkerReconciliation",
    };

    @Test public void outerStepRequestDescriptorsAndLegacyVisibilityStayRecorded() throws Exception {
        assertTrue(Modifier.isFinal(OWNER.getModifiers()));
        Method get = OWNER.getDeclaredMethod("get", Context.class);
        assertTrue(Modifier.isStatic(get.getModifiers()));
        assertEquals(OWNER, get.getReturnType());
        assertEquals(JSONObject.class, OWNER.getDeclaredMethod("start", String.class).getReturnType());
        assertEquals(JSONObject.class, OWNER.getDeclaredMethod("stop").getReturnType());
        assertEquals(JSONObject.class, OWNER.getDeclaredMethod("statusJson").getReturnType());
        assertEquals(5, field("MAX_STEPS").getInt(null));
        Class<?> request = Class.forName(OWNER.getName() + "$StepRequest");
        String[] names = {"goal", "stepIndex", "providerId", "config", "observation",
                "displayJson", "systemState", "accessibilityTree", "history", "lastResult"};
        Class<?>[] types = {String.class, int.class, String.class, SmartisaxAgentConfig.class,
                SmartisaxScreenCapture.AgentObservation.class, JSONObject.class, JSONObject.class,
                JSONObject.class, JSONArray.class, String.class};
        for (int i = 0; i < names.length; i++) {
            Field value = request.getDeclaredField(names[i]);
            assertEquals(types[i], value.getType());
            assertTrue(Modifier.isFinal(value.getModifiers()));
        }
        assertNotNull(request.getDeclaredConstructor(types));
    }

    @Test public void singletonApplicationContextAndStartValidationOrderStayExact() throws Exception {
        Context application = ApplicationProvider.getApplicationContext();
        Context wrapper = new ContextWrapper(application) {
            @Override public Context getApplicationContext() {
                return application;
            }
        };
        setStatic("instance", null);
        Method get = OWNER.getDeclaredMethod("get", Context.class);
        get.setAccessible(true);
        Object first = get.invoke(null, wrapper);
        Object second = get.invoke(null, application);
        assertSame(first, second);
        assertSame(application, field("context").get(first));
        JSONObject missing = (JSONObject) OWNER.getDeclaredMethod("start", String.class)
                .invoke(first, " \t\n ");
        assertEquals("missing_goal", missing.getString("lastMessage"));
        assertEquals("", field("goal").get(first));
        assertEquals(Object.class, field("lock").getType());
        assertEquals(JSONArray.class, field("transcript").getType());
        assertEquals(Arrays.asList("worker", "stopRequested", "state", "goal", "providerId",
                "lastError", "step", "startedAtMs", "updatedAtMs"),
                declaredInstanceStateNames());
        assertPrivate("statusWithErrorLocked", String.class);
        assertPrivate("clearTranscriptLocked");
    }

    @Test public void startPublishesWorkerBeforeLaunchAndStopInterruptsStayExact() throws Throwable {
        assertPrivate("runLoop", String.class, SmartisaxAgentConfig.class);
        assertPrivate("isStopRequested");
        assertPrivate("finishState", String.class, String.class);
        assertPrivate("sleepInterruptibly", long.class);
        assertEquals("SmartisaxAgentRuntime", OWNER.getSimpleName());
        if (hasSeam()) {
            Harness h = new Harness();
            Object runtime = h.runtime();
            start(runtime, "inspect publication");
            assertSame(h.worker, field("worker").get(runtime));
            assertBefore(h.events, "newWorker", "worker.start");
            JSONObject stopped = (JSONObject) OWNER.getDeclaredMethod("stop").invoke(runtime);
            assertEquals("stopping", stopped.getString("state"));
            assertBefore(h.events, "worker.start", "worker.interrupt");
        } else {
            Context application = ApplicationProvider.getApplicationContext();
            configureMockProvider(application);
            setStatic("instance", null);
            Method get = OWNER.getDeclaredMethod("get", Context.class);
            get.setAccessible(true);
            Object runtime = get.invoke(null, application);
            Thread worker = null;
            try {
                JSONObject started = start(runtime, "inspect publication");
                assertEquals("running", started.getString("state"));
                worker = (Thread) field("worker").get(runtime);
                assertNotNull(worker);
                assertSame(worker, field("worker").get(runtime));
                assertEquals("SmartisaxAgentRuntime", worker.getName());
                assertNotEquals(Thread.State.NEW, worker.getState());
                assertTrue(awaitTranscriptStatus(runtime, "planning", 5000L));
                assertTrue(awaitThreadState(worker, Thread.State.TIMED_WAITING, 5000L));
                JSONObject stopped = (JSONObject) OWNER.getDeclaredMethod("stop").invoke(runtime);
                assertEquals("stopping", stopped.getString("state"));
                worker.join(5000L);
                assertFalse("real worker did not terminate after stop/interrupt", worker.isAlive());
                JSONObject finalStatus =
                        (JSONObject) OWNER.getDeclaredMethod("statusJson").invoke(runtime);
                assertEquals("stopped", finalStatus.getString("state"));
                assertEquals("interrupted", finalStatus.getString("lastMessage"));
                assertFalse(finalStatus.getBoolean("stopRequested"));
            } finally {
                if (worker != null && worker.isAlive()) {
                    OWNER.getDeclaredMethod("stop").invoke(runtime);
                    worker.join(5000L);
                }
                configureAutoProvider(application);
                setStatic("instance", null);
            }
        }
    }

    @Test public void planningAndProviderFailureEnvelopesStayExact() throws Throwable {
        Object runtime = legacyAllocatedRuntime();
        JSONObject planning = (JSONObject) invoke(runtime, "planningResult",
                new Class<?>[]{JSONObject.class, JSONObject.class, JSONObject.class},
                new JSONObject().put("width", 1080),
                new JSONObject().put("oneStep", new JSONObject().put("visible", true)),
                new JSONObject().put("hasRoot", true).put("rootCount", 1)
                        .put("windowCount", 2).put("nodeCount", 3).put("truncated", false));
        assertEquals(Arrays.asList("type", "message", "display", "oneStep", "accessibility"),
                keys(planning));
        assertEquals("provider_planning", planning.getString("type"));
        assertEquals("Provider request started.", planning.getString("message"));
        for (String input : Arrays.asList("UnknownHostException", "network is unreachable",
                "SocketTimeoutException", "missing_mimo_api_key", "other")) {
            String expected = input.startsWith("Unknown") ? "provider_network_dns_unavailable"
                    : input.contains("unreachable") ? "provider_network_unavailable"
                    : input.contains("Timeout") ? "provider_request_timeout"
                    : input.contains("missing_") ? "provider_missing_api_key"
                    : "provider_request_failed";
            assertEquals(expected, invoke(runtime, "providerFailureReason",
                    new Class<?>[]{String.class}, input));
        }
    }

    @Test public void freshnessCoordinateAndReobserveGuardsStayExact() throws Throwable {
        Object runtime = legacyAllocatedRuntime();
        assertTrue((Boolean) invoke(runtime, "requiresFreshVision",
                new Class<?>[]{String.class}, "tap"));
        assertTrue((Boolean) invoke(runtime, "requiresFreshVision",
                new Class<?>[]{String.class}, "finish"));
        assertFalse((Boolean) invoke(runtime, "requiresFreshVision",
                new Class<?>[]{String.class}, "ask_user"));
        Object provider = provider(false, action("wait", "durationMs", 0));
        assertFalse((Boolean) invoke(runtime, "shouldReobserveCoordinateGuard",
                new Class<?>[]{SmartisaxAgentProvider.class, boolean.class, int.class},
                provider, true, 0));
        assertNull(invoke(runtime, "coordinateGuard",
                new Class<?>[]{SmartisaxAgentAction.class, JSONObject.class},
                action("tap", "x", 5000, "y", 5000),
                new JSONObject().put("width", 1080).put("height", 2340)));
        JSONObject blocked = (JSONObject) invoke(runtime, "coordinateGuard",
                new Class<?>[]{SmartisaxAgentAction.class, JSONObject.class},
                action("tap", "x", 5000, "y", 999),
                new JSONObject().put("width", 1080).put("height", 2340));
        assertEquals("coordinate_edge_guard", blocked.getString("guard"));
    }

    @Test public void finishGateAndTargetVerificationStayExact() throws Throwable {
        Object runtime = legacyAllocatedRuntime();
        SmartisaxAgentAction finish = action("finish", "message", "done");
        JSONObject rejected = (JSONObject) invoke(runtime, "finishGate",
                new Class<?>[]{String.class, SmartisaxAgentAction.class, boolean.class,
                        boolean.class, JSONObject.class, JSONObject.class},
                "change screen", finish, true, false, new JSONObject(), new JSONObject());
        assertFalse(rejected.getBoolean("accepted"));
        assertEquals("finish_requires_verified_screen_change", rejected.getString("reason"));
        assertTrue((Boolean) invoke(runtime, "mentionsSettings",
                new Class<?>[]{String.class}, "打开设置"));
        assertFalse((Boolean) invoke(runtime, "mentionsSettings",
                new Class<?>[]{String.class}, "calendar"));
    }

    @Test public void oneStepAndAccessibilityFailureGuardsStayExact() throws Throwable {
        Object runtime = legacyAllocatedRuntime();
        JSONObject one = new JSONObject().put("oneStep",
                new JSONObject().put("satisfied", false).put("failureReason", "not_visible"));
        JSONObject oneGuard = (JSONObject) invoke(runtime, "actionFailure",
                new Class<?>[]{SmartisaxAgentAction.class, JSONObject.class},
                action("one_step", "operation", "enter"), one);
        assertEquals("one_step_state_guard", oneGuard.getString("guard"));
        JSONObject click = new JSONObject().put("accessibility",
                new JSONObject().put("ok", false).put("reason", "node_missing"));
        JSONObject clickGuard = (JSONObject) invoke(runtime, "actionFailure",
                new Class<?>[]{SmartisaxAgentAction.class, JSONObject.class},
                action("click_node", "nodeId", "n0000000007"), click);
        assertEquals("accessibility_action_guard", clickGuard.getString("guard"));
        assertNull(invoke(runtime, "actionFailure",
                new Class<?>[]{SmartisaxAgentAction.class, JSONObject.class},
                action("wait", "durationMs", 0), new JSONObject()));
    }

    @Test public void screenDiffRepeatAndFingerprintHelpersStayExact() throws Throwable {
        Object runtime = legacyAllocatedRuntime();
        assertEquals(1.3d, (Double) invoke(runtime, "roundToTenth",
                new Class<?>[]{double.class}, 1.26d), 0.0d);
        assertEquals("0123456789abcdef", invoke(runtime, "shortFingerprint",
                new Class<?>[]{String.class}, "0123456789abcdefghijkl"));
        assertTrue((Boolean) invoke(runtime, "sameTap",
                new Class<?>[]{SmartisaxAgentAction.class, SmartisaxAgentAction.class},
                action("tap", "x", 1000, "y", 1000),
                action("tap", "x", 1250, "y", 750)));
        assertTrue((Boolean) invoke(runtime, "sameKey",
                new Class<?>[]{SmartisaxAgentAction.class, SmartisaxAgentAction.class},
                action("key", "key", "HOME"), action("key", "key", "HOME")));
        assertTrue((Boolean) invoke(runtime, "sameNode",
                new Class<?>[]{SmartisaxAgentAction.class, SmartisaxAgentAction.class},
                action("click_node", "nodeId", "n0000000007"),
                action("click_node", "nodeId", "n0000000007")));
    }

    @Test public void actionDispatchCoordinateMappingAndUnsupportedActionStayExact() throws Throwable {
        Object runtime = legacyAllocatedRuntime();
        assertEquals(0, invoke(runtime, "mapCoordinate",
                new Class<?>[]{int.class, int.class}, -1, 1080));
        assertEquals(1079, invoke(runtime, "mapCoordinate",
                new Class<?>[]{int.class, int.class}, 10001, 1080));
        assertEquals(540, invoke(runtime, "mapCoordinate",
                new Class<?>[]{int.class, int.class}, 5000, 1081));
        assertTrue((Boolean) invoke(runtime, "isUiAction",
                new Class<?>[]{String.class}, "click_node"));
        assertTrue((Boolean) invoke(runtime, "isObservedAction",
                new Class<?>[]{String.class}, "wait"));
        assertFalse((Boolean) invoke(runtime, "isObservedAction",
                new Class<?>[]{String.class}, "finish"));
        if (hasSeam()) {
            JSONObject wait = (JSONObject) invoke(runtime, "executeAction",
                    new Class<?>[]{SmartisaxAgentAction.class, JSONObject.class},
                    action("wait", "durationMs", 0), new JSONObject());
            assertEquals(250, wait.getInt("waitedMs"));
        }
        JSONObject finish = (JSONObject) invoke(runtime, "executeAction",
                new Class<?>[]{SmartisaxAgentAction.class, JSONObject.class},
                action("finish", "message", "done"), new JSONObject());
        assertEquals("done", finish.getString("message"));
        try {
            invoke(runtime, "executeAction",
                    new Class<?>[]{SmartisaxAgentAction.class, JSONObject.class},
                    action("other"), new JSONObject());
            fail("unsupported action accepted");
        } catch (IOException expected) {
            assertEquals("unsupported_runtime_action_other", expected.getMessage());
        }
    }

    @Test public void transcriptSnapshotFallbackObservationAndOrderingStayExact() throws Throwable {
        Object runtime = legacyAllocatedRuntime();
        JSONArray transcript = (JSONArray) field("transcript").get(runtime);
        transcript.put(new JSONObject().put("step", 1).put("status", "planning"));
        JSONArray copy = (JSONArray) invoke(runtime, "transcriptSnapshot", new Class<?>[0]);
        copy.getJSONObject(0).put("status", "changed");
        assertEquals("planning", transcript.getJSONObject(0).getString("status"));
        assertEquals(Arrays.asList("step", "status"), keys(transcript.getJSONObject(0)));
        invoke(runtime, "clearTranscriptLocked", new Class<?>[0]);
        assertEquals(0, transcript.length());
        invoke(runtime, "recordStep",
                new Class<?>[]{int.class, String.class,
                        SmartisaxScreenCapture.AgentObservation.class,
                        SmartisaxAgentAction.class, long.class, String.class, JSONObject.class},
                1, "mock", null, null, 0L, "planning", null);
        JSONObject fallback = transcript.getJSONObject(0).getJSONObject("observation");
        assertEquals("not_sent", fallback.getString("vision"));
        assertTrue(fallback.getInt("displayWidth") > 0);
        assertTrue(fallback.getInt("displayHeight") > 0);
        assertEquals(Arrays.asList("step", "provider", "status", "planMs", "observation", "atMs"),
                keys(transcript.getJSONObject(0)));
    }

    @Test public void statusPolicyOrderingAndDeadWorkerReconciliationStayExact() throws Throwable {
        Object runtime = legacyAllocatedRuntime();
        set(runtime, "state", "running");
        set(runtime, "worker", deadLegacyWorker());
        invoke(runtime, "reconcileWorkerStateLocked", new Class<?>[0]);
        assertEquals("error", field("state").get(runtime));
        assertEquals("agent_worker_not_alive", field("lastError").get(runtime));
        assertEquals(5, field("MAX_STEPS").getInt(null));
        assertEquals(1000, field("MIN_SAFE_TAP_Y").getInt(null));
        assertEquals(9700, field("MAX_SAFE_TAP_Y").getInt(null));
        assertEquals(250, field("SAME_TAP_TOLERANCE").getInt(null));
    }

    @Test public void interruptExceptionAndThrowableTerminalStatesStayExact() throws Throwable {
        assertEquals(InterruptedException.class,
                OWNER.getDeclaredMethod("sleepInterruptibly", long.class).getExceptionTypes()[0]);
        Object runtime = legacyAllocatedRuntime();
        assertEquals("idle", field("state").get(runtime));
        invoke(runtime, "finishState", new Class<?>[]{String.class, String.class},
                "error", "terminal");
        assertEquals("error", field("state").get(runtime));
        assertEquals("terminal", field("lastError").get(runtime));
        assertPrivate("finishState", String.class, String.class);
        if (hasSeam()) {
            Harness h = new Harness();
            h.createProviderFailure = new AssertionError("token=secret-key");
            Object seamRuntime = h.runtime();
            start(seamRuntime, "throwable");
            h.runBody();
            assertEquals("error", field("state").get(seamRuntime));
            assertFalse(field("lastError").get(seamRuntime).toString().contains("secret-key"));
        } else {
            SmartisaxAgentConfig unknownConfig = config("unknown-review");
            Object exceptionRuntime = legacyAllocatedRuntime();
            runLegacyLoop(exceptionRuntime, "exception-terminal", unknownConfig);
            assertEquals("error", field("state").get(exceptionRuntime));
            assertEquals("java.io.IOException: unknown_agent_provider_unknown-review",
                    field("lastError").get(exceptionRuntime));

            Context application = ApplicationProvider.getApplicationContext();
            Context throwingContext = new ContextWrapper(application) {
                @Override public Context getApplicationContext() {
                    return this;
                }

                @Override public Object getSystemService(String name) {
                    throw new AssertionError("token=secret-key");
                }
            };
            Object throwableRuntime = legacyRuntime(throwingContext);
            runLegacyLoop(throwableRuntime, "throwable-redaction", config());
            assertEquals("error", field("state").get(throwableRuntime));
            assertEquals("java.lang.AssertionError: token=[mimo-api-key]",
                    field("lastError").get(throwableRuntime));
        }
    }

    private static final class Harness implements InvocationHandler {
        final List<String> events = new ArrayList<>();
        final Context context = ApplicationProvider.getApplicationContext();
        final SmartisaxAgentConfig config = config();
        final Object worker;
        final List<SmartisaxAgentAction> plans = new ArrayList<>();
        final List<SmartisaxScreenCapture.AgentObservation> observations = new ArrayList<>();
        long now = 100L;
        long elapsed = 0L;
        boolean alive = true;
        boolean vision;
        boolean stopDuringSleep;
        int planIndex;
        int observationIndex;
        Throwable createProviderFailure;
        Throwable planFailure;
        Function0<?> body;
        Object runtime;

        Harness() throws Exception {
            plans.add(action("finish", "message", "done"));
            Class<?> workerType = nested("Worker");
            worker = Proxy.newProxyInstance(OWNER.getClassLoader(), new Class<?>[]{workerType},
                    (proxy, method, args) -> {
                        if ("start".equals(method.getName())) {
                            assertSame(proxy, field("worker").get(runtime));
                            events.add("worker.start");
                            return null;
                        }
                        if ("interrupt".equals(method.getName())) {
                            events.add("worker.interrupt"); return null;
                        }
                        if ("isAlive".equals(method.getName())) return alive;
                        return defaultValue(method.getReturnType());
                    });
        }

        Object runtime() throws Exception {
            Class<?> runtimeType = nested("Runtime");
            Object seam = Proxy.newProxyInstance(OWNER.getClassLoader(),
                    new Class<?>[]{runtimeType}, this);
            Constructor<?> constructor = OWNER.getDeclaredConstructor(Context.class, runtimeType);
            constructor.setAccessible(true);
            runtime = constructor.newInstance(context, seam);
            return runtime;
        }

        void runBody() throws Throwable {
            assertNotNull("worker body was not published", body);
            body.invoke();
        }

        @Override public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            String name = method.getName();
            events.add(name);
            if ("applicationContext".equals(name)) return context;
            if ("currentTimeMillis".equals(name)) return now++;
            if ("elapsedRealtime".equals(name)) return elapsed;
            if ("sleep".equals(name)) {
                elapsed += ((Number) args[0]).longValue();
                if (stopDuringSleep) {
                    stopDuringSleep = false;
                    set(runtime, "stopRequested", true);
                }
                return null;
            }
            if ("newWorker".equals(name)) { body = (Function0<?>) args[0]; return worker; }
            if ("loadConfig".equals(name)) return config;
            if ("createProvider".equals(name)) {
                if (createProviderFailure != null) throw createProviderFailure;
                return Proxy.newProxyInstance(OWNER.getClassLoader(),
                        new Class<?>[]{SmartisaxAgentProvider.class}, (p, providerMethod, values) -> {
                            if ("id".equals(providerMethod.getName())) return "mock";
                            if ("needsVision".equals(providerMethod.getName())) return vision;
                            if ("plan".equals(providerMethod.getName())) {
                                events.add("provider.plan");
                                if (planFailure != null) {
                                    Throwable failure = planFailure;
                                    planFailure = null;
                                    throw failure;
                                }
                                int index = Math.min(planIndex++, plans.size() - 1);
                                return plans.get(index);
                            }
                            return defaultValue(providerMethod.getReturnType());
                        });
            }
            if ("capture".equals(name)) {
                if (observations.isEmpty()) return observation((byte) 0);
                int index = Math.min(observationIndex++, observations.size() - 1);
                return observations.get(index);
            }
            if ("display".equals(name)) return new JSONObject().put("width", 1080).put("height", 2340);
            if ("oneStepState".equals(name)) return new JSONObject().put("oneStep", new JSONObject());
            if ("accessibilityTree".equals(name)) return new JSONObject()
                    .put("hasRoot", false).put("windows", new JSONArray()).put("nodes", new JSONArray());
            if ("input".equals(name)) return new JSONObject().put("ok", true);
            if ("oneStep".equals(name)) return new JSONObject().put("satisfied", true);
            if ("clickNode".equals(name)) return new JSONObject().put("ok", true);
            if ("displaySize".equals(name)) return new Point(1080, 2340);
            if ("accessibilitySummary".equals(name)) return new JSONObject().put("enabled", true);
            if ("accessibilityTargetSummary".equals(name)) return new JSONObject().put("count", 0);
            return defaultValue(method.getReturnType());
        }
    }

    private static final class ReflectionTargets {
        private static JSONObject reflectionSuccess() throws Exception {
            return new JSONObject().put("result", "ok");
        }

        private static JSONObject reflectionIOException() throws IOException {
            throw new IOException("reflection_io");
        }

        private static JSONObject reflectionJSONException() throws org.json.JSONException {
            throw new org.json.JSONException("reflection_json");
        }

        private static JSONObject reflectionRuntimeException() {
            throw new IllegalStateException("reflection_runtime");
        }

        private static JSONObject reflectionError() {
            throw new AssertionError("reflection_error");
        }

        private static JSONObject reflectionOtherChecked() throws Exception {
            throw new Exception("reflection_other");
        }
    }

    private static SmartisaxAgentConfig config() {
        return config("mock");
    }

    private static SmartisaxAgentConfig config(String providerId) {
        try {
            Constructor<SmartisaxAgentConfig> c = SmartisaxAgentConfig.class.getDeclaredConstructor(
                    String.class, String.class, String.class, String.class, String.class,
                    String.class, String.class);
            c.setAccessible(true);
            return c.newInstance(providerId, "secret-key", "", "http://127.0.0.1/m",
                    "http://127.0.0.1/d", "m", "d");
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private static Object provider(boolean vision, SmartisaxAgentAction action) {
        return Proxy.newProxyInstance(OWNER.getClassLoader(),
                new Class<?>[]{SmartisaxAgentProvider.class}, (proxy, method, args) -> {
                    if ("id".equals(method.getName())) return "mock";
                    if ("needsVision".equals(method.getName())) return vision;
                    if ("plan".equals(method.getName())) return action;
                    return defaultValue(method.getReturnType());
                });
    }

    private static SmartisaxAgentAction action(String type, Object... pairs) throws Exception {
        return actionWithConfidence(type, 1.0d, pairs);
    }

    private static SmartisaxAgentAction actionWithConfidence(
            String type, double confidence, Object... pairs) throws Exception {
        if ("other".equals(type)) {
            Constructor<SmartisaxAgentAction> constructor =
                    SmartisaxAgentAction.class.getDeclaredConstructor(
                            String.class, int.class, int.class, int.class, int.class,
                            int.class, int.class, int.class, String.class, String.class,
                            String.class, String.class, String.class, double.class);
            constructor.setAccessible(true);
            return constructor.newInstance(type, 0, 0, 0, 0, 0, 0, 0,
                    "", "", "", "", "", confidence);
        }
        JSONObject json = new JSONObject().put("type", type).put("confidence", confidence);
        for (int i = 0; i < pairs.length; i += 2) json.put((String) pairs[i], pairs[i + 1]);
        return SmartisaxAgentAction.fromJson(json);
    }

    private static SmartisaxScreenCapture.AgentObservation observation(byte value) {
        byte[] visual = new byte[144];
        Arrays.fill(visual, value);
        return new SmartisaxScreenCapture.AgentObservation(
                10, 20, 10, 20, 0, new byte[]{value}, visual);
    }

    private static Object legacyAllocatedRuntime() throws Exception {
        if (hasSeam()) return new Harness().runtime();
        return legacyRuntime(ApplicationProvider.getApplicationContext());
    }

    private static Object legacyRuntime(Context context) throws Exception {
        Constructor<?> constructor = OWNER.getDeclaredConstructor(Context.class);
        constructor.setAccessible(true);
        return constructor.newInstance(context);
    }

    private static Object deadLegacyWorker() throws Exception {
        if (hasSeam()) {
            Class<?> workerType = nested("Worker");
            return Proxy.newProxyInstance(OWNER.getClassLoader(), new Class<?>[]{workerType},
                    (proxy, method, args) -> "isAlive".equals(method.getName())
                            ? false : defaultValue(method.getReturnType()));
        }
        return new Thread();
    }

    private static JSONObject start(Object runtime, String goal) throws Exception {
        return (JSONObject) OWNER.getDeclaredMethod("start", String.class).invoke(runtime, goal);
    }

    private static void runLegacyLoop(
            Object runtime, String goal, SmartisaxAgentConfig runConfig) throws Throwable {
        invoke(runtime, "runLoop",
                new Class<?>[]{String.class, SmartisaxAgentConfig.class}, goal, runConfig);
    }

    private static void configureMockProvider(Context application) throws Exception {
        SmartisaxAgentConfig.save(application, new JSONObject().put("provider", "mock"));
    }

    private static void configureAutoProvider(Context application) throws Exception {
        SmartisaxAgentConfig.save(application, new JSONObject().put("provider", "auto"));
    }

    private static boolean awaitTranscriptStatus(
            Object runtime, String expected, long timeoutMs) throws Exception {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            Object lock = field("lock").get(runtime);
            synchronized (lock) {
                JSONArray transcript = (JSONArray) field("transcript").get(runtime);
                for (int i = 0; i < transcript.length(); i++) {
                    if (expected.equals(transcript.getJSONObject(i).optString("status"))) {
                        return true;
                    }
                }
            }
            Thread.sleep(10L);
        }
        return false;
    }

    private static boolean awaitThreadState(
            Thread worker, Thread.State expected, long timeoutMs) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (worker.getState() == expected) {
                return true;
            }
            Thread.sleep(10L);
        }
        return false;
    }

    private static int countStatus(Object runtime, String status) throws Exception {
        int count = 0;
        JSONArray transcript = (JSONArray) field("transcript").get(runtime);
        for (int i = 0; i < transcript.length(); i++) {
            if (status.equals(transcript.getJSONObject(i).optString("status"))) count++;
        }
        return count;
    }

    private static JSONObject invokeAndroidRuntime(String target) throws Throwable {
        Class<?> androidRuntime = nested("AndroidRuntime");
        Field instance = androidRuntime.getDeclaredField("INSTANCE");
        instance.setAccessible(true);
        Method method = androidRuntime.getDeclaredMethod(
                "invokePrivateStatic", String.class, String.class, Class[].class, Object[].class);
        method.setAccessible(true);
        try {
            return (JSONObject) method.invoke(instance.get(null), ReflectionTargets.class.getName(),
                    target, new Class<?>[0], new Object[0]);
        } catch (InvocationTargetException error) {
            throw error.getCause();
        }
    }

    private static void assertReflectionCause(
            String target, Class<? extends Throwable> type, String message) throws Throwable {
        try {
            invokeAndroidRuntime(target);
            fail("expected reflection target failure: " + target);
        } catch (Throwable failure) {
            assertEquals(type, failure.getClass());
            assertEquals(message, failure.getMessage());
        }
    }

    private static void assertBefore(List<String> events, String first, String second) {
        assertTrue("missing event " + first + ": " + events, events.contains(first));
        assertTrue("missing event " + second + ": " + events, events.contains(second));
        assertTrue(events.toString(), events.indexOf(first) < events.indexOf(second));
    }

    private static boolean hasSeam() {
        try { nested("Runtime"); return true; } catch (ClassNotFoundException ignored) { return false; }
    }

    private static Class<?> nested(String simpleName) throws ClassNotFoundException {
        return Class.forName(OWNER.getName() + "$" + simpleName);
    }

    private static Object invoke(Object target, String name, Class<?>[] types, Object... args)
            throws Throwable {
        Method method = OWNER.getDeclaredMethod(name, types);
        method.setAccessible(true);
        try {
            return method.invoke(target, args);
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw e.getCause();
        }
    }

    private static void assertPrivate(String name, Class<?>... types) throws Exception {
        assertTrue(Modifier.isPrivate(OWNER.getDeclaredMethod(name, types).getModifiers()));
    }

    private static Field field(String name) throws Exception {
        Field field = OWNER.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void set(Object target, String name, Object value) throws Exception {
        field(name).set(target, value);
    }

    private static void setStatic(String name, Object value) throws Exception {
        field(name).set(null, value);
    }

    private static List<String> declaredInstanceStateNames() {
        List<String> wanted = Arrays.asList("worker", "stopRequested", "state", "goal", "providerId",
                "lastError", "step", "startedAtMs", "updatedAtMs");
        List<String> actual = new ArrayList<>();
        for (Field field : OWNER.getDeclaredFields()) {
            if (wanted.contains(field.getName())) actual.add(field.getName());
        }
        return actual;
    }

    private static List<String> keys(JSONObject json) {
        List<String> values = new ArrayList<>();
        json.keys().forEachRemaining(values::add);
        return values;
    }

    private static List<String> strings(JSONArray array) {
        List<String> values = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) values.add(array.optString(i));
        return values;
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive()) return null;
        if (type == boolean.class) return false;
        if (type == byte.class) return (byte) 0;
        if (type == short.class) return (short) 0;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (type == float.class) return 0f;
        if (type == double.class) return 0d;
        if (type == char.class) return '\0';
        return null;
    }
}
