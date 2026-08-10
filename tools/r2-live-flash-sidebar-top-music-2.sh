#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.sidebar-top-music.2"
export RESULT_TAG="SIDEBAR_TOP_MUSIC_2"
export EXPECTED_IMAGE_SHA256="112a9be45bf025aeeea5cbaaa4504b43c6e74a90318a4e83bed72185ecf82219"
export CONFIRM_PHRASE="确认刷入 v0.sidebar-top-music.2 B 槽"
export VERIFY="${ROOT_DIR}/tools/r2-verify-sidebar-top-music-2-device.sh"
export POST_VERIFY_DELAY_SECONDS="12"

exec "${ROOT_DIR}/tools/r2-live-flash-sidebar-kotlin-rewrite-5.sh" "$@"
