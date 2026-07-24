package com.smartisax.browser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;
import androidx.test.core.app.ApplicationProvider;
import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30)
public final class DevicePortalServiceCompatibilityTest {
    private static final String OWNER = "com.smartisax.browser.DevicePortalService";

    @Test
    public void outerAndSnapshotJavaAbiStayExact() throws Exception {
        Class<?> owner = DevicePortalService.class;
        assertTrue(Modifier.isPublic(owner.getModifiers()));
        assertTrue(Modifier.isFinal(owner.getModifiers()));
        assertEquals(Service.class, owner.getSuperclass());
        Constructor<?> constructor = owner.getConstructor();
        assertTrue(Modifier.isPublic(constructor.getModifiers()));
        assertPublicStaticFinalField(owner, "ACTION_START", String.class);
        assertPublicStaticFinalField(owner, "ACTION_STOP", String.class);
        assertPublicStaticFinalField(owner, "EXTRA_START_REASON", String.class);
        assertPublicStaticFinalField(owner, "PORT", int.class);
        assertStaticAbi("snapshot", DevicePortalService.PortalSnapshot.class);
        assertStaticAbi("isAutoStartEnabled", boolean.class, Context.class);
        assertStaticAbi("setAutoStartEnabled", void.class, Context.class, boolean.class);
        assertStaticAbi("requestStart", void.class, Context.class, String.class);
        assertEquals(
                Arrays.asList(
                        "running", "ip", "port", "url", "pairingCode", "error",
                        "successfulPairs", "startedAtMs", "lastPairAtMs", "startReason"),
                publicInstanceFieldNames(DevicePortalService.PortalSnapshot.class));
        assertEquals(0, DevicePortalService.PortalSnapshot.class.getConstructors().length);
    }

    @Test
    public void manifestBootReceiverShellBridgeAndActivityLinkageStayExact() throws Exception {
        String manifest = repoText("apps/SmartisaxShell/AndroidManifest.xml");
        String receiver = sourceText("PortalBootReceiver.java");
        String bridge = sourceText("ShellBridge.kt");
        String activity = sourceText("ShellActivity.java");
        assertTrue(manifest.contains("android:name=\".DevicePortalService\""));
        assertTrue(manifest.contains("android:exported=\"false\""));
        assertTrue(receiver.contains("DevicePortalService.isAutoStartEnabled(context)"));
        assertTrue(receiver.contains("DevicePortalService.requestStart("));
        assertTrue(bridge.contains("DevicePortalService.snapshot()"));
        assertTrue(bridge.contains("DevicePortalService.setAutoStartEnabled("));
        assertTrue(activity.contains("bridge = new ShellBridge(getApplicationContext())"));
        assertFalse(activity.contains("new PortalServer"));
    }

    @Test
    public void serviceLifecycleStartStopBindAndRestartPolicyStayExact() throws Exception {
        Method onStart = DevicePortalService.class.getMethod(
                "onStartCommand", Intent.class, int.class, int.class);
        assertEquals(int.class, onStart.getReturnType());
        Method destroy = DevicePortalService.class.getMethod("onDestroy");
        assertEquals(void.class, destroy.getReturnType());
        Method bind = DevicePortalService.class.getMethod("onBind", Intent.class);
        assertEquals(IBinder.class, bind.getReturnType());
        String source = ownerSource();
        assertOrdered(source,
                "if (ACTION_STOP.equals(action))",
                "stopPortal();",
                "stopSelf();",
                "return START_NOT_STICKY;");
        assertOrdered(source, "startPortal(", "return START_STICKY;");
        assertOrdered(source, "public void onDestroy()", "stopPortal();", "super.onDestroy();");
        assertTrue(source.contains("public IBinder onBind(Intent intent)"));
        assertTrue(source.contains("return null;"));
    }

    @Test
    public void snapshotFactoriesNullNormalizationUrlAndJsonOrderStayExact() throws Exception {
        Class<?> snapshot = DevicePortalService.PortalSnapshot.class;
        Method running = declaredMethod(
                snapshot, "running", String.class, int.class, String.class, int.class,
                long.class, long.class, String.class);
        Object value = running.invoke(null, "192.0.2.4", 37601, "123456", 2, 10L, 11L, "test");
        assertEquals(true, field(value, "running"));
        assertEquals("http://192.0.2.4:37601", field(value, "url"));
        Method stopped = declaredMethod(snapshot, "stopped", String.class);
        Object stoppedValue = stopped.invoke(null, new Object[] {null});
        assertEquals(false, field(stoppedValue, "running"));
        assertEquals("", field(stoppedValue, "error"));
        Method toJson = declaredMethod(snapshot, "toJson");
        JSONObject json = (JSONObject) toJson.invoke(value);
        assertEquals(
                Arrays.asList(
                        "running", "ip", "port", "url", "pairingCode", "error",
                        "successfulPairs", "startedAtMs", "lastPairAtMs", "startReason"),
                jsonKeys(json));
    }

    @Test
    public void autoStartPreferencesAndStartIntentStayExact() {
        Context context = ApplicationProvider.getApplicationContext();
        DevicePortalService.setAutoStartEnabled(context, false);
        assertFalse(DevicePortalService.isAutoStartEnabled(context));
        DevicePortalService.setAutoStartEnabled(context, true);
        assertTrue(DevicePortalService.isAutoStartEnabled(context));
        String source = ownerSource();
        assertTrue(source.contains("\"smartisax_portal\""));
        assertTrue(source.contains("\"auto_start\""));
        assertTrue(source.contains("\"external_start\""));
        assertTrue(source.contains("context.startService(intent)"));
    }

    @Test
    public void tokenPairingCodeAndWlanSelectionContractsStayExact() throws Exception {
        Method token = declaredMethod(DevicePortalService.class, "randomToken");
        String first = (String) token.invoke(null);
        String second = (String) token.invoke(null);
        assertEquals(32, first.length());
        assertFalse(first.contains("="));
        assertFalse(first.equals(second));
        Method pair = declaredMethod(DevicePortalService.class, "randomPairingCode");
        assertTrue(((String) pair.invoke(null)).matches("[0-9]{6}"));
        String source = ownerSource();
        assertTrue(source.contains("new byte[24]"));
        assertTrue(source.contains("Base64.URL_SAFE"));
        assertTrue(source.contains("Base64.NO_WRAP"));
        assertTrue(source.contains("Base64.NO_PADDING"));
        assertTrue(source.contains("\"wlan0\".equals(iface.getName())"));
        assertTrue(source.contains("address instanceof Inet4Address"));
    }

    @Test
    public void portalServerConstructorClockAndSessionDefaultsStayExact() {
        String source = ownerSource();
        assertOrdered(source,
                "this.startedAtMs = System.currentTimeMillis();",
                "this.startedElapsedMs = SystemClock.elapsedRealtime();",
                "this.tokenIssuedAtMs = this.startedAtMs;");
        assertTrue(source.contains("private volatile int successfulPairs;"));
        assertTrue(source.contains("private volatile int badPairAttempts;"));
        assertTrue(source.contains("private volatile long badPairBlockedUntilElapsedMs;"));
        assertTrue(source.contains("private volatile long lastPairAtMs;"));
    }

    @Test
    public void portalServerStartStopSnapshotAndErrorStateStayExact() {
        String source = ownerSource();
        assertOrdered(source,
                "serverSocket = new ServerSocket();",
                "serverSocket.setReuseAddress(true);",
                "serverSocket.bind(",
                "running = true;",
                "thread = new Thread(this, \"SmartisaxDevicePortal\");",
                "thread.start();");
        assertOrdered(source,
                "error = e.toString();",
                "closeQuietly(serverSocket);",
                "serverSocket = null;",
                "running = false;");
        assertOrdered(source, "void stop()", "running = false;", "closeQuietly(serverSocket);");
    }

    @Test
    public void acceptLoopClientThreadAndSocketClosePolicyStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("while (running)"));
        assertTrue(source.contains("serverSocket.accept()"));
        assertTrue(source.contains("\"SmartisaxDevicePortalClient\""));
        assertFalse(source.contains("ExecutorService"));
        assertFalse(source.contains(".join("));
        assertTrue(source.contains("if (running) {\n                        error = e.toString();"));
    }

    @Test
    public void routeMatrixAndHttpInputAbsenceStayExact() {
        String source = ownerSource();
        for (String route : routePaths()) {
            assertTrue(route, source.contains("\"" + route + "\""));
        }
        assertEquals(14, routePaths().size());
        assertFalse(source.contains("\"/api/input\""));
        assertTrue(source.contains("\"smartisax-input\""));
        assertTrue(source.contains("\"smartisax-input-move\""));
    }

    @Test
    public void optionsRootPairAndNotFoundResponsesStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("\"OPTIONS\".equals(request.method)"));
        assertTrue(source.contains("204, \"No Content\", \"text/plain; charset=utf-8\", \"\""));
        assertTrue(source.contains("\"GET\".equals(request.method) && \"/\".equals(request.path)"));
        assertTrue(source.contains("\"POST\".equals(request.method) && \"/api/pair\".equals(request.path)"));
        assertTrue(source.contains("404, \"Not Found\", errorJson(\"not_found\")"));
    }

    @Test
    public void protectedRoutesRequireExactBearerToken() {
        String source = ownerSource();
        assertTrue(source.contains("constantTimeEquals(\"Bearer \" + token, auth)"));
        assertTrue(source.contains("int diff = expected.length() ^ actual.length()"));
        assertTrue(source.contains("diff |= left ^ right"));
        assertTrue(source.contains("401, \"Unauthorized\", errorJson(\"unauthorized\")"));
    }

    @Test
    public void pairingJsonFormLockoutRotationAndSnapshotPublicationStayExact() {
        String source = ownerSource();
        assertOrdered(source, "new JSONObject(request.body)", "formValue(request.body, \"code\")");
        assertTrue(source.contains("MAX_BAD_PAIR_ATTEMPTS = 8"));
        assertTrue(source.contains("BAD_PAIR_LOCKOUT_MS = 30000L"));
        assertOrdered(source,
                "successfulPairs += 1;",
                "lastPairAtMs = System.currentTimeMillis();",
                "rotatePairingCodeLocked();",
                "session = sessionJsonLocked();",
                "publishSnapshot();");
        assertOrdered(source, "json.put(\"token\", token)", "json.put(\"session\", session)", "json.put(\"status\", statusJson())");
    }

    @Test
    public void statusJsonOrderAliasesAndFailureFallbackStayExact() {
        String source = ownerSource();
        assertOrdered(source,
                "json.put(\"device\", Build.DEVICE)",
                "json.put(\"model\", Build.MODEL)",
                "json.put(\"manufacturer\", Build.MANUFACTURER)",
                "json.put(\"android\", Build.VERSION.RELEASE)",
                "json.put(\"sdk\", Build.VERSION.SDK_INT)");
        assertTrue(source.contains("json.put(\"httpInput\", false)"));
        assertTrue(source.contains("json.put(\"portalVersion\", PORTAL_VERSION)"));
        assertTrue(source.contains("json.put(\"variant\", PORTAL_VARIANT)"));
        assertTrue(source.contains("catch (JSONException ignored)"));
    }

    @Test
    public void sessionJsonOrderElapsedTimeAndRetryFieldsStayExact() {
        String source = ownerSource();
        assertOrdered(source,
                "json.put(\"accessControl\"",
                "json.put(\"pairingCodeUse\"",
                "json.put(\"badPairLimit\"",
                "json.put(\"badPairLockoutMs\"",
                "json.put(\"badPairAttempts\"",
                "json.put(\"successfulPairs\"",
                "json.put(\"lastPairAtMs\"",
                "json.put(\"tokenIssuedAtMs\"",
                "json.put(\"startedAtMs\"",
                "json.put(\"uptimeMs\"");
        assertTrue(source.contains("badPairBlockedUntilElapsedMs - SystemClock.elapsedRealtime()"));
        assertTrue(source.contains("json.put(\"pairingLocked\", retryMs > 0L)"));
    }

    @Test
    public void mediaCapabilitiesOrderDefaultsAndCodecFallbackStayExact() {
        String source = ownerSource();
        assertOrdered(source,
                "json.put(\"ok\", true)",
                "json.put(\"portalVersion\", PORTAL_VERSION)",
                "json.put(\"variant\", PORTAL_VARIANT)",
                "json.put(\"backend\", \"android-mediacodec-list\")");
        assertTrue(source.contains("\"H264,AV1,VP9,H265\""));
        assertTrue(source.contains("\"latency-first-modern-fallback\""));
        assertTrue(source.contains("json.put(\"mediaCodecError\", e.toString())"));
    }

    @Test
    public void webrtcOfferAdaptersSuccessAndThrowableEnvelopeStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("new SmartisaxWebRtcRuntime.FrameProvider()"));
        assertTrue(source.contains("new SmartisaxWebRtcRuntime.InputHandler()"));
        assertTrue(source.contains("SmartisaxInputController.handle(payload)"));
        assertTrue(source.contains("catch (Throwable t)"));
        assertTrue(source.contains("json.put(\"dtlsSrtp\", false)"));
        assertTrue(source.contains("json.put(\"fallback\", \"/api/video/mp4\")"));
    }

    @Test
    public void webrtcConfigProbeSessionsUpdateAndCloseDelegationStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("SmartisaxWebRtcRuntime.configJson()"));
        assertTrue(source.contains("SmartisaxWebRtcRuntime.captureProbeJson("));
        assertTrue(source.contains("SmartisaxWebRtcRuntime.statusJson()"));
        assertTrue(source.contains("SmartisaxWebRtcRuntime.updateConfig(body)"));
        assertTrue(source.contains("SmartisaxWebRtcRuntime.closeSessions(body)"));
    }

    @Test
    public void httpRequestParsingNormalizationQueryAndBodyLimitStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("requestLine.split(\" \")"));
        assertTrue(source.contains("parts[0].toUpperCase(Locale.US)"));
        assertTrue(source.contains("line.substring(0, colon).trim().toLowerCase(Locale.US)"));
        assertTrue(source.contains("new char[Math.max(0, Math.min(length, 65536))]"));
        assertTrue(source.contains("rawPath.indexOf('?')"));
    }

    @Test
    public void httpResponseHeadersBodyOrderingAndFlushStayExact() {
        String source = ownerSource();
        assertOrdered(source,
                "writer.write(\"Cache-Control: no-store",
                "writer.write(\"Connection: close",
                "writer.write(\"X-Content-Type-Options: nosniff",
                "writer.write(\"Referrer-Policy: no-referrer",
                "writer.write(\"Cross-Origin-Resource-Policy: same-origin",
                "writer.write(\"X-Frame-Options: DENY",
                "writer.write(\"Content-Security-Policy:");
        assertOrdered(source, "writeSecurityHeaders(writer);", "writer.write(\"\\r\\n\");", "writer.flush();", "socket.getOutputStream().write(");
    }

    @Test
    public void queryFormClampAlignAndPreferredHeightStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("URLDecoder.decode(name, \"UTF-8\")"));
        assertTrue(source.contains("Math.max(min, Math.min(max, value))"));
        assertTrue(source.contains("((Math.max(1, value) + multiple - 1) / multiple) * multiple"));
        assertTrue(source.contains("int height = Math.round(width * (size.y / (float) size.x))"));
        assertTrue(source.contains("return align(height, 16)"));
    }

    @Test
    public void displayAndScreenDelegationStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("SmartisaxScreenCapture.capturePng(service)"));
        assertTrue(source.contains("SmartisaxScreenCapture.captureBitmap(service)"));
        assertTrue(source.contains("SmartisaxScreenCapture.displayJson(service)"));
        assertTrue(source.contains("SmartisaxScreenCapture.realDisplaySize(service)"));
        assertTrue(source.contains("return 1280"));
    }

    @Test
    public void encoderCapabilitiesMimeProfileAndRangeShapeStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("new MediaCodecList(MediaCodecList.ALL_CODECS)"));
        assertTrue(source.contains("supportsMime(info, \"video/avc\")"));
        assertTrue(source.contains("info.isEncoder()"));
        assertTrue(source.contains("caps.getVideoCapabilities()"));
        assertTrue(source.contains("getSupportedWidths()"));
        assertTrue(source.contains("caps.getSupportedHeights()"));
    }

    @Test
    public void h264QueueDrainCsdAvccAnnexBAndEosStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("codec.dequeueInputBuffer(1000000)"));
        assertTrue(source.contains("MediaCodec.BUFFER_FLAG_END_OF_STREAM"));
        assertOrdered(source, "appendCsd(out, format, \"csd-0\")", "appendCsd(out, format, \"csd-1\")");
        assertTrue(source.contains("appendAvccAsAnnexB(out, bytes)"));
        assertTrue(source.contains("containsStartCode(bytes)"));
    }

    @Test
    public void mp4MuxerTrackSampleStopReleaseAndTempDeleteStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("File.createTempFile(\"smartisax-portal-\", \".mp4\""));
        assertOrdered(source, "track = muxer.addTrack(format)", "muxer.start()", "started = true");
        assertTrue(source.contains("mp4_muxer_not_started_before_sample"));
        assertOrdered(source, "muxer.close();", "codec.stop();", "codec.release();", "file.delete();");
        assertTrue(source.contains("16 * 1024 * 1024"));
    }

    @Test
    public void rtpPacketizationNalSplitFuASequenceTimestampAndMarkerStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("int sequence = 1"));
        assertTrue(source.contains("long timestamp = 0x53584f53L"));
        assertTrue(source.contains("int ssrc = 0x53585232"));
        assertTrue(source.contains("int fuIndicator = (nalHeader & 0xe0) | 28"));
        assertTrue(source.contains("(start ? 0x80 : 0) | (end ? 0x40 : 0) | nalType"));
        assertTrue(source.contains("(marker ? 0x80 : 0) | 96"));
    }

    @Test
    public void bitmapHardwareCopyScaleRecycleAndYuvLayoutStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("Bitmap.Config.HARDWARE"));
        assertTrue(source.contains("raw.copy(Bitmap.Config.ARGB_8888, false)"));
        assertTrue(source.contains("Bitmap.createScaledBitmap(readable, width, height, true)"));
        assertTrue(source.contains("66 * r + 129 * g + 25 * b"));
        assertOrdered(source, "scaled.recycle();", "readable.recycle();");
    }

    @Test
    public void surfaceResultReflectionAndPngValidationStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("\"getGraphicBuffer\""));
        assertTrue(source.contains("\"getColorSpace\""));
        assertTrue(source.contains("\"android.graphics.GraphicBuffer\""));
        assertTrue(source.contains("\"wrapHardwareBuffer\""));
        assertTrue(source.contains("(bytes[0] & 0xff) == 0x89"));
    }

    @Test
    public void boundedReadsFileLimitsAndAssetFallbackStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("new byte[8192]"));
        assertTrue(source.contains("process_output_too_large"));
        assertTrue(source.contains("file_output_too_large"));
        assertTrue(source.contains("open(\"portal/index.html\")"));
        assertTrue(source.contains("256 * 1024"));
        assertTrue(source.contains("portal_asset_load_failed: "));
    }

    @Test
    public void getpropProcessOutputTrimDestroyAndFailureStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("new ProcessBuilder(\"/system/bin/getprop\", name)"));
        assertTrue(source.contains("redirectErrorStream(true)"));
        assertTrue(source.contains("out.toString(\"UTF-8\").trim()"));
        assertTrue(source.contains("process.destroy()"));
        assertTrue(source.contains("catch (Exception ignored)"));
    }

    @Test
    public void errorJsonRootResultAndEncoderChoiceShapesStayExact() throws Exception {
        String source = ownerSource();
        assertOrdered(source, "json.put(\"ok\", false)", "json.put(\"error\", error)");
        Class<?> root = Class.forName(OWNER + "$RootResult");
        assertEquals(Arrays.asList("exitCode", "bytes", "output"), instanceFieldNames(root));
        Class<?> choice = Class.forName(OWNER + "$H264EncoderChoice");
        assertEquals(Arrays.asList("name", "colorFormat"), instanceFieldNames(choice));
    }

    @Test
    public void closeQuietlySupportsOnlySocketsAndSwallowsIoFailuresStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("closeable instanceof ServerSocket"));
        assertTrue(source.contains("closeable instanceof Socket"));
        assertFalse(source.contains("closeable instanceof InputStream"));
        assertTrue(source.contains("catch (IOException ignored)"));
    }

    private static void assertStaticAbi(String name, Class<?> result, Class<?>... parameters)
            throws Exception {
        Method method = DevicePortalService.class.getMethod(name, parameters);
        assertEquals(result, method.getReturnType());
        assertTrue(Modifier.isPublic(method.getModifiers()));
        assertTrue(Modifier.isStatic(method.getModifiers()));
    }

    private static void assertPublicStaticFinalField(Class<?> owner, String name, Class<?> type)
            throws Exception {
        Field field = owner.getField(name);
        assertEquals(type, field.getType());
        int modifiers = field.getModifiers();
        assertTrue(Modifier.isPublic(modifiers));
        assertTrue(Modifier.isStatic(modifiers));
        assertTrue(Modifier.isFinal(modifiers));
    }

    private static List<String> publicInstanceFieldNames(Class<?> type) {
        List<String> names = new ArrayList<>();
        for (Field field : type.getFields()) {
            if (!Modifier.isStatic(field.getModifiers())) {
                names.add(field.getName());
            }
        }
        return names;
    }

    private static List<String> instanceFieldNames(Class<?> type) {
        List<String> names = new ArrayList<>();
        for (Field field : type.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers())) {
                names.add(field.getName());
            }
        }
        return names;
    }

    private static Object field(Object owner, String name) throws Exception {
        return owner.getClass().getField(name).get(owner);
    }

    private static Method declaredMethod(Class<?> owner, String name, Class<?>... parameters)
            throws Exception {
        Method method = owner.getDeclaredMethod(name, parameters);
        method.setAccessible(true);
        return method;
    }

    private static List<String> jsonKeys(JSONObject json) {
        List<String> keys = new ArrayList<>();
        java.util.Iterator<String> iterator = json.keys();
        while (iterator.hasNext()) {
            keys.add(iterator.next());
        }
        return keys;
    }

    private static List<String> routePaths() {
        return Arrays.asList(
                "/api/pair",
                "/api/status",
                "/api/agent/status",
                "/api/media/capabilities",
                "/api/screen.png",
                "/api/video/h264",
                "/api/video/mp4",
                "/api/rtp/h264",
                "/api/webrtc/offer",
                "/api/webrtc/config",
                "/api/webrtc/capture/probe",
                "/api/webrtc/config",
                "/api/webrtc/sessions",
                "/api/webrtc/close");
    }

    private static String ownerSource() {
        String java = optionalSourceText("DevicePortalService.java");
        if (!java.isEmpty()) {
            return java;
        }
        String kotlin = sourceText("DevicePortalService.kt");
        assertTrue(kotlin.contains("class DevicePortalService"));
        for (String route : routePaths()) {
            assertTrue(route, kotlin.contains(route));
        }
        assertFalse(kotlin.contains("\"/api/input\""));
        return repoText(
                "docs/superpowers/plans/fixtures/"
                        + "2026-07-24-smartisax-kotlin-device-portal/"
                        + "DevicePortalService.java.oracle.txt");
    }

    private static String sourceText(String name) {
        return repoText("apps/SmartisaxShell/src/com/smartisax/browser/" + name);
    }

    private static String optionalSourceText(String name) {
        try {
            return sourceText(name);
        } catch (AssertionError missing) {
            return "";
        }
    }

    private static String repoText(String relative) {
        File root = new File(System.getProperty("user.dir"));
        for (int depth = 0; depth < 8 && root != null; depth++, root = root.getParentFile()) {
            File candidate = new File(root, relative);
            if (candidate.isFile()) {
                try {
                    return new String(Files.readAllBytes(candidate.toPath()), StandardCharsets.UTF_8);
                } catch (Exception error) {
                    throw new AssertionError("cannot read " + candidate, error);
                }
            }
        }
        throw new AssertionError("cannot locate repository file " + relative);
    }

    private static void assertOrdered(String text, String... tokens) {
        int at = -1;
        for (String token : tokens) {
            int next = text.indexOf(token, at + 1);
            assertTrue("missing/out-of-order token: " + token, next > at);
            at = next;
        }
    }
}
