package com.smartisax.browser;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.KeyguardManager;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.UiModeManager;
import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.Intent;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.pm.PackageManager;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.content.res.Configuration;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.hardware.display.DisplayManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.UserManager;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.webkit.JavascriptInterface;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.KeyEvent;
import android.view.Surface;
import android.view.WindowManager;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public final class ShellBridge implements SensorEventListener {
    private static final String KP = "/system/bin/kp";
    private static final String ADB_DESCRIPTOR = "android.debug.IAdbManager";
    private static final String CURRENT_WIFI_BSSID_SENTINEL = "__smartisax_current_wifi__";
    private static final int ADB_ALLOW_WIRELESS_DEBUGGING = 4;
    private static final int ADB_DENY_WIRELESS_DEBUGGING = 5;
    private static final int ADB_GET_WIRELESS_PORT = 10;
    private static final float HEADING_SMALL_DELTA_DEGREES = 0.7f;
    private static final float HEADING_NORMAL_SMOOTHING = 0.18f;
    private static final float HEADING_LARGE_DELTA_SMOOTHING = 0.34f;
    private static final Pattern PORT_PATTERN = Pattern.compile("0000([0-9a-fA-F]{4})");
    private static final String[] QUICK_TOGGLE_KEYS = {
            "wifi",
            "mobileData",
            "bluetooth",
            "location",
            "autoBrightness",
            "keepScreenOn",
            "protectEyes",
            "readingMode",
            "hotspot",
            "wirelessTnt",
            "autoRotate",
            "dnd",
            "powerSave",
            "vibrate",
            "mute",
            "flashlight",
            "airplane",
            "recordScreen",
            "screenshot",
            "lockScreen"
    };
    private static final String SETTINGS_PACKAGE = "com.android.settings";
    private static final String SCREEN_RECORDER_PACKAGE = "com.smartisanos.screenrecorder";
    private static final String SCREEN_RECORDER_ACTIVITY = "com.smartisanos.screenrecorder.EmptyActivity";
    private static final String DISPLAY_MANAGER_SERVICE = "display";
    private static final String ROTATION_POLICY_CLASS = "com.android.internal.view.RotationPolicy";
    private static final String STATUSBAR_SWITCH_MOBILE_MODE = "com.smartisanos.statusbar.switch_mobile_mode";
    private static final String STATUSBAR_SWITCH_AIRPLANE_MODE = "com.smartisanos.statusbar.switch_airplane_mode";
    private static final String QUICK_NOTIFICATION_CHANNEL = "smartisax_quick_controls";
    private static final String QUICK_NOTIFICATION_CHANNEL_NAME = "Smartisax 快捷开关";
    private static final String KEEP_SCREEN_ON_NOTIFICATION_TITLE = "屏幕常亮已开启";
    private static final String KEEP_SCREEN_ON_NOTIFICATION_TEXT = "在 Dock 中关闭屏幕常亮可恢复自动熄屏。";
    private static final String READING_MODE_NOTIFICATION_TITLE = "阅读模式已开启";
    private static final String READING_MODE_NOTIFICATION_TEXT = "在 Dock 中关闭阅读模式可恢复正常显示。";
    private static final String SCREEN_OFF_TIMEOUT_BACK_UP = "screen_off_timeout_back_up";
    private static final int FALLBACK_SCREEN_TIMEOUT_VALUE = 30000;
    private static final int WIFI_AP_STATE_ENABLED = 13;
    private static final int NOTIFICATION_KEEP_SCREEN_ON = 790;
    private static final int NOTIFICATION_READING_MODE = 791;
    private static final int INPUT_INJECT_MODE_ASYNC = 0;
    private static final int SCREENSHOT_CHORD_DELAY_MS = 600;
    private static final int SCREENSHOT_KEYGUARD_DELAY_MS = 1500;
    private static final int LOCK_SCREEN_DELAY_MS = 120;
    private final Context context;
    private final SensorManager sensorManager;
    private final Handler sensorHandler;
    private final Object headingLock = new Object();
    private final Object torchLock = new Object();
    private Sensor headingSensor;
    private boolean headingActive;
    private String headingSource = "";
    private float headingDegrees = Float.NaN;
    private float rawHeadingDegrees = Float.NaN;
    private int headingAccuracy = SensorManager.SENSOR_STATUS_UNRELIABLE;
    private long headingUpdatedAtMs;
    private int headingSamples;
    private boolean torchCallbackRegistered;
    private boolean torchAvailable;
    private boolean torchEnabled;
    private String torchCameraId = "";
    private volatile boolean screenshoting;

    private static final String STATUS_SCRIPT =
            "echo enabled=$(settings get global adb_wifi_enabled 2>/dev/null); "
                    + "echo ip=$(ip -o -4 addr show wlan0 2>/dev/null | awk '{print $4}' | cut -d/ -f1 | head -n1); "
                    + "echo bssid=$(cmd wifi status 2>/dev/null | sed -n 's/.*BSSID: \\([^,]*\\).*/\\1/p' | head -n1); "
                    + "echo raw=$(service call adb 10 2>/dev/null)";

    public ShellBridge(Context context) {
        this.context = context.getApplicationContext();
        this.sensorManager = (SensorManager) this.context.getSystemService(Context.SENSOR_SERVICE);
        this.sensorHandler = new Handler(Looper.getMainLooper());
    }

    @JavascriptInterface
    public String getWirelessAdbStatus() {
        return statusJson(null);
    }

    @JavascriptInterface
    public String enableWirelessAdb() {
        ActionResult result = tryEnablePrivileged(CURRENT_WIFI_BSSID_SENTINEL);
        if (result.exitCode != 0) {
            ActionResult privileged = result;
            ActionResult root = runRootAction(
                    "bssid=$(cmd wifi status 2>/dev/null | sed -n 's/.*BSSID: \\([^,]*\\).*/\\1/p' | head -n1); "
                            + "if [ -z \"$bssid\" ]; then echo error=no_wifi_bssid; exit 2; fi; "
                            + "service call adb 4 i32 1 s16 \"$bssid\" >/dev/null; "
                            + "settings put global adb_wifi_enabled 1; "
                            + "sleep 3; "
                            + "echo enabled_bssid=$bssid");
            result = new ActionResult(
                    root.backend,
                    root.exitCode,
                    "privileged[" + privileged.exitCode + "] " + privileged.output
                            + "\nroot[" + root.exitCode + "] " + root.output);
        }
        return statusJson(result);
    }

    @JavascriptInterface
    public String disableWirelessAdb() {
        ActionResult result = tryDisablePrivileged();
        if (result.exitCode != 0) {
            ActionResult privileged = result;
            ActionResult root = runRootAction(
                    "service call adb 5 >/dev/null 2>&1 || true; "
                            + "settings put global adb_wifi_enabled 0; "
                            + "sleep 1; "
                            + "echo disabled=1");
            result = new ActionResult(
                    root.backend,
                    root.exitCode,
                    "privileged[" + privileged.exitCode + "] " + privileged.output
                            + "\nroot[" + root.exitCode + "] " + root.output);
        }
        return statusJson(result);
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
        return quickToggleStatusJson("", null);
    }

    @JavascriptInterface
    public String toggleQuickControl(String key) {
        String cleanKey = key == null ? "" : key.trim();
        ActionResult result = performQuickToggle(cleanKey);
        return quickToggleStatusJson(cleanKey, result);
    }

    @JavascriptInterface
    public String setQuickBrightness(String rawValue) {
        ActionResult result;
        try {
            int value = clampInt(Integer.parseInt(rawValue == null ? "" : rawValue.trim()), 1, 255);
            setBrightnessLevel(value);
            result = new ActionResult("native-settings", 0, "brightness=" + value);
        } catch (Exception e) {
            result = new ActionResult("native-settings", 125, e.toString());
        }
        return quickToggleStatusJson("brightness", result);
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

    private String quickToggleStatusJson(String actionKey, ActionResult actionResult) {
        JSONObject json = new JSONObject();
        try {
            json.put("ok", actionResult == null || actionResult.exitCode == 0);
            json.put("actionKey", actionKey == null ? "" : actionKey);
            json.put("backend", actionResult == null ? "native-settings" : actionResult.backend);
            json.put("actionExit", actionResult == null ? JSONObject.NULL : actionResult.exitCode);
            json.put("action", actionResult == null ? "" : trimForUi(actionResult.output));
            json.put("brightness", brightnessJson());
            JSONArray toggles = new JSONArray();
            for (String key : QUICK_TOGGLE_KEYS) {
                toggles.put(quickToggleJson(key));
            }
            json.put("toggles", toggles);
        } catch (JSONException ignored) {
        }
        return json.toString();
    }

    private JSONObject quickToggleJson(String key) {
        JSONObject json = new JSONObject();
        try {
            QuickToggleState state = quickToggleState(key);
            json.put("key", key);
            json.put("enabled", state.enabled);
            json.put("available", state.available);
            json.put("momentary", isMomentaryQuickToggle(key));
            json.put("detail", state.detail);
            json.put("error", state.error);
        } catch (JSONException ignored) {
        }
        return json;
    }

    private QuickToggleState quickToggleState(String key) {
        try {
            if ("wifi".equals(key)) {
                return QuickToggleState.available(isWifiEnabled(), currentWifiLabel());
            }
            if ("mobileData".equals(key)) {
                boolean airplane = isAirplaneModeOn();
                return QuickToggleState.available(isMobileDataEnabled() && !airplane, airplane ? "airplane_mode_on" : "");
            }
            if ("bluetooth".equals(key)) {
                return QuickToggleState.available(isBluetoothEnabled(), "");
            }
            if ("location".equals(key)) {
                return QuickToggleState.available(Settings.Secure.getInt(context.getContentResolver(), "location_mode", 0) != 0, "");
            }
            if ("autoBrightness".equals(key)) {
                return QuickToggleState.available(isAutoBrightnessEnabled(), "");
            }
            if ("keepScreenOn".equals(key)) {
                return QuickToggleState.available(isKeepScreenOnEnabled(), "");
            }
            if ("protectEyes".equals(key)) {
                return QuickToggleState.available(Settings.Global.getInt(context.getContentResolver(), "protect_eyes_enable", 0) == 1, "");
            }
            if ("readingMode".equals(key)) {
                return QuickToggleState.available(Settings.Global.getInt(context.getContentResolver(), "read_mode_enable", 0) == 1, "");
            }
            if ("hotspot".equals(key)) {
                return QuickToggleState.available(isHotspotEnabled(), isAirplaneModeOn() ? "airplane_mode_on" : "");
            }
            if ("wirelessTnt".equals(key)) {
                String castName = Settings.Global.getString(context.getContentResolver(), "custom_key_wireless_cast_name");
                boolean enabled = Settings.Global.getInt(context.getContentResolver(), "wifi_display_on", 0) == 1 && isWifiEnabled();
                return QuickToggleState.available(enabled, castName == null ? "" : castName);
            }
            if ("autoRotate".equals(key)) {
                return QuickToggleState.available(isAutoRotateEnabled(), "");
            }
            if ("dnd".equals(key)) {
                return QuickToggleState.available(Settings.Secure.getInt(context.getContentResolver(), "NoDisturbOn", 0) == 1, "");
            }
            if ("powerSave".equals(key)) {
                return QuickToggleState.available(isPowerSaveEnabled(), "");
            }
            if ("vibrate".equals(key)) {
                return QuickToggleState.available(Settings.Global.getInt(context.getContentResolver(), "global_vibration_enabled", 0) == 1, "");
            }
            if ("mute".equals(key)) {
                return QuickToggleState.available(isSettingEnabledBoth("volume_panel_mute_enable"), "");
            }
            if ("flashlight".equals(key)) {
                ensureTorchCallback();
                synchronized (torchLock) {
                    return new QuickToggleState(torchEnabled, torchAvailable, "");
                }
            }
            if ("airplane".equals(key)) {
                return QuickToggleState.available(isAirplaneModeOn(), "");
            }
            if ("recordScreen".equals(key)) {
                boolean running = Settings.Global.getInt(context.getContentResolver(), "screen_recorder_status", 0) == 1
                        || Settings.Global.getInt(context.getContentResolver(), "screen_recorder_show_status", 0) == 1;
                return QuickToggleState.available(running, "");
            }
            if ("screenshot".equals(key) || "lockScreen".equals(key)) {
                return QuickToggleState.available(false, "");
            }
            return QuickToggleState.unavailable("unknown_quick_toggle");
        } catch (Exception e) {
            return QuickToggleState.unavailable(e.toString());
        }
    }

    private JSONObject brightnessJson() throws JSONException {
        JSONObject json = new JSONObject();
        json.put("level", brightnessLevel());
        json.put("min", 1);
        json.put("max", 255);
        json.put("auto", isAutoBrightnessEnabled());
        return json;
    }

    private ActionResult performQuickToggle(String key) {
        try {
            if (!isKnownQuickToggle(key)) {
                return new ActionResult("native-settings", 2, "unknown_quick_toggle=" + key);
            }
            if ("screenshot".equals(key)) {
                return scheduleScreenshotChord();
            }
            if ("lockScreen".equals(key)) {
                return lockScreen();
            }
            QuickToggleState current = quickToggleState(key);
            boolean enabled = !current.enabled;
            if ("wifi".equals(key)) {
                return setWifiEnabledQuick(enabled);
            }
            if ("mobileData".equals(key)) {
                return setMobileDataEnabled(enabled);
            }
            if ("bluetooth".equals(key)) {
                return setBluetoothEnabled(enabled);
            }
            if ("location".equals(key)) {
                Settings.Secure.putInt(context.getContentResolver(), "location_mode", enabled ? 3 : 0);
                return new ActionResult("native-settings", 0, "location=" + enabled);
            }
            if ("autoBrightness".equals(key)) {
                setAutoBrightnessEnabled(enabled);
                return new ActionResult("native-settings", 0, "auto_brightness=" + enabled);
            }
            if ("keepScreenOn".equals(key)) {
                setKeepScreenOnEnabled(enabled);
                return new ActionResult("native-settings", 0, "keep_screen_on=" + enabled);
            }
            if ("protectEyes".equals(key)) {
                return setProtectEyesEnabled(enabled);
            }
            if ("readingMode".equals(key)) {
                return setReadingModeEnabled(enabled);
            }
            if ("hotspot".equals(key)) {
                return setHotspotEnabled(enabled);
            }
            if ("wirelessTnt".equals(key)) {
                return setWirelessTntEnabled(enabled);
            }
            if ("autoRotate".equals(key)) {
                return setAutoRotateEnabled(enabled);
            }
            if ("dnd".equals(key)) {
                Settings.Secure.putInt(context.getContentResolver(), "NoDisturbOn", enabled ? 1 : 0);
                context.sendBroadcast(new Intent("com.smartisanos.disturbbutton.update"));
                return new ActionResult("native-settings", 0, "dnd=" + enabled);
            }
            if ("powerSave".equals(key)) {
                return setPowerSaveEnabled(enabled);
            }
            if ("vibrate".equals(key)) {
                Settings.Global.putInt(context.getContentResolver(), "global_vibration_enabled", enabled ? 1 : 0);
                return new ActionResult("native-settings", 0, "vibrate=" + enabled);
            }
            if ("mute".equals(key)) {
                putSettingBoth("volume_panel_mute_enable", enabled ? 1 : 0);
                return new ActionResult("native-settings", 0, "mute=" + enabled);
            }
            if ("flashlight".equals(key)) {
                return setFlashlightEnabled(enabled);
            }
            if ("airplane".equals(key)) {
                return setAirplaneModeEnabled(enabled);
            }
            if ("recordScreen".equals(key)) {
                return setRecordScreenEnabled(enabled);
            }
            return new ActionResult("native-settings", 2, "unhandled_quick_toggle=" + key);
        } catch (Exception e) {
            return new ActionResult("native-settings", 125, e.toString());
        }
    }

    private boolean isKnownQuickToggle(String key) {
        for (String known : QUICK_TOGGLE_KEYS) {
            if (known.equals(key)) {
                return true;
            }
        }
        return false;
    }

    private boolean isMomentaryQuickToggle(String key) {
        return "screenshot".equals(key) || "lockScreen".equals(key);
    }

    private String currentWifiLabel() {
        try {
            WifiManager wifiManager = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
            if (wifiManager == null) {
                return "";
            }
            WifiInfo info = wifiManager.getConnectionInfo();
            if (info == null || info.getSSID() == null) {
                return "";
            }
            String ssid = info.getSSID().replace("\"", "").trim();
            return "<unknown ssid>".equals(ssid) ? "" : ssid;
        } catch (Exception ignored) {
            return "";
        }
    }

    private boolean isWifiEnabled() {
        WifiManager wifiManager = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
        return wifiManager != null && wifiManager.getWifiState() == WifiManager.WIFI_STATE_ENABLED;
    }

    private ActionResult setWifiEnabledQuick(boolean enabled) {
        WifiManager wifiManager = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
        try {
            if (wifiManager == null) {
                throw new IllegalStateException("wifi_manager_unavailable");
            }
            invokeBoolean(wifiManager, "setWifiEnabled", enabled);
            return new ActionResult("native-wifi", 0, "wifi=" + enabled);
        } catch (Exception nativeError) {
            ActionResult root = runRootAction("svc wifi " + (enabled ? "enable" : "disable"));
            return mergeFallback("native-wifi", nativeError, root);
        }
    }

    private boolean isMobileDataEnabled() {
        try {
            TelephonyManager telephonyManager = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
            if (telephonyManager == null) {
                return Settings.Global.getInt(context.getContentResolver(), "mobile_data", 0) == 1;
            }
            Object result = invokeNoArg(telephonyManager, "isDataEnabled");
            return Boolean.TRUE.equals(result);
        } catch (Exception ignored) {
            return Settings.Global.getInt(context.getContentResolver(), "mobile_data", 0) == 1;
        }
    }

    private ActionResult setMobileDataEnabled(boolean enabled) {
        if (enabled && isAirplaneModeOn()) {
            return new ActionResult("native-telephony", 2, "airplane_mode_on");
        }
        if (isSecureKeyguardLocked()) {
            sendStatusBarSwitchBroadcast(STATUSBAR_SWITCH_MOBILE_MODE, enabled);
            return new ActionResult("native-systemui-broadcast", 0, "mobile_data_keyguard_broadcast=" + enabled);
        }
        try {
            TelephonyManager telephonyManager = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
            if (telephonyManager == null) {
                throw new IllegalStateException("telephony_manager_unavailable");
            }
            invokeBoolean(telephonyManager, "setDataEnabled", enabled);
            return new ActionResult("native-telephony", 0, "mobile_data=" + enabled);
        } catch (Exception nativeError) {
            ActionResult root = runRootAction("svc data " + (enabled ? "enable" : "disable"));
            return mergeFallback("native-telephony", nativeError, root);
        }
    }

    private boolean isBluetoothEnabled() {
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        return adapter != null && adapter.isEnabled();
    }

    private ActionResult setBluetoothEnabled(boolean enabled) {
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            return new ActionResult("native-bluetooth", 2, "bluetooth_adapter_unavailable");
        }
        boolean accepted = enabled ? adapter.enable() : adapter.disable();
        return new ActionResult("native-bluetooth", accepted ? 0 : 1, "bluetooth=" + enabled + " accepted=" + accepted);
    }

    private boolean isAutoBrightnessEnabled() {
        return Settings.System.getInt(context.getContentResolver(), "screen_brightness_mode", 0) == 1
                || Settings.Global.getInt(context.getContentResolver(), "screen_brightness_mode", 0) == 1;
    }

    private void setAutoBrightnessEnabled(boolean enabled) {
        int value = enabled ? 1 : 0;
        Settings.System.putInt(context.getContentResolver(), "screen_brightness_mode", value);
        Settings.Global.putInt(context.getContentResolver(), "screen_brightness_mode", value);
    }

    private boolean isAutoRotateEnabled() {
        try {
            Class<?> policy = Class.forName(ROTATION_POLICY_CLASS);
            Method method = policy.getDeclaredMethod("isRotationLocked", Context.class);
            method.setAccessible(true);
            Object locked = method.invoke(null, context);
            return !Boolean.TRUE.equals(locked);
        } catch (Exception ignored) {
            return Settings.System.getInt(context.getContentResolver(), "accelerometer_rotation", 0) == 1;
        }
    }

    private ActionResult setAutoRotateEnabled(boolean enabled) {
        try {
            Class<?> policy = Class.forName(ROTATION_POLICY_CLASS);
            Method method = policy.getDeclaredMethod("setRotationLock", Context.class, boolean.class);
            method.setAccessible(true);
            method.invoke(null, context, !enabled);
            return new ActionResult("native-rotation-policy", 0, "auto_rotate=" + enabled);
        } catch (Exception nativeError) {
            Settings.System.putInt(context.getContentResolver(), "accelerometer_rotation", enabled ? 1 : 0);
            return new ActionResult("native-settings", 0, "auto_rotate=" + enabled
                    + "\nrotation_policy_fallback=" + nativeError);
        }
    }

    private int brightnessLevel() {
        float value = Settings.System.getFloat(context.getContentResolver(), "screen_brightness_float", 0.45f);
        return clampInt(Math.round(clampFloat(value, 0f, 1f) * 255f), 1, 255);
    }

    private void setBrightnessLevel(int level) throws Exception {
        int clamped = clampInt(level, 1, 255);
        float value = clamped / 255f;
        Settings.System.putFloat(context.getContentResolver(), "screen_brightness_float", value);
        try {
            DisplayManager displayManager = (DisplayManager) context.getSystemService(DISPLAY_MANAGER_SERVICE);
            if (displayManager != null) {
                Method method = displayManager.getClass().getDeclaredMethod("setTemporaryBrightness", float.class);
                method.setAccessible(true);
                method.invoke(displayManager, value);
            }
        } catch (Exception ignored) {
            // Persisting screen_brightness_float is the source of truth.
        }
    }

    private boolean isHotspotEnabled() {
        try {
            WifiManager wifiManager = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
            if (wifiManager == null) {
                return false;
            }
            Object state = invokeNoArg(wifiManager, "getWifiApState");
            return state instanceof Integer && ((Integer) state) == WIFI_AP_STATE_ENABLED;
        } catch (Exception ignored) {
            return false;
        }
    }

    private ActionResult setHotspotEnabled(boolean enabled) {
        if (enabled && isAirplaneModeOn()) {
            return new ActionResult("native-wifi", 2, "airplane_mode_on");
        }
        try {
            WifiManager wifiManager = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
            if (wifiManager == null) {
                throw new IllegalStateException("wifi_manager_unavailable");
            }
            if (enabled) {
                Method method = method(wifiManager.getClass(), "startTetheredHotspot", Class.forName("android.net.TetheringManager$StartTetheringCallback"));
                method.invoke(wifiManager, new Object[]{null});
            } else {
                invokeNoArg(wifiManager, "stopSoftAp");
            }
            return new ActionResult("native-wifi", 0, "hotspot=" + enabled);
        } catch (Exception nativeError) {
            return new ActionResult("native-wifi", 125, nativeError.toString());
        }
    }

    private ActionResult setProtectEyesEnabled(boolean enabled) {
        Intent intent = new Intent("com.smartisanos.action.PROTECT_EYES_TIMER");
        intent.setComponent(new ComponentName(SETTINGS_PACKAGE, "com.android.settings.eyesprotection.EyesProtectionService"));
        intent.putExtra("openEyesProtectFeature", true);
        intent.putExtra("timer_type", enabled ? 1 : 2);
        context.startService(intent);
        return new ActionResult("native-settings-service", 0, "protect_eyes=" + enabled);
    }

    private ActionResult setReadingModeEnabled(boolean enabled) {
        ContentResolver resolver = context.getContentResolver();
        Settings.Global.putInt(resolver, "read_mode_enable", enabled ? 1 : 0);
        try {
            resolver.call(Uri.parse("content://com.android.settings.apiprovider"), "setReadMode", enabled ? "true" : "false", null);
        } catch (Exception ignored) {
        }
        if (enabled) {
            Settings.Secure.putInt(resolver, "accessibility_display_inversion_enabled", 0);
            showQuickNotification(
                    NOTIFICATION_READING_MODE,
                    READING_MODE_NOTIFICATION_TITLE,
                    READING_MODE_NOTIFICATION_TEXT);
        } else {
            cancelQuickNotification(NOTIFICATION_READING_MODE);
        }
        return new ActionResult("native-settings", 0, "reading_mode=" + enabled);
    }

    private boolean isKeepScreenOnEnabled() {
        ContentResolver resolver = context.getContentResolver();
        return Settings.Global.getInt(resolver, "stay_on_alltime", 0) == 1
                || Settings.System.getInt(resolver, "screen_off_timeout", 0) == Integer.MAX_VALUE;
    }

    private void setKeepScreenOnEnabled(boolean enabled) {
        ContentResolver resolver = context.getContentResolver();
        if (enabled) {
            int timeout = Settings.System.getInt(resolver, "screen_off_timeout", FALLBACK_SCREEN_TIMEOUT_VALUE);
            if (timeout > 0 && timeout != Integer.MAX_VALUE) {
                Settings.Secure.putInt(resolver, SCREEN_OFF_TIMEOUT_BACK_UP, timeout);
            }
            Settings.Global.putInt(resolver, "stay_on_alltime", 1);
            showQuickNotification(
                    NOTIFICATION_KEEP_SCREEN_ON,
                    KEEP_SCREEN_ON_NOTIFICATION_TITLE,
                    KEEP_SCREEN_ON_NOTIFICATION_TEXT);
            return;
        }
        Settings.Global.putInt(resolver, "stay_on_alltime", 0);
        int currentTimeout = Settings.System.getInt(resolver, "screen_off_timeout", 0);
        if (currentTimeout == Integer.MAX_VALUE) {
            int backup = Settings.Secure.getInt(resolver, SCREEN_OFF_TIMEOUT_BACK_UP, FALLBACK_SCREEN_TIMEOUT_VALUE);
            Settings.System.putInt(resolver, "screen_off_timeout", backup);
        }
        cancelQuickNotification(NOTIFICATION_KEEP_SCREEN_ON);
        try {
            PowerManager powerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            if (powerManager != null) {
                method(powerManager.getClass(), "userActivity", long.class, boolean.class)
                        .invoke(powerManager, SystemClock.uptimeMillis(), false);
            }
        } catch (Exception ignored) {
        }
    }

    private void showQuickNotification(int id, String title, String text) {
        try {
            NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager == null) {
                return;
            }
            NotificationChannel channel = new NotificationChannel(
                    QUICK_NOTIFICATION_CHANNEL,
                    QUICK_NOTIFICATION_CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_LOW);
            channel.setShowBadge(false);
            manager.createNotificationChannel(channel);
            Intent intent = new Intent(context, ShellActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent pendingIntent = PendingIntent.getActivity(
                    context,
                    id,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification notification = new Notification.Builder(context, QUICK_NOTIFICATION_CHANNEL)
                    .setContentTitle(title)
                    .setContentText(text)
                    .setSmallIcon(context.getApplicationInfo().icon)
                    .setContentIntent(pendingIntent)
                    .setShowWhen(false)
                    .setAutoCancel(false)
                    .setOngoing(true)
                    .build();
            manager.notify(id, notification);
        } catch (Exception ignored) {
        }
    }

    private void cancelQuickNotification(int id) {
        try {
            NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager != null) {
                manager.cancel(id);
            }
        } catch (Exception ignored) {
        }
    }

    private ActionResult setWirelessTntEnabled(boolean enabled) {
        ContentResolver resolver = context.getContentResolver();
        if (enabled) {
            Intent intent = new Intent();
            intent.setClassName(SETTINGS_PACKAGE, "com.android.settings.wfd.WifiDisplaySettingsActivity");
            intent.addCategory(Intent.CATEGORY_DEFAULT);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            Settings.Global.putInt(resolver, "wifi_display_on", 1);
            return new ActionResult("native-settings-activity", 0, "wireless_tnt_settings_opened");
        }
        try {
            DisplayManager displayManager = (DisplayManager) context.getSystemService(DISPLAY_MANAGER_SERVICE);
            if (displayManager != null) {
                invokeNoArg(displayManager, "disconnectWifiDisplay");
            }
        } catch (Exception ignored) {
        }
        Settings.Global.putString(resolver, "custom_key_wireless_cast_name", null);
        Settings.Global.putInt(resolver, "wifi_display_on", 0);
        return new ActionResult("native-settings", 0, "wireless_tnt=false");
    }

    private boolean isPowerSaveEnabled() {
        ContentResolver resolver = context.getContentResolver();
        return Settings.Global.getInt(resolver, "low_power", 0) == 1
                || Settings.System.getInt(resolver, "low_power", 0) == 1
                || Settings.Global.getInt(resolver, "feature_phone_mode", 0) == 1
                || Settings.System.getInt(resolver, "feature_phone_mode", 0) == 1;
    }

    private ActionResult setPowerSaveEnabled(boolean enabled) {
        try {
            PowerManager powerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            if (powerManager == null) {
                throw new IllegalStateException("power_manager_unavailable");
            }
            Method method = method(powerManager.getClass(), "setPowerSaveModeEnabled", boolean.class);
            method.invoke(powerManager, enabled);
            putPowerSaveSettings(enabled);
            return new ActionResult("native-power", 0, "power_save=" + enabled);
        } catch (Exception nativeError) {
            ActionResult root = runRootAction(
                    "cmd power set-mode " + (enabled ? "1" : "0") + " >/dev/null 2>&1 || true; "
                            + "settings put global low_power " + (enabled ? "1" : "0") + "; "
                            + "settings put global feature_phone_mode 0; "
                            + "settings put system low_power " + (enabled ? "1" : "0") + "; "
                            + "settings put system feature_phone_mode 0");
            if (root.exitCode == 0) {
                putPowerSaveSettings(enabled);
            }
            return mergeFallback("native-power", nativeError, root);
        }
    }

    private void putPowerSaveSettings(boolean enabled) {
        ContentResolver resolver = context.getContentResolver();
        Settings.Global.putInt(resolver, "low_power", enabled ? 1 : 0);
        Settings.System.putInt(resolver, "low_power", enabled ? 1 : 0);
        Settings.Global.putInt(resolver, "feature_phone_mode", 0);
        Settings.System.putInt(resolver, "feature_phone_mode", 0);
    }

    private boolean isSettingEnabledBoth(String key) {
        return Settings.Global.getInt(context.getContentResolver(), key, 0) == 1
                || Settings.System.getInt(context.getContentResolver(), key, 0) == 1;
    }

    private void putSettingBoth(String key, int value) {
        Settings.Global.putInt(context.getContentResolver(), key, value);
        Settings.System.putInt(context.getContentResolver(), key, value);
    }

    private ActionResult setFlashlightEnabled(boolean enabled) {
        try {
            ensureTorchCallback();
            String cameraId;
            synchronized (torchLock) {
                cameraId = torchCameraId;
            }
            if (cameraId.length() == 0) {
                throw new IllegalStateException("torch_camera_unavailable");
            }
            CameraManager cameraManager = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
            if (cameraManager == null) {
                throw new IllegalStateException("camera_manager_unavailable");
            }
            cameraManager.setTorchMode(cameraId, enabled);
            synchronized (torchLock) {
                torchEnabled = enabled;
                torchAvailable = true;
            }
            putSettingBoth("torch_state", enabled ? 1 : 0);
            return new ActionResult("native-camera", 0, "flashlight=" + enabled);
        } catch (Exception e) {
            return new ActionResult("native-camera", 125, e.toString());
        }
    }

    private void ensureTorchCallback() {
        synchronized (torchLock) {
            if (torchCallbackRegistered) {
                return;
            }
            torchCallbackRegistered = true;
        }
        try {
            final CameraManager cameraManager = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
            if (cameraManager == null) {
                synchronized (torchLock) {
                    torchAvailable = false;
                }
                return;
            }
            final String cameraId = findTorchCameraId(cameraManager);
            synchronized (torchLock) {
                torchCameraId = cameraId == null ? "" : cameraId;
                torchAvailable = torchCameraId.length() > 0;
                torchEnabled = isSettingEnabledBoth("torch_state");
            }
            if (cameraId != null) {
                cameraManager.registerTorchCallback(new CameraManager.TorchCallback() {
                    @Override
                    public void onTorchModeUnavailable(String changedCameraId) {
                        if (!cameraId.equals(changedCameraId)) {
                            return;
                        }
                        synchronized (torchLock) {
                            torchAvailable = false;
                            torchEnabled = false;
                        }
                    }

                    @Override
                    public void onTorchModeChanged(String changedCameraId, boolean enabled) {
                        if (!cameraId.equals(changedCameraId)) {
                            return;
                        }
                        synchronized (torchLock) {
                            torchAvailable = true;
                            torchEnabled = enabled;
                        }
                    }
                }, sensorHandler);
            }
        } catch (Exception e) {
            synchronized (torchLock) {
                torchAvailable = false;
                torchEnabled = false;
            }
        }
    }

    private String findTorchCameraId(CameraManager cameraManager) throws Exception {
        String[] ids = cameraManager.getCameraIdList();
        for (String id : ids) {
            CameraCharacteristics characteristics = cameraManager.getCameraCharacteristics(id);
            Boolean flash = characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
            Integer facing = characteristics.get(CameraCharacteristics.LENS_FACING);
            if (Boolean.TRUE.equals(flash)
                    && facing != null
                    && facing == CameraCharacteristics.LENS_FACING_BACK) {
                return id;
            }
        }
        return null;
    }

    private boolean isAirplaneModeOn() {
        return Settings.Global.getInt(context.getContentResolver(), "airplane_mode_on", 0) == 1;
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

    private boolean isSecureKeyguardLocked() {
        try {
            KeyguardManager keyguardManager = (KeyguardManager) context.getSystemService(Context.KEYGUARD_SERVICE);
            return keyguardManager != null && keyguardManager.isKeyguardLocked() && keyguardManager.isKeyguardSecure();
        } catch (Exception ignored) {
            return false;
        }
    }

    private void sendStatusBarSwitchBroadcast(String action, boolean enabled) {
        Intent intent = new Intent(action);
        intent.putExtra("state", enabled);
        context.sendBroadcast(intent);
    }

    private ActionResult setAirplaneModeEnabled(boolean enabled) {
        if (isSecureKeyguardLocked()) {
            sendStatusBarSwitchBroadcast(STATUSBAR_SWITCH_AIRPLANE_MODE, enabled);
            return new ActionResult("native-systemui-broadcast", 0, "airplane_keyguard_broadcast=" + enabled);
        }
        try {
            ConnectivityManager manager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (manager == null) {
                throw new IllegalStateException("connectivity_manager_unavailable");
            }
            invokeBoolean(manager, "setAirplaneMode", enabled);
            return new ActionResult("native-connectivity", 0, "airplane=" + enabled);
        } catch (Exception nativeError) {
            ContentResolver resolver = context.getContentResolver();
            Settings.Global.putInt(resolver, "airplane_mode_on", enabled ? 1 : 0);
            Intent intent = new Intent(Intent.ACTION_AIRPLANE_MODE_CHANGED);
            intent.putExtra("state", enabled);
            context.sendBroadcast(intent);
            return new ActionResult("native-settings", 0, "airplane=" + enabled
                    + "\nconnectivity_fallback=" + nativeError);
        }
    }

    private ActionResult setRecordScreenEnabled(boolean enabled) {
        if (!isUserUnlocked()) {
            return new ActionResult("native-activity", 2, "user_locked");
        }
        if (!isPackageInstalled(SCREEN_RECORDER_PACKAGE)) {
            return new ActionResult("native-activity", 2, "screen_recorder_not_installed");
        }
        if (Settings.Global.getInt(context.getContentResolver(), "screen_recorder_status", 0) == 1) {
            return new ActionResult("native-activity", 0, "screen_recorder_already_running");
        }
        if (Settings.Global.getInt(context.getContentResolver(), "screen_recorder_show_in_ext", 0) == 1) {
            return new ActionResult("native-activity", 2, "screen_recorder_external_mode");
        }
        Intent intent = new Intent();
        intent.setComponent(new ComponentName(SCREEN_RECORDER_PACKAGE, SCREEN_RECORDER_ACTIVITY));
        intent.putExtra("show", enabled);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
        return new ActionResult("native-activity", 0, "record_screen=" + enabled);
    }

    private boolean isPackageInstalled(String packageName) {
        try {
            context.getPackageManager().getPackageInfo(packageName, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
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
                    runRootAction("input keyevent 26");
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

    private static Object invokeNoArg(Object target, String methodName) throws Exception {
        Method method = method(target.getClass(), methodName);
        return method.invoke(target);
    }

    private static void invokeBoolean(Object target, String methodName, boolean value) throws Exception {
        Method method = method(target.getClass(), methodName, boolean.class);
        method.invoke(target, value);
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

    private static ActionResult mergeFallback(String backend, Exception nativeError, ActionResult root) {
        return new ActionResult(
                root.backend,
                root.exitCode,
                backend + "[125] " + nativeError
                        + "\nroot[" + root.exitCode + "] " + root.output);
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

    private String statusJson(ActionResult actionResult) {
        Status privilegedStatus = privilegedStatus();
        Status status = privilegedStatus;
        if (!privilegedStatus.ok) {
            Status rootStatus = rootStatus();
            status = new Status(
                    rootStatus.ok,
                    rootStatus.backend,
                    rootStatus.exitCode,
                    rootStatus.enabled,
                    rootStatus.ip,
                    rootStatus.bssid,
                    rootStatus.port,
                    rootStatus.rawPort,
                    "privileged[" + privilegedStatus.exitCode + "] " + privilegedStatus.log
                            + "\nroot[" + rootStatus.exitCode + "] " + rootStatus.log);
        }
        boolean active = status.enabled && status.port > 0 && status.ip.length() > 0;

        JSONObject json = new JSONObject();
        try {
            json.put("ok", status.ok);
            json.put("backend", status.backend);
            json.put("enabled", status.enabled);
            json.put("active", active);
            json.put("ip", status.ip);
            json.put("bssid", status.bssid);
            json.put("port", status.port);
            json.put("connect", active ? status.ip + ":" + status.port : "");
            json.put("rawPort", status.rawPort);
            json.put("statusExit", status.exitCode);
            json.put("actionExit", actionResult == null ? JSONObject.NULL : actionResult.exitCode);
            json.put("actionBackend", actionResult == null ? "" : actionResult.backend);
            json.put("action", actionResult == null ? "" : trimForUi(actionResult.output));
            json.put("log", trimForUi(status.log));
        } catch (JSONException ignored) {
        }
        return json.toString();
    }

    private Status privilegedStatus() {
        try {
            boolean enabled = Settings.Global.getInt(
                    context.getContentResolver(), "adb_wifi_enabled", 0) == 1;
            int port = getAdbWirelessPortPrivileged();
            String ip = wlanIpv4();
            String bssid = currentBssid();
            return new Status(true, "privileged", 0, enabled, ip, bssid, port, "direct", "");
        } catch (Exception e) {
            return new Status(false, "privileged", 125, false, "", "", 0, "", e.toString());
        }
    }

    private Status rootStatus() {
        ActionResult status = runRootAction(STATUS_SCRIPT);
        String enabled = valueFor(status.output, "enabled");
        String ip = valueFor(status.output, "ip");
        String bssid = valueFor(status.output, "bssid");
        String raw = valueFor(status.output, "raw");
        int port = parsePort(raw);
        return new Status(
                status.exitCode == 0,
                "root",
                status.exitCode,
                "1".equals(enabled),
                ip,
                bssid,
                port,
                raw,
                status.output);
    }

    private ActionResult tryEnablePrivileged(String bssid) {
        if (bssid.length() == 0) {
            return new ActionResult("privileged", 2, "missing wifi bssid");
        }
        try {
            allowWirelessDebugging(true, bssid);
            Settings.Global.putInt(context.getContentResolver(), "adb_wifi_enabled", 1);
            sleep(3000);
            return new ActionResult("privileged", 0, "enabled_bssid=" + bssid + " port=" + getAdbWirelessPortPrivileged());
        } catch (Exception e) {
            return new ActionResult("privileged", 125, e.toString());
        }
    }

    private ActionResult tryDisablePrivileged() {
        try {
            denyWirelessDebugging();
            Settings.Global.putInt(context.getContentResolver(), "adb_wifi_enabled", 0);
            sleep(1000);
            return new ActionResult("privileged", 0, "disabled=1");
        } catch (Exception e) {
            return new ActionResult("privileged", 125, e.toString());
        }
    }

    private int getAdbWirelessPortPrivileged() throws Exception {
        IBinder binder = adbBinder();
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(ADB_DESCRIPTOR);
            binder.transact(ADB_GET_WIRELESS_PORT, data, reply, 0);
            reply.readException();
            return reply.readInt();
        } finally {
            reply.recycle();
            data.recycle();
        }
    }

    private void allowWirelessDebugging(boolean alwaysAllow, String bssid) throws Exception {
        IBinder binder = adbBinder();
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(ADB_DESCRIPTOR);
            data.writeInt(alwaysAllow ? 1 : 0);
            data.writeString(bssid);
            binder.transact(ADB_ALLOW_WIRELESS_DEBUGGING, data, reply, 0);
            reply.readException();
        } finally {
            reply.recycle();
            data.recycle();
        }
    }

    private void denyWirelessDebugging() throws Exception {
        IBinder binder = adbBinder();
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(ADB_DESCRIPTOR);
            binder.transact(ADB_DENY_WIRELESS_DEBUGGING, data, reply, 0);
            reply.readException();
        } finally {
            reply.recycle();
            data.recycle();
        }
    }

    private IBinder adbBinder() throws Exception {
        Class<?> serviceManagerClass = Class.forName("android.os.ServiceManager");
        java.lang.reflect.Method getService = serviceManagerClass.getDeclaredMethod("getService", String.class);
        getService.setAccessible(true);
        IBinder binder = (IBinder) getService.invoke(null, "adb");
        if (binder == null) {
            throw new IllegalStateException("adb service not found");
        }
        return binder;
    }

    private String currentBssid() {
        String bssid = bssidFromWifiManager();
        if (bssid.length() > 0) {
            return bssid;
        }
        ActionResult status = runRootAction(
                "cmd wifi status 2>/dev/null | sed -n 's/.*BSSID: \\([^,]*\\).*/bssid=\\1/p' | head -n1");
        return valueFor(status.output, "bssid");
    }

    private String bssidFromWifiManager() {
        try {
            WifiManager wifiManager = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
            if (wifiManager == null) {
                return "";
            }
            WifiInfo info = wifiManager.getConnectionInfo();
            if (info == null || info.getBSSID() == null) {
                return "";
            }
            String bssid = info.getBSSID().trim();
            if (bssid.length() == 0 || "REDACTED_WIFI_MAC".equals(bssid)) {
                return "";
            }
            return bssid;
        } catch (Exception ignored) {
            return "";
        }
    }

    private static String wlanIpv4() {
        try {
            NetworkInterface wlan = NetworkInterface.getByName("wlan0");
            if (wlan == null) {
                return "";
            }
            for (InetAddress address : Collections.list(wlan.getInetAddresses())) {
                if (address instanceof Inet4Address && !address.isLoopbackAddress()) {
                    return address.getHostAddress();
                }
            }
        } catch (Exception ignored) {
        }
        return "";
    }

    private static ActionResult runRootAction(String script) {
        Process process = null;
        try {
            process = new ProcessBuilder(KP, "-c", script).redirectErrorStream(true).start();
            boolean finished = process.waitFor(10, TimeUnit.SECONDS);
            String output = readAll(process.getInputStream());
            if (!finished) {
                process.destroy();
                return new ActionResult("root", 124, output + "\ntimeout");
            }
            return new ActionResult("root", process.exitValue(), output);
        } catch (Exception e) {
            return new ActionResult("root", 125, e.toString());
        } finally {
            if (process != null) {
                process.destroy();
            }
        }
    }

    private static String readAll(InputStream stream) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[2048];
        int read;
        while ((read = stream.read(buffer)) != -1) {
            output.write(buffer, 0, read);
        }
        return new String(output.toByteArray(), StandardCharsets.UTF_8);
    }

    private static String valueFor(String text, String key) {
        String prefix = key + "=";
        String[] lines = text.split("\\r?\\n");
        for (String line : lines) {
            if (line.startsWith(prefix)) {
                return line.substring(prefix.length()).trim();
            }
        }
        return "";
    }

    private static int parsePort(String raw) {
        Matcher matcher = PORT_PATTERN.matcher(raw);
        if (!matcher.find()) {
            return 0;
        }
        try {
            return Integer.parseInt(matcher.group(1), 16);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static String trimForUi(String value) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        if (trimmed.length() <= 1200) {
            return trimmed;
        }
        return trimmed.substring(0, 1200);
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

    private static int clampInt(int value, int min, int max) {
        return Math.min(max, Math.max(min, value));
    }

    private static float clampFloat(float value, float min, float max) {
        return Math.min(max, Math.max(min, value));
    }

    private static final class QuickToggleState {
        final boolean enabled;
        final boolean available;
        final String detail;
        final String error;

        QuickToggleState(boolean enabled, boolean available, String detail) {
            this(enabled, available, detail, "");
        }

        QuickToggleState(boolean enabled, boolean available, String detail, String error) {
            this.enabled = enabled;
            this.available = available;
            this.detail = detail == null ? "" : detail;
            this.error = error == null ? "" : error;
        }

        static QuickToggleState available(boolean enabled, String detail) {
            return new QuickToggleState(enabled, true, detail);
        }

        static QuickToggleState unavailable(String error) {
            return new QuickToggleState(false, false, "", error);
        }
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

    private static final class Status {
        final boolean ok;
        final String backend;
        final int exitCode;
        final boolean enabled;
        final String ip;
        final String bssid;
        final int port;
        final String rawPort;
        final String log;

        Status(
                boolean ok,
                String backend,
                int exitCode,
                boolean enabled,
                String ip,
                String bssid,
                int port,
                String rawPort,
                String log) {
            this.ok = ok;
            this.backend = backend;
            this.exitCode = exitCode;
            this.enabled = enabled;
            this.ip = ip == null ? "" : ip;
            this.bssid = bssid == null ? "" : bssid;
            this.port = port;
            this.rawPort = rawPort == null ? "" : rawPort;
            this.log = log == null ? "" : log;
        }
    }
}
