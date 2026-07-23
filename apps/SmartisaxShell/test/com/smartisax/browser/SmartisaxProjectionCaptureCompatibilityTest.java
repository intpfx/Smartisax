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

    // Task 2 appends exactly ten @Test methods and their private reflection fixture here.
}
