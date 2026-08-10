#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
VARIANT="v0.sidebar-top-music.0"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
CANDIDATE="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.sparse.img"
SYSTEM_B="${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.img"
APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.0-v2cert.apk"
OEM_RESTORE="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-oem-restore.sparse.img"
COLD_ROLLBACK="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img"
RETIRED_DOT5="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.5.sparse.img"
OFFLINE_VERIFIER="${ROOT_DIR}/tools/r2-verify-sidebar-top-music.sh"
DEVICE_VERIFIER="${ROOT_DIR}/tools/r2-verify-sidebar-top-music-device.sh"
FLASH_HELPER="${ROOT_DIR}/tools/r2-live-flash-sidebar-top-music-0.sh"
REPORT="${INSPECT_DIR}/preflight-${VARIANT}-offline-$(date '+%Y%m%d-%H%M%S').txt"

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-sidebar-top-music-0-offline-preflight.sh

Checks local top-music candidate, current/rollback images, image-count policy,
offline PASS evidence, and future flash/verifier entrypoints. It never invokes
adb or fastboot and never accesses a physical device.
USAGE
}

die() { echo "error: $*" >&2; exit 1; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }

check_hash() {
  local label="$1" path="$2" expected="$3" actual
  [ -f "$path" ] || die "missing ${label}: ${path}"
  actual="$(sha256_one "$path")"
  [ "$actual" = "$expected" ] \
    || die "${label} hash mismatch: actual=${actual} expected=${expected}"
  printf 'OK\t%s\t%s\t%s\n' "$label" "$actual" "$path"
}

latest_report() {
  find "$INSPECT_DIR" -maxdepth 1 -type f \
    -name 'verify-v0.sidebar-top-music.0-offline-image-*.txt' \
    -exec stat -f '%m %N' {} \; | sort -rn | sed -n '1s/^[0-9][0-9]* //p'
}

case "${1:-}" in
  "") ;;
  -h|--help|help) usage; exit 0 ;;
  *) usage >&2; exit 2 ;;
esac

mkdir -p "$INSPECT_DIR"
{
  echo "# ${VARIANT} offline flash preflight"
  echo "boundary=local artifacts only; no USB, no adb, no fastboot, no flash, no reboot, no erase"
  echo

  check_hash candidate_sparse "$CANDIDATE" "b7efa1be9ab581b03f185361f3bc9caf111d6ea1695c1dbb60e622626d20b0bc"
  check_hash candidate_system_b "$SYSTEM_B" "ca39f3a1b93c07e456596aaf437e797651153c54888c3524a2f988fc01232e6d"
  check_hash candidate_sidebar_apk "$APK" "c33476c911a5593e01de91701a23ded207dedf6925052db24ba911fdf191d111"
  check_hash current_oem_restore "$OEM_RESTORE" "67f14b2e06381395c0dd4d6337112687ac6f8a4322019c40533d011be7568437"
  check_hash cold_v04_rollback "$COLD_ROLLBACK" "313ec839f962a6ed5fddadc8c2180f40912b86da4c40f27f90bcb75e2fd4bfc5"

  [ ! -e "$RETIRED_DOT5" ] || die "retired .5 sparse unexpectedly exists"
  sparse_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name 'super-*.sparse.img' | wc -l | tr -d '[:space:]')"
  [ "$sparse_count" -eq 3 ] || die "local sparse count is ${sparse_count}, expected 3"
  printf 'OK\tlocal_sparse_count\t%s\n' "$sparse_count"

  for tool in "$OFFLINE_VERIFIER" "$DEVICE_VERIFIER" "$FLASH_HELPER"; do
    [ -x "$tool" ] || die "required entrypoint is unavailable: ${tool}"
  done
  offline_report="$(latest_report)"
  [ -n "$offline_report" ] || die "offline PASS report is missing"
  for marker in \
    'result=PASS_OFFLINE_IMAGE_SIDEBAR_TOP_MUSIC_0' \
    'system_b_avb_fec_ext4=ok' \
    'apk_oem_manifest_classes_app_strip=byte_identical' \
    'top_music_namespace_and_core=ok' \
    'frozen_retained_partitions=ok' \
    'sparse_system_b_slice=ok'
  do
    grep -Fq "$marker" "$offline_report" \
      || die "offline evidence is missing marker: ${marker}"
  done
  printf 'OK\toffline_evidence\t%s\n' "$offline_report"

  echo
  echo "result=PASS_OFFLINE_PREFLIGHT_SIDEBAR_TOP_MUSIC_0"
  echo "connected_preflight=not_run"
  echo "flash=not_authorized"
  echo "required_exact_confirmation=确认刷入 v0.sidebar-top-music.0 B 槽"
  echo "future_post_boot_verify=tools/r2-verify-sidebar-top-music-device.sh --read-only"
  echo "rollback=hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img"
} 2>&1 | tee "$REPORT"

echo "Offline preflight report: ${REPORT}"
