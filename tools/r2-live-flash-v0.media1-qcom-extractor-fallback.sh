#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
export VARIANT="v0.media1-qcom-extractor-fallback"
export RESULT_NAME="PASS_FLASH_V0MEDIA1_QCOM_EXTRACTOR_FALLBACK"
export CONFIRM_PHRASE="确认刷入 v0.media1-qcom-extractor-fallback B 槽"
export FLASH_COMMAND="tools/r2-live-flash-v0.media1-qcom-extractor-fallback.sh"
export VERIFY_SCRIPT="$ROOT_DIR/tools/r2-verify-v0.media1-qcom-extractor-fallback.sh"

exec "$ROOT_DIR/tools/r2-live-flash-v0.agent0.16-dock-status-stability.sh" "$@"
