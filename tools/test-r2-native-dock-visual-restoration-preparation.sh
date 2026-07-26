#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BUILD_WRAPPER="${ROOT_DIR}/tools/r2-hardrom-build-v0.kg2-native-dock-visual-restoration.sh"
VERIFY_WRAPPER="${ROOT_DIR}/tools/r2-verify-v0.kg2-native-dock-visual-restoration.sh"
DEVICE_VERIFY_WRAPPER="${ROOT_DIR}/tools/r2-verify-v0.kg2-native-dock-visual-restoration-device.sh"
PREFLIGHT="${ROOT_DIR}/tools/r2-live-flash-preflight.sh"
MIN_FREE_BYTES=$((30 * 1024 * 1024 * 1024))

assert_line() {
  local output="$1" expected="$2"
  grep -Fx "$expected" <<<"$output" >/dev/null \
    || {
      echo "missing expected line: ${expected}" >&2
      exit 1
    }
}

build_description="$(MIN_FREE_BYTES="$MIN_FREE_BYTES" "$BUILD_WRAPPER" --describe)"
assert_line "$build_description" "variant=v0.kg2-native-dock-visual-restoration"
assert_line "$build_description" "result=PASS_BUILD_V0KG2_NATIVE_DOCK_VISUAL_RESTORATION"
assert_line "$build_description" "smartisax_apk_sha256=47b3e4424513fc1f9780eee0016b6fb14284eb6c44ba6ef231efc49ae594fa62"
assert_line "$build_description" "smartisax_version=71/0.7.20"
assert_line "$build_description" "min_free_bytes=32212254720"
assert_line "$build_description" "required_free_bytes=55834574848"

verify_description="$(MIN_FREE_BYTES="$MIN_FREE_BYTES" "$VERIFY_WRAPPER" --describe)"
assert_line "$verify_description" "variant=v0.kg2-native-dock-visual-restoration"
assert_line "$verify_description" "result=PASS_OFFLINE_IMAGE_V0KG2_NATIVE_DOCK_VISUAL_RESTORATION"
assert_line "$verify_description" "smartisax_apk_sha256=47b3e4424513fc1f9780eee0016b6fb14284eb6c44ba6ef231efc49ae594fa62"
assert_line "$verify_description" "smartisax_version=71/0.7.20"
assert_line "$verify_description" "min_free_bytes=32212254720"
assert_line "$verify_description" "required_free_bytes=44023414784"

device_help="$("$DEVICE_VERIFY_WRAPPER" --help)"
grep -F "v0.kg2-native-dock-visual-restoration" <<<"$device_help" >/dev/null

preflight_help="$("$PREFLIGHT" --help)"
grep -F "v0.kg2-native-dock-visual-restoration Native Dock visual restoration" \
  <<<"$preflight_help" >/dev/null

echo "PASS_NATIVE_DOCK_VISUAL_RESTORATION_PREPARATION_CONFIG"
