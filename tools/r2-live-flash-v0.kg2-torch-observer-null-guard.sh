#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
export VARIANT="v0.kg2-torch-observer-null-guard"
export RESULT_NAME="PASS_FLASH_V0KG2_TORCH_OBSERVER_NULL_GUARD"
export CONFIRM_PHRASE="确认刷入 v0.kg2-torch-observer-null-guard B 槽"
export FLASH_COMMAND="tools/r2-live-flash-v0.kg2-torch-observer-null-guard.sh"
export VERIFY_SCRIPT="${ROOT_DIR}/tools/r2-verify-v0.kg2-torch-observer-null-guard.sh"

exec "${ROOT_DIR}/tools/r2-live-flash-v0.agent0.16-dock-status-stability.sh" "$@"
