#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.sidebar-top-music.0"
export RESULT_TAG="SIDEBAR_TOP_MUSIC_0"
export EXPECTED_APK_SHA256="c33476c911a5593e01de91701a23ded207dedf6925052db24ba911fdf191d111"

exec "${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-device.sh" "$@"
