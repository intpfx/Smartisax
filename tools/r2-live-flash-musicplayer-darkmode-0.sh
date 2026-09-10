#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.musicplayer-darkmode.0"
export RESULT_TAG="MUSICPLAYER_DARKMODE_0"
export EXPECTED_IMAGE_SHA256="7683ff3acbf612623306bd5fe491864445db84d49374954395e0c2e613b79e25"
export CONFIRM_PHRASE="确认刷入 v0.musicplayer-darkmode.0 B 槽"
export VERIFY="${ROOT_DIR}/tools/r2-verify-musicplayer-darkmode-0-device.sh"
export POST_VERIFY_DELAY_SECONDS="12"

exec "${ROOT_DIR}/tools/r2-live-flash-sidebar-kotlin-rewrite-5.sh" "$@"
