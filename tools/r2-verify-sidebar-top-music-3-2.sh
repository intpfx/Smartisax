#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
VARIANT="v0.sidebar-top-music.3.2"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
CANDIDATE="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.sparse.img"
CURRENT_ROLLBACK="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.3.1.sparse.img"
COLD_ROLLBACK="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img"
RETIRED_DOT2="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.2.sparse.img"
APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.3.2-v2cert.apk"
SPARSE_MANIFEST="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.SHA256SUMS.txt"
SYSTEM_MANIFEST="${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.SHA256SUMS.txt"
RETENTION_REPORT="${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.retention.txt"
REPORT="${INSPECT_DIR}/verify-${VARIANT}-flash-ready-$(date '+%Y%m%d-%H%M%S').txt"

die() { echo "error: $*" >&2; exit 1; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }
manifest_value() { awk -F= -v key="$2" '$1 == key {print substr($0, length(key) + 2); exit}' "$1"; }

check_hash() {
  local label="$1" path="$2" expected="$3" actual
  [ -f "$path" ] || die "missing ${label}: ${path}"
  actual="$(sha256_one "$path")"
  [ "$actual" = "$expected" ] \
    || die "${label} hash mismatch: actual=${actual} expected=${expected}"
  printf '%s_sha256=%s\n' "$label" "$actual"
}

latest_report() {
  local pattern="$1"
  find "$INSPECT_DIR" -maxdepth 1 -type f -name "$pattern" \
    -exec stat -f '%m %N' {} \; | sort -rn | sed -n '1s/^[0-9][0-9]* //p'
}

case "${1:-}" in
  --offline-image) ;;
  -h|--help|help|"")
    cat <<'USAGE'
Usage:
  tools/r2-verify-sidebar-top-music-3-2.sh --offline-image

Rehashes the frozen .3.2 candidate and both retained rollback images, checks
the three-image/raw-retirement policy, confirms the authorized .2 sparse is
absent, and binds the candidate to its accepted build and independent offline
image evidence. It never accesses a device.
USAGE
    exit 0
    ;;
  *) die "unknown argument: $1" ;;
esac

for file in "$SPARSE_MANIFEST" "$SYSTEM_MANIFEST" "$RETENTION_REPORT"; do
  [ -f "$file" ] || die "missing frozen evidence: ${file}"
done
mkdir -p "$INSPECT_DIR"

{
  echo "# ${VARIANT} frozen flash-ready verification"
  echo "boundary=offline only; no USB, adb, fastboot, flash, reboot, misc erase, or /data mutation"
  echo

  check_hash candidate_sparse "$CANDIDATE" "4a17544c2857531a982a20458cc87925975c775e075bddc3a6e866aa366baa5a"
  check_hash current_dot31_rollback "$CURRENT_ROLLBACK" "1677e1a3c80b8d3d70cd11277653cc064b9ced5ea6148abf5e821826b9e066c4"
  check_hash cold_v04_rollback "$COLD_ROLLBACK" "313ec839f962a6ed5fddadc8c2180f40912b86da4c40f27f90bcb75e2fd4bfc5"
  check_hash candidate_sidebar_apk "$APK" "3855e4171b209b3076aef7072e65547e774d45b6d4e4122dcf5d8366211c6ed8"

  image_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name '*.img' -print | wc -l | tr -d '[:space:]')"
  sparse_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name 'super-*.sparse.img' -print | wc -l | tr -d '[:space:]')"
  raw_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name '*.img' ! -name 'super-*.sparse.img' -print | wc -l | tr -d '[:space:]')"
  [ "$image_count" -eq 3 ] || die "local image-body count is ${image_count}, expected 3"
  [ "$sparse_count" -eq 3 ] || die "local sparse count is ${sparse_count}, expected 3"
  [ "$raw_count" -eq 0 ] || die "raw image intermediates remain: ${raw_count}"
  [ ! -e "$RETIRED_DOT2" ] || die "authorized-retired .2 sparse unexpectedly exists"
  [ ! -e "${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.img" ] \
    || die "transient .3.2 raw system image unexpectedly exists"
  printf 'local_image_body_count=%s\nlocal_sparse_count=%s\nraw_image_count=%s\nretired_dot2_sparse=absent\n' \
    "$image_count" "$sparse_count" "$raw_count"

  [ "$(manifest_value "$SPARSE_MANIFEST" super_sparse_sha256)" = \
      "4a17544c2857531a982a20458cc87925975c775e075bddc3a6e866aa366baa5a" ] \
    || die "sparse manifest candidate hash mismatch"
  [ "$(manifest_value "$SPARSE_MANIFEST" system_b_sha256)" = \
      "b1209d42ee63a1b9bcfed296621543f1b90a7a04e2e333f992c6dbf12c09b3ae" ] \
    || die "sparse manifest system_b hash mismatch"
  [ "$(manifest_value "$SYSTEM_MANIFEST" final_free_blocks)" = "21970" ] \
    || die "system manifest free-block gate mismatch"
  grep -Fq 'result=PASS_RETIRE_TRANSIENT_RAW_SIDEBAR_TOP_MUSIC_3_2' "$RETENTION_REPORT" \
    || die "raw-retirement PASS evidence is missing"
  echo "frozen_manifests_and_retention=ok"

  build_report="$(latest_report 'build-v0.sidebar-top-music.3.2-*.txt')"
  offline_report="$(latest_report 'verify-v0.sidebar-top-music.3.2-offline-image-*.txt')"
  [ -n "$build_report" ] || die "accepted build report is missing"
  [ -n "$offline_report" ] || die "independent offline image report is missing"
  grep -Fq 'result=PASS_BUILD_SIDEBAR_TOP_MUSIC_3_2' "$build_report" \
    || die "latest build report is not PASS"
  for marker in \
    'result=PASS_OFFLINE_IMAGE_SIDEBAR_TOP_MUSIC_3_2' \
    'system_b_avb_fec_ext4=ok' \
    'frozen_retained_partitions=ok' \
    'candidate_top_music_3_2_sidebar_signature_boundary=expected_invalid_carried_oem_block' \
    'apk_changed_members=classes2.dex' \
    'kotlin_callable_reference_count=0' \
    'kotlin_enum_entries_count=0' \
    'partition_system_b=8306688:6479480 sha256=b1209d42ee63a1b9bcfed296621543f1b90a7a04e2e333f992c6dbf12c09b3ae'
  do
    grep -Fq "$marker" "$offline_report" \
      || die "independent image evidence is missing marker: ${marker}"
    echo "$marker"
  done
  echo "accepted_build_evidence=${build_report}"
  echo "accepted_independent_image_evidence=${offline_report}"
  echo "result=PASS_OFFLINE_FLASH_READY_SIDEBAR_TOP_MUSIC_3_2"
} 2>&1 | tee "$REPORT"

echo "Flash-ready verify report: ${REPORT}"
echo "Flash gate: exact confirmation and connected preflight remain required."
