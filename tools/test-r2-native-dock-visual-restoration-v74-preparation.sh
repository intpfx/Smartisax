#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BUILD_WRAPPER="${ROOT_DIR}/tools/r2-hardrom-build-v0.kg2-native-dock-visual-restoration-v74.sh"
VERIFY_WRAPPER="${ROOT_DIR}/tools/r2-verify-v0.kg2-native-dock-visual-restoration-v74.sh"
DEVICE_VERIFY_WRAPPER="${ROOT_DIR}/tools/r2-verify-v0.kg2-native-dock-visual-restoration-v74-device.sh"
PREFLIGHT="${ROOT_DIR}/tools/r2-live-flash-preflight.sh"
MIN_FREE_BYTES=$((20 * 1024 * 1024 * 1024))

assert_line() {
  local output="$1" expected="$2"
  grep -Fx "$expected" <<<"$output" >/dev/null \
    || {
      echo "missing expected line: ${expected}" >&2
      exit 1
    }
}

build_description="$(MIN_FREE_BYTES="$MIN_FREE_BYTES" "$BUILD_WRAPPER" --describe)"
assert_line "$build_description" "variant=v0.kg2-native-dock-visual-restoration-v74"
assert_line "$build_description" "result=PASS_BUILD_V0KG2_NATIVE_DOCK_VISUAL_RESTORATION_V74"
assert_line "$build_description" "smartisax_apk_sha256=f642c261a913ccc96469468e11760c5217a48d54b3c3c370151e8eb0666aa9a3"
assert_line "$build_description" "smartisax_version=74/0.7.23"
assert_line "$build_description" "min_free_bytes=21474836480"
assert_line "$build_description" "required_free_bytes=45097156608"

verify_description="$(MIN_FREE_BYTES="$MIN_FREE_BYTES" "$VERIFY_WRAPPER" --describe)"
assert_line "$verify_description" "variant=v0.kg2-native-dock-visual-restoration-v74"
assert_line "$verify_description" "result=PASS_OFFLINE_IMAGE_V0KG2_NATIVE_DOCK_VISUAL_RESTORATION_V74"
assert_line "$verify_description" "smartisax_apk_sha256=f642c261a913ccc96469468e11760c5217a48d54b3c3c370151e8eb0666aa9a3"
assert_line "$verify_description" "smartisax_version=74/0.7.23"
assert_line "$verify_description" "min_free_bytes=21474836480"
assert_line "$verify_description" "required_free_bytes=33285996544"

device_help="$("$DEVICE_VERIFY_WRAPPER" --help)"
grep -F "v0.kg2-native-dock-visual-restoration-v74" <<<"$device_help" >/dev/null

preflight_help="$("$PREFLIGHT" --help)"
grep -F "v0.kg2-native-dock-visual-restoration-v74 Native Dock production visual restoration 74/0.7.23" \
  <<<"$preflight_help" >/dev/null

echo "PASS_NATIVE_DOCK_VISUAL_RESTORATION_V74_PREPARATION_CONFIG"
