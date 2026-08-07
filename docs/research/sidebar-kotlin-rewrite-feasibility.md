# Sidebar / One Step Kotlin Rewrite Feasibility

Updated: 2026-08-03

## Decision

Rewriting `com.smartisanos.sidebar` in Kotlin is technically feasible, and a
complete preparation-only candidate now exists. The useful architecture is not
"pure Android code everywhere"; it is a functional core with a thin,
imperative Smartisan OS shell:

```text
OEM framework callbacks / Android events
                  |
                  v
        immutable events + models
                  |
                  v
       pure reducers and policies
                  |
                  v
             effects list
                  |
                  v
 Binder / WindowManager / providers / MediaStore / Settings
```

This makes the state transition and selection rules ordinary JVM-testable
Kotlin while keeping Binder, window, SQLite/provider, and lifecycle work at the
edge. The base candidate passed the high-risk B-slot boot/package gate but
failed its first manual runtime gate. The minimum compatibility defect is
repaired in `.1`; the exact candidate has since passed B-slot boot/package,
read-only service health, and an unlocked manual entry gate. Deeper interaction
and detailed visual parity still require separate device gates. The first
second-half tranche `.2` crossed offline, flash, boot/package, and manual gates:
app-strip reorder/persistence, right exit/re-entry, real type-1 entry, and exact
left geometry pass. The stock 20-app picker limit remains unproven. `.3` is now
built and offline-verified as the first visual-restoration candidate; it has not
been flashed or compared pixel-for-pixel on the R2.

## Source Contracts That Must Not Change

The existing source and live audit in
`docs/research/sidebar-one-step-source-audit.md` establishes the structural
contracts:

- package `com.smartisanos.sidebar`, versionCode 30, system/shared UID 1000;
- `/system/priv-app/Sidebar/Sidebar.apk` and exported `.SidebarService`;
- direct-boot startup and framework `sidebar` service registration;
- provider authorities `call`, `sync`, `idea_pills_sync`, and `forcetouch`;
- the existing receiver/activity class names in the OEM manifest;
- window titles `sidebar_content_area`, `sidebar_top_area`,
  `sidebar_side_area_suck_view`, and `sidebar_side_area_layout`;
- `side_bar_mode`, `side_bar_zoom_type`, `sidebar_switch_status`,
  `squeeze_side_buttons`, old app rows, bubbles, and three task-slot preference
  records;
- OEM-only Binder, `WindowManagerSmt`, `MagnificationSpecSmt`, and
  `ActivityStackView` interfaces supplied by Smartisan OS rather than the public
  Android SDK.

The rewrite keeps the OEM manifest and resources as its carrier and replaces
only `classes.dex`. Compile-only Java declarations model the current ROM ABI;
the declarations are verified absent from the production dex while their
runtime references remain present.

## Implemented Architecture

The new modules are:

```text
apps/SidebarRewrite
  Kotlin implementation and JVM unit tests

apps/SidebarRewriteStubs
  compileOnly declarations for current Smartisan/hidden Android ABI
```

The functional core covers:

- `SidebarReducer`: immutable service/unlock/runtime/keyguard/enter/exit/zoom
  and observer-driven accessibility transitions with explicit effects;
- `ZoomPolicy` and `MagnificationPlanner`: reject/allow decisions and geometry;
- `FrameworkRegistrationPolicy`: bounded, terminal registration retry state;
- `SidebarWindowContract`: deterministic role-to-title/type/flag/size mapping;
- `AppStripModel`: legacy app rows to stable visible entries plus pure reorder
  and stock-compatible descending-weight normalization;
- `ContentModel`: content filtering, selection, drag/copy/open decisions;
- `TaskSlotModel`: three-slot insertion, restore, remove, and promotion rules;
- `ApplicationPickerModel`: deterministic package/activity grouping and pure
  add/remove/reject-at-20 selection policy;
- `SyncRoute`: provider URI-to-table routing.

The Android/OEM shell implements:

- direct-boot-aware service initialization, accessibility list observation, and
  Handler-driven framework registration attempts;
- the four expected system windows and magnification calls;
- old app database loading, launch, internal drag reorder, batched order
  persistence, and picker/settings entry;
- Smartisan clipboard reflection with public clipboard fallback;
- MediaStore photo/audio/video and receive-directory content;
- quick-snippet provider content, open/copy/drag, and sticky activities;
- three persisted `ActivityStackView` task slots with suck/release behavior;
- legacy provider schemas and application/settings persistence.

All 31 component classes referenced by the retained OEM manifest exist in the
release dex. Some low-value peripheral receivers and contact/share-target
screens currently preserve the component/intent boundary with minimal or
informational behavior; they are not claimed as bit-for-bit OEM feature parity.
The previously retired Sidebar font-OCR path is intentionally not restored.

## Test Evidence

Twelve focused test classes contain 39 `@Test` cases for reducers, policies,
geometry, visual planning, observer-driven boot/transition behavior, bounded
framework registration,
app reorder/selection limits, content/task selection, provider routing, and
store effect ordering.

The current repeatable gate is:

```bash
./gradlew \
  :apps:SidebarRewrite:testDebugUnitTest \
  :apps:SidebarRewrite:assembleRelease \
  --console=plain
```

It passes with Kotlin warnings treated as errors and release R8/lint-vital
enabled. The carrier builder then verifies:

- the APK member set is unchanged;
- only `classes.dex` differs from the accepted OEM Sidebar carrier;
- all retained manifest component classes exist;
- compile-only OEM stub definitions do not leak into the dex;
- required OEM class references remain;
- the 4,096-byte OEM APK signing block is retained exactly.

## Offline ROM Candidate

Candidate identity:

```text
variant=v0.sidebar-kotlin-rewrite
base=v0.kg2-torch-observer-null-guard
apk_sha256=9dc5cf393e3985dd5f5c2b87e72f658229a6efac628192a5e44d9cb23e12969d
system_b_sha256=92cbb921aa6880a07cacb91d8fce296a803e64ecce7f6c3f829b5b09e060d9c8
super_sparse_sha256=7c3aa9b707bf5cbf8f9716c998052e060e5d1034350fbfa69a6b8af4e1800eef
```

The first attempted same-size system write failed safely. The accepted kg2
ext4 image has only 156 free blocks and uses `shared_blocks`; unlinking the
public Sidebar inode did not reclaim the shared data extents, so debugfs could
not allocate the Kotlin carrier. That failed partial image and its fsck/build
evidence are retained under the `v0.sidebar-kotlin-rewrite-inplace-failed`
work/inspect directories. The accepted source pair was not modified.

The corrected build uses the project-proven 64 MiB `system_b` growth path:

```text
source partition size=3183276032
candidate partition size=3250384896
candidate ext4 size=3199012864
free blocks after replacement=14992
FEC roots=2
```

To stay within local disk limits, `tools/r2-sparse-extent-tool.py` extracts and
hashes exact sparse extents. The builder never materializes a 10 GiB raw super.
Independent verification hashes all nine logical partitions from the final
sparse image: `system_b` matches the generated candidate, and the other eight
partition hashes match the accepted kg2 source exactly.

Evidence:

- build:
  `hard-rom/inspect/v0.sidebar-kotlin-rewrite/build-v0.sidebar-kotlin-rewrite-20260803-004338.txt`;
- independent verify:
  `hard-rom/inspect/v0.sidebar-kotlin-rewrite/verify-v0.sidebar-kotlin-rewrite-offline-image-20260803-005204.txt`;
- offline preflight:
  `hard-rom/inspect/v0.sidebar-kotlin-rewrite/preflight-v0.sidebar-kotlin-rewrite-offline-20260803-005607.txt`.

## Minimum Compatibility Candidate

`v0.sidebar-kotlin-rewrite.1` keeps the same carrier, manifest, resources,
partition base, and functional-core boundary. It changes only the two diagnosed
lifecycle semantics:

- `SidebarState.accessibilityServiceEnabled` starts `false`, matching stock;
- an `AccessibilityServicesChanged` event is dispatched only after the observed
  `enabled_accessibility_services` URI changes;
- a later enabled transition blocks subsequent entry and emits an animated exit
  effect when One Step is already visible;
- `FrameworkRegistrationPolicy` schedules 500 ms retries for at most 20 total
  attempts and has terminal registered, exhausted, and stopped states;
- `AndroidSidebarRuntime` owns only ContentObserver, Handler, ServiceManager,
  Binder, and destroy/cancellation effects.

Candidate identity:

```text
variant=v0.sidebar-kotlin-rewrite.1
base=v0.kg2-torch-observer-null-guard
apk_sha256=2f6039e247f86d1fc1a13cf481c8adc2122889adfc8e0b36a80edc85f581cd3f
classes_dex_sha256=fe07e079cc182624a20571e4f95a4b9be0e6ae826c98fc96071fbe144b1e50cf
system_b_sha256=95e353c241cf4f471b4ceb497953202bca698bdc862feabd4cf9ad13b708486d
super_sparse_sha256=52d4694d5912d812935116ee13683536d64104714a21c37e06eb4452d6d5e344
final_free_blocks=14993
FEC_roots=2
```

The 11 test classes/34 JVM tests and release/R8 gate pass. The OEM carrier
changes only `classes.dex`, retains all 31 manifest components and the exact
4,096-byte signing carrier block, contains the observer/retry production
markers, and contains no compile-only OEM stub definitions. Independent image
verification passes AVB/FEC/ext4, the candidate system_b slice, all nine sparse
logical extents, and exact kg2 hashes for the other eight partitions.

Results and evidence:

- build `result=PASS_BUILD_SIDEBAR_KOTLIN_REWRITE`:
  `hard-rom/inspect/v0.sidebar-kotlin-rewrite.1/build-v0.sidebar-kotlin-rewrite.1-20260803-162226.txt`;
- independent `result=PASS_OFFLINE_IMAGE_SIDEBAR_KOTLIN_REWRITE_1`:
  `hard-rom/inspect/v0.sidebar-kotlin-rewrite.1/verify-v0.sidebar-kotlin-rewrite.1-offline-image-20260803-162709.txt`;
- local `result=PASS_OFFLINE_PREFLIGHT_SIDEBAR_KOTLIN_REWRITE_1`:
  `hard-rom/inspect/v0.sidebar-kotlin-rewrite.1/preflight-v0.sidebar-kotlin-rewrite.1-offline-20260803-162956.txt`.

These three entries are the historical offline preparation results. `.1` was
subsequently confirmed, flashed to B, booted, and exercised through the scoped
unlocked-entry gate described below.

## Second-half Interaction Candidate

`v0.sidebar-kotlin-rewrite.2` is the first bounded second-half tranche. It keeps
the `.1` startup/accessibility and registration compatibility behavior, then
adds:

- pure app-strip movement by stable package/component/user identity;
- stock-compatible order weights (`lastIndex - index`) after every move;
- immediate UI reorder with batched `ContentProviderOperation` persistence at
  the existing `com.smartisanos.sidebar.sync/apps` boundary;
- pure picker decisions that allow removal at capacity but reject the 21st app;
- a store-level characterization proving enter, exit, then opposite-side
  re-entry produces `RIGHT -> HIDDEN -> LEFT` and `1 -> 0 -> 1` switch state.

The source audit also corrected an earlier uncertainty: stock
`IdeaPillsSyncProvider` itself returns `null`/`0` for insert/update. The Kotlin
no-op behavior is therefore compatible and is not expanded in `.2`.

Candidate identity:

```text
variant=v0.sidebar-kotlin-rewrite.2
base=v0.kg2-torch-observer-null-guard
apk_sha256=0d6566217c3d74239131e6844811d757827662ea917f221d93b1f9a3a49fd503
classes_dex_sha256=7788d02812ffb8493992d30b080cf9957e3e3b8553ebc54db5f740aab2cd348d
system_b_sha256=ff53821e7da3c3bba60222353bd3cc6968e164cf20597f80d0c0ec3c6acddced
super_sparse_sha256=5be1000ed07277c7ab107efde706e17347b267f1093ddf6a7915f10a2df6b523
final_free_blocks=14991
FEC_roots=2
```

The 11 test classes/37 JVM tests and release/R8 pass. The OEM carrier changes
only `classes.dex`; `.1` compatibility markers and `.2` reorder/limit markers
survive R8; all 31 manifest components and required OEM references remain.
Independent verification passes AVB/FEC/ext4, all nine sparse extents, and exact
kg2 hashes for the other eight logical partitions.

Results and evidence:

- build `result=PASS_BUILD_SIDEBAR_KOTLIN_REWRITE`:
  `hard-rom/inspect/v0.sidebar-kotlin-rewrite.2/build-v0.sidebar-kotlin-rewrite.2-20260803-174711.txt`;
- independent `result=PASS_OFFLINE_IMAGE_SIDEBAR_KOTLIN_REWRITE_2`:
  `hard-rom/inspect/v0.sidebar-kotlin-rewrite.2/verify-v0.sidebar-kotlin-rewrite.2-offline-image-20260803-175127.txt`;
- local `result=PASS_OFFLINE_PREFLIGHT_SIDEBAR_KOTLIN_REWRITE_2`:
  `hard-rom/inspect/v0.sidebar-kotlin-rewrite.2/preflight-v0.sidebar-kotlin-rewrite.2-offline-20260803-175226.txt`.

After this offline gate, the user separately confirmed the exact `.2` B-slot
flash. Connected preflight, guarded fastboot, 9/9 sparse writes, `misc` erase,
reboot, boot wait, PackageManager/read-only verification, and a short process
health check all passed. No touch input or settings write was injected.

## Visual-Restoration Candidate

`v0.sidebar-kotlin-rewrite.3` keeps the `.2` functional and compatibility core
and replaces the first-pass Kotlin chrome with geometry/assets traced from the
retained pre-rewrite Sidebar:

- a pure `SidebarVisualPlanner` maps the 1080x2340 R2 metrics to the stock
  bottom-aligned 150 px top strip and 273 px side region;
- the top row is icon-only at 45 dp and retains pin, recent-history, dictionary,
  and app-strip ordering;
- the side area removes the Kotlin headings/buttons and restores three 579 px
  `task_view_bg` cells separated by 5 px gaps;
- Android views consume the immutable plan rather than recalculating geometry.

Candidate identity:

```text
variant=v0.sidebar-kotlin-rewrite.3
base=v0.kg2-torch-observer-null-guard
apk_sha256=0400c3d0d96e53dbf9e9961d82cac3846bf88d4aebfbf24bce76418b9d9ea399
classes_dex_sha256=c17ef346e987b745048726ec32b46b3587dede793052c2e519fa4099550bd3f1
system_b_sha256=0ddab8270b4d708680d8224b8430bed31efc2648c558038cf03dd1a28809d5b7
super_sparse_sha256=9376a83f033d9afc2d566fa1ece62c3e0ad1b3f9970d1791835f535a11584806
final_free_blocks=14991
FEC_roots=2
```

Twelve test classes/39 JVM tests, release/R8, the OEM carrier builder,
independent image verifier, and local-only preflight pass. The final carrier
changes only `classes.dex`; AVB/FEC/ext4 and all nine logical partition hashes
pass, with the other eight partitions byte-identical to the kg2 source. Evidence:

- build:
  `hard-rom/inspect/v0.sidebar-kotlin-rewrite.3/build-v0.sidebar-kotlin-rewrite.3-20260803-192303.txt`;
- independent `result=PASS_OFFLINE_IMAGE_SIDEBAR_KOTLIN_REWRITE_3`:
  `hard-rom/inspect/v0.sidebar-kotlin-rewrite.3/verify-v0.sidebar-kotlin-rewrite.3-offline-image-20260803-193014.txt`;
- local `result=PASS_OFFLINE_PREFLIGHT_SIDEBAR_KOTLIN_REWRITE_3`:
  `hard-rom/inspect/v0.sidebar-kotlin-rewrite.3/preflight-v0.sidebar-kotlin-rewrite.3-offline-20260803-193114.txt`.

These offline structural results were followed by the separately confirmed
live sequence below. `.3` is now the physical B-slot image, but the screenshot
comparison did not meet the 1:1 gate.

## .3 Live Flash and Visual Comparison

After the exact phrase `确认刷入 v0.sidebar-kotlin-rewrite.3 B 槽`, connected
preflight matched the sparse hash and rollback. Fastboot proved `b/yes/no`, all
9/9 chunks wrote in 232.287 seconds, `misc` erased, reboot succeeded, and boot
reached `1|_b|stopped|orange`. The dedicated verifier returned
`PASS_READ_ONLY_SIDEBAR_KOTLIN_REWRITE_3` with the expected APK hash, UID
1000/PID 3254, system_server binding, four providers/windows, root, SELinux
Enforcing, Launcher focus, and hidden Keyguard.

Both left and right entries render and the first-pass Kotlin headings and text
buttons are gone. Pixel sampling against the retained pre-rewrite 1080x2340
reference found a precise remaining mismatch:

```text
reference reserved top = #000000
.3 reserved top        = #171717
reference icon strip   = #1a1a1a, rows 437..586
.3 icon strip          = #2f2f2f, rows 442..591
result=SCOPED_FAIL_VISUAL_PARITY_SIDEBAR_KOTLIN_REWRITE_3_BACKGROUND_AND_PIXEL_GEOMETRY
```

The source explains the pixels. The pre-rewrite v0.29 customization preserves
an empty `top_area_title_view` with `sidebar_topview_top_bg` and the parent
keeps 2 dp (5 px at 400 dpi) bottom padding. `.3` instead applies
`sidebar_gap_background_color` across the full root and bottom-aligns the strip
without that padding. The retained OEM task layout also uses 267 px items and
literal 6 px margins in the 273 px side root; `.3` currently derives 268 px
items and 5 px gaps. The minimal next candidate should correct only those
visual inputs before another live pixel gate.

Evidence:

- `hard-rom/inspect/v0.sidebar-kotlin-rewrite.3/flash-v0.sidebar-kotlin-rewrite.3-20260803-194058.txt`;
- `hard-rom/inspect/v0.sidebar-kotlin-rewrite.3/boot-wait-v0.sidebar-kotlin-rewrite.3-20260803-194058.txt`;
- `hard-rom/inspect/v0.sidebar-kotlin-rewrite.3/verify-v0.sidebar-kotlin-rewrite.3-device-read-only-20260803-195146.txt`;
- `hard-rom/inspect/v0.sidebar-kotlin-rewrite.3/visual-live-20260803-1947/visual-comparison-v0.sidebar-kotlin-rewrite.3.txt`.

## .4 Minimal Pixel-Contract Candidate

`v0.sidebar-kotlin-rewrite.4` is deliberately narrower than the `.3` visual
tranche. It does not change the immutable reducer, accessibility compatibility,
framework registration retry, Provider persistence, app selection policy,
gesture mode, Binder contracts, or task-slot behavior. The implementation
touches only `SidebarVisualPlanner`, `SidebarWindowHost`,
`SidebarTopAreaView`, and `SidebarSideAreaView`, plus their visual tests and
artifact gates.

The final source trace refined the `.3` diagnosis. The reference top samples
can be reproduced without restoring the old wallpaper/background manager: a
black root gives the reserved area `#000000`, while the retained translucent
`sidebar_topview_bottom_bg` composes over that root to the reference
`#1a1a1a`. The pure plan then subtracts the retained 5 px content-bottom
padding before placing the 150 px strip. On 1080x2340 this yields a reserved
rect `(0,0)-(1080,437)`, strip `(0,437)-(1080,587)`, and black bottom gap
`587..591`.

Task geometry now follows the old public window/layout contract rather than a
division derived from `task_view_item_margin`: each cell is 267x579 px, the
vertical spacing is the OEM literal 6 px, and the right-side inset is 6 px
inside the 273 px root. The pure expected rectangles are:

```text
right: (813,592)-(1080,1171), (813,1177)-(1080,1756), (813,1762)-(1080,2341)
left:  (0,592)-(267,1171),    (0,1177)-(267,1756),    (0,1762)-(267,2341)
```

The third child intentionally extends one pixel past the 2340 px parent and is
clipped, matching three 579 px children plus two 6 px margins inside the OEM
1748 px side root. The modified right/left planner tests passed first as RED
compile contracts and then GREEN; the complete suite remains 12 classes/39
JVM tests and release/R8 passes.

Candidate identity:

```text
variant=v0.sidebar-kotlin-rewrite.4
base=v0.kg2-torch-observer-null-guard
apk_sha256=c499ae8ab90b5797b90e434c64608dd84e592919b7722809fb71f4d4a8db66ac
classes_dex_sha256=5970276df7c6d828550b4da0146a72601f507a98e7d2429895d5b453048984b1
system_b_sha256=377f4b943ab84d57b0b46cc99cb8d9a50c230c9f05b7a3db5f6e9db9ca4c3c3a
super_sparse_sha256=e2c4f0e111800b713543da1b3bd23983e9dca575306eb16e7e3333eb5d42974a
final_free_blocks=14991
FEC_roots=2
```

The carrier still changes only `classes.dex`; all `.1`, `.2`, `.3`, and `.4`
production markers survive R8. AVB/FEC/ext4 and all nine logical partition
extents pass, with the other eight partitions byte-identical to the kg2 source:

```text
accessibility_observer_and_registration_retry=ok
app_strip_reorder_and_selection_limit=ok
stock_visual_shell_geometry_and_assets=ok
black_background_padding_and_oem_task_geometry=ok
frozen_retained_partitions=ok
result=PASS_OFFLINE_IMAGE_SIDEBAR_KOTLIN_REWRITE_4
result=PASS_OFFLINE_PREFLIGHT_SIDEBAR_KOTLIN_REWRITE_4
```

Evidence:

- build: `hard-rom/inspect/v0.sidebar-kotlin-rewrite.4/build-v0.sidebar-kotlin-rewrite.4-20260803-200603.txt`;
- independent image verification: `hard-rom/inspect/v0.sidebar-kotlin-rewrite.4/verify-v0.sidebar-kotlin-rewrite.4-offline-image-20260803-201044.txt`;
- local-only preflight: `hard-rom/inspect/v0.sidebar-kotlin-rewrite.4/preflight-v0.sidebar-kotlin-rewrite.4-offline-20260803-201150.txt`;
- confirmed flash: `hard-rom/inspect/v0.sidebar-kotlin-rewrite.4/flash-v0.sidebar-kotlin-rewrite.4-20260803-202218.txt`;
- boot/read-only verification: `hard-rom/inspect/v0.sidebar-kotlin-rewrite.4/boot-wait-v0.sidebar-kotlin-rewrite.4-20260803-202218.txt` and `hard-rom/inspect/v0.sidebar-kotlin-rewrite.4/verify-v0.sidebar-kotlin-rewrite.4-device-read-only-20260803-202723.txt`;
- short health: `hard-rom/inspect/v0.sidebar-kotlin-rewrite.4/health-v0.sidebar-kotlin-rewrite.4-20260803-202751.txt`.

That preparation was followed by the separately confirmed live sequence. `.4`
is now the physical B-slot image. Connected preflight matched the candidate and
rollback, fastboot proved `b/yes/no`, 9/9 chunks wrote in 234.808 seconds,
`misc` erased, reboot reached `1|_b|stopped|orange`, and the exact APK was
accepted at UID 1000/PID 3236 with system_server binding and four providers/
windows. A 10-second health window kept the PID stable with zero target crash/
ANR or ABI markers. Live 1:1 pixel parity remains a separate manual gate.

## Risk Assessment

| Area | State | Evidence / remaining uncertainty |
|---|---|---|
| Functional-core testability | Green | 39 JVM tests; side effects are explicit edges and visual geometry is a pure plan. |
| Kotlin/R8 build | Green | Unit test and release build pass; required manifest classes survive R8. |
| ROM filesystem and sparse layout | Green offline and flashed | fsck, AVB/FEC, exact system slice, eight retained partitions, and 9/9 fastboot writes pass. |
| Package/signature parsing | Green on this ROM, non-standard boundary retained | Standard content-integrity still fails, but the real boot PackageManager collected certs and accepted the exact candidate at UID 1000. |
| OEM Binder/window ABI | `.4`: Green package/startup/binding; optional registration target absent | PackageManager accepted exact `.4` at UID 1000/PID 3236; system_server binding and four windows pass. The optional ServiceManager `sidebar` target is not published on this ROM. |
| Existing provider/user data | Green for registration and reorder persistence; Amber for broader behavior | All four authorities are live-registered. Fourteen active rows persist a changed order with unique normalized weights 13..0. |
| Core One Step interactions | Base: Red live; `.1`: Green basic entry; `.2`: Green minimum manual gate | `.2` proves drag/reopen persistence, type-2 exit/re-entry, real framework reason-100 type-1 entry, and left-mode geometry. Launch, 20-app limit, content, and task slots still need live proof. |
| Peripheral OEM parity | Amber/Red | Contact/share-target, flight/MMS, and some receiver paths are minimal compatibility implementations. |
| Visual parity | `.3`: Red scoped live; `.4`: flashed, manual screenshot unproven | `.4` corrects the exact black background, 5 px strip placement, and 267x579/6 px geometry in pure tests and the live-loaded Android shell. Only a left/right screenshot comparison can accept 1:1 parity. |

The feasibility conclusion remains **yes**. Architecture, image, boot,
PackageManager acceptance, UID, process, framework binding, providers, and
window creation are now proven for the exact `.2` candidate on the R2. The first
interaction exposed a precise pure-policy/environment mismatch, and `.1` now
repairs that mismatch with JVM-tested stock startup/transition semantics plus a
bounded registration lifecycle. Live evidence refines the latter conclusion:
the retry runs correctly but its global ServiceManager target is not published
on this ROM, while the independent bound framework-to-app zoom path is healthy.
After explicit unlock, the next reason-100 request applied type-2 magnification
without rejection; both entry windows were visible and the process remained
stable. Basic unlocked One Step entry is therefore proven, while deeper
behavior and visual parity remain unproven. `.2` moves reorder and capacity
decisions into tested pure functions and has now crossed the flash/boot/package/
structure gate. The user's drag/reopen check plus the DB snapshot proves reorder
persistence and right-mode exit/re-entry. Follow-up framework tracing proves the
type-2-only observation was not a Binder/reducer defect: OEM squeeze/smart-key
entry carries no side and intentionally calls `enterRightSidebar(104/105)`,
while the actual left-corner diagonal gesture calls `enterLeftSidebar(100)`.
From hidden state that gesture reached the rewrite as type 1. The applied spec
is scale `0.7472`, offset `(273.024,591.552)`, full crop `1080x2340`, and
`807x1748 BOTTOM RIGHT` content, leaving a 273 px left Sidebar. The minimum
left/right geometry gate now passes on the unchanged `.2`; the 20-app limit and
the broader content/task batches remain unproven. `.3` adds a pure tested visual
plan and restores most of the shell. Its flash/boot/package/window gates pass,
but the live left/right comparison exposes the exact background/padding/task
geometry differences above. Pixel parity is therefore not accepted on `.3`.
`.4` is the minimal live-loaded correction and preserves the earlier functional
source files and artifact markers. Its flash/boot/package/window/health gates
pass; only the manual visual conclusion remains open.

## Required Live Sequence

The `.1` preparation-only local preflight is reproducible as:

```bash
tools/r2-sidebar-kotlin-rewrite-1-offline-preflight.sh
```

The current `.2` preparation-only local preflight is reproducible as:

```bash
tools/r2-sidebar-kotlin-rewrite-2-offline-preflight.sh
```

The `.3` visual candidate's local-only preflight is reproducible as:

```bash
tools/r2-sidebar-kotlin-rewrite-3-offline-preflight.sh
```

The base candidate's historical confirmed live sequence used:

```bash
tools/r2-live-flash-preflight.sh v0.sidebar-kotlin-rewrite
```

The user then supplied the exact confirmation:

```text
确认刷入 v0.sidebar-kotlin-rewrite B 槽
```

Guarded fastboot proved slot B, unlocked bootloader, and bootloader fastboot;
all 9 sparse chunks wrote successfully, `misc` erased, and the device rebooted.
The post-flash read-only gate then ran:

```bash
tools/r2-verify-sidebar-kotlin-rewrite-device.sh --read-only
```

Live results:

```text
result=PASS_FLASH_COMMANDS_SIDEBAR_KOTLIN_REWRITE
result=PASS_BOOT_WAIT_SIDEBAR_KOTLIN_REWRITE
result=PASS_READ_ONLY_SIDEBAR_KOTLIN_REWRITE
result=PASS_POST_FLASH_HEALTH_SIDEBAR_KOTLIN_REWRITE
```

Evidence:

- connected preflight:
  `hard-rom/inspect/v0.sidebar-kotlin-rewrite/preflight-v0.sidebar-kotlin-rewrite-connected-20260803-154217.txt`;
- flash:
  `hard-rom/inspect/v0.sidebar-kotlin-rewrite/flash-v0.sidebar-kotlin-rewrite-20260803-154317.txt`;
- boot wait:
  `hard-rom/inspect/v0.sidebar-kotlin-rewrite/boot-wait-v0.sidebar-kotlin-rewrite-20260803-154756.txt`;
- device verifier:
  `hard-rom/inspect/v0.sidebar-kotlin-rewrite/verify-v0.sidebar-kotlin-rewrite-device-read-only-20260803-154813.txt`;
- health audit:
  `hard-rom/inspect/v0.sidebar-kotlin-rewrite/post-flash-health-v0.sidebar-kotlin-rewrite-20260803-155002.txt`.

No touch event or settings write was injected by the diagnostic. The user's
first manual entry attempt failed with:

```text
result=FAIL_INTERACTION_SIDEBAR_KOTLIN_REWRITE_ACCESSIBILITY_STATE_COMPAT
```

Those four repair/build/offline gates are complete in `.1`. The connected
sequence then ran after the exact confirmation:

```bash
tools/r2-live-flash-preflight.sh v0.sidebar-kotlin-rewrite.1
```

The supplied exact phrase was:

```text
确认刷入 v0.sidebar-kotlin-rewrite.1 B 槽
```

After 9/9 writes, `misc` erase, reboot, and `1|_b|stopped|orange`, the device
gate ran:

```bash
tools/r2-verify-sidebar-kotlin-rewrite-1-device.sh --read-only
```

Live results are:

```text
result=PASS_CONNECTED_PREFLIGHT_SIDEBAR_KOTLIN_REWRITE_1
result=PASS_FASTBOOT_GUARD_SIDEBAR_KOTLIN_REWRITE_1
result=PASS_FLASH_COMMANDS_SIDEBAR_KOTLIN_REWRITE_1
result=PASS_BOOT_WAIT_SIDEBAR_KOTLIN_REWRITE_1
result=PASS_READ_ONLY_SIDEBAR_KOTLIN_REWRITE_1
result=FAIL_POST_FLASH_HEALTH_SIDEBAR_KOTLIN_REWRITE_1_FRAMEWORK_REGISTRATION_EXHAUSTED
```

The last result is scoped: PID 3295 stayed stable, fatal/ABI count is zero, and
system_server's bound service path passes. The ROM has no ServiceManager entry
named `sidebar` for shell or root, no SELinux/Binder error exists, and stock
also skips registration when the lookup is null. Evidence:
`hard-rom/inspect/v0.sidebar-kotlin-rewrite.1/flash-and-health-v0.sidebar-kotlin-rewrite.1-20260803-165002.txt`.

The first physical gesture attempt occurred before keyguard dismissal and was
correctly rejected as `KEYGUARD_SHOWING`, matching the stock guard. After the
user explicitly unlocked, the next request succeeded:

```text
result=PASS_MANUAL_ENTRY_SIDEBAR_KOTLIN_REWRITE_1_UNLOCKED
side_bar_zoom_type=2
sidebar_switch_status=1
top_and_side_windows_visible=ok
sidebar_process_stable=ok
```

Evidence:
`hard-rom/inspect/v0.sidebar-kotlin-rewrite.1/verify-manual-entry-unlocked-20260803-172208.txt`.
No `.2` keyguard relaxation is indicated by this result. `.2` is instead the
app-strip/interaction-policy candidate described above.

The `.2` connected sequence ran after the exact confirmation:

```text
确认刷入 v0.sidebar-kotlin-rewrite.2 B 槽
```

```text
connected_preflight=pass
result=PASS_FASTBOOT_GUARD_SIDEBAR_KOTLIN_REWRITE_2
result=PASS_FLASH_COMMANDS_SIDEBAR_KOTLIN_REWRITE_2
result=PASS_BOOT_WAIT_SIDEBAR_KOTLIN_REWRITE_2
result=PASS_READ_ONLY_SIDEBAR_KOTLIN_REWRITE_2
result=PASS_POST_FLASH_HEALTH_SIDEBAR_KOTLIN_REWRITE_2_WITH_OPTIONAL_REGISTRATION_EXHAUSTED
```

Fastboot proved `b/yes/no`; 9/9 chunks wrote in 234.780 seconds, `misc` erased,
and boot reached `1|_b|stopped|orange`. The live APK hash is
`0d6566217c3d74239131e6844811d757827662ea917f221d93b1f9a3a49fd503`.
PackageManager signing version 3, UID 1000, PID 3326, system_server binding,
four providers/windows, Launcher focus, and Keyguard hidden all pass. PID stayed
3326 through a 10-second window; Sidebar crash/ANR and ABI counts are zero. The
optional registration exhausted because `service check sidebar` is `not found`
for shell and root, while the bound framework-to-app marker is present.

Evidence:

- `hard-rom/inspect/v0.sidebar-kotlin-rewrite.2/flash-v0.sidebar-kotlin-rewrite.2-20260803-180157.txt`;
- `hard-rom/inspect/v0.sidebar-kotlin-rewrite.2/boot-wait-v0.sidebar-kotlin-rewrite.2-20260803-180157.txt`;
- `hard-rom/inspect/v0.sidebar-kotlin-rewrite.2/verify-v0.sidebar-kotlin-rewrite.2-device-read-only-20260803-180702.txt`;
- `hard-rom/inspect/v0.sidebar-kotlin-rewrite.2/health-v0.sidebar-kotlin-rewrite.2-20260803-181029.txt`.

The user then completed the manual drag/reopen sequence. The read-only
interaction verifier reported:

```text
reorder_persistence=PASS_USER_CONFIRMED_REOPEN_AND_DB_ORDER_CHANGED
right_exit_reentry=PASS_LOG_HAS_TYPE_2_EXIT_TYPE_2
opposite_side_left_mode=NOT_PROVEN_NO_TYPE_1_ENTRY
result=PARTIAL_PASS_MANUAL_INTERACTION_SIDEBAR_KOTLIN_REWRITE_2_REORDER_PERSISTENCE_RIGHT_REENTRY
```

The active order changed from
`APatch > FileManager > Security > Music` to
`APatch > Music > Security > FileManager`; 14 weights are unique and contiguous
13..0. Logs show type-2 entry, type -1 exit, then type-2 re-entry. Evidence:
`hard-rom/inspect/v0.sidebar-kotlin-rewrite.2/interaction-v0.sidebar-kotlin-rewrite.2-20260803-181844.txt`.

Framework/service tracing then separated two distinct OEM inputs. The squeeze
and smart-key toggles always call `enterRightSidebar(104/105)`, so they cannot
exercise left mode. `SystemGesturesPointerEventListenerThumb` routes a
left-corner diagonal gesture to `DisplayPolicySmtEx.onSwipeFromTopLeftSidebar`,
which calls `enterLeftSidebar(100)`; `SidebarHelper`, WindowManager transact
2001, and `IAppSidebarService.requestZoom` all preserve that mode. From a
hidden state the live gesture produced:

```text
requestZoomWithCheck : mode-1 reason-100
type:1 scaleX:0.7472 scaleY:0.7472 offsetX:273.024 offsetY:591.552
cropRect:Rect(0, 0 - 1080, 2340)
sidebar_content_area=(807x1748) gr=BOTTOM RIGHT
result=PASS_MANUAL_INTERACTION_SIDEBAR_KOTLIN_REWRITE_2
```

This closes type-1 propagation and left-window geometry without an APK,
framework, image, or flash change. Evidence:
`hard-rom/inspect/v0.sidebar-kotlin-rewrite.2/type1-trace/type1-geometry-v0.sidebar-kotlin-rewrite.2-20260803-185758.txt`
and
`hard-rom/inspect/v0.sidebar-kotlin-rewrite.2/type1-trace/left-gesture-from-hidden.png`.

## .5 Visual-Gap and Three-Tool Repair Candidate

The user's `.4` interaction review rejected the remaining visual/behavior
surface on three concrete points: dark gaps remained visible between task
windows, the horizontal app icons appeared almost adjacent, and the pin,
recent, and dictionary tools did not work. Stock-source and retained-resource
tracing refined those symptoms before implementation:

- the three 267x579 px task cells really do retain structural 6 px spacing;
  the visible dark seams came from `.4` painting a fixed dark underlay rather
  than the retained `task_view_bg` behind those cells;
- each stock app occupies a 45 dp slot containing a 41 dp frame, while the
  actual icon content follows the retained 192/246 ratio (about 32 dp). `.4`
  filled the 41 dp frame with the raw icon and therefore collapsed the visual
  gap even though the slot layout itself was present;
- the old three tools are not decorative. Pin invokes
  `content://com.smartisanos.keyguard.pin.provider` method
  `pin_current_task`; recent toggles the recent-photo content mode; dictionary
  owns the `tnt_translate_mode` crop/WindowManager flow plus its result window.

`v0.sidebar-kotlin-rewrite.5` keeps the established reducer, observer-driven
accessibility state, bounded registration policy, zoom/type propagation,
Provider app-order persistence, and 20-app selection policy. The repair adds:

- pure `AppStripVisualPolicy` for stock slot/frame/content padding;
- pure `TopToolPolicy` for PIN, RECENT, and DICTIONARY transitions/effects;
- pure `DictionaryResultPolicy` for stable result presentation decisions;
- a thin `SidebarToolController` OEM boundary for the pin Provider,
  recent-photo content toggle, dictionary crop/display, settings observer,
  framework callback, broadcast result, and retained dictionary popup;
- the retained task background as the side-panel underlay, so structural gaps
  no longer expose the fixed dark root.

At R2 density 2.5, the app policy yields a 113 px slot, 41 dp frame, 80 px
content, 16/17 px horizontal padding, and 33 px visual gap. Fifteen test
classes/47 JVM tests, release/R8, and the APK carrier build pass. Only
`classes.dex` changes in the OEM APK shell; compile-only hidden/OEM ABI stubs
remain excluded.

Candidate identity:

```text
variant=v0.sidebar-kotlin-rewrite.5
apk_sha256=54399ae9e132f16a1e3b380be78009d9e4d924073eab4d53429f3a0b30d69657
classes_dex_sha256=f486f6996c23e9f52214a0871e4630f30c2eae1c265db45d13e008b126ece7e0
system_b_sha256=e1cc0458ef7bc7be65bdd21d95d258d88f090f985615646fffb58062e9b1e21d
super_sparse_sha256=ddd55d57bc91c656d4ca0ca46560aab30181e588cf2d485273e96e276731c129
final_free_blocks=14987
```

The independent verifier rehashed the APK, system_b, sparse super, every
logical extent, AVB/FEC/ext4 state, manifest/OEM ABI, inherited `.1`-`.4`
markers, and the `.5` tool/visual markers. Local flash-readiness then rehashed
both rollback images and the latest evidence:

```text
result=PASS_BUILD_SIDEBAR_KOTLIN_REWRITE
result=PASS_OFFLINE_IMAGE_SIDEBAR_KOTLIN_REWRITE_5
result=PASS_OFFLINE_PREFLIGHT_SIDEBAR_KOTLIN_REWRITE_5
```

Evidence:

- build: `hard-rom/inspect/v0.sidebar-kotlin-rewrite.5/build-v0.sidebar-kotlin-rewrite.5-20260803-215356.txt`;
- independent image verification: `hard-rom/inspect/v0.sidebar-kotlin-rewrite.5/verify-v0.sidebar-kotlin-rewrite.5-offline-image-20260803-215927.txt`;
- local-only preflight: `hard-rom/inspect/v0.sidebar-kotlin-rewrite.5/preflight-v0.sidebar-kotlin-rewrite.5-offline-20260803-220026.txt`.

That section records the offline boundary before flashing. The user then gave
the separate exact phrase:

```text
确认刷入 v0.sidebar-kotlin-rewrite.5 B 槽
```

## .5 Live Flash, Delayed Read-only, and Health PASS

Connected preflight rehashed sparse
`ddd55d57bc91c656d4ca0ca46560aab30181e588cf2d485273e96e276731c129`,
the v0.4 cold rollback, and the `.5` offline evidence. The live pre-mutation
state was `1|_b|stopped|orange` with root uid 0 and SELinux Enforcing. Fastboot
then proved `current-slot=b`, `unlocked=yes`, and `is-userspace=no`; all 9/9
sparse chunks wrote in 233.920 seconds, `misc` erased, and reboot returned
`OKAY`. Boot reached `1|_b|stopped|orange`:

```text
result=PASS_FASTBOOT_GUARD_SIDEBAR_KOTLIN_REWRITE_5
result=PASS_FLASH_COMMANDS_SIDEBAR_KOTLIN_REWRITE_5
result=PASS_BOOT_WAIT_SIDEBAR_KOTLIN_REWRITE_5
```

The first automatic verifier ran when SidebarService was only about two seconds
old. It already proved the exact APK hash, PackageManager identity, UID 1000,
PID 3277, system_server binding, and top/content windows, but failed because
side/suck windows had not yet been created. A separate read-only rerun at about
eleven seconds saw all four windows and returned:

```text
sidebar_windows=ok
result=PASS_READ_ONLY_SIDEBAR_KOTLIN_REWRITE_5
```

The rerun also proves PackageManager signing version 3, all four Providers,
Launcher focus, hidden Keyguard, root, and Enforcing SELinux. The 10-second
health gate kept PID 3277 stable, found zero target crash/ANR and ABI markers,
and retained the prior optional registration boundary:

```text
sidebar_pid_before=3277
sidebar_pid_after=3277
sidebar_target_crash_or_anr_count=0
sidebar_target_abi_error_count=0
framework_bound_service_marker_count=1
result=PASS_POST_FLASH_HEALTH_SIDEBAR_KOTLIN_REWRITE_5_WITH_OPTIONAL_REGISTRATION_EXHAUSTED
```

Evidence:

- flash: `hard-rom/inspect/v0.sidebar-kotlin-rewrite.5/flash-v0.sidebar-kotlin-rewrite.5-20260803-221649.txt`;
- boot plus initial timing failure: `hard-rom/inspect/v0.sidebar-kotlin-rewrite.5/boot-wait-v0.sidebar-kotlin-rewrite.5-20260803-221649.txt`;
- delayed device PASS: `hard-rom/inspect/v0.sidebar-kotlin-rewrite.5/verify-v0.sidebar-kotlin-rewrite.5-device-read-only-20260803-222202.txt`;
- health PASS: `hard-rom/inspect/v0.sidebar-kotlin-rewrite.5/health-v0.sidebar-kotlin-rewrite.5-20260803-222215.txt`.

The physical B slot now runs `.5`. Package/window/process health is accepted;
pixel parity and the three tool interactions are not. Accept the remaining
gates in order:

1. repeat left/right screenshots for task seams and app-strip visual spacing;
2. exercise pin, recent-photo toggle, and dictionary entry/result independently;
3. verify app launch, 20-item rejection, and reboot persistence;
4. verify clipboard, recent media/files, snippets, copy/open/drag, sticky
   activities, and all three task slots.

The accepted rollback remains
`hard-rom/build/super-otatrust-v0.kg2-torch-observer-null-guard.sparse.img`
with SHA-256
`160ce0055b33517db545e0c653d456b313f92c4449d0d22d9df56ccb50806362`.
