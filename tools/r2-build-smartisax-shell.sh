#!/usr/bin/env bash
set -euo pipefail
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
case "${SMARTISAX_BUILD_BACKEND:-gradle}" in
  gradle) exec "${ROOT_DIR}/tools/r2-build-smartisax-shell-gradle.sh" "$@" ;;
  legacy-java)
    if find "${ROOT_DIR}/apps/SmartisaxShell/src" -name '*.kt' -print -quit | grep -q .; then
      echo "legacy-java cannot compile Kotlin; use the pre-conversion commit" >&2
      exit 2
    fi
    exec "${ROOT_DIR}/tools/r2-build-smartisax-shell-legacy-java.sh" "$@"
    ;;
  *) echo "SMARTISAX_BUILD_BACKEND must be gradle or legacy-java" >&2; exit 2 ;;
esac
