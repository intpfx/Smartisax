#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.sidebar-kotlin-rewrite.2"
export RESULT_TAG="SIDEBAR_KOTLIN_REWRITE_2"
export APK_ARTIFACT_TAG="sidebar-kotlin-rewrite.2"
export CANDIDATE_SHA256="5be1000ed07277c7ab107efde706e17347b267f1093ddf6a7915f10a2df6b523"
export SYSTEM_B_SHA256="ff53821e7da3c3bba60222353bd3cc6968e164cf20597f80d0c0ec3c6acddced"
export APK_SHA256="0d6566217c3d74239131e6844811d757827662ea917f221d93b1f9a3a49fd503"
export OFFLINE_VERIFIER="${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-2.sh"
export DEVICE_VERIFIER="${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-2-device.sh"
export POST_BOOT_VERIFY_COMMAND="tools/r2-verify-sidebar-kotlin-rewrite-2-device.sh --read-only"

exec "${ROOT_DIR}/tools/r2-sidebar-kotlin-rewrite-offline-preflight.sh" "$@"
