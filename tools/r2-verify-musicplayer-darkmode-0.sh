#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
VARIANT="v0.musicplayer-darkmode.0"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
CANDIDATE="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.sparse.img"
CURRENT_PHYSICAL="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.3.4.sparse.img"
RETIRED_DOT33="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.3.3.sparse.img"
RETIRED_V04="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img"
APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.music-darkmode.0-v2cert.apk"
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
  local directory="$1" pattern="$2"
  find "$directory" -maxdepth 1 -type f -name "$pattern" \
    -exec stat -f '%m %N' {} \; | sort -rn | sed -n '1s/^[0-9][0-9]* //p'
}

case "${1:-}" in
  --offline-image) ;;
  -h|--help|help|"")
    cat <<'USAGE'
Usage:
  tools/r2-verify-musicplayer-darkmode-0.sh --offline-image

Rehashes the frozen MusicPlayer dark-mode sparse candidate and current physical
.3.4 rollback; checks the two-sparse/zero-raw inventory; confirms .3.3 and v0.4
remain retired; and binds the candidate to APK, build, independent image, held-
stock, AVB/FEC/ext4, and all-nine-partition evidence. It never accesses a
device.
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
  echo "boundary=offline only; no USB, no adb, no fastboot, no flash, no reboot, no settings write, or /data mutation"
  echo

  check_hash candidate_sparse "$CANDIDATE" "7683ff3acbf612623306bd5fe491864445db84d49374954395e0c2e613b79e25"
  check_hash current_physical_dot34 "$CURRENT_PHYSICAL" "8ebde0783efe531a859fca8c7a5c12ae7aa720fb2492b1b7f66e7869e3cfde15"
  check_hash candidate_musicplayer_apk "$APK" "c743c33e379710a3e936c0ade22608148e1a905461aa167b37a186bd9919fb21"

  image_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name '*.img' -print | wc -l | tr -d '[:space:]')"
  sparse_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name 'super-*.sparse.img' -print | wc -l | tr -d '[:space:]')"
  raw_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name '*.img' ! -name 'super-*.sparse.img' -print | wc -l | tr -d '[:space:]')"
  [ "$image_count" -eq 2 ] || die "local image-body count is ${image_count}, expected 2"
  [ "$sparse_count" -eq 2 ] || die "local sparse count is ${sparse_count}, expected 2"
  [ "$raw_count" -eq 0 ] || die "raw image intermediates remain: ${raw_count}"
  [ ! -e "$RETIRED_DOT33" ] || die "authorized-retired .3.3 sparse unexpectedly exists"
  [ ! -e "$RETIRED_V04" ] || die "authorized-retired v0.4 sparse unexpectedly exists"
  [ ! -e "${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.img" ] \
    || die "transient MusicPlayer raw system image unexpectedly exists"
  printf 'local_image_body_count=%s\nlocal_sparse_count=%s\nraw_image_count=%s\nretired_dot33_sparse=absent\nretired_v04_sparse=absent\n' \
    "$image_count" "$sparse_count" "$raw_count"

  [ "$(manifest_value "$SPARSE_MANIFEST" super_sparse_sha256)" = \
      "7683ff3acbf612623306bd5fe491864445db84d49374954395e0c2e613b79e25" ] \
    || die "sparse manifest candidate hash mismatch"
  [ "$(manifest_value "$SPARSE_MANIFEST" system_b_sha256)" = \
      "fd83dca31244c21d5dc657a596c71008ca06afeb4fe168889c77a227a4bf1936" ] \
    || die "sparse manifest system_b hash mismatch"
  [ "$(manifest_value "$SYSTEM_MANIFEST" final_free_blocks)" = "13318" ] \
    || die "system manifest free-block gate mismatch"
  [ "$(manifest_value "$SYSTEM_MANIFEST" musicplayer_apk_sha256)" = \
      "c743c33e379710a3e936c0ade22608148e1a905461aa167b37a186bd9919fb21" ] \
    || die "system manifest MusicPlayer hash mismatch"
  [ "$(manifest_value "$SYSTEM_MANIFEST" held_stock_sha256)" = \
      "736239dbce69a0eff00633e0b4cbf8b8ab2396dc2037e3f2e91dcc424892a42d" ] \
    || die "system manifest held-stock hash mismatch"
  grep -Fq 'result=PASS_RETIRE_TRANSIENT_RAW_MUSICPLAYER_DARKMODE_0' "$RETENTION_REPORT" \
    || die "raw-retirement PASS evidence is missing"
  echo "frozen_manifests_and_retention=ok"

  build_report="$(latest_report "$INSPECT_DIR" 'build-v0.musicplayer-darkmode.0-*.txt')"
  offline_report="$(latest_report "$INSPECT_DIR" 'verify-v0.musicplayer-darkmode.0-offline-image-*.txt')"
  apk_report="$(latest_report "${ROOT_DIR}/hard-rom/inspect/musicplayer-darkmode-apk-only" 'verify-musicplayer-darkmode-apk-*.txt')"
  [ -n "$build_report" ] || die "accepted build report is missing"
  [ -n "$offline_report" ] || die "independent offline image report is missing"
  [ -n "$apk_report" ] || die "APK-only verification report is missing"
  grep -Fq 'result=PASS_BUILD_MUSICPLAYER_DARKMODE_0' "$build_report" \
    || die "latest build report is not PASS"
  grep -Fq 'result=PASS_OFFLINE_APK_ONLY_MUSICPLAYER_DARKMODE_0' "$apk_report" \
    || die "latest APK-only report is not PASS"
  for marker in \
    'result=PASS_OFFLINE_IMAGE_MUSICPLAYER_DARKMODE_0' \
    'system_b_avb_fec_ext4=ok' \
    'source_oem_carrier_signature_boundary=valid' \
    'candidate_musicplayer_darkmode_0_signature_boundary=expected_invalid_carried_oem_block' \
    'held_stock_path=/system/priv-app/MusicPlayer/.MusicPlayer.apk.smartisax-v0musicdark0-stock-held' \
    'apk_changed_members=resources.arsc' \
    'apk_added_night_members=94' \
    'apk_manifest_and_dex=byte_identical' \
    'musicplayer_manifest_and_dex_preserved=ok' \
    'partition_system_b=8306688:6479480 sha256=fd83dca31244c21d5dc657a596c71008ca06afeb4fe168889c77a227a4bf1936' \
    'frozen_retained_partitions=ok'
  do
    grep -Fq "$marker" "$offline_report" \
      || die "independent image evidence is missing marker: ${marker}"
    echo "$marker"
  done
  echo "accepted_apk_evidence=${apk_report}"
  echo "accepted_build_evidence=${build_report}"
  echo "accepted_independent_image_evidence=${offline_report}"
  echo "result=PASS_OFFLINE_FLASH_READY_MUSICPLAYER_DARKMODE_0"
} 2>&1 | tee "$REPORT"

echo "Flash-ready verify report: ${REPORT}"
echo "Flash gate: exact confirmation and connected preflight remain required."
