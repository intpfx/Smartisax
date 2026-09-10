#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.musicplayer-darkmode.3"
export RESULT_TAG="MUSICPLAYER_DARKMODE_3"
export EXPECTED_IMAGE_SHA256="f14972aca860d82333d24dce170fd3344365c2323df5741a3452eb5018e4424d"
export CONFIRM_PHRASE="确认刷入 v0.musicplayer-darkmode.3 B 槽"
export VERIFY="${ROOT_DIR}/tools/r2-verify-musicplayer-darkmode-3-device.sh"
export POST_VERIFY_DELAY_SECONDS="12"

exec "${ROOT_DIR}/tools/r2-live-flash-sidebar-kotlin-rewrite-5.sh" "$@"
