package com.smartisax.browser;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Point;
import android.util.Base64;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowDisplay;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30)
public class SmartisaxScreenCaptureCompatibilityTest {
    private static final Class<?> OWNER = SmartisaxScreenCapture.class;

    @Test
    public void outerAndNestedJavaAbiStayCompatible() throws Exception {
        assertTrue(Modifier.isFinal(OWNER.getModifiers()));
        assertFalse(Modifier.isPublic(OWNER.getModifiers()));
        Constructor<?>[] outerConstructors = OWNER.getDeclaredConstructors();
        assertEquals(1, outerConstructors.length);
        assertEquals(0, outerConstructors[0].getParameterCount());
        assertTrue(Modifier.isPrivate(outerConstructors[0].getModifiers()));

        assertStaticMethod("captureForAgent", SmartisaxScreenCapture.AgentObservation.class,
                new Class<?>[] {Context.class}, IOException.class);
        assertStaticMethod("capturePng", byte[].class,
                new Class<?>[] {Context.class}, IOException.class);
        assertStaticMethod("captureBitmap", Bitmap.class,
                new Class<?>[] {Context.class}, IOException.class);
        assertStaticMethod("displayJson", JSONObject.class,
                new Class<?>[] {Context.class}, JSONException.class);
        assertStaticMethod("realDisplaySize", Point.class,
                new Class<?>[] {Context.class});
        assertStaticMethod("displayRotation", int.class,
                new Class<?>[] {Context.class});

        Class<?> observation = SmartisaxScreenCapture.AgentObservation.class;
        assertEquals("com.smartisax.browser.SmartisaxScreenCapture$AgentObservation",
                observation.getName());
        observation.getDeclaredConstructor(
                int.class, int.class, int.class, int.class, int.class,
                byte[].class, byte[].class);
        for (String fieldName : Arrays.asList(
                "originalWidth", "originalHeight", "scaledWidth", "scaledHeight", "rotation")) {
            Field field = observation.getDeclaredField(fieldName);
            assertEquals(int.class, field.getType());
            assertFalse(Modifier.isStatic(field.getModifiers()));
            assertTrue(Modifier.isFinal(field.getModifiers()));
        }
        assertObservationMethod("jpegDataUrl", String.class, new Class<?>[] {});
        assertObservationMethod("fingerprint", String.class, new Class<?>[] {});
        assertObservationMethod("canCompareVisual", boolean.class, new Class<?>[] {observation});
        assertObservationMethod("visualDistance", double.class, new Class<?>[] {observation});
        assertObservationMethod("visualChangedCells", int.class, new Class<?>[] {observation});
        assertObservationMethod("visualCellCount", int.class, new Class<?>[] {});
        assertObservationMethod("materiallyDifferent", boolean.class, new Class<?>[] {observation});
        assertObservationMethod("summaryJson", JSONObject.class, new Class<?>[] {}, JSONException.class);
        Set<String> methodNames = new HashSet<>();
        for (Method method : observation.getDeclaredMethods()) {
            methodNames.add(method.getName());
        }
        assertFalse(methodNames.contains("getOriginalWidth"));
        assertFalse(methodNames.contains("getOriginalHeight"));
        assertFalse(methodNames.contains("getScaledWidth"));
        assertFalse(methodNames.contains("getScaledHeight"));
        assertFalse(methodNames.contains("getRotation"));
    }

    @Test
    public void displaySuccessAndJsonPreserveValuesAndOrder() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        Point size = SmartisaxScreenCapture.realDisplaySize(context);
        int rotation = SmartisaxScreenCapture.displayRotation(context);
        assertTrue(size.x > 0);
        assertTrue(size.y > 0);

        JSONObject json = SmartisaxScreenCapture.displayJson(context);
        assertEquals(size.x, json.getInt("width"));
        assertEquals(size.y, json.getInt("height"));
        assertEquals(rotation, json.getInt("rotation"));
        JSONArray names = json.names();
        assertNotNull(names);
        assertEquals(3, names.length());
        assertEquals("width", names.getString(0));
        assertEquals("height", names.getString(1));
        assertEquals("rotation", names.getString(2));
    }

    @Test
    public void displayFallbackCoversNullInvalidAndRuntimeService() throws Exception {
        Context application = RuntimeEnvironment.getApplication();
        Context nullWindow = new ContextWrapper(application) {
            @Override
            public Object getSystemService(String name) {
                return Context.WINDOW_SERVICE.equals(name) ? null : super.getSystemService(name);
            }
        };
        Context throwingWindow = new ContextWrapper(application) {
            @Override
            public Object getSystemService(String name) {
                if (Context.WINDOW_SERVICE.equals(name)) {
                    throw new IllegalStateException("window_boom");
                }
                return super.getSystemService(name);
            }
        };

        assertEquals(new Point(1080, 2340), SmartisaxScreenCapture.realDisplaySize(null));
        assertEquals(0, SmartisaxScreenCapture.displayRotation(null));
        JSONObject nullJson = SmartisaxScreenCapture.displayJson(null);
        assertEquals(1080, nullJson.getInt("width"));
        assertEquals(2340, nullJson.getInt("height"));
        assertEquals(0, nullJson.getInt("rotation"));
        JSONArray nullNames = nullJson.names();
        assertNotNull(nullNames);
        assertEquals(3, nullNames.length());
        assertEquals("width", nullNames.getString(0));
        assertEquals("height", nullNames.getString(1));
        assertEquals("rotation", nullNames.getString(2));

        assertEquals(new Point(1080, 2340), SmartisaxScreenCapture.realDisplaySize(nullWindow));
        assertEquals(0, SmartisaxScreenCapture.displayRotation(nullWindow));
        assertEquals(new Point(1080, 2340), SmartisaxScreenCapture.realDisplaySize(throwingWindow));
        assertEquals(0, SmartisaxScreenCapture.displayRotation(throwingWindow));

        android.view.Display display = ShadowDisplay.getDefaultDisplay();
        Point original = new Point();
        display.getRealSize(original);
        ShadowDisplay shadowDisplay = Shadow.extract(display);
        try {
            shadowDisplay.setRealWidth(0);
            shadowDisplay.setRealHeight(-7);
            assertEquals(
                    new Point(1080, 2340),
                    SmartisaxScreenCapture.realDisplaySize(application));
        } finally {
            shadowDisplay.setRealWidth(original.x);
            shadowDisplay.setRealHeight(original.y);
        }
    }

    @Test
    public void bitmapResultNullDirectAndNullGraphicBufferStayExact() throws Exception {
        Bitmap direct = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888);
        assertNull(invokeHidden("bitmapFromSurfaceResult",
                new Class<?>[] {Object.class}, new Object[] {null}));
        assertSame(direct, invokeHidden("bitmapFromSurfaceResult",
                new Class<?>[] {Object.class}, direct));
        assertNull(invokeHidden("bitmapFromSurfaceResult",
                new Class<?>[] {Object.class}, new NullGraphicBufferResult()));
    }

    @Test
    public void missingResultAccessorsMapConversionErrorAndCause() throws Exception {
        IOException error = invokeHiddenIOException(
                "bitmapFromSurfaceResult", new Class<?>[] {Object.class}, new Object());
        assertEquals(
                "surfacecontrol_screenshot_buffer_convert_failed class=java.lang.Object",
                error.getMessage());
        assertTrue(error.getCause() instanceof NoSuchMethodException);
    }

    @Test
    public void throwingResultAccessorPreservesInvocationCause() throws Exception {
        IOException error = invokeHiddenIOException(
                "bitmapFromSurfaceResult",
                new Class<?>[] {Object.class},
                new ThrowingGraphicBufferResult());
        assertEquals(
                "surfacecontrol_screenshot_buffer_convert_failed class="
                        + ThrowingGraphicBufferResult.class.getName(),
                error.getMessage());
        assertTrue(error.getCause() instanceof InvocationTargetException);
        assertTrue(error.getCause().getCause() instanceof IllegalStateException);
        assertEquals("graphic_boom", error.getCause().getCause().getMessage());
    }

    @Test
    public void readableBitmapKeepsSoftwareAndCopiesHardware() throws Exception {
        Bitmap software = Bitmap.createBitmap(4, 3, Bitmap.Config.ARGB_8888);
        assertSame(software, invokeHidden(
                "readableBitmap", new Class<?>[] {Bitmap.class}, software));

        Bitmap hardware = software.copy(Bitmap.Config.HARDWARE, false);
        assertNotNull(hardware);
        Bitmap readable = (Bitmap) invokeHidden(
                "readableBitmap", new Class<?>[] {Bitmap.class}, hardware);
        assertNotNull(readable);
        assertNotSame(hardware, readable);
        assertEquals(Bitmap.Config.ARGB_8888, readable.getConfig());
        assertEquals(4, readable.getWidth());
        assertEquals(3, readable.getHeight());
    }

    @Test
    public void pngMagicRequiresAllEightBytes() throws Exception {
        byte[] png = new byte[] {
                (byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a
        };
        assertEquals(true, invokeHidden("isPng", new Class<?>[] {byte[].class}, png));
        for (int index = 0; index < png.length; index++) {
            byte[] changed = png.clone();
            changed[index] ^= 0x01;
            assertEquals(false, invokeHidden(
                    "isPng", new Class<?>[] {byte[].class}, changed));
        }
        assertEquals(false, invokeHidden(
                "isPng", new Class<?>[] {byte[].class}, new byte[7]));
    }

    @Test
    public void visualSignatureUsesTwelveByTwelveLumaSampling() throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(12, 12, Bitmap.Config.ARGB_8888);
        for (int row = 0; row < 12; row++) {
            for (int column = 0; column < 12; column++) {
                int value = row * 12 + column;
                bitmap.setPixel(column, row, Color.rgb(value, value, value));
            }
        }
        byte[] signature = (byte[]) invokeHidden(
                "visualSignature", new Class<?>[] {Bitmap.class}, bitmap);
        assertEquals(144, signature.length);
        for (int index = 0; index < signature.length; index++) {
            assertEquals(index, signature[index] & 0xff);
        }

        Bitmap colors = Bitmap.createBitmap(12, 12, Bitmap.Config.ARGB_8888);
        colors.eraseColor(Color.rgb(255, 0, 0));
        byte[] redSignature = (byte[]) invokeHidden(
                "visualSignature", new Class<?>[] {Bitmap.class}, colors);
        assertEquals(76, redSignature[0] & 0xff);
        colors.eraseColor(Color.rgb(0, 255, 0));
        byte[] greenSignature = (byte[]) invokeHidden(
                "visualSignature", new Class<?>[] {Bitmap.class}, colors);
        assertEquals(150, greenSignature[0] & 0xff);
        colors.eraseColor(Color.rgb(0, 0, 255));
        byte[] blueSignature = (byte[]) invokeHidden(
                "visualSignature", new Class<?>[] {Bitmap.class}, colors);
        assertEquals(28, blueSignature[0] & 0xff);

        Bitmap coordinateMap = Bitmap.createBitmap(25, 19, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < coordinateMap.getHeight(); y++) {
            for (int x = 0; x < coordinateMap.getWidth(); x++) {
                coordinateMap.setPixel(x, y, Color.rgb(x * 10, y * 10, 0));
            }
        }
        byte[] coordinateSignature = (byte[]) invokeHidden(
                "visualSignature", new Class<?>[] {Bitmap.class}, coordinateMap);
        int[] expectedXs = {1, 3, 5, 7, 9, 11, 13, 15, 17, 19, 21, 23};
        int[] expectedYs = {1, 2, 4, 5, 7, 8, 10, 11, 13, 14, 16, 17};
        for (int row = 0; row < expectedYs.length; row++) {
            for (int column = 0; column < expectedXs.length; column++) {
                int expected = ((expectedXs[column] * 10) * 30
                        + (expectedYs[row] * 10) * 59) / 100;
                assertEquals(expected, coordinateSignature[row * 12 + column] & 0xff);
            }
        }
    }

    @Test
    public void observationFingerprintSummaryCloneAndJpegAliasStayExact() throws Exception {
        byte[] jpeg = new byte[] {1, 2, 3};
        byte[] visual = new byte[] {4};
        String initialFingerprint = sha256(jpeg);
        SmartisaxScreenCapture.AgentObservation observation =
                new SmartisaxScreenCapture.AgentObservation(800, 400, 720, 360, 3, jpeg, visual);
        visual[0] = 99;
        jpeg[0] = 9;

        SmartisaxScreenCapture.AgentObservation sameVisual =
                new SmartisaxScreenCapture.AgentObservation(
                        1, 1, 1, 1, 0, new byte[] {7}, new byte[] {4});
        assertEquals(0.0, observation.visualDistance(sameVisual), 0.0);
        assertEquals(initialFingerprint, observation.fingerprint());
        assertEquals(
                "data:image/jpeg;base64,"
                        + Base64.encodeToString(new byte[] {9, 2, 3}, Base64.NO_WRAP),
                observation.jpegDataUrl());
        JSONObject summary = observation.summaryJson();
        assertEquals(800, summary.getInt("originalWidth"));
        assertEquals(400, summary.getInt("originalHeight"));
        assertEquals(720, summary.getInt("scaledWidth"));
        assertEquals(360, summary.getInt("scaledHeight"));
        assertEquals(3, summary.getInt("rotation"));
        assertEquals("image/jpeg", summary.getString("mime"));
        assertEquals(3, summary.getInt("jpegBytes"));
        assertEquals("12x12", summary.getString("visualSignature"));
        assertEquals(initialFingerprint.substring(0, 16), summary.getString("fingerprint"));
        assertFalse(summary.getBoolean("stored"));
        JSONArray names = summary.names();
        assertNotNull(names);
        assertEquals(10, names.length());
        String[] expectedNames = {
                "originalWidth", "originalHeight", "scaledWidth", "scaledHeight",
                "rotation", "mime", "jpegBytes", "visualSignature", "fingerprint", "stored"
        };
        for (int index = 0; index < expectedNames.length; index++) {
            assertEquals(expectedNames[index], names.getString(index));
        }
    }

    @Test
    public void visualComparisonUsesUnsignedDistanceAndSentinels() {
        SmartisaxScreenCapture.AgentObservation high = observation(new byte[] {(byte) 0xff});
        SmartisaxScreenCapture.AgentObservation low = observation(new byte[] {0});
        SmartisaxScreenCapture.AgentObservation mismatch = observation(new byte[] {0, 0});
        SmartisaxScreenCapture.AgentObservation empty = observation(null);

        assertTrue(high.canCompareVisual(low));
        assertEquals(255.0, high.visualDistance(low), 0.0);
        assertEquals(1, high.visualChangedCells(low));
        assertEquals(1, high.visualCellCount());
        assertFalse(high.canCompareVisual(null));
        assertFalse(high.canCompareVisual(mismatch));
        assertFalse(empty.canCompareVisual(observation(null)));
        assertEquals(-1.0, high.visualDistance(mismatch), 0.0);
        assertEquals(0, high.visualChangedCells(mismatch));
    }

    @Test
    public void materialThresholdsRemainFourteenTwentyEightAndEighteen() {
        byte[] zero = new byte[144];
        byte[] averageFourteen = new byte[144];
        Arrays.fill(averageFourteen, (byte) 14);
        byte[] seventeenCells = new byte[144];
        Arrays.fill(seventeenCells, 0, 17, (byte) 28);
        byte[] eighteenCells = new byte[144];
        Arrays.fill(eighteenCells, 0, 18, (byte) 28);

        SmartisaxScreenCapture.AgentObservation base = observation(zero);
        assertTrue(base.materiallyDifferent(observation(averageFourteen)));
        assertFalse(base.materiallyDifferent(observation(seventeenCells)));
        assertTrue(base.materiallyDifferent(observation(eighteenCells)));
        assertEquals(17, base.visualChangedCells(observation(seventeenCells)));
        assertEquals(18, base.visualChangedCells(observation(eighteenCells)));
    }

    private static SmartisaxScreenCapture.AgentObservation observation(byte[] signature) {
        return new SmartisaxScreenCapture.AgentObservation(
                1, 1, 1, 1, 0, new byte[] {1}, signature);
    }

    private static void assertStaticMethod(
            String name, Class<?> returnType, Class<?>[] parameterTypes,
            Class<?>... exceptionTypes) throws Exception {
        Method method = OWNER.getDeclaredMethod(name, parameterTypes);
        assertTrue(Modifier.isStatic(method.getModifiers()));
        assertEquals(returnType, method.getReturnType());
        assertArrayEquals(exceptionTypes, method.getExceptionTypes());
    }

    private static void assertObservationMethod(
            String name, Class<?> returnType, Class<?>[] parameterTypes,
            Class<?>... exceptionTypes) throws Exception {
        Method method = SmartisaxScreenCapture.AgentObservation.class
                .getDeclaredMethod(name, parameterTypes);
        assertEquals(returnType, method.getReturnType());
        assertFalse(Modifier.isStatic(method.getModifiers()));
        assertArrayEquals(exceptionTypes, method.getExceptionTypes());
    }

    private static Object invokeHidden(
            String name, Class<?>[] parameterTypes, Object... arguments) throws Exception {
        MethodTarget target = hiddenMethod(name, parameterTypes);
        try {
            return target.method.invoke(target.receiver, arguments);
        } catch (InvocationTargetException error) {
            throw error;
        }
    }

    private static IOException invokeHiddenIOException(
            String name, Class<?>[] parameterTypes, Object... arguments) throws Exception {
        try {
            invokeHidden(name, parameterTypes, arguments);
            fail("expected IOException from " + name);
            return null;
        } catch (InvocationTargetException error) {
            assertTrue(error.getCause() instanceof IOException);
            return (IOException) error.getCause();
        }
    }

    private static MethodTarget hiddenMethod(
            String name, Class<?>[] parameterTypes) throws Exception {
        try {
            Method method = OWNER.getDeclaredMethod(name, parameterTypes);
            method.setAccessible(true);
            return new MethodTarget(null, method);
        } catch (NoSuchMethodException javaShapeMissing) {
            Class<?> companionClass = Class.forName(OWNER.getName() + "$Companion");
            Method method = companionClass.getDeclaredMethod(name, parameterTypes);
            method.setAccessible(true);
            Field field = OWNER.getDeclaredField("Companion");
            field.setAccessible(true);
            return new MethodTarget(field.get(null), method);
        }
    }

    private static String sha256(byte[] bytes) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder builder = new StringBuilder(digest.length * 2);
        for (byte value : digest) {
            builder.append(String.format("%02x", value & 0xff));
        }
        return builder.toString();
    }

    public static final class NullGraphicBufferResult {
        public Object getGraphicBuffer() {
            return null;
        }

        public Object getColorSpace() {
            return null;
        }
    }

    public static final class ThrowingGraphicBufferResult {
        public Object getGraphicBuffer() {
            throw new IllegalStateException("graphic_boom");
        }

        public Object getColorSpace() {
            return null;
        }
    }

    private static final class MethodTarget {
        final Object receiver;
        final Method method;

        MethodTarget(Object receiver, Method method) {
            this.receiver = receiver;
            this.method = method;
        }
    }
}
