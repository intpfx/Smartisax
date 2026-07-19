# Smartisax Staged Bug Fix Implementation Plan

**Goal:** Repair the live-proven Smartisax Shell status/UI defects, then gate a Keyguard null-guard patch and an optional zero-regression media extractor fallback as separately flashable candidates.

**Baseline:** `v0.agent0.15-lock-screen-restore`, commit `cb958f9`, sparse SHA-256 `5c4500fb5c95092887b5621a451f0f6277902b64ad416d1474f6f5106f349649`.

**Safety:** Never flash, reboot, erase `misc`, mutate `/data`, quarantine/restore the MOV, or run destructive cleanup without the exact confirmation phrase for that step. Every candidate must pass offline verification and `r2-live-flash-preflight.sh` before asking for confirmation.

## Task 1: Preserve and document the exact live baseline

- Keep the exact v0.13-v0.15 source/scripts/docs checkpoint in `cb958f9`.
- Record the inherited baseline failure: `tools/r2-agent0-offline-tests.py` expects visible Agent transcript formatting removed by the earlier map-dock source. Do not misreport the baseline as fully green; repair it in Task 2.
- Keep v0.15 and v0.4 rollback images local and hash-verified.
- Use branch `codex/smartisax-bugfix-staged` in the isolated worktree.

## Task 2: Add failing Shell regression tests

- Extend the offline test suite before production edits.
- Assert lifecycle event dispatch from `onResume()` and `onWindowFocusChanged(true)`, 250ms debouncing, pending refresh while busy/dragging, scoped change-only rendering, running-only Agent/Portal polling, hidden-page timer suspension, RAF drag batching/cancellation, non-blurred drag/expanded surfaces, unclipped brightness labels, removed Smartisax `torch_state` writes, and restored Agent transcript rendering.
- Run the focused tests and capture the expected RED output against the baseline.

## Task 3: Implement `v0.agent0.16-dock-status-stability`

- Bump SmartisaxShell to `0.7.17` / versionCode `68`.
- Dispatch internal `smartisax:resume` only for the local Shell URL from Activity resume/window-focus callbacks.
- Split status refresh/render by theme, quick toggles, Portal, Agent, and Wireless ADB. Use structural equality to skip unchanged renders. Debounce lifecycle refresh by 250ms; defer during busy/drag and flush afterward.
- Poll Agent every 1s only while running and Portal every 2s only while running; stop polling while hidden.
- Restore visible Agent transcript rows, including step action/result/post-check evidence.
- Use one `requestAnimationFrame` per drag frame and cancel it on finish/cancel. Disable backdrop blur during drag and expanded mode. Do not render statuses while dragging.
- Use `max-content minmax(96px, 1fr) max-content` brightness columns with no label ellipsis and a narrow-width fallback that does not overflow.
- Remove manual writes to `Settings.System/Global torch_state`; keep `CameraManager.TorchCallback` as Smartisax state truth.
- Build APK, add agent0.16 build/verify/flash helpers from the v0.15 exact-current pattern, run offline verification and preflight, and stop before flash pending `确认刷入 v0.agent0.16-dock-status-stability B 槽`.
- Live acceptance found that a normal Portal Disable was encoded as `error=stopped` and rendered as Error. Keep the flashed v0.agent0.16 as an unaccepted test build, fix the source classification with a failing regression test, and rebuild `v0.agent0.16.1-portal-stop-status` as SmartisaxShell `0.7.18` / versionCode `69`. Do not reflash without `确认刷入 v0.agent0.16.1-portal-stop-status B 槽`; do not begin Task 4 before this corrective candidate is live-accepted.

## Task 4: Gate and implement the Keyguard patch

- Start only after agent0.16 is flashed and live-accepted.
- Build `v0.kg2-keyguard-noop-on-agent016` from the accepted `system_b`. The source Keyguard APK must hash to `a6d0763133926055d3703f4e9fcb7a2a0b7e73c88486e53e5f564bf906d7e051`.
- Repack the original-cert shell with byte-identical ZIP entry contents, use shared-block held-inode replacement, fsck twice, and verify package/manifest/shared UID/cert/path/mode/owner/SELinux invariants.
- The no-op confirmation gate was satisfied by the exact phrase
  `确认刷入 v0.kg2-keyguard-noop-on-agent016 B 槽`; the guarded B-slot flash,
  `misc` erase, reboot, and current-device read-only gate now pass.
- Only after the no-op live gate passes, patch `KeyguardViewManager$4.onChange()` in `classes2.dex` with `if-eqz v1` before `setTorchState()`. No other entry may change.
- The behavior confirmation gate was satisfied by the exact phrase `确认刷入 v0.kg2-torch-observer-null-guard B 槽`; guarded flash, read-only verification, available-state functional coverage, and crash-window inspection now pass. Configured unlock methods remain unavailable because user 0 has no credential, enrolled fingerprint, or enabled face ID; do not create them or claim their coverage.

Implementation status on 2026-07-18 to 2026-07-19:

- The no-op APK, `system_b`, and sparse super are built from the accepted
  agent0.16.1 artifacts. APK verification proves 2,092 ZIP entries and their
  contents are identical, with exactly one whole-file byte changed at the APK
  v2 magic; package `com.smartisanos.keyguard`, version 30/11, shared UID
  `android.uid.system`, and the original Smartisan certificate are unchanged.
- The accepted filesystem has only 161 free blocks. The final shared-blocks
  route retains inode 4374 at a hidden non-`.apk` path, clones its single
  external extent-tree block into one free block, and isolates the one changed
  data block in a second free block. The probe uses inode 4267; `e2fsck -fy`
  and `e2fsck -fn` preserve both fixed APK hashes and leave 159 free blocks.
- An initial rebuild audit found that exported `E2FSPROGS_FAKE_TIME` alone was
  not honored by the Homebrew e2fsprogs binaries: ext4 superblock wtime and
  lastcheck still used wall-clock time. The builder now explicitly runs
  `debugfs set_current_time`, normalizes both fields to epoch 1784379600
  (2026-07-18 21:00:00 +0800), verifies the raw little-endian fields, and then
  runs clean read-only fsck. Two complete builds at different wall-clock times
  reproduce all three final hashes exactly.
- Final hashes are system_b
  `aa58b256a3ea7fb5b4921cc51120d1ff1c80d41385980330204c89d6ab435ffc`,
  sparse
  `23785e8c540f80cf983269d9c3cd81a5584c3d0c59fa0a77644b81b52ffebec8`,
  and raw super
  `9ff6a7be61b5ac056c8b5ba607d023c45e2fb1034d8567d4e58c0a6a8edd8718`.
  The reproducibility reports are
  `build-v0.kg2-keyguard-noop-on-agent016-20260719-124754.txt` and
  `build-v0.kg2-keyguard-noop-on-agent016-20260719-125409.txt`.
  Sparse-slice, lpdump, AVB/FEC, and retained-payload gates pass in both
  builds. Frozen-hash offline verification passes in
  `verify-v0.kg2-keyguard-noop-on-agent016-offline-image-20260719-130309.txt`.
  The final pre-flash exact preflight
  `preflight-v0.kg2-keyguard-noop-on-agent016-20260719-132148.txt` verifies the
  candidate and v0.4 rollback hashes, the latest offline evidence, and the
  connected `_b`/boot-complete/root/SELinux state. The guarded flash report
  `flash-v0.kg2-keyguard-noop-on-agent016-20260719-132258.txt` records all nine
  sparse chunks, `misc` erase, reboot, and
  `PASS_FLASH_V0KG2_KEYGUARD_NOOP_ON_AGENT016`.
- The final read-only report
  `verify-v0.kg2-keyguard-noop-on-agent016-device-read-only-20260719-133118.txt`
  passes boot/slot/root/SELinux/HOME, Keyguard path/version/shared UID, live
  probe hash, held-stock hash, original Smartisan certificate, and
  PackageManager/Keyguard log gates. The verifier now recognizes the R2 OEM
  face route: the standard `face` Binder is absent, while the Smartisan face
  HAL, `com.smartisan.facerecognition` runtime/package, and `faceid_enable`
  state are required and recorded.
- Current credential coverage is explicit rather than inferred: lockscreen
  disabled=false but `CredentialType: None`, fingerprint count is 0, and
  `faceid_enable=0`. Sleep/wake reaches Asleep/OFF and returns to Awake/ON plus
  Smartisax HOME under that uncredentialed policy, including after the existing
  30-second Window policy timeout. No PIN, fingerprint, or face enrollment was
  created, so this gate does not claim an actual biometric/PIN unlock cycle.
  The no-op signature boundary is live-accepted. The next offline-only Task 4
  work built the single-method null guard with TDD. RED is recorded in
  `tdd-red-v0.kg2-torch-observer-null-guard-20260719-134528.txt`; GREEN proves
  only `classes2.dex` and decoded `KeyguardViewManager$4.onChange(Z)V` change.
  The behavior APK hash is
  `e149b8b7ea7addad48d6df08484e4aff5fb9dcd5f407824667cb30e2b592d980`.
- The behavior image keeps public inode 4267/extent tree 764723 and held stock
  inode 4374/extent tree 631926. Only logical blocks 469, 665, and 9932 are
  CoW-isolated; free blocks move from 159 to 156, with clean `e2fsck -fn`.
  Package-directory mtime and ext4 super times are fixed at `0x6a5c67e0` /
  epoch 1784440800 (2026-07-19 14:00:00 +0800).
- Two complete builds reproduce final system_b
  `0efd2006a2569e1ddc4350aa18de162dfdb37d56ba3353557a5edb8b6771fffa`,
  sparse `160ce0055b33517db545e0c653d456b313f92c4449d0d22d9df56ccb50806362`,
  and raw super
  `98224839358fab946f5f0b31d8704f6895ead7b416044bb5ba12360a31daa912`.
  Reports are
  `build-v0.kg2-torch-observer-null-guard-20260719-140615.txt` and
  `build-v0.kg2-torch-observer-null-guard-20260719-141110.txt`.
  Frozen-hash offline verification passes in
  `verify-v0.kg2-torch-observer-null-guard-offline-image-20260719-142245.txt`.
  Connected exact preflight
  `preflight-v0.kg2-torch-observer-null-guard-20260719-142704.txt` matches the
  candidate, v0.4 rollback, and current accepted no-op `_b` live state.
- A fresh exact preflight
  `preflight-v0.kg2-torch-observer-null-guard-20260719-145649.txt` matched the
  candidate and v0.4 rollback hashes. After the independent exact confirmation,
  guarded fastboot proved slot b/unlocked/non-userspace, wrote all nine sparse
  chunks, erased `misc`, rebooted, and returned
  `PASS_FLASH_V0KG2_TORCH_OBSERVER_NULL_GUARD` in
  `flash-v0.kg2-torch-observer-null-guard-20260719-145802.txt`.
- Final read-only report
  `verify-v0.kg2-torch-observer-null-guard-device-read-only-20260719-152247.txt`
  passes boot/slot/root/SELinux/HOME, Keyguard 30/11/shared UID, behavior APK,
  held-stock hash, original certificate, OEM face status, and PM/crash gates.
- Functional acceptance
  `functional-acceptance-v0.kg2-torch-observer-null-guard-20260719-152330.txt`
  records Smartisax Dock torch ON/OFF PASS, screen-off OEM squeeze torch ON/OFF
  PASS, 3/3 sleep/wake PASS, stable Keyguard PID 2347, zero target observer NPE,
  zero Keyguard fatal/death/ANR, and zero PM Keyguard failures. Screen-on OEM
  squeeze is `NOT_CLAIMED`: current uncredentialed Keyguard policy rejected the
  action. User 0 remains `CredentialType: None`, fingerprint count 0, and
  `faceid_enable=0`; no configured-method unlock is claimed and no credential
  was created. Normal torch paths left `torch_state` unchanged, so they do not
  directly exercise the settings observer. Task 4 is live-accepted within these
  explicit coverage limits.
- Post-acceptance repository checks pass: `bash -n`, `git diff --check`,
  `PASS_AGENT0_OFFLINE_TESTS`, and the APK verifier. A fresh full frozen-image
  rerun is `PASS_OFFLINE_IMAGE_V0KG2_TORCH_OBSERVER_NULL_GUARD` in
  `verify-v0.kg2-torch-observer-null-guard-offline-image-20260719-152821.txt`.

## Task 5: Quarantine and optionally harden media extraction

- Status: quarantine identity PASS; the extractor candidate was reproducibly
  built, independently verified, exact-preflight PASS, and flashed after the
  exact phrase `确认刷入 v0.media1-qcom-extractor-fallback B 槽`. Boot and
  read-only gates passed, but the mandatory fixed-format live gate failed, so
  the candidate was rejected. A separately confirmed rollback has restored
  `v0.kg2-torch-observer-null-guard` as the physical B-slot image. The earlier
  phrase
  `确认隔离 IMG_1107.MOV 到 Smartisax 回滚备份目录` authorized only quarantine.
- `/sdcard/Download/QuarkDownloads/IMG_1107.MOV` matched exactly 4,918,342 bytes
  and SHA-256 `26668edca701334403dc19f377d811e8b2e4e4e1d375e8275635de8f6a667f7d`.
  The guarded helper verified a temporary copy, atomically installed the
  root:root mode 0600 `system_data_file` backup at
  `/data/system/smartisax-media-quarantine/IMG_1107.MOV`, reverified it, and
  only then removed the shared-storage source. Both source aliases and the temp
  path are absent. Media PIDs stayed stable and the crash-window scan was empty.
  Result: `PASS_QUARANTINE_IMG1107`; report:
  `hard-rom/inspect/media-quarantine-img1107/quarantine-img1107-20260719-160032.txt`.
  Delayed read-only result is `PASS_READ_ONLY_MEDIA_QUARANTINE_IMG1107` in
  `verify-media-quarantine-img1107-device-read-only-20260719-160430.txt`.
- `v0.media1-qcom-extractor-fallback` now retains the 32/64-bit QCOM plugin
  inodes 579/851 and fixed hashes under `libmmparserextractor.no`, removes both
  public `libmmparserextractor.so` names with exactly two pre-fsck directory
  bytes, and leaves both `libmmparser_lite.so` inodes/hashes untouched. Final
  ext4 differs at exactly nine audited offsets after deterministic fsck.
  Ext4/system_ext/sparse/logical-raw hashes reproduce as
  `013741e7...19c`, `fbf05504...33ff`, `ba8e92b3...2906`, and
  `840bc118...3d65`. Offline result is
  `PASS_OFFLINE_IMAGE_V0MEDIA1_QCOM_EXTRACTOR_FALLBACK`; exact preflight is
  `preflight-v0.media1-qcom-extractor-fallback-20260719-170624.txt`.
- Guarded flashing wrote all nine sparse chunks, erased `misc`, rebooted, and
  returned `PASS_FLASH_V0MEDIA1_QCOM_EXTRACTOR_FALLBACK`. The corrected
  read-only verifier passes boot/slot/root/SELinux, Launcher/Keyguard, exact
  system_ext library paths/inodes/hashes, quarantine identity, four media PIDs,
  and its crash window.
- The first fixed stock-ROM H.264/AAC MP4 opened successfully in VideoPlayer,
  but the media path then logged `MediaExtractorFactory::Create (null)`,
  `cannot create extractor`, and player error `what: 1`; no recent extractor
  was recorded. This is a zero-regression corpus failure even though
  media.extractor/media.codec/media.swcodec/mediaserver PIDs stayed stable and
  no fatal signal, tombstone, or Scudo marker appeared.
- The candidate therefore remains rejected. The user supplied a new exact
  `确认刷入 v0.kg2-torch-observer-null-guard B 槽`; fresh preflight passed, 9/9
  chunks wrote, `misc` erased, boot completed, and Keyguard read-only gates
  passed. With stock QCOM extractor paths restored, the boot MediaProvider scan
  produced 16 mediaserver Scudo/SIGABRT events. Their only four final read
  offsets map one-to-one to the byte sizes of `IMG_1671.HEIC`, `IMG_5615.HEIC`,
  `IMG_5617.HEIC`, and `IMG_5618.HEIC` under `/storage/emulated/0/DCIM/Camera`;
  each size occurs in four crash events. The scan later completed 7,581 items
  and media PIDs stabilized, but mount-scan media stability remains FAIL.
  Restore `IMG_1107.MOV` only after `确认临时恢复 IMG_1107.MOV 进行媒体解析测试`;
  a new HEIC isolation action requires its own exact path-specific phrase.

## Task 6: Verification, documentation, and branch finish

- For each candidate: build, semantic verification, fsck, hashes/manifests/lpdump, preflight, exact-confirmation flash, boot/root/slot/SELinux/package verification, feature tests, and rollback evidence.
- Append every successful or failed experiment to `docs/hard-rom-ota-trust.md`; update current-state/index/README only after live acceptance.
- Run full Shell tests/build, candidate verifier, `git diff --check`, whole-branch code review, and `superpowers:finishing-a-development-branch` before presenting branch integration options.
