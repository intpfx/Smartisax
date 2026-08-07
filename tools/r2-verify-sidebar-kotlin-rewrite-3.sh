#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.sidebar-kotlin-rewrite.3"
export RESULT_TAG="SIDEBAR_KOTLIN_REWRITE_3"
export APK_ARTIFACT_TAG="sidebar-kotlin-rewrite.3"
export SYSTEM_B_SHA256="0ddab8270b4d708680d8224b8430bed31efc2648c558038cf03dd1a28809d5b7"
export SUPER_SPARSE_SHA256="9376a83f033d9afc2d566fa1ece62c3e0ad1b3f9970d1791835f535a11584806"
export LOCAL_APK_SHA256="0400c3d0d96e53dbf9e9961d82cac3846bf88d4aebfbf24bce76418b9d9ea399"
export CLASSES_DEX_SHA256="c17ef346e987b745048726ec32b46b3587dede793052c2e519fa4099550bd3f1"
export SYSTEM_B_FREE_BLOCKS="14991"

exec "${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite.sh" "$@"
