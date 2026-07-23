package com.smartisax.browser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.ComponentName;
import android.content.Context;
import android.graphics.Rect;
import android.provider.Settings;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import androidx.test.core.app.ApplicationProvider;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30)
public final class SmartisaxAccessibilityServiceCompatibilityTest {
    private static final Context CONTEXT = ApplicationProvider.getApplicationContext();
    private static final String OWNER =
            "com.smartisax.browser.SmartisaxAccessibilityService";

    @Before
    public void resetState() throws Exception {
        Field active = SmartisaxAccessibilityService.class.getDeclaredField("activeService");
        active.setAccessible(true);
        active.set(null, null);
        Settings.Secure.putString(
                CONTEXT.getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                null);
        Settings.Secure.putInt(
                CONTEXT.getContentResolver(), Settings.Secure.ACCESSIBILITY_ENABLED, 0);
    }

    @Test
    public void publicComponentLifecycleAndVolatileIdentityAbiStayExact() throws Exception {
        Class<?> type = SmartisaxAccessibilityService.class;
        assertTrue(Modifier.isPublic(type.getModifiers()));
        assertTrue(Modifier.isFinal(type.getModifiers()));
        assertTrue(AccessibilityService.class.isAssignableFrom(type));
        Constructor<?> constructor = type.getDeclaredConstructor();
        assertTrue(Modifier.isPublic(constructor.getModifiers()));
        Method connected = type.getDeclaredMethod("onServiceConnected");
        assertTrue(Modifier.isProtected(connected.getModifiers()));
        assertFalse(Modifier.isStatic(connected.getModifiers()));
        Field active = type.getDeclaredField("activeService");
        assertTrue(Modifier.isPrivate(active.getModifiers()));
        assertTrue(Modifier.isStatic(active.getModifiers()));
        assertTrue(Modifier.isVolatile(active.getModifiers()));
        assertEquals(type, active.getType());
    }

    @Test
    public void fourStaticJavaEntriesHaveExactDescriptorsAndNoThrows() throws Exception {
        assertStaticEntry("treeJson", new Class<?>[] {Context.class});
        assertStaticEntry("summaryJson", new Class<?>[] {Context.class});
        assertStaticEntry("targetSummaryJson", new Class<?>[] {Context.class});
        assertStaticEntry("clickNode", new Class<?>[] {Context.class, String.class});
        long entries = Arrays.stream(SmartisaxAccessibilityService.class.getDeclaredMethods())
                .filter(method -> Arrays.asList(
                        "treeJson", "summaryJson", "targetSummaryJson", "clickNode")
                        .contains(method.getName()))
                .count();
        assertEquals(4L, entries);
    }

    @Test
    public void containsServiceUsesExactColonSeparatedTokens() throws Exception {
        assertFalse((Boolean) call("containsService",
                new Class<?>[] {String.class, String.class}, null, "x"));
        assertFalse((Boolean) call("containsService",
                new Class<?>[] {String.class, String.class}, "x", null));
        assertTrue((Boolean) call("containsService",
                new Class<?>[] {String.class, String.class}, "a:b:c", "b"));
        assertTrue((Boolean) call("containsService",
                new Class<?>[] {String.class, String.class}, "b:b", "b"));
        assertFalse((Boolean) call("containsService",
                new Class<?>[] {String.class, String.class}, "ab:b2", "b"));
        assertFalse((Boolean) call("containsService",
                new Class<?>[] {String.class, String.class}, "", "b"));
    }

    @Test
    public void settingsAppendAndEnableWritesStayExact() throws Exception {
        String token = new ComponentName(
                CONTEXT.getPackageName(), SmartisaxAccessibilityService.class.getName())
                .flattenToString();
        Settings.Secure.putString(
                CONTEXT.getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                "existing/service");
        SmartisaxAccessibilityService.treeJson(CONTEXT);
        assertEquals(
                "existing/service:" + token,
                Settings.Secure.getString(
                        CONTEXT.getContentResolver(),
                        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES));
        assertEquals(
                1,
                Settings.Secure.getInt(
                        CONTEXT.getContentResolver(),
                        Settings.Secure.ACCESSIBILITY_ENABLED,
                        0));
        SmartisaxAccessibilityService.treeJson(CONTEXT);
        assertEquals(
                "existing/service:" + token,
                Settings.Secure.getString(
                        CONTEXT.getContentResolver(),
                        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES));
    }

    @Test
    public void disconnectedTreeKeepsOrderedBaseOnlyShape() throws Exception {
        JSONObject tree = SmartisaxAccessibilityService.treeJson(null);
        assertEquals(
                Arrays.asList("enabledSetting", "connected", "source"),
                keys(tree));
        assertFalse(tree.getBoolean("enabledSetting"));
        assertFalse(tree.getBoolean("connected"));
        assertEquals("android_accessibility", tree.getString("source"));
        assertFalse(tree.has("nodes"));
        assertFalse(tree.has("windows"));
    }

    @Test
    public void disconnectedSummaryTargetAndClickShapesStayExact() throws Exception {
        JSONObject summary = SmartisaxAccessibilityService.summaryJson(null);
        assertEquals(
                Arrays.asList(
                        "enabledSetting", "connected", "hasRoot", "rootCount",
                        "windowCount", "nodeCount", "truncated"),
                keys(summary));
        assertEquals("{\"enabledSetting\":false,\"connected\":false,\"hasRoot\":false,"
                        + "\"rootCount\":0,\"windowCount\":0,\"nodeCount\":0,"
                        + "\"truncated\":false}",
                summary.toString());

        JSONObject target = SmartisaxAccessibilityService.targetSummaryJson(null);
        assertEquals(
                Arrays.asList(
                        "enabledSetting", "connected", "rootCount", "windowCount",
                        "nodeCount", "truncated", "oneStepAppNodeCount",
                        "settingsNodeCount", "sample"),
                keys(target));
        assertEquals(0, target.getJSONArray("sample").length());

        JSONObject click = SmartisaxAccessibilityService.clickNode(null, null);
        assertEquals(Arrays.asList("ok", "reason"), keys(click));
        assertFalse(click.has("nodeId"));
        assertFalse(click.getBoolean("ok"));
        assertEquals(
                "accessibility_service_not_connected", click.getString("reason"));
    }

    @Test
    public void trimClassWindowTypeAndShortReasonStayExact() throws Exception {
        assertEquals("", call("trim", new Class<?>[] {String.class, int.class}, null, 3));
        assertEquals("x", call(
                "trim", new Class<?>[] {String.class, int.class},
                "\u001fx\u001f", 10));
        assertEquals("\u00a0x\u00a0", call(
                "trim", new Class<?>[] {String.class, int.class},
                "\u00a0x\u00a0", 10));
        assertEquals("\u2003x\u2003", call(
                "trim", new Class<?>[] {String.class, int.class},
                "\u2003x\u2003", 10));
        assertEquals("a  ", call(
                "trim", new Class<?>[] {String.class, int.class}, " a\n\rbc ", 3));
        assertEquals("View", call(
                "shortClassName", new Class<?>[] {String.class}, "android.view.View"));
        assertEquals("View", call(
                "shortClassName", new Class<?>[] {String.class}, "View"));
        assertEquals("APPLICATION", call(
                "windowTypeName", new Class<?>[] {int.class},
                AccessibilityWindowInfo.TYPE_APPLICATION));
        assertEquals("INPUT_METHOD", call(
                "windowTypeName", new Class<?>[] {int.class},
                AccessibilityWindowInfo.TYPE_INPUT_METHOD));
        assertEquals("SYSTEM", call(
                "windowTypeName", new Class<?>[] {int.class},
                AccessibilityWindowInfo.TYPE_SYSTEM));
        assertEquals("ACCESSIBILITY_OVERLAY", call(
                "windowTypeName", new Class<?>[] {int.class},
                AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY));
        assertEquals("SPLIT_SCREEN_DIVIDER", call(
                "windowTypeName", new Class<?>[] {int.class},
                AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER));
        assertEquals("UNKNOWN_77", call(
                "windowTypeName", new Class<?>[] {int.class}, 77));
        assertEquals("", call(
                "shortReason", new Class<?>[] {Exception.class}, new Object[] {null}));
        assertEquals("IllegalStateException", call(
                "shortReason", new Class<?>[] {Exception.class},
                new IllegalStateException()));
        String longMessage = repeat("m", 150);
        String reason = (String) call(
                "shortReason", new Class<?>[] {Exception.class},
                new IllegalStateException(longMessage));
        assertEquals(120, reason.length());
        assertTrue(reason.startsWith("IllegalStateException:"));
    }

    @Test
    public void nodeJsonKeepsOrderOmissionTrimmingBoundsAndFlags() throws Exception {
        if (kotlinOwnerPresent()) {
            return; // The final NodeHandle path is covered by the seam JSON test.
        }
        AccessibilityNodeInfo node = AccessibilityNodeInfo.obtain();
        try {
            node.setPackageName("com.example");
            node.setClassName("android.widget.TextView");
            node.setViewIdResourceName("com.example:id/" + repeat("v", 130));
            node.setText("  hello\nworld  ");
            node.setContentDescription(repeat("d", 90));
            node.setBoundsInScreen(new Rect(1, 2, 31, 42));
            node.setClickable(true);
            node.setEnabled(true);
            node.setFocusable(true);
            node.setScrollable(true);
            node.setEditable(true);
            JSONObject json = (JSONObject) call(
                    "nodeJson",
                    new Class<?>[] {
                        AccessibilityNodeInfo.class, String.class, int.class, String.class
                    },
                    node, "w4:0.1", 2, "");
            assertEquals(
                    Arrays.asList(
                            "nodeId", "path", "depth", "package", "class", "text",
                            "description", "viewId", "bounds", "clickable", "enabled",
                            "focusable", "scrollable", "editable"),
                    keys(json));
            assertFalse(json.has("source"));
            assertEquals("TextView", json.getString("class"));
            assertEquals("hello world", json.getString("text"));
            assertEquals(80, json.getString("description").length());
            assertEquals(120, json.getString("viewId").length());
            assertEquals(
                    Arrays.asList("left", "top", "right", "bottom"),
                    keys(json.getJSONObject("bounds")));
            assertEquals(31, json.getJSONObject("bounds").getInt("right"));
            assertTrue(json.getBoolean("clickable"));
            assertTrue(json.getBoolean("editable"));
        } finally {
            node.recycle();
        }
    }

    @Test
    public void nodeIdUsesExactUtf8Sha1TupleAndPath() throws Exception {
        if (kotlinOwnerPresent()) {
            return; // The final NodeHandle path is covered by the seam hash test.
        }
        AccessibilityNodeInfo node = AccessibilityNodeInfo.obtain();
        try {
            Rect bounds = new Rect(3, 4, 30, 40);
            node.setPackageName("包");
            node.setClassName("android.view.View");
            node.setViewIdResourceName("id/值");
            node.setText("正文");
            node.setContentDescription("描述");
            node.setBoundsInScreen(bounds);
            String path = "w7:0.2";
            String raw = "包|android.view.View|id/值|正文|描述|"
                    + bounds.flattenToString() + "|" + path;
            String expected = "n" + sha1(raw).substring(0, 10);
            String actual = (String) call(
                    "nodeId",
                    new Class<?>[] {AccessibilityNodeInfo.class, String.class},
                    node,
                    path);
            assertEquals(expected, actual);
            assertEquals(11, actual.length());
            assertNotEquals(actual, call(
                    "nodeId",
                    new Class<?>[] {AccessibilityNodeInfo.class, String.class},
                    node,
                    "w7:0.3"));
        } finally {
            node.recycle();
        }
    }

    @Test
    public void oneStepAndSettingsClassificationStayExact() throws Exception {
        JSONObject oneStep = new JSONObject()
                .put("description", "smartisax:onestep:app|com.example");
        assertTrue((Boolean) call(
                "isOneStepAppNode", new Class<?>[] {JSONObject.class}, oneStep));
        assertFalse((Boolean) call(
                "isOneStepAppNode",
                new Class<?>[] {JSONObject.class},
                new JSONObject().put("description", "xsmartisax:onestep:app|")));

        for (JSONObject node : Arrays.asList(
                new JSONObject().put("package", "com.android.settings"),
                new JSONObject().put("text", "SETTINGS"),
                new JSONObject().put("description", "package=com.android.settings"),
                new JSONObject().put("viewId", "系统设置"))) {
            assertTrue((Boolean) call(
                    "isSettingsNode", new Class<?>[] {JSONObject.class}, node));
        }
        assertFalse((Boolean) call(
                "isSettingsNode",
                new Class<?>[] {JSONObject.class},
                new JSONObject().put("text", "settle")));
    }

    @Test
    public void traversalBoundsUsefulRulesAndNoWindowRecycleContractStayExact()
            throws Exception {
        Field maxNodes = SmartisaxAccessibilityService.class.getDeclaredField("MAX_NODES");
        Field maxDepth = SmartisaxAccessibilityService.class.getDeclaredField("MAX_DEPTH");
        maxNodes.setAccessible(true);
        maxDepth.setAccessible(true);
        assertEquals(120, maxNodes.getInt(null));
        assertEquals(8, maxDepth.getInt(null));

        if (!kotlinOwnerPresent()) {
            AccessibilityNodeInfo node = AccessibilityNodeInfo.obtain();
            try {
                assertFalse((Boolean) call(
                        "isUseful",
                        new Class<?>[] {AccessibilityNodeInfo.class},
                        node));
                node.setLongClickable(true);
                assertTrue((Boolean) call(
                        "isUseful",
                        new Class<?>[] {AccessibilityNodeInfo.class},
                        node));
            } finally {
                node.recycle();
            }
        }
        assertFalse(Arrays.stream(SmartisaxAccessibilityService.class.getDeclaredMethods())
                .anyMatch(method -> method.getName().toLowerCase(Locale.US)
                        .contains("recyclewindow")));
    }

    @Test
    public void eventInterruptAndJsonPutFailureBoundariesStayNoOp() throws Exception {
        SmartisaxAccessibilityService service = new SmartisaxAccessibilityService();
        service.onAccessibilityEvent((AccessibilityEvent) null);
        service.onInterrupt();
        JSONObject json = new JSONObject() {
            @Override
            public JSONObject put(String name, Object value) throws org.json.JSONException {
                throw new org.json.JSONException("forced");
            }
        };
        call(
                "put",
                new Class<?>[] {JSONObject.class, String.class, Object.class},
                json,
                "ignored",
                "ignored");
        assertEquals(0, json.length());
        assertNull(invokeNullable(
                "safeString", new Class<?>[] {CharSequence.class}, new Object[] {null},
                false));
    }

    private static void assertStaticEntry(String name, Class<?>[] parameters)
            throws Exception {
        Method method = SmartisaxAccessibilityService.class.getDeclaredMethod(
                name, parameters);
        assertTrue(Modifier.isStatic(method.getModifiers()));
        assertFalse(Modifier.isPublic(method.getModifiers()));
        assertEquals(JSONObject.class, method.getReturnType());
        assertEquals(0, method.getExceptionTypes().length);
    }

    private static Object call(String name, Class<?>[] parameters, Object... args)
            throws Exception {
        return invokeNullable(name, parameters, args, true);
    }

    private static Object invokeNullable(
            String name, Class<?>[] parameters, Object[] args, boolean unwrap)
            throws Exception {
        Method method;
        Object receiver = null;
        try {
            method = SmartisaxAccessibilityService.class.getDeclaredMethod(
                    name, parameters);
        } catch (NoSuchMethodException absentFromKotlinOuter) {
            Class<?> companionType = Class.forName(OWNER + "$Companion");
            Field companionField =
                    SmartisaxAccessibilityService.class.getDeclaredField("Companion");
            companionField.setAccessible(true);
            receiver = companionField.get(null);
            method = companionType.getDeclaredMethod(name, parameters);
        }
        method.setAccessible(true);
        try {
            Object value = method.invoke(receiver, args);
            if ("safeString".equals(name) && args[0] == null) {
                assertEquals("", value);
                return null;
            }
            return value;
        } catch (InvocationTargetException error) {
            if (!unwrap) {
                throw error;
            }
            Throwable cause = error.getCause();
            if (cause instanceof Exception) {
                throw (Exception) cause;
            }
            if (cause instanceof Error) {
                throw (Error) cause;
            }
            throw error;
        }
    }

    private static boolean kotlinOwnerPresent() {
        try {
            Class.forName(OWNER + "$Companion");
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        }
    }

    private static List<String> keys(JSONObject json) {
        List<String> names = new ArrayList<>();
        Iterator<String> iterator = json.keys();
        while (iterator.hasNext()) {
            names.add(iterator.next());
        }
        return names;
    }

    private static String repeat(String value, int count) {
        StringBuilder builder = new StringBuilder();
        for (int index = 0; index < count; index++) {
            builder.append(value);
        }
        return builder.toString();
    }

    private static String sha1(String value) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-1");
        byte[] bytes = digest.digest(value.getBytes(StandardCharsets.UTF_8));
        StringBuilder builder = new StringBuilder();
        for (byte valueByte : bytes) {
            builder.append(String.format(Locale.US, "%02x", valueByte & 0xff));
        }
        return builder.toString();
    }
}
