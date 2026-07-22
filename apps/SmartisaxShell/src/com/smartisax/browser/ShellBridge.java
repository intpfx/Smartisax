package com.smartisax.browser;

import com.smartisax.browser.controls.ControlAction;
import com.smartisax.browser.controls.MomentaryActionGateway;
import com.smartisax.browser.controls.QuickControlsController;
import com.smartisax.browser.controls.ShellJsonAdapter;
import com.smartisax.browser.platform.RootCommandRunner;
import com.smartisax.browser.controls.WirelessAdbController;
import android.app.KeyguardManager;
import android.app.UiModeManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.UserManager;
import android.webkit.JavascriptInterface;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.KeyEvent;
import android.view.Surface;
import android.view.WindowManager;
import java.lang.reflect.Method;
import org.json.JSONException;
import org.json.JSONObject;

public final class ShellBridge implements SensorEventListener {
    private static final float HEADING_SMALL_DELTA_DEGREES = 0.7f;
    private static final float HEADING_NORMAL_SMOOTHING = 0.18f;
    private static final float HEADING_LARGE_DELTA_SMOOTHING = 0.34f;
    private static final int INPUT_INJECT_MODE_ASYNC = 0;
    private static final int SCREENSHOT_CHORD_DELAY_MS = 600;
    private static final int SCREENSHOT_KEYGUARD_DELAY_MS = 1500;
    private static final int LOCK_SCREEN_DELAY_MS = 120;
    private final Context context;
    private final WirelessAdbController wirelessAdbController;
    private final RootCommandRunner rootCommandRunner;
    private final QuickControlsController quickControlsController;
    private final SensorManager sensorManager;
    private final Handler sensorHandler;
    private final Object headingLock = new Object();
    private Sensor headingSensor;
    private boolean headingActive;
    private String headingSource = "";
    private float headingDegrees = Float.NaN;
    private float rawHeadingDegrees = Float.NaN;
    private int headingAccuracy = SensorManager.SENSOR_STATUS_UNRELIABLE;
    private long headingUpdatedAtMs;
    private int headingSamples;
    private volatile boolean screenshoting;

    public ShellBridge(Context context) {
        this.context = context.getApplicationContext();
        this.wirelessAdbController = WirelessAdbController.create(context);
        this.rootCommandRunner = RootCommandRunner.create();
        this.quickControlsController = QuickControlsController.create(context, new MomentaryActionGateway() {
            @Override
            public ControlAction scheduleScreenshot() {
                ActionResult result = scheduleScreenshotChord();
                return new ControlAction(result.backend, result.exitCode, result.output);
            }

            @Override
            public ControlAction scheduleLockScreen() {
                ActionResult result = lockScreen();
                return new ControlAction(result.backend, result.exitCode, result.output);
            }
        });
        this.sensorManager = (SensorManager) this.context.getSystemService(Context.SENSOR_SERVICE);
        this.sensorHandler = new Handler(Looper.getMainLooper());
    }

    @JavascriptInterface
    public String getWirelessAdbStatus() {
        return ShellJsonAdapter.wirelessAdb(wirelessAdbController.status());
    }

    @JavascriptInterface
    public String enableWirelessAdb() {
        return ShellJsonAdapter.wirelessAdb(wirelessAdbController.enable());
    }

    @JavascriptInterface
    public String disableWirelessAdb() {
        return ShellJsonAdapter.wirelessAdb(wirelessAdbController.disable());
    }

    @JavascriptInterface
    public String getPortalStatus() {
        return portalStatusJson("");
    }

    @JavascriptInterface
    public String enablePortal() {
        DevicePortalService.requestStart(context, "shell_enable");
        sleep(500);
        return portalStatusJson("start_requested");
    }

    @JavascriptInterface
    public String disablePortal() {
        Intent intent = new Intent(context, DevicePortalService.class);
        intent.setAction(DevicePortalService.ACTION_STOP);
        context.startService(intent);
        sleep(200);
        return portalStatusJson("stop_requested");
    }

    @JavascriptInterface
    public String enablePortalAutoStart() {
        DevicePortalService.setAutoStartEnabled(context, true);
        DevicePortalService.requestStart(context, "shell_autostart_enable");
        sleep(500);
        return portalStatusJson("autostart_enabled");
    }

    @JavascriptInterface
    public String disablePortalAutoStart() {
        DevicePortalService.setAutoStartEnabled(context, false);
        return portalStatusJson("autostart_disabled");
    }

    @JavascriptInterface
    public String getAgentStatus() {
        return SmartisaxAgentRuntime.get(context).statusJson().toString();
    }

    @JavascriptInterface
    public String saveAgentConfig(String rawConfig) {
        JSONObject result = new JSONObject();
        try {
            JSONObject json = new JSONObject(rawConfig == null ? "{}" : rawConfig);
            SmartisaxAgentConfig.save(context, json);
            result.put("ok", true);
            result.put("action", "agent_config_saved");
            result.put("status", SmartisaxAgentRuntime.get(context).statusJson());
        } catch (JSONException e) {
            try {
                result.put("ok", false);
                result.put("error", e.toString());
            } catch (JSONException ignored) {
            }
        }
        return result.toString();
    }

    @JavascriptInterface
    public String startAgent(String goal) {
        return SmartisaxAgentRuntime.get(context).start(goal).toString();
    }

    @JavascriptInterface
    public String stopAgent() {
        return SmartisaxAgentRuntime.get(context).stop().toString();
    }

    @JavascriptInterface
    public String getSystemThemeStatus() {
        return systemThemeJson(true, "");
    }

    @JavascriptInterface
    public String getHeadingStatus() {
        startHeadingProvider();
        return headingStatusJson();
    }

    @JavascriptInterface
    public String setSystemThemeMode(String mode) {
        try {
            UiModeManager uiModeManager = (UiModeManager) context.getSystemService(Context.UI_MODE_SERVICE);
            if (uiModeManager == null) {
                return systemThemeJson(false, "ui_mode_manager_unavailable");
            }
            uiModeManager.setNightMode("dark".equals(mode)
                    ? UiModeManager.MODE_NIGHT_YES
                    : UiModeManager.MODE_NIGHT_NO);
            return systemThemeJson(true, "set_system_theme");
        } catch (Exception e) {
            return systemThemeJson(false, e.toString());
        }
    }

    @JavascriptInterface
    public String getQuickToggleStatus() {
        return ShellJsonAdapter.quickControls(quickControlsController.status());
    }

    @JavascriptInterface
    public String toggleQuickControl(String key) {
        return ShellJsonAdapter.quickControls(quickControlsController.toggle(key));
    }

    @JavascriptInterface
    public String setQuickBrightness(String value) {
        return ShellJsonAdapter.quickControls(quickControlsController.setBrightness(value));
    }

    public void startHeadingProvider() {
        if (sensorManager == null) {
            synchronized (headingLock) {
                headingSource = "sensor_manager_unavailable";
                headingActive = false;
            }
            return;
        }
        synchronized (headingLock) {
            if (headingActive) {
                return;
            }
            Sensor sensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
            String source = "rotation_vector";
            if (sensor == null) {
                sensor = sensorManager.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR);
                source = "geomagnetic_rotation_vector";
            }
            if (sensor == null) {
                sensor = sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR);
                source = "game_rotation_vector";
            }
            if (sensor == null) {
                headingSensor = null;
                headingSource = "unavailable";
                headingActive = false;
                return;
            }
            headingSensor = sensor;
            headingSource = source;
            headingActive = sensorManager.registerListener(
                    this,
                    sensor,
                    SensorManager.SENSOR_DELAY_UI,
                    sensorHandler);
        }
    }

    public void stopHeadingProvider() {
        if (sensorManager == null) {
            return;
        }
        synchronized (headingLock) {
            if (!headingActive) {
                return;
            }
            sensorManager.unregisterListener(this);
            headingActive = false;
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event == null || event.sensor == null) {
            return;
        }
        synchronized (headingLock) {
            if (headingSensor == null || event.sensor.getType() != headingSensor.getType()) {
                return;
            }
            float rawHeading = headingFromRotationVector(event.values);
            if (!Float.isFinite(rawHeading)) {
                return;
            }
            rawHeadingDegrees = rawHeading;
            headingAccuracy = event.accuracy;
            headingUpdatedAtMs = System.currentTimeMillis();
            if (!Float.isFinite(headingDegrees) || headingSamples == 0) {
                headingDegrees = rawHeading;
            } else {
                float delta = shortestHeadingDelta(headingDegrees, rawHeading);
                float absoluteDelta = Math.abs(delta);
                if (absoluteDelta >= HEADING_SMALL_DELTA_DEGREES) {
                    float smoothing = absoluteDelta > 45f
                            ? HEADING_LARGE_DELTA_SMOOTHING
                            : HEADING_NORMAL_SMOOTHING;
                    headingDegrees = normalizeHeading(headingDegrees + delta * smoothing);
                }
            }
            headingSamples++;
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        synchronized (headingLock) {
            headingAccuracy = accuracy;
        }
    }

    private String headingStatusJson() {
        JSONObject json = new JSONObject();
        synchronized (headingLock) {
            try {
                boolean available = headingSensor != null;
                json.put("ok", sensorManager != null && available);
                json.put("available", available);
                json.put("active", headingActive);
                json.put("source", headingSource);
                json.put("accuracy", headingAccuracy);
                json.put("samples", headingSamples);
                json.put("updatedAtMs", headingUpdatedAtMs);
                if (Float.isFinite(headingDegrees)) {
                    json.put("heading", headingDegrees);
                } else {
                    json.put("heading", JSONObject.NULL);
                }
                if (Float.isFinite(rawHeadingDegrees)) {
                    json.put("rawHeading", rawHeadingDegrees);
                } else {
                    json.put("rawHeading", JSONObject.NULL);
                }
                if (sensorManager == null) {
                    json.put("error", "sensor_manager_unavailable");
                } else if (!available) {
                    json.put("error", "heading_sensor_unavailable");
                }
            } catch (JSONException ignored) {
            }
        }
        return json.toString();
    }

    private float headingFromRotationVector(float[] values) {
        float[] rotationMatrix = new float[9];
        float[] adjustedMatrix = new float[9];
        float[] orientation = new float[3];
        SensorManager.getRotationMatrixFromVector(rotationMatrix, values);
        int rotation = displayRotation();
        if (rotation == Surface.ROTATION_0) {
            SensorManager.getOrientation(rotationMatrix, orientation);
        } else {
            int axisX = SensorManager.AXIS_X;
            int axisY = SensorManager.AXIS_Y;
            if (rotation == Surface.ROTATION_90) {
                axisX = SensorManager.AXIS_Y;
                axisY = SensorManager.AXIS_MINUS_X;
            } else if (rotation == Surface.ROTATION_180) {
                axisX = SensorManager.AXIS_MINUS_X;
                axisY = SensorManager.AXIS_MINUS_Y;
            } else if (rotation == Surface.ROTATION_270) {
                axisX = SensorManager.AXIS_MINUS_Y;
                axisY = SensorManager.AXIS_X;
            }
            if (!SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, adjustedMatrix)) {
                return Float.NaN;
            }
            SensorManager.getOrientation(adjustedMatrix, orientation);
        }
        return normalizeHeading((float) Math.toDegrees(orientation[0]));
    }

    private int displayRotation() {
        try {
            WindowManager windowManager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
            if (windowManager == null || windowManager.getDefaultDisplay() == null) {
                return Surface.ROTATION_0;
            }
            return windowManager.getDefaultDisplay().getRotation();
        } catch (Exception ignored) {
            return Surface.ROTATION_0;
        }
    }

    private boolean isUserUnlocked() {
        try {
            UserManager userManager = (UserManager) context.getSystemService(Context.USER_SERVICE);
            return userManager == null || userManager.isUserUnlocked();
        } catch (Exception ignored) {
            return true;
        }
    }

    private boolean isKeyguardLocked() {
        try {
            KeyguardManager keyguardManager = (KeyguardManager) context.getSystemService(Context.KEYGUARD_SERVICE);
            return keyguardManager != null && keyguardManager.isKeyguardLocked();
        } catch (Exception ignored) {
            return false;
        }
    }

    private ActionResult scheduleScreenshotChord() {
        if (!isUserUnlocked()) {
            return new ActionResult("native-inputmanager", 2, "user_locked");
        }
        if (screenshoting) {
            return new ActionResult("native-inputmanager", 1, "screenshot_already_running");
        }
        screenshoting = true;
        final int chordDelayMs = isKeyguardLocked() ? SCREENSHOT_KEYGUARD_DELAY_MS : SCREENSHOT_CHORD_DELAY_MS;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    long downTime = SystemClock.uptimeMillis();
                    injectKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_DOWN, 0, downTime, downTime, true);
                    injectKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MENU, 0, downTime, downTime, true);
                    sleep(chordDelayMs);
                    long upTime = SystemClock.uptimeMillis();
                    injectKeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.FLAG_CANCELED, downTime, upTime, true);
                    injectKeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MENU, KeyEvent.FLAG_CANCELED, downTime, upTime, true);
                } catch (Exception ignored) {
                } finally {
                    screenshoting = false;
                }
            }
        }, "SmartisaxScreenshotChord").start();
        return new ActionResult("native-inputmanager", 0, "screenshot_chord_scheduled delay_ms=" + chordDelayMs);
    }

    private ActionResult lockScreen() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                sleep(LOCK_SCREEN_DELAY_MS);
                ActionResult nativePower = goToSleepForLockScreen();
                if (nativePower.exitCode == 0) {
                    return;
                }
                try {
                    long downTime = SystemClock.uptimeMillis();
                    injectKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_POWER, 0, downTime, downTime, true);
                    sleep(80);
                    injectKeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_POWER, 0, downTime, SystemClock.uptimeMillis(), true);
                } catch (Exception ignored) {
                    rootCommandRunner.execute("input keyevent 26");
                }
            }
        }, "SmartisaxLockScreen").start();
        return new ActionResult("native-power", 0, "lock_screen_scheduled delay_ms=" + LOCK_SCREEN_DELAY_MS);
    }

    private ActionResult goToSleepForLockScreen() {
        try {
            PowerManager powerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            if (powerManager == null) {
                throw new IllegalStateException("power_manager_unavailable");
            }
            Method method = method(powerManager.getClass(), "goToSleep", long.class, int.class, int.class);
            method.invoke(powerManager, SystemClock.uptimeMillis(), 8, 0);
            return new ActionResult("native-power", 0, "lock_screen=go_to_sleep");
        } catch (Exception e) {
            return new ActionResult("native-power", 125, e.toString());
        }
    }

    private void injectKeyEvent(
            int action,
            int code,
            int flags,
            long downTime,
            long eventTime,
            boolean applyDefaultFlags) throws Exception {
        int finalFlags = flags;
        int repeatCount = (finalFlags & KeyEvent.FLAG_LONG_PRESS) != 0 ? 1 : 0;
        if (applyDefaultFlags) {
            finalFlags |= KeyEvent.FLAG_FROM_SYSTEM | KeyEvent.FLAG_VIRTUAL_HARD_KEY;
        }
        KeyEvent event = new KeyEvent(
                downTime,
                eventTime,
                action,
                code,
                repeatCount,
                0,
                0,
                0,
                finalFlags,
                InputDevice.SOURCE_KEYBOARD);
        injectInputEvent(event);
    }

    private void injectInputEvent(InputEvent event) throws Exception {
        Class<?> inputManagerClass = Class.forName("android.hardware.input.InputManager");
        Method getInstance = inputManagerClass.getDeclaredMethod("getInstance");
        Object manager = getInstance.invoke(null);
        Method inject = inputManagerClass.getDeclaredMethod("injectInputEvent", InputEvent.class, int.class);
        inject.setAccessible(true);
        inject.invoke(manager, event, INPUT_INJECT_MODE_ASYNC);
    }

    private static Method method(Class<?> targetClass, String name, Class<?>... parameterTypes) throws Exception {
        Method method;
        try {
            method = targetClass.getMethod(name, parameterTypes);
        } catch (NoSuchMethodException e) {
            method = targetClass.getDeclaredMethod(name, parameterTypes);
        }
        method.setAccessible(true);
        return method;
    }

    private String portalStatusJson(String action) {
        DevicePortalService.PortalSnapshot snapshot = DevicePortalService.snapshot();
        JSONObject json = new JSONObject();
        try {
            json.put("ok", true);
            json.put("action", action);
            json.put("running", snapshot.running);
            json.put("ip", snapshot.ip);
            json.put("port", snapshot.port);
            json.put("url", snapshot.url);
            json.put("pairingCode", snapshot.pairingCode);
            json.put("successfulPairs", snapshot.successfulPairs);
            json.put("startedAtMs", snapshot.startedAtMs);
            json.put("lastPairAtMs", snapshot.lastPairAtMs);
            json.put("startReason", snapshot.startReason);
            json.put("autoStartEnabled", DevicePortalService.isAutoStartEnabled(context));
            json.put("error", snapshot.error);
        } catch (JSONException ignored) {
        }
        return json.toString();
    }

    private String systemThemeJson(boolean ok, String actionOrError) {
        JSONObject json = new JSONObject();
        try {
            UiModeManager uiModeManager = (UiModeManager) context.getSystemService(Context.UI_MODE_SERVICE);
            int nightMode = uiModeManager == null ? -1 : uiModeManager.getNightMode();
            json.put("ok", ok);
            json.put("backend", "ui_mode_manager");
            json.put("mode", currentThemeMode());
            json.put("nightMode", nightMode);
            if (ok) {
                json.put("action", actionOrError);
            } else {
                json.put("error", actionOrError);
            }
        } catch (JSONException ignored) {
        }
        return json.toString();
    }

    private String currentThemeMode() {
        int current = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return current == Configuration.UI_MODE_NIGHT_YES ? "dark" : "light";
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static float normalizeHeading(float value) {
        float normalized = value % 360f;
        return normalized < 0f ? normalized + 360f : normalized;
    }

    private static float shortestHeadingDelta(float from, float to) {
        float delta = (to - from + 540f) % 360f - 180f;
        return delta == -180f ? 180f : delta;
    }

    private static final class ActionResult {
        final String backend;
        final int exitCode;
        final String output;

        ActionResult(String backend, int exitCode, String output) {
            this.backend = backend;
            this.exitCode = exitCode;
            this.output = output == null ? "" : output;
        }
    }

}
