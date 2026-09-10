#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

VARIANT="v0.musicplayer-darkmode.2" \
RESULT_TAG="MUSICPLAYER_DARKMODE_2" \
EXPECTED_APK_SHA256="aab408c3cf5b5b6e6b78a8b5cbfa86be95518c692fbc1fe7dea616eae18c2e05" \
  exec "${ROOT_DIR}/tools/r2-verify-musicplayer-darkmode-0-health.sh" "$@"
