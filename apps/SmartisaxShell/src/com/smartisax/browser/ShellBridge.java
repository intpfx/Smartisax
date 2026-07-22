package com.smartisax.browser;

import com.smartisax.browser.controls.ControlAction;
import com.smartisax.browser.controls.HeadingController;
import com.smartisax.browser.controls.MomentaryActionGateway;
import com.smartisax.browser.controls.QuickControlsController;
import com.smartisax.browser.controls.ShellJsonAdapter;
import com.smartisax.browser.controls.ThemeController;
import com.smartisax.browser.platform.RootCommandRunner;
import com.smartisax.browser.controls.WirelessAdbController;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.UserManager;
import android.webkit.JavascriptInterface;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.KeyEvent;
import java.lang.reflect.Method;
import org.json.JSONException;
import org.json.JSONObject;

public final class ShellBridge {
    private static final int INPUT_INJECT_MODE_ASYNC = 0;
    private static final int SCREENSHOT_CHORD_DELAY_MS = 600;
    private static final int SCREENSHOT_KEYGUARD_DELAY_MS = 1500;
    private static final int LOCK_SCREEN_DELAY_MS = 120;
    private final Context context;
    private final WirelessAdbController wirelessAdbController;
    private final RootCommandRunner rootCommandRunner;
    private final QuickControlsController quickControlsController;
    private final ThemeController themeController;
    private final HeadingController headingController;
    private volatile boolean screenshoting;

    public ShellBridge(Context context) {
        this.context = context.getApplicationContext();
        this.wirelessAdbController = WirelessAdbController.create(context);
        this.rootCommandRunner = RootCommandRunner.create();
        this.themeController = ThemeController.create(context);
        this.headingController = HeadingController.create(context);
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
        return ShellJsonAdapter.theme(themeController.status());
    }

    @JavascriptInterface
    public String getHeadingStatus() {
        headingController.start();
        return ShellJsonAdapter.heading(headingController.status());
    }

    @JavascriptInterface
    public String setSystemThemeMode(String mode) {
        return ShellJsonAdapter.theme(themeController.setMode(mode));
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
        headingController.start();
    }

    public void stopHeadingProvider() {
        headingController.stop();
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

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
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

}
