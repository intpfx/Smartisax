package com.smartisax.browser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import android.app.ActivityManager;
import android.content.ComponentName;
import android.content.Context;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.InputEvent;
import android.view.KeyEvent;
import android.view.MotionEvent;
import androidx.test.core.app.ApplicationProvider;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowActivityManager;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30, shadows = SmartisaxOneStepControllerCompatibilityTest.RecordingInputManagerShadow.class)
public final class SmartisaxOneStepControllerCompatibilityTest {
    private static final Context CONTEXT = ApplicationProvider.getApplicationContext();
    private static final String RUNTIME_BINARY =
            "com.smartisax.browser.SmartisaxOneStepController$Runtime";
    private static final String COMPANION_BINARY =
            "com.smartisax.browser.SmartisaxOneStepController$Companion";

    @Implements(className = "android.hardware.input.InputManager", isInAndroidSdk = false)
    public static final class RecordingInputManagerShadow {
        private static Object instance;
        private static final List<RecordedInput> INPUTS = new ArrayList<>();

        @Implementation
        protected static Object getInstance() {
            if (instance == null) {
                try {
                    @SuppressWarnings({"rawtypes", "unchecked"})
                    Class type = Class.forName("android.hardware.input.InputManager");
                    instance = Shadow.newInstanceOf(type);
                } catch (ClassNotFoundException error) {
                    throw new AssertionError(error);
                }
            }
            return instance;
        }

        @Implementation
        protected boolean injectInputEvent(InputEvent event, int mode) {
            INPUTS.add(RecordedInput.from(event, mode));
            return true;
        }

        static void reset() {
            instance = null;
            INPUTS.clear();
        }
    }

    private static final class RecordedInput {
        final int mode;
        final int action;
        final float x;
        final float y;
        final int keyCode;

        RecordedInput(int mode, int action, float x, float y, int keyCode) {
            this.mode = mode;
            this.action = action;
            this.x = x;
            this.y = y;
            this.keyCode = keyCode;
        }

        static RecordedInput from(InputEvent event, int mode) {
            if (event instanceof MotionEvent) {
                MotionEvent motion = (MotionEvent) event;
                return new RecordedInput(
                        mode, motion.getActionMasked(), motion.getX(), motion.getY(), 0);
            }
            KeyEvent key = (KeyEvent) event;
            return new RecordedInput(mode, key.getAction(), 0f, 0f, key.getKeyCode());
        }
    }

    @Before
    public void setUp() throws Exception {
        for (String key : Arrays.asList(
                "side_bar_mode", "side_bar_zoom_type", "sidebar_switch_status")) {
            Settings.Global.putString(CONTEXT.getContentResolver(), key, null);
        }
        ActivityManager manager =
                (ActivityManager) CONTEXT.getSystemService(Context.ACTIVITY_SERVICE);
        Shadows.shadowOf(manager).setTasks(new ArrayList<>());
        RecordingInputManagerShadow.reset();
        resetInputControllerReflection();
        Thread.interrupted();
    }

    @Test
    public void outerAndStaticJavaAbiStayCompatible() throws Exception {
        Class<?> owner = SmartisaxOneStepController.class;
        assertFalse(Modifier.isPublic(owner.getModifiers()));
        assertTrue(Modifier.isFinal(owner.getModifiers()));
        Constructor<?> constructor = owner.getDeclaredConstructor();
        assertTrue(Modifier.isPrivate(constructor.getModifiers()));
        assertStaticAbi("handle", JSONObject.class,
                new Class<?>[] {Context.class, String.class, JSONObject.class},
                JSONException.class, IOException.class);
        assertStaticAbi("systemStateJson", JSONObject.class,
                new Class<?>[] {Context.class}, JSONException.class);
        assertStaticAbi("stateJson", JSONObject.class,
                new Class<?>[] {Context.class}, JSONException.class);
        assertEquals(3, Arrays.stream(owner.getDeclaredMethods())
                .filter(method -> !Modifier.isPrivate(method.getModifiers())).count());
    }

    @Test
    public void stateDefaultsAndOrderedShapeStayExact() throws Exception {
        JSONObject state = SmartisaxOneStepController.stateJson(null);
        assertEquals(Arrays.asList(
                "enabled", "sideBarMode", "sideBarZoomType",
                "sidebarSwitchStatus", "visible", "side"), keys(state));
        assertFalse(state.getBoolean("enabled"));
        assertEquals(-1, state.getInt("sideBarMode"));
        assertEquals(-1, state.getInt("sideBarZoomType"));
        assertEquals(-1, state.getInt("sidebarSwitchStatus"));
        assertFalse(state.getBoolean("visible"));
        assertEquals("none", state.getString("side"));
    }

    @Test
    public void stateMatrixCoversLeftRightSwitchAndEnabled() throws Exception {
        putGlobals(1, 1, 0);
        JSONObject left = SmartisaxOneStepController.stateJson(CONTEXT);
        assertTrue(left.getBoolean("enabled"));
        assertEquals(1, left.getInt("sideBarMode"));
        assertEquals(1, left.getInt("sideBarZoomType"));
        assertEquals(0, left.getInt("sidebarSwitchStatus"));
        assertTrue(left.getBoolean("visible"));
        assertEquals("left", left.getString("side"));

        putGlobals(0, 2, 0);
        JSONObject right = SmartisaxOneStepController.stateJson(CONTEXT);
        assertFalse(right.getBoolean("enabled"));
        assertEquals(0, right.getInt("sideBarMode"));
        assertEquals(2, right.getInt("sideBarZoomType"));
        assertEquals(0, right.getInt("sidebarSwitchStatus"));
        assertTrue(right.getBoolean("visible"));
        assertEquals("right", right.getString("side"));

        putGlobals(0, 0, 1);
        JSONObject switched = SmartisaxOneStepController.stateJson(CONTEXT);
        assertEquals(0, switched.getInt("sideBarMode"));
        assertEquals(0, switched.getInt("sideBarZoomType"));
        assertEquals(1, switched.getInt("sidebarSwitchStatus"));
        assertTrue(switched.getBoolean("visible"));
        assertEquals("none", switched.getString("side"));

        putGlobals(1, 0, 0);
        JSONObject disabled = SmartisaxOneStepController.stateJson(CONTEXT);
        assertEquals(1, disabled.getInt("sideBarMode"));
        assertEquals(0, disabled.getInt("sideBarZoomType"));
        assertEquals(0, disabled.getInt("sidebarSwitchStatus"));
        assertFalse(disabled.getBoolean("visible"));
    }

    @Test
    public void systemStateOmitsUnavailableForegroundAndKeepsOneStepFirst() throws Exception {
        JSONObject system = SmartisaxOneStepController.systemStateJson(null);
        assertEquals(Arrays.asList("oneStep"), keys(system));
        assertEquals("none", system.getJSONObject("oneStep").getString("side"));
        assertFalse(system.has("foreground"));
    }

    @Test
    public void systemStateForegroundFlagsAndOrderStayExact() throws Exception {
        ActivityManager manager =
                (ActivityManager) CONTEXT.getSystemService(Context.ACTIVITY_SERVICE);
        ShadowActivityManager shadow = Shadows.shadowOf(manager);
        ActivityManager.RunningTaskInfo task = new ActivityManager.RunningTaskInfo();
        task.topActivity = new ComponentName("com.android.settings", "com.android.settings.Settings");
        shadow.setTasks(Arrays.asList(task));
        JSONObject system = SmartisaxOneStepController.systemStateJson(CONTEXT);
        assertEquals(Arrays.asList("oneStep", "foreground"), keys(system));
        JSONObject foreground = system.getJSONObject("foreground");
        assertEquals(Arrays.asList(
                "package", "class", "isSmartisaxShell", "isSettings"), keys(foreground));
        assertEquals("com.android.settings", foreground.getString("package"));
        assertEquals("com.android.settings.Settings", foreground.getString("class"));
        assertFalse(foreground.getBoolean("isSmartisaxShell"));
        assertTrue(foreground.getBoolean("isSettings"));
    }

    @Test
    public void operationSatisfiedAndFailureReasonsStayExact() throws Exception {
        JSONObject hidden = new JSONObject().put("visible", false);
        JSONObject visible = new JSONObject().put("visible", true);
        assertTrue((Boolean) invokePrivate(
                "operationSatisfied", new Class<?>[] {String.class, JSONObject.class},
                "exit", hidden));
        assertFalse((Boolean) invokePrivate(
                "operationSatisfied", new Class<?>[] {String.class, JSONObject.class},
                "exit", visible));
        assertTrue((Boolean) invokePrivate(
                "operationSatisfied", new Class<?>[] {String.class, JSONObject.class},
                null, visible));
        assertEquals("one_step_exit_still_visible", invokePrivate(
                "failureReason", new Class<?>[] {String.class, JSONObject.class},
                "exit", visible));
        assertEquals("one_step_exit_not_confirmed", invokePrivate(
                "failureReason", new Class<?>[] {String.class, JSONObject.class},
                "exit", hidden));
        assertEquals("one_step_enter_not_confirmed", invokePrivate(
                "failureReason", new Class<?>[] {String.class, JSONObject.class},
                "enter", visible));
        assertEquals("one_step_enter_not_visible", invokePrivate(
                "failureReason", new Class<?>[] {String.class, JSONObject.class},
                null, hidden));
    }

    @Test
    public void programmaticEnvelopeUsesExactModesReasonAndTransaction() throws Exception {
        JSONObject enter = (JSONObject) invokePrivate(
                "requestProgrammatic", new Class<?>[] {String.class}, "enter");
        JSONObject exit = (JSONObject) invokePrivate(
                "requestProgrammatic", new Class<?>[] {String.class}, "exit");
        assertProgrammaticPrefix(enter, 2);
        assertProgrammaticPrefix(exit, -1);
        assertTrue(enter.has("ok"));
        assertTrue(exit.has("ok"));
        assertTrue(enter.has("method") ^ enter.has("error"));
        assertTrue(exit.has("method") ^ exit.has("error"));
    }

    @Test
    public void limitKeepsNullEqualAndPrefixExact() throws Exception {
        assertEquals("", invokePrivate(
                "limit", new Class<?>[] {String.class, int.class}, null, 3));
        assertEquals("abc", invokePrivate(
                "limit", new Class<?>[] {String.class, int.class}, "abc", 3));
        assertEquals("abc", invokePrivate(
                "limit", new Class<?>[] {String.class, int.class}, "abcdef", 3));
    }

    @Test
    public void fallbackGesturesKeepBackAndRightEdgeGeometry() throws Exception {
        JSONObject exit = (JSONObject) invokePrivate(
                "fallbackGesture", new Class<?>[] {String.class, JSONObject.class},
                "exit", new JSONObject());
        assertEquals("back_key", exit.getString("fallback"));
        assertEquals(2, RecordingInputManagerShadow.INPUTS.size());
        assertEquals(KeyEvent.KEYCODE_BACK, RecordingInputManagerShadow.INPUTS.get(0).keyCode);
        assertEquals(KeyEvent.ACTION_DOWN, RecordingInputManagerShadow.INPUTS.get(0).action);
        assertEquals(KeyEvent.ACTION_UP, RecordingInputManagerShadow.INPUTS.get(1).action);

        RecordingInputManagerShadow.INPUTS.clear();
        JSONObject enter = (JSONObject) invokePrivate(
                "fallbackGesture", new Class<?>[] {String.class, JSONObject.class},
                "enter", new JSONObject().put("width", 100).put("height", 200));
        assertEquals("right_edge_swipe", enter.getString("fallback"));
        assertTrue(RecordingInputManagerShadow.INPUTS.size() >= 2);
        RecordedInput first = RecordingInputManagerShadow.INPUTS.get(0);
        RecordedInput last = RecordingInputManagerShadow.INPUTS.get(
                RecordingInputManagerShadow.INPUTS.size() - 1);
        assertEquals(MotionEvent.ACTION_DOWN, first.action);
        assertEquals(98f, first.x, 0f);
        assertEquals(144f, first.y, 0f);
        assertEquals(MotionEvent.ACTION_UP, last.action);
        assertEquals(42f, last.x, 0f);
        assertEquals(144f, last.y, 0f);
    }

    @Test
    public void waitForOperationImmediateStatesKeepZeroPolls() throws Exception {
        putGlobals(1, 2, 0);
        JSONObject entered = (JSONObject) invokePrivate(
                "waitForOperation",
                new Class<?>[] {Context.class, String.class, long.class},
                CONTEXT, "enter", 2800L);
        assertEquals(0, entered.getInt("polls"));
        assertTrue(entered.getBoolean("satisfied"));
        assertTrue(entered.getLong("waitedMs") >= 0L);

        putGlobals(1, 0, 0);
        JSONObject exited = (JSONObject) invokePrivate(
                "waitForOperation",
                new Class<?>[] {Context.class, String.class, long.class},
                CONTEXT, "exit", 1800L);
        assertEquals(0, exited.getInt("polls"));
        assertTrue(exited.getBoolean("satisfied"));
        assertTrue(exited.getLong("waitedMs") >= 0L);
    }

    @Test
    public void handleSatisfiedEnterAndExitKeepOrderedEnvelope() throws Exception {
        JSONObject hiddenExit = SmartisaxOneStepController.handle(null, "exit", null);
        assertEquals(Arrays.asList(
                "operation", "before", "programmatic", "afterProgrammatic",
                "after", "satisfied", "backend"), keys(hiddenExit));
        assertEquals("exit", hiddenExit.getString("operation"));
        assertFalse(hiddenExit.getJSONObject("before").getBoolean("visible"));
        assertEquals("none", hiddenExit.getJSONObject("before").getString("side"));
        assertEquals(0, hiddenExit.getJSONObject("afterProgrammatic").getInt("polls"));
        assertTrue(hiddenExit.getJSONObject("afterProgrammatic").getBoolean("satisfied"));
        assertTrue(hiddenExit.getBoolean("satisfied"));
        assertEquals(
                "smartisan-one-step-window-manager", hiddenExit.getString("backend"));
        assertFalse(hiddenExit.has("programmaticRetry"));
        assertFalse(hiddenExit.has("visibilityRecovery"));
        assertFalse(hiddenExit.has("fallback"));

        putGlobals(1, 2, 0);
        JSONObject nullOperation =
                SmartisaxOneStepController.handle(CONTEXT, null, null);
        assertEquals(Arrays.asList(
                "before", "programmatic", "afterProgrammatic",
                "after", "satisfied", "backend"), keys(nullOperation));
        assertFalse(nullOperation.has("operation"));
        assertTrue(nullOperation.getJSONObject("before").getBoolean("visible"));
        assertEquals("right", nullOperation.getJSONObject("before").getString("side"));
        assertEquals(2, nullOperation.getJSONObject("programmatic").getInt("mode"));
        assertEquals(0, nullOperation.getJSONObject("afterProgrammatic").getInt("polls"));
        assertTrue(nullOperation.getJSONObject("afterProgrammatic").getBoolean("satisfied"));
        assertTrue(nullOperation.getJSONObject("after").getBoolean("visible"));
        assertEquals("right", nullOperation.getJSONObject("after").getString("side"));
        assertTrue(nullOperation.getBoolean("satisfied"));
        assertEquals(
                "smartisan-one-step-window-manager", nullOperation.getString("backend"));
        assertFalse(nullOperation.has("programmaticRetry"));
        assertFalse(nullOperation.has("visibilityRecovery"));
        assertFalse(nullOperation.has("fallback"));

        putGlobals(1, 2, 0);
        JSONObject enter = SmartisaxOneStepController.handle(
                CONTEXT, "enter", new JSONObject().put("width", 1080).put("height", 2340));
        assertEquals(Arrays.asList(
                "operation", "before", "programmatic", "afterProgrammatic",
                "after", "satisfied", "backend"), keys(enter));
        assertTrue(enter.getBoolean("satisfied"));
        assertEquals("smartisan-one-step-window-manager", enter.getString("backend"));
        assertFalse(enter.has("programmaticRetry"));
        assertFalse(enter.has("visibilityRecovery"));
        assertFalse(enter.has("fallback"));

        putGlobals(1, 0, 0);
        JSONObject exit = SmartisaxOneStepController.handle(
                CONTEXT, "exit", new JSONObject().put("width", 1080).put("height", 2340));
        assertEquals(Arrays.asList(
                "operation", "before", "programmatic", "afterProgrammatic",
                "after", "satisfied", "backend"), keys(exit));
        assertTrue(exit.getBoolean("satisfied"));
    }

    @Test
    public void sleepRestoresInterruptAndSafeInputNormalizesFailure() throws Exception {
        Thread.currentThread().interrupt();
        try {
            invokePrivate("sleepQuietly", new Class<?>[] {long.class}, -1L);
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
        JSONObject error = (JSONObject) invokePrivate(
                "safeInput", new Class<?>[] {JSONObject.class}, new Object[] {null});
        assertEquals(Arrays.asList("ok", "error"), keys(error));
        assertFalse(error.getBoolean("ok"));
        assertEquals("NullPointerException:", error.getString("error"));
    }

    private static void assertStaticAbi(
            String name, Class<?> returnType, Class<?>[] parameters, Class<?>... exceptions)
            throws Exception {
        Method method = SmartisaxOneStepController.class.getDeclaredMethod(name, parameters);
        assertTrue(Modifier.isStatic(method.getModifiers()));
        assertEquals(returnType, method.getReturnType());
        assertEquals(Arrays.asList(exceptions), Arrays.asList(method.getExceptionTypes()));
    }

    private static void assertProgrammaticPrefix(JSONObject json, int mode) throws Exception {
        List<String> names = keys(json);
        assertTrue(names.size() == 5);
        assertEquals(Arrays.asList("mode", "reason", "transactCode"),
                names.subList(0, 3));
        assertEquals(mode, json.getInt("mode"));
        assertEquals(0, json.getInt("reason"));
        assertEquals(2001, json.getInt("transactCode"));
    }

    private static Object invokePrivate(String name, Class<?>[] parameters, Object... args)
            throws Exception {
        Method method = SmartisaxOneStepController.class.getDeclaredMethod(name, parameters);
        method.setAccessible(true);
        try {
            return method.invoke(null, args);
        } catch (InvocationTargetException error) {
            Throwable cause = error.getCause();
            if (cause instanceof Exception) throw (Exception) cause;
            throw error;
        }
    }

    private static List<String> keys(JSONObject json) {
        List<String> result = new ArrayList<>();
        Iterator<String> iterator = json.keys();
        while (iterator.hasNext()) result.add(iterator.next());
        return result;
    }

    private static void putGlobals(int enabled, int zoomType, int switchStatus) {
        Settings.Global.putInt(CONTEXT.getContentResolver(), "side_bar_mode", enabled);
        Settings.Global.putInt(CONTEXT.getContentResolver(), "side_bar_zoom_type", zoomType);
        Settings.Global.putInt(
                CONTEXT.getContentResolver(), "sidebar_switch_status", switchStatus);
    }

    private static void resetInputControllerReflection() throws Exception {
        for (String name : Arrays.asList("inputManagerInstance", "injectInputEventMethod")) {
            Field field;
            try {
                field = SmartisaxInputController.class.getDeclaredField(name);
            } catch (NoSuchFieldException missingOuter) {
                Class<?> companion = Class.forName(
                        "com.smartisax.browser.SmartisaxInputController$Companion");
                field = companion.getDeclaredField(name);
            }
            field.setAccessible(true);
            field.set(null, null);
        }
    }

    @Test
    public void seamStateValuesPreserveMatrixAndOrder() throws Exception {
        RuntimeScript script = new RuntimeScript().state(1, 1, 0).state(0, 2, 0);
        Object runtime = script.proxy();
        JSONObject left = invokeCompanionJson(
                "stateJsonWithRuntime",
                new Class<?>[] {Context.class, runtimeType()},
                null, runtime);
        JSONObject right = invokeCompanionJson(
                "stateJsonWithRuntime",
                new Class<?>[] {Context.class, runtimeType()},
                null, runtime);
        assertEquals(Arrays.asList(
                "enabled", "sideBarMode", "sideBarZoomType",
                "sidebarSwitchStatus", "visible", "side"), keys(left));
        assertTrue(left.getBoolean("enabled"));
        assertEquals("left", left.getString("side"));
        assertFalse(right.getBoolean("enabled"));
        assertEquals("right", right.getString("side"));
    }

    @Test
    public void seamSystemStateIncludesAndOmitsForeground() throws Exception {
        RuntimeScript emptyScript = new RuntimeScript().state(-1, -1, -1);
        JSONObject empty = invokeCompanionJson(
                "systemStateJsonWithRuntime",
                new Class<?>[] {Context.class, runtimeType()},
                null, emptyScript.proxy());
        assertEquals(Arrays.asList("oneStep"), keys(empty));

        RuntimeScript foregroundScript = new RuntimeScript().state(1, 2, 0);
        foregroundScript.foreground = new JSONObject()
                .put("package", "com.android.settings")
                .put("class", "com.android.settings.Settings")
                .put("isSmartisaxShell", false)
                .put("isSettings", true);
        JSONObject present = invokeCompanionJson(
                "systemStateJsonWithRuntime",
                new Class<?>[] {Context.class, runtimeType()},
                null, foregroundScript.proxy());
        assertEquals(Arrays.asList("oneStep", "foreground"), keys(present));
        assertEquals("com.android.settings",
                present.getJSONObject("foreground").getString("package"));
    }

    @Test
    public void seamWaitPollsUntilSatisfiedWithExactTiming() throws Exception {
        RuntimeScript script = new RuntimeScript()
                .state(1, 0, 0)
                .state(1, 0, 0)
                .state(1, 2, 0)
                .time(100L).time(100L).time(220L).time(340L);
        JSONObject result = invokeCompanionJson(
                "waitForOperation",
                new Class<?>[] {Context.class, String.class, long.class, runtimeType()},
                null, "enter", 500L, script.proxy());
        assertEquals(2, result.getInt("polls"));
        assertEquals(240L, result.getLong("waitedMs"));
        assertTrue(result.getBoolean("satisfied"));
        assertEquals(Arrays.asList(120L, 120L), script.sleeps);
    }

    @Test
    public void seamHandleStopsAfterProgrammaticSuccess() throws Exception {
        RuntimeScript script = new RuntimeScript()
                .state(1, 0, 0)
                .state(1, 2, 0)
                .state(1, 2, 0)
                .time(100L).time(100L);
        JSONObject result = invokeCompanionJson(
                "handleWithRuntime",
                new Class<?>[] {
                    Context.class, String.class, JSONObject.class, runtimeType()
                },
                null, "enter", new JSONObject().put("width", 1080).put("height", 2340),
                script.proxy());
        assertEquals(Arrays.asList(
                "operation", "before", "programmatic", "afterProgrammatic",
                "after", "satisfied", "backend"), keys(result));
        assertEquals(Arrays.asList("enter"), script.requests);
        assertTrue(script.inputs.isEmpty());
        assertTrue(script.sleeps.isEmpty());
        assertTrue(result.getBoolean("satisfied"));

        BinderParcelScript success = new BinderParcelScript();
        JSONObject successfulRequest = invokeCompanionJson(
                "requestProgrammaticWithRuntime",
                new Class<?>[] {String.class, binderParcelRuntimeType()},
                "enter", success.proxy());
        assertEquals(Arrays.asList(
                "mode", "reason", "transactCode", "ok", "method"),
                keys(successfulRequest));
        assertTrue(successfulRequest.getBoolean("ok"));
        assertEquals(
                "IWindowManager.transact(2001)", successfulRequest.getString("method"));
        assertEquals(Arrays.asList(
                "service",
                "obtain:data",
                "obtain:reply",
                "token:data:android.view.IWindowManager",
                "int:data:2",
                "int:data:0",
                "transact:2001:0:data:reply",
                "readException:reply",
                "recycle:reply",
                "recycle:data"), success.events);

        BinderParcelScript falseResult = new BinderParcelScript();
        falseResult.transactResult = false;
        JSONObject falseRequest = invokeCompanionJson(
                "requestProgrammaticWithRuntime",
                new Class<?>[] {String.class, binderParcelRuntimeType()},
                "enter", falseResult.proxy());
        assertEquals(Arrays.asList(
                "mode", "reason", "transactCode", "ok", "method"),
                keys(falseRequest));
        assertFalse(falseRequest.getBoolean("ok"));
        assertEquals(
                "IWindowManager.transact(2001)", falseRequest.getString("method"));
        assertEquals(success.events, falseResult.events);

        BinderParcelScript throwing = new BinderParcelScript();
        throwing.readFailure = new IllegalStateException("reply_failed");
        JSONObject failedRequest = invokeCompanionJson(
                "requestProgrammaticWithRuntime",
                new Class<?>[] {String.class, binderParcelRuntimeType()},
                "exit", throwing.proxy());
        assertEquals(Arrays.asList(
                "mode", "reason", "transactCode", "ok", "error"),
                keys(failedRequest));
        assertEquals(-1, failedRequest.getInt("mode"));
        assertFalse(failedRequest.getBoolean("ok"));
        assertEquals("IllegalStateException:reply_failed", failedRequest.getString("error"));
        assertEquals(Arrays.asList(
                "service",
                "obtain:data",
                "obtain:reply",
                "token:data:android.view.IWindowManager",
                "int:data:-1",
                "int:data:0",
                "transact:2001:0:data:reply",
                "readException:reply",
                "recycle:reply",
                "recycle:data"), throwing.events);
    }

    @Test
    public void seamHandleRetriesBeforeRecovery() throws Exception {
        RuntimeScript script = new RuntimeScript()
                .state(1, 0, 0)
                .state(1, 0, 0)
                .state(1, 2, 0)
                .state(1, 2, 0)
                .time(0L).time(2800L).time(2800L)
                .time(2800L).time(2800L);
        JSONObject result = invokeCompanionJson(
                "handleWithRuntime",
                new Class<?>[] {
                    Context.class, String.class, JSONObject.class, runtimeType()
                },
                null, "enter", new JSONObject().put("width", 1080).put("height", 2340),
                script.proxy());
        assertEquals(Arrays.asList("enter", "enter"), script.requests);
        assertEquals(Arrays.asList(
                "operation", "before", "programmatic", "afterProgrammatic",
                "programmaticRetry", "afterRetry", "after", "satisfied", "backend"),
                keys(result));
        assertEquals(2800L, result.getJSONObject("afterProgrammatic").getLong("waitedMs"));
        assertEquals(0L, result.getJSONObject("afterRetry").getLong("waitedMs"));
        assertTrue(result.has("programmaticRetry"));
        assertTrue(result.has("afterRetry"));
        assertFalse(result.has("visibilityRecovery"));
        assertFalse(result.has("fallback"));
        assertFalse(result.has("afterFallback"));
        assertFalse(result.has("failureReason"));
        assertTrue(result.getBoolean("satisfied"));
        assertEquals("smartisan-one-step-window-manager", result.getString("backend"));
    }

    @Test
    public void seamRecoveryRunsHomeExitEnterInOrder() throws Exception {
        RuntimeScript script = new RuntimeScript()
                .state(1, 0, 0)
                .state(1, 0, 0)
                .state(1, 0, 0)
                .state(1, 0, 0)
                .state(1, 2, 0)
                .state(1, 0, 0)
                .state(1, 0, 0)
                .state(1, 2, 0)
                .state(1, 2, 0)
                .time(0L).time(2800L).time(2800L)
                .time(3000L).time(4800L).time(4800L)
                .time(5000L).time(5999L).time(6120L)
                .time(7000L).time(9999L).time(10120L);
        JSONObject result = invokeCompanionJson(
                "handleWithRuntime",
                new Class<?>[] {
                    Context.class, String.class, JSONObject.class, runtimeType()
                },
                null, "enter", new JSONObject().put("width", 1080).put("height", 2340),
                script.proxy());
        assertEquals(Arrays.asList(
                "operation", "before", "programmatic", "afterProgrammatic",
                "programmaticRetry", "afterRetry", "visibilityRecovery",
                "after", "satisfied", "backend"), keys(result));
        JSONObject recovery = result.getJSONObject("visibilityRecovery");
        assertEquals(Arrays.asList(
                "strategy", "home", "afterHome", "exit",
                "afterExit", "enter", "afterEnter"), keys(recovery));
        assertEquals("one_step_visibility_recovery_home_exit_enter",
                recovery.getString("strategy"));
        assertEquals(1, recovery.getJSONObject("afterExit").getInt("polls"));
        assertEquals(1120L, recovery.getJSONObject("afterExit").getLong("waitedMs"));
        assertEquals(1, recovery.getJSONObject("afterEnter").getInt("polls"));
        assertEquals(3120L, recovery.getJSONObject("afterEnter").getLong("waitedMs"));
        assertEquals(Arrays.asList(650L, 120L, 120L), script.sleeps);
        assertEquals(Arrays.asList("enter", "enter", "exit", "enter"), script.requests);
        assertEquals(Arrays.asList(
                "request:enter", "request:enter", "input:key:HOME", "sleep:650",
                "request:exit", "sleep:120", "request:enter", "sleep:120"),
                script.events);
        assertEquals(1, script.inputs.size());
        assertEquals("key", script.inputs.get(0).getString("type"));
        assertEquals("HOME", script.inputs.get(0).getString("key"));
        assertFalse(script.inputs.get(0).getBoolean("marker"));
        assertFalse(result.has("fallback"));
        assertFalse(result.has("afterFallback"));
        assertFalse(result.has("failureReason"));
        assertTrue(result.getBoolean("satisfied"));
        assertEquals("smartisan-one-step-window-manager", result.getString("backend"));
    }

    @Test
    public void seamEnterFallbackUsesClampedRightEdgeSwipe() throws Exception {
        RuntimeScript script = new RuntimeScript()
                .state(1, 0, 0)
                .state(1, 0, 0)
                .state(1, 0, 0)
                .state(1, 0, 0)
                .state(1, 0, 0)
                .state(1, 0, 0)
                .state(1, 0, 0)
                .state(1, 0, 0)
                .state(1, 0, 0)
                .time(0L).time(2800L).time(2800L)
                .time(3000L).time(4800L).time(4800L)
                .time(5000L).time(5000L)
                .time(6000L).time(9000L).time(9000L)
                .time(10000L).time(11399L).time(11400L).time(11400L);
        JSONObject result = invokeCompanionJson(
                "handleWithRuntime",
                new Class<?>[] {
                    Context.class, String.class, JSONObject.class, runtimeType()
                },
                null, "enter", new JSONObject().put("width", 0).put("height", -4),
                script.proxy());
        assertEquals(Arrays.asList(
                "operation", "before", "programmatic", "afterProgrammatic",
                "programmaticRetry", "afterRetry", "visibilityRecovery",
                "fallback", "afterFallback", "after", "satisfied",
                "failureReason", "backend"), keys(result));
        assertEquals("right_edge_swipe",
                result.getJSONObject("fallback").getString("fallback"));
        assertEquals(2, script.inputs.size());
        assertEquals("HOME", script.inputs.get(0).getString("key"));
        JSONObject body = script.inputs.get(1);
        assertEquals(Arrays.asList(
                "type", "x1", "y1", "x2", "y2", "duration", "marker"), keys(body));
        assertEquals("swipe", body.getString("type"));
        assertEquals(0, body.getInt("x1"));
        assertEquals(0, body.getInt("y1"));
        assertEquals(0, body.getInt("x2"));
        assertEquals(0, body.getInt("y2"));
        assertEquals(360, body.getInt("duration"));
        assertFalse(body.getBoolean("marker"));
        JSONObject afterFallback = result.getJSONObject("afterFallback");
        assertEquals(1, afterFallback.getInt("polls"));
        assertEquals(1400L, afterFallback.getLong("waitedMs"));
        assertFalse(afterFallback.getBoolean("satisfied"));
        assertFalse(result.getBoolean("satisfied"));
        assertEquals("one_step_enter_not_visible", result.getString("failureReason"));
        assertEquals("smartisan-one-step-window-manager", result.getString("backend"));
        assertEquals(Arrays.asList("enter", "enter", "exit", "enter"), script.requests);
        assertEquals(Arrays.asList(650L, 120L), script.sleeps);
    }

    @Test
    public void seamExitFallbackUsesBackKey() throws Exception {
        RuntimeScript script = new RuntimeScript()
                .state(1, 2, 0)
                .state(1, 2, 0)
                .state(1, 2, 0)
                .state(1, 2, 0)
                .state(1, 2, 0)
                .time(0L).time(2800L).time(2800L)
                .time(3000L).time(4800L).time(4800L)
                .time(5000L).time(6400L).time(6400L);
        JSONObject result = invokeCompanionJson(
                "handleWithRuntime",
                new Class<?>[] {
                    Context.class, String.class, JSONObject.class, runtimeType()
                },
                null, "exit", null, script.proxy());
        assertEquals(Arrays.asList(
                "operation", "before", "programmatic", "afterProgrammatic",
                "programmaticRetry", "afterRetry", "fallback",
                "afterFallback", "after", "satisfied", "failureReason", "backend"),
                keys(result));
        assertEquals("back_key", result.getJSONObject("fallback").getString("fallback"));
        assertEquals(1, script.inputs.size());
        JSONObject body = script.inputs.get(0);
        assertEquals(Arrays.asList("type", "key", "marker"), keys(body));
        assertEquals("key", body.getString("type"));
        assertEquals("BACK", body.getString("key"));
        assertFalse(body.getBoolean("marker"));
        assertEquals(1400L, result.getJSONObject("afterFallback").getLong("waitedMs"));
        assertEquals(0, result.getJSONObject("afterFallback").getInt("polls"));
        assertFalse(result.getBoolean("satisfied"));
        assertEquals("one_step_exit_still_visible", result.getString("failureReason"));
        assertFalse(result.has("visibilityRecovery"));
        assertEquals("smartisan-one-step-window-manager", result.getString("backend"));
    }

    @Test
    public void seamSafeInputNormalizesAndTruncatesException() throws Throwable {
        RuntimeScript script = new RuntimeScript();
        script.inputFailure = new IllegalArgumentException(repeat("x", 125));
        JSONObject result = invokeCompanionJson(
                "safeInput",
                new Class<?>[] {JSONObject.class, runtimeType()},
                new JSONObject().put("type", "key"), script.proxy());
        assertEquals(Arrays.asList("ok", "error"), keys(result));
        assertFalse(result.getBoolean("ok"));
        assertEquals(
                "IllegalArgumentException:" + repeat("x", 120),
                result.getString("error"));

        for (Throwable cause : Arrays.asList(
                new IOException("io"),
                new JSONException("json"),
                new IllegalStateException("runtime"),
                new AssertionError("fatal"))) {
            Throwable thrown = invokeInputFailure(new InvocationTargetException(cause));
            assertTrue(thrown == cause);
            assertEquals(cause.getMessage(), thrown.getMessage());
            assertEquals(cause.getCause(), thrown.getCause());
        }

        Exception checked = new Exception("checked");
        Throwable unknown = invokeInputFailure(new InvocationTargetException(checked));
        assertTrue(unknown instanceof IOException);
        assertEquals("input_controller_invoke_failed", unknown.getMessage());
        assertTrue(unknown.getCause() == checked);

        NoSuchMethodException reflective = new NoSuchMethodException("missing");
        Throwable reflection = invokeInputFailure(reflective);
        assertTrue(reflection instanceof IOException);
        assertEquals("input_controller_reflection_failed", reflection.getMessage());
        assertTrue(reflection.getCause() == reflective);

        RuntimeScript fatalScript = new RuntimeScript();
        AssertionError fatal = new AssertionError("safe_input_must_not_catch_error");
        fatalScript.inputFailure = fatal;
        Throwable escaped = invokeCompanionFailure(
                "safeInput",
                new Class<?>[] {JSONObject.class, runtimeType()},
                new JSONObject().put("type", "key"), fatalScript.proxy());
        assertTrue(escaped == fatal);
    }

    @Test
    public void seamForegroundBuildsExactFlags() throws Exception {
        JSONObject shell = invokeCompanionJson(
                "foregroundFromTop",
                new Class<?>[] {ComponentName.class},
                new ComponentName(
                        "com.smartisax.browser",
                        "com.smartisax.browser.ShellActivity"));
        assertEquals(Arrays.asList(
                "package", "class", "isSmartisaxShell", "isSettings"), keys(shell));
        assertTrue(shell.getBoolean("isSmartisaxShell"));
        assertFalse(shell.getBoolean("isSettings"));

        JSONObject settings = invokeCompanionJson(
                "foregroundFromTop",
                new Class<?>[] {ComponentName.class},
                new ComponentName(
                        "com.android.settings",
                        "com.android.settings.Settings"));
        assertFalse(settings.getBoolean("isSmartisaxShell"));
        assertTrue(settings.getBoolean("isSettings"));
        assertEquals(0, invokeCompanionJson(
                "foregroundFromTop",
                new Class<?>[] {ComponentName.class},
                new Object[] {null}).length());
    }

    private static final class RuntimeScript {
        final Queue<int[]> states = new ArrayDeque<>();
        final Queue<Long> times = new ArrayDeque<>();
        final List<Long> sleeps = new ArrayList<>();
        final List<String> requests = new ArrayList<>();
        final List<JSONObject> inputs = new ArrayList<>();
        final List<String> events = new ArrayList<>();
        JSONObject foreground = new JSONObject();
        Throwable inputFailure;
        private int[] activeState;
        private int activeStateIndex = 3;
        private long lastTime;

        RuntimeScript state(int enabled, int zoomType, int switchStatus) {
            states.add(new int[] {enabled, zoomType, switchStatus});
            return this;
        }

        RuntimeScript time(long value) {
            times.add(value);
            return this;
        }

        Object proxy() throws Exception {
            Class<?> type = runtimeType();
            return Proxy.newProxyInstance(
                    type.getClassLoader(),
                    new Class<?>[] {type},
                    (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "globalInt":
                                return nextGlobal((String) args[1], (Integer) args[2]);
                            case "request":
                                requests.add((String) args[0]);
                                events.add("request:" + args[0]);
                                return new JSONObject()
                                        .put("mode", "exit".equals(args[0]) ? -1 : 2)
                                        .put("reason", 0)
                                        .put("transactCode", 2001)
                                        .put("ok", true);
                            case "input":
                                if (inputFailure != null) throw inputFailure;
                                JSONObject input = new JSONObject(((JSONObject) args[0]).toString());
                                inputs.add(input);
                                events.add("input:" + input.getString("type") + ":" +
                                        input.optString("key", ""));
                                return new JSONObject().put("ok", true);
                            case "now":
                                if (times.isEmpty()) {
                                    throw new AssertionError("missing scripted time");
                                }
                                lastTime = times.remove();
                                return lastTime;
                            case "sleep":
                                sleeps.add((Long) args[0]);
                                events.add("sleep:" + args[0]);
                                return null;
                            case "foreground":
                                return new JSONObject(foreground.toString());
                            case "toString":
                                return "RuntimeScript";
                            case "hashCode":
                                return System.identityHashCode(proxy);
                            case "equals":
                                return proxy == args[0];
                            default:
                                throw new AssertionError("unexpected runtime method " + method);
                        }
                    });
        }

        private int nextGlobal(String key, int fallback) {
            if (activeStateIndex >= 3) {
                activeState = states.poll();
                activeStateIndex = 0;
            }
            if (activeState == null) {
                throw new AssertionError("missing scripted state for " + key);
            }
            String expected = Arrays.asList(
                    "side_bar_mode", "side_bar_zoom_type", "sidebar_switch_status"
            ).get(activeStateIndex);
            assertEquals(expected, key);
            return activeState[activeStateIndex++];
        }
    }

    private static final class BinderParcelScript {
        final List<String> events = new ArrayList<>();
        final Object data = new Object();
        final Object reply = new Object();
        final android.os.IBinder binder = (android.os.IBinder) Proxy.newProxyInstance(
                SmartisaxOneStepControllerCompatibilityTest.class.getClassLoader(),
                new Class<?>[] {android.os.IBinder.class},
                (proxy, method, args) -> {
                    if ("toString".equals(method.getName())) return "BinderScript";
                    if ("hashCode".equals(method.getName())) {
                        return System.identityHashCode(proxy);
                    }
                    if ("equals".equals(method.getName())) return proxy == args[0];
                    throw new AssertionError("unexpected binder method " + method);
                });
        final android.os.IInterface service = () -> binder;
        boolean transactResult = true;
        RuntimeException readFailure;
        private int parcels;

        Object proxy() throws Exception {
            Class<?> type = binderParcelRuntimeType();
            return Proxy.newProxyInstance(
                    type.getClassLoader(),
                    new Class<?>[] {type},
                    (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "windowManagerService":
                                events.add("service");
                                return service;
                            case "obtainParcel":
                                if (parcels++ == 0) {
                                    events.add("obtain:data");
                                    return data;
                                }
                                events.add("obtain:reply");
                                return reply;
                            case "writeInterfaceToken":
                                assertTrue(args[0] == data);
                                events.add("token:data:" + args[1]);
                                return null;
                            case "writeInt":
                                assertTrue(args[0] == data);
                                events.add("int:data:" + args[1]);
                                return null;
                            case "transact":
                                assertTrue(args[0] == binder);
                                assertTrue(args[3] == reply);
                                events.add("transact:" + args[1] + ":" + args[4] +
                                        ":data:reply");
                                return transactResult;
                            case "readException":
                                assertTrue(args[0] == reply);
                                events.add("readException:reply");
                                if (readFailure != null) throw readFailure;
                                return null;
                            case "recycle":
                                events.add("recycle:" + (args[0] == reply ? "reply" : "data"));
                                return null;
                            case "toString":
                                return "BinderParcelScript";
                            case "hashCode":
                                return System.identityHashCode(proxy);
                            case "equals":
                                return proxy == args[0];
                            default:
                                throw new AssertionError(
                                        "unexpected binder/parcel method " + method);
                        }
                    });
        }
    }

    private static final class InputInvokerScript {
        private final Throwable failure;

        InputInvokerScript(Throwable failure) {
            this.failure = failure;
        }

        Object proxy() throws Exception {
            Class<?> type = inputInvokerType();
            return Proxy.newProxyInstance(
                    type.getClassLoader(),
                    new Class<?>[] {type},
                    (proxy, method, args) -> {
                        if ("invoke".equals(method.getName())) throw failure;
                        if ("toString".equals(method.getName())) return "InputInvokerScript";
                        if ("hashCode".equals(method.getName())) {
                            return System.identityHashCode(proxy);
                        }
                        if ("equals".equals(method.getName())) return proxy == args[0];
                        throw new AssertionError("unexpected input invoker method " + method);
                    });
        }
    }

    private static Class<?> runtimeType() throws Exception {
        return Class.forName(RUNTIME_BINARY);
    }

    private static Class<?> binderParcelRuntimeType() throws Exception {
        return Class.forName(
                "com.smartisax.browser.SmartisaxOneStepController$BinderParcelRuntime");
    }

    private static Class<?> inputInvokerType() throws Exception {
        return Class.forName(
                "com.smartisax.browser.SmartisaxOneStepController$InputInvoker");
    }

    private static JSONObject invokeCompanionJson(
            String name, Class<?>[] parameters, Object... args) throws Exception {
        try {
            return (JSONObject) invokeCompanionRaw(name, parameters, args);
        } catch (Exception error) {
            throw error;
        } catch (Error error) {
            throw error;
        } catch (Throwable error) {
            throw new AssertionError(error);
        }
    }

    private static Object invokeCompanionRaw(
            String name, Class<?>[] parameters, Object... args) throws Throwable {
        Class<?> companionType = Class.forName(COMPANION_BINARY);
        Field companionField = SmartisaxOneStepController.class.getDeclaredField("Companion");
        companionField.setAccessible(true);
        Object companion = companionField.get(null);
        Method method = companionType.getDeclaredMethod(name, parameters);
        method.setAccessible(true);
        try {
            return method.invoke(companion, args);
        } catch (InvocationTargetException error) {
            throw error.getCause();
        }
    }

    private static Throwable invokeInputFailure(Throwable invokerFailure) throws Exception {
        try {
            invokeCompanionRaw(
                    "invokeInput",
                    new Class<?>[] {JSONObject.class, inputInvokerType()},
                    new JSONObject().put("type", "key"),
                    new InputInvokerScript(invokerFailure).proxy());
        } catch (Throwable thrown) {
            return thrown;
        }
        throw new AssertionError("invokeInput unexpectedly returned");
    }

    private static Throwable invokeCompanionFailure(
            String name, Class<?>[] parameters, Object... args) throws Exception {
        try {
            invokeCompanionRaw(name, parameters, args);
        } catch (Throwable thrown) {
            return thrown;
        }
        throw new AssertionError(name + " unexpectedly returned");
    }

    private static String repeat(String value, int count) {
        StringBuilder result = new StringBuilder(value.length() * count);
        for (int index = 0; index < count; index++) result.append(value);
        return result.toString();
    }
}
