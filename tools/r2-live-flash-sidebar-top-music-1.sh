#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.sidebar-top-music.1"
export RESULT_TAG="SIDEBAR_TOP_MUSIC_1"
export EXPECTED_IMAGE_SHA256="7236b37a0e5e89080b7b9344bf73a3c835c5fdd45ed7c4c70e033a478403d365"
export CONFIRM_PHRASE="确认刷入 v0.sidebar-top-music.1 B 槽"
export VERIFY="${ROOT_DIR}/tools/r2-verify-sidebar-top-music-1-device.sh"
export POST_VERIFY_DELAY_SECONDS="12"

exec "${ROOT_DIR}/tools/r2-live-flash-sidebar-kotlin-rewrite-5.sh" "$@"
