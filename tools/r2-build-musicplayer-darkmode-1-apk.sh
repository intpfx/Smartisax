#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

VARIANT="v0.musicplayer-darkmode.1" \
WORK_DIR="${ROOT_DIR}/hard-rom/work/musicplayer-darkmode-1-apk-only" \
RESOURCE_MERGE_MODE="full-resource-tree" \
OUT_APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.music-darkmode.1-v2cert.apk" \
REPORT="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.music-darkmode.1.manifest.tsv" \
SIG_REPORT="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.music-darkmode.1.signature.txt" \
  exec "${ROOT_DIR}/tools/r2-build-musicplayer-darkmode-apk.sh" "$@"
