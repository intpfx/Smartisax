package com.smartisax.browser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.graphics.Point;
import android.media.projection.MediaProjection;
import android.os.Binder;
import android.os.IBinder;
import android.os.Parcel;
import androidx.test.core.app.ApplicationProvider;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30)
public final class SmartisaxProjectionCaptureCompatibilityTest {
    private static final Context CONTEXT = ApplicationProvider.getApplicationContext();

    @Test
    public void outerAndStaticJavaAbiStayCompatible() throws Exception {
        Class<?> owner = SmartisaxProjectionCapture.class;
        assertFalse(Modifier.isPublic(owner.getModifiers()));
        assertTrue(Modifier.isFinal(owner.getModifiers()));
        Constructor<?> constructor = owner.getDeclaredConstructor();
        assertTrue(Modifier.isPrivate(constructor.getModifiers()));
        assertStaticAbi(
                "probe",
                JSONObject.class,
                new Class<?>[] {Context.class, Point.class},
                JSONException.class);
        assertStaticAbi(
                "createMediaProjection",
                MediaProjection.class,
                new Class<?>[] {Context.class},
                IOException.class);
        assertStaticAbi(
                "hasProjectionPermission",
                boolean.class,
                new Class<?>[] {Context.class},
                Exception.class);
        assertEquals(
                3,
                Arrays.stream(owner.getDeclaredMethods())
                        .filter(method -> !Modifier.isPrivate(method.getModifiers()))
                        .count());
    }

    @Test
    public void probeMetadataAndTopLevelOrderStayExact() throws Exception {
        JSONObject json = SmartisaxProjectionCapture.probe(CONTEXT, new Point(1080, 2340));
        List<String> names = keys(json);
        assertEquals(
                Arrays.asList(
                        "ok",
                        "backend",
                        "goal",
                        "source",
                        "copyPath",
                        "tokenRoute",
                        "display",
                        "classes",
                        "permission",
                        "createProjection",
                        "createProjectionError"),
                names);
        assertTrue(json.getBoolean("ok"));
        assertEquals("mediaprojection-texture", json.getString("backend"));
        assertEquals("1080p30-minimum-1080p60-default", json.getString("goal"));
        assertEquals(
                "MediaProjection VirtualDisplay to WebRTC SurfaceTextureHelper",
                json.getString("source"));
        assertEquals("no Java Bitmap copy; no ARGB to I420 loop", json.getString("copyPath"));
        assertEquals("raw-binder-transact-media-projection", json.getString("tokenRoute"));
        assertEquals("failed", json.getString("createProjection"));
        assertTrue(json.getString("createProjectionError").contains("media_projection"));
    }

    @Test
    public void probePermissionAndCreationFailuresRemainIndependent() throws Exception {
        JSONObject json = SmartisaxProjectionCapture.probe(CONTEXT, null);
        JSONObject permission = json.getJSONObject("permission");
        assertEquals(
                Arrays.asList(
                        "hasProjectionPermission",
                        "binderCreateProjection",
                        "error"),
                keys(permission));
        assertFalse(permission.getBoolean("hasProjectionPermission"));
        assertEquals("failed", permission.getString("binderCreateProjection"));
        assertTrue(permission.getString("error").contains("media_projection"));
        assertEquals("failed", json.getString("createProjection"));
        assertTrue(json.has("createProjectionError"));
    }

    @Test
    public void displayNullFallbackTargetsAndOrderStayExact() throws Exception {
        JSONObject display = invokePrivateJson(
                "displayJson", new Class<?>[] {Point.class}, new Object[] {null});
        assertEquals(Arrays.asList("width", "height", "targets"), keys(display));
        assertEquals(0, display.getInt("width"));
        assertEquals(0, display.getInt("height"));
        assertEquals(2, display.getJSONArray("targets").length());
        JSONObject minimum = display.getJSONArray("targets").getJSONObject(0);
        JSONObject defaultTarget = display.getJSONArray("targets").getJSONObject(1);
        assertEquals(Arrays.asList("label", "width", "height", "fps"), keys(minimum));
        assertEquals("minimum", minimum.getString("label"));
        assertEquals(1080, minimum.getInt("width"));
        assertEquals(2340, minimum.getInt("height"));
        assertEquals(30, minimum.getInt("fps"));
        assertEquals("default", defaultTarget.getString("label"));
        assertEquals(1080, defaultTarget.getInt("width"));
        assertEquals(2340, defaultTarget.getInt("height"));
        assertEquals(60, defaultTarget.getInt("fps"));
    }

    @Test
    public void displayScalingUsesFloatMathRoundAndEvenAdjustment() throws Exception {
        assertEquals(2340, invokePrivateInt(
                "heightFor", new Class<?>[] {int.class, int.class, int.class}, 0, 0, 1080));
        assertEquals(2340, invokePrivateInt(
                "heightFor", new Class<?>[] {int.class, int.class, int.class}, -1, 2340, 1080));
        assertEquals(2340, invokePrivateInt(
                "heightFor", new Class<?>[] {int.class, int.class, int.class}, 1080, -1, 1080));
        assertEquals(1920, invokePrivateInt(
                "heightFor", new Class<?>[] {int.class, int.class, int.class}, 1080, 1920, 1080));
        assertEquals(1778, invokePrivateInt(
                "heightFor", new Class<?>[] {int.class, int.class, int.class}, 1080, 1777, 1080));
        assertEquals(2, invokePrivateInt("even", new Class<?>[] {int.class}, 2));
        assertEquals(2, invokePrivateInt("even", new Class<?>[] {int.class}, 1));
        assertEquals(0, invokePrivateInt("even", new Class<?>[] {int.class}, -1));
    }

    @Test
    public void classProbeKeepsSuccessAndFailurePairOrdering() throws Exception {
        JSONObject json = new JSONObject();
        invokePrivate(
                "putClass",
                new Class<?>[] {JSONObject.class, String.class, String.class},
                json,
                "String",
                "java.lang.String");
        invokePrivate(
                "putClass",
                new Class<?>[] {JSONObject.class, String.class, String.class},
                json,
                "Missing",
                "com.smartisax.missing.DoesNotExist");
        assertEquals(Arrays.asList("String", "Missing", "MissingError"), keys(json));
        assertTrue(json.getBoolean("String"));
        assertFalse(json.getBoolean("Missing"));
        assertTrue(json.getString("MissingError").contains("ClassNotFoundException"));
    }

    @Test
    public void classesJsonKeepsAllSixNamesAndOrder() throws Exception {
        JSONObject json = invokePrivateJson("classesJson", new Class<?>[] {});
        List<String> names = keys(json);
        assertEquals("MediaProjection", names.get(0));
        assertEquals("MediaProjectionManager", names.get(1));
        assertEquals("IMediaProjectionManager", names.get(2));
        assertEquals("ServiceManager", names.get(3));
        assertEquals("ScreenCapturerAndroid", names.get(4));
        assertEquals("SurfaceTextureHelper", names.get(5));
        for (String name : Arrays.asList(
                "MediaProjection",
                "MediaProjectionManager",
                "IMediaProjectionManager",
                "ServiceManager",
                "ScreenCapturerAndroid",
                "SurfaceTextureHelper")) {
            assertTrue(json.has(name));
            if (!json.getBoolean(name)) {
                assertTrue(json.has(name + "Error"));
            }
        }
    }

    @Test
    public void projectionBinderAcceptsOnlyBinderAndKeepsExactError() throws Exception {
        Binder binder = new Binder();
        assertSame(
                binder,
                invokePrivate(
                        "projectionBinder",
                        new Class<?>[] {Object.class},
                        binder));
        IOException nullError = assertThrows(
                IOException.class,
                () -> invokePrivate(
                        "projectionBinder",
                        new Class<?>[] {Object.class},
                        new Object[] {null}));
        assertEquals("projection_token_is_not_binder", nullError.getMessage());
        IOException objectError = assertThrows(
                IOException.class,
                () -> invokePrivate(
                        "projectionBinder",
                        new Class<?>[] {Object.class},
                        new Object()));
        assertEquals("projection_token_is_not_binder", objectError.getMessage());
    }

    @Test
    public void transactFalseUsesCodeSpecificErrorAndZeroFlags() throws Exception {
        List<String> events = new ArrayList<>();
        IBinder binder = binderProxy((proxy, method, args) -> {
            if ("transact".equals(method.getName())) {
                events.add(args[0] + ":" + args[3]);
                return false;
            }
            return objectMethod(proxy, method.getName(), args);
        });
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            IOException error = assertThrows(
                    IOException.class,
                    () -> invokePrivate(
                            "transactOrThrow",
                            new Class<?>[] {
                                    IBinder.class, int.class, Parcel.class, Parcel.class
                            },
                            binder,
                            2,
                            data,
                            reply));
            assertEquals("media_projection_transact_2_returned_false", error.getMessage());
            assertEquals(Arrays.asList("2:0"), events);
        } finally {
            reply.recycle();
            data.recycle();
        }
    }

    @Test
    public void transactTrueReadsReplyException() throws Exception {
        IBinder binder = binderProxy((proxy, method, args) -> {
            if ("transact".equals(method.getName())) {
                Parcel reply = (Parcel) args[2];
                reply.writeNoException();
                reply.setDataPosition(0);
                return true;
            }
            return objectMethod(proxy, method.getName(), args);
        });
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            invokePrivate(
                    "transactOrThrow",
                    new Class<?>[] {IBinder.class, int.class, Parcel.class, Parcel.class},
                    binder,
                    1,
                    data,
                    reply);
        } finally {
            reply.recycle();
            data.recycle();
        }
    }

    @Test
    public void intentConversionSwallowsInvalidTokenAndNullContext() throws Exception {
        assertNull(invokePrivate(
                "mediaProjectionFromIntent",
                new Class<?>[] {Context.class, Object.class},
                CONTEXT,
                new Object()));
        assertNull(invokePrivate(
                "mediaProjectionFromIntent",
                new Class<?>[] {Context.class, Object.class},
                null,
                new Binder()));
    }

    @Test
    public void serviceFailuresKeepPublicIOExceptionAndExceptionBoundaries() throws Exception {
        IOException create = assertThrows(
                IOException.class,
                () -> SmartisaxProjectionCapture.createMediaProjection(null));
        assertNotNull(create.getMessage());
        assertTrue(create.getMessage().contains("media_projection"));
        Exception permission = assertThrows(
                Exception.class,
                () -> SmartisaxProjectionCapture.hasProjectionPermission(null));
        assertNotNull(permission.getMessage());
        assertTrue(permission.getMessage().contains("media_projection"));
    }

    private interface BinderInvocation {
        Object invoke(Object proxy, Method method, Object[] args) throws Throwable;
    }

    private static IBinder binderProxy(BinderInvocation invocation) {
        return (IBinder) Proxy.newProxyInstance(
                SmartisaxProjectionCaptureCompatibilityTest.class.getClassLoader(),
                new Class<?>[] {IBinder.class},
                (proxy, method, args) -> invocation.invoke(proxy, method, args));
    }

    private static Object objectMethod(Object proxy, String name, Object[] args) {
        if ("toString".equals(name)) return "BinderProxy";
        if ("hashCode".equals(name)) return System.identityHashCode(proxy);
        if ("equals".equals(name)) return proxy == args[0];
        throw new AssertionError("unexpected binder method " + name);
    }

    private static void assertStaticAbi(
            String name, Class<?> returnType, Class<?>[] parameters, Class<?>... exceptions)
            throws Exception {
        Method method = SmartisaxProjectionCapture.class.getDeclaredMethod(name, parameters);
        assertTrue(Modifier.isStatic(method.getModifiers()));
        assertEquals(returnType, method.getReturnType());
        assertEquals(Arrays.asList(exceptions), Arrays.asList(method.getExceptionTypes()));
    }

    private static JSONObject invokePrivateJson(
            String name, Class<?>[] parameters, Object... args) throws Exception {
        return (JSONObject) invokePrivate(name, parameters, args);
    }

    private static int invokePrivateInt(
            String name, Class<?>[] parameters, Object... args) throws Exception {
        return (Integer) invokePrivate(name, parameters, args);
    }

    private static Object invokePrivate(
            String name, Class<?>[] parameters, Object... args) throws Exception {
        Method method = SmartisaxProjectionCapture.class.getDeclaredMethod(name, parameters);
        method.setAccessible(true);
        try {
            return method.invoke(null, args);
        } catch (InvocationTargetException error) {
            Throwable cause = error.getCause();
            if (cause instanceof Exception) throw (Exception) cause;
            if (cause instanceof Error) throw (Error) cause;
            throw new AssertionError(cause);
        }
    }

    private static List<String> keys(JSONObject json) {
        List<String> result = new ArrayList<>();
        Iterator<String> iterator = json.keys();
        while (iterator.hasNext()) result.add(iterator.next());
        return result;
    }

    private static final String COMPANION_BINARY =
            "com.smartisax.browser.SmartisaxProjectionCapture$Companion";
    private static final String BINDER_RUNTIME_BINARY =
            "com.smartisax.browser.SmartisaxProjectionCapture$BinderRuntime";
    private static final String PARCEL_PORT_BINARY =
            "com.smartisax.browser.SmartisaxProjectionCapture$ParcelPort";
    private static final String INTENT_RUNTIME_BINARY =
            "com.smartisax.browser.SmartisaxProjectionCapture$IntentRuntime";
    private static final String PROBE_RUNTIME_BINARY =
            "com.smartisax.browser.SmartisaxProjectionCapture$ProbeRuntime";
    private static final String CLASS_RESOLVER_BINARY =
            "com.smartisax.browser.SmartisaxProjectionCapture$ClassResolver";

    @Test
    public void permissionTransactionKeepsPayloadReplyAndRecycleOrder() throws Exception {
        List<String> events = new ArrayList<>();
        Object data = parcelPort("data", events, 0, null, null);
        Object reply = parcelPort("reply", events, 1, null, null);
        Object runtime = binderRuntime(new Binder(), data, reply, true, events);

        assertEquals(
                true,
                invokeCompanion(
                        "hasProjectionPermission",
                        new Class<?>[] {Context.class, seam(BINDER_RUNTIME_BINARY)},
                        CONTEXT,
                        runtime));
        assertEquals(
                Arrays.asList(
                        "service:media_projection",
                        "obtain:data",
                        "obtain:reply",
                        "data.token:android.media.projection.IMediaProjectionManager",
                        "data.int:10042",
                        "data.string:com.smartisax.browser",
                        "transact:1:0",
                        "reply.readException",
                        "reply.readInt",
                        "reply.recycle",
                        "data.recycle"),
                events);
    }

    @Test
    public void permissionFalseTransactKeepsExactErrorAndRecycleOrder() throws Exception {
        List<String> events = new ArrayList<>();
        Object runtime = binderRuntime(
                new Binder(),
                parcelPort("data", events, 0, null, null),
                parcelPort("reply", events, 0, null, null),
                false,
                events);

        IOException error = assertThrows(
                IOException.class,
                () -> invokeCompanion(
                        "hasProjectionPermission",
                        new Class<?>[] {Context.class, seam(BINDER_RUNTIME_BINARY)},
                        CONTEXT,
                        runtime));
        assertEquals("media_projection_transact_1_returned_false", error.getMessage());
        assertEquals("transact:1:0", events.get(6));
        assertEquals(
                Arrays.asList("reply.recycle", "data.recycle"),
                events.subList(events.size() - 2, events.size()));
        assertFalse(events.contains("reply.readException"));
    }

    @Test
    public void createTransactionKeepsTypePermanentReplyAndRecycleOrder() throws Exception {
        List<String> events = new ArrayList<>();
        Binder token = new Binder();
        Object runtime = binderRuntime(
                new Binder(),
                parcelPort("data", events, 0, null, null),
                parcelPort("reply", events, 0, token, null),
                true,
                events);

        assertSame(
                token,
                invokeCompanion(
                        "createProjectionToken",
                        new Class<?>[] {Context.class, seam(BINDER_RUNTIME_BINARY)},
                        CONTEXT,
                        runtime));
        assertEquals(
                Arrays.asList(
                        "service:media_projection",
                        "obtain:data",
                        "obtain:reply",
                        "data.token:android.media.projection.IMediaProjectionManager",
                        "data.int:10042",
                        "data.string:com.smartisax.browser",
                        "data.int:0",
                        "data.int:1",
                        "transact:2:0",
                        "reply.readException",
                        "reply.readBinder",
                        "reply.recycle",
                        "data.recycle"),
                events);
    }

    @Test
    public void createNullBinderErrorsOnlyAfterBothParcelsRecycle() throws Exception {
        List<String> events = new ArrayList<>();
        Object runtime = binderRuntime(
                new Binder(),
                parcelPort("data", events, 0, null, null),
                parcelPort("reply", events, 0, null, null),
                true,
                events);

        IOException error = assertThrows(
                IOException.class,
                () -> invokeCompanion(
                        "createProjectionToken",
                        new Class<?>[] {Context.class, seam(BINDER_RUNTIME_BINARY)},
                        CONTEXT,
                        runtime));
        assertEquals("createProjection_returned_null", error.getMessage());
        assertEquals(
                Arrays.asList("reply.readBinder", "reply.recycle", "data.recycle"),
                events.subList(events.size() - 3, events.size()));
    }

    @Test
    public void replyExceptionRecyclesPermissionAndCreateParcels() throws Exception {
        for (int code : new int[] {1, 2}) {
            List<String> events = new ArrayList<>();
            Object runtime = binderRuntime(
                    new Binder(),
                    parcelPort("data", events, 0, null, null),
                    parcelPort(
                            "reply",
                            events,
                            0,
                            new Binder(),
                            new SecurityException("denied-" + code)),
                    true,
                    events);
            String method = code == 1 ? "hasProjectionPermission" : "createProjectionToken";
            SecurityException error = assertThrows(
                    SecurityException.class,
                    () -> invokeCompanion(
                            method,
                            new Class<?>[] {Context.class, seam(BINDER_RUNTIME_BINARY)},
                            CONTEXT,
                            runtime));
            assertEquals("denied-" + code, error.getMessage());
            assertEquals("transact:" + code + ":0", events.get(code == 1 ? 6 : 8));
            assertEquals(
                    Arrays.asList("reply.readException", "reply.recycle", "data.recycle"),
                    events.subList(events.size() - 3, events.size()));
            assertFalse(events.contains("reply.readInt"));
            assertFalse(events.contains("reply.readBinder"));
        }
    }

    @Test
    public void serviceLookupRejectsNullAndNonBinderWithExactNameAndError() throws Exception {
        for (Object service : new Object[] {null, new Object()}) {
            List<String> events = new ArrayList<>();
            Object runtime = binderRuntime(
                    service,
                    parcelPort("data", events, 0, null, null),
                    parcelPort("reply", events, 0, null, null),
                    true,
                    events);
            IOException error = assertThrows(
                    IOException.class,
                    () -> invokeCompanion(
                            "hasProjectionPermission",
                            new Class<?>[] {Context.class, seam(BINDER_RUNTIME_BINARY)},
                            CONTEXT,
                            runtime));
            assertEquals("media_projection_service_binder_unavailable", error.getMessage());
            assertEquals(Arrays.asList("service:media_projection"), events);
        }
    }

    @Test
    public void intentBridgeKeepsExtraResultServiceAndSwallowedFailures() throws Exception {
        Binder token = new Binder();
        List<String> events = new ArrayList<>();
        android.content.Intent[] captured = new android.content.Intent[1];
        Object runtime = intentRuntime(events, captured, null, null);

        assertNull(invokeCompanion(
                "mediaProjectionFromIntent",
                new Class<?>[] {
                        Context.class, Object.class, seam(INTENT_RUNTIME_BINARY)
                },
                CONTEXT,
                token,
                runtime));
        assertEquals(
                token,
                captured[0]
                        .getExtras()
                        .getBinder("android.media.projection.extra.EXTRA_MEDIA_PROJECTION"));
        assertEquals(
                Arrays.asList(
                        "manager:media_projection",
                        "projection:" + Activity.RESULT_OK),
                events);

        events.clear();
        assertNull(invokeCompanion(
                "mediaProjectionFromIntent",
                new Class<?>[] {
                        Context.class, Object.class, seam(INTENT_RUNTIME_BINARY)
                },
                CONTEXT,
                new Object(),
                runtime));
        assertTrue(events.isEmpty());

        Object throwing = intentRuntime(
                events,
                captured,
                null,
                new IllegalStateException("intent-failed"));
        assertNull(invokeCompanion(
                "mediaProjectionFromIntent",
                new Class<?>[] {
                        Context.class, Object.class, seam(INTENT_RUNTIME_BINARY)
                },
                null,
                token,
                throwing));
    }

    @Test
    public void publicCreateSeamKeepsNullIoAndWrappedThrowableBoundaries() throws Exception {
        List<String> events = new ArrayList<>();
        Object binderRuntime = binderRuntime(
                new Binder(),
                parcelPort("data", events, 0, null, null),
                parcelPort("reply", events, 0, new Binder(), null),
                true,
                events);
        Object nullIntent = intentRuntime(
                new ArrayList<>(), new android.content.Intent[1], null, null);
        IOException nullError = assertThrows(
                IOException.class,
                () -> invokeCompanion(
                        "createMediaProjection",
                        new Class<?>[] {
                                Context.class,
                                seam(BINDER_RUNTIME_BINARY),
                                seam(INTENT_RUNTIME_BINARY)
                        },
                        CONTEXT,
                        binderRuntime,
                        nullIntent));
        assertEquals("media_projection_intent_returned_null", nullError.getMessage());

        Object falseRuntime = binderRuntime(
                new Binder(),
                parcelPort("data", new ArrayList<>(), 0, null, null),
                parcelPort("reply", new ArrayList<>(), 0, null, null),
                false,
                new ArrayList<>());
        IOException io = assertThrows(
                IOException.class,
                () -> invokeCompanion(
                        "createMediaProjection",
                        new Class<?>[] {
                                Context.class,
                                seam(BINDER_RUNTIME_BINARY),
                                seam(INTENT_RUNTIME_BINARY)
                        },
                        CONTEXT,
                        falseRuntime,
                        nullIntent));
        assertEquals("media_projection_transact_2_returned_false", io.getMessage());

        Object exploding = seamProxy(BINDER_RUNTIME_BINARY, (proxy, method, args) -> {
            if ("service".equals(method.getName())) {
                throw new IllegalStateException("service-boom");
            }
            return defaultValue(method.getReturnType());
        });
        IOException wrapped = assertThrows(
                IOException.class,
                () -> invokeCompanion(
                        "createMediaProjection",
                        new Class<?>[] {
                                Context.class,
                                seam(BINDER_RUNTIME_BINARY),
                                seam(INTENT_RUNTIME_BINARY)
                        },
                        CONTEXT,
                        exploding,
                        nullIntent));
        assertEquals("create_media_projection_failed", wrapped.getMessage());
        assertEquals("service-boom", wrapped.getCause().getMessage());
    }

    @Test
    public void probeSeamKeepsOrderIndependentFailuresAndStopPolicy() throws Exception {
        Object resolver = seamProxy(CLASS_RESOLVER_BINARY, (proxy, method, args) -> String.class);
        int[] stops = {0};
        Object success = probeRuntime(true, new Object(), stops, true, null, null);
        JSONObject json = (JSONObject) invokeCompanion(
                "probe",
                new Class<?>[] {
                        Context.class,
                        Point.class,
                        seam(PROBE_RUNTIME_BINARY),
                        seam(CLASS_RESOLVER_BINARY)
                },
                CONTEXT,
                new Point(1080, 2340),
                success,
                resolver);
        assertEquals(
                Arrays.asList(
                        "ok", "backend", "goal", "source", "copyPath", "tokenRoute",
                        "display", "classes", "permission", "createProjection",
                        "mediaProjectionClass"),
                keys(json));
        assertEquals(
                Arrays.asList(
                        "hasProjectionPermission", "binderCreateProjection", "route"),
                keys(json.getJSONObject("permission")));
        assertEquals(1, stops[0]);

        Object permissionFailure = probeRuntime(
                false,
                new Object(),
                new int[1],
                false,
                new SecurityException("permission"),
                null);
        JSONObject permissionJson = (JSONObject) invokeCompanion(
                "probe",
                new Class<?>[] {
                        Context.class,
                        Point.class,
                        seam(PROBE_RUNTIME_BINARY),
                        seam(CLASS_RESOLVER_BINARY)
                },
                CONTEXT,
                null,
                permissionFailure,
                resolver);
        assertEquals("failed", permissionJson.getJSONObject("permission")
                .getString("binderCreateProjection"));
        assertEquals("ok", permissionJson.getString("createProjection"));

        Object creationFailure = probeRuntime(
                true,
                null,
                new int[1],
                false,
                null,
                new IOException("creation"));
        JSONObject creationJson = (JSONObject) invokeCompanion(
                "probe",
                new Class<?>[] {
                        Context.class,
                        Point.class,
                        seam(PROBE_RUNTIME_BINARY),
                        seam(CLASS_RESOLVER_BINARY)
                },
                CONTEXT,
                null,
                creationFailure,
                resolver);
        assertTrue(creationJson.getJSONObject("permission")
                .getBoolean("hasProjectionPermission"));
        assertEquals("failed", creationJson.getString("createProjection"));
        assertTrue(creationJson.getString("createProjectionError").contains("creation"));
    }

    @Test
    public void classDisplayAndFloatRoundSeamsKeepExactOrderingAndFailures() throws Exception {
        Object resolver = seamProxy(CLASS_RESOLVER_BINARY, (proxy, method, args) -> {
            String name = (String) args[0];
            if (name.equals("android.os.ServiceManager")
                    || name.equals("org.webrtc.SurfaceTextureHelper")) {
                throw new ClassNotFoundException(name);
            }
            return String.class;
        });
        JSONObject classes = (JSONObject) invokeCompanion(
                "classesJson",
                new Class<?>[] {seam(CLASS_RESOLVER_BINARY)},
                resolver);
        assertEquals(
                Arrays.asList(
                        "MediaProjection",
                        "MediaProjectionManager",
                        "IMediaProjectionManager",
                        "ServiceManager",
                        "ServiceManagerError",
                        "ScreenCapturerAndroid",
                        "SurfaceTextureHelper",
                        "SurfaceTextureHelperError"),
                keys(classes));
        assertFalse(classes.getBoolean("ServiceManager"));
        assertFalse(classes.getBoolean("SurfaceTextureHelper"));

        JSONObject display = invokePrivateJson(
                "displayJson", new Class<?>[] {Point.class}, new Point(1080, 1777));
        assertEquals(Arrays.asList("width", "height", "targets"), keys(display));
        assertEquals(1778, display.getJSONArray("targets").getJSONObject(0).getInt("height"));
        assertEquals(30, display.getJSONArray("targets").getJSONObject(0).getInt("fps"));
        assertEquals(60, display.getJSONArray("targets").getJSONObject(1).getInt("fps"));
        assertEquals(0, invokePrivateInt("even", new Class<?>[] {int.class}, -1));
    }

    private interface SeamInvocation {
        Object invoke(Object proxy, Method method, Object[] args) throws Throwable;
    }

    private static Class<?> seam(String binaryName) throws ClassNotFoundException {
        return Class.forName(binaryName);
    }

    private static Object companion() throws Exception {
        Class<?> type = Class.forName(COMPANION_BINARY);
        java.lang.reflect.Field field =
                SmartisaxProjectionCapture.class.getDeclaredField("Companion");
        field.setAccessible(true);
        Object value = field.get(null);
        assertTrue(type.isInstance(value));
        return value;
    }

    private static Object invokeCompanion(
            String name, Class<?>[] parameters, Object... args) throws Exception {
        Object receiver = companion();
        Method method = receiver.getClass().getDeclaredMethod(name, parameters);
        method.setAccessible(true);
        try {
            return method.invoke(receiver, args);
        } catch (InvocationTargetException error) {
            Throwable cause = error.getCause();
            if (cause instanceof Exception) throw (Exception) cause;
            if (cause instanceof Error) throw (Error) cause;
            throw new AssertionError(cause);
        }
    }

    private static Object seamProxy(String binaryName, SeamInvocation invocation)
            throws Exception {
        Class<?> type = seam(binaryName);
        return Proxy.newProxyInstance(
                SmartisaxProjectionCaptureCompatibilityTest.class.getClassLoader(),
                new Class<?>[] {type},
                (proxy, method, args) -> {
                    if ("toString".equals(method.getName())) return binaryName;
                    if ("hashCode".equals(method.getName())) {
                        return System.identityHashCode(proxy);
                    }
                    if ("equals".equals(method.getName())) return proxy == args[0];
                    return invocation.invoke(proxy, method, args);
                });
    }

    private static Object parcelPort(
            String label,
            List<String> events,
            int readInt,
            IBinder readBinder,
            RuntimeException readException)
            throws Exception {
        return seamProxy(PARCEL_PORT_BINARY, (proxy, method, args) -> {
            switch (method.getName()) {
                case "writeInterfaceToken":
                    events.add(label + ".token:" + args[0]);
                    return null;
                case "writeInt":
                    events.add(label + ".int:" + args[0]);
                    return null;
                case "writeString":
                    events.add(label + ".string:" + args[0]);
                    return null;
                case "readException":
                    events.add(label + ".readException");
                    if (readException != null) throw readException;
                    return null;
                case "readInt":
                    events.add(label + ".readInt");
                    return readInt;
                case "readStrongBinder":
                    events.add(label + ".readBinder");
                    return readBinder;
                case "recycle":
                    events.add(label + ".recycle");
                    return null;
                default:
                    throw new AssertionError("unexpected parcel method " + method.getName());
            }
        });
    }

    private static Object binderRuntime(
            Object service,
            Object data,
            Object reply,
            boolean transact,
            List<String> events)
            throws Exception {
        int[] obtains = {0};
        return seamProxy(BINDER_RUNTIME_BINARY, (proxy, method, args) -> {
            switch (method.getName()) {
                case "service":
                    events.add("service:" + args[0]);
                    return service;
                case "obtainParcel":
                    Object result = obtains[0]++ == 0 ? data : reply;
                    events.add(result == data ? "obtain:data" : "obtain:reply");
                    return result;
                case "uid":
                    return 10042;
                case "packageName":
                    return "com.smartisax.browser";
                case "transact":
                    events.add("transact:" + args[1] + ":" + args[4]);
                    return transact;
                default:
                    throw new AssertionError("unexpected runtime method " + method.getName());
            }
        });
    }

    private static Object intentRuntime(
            List<String> events,
            android.content.Intent[] captured,
            MediaProjection result,
            RuntimeException failure)
            throws Exception {
        Object manager = new Object();
        return seamProxy(INTENT_RUNTIME_BINARY, (proxy, method, args) -> {
            switch (method.getName()) {
                case "manager":
                    events.add("manager:" + args[1]);
                    if (failure != null) throw failure;
                    return manager;
                case "mediaProjection":
                    events.add("projection:" + args[1]);
                    captured[0] = (android.content.Intent) args[2];
                    if (failure != null) throw failure;
                    return result;
                default:
                    throw new AssertionError("unexpected intent method " + method.getName());
            }
        });
    }

    private static Object probeRuntime(
            boolean permission,
            Object projection,
            int[] stops,
            boolean stopThrows,
            RuntimeException permissionFailure,
            Exception creationFailure)
            throws Exception {
        return seamProxy(PROBE_RUNTIME_BINARY, (proxy, method, args) -> {
            switch (method.getName()) {
                case "hasProjectionPermission":
                    if (permissionFailure != null) throw permissionFailure;
                    return permission;
                case "createMediaProjection":
                    if (creationFailure != null) throw creationFailure;
                    return projection;
                case "stop":
                    stops[0]++;
                    if (stopThrows) throw new IllegalStateException("stop");
                    return null;
                default:
                    throw new AssertionError("unexpected probe method " + method.getName());
            }
        });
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
        throw new AssertionError(type);
    }
}
