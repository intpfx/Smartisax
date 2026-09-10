#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
VARIANT="v0.musicplayer-darkmode.2"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
CANDIDATE="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.sparse.img"
CURRENT_PHYSICAL="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.musicplayer-darkmode.1.sparse.img"
COMPARISON="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.musicplayer-darkmode.0.sparse.img"
RETIRED_OLDEST="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.3.4.sparse.img"
APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.music-darkmode.2-v2cert.apk"
SPARSE_MANIFEST="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.SHA256SUMS.txt"
SYSTEM_MANIFEST="${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.SHA256SUMS.txt"
RETENTION_REPORT="${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.retention.txt"
IMAGE_RETENTION_DIR="${ROOT_DIR}/hard-rom/inspect/image-retention"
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
    echo "Usage: tools/r2-verify-musicplayer-darkmode-2.sh --offline-image"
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
  echo "boundary=offline only; no USB, adb, fastboot, flash, reboot, settings write, or /data mutation"
  echo

  check_hash candidate_sparse "$CANDIDATE" "1eadf884cd52a0773df9eabafd3f118ddb2c975d899a0731211ec31f13d5f1ea"
  check_hash current_physical_dot1 "$CURRENT_PHYSICAL" "c20a92f93713f404aab72556f1db239c2b9c7cdc8493f15e0a6a2e39c8944679"
  check_hash rejected_comparison_dot0 "$COMPARISON" "7683ff3acbf612623306bd5fe491864445db84d49374954395e0c2e613b79e25"
  check_hash candidate_musicplayer_apk "$APK" "aab408c3cf5b5b6e6b78a8b5cbfa86be95518c692fbc1fe7dea616eae18c2e05"

  image_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name '*.img' -print | wc -l | tr -d '[:space:]')"
  sparse_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name 'super-*.sparse.img' -print | wc -l | tr -d '[:space:]')"
  raw_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name '*.img' ! -name 'super-*.sparse.img' -print | wc -l | tr -d '[:space:]')"
  [ "$image_count" -eq 3 ] || die "local image-body count is ${image_count}, expected 3"
  [ "$sparse_count" -eq 3 ] || die "local sparse count is ${sparse_count}, expected 3"
  [ "$raw_count" -eq 0 ] || die "raw image intermediates remain: ${raw_count}"
  [ ! -e "${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.img" ] \
    || die "transient MusicPlayer .2 raw system image unexpectedly exists"
  [ ! -e "$RETIRED_OLDEST" ] || die "retired oldest .3.4 sparse unexpectedly exists"
  printf 'local_image_body_count=%s\nlocal_sparse_count=%s\nraw_image_count=%s\nretired_oldest_dot34=absent\n' \
    "$image_count" "$sparse_count" "$raw_count"

  [ "$(manifest_value "$SPARSE_MANIFEST" super_sparse_sha256)" = \
      "1eadf884cd52a0773df9eabafd3f118ddb2c975d899a0731211ec31f13d5f1ea" ] \
    || die "sparse manifest candidate hash mismatch"
  [ "$(manifest_value "$SPARSE_MANIFEST" system_b_sha256)" = \
      "95278d2a128b1bb8fe7db4a2058666ac84875e47b31ab608a7e6c5757ec6168d" ] \
    || die "sparse manifest system_b hash mismatch"
  [ "$(manifest_value "$SYSTEM_MANIFEST" final_free_blocks)" = "8336" ] \
    || die "system manifest free-block gate mismatch"
  [ "$(manifest_value "$SYSTEM_MANIFEST" musicplayer_apk_sha256)" = \
      "aab408c3cf5b5b6e6b78a8b5cbfa86be95518c692fbc1fe7dea616eae18c2e05" ] \
    || die "system manifest MusicPlayer hash mismatch"
  [ "$(manifest_value "$SYSTEM_MANIFEST" held_stock_sha256)" = \
      "70fe7e478974ab94520b0eb5f4ad9438d0d56d51864219fc0112fa7bd1c4f4ee" ] \
    || die "system manifest held-stock hash mismatch"
  grep -Fq 'result=PASS_RETIRE_TRANSIENT_RAW_MUSICPLAYER_DARKMODE_2' "$RETENTION_REPORT" \
    || die "raw-retirement PASS evidence is missing"
  echo "frozen_manifests_and_retention=ok"

  cleanup_report="$(latest_report "$IMAGE_RETENTION_DIR" 'retire-oldest-rom-body-*.txt')"
  [ -n "$cleanup_report" ] || die "oldest-body cleanup report is missing"
  grep -Fq "retired_body=${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.3.4.sparse.img" "$cleanup_report" \
    || die "oldest-body cleanup target mismatch"
  grep -Fq 'retired_sha256=8ebde0783efe531a859fca8c7a5c12ae7aa720fb2492b1b7f66e7869e3cfde15' "$cleanup_report" \
    || die "oldest-body cleanup hash mismatch"
  grep -Fq 'result=PASS_PERMANENT_RETIRE_OLDEST_ROM_BODY' "$cleanup_report" \
    || die "oldest-body cleanup PASS evidence is missing"
  echo "oldest_body_cleanup_evidence=${cleanup_report}"

  build_report="$(latest_report "$INSPECT_DIR" 'build-v0.musicplayer-darkmode.2-*.txt')"
  offline_report="$(latest_report "$INSPECT_DIR" 'verify-v0.musicplayer-darkmode.2-offline-image-*.txt')"
  apk_report="$(latest_report "${ROOT_DIR}/hard-rom/inspect/musicplayer-darkmode-2-apk-only" 'verify-musicplayer-darkmode-2-apk-*.txt')"
  [ -n "$build_report" ] || die "accepted build report is missing"
  [ -n "$offline_report" ] || die "independent offline image report is missing"
  [ -n "$apk_report" ] || die "APK-only verification report is missing"
  grep -Fq 'result=PASS_BUILD_MUSICPLAYER_DARKMODE_2' "$build_report" \
    || die "latest build report is not PASS"
  grep -Fq 'result=PASS_OFFLINE_APK_ONLY_MUSICPLAYER_DARKMODE_2_TARGETED_POLISH' "$apk_report" \
    || die "latest APK-only report is not PASS"
  grep -Fq 'dot1_to_dot2_changed_resource_members=102' "$apk_report" \
    || die ".1 to .2 targeted resource evidence is missing"
  for marker in \
    'result=PASS_OFFLINE_IMAGE_MUSICPLAYER_DARKMODE_2' \
    'system_b_avb_fec_ext4=ok' \
    'source_oem_carrier_signature_boundary=expected_invalid_carried_oem_block' \
    'candidate_musicplayer_darkmode_2_signature_boundary=expected_invalid_carried_oem_block' \
    'held_stock_path=/system/priv-app/MusicPlayer/.MusicPlayer.apk.smartisax-v0musicdark2-stock-held' \
    'apk_changed_scope=resources.arsc,complete-rebuilt-res-tree' \
    'apk_promoted_rebuilt_resource_members=1656' \
    'apk_stock_resource_paths_removed=0' \
    'apk_rebuilt_resource_paths_added=11' \
    'apk_common_resource_paths_recompiled=91' \
    'apk_resource_tree_closure=exact' \
    'apk_manifest_and_dex=byte_identical' \
    'partition_system_b=8306688:6479480 sha256=95278d2a128b1bb8fe7db4a2058666ac84875e47b31ab608a7e6c5757ec6168d' \
    'frozen_retained_partitions=ok'; do
    grep -Fq "$marker" "$offline_report" \
      || die "independent image evidence is missing marker: ${marker}"
    echo "$marker"
  done
  echo "accepted_apk_evidence=${apk_report}"
  echo "accepted_build_evidence=${build_report}"
  echo "accepted_independent_image_evidence=${offline_report}"
  echo "result=PASS_OFFLINE_FLASH_READY_MUSICPLAYER_DARKMODE_2"
} 2>&1 | tee "$REPORT"

echo "Flash-ready verify report: ${REPORT}"
echo "Flash gate: exact confirmation and connected preflight remain required."
