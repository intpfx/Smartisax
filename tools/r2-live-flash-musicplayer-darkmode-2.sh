#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.musicplayer-darkmode.2"
export RESULT_TAG="MUSICPLAYER_DARKMODE_2"
export EXPECTED_IMAGE_SHA256="1eadf884cd52a0773df9eabafd3f118ddb2c975d899a0731211ec31f13d5f1ea"
export CONFIRM_PHRASE="确认刷入 v0.musicplayer-darkmode.2 B 槽"
export VERIFY="${ROOT_DIR}/tools/r2-verify-musicplayer-darkmode-2-device.sh"
export POST_VERIFY_DELAY_SECONDS="12"

exec "${ROOT_DIR}/tools/r2-live-flash-sidebar-kotlin-rewrite-5.sh" "$@"
