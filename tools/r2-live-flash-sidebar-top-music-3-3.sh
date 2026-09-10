#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.sidebar-top-music.3.3"
export RESULT_TAG="SIDEBAR_TOP_MUSIC_3_3"
export EXPECTED_IMAGE_SHA256="a2b61d651ea6ddc10ae406f2c158f870b8f5973fe3c136c7dee30e0900ab7a7f"
export CONFIRM_PHRASE="确认刷入 v0.sidebar-top-music.3.3 B 槽"
export VERIFY="${ROOT_DIR}/tools/r2-verify-sidebar-top-music-3-3-device.sh"
export POST_VERIFY_DELAY_SECONDS="12"

exec "${ROOT_DIR}/tools/r2-live-flash-sidebar-kotlin-rewrite-5.sh" "$@"
