#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
export VARIANT="v0.kg2-keyguard-noop-on-agent016"
export RESULT_NAME="PASS_FLASH_V0KG2_KEYGUARD_NOOP_ON_AGENT016"
export CONFIRM_PHRASE="确认刷入 v0.kg2-keyguard-noop-on-agent016 B 槽"
export FLASH_COMMAND="tools/r2-live-flash-v0.kg2-keyguard-noop-on-agent016.sh"
export VERIFY_SCRIPT="${ROOT_DIR}/tools/r2-verify-v0.kg2-keyguard-noop-on-agent016.sh"

exec "${ROOT_DIR}/tools/r2-live-flash-v0.agent0.16-dock-status-stability.sh" "$@"
