#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.sidebar-top-music.3.1"
export RESULT_TAG="SIDEBAR_TOP_MUSIC_3_1"
export EXPECTED_IMAGE_SHA256="1677e1a3c80b8d3d70cd11277653cc064b9ced5ea6148abf5e821826b9e066c4"
export CONFIRM_PHRASE="确认刷入 v0.sidebar-top-music.3.1 B 槽"
export VERIFY="${ROOT_DIR}/tools/r2-verify-sidebar-top-music-3-1-device.sh"
export POST_VERIFY_DELAY_SECONDS="12"

exec "${ROOT_DIR}/tools/r2-live-flash-sidebar-kotlin-rewrite-5.sh" "$@"
