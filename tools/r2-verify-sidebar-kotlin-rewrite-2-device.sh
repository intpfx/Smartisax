#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.sidebar-kotlin-rewrite.2"
export RESULT_TAG="SIDEBAR_KOTLIN_REWRITE_2"
export EXPECTED_APK_SHA256="0d6566217c3d74239131e6844811d757827662ea917f221d93b1f9a3a49fd503"

exec "${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-device.sh" "$@"
