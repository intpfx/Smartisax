# Preserved OCR Baseline History

Moved verbatim from the skill entrypoint on 2026-09-05. These are historical recorded gates; check the current manifest and source before applying them.

## Current OCR Boundary

TextBoom PP-OCR replacement is past standalone runtime proof and the first
TextBoom no-op adapter gate is live-proven:

```text
official ppocr-sdk + PP-OCRv6 small + onnxruntime-android 1.21.1 + OpenCV 4.9.0: corpus PASS on R2
standalone CamScanner/CsOcr raw baseline: blocked with CSOCR_RESULT_CODE_1, response_code=4003
v0.40 LocalPpOcrApi no-op adapter gate: flashed to B slot and live-verified;
  BOOM_TEXT, image OCR empty/no-result behavior, BrowserChrome, Smartisax, and
  WebView M150 smoke checks passed
v0.41 LocalPpOcrApi runtime adapter gate: built, offline-verified, and
  flashed to B slot. Read-only verification and BOOM_TEXT pass after the user
  manually swiped past keyguard; image OCR fails with OpenCV not found because
  TextBoom's primaryCpuAbi is armeabi-v7a/app_process32 and v0.41 only added
  arm64 runtime libs.
v0.41.1 LocalPpOcrApi runtime arm32 ABI fix: flashed to B slot and
  live-verified. TextBoom primaryCpuAbi is armeabi-v7a, the expected arm32
  ORT/OpenCV libraries are present, BOOM_TEXT starts/segments text, and
  BOOM_IMAGE reaches a TextBoom result page with PP-OCR text from a Smartisax
  screenshot. Residual non-TextBoom log noise exists, so the next gate is a
  broader corpus and memory/latency/regression pass before deleting legacy OCR.
v0.42.2 TextBoom preview-save fix: flashed and live-verified. It keeps the
  v0.41.1 PP-OCR runtime/libs, writes the selected bitmap to
  `/sdcard/Android/media/com.smartisanos.textboom/.boom/imageboom.jpg` before
  local OCR starts, and passes the three-case preview hash regression.
v0.43a TextBoom CsOcr/Intsig deletion attempt: flashed and booted, but the live
  PackageManager ignored TextBoom after AndroidManifest.xml/ocr_key removal
  even though `/system/app/TextBoom/TextBoom.apk` existed and matched hash.
v0.43b TextBoom CsOcr/Intsig deletion repair: flashed and live-verified. It
  retains AndroidManifest.xml/ocr_key, changes only classes2.dex, removes
  CsOcr and TextBoom-local com.intsig.csopen smali, passes BOOM_TEXT plus
  three BOOM_IMAGE regression cases, and currently runs as arm64-v8a.
v0.43c TextBoom force-arm32 ABI candidate: flashed and rejected as a failed
  ABI-control gate. It keeps v0.43b's manifest/ocr_key and CsOcr/Intsig code
  deletion, removes APK-internal lib/arm64-v8a entries plus
  /system/app/TextBoom/lib/arm64, but PackageManager still records
  primaryCpuAbi=arm64-v8a. BOOM_TEXT passes; BOOM_IMAGE fails PP-OCR with
  `libopencv_java4.so not found` and returns to the source app.
v0.43d TextBoom codePath arm32 ABI candidate: flashed and rejected as a failed
  ABI-control gate. It keeps the v0.43b manifest/ocr_key boundary and v0.43c
  force-arm32 APK, moves the package scan path to
  /system/app/TextBoomArm32/TextBoomArm32.apk, removes the old public TextBoom
  APK path, and retains the old stock APK only as a non-.apk hidden held inode.
  PackageManager updates codePath but still records primaryCpuAbi=arm64-v8a;
  TextBoom runs as /system/bin/app_process64 and BOOM_IMAGE fails PP-OCR with
  `libopencv_java4.so not found`.
v0.43e TextBoom codePath arm64 runtime repair candidate: built,
  offline-verified, live-preflighted, flashed, and live-verified. It keeps the
  v0.43d codePath boundary and force-arm32 APK hash, keeps APK-internal arm64
  libs absent, but restores the system target arm64 runtime libraries under
  /system/app/TextBoomArm32/lib/arm64. Live PackageManager reports
  primaryCpuAbi=arm64-v8a; BOOM_TEXT and three BOOM_IMAGE regression cases pass
  with no OpenCV/UnsatisfiedLink failure.
```

Read `docs/research/textboom-ocr-baseline-comparison.md` and `docs/research/textboom-ppocr-adapter-design.md` before TextBoom OCR work. Do not remove manifest `ocr_key` again without a package-signature/manifest carrier plan.
