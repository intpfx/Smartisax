# Sidebar Top Music Player Design

Status: `v0.sidebar-top-music.3.4` is the current B-slot carrier. Its connected
preflight, flash, boot/package/framework, and approximately five-minute delayed
health gates pass. It retains `.3.3`'s accepted per-frame lyric motion and
`.3.2`'s real embedded-FLAC lyrics/Binder seek bridge.
A simulator Preview Harness drives the production player View with deterministic
fixtures. The user has accepted the real R2 `.3.3` motion quality. The `.3.4`
thumb-free progress treatment is now physical; its final visual and interaction
acceptance remains manual. Last audited:
2026-08-10.

## Decision

The blank area above the One Step app strip can host a native compact music
player without changing the already proven app-strip and task-window geometry.
The first candidate should use the current OEM Sidebar APK as its carrier,
implement an immutable Kotlin state/reducer core, and keep Android, Smartisan
Binder, storage, bitmap, and window effects in narrow adapters.

The design language may follow Apple Music-like Lyrics (AMLL), but the first
candidate must not vendor AMLL's DOM/Pixi implementation. AMLL is an
AGPL-3.0-only web project, its core expects caller-driven frame updates, and its
full visual stack is much heavier than this privileged Android overlay needs.
Copying AMLL code would also require a separate source-distribution/license
decision. This plan independently implements a native compact interpretation:
album-derived color, strong active-lyric hierarchy, muted surrounding text,
minimal transport controls, and restrained motion.

## Simulator Preview Harness

`apps/SidebarTopMusicPreview` is an ordinary debug application that renders the
real `SidebarMusicView` at the `1080 x 437` reference aspect ratio. The
production View retains its original XML constructors and defaults to the real
device environment; the preview must explicitly install a fake environment
before attachment.

The fake boundary provides four deterministic fixtures: playing with artwork
and timed lyrics, paused with an extreme long lyric, playing without artwork,
and no active session. Its previous/play-pause/next/seek methods publish new
immutable snapshots through the same callback path used by the production
runtime. This makes Canvas geometry, lyric hierarchy, fallback background,
control-mode timeout, button hit areas, and bottom-flush scrubbing testable
without building or flashing a ROM image.

The harness is not evidence for the privileged package contract, OEM Binder,
framework windows, One Step geometry, FooDisplay bridge, Providers, Keyguard,
or final R2 pixels. See `apps/SidebarTopMusicPreview/README.md` for the exact
build and emulator commands.

## Proven Starting Point

The current physical device is booted on slot B, Android 11/API 30, with the
top-music Sidebar candidate and stock MusicPlayer present:

| Item | Current evidence |
| --- | --- |
| Sidebar path | `/system/priv-app/Sidebar/Sidebar.apk` |
| Sidebar SHA-256 | `c33476c911a5593e01de91701a23ded207dedf6925052db24ba911fdf191d111` |
| OEM carrier SHA-256 | `2ceb4dca8d6e9b2c709cf19064b064d3376e24a12190592ca3cf969cdf6206af` |
| Music path | `/system/priv-app/MusicPlayer/MusicPlayer.apk` |
| Music SHA-256 | `736239dbce69a0eff00633e0b4cbf8b8ab2396dc2037e3f2e91dcc424892a42d` |
| Sidebar identity | `com.smartisanos.sidebar`, `android.uid.system`, UID 1000 |
| Existing permissions | `MEDIA_CONTENT_CONTROL`, `com.smartisanos.music.permission`, and `READ_EXTERNAL_STORAGE` are granted |
| Current media state | `cmd media_session list-sessions` returned no active sessions; this is the required empty-state case, not a failure |

The system-modification preflight is RED because Sidebar is a privileged
shared-system-UID package with four providers and core boot/launcher entry
points. Any candidate must preserve its package name, shared UID, certificate,
manifest/component surface, provider authorities, framework binding, four
window contract, resource IDs, and package-cache behavior.

## Exact Geometry Boundary

The existing top window is `1080 x 592 px` at 400 dpi:

- `top_view_height = 592px`.
- `top_drag_view_height = 60dp = 150px`.
- the retained bottom padding is `2dp = 5px`.
- the music surface is therefore exactly `(0, 0)-(1080, 437)`.
- the existing app strip remains `(0, 437)-(1080, 587)`.
- the existing bottom padding remains `y=587..591`.

The decoded OEM layout already contains an empty title include above the app
strip. It is initially `gone`, and the previously removed stock controls must
not be resurrected accidentally:

- `hard-rom/work/sidebar-kotlin-rewrite/v0kg2/jadx/resources/res/layout/top_area_content_view.xml`
- `hard-rom/work/sidebar-kotlin-rewrite/v0kg2/jadx/resources/res/layout/top_area_title_view.xml`
- `hard-rom/work/sidebar-kotlin-rewrite/v0kg2/jadx/resources/res/layout/top_area_drag_scroll_view.xml`
- `hard-rom/work/sidebar-kotlin-rewrite/v0kg2/jadx/resources/res/values/dimens.xml`

The music view must fill only the 1080 x 437 px title slot. Its background and
touch targets must be clipped at `y=437`; it must not intercept app-strip drag,
tap, or the three existing One Step tool flows.

## Dormant OEM Hooks

Sidebar already contains a top-widget abstraction and a `MusicWidget` class,
but the class is an intentional stub: `getType()` and `getView()` return null
and its lifecycle methods are empty. The old adapter instantiates only
`PhoneUseTimeWidget`, while `FeaturesConfig.ENABLE_TOP_WIDGET` is false on API
30 because it is limited to API 28 and lower.

Do not globally enable that old widget framework. Doing so would also wake its
deprecated PhoneUseTime database/provider/settings paths. Reuse only the useful
lifecycle idea, and mount one purpose-built player view in the empty title
slot.

Relevant decoded sources:

- `hard-rom/work/sidebar-kotlin-rewrite/v0kg2/jadx/sources/com/smartisanos/sidebar/toparea/widget/MusicWidget.java`
- `hard-rom/work/sidebar-kotlin-rewrite/v0kg2/jadx/sources/com/smartisanos/sidebar/toparea/widget/SidebarTopAreaWidget.java`
- `hard-rom/work/sidebar-kotlin-rewrite/v0kg2/jadx/sources/com/smartisanos/sidebar/toparea/view/WidgetPagerAdapter.java`
- `hard-rom/work/sidebar-kotlin-rewrite/v0kg2/jadx/sources/com/smartisanos/sidebar/setting/FeaturesConfig.java`

## Music Data Sources

Use two adapters behind one normalized snapshot model.

### Generic Android sessions

`AndroidMediaSessionSource` uses `MediaSessionManager` for the currently active
player, metadata, playback state, capabilities, and transport controls. This is
the primary route for third-party players and the preferred route whenever a
usable active session exists.

Session selection must be deterministic: prefer a playing session, then the
most recently updated controllable session, and reject stale or metadata-empty
sessions. The UI must never start playback or acquire audio focus merely
because One Step opens.

### Stock Smartisan Music fallback

The installed stock MusicPlayer exposes a private but already permissioned
service contract:

- component: `com.smartisanos.music/.service.SmartisanMusicService`;
- action: `com.smartisanos.music.action`;
- permission: `com.smartisanos.music.permission`;
- read methods include track, artist, album, artwork, duration, position, and
  playing state;
- transport methods include play, pause, previous, next, and seek;
- sticky broadcasts include `com.smartisanos.music.metachanged`,
  `com.smartisanos.music.playstatechanged`, and
  `com.smartisanos.music.album_art_loaded`.

`SmartisanMusicBridge` should bind explicitly, validate the resolved package,
normalize Binder/broadcast data into the same snapshot model, reconnect with a
bounded policy, and unbind when Sidebar is destroyed. It is a fallback after a
usable generic MediaSession, not a parallel source allowed to fight for UI
ownership.

### Lyrics

The stock player resolves lyrics from embedded tags, an adjacent same-basename
`.lrc`, and `/smartisan/music/lyric/{albumArtist}$${trackName}.lrc`. Phase 1
should independently implement only local LRC parsing/path lookup needed for
the current library. It must not copy the stock obfuscated parser and must not
depend on a retired cloud endpoint.

Third-party MediaSession metadata usually has no lyrics. Absence of a lyric is
a normal state: show title and artist, omit the lyric rows, and retain transport
controls.

## Selected AMLL-Inspired UI

The selected companion image removes the separate album tile and lets lyrics
own the entire title surface:

```text
┌──────────────────────── music: 1080 x 437 px ───────────────────────┐
│  pure-black punch-hole guard     previous lyric — muted             │
│  active lyric — very large, asymmetric one/two-line composition     │
│                                      next lyric — muted              │
│  track · artist          01:12 / 03:45   [prev] [pause] [next]      │
│  ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━  │
└──────────────────────── hard clip at y=437 ─────────────────────────┘
┌──────────────────────── existing app strip ─────────────────────────┐
└──────────────────────── existing 5 px padding ──────────────────────┘
```

Initial geometry at 400 dpi:

| Element | Proposed geometry |
| --- | --- |
| Hardware guard | reference `(0,0)-(156,96)px`, solid black before edge fade |
| Background | no visible album tile; 32px downsampled art scaled edge-to-edge behind dark veil |
| Previous lyric | near `(62,122)px`, muted 18sp |
| Active lyric | near `(62,225)px`, 42sp bold; overflow continues asymmetrically near x=760px |
| Next lyric | near `(530,360)px`, muted 18sp |
| Track / artist | lower-left single line, `title · artist`, 15sp bold |
| Time / controls | lower-right; three independent 48dp touch targets |
| Transport targets | at least 48dp each; glyphs remain visually smaller |
| Progress | 1dp track at y=434 on the 437px reference slot; scrub deferred |

Visual rules:

- draw a heavily downsampled, bilinear-scaled album bitmap edge-to-edge behind
  a native dark readability veil; no independent cover-art component exists;
- always overpaint the top-left punch-hole guard with pure black, regardless of
  album color, then soften only its outward edge;
- use a neutral graphite gradient when artwork is absent;
- active lyric is solid white; next lyric uses reduced opacity, not expensive
  continuous blur;
- crossfade metadata/art only when the track changes; stop all animation and
  position ticks when One Step is hidden;
- respect RTL/text ellipsis and keep every transport target independently
  enabled from the source capabilities;
- no WebView, Pixi, continuous 30/60 fps fluid background, wake lock, network
  lyric fetch, or audio-focus ownership in Phase 1.

## Latest Lyrics-First Control-Mode Revision

The approved follow-up companion changes the top surface from an always-visible
transport panel into a lyric-led ambient surface. `v0.sidebar-top-music.3`
implements that revision without modifying the app strip, task windows, three
One Step tools, manifest, OEM `classes.dex`, or the live-proven `.2`
services.jar bridge.

Default immersive mode:

- lyrics occupy the visual hierarchy, including a left-to-right current-line
  progress fill;
- the only persistent metadata is a quiet single-line `title · artist` at the
  lower left;
- transport controls are absent;
- the progress track remains visible and draggable at all times;
- the visual progress rectangle ends at the exact `1080 x 437` title-slot
  bottom, with no gap, while a 48dp touch target expands upward only.

Control mode:

- tapping the non-progress surface shows previous, play/pause, and next in the
  visual center for 4.2 seconds;
- the three controls have large independent hit areas but no circular plates;
  their rounded ivory-metal glyphs use a subtle vertical gradient, highlight,
  and shadow for tactile depth;
- lyrics remain behind the controls with reduced opacity and a native blur;
- title, artist/album, and time move into the lower information band;
- using a control extends the timeout; dragging progress never dismisses or
  accidentally toggles the mode.

The upper-left hardware treatment is no longer a rectangular black patch. A
pure-black radial core covers the cutout, transitions through a soft dark
radial fade, and carries restrained concentric vinyl-like grooves. Pure black
at the physical hole remains non-negotiable.

The interaction state is modeled by the Android-free
`MusicInteractionPolicy`: immutable `IMMERSIVE`/`CONTROLS` state plus pure tap,
control, scrub, timeout, position, seek, and lyric-progress functions. Android
time, touch, Canvas blur, MediaSession transport, and the audited Smartisan
Binder seek transaction remain boundary effects.

## Pure Kotlin Core

The core module must have no Android imports and expose immutable values:

```kotlin
data class MusicSessionSnapshot(/* identity, metadata, state, timing, actions */)
data class MusicUiState(/* source, content, lyric, palette, visibility */)
data class MusicCapabilities(/* previous, playPause, next, seek */)
data class TimedLyricLine(val startMs: Long, val text: String)
sealed interface MusicEvent
```

Required pure functions:

```kotlin
fun reduce(state: MusicUiState, event: MusicEvent): MusicUiState
fun selectPrimarySession(sessions: List<MusicSessionSnapshot>): MusicSessionSnapshot?
fun projectPosition(snapshot: MusicSessionSnapshot, elapsedRealtimeMs: Long): Long
fun selectLyricLine(lines: List<TimedLyricLine>, positionMs: Long): Int?
fun deriveControls(snapshot: MusicSessionSnapshot?): MusicCapabilities
fun planCompactLayout(widthPx: Int, heightPx: Int, density: Float): MusicLayout
```

Android/OEM boundaries:

```text
AndroidMediaSessionSource ─┐
SmartisanMusicBridge ──────┼─> MusicEvent -> reducer -> MusicUiState -> SidebarMusicView
LocalLrcRepository ────────┤
ArtworkPaletteAdapter ─────┘
```

Only the visible/playing state schedules a frame-aligned projection tick.
Callbacks and broadcasts still handle semantic changes. Hidden, detached, or
stopped state cancels ticks, callbacks, Binder connection, pending artwork
work, and animations.

## Post-.3.2 Lyric Motion Revision

The `.3.2` manual gate proved the embedded lyric source but rejected its motion:
the View advanced on a 500 ms Handler tick, remapped three strings directly to
fixed baselines, and forced the entire title surface through a software layer.
The follow-up remains a native Canvas implementation and adds no framework,
manifest, provider, or app-strip change:

- the visible playing state uses `postOnAnimation` so projected media time and
  lyric geometry advance on display frames;
- a pure `LyricMotionPolicy` maps media position to a continuous fractional
  line center; each timestamp boundary uses a symmetric 520 ms smoothstep with
  zero start/end velocity;
- surrounding, outgoing, and incoming lines translate, resize, and crossfade
  through the existing asymmetric lyric anchors; paused playback settles on
  the selected line instead of freezing halfway through a transition;
- the View uses the window's hardware-accelerated Canvas and caches size-bound
  background, veil, punch guard, progress, and glyph shaders rather than
  recreating them on every frame.

This revision is frozen and flashed as `v0.sidebar-top-music.3.3`.
Sidebar 31/31, Preview 8/8, release/Lint, isolated OEM carrier ABI,
AVB/FEC/ext4, all nine sparse extents, transient raw retirement, and frozen
flash-ready verification pass. Only `classes2.dex` changes from `.3.2`.
APK/system_b/sparse SHA-256 values are
`0dfb91af85cf4c92f5db6e5028598eb1f1b5a02933f148ccb10e00645743cf67`,
`476e6bf5bb36c0962a1cbdf972e4938c59ea156c5ae0cd0611af5767a51975ce`,
and `a2b61d651ea6ddc10ae406f2c158f870b8f5973fe3c136c7dee30e0900ab7a7f`.
Exact-confirmed connected preflight, B/unlocked/non-userspace guards, 9/9
writes in 228.311 seconds, boot-Keyguard, exact live APK/services hashes,
UID 1000, system_server binding, four windows, and immediate plus approximately
five-minute process-health gates pass. It is now the physical B-slot image, and
the user subsequently accepted the repaired lyric scrolling as visually good.

## Post-.3.3 Progress Track Revision

The `.3.4` source/APK follow-up changes the progress presentation without
changing its interaction contract:

- the visible circular thumb is removed; the DEX verifier confirms that
  `drawProgress` has zero `drawCircle` calls;
- the track doubles from 4dp to 8dp, while the transparent touch region stays
  48dp high and continues to dispatch `ScrubStarted`, scrub movement, and the
  existing `seekPositionMs`/Smartisan Binder route;
- a 12dp dark contrast veil separates the bottom edge from bright or noisy
  artwork, a translucent neutral rail keeps the unplayed section legible, and
  the active section uses the existing warm ivory-to-gold palette plus a soft
  top highlight;
- all size-bound shaders and reusable `RectF` objects remain cached outside
  the per-frame allocation path.

Sidebar 33/33, Preview 8/8, release/Lint, Kotlin ABI, and APK scope verification
pass. `.3.3 -> .3.4` changes only `classes2.dex`; APK/classes2 SHA-256 values are
`54c27d35de7624f6ef8ff202658b4039e2770f99fcb31c8f40b0da904d47fa0b` and
`228b83730a6c7c6e422ac55c43eec7cb85018865d37638c78837b55fa0839a5a`.
The production View was also exercised in the emulator Preview over artwork
and fallback backgrounds; a bottom-edge drag changed progress from roughly
20% to 75% without rendering a thumb. The user subsequently authorized
permanent deletion of the `.3.2` sparse body, then requested an offline `.3.4`
ROM build. Build, independent AVB/FEC/ext4 and nine-partition verification,
raw retirement, and frozen flash-ready verification pass. The system_b/sparse
SHA-256 values are
`79a4c2ed60596bd89d6fee1b0e59222aa30c27d0e691d81ae431eca720e4ce87` and
`8ebde0783efe531a859fca8c7a5c12ae7aa720fb2492b1b7f66e7869e3cfde15`;
the final filesystem retains 18,310 free 4 KiB blocks. Exact-confirmed connected
preflight, B/unlocked/non-userspace guard, 9/9 writes in 228.741 seconds,
`misc` erase, reboot, exact live APK/services hashes, UID 1000, system_server
binding, four windows, boot Keyguard, and immediate plus approximately
five-minute delayed health pass. PID 3210 remained stable with zero target
crash/ANR, fatal, or ABI errors. v0.4 cold rollback, direct rollback `.3.3`,
and current physical `.3.4` fill all three retained slots. No `/data` clear,
setting write, unlock, or touch injection occurred.

## Phase 1 Candidate

Proposed name: `v0.sidebar-top-music.0`.

Include:

- current OEM-restored Sidebar as the exact carrier baseline;
- one native player view in the existing title slot;
- generic MediaSession plus stock Smartisan Binder/broadcast fallback;
- artwork, static album-derived background, title, artist, play/pause,
  previous, next, progress, and one active/one next local LRC line;
- empty, metadata-only, paused, playing, source-lost, and error states;
- pure JVM-testable reducer, selection, timing, lyric, capability, and geometry
  policies.

Implemented carrier shape:

- `apps/SidebarTopMusic` is an isolated Android library; its immutable core is
  under `...music.core` and Android/OEM effects stay in narrow sibling classes;
- `SidebarMusicView` is a programmatic Canvas view with no new resources or
  resource IDs;
- generic `MediaSessionManager` is primary; exact stock MusicPlayer broadcast
  extras and the source-audited private Binder transaction contract are the
  fallback; local LRC reads happen on one cancellable background executor;
- the exact OEM-restored Sidebar `AndroidManifest.xml`, `classes.dex`, and app
  strip layout stay byte-identical; only the two existing title-slot layouts
  change and isolated code is appended as `classes2.dex`;
- APK build/verification is reproducible through
  `tools/r2-build-sidebar-top-music-apk.sh`.
- image build, independent verification, local-only preflight, and the guarded
  flash entrypoint are reproducible through
  `tools/r2-hardrom-build-sidebar-top-music.sh`,
  `tools/r2-verify-sidebar-top-music.sh`,
  `tools/r2-sidebar-top-music-0-offline-preflight.sh`, and
  `tools/r2-live-flash-sidebar-top-music-0.sh`.

Exclude:

- AMLL source vendoring, WebView/Pixi, word-by-word karaoke, scrolling lyric
  pages, translation/romanization, network lyrics, queue UI, volume UI, and
  continuous fluid animation;
- package/manifest/provider/framework changes;
- changes to app-strip geometry, task windows, PIN, recent-photo, dictionary,
  gesture type handling, lock screen, or Smartisax Agent behavior.

## Verification Gates

Current offline result:

- 11 JVM tests pass;
- Kotlin compiles with warnings-as-errors and AGP 8.13 D8 emits only the
  isolated `com.smartisanos.sidebar.toparea.music` namespace;
- output APK SHA-256 is
  `c33476c911a5593e01de91701a23ded207dedf6925052db24ba911fdf191d111`;
- source carrier hash, manifest, OEM `classes.dex`, and app-strip binary layout
  are unchanged; changed OEM members are exactly
  `top_area_content_view.xml` and `top_area_title_view.xml`, plus newly added
  `classes2.dex`;
- package/shared UID, title-slot mount, app-strip anchor, ZIP integrity, and
  copied signing-block boundary pass;
- the generated system_b SHA-256 is
  `ca39f3a1b93c07e456596aaf437e797651153c54888c3524a2f988fc01232e6d`;
  ext4/fsck, 11,344 free 4 KiB blocks, deterministic timestamps, AVB hashtree,
  and FEC roots pass;
- the generated sparse SHA-256 is
  `b7efa1be9ab581b03f185361f3bc9caf111d6ea1695c1dbb60e622626d20b0bc`;
  metadata, system_b slice equality, and all eight retained logical partition
  hashes pass;
- no flash or device access occurred, so live behavior and visual parity remain
  deliberately unclaimed.

### JVM and source gates

- reducer transitions, rapid source replacement, stale session rejection;
- capability-to-control mapping and disabled-action behavior;
- projected position while playing/paused/seeking, including clamp/unknown
  duration cases;
- LRC parse, BOM/encoding fallback, duplicate timestamps, offset tags, empty
  text, and binary-search boundary selection;
- exact 1080 x 437 layout clipping and no app-strip overlap;
- hide/show/detach lifecycle cancels ticks and stale asynchronous artwork.

### APK and image gates

- source Sidebar hash and carrier allowlist;
- package name, certificate, shared UID, manifest components, providers,
  authorities, permissions, and four-window contract unchanged;
- changed APK members explicitly enumerated; no accidental old-widget enable;
- APK dump/hash/decode, ZIP integrity, ext4/fsck, partition extents, FEC, AVB,
  sparse chunk, and rollback verification pass.

### Live gates after a separately confirmed flash

- slot, boot completion, root, Keyguard/Launcher, exact APK, UID 1000,
  framework binding, all providers/windows, stable PID, and no crash/ANR/ABI
  marker;
- existing One Step app strip, task geometry, left/right entry, drag reorder,
  PIN, recent-photo, and dictionary remain unchanged;
- stock MusicPlayer: no session, paused, playing, track change, artwork,
  previous/play-pause/next, progress, local lyric, and service restart;
- third-party player: active MediaSession metadata/control if a test player is
  installed later;
- screen-off/lock-screen behavior remains normal; Sidebar does not keep the
  display awake or start playback;
- hidden Sidebar has no continuing animation/tick and no unbounded Binder
  reconnect or bitmap growth.

## Local Image Retention Gate

The build directory again contains exactly three ROM image bodies, all sparse:

1. `v0.sidebar-top-music.3.4` — current physical B-slot image;
2. `v0.sidebar-top-music.3.3` — direct rollback image;
3. `v0.4-debloat-exact-current` — cold rollback baseline.

The earlier `.2`/`.3` list at this gate was superseded by the later exact
retirements and `.3.4` physical promotion. Historically, the user precisely
authorized permanent deletion of the `.1` sparse. The `.3`
builder then reconstructed the exact `.2` system_b from its accepted sparse
extent. A fixed-size first attempt safely stopped at 7,690 free blocks; the
accepted build grows the logical `system_b` partition by 64 MiB and uses
`avbtool`'s exact 3,265,060,864-byte ext4 ceiling, leaving 23,799 free blocks.
The generic builder and independent image verifier accepted AVB/FEC, embedded
Sidebar, OEM carrier boundaries, and all nine sparse extents. The generated raw
system image was retired after verification. No flash, reboot, or device claim
exists yet.

## Upstream Reference

Audited upstream: [amll-dev/applemusic-like-lyrics](https://github.com/amll-dev/applemusic-like-lyrics),
main commit [`913ec2f0b99d25c016fbc8382b4d358304425735`](https://github.com/amll-dev/applemusic-like-lyrics/commit/913ec2f0b99d25c016fbc8382b4d358304425735)
on 2026-08-08.

- [License: AGPL-3.0](https://github.com/amll-dev/applemusic-like-lyrics/blob/main/LICENSE)
- [`@applemusic-like-lyrics/core`](https://github.com/amll-dev/applemusic-like-lyrics/tree/main/packages/core)
- [`@applemusic-like-lyrics/lyric`](https://github.com/amll-dev/applemusic-like-lyrics/tree/main/packages/lyric)

The upstream is a visual/interaction reference for this phase, not a code
dependency.
