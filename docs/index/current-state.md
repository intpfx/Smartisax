# Current State

This file holds the long status ledger split out of the root `README.md`. It is a navigational summary, not a replacement for the chronological evidence log. For exact experiment evidence, use `docs/hard-rom-ota-trust.md` and `docs/index/hard-rom-log-toc.md`.

## Standalone SmartisaxMusic — 2026-09-10

`apps/SmartisaxMusic` is the standalone `com.smartisax.music` player, separate
from OEM MusicPlayer and its ROM dark-mode line. The final locally installed APK
has SHA-256 `f16b1dda34d1d50a1631b1ff0d71af3a6a7c50c72b36494d050ee79392ef0b37`.
R2 API 30 / WebView 150.0.7871.28 passes native playback, Activity/background
recovery, paused seek to 55.099s, both paused surface holds, complete cached
package validation, cold cached playback and paused portrait/landscape.
Networking stayed enabled during cold-cache testing; this is not a real-phone
network-disabled claim. 44 Kotlin and 48 JavaScript tests pass; Lint has zero
errors and 33 warnings.

Core WebGPU provides no adapter on this device. Compatibility renders the
unchanged original WGSL but crashed twice with KGSL/Skia OOM, including with
only one submission in flight. Production therefore uses Core only and reports
unavailability; continuous fluid rendering and R2 visual parity remain blocked.
No ROM, system WebView or global gesture setting was changed in this APK task.
See [module documentation](../../apps/SmartisaxMusic/README.md) and the
2026-09-10 entries in `docs/hard-rom-ota-trust.md`.

## ROM And Feature Status

Device:

Previous Sidebar lyric-motion line: `v0.sidebar-top-music.3.3` was the physical
B-slot image before `.3.4`. It retains `.3.2`'s accepted lyrics-first visual, enum-free OEM Kotlin,
embedded-FLAC/adjacent-LRC, same-track MediaSession/Binder merge, and Smartisan
Binder seek boundaries, and changes only `classes2.dex` to add per-frame
520 ms smoothstep lyric translation, scaling, and crossfade plus hardware
Canvas/draw-path caching. Sidebar 31/31 and Preview 8/8 JVM tests,
release/Lint, APK carrier/signing, AVB/FEC/ext4, nine sparse extents, raw
retirement, and frozen flash-ready verification pass. APK/system_b/sparse
SHA-256 values are
`0dfb91af85cf4c92f5db6e5028598eb1f1b5a02933f148ccb10e00645743cf67`,
`476e6bf5bb36c0962a1cbdf972e4938c59ea156c5ae0cd0611af5767a51975ce`,
and `a2b61d651ea6ddc10ae406f2c158f870b8f5973fe3c136c7dee30e0900ab7a7f`.

After the exact flash confirmation, connected preflight and fastboot
`b/yes/no` guards passed; 9/9 chunks wrote in 228.311 seconds, `misc` erased,
the device rebooted, and boot reached `1|_b|stopped|orange`. The live Sidebar
APK and retained services.jar hashes match. PackageManager signing v3/shared
UID 1000, four Providers/windows, system_server-bound SidebarService, root,
SELinux Enforcing, and normal boot Keyguard pass. Sidebar PID 3257 stayed
stable in both the immediate and approximately five-minute delayed read-only
health windows with zero target crash/ANR, fatal, or ABI-error markers,
returning `PASS_POST_FLASH_HEALTH_SIDEBAR_TOP_MUSIC_3_3`. No `/data` clear or
factory reset occurred. After the user's exact `删除 .3.2` selection and the
later requested and exact-confirmed `.3.4` flash, `.3.4` became the current
physical image. The `.3.3` body and v0.4 body were both permanently deleted at
the user's request on 2026-08-11. Their hashes and reconstructive evidence
remain, but neither is a direct local rollback. The
previous `.3.1` and `.3.2` sparse bodies were permanently deleted while their
reconstructive evidence remains. Startup had no active
MediaSession. The user subsequently accepted the repaired lyric motion as
smooth and visually good. Progress dragging, control mode, transport, and the
three One Step tools remain separate post-unlock manual acceptance gates.

The previous physical ROM and current direct rollback is
`v0.sidebar-top-music.3.4`. It removes
only the visible progress thumb, doubles the visual track from 4dp to 8dp,
and layers a dark contrast veil, translucent neutral rail, warm ivory/gold
active fill, and subtle top highlight so the track remains readable over both
artwork and fallback backgrounds. Its 48dp transparent touch target and
existing scrub/Binder seek path are unchanged. Sidebar 33/33, Preview 8/8,
release/Lint, `.3.3 -> .3.4` classes2-only, Kotlin ABI, and APK verification
pass; APK SHA-256 is
`54c27d35de7624f6ef8ff202658b4039e2770f99fcb31c8f40b0da904d47fa0b`.
Preview screenshots cover artwork, no-artwork, and a real emulator drag from
roughly 20% to 75%, with no thumb rendered. The later explicitly requested
offline ROM build passed AVB/FEC/ext4, all nine logical extents, raw retirement,
and frozen flash-ready verification. Its system_b/sparse SHA-256 values are
`79a4c2ed60596bd89d6fee1b0e59222aa30c27d0e691d81ae431eca720e4ce87` and
`8ebde0783efe531a859fca8c7a5c12ae7aa720fb2492b1b7f66e7869e3cfde15`;
the sparse is 8,767,064,312 bytes and retains 18,310 free 4 KiB blocks. The
first attempt stopped safely at the initial `>19000` free-block policy, left no
candidate body, and the full build passed after setting the evidence-based
floor to `>18000`. After the exact confirmation, connected preflight and the
fastboot `b/yes/no` guard passed; all 9/9 sparse chunks wrote in 228.741
seconds, `misc` was erased, and boot reached `1|_b|stopped|orange`. The exact
live APK and services.jar hashes, signing v3/shared UID 1000, PID 3210,
system_server binding, four Providers/windows, root, SELinux Enforcing, and
boot Keyguard pass. Immediate and approximately five-minute delayed health
windows keep PID 3210 stable with zero target crash/ANR, fatal, or ABI errors,
returning `PASS_POST_FLASH_HEALTH_SIDEBAR_TOP_MUSIC_3_4`. No `/data` clear,
setting write, unlock, or touch injection occurred; visual/seek/tool acceptance
remains manual.

The previous physical and rejected MusicPlayer ROM is `v0.musicplayer-darkmode.0`, built
from the exact live-proven `.3.4` sparse. It changes only `system_b` and
promotes the reviewed MusicPlayer 8.1.0 APK at
`/system/priv-app/MusicPlayer/MusicPlayer.apk` using the shared-block-safe
held-stock pattern. The APK delta is only `resources.arsc` plus 94 new
night-qualified compiled resources; AndroidManifest.xml and all dex remain
byte-identical, stock public resource IDs are preserved, and the stock 4096-byte
APK v2/v3 carrier block is byte-identical. APK/system_b/sparse SHA-256 values
are `c743c33e379710a3e936c0ade22608148e1a905461aa167b37a186bd9919fb21`,
`fd83dca31244c21d5dc657a596c71008ca06afeb4fe168889c77a227a4bf1936`,
and `7683ff3acbf612623306bd5fe491864445db84d49374954395e0c2e613b79e25`.
The final ext4 retains 13,318 free 4 KiB blocks. APK-only, AVB/FEC/ext4,
held-stock, all-nine-extent, independent offline-image, raw-retirement, and
frozen flash-ready gates pass. After exact confirmation, connected preflight
and fastboot `b/yes/no` guards passed; 9/9 chunks wrote in 230.194 seconds,
`misc` erased, and boot reached `1|_b|stopped|orange`. PackageManager resolves
the exact system path with version `80001/8.1.0`, no `/data/app` shadow, and
APK SHA-256 `c743c33e379710a3e936c0ade22608148e1a905461aa167b37a186bd9919fb21`.
Root, SELinux Enforcing, shown Keyguard with Launcher behind it, immediate
health, and an approximately five-minute delayed health window passed before
the app was launched. User launch later deterministically invalidated that
health result: three APP CRASH exit records end in
`Resources$NotFoundException` for `drawable/tabbar_style_white`, whose table
entry points to missing `res/drawable-xxhdpi/tabbar_style_white.png` while the
hybrid `.0` APK contains the old `res/drawable-xxhdpi-v4/...` path. The rebuilt
reference versus `.0` audit reports 931 missing paths, 931 extra paths, and 410
common-path byte mismatches. Treat `.0` as the previous physical and retained
rejected comparison image.

The previous physical and direct rollback repair `v0.musicplayer-darkmode.1` starts again from live-proven
`.3.4`, not from rejected `.0`. It promotes `resources.arsc` together with the
complete 1645-member rebuilt `res/*` tree. Its closure gate is exact at
0 missing, 0 extra, and 0 byte mismatches while AndroidManifest.xml, all dex,
package version, and the 4096-byte OEM v2/v3 carrier remain byte-identical.
APK/system_b/sparse SHA-256 values are
`70fe7e478974ab94520b0eb5f4ad9438d0d56d51864219fc0112fa7bd1c4f4ee`,
`3c4d07f4e6161c0425306c61b9080ed5c9cdb99ebf3b0816a03dbea316a440ca`,
and `c20a92f93713f404aab72556f1db239c2b9c7cdc8493f15e0a6a2e39c8944679`.
APK-only, known-bad regression, AVB/FEC/ext4, held-stock, all nine extents,
independent image, transient-raw retirement, and frozen flash-ready gates pass.
The exact-confirmed connected preflight, fastboot `b/yes/no` guard, 9/9 writes
in 229.615 seconds, `misc` erase, reboot, and `1|_b|stopped|orange` boot gate
also pass. PackageManager resolves the expected system APK at version
`80001/8.1.0`, with the exact `.1` hash and no `/data/app` shadow; root,
SELinux Enforcing, boot Keyguard, and a 10-second stable PID window pass with
zero target crash/ANR, crash-buffer, or package-parse markers. The user later
opened `.1`; a screenshot-by-screenshot audit confirms the main activity is
rendering night resources, while exposing white/light inherited surfaces in
the playback queue and album/artist information headers, a light playback
TitleBar, and dark-on-dark repeat/shuffle/list-overflow icons.

The current physical repair `v0.musicplayer-darkmode.2` keeps the `.1` baseline
profile reproducible at its exact APK hash and adds a separate targeted
resource profile. It forces night surfaces for `now_playing_layout`,
`playing_now_item`, `album_detail_header`, `artist_detail_header`, and the
playback layout/TitleBar boundary; adds a night `AudioPlayerText`; and provides
night vectors for repeat-all/repeat-one/shuffle plus playback/list overflow.
The final APK is
`hard-rom/build/apk/com.smartisanos.music-darkmode.2-v2cert.apk`, SHA-256
`aab408c3cf5b5b6e6b78a8b5cbfa86be95518c692fbc1fe7dea616eae18c2e05`.
Its 1656 compiled resource members close exactly against the rebuilt reference
at 0 missing, 0 extra, and 0 byte mismatches. Manifest, all dex, all
non-resource carrier members, stock public IDs, package/version, and the stock
4096-byte OEM v2 block remain preserved. After the user authorized oldest-body
cleanup, the guarded retention tool fixed `.3.4` as the unique oldest local
non-current sparse, verified SHA-256
`8ebde0783efe531a859fca8c7a5c12ae7aa720fb2492b1b7f66e7869e3cfde15`
against its manifest, and permanently deleted only that 8,767,064,312-byte
body; scripts, manifests, hashes, and reports remain. `.2` was then built from
then-current physical `.1`. Its system_b/sparse SHA-256 values are
`95278d2a128b1bb8fe7db4a2058666ac84875e47b31ab608a7e6c5757ec6168d`
and `1eadf884cd52a0773df9eabafd3f118ddb2c975d899a0731211ec31f13d5f1ea`.
AVB/FEC/ext4, the held `.1` inode, all nine extents, independent image
verification, transient-raw retirement, and frozen flash-ready gates pass;
final free blocks are 8336. The first connected preflight safely stopped before
any device mutation because the global rollback still referenced the deleted
`.3.4` body. After its mapping was repaired to local `.1`, exact-confirmed
connected preflight, fastboot `b/yes/no`, 9/9 writes in 232.963 seconds, `misc`
erase, reboot, and `1|_b|stopped|orange` boot pass. PackageManager resolves the
expected system APK at version `80001/8.1.0`, with the exact `.2` hash and no
`/data/app` shadow; root, SELinux Enforcing, boot Keyguard, and a 10-second
stable PID window pass with zero target crash/ANR, crash-buffer, or
package-parse markers. After the `.3` flash, current retained bodies are
secondary rollback `.1`, direct rollback `.2`, and current physical `.3`:
three sparse, zero raw; rejected comparison `.0` is reconstructive evidence.
The user-authorized physical `.2` audit now proves stable launch/navigation and
real night rendering for the list/grid/search-result/playback bodies. It also
proves a scoped visual FAIL: the playback queue remains white with near-white
text; album/artist information headers and the playback TitleBar remain light
with low-contrast labels; Settings tips become dark-on-dark; and shared OEM
TitleBar/TabBar, overflow, More, sort/filter, and section-strip surfaces remain
light. Repeat/shuffle/overflow icon contrast did improve. Static correlation
shows `playing_queue_color` still has only its default `#ffffffff` value, while
programmatically created/private OEM widgets bypass or override several added
night resources. Evidence is under
`hard-rom/inspect/v0.musicplayer-darkmode.2/visual-audit-20260811-postflash/`.

The `v0.musicplayer-darkmode.3` repair now addresses that evidence in
the requested order. The queue's actual shared `playing_queue_color` resolves
to `@color/music_dark_surface` only under night resources. A pure-Java role
policy plus a thin Android adapter is mounted only through 14 `layout-night`
roots and two merge-layout probes, with exact class/ID handling for OEM
TitleBar, list, switch, tips, queue, and album/artist header surfaces; day
layouts are unchanged. The stock primary dex, binary Manifest, package/version,
3608 public IDs, non-resource carrier, and OEM v2 block remain unchanged; the
only new non-resource member is an isolated eight-class `classes2.dex`. The
final APK and runtime-dex SHA-256 values are
`6e83c3ad5cbf17e0a42699e0adae9eac886f4013d7934ed397a49d25b49e5299`
and `fc279db929c2f3848e642684b20cb0463bbb03e0cf2b03073b1b1ab75210321c`.
Independent verification reports a 1662-member resource closure of 0/0/0,
rejects `.2` as the `.3` resource tree, and separately reproduces the published
`.2` APK byte-for-byte. Preview JVM tests, Debug build, Lint, and six emulator
screens pass for app-owned palette/hierarchy. The explicit new-ROM request
triggered the documented full-cap helper: rejected `.0` alone was retired
after its manifest hash matched, while rollback `.1` and physical `.2` were
preserved. The `.3` sparse/system_b hashes are
`f14972aca860d82333d24dce170fd3344365c2323df5741a3452eb5018e4424d` and
`9271322a4405847933303e0ec4bbfdc7cc1ff9a3b00bd65af4df6a76d8fb24f7`;
13319 free ext4 blocks remain. Independent APK, AVB/FEC/ext4, nine-extent,
raw-retirement and frozen flash-ready gates passed. After the exact phrase,
connected preflight, fastboot `b/yes/no`, 9/9 writes in 231.043 seconds,
`misc` erase, reboot, and `1|_b|stopped|orange` passed. PackageManager now
selects `/system/priv-app/MusicPlayer/MusicPlayer.apk` at `80001/8.1.0` with
the exact `.3` APK hash and no `/data/app` shadow; root, Enforcing, boot
Keyguard, stable PID `5736`, and zero target crash/ANR/crash-buffer/package-
parse markers pass. Launch interaction, OEM-widget rendering, and real dark
visuals for `.3` remain unaccepted until the user opens and inspects the App.

Post-unlock real-input diagnosis now explains both reported player failures.
The active Smartisan session advertises actions `695`, which omits
`ACTION_SEEK_TO=256`, so `.3.1` rejects progress ACTION_DOWN even though the
stock Binder exposes transaction 12 seek. The playing FLAC contains a complete
timestamped Vorbis `LYRICS` comment, while both stock lyric directories and the
album directory contain no `.lrc`; `.3.1` never reads embedded tags. The
`v0.sidebar-top-music.3.2` candidate fixes these two production
bridges without visual-layout changes: it streams FLAC metadata, resolves the
audio file through MediaStore, checks adjacent LRC files, merges same-track
Binder timing/capabilities into the selected MediaSession, and routes Smartisan
seek through Binder first. Sidebar 26/26 and Preview 8/8 JVM tests,
release/Lint, carrier/signing, final DEX ABI, and `.3.1 -> .3.2` scope checks
pass. Only `classes2.dex` changes; there are zero new Kotlin runtime symbols,
zero callable-reference rows, and zero EnumEntries rows. After exact user
authorization, the unique regular `.2` sparse with SHA-256
`112a9be45bf025aeeea5cbaaa4504b43c6e74a90318a4e83bed72185ecf82219`
was permanently deleted. `.3.2` then passed ROM build, independent
AVB/FEC/ext4 and nine-extent verification, transient raw retirement, and a
second frozen flash-ready verification. APK/system_b/sparse SHA-256 values are
`3855e4171b209b3076aef7072e65547e774d45b6d4e4122dcf5d8366211c6ed8`,
`b1209d42ee63a1b9bcfed296621543f1b90a7a04e2e333f992c6dbf12c09b3ae`,
and `4a17544c2857531a982a20458cc87925975c775e075bddc3a6e866aa366baa5a`.
The `.3.2` ext4 image retained 21,970 free 4 KiB blocks when verified. Its
sparse body was later permanently deleted after exact user authorization; the
current static inventory is three sparse and zero raw: rejected comparison
`v0.musicplayer-darkmode.0`, direct rollback `.1`, and current physical `.2`;
the three retained slots are full and raw count is zero. The `.3.4`
payload remains nested in `.1`/`.2`, but its standalone sparse was permanently
retired under the guarded oldest-body policy.
The `.3.2` exact-confirmed
B-slot flash, boot Keyguard, live APK/services hashes, framework binding, four
windows, and approximately five-minute delayed process-health gates now pass.
Real scrolling is confirmed, but the user rejected its 500 ms stepwise motion.
The physical `v0.sidebar-top-music.3.3` image carries the 520 ms per-frame
smoothstep repair and passes Sidebar 31/31, Preview 8/8, release/Lint, OEM
carrier ABI, AVB/FEC/ext4, all nine sparse extents, transient raw retirement,
and frozen flash-ready gates. Only `classes2.dex` changes from `.3.2`; the
APK/system_b/sparse SHA-256 values are
`0dfb91af85cf4c92f5db6e5028598eb1f1b5a02933f148ccb10e00645743cf67`,
`476e6bf5bb36c0962a1cbdf972e4938c59ea156c5ae0cd0611af5767a51975ce`,
and `a2b61d651ea6ddc10ae406f2c158f870b8f5973fe3c136c7dee30e0900ab7a7f`.
Its 8,759,568,632-byte sparse leaves 20,140 free 4 KiB blocks. Exact-confirmed
B-slot flashing, boot/artifact/framework verification, and immediate plus
approximately five-minute health windows pass; lyric motion and frame timing
were subsequently accepted by the user, while progress dragging remains a
separate physical interaction gate. Boot Keyguard owns
focus; current `/data` nevertheless reports `stay_on_while_plugged_in=3`, so
automatic sleep while connected to USB is not accepted and was not modified
under the flash-only authorization.

Previous Sidebar focused repair: `v0.sidebar-top-music.2` added the pure
lyric-layout and blurred-backdrop policies plus the display-aware FooDisplay
services bridge. Its 2026-08-09 unlocked interaction run accepted the blurred
top-player visual, black punch-hole mask, long-line lyric geometry, transport,
and recent-items tool. FooDisplay returned the non-null word `Hello` from the
real Settings ViewRoot, but no visible definition card appeared and zoomed-task
coordinates were not transformed; dictionary end-to-end remained partial.

The flashed `.2` candidate fixes those two concrete defects and
upgrades the backdrop: a pure layout policy gives the current lyric almost the
full 1080 px canvas, adapts 42sp down to a readable 30sp minimum, ellipsizes to
one line, and keeps the next line above the controls; a pure ARGB policy applies
two radius-6 blur passes to a 96x39 center crop before the dark overlay and
black punch-hole mask; services.jar removes the nonexistent reflected WMS
three-argument lookup and directly resolves `mDisplayId` through
`RootWindowContainer -> DisplayContentSmtEx`. The APK hash is
`e042fa64184a67531f9ce6322329bcf0321d6d90b3a69c563ef44b4d420cda21` and
the services.jar hash is
`cb534702bc58ff6f541af51efa63fe0aea05ddd386a1621880be5c7db5f3a0d8`.
Only services `classes2.dex` changes; framework.jar remains unchanged and the
existing Smartisax package-cache, signature-permission, current-Wi-Fi, and
Keyguard-property policies are retained. After exact user confirmation, the
8,721,090,768-byte OEM-restore sparse was hash-checked and permanently deleted;
its system image, manifests, scripts, and evidence remain reconstructible. The
first `.2` image build stopped at 9,518 free blocks against a 10,000-block
policy. The failed generated system image/work directory were removed after a
clean fsck and exact embedded APK/services hash check. With the explicit `.2`
minimum adjusted to 9,000 blocks, rebuilding completed with 9,518 free 4KiB
blocks, clean ext4, AVB/FEC roots 2, and all nine sparse extents verified.
system_b/sparse hashes are
`e0f3b387f4c6680c3e0ffcaa0303138c9b421a6b92ac82af99e03ce2eeeee85c`
and `112a9be45bf025aeeea5cbaaa4504b43c6e74a90318a4e83bed72185ecf82219`.
`PASS_BUILD_SIDEBAR_TOP_MUSIC_2`,
`PASS_OFFLINE_IMAGE_SIDEBAR_TOP_MUSIC_2_COMPLETE`, and
`PASS_OFFLINE_PREFLIGHT_SIDEBAR_TOP_MUSIC_2` pass. The local sparse set was then
v0.4 cold rollback, `.1` immediate rollback, and physical `.2`; `.1` was later
permanently retired under exact confirmation to build the pending `.3` sparse.
The confirmed `.2` flash/read-only/health results above supersede the earlier
offline-only state; the rejected `.0` sparse remains recoverable from macOS
Trash.

Lock-screen state: boot-time Keyguard is restored; automatic display sleep was
previously proven but is not currently accepted while the phone is USB-powered.
The current top-music image
retains Smartisax `0.7.18/69`, APK hash
`328ba67a238131bb22fa01521206df589fd86459e976735214b3b3e6ddd488a2`,
which was built from the accepted `v0.agent0.15-lock-screen-restore` line and
retains `lock_screen_restore_semantics=ok`. The development setting
`global stay_on_while_plugged_in=3` was changed to `0` under the user's explicit
restore request. That delayed read-only state was
`screen_off_timeout=30000`, `locksettings get-disabled=false`, `mStayOn=false`,
`mStayOnAlltimeSetting=0`, `mWakefulness=Asleep`, display OFF, and Keyguard
showing. After the `.3.2` flash, the current `/data` value is back at `3`; it was
not modified under the flash-only authorization, so USB-powered automatic sleep
requires a separate settings authorization and delayed recheck. Under the
user's earlier exact authorization,
`persist.smartisax.skip_keyguard` was then set to `0` and the phone rebooted.
The fresh boot reached `1|_b|stopped|orange`, retained property `0`, and no
longer emitted the `SmartisaxKeyguard` disable marker. Without any swipe or
unlock input, KeyguardServiceDelegate reports `enabled=true`, `showing=true`,
and `showingAndNotOccluded=true`; KeyguardController reports
`mKeyguardShowing=true`; the 1080x2340 Keyguard Surface is shown/visible and
owns `mCurrentFocus`. No credential, fingerprint, or face setting changed.

Previous Sidebar correction: `v0.sidebar-kotlin-rewrite.4` was a physical
B-slot image. The exact-confirmed flash passed connected preflight and the
`b/yes/no` fastboot guard, wrote all 9/9 sparse chunks in 234.808 seconds,
erased `misc`, rebooted, and reached `1|_b|stopped|orange`.
`PASS_READ_ONLY_SIDEBAR_KOTLIN_REWRITE_4` proves the exact live APK hash
`c499ae8ab90b5797b90e434c64608dd84e592919b7722809fb71f4d4a8db66ac`,
UID 1000/PID 3236, system_server binding, four providers/windows, root,
SELinux Enforcing, Launcher focus, and hidden Keyguard. A 10-second health gate
kept PID 3236 stable with zero Sidebar crash/ANR and ABI error markers.

The live `.3` screenshot comparison is a scoped visual FAIL, not 1:1 acceptance.
The retained pre-rewrite reference paints the reserved top area `#000000` and
the icon strip `#1a1a1a`, with the strip on rows 437..586. `.3` paints
`#171717` and `#2f2f2f`, with the strip on rows 442..591. Source comparison
locates the visible contract: `.3` used `sidebar_gap_background_color` instead
of the reference black base and omitted the 2 dp/5 px bottom padding. The OEM task layout also uses
267 px cells with literal 6 px margins, while `.3` derives 268 px/5 px. Keep
`.3` as the previous structurally healthy visual candidate. Minimal `.4`
changes only the visual planner and Android view shell,
restoring a black top base, rows 437..586 for the 150 px OEM strip plus the
5 px bottom gap, and 267x579 px task cells at 6 px spacing. Its APK/system_b/
sparse hashes are
`c499ae8ab90b5797b90e434c64608dd84e592919b7722809fb71f4d4a8db66ac`,
`377f4b943ab84d57b0b46cc99cb8d9a50c230c9f05b7a3db5f6e9db9ca4c3c3a`,
and `e2c4f0e111800b713543da1b3bd23983e9dca575306eb16e7e3333eb5d42974a`.
`PASS_OFFLINE_IMAGE_SIDEBAR_KOTLIN_REWRITE_4`,
`PASS_OFFLINE_PREFLIGHT_SIDEBAR_KOTLIN_REWRITE_4`,
`PASS_FASTBOOT_GUARD_SIDEBAR_KOTLIN_REWRITE_4`,
`PASS_FLASH_COMMANDS_SIDEBAR_KOTLIN_REWRITE_4`,
`PASS_BOOT_WAIT_SIDEBAR_KOTLIN_REWRITE_4`,
`PASS_READ_ONLY_SIDEBAR_KOTLIN_REWRITE_4`, and the short health gate pass.
Live left/right entry and pixel parity remain unrun. Evidence:
`hard-rom/inspect/v0.sidebar-kotlin-rewrite.3/flash-v0.sidebar-kotlin-rewrite.3-20260803-194058.txt`,
`hard-rom/inspect/v0.sidebar-kotlin-rewrite.3/boot-wait-v0.sidebar-kotlin-rewrite.3-20260803-194058.txt`,
`hard-rom/inspect/v0.sidebar-kotlin-rewrite.3/verify-v0.sidebar-kotlin-rewrite.3-device-read-only-20260803-195146.txt`, and
`hard-rom/inspect/v0.sidebar-kotlin-rewrite.3/visual-live-20260803-1947/visual-comparison-v0.sidebar-kotlin-rewrite.3.txt`, plus
`hard-rom/inspect/v0.sidebar-kotlin-rewrite.4/verify-v0.sidebar-kotlin-rewrite.4-offline-image-20260803-201044.txt` and
`hard-rom/inspect/v0.sidebar-kotlin-rewrite.4/preflight-v0.sidebar-kotlin-rewrite.4-offline-20260803-201150.txt`, plus
`hard-rom/inspect/v0.sidebar-kotlin-rewrite.4/flash-v0.sidebar-kotlin-rewrite.4-20260803-202218.txt`,
`hard-rom/inspect/v0.sidebar-kotlin-rewrite.4/boot-wait-v0.sidebar-kotlin-rewrite.4-20260803-202218.txt`,
`hard-rom/inspect/v0.sidebar-kotlin-rewrite.4/verify-v0.sidebar-kotlin-rewrite.4-device-read-only-20260803-202723.txt`, and
`hard-rom/inspect/v0.sidebar-kotlin-rewrite.4/health-v0.sidebar-kotlin-rewrite.4-20260803-202751.txt`.

Previous Sidebar second-half candidate: `v0.sidebar-kotlin-rewrite.2` was the physical
B-slot image. After the exact phrase, connected preflight matched sparse
`5be1000ed07277c7ab107efde706e17347b267f1093ddf6a7915f10a2df6b523`,
v0.4 rollback, offline evidence, and live `_b`/root/SELinux state. Fastboot
proved `current-slot=b`, `unlocked=yes`, and `is-userspace=no`; all 9/9 sparse
chunks wrote in 234.780 seconds, `misc` erased, reboot succeeded, and boot
reached `1|_b|stopped|orange`. `PASS_READ_ONLY_SIDEBAR_KOTLIN_REWRITE_2`
proves exact APK hash
`0d6566217c3d74239131e6844811d757827662ea917f221d93b1f9a3a49fd503`,
PackageManager signing version 3, `android.uid.system/1000`, PID 3326,
system_server binding, all four providers/windows, settings/components,
Launcher focus, and Keyguard hidden. A 10-second health window kept PID 3326
stable with zero Sidebar crash/ANR and ABI markers. The framework-to-app bound
`IAppSidebarService` marker remains present. The optional app-to-framework
registration performed all 20 attempts and exhausted because the ROM publishes
no global ServiceManager service named `sidebar` to shell or root; this is the
same diagnosed non-blocking boundary as `.1`, not a general Binder failure.

`.2` adds a pure app-strip reorder with stock-compatible descending weights,
batched sync Provider order persistence, a pure 20-app picker limit, and an
enter/exit/opposite-side re-entry characterization. Eleven test classes contain
37 JVM tests and release/R8 passes. APK, system_b, and sparse hashes are
`0d6566217c3d74239131e6844811d757827662ea917f221d93b1f9a3a49fd503`,
`ff53821e7da3c3bba60222353bd3cc6968e164cf20597f80d0c0ec3c6acddced`,
and `5be1000ed07277c7ab107efde706e17347b267f1093ddf6a7915f10a2df6b523`.
Independent image verification, local-only and connected preflights, flash,
boot, PackageManager/read-only, and short health gates pass. The current app DB
contains 14 active (`deleted=0`) rows. The user then completed the manual gate.
Read-only evidence shows type-2 entry, type -1 exit, type-2 re-entry, then a
framework reason-100 type-1 entry from the real left-corner gesture. Final
top/side windows are visible and the process has zero crash/ANR or ABI markers.
The persisted order changed from `APatch > FileManager > Security > Music` to
`APatch > Music > Security > FileManager`, with 14 unique contiguous weights
13 through 0. Reorder/persistence and right re-entry pass. The gesture trace
proves the earlier type-2-only result came from the OEM squeeze/smart-key path,
which intentionally calls `enterRightSidebar(104/105)`; it has no side input.
The left-corner diagonal path calls `enterLeftSidebar(100)` and reached the
Kotlin app as type 1. Its magnification is scale `0.7472`, offset
`(273.024,591.552)`, full crop `1080x2340`, and a `807x1748` content window
with `BOTTOM RIGHT` gravity, leaving the 273 px Sidebar on the left. Type-1
propagation and left geometry therefore pass on the unchanged `.2` APK; no
framework patch or gesture-repair image is needed.
Evidence:
`hard-rom/inspect/v0.sidebar-kotlin-rewrite.2/flash-v0.sidebar-kotlin-rewrite.2-20260803-180157.txt`,
`hard-rom/inspect/v0.sidebar-kotlin-rewrite.2/boot-wait-v0.sidebar-kotlin-rewrite.2-20260803-180157.txt`,
`hard-rom/inspect/v0.sidebar-kotlin-rewrite.2/verify-v0.sidebar-kotlin-rewrite.2-device-read-only-20260803-180702.txt`,
and
`hard-rom/inspect/v0.sidebar-kotlin-rewrite.2/health-v0.sidebar-kotlin-rewrite.2-20260803-181029.txt`,
plus
`hard-rom/inspect/v0.sidebar-kotlin-rewrite.2/interaction-v0.sidebar-kotlin-rewrite.2-20260803-181844.txt`
and
`hard-rom/inspect/v0.sidebar-kotlin-rewrite.2/type1-trace/type1-geometry-v0.sidebar-kotlin-rewrite.2-20260803-185758.txt`.

The visual-parity priority produced `.3` as a Sidebar APK/UI follow-up rather
than a framework fix. It restores the stock bottom-aligned top strip, 45 dp
icon-only tools, retained pin/history/dictionary assets and order, and three
`task_view_bg` task cells through a pure `SidebarVisualPlanner`. Twelve test
classes/39 JVM tests, release/R8, carrier-only `classes.dex`, image build,
independent offline verification, and local-only preflight pass. Exact hashes
are APK `0400c3d0d96e53dbf9e9961d82cac3846bf88d4aebfbf24bce76418b9d9ea399`,
system_b `0ddab8270b4d708680d8224b8430bed31efc2648c558038cf03dd1a28809d5b7`,
and sparse `9376a83f033d9afc2d566fa1ece62c3e0ad1b3f9970d1791835f535a11584806`.
The phone then ran `.3`; connected preflight, flash, boot, PackageManager, and
window health pass, while the live pixel comparison above remains failed. `.4`
was a previous physical minimal correction; it retains the same 39-test
functional core and changes only the black background, 5 px placement, and OEM
task-cell geometry. Its flash/boot/package/window/health gates pass.

```text
model: Smartisan R2
serial: <DEVICE_SERIAL>
SoC: Snapdragon 865 / kona
OS: Smartisan OS 8.5.3, Android 11
active slot: B
bootloader: unlocked
root: APatch/kp available on the current ROM
```

Known stable ROM states:

```text
v0.2: no-appstore, stable cold rollback baseline archived on SSDUSB
v0.4: hard debloat, stable boot on B slot and current local rollback image
v0.5-control: built offline from v0.4; not flashed or live-verified yet
v0.6-settings-noop: built offline from v0.4; not flashed or live-verified yet
v0.7-locale-filter: built offline from v0.4; not flashed or live-verified yet
v0.8-darkmode-ui: built offline from v0.4; not flashed or live-verified yet
v0.9-protips-locale-prune: APK built offline; super builder prepared, not run
v0.10-framework-locale-prune: built offline from v0.4; not flashed or live-verified yet
SystemUI certprobe no-op: built offline from v0.4; not flashed or live-verified yet
v0.11-native-darkmode: built from live-verified v0.24, flashed to B slot, live-verified at boot/package/hash level, and passed reversible UiMode/SystemUI toggleDarkMode functional write testing; later audit found the Settings row exposure can be skipped by the Darwin branch, so keep it as live UiMode/SystemUI proof rather than final Settings UX proof
v0.11.1-native-darkmode-settings-row: built from live-verified v0.24, flashed to B slot, live-verified at boot/package/hash level, and UI-proven to expose the reachable SettingsSmartisan dark-mode row on R2; the row currently displays "Dark", so a native Chinese label polish remains before calling the UX final
v0.12-framework-res-noop: built offline from v0.4; not flashed or live-verified yet
v0.13-tier1a-locale-prune: previous system_b image built and verified offline; APK inputs were rebuilt with STORED resources.arsc and the image must be rebuilt before flashable promotion
v0.14a-livewallpaperpicker-locale-prune: APK built offline; promoted in v0.17a image
v0.14b-htmlviewer-locale-prune: APK built offline; promoted in v0.17a image
v0.14c-printspooler-locale-prune: strict APK built offline; promoted in v0.17a image
v0.15a-basicdreams-locale-prune: APK built offline; promoted in v0.17a image
v0.15b-phototable-locale-prune: APK built offline; promoted in v0.17b image
v0.16a-confdialer-locale-prune: APK built offline; same-size payload promoted in v0.17b image
v0.17a-system-apk-only-locale-prune: built and verified offline from v0.4; local sparse removed after v0.17-all cleanup; not flashed or live-verified yet
v0.17b-product-system_ext-apk-only-locale-prune: built and verified offline from v0.4; local sparse removed after v0.17-all cleanup; not flashed or live-verified yet
v0.17-all-apk-only-locale-prune: built and verified offline from v0.4; retained previous combined sparse; not flashed or live-verified yet
v0.18a-simappdialog-locale-prune: APK built offline; promoted in v0.17a image
v0.19a-companiondevicemanager-locale-prune: APK built offline; promoted in v0.22 image
v0.20a-smartisan-share-browser-locale-prune: APK built offline; promoted in v0.22 image
v0.21a-tracker-locale-prune: APK built offline; promoted in v0.22 image
v0.22-all-apk-only-locale-prune: built and verified offline from v0.17-all; previous ten-package combined sparse; not separately flashed, but its promoted content is included in live-verified v0.24
v0.23a-cleaner-locale-prune: APK built offline with binary resources.arsc prune; promoted in v0.24 image
v0.24-cleaner-apk-only-locale-prune: built and verified offline from v0.22-all; flashed to B slot and live-verified with all 11 promoted APK hashes matching device state
v0.25-settings-noop-on-v0.24: built from live-verified v0.24, flashed to B slot, and live-verified as the current SettingsSmartisan no-op gate for dark-mode work
systemui-certprobe-noop-on-v0.24: built from live-verified v0.24, flashed to B slot, and live-verified as the current SmartisanSystemUI no-op gate for dark-mode work
v0.26a.2-launcher-entry-hide-v2cert-cachebump: flashed to B slot and live-verified after unlock; VideoPlayer, ScreenRecorderSmartisan, and QuickSearch remain installed from /system with expected hashes and no /data/app shadows, while their desktop launcher entries are absent
v0.26b-sara-launcher-entry-hide-v2cert-cachebump: built from live-verified v0.26a.2, flashed to B slot, and live-verified; VideoPlayer, ScreenRecorderSmartisan, QuickSearch, and Sara/VoiceAssistant remain installed from /system with expected hashes and no /data/app shadows, while their desktop launcher entries are absent
v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump: built from live-verified v0.26b, flashed to B slot, and live-verified; VideoPlayer, ScreenRecorderSmartisan, QuickSearch, Sara/VoiceAssistant, and Sidebar/One Step remain installed from /system with expected hashes and no /data/app shadows, while their desktop launcher entries are absent; SidebarService remains bound from system, providers remain present, explicit SettingActivity resolves, and sidebar windows remain present
v0.27-cloud-service-debloat: built from live-verified v0.26c, flashed to B slot, cleaned approved updated-system /data cloudsync residue, and live-verified; Smartisan cloud service packages and cloud launcher/sync/authenticator/account-center provider surfaces are absent while core Settings/Contacts/Phone/Launcher/SystemUI remain present
v0.28-wallet-handshaker-debloat: built from live-verified v0.27, flashed to B slot, cleaned approved updated-system /data Wallet residue, and live-verified; Wallet and HandShaker are absent while MTP/ADB, MediaProvider, and core packages remain present
v0.29-sidebar-topbar-hide: built from live-verified v0.28, flashed to B slot, and live-verified; deletes the stock One Step topbar buttons/text and removes their code bindings while preserving a blank topbar slot for future features. Screenshot evidence confirms the old topbar controls/text are gone while Sidebar windows remain present
v0.31-webview-stock-near-noop: built from live-verified v0.29, flashed to B slot, and live-verified after explicit confirmation. It keeps /product/app/webview/webview.apk byte-identical to stock and bumps only the WebView package directory mtime in product_b. Device verification proves the live WebView hash remains stock, /product/app/webview mtime is 2026-06-19 03:00 +0800, WebViewUpdateService keeps com.android.webview valid/current, relro is clean, keyguard is not showing, and launcher is focused
v0.32-browserchrome-stock-near-noop: built offline from live-verified v0.29; not flashed or live-verified. It keeps /system/app/BrowserChrome/BrowserChrome.apk byte-identical to stock and bumps only the BrowserChrome package directory mtime in system_b to test PackageCacher/default-browser freshness before any BrowserChrome behavior or engine replacement
v0.33-system-b-grow-noop: built from live-verified v0.31, flashed to B slot, and live-verified after explicit confirmation. It is the first dynamic-partition expansion gate: grows system_b by 128 MiB, moves the AVB footer with avbtool resize_image, rebuilds full super metadata with lpmake, and keeps ext4 block count, APKs, and critical system files byte-identical. Device verification proves the live system_b mapper size is 3183276032 bytes, boot completes on B slot, root remains available, WebView/BrowserChrome hashes remain stock, and post-unlock launcher focus returns with keyguard hidden. It does not yet make /system df larger
v0.34-system-b-ext4-grow-fec: built from live-verified v0.33, flashed to B slot, and live-verified after explicit confirmation. It keeps the v0.33 system_b partition size, erases the old system_b AVB footer, expands ext4 from 3000860672 to 3132964864 bytes, rebuilds the hashtree footer with Android FEC roots=2, and preserves all checked system APK/critical-file payloads. Device verification proves system_b mapper size is 3183276032 bytes, /system reports 3057952 1K blocks, root remains available, WebView/BrowserChrome hashes remain stock, WebViewUpdateService remains valid/current with relro 2/2, keyguard is hidden, and launcher is focused
v0.35-webview-m150-system-provider: built from live-verified v0.34, flashed to B slot, and live-verified after explicit confirmation. It is the first donor-backed WebView modernization candidate: installs the source-built Chromium M150 stock-carrier `com.android.webview` APK at `/system/app/webview/webview.apk`, hides the old product public WebView APK behind a non-`.apk` held stock path, bumps the system/product WebView package directory mtimes, rebuilds both system_b and product_b AVB hashtree footers with FEC roots=2, and keeps BrowserChrome plus framework `config_webview_packages` unchanged. Device verification proves PackageManager uses the system_b WebView path, the product public APK is absent, WebViewUpdateService selects com.android.webview 150.0.7871.28 with relro 2/2 and dirty=false, BrowserChrome remains stock, keyguard is hidden, and launcher is focused. Functional regression then reproduced the stock browser white-loading page: BrowserChrome's sandbox renderer crashes on `/system/app/BrowserChrome/oat/arm64/BrowserChrome.odex`, while Smartisan Big Bang remains normal
v0.35.1-webview-m150-browserchrome-deodex: built from v0.35, flashed to B slot, and live-verified after explicit confirmation. It keeps the M150 system WebView provider and stock BrowserChrome APK unchanged, removes `/system/app/BrowserChrome/oat/arm64/BrowserChrome.odex` plus `.vdex`, removes the empty oat directories, bumps `/system/app/BrowserChrome` mtime, rebuilds system_b FEC, and keeps product_b byte-identical to v0.35. Device verification proves BrowserChrome APK hash remains stock, BrowserChrome oat paths are absent, WebView M150 remains present, product public WebView remains absent, product held stock WebView remains present, WebViewUpdateService stays clean, keyguard/launcher state is normal after unlock, and stock BrowserChrome renders `https://www.example.com` with zero BrowserChrome-only crash markers. This fixes the v0.35 stock browser white-loading regression
v0.35.2-webview-m150-clean-product-residue: built from live-proven v0.35.1, flashed to B slot, and live-verified after explicit confirmation. It keeps v0.35.1 system_b byte-for-byte, rebuilds only product_b, removes the old `/product/app/webview` directory entirely including `.webview.apk.smartisax-v035-stock-held` and stale oat/vdex files, rebuilds product_b FEC roots=2, and produces sparse hash `977f753dee7b84adc7218f5f0f4a8fd7b4403e8e39b24c77da013c8c6b7ec2f5`. Device verification proves current WebView is `/system/app/webview/webview.apk` version 150.0.7871.28, `/product/app/webview` is absent, BrowserChrome oat is absent, relro is 2/2 with dirty=false, keyguard is hidden, and Launcher is focused. Functional checks prove stock BrowserChrome renders `https://www.example.com`, system HtmlViewer loads M150 WebView, Big Bang BOOM_TEXT starts and segments text, and WPS as a third-party host loads M150 WebView.
v0.36-smartisax-shell-debloat: flashed to B slot and booted after explicit confirmation. The hard-debloat portion passed live checks: all 19 selected ROM paths are absent, M150 WebView/stock BrowserChrome/stock Launcher/print/TNT-projection paths remain present, WebViewUpdateService still selects com.android.webview 150.0.7871.28, keyguard is hidden, and Launcher is focused. The Smartisax app did not register because PackageManager rejected `/system/app/SmartisaxShell` with the Android 11 target R+ `resources.arsc` stored/aligned requirement. The failed v0.36 sparse/system images were removed locally after v0.36.1 superseded them; reports remain under `hard-rom/inspect/v0.36-smartisax-shell-debloat/`.
v0.36.1-smartisax-shell-debloat-arsc-align: built from the same v0.35.2 baseline, flashed to B slot, and live-verified after explicit confirmation. It keeps the v0.36 debloat scope and Smartisax shell but rebuilds `SmartisaxShell.apk` with `resources.arsc` STORED and 4-byte aligned (`data_offset=3204`), fixing the Android 11 PackageManager rejection. Device verification proves `com.smartisax.browser` is served from `/system/app/SmartisaxShell/SmartisaxShell.apk`, all 19 selected ROM paths are absent, M150 WebView remains `/system/app/webview/webview.apk` version 150.0.7871.28 with relro 2/2 and dirty=false, stock BrowserChrome/Launcher/print/TNT-projection paths remain present, keyguard is hidden, and Launcher is focused.
v0.37a-textboom-live-system-base: built from live-verified v0.36.1, offline-verified, live-preflighted, flashed to B slot, booted, and passed the read-only pre-clean verifier. It promotes the live `/data/app` TextBoom v3.2.2 APK byte-for-byte into `/system/app/TextBoom/TextBoom.apk` without manifest/code/resource edits, preserving the original v1/JAR Smartisan signature and avoiding the known manifest-edit certificate-collection failure. Device verification proves the system TextBoom APK hash matches the live v3.2.2 APK. The separately confirmed PackageManager cleanup attempt failed: both `cmd package uninstall-system-updates` and `pm uninstall -k` leave the active package served from `/data/app`, so post-clean Big Bang/TextBoom testing is still blocked until a safer PM-state repair plan is approved.
v0.37b-textboom-live-system-libs-deodex: built from v0.37a, offline-verified, live-preflighted, flashed to B slot, booted, read-only verified, and then repaired after separate explicit approval so TextBoom is served from `/system/app/TextBoom/TextBoom.apk` rather than the old `/data/app` updated-system shadow. It keeps the v3.2.2 TextBoom system APK byte-identical, adds the APK's 13 `armeabi-v7a` native libraries under `/system/app/TextBoom/lib/arm`, removes stale `/system/app/TextBoom/oat`, rebuilds system_b FEC roots=2, and preserves M150 WebView, stock BrowserChrome, stock Launcher, and Smartisax hashes. Device verification proves the system package has all 13 native libs, no TextBoom oat, no `UPDATED_SYSTEM_APP` flag, and Big Bang BOOM_TEXT starts from the system package and segments the test text.
v0.38-sidebar-font-ocr-disabled: built from live-verified v0.37b, flashed to B slot, and live-verified after explicit confirmation. It is the stage-1 behavioral stop for Sidebar/One Step font OCR: `/system/priv-app/Sidebar/Sidebar.apk` is replaced with the font-OCR-disabled APK, `BoomFontActivity` is disabled, `ACTION_BOOM_FONT` no longer resolves, the font tool-button layout is hidden, the launch path is no-oped, Sidebar package mtimes are bumped, and system_b FEC roots=2 is rebuilt. Device verification proves the live Sidebar APK hash matches `b0a7c046...`, SidebarService remains bound from system, Sidebar providers and overlay windows remain present, `font_lookup_switch=0`, and manual corner-swipe verification confirms the One Step panel still opens with `sidebar_switch_status=1` and `side_bar_zoom_type=2`; TextBoom/Big Bang, M150 WebView, stock BrowserChrome rendering, and Smartisax remain functional. This is the previous stable stage-1 stop before v0.39's code deletion.
v0.39-sidebar-font-ocr-deleted: built from live-verified v0.37b, offline-verified, live-preflighted, flashed to B slot after explicit confirmation, and live-verified. It replaces `/system/priv-app/Sidebar/Sidebar.apk` with the v0.39 Sidebar APK whose hash is `9a249c33...`. The APK/image/device verifiers prove `BoomFontActivity`/`FontResultActivity` manifest declarations, `ocr_key`, Sidebar `open/font` classes, Sidebar-local `com/intsig/csopen`, `IdentifyFontView`, `METHOD_FONT_REQUEST -> FontUtils`, and ToolButtonAdapter type=1 layout mapping are removed while TextBoom v3.2.2, TextBoom `lib/arm`, M150 WebView, BrowserChrome, Smartisax, and system_b/product_b FEC roots=2 are retained. Device verification proves slot `_b`, boot complete, root available, keyguard hidden, SidebarService/providers/windows present, `ACTION_BOOM_FONT` unresolved, and manual corner-swipe verification confirms the One Step panel still opens with its blank reserved top area. Big Bang/TextBoom, M150 WebView live-state, BrowserChrome rendering, and Smartisax shell all pass functional checks. Sparse super hash is `a3672c3d32e7acedaf83051b289df86c729e91eb3e24f4e958b3fa4b42560f79`. TextBoom/CamScanner image OCR code is intentionally left for the later PP-OCR adapter/benchmark gate.
v0.40-textboom-ppocr-noop-adapter: built from live-verified v0.39, offline-verified, live-preflighted, flashed to B slot after explicit confirmation, booted, and live-verified. It replaces only `/system/app/TextBoom/TextBoom.apk` with a stock-shell TextBoom APK whose changed payload is `classes2.dex` only and whose hash is `e2f659ae...`. The APK, image, and live verifiers prove `BoomOcrActivity.initView()` and `BoomAccessOcrActivity.initOcr()` instantiate `LocalPpOcrApi` instead of `CsOcr`; `LocalPpOcrApi` implements `IOcrApi` and returns `onResultSuccess(empty ArrayList)`; legacy `CsOcr`, TextBoom-local `com.intsig.csopen`, and `ocr_key` remain present for this no-op gate. Device verification proves slot `_b`, boot complete, root available, SELinux Enforcing, TextBoom served from `/system/app/TextBoom/TextBoom.apk` without `UPDATED_SYSTEM_APP`, Sidebar v0.39, M150 WebView, Smartisax, and TextBoom `lib/arm` retained. Functional smoke proves BOOM_TEXT starts and segments text, BrowserChrome renders `https://www.example.com`, WebViewUpdateService selects com.android.webview 150.0.7871.28, Smartisax reports M150/WebGPU/WebGL2/localStorage ready, and image OCR enters `BoomOcrActivity`, triggers `startOcrCropped`, then returns empty/no-result behavior without CamScanner/CSOpenApi crash markers. Sparse super hash is `e1dd20fb38d7e8e49b7e111d8a92c59e1142a1bd6fe992cb1fb752a51e54ab7b`.
v0.41-textboom-ppocr-runtime-adapter: built from live-stable v0.39, offline-verified, live-preflighted, flashed to B slot after explicit confirmation, and boot/package verified. It replaces `/system/app/TextBoom/TextBoom.apk` with a stock-shell TextBoom APK whose changed stock payload is `classes2.dex`, and whose added payloads are `classes4.dex`, PP-OCRv6 small det/rec ONNX models plus `inference.yml`, and four arm64 runtime libraries. The APK hash is `6f0d3964234f57c059f70446ba330e9dcb8a3741ae9ce97dfdc8d6fe7ce880a6`; sparse super hash is `f65fd372c8ac4642d8ed0ead7abe8535f904f740a6020b19019590ef3eacbce4`. Flashing wrote 9/9 sparse chunks, erased `misc`, and rebooted normally. The first read-only verifier was blocked by keyguard; the user manually swiped into the desktop, then the final read-only verifier passed with Smartisax focused and keyguard hidden. Device verification proves slot `_b`, boot complete, root available, SELinux Enforcing, TextBoom served from `/system/app/TextBoom/TextBoom.apk` without `UPDATED_SYSTEM_APP`, Sidebar v0.39, M150 WebView, Smartisax, arm64 ORT/OpenCV runtime libs, and TextBoom `lib/arm` retained. BOOM_TEXT starts `com.smartisanos.textboom/.BoomActivity` and segments the test text. Real image OCR enters `BoomOcrActivity`, but fails before PP-OCR inference because TextBoom runs as `armeabi-v7a`/`app_process32` while v0.41 only added ORT/OpenCV libs under `/system/app/TextBoom/lib/arm64`; logcat reports OpenCV init failed with `library "libopencv_java4.so" not found`, then `CSOCR onError errorCode:-101`. The next candidate is v0.41.1: add 32-bit ORT/OpenCV runtime libs under `/system/app/TextBoom/lib/arm` while keeping the v0.41 APK hash stable.
v0.41.1-textboom-ppocr-runtime-arm32-libs: built from v0.41, offline-verified, live-preflighted, flashed to B slot after explicit confirmation, and live-verified through the first TextBoom PP-OCR image result. It keeps the v0.41 TextBoom APK hash `6f0d3964...` unchanged, retains the existing 32-bit TextBoom `libc++_shared.so` hash `c93fd24d...`, retains the v0.41 arm64 ORT/OpenCV libs, and adds 32-bit `libonnxruntime.so`, `libonnxruntime4j_jni.so`, and `libopencv_java4.so` under `/system/app/TextBoom/lib/arm` for TextBoom's `armeabi-v7a`/`app_process32` runtime. The sparse super hash is `1517f5acc76554b8537938daf99938ad6d17916088c4e8e73c787fc1007eee58`; system_b hash is `00908fe7a218300211d1e42084faf85e9e934412180da5fdd038a5ebe79c7f8f`. Flashing wrote 9/9 sparse chunks, erased `misc`, and rebooted normally. Read-only verification proves slot `_b`, boot complete, root uid=0, SELinux Enforcing, Smartisax focused, keyguard hidden, TextBoom served from `/system/app/TextBoom/TextBoom.apk` without `UPDATED_SYSTEM_APP`, `primaryCpuAbi=armeabi-v7a`, TextBoom APK hash unchanged, all expected arm32/arm64 runtime library hashes match, and product_b remains the v0.35.2 WebView cleanup image. BOOM_TEXT starts `com.smartisanos.textboom/.BoomActivity` and segments the test string. BOOM_IMAGE starts `com.smartisanos.textboom/.ocr.BoomOcrActivity`, runs PP-OCR/ORT without the v0.41 `libopencv_java4.so not found` failure, and lands on a result page with visible OCR text from the Smartisax screenshot (`SMARTISAX`, `Refresh`, `Browser`, `WebGPU`, `WebGL2`, etc.) totaling 115 UI-reported characters. First OCR memory capture reports TextBoom total PSS about 269 MB and native heap PSS about 97 MB. Residual observations: one unrelated `mediaserver` fatal signal appeared during BOOM_TEXT log capture and one `java.io.IOException: Permission denied` appeared near the end of BOOM_IMAGE logs; neither is currently a TextBoom blocker. Next gate is broader corpus/quality/latency/memory/regression validation before deleting legacy CsOcr/Intsig/ocr_key.
v0.42-textboom-ppocr-preview-path: built from offline/live-proven v0.41.1, offline-verified, live-preflighted, flashed to B slot after explicit confirmation, booted, and passed the read-only verifier. It kept the v0.41.1 PP-OCR runtime/APK bridge and arm32/arm64 ORT/OpenCV library hashes, changed only TextBoom `classes2.dex`, and moved `FileUtils.OCR_IMAGE_DIR` from stale public `/sdcard/.boom` to `/sdcard/Android/data/com.smartisanos.textboom/files/.boom`. Live BOOM_IMAGE regression then proved OCR was still healthy but the preview-file gate failed: all three cold cases launched `com.smartisanos.textboom/.ocr.BoomOcrActivity`, produced matching OCR chips, reported no TextBoom fatal/native-link failures, but `/sdcard/Android/data/com.smartisanos.textboom/files/.boom/imageboom.jpg` was missing and `BoomChipPage` logged `BitmapFactory` ENOENT for that path. v0.42 is therefore a live-stable but preview-path-failed experiment, not the next flash target.
v0.42.1-textboom-ppocr-preview-media-path: built from v0.41.1 as a minimal follow-up after v0.42's Android/data ENOENT result, offline-verified, live-preflighted, flashed to B slot after explicit confirmation, booted, and passed the read-only verifier. It moved `FileUtils.OCR_IMAGE_DIR` to `/sdcard/Android/media/com.smartisanos.textboom/.boom` and kept the same PP-OCR runtime/APK bridge plus arm32/arm64 ORT/OpenCV library hashes. Live BOOM_IMAGE regression still failed the preview-file gate: all three cases launched `BoomOcrActivity`, produced matching PP-OCR chips, and had no TextBoom fatal/native-link failures, but `/sdcard/Android/media/com.smartisanos.textboom/.boom/imageboom.jpg` was missing and result-page `BitmapFactory` logged ENOENT. Static smali/log inspection proved the live `startOcrCropped(1)` path calls `dealSaveBitmapResult(bitmap)`, which starts `LocalPpOcrApi` without entering the old `TaskHandler -> saveBMtoLocal -> dealQrcode` branch. v0.42.1 is therefore live-stable but preview-save-missing, not the next flash target.
v0.42.2-textboom-ppocr-preview-save-before-ocr: built from v0.41.1 after v0.42.1 proved the Android/media path was read but never written; offline-verified, live-preflighted, flashed to B slot after explicit confirmation, booted, and live-verified. It keeps the Android/media preview path and patches `BoomOcrActivity.dealSaveBitmapResult(bitmap)` to call `FileUtils.saveBMtoLocal(bitmap, "imageboom.jpg")` before `IOcrApi.startOcr(...)`, so the PP-OCR runtime still receives the in-memory bitmap and the result page can read the same bitmap from disk. APK hash is `b783bb1face44039a8065991ef0274ae717bad3ef889618df995409baf4ebc98`; sparse super hash is `e74e76960e15eb9a608742cafdf1bbfda597b9277f922ed019c6b525f328cb40`; system_b hash is `4ee52779f4e176c4ac8df33061aa197aae40482afe2e065b7e22ce4c3b7c93c7`. The APK builder proves only `classes2.dex` changes, the stock-shell signature boundary remains v1/JAR with classes2 digest mismatch, `dealSaveBitmapResult` saves before startOcr, legacy CsOcr/Intsig/ocr_key remain, and the offline image verifier proves sparse/system/product hashes, system_b/product_b FEC roots=2, TextBoom preview-path literal, retained LocalPpOcrApi/LocalPpOcrRuntime, and retained arm32/arm64 runtime library hashes. The live read-only verifier proves slot `_b`, boot complete, root uid=0, SELinux Enforcing, TextBoom APK/runtime hashes, Android/media preview-path literal, and retained WebView/Smartisax/Sidebar state. The live BOOM_IMAGE regression proves the result-page preview bug is fixed for the current fixed filename route: `smartisax_home`, `settings_main`, and `textboom_app_details` all launch `BoomOcrActivity`, produce matching PP-OCR chips, write distinct `/sdcard/Android/media/com.smartisanos.textboom/.boom/imageboom.jpg` hashes (`85c8d407...`, `18970a68...`, `5907f5ad...`), report `unchanged_image_file_cases=[]`, and show no TextBoom fatal/native-link failure.
v0.43a-textboom-csocr-intsig-delete: built offline from the v0.42.2 behavior boundary using the v0.41.1 PP-OCR runtime source APK plus the v0.42.2 Android/media preview-save patch, offline-verified, live-preflighted, flashed to B slot after explicit confirmation, and rejected after post-boot verification. It kept LocalPpOcrApi/LocalPpOcrRuntime, PP-OCRv6 small models, Android/media preview path, and arm32/arm64 ORT/OpenCV library hashes, while deleting TextBoom `CsOcr` smali, deleting TextBoom-local `com.intsig.csopen` smali, removing manifest `ocr_key`, and changing the remaining OCR error log prefix from `CSOCR` to `PPOCR`. APK hash was `dbde0433b9a4bbec84ebb226a28b86188ece2c90a15f69c5099ddee6a6d6cd0e`; sparse super hash was `5384e2964de7105db2adbf26d42ae0529af26ce4d0666b97a062578762a7f097`; system_b hash was `41eded90f93a306550f9301a0a675845511cdc242e4383596b5a89780dd20a25`. The phone booted normally on B slot with root, but PackageManager did not register `com.smartisanos.textboom`: `/system/app/TextBoom/TextBoom.apk` existed and matched hash, while `pm path com.smartisanos.textboom` and BOOM intent resolution returned no package/activity. Root cause is attributed to changing `AndroidManifest.xml` inside this original-cert stock-shell APK. The large v0.43a sparse/system images were removed after v0.43b superseded it; reports remain under `hard-rom/inspect/v0.43a-textboom-csocr-intsig-delete/`.
v0.43b-textboom-csocr-intsig-delete-manifest-retained: built as the v0.43a repair, offline-verified, live-preflighted, flashed to B slot after explicit confirmation, booted, and live-verified. It retains the original `AndroidManifest.xml` and `ocr_key`, changes only `classes2.dex`, removes TextBoom `CsOcr` smali, removes TextBoom-local `com.intsig.csopen` smali, changes the remaining OCR error log prefix from `CSOCR` to `PPOCR`, and keeps the v0.42.2 Android/media preview-save behavior plus PP-OCR runtime. APK hash is `44d4f4393e061faf77ace20073d460dc8102797dd0847351a84e18fec886b192`; sparse super hash is `e88559e276cb9c4fec68f63687af90bee937dde04e05ec6a7320b6d0645e226c`; system_b hash is `404922eb1a96e0616d781872cc5bdd2150ad26952e880026fae8b87ce1f0d15d`. Device verification proves slot `_b`, boot complete, root uid=0, SELinux Enforcing, TextBoom served from `/system/app/TextBoom/TextBoom.apk` without `UPDATED_SYSTEM_APP`, `primaryCpuAbi=arm64-v8a`, TextBoom APK hash `44d4f439...`, and retained arm32/arm64 ORT/OpenCV hashes. BOOM_IMAGE live regression passed three cold-start cases (`smartisax_home`, `settings_main`, `textboom_app_details`): all launch `com.smartisanos.textboom/.ocr.BoomOcrActivity`, update `/sdcard/Android/media/com.smartisanos.textboom/.boom/imageboom.jpg`, show OCR text counts, and report zero fatal/native-link markers. BOOM_TEXT launches `com.smartisanos.textboom/.BoomActivity` and segments the test text. Smartisax, Sidebar package path, M150 WebView provider, keyguard hidden state, and B-slot boot state are retained. Residual note: the live PackageManager now selects `arm64-v8a`, with TextBoom total PSS around 359-386 MB in the three image OCR cases; decide separately whether to accept this or force `armeabi-v7a` in a follow-up image.
v0.43c-textboom-force-arm32-abi: built from the v0.43b behavior boundary as an ABI-control candidate, offline-verified, live-preflighted, flashed to B slot after explicit confirmation, booted, and rejected after live validation. It keeps the original `AndroidManifest.xml`/`ocr_key`, keeps the v0.43b CsOcr/Intsig code deletion and v0.42.2 Android/media preview-save behavior, removes APK-internal `lib/arm64-v8a/*`, removes system `/system/app/TextBoom/lib/arm64`, and retains the arm32 ORT/OpenCV runtime libraries under `/system/app/TextBoom/lib/arm`. APK hash is `0627630d5f6e06a41b9f21c7a5cacc82be571eec4984d90ef715f681be6644d7`; sparse super hash is `0b42d185cfdc187b1065be15a3b0cf897be85dd05dceac9569e03341dda9ace2`; system_b hash is `2b57378c560de0f4dddaee3b49d40bb45b0b44610c56e41301bcf1a9ed621e01`. Flashing wrote 9/9 sparse chunks, erased `misc`, and rebooted normally on B slot. The intended post-flash verifier failed because PackageManager still records `primaryCpuAbi=arm64-v8a`, even though `/system/app/TextBoom/lib/arm64` is absent and the APK no longer has `lib/arm64-v8a/*`. A truth-state verifier recorded `WARN_READ_ONLY_V043C_TEXTBOOM_ARM64_PM_WITH_ARM64_LIBS_ABSENT`: boot complete, root uid=0, SELinux Enforcing, TextBoom served from `/system/app/TextBoom`, APK hash `0627630d...`, retained arm32 runtime hashes, and absent arm64 lib dir. BOOM_TEXT starts and focuses `com.smartisanos.textboom/.BoomActivity`; WebView M150, Smartisax, Sidebar, and keyguard-hidden state remain normal. BOOM_IMAGE is not accepted: all three fixed cases launch `BoomOcrActivity` and write a new `imageboom.jpg`, but focus returns to the source app, UI result text is just source-screen text, and logcat shows `OpenCVUtils: Failed to initialize OpenCV: dlopen failed: library "libopencv_java4.so" not found` plus `TextBoomLocalPpOcr: local PP-OCR failed`. Conclusion: removing arm64 native libs alone is insufficient to force TextBoom into `armeabi-v7a`; accepted TextBoom/OCR base remains v0.43b unless v0.43d live validation succeeds. The large v0.43c sparse/system/work artifacts were removed after v0.43d superseded it; manifests and reports remain.
v0.43d-textboom-codepath-arm32-abi: built offline from the v0.43b/v0.43c behavior boundary, verified offline, live-preflighted, flashed to B slot after explicit confirmation, booted, and rejected after live validation. It keeps the original `AndroidManifest.xml`/`ocr_key`, keeps the v0.43b CsOcr/Intsig code deletion and v0.42.2 Android/media preview-save behavior, reuses the v0.43c force-arm32 APK hash `0627630d5f6e06a41b9f21c7a5cacc82be571eec4984d90ef715f681be6644d7`, moves the public system app path to `/system/app/TextBoomArm32/TextBoomArm32.apk`, removes the old public `/system/app/TextBoom/TextBoom.apk`, retains the old stock TextBoom APK only as hidden non-`.apk` held path `/system/app/TextBoom/.TextBoom.apk.smartisax-v0.43d-textboom-codepath-arm32-abi-old-codepath-held`, removes `/system/app/TextBoom/lib/arm64`, and hardlinks the retained arm32 ORT/OpenCV libraries under `/system/app/TextBoomArm32/lib/arm`. Sparse super hash is `c9c2d6013a933f5fcf1374bcb0c1df6940c4110d3ae138192236cf5865801bc2`; system_b hash is `d34e00f433497405af81438d8c7bb1763b75d623820123c7e7c1fb57e42ecda7`. Offline verifier `PASS_OFFLINE_IMAGE_V043D_TEXTBOOM_CODEPATH_ARM32_ABI` proves system_b/product_b FEC roots are retained, the target APK/hash matches, old public TextBoom APK is absent, the hidden held stock APK matches the original hash, target arm64 libs are absent, and the Android/media preview path plus LocalPpOcrApi/LocalPpOcrRuntime remain. Live truth-state verifier `WARN_READ_ONLY_V043D_CODEPATH_CHANGED_ABI_STILL_ARM64` proves boot complete, slot `_b`, root uid=0, SELinux Enforcing, TextBoom served from `/system/app/TextBoomArm32`, old public TextBoom APK absent, target arm64 lib dir absent, but `primaryCpuAbi=arm64-v8a`. `/data/system/packages.xml` records `codePath="/system/app/TextBoomArm32"` and `primaryCpuAbi="arm64-v8a"`, the live process runs as `/system/bin/app_process64`, and dalvik-cache is under `arm64/system@app@TextBoomArm32@TextBoomArm32.apk`. BOOM_TEXT starts `com.smartisanos.textboom/.BoomActivity`, but BOOM_IMAGE is not accepted: all three fixed cases launch `BoomOcrActivity` and write a new `imageboom.jpg`, then return source-screen UI text while logcat shows `OpenCVUtils: Failed to initialize OpenCV: dlopen failed: library "libopencv_java4.so" not found`. Conclusion: changing codePath alone is insufficient to force TextBoom into `armeabi-v7a`; accepted TextBoom/OCR base remains v0.43b unless a v0.43e plan succeeds.
v0.43e-textboom-codepath-arm64-runtime-repair: built offline from the v0.43d behavior boundary, offline-verified, live-preflighted, flashed to B slot after explicit confirmation, booted, and live-verified. It keeps the v0.43d public TextBoom path `/system/app/TextBoomArm32/TextBoomArm32.apk`, old public `/system/app/TextBoom/TextBoom.apk` absence, hidden held stock APK, v0.43b CsOcr/Intsig code deletion, v0.42.2 Android/media preview-save behavior, and the force-arm32 APK hash `0627630d5f6e06a41b9f21c7a5cacc82be571eec4984d90ef715f681be6644d7`. Unlike v0.43d, it accepts PackageManager's observed `primaryCpuAbi=arm64-v8a` and restores target system arm64 ORT/OpenCV runtime libraries under `/system/app/TextBoomArm32/lib/arm64` while leaving APK-internal `lib/arm64-v8a/*` absent. Sparse super hash is `d646db5c6462a80735327a3ba8bda2acc60b540df18f150c2d2cf70320f40863`; system_b hash is `858e9922e126444c66c04e94515bc3fd16e8991c45d557cfac926e2d2d9fa01f`. Build verifier `PASS_BUILD_V043E_TEXTBOOM_CODEPATH_ARM64_RUNTIME_REPAIR`, offline verifier `PASS_OFFLINE_IMAGE_V043E_TEXTBOOM_CODEPATH_ARM64_RUNTIME_REPAIR`, and live verifier `PASS_READ_ONLY_V043E_TEXTBOOM_CODEPATH_ARM64_RUNTIME_REPAIR` prove system_b/product_b FEC roots are retained, the target APK/hash matches, old public TextBoom APK is absent, the hidden held stock APK matches the original hash, arm32 libs remain, target arm64 libs are present with expected hashes, APK-internal arm64 libs are absent, TextBoom PackageManager codePath/resourcePath are `/system/app/TextBoomArm32`, and `primaryCpuAbi=arm64-v8a`. Flashing wrote 9/9 sparse chunks, erased `misc`, rebooted normally, and reached `sys.boot_completed=1` on B slot. BOOM_TEXT starts `com.smartisanos.textboom/.BoomActivity`. BOOM_IMAGE regression passes three cold-start cases (`smartisax_home`, `settings_main`, `textboom_app_details`): all launch `com.smartisanos.textboom/.ocr.BoomOcrActivity`, update `/sdcard/Android/media/com.smartisanos.textboom/.boom/imageboom.jpg`, show OCR text counts, and report `fatal_marker_count=0` plus `unsatisfied_link_marker_count=0`. WebView M150 remains current/clean with relro 2/2, Smartisax remains the default Home, SidebarService remains bound from `/system/priv-app/Sidebar/Sidebar.apk`, keyguard is hidden, and the device was returned to Smartisax Home after validation. TextBoom image-OCR PSS in this live run is about 350-385 MB, so broader PP-OCR quality/memory work should continue from this accepted arm64 line.
v0.44-textboom-ppocr-legacy-ocr-cleanup: APK-only candidate built from the live-proven v0.43e TextBoom APK and verified offline. It keeps the original AndroidManifest.xml and manifest `ocr_key` because v0.43a proved manifest edits make PackageManager ignore TextBoom, changes only `classes2.dex` and `resources.arsc`, forces `BoomAccessOcrActivity` accessibility OCR to use `LocalPpOcrApi` rather than the old connectivity-triggered online branch, removes the hardcoded `imgs-sandbox.intsig.net` URL from classes2.dex, removes CamScanner/扫描全能王 wording from OCR resource strings, and renames inert `ocr_camscanner_*` resource symbols to storage-neutral names while preserving IDs. APK hash is `fe761609aac2be4eade7bc747bfdc429497f5e43627a4f19b4d76b5ce22faa26`. Offline APK checks prove changed ZIP entries are exactly `classes2.dex,resources.arsc`, `resources.arsc` is STORED and 4-byte aligned, `LocalPpOcrApi`/`LocalPpOcrRuntime` remain, old Intsig/CsOcr/CamScanner executable strings are absent, CamScanner wording is absent from resources, and manifest `ocr_key` is retained. This is not yet a ROM image, live preflight, or flash target.
v0.pm0-services-jar-noop: PackageManager framework no-op gate built, live-preflighted, flashed to B slot after exact confirmation, booted, and read-only verified. `tools/r2-build-services-pm-noop-jar.sh` decoded stock `/system/framework/services.jar`, rebuilt it without smali edits, merged only rebuilt `classes.dex` and `classes2.dex` into the stock jar shell, zipaligned the result, verified all entries are STORED, retained stock non-dex entries including `META-INF/MANIFEST.MF`, and copied PMS smali evidence for `PackageManagerService`, `PackageAbiHelperImpl`, `PackageCacher`, `PackageManagerServiceUtils`, and `Settings`. Output jar is `hard-rom/build/framework/services-pm-noop-roundtrip.jar` with hash `30ff020c9dead1afba480dfc075b50454723296376feae0b20a1a58e82f763bc`. `tools/r2-hardrom-build-v0.pm0-services-jar-noop.sh` then started from live-proven v0.43e system_b, audited unique block ownership for public stock `services.jar` and arm64 `services.art/odex/vdex`, removed those public paths as narrow shared-block exceptions, wrote the no-op services.jar, rebuilt system_b FEC roots=2, and produced a system_b image hash `e6341016f5f453f5734916c88fa3efaa51c937f9533f58b9e36cf36a3a43440e`. Offline verifier `PASS_OFFLINE_IMAGE_V0PM0_SERVICES_JAR_NOOP` proves AVB/FEC, fsck, public services.jar hash, changed entries `classes.dex,classes2.dex`, retained `META-INF/MANIFEST.MF`, and absence of public stale services preopt. `tools/r2-hardrom-pack-super-v0.pm0-services-jar-noop.sh` packed the flashable sparse super `hard-rom/build/super-otatrust-v0.pm0-services-jar-noop.sparse.img` with hash `4834d9d233e7243f61211b81b73e15fb3f293d45d80fcecbc7612bad6c4cf1c7`; lpdump/sparse range verification proves all nine partition slices match their source hashes, including system_b at start sector 8306688 with sector count 6217336. The B-slot flash wrote 9/9 sparse chunks, erased `misc`, rebooted normally, and reached `sys.boot_completed=1` on `_b`. Live verifier `PASS_READ_ONLY_V0PM0_SERVICES_JAR_NOOP` proves root uid=0, SELinux Enforcing, system_server `start_count=1`, live `/system/framework/services.jar` hash `30ff020c9dead1afba480dfc075b50454723296376feae0b20a1a58e82f763bc`, public stale `/system/framework/oat/arm64/services.{art,odex,vdex}` absent, key packages still resolving from `/system/app/webview`, `/system/app/TextBoomArm32`, `/system/app/SmartisaxShell`, and `/system/priv-app/Sidebar`, WebView M150 current with relro 2/2 and dirty=false, and no recent fatal markers. Automated unlock did not dismiss Keyguard, but Smartisax is focused behind it; this is not a boot/PMS failure. The raw v0.pm0 system_b intermediate and older v0.41.1/v0.43b image artifacts were removed after sparse packing to restore local free space; the flashable v0.pm0 sparse remains local as the current live image.
v0.pm1-pms-cache-allowlist: first real PackageManager behavior-policy candidate after the live-proven v0.pm0 services.jar no-op. It is built, offline-verified, live-preflighted, flashed to B slot after exact confirmation, booted, and live-verified. `tools/r2-build-services-pm1-cache-allowlist-jar.sh` starts from `services-pm-noop-roundtrip.jar`, adds `com.android.server.pm.SmartisaxPackagePolicy`, and patches only `ParallelPackageParser.parsePackage(File,int)` so `/system/app/SmartisaxShell`, `/system/app/TextBoomArm32`, `/system/app/TextBoom`, and `/system/priv-app/Sidebar` bypass PackageParser cache reads during boot scan. The final services.jar hash is `84b3f17f6fae929c824310b684da5291ac3388028d0e9b054f8cab1252d38e40` and only `classes.dex` changes. `tools/r2-hardrom-build-v0.pm1-pms-cache-allowlist.sh` extracts the true pm0 `system_b` lpdump slice `system_b=8306688:6217336`, replaces only `/system/framework/services.jar`, keeps public services preopt absent, and rebuilds AVB/FEC roots=2. system_b hash is `8b22c971bfb63d506104df3096031b6524aa738952294fb294aaac1fac98228c`. Sparse super hash is `dd64f8a741dc434763bf6d9518bd0ee74c33cbcf3471121056883f591fc34f52`. Offline verifier `PASS_OFFLINE_IMAGE_V0PM1_PMS_CACHE_ALLOWLIST` proves AVB/FEC, fsck, sparse system_b slice equality, services.jar hash, `SmartisaxPackagePolicy`, `ParallelPackageParser` policy call, public preopt absence, and PMS neighbor classes byte-identical or const-string-jumbo equivalent. Flashing wrote 9/9 sparse chunks, erased `misc`, rebooted normally, and reached `sys.boot_completed=1` on `_b` with system_server `start_count=1`. Live verifier `PASS_READ_ONLY_V0PM1_PMS_CACHE_ALLOWLIST` proves root uid=0, SELinux Enforcing, live services.jar hash `84b3f17f6fae929c824310b684da5291ac3388028d0e9b054f8cab1252d38e40`, public services preopt absent, key packages resolving from `/system/app/webview`, `/system/app/TextBoomArm32`, `/system/app/SmartisaxShell`, and `/system/priv-app/Sidebar`, WebView M150 current/clean with relro 2/2, fatal package-scan markers absent, and SmartisaxPMS boot logs for Sidebar, TextBoom, TextBoomArm32, and SmartisaxShell cache-bypass decisions. Keyguard is showing while Smartisax is focused behind it; this is not a boot/PMS failure.
v0.kg1-smartisax-skip-keyguard: built, offline-verified, flashed to B slot after exact confirmation, booted, and live-verified. It keeps pm1's PackageManager policy and changes only `services.jar` `classes2.dex`: `SmartisaxKeyguardPolicy` reads `persist.smartisax.skip_keyguard` with default true, and `KeyguardServiceDelegate$1.onServiceConnected()` sets `KeyguardState.enabled=false` before the stock `KeyguardServiceWrapper.setKeyguardEnabled(false)` replay. Smartisan's stock `KeyguardViewMediator.setKeyguardEnabled(false)` still refuses disabling when a secure keyguard or SIM PIN is active. The kg1 services.jar hash is `0f8991d4f9d7f0bf65407d62c180a8e98852135584f05cda5a57cba955fae9b6`; system_b hash is `fd88c39e3716dcd7f6d018b651ec69c3e2457995afb78a6bc6c5ae5a95c513b2`; sparse super hash is `450c5e1e34b20a7fd66422c96e359bf949e3968a62c3f6f73db81a229706518c`. Offline verifier `PASS_VERIFY_V0KG1_SMARTISAX_SKIP_KEYGUARD_OFFLINE_IMAGE` proves AVB/FEC, fsck, sparse system_b slice equality, services.jar hash, retained pm1 policy, kg1 Keyguard hook, and public services preopt absence. Flashing wrote 9/9 sparse chunks, erased `misc`, rebooted normally, and reached `sys.boot_completed=1` on `_b`. Live verifier `PASS_READ_ONLY_V0KG1_SMARTISAX_SKIP_KEYGUARD` proves root uid=0, SELinux Enforcing, live `/system/framework/services.jar` hash `0f8991d4f9d7f0bf65407d62c180a8e98852135584f05cda5a57cba955fae9b6`, `isKeyguardShowing=false`, and current focus `com.smartisax.browser/.ShellActivity`, so the no-password boot now lands directly in Smartisax Home.
v0.usb1-no-smartisan-cdrom: built offline from live-proven v0.kg1, live-preflighted, flashed to B slot after exact confirmation, booted, and live-verified. It patches only `vendor_b`, keeps `/vendor/etc/cdrom_install.iso` retained as inert payload, removes the four `mass_storage.0` configfs symlink lines from `/vendor/etc/init/hw/init.qcom.usb.rc`, changes the charger fallback in `/vendor/etc/init/hw/init.qcom.rc` from `mass_storage` to `charging`, preserves ADB/MTP routes, and rebuilds vendor_b AVB/FEC roots=2. The final candidate uses direct replacement only after unique-block owner audit because a rejected trial showed `debugfs ln` can create inode-0 directory entries in this vendor image. Candidate sparse hash is `1608da03f036a4e9d4972d7c892fd018903e603a299040e5464a1512547829bc`; vendor_b hash is `92cc0620019295f7e2ceeb982c011441ba81d65a46376c07eab032827d668afd`. Offline verifier `PASS_OFFLINE_IMAGE_V0USB1_NO_SMARTISAN_CDROM` proves fsck, vendor FEC, USB text patches, ISO retention, and sparse vendor_b slice equality. Flashing wrote 9/9 sparse chunks, erased `misc`, rebooted normally, and reached `sys.boot_completed=1` on `_b`. Live verifier `PASS_READ_ONLY_V0USB1_NO_SMARTISAN_CDROM` proves ADB remains online, root uid=0, SELinux Enforcing, Smartisax Home focused with `isKeyguardShowing=false`, and active `/config/usb_gadget/g1/configs/b.1` links MTP, diag, diag_mdm, and ADB but not `mass_storage.0`; macOS volume read-only check reports `NO_SMARTISAN_TRANSFER_TOOL_VOLUME_OBSERVED`.
v0.usb2-physical-cdrom-iso-delete: built offline from live-proven v0.usb1, live-preflighted, flashed to B slot after exact confirmation, booted, and live-verified. It patches only `vendor_b`, removes `/vendor/etc/cdrom_install.iso`, keeps the v0.usb1 USB init behavior, rebuilds vendor_b AVB/FEC roots=2, and produces sparse hash `239b95b7ebbb467858c40b8e40a268cb1d83be145f5e9cddd8e2dc66a78153d0` plus vendor_b hash `f97230d6c810f08008180b9e1a56ec95d51bf7cc63df78ceffec9e2a37dca44f`. The block audit found ISO inode 536, size 41353216, 9462 logical block entries, 9392 unique physical blocks, and 70 internal duplicate block entries. After deletion and e2fsck, 9391 old ISO blocks were free and zeroed; one old block was reassigned to existing `/media/icon/cn.kuwo.player/logo` and preserved. Offline verifier `PASS_OFFLINE_IMAGE_V0USB2_PHYSICAL_CDROM_ISO_DELETE` proves fsck, vendor FEC, `cdrom_iso_absent=ok`, old HandShaker/transfer-guide payload strings absent, v0.usb1 USB text retained, and sparse vendor_b slice equality. Flashing wrote 9/9 sparse chunks, erased `misc`, rebooted normally, and reached `sys.boot_completed=1` on `_b`. Live verifier `PASS_READ_ONLY_V0USB2_PHYSICAL_CDROM_ISO_DELETE` proves `/vendor/etc/cdrom_install.iso` is absent, mass_storage LUN `file` is empty, active configfs links MTP, diag, diag_mdm, and ADB but not `mass_storage.0`, root uid=0, SELinux Enforcing, Smartisax focused, and `isKeyguardShowing=false`. macOS volume check reports `NO_SMARTISAN_TRANSFER_TOOL_VOLUME_OBSERVED`.
v0.wadb1-smartisax-priv-wireless-adb: built offline from live-proven v0.usb2, live-preflighted, flashed to B slot after exact confirmation, booted, and live-verified. It patches only `system_b`, moves `com.smartisax.browser` from `/system/app/SmartisaxShell/SmartisaxShell.apk` to `/system/priv-app/SmartisaxShell/SmartisaxShell.apk`, installs `/system/etc/permissions/privapp-permissions-com.smartisax.browser.xml`, and adds a guarded Smartisax Shell wireless ADB control entry while retaining v0.usb2 vendor cleanup and v0.kg1 services.jar behavior. The Smartisax APK is versionCode 2/versionName 0.2.0 with `MANAGE_DEBUGGING`, `WRITE_SECURE_SETTINGS`, and `ACCESS_WIFI_STATE`; its Javascript bridge is only attached for the local `file:///android_asset/shell/` surface and is removed before external page loads. Sparse super hash is `12e0a42afe1a39fa63948568a7bce84804052019584eaacb46b37151c6ae18cc`; system_b hash is `013d335d8ed3bda9420f553b62eb5ca7de0c23cb21b9d3a35da664e8dfee0f8b`; APK hash is `181536893fb03a6081e1e1cbee284348f6f395daef2f900942b02dafb2541314`. Offline verifier `PASS_OFFLINE_IMAGE_V0WADB1_SMARTISAX_PRIV_WIRELESS_ADB` proves fsck, system_b AVB/FEC roots=2, APK semantics, privapp XML contents, and sparse system_b slice equality. Flashing wrote 9/9 sparse chunks, erased `misc`, rebooted normally, and reached `sys.boot_completed=1` on `_b`. Live verifier `PASS_READ_ONLY_V0WADB1_SMARTISAX_PRIV_WIRELESS_ADB` proves Smartisax is served from `/system/priv-app/SmartisaxShell`, privateFlags includes `PRIVILEGED`, `WRITE_SECURE_SETTINGS` and `MANAGE_DEBUGGING` are granted, the old `/system/app/SmartisaxShell` path is absent, the privapp XML is present, current focus and HOME resolution are Smartisax, and `isKeyguardShowing=false`. Wireless ADB is off after reboot (`adb_wifi_enabled=0`, port unavailable), so the new Smartisax control can be tested from the UI as the next feature smoke.
v0.wadb2.2-smartisax-wireless-adb-binder-transact: built from the v0.wadb2.1 services.jar line, flashed to B slot, and live-verified as the first fully working Smartisax wireless ADB control build. It keeps v0.usb2 vendor cleanup, v0.kg1 Keyguard behavior, and Smartisax as a privileged system app, but changes Smartisax's ADB call path to raw Binder transact calls so hidden API reflection no longer blocks `IAdbManager`. Device verification proves Smartisax versionCode=5 from `/system/priv-app/SmartisaxShell`, services.jar hash `366bf1c3d0d25d195a51a265064d4a648b3656f4d703e507e86652072262e864`, APK hash `b560c84e918bf49e2836194a807266bc745a4f0760957c0a7045149764c1cb77`, `sys.boot_completed=1`, and slot `_b`. Live Smartisax UI testing enabled wireless ADB, returned port `42701`, connected from the Mac to `device.invalid:42701`, and verified a wireless shell with `sys.boot_completed=1`, slot `_b`, and product device `darwin`.
v0.mirror0-scrcpy-live-proof: no ROM change; installed scrcpy 4.0 on the Mac and proved HandShaker replacement screen mirroring/control over both USB and the v0.wadb2.2 wireless ADB transport. USB no-window recording, USB control smoke, wireless recording, and an interactive Metal-rendered scrcpy window all completed. `tools/r2-mirror.sh` is the first Mac-side wrapper and can launch USB/wireless mirrors or create short no-window recordings.
v0.portal1-smartisax-lan-portal-noop: built from live-proven v0.wadb2.2, offline-verified, live-preflighted, flashed to B slot after exact confirmation, and live-verified. It updates Smartisax to v0.3.0/versionCode 6, adds a Wi-Fi-bound `DevicePortalService`, serves `GET /`, `POST /api/pair`, and token-gated `GET /api/status` on port `37601`, and deliberately excludes file APIs, screen streaming, input control, and root filesystem access from this first gate. Sparse super hash is `8af6630b1911e9c697b02b4cca458f0d6609f8900046063c4372494d4a1ddd76`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL1_SMARTISAX_LAN_PORTAL_NOOP`; live result is `PASS_READ_ONLY_V0PORTAL1_SMARTISAX_LAN_PORTAL_NOOP`. Live smoke proves Smartisax is focused with Keyguard hidden, WebView M150/WebGPU/WebGL2 remain available, the Portal UI enables the service, Mac can open `http://device.invalid:37601` directly over LAN without adb forward, missing token returns 401, pairing returns a token plus status JSON, authorized `/api/status` returns device status, and `ss -ltnp` shows the service bound to `[::ffff:device.invalid]:37601` rather than `0.0.0.0`. The only noted cosmetic issue is that the Smartisax in-page label still says `SMARTISAX 0.2` despite PackageManager reporting v0.3.0/versionCode 6.
v0.portal2-smartisax-remote-screen-control: built offline from live-proven v0.portal1, offline-verified, and live-preflighted, but not flashed yet. It updates Smartisax to v0.4.0/versionCode 7, keeps `services.jar` hash `366bf1c3d0d25d195a51a265064d4a648b3656f4d703e507e86652072262e864`, and adds token-gated `GET /api/screen.png` backed by `kp -c "screencap -p"` plus `POST /api/input` backed by `kp -c "input tap/swipe ..."`. Sparse super hash is `24a2955b962595509e6799d79da299b068480815e81ddffa2a221b77a71a2cbc`; system_b hash is `8b6add09cf63da59cfe93cda433180fff0622a7be87ec14a145594e7abab3317`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL2_SMARTISAX_REMOTE_SCREEN_CONTROL`. Live preflight passed with the device online on slot `_b`, boot completed, root available, and v0.4 rollback sparse ready. Required confirmation before flashing: `确认刷入 v0.portal2-smartisax-remote-screen-control B 槽`.
v0.portal2.2-smartisax-remote-screen-control-bufferfix: flashed to B slot and live-verified as the current live Portal line. Smartisax v0.4.2/versionCode 9 is served from `/system/priv-app/SmartisaxShell`, Portal pairing/status works over LAN, and `/api/input` tap/swipe succeeds through `privileged-inputmanager`. `/api/screen.png` still returns 500 with `surfacecontrol_screenshot_returned_null`, and logcat reports `SurfaceControl: Failed to take screenshot`; the likely boundary is that `READ_FRAME_BUFFER` is signature-only and not granted to the self-signed Smartisax priv-app.
v0.portal2.3-smartisax-framebuffer-grant: built, offline-verified, live-preflighted, flashed to B slot after exact confirmation, booted, and live-verified. It keeps the v0.portal2.2 Smartisax APK unchanged and replaces only `/system/framework/services.jar` with a narrow PackageManager signature-permission policy granting `android.permission.READ_FRAME_BUFFER` only to `com.smartisax.browser`. Services jar hash is `0b0811858d794f22a4e423f26f4ab27248c25fc4e4b1e6cd95362c0f90b9b97a`; system_b hash is `0fb6bb063aeb72ee84a60ad5f5a0afd61146df06e6a03fc7d4fa2c0ed85f7a7e`; sparse super hash is `500b37a0e080b94dc50ae6d59c8265982998e4e6e8a3f98301e34472c347ef4b`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL23_SMARTISAX_FRAMEBUFFER_GRANT`; live result is `PASS_READ_ONLY_V0PORTAL23_SMARTISAX_FRAMEBUFFER_GRANT`. Device verification proves slot `_b`, boot complete, root uid=0, SELinux Enforcing, live services.jar hash matches, public services preopt remains absent, Smartisax remains served from `/system/priv-app/SmartisaxShell`, and `android.permission.READ_FRAME_BUFFER: granted=true`. Portal live smoke proves direct LAN access at `http://device.invalid:37601`, pairing/status OK, `/api/screen.png` returns 200 `image/png` frames at 1080 x 2340, and `/api/input` tap/swipe returns `privileged-inputmanager`.
v0.portal3a-webrtc-capability-probe: built from live-proven v0.portal2.3, offline-verified, live-preflighted, flashed to B slot after exact confirmation, booted, and live-verified. It updates Smartisax to v0.5.0/versionCode 10 and keeps the v0.portal2.3 `/system/framework/services.jar` hash `0b0811858d794f22a4e423f26f4ab27248c25fc4e4b1e6cd95362c0f90b9b97a`. It retains the token-gated `/api/status`, `/api/screen.png`, and `/api/input` Portal contract while adding `/api/media/capabilities` for Android MediaCodec H.264/H.265 encoder probing plus browser-side WebRTC/WebCodecs capability probing. APK hash is `6bb9b510be2ed30e909a2b9d306e636f5cea9a7f07b559d9f85d7ea8df890724`; system_b hash is `70b753d1bf7af25d5131782f554860a81297afd6f9dc17ed1629696e101d31e0`; sparse super hash is `5f399322d4e5955edaeb4d1114b2e43384c86f45645e225c8873010fd435b820`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL3A_WEBRTC_CAPABILITY_PROBE`; live result is `PASS_READ_ONLY_V0PORTAL3A_WEBRTC_CAPABILITY_PROBE`; LAN smoke result is `PORTAL_SMOKE_V0PORTAL3A_COMPLETED`. Device verification proves slot `_b`, boot complete, root uid=0, SELinux Enforcing, live services.jar hash matches, public services preopt remains absent, Smartisax remains served from `/system/priv-app/SmartisaxShell`, versionCode=10, and `android.permission.READ_FRAME_BUFFER: granted=true`. Portal smoke at `http://device.invalid:37601` proves pairing/status OK, `/api/status` reports `portalVersion=0.5.0`, `webrtc=capability-probe`, and `webrtcCodec=H264`, `/api/media/capabilities` reports screen 1080 x 2340 rotation 0, four AVC encoders, three HEVC encoders, and two hardware AVC encoders, `/api/screen.png` returns 1080 x 2340 PNG frames, and `/api/input` tap/swipe returns `privileged-inputmanager`. Focused logcat shows `READ_FRAME_BUFFER` granted and QCOM Codec2 encoder interfaces created; no Portal fatal or SurfaceControl screenshot failure marker was observed.
v0.portal3b-h264-http-stream-prototype: built from live-proven v0.portal3a, offline-verified, live-preflighted, flashed to B slot after exact confirmation, booted, read-only verified, and LAN-smoke verified. It updates Smartisax to v0.5.1/versionCode 11, keeps the v0.portal2.3 `/system/framework/services.jar` hash `0b0811858d794f22a4e423f26f4ab27248c25fc4e4b1e6cd95362c0f90b9b97a`, and retains the token-gated `/api/status`, `/api/media/capabilities`, `/api/screen.png`, and `/api/input` Portal contract while adding `/api/video/h264` H.264 Annex-B HTTP output. APK hash is `fd926ebf5f9470d1b265d97d2933b431a56af637577ab9a7c3dea4b339613ac8`; system_b hash is `c5479f2c19b041fe3ccd150cbf3af1c77d2417fbff34abe419a01935199b8e79`; sparse super hash is `6ca5e87676adebcfcf1cee26ad13403617bd40a7db4509bf84459adf88b22e07`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL3B_H264_HTTP_STREAM_PROTOTYPE`; live result is `PASS_READ_ONLY_V0PORTAL3B_H264_HTTP_STREAM_PROTOTYPE`; LAN smoke result is `PORTAL_SMOKE_V0PORTAL3B_COMPLETED`. Device verification proves slot `_b`, boot complete, root uid=0, SELinux Enforcing, live services.jar hash matches, public services preopt remains absent, Smartisax remains served from `/system/priv-app/SmartisaxShell`, versionCode=11, and `android.permission.READ_FRAME_BUFFER: granted=true`. Portal smoke at `http://device.invalid:37601` with code `REDACTED_PAIRING_CODE` proves pairing/status OK, `/api/status` reports `portalVersion=0.5.1`, `webrtc=h264-http-prototype`, `webrtcCodec=H264`, and `videoStream=/api/video/h264`, `/api/media/capabilities` reports screen 1080 x 2340 rotation 0, four AVC encoders, three HEVC encoders, and two hardware AVC encoders, `/api/video/h264?frames=8&fps=4&width=720` returns 125086 bytes with 12 Annex-B start codes and NAL types `7,8,7,8,5,1,1,1,5,1,1,1`, ffprobe parses the stream as H.264 High 720x1568 yuv420p level 3.2, `/api/screen.png` returns 1080 x 2340 PNG frames, and `/api/input` tap/swipe returns `privileged-inputmanager`. Focused logcat shows `OMX.qcom.video.encoder.avc` selected and configured with width 720, height 1568, frame-rate 4, bitrate 1200000; no Portal fatal marker was observed in the focused post-smoke log slice.
v0.portal3c-h264-webcodecs-playback: built from live-proven v0.portal3b, offline-verified, live-preflighted, flashed to B slot after exact confirmation, booted, read-only verified, LAN-smoke verified, and Safari playback verified. It updates Smartisax to v0.5.2/versionCode 12, keeps the v0.portal2.3 `/system/framework/services.jar` hash `0b0811858d794f22a4e423f26f4ab27248c25fc4e4b1e6cd95362c0f90b9b97a`, moves the Portal page into `assets/portal/index.html`, keeps `/api/status`, `/api/media/capabilities`, `/api/screen.png`, `/api/input`, and `/api/video/h264`, and adds `/api/video/mp4` backed by Android `MediaMuxer` for direct-LAN HTTP browser playback through a normal video element. The raw Annex-B H.264 path remains available as WebCodecs diagnostic input, but it is not the default direct-LAN route because browser `VideoDecoder` requires a secure context. APK hash is `9b04db3baf43eae822338bad2e45d17fe81f300cb54e4548e490e587861adb3b`; system_b hash is `d51192fe6df61783239b46ce487b516cc2e22202233cccdec29daf5f2bc36b1b`; sparse super hash is `41f15da085dcbe272c990ccfff046931fd7adc00f31215e413a4d8267255827c`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL3C_H264_WEBCODECS_PLAYBACK`; live result is `PASS_READ_ONLY_V0PORTAL3C_H264_WEBCODECS_PLAYBACK`; LAN smoke result is `PORTAL_SMOKE_V0PORTAL3C_COMPLETED`. Device verification proves slot `_b`, boot complete, root uid=0, SELinux Enforcing, live services.jar hash matches, public services preopt remains absent, Smartisax remains served from `/system/priv-app/SmartisaxShell`, versionCode=12, and `WRITE_SECURE_SETTINGS`, `MANAGE_DEBUGGING`, `ACCESS_WIFI_STATE`, and `READ_FRAME_BUFFER` are granted. Portal smoke at `http://device.invalid:37601` with code `REDACTED_PAIRING_CODE` proves pairing/status OK, `/api/status` reports `portalVersion=0.5.2`, `webrtc=h264-mp4-browser-playback`, `webrtcCodec=H264`, `browserPlayback=mp4-video-element`, `videoStream=/api/video/h264`, and `videoClip=/api/video/mp4`, `/api/media/capabilities` reports screen 1080 x 2340 rotation 0, four AVC encoders, three HEVC encoders, and two hardware AVC encoders, `/api/video/h264?frames=8&fps=4&width=720` returns 124878 bytes with 12 Annex-B start codes and NAL types `7,8,7,8,5,1,1,1,5,1,1,1`, `/api/video/mp4?frames=8&fps=4&width=720` returns 128048 bytes with `ftyp`, `moov`, `mdat`, and `avc1` markers, ffprobe parses the MP4 as H.264 High 720x1568 yuv420p at 4 fps, `/api/screen.png` returns 1080 x 2340 PNG frames, and `/api/input` tap/swipe returns `privileged-inputmanager`. Safari direct-LAN visual playback also paired automatically with `?code=REDACTED_PAIRING_CODE&autoplay=mp4` and reported `MP4 playing 111376 bytes` while showing the R2 screen through a normal video element. Focused logcat shows repeated `OMX.qcom.video.encoder.avc` selection and configuration with width 720, height 1568, frame-rate 6, bitrate 1200000; no Portal fatal/exception/error marker was observed in the focused post-smoke log slice. The first smoke used the old default tap coordinate and incidentally enabled Smartisax Wireless ADB on port 37991; the smoke script default tap coordinate was moved to a lower-risk bottom-right point afterward.
v0.portal4a-webrtc-rtp-probe: built from live-proven v0.portal3c, offline-verified, live-preflighted, flashed to B slot after exact confirmation, booted, read-only verified, LAN-smoke verified twice, and clean-logcat checked. It updates Smartisax to v0.5.3/versionCode 13, keeps the v0.portal2.3 `/system/framework/services.jar` hash unchanged, preserves `/api/status`, `/api/media/capabilities`, `/api/screen.png`, `/api/input`, `/api/video/h264`, and `/api/video/mp4`, and adds token-gated `/api/webrtc/offer` plus `/api/rtp/h264` diagnostic endpoints. `/api/webrtc/offer` parses the posted SDP offer and reports whether it contains video, H.264, ICE ufrag, and DTLS fingerprint while explicitly marking `nativeWebRtcRuntime=false`, `dtlsSrtp=false`, and `ice=not-started`. `/api/rtp/h264` wraps the existing H.264 Annex-B encoder output as a length-prefixed RTP packet dump using payload type 96 and FU-A fragmentation for large NAL units; this is a packetizer/signaling probe, not full WebRTC media transport. APK hash is `8e5bc6e1ecea382e93023f3ca7e2db56d3fc40ae3ef7a3b288be7f6b8942c3aa`; system_b hash is `a9ae296781e159bd353ea77df6582155a1b08743eddcd8f997ccf06382c342da`; sparse super hash is `a1c24a085f604966ddd500a7cb88a26aad81697efc524fbe83d287fbb4243ae3`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL4A_WEBRTC_RTP_PROBE`; live result is `PASS_READ_ONLY_V0PORTAL4A_WEBRTC_RTP_PROBE`; LAN smoke result is `PORTAL_SMOKE_V0PORTAL4A_COMPLETED`. Flashing wrote 9/9 sparse chunks, erased misc, rebooted, and reached `sys.boot_completed=1` on `_b`. Device verification proves Smartisax is served from `/system/priv-app/SmartisaxShell/SmartisaxShell.apk` as versionCode 13 with `WRITE_SECURE_SETTINGS`, `MANAGE_DEBUGGING`, `ACCESS_WIFI_STATE`, and `READ_FRAME_BUFFER` granted. Portal smoke at `http://device.invalid:37601` with code `REDACTED_PAIRING_CODE` proves pairing/status OK, `/api/webrtc/offer` accepts a mock H.264 SDP offer and reports `hasVideo=true`, `hasH264=true`, `hasIceUfrag=true`, and `hasFingerprint=true`; `/api/media/capabilities` reports screen 1080 x 2340 plus four AVC encoders, three HEVC encoders, and two hardware AVC encoders; `/api/video/h264` returns H.264 Annex-B SPS/PPS/IDR/P-slice NALs; `/api/video/mp4` returns an MP4 with `ftyp`, `moov`, `mdat`, and `avc1`; `/api/rtp/h264` returns 45 RTP packets with payload type 96 and marker packets; `/api/screen.png` returns 1080 x 2340 PNG frames; and `/api/input` tap/swipe returns `privileged-inputmanager`. After clearing logcat and rerunning smoke, no matching fatal/AndroidRuntime/SurfaceControl screenshot error marker appears; QCOM H.264 encoder selection/configuration is visible.
v0.portal4b-mp4-control-polish: built offline from live-proven v0.portal4a, verified offline, live-preflighted, flashed to B slot after exact confirmation, booted, read-only verified, LAN-smoke verified twice, static `autoplay=live` route checked, and clean-logcat checked. It updates Smartisax to v0.5.4/versionCode 14, keeps the v0.portal2.3 `/system/framework/services.jar` hash unchanged, preserves `/api/status`, `/api/media/capabilities`, `/api/screen.png`, `/api/input`, `/api/video/h264`, `/api/video/mp4`, `/api/webrtc/offer`, and `/api/rtp/h264`, and changes only the Smartisax APK/Portal behavior. The Portal page adds `Start Live`, accepts `autoplay=live`, keeps MP4 video-element playback as the direct-LAN default, records live loop metrics, and leaves WebCodecs/WebRTC/RTP paths as diagnostics. `/api/status` reports `portalVersion=0.5.4`, `webrtc=signaling-rtp-probe-mp4-live-polish`, and `browserPlayback=mp4-live-loop-fallback`; `/api/media/capabilities` and `/api/webrtc/offer` report variant `v0.portal4b-mp4-control-polish`. APK hash is `81470570b23022d30893cb2b4a9b592158c7b94f9fbd056aae806a74b30d84f9`; system_b hash is `2c06a8295b4fb629464ed28190b4546774e444ed5982b1b9e054be9feb2a0826`; sparse super hash is `2a1b702184d351dc5b74b139f1b2961fb429702d7f857865a07680b3277d9fa6`; build result is `PASS_BUILD_V0PORTAL4B_MP4_CONTROL_POLISH`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL4B_MP4_CONTROL_POLISH`; live result is `PASS_READ_ONLY_V0PORTAL4B_MP4_CONTROL_POLISH`; LAN smoke result is `PORTAL_SMOKE_V0PORTAL4B_COMPLETED`. Device verification proves Smartisax is served from `/system/priv-app/SmartisaxShell/SmartisaxShell.apk` as versionCode 14 with `WRITE_SECURE_SETTINGS`, `MANAGE_DEBUGGING`, `ACCESS_WIFI_STATE`, and `READ_FRAME_BUFFER` granted. Portal smoke at `http://device.invalid:37601` with code `REDACTED_PAIRING_CODE` proves pairing/status OK, `/api/webrtc/offer` accepts a mock H.264 SDP offer, `/api/media/capabilities` reports screen 1080 x 2340 plus four AVC encoders, three HEVC encoders, and two hardware AVC encoders, `/api/video/h264` returns Annex-B SPS/PPS/IDR/P-slice NALs, `/api/video/mp4` returns an MP4 with `ftyp`, `moov`, `mdat`, and `avc1`, `/api/rtp/h264` returns 45 RTP packets with payload type 96 and marker packets, `/api/screen.png` returns 1080 x 2340 PNG frames, and `/api/input` tap/swipe returns `privileged-inputmanager`. After clearing logcat and rerunning smoke, no matching fatal/AndroidRuntime/SurfaceControl screenshot error marker appears. Static `?code=REDACTED_PAIRING_CODE&autoplay=live` route evidence proves the page contains Start Live, live metrics, autoplay handling, and `/api/video/mp4`; browser automation visual playback remains a tooling/manual validation item.
v0.portal4c-session-hardening: built offline from live-proven v0.portal4b, verified offline, live-preflighted, flashed to B slot after exact confirmation, booted, read-only verified, LAN-smoke verified, and clean-logcat checked. It updates Smartisax to v0.5.5/versionCode 15, keeps the v0.portal2.3 `/system/framework/services.jar` hash unchanged, preserves `/api/status`, `/api/media/capabilities`, `/api/screen.png`, `/api/input`, `/api/video/h264`, `/api/video/mp4`, `/api/webrtc/offer`, and `/api/rtp/h264`, and changes only Smartisax APK/Portal behavior. The new Portal boundary hardens the MP4 fallback with pairing-code rotation after successful pairing, bad-pair lockout, session metadata in `/api/status`, browser-side Forget Session/local token clearing, constant-time Bearer-token comparison, and `Content-Security-Policy`/`Referrer-Policy`/same-origin response headers. APK hash is `70f3c205b4d4cd9183384b1aeb638be1b8bde86e29aaba34005c96ba03d6d2b0`; system_b hash is `7234bc2dbf266715e8cff1d507352694a133d820338bac96821d058943e88a5a`; sparse super hash is `66693df65d84e4ef775ff5a2e8b364aa87a4bd6cb203934fa81226bf2146f672`; build result is `PASS_BUILD_V0PORTAL4C_SESSION_HARDENING`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL4C_SESSION_HARDENING`; live read-only result is `PASS_READ_ONLY_V0PORTAL4C_SESSION_HARDENING`; LAN smoke result is `PORTAL_SMOKE_V0PORTAL4C_COMPLETED`; clean-logcat result is `PASS_CLEAN_LOGCAT_V0PORTAL4C`. Offline verification proves Smartisax versionCode 15/versionName 0.5.5, `v0.portal4c-session-hardening`, `signaling-rtp-probe-mp4-live-session-hardening`, `bearer-token-pair-code-rotation`, `rotates-after-success`, `pairing_temporarily_locked`, `constantTimeEquals`, security headers, Forget Session/sessionState UI, retained services.jar policy, FEC/AVB, and sparse system_b slice equality. Live verification proves boot_completed=1, slot `_b`, Smartisax served from `/system/priv-app/SmartisaxShell/SmartisaxShell.apk`, READ_FRAME_BUFFER granted, pairing-code replay rejected after successful pairing, session metadata, WebRTC offer probe, media capabilities, H.264 Annex-B, browser-playable MP4, RTP dump, PNG screen, privileged tap/swipe input, and no matching fatal/AndroidRuntime/SurfaceControl/DevicePortalService markers after a fresh logcat clear.
v0.portal4d-autostart-policy: APK-only/source-ready draft on top of the v0.portal4c code line; no ROM image, live preflight, or flash target exists yet. It updates Smartisax to v0.5.6/versionCode 16, adds `PortalBootReceiver`, declares `RECEIVE_BOOT_COMPLETED`, adds explicit Shell Auto On/Auto Off controls, persists opt-in autostart in Smartisax SharedPreferences, and starts DevicePortalService after `BOOT_COMPLETED` or `MY_PACKAGE_REPLACED` only when that opt-in is enabled. APK build passes with hash `b7deaf25d19f5f787ccd24f24a9d1031ad87108e6c1ab2bdea0b499b4d0033f4`.
v0.portal5a-native-webrtc-runtime: flashed to B slot and live-verified through the Portal fallback layer. It updates Smartisax to v0.6.0/versionCode 17 and adds `io.github.webrtc-sdk:android:125.6422.07` plus a native `PeerConnectionFactory` answer path. APK hash is `2711742cf2d0ee1bf8ee04884a0b0b737db49ba981fd07ad4d25ff65fcdd2cbc`; system_b hash is `df7d2e4aac9b392224e91bfd798d3fb940e4ae1806db0a6ebd9cfca7ec237604`; sparse super hash is `c6b7f1d5605ff7e69a4d785bab91a10baa1af65d48b54d9c11bd9bb43061b814`; build result is `PASS_BUILD_V0PORTAL5A_NATIVE_WEBRTC_RUNTIME`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5A_NATIVE_WEBRTC_RUNTIME`; live read-only result is `PASS_READ_ONLY_V0PORTAL5A_NATIVE_WEBRTC_RUNTIME`; curl smoke result is `PORTAL_SMOKE_V0PORTAL5A_CURL_COMPLETED`. Chrome RTCPeerConnection smoke reached `/api/webrtc/offer` with a real browser offer but failed with `UnsatisfiedLinkError: library "libjingle_peerconnection_so.so" not found`; PackageManager reported `legacyNativeLibraryDir=/system/priv-app/SmartisaxShell/lib` and `primaryCpuAbi=null`.
v0.portal5b-native-webrtc-system-libs: historical native-library-loading repair. It is built from v0.portal5a, flashed to B slot after exact confirmation, booted, read-only verified, and LAN/Chrome-smoke verified. It keeps Smartisax v0.6.0/versionCode 17 but installs `libjingle_peerconnection_so.so` under `/system/priv-app/SmartisaxShell/lib/arm64` and `/system/priv-app/SmartisaxShell/lib/arm`. system_b hash is `5495b80bc8ef8b1d6a14e75d12615944026834743cb35bd3688916c0f2a5d87f`; sparse super hash is `39b7d30bb628671f82a1bd358c44d71e2b675f5cac843ba690141f1ffd567544`; build result is `PASS_BUILD_V0PORTAL5B_NATIVE_WEBRTC_SYSTEM_LIBS`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5B_NATIVE_WEBRTC_SYSTEM_LIBS`; live read-only result is `PASS_READ_ONLY_V0PORTAL5B_NATIVE_WEBRTC_SYSTEM_LIBS`; curl smoke result is `PORTAL_SMOKE_V0PORTAL5B_CURL_COMPLETED`. Chrome RTCPeerConnection smoke proves `connectionState=connected`, `iceConnectionState=connected`, `remoteTrack=true`, `nativeWebRtcRuntime=true`, `dtlsSrtp=true`, `srtp=true`, `localCandidateCount=4`, and a browser-installable answer with candidate/fingerprint/setup. Remaining issue: `framesDecoded=0` because the frame pump cannot `getPixels()` from Config#HARDWARE screenshot bitmaps.
v0.portal5c-webrtc-software-bitmap-frames: historical Canvas conversion failure. It is built from live-proven v0.portal5b, flashed to B slot after exact confirmation, booted, read-only verified, and LAN/Chrome-smoke verified. It updates Smartisax to v0.6.1/versionCode 18, runtime marker `v0.portal5c-webrtc-software-bitmap-frames`, APK hash `62eadb1b5e1d06b43f4df647a428b13898abd733d2d6f88f3ac3f1bea2768781`, system_b hash `e82258355f4544797bbbea401c09e864207c7467bd51c74529af9b9956eb6e80`, and sparse super hash `429816c1ebf2d8e0ea3e152d6b7a7d1d19dcddc9c12049ad990eff07c19652c9`. It keeps the external WebRTC system libs and adds `SmartisaxWebRtcRuntime.readableArgb8888(...)` using `Canvas.drawBitmap(...)` into an ARGB_8888 software bitmap before I420 conversion. Offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5C_WEBRTC_SOFTWARE_BITMAP_FRAMES`; live read-only result is `PASS_READ_ONLY_V0PORTAL5C_WEBRTC_SOFTWARE_BITMAP_FRAMES`; curl smoke result is `PORTAL_SMOKE_V0PORTAL5C_CURL_COMPLETED`. Chrome RTCPeerConnection smoke still proves ICE/DTLS/SRTP connected, but `framesDecoded=0` because Android rejects drawing a HARDWARE bitmap into a software Canvas with `Software rendering doesn't support hardware bitmaps`.
v0.portal5d-webrtc-bitmap-copy-frames: previous native WebRTC sustained-stream line. It is built from live v0.portal5c, offline-verified, live-preflighted, flashed to B slot after exact confirmation, booted, read-only verified, curl-smoke verified, and Chrome WebRTC-smoke verified. It updates Smartisax to v0.6.2/versionCode 19, runtime marker `v0.portal5d-webrtc-bitmap-copy-frames`, APK hash `f369fd67dca1a6e8b8ccf629463d11e780c5d51acfa1b2c655eca5a5d41744fc`, system_b hash `bea2172046907c5d0457d15c8014bf765841d010ca901106ea49b455b34fc5d7`, and sparse super hash `c6e1d7107bce64fa647786aa8838a3e13f5996ac105494ee14a7666be31a71be`. It keeps the external WebRTC system libs and changes `SmartisaxWebRtcRuntime.readableArgb8888(...)` to use `Bitmap.copy(Bitmap.Config.ARGB_8888, false)`, matching the PNG/MP4 conversion path already proven on the device. Offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5D_WEBRTC_BITMAP_COPY_FRAMES`; live read-only result is `PASS_READ_ONLY_V0PORTAL5D_WEBRTC_BITMAP_COPY_FRAMES`; curl smoke result is `PORTAL_SMOKE_V0PORTAL5D_CURL_COMPLETED`. Chrome RTCPeerConnection smoke proves `connectionState=connected`, `iceConnectionState=connected`, `remoteTrack=true`, `nativeWebRtcRuntime=true`, `dtlsSrtp=true`, `srtp=true`, `firstFrame=true`, and no frame-pump error. A 60s sustained Chrome smoke reports 224 decoded frames, 2372 received packets, and zero packet loss. An H.264-preferred Chrome smoke reports `selectedCodec=H264`, 58 decoded frames in 15s, zero packet loss, and logcat confirms `OMX.qcom.video.encoder.avc` was selected.
v0.portal5e-webrtc-h264-session-control: previous live ROM line. It is built from live-proven v0.portal5d, offline-verified, live-preflighted, flashed to B slot after exact confirmation, booted, read-only verified, curl-smoke verified, and Chrome WebRTC-smoke verified. It updates Smartisax to v0.6.3/versionCode 20, runtime marker `v0.portal5e-webrtc-h264-session-control`, APK hash `8204453fb77a355de6796a60b88ce17bf8c67cbd518f667af5500e2020414b25`, system_b hash `624ab39d6a0a15d915853fffe0ed49c78f5e9a80a62b76f26afdd561ba67e7a9`, and sparse super hash `d495f67bd1a342ae9ff063e8ffaa5730f5f041cb0dae45e5e9166ccf1cfe8666`. It makes the Portal page call `preferVideoCodec(transceiver, "H264")` before creating the WebRTC offer, exposes `/api/webrtc/sessions` and `/api/webrtc/close`, publishes those endpoints through status/capabilities, sends the native WebRTC `sessionId` back to `/api/webrtc/close` on stop, adds `selectedCodec` to native WebRTC answers, keeps `Bitmap.copy(...)` frame conversion, keeps external libwebrtc system libraries, and retains services.jar unchanged. Build result is `PASS_BUILD_V0PORTAL5E_WEBRTC_H264_SESSION_CONTROL`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5E_WEBRTC_H264_SESSION_CONTROL`; live result is `PASS_READ_ONLY_V0PORTAL5E_WEBRTC_H264_SESSION_CONTROL`. Curl smoke proves Portal pairing/status/capabilities/PNG/MP4/input plus session cleanup; dedicated Chrome smoke proves H.264 ICE/DTLS/SRTP playback with 61 decoded frames and zero packet loss.
v0.portal5f-webrtc-datachannel-input: previous live ROM line. It is built from live-proven v0.portal5e, offline-verified, live-preflighted, flashed to B slot after exact confirmation, booted, read-only verified, curl-smoke verified, and Chrome WebRTC-smoke verified. It updates Smartisax to v0.6.4/versionCode 21, runtime marker `v0.portal5f-webrtc-datachannel-input`, APK hash `27a6672dc6abbf8789607d4f92ffb37909095dcefd20d82d11b44cf1c7ef3be3`, system_b hash `dbbdb34b39a27420043c0a0b22147bb8709e0d395acdf0359e98b8552f70b9d2`, and sparse super hash `b3b633b97f218a713dd09980b85a8d566914c4ac604121214e1961e2b40a93a0`. It removes the token-gated HTTP `POST /api/input` route, moves Portal tap/swipe delivery into the WebRTC `smartisax-input` RTCDataChannel, publishes `input=webrtc-datachannel-input`, `inputTransport=RTCDataChannel`, `inputChannel=smartisax-input`, and `httpInput=false` through status/capabilities/native WebRTC answers, keeps v0.portal5e default H.264/session cleanup, keeps `Bitmap.copy(...)` frame conversion, keeps external libwebrtc system libraries, and retains services.jar unchanged. Build result is `PASS_BUILD_V0PORTAL5F_WEBRTC_DATACHANNEL_INPUT`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5F_WEBRTC_DATACHANNEL_INPUT`; live result is `PASS_READ_ONLY_V0PORTAL5F_WEBRTC_DATACHANNEL_INPUT`. Curl smoke proves Portal pairing/status/capabilities/PNG/MP4 and `/api/input` removal with HTTP 404. Chrome smoke proves native WebRTC ICE/DTLS/SRTP H.264 playback with decoded frames and `smartisax-input` RTCDataChannel ping/ack.
v0.portal5g-webrtc-touch-quality: previous live ROM line. It is built from live-proven v0.portal5f, offline-verified, live-preflighted, flashed to B slot after exact confirmation, booted, read-only verified, curl-smoke verified, Chrome WebRTC-smoke verified, and post-test session-cleanup verified. It updates Smartisax to v0.6.5/versionCode 22, runtime marker `v0.portal5g-webrtc-touch-quality`, APK hash `24122dceb927dd6bbc7cdba2da60bccadd90e733bdfd44e192a7eeff74023715`, system_b hash `b3cdb42a8d964fd35fa6302bc76e0b041464dacbb291692d06d659bfccb37213`, and sparse super hash `cbe9d5ff93fcf1ab492dbf0a86ee3524daad72ec320f60c30a8588cb1db00cb0`. It keeps v0.portal5f's HTTP `/api/input` removal and `smartisax-input` RTCDataChannel control route, adds a transparent browser `touchOverlay` mapped to display coordinates, includes `displayWidth`/`displayHeight` in DataChannel tap/swipe payloads, publishes display geometry in status and WebRTC answers, and raises the default WebRTC frame pump to 540x1170 at 8 fps. Build result is `PASS_BUILD_V0PORTAL5G_WEBRTC_TOUCH_QUALITY`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5G_WEBRTC_TOUCH_QUALITY`; live result is `PASS_READ_ONLY_V0PORTAL5G_WEBRTC_TOUCH_QUALITY`; curl smoke result is `PASS_PORTAL_SMOKE_V0PORTAL5G_CURL`. Chrome smoke proves native WebRTC ICE/DTLS/SRTP H.264 playback, 125 decoded frames in 15s, 0 packet loss, DataChannel ping/tap/swipe acks, `inputGestureOk=true`, and device answer frame pump 540x1170@8fps. Runtime status during the session reports 375 captured frames with no frame-pump error. Health capture shows Smartisax PSS around 198MB during the active session and around 174MB after closing the session; focused logcat shows the hardware H.264 encoder configured at 540x1170@8fps and bitrate 300000. The WebRTC close endpoint returns activeSessions=0 after cleanup.
v0.portal5h-webrtc-bitrate-quality: previous fully Portal-smoke-proven ROM line. It is built from live-proven v0.portal5g, offline-verified, live-preflighted, flashed to B slot after exact confirmation, booted, read-only verified, curl-smoke verified, Chrome WebRTC-smoke verified, and post-test session-cleanup verified. It updates Smartisax to v0.6.6/versionCode 23, runtime marker `v0.portal5h-webrtc-bitrate-quality`, APK hash `d434f4d7ca4a1c3625d27c8788781018b6e349458f4f7eab81a5869b0c999308`, system_b hash `1180edf2b4bd401819e4dc3a860b3193d849fc79208b9ef33f5cc768cb0ffa22`, and sparse super hash `9d193755098feb70e283b445aa741412ce35017e28b12931be42015d045a17bd`. It keeps v0.portal5g's DataChannel input and 540x1170@8fps frame pump, removes visible MP4/WebCodecs/PNG/RTP transport choices from the Portal UI, defaults pairing/status recovery to native WebRTC, removes browser video controls, and writes explicit H.264 RtpSender min/target bitrate parameters of 600kbps/1.2Mbps. Build result is `PASS_BUILD_V0PORTAL5H_WEBRTC_BITRATE_QUALITY`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5H_WEBRTC_BITRATE_QUALITY`; live result is `PASS_READ_ONLY_V0PORTAL5H_WEBRTC_BITRATE_QUALITY`; curl smoke result is `PASS_PORTAL_SMOKE_V0PORTAL5H_CURL`. Chrome smoke proves native WebRTC ICE/DTLS/SRTP H.264 playback, first frame, 127 decoded frames in 15s, DataChannel ping/tap/swipe acks, device answer `bitrateApplied=true`, targetBitrateBps=1200000, and frame pump 540x1170@8fps. Focused logcat proves the H.264 encoder accepted explicit bitrate configuration but initialized at `bitrate=600000`, the minBitrateBps value. Health capture shows Smartisax PSS around 201MB during the active session and around 189MB after closing the session. The WebRTC close endpoint returns activeSessions=0 after cleanup.
v0.portal5i-webrtc-runtime-tuning: previous live ROM line, flashed to B slot, read-only verified, and Portal-smoke verified. It is built from live-proven v0.portal5h, offline-verified, live-preflighted, flashed after exact confirmation, booted, and read-only verified. It updates Smartisax to v0.6.7/versionCode 24, runtime marker `v0.portal5i-webrtc-runtime-tuning`, APK hash `8b6c4b7a2bf5e3fb49ff2ceba01427d8d0e1277a80c81d421f29cd73d174f751`, system_b hash `f93449427c47e87fb566b30a7c87ee869496b7ec5e01b19b9b1b832b825ade1d`, and sparse super hash `7461215ef7403d005be3fe3c13ec711e9129998d28f11736fd3e1474e304aaf7`. It keeps WebRTC-only UI, default native WebRTC startup, `smartisax-input` RTCDataChannel control, and HTTP `/api/input` removal. It adds token-gated `GET/POST /api/webrtc/config`, publishes `runtime-tuning` status/capabilities metadata, keeps stable defaults of 540px portrait width, 720px landscape width, 8fps, 600kbps min bitrate, and 1.2Mbps target/max bitrate, and exposes Portal controls with limits maxFrameWidth=1080, maxFps=30, and maxBitrateBps=12000000. Build result is `PASS_BUILD_V0PORTAL5I_WEBRTC_RUNTIME_TUNING`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5I_WEBRTC_RUNTIME_TUNING`; live read-only result is `PASS_READ_ONLY_V0PORTAL5I_WEBRTC_RUNTIME_TUNING`. Post-flash checks prove boot_completed=1, slot `_b`, Smartisax Shell focused, Keyguard not showing, READ_FRAME_BUFFER granted, and libwebrtc arm64/arm system libraries intact. Portal runtime tuning smoke with `tools/r2-portal5i-runtime-tuning-smoke.sh` proves `/api/webrtc/config`, H.264 WebRTC connection, first frame, and DataChannel ping/tap/swipe acks across Stable, Sharp, and 1080/30. Stable reports 540x1170@8 with 127 decoded frames, estimated 7.97fps, zero packet loss, and Smartisax PSS around 188MB. Sharp reports 720x1560@15 with 216 decoded frames, estimated 13.74fps, three lost packets, and Smartisax PSS around 212MB. 1080/30 reports 1080x2340@30 with 180 decoded frames, estimated 11.31fps, zero packet loss, and Smartisax PSS around 213MB. Focused logcat contains no fatal crash markers; encoder logcat confirms OMX.qcom.video.encoder.avc accepted the requested 2.5Mbps and 8Mbps profile inputs for Sharp and 1080/30. The device was restored to Stable config and active WebRTC sessions were closed after the smoke.
v0.portal5j-projection-texture-probe: previous live flashed ROM line and focused MediaProjection permission failure boundary. It starts from live-proven v0.portal5i, updates Smartisax to v0.6.8/versionCode 25, runtime marker `v0.portal5j-projection-texture-probe`, APK hash `5f23dd62ff25829a02f4bbefdb994d67c13df3a31e02ee733054140e3f621e4e`, system_b hash `7d75d7cdcaba49a7cda17daf0fa350f34fa6590cff80984732ca3779bac641a2`, and sparse super hash `d51213324cebd9eca4b7dec58a509618949ebc598dcefa9aff6481f2e2921f28`. It adds `SmartisaxProjectionCapture`, a MediaProjection + VirtualDisplay + WebRTC SurfaceTextureHelper capture backend, backend modes `projection-auto`, `projection-texture`, and `bitmap-i420`, token-gated `/api/webrtc/capture/probe`, 60fps runtime tuning limit, capture backend selection in the Portal UI, and `android.permission.MANAGE_MEDIA_PROJECTION` in the Smartisax manifest/privapp XML. It keeps services.jar byte-identical to `0b0811858d794f22a4e423f26f4ab27248c25fc4e4b1e6cd95362c0f90b9b97a` and keeps the old Bitmap/I420 capture path as `projection-auto` fallback. Build result is `PASS_BUILD_V0PORTAL5J_PROJECTION_TEXTURE_PROBE`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5J_PROJECTION_TEXTURE_PROBE`; live preflight passed; it was flashed to B slot after exact confirmation and booted with boot_completed=1, slot `_b`, bootanim stopped, Smartisax Shell focused, Keyguard not showing, and READ_FRAME_BUFFER granted. Live read-only verification failed narrowly because `MANAGE_MEDIA_PROJECTION` is not granted; package dump also showed `CAPTURE_VIDEO_OUTPUT` and `INJECT_EVENTS` absent. This proves privapp XML alone is insufficient for the self-signed Smartisax package and the next route must use a narrow services.jar signature-permission policy before treating the texture capture path as real.
v0.portal5j.1-projection-permission-grant: previous live flashed ROM line, built, offline-verified, live-preflighted, flashed to B slot after exact confirmation, booted, and read-only verified. It keeps the v0.portal5j Smartisax APK unchanged, uses services.jar candidate hash `3c2775dca94a7893901d89e095d2ac1932687e5b92795dc8b4dcb5d72b67f909`, system_b hash `b803a6ac467e855ed3b3abb0cd021d0409d6f50c207ebac79ee8d8522b62f136`, and sparse super hash `3a89aca9fb029cc8cddfeba78d163ad533a6578ae13b8c229e54f11daafa39bc`. It changes only services.jar policy relative to v0.portal5j: `SmartisaxPackagePolicy.shouldGrantSignaturePermission(...)` grants `READ_FRAME_BUFFER`, `CAPTURE_VIDEO_OUTPUT`, and `MANAGE_MEDIA_PROJECTION` only to `com.smartisax.browser`, and does not grant `INJECT_EVENTS`. Build result is `PASS_BUILD_V0PORTAL5J1_PROJECTION_PERMISSION_GRANT`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5J1_PROJECTION_PERMISSION_GRANT`; offline proof includes `smartisax_projection_permission_policy=ok`, `smartisax_privapp_xml=ok`, and `smartisax_system_webrtc_libs=ok`. Live preflight passed, flash wrote all 9 sparse chunks, erased misc, and rebooted. Post-boot state is `sys.boot_completed=1`, slot `_b`, bootanim stopped, verified boot orange, and root available under enforcing SELinux. Live read-only result is `PASS_READ_ONLY_V0PORTAL5J1_PROJECTION_PERMISSION_GRANT`: Smartisax is served from `/system/priv-app/SmartisaxShell/SmartisaxShell.apk`, versionCode 25/versionName 0.6.8, `WRITE_SECURE_SETTINGS`, `MANAGE_DEBUGGING`, `READ_FRAME_BUFFER`, `CAPTURE_VIDEO_OUTPUT`, and `MANAGE_MEDIA_PROJECTION` are granted=true, and libwebrtc arm64/arm hashes match. `INJECT_EVENTS` may appear in requested permissions from the APK manifest, but this policy does not grant it.
v0.portal5j.1 projection capture probe: live-run on the current B-slot ROM and failed before token creation. Portal started from Smartisax Shell at `http://device.invalid:37601` with startReason `shell_enable`; pairing evidence was redacted after use. `/api/webrtc/capture/probe` reports classes present and runtime config `maxFps=60`, but `hasProjectionPermission=false`, `binderCreateProjection=failed`, `createProjection=failed`, and the concrete error is `java.lang.NoSuchMethodException: android.media.projection.IMediaProjectionManager$Stub.asInterface [interface android.os.IBinder]`. This means the permission repair is live-proven, but Smartisax's token-creation code still uses a hidden-API reflection path blocked on Android 11. Evidence is in `hard-rom/inspect/v0.portal5j.1-projection-permission-grant/portal-projection-live/`. The next candidate should be v0.portal5j.2, replacing hidden Stub reflection with raw Binder transact calls for `hasProjectionPermission` transaction 1 and `createProjection` transaction 2 before rerunning the 1080/30 and 1080/60 `projection-texture` WebRTC tests.
v0.portal5j.2-projection-binder-transact: previous live flashed ROM line, built offline, offline-verified, live-preflighted, flashed to B slot after exact confirmation, booted, read-only verified, Portal capture-probe verified, and 1080/30 plus 1080/60 `projection-texture` WebRTC-smoke tested. It updates Smartisax to v0.6.9/versionCode 26, runtime marker `v0.portal5j.2-projection-binder-transact`, APK hash `b1b9f3db5b26e64de5fb469c490b86b9cc2b1fcee35f0353a4376aac2c50998c`, keeps the v0.portal5j.1 services.jar hash `3c2775dca94a7893901d89e095d2ac1932687e5b92795dc8b4dcb5d72b67f909`, system_b hash `5bb2b36d15b6befdfbb0c990b816adbfe488b9e5eafa38463437058635fd6c3b`, and sparse super hash `789bb849e7bc849271958b3b6dd6e01a7c707d06373f6d4d72e88564acd83b66`. It changes only the Smartisax APK relative to v0.portal5j.1: `SmartisaxProjectionCapture` now uses raw Binder transact calls to `media_projection` with descriptor `android.media.projection.IMediaProjectionManager`, transaction 1 for `hasProjectionPermission`, transaction 2 for `createProjection`, and passes the returned `IBinder` through `MediaProjectionManager.getMediaProjection(...)`. Build result is `PASS_BUILD_V0PORTAL5J2_PROJECTION_BINDER_TRANSACT`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5J2_PROJECTION_BINDER_TRANSACT`; flash wrote all 9 sparse chunks, erased misc, and rebooted. Live read-only result is `PASS_READ_ONLY_V0PORTAL5J2_PROJECTION_BINDER_TRANSACT`: boot_completed=1, slot `_b`, bootanim stopped, verified boot orange, root available, Smartisax served from `/system/priv-app/SmartisaxShell/SmartisaxShell.apk`, versionCode 26/versionName 0.6.9, `READ_FRAME_BUFFER`, `CAPTURE_VIDEO_OUTPUT`, and `MANAGE_MEDIA_PROJECTION` granted=true, libwebrtc arm64/arm hashes match, Smartisax Shell is focused, and `isKeyguardShowing=false`. Live Portal proof is in `hard-rom/inspect/v0.portal5j.2-projection-binder-transact/portal-projection-live-rawbinder/`: root-started non-exported DevicePortalService, paired with redacted token, `/api/webrtc/capture/probe` returned HTTP 200 with `ok=true`, `hasProjectionPermission=true`, `binderCreateProjection=available`, `tokenRoute=raw-binder-transact-media-projection`, and `createProjection=ok`. Formal projection-texture smoke evidence is in `hard-rom/inspect/v0.portal5j.2-projection-binder-transact/portal-projection-texture-smoke-live/`: both 1080/30 and 1080/60 connect, select H.264, display 1080x2340, report zero packet-loss delta, and pass `smartisax-input` DataChannel tap/swipe acks, but both stall after the initial frame burst. 1080/30 decodes 27 frames in the 20s observation window, estimated about 1.1fps, while the device session reports 80 captured frames; 1080/60 decodes 18 frames, estimated about 0.89fps, while the device session reports 27 captured frames. Logcat shows the VirtualDisplay and hardware AVC encoder initialize in surface mode, with metadata-mode fallback warnings. This failure led to the v0.portal5k frame-pump continuity candidate; do not treat 1080p30/60 as achieved until a later route passes live smoke.
v0.portal5k-frame-pump-continuity: previous live flashed ROM line, built offline, offline-verified, live-preflighted, flashed to B slot after exact confirmation, booted, read-only verified, and 1080/30 `projection-texture` smoke tested. It starts from v0.portal5j.2, changes only Smartisax APK to v0.6.10/versionCode 27, keeps the services.jar hash `3c2775dca94a7893901d89e095d2ac1932687e5b92795dc8b4dcb5d72b67f909`, keeps raw Binder MediaProjection token creation, and repairs projection-texture continuity by scheduling `SurfaceTextureHelper.forceFrame()` on the helper handler at the requested WebRTC fps. The APK hash is `4181d040b473a83c12a2be25d07a706e29c5b0e0749487dfd1c9ef13c4c7f619`, system_b hash is `57302f32c4ccd0f9c1ee9a18791761261d775ef2ac542928871c35236b511958`, and sparse super hash is `cc9f9921c510ce471d46a24ac786684b03b7e5bb5cf2d801865bd4d3f8dfe14a`. Build result is `PASS_BUILD_V0PORTAL5K_FRAME_PUMP_CONTINUITY`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5K_FRAME_PUMP_CONTINUITY`; live read-only result is `PASS_READ_ONLY_V0PORTAL5K_FRAME_PUMP_CONTINUITY`. The 1080/30 smoke still does not pass the sustained target: Chrome connects, selects H.264, reports 1080x2340, and passes DataChannel tap/swipe, but browser decode stalls at 26 frames, estimated about 0.83fps, while the device-side frame pump continues to `capturedFrames=638`, `sourceFrames=718`, and `continuityFrames=633` over the observation window. This proves the continuity cadence runs on device, but browser/encoder delivery still needs timestamp repair before treating 1080/30 as stable. 1080/60 was intentionally not run after the 1080/30 target failed.
v0.portal5k.1-frame-timestamp-retain: previous live flashed ROM line and current projection-texture performance baseline, built offline, offline-verified, live-preflighted, flashed to B slot after exact confirmation, booted, read-only verified, and smoke-proven at 1080/30 plus 1080/60 `projection-texture`. It starts from v0.portal5k, changes only Smartisax APK to v0.6.11/versionCode 28, keeps the services.jar hash `3c2775dca94a7893901d89e095d2ac1932687e5b92795dc8b4dcb5d72b67f909`, keeps raw Binder MediaProjection token creation, preserves the v0.portal5k `SurfaceTextureHelper.forceFrame()` cadence, and wraps each retained texture frame with a fresh `System.nanoTime()` timestamp before passing it to WebRTC. The APK hash is `d99026b525f57daa9b7a85ebdca8752e9d2312d11ca485055cec2ec258d0fc35`, system_b hash is `e1d3dddd36dceea72d2cacc0df2d58ed91669f8680f6738f7b8e4b957c481174`, and sparse super hash is `e60e756bc805190ea7e43244fac6c5701be2b4bf0891f3e90d20ac20b524d451`. Build result is `PASS_BUILD_V0PORTAL5K1_FRAME_TIMESTAMP_RETAIN`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5K1_FRAME_TIMESTAMP_RETAIN`; live read-only result is `PASS_READ_ONLY_V0PORTAL5K1_FRAME_TIMESTAMP_RETAIN`. 1080/30 `projection-texture` passes with H.264, 1080x2340 browser video, 606 decoded frames, estimated 29.7fps, packet-loss delta 0, and DataChannel tap/swipe PASS; the device session reports `capturedFrames=627`, `sourceFrames=709`, `continuityFrames=620`, and `timestampRewriteFrames=627`. 1080/60 `projection-texture` passes with H.264, 1080x2340 browser video, 1249 decoded frames, estimated 60.15fps, packet-loss delta 0, and DataChannel tap/swipe PASS; the device session reports `capturedFrames=1322`, `sourceFrames=1380`, `continuityFrames=1316`, and `timestampRewriteFrames=1322`.
The first no-flash 1080/60 latency/input metrics pass also passed on this line: decoded fps 59.99, packet-loss delta 0, source frames 4091, continuity frames 4027, captured frames 4033, DataChannel ping ack p50 15.25ms/p95 71.09ms, tap ack 80.8ms, swipe ack 21.1ms, connected at 853ms, and first frame at 1088ms. It also exposed the next performance target: RVFC callback fps was 39.67, frame interval p95 was 49.72ms, max interval was 6866.4ms, and 135 presentation gaps exceeded 34ms. The next Portal performance experiment should add true touch-to-photon marker evidence and move-stream reverse-control input while investigating Chrome presentation gaps versus the now-stable decoded-frame continuity.
v0.portal5l-touch-photon-move-stream: previous live flashed and smoke-proven Portal line, built offline, offline-verified, live-preflighted, flashed to B slot after exact confirmation, booted, read-only verified, and 1080/60 touch-to-photon/move-stream smoke verified. It starts from v0.portal5k.1, changes only Smartisax APK to v0.6.12/versionCode 29, keeps the services.jar hash `3c2775dca94a7893901d89e095d2ac1932687e5b92795dc8b4dcb5d72b67f909`, keeps raw Binder MediaProjection token creation, keeps the v0.portal5k.1 retained/fresh timestamp projection-texture frame path, adds `SmartisaxTouchMarker` as a visible device-side overlay marker, publishes `touchPhotonMarker` and `inputMoveStream` status metadata, includes marker region/color/display metadata in input acks, and upgrades WebRTC DataChannel control from legacy tap/swipe gestures to `touchStart`/`touchMove`/`touchEnd` down/move/up stream injection. The Portal asset sends pointer moves at a throttled high-rate stream, uses coalesced pointer events when available, and drops move frames when `webRtcInputChannel.bufferedAmount` is above the backpressure threshold. The Chrome smoke helper now supports `--touch-photon-test`, `--move-stream-test`, marker-pixel sampling through `requestVideoFrameCallback`, move-stream ack counts, and a touch-to-photon summary table. APK hash is `c7f4487f4bfa2a1b06cc0be4ffeeb81b418b1b9a248200a20849c503b8f1301a`, system_b hash is `0f8398b5fa42409e104979b8ee37baefe2ba6316ad98283bc6ed763f1b849877`, and sparse super hash is `680a8c78299706996a4a96ada98e4c24606d76df94e4683fadeb9ec8780886c9`. Build result is `PASS_BUILD_V0PORTAL5L_TOUCH_PHOTON_MOVE_STREAM`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5L_TOUCH_PHOTON_MOVE_STREAM`; live read-only result is `PASS_READ_ONLY_V0PORTAL5L_TOUCH_PHOTON_MOVE_STREAM`; smoke result is PASS. Flash evidence: fastboot current-slot `b`, unlocked `yes`, is-userspace `no`, sparse super 1/9 through 9/9 OK, `erase misc` OK, reboot OK, post-boot `sys.boot_completed=1`, slot `_b`, bootanim `stopped`, verified boot `orange`, root available with SELinux Enforcing. Device APK hash matches the candidate APK hash. 1080/60 smoke evidence: H.264, browser video 1080x2340, decoded frames 3922, estimated fps 60.05, estimated bitrate 1888370bps, packet-loss delta 0, session source frames 4188, continuity frames 4075, captured frames 4085, dropped frames 103, timestampRewriteFrames 4085, DataChannel ack count 74, ping ack p50 14.1ms/p95 229.75ms, tap ack 15.1ms, swipe ack 10.6ms, move-stream PASS with 30/30 touchMove acks plus down/up PASS, touch-to-photon PASS with 2/2 marker detections and latency p50 202.85ms/p95 286.59ms/max 295.9ms. Browser RVFC callback fps is 47.26 with frame interval p50 16.7ms, p95 34.29ms, max 250.3ms, and 172 gaps over 34ms, so v0.portal5m is measured against this latency/jitter and presentation-gap baseline.
v0.portal5m-latency-follow-rate: previous live flashed/read-only/smoke-proven Portal line. It starts from live-proven v0.portal5l, changes Smartisax APK to v0.6.13/versionCode 30, keeps services.jar unchanged at `3c2775dca94a7893901d89e095d2ac1932687e5b92795dc8b4dcb5d72b67f909`, and targets the v0.portal5l measured issues: touch-to-photon p50/p95 measurement skew from waiting on marker ack, DataChannel ack jitter/HOL pressure from one-message-per-move plus bulky marker status acks, and Chrome presentation gaps amplified by smoke-page DOM logging. The repair adds predictive marker status in the Chrome smoke path through a token-gated `/status` proxy, compact move acks that omit marker JSON unless flashing/requested, first-class `touchMoveBatch` with `pointCount` and `injectedEvents`, frame-aligned Portal move batching with an 8-point queue cap, move-event rather than move-ack summary accounting, and throttled smoke log rendering. APK hash is `04b46c757e0cd0a0a5a2c58b1525ded25fc34a7dd13ff4d159123911f6bfad72`, system_b hash is `b37ff12f06e5cc304810b7a718fc4b9b8dc501d11326a23bd7475ff463d1f7f2`, and sparse super hash is `8ea6074817bd376ae0d2d17aeaf1ddd9432c3fb294d63f914d6bc02b06b564e8`. Build result is `PASS_BUILD_V0PORTAL5M_LATENCY_FOLLOW_RATE`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5M_LATENCY_FOLLOW_RATE`; live read-only result is `PASS_READ_ONLY_V0PORTAL5M_LATENCY_FOLLOW_RATE`; latency/follow-rate smoke result is PASS. Flash evidence: final preflight passed, fastboot current-slot `b`, unlocked `yes`, is-userspace `no`, sparse super 1/9 through 9/9 OK in 232.378s, `erase misc` OK, reboot OK, post-boot `sys.boot_completed=1`, slot `_b`, bootanim `stopped`, verified boot `orange`, root available with SELinux Enforcing. Device package path is `/system/priv-app/SmartisaxShell/SmartisaxShell.apk`, versionCode/versionName is `30`/`0.6.13`, READ_FRAME_BUFFER/CAPTURE_VIDEO_OUTPUT/MANAGE_MEDIA_PROJECTION are granted=true, libwebrtc arm64/arm hashes match, device APK hash matches the candidate APK hash, current focus is `com.smartisax.browser/.ShellActivity`, and `isKeyguardShowing=false`. Smoke evidence: 1080/30 projection-texture PASS with H.264 1080x2340, decoded frames 1955, estimated fps 29.81, estimated bitrate 867426bps, packet-loss delta 0, source frames 2105, continuity frames 1960, captured frames 1974, dropped frames 131, timestampRewriteFrames 1974, ping ack p50 15.15ms/p95 97.67ms, input ack p50 15.15ms/p95 97.51ms, RVFC 28.11fps, frame interval p50 33.5ms/p95 66.6ms/max 150.1ms, 904 gaps over 34ms, move-stream PASS with batch size 5, injected move events 30/30, 26 move ack packets, down/up PASS, and touch-to-photon PASS with 2/2 detections and p50 192.4ms/p95 193.03ms/max 193.1ms. 1080/60 projection-texture PASS with H.264 1080x2340, decoded frames 3919, estimated fps 59.94, estimated bitrate 1619159bps, packet-loss delta 0, source frames 4212, continuity frames 4076, captured frames 4085, dropped frames 127, timestampRewriteFrames 4085, ping ack p50 15.25ms/p95 97.04ms, input ack p50 15.4ms/p95 99.5ms, RVFC 52.28fps, frame interval p50 16.7ms/p95 33.5ms/max 183.4ms, 80 gaps over 34ms, 24 over 50ms, move-stream PASS with batch size 5, injected move events 30/30, 25 move ack packets, down/up PASS, and touch-to-photon PASS with 2/2 detections and p50 154.45ms/p95 158.1ms/max 158.5ms. Compared with the v0.portal5l 1080/60 marker/move-stream baseline, v0.portal5m retains about-60fps decode and packet-loss delta 0 while improving touch-to-photon p95 from 286.59ms to 158.1ms, ping ack p95 from 229.75ms to 97.04ms, RVFC from 47.26fps to 52.28fps, gaps over 34ms from 172 to 80, and gaps over 50ms from 122 to 24.
v0.portal5n-latency-budget-queue-collapse: previous live flashed/read-only and smoke-tested Portal latency-budget line. It was built offline from the live-proven v0.portal5m line, changes only Smartisax APK to v0.6.14/versionCode 31, keeps services.jar unchanged at `3c2775dca94a7893901d89e095d2ac1932687e5b92795dc8b4dcb5d72b67f909`, keeps the measured H264-first codec cascade, and targets the remaining interactive latency budget by changing projection-texture continuity to latest-frame-only queue collapse, limiting pending continuity frames to one, exposing `continuityFrameSkips`/`maxPendingContinuityFrames`, splitting high-frequency move input onto low-retransmit `smartisax-input-move`, compacting move backpressure to the newest point, reducing the Portal move batch cap from 8 to 4, and reporting move channel state in Chrome smoke results. APK hash is `fb35e386649a51ff83eda8914fd02a9ffee3ca42c924d54b237b579c5abd6d7f`, system_b hash is `502e18835efe3d7a085f5cd9ac3b063f02bf129128a6c3f0ae05c982f9f2fc70`, and sparse super hash is `639e7cfcb7ca8c4f7a4b55fba18335714c291a9fa828951adf1e9363c7b11339`. Build result is `PASS_BUILD_V0PORTAL5N_LATENCY_BUDGET_QUEUE_COLLAPSE`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5N_LATENCY_BUDGET_QUEUE_COLLAPSE`; live read-only result is `PASS_READ_ONLY_V0PORTAL5N_LATENCY_BUDGET_QUEUE_COLLAPSE`. Flash evidence: final preflight passed, fastboot current-slot `b`, unlocked `yes`, is-userspace `no`, sparse super 1/9 through 9/9 OK in 233.026s, `erase misc` OK, reboot OK, post-boot `sys.boot_completed=1`, slot `_b`, bootanim `stopped`, verified boot `orange`, root available with SELinux Enforcing. Device package path is `/system/priv-app/SmartisaxShell/SmartisaxShell.apk`, versionCode/versionName is `31`/`0.6.14`, READ_FRAME_BUFFER/CAPTURE_VIDEO_OUTPUT/MANAGE_MEDIA_PROJECTION are granted=true, libwebrtc arm64/arm hashes match, device APK hash matches the candidate APK hash, current focus is `com.smartisax.browser/.ShellActivity`, and `isKeyguardShowing=false`. Strict smoke result is PASS with move channel open, but not a final latency win: 1080/30 H264 decodes 1989 frames at 29.85fps with packet-loss delta 0, RVFC 23.99fps, 273 gaps over 34ms, ping ack p50/p95 18.05/144.41ms, and T2P p50/p95 221.7/221.7ms from 1/2 detections; 1080/60 decodes 3875 frames at 59.33fps with packet-loss delta 2, RVFC 45.23fps, 46 gaps over 34ms, 34 gaps over 50ms, ping ack p50/p95 16.05/91.73ms, and T2P p50/p95 205.85/208.6ms. Compared with v0.portal5m, 1080/60 gap count improves but T2P and RVFC regress.
v0.portal5o-input-frame-boost: previous live flashed/read-only Portal latency candidate; strict smoke was diagnostic rather than accepted. It starts from v0.portal5n, changes Smartisax APK to v0.6.15/versionCode 32, keeps services.jar unchanged at `3c2775dca94a7893901d89e095d2ac1932687e5b92795dc8b4dcb5d72b67f909`, keeps latest-frame-only queue collapse plus the dual move DataChannel, and adds input-frame-boost: after touch marker draw or non-marker high-frequency input, it requests an urgent projection `forceFrame()` near the next safe frame boundary and exposes `inputFrameBoostRequests`, `inputFrameBoostSkips`, and `inputFrameBoostFrames`. APK hash is `05c30d70bd4ed0401d4cc7885f63086b8a511e30ee73f6deb2f49fb36860df38`, system_b hash is `b0df788c0d548cb853c5ab22512e34499728b05876ac1f2ff3805d634d0af69d`, and sparse super hash is `1886be1676562e91e5860b14faeaf00d3cd4534b86b001596ff6a9638f60eec4`. Build result is `PASS_BUILD_V0PORTAL5O_INPUT_FRAME_BOOST`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5O_INPUT_FRAME_BOOST` with `smartisax_input_frame_boost=ok`; live read-only result is `PASS_READ_ONLY_V0PORTAL5O_INPUT_FRAME_BOOST`. Flash evidence: final preflight passed, fastboot current-slot `b`, unlocked `yes`, is-userspace `no`, sparse super 1/9 through 9/9 OK in 232.163s, `erase misc` OK, reboot OK, post-boot `sys.boot_completed=1`, slot `_b`, bootanim `stopped`, verified boot `orange`, root available with SELinux Enforcing. Device package path is `/system/priv-app/SmartisaxShell/SmartisaxShell.apk`, versionCode/versionName is `32`/`0.6.15`, READ_FRAME_BUFFER/CAPTURE_VIDEO_OUTPUT/MANAGE_MEDIA_PROJECTION are granted=true, libwebrtc arm64/arm hashes match, device APK hash matches the candidate APK hash, current focus is `com.smartisax.browser/.ShellActivity`, and `isKeyguardShowing=false`. Full strict smoke failed due profile-sequence instability: 1080/30 had no touch-to-photon detections and no move events, while 1080/60 then missed RVFC/loss gates. Clean single-profile 1080/60 rerun passed with H264, decoded fps 60.2, RVFC 54.2fps, packet-loss delta 0, gaps over 34ms 56, move-stream 30/30, input boost frames 14, and touch-to-photon p50/p95 133.25/138.51ms. Clean single-profile 1080/30 rerun kept H264 decoded fps 29.84, RVFC 27.76fps, packet-loss delta 0, move-stream 30/30, and input boost proof, but failed with 911 gaps over 34ms and touch-to-photon p50/p95 181.85/205.66ms.
v0.portal5p-dual-phase-input-boost: previous live flashed/read-only Portal latency candidate; no dedicated smoke was run before it was superseded by v0.portal5s. It starts from v0.portal5o, changes only Smartisax APK to v0.6.16/versionCode 33, keeps services.jar unchanged at `3c2775dca94a7893901d89e095d2ac1932687e5b92795dc8b4dcb5d72b67f909`, keeps latest-frame-only queue collapse plus dual move DataChannel, and changes input-frame boost to a dual-phase path: request `touch-marker-injected` boost immediately after marker-backed input injection, retain `touch-marker-drawn` boost after the overlay draw, and coalesce pending forceFrame work into the next continuity frame. APK hash is `d2c23440cdef4181422643520bfe5009f30b33df4903d6c65186a35f8961ac8a`, system_b hash is `354246abbac4ee418b78580ef75682cc9bc089be067c57066a397e602821e58a`, and sparse super hash is `4c7d83fbb34a5f9aa76edd65cc5088f9decb190d341f1b14f302f46f86d1c1ef`. Build result is `PASS_BUILD_V0PORTAL5P_DUAL_PHASE_INPUT_BOOST`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5P_DUAL_PHASE_INPUT_BOOST` with `smartisax_dual_phase_input_boost=ok`, `smartisax_input_frame_boost=ok`, and `smartisax_latest_frame_queue=ok`; live preflight result was PASS before flashing. Flash evidence: after the exact confirmation `确认刷入 v0.portal5p-dual-phase-input-boost B 槽`, fastboot current-slot was `b`, unlocked `yes`, is-userspace `no`, sparse super chunks 1/9 through 9/9 were written successfully in 232.609s, `erase misc` returned OK, and reboot returned OK. Post-boot read-only verification proves `sys.boot_completed=1`, slot `_b`, bootanim `stopped`, verified boot `orange`, root uid=0, SELinux Enforcing, package path `/system/priv-app/SmartisaxShell/SmartisaxShell.apk`, versionCode/versionName `33`/`0.6.16`, WRITE_SECURE_SETTINGS/MANAGE_DEBUGGING/READ_FRAME_BUFFER/CAPTURE_VIDEO_OUTPUT/MANAGE_MEDIA_PROJECTION all granted=true, libwebrtc arm64/arm hashes match, device APK hash matches the candidate, current focus is `com.smartisax.browser/com.smartisax.browser.ShellActivity`, and `isKeyguardShowing=false`. Live result is `PASS_READ_ONLY_V0PORTAL5P_DUAL_PHASE_INPUT_BOOST`.
v0.portal5r-refresh-rate-60-90hz: unflashed Portal comparison candidate, built offline, offline-verified, and live-preflighted, but not flashed, read-only verified, or smoked. It starts from v0.portal5p and changes Smartisax to v0.6.18/versionCode 35. The target profile set changes from 1080/30 plus 1080/60 to hardware-aligned 1080/60 plus 1080/90, runtime maxFps becomes 90, max bitrate becomes 18000000, default target becomes 1080p90, and status/config expose `refreshRateProfiles=1080p60+1080p90`. It keeps dual-phase input boost and adds boost-token-retain semantics: capture-throttled early frames no longer consume pending input boost tokens until a frame is actually captured. APK hash is `29fbc902ada4f8b309c6c5f93fa8f9eaf0780fa7e9ddb6ddd2fe0a8514ed2a02`, system_b hash is `28f2a293b578e2c61c1c1aa5d4c566590f6d8d07c6c5f985e1e00965831dba86`, and sparse super hash is `157c4ebb19b5331b13492a464a0d15a0074f22af3b9ac8ff0894b48afeb6bfd7`. Build result is `PASS_BUILD_V0PORTAL5R_REFRESH_RATE_60_90HZ`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5R_REFRESH_RATE_60_90HZ` with `smartisax_boost_token_retain=ok`, `smartisax_dual_phase_input_boost=ok`, and `smartisax_apk_semantics=ok`; live preflight result is PASS and recorded current read-only state `sys.boot_completed=1`, slot `_b`, bootanim `stopped`, verified boot `orange`, root uid=0, and SELinux Enforcing. It remains a retained 60/90Hz comparison image; v0.portal5s has already been flashed and supersedes it for live evidence.
v0.portal5s-event-time-input-priority: previous live flashed/read-only Portal latency experiment; strict smoke is diagnostic FAIL, not accepted as the latency win. It starts directly from live/read-only v0.portal5p and includes the v0.portal5r 1080/60 plus 1080/90 target, runtime maxFps 90, max bitrate 18000000, default 1080p90, and boost-token-retain behavior while changing Smartisax to v0.6.19/versionCode 36. Its new latency repair preserves browser pointer/coalesced event timing through move-stream payloads and maps those deltas onto device MotionEvent uptime from the touchStart; it also lets input-triggered projection forceFrame captures use a half-frame interval while ordinary continuity remains paced to 60/90Hz. APK hash is `32727a16d70c15cbd7f4c20e0e953bf59555a57b91e96a22df03b7386992d6f0`, system_b hash is `2ae129226d18c10e7e7331bc01842305b7ab32d794b20aad7d92f00ba6d23191`, and sparse super hash is `b947a9456c11284810b1f976691c689d2158798c5c3ed504865bfaecb851a5f2`. Build result is `PASS_BUILD_V0PORTAL5S_EVENT_TIME_INPUT_PRIORITY`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5S_EVENT_TIME_INPUT_PRIORITY` with `smartisax_event_time_input=ok`, `smartisax_input_priority_frame=ok`, `smartisax_boost_token_retain=ok`, `smartisax_dual_phase_input_boost=ok`, and `smartisax_apk_semantics=ok`; live preflight result was PASS before flashing. Flash evidence: after exact confirmation `确认刷入 v0.portal5s-event-time-input-priority B 槽`, fastboot current-slot was `b`, unlocked `yes`, is-userspace `no`, sparse super chunks 1/9 through 9/9 were written successfully in 232.184s, `erase misc` returned OK, and reboot returned OK. Post-boot read-only verification proves `sys.boot_completed=1`, slot `_b`, bootanim `stopped`, verified boot `orange`, root uid=0, SELinux Enforcing, package path `/system/priv-app/SmartisaxShell/SmartisaxShell.apk`, versionCode/versionName `36`/`0.6.19`, WRITE_SECURE_SETTINGS/MANAGE_DEBUGGING/READ_FRAME_BUFFER/CAPTURE_VIDEO_OUTPUT/MANAGE_MEDIA_PROJECTION all granted=true, libwebrtc arm64/arm hashes match, device APK hash matches the candidate, current focus is `com.smartisax.browser/com.smartisax.browser.ShellActivity`, and `isKeyguardShowing=false`. Live result is `PASS_READ_ONLY_V0PORTAL5S_EVENT_TIME_INPUT_PRIORITY`. Strict smoke evidence: the full 1080/60 plus 1080/90 run connected both profiles with H264, packet-loss delta 0, move-stream PASS, and input-frame-boost PASS, but failed gates. 1080/60 decoded 3944 frames at 60.01fps with RVFC 44.46fps, 117 gaps over 34ms, and T2P p50/p95 160.1/165.86ms; 1080/90 decoded 5568 frames at 85.14fps with RVFC 31.62fps, 33 gaps over 34ms, and T2P p50/p95 213.6/298.92ms. A clean single 1080/60 rerun decoded 3947 frames at 60.13fps with packet-loss delta 0 and 34 gaps over 34ms, but still failed RVFC 47.98fps and T2P p50/p95 266.85/370.85ms.
v0.portal5t-marker-burst-presentation: prepared next Portal latency candidate; built, offline-verified, and live-preflighted from the current live/read-only v0.portal5s image, but not flashed or smoked yet. It updates Smartisax to v0.6.20/versionCode 37, keeps the 1080/60 plus 1080/90 target, event-time move-stream input, boost-token-retain, and input-priority half-frame capture, then replaces the marker-drawn single boost with a short marker-visible burst of up to four input-priority projection frames. APK hash is `4d55ff08af4e656b8a1218645b1e7e44746c550f126084d4b3ec165685606c31`, system_b hash is `2ab359e6b6c16e0f0e8335c045df6a422c879c5da6b5294c334f815bbf76a1d6`, and sparse super hash is `7417c6abcabca10dacf77d50e6dbdb84bf54414b074e23f7737c3ec929843bdd`. Build result is `PASS_BUILD_V0PORTAL5T_MARKER_BURST_PRESENTATION`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5T_MARKER_BURST_PRESENTATION` with `smartisax_marker_burst_boost=ok`, `smartisax_input_priority_frame=ok`, `smartisax_event_time_input=ok`, `smartisax_boost_token_retain=ok`, and `smartisax_apk_semantics=ok`; live preflight result is PASS and recorded current device state as `sys.boot_completed=1`, slot `_b`, bootanim `stopped`, verified boot `orange`, root uid=0, SELinux Enforcing. Required exact flash confirmation: `确认刷入 v0.portal5t-marker-burst-presentation B 槽`.
v0.portal5u-burst-reschedule-presentation: previous live flashed/read-only Portal latency candidate; built, offline-verified, live-preflighted from the current live/read-only v0.portal5s image, flashed to B slot after exact confirmation, booted, read-only verified, and strict-smoked. It updates Smartisax to v0.6.21/versionCode 38, keeps the v0.portal5t marker-visible burst, and changes the burst scheduler so pending burst budget is only decremented after an input-priority frame request is accepted by the projection frame pump; coalesced pending/scheduled boost work is retried and exposed through `inputFrameBoostBurstRetries`, `inputFrameBoostBurstPendingFrames`, `inputFrameBoostBurstActiveFrames`, and `lastInputFrameBoostBurstRetryElapsedMs`. APK hash is `31f75eb17d5800cf325e21d0d5e543d58b6234e5cbfc25422c0391a58bd3b6ed`, system_b hash is `7a0542497e74e323354bdfacd6ba366e929531d5e2678e995592fc6af796a5d5`, and sparse super hash is `4515ab16ff5dc443c91cd455c6361aeac3016fd728bc8abd9dbe70d3d7ac3db8`. Build result is `PASS_BUILD_V0PORTAL5U_BURST_RESCHEDULE_PRESENTATION`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5U_BURST_RESCHEDULE_PRESENTATION` with `smartisax_marker_burst_reschedule=ok`, `smartisax_marker_burst_boost=ok`, `smartisax_input_priority_frame=ok`, `smartisax_event_time_input=ok`, `smartisax_boost_token_retain=ok`, and `smartisax_apk_semantics=ok`; live preflight result was PASS before flashing. Flash evidence: after exact confirmation `确认刷入 v0.portal5u-burst-reschedule-presentation B 槽`, fastboot current-slot was `b`, unlocked `yes`, is-userspace `no`, sparse super chunks 1/9 through 9/9 were written successfully in 234.097s, `erase misc` returned OK, and reboot returned OK. Post-boot read-only verification proves `sys.boot_completed=1`, slot `_b`, bootanim `stopped`, verified boot `orange`, root uid=0, SELinux Enforcing, package path `/system/priv-app/SmartisaxShell/SmartisaxShell.apk`, versionCode/versionName `38`/`0.6.21`, WRITE_SECURE_SETTINGS/MANAGE_DEBUGGING/READ_FRAME_BUFFER/CAPTURE_VIDEO_OUTPUT/MANAGE_MEDIA_PROJECTION all granted=true, libwebrtc arm64/arm hashes match, device APK hash matches the candidate, current focus is `com.smartisax.browser/com.smartisax.browser.ShellActivity`, and `isKeyguardShowing=false`. Live result is `PASS_READ_ONLY_V0PORTAL5U_BURST_RESCHEDULE_PRESENTATION`. Strict smoke result is diagnostic FAIL, not accepted: both 1080/60 and 1080/90 H264 sessions connected with packet-loss delta 0, move-stream PASS, and input-frame-boost PASS; 1080/60 decoded 3881 frames at 59.23fps but failed RVFC 46.98fps, 161 gaps over 34ms, and T2P p50/p95 239.35/265.04ms; 1080/90 decoded 5603 frames at 85.4fps and T2P p50/p95 128.35/134.61ms passed, but RVFC 47.96fps and 158 gaps over 34ms failed. The next Portal repair should target Chrome presentation/RVFC cadence rather than more input boost alone.
v0.portal5v-presentation-cadence: prepared next Portal presentation-cadence candidate; built, offline-verified, and read-only preflighted from the current live/read-only v0.portal5s image, but not flashed or smoked yet. It updates Smartisax to v0.6.22/versionCode 39, keeps v0.portal5u's marker-burst-reschedule behavior, and changes the browser/receiver side by setting RTCRtpReceiver `playoutDelayHint=0` where supported, applying `contentHint="motion"` to the remote video track, disabling remote playback on the Portal video element, and carrying RTC jitter buffer/playout/drop/freeze fields into the strict smoke summary. APK hash is `3da3b86d74a4c78a3b98d0095bb7718a951f06c0feee96974d383207334e2509`, system_b hash is `bd6f4f2d6a4ae028d1096a065942bfe7fb543b445c5b4ae6522cccec936470c5`, and sparse super hash is `9fbef52aee9ecffd146f0d949047107be6bbbfb1ca6ebb4762a00c7387742fff`. Build result is `PASS_BUILD_V0PORTAL5V_PRESENTATION_CADENCE`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5V_PRESENTATION_CADENCE` with `smartisax_presentation_cadence=ok`, `smartisax_marker_burst_reschedule=ok`, and `smartisax_apk_semantics=ok`; read-only preflight result passed in the current terminal run but is not persisted to a report file because the follow-up tee/redirect escalation was rejected. Required exact flash confirmation: `确认刷入 v0.portal5v-presentation-cadence B 槽`.
v0.portal5w-quiet-presentation: previous live flashed/read-only Portal quiet-presentation candidate; built, offline-verified, live-preflighted, flashed to B slot after exact confirmation, booted, read-only verified, and strict-smoked before being superseded by v0.portal5x. It updates Smartisax to v0.6.23/versionCode 40, keeps v0.portal5u's marker-burst-reschedule behavior and v0.portal5v's receiver presentation cadence repair, then reduces browser-side presentation noise by suppressing WebRTC DOM/log churn, using a quiet presentation surface with video containment/compositor hints, and adding RAF main-thread drift diagnostics beside RVFC cadence in the strict smoke summary. APK hash is `04c3e0ad784278ce82e31aecb89f9e1fe73b0dc312f9a6ad3f285ec5a6e1672d`, system_b hash is `0c54440dcfde80c389dce5b40f854a94eae8e5c10f6c7634861063fbf35e823b`, and sparse super hash is `bf7145e79050d65cba96b1c0451c8b5c246957f8ef2fb9c513cc2966db77b593`. Build result is `PASS_BUILD_V0PORTAL5W_QUIET_PRESENTATION`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5W_QUIET_PRESENTATION` with `smartisax_quiet_presentation=ok`, `smartisax_presentation_cadence=ok`, `smartisax_marker_burst_reschedule=ok`, and `smartisax_apk_semantics=ok`; live result is `PASS_READ_ONLY_V0PORTAL5W_QUIET_PRESENTATION`. Strict smoke result is diagnostic FAIL, not accepted: both 1080/60 and 1080/90 H264 sessions connected with packet-loss delta 0, move-stream PASS, input-frame-boost PASS, and RAF near 59.9fps; 1080/60 decoded 59.16fps with RVFC 50.45fps, 103 gaps over 34ms, and T2P p95 1050.39ms; 1080/90 decoded 86.8fps but RVFC fell to 30.27fps, gaps over 34ms rose to 461, and T2P p95 was 290.71ms. The bottleneck remains video presentation/VirtualDisplay/WebRTC renderer cadence rather than transport, input, or Chrome RAF alone.

v0.portal5x-presenter-mode: previous live flashed/read-only Portal presenter-mode candidate; built, offline-verified, live-preflighted, flashed to B slot after exact confirmation, booted, read-only verified, and strict-smoked before being superseded by v0.portal5y. It updates Smartisax to v0.6.24/versionCode 41 and adds `PRESENTER_MODE=canvas` support so WebRTC video can keep decoding while a RAF-driven canvas becomes the visible surface for marker pixel detection. The smoke records video RVFC, RAF drift, canvas draw cadence, canvas media-change cadence, and detection source. APK hash is `370090e6647d3e07e3defb7a459295413a5465bc729ee9c08452c902225ac450`, system_b hash is `3dcdd89252b549184cb41bc044de7d64377987fc5e91b65347b685afcd97aa09`, and sparse super hash is `3d72fe25ae50542edca42edc0472f70f16deef320fc5dde0a8ecc6eebfad2f6d`. Build result is `PASS_BUILD_V0PORTAL5X_PRESENTER_MODE`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5X_PRESENTER_MODE` with `smartisax_presenter_mode=ok`; live result is `PASS_READ_ONLY_V0PORTAL5X_PRESENTER_MODE`. Strict smoke result is diagnostic FAIL, not accepted: both 1080/60 and 1080/90 H264 sessions connected with move-stream PASS, input-frame-boost PASS, and RAF/canvas draw near 60fps. 1080/60 decoded 59.8fps with packet-loss delta 0, RVFC 42.26fps, 167 RVFC gaps over 34ms, canvas gaps over 34ms = 1, and T2P p50/p95 144.1/173.08ms. 1080/90 decoded 86.64fps but had packet-loss delta 176, RVFC 35.05fps, 310 RVFC gaps over 34ms, canvas gaps over 34ms = 0, and T2P p50/p95 140.45/143.65ms. The visible canvas-presenter feedback path is healthier than v0.portal5w and motivated the v0.portal5y 60fps transport pacing experiment.
v0.portal5y-presentation-transport-pacing: previous live flashed/read-only Portal presentation/transport pacing candidate; built, offline-verified, live-preflighted from the live/read-only v0.portal5x image, flashed to B slot after exact confirmation, booted, read-only verified, and strict-smoked before being superseded by v0.portal5z. It updates Smartisax to v0.6.25/versionCode 42, keeps 5x canvas presenter and marker T2P diagnostics, and decouples requested/input cadence from WebRTC video cadence: 1080/90 keeps requested `fps=90` and `inputRefreshHz=90`, but `presentationFps=60`/`transportFps=60` drives VirtualDisplay/WebRTC video capture/send at 60fps while capping the 90-profile bitrate to 6/9/10Mbps. Status/config now expose `requestedFps`, `presentationFps`, `transportFps`, `inputRefreshHz`, `maxPresentationFps`, and `transportPacing=virtualdisplay-60fps-presentation-paced-90hz-input`. APK hash is `17221eab917d34b4327ce59385765211c91335e59d89d959bf9aefd672dabbe6`, system_b hash is `05454c258274b9c1f3b69bf875b60bd5deea6957d6dc6ed1e2a6e1ab0d04cfcd`, and sparse super hash is `c20ad88972c3395b848f5941b5bf12f8b5674d00da3cf9ccd6fca673ca28e4dc`. Build result is `PASS_BUILD_V0PORTAL5Y_PRESENTATION_TRANSPORT_PACING`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5Y_PRESENTATION_TRANSPORT_PACING` with `smartisax_presentation_transport_pacing=ok` and `smartisax_presenter_mode=ok`; final live preflight PASS is `preflight-v0.portal5y-presentation-transport-pacing-20260624-231831.txt`; live result is `PASS_READ_ONLY_V0PORTAL5Y_PRESENTATION_TRANSPORT_PACING`. Strict smoke result is diagnostic FAIL, not accepted: both 1080/60 and 1080/90 H264 sessions connected with projection-texture 1080x2340, input PASS, move-stream PASS, input-frame-boost PASS, and packet-loss delta 0. 1080/60 decoded 60.04fps with RVFC 43.5fps, 21 RVFC gaps over 34ms, RAF 60fps, canvas draw 59.95fps, ping ack p50/p95 15.8/101.39ms, and T2P p50/p95 205.35/253.82ms. 1080/90 decoded 55.14fps with RVFC 31.45fps, 91 RVFC gaps over 34ms, max frame delta 14016.7ms, 133 dropped frames, 15 freezes, 7080ms freeze time, ping ack p50/p95 16.65/97.78ms, and T2P p50/p95 175.15/176.99ms. The 5y experiment solves the 5x 1080/90 packet-loss boundary but exposes Chrome presentation/main-thread freeze and RVFC/media-change cadence as the next bottleneck.
v0.portal5z-video-primary-roi-probe: previous live flashed/read-only Portal presentation/latency candidate and current comparison boundary; built, offline-verified, live-preflighted from the v0.portal5y sparse, flashed to B slot after exact confirmation, booted, read-only verified, and strict-smoked diagnostically. It updates Smartisax to v0.6.26/versionCode 43, preserves v0.portal5y presentation/transport pacing, and adds a probe presenter mode where Chrome keeps the video element as the primary visible presenter while the smoke harness samples only the marker ROI and drives pending-marker touch-to-photon detection from RAF. The host-side smoke path avoids duplicate RVFC pixel sampling when RAF T2P detection is enabled, leaving RVFC as metric-only cadence/gap evidence. The target is to reduce smoke-page observation overhead and separate real presentation latency from full-frame canvas readback cost. APK hash is `9a6280585c996d9f54d0fb03cd1c43b5d49d4487b40b52dbf1780cde76d718ad`, system_b hash is `930e1b9aad2794527d4e34871073654393fca8cd5636e9e1902851cf3a14a6ed`, and sparse super hash is `3a622e32a540c077075d0e9259a6245338e38a24b65342a09c212a6032fda0df`. Build result is `PASS_BUILD_V0PORTAL5Z_VIDEO_PRIMARY_ROI_PROBE`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL5Z_VIDEO_PRIMARY_ROI_PROBE` with `smartisax_video_primary_roi_probe=ok`, `smartisax_presentation_transport_pacing=ok`, and `smartisax_apk_semantics=ok`; live preflight result is PASS at `hard-rom/inspect/v0.portal5z-video-primary-roi-probe/preflight-v0.portal5z-video-primary-roi-probe-20260625-000755.txt`; live result is `PASS_READ_ONLY_V0PORTAL5Z_VIDEO_PRIMARY_ROI_PROBE`. Flash evidence: after exact confirmation `确认刷入 v0.portal5z-video-primary-roi-probe B 槽`, the helper reran preflight, confirmed sparse hash `3a622e32a540c077075d0e9259a6245338e38a24b65342a09c212a6032fda0df`, fastboot current-slot was `b`, unlocked `yes`, is-userspace `no`, sparse super chunks 1/9 through 9/9 were written successfully in 236.102s, `erase misc` returned OK, and reboot returned OK. Post-boot checks prove `sys.boot_completed=1`, slot `_b`, bootanim `stopped`, verified boot `orange`, root uid=0, SELinux Enforcing, Smartisax Shell focus, `isKeyguardShowing=false`, device APK hash matches the candidate, and device libwebrtc arm64/arm hashes match. Strict smoke result is diagnostic FAIL, not accepted: both 1080/60 and 1080/90 H264 sessions connected with projection-texture 1080x2340, input PASS, move-stream PASS, and input-frame-boost PASS. The original 5z smoke showed 1080/60 decoded 59.3fps but RVFC was 31.41fps, packet-loss delta 4, RVFC gaps over 34ms 95, ping ack p50/p95 17.85/79.58ms, and T2P p50/p95 153.9/192.96ms; 1080/90 decoded 59.38fps with packet-loss delta 0 and RAF 59.99fps, but RVFC was 49.09fps, RVFC gaps over 34ms 111, ping ack p50/p95 21/297.16ms, and T2P p50/p95 357.7/401.98ms. A no-flash rerun after adding Chrome anti-throttle launch flags, fixed window sizing, compact summary output, and page lifecycle/RVFC/RAF timeline fields kept packet-loss delta 0 on both profiles and RAF near 60fps, but still failed gates: 1080/60 decoded 59.76fps with RVFC 49.79fps, 79 RVFC gaps over 34ms, ping p50/p95 16.6/95.31ms, and T2P p50/p95 409.25/591.54ms; 1080/90 decoded 60.03fps with RVFC 48.38fps, 146 RVFC gaps over 34ms, ping p50/p95 14.95/95.55ms, and T2P p50/p95 189.1/214.03ms. `document.hidden` stayed false and RAF stayed clean, so the original 22s-class presentation gap is now classified as host-window/background noise; video RVFC cadence and marker-visible tail latency remain the blocker. The Chrome foreground activation path is present in the smoke harness but still unvalidated until a fresh pairing code or explicit Portal restart. Summary evidence is `hard-rom/inspect/v0.portal5z-video-primary-roi-probe/portal-video-primary-roi-probe-smoke-live/projection-texture-summary.md`.
v0.portal6a-marker-draw-sync: previous live flashed/read-only Portal latency candidate; built, offline-verified, live-preflighted from the previous live/read-only v0.portal5z image, flashed to B slot after exact confirmation, booted, and read-only verified, but superseded by v0.portal6b before strict smoke. It updates Smartisax to v0.6.27/versionCode 44, preserves v0.portal5z video-primary ROI probe, H264/default codec policy, move-stream, input-frame boost, and 60/90Hz input with 60fps video transport pacing, then changes the marker boost timing so each marker flash arms an Android `OnDrawListener`, records `lastDrawnElapsedMs`/`lastDrawLatencyMs`, and requests marker capture boost plus burst after the marker view participates in the draw pass. APK hash is `25a4c9f05e61983911761668915cdfd9af6b0fe7e61cd68cd89bc8e7866ecd70`, system_b hash is `a35a82f194eb06a7f6199562ff87ea9db4f5875ccf536275993d864fc917f5a0`, and sparse super hash is `b8d2bbe12c3d889fa83963ea8d8e31e2a47b2a460c075d11b29ba4d1676fcc2a`. Build result is `PASS_BUILD_V0PORTAL6A_MARKER_DRAW_SYNC`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL6A_MARKER_DRAW_SYNC` with `smartisax_marker_draw_sync=ok`, `smartisax_video_primary_roi_probe=ok`, and `smartisax_apk_semantics=ok`; live preflight result is PASS at `hard-rom/inspect/v0.portal6a-marker-draw-sync/preflight-v0.portal6a-marker-draw-sync-20260625-012222.txt`; live result is `PASS_READ_ONLY_V0PORTAL6A_MARKER_DRAW_SYNC`. Flash evidence: after exact confirmation `确认刷入 v0.portal6a-marker-draw-sync B 槽`, the helper reran preflight, confirmed sparse hash `b8d2bbe12c3d889fa83963ea8d8e31e2a47b2a460c075d11b29ba4d1676fcc2a`, fastboot current-slot was `b`, unlocked `yes`, is-userspace `no`, sparse super chunks 1/9 through 9/9 were written successfully in 233.534s, `erase misc` returned OK, and reboot returned OK. Post-boot checks prove `sys.boot_completed=1`, slot `_b`, bootanim `stopped`, verified boot `orange`, root uid=0, SELinux Enforcing, Smartisax Shell focus, `isKeyguardShowing=false`, device APK hash matches the candidate, and device libwebrtc arm64/arm hashes match. Evidence: `hard-rom/inspect/v0.portal6a-marker-draw-sync/flash-v0.portal6a-marker-draw-sync-20260625-013740.txt`, `hard-rom/inspect/v0.portal6a-marker-draw-sync/boot-wait-v0.portal6a-marker-draw-sync-20260625-013740.txt`, `hard-rom/inspect/v0.portal6a-marker-draw-sync/verify-v0.portal6a-marker-draw-sync-device-read-only-20260625-014307.txt`, and `hard-rom/inspect/v0.portal6a-marker-draw-sync/post-flash-focus-v0.portal6a-marker-draw-sync-20260625-013740.txt`.
v0.portal6b-draw-urgent-boost: previous live flashed/read-only Portal latency candidate and current performance diagnostic boundary; built, offline-verified, read-only preflighted from v0.portal6a, flashed to B slot after exact confirmation, booted, read-only verified, and strict-smoked diagnostically, but not accepted. It updates Smartisax to v0.6.28/versionCode 45 and keeps 6a marker draw-sync telemetry, then adds `draw-urgent-input-frame-boost`: after marker OnDraw, `touch-marker-drawn-urgent` can upgrade or issue an input boost with 0ms minimum spacing instead of the ordinary half-frame input boost spacing, while normal continuity cadence and burst retry limits remain intact. APK hash is `6484d7eb882f04e7a73ae7fb8539c070697abbd1235f1a598894b07230f9cc34`, system_b hash is `3956bfcd006b5448008088af4fc839847cdd85ca4c12ada77bc436c29237161a`, and sparse super hash is `057930f125ce07e5fc3c2940af4ac348102df7e8acbfe83d6a25467e4c3ee235`. Build result is `PASS_BUILD_V0PORTAL6B_DRAW_URGENT_BOOST`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL6B_DRAW_URGENT_BOOST` with `smartisax_marker_draw_sync=ok` and `smartisax_draw_urgent_boost=ok`; live result is `PASS_READ_ONLY_V0PORTAL6B_DRAW_URGENT_BOOST`. Flash evidence: after exact confirmation `确认刷入 v0.portal6b-draw-urgent-boost B 槽`, the helper reran preflight, confirmed sparse hash `057930f125ce07e5fc3c2940af4ac348102df7e8acbfe83d6a25467e4c3ee235`, fastboot current-slot was `b`, unlocked `yes`, is-userspace `no`, sparse super chunks 1/9 through 9/9 were written successfully in 231.766s, `erase misc` returned OK, and reboot returned OK. Post-boot checks prove `sys.boot_completed=1`, slot `_b`, bootanim `stopped`, verified boot `orange`, root uid=0, SELinux Enforcing, `isKeyguardShowing=false`, Smartisax Shell resumed, device APK hash matches the candidate, and device libwebrtc arm64/arm hashes match. Strict smoke result is diagnostic FAIL: both 1080/60 and 1080/90 H264 sessions connected with projection-texture 1080x2340, input PASS, move-stream PASS, marker draw-sync PASS, and draw-urgent counters PASS. 1080/60 decoded 3602 frames at 55.03fps but failed RVFC 43.78fps, packet-loss delta 560, 127 RVFC gaps over 34ms, and T2P p50/p95 189.8/197.99ms; its urgent boost requests/frames were 4/4. 1080/90 decoded 3872 frames at 59.64fps with packet-loss delta 0 and RVFC 50.39fps PASS, but failed 102 RVFC gaps over 34ms and T2P p50/p95 183.75/186.86ms; its urgent boost requests/frames were 4/4. Evidence: `hard-rom/inspect/v0.portal6b-draw-urgent-boost/build-v0.portal6b-draw-urgent-boost-20260625-020852.txt`, `hard-rom/inspect/v0.portal6b-draw-urgent-boost/verify-v0.portal6b-draw-urgent-boost-offline-image-20260625-021233.txt`, `hard-rom/inspect/v0.portal6b-draw-urgent-boost/flash-v0.portal6b-draw-urgent-boost-20260625-022145.txt`, `hard-rom/inspect/v0.portal6b-draw-urgent-boost/boot-wait-v0.portal6b-draw-urgent-boost-20260625-022145.txt`, `hard-rom/inspect/v0.portal6b-draw-urgent-boost/verify-v0.portal6b-draw-urgent-boost-device-read-only-20260625-022709.txt`, `hard-rom/inspect/v0.portal6b-draw-urgent-boost/post-flash-focus-v0.portal6b-draw-urgent-boost-20260625-022145.txt`, and `hard-rom/inspect/v0.portal6b-draw-urgent-boost/portal-draw-urgent-boost-smoke-live/projection-texture-summary.md`. Next performance proof should repair 1080/60 packet loss and encoder/transport burst first, then reduce RVFC gap cadence and marker-visible T2P tail rather than adding more input boosts.
v0.portal6c-visible-screenbox: previous live flashed/read-only Portal UI visibility repair; built, offline-verified, read-only preflighted from v0.portal6b, flashed to B slot after exact confirmation, booted, read-only verified, and read-only checked through the served Portal homepage. It updates Smartisax to v0.6.29/versionCode 46 and preserves v0.portal6b WebRTC/draw-urgent/input behavior, but repairs the real Portal page `.screenBox` by removing parent `size` containment, adding stable `aspect-ratio: 1080 / 2340`, and keeping media elements filled at `height: 100%`. This addresses the user-visible Chrome/Safari symptom where pairing succeeded but no screen was visible, while the independent smoke harness could still see frames. APK hash is `d90161ce3a15a88b272ade654fdef131597114eb79a1f00ef32ca1d7cb12fe46`, system_b hash is `0854bd2deb455759baee791b4860f8be2cf1686675d32e662126c913a1c76c7c`, and sparse super hash is `df7912827b4201bcff601edcc300fe79654ffdc571dda860272eb6485a247a9a`. Build result is `PASS_BUILD_V0PORTAL6C_VISIBLE_SCREENBOX`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL6C_VISIBLE_SCREENBOX` with `smartisax_visible_screenbox=ok`, `smartisax_draw_urgent_boost=ok`, and `smartisax_apk_semantics=ok`; live result is `PASS_READ_ONLY_V0PORTAL6C_VISIBLE_SCREENBOX`. Flash evidence: after exact confirmation `确认刷入 v0.portal6c-visible-screenbox B 槽`, the helper reran preflight, confirmed sparse hash `df7912827b4201bcff601edcc300fe79654ffdc571dda860272eb6485a247a9a`, wrote sparse super chunks 1/9 through 9/9 successfully in 232.043s, erased `misc`, and rebooted. Post-boot checks prove `sys.boot_completed=1`, slot `_b`, bootanim `stopped`, verified boot `orange`, root uid=0, SELinux Enforcing, `isKeyguardShowing=false`, Smartisax Shell resumed, device APK hash matches the candidate, and device libwebrtc arm64/arm hashes match. A read-only GET `/` after flashing proves the served asset includes `aspect-ratio: 1080 / 2340` and `contain: layout paint;`. Evidence: `hard-rom/inspect/v0.portal6c-visible-screenbox/build-v0.portal6c-visible-screenbox-20260625-134721.txt`, `hard-rom/inspect/v0.portal6c-visible-screenbox/verify-v0.portal6c-visible-screenbox-offline-image-20260625-135024.txt`, `hard-rom/inspect/v0.portal6c-visible-screenbox/flash-v0.portal6c-visible-screenbox-20260625-152802.txt`, `hard-rom/inspect/v0.portal6c-visible-screenbox/boot-wait-v0.portal6c-visible-screenbox-20260625-152802.txt`, `hard-rom/inspect/v0.portal6c-visible-screenbox/verify-v0.portal6c-visible-screenbox-device-read-only-20260625-153326.txt`, and `hard-rom/inspect/v0.portal6c-visible-screenbox/post-flash-focus-v0.portal6c-visible-screenbox-20260625-152802.txt`. This line is superseded by live v0.portal6d-display-wake-guard; use 6d for the next fresh-code real Portal visual smoke and the v0.portal6b/v0.portal6d 1080/60 plus 1080/90 performance gates.
v0.portal6d-display-wake-guard: previous live flashed/read-only Portal display wake repair; built, offline-verified, read-only preflighted from v0.portal6c, flashed to B slot after exact confirmation, booted, read-only verified, display/power probed, and real-Portal visual-smoked. It updates Smartisax to v0.6.30/versionCode 47, preserves the v0.portal6c visible screenBox repair, and adds `WAKE_LOCK`, ShellActivity screen-on/turn-screen-on behavior, and a `Smartisax:PortalWebRtc` display wake lock held during active WebRTC runtime sessions. A fresh-code real Portal Chrome visual smoke passed with non-black H264 1080x2340 video and both input DataChannels open. This line is superseded by live v0.portal6e for the 1080/60 packet-loss and encoder/transport burst gate. Evidence remains under `hard-rom/inspect/v0.portal6d-display-wake-guard/`.
v0.portal6e-encoder-transport-burst: previous live flashed/read-only Portal performance-gate candidate. It is the first returned 1080/60 plus 1080/90 performance candidate after live 6d real-Portal visibility PASS. It starts from live/read-only v0.portal6d, updates Smartisax to v0.6.31/versionCode 48, preserves the display wake guard and visible screenBox repairs, clamps the 1080p60/90 WebRTC sender bitrate window, sets sender degradation preference to `MAINTAIN_FRAMERATE`, and late-starts the projection frame pump after local SDP to target 1080/60 packet loss and encoder/transport burst before RVFC/T2P work. APK hash is `90421ef5613f5dafa5491735848ebe6588e2fe5d95ffb79929bfe00329a921ef`, system_b hash is `04cfe9746848f5daee752a13efb18ba3cb938d8c7969d5b48333c965f319a6b7`, and sparse super hash is `5c1a6d9885dcdff1f9ee0b7277419dc2280b4320cfe3551bd68e901eb4663f83`. Build result is `PASS_BUILD_V0PORTAL6E_ENCODER_TRANSPORT_BURST`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL6E_ENCODER_TRANSPORT_BURST`; live result is `PASS_READ_ONLY_V0PORTAL6E_ENCODER_TRANSPORT_BURST`; flash result is `PASS_FLASH_V0PORTAL6E_ENCODER_TRANSPORT_BURST`. Flash evidence: after exact confirmation `确认刷入 v0.portal6e-encoder-transport-burst B 槽`, the helper reran preflight, confirmed sparse hash `5c1a6d9885dcdff1f9ee0b7277419dc2280b4320cfe3551bd68e901eb4663f83`, wrote sparse super chunks 1/9 through 9/9 successfully in 234.467s, erased `misc`, and rebooted. Post-boot checks prove `sys.boot_completed=1`, slot `_b`, bootanim `stopped`, verified boot `orange`, root uid=0, SELinux Enforcing, `isKeyguardShowing=false`, Smartisax Shell focused after settling, `WAKE_LOCK: granted=true`, device APK hash matches the candidate, and device libwebrtc arm64/arm hashes match. Display/window probe after flashing proves `mWakefulness=Awake`, `mHalInteractiveModeEnabled=true`, `mDisplayReady=true`, `mGlobalDisplayState=ON`, built-in display `state ON`, and current focus `com.smartisax.browser/com.smartisax.browser.ShellActivity`. Evidence: `hard-rom/inspect/v0.portal6e-encoder-transport-burst/build-v0.portal6e-encoder-transport-burst-20260625-165309.txt`, `hard-rom/inspect/v0.portal6e-encoder-transport-burst/verify-v0.portal6e-encoder-transport-burst-offline-image-20260625-170017.txt`, `hard-rom/inspect/v0.portal6e-encoder-transport-burst/preflight-v0.portal6e-encoder-transport-burst-20260625-170235.txt`, `hard-rom/inspect/v0.portal6e-encoder-transport-burst/flash-v0.portal6e-encoder-transport-burst-20260625-171510.txt`, `hard-rom/inspect/v0.portal6e-encoder-transport-burst/boot-wait-v0.portal6e-encoder-transport-burst-20260625-171510.txt`, `hard-rom/inspect/v0.portal6e-encoder-transport-burst/verify-v0.portal6e-encoder-transport-burst-device-read-only-20260625-172037.txt`, `hard-rom/inspect/v0.portal6e-encoder-transport-burst/post-flash-focus-v0.portal6e-encoder-transport-burst-20260625-171510.txt`, and `hard-rom/inspect/v0.portal6e-encoder-transport-burst/display-window-state-after-flash-20260625-172135.txt`.
v0.portal6e strict smoke with fresh pairing code `<REDACTED_PAIRING_CODE>` has now run. Result is diagnostic FAIL, not accepted. The WebRTC/control path connected on both H264 profiles and 6e proved the intended 1080/60 packet-loss/encoder-transport burst repair: 1080/60 packetLossDelta is `0`, down from v0.portal6b's `560`. Remaining strict blockers are video presentation/RVFC cadence and marker-visible T2P tail. 1080/60 decoded `3590` frames at `54.54fps`, RVFC `41.92fps`, had `158` RVFC gaps over 34ms, ping ack p50/p95 `16.3/97.69ms`, and T2P p50/p95 `347.5/471.07ms`. 1080/90 decoded `3884` frames at `59.14fps`, T2P p50/p95 `138.55/163.98ms` PASS, ping ack p50/p95 `14.05/67.58ms`, but packetLossDelta was `2`, RVFC was `47.7fps`, and RVFC gaps over 34ms were `126`. Summary evidence: `hard-rom/inspect/v0.portal6e-encoder-transport-burst/portal-encoder-transport-burst-smoke-live/projection-texture-summary.md`. This led to the current live 6f RVFC/presentation cadence and 1080/60 marker-visible T2P-tail candidate rather than adding more input boost.
v0.portal6f-presentation-tail-cadence: previous live flashed/read-only Portal presentation-tail candidate. It builds from live/read-only v0.portal6e, updates Smartisax to v0.6.32/versionCode 49, and targets the remaining RVFC/presentation cadence plus 1080/60 marker-visible T2P tail blockers. It paces marker-visible tail boost frames at full presentation-frame cadence instead of half-frame input-boost cadence, extends the marker visible window to 1200ms, requests the draw-urgent frame immediately inside marker `onDraw()`, adds `inputFrameBoostBurstCadenceMs` diagnostics, and records receiver `jitterBufferTarget` plus `rvfc-presentation-cadence-lite` browser diagnostics. APK hash is `98b517b37cfcccce93f0724464b3d874c911efe9a6166e9775c345bceffb0db5`, system_b hash is `0cd94324a512d5cb1fd9eed87f7aa82b49e586062033c08a81a96e7c0ab937b2`, and sparse super hash is `d0bd5eb4653d8e019fdfea6fbe7815895c9ab57b87bc441b38ed7b8112465d9a`. Build result is `PASS_BUILD_V0PORTAL6F_PRESENTATION_TAIL_CADENCE`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL6F_PRESENTATION_TAIL_CADENCE` with `smartisax_presentation_tail_cadence=ok`; live result is `PASS_READ_ONLY_V0PORTAL6F_PRESENTATION_TAIL_CADENCE`; flash result is `PASS_FLASH_V0PORTAL6F_PRESENTATION_TAIL_CADENCE`. Flash evidence: after exact confirmation `确认刷入 v0.portal6f-presentation-tail-cadence B 槽`, the helper reran preflight, confirmed sparse hash `d0bd5eb4653d8e019fdfea6fbe7815895c9ab57b87bc441b38ed7b8112465d9a`, wrote sparse super chunks 1/9 through 9/9 successfully in 233.343s, erased `misc`, and rebooted. Post-boot checks prove `sys.boot_completed=1`, slot `_b`, bootanim `stopped`, verified boot `orange`, root uid=0, SELinux Enforcing, `isKeyguardShowing=false`, Smartisax Shell focused after settling, `WAKE_LOCK: granted=true`, device APK hash matches the candidate, and device libwebrtc arm64/arm hashes match. Display/window probe after flashing proves `mWakefulness=Awake`, `mHalInteractiveModeEnabled=true`, `mDisplayReady=true`, display power `state=ON`, current focus `com.smartisax.browser/com.smartisax.browser.ShellActivity`, and the ShellActivity window is on-screen/visible. Evidence: `hard-rom/inspect/v0.portal6f-presentation-tail-cadence/build-v0.portal6f-presentation-tail-cadence-20260625-190344.txt`, `hard-rom/inspect/v0.portal6f-presentation-tail-cadence/verify-v0.portal6f-presentation-tail-cadence-offline-image-20260625-190751.txt`, `hard-rom/inspect/v0.portal6f-presentation-tail-cadence/preflight-v0.portal6f-presentation-tail-cadence-20260625-191141.txt`, `hard-rom/inspect/v0.portal6f-presentation-tail-cadence/flash-v0.portal6f-presentation-tail-cadence-20260625-202928.txt`, `hard-rom/inspect/v0.portal6f-presentation-tail-cadence/boot-wait-v0.portal6f-presentation-tail-cadence-20260625-202928.txt`, `hard-rom/inspect/v0.portal6f-presentation-tail-cadence/verify-v0.portal6f-presentation-tail-cadence-device-read-only-20260625-203453.txt`, `hard-rom/inspect/v0.portal6f-presentation-tail-cadence/post-flash-focus-v0.portal6f-presentation-tail-cadence-20260625-202928.txt`, and `hard-rom/inspect/v0.portal6f-presentation-tail-cadence/display-window-state-after-flash-20260625-203526.txt`. Safari fallback strict smoke with pairing code `<REDACTED_PAIRING_CODE>` passes both 1080/60 and 1080/90 visibility/playback/control/T2P gates; in-app browser Chrome-side smoke with pairing code `<REDACTED_PAIRING_CODE>` is diagnostic FAIL only because 1080/60 RVFC gaps over 34ms are 123 against the <=60 gate, while 1080/90 passes.
v0.portal6f Safari fallback strict smoke has now passed with pairing code `<REDACTED_PAIRING_CODE>`, using a Safari wrapper because Google Chrome is not installed on this Mac. Both profiles selected H264 and displayed 1080x2340: 1080/60 decoded 3855 frames at 59.77fps with packetLossDelta 0, RVFC 55.65fps, 18 RVFC gaps over 34ms, move-stream PASS, and T2P p50/p95/max 115.5/116.85/117ms; 1080/90 decoded 3855 frames at 59.93fps with packetLossDelta 0, RVFC 56.16fps, 10 RVFC gaps over 34ms, move-stream PASS, and T2P p50/p95/max 128/140.6/142ms. Evidence: `hard-rom/inspect/v0.portal6f-presentation-tail-cadence/portal-presentation-tail-cadence-smoke-safari-<REDACTED_PAIRING_CODE>/projection-texture-summary.md`. Treat this as Safari visibility/playback/control/T2P PASS.
v0.portal6f in-app browser Chrome-side cadence smoke with pairing code `<REDACTED_PAIRING_CODE>` has now run at 540x1170 viewport. It is diagnostic FAIL overall, but proves low packet loss, low input ack, and low T2P on the Chrome-like receiver path. 1080/60 selected H264, displayed 1080x2340, decoded 3878 frames at 59.76fps, packetLossDelta 0, RVFC 51.2fps, RAF 60fps, move-stream PASS, and T2P p50/p95/max 102.95/124.42/126.8ms; the failing gate is RVFC gaps over 34ms = 123 against <=60. 1080/90 selected H264, displayed 1080x2340, decoded 3874 frames at 59.93fps, packetLossDelta 0, RVFC 53.79fps, RVFC gaps over 34ms 63, move-stream PASS, and T2P p50/p95/max 113.55/129.26/131ms; it passes. Evidence: `hard-rom/inspect/v0.portal6f-presentation-tail-cadence/portal-presentation-tail-cadence-smoke-iab-<REDACTED_PAIRING_CODE>/projection-texture-summary.md`. Next work should reduce 1080/60 RVFC/media callback tail clustering while preserving the clean packet-loss and T2P results.

v0.portal6g-rvfc-media-tail: current live flashed/read-only Portal 1080/60 RVFC/media callback tail repair candidate. It builds from live/read-only v0.portal6f, updates Smartisax to v0.6.33/versionCode 50, and targets the in-app browser Chrome-side 1080/60 `frameGapsOver34ms=123` failure. The exact 1080/60 runtime branch now reports `1080p60-rvfc-media-callback-tail-dephase+sender-59fps+7mbps-window+full-frame-forceFrame-spacing`, explicitly preserves `inputRefreshHz=90` in the smoke profile, caps the 1080p60 sender at 59fps, narrows the 1080p60 target/max bitrate window to 7000000bps, removes the normal continuity forceFrame early margin for that branch, spaces continuity/marker tail forceFrame cadence at the full media-frame interval, and adds `mediaCallbackTailRepair`, `mediaCallbackTailFrameSpacingMs`, and `senderMaxFramerate` runtime diagnostics. 1080/90 remains on the 6f presentation/transport pacing path. APK hash is `442276dfaf1e70ecf0209818ed61b207bae72194fc490f8c601471b6a43f9f6a`, system_b hash is `941c660259f32270eaf4e3a8a5778b8518d4035e0f5efb73a8b704fd7d4b4241`, and sparse super hash is `d3a938546f197e54ea1f7c08bf300b8d61bf91b9c389bca92a9ddfa018a038fb`. Valid build result is `PASS_BUILD_V0PORTAL6G_RVFC_MEDIA_TAIL`; offline result is `PASS_OFFLINE_IMAGE_V0PORTAL6G_RVFC_MEDIA_TAIL` with `smartisax_media_callback_tail_repair=ok`; live result is `PASS_READ_ONLY_V0PORTAL6G_RVFC_MEDIA_TAIL`; flash result is `PASS_FLASH_V0PORTAL6G_RVFC_MEDIA_TAIL`. Flash evidence: after exact confirmation `确认刷入 v0.portal6g-rvfc-media-tail B 槽`, the helper reran preflight, confirmed sparse hash `d3a938546f197e54ea1f7c08bf300b8d61bf91b9c389bca92a9ddfa018a038fb`, wrote sparse super chunks 1/9 through 9/9 successfully in 232.720s, erased `misc`, and rebooted. Post-boot checks prove `sys.boot_completed=1`, slot `_b`, bootanim `stopped`, verified boot `orange`, root uid=0, SELinux Enforcing, `isKeyguardShowing=false`, Smartisax Shell focused after settling, `WAKE_LOCK: granted=true`, device APK hash matches the candidate, and device libwebrtc arm64/arm hashes match. Display/window probe after flashing proves `mWakefulness=Awake`, `mHalInteractiveModeEnabled=true`, `mDisplayReady=true`, built-in display `state ON`, `mCurrentFocus=com.smartisax.browser/com.smartisax.browser.ShellActivity`, and the ShellActivity window is on-screen/visible. Evidence: `hard-rom/inspect/v0.portal6g-rvfc-media-tail/build-v0.portal6g-rvfc-media-tail-20260629-202323.txt`, `hard-rom/inspect/v0.portal6g-rvfc-media-tail/verify-v0.portal6g-rvfc-media-tail-offline-image-20260629-202657.txt`, `hard-rom/inspect/v0.portal6g-rvfc-media-tail/preflight-v0.portal6g-rvfc-media-tail-20260629-202908.txt`, `hard-rom/inspect/v0.portal6g-rvfc-media-tail/flash-v0.portal6g-rvfc-media-tail-20260629-203737.txt`, `hard-rom/inspect/v0.portal6g-rvfc-media-tail/boot-wait-v0.portal6g-rvfc-media-tail-20260629-203737.txt`, `hard-rom/inspect/v0.portal6g-rvfc-media-tail/verify-v0.portal6g-rvfc-media-tail-device-read-only-20260629-204302.txt`, `hard-rom/inspect/v0.portal6g-rvfc-media-tail/post-flash-focus-v0.portal6g-rvfc-media-tail-20260629-203737.txt`, and `hard-rom/inspect/v0.portal6g-rvfc-media-tail/display-window-state-after-flash-20260629-204340.txt`. An earlier local build report `build-v0.portal6g-rvfc-media-tail-20260629-202003.txt` used the stale 6f APK hash and was superseded by the valid 20:23 build after rebuilding the APK.

Next 6g live gate: prefer a direct-in-Portal in-app-browser harness that reuses the already paired tab at `http://<DEVICE_LAN_IP>:<PORT>/`, then run the strict 1080/60 + 1080/90 schema from that page. Acceptance target remains 1080/60 RVFC gaps over 34ms <=60 while keeping packetLossDelta 0, low DataChannel ack, and T2P p95 near the 6f 125ms level. The older localhost receiver harness can still be used as a comparison once tab attach/control is reliable again.

v0.agent0-vision-loop: previous live flashed/read-only Agent MVP line on top of live/read-only v0.portal6g. It updates Smartisax to v0.7.0/versionCode 51, adds an on-device SmartisaxAgentRuntime with max 5 observe-plan-execute steps, MiMo V2.5 vision-first planner, DeepSeek v4 flash text/status fallback, mock provider, shared JPEG/Base64 SurfaceControl screenshot observation, local SharedPreferences API-key storage, Shell Agent UI, and token-gated read-only `/api/agent/status`. The allowed action surface is tap, swipe, BACK/HOME key, wait, finish, and ask_user; shell/root/ADB/fastboot/flash/erase/data cleanup remain excluded, and `/api/input` remains absent. APK hash is `c4731c66a6d4413317b7f96b03c3e7a83f91fd3f1afefad0974d67033e879679`, system_b hash is `93ca6cedd9676bd53facb44c686f6b02b6ac8f9d933e66ca8896175390e49b82`, sparse super hash is `c4b757bf09edd043c932f76e978aeefe1a426bf57e5c4f8f078084a60dcdbb3f`, build result is `PASS_BUILD_V0AGENT0_VISION_LOOP`, offline result is `PASS_OFFLINE_IMAGE_V0AGENT0_VISION_LOOP` with `PASS_AGENT0_OFFLINE_TESTS` and `agent0_extra_offline_checks=ok`, preflight evidence is `hard-rom/inspect/v0.agent0-vision-loop/preflight-v0.agent0-vision-loop-20260630-163820.txt`, flash result is `PASS_FLASH_V0AGENT0_VISION_LOOP`, and read-only live result is `PASS_READ_ONLY_V0AGENT0_VISION_LOOP`. Post-flash proof: boot_completed=1, slot `_b`, bootanim stopped, verified boot orange, root available, SELinux Enforcing, Smartisax Shell focused, display ON/Awake, `/api/status` and `/api/agent/status` token-gated contracts pass, and `/api/screen.png` returns a 1080x2340 PNG. MiMo safe-finish live smoke passed: manually-started `mimo_v25_vision` used a non-persisted 1080x2340 screenshot scaled to 720x1560 JPEG, returned one-step `finish` with confidence 1, and ended in state `complete`. The first constrained Settings tap smoke is diagnostic FAIL: MiMo identified the gray gear Settings icon but returned y coordinates too high for the visible icon center, the runtime injected valid-but-wrong taps, then accepted `finish` while the foreground app remained `com.smartisax.browser/.ShellActivity`. Evidence: `hard-rom/inspect/v0.agent0-vision-loop/flash-v0.agent0-vision-loop-20260630-164247.txt`, `hard-rom/inspect/v0.agent0-vision-loop/verify-v0.agent0-vision-loop-device-read-only-20260630-164929.txt`, `hard-rom/inspect/v0.agent0-vision-loop/display-window-state-after-flash-20260630-165332.txt`, `hard-rom/inspect/v0.agent0-vision-loop/post-flash-agent0-smoke-20260630-165307/report.txt`, `hard-rom/inspect/v0.agent0-vision-loop/mimo-smoke/mimo-vision-task-20260630-171243/report.txt`, and `hard-rom/inspect/v0.agent0-vision-loop/mimo-smoke/settings-click-agent2-20260630-180500/`.

v0.agent0.1-vision-guard: previous live flashed/read-only Agent guard line on top of the live/read-only v0.agent0 system image. It updates Smartisax to v0.7.1/versionCode 52, preserves the same narrow action surface and no remote HTTP Agent start/control, and repairs the first Settings tap false-complete by adding post-action screenshot observations, non-persisted screenshot fingerprints, `postActionCheck` transcript/status fields, `coordinate_edge_guard` for top/bottom edge taps, `repeated_tap_no_screen_change` pause, and `finish_requires_verified_screen_change` after UI actions. APK hash is `3de1cd9605310d4da2316c70066296f796352a0bb09f29ac641f99e3f18ae40e`, system_b hash is `6afaa75773178b2ee613f435817bed4542ada4880e5721f9ff90345de308451f`, and sparse hash is `4456d0b9e3d2b05a05bebfca08424a4ee4dd5f61d3240a83a93b2a7dfb9b6458`. Build result is `PASS_BUILD_V0AGENT01_VISION_GUARD`; offline result is `PASS_OFFLINE_IMAGE_V0AGENT01_VISION_GUARD` with `PASS_AGENT0_OFFLINE_TESTS` and `agent01_extra_offline_checks=ok`; flash result is `PASS_FLASH_V0AGENT01_VISION_GUARD`; read-only live result is `PASS_READ_ONLY_V0AGENT01_VISION_GUARD`. Post-flash proof: boot_completed=1, slot `_b`, bootanim stopped, verified boot orange, root available, SELinux Enforcing, Smartisax Shell focused, display awake/on, keyguard not showing, device APK hash matches, and system libwebrtc hashes match. Reusing the old local Portal token after reboot timed out on `/api/status`, `/api/agent/status`, and `/api/screen.png`, consistent with explicit-opt-in Portal not autostarting; rerun Portal regression after enabling/pairing Portal. A post-flash Settings tap task is diagnostic FAIL for capability but PASS for guard behavior: final state `paused`, step `5/5`, last `max_steps_reached`, ShellActivity still focused, and the transcript shows per-step actions/post-checks instead of a false `complete`. Evidence: `hard-rom/inspect/v0.agent0.1-vision-guard/build-v0.agent0.1-vision-guard-20260630-183031.txt`, `hard-rom/inspect/v0.agent0.1-vision-guard/verify-v0.agent0.1-vision-guard-offline-image-20260630-183352.txt`, `hard-rom/inspect/v0.agent0.1-vision-guard/flash-v0.agent0.1-vision-guard-20260630-185030.txt`, `hard-rom/inspect/v0.agent0.1-vision-guard/boot-wait-v0.agent0.1-vision-guard-20260630-185030.txt`, `hard-rom/inspect/v0.agent0.1-vision-guard/verify-v0.agent0.1-vision-guard-device-read-only-20260630-185541.txt`, `hard-rom/inspect/v0.agent0.1-vision-guard/post-flash-portal-status-20260630-185646/report.txt`, and `hard-rom/inspect/v0.agent0.1-vision-guard/post-flash-settings-task-20260630-190005/report.txt`.

v0.agent0.2-one-step: previous live flashed/read-only Agent One Step line on top of v0.agent0.1. It updates Smartisax to v0.7.2/versionCode 53 and teaches the model a narrow `one_step` action with `operation=enter|exit` for Smartisan One Step mode. Runtime execution mirrors Smartisan's framework `SidebarHelper` client path through `IWindowManager.transact(2001)` with mode `2` for right One Step/sidebar enter and mode `-1` for exit, then falls back to a controlled right-edge swipe for enter or BACK for exit if the requested One Step state is not reached. APK hash is `6bbdf9022af6f4ba1d66a5cb67ae738ebda2be39f38d8c07cc80856681ea11c0`, system_b hash is `c8ffc8592067eb72ce303d3bb1e559e8553a342efca8ff6873ee98f29091c4a8`, and sparse hash is `b30c3d6a1ed6ba0c9f31ae722b77c869810be734f73db8131d3b6f5e63efc2a9`. Build result is `PASS_BUILD_V0AGENT02_ONE_STEP`; offline result is `PASS_OFFLINE_IMAGE_V0AGENT02_ONE_STEP` with `PASS_AGENT0_OFFLINE_TESTS` and `agent02_extra_offline_checks=ok`; flash result is `PASS_FLASH_V0AGENT02_ONE_STEP`; read-only result is `PASS_READ_ONLY_V0AGENT02_ONE_STEP`. Post-flash proof: boot_completed=1, slot `_b`, bootanim stopped, verified boot orange, root available, SELinux Enforcing, device Smartisax APK hash matches, and privapp permissions are unchanged. The first safe One Step smoke is diagnostic FAIL but useful: MiMo emitted `one_step(enter)` then `one_step(exit)`, but the v0.agent0.2 controller sampled state too soon after the first `IWindowManager.transact(2001)` while SidebarService async binding had not finished, so the action result stayed hidden; finish gate paused with `finish_requires_verified_screen_change` instead of false-completing. Manual diagnostics then proved `service call window 2001 i32 2 i32 0` can set `side_bar_zoom_type=2` and `sidebar_switch_status=1`, and `i32 -1` exits to `-1/0`, confirming the route is correct and the fix belongs in the Agent wait/guard layer. Evidence: `hard-rom/inspect/v0.agent0.2-one-step/flash-v0.agent0.2-one-step-20260630-193243.txt`, `hard-rom/inspect/v0.agent0.2-one-step/verify-v0.agent0.2-one-step-device-read-only-20260630-193754.txt`, and `hard-rom/inspect/v0.agent0.2-one-step/one-step-smoke-20260630-193820/`.

v0.agent0.3-one-step-bind-wait: previous live flashed/read-only Agent repair line on top of v0.agent0.2. It updates Smartisax to v0.7.3/versionCode 54 and repairs One Step execution by waiting up to 2800ms after the first `IWindowManager.transact(2001)` for async SidebarService binding, retrying programmatic entry once, and pausing immediately with `one_step_state_guard` / `one_step_enter_not_visible` if the requested One Step state is still not reached. APK hash is `901cf3ae91f1d02e330dddd67890aaafa71cac815973cbc318df4cedcab493fc`, system_b hash is `574aace6c53aa704144a572040de2510c1ff8ba88119a0966f38a4799c00f942`, and sparse hash is `afc2d90ceee5e59036c4f9dd4ae7e4096dd1284f5614f4e6afa5c7ad3c8ae056`. Build result is `PASS_BUILD_V0AGENT03_ONE_STEP_BIND_WAIT`; offline result is `PASS_OFFLINE_IMAGE_V0AGENT03_ONE_STEP_BIND_WAIT` with `PASS_AGENT0_OFFLINE_TESTS` and `agent03_extra_offline_checks=ok`; flash result is `PASS_FLASH_V0AGENT03_ONE_STEP_BIND_WAIT`; read-only result is `PASS_READ_ONLY_V0AGENT03_ONE_STEP_BIND_WAIT`. Post-flash proof: boot_completed=1, slot `_b`, bootanim stopped, verified boot orange, root available, SELinux Enforcing, device Smartisax APK hash matches, and system libwebrtc hashes match. The clean One Step smoke passes after normalizing stale statusbar/keyguard residue: MiMo emitted `one_step(enter)`, `one_step(exit)`, then `finish`; the run ended `complete`, step `3/5`, One Step hidden, with transcript results `one-step: enter visible right` and `one-step: exit hidden none`. The broader Settings App task is still diagnostic FAIL but guard-correct: final state `paused`, step `5/5`, last `max_steps_reached`, ShellActivity still focused, and the transcript shows repeated `key(HOME)` actions rather than a false complete. Diagnosis: SmartisaxShell can be the HOME target, so Settings-open planning must route through One Step's top app strip instead of looping on HOME. Evidence: `hard-rom/inspect/v0.agent0.3-one-step-bind-wait/build-v0.agent0.3-one-step-bind-wait-20260630-195448.txt`, `hard-rom/inspect/v0.agent0.3-one-step-bind-wait/verify-v0.agent0.3-one-step-bind-wait-offline-image-20260630-195752.txt`, `hard-rom/inspect/v0.agent0.3-one-step-bind-wait/flash-v0.agent0.3-one-step-bind-wait-20260630-200648.txt`, `hard-rom/inspect/v0.agent0.3-one-step-bind-wait/verify-v0.agent0.3-one-step-bind-wait-device-read-only-20260630-201158.txt`, `hard-rom/inspect/v0.agent0.3-one-step-bind-wait/one-step-smoke-20260630-201232/`, and `hard-rom/inspect/v0.agent0.3-one-step-bind-wait/settings-app-task-20260630-203440/`.

v0.agent0.4-home-onestep-settings-guard: previous live flashed/read-only Agent repair line on top of live/read-only v0.agent0.3. It updates Smartisax to v0.7.4/versionCode 55 and repairs the v0.agent0.3 Settings-open failure by telling providers that SmartisaxShell may itself be the HOME target, and that Settings goals from SmartisaxShell should use `one_step enter` and tap the gear-shaped Settings icon in the One Step top app strip instead of repeatedly pressing HOME. The runtime also adds a repeated key no-screen-change pause with reason `repeated_key_no_screen_change`. APK hash is `d200a807710af02604038050a2d6f460051e19a34e18a5b334f7b65ec4cabd6a`, system_b hash is `bf4c989ecd162fbcdca4d4122fc376d0444031f0def4ce658b35cad8022d8873`, and sparse hash is `c3aa40da9294a3db7e28aa81e91bfd244b717d11a0c96fd71b1b1b28d2107fc5`. Build result is `PASS_BUILD_V0AGENT04_HOME_ONESTEP_SETTINGS_GUARD`; offline result is `PASS_OFFLINE_IMAGE_V0AGENT04_HOME_ONESTEP_SETTINGS_GUARD` with `PASS_AGENT0_OFFLINE_TESTS` and `agent04_extra_offline_checks=ok`; flash result is `PASS_FLASH_V0AGENT04_HOME_ONESTEP_SETTINGS_GUARD`; read-only result is `PASS_READ_ONLY_V0AGENT04_HOME_ONESTEP_SETTINGS_GUARD`. Post-flash Settings diagnostics: the first run paused at `one_step_enter_not_visible` because stale Sidebar/Zoom keyguard state reported `request zoom failed cause keyguard showing`; after UI normalization, `one_step(enter)` succeeds and One Step is visible, but the next MiMo action returns `tap(9275,250)`, which is blocked by `coordinate_edge_guard`. This proves Settings-open planning no longer loops on HOME, and the next repair belongs in runtime reobserve/replan after material screen changes. Evidence: `hard-rom/inspect/v0.agent0.4-home-onestep-settings-guard/build-v0.agent0.4-home-onestep-settings-guard-20260630-210029.txt`, `hard-rom/inspect/v0.agent0.4-home-onestep-settings-guard/verify-v0.agent0.4-home-onestep-settings-guard-offline-image-20260630-210333.txt`, `hard-rom/inspect/v0.agent0.4-home-onestep-settings-guard/flash-v0.agent0.4-home-onestep-settings-guard-20260630-211650.txt`, `hard-rom/inspect/v0.agent0.4-home-onestep-settings-guard/verify-v0.agent0.4-home-onestep-settings-guard-device-read-only-20260630-212201.txt`, and `hard-rom/inspect/v0.agent0.4-home-onestep-settings-guard/settings-app-task-20260630-212239/`.

v0.agent0.5-reobserve-on-screen-change: previous live Agent repair line on top of live/read-only v0.agent0.4. It updates Smartisax to v0.7.5/versionCode 56 and moves stale-coordinate recovery from prompt-only guidance into runtime material screen-change detection. `SmartisaxScreenCapture.AgentObservation` now includes a 12x12 visual signature plus `visualDistance` / `changedCells` metadata; the runtime uses `screen_freshness_guard` to skip stale actions when the screen changed between planning and execution, and uses `coordinate_guard_after_screen_change_reobserve` / `skipped_coordinate_guard_reobserve` to reobserve after a large post-action screen transition before pausing on an edge coordinate. Reobserve skips are bounded at two. APK hash is `6e1aba0b426957bc88b561dfc4cc40677a8f42c5fde1b908f9896a5a1879e45f`, system_b hash is `90622eefcf994ebbf5f58aeca9cb4f7bd67b67e9782b7a24d983f8f5de16e8e1`, and sparse hash is `09c157326d12dd95b5b0aaaa7783daebb0292e46cd1fb064923cd33654f17f47`. Build result is `PASS_BUILD_V0AGENT05_REOBSERVE_ON_SCREEN_CHANGE`; offline result is `PASS_OFFLINE_IMAGE_V0AGENT05_REOBSERVE_ON_SCREEN_CHANGE` with `PASS_AGENT0_OFFLINE_TESTS` and `agent05_extra_offline_checks=ok`; flash result is `PASS_FLASH_V0AGENT05_REOBSERVE_ON_SCREEN_CHANGE`; read-only result is `PASS_READ_ONLY_V0AGENT05_REOBSERVE_ON_SCREEN_CHANGE`. Post-flash proof: boot_completed=1, slot `_b`, bootanim stopped, verified boot orange, root available, SELinux Enforcing, current focus `com.smartisax.browser/.ShellActivity`, `isKeyguardShowing=false`, device APK hash matches, and system libwebrtc hashes match. Evidence: `hard-rom/inspect/v0.agent0.5-reobserve-on-screen-change/build-v0.agent0.5-reobserve-on-screen-change-20260630-214854.txt`, `hard-rom/inspect/v0.agent0.5-reobserve-on-screen-change/verify-v0.agent0.5-reobserve-on-screen-change-offline-image-20260630-215157.txt`, `hard-rom/inspect/v0.agent0.5-reobserve-on-screen-change/flash-v0.agent0.5-reobserve-on-screen-change-20260630-220422.txt`, `hard-rom/inspect/v0.agent0.5-reobserve-on-screen-change/verify-v0.agent0.5-reobserve-on-screen-change-device-read-only-20260630-220932.txt`, and `hard-rom/inspect/v0.agent0.5-reobserve-on-screen-change/post-flash-focus-v0.agent0.5-reobserve-on-screen-change-20260630-221006.txt`.

v0.agent0.5 Settings-open diagnostic: still FAIL for opening Settings, but guard-correct. MiMo now taps the visible One Step top-strip Settings gear at non-edge coordinates (`tap(9100,1700)` and `tap(9250,1700)`), the runtime pauses with `repeated_tap_no_screen_change`, and a manual `input tap 982 398` probe on the apparent gear area also leaves focus on `com.smartisax.browser/.ShellActivity`. Treat the next repair as a One Step top app strip launch/click mechanism problem, or as a deliberate narrow Settings intent action design, not as a prompt-only coordinate wording problem. Evidence: `hard-rom/inspect/v0.agent0.5-reobserve-on-screen-change/settings-app-task-20260630-221422/`.

v0.agent0.6-accessibility-tree: previous live flashed/read-only Agent repair line on top of live/read-only v0.agent0.5. It updates Smartisax to v0.7.6/versionCode 57, registers `SmartisaxAccessibilityService`, enables it through `Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES`, sends a bounded compact Accessibility tree in each Agent step prompt, and adds a narrow `click_node` action that re-queries the current tree and executes `AccessibilityNodeInfo.performAction(ACTION_CLICK)`. It also pauses repeated same-node no-change loops with `repeated_node_no_screen_change`. It preserves the existing no shell/root/ADB/fastboot/erase/delete Agent boundary and keeps `/api/input` absent. APK hash is `a0109ab1ceaea4c6039eb43227c5c601edb5464bda52f2a7e889c39964387389`, system_b hash is `143cc0674a8d451d76d63b4c9d61a8bda857310d5d26a6eb84f0ce19ff1269b9`, and sparse hash is `8f9c050815555ca38c0c7aa35fb3ed88497f4680e57ad8e15a3d75072c298fa7`. Build result is `PASS_BUILD_V0AGENT06_ACCESSIBILITY_TREE`; offline result is `PASS_OFFLINE_IMAGE_V0AGENT06_ACCESSIBILITY_TREE` with `PASS_AGENT0_OFFLINE_TESTS` and `agent06_extra_offline_checks=ok`; flash result is `PASS_FLASH_V0AGENT06_ACCESSIBILITY_TREE`; read-only result is `PASS_READ_ONLY_V0AGENT06_ACCESSIBILITY_TREE`. Post-flash proof: boot_completed=1, slot `_b`, bootanim stopped, verified boot orange, root available, SELinux Enforcing, device APK hash matches, `accessibility_enabled=1`, enabled service is `com.smartisax.browser/com.smartisax.browser.SmartisaxAccessibilityService`, and `dumpsys accessibility` shows the Smartisax service bound with the Smartisax window active/focused. The live Settings task diagnostic is blocked but useful: the MiMo task stayed at `running step=0/5` because the device had no usable Internet/DNS path, and a manual One Step probe showed the top strip/Settings gear visually present but not exposed as a Settings `click_node` in the active Accessibility tree; `dumpsys accessibility` only showed separate unknown overlay windows and `dumpsys window` confirmed visible `com.smartisanos.sidebar` top/right surfaces. That diagnostic motivated v0.agent0.7's provider preflight plus full `getWindows()` Accessibility collection. Evidence: `hard-rom/inspect/v0.agent0.6-accessibility-tree/build-v0.agent0.6-accessibility-tree-20260701-000041.txt`, `hard-rom/inspect/v0.agent0.6-accessibility-tree/verify-v0.agent0.6-accessibility-tree-offline-image-20260701-000415.txt`, `hard-rom/inspect/v0.agent0.6-accessibility-tree/flash-v0.agent0.6-accessibility-tree-20260701-154742.txt`, `hard-rom/inspect/v0.agent0.6-accessibility-tree/verify-v0.agent0.6-accessibility-tree-device-read-only-20260701-155253.txt`, `hard-rom/inspect/v0.agent0.6-accessibility-tree/post-flash-accessibility-v0.agent0.6-accessibility-tree-20260701-155309.txt`, and `hard-rom/inspect/v0.agent0.6-accessibility-tree/settings-task-20260701-160601/report.md`.

v0.agent0.7-window-preflight: previous live flashed/read-only Agent repair line on top of live/read-only v0.agent0.6. It updates Smartisax to v0.7.7/versionCode 58, extends `SmartisaxAccessibilityService` observations from active-root-only to active root plus `AccessibilityService.getWindows()` interactive-window roots, extends `click_node` lookup across those roots, and adds visible provider planning/network/timeout transcript guards so provider failures pause with normalized reasons instead of leaving the UI at `running step=0/5`. APK hash is `68b9cc0da7fd8e8d03ac4606fb9dd46329993af05b92896890d787db5317a74b`, system_b hash is `4c1cee130f776f3fe83340dbef7592cc56ea4e37446aefa548f5cf3f378bc892`, and sparse hash is `d16518056abea641cf51e8d944eb517a00dfdbd3d4ba7ef44a5cbad30400c7cc`. Build result is `PASS_BUILD_V0AGENT07_WINDOW_PREFLIGHT`; offline result is `PASS_OFFLINE_IMAGE_V0AGENT07_WINDOW_PREFLIGHT` with `PASS_AGENT0_OFFLINE_TESTS` and `agent07_extra_offline_checks=ok`. The first confirmed flash attempt was blocked before mutation because the R2 was not visible over ADB or fastboot. After USB reconnect, the confirmed retry flashed sparse `super` chunks 1/9 through 9/9 successfully, erased `misc`, rebooted, and passed read-only verification. Results: `PASS_FLASH_V0AGENT07_WINDOW_PREFLIGHT` and `PASS_READ_ONLY_V0AGENT07_WINDOW_PREFLIGHT`. Post-flash proof: boot_completed=1, slot `_b`, bootanim stopped, verified boot orange, root available, SELinux Enforcing, package versionName `0.7.7`/versionCode `58`, device APK hash matches, Smartisax Shell focused, `isKeyguardShowing=false`, and enabled Accessibility services include `com.smartisax.browser/com.smartisax.browser.SmartisaxAccessibilityService`. The live Settings/getWindows diagnostic proved `getWindows()` can expose visible One Step overlay roots after UI normalization, but those roots still lacked a usable dynamic Settings node, motivating v0.agent0.8. Evidence: `hard-rom/inspect/v0.agent0.7-window-preflight/build-v0.agent0.7-window-preflight-20260701-162941.txt`, `hard-rom/inspect/v0.agent0.7-window-preflight/verify-v0.agent0.7-window-preflight-offline-image-20260701-163244.txt`, `hard-rom/inspect/v0.agent0.7-window-preflight/preflight-v0.agent0.7-window-preflight-20260701-163520.txt`, `hard-rom/inspect/v0.agent0.7-window-preflight/flash-v0.agent0.7-window-preflight-20260701-163916.txt`, `hard-rom/inspect/v0.agent0.7-window-preflight/flash-v0.agent0.7-window-preflight-20260701-165128.txt`, `hard-rom/inspect/v0.agent0.7-window-preflight/boot-wait-v0.agent0.7-window-preflight-20260701-165128.txt`, `hard-rom/inspect/v0.agent0.7-window-preflight/verify-v0.agent0.7-window-preflight-device-read-only-20260701-165639.txt`, `hard-rom/inspect/v0.agent0.7-window-preflight/post-flash-focus-accessibility-v0.agent0.7-window-preflight-20260701-165715.txt`, and `hard-rom/inspect/v0.agent0.7-window-preflight/settings-task-20260701-170535/retry-after-replug/`.

v0.agent0.8-onestep-a11y-nodes: previous live flashed/read-only Agent line on top of live/read-only v0.agent0.7. It updates Smartisax to v0.7.8/versionCode 59, adds a One Step enter visible-state recovery path (`HOME -> exit -> enter`) before touch fallback, and patches the current Sidebar APK with a classes.dex-only dynamic top app strip accessibility repair. `AppListAdapter.onBindViewHolder` now binds each dynamic `AppItem` view to a contentDescription starting `smartisax:onestep:app|label=...|package=...|component=...|user=...|id=...`, marks the view important/clickable for accessibility, and attaches `AppListAdapter$AgentAppClickListener`, whose `ACTION_CLICK` route dismisses dialogs and calls the same `AppItem.openUI(context)` used by stock finger clicks. The Sidebar package identity, `android.uid.system` shared UID, `coreApp`, `SidebarService`, and providers are retained; only `classes.dex` changes and the copied v2/v3 signing block remains present with expected digest-boundary status. Smartisax APK hash is `b9eeece7776a35dff470bfae30ec9e6d61ea0e8856ae8df081550a30c1259fea`, Sidebar APK hash is `2ceb4dca8d6e9b2c709cf19064b064d3376e24a12190592ca3cf969cdf6206af`, system_b hash is `59513487018c33383f24c9f163238192f82a596c65d3b89db6ed8a93b0c5ffdc`, and sparse hash is `3f0ea7fb8f3bed0dcf9e8c3582e40c02f0b2db59991ef606a887b8d7cd979f8b`. Build result is `PASS_BUILD_V0AGENT08_ONESTEP_A11Y_NODES`; offline result is `PASS_OFFLINE_IMAGE_V0AGENT08_ONESTEP_A11Y_NODES` with `PASS_AGENT0_OFFLINE_TESTS`, `sidebar_agent_onestep_a11y_nodes=ok`, and `agent08_extra_offline_checks=ok`; flash result is `PASS_FLASH_V0AGENT08_ONESTEP_A11Y_NODES`; read-only result is `PASS_READ_ONLY_V0AGENT08_ONESTEP_A11Y_NODES`. Post-flash proof: boot_completed=1, slot `_b`, bootanim stopped, verified boot orange, root available, SELinux Enforcing, package versionName `0.7.8`/versionCode `59`, device Smartisax APK and Sidebar APK hashes match, Smartisax Shell focused, `isKeyguardShowing=false`, and enabled Accessibility services include `com.smartisax.browser/com.smartisax.browser.SmartisaxAccessibilityService`. A safe One Step enter/exit smoke passes through the programmatic path, and visible One Step windows appear through Accessibility as three roots/two windows, but `uiautomator` does not show the Sidebar app nodes. The Settings task reached `running` with `A11y=100 nodes / 3 roots / 2 windows` and One Step visible, then exposed a runtime diagnosis bug: the Agent worker can die while status remains `running step=0/5`, leaving no visible transcript/action. Evidence: `hard-rom/inspect/v0.agent0.8-onestep-a11y-nodes/build-v0.agent0.8-onestep-a11y-nodes-20260701-185031.txt`, `hard-rom/inspect/v0.agent0.8-onestep-a11y-nodes/verify-v0.agent0.8-onestep-a11y-nodes-offline-image-20260701-190024.txt`, `hard-rom/inspect/v0.agent0.8-onestep-a11y-nodes/flash-v0.agent0.8-onestep-a11y-nodes-20260701-191116.txt`, `hard-rom/inspect/v0.agent0.8-onestep-a11y-nodes/boot-wait-v0.agent0.8-onestep-a11y-nodes-20260701-191116.txt`, `hard-rom/inspect/v0.agent0.8-onestep-a11y-nodes/verify-v0.agent0.8-onestep-a11y-nodes-device-read-only-20260701-191628.txt`, `hard-rom/inspect/v0.agent0.8-onestep-a11y-nodes/one-step-smoke-20260701-191739/report.txt`, `hard-rom/inspect/v0.agent0.8-onestep-a11y-nodes/uiautomator-onestep-20260701-191847/`, and `hard-rom/inspect/v0.agent0.8-onestep-a11y-nodes/settings-task-retry-ui-20260701-192212/effective-run-report.txt`.

v0.agent0.9-worker-a11y-targets: previous live flashed/read-only Agent repair line on top of live/read-only v0.agent0.8. It updates Smartisax to v0.7.9/versionCode 60 and keeps the v0.8 Sidebar app-node APK unchanged. The SmartisaxShell repair catches `Throwable` in the Agent worker loop, reconciles dead workers in `/api/agent/status` and Shell UI from fake `running` to `error/agent_worker_not_alive`, and adds `accessibilityTargets` with `oneStepAppNodeCount`, `settingsNodeCount`, and compact node samples. Smartisax APK hash is `6467308d01a308526f2f5f652372942d709e8257e4b7a40ce194645a7b7e26fc`, Sidebar APK hash remains `2ceb4dca8d6e9b2c709cf19064b064d3376e24a12190592ca3cf969cdf6206af`, system_b hash is `65867365776dbf8d4c73c1ab26a16f8e9d8bf5e47758909b811b698586cf589f`, and sparse hash is `648320622194a61fa0f4c4b9d30f5d395c6f20928e5c53bd98896c4a705a6cfc`. Build result is `PASS_BUILD_V0AGENT09_WORKER_A11Y_TARGETS`; offline result is `PASS_OFFLINE_IMAGE_V0AGENT09_WORKER_A11Y_TARGETS` with `PASS_AGENT0_OFFLINE_TESTS`, `sidebar_agent_onestep_a11y_nodes=ok`, and `agent09_extra_offline_checks=ok`; flash result is `PASS_FLASH_V0AGENT09_WORKER_A11Y_TARGETS`; read-only result is `PASS_READ_ONLY_V0AGENT09_WORKER_A11Y_TARGETS`. Its Settings task is a click-node path PASS and a finish-gate diagnostic: MiMo executed `one_step(enter)` -> `click_node(n7759ef50f9) 100%`, Settings became foreground, and then `finish` paused at `finish_requires_verified_screen_change`. Evidence: `hard-rom/inspect/v0.agent0.9-worker-a11y-targets/settings-task-20260701-195648/report.md`.
v0.kg2-keyguard-noop-on-agent016: previous live-accepted B-slot Keyguard signature boundary on top of accepted `v0.agent0.16.1-portal-stop-status`. It proved the original-certificate/no-op package boundary before the behavior patch. Sparse hash is `23785e8c540f80cf983269d9c3cd81a5584c3d0c59fa0a77644b81b52ffebec8`; results are `PASS_FLASH_V0KG2_KEYGUARD_NOOP_ON_AGENT016` and `PASS_READ_ONLY_V0KG2_KEYGUARD_NOOP_ON_AGENT016`. Public APK hash was probe `4344149d3bd89e298336adfcbe0b8d8b4ca978064612eaeae82abd58e12a8803`, while held stock remained `a6d0763133926055d3703f4e9fcb7a2a0b7e73c88486e53e5f564bf906d7e051`. Evidence: `hard-rom/inspect/v0.kg2-keyguard-noop-on-agent016/flash-v0.kg2-keyguard-noop-on-agent016-20260719-132258.txt`, `hard-rom/inspect/v0.kg2-keyguard-noop-on-agent016/verify-v0.kg2-keyguard-noop-on-agent016-device-read-only-20260719-133118.txt`, and `hard-rom/inspect/v0.kg2-keyguard-noop-on-agent016/lockscreen-timeout-probe-v0.kg2-keyguard-noop-on-agent016-20260719-133308.txt`.

v0.kg2-torch-observer-null-guard: current live-accepted rollback baseline, no longer the physical image after the confirmed Sidebar Kotlin flash. TDD and decoded comparison prove only `classes2.dex` and `KeyguardViewManager$4.onChange(Z)V` change, adding `if-eqz v1` before `setTorchState`; APK hash is `e149b8b7ea7addad48d6df08484e4aff5fb9dcd5f407824667cb30e2b592d980`. Two builds reproduce system_b `0efd2006a2569e1ddc4350aa18de162dfdb37d56ba3353557a5edb8b6771fffa`, sparse `160ce0055b33517db545e0c653d456b313f92c4449d0d22d9df56ccb50806362`, and raw super `98224839358fab946f5f0b31d8704f6895ead7b416044bb5ba12360a31daa912`. After the exact phrase, guarded fastboot proved slot b/unlocked/non-userspace, wrote all 9 sparse chunks, erased `misc`, rebooted, and returned `PASS_FLASH_V0KG2_TORCH_OBSERVER_NULL_GUARD`. Final `PASS_READ_ONLY_V0KG2_TORCH_OBSERVER_NULL_GUARD` proves boot complete on `_b`, root uid 0, SELinux Enforcing, Smartisax HOME, Keyguard 30/11 with `android.uid.system/1000`, matching behavior APK, unchanged held-stock hash `a6d0763133926055d3703f4e9fcb7a2a0b7e73c88486e53e5f564bf906d7e051`, original Smartisan certificate, and clean PM/Keyguard crash gates. Functional result is `PASS_FUNCTIONAL_ACCEPTANCE_V0KG2_TORCH_OBSERVER_NULL_GUARD_WITH_NO_CONFIGURED_CREDENTIALS`: Smartisax Dock and screen-off OEM squeeze torch cycles pass, 3/3 sleep/wake cycles restore Smartisax HOME, Keyguard PID stays 2347, and observer NPE, Keyguard fatal/death/ANR, and PM Keyguard failure counts are zero. Screen-on OEM squeeze is `NOT_CLAIMED` because current uncredentialed Keyguard policy rejects that action; `CredentialType: None`, fingerprint count 0, and `faceid_enable=0`, so no PIN/fingerprint/face unlock is claimed or created. Normal accepted torch paths did not write `torch_state`; they are not misrepresented as a direct settings-observer trigger. Evidence: `hard-rom/inspect/v0.kg2-torch-observer-null-guard/preflight-v0.kg2-torch-observer-null-guard-20260719-145649.txt`, `hard-rom/inspect/v0.kg2-torch-observer-null-guard/flash-v0.kg2-torch-observer-null-guard-20260719-145802.txt`, `hard-rom/inspect/v0.kg2-torch-observer-null-guard/verify-v0.kg2-torch-observer-null-guard-device-read-only-20260719-152247.txt`, and `hard-rom/inspect/v0.kg2-torch-observer-null-guard/functional-acceptance-v0.kg2-torch-observer-null-guard-20260719-152330.txt`. The separate media quarantine result is recorded immediately below; no media restoration occurred.

v0.sidebar-kotlin-rewrite: previous physical B-slot Kotlin/functional-core replacement candidate for `com.smartisanos.sidebar` on the accepted kg2 source pair. Ten JVM test classes/28 tests pass; the OEM carrier changes only `classes.dex`, retains all 31 manifest component classes, and keeps compile-only Smartisan ABI declarations out of the production dex. The first same-size write failed safely because kg2 ext4 has 156 free blocks plus shared extents; the corrected build grows system_b by 64 MiB and leaves 14,992 free blocks. APK/system/sparse hashes are `9dc5cf393e3985dd5f5c2b87e72f658229a6efac628192a5e44d9cb23e12969d`, `92cbb921aa6880a07cacb91d8fce296a803e64ecce7f6c3f829b5b09e060d9c8`, and `7c3aa9b707bf5cbf8f9716c998052e060e5d1034350fbfa69a6b8af4e1800eef`. Offline/build results remain PASS. After the exact phrase, connected preflight passed; guarded fastboot wrote 9/9 sparse chunks, erased `misc`, and rebooted; boot wait returned `1|_b|stopped|orange`. `PASS_READ_ONLY_SIDEBAR_KOTLIN_REWRITE` proves root/SELinux/Launcher/Keyguard, exact device APK hash, `android.uid.system/1000`, PID 3288, system_server service binding, all four providers, all four Sidebar windows, settings and explicit activity resolution. `PASS_POST_FLASH_HEALTH_SIDEBAR_KOTLIN_REWRITE` proves the PID stayed stable, the framework bind marker exists, and target fatal/ABI marker count is zero. The copied 4,096-byte OEM v2/v3 block remains invalid under standard content-integrity verification, but the real boot PackageManager scan accepted it. Its first manual interaction gate later failed because eager accessibility state rejected all entry requests; `.1` now supersedes it as the physical image. Details: `docs/research/sidebar-kotlin-rewrite-feasibility.md`.

v0.sidebar-kotlin-rewrite interaction correction: the first user-performed manual entry gate is now `FAIL_INTERACTION_SIDEBAR_KOTLIN_REWRITE_ACCESSIBILITY_STATE_COMPAT`, not pending. Framework reason-100 and hardware squeeze reason-104 requests reached PID 3288 and were rejected by Kotlin as `ACCESSIBILITY_ENABLED`; the squeeze log had `keyguardOn=false`. Live state has Smartisax Accessibility enabled, display magnification disabled, and touch exploration disabled. Stock initializes its accessibility blocker false and updates it only after a later enabled-service observer event, whereas the rewrite eagerly reads the already-enabled service on every request. The current image remains physically installed but is not a functional baseline. A boot-time `Framework sidebar service is unavailable` marker identified a second bounded-registration lifecycle gap. Diagnosis evidence: `hard-rom/inspect/v0.sidebar-kotlin-rewrite/diagnose-open-failure-v0.sidebar-kotlin-rewrite-20260803-160732.txt`. No settings write, process restart, reboot, or rollback was performed.

v0.sidebar-kotlin-rewrite.1: previous physical B-slot minimum compatibility repair for the `.0` interaction failure, now superseded on-device by `.2`. `SidebarState` owns the immutable observer-driven accessibility bit and `FrameworkRegistrationPolicy` is a pure bounded retry state machine; 34 JVM tests and release/R8 pass. APK/system_b/sparse hashes are `2f6039e247f86d1fc1a13cf481c8adc2122889adfc8e0b36a80edc85f581cd3f`, `95e353c241cf4f471b4ceb497953202bca698bdc862feabd4cf9ad13b708486d`, and `52d4694d5912d812935116ee13683536d64104714a21c37e06eb4452d6d5e344`. Offline, connected preflight, flash, boot, PackageManager/read-only, and unlocked basic-entry gates pass. The optional app-to-framework ServiceManager registration retry exhausts because this ROM publishes no global `sidebar` service, while the real bound framework-to-app zoom route is healthy. Result is `PASS_MANUAL_ENTRY_SIDEBAR_KOTLIN_REWRITE_1_UNLOCKED`, not full interaction or visual acceptance.

v0.sidebar-kotlin-rewrite.2: previous physical B-slot second-half app-strip candidate. It adds pure reorder and stock-compatible weights, batched sync Provider persistence, the 20-app picker limit, and enter/exit/opposite-side re-entry characterization. Eleven test classes/37 JVM tests, release/R8, carrier-only `classes.dex`, independent AVB/FEC/ext4 and nine-extent image verification, and local rollback preflight pass. APK/system_b/sparse hashes are `0d6566217c3d74239131e6844811d757827662ea917f221d93b1f9a3a49fd503`, `ff53821e7da3c3bba60222353bd3cc6968e164cf20597f80d0c0ec3c6acddced`, and `5be1000ed07277c7ab107efde706e17347b267f1093ddf6a7915f10a2df6b523`. Connected preflight, exact-confirmed B-slot flash, boot, PackageManager/read-only, and short process-health gates pass. The live APK ran as PID 3326/UID 1000 with system_server binding, four providers/windows, and zero target crash/ANR or ABI markers. Manual drag/reopen changed the first four apps from APatch/FileManager/Security/Music to APatch/Music/Security/FileManager; the 14 active rows persisted unique contiguous weights 13..0. Right entry/exit/re-entry and reorder persistence pass. A real framework left-corner reason-100 gesture then produced type 1 and exact `0.7472`/`273.024,591.552` bottom-right-aligned left geometry, so opposite-side propagation also passes. The previous type-2-only observation was the stock fixed-right squeeze path, not mode loss. The optional global-ServiceManager registration still exhausts because the target service is absent to shell/root. The `.2` sparse body was deleted with explicit confirmation on 2026-08-03 to make room for `.5`; its hashes, manifests, and evidence remain.

v0.sidebar-kotlin-rewrite.3: previous physical visual-restoration candidate. Its package/window and left/right structure gates pass, but pixel comparison scoped-failed because its top colors were `#171717/#2f2f2f` instead of `#000000/#1a1a1a`, its strip was 5 px low, and it derived 268 px/5 px task geometry instead of the OEM 267 px/6 px contract. Sparse hash is `9376a83f033d9afc2d566fa1ece62c3e0ad1b3f9970d1791835f535a11584806`.

v0.sidebar-kotlin-rewrite.4: previous physical B-slot image. It restores the black top root, retained 5 px bottom padding, and 267x579 px task cells with 6 px structural spacing. APK/system_b/sparse hashes are `c499ae8ab90b5797b90e434c64608dd84e592919b7722809fb71f4d4a8db66ac`, `377f4b943ab84d57b0b46cc99cb8d9a50c230c9f05b7a3db5f6e9db9ca4c3c3a`, and `e2c4f0e111800b713543da1b3bd23983e9dca575306eb16e7e3333eb5d42974a`. Connected preflight, guarded 9/9 flash, boot, exact PackageManager/UID/Binder/Provider/window verification, and 10-second process health pass. The user interaction review rejected 1:1 parity: task-cell gaps rendered as dark seams, app-strip icon visual gaps were too small, and pin/recent/dictionary were nonfunctional. `.5` now supersedes it on-device.

v0.sidebar-kotlin-rewrite.5: previous physical B-slot focused repair, superseded first by `v0.sidebar-oem-restore`, then rejected `.0`, and now on-device by `v0.sidebar-top-music.1`. It preserves the Kotlin reducer, accessibility compatibility, registration policy, app-order persistence, selection policy, and gesture type path. Pure `AppStripVisualPolicy` restores the stock 45dp slot/41dp frame/about-32dp content ratio; pure `TopToolPolicy` and `DictionaryResultPolicy` drive thin OEM adapters for pin Provider, recent-photo toggle, and dictionary WindowManager/result behavior; the side underlay uses retained `task_view_bg` so the real 6 px structural spacing no longer exposes fixed dark seams. Fifteen test classes/47 JVM tests, release/R8, classes.dex-only carrier, AVB/FEC/ext4, all nine logical extents, and local flash-readiness pass. APK/system_b/sparse hashes are `54399ae9e132f16a1e3b380be78009d9e4d924073eab4d53429f3a0b30d69657`, `e1cc0458ef7bc7be65bdd21d95d258d88f090f985615646fffb58062e9b1e21d`, and `ddd55d57bc91c656d4ca0ca46560aab30181e588cf2d485273e96e276731c129`. Exact-confirmed connected preflight proved live `_b`/root/Enforcing state; fastboot proved `b/yes/no`, wrote 9/9 chunks in 233.920 seconds, erased `misc`, and rebooted to `1|_b|stopped|orange`. The first device verifier ran while SidebarService was only about two seconds old and saw only top/content windows; a delayed rerun at about eleven seconds saw all four windows and returned `PASS_READ_ONLY_SIDEBAR_KOTLIN_REWRITE_5`. The exact APK ran as UID 1000/PID 3277 with PackageManager signing v3, system_server binding, four Providers/windows, Launcher focus, and Keyguard hidden. The health gate kept PID 3277 stable with zero target crash/ANR and ABI errors and returned `PASS_POST_FLASH_HEALTH_SIDEBAR_KOTLIN_REWRITE_5_WITH_OPTIONAL_REGISTRATION_EXHAUSTED`. The user rejected its visual/tool behavior and selected the OEM restore. Its sparse body was later hash-checked and explicitly deleted to make room for top music; source, scripts, manifests, hashes, and reports remain.

Latest rollback note: after rejecting `v0.media1-qcom-extractor-fallback`, the user supplied a new exact rollback phrase. Fresh preflight passed, all nine sparse chunks wrote, `misc` erased, boot completed on `_b`, and the latest Keyguard verifier returned `PASS_READ_ONLY_V0KG2_TORCH_OBSERVER_NULL_GUARD`. Reports: `hard-rom/inspect/v0.kg2-torch-observer-null-guard/preflight-v0.kg2-torch-observer-null-guard-rollback-confirmed-20260719-174639.txt`, `flash-v0.kg2-torch-observer-null-guard-20260719-174745.txt`, and `verify-v0.kg2-torch-observer-null-guard-device-read-only-20260719-175250.txt`. The later media1 entry remains a rejected historical experiment, not the current physical image; `IMG_1107.MOV` still has not been restored.

media-quarantine-img1107: live file-isolation gate accepted without a ROM flash. After the exact phrase, the source `/sdcard/Download/QuarkDownloads/IMG_1107.MOV` matched 4,918,342 bytes and SHA-256 `26668edca701334403dc19f377d811e8b2e4e4e1d375e8275635de8f6a667f7d`. The guarded helper copied through a temporary file, verified it, atomically installed `/data/system/smartisax-media-quarantine/IMG_1107.MOV`, and verified the final file before removing only the shared-storage source path. The backup is root:root mode 0600 with `u:object_r:system_data_file:s0`, preserves the original mtime, and retains the same size/hash. Both `/sdcard` and `/storage/emulated/0` source aliases plus the temporary path are absent. `media.extractor`, `media.codec`, `media.swcodec`, and `mediaserver` PIDs remained 1205/1263/1294/9537 through the immediate and delayed checks, and the isolation log window has no matching media crash/tombstone marker. Result is `PASS_QUARANTINE_IMG1107`; evidence is `hard-rom/inspect/media-quarantine-img1107/quarantine-img1107-20260719-160032.txt`. Restoring the file remains separately gated by `确认临时恢复 IMG_1107.MOV 进行媒体解析测试`.

v0.media1-qcom-extractor-fallback: rejected historical B-slot experiment, no longer the current physical image. After exact confirmation, candidate sparse `ba8e92b30ed2176bc397edab9a43ce02c8a64863d66ecf9bc8c9a1288b8e2906` wrote all nine fastboot chunks, `misc` was erased, reboot completed on `_b`, and the helper returned `PASS_FLASH_V0MEDIA1_QCOM_EXTRACTOR_FALLBACK`. Corrected read-only verification proves root/SELinux/Launcher/Keyguard, exact held QCOM and lite library paths/inodes/hashes, protected MOV identity, four media service PIDs, and a clean crash window. The mandatory fixed-format corpus rejects the candidate: stock `guide_window.mp4` (H.264/AAC, SHA-256 `89ad7b03b10b06642942062a63b629a905923f33c8fa45ca49e353d14bec54b7`) opened in VideoPlayer, but logs show `MediaExtractorFactory::Create (null)`, `cannot create extractor`, and player error `what: 1`; no recent MP4 extractor was recorded. PIDs stayed media.extractor 1329, media.codec 1336, media.swcodec 1352, mediaserver 1331, and no fatal/tombstone/Scudo marker appeared. The temporary safe corpus and temporary VideoPlayer storage permissions were restored/removed, and `IMG_1107.MOV` was neither restored nor opened. Failure evidence is `hard-rom/inspect/v0.media1-qcom-extractor-fallback/verify-v0.media1-qcom-extractor-fallback-format-corpus-20260719-173119.txt` plus `verify-v0.media1-qcom-extractor-fallback-format-corpus-failure-log-20260719-173119.txt`; final read-only evidence is `verify-v0.media1-qcom-extractor-fallback-device-read-only-20260719-173229.txt`. A newly confirmed rollback then restored accepted sparse `160ce0055b33517db545e0c653d456b313f92c4449d0d22d9df56ccb50806362`; the post-media1 diagnosis below records the resulting stock-QCOM HEIF crash evidence.

post-media1 rollback media diagnosis: restoring the accepted Keyguard image also restored the public QCOM extractor paths and original hashes. The boot MediaProvider mount scan then produced 16 mediaserver Scudo/SIGABRT crashes from 17:53:08 through 17:54:48. The last FFmpegIO offsets before those crashes contain exactly four byte sizes, each occurring in four crashes, and a read-only filesystem search uniquely maps them to `/storage/emulated/0/DCIM/Camera/IMG_1671.HEIC` (1,039,836 bytes, SHA-256 `b7fe66a0...a1ad`), `IMG_5615.HEIC` (511,339, `a29e07bd...cf3`), `IMG_5617.HEIC` (1,453,709, `ce77381e...2d0`), and `IMG_5618.HEIC` (1,345,326, `a1ee8b71...7ab8`). MediaProvider completed 7,581 items at 17:54:58; mediaserver 6652 and media.extractor/media.codec/media.swcodec 1246/1263/1283 then remained stable through 17:58 with no later fatal/Scudo. The `IMG_1107.MOV` quarantine identity remains exact but is not sufficient to prevent this HEIF crash class. No new isolation or other device write is authorized. Evidence: `hard-rom/inspect/v0.kg2-torch-observer-null-guard/media-crash-after-media1-rollback-diagnosis-20260719-175800.txt`.

media-quarantine-img1107 historical delayed read-only result: `PASS_READ_ONLY_MEDIA_QUARANTINE_IMG1107` in `hard-rom/inspect/media-quarantine-img1107/verify-media-quarantine-img1107-device-read-only-20260719-160430.txt`; it re-proves current `_b` boot/root/SELinux state, both source aliases absent, temp absent, protected backup identity/metadata, unchanged four media PIDs, and zero matching crash-window entries without mutating the phone.

v0.agent0.16.1-portal-stop-status: current live flashed/read-only and Stage 1 accepted Smartisax line, rebuilt from the last accepted v0.agent0.15 image. It carries the v0.agent0.16 lifecycle-driven domain refresh, running-only Agent/Portal polling, rAF-batched Dock drag, drag/fullscreen solid backgrounds, complete brightness labels, and removal of Smartisax `torch_state` writes, then corrects normal `DevicePortalService.stopPortal()` classification from `PortalSnapshot.stopped("stopped")` to `PortalSnapshot.stopped("")`. Smartisax is v0.7.18/versionCode 69. APK hash is `328ba67a238131bb22fa01521206df589fd86459e976735214b3b3e6ddd488a2`, system_b hash is `177213addb030991a199cc1e1a3e143bc908c842aec8ac3dcfc478bd3ef71902`, and sparse hash is `cd917ecce2f03a453f963d35ddaff03a79497e0e226bae7a736473a8625c4d74`. Build/layout/offline results are `PASS_BUILD_V0AGENT0161_PORTAL_STOP_STATUS`, `PASS_LAYOUT_V0AGENT0161_PORTAL_STOP_STATUS`, and `PASS_OFFLINE_IMAGE_V0AGENT0161_PORTAL_STOP_STATUS`. After exact confirmation, preflight passed, fastboot proved slot b/unlocked/non-userspace, all 9 sparse chunks wrote successfully, `misc` erased, and reboot returned `PASS_FLASH_V0AGENT0161_PORTAL_STOP_STATUS`. Repeated read-only verification returned `PASS_READ_ONLY_V0AGENT0161_PORTAL_STOP_STATUS` with boot_completed=1, slot `_b`, root uid 0, SELinux Enforcing, Launcher/Keyguard normal, package 0.7.18/69, matching APK hash and signer. Live acceptance: Portal became Running and served HTTP 200, then normal Disable rendered `Stopped` plus `ERROR=-` within 2.5 seconds and removed the service while Auto Start stayed Off; Mock Agent rendered Complete and its test provider/goal were restored to Auto/blank; returning from Settings refocused Shell in 0.626 seconds; 20 Dock drags completed with max `slow_issue_draw_command` 144.235 ms, zero records >=250 ms or >=1 s, and no fatal/ANR/Keyguard NPE/Scudo. At live 432 CSS px, `Brightness` and `Auto Brightness` are complete; 360/412 remain offline layout evidence because live density mutation was not separately authorized. Evidence: `hard-rom/inspect/v0.agent0.16.1-portal-stop-status/flash-v0.agent0.16.1-portal-stop-status-20260718-202334.txt`, `hard-rom/inspect/v0.agent0.16.1-portal-stop-status/boot-wait-v0.agent0.16.1-portal-stop-status-20260718-202334.txt`, `hard-rom/inspect/v0.agent0.16.1-portal-stop-status/verify-v0.agent0.16.1-portal-stop-status-device-read-only-20260718-204511.txt`, and `hard-rom/inspect/v0.agent0.16.1-portal-stop-status/live-acceptance-summary-20260718-2041.txt`.

v0.agent0.15-lock-screen-restore: previous live accepted Smartisax lock-screen restore line on top of flashed/read-only v0.agent0.14. It updates Smartisax to v0.7.16/versionCode 67, removes ShellActivity's unconditional `FLAG_KEEP_SCREEN_ON`/`FLAG_TURN_SCREEN_ON`/`setTurnScreenOn(true)` behavior so the Home shell no longer fights normal lock/sleep, narrows Portal display wake reporting to the real WebRTC session wake lock, and schedules Dock `一键锁屏` through the stock Smartisan `PowerManager.goToSleep(..., 8, 0)` path with power-key fallback only on native failure (`input keyevent 26`). Smartisax APK hash is `3ea6ad103e9ac48f38d9305a40e5566d223ed245df5e175943b323041f29c515`, system_b hash is `64e2ffe273caa585e1c8713a4f028f3d9976ce9224b0ed2340797fe7538acfc9`, and sparse hash is `5c4500fb5c95092887b5621a451f0f6277902b64ad416d1474f6f5106f349649`. Build result is `PASS_BUILD_V0AGENT015_LOCK_SCREEN_RESTORE`; offline result is `PASS_OFFLINE_IMAGE_V0AGENT015_LOCK_SCREEN_RESTORE` with `lock_screen_restore_semantics=ok`, `lock_screen_scheduled`, `goToSleep`, `input keyevent 26`, and negative checks for `setTurnScreenOn` plus the removed `keepShellVisibleDuringPortal` helper. Preflight passed, then after exact confirmation `确认刷入 v0.agent0.15-lock-screen-restore B 槽` the flash wrote 9/9 sparse chunks, erased `misc`, rebooted, and returned `PASS_FLASH_V0AGENT015_LOCK_SCREEN_RESTORE`; read-only device verification returned `PASS_READ_ONLY_V0AGENT015_LOCK_SCREEN_RESTORE` with boot_completed=1, slot `_b`, bootanim stopped, verified boot orange, root uid 0, SELinux Enforcing, active package path `/system/priv-app/SmartisaxShell/SmartisaxShell.apk`, package version `0.7.16/67`, and matching device APK hash. Post-flash display probes show the restored behavior: the device can enter `mWakefulness=Asleep` with `Display Power: state=OFF` and `mStayOnAlltimeSetting=0`, then wake back to `mWakefulness=Awake` / `Display Power: state=ON` with Smartisax Shell focused. Evidence: `hard-rom/inspect/v0.agent0.15-lock-screen-restore/build-v0.agent0.15-lock-screen-restore-20260707-155223.txt`, `hard-rom/inspect/v0.agent0.15-lock-screen-restore/verify-v0.agent0.15-lock-screen-restore-offline-image-20260707-155838.txt`, `hard-rom/inspect/v0.agent0.15-lock-screen-restore/flash-v0.agent0.15-lock-screen-restore-20260707-160558.txt`, `hard-rom/inspect/v0.agent0.15-lock-screen-restore/boot-wait-v0.agent0.15-lock-screen-restore-20260707-160558.txt`, `hard-rom/inspect/v0.agent0.15-lock-screen-restore/verify-v0.agent0.15-lock-screen-restore-device-read-only-20260707-161109.txt`, `hard-rom/inspect/v0.agent0.15-lock-screen-restore/lock-screen-functional-state-20260707-161213.txt`, and `hard-rom/inspect/v0.agent0.15-lock-screen-restore/post-lock-wakeup-state-20260707-161234.txt`.

v0.agent0.14-dock-quick-toggles-scroll: previous live flashed/read-only Smartisax Dock quick-toggle repair line on top of flashed/read-only v0.agent0.13. It updates Smartisax to v0.7.15/versionCode 66 and keeps the native Dock quick-controls section for the current Smartisan quick switch surface plus brightness slider: Wi-Fi, mobile data, Bluetooth, location, auto brightness, keep screen on, protect eyes, reading mode, hotspot, wireless TNT, auto rotate, DND, power save, vibrate, mute, flashlight, airplane, record screen, screenshot, and lock screen. It preserves the v0.13 native bridge behavior, then repairs the live half-height Dock reachability issue by increasing the half snap height, compacting quick toggle tiles, adding `touch-action: pan-y` and `-webkit-overflow-scrolling: touch`, and adding an Android `touchstart`/`touchmove` fallback for Dock handle expansion. Smartisax APK hash is `077fb0319ef45696ad30e9a12c63d4cb13ed7c5571b698ad9f7976fa2efabca4`, system_b hash is `3e95b1ebca9b00a33dfae2dd25f5768a30ce4d36e2b5c0d866a7fa9af7b0a749`, and sparse hash is `27873bb6a989371189e76cb73802b599fcf8431c2110565c7157488292f33d2c`. Build result is `PASS_BUILD_V0AGENT014_DOCK_QUICK_TOGGLES_SCROLL`; offline result is `PASS_OFFLINE_IMAGE_V0AGENT014_DOCK_QUICK_TOGGLES_SCROLL` with all 20 quick-toggle keys checked in both Dock JS and native smali plus per-switch native action markers; flash result is `PASS_FLASH_V0AGENT014_DOCK_QUICK_TOGGLES_SCROLL`; read-only result is `PASS_READ_ONLY_V0AGENT014_DOCK_QUICK_TOGGLES_SCROLL`. Post-flash proof: boot_completed=1, slot `_b`, bootanim stopped, verified boot orange, root available, SELinux Enforcing, package versionName `0.7.15`/versionCode `66`, active package path `/system/priv-app/SmartisaxShell/SmartisaxShell.apk`, device APK hash matches, current focus `com.smartisax.browser/.ShellActivity`, display ON, and `isKeyguardShowing=false`. UI screenshots prove the half-height Dock shows the quick switch section and 16 controls, and handle expansion shows all 20 controls including `飞行模式`, `录屏模式`, `屏幕截图`, and `一键锁屏` before the following `界面` settings section. Evidence: `hard-rom/inspect/v0.agent0.14-dock-quick-toggles-scroll/build-v0.agent0.14-dock-quick-toggles-scroll-20260707-143935.txt`, `hard-rom/inspect/v0.agent0.14-dock-quick-toggles-scroll/verify-v0.agent0.14-dock-quick-toggles-scroll-offline-image-20260707-145309.txt`, `hard-rom/inspect/v0.agent0.14-dock-quick-toggles-scroll/preflight-v0.agent0.14-dock-quick-toggles-scroll-20260707-145350.txt`, `hard-rom/inspect/v0.agent0.14-dock-quick-toggles-scroll/flash-v0.agent0.14-dock-quick-toggles-scroll-20260707-145552.txt`, `hard-rom/inspect/v0.agent0.14-dock-quick-toggles-scroll/boot-wait-v0.agent0.14-dock-quick-toggles-scroll-20260707-145552.txt`, `hard-rom/inspect/v0.agent0.14-dock-quick-toggles-scroll/verify-v0.agent0.14-dock-quick-toggles-scroll-device-read-only-20260707-150102.txt`, `hard-rom/inspect/v0.agent0.14-dock-quick-toggles-scroll/post-flash-screen-20260707-150123.png`, and `hard-rom/inspect/v0.agent0.14-dock-quick-toggles-scroll/post-flash-dock-handle-expand-20260707-150154.png`.

v0.agent0.13-dock-quick-toggles: previous flashed/read-only Smartisax Dock quick-toggle line on top of live/read-only v0.agent0.12, but not accepted for final UX because the half-height Dock grid did not scroll/expand under ADB touch verification. It updates Smartisax to v0.7.14/versionCode 65 and adds the native Dock quick-controls bridge and UI for the same 20 quick switches plus brightness. Smartisax APK hash is `1f80d9ae03982d7b3cc76207cb2711ed5569955c1ec649965acb995d20c1551f`, system_b hash is `63f4d002432ae8ac568814c2cd9213b9fb2a0f96f9775b0453f4d445a5793ae2`, and sparse hash is `7c7e6c8bdedc57174c43fe9078cf242119d50ab85c23cedcf700839777fb2f98`. Build result is `PASS_BUILD_V0AGENT013_DOCK_QUICK_TOGGLES`; offline result is `PASS_OFFLINE_IMAGE_V0AGENT013_DOCK_QUICK_TOGGLES`; flash result is `PASS_FLASH_V0AGENT013_DOCK_QUICK_TOGGLES`; read-only result is `PASS_READ_ONLY_V0AGENT013_DOCK_QUICK_TOGGLES`. Post-flash proof: boot_completed=1, slot `_b`, bootanim stopped, verified boot orange, root available, SELinux Enforcing, package versionName `0.7.14`/versionCode `65`, active package path `/system/priv-app/SmartisaxShell/SmartisaxShell.apk`, device APK hash matches, current focus `com.smartisax.browser/.ShellActivity`, display ON, and `isKeyguardShowing=false`. UI screenshots show the quick switch section and first rows, but later rows remained visually cut off in the half-height Dock, motivating v0.agent0.14. Evidence: `hard-rom/inspect/v0.agent0.13-dock-quick-toggles/flash-v0.agent0.13-dock-quick-toggles-20260707-142825.txt`, `hard-rom/inspect/v0.agent0.13-dock-quick-toggles/verify-v0.agent0.13-dock-quick-toggles-device-read-only-20260707-143334.txt`, `hard-rom/inspect/v0.agent0.13-dock-quick-toggles/post-flash-screen-20260707-143403.png`, and `hard-rom/inspect/v0.agent0.13-dock-quick-toggles/post-flash-dock-grid-scroll-20260707-143455.png`.

v0.agent0.12-dock-settings-polish: previous flashed/read-only Smartisax dock/settings line on top of live/read-only v0.agent0.11. It updates Smartisax to v0.7.13/versionCode 64 and ships Agent/Portal folded into Settings, removes the separate Agent/Portal dock pages, adds recenter icon state, and polishes collapsed/realtime/fullscreen dock behavior while preserving MapLibre home, Native heading, Agent/Portal/Wireless ADB, and the v0.8 Sidebar app-node patch. Smartisax APK hash is `e89a2b58017493822bd2e0ef8e5b398bd26a407666e4eaf92acbe38926a15d91`, system_b hash is `3f276839875ab07eae35d1b0de9af440d33d4db104ad480e094217b37378ae77`, and sparse hash is `d25e67eb19cfc775b0083d315706ad95610d5b1c679a3a20f1fb4b4eb9d59066`. Build result is `PASS_BUILD_V0AGENT012_DOCK_SETTINGS_POLISH`; offline result is `PASS_OFFLINE_IMAGE_V0AGENT012_DOCK_SETTINGS_POLISH`; flash result is `PASS_FLASH_V0AGENT012_DOCK_SETTINGS_POLISH`; read-only result is `PASS_READ_ONLY_V0AGENT012_DOCK_SETTINGS_POLISH`. Post-flash proof: boot_completed=1, slot `_b`, bootanim stopped, verified boot orange, root available, SELinux Enforcing, package versionName `0.7.13`/versionCode `64`, active package path `/system/priv-app/SmartisaxShell/SmartisaxShell.apk`, device Smartisax APK hash matches, current focus `com.smartisax.browser/.ShellActivity`, and `isKeyguardShowing=false`. Evidence: `hard-rom/inspect/v0.agent0.12-dock-settings-polish/build-v0.agent0.12-dock-settings-polish-20260707-011436.txt`, `hard-rom/inspect/v0.agent0.12-dock-settings-polish/verify-v0.agent0.12-dock-settings-polish-offline-image-20260707-012056.txt`, `hard-rom/inspect/v0.agent0.12-dock-settings-polish/flash-v0.agent0.12-dock-settings-polish-20260707-130530.txt`, `hard-rom/inspect/v0.agent0.12-dock-settings-polish/boot-wait-v0.agent0.12-dock-settings-polish-20260707-130530.txt`, `hard-rom/inspect/v0.agent0.12-dock-settings-polish/verify-v0.agent0.12-dock-settings-polish-device-read-only-20260707-131041.txt`, and `hard-rom/inspect/v0.agent0.12-dock-settings-polish/post-flash-window-package-20260707-131111.txt`.

v0.agent0.11-map-home-native-heading: previous live flashed/read-only Smartisax map-home line on top of live/read-only v0.agent0.10. It updates Smartisax to v0.7.12/versionCode 63 and ships the MapLibre WebView map home, LiveSystem-style command dock, vendored MapLibre assets, and Native SensorManager heading bridge while preserving Agent/Portal/Wireless ADB plus the v0.8 Sidebar app-node patch. Smartisax APK hash is `d521af41fc24822ec089585095744821a4b8755c4eb5cfed24873cb133f952f3`, system_b hash is `6d8e1e52522b4cb3f393b0f3d596e8acf4573096ef8e4b1c3127ea134e051873`, and sparse hash is `3c41951b595adc53e457be2d55eacc512dffaa49aded058362302745ba2083c4`. Build result is `PASS_BUILD_V0AGENT011_MAP_HOME_NATIVE_HEADING`; offline result is `PASS_OFFLINE_IMAGE_V0AGENT011_MAP_HOME_NATIVE_HEADING`; flash result is `PASS_FLASH_V0AGENT011_MAP_HOME_NATIVE_HEADING`; read-only result is `PASS_READ_ONLY_V0AGENT011_MAP_HOME_NATIVE_HEADING`. Post-flash proof: boot_completed=1, slot `_b`, bootanim stopped, verified boot orange, root available, SELinux Enforcing, package versionName `0.7.12`/versionCode `63`, active package path `/system/priv-app/SmartisaxShell/SmartisaxShell.apk`, device Smartisax APK hash matches, current focus `com.smartisax.browser/.ShellActivity`, and `isKeyguardShowing=false`. Evidence: `hard-rom/inspect/v0.agent0.11-map-home-native-heading/build-v0.agent0.11-map-home-native-heading-20260706-233050.txt`, `hard-rom/inspect/v0.agent0.11-map-home-native-heading/verify-v0.agent0.11-map-home-native-heading-offline-image-20260706-233811.txt`, `hard-rom/inspect/v0.agent0.11-map-home-native-heading/flash-v0.agent0.11-map-home-native-heading-20260706-234232.txt`, `hard-rom/inspect/v0.agent0.11-map-home-native-heading/boot-wait-v0.agent0.11-map-home-native-heading-20260706-234232.txt`, `hard-rom/inspect/v0.agent0.11-map-home-native-heading/verify-v0.agent0.11-map-home-native-heading-device-read-only-20260706-234742.txt`, and `hard-rom/inspect/v0.agent0.11-map-home-native-heading/post-flash-window-package-20260706-234742.txt`.

v0.agent0.10-finish-target-verify: previous live flashed/read-only Agent line on top of live/read-only v0.agent0.9. It updates Smartisax to v0.7.10/versionCode 61 and makes `finish` verification target-aware for Settings-open goals: foreground package `com.android.settings`, a Settings Accessibility window/title, or an actual Accessibility node whose package is `com.android.settings` can satisfy completion. It preserves worker reconciliation, `accessibilityTargets`, `click_node`, the v0.8 Sidebar app-node patch, Portal `/api/agent/status`, and the no-HTTP-input boundary. Smartisax APK hash is `eba484b5ab51ceb08e2afe8413e3bbd6339fde91782540cd4fbc9512687cff37`, Sidebar APK hash remains `2ceb4dca8d6e9b2c709cf19064b064d3376e24a12190592ca3cf969cdf6206af`, system_b hash is `79508a660d2b412fba6eb94582f11aba4947ce4e2fa85e500d33742eb2ad2ca0`, and sparse hash is `66ce7c3013138f05e7789d851ebadd8f5cb686b208084331270b11e82df0d8bc`. Build result is `PASS_BUILD_V0AGENT010_FINISH_TARGET_VERIFY`; offline result is `PASS_OFFLINE_IMAGE_V0AGENT010_FINISH_TARGET_VERIFY` with `PASS_AGENT0_OFFLINE_TESTS`, `sidebar_agent_onestep_a11y_nodes=ok`, and `agent010_extra_offline_checks=ok`; flash result is `PASS_FLASH_V0AGENT010_FINISH_TARGET_VERIFY`; read-only result is `PASS_READ_ONLY_V0AGENT010_FINISH_TARGET_VERIFY`. Post-flash proof: boot_completed=1, slot `_b`, bootanim stopped, verified boot orange, root available, SELinux Enforcing, package versionName `0.7.10`/versionCode `61`, device Smartisax APK hash matches, and system WebRTC libs match. The first post-flash Settings diagnostic paused before any model action with `provider_network_dns_unavailable`; after Wi-Fi/default-network recovery, MiMo reached planning normally. The first network-restored rerun returned `one_step(enter)` but paused at `one_step_enter_not_visible` because Sidebar logged `request zoom failed cause keyguard showing`. After UI normalization (wake/dismiss keyguard, HOME, force One Step exit, relaunch Shell), the same Settings goal completed in 4/5 steps: One Step became visible, Settings was foreground by 10s, `A11y Targets` reported `13 One Step apps / 1 Settings`, transcript included `click_node(ncd691c1cce) 100%` with `accessibility: ok`, and `finish 100%` ended state `complete` once foreground/Accessibility evidence proved Settings was visible. Evidence: `hard-rom/inspect/v0.agent0.10-finish-target-verify/build-v0.agent0.10-finish-target-verify-20260701-203435.txt`, `hard-rom/inspect/v0.agent0.10-finish-target-verify/verify-v0.agent0.10-finish-target-verify-offline-image-20260701-204145.txt`, `hard-rom/inspect/v0.agent0.10-finish-target-verify/preflight-v0.agent0.10-finish-target-verify-20260701-204456.txt`, `hard-rom/inspect/v0.agent0.10-finish-target-verify/flash-v0.agent0.10-finish-target-verify-20260702-140853.txt`, `hard-rom/inspect/v0.agent0.10-finish-target-verify/verify-v0.agent0.10-finish-target-verify-device-read-only-20260702-141359.txt`, `hard-rom/inspect/v0.agent0.10-finish-target-verify/settings-task-20260702-141444/report.md`, and `hard-rom/inspect/v0.agent0.10-finish-target-verify/settings-task-rerun-20260702-142354/report.md`. Next gate: add Shell Agent panel auto-refresh for running transcript/status and add One Step keyguard/readiness preflight before `one_step enter`; Portal WebRTC regression remains a separate follow-up after explicit Portal enable/pairing.

Latest 6g smoke attempts: pairing codes `<REDACTED_PAIRING_CODE>` and `<REDACTED_PAIRING_CODE>` on 2026-06-30 are consumed, but produced only `CONTROL_FAIL` evidence. `<REDACTED_PAIRING_CODE>` could not create/attach a Codex in-app-browser tab for the generated local receiver page. `<REDACTED_PAIRING_CODE>` used manual-open fallback after the user opened the in-app browser, generated receiver URLs `http://127.0.0.1:60826/` for 1080/60 and `http://127.0.0.1:60958/` for 1080/90, but both profiles timed out after `180000ms` without a WebRTC answer. Pair/config/probe and runtime config passed; no decoded frames, RVFC, DataChannel ack, or T2P sample was produced, so neither attempt is a 6g performance result. Evidence is under `hard-rom/inspect/v0.portal6g-rvfc-media-tail/portal-rvfc-media-tail-smoke-iab-<REDACTED_PAIRING_CODE>/` and `hard-rom/inspect/v0.portal6g-rvfc-media-tail/portal-rvfc-media-tail-smoke-iab-<REDACTED_PAIRING_CODE>/`.

Direct 6g Portal diagnostic: reusing the already paired Codex in-app browser tab at `http://<DEVICE_LAN_IP>:<PORT>/` worked. A simplified no-pixel-T2P run connected both profiles with H264 1080x2340, packetLossDelta 0, open input/move DataChannels, and complete down/move/up acks. 1080/60 decoded at 55.66fps with RVFC 44.43fps and 61 RVFC gaps over 34ms; 1080/90 decoded at 57.36fps with RVFC 43.48fps and 83 gaps over 34ms. RAF stayed clean near 59.7fps with 0 gaps. Pixel T2P was intentionally disabled after a first marker-pixel probe stalled under in-app-browser automation throttling, so this is diagnostic evidence, not strict acceptance. Evidence is under `hard-rom/inspect/v0.portal6g-rvfc-media-tail/portal-direct-in-app-browser-20260630-<REDACTED_PAIRING_CODE>-session/`.

Safari 6g fresh-code strict smoke with pairing code `<REDACTED_PAIRING_CODE>`: diagnostic FAIL overall because 1080/90 was visibility-contaminated, but 1080/60 is a strict Safari PASS. Preflight/config/probe passed. 1080/60 selected H264, displayed 1080x2340, decoded 3754 frames at 57.94fps, packetLossDelta 0, RVFC 56.18fps, RVFC gaps over 34ms = 6 against the <=60 gate, RAF 60.01fps with 0 gaps, T2P p50/p95/max 133/149.2/151ms, ping ack p50/p95 9/14ms, move stream PASS with 36/36 moves and 18 move acks, marker draw-sync PASS, inputFrameBoost PASS, urgent PASS, and page visibility stayed foreground with hiddenEvents 0 and blurEvents 0. 1080/90 selected H264, displayed 1080x2340, decoded 3859 frames at 59.72fps, packetLossDelta 0, T2P p50/p95/max 116/135.8/138ms, ping ack p50/p95 9/13.15ms, move stream PASS, marker draw-sync PASS, inputFrameBoost PASS, and urgent PASS, but RVFC was 38.93fps and RVFC gaps over 34ms were 163 after the receiver page entered `document.hidden=true`, `visibilityState=hidden`, and `hasFocus=false`; lifecycle events show blur at about 33315ms and visibilitychange hidden at about 33642ms. Treat 1080/90 as a Safari foreground/visibility contamination sample, not a clean 6g media failure. Evidence: `hard-rom/inspect/v0.portal6g-rvfc-media-tail/portal-rvfc-media-tail-smoke-safari-<REDACTED_PAIRING_CODE>/projection-texture-summary.md`.

WebView donor adaptation audit: enhanced offline; stock WebView and v0.31 dumped WebView PASS with adapt-in-place route, stock/v0.31 dumped WebView Trichrome bundle audit PASS_STANDALONE, BrowserChrome negative FAIL, and modern donors are now checked for Android 11 factory provider class, known WebView Application glue classes, Trichrome/static-library dependencies, multi-package bundle shape, static-library version/certDigest evidence, stale oat/vdex handling, and framework-provider-add vs adapt-in-place route. A local donor inbox scanner, dedicated Trichrome bundle gate, source/route plan, WebView integration plan generator, WebView ROM design plan generator, image-capacity gate, system_b space-source audit, super growth gate, FEC ext4-capacity baseline, and BrowserChrome stock near-noop/no-op gate are prepared. The original full M150 product_b-only image path remains blocked by product_b capacity, but v0.34 made a reviewed system_b provider-relocation candidate possible; v0.35 has now passed the read-only live PackageManager/WebViewUpdateService gate.
Browser/WebView version-gap audit: generated offline; stock BrowserChrome is app 9.0.6.4 with Chromium payload signals 90.0.4430.82/90.0.4430.210, while stock WebView is 75.0.3770.156/M75. The first real modernization route should therefore prioritize WebView Route A, adapting a standalone com.android.webview-compatible provider in place under /product/app/webview after v0.31 live proof; BrowserChrome behavior/engine replacement remains behind v0.32 live proof and a candidate diff audit
WebView framework contract audit: generated offline from framework-res, services.jar, framework.jar, SettingsSmartisan, and stock WebView. It proves the R2 framework whitelist contains only com.android.webview, Route A can avoid framework XML if the donor is adapted to com.android.webview, ROM system apps pass the signature gate, targetSdk must be >=30, versionCode is compared by /100000 cohort, WebViewLibrary metadata must point to libwebviewchromium.so, Android 11 requires WebViewChromiumFactoryProviderForR, and stock sandbox/native library counts are internally consistent. Integration and ROM design plans now treat this as a PASS gate; v0.31 live proof is also PASS. Modern source-built M150 WebView material is present, application_class is no longer a blocker, and A-SIG has offline PackageManager acceptance evidence for the stock-carrier path; image work still requires explicit ROM image acceptance and live-regression gates
WebView donor target matrix: generated offline from framework contract, donor inbox, integration plan, ROM design, and capacity evidence. It splits the practical routes into Route A1 source-built/adapted standalone com.android.webview as the preferred first target, Route A2 prebuilt standalone com.android.webview if a real donor exists, Route B com.google.android.webview via framework-provider-add, Route C Trichrome/static-library multi-package, Route D BrowserChrome as a separate browser track, and Route E native-library-only swap as rejected. The original product_b-only Route A1 layout remains capacity-blocked. v0.33 and v0.34 proved the safer capacity route by growing system_b metadata and ext4 with FEC; v0.35 uses that space for a system-provider relocation candidate instead of deleting TNT/projection or print packages. The live read-only provider gate has passed; donor-backed acceptance still needs user-facing browser/WebView/Big Bang regression testing
WebView Route A provider spec: generated offline; 17 requirements and 6 gates now define the acceptance contract for a future source-built/adapted standalone com.android.webview provider under /product/app/webview, including the same-package PackageManager signing/certificate-carrier transition gate. The spec is READY_FOR_DONOR_OR_SOURCE_BUILD_INTAKE and the target matrix now records route_a_provider_spec=RECORDED; current M150 source-built and stock-carrier candidates pass shape/design review inputs, but donor_backed_image_allowed remains false until an explicit candidate image and live proof exist
WebView Route A candidate audit: generated offline; the returned source-built M150 `SystemWebView-stock-carrier.apk` now maps to Route A as package com.android.webview, version 150.0.7871.28/787102801, donor PASS, bundle PASS_STANDALONE, and verdict CANDIDATE_SHAPE_PASS_BLOCKED_BY_LIVE. It is still not image-authorized because signing/ROM/live gates remain open
WebView source-build readiness plan: generated offline with small official metadata fetch; current Chromium Dash Android Stable is 150.0.7871.28/M150 and the Chromium tag resolves to 48db307645dcbaa0bb5ccee0cd096cf22971bb84. The plan targets source-built standalone system_webview_apk as com.android.webview on an isolated x86-64 Linux builder and records GN args and candidate intake commands. The Alibaba ECS run has returned the APK; donor_backed_image_allowed remains false because explicit ROM image acceptance and live proof are still incomplete
WebView signing transition plan: generated offline for A-SIG-01; stock /product/app/webview/webview.apk is hash-verified, has APK Sig Block 42 present at offset 141623280 with 4096 block bytes, and keytool/jarsigner read the Smartisan Android certificate. The source-built `SystemWebView.apk` and `SystemWebView-stock-carrier.apk` are recorded. The A-SIG PackageManager audit proves offline that `/product/app/webview` is scanned as a system partition and that the stock-carrier candidate exposes the stock Smartisan WebView cert through Android-style v3 cert-only parsing, while apksigner full verification fails as expected. Current verdict is A_SIG_01_OFFLINE_PM_ACCEPTANCE_RECORDED_PENDING_IMAGE_LIVE and donor_backed_image_allowed=false
WebView A-SIG PackageManager audit: generated offline; compares stock WebView, source-built M150 WebView, and `SystemWebView-stock-carrier.apk` with apksigner full verification plus Android-style v2/v3 signer parsing. Verdict is OFFLINE_SYSTEM_SCAN_CERT_ACCEPTS_STOCK_CARRIER_PENDING_LIVE: good enough for Route A1 candidate image design review, not a user-installable APK and not live acceptance
WebView Linux builder kit: generated offline and executed on an Alibaba ECS x86-64 Linux builder. The builder produced Chromium 150.0.7871.28 `SystemWebView.apk` plus provenance metadata, which was copied back into `apks/webview-donor-inbox/sourcebuilt-system-webview-150-0-7871-28/`. The kit remains useful for reproducible rebuilds, but current image authorization is blocked by explicit ROM-image acceptance/live gates, not by missing APK material
WebView GitHub builder workflow: added offline; .github/workflows/webview-source-build.yml is a manual workflow_dispatch wrapper around the Linux builder kit for a large self-hosted or GitHub larger Ubuntu runner. It first regenerates the ignored hard-rom/inspect kit on the runner, defaults to mode=preflight, calls preflight-linux-builder.sh to require Linux x86-64 plus configured disk/RAM before any Chromium fetch/build, and uploads the returned dist only in mode=build. It does not authorize donor-backed images
WebView source-built local intake: completed for Chromium 150.0.7871.28. tools/r2-webview-sourcebuilt-intake.py validated returned dist provenance, copied the source-built APK, produced `SystemWebView-stock-carrier.apk`, reran signing-shape, A-SIG PackageManager audit, original/adapted Route A audits, integration plan, ROM design plan, and target matrix, and writes hard-rom/inspect/browser-webview-sourcebuilt-intake/sourcebuilt-system-webview-150-0-7871-28/sourcebuilt-intake.{md,tsv,json}; current verdict is INTAKE_RAN_REVIEW_OUTPUTS with donor_backed_image_allowed=false
generic APK locale-prune tool: verified offline on Protips, Tier1a first batch, LiveWallpapersPicker, HTMLViewer, PrintSpooler, BasicDreams, PhotoTable, ConferenceDialer, SimAppDialog, CompanionDeviceManager, SmartisanShareBrowser, TrackerSmartisan, and CleanerSmartisan
binary APK resources.arsc locale-prune fallback: verified offline on CleanerSmartisan after apktool/aapt2 rebuild failed on Smartisan private attrs
Confdialer same-size/in-place system_ext strategy: offline-proven and used in the v0.17b system_ext_b image; not live-verified yet
framework-res locale-prune probe: APK built offline; not a ROM image
framework-smartisanos-res locale-prune probe: binary arsc prune built offline
locale-prune coverage audit: generated from static ROM inventory and current gates
language full-prune coverage audit: generated full non-English/non-Chinese resource coverage
language next-batch plan: generated P0/P1/P2/P3/P4/P5 staged package queue; v0.24 consumes the CleanerSmartisan APK-only promotion and leaves 10 small P1 candidates
language P1 source-review audit: generated manifest/source-coupling review for the remaining 10 P1 small APK-only candidates
resource-loading map: graphify/static-source model for framework/app resources, overlays, locales, and Smartisan icon redirection
system-modification playbook: reusable gates for delete, replace, resources, framework, SettingsProvider, and boot surfaces
system-modification route audit: generated change-class route matrix for current gates and red-zone surfaces
launcher entry hide audit: generated manifest-only plan for hiding selected desktop app entries while preserving features
language source coupling audit: generated from stock sources and locale-prune evidence
language prune integration map: source-backed visible-list/framework/package/live-gate route
v0.17 APK-only promotion audit: generated partition/space/replacement-risk plan for promoting APK-only candidates into ROM images
language live-state audit: latest read-only live run passed on B slot and captured current locale/package shadow baseline
dark-mode source coupling audit: generated from stock sources and v0.11 evidence
dark-mode QS strategy audit: generated from stock QS defaults and Settings/SystemUI sources
dark-mode persistence audit: generated from SettingsProvider seed/reset/restore paths and v0.11 evidence
dark-mode integration map: source-backed Settings/UiMode/SystemUI/QS editor route
dark-mode live-state audit: latest read-only live run passed and captured UiMode/QS baseline
system-modification readiness audit: generated from current offline/live evidence
```

Historical verified v0.4 result (local body permanently deleted on 2026-08-11):

```text
super sparse:
  hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img
sha256:
  313ec839f962a6ed5fddadc8c2180f40912b86da4c40f27f90bcb75e2fd4bfc5
post-flash:
  boot_completed=1, slot=_b, root available, launcher focused
```

Latest verified v0.24 result:

```text
super sparse:
  hard-rom/build/super-otatrust-v0.24-cleaner-apk-only-locale-prune-exact-current.sparse.img
sha256:
  d3adbd29931a9a64f39c4f0cf57646736305ff839ff518369b835e89d1436b4e
post-flash:
  flashed to B slot after explicit confirmation; boot_completed=1, slot=_b,
  root available, launcher focused, keyguard not showing
device verifier:
  hard-rom/inspect/v0.24-cleaner-apk-only-locale-prune/verify-v0.24-device-20260618-151156.txt
result:
  PASS: v0.24 device read-only verification
scope:
  all 11 promoted APK-only language-prune replacements match expected hashes
  on device and report shadow=no
rollback:
  v0.4 was the fast rollback at this historical checkpoint; use local `.3.3`
  now
```

Historical local large-image retention at the recorded checkpoint:

```text
current local direct flash/rollback targets:
  hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img
    cold rollback sparse image
  hard-rom/build/super-otatrust-v0.portal6g-rvfc-media-tail.sparse.img
    previous Portal media-tail line; read-only PASS and retained as Portal source/diagnostic rollback
  hard-rom/build/super-otatrust-v0.agent0.8-onestep-a11y-nodes.sparse.img
    previous Agent Sidebar app-node repair line; retained as near rollback/source
  hard-rom/build/super-otatrust-v0.agent0.9-worker-a11y-targets.sparse.img
    previous live Agent line; read-only PASS
  hard-rom/build/super-otatrust-v0.agent0.10-finish-target-verify.sparse.img
    previous Agent target-aware finish line; retained as v0.agent0.11 source/near rollback
  hard-rom/build/super-otatrust-v0.agent0.11-map-home-native-heading.sparse.img
    previous Smartisax map-home line; retained as v0.agent0.12 source/near rollback
  hard-rom/build/super-otatrust-v0.agent0.12-dock-settings-polish.sparse.img
    previous Smartisax dock/settings line; read-only PASS
  hard-rom/build/super-otatrust-v0.agent0.13-dock-quick-toggles.sparse.img
    previous Smartisax dock quick-toggles line; read-only PASS but UX follow-up needed
  hard-rom/build/super-otatrust-v0.agent0.14-dock-quick-toggles-scroll.sparse.img
    previous Smartisax dock quick-toggles scroll repair line; flash/read-only PASS
  hard-rom/build/super-otatrust-v0.agent0.15-lock-screen-restore.sparse.img
    previous accepted Smartisax lock-screen restore line; retained as Stage 1 rollback
  hard-rom/build/super-otatrust-v0.agent0.16.1-portal-stop-status.sparse.img
    current live Smartisax Stage 1 line; flash/read-only/functional acceptance PASS

current retained verifier/source partition images:
  hard-rom/build/system-otatrust-v0.agent0.9-worker-a11y-targets.img
    previous live Agent source system_b
  hard-rom/build/system-otatrust-v0.agent0.10-finish-target-verify.img
    previous v0.agent0.10 source system_b
  hard-rom/build/system-otatrust-v0.agent0.11-map-home-native-heading.img
    previous v0.agent0.11 source/debug system_b
  hard-rom/build/system-otatrust-v0.agent0.12-dock-settings-polish.img
    previous v0.agent0.12 verifier/debug system_b
  hard-rom/build/system-otatrust-v0.agent0.13-dock-quick-toggles.img
    previous v0.agent0.13 verifier/debug system_b; read-only PASS but UX follow-up needed
  hard-rom/build/system-otatrust-v0.agent0.14-dock-quick-toggles-scroll.img
    previous live v0.agent0.14 verifier/debug system_b; flash/read-only PASS
  hard-rom/build/system-otatrust-v0.agent0.15-lock-screen-restore.img
    previous accepted v0.agent0.15 verifier/debug system_b and rollback source
  hard-rom/build/system-otatrust-v0.agent0.16.1-portal-stop-status.img
    current live v0.agent0.16.1 verifier/debug system_b; Stage 1 PASS
  no large portal raw system_b images are currently retained. They were removed
  after sparse build/offline verification to recover space. Rebuild them from
  their scripts/retained sparse sources when a fresh verifier/debug partition
  image is needed.

recently removed local large build outputs:
  v0.portal4c, v0.portal5b, v0.portal5c, and superseded portal sparse images
  through v0.portal5w were removed after newer retained sparse/report evidence
  replaced their local rollback value.
  The old product v0.35.2 verifier image and USB vendor v0.usb1/v0.usb2
  intermediate images were removed when free space dropped below the 20 GiB
  threshold during the strengthened v0.portal5e rebuild. Their scripts,
  verifiers, docs, and inspect reports remain.
  v0.portal5d/v0.portal5e/v0.portal5f/v0.portal5g sparse images plus
  v0.portal5d through v0.portal5h raw system_b verifier images were removed
  after v0.portal5i and v0.portal5j became the active retained Portal line and
  free space again dropped below the 20 GiB threshold.
  v0.portal5i, v0.portal5j, and v0.portal5j.1 raw system_b verifier images were
  removed after v0.portal5j.1 sparse/offline/preflight evidence was retained and
  free space dropped below the 20 GiB threshold.
  The v0.portal5j raw source extraction plus v0.portal5j.2 raw system_b image
  were removed after v0.portal5j.2 offline verification, and the superseded
  local v0.portal5j sparse image was removed when free space remained below the
  threshold. Scripts, manifests, docs, and inspect reports remain.
  The superseded local v0.portal5j.1 and v0.portal5j.2 sparse images, old
  v0.portal5k-through-v0.portal5p work dirs, and old v0.portal5k-through-v0.portal5o
  raw system_b images were removed before the v0.portal5r super build to restore
  local build headroom. Scripts, manifests, docs, and inspect reports remain.
  Superseded local v0.portal5h through v0.portal5w sparse images, unflashed
  v0.portal5r/v0.portal5s/v0.portal5t/v0.portal5v sparse images, old portal raw
  system_b images, `hard-rom/work/*`, and `hard-rom/extracted` were removed on
  2026-06-24 to restore free space. After the 5z offline PASS, regenerated 5z
  raw/work intermediates and the superseded local v0.portal5x sparse were also
  removed. v0.portal5x scripts, manifests, docs, and inspect reports remain.
  On 2026-07-01, after the user asked to recover roughly 50 GiB free space,
  all regenerable `hard-rom/work/*` directories, superseded Agent sparse images
  v0.agent0 through v0.agent0.7, superseded Portal sparse images
  v0.portal5y through v0.portal6f, and old raw system_b intermediates were
  removed. Free space rose from about 2.6 GiB to 61 GiB before rebuilding
  v0.agent0.10, and remains about 53 GiB after v0.agent0.10 build/offline
  verification/preflight and live flash. The retained local direct flash targets are now v0.4
  rollback, v0.portal6g, v0.agent0.8, v0.agent0.9, and v0.agent0.10.
retired local verifier partition intermediates:
  hard-rom/build/super-otatrust-v0.42.2-textboom-ppocr-preview-save-before-ocr.sparse.img
  hard-rom/build/system-otatrust-v0.42.2-textboom-ppocr-preview-save-before-ocr.img
  hard-rom/build/system-otatrust-v0.42-textboom-ppocr-preview-path.img
  hard-rom/build/super-otatrust-v0.42.1-textboom-ppocr-preview-media-path.sparse.img
  hard-rom/build/system-otatrust-v0.42.1-textboom-ppocr-preview-media-path.img
  hard-rom/build/system-otatrust-v0.17a-system-apk-only-locale-prune.img
  hard-rom/build/product-otatrust-v0.17b-product-system_ext-apk-only-locale-prune.img
  hard-rom/build/system_ext-otatrust-v0.17b-product-system_ext-apk-only-locale-prune.img
  hard-rom/build/system-otatrust-v0.26a.2-launcher-entry-hide-v2cert-cachebump.img
  hard-rom/build/system-otatrust-v0.26b-sara-launcher-entry-hide-v2cert-cachebump.img
  hard-rom/build/system-otatrust-v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump.img
  hard-rom/build/super-otatrust-v0.38-sidebar-font-ocr-disabled.sparse.img
  hard-rom/build/system-otatrust-v0.38-sidebar-font-ocr-disabled.img
  hard-rom/build/super-otatrust-v0.37b-textboom-live-system-libs-deodex.sparse.img
  hard-rom/build/system-otatrust-v0.37b-textboom-live-system-libs-deodex.img
  hard-rom/build/system-otatrust-v0.40-textboom-ppocr-noop-adapter.img
  hard-rom/build/system-otatrust-v0.39-sidebar-font-ocr-deleted.img
  hard-rom/build/system-otatrust-v0.41-textboom-ppocr-runtime-adapter.img
  hard-rom/build/super-otatrust-v0.43c-textboom-force-arm32-abi.sparse.img
  hard-rom/build/system-otatrust-v0.43c-textboom-force-arm32-abi.img
  hard-rom/work/v0.43c-textboom-force-arm32-abi/
  hard-rom/work/v0.43c-textboom-force-arm32-abi-apk/
  hard-rom/build/system-otatrust-v0.27-cloud-service-debloat.img
  hard-rom/build/system-otatrust-v0.28-wallet-handshaker-debloat.img
  hard-rom/build/system-otatrust-v0.29-sidebar-topbar-hide.img
  hard-rom/build/super-otatrust-v0.43d-textboom-codepath-arm32-abi.sparse.img
  hard-rom/build/system-otatrust-v0.43d-textboom-codepath-arm32-abi.img
  hard-rom/work/v0.43d-textboom-codepath-arm32-abi/
note:
  older unflashed and superseded sparse candidates were removed from the Mac
  working tree during local cleanup to restore disk space. Check
  docs/rom-archive.md before assuming a historical image path is present
  locally.
```

Current WebView M150 / BrowserChrome fix candidates:

```text
live variant:
  v0.35-webview-m150-system-provider
super sparse:
  removed locally after v0.35.2/v0.36.1 superseded it
sha256:
  e3e122faec2c01e1c710e9ad4661bbfd2c072573aa0e398eeb7afb5fa57c06ed
source baseline:
  v0.34-system-b-ext4-grow-fec live-proven B-slot capacity baseline
provider:
  /system/app/webview/webview.apk
  com.android.webview 150.0.7871.28 versionCode=787102801
product handling:
  /product/app/webview/webview.apk is absent from the product public scan path;
  the stock M75 APK is retained as a non-.apk held inode for rollback/evidence
status:
  flashed to B slot and live-verified at boot/package/WebViewUpdateService/
  relro/keyguard/launcher level. Stock BrowserChrome then reproduced a white
  loading page because its sandbox renderer aborts against
  /system/app/BrowserChrome/oat/arm64/BrowserChrome.odex. Big Bang is normal,
  so the WebView provider path is not globally broken.
live fix variant:
  v0.35.1-webview-m150-browserchrome-deodex
super sparse:
  removed locally after v0.35.2/v0.36.1 superseded it
sha256:
  c86a1f734ebb243d279291023a2427c2c0d0cf183d99aec8e8bf6af8573e9559
fix:
  keep BrowserChrome.apk and WebView M150 unchanged, remove BrowserChrome
  prebuilt oat/vdex so ART falls back to APK dex for renderer processes
status:
  flashed to B slot and live-verified. BrowserChrome.apk remains stock,
  BrowserChrome oat/odex/vdex are absent, M150 WebView remains selected with
  relro 2/2 and dirty=false, and BrowserChrome renders example.com without
  BrowserChrome-only crash markers
current live cleanup variant:
  v0.35.2-webview-m150-clean-product-residue
super sparse:
  hard-rom/build/super-otatrust-v0.35.2-webview-m150-clean-product-residue.sparse.img
sha256:
  977f753dee7b84adc7218f5f0f4a8fd7b4403e8e39b24c77da013c8c6b7ec2f5
delta:
  keep v0.35.1 system_b, remove /product/app/webview entirely from product_b,
  rebuild product_b FEC
status:
  flashed to B slot and live-verified. /product/app/webview is absent,
  WebViewUpdateService selects com.android.webview 150.0.7871.28 with relro
  2/2 and dirty=false, BrowserChrome renders example.com, HtmlViewer renders
  a local WebView test page, Big Bang BOOM_TEXT segments text, and WPS loads
  the M150 WebView as a third-party host
historical Smartisax shell candidate:
  v0.36.1-smartisax-shell-debloat-arsc-align
super sparse:
  hard-rom/build/super-otatrust-v0.36.1-smartisax-shell-debloat-arsc-align.sparse.img
sha256:
  1dc67299b86a4dde63dc44d2620ce1fe6b6421790bdec082fb12c4c32cc83c03
delta:
  install com.smartisax.browser as a WebView-backed browser/Home candidate;
  remove the user-selected no-projection print-preserving debloat set plus
  SmartisanWallpapers; keep stock Launcher, stock BrowserChrome, M150 WebView,
  print, and TNT/projection; fix v0.36 target R+ PackageManager parse failure
  by storing and 4-byte aligning Smartisax resources.arsc
status:
  flashed to B slot and live-verified. Smartisax now registers from
  /system/app/SmartisaxShell/SmartisaxShell.apk, all selected hard-debloat
  packages are absent, M150 WebView remains current/clean, BrowserChrome and
  Launcher remain stock system packages, keyguard is hidden, and Launcher is
  focused. Smartisax functional UX testing passes: it is the default Home,
  renders its WebView shell with Chrome/150 UA plus WebGPU/WebGL2/localStorage
  availability, opens example.com through ACTION_VIEW, returns to its shell
  page on Back, and receives Home after leaving Settings.
```

Latest high-risk framework/product offline build candidate:

```text
variant:
  v0.10-framework-locale-prune
purpose:
  first true framework/product language-resource hard-prune ROM candidate;
  replaces framework-res.apk, framework-smartisanos-res.apk, and five
  product DisplayCutout static overlays with English/Chinese-only
  resources.arsc variants
super sparse:
  hard-rom/build/super-otatrust-v0.10-framework-locale-prune-exact-current.sparse.img
sha256:
  62f5006f0c55c71bb405c0b300aa286579bb49a4687c5511a29bf85f98b28cae
status:
  offline image checks passed, including post-fsck APK hash/ZIP verification
  and binary resources.arsc locale-policy verification on APKs dumped from the
  generated images plus sparse system_b/product_b logical-slice verification;
  RED early-boot framework resource candidate; requires explicit user
  confirmation before flash
shared-block note:
  system/product ext4 images use shared_blocks. v0.10 uses a hidden hard-link
  stock-inode hold before replacing files so debugfs never frees shared blocks.
```

Dark-mode additive app candidate:

```text
variant:
  v0.5-control
purpose:
  add the ROM-bundled SmartisaxControls priv-app for dark-mode/QS tile
  validation without patching SettingsSmartisan or SystemUI yet
super sparse:
  hard-rom/build/super-otatrust-v0.5-control-exact-current.sparse.img
sha256:
  6acf9ed5e9f14bc1ef6f2a2a87af9006176ad2cc4862b909fc2fb7b57f5a1fa8
status:
  offline image checks passed; requires explicit user confirmation before flash
```

Latest live-proven launcher-entry-hide candidate:

```text
variant:
  v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump
purpose:
  keep Sidebar/One Step installed and functional while removing only its
  desktop launcher entry. This starts from live-verified v0.26b, preserves the
  four already live-proven launcher-entry-hide packages, copies the stock
  Sidebar v2 signing block as the certificate carrier, and bumps the Sidebar
  package directory mtime so PackageCacher reparses the launcher-hidden
  manifest.
base sparse:
  hard-rom/build/super-otatrust-v0.26b-sara-launcher-entry-hide-v2cert-cachebump-exact-current.sparse.img
  sha256=599578445026fbf8d35edffc014b71e7507eba9ce2921a82d0d298465e020ff1
super sparse:
  hard-rom/build/super-otatrust-v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump-exact-current.sparse.img
  sha256=fa78ad42e8e8e367a61339d7bf28e4b94dba402bdfb02a944c317a1eda76c5e1
retired local system image:
  hard-rom/build/system-otatrust-v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump.img
  sha256=c0aaf672f208cf11d8849d1459b5eef571a1710e21d8672e62c45725c012f945
patched APK:
  com.smartisanos.sidebar-launcher-hidden-v2cert.apk
    sha256=0c238bfb79a786ee28a325ca6983c5f4bc5d8877a19756a912968da9ecae93f2
package directory mtime bump:
  /system/priv-app/Sidebar
  mtime=0x6a33f9e0 (2026-06-18 22:00:00 +0800)
source audit:
  docs/research/sidebar-one-step-source-audit.md
offline verifier:
  hard-rom/inspect/v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump/verify-v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump-offline-image-20260618-194804.txt
  PASS; verifies v0.26b APKs are retained, Sidebar changes only
  AndroidManifest.xml, MAIN remains while LAUNCHER is removed from
  SettingActivity, non-manifest ZIP members remain byte-identical, native
  library offsets remain stable, APK Sig Block 42 is present, expected
  manifest digest boundaries are present, held-stock paths exist, package
  directory mtimes are correct, system_b sparse slice matches the generated
  system image, and system_ext_b is retained from v0.26b.
preflight:
  tools/r2-live-flash-preflight.sh v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump
  PASS; required confirmation phrase:
  确认刷入 v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump B 槽
status:
  flashed to B slot after explicit confirmation and live-verified. The first
  post-boot verifier run was blocked by RUNNING_LOCKED/keyguard state, and a
  second run exposed a verifier-only SidebarService check that was too narrow.
  After the user unlocked the device and the verifier was corrected to check
  the live ServiceRecord, v0.26c passed the full read-only gate.
live flash:
  hard-rom/inspect/v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump/flash-v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump-20260618-200032.txt
boot wait:
  hard-rom/inspect/v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump/boot-wait-v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump-20260618-200633.txt
live verifier:
  hard-rom/inspect/v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump/verify-v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump-device-20260618-200821.txt
  PASS; all five edited packages match expected /system hashes with shadow=no,
  user 0 is RUNNING_UNLOCKED, keyguard is not showing, all five launcher
  entries are absent, Sidebar shared UID is intact, SidebarService is live and
  system-bound, the four providers are present, explicit SettingActivity
  resolves, and sidebar_content_area/sidebar_top_area/sidebar_side_area windows
  are present.
```

Latest live-proven cloud-service hard-debloat result:

```text
variant:
  v0.27-cloud-service-debloat
purpose:
  hard-remove Smartisan cloud account/sync/share/find-phone ROM packages on top
  of the live-verified v0.26c launcher-entry-hide baseline.
base sparse:
  hard-rom/build/super-otatrust-v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump-exact-current.sparse.img
  sha256=fa78ad42e8e8e367a61339d7bf28e4b94dba402bdfb02a944c317a1eda76c5e1
super sparse:
  hard-rom/build/super-otatrust-v0.27-cloud-service-debloat-exact-current.sparse.img
  sha256=11f5c3d74d2468270e06cb929ea9482f9af761c9275a074df5a78cc55fa13cb1
retired local system image:
  hard-rom/build/system-otatrust-v0.27-cloud-service-debloat.img
  sha256=e81e02caa9009b74138860f5c8c51ef66401ad863c119572d5cb97a574038bad
removed ROM paths:
  /system/priv-app/CloudServiceSmartisan
  /system/priv-app/CloudServiceShare
  /system/priv-app/CloudSyncAgent
offline verifier:
  hard-rom/inspect/v0.27-cloud-service-debloat/verify-v0.27-cloud-service-debloat-offline-image-20260618-202805.txt
  PASS; verifies the three ROM directories and hiddenapi whitelist entries are
  absent, system_b sparse slice matches, and system_ext_b is retained from
  v0.26c.
preflight:
  hard-rom/inspect/v0.27-cloud-service-debloat/preflight-v0.27-cloud-service-debloat-20260618-203558.txt
  PASS; required confirmation phrase:
  确认刷入 v0.27-cloud-service-debloat B 槽
live flash:
  hard-rom/inspect/v0.27-cloud-service-debloat/flash-v0.27-cloud-service-debloat-20260618-203648.txt
  PASS; fastboot current-slot=b, unlocked=yes, is-userspace=no; flashed sparse
  super 9/9, erased misc, and rebooted.
boot wait:
  hard-rom/inspect/v0.27-cloud-service-debloat/boot-wait-v0.27-cloud-service-debloat-20260618-204255.txt
  PASS; boot_completed=1, slot=_b, bootanim=stopped, verified=orange.
approved data cleanup:
  hard-rom/inspect/v0.27-cloud-service-debloat/cloud-service-data-clean-20260618-204428.txt
  PASS-equivalent; PackageManager cleanup removed the updated-system
  com.smartisanos.cloudsync /data app for user 0. Smartisan's
  uninstall-system-updates shell path throws a NullPointerException when the
  system base is already gone, but pm uninstall --user 0 succeeded and the
  post-cleanup package/resolver surfaces were empty.
live verifier:
  hard-rom/inspect/v0.27-cloud-service-debloat/verify-v0.27-cloud-service-debloat-device-20260618-204534.txt
  PASS; boot_completed=1, slot=_b, root available, keyguard not showing,
  cloudsync/cloudsyncshare/cloudagent absent, cloud launcher/sync adapter/
  account authenticator/account-center provider surfaces absent, and core
  Settings, Contacts, providers, MMS, Phone, Launcher, and SystemUI present.
status:
  accepted as the current live-proven cloud-service hard-debloat state.
```

Current offline/preflight hard-debloat candidate:

```text
variant:
  v0.28-wallet-handshaker-debloat
purpose:
  hard-remove Smartisan Wallet and HandShaker ROM packages on top of the
  live-verified v0.27 cloud-service hard-debloat baseline.
source audit:
  docs/research/wallet-handshaker-debloat-audit.md
base sparse:
  hard-rom/build/super-otatrust-v0.27-cloud-service-debloat-exact-current.sparse.img
  sha256=11f5c3d74d2468270e06cb929ea9482f9af761c9275a074df5a78cc55fa13cb1
super sparse:
  hard-rom/build/super-otatrust-v0.28-wallet-handshaker-debloat-exact-current.sparse.img
  sha256=705c42c5b639ed9f08e8555749e6b7abaf9d281a2f7f2324e2ef29ceec561728
retired local system image:
  hard-rom/build/system-otatrust-v0.28-wallet-handshaker-debloat.img
  sha256=334f7e32491c2a43f524d3112807c19cf6f104a20fae2d2eb9f749aee9b73daf
removed ROM paths:
  /system/priv-app/WalletSmartisan
  /system/app/HandShaker
offline verifier:
  hard-rom/inspect/v0.28-wallet-handshaker-debloat/verify-v0.28-wallet-handshaker-debloat-offline-image-20260618-214643.txt
  PASS; verifies the removed directories and hiddenapi rows are absent,
  MtpService, MediaProvider, and MediaProviderLegacy paths are retained,
  system_b sparse slice matches, and system_ext_b/product_b are retained from
  v0.27.
preflight:
  hard-rom/inspect/v0.28-wallet-handshaker-debloat/preflight-v0.28-wallet-handshaker-debloat-20260618-214903.txt
  PASS; required confirmation phrase:
  确认刷入 v0.28-wallet-handshaker-debloat B 槽
status:
  flashed to B slot after explicit confirmation and live-verified at the
  read-only pre-clean gate; after separate explicit approval, the Wallet
  updated-system /data residue was cleaned and the final verifier passed.
live flash:
  hard-rom/inspect/v0.28-wallet-handshaker-debloat/flash-v0.28-wallet-handshaker-debloat-20260618-215337.txt
  PASS; fastboot current-slot=b, unlocked=yes, is-userspace=no; flashed sparse
  super 9/9, erased misc, and rebooted.
boot wait:
  hard-rom/inspect/v0.28-wallet-handshaker-debloat/boot-wait-v0.28-wallet-handshaker-debloat-20260618-215908.txt
  PASS; boot_completed=1, slot=_b, bootanim=stopped, verified=orange.
live pre-clean verifier:
  hard-rom/inspect/v0.28-wallet-handshaker-debloat/verify-v0.28-wallet-handshaker-debloat-device-pre-clean-20260618-215940.txt
  PASS; boot_completed=1, root available, keyguard not showing, launcher
  focused, sys.usb.state includes mtp and adb, MtpService/MediaProvider/
  MediaProviderLegacy are present, HandShaker is absent, and Wallet is present
  only as the expected /data/app updated-system residue.
approved data cleanup:
  hard-rom/inspect/v0.28-wallet-handshaker-debloat/wallet-data-clean-20260618-220153.txt
  PackageManager cleanup removed the updated-system com.smartisanos.wallet
  /data app for user 0. Smartisan's uninstall-system-updates shell path throws
  the same NullPointerException seen in v0.27 after the system base is gone,
  but pm uninstall --user 0 succeeded and post-cleanup Wallet paths/resolver
  surfaces were empty.
live final verifier:
  hard-rom/inspect/v0.28-wallet-handshaker-debloat/verify-v0.28-wallet-handshaker-debloat-device-20260618-220158.txt
  PASS; boot_completed=1, root available, keyguard not showing, sys.usb.state
  includes mtp and adb, MtpService/MediaProvider/MediaProviderLegacy are
  present, and both com.smartisanos.wallet and com.smartisanos.smartfolder.aoa
  are absent.
```

Previous live-proven launcher-entry-hide candidate:

```text
variant:
  v0.26b-sara-launcher-entry-hide-v2cert-cachebump
purpose:
  keep Sara/VoiceAssistant installed and functional while removing only the
  闪念胶囊 desktop launcher entry. This starts from live-verified v0.26a.2,
  keeps the three lower-risk launcher-entry-hide packages unchanged, copies
  the stock VoiceAssistant v2 signing block as the certificate carrier, and
  bumps the VoiceAssistant package directory mtime so PackageCacher reparses
  the launcher-hidden manifest.
base sparse:
  hard-rom/build/super-otatrust-v0.26a.2-launcher-entry-hide-v2cert-cachebump-exact-current.sparse.img
  sha256=a96006fcd6c53b82aa3638411e01a36ce0bb92b02737aa5351fdd8827578e792
super sparse:
  hard-rom/build/super-otatrust-v0.26b-sara-launcher-entry-hide-v2cert-cachebump-exact-current.sparse.img
  sha256=599578445026fbf8d35edffc014b71e7507eba9ce2921a82d0d298465e020ff1
retired local system image:
  hard-rom/build/system-otatrust-v0.26b-sara-launcher-entry-hide-v2cert-cachebump.img
  sha256=59dfbf3e5c15f95ee15b32624dd6fd03efd38a0f35325611c63b66da473e5fca
patched APK:
  com.smartisanos.sara-launcher-hidden-v2cert.apk
    sha256=f87e00479cdeb4dcfcd4215235349d8b18ac42096279f656bdeb8ce7a62a7637
package directory mtime bump:
  /system/priv-app/VoiceAssistant
  mtime=0x6a33ebd0 (2026-06-18 21:00:00 +0800)
offline verifier:
  hard-rom/inspect/v0.26b-sara-launcher-entry-hide-v2cert-cachebump/verify-v0.26b-sara-launcher-entry-hide-v2cert-cachebump-offline-image-20260618-191608.txt
  PASS; verifies v0.26a.2 APKs are retained, Sara changes only
  AndroidManifest.xml, MAIN remains while LAUNCHER is removed,
  non-manifest ZIP members remain byte-identical, native library offsets
  remain stable, APK Sig Block 42 is present, expected manifest digest
  boundaries are present, held-stock paths exist, package directory mtimes are
  correct, system_b sparse slice matches the generated system image, and
  system_ext_b is retained from v0.26a.2.
preflight:
  tools/r2-live-flash-preflight.sh v0.26b-sara-launcher-entry-hide-v2cert-cachebump
  PASS; required confirmation phrase:
  确认刷入 v0.26b-sara-launcher-entry-hide-v2cert-cachebump B 槽
live flash:
  hard-rom/inspect/v0.26b-sara-launcher-entry-hide-v2cert-cachebump/flash-v0.26b-sara-launcher-entry-hide-v2cert-cachebump-20260618-192548.txt
  PASS; fastboot current-slot=b, unlocked=yes, is-userspace=no; flashed
  super 9/9, erased misc, and rebooted.
boot wait:
  hard-rom/inspect/v0.26b-sara-launcher-entry-hide-v2cert-cachebump/boot-wait-v0.26b-sara-launcher-entry-hide-v2cert-cachebump-20260618-193145.txt
  PASS; boot=1, slot=_b, bootanim=stopped on attempt 4.
live verifier:
  hard-rom/inspect/v0.26b-sara-launcher-entry-hide-v2cert-cachebump/verify-v0.26b-sara-launcher-entry-hide-v2cert-cachebump-device-20260618-193214.txt
  PASS; all four edited packages match expected /system hashes with shadow=no,
  user 0 is RUNNING_UNLOCKED, keyguard is not showing, launcher focus is
  smt_launcher, VideoPlayer, ScreenRecorderSmartisan, QuickSearch, and
  VoiceAssistant launcher entries are absent, and Sara provider/shortcut
  feature surfaces remain present.
status:
  accepted as the current live-proven launcher-entry-hide baseline. Sidebar/
  One Step remains a separate shared-UID RED gate.
```

Previous live-proven launcher-entry-hide baseline:

```text
variant:
  v0.26a.2-launcher-entry-hide-v2cert-cachebump
purpose:
  keep VideoPlayer, ScreenRecorderSmartisan, and QuickSearchBoxSmartisan
  installed and functional while removing only their desktop launcher entries.
  This keeps the v0.26a.1 v2 signing-block carrier fix and additionally bumps
  the three package directory mtimes so PackageCacher ignores stale pre-ROM
  ParsedPackage cache and reparses the launcher-hidden manifests.
base sparse:
  hard-rom/build/super-otatrust-v0.11.1-native-darkmode-settings-row-exact-current.sparse.img
  sha256=2f1a4d8b8579551bf04246d00099f15c5c5a42146336cd6a00d129bbcffb8fa0
super sparse:
  hard-rom/build/super-otatrust-v0.26a.2-launcher-entry-hide-v2cert-cachebump-exact-current.sparse.img
  sha256=a96006fcd6c53b82aa3638411e01a36ce0bb92b02737aa5351fdd8827578e792
retired local system image:
  hard-rom/build/system-otatrust-v0.26a.2-launcher-entry-hide-v2cert-cachebump.img
  sha256=5282661df53643800601e816882b31113b96991340d701c1598feefa89285ae7
patched APKs:
  com.smartisanos.videoplayerproject-launcher-hidden-v2cert.apk
    sha256=482d05dbe82611e7dedd6eed0964e85cf6882ea22709981cec101311489d2734
  com.smartisanos.screenrecorder-launcher-hidden-v2cert.apk
    sha256=36782cff3384242e1560b3f9748ce86ef426ab9e904967c1b35011db989a4e4d
  com.smartisanos.quicksearch-launcher-hidden-v2cert.apk
    sha256=deb179992f9886dbf34ba44814a7456eb26515d9bf8bc8ab33b205519477c604
package directory mtime bump:
  /system/priv-app/VideoPlayer
  /system/priv-app/ScreenRecorderSmartisan
  /system/app/QuickSearchBoxSmartisan
  mtime=0x6a33ddc0 (2026-06-18 20:00:00 +0800)
offline verifier:
  hard-rom/inspect/v0.26a.2-launcher-entry-hide-v2cert-cachebump/verify-v0.26a.2-launcher-entry-hide-v2cert-cachebump-offline-image-20260618-184855.txt
  PASS; verifies AndroidManifest.xml-only changes, MAIN remains while
  LAUNCHER is removed, non-manifest ZIP members remain byte-identical,
  native library offsets remain stable, APK Sig Block 42 is present,
  expected manifest digest boundaries are present, held-stock paths exist,
  the package directory mtimes are bumped, system_b sparse slice matches the
  generated system image, and system_ext_b is retained from v0.11.1.
preflight:
  tools/r2-live-flash-preflight.sh v0.26a.2-launcher-entry-hide-v2cert-cachebump
  PASS; required confirmation phrase:
  确认刷入 v0.26a.2-launcher-entry-hide-v2cert-cachebump B 槽
status:
  flashed to B slot and live-verified after user 0 was RUNNING_UNLOCKED;
  packages remain installed from /system with expected hashes and no /data/app
  shadows, and the three desktop launcher entries are absent. Sara/
  VoiceAssistant is now covered by the live-verified v0.26b baseline, and
  Sidebar/One Step is now covered by the live-verified v0.26c baseline.
v0.26a live failure:
  flashed to B slot and booted, but PackageManager logged Failed collecting
  certificates for the three edited APKs and removed the packages from the
  live package set. The launcher entries disappeared, but the feature-preserve
  requirement failed, so v0.26a is not accepted.
v0.26a.1 live partial failure:
  flashed to B slot and booted. PackageManager accepted the three v2cert APKs
  and device APK manifests truly lacked LAUNCHER, but after user unlock the
  launcher entries reappeared because PackageManager reused stale
  /data/system/package_cache ParsedPackage data. The root cause is
  PackageCacher validating directory packages by package directory mtime; the
  three ROM package directories still had 2009-01-01 mtimes while old cache
  files were newer.
```

Latest verified current-base SettingsSmartisan core-APK gate:

```text
variant:
  v0.25-settings-noop-on-v0.24
purpose:
  replace SettingsSmartisan.apk with an original-cert-readable no-op probe to
  test whether core shared-UID Settings APK patching is viable on the
  live-verified v0.24 line
super sparse:
  hard-rom/build/super-otatrust-v0.25-settings-noop-on-v0.24-exact-current.sparse.img
sha256:
  09fdd9c0ffe6184623938356ce2b837751079963c2d98990434eb708ecf69d88
system image:
  hard-rom/build/system-otatrust-v0.25-settings-noop-on-v0.24.img
sha256:
  ae6870e3d1109673fea6c8857d1c00bbf2866926d772e9bebb6218be1d4e4bbb
probe APK:
  hard-rom/build/apk/SettingsSmartisan-certprobe-noop.apk
sha256:
  19e6341addf021d42293ae41f65cc6bf01ec55601f94bdfe9b037f62a6b1c449
offline verifier:
  hard-rom/inspect/settingssmartisan-offline/verify-settingssmartisan-offline-20260618-152320.txt
live verifier:
  hard-rom/inspect/v0.25-settings-noop-on-v0.24/verify-v0.25-settings-noop-on-v0.24-20260618-155616.txt
status:
  shared_blocks-safe offline image checks passed on top of v0.24; flashed to
  B slot after explicit confirmation; live read-only verifier passed with
  boot_completed=1, slot=_b, root available, launcher focused, keyguard not
  showing, and SettingsSmartisan APK hash matching the no-op probe
legacy:
  v0.6-settings-noop is the older v0.4-based SettingsSmartisan no-op candidate.
  Keep it as historical evidence, but use v0.25 for the current dark-mode line.
```

Latest Settings behavior-patch candidates:

```text
variant:
  v0.7-locale-filter
purpose:
  patch SettingsSmartisan LocalePickerFragment.constructAdapter() so the
  visible language picker skips ja_JP and ko_KR
super sparse:
  hard-rom/build/super-otatrust-v0.7-locale-filter-exact-current.sparse.img
sha256:
  d3dfef95d52dd1a26b399b2ef8a375c2645edfb08de46e4431e68cb5f823f9e4
patched APK:
  hard-rom/build/apk/SettingsSmartisan-locale-filter-ja-ko.apk
sha256:
  352794d2413d269799afac88dc3bead17cb587fefd2513378d99618461b10d9e
signature boundary:
  ordinary keytool/jarsigner verification fails with a classes.dex digest error;
  this variant is gated behind the v0.25 current-base no-op live boot probe
status:
  older v0.4-based image checks passed; rebuild on the v0.24 line only after
  v0.25 passes live
```

```text
variant:
  v0.8-darkmode-ui
purpose:
  patch SettingsSmartisan BrightnessSettingsFragment so the hidden DC dimming
  switch row becomes a native dark-mode switch backed by UiModeManager
super sparse:
  hard-rom/build/super-otatrust-v0.8-darkmode-ui-exact-current.sparse.img
sha256:
  44fed5e231d8a5525fbe748c25fe89ca3e50319054ade76e3ce6a4901259f435
patched APK:
  hard-rom/build/apk/SettingsSmartisan-darkmode-ui.apk
sha256:
  3b232687bfd3205e4dc6daf43be12dc09b61f3eda8644eaa9dad18d231d9f92d
signature boundary:
  ordinary keytool/jarsigner verification fails with a classes.dex digest error;
  this variant is gated behind the v0.25 current-base no-op live boot probe
status:
  older v0.4-based image checks passed; rebuild on the v0.24 line only after
  v0.25 passes live
```

Legacy first language resource-prune toolchain probe:

```text
variant:
  v0.9-protips-locale-prune
purpose:
  patch Protips.apk resources.arsc so compiled Japanese/Korean values resources
  are removed while English, Simplified Chinese, and Traditional Chinese remain
patched APK:
  hard-rom/build/apk/Protips-locale-prune-ja-ko.apk
sha256:
  12e0fc8cc46e9bfe2eacd1b142a945e678661d0062c4d108d3358a27e8827f7d
signature boundary:
  ordinary keytool/jarsigner verification fails with a resources.arsc digest
  error; the stock APK has a v2 block, and the patched stock-shell output no
  longer carries that block
status:
  APK build and resource verification passed at the time. This early probe is
  superseded for future ROM promotion by the generic com.android.protips
  en/zh output below, which keeps resources.arsc STORED like stock APKs.
```

Latest generic APK locale-prune toolchain probe:

```text
tool:
  tools/r2-build-apk-locale-prune.sh
  tools/r2-build-apk-locale-prune-binary-arsc.sh
purpose:
  remove non-English/non-Chinese compiled values resources from a selected APK,
  while preserving the stock APK shell and changing only resources.arsc. Future
  rebuilds keep resources.arsc STORED like the stock system APKs instead of
  deflating it. If apktool/aapt2 cannot rebuild because of Smartisan private
  attrs or package-id quirks, the binary-arsc fallback edits only
  resources.arsc chunks and merges them into the stock APK shell.
verified outputs:
  hard-rom/build/apk/com.android.protips-locale-prune-en-zh.apk
    sha256=71ed25c64babd01e07cec4263aa1ea88ddb0a1bf74c1a03e3dc45c67ae5850d5
  hard-rom/build/apk/com.android.printservice.recommendation-locale-prune-en-zh.apk
    sha256=06628867eba1a7451a0afdb866eeb18b8d1bc36b6521a894331a4b2194b5c383
  hard-rom/build/apk/com.android.hotspot2.osulogin-locale-prune-en-zh.apk
    sha256=fa09b52598733e680abc21cd77dde6e953fdaf676f2fb835b99f5361c9476e6e
  hard-rom/build/apk/com.android.printspooler-locale-prune-en-zh.apk
    sha256=3f7ee66118b7e5acab0a8aad71e8efcc086535887250da4af0e723c1b11c9d38
  hard-rom/build/apk/com.android.wallpaper.livepicker-locale-prune-en-zh.apk
    sha256=acf2131fe283817b61e1f99ebaceddc2973caaaaddae0e86cd070d20dbb10130
  hard-rom/build/apk/com.android.htmlviewer-locale-prune-en-zh.apk
    sha256=fcfdd58b5fb92bfc05b6eba8cfc13759e3175d0e3db3cca7c129fec528282e35
  hard-rom/build/apk/com.android.dreams.basic-locale-prune-en-zh.apk
    sha256=2512094b9ac6ab042e97f37b74eb305b44e354a7fb341bcb5ceb4860dd7d0129
  hard-rom/build/apk/com.android.dreams.phototable-locale-prune-en-zh.apk
    sha256=c48ca2f6c3c95b1e0a7cbad3de2df3a7db5a78742a8cf77b3f847aa33f32a27f
  hard-rom/build/apk/com.qualcomm.qti.confdialer-locale-prune-en-zh.apk
    sha256=ee1bb729fe3bf2577ba898c91fbb088b0942a0ecf5c60183bf0fb6046d5914db
  hard-rom/build/apk/com.android.simappdialog-locale-prune-en-zh.apk
    sha256=3eb68792a4edecb94920915e7e50bd19a11da887a04c88eb7069293a4b905cad
  hard-rom/build/apk/com.android.companiondevicemanager-locale-prune-en-zh.apk
    sha256=07213606d5293d7fb363776afc8eab330c84ef31255cfb85fbd9e8d9b47ab2ad
  hard-rom/build/apk/com.smartisanos.share.browser-locale-prune-en-zh.apk
    sha256=d62475f2713e8454b8a9bf43fe7a3f0581aec1dd050baee0dc408c55dd8623e8
  hard-rom/build/apk/com.smartisanos.tracker-locale-prune-en-zh.apk
    sha256=9040314bd46e953e43827ab8d9102fe306a06c62516f0a19ec779ff078a1626c
  hard-rom/build/apk/com.smartisanos.cleaner-locale-prune-en-zh.apk
    sha256=d0a12dbc5bab63dbb7bba43cc01c56c91e4503fda1eaf6852b80bb50cc5639fc
  hard-rom/build/apk/com.qualcomm.qti.confdialer-locale-prune-en-zh-samesize.apk
    sha256=e91d53b1cf1124896a3e8a0bfd577c8b1a9ef222435061bcfdafa93d3e3765c5
    note=same-size resources.arsc-stored candidate for system_ext in-place testing
verification:
  tools/r2-verify-tier1a-locale-prune-apks.sh verifies the three Tier1a
  minimal-exposure APK candidates; classes.dex and AndroidManifest.xml remain
  byte-identical to stock, resources.arsc changes, and binary locale-policy
  reports bad_locale_chunk_count=0. Ordinary keytool/jarsigner fail only at
  resources.arsc digest.
  tools/r2-verify-apk-only-locale-prune-candidates.sh verifies all APK-only
  candidates listed in the APK-only locale-prune manifest; latest batch verifies
  BasicDreams, PhotoTable, LiveWallpapersPicker, HTMLViewer, PrintSpooler,
  ConferenceDialer, SimAppDialog, CompanionDeviceManager, and
  SmartisanShareBrowser, TrackerSmartisan, and CleanerSmartisan.
report:
  hard-rom/inspect/tier1a-locale-prune-apks/verify-tier1a-locale-prune-apks-20260618-115520.txt
  hard-rom/inspect/apk-only-locale-prune-candidates/verify-apk-only-locale-prune-candidates-20260618-144236.txt
status:
  offline APK toolchain passed; no new super image generated and nothing flashed
```

Latest v0.17a system APK-only ROM promotion image:

```text
variant:
  v0.17a-system-apk-only-locale-prune
purpose:
  promote five already verified system APK-only English/Chinese resources.arsc
  prunes into system_b: BasicDreams, HTMLViewer, LiveWallpapersPicker,
  PrintSpooler, and SimAppDialog
build script:
  tools/r2-hardrom-build-v0.17a-system-apk-only-locale-prune.sh
verify script:
  tools/r2-verify-v0.17a-system-apk-only-locale-prune.sh
super sparse:
  hard-rom/build/super-otatrust-v0.17a-system-apk-only-locale-prune-exact-current.sparse.img
  sha256=2ebe837f314c35b02d5bab3bdd21d8661cf85b8cba8816e99d8d9744d2f5100a
retired local system image:
  hard-rom/build/system-otatrust-v0.17a-system-apk-only-locale-prune.img
  sha256=d5724b330be72eee2b25f00b239089bdf16990eab8b4ae0dbee15e43fb3b91e5
offline verification:
  tools/r2-verify-v0.17a-system-apk-only-locale-prune.sh --offline-image passed
  report=hard-rom/inspect/v0.17a-system-apk-only-locale-prune/verify-v0.17a-offline-image-20260618-124311.txt
status:
  built and offline-verified; local v0.17a sparse and system_b image were
  removed during cleanup after v0.17-all was built. Rebuild if the partition
  image itself must be reverified, or use v0.17-all for a single combined test.
  Not flashed or live-verified.
```

Latest Tier1a ROM-level language hard-prune system image:

```text
variant:
  v0.13-tier1a-locale-prune
purpose:
  first low-exposure package batch moved from APK-level proof into a modified
  system_b image; replaces Protips, PrintRecommendationService, and OsuLogin
  with English/Chinese-only resources.arsc variants
build script:
  tools/r2-hardrom-build-v0.13-tier1a-locale-prune.sh
verify script:
  tools/r2-verify-v0.13-tier1a-locale-prune.sh
system image:
  hard-rom/build/system-otatrust-v0.13-tier1a-locale-prune.img
sha256:
  e77643153a9e03fc48b5e47a0841c6322dc390eb3381ff40a24e98ae03f905bb
offline verification:
  tools/r2-verify-v0.13-tier1a-locale-prune.sh --offline-system-image passed
  report=hard-rom/inspect/v0.13-tier1a-locale-prune/verify-v0.13-offline-system-image-20260618-081444.txt
status:
  system_b image was generated and verified offline, then removed during local
  cleanup to save disk space; rebuild it before flashable promotion. Flashable
  sparse super is still not built; not flashed or live-verified
```

Latest framework-res language resource probe:

```text
tool:
  tools/r2-build-framework-res-locale-probe.sh
purpose:
  test whether framework-res.apk can be rebuilt with only English/Chinese
  locale resources and a narrowed supported_locales array
verified outputs:
  hard-rom/build/apk/framework-res-rebuild-noop.apk
    sha256=319cd91f8a29c88e8c1058a15bdcd2fbd159a82107add92daf87cbd40fd4240a
  hard-rom/build/apk/framework-res-locale-prune-en-zh.apk
    sha256=10fc36befd0acdb1a1530c6e676cc154170de1bebac5d7eb84b73c24f164aedd
verification:
  public.xml diff is empty for both outputs; AndroidManifest.xml remains
  byte-identical to stock; locale-prune removes 61 non-English/non-Chinese
  resource dirs, including raw-ja/raw-ko; narrows supported_locales to en-US,
  zh-Hans-CN, zh-Hant-TW; binary resources.arsc policy check reports only
  en/zh locale chunks
status:
  offline framework-res resource-table probe passed; no super image generated
  and nothing flashed
```

Latest Smartisan framework resource probe:

```text
tool:
  tools/r2-build-smartisanos-framework-res-locale-probe.sh
  tools/r2-arsc-prune-locales.py
purpose:
  remove Japanese/Korean locale configs from framework-smartisanos-res.apk
  without rebuilding through aapt2, preserving Smartisan's ^attr-private
  resource type identity
verified output:
  hard-rom/build/apk/framework-smartisanos-res-locale-prune-en-zh.apk
    sha256=eefab348089210bba963c69f5966052a65b11fdd1bf198084c60cc005a45b228
verification:
  binary resources.arsc prune removed 6 ja/ko config chunks; decoded output has
  no values-ja/values-ko dirs; values-zh-rCN and values-zh-rTW remain;
  public.xml diff is empty; AndroidManifest.xml remains byte-identical to stock
status:
  offline Smartisan framework resource-table probe passed; no super image
  generated and nothing flashed
```

Latest framework/product language hard-prune ROM candidate:

```text
variant:
  v0.10-framework-locale-prune
build script:
  tools/r2-hardrom-build-v0.10-framework-locale-prune.sh
verify script:
  tools/r2-verify-v0.10-framework-locale-prune.sh
super sparse:
  hard-rom/build/super-otatrust-v0.10-framework-locale-prune-exact-current.sparse.img
sha256:
  62f5006f0c55c71bb405c0b300aa286579bb49a4687c5511a29bf85f98b28cae
system image sha256:
  1a9c2725a25ce48ec7b708ff5cb69e98f6ceae69827ee04e571d7bb15c146351
product image sha256:
  78eb6f500ccf0a719629db206dd140aaf5dd45a5861caee5c829fe024ddd19b2
offline verification:
  tools/r2-verify-v0.10-framework-locale-prune.sh --offline-image passed
  report=hard-rom/inspect/v0.10-framework-locale-prune/verify-v0.10-offline-image-20260618-071729.txt
status:
  not flashed or live-verified; explicit confirmation required
```

Latest v0.17b product/system_ext APK-only ROM promotion image:

```text
variant:
  v0.17b-product-system_ext-apk-only-locale-prune
purpose:
  promote the remaining APK-only language-prune candidates into product_b and
  system_ext_b: PhotoTable and ConferenceDialer. PhotoTable uses the held-stock
  inode path; ConferenceDialer uses the same-size in-place system_ext path.
build script:
  tools/r2-hardrom-build-v0.17b-product-system_ext-apk-only-locale-prune.sh
verify script:
  tools/r2-verify-v0.17b-product-system_ext-apk-only-locale-prune.sh
super sparse:
  hard-rom/build/super-otatrust-v0.17b-product-system_ext-apk-only-locale-prune-exact-current.sparse.img
  sha256=f7e1c18b1023714731c714557ee5ed6763426882901026f3e914d79469c20e45
retired local product image:
  hard-rom/build/product-otatrust-v0.17b-product-system_ext-apk-only-locale-prune.img
  sha256=7fb45200e148bea21bb5cbccab3fb83fae274f6bed04cf30b13037a68fac8bc8
retired local system_ext image:
  hard-rom/build/system_ext-otatrust-v0.17b-product-system_ext-apk-only-locale-prune.img
  sha256=742588430998ee9cbaabaf6091b4f0fea80b98ddfb3da878230f8b48028d91cb
offline verification:
  tools/r2-verify-v0.17b-product-system_ext-apk-only-locale-prune.sh --offline-image passed
  report=hard-rom/inspect/v0.17b-product-system_ext-apk-only-locale-prune/verify-v0.17b-offline-image-20260618-130101.txt
status:
  local v0.17b sparse plus product_b/system_ext_b images were removed during
  cleanup after v0.17-all was built. Rebuild if a separate
  product/system_ext-only flash test or partition reverify is needed, or use
  v0.17-all for a single combined test. Not flashed or live-verified.
```

Latest language hard-prune coverage audit:

```text
script:
  tools/r2-locale-prune-coverage-audit.py
outputs:
  reverse/smartisan-8.5.3-rom-static/manifest/locale-prune-coverage-audit.tsv
  docs/research/locale-prune-coverage-audit.md
result:
  stock ja/ko resource packages: 175 packages, 509 dirs
  covered by v0.2/v0.4 deletion or v0.10/v0.13/v0.17a/v0.17b/v0.22/v0.24 hard-prune candidates:
    40 packages, 141 dirs
  v0.7 visible-filter only, not resource-pruned:
    1 package, 6 dirs
  remaining APK-only built offline, not in ROM coverage:
    0 packages, 0 dirs
  remaining hard-prune work:
    134 packages, 362 dirs
next safe offline frontier:
  18 small GREEN/YELLOW APK resources.arsc prune candidates, before AMBER/RED
  package gates or live framework replacement gates
  completed v0.13 minimal-exposure system-image subset:
    com.android.protips
    com.android.printservice.recommendation
    com.android.hotspot2.osulogin
  completed v0.17a system-image subset:
    com.android.dreams.basic
    com.android.htmlviewer
    com.android.printspooler
    com.android.wallpaper.livepicker
    com.android.simappdialog
  completed v0.17b product/system_ext-image subset:
    com.android.dreams.phototable
    com.qualcomm.qti.confdialer
  completed v0.22 system-image subset:
    com.android.companiondevicemanager
    com.smartisanos.share.browser
    com.smartisanos.tracker
  completed v0.24 system-image subset:
    com.smartisanos.cleaner
```

Latest language source-coupling audit:

```text
script:
  tools/r2-language-source-coupling-audit.py
outputs:
  docs/research/language-source-coupling-audit.md
  reverse/smartisan-8.5.3-rom-static/manifest/language-source-coupling-audit.tsv
result:
  findings=26
  stock_visible_picker_coupled_to_assets=1
  settings_locale_resource_coupling=1
  stock_framework_picker_coupled_to_assets=1
  stock_system_asset_source_mapped=1
  stock_package_asset_source_mapped=1
  stock_resource_fallback_coupled_to_assets=1
  stock_framework_locale_arrays_broad=1
  stock_android_static_overlay_mapped=1
  stock_locale_resources_present=4
  stock_non_ui_locale_coupling=3
  candidate_proven_offline=6
  coverage_measured_incomplete=1
  full_coverage_measured_incomplete=1
  missing_live_gate=2
  missing_rom_image=1
meaning:
  visible Settings language filtering, framework AssetManager hard-pruning,
  app-level resource pruning, APK-only probes, full non-English/non-Chinese
  coverage, and live framework/package gates are separate work streams;
  telephony/SIM paths also read asset locales
```

Latest language next-batch plan:

```text
script:
  tools/r2-language-next-batch-plan.py
outputs:
  docs/research/language-next-batch-plan.md
  reverse/smartisan-8.5.3-rom-static/manifest/language-next-batch-plan.tsv
result:
  P0a_rebuild_v013_tier1a_stored=3 packages/6 dirs
  P1_build_small_apk_only=10 packages/20 dirs
  P2_build_green_full_language_apk_only=22 packages/1555 dirs
  P3_deferred_green_coupled=5 packages/161 dirs
  P4_amber_package_gate=56 packages/1840 dirs
  P5_red_core_gate=45 packages/1098 dirs
meaning:
  the next language route is staged: rebuild stale v0.13 inputs, live-test a
  combined sparse when authorized, then build small APK-only candidates a few at
  a time while keeping AMBER/RED rows behind their gates.
```

Latest language P1 source-review audit:

```text
script:
  tools/r2-language-p1-source-review-audit.py
outputs:
  docs/research/language-p1-source-review-audit.md
  reverse/smartisan-8.5.3-rom-static/manifest/language-p1-source-review-audit.tsv
result:
  P1c_defer_focused_package_review=10
  library_source_marker_candidate_count=7
  telephony_carrier_api_candidate_count=4
meaning:
  com.android.simappdialog, com.android.companiondevicemanager,
  com.smartisanos.share.browser, com.smartisanos.tracker, and
  com.smartisanos.cleaner have moved out of P1 after offline builds, image
  promotion, and batch verification. The remaining 10 P1
  rows need package-specific source/graph review before APK-only language-prune
  builds.
```

Latest framework-res replacement gate:

```text
variant:
  v0.12-framework-res-noop
purpose:
  replace only /system/framework/framework-res.apk with the no-op rebuilt
  resource-table APK, separating "framework-res replacement can boot" from
  "language-pruned framework resources can boot"
build script:
  tools/r2-hardrom-build-v0.12-framework-res-noop.sh
verify script:
  tools/r2-verify-v0.12-framework-res-noop.sh
expected APK:
  hard-rom/build/apk/framework-res-rebuild-noop.apk
  sha256=319cd91f8a29c88e8c1058a15bdcd2fbd159a82107add92daf87cbd40fd4240a
status:
  flashable sparse super built with direct sparse rewrite and offline-verified;
  not flashed or live-verified yet
super sparse:
  hard-rom/build/super-otatrust-v0.12-framework-res-noop-exact-current.sparse.img
sha256:
  d5c63890f27f6609b09667cc0bee0dd4b55c5c335abeb530650c16fbce9d94d9
system image:
  hard-rom/build/system-otatrust-v0.12-framework-res-noop.img
sha256:
  26c9255a0ec2b397b7c88292d82916ce611c5c08f60dd7a7305476f74bf77fa0
local status:
  system image intermediate was removed during local cleanup; the flashable
  sparse super remains local and offline-verified
verification:
  tools/r2-verify-v0.12-framework-res-noop.sh --offline-image passed
  report=hard-rom/inspect/v0.12-framework-res-noop/verify-v0.12-offline-image-20260618-071439.txt
```

Latest native dark-mode integration ROM candidate:

```text
variant:
  v0.11.1-native-darkmode-settings-row
purpose:
  v0.11 follow-up that keeps the live-proven UiMode/SystemUI toggleDarkMode
  behavior and moves the SettingsSmartisan Display/Brightness dark-mode row
  exposure after the Darwin :cond_5 branch, so the row is reachable on R2
build script:
  tools/r2-hardrom-build-v0.11.1-native-darkmode-settings-row.sh
verify script:
  tools/r2-verify-v0.11.1-native-darkmode-settings-row.sh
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
  hard-rom/build/apk/SmartisanSystemUI-darkmode-tile.apk
    sha256=d3fe00a4e0433ab43921f66d8cc4fcc649576f81bd05e5468a37e24e6b0b187c
  hard-rom/build/apk/SmartisanSystemUI-darkmode-tile-samesize.apk
    sha256=9e8604788326e035acd2f86a69693cf4ec5a3a415258af2f177b82262fdad0da
  hard-rom/build/apk/SettingsSmartisan-darkmode-ui-widget.apk
    sha256=4ac46df43c08737a36a366a6ac36349d6b69437b49e53b25f79b2f0ebe353012
verification:
  hard-rom/inspect/v0.11.1-native-darkmode-settings-row/verify-v0.11.1-native-darkmode-settings-row-offline-image-20260618-172253.txt
  PASS; checks APK semantics including brightness_darkmode_row_reachability=ok,
  same-size SystemUI member equivalence, expected dex signature-boundary
  failures, dumped SettingsSmartisan/SystemUI APK hashes, held-stock
  SettingsSmartisan path, and sparse system_b/system_ext_b slices.
preflight:
  tools/r2-live-flash-preflight.sh v0.11.1-native-darkmode-settings-row
  PASS; printed required confirmation phrase:
  confirm: 确认刷入 v0.11.1-native-darkmode-settings-row B 槽
live status:
  flashed to B slot after explicit confirmation; boot_completed=1, slot=_b,
  root available, keyguard not showing, SettingsSmartisan and SmartisanSystemUI
  APK hashes match expected v0.11.1 outputs
live verifier:
  hard-rom/inspect/v0.11.1-native-darkmode-settings-row/verify-v0.11.1-native-darkmode-settings-row-device-20260618-174034.txt
  PASS: v0.11.1 native dark-mode settings-row device read-only verification
live-state audit:
  hard-rom/inspect/darkmode-live-state/darkmode-live-state-20260618-174034.txt
  PASS_READ_ONLY; Night mode: no, secure.ui_night_mode=1, original 20-slot
  expanded_widget_buttons state retained, and toggleDarkMode absent from
  restored main/additional QS data
UI visibility:
  hard-rom/inspect/v0.11.1-native-darkmode-settings-row/settings-row-ui-visibility-20260618-1740.txt
  PASS_UI_VISIBLE; the 屏幕和字体 page contains the reused switch_dc row with a
  real SwitchEx. The title currently resolves to "Dark", so a Chinese
  native-label follow-up remains.

previous live reference:
variant:
  v0.11-native-darkmode
purpose:
  add a native Smartisan toggleDarkMode QS key by patching SystemUI tile
  creation; patch the same SettingsSmartisan APK so the Display/Brightness page
  exposes a native dark-mode switch, the quick-widget editor renders that key,
  and NotificationCustomView injects it into the additional/default/reset
  candidate paths
build script:
  tools/r2-hardrom-build-v0.11-native-darkmode.sh
verify script:
  tools/r2-verify-v0.11-native-darkmode.sh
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
  hard-rom/build/apk/SmartisanSystemUI-darkmode-tile.apk
    sha256=c80904f85acf15ca706d4a40b1dad9f5c556ff69affa7fe270a9221889a7de26
  hard-rom/build/apk/SmartisanSystemUI-darkmode-tile-samesize.apk
    sha256=42996f1c39b5a7bf3775c7da59982b385ced43a74dcb431b1973e64ffd19fe1f
  hard-rom/build/apk/SettingsSmartisan-darkmode-ui-widget.apk
    sha256=8a4472dbfe90c16dc3cdf01eb2a41bdcb951b5c0da1b07d57dba19373812a7f0
verification:
  hard-rom/inspect/v0.11-native-darkmode/verify-v0.11-native-darkmode-offline-image-20260618-163441.txt
  PASS; checks APK semantics, same-size SystemUI member equivalence, expected
  dex signature-boundary failures, dumped SettingsSmartisan/SystemUI APK hashes,
  held-stock SettingsSmartisan path, and sparse system_b/system_ext_b slices.
preflight:
  tools/r2-live-flash-preflight.sh v0.11-native-darkmode
  PASS; printed required confirmation phrase:
  confirm: 确认刷入 v0.11-native-darkmode B 槽
source coupling audit:
  tools/r2-darkmode-source-coupling-audit.py
  docs/research/darkmode-source-coupling-audit.md
  result: stock framework backend and reusable Settings/SystemUI resources are
  present; stock Settings/SystemUI entries are missing; v0.11 is call-site
  proven offline; QS default visibility is a separate SettingsProvider or
  user-data seeding decision; the stock phone default QS page is already at the
  20-tile cap, and the stock SettingsSmt widget registry does not know
  toggleDarkMode; the current device UiMode/QS state has been captured; both
  current-base SettingsSmartisan and SystemUI no-op gates passed live; the
  combined v0.11 ROM image now has live boot/package/hash proof
QS strategy audit:
  tools/r2-darkmode-qs-strategy-audit.py
  docs/research/darkmode-qs-strategy-audit.md
  result: stock phone QS default list is full at 20 entries; toggleDarkMode is
  absent from QSTileHost, QuickWidgetFactory, SettingsSmt registry, and defaults;
  the SettingsSmartisan-local editor/additional route is now candidate-injection
  proven offline through NotificationCustomView; the stock SettingsSmt registry
  still lacks the key; the default-visible route must replace one existing key
  rather than append a 21st key; live state is still missing before displacement
  or migration
persistence audit:
  tools/r2-darkmode-persistence-audit.py
  docs/research/darkmode-persistence-audit.md
  result: stock SettingsProvider defaults and SettingsSmt registry omit
  toggleDarkMode; SettingsSmartisan stock reset/checkValidity paths can fall
  back to target-missing defaults; v0.11 local injection is offline-proven for
  additional/reset/save paths; restore is not target-aware; first behavior ROM
  should stay editor/additional-first and defer default-visible policy
integration map:
  docs/research/darkmode-integration-map.md
  result: defines the complete native route across SettingsSmartisan,
  UiModeManagerService, SmartisanSystemUI, QuickWidgetFactory,
  NotificationCustomView, SettingsProvider defaults, reset/restore behavior,
  and the live-state markers required before default seeding or data migration
status:
  flashed to B slot after exact confirmation; live read-only verifier passed
  with boot_completed=1, slot=_b, root available, keyguard not showing,
  launcher focused after Home, and SettingsSmartisan/SmartisanSystemUI APK
  hashes matching the v0.11 patched outputs. User-facing functional proof
  remains: Settings row behavior, UiMode state change, and Smartisan QS
  editor/toggleDarkMode behavior.
live verifier:
  hard-rom/inspect/v0.11-native-darkmode/verify-v0.11-native-darkmode-device-20260618-165423.txt
```

Latest current-base SystemUI no-op gate:

```text
variant:
  systemui-certprobe-noop-on-v0.24
purpose:
  verify a no-op original-cert-readable SmartisanSystemUI boundary on the
  live-verified v0.24 baseline before any live SystemUI behavior patch
ROM build script:
  SYSTEMUI_NOOP_VARIANT=systemui-certprobe-noop-on-v0.24 \
  BASE_SPARSE=hard-rom/build/super-otatrust-v0.24-cleaner-apk-only-locale-prune-exact-current.sparse.img \
  tools/r2-hardrom-build-systemui-certprobe-noop.sh
verify script:
  SYSTEMUI_NOOP_VARIANT=systemui-certprobe-noop-on-v0.24 \
  tools/r2-verify-systemui-certprobe-noop.sh --offline-image
super sparse:
  hard-rom/build/super-otatrust-systemui-certprobe-noop-on-v0.24-exact-current.sparse.img
sha256:
  0749a4f19c34fa4bc89bcf1ed9a65fe027fce32479ae9b37be7a40e7a9895bfc
system_ext image:
  hard-rom/build/system_ext-otatrust-systemui-certprobe-noop-on-v0.24.img
sha256:
  133655b1b88440d942d473b1f14971acf657b379540fa12ca8fd5efe9c3d8f32
probe APK:
  hard-rom/build/apk/SmartisanSystemUI-certprobe-noop.apk
sha256:
  654ff82819cf6a7bf42a3463cb9559196f871234800ad74ee0030963ce487d69
verification:
  hard-rom/inspect/systemui-certprobe-noop-on-v0.24/verify-systemui-certprobe-noop-on-v0.24-offline-20260618-154040.txt
live verification:
  hard-rom/inspect/systemui-certprobe-noop-on-v0.24/verify-systemui-certprobe-noop-on-v0.24-device-20260618-160919.txt
result:
  PASS; final sparse system_ext_b logical slice matches the system_ext image, and
  SmartisanSystemUI.apk inside that image matches the same-size no-op APK
mutation:
  one byte in the APK v2 signing block magic at offset 56852464:
  "APK Sig Block 42" -> "XPK Sig Block 42"; all 6137 ZIP/JAR entries remain
  byte-identical and keytool/jarsigner still read the Smartisan Android cert
status:
  offline image checks passed; flashed to B slot after explicit confirmation;
  live read-only verifier passed with boot_completed=1, slot=_b, root
  available, launcher focused, keyguard not showing, shared UID/systemui
  signatures present, and SmartisanSystemUI APK hash matching the no-op probe
legacy:
  systemui-certprobe-noop is the older v0.4-based SystemUI no-op candidate.
  Keep it as historical evidence, but use systemui-certprobe-noop-on-v0.24 for
  the current dark-mode line.
```
