# ROM Archive

This file records large ROM images that were moved out of the Mac working tree.
Keep small manifests, hashes, and lpdump text files in the project; keep cold
large images on SSDUSB.

## Current Local Images

```text
current local direct flash targets:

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
can be re-extracted from that sparse. If all three retained roles are occupied,
the build must stop before producing another body. The user must explicitly
select which exact superseded body is archived outside the project or deleted.
Do not silently overwrite or remove a retained image. Retiring a binary body
does not retire its source: keep builder/verifier scripts, manifests, SHA-256
values, and text evidence. The stock OTA ZIP under `stock-ota/` is a source
archive outside the build directory and is not a build-image slot.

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
