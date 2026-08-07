#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.sidebar-kotlin-rewrite.2"
export RESULT_TAG="SIDEBAR_KOTLIN_REWRITE_2"
export APK_ARTIFACT_TAG="sidebar-kotlin-rewrite.2"
export SYSTEM_B_SHA256="ff53821e7da3c3bba60222353bd3cc6968e164cf20597f80d0c0ec3c6acddced"
export SUPER_SPARSE_SHA256="5be1000ed07277c7ab107efde706e17347b267f1093ddf6a7915f10a2df6b523"
export LOCAL_APK_SHA256="0d6566217c3d74239131e6844811d757827662ea917f221d93b1f9a3a49fd503"
export CLASSES_DEX_SHA256="7788d02812ffb8493992d30b080cf9957e3e3b8553ebc54db5f740aab2cd348d"
export SYSTEM_B_FREE_BLOCKS="14991"

exec "${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite.sh" "$@"
