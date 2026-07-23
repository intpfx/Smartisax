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

    // Task 2 appends exactly ten @Test methods and their private reflection fixture here.
}
