#!/usr/bin/env bash
set -euo pipefail
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@21}"
ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-${ROOT_DIR}/third_party/android-sdk}"
AAPT2="${AAPT2:-${ROOT_DIR}/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/aapt2}"
ZIPALIGN="${ZIPALIGN:-${ROOT_DIR}/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/zipalign}"
APKSIGNER="${APKSIGNER:-${ROOT_DIR}/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/apksigner}"
KEYTOOL="${KEYTOOL:-${JAVA_HOME}/bin/keytool}"
KEYSTORE="${ROOT_DIR}/hard-rom/keys/smartisax_apk.jks"
KEY_PASS="${SMARTISAX_KEY_PASS:-SmartisaxApk2026}"
SOURCE_APK="${ROOT_DIR}/apps/SmartisaxShell/build/outputs/apk/release/SmartisaxShell-release.apk"
OUT_DIR="${ROOT_DIR}/hard-rom/build/apk"
OUT_APK="${OUT_DIR}/SmartisaxShell.apk"
MANIFEST="${OUT_DIR}/SmartisaxShell.SHA256SUMS.txt"

mkdir -p "$OUT_DIR" "$(dirname "$KEYSTORE")"
if [ ! -f "$KEYSTORE" ]; then
  "$KEYTOOL" -genkeypair -keystore "$KEYSTORE" -storepass "$KEY_PASS" \
    -keypass "$KEY_PASS" -alias smartisax-apk -keyalg RSA -keysize 4096 \
    -validity 7300 -dname 'CN=Smartisax APK, OU=ROM, O=Smartisax, L=Beijing, ST=Beijing, C=CN'
  chmod 600 "$KEYSTORE"
fi
export JAVA_HOME ANDROID_SDK_ROOT SMARTISAX_KEY_PASS="$KEY_PASS"
"${ROOT_DIR}/gradlew" --no-daemon :apps:SmartisaxShell:clean :apps:SmartisaxShell:assembleRelease
cp "$SOURCE_APK" "$OUT_APK"
JAVA_HOME="$JAVA_HOME" "$APKSIGNER" verify --min-sdk-version 30 "$OUT_APK"
"$ZIPALIGN" -c -p 4 "$OUT_APK"
python3 "${ROOT_DIR}/tools/r2-verify-smartisax-apk.py" "$OUT_APK" --aapt2 "$AAPT2"
{
  echo "apk=${OUT_APK}"
  echo "build_backend=gradle"
  echo "gradle=8.13"
  echo "agp=8.13.2"
  echo "kotlin=2.3.21"
  echo "jdk=$(${JAVA_HOME}/bin/java -version 2>&1 | head -n 1)"
  shasum -a 256 "$OUT_APK" "${ROOT_DIR}/apps/SmartisaxShell/assets/shell/shell.js" \
    "${ROOT_DIR}/third_party/webrtc-sdk/android/125.6422.07/webrtc-sdk-android-125.6422.07.aar"
} > "$MANIFEST"
echo "Built: ${OUT_APK}"
echo "Manifest: ${MANIFEST}"
