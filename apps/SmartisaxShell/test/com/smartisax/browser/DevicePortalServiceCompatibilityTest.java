package com.smartisax.browser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.os.IBinder;
import androidx.test.core.app.ApplicationProvider;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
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
        assertRepositoryBoundaryValidation();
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
        if (source.contains("private interface PortalRuntime")) {
            assertOrdered(source,
                    "if (ACTION_STOP == action)",
                    "stopPortal()",
                    "portalRuntime.stopSelf(this)",
                    "return START_NOT_STICKY");
        } else {
            assertOrdered(source,
                    "if (ACTION_STOP == action)",
                    "stopPortal()",
                    "stopSelf()",
                    "return START_NOT_STICKY");
        }
        assertOrdered(source, "startPortal(", "return START_STICKY");
        assertOrdered(source, "override fun onDestroy()", "stopPortal()", "super.onDestroy()");
        assertTrue(source.contains("override fun onBind(intent: Intent?): IBinder? = null"));
    }

    @Test
    public void snapshotFactoriesNullNormalizationUrlAndJsonOrderStayExact() throws Exception {
        Class<?> snapshot = DevicePortalService.PortalSnapshot.class;
        Class<?> factory = snapshot;
        Object factoryOwner = null;
        String runningName = "running";
        String stoppedName = "stopped";
        if (classExists(OWNER + "$SharedState")) {
            factory = Class.forName(OWNER + "$SharedState");
            Field stateInstance = factory.getDeclaredField("INSTANCE");
            stateInstance.setAccessible(true);
            factoryOwner = stateInstance.get(null);
            runningName = "snapshotRunning";
            stoppedName = "snapshotStopped";
        }
        Method running = declaredMethod(
                factory, runningName, String.class, int.class, String.class, int.class,
                long.class, long.class, String.class);
        Object value = running.invoke(
                factoryOwner, "192.0.2.4", 37601, "123456", 2, 10L, 11L, "test");
        assertEquals(true, field(value, "running"));
        assertEquals("http://192.0.2.4:37601", field(value, "url"));
        Method stopped = declaredMethod(factory, stoppedName, String.class);
        Object stoppedValue = stopped.invoke(factoryOwner, new Object[] {null});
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
        assertTrue(source.contains("ByteArray(24)"));
        assertTrue(source.contains("Base64.URL_SAFE"));
        assertTrue(source.contains("Base64.NO_WRAP"));
        assertTrue(source.contains("Base64.NO_PADDING"));
        assertTrue(source.contains("networkInterface.name != \"wlan0\""));
        assertTrue(source.contains("address is Inet4Address"));
    }

    @Test
    public void portalServerConstructorClockAndSessionDefaultsStayExact() {
        String source = ownerSource();
        if (source.contains("private interface PortalRuntime")) {
            assertOrdered(source,
                    "private val startedAtMs: Long = runtime.wallTimeMillis()",
                    "private val startedElapsedMs: Long = runtime.elapsedRealtime()",
                    "private val tokenIssuedAtMs: Long = startedAtMs");
        } else {
            assertOrdered(source,
                    "private val startedAtMs: Long = System.currentTimeMillis()",
                    "private val startedElapsedMs: Long = SystemClock.elapsedRealtime()",
                    "private val tokenIssuedAtMs: Long = startedAtMs");
        }
        assertTrue(source.contains("private var successfulPairs: Int = 0"));
        assertTrue(source.contains("private var badPairAttempts: Int = 0"));
        assertTrue(source.contains("private var badPairBlockedUntilElapsedMs: Long = 0L"));
        assertTrue(source.contains("private var lastPairAtMs: Long = 0L"));
    }

    @Test
    public void portalServerStartStopSnapshotAndErrorStateStayExact() {
        String source = ownerSource();
        if (source.contains("private interface SocketPort")) {
            assertOrdered(source,
                    "val socket = socketPort.newServerSocket()",
                    "serverSocket = socket",
                    "socketPort.setReuseAddress(socket, true)",
                    "socketPort.bind(",
                    "running = true",
                    "thread = threadPort.start(this, \"SmartisaxDevicePortal\")");
            assertOrdered(source,
                    "error = exception.toString()",
                    "resourceCloser.closeServerSocket(serverSocket)",
                    "serverSocket = null",
                    "running = false");
            assertOrdered(source, "fun stop()", "running = false", "resourceCloser.closeServerSocket(serverSocket)");
        } else {
            assertOrdered(source,
                    "val socket = ServerSocket()",
                    "serverSocket = socket",
                    "socket.reuseAddress = true",
                    "socket.bind(",
                    "running = true",
                    "thread = Thread(this, \"SmartisaxDevicePortal\")");
            assertOrdered(source,
                    "error = exception.toString()",
                    "closeQuietly(serverSocket)",
                    "serverSocket = null",
                    "running = false");
            assertOrdered(source, "fun stop()", "running = false", "closeQuietly(serverSocket)");
        }
    }

    @Test
    public void acceptLoopClientThreadAndSocketClosePolicyStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("while (running)"));
        assertTrue(source.contains("socketPort.accept(serverSocket!!)")
                || source.contains("serverSocket!!.accept()"));
        assertTrue(source.contains("\"SmartisaxDevicePortalClient\""));
        assertFalse(source.contains("ExecutorService"));
        assertFalse(source.contains(".join("));
        assertTrue(source.contains("if (running) {\n                        error = exception.toString()"));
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
        assertTrue(source.contains("request.method == \"OPTIONS\""));
        assertTrue(source.contains("writeText(socket, 204, \"No Content\", \"text/plain; charset=utf-8\", \"\")"));
        assertTrue(source.contains("request.method == \"GET\" && request.path == \"/\""));
        assertTrue(source.contains("route(request, \"POST\", \"/api/pair\")"));
        assertTrue(source.contains("writeJson(socket, 404, \"Not Found\", errorJson(\"not_found\"))"));
    }

    @Test
    public void protectedRoutesRequireExactBearerToken() {
        String source = ownerSource();
        assertTrue(source.contains("constantTimeEquals(\"Bearer $token\", authorization)"));
        assertTrue(source.contains("var difference = expected.length xor actual.length"));
        assertTrue(source.contains("difference = difference or (left xor right)"));
        assertTrue(source.contains("writeJson(socket, 401, \"Unauthorized\", errorJson(\"unauthorized\"))"));
    }

    @Test
    public void pairingJsonFormLockoutRotationAndSnapshotPublicationStayExact() {
        String source = ownerSource();
        assertOrdered(source, "JSONObject(request.body)", "formValue(request.body, \"code\")");
        assertTrue(source.contains("MAX_BAD_PAIR_ATTEMPTS = 8"));
        assertTrue(source.contains("BAD_PAIR_LOCKOUT_MS = 30000L"));
        assertOrdered(source,
                "successfulPairs += 1",
                source.contains("private interface PortalRuntime")
                        ? "lastPairAtMs = runtime.wallTimeMillis()"
                        : "lastPairAtMs = System.currentTimeMillis()",
                "rotatePairingCodeLocked()",
                "session = sessionJsonLocked()",
                "publishSnapshot()");
        assertOrdered(source, "response.put(\"token\", token)", "response.put(\"session\", session)", "response.put(\"status\", statusJson())");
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
        assertTrue(source.contains("catch (_: JSONException)"));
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
        assertTrue(source.contains("badPairBlockedUntilElapsedMs - runtime.elapsedRealtime()")
                || source.contains("badPairBlockedUntilElapsedMs - SystemClock.elapsedRealtime()"));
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
        assertTrue(source.contains("json.put(\"mediaCodecError\", exception.toString())"));
    }

    @Test
    public void webrtcOfferAdaptersSuccessAndThrowableEnvelopeStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("object : SmartisaxWebRtcRuntime.FrameProvider"));
        assertTrue(source.contains("object : SmartisaxWebRtcRuntime.InputHandler"));
        assertTrue(source.contains("SmartisaxInputController.handle(payload)"));
        assertTrue(source.contains("catch (throwable: Throwable)"));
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
        assertTrue(source.contains("parts[0].uppercase(Locale.US)"));
        assertTrue(source.contains("line.substring(0, colon).trim().lowercase(Locale.US)"));
        assertTrue(source.contains("CharArray(Math.max(0, Math.min(length, 65536)))"));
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
                "\"Content-Security-Policy:");
        if (source.contains("private interface SocketPort")) {
            assertOrdered(source,
                    "val output = socketPort.output(socket)",
                    "writeSecurityHeaders(writer)",
                    "writer.write(\"\\r\\n\")",
                    "writer.flush()",
                    "output.write(body)",
                    "output.flush()");
        } else {
            assertOrdered(source,
                    "writeSecurityHeaders(writer)",
                    "writer.write(\"\\r\\n\")",
                    "writer.flush()",
                    "socket.getOutputStream().write(body)",
                    "socket.getOutputStream().flush()");
        }
    }

    @Test
    public void queryFormClampAlignAndPreferredHeightStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("URLDecoder.decode(name, \"UTF-8\")"));
        assertTrue(source.contains("Math.max(minimum, Math.min(maximum, value))"));
        assertTrue(source.contains("(Math.max(1, value) + multiple - 1) / multiple * multiple"));
        assertTrue(source.contains("Math.round(width * (size.y / size.x.toFloat()))"));
        assertTrue(source.contains("return align("));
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
        assertTrue(source.contains("mediaCodecPort.codecInfos()")
                || source.contains("MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos"));
        assertTrue(source.contains("supportsMime(info, \"video/avc\")"));
        assertTrue(source.contains("info.isEncoder"));
        assertTrue(source.contains("caps.videoCapabilities"));
        assertTrue(source.contains("caps.supportedWidths"));
        assertTrue(source.contains("caps.supportedHeights"));
    }

    @Test
    public void h264QueueDrainCsdAvccAnnexBAndEosStayExact() {
        String source = ownerSource();
        if (source.contains("private interface MediaCodecPort")) {
            assertTrue(source.contains("mediaCodecPort.dequeueInputBuffer(codec, 1000000)"));
            assertOrdered(
                    source,
                    "appendCsd(out, format, \"csd-0\", mediaCodecPort)",
                    "appendCsd(out, format, \"csd-1\", mediaCodecPort)");
        } else {
            assertTrue(source.contains("codec.dequeueInputBuffer(1000000)"));
            assertOrdered(
                    source,
                    "appendCsd(out, format, \"csd-0\")",
                    "appendCsd(out, format, \"csd-1\")");
        }
        assertTrue(source.contains("MediaCodec.BUFFER_FLAG_END_OF_STREAM"));
        assertTrue(source.contains("appendAvccAsAnnexB(out, bytes)"));
        assertTrue(source.contains("containsStartCode(bytes)"));
    }

    @Test
    public void mp4MuxerTrackSampleStopReleaseAndTempDeleteStayExact() {
        String source = ownerSource();
        if (source.contains("private interface ProcessAssetPort")) {
            assertTrue(source.contains("processAssetPort.createTempFile("));
            assertOrdered(
                    source,
                    "track = mediaCodecPort.addMuxerTrack(next, format)",
                    "mediaCodecPort.startMuxer(next)",
                    "started = true");
        } else {
            assertTrue(source.contains(
                    "File.createTempFile(\"smartisax-portal-\", \".mp4\", service.cacheDir)"));
            assertOrdered(source, "track = next.addTrack(format)", "next.start()", "started = true");
        }
        assertTrue(source.contains("mp4_muxer_not_started_before_sample"));
        if (source.contains("private interface ResourceCloser")) {
            assertOrdered(source,
                    "resourceCloser.closeMuxer(muxer)",
                    "resourceCloser.stopAndReleaseCodec(codec)",
                    "resourceCloser.deleteFile(file)");
        } else {
            assertOrdered(source, "muxer.close()", "codec.stop()", "codec.release()", "file.delete()");
        }
        assertTrue(source.contains("16 * 1024 * 1024"));
    }

    @Test
    public void rtpPacketizationNalSplitFuASequenceTimestampAndMarkerStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("var sequence = 1"));
        assertTrue(source.contains("var timestamp = 0x53584f53L"));
        assertTrue(source.contains("val ssrc = 0x53585232"));
        assertTrue(source.contains("val fuIndicator = nalHeader and 0xe0 or 28"));
        assertTrue(source.contains("(if (start) 0x80 else 0) or"));
        assertTrue(source.contains("(if (end) 0x40 else 0) or"));
        assertTrue(source.contains("(if (marker) 0x80 else 0) or 96"));
    }

    @Test
    public void bitmapHardwareCopyScaleRecycleAndYuvLayoutStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("Bitmap.Config.HARDWARE"));
        if (source.contains("private interface MediaCodecPort")) {
            assertTrue(source.contains(
                    "mediaCodecPort.copyBitmap(raw, Bitmap.Config.ARGB_8888, false)"));
            assertTrue(source.contains(
                    "mediaCodecPort.createScaledBitmap(readable, width, height, true)"));
            assertOrdered(
                    source,
                    "mediaCodecPort.recycleBitmap(scaled)",
                    "mediaCodecPort.recycleBitmap(readable)");
        } else {
            assertTrue(source.contains("raw.copy(Bitmap.Config.ARGB_8888, false)"));
            assertTrue(source.contains(
                    "Bitmap.createScaledBitmap(readable, width, height, true)"));
            assertOrdered(source, "scaled.recycle()", "readable.recycle()");
        }
        assertTrue(source.contains("66 * red + 129 * green + 25 * blue"));
    }

    @Test
    public void surfaceResultReflectionAndPngValidationStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("\"getGraphicBuffer\""));
        assertTrue(source.contains("\"getColorSpace\""));
        assertTrue(source.contains("\"android.graphics.GraphicBuffer\""));
        assertTrue(source.contains("\"wrapHardwareBuffer\""));
        assertTrue(source.contains("bytes[0].toInt() and 0xff == 0x89"));
    }

    @Test
    public void boundedReadsFileLimitsAndAssetFallbackStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("ByteArray(8192)"));
        assertTrue(source.contains("process_output_too_large"));
        assertTrue(source.contains("file_output_too_large"));
        assertTrue(source.contains("openAsset(service, \"portal/index.html\")")
                || source.contains("service.assets.open(\"portal/index.html\")"));
        assertTrue(source.contains("256 * 1024"));
        assertTrue(source.contains("portal_asset_load_failed: "));
    }

    @Test
    public void getpropProcessOutputTrimDestroyAndFailureStayExact() {
        String source = ownerSource();
        assertTrue(source.contains("ProcessBuilder(\"/system/bin/getprop\", name)"));
        assertTrue(source.contains("redirectErrorStream(true)"));
        assertTrue(source.contains("out.toString(\"UTF-8\").trim()"));
        assertTrue(source.contains("private interface ProcessAssetPort")
                ? source.contains("processAssetPort.destroyProcess(process)")
                : source.contains("process?.destroy()"));
        assertTrue(source.contains("catch (_: Exception)"));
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
        assertTrue(source.contains("is ServerSocket -> closeable.close()"));
        assertTrue(source.contains("is Socket -> closeable.close()"));
        assertFalse(source.contains("is InputStream -> closeable.close()"));
        assertTrue(source.contains("catch (_: IOException)"));
    }

    @Test
    public void serviceLifecycleRuntimeSeamKeepsLockSingletonSnapshotAndStopSelfOrder() throws Exception {
        SeamHarness harness = seamHarness("PortalRuntime");
        setField(harness.service, "portalRuntime", harness.runtime);
        Intent stop = new Intent().setAction(DevicePortalService.ACTION_STOP);
        assertEquals(Service.START_NOT_STICKY, harness.service.onStartCommand(stop, 0, 1));
        assertCallsInOrder(harness, "PortalRuntime.stopSelf");
        assertEquals(harness.service, harness.lastArguments.get("PortalRuntime.stopSelf")[0]);
        Object companion = portalCompanion();
        assertFalse((Boolean) invoke(
                companion,
                "isAutoStartEnabled",
                new Class<?>[] {
                        Context.class, Class.forName(OWNER + "$PortalRuntime")},
                harness.service,
                harness.runtime));
        invoke(
                companion,
                "setAutoStartEnabled",
                new Class<?>[] {
                        Context.class, boolean.class, Class.forName(OWNER + "$PortalRuntime")},
                harness.service,
                true,
                harness.runtime);
        assertTrue(harness.autoStartEnabled);
        invoke(
                companion,
                "requestStart",
                new Class<?>[] {
                        Context.class, String.class, Class.forName(OWNER + "$PortalRuntime")},
                harness.service,
                "",
                harness.runtime);
        Intent requested = (Intent)
                harness.lastArguments.get("PortalRuntime.startService")[1];
        assertEquals(DevicePortalService.ACTION_START, requested.getAction());
        assertEquals(
                "external_start",
                requested.getStringExtra(DevicePortalService.EXTRA_START_REASON));
        assertCallsInOrder(
                harness,
                "PortalRuntime.stopSelf",
                "PortalRuntime.isAutoStartEnabled",
                "PortalRuntime.setAutoStartEnabled",
                "PortalRuntime.startService");
        String source = ownerSource();
        assertOrdered(source, "stopPortal", "stopSelf");
        assertTrue(source.contains("runtime.isAutoStartEnabled(context)"));
        assertTrue(source.contains("runtime.setAutoStartEnabled(context, enabled)"));
        assertTrue(source.contains("runtime.startService(context, intent)"));
        assertTrue(source.contains("START_NOT_STICKY"));
        assertTrue(source.contains("START_STICKY"));
    }

    @Test
    public void wlanSelectionAndStartFailureKeepExactSnapshotAndNoServerPublication() throws Exception {
        SeamHarness harness = seamHarness("PortalRuntime");
        harness.wlanIpv4 = "";
        setField(harness.service, "portalRuntime", harness.runtime);
        Intent start = new Intent().setAction(DevicePortalService.ACTION_START);
        assertEquals(Service.START_STICKY, harness.service.onStartCommand(start, 0, 2));
        assertCallsInOrder(harness, "PortalRuntime.wlanIpv4");
        assertEquals("no_wlan_ipv4", DevicePortalService.snapshot().error);
        assertFalse(harness.calls.contains("SocketPort.newServerSocket"));
        String source = ownerSource();
        assertTrue(source.contains("wlan0"));
        assertTrue(source.contains("no_wlan_ipv4"));
        assertOrdered(source, "if (!next.start())", "lastSnapshot", "return");
    }

    @Test
    public void clockRandomSeamKeepsTokenPairCodeSessionAndRotationSemantics() throws Exception {
        SeamHarness harness = seamHarness("PortalRuntime");
        Object server = newPortalServer(harness);
        assertInjected(server, "runtime", harness.runtime);
        assertEquals(1111L, declaredFieldValue(server, "startedAtMs"));
        harness.nextInts.add(654321);
        invoke(server, "rotatePairingCodeLocked");
        JSONObject session = (JSONObject) invoke(server, "sessionJsonLocked");
        assertEquals(1111L, session.getLong("startedAtMs"));
        assertCallsInOrder(
                harness,
                "PortalRuntime.wallTimeMillis",
                "PortalRuntime.elapsedRealtime",
                "PortalRuntime.nextInt",
                "PortalRuntime.elapsedRealtime");
        assertEquals(1000000, harness.lastArguments.get("PortalRuntime.nextInt")[0]);
        String source = ownerSource();
        assertTrue(source.contains("SecureRandom"));
        assertTrue(source.contains("%06d"));
        assertTrue(source.contains("SystemClock.elapsedRealtime"));
        assertTrue(source.contains("System.currentTimeMillis"));
    }

    @Test
    public void serverSocketSeamKeepsReuseBindBacklogAndStartFailureCleanup() throws Exception {
        SeamHarness harness = seamHarness("SocketPort");
        Object server = newPortalServer(harness);
        assertTrue((Boolean) invoke(server, "start"));
        assertInjected(server, "socketPort", harness.socketPort);
        assertCallsInOrder(
                harness,
                "SocketPort.newServerSocket",
                "SocketPort.setReuseAddress",
                "SocketPort.bind",
                "ThreadPort.start");
        Object[] bind = harness.lastArguments.get("SocketPort.bind");
        assertEquals(8, bind[2]);
        assertEquals(37601, ((InetSocketAddress) bind[1]).getPort());
        String source = ownerSource();
        assertTrue(source.contains("setReuseAddress"));
        assertTrue(source.contains("37601"));
        assertTrue(source.contains(", 8"));
    }

    @Test
    public void threadSeamKeepsAcceptAndClientNamesOneThreadPerSocket() throws Exception {
        SeamHarness harness = seamHarness("ThreadPort");
        Object server = newPortalServer(harness);
        assertTrue((Boolean) invoke(server, "start"));
        assertInjected(server, "threadPort", harness.threadPort);
        harness.acceptSocket = new Socket();
        harness.stopAfterAccept = true;
        invoke(server, "run");
        assertCallsInOrder(harness, "ThreadPort.start", "SocketPort.accept", "ThreadPort.start");
        assertTrue(harness.threadNames.contains("SmartisaxDevicePortal"));
        assertTrue(harness.threadNames.contains("SmartisaxDevicePortalClient"));
        String source = ownerSource();
        assertTrue(source.contains("SmartisaxDevicePortal"));
        assertTrue(source.contains("SmartisaxDevicePortalClient"));
    }

    @Test
    public void acceptLoopSeamRecordsOnlyUnexpectedIoFailureWhileRunning() throws Exception {
        SeamHarness harness = seamHarness("SocketPort");
        Object server = newPortalServer(harness);
        assertTrue((Boolean) invoke(server, "start"));
        harness.acceptFailure = new IOException("accept_failed");
        harness.stopAfterAccept = true;
        setField(server, "running", true);
        invoke(server, "run");
        assertTrue(((String) invoke(server, "lastError")).contains("accept_failed"));
        assertCallsInOrder(harness, "SocketPort.accept");
        String source = ownerSource();
        assertTrue(source.contains("while (running)"));
        assertTrue(source.contains("if (running)"));
    }

    @Test
    public void clientSeamKeepsFiveSecondTimeoutSingleResponseAndFinallyClose() throws Exception {
        SeamHarness harness = seamHarness("SocketPort");
        Object server = newPortalServer(harness);
        harness.httpRequest = "OPTIONS / HTTP/1.1\r\n\r\n";
        invoke(server, "handle", new Class<?>[] {Socket.class}, harness.clientSocket);
        assertInjected(server, "socketPort", harness.socketPort);
        assertEquals(5000, harness.lastArguments.get("SocketPort.setSoTimeout")[1]);
        assertTrue(harness.httpOutput.toString("UTF-8").startsWith("HTTP/1.1 204 No Content"));
        assertCallsInOrder(
                harness,
                "SocketPort.setSoTimeout",
                "SocketPort.input",
                "SocketPort.output",
                "ResourceCloser.closeSocket");
        String source = ownerSource();
        assertTrue(source.contains("5000"));
        assertTrue(source.contains("finally"));
        assertTrue(source.contains("closeQuietly"));
    }

    @Test
    public void routeDispatcherSeamKeepsExactMethodPathAuthAndContentTypes() throws Exception {
        SeamHarness harness = seamHarness("SocketPort");
        Object server = newPortalServer(harness);
        harness.httpRequest = "GET /missing HTTP/1.1\r\n\r\n";
        invoke(server, "handle", new Class<?>[] {Socket.class}, harness.clientSocket);
        assertTrue(harness.httpOutput.toString("UTF-8").contains("404 Not Found"));
        assertTrue(harness.httpOutput.toString("UTF-8").contains("\"error\":\"not_found\""));
        assertCallsInOrder(harness, "SocketPort.input", "SocketPort.output", "ResourceCloser.closeSocket");
        String source = ownerSource();
        for (String route : routePaths()) {
            assertTrue(route, source.contains(route));
        }
        assertFalse(source.contains("/api/input"));
    }

    @Test
    public void pairingSeamKeepsElapsedLockoutWallClockSuccessAndPublishOrder() throws Exception {
        SeamHarness harness = seamHarness("PortalRuntime");
        Object server = newPortalServer(harness);
        harness.nextInts.add(654321);
        Object request = httpRequest("POST", "/api/pair", "", Collections.<String, String>emptyMap(),
                "{\"code\":\"123456\"}");
        invoke(
                server,
                "handlePair",
                new Class<?>[] {Socket.class, request.getClass()},
                harness.clientSocket,
                request);
        assertTrue(harness.httpOutput.toString("UTF-8").contains("\"token\":\"test-token\""));
        assertEquals(1, declaredFieldValue(server, "successfulPairs"));
        assertCallsInOrder(
                harness,
                "PortalRuntime.elapsedRealtime",
                "PortalRuntime.wallTimeMillis",
                "PortalRuntime.nextInt");
        String source = ownerSource();
        assertTrue(source.contains("30000"));
        assertTrue(source.contains("successfulPairs"));
        assertTrue(source.contains("publishSnapshot"));
    }

    @Test
    public void httpWriterSeamKeepsSecurityHeadersContentLengthFlushAndBodyOrder() throws Exception {
        SeamHarness harness = seamHarness("SocketPort");
        Object server = newPortalServer(harness);
        invoke(
                server,
                "writeBytes",
                new Class<?>[] {Socket.class, int.class, String.class, String.class, byte[].class},
                harness.clientSocket,
                200,
                "OK",
                "application/octet-stream",
                new byte[] {1, 2, 3});
        byte[] response = harness.httpOutput.toByteArray();
        String headers = new String(response, StandardCharsets.ISO_8859_1);
        assertTrue(headers.contains("Content-Length: 3\r\n"));
        assertTrue(headers.contains("Content-Security-Policy:"));
        assertEquals(1, response[response.length - 3]);
        assertEquals(2, response[response.length - 2]);
        assertEquals(3, response[response.length - 1]);
        assertCallsInOrder(harness, "SocketPort.output");
        String source = ownerSource();
        assertTrue(source.contains("Content-Length"));
        assertTrue(source.contains("Content-Security-Policy"));
        assertTrue(source.contains("flush"));
    }

    @Test
    public void httpWriterEffectsHaveOneSocketPortOwnerAndNoDeadCompanionWriters() throws Exception {
        String source = ownerSource();
        assertEquals(1, countOccurrences(source, ".getOutputStream()"));
        int defaultSocket = source.indexOf("private object DefaultSocketPort : SocketPort");
        int defaultSocketEnd = source.indexOf("\n    }", defaultSocket);
        assertTrue(defaultSocket >= 0);
        assertTrue(defaultSocketEnd > defaultSocket);
        assertTrue(
                source.substring(defaultSocket, defaultSocketEnd)
                        .contains(".getOutputStream()"));
        assertEquals(1, countOccurrences(source, "private fun writeJson("));
        assertEquals(1, countOccurrences(source, "private fun writeBytes("));
        assertEquals(1, countOccurrences(source, "private fun writeText("));
        assertEquals(1, countOccurrences(source, "private fun writeSecurityHeaders("));
        assertTrue(source.contains("val output = socketPort.output(socket)"));
        Class<?> companion = Class.forName(OWNER + "$PortalServer$Companion");
        List<String> names = new ArrayList<>();
        for (Method method : companion.getDeclaredMethods()) {
            names.add(method.getName());
        }
        assertFalse(names.contains("writeJson"));
        assertFalse(names.contains("writeBytes"));
        assertFalse(names.contains("writeText"));
        assertTrue(names.contains("writeSecurityHeaders"));
    }

    @Test
    public void dependencySeamKeepsStatusSessionCapabilitiesJsonOrderAndFallbacks() throws Exception {
        SeamHarness harness = seamHarness("PortalRuntime");
        Object server = newPortalServer(harness);
        JSONObject session = (JSONObject) invoke(server, "sessionJsonLocked");
        assertEquals(0, session.getInt("successfulPairs"));
        assertEquals(0, session.getLong("pairingRetryAfterMs"));
        assertInjected(server, "runtime", harness.runtime);
        assertCallsInOrder(harness, "PortalRuntime.elapsedRealtime");
        String source = ownerSource();
        assertTrue(source.contains("portalVersion"));
        assertTrue(source.contains("mediaCapabilities"));
        assertTrue(source.contains("session"));
    }

    @Test
    public void webrtcSeamKeepsFrameInputAdaptersBodiesAndThrowableEnvelope() throws Exception {
        SeamHarness harness = seamHarness("PortalRuntime");
        Object server = newPortalServer(harness);
        Object request = httpRequest(
                "POST", "/api/webrtc/offer", "", Collections.<String, String>emptyMap(), "{}");
        JSONObject envelope = (JSONObject) invoke(
                server,
                "webrtcOfferProbe",
                new Class<?>[] {request.getClass()},
                request);
        assertEquals("/api/video/mp4", envelope.getString("fallback"));
        assertTrue(envelope.has("portalVersion"));
        if (envelope.has("dtlsSrtp")) {
            assertFalse(envelope.getBoolean("dtlsSrtp"));
            assertFalse(envelope.getBoolean("ok"));
        } else {
            assertTrue(envelope.has("hasVideo"));
        }
        assertInjected(server, "runtime", harness.runtime);
        String source = ownerSource();
        assertTrue(source.contains("FrameProvider"));
        assertTrue(source.contains("InputHandler"));
        assertTrue(source.contains("dtlsSrtp"));
    }

    @Test
    public void screenCaptureSeamKeepsPngBitmapDisplayAndOwnershipBoundaries() throws Exception {
        SeamHarness harness = seamHarness("PortalRuntime");
        Object server = newPortalServer(harness);
        int height = (Integer) invoke(
                server, "preferredVideoHeight", new Class<?>[] {int.class}, 720);
        assertTrue(height >= 16);
        assertEquals(0, height % 16);
        assertInjected(server, "runtime", harness.runtime);
        assertCallsInOrder(harness, "PortalRuntime.wallTimeMillis", "PortalRuntime.elapsedRealtime");
        String source = ownerSource();
        assertTrue(source.contains("capturePng"));
        assertTrue(source.contains("captureBitmap"));
        assertTrue(source.contains("realDisplaySize"));
    }

    @Test
    public void codecSeamKeepsEncoderSelectionConfigureQueueDrainEosAndRelease() throws Exception {
        SeamHarness harness = seamHarness("MediaCodecPort");
        Object server = newPortalServer(harness);
        assertInjected(server, "mediaCodecPort", harness.mediaCodecPort);
        Object companion = portalServerCompanion();
        try {
            invoke(
                    companion,
                    "chooseH264Encoder",
                    new Class<?>[] {Class.forName(OWNER + "$MediaCodecPort")},
                    harness.mediaCodecPort);
            fail("empty codec inventory must reject encoder selection");
        } catch (IOException expected) {
            assertEquals("no_bytebuffer_h264_encoder", expected.getMessage());
        }
        assertCallsInOrder(harness, "MediaCodecPort.codecInfos");
        assertEquals(
                Arrays.asList(
                        "addMuxerTrack",
                        "codecInfos",
                        "configureCodec",
                        "copyBitmap",
                        "createCodec",
                        "createMuxer",
                        "createScaledBitmap",
                        "createVideoFormat",
                        "dequeueInputBuffer",
                        "dequeueOutputBuffer",
                        "formatByteBuffer",
                        "getBitmapPixels",
                        "inputBuffer",
                        "newBufferInfo",
                        "outputBuffer",
                        "outputFormat",
                        "queueInputBuffer",
                        "recycleBitmap",
                        "releaseMuxer",
                        "releaseOutputBuffer",
                        "setFormatInteger",
                        "startCodec",
                        "startMuxer",
                        "stopMuxer",
                        "writeMuxerSample"),
                declaredMethodNames(Class.forName(OWNER + "$MediaCodecPort")));
        String source = ownerSource();
        assertTrue(source.contains("createByCodecName"));
        assertTrue(source.contains("mediaCodecPort.createVideoFormat"));
        assertTrue(source.contains("mediaCodecPort.setFormatInteger"));
        assertTrue(source.contains("mediaCodecPort.configureCodec"));
        assertTrue(source.contains("mediaCodecPort.startCodec"));
        assertTrue(source.contains("mediaCodecPort.dequeueInputBuffer"));
        assertTrue(source.contains("mediaCodecPort.inputBuffer"));
        assertTrue(source.contains("mediaCodecPort.queueInputBuffer"));
        assertTrue(source.contains("mediaCodecPort.dequeueOutputBuffer"));
        assertTrue(source.contains("mediaCodecPort.outputFormat"));
        assertTrue(source.contains("mediaCodecPort.outputBuffer"));
        assertTrue(source.contains("mediaCodecPort.releaseOutputBuffer"));
        assertTrue(source.contains("BUFFER_FLAG_END_OF_STREAM"));
        assertTrue(source.contains("release"));
    }

    @Test
    public void muxerSeamKeepsTrackStartSampleStopReleaseReadAndDeleteOrder() throws Exception {
        SeamHarness harness = seamHarness("MediaCodecPort");
        Object server = newPortalServer(harness);
        assertInjected(server, "mediaCodecPort", harness.mediaCodecPort);
        File file = File.createTempFile("portal-muxer-seam-", ".mp4");
        Object state = mp4MuxerState(file, harness.mediaCodecPort);
        try {
            invoke(state, "start", new Class<?>[] {MediaFormat.class}, new MediaFormat());
            assertEquals(file, harness.lastArguments.get("MediaCodecPort.createMuxer")[0]);
        } finally {
            file.delete();
        }
        assertCallsInOrder(
                harness,
                "MediaCodecPort.createMuxer",
                "MediaCodecPort.addMuxerTrack",
                "MediaCodecPort.startMuxer");
        String source = ownerSource();
        assertTrue(source.contains("mediaCodecPort.addMuxerTrack"));
        assertTrue(source.contains("mediaCodecPort.startMuxer"));
        assertTrue(source.contains("mediaCodecPort.writeMuxerSample"));
        assertTrue(source.contains("mediaCodecPort.stopMuxer"));
        assertTrue(source.contains("mediaCodecPort.releaseMuxer"));
        assertTrue(source.contains("delete"));
    }

    @Test
    public void annexbAvccRtpSeamKeepsPacketBytesSequenceTimestampAndMarker() throws Exception {
        SeamHarness harness = seamHarness("MediaCodecPort");
        Object server = newPortalServer(harness);
        assertInjected(server, "mediaCodecPort", harness.mediaCodecPort);
        Object companion = portalServerCompanion();
        ByteArrayOutputStream annexB = new ByteArrayOutputStream();
        byte[] avcc = new byte[] {0, 0, 0, 2, 0x65, 0x01};
        assertTrue((Boolean) invoke(
                companion,
                "appendAvccAsAnnexB",
                new Class<?>[] {ByteArrayOutputStream.class, byte[].class},
                annexB,
                avcc));
        assertTrue(Arrays.equals(
                new byte[] {0, 0, 0, 1, 0x65, 0x01},
                annexB.toByteArray()));
        ByteArrayOutputStream rtp = new ByteArrayOutputStream();
        byte[] largeNal = new byte[1500];
        largeNal[0] = 0x65;
        int next = (Integer) invoke(
                companion,
                "writeRtpNal",
                new Class<?>[] {
                        ByteArrayOutputStream.class, byte[].class, int.class, long.class,
                        int.class, boolean.class, int.class},
                rtp,
                largeNal,
                7,
                0x53584f53L,
                0x53585232,
                true,
                1200);
        assertEquals(9, next);
        assertTrue(rtp.size() > largeNal.length);
        String source = ownerSource();
        assertTrue(source.contains("0x53584f53"));
        assertTrue(source.contains("0x53585232"));
        assertTrue(source.contains("appendAvccAsAnnexB"));
    }

    @Test
    public void bitmapYuvSeamKeepsHardwareCopyScaleEvenBt601AndRecycleOrder() throws Exception {
        SeamHarness harness = seamHarness("MediaCodecPort");
        Object server = newPortalServer(harness);
        assertInjected(server, "mediaCodecPort", harness.mediaCodecPort);
        Bitmap bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888);
        bitmap.setPixels(
                new int[] {0xffff0000, 0xff00ff00, 0xff0000ff, 0xffffffff},
                0,
                2,
                0,
                0,
                2,
                2);
        byte[] yuv = (byte[]) invoke(
                portalServerCompanion(),
                "bitmapToYuv420",
                new Class<?>[] {
                        Bitmap.class, int.class, Class.forName(OWNER + "$MediaCodecPort")},
                bitmap,
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar,
                harness.mediaCodecPort);
        assertEquals(6, yuv.length);
        assertFalse(Arrays.equals(new byte[6], yuv));
        bitmap.recycle();
        assertCallsInOrder(harness, "MediaCodecPort.getBitmapPixels");
        String source = ownerSource();
        assertTrue(source.contains("mediaCodecPort.copyBitmap"));
        assertTrue(source.contains("mediaCodecPort.createScaledBitmap"));
        assertTrue(source.contains("mediaCodecPort.getBitmapPixels"));
        assertTrue(source.contains("mediaCodecPort.recycleBitmap"));
        assertTrue(source.contains("YUV420"));
    }

    @Test
    public void processAssetSeamKeepsGetpropReadLimitsFallbackCloseAndDestroy() throws Exception {
        SeamHarness harness = seamHarness("ProcessAssetPort");
        Object server = newPortalServer(harness);
        harness.assetBytes = "<p>fixture portal</p>".getBytes(StandardCharsets.UTF_8);
        assertEquals("<p>fixture portal</p>", invoke(server, "indexHtml"));
        assertEquals("fixture-prop", invoke(server, "getprop", new Class<?>[] {String.class}, "ro.test"));
        assertInjected(server, "processAssetPort", harness.processAssetPort);
        assertCallsInOrder(
                harness,
                "ProcessAssetPort.openAsset",
                "ResourceCloser.closeStream",
                "ProcessAssetPort.startGetprop",
                "ProcessAssetPort.read",
                "ProcessAssetPort.destroyProcess",
                "ResourceCloser.closeStream");
        assertTrue(harness.processDestroyed);
        File file = File.createTempFile("portal-read-seam-", ".bin");
        try {
            byte[] expected = new byte[] {4, 3, 2, 1};
            Files.write(file.toPath(), expected);
            byte[] actual = (byte[]) invoke(
                    portalServerCompanion(),
                    "readFileLimited",
                    new Class<?>[] {
                            File.class,
                            int.class,
                            Class.forName(OWNER + "$ProcessAssetPort"),
                            Class.forName(OWNER + "$ResourceCloser")},
                    file,
                    32,
                    harness.processAssetPort,
                    harness.resourceCloser);
            assertTrue(Arrays.equals(expected, actual));
        } finally {
            file.delete();
        }
        assertCallsInOrder(
                harness,
                "ProcessAssetPort.fileLength",
                "ProcessAssetPort.openFile",
                "ProcessAssetPort.read",
                "ResourceCloser.closeStream");
        assertEquals(
                Arrays.asList(
                        "cacheDirectory",
                        "createTempFile",
                        "destroyProcess",
                        "fileLength",
                        "openAsset",
                        "openFile",
                        "read",
                        "startGetprop"),
                declaredMethodNames(Class.forName(OWNER + "$ProcessAssetPort")));
        String source = ownerSource();
        assertTrue(source.contains("/system/bin/getprop"));
        assertTrue(source.contains("portal/index.html"));
        assertTrue(source.contains("processAssetPort.cacheDirectory"));
        assertTrue(source.contains("processAssetPort.createTempFile"));
        assertTrue(source.contains("processAssetPort.fileLength"));
        assertTrue(source.contains("processAssetPort.destroyProcess"));
        assertTrue(source.contains("resourceCloser.closeStream(input)"));
    }

    @Test
    public void resourceSeamIsolatesSocketCodecMuxerStreamAndFileCloseFailures() throws Exception {
        SeamHarness harness = seamHarness("ResourceCloser");
        Object server = newPortalServer(harness);
        assertTrue((Boolean) invoke(server, "start"));
        invoke(server, "stop");
        assertInjected(server, "resourceCloser", harness.resourceCloser);
        assertEquals(harness.serverSocket,
                harness.lastArguments.get("ResourceCloser.closeServerSocket")[0]);
        assertCallsInOrder(harness, "ResourceCloser.closeServerSocket");
        Object defaults = harness.defaults.get("ResourceCloser");
        invokeDefaultCloser(
                defaults,
                "closeServerSocket",
                ServerSocket.class,
                new ServerSocket() {
                    @Override public void close() throws IOException {
                        throw new IOException("server-close");
                    }
                });
        invokeDefaultCloser(
                defaults,
                "closeSocket",
                Socket.class,
                new Socket() {
                    @Override public synchronized void close() throws IOException {
                        throw new IOException("socket-close");
                    }
                });
        invokeDefaultCloser(
                defaults,
                "closeStream",
                InputStream.class,
                new InputStream() {
                    @Override public int read() {
                        return -1;
                    }
                    @Override public void close() throws IOException {
                        throw new IOException("stream-close");
                    }
                });
        String source = ownerSource();
        assertTrue(source.contains("close"));
        assertTrue(source.contains("release"));
        assertTrue(source.contains("delete"));
    }

    @Test
    public void privateSeamsAddNoPublicOrInternalAbiAndCallersStayCompanionFree() throws Exception {
        SeamHarness harness = seamHarness("ResourceCloser");
        Object server = newPortalServer(harness);
        assertInjected(server, "resourceCloser", harness.resourceCloser);
        invoke(server, "stop");
        assertCallsInOrder(harness, "ResourceCloser.closeServerSocket");
        for (String seam : Arrays.asList(
                "PortalRuntime", "SocketPort", "ThreadPort",
                "MediaCodecPort", "ProcessAssetPort", "ResourceCloser")) {
            Class<?> type = Class.forName(OWNER + "$" + seam);
            assertTrue(seam, Modifier.isPrivate(type.getModifiers()));
            assertTrue(seam, type.isInterface());
            assertFalse(seam, Modifier.isPublic(type.getModifiers()));
            assertFalse(seam, Modifier.isProtected(type.getModifiers()));
            Class<?> defaults = Class.forName(OWNER + "$Default" + seam);
            assertTrue(seam, Modifier.isPrivate(defaults.getModifiers()));
            assertTrue(seam, type.isAssignableFrom(defaults));
            Field instance = defaults.getField("INSTANCE");
            assertTrue(seam, Modifier.isStatic(instance.getModifiers()));
            assertNotNull(instance.get(null));
        }
        assertEquals(
                Arrays.asList(
                        "isAutoStartEnabled", "onBind", "onDestroy", "onStartCommand",
                        "requestStart", "setAutoStartEnabled", "snapshot"),
                publicDeclaredMethodNames(DevicePortalService.class));
        for (Method method : DevicePortalService.class.getDeclaredMethods()) {
            assertFalse(method.getName(), method.getName().startsWith("access$"));
        }
        assertEquals(
                Collections.emptyList(),
                publicStaticFieldNames(DevicePortalService.PortalSnapshot.class));
        Class<?> sharedState = Class.forName(OWNER + "$SharedState");
        assertTrue(Modifier.isPrivate(sharedState.getModifiers()));
        for (String fieldName : Arrays.asList("lock", "server", "lastSnapshot")) {
            Field field = sharedState.getDeclaredField(fieldName);
            assertTrue(fieldName, Modifier.isPrivate(field.getModifiers()));
        }
        for (String caller : Arrays.asList(
                "PortalBootReceiver.java", "ShellBridge.kt", "ShellActivity.java")) {
            String source = sourceText(caller);
            assertFalse(caller, source.contains("Companion"));
            assertFalse(caller, source.contains("INSTANCE"));
        }
    }

    private static final class SeamHarness {
        final DevicePortalService service =
                Robolectric.buildService(DevicePortalService.class).create().get();
        final List<String> calls = new ArrayList<>();
        final Map<String, Object[]> lastArguments = new HashMap<>();
        final Map<String, Object> defaults = new HashMap<>();
        final ArrayDeque<Integer> nextInts = new ArrayDeque<>();
        final List<String> threadNames = new ArrayList<>();
        final ServerSocket serverSocket;
        final Socket clientSocket = new Socket();
        final ByteArrayOutputStream httpOutput = new ByteArrayOutputStream();
        Object runtime;
        Object socketPort;
        Object threadPort;
        Object mediaCodecPort;
        Object processAssetPort;
        Object resourceCloser;
        Object server;
        Socket acceptSocket;
        IOException acceptFailure;
        boolean stopAfterAccept;
        String wlanIpv4 = "192.0.2.10";
        String httpRequest = "";
        byte[] assetBytes = new byte[0];
        boolean autoStartEnabled;
        boolean processDestroyed;

        SeamHarness() throws IOException {
            serverSocket = new ServerSocket();
        }
    }

    private static SeamHarness seamHarness(String designatedSeam) throws Exception {
        assertPrivateSeam(designatedSeam);
        SeamHarness harness = new SeamHarness();
        for (String seam : Arrays.asList(
                "PortalRuntime", "SocketPort", "ThreadPort",
                "MediaCodecPort", "ProcessAssetPort", "ResourceCloser")) {
            Class<?> type = Class.forName(OWNER + "$" + seam);
            assertTrue(seam, Modifier.isPrivate(type.getModifiers()));
            assertTrue(seam, type.isInterface());
            Class<?> defaults = Class.forName(OWNER + "$Default" + seam);
            Field instance = defaults.getField("INSTANCE");
            Object defaultValue = instance.get(null);
            assertNotNull(seam, defaultValue);
            assertTrue(seam, type.isInstance(defaultValue));
            harness.defaults.put(seam, defaultValue);
            Object proxy = Proxy.newProxyInstance(
                    type.getClassLoader(),
                    new Class<?>[] {type},
                    (owner, method, arguments) ->
                            invokeSeam(harness, seam, owner, method, arguments));
            if ("PortalRuntime".equals(seam)) harness.runtime = proxy;
            if ("SocketPort".equals(seam)) harness.socketPort = proxy;
            if ("ThreadPort".equals(seam)) harness.threadPort = proxy;
            if ("MediaCodecPort".equals(seam)) harness.mediaCodecPort = proxy;
            if ("ProcessAssetPort".equals(seam)) harness.processAssetPort = proxy;
            if ("ResourceCloser".equals(seam)) harness.resourceCloser = proxy;
        }
        return harness;
    }

    private static Object invokeSeam(
            SeamHarness harness,
            String seam,
            Object proxy,
            Method method,
            Object[] arguments) throws Exception {
        String name = method.getName();
        if (method.getDeclaringClass() == Object.class) {
            if ("toString".equals(name)) return seam + "Proxy";
            if ("hashCode".equals(name)) return System.identityHashCode(proxy);
            if ("equals".equals(name)) return proxy == arguments[0];
        }
        String call = seam + "." + name;
        Object[] copied = arguments == null ? new Object[0] : arguments.clone();
        harness.calls.add(call);
        harness.lastArguments.put(call, copied);
        if ("PortalRuntime.wallTimeMillis".equals(call)) return 1111L;
        if ("PortalRuntime.elapsedRealtime".equals(call)) return 222L;
        if ("PortalRuntime.nextBytes".equals(call)) {
            Arrays.fill((byte[]) arguments[0], (byte) 0x2a);
            return null;
        }
        if ("PortalRuntime.nextInt".equals(call)) {
            return harness.nextInts.isEmpty() ? 123457 : harness.nextInts.removeFirst();
        }
        if ("PortalRuntime.wlanIpv4".equals(call)) return harness.wlanIpv4;
        if ("PortalRuntime.isAutoStartEnabled".equals(call)) {
            return harness.autoStartEnabled;
        }
        if ("PortalRuntime.setAutoStartEnabled".equals(call)) {
            harness.autoStartEnabled = (Boolean) arguments[1];
            return null;
        }
        if ("PortalRuntime.sleep".equals(call)
                || "PortalRuntime.startService".equals(call)
                || "PortalRuntime.stopSelf".equals(call)) {
            return null;
        }
        if ("SocketPort.newServerSocket".equals(call)) return harness.serverSocket;
        if ("SocketPort.accept".equals(call)) {
            if (harness.acceptFailure != null) {
                IOException failure = harness.acceptFailure;
                harness.acceptFailure = null;
                throw failure;
            }
            if (harness.stopAfterAccept && harness.server != null) {
                setField(harness.server, "running", false);
            }
            return harness.acceptSocket == null ? harness.clientSocket : harness.acceptSocket;
        }
        if ("SocketPort.input".equals(call)) {
            return new ByteArrayInputStream(
                    harness.httpRequest.getBytes(StandardCharsets.UTF_8));
        }
        if ("SocketPort.output".equals(call)) return harness.httpOutput;
        if ("ThreadPort.start".equals(call)) {
            String threadName = (String) arguments[1];
            harness.threadNames.add(threadName);
            return new Thread((Runnable) arguments[0], threadName);
        }
        if ("MediaCodecPort.codecInfos".equals(call)) {
            return Array.newInstance(method.getReturnType().getComponentType(), 0);
        }
        if ("MediaCodecPort.getBitmapPixels".equals(call)) {
            ((Bitmap) arguments[0]).getPixels(
                    (int[]) arguments[1],
                    (Integer) arguments[2],
                    (Integer) arguments[3],
                    (Integer) arguments[4],
                    (Integer) arguments[5],
                    (Integer) arguments[6],
                    (Integer) arguments[7]);
            return null;
        }
        if ("ProcessAssetPort.startGetprop".equals(call)) {
            return fakeProcess(harness, "fixture-prop\n");
        }
        if ("ProcessAssetPort.destroyProcess".equals(call)) {
            ((Process) arguments[0]).destroy();
            return null;
        }
        if ("ProcessAssetPort.openAsset".equals(call)) {
            return new ByteArrayInputStream(harness.assetBytes);
        }
        if ("ProcessAssetPort.cacheDirectory".equals(call)) {
            return harness.service.getCacheDir();
        }
        if ("ProcessAssetPort.createTempFile".equals(call)) {
            return File.createTempFile(
                    (String) arguments[0],
                    (String) arguments[1],
                    (File) arguments[2]);
        }
        if ("ProcessAssetPort.fileLength".equals(call)) {
            return ((File) arguments[0]).length();
        }
        if ("ProcessAssetPort.openFile".equals(call)) {
            return new FileInputStream((File) arguments[0]);
        }
        if ("ProcessAssetPort.read".equals(call)) {
            return ((InputStream) arguments[0]).read(
                    (byte[]) arguments[1],
                    (Integer) arguments[2],
                    (Integer) arguments[3]);
        }
        if ("ResourceCloser.closeStream".equals(call)) {
            if (arguments[0] != null) ((InputStream) arguments[0]).close();
            return null;
        }
        return primitiveDefault(method.getReturnType());
    }

    private static Process fakeProcess(SeamHarness harness, String output) {
        byte[] bytes = output.getBytes(StandardCharsets.UTF_8);
        return new Process() {
            @Override public OutputStream getOutputStream() {
                return new ByteArrayOutputStream();
            }
            @Override public InputStream getInputStream() {
                return new ByteArrayInputStream(bytes);
            }
            @Override public InputStream getErrorStream() {
                return new ByteArrayInputStream(new byte[0]);
            }
            @Override public int waitFor() {
                return 0;
            }
            @Override public int exitValue() {
                return 0;
            }
            @Override public void destroy() {
                harness.processDestroyed = true;
            }
        };
    }

    private static Object primitiveDefault(Class<?> type) {
        if (!type.isPrimitive()) return null;
        if (type == boolean.class) return false;
        if (type == byte.class) return (byte) 0;
        if (type == short.class) return (short) 0;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (type == float.class) return 0F;
        if (type == double.class) return 0D;
        if (type == char.class) return '\0';
        return null;
    }

    private static Object newPortalServer(SeamHarness harness) throws Exception {
        Class<?> type = Class.forName(OWNER + "$PortalServer");
        Constructor<?> constructor = type.getDeclaredConstructors()[0];
        constructor.setAccessible(true);
        Object server = constructor.newInstance(
                harness.service,
                "192.0.2.10",
                37601,
                "test-token",
                "123456",
                "fixture",
                harness.runtime,
                harness.socketPort,
                harness.threadPort,
                harness.mediaCodecPort,
                harness.processAssetPort,
                harness.resourceCloser);
        harness.server = server;
        return server;
    }

    private static Object portalServerCompanion() throws Exception {
        Class<?> type = Class.forName(OWNER + "$PortalServer");
        Field field = type.getDeclaredField("Companion");
        field.setAccessible(true);
        return field.get(null);
    }

    private static Object portalCompanion() throws Exception {
        Field field = DevicePortalService.class.getDeclaredField("Companion");
        field.setAccessible(true);
        return field.get(null);
    }

    private static Object mp4MuxerState(File file, Object mediaCodecPort) throws Exception {
        Class<?> type = Class.forName(OWNER + "$Mp4MuxerState");
        Constructor<?> constructor = type.getDeclaredConstructor(
                File.class, Class.forName(OWNER + "$MediaCodecPort"));
        constructor.setAccessible(true);
        return constructor.newInstance(file, mediaCodecPort);
    }

    private static void invokeDefaultCloser(
            Object closer, String name, Class<?> parameter, Object value) throws Exception {
        invoke(closer, name, new Class<?>[] {parameter}, value);
    }

    private static Object httpRequest(
            String method,
            String path,
            String query,
            Map<String, String> headers,
            String body) throws Exception {
        Class<?> type = Class.forName(OWNER + "$HttpRequest");
        Constructor<?> constructor = type.getDeclaredConstructor(
                String.class, String.class, String.class, Map.class, String.class);
        constructor.setAccessible(true);
        return constructor.newInstance(method, path, query, headers, body);
    }

    private static Object invoke(Object owner, String name) throws Exception {
        return invoke(owner, name, new Class<?>[0]);
    }

    private static Object invoke(
            Object owner,
            String name,
            Class<?>[] parameterTypes,
            Object... arguments) throws Exception {
        Method method = owner.getClass().getDeclaredMethod(name, parameterTypes);
        method.setAccessible(true);
        try {
            return method.invoke(owner, arguments);
        } catch (InvocationTargetException wrapped) {
            Throwable cause = wrapped.getCause();
            if (cause instanceof Exception) throw (Exception) cause;
            if (cause instanceof Error) throw (Error) cause;
            throw wrapped;
        }
    }

    private static void setField(Object owner, String name, Object value) throws Exception {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(owner, value);
    }

    private static Object declaredFieldValue(Object owner, String name) throws Exception {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

    private static void assertInjected(Object owner, String fieldName, Object expected)
            throws Exception {
        Field field = owner.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        assertSame(fieldName, expected, field.get(owner));
    }

    private static void assertCallsInOrder(SeamHarness harness, String... expected) {
        int at = -1;
        for (String call : expected) {
            int next = harness.calls.subList(at + 1, harness.calls.size()).indexOf(call);
            assertTrue(call + " in " + harness.calls, next >= 0);
            at += next + 1;
        }
    }

    private static void assertPrivateSeam(String simpleName) {
        try {
            Class<?> seam = Class.forName(OWNER + "$" + simpleName);
            assertTrue(simpleName, Modifier.isPrivate(seam.getModifiers()));
        } catch (ClassNotFoundException missing) {
            throw new AssertionError("missing private seam " + OWNER + "$" + simpleName, missing);
        }
    }

    private static boolean classExists(String name) {
        try {
            Class.forName(name);
            return true;
        } catch (ClassNotFoundException missing) {
            return false;
        }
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

    private static List<String> publicStaticFieldNames(Class<?> type) {
        List<String> names = new ArrayList<>();
        for (Field field : type.getDeclaredFields()) {
            int modifiers = field.getModifiers();
            if (Modifier.isPublic(modifiers) && Modifier.isStatic(modifiers)) {
                names.add(field.getName());
            }
        }
        Collections.sort(names);
        return names;
    }

    private static List<String> publicDeclaredMethodNames(Class<?> type) {
        List<String> names = new ArrayList<>();
        for (Method method : type.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers())) {
                names.add(method.getName());
            }
        }
        Collections.sort(names);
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

    private static List<String> declaredMethodNames(Class<?> type) {
        List<String> names = new ArrayList<>();
        for (Method method : type.getDeclaredMethods()) {
            names.add(method.getName());
        }
        Collections.sort(names);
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
        assertNull("Java owner must be deleted", optionalSourceText("DevicePortalService.java"));
        String kotlin = sourceText("DevicePortalService.kt");
        assertTrue(kotlin.contains("class DevicePortalService"));
        for (String route : routePaths()) {
            assertTrue(route, kotlin.contains(route));
        }
        assertFalse(kotlin.contains("\"/api/input\""));
        assertFalse(kotlin.contains("DevicePortalService.java.oracle"));
        return kotlin;
    }

    private static int countOccurrences(String text, String token) {
        int count = 0;
        int from = 0;
        while (true) {
            int found = text.indexOf(token, from);
            if (found < 0) return count;
            count++;
            from = found + token.length();
        }
    }

    private static String sourceText(String name) {
        return repoText("apps/SmartisaxShell/src/com/smartisax/browser/" + name);
    }

    private static String optionalSourceText(String name) {
        File candidate = repoFile(
                "apps/SmartisaxShell/src/com/smartisax/browser/" + name);
        return candidate == null ? null : readRepoFile(candidate);
    }

    private static String repoText(String relative) {
        File candidate = repoFile(relative);
        if (candidate == null) {
            throw new AssertionError("cannot locate repository file " + relative);
        }
        return readRepoFile(candidate);
    }

    private static File repoFile(String relative) {
        Path root = nearestRepositoryRoot().toPath();
        final Path supplied;
        try {
            supplied = Paths.get(relative);
        } catch (Exception error) {
            throw new AssertionError("invalid repository path " + relative, error);
        }
        if (supplied.isAbsolute()) {
            throw new AssertionError("absolute repository path is forbidden: " + relative);
        }
        for (Path segment : supplied) {
            if ("..".equals(segment.toString())) {
                throw new AssertionError("parent repository path is forbidden: " + relative);
            }
        }
        Path candidate = root.resolve(supplied).normalize();
        if (!candidate.startsWith(root)) {
            throw new AssertionError("repository path escapes root: " + relative);
        }
        if (!Files.exists(candidate, LinkOption.NOFOLLOW_LINKS)) {
            return null;
        }
        try {
            Path real = candidate.toRealPath();
            if (!real.startsWith(root)) {
                throw new AssertionError("repository path escapes root: " + relative);
            }
            return Files.isRegularFile(real, LinkOption.NOFOLLOW_LINKS)
                    ? real.toFile()
                    : null;
        } catch (AssertionError error) {
            throw error;
        } catch (Exception error) {
            throw new AssertionError("cannot validate repository path " + relative, error);
        }
    }

    private static File nearestRepositoryRoot() {
        final Path start;
        try {
            start = Paths.get(System.getProperty("user.dir")).toRealPath();
        } catch (Exception error) {
            throw new AssertionError(
                    "cannot locate repository root from " + System.getProperty("user.dir"),
                    error);
        }
        for (Path candidate = start; candidate != null; candidate = candidate.getParent()) {
            if (isValidatedRepositoryRoot(candidate)) {
                return candidate.toFile();
            }
        }
        throw new AssertionError(
                "cannot locate repository root from " + System.getProperty("user.dir"));
    }

    private static boolean isValidatedRepositoryRoot(Path candidate) {
        Path settings = candidate.resolve("settings.gradle.kts");
        if (!Files.isRegularFile(settings, LinkOption.NOFOLLOW_LINKS)) {
            return false;
        }
        Path marker = candidate.resolve(".git");
        if (Files.isDirectory(marker, LinkOption.NOFOLLOW_LINKS)) {
            return isCommonGitDirectory(marker);
        }
        return Files.isRegularFile(marker, LinkOption.NOFOLLOW_LINKS)
                && isLinkedWorktreeMarker(marker);
    }

    private static boolean isCommonGitDirectory(Path directory) {
        return Files.isRegularFile(
                        directory.resolve("HEAD"), LinkOption.NOFOLLOW_LINKS)
                && Files.isDirectory(
                        directory.resolve("objects"), LinkOption.NOFOLLOW_LINKS)
                && Files.isDirectory(
                        directory.resolve("refs"), LinkOption.NOFOLLOW_LINKS);
    }

    private static boolean isLinkedWorktreeMarker(Path marker) {
        try {
            List<String> markerLines = Files.readAllLines(marker, StandardCharsets.UTF_8);
            if (markerLines.size() != 1 || !markerLines.get(0).startsWith("gitdir: ")) {
                return false;
            }
            String gitDirectoryText = markerLines.get(0).substring("gitdir: ".length());
            if (gitDirectoryText.isEmpty()) {
                return false;
            }
            Path gitDirectory = resolveMetadataPath(marker.getParent(), gitDirectoryText);
            if (!Files.isDirectory(gitDirectory, LinkOption.NOFOLLOW_LINKS)
                    || !Files.isRegularFile(
                            gitDirectory.resolve("HEAD"), LinkOption.NOFOLLOW_LINKS)) {
                return false;
            }

            Path commonMarker = gitDirectory.resolve("commondir");
            Path backPointerMarker = gitDirectory.resolve("gitdir");
            if (!Files.isRegularFile(commonMarker, LinkOption.NOFOLLOW_LINKS)
                    || !Files.isRegularFile(
                            backPointerMarker, LinkOption.NOFOLLOW_LINKS)) {
                return false;
            }
            String commonText = readSingleMetadataLine(commonMarker);
            String backPointerText = readSingleMetadataLine(backPointerMarker);
            if (commonText == null || backPointerText == null) {
                return false;
            }
            Path commonDirectory = resolveMetadataPath(gitDirectory, commonText);
            Path backPointer = resolveMetadataPath(gitDirectory, backPointerText);
            Path worktrees = gitDirectory.getParent();
            return isCommonGitDirectory(commonDirectory)
                    && worktrees != null
                    && "worktrees".equals(worktrees.getFileName().toString())
                    && commonDirectory.equals(worktrees.getParent())
                    && marker.toRealPath(LinkOption.NOFOLLOW_LINKS).equals(backPointer);
        } catch (Exception error) {
            return false;
        }
    }

    private static String readSingleMetadataLine(Path marker) throws IOException {
        List<String> lines = Files.readAllLines(marker, StandardCharsets.UTF_8);
        if (lines.size() != 1 || lines.get(0).isEmpty()) {
            return null;
        }
        return lines.get(0);
    }

    private static Path resolveMetadataPath(Path base, String value) throws IOException {
        Path supplied = Paths.get(value);
        Path resolved = supplied.isAbsolute() ? supplied : base.resolve(supplied);
        return resolved.normalize().toRealPath(LinkOption.NOFOLLOW_LINKS);
    }

    private static String readRepoFile(File candidate) {
        try {
            return new String(
                    Files.readAllBytes(candidate.toPath()), StandardCharsets.UTF_8);
        } catch (Exception error) {
            throw new AssertionError("cannot read " + candidate, error);
        }
    }

    private static void assertRepositoryBoundaryValidation() throws Exception {
        Path sandbox = Files.createTempDirectory("device-portal-repository-boundary-");
        Path ordinary = sandbox.resolve("ordinary");
        Path linked = sandbox.resolve("linked");
        List<String> violations = new ArrayList<>();
        try {
            Files.createDirectories(ordinary);
            runGit(ordinary, "init");
            runGit(ordinary, "config", "user.name", "Device Portal Fixture");
            runGit(ordinary, "config", "user.email", "fixture@example.invalid");
            Files.write(
                    ordinary.resolve("settings.gradle.kts"),
                    Collections.singletonList("rootProject.name = \"fixture\""),
                    StandardCharsets.UTF_8);
            Files.createDirectories(ordinary.resolve("nested"));
            Files.write(
                    ordinary.resolve("inside.txt"),
                    Collections.singletonList("inside"),
                    StandardCharsets.UTF_8);
            runGit(ordinary, "add", "settings.gradle.kts", "inside.txt");
            runGit(ordinary, "commit", "-m", "fixture");

            checkRepositoryRootFrom(
                    ordinary.resolve("nested"), ordinary, "ordinary clone", violations);
            assertNull(repoFileFrom(ordinary, "missing.txt"));

            runGit(ordinary, "worktree", "add", "--detach", linked.toString(), "HEAD");
            Files.createDirectories(linked.resolve("nested"));
            checkRepositoryRootFrom(
                    linked.resolve("nested"), linked, "linked worktree", violations);

            Path invalidEmptyMarker = sandbox.resolve("invalid-empty-marker");
            Files.createDirectories(invalidEmptyMarker);
            Files.write(invalidEmptyMarker.resolve(".git"), new byte[0]);
            Files.write(
                    invalidEmptyMarker.resolve("settings.gradle.kts"),
                    Collections.singletonList("rootProject.name = \"invalid\""),
                    StandardCharsets.UTF_8);
            checkRejectsRepositoryRoot(
                    invalidEmptyMarker, "empty .git marker", violations);

            Path invalidEmptyDirectory = sandbox.resolve("invalid-empty-directory");
            Files.createDirectories(invalidEmptyDirectory.resolve(".git"));
            Files.write(
                    invalidEmptyDirectory.resolve("settings.gradle.kts"),
                    Collections.singletonList("rootProject.name = \"invalid\""),
                    StandardCharsets.UTF_8);
            checkRejectsRepositoryRoot(
                    invalidEmptyDirectory, "empty .git directory", violations);

            Path symlinkedMarker = sandbox.resolve("symlinked-marker");
            Files.createDirectories(symlinkedMarker);
            Files.createSymbolicLink(
                    symlinkedMarker.resolve(".git"), ordinary.resolve(".git"));
            Files.write(
                    symlinkedMarker.resolve("settings.gradle.kts"),
                    Collections.singletonList("rootProject.name = \"invalid\""),
                    StandardCharsets.UTF_8);
            checkRejectsRepositoryRoot(
                    symlinkedMarker, "symlinked .git marker", violations);

            Path symlinkedSettings = sandbox.resolve("symlinked-settings");
            Files.createDirectories(symlinkedSettings);
            runGit(symlinkedSettings, "init");
            Files.createSymbolicLink(
                    symlinkedSettings.resolve("settings.gradle.kts"),
                    ordinary.resolve("settings.gradle.kts"));
            checkRejectsRepositoryRoot(
                    symlinkedSettings, "symlinked settings marker", violations);

            Path outside = sandbox.resolve("outside.txt");
            Files.write(outside, Collections.singletonList("outside"), StandardCharsets.UTF_8);
            Files.createSymbolicLink(ordinary.resolve("escape.txt"), outside);
            checkRejectsRepoFile(
                    ordinary, "escape.txt", "source symlink escape", violations);
            checkRejectsRepoFile(
                    ordinary, "../outside.txt", "parent path escape", violations);
            checkRejectsRepoFile(
                    ordinary,
                    outside.toAbsolutePath().toString(),
                    "absolute path escape",
                    violations);
            assertTrue("repository boundary violations: " + violations, violations.isEmpty());
        } finally {
            if (Files.exists(linked)) {
                runGit(ordinary, "worktree", "remove", "--force", linked.toString());
            }
            try (Stream<Path> paths = Files.walk(sandbox)) {
                for (Path path : (Iterable<Path>) paths.sorted(Comparator.reverseOrder())::iterator) {
                    Files.deleteIfExists(path);
                }
            }
        }
    }

    private static void checkRepositoryRootFrom(
            Path start, Path expected, String label, List<String> violations)
            throws Exception {
        String previous = System.getProperty("user.dir");
        try {
            System.setProperty("user.dir", start.toString());
            File actual = nearestRepositoryRoot();
            if (!expected.toRealPath().toFile().equals(actual)) {
                violations.add(label + " root is not canonical: " + actual);
            }
        } catch (AssertionError rejected) {
            violations.add(label + " was rejected: " + rejected.getMessage());
        } finally {
            System.setProperty("user.dir", previous);
        }
    }

    private static void checkRejectsRepositoryRoot(
            Path start, String label, List<String> violations) {
        String previous = System.getProperty("user.dir");
        try {
            System.setProperty("user.dir", start.toString());
            try {
                nearestRepositoryRoot();
            } catch (AssertionError expected) {
                return;
            }
            violations.add(label + " was accepted");
        } finally {
            System.setProperty("user.dir", previous);
        }
    }

    private static File repoFileFrom(Path root, String relative) {
        String previous = System.getProperty("user.dir");
        try {
            System.setProperty("user.dir", root.toString());
            return repoFile(relative);
        } finally {
            System.setProperty("user.dir", previous);
        }
    }

    private static void checkRejectsRepoFile(
            Path root, String relative, String label, List<String> violations) {
        try {
            repoFileFrom(root, relative);
        } catch (AssertionError expected) {
            return;
        }
        violations.add(label + " was accepted");
    }

    private static void runGit(Path directory, String... arguments) throws Exception {
        List<String> command = new ArrayList<>();
        command.add("git");
        command.addAll(Arrays.asList(arguments));
        Process process = new ProcessBuilder(command)
                .directory(directory.toFile())
                .redirectErrorStream(true)
                .start();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int count;
        while ((count = process.getInputStream().read(buffer)) != -1) {
            output.write(buffer, 0, count);
        }
        int status = process.waitFor();
        assertEquals(
                "git command failed: " + command + "\n"
                        + new String(output.toByteArray(), StandardCharsets.UTF_8),
                0,
                status);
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
