#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ROLLBACK_RELATIVE_PATH="hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img"
if [ -z "${TOOL_ROOT:-}" ]; then
  TOOL_ROOT="${ROOT_DIR}"
  if [ ! -f "${TOOL_ROOT}/${ROLLBACK_RELATIVE_PATH}" ]; then
    candidate_root="$(cd "${ROOT_DIR}/../.." && pwd)"
    if [ -f "${candidate_root}/${ROLLBACK_RELATIVE_PATH}" ]; then
      TOOL_ROOT="${candidate_root}"
    fi
  fi
fi
export TOOL_ROOT
export VARIANT="v0.kg2-native-dock-visual-restoration-v74"
export RESULT_NAME="PASS_FLASH_V0KG2_NATIVE_DOCK_VISUAL_RESTORATION_V74"
export CONFIRM_PHRASE="确认刷入 v0.kg2-native-dock-visual-restoration-v74 B 槽"
export FLASH_COMMAND="tools/r2-live-flash-v0.kg2-native-dock-visual-restoration-v74.sh"
export VERIFY_SCRIPT="${ROOT_DIR}/tools/r2-verify-v0.kg2-native-dock-visual-restoration-v74-device.sh"

exec "${ROOT_DIR}/tools/r2-live-flash-v0.agent0.16-dock-status-stability.sh" "$@"
