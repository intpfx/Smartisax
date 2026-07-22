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
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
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
    private static final long OBSERVER_TIMEOUT_SECONDS = 5;
    private static final long HOLDER_TIMEOUT_SECONDS = 30;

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
            awaitRelease(releaseGetInstance);
            if (getInstanceFailure != null) throw getInstanceFailure;
            if (instance == null) instance = newInputManager();
            return instance;
        }

        @Implementation
        protected boolean injectInputEvent(InputEvent event, int mode) {
            EVENTS.add(RecordedEvent.capture(event, mode));
            signal(injectEntered);
            awaitRelease(releaseInject);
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

        private static void awaitRelease(CountDownLatch latch) {
            if (latch == null) return;
            try {
                if (!latch.await(HOLDER_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                    fail("timed out waiting for test release latch");
                }
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                throw new AssertionError(error);
            }
        }

        private static void reset() {
            release(releaseGetInstance);
            release(releaseInject);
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
                        motion.getX(), motion.getY(), motion.getSource(), displayId(motion),
                        motion.getDeviceId(), motion.getMetaState(), motion.getButtonState(),
                        motion.getEdgeFlags(), motion.getFlags(), motion.getPointerCount(),
                        motion.getPointerId(0), motion.getPressure(), motion.getSize(),
                        motion.getXPrecision(), motion.getYPrecision(), 0, 0, 0);
            }
            KeyEvent key = (KeyEvent) event;
            return new RecordedEvent(
                    mode, key.getAction(), key.getDownTime(), key.getEventTime(), 0f, 0f,
                    key.getSource(), displayId(key), key.getDeviceId(), key.getMetaState(),
                    0, 0, key.getFlags(), 0, 0, 0f, 0f, 0f, 0f, key.getKeyCode(),
                    key.getScanCode(), key.getRepeatCount());
        }

        private static int displayId(InputEvent event) {
            try {
                Method method = InputEvent.class.getDeclaredMethod("getDisplayId");
                method.setAccessible(true);
                return (Integer) method.invoke(event);
            } catch (ReflectiveOperationException error) {
                throw new AssertionError(error);
            }
        }
    }

    private long markerGeneration;

    @Before
    public void setUp() throws Exception {
        RecordingInputManagerShadow.reset();
        resetControllerState();
        markerGeneration = SmartisaxTouchMarker.statusJson().getLong("generation");
    }

    @After
    public void tearDown() {
        release(RecordingInputManagerShadow.releaseGetInstance);
        release(RecordingInputManagerShadow.releaseInject);
        RecordingInputManagerShadow.releaseGetInstance = null;
        RecordingInputManagerShadow.releaseInject = null;
    }

    @Test
    public void staticJavaHandleAbiAndPrivateConstructionStayCompatible() throws Exception {
        Class<?> type = SmartisaxInputController.class;
        assertFalse(Modifier.isPublic(type.getModifiers()));
        assertTrue(Modifier.isFinal(type.getModifiers()));
        Constructor<?> constructor = type.getDeclaredConstructor();
        assertTrue(Modifier.isPrivate(constructor.getModifiers()));
        Method handle = type.getDeclaredMethod("handle", JSONObject.class);
        assertTrue(Modifier.isStatic(handle.getModifiers()));
        assertEquals(JSONObject.class, handle.getReturnType());
        assertEquals(Arrays.asList(IOException.class, JSONException.class),
                Arrays.asList(handle.getExceptionTypes()));
        assertEquals(1, Arrays.stream(type.getDeclaredMethods())
                .filter(method -> method.getName().equals("handle")).count());
        assertThrows(NoSuchFieldException.class, () -> type.getDeclaredField("INSTANCE"));
        for (String name : stateFieldNames()) {
            Field field = controllerField(name);
            assertTrue(name, Modifier.isStatic(field.getModifiers()));
        }
        assertTrue(Modifier.isVolatile(controllerField(
                "lastInjectedMotionEventTimeUptimeMs").getModifiers()));
        assertThrows(NullPointerException.class, () -> SmartisaxInputController.handle(null));
        assertEquals(0, events().size());
        assertEquals(markerGeneration, currentMarkerGeneration());
    }

    @Test
    public void tapClampsCoordinatesAndReturnsExactOrderedAck() throws Exception {
        JSONObject result = call(new JSONObject().put("type", "tap").put("x", -9)
                .put("y", 10001).put("marker", false).put("markerStatus", true)
                .put("seq", 7).put("clientElapsedMs", 4.5));
        assertEquals(2, events().size());
        RecordedEvent down = events().get(0);
        RecordedEvent up = events().get(1);
        assertMotion(down, MotionEvent.ACTION_DOWN, 0, 10000);
        assertMotion(up, MotionEvent.ACTION_UP, 0, 10000);
        assertEquals(down.downTime, up.downTime);
        assertEquals(down.eventTime + 40, up.eventTime);
        assertEquals(up.eventTime, result.getLong("lastMotionEventTimeUptimeMs"));
        assertEquals(Arrays.asList("ok", "type", "requestType", "backend", "transport", "stream",
                "eventTimeMode", "injectedEvents", "lastMotionEventTimeUptimeMs",
                "inputReceiveElapsedMs", "injectionDoneElapsedMs", "injectionElapsedMs",
                "seq", "clientElapsedMs", "marker"), keys(result));
        assertEquals("legacy-gesture", result.getString("stream"));
        assertEquals(7L, result.getLong("seq"));
        assertEquals(4.5, result.getDouble("clientElapsedMs"), 0.0);
        assertExactTapAck(result);
        clearEvents();
        JSONObject strings = call(new JSONObject().put("type", "tap").put("x", "12")
                .put("y", 12.9).put("seq", "9").put("clientElapsedMs", "4.5")
                .put("marker", false));
        assertEquals(12f, events().get(0).x, 0f);
        assertEquals(12f, events().get(0).y, 0f);
        assertEquals(9L, strings.getLong("seq"));
        assertEquals(4.5, strings.getDouble("clientElapsedMs"), 0.0d);
        clearEvents();
        call(new JSONObject().put("type", "tap").put("x", "bad").put("y", 1)
                .put("marker", false));
        assertEquals(0f, events().get(0).x, 0f);
    }

    @Test
    public void swipeClampsDurationInterpolatesAndAttemptsEverySample() throws Exception {
        JSONObject request = swipe(0, 0, 100, 50).put("duration", 1).put("marker", false);
        call(request);
        assertEquals(3, events().size());
        assertEquals(MotionEvent.ACTION_DOWN, events().get(0).action);
        assertEquals(50, events().get(2).eventTime - events().get(0).eventTime);
        clearEvents();
        call(swipe(0, 0, 120, 60).put("duration", 9999).put("marker", false));
        assertEquals(13, events().size());
        assertEquals(120f, events().get(12).x, 0f);
        assertEquals(1500, events().get(12).eventTime - events().get(0).eventTime);
        for (Object duration : Arrays.asList("bad", "50", 99.9, Long.MAX_VALUE)) {
            clearEvents();
            call(swipe(0, 0, 10, 10).put("duration", duration).put("marker", false));
            int expected = "bad".equals(duration) ? 5 : 3;
            assertEquals(String.valueOf(duration), expected, events().size());
        }
        clearEvents();
        synchronized (RecordingInputManagerShadow.RESULTS) {
            RecordingInputManagerShadow.RESULTS.add(true);
            RecordingInputManagerShadow.RESULTS.add(false);
            RecordingInputManagerShadow.RESULTS.add(true);
        }
        expectIOException("input_injection_failed", () -> call(
                swipe(0, 0, 20, 20).put("duration", 50).put("marker", false)));
        assertEquals(3, events().size());
        clearEvents();
        assertThrows(ArithmeticException.class, () -> call(swipe(0, 0, 1, 1)
                .put("duration", throwingInt()).put("marker", false)));
        assertEquals(0, events().size());
        assertExactSwipeSamples();
    }

    @Test
    public void backAndHomeKeysKeepExactEventsAndUnsupportedKeyFailsEarly() throws Exception {
        for (String key : Arrays.asList("back", "HoMe")) {
            clearEvents();
            JSONObject result = call(new JSONObject().put("type", "key").put("key", key));
            assertEquals("legacy-gesture", result.getString("stream"));
            assertEquals(2, events().size());
            assertKey(events().get(0), KeyEvent.ACTION_DOWN,
                    key.equals("back") ? KeyEvent.KEYCODE_BACK : KeyEvent.KEYCODE_HOME);
            assertKey(events().get(1), KeyEvent.ACTION_UP,
                    key.equals("back") ? KeyEvent.KEYCODE_BACK : KeyEvent.KEYCODE_HOME);
            assertEquals(events().get(0).eventTime + 40, events().get(1).eventTime);
            assertEquals(0L, result.getLong("lastMotionEventTimeUptimeMs"));
        }
        Object[] badKeys = {null, JSONObject.NULL, 7, " BACK "};
        String[] messages = {"unsupported_key_", "unsupported_key_null", "unsupported_key_7", "unsupported_key_ BACK "};
        for (int index = 0; index < badKeys.length; index++) {
            clearEvents();
            JSONObject body = new JSONObject().put("type", "key");
            if (badKeys[index] != null) body.put("key", badKeys[index]);
            expectIOException(messages[index], () -> call(body));
            assertEquals(0, events().size());
        }
        for (Object type : Arrays.asList("Tap", " tap ", JSONObject.NULL, 7)) {
            JSONObject body = new JSONObject().put("type", type);
            expectIOException("unsupported_input_type", () -> call(body));
        }
        expectIOException("unsupported_input_type", () -> call(new JSONObject()));
    }

    @Test
    public void allMoveAliasesSharePointsInjectionButKeepResponseShape() throws Exception {
        for (String alias : Arrays.asList("touchMove", "pointerMove", "move", "touchMoveBatch", "moveBatch")) {
            resetControllerState();
            RecordingInputManagerShadow.reset();
            call(start(5, 10, 20).put("marker", false));
            clearEvents();
            synchronized (RecordingInputManagerShadow.RESULTS) {
                RecordingInputManagerShadow.RESULTS.add(true);
                RecordingInputManagerShadow.RESULTS.add(false);
                RecordingInputManagerShadow.RESULTS.add(true);
            }
            JSONArray points = new JSONArray().put(new JSONObject().put("x", 30).put("y", 40))
                    .put("skip").put(new JSONObject().put("x", 45).put("y", 55))
                    .put(new JSONObject().put("x", 50).put("y", 60));
            JSONObject result = call(new JSONObject().put("type", alias).put("points", points)
                    .put("x", 999).put("y", 999).put("marker", false));
            assertEquals(alias.startsWith("touchMoveBatch") || alias.equals("moveBatch")
                    ? "touchMoveBatch" : "touchMove", result.getString("type"));
            assertEquals(alias, result.getString("requestType"));
            assertEquals(2, result.getInt("injectedEvents"));
            assertEquals(3, events().size());
            assertEquals(30f, events().get(0).x, 0f);
            assertEquals(45f, events().get(1).x, 0f);
            assertEquals(50f, events().get(2).x, 0f);
            assertMoveResponseShape(result, alias, alias.contains("Batch") ? 4 : -1);
        }
        for (String alias : Arrays.asList("touchMove", "pointerMove", "move", "touchMoveBatch", "moveBatch")) {
            for (int pointsMode = 0; pointsMode < 3; pointsMode++) {
                resetControllerState();
                RecordingInputManagerShadow.reset();
                call(start(1, 1, 1).put("marker", false));
                clearEvents();
                JSONObject body = new JSONObject().put("type", alias)
                        .put("x", 7).put("y", 8).put("marker", false);
                if (pointsMode == 1) body.put("points", new JSONArray());
                if (pointsMode == 2) body.put("points", "wrong");
                JSONObject result = call(body);
                assertEquals(1, events().size());
                assertEquals(7f, events().get(0).x, 0f);
                assertMoveResponseShape(result, alias, alias.contains("Batch") ? 0 : -1);
            }
        }
    }

    @Test
    public void touchLockSerializesStreamsAndTwoChannelsShareGlobalState() throws Exception {
        call(start(4, 10, 20).put("marker", false));
        ShadowSystemClock.advanceBy(Duration.ofMillis(10));
        synchronized (RecordingInputManagerShadow.RESULTS) {
            RecordingInputManagerShadow.RESULTS.add(true);
            RecordingInputManagerShadow.RESULTS.add(false);
        }
        expectIOException("input_injection_failed", () -> call(start(8, 30, 40)
                .put("clientEventElapsedMs", 500.0).put("marker", false)));
        assertEquals(MotionEvent.ACTION_CANCEL, events().get(1).action);
        assertEquals(MotionEvent.ACTION_DOWN, events().get(2).action);
        assertFalse(booleanState("streamActive"));
        assertEquals(8L, longState("streamPointerId"));
        assertReplacementStartPartialState(events().get(2));

        resetControllerState();
        RecordingInputManagerShadow.reset();
        RecordingInputManagerShadow.injectEntered = new CountDownLatch(1);
        RecordingInputManagerShadow.releaseInject = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<JSONObject> first = pool.submit(() -> call(start(9, 11, 12).put("marker", false)));
            assertTrue(RecordingInputManagerShadow.injectEntered.await(2, TimeUnit.SECONDS));
            CountDownLatch secondChannelAttempted = new CountDownLatch(1);
            AtomicReference<JSONObject> secondResult = new AtomicReference<>();
            AtomicReference<Throwable> secondFailure = new AtomicReference<>();
            Thread second = new Thread(() -> {
                secondChannelAttempted.countDown();
                try {
                    secondResult.set(call(new JSONObject().put("type", "move")
                            .put("x", 21).put("y", 22).put("marker", false)));
                } catch (Throwable error) {
                    secondFailure.set(error);
                }
            }, "InputControllerSecondChannel");
            second.start();
            assertTrue(secondChannelAttempted.await(2, TimeUnit.SECONDS));
            awaitBlockedOnTouchLock(second);
            assertEquals(1, events().size());
            RecordingInputManagerShadow.releaseInject.countDown();
            first.get(2, TimeUnit.SECONDS);
            second.join(2000);
            assertFalse(second.isAlive());
            assertNull(secondFailure.get());
            assertNotNull(secondResult.get());
            assertEquals(2, events().size());
            assertEquals(21, intState("streamLastX"));
            assertEquals(9L, longState("streamPointerId"));
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    public void inactiveMismatchPointerDefaultsAndNumericConversionsStayExact() throws Exception {
        for (String type : Arrays.asList("move", "up", "cancel")) {
            expectIOException("touch_stream_not_active", () -> call(new JSONObject()
                    .put("type", type).put("x", 1).put("y", 2).put("marker", false)));
        }
        call(start(9, 1, 2).put("marker", false));
        for (String alias : Arrays.asList("touchMove", "pointerMove", "move", "touchMoveBatch", "moveBatch")) {
            JSONObject result = call(new JSONObject().put("type", alias).put("x", 3).put("y", 4)
                    .put("marker", false));
            assertTrue(result.getBoolean("ok"));
        }
        expectIOException("touch_stream_pointer_mismatch", () -> call(new JSONObject()
                .put("type", "up").put("x", 1).put("y", 2).put("marker", false)));
        expectIOException("touch_stream_pointer_mismatch", () -> call(new JSONObject()
                .put("type", "cancel").put("marker", false)));
        expectIOException("touch_stream_pointer_mismatch", () -> call(new JSONObject()
                .put("type", "move").put("pointerId", "1e100").put("x", 1).put("y", 2)
                .put("marker", false)));
        call(new JSONObject().put("type", "move").put("pointerId", "9.9")
                .put("x", 1.9).put("y", Long.MAX_VALUE).put("marker", false));
        assertEquals(1f, events().get(events().size() - 1).x, 0f);
        assertEquals(0f, events().get(events().size() - 1).y, 0f);
        call(new JSONObject().put("type", "move").put("pointerId", 9.9)
                .put("x", "bad").put("y", 2).put("marker", false));
        assertEquals(0f, events().get(events().size() - 1).x, 0f);
        call(new JSONObject().put("type", "move").put("pointerId", "bad")
                .put("x", 3).put("y", 4).put("marker", false));
        assertEquals(3f, events().get(events().size() - 1).x, 0f);
        int before = events().size();
        assertThrows(ArithmeticException.class, () -> call(new JSONObject().put("type", "move")
                .put("pointerId", throwingLong()).put("x", 1).put("y", 2).put("marker", false)));
        assertEquals(before, events().size());
        int xBefore = intState("streamLastX");
        long timeBefore = longState("streamLastEventTimeUptimeMs");
        assertThrows(ArithmeticException.class, () -> call(new JSONObject().put("type", "move")
                .put("pointerId", 9).put("x", throwingInt()).put("y", 2).put("marker", false)));
        assertEquals(before, events().size());
        assertEquals(xBefore, intState("streamLastX"));
        assertEquals(timeBefore, longState("streamLastEventTimeUptimeMs"));
        expectIOException("missing_coordinate_x", () -> call(new JSONObject()
                .put("type", "move").put("pointerId", 9).put("y", 2).put("marker", false)));
        assertEquals(before, events().size());

        resetControllerState();
        RecordingInputManagerShadow.reset();
        for (JSONObject missing : Arrays.asList(
                new JSONObject().put("type", "tap").put("y", 1),
                new JSONObject().put("type", "tap").put("x", 1),
                new JSONObject().put("type", "swipe").put("y1", 2).put("x2", 3).put("y2", 4),
                new JSONObject().put("type", "swipe").put("x1", 1).put("x2", 3).put("y2", 4),
                new JSONObject().put("type", "swipe").put("x1", 1).put("y1", 2).put("y2", 4),
                new JSONObject().put("type", "swipe").put("x1", 1).put("y1", 2).put("x2", 3),
                new JSONObject().put("type", "touchStart").put("y", 1),
                new JSONObject().put("type", "touchStart").put("x", 1))) {
            expectIOExceptionPrefix("missing_coordinate_", () -> call(missing));
            assertEquals(0, events().size());
            assertFalse(booleanState("streamActive"));
        }
        call(start(7, 6, 5).put("marker", false));
        int activeEvents = events().size();
        for (JSONObject missing : Arrays.asList(
                new JSONObject().put("type", "move").put("pointerId", 7).put("y", 1),
                new JSONObject().put("type", "move").put("pointerId", 7).put("x", 1),
                new JSONObject().put("type", "touchEnd").put("pointerId", 7).put("y", 1),
                new JSONObject().put("type", "touchEnd").put("pointerId", 7).put("x", 1))) {
            expectIOExceptionPrefix("missing_coordinate_", () -> call(missing));
            assertEquals(activeEvents, events().size());
            assertTrue(booleanState("streamActive"));
            assertEquals(7L, longState("streamPointerId"));
        }

        resetControllerState();
        RecordingInputManagerShadow.reset();
        call(new JSONObject().put("type", "touchStart").put("pointerId", 9.9)
                .put("x", 1).put("y", 2).put("marker", false));
        assertEquals(9L, longState("streamPointerId"));
        expectIOException("touch_stream_pointer_mismatch", () -> call(new JSONObject()
                .put("type", "touchCancel").put("pointerId", "bad").put("marker", false)));
        call(new JSONObject().put("type", "touchCancel").put("pointerId", 9)
                .put("marker", false));
        call(new JSONObject().put("type", "touchStart").put("pointerId", "bad")
                .put("x", 1).put("y", 2).put("marker", false));
        assertEquals(1L, longState("streamPointerId"));
        call(new JSONObject().put("type", "touchEnd").put("x", 1).put("y", 2)
                .put("marker", false));
    }

    @Test
    public void moveBatchPreservesCountsTimingCoordinatesAndPartialState() throws Exception {
        call(start(1, 10, 20).put("marker", false));
        clearEvents();
        synchronized (RecordingInputManagerShadow.RESULTS) {
            RecordingInputManagerShadow.RESULTS.add(true);
            RecordingInputManagerShadow.RESULTS.add(false);
            RecordingInputManagerShadow.RESULTS.add(true);
        }
        JSONArray points = new JSONArray().put(new JSONObject().put("x", 11).put("y", 21))
                .put("skip").put(new JSONObject().put("x", 12).put("y", 22))
                .put(new JSONObject().put("x", 13).put("y", 23));
        JSONObject result = call(new JSONObject().put("type", "moveBatch").put("points", points)
                .put("marker", false));
        assertEquals(4, result.getInt("pointCount"));
        assertEquals(2, result.getInt("injectedEvents"));
        assertEquals(3, events().size());
        assertEquals(13, intState("streamLastX"));
        long successfulTime = longState("lastInjectedMotionEventTimeUptimeMs");
        synchronized (RecordingInputManagerShadow.RESULTS) {
            RecordingInputManagerShadow.RESULTS.add(false);
        }
        expectIOException("input_injection_failed", () -> call(new JSONObject().put("type", "moveBatch")
                .put("x", 99).put("y", 99).put("marker", false)));
        assertEquals(13, intState("streamLastX"));
        assertEquals(successfulTime, longState("lastInjectedMotionEventTimeUptimeMs"));
        JSONArray malformed = new JSONArray().put(new JSONObject().put("x", 14).put("y", 24))
                .put(new JSONObject().put("y", 25));
        expectIOException("missing_coordinate_x", () -> call(new JSONObject().put("type", "moveBatch")
                .put("points", malformed).put("marker", false)));
        assertEquals(14f, events().get(events().size() - 1).x, 0f);
        assertTrue(longState("lastInjectedMotionEventTimeUptimeMs") >= successfulTime);
        assertEquals(13, intState("streamLastX"));
        assertTrue(booleanState("streamActive"));

        synchronized (RecordingInputManagerShadow.RESULTS) {
            RecordingInputManagerShadow.RESULTS.add(false);
            RecordingInputManagerShadow.RESULTS.add(false);
        }
        JSONArray allFailed = new JSONArray()
                .put(new JSONObject().put("x", 70).put("y", 80))
                .put(new JSONObject().put("x", 71).put("y", 81));
        expectIOException("input_injection_failed", () -> call(new JSONObject()
                .put("type", "moveBatch").put("points", allFailed).put("marker", false)));
        assertEquals(13, intState("streamLastX"));
        assertEquals(23, intState("streamLastY"));
        assertTrue(booleanState("streamActive"));

        resetControllerState();
        RecordingInputManagerShadow.reset();
        call(start(2, 1, 2).put("clientEventElapsedMs", 100.0).put("marker", false));
        clearEvents();
        synchronized (RecordingInputManagerShadow.RESULTS) {
            RecordingInputManagerShadow.RESULTS.add(false);
            RecordingInputManagerShadow.RESULTS.add(true);
        }
        JSONArray nonRegressing = new JSONArray()
                .put(new JSONObject().put("x", 8).put("y", 9).put("clientEventElapsedMs", 150.0))
                .put(new JSONObject().put("x", 10).put("y", 11).put("clientEventElapsedMs", 125.0));
        JSONObject nonRegressingResult = call(new JSONObject().put("type", "moveBatch")
                .put("points", nonRegressing).put("marker", false));
        assertEquals(1, nonRegressingResult.getInt("injectedEvents"));
        assertEquals(2, events().size());
        assertTrue(events().get(1).eventTime >= events().get(0).eventTime);
        assertEquals(10, intState("streamLastX"));
    }

    @Test
    public void touchEndAndCancelSeparateFalseFromThrownCleanup() throws Exception {
        for (String type : Arrays.asList("touchEnd", "touchCancel")) {
            resetControllerState();
            RecordingInputManagerShadow.reset();
            call(start(3, 1, 2).put("clientEventElapsedMs", 10.0).put("marker", false));
            long priorDiagnostic = longState("lastInjectedMotionEventTimeUptimeMs");
            synchronized (RecordingInputManagerShadow.RESULTS) {
                RecordingInputManagerShadow.RESULTS.add(false);
            }
            expectIOException("input_injection_failed", () -> call(new JSONObject().put("type", type)
                    .put("pointerId", 3).put("x", 7).put("y", 8).put("marker", false)));
            assertEndStateCleared(priorDiagnostic);
            assertEquals(7, intState("streamLastX"));
            assertEquals(8, intState("streamLastY"));
        }
        for (String type : Arrays.asList("touchEnd", "touchCancel")) {
            resetControllerState();
            RecordingInputManagerShadow.reset();
            call(start(4, 5, 6).put("marker", false));
            long downTime = longState("streamDownTime");
            long priorEventTime = longState("streamLastEventTimeUptimeMs");
            ShadowSystemClock.advanceBy(Duration.ofMillis(10));
            RecordingInputManagerShadow.injectionFailure = new IllegalStateException("boom");
            IOException error = expectIOException("inputmanager_reflection_failed", () -> call(
                    new JSONObject().put("type", type).put("pointerId", 4)
                            .put("x", 9).put("y", 10).put("marker", false)));
            assertTrue(error.getCause() instanceof InvocationTargetException);
            RecordingInputManagerShadow.injectionFailure = null;
            assertTrue(booleanState("streamActive"));
            assertEquals(4L, longState("streamPointerId"));
            assertEquals(downTime, longState("streamDownTime"));
            assertEquals(priorEventTime + 10, longState("streamLastEventTimeUptimeMs"));
            assertEquals(5, intState("streamLastX"));
            assertEquals(6, intState("streamLastY"));
            call(new JSONObject().put("type", "move").put("pointerId", 4)
                    .put("x", 11).put("y", 12).put("marker", false));
        }
    }

    @Test
    public void clientTimingPrecedenceClampsNaNAndNeverRegresses() throws Exception {
        call(start(1, 1, 1).put("clientEventElapsedMs", 100.0).put("eventElapsedMs", 500.0)
                .put("e", 900.0).put("marker", false));
        long down = events().get(0).eventTime;
        ShadowSystemClock.advanceBy(Duration.ofMillis(100));
        call(new JSONObject().put("type", "move").put("x", 2).put("y", 2)
                .put("clientEventElapsedMs", 120.0).put("eventElapsedMs", 800.0)
                .put("marker", false));
        assertEquals(down + 20, events().get(1).eventTime);
        call(new JSONObject().put("type", "move").put("x", 3).put("y", 3)
                .put("clientEventElapsedMs", 90.0).put("marker", false));
        assertEquals(down + 20, events().get(2).eventTime);
        ShadowSystemClock.advanceBy(Duration.ofMillis(100));
        call(new JSONObject().put("type", "move").put("x", 4).put("y", 4)
                .put("clientEventElapsedMs", 100000.0).put("marker", false));
        assertTrue(events().get(3).eventTime <= SystemClock.uptimeMillis());
        int before = events().size();
        assertThrows(JSONException.class, () -> call(new JSONObject().put("type", "move")
                .put("x", 5).put("y", 5).put("clientElapsedMs", JSONObject.NULL)
                .put("marker", false)));
        assertEquals(before + 1, events().size());
        JSONObject noFallback = new JSONObject().put("type", "move").put("x", 6).put("y", 6)
                .put("clientEventElapsedMs", JSONObject.NULL).put("eventElapsedMs", 101.0)
                .put("marker", false);
        call(noFallback);
        assertEquals(SystemClock.uptimeMillis(), events().get(events().size() - 1).eventTime);
        assertEventTimingFallbacks();
    }

    @Test
    public void injectLockOnlyInitializesAndConcurrentTapKeyInvocationsOverlap() throws Exception {
        RecordingInputManagerShadow.getInstanceEntered = new CountDownLatch(1);
        RecordingInputManagerShadow.releaseGetInstance = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Thread initializerThread = null;
        try {
            Future<JSONObject> tap = pool.submit(() -> call(new JSONObject().put("type", "tap")
                    .put("x", 1).put("y", 1).put("marker", false)));
            assertTrue(RecordingInputManagerShadow.getInstanceEntered.await(
                    OBSERVER_TIMEOUT_SECONDS, TimeUnit.SECONDS));
            CountDownLatch secondInitializationStarted = new CountDownLatch(1);
            AtomicReference<JSONObject> secondTapResult = new AtomicReference<>();
            AtomicReference<Throwable> secondInitializationFailure = new AtomicReference<>();
            initializerThread = new Thread(() -> {
                secondInitializationStarted.countDown();
                try {
                    secondTapResult.set(call(new JSONObject().put("type", "tap")
                            .put("x", 2).put("y", 2).put("marker", false)));
                } catch (Throwable error) {
                    secondInitializationFailure.set(error);
                }
            }, "InputControllerSecondInitializer");
            initializerThread.start();
            assertTrue(secondInitializationStarted.await(
                    OBSERVER_TIMEOUT_SECONDS, TimeUnit.SECONDS));
            awaitBlockedOnInjectLock(initializerThread);
            assertEquals(1, RecordingInputManagerShadow.GET_INSTANCE_CALLS.get());
            RecordingInputManagerShadow.releaseGetInstance.countDown();
            tap.get(OBSERVER_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            initializerThread.join(TimeUnit.SECONDS.toMillis(OBSERVER_TIMEOUT_SECONDS));
            assertFalse(initializerThread.isAlive());
            assertNull(secondInitializationFailure.get());
            assertNotNull(secondTapResult.get());
            assertEquals(1, RecordingInputManagerShadow.GET_INSTANCE_CALLS.get());

            clearEvents();
            RecordingInputManagerShadow.injectEntered = new CountDownLatch(2);
            RecordingInputManagerShadow.releaseInject = new CountDownLatch(1);
            Future<JSONObject> tap2 = pool.submit(() -> call(new JSONObject().put("type", "tap")
                    .put("x", 2).put("y", 2).put("marker", false)));
            Future<JSONObject> key2 = pool.submit(() -> call(new JSONObject().put("type", "key")
                    .put("key", "HOME")));
            assertTrue(RecordingInputManagerShadow.injectEntered.await(
                    OBSERVER_TIMEOUT_SECONDS, TimeUnit.SECONDS));
            RecordingInputManagerShadow.releaseInject.countDown();
            tap2.get(OBSERVER_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            key2.get(OBSERVER_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } finally {
            release(RecordingInputManagerShadow.releaseGetInstance);
            release(RecordingInputManagerShadow.releaseInject);
            try {
                if (initializerThread != null) {
                    initializerThread.join(TimeUnit.SECONDS.toMillis(OBSERVER_TIMEOUT_SECONDS));
                    assertFalse("second initializer did not terminate",
                            initializerThread.isAlive());
                }
            } finally {
                pool.shutdownNow();
                assertTrue("executor did not terminate", pool.awaitTermination(
                        OBSERVER_TIMEOUT_SECONDS, TimeUnit.SECONDS));
            }
        }
        resetControllerState();
        RecordingInputManagerShadow.reset();
        RecordingInputManagerShadow.getInstanceFailure = new IllegalStateException("get");
        IOException reflection = expectIOException("inputmanager_reflection_failed", () -> call(
                new JSONObject().put("type", "tap").put("x", 1).put("y", 1)));
        assertTrue(reflection.getCause() instanceof InvocationTargetException);
        assertSame(RecordingInputManagerShadow.getInstanceFailure,
                ((InvocationTargetException) reflection.getCause()).getTargetException());
        assertReflectionAndShortCircuitMappings();
    }

    @Test
    public void markerDefaultsOverridesStatusAndProcessDiagnosticsStayExact() throws Exception {
        call(new JSONObject().put("type", "tap").put("x", 1).put("y", 2));
        assertEquals(markerGeneration + 1, currentMarkerGeneration());
        long motion = longState("lastInjectedMotionEventTimeUptimeMs");
        clearEvents();
        call(new JSONObject().put("type", "key").put("key", "BACK").put("marker", true));
        assertEquals(markerGeneration + 1, currentMarkerGeneration());
        assertEquals(motion, longState("lastInjectedMotionEventTimeUptimeMs"));
        call(start(1, 3, 4));
        assertEquals(markerGeneration + 2, currentMarkerGeneration());
        JSONObject move = call(new JSONObject().put("type", "move").put("x", 5).put("y", 6)
                .put("markerStatus", true));
        assertEquals(markerGeneration + 2, currentMarkerGeneration());
        assertNotNull(move.getJSONObject("marker"));
        call(new JSONObject().put("type", "touchEnd").put("x", 7).put("y", 8));
        assertEquals(markerGeneration + 3, currentMarkerGeneration());

        resetControllerState();
        RecordingInputManagerShadow.reset();
        synchronized (RecordingInputManagerShadow.RESULTS) {
            RecordingInputManagerShadow.RESULTS.add(false);
        }
        long beforeMarker = currentMarkerGeneration();
        expectIOException("input_injection_failed", () -> call(new JSONObject().put("type", "tap")
                .put("x", 1).put("y", 1)));
        assertEquals(beforeMarker, currentMarkerGeneration());
        assertEquals(0L, longState("lastInjectedMotionEventTimeUptimeMs"));

        resetControllerState();
        RecordingInputManagerShadow.reset();
        synchronized (RecordingInputManagerShadow.RESULTS) {
            RecordingInputManagerShadow.RESULTS.add(true);
            RecordingInputManagerShadow.RESULTS.add(false);
        }
        expectIOException("input_injection_failed", () -> call(new JSONObject().put("type", "tap")
                .put("x", 2).put("y", 2)));
        assertTrue(longState("lastInjectedMotionEventTimeUptimeMs") > 0L);
        assertEquals(beforeMarker, currentMarkerGeneration());
        assertMarkerPolicy();
    }

    private static void assertMoveResponseShape(JSONObject result, String alias, int pointCount)
            throws JSONException {
        String normalized = pointCount >= 0 ? "touchMoveBatch" : "touchMove";
        assertEquals(normalized, result.getString("type"));
        assertEquals(alias, result.getString("requestType"));
        assertEquals("down-move-up", result.getString("stream"));
        List<String> expected = new ArrayList<>(Arrays.asList(
                "ok", "type", "requestType", "backend", "transport", "stream",
                "eventTimeMode", "injectedEvents", "lastMotionEventTimeUptimeMs"));
        if (pointCount >= 0) expected.add("pointCount");
        expected.addAll(Arrays.asList("inputReceiveElapsedMs", "injectionDoneElapsedMs",
                "injectionElapsedMs"));
        assertEquals(expected, keys(result));
        if (pointCount >= 0) assertEquals(pointCount, result.getInt("pointCount"));
        else assertFalse(result.has("pointCount"));
    }

    private static void assertExactTapAck(JSONObject result) throws Exception {
        assertTrue(result.getBoolean("ok"));
        assertEquals("tap", result.getString("type"));
        assertEquals("tap", result.getString("requestType"));
        assertEquals("privileged-inputmanager", result.getString("backend"));
        assertEquals("webrtc-datachannel-input", result.getString("transport"));
        assertEquals("client-event-elapsed-relative-uptime", result.getString("eventTimeMode"));
        assertEquals(2, result.getInt("injectedEvents"));
        long received = result.getLong("inputReceiveElapsedMs");
        long done = result.getLong("injectionDoneElapsedMs");
        long elapsed = result.getLong("injectionElapsedMs");
        assertTrue(received >= 0L);
        assertTrue(done >= 0L);
        assertTrue(elapsed >= 0L);
        assertEquals(Math.max(0L, done - received), elapsed);
        JSONObject marker = result.getJSONObject("marker");
        assertEquals("touch-photon-marker", marker.getString("mode"));
        assertEquals(currentMarkerGeneration(), marker.getLong("generation"));
        assertEquals(SmartisaxTouchMarker.statusJson().getLong("generation"),
                marker.getLong("generation"));
    }

    private static void assertExactSwipeSamples() throws Exception {
        assertSwipeCase(null, 240, new int[][] {
                {MotionEvent.ACTION_DOWN, 0, 0, 0},
                {MotionEvent.ACTION_MOVE, 25, 13, 60},
                {MotionEvent.ACTION_MOVE, 50, 25, 120},
                {MotionEvent.ACTION_MOVE, 75, 38, 180},
                {MotionEvent.ACTION_UP, 100, 50, 240},
        });
        assertSwipeCase("50", 50, new int[][] {
                {MotionEvent.ACTION_DOWN, 0, 0, 0},
                {MotionEvent.ACTION_MOVE, 50, 25, 25},
                {MotionEvent.ACTION_UP, 100, 50, 50},
        });
        assertSwipeCase(99.9, 99, new int[][] {
                {MotionEvent.ACTION_DOWN, 0, 0, 0},
                {MotionEvent.ACTION_MOVE, 50, 25, 49},
                {MotionEvent.ACTION_UP, 100, 50, 99},
        });
        assertSwipeCase(Long.MAX_VALUE, 50, new int[][] {
                {MotionEvent.ACTION_DOWN, 0, 0, 0},
                {MotionEvent.ACTION_MOVE, 50, 25, 25},
                {MotionEvent.ACTION_UP, 100, 50, 50},
        });
    }

    private static void assertSwipeCase(Object duration, int expectedDuration, int[][] samples)
            throws Exception {
        resetControllerState();
        RecordingInputManagerShadow.reset();
        JSONObject request = swipe(0, 0, 100, 50).put("marker", false);
        if (duration != null) request.put("duration", duration);
        JSONObject result = call(request);
        assertEquals(samples.length, result.getInt("injectedEvents"));
        assertEquals(samples.length, events().size());
        long downTime = events().get(0).downTime;
        for (int index = 0; index < samples.length; index++) {
            int[] sample = samples[index];
            RecordedEvent event = events().get(index);
            assertMotion(event, sample[0], sample[1], sample[2]);
            assertEquals(downTime, event.downTime);
            assertEquals(downTime + sample[3], event.eventTime);
        }
        assertEquals(expectedDuration,
                events().get(events().size() - 1).eventTime - downTime);
    }

    private static void assertReplacementStartPartialState(RecordedEvent failedDown)
            throws Exception {
        assertEquals(MotionEvent.ACTION_DOWN, failedDown.action);
        assertEquals(30f, failedDown.x, 0f);
        assertEquals(40f, failedDown.y, 0f);
        assertFalse(booleanState("streamActive"));
        assertEquals(8L, longState("streamPointerId"));
        assertEquals(30, intState("streamLastX"));
        assertEquals(40, intState("streamLastY"));
        assertEquals(failedDown.downTime, longState("streamDownTime"));
        assertEquals(500.0d, doubleState("streamClientBaseElapsedMs"), 0.0d);
        assertEquals(failedDown.downTime, longState("streamDeviceBaseUptimeMs"));
        assertEquals(failedDown.downTime, longState("streamLastEventTimeUptimeMs"));
        assertTrue(booleanState("streamClientTimingActive"));
    }

    private static void awaitBlockedOnTouchLock(Thread thread) {
        long deadline = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(OBSERVER_TIMEOUT_SECONDS);
        while (thread.isAlive() && thread.getState() != Thread.State.BLOCKED
                && System.nanoTime() < deadline) {
            joinForStateObservation(thread);
        }
        assertTrue("second channel did not block on TOUCH_LOCK: " + threadDiagnostic(thread),
                thread.isAlive() && thread.getState() == Thread.State.BLOCKED);
    }

    private static void awaitBlockedOnInjectLock(Thread thread) {
        long deadline = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(OBSERVER_TIMEOUT_SECONDS);
        while (thread.isAlive() && thread.getState() != Thread.State.BLOCKED
                && System.nanoTime() < deadline) {
            joinForStateObservation(thread);
        }
        assertTrue("second initializer did not block on INJECT_LOCK: " + threadDiagnostic(thread),
                thread.isAlive() && thread.getState() == Thread.State.BLOCKED);
    }

    private static void joinForStateObservation(Thread thread) {
        try {
            thread.join(1);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new AssertionError(error);
        }
    }

    private static String threadDiagnostic(Thread thread) {
        return "state=" + thread.getState() + ", stack="
                + Arrays.toString(thread.getStackTrace());
    }

    private static void release(CountDownLatch latch) {
        if (latch != null) latch.countDown();
    }

    private static void assertEndStateCleared(long priorDiagnostic) throws Exception {
        assertFalse(booleanState("streamActive"));
        assertEquals(0L, longState("streamPointerId"));
        assertEquals(0L, longState("streamDownTime"));
        assertFalse(booleanState("streamClientTimingActive"));
        assertEquals(0.0d, doubleState("streamClientBaseElapsedMs"), 0.0d);
        assertEquals(0L, longState("streamDeviceBaseUptimeMs"));
        assertEquals(0L, longState("streamLastEventTimeUptimeMs"));
        assertEquals(priorDiagnostic, longState("lastInjectedMotionEventTimeUptimeMs"));
    }

    private static void assertEventTimingFallbacks() throws Exception {
        resetControllerState();
        RecordingInputManagerShadow.reset();
        call(start(1, 1, 1).put("eventElapsedMs", 100.0).put("marker", false));
        long eventDown = events().get(0).eventTime;
        ShadowSystemClock.advanceBy(Duration.ofMillis(30));
        call(new JSONObject().put("type", "move").put("x", 2).put("y", 2)
                .put("eventElapsedMs", 125.0).put("marker", false));
        assertEquals(eventDown + 25, events().get(1).eventTime);

        resetControllerState();
        RecordingInputManagerShadow.reset();
        call(start(1, 1, 1).put("e", 200.0).put("marker", false));
        long compactDown = events().get(0).eventTime;
        ShadowSystemClock.advanceBy(Duration.ofMillis(40));
        call(new JSONObject().put("type", "move").put("x", 2).put("y", 2)
                .put("e", 235.0).put("marker", false));
        assertEquals(compactDown + 35, events().get(1).eventTime);

        resetControllerState();
        RecordingInputManagerShadow.reset();
        call(start(1, 1, 1).put("eventElapsedMs", 300.0).put("marker", false));
        ShadowSystemClock.advanceBy(Duration.ofMillis(50));
        call(new JSONObject().put("type", "move").put("x", 2).put("y", 2)
                .put("clientEventElapsedMs", JSONObject.NULL).put("eventElapsedMs", 325.0)
                .put("e", 325.0).put("marker", false));
        assertEquals(SystemClock.uptimeMillis(), events().get(1).eventTime);

        resetControllerState();
        RecordingInputManagerShadow.reset();
        call(start(1, 1, 1).put("clientEventElapsedMs", 0.0).put("marker", false));
        long clampDown = events().get(0).eventTime;
        ShadowSystemClock.advanceBy(Duration.ofMillis(60010));
        call(new JSONObject().put("type", "move").put("x", 2).put("y", 2)
                .put("clientEventElapsedMs", 70000.0).put("marker", false));
        assertEquals(clampDown + 60000, events().get(1).eventTime);
    }

    private static void assertReflectionAndShortCircuitMappings() throws Exception {
        resetControllerState();
        RecordingInputManagerShadow.reset();
        RecordingInputManagerShadow.injectionFailure = new IllegalStateException("inject");
        IOException injected = expectIOException("inputmanager_reflection_failed", () -> call(
                new JSONObject().put("type", "key").put("key", "BACK")));
        assertTrue(injected.getCause() instanceof InvocationTargetException);
        assertSame(RecordingInputManagerShadow.injectionFailure,
                ((InvocationTargetException) injected.getCause()).getTargetException());

        resetControllerState();
        RecordingInputManagerShadow.reset();
        Method inject = RecordingInputManagerShadow.inputManagerClass()
                .getDeclaredMethod("injectInputEvent", InputEvent.class, int.class);
        controllerField("inputManagerInstance").set(null, new Object());
        controllerField("injectInputEventMethod").set(null, inject);
        IOException runtime = expectIOException("inputmanager_runtime_failed", () -> call(
                new JSONObject().put("type", "tap").put("x", 1).put("y", 1)));
        assertTrue(runtime.getCause() instanceof IllegalArgumentException);

        resetControllerState();
        RecordingInputManagerShadow.reset();
        synchronized (RecordingInputManagerShadow.RESULTS) {
            RecordingInputManagerShadow.RESULTS.add(false);
        }
        expectIOException("input_injection_failed", () -> call(new JSONObject()
                .put("type", "tap").put("x", 1).put("y", 1)));
        assertEquals(1, events().size());
        assertEquals(MotionEvent.ACTION_DOWN, events().get(0).action);

        resetControllerState();
        RecordingInputManagerShadow.reset();
        synchronized (RecordingInputManagerShadow.RESULTS) {
            RecordingInputManagerShadow.RESULTS.add(false);
        }
        expectIOException("input_injection_failed", () -> call(new JSONObject()
                .put("type", "key").put("key", "HOME")));
        assertEquals(1, events().size());
        assertEquals(KeyEvent.ACTION_DOWN, events().get(0).action);

        resetControllerState();
        RecordingInputManagerShadow.reset();
        synchronized (RecordingInputManagerShadow.RESULTS) {
            RecordingInputManagerShadow.RESULTS.add(true);
            RecordingInputManagerShadow.RESULTS.add(false);
        }
        expectIOException("input_injection_failed", () -> call(new JSONObject()
                .put("type", "key").put("key", "BACK")));
        assertEquals(2, events().size());
    }

    private static void assertMarkerPolicy() throws Exception {
        long generation = currentMarkerGeneration();
        resetControllerState();
        RecordingInputManagerShadow.reset();
        call(swipe(1, 2, 3, 4));
        assertEquals(++generation, currentMarkerGeneration());

        resetControllerState();
        RecordingInputManagerShadow.reset();
        call(start(1, 1, 1));
        assertEquals(++generation, currentMarkerGeneration());
        JSONObject move = call(new JSONObject().put("type", "move").put("x", 2).put("y", 2));
        assertEquals(generation, currentMarkerGeneration());
        assertFalse(move.has("marker"));
        JSONObject batch = call(new JSONObject().put("type", "moveBatch")
                .put("points", new JSONArray().put(new JSONObject().put("x", 3).put("y", 3))));
        assertEquals(generation, currentMarkerGeneration());
        assertFalse(batch.has("marker"));
        call(new JSONObject().put("type", "touchCancel").put("pointerId", 1));
        assertEquals(++generation, currentMarkerGeneration());

        resetControllerState();
        RecordingInputManagerShadow.reset();
        call(new JSONObject().put("type", "tap").put("x", 1).put("y", 1)
                .put("marker", false));
        assertEquals(generation, currentMarkerGeneration());
        call(start(1, 1, 1).put("marker", false));
        call(new JSONObject().put("type", "move").put("x", 2).put("y", 2)
                .put("marker", true));
        assertEquals(++generation, currentMarkerGeneration());
        call(new JSONObject().put("type", "moveBatch").put("x", 3).put("y", 3)
                .put("marker", true));
        assertEquals(++generation, currentMarkerGeneration());

        call(new JSONObject().put("type", "move").put("x", 4).put("y", 4)
                .put("marker", "wrong"));
        assertEquals(generation, currentMarkerGeneration());
        int beforeStatus = events().size();
        JSONObject wrongStatus = call(new JSONObject().put("type", "move")
                .put("x", 4).put("y", 4).put("marker", false)
                .put("markerStatus", "wrong"));
        assertEquals(beforeStatus + 1, events().size());
        assertFalse(wrongStatus.has("marker"));
        call(new JSONObject().put("type", "touchEnd").put("pointerId", 1)
                .put("x", 5).put("y", 5).put("marker", "wrong"));
        assertEquals(++generation, currentMarkerGeneration());
        call(new JSONObject().put("type", "key").put("key", "BACK").put("marker", true));
        assertEquals(generation, currentMarkerGeneration());
    }

    private static JSONObject call(JSONObject body) throws IOException, JSONException {
        return SmartisaxInputController.handle(body);
    }

    private static JSONObject start(long pointer, int x, int y) throws JSONException {
        return new JSONObject().put("type", "touchStart").put("pointerId", pointer)
                .put("x", x).put("y", y);
    }

    private static JSONObject swipe(int x1, int y1, int x2, int y2) throws JSONException {
        return new JSONObject().put("type", "swipe").put("x1", x1).put("y1", y1)
                .put("x2", x2).put("y2", y2);
    }

    private static List<RecordedEvent> events() {
        return RecordingInputManagerShadow.EVENTS;
    }

    private static void clearEvents() {
        events().clear();
    }

    private static void assertMotion(RecordedEvent event, int action, int x, int y) {
        assertEquals(0, event.mode);
        assertEquals(action, event.action);
        assertEquals(x, event.x, 0f);
        assertEquals(y, event.y, 0f);
        assertEquals(InputDevice.SOURCE_TOUCHSCREEN, event.source);
        assertEquals(Display.DEFAULT_DISPLAY, event.displayId);
        assertEquals(0, event.deviceId);
        assertEquals(0, event.metaState);
        assertEquals(0, event.buttonState);
        assertEquals(0, event.edgeFlags);
        assertEquals(0, event.flags);
        assertEquals(1, event.pointerCount);
        assertEquals(0, event.pointerId);
        assertEquals(1f, event.pressure, 0f);
        assertEquals(1f, event.size, 0f);
        assertEquals(1f, event.xPrecision, 0f);
        assertEquals(1f, event.yPrecision, 0f);
    }

    private static void assertKey(RecordedEvent event, int action, int keyCode) {
        assertEquals(0, event.mode);
        assertEquals(action, event.action);
        assertEquals(keyCode, event.keyCode);
        assertEquals(InputDevice.SOURCE_KEYBOARD, event.source);
        assertEquals(Display.INVALID_DISPLAY, event.displayId);
        assertEquals(KeyCharacterMap.VIRTUAL_KEYBOARD, event.deviceId);
        assertEquals(0, event.metaState);
        assertEquals(0, event.scanCode);
        assertEquals(0, event.repeatCount);
        assertEquals(KeyEvent.FLAG_FROM_SYSTEM, event.flags);
    }

    private static List<String> keys(JSONObject json) {
        List<String> result = new ArrayList<>();
        Iterator<String> iterator = json.keys();
        while (iterator.hasNext()) result.add(iterator.next());
        return result;
    }

    private interface ThrowingCall {
        void run() throws Exception;
    }

    private static IOException expectIOException(String message, ThrowingCall call) throws Exception {
        try {
            call.run();
            fail("expected IOException " + message);
            return null;
        } catch (IOException error) {
            assertEquals(message, error.getMessage());
            return error;
        }
    }

    private static IOException expectIOExceptionPrefix(String prefix, ThrowingCall call) throws Exception {
        try {
            call.run();
            fail("expected IOException starting with " + prefix);
            return null;
        } catch (IOException error) {
            assertTrue(error.getMessage(), error.getMessage().startsWith(prefix));
            return error;
        }
    }

    private static long currentMarkerGeneration() throws JSONException {
        return SmartisaxTouchMarker.statusJson().getLong("generation");
    }

    private static String[] stateFieldNames() {
        return new String[] {"TOUCH_LOCK", "INJECT_LOCK", "inputManagerInstance",
                "injectInputEventMethod", "streamActive", "streamDownTime", "streamPointerId",
                "streamLastX", "streamLastY", "streamClientBaseElapsedMs",
                "streamDeviceBaseUptimeMs", "streamLastEventTimeUptimeMs",
                "streamClientTimingActive", "lastInjectedMotionEventTimeUptimeMs"};
    }

    private static Field controllerField(String name) throws Exception {
        try {
            Field field = SmartisaxInputController.class.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException missingOuter) {
            Class<?> companion = Class.forName("com.smartisax.browser.SmartisaxInputController$Companion");
            Field field = companion.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        }
    }

    private static void resetControllerState() throws Exception {
        for (String name : stateFieldNames()) {
            if (name.equals("TOUCH_LOCK") || name.equals("INJECT_LOCK")) continue;
            Field field = controllerField(name);
            Class<?> type = field.getType();
            if (type == boolean.class) field.setBoolean(null, false);
            else if (type == long.class) field.setLong(null, 0L);
            else if (type == int.class) field.setInt(null, 0);
            else if (type == double.class) field.setDouble(null, 0.0d);
            else field.set(null, null);
        }
    }

    private static boolean booleanState(String name) throws Exception {
        return controllerField(name).getBoolean(null);
    }

    private static long longState(String name) throws Exception {
        return controllerField(name).getLong(null);
    }

    private static int intState(String name) throws Exception {
        return controllerField(name).getInt(null);
    }

    private static double doubleState(String name) throws Exception {
        return controllerField(name).getDouble(null);
    }

    private static Number throwingInt() {
        return new Number() {
            @Override public int intValue() { throw new ArithmeticException("int"); }
            @Override public long longValue() { return 0; }
            @Override public float floatValue() { return 0; }
            @Override public double doubleValue() { return 0; }
        };
    }

    private static Number throwingLong() {
        return new Number() {
            @Override public int intValue() { return 0; }
            @Override public long longValue() { throw new ArithmeticException("long"); }
            @Override public float floatValue() { return 0; }
            @Override public double doubleValue() { return 0; }
        };
    }
}
