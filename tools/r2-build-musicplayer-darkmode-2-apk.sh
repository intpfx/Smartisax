#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

VARIANT="v0.musicplayer-darkmode.2" \
WORK_DIR="${ROOT_DIR}/hard-rom/work/musicplayer-darkmode-2-apk-only" \
RESOURCE_MERGE_MODE="full-resource-tree" \
RESOURCE_PROFILE="musicplayer-darkmode.2" \
OUT_APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.music-darkmode.2-v2cert.apk" \
REPORT="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.music-darkmode.2.manifest.tsv" \
SIG_REPORT="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.music-darkmode.2.signature.txt" \
exec "${ROOT_DIR}/tools/r2-build-musicplayer-darkmode-apk.sh" "$@"
