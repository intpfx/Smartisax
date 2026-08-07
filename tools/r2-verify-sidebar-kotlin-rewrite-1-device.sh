#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.sidebar-kotlin-rewrite.1"
export RESULT_TAG="SIDEBAR_KOTLIN_REWRITE_1"
export EXPECTED_APK_SHA256="2f6039e247f86d1fc1a13cf481c8adc2122889adfc8e0b36a80edc85f581cd3f"

exec "${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-device.sh" "$@"
