#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.sidebar-top-music.1"
export RESULT_TAG="SIDEBAR_TOP_MUSIC_1_BOOT_KEYGUARD"
export EXPECTED_APK_SHA256="e5b3a52cd4b597467abf0ecfff2ab235c5c3da0cb062bb8fbac5fd2107094d76"
export EXPECTED_KEYGUARD_MODE="showing"
export SIDEBAR_WINDOW_MODE="optional"

exec "${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-device.sh" "$@"
