#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

VARIANT="v0.musicplayer-darkmode.1" \
RESULT_TAG="MUSICPLAYER_DARKMODE_1" \
EXPECTED_APK_SHA256="70fe7e478974ab94520b0eb5f4ad9438d0d56d51864219fc0112fa7bd1c4f4ee" \
  exec "${ROOT_DIR}/tools/r2-verify-musicplayer-darkmode-0-device.sh" "$@"
