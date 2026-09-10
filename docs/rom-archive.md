# ROM Archive

This file records large ROM images that were moved out of the Mac working tree.
Keep small manifests, hashes, and lpdump text files in the project; keep cold
large images on SSDUSB.

## Current Local Images

```text
authoritative inventory after the 2026-08-12 MusicPlayer .3 B-slot flash:

secondary rollback/comparison MusicPlayer dark-mode image:
  hard-rom/build/super-otatrust-v0.musicplayer-darkmode.1.sparse.img
  sha256=c20a92f93713f404aab72556f1db239c2b9c7cdc8493f15e0a6a2e39c8944679

direct rollback MusicPlayer dark-mode image:
  hard-rom/build/super-otatrust-v0.musicplayer-darkmode.2.sparse.img
  sha256=1eadf884cd52a0773df9eabafd3f118ddb2c975d899a0731211ec31f13d5f1ea

current physical B-slot MusicPlayer dark-mode image:
  hard-rom/build/super-otatrust-v0.musicplayer-darkmode.3.sparse.img
  sha256=f14972aca860d82333d24dce170fd3344365c2323df5741a3452eb5018e4424d
  source=v0.musicplayer-darkmode.2
  state=exact-confirmed flash, boot/package/hash, and short health PASS;
        manual dark-screen rendering acceptance pending

retired rejected MusicPlayer comparison body:
  hard-rom/build/super-otatrust-v0.musicplayer-darkmode.0.sparse.img
  sha256=7683ff3acbf612623306bd5fe491864445db84d49374954395e0c2e613b79e25
  state=body permanently absent; manifest/scripts/hashes/text evidence retained
  evidence=hard-rom/inspect/image-retention/retire-oldest-rom-body-20260811-233228.txt

image_body_count=3
sparse_count=3
raw_count=0
free_slots=0
```

The older inventory below is retained as a historical snapshot and must not be
used as the current local file list:

```text
historical 2026-06 local direct-flash snapshot:

v0.4 cold rollback:
  hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img
  sha256=313ec839f962a6ed5fddadc8c2180f40912b86da4c40f27f90bcb75e2fd4bfc5
  purpose=fast local rollback

v0.39 previous live-verified stable target:
  hard-rom/build/super-otatrust-v0.39-sidebar-font-ocr-deleted.sparse.img
  sha256=a3672c3d32e7acedaf83051b289df86c729e91eb3e24f4e958b3fa4b42560f79
  purpose=live-verified v0.37b plus Sidebar/One Step font OCR code deletion; One Step manual corner-swipe panel, Big Bang/TextBoom, M150 WebView live-state, BrowserChrome rendering, and Smartisax verified

v0.40 previous live-verified TextBoom no-op adapter:
  hard-rom/build/super-otatrust-v0.40-textboom-ppocr-noop-adapter.sparse.img
  sha256=e1dd20fb38d7e8e49b7e111d8a92c59e1142a1bd6fe992cb1fb752a51e54ab7b
  purpose=v0.39 plus TextBoom LocalPpOcrApi no-op adapter gate; flashed and live-verified

v0.41 previous flashed TextBoom runtime ABI-failure candidate:
  hard-rom/build/super-otatrust-v0.41-textboom-ppocr-runtime-adapter.sparse.img
  sha256=f65fd372c8ac4642d8ed0ead7abe8535f904f740a6020b19019590ef3eacbce4
  purpose=v0.40 line with PP-OCR runtime adapter; boot/package and BOOM_TEXT pass, but image OCR needs v0.41.1 arm32 runtime libs

v0.41.1 current live-verified TextBoom PP-OCR runtime target:
  hard-rom/build/super-otatrust-v0.41.1-textboom-ppocr-runtime-arm32-libs.sparse.img
  sha256=1517f5acc76554b8537938daf99938ad6d17916088c4e8e73c787fc1007eee58
  purpose=v0.41 ABI fix that keeps the TextBoom APK stable, adds 32-bit ORT/OpenCV runtime libs for app_process32, and passes first live BOOM_IMAGE PP-OCR result smoke

current retained partition-image inputs:
  hard-rom/build/system-otatrust-v0.41.1-textboom-ppocr-runtime-arm32-libs.img
  hard-rom/build/product-otatrust-v0.35.2-webview-m150-clean-product-residue.img

superseded Mac-local sparse images removed during the v0.37a cleanup:
  v0.34-system-b-ext4-grow-fec
  v0.35-webview-m150-system-provider
  v0.35.1-webview-m150-browserchrome-deodex
  earlier v0.29, v0.31, v0.32, and v0.33 targets

superseded Mac-local images removed during the v0.40 cleanup:
  hard-rom/build/super-otatrust-v0.38-sidebar-font-ocr-disabled.sparse.img
  hard-rom/build/system-otatrust-v0.38-sidebar-font-ocr-disabled.img

superseded Mac-local images and work dirs removed during the v0.41.1 prep cleanup:
  hard-rom/work/v0.41-textboom-ppocr-runtime-adapter
  hard-rom/work/textboom-ppocr-runtime-adapter-apk
  hard-rom/work/v0.37a-textboom-live-system-base
  hard-rom/build/system-otatrust-v0.40-textboom-ppocr-noop-adapter.img
  hard-rom/build/system-otatrust-v0.39-sidebar-font-ocr-deleted.img
  hard-rom/build/super-otatrust-v0.37b-textboom-live-system-libs-deodex.sparse.img
  hard-rom/build/system-otatrust-v0.37b-textboom-live-system-libs-deodex.img
free-space result:
  about 15 GiB -> about 32 GiB available on /System/Volumes/Data

superseded Mac-local images and work dirs removed after v0.41.1 build/preflight:
  hard-rom/work/v0.41.1-textboom-ppocr-runtime-arm32-libs
  hard-rom/build/system-otatrust-v0.41-textboom-ppocr-runtime-adapter.img
free-space result:
  about 18 GiB -> about 23 GiB available on /System/Volumes/Data

retired local verifier partition intermediates:
  hard-rom/build/system-otatrust-v0.17a-system-apk-only-locale-prune.img
  hard-rom/build/product-otatrust-v0.17b-product-system_ext-apk-only-locale-prune.img
  hard-rom/build/system_ext-otatrust-v0.17b-product-system_ext-apk-only-locale-prune.img
purpose:
  Removed from the Mac working tree after v0.17-all was built and verified.
  The v0.17-all sparse plus verifier reports remain local; rebuild these
  partition images only if slice equality must be reverified.
```

## SSDUSB Cold Archive

Archive root:

```text
/Volumes/SSDUSB/Smartisax/archive/2026-06-18-rom-cold-backups/
```

Archived large images:

```text
v0.2 no-appstore cold rollback:
  /Volumes/SSDUSB/Smartisax/archive/2026-06-18-rom-cold-backups/hard-rom/build/super-otatrust-v0.2-no-appstore-exact-current.sparse.img
sha256:
  63bbc29f53d06adc5450cab2628430b67bd8feaf5ab8a578d1180fa60c2fb485

pre-hard-ROM raw super backup:
  /Volumes/SSDUSB/Smartisax/archive/2026-06-18-rom-cold-backups/backups/2026-06-17-before-hardrom-super/super-current-before-hardrom.img
sha256:
  f0e7d91c422e5467b0c628fea9a3824c8187b6079967cfa5171c17b9c92ca03a
```

## Restore Commands

Restore the v0.2 cold rollback image to its original project path:

```bash
rsync -rt --modify-window=2 \
  /Volumes/SSDUSB/Smartisax/archive/2026-06-18-rom-cold-backups/hard-rom/build/super-otatrust-v0.2-no-appstore-exact-current.sparse.img \
  hard-rom/build/

shasum -a 256 hard-rom/build/super-otatrust-v0.2-no-appstore-exact-current.sparse.img
```

Restore the pre-hard-ROM raw super backup:

```bash
rsync -rt --modify-window=2 \
  /Volumes/SSDUSB/Smartisax/archive/2026-06-18-rom-cold-backups/backups/2026-06-17-before-hardrom-super/super-current-before-hardrom.img \
  backups/2026-06-17-before-hardrom-super/

shasum -a 256 backups/2026-06-17-before-hardrom-super/super-current-before-hardrom.img
```

## Cleanup Record

On 2026-06-18, these Mac-local large files were removed after SSDUSB copy and
SHA256 verification:

```text
hard-rom/build/super-otatrust-v0.2-no-appstore-exact-current.sparse.img
backups/2026-06-17-before-hardrom-super/super-current-before-hardrom.img
```

Earlier on the same cleanup pass, raw/intermediate images were removed:

```text
hard-rom/build/super-otatrust-v0.4-debloat-exact-current.img
hard-rom/build/system-otatrust-v0.2-no-appstore.img
hard-rom/build/system-otatrust-v0.4-debloat.img
```

On 2026-06-18 after the v0.17-all build, Mac-local disk pressure was reduced
again. The v0.4 rollback sparse and v0.17-all next-test sparse were kept local.
These older unflashed sparse candidates were removed from the Mac working tree
and can be rebuilt from scripts/reports if needed:

```text
hard-rom/build/super-otatrust-systemui-certprobe-noop-exact-current.sparse.img
hard-rom/build/super-otatrust-v0.5-control-exact-current.sparse.img
hard-rom/build/super-otatrust-v0.6-settings-noop-exact-current.sparse.img
hard-rom/build/super-otatrust-v0.7-locale-filter-exact-current.sparse.img
hard-rom/build/super-otatrust-v0.8-darkmode-ui-exact-current.sparse.img
hard-rom/build/super-otatrust-v0.10-framework-locale-prune-exact-current.sparse.img
hard-rom/build/super-otatrust-v0.12-framework-res-noop-exact-current.sparse.img
hard-rom/build/super-otatrust-v0.17a-system-apk-only-locale-prune-exact-current.sparse.img
hard-rom/build/super-otatrust-v0.17b-product-system_ext-apk-only-locale-prune-exact-current.sparse.img
```

On 2026-06-18, a follow-up local cleanup retired the v0.17a/v0.17b verifier
partition intermediates and the small APK-locale-prune work directory. The
v0.4 rollback sparse and v0.17-all next-test sparse remain local.

```text
hard-rom/build/system-otatrust-v0.17a-system-apk-only-locale-prune.img
hard-rom/build/product-otatrust-v0.17b-product-system_ext-apk-only-locale-prune.img
hard-rom/build/system_ext-otatrust-v0.17b-product-system_ext-apk-only-locale-prune.img
hard-rom/work/apk-locale-prune/
```

Later on 2026-06-18, another Mac-local cleanup removed reproducible temporary
analysis/output directories while keeping the v0.4 rollback sparse, v0.17-all
next-test sparse, stock OTA package, OTA-extracted partition images, verifier
text reports, APK evidence, and the current `rom-static` source KB local.

```text
hard-rom/inspect/*/offline-*
hard-rom/inspect/*/offline-image-*
hard-rom/inspect/*/offline-system-image-*
hard-rom/inspect/*/smali-evidence-*
hard-rom/inspect/recovery-unpack/
hard-rom/noop-ota/
reverse/apkextractor/
reverse/smartisan-8.5.3-core/
third_party/lpunpack_and_lpmake_cmake/build/
apps/SmartisaxControls/build/
```

Later on 2026-06-18, after the v0.20a APK-only probe, another safe local
cleanup removed regenerated work/cache data while preserving the two direct
flash targets, the OTA zip, OTA-extracted partition images, APK evidence,
verifier reports, decoded source KB, and the retained graph JSON files.
SSDUSB was not mounted, so no large archive migration was attempted.

```text
hard-rom/work/apk-locale-prune/
reverse/smartisan-8.5.3-rom-static/graph-corpus/modification-critical/graph-input/
reverse/smartisan-8.5.3-rom-static/graph-corpus/feature-control/graph-input/
reverse/smartisan-8.5.3-rom-static/graph-corpus/modification-critical/graphify-out/cache/
reverse/smartisan-8.5.3-rom-static/graph-corpus/feature-control/graphify-out/cache/
*.tmp
*.pyc
.DS_Store
__pycache__/
```

Post-cleanup verification kept both local direct flash images intact:

```text
313ec839f962a6ed5fddadc8c2180f40912b86da4c40f27f90bcb75e2fd4bfc5  hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img
942da9469ccf9a24ff390912f26d76673415d2a500482d060a89c11847faf819  hard-rom/build/super-otatrust-v0.17-all-apk-only-locale-prune-exact-current.sparse.img
```

On 2026-06-19, after the v0.29 live PASS and Quark no-op APK offline work,
Mac-local free space was below the project cleanup threshold. SSDUSB was not
mounted, so no archive migration was attempted. These superseded sparse images
were removed from the Mac working tree:

```text
hard-rom/build/super-otatrust-systemui-certprobe-noop-on-v0.24-exact-current.sparse.img
hard-rom/build/super-otatrust-v0.11-native-darkmode-exact-current.sparse.img
hard-rom/build/super-otatrust-v0.11.1-native-darkmode-settings-row-exact-current.sparse.img
hard-rom/build/super-otatrust-v0.17-all-apk-only-locale-prune-exact-current.sparse.img
hard-rom/build/super-otatrust-v0.22-all-apk-only-locale-prune-exact-current.sparse.img
hard-rom/build/super-otatrust-v0.24-cleaner-apk-only-locale-prune-exact-current.sparse.img
hard-rom/build/super-otatrust-v0.25-settings-noop-on-v0.24-exact-current.sparse.img
hard-rom/build/super-otatrust-v0.26a.2-launcher-entry-hide-v2cert-cachebump-exact-current.sparse.img
hard-rom/build/super-otatrust-v0.26b-sara-launcher-entry-hide-v2cert-cachebump-exact-current.sparse.img
hard-rom/build/super-otatrust-v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump-exact-current.sparse.img
hard-rom/build/super-otatrust-v0.27-cloud-service-debloat-exact-current.sparse.img
hard-rom/build/super-otatrust-v0.28-wallet-handshaker-debloat-exact-current.sparse.img
```

Post-cleanup verification kept only the current live image and the fast rollback
image local:

```text
313ec839f962a6ed5fddadc8c2180f40912b86da4c40f27f90bcb75e2fd4bfc5  hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img
```

On 2026-06-20, after the v0.35 WebView M150 candidate was built and verified
offline, free space dropped below the 20 GiB cleanup threshold. The
regenerable v0.34 extraction work directory was removed, while v0.34 stable
sparse, v0.35 candidate images, manifests, and verifier evidence stayed local.

```text
removed:
  hard-rom/work/v0.34-system-b-ext4-grow-fec/
kept:
  hard-rom/build/super-otatrust-v0.34-system-b-ext4-grow-fec.sparse.img
  hard-rom/build/super-otatrust-v0.35-webview-m150-system-provider.sparse.img
  hard-rom/build/system-otatrust-v0.35-webview-m150-system-provider.img
  hard-rom/build/product-otatrust-v0.35-webview-m150-system-provider.img
free-space result:
  about 15 GiB -> about 28 GiB available on /System/Volumes/Data
```

On 2026-06-20, after v0.35.1 was built and manually verified offline, temporary
retained partition extracts and APK dump copies were removed. Superseded local
sparse images v0.29, v0.31, v0.32, and v0.33 were also removed because free
space again dropped below the 20 GiB threshold.

## 2026-07-19 Staged Bugfix Cleanup

At the user's request, available space was raised above 50 GiB before the
second `v0.media1-qcom-extractor-fallback` reproducibility build. The measured
result was 54,119,870,464 available bytes, or 50.403 GiB.

Retained and hash-rechecked:

```text
v0.4 rollback sparse
v0.kg2-torch-observer-null-guard sparse and system_b
v0.media1-qcom-extractor-fallback sparse and system_ext_b
KeyguardSmartisan stock, no-op, and torch-null-guard APKs
all scripts, manifests, lpdump files, and text evidence
```

## 2026-07-25 v0.media1 Candidate Retirement

After explicit user authorization, the two locally retained binary outputs for
the functionally rejected `v0.media1-qcom-extractor-fallback` candidate were
retired to restore local build headroom. No device, USB, ADB, or fastboot
operation was performed.

```text
removed:
  hard-rom/build/super-otatrust-v0.media1-qcom-extractor-fallback.sparse.img
    8,751,973,764 bytes
    sha256 ba8e92b30ed2176bc397edab9a43ce02c8a64863d66ecf9bc8c9a1288b8e2906
  hard-rom/build/system-ext-otatrust-v0.media1-qcom-extractor-fallback.img
    296,116,224 bytes
    sha256 fbf05504cd20ab3c47b4652b8bd4c55adc40cd437b2f36cc08cbbc77780433ff

retained evidence:
  v0.media1 SHA256SUMS files, lpdump files, scripts, manifests, inspect reports,
  the accepted v0.kg2 sparse/system_b baseline, and the v0.4 rollback sparse
```

The candidate remains reproducible from its retained evidence but is no longer
a local direct-flash target.

Removed as superseded or reproducible:

```text
super sparse images:
  v0.agent0.8 through v0.agent0.16
  v0.portal6g-rvfc-media-tail
  v0.agent0.16.1-portal-stop-status
  v0.kg2-keyguard-noop-on-agent016

system_b partition images:
  v0.agent0.9 through v0.agent0.16
  v0.agent0.16.1-portal-stop-status
  v0.kg2-keyguard-noop-on-agent016

generated data:
  all hard-rom/work contents
  hard-rom/inspect binary copies larger than 20 MiB
  five historical v0.26a/v0.26b/v0.26c offline verifier decompilation trees
  one historical v0.26a.1 device APK decompilation tree
  third_party/_downloads contents
  third_party/_venvs contents
  old TextBoom benchmark build directories
  historical hard-rom/build framework and OCR runtime outputs
  all historical hard-rom/build/apk outputs except the three Keyguard APKs
  extracted WebView donor tree (its source tarball remains local)
  Android SDK NDK 27.2.12479018 (reinstallable through SDK Manager)
```

The removed intermediate baselines retain scripts, fixed hashes, manifests, and
text reports, but must be rebuilt before re-running their image verifiers. The
current live rollback path does not depend on them: the accepted Keyguard torch
sparse and v0.4 cold rollback remain local.

The second build and independent offline verification temporarily regenerated
working data. Removing that exact media work directory plus the historical
offline decompilation trees first left 53,718,769,664 bytes (50.030 GiB)
available. The final verifier caused APFS headroom to fluctuate below the
threshold, so the additional historical generated outputs listed above were
retired. A subsequent background-space fluctuation again left only a narrow
margin, so the reinstallable local Android NDK 27.2.12479018 was also removed.
The final measurement was 56,343,130,112 bytes (52.474 GiB). These
removals are locally irreversible but reproducible from retained source images,
scripts, source archives, fixed hashes, manifests, and reports.

```text
removed:
  hard-rom/work/v0.35.1-webview-m150-browserchrome-deodex/source-v035-retained-slot1
  hard-rom/work/v0.35.1-webview-m150-browserchrome-deodex/manual-verify
  hard-rom/work/v0.35.1-webview-m150-browserchrome-deodex/*.apk
  hard-rom/build/super-otatrust-v0.29-sidebar-topbar-hide-exact-current.sparse.img
  hard-rom/build/super-otatrust-v0.31-webview-stock-near-noop-exact-current.sparse.img
  hard-rom/build/super-otatrust-v0.32-browserchrome-stock-near-noop-exact-current.sparse.img
  hard-rom/build/super-otatrust-v0.33-system-b-grow-noop.sparse.img
kept:
  hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img
  hard-rom/build/super-otatrust-v0.34-system-b-ext4-grow-fec.sparse.img
  hard-rom/build/super-otatrust-v0.35-webview-m150-system-provider.sparse.img
  hard-rom/build/super-otatrust-v0.35.1-webview-m150-browserchrome-deodex.sparse.img
free-space result:
  about 14 GiB -> about 39 GiB available on /System/Volumes/Data
```

On 2026-06-20, after the v0.38 Sidebar font OCR disabled candidate was built
and verified offline, free space again dropped below the 20 GiB threshold. The
latest v0.38 candidate, current stable v0.37b rollback, and v0.4 cold rollback
were kept. Superseded sparse/system/product intermediates were removed.

```text
removed:
  hard-rom/build/super-otatrust-v0.37a-textboom-live-system-base.sparse.img
  hard-rom/build/super-otatrust-v0.36.1-smartisax-shell-debloat-arsc-align.sparse.img
  hard-rom/build/super-otatrust-v0.35.2-webview-m150-clean-product-residue.sparse.img
  hard-rom/build/system-otatrust-v0.37a-textboom-live-system-base.img
  hard-rom/build/system-otatrust-v0.36.1-smartisax-shell-debloat-arsc-align.img
  hard-rom/build/system-otatrust-v0.33-system-b-grow-noop.img
  hard-rom/build/system-otatrust-v0.32-browserchrome-stock-near-noop.img
  hard-rom/build/product-otatrust-v0.35.1-webview-m150-browserchrome-deodex.img
  hard-rom/build/product-otatrust-v0.35-webview-m150-system-provider.img
  hard-rom/build/product-otatrust-v0.31-webview-stock-near-noop.img
kept:
  hard-rom/build/super-otatrust-v0.38-sidebar-font-ocr-disabled.sparse.img
  hard-rom/build/super-otatrust-v0.37b-textboom-live-system-libs-deodex.sparse.img
  hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img
  hard-rom/build/system-otatrust-v0.38-sidebar-font-ocr-disabled.img
  hard-rom/build/system-otatrust-v0.37b-textboom-live-system-libs-deodex.img
  hard-rom/build/product-otatrust-v0.35.2-webview-m150-clean-product-residue.img
free-space result:
  about 18 GiB -> about 48 GiB available on /System/Volumes/Data
```

On 2026-08-03, the `.5` Sidebar build needed more than the approximately
14 GiB available after removing derived `.2`/`.3` system images. APFS shared
extents meant those derived-image removals did not materially increase free
space. After the user's exact confirmation to delete the historical `.2`
sparse body, the 8,713,627,856-byte file was removed and free space rose to
about 23 GiB. Its manifest, hashes, build/live reports, and source remained;
the `.3`, current physical `.4`, v0.4 cold rollback, and accepted kg2 rollback
sparse images were preserved. Building `.5` then returned available space to
about 14 GiB.

```text
removed with explicit confirmation:
  hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.2.sparse.img
kept:
  hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.3.sparse.img
  hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.4.sparse.img
  hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.5.sparse.img
  hard-rom/build/super-otatrust-v0.kg2-torch-observer-null-guard.sparse.img
  hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img
free-space result:
  about 14 GiB -> about 23 GiB after deletion -> about 14 GiB after .5 build
```

## 2026-08-07 Single-Worktree And Two-ROM Cleanup

At the user's request, the local repository was consolidated to one `main`
branch and the default worktree. The default worktree's Sidebar `.5` source,
tools, and evidence were committed after its JVM, release, Python, and Agent
offline gates passed. Three dirty historical worktrees were preserved as Git
stashes before all auxiliary worktrees and unregistered fixture directories
were removed.

The local ROM policy was reduced to the original cold rollback and the latest
physical health-verified candidate. Both retained hashes were rechecked before
removing the superseded images:

```text
kept:
  hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img
    sha256 313ec839f962a6ed5fddadc8c2180f40912b86da4c40f27f90bcb75e2fd4bfc5
  hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.5.sparse.img
    sha256 ddd55d57bc91c656d4ca0ca46560aab30181e588cf2d485273e96e276731c129

removed while retaining scripts, manifests, hashes, and text evidence:
  hard-rom/build/super-otatrust-v0.kg2-torch-observer-null-guard.sparse.img
  hard-rom/build/super-otatrust-v0.kg2-native-dock-visual-restoration-v74.sparse.img
  hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.3.sparse.img
  hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.4.sparse.img
  hard-rom/build/system-otatrust-v0.kg2-torch-observer-null-guard.img
  hard-rom/build/system-otatrust-v0.sidebar-kotlin-rewrite.4.img
  hard-rom/build/system-otatrust-v0.sidebar-kotlin-rewrite.5.img

free-space result:
  about 22 GiB before consolidation -> about 82 GiB available
```

Sidebar `.5` is stable within the recorded flash, boot, package/UID,
Provider/window, delayed read-only, and short health gates. Pixel parity and
PIN/recent/dictionary interaction acceptance remain manual and must not be
upgraded to a full functional-acceptance claim.

## 2026-08-08 Sidebar OEM Restore Retention

After the user rejected `.5`'s visual/tool behavior, the current physical line
became `v0.sidebar-oem-restore`. It restores only Sidebar.apk to the direct
pre-Kotlin kg2 OEM payload and retains `.5`'s other eight logical partitions.
The following three sparse images remain local; no cleanup was performed:

```text
hard-rom/build/super-otatrust-v0.sidebar-oem-restore.sparse.img
  sha256 67f14b2e06381395c0dd4d6337112687ac6f8a4322019c40533d011be7568437
hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.5.sparse.img
  sha256 ddd55d57bc91c656d4ca0ca46560aab30181e588cf2d485273e96e276731c129
hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img
  sha256 313ec839f962a6ed5fddadc8c2180f40912b86da4c40f27f90bcb75e2fd4bfc5
```

The OEM restore passed flash, boot, exact package/UID/Binder/Provider/window,
and short process-health gates. Keep `.5` as the immediate Kotlin comparison
and v0.4 as the cold rollback until OEM visual/tool interaction is accepted.

## 2026-08-08 OEM Restore Sparse Retirement For Top Music .2

The user later gave the exact confirmation
`确认删除 v0.sidebar-oem-restore sparse 以构建 v0.sidebar-top-music.2`.
Before deletion, the sole target was resolved and rehashed:

```text
hard-rom/build/super-otatrust-v0.sidebar-oem-restore.sparse.img
size=8721090768
sha256=67f14b2e06381395c0dd4d6337112687ac6f8a4322019c40533d011be7568437
```

Only that sparse body was permanently removed; it was not moved to Trash and
is not directly recoverable. The OEM-restore system image, manifests, scripts,
and verification evidence remain, so the sparse can be rebuilt. The freed slot
was filled by `v0.sidebar-top-music.2`, which was subsequently confirmed and
flashed to B. The current three-image set is:

```text
hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img
hard-rom/build/super-otatrust-v0.sidebar-top-music.1.sparse.img
hard-rom/build/super-otatrust-v0.sidebar-top-music.2.sparse.img
```

The roles are now v0.4 cold rollback, `.1` immediate rollback, and `.2`
current physical image.

## 2026-08-09 Top Music .1 Sparse Retirement For .3

The user later precisely authorized deletion of
`v0.sidebar-top-music.1` sparse to build `v0.sidebar-top-music.3`. The exact
regular non-symlink target was 8,728,565,968 bytes with SHA-256
`7236b37a0e5e89080b7b9344bf73a3c835c5fdd45ed7c4c70e033a478403d365`.
It was permanently deleted and is not directly recoverable, while its scripts,
manifests, hashes, lpdump text, and verification reports remain.

The freed slot was filled by the independently offline-verified `.3` sparse:

```text
hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img
  sha256 313ec839f962a6ed5fddadc8c2180f40912b86da4c40f27f90bcb75e2fd4bfc5
hard-rom/build/super-otatrust-v0.sidebar-top-music.2.sparse.img
  sha256 112a9be45bf025aeeea5cbaaa4504b43c6e74a90318a4e83bed72185ecf82219
hard-rom/build/super-otatrust-v0.sidebar-top-music.3.sparse.img
  sha256 710136c17a172dec70fb6cc5b1cc71612955e6907d05cf01752d7443997f60d9
```

The roles are v0.4 cold rollback, `.2` verified direct rollback, and `.3`
current physical but rejected image. `.3` was exact-confirmed, flashed to B
slot, and booted on 2026-08-09, but delayed runtime evidence found repeated
`kotlin.enums.EnumEntriesKt` FATALs and background ANRs. No rollback has been
authorized or run; restoring `.2` requires a separate exact flash confirmation.

## 2026-08-09 Top Music .3 Sparse Retirement And .3.1 Offline PASS

The user supplied the exact phrase
`确认删除 v0.sidebar-top-music.3 sparse 以构建 v0.sidebar-top-music.3.1`.
Before deletion, the sole target was proved to be a regular non-symlink file,
8,744,581,356 bytes, with SHA-256
`710136c17a172dec70fb6cc5b1cc71612955e6907d05cf01752d7443997f60d9`.
It was permanently removed and is not directly recoverable; scripts,
manifests, hashes, lpdump files, and reports remain, so it can be rebuilt.

The freed slot was filled by the independently verified `.3.1` sparse. Its
transient raw system image was retired after verification. The current local
set is exactly three sparse images and zero raw bodies:

```text
hard-rom/build/apk/com.smartisanos.sidebar-top-music.3.1-v2cert.apk
  sha256 222374848286db995e99c60ad24061f145bdb42303c601f3cf7c19b6e5813700
hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img
  sha256 313ec839f962a6ed5fddadc8c2180f40912b86da4c40f27f90bcb75e2fd4bfc5
hard-rom/build/super-otatrust-v0.sidebar-top-music.2.sparse.img
  sha256 112a9be45bf025aeeea5cbaaa4504b43c6e74a90318a4e83bed72185ecf82219
hard-rom/build/super-otatrust-v0.sidebar-top-music.3.1.sparse.img
  sha256 1677e1a3c80b8d3d70cd11277653cc064b9ced5ea6148abf5e821826b9e066c4
```

`.3.1` build, independent image, frozen flash-ready, and connected preflight
gates pass. It was subsequently exact-confirmed and flashed to the physical B
slot: 9/9 writes completed in 231.773 seconds, `misc` erased, boot reached
`1|_b|stopped|orange`, exact live APK/services hashes matched, and boot-
Keyguard plus three process-health windows, including a five-minute delayed
check, passed. It is now the current
physical image; `.2` remains the direct rollback. No `/data` clear occurred.

## Permanent Local Large-Image Cap

As corrected on 2026-08-09, the project has an at-rest hard cap of three large
ROM image bodies under `hard-rom/build/`. The count includes both directly
flashable `super-*.sparse.img` files and raw partition `*.img` intermediates.
The three retained roles are:

1. the image currently flashed on the physical B slot;
2. one known rollback image;
3. at most one pending or comparison candidate.

Before any builder creates a raw partition or sparse super, count both forms.
Raw images may exist transiently during an active build and independent
verification, but must be retired after the resulting sparse is accepted; they
can be re-extracted from that sparse. Effective 2026-08-11, an explicit request
to build a new ROM also authorizes bounded automatic cleanup when all three
roles are occupied. Run
`tools/r2-retire-oldest-rom-body.sh --current-physical <variant> --execute`;
it may permanently delete only the unique oldest local sparse that is not the
current physical image and whose full SHA-256 matches its retained sparse
manifest. Raw images, tied/invalid birth times, a missing or mismatched
manifest, or no eligible non-current sparse stop the build for user review.
Retiring a binary body does not retire its source: keep builder/verifier
scripts, manifests, SHA-256 values, and text evidence. Never auto-delete the
current physical body, cold archives, or the stock OTA ZIP under `stock-ota/`;
the latter is a source archive outside the build directory and is not a build-
image slot.

The shared Sidebar builder enforces this before producing output by counting
all `hard-rom/build/*.img` bodies; this includes sparse supers because their
names also end in `.img`.

The 2026-08-09 audit found that the older wording counted only sparse supers.
It therefore allowed three retained sparse bodies plus four raw `system-*.img`
intermediates, seven large image files in total. The sparse set itself is
correct: v0.4 is the cold rollback, `.1` is the immediate rollback, and `.2`
is the physical B-slot image. The 2026-08-09 audit initially found these four
raw bodies:

```text
hard-rom/build/system-otatrust-v0.sidebar-oem-restore.img
hard-rom/build/system-otatrust-v0.sidebar-top-music.0.img
hard-rom/build/system-otatrust-v0.sidebar-top-music.1.img
hard-rom/build/system-otatrust-v0.sidebar-top-music.2.img
```

Each raw body was 3,250,384,896 bytes. The user then supplied the exact cleanup
authorization naming all four raw variants and the three sparse bodies to
retain. All four raw paths were rehashed against their manifests and
permanently deleted. Their logical total was 13,001,539,584 bytes (12.109 GiB).
Because the files shared APFS clone extents, filesystem free space increased by
3.217 GiB rather than their full logical size; available space ended at
59.717 GiB. The raw SHA256SUMS files, scripts, manifests, and text evidence
remain. Full post-cleanup hashing accepted the exact retained set:

```text
313ec839f962a6ed5fddadc8c2180f40912b86da4c40f27f90bcb75e2fd4bfc5  super-otatrust-v0.4-debloat-exact-current.sparse.img
7236b37a0e5e89080b7b9344bf73a3c835c5fdd45ed7c4c70e033a478403d365  super-otatrust-v0.sidebar-top-music.1.sparse.img
112a9be45bf025aeeea5cbaaa4504b43c6e74a90318a4e83bed72185ecf82219  super-otatrust-v0.sidebar-top-music.2.sparse.img
result=PASS_RETAINED_THREE_SPARSE_AFTER_RAW_CLEANUP
```

## 2026-08-10 Top Music .3.1 Sparse Retirement

After the user selected the exact target with `删除.3.1`, the following unique
regular, non-symlink sparse image was permanently deleted:

```text
hard-rom/build/super-otatrust-v0.sidebar-top-music.3.1.sparse.img
size: 8744581356 bytes
sha256: 1677e1a3c80b8d3d70cd11277653cc064b9ced5ea6148abf5e821826b9e066c4
```

This was a permanent filesystem deletion, not a move to Trash, so the sparse
body is not directly recoverable. Reconstructive evidence remains, including
the `.3.1` APK, SHA256SUMS, builder, verifier, inspect directory, manifests,
hashes, reports, and source.

Full post-deletion hashing accepted the exact retained set:

```text
313ec839f962a6ed5fddadc8c2180f40912b86da4c40f27f90bcb75e2fd4bfc5  super-otatrust-v0.4-debloat-exact-current.sparse.img
4a17544c2857531a982a20458cc87925975c775e075bddc3a6e866aa366baa5a  super-otatrust-v0.sidebar-top-music.3.2.sparse.img
result=PASS_RETAINED_TWO_SPARSE_AFTER_TOP_MUSIC_3_1_RETIREMENT
```

Exactly two large ROM bodies and zero raw images now remain under
`hard-rom/build/`, leaving one candidate slot free. No ROM was built and no
physical device, ADB/fastboot, reboot, setting, or `/data` mutation was used.

## 2026-08-10 Top Music .3.3 Offline Candidate Retention

The lyric-motion repair was built from current physical baseline
`super-otatrust-v0.sidebar-top-music.3.2.sparse.img` and frozen as the pending
candidate:

```text
hard-rom/build/super-otatrust-v0.sidebar-top-music.3.3.sparse.img
size: 8759568632 bytes
sha256: a2b61d651ea6ddc10ae406f2c158f870b8f5973fe3c136c7dee30e0900ab7a7f
system_b sha256: 476e6bf5bb36c0962a1cbdf972e4938c59ea156c5ae0cd0611af5767a51975ce
APK sha256: 0dfb91af85cf4c92f5db6e5028598eb1f1b5a02933f148ccb10e00645743cf67
```

The build, independent AVB/FEC/ext4 and nine-extent image verification, and
frozen offline flash-ready verification passed. The accepted ext4 image has
20,140 free 4 KiB blocks. Its raw `system_b` intermediate was retired after
independent verification.

Evidence:

- `hard-rom/inspect/v0.sidebar-top-music.3.3/build-v0.sidebar-top-music.3.3-20260810-201033.txt`;
- `hard-rom/inspect/v0.sidebar-top-music.3.3/verify-v0.sidebar-top-music.3.3-apk-20260810-200944.txt`;
- `hard-rom/inspect/v0.sidebar-top-music.3.3/verify-v0.sidebar-top-music.3.3-offline-image-20260810-201435.txt`;
- `hard-rom/inspect/v0.sidebar-top-music.3.3/verify-v0.sidebar-top-music.3.3-flash-ready-20260810-201703.txt`.

Full frozen inventory:

```text
313ec839f962a6ed5fddadc8c2180f40912b86da4c40f27f90bcb75e2fd4bfc5  super-otatrust-v0.4-debloat-exact-current.sparse.img
4a17544c2857531a982a20458cc87925975c775e075bddc3a6e866aa366baa5a  super-otatrust-v0.sidebar-top-music.3.2.sparse.img
a2b61d651ea6ddc10ae406f2c158f870b8f5973fe3c136c7dee30e0900ab7a7f  super-otatrust-v0.sidebar-top-music.3.3.sparse.img
sparse_count=3
raw_count=0
result=PASS_OFFLINE_FLASH_READY_SIDEBAR_TOP_MUSIC_3_3
```

The at-rest cap is full: v0.4 cold rollback, physical `.3.2`, and pending
`.3.3`. No physical device, ADB/fastboot, flash, reboot, setting write, or
`/data` mutation was used.

## 2026-08-10 Top Music .3.3 Physical Promotion

After exact confirmation, `.3.3` passed connected preflight and fastboot
`current-slot=b`, `unlocked=yes`, `is-userspace=no` guards. All 9/9 sparse
chunks wrote in 228.311 seconds, `misc` was erased, and the device rebooted to
`1|_b|stopped|orange`. Exact live Sidebar APK and retained services.jar hashes,
UID 1000, system_server binding, four providers/windows, normal boot Keyguard,
root, and SELinux Enforcing pass. PID 3257 stayed stable through immediate and
approximately five-minute delayed health windows with zero target crash/ANR,
fatal, or ABI-error markers.

The retained three-body set is unchanged, but its roles are now:

```text
v0.4     cold rollback
.3.2     direct rollback
.3.3     current physical B-slot image
raw      0
```

No `/data` clear, setting write, unlock/input injection, or image deletion was
performed. The user later accepted physical `.3.3` lyric motion. The `.3.4`
thumb-free/thicker progress revision remains APK-only because this exact
three-body set fills the retention cap; no `.3.4` ROM or raw image was created.
Broader physical progress/control/tool interaction acceptance remains manual.

## 2026-08-10 Top Music .3.2 Sparse Retirement

The user gave the exact destructive authorization `删除 .3.2`. Before deletion,
the target was resolved as one regular, non-symlink file with one hard link:

```text
path: hard-rom/build/super-otatrust-v0.sidebar-top-music.3.2.sparse.img
size: 8752072940 bytes
sha256: 4a17544c2857531a982a20458cc87925975c775e075bddc3a6e866aa366baa5a
```

That exact sparse body was permanently deleted rather than moved to Trash, so
it is no longer a directly recoverable local rollback. Its APK, build and
retention SHA256SUMS files, lpdump, scripts, manifests, and inspect reports were
preserved as reconstructive evidence.

Post-deletion inventory and full retained-image hashing passed:

```text
target=.3.2 sparse absent
313ec839f962a6ed5fddadc8c2180f40912b86da4c40f27f90bcb75e2fd4bfc5  super-otatrust-v0.4-debloat-exact-current.sparse.img
a2b61d651ea6ddc10ae406f2c158f870b8f5973fe3c136c7dee30e0900ab7a7f  super-otatrust-v0.sidebar-top-music.3.3.sparse.img
image_body_count=2
sparse_count=2
raw_count=0
available_filesystem_space=84GiB
result=PASS_RETAINED_TWO_SPARSE_AFTER_TOP_MUSIC_3_2_RETIREMENT
```

The retained roles are v0.4 cold rollback and current physical `.3.3`; one
candidate slot is free for a later `.3.4` ROM build. No phone, USB, ADB,
fastboot, flash, reboot, setting write, or `/data` mutation occurred.

Fresh inventory-aware APK verification evidence:

- `hard-rom/inspect/v0.sidebar-top-music.3.4/verify-v0.sidebar-top-music.3.4-apk-20260810-213119.txt`.

## 2026-08-10 Top Music .3.4 Offline Candidate Retention

After the `.3.2` sparse retirement freed one candidate slot, the user requested
an offline `.3.4` ROM build from current physical `.3.3`. The first build
stopped safely because the resulting filesystem had 18,310 free 4 KiB blocks,
below the initial strict `>19000` guard. That attempt retained no sparse or raw
candidate. The replacement consumes about 1,830 blocks from `.3.3`'s verified
20,140-block baseline, so the candidate-specific floor was changed to
`>18000` and the complete build and verification loop was rerun from scratch.

The accepted retained candidate is:

```text
hard-rom/build/super-otatrust-v0.sidebar-top-music.3.4.sparse.img
size: 8767064312 bytes
sha256: 8ebde0783efe531a859fca8c7a5c12ae7aa720fb2492b1b7f66e7869e3cfde15
system_b sha256: 79a4c2ed60596bd89d6fee1b0e59222aa30c27d0e691d81ae431eca720e4ce87
APK sha256: 54c27d35de7624f6ef8ff202658b4039e2770f99fcb31c8f40b0da904d47fa0b
classes2.dex sha256: 228b83730a6c7c6e422ac55c43eec7cb85018865d37638c78837b55fa0839a5a
final ext4 free blocks: 18310 x 4096 bytes
```

Build, APK isolation, independent AVB/FEC/ext4 and all-nine-extent image
verification, raw retirement, and frozen offline flash-ready verification pass:

```text
result=PASS_BUILD_SIDEBAR_TOP_MUSIC_3_4_WITH_TRANSIENT_RAW_RETIRED
result=PASS_APK_SIDEBAR_TOP_MUSIC_3_4_PROGRESS_VISUAL
result=PASS_OFFLINE_IMAGE_SIDEBAR_TOP_MUSIC_3_4
result=PASS_OFFLINE_FLASH_READY_SIDEBAR_TOP_MUSIC_3_4
```

Evidence:

- `hard-rom/inspect/v0.sidebar-top-music.3.4/build-v0.sidebar-top-music.3.4-20260810-214330.txt` (safe threshold stop);
- `hard-rom/inspect/v0.sidebar-top-music.3.4/build-v0.sidebar-top-music.3.4-20260810-214528.txt` (accepted build);
- `hard-rom/inspect/v0.sidebar-top-music.3.4/verify-v0.sidebar-top-music.3.4-offline-image-20260810-214925.txt`;
- `hard-rom/inspect/v0.sidebar-top-music.3.4/verify-v0.sidebar-top-music.3.4-apk-20260810-215244.txt`;
- `hard-rom/inspect/v0.sidebar-top-music.3.4/verify-v0.sidebar-top-music.3.4-flash-ready-20260810-220228.txt` (fresh final rehash).

The full retained inventory is now:

```text
313ec839f962a6ed5fddadc8c2180f40912b86da4c40f27f90bcb75e2fd4bfc5  super-otatrust-v0.4-debloat-exact-current.sparse.img
a2b61d651ea6ddc10ae406f2c158f870b8f5973fe3c136c7dee30e0900ab7a7f  super-otatrust-v0.sidebar-top-music.3.3.sparse.img
8ebde0783efe531a859fca8c7a5c12ae7aa720fb2492b1b7f66e7869e3cfde15  super-otatrust-v0.sidebar-top-music.3.4.sparse.img
image_body_count=3
sparse_count=3
raw_count=0
```

The roles are v0.4 cold rollback, `.3.3` current physical, and `.3.4` pending;
the at-rest cap is full. No phone, USB, ADB, fastboot, connected preflight,
flash, reboot, setting write, or `/data` mutation occurred.

## 2026-08-10 Top Music .3.4 Physical Promotion

After the exact user confirmation `确认刷入 v0.sidebar-top-music.3.4 B 槽`, the
frozen candidate passed connected preflight and fastboot `current-slot=b`,
`unlocked=yes`, and `is-userspace=no` guards. All 9/9 sparse chunks wrote in
228.741 seconds, `misc` was erased, and the device rebooted to
`1|_b|stopped|orange`.

The exact live Sidebar APK hash is
`54c27d35de7624f6ef8ff202658b4039e2770f99fcb31c8f40b0da904d47fa0b`;
the retained services.jar hash is
`cb534702bc58ff6f541af51efa63fe0aea05ddd386a1621880be5c7db5f3a0d8`.
PackageManager signing v3/shared UID 1000, PID 3210, system_server binding,
four Providers/windows, root, SELinux Enforcing, and boot Keyguard pass.
Immediate and approximately five-minute delayed health windows kept PID 3210
stable with zero target crash/ANR, fatal, or ABI errors:

```text
result=PASS_FASTBOOT_GUARD_SIDEBAR_TOP_MUSIC_3_4
result=PASS_FLASH_COMMANDS_SIDEBAR_TOP_MUSIC_3_4
result=PASS_BOOT_WAIT_SIDEBAR_TOP_MUSIC_3_4
result=PASS_READ_ONLY_SIDEBAR_TOP_MUSIC_3_4_BOOT_KEYGUARD
result=PASS_POST_FLASH_HEALTH_SIDEBAR_TOP_MUSIC_3_4
```

The retained roles are now:

```text
v0.4  cold rollback
.3.3  direct rollback
.3.4  current physical B-slot image
raw   0
```

Evidence:

- `hard-rom/inspect/v0.sidebar-top-music.3.4/flash-v0.sidebar-top-music.3.4-20260810-221020.txt`;
- `hard-rom/inspect/v0.sidebar-top-music.3.4/boot-wait-v0.sidebar-top-music.3.4-20260810-221020.txt`;
- `hard-rom/inspect/v0.sidebar-top-music.3.4/verify-v0.sidebar-top-music.3.4-device-read-only-20260810-221533.txt`;
- `hard-rom/inspect/v0.sidebar-top-music.3.4/health-v0.sidebar-top-music.3.4-20260810-221542.txt`;
- `hard-rom/inspect/v0.sidebar-top-music.3.4/health-v0.sidebar-top-music.3.4-20260810-222035.txt`.
- `hard-rom/inspect/v0.sidebar-top-music.3.4/health-v0.sidebar-top-music.3.4-20260810-222629.txt` (final delivery audit).

No `/data` clear, setting write, unlock/input injection, or image deletion was
performed. This closes flash, boot, exact artifact/framework, and delayed
process-health gates only. Thumb-free progress visuals, physical dragging,
transport/control behavior, and the three One Step tools remain manual gates.

## 2026-08-11 v0.4 Cold-Rollback Sparse Retirement

The user explicitly requested `删掉0.4镜像`. Before deletion, the exact target
was resolved inside `hard-rom/build/` as one regular, non-symlink file with one
hard link:

```text
path: hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img
size: 8602852916 bytes
sha256: 313ec839f962a6ed5fddadc8c2180f40912b86da4c40f27f90bcb75e2fd4bfc5
```

Only that sparse body was permanently deleted. It was not moved to Trash and
is not directly recoverable. Scripts, manifests, fixed hashes, and historical
text evidence were retained. No `.3.3`/`.3.4` body, APK, report, or source file
was removed.

Fresh post-deletion inventory and full retained-image hashing passed:

```text
v0.4_sparse=absent
a2b61d651ea6ddc10ae406f2c158f870b8f5973fe3c136c7dee30e0900ab7a7f  super-otatrust-v0.sidebar-top-music.3.3.sparse.img
8ebde0783efe531a859fca8c7a5c12ae7aa720fb2492b1b7f66e7869e3cfde15  super-otatrust-v0.sidebar-top-music.3.4.sparse.img
image_body_count=2
sparse_count=2
raw_count=0
free_slots=1
result=PASS_RETAINED_TWO_SPARSE_AFTER_V04_RETIREMENT
```

At that historical checkpoint, the retained roles were direct rollback `.3.3`
and current physical `.3.4`.
The v0.2 no-appstore cold archive remains documented under the SSDUSB section;
it must be restored before it can be used. No phone, USB, ADB, fastboot,
flash, reboot, setting write, or `/data` mutation occurred.

## 2026-08-11 Top Music .3.3 Sparse Retirement

The user explicitly requested deletion of `.3.3` before building a new ROM.
The exact regular, non-symlink target was rechecked immediately before
permanent deletion:

```text
path: hard-rom/build/super-otatrust-v0.sidebar-top-music.3.3.sparse.img
size: 8759568632 bytes
sha256: a2b61d651ea6ddc10ae406f2c158f870b8f5973fe3c136c7dee30e0900ab7a7f
hard_links: 1
```

Only that sparse body was deleted. APKs, scripts, manifests, hashes, reports,
and source were retained. The current physical `.3.4` sparse was then fully
rehashed as
`8ebde0783efe531a859fca8c7a5c12ae7aa720fb2492b1b7f66e7869e3cfde15`.
No device access or other cleanup occurred.

## 2026-08-11 MusicPlayer Dark Mode .0 Sparse Candidate

`v0.musicplayer-darkmode.0` was built from current physical `.3.4` after the
`.3.3` retirement opened two image-body slots. The build temporarily held raw
`system_b` plus the new sparse, never exceeded the 3-body cap, and retired raw
after independent verification.

```text
apk_sha256=c743c33e379710a3e936c0ade22608148e1a905461aa167b37a186bd9919fb21
system_b_sha256=fd83dca31244c21d5dc657a596c71008ca06afeb4fe168889c77a227a4bf1936
sparse_sha256=7683ff3acbf612623306bd5fe491864445db84d49374954395e0c2e613b79e25
sparse_size=8787511544
final_free_blocks=13318
result=PASS_OFFLINE_FLASH_READY_MUSICPLAYER_DARKMODE_0
```

At that checkpoint, the authoritative static inventory was current
physical/direct rollback `.3.4` plus pending MusicPlayer `.0`: two sparse,
zero raw, one free slot. `.3.3` and v0.4 were absent. PackageManager, boot, and
visual acceptance were still separate gates.

## 2026-08-11 MusicPlayer Dark Mode .0 Physical Promotion

After the user's exact `确认刷入 v0.musicplayer-darkmode.0 B 槽`, connected
preflight rehashed the candidate and `.3.4` rollback, accepted the frozen
offline report, and observed a healthy `_b` device. Fastboot then proved
`current-slot=b`, `unlocked=yes`, and `is-userspace=no`. All 9/9 sparse chunks
wrote in 230.194 seconds, `misc` erased, and reboot completed.

The boot gate reached `1|_b|stopped|orange`. PackageManager resolves
`/system/priv-app/MusicPlayer/MusicPlayer.apk`, version `80001/8.1.0`, with no
`/data/app` shadow. The live APK SHA-256 is exactly
`c743c33e379710a3e936c0ade22608148e1a905461aa167b37a186bd9919fb21`.
Root, SELinux Enforcing, Keyguard focus with Launcher behind it, immediate
health, and an approximately five-minute delayed health window pass. In the
delayed window MusicPlayer PID `6610` remained stable for ten seconds; target
crash/ANR, crash-buffer, and package-parse counts remained zero.

The retained roles are now:

```text
v0.musicplayer-darkmode.0  current physical B-slot image
v0.sidebar-top-music.3.4   direct local rollback
raw                        0
free_slots                 1
```

Evidence:

- `hard-rom/inspect/v0.musicplayer-darkmode.0/flash-v0.musicplayer-darkmode.0-20260811-182242.txt`;
- `hard-rom/inspect/v0.musicplayer-darkmode.0/boot-wait-v0.musicplayer-darkmode.0-20260811-182242.txt`;
- `hard-rom/inspect/v0.musicplayer-darkmode.0/verify-v0.musicplayer-darkmode.0-device-read-only-20260811-182757.txt`;
- `hard-rom/inspect/v0.musicplayer-darkmode.0/health-v0.musicplayer-darkmode.0-20260811-182917.txt`;
- `hard-rom/inspect/v0.musicplayer-darkmode.0/verify-v0.musicplayer-darkmode.0-device-read-only-20260811-183415.txt`;
- `hard-rom/inspect/v0.musicplayer-darkmode.0/health-v0.musicplayer-darkmode.0-20260811-183416.txt`.

No `/data` clear, settings write, launch, unlock, touch input, or image cleanup
occurred. Real night-mode rendering remains a separate manual gate.

## 2026-08-11 MusicPlayer Dark Mode .0 Runtime Rejection And .1 Candidate

The earlier `.0` health checks ran before the app's main activity was launched.
After the user launched MusicPlayer, three APP CRASH exit records showed a
deterministic `Resources$NotFoundException` chain. The final missing file was
`res/drawable-xxhdpi/tabbar_style_white.png`; `.0` instead retained the stock
version-qualified ZIP path `res/drawable-xxhdpi-v4/tabbar_style_white.png`.
The new closure audit compared `.0` with the APK rebuilt alongside its resource
table and rejected the hybrid with 931 missing reference paths, 931 stale extra
paths, and 410 common-path byte mismatches.

`v0.musicplayer-darkmode.1` was therefore rebuilt from the live-proven `.3.4`
sparse, not from rejected `.0`. Its APK promotes the entire 1645-member rebuilt
`res/*` tree together with `resources.arsc`; the candidate/reference closure is
0 missing, 0 extra, and 0 byte mismatches. Manifest, all dex, package version,
stock public IDs, and the 4096-byte OEM v2/v3 carrier remain preserved.

```text
apk_sha256=70fe7e478974ab94520b0eb5f4ad9438d0d56d51864219fc0112fa7bd1c4f4ee
system_b_sha256=3c4d07f4e6161c0425306c61b9080ed5c9cdb99ebf3b0816a03dbea316a440ca
sparse_sha256=c20a92f93713f404aab72556f1db239c2b9c7cdc8493f15e0a6a2e39c8944679
sparse_size=8787486968
final_free_blocks=13324
result=PASS_OFFLINE_APK_ONLY_MUSICPLAYER_DARKMODE_1_RESOURCE_TREE_CLOSURE
result=PASS_OFFLINE_IMAGE_MUSICPLAYER_DARKMODE_1
result=PASS_OFFLINE_FLASH_READY_MUSICPLAYER_DARKMODE_1
```

The transient raw `system_b` was retired after independent verification. The
static retained roles are current physical but rejected `.0`, direct rollback
`.3.4`, and pending `.1`: three sparse, zero raw, zero free slots. No device,
USB, ADB, fastboot, flash, reboot, setting write, or `/data` mutation occurred
during the `.1` build. Connected preflight was not run. A future flash requires
the exact phrase `确认刷入 v0.musicplayer-darkmode.1 B 槽`.

Evidence:

- `hard-rom/inspect/musicplayer-darkmode-1-apk-only/verify-musicplayer-darkmode-1-apk-20260811-185516.txt`;
- `hard-rom/inspect/v0.musicplayer-darkmode.1/build-v0.musicplayer-darkmode.1-20260811-185453.txt`;
- `hard-rom/inspect/v0.musicplayer-darkmode.1/verify-v0.musicplayer-darkmode.1-offline-image-20260811-185836.txt`;
- `hard-rom/inspect/v0.musicplayer-darkmode.1/verify-v0.musicplayer-darkmode.1-flash-ready-20260811-190034.txt`.

## 2026-08-11 MusicPlayer Dark Mode .1 Physical Promotion

After the exact confirmation `确认刷入 v0.musicplayer-darkmode.1 B 槽`, the
connected preflight rehashed candidate `.1` and direct rollback `.3.4`,
accepted the frozen flash-ready evidence, and observed the live device at
`1|_b|stopped|orange` with root available and SELinux Enforcing. The first
ADB service reboot request remained hung while the device stayed online; its
host process was stopped without a device write. The authorized root reboot
request then completed after a delayed transition into bootloader fastboot.

The mandatory fastboot guard returned `current-slot=b`, `unlocked=yes`, and
`is-userspace=no`. All 9/9 sparse chunks wrote in 229.615 seconds, `misc`
erase returned OK, reboot returned OK, and boot reached
`1|_b|stopped|orange`. PackageManager resolves
`/system/priv-app/MusicPlayer/MusicPlayer.apk` at version `80001/8.1.0`, with
APK SHA-256
`70fe7e478974ab94520b0eb5f4ad9438d0d56d51864219fc0112fa7bd1c4f4ee`
and no `/data/app` shadow. Root, SELinux Enforcing, shown Keyguard with
Launcher behind it, and a 10-second PID `4912` stability window passed with
zero target crash/ANR, crash-buffer, or package-parse markers.

The retained bodies are now current physical `.1`, direct rollback `.3.4`,
and rejected comparison `.0`: three sparse, zero raw, zero free slots. No
image was deleted or archived. No `/data` clear, settings write, unlock,
touch input, or automatic app launch occurred. Main-activity launch stability
and real night-mode rendering remain separate manual gates.

Evidence:

- `hard-rom/inspect/v0.musicplayer-darkmode.1/verify-v0.musicplayer-darkmode.1-flash-ready-20260811-190533.txt`;
- `hard-rom/inspect/v0.musicplayer-darkmode.1/flash-v0.musicplayer-darkmode.1-20260811-191522.txt`;
- `hard-rom/inspect/v0.musicplayer-darkmode.1/boot-wait-v0.musicplayer-darkmode.1-20260811-191522.txt`;
- `hard-rom/inspect/v0.musicplayer-darkmode.1/verify-v0.musicplayer-darkmode.1-device-read-only-20260811-192223.txt`;
- `hard-rom/inspect/v0.musicplayer-darkmode.1/health-v0.musicplayer-darkmode.1-20260811-192227.txt`.

## 2026-08-11 MusicPlayer Dark Mode .2 APK-Only Candidate

`v0.musicplayer-darkmode.2` is an APK-only targeted visual repair generated
after the user-opened `.1` screenshot audit. It does not build a raw partition
or sparse super and therefore leaves the authoritative retained inventory at
three sparse bodies and zero raw bodies.

```text
apk=hard-rom/build/apk/com.smartisanos.music-darkmode.2-v2cert.apk
apk_sha256=aab408c3cf5b5b6e6b78a8b5cbfa86be95518c692fbc1fe7dea616eae18c2e05
apk_size_bytes=20429365
resource_members=1656
resource_tree_closure=0_missing_0_extra_0_mismatch
result=PASS_OFFLINE_APK_ONLY_MUSICPLAYER_DARKMODE_2_TARGETED_POLISH
image_body_count=3
raw_count=0
free_slots=0
```

The candidate targets queue/item surfaces, album/artist information headers,
the playback layout/TitleBar and `AudioPlayerText`, plus repeat/shuffle and
playback/list-overflow contrast. Manifest, all dex, all non-resource carrier
members, stock public IDs, package/version, and the stock APK v2 block are
preserved. The normal payload digest check remains intentionally invalid after
resource replacement; the copied v2 block is a PackageManager certificate
carrier, not a valid whole-payload signature. No USB, ADB, fastboot, device
setting, `/data`, ROM image, retained image, or physical UI state was touched.

## 2026-08-11 Guarded Oldest-Body Retirement And MusicPlayer .2 ROM

The user explicitly requested that the oldest retained ROM be cleaned, that
future explicitly requested ROM builds automatically apply the same bounded
cleanup when the cap is full, and that `.2` be promoted to a flash-ready ROM.
The new `tools/r2-retire-oldest-rom-body.sh` treats local filesystem birth time
as the ordering source, excludes the declared current physical sparse, refuses
any raw/ambiguous/missing-manifest/hash-mismatch state, and is dry-run unless
`--execute` is supplied. At the full three-sparse/zero-raw state it uniquely
selected `.3.4`, then verified its fixed manifest hash before deletion:

```text
retired_body=hard-rom/build/super-otatrust-v0.sidebar-top-music.3.4.sparse.img
retired_size_bytes=8767064312
retired_sha256=8ebde0783efe531a859fca8c7a5c12ae7aa720fb2492b1b7f66e7869e3cfde15
deletion_mode=permanent
result=PASS_PERMANENT_RETIRE_OLDEST_ROM_BODY
report=hard-rom/inspect/image-retention/retire-oldest-rom-body-20260811-205909.txt
```

The binary body cannot be restored by undelete; it is reconstructible from the
preserved APK, builder/verifier scripts, manifests, hashes, and reports. The
current physical `.1`, rejected comparison `.0`, source OTA archives, cold
archives, and all non-body evidence were untouched.

`.2` was then built from the exact current physical `.1` sparse. The public
`.1` MusicPlayer inode is retained at a hidden non-`.apk` path for shared-block
ext4 safety, while the targeted `.2` APK becomes the public package payload.

```text
source_sparse_sha256=c20a92f93713f404aab72556f1db239c2b9c7cdc8493f15e0a6a2e39c8944679
source_system_b_sha256=3c4d07f4e6161c0425306c61b9080ed5c9cdb99ebf3b0816a03dbea316a440ca
apk_sha256=aab408c3cf5b5b6e6b78a8b5cbfa86be95518c692fbc1fe7dea616eae18c2e05
system_b_sha256=95278d2a128b1bb8fe7db4a2058666ac84875e47b31ab608a7e6c5757ec6168d
sparse=hard-rom/build/super-otatrust-v0.musicplayer-darkmode.2.sparse.img
sparse_size_bytes=8807913736
sparse_sha256=1eadf884cd52a0773df9eabafd3f118ddb2c975d899a0731211ec31f13d5f1ea
final_free_blocks=8336
result=PASS_BUILD_MUSICPLAYER_DARKMODE_2
result=PASS_OFFLINE_IMAGE_MUSICPLAYER_DARKMODE_2
result=PASS_OFFLINE_FLASH_READY_MUSICPLAYER_DARKMODE_2
```

Independent verification covers APK closure/carrier invariants, AVB/FEC/ext4,
the hidden `.1` inode, nine exact logical extents, unchanged non-system_b
partitions, transient-raw retirement, and a final frozen rehash of `.0`, `.1`,
`.2`, and the APK. At rest the inventory was exactly rejected `.0`, then-current
physical/direct rollback `.1`, and pending `.2`: three sparse, zero raw. No
USB, ADB, fastboot, reboot, setting, `/data`, unlock, touch, or device action
occurred during that offline build. The later exact-confirmed flash is recorded
in the following section.

Evidence:

- `hard-rom/inspect/v0.musicplayer-darkmode.2/build-v0.musicplayer-darkmode.2-20260811-210105.txt`;
- `hard-rom/inspect/v0.musicplayer-darkmode.2/verify-v0.musicplayer-darkmode.2-offline-image-20260811-210452.txt`;
- `hard-rom/inspect/v0.musicplayer-darkmode.2/verify-v0.musicplayer-darkmode.2-flash-ready-20260811-211335.txt`;
- `hard-rom/build/system-otatrust-v0.musicplayer-darkmode.2.retention.txt`.

## 2026-08-11 MusicPlayer Dark Mode .2 B-Slot Flash

The exact phrase `确认刷入 v0.musicplayer-darkmode.2 B 槽` authorized connected
preflight and the guarded B-slot flash. The first attempt stopped before any
device mutation because the global preflight still pointed at the already
retired `.3.4` rollback body. The rollback mapping was narrowed to the retained
`.1` sparse and its fixed SHA-256, then the same exact wrapper was rerun.

Connected preflight and the fastboot `b/yes/no` guard passed. All 9/9 sparse
chunks wrote in 232.963 seconds, `misc` erase and reboot returned OK, and boot
reached `1|_b|stopped|orange`. PackageManager resolves
`/system/priv-app/MusicPlayer/MusicPlayer.apk` at `80001/8.1.0`; the device APK
SHA-256 is exactly
`aab408c3cf5b5b6e6b78a8b5cbfa86be95518c692fbc1fe7dea616eae18c2e05`
with no `/data/app` shadow. Root, SELinux Enforcing, Keyguard with Launcher
behind it, and two 10-second stable PID windows passed; the fresh completion
check kept PID `6463` stable and target crash/ANR, crash-buffer, and
package-parse counts were all zero.

The retained roles are now current physical `.2`, direct rollback `.1`, and
rejected comparison `.0`, with three sparse and zero raw. The verifier did not
launch, unlock, touch, write settings, or modify `/data`; `.2` launch stability
and real rendered dark-mode quality remain manual gates.

Evidence:

- `hard-rom/inspect/v0.musicplayer-darkmode.2/flash-v0.musicplayer-darkmode.2-20260811-212719.txt`;
- `hard-rom/inspect/v0.musicplayer-darkmode.2/flash-v0.musicplayer-darkmode.2-20260811-212822.txt`;
- `hard-rom/inspect/v0.musicplayer-darkmode.2/boot-wait-v0.musicplayer-darkmode.2-20260811-212822.txt`;
- `hard-rom/inspect/v0.musicplayer-darkmode.2/verify-v0.musicplayer-darkmode.2-device-read-only-20260811-213338.txt`;
- `hard-rom/inspect/v0.musicplayer-darkmode.2/health-v0.musicplayer-darkmode.2-20260811-213356.txt`;
- `hard-rom/inspect/v0.musicplayer-darkmode.2/verify-v0.musicplayer-darkmode.2-device-read-only-20260811-214009.txt`;
- `hard-rom/inspect/v0.musicplayer-darkmode.2/health-v0.musicplayer-darkmode.2-20260811-214010.txt`.
