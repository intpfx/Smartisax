#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.sidebar-oem-restore"
export RESULT_TAG="SIDEBAR_OEM_RESTORE"
export EXPECTED_IMAGE_SHA256="67f14b2e06381395c0dd4d6337112687ac6f8a4322019c40533d011be7568437"
export CONFIRM_PHRASE="确认刷入 v0.sidebar-oem-restore B 槽"
export VERIFY="${ROOT_DIR}/tools/r2-verify-sidebar-oem-restore-device.sh"
export POST_VERIFY_DELAY_SECONDS="12"

exec "${ROOT_DIR}/tools/r2-live-flash-sidebar-kotlin-rewrite-5.sh" "$@"
