#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.sidebar-top-music.3.2"
export RESULT_TAG="SIDEBAR_TOP_MUSIC_3_2"
export EXPECTED_IMAGE_SHA256="4a17544c2857531a982a20458cc87925975c775e075bddc3a6e866aa366baa5a"
export CONFIRM_PHRASE="确认刷入 v0.sidebar-top-music.3.2 B 槽"
export VERIFY="${ROOT_DIR}/tools/r2-verify-sidebar-top-music-3-2-device.sh"
export POST_VERIFY_DELAY_SECONDS="12"

exec "${ROOT_DIR}/tools/r2-live-flash-sidebar-kotlin-rewrite-5.sh" "$@"
