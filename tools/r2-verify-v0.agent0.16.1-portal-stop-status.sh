#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

case "${1:-}" in
  --offline-image|--read-only) ;;
  -h|--help|help|"")
    cat <<'USAGE'
Usage:
  tools/r2-verify-v0.agent0.16.1-portal-stop-status.sh --offline-image
  tools/r2-verify-v0.agent0.16.1-portal-stop-status.sh --read-only

The offline mode verifies fixed hashes, APK semantics/signature, retained
v0.15 payloads, fsck/AVB/FEC, sparse/raw system_b slices, and lpdump evidence.
The read-only mode is intended only after a separately confirmed flash.
USAGE
    exit 0
    ;;
esac

export VARIANT="v0.agent0.16.1-portal-stop-status"
export EXPECTED_VERSION_CODE="69"
export EXPECTED_VERSION_NAME="0.7.18"
export EXPECTED_SMARTISAX_APK_SHA256="328ba67a238131bb22fa01521206df589fd86459e976735214b3b3e6ddd488a2"
export VERIFY_AGENT016_DOCK_STATUS_STABILITY="1"
export OFFLINE_RESULT_NAME="PASS_OFFLINE_IMAGE_V0AGENT0161_PORTAL_STOP_STATUS"
export READ_ONLY_RESULT_NAME="PASS_READ_ONLY_V0AGENT0161_PORTAL_STOP_STATUS"

exec "${ROOT_DIR}/tools/r2-verify-v0.agent0.15-lock-screen-restore.sh" "$@"
