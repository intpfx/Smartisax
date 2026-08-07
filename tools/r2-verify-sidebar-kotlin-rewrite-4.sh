#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.sidebar-kotlin-rewrite.4"
export RESULT_TAG="SIDEBAR_KOTLIN_REWRITE_4"
export APK_ARTIFACT_TAG="sidebar-kotlin-rewrite.4"
export SYSTEM_B_SHA256="377f4b943ab84d57b0b46cc99cb8d9a50c230c9f05b7a3db5f6e9db9ca4c3c3a"
export SUPER_SPARSE_SHA256="e2c4f0e111800b713543da1b3bd23983e9dca575306eb16e7e3333eb5d42974a"
export LOCAL_APK_SHA256="c499ae8ab90b5797b90e434c64608dd84e592919b7722809fb71f4d4a8db66ac"
export CLASSES_DEX_SHA256="5970276df7c6d828550b4da0146a72601f507a98e7d2429895d5b453048984b1"
export SYSTEM_B_FREE_BLOCKS="14991"

exec "${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite.sh" "$@"
