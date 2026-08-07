#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.sidebar-kotlin-rewrite.5"
export RESULT_TAG="SIDEBAR_KOTLIN_REWRITE_5"
export EXPECTED_APK_SHA256="54399ae9e132f16a1e3b380be78009d9e4d924073eab4d53429f3a0b30d69657"

exec "${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-device.sh" "$@"
