#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

VARIANT="v0.musicplayer-darkmode.3" \
RESULT_TAG="MUSICPLAYER_DARKMODE_3" \
EXPECTED_APK_SHA256="6e83c3ad5cbf17e0a42699e0adae9eac886f4013d7934ed397a49d25b49e5299" \
  exec "${ROOT_DIR}/tools/r2-verify-musicplayer-darkmode-0-device.sh" "$@"
