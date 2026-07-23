package com.smartisax.browser;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Looper;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30)
@LooperMode(LooperMode.Mode.PAUSED)
public final class SmartisaxTouchMarkerCompatibilityTest {
    private static final Class<?> OWNER = SmartisaxTouchMarker.class;

    @Before
    public void setUp() throws Exception {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        resetState();
    }

    @After
    public void tearDown() throws Exception {
        SmartisaxTouchMarker.detach();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        resetState();
    }

    @Test
    public void outerAndNestedJavaAbiStayCompatible() throws Exception {
        assertTrue(Modifier.isFinal(OWNER.getModifiers()));
        boolean kotlinOwner = OWNER.getDeclaredAnnotation(kotlin.Metadata.class) != null;
        assertEquals(kotlinOwner, Modifier.isPublic(OWNER.getModifiers()));
        Constructor<?>[] constructors = OWNER.getDeclaredConstructors();
        assertEquals(1, constructors.length);
        assertEquals(0, constructors[0].getParameterCount());
        assertTrue(Modifier.isPrivate(constructors[0].getModifiers()));

        assertStaticMethod("attach", void.class, new Class<?>[] {FrameLayout.class});
        assertStaticMethod("detach", void.class, new Class<?>[] {});
        assertStaticMethod(
                "flash",
                JSONObject.class,
                new Class<?>[] {String.class, long.class, int.class, int.class},
                JSONException.class);
        assertStaticMethod("statusJson", JSONObject.class, new Class<?>[] {}, JSONException.class);
        for (String name : Arrays.asList(
                "MODE", "DRAW_SYNC_MODE", "DRAW_URGENT_MODE", "PRESENTATION_TAIL_MODE")) {
            Field field = OWNER.getDeclaredField(name);
            assertTrue(Modifier.isStatic(field.getModifiers()));
            assertTrue(Modifier.isFinal(field.getModifiers()));
            assertEquals(String.class, field.getType());
        }
        assertEquals("touch-photon-marker", SmartisaxTouchMarker.MODE);
        assertEquals("marker-draw-synced-capture-boost", SmartisaxTouchMarker.DRAW_SYNC_MODE);
        assertEquals("draw-urgent-input-frame-boost", SmartisaxTouchMarker.DRAW_URGENT_MODE);
        assertEquals(
                "marker-visible-tail-presentation-cadence",
                SmartisaxTouchMarker.PRESENTATION_TAIL_MODE);

        Class<?> marker = SmartisaxTouchMarker.MarkerView.class;
        assertEquals("com.smartisax.browser.SmartisaxTouchMarker$MarkerView", marker.getName());
        assertTrue(Modifier.isStatic(marker.getModifiers()));
        assertTrue(Modifier.isFinal(marker.getModifiers()));
        assertEquals(kotlinOwner, Modifier.isPublic(marker.getModifiers()));
        marker.getDeclaredConstructor(android.content.Context.class);
        marker.getDeclaredMethod(
                "show",
                long.class,
                int.class,
                String.class,
                long.class,
                int.class,
                int.class,
                long.class);
        marker.getDeclaredMethod("clear");
        marker.getDeclaredMethod("updateRegion");
    }

    @Test
    public void attachNullAndDensityClampedGeometryStayExact() throws Exception {
        SmartisaxTouchMarker.attach(null);
        assertFalse(SmartisaxTouchMarker.statusJson().getBoolean("supported"));

        FrameLayout root = new FrameLayout(RuntimeEnvironment.getApplication());
        DisplayMetrics metrics = root.getResources().getDisplayMetrics();
        float oldDensity = metrics.density;
        int oldWidth = metrics.widthPixels;
        int oldHeight = metrics.heightPixels;
        try {
            metrics.density = 0.5f;
            metrics.widthPixels = 0;
            metrics.heightPixels = -7;
            SmartisaxTouchMarker.attach(root);
            assertEquals(1, root.getChildCount());
            SmartisaxTouchMarker.MarkerView marker =
                    (SmartisaxTouchMarker.MarkerView) root.getChildAt(0);
            FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) marker.getLayoutParams();
            assertEquals(96, params.width);
            assertEquals(96, params.height);
            assertEquals(12, params.leftMargin);
            assertEquals(12, params.topMargin);
            assertEquals(Gravity.TOP | Gravity.LEFT, params.gravity);
            JSONObject status = SmartisaxTouchMarker.statusJson();
            assertEquals(1, status.getInt("displayWidth"));
            assertEquals(1, status.getInt("displayHeight"));
            assertEquals(96, status.getJSONObject("region").getInt("width"));
            assertEquals(96, status.getJSONObject("region").getInt("height"));
            assertSame(marker, markerReference().get());
        } finally {
            metrics.density = oldDensity;
            metrics.widthPixels = oldWidth;
            metrics.heightPixels = oldHeight;
        }
    }

    @Test
    public void flashUpdatesStateBeforeQueuedViewDispatchAndIgnoresSeq() throws Exception {
        FrameLayout root = attachRoot();
        SmartisaxTouchMarker.MarkerView marker =
                (SmartisaxTouchMarker.MarkerView) root.getChildAt(0);
        JSONObject status = SmartisaxTouchMarker.flash(null, 987654321L, 31, 47);

        assertEquals(1L, status.getLong("generation"));
        assertEquals("", status.getString("type"));
        assertEquals(31, status.getInt("inputX"));
        assertEquals(47, status.getInt("inputY"));
        assertEquals("#FF00E5FF", status.getJSONObject("color").getString("argb"));
        assertFalse(status.has("seq"));
        assertFalse(booleanField(marker, "active"));

        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertTrue(booleanField(marker, "active"));
        assertEquals(1L, longField(marker, "activeGeneration"));
        assertEquals("", stringField(marker, "activeType"));
    }

    @Test
    public void statusJsonHasExactTwentyTwoKeysAndNestedOrder() throws Exception {
        JSONObject status = SmartisaxTouchMarker.statusJson();
        assertJsonOrder(status, new String[] {
                "mode", "supported", "generation", "visible", "shownElapsedMs",
                "visibleUntilElapsedMs", "type", "drawSync", "drawUrgentBoost",
                "presentationTailCadence", "visibleMs", "lastDrawGeneration",
                "lastDrawnElapsedMs", "lastDrawLatencyMs", "drawBoostRequests",
                "drawBoostBurstFrames", "inputX", "inputY", "displayWidth",
                "displayHeight", "region", "color"
        });
        assertJsonOrder(
                status.getJSONObject("region"),
                new String[] {"left", "top", "width", "height"});
        assertJsonOrder(
                status.getJSONObject("color"),
                new String[] {"argb", "r", "g", "b"});
        assertEquals(1200L, status.getLong("visibleMs"));
        assertEquals("#FFFF00FF", status.getJSONObject("color").getString("argb"));
    }

    @Test
    public void visibilityDeadlineIsInclusive() throws Exception {
        JSONObject shown = SmartisaxTouchMarker.flash("move", 1L, 2, 3);
        long deadline = shown.getLong("visibleUntilElapsedMs");
        long remaining = deadline - SystemClock.elapsedRealtime();
        assertEquals(1200L, remaining);
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(remaining));
        assertTrue(SmartisaxTouchMarker.statusJson().getBoolean("visible"));
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1));
        assertFalse(SmartisaxTouchMarker.statusJson().getBoolean("visible"));
    }

    @Test
    public void reflashCancelsPriorHideAndKeepsLatestTwelveHundredMs() throws Exception {
        FrameLayout root = attachRoot();
        SmartisaxTouchMarker.MarkerView marker =
                (SmartisaxTouchMarker.MarkerView) root.getChildAt(0);
        SmartisaxTouchMarker.flash("down", 1L, 10, 20);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600));
        SmartisaxTouchMarker.flash("move", 2L, 11, 21);
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600));
        assertTrue(booleanField(marker, "active"));
        assertEquals(2L, longField(marker, "activeGeneration"));
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(599));
        assertTrue(booleanField(marker, "active"));
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1));
        assertFalse(booleanField(marker, "active"));
    }

    @Test
    public void detachClearsWeakOwnershipHideAndDrawListener() throws Exception {
        FrameLayout root = attachRoot();
        SmartisaxTouchMarker.MarkerView marker =
                (SmartisaxTouchMarker.MarkerView) root.getChildAt(0);
        SmartisaxTouchMarker.flash("down", 1L, 10, 20);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertNotNull(objectField(marker, "drawBoostListener"));

        SmartisaxTouchMarker.detach();
        assertFalse(SmartisaxTouchMarker.statusJson().getBoolean("supported"));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertFalse(booleanField(marker, "active"));
        assertFalse(booleanField(marker, "drawBoostArmed"));
        assertNull(objectField(marker, "drawBoostListener"));
        assertNull(markerReference().get());
    }

    @Test
    public void updateRegionClampsCoordinatesAndUsesRootBounds() throws Exception {
        FrameLayout root = attachRoot();
        SmartisaxTouchMarker.MarkerView marker =
                (SmartisaxTouchMarker.MarkerView) root.getChildAt(0);
        root.layout(0, 0, 320, 640);
        marker.layout(-5, -7, 95, 93);
        marker.updateRegion();

        JSONObject status = SmartisaxTouchMarker.statusJson();
        JSONObject region = status.getJSONObject("region");
        assertEquals(0, region.getInt("left"));
        assertEquals(0, region.getInt("top"));
        assertEquals(100, region.getInt("width"));
        assertEquals(100, region.getInt("height"));
        assertEquals(marker.getRootView().getWidth(), status.getInt("displayWidth"));
        assertEquals(marker.getRootView().getHeight(), status.getInt("displayHeight"));
    }

    @Test
    public void colorJsonUsesUppercaseArgbUsLocaleAndExactChannels() throws Exception {
        Locale prior = Locale.getDefault();
        try {
            Locale.setDefault(new Locale("tr", "TR"));
            JSONObject color = (JSONObject) invokeOuterHidden(
                    "colorJson", new Class<?>[] {int.class}, 0x80123456);
            assertJsonOrder(color, new String[] {"argb", "r", "g", "b"});
            assertEquals("#80123456", color.getString("argb"));
            assertEquals(0x12, color.getInt("r"));
            assertEquals(0x34, color.getInt("g"));
            assertEquals(0x56, color.getInt("b"));
        } finally {
            Locale.setDefault(prior);
        }
    }

    @Test
    public void drawTelemetryClampsLatencyAndNonnegativeBurstFrames() throws Exception {
        invokeOuterHidden(
                "rememberDrawSyncedBoost",
                new Class<?>[] {long.class, long.class, long.class, int.class},
                7L, 200L, 150L, -4);
        JSONObject first = SmartisaxTouchMarker.statusJson();
        assertEquals(7L, first.getLong("lastDrawGeneration"));
        assertEquals(150L, first.getLong("lastDrawnElapsedMs"));
        assertEquals(0L, first.getLong("lastDrawLatencyMs"));
        assertEquals(1L, first.getLong("drawBoostRequests"));
        assertEquals(0L, first.getLong("drawBoostBurstFrames"));

        invokeOuterHidden(
                "rememberDrawSyncedBoost",
                new Class<?>[] {long.class, long.class, long.class, int.class},
                8L, 100L, 140L, 4);
        JSONObject second = SmartisaxTouchMarker.statusJson();
        assertEquals(8L, second.getLong("lastDrawGeneration"));
        assertEquals(40L, second.getLong("lastDrawLatencyMs"));
        assertEquals(2L, second.getLong("drawBoostRequests"));
        assertEquals(4L, second.getLong("drawBoostBurstFrames"));
    }

    @Test
    public void canvasDrawKeepsFillRingAndTwoCenterCircles() throws Exception {
        SmartisaxTouchMarker.MarkerView marker =
                new SmartisaxTouchMarker.MarkerView(RuntimeEnvironment.getApplication());
        marker.layout(0, 0, 100, 100);
        setField(marker, "active", true);
        setField(marker, "activeColor", Color.rgb(255, 0, 255));
        setField(marker, "visibleUntilElapsedMs", SystemClock.elapsedRealtime() + 1000L);
        RecordingCanvas canvas = new RecordingCanvas();
        marker.draw(canvas);
        assertEquals(
                Arrays.asList(
                        "rect:0.0,0.0,100.0,100.0:" + Color.rgb(255, 0, 255),
                        "rect:2.0,2.0,98.0,98.0:" + Color.WHITE,
                        "circle:50.0,50.0,16.0:" + Color.BLACK,
                        "circle:50.0,50.0,7.0:" + Color.WHITE),
                canvas.operations);

        setField(marker, "active", false);
        RecordingCanvas inactive = new RecordingCanvas();
        marker.draw(inactive);
        assertEquals(0, inactive.operations.size());
    }

    @Test
    public void drawListenerIsOneShotAndGenerationGuarded() throws Exception {
        SmartisaxTouchMarker.MarkerView marker =
                new SmartisaxTouchMarker.MarkerView(RuntimeEnvironment.getApplication());
        setField(marker, "activeGeneration", 5L);
        invokeMarkerHidden(
                marker,
                "armDrawSyncedBoost",
                new Class<?>[] {long.class, long.class},
                5L,
                SystemClock.elapsedRealtime());
        ViewTreeObserver.OnDrawListener listener =
                (ViewTreeObserver.OnDrawListener) objectField(marker, "drawBoostListener");
        assertNotNull(listener);
        listener.onDraw();
        JSONObject once = SmartisaxTouchMarker.statusJson();
        assertEquals(5L, once.getLong("lastDrawGeneration"));
        assertEquals(1L, once.getLong("drawBoostRequests"));
        assertEquals(4L, once.getLong("drawBoostBurstFrames"));
        listener.onDraw();
        JSONObject twice = SmartisaxTouchMarker.statusJson();
        assertEquals(1L, twice.getLong("drawBoostRequests"));
        assertEquals(4L, twice.getLong("drawBoostBurstFrames"));

        setField(marker, "activeGeneration", 7L);
        invokeMarkerHidden(
                marker,
                "armDrawSyncedBoost",
                new Class<?>[] {long.class, long.class},
                6L,
                SystemClock.elapsedRealtime());
        ViewTreeObserver.OnDrawListener stale =
                (ViewTreeObserver.OnDrawListener) objectField(marker, "drawBoostListener");
        stale.onDraw();
        assertEquals(1L, SmartisaxTouchMarker.statusJson().getLong("drawBoostRequests"));
        invokeMarkerHidden(marker, "removeDrawBoostListener", new Class<?>[] {});
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void privateMainDispatcherDefersThenAppliesShowState() throws Exception {
        SmartisaxTouchMarker.MarkerView marker =
                new SmartisaxTouchMarker.MarkerView(RuntimeEnvironment.getApplication());
        Class<?> mainType = privateOuterType("MainDispatcher");
        Class<?> hideType = privateOuterType("HideDispatcher");
        final Runnable[] queued = new Runnable[1];
        Object main = Proxy.newProxyInstance(
                OWNER.getClassLoader(),
                new Class<?>[] {mainType},
                (proxy, method, arguments) -> {
                    queued[0] = (Runnable) arguments[0];
                    return null;
                });
        Object hide = Proxy.newProxyInstance(
                OWNER.getClassLoader(),
                new Class<?>[] {hideType},
                (proxy, method, arguments) -> null);

        invokeMarkerHidden(
                marker,
                "show",
                new Class<?>[] {
                        long.class, int.class, String.class, long.class, int.class, int.class,
                        long.class, mainType, hideType
                },
                9L, Color.CYAN, null, 123456L, 17, 23, 400L, main, hide);
        assertNotNull(queued[0]);
        assertFalse(booleanField(marker, "active"));

        queued[0].run();
        assertTrue(booleanField(marker, "active"));
        assertEquals(9L, longField(marker, "activeGeneration"));
        assertEquals("", stringField(marker, "activeType"));
        assertEquals(17, intField(marker, "inputX"));
        assertEquals(23, intField(marker, "inputY"));
        assertEquals(1600L, longField(marker, "visibleUntilElapsedMs"));
    }

    @Test
    public void privateHideDispatcherCancelsThenSchedulesExactDeadline() throws Exception {
        SmartisaxTouchMarker.MarkerView marker =
                new SmartisaxTouchMarker.MarkerView(RuntimeEnvironment.getApplication());
        Class<?> mainType = privateOuterType("MainDispatcher");
        Class<?> hideType = privateOuterType("HideDispatcher");
        ArrayList<String> calls = new ArrayList<>();
        final Runnable[] scheduled = new Runnable[1];
        Object main = Proxy.newProxyInstance(
                OWNER.getClassLoader(),
                new Class<?>[] {mainType},
                (proxy, method, arguments) -> {
                    ((Runnable) arguments[0]).run();
                    return null;
                });
        Object hide = Proxy.newProxyInstance(
                OWNER.getClassLoader(),
                new Class<?>[] {hideType},
                (proxy, method, arguments) -> {
                    if ("cancel".equals(method.getName())) {
                        calls.add("cancel");
                    } else if ("schedule".equals(method.getName())) {
                        calls.add("schedule:" + arguments[1]);
                        scheduled[0] = (Runnable) arguments[0];
                    }
                    return null;
                });

        invokeMarkerHidden(
                marker,
                "show",
                new Class<?>[] {
                        long.class, int.class, String.class, long.class, int.class, int.class,
                        long.class, mainType, hideType
                },
                4L, Color.MAGENTA, "move", 8L, 3, 5, 700L, main, hide);
        assertEquals(Arrays.asList("cancel", "schedule:1200"), calls);
        assertSame(objectField(marker, "hide"), scheduled[0]);
        assertTrue(booleanField(marker, "active"));
        scheduled[0].run();
        assertFalse(booleanField(marker, "active"));
    }

    @Test
    public void privateDrawDispatcherOrdersTelemetryUrgentBurstAndGuardsGeneration()
            throws Exception {
        SmartisaxTouchMarker.MarkerView marker =
                new SmartisaxTouchMarker.MarkerView(RuntimeEnvironment.getApplication());
        Class<?> boostType = privateOuterType("DrawBoostDispatcher");
        ArrayList<String> calls = new ArrayList<>();
        Object boost = Proxy.newProxyInstance(
                OWNER.getClassLoader(),
                new Class<?>[] {boostType},
                (proxy, method, arguments) -> {
                    if ("remember".equals(method.getName())) {
                        calls.add(
                                "remember:" + arguments[0] + ":" + arguments[1] + ":"
                                        + arguments[3]);
                    } else if ("urgent".equals(method.getName())) {
                        calls.add("urgent:" + arguments[0]);
                    } else if ("burst".equals(method.getName())) {
                        calls.add("burst:" + arguments[0] + ":" + arguments[1]);
                    }
                    return null;
                });
        setField(marker, "activeGeneration", 41L);
        invokeMarkerHidden(
                marker,
                "armDrawSyncedBoost",
                new Class<?>[] {long.class, long.class, boostType},
                41L,
                900L,
                boost);
        ViewTreeObserver.OnDrawListener listener =
                (ViewTreeObserver.OnDrawListener) objectField(marker, "drawBoostListener");
        listener.onDraw();
        assertEquals(3, calls.size());
        assertTrue(calls.get(0).startsWith("remember:41:900:4"));
        assertEquals("urgent:touch-marker-drawn-urgent", calls.get(1));
        assertEquals("burst:touch-marker-drawn-burst-presentation-tail:4", calls.get(2));
        listener.onDraw();
        assertEquals(3, calls.size());

        setField(marker, "activeGeneration", 43L);
        invokeMarkerHidden(
                marker,
                "armDrawSyncedBoost",
                new Class<?>[] {long.class, long.class, boostType},
                42L,
                901L,
                boost);
        ((ViewTreeObserver.OnDrawListener) objectField(marker, "drawBoostListener")).onDraw();
        assertEquals(3, calls.size());
        invokeMarkerHidden(marker, "removeDrawBoostListener", new Class<?>[] {});
    }

    private static FrameLayout attachRoot() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        activity.setContentView(root);
        SmartisaxTouchMarker.attach(root);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        return root;
    }

    private static void assertStaticMethod(
            String name,
            Class<?> returnType,
            Class<?>[] parameterTypes,
            Class<?>... exceptionTypes) throws Exception {
        Method method = OWNER.getDeclaredMethod(name, parameterTypes);
        assertTrue(Modifier.isStatic(method.getModifiers()));
        assertEquals(returnType, method.getReturnType());
        assertArrayEquals(exceptionTypes, method.getExceptionTypes());
    }

    private static void assertJsonOrder(JSONObject object, String[] expected) throws Exception {
        JSONArray names = object.names();
        assertNotNull(names);
        assertEquals(expected.length, names.length());
        for (int index = 0; index < expected.length; index++) {
            assertEquals(expected[index], names.getString(index));
        }
    }

    private static Object invokeOuterHidden(
            String name, Class<?>[] parameterTypes, Object... arguments) throws Exception {
        try {
            Method method = OWNER.getDeclaredMethod(name, parameterTypes);
            method.setAccessible(true);
            return method.invoke(null, arguments);
        } catch (NoSuchMethodException javaShapeMissing) {
            Class<?> companion = Class.forName(OWNER.getName() + "$Companion");
            Method method = companion.getDeclaredMethod(name, parameterTypes);
            method.setAccessible(true);
            Field field = OWNER.getDeclaredField("Companion");
            field.setAccessible(true);
            return method.invoke(field.get(null), arguments);
        }
    }

    private static Object invokeMarkerHidden(
            Object marker, String name, Class<?>[] parameterTypes, Object... arguments)
            throws Exception {
        Method method = marker.getClass().getDeclaredMethod(name, parameterTypes);
        method.setAccessible(true);
        return method.invoke(marker, arguments);
    }

    private static Class<?> privateOuterType(String simpleName) throws Exception {
        return Class.forName(OWNER.getName() + "$" + simpleName);
    }

    private static WeakReference<?> markerReference() throws Exception {
        Field field = OWNER.getDeclaredField("markerRef");
        field.setAccessible(true);
        return (WeakReference<?>) field.get(null);
    }

    private static boolean booleanField(Object target, String name) throws Exception {
        return (Boolean) field(target.getClass(), name).get(target);
    }

    private static long longField(Object target, String name) throws Exception {
        return (Long) field(target.getClass(), name).get(target);
    }

    private static int intField(Object target, String name) throws Exception {
        return (Integer) field(target.getClass(), name).get(target);
    }

    private static String stringField(Object target, String name) throws Exception {
        return (String) field(target.getClass(), name).get(target);
    }

    private static Object objectField(Object target, String name) throws Exception {
        return field(target.getClass(), name).get(target);
    }

    private static Field field(Class<?> owner, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = field(target.getClass(), name);
        field.set(target, value);
    }

    private static void setStatic(String name, Object value) throws Exception {
        Field field = field(OWNER, name);
        field.set(null, value);
    }

    private static void resetState() throws Exception {
        setStatic("markerRef", new WeakReference<SmartisaxTouchMarker.MarkerView>(null));
        setStatic("generation", 0L);
        setStatic("lastShownElapsedMs", 0L);
        setStatic("lastVisibleUntilElapsedMs", 0L);
        setStatic("lastColor", Color.rgb(255, 0, 255));
        setStatic("lastLeft", 0);
        setStatic("lastTop", 0);
        setStatic("lastWidth", 0);
        setStatic("lastHeight", 0);
        setStatic("lastDisplayWidth", 1080);
        setStatic("lastDisplayHeight", 2340);
        setStatic("lastInputX", 0);
        setStatic("lastInputY", 0);
        setStatic("lastType", "");
        setStatic("lastDrawGeneration", 0L);
        setStatic("lastDrawnElapsedMs", 0L);
        setStatic("lastDrawLatencyMs", 0L);
        setStatic("drawBoostRequests", 0L);
        setStatic("drawBoostBurstFrames", 0L);
    }

    private static final class RecordingCanvas extends Canvas {
        final ArrayList<String> operations = new ArrayList<>();

        @Override
        public void drawRect(float left, float top, float right, float bottom, Paint paint) {
            operations.add(
                    "rect:" + left + "," + top + "," + right + "," + bottom + ":"
                            + paint.getColor());
        }

        @Override
        public void drawCircle(float centerX, float centerY, float radius, Paint paint) {
            operations.add(
                    "circle:" + centerX + "," + centerY + "," + radius + ":"
                            + paint.getColor());
        }
    }
}
