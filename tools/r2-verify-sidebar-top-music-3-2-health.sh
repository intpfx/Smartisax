#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/v0.sidebar-top-music.3.2"
REPORT="${INSPECT_DIR}/health-v0.sidebar-top-music.3.2-$(date '+%Y%m%d-%H%M%S').txt"

mkdir -p "$INSPECT_DIR"
VARIANT="v0.sidebar-top-music.3.2" \
RESULT_TAG="SIDEBAR_TOP_MUSIC_3_2" \
OPTIONAL_REGISTRATION_MODE="absent" \
  "${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-2-health.sh" "$@" \
  2>&1 | tee "$REPORT"

echo "Health report: ${REPORT}"
