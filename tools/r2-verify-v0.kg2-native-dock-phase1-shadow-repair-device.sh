#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
export VARIANT="v0.kg2-native-dock-phase1-shadow-repair"
export RESULT_NAME="PASS_READ_ONLY_V0KG2_NATIVE_DOCK_PHASE1_SHADOW_REPAIR"
export EXPECTED_VERSION_CODE="71"
export EXPECTED_VERSION_NAME="0.7.20"
export EXPECTED_APK_SHA256="c1b7b9d6171038c4e2a0a0a398f2e18b9ded4973c737fa9a57de68da9ed4f7b1"
export EXPECTED_SIGNER_SHA256="78d0cf96562b267e3498594278a9db14bdaa6d8e0b381a996f3b5729008af060"

exec "${ROOT_DIR}/tools/r2-verify-v0.kg2-native-dock-phase1-device.sh" "$@"
