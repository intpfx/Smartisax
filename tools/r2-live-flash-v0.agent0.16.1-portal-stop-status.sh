#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
export VARIANT="v0.agent0.16.1-portal-stop-status"
export RESULT_NAME="PASS_FLASH_V0AGENT0161_PORTAL_STOP_STATUS"
export CONFIRM_PHRASE="确认刷入 v0.agent0.16.1-portal-stop-status B 槽"
export FLASH_COMMAND="tools/r2-live-flash-v0.agent0.16.1-portal-stop-status.sh"
export VERIFY_SCRIPT="${ROOT_DIR}/tools/r2-verify-v0.agent0.16.1-portal-stop-status.sh"

exec "${ROOT_DIR}/tools/r2-live-flash-v0.agent0.16-dock-status-stability.sh" "$@"
