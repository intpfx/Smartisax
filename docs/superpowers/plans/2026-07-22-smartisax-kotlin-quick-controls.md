# Smartisax Kotlin Quick Controls Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Freeze and migrate the brightness control plus the ordered twenty Smartisax quick controls from `ShellBridge.java` to typed Kotlin controllers and focused Android/Smartisan gateways without changing JavaScript, JSON, timing, platform-private behavior or momentary input actions.

**Architecture:** `ShellBridge` keeps the same three synchronous JavaScript methods and delegates them to a Java-visible Kotlin `QuickControlsController`. Kotlin owns brightness, ordered state aggregation and the eighteen non-momentary platform actions; a narrow Java-created `MomentaryActionGateway` keeps screenshot and lock-screen input code in `ShellBridge` for the later Input/Screen/Bridge slice. `ShellJsonAdapter.quickControls` remains the only JSON serializer, and the reviewed `RootCommandExecutor` is reused rather than copied.

**Tech Stack:** Gradle 8.13, AGP 8.13.2, Kotlin 2.3.21, JDK 21, compileSdk 35, minSdk/targetSdk 30, Robolectric 4.16.1, JUnit 4, Android Settings/System services/hidden APIs, Python unittest.

## Global Constraints

- Work only in `${HOME}/Documents/Smartisax/.worktrees/smartisax-kotlin-platform-controls` on `codex/kotlin-platform-controls`.
- Tested starting commit is `820d51ed863533179f9f715f13edb90e56e809ae`; `main` and `origin/main` remain untouched.
- Approved design: `docs/superpowers/specs/2026-07-21-smartisax-kotlin-native-dock-design.md`.
- Preceding reviewed slice: `docs/superpowers/plans/2026-07-22-smartisax-kotlin-wireless-adb-platform.md`.
- Preserve package `com.smartisax.browser`, versionName `0.7.19`, versionCode `70`, minSdk/targetSdk `30`, manifest, signing identity, WebRTC AAR, generated shell assets and exact four packaged ABIs.
- Preserve all 18 `@JavascriptInterface` methods. `getQuickToggleStatus()`, `toggleQuickControl(String)` and `setQuickBrightness(String)` stay synchronous, public, non-static and String-returning.
- Preserve top-level quick JSON order and semantics: `ok`, `actionKey`, `backend`, nullable `actionExit`, trimmed `action`, `brightness`, `toggles`. Preserve the existing `ShellJsonAdapter` as the only serializer.
- Preserve brightness object `level`, `min=1`, `max=255`, legacy key `auto`; parse trimmed decimal input, clamp 1..255, write `screen_brightness_float=level/255f`, ignore temporary-display reflection failure after the persistent write, and return exit 125 only for parse/persistent-write failure.
- Preserve exact ordered keys: `wifi`, `mobileData`, `bluetooth`, `location`, `autoBrightness`, `keepScreenOn`, `protectEyes`, `readingMode`, `hotspot`, `wirelessTnt`, `autoRotate`, `dnd`, `powerSave`, `vibrate`, `mute`, `flashlight`, `airplane`, `recordScreen`, `screenshot`, `lockScreen`.
- Only `screenshot` and `lockScreen` are momentary. `recordScreen` is not momentary.
- Preserve synchronous action-then-immediate-full-status-requery timing. Do not await asynchronous Android convergence and do not add coroutines/StateFlow.
- Unknown keys return backend `native-settings`, exit `2`, output `unknown_quick_toggle=<trimmed-key>`. Per-tile state exceptions produce unavailable/error state; action exceptions produce exit `125` under the same backend as Java.
- Preserve all exact Settings keys, Smartisan broadcasts/components/provider calls, extras, notification channel/IDs/text, hidden API method names, root scripts, backend strings, exit codes, fallback log composition and ignored boolean write results frozen by Task 1.
- Reuse `com.smartisax.browser.platform.RootCommandExecutor`/`KpRootCommandExecutor`; add a deliberate Java-visible `RootCommandRunner` facade in the same file. Remove Java ownership of `/system/bin/kp`, process creation, output reading, timeout and exit 124/125 mapping. The lock-screen final keyevent fallback calls the shared runner and may retain only a thin `ControlAction` to `ActionResult` adapter.
- Keep screenshot busy state, screenshot key chord, lock-screen thread, `goToSleep`, input injection, timing constants and literal `input keyevent 26` in Java behind `MomentaryActionGateway` until Input/Screen/Bridge. Task 1 characterizes these Java-owned values separately; `QuickControlsContract` owns only the momentary key classification, not momentary implementation literals. Do not migrate Theme, Heading, Agent, Portal, WebRTC, projection or other input/screen code.
- Task 1 introduces an initially unused contract object through genuine RED/GREEN. Task 2 records genuine Python and JVM RED before integration.
- Every task uses a fresh implementation subagent with explicitly selected model `gpt-5.6-sol`; only one implementation subagent writes the shared worktree at a time.
- Each task produces brief/base/log/report/review-package artifacts under `.superpowers/sdd/`. A fresh reviewer separately concludes **Specification compliance** and **Code quality**. Repair and re-review all Critical/Important findings.
- Maintain `.superpowers/sdd/progress.md`; reconcile it with `git log --oneline 820d51e..HEAD` after compaction.
- Stay offline. Do not invoke `adb` or `fastboot` even without arguments; do not run device-facing scripts or perform any physical-device interaction.
- Require at least 50 GiB available before each task and the slice gate:

```bash
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
```

## Frozen Contract Table

| Key | State | Action and exact special contract |
| --- | --- | --- |
| `wifi` | `WifiManager.getWifiState()==WifiManager.WIFI_STATE_ENABLED`; detail is SSID without quotes | reflect `setWifiEnabled`; fallback root `svc wifi enable|disable`; backend/fallback log preserved |
| `mobileData` | Telephony reflection, fallback Global `mobile_data`; disabled while airplane on | enabling in airplane exits 2; secure keyguard broadcasts `com.smartisanos.statusbar.switch_mobile_mode` extra `state`; otherwise reflection then root `svc data enable|disable` |
| `bluetooth` | default adapter enabled | `enable()`/`disable()` accepted maps exit 0/1 |
| `location` | Secure `location_mode != 0` | Secure write `3`/`0` |
| `autoBrightness` | System or Global `screen_brightness_mode == 1` | write both namespaces `1`/`0` |
| `keepScreenOn` | Global `stay_on_alltime==1` or timeout `Integer.MAX_VALUE` | backup timeout to Secure `screen_off_timeout_back_up`; notification 790; restore/cancel and reflect `userActivity` |
| `protectEyes` | Global `protect_eyes_enable` | start `com.android.settings/com.android.settings.eyesprotection.EyesProtectionService`, action `com.smartisanos.action.PROTECT_EYES_TIMER`, extras `openEyesProtectFeature=true`, `timer_type=1|2` |
| `readingMode` | Global `read_mode_enable` | setting; call `content://com.android.settings.apiprovider` method `setReadMode`; disable inversion; notification 791 |
| `hotspot` | reflected `getWifiApState()==13`; airplane detail | enabling in airplane exits 2; reflect `startTetheredHotspot(callbackClass)`/`stopSoftAp`; no root fallback |
| `wirelessTnt` | Global `wifi_display_on==1` and Wi-Fi; cast-name detail | open `com.android.settings.wfd.WifiDisplaySettingsActivity`; disable reflected `disconnectWifiDisplay`, clear cast name |
| `autoRotate` | `RotationPolicy.isRotationLocked`, fallback System `accelerometer_rotation` | reflect `setRotationLock(!enabled)`; fallback setting still exits 0 and includes reflection error |
| `dnd` | Secure `NoDisturbOn` | write and broadcast `com.smartisanos.disturbbutton.update` |
| `powerSave` | Global/System `low_power` or `feature_phone_mode` | reflect `setPowerSaveModeEnabled`; exact root fallback; synchronize four settings and force both feature-phone values to 0 |
| `vibrate` | Global `global_vibration_enabled` | Global write |
| `mute` | Global or System `volume_panel_mute_enable` | write both |
| `flashlight` | cached torch callback state | back-facing flash camera and `setTorchMode`; backend native-camera, exception 125 |
| `airplane` | Global `airplane_mode_on` | secure keyguard broadcast `com.smartisanos.statusbar.switch_airplane_mode`; otherwise Connectivity reflection; fallback setting + `ACTION_AIRPLANE_MODE_CHANGED` |
| `recordScreen` | `screen_recorder_status` or `screen_recorder_show_status` | user/package/external gates; component `com.smartisanos.screenrecorder/.EmptyActivity`, extra `show`; already-running exits 0 |
| `screenshot` | always false/available/momentary | Java gateway keeps user-unlocked/reentry gates, 600/1500 ms VolumeDown+Menu chord and busy cleanup |
| `lockScreen` | always false/available/momentary | Java gateway keeps 120 ms thread, `goToSleep(uptime,8,0)`, Power-key then root `input keyevent 26` fallback |

Notification channel remains `smartisax_quick_controls`, name `Smartisax 快捷开关`, importance low, no badge, ongoing. IDs remain 790 and 791. Reading-mode notification also disables color inversion when enabled. All current backend/output strings are golden-test inputs, not opportunities to rename.

Additional exact platform constants are binding: settings package `com.android.settings`; display service `display`; rotation class `com.android.internal.view.RotationPolicy`; hotspot enabled value `13`; fallback screen timeout `30000`; keep-screen title/text `屏幕常亮已开启` / `在 Dock 中关闭屏幕常亮可恢复自动熄屏。`; reading title/text `阅读模式已开启` / `在 Dock 中关闭阅读模式可恢复正常显示。`; DND broadcast `com.smartisanos.disturbbutton.update`; hotspot callback class `android.net.TetheringManager$StartTetheringCallback`; reflection methods `getWifiState`, `setWifiEnabled`, `isDataEnabled`, `setDataEnabled`, `getWifiApState`, `startTetheredHotspot`, `stopSoftAp`, `isRotationLocked`, `setRotationLock`, `setTemporaryBrightness`, `disconnectWifiDisplay`, `setPowerSaveModeEnabled`, `setAirplaneMode`, and `userActivity`. Tests freeze that Settings write boolean results are ignored and that the reading provider call, display temporary-brightness call, wireless-display disconnect, notification show/cancel and user-activity failures are swallowed exactly where Java swallows them.

Notification construction is exact: notification channel importance low and `showBadge=false`; notification itself is ongoing, `showWhen=false`, `autoCancel=false`, uses the application icon, request code equal to notification ID, ShellActivity intent flags `NEW_TASK|SINGLE_TOP`, and PendingIntent flags `UPDATE_CURRENT|IMMUTABLE`.

## Golden Action Matrix

| Branch | Exact result |
| --- | --- |
| unknown | `native-settings`, 2, `unknown_quick_toggle=<key>` |
| unhandled known | `native-settings`, 2, `unhandled_quick_toggle=<key>` |
| Wi-Fi native | `native-wifi`, 0, `wifi=<bool>` |
| mobile native | `native-telephony`, 0, `mobile_data=<bool>` |
| mobile airplane gate | `native-telephony`, 2, `airplane_mode_on` |
| mobile keyguard | `native-systemui-broadcast`, 0, `mobile_data_keyguard_broadcast=<bool>` |
| Bluetooth missing/accepted | `native-bluetooth`, 2, `bluetooth_adapter_unavailable`; otherwise exit 0/1 and `bluetooth=<bool> accepted=<bool>` |
| location/auto brightness/keep screen | `native-settings`, 0, respectively `location=`, `auto_brightness=`, `keep_screen_on=` plus boolean |
| protect eyes | `native-settings-service`, 0, `protect_eyes=<bool>` |
| reading/DND/vibrate/mute | `native-settings`, 0, respectively `reading_mode=`, `dnd=`, `vibrate=`, `mute=` plus boolean |
| hotspot airplane/native/error | `native-wifi`, 2, `airplane_mode_on`; or 0 `hotspot=<bool>`; or 125 with exception string |
| TNT enable/disable | `native-settings-activity`, 0, `wireless_tnt_settings_opened`; or `native-settings`, 0, `wireless_tnt=false` |
| rotate native/fallback | `native-rotation-policy`, 0, `auto_rotate=<bool>`; or `native-settings`, 0, `auto_rotate=<bool>\nrotation_policy_fallback=<exception>` |
| power native | `native-power`, 0, `power_save=<bool>` |
| flashlight | `native-camera`, 0, `flashlight=<bool>`; exception is same backend, 125, exception string |
| airplane keyguard/native/fallback | `native-systemui-broadcast` + `airplane_keyguard_broadcast=`; `native-connectivity` + `airplane=`; or `native-settings`, 0, `airplane=<bool>\nconnectivity_fallback=<exception>` |
| recorder gates | `native-activity`, exit 2 with `user_locked`, `screen_recorder_not_installed`, or `screen_recorder_external_mode`; already running is exit 0 `screen_recorder_already_running`; launch is exit 0 `record_screen=<bool>` |
| screenshot/lock | preserve Java `native-inputmanager`/`native-power` results and exact scheduled/gate strings |
| uncaught controller action exception | `native-settings`, 125, exception string |

Wi-Fi, mobile-data and power native exceptions execute the exact contract script. `mergeFallback(nativeBackend, exception, root)` always returns the root backend/exit and output `<nativeBackend>[125] <exception>\nroot[<rootExit>] <rootOutput>`, including root nonzero, 124 and 125. Power settings are resynchronized after root only when root exit is zero.

## File and Responsibility Map

Production:

- Create `controls/QuickControlsContract.kt` — ordered keys, momentary set and exact platform constants/scripts.
- Create `controls/BrightnessController.kt` — brightness state and set/clamp behavior.
- Create `controls/QuickControlsController.kt` — aggregation, toggle routing, action/status timing, public factory and `MomentaryActionGateway`.
- Create `platform/QuickControlsSettingsGateway.kt` — Settings namespaces, resolver calls and notifications.
- Create `platform/QuickControlsHardwareGateway.kt` — Wi-Fi, telephony, Bluetooth, hotspot, rotation, display, camera, connectivity and power operations.
- Create `platform/QuickControlsSystemGateway.kt` — Activity/service/broadcast/package/keyguard/user and Java-independent system operations.
- Modify `platform/RootCommandExecutor.kt` — add Java-visible `RootCommandRunner.create()`/`execute()` facade over the reviewed executor.
- Modify `ShellBridge.java` — delegate only the three quick-control JS methods, provide anonymous momentary adapter, retain Theme/Heading and momentary input implementation.

Tests/gates:

- Create `test/.../controls/QuickControlsContractTest.kt`.
- Create `test/.../controls/BrightnessControllerTest.kt`.
- Create `test/.../controls/QuickControlsControllerTest.kt`.
- Create `test/.../platform/QuickControlsSettingsGatewayTest.kt`.
- Create `test/.../platform/QuickControlsHardwareGatewayTest.kt`.
- Create `test/.../platform/QuickControlsSystemGatewayTest.kt`.
- Create `test/.../platform/RootCommandRunnerTest.kt`.
- Create in Task 1, then modify in Task 2: `tests/test_r2_smartisax_quick_controls_migration.py` — first freezes the Java momentary boundary, then adds Kotlin ownership/delegation assertions.
- Modify `tests/test_r2_smartisax_kotlin_migration_baseline.py` and `tools/r2-agent0-offline-tests.py`.

---

### Task 1: Freeze the ordered Quick Controls contract

**Files:**

- Create: `apps/SmartisaxShell/src/com/smartisax/browser/controls/QuickControlsContract.kt`
- Create: `apps/SmartisaxShell/test/com/smartisax/browser/controls/QuickControlsContractTest.kt`
- Create: `apps/SmartisaxShell/test/com/smartisax/browser/ShellBridgeMomentaryCompatibilityTest.kt`
- Create: `tests/test_r2_smartisax_quick_controls_migration.py`

**Interfaces:**

- Produces `QuickControlsContract.ORDERED_KEYS`, `MOMENTARY_KEYS`, exact non-momentary constants and root scripts; it is unused until Task 2. The companion Java reflection/source test freezes screenshot/lock timing, results and input fallback without duplicating those literals into Kotlin.

- [ ] **Step 1: Record base and brief**

```bash
git rev-parse HEAD | tee .superpowers/sdd/quick-task-1-base.txt
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/task-brief \
  docs/superpowers/plans/2026-07-22-smartisax-kotlin-quick-controls.md 1 \
  .superpowers/sdd/quick-task-1-brief.md
```

- [ ] **Step 2: Write golden test and observe RED**

The Kotlin contract test asserts the complete 20-key list, `setOf("screenshot", "lockScreen")`, every non-momentary setting/action/component/provider/channel/notification constant from the table, and only the non-momentary root scripts:

```text
WIFI_ENABLE=svc wifi enable
WIFI_DISABLE=svc wifi disable
DATA_ENABLE=svc data enable
DATA_DISABLE=svc data disable
POWER_SAVE_ON=cmd power set-mode 1 >/dev/null 2>&1 || true; settings put global low_power 1; settings put global feature_phone_mode 0; settings put system low_power 1; settings put system feature_phone_mode 0
POWER_SAVE_OFF=cmd power set-mode 0 >/dev/null 2>&1 || true; settings put global low_power 0; settings put global feature_phone_mode 0; settings put system low_power 0; settings put system feature_phone_mode 0
```

Run before production exists:

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.controls.QuickControlsContractTest \
  | tee .superpowers/sdd/quick-task-1-red.log
```

Expected RED: unresolved `QuickControlsContract`.

- [ ] **Step 3: Add the initially unused contract and run GREEN**

Use these exact declarations, followed by `const val` declarations for every literal in the frozen table and script block:

```kotlin
internal object QuickControlsContract {
    val ORDERED_KEYS: List<String> = listOf(
        "wifi", "mobileData", "bluetooth", "location", "autoBrightness",
        "keepScreenOn", "protectEyes", "readingMode", "hotspot", "wirelessTnt",
        "autoRotate", "dnd", "powerSave", "vibrate", "mute", "flashlight",
        "airplane", "recordScreen", "screenshot", "lockScreen",
    )
    val MOMENTARY_KEYS: Set<String> = setOf("screenshot", "lockScreen")
    const val NOTIFICATION_CHANNEL = "smartisax_quick_controls"
    const val NOTIFICATION_CHANNEL_NAME = "Smartisax 快捷开关"
    const val KEEP_SCREEN_ON_NOTIFICATION_ID = 790
    const val READING_MODE_NOTIFICATION_ID = 791
    const val STATUSBAR_SWITCH_MOBILE_MODE = "com.smartisanos.statusbar.switch_mobile_mode"
    const val STATUSBAR_SWITCH_AIRPLANE_MODE = "com.smartisanos.statusbar.switch_airplane_mode"
    const val PROTECT_EYES_ACTION = "com.smartisanos.action.PROTECT_EYES_TIMER"
    const val PROTECT_EYES_COMPONENT = "com.android.settings.eyesprotection.EyesProtectionService"
    const val WIRELESS_TNT_ACTIVITY = "com.android.settings.wfd.WifiDisplaySettingsActivity"
    const val SCREEN_RECORDER_PACKAGE = "com.smartisanos.screenrecorder"
    const val SCREEN_RECORDER_ACTIVITY = "com.smartisanos.screenrecorder.EmptyActivity"
    const val READ_MODE_URI = "content://com.android.settings.apiprovider"
    const val READ_MODE_METHOD = "setReadMode"
    const val WIFI_ENABLE_SCRIPT = "svc wifi enable"
    const val WIFI_DISABLE_SCRIPT = "svc wifi disable"
    const val DATA_ENABLE_SCRIPT = "svc data enable"
    const val DATA_DISABLE_SCRIPT = "svc data disable"
    const val POWER_SAVE_ON_SCRIPT = "cmd power set-mode 1 >/dev/null 2>&1 || true; settings put global low_power 1; settings put global feature_phone_mode 0; settings put system low_power 1; settings put system feature_phone_mode 0"
    const val POWER_SAVE_OFF_SCRIPT = "cmd power set-mode 0 >/dev/null 2>&1 || true; settings put global low_power 0; settings put global feature_phone_mode 0; settings put system low_power 0; settings put system feature_phone_mode 0"
}
```

The remaining Settings keys are asserted as complete literal values in `QuickControlsContractTest`: `mobile_data`, `screen_brightness_mode`, `screen_brightness_float`, `location_mode`, `accelerometer_rotation`, `stay_on_alltime`, `screen_off_timeout`, `screen_off_timeout_back_up`, `protect_eyes_enable`, `read_mode_enable`, `accessibility_display_inversion_enabled`, `wifi_display_on`, `custom_key_wireless_cast_name`, `NoDisturbOn`, `low_power`, `feature_phone_mode`, `global_vibration_enabled`, `volume_panel_mute_enable`, `airplane_mode_on`, `screen_recorder_status`, `screen_recorder_show_status`, and `screen_recorder_show_in_ext`. The object has no production call site in Task 1.

`ShellBridgeMomentaryCompatibilityTest` reflects exact private integer values 600, 1500 and 120, freezes the public/non-JS bridge shape, and the Task 1 Python source assertion freezes `input keyevent 26`, key codes/flags, `goToSleep(...,8,0)`, scheduled/gate output strings and `screenshoting` cleanup. These expectations remain unchanged in Task 2.

Run the Python characterization against the unchanged Java source and require PASS before committing:

```bash
python3 -m unittest tests.test_r2_smartisax_quick_controls_migration -v
```

- [ ] **Step 4: Run characterization, commit and review**

```bash
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.controls.QuickControlsContractTest \
  --tests com.smartisax.browser.ShellBridgeMomentaryCompatibilityTest \
  --tests com.smartisax.browser.ShellBridgeCompatibilityTest \
  --tests com.smartisax.browser.controls.ShellJsonAdapterTest \
  | tee .superpowers/sdd/quick-task-1-green.log
git diff --check
git add \
  apps/SmartisaxShell/src/com/smartisax/browser/controls/QuickControlsContract.kt \
  apps/SmartisaxShell/test/com/smartisax/browser/controls/QuickControlsContractTest.kt \
  apps/SmartisaxShell/test/com/smartisax/browser/ShellBridgeMomentaryCompatibilityTest.kt \
  tests/test_r2_smartisax_quick_controls_migration.py
git commit -m "test(shell): characterize quick controls contract"
```

Write `.superpowers/sdd/quick-task-1-report.md`, generate `review-package BASE HEAD`, and require both review verdicts before Task 2.

---

### Task 2: Migrate brightness and Quick Controls to Kotlin

**Files:** all remaining production/test files in the File Map.

**Interfaces:**

```kotlin
interface MomentaryActionGateway {
    fun scheduleScreenshot(): ControlAction
    fun scheduleLockScreen(): ControlAction
}

internal interface QuickControlsSettingsGateway {
    fun brightnessFloat(): Float
    fun putBrightnessFloat(value: Float): Boolean
    fun isAutoBrightnessEnabled(): Boolean
    fun setAutoBrightnessEnabled(enabled: Boolean)
    fun isLocationEnabled(): Boolean
    fun setLocationEnabled(enabled: Boolean)
    fun isKeepScreenOnEnabled(): Boolean
    fun setKeepScreenOnEnabled(enabled: Boolean)
    fun isProtectEyesEnabled(): Boolean
    fun isReadingModeEnabled(): Boolean
    fun setReadingModeEnabled(enabled: Boolean)
    fun wirelessCastName(): String
    fun isWirelessDisplayEnabled(): Boolean
    fun setWirelessDisplayEnabled(enabled: Boolean)
    fun clearWirelessCastName()
    fun isDndEnabled(): Boolean
    fun setDndEnabled(enabled: Boolean)
    fun isPowerSaveEnabled(): Boolean
    fun synchronizePowerSave(enabled: Boolean)
    fun isVibrateEnabled(): Boolean
    fun setVibrateEnabled(enabled: Boolean)
    fun isMuteEnabled(): Boolean
    fun setMuteEnabled(enabled: Boolean)
    fun isAirplaneModeEnabled(): Boolean
    fun mobileDataFallbackEnabled(): Boolean
    fun autoRotateFallbackEnabled(): Boolean
    fun setAutoRotateFallbackEnabled(enabled: Boolean)
    fun setAirplaneModeEnabled(enabled: Boolean)
    fun isRecorderRunning(): Boolean
    fun isRecorderExternalMode(): Boolean
}

internal data class TorchPlatformState(val enabled: Boolean, val available: Boolean)

internal interface QuickControlsHardwareGateway {
    fun wifiStateEnabled(): Boolean
    fun wifiLabel(): String
    fun setWifiEnabled(enabled: Boolean)
    @Throws(Exception::class) fun mobileDataNativeEnabled(): Boolean
    fun setMobileDataEnabled(enabled: Boolean)
    fun bluetoothEnabled(): Boolean
    fun setBluetoothEnabled(enabled: Boolean): Boolean?
    fun hotspotEnabled(): Boolean
    fun setHotspotEnabled(enabled: Boolean)
    @Throws(Exception::class) fun autoRotateNativeEnabled(): Boolean
    @Throws(Exception::class) fun setAutoRotateNativeEnabled(enabled: Boolean)
    fun setTemporaryBrightness(value: Float)
    fun disconnectWirelessDisplay()
    fun setPowerSaveEnabled(enabled: Boolean)
    fun torchState(): TorchPlatformState
    fun setTorchEnabled(enabled: Boolean)
    fun setAirplaneModeEnabled(enabled: Boolean)
    fun userActivity()
}

internal interface QuickControlsSystemGateway {
    fun isSecureKeyguardLocked(): Boolean
    fun isUserUnlocked(): Boolean
    fun isPackageInstalled(packageName: String): Boolean
    fun broadcastState(action: String, enabled: Boolean)
    fun broadcast(action: String)
    fun broadcastAirplaneChanged(enabled: Boolean)
    fun startProtectEyes(enabled: Boolean)
    fun callReadMode(enabled: Boolean)
    fun setColorInversionDisabled()
    fun showNotification(id: Int, title: String, text: String)
    fun cancelNotification(id: Int)
    fun openWirelessDisplaySettings()
    fun startScreenRecorder(enabled: Boolean)
}

class RootCommandRunner private constructor(private val executor: RootCommandExecutor) {
    fun execute(script: String): ControlAction = executor.execute(script)
    companion object { @JvmStatic fun create(): RootCommandRunner }
}

class QuickControlsController internal constructor(
    private val brightness: BrightnessController,
    private val settings: QuickControlsSettingsGateway,
    private val hardware: QuickControlsHardwareGateway,
    private val system: QuickControlsSystemGateway,
    private val root: RootCommandExecutor,
    private val momentary: MomentaryActionGateway,
) {
    fun status(): QuickControlsState
    fun toggle(rawKey: String?): QuickControlsState
    fun setBrightness(rawValue: String?): QuickControlsState
    companion object {
        @JvmStatic fun create(context: android.content.Context, momentary: MomentaryActionGateway): QuickControlsController
    }
}
```

`BrightnessController` consumes the settings and hardware gateways and exposes `state(): BrightnessState` plus `set(rawValue: String?): ControlAction`. It uses an explicit legacy edge trim (`char <= U+0020`), never Kotlin Unicode `trim()`. `putBrightnessFloat=false` is ignored; a thrown write exception returns 125. Gateway methods are typed and internal; no generic string dispatch is permitted. The controller owns toggle routing, backend/exit/output mapping and all root fallback/composition. It catches native mobile-data/rotation reads and uses the typed settings fallback; it catches native rotation writes, writes the settings fallback and includes the exception in the action. Settings owns all Settings reads/writes. Hardware performs native/hidden operations and throws unless the legacy path explicitly ignores a failure. System owns intents/broadcasts/provider/notification/package/keyguard/user work and internally swallows only the ignored failures named in the frozen contract. The controller converts `TorchPlatformState` to the UI `QuickToggleState`. `ShellBridge.java` is the compile-time Java interoperability test for the public controller factory/methods, momentary interface and `RootCommandRunner`.

- [ ] **Step 1: Record base/brief and Python RED**

```bash
git rev-parse HEAD | tee .superpowers/sdd/quick-task-2-base.txt
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/task-brief \
  docs/superpowers/plans/2026-07-22-smartisax-kotlin-quick-controls.md 2 \
  .superpowers/sdd/quick-task-2-brief.md
python3 -m unittest tests.test_r2_smartisax_quick_controls_migration -v \
  | tee .superpowers/sdd/quick-task-2-red.log
```

Extend the Task 1 Python characterization before running it. The new assertions require the five Task 2 Kotlin files plus the Task 1 contract, exactly one controller field/factory in Java, delegation of the three JS methods through `ShellJsonAdapter`, absence of non-momentary migrated quick constants/settings/actions and the old Java root process implementation, retention of Theme/Heading and screenshot/lock-screen constants/input methods, use of `RootCommandRunner`, 13 Java sources and 16 Kotlin sources. Expected RED: missing Kotlin files/non-delegating Java/legacy Java root executor still present.

- [ ] **Step 2: Write controller/gateway RED tests**

Required controller cases:

- exact ordered 20-state aggregation and per-tile exception isolation;
- unknown/null/NBSP key uses legacy Java trim and exit 2;
- every non-momentary key toggles from the immediately read current state and then rereads brightness/all twenty states;
- Wi-Fi/mobile/power native success and exact root fallback/log composition;
- airplane/keyguard gates; Bluetooth accepted exit 0/1; hotspot/TNT/record-screen branches;
- settings writes, provider call, notifications 790/791 and broadcasts/components/extras;
- screenshot/lockScreen call only the momentary gateway and still perform immediate full requery;
- state marks only screenshot/lockScreen momentary;
- action exceptions/backends and per-state unavailable errors remain exact.

Required brightness cases:

```kotlin
@Test fun setClampsLowAndHighAndWritesFloatBeforeTemporaryDisplayAttempt()
@Test fun temporaryDisplayFailureIsIgnoredAfterPersistentWrite()
@Test fun parseOrPersistentWriteFailureReturns125AndStillBuildsFullStatus()
@Test fun stateUsesSystemOrGlobalAutoModeAndLevelBounds()
@Test fun asciiEdgeWhitespaceParsesButNbspNullEmptyAndOverflowReturn125()
@Test fun ignoredPutFloatFalseStillAttemptsTemporaryDisplayButThrownWriteDoesNot()
```

The brightness fake distinguishes a returned `false` from a thrown persistent-write exception: Java ignores the boolean return, but a thrown exception returns 125. Temporary display failure is swallowed only after persistent write. The legacy trim test proves NBSP remains and fails parsing.

Gateway tests use Robolectric or injected fakes to freeze all literals/call ordering in the table. They must not invoke real hidden services, root or a device.

Run before production changes:

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.controls.BrightnessControllerTest \
  --tests com.smartisax.browser.controls.QuickControlsControllerTest \
  --tests 'com.smartisax.browser.platform.QuickControls*GatewayTest' \
  --tests com.smartisax.browser.platform.RootCommandRunnerTest \
  | tee .superpowers/sdd/quick-task-2-controller-red.log
```

Expected RED: unresolved controllers/gateways.

- [ ] **Step 3: Implement minimal production and Java seam**

The Java constructor creates one `RootCommandRunner`, passes an anonymous `MomentaryActionGateway` that converts existing private `ActionResult` values from `scheduleScreenshotChord()`/`lockScreen()` into `ControlAction`, and uses the runner for the lock-screen final root fallback. The three JS methods become only:

```java
@JavascriptInterface public String getQuickToggleStatus() {
    return ShellJsonAdapter.quickControls(quickControlsController.status());
}
@JavascriptInterface public String toggleQuickControl(String key) {
    return ShellJsonAdapter.quickControls(quickControlsController.toggle(key));
}
@JavascriptInterface public String setQuickBrightness(String value) {
    return ShellJsonAdapter.quickControls(quickControlsController.setBrightness(value));
}
```

Delete migrated quick-control state/action/hardware/settings/torch/notification helpers and non-momentary constants from Java. Delete Java `KP`, `runRootAction`, `readAll`, `ByteArrayOutputStream`, `InputStream`, `StandardCharsets` and `TimeUnit`; the shared runner now owns that behavior. Retain `sleep`, `ActionResult`, key injection, screenshot/lock timing/constants and momentary methods; retain Theme/Heading unchanged. A focused test proves `input keyevent 26` reaches `RootCommandRunner.execute()` and retains shared root 124/125 semantics.

Controller and gateways use `QuickControlsContract` exclusively for frozen literals. No gateway returns JSON.

- [ ] **Step 4: Run GREEN, source contracts, lint, commit and review**

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.controls.QuickControlsContractTest \
  --tests com.smartisax.browser.ShellBridgeMomentaryCompatibilityTest \
  --tests com.smartisax.browser.controls.BrightnessControllerTest \
  --tests com.smartisax.browser.controls.QuickControlsControllerTest \
  --tests 'com.smartisax.browser.platform.QuickControls*GatewayTest' \
  --tests com.smartisax.browser.platform.RootCommandRunnerTest \
  --tests com.smartisax.browser.ShellBridgeCompatibilityTest \
  --tests com.smartisax.browser.controls.ShellJsonAdapterTest \
  | tee .superpowers/sdd/quick-task-2-green.log
python3 -m unittest \
  tests.test_r2_smartisax_quick_controls_migration \
  tests.test_r2_smartisax_kotlin_migration_baseline \
  tests.test_r2_smartisax_platform_controls_migration \
  tests.test_r2_smartisax_wireless_adb_migration -v \
  | tee .superpowers/sdd/quick-task-2-python.log
./gradlew --no-daemon :apps:SmartisaxShell:lintDebug
python3 tools/r2-agent0-offline-tests.py
git diff --check
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.java' | wc -l | tr -d ' ')" = 13
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.kt' | wc -l | tr -d ' ')" = 16
```

Update the baseline with the exact Java line count produced by `find apps/SmartisaxShell/src/com/smartisax/browser -name '*.java' -print0 | xargs -0 wc -l` after migration, and update the offline verifier to read the Kotlin contract/controller/gateway files for the frozen quick-control literals while retaining its existing shell and ROM assertions.

```bash
git add apps/SmartisaxShell/src/com/smartisax/browser/ShellBridge.java \
  apps/SmartisaxShell/src/com/smartisax/browser/controls \
  apps/SmartisaxShell/src/com/smartisax/browser/platform \
  apps/SmartisaxShell/test/com/smartisax/browser/controls \
  apps/SmartisaxShell/test/com/smartisax/browser/platform \
  tests/test_r2_smartisax_quick_controls_migration.py \
  tests/test_r2_smartisax_kotlin_migration_baseline.py \
  tools/r2-agent0-offline-tests.py
git commit -m "refactor(shell): migrate quick controls to Kotlin"
```

Write `.superpowers/sdd/quick-task-2-report.md`, generate `review-package BASE HEAD`, and repair/re-review all Critical/Important findings.

---

## Slice Completion Gate

After Task 2 approval, run the same authoritative offline release gate as the Wireless ADB slice:

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
export AAPT2="$PWD/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/aapt2"
python3 -m unittest discover -s tests -p 'test_r2_smartisax*.py' -v
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest
./gradlew --no-daemon :apps:SmartisaxShell:lintDebug
tools/r2-build-smartisax-shell.sh
python3 tools/r2-agent0-offline-tests.py
python3 tools/r2-verify-smartisax-apk.py hard-rom/build/apk/SmartisaxShell.apk --aapt2 "$AAPT2"
python3 tools/r2-compare-smartisax-manifests.py \
  hard-rom/build/apk/SmartisaxShell-legacy.apk hard-rom/build/apk/SmartisaxShell.apk --aapt2 "$AAPT2"
unzip -Z1 hard-rom/build/apk/SmartisaxShell.apk \
  | sed -n 's#^lib/\([^/]*\)/.*#\1#p' | sort -u \
  | diff -u <(printf '%s\n' arm64-v8a armeabi-v7a x86 x86_64) -
git diff --check 820d51e..HEAD
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.java' | wc -l | tr -d ' ')" = 13
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.kt' | wc -l | tr -d ' ')" = 16
test -z "$(git status --porcelain)"
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
apk_sha="$(shasum -a 256 hard-rom/build/apk/SmartisaxShell.apk | awk '{print $1}')"
manifest_sha="$(sed -n 's/^sha256\.apk=//p' hard-rom/build/apk/SmartisaxShell.SHA256SUMS.txt)"
test -n "$manifest_sha"
test "$apk_sha" = "$manifest_sha"
printf 'apk_sha=%s\n' "$apk_sha"
shasum -a 256 hard-rom/build/apk/SmartisaxShell.SHA256SUMS.txt
```

Record tests, hashes, manifest equality, exact ABI set, source counts, clean state, disk and the explicit device-command audit in `.superpowers/sdd/quick-controls-full-slice-verification.md`. Generate a full review package for `820d51e..HEAD`; a fresh most-capable reviewer must approve **Specification compliance** and **Code quality** with no open Critical/Important finding.

Do not use `finishing-a-development-branch`. Continue next with the separately planned Theme/Heading slice. This slice provides offline migration evidence only and does not authorize device validation or flashing.
