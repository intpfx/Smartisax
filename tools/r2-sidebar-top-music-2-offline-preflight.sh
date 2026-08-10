#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
VARIANT="v0.sidebar-top-music.2"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
CANDIDATE="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.sparse.img"
SYSTEM_B="${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.img"
APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.2-v2cert.apk"
SERVICES="${ROOT_DIR}/hard-rom/build/framework/services-sidebar-top-music.2-foo-bridge.jar"
CURRENT_ROLLBACK="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.1.sparse.img"
COLD_ROLLBACK="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img"
RETIRED_OEM="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-oem-restore.sparse.img"
OFFLINE_VERIFIER="${ROOT_DIR}/tools/r2-verify-sidebar-top-music-2.sh"
DEVICE_VERIFIER="${ROOT_DIR}/tools/r2-verify-sidebar-top-music-2-device.sh"
HEALTH_VERIFIER="${ROOT_DIR}/tools/r2-verify-sidebar-top-music-2-health.sh"
FLASH_HELPER="${ROOT_DIR}/tools/r2-live-flash-sidebar-top-music-2.sh"
REPORT="${INSPECT_DIR}/preflight-${VARIANT}-offline-$(date '+%Y%m%d-%H%M%S').txt"

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-sidebar-top-music-2-offline-preflight.sh

Checks the frozen .2 candidate, both retained rollback sparse images, local
three-image policy, complete offline PASS evidence, and future read-only/flash
entrypoints. It never invokes adb or fastboot.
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
    -name 'verify-v0.sidebar-top-music.2-complete-*.txt' \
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
  echo "boundary=local artifacts only; no USB, adb, fastboot, flash, reboot, misc erase, or /data mutation"
  echo

  check_hash candidate_sparse "$CANDIDATE" "112a9be45bf025aeeea5cbaaa4504b43c6e74a90318a4e83bed72185ecf82219"
  check_hash candidate_system_b "$SYSTEM_B" "e0f3b387f4c6680c3e0ffcaa0303138c9b421a6b92ac82af99e03ce2eeeee85c"
  check_hash candidate_sidebar_apk "$APK" "e042fa64184a67531f9ce6322329bcf0321d6d90b3a69c563ef44b4d420cda21"
  check_hash candidate_services_jar "$SERVICES" "cb534702bc58ff6f541af51efa63fe0aea05ddd386a1621880be5c7db5f3a0d8"
  check_hash current_dot1_rollback "$CURRENT_ROLLBACK" "7236b37a0e5e89080b7b9344bf73a3c835c5fdd45ed7c4c70e033a478403d365"
  check_hash cold_v04_rollback "$COLD_ROLLBACK" "313ec839f962a6ed5fddadc8c2180f40912b86da4c40f27f90bcb75e2fd4bfc5"

  [ ! -e "$RETIRED_OEM" ] || die "explicitly retired OEM restore sparse unexpectedly exists"
  sparse_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name 'super-*.sparse.img' | wc -l | tr -d '[:space:]')"
  [ "$sparse_count" -eq 3 ] || die "local sparse count is ${sparse_count}, expected 3"
  printf 'OK\tlocal_sparse_count\t%s\n' "$sparse_count"

  for tool in "$OFFLINE_VERIFIER" "$DEVICE_VERIFIER" "$HEALTH_VERIFIER" "$FLASH_HELPER"; do
    [ -x "$tool" ] || die "required entrypoint is unavailable: ${tool}"
  done
  offline_report="$(latest_report)"
  [ -n "$offline_report" ] || die "complete offline PASS report is missing"
  for marker in \
    'result=PASS_VERIFY_SIDEBAR_TOP_MUSIC_2_COMPONENTS' \
    'system_b_avb_fec_ext4=ok' \
    'apk_changed_members=classes2.dex' \
    'embedded_services_jar=reviewed_candidate_exact' \
    'frozen_retained_partitions=ok' \
    'sparse_system_b_slice=ok' \
    'result=PASS_OFFLINE_IMAGE_SIDEBAR_TOP_MUSIC_2_COMPLETE'
  do
    grep -Fq "$marker" "$offline_report" \
      || die "offline evidence is missing marker: ${marker}"
  done
  printf 'OK\toffline_evidence\t%s\n' "$offline_report"

  echo
  echo "result=PASS_OFFLINE_PREFLIGHT_SIDEBAR_TOP_MUSIC_2"
  echo "connected_preflight=not_run"
  echo "flash=not_authorized"
  echo "required_exact_confirmation=确认刷入 v0.sidebar-top-music.2 B 槽"
  echo "future_post_boot_verify=tools/r2-verify-sidebar-top-music-2-device.sh --read-only"
  echo "immediate_rollback=hard-rom/build/super-otatrust-v0.sidebar-top-music.1.sparse.img"
  echo "cold_rollback=hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img"
} 2>&1 | tee "$REPORT"

echo "Offline preflight report: ${REPORT}"
