#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
VARIANT="v0.sidebar-top-music.3.4"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
CANDIDATE="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.sparse.img"
PENDING_MUSIC="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.musicplayer-darkmode.0.sparse.img"
RETIRED_DOT33="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.3.3.sparse.img"
RETIRED_V04="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img"
RETIRED_DOT32="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.3.2.sparse.img"
APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.3.4-v2cert.apk"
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
  tools/r2-verify-sidebar-top-music-3-4.sh --offline-image

Rehashes the frozen/current .3.4 image and pending MusicPlayer candidate; checks
the two-image/raw-retirement inventory; confirms retired v0.4, .3.3, and .3.2 sparse
images are absent; and binds the candidate to accepted APK, build, and
independent offline-image evidence. It never accesses a device.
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

  check_hash candidate_sparse "$CANDIDATE" "8ebde0783efe531a859fca8c7a5c12ae7aa720fb2492b1b7f66e7869e3cfde15"
  check_hash pending_musicplayer_candidate "$PENDING_MUSIC" "7683ff3acbf612623306bd5fe491864445db84d49374954395e0c2e613b79e25"
  check_hash candidate_sidebar_apk "$APK" "54c27d35de7624f6ef8ff202658b4039e2770f99fcb31c8f40b0da904d47fa0b"

  image_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name '*.img' -print | wc -l | tr -d '[:space:]')"
  sparse_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name 'super-*.sparse.img' -print | wc -l | tr -d '[:space:]')"
  raw_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name '*.img' ! -name 'super-*.sparse.img' -print | wc -l | tr -d '[:space:]')"
  [ "$image_count" -eq 2 ] || die "local image-body count is ${image_count}, expected 2"
  [ "$sparse_count" -eq 2 ] || die "local sparse count is ${sparse_count}, expected 2"
  [ "$raw_count" -eq 0 ] || die "raw image intermediates remain: ${raw_count}"
  [ ! -e "$RETIRED_V04" ] || die "authorized-retired v0.4 sparse unexpectedly exists"
  [ ! -e "$RETIRED_DOT33" ] || die "authorized-retired .3.3 sparse unexpectedly exists"
  [ ! -e "$RETIRED_DOT32" ] || die "authorized-retired .3.2 sparse unexpectedly exists"
  [ ! -e "${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.img" ] \
    || die "transient .3.4 raw system image unexpectedly exists"
  printf 'local_image_body_count=%s\nlocal_sparse_count=%s\nraw_image_count=%s\nretired_v04_sparse=absent\nretired_dot33_sparse=absent\nretired_dot32_sparse=absent\n' \
    "$image_count" "$sparse_count" "$raw_count"

  [ "$(manifest_value "$SPARSE_MANIFEST" super_sparse_sha256)" = \
      "8ebde0783efe531a859fca8c7a5c12ae7aa720fb2492b1b7f66e7869e3cfde15" ] \
    || die "sparse manifest candidate hash mismatch"
  [ "$(manifest_value "$SPARSE_MANIFEST" system_b_sha256)" = \
      "79a4c2ed60596bd89d6fee1b0e59222aa30c27d0e691d81ae431eca720e4ce87" ] \
    || die "sparse manifest system_b hash mismatch"
  [ "$(manifest_value "$SYSTEM_MANIFEST" final_free_blocks)" = "18310" ] \
    || die "system manifest free-block gate mismatch"
  grep -Fq 'result=PASS_RETIRE_TRANSIENT_RAW_SIDEBAR_TOP_MUSIC_3_4' "$RETENTION_REPORT" \
    || die "raw-retirement PASS evidence is missing"
  echo "frozen_manifests_and_retention=ok"

  build_report="$(latest_report 'build-v0.sidebar-top-music.3.4-*.txt')"
  offline_report="$(latest_report 'verify-v0.sidebar-top-music.3.4-offline-image-*.txt')"
  apk_report="$(latest_report 'verify-v0.sidebar-top-music.3.4-apk-*.txt')"
  [ -n "$build_report" ] || die "accepted build report is missing"
  [ -n "$offline_report" ] || die "independent offline image report is missing"
  [ -n "$apk_report" ] || die "APK-only verification report is missing"
  grep -Fq 'result=PASS_BUILD_SIDEBAR_TOP_MUSIC_3_4' "$build_report" \
    || die "latest build report is not PASS"
  grep -Fq 'result=PASS_APK_SIDEBAR_TOP_MUSIC_3_4_PROGRESS_VISUAL' "$apk_report" \
    || die "latest APK-only report is not PASS"
  for marker in \
    'result=PASS_OFFLINE_IMAGE_SIDEBAR_TOP_MUSIC_3_4' \
    'system_b_avb_fec_ext4=ok' \
    'frozen_retained_partitions=ok' \
    'candidate_top_music_3_4_sidebar_signature_boundary=expected_invalid_carried_oem_block' \
    'apk_changed_members=classes2.dex' \
    'kotlin_callable_reference_count=0' \
    'kotlin_enum_entries_count=0' \
    'partition_system_b=8306688:6479480 sha256=79a4c2ed60596bd89d6fee1b0e59222aa30c27d0e691d81ae431eca720e4ce87'
  do
    grep -Fq "$marker" "$offline_report" \
      || die "independent image evidence is missing marker: ${marker}"
    echo "$marker"
  done
  echo "accepted_apk_evidence=${apk_report}"
  echo "accepted_build_evidence=${build_report}"
  echo "accepted_independent_image_evidence=${offline_report}"
  echo "result=PASS_OFFLINE_FLASH_READY_SIDEBAR_TOP_MUSIC_3_4"
} 2>&1 | tee "$REPORT"

echo "Flash-ready verify report: ${REPORT}"
echo "Flash gate: exact confirmation and connected preflight remain required."
