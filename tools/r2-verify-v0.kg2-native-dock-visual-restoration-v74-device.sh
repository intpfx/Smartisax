#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
export VARIANT="v0.kg2-native-dock-visual-restoration-v74"
export RESULT_NAME="PASS_READ_ONLY_V0KG2_NATIVE_DOCK_VISUAL_RESTORATION_V74"
export EXPECTED_VERSION_CODE="74"
export EXPECTED_VERSION_NAME="0.7.23"
export EXPECTED_APK_SHA256="f642c261a913ccc96469468e11760c5217a48d54b3c3c370151e8eb0666aa9a3"
export EXPECTED_SIGNER_SHA256="78d0cf96562b267e3498594278a9db14bdaa6d8e0b381a996f3b5729008af060"

exec "${ROOT_DIR}/tools/r2-verify-v0.kg2-native-dock-phase1-device.sh" "$@"
