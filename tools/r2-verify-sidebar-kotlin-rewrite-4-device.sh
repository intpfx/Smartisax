#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.sidebar-kotlin-rewrite.4"
export RESULT_TAG="SIDEBAR_KOTLIN_REWRITE_4"
export EXPECTED_APK_SHA256="c499ae8ab90b5797b90e434c64608dd84e592919b7722809fb71f4d4a8db66ac"

exec "${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-device.sh" "$@"
