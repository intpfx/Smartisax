#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
export VARIANT="v0.kg2-native-dock-visual-restoration"
export RESULT_NAME="PASS_OFFLINE_IMAGE_V0KG2_NATIVE_DOCK_VISUAL_RESTORATION"
export EXPECTED_SMARTISAX_APK_SHA256="47b3e4424513fc1f9780eee0016b6fb14284eb6c44ba6ef231efc49ae594fa62"
export SMARTISAX_VERSION_CODE="71"
export SMARTISAX_VERSION_NAME="0.7.20"

exec "${ROOT_DIR}/tools/r2-verify-v0.kg2-native-dock-phase1.sh" "$@"
