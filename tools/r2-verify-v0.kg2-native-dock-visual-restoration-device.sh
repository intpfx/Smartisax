#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
export VARIANT="v0.kg2-native-dock-visual-restoration"
export RESULT_NAME="PASS_READ_ONLY_V0KG2_NATIVE_DOCK_VISUAL_RESTORATION"
export EXPECTED_VERSION_CODE="71"
export EXPECTED_VERSION_NAME="0.7.20"
export EXPECTED_APK_SHA256="47b3e4424513fc1f9780eee0016b6fb14284eb6c44ba6ef231efc49ae594fa62"
export EXPECTED_SIGNER_SHA256="78d0cf96562b267e3498594278a9db14bdaa6d8e0b381a996f3b5729008af060"

exec "${ROOT_DIR}/tools/r2-verify-v0.kg2-native-dock-phase1-device.sh" "$@"
