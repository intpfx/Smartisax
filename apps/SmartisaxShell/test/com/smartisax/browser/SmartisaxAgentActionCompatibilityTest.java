package com.smartisax.browser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public final class SmartisaxAgentActionCompatibilityTest {
    @Test
    public void jvmShapeAndSchemaStayJavaCompatible() throws Exception {
        Class<?> type = Class.forName("com.smartisax.browser.SmartisaxAgentAction");
        assertFalse(Modifier.isPublic(type.getModifiers()));
        assertTrue(Modifier.isFinal(type.getModifiers()));
        Constructor<?> constructor = type.getDeclaredConstructor(
                String.class,
                int.class, int.class, int.class, int.class, int.class, int.class, int.class,
                String.class, String.class, String.class, String.class, String.class,
                double.class);
        assertTrue(Modifier.isPrivate(constructor.getModifiers()));
        assertInstanceField(type, "type", String.class);
        assertInstanceField(type, "x", int.class);
        assertInstanceField(type, "y", int.class);
        assertInstanceField(type, "x1", int.class);
        assertInstanceField(type, "y1", int.class);
        assertInstanceField(type, "x2", int.class);
        assertInstanceField(type, "y2", int.class);
        assertInstanceField(type, "durationMs", int.class);
        assertInstanceField(type, "key", String.class);
        assertInstanceField(type, "operation", String.class);
        assertInstanceField(type, "nodeId", String.class);
        assertInstanceField(type, "message", String.class);
        assertInstanceField(type, "summary", String.class);
        assertInstanceField(type, "confidence", double.class);
        assertEquals(double.class, type.getDeclaredField("LOW_CONFIDENCE_THRESHOLD").getType());
        assertTrue(Modifier.isStatic(type.getDeclaredField("LOW_CONFIDENCE_THRESHOLD").getModifiers()));
        assertTrue(Modifier.isFinal(type.getDeclaredField("LOW_CONFIDENCE_THRESHOLD").getModifiers()));
        assertEquals(0.35d, SmartisaxAgentAction.LOW_CONFIDENCE_THRESHOLD, 0.0d);
        Method parse = type.getDeclaredMethod("parseModelText", String.class);
        assertTrue(Modifier.isStatic(parse.getModifiers()));
        assertEquals(type, parse.getReturnType());
        assertEquals(
                Arrays.asList(IOException.class, JSONException.class),
                Arrays.asList(parse.getExceptionTypes()));
        Method fromJson = type.getDeclaredMethod("fromJson", JSONObject.class);
        assertTrue(Modifier.isStatic(fromJson.getModifiers()));
        assertEquals(type, fromJson.getReturnType());
        assertEquals(Arrays.asList(IOException.class), Arrays.asList(fromJson.getExceptionTypes()));
        Method lowConfidence = type.getDeclaredMethod("isLowConfidence");
        assertFalse(Modifier.isStatic(lowConfidence.getModifiers()));
        assertEquals(boolean.class, lowConfidence.getReturnType());
        assertEquals(0, lowConfidence.getExceptionTypes().length);
        Method toJson = type.getDeclaredMethod("toJson");
        assertFalse(Modifier.isStatic(toJson.getModifiers()));
        assertEquals(JSONObject.class, toJson.getReturnType());
        assertEquals(Arrays.asList(JSONException.class), Arrays.asList(toJson.getExceptionTypes()));
        Method schema = type.getDeclaredMethod("schemaText");
        assertTrue(Modifier.isStatic(schema.getModifiers()));
        assertEquals(String.class, schema.getReturnType());
        assertEquals(0, schema.getExceptionTypes().length);
        assertEquals(
                "{\"type\":\"click_node|tap|swipe|key|wait|one_step|finish|ask_user\","
                        + "\"confidence\":0.0-1.0,\"summary\":\"short reason\","
                        + "\"nodeId\":\"nodeId from accessibilityTree.nodes, for click_node\","
                        + "\"x\":0-10000,\"y\":0-10000,"
                        + "\"x1\":0-10000,\"y1\":0-10000,\"x2\":0-10000,\"y2\":0-10000,"
                        + "\"durationMs\":250-5000,\"key\":\"BACK|HOME\","
                        + "\"operation\":\"enter|exit\","
                        + "\"message\":\"only for finish or ask_user\"}",
                SmartisaxAgentAction.schemaText());
    }

    @Test
    public void tapAndSwipeParsingPreserveFieldsSentinelsClampsAndJsonOrder() throws Exception {
        SmartisaxAgentAction tap = from("{\"type\":\"tap\",\"x\":0,\"y\":10000,"
                + "\"confidence\":0.8,\"summary\":\" tap target \"}");
        assertEquals("tap", tap.type);
        assertEquals(0, tap.x);
        assertEquals(10000, tap.y);
        assertEquals(-1, tap.x1);
        assertEquals(0.8d, tap.confidence, 0.0d);
        assertFalse(tap.isLowConfidence());
        assertEquals(
                "{\"type\":\"tap\",\"confidence\":0.8,\"summary\":\"tap target\",\"x\":0,\"y\":10000}",
                tap.toJson().toString());

        SmartisaxAgentAction swipeLow = from("{\"type\":\"swipe\",\"x1\":1,\"y1\":2,"
                + "\"x2\":3,\"y2\":4,\"duration\":1,\"confidence\":0.34}");
        assertEquals(50, swipeLow.durationMs);
        assertTrue(swipeLow.isLowConfidence());
        assertEquals(
                "{\"type\":\"swipe\",\"confidence\":0.34,\"x1\":1,\"y1\":2,"
                        + "\"x2\":3,\"y2\":4,\"durationMs\":50}",
                swipeLow.toJson().toString());
        SmartisaxAgentAction swipeHigh = from("{\"type\":\"swipe\",\"x1\":1,\"y1\":2,"
                + "\"x2\":3,\"y2\":4,\"durationMs\":9000}");
        assertEquals(1500, swipeHigh.durationMs);
        assertEquals(0.5d, swipeHigh.confidence, 0.0d);
        SmartisaxAgentAction swipeDefault = from(
                "{\"type\":\"swipe\",\"x1\":1,\"y1\":2,\"x2\":3,\"y2\":4}");
        assertEquals(240, swipeDefault.durationMs);
        assertFalse(from("{\"type\":\"wait\",\"confidence\":0.35}").isLowConfidence());
        assertTrue(from("{\"type\":\"wait\",\"confidence\":0.349999}").isLowConfidence());
    }

    @Test
    public void aliasesAndActionSpecificNormalizationStayExact() throws Exception {
        SmartisaxAgentAction key = from("{\"action\":\"press-key\",\"key\":\" back \"}");
        assertEquals("key", key.type);
        assertEquals("BACK", key.key);
        assertEquals("{\"type\":\"key\",\"confidence\":0.5,\"key\":\"BACK\"}", key.toJson().toString());

        assertEquals(750, from("{\"type\":\"wait\"}").durationMs);
        assertEquals(250, from("{\"type\":\"wait\",\"duration\":2}").durationMs);
        assertEquals(5000, from("{\"type\":\"wait\",\"durationMs\":9000}").durationMs);
        for (String type : Arrays.asList("onestep", "one-step-mode", "sidebar")) {
            assertEquals("one_step", from("{\"type\":\"" + type + "\",\"operation\":\"enter\"}").type);
        }
        for (String operation : Arrays.asList("open", "show", "right", "enter-right", "enter", "start")) {
            assertEquals("enter", from("{\"type\":\"one_step\",\"operation\":\""
                    + operation + "\"}").operation);
        }
        for (String operation : Arrays.asList("close", "hide", "leave", "reset", "off", "exit", "stop")) {
            assertEquals("exit", from("{\"type\":\"one_step\",\"operation\":\""
                    + operation + "\"}").operation);
        }

        SmartisaxAgentAction node = from("{\"type\":\"node-click\",\"node_id\":\"n0123456789\"}");
        assertEquals("click_node", node.type);
        assertEquals("n0123456789", node.nodeId);
        assertEquals(
                "{\"type\":\"click_node\",\"confidence\":0.5,\"nodeId\":\"n0123456789\"}",
                node.toJson().toString());
        assertEquals(
                "click_node",
                from("{\"type\":\"accessibility-click\",\"nodeId\":\"nabcdef0123\"}").type);
        assertEquals("finish", from("{\"type\":\"done\"}").type);
    }

    @Test
    public void finishAskUserAndLegacyTrimBoundariesStayExact() throws Exception {
        SmartisaxAgentAction finish = from("{\"type\":\"complete\",\"confidence\":0.1,"
                + "\"reason\":\" reason \",\"message\":\" done \"}");
        assertEquals("finish", finish.type);
        assertEquals(0.5d, finish.confidence, 0.0d);
        assertEquals("reason", finish.summary);
        assertEquals("done", finish.message);

        SmartisaxAgentAction ask = from("{\"type\":\"ask_user\",\"message\":\"\u001f question \u00a0\"}");
        assertEquals("question \u00a0", ask.message);
        assertEquals("{\"type\":\"ask_user\",\"confidence\":0.5,\"message\":\"question  \"}", ask.toJson().toString());
        assertEquals(
                "Need user input before continuing.",
                from("{\"type\":\"ask_user\"}").message);

        String longMessage = "x".repeat(230);
        SmartisaxAgentAction limited = from(new JSONObject()
                .put("type", "finish")
                .put("message", longMessage)
                .toString());
        assertEquals(220, limited.message.length());
        SmartisaxAgentAction summaryLimited = from(new JSONObject()
                .put("type", "wait")
                .put("summary", "s".repeat(170))
                .toString());
        assertEquals(160, summaryLimited.summary.length());
    }

    @Test
    public void wrappedModelJsonAndStringActionFormsStayExact() throws Exception {
        SmartisaxAgentAction nested = SmartisaxAgentAction.parseModelText(
                "prefix ```json {\"action\":{\"type\":\"tap\",\"x\":12,\"y\":34,"
                        + "\"summary\":\"brace } and \\\"quote\\\"\"}} ``` suffix");
        assertEquals("tap", nested.type);
        assertEquals(12, nested.x);
        assertEquals(34, nested.y);
        assertEquals("brace } and \"quote\"", nested.summary);

        SmartisaxAgentAction stringAction = SmartisaxAgentAction.parseModelText(
                "{\"action\":\"done\",\"message\":\"complete\"}");
        assertEquals("finish", stringAction.type);
        assertEquals("complete", stringAction.message);
    }

    @Test
    public void invalidInputsKeepExactIOExceptionMessages() throws Exception {
        assertIOException("empty_model_response", () -> SmartisaxAgentAction.parseModelText(null));
        assertIOException("model_response_missing_json_object", () -> SmartisaxAgentAction.parseModelText("none"));
        assertIOException("model_response_unclosed_json_object", () -> SmartisaxAgentAction.parseModelText("{\"type\":\"tap\""));
        assertIOException("missing_coordinate_x", () -> from("{\"type\":\"tap\",\"y\":1}"));
        assertIOException("coordinate_out_of_range_x", () -> from("{\"type\":\"tap\",\"x\":-1,\"y\":1}"));
        assertIOException("coordinate_out_of_range_y", () -> from("{\"type\":\"tap\",\"x\":1,\"y\":10001}"));
        assertIOException("unsupported_key_POWER", () -> from("{\"type\":\"key\",\"key\":\"power\"}"));
        assertIOException("unsupported_one_step_operation_middle", () -> from("{\"type\":\"one_step\",\"operation\":\"middle\"}"));
        assertIOException("invalid_accessibility_node_id", () -> from("{\"type\":\"click_node\",\"nodeId\":\"n123\"}"));
        assertIOException("unsupported_agent_action_launch", () -> from("{\"type\":\"launch\"}"));
    }

    private static SmartisaxAgentAction from(String json) throws Exception {
        return SmartisaxAgentAction.fromJson(new JSONObject(json));
    }

    private static void assertInstanceField(Class<?> owner, String name, Class<?> expectedType)
            throws Exception {
        assertEquals(expectedType, owner.getDeclaredField(name).getType());
        assertTrue(Modifier.isFinal(owner.getDeclaredField(name).getModifiers()));
        assertFalse(Modifier.isStatic(owner.getDeclaredField(name).getModifiers()));
    }

    private static void assertIOException(String expected, ThrowingRunnable runnable) throws Exception {
        try {
            runnable.run();
            fail("expected IOException: " + expected);
        } catch (IOException error) {
            assertEquals(expected, error.getMessage());
        }
    }

    private interface ThrowingRunnable {
        void run() throws Exception;
    }
}
