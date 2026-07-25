package com.smartisax.browser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Point;
import androidx.test.core.app.ApplicationProvider;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.webrtc.CapturerObserver;
import org.webrtc.IceCandidate;
import org.webrtc.JavaI420Buffer;
import org.webrtc.PeerConnection;
import org.webrtc.SessionDescription;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30)
public final class SmartisaxWebRtcRuntimeCompatibilityTest {
    private static final Context CONTEXT = ApplicationProvider.getApplicationContext();
    private static final String OWNER = "com.smartisax.browser.SmartisaxWebRtcRuntime";

    private enum PortalCallerStage {
        LEGACY_JAVA,
        KOTLIN_OWNER
    }

    private static final List<String> PORTAL_RUNTIME_CALLS = Arrays.asList(
            "statusJson:()Lorg/json/JSONObject;",
            "configJson:()Lorg/json/JSONObject;",
            "configJson:()Lorg/json/JSONObject;",
            "answer:(Landroid/content/Context;"
                    + "Lcom/smartisax/browser/SmartisaxWebRtcRuntime$FrameProvider;"
                    + "Lcom/smartisax/browser/SmartisaxWebRtcRuntime$InputHandler;"
                    + "Lorg/json/JSONObject;)Lorg/json/JSONObject;",
            "statusJson:()Lorg/json/JSONObject;",
            "configJson:()Lorg/json/JSONObject;",
            "updateConfig:(Lorg/json/JSONObject;)Lorg/json/JSONObject;",
            "captureProbeJson:(Landroid/content/Context;"
                    + "Landroid/graphics/Point;)Lorg/json/JSONObject;",
            "closeSessions:(Lorg/json/JSONObject;)Lorg/json/JSONObject;");

    private static final List<String> PORTAL_RUNTIME_SOURCE_REFERENCES = Arrays.asList(
            "statusJson",
            "configJson",
            "configJson",
            "answer",
            "FrameProvider",
            "InputHandler",
            "statusJson",
            "configJson",
            "updateConfig",
            "captureProbeJson",
            "closeSessions");

    @Before
    public void resetRuntimeState() throws Exception {
        SmartisaxWebRtcRuntime.closeSessions(null);
        Object defaults = invokeNestedFlexible("RuntimeConfig", "defaults", new Class<?>[] {});
        setStaticField("currentConfig", defaults);
        setStaticField("initialized", false);
    }

    @Test
    public void outerAndNestedJavaAbiStayCompatible() throws Exception {
        Class<?> owner = SmartisaxWebRtcRuntime.class;
        assertTrue(Modifier.isFinal(owner.getModifiers()));
        assertFalse(Modifier.isInterface(owner.getModifiers()));
        Constructor<?> constructor = owner.getDeclaredConstructor();
        assertTrue(Modifier.isPrivate(constructor.getModifiers()));
        assertStaticAbi("statusJson", JSONObject.class, new Class<?>[] {}, JSONException.class);
        assertStaticAbi("requestInputFrameBoost", void.class, new Class<?>[] {String.class});
        assertStaticAbi("requestUrgentInputFrameBoost", void.class, new Class<?>[] {String.class});
        assertStaticAbi(
                "requestInputFrameBoostBurst",
                void.class,
                new Class<?>[] {String.class, int.class});
        assertStaticAbi("configJson", JSONObject.class, new Class<?>[] {}, JSONException.class);
        assertStaticAbi(
                "captureProbeJson",
                JSONObject.class,
                new Class<?>[] {Context.class, Point.class},
                JSONException.class);
        assertStaticAbi(
                "updateConfig",
                JSONObject.class,
                new Class<?>[] {JSONObject.class},
                JSONException.class);
        assertStaticAbi(
                "closeSessions",
                JSONObject.class,
                new Class<?>[] {JSONObject.class},
                JSONException.class);
        assertStaticAbi(
                "answer",
                JSONObject.class,
                new Class<?>[] {
                    Context.class,
                    SmartisaxWebRtcRuntime.FrameProvider.class,
                    SmartisaxWebRtcRuntime.InputHandler.class,
                    JSONObject.class
                },
                JSONException.class,
                IOException.class);
        assertEquals(
                9,
                Arrays.stream(owner.getDeclaredMethods())
                        .filter(method -> !Modifier.isPrivate(method.getModifiers()))
                        .filter(method -> !method.isSynthetic())
                        .count());
        List<String> synthetic = new ArrayList<>();
        for (Method method : owner.getDeclaredMethods()) {
            if (!method.isSynthetic()) continue;
            if (Modifier.isPublic(owner.getModifiers())) {
                assertTrue(Modifier.isPublic(method.getModifiers()));
                assertTrue(Modifier.isStatic(method.getModifiers()));
                assertTrue(Modifier.isFinal(method.getModifiers()));
                synthetic.add(method.getName());
            }
        }
        Collections.sort(synthetic);
        assertTrue(
                synthetic.isEmpty()
                        || synthetic.equals(Arrays.asList(
                                "access$getCurrentConfig$cp",
                                "access$getEglBase$cp",
                                "access$getFactory$cp",
                                "access$getInitialized$cp",
                                "access$getLOCK$cp",
                                "access$getSESSIONS$cp",
                                "access$setCurrentConfig$cp",
                                "access$setEglBase$cp",
                                "access$setFactory$cp",
                                "access$setInitialized$cp")));
        assertInterfaceMethod(
                SmartisaxWebRtcRuntime.FrameProvider.class,
                "capture",
                Bitmap.class,
                new Class<?>[] {},
                IOException.class);
        assertInterfaceMethod(
                SmartisaxWebRtcRuntime.FrameProvider.class,
                "displaySize",
                Point.class,
                new Class<?>[] {});
        assertInterfaceMethod(
                SmartisaxWebRtcRuntime.InputHandler.class,
                "handle",
                JSONObject.class,
                new Class<?>[] {JSONObject.class},
                IOException.class,
                JSONException.class);
    }

    @Test
    public void callerSitesStayOuterInvokestatic() throws Exception {
        String portal = javap("com.smartisax.browser.DevicePortalService$PortalServer");
        boolean kotlinTouch = classExists(
                "com.smartisax.browser.SmartisaxTouchMarker$MarkerView$armDrawSyncedBoost$1");
        String touch = kotlinTouch
                ? javap("com.smartisax.browser.SmartisaxTouchMarker$MarkerView$armDrawSyncedBoost$1")
                : javap("com.smartisax.browser.SmartisaxTouchMarker$MarkerView$1")
                        + javap("com.smartisax.browser.SmartisaxTouchMarker$MarkerView$2")
                        + javap("com.smartisax.browser.SmartisaxTouchMarker$MarkerView$3")
                        + javap("com.smartisax.browser.SmartisaxTouchMarker$MarkerView$3$1")
                        + javap("com.smartisax.browser.SmartisaxTouchMarker$MarkerView$4");
        String input = javap("com.smartisax.browser.SmartisaxInputController$Companion");
        PortalCallerStage portalStage =
                classExists("com.smartisax.browser.DevicePortalService$Companion")
                        ? PortalCallerStage.KOTLIN_OWNER
                        : PortalCallerStage.LEGACY_JAVA;
        assertPortalRuntimeCallerAbi(portal, devicePortalSource(), portalStage);
        assertPortalRuntimeCallerOracleRejectsInvalidShapes();

        int legacyTouch = countLines(touch, "invokestatic", "SmartisaxWebRtcRuntime.");
        int kotlinTouchCalls = countLines(
                touch,
                "invokevirtual",
                "SmartisaxWebRtcRuntime$Companion.");
        assertTrue(
                "touch linkage must be exact legacy Java-owner or reviewed Kotlin-owner form",
                (legacyTouch == 2 && kotlinTouchCalls == 0)
                        || (legacyTouch == 0 && kotlinTouchCalls == 2));
        assertEquals(kotlinTouchCalls, countLines(
                touch,
                "getstatic",
                "SmartisaxWebRtcRuntime.Companion"));
        int legacyInput = countLines(input, "invokestatic", "SmartisaxWebRtcRuntime.");
        int kotlinInput = countLines(
                input,
                "invokevirtual",
                "SmartisaxWebRtcRuntime$Companion.requestInputFrameBoost");
        assertTrue(
                "input linkage must be exact legacy Java-owner or reviewed Kotlin-owner form",
                (legacyInput == 2 && kotlinInput == 0)
                        || (legacyInput == 0 && kotlinInput == 2));
        assertEquals(kotlinInput, countLines(input, "getstatic", "SmartisaxWebRtcRuntime.Companion"));
        assertEquals(kotlinTouch, touch.contains("SmartisaxWebRtcRuntime$Companion"));
        assertFalse(portal.contains("SmartisaxWebRtcRuntimeKt"));
        assertFalse(touch.contains("SmartisaxWebRtcRuntimeKt"));
        assertFalse(input.contains("SmartisaxWebRtcRuntimeKt"));
        assertFalse(portal.contains("SmartisaxWebRtcRuntime.INSTANCE"));
        assertFalse(touch.contains("SmartisaxWebRtcRuntime.INSTANCE"));
        assertFalse(input.contains("SmartisaxWebRtcRuntime.INSTANCE"));
    }

    @Test
    public void statusJsonOrderAndDefaultsStayExact() throws Exception {
        JSONObject json = SmartisaxWebRtcRuntime.statusJson();
        assertEquals(
                Arrays.asList(
                        "available", "backend", "artifactVersion", "nativeLibrary", "mode",
                        "dtlsSrtp", "codecPolicy", "codecPreference", "codecFallback", "input",
                        "inputChannel", "inputMoveChannel", "inputMoveStream", "touchPhotonMarker",
                        "ackJitterRepair", "chromePresentationGapRepair", "displayWakeGuard",
                        "presentationProbe", "refreshRateProfiles", "transportPacing",
                        "encoderTransportBurstRepair", "mediaCallbackTailRepair", "httpInput",
                        "framePumpDefaults", "runtimeTuning", "targetMinimum", "targetDefault",
                        "runtimeConfig", "runtimeConfigLimits", "initialized", "activeSessions",
                        "sessions"),
                keys(json));
        assertTrue(json.getBoolean("available"));
        assertEquals("125.6422.07", json.getString("artifactVersion"));
        assertEquals("H264,AV1,VP9,H265", json.getString("codecPreference"));
        assertEquals("H264", json.getString("codecFallback"));
        assertFalse(json.getBoolean("httpInput"));
        assertFalse(json.getBoolean("initialized"));
        assertEquals(0, json.getInt("activeSessions"));
    }

    @Test
    public void configJsonEnvelopeOrderAndDefaultsStayExact() throws Exception {
        JSONObject json = SmartisaxWebRtcRuntime.configJson();
        assertEquals(
                Arrays.asList(
                        "ok", "mode", "config", "limits", "activeSessions", "appliesTo",
                        "volatile"),
                keys(json));
        assertTrue(json.getBoolean("ok"));
        assertEquals("native-libwebrtc-config", json.getString("mode"));
        assertEquals("new-webrtc-sessions", json.getString("appliesTo"));
        assertTrue(json.getBoolean("volatile"));
        JSONObject config = json.getJSONObject("config");
        assertEquals(1080, config.getInt("frameWidthPortrait"));
        assertEquals(60, config.getInt("fps"));
        assertEquals("projection-auto", config.getString("captureBackend"));
    }

    @Test
    public void updateConfigEnvelopeAliasesAndChangedFlagStayExact() throws Exception {
        JSONObject unchanged = SmartisaxWebRtcRuntime.updateConfig(null);
        assertEquals(
                Arrays.asList(
                        "ok", "mode", "before", "config", "limits", "changed",
                        "activeSessions", "appliesTo", "volatile"),
                keys(unchanged));
        assertFalse(unchanged.getBoolean("changed"));
        JSONObject aliases = new JSONObject()
                .put("config", new JSONObject()
                        .put("width", 720)
                        .put("widthLandscape", 800)
                        .put("frameFps", 30)
                        .put("refreshHz", 90)
                        .put("transportFps", 30)
                        .put("bitrate", 3000000)
                        .put("minVideoBitrateBps", 1000000)
                        .put("maxVideoBitrateBps", 4000000)
                        .put("backend", "bitmap-i420"));
        JSONObject changed = SmartisaxWebRtcRuntime.updateConfig(aliases);
        assertTrue(changed.getBoolean("changed"));
        JSONObject config = changed.getJSONObject("config");
        assertEquals(720, config.getInt("frameWidthPortrait"));
        assertEquals(800, config.getInt("frameWidthLandscape"));
        assertEquals(30, config.getInt("fps"));
        assertEquals(90, config.getInt("inputRefreshHz"));
        assertEquals("bitmap-i420", config.getString("captureBackend"));
    }

    @Test
    public void updateConfigClampsWidthsFpsBitratesAndBackend() throws Exception {
        JSONObject json = SmartisaxWebRtcRuntime.updateConfig(new JSONObject()
                .put("widthPortrait", 239)
                .put("widthLandscape", 1081)
                .put("fps", 999)
                .put("presentationFps", 999)
                .put("inputRefreshHz", -1)
                .put("minBitrateBps", 1)
                .put("targetBitrateBps", 99999999)
                .put("maxBitrateBps", 2)
                .put("captureBackend", "not-real"));
        JSONObject config = json.getJSONObject("config");
        assertEquals(240, config.getInt("frameWidthPortrait"));
        assertEquals(1080, config.getInt("frameWidthLandscape"));
        assertEquals(90, config.getInt("fps"));
        assertEquals(60, config.getInt("presentationFps"));
        assertEquals(1, config.getInt("inputRefreshHz"));
        assertEquals(250000, config.getInt("minBitrateBps"));
        assertEquals(8000000, config.getInt("targetBitrateBps"));
        assertEquals(8000000, config.getInt("maxBitrateBps"));
        assertEquals("projection-auto", config.getString("captureBackend"));
    }

    @Test
    public void closeSessionsAllMissingAndEmptySemanticsStayExact() throws Exception {
        for (JSONObject body : new JSONObject[] {
                null,
                new JSONObject(),
                new JSONObject().put("sessionId", ""),
                new JSONObject().put("sessionId", "all"),
                new JSONObject().put("sessionId", "missing")
        }) {
            JSONObject json = SmartisaxWebRtcRuntime.closeSessions(body);
            assertEquals(
                    Arrays.asList(
                            "ok", "mode", "requestedSessionId", "before", "closed",
                            "activeSessions", "sessions"),
                    keys(json));
            assertEquals(0, json.getInt("before"));
            assertEquals(0, json.getInt("closed"));
            assertEquals(0, json.getJSONArray("sessions").length());
        }
    }

    @Test
    public void missingOfferReturnsExactJsonWithoutInitialization() throws Exception {
        for (JSONObject body : new JSONObject[] {
                new JSONObject(),
                new JSONObject().put("type", "offer"),
                new JSONObject().put("type", "answer").put("sdp", "v=0")
        }) {
            JSONObject json = SmartisaxWebRtcRuntime.answer(null, null, null, body);
            assertEquals(Arrays.asList("ok", "mode", "error"), keys(json));
            assertFalse(json.getBoolean("ok"));
            assertEquals("native-libwebrtc-answer", json.getString("mode"));
            assertEquals("missing_offer_sdp", json.getString("error"));
            assertFalse((Boolean) getStaticField("initialized"));
        }
    }

    @Test
    public void runtimeConfigDefaultsLimitsAndJsonOrderStayExact() throws Exception {
        Object config = invokeNestedFlexible("RuntimeConfig", "defaults", new Class<?>[] {});
        JSONObject json = (JSONObject) invokeInstance(config, "toJson", new Class<?>[] {});
        assertEquals(
                Arrays.asList(
                        "frameWidthPortrait", "frameWidthLandscape", "widthPortrait",
                        "widthLandscape", "fps", "requestedFps", "presentationFps",
                        "transportFps", "inputRefreshHz", "minBitrateBps",
                        "targetBitrateBps", "maxBitrateBps", "minVideoBitrateBps",
                        "targetVideoBitrateBps", "maxVideoBitrateBps", "bitratePolicy",
                        "captureBackend", "transportPacing", "encoderTransportBurstRepair",
                        "encoderTransportBurstClamped", "mediaCallbackTailRepair",
                        "mediaCallbackTailPolicy", "mediaCallbackTailFrameSpacingMs",
                        "senderMinBitrateBps", "senderTargetBitrateBps",
                        "senderMaxBitrateBps", "senderMaxFramerate",
                        "senderDegradationPreference", "framePumpStartPolicy",
                        "presentationTransportPacing", "runtimeTuning", "maxFrameWidth",
                        "maxFps", "maxPresentationFps"),
                keys(json));
        JSONObject limits =
                (JSONObject) invokeNestedFlexible("RuntimeConfig", "limitsJson", new Class<?>[] {});
        assertEquals(240, limits.getInt("minFrameWidth"));
        assertEquals(1080, limits.getInt("maxFrameWidth"));
        assertEquals(90, limits.getInt("maxFps"));
        assertEquals(3, limits.getJSONArray("captureBackends").length());
    }

    @Test
    public void runtimeConfigPacingBurstAndMediaTailPoliciesStayExact() throws Exception {
        JSONObject defaults = SmartisaxWebRtcRuntime.configJson().getJSONObject("config");
        assertTrue(defaults.getBoolean("encoderTransportBurstClamped"));
        assertTrue(defaults.getBoolean("mediaCallbackTailRepair"));
        assertEquals(7000000, defaults.getInt("targetBitrateBps"));
        assertEquals(7000000, defaults.getInt("senderMaxBitrateBps"));
        assertEquals(59, defaults.getInt("senderMaxFramerate"));
        JSONObject paced = SmartisaxWebRtcRuntime.updateConfig(new JSONObject()
                .put("fps", 90)
                .put("presentationFps", 60)
                .put("inputRefreshHz", 90)
                .put("widthPortrait", 720)
                .put("targetBitrateBps", 18000000)
                .put("maxBitrateBps", 18000000)).getJSONObject("config");
        assertTrue(paced.getBoolean("presentationTransportPacing"));
        assertFalse(paced.getBoolean("encoderTransportBurstClamped"));
        assertFalse(paced.getBoolean("mediaCallbackTailRepair"));
        assertEquals(8000000, paced.getInt("targetBitrateBps"));
        assertEquals(9000000, paced.getInt("senderMaxBitrateBps"));
    }

    @Test
    public void runtimeConfigTargetSizingKeepsFloatRoundAndEvenFloor() throws Exception {
        Object config = invokeNestedFlexible("RuntimeConfig", "defaults", new Class<?>[] {});
        assertEquals(1080, invokeInstance(config, "targetWidth", new Class<?>[] {Point.class},
                new Point(1080, 2340)));
        assertEquals(2340, invokeInstance(config, "targetHeight", new Class<?>[] {Point.class},
                new Point(1080, 2340)));
        assertEquals(1776, invokeInstance(config, "targetHeight", new Class<?>[] {Point.class},
                new Point(1080, 1777)));
        assertEquals(1170, invokeInstance(config, "targetHeight", new Class<?>[] {Point.class},
                new Object[] {null}));
    }

    @Test
    public void selectedVideoCodecUsesFirstVideoPayloadAndMissingFallback() throws Exception {
        assertEquals("", invokeOwnerFlexible("selectedVideoCodec",
                new Class<?>[] {String.class}, new Object[] {null}));
        assertEquals("", invokeOwnerFlexible("selectedVideoCodec",
                new Class<?>[] {String.class}, "v=0\r\nm=audio 9 UDP/TLS/RTP/SAVPF 111"));
        assertEquals("H264", invokeOwnerFlexible("selectedVideoCodec",
                new Class<?>[] {String.class},
                "v=0\r\nm=video 9 UDP/TLS/RTP/SAVPF 102 96\r\n"
                        + "a=rtpmap:96 VP8/90000\r\na=rtpmap:102 H264/90000\r\n"));
        assertEquals("", invokeOwnerFlexible("selectedVideoCodec",
                new Class<?>[] {String.class},
                "m=video 9 UDP/TLS/RTP/SAVPF 127\r\na=rtpmap:96 VP8/90000\r\n"));
    }

    @Test
    public void candidatesJsonPreservesOrderAndFieldShape() throws Exception {
        List<IceCandidate> candidates = Collections.synchronizedList(new ArrayList<>());
        candidates.add(new IceCandidate("video", 0, "candidate-a"));
        candidates.add(new IceCandidate("data", 1, "candidate-b"));
        JSONArray array = (JSONArray) invokeOwnerFlexible(
                "candidatesJson", new Class<?>[] {List.class}, candidates);
        assertEquals(2, array.length());
        assertEquals(
                Arrays.asList("sdpMid", "sdpMLineIndex", "candidate"),
                keys(array.getJSONObject(0)));
        assertEquals("video", array.getJSONObject(0).getString("sdpMid"));
        assertEquals("candidate-b", array.getJSONObject(1).getString("candidate"));
    }

    @Test
    public void peerObserverIceCompletionAndCandidateCollectionStayExact() throws Exception {
        List<IceCandidate> candidates = Collections.synchronizedList(new ArrayList<>());
        Object observer = constructNested(
                "PeerObserver",
                new Class<?>[] {List.class, SmartisaxWebRtcRuntime.InputHandler.class},
                candidates,
                null);
        IceCandidate candidate = new IceCandidate("video", 2, "candidate-c");
        invokeInstance(observer, "onIceCandidate", new Class<?>[] {IceCandidate.class}, candidate);
        invokeInstance(
                observer,
                "onIceGatheringChange",
                new Class<?>[] {PeerConnection.IceGatheringState.class},
                PeerConnection.IceGatheringState.COMPLETE);
        invokeInstance(observer, "awaitIceComplete", new Class<?>[] {long.class}, 1L);
        assertEquals(1, candidates.size());
        assertSame(candidate, candidates.get(0));
        assertEquals("COMPLETE", invokeInstance(observer, "iceGatheringState", new Class<?>[] {}));
        CountDownLatch latch = (CountDownLatch) getField(observer, "iceComplete");
        assertEquals(0L, latch.getCount());
    }

    @Test
    public void peerObserverInputStatusDefaultsAndClosedStateStayExact() throws Exception {
        Object observer = constructNested(
                "PeerObserver",
                new Class<?>[] {List.class, SmartisaxWebRtcRuntime.InputHandler.class},
                new ArrayList<IceCandidate>(),
                null);
        JSONObject initial =
                (JSONObject) invokeInstance(observer, "inputJson", new Class<?>[] {});
        assertEquals(
                Arrays.asList(
                        "transport", "label", "state", "ready", "moveLabel", "moveState",
                        "moveReady", "last"),
                keys(initial));
        assertEquals("", initial.getString("label"));
        assertFalse(initial.getBoolean("ready"));
        assertSame(JSONObject.NULL, initial.get("last"));
        invokeInstance(observer, "closeDataChannel", new Class<?>[] {});
        JSONObject closed =
                (JSONObject) invokeInstance(observer, "inputJson", new Class<?>[] {});
        assertEquals("CLOSED", closed.getString("state"));
        assertEquals("CLOSED", closed.getString("moveState"));
    }

    @Test
    public void awaitSdpObserverSuccessFailureTimeoutAndInterruptBoundaries() throws Exception {
        Object success = constructNested("AwaitSdpObserver", new Class<?>[] {});
        invokeInstance(success, "onSetSuccess", new Class<?>[] {});
        invokeInstance(success, "await", new Class<?>[] {String.class}, "set_local");

        Object failure = constructNested("AwaitSdpObserver", new Class<?>[] {});
        invokeInstance(failure, "onCreateFailure", new Class<?>[] {String.class}, "bad");
        IOException failureError = assertThrows(
                IOException.class,
                () -> invokeInstance(failure, "await", new Class<?>[] {String.class}, "create"));
        assertEquals("create_bad", failureError.getMessage());

        Object interrupted = constructNested("AwaitSdpObserver", new Class<?>[] {});
        Thread.currentThread().interrupt();
        try {
            IOException interruptError = assertThrows(
                    IOException.class,
                    () -> invokeInstance(
                            interrupted, "await", new Class<?>[] {String.class}, "remote"));
            assertEquals("remote_interrupted", interruptError.getMessage());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }

        Object timeout = constructNested("AwaitSdpObserver", new Class<?>[] {});
        IOException timeoutError = assertThrows(
                IOException.class,
                () -> invokeInstance(timeout, "await", new Class<?>[] {String.class}, "ice"));
        assertEquals("ice_timeout", timeoutError.getMessage());
    }

    @Test
    public void projectionDisplayGuardUnavailableReleaseAndJsonStayExact() throws Exception {
        Object guard = invokeNestedFlexible(
                "ProjectionDisplayGuard",
                "acquire",
                new Class<?>[] {Context.class, String.class},
                null,
                "");
        JSONObject before =
                (JSONObject) invokeInstance(guard, "toJson", new Class<?>[] {});
        assertEquals(
                Arrays.asList(
                        "policy", "reason", "acquired", "held", "acquiredElapsedMs",
                        "releasedElapsedMs", "error"),
                keys(before));
        assertEquals("webrtc-session", before.getString("reason"));
        assertFalse(before.getBoolean("acquired"));
        assertFalse(before.getBoolean("held"));
        assertNotEquals("", before.getString("error"));
        invokeInstance(guard, "release", new Class<?>[] {});
        JSONObject after = (JSONObject) invokeInstance(guard, "toJson", new Class<?>[] {});
        assertTrue(after.getLong("releasedElapsedMs") >= before.getLong("acquiredElapsedMs"));
    }

    @Test
    public void capturePumpInterfaceAndBackendMetadataStayExact() throws Exception {
        Class<?> pump = nested("CapturePump");
        assertTrue(pump.isInterface());
        assertEquals(
                Arrays.asList(
                        "backend", "capturedFrames", "copyPath", "fallbackError", "fps",
                        "height", "lastError", "lastFrameElapsedMs", "running", "start",
                        "startedElapsedMs", "stop", "width"),
                sortedMethodNames(pump));
        assertTrue(pump.isAssignableFrom(nested("ScreenFramePump")));
        assertTrue(pump.isAssignableFrom(nested("ProjectionTextureFramePump")));
    }

    @Test
    public void screenFramePumpLifecycleAndFallbackMetadataStayExact() throws Exception {
        List<String> events = new ArrayList<>();
        SmartisaxWebRtcRuntime.FrameProvider provider =
                (SmartisaxWebRtcRuntime.FrameProvider) Proxy.newProxyInstance(
                        getClass().getClassLoader(),
                        new Class<?>[] {SmartisaxWebRtcRuntime.FrameProvider.class},
                        (proxy, method, args) -> "capture".equals(method.getName())
                                ? null
                                : new Point(1080, 2340));
        CapturerObserver observer = capturerObserver(events);
        Object config = invokeNestedFlexible("RuntimeConfig", "defaults", new Class<?>[] {});
        Object pump = constructNested(
                "ScreenFramePump",
                new Class<?>[] {
                    SmartisaxWebRtcRuntime.FrameProvider.class,
                    CapturerObserver.class,
                    nested("RuntimeConfig"),
                    String.class,
                    String.class
                },
                provider,
                observer,
                config,
                "projection-texture",
                "projection-failed");
        assertEquals("bitmap-i420-fallback", invokeInstance(pump, "backend", new Class<?>[] {}));
        assertEquals("projection-failed", invokeInstance(pump, "fallbackError", new Class<?>[] {}));
        assertEquals(60, invokeInstance(pump, "fps", new Class<?>[] {}));
        invokeInstance(pump, "start", new Class<?>[] {});
        assertTrue((Boolean) invokeInstance(pump, "running", new Class<?>[] {}));
        invokeInstance(pump, "stop", new Class<?>[] {});
        assertFalse((Boolean) invokeInstance(pump, "running", new Class<?>[] {}));
        assertEquals(Arrays.asList("started:true", "stopped"), events);
    }

    @Test
    public void projectionPumpInitialDimensionsAndCadenceMathStayExact() throws Exception {
        Object config = invokeNestedFlexible("RuntimeConfig", "defaults", new Class<?>[] {});
        SmartisaxWebRtcRuntime.FrameProvider provider = new SmartisaxWebRtcRuntime.FrameProvider() {
            @Override public Bitmap capture() { return null; }
            @Override public Point displaySize() { return new Point(1080, 2340); }
        };
        Object pump = constructNested(
                "ProjectionTextureFramePump",
                new Class<?>[] {
                    Context.class,
                    SmartisaxWebRtcRuntime.FrameProvider.class,
                    CapturerObserver.class,
                    nested("RuntimeConfig")
                },
                CONTEXT,
                provider,
                capturerObserver(new ArrayList<>()),
                config);
        assertEquals(1080, invokeInstance(pump, "width", new Class<?>[] {}));
        assertEquals(2340, invokeInstance(pump, "height", new Class<?>[] {}));
        assertEquals(60, invokeInstance(pump, "fps", new Class<?>[] {}));
        assertEquals(16L, getField(pump, "frameIntervalMs"));
        assertEquals(17L, invokeInstance(
                pump, "mediaCallbackTailFrameSpacingMs", new Class<?>[] {}));
        assertEquals(17L, invokeInstance(pump, "markerTailFrameSpacingMs", new Class<?>[] {}));
    }

    @Test
    public void frameBoostBeforeStartIsNoOp() throws Exception {
        Object config = invokeNestedFlexible("RuntimeConfig", "defaults", new Class<?>[] {});
        SmartisaxWebRtcRuntime.FrameProvider provider = new SmartisaxWebRtcRuntime.FrameProvider() {
            @Override public Bitmap capture() { return null; }
            @Override public Point displaySize() { return new Point(1080, 2340); }
        };
        Object pump = constructNested(
                "ProjectionTextureFramePump",
                new Class<?>[] {
                    Context.class,
                    SmartisaxWebRtcRuntime.FrameProvider.class,
                    CapturerObserver.class,
                    nested("RuntimeConfig")
                },
                CONTEXT,
                provider,
                capturerObserver(new ArrayList<>()),
                config);
        invokeInstance(pump, "requestInputFrameBoost", new Class<?>[] {String.class}, "normal");
        invokeInstance(pump, "requestUrgentInputFrameBoost", new Class<?>[] {String.class}, "urgent");
        invokeInstance(
                pump,
                "requestInputFrameBoostBurst",
                new Class<?>[] {String.class, int.class},
                "burst",
                4);
        assertEquals(0L, getField(pump, "inputFrameBoostRequests"));
        assertEquals(0L, getField(pump, "inputFrameBoostUrgentRequests"));
        assertEquals(0L, getField(pump, "inputFrameBoostBurstRequests"));
    }

    @Test
    public void readableArgb8888KeepsOrCopiesExactConfig() throws Exception {
        Bitmap argb = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888);
        assertSame(argb, invokeOwnerFlexible(
                "readableArgb8888", new Class<?>[] {Bitmap.class}, argb));
        Bitmap rgb565 = Bitmap.createBitmap(2, 2, Bitmap.Config.RGB_565);
        Bitmap copy = (Bitmap) invokeOwnerFlexible(
                "readableArgb8888", new Class<?>[] {Bitmap.class}, rgb565);
        assertNotNull(copy);
        assertNotEquals(rgb565, copy);
        assertEquals(Bitmap.Config.ARGB_8888, copy.getConfig());
        copy.recycle();
        rgb565.recycle();
        argb.recycle();
    }

    @Test
    public void bitmapToI420KeepsEvenCropBt601AndReleaseOwnership() throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(3, 3, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(0xffff0000);
        UnsatisfiedLinkError nativeBoundary = assertThrows(
                UnsatisfiedLinkError.class,
                () -> invokeOwnerFlexible(
                        "bitmapToI420", new Class<?>[] {Bitmap.class}, bitmap));
        assertTrue(nativeBoundary.getMessage().contains("nativeAllocateByteBuffer"));
        assertFalse(bitmap.isRecycled());
        assertEquals(2, invokeOwnerFlexible("even", new Class<?>[] {int.class}, 3));
        assertEquals(2, invokeOwnerFlexible("even", new Class<?>[] {int.class}, 2));
        assertEquals(0, invokeOwnerFlexible("clamp", new Class<?>[] {int.class}, -1));
        assertEquals(255, invokeOwnerFlexible("clamp", new Class<?>[] {int.class}, 256));
        String bytecode = javap(OWNER);
        if (classExists(OWNER + "$Companion")) {
            bytecode += javap(OWNER + "$Companion");
        }
        assertTrue(bytecode.contains("Bitmap.getPixels"));
        assertTrue(bytecode.contains("JavaI420Buffer.allocate"));
        assertTrue(bytecode.contains("JavaI420Buffer.getDataY"));
        assertTrue(bytecode.contains("JavaI420Buffer.getDataU"));
        assertTrue(bytecode.contains("JavaI420Buffer.getDataV"));
        bitmap.recycle();
    }

    @SuppressWarnings("unchecked")
    @Test
    public void cleanupAndSessionJsonOrderStayExact() throws Exception {
        Object config = invokeNestedFlexible("RuntimeConfig", "defaults", new Class<?>[] {});
        SmartisaxWebRtcRuntime.FrameProvider provider = new SmartisaxWebRtcRuntime.FrameProvider() {
            @Override public Bitmap capture() { return null; }
            @Override public Point displaySize() { return null; }
        };
        Object session = constructNested(
                "RuntimeSession",
                new Class<?>[] {
                    Context.class,
                    SmartisaxWebRtcRuntime.FrameProvider.class,
                    SmartisaxWebRtcRuntime.InputHandler.class,
                    nested("RuntimeConfig")
                },
                CONTEXT,
                provider,
                null,
                config);
        JSONObject sessionJson = (JSONObject) invokeInstance(
                session, "sessionJson", new Class<?>[] {long.class}, Long.MAX_VALUE);
        assertEquals(
                Arrays.asList("id", "ageMs", "hasPeerConnection", "framePump"),
                keys(sessionJson));
        assertFalse(sessionJson.getBoolean("hasPeerConnection"));
        Map<String, Object> sessions = (Map<String, Object>) getStaticField("SESSIONS");
        sessions.put((String) getField(session, "id"), session);
        JSONArray before = (JSONArray) invokeOwnerFlexible(
                "sessionsJsonLocked", new Class<?>[] {});
        assertEquals(1, before.length());
        invokeOwnerFlexible("cleanupSessions", new Class<?>[] {boolean.class}, true);
        assertTrue(sessions.isEmpty());
    }

    @Test
    public void factoryInitializationIsOnceAndKeepsExactOptions() throws Exception {
        assertSeam("FactoryRuntime", "AndroidFactoryRuntime");
        setStaticField("initialized", true);
        invokeOwnerFlexible("ensureInitialized", new Class<?>[] {Context.class}, new Object[] {null});
        assertTrue((Boolean) getStaticField("initialized"));
        String bytecode = javap(OWNER + "$AndroidFactoryRuntime");
        assertTrue(bytecode.contains("WebRTC-H264HighProfile/Enabled/"));
        assertTrue(bytecode.contains("jingle_peerconnection_so"));
        assertTrue(bytecode.contains("setEnableInternalTracer"));
        assertTrue(bytecode.contains("setVideoEncoderFactory"));
        assertTrue(bytecode.contains("setVideoDecoderFactory"));
    }

    @Test
    public void peerConnectionConfigurationKeepsHostOnlyUnifiedPlanPolicy() throws Exception {
        assertSeam("PeerConnectionRuntime", "RuntimeSession");
        String bytecode = javap(OWNER + "$RuntimeSession");
        for (String fragment : Arrays.asList(
                "RTCConfiguration",
                "UNIFIED_PLAN",
                "MAXBUNDLE",
                "REQUIRE",
                "DISABLED",
                "GATHER_ONCE",
                "ALL",
                "ECDSA")) {
            assertTrue(fragment, bytecode.contains(fragment));
        }
        assertFalse(bytecode.contains("IceServer.builder"));
    }

    @Test
    public void answerOrdersRemoteCreateLocalIceGuardPumpAndJson() throws Exception {
        assertSeam("PeerConnectionRuntime", "RuntimeSession");
        String bytecode = javap(OWNER + "$RuntimeSession");
        assertOrdered(
                bytecode,
                "createPeerConnection",
                "createVideoSource",
                "createVideoTrack",
                "addTrack",
                "awaitSetRemote",
                "awaitCreateAnswer",
                "awaitSetLocal",
                "awaitIceComplete",
                "getLocalDescription",
                "ProjectionDisplayGuard",
                "startFramePump",
                "NativeAnswer");
    }

    @Test
    public void answerFailureClosesPartialResourcesBeforeRethrow() throws Exception {
        assertSeam("PeerConnectionRuntime", "RuntimeSession");
        String bytecode = javap(OWNER + "$RuntimeSession");
        assertTrue(bytecode.contains("java/lang/RuntimeException"));
        assertTrue(bytecode.contains("java/io/IOException"));
        assertTrue(bytecode.contains("org/json/JSONException"));
        assertTrue(countLines(bytecode, "invokevirtual", "Method close:()V") >= 3);
    }

    @Test
    public void sdpWaitMapsTimeoutFailureAndInterruptExactly() throws Exception {
        assertSeam("SdpWaitRuntime", "AwaitSdpObserver");
        Object observer = constructNested("AwaitSdpObserver", new Class<?>[] {});
        invokeInstance(observer, "onSetFailure", new Class<?>[] {String.class}, new Object[] {null});
        IOException failure = assertThrows(
                IOException.class,
                () -> invokeInstance(
                        observer, "await", new Class<?>[] {String.class}, "set_remote"));
        assertEquals("set_remote_set_failure", failure.getMessage());
        String bytecode = javap(OWNER + "$AwaitSdpObserver");
        assertTrue(bytecode.contains("Thread.currentThread"));
        assertTrue(bytecode.contains("Thread.interrupt"));
        assertTrue(bytecode.contains("4500"));
    }

    @Test
    public void iceCandidateAggregationKeepsOrderAndJsonShape() throws Exception {
        assertSeam("PeerConnectionRuntime", "RuntimeSession");
        List<IceCandidate> candidates = Collections.synchronizedList(new ArrayList<>());
        Object observer = constructNested(
                "PeerObserver",
                new Class<?>[] {List.class, SmartisaxWebRtcRuntime.InputHandler.class},
                candidates,
                null);
        invokeInstance(
                observer,
                "onIceCandidate",
                new Class<?>[] {IceCandidate.class},
                new IceCandidate("first", 0, "a"));
        invokeInstance(
                observer,
                "onIceCandidate",
                new Class<?>[] {IceCandidate.class},
                new IceCandidate("second", 1, "b"));
        JSONArray json = (JSONArray) invokeOwnerFlexible(
                "candidatesJson", new Class<?>[] {List.class}, candidates);
        assertEquals("first", json.getJSONObject(0).getString("sdpMid"));
        assertEquals("second", json.getJSONObject(1).getString("sdpMid"));
    }

    @Test
    public void dataChannelClassificationUsesMoveLabelAndRegistersObserver() throws Exception {
        assertSeam("DataChannelRuntime", "PeerObserver");
        String bytecode = javap(OWNER + "$PeerObserver");
        assertTrue(bytecode.contains("toLowerCase"));
        assertTrue(bytecode.contains("move"));
        assertTrue(bytecode.contains("registerObserver"));
        assertTrue(bytecode.contains("moveChannel"));
        assertTrue(bytecode.contains("inputChannel"));
    }

    @Test
    public void pingAckKeepsTimingSeqClientAndResultOrder() throws Exception {
        assertSeam("DataChannelRuntime", "PeerObserver");
        String bytecode = javap(OWNER + "$PeerObserver");
        assertOrdered(
                bytecode,
                "String ok",
                "String mode",
                "String receivedElapsedMs",
                "String ackElapsedMs",
                "String seq",
                "String clientElapsedMs",
                "String type",
                "String result");
        assertTrue(bytecode.contains("String ping"));
        assertTrue(bytecode.contains("webrtc-datachannel-input"));
    }

    @Test
    public void inputHandlerAndThrowableAckEnvelopesStayExact() throws Exception {
        assertSeam("DataChannelRuntime", "PeerObserver");
        String bytecode = javap(OWNER + "$PeerObserver");
        assertTrue(bytecode.contains("InputHandler.handle"));
        assertTrue(bytecode.contains("input_handler_unavailable"));
        assertTrue(bytecode.contains("input_message_must_be_text_json"));
        assertTrue(bytecode.contains("String error"));
        assertTrue(bytecode.contains("java/lang/Throwable"));
    }

    @Test
    public void dataChannelCloseOrdersCloseThenUnregisterAndSwallowsRuntime() throws Exception {
        assertSeam("DataChannelRuntime", "PeerObserver");
        String bytecode = javap(OWNER + "$PeerObserver$Companion");
        assertOrdered(bytecode, "DataChannel.close", "DataChannel.unregisterObserver");
        assertTrue(bytecode.contains("java/lang/RuntimeException"));
    }

    @Test
    public void runtimeSessionCloseKeepsPumpGuardChannelPeerTrackSourceOrder() throws Exception {
        assertSeam("SessionRuntime", "RuntimeSession");
        String bytecode = javap(OWNER + "$RuntimeSession");
        assertOrdered(
                bytecode,
                "CapturePump.stop",
                "ProjectionDisplayGuard.release",
                "PeerObserver.closeDataChannel",
                "PeerConnection.close",
                "PeerConnection.dispose",
                "VideoTrack.dispose",
                "VideoSource.dispose");
    }

    @Test
    public void projectionPumpStartKeepsProjectionTextureDisplayCallbackOrder() throws Exception {
        assertSeam("ProjectionRuntime", "ProjectionTextureFramePump");
        String bytecode = javap(OWNER + "$ProjectionTextureFramePump");
        assertOrdered(
                bytecode,
                "SmartisaxProjectionCapture$Companion.createMediaProjection",
                "SurfaceTextureHelper.create",
                "setTextureSize",
                "startListening",
                "android/view/Surface",
                "createVirtualDisplay",
                "registerCallback",
                "onCapturerStarted",
                "startContinuityTicker");
    }

    @Test
    public void projectionPumpStartFailureCleansPartialResourcesAndWrapsCause() throws Exception {
        assertSeam("ProjectionRuntime", "ProjectionTextureFramePump");
        String bytecode = javap(OWNER + "$ProjectionTextureFramePump");
        assertTrue(bytecode.contains("projection_texture_start_failed"));
        assertTrue(bytecode.contains("projection_create_virtual_display_returned_null"));
        assertTrue(bytecode.contains("java/lang/Throwable"));
        assertTrue(bytecode.contains("Method stop:()V"));
    }

    @Test
    public void projectionFrameRetainFreshTimestampReleaseAndDropSpacingStayExact() throws Exception {
        assertSeam("ProjectionRuntime", "ProjectionTextureFramePump");
        String bytecode = javap(OWNER + "$ProjectionTextureFramePump");
        String onFrame = methodSection(
                bytecode,
                "public void onFrame",
                "private final org.webrtc.VideoFrame wrapWithFreshTimestamp");
        String wrap = methodSection(
                bytecode,
                "private final org.webrtc.VideoFrame wrapWithFreshTimestamp",
                "public void stop");
        assertOrdered(
                wrap,
                "VideoFrame.getBuffer",
                "VideoFrame$Buffer.retain",
                "System.nanoTime",
                "VideoFrame.\"<init>\"");
        assertOrdered(
                onFrame,
                "wrapWithFreshTimestamp",
                "CapturerObserver.onFrameCaptured",
                "VideoFrame.release");
        assertTrue(bytecode.contains("droppedFrames"));
        assertTrue(bytecode.contains("frameIntervalMs"));
    }

    @Test
    public void projectionStopKeepsTickerListenerDisplaySurfaceProjectionHelperObserverOrder()
            throws Exception {
        assertSeam("ProjectionRuntime", "ProjectionTextureFramePump");
        String bytecode = javap(OWNER + "$ProjectionTextureFramePump");
        assertOrdered(
                bytecode,
                "removeCallbacks",
                "stopListening",
                "VirtualDisplay.release",
                "Surface.release",
                "MediaProjection.stop",
                "SurfaceTextureHelper.dispose",
                "onCapturerStopped");
    }

    @Test
    public void continuityTickerCoalescesPendingAndKeepsFullFrameSpacing() throws Exception {
        assertSeam("ProjectionRuntime", "ProjectionTextureFramePump");
        String bytecode = javap(OWNER + "$ProjectionTextureFramePump");
        for (String fragment : Arrays.asList(
                "pendingContinuityFrames",
                "continuityFrameSkips",
                "mediaCallbackTailFrameSpacingMs",
                "postContinuityTick",
                "forceFrame")) {
            assertTrue(fragment, bytecode.contains(fragment));
        }
        assertEquals(1, getStaticField("PROJECTION_MAX_PENDING_CONTINUITY_FRAMES"));
    }

    @Test
    public void normalUrgentAndBurstBoostSchedulingKeepsTokensAndCounters() throws Exception {
        assertSeam("ProjectionRuntime", "ProjectionTextureFramePump");
        String bytecode = javap(OWNER + "$ProjectionTextureFramePump");
        for (String fragment : Arrays.asList(
                "requestInputFrameBoost",
                "requestUrgentInputFrameBoost",
                "requestInputFrameBoostBurst",
                "inputFrameBoostScheduleToken",
                "pendingInputFrameBoostBurstFrames",
                "activeInputFrameBoostBurstFrames",
                "inputFrameBoostBurstRetries",
                "scheduleNextInputFrameBoostBurst")) {
            assertTrue(fragment, bytecode.contains(fragment));
        }
    }

    @Test
    public void bitmapPumpCaptureScaleConvertFrameReleaseAndRecycleStayExact() throws Exception {
        assertSeam("BitmapRuntime", "ScreenFramePump");
        String bytecode = javap(OWNER + "$ScreenFramePump");
        assertOrdered(
                bytecode,
                "FrameProvider.capture",
                "FrameProvider.displaySize",
                "Bitmap.createScaledBitmap",
                "readableArgb8888",
                "bitmapToI420",
                "VideoFrame",
                "onFrameCaptured",
                "VideoFrame.release",
                "Bitmap.recycle");
        assertTrue(bytecode.contains("SmartisaxWebRtcScreenFrames"));
        assertTrue(bytecode.contains("Thread.join"));
        assertTrue(bytecode.contains("Thread.interrupt"));
    }

    private static void assertSeam(String seamName, String implementationName) throws Exception {
        Class<?> seam = nested(seamName);
        Class<?> implementation = nested(implementationName);
        assertTrue(seam.isInterface());
        assertTrue(seam.isAssignableFrom(implementation));
        assertTrue(Modifier.isPrivate(seam.getModifiers()));
    }

    private static void assertOrdered(String text, String... fragments) {
        int cursor = -1;
        for (String fragment : fragments) {
            int next = text.indexOf(fragment, cursor + 1);
            assertTrue("missing or out of order: " + fragment, next > cursor);
            cursor = next;
        }
    }

    private static String methodSection(String text, String start, String end) {
        int first = text.indexOf(start);
        int last = text.indexOf(end, first + 1);
        assertTrue("missing method start: " + start, first >= 0);
        assertTrue("missing method end: " + end, last > first);
        return text.substring(first, last);
    }

    private static CapturerObserver capturerObserver(List<String> events) {
        return (CapturerObserver) Proxy.newProxyInstance(
                SmartisaxWebRtcRuntimeCompatibilityTest.class.getClassLoader(),
                new Class<?>[] {CapturerObserver.class},
                (proxy, method, args) -> {
                    if ("onCapturerStarted".equals(method.getName())) {
                        events.add("started:" + args[0]);
                    } else if ("onCapturerStopped".equals(method.getName())) {
                        events.add("stopped");
                    } else if ("onFrameCaptured".equals(method.getName())) {
                        events.add("frame");
                    }
                    return null;
                });
    }

    private static void assertPortalRuntimeCallerAbi(
            String bytecode, String source, PortalCallerStage stage) {
        List<String> sourceReferences = new ArrayList<>();
        Matcher sourceMatcher = Pattern.compile(
                "SmartisaxWebRtcRuntime(?:\\.Companion)?\\.([A-Za-z][A-Za-z0-9_]*)")
                .matcher(source);
        StringBuffer sourceWithoutRuntime = new StringBuffer();
        while (sourceMatcher.find()) {
            sourceReferences.add(sourceMatcher.group(1));
            sourceMatcher.appendReplacement(sourceWithoutRuntime, "");
        }
        sourceMatcher.appendTail(sourceWithoutRuntime);
        assertEquals(PORTAL_RUNTIME_SOURCE_REFERENCES, sourceReferences);
        assertFalse(sourceWithoutRuntime.toString().contains("SmartisaxWebRtcRuntime"));
        for (String forbidden : Arrays.asList(
                "invokeLegacyStatic",
                "INVISIBLE_REFERENCE",
                "INVISIBLE_MEMBER",
                "ERROR_SUPPRESSION",
                "java.lang.invoke",
                "MethodHandles",
                "MethodHandle")) {
            assertFalse(forbidden, source.contains(forbidden));
        }

        List<String> outerCalls = runtimeMethodCalls(
                bytecode,
                "invokestatic",
                "com/smartisax/browser/SmartisaxWebRtcRuntime.");
        List<String> companionCalls = runtimeMethodCalls(
                bytecode,
                "invokevirtual",
                "com/smartisax/browser/SmartisaxWebRtcRuntime$Companion.");
        List<String> dispatch = runtimeDispatch(bytecode);
        if (stage == PortalCallerStage.LEGACY_JAVA) {
            assertEquals(PORTAL_RUNTIME_CALLS, outerCalls);
            assertTrue(companionCalls.isEmpty());
            List<String> expected = new ArrayList<>();
            for (String signature : PORTAL_RUNTIME_CALLS) {
                expected.add("outer:" + signature);
            }
            assertEquals(expected, dispatch);
            assertFalse(bytecode.contains("SmartisaxWebRtcRuntime$Companion"));
        } else {
            assertTrue(outerCalls.isEmpty());
            assertEquals(PORTAL_RUNTIME_CALLS, companionCalls);
            List<String> expected = new ArrayList<>();
            for (String signature : PORTAL_RUNTIME_CALLS) {
                expected.add("getstatic:Companion");
                expected.add("companion:" + signature);
            }
            assertEquals(expected, dispatch);
            assertEquals(
                    9,
                    countLines(
                            bytecode,
                            "getstatic",
                            "SmartisaxWebRtcRuntime.Companion:"
                                    + "Lcom/smartisax/browser/"
                                    + "SmartisaxWebRtcRuntime$Companion;"));
        }
        for (String forbidden : Arrays.asList(
                "SmartisaxWebRtcRuntime.INSTANCE",
                "SmartisaxWebRtcRuntimeKt",
                "SmartisaxWebRtcRuntime::",
                "invokedynamic")) {
            assertFalse(forbidden, "invokedynamic".equals(forbidden) ? Pattern.compile("(?m)^.*invokedynamic.*Runtime.*$").matcher(bytecode).find() : bytecode.contains(forbidden));
        }
    }

    private static List<String> runtimeMethodCalls(
            String bytecode, String opcode, String ownerPrefix) {
        List<String> calls = new ArrayList<>();
        String marker = "// Method " + ownerPrefix;
        for (String line : bytecode.split("\\R")) {
            int index = line.indexOf(marker);
            if (line.contains(opcode) && index >= 0) {
                calls.add(line.substring(index + marker.length()).trim());
            }
        }
        return calls;
    }

    private static List<String> runtimeDispatch(String bytecode) {
        List<String> dispatch = new ArrayList<>();
        for (String line : bytecode.split("\\R")) {
            if (!line.contains("SmartisaxWebRtcRuntime")) continue;
            if (line.contains("invokestatic")
                    && line.contains(
                            "// Method com/smartisax/browser/SmartisaxWebRtcRuntime.")) {
                dispatch.add("outer:" + line.substring(
                        line.indexOf(
                                "// Method com/smartisax/browser/SmartisaxWebRtcRuntime.")
                                + "// Method com/smartisax/browser/"
                                        .concat("SmartisaxWebRtcRuntime.").length()).trim());
            } else if (line.contains("getstatic")
                    && line.contains("SmartisaxWebRtcRuntime.Companion:"
                            + "Lcom/smartisax/browser/"
                            + "SmartisaxWebRtcRuntime$Companion;")) {
                dispatch.add("getstatic:Companion");
            } else if (line.contains("invokevirtual")
                    && line.contains(
                            "// Method com/smartisax/browser/"
                                    + "SmartisaxWebRtcRuntime$Companion.")) {
                String marker =
                        "// Method com/smartisax/browser/"
                                + "SmartisaxWebRtcRuntime$Companion.";
                dispatch.add(
                        "companion:"
                                + line.substring(line.indexOf(marker) + marker.length()).trim());
            }
        }
        return dispatch;
    }

    private static String devicePortalSource() throws Exception {
        Path current = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        for (int depth = 0; depth < 6 && current != null; depth += 1) {
            for (String relative : Arrays.asList(
                    "apps/SmartisaxShell/src/com/smartisax/browser/"
                            + "DevicePortalService.kt",
                    "apps/SmartisaxShell/src/com/smartisax/browser/"
                            + "DevicePortalService.java",
                    "src/com/smartisax/browser/DevicePortalService.kt",
                    "src/com/smartisax/browser/DevicePortalService.java")) {
                Path candidate = current.resolve(relative);
                if (Files.isRegularFile(candidate)) {
                    return new String(Files.readAllBytes(candidate), StandardCharsets.UTF_8);
                }
            }
            current = current.getParent();
        }
        throw new AssertionError("DevicePortalService source not found");
    }

    private static void assertPortalRuntimeCallerOracleRejectsInvalidShapes() {
        String source = syntheticPortalSource();
        String legacy = syntheticPortalBytecode(PortalCallerStage.LEGACY_JAVA);
        String kotlin = syntheticPortalBytecode(PortalCallerStage.KOTLIN_OWNER);
        assertPortalRuntimeCallerAbi(legacy, source, PortalCallerStage.LEGACY_JAVA);
        assertPortalRuntimeCallerAbi(kotlin, source, PortalCallerStage.KOTLIN_OWNER);
        assertThrows(
                AssertionError.class,
                () -> assertPortalRuntimeCallerAbi(
                        legacy, source, PortalCallerStage.KOTLIN_OWNER));
        assertThrows(
                AssertionError.class,
                () -> assertPortalRuntimeCallerAbi(
                        kotlin, source, PortalCallerStage.LEGACY_JAVA));

        String firstLegacyLine = legacy.substring(0, legacy.indexOf('\n') + 1);
        assertThrows(
                AssertionError.class,
                () -> assertPortalRuntimeCallerAbi(
                        legacy.substring(firstLegacyLine.length()),
                        source,
                        PortalCallerStage.LEGACY_JAVA));
        assertThrows(
                AssertionError.class,
                () -> assertPortalRuntimeCallerAbi(
                        legacy + firstLegacyLine, source, PortalCallerStage.LEGACY_JAVA));
        String firstKotlinPair =
                kotlin.substring(0, kotlin.indexOf('\n', kotlin.indexOf('\n') + 1) + 1);
        assertThrows(
                AssertionError.class,
                () -> assertPortalRuntimeCallerAbi(
                        legacy + firstKotlinPair,
                        source,
                        PortalCallerStage.LEGACY_JAVA));
        assertThrows(
                AssertionError.class,
                () -> assertPortalRuntimeCallerAbi(
                        legacy.replaceFirst(
                                "\\QstatusJson:()Lorg/json/JSONObject;\\E",
                                "statusJson:()Ljava/lang/String;"),
                        source,
                        PortalCallerStage.LEGACY_JAVA));
        String reordered = legacy.replaceFirst(
                "\\QstatusJson:()Lorg/json/JSONObject;\\E",
                "swap:()V").replaceFirst(
                        "\\QconfigJson:()Lorg/json/JSONObject;\\E",
                        "statusJson:()Lorg/json/JSONObject;").replaceFirst(
                                "\\Qswap:()V\\E",
                                "configJson:()Lorg/json/JSONObject;");
        assertThrows(
                AssertionError.class,
                () -> assertPortalRuntimeCallerAbi(
                        reordered, source, PortalCallerStage.LEGACY_JAVA));
        for (String forbiddenBytecode : Arrays.asList(
                "getstatic // Field "
                        + "com/smartisax/browser/SmartisaxWebRtcRuntime.INSTANCE:"
                        + "Lcom/smartisax/browser/SmartisaxWebRtcRuntime;",
                "invokedynamic #1 // call Runtime dynamically")) {
            assertThrows(
                    AssertionError.class,
                    () -> assertPortalRuntimeCallerAbi(
                            legacy + forbiddenBytecode + "\n",
                            source,
                            PortalCallerStage.LEGACY_JAVA));
        }
        for (String forbiddenSource : Arrays.asList(
                "invokeLegacyStatic",
                "Class.forName(\"com.smartisax.browser.SmartisaxWebRtcRuntime\")",
                "java.lang.invoke.MethodHandles.lookup()")) {
            assertThrows(
                    AssertionError.class,
                    () -> assertPortalRuntimeCallerAbi(
                            legacy,
                            source + forbiddenSource,
                            PortalCallerStage.LEGACY_JAVA));
        }
    }

    private static String syntheticPortalSource() {
        StringBuilder source = new StringBuilder();
        for (String reference : PORTAL_RUNTIME_SOURCE_REFERENCES) {
            source.append("SmartisaxWebRtcRuntime.")
                    .append(reference)
                    .append(";\n");
        }
        return source.toString();
    }

    private static String syntheticPortalBytecode(PortalCallerStage stage) {
        StringBuilder bytecode = new StringBuilder();
        for (String signature : PORTAL_RUNTIME_CALLS) {
            if (stage == PortalCallerStage.LEGACY_JAVA) {
                bytecode.append("0: invokestatic // Method ")
                        .append("com/smartisax/browser/SmartisaxWebRtcRuntime.")
                        .append(signature)
                        .append('\n');
            } else {
                bytecode.append("0: getstatic // Field ")
                        .append("com/smartisax/browser/SmartisaxWebRtcRuntime.Companion:")
                        .append("Lcom/smartisax/browser/")
                        .append("SmartisaxWebRtcRuntime$Companion;\n");
                bytecode.append("1: invokevirtual // Method ")
                        .append("com/smartisax/browser/")
                        .append("SmartisaxWebRtcRuntime$Companion.")
                        .append(signature)
                        .append('\n');
            }
        }
        return bytecode.toString();
    }

    private static void assertStaticAbi(
            String name, Class<?> returnType, Class<?>[] parameters, Class<?>... exceptions)
            throws Exception {
        Method method = SmartisaxWebRtcRuntime.class.getDeclaredMethod(name, parameters);
        assertTrue(Modifier.isStatic(method.getModifiers()));
        assertEquals(returnType, method.getReturnType());
        assertEquals(Arrays.asList(exceptions), Arrays.asList(method.getExceptionTypes()));
    }

    private static void assertInterfaceMethod(
            Class<?> owner,
            String name,
            Class<?> returnType,
            Class<?>[] parameters,
            Class<?>... exceptions)
            throws Exception {
        assertTrue(owner.isInterface());
        Method method = owner.getDeclaredMethod(name, parameters);
        assertEquals(returnType, method.getReturnType());
        assertEquals(Arrays.asList(exceptions), Arrays.asList(method.getExceptionTypes()));
    }

    private static Class<?> nested(String simpleName) throws Exception {
        return Class.forName(OWNER + "$" + simpleName);
    }

    private static boolean classExists(String binaryName) {
        try {
            Class.forName(binaryName);
            return true;
        } catch (ClassNotFoundException missing) {
            return false;
        }
    }

    private static Object constructNested(
            String simpleName, Class<?>[] parameters, Object... args) throws Exception {
        Constructor<?> constructor = nested(simpleName).getDeclaredConstructor(parameters);
        constructor.setAccessible(true);
        try {
            return constructor.newInstance(args);
        } catch (InvocationTargetException error) {
            throwCause(error);
            throw new AssertionError();
        }
    }

    private static Object invokeOwnerFlexible(
            String name, Class<?>[] parameters, Object... args) throws Exception {
        return invokeStaticOrCompanion(SmartisaxWebRtcRuntime.class, name, parameters, args);
    }

    private static Object invokeNestedFlexible(
            String simpleName, String name, Class<?>[] parameters, Object... args)
            throws Exception {
        return invokeStaticOrCompanion(nested(simpleName), name, parameters, args);
    }

    private static Object invokeStaticOrCompanion(
            Class<?> owner, String name, Class<?>[] parameters, Object... args) throws Exception {
        try {
            Method method = owner.getDeclaredMethod(name, parameters);
            method.setAccessible(true);
            return invoke(method, null, args);
        } catch (NoSuchMethodException missingOuterMethod) {
            Field companionField = owner.getDeclaredField("Companion");
            companionField.setAccessible(true);
            Object companion = companionField.get(null);
            Method method = companion.getClass().getDeclaredMethod(name, parameters);
            method.setAccessible(true);
            return invoke(method, companion, args);
        }
    }

    private static Object invokeInstance(
            Object target, String name, Class<?>[] parameters, Object... args) throws Exception {
        Method method = target.getClass().getDeclaredMethod(name, parameters);
        method.setAccessible(true);
        return invoke(method, target, args);
    }

    private static Object invoke(Method method, Object target, Object... args) throws Exception {
        try {
            return method.invoke(target, args);
        } catch (InvocationTargetException error) {
            throwCause(error);
            throw new AssertionError();
        }
    }

    private static void throwCause(InvocationTargetException error) throws Exception {
        Throwable cause = error.getCause();
        if (cause instanceof Exception) throw (Exception) cause;
        if (cause instanceof Error) throw (Error) cause;
        throw new AssertionError(cause);
    }

    private static Object getStaticField(String name) throws Exception {
        Field field = SmartisaxWebRtcRuntime.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    private static void setStaticField(String name, Object value) throws Exception {
        Field field = SmartisaxWebRtcRuntime.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, value);
    }

    private static Object getField(Object target, String name) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static List<String> keys(JSONObject json) {
        List<String> result = new ArrayList<>();
        Iterator<String> iterator = json.keys();
        while (iterator.hasNext()) result.add(iterator.next());
        return result;
    }

    private static List<String> sortedMethodNames(Class<?> owner) {
        List<String> names = new ArrayList<>();
        for (Method method : owner.getDeclaredMethods()) names.add(method.getName());
        Collections.sort(names);
        return names;
    }

    private static String javap(String binaryName) throws Exception {
        String javap = System.getProperty("java.home") + "/bin/javap";
        Process process = new ProcessBuilder(
                javap, "-classpath", System.getProperty("java.class.path"), "-c", "-p", binaryName)
                .redirectErrorStream(true)
                .start();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (InputStream input = process.getInputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) >= 0) output.write(buffer, 0, count);
        }
        int exit = process.waitFor();
        String text = output.toString(StandardCharsets.UTF_8.name());
        assertEquals(text, 0, exit);
        return text;
    }

    private static int countLines(String text, String first, String second) {
        int count = 0;
        for (String line : text.split("\\R")) {
            if (line.contains(first) && line.contains(second)) count += 1;
        }
        return count;
    }
}
