#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

VARIANT="v0.sidebar-top-music.3.2" \
APK_ARTIFACT_TAG="sidebar-top-music.3.2" \
  "${ROOT_DIR}/tools/r2-build-sidebar-top-music-apk.sh" "$@"
