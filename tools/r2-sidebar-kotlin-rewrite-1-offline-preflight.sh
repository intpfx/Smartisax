#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.sidebar-kotlin-rewrite.1"
export RESULT_TAG="SIDEBAR_KOTLIN_REWRITE_1"
export APK_ARTIFACT_TAG="sidebar-kotlin-rewrite.1"
export CANDIDATE_SHA256="52d4694d5912d812935116ee13683536d64104714a21c37e06eb4452d6d5e344"
export SYSTEM_B_SHA256="95e353c241cf4f471b4ceb497953202bca698bdc862feabd4cf9ad13b708486d"
export APK_SHA256="2f6039e247f86d1fc1a13cf481c8adc2122889adfc8e0b36a80edc85f581cd3f"
export OFFLINE_VERIFIER="${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-1.sh"
export DEVICE_VERIFIER="${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-1-device.sh"
export POST_BOOT_VERIFY_COMMAND="tools/r2-verify-sidebar-kotlin-rewrite-1-device.sh --read-only"

exec "${ROOT_DIR}/tools/r2-sidebar-kotlin-rewrite-offline-preflight.sh" "$@"
