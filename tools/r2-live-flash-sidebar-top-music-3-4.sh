#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.sidebar-top-music.3.4"
export RESULT_TAG="SIDEBAR_TOP_MUSIC_3_4"
export EXPECTED_IMAGE_SHA256="8ebde0783efe531a859fca8c7a5c12ae7aa720fb2492b1b7f66e7869e3cfde15"
export CONFIRM_PHRASE="确认刷入 v0.sidebar-top-music.3.4 B 槽"
export VERIFY="${ROOT_DIR}/tools/r2-verify-sidebar-top-music-3-4-device.sh"
export POST_VERIFY_DELAY_SECONDS="12"

exec "${ROOT_DIR}/tools/r2-live-flash-sidebar-kotlin-rewrite-5.sh" "$@"
