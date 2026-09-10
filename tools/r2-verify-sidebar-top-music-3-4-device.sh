#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.sidebar-top-music.3.4"
export RESULT_TAG="SIDEBAR_TOP_MUSIC_3_4_BOOT_KEYGUARD"
export EXPECTED_APK_SHA256="54c27d35de7624f6ef8ff202658b4039e2770f99fcb31c8f40b0da904d47fa0b"
export EXPECTED_SERVICES_JAR_SHA256="cb534702bc58ff6f541af51efa63fe0aea05ddd386a1621880be5c7db5f3a0d8"
export EXPECTED_KEYGUARD_MODE="showing"
export SIDEBAR_WINDOW_MODE="optional"

exec "${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-device.sh" "$@"
