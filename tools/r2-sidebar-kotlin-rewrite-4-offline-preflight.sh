#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.sidebar-kotlin-rewrite.4"
export RESULT_TAG="SIDEBAR_KOTLIN_REWRITE_4"
export APK_ARTIFACT_TAG="sidebar-kotlin-rewrite.4"
export CANDIDATE_SHA256="e2c4f0e111800b713543da1b3bd23983e9dca575306eb16e7e3333eb5d42974a"
export SYSTEM_B_SHA256="377f4b943ab84d57b0b46cc99cb8d9a50c230c9f05b7a3db5f6e9db9ca4c3c3a"
export APK_SHA256="c499ae8ab90b5797b90e434c64608dd84e592919b7722809fb71f4d4a8db66ac"
export OFFLINE_VERIFIER="${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-4.sh"
export DEVICE_VERIFIER="${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-4-device.sh"
export POST_BOOT_VERIFY_COMMAND="tools/r2-verify-sidebar-kotlin-rewrite-4-device.sh --read-only"

exec "${ROOT_DIR}/tools/r2-sidebar-kotlin-rewrite-offline-preflight.sh" "$@"
