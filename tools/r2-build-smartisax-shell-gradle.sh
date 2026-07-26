#!/usr/bin/env bash
set -euo pipefail
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@21}"
ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-${ROOT_DIR}/third_party/android-sdk}"
BUN="${BUN:-/opt/homebrew/bin/bun}"
AAPT2="${AAPT2:-${ROOT_DIR}/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/aapt2}"
ZIPALIGN="${ZIPALIGN:-${ROOT_DIR}/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/zipalign}"
APKSIGNER="${APKSIGNER:-${ROOT_DIR}/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/apksigner}"
JAVA="${JAVA:-${JAVA_HOME}/bin/java}"
KEYSTORE="${ROOT_DIR}/hard-rom/keys/smartisax_apk.jks"
KEY_PASS="${SMARTISAX_KEY_PASS:-SmartisaxApk2026}"
SMARTISAX_VERSION_CODE="${SMARTISAX_VERSION_CODE:-74}"
SMARTISAX_VERSION_NAME="${SMARTISAX_VERSION_NAME:-0.7.23}"
SOURCE_APK="${ROOT_DIR}/apps/SmartisaxShell/build/outputs/apk/release/SmartisaxShell-release.apk"
OUT_DIR="${ROOT_DIR}/hard-rom/build/apk"
OUT_APK="${OUT_DIR}/SmartisaxShell.apk"
MANIFEST="${OUT_DIR}/SmartisaxShell.SHA256SUMS.txt"

mkdir -p "$OUT_DIR"
[ -f "$KEYSTORE" ] || { echo "error: missing release keystore: ${KEYSTORE}" >&2; exit 1; }
export JAVA_HOME ANDROID_SDK_ROOT BUN SMARTISAX_KEY_PASS="$KEY_PASS"
"${ROOT_DIR}/gradlew" --offline --no-daemon :apps:SmartisaxShell:clean :apps:SmartisaxShell:assembleRelease
cp "$SOURCE_APK" "$OUT_APK"
JAVA_HOME="$JAVA_HOME" "$APKSIGNER" verify --min-sdk-version 30 "$OUT_APK"
"$ZIPALIGN" -c -p 4 "$OUT_APK"
python3 "${ROOT_DIR}/tools/r2-verify-smartisax-apk.py" "$OUT_APK" --aapt2 "$AAPT2" \
  --version-code "$SMARTISAX_VERSION_CODE" --version-name "$SMARTISAX_VERSION_NAME"
python3 "${ROOT_DIR}/tools/r2-generate-smartisax-build-manifest.py" \
  --repo "$ROOT_DIR" \
  --apk "$OUT_APK" \
  --output "$MANIFEST" \
  --bun "$BUN" \
  --aapt2 "$AAPT2" \
  --zipalign "$ZIPALIGN" \
  --apksigner "$APKSIGNER" \
  --java "$JAVA"
echo "Built: ${OUT_APK}"
echo "Manifest: ${MANIFEST}"
