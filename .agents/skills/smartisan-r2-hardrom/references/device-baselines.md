# Device State And Baselines

This file was split from `../SKILL.md` so the skill entrypoint stays short.
Treat historical evidence here as a pointer to current docs and verifier reports; re-check live state before device work.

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

Always verify live state instead of assuming:

```bash
adb -s REDACTED_DEVICE_SERIAL shell 'getprop ro.boot.slot_suffix; getprop sys.boot_completed'
tools/r2-root.sh status
fastboot -s REDACTED_DEVICE_SERIAL getvar current-slot
fastboot -s REDACTED_DEVICE_SERIAL getvar is-userspace
```

## Current Physical And Stable Baselines

Previous physical test image:

```text
v0.sidebar-kotlin-rewrite
hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.sparse.img
sha256: 7c3aa9b707bf5cbf8f9716c998052e060e5d1034350fbfa69a6b8af4e1800eef
local image status: removed on 2026-08-03 after explicit cleanup confirmation;
                    reports and checksum evidence remain
status: confirmed B-slot flash, boot wait, dedicated read-only verifier, and
        short health audit PASS; first manual One Step entry diagnostic FAIL
        on 2026-08-03
proof: package path/hash, uid 1000, process, system_server service binding,
       four providers, four windows, Launcher/Keyguard, and zero target
       fatal/ABI markers
boundary: manual requests reach Kotlin Binder but are rejected as
          ACCESSIBILITY_ENABLED due eager-read startup incompatibility; not a
          functional or visual baseline
accepted rollback: v0.kg2-torch-observer-null-guard
  hard-rom/build/super-otatrust-v0.kg2-torch-observer-null-guard.sparse.img
  sha256: 160ce0055b33517db545e0c653d456b313f92c4449d0d22d9df56ccb50806362
```

Previous physical Sidebar compatibility candidate:

```text
v0.sidebar-kotlin-rewrite.1
hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.1.sparse.img
sha256: 52d4694d5912d812935116ee13683536d64104714a21c37e06eb4452d6d5e344
local image status: sparse and system_b removed on 2026-08-03 after explicit
                    cleanup confirmation; reports and checksum evidence remain
status: 34 JVM tests, release/R8, independent offline verification, confirmed
        B-slot flash, boot, and dedicated read-only device verification PASS
repair: observer-driven accessibility state plus bounded framework registration
live boundary: framework registration retries exhaust because this ROM has no
               global ServiceManager sidebar entry; bound zoom path is healthy;
               first attempt correctly hit KEYGUARD_SHOWING before dismiss;
               unlocked retry entered type-2 with top/side windows visible
result: PASS_MANUAL_ENTRY_SIDEBAR_KOTLIN_REWRITE_1_UNLOCKED
evidence: hard-rom/inspect/v0.sidebar-kotlin-rewrite.1/verify-manual-entry-unlocked-20260803-172208.txt
```

Previous physical Sidebar second-half candidate:

```text
v0.sidebar-kotlin-rewrite.2
hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.2.sparse.img
sha256: 5be1000ed07277c7ab107efde706e17347b267f1093ddf6a7915f10a2df6b523
status: 37 JVM tests, release/R8, independent offline image verification,
        connected preflight, B-slot flash, boot, and read-only device PASS
scope: pure app-strip reorder, stock weight normalization, batched Provider
       persistence, 20-app limit, and enter/exit/opposite-side re-entry contract
results: PASS_OFFLINE_IMAGE_SIDEBAR_KOTLIN_REWRITE_2
         PASS_OFFLINE_PREFLIGHT_SIDEBAR_KOTLIN_REWRITE_2
         connected preflight exit 0
         PASS_READ_ONLY_SIDEBAR_KOTLIN_REWRITE_2
         PASS_POST_FLASH_HEALTH_SIDEBAR_KOTLIN_REWRITE_2_WITH_OPTIONAL_REGISTRATION_EXHAUSTED
physical boundary: B slot previously ran .2; PID 3326/UID 1000, system_server binding,
                   four providers/windows, zero target crash/ABI markers;
                   manual reorder/persistence and right exit/reentry pass;
                   framework reason-100 type-1 entry and exact left geometry pass
gesture boundary: squeeze/smart-key is fixed-right by OEM design; use the
                  upper-left diagonal gesture from hidden state for type 1
interaction result: PASS_MANUAL_INTERACTION_SIDEBAR_KOTLIN_REWRITE_2
evidence: hard-rom/inspect/v0.sidebar-kotlin-rewrite.2/type1-trace/type1-geometry-v0.sidebar-kotlin-rewrite.2-20260803-185758.txt
```

Previous physical Sidebar visual-restoration candidate:

```text
v0.sidebar-kotlin-rewrite.3
hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.3.sparse.img
sha256: 9376a83f033d9afc2d566fa1ece62c3e0ad1b3f9970d1791835f535a11584806
system_b sha256: 0ddab8270b4d708680d8224b8430bed31efc2648c558038cf03dd1a28809d5b7
APK sha256: 0400c3d0d96e53dbf9e9961d82cac3846bf88d4aebfbf24bce76418b9d9ea399
status: 39 JVM tests and release/R8 pass; builder, independent offline image
        verifier, connected preflight, confirmed B-slot flash, boot, and
        dedicated read-only device verification pass
scope: pure visual planner; stock bottom-aligned top strip, 45 dp icon-only
       tools, retained stock tool order/assets, and three task_view_bg cells
results: PASS_OFFLINE_IMAGE_SIDEBAR_KOTLIN_REWRITE_3
         PASS_OFFLINE_PREFLIGHT_SIDEBAR_KOTLIN_REWRITE_3
         PASS_FASTBOOT_GUARD_SIDEBAR_KOTLIN_REWRITE_3
         PASS_FLASH_COMMANDS_SIDEBAR_KOTLIN_REWRITE_3
         PASS_BOOT_WAIT_SIDEBAR_KOTLIN_REWRITE_3
         PASS_READ_ONLY_SIDEBAR_KOTLIN_REWRITE_3
physical boundary: B slot previously ran .3; live APK hash matches; PID 3254/UID 1000,
                   system_server binding, four providers/windows, root,
                   SELinux, Launcher, and Keyguard gates pass
visual boundary: left/right entry and shell simplification pass, but 1:1 fails;
                 top colors differ, the strip is 5 px low, and the planner's
                 268 px/5 px task geometry differs from OEM 267 px/6 px
evidence: hard-rom/inspect/v0.sidebar-kotlin-rewrite.3/verify-v0.sidebar-kotlin-rewrite.3-device-read-only-20260803-195146.txt
visual evidence: hard-rom/inspect/v0.sidebar-kotlin-rewrite.3/visual-live-20260803-1947/visual-comparison-v0.sidebar-kotlin-rewrite.3.txt
```

Previous physical Sidebar pixel correction:

```text
v0.sidebar-kotlin-rewrite.4
hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.4.sparse.img
sha256: e2c4f0e111800b713543da1b3bd23983e9dca575306eb16e7e3333eb5d42974a
system_b sha256: 377f4b943ab84d57b0b46cc99cb8d9a50c230c9f05b7a3db5f6e9db9ca4c3c3a
APK sha256: c499ae8ab90b5797b90e434c64608dd84e592919b7722809fb71f4d4a8db66ac
status: 39 JVM tests and release/R8 pass; builder, independent offline image
        verifier, connected preflight, flash, boot, dedicated device verifier,
        and short health gate pass
scope: visual shell only; black top base, retained 5 px content-bottom gap,
       and exact 267x579 px task cells with literal 6 px spacing
results: PASS_OFFLINE_IMAGE_SIDEBAR_KOTLIN_REWRITE_4
         PASS_OFFLINE_PREFLIGHT_SIDEBAR_KOTLIN_REWRITE_4
         PASS_FASTBOOT_GUARD_SIDEBAR_KOTLIN_REWRITE_4
         PASS_FLASH_COMMANDS_SIDEBAR_KOTLIN_REWRITE_4
         PASS_BOOT_WAIT_SIDEBAR_KOTLIN_REWRITE_4
         PASS_READ_ONLY_SIDEBAR_KOTLIN_REWRITE_4
         PASS_POST_FLASH_HEALTH_SIDEBAR_KOTLIN_REWRITE_4_WITH_OPTIONAL_REGISTRATION_EXHAUSTED
functional boundary: immutable reducer, accessibility compatibility,
                     registration retry, Binder, Provider persistence,
                     app-strip policy, and gesture propagation are unchanged
live boundary: physical B slot previously ran .4; exact APK hash, UID 1000/PID 3236,
               system_server binding, four providers/windows, root, SELinux,
               Launcher, Keyguard, and 10-second stability pass; left/right 1:1
               screenshots remain manual
evidence: hard-rom/inspect/v0.sidebar-kotlin-rewrite.4/verify-v0.sidebar-kotlin-rewrite.4-device-read-only-20260803-202723.txt
```

Current Sidebar OEM comparison/rollback:

```text
v0.sidebar-oem-restore
hard-rom/build/super-otatrust-v0.sidebar-oem-restore.sparse.img
sha256: 67f14b2e06381395c0dd4d6337112687ac6f8a4322019c40533d011be7568437
system_b sha256: e209c5353690284b873aacb671db81a431768ea2cd834f99b16e8a06ea273cbe
APK sha256: 2ceb4dca8d6e9b2c709cf19064b064d3376e24a12190592ca3cf969cdf6206af
scope: restore only Sidebar.apk to the direct pre-Kotlin kg2 OEM payload;
       retain all eight non-system_b logical partitions from .5
results: PASS_OFFLINE_IMAGE_SIDEBAR_OEM_RESTORE
         PASS_FASTBOOT_GUARD_SIDEBAR_OEM_RESTORE
         PASS_FLASH_COMMANDS_SIDEBAR_OEM_RESTORE
         PASS_BOOT_WAIT_SIDEBAR_OEM_RESTORE
         PASS_READ_ONLY_SIDEBAR_OEM_RESTORE
         PASS_POST_FLASH_HEALTH_SIDEBAR_OEM_RESTORE
physical boundary: B slot runs OEM restore; 9/9 writes in 230.369 seconds,
                   misc erased, boot reached 1|_b|stopped|orange
live boundary: UID 1000/PID 3291, system_server binding, four Providers/windows,
               root, SELinux, Launcher, Keyguard, and 10-second stability pass.
               OEM visuals and PIN/recent/dictionary remain manual gates.
evidence: hard-rom/inspect/v0.sidebar-oem-restore/verify-v0.sidebar-oem-restore-device-read-only-20260808-152824.txt
```

Previous rejected Sidebar top-music line:

```text
v0.sidebar-top-music.0
hard-rom/build/super-otatrust-v0.sidebar-top-music.0.sparse.img
sha256: b7efa1be9ab581b03f185361f3bc9caf111d6ea1695c1dbb60e622626d20b0bc
system_b sha256: ca39f3a1b93c07e456596aaf437e797651153c54888c3524a2f988fc01232e6d
APK sha256: c33476c911a5593e01de91701a23ded207dedf6925052db24ba911fdf191d111
results: PASS_OFFLINE_IMAGE_SIDEBAR_TOP_MUSIC_0
         PASS_FASTBOOT_GUARD_SIDEBAR_TOP_MUSIC_0
         PASS_FLASH_COMMANDS_SIDEBAR_TOP_MUSIC_0
         PASS_BOOT_WAIT_SIDEBAR_TOP_MUSIC_0
         PASS_POST_FLASH_HEALTH_SIDEBAR_TOP_MUSIC_0 (invalidated false PASS)
physical boundary: B slot runs top music; 9/9 writes in 228.514 seconds,
                   misc erased, boot reached 1|_b|stopped|orange
live boundary: UID 1000, system_server binding, four Providers, root, and
               SELinux remain proven. Targeted logcat later reproduced a
               main-thread FunctionReferenceImpl NoSuchMethodError caused by
               the new Kotlin ABI against the OEM runtime. The user observes
               all-black One Step and sidebar_content_area never completes.
               There is no process-health, full read-only, UI, lyrics,
               controls, playback, or tool acceptance claim.
evidence: hard-rom/inspect/v0.sidebar-top-music.0/verify-v0.sidebar-top-music.0-device-read-only-20260808-185941.txt
health: hard-rom/inspect/v0.sidebar-top-music.0/health-v0.sidebar-top-music.0-20260808-185952.txt
```

Previous physical Sidebar top-music minimum repair:

```text
v0.sidebar-top-music.1
hard-rom/build/super-otatrust-v0.sidebar-top-music.1.sparse.img
sha256: 7236b37a0e5e89080b7b9344bf73a3c835c5fdd45ed7c4c70e033a478403d365
system_b sha256: 8163254176a50ef309ed63a869908c67e25ba7d31c14805480cbc4d7ddf57e14
APK sha256: e5b3a52cd4b597467abf0ecfff2ab235c5c3da0cb062bb8fbac5fd2107094d76
scope: preserve .0 UI/music/core and OEM carrier; replace callable references
       with explicit lambdas/calls; add final-DEX and multi-line fatal gates
results: PASS_BUILD_SIDEBAR_TOP_MUSIC_1
         PASS_OFFLINE_IMAGE_SIDEBAR_TOP_MUSIC_1
         PASS_FASTBOOT_GUARD_SIDEBAR_TOP_MUSIC_1
         PASS_FLASH_COMMANDS_SIDEBAR_TOP_MUSIC_1
         PASS_BOOT_WAIT_SIDEBAR_TOP_MUSIC_1
         PASS_READ_ONLY_SIDEBAR_TOP_MUSIC_1_BOOT_KEYGUARD
         PASS_POST_FLASH_HEALTH_SIDEBAR_TOP_MUSIC_1
ABI proof: old .0 dexdump rejected with 10 callable-reference rows;
           .1 classes2.dex reports kotlin_callable_reference_count=0
physical boundary: B slot runs .1; 9/9 writes in 230.141 seconds, misc erased,
                   boot reached 1|_b|stopped|orange; live APK hash, UID 1000,
                   PID 3271, system_server binding, four Providers/windows,
                   root, SELinux, and showing Keyguard pass; PID remains stable
                   with zero target crash/ANR, fatal, or ABI markers
manual boundary: post-unlock black-screen, visual, music, lyrics, controls,
                 and three One Step tools remain unverified
evidence: hard-rom/inspect/v0.sidebar-top-music.1/verify-v0.sidebar-top-music.1-device-read-only-20260808-202500.txt
health: hard-rom/inspect/v0.sidebar-top-music.1/health-v0.sidebar-top-music.1-20260808-202526.txt
```

Current physical Sidebar top-music visual line:

```text
v0.sidebar-top-music.3
hard-rom/build/super-otatrust-v0.sidebar-top-music.3.sparse.img
sha256: 710136c17a172dec70fb6cc5b1cc71612955e6907d05cf01752d7443997f60d9
system_b sha256: 07901354c5704adc1b8f3009cca8bce1a8f0315c25285d8529048763b7425d07
APK sha256: b90860e7df71d64d06b6c68b07145048c9c62b422339e5a0acb488bb9261b9ec
services.jar sha256: cb534702bc58ff6f541af51efa63fe0aea05ddd386a1621880be5c7db5f3a0d8
scope: lyrics-first immersive/control visual, lyric blur, tactile plate-free
       transport glyphs, bottom-flush persistent draggable seek track
results: PASS_OFFLINE_IMAGE_SIDEBAR_TOP_MUSIC_3
         PASS_OFFLINE_FLASH_READY_SIDEBAR_TOP_MUSIC_3
         PASS_FASTBOOT_GUARD_SIDEBAR_TOP_MUSIC_3
         PASS_FLASH_COMMANDS_SIDEBAR_TOP_MUSIC_3
         PASS_BOOT_WAIT_SIDEBAR_TOP_MUSIC_3
         PASS_READ_ONLY_SIDEBAR_TOP_MUSIC_3_BOOT_KEYGUARD
         PASS_POST_FLASH_HEALTH_SIDEBAR_TOP_MUSIC_3 (invalidated)
         FAIL_RUNTIME_SIDEBAR_TOP_MUSIC_3_KOTLIN_ENUM_ENTRIES
physical boundary: B slot runs .3; 9/9 writes in 231.605 seconds, misc erased,
                   boot reached 1|_b|stopped|orange; exact APK/services hashes,
                   UID 1000/PID 3256, system_server binding, four Providers,
                   root, SELinux, and showing Keyguard pass; delayed logs then
                   show repeated SidebarMusicView inflation FATALs and ANRs
runtime failure: MusicPresentationMode enum resolves kotlin.enums.EnumEntriesKt,
                 which is absent from the OEM Kotlin runtime. Do not proceed
                 to manual visual/interaction acceptance on .3.
evidence: hard-rom/inspect/v0.sidebar-top-music.3/verify-v0.sidebar-top-music.3-device-read-only-20260809-155526.txt
health: hard-rom/inspect/v0.sidebar-top-music.3/health-v0.sidebar-top-music.3-20260809-155558.txt
failure: hard-rom/inspect/v0.sidebar-top-music.3/runtime-failure-v0.sidebar-top-music.3-20260809-160021.txt
```

Previous physical Sidebar top-music compatibility repair and direct rollback:

```text
v0.sidebar-top-music.3.1
APK: hard-rom/build/apk/com.smartisanos.sidebar-top-music.3.1-v2cert.apk
APK sha256: 222374848286db995e99c60ad24061f145bdb42303c601f3cf7c19b6e5813700
classes2.dex sha256: 9b821c529ab0d4b5c14f0412d5be4c58d814202db55f31386b3348dfa08a0ee0
system_b sha256: f74f225a301b2ae01d4361bc55a7d381c71c62919fa404139eff5735ff382bc6
sparse: hard-rom/build/super-otatrust-v0.sidebar-top-music.3.1.sparse.img
sparse sha256: 1677e1a3c80b8d3d70cd11277653cc064b9ced5ea6148abf5e821826b9e066c4
scope: preserve .3 visual/layout/interaction code; replace only the enum mode
       representation with immutable integer constants; extend final-DEX ABI
       rejection to Kotlin EnumEntries as well as callable references
results: 20/20 JVM tests, release, Lint, APK carrier/signing PASS
         known-bad .3 ABI gate rejected with EnumEntries count 6
         .3.1 callable-reference count 0 and EnumEntries count 0
         .3 -> .3.1 APK changed member only classes2.dex
         PASS_APK_SIDEBAR_TOP_MUSIC_3_1_ENUM_FREE_COMPATIBILITY
         PASS_BUILD_SIDEBAR_TOP_MUSIC_3_1
         PASS_OFFLINE_IMAGE_SIDEBAR_TOP_MUSIC_3_1
         PASS_OFFLINE_FLASH_READY_SIDEBAR_TOP_MUSIC_3_1
         PASS_FASTBOOT_GUARD_SIDEBAR_TOP_MUSIC_3_1
         PASS_FLASH_COMMANDS_SIDEBAR_TOP_MUSIC_3_1
         PASS_BOOT_WAIT_SIDEBAR_TOP_MUSIC_3_1
         PASS_READ_ONLY_SIDEBAR_TOP_MUSIC_3_1_BOOT_KEYGUARD
         PASS_POST_FLASH_HEALTH_SIDEBAR_TOP_MUSIC_3_1
ROM boundary: the rejected .3 sparse was permanently deleted after exact user
              confirmation; its reconstructive evidence remains. The .3.1 raw
              was retired after independent verification. AVB/FEC/ext4, APK
              scope, and all nine partition extents pass; final free blocks
              are 23799. Connected preflight, B/unlocked/non-userspace guard,
              9/9 writes in 231.773 seconds, misc erase, reboot, and
              1|_b|stopped|orange pass. Exact live APK/services hashes, UID
              1000/PID 3235, system_server binding, four Providers/windows,
              root, Enforcing, and showing Keyguard pass. Three health windows,
              including a five-minute delayed check, keep PID stable with zero
              target crash/ANR, fatal, or ABI markers. Final visual/interaction
              acceptance remains manual.
evidence: hard-rom/inspect/v0.sidebar-top-music.3.1/verify-v0.sidebar-top-music.3.1-apk-20260809-162225.txt
offline: hard-rom/inspect/v0.sidebar-top-music.3.1/verify-v0.sidebar-top-music.3.1-offline-image-20260809-163106.txt
flash-ready: hard-rom/inspect/v0.sidebar-top-music.3.1/verify-v0.sidebar-top-music.3.1-flash-ready-20260809-163400.txt
flash: hard-rom/inspect/v0.sidebar-top-music.3.1/flash-v0.sidebar-top-music.3.1-20260809-165016.txt
device: hard-rom/inspect/v0.sidebar-top-music.3.1/verify-v0.sidebar-top-music.3.1-device-read-only-20260809-165534.txt
health: hard-rom/inspect/v0.sidebar-top-music.3.1/health-v0.sidebar-top-music.3.1-20260809-170031.txt
```

Current physical Sidebar top-music real-input repair:

```text
v0.sidebar-top-music.3.2
APK: hard-rom/build/apk/com.smartisanos.sidebar-top-music.3.2-v2cert.apk
APK sha256: 3855e4171b209b3076aef7072e65547e774d45b6d4e4122dcf5d8366211c6ed8
classes2.dex sha256: 5fa0b9ffa80280745d3ba230c1ae19210075e3702808583b8ea805e2020335a3
system_b sha256: b1209d42ee63a1b9bcfed296621543f1b90a7a04e2e333f992c6dbf12c09b3ae
sparse: hard-rom/build/super-otatrust-v0.sidebar-top-music.3.2.sparse.img
sparse sha256: 4a17544c2857531a982a20458cc87925975c775e075bddc3a6e866aa366baa5a
scope: preserve the live-proven .3.1 visual and enum-free ABI boundary; change
       only classes2.dex to add bounded embedded-FLAC/adjacent-LRC resolution,
       same-track MediaSession/Binder merge, and Binder-first Smartisan seek
results: Sidebar 26/26 and Preview 8/8 JVM tests, release/Lint PASS
         .3.1 -> .3.2 APK changed member only classes2.dex
         new Kotlin runtime symbols 0; callable-reference/EnumEntries 0/0
         PASS_APK_SIDEBAR_TOP_MUSIC_3_2_REAL_DEVICE_BRIDGES
         PASS_BUILD_SIDEBAR_TOP_MUSIC_3_2
         PASS_OFFLINE_IMAGE_SIDEBAR_TOP_MUSIC_3_2
         PASS_OFFLINE_FLASH_READY_SIDEBAR_TOP_MUSIC_3_2
         PASS_FASTBOOT_GUARD_SIDEBAR_TOP_MUSIC_3_2
         PASS_FLASH_COMMANDS_SIDEBAR_TOP_MUSIC_3_2
         PASS_BOOT_WAIT_SIDEBAR_TOP_MUSIC_3_2
         PASS_READ_ONLY_SIDEBAR_TOP_MUSIC_3_2_BOOT_KEYGUARD
         PASS_POST_FLASH_HEALTH_SIDEBAR_TOP_MUSIC_3_2
ROM boundary: .2 sparse was permanently deleted after exact user confirmation;
              .3.2 raw retired after independent verification. AVB/FEC/ext4,
              APK scope, and all nine extents pass; final free blocks are
              21970. Connected preflight, B/unlocked/non-userspace guard, 9/9
              writes in 228.707 seconds, misc erase, reboot, and
              1|_b|stopped|orange pass.
live boundary: exact live APK/services hashes, UID 1000/PID 3249,
               system_server binding, four Providers/windows, root, Enforcing,
               and showing Keyguard pass. Immediate and approximately
               five-minute health windows keep PID stable with zero target
               crash/ANR, fatal, or ABI markers. Boot had zero active
               MediaSessions; real lyric scrolling and seek dragging remain
               manual. persist.smartisax.skip_keyguard=0, but current /data
               stay_on_while_plugged_in=3 means USB-powered auto-sleep is not
               accepted and was not modified.
flash: hard-rom/inspect/v0.sidebar-top-music.3.2/flash-v0.sidebar-top-music.3.2-20260810-184834.txt
device: hard-rom/inspect/v0.sidebar-top-music.3.2/verify-v0.sidebar-top-music.3.2-device-read-only-20260810-185346.txt
health: hard-rom/inspect/v0.sidebar-top-music.3.2/health-v0.sidebar-top-music.3.2-20260810-185807.txt
```

Previous physical Sidebar top-music focused repair:

```text
v0.sidebar-top-music.2
hard-rom/build/super-otatrust-v0.sidebar-top-music.2.sparse.img
sha256: 112a9be45bf025aeeea5cbaaa4504b43c6e74a90318a4e83bed72185ecf82219
system_b sha256: e0f3b387f4c6680c3e0ffcaa0303138c9b421a6b92ac82af99e03ce2eeeee85c
APK sha256: e042fa64184a67531f9ce6322329bcf0321d6d90b3a69c563ef44b4d420cda21
services.jar sha256: cb534702bc58ff6f541af51efa63fe0aea05ddd386a1621880be5c7db5f3a0d8
scope: focused pure lyric-layout/blurred-backdrop policy plus display-aware
       FooDisplay DisplayContentSmtEx services bridge; framework.jar unchanged
results: PASS_BUILD_SIDEBAR_TOP_MUSIC_2
         PASS_OFFLINE_IMAGE_SIDEBAR_TOP_MUSIC_2_COMPLETE
         PASS_OFFLINE_PREFLIGHT_SIDEBAR_TOP_MUSIC_2
         PASS_FASTBOOT_GUARD_SIDEBAR_TOP_MUSIC_2
         PASS_FLASH_COMMANDS_SIDEBAR_TOP_MUSIC_2
         PASS_BOOT_WAIT_SIDEBAR_TOP_MUSIC_2
         PASS_READ_ONLY_SIDEBAR_TOP_MUSIC_2_BOOT_KEYGUARD
         PASS_POST_FLASH_HEALTH_SIDEBAR_TOP_MUSIC_2
physical boundary: B slot runs .2; 9/9 writes in 229.819 seconds, misc erased,
                   boot reached 1|_b|stopped|orange; exact APK/services hashes,
                   UID 1000/PID 3370, system_server binding, four Providers/
                   windows, root, SELinux, and showing Keyguard pass; PID is
                   stable with zero target crash/ANR, fatal, or ABI markers
manual boundary: unlocked top-player visual, long-lyric geometry, blurred
                 background, transport, and recent-items pass. Dictionary
                 reaches a real Settings ViewRoot and returns text:Hello, but
                 no visible definition card appears and zoomed-task pointer
                 coordinates remain unmapped; dictionary is partial
evidence: hard-rom/inspect/v0.sidebar-top-music.2/verify-v0.sidebar-top-music.2-device-read-only-20260808-222157.txt
health: hard-rom/inspect/v0.sidebar-top-music.2/health-v0.sidebar-top-music.2-20260808-222213.txt
interaction: hard-rom/inspect/v0.sidebar-top-music.2/interaction-20260809-unlocked/result.md
latest health: hard-rom/inspect/v0.sidebar-top-music.2/health-v0.sidebar-top-music.2-20260809-120347.txt
```

Previous physical Sidebar visual/tool correction:

```text
v0.sidebar-kotlin-rewrite.5
hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.5.sparse.img
sha256: ddd55d57bc91c656d4ca0ca46560aab30181e588cf2d485273e96e276731c129
system_b sha256: e1cc0458ef7bc7be65bdd21d95d258d88f090f985615646fffb58062e9b1e21d
APK sha256: 54399ae9e132f16a1e3b380be78009d9e4d924073eab4d53429f3a0b30d69657
status: 15 test classes/47 JVM tests, release/R8, classes.dex-only carrier,
        independent offline image verification, local preflight, confirmed
        B-slot flash, boot, delayed device verifier, and health gate pass
scope: retained task background underlay, stock app slot/frame/content ratio,
       and pure-policy PIN/recent/dictionary restoration with thin OEM adapters
results: PASS_OFFLINE_IMAGE_SIDEBAR_KOTLIN_REWRITE_5
         PASS_OFFLINE_PREFLIGHT_SIDEBAR_KOTLIN_REWRITE_5
         PASS_FASTBOOT_GUARD_SIDEBAR_KOTLIN_REWRITE_5
         PASS_FLASH_COMMANDS_SIDEBAR_KOTLIN_REWRITE_5
         PASS_BOOT_WAIT_SIDEBAR_KOTLIN_REWRITE_5
         PASS_READ_ONLY_SIDEBAR_KOTLIN_REWRITE_5
         PASS_POST_FLASH_HEALTH_SIDEBAR_KOTLIN_REWRITE_5_WITH_OPTIONAL_REGISTRATION_EXHAUSTED
physical boundary: B slot runs .5; 9/9 writes in 233.920 seconds, misc erased,
                   boot reached 1|_b|stopped|orange
live boundary: exact APK hash, UID 1000/PID 3277, system_server binding, four
               Providers/windows, root, SELinux, Launcher, Keyguard, and
               10-second stability pass. The first verifier at about two
               seconds saw only two windows; the delayed rerun passed all four.
               Task seams, icon spacing, pixel parity, and all three top-tool
               interactions remain user/manual checks.
evidence: hard-rom/inspect/v0.sidebar-kotlin-rewrite.5/verify-v0.sidebar-kotlin-rewrite.5-device-read-only-20260803-222202.txt
```

Fast local rollback:

```text
v0.4 hard debloat
hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img
sha256: 313ec839f962a6ed5fddadc8c2180f40912b86da4c40f27f90bcb75e2fd4bfc5
result: boot_completed=1, slot=_b, root available, launcher focused
```

Current local large-image retention after the latest cleanup:

```text
keep as direct flash/rollback targets:
  hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img
  hard-rom/build/super-otatrust-v0.sidebar-top-music.3.1.sparse.img
  hard-rom/build/super-otatrust-v0.sidebar-top-music.3.2.sparse.img

v0.4 is the cold rollback baseline. `.3.1` is the direct rollback and its
build/offline/preflight/flash/boot/read-only/health gates pass. Rejected `.3`
failed delayed runtime health on missing `kotlin.enums.EnumEntriesKt`; its
local sparse body was permanently deleted after exact user confirmation, while
scripts, manifests, hashes, reports, and source remain for reconstruction.
`.3.1` was the previous physical compatibility repair with sparse SHA-256
`1677e1a3c80b8d3d70cd11277653cc064b9ced5ea6148abf5e821826b9e066c4`;
build, independent offline image verification, raw retirement, frozen
flash-ready, connected preflight, exact-confirmed flash, boot-Keyguard,
artifact, and three health gates including a five-minute delayed check pass.
`.3.2` is the current physical real-input repair with sparse SHA-256
`4a17544c2857531a982a20458cc87925975c775e075bddc3a6e866aa366baa5a`;
its build, offline, exact-confirmed flash, boot-Keyguard, artifact, and
approximately five-minute delayed health gates pass. Real lyric/seek interaction
is pending.
The OEM-restore and `.1` sparse bodies were permanently deleted after exact
confirmation while reconstructive artifacts were retained. `.0` was rejected
and its sparse was moved to macOS Trash after exact hash verification.

removed on 2026-08-07 while retaining scripts, manifests, hashes, and reports:
  v0.kg2-torch-observer-null-guard sparse and system_b
  v0.kg2-native-dock-visual-restoration-v74 sparse
  v0.sidebar-kotlin-rewrite.3 sparse
  v0.sidebar-kotlin-rewrite.4 sparse and system_b
  v0.sidebar-kotlin-rewrite.5 system_b intermediate
removed on 2026-08-08 after explicit confirmation while retaining scripts,
manifests, hashes, and reports:
  v0.sidebar-kotlin-rewrite.5 sparse
  v0.sidebar-top-music.0 sparse (moved to macOS Trash; recoverable)
  v0.sidebar-oem-restore sparse (permanent deletion; reconstructible)
removed on 2026-08-09 after exact confirmation while retaining SHA256SUMS,
scripts, manifests, and reports:
  v0.sidebar-oem-restore system_b raw
  v0.sidebar-top-music.0 system_b raw
  v0.sidebar-top-music.1 system_b raw
  v0.sidebar-top-music.2 system_b raw
  v0.sidebar-top-music.1 sparse (permanent deletion; reconstructible)
  v0.sidebar-top-music.3 sparse (permanent deletion; reconstructible)
removed on 2026-08-10 after exact confirmation while retaining SHA256SUMS,
scripts, manifests, and reports:
  v0.sidebar-top-music.2 sparse (permanent deletion; reconstructible)
result: exactly three large build image bodies remain; retained sparse hashes
        were fully rechecked and match v0.4, direct rollback top-music .3.1,
        and current physical top-music .3.2. The .3, .3.1, and .3.2 raw system
        images were transient and retired after independent verification.
Check docs/rom-archive.md before assuming a historical sparse path exists.
```

Storage cleanup policy:

```text
Hard cap at rest: keep no more than three large ROM image bodies under
hard-rom/build, counting both complete super-*.sparse.img files and raw
partition *.img intermediates. Reserve the roles for current physical, one
rollback, and at most one pending/comparison body. Raw images may exist only
transiently during active build/verification and must be retired after the
sparse is accepted. Count both forms before every image build. If the retained
cap is occupied, stop and require the user's explicit choice of an exact body
to archive or delete. Never silently overwrite or remove one. Preserve scripts,
manifests, hashes, and text evidence when retiring the binary body. Source OTA
ZIPs outside hard-rom/build are archives and do not occupy these build slots.

Do not make broader disk cleanup routine. Continue the ROM/reverse-engineering
goal unless free space drops below 20 GiB or the user explicitly asks for
cleanup.
```

Offline candidates, not flashed or live-verified:

```text
v0.5-control
hard-rom/build/super-otatrust-v0.5-control-exact-current.sparse.img
sha256: 6acf9ed5e9f14bc1ef6f2a2a87af9006176ad2cc4862b909fc2fb7b57f5a1fa8
purpose: add SmartisaxControls privileged dark-mode/QS validation app.

v0.6-settings-noop
hard-rom/build/super-otatrust-v0.6-settings-noop-exact-current.sparse.img
sha256: a06c2e81862c837bef53a4dc2f67c5dea7f0acf78dc7fbbecb6ae4ece26483db
purpose: replace SettingsSmartisan.apk with an original-cert-readable no-op
         probe before real Settings/locale patches. Rebuilt with the
         shared_blocks-safe held-stock-inode replacement path. Historical
         v0.4-based gate; use v0.25 for the current v0.24 dark-mode line.

v0.25-settings-noop-on-v0.24
hard-rom/build/super-otatrust-v0.25-settings-noop-on-v0.24-exact-current.sparse.img
sha256: 09fdd9c0ffe6184623938356ce2b837751079963c2d98990434eb708ecf69d88
purpose: current v0.24-baseline SettingsSmartisan original-cert-readable no-op
         gate before real Settings/dark-mode behavior patches. It starts from
         the live-verified v0.24 APK-only language-prune ROM and replaces only
         SettingsSmartisan.apk with the certprobe no-op APK.
offline verifier:
         hard-rom/inspect/settingssmartisan-offline/verify-settingssmartisan-offline-20260618-152320.txt
         PASS; verifies SettingsSmartisan APK hash, ZIP integrity, and sparse
         system_b slice equality.
live verifier:
         hard-rom/inspect/v0.25-settings-noop-on-v0.24/verify-v0.25-settings-noop-on-v0.24-20260618-155616.txt
         PASS; v0.25 was flashed to B slot after explicit confirmation,
         boot_completed=1, slot=_b, root available, launcher focused, keyguard
         not showing, shared UID/system signatures present, and the pulled
         SettingsSmartisan APK hash matched the no-op probe.

systemui-certprobe-noop-on-v0.24
hard-rom/build/super-otatrust-systemui-certprobe-noop-on-v0.24-exact-current.sparse.img
sha256: 0749a4f19c34fa4bc89bcf1ed9a65fe027fce32479ae9b37be7a40e7a9895bfc
purpose: current v0.24-baseline SmartisanSystemUI original-cert-readable no-op
         gate before native toggleDarkMode SystemUI patches. It starts from
         the live-verified v0.24 APK-only language-prune ROM and applies the
         same one-byte in-place SmartisanSystemUI certprobe patch to system_ext_b.
offline verifier:
         hard-rom/inspect/systemui-certprobe-noop-on-v0.24/verify-systemui-certprobe-noop-on-v0.24-offline-20260618-154040.txt
         PASS; verifies the APK gate, ZIP/signature boundary, SmartisanSystemUI
         APK hash inside the system_ext image, and sparse system_ext_b slice
         equality.
live verifier:
         hard-rom/inspect/systemui-certprobe-noop-on-v0.24/verify-systemui-certprobe-noop-on-v0.24-device-20260618-160919.txt
         PASS; systemui-certprobe-noop-on-v0.24 was flashed to B slot after
         explicit confirmation, boot_completed=1, slot=_b, root available,
         launcher focused, keyguard not showing, shared UID/systemui
         signatures present, and the pulled SmartisanSystemUI APK hash matched
         the no-op probe.

v0.7-locale-filter
hard-rom/build/super-otatrust-v0.7-locale-filter-exact-current.sparse.img
sha256: d3dfef95d52dd1a26b399b2ef8a375c2645edfb08de46e4431e68cb5f823f9e4
purpose: first real SettingsSmartisan behavior patch candidate; filters ja_JP
         and ko_KR from the visible language picker. Historical v0.4-based
         image; keep behind the dark-mode priority unless explicitly selected.
         Rebuild on the v0.24 line only after v0.25 passes live validation.
apk semantics verifier:
         hard-rom/inspect/v0.7-locale-filter/verify-settingssmartisan-locale-filter-apk-20260618-073901.txt
         PASS; decodes the APK to temporary smali and verifies
         LocalePickerFragment.constructAdapter() keeps AssetManager.getLocales()
         but skips ja_JP and ko_KR before the length==5 locale processing.

v0.8-darkmode-ui
hard-rom/build/super-otatrust-v0.8-darkmode-ui-exact-current.sparse.img
sha256: 44fed5e231d8a5525fbe748c25fe89ca3e50319054ade76e3ce6a4901259f435
purpose: first native SettingsSmartisan dark-mode UI candidate; reuses the
         hidden switch_dc row in BrightnessSettingsFragment and routes changes
         through UiModeManager.setNightModeActivated(boolean). Historical
         v0.4-based image; rebuild on the v0.24 line only after
         v0.25-settings-noop-on-v0.24 passes live validation.
         Rebuilt with the shared_blocks-safe held-stock-inode replacement path.

v0.9-protips-locale-prune
hard-rom/build/apk/Protips-locale-prune-ja-ko.apk
sha256: 12e0fc8cc46e9bfe2eacd1b142a945e678661d0062c4d108d3358a27e8827f7d
purpose: legacy first APK-level resources.arsc hard-prune probe; removes Protips
         values-ja and values-ko while preserving values, values-zh-rCN, and
         values-zh-rTW. Superseded for future ROM promotion by the generic
         com.android.protips en/zh output that keeps resources.arsc STORED.

v0.10-framework-locale-prune
hard-rom/build/super-otatrust-v0.10-framework-locale-prune-exact-current.sparse.img
sha256: 62f5006f0c55c71bb405c0b300aa286579bb49a4687c5511a29bf85f98b28cae
purpose: first combined framework/product language-resource hard-prune ROM
         candidate; replaces framework-res.apk, framework-smartisanos-res.apk,
         and five product DisplayCutout static android overlays with
         English/Chinese-only resources.arsc variants. Offline image
         verification now includes binary resources.arsc locale-policy checks
         on APKs dumped from generated images plus sparse system_b/product_b
         logical-slice checks. RED early-boot candidate; not flashed or
         live-verified.

v0.12-framework-res-noop
tools/r2-hardrom-build-v0.12-framework-res-noop.sh
tools/r2-verify-v0.12-framework-res-noop.sh
purpose: smaller framework-res replacement gate before v0.10. Replaces only
         /system/framework/framework-res.apk with framework-res-rebuild-noop.apk
         to separate resource-table replacement boot risk from language-prune
         behavior. The flashable sparse super is built by direct sparse rewrite
         and offline-verified; not flashed or live-verified.
super sparse:
         hard-rom/build/super-otatrust-v0.12-framework-res-noop-exact-current.sparse.img
         sha256=d5c63890f27f6609b09667cc0bee0dd4b55c5c335abeb530650c16fbce9d94d9
system image:
         hard-rom/build/system-otatrust-v0.12-framework-res-noop.img
         sha256=26c9255a0ec2b397b7c88292d82916ce611c5c08f60dd7a7305476f74bf77fa0
offline verifier:
         hard-rom/inspect/v0.12-framework-res-noop/verify-v0.12-offline-image-20260618-071439.txt
         PASS

v0.13-tier1a-locale-prune
tools/r2-hardrom-build-v0.13-tier1a-locale-prune.sh
tools/r2-verify-v0.13-tier1a-locale-prune.sh
purpose: low-exposure ROM-level language hard-prune batch. Replaces
         /system/app/Protips/Protips.apk,
         /system/app/PrintRecommendationService/PrintRecommendationService.apk,
         and /system/apex/com.android.wifi/app/OsuLogin/OsuLogin.apk with
         verified English/Chinese-only resources.arsc variants using the
         shared_blocks-safe held-stock-inode replacement path.
system image:
         hard-rom/build/system-otatrust-v0.13-tier1a-locale-prune.img
         sha256=e77643153a9e03fc48b5e47a0841c6322dc390eb3381ff40a24e98ae03f905bb
offline verifier:
         hard-rom/inspect/v0.13-tier1a-locale-prune/verify-v0.13-offline-system-image-20260618-081444.txt
         PASS
status: previous system_b image built and verified offline. Tier1a APK inputs
        were later rebuilt with STORED resources.arsc, so rebuild the system_b
        image before any flashable promotion. The local system image
        intermediate was removed during cleanup to save disk space. Not flashed
        or live-verified.

v0.14a-livewallpaperpicker-locale-prune-apk
hard-rom/build/apk/com.android.wallpaper.livepicker-locale-prune-en-zh.apk
sha256: acf2131fe283817b61e1f99ebaceddc2973caaaaddae0e86cd070d20dbb10130
purpose: APK-only low-exposure language resource-prune probe for
         com.android.wallpaper.livepicker. Removes values-ja and values-ko
         from LiveWallpapersPicker while preserving AndroidManifest.xml and
         classes.dex byte-identical to stock. Standalone APK evidence is now
         promoted into the v0.17a system_b image; not flashed or live-verified.
offline verifier:
         hard-rom/inspect/apk-only-locale-prune-candidates/verify-apk-only-locale-prune-candidates-20260618-115520.txt
         PASS_OFFLINE_APK_ONLY_BATCH; resources.arsc is STORED, ZIP integrity
         OK, binary arsc policy reports bad_locale_chunk_count=0, and the
         expected signature boundary is a resources.arsc digest error.

v0.14b-htmlviewer-locale-prune-apk
hard-rom/build/apk/com.android.htmlviewer-locale-prune-en-zh.apk
sha256: fcfdd58b5fb92bfc05b6eba8cfc13759e3175d0e3db3cca7c129fec528282e35
purpose: APK-only language resource-prune probe for com.android.htmlviewer
         after ORANGE replace preflight. Removes values-ja and values-ko while
         preserving AndroidManifest.xml and classes.dex byte-identical to
         stock. Standalone APK evidence is now promoted into the v0.17a
         system_b image; not flashed or live-verified.
offline verifier:
         hard-rom/inspect/apk-only-locale-prune-candidates/verify-apk-only-locale-prune-candidates-20260618-124601.txt
         PASS_OFFLINE_APK_ONLY_BATCH; verifies all seven manifest-listed
         APK-only candidates as a batch.

v0.14c-printspooler-locale-prune-apk
hard-rom/build/apk/com.android.printspooler-locale-prune-en-zh.apk
sha256: 3f7ee66118b7e5acab0a8aad71e8efcc086535887250da4af0e723c1b11c9d38
purpose: strict rebuilt APK-only language resource-prune probe for
         com.android.printspooler. Removes all non-English/non-Chinese locale
         chunks, including Serbian resources that the older output missed.
         Standalone APK evidence is now promoted into the v0.17a system_b
         image; not flashed or live-verified.

v0.15a-basicdreams-locale-prune-apk
hard-rom/build/apk/com.android.dreams.basic-locale-prune-en-zh.apk
sha256: 2512094b9ac6ab042e97f37b74eb305b44e354a7fb341bcb5ceb4860dd7d0129
purpose: APK-only dream screensaver resource-prune probe for
         com.android.dreams.basic after ORANGE source review. Standalone APK
         evidence is now promoted into the v0.17a system_b image; not flashed
         or live-verified.

v0.15b-phototable-locale-prune-apk
hard-rom/build/apk/com.android.dreams.phototable-locale-prune-en-zh.apk
sha256: c48ca2f6c3c95b1e0a7cbad3de2df3a7db5a78742a8cf77b3f847aa33f32a27f
purpose: APK-only PhotoTable dream resource-prune probe after ORANGE source
         review. Standalone APK evidence is now promoted into the v0.17b
         product_b image; not flashed or live-verified.

v0.16a-confdialer-locale-prune-apk
hard-rom/build/apk/com.qualcomm.qti.confdialer-locale-prune-en-zh.apk
sha256: ee1bb729fe3bf2577ba898c91fbb088b0942a0ecf5c60183bf0fb6046d5914db
purpose: APK-only ConferenceDialer full English/Chinese resource-prune probe
         after ORANGE sysconfig/source/graph review. Removes values-ja and
         values-ko while preserving values-zh, values-zh-rCN, values-zh-rTW,
         AndroidManifest.xml, and classes.dex. The same-size payload derived
         from this evidence is now promoted into the v0.17b system_ext_b image;
         not flashed or live-verified.

v0.17a-system-apk-only-locale-prune
tools/r2-hardrom-build-v0.17a-system-apk-only-locale-prune.sh
tools/r2-verify-v0.17a-system-apk-only-locale-prune.sh
purpose: system-only ROM promotion for five APK-only language hard-prune
         candidates: BasicDreams, HTMLViewer, LiveWallpapersPicker,
         PrintSpooler, and SimAppDialog. Uses held-stock inodes for ext4
         shared_blocks safety and direct sparse rewrite for system_b.
super sparse:
         hard-rom/build/super-otatrust-v0.17a-system-apk-only-locale-prune-exact-current.sparse.img
         sha256=2ebe837f314c35b02d5bab3bdd21d8661cf85b8cba8816e99d8d9744d2f5100a
retired local system image:
         hard-rom/build/system-otatrust-v0.17a-system-apk-only-locale-prune.img
         sha256=d5724b330be72eee2b25f00b239089bdf16990eab8b4ae0dbee15e43fb3b91e5
offline verifier:
         hard-rom/inspect/v0.17a-system-apk-only-locale-prune/verify-v0.17a-offline-image-20260618-124311.txt
         PASS; verifies all five dumped APK hashes, ZIP integrity, English/
         Chinese locale policy, held-stock hidden paths, and sparse system_b
         slice equality. Not flashed or live-verified. The standalone v0.17a
         sparse and system_b image were removed during local cleanup after
         v0.17-all was built.

v0.17b-product-system_ext-apk-only-locale-prune
tools/r2-hardrom-build-v0.17b-product-system_ext-apk-only-locale-prune.sh
tools/r2-verify-v0.17b-product-system_ext-apk-only-locale-prune.sh
purpose: product/system_ext ROM promotion for the APK-only language hard-prune
         candidates PhotoTable and ConferenceDialer.
         PhotoTable uses the held-stock inode pattern on product_b.
         ConferenceDialer uses the same-size in-place system_ext_b strategy.
super sparse:
         hard-rom/build/super-otatrust-v0.17b-product-system_ext-apk-only-locale-prune-exact-current.sparse.img
         sha256=f7e1c18b1023714731c714557ee5ed6763426882901026f3e914d79469c20e45
retired local product image:
         hard-rom/build/product-otatrust-v0.17b-product-system_ext-apk-only-locale-prune.img
         sha256=7fb45200e148bea21bb5cbccab3fb83fae274f6bed04cf30b13037a68fac8bc8
retired local system_ext image:
         hard-rom/build/system_ext-otatrust-v0.17b-product-system_ext-apk-only-locale-prune.img
         sha256=742588430998ee9cbaabaf6091b4f0fea80b98ddfb3da878230f8b48028d91cb
offline verifier:
         hard-rom/inspect/v0.17b-product-system_ext-apk-only-locale-prune/verify-v0.17b-offline-image-20260618-130101.txt
         PASS; verifies PhotoTable, same-size ConferenceDialer scope, dumped
         APK hashes, ZIP integrity, English/Chinese locale policy, PhotoTable
         held-stock path, and sparse product_b/system_ext_b slice equality.
         Not flashed or live-verified. The standalone v0.17b sparse was
         removed during local cleanup after v0.17-all was built, together with
         the product_b and system_ext_b partition intermediates.

v0.17-all-apk-only-locale-prune
tools/r2-hardrom-build-v0.17-all-apk-only-locale-prune.sh
tools/r2-verify-v0.17-all-apk-only-locale-prune.sh
purpose: combined one-flash test target for all seven APK-only language prune
         promotions from v0.17a and v0.17b.
super sparse:
         hard-rom/build/super-otatrust-v0.17-all-apk-only-locale-prune-exact-current.sparse.img
         sha256=942da9469ccf9a24ff390912f26d76673415d2a500482d060a89c11847faf819
offline verifier:
         hard-rom/inspect/v0.17-all-apk-only-locale-prune/verify-v0.17-all-offline-image-20260618-131151.txt
         PASS; verifies the combined sparse contains the v0.17a system_b,
         v0.17b product_b, and v0.17b system_ext_b slices. Not flashed or
         live-verified.

v0.18a-simappdialog-locale-prune-apk
hard-rom/build/apk/com.android.simappdialog-locale-prune-en-zh.apk
sha256: 3eb68792a4edecb94920915e7e50bd19a11da887a04c88eb7069293a4b905cad
purpose: APK-only SimAppDialog English/Chinese resource-prune probe after
         ORANGE replace preflight plus source/graph review. Removes values-ja
         and values-ko while preserving AndroidManifest.xml and classes.dex.
         Standalone APK evidence is now promoted into the v0.17a system_b
         image; not flashed or live-verified.

v0.19a-companiondevicemanager-locale-prune-apk
hard-rom/build/apk/com.android.companiondevicemanager-locale-prune-en-zh.apk
sha256: 07213606d5293d7fb363776afc8eab330c84ef31255cfb85fbd9e8d9b47ab2ad
purpose: P1b focused source-reviewed CompanionDeviceManager resources.arsc
         prune. Removes values-ja and values-ko while preserving
         AndroidManifest.xml and classes.dex. This is APK-only evidence
         outside v0.17-all and not live-tested.

v0.20a-smartisan-share-browser-locale-prune-apk
hard-rom/build/apk/com.smartisanos.share.browser-locale-prune-en-zh.apk
sha256: d62475f2713e8454b8a9bf43fe7a3f0581aec1dd050baee0dc408c55dd8623e8
purpose: P1c focused source/graph-reviewed SmartisanShareBrowser
         resources.arsc prune. Removes values-ja and values-ko while
         preserving AndroidManifest.xml and classes.dex. This is APK-only
         evidence outside v0.17-all and not live-tested.

v0.21a-tracker-locale-prune-apk
hard-rom/build/apk/com.smartisanos.tracker-locale-prune-en-zh.apk
sha256: 9040314bd46e953e43827ab8d9102fe306a06c62516f0a19ec779ff078a1626c
purpose: P1d focused source/graph-reviewed TrackerSmartisan resources.arsc
         prune. Removes values-ja and values-ko app_name resources while
         preserving AndroidManifest.xml and classes.dex. This is APK-only
         evidence outside v0.17-all and not live-tested.

v0.22-all-apk-only-locale-prune
tools/r2-hardrom-build-v0.22-all-apk-only-locale-prune.sh
tools/r2-verify-v0.22-all-apk-only-locale-prune.sh
purpose: combined one-flash test target for all ten APK-only language prune
         promotions. It starts from verified v0.17-all, keeps product_b and
         system_ext_b, and adds CompanionDeviceManager, SmartisanShareBrowser,
         and TrackerSmartisan into system_b with the held-stock inode pattern.
super sparse:
         hard-rom/build/super-otatrust-v0.22-all-apk-only-locale-prune-exact-current.sparse.img
         sha256=bd1670d117b124aa70220068a031b2a608b2373fab149da5020b1a71bc312e86
system image:
         hard-rom/build/system-otatrust-v0.22-all-apk-only-locale-prune.img
         sha256=ead66283f4273d1f0513d9daf3497028aaab5767a9d24041c58c61ff8e598316
offline verifier:
         hard-rom/inspect/v0.22-all-apk-only-locale-prune/verify-v0.22-all-offline-image-20260618-141813.txt
         PASS; verifies all eight system_b APK hashes, PhotoTable and
         ConferenceDialer retained from v0.17-all, ZIP integrity, English/
         Chinese locale policy, held-stock paths, and sparse system_b/product_b/
         system_ext_b slice equality. Not flashed or live-verified.

v0.23a-cleaner-locale-prune-apk
hard-rom/build/apk/com.smartisanos.cleaner-locale-prune-en-zh.apk
sha256: d0a12dbc5bab63dbb7bba43cc01c56c91e4503fda1eaf6852b80bb50cc5639fc
purpose: P1c focused source/graph-reviewed CleanerSmartisan binary
         resources.arsc prune. The generic apktool/aapt2 rebuild path failed
         on Smartisan private attrs, so this candidate uses
         tools/r2-build-apk-locale-prune-binary-arsc.sh to remove ja/ko
         config chunks directly from resources.arsc while preserving
         AndroidManifest.xml and classes*.dex. This APK-only evidence is now
         promoted into the v0.24 system_b image and live-verified as part of
         the v0.24 B-slot flash.

v0.24-cleaner-apk-only-locale-prune
tools/r2-hardrom-build-v0.24-cleaner-apk-only-locale-prune.sh
tools/r2-verify-v0.24-cleaner-apk-only-locale-prune.sh
purpose: latest combined one-flash test target for all eleven APK-only language
         prune promotions. It starts from verified v0.22-all, keeps product_b
         and system_ext_b, and adds CleanerSmartisan into system_b with the
         held-stock inode pattern.
super sparse:
         hard-rom/build/super-otatrust-v0.24-cleaner-apk-only-locale-prune-exact-current.sparse.img
         sha256=d3adbd29931a9a64f39c4f0cf57646736305ff839ff518369b835e89d1436b4e
system image:
         hard-rom/build/system-otatrust-v0.24-cleaner-apk-only-locale-prune.img
         sha256=4152f6c00d482b4d082f457831856f437b4afffccba112510ceed72d205d82c6
offline verifier:
         hard-rom/inspect/v0.24-cleaner-apk-only-locale-prune/verify-v0.24-offline-image-20260618-144855.txt
         PASS; verifies all nine system_b APK hashes, PhotoTable and
         ConferenceDialer retained from v0.17-all/v0.22, ZIP integrity,
         English/Chinese locale policy, held-stock paths, and sparse
         system_b/product_b/system_ext_b slice equality.
live verifier:
         hard-rom/inspect/v0.24-cleaner-apk-only-locale-prune/verify-v0.24-device-20260618-151156.txt
         PASS; v0.24 was flashed to B slot after explicit confirmation,
         boot_completed=1, root available, launcher focused, keyguard not
         showing, and all eleven promoted APK package paths report expected
         hashes with shadow=no.

v0.11.1-native-darkmode-settings-row
tools/r2-hardrom-build-v0.11.1-native-darkmode-settings-row.sh
tools/r2-verify-v0.11.1-native-darkmode-settings-row.sh
purpose: follow-up native dark-mode ROM candidate on top of live-verified
         v0.24. It preserves the v0.11 UiMode/SystemUI toggleDarkMode path but
         fixes SettingsSmartisan brightness-row reachability on Darwin/R2 by
         inserting the dark-mode row exposure after the :cond_5 branch target.
base sparse:
         hard-rom/build/super-otatrust-v0.24-cleaner-apk-only-locale-prune-exact-current.sparse.img
         sha256=d3adbd29931a9a64f39c4f0cf57646736305ff839ff518369b835e89d1436b4e
super sparse:
         hard-rom/build/super-otatrust-v0.11.1-native-darkmode-settings-row-exact-current.sparse.img
         sha256=2f1a4d8b8579551bf04246d00099f15c5c5a42146336cd6a00d129bbcffb8fa0
system image:
         hard-rom/build/system-otatrust-v0.11.1-native-darkmode-settings-row.img
         sha256=971163161ed1658f9face9bd225492fb3f1f4ee9faa384d86a69fe38d73b954b
system_ext image:
         hard-rom/build/system_ext-otatrust-v0.11.1-native-darkmode-settings-row.img
         sha256=3f994cb1a7f2e82af007969ce7035e0ded83da90a0bef20f6142ac7e303c4f6a
patched APKs:
         hard-rom/build/apk/SettingsSmartisan-darkmode-ui-widget.apk
         sha256=4ac46df43c08737a36a366a6ac36349d6b69437b49e53b25f79b2f0ebe353012
         hard-rom/build/apk/SmartisanSystemUI-darkmode-tile.apk
         sha256=d3fe00a4e0433ab43921f66d8cc4fcc649576f81bd05e5468a37e24e6b0b187c
         hard-rom/build/apk/SmartisanSystemUI-darkmode-tile-samesize.apk
         sha256=9e8604788326e035acd2f86a69693cf4ec5a3a415258af2f177b82262fdad0da
offline verifier:
         hard-rom/inspect/v0.11.1-native-darkmode-settings-row/verify-v0.11.1-native-darkmode-settings-row-offline-image-20260618-172253.txt
         PASS; verifies APK semantics including
         brightness_darkmode_row_reachability=ok, same-size SystemUI member
         equivalence, expected dex signature-boundary failures, dumped APK
         hashes, held-stock Settings path, and sparse system_b/system_ext_b
         slice equality.
preflight:
         tools/r2-live-flash-preflight.sh v0.11.1-native-darkmode-settings-row
         PASS; required confirmation phrase:
         确认刷入 v0.11.1-native-darkmode-settings-row B 槽
status:
         flashed to B slot after explicit confirmation and live-verified at
         boot/package/hash level. A UI hierarchy probe on the 屏幕和字体 page
         proves the reachable switch_dc dark-mode row is visible and owns a
         real SwitchEx. No v0.11.1 row tap/toggle has been performed yet
         because that writes /data and requires explicit approval. The row
         currently displays the default "Dark" resource text, so native Chinese
         label polish remains before treating the Settings UX as final.
live verifier:
         hard-rom/inspect/v0.11.1-native-darkmode-settings-row/verify-v0.11.1-native-darkmode-settings-row-device-20260618-174034.txt
         PASS; boot_completed=1, slot=_b, root available, keyguard not
         showing, shared UID/signatures present, and pulled SettingsSmartisan
         and SmartisanSystemUI APK hashes match expected v0.11.1 outputs.
live-state audit:
         hard-rom/inspect/darkmode-live-state/darkmode-live-state-20260618-174034.txt
         PASS_READ_ONLY; Night mode: no, secure.ui_night_mode=1, and original
         20-slot Smartisan QS data remains restored with toggleDarkMode absent.
UI visibility:
         hard-rom/inspect/v0.11.1-native-darkmode-settings-row/settings-row-ui-visibility-20260618-1740.txt
         PASS_UI_VISIBLE; Settings -> 屏幕和字体 shows the v0.11.1 row as
         text='Dark' and `smartisanos.widget.SwitchEx checked=false`.

v0.11-native-darkmode
tools/r2-hardrom-build-v0.11-native-darkmode.sh
tools/r2-verify-v0.11-native-darkmode.sh
purpose: combined native dark-mode ROM candidate on top of live-verified v0.24.
         Replaces SettingsSmartisan with the dark-mode Settings/editor APK and
         SmartisanSystemUI with the toggleDarkMode tile APK. It has now booted
         and passed live read-only package/hash verification plus reversible
         UiMode/SystemUI toggleDarkMode functional write testing. Settings row
         and Smartisan QS editor UX proof remains.
base sparse:
         hard-rom/build/super-otatrust-v0.24-cleaner-apk-only-locale-prune-exact-current.sparse.img
         sha256=d3adbd29931a9a64f39c4f0cf57646736305ff839ff518369b835e89d1436b4e
super sparse:
         hard-rom/build/super-otatrust-v0.11-native-darkmode-exact-current.sparse.img
         sha256=a0afc5b979db769137a01d581848b3d30f653197665f5ce0958b4b2809a05ebb
system image:
         hard-rom/build/system-otatrust-v0.11-native-darkmode.img
         sha256=fd78a14ba0dfde33d6c87021d7cd8aa3adebe892daba0c438c78b663670e3df9
system_ext image:
         hard-rom/build/system_ext-otatrust-v0.11-native-darkmode.img
         sha256=0d5990969cf74e5c0073e1819862688bf20a406d4d41dd8242175f4ac5575aae
patched APKs:
         hard-rom/build/apk/SettingsSmartisan-darkmode-ui-widget.apk
         sha256=8a4472dbfe90c16dc3cdf01eb2a41bdcb951b5c0da1b07d57dba19373812a7f0
         hard-rom/build/apk/SmartisanSystemUI-darkmode-tile.apk
         sha256=c80904f85acf15ca706d4a40b1dad9f5c556ff69affa7fe270a9221889a7de26
         hard-rom/build/apk/SmartisanSystemUI-darkmode-tile-samesize.apk
         sha256=42996f1c39b5a7bf3775c7da59982b385ced43a74dcb431b1973e64ffd19fe1f
offline verifier:
         hard-rom/inspect/v0.11-native-darkmode/verify-v0.11-native-darkmode-offline-image-20260618-163441.txt
         PASS; verifies APK semantics, same-size SystemUI member equivalence,
         expected dex signature-boundary failures, dumped SettingsSmartisan and
         SmartisanSystemUI APK hashes, held-stock Settings path, and sparse
         system_b/system_ext_b slice equality.
preflight:
         tools/r2-live-flash-preflight.sh v0.11-native-darkmode
         PASS; required confirmation phrase:
         确认刷入 v0.11-native-darkmode B 槽
live verifier:
         hard-rom/inspect/v0.11-native-darkmode/verify-v0.11-native-darkmode-device-20260618-165423.txt
         PASS; v0.11 was flashed to B slot after exact confirmation,
         boot_completed=1, slot=_b, root available, launcher focused after
         Home, keyguard not showing, shared UID/signatures present, and pulled
         SettingsSmartisan/SmartisanSystemUI APK hashes matched expected v0.11
         outputs.
functional verifier:
         tools/r2-darkmode-functional-test.sh --write-approved
         hard-rom/inspect/v0.11-native-darkmode-functional/v0.11-darkmode-functional-20260618-170411.txt
         PASS_WRITE_APPROVED_FUNCTIONAL; after explicit /data-write approval,
         UiModeManager accepted night yes/no, secure.ui_night_mode moved
         1->2->1, SystemUI instantiated toggleDarkMode after a temporary
         20-slot expanded_widget_buttons replacement, and original UiMode/QS
         settings were restored. Follow-up read-only state:
         hard-rom/inspect/darkmode-live-state/darkmode-live-state-20260618-170426.txt
         PASS_READ_ONLY with Night mode: no, secure.ui_night_mode=1, and
         toggleDarkMode absent from restored main/additional QS data.
boundary:
         a later APK reachability audit found the v0.11 Settings row exposure
         was inserted before the Darwin :cond_5 branch target, so R2 can jump
         over it. Treat v0.11 as live proof for boot/package/hash,
         UiModeManager yes/no, and SystemUI toggleDarkMode tile creation only.
         Use v0.11.1-native-darkmode-settings-row for the Settings row UX gate.

SmartisanSystemUI-certprobe-noop-apk
hard-rom/build/apk/SmartisanSystemUI-certprobe-noop.apk
sha256: 654ff82819cf6a7bf42a3463cb9559196f871234800ad74ee0030963ce487d69
purpose: same-size APK-level SystemUI no-op gate. Changes only the first byte
         of the APK v2 signing block magic at offset 56852464. All 6137
         ZIP/JAR entries remain byte-identical, and keytool/jarsigner still
         read the Smartisan Android cert.

systemui-certprobe-noop ROM gate
hard-rom/build/super-otatrust-systemui-certprobe-noop-exact-current.sparse.img
sha256: 836e8e7d2377580dc6237b617471084710d6b90c649f764b5f09681fd459cc60
purpose: exact-current system_ext_b no-op gate for SmartisanSystemUI. Offline
         verification passed. Not flashed or live-verified.
```

Cold rollback archive:

```text
v0.2 no-appstore
/Volumes/SSDUSB/Smartisax/archive/2026-06-18-rom-cold-backups/hard-rom/build/super-otatrust-v0.2-no-appstore-exact-current.sparse.img
sha256: 63bbc29f53d06adc5450cab2628430b67bd8feaf5ab8a578d1180fa60c2fb485
restore target: hard-rom/build/super-otatrust-v0.2-no-appstore-exact-current.sparse.img
```

Pre-hard-ROM raw super cold archive:

```text
/Volumes/SSDUSB/Smartisax/archive/2026-06-18-rom-cold-backups/backups/2026-06-17-before-hardrom-super/super-current-before-hardrom.img
sha256: f0e7d91c422e5467b0c628fea9a3824c8187b6079967cfa5171c17b9c92ca03a
restore target: backups/2026-06-17-before-hardrom-super/super-current-before-hardrom.img
```
