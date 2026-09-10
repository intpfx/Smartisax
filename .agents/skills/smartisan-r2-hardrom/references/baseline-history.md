# Preserved Baseline History

This snapshot was moved verbatim from the skill entrypoint during the 2026-09-05 documentation audit. It preserves recorded facts and acceptance limits; it is not a fresh device inspection. Some historical paragraphs still say "current". Resolve the current candidate and rollback through `docs/index/current-state.md`, `docs/rom-archive.md`, and matching manifests before authorized device work. Load only the variant or topic needed.

## Current Device Facts

```text
serial: REDACTED_DEVICE_SERIAL
device: Smartisan R2, aries/darwin, Snapdragon 865/kona
OS: Smartisan OS 8.5.3, Android 11
active working slot: B
bootloader: unlocked
root: APatch/kp available on successful hard-ROM builds
fastboot boot: unsupported, returns unknown command
fastbootd: fastboot reboot fastboot enters stock recovery, not userspace fastboot
stock recovery: no adb sideload, only retry/factory reset style UI
```

Always verify live state instead of assuming it:

```bash
adb -s REDACTED_DEVICE_SERIAL shell 'getprop ro.boot.slot_suffix; getprop sys.boot_completed'
tools/r2-root.sh status
fastboot -s REDACTED_DEVICE_SERIAL getvar current-slot
fastboot -s REDACTED_DEVICE_SERIAL getvar is-userspace
```

## Current Baselines

```text
current physical B slot: v0.musicplayer-darkmode.3
  hard-rom/build/super-otatrust-v0.musicplayer-darkmode.3.sparse.img
  sha256: f14972aca860d82333d24dce170fd3344365c2323df5741a3452eb5018e4424d

direct rollback local: v0.musicplayer-darkmode.2
  hard-rom/build/super-otatrust-v0.musicplayer-darkmode.2.sparse.img
  sha256: 1eadf884cd52a0773df9eabafd3f118ddb2c975d899a0731211ec31f13d5f1ea

secondary rollback/comparison local: v0.musicplayer-darkmode.1
  hard-rom/build/super-otatrust-v0.musicplayer-darkmode.1.sparse.img
  sha256: c20a92f93713f404aab72556f1db239c2b9c7cdc8493f15e0a6a2e39c8944679

accepted Keyguard rollback behavior line: v0.kg2-torch-observer-null-guard
  flashed to B slot after its independent exact confirmation. Sparse sha256 is
  160ce0055b33517db545e0c653d456b313f92c4449d0d22d9df56ccb50806362.
  Results: PASS_FLASH_V0KG2_TORCH_OBSERVER_NULL_GUARD,
  PASS_READ_ONLY_V0KG2_TORCH_OBSERVER_NULL_GUARD, and
  PASS_FUNCTIONAL_ACCEPTANCE_V0KG2_TORCH_OBSERVER_NULL_GUARD_WITH_NO_CONFIGURED_CREDENTIALS.
  Boot completed on _b with root uid 0, SELinux Enforcing, and Smartisax HOME.
  Keyguard remains com.smartisanos.keyguard 30/11 with android.uid.system/1000;
  public behavior APK sha256 is
  e149b8b7ea7addad48d6df08484e4aff5fb9dcd5f407824667cb30e2b592d980 and
  hidden held-stock sha256 is
  a6d0763133926055d3703f4e9fcb7a2a0b7e73c88486e53e5f564bf906d7e051.
  Smartisax Dock and screen-off OEM squeeze torch cycles plus 3/3 sleep/wake
  pass with stable Keyguard PID and zero target crash/PM failures. Screen-on
  squeeze is not claimed because current uncredentialed Keyguard policy rejects
  it. User 0 has CredentialType None, fingerprint count 0, and faceid_enable=0;
  do not claim configured-method unlock coverage or create credentials without
  separate /data-write authorization. Normal torch paths do not write
  torch_state and therefore do not directly trigger the patched observer.
  The no-op signature boundary v0.kg2-keyguard-noop-on-agent016 remains the
  previous accepted stage; its large local sparse/system intermediates were
  retired during the user-requested 50 GiB cleanup, while scripts/manifests and
  reports remain. IMG_1107.MOV media isolation now passes as
  PASS_QUARANTINE_IMG1107: the protected root:root mode 0600 backup at
  /data/system/smartisax-media-quarantine/IMG_1107.MOV matches 4,918,342 bytes
  and sha256 26668edca701334403dc19f377d811e8b2e4e4e1d375e8275635de8f6a667f7d;
  the shared-storage source and temporary copy are absent, media PIDs remained
  stable, and no isolation-window crash marker appeared. Delayed result is
  PASS_READ_ONLY_MEDIA_QUARANTINE_IMG1107.
  The optional v0.media1-qcom-extractor-fallback was reproducibly built,
  exact-preflight PASS, and flashed after its independent exact phrase. It
  renames only the two system_ext
  libmmparserextractor.so directory entries to same-length .no names, retains
  inodes 579/851 and content hashes, and leaves both libmmparser_lite.so files
  untouched. Frozen hashes: system_ext
  fbf05504cd20ab3c47b4652b8bd4c55adc40cd437b2f36cc08cbbc77780433ff,
  sparse ba8e92b30ed2176bc397edab9a43ce02c8a64863d66ecf9bc8c9a1288b8e2906,
  logical raw 840bc1180f1b877532fd47aed952639e358f5b5cb0fee47c4841641eeeab3d65.
  Boot/read-only gates pass, but the mandatory fixed stock-ROM media corpus
  rejects the candidate: VideoPlayer opened guide_window.mp4, then logged
  MediaExtractorFactory::Create (null), cannot create extractor, and player
  error what=1. All four media service PIDs stayed stable and no fatal/tombstone
  marker appeared, but a format regression is sufficient to fail acceptance.
  The rejected image was rolled back after a fresh independent exact phrase;
  v0.kg2-torch-observer-null-guard is again the physical B-slot image. Fresh
  preflight, 9/9 sparse writes, misc erase, boot, and Keyguard read-only gates
  pass. With the stock QCOM plugin restored, the boot MediaProvider scan then
  produced 16 mediaserver Scudo/SIGABRT crashes. Exact final read offsets map
  uniquely to four current files: /storage/emulated/0/DCIM/Camera/IMG_1671.HEIC,
  IMG_5615.HEIC, IMG_5617.HEIC, and IMG_5618.HEIC. MediaProvider later completed
  7,581 items and media PIDs stabilized, but mount-scan media stability is not
  accepted. No additional device write or file isolation is authorized; any
  new isolation phrase must name all four exact HEIC paths.
  Do not restore the file without exactly:
  确认临时恢复 IMG_1107.MOV 进行媒体解析测试.

previous physical Sidebar line: v0.sidebar-kotlin-rewrite
  flashed to B after the exact phrase on 2026-08-03. Connected preflight
  matched candidate sparse
  `7c3aa9b707bf5cbf8f9716c998052e060e5d1034350fbfa69a6b8af4e1800eef`,
  v0.4 rollback, offline evidence, and live `_b`/root/SELinux state. Fastboot
  proved current-slot b, unlocked yes, and is-userspace no; all 9 sparse chunks
  wrote, `misc` erased, and reboot succeeded. Boot wait passed with
  `1|_b|stopped|orange`. `PASS_READ_ONLY_SIDEBAR_KOTLIN_REWRITE` proves the
  exact device APK hash
  `9dc5cf393e3985dd5f5c2b87e72f658229a6efac628192a5e44d9cb23e12969d`,
  android.uid.system/1000, a stable Sidebar process, system_server service
  binding, all four providers and windows, settings resolution, Launcher
  focus, and Keyguard hidden. The follow-up result is
  `PASS_POST_FLASH_HEALTH_SIDEBAR_KOTLIN_REWRITE` with zero target fatal/ABI
  markers. The copied OEM v2/v3 block remains invalid under standard APK
  content-integrity checking, but the real PackageManager scan accepted it.
  The first user-performed One Step entry gate later failed. Read-only logs
  prove reason-100 and hardware squeeze reason-104 reached the Kotlin Binder
  and were rejected as `ACCESSIBILITY_ENABLED`. Stock initializes its blocker
  false and updates it only after an enabled-service observer event; Kotlin
  eagerly reads the already-enabled Smartisax Accessibility service on each
  request. Result is
  `FAIL_INTERACTION_SIDEBAR_KOTLIN_REWRITE_ACCESSIBILITY_STATE_COMPAT`.
  No diagnostic setting write, process restart, reboot, or rollback occurred.
  Keep v0.kg2-torch-observer-null-guard as the latest fully accepted rollback
  baseline. The repair is now prepared offline as
  `v0.sidebar-kotlin-rewrite.1`: immutable observer-driven accessibility state,
  visible-state force exit, and a pure 500 ms/20-attempt framework-registration
  retry policy all have 34 JVM tests. APK/system/sparse hashes are
  `2f6039e247f86d1fc1a13cf481c8adc2122889adfc8e0b36a80edc85f581cd3f`,
  `95e353c241cf4f471b4ceb497953202bca698bdc862feabd4cf9ad13b708486d`,
  and `52d4694d5912d812935116ee13683536d64104714a21c37e06eb4452d6d5e344`.
  Independent offline result is
  `PASS_OFFLINE_IMAGE_SIDEBAR_KOTLIN_REWRITE_1`; local preflight is
  `PASS_OFFLINE_PREFLIGHT_SIDEBAR_KOTLIN_REWRITE_1`.

previous physical Sidebar compatibility line: v0.sidebar-kotlin-rewrite.1
  Its observer-driven accessibility repair passed unlocked basic entry and is
  retained by `.2`. Evidence:
  `hard-rom/inspect/v0.sidebar-kotlin-rewrite.1/verify-manual-entry-unlocked-20260803-172208.txt`.

previous physical Sidebar second-half line: v0.sidebar-kotlin-rewrite.2
  It adds
  pure app-strip reorder, stock-compatible descending weights, batched sync
  Provider persistence, the 20-app picker limit, and enter/exit/opposite-side
  re-entry characterization. 11 test classes/37 JVM tests, release/R8,
  carrier-only `classes.dex`, AVB/FEC/ext4, all nine sparse extents, and local
  rollback preflight pass. APK/system/sparse hashes are
  `0d6566217c3d74239131e6844811d757827662ea917f221d93b1f9a3a49fd503`,
  `ff53821e7da3c3bba60222353bd3cc6968e164cf20597f80d0c0ec3c6acddced`,
  and `5be1000ed07277c7ab107efde706e17347b267f1093ddf6a7915f10a2df6b523`.
  Offline results are `PASS_OFFLINE_IMAGE_SIDEBAR_KOTLIN_REWRITE_2` and
  `PASS_OFFLINE_PREFLIGHT_SIDEBAR_KOTLIN_REWRITE_2`. After the exact phrase,
  connected preflight, fastboot b/yes/no guard, 9/9 sparse writes, misc erase,
  reboot, `1|_b|stopped|orange`, and the dedicated read-only verifier passed.
  The exact APK runs as UID 1000/PID 3326 with system_server binding, four
  providers/windows, Launcher focused, and Keyguard hidden. Ten-second health
  keeps the same PID with zero target crash/ANR or ABI markers. The optional
  20-attempt registration still exhausts because shell/root see no global
  ServiceManager `sidebar` entry; the bound framework-to-app path is healthy.
  The manual gate proves drag reorder, normalized/persisted DB weights, type-2
  exit/re-entry, and real framework reason-100 type-1 entry. Order changed from
  APatch/FileManager/Security/Music to APatch/Music/Security/FileManager; 14
  active weights are unique 13..0. The final top/side windows are visible and
  target crash/ABI counts are zero. Framework tracing proves squeeze/smart-key
  One Step is fixed-right (`enterRightSidebar(104/105)`) and must not be used to
  test the opposite side. From hidden state, use the upper-left diagonal
  gesture, which calls `enterLeftSidebar(100)`. The live type-1 magnification is
  scale 0.7472, offset 273.024/591.552, crop 1080x2340, with 807x1748 content
  bottom-right aligned and a 273 px left Sidebar. Do not patch the framework or
  Kotlin reducer/planner for the earlier type-2-only observation.
  Evidence:
  `hard-rom/inspect/v0.sidebar-kotlin-rewrite.2/interaction-v0.sidebar-kotlin-rewrite.2-20260803-181844.txt` and
  `hard-rom/inspect/v0.sidebar-kotlin-rewrite.2/type1-trace/type1-geometry-v0.sidebar-kotlin-rewrite.2-20260803-185758.txt`.

previous physical Sidebar visual line: v0.sidebar-kotlin-rewrite.3
  Connected preflight, fastboot b/yes/no guard, 9/9 sparse writes, misc erase,
  boot, and dedicated read-only verification pass. Exact live APK hash is
  `0400c3d0d96e53dbf9e9961d82cac3846bf88d4aebfbf24bce76418b9d9ea399`;
  UID 1000/PID 3254, system_server binding, four providers/windows, root,
  SELinux, Launcher, and Keyguard gates pass. Left/right entry and removal of
  the old Kotlin debug chrome pass, but 1:1 visual parity is a scoped FAIL:
  `.3` paints `#171717/#2f2f2f` instead of `#000000/#1a1a1a`, places the strip
  5 px low, and uses derived 268 px/5 px cells instead of OEM 267 px/6 px.

previous physical Sidebar pixel correction: v0.sidebar-kotlin-rewrite.4
  This is a minimal visual-shell-only correction on `.3`: black top root,
  retained 5 px content-bottom padding, and exact 267x579 px cells with 6 px
  spacing. It does not edit the reducer, accessibility compatibility,
  registration retry, Binder/service code, Provider persistence, app-strip
  policy, or gesture propagation. 39 JVM tests, release/R8, APK carrier,
  system_b/sparse build, independent offline image verification, and local-only
  preflight pass. APK/system/sparse hashes are
  `c499ae8ab90b5797b90e434c64608dd84e592919b7722809fb71f4d4a8db66ac`,
  `377f4b943ab84d57b0b46cc99cb8d9a50c230c9f05b7a3db5f6e9db9ca4c3c3a`,
  and `e2c4f0e111800b713543da1b3bd23983e9dca575306eb16e7e3333eb5d42974a`.
  After the exact phrase `确认刷入 v0.sidebar-kotlin-rewrite.4 B 槽`, connected
  preflight, fastboot b/yes/no guard, all 9/9 writes in 234.808 seconds, misc
  erase, reboot, and `1|_b|stopped|orange` boot pass. The exact APK runs at UID
  1000/PID 3236 with system_server binding, four providers/windows, root,
  SELinux, Launcher, and Keyguard gates passing. Ten-second health keeps the
  same PID and reports zero target crash/ANR and ABI markers. User interaction
  rejects the remaining surface: task spacing renders as dark seams, app icon
  visual gaps are too small, and pin/recent/dictionary are nonfunctional.

current Sidebar OEM comparison/rollback: v0.sidebar-oem-restore
  This narrow image retains `.5`'s other eight logical partitions and restores
  only `/system/priv-app/Sidebar/Sidebar.apk` byte-for-byte to the direct
  pre-Kotlin kg2 OEM payload. Sparse/system/APK hashes are
  `67f14b2e06381395c0dd4d6337112687ac6f8a4322019c40533d011be7568437`,
  `e209c5353690284b873aacb671db81a431768ea2cd834f99b16e8a06ea273cbe`,
  and `2ceb4dca8d6e9b2c709cf19064b064d3376e24a12190592ca3cf969cdf6206af`.
  Exact-confirmed connected preflight, b/yes/no guard, 9/9 writes in 230.369
  seconds, misc erase, boot, exact package/UID/Binder/Provider/four-window
  read-only verification, and the OEM-specific 10-second health gate pass.
  Live PID is 3291/UID 1000 with zero target crash/ANR or ABI markers. No
  `/data` clear was performed. OEM visual parity and PIN/recent/dictionary
  remain manual gates.

previous physical Sidebar line: v0.sidebar-top-music.2
  Exact-confirmed connected preflight and b/yes/no guard passed; fastboot wrote
  9/9 chunks in 229.819 seconds, erased misc, and boot reached
  `1|_b|stopped|orange`. The live APK hash is
  `e042fa64184a67531f9ce6322329bcf0321d6d90b3a69c563ef44b4d420cda21`;
  live services.jar hash is
  `cb534702bc58ff6f541af51efa63fe0aea05ddd386a1621880be5c7db5f3a0d8`.
  Package signing v3/shared UID 1000, PID 3370, system_server binding, four
  Providers/windows, root, SELinux, and boot-Keyguard gates pass. A short
  health audit kept PID 3370 stable with zero target crash/ANR, fatal, and ABI
  errors. The unlocked run accepts the blurred top visual, long-lyric geometry,
  transport, and recent-items tool. FooDisplay reaches the real Settings
  ViewRoot and returns `text:Hello`, but no visible definition card appears and
  zoomed-task coordinates remain unmapped; dictionary end-to-end is partial.
  No `/data` clear was performed.

previous physical Sidebar visual/tool correction: v0.sidebar-kotlin-rewrite.5
  Keep the `.1`-`.4` functional core and contracts. The task area now uses the
  retained `task_view_bg` underlay behind the real 6 px structural spacing;
  pure `AppStripVisualPolicy` restores the stock 45 dp slot/41 dp frame/about
  32 dp content ratio; pure `TopToolPolicy` and `DictionaryResultPolicy` drive
  thin OEM adapters for pin Provider, recent-photo toggle, and dictionary
  WindowManager/result behavior. Fifteen test classes/47 JVM tests, release/R8,
  classes.dex-only carrier, AVB/FEC/ext4, all nine sparse extents, and local-only
  preflight pass. APK/system/sparse hashes are
  `54399ae9e132f16a1e3b380be78009d9e4d924073eab4d53429f3a0b30d69657`,
  `e1cc0458ef7bc7be65bdd21d95d258d88f090f985615646fffb58062e9b1e21d`,
  and `ddd55d57bc91c656d4ca0ca46560aab30181e588cf2d485273e96e276731c129`.
  After the exact phrase `确认刷入 v0.sidebar-kotlin-rewrite.5 B 槽`, connected
  preflight, fastboot b/yes/no guard, 9/9 writes in 233.920 seconds, misc erase,
  reboot, and `1|_b|stopped|orange` boot pass. The first device verifier ran
  while SidebarService was about two seconds old and caught only top/content;
  a delayed rerun at about eleven seconds saw all four windows and passed. The
  exact APK runs at UID 1000/PID 3277 with PackageManager signing v3,
  system_server binding, four Providers/windows, Launcher, and Keyguard gates
  passing. Ten-second health keeps PID 3277 with zero target crash/ANR or ABI
  markers. Pixel parity and all three OEM tool interactions remain manual live
  gates.

current live Smartisax lock-screen restore line: v0.agent0.15-lock-screen-restore
  flashed to B slot after exact confirmation and read-only verified. It updates
  Smartisax to v0.7.16/versionCode 67 on top of live/read-only v0.agent0.14, removes
  ShellActivity's unconditional KEEP_SCREEN_ON/TURN_SCREEN_ON/setTurnScreenOn
  behavior so the Home shell no longer fights normal lock/sleep, narrows Portal
  display wake reporting to the real WebRTC session wake lock, and schedules
  Dock `一键锁屏` through the stock Smartisan `PowerManager.goToSleep(..., 8,
  0)` path with power-key fallback only on native failure. Hashes:
  Smartisax APK
  `3ea6ad103e9ac48f38d9305a40e5566d223ed245df5e175943b323041f29c515`,
  system_b `64e2ffe273caa585e1c8713a4f028f3d9976ce9224b0ed2340797fe7538acfc9`,
  sparse `5c4500fb5c95092887b5621a451f0f6277902b64ad416d1474f6f5106f349649`.
  Results: `PASS_BUILD_V0AGENT015_LOCK_SCREEN_RESTORE`,
  `PASS_OFFLINE_IMAGE_V0AGENT015_LOCK_SCREEN_RESTORE`,
  `PASS_FLASH_V0AGENT015_LOCK_SCREEN_RESTORE`, and
  `PASS_READ_ONLY_V0AGENT015_LOCK_SCREEN_RESTORE`. Post-flash display proof:
  device can enter `mWakefulness=Asleep` / `Display Power: state=OFF` with
  `mStayOnAlltimeSetting=0`, then wake back to Smartisax Shell with display ON.
  Evidence:
  `hard-rom/inspect/v0.agent0.15-lock-screen-restore/build-v0.agent0.15-lock-screen-restore-20260707-155223.txt`
  `hard-rom/inspect/v0.agent0.15-lock-screen-restore/verify-v0.agent0.15-lock-screen-restore-offline-image-20260707-155838.txt`
  `hard-rom/inspect/v0.agent0.15-lock-screen-restore/flash-v0.agent0.15-lock-screen-restore-20260707-160558.txt`
  `hard-rom/inspect/v0.agent0.15-lock-screen-restore/verify-v0.agent0.15-lock-screen-restore-device-read-only-20260707-161109.txt`
  `hard-rom/inspect/v0.agent0.15-lock-screen-restore/lock-screen-functional-state-20260707-161213.txt`
  `hard-rom/inspect/v0.agent0.15-lock-screen-restore/post-lock-wakeup-state-20260707-161234.txt`.
  The current OEM-restore system_b contains the later Smartisax 0.7.18/69 APK
  hash `328ba67a238131bb22fa01521206df589fd86459e976735214b3b3e6ddd488a2`,
  built from this accepted line and independently marked
  `lock_screen_restore_semantics=ok`. On 2026-08-08 the live automatic-sleep
  blocker was diagnosed as the development `/data` value
  `global stay_on_while_plugged_in=3`, not a missing ROM patch. The user's
  explicit restore request changed it to `0`; delayed state reached Asleep,
  display OFF, and Keyguard showing with the 30-second timeout. A later exact
  confirmation authorized `persist.smartisax.skip_keyguard=0` and reboot. The
  fresh boot retained `0`, emitted no disable marker, and showed a visible
  Keyguard Surface with KeyguardServiceDelegate enabled/showing,
  KeyguardController showing, and Keyguard focus before any input. Boot-time
  Keyguard is restored without changing credentials.

previous live Smartisax dock/quick toggles line: v0.agent0.14-dock-quick-toggles-scroll
  flashed to B slot after exact confirmation and read-only verified. It updates
  Smartisax to v0.7.15/versionCode 66 on top of flashed/read-only v0.agent0.13
  and keeps the native Dock "快捷开关" section that mirrors the current Smartisan
  quick switches plus brightness: Wi-Fi, mobile data, Bluetooth, location, auto
  brightness, keep screen on, protect eyes, reading mode, hotspot, wireless
  TNT, auto rotate, DND, power save, vibrate, mute, flashlight, airplane,
  screen record, screenshot, and lock screen. It repairs the v0.13 reachability
  issue by increasing half-height Dock space, compacting quick-toggle tiles,
  adding Android pan-y/momentum scroll CSS, and adding an Android touch fallback
  for Dock handle expansion. Hashes: Smartisax APK
  `077fb0319ef45696ad30e9a12c63d4cb13ed7c5571b698ad9f7976fa2efabca4`,
  system_b `3e95b1ebca9b00a33dfae2dd25f5768a30ce4d36e2b5c0d866a7fa9af7b0a749`,
  sparse `27873bb6a989371189e76cb73802b599fcf8431c2110565c7157488292f33d2c`.
  Results: `PASS_BUILD_V0AGENT014_DOCK_QUICK_TOGGLES_SCROLL`,
  `PASS_OFFLINE_IMAGE_V0AGENT014_DOCK_QUICK_TOGGLES_SCROLL`,
  `PASS_FLASH_V0AGENT014_DOCK_QUICK_TOGGLES_SCROLL`, and
  `PASS_READ_ONLY_V0AGENT014_DOCK_QUICK_TOGGLES_SCROLL`. Post-flash proof:
  boot_completed=1, slot `_b`, bootanim stopped, verified boot orange, root
  available, SELinux Enforcing, package path
  `/system/priv-app/SmartisaxShell/SmartisaxShell.apk`, package version
  `0.7.15`/`66`, device APK hash matches, focus
  `com.smartisax.browser/.ShellActivity`, display ON, and
  `isKeyguardShowing=false`. UI screenshots prove the half-height Dock shows
  the quick switch section and 16 controls, and ADB handle expansion fully
  exposes all 20 controls, including `飞行模式`, `录屏模式`, `屏幕截图`, and
  `一键锁屏`, before the following `界面` settings section. Evidence:
  `hard-rom/inspect/v0.agent0.14-dock-quick-toggles-scroll/flash-v0.agent0.14-dock-quick-toggles-scroll-20260707-145552.txt`,
  `hard-rom/inspect/v0.agent0.14-dock-quick-toggles-scroll/boot-wait-v0.agent0.14-dock-quick-toggles-scroll-20260707-145552.txt`,
  `hard-rom/inspect/v0.agent0.14-dock-quick-toggles-scroll/verify-v0.agent0.14-dock-quick-toggles-scroll-device-read-only-20260707-150102.txt`,
  `hard-rom/inspect/v0.agent0.14-dock-quick-toggles-scroll/post-flash-screen-20260707-150123.png`,
  and
  `hard-rom/inspect/v0.agent0.14-dock-quick-toggles-scroll/post-flash-dock-handle-expand-20260707-150154.png`.

previous live Smartisax dock/quick toggles line: v0.agent0.13-dock-quick-toggles
  flashed to B slot after exact confirmation and read-only verified. It updates
  Smartisax to v0.7.14/versionCode 65 on top of live/read-only v0.agent0.12 and
  adds the native Dock quick-switch section and brightness slider. Hashes:
  Smartisax APK
  `1f80d9ae03982d7b3cc76207cb2711ed5569955c1ec649965acb995d20c1551f`,
  system_b `63f4d002432ae8ac568814c2cd9213b9fb2a0f96f9775b0453f4d445a5793ae2`,
  sparse `7c7e6c8bdedc57174c43fe9078cf242119d50ab85c23cedcf700839777fb2f98`.
  Results: `PASS_BUILD_V0AGENT013_DOCK_QUICK_TOGGLES`,
  `PASS_OFFLINE_IMAGE_V0AGENT013_DOCK_QUICK_TOGGLES`,
  `PASS_FLASH_V0AGENT013_DOCK_QUICK_TOGGLES`, and
  `PASS_READ_ONLY_V0AGENT013_DOCK_QUICK_TOGGLES`. Its post-flash screenshots
  prove the Dock quick switch section and first rows are live, but ADB touch
  verification showed the half-height Dock grid did not reliably scroll/expand
  to all lower rows. Treat v0.13 as previous live delivery proof, not final
  accepted UX. Evidence:
  `hard-rom/inspect/v0.agent0.13-dock-quick-toggles/flash-v0.agent0.13-dock-quick-toggles-20260707-142825.txt`,
  `hard-rom/inspect/v0.agent0.13-dock-quick-toggles/verify-v0.agent0.13-dock-quick-toggles-device-read-only-20260707-143334.txt`,
  `hard-rom/inspect/v0.agent0.13-dock-quick-toggles/post-flash-screen-20260707-143403.png`,
  and
  `hard-rom/inspect/v0.agent0.13-dock-quick-toggles/current-screen-20260707-144948.png`.

previous live Smartisax dock/settings line: v0.agent0.12-dock-settings-polish
  flashed to B slot after exact confirmation and read-only verified. It updates
  Smartisax to v0.7.13/versionCode 64 on top of live/read-only v0.agent0.11 and
  ships the latest SmartisaxShell with Agent/Portal folded into Settings,
  separate Agent/Portal dock pages removed, recenter icon state, collapsed
  handle/input minimum state, realtime dock content reveal while dragging, and
  fullscreen dock geometry polish while preserving MapLibre home, Native
  heading, Agent/Portal/Wireless ADB, and the v0.8 Sidebar app-node patch.
  Hashes: Smartisax APK
  `e89a2b58017493822bd2e0ef8e5b398bd26a407666e4eaf92acbe38926a15d91`,
  system_b `3f276839875ab07eae35d1b0de9af440d33d4db104ad480e094217b37378ae77`,
  sparse `d25e67eb19cfc775b0083d315706ad95610d5b1c679a3a20f1fb4b4eb9d59066`.
  Results: `PASS_BUILD_V0AGENT012_DOCK_SETTINGS_POLISH`,
  `PASS_OFFLINE_IMAGE_V0AGENT012_DOCK_SETTINGS_POLISH`,
  `PASS_FLASH_V0AGENT012_DOCK_SETTINGS_POLISH`, and
  `PASS_READ_ONLY_V0AGENT012_DOCK_SETTINGS_POLISH`. Post-flash proof:
  boot_completed=1, slot `_b`, bootanim stopped, verified boot orange, root
  available, SELinux Enforcing, package path
  `/system/priv-app/SmartisaxShell/SmartisaxShell.apk`, package version
  `0.7.13`/`64`, device APK hash matches, focus
  `com.smartisax.browser/.ShellActivity`, and `isKeyguardShowing=false`.
  Evidence:
  `hard-rom/inspect/v0.agent0.12-dock-settings-polish/build-v0.agent0.12-dock-settings-polish-20260707-011436.txt`,
  `hard-rom/inspect/v0.agent0.12-dock-settings-polish/verify-v0.agent0.12-dock-settings-polish-offline-image-20260707-012056.txt`,
  `hard-rom/inspect/v0.agent0.12-dock-settings-polish/flash-v0.agent0.12-dock-settings-polish-20260707-130530.txt`,
  `hard-rom/inspect/v0.agent0.12-dock-settings-polish/boot-wait-v0.agent0.12-dock-settings-polish-20260707-130530.txt`,
  `hard-rom/inspect/v0.agent0.12-dock-settings-polish/verify-v0.agent0.12-dock-settings-polish-device-read-only-20260707-131041.txt`,
  and
  `hard-rom/inspect/v0.agent0.12-dock-settings-polish/post-flash-window-package-20260707-131111.txt`.

previous live Smartisax map-home line: v0.agent0.11-map-home-native-heading
  flashed to B slot after exact confirmation and read-only verified. It updates
  Smartisax to v0.7.12/versionCode 63 on top of live/read-only v0.agent0.10 and
  ships the MapLibre WebView map home, LiveSystem-style command dock, vendored
  MapLibre assets, and Native SensorManager heading bridge while preserving
  Agent/Portal/Wireless ADB plus the v0.8 Sidebar app-node patch. Hashes:
  Smartisax APK
  `d521af41fc24822ec089585095744821a4b8755c4eb5cfed24873cb133f952f3`,
  system_b `6d8e1e52522b4cb3f393b0f3d596e8acf4573096ef8e4b1c3127ea134e051873`,
  sparse `3c41951b595adc53e457be2d55eacc512dffaa49aded058362302745ba2083c4`.
  Results: `PASS_BUILD_V0AGENT011_MAP_HOME_NATIVE_HEADING`,
  `PASS_OFFLINE_IMAGE_V0AGENT011_MAP_HOME_NATIVE_HEADING`,
  `PASS_FLASH_V0AGENT011_MAP_HOME_NATIVE_HEADING`, and
  `PASS_READ_ONLY_V0AGENT011_MAP_HOME_NATIVE_HEADING`. Post-flash proof:
  boot_completed=1, slot `_b`, bootanim stopped, verified boot orange, root
  available, SELinux Enforcing, package path
  `/system/priv-app/SmartisaxShell/SmartisaxShell.apk`, package version
  `0.7.12`/`63`, device APK hash matches, focus
  `com.smartisax.browser/.ShellActivity`, and `isKeyguardShowing=false`.
  Evidence:
  `hard-rom/inspect/v0.agent0.11-map-home-native-heading/build-v0.agent0.11-map-home-native-heading-20260706-233050.txt`,
  `hard-rom/inspect/v0.agent0.11-map-home-native-heading/verify-v0.agent0.11-map-home-native-heading-offline-image-20260706-233811.txt`,
  `hard-rom/inspect/v0.agent0.11-map-home-native-heading/flash-v0.agent0.11-map-home-native-heading-20260706-234232.txt`,
  `hard-rom/inspect/v0.agent0.11-map-home-native-heading/boot-wait-v0.agent0.11-map-home-native-heading-20260706-234232.txt`,
  `hard-rom/inspect/v0.agent0.11-map-home-native-heading/verify-v0.agent0.11-map-home-native-heading-device-read-only-20260706-234742.txt`,
  and
  `hard-rom/inspect/v0.agent0.11-map-home-native-heading/post-flash-window-package-20260706-234742.txt`.

previous live Agent line: v0.agent0.10-finish-target-verify
  flashed to B slot after exact confirmation and read-only verified. It updates
  Smartisax to v0.7.10/versionCode 61 on top of live/read-only v0.agent0.9 and makes
  finish verification target-aware for Settings-open goals: foreground package
  `com.android.settings`, a Settings Accessibility window/title, or an actual
  Accessibility node whose package is `com.android.settings` can satisfy
  completion. It preserves worker reconciliation, `accessibilityTargets`,
  `click_node`, the v0.8 Sidebar app-node patch, Portal `/api/agent/status`,
  and the no-HTTP-input boundary. Hashes: Smartisax APK
  `eba484b5ab51ceb08e2afe8413e3bbd6339fde91782540cd4fbc9512687cff37`,
  Sidebar APK
  `2ceb4dca8d6e9b2c709cf19064b064d3376e24a12190592ca3cf969cdf6206af`,
  system_b `79508a660d2b412fba6eb94582f11aba4947ce4e2fa85e500d33742eb2ad2ca0`,
  sparse `66ce7c3013138f05e7789d851ebadd8f5cb686b208084331270b11e82df0d8bc`.
  Results: `PASS_BUILD_V0AGENT010_FINISH_TARGET_VERIFY`,
  `PASS_OFFLINE_IMAGE_V0AGENT010_FINISH_TARGET_VERIFY`,
  `PASS_AGENT0_OFFLINE_TESTS`, `sidebar_agent_onestep_a11y_nodes=ok`, and
  `agent010_extra_offline_checks=ok`. Local preflight passed the candidate,
  rollback, verifier, and offline-evidence gates, but skipped live adb state
  because `REDACTED_DEVICE_SERIAL` was not online. After USB reconnect, flash/read-only
  results are `PASS_FLASH_V0AGENT010_FINISH_TARGET_VERIFY` and
  `PASS_READ_ONLY_V0AGENT010_FINISH_TARGET_VERIFY`. Post-flash proof:
  boot_completed=1, slot `_b`, bootanim stopped, verified boot orange, root
  available, SELinux Enforcing, Smartisax device APK hash matches, and system
  WebRTC libs match. The first post-flash Settings task was blocked before any
  model action by device networking: Wi-Fi disabled, Active default network
  `none`, IP ping `Network is unreachable`, MiMo DNS `unknown host`, and Agent
  last reason `provider_network_dns_unavailable`. After network recovery, MiMo
  reached planning normally. The first rerun paused at
  `one_step_enter_not_visible` because Sidebar logged `request zoom failed
  cause keyguard showing`; after UI normalization, the same Settings goal
  completed in 4/5 steps with Settings foreground, `A11y Targets` at
  `13 One Step apps / 1 Settings`, `click_node(ncd691c1cce) 100%`, and
  `finish 100%` ending `complete`. Evidence:
  `hard-rom/inspect/v0.agent0.10-finish-target-verify/build-v0.agent0.10-finish-target-verify-20260701-203435.txt`,
  `hard-rom/inspect/v0.agent0.10-finish-target-verify/verify-v0.agent0.10-finish-target-verify-offline-image-20260701-204145.txt`,
  `hard-rom/inspect/v0.agent0.10-finish-target-verify/preflight-v0.agent0.10-finish-target-verify-20260701-204456.txt`,
  `hard-rom/inspect/v0.agent0.10-finish-target-verify/flash-v0.agent0.10-finish-target-verify-20260702-140853.txt`,
  `hard-rom/inspect/v0.agent0.10-finish-target-verify/verify-v0.agent0.10-finish-target-verify-device-read-only-20260702-141359.txt`,
  `hard-rom/inspect/v0.agent0.10-finish-target-verify/settings-task-20260702-141444/report.md`,
  and
  `hard-rom/inspect/v0.agent0.10-finish-target-verify/settings-task-rerun-20260702-142354/report.md`.
  Next repair/test: add Shell Agent panel auto-refresh for running
  transcript/status, and add One Step keyguard/readiness preflight before
  `one_step enter`.

previous live Agent guard line: v0.agent0.1-vision-guard
  flashed to B slot after exact confirmation, booted cleanly, and read-only
  verified. It starts from live/read-only v0.agent0 and updates Smartisax to
  v0.7.1/versionCode 52. It keeps the on-device Smartisax Agent MVP inside
  SmartisaxShell: max 5 observe-plan-execute steps, MiMo V2.5 vision-first
  planner, DeepSeek v4 flash text/status fallback, mock provider, shared
  JPEG/Base64 SurfaceControl screenshot observation, local SharedPreferences
  API-key storage, Shell Agent UI, and token-gated read-only
  `/api/agent/status`. The allowed action surface is tap, swipe, BACK/HOME key,
  wait, finish, and ask_user; shell/root/ADB/fastboot/flash/erase/data cleanup
  stay outside the Agent runtime, and `/api/input` remains absent. It repairs
  the first Settings-tap false-complete boundary with post-action observations,
  screenshot fingerprints, `postActionCheck`, `coordinate_edge_guard`,
  `repeated_tap_no_screen_change`, and
  `finish_requires_verified_screen_change`. Hashes: APK
  `3de1cd9605310d4da2316c70066296f796352a0bb09f29ac641f99e3f18ae40e`,
  system_b `6afaa75773178b2ee613f435817bed4542ada4880e5721f9ff90345de308451f`,
  sparse `4456d0b9e3d2b05a05bebfca08424a4ee4dd5f61d3240a83a93b2a7dfb9b6458`.
  Build result is `PASS_BUILD_V0AGENT01_VISION_GUARD`; offline result is
  `PASS_OFFLINE_IMAGE_V0AGENT01_VISION_GUARD`; live result is
  `PASS_READ_ONLY_V0AGENT01_VISION_GUARD`; flash result is
  `PASS_FLASH_V0AGENT01_VISION_GUARD`. Live proof: boot_completed=1, slot `_b`,
  bootanim stopped, verified boot orange, root available, SELinux Enforcing,
  Smartisax Shell resumed/focused, display ON/Awake, keyguard not showing,
  READ_FRAME_BUFFER/CAPTURE_VIDEO_OUTPUT/MANAGE_MEDIA_PROJECTION/WAKE_LOCK
  granted=true, and device APK/libwebrtc hashes match. Reusing the old local
  Portal token after reboot timed out on `/api/status`, `/api/agent/status`,
  and `/api/screen.png`, consistent with explicit-opt-in Portal not
  autostarting; rerun Portal regression after enabling/pairing Portal. Evidence:
  `hard-rom/inspect/v0.agent0.1-vision-guard/flash-v0.agent0.1-vision-guard-20260630-185030.txt`,
  `hard-rom/inspect/v0.agent0.1-vision-guard/boot-wait-v0.agent0.1-vision-guard-20260630-185030.txt`,
  `hard-rom/inspect/v0.agent0.1-vision-guard/verify-v0.agent0.1-vision-guard-device-read-only-20260630-185541.txt`,
  and
  `hard-rom/inspect/v0.agent0.1-vision-guard/post-flash-portal-status-20260630-185646/report.txt`.
  Previous v0.agent0 MiMo safe-finish smoke passed, while the first constrained
  Settings tap task was diagnostic FAIL because MiMo returned top-edge y
  coordinates and the old runtime accepted `finish` while ShellActivity stayed
  focused. The v0.agent0.1 post-flash Settings task is still not accepted
  because Settings did not open, but it proves the guard: final state `paused`,
  step `5/5`, last `max_steps_reached`, ShellActivity still focused, and no
  false `complete`. Next repair planner context and no-progress loop behavior
  before another Settings-open acceptance attempt.

previous live Agent line: v0.agent0.2-one-step
  flashed to B slot after exact confirmation and read-only verified. It updates
  Smartisax to v0.7.2/versionCode 53 and adds narrow Agent action
  `one_step enter|exit`. The first safe One Step smoke proved MiMo emits
  `one_step(enter)` and `one_step(exit)`, but v0.agent0.2 is not accepted for
  One Step capability: the controller sampled state before the first
  `IWindowManager.transact(2001)` completed async SidebarService binding, so
  the result stayed hidden and finish was paused by the guard. Evidence lives
  under `hard-rom/inspect/v0.agent0.2-one-step/one-step-smoke-20260630-193820/`.

previous live Portal baseline: v0.portal6g-rvfc-media-tail
  flashed to B slot after exact confirmation, booted cleanly, and read-only
  verified. It starts from live/read-only v0.portal6f and preserves H264/default
  codec policy, raw Binder MediaProjection token repair, fresh
  projection-texture timestamps, marker/move-stream input, latest-frame-only
  queue collapse, 60/90Hz input with 60fps video transport pacing, marker
  draw-sync, draw-urgent input boosts, the real Portal `.screenBox` visibility
  repair, the display wake guard, the 6e encoder/transport burst repair, and
  the 6f presentation-tail cadence repair. It targets the in-app browser
  1080/60 RVFC/media callback tail cluster by de-phasing the exact 1080p60
  sender to 59fps, narrowing the 1080p60 target/max bitrate window to 7Mbps,
  preserving `inputRefreshHz=90`, and spacing continuity/marker tail forceFrame
  cadence at a full media-frame interval.
  Smartisax is v0.6.33/versionCode 50 from /system/priv-app/SmartisaxShell.
  Hashes: APK
  `442276dfaf1e70ecf0209818ed61b207bae72194fc490f8c601471b6a43f9f6a`,
  system_b `941c660259f32270eaf4e3a8a5778b8518d4035e0f5efb73a8b704fd7d4b4241`,
  sparse `d3a938546f197e54ea1f7c08bf300b8d61bf91b9c389bca92a9ddfa018a038fb`.
  Build result is `PASS_BUILD_V0PORTAL6G_RVFC_MEDIA_TAIL`; offline result is
  `PASS_OFFLINE_IMAGE_V0PORTAL6G_RVFC_MEDIA_TAIL`; live result is
  `PASS_READ_ONLY_V0PORTAL6G_RVFC_MEDIA_TAIL`; flash result is
  `PASS_FLASH_V0PORTAL6G_RVFC_MEDIA_TAIL`.
  Live proof: boot_completed=1, slot `_b`, bootanim stopped, verified boot
  orange, root available, SELinux Enforcing, Smartisax Shell resumed,
  isKeyguardShowing=false, READ_FRAME_BUFFER/CAPTURE_VIDEO_OUTPUT/
  MANAGE_MEDIA_PROJECTION and WAKE_LOCK all granted=true, and device
  APK/libwebrtc hashes match. A post-flash display/window probe proves
  `mWakefulness=Awake`, `mHalInteractiveModeEnabled=true`,
  `mDisplayReady=true`, display power `state=ON`, and the ShellActivity window
  is on-screen/visible. Evidence:
  `hard-rom/inspect/v0.portal6g-rvfc-media-tail/flash-v0.portal6g-rvfc-media-tail-20260629-203737.txt`,
  `hard-rom/inspect/v0.portal6g-rvfc-media-tail/boot-wait-v0.portal6g-rvfc-media-tail-20260629-203737.txt`,
  `hard-rom/inspect/v0.portal6g-rvfc-media-tail/verify-v0.portal6g-rvfc-media-tail-device-read-only-20260629-204302.txt`,
  `hard-rom/inspect/v0.portal6g-rvfc-media-tail/post-flash-focus-v0.portal6g-rvfc-media-tail-20260629-203737.txt`, and
  `hard-rom/inspect/v0.portal6g-rvfc-media-tail/display-window-state-after-flash-20260629-204340.txt`.
  Previous 6e fresh-code strict smoke with pairing code `REDACTED_PAIRING_CODE` is diagnostic
  FAIL, not accepted. It proves the 1080/60 packet-loss repair direction:
  1080/60
  packetLossDelta is now 0, down from v0.portal6b's 560. Remaining strict
  blockers are RVFC/presentation cadence and marker-visible T2P tail, with
  1080/60 T2P p95 471.07ms and RVFC 41.92fps; 1080/90 T2P p95 is 163.98ms
  but packetLossDelta is 2 and RVFC is 47.7fps. Summary:
  `hard-rom/inspect/v0.portal6e-encoder-transport-burst/portal-encoder-transport-burst-smoke-live/projection-texture-summary.md`.
  Fresh-code 6f strict smoke with pairing code `REDACTED_PAIRING_CODE` passed through a
  Safari fallback browser wrapper because Google Chrome is not installed on
  this Mac. 1080/60 selected H264, displayed 1080x2340, decoded 3855 frames at
  59.77fps, packetLossDelta 0, RVFC 55.65fps, 18 RVFC gaps over 34ms,
  move-stream PASS, and T2P p50/p95/max 115.5/116.85/117ms. 1080/90 selected
  H264, displayed 1080x2340, decoded 3855 frames at 59.93fps,
  packetLossDelta 0, RVFC 56.16fps, 10 RVFC gaps over 34ms, move-stream PASS,
  and T2P p50/p95/max 128/140.6/142ms. Summary:
  `hard-rom/inspect/v0.portal6f-presentation-tail-cadence/portal-presentation-tail-cadence-smoke-safari-REDACTED_PAIRING_CODE/projection-texture-summary.md`.
  Treat this as Safari visibility/playback/control/T2P PASS, not as
  Chrome-specific presentation-gap acceptance. Fresh-code 6f Chrome-side
  cadence smoke with pairing code `REDACTED_PAIRING_CODE` was then run through the Codex
  in-app browser at a temporary 540x1170 viewport. It is diagnostic FAIL
  overall because 1080/60 still misses the RVFC gap gate: H264 1080x2340,
  decoded 3878 frames at 59.76fps, packetLossDelta 0, RVFC 51.2fps, RAF 60fps,
  move-stream PASS, T2P p95 124.42ms, but RVFC gaps over 34ms = 123 against
  <=60. 1080/90 passes: H264 1080x2340, decoded 3874 frames at 59.93fps,
  packetLossDelta 0, RVFC 53.79fps, RVFC gaps over 34ms = 63, and T2P p95
  129.26ms. Summary:
  `hard-rom/inspect/v0.portal6f-presentation-tail-cadence/portal-presentation-tail-cadence-smoke-iab-REDACTED_PAIRING_CODE/projection-texture-summary.md`.
  Next target: run a fresh-code 6g strict smoke and reduce 1080/60 RVFC/media
  callback tail clustering while preserving packetLossDelta 0, low input ack,
  and low T2P. Build/offline/preflight evidence:
  `hard-rom/inspect/v0.portal6g-rvfc-media-tail/build-v0.portal6g-rvfc-media-tail-20260629-202323.txt`,
  `hard-rom/inspect/v0.portal6g-rvfc-media-tail/verify-v0.portal6g-rvfc-media-tail-offline-image-20260629-202657.txt`,
  and
  `hard-rom/inspect/v0.portal6g-rvfc-media-tail/preflight-v0.portal6g-rvfc-media-tail-20260629-202908.txt`.
  Pairing codes `REDACTED_PAIRING_CODE` and `REDACTED_PAIRING_CODE` were consumed by 2026-06-30
  in-app-browser smoke attempts, but both are `CONTROL_FAIL` only. `REDACTED_PAIRING_CODE`
  could not create/attach the generated local receiver tab. `REDACTED_PAIRING_CODE` used
  manual-open fallback, generated 1080/60 `http://127.0.0.1:60826/` and
  1080/90 `http://127.0.0.1:60958/`, but both profiles timed out after
  `180000ms` without WebRTC answers. Pair/config/probe and runtime config
  passed; no decoded frames, RVFC, DataChannel ack, or T2P sample was produced.
  Evidence:
  `hard-rom/inspect/v0.portal6g-rvfc-media-tail/portal-rvfc-media-tail-smoke-iab-REDACTED_PAIRING_CODE/`
  and
  `hard-rom/inspect/v0.portal6g-rvfc-media-tail/portal-rvfc-media-tail-smoke-iab-REDACTED_PAIRING_CODE/`.
  A same-session direct-in-Portal diagnostic then reused the already paired
  Codex in-app browser tab at `http://device.invalid:37601/` successfully.
  Both profiles connected with H264 1080x2340, packetLossDelta 0, open
  input/move DataChannels, and 8/8 move plus touchEnd acks. 1080/60 decoded
  55.66fps with RVFC 44.43fps and 61 gaps over 34ms; 1080/90 decoded 57.36fps
  with RVFC 43.48fps and 83 gaps over 34ms. RAF stayed near 59.7fps with 0
  gaps. Pixel T2P was disabled after marker-pixel sampling stalled under the
  automation path, so treat this as diagnostic evidence, not strict acceptance.
  Evidence:
  `hard-rom/inspect/v0.portal6g-rvfc-media-tail/portal-direct-in-app-browser-20260630-REDACTED_PAIRING_CODE-session/`.
  Safari fresh-code strict smoke with pairing code `REDACTED_PAIRING_CODE` proves 1080/60 as
  a strict Safari PASS on live 6g: H264 1080x2340, decoded 57.94fps,
  packetLossDelta 0, RVFC 56.18fps, RVFC gaps over 34ms = 6, T2P p95
  149.2ms, move-stream PASS, marker draw-sync PASS, inputFrameBoost PASS, and
  urgent PASS. The same run is diagnostic FAIL overall only because 1080/90 was
  visibility-contaminated: packetLossDelta 0, decoded 59.72fps, T2P p95
  135.8ms, and input PASS, but Safari reported blur at about 33315ms and
  visibilitychange hidden at about 33642ms, ending with `document.hidden=true`
  and `hasFocus=false`; RVFC then fell to 38.93fps with 163 gaps over 34ms.
  Treat that 1080/90 sample as foreground/visibility contamination, not a clean
  6g media failure. Evidence:
  `hard-rom/inspect/v0.portal6g-rvfc-media-tail/portal-rvfc-media-tail-smoke-safari-REDACTED_PAIRING_CODE/projection-texture-summary.md`.
  Next smoke work should pin/guard receiver foreground visibility before
  judging 1080/90, and should keep the direct real-Portal
  `http://device.invalid:37601/` path as the preferred harness target.
  v0.portal6b is the previous performance diagnostic boundary: both 1080/60 and
  1080/90 connected with H264, input PASS, move-stream PASS, marker draw-sync
  PASS, and draw-urgent counters PASS, but 1080/60 failed packet loss/RVFC/T2P
  and 1080/90 still failed RVFC gaps and T2P. A real-Portal Chrome visual smoke
  against the previous 6c connected, selected H264, exposed 1080x2340 video,
  and opened both input DataChannels, but failed because decoded pixels were
  flat black. ADB evidence showed `mWakefulness=Asleep`,
  `mGlobalDisplayState=OFF`, and ADB `screencap` itself was black; waking the
  device restored normal Shell UI. 6d is the live display wake repair for that
  source-display sleep boundary.
  The previous v0.portal5z strict and
  no-flash anti-throttle smoke remains the comparison boundary:
  `hard-rom/inspect/v0.portal5z-video-primary-roi-probe/portal-video-primary-roi-probe-smoke-live/projection-texture-summary.md`.
  The original 5z smoke had 1080/60 at decoded 59.3fps, RVFC 31.41fps,
  packet-loss delta 4, 95 gaps over 34ms, and T2P p50/p95 153.9/192.96ms;
  1080/90 decoded 59.38fps with packet-loss delta 0 and RAF 59.99fps, but
  RVFC was 49.09fps, gaps over 34ms were 111, and T2P p50/p95 was
  357.7/401.98ms. A no-flash anti-throttle rerun on current 5z then kept both
  profiles at packet-loss delta 0 and RAF near 60fps. 1080/60 improved to
  decoded 59.76fps, RVFC 49.79fps, 79 gaps over 34ms, but T2P p50/p95 regressed
  to 409.25/591.54ms. 1080/90 reached decoded 60.03fps, RVFC 48.38fps,
  146 gaps over 34ms, and T2P p50/p95 189.1/214.03ms. The smoke harness now
  records page lifecycle plus RVFC/RAF timeline state, compacts summary output,
  uses Chrome anti-throttle flags by default, and has an unvalidated Chrome
  foreground activation path for the next fresh-code run.

next Portal step:
  The live v0.portal6d-display-wake-guard real Portal visual smoke has passed:
  pairState `paired`, H264 answer applied, video `1080x2340`, readyState `4`,
  pixelRange `233.33`, pixelBuckets `89`, and both input DataChannels open.
  Post-smoke device evidence keeps `mWakefulness=Awake`,
  `mGlobalDisplayState=ON`, and both the built-in display and
  `SmartisaxWebRtcProjection` virtual display `state ON`.
  v0.portal6e-encoder-transport-burst is previous flashed/read-only PASS. It starts
  from live/read-only 6d, updates Smartisax to v0.6.31/versionCode 48, clamps
  the 1080p60/90 sender bitrate window, sets WebRTC sender degradation
  preference to `MAINTAIN_FRAMERATE`, and late-starts the projection frame pump
  after local SDP. Hashes: APK
  `90421ef5613f5dafa5491735848ebe6588e2fe5d95ffb79929bfe00329a921ef`,
  system_b `04cfe9746848f5daee752a13efb18ba3cb938d8c7969d5b48333c965f319a6b7`,
  sparse `5c1a6d9885dcdff1f9ee0b7277419dc2280b4320cfe3551bd68e901eb4663f83`.
  Build/offline/preflight/flash/read-only evidence:
  `hard-rom/inspect/v0.portal6e-encoder-transport-burst/build-v0.portal6e-encoder-transport-burst-20260625-165309.txt`,
  `hard-rom/inspect/v0.portal6e-encoder-transport-burst/verify-v0.portal6e-encoder-transport-burst-offline-image-20260625-170017.txt`,
  `hard-rom/inspect/v0.portal6e-encoder-transport-burst/preflight-v0.portal6e-encoder-transport-burst-20260625-170235.txt`,
  `hard-rom/inspect/v0.portal6e-encoder-transport-burst/flash-v0.portal6e-encoder-transport-burst-20260625-171510.txt`,
  and
  `hard-rom/inspect/v0.portal6e-encoder-transport-burst/verify-v0.portal6e-encoder-transport-burst-device-read-only-20260625-172037.txt`.
  Fresh-code 6e strict smoke with code `REDACTED_PAIRING_CODE` proved the 1080/60 packet-loss
  repair direction but is diagnostic FAIL, not accepted: 1080/60 packetLossDelta
  is 0, while RVFC 41.92fps, 158 RVFC gaps over 34ms, and T2P p95 471.07ms miss
  strict gates; 1080/90 T2P p95 is 163.98ms PASS, but packetLossDelta 2 and
  RVFC 47.7fps still miss. v0.portal6f-presentation-tail-cadence is the
  previous flashed/read-only PASS candidate for RVFC/presentation cadence and
  the 1080/60 marker-visible T2P tail; v0.portal6g is the current live
  media-callback-tail repair candidate. Next, run the 1080/60 + 1080/90 strict
  smoke with a fresh pairing code. The draw-urgent path is proven by counters,
  so avoid adding more ordinary input boost until video/RVFC evidence moves.
  Treat
  the original 22s-class
  1080/60 presentation gap as
  host-window/background noise after the anti-throttle rerun, but do not treat
  5z as accepted: RVFC and T2P still miss gates. The comparison boundary
  includes v0.portal5z diagnostic/anti-throttle smoke and v0.portal5y strict
  smoke:
  both profiles connected with H264, projection-texture 1080x2340, input PASS,
  move-stream PASS, input-frame-boost PASS, and packet-loss delta 0, but
  1080/60 T2P p50/p95 was 205.35/253.82ms and 1080/90 had a 14016.7ms
  presentation gap with 7080ms reported freeze time.
  Historical codec cascade probe with
  `PREFER_CODECS=AV1,H265,VP9,H264` proves AV1 negotiation and decode on both
  1080/30 and 1080/60; 1080/30 AV1 passes at 29.98fps with T2P p95 158.9ms,
  while 1080/60 AV1 passes at 57.34fps, packet-loss delta 0, RVFC 45.65fps,
  242 gaps over 34ms, and T2P p95 172.67ms. Forced H265 negotiates but produces
  browser video 0x0 with decoded frames 0 on both profiles. Forced VP9 displays
  1080x2340 but decodes only about 5fps and has 1080/60 T2P p95 251.68ms. For
  interactive 1080/60, keep H264 as the measured low-latency default; retain
  AV1 as an explicit experiment path, and do not prefer H265/VP9 until H265
  produces browser frames and VP9 reaches usable decode cadence. Continue
  projection-auto fallback/regression, longer-duration 1080/60 stability,
  default profile/autostart policy, file APIs, and broader UI polish. HTTP
  /api/input remains removed; control belongs to smartisax-input RTCDataChannel.

previous accepted TextBoom/OCR base: v0.43b-textboom-csocr-intsig-delete-manifest-retained
  keeps the v0.42.2 Android/media preview-save fix and the PP-OCR runtime,
  deletes TextBoom's legacy CsOcr and TextBoom-local Intsig/CamScanner code,
  retains the original AndroidManifest.xml/ocr_key package-parse boundary, and
  passes BOOM_TEXT plus three BOOM_IMAGE regression cases on B slot.

current WebView baseline: v0.35.2-webview-m150-clean-product-residue
  M150 `com.android.webview` is served from `/system/app/webview`; old product WebView residue is removed.

current Smartisax live branch: v0.agent0.15-lock-screen-restore
  `com.smartisax.browser` registers as a privileged WebView-backed browser/Home
  candidate from `/system/priv-app/SmartisaxShell` and has a guarded local
  Smartisax Shell wireless ADB control entry that works through raw Binder
  transact calls. It also has a Wi-Fi-bound DevicePortalService, enabled from
  the Smartisax UI, serving GET /, POST /api/pair, token-gated
  GET /api/status, GET /api/agent/status, GET /api/screen.png,
  GET /api/media/capabilities, GET /api/video/h264, GET /api/video/mp4,
  POST /api/webrtc/offer, GET/POST /api/webrtc/config,
  GET /api/webrtc/capture/probe,
  GET /api/webrtc/sessions, POST /api/webrtc/close, and GET /api/rtp/h264.
  HTTP POST /api/input is intentionally absent; remote
  control input now belongs to the WebRTC smartisax-input RTCDataChannel. The
  v0.agent0.15 Shell UI keeps the v0.agent0.12 MapLibre home/Native heading,
  Settings-folded Agent/Portal, Wireless ADB, and dock polish, keeps the
  native Dock quick switch section plus brightness slider, repairs the
  v0.agent0.13 lower-row reachability issue through handle expansion, and
  removes ShellActivity's unconditional screen-on/keep-awake flags so normal
  lock-screen transitions can work again. v0.agent0.15 is flashed/read-only
  PASS and has post-flash proof that the display can enter Asleep/OFF and wake
  back to Smartisax Shell. The
  live-flashed v0.agent0.10 Shell UI is the current read-only verified Agent MVP
  line on top of v0.agent0.9 and v0.portal6g; it proves the Smartisax
  AccessibilityService is enabled/bound, keeps the real Accessibility tree plus
  `click_node` action, keeps the Sidebar dynamic One Step app-node repair,
  shows `A11y Targets` in status, and adds target-aware finish verification
  after the target app is already foreground. The previous live v0.agent0.9
  Settings task proved the Agent can see `14 One Step apps / 1 Settings` and
  open Settings through `click_node(...)`; the accepted v0.agent0.10 rerun
  proved the finish gate now completes after Settings is foreground/visible,
  while also exposing the need for Shell status auto-refresh and One Step
  keyguard/readiness preflight. Earlier live-flashed
  v0.agent0.6/v0.agent0.7/v0.agent0.8 Shell UIs proved the accessibility tree,
  `getWindows()` overlay roots, and Sidebar top-strip app-node repair in that
  order. v0.portal6g browser UI is the prior read-only verified
  RVFC/media callback tail repair line on top of the 6f presentation-tail
  cadence line, 6e encoder/transport burst repair, 6d display wake guard, 6c
  visible-screenBox repair, and 6b draw-urgent marker boost lines. The previous
  6c real-Portal Chrome smoke
  proved the browser/WebRTC connection but failed on black pixels because the
  device display was asleep; 6d is flashed, read-only verified, and display
  probed with the source display awake/ON.
  It prefers the latency-aware
  `H264,AV1,VP9,H265` codec cascade for native WebRTC while keeping newer
  codecs available through explicit smoke/UI experiments. The live/source
  Portal line includes 60/90Hz runtime WebRTC tuning controls up to 90Hz input,
  event-time move-stream injection, input-priority projection frames,
  marker-burst reschedule, retained MP4/PNG diagnostics, explicit native WebRTC
  session close, canvas-presenter diagnostics, 60fps video transport pacing for
  the 1080/90 input profile, video-primary marker ROI probe diagnostics, and
  marker draw-pass synchronized capture boost/burst, draw-urgent marker boost
  that bypasses ordinary half-frame input boost spacing after marker OnDraw, a
  real Portal `.screenBox` CSS repair that avoids parent size containment
  clipping the video surface in Chrome/Safari, and a WebRTC session display
  wake guard.
  MediaProjection permissions are live-proven and the raw-Binder token repair
  is live-proven with
  createProjection=ok. The
  v0.portal6d display wake guard was live-flashed and read-only verified. Its
  real-Portal visual smoke in Chrome now passes with visible non-black H264
  video pixels and both input DataChannels open. The previous
  v0.portal6e-encoder-transport-burst candidate is flashed/read-only PASS.
  Its fresh-code strict smoke with `REDACTED_PAIRING_CODE` is diagnostic FAIL, but it proves
  1080/60 packetLossDelta 0. The previous
  v0.portal6f-presentation-tail-cadence candidate is flashed/read-only PASS.
  Safari fallback strict smoke passes, and in-app browser Chrome-side smoke
  with code `REDACTED_PAIRING_CODE` shows the remaining accepted blocker is 1080/60 RVFC gaps
  over 34ms = 123 against <=60; 1080/90 passes. The current live 6g candidate
  is flashed/read-only PASS and is the media callback tail repair to validate
  with the next fresh-code strict smoke.
  v0.portal6b strict smoke remains diagnostic FAIL: draw-urgent counters pass,
  but 1080/60 packet loss, RVFC gaps, and T2P tail still miss gates; 1080/90
  removes packet loss but still misses RVFC gap and T2P gates. v0.portal6b is
  the previous live/read-only performance boundary, v0.portal6a marker draw-sync
  is the previous draw-sync boundary, and v0.portal5z video-primary ROI probe is
  the previous
  diagnostic FAIL comparison boundary. The previous v0.portal5y strict smoke was not
  accepted because Chrome presentation/RVFC cadence and T2P tail latency still
  missed gates even though packet loss became zero on both profiles. The 5z
  smoke kept 1080/90 packet-loss delta at zero and RAF near 60fps, but RVFC
  cadence, gaps, and T2P tail still missed gates.
  v0.portal5o still proves the clean 1080/60 T2P target to beat, but 1080/30
  still misses the strict latency/presentation gate.
  v0.portal5n remains the smoke-tested queue-collapse comparison line, and
  v0.portal5m remains the earlier smoke-proven
  latency/follow-rate comparison baseline, v0.portal5l remains the marker and
  move-stream comparison baseline, and v0.portal5k.1 remains the pre-marker
  comparison baseline for 1080/30 and 1080/60 decode continuity.

current retained Smartisax sparse images:
  Previous physical Sidebar progress-visual ROM, now a retired standalone body,
  is
  `v0.sidebar-top-music.3.4`, APK sha256
  `54c27d35de7624f6ef8ff202658b4039e2770f99fcb31c8f40b0da904d47fa0b`.
  It removes the visible progress thumb, doubles the track to 8dp, adds a
  contrast veil/layered rounded rail, and retains the 48dp seek target. Its
  source, 33 Sidebar tests, 8 Preview tests, release/Lint, Kotlin ABI,
  classes2-only APK scope, emulator seek Preview, AVB/FEC/ext4, nine logical
  extents, raw retirement, and frozen flash-ready verification pass. Its
  system_b sha256 is
  `79a4c2ed60596bd89d6fee1b0e59222aa30c27d0e691d81ae431eca720e4ce87`.
  Historical sparse (permanently retired after manifest-hash verification on
  2026-08-11):
  `hard-rom/build/super-otatrust-v0.sidebar-top-music.3.4.sparse.img`, sha256
  `8ebde0783efe531a859fca8c7a5c12ae7aa720fb2492b1b7f66e7869e3cfde15`.
  Exact-confirmed connected preflight, B/unlocked/non-userspace guard, 9/9
  writes in 228.741 seconds, `misc` erase, reboot, boot-Keyguard, exact live
  APK/services hashes, UID 1000/PID 3210, system_server binding, four windows,
  and immediate plus approximately five-minute delayed health pass. The
  Previous physical and rejected MusicPlayer dark-mode sparse:
  `hard-rom/build/super-otatrust-v0.musicplayer-darkmode.0.sparse.img`, sha256
  `7683ff3acbf612623306bd5fe491864445db84d49374954395e0c2e613b79e25`.
  It changes only system_b, promotes the reviewed MusicPlayer 8.1.0 night
  resources with a hidden held-stock inode, and passes APK-only, AVB/FEC/ext4,
  nine-extent, raw-retirement, and frozen flash-ready gates. Exact-confirmed
  connected preflight, B/unlocked/non-userspace guard, 9/9 writes in 230.194
  seconds, `misc` erase, reboot, boot/package/hash, Keyguard/Launcher, root,
  Enforcing, immediate health, and approximately five-minute delayed health
  pass. Those windows did not launch the main activity and are invalidated by
  the later deterministic `Resources$NotFoundException` launch crashes. `.0`
  mixes a rebuilt `resources.arsc` with stale version-qualified stock ZIP paths;
  the closure audit rejects it with 931 missing reference paths, 931 extra
  stale paths, and 410 common-path byte mismatches. The previous physical and
  direct rollback `.1` repair
  starts again from `.3.4` and promotes the complete 1645-member rebuilt
  resource tree. APK/system_b/sparse hashes are
  `70fe7e478974ab94520b0eb5f4ad9438d0d56d51864219fc0112fa7bd1c4f4ee`,
  `3c4d07f4e6161c0425306c61b9080ed5c9cdb99ebf3b0816a03dbea316a440ca`,
  and `c20a92f93713f404aab72556f1db239c2b9c7cdc8493f15e0a6a2e39c8944679`.
  APK-only, known-bad regression, AVB/FEC/ext4, nine extents, raw retirement,
  and frozen flash-ready gates pass. Exact-confirmed connected preflight,
  B/unlocked/non-userspace guard, 9/9 writes in 229.615 seconds, `misc` erase,
  reboot, boot/package/hash, no-shadow, root, Enforcing, Keyguard, and short
  process-health gates pass. The current physical `.2` ROM starts from `.1`
  and promotes the targeted 1656-member queue/header/playback/icon night
  resource tree. APK/system_b/sparse hashes are
  `aab408c3cf5b5b6e6b78a8b5cbfa86be95518c692fbc1fe7dea616eae18c2e05`,
  `95278d2a128b1bb8fe7db4a2058666ac84875e47b31ab608a7e6c5757ec6168d`,
  and `1eadf884cd52a0773df9eabafd3f118ddb2c975d899a0731211ec31f13d5f1ea`.
  APK closure, AVB/FEC/ext4, nine extents, transient-raw retirement, and frozen
  flash-ready gates pass. After the first preflight safely stopped before
  mutation on the stale deleted `.3.4` rollback path, the mapping was repaired
  to `.1`; exact-confirmed connected preflight, B/unlocked/non-userspace guard,
  9/9 writes in 232.963 seconds, `misc` erase, reboot, boot/package/hash,
  no-shadow, root, Enforcing, Keyguard, and a stable 10-second process-health
  gate pass. After the `.3` build, the retained set is exactly direct rollback
  `.1`, current physical `.2`, and pending `.3`: three sparse, zero raw, zero
  free slots; rejected `.0` remains as reconstructive evidence only.
  `.2` launch/navigation is stable; its real-screen dark rendering is a scoped
  FAIL on queue, information headers, playback TitleBar, Settings tips, and
  shared OEM chrome. The `.3.3`, `.3.4`, and
  v0.4 bodies were permanently deleted at the user's request on 2026-08-11;
  their fixed hashes, scripts, manifests, and historical evidence remain.
  Scripts, manifests, SHA256SUMS, inspect reports, and source remain for retired
  variants. The rejected `.5` sparse body was deleted after explicit user
  confirmation and hash verification. The OEM restore and top-music `.1`
  sparse bodies were also permanently deleted after exact confirmation;
  reconstructive artifacts remain. `.2` was permanently deleted after exact
  confirmation to build `.3.2`; scripts, manifests, hashes, and reports remain.
  The previous physical `.3.1` sparse was permanently deleted after the user's
  exact `删除.3.1` selection on 2026-08-10; its APK, SHA256SUMS, builder,
  verifier, inspect reports, and source remain for reconstruction.
  The rejected `.3` previously passed
  first transport-blocked attempt, device reconnection allowed connected
  preflight, B/unlocked/non-userspace guard, 9/9 flash, `misc` erase, reboot,
  boot-Keyguard verification, and exact live hashes to pass. `.3` is rejected:
  delayed logs show three `SidebarMusicView` FATALs caused by missing
  `kotlin.enums.EnumEntriesKt` and two background ANRs; the first short health
  PASS is invalidated. Its local sparse body was permanently deleted after
  exact user confirmation; scripts, manifests, hashes, reports, and source
  remain for reconstruction. `.3.1` became the physical B-slot replacement
  before `.3.2`:
  its build, independent image verification, raw retirement, frozen
  flash-ready verifier, connected preflight, B/unlocked/non-userspace guard,
  9/9 writes in 231.773 seconds, `misc` erase, reboot, boot-Keyguard verifier,
  exact live artifacts, and three process-health windows including a
  five-minute delayed check pass. PID 3235 remained stable with zero target
  crash/ANR, fatal, or ABI markers. `.3.2` is now the physical B-slot image:
  exact-confirmed connected preflight, B/unlocked/non-userspace guard, 9/9
  writes in 228.707 seconds, `misc` erase, reboot, boot Keyguard, exact live
  APK/services hashes, UID 1000/PID 3249, system_server binding, four windows,
  and immediate plus approximately five-minute health windows pass with zero
  target crash/ANR, fatal, or ABI markers. `.3.3` is now the physical B-slot
  image: exact-confirmed connected preflight, B/unlocked/non-userspace guard,
  9/9 writes in 228.311 seconds, `misc` erase, reboot, boot-Keyguard, exact live
  APK/services hashes, UID 1000/PID 3257, system_server binding, four windows,
  and immediate plus approximately five-minute health windows pass with zero
  target crash/ANR, fatal, or ABI markers. `.0` remains
  rejected because its apparent process-health PASS was invalidated by the
  later deterministic ABI crash.

current Sidebar top-music repair line:
  `v0.sidebar-top-music.2` is the focused lyric/backdrop/FooDisplay repair on
  the live-proven `.1` carrier. The pure Kotlin player policy constrains long
  lyrics and applies deterministic blur; services.jar classes2.dex uses the
  existing display-aware DisplayContentSmtEx bridge while framework.jar stays
  unchanged. APK/services.jar/system_b/sparse hashes are
  `e042fa64184a67531f9ce6322329bcf0321d6d90b3a69c563ef44b4d420cda21`,
  `cb534702bc58ff6f541af51efa63fe0aea05ddd386a1621880be5c7db5f3a0d8`,
  `e0f3b387f4c6680c3e0ffcaa0303138c9b421a6b92ac82af99e03ce2eeeee85c`,
  and `112a9be45bf025aeeea5cbaaa4504b43c6e74a90318a4e83bed72185ecf82219`.
  Build, complete offline image verification, local/connected preflight,
  b/yes/no guard, 9/9 flash, boot-Keyguard read-only verification, exact live
  artifact hashes, and short health pass. Never claim visual, lyric geometry,
  or dictionary end-to-end acceptance before post-unlock interaction testing.

previous rejected Sidebar top-music physical line:
  `v0.sidebar-top-music.3` is the lyrics-first visual update on physical `.2`.
  APK/system_b/sparse hashes are
  `b90860e7df71d64d06b6c68b07145048c9c62b422339e5a0acb488bb9261b9ec`,
  `07901354c5704adc1b8f3009cca8bce1a8f0315c25285d8529048763b7425d07`,
  and `710136c17a172dec70fb6cc5b1cc71612955e6907d05cf01752d7443997f60d9`.
  Build, independent image verification, raw retirement, frozen flash-ready,
  connected preflight, B/unlocked/non-userspace guard, 9/9 writes in 231.605
  seconds, `misc` erase, reboot, and `1|_b|stopped|orange` pass. Live APK and
  services.jar hashes match; Sidebar initially runs as UID 1000/PID 3256 with
  system_server binding, four Providers, and normal boot Keyguard. Delayed
  evidence invalidates the early health PASS: PIDs 3256, 6096, and 6512 each
  throw `NoClassDefFoundError: kotlin.enums.EnumEntriesKt` while inflating
  `SidebarMusicView`, with two associated background ANRs. Final result is
  `FAIL_RUNTIME_SIDEBAR_TOP_MUSIC_3_KOTLIN_ENUM_ENTRIES`. `.2` remains the
  verified direct rollback; no rollback is authorized yet. The minimal `.3.1`
  repair is APK-ready: it replaces the enum with immutable integer constants,
  and the final-DEX gate now rejects both callable references and
  `kotlin/enums/EnumEntries` dependencies. The frozen `.3` dexdump is rejected
  with six EnumEntries rows; `.3.1` reports zero/zero. Its APK SHA-256 is
  `222374848286db995e99c60ad24061f145bdb42303c601f3cf7c19b6e5813700`,
  and only `classes2.dex` differs from `.3`. Its system_b and sparse SHA-256
  values are
  `f74f225a301b2ae01d4361bc55a7d381c71c62919fa404139eff5735ff382bc6`
  and `1677e1a3c80b8d3d70cd11277653cc064b9ced5ea6148abf5e821826b9e066c4`.
  The full offline ROM gate passes with AVB/FEC/ext4 and all nine partition
  extents verified; the transient raw image is retired. Exact-confirmed flash,
  boot, package/hash, Keyguard, framework binding, and three health windows
  including a five-minute delayed check pass; the old EnumEntries crash has
  not recurred. The local sparse
  `.3.2` changes only `classes2.dex` relative to `.3.1`, adding embedded FLAC/
  adjacent LRC lookup, same-track session merge, and Binder-first Smartisan
  seek. APK/system_b/sparse SHA-256 values are
  `3855e4171b209b3076aef7072e65547e774d45b6d4e4122dcf5d8366211c6ed8`,
  `b1209d42ee63a1b9bcfed296621543f1b90a7a04e2e333f992c6dbf12c09b3ae`,
  and `4a17544c2857531a982a20458cc87925975c775e075bddc3a6e866aa366baa5a`.
  Build/offline/flash/boot/artifact and delayed health gates pass. The user has
  since confirmed real lyric scrolling but rejected its 500 ms stepwise motion
  as insufficiently smooth and elegant. The 520 ms per-frame smoothstep repair
  is now physical as `.3.3`. Relative to `.3.2`
  only `classes2.dex` changes; Sidebar 31/31, Preview 8/8, release/Lint, OEM
  carrier/ABI, AVB/FEC/ext4, all nine sparse extents, transient-raw retirement,
  and frozen flash-ready gates pass. APK/system_b/sparse SHA-256 values are
  `0dfb91af85cf4c92f5db6e5028598eb1f1b5a02933f148ccb10e00645743cf67`,
  `476e6bf5bb36c0962a1cbdf972e4938c59ea156c5ae0cd0611af5767a51975ce`,
  and `a2b61d651ea6ddc10ae406f2c158f870b8f5973fe3c136c7dee30e0900ab7a7f`.
  Exact-confirmed connected preflight, b/yes/no guard, 9/9 writes in 228.311
  seconds, boot/artifact/framework verification, and immediate plus
  approximately five-minute delayed health pass. The user accepted the repaired
  lyric-motion quality, then exactly authorized permanent deletion of `.3.2`.
  The local sparse set is now exactly secondary rollback/comparison
  `v0.musicplayer-darkmode.1`, direct rollback `.2`, and current physical `.3`,
  with zero raw images and no retained slot free. Rejected comparison `.0` was the
  unique oldest non-current body and was permanently retired by the guarded
  helper after its manifest hash matched. `.2` now has stable user-authorized
  launch/navigation evidence but a scoped real-screen visual FAIL: queue,
  album/artist headers, playback TitleBar, Settings tips, and shared OEM chrome
  remain light or low-contrast; app-owned list/grid/playback bodies and several
  playback/list icons are dark/readable. APK-only
  `v0.musicplayer-darkmode.3` now fixes the queue's shared night color and adds
  a night-layout-only, exact class/ID runtime adapter for OEM TitleBar/list/
  switch/tips surfaces. Its isolated eight-class `classes2.dex` leaves the
  stock primary dex, Manifest, package/version, public IDs, carrier, and OEM v2
  block unchanged. Its `.3` sparse hash is
  `f14972aca860d82333d24dce170fd3344365c2323df5741a3452eb5018e4424d`;
  build, independent image, raw-retirement, and frozen flash-ready gates pass.
  After exact confirmation, connected preflight, b/yes/no, 9/9 writes in
  231.043 seconds, misc erase, B-slot boot, PackageManager path/hash/no-shadow,
  root/Enforcing/Keyguard, and stable short health pass. Physical launch and
  OEM rendering remain open. `.3.4` build, independent
  image, raw-retirement, frozen flash-ready,
  connected preflight, flash, boot/artifact/framework, and immediate plus
  approximately five-minute delayed health gates pass. `.3.2` APK, SHA256SUMS, scripts,
  manifests, and reports remain reconstructive evidence. Do not claim seek,
  control, MediaSession, or three-tool acceptance until the user completes
  those physical gates.

previous rejected Sidebar top-music line:
  `v0.sidebar-top-music.0` is built from the exact OEM-restored Sidebar carrier
  through `tools/r2-build-sidebar-top-music-apk.sh`. The carrier manifest,
  OEM `classes.dex`, and app-strip layout remain byte-identical; the builder
  changes only the two existing title-slot layouts and adds the isolated
  Kotlin player as `classes2.dex`. Eleven JVM tests, release lint/build,
  namespace isolation, ZIP/decode/signing boundary, shared UID, mount, and
  geometry checks pass. Final APK sha256 is
  `c33476c911a5593e01de91701a23ded207dedf6925052db24ba911fdf191d111`.
  The system_b sha256 is
  `ca39f3a1b93c07e456596aaf437e797651153c54888c3524a2f988fc01232e6d`;
  the sparse sha256 is
  `b7efa1be9ab581b03f185361f3bc9caf111d6ea1695c1dbb60e622626d20b0bc`.
  Independent ext4/fsck, AVB/FEC, APK scope, metadata, and nine-partition
  verification returns `PASS_OFFLINE_IMAGE_SIDEBAR_TOP_MUSIC_0`. The exact
  confirmed B-slot flash and boot gates pass.
  The earlier `PASS_POST_FLASH_HEALTH_SIDEBAR_TOP_MUSIC_0` is invalidated. Its
  line-local filter missed a multi-line `NoSuchMethodError`; targeted logcat
  proves the Kotlin 2.3.21 `FunctionReferenceImpl` ABI is incompatible with the
  OEM APK's older Kotlin runtime at `SidebarMusicView.onAttachedToWindow()`.
  The user observes an all-black One Step UI and `sidebar_content_area` never
  completes, so that top-music line is a functional FAIL. Do not claim
  visual, music, tool, or process-health acceptance.

current boot-Keyguard override:
  `persist.smartisax.skip_keyguard=0` was written after the user's exact
  confirmation. A fresh reboot reached `1|_b|stopped|orange` with no new
  SmartisaxKeyguard disable marker. Without input, KeyguardServiceDelegate is
  enabled/showing, KeyguardController reports showing, and Keyguard owns focus.
  Keep future post-flash boot verification Keyguard-aware; do not require the
  launcher to bypass Keyguard as a health condition. After the `.3.2` flash,
  `persist.smartisax.skip_keyguard` remains `0`, while `/data` reports
  `stay_on_while_plugged_in=3`; boot Keyguard passes, but automatic sleep while
  USB-powered is not accepted and requires separate write authorization.

local image-body cap:
  At rest, keep at most three `hard-rom/build/*.img` ROM bodies, counting sparse
  supers and raw partition intermediates together: current physical, one
  rollback, and at most one pending/comparison body. Raw bodies may exist only
  during active build/independent verification and must be retired after the
  sparse is accepted. Count both forms before any build. For an explicitly
  requested new ROM build, a full cap authorizes the guarded
  `tools/r2-retire-oldest-rom-body.sh --current-physical <variant> --execute`
  path: permanently delete only the unique oldest local sparse that is not the
  current physical image after its manifest hash matches. Keep scripts,
  manifests, hashes, and text reports. Stop for raw images, ambiguous age,
  hash mismatch, or no eligible non-current sparse. Never auto-delete the
  current physical image, a cold archive, or a source OTA ZIP. On 2026-08-09 the user explicitly
  retired four raw Sidebar system images and later permanently retired the
  `.1` sparse to build `.3`, permanently retired the rejected `.3` sparse to
  build `.3.1`, permanently retired `.2` to build `.3.2`, and then explicitly
  selected `.3.1` and later `.3.2` for permanent deletion. The later requested
  `.3.4` build filled the freed slot; later user-requested permanent v0.4 and
  `.3.3` deletions opened space for `v0.musicplayer-darkmode.0`; the user then
  requested `.1`, which occupied the final slot. For the explicitly requested
  `.2` build, the new guarded helper verified and permanently retired unique
  oldest non-current `.3.4`, then `.2` occupied the released slot. The later
  `.3` request ran the same helper again, permanently retired rejected `.0`,
  and filled the slot with `.3`, which was later exactly confirmed and flashed.
  Three retained bodies now remain: secondary rollback/comparison MusicPlayer
  `.1`, direct rollback `.2`, and current physical `.3`, with zero raw images
  and zero free slots.
  `.3.3` flash, boot, artifact, delayed health, and repaired lyric-motion
  quality passed before its body retirement. `.3.4` offline, connected
  preflight, 9/9 flash, boot,
  artifact/framework, and delayed health gates pass; physical seek, controls,
  progress visuals, and tool interaction remain pending manual acceptance.
  MusicPlayer `.0` connected preflight, 9/9 flash, boot/package/hash,
  Keyguard/Launcher, and pre-launch delayed health gates passed, but later main-
  activity crashes reject it. `.1` connected preflight, 9/9 flash, boot,
  PackageManager path/version/hash, no-shadow, Keyguard, root/Enforcing, and
  short process-health gates pass. `.2` then passes its connected preflight,
  9/9 flash, boot, exact PackageManager path/version/hash, no-shadow, Keyguard,
  root/Enforcing, and stable short process-health gates. `.2` main-activity
  launch/navigation is stable; real dark rendering is accepted only for the
  app-owned dark bodies and improved icons, while the scoped OEM/queue/header
  failures above remain open.

next Smartisax/HandShaker replacement step:
  Run a fresh-code in-app-browser or supported Chromium strict smoke through
  `tools/r2-portal6g-rvfc-media-tail-smoke.sh`. The acceptance target is still
  1080/60 RVFC gaps over 34ms <=60 while preserving packetLossDelta 0, low input
  ack, and T2P p95 near the 6f 125ms level. v0.portal6e proved the 1080/60
  packet-loss repair direction; v0.portal6f proved Safari PASS and the
  Chrome-side failure isolation; live v0.portal6g is the current media callback
  tail repair candidate.
  HTTP /api/input remains removed; debug/control fallbacks should use ADB rather
  than a separate LAN input route.

current accepted TextBoom/OCR base: v0.43e-textboom-codepath-arm64-runtime-repair
  TextBoom v3.2.2 is served from `/system/app/TextBoomArm32` with no
  `/data/app` shadow. The live line uses LocalPpOcrApi plus PP-OCRv6 small ONNX
  models, removes executable CsOcr/Intsig code, keeps manifest ocr_key after
  v0.43a proved manifest removal PackageManager-unsafe, resolves as
  primaryCpuAbi=arm64-v8a, and uses restored target arm64 runtime libs.

next TextBoom/OCR step:
  Continue from v0.43e. The next low-risk branch is CamScanner resource-string
  cleanup plus broader PP-OCR quality/memory regression. True arm32 forcing is
  now a separate PackageManager settings/cache/version or manifest ABI policy
  investigation. Do not remove manifest ocr_key again without a
  package-signature/manifest carrier plan.

next PackageManager/framework step:
  Continue from live-proven v0.portal2.3 services.jar behavior.
  PackageInstallerSmartisan remains parked for a later focused task.
  TextBoom-only ABI rederive/override remains pm2, and selected updated-system
  shadow repair remains pm3. Do not globally bypass signature checks,
  sharedUserId checks, or /data/app precedence.

USB cleanup status:
  v0.usb2-physical-cdrom-iso-delete is live-proven on B slot.
  /vendor/etc/cdrom_install.iso is absent, active USB configfs keeps MTP and
  ADB without mass_storage.0, and macOS shows no Smartisan transfer-tool volume.

cold archive: v0.2 no-appstore on SSDUSB; see docs/rom-archive.md before referencing old paths.
```

Do not make disk cleanup routine. Continue the ROM/reverse-engineering goal unless free space drops below 20 GiB or the user explicitly asks for cleanup.
