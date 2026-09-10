#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.musicplayer-darkmode.1"
export RESULT_TAG="MUSICPLAYER_DARKMODE_1"
export EXPECTED_IMAGE_SHA256="c20a92f93713f404aab72556f1db239c2b9c7cdc8493f15e0a6a2e39c8944679"
export CONFIRM_PHRASE="确认刷入 v0.musicplayer-darkmode.1 B 槽"
export VERIFY="${ROOT_DIR}/tools/r2-verify-musicplayer-darkmode-1-device.sh"
export POST_VERIFY_DELAY_SECONDS="12"

exec "${ROOT_DIR}/tools/r2-live-flash-sidebar-kotlin-rewrite-5.sh" "$@"
