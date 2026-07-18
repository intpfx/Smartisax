#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

if [ "${1:-}" = "-h" ] || [ "${1:-}" = "--help" ] || [ "${1:-}" = "help" ]; then
  cat <<'USAGE'
Usage:
  tools/r2-hardrom-build-v0.agent0.16-dock-status-stability.sh

Build SmartisaxShell 0.7.17/versionCode 68 into a new system_b and exact-current
sparse super derived only from live-proven v0.agent0.15-lock-screen-restore.
This is offline-only: it does not use adb/fastboot, flash, reboot, erase misc,
or change /data.
USAGE
  exit 0
fi
[ "$#" -eq 0 ] || { echo "error: unexpected argument: $1" >&2; exit 2; }

export VARIANT="v0.agent0.16-dock-status-stability"
export SOURCE_VARIANT="v0.agent0.15-lock-screen-restore"
export SOURCE_SYSTEM_B="${ROOT_DIR}/hard-rom/build/system-otatrust-v0.agent0.15-lock-screen-restore.img"
export SOURCE_SYSTEM_B_SHA256="64e2ffe273caa585e1c8713a4f028f3d9976ce9224b0ed2340797fe7538acfc9"
export SOURCE_SPARSE="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.agent0.15-lock-screen-restore.sparse.img"
export SOURCE_SPARSE_SHA256="5c4500fb5c95092887b5621a451f0f6277902b64ad416d1474f6f5106f349649"
export SOURCE_SMARTISAX_APK_SHA256="3ea6ad103e9ac48f38d9305a40e5566d223ed245df5e175943b323041f29c515"
export EXPECTED_SMARTISAX_APK_SHA256="97175d9adefccb9322f4834a5b0131767345711565ef14251cf2294d3bf4e1a1"
export PACKAGE_DIR_MTIME_HEX="${PACKAGE_DIR_MTIME_HEX:-0x6a5b4440}"
export PACKAGE_DIR_MTIME_NOTE="${PACKAGE_DIR_MTIME_NOTE:-2026-07-18 16:00:00 +0800; invalidates Smartisax package scan cache after Smartisax 0.7.17 dock/status stability update}"
export PURPOSE="Agent v0.16 dock/status stability on top of live-proven v0.agent0.15: ship SmartisaxShell 0.7.17 with guarded resume/focus status synchronization, 250ms deferred scoped refresh, running-only Agent/Portal polling, RAF-batched Dock dragging with solid drag/expanded surfaces, complete brightness labels, restored Agent transcript evidence, and CameraManager TorchCallback state without Smartisax torch_state setting writes."
export RESULT_NAME="PASS_BUILD_V0AGENT016_DOCK_STATUS_STABILITY"

"${ROOT_DIR}/tools/r2-hardrom-build-v0.agent0.15-lock-screen-restore.sh"

SIMG2IMG="${SIMG2IMG:-${ROOT_DIR}/third_party/lpunpack_and_lpmake_cmake/bin/simg2img}"
LPDUMP="${LPDUMP:-${ROOT_DIR}/third_party/lpunpack_and_lpmake_cmake/bin/lpdump}"
OUT_SPARSE="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.sparse.img"
SYSTEM_B_IMG="${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.img"
SUPER_MANIFEST="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.SHA256SUMS.txt"
SPARSE_MANIFEST="${OUT_SPARSE}.SHA256SUMS.txt"
WORK_DIR="${ROOT_DIR}/hard-rom/work/${VARIANT}"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
RAW_SUPER="${WORK_DIR}/candidate-${VARIANT}-super.raw-for-lpdump.img"
LPDUMP_SLOT0="${OUT_SPARSE}.lpdump-slot0.txt"
LPDUMP_SLOT1="${OUT_SPARSE}.lpdump-slot1.txt"
LPDUMP_ALL="${OUT_SPARSE}.lpdump.txt"
RAW_SUPER_SIZE=10737418240
SYSTEM_B_START_SECTORS=8306688
SYSTEM_B_SIZE_SECTORS=6217336
LAYOUT_REPORT="${INSPECT_DIR}/layout-${VARIANT}-$(date '+%Y%m%d-%H%M%S').txt"

[ -x "$SIMG2IMG" ] || { echo "error: missing executable: $SIMG2IMG" >&2; exit 1; }
[ -x "$LPDUMP" ] || { echo "error: missing executable: $LPDUMP" >&2; exit 1; }
mkdir -p "$WORK_DIR" "$INSPECT_DIR"
trap 'rm -f "$RAW_SUPER"' EXIT

{
  echo "# ${VARIANT} exact-current raw/lpdump evidence"
  echo "timestamp=$(date '+%Y-%m-%d %H:%M:%S')"
  echo "boundary=offline layout verification only; temporary raw super is deleted on exit"
  rm -f "$RAW_SUPER" "$LPDUMP_SLOT0" "$LPDUMP_SLOT1" "$LPDUMP_ALL"
  "$SIMG2IMG" "$OUT_SPARSE" "$RAW_SUPER"
  raw_size="$(stat -f %z "$RAW_SUPER" 2>/dev/null || stat -c %s "$RAW_SUPER")"
  [ "$raw_size" -eq "$RAW_SUPER_SIZE" ] || { echo "error: raw super size mismatch: $raw_size" >&2; exit 1; }
  raw_hash="$(shasum -a 256 "$RAW_SUPER" | awk '{print $1}')"
  "$LPDUMP" -s 0 "$RAW_SUPER" > "$LPDUMP_SLOT0"
  "$LPDUMP" -s 1 "$RAW_SUPER" > "$LPDUMP_SLOT1"
  cat "$LPDUMP_SLOT0" "$LPDUMP_SLOT1" > "$LPDUMP_ALL"
  grep -q 'Name: system_b' "$LPDUMP_SLOT1" || { echo "error: lpdump slot1 missing system_b" >&2; exit 1; }
  grep -q 'system_b (6217336 sectors)' "$LPDUMP_SLOT1" || { echo "error: lpdump system_b extent mismatch" >&2; exit 1; }
  slice_hash="$(dd if="$RAW_SUPER" bs=512 skip="$SYSTEM_B_START_SECTORS" count="$SYSTEM_B_SIZE_SECTORS" status=none | shasum -a 256 | awk '{print $1}')"
  system_hash="$(shasum -a 256 "$SYSTEM_B_IMG" | awk '{print $1}')"
  [ "$slice_hash" = "$system_hash" ] || { echo "error: raw super system_b slice mismatch: ${slice_hash} != ${system_hash}" >&2; exit 1; }
  slot0_hash="$(shasum -a 256 "$LPDUMP_SLOT0" | awk '{print $1}')"
  slot1_hash="$(shasum -a 256 "$LPDUMP_SLOT1" | awk '{print $1}')"
  all_hash="$(shasum -a 256 "$LPDUMP_ALL" | awk '{print $1}')"
  for manifest in "$SUPER_MANIFEST" "$SPARSE_MANIFEST"; do
    {
      echo "raw_super_size=${raw_size}"
      echo "raw_super_sha256=${raw_hash}"
      echo "raw_system_b_start_sectors=${SYSTEM_B_START_SECTORS}"
      echo "raw_system_b_size_sectors=${SYSTEM_B_SIZE_SECTORS}"
      echo "raw_system_b_slice_sha256=${slice_hash}"
      echo "lpdump_slot0=${LPDUMP_SLOT0}"
      echo "lpdump_slot0_sha256=${slot0_hash}"
      echo "lpdump_slot1=${LPDUMP_SLOT1}"
      echo "lpdump_slot1_sha256=${slot1_hash}"
      echo "lpdump_all=${LPDUMP_ALL}"
      echo "lpdump_all_sha256=${all_hash}"
      echo "layout_report=${LAYOUT_REPORT}"
    } >> "$manifest"
  done
  echo "raw_super_size=${raw_size}"
  echo "raw_super_sha256=${raw_hash}"
  echo "raw_system_b_slice_sha256=${slice_hash}"
  echo "lpdump_slot0_sha256=${slot0_hash}"
  echo "lpdump_slot1_sha256=${slot1_hash}"
  echo "lpdump_all_sha256=${all_hash}"
  echo "result=PASS_LAYOUT_V0AGENT016_DOCK_STATUS_STABILITY"
} 2>&1 | tee "$LAYOUT_REPORT"

rm -f "$RAW_SUPER"
trap - EXIT
echo "Layout report: $LAYOUT_REPORT"
