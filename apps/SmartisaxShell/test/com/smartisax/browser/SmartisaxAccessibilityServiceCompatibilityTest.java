package com.smartisax.browser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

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
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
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
    private static final String COMPANION_BINARY = OWNER + "$Companion";
    private static final String RUNTIME_BINARY = OWNER + "$Runtime";
    private static final String SERVICE_BINARY = OWNER + "$ServiceHandle";
    private static final String WINDOW_BINARY = OWNER + "$WindowHandle";
    private static final String NODE_BINARY = OWNER + "$NodeHandle";
    private static final String LIFECYCLE_BINARY = OWNER + "$LifecycleRuntime";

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
        SERVICE_SCRIPTS.clear();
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
        assertStaticEntry("treeJson", new Class<?>[] {Context.class}, true);
        assertStaticEntry("summaryJson", new Class<?>[] {Context.class}, true);
        assertStaticEntry("targetSummaryJson", new Class<?>[] {Context.class}, true);
        assertStaticEntry(
                "clickNode", new Class<?>[] {Context.class, String.class}, true);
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

    @Test
    public void seamLifecyclePublishesIdentityBeforeInfoAndClearsByIdentity()
            throws Exception {
        requireCompanion();
        SmartisaxAccessibilityService first = new SmartisaxAccessibilityService();
        SmartisaxAccessibilityService second = new SmartisaxAccessibilityService();
        List<AccessibilityServiceInfo> published = new ArrayList<>();
        Object lifecycle = proxy(type(LIFECYCLE_BINARY), (proxy, method, args) -> {
            assertEquals("publish", method.getName());
            assertSame(args[0], activeService());
            published.add((AccessibilityServiceInfo) args[1]);
            return null;
        });
        invokeCompanion(
                "connect",
                new Class<?>[] {
                    SmartisaxAccessibilityService.class, type(LIFECYCLE_BINARY)
                },
                first,
                lifecycle);
        assertSame(first, activeService());
        assertEquals(1, published.size());
        AccessibilityServiceInfo info = published.get(0);
        assertEquals(
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                        | AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                        | AccessibilityEvent.TYPE_WINDOWS_CHANGED,
                info.eventTypes);
        assertEquals(AccessibilityServiceInfo.FEEDBACK_GENERIC, info.feedbackType);
        assertEquals(
                AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
                        | AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
                        | AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS,
                info.flags);
        assertEquals(80L, info.notificationTimeout);

        invokeCompanion(
                "connect",
                new Class<?>[] {
                    SmartisaxAccessibilityService.class, type(LIFECYCLE_BINARY)
                },
                second,
                lifecycle);
        invokeCompanion(
                "clearActive",
                new Class<?>[] {SmartisaxAccessibilityService.class},
                first);
        assertSame(second, activeService());
        invokeCompanion(
                "clearActive",
                new Class<?>[] {SmartisaxAccessibilityService.class},
                second);
        assertNull(activeService());
    }

    @Test
    public void seamSettingsColonWritesSwallowExceptionButPropagateError()
            throws Exception {
        requireCompanion();
        RuntimeScript script = new RuntimeScript();
        script.token = "pkg/Service";
        script.enabled = "old/Service";
        JSONObject tree = treeWith(script);
        assertEquals(Arrays.asList(
                "writeEnabled:old/Service:pkg/Service", "writeAccessibility:1"),
                script.calls);
        assertTrue(tree.getBoolean("enabledSetting"));
        assertEquals("old/Service:pkg/Service", script.enabled);

        script.calls.clear();
        treeWith(script);
        assertEquals(
                Collections.singletonList("writeAccessibility:1"), script.calls);

        RuntimeScript exception = new RuntimeScript();
        exception.readFailure = new IllegalStateException("denied");
        JSONObject degraded = treeWith(exception);
        assertFalse(degraded.getBoolean("enabledSetting"));
        assertEquals(Arrays.asList("enabledSetting", "connected", "source"), keys(degraded));

        RuntimeScript fatal = new RuntimeScript();
        fatal.readError = new AssertionError("must-propagate");
        AssertionError error = assertThrows(
                AssertionError.class, () -> treeWith(fatal));
        assertEquals("must-propagate", error.getMessage());
    }

    @Test
    public void seamTreeCombinesActiveAndWindowRootsIncludingDuplicates()
            throws Exception {
        requireCompanion();
        NodeScript active = usefulNode("duplicate");
        NodeScript duplicateWindow = usefulNode("duplicate");
        WindowScript window = new WindowScript(7, duplicateWindow);
        RuntimeScript runtime = new RuntimeScript();
        runtime.service = service(active, Arrays.asList(window.proxy()));
        JSONObject tree = treeWith(runtime);
        assertEquals(Arrays.asList(
                "enabledSetting", "connected", "source", "hasActiveRoot", "hasRoot",
                "rootCount", "windowCount", "windows", "nodeCount", "truncated",
                "nodes"), keys(tree));
        assertEquals(2, tree.getInt("rootCount"));
        assertEquals(1, tree.getInt("windowCount"));
        assertEquals(2, tree.getInt("nodeCount"));
        assertEquals("0", tree.getJSONArray("nodes").getJSONObject(0).getString("path"));
        assertEquals(
                "w7:0", tree.getJSONArray("nodes").getJSONObject(1).getString("path"));
        assertEquals(
                "android_accessibility_active_plus_windows", tree.getString("source"));
        assertEquals(1, active.recycles);
        assertEquals(1, duplicateWindow.recycles);
        assertEquals(1, window.rootCalls);
        assertFalse(window.calls.contains("recycle"));
    }

    @Test
    public void seamTraversalIncludesDepthEightCapsAt120AndRecyclesAcquisitions()
            throws Exception {
        requireCompanion();
        NodeScript chain = usefulNode("d0");
        NodeScript cursor = chain;
        List<NodeScript> descendants = new ArrayList<>();
        for (int depth = 1; depth <= 9; depth++) {
            NodeScript child = usefulNode("d" + depth);
            cursor.children.add(child);
            descendants.add(child);
            cursor = child;
        }
        RuntimeScript depthRuntime = new RuntimeScript();
        depthRuntime.service = service(chain, Collections.emptyList());
        JSONObject depthTree = treeWith(depthRuntime);
        assertEquals(9, depthTree.getInt("nodeCount"));
        assertEquals(
                8,
                depthTree.getJSONArray("nodes").getJSONObject(8).getInt("depth"));
        assertEquals(1, descendants.get(8).recycles);
        assertEquals(1, chain.recycles);

        NodeScript wide = usefulNode("root");
        for (int index = 0; index < 130; index++) {
            wide.children.add(usefulNode("child-" + index));
        }
        RuntimeScript capRuntime = new RuntimeScript();
        capRuntime.service = service(wide, Collections.emptyList());
        JSONObject capped = treeWith(capRuntime);
        assertEquals(120, capped.getInt("nodeCount"));
        assertTrue(capped.getBoolean("truncated"));
        assertEquals(119, wide.childCalls);
        assertEquals(1, wide.recycles);
        for (int index = 0; index < 119; index++) {
            assertEquals(1, wide.children.get(index).recycles);
        }
        for (int index = 119; index < 130; index++) {
            assertEquals(0, wide.children.get(index).recycles);
        }

        NodeScript longClickableOnly = new NodeScript("");
        longClickableOnly.text = "";
        longClickableOnly.longClickable = true;
        RuntimeScript longClickableRuntime = new RuntimeScript();
        longClickableRuntime.service =
                service(longClickableOnly, Collections.emptyList());
        JSONObject longClickableTree = treeWith(longClickableRuntime);
        assertEquals(1, longClickableTree.getInt("nodeCount"));
        JSONObject longClickableJson =
                longClickableTree.getJSONArray("nodes").getJSONObject(0);
        assertFalse(longClickableJson.getBoolean("clickable"));
        assertEquals("", longClickableJson.getString("text"));
    }

    @Test
    public void seamWindowNullAndRuntimeErrorsKeepExactJson() throws Exception {
        requireCompanion();
        WindowScript failed = new WindowScript(3, null);
        failed.rootFailure = new IllegalStateException("root exploded");
        WindowScript empty = new WindowScript(4, null);
        RuntimeScript runtime = new RuntimeScript();
        runtime.service = service(
                null, Arrays.asList(failed.proxy(), null, empty.proxy()));
        JSONObject tree = treeWith(runtime);
        assertFalse(tree.getBoolean("hasActiveRoot"));
        assertEquals(0, tree.getInt("rootCount"));
        assertEquals(2, tree.getInt("windowCount"));
        JSONObject failedJson = tree.getJSONArray("windows").getJSONObject(0);
        assertEquals(
                Arrays.asList(
                        "id", "type", "active", "focused", "layer", "title",
                        "bounds", "rootError"),
                keys(failedJson));
        assertEquals(
                "IllegalStateException:root exploded",
                failedJson.getString("rootError"));
        assertFalse(failedJson.has("hasRoot"));
        assertFalse(
                tree.getJSONArray("windows").getJSONObject(1).getBoolean("hasRoot"));

        RuntimeScript windowsFailure = new RuntimeScript();
        windowsFailure.service = service(null, Collections.emptyList());
        windowsFailure.windowsFailure = new IllegalStateException("list");
        JSONObject degraded = treeWith(windowsFailure);
        assertEquals(0, degraded.getInt("windowCount"));
        assertEquals(0, degraded.getInt("rootCount"));

        AccessibilityWindowInfo platformWindow = AccessibilityWindowInfo.obtain();
        try {
            assertNull(invokeCompanion(
                    "adaptWindows",
                    new Class<?>[] {List.class},
                    new Object[] {null}));
            @SuppressWarnings("unchecked")
            List<Object> adapted = (List<Object>) invokeCompanion(
                    "adaptWindows",
                    new Class<?>[] {List.class},
                    Arrays.asList(null, platformWindow, null));
            assertEquals(1, adapted.size());
            assertTrue(adapted.get(0).getClass().getName()
                    .contains("AndroidWindowHandle"));
        } finally {
            platformWindow.recycle();
        }
    }

    @Test
    public void seamFindReturnsCopyAndRecyclesSearchOwnership() throws Exception {
        requireCompanion();
        NodeScript root = usefulNode("root");
        root.clickable = true;
        NodeScript copy = usefulNode("copy");
        copy.clickable = true;
        copy.clickResult = true;
        root.copy = copy;
        RuntimeScript runtime = new RuntimeScript();
        runtime.service = service(root, Collections.emptyList());
        String wanted = nodeId(root, "0");
        JSONObject result = clickWith(runtime, wanted);
        assertEquals(
                Arrays.asList(
                        "nodeId", "source", "node", "ok", "performed",
                        "clickedAncestor"),
                keys(result));
        assertEquals("active", result.getString("source"));
        assertTrue(result.getBoolean("ok"));
        assertFalse(result.getBoolean("clickedAncestor"));
        assertEquals(1, root.copyCalls);
        assertEquals(1, root.recycles);
        assertEquals(1, copy.clickCalls);
        assertEquals(1, copy.recycles);
    }

    @Test
    public void seamClickClimbsAncestorAndRecyclesEveryOwnedNode()
            throws Exception {
        requireCompanion();
        NodeScript root = usefulNode("root");
        NodeScript child = usefulNode("target");
        NodeScript targetCopy = usefulNode("target-copy");
        NodeScript ancestor = usefulNode("ancestor");
        root.children.add(child);
        child.copy = targetCopy;
        targetCopy.parent = ancestor;
        ancestor.clickable = true;
        ancestor.clickResult = true;
        RuntimeScript runtime = new RuntimeScript();
        runtime.service = service(root, Collections.emptyList());
        JSONObject result = clickWith(runtime, nodeId(child, "0.0"));
        assertTrue(result.getBoolean("ok"));
        assertTrue(result.getBoolean("performed"));
        assertTrue(result.getBoolean("clickedAncestor"));
        assertEquals("target", result.getJSONObject("node").getString("path"));
        assertEquals(1, root.recycles);
        assertEquals(1, child.recycles);
        assertEquals(1, targetCopy.recycles);
        assertEquals(1, ancestor.recycles);
        assertEquals(1, ancestor.clickCalls);
    }

    @Test
    public void seamClickFailureEnvelopesAndWindowSearchErrorsStayExact()
            throws Exception {
        requireCompanion();
        RuntimeScript disconnected = new RuntimeScript();
        JSONObject none = clickWith(disconnected, "nmissing");
        assertEquals(Arrays.asList("nodeId", "ok", "reason"), keys(none));
        assertEquals(
                "accessibility_service_not_connected", none.getString("reason"));

        RuntimeScript unavailable = new RuntimeScript();
        unavailable.service = service(null, null);
        JSONObject missing = clickWith(unavailable, "nmissing");
        assertEquals("unavailable", missing.getString("windowSearch"));
        assertEquals("accessibility_node_not_found", missing.getString("reason"));

        RuntimeScript failedWindows = new RuntimeScript();
        failedWindows.service = service(null, Collections.emptyList());
        failedWindows.windowsFailure = new IllegalStateException("windows");
        JSONObject failed = clickWith(failedWindows, "nmissing");
        assertEquals(
                "IllegalStateException:windows", failed.getString("windowSearchError"));
        assertEquals("accessibility_node_not_found", failed.getString("reason"));

        NodeScript notClickable = usefulNode("not-clickable");
        notClickable.copy = usefulNode("copy");
        RuntimeScript noParentRuntime = new RuntimeScript();
        noParentRuntime.service = service(notClickable, Collections.emptyList());
        JSONObject noParent = clickWith(noParentRuntime, nodeId(notClickable, "0"));
        assertEquals(
                "accessibility_node_not_clickable", noParent.getString("reason"));

        NodeScript rejected = usefulNode("rejected");
        rejected.clickable = true;
        NodeScript rejectedCopy = usefulNode("rejected-copy");
        rejectedCopy.clickable = true;
        rejectedCopy.clickResult = false;
        rejected.copy = rejectedCopy;
        RuntimeScript rejectedRuntime = new RuntimeScript();
        rejectedRuntime.service = service(rejected, Collections.emptyList());
        JSONObject rejection = clickWith(rejectedRuntime, nodeId(rejected, "0"));
        assertFalse(rejection.getBoolean("ok"));
        assertFalse(rejection.getBoolean("performed"));
        assertEquals("accessibility_click_rejected", rejection.getString("reason"));
    }

    @Test
    public void seamTargetSummaryCountsSamplesOrdersAndOmitsBounds()
            throws Exception {
        requireCompanion();
        JSONArray nodes = new JSONArray();
        for (int index = 0; index < 7; index++) {
            JSONObject node = new JSONObject()
                    .put("nodeId", "n" + index)
                    .put("description", index % 2 == 0
                            ? "smartisax:onestep:app|pkg" : "")
                    .put("text", index % 2 == 1 ? "Settings" : "")
                    .put("package", index >= 5 ? "com.android.settings" : "pkg")
                    .put("clickable", true)
                    .put("enabled", true);
            if (index != 0) {
                node.put("bounds", new JSONObject()
                        .put("left", index).put("top", 0)
                        .put("right", 10).put("bottom", 10));
            }
            nodes.put(node);
        }
        JSONObject tree = new JSONObject()
                .put("enabledSetting", true)
                .put("connected", true)
                .put("rootCount", 2)
                .put("windowCount", 1)
                .put("nodeCount", 7)
                .put("truncated", false)
                .put("nodes", nodes);
        JSONObject summary = (JSONObject) invokeCompanion(
                "targetSummary",
                new Class<?>[] {JSONObject.class},
                tree);
        assertEquals(Arrays.asList(
                "enabledSetting", "connected", "rootCount", "windowCount",
                "nodeCount", "truncated", "oneStepAppNodeCount",
                "settingsNodeCount", "sample"), keys(summary));
        assertEquals(4, summary.getInt("oneStepAppNodeCount"));
        assertEquals(4, summary.getInt("settingsNodeCount"));
        JSONArray sample = summary.getJSONArray("sample");
        assertEquals(5, sample.length());
        assertEquals(Arrays.asList(
                "nodeId", "description", "text", "package",
                "clickable", "enabled"), keys(sample.getJSONObject(0)));
        assertFalse(sample.getJSONObject(0).has("bounds"));
        assertTrue(sample.getJSONObject(1).has("bounds"));
    }

    @Test
    public void seamNodeWindowHashTrimAndErrorJsonStayExact() throws Exception {
        requireCompanion();
        NodeScript node = usefulNode("json");
        node.packageName = "包";
        node.className = "android.widget.TextView";
        node.viewId = "id/" + repeat("v", 130);
        node.text = " hi\nthere ";
        node.description = repeat("d", 90);
        node.bounds = new Rect(1, 2, 30, 40);
        node.editable = true;
        JSONObject json = (JSONObject) invokeCompanion(
                "nodeJson",
                new Class<?>[] {
                    type(NODE_BINARY), String.class, int.class, String.class
                },
                node.proxy(), "w9:0", 0, "");
        assertEquals(Arrays.asList(
                "nodeId", "path", "depth", "package", "class", "text",
                "description", "viewId", "bounds", "clickable", "enabled",
                "focusable", "scrollable", "editable"), keys(json));
        assertFalse(json.has("source"));
        assertEquals("hi there", json.getString("text"));
        assertEquals(80, json.getString("description").length());
        assertEquals(120, json.getString("viewId").length());
        assertTrue(json.getBoolean("editable"));
        assertEquals(nodeId(node, "w9:0"), json.getString("nodeId"));

        WindowScript window = new WindowScript(9, null);
        window.type = 77;
        window.title = repeat("t", 90);
        window.boundsFailure = new IllegalStateException("bounds");
        JSONObject windowJson = (JSONObject) invokeCompanion(
                "windowJson",
                new Class<?>[] {type(WINDOW_BINARY)},
                window.proxy());
        assertEquals(Arrays.asList(
                "id", "type", "active", "focused", "layer", "title", "bounds"),
                keys(windowJson));
        assertEquals("UNKNOWN_77", windowJson.getString("type"));
        assertEquals(80, windowJson.getString("title").length());
        assertEquals(0, windowJson.getJSONObject("bounds").getInt("right"));
        assertEquals(
                "IllegalArgumentException",
                invokeCompanion(
                        "shortReason",
                        new Class<?>[] {Exception.class},
                        new IllegalArgumentException()));
    }

    private static final class RuntimeScript implements InvocationHandler {
        String token = "pkg/Service";
        String enabled;
        Object service;
        RuntimeException readFailure;
        Error readError;
        RuntimeException windowsFailure;
        final List<String> calls = new ArrayList<>();

        Object proxy() throws Exception {
            return SmartisaxAccessibilityServiceCompatibilityTest.proxy(
                    type(RUNTIME_BINARY), this);
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args)
                throws Throwable {
            switch (method.getName()) {
                case "serviceToken":
                    return token;
                case "readEnabledServices":
                    if (readError != null) throw readError;
                    if (readFailure != null) throw readFailure;
                    return enabled;
                case "writeEnabledServices":
                    enabled = (String) args[1];
                    calls.add("writeEnabled:" + enabled);
                    return null;
                case "writeAccessibilityEnabled":
                    calls.add("writeAccessibility:" + args[1]);
                    return null;
                case "service":
                    return service;
                default:
                    throw new AssertionError(method.getName());
            }
        }
    }

    private static final class ServiceScript implements InvocationHandler {
        final NodeScript active;
        final List<Object> windows;
        RuntimeScript owner;

        ServiceScript(NodeScript active, List<Object> windows) {
            this.active = active;
            this.windows = windows;
        }

        Object proxy() throws Exception {
            return SmartisaxAccessibilityServiceCompatibilityTest.proxy(
                    type(SERVICE_BINARY), this);
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args)
                throws Throwable {
            if ("activeRoot".equals(method.getName())) {
                return active == null ? null : active.proxy();
            }
            if ("windows".equals(method.getName())) {
                if (owner != null && owner.windowsFailure != null) {
                    throw owner.windowsFailure;
                }
                return windows;
            }
            throw new AssertionError(method.getName());
        }
    }

    private static final class WindowScript implements InvocationHandler {
        final int id;
        final NodeScript root;
        int type = AccessibilityWindowInfo.TYPE_APPLICATION;
        boolean active = true;
        boolean focused = true;
        int layer = 2;
        String title = "window";
        Rect bounds = new Rect(0, 0, 100, 100);
        RuntimeException rootFailure;
        RuntimeException boundsFailure;
        int rootCalls;
        final List<String> calls = new ArrayList<>();

        WindowScript(int id, NodeScript root) {
            this.id = id;
            this.root = root;
        }

        Object proxy() throws Exception {
            return SmartisaxAccessibilityServiceCompatibilityTest.proxy(
                    type(WINDOW_BINARY), this);
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args)
                throws Throwable {
            calls.add(method.getName());
            switch (method.getName()) {
                case "id":
                    return id;
                case "type":
                    return type;
                case "active":
                    return active;
                case "focused":
                    return focused;
                case "layer":
                    return layer;
                case "title":
                    return title;
                case "bounds":
                    if (boundsFailure != null) throw boundsFailure;
                    ((Rect) args[0]).set(bounds);
                    return null;
                case "root":
                    rootCalls++;
                    if (rootFailure != null) throw rootFailure;
                    return root == null ? null : root.proxy();
                default:
                    throw new AssertionError(method.getName());
            }
        }
    }

    private static final class NodeScript implements InvocationHandler {
        String label;
        String packageName = "pkg";
        String className = "android.view.View";
        String viewId = "";
        String text = "";
        String description = "";
        Rect bounds = new Rect(0, 0, 10, 10);
        boolean clickable;
        boolean longClickable;
        boolean scrollable;
        boolean editable;
        boolean enabled = true;
        boolean focusable;
        boolean clickResult;
        NodeScript parent;
        NodeScript copy;
        final List<NodeScript> children = new ArrayList<>();
        int childCalls;
        int copyCalls;
        int clickCalls;
        int recycles;

        NodeScript(String label) {
            this.label = label;
            this.text = label;
        }

        Object proxy() throws Exception {
            return SmartisaxAccessibilityServiceCompatibilityTest.proxy(
                    type(NODE_BINARY), this);
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args)
                throws Throwable {
            switch (method.getName()) {
                case "packageName":
                    return packageName;
                case "className":
                    return className;
                case "viewId":
                    return viewId;
                case "text":
                    return text;
                case "description":
                    return description;
                case "bounds":
                    ((Rect) args[0]).set(bounds);
                    return null;
                case "clickable":
                    return clickable;
                case "longClickable":
                    return longClickable;
                case "scrollable":
                    return scrollable;
                case "editable":
                    return editable;
                case "enabled":
                    return enabled;
                case "focusable":
                    return focusable;
                case "childCount":
                    return children.size();
                case "child":
                    childCalls++;
                    return children.get((Integer) args[0]).proxy();
                case "parent":
                    return parent == null ? null : parent.proxy();
                case "copy":
                    copyCalls++;
                    return (copy == null ? this : copy).proxy();
                case "performClick":
                    clickCalls++;
                    return clickResult;
                case "recycle":
                    recycles++;
                    return null;
                default:
                    throw new AssertionError(method.getName());
            }
        }
    }

    private static NodeScript usefulNode(String label) {
        return new NodeScript(label);
    }

    private static Object service(NodeScript active, List<Object> windows)
            throws Exception {
        ServiceScript script = new ServiceScript(active, windows);
        Object proxy = script.proxy();
        SERVICE_SCRIPTS.put(proxy, script);
        return proxy;
    }

    private static final Map<Object, ServiceScript> SERVICE_SCRIPTS =
            new IdentityHashMap<>();

    private static JSONObject treeWith(RuntimeScript runtime) throws Exception {
        if (runtime.service != null) {
            ServiceScript service = SERVICE_SCRIPTS.get(runtime.service);
            assertNotNull(service);
            service.owner = runtime;
        }
        return (JSONObject) invokeCompanion(
                "treeJson",
                new Class<?>[] {Context.class, type(RUNTIME_BINARY)},
                CONTEXT,
                runtime.proxy());
    }

    private static JSONObject clickWith(RuntimeScript runtime, String wanted)
            throws Exception {
        if (runtime.service != null) {
            ServiceScript service = SERVICE_SCRIPTS.get(runtime.service);
            assertNotNull(service);
            service.owner = runtime;
        }
        return (JSONObject) invokeCompanion(
                "clickNode",
                new Class<?>[] {
                    Context.class, String.class, type(RUNTIME_BINARY)
                },
                CONTEXT,
                wanted,
                runtime.proxy());
    }

    private static String nodeId(NodeScript node, String path) throws Exception {
        String raw = node.packageName + "|" + node.className + "|" + node.viewId
                + "|" + node.text + "|" + node.description + "|"
                + node.bounds.flattenToString() + "|" + path;
        return "n" + sha1(raw).substring(0, 10);
    }

    private static Object activeService() throws Exception {
        Field field = SmartisaxAccessibilityService.class.getDeclaredField(
                "activeService");
        field.setAccessible(true);
        return field.get(null);
    }

    private static Class<?> requireCompanion() {
        try {
            return Class.forName(COMPANION_BINARY);
        } catch (ClassNotFoundException error) {
            fail("Kotlin Companion private seam is absent");
            throw new AssertionError(error);
        }
    }

    private static Class<?> type(String binary) throws Exception {
        return Class.forName(binary);
    }

    private static Object invokeCompanion(
            String name, Class<?>[] parameters, Object... args) throws Exception {
        Class<?> companionType = requireCompanion();
        Field field = SmartisaxAccessibilityService.class.getDeclaredField("Companion");
        field.setAccessible(true);
        Object companion = field.get(null);
        Method method = companionType.getDeclaredMethod(name, parameters);
        method.setAccessible(true);
        try {
            return method.invoke(companion, args);
        } catch (InvocationTargetException error) {
            Throwable cause = error.getCause();
            if (cause instanceof Exception) throw (Exception) cause;
            if (cause instanceof Error) throw (Error) cause;
            throw error;
        }
    }

    private static Object proxy(Class<?> contract, InvocationHandler handler) {
        return Proxy.newProxyInstance(
                contract.getClassLoader(), new Class<?>[] {contract}, handler);
    }

    private static void assertStaticEntry(
            String name, Class<?>[] parameters, boolean kotlinBridge)
            throws Exception {
        Method method = SmartisaxAccessibilityService.class.getDeclaredMethod(
                name, parameters);
        assertTrue(Modifier.isStatic(method.getModifiers()));
        assertEquals(kotlinBridge, Modifier.isPublic(method.getModifiers()));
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
