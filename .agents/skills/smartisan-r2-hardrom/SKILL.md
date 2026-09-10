---
name: smartisan-r2-hardrom
description: Project workflow for Smartisan R2 Smartisan OS 8.5.3 hard-ROM customization, including APatch root state, exact-current super builds, fastboot flashing, rollback, debloat candidates, overlay strategy, and known failure modes.
---

# Smartisan R2 Hard-ROM Workflow

Use this skill for work in the Smartisax repository involving Smartisan R2 ROM modification, root, fastboot, `super.img`, system app debloat, overlays, framework resources, Browser/WebView, TextBoom/OCR, Smartisax system apps, or SmartisanUpdater research.

## First Rule

Separate offline work from live-device work. Local ROM/image/reverse-engineering/script/documentation tasks can run in the workspace sandbox. Anything that touches the physical R2 over USB, ADB, fastboot, screenshots, package queries, or log capture must be run escalated/non-sandboxed and only after the user has confirmed the device operation when it can mutate state.

Never flash, reboot to bootloader, erase partitions, clear `/data`, uninstall packages, or run cleanup scripts with side effects without explicit confirmation for that exact step.

## State And Evidence

- Start with `docs/index/current-state.md` for recorded status and `docs/rom-archive.md` for retained images.
- Read `references/device-baselines.md` for device limits and storage policy; search `references/baseline-history.md` only for the relevant variant's historical evidence.
- Documented slot, hashes, and acceptance results are recorded facts. Before an authorized live operation, verify current device state and the exact candidate/rollback manifests. Offline documentation work does not require contacting the phone.

## Task Routing

Read the matching reference before acting:

| Task | Required reference | Primary docs |
| --- | --- | --- |
| Rollback, retained images, storage policy | `references/device-baselines.md` | `docs/rom-archive.md` |
| Build, exact-current super patching, ext4/shared_blocks, FEC, flash protocol | `references/build-flash-protocol.md` | `docs/hard-rom-ota-trust.md` |
| Browser/WebView modernization, Smartisax, TextBoom/PP-OCR | `references/modernization-and-lessons.md` | `docs/research/webview-v0.35-system-provider-image-design.md`, `docs/research/textboom-ppocr-adapter-design.md` |
| Debloat, package delete/replace, core APK patching, signature boundaries | `references/system-modification-gates.md` | `docs/research/system-modification-playbook.md`, `docs/research/system-apk-signature-boundary.md` |
| Language pruning or native dark mode | `references/language-darkmode.md` | `docs/research/language-prune-integration-map.md`, `docs/research/darkmode-integration-map.md` |
| Launcher entry hiding, Sidebar/One Step, cloud/wallet/HandShaker debloat | `references/launcher-sidebar-debloat.md` | `docs/research/launcher-entry-hide-audit.md`, `docs/research/sidebar-one-step-source-audit.md` |
| Documentation/evidence updates | `references/documentation-rules.md` | `docs/README.md`, `docs/index/` |

Use graphify and the static ROM knowledge base as navigation aids, not final proof. Confirm findings with decoded manifests/resources, source paths, partition extents, generated manifests, and post-boot device checks.

## Safe Build And Flash Loop

```text
1. Inspect static ROM evidence and current live/device state when needed.
2. Build the smallest candidate from the latest suitable live-proven baseline.
3. Verify image hashes, partition extents, fsck, dumped APK hashes, ZIP integrity, and FEC/AVB metadata offline.
4. Run `tools/r2-live-flash-preflight.sh <variant>` for the exact candidate.
5. Require the exact confirmation phrase for the selected flash or mutating live action; reuse it only for that same confirmed operation.
6. Flash `super`, erase `misc`, reboot, and wait for boot completion.
7. Verify slot, `sys.boot_completed`, root, SELinux, keyguard/launcher focus, package paths/hashes, and feature-specific behavior.
8. Record the result in `docs/hard-rom-ota-trust.md` or the active split log/index before proceeding.
```

Choose the rollback from `docs/rom-archive.md` and the current manifest; use the matching guarded helper in `references/build-flash-protocol.md`. Historical command examples do not establish the current rollback target.

## Hard Rules

- Prefer hard-ROM changes: edit partition images, rebuild `super`, flash, boot, verify.
- At rest, keep no more than three `hard-rom/build/*.img` ROM bodies, counting
  sparse supers and raw partition intermediates together. Raw bodies may exist
  only during active build/verification and must be retired after sparse
  acceptance. An explicit request to build a new ROM also authorizes the
  guarded oldest-body helper when full; it may remove only a uniquely oldest,
  non-current sparse whose retained manifest hash matches. All ambiguity,
  raw-image presence, or hash failure stops the build.
- Prefer Android-native mechanisms such as static RRO overlays before directly repacking framework resources.
- Do not treat bootloader unlock or root as proof that a modification is safe; PackageManager, resources, SELinux, overlays, cache freshness, and boot-order contracts still apply.
- Do not replace core shared-UID APKs with unsigned or self-signed rebuilds. Use original-cert-preserving system-partition probes and no-op gates.
- For shared-block ext4 images, do not replace files with naive `debugfs rm + write`; use the proven held-stock-inode pattern unless a target-specific owner/alias audit proves a narrower exception.
- Same-package BrowserChrome/system app replacement is high risk; v0.3/v0.3.1 failed around boot/keyguard/resource state and must not be used as a template.
- For updated-system packages active from `/data/app`, ROM removal alone is insufficient; plan explicit post-boot PackageManager/data-shadow repair and verification.
- Keep at least one working keyboard. Do not remove Smartisan IME and LatinIME in the same test.

## OCR Work

Before TextBoom OCR changes, read `docs/research/textboom-ocr-baseline-comparison.md` and `docs/research/textboom-ppocr-adapter-design.md`; use `references/ocr-baseline-history.md` for prior gates. Do not remove manifest `ocr_key` without a package-signature/manifest carrier plan. Verify the actual PackageManager ABI and matching native libraries; directory names alone do not establish the process ABI.

## Documentation Rules

Keep entrypoints short:

```text
README.md       human + agent project overview
AGENTS.md       short agent operating rules
SKILL.md        short operational router
references/     long skill reference material
docs/README.md  documentation index
docs/index/     topic indexes and navigation aids
```

Update `docs/hard-rom-ota-trust.md` after every meaningful experiment. Include the variant name, source baseline, exact commands, image paths and hashes, fastboot output summary, post-boot verification, and rollback path.
