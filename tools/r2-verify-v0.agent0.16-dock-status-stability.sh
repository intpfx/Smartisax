#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

case "${1:-}" in
  --offline-image|--read-only) ;;
  -h|--help|help|"")
    cat <<'USAGE'
Usage:
  tools/r2-verify-v0.agent0.16-dock-status-stability.sh --offline-image
  tools/r2-verify-v0.agent0.16-dock-status-stability.sh --read-only

The offline mode verifies the fixed candidate hashes, APK semantics/signature,
retained v0.15 payloads, fsck/AVB/FEC, sparse and raw system_b slices, and
reproducible slot lpdump evidence. The read-only mode is intended only after a
confirmed flash and does not claim the unflashed candidate is live.
USAGE
    exit 0
    ;;
esac

export VARIANT="v0.agent0.16-dock-status-stability"
export EXPECTED_VERSION_CODE="68"
export EXPECTED_VERSION_NAME="0.7.17"
export EXPECTED_SMARTISAX_APK_SHA256="97175d9adefccb9322f4834a5b0131767345711565ef14251cf2294d3bf4e1a1"
export VERIFY_AGENT016_DOCK_STATUS_STABILITY="1"
export OFFLINE_RESULT_NAME="PASS_OFFLINE_IMAGE_V0AGENT016_DOCK_STATUS_STABILITY"
export READ_ONLY_RESULT_NAME="PASS_READ_ONLY_V0AGENT016_DOCK_STATUS_STABILITY"

exec "${ROOT_DIR}/tools/r2-verify-v0.agent0.15-lock-screen-restore.sh" "$@"
