#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
SERIAL="${SERIAL:-REDACTED_DEVICE_SERIAL}"
DEBUGFS="/opt/homebrew/opt/e2fsprogs/sbin/debugfs"
E2FSCK="/opt/homebrew/opt/e2fsprogs/sbin/e2fsck"
AVBTOOL="$ROOT_DIR/hard-rom/tools/avbtool.py"
SPARSE_TOOL="$ROOT_DIR/tools/r2-sparse-partition-patch.py"
SPARSE_EVIDENCE="$ROOT_DIR/tools/r2-sparse-logical-evidence.py"
ROOT_HELPER="$ROOT_DIR/tools/r2-root.sh"
KEYGUARD_VERIFIER="$ROOT_DIR/tools/r2-verify-v0.kg2-torch-observer-null-guard.sh"
VARIANT="v0.media1-qcom-extractor-fallback"

SOURCE_SPARSE="$ROOT_DIR/hard-rom/build/super-otatrust-v0.kg2-torch-observer-null-guard.sparse.img"
SOURCE_SPARSE_HASH="160ce0055b33517db545e0c653d456b313f92c4449d0d22d9df56ccb50806362"
SOURCE_SYSTEM="$ROOT_DIR/hard-rom/build/system-otatrust-v0.kg2-torch-observer-null-guard.img"
SOURCE_SYSTEM_HASH="0efd2006a2569e1ddc4350aa18de162dfdb37d56ba3353557a5edb8b6771fffa"
SYSTEM_EXT="$ROOT_DIR/hard-rom/build/system-ext-otatrust-v0.media1-qcom-extractor-fallback.img"
SYSTEM_EXT_HASH="fbf05504cd20ab3c47b4652b8bd4c55adc40cd437b2f36cc08cbbc77780433ff"
SYSTEM_EXT_EXT4_HASH="013741e7facb3f5c0241226f3d045f498979189e508d60cf0dca6cf63a9cf19c"
SPARSE="$ROOT_DIR/hard-rom/build/super-otatrust-v0.media1-qcom-extractor-fallback.sparse.img"
SPARSE_HASH="ba8e92b30ed2176bc397edab9a43ce02c8a64863d66ecf9bc8c9a1288b8e2906"
RAW_HASH="840bc1180f1b877532fd47aed952639e358f5b5cb0fee47c4841641eeeab3d65"
MANIFEST="$ROOT_DIR/hard-rom/build/super-otatrust-v0.media1-qcom-extractor-fallback.SHA256SUMS.txt"
INSPECT_DIR="$ROOT_DIR/hard-rom/inspect/v0.media1-qcom-extractor-fallback"
TEMP_WORK=""

die() { echo "error: $*" >&2; exit 1; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }
require_hash() {
  [ -f "$1" ] || die "missing file: $1"
  local actual
  actual="$(sha256_one "$1")"
  [ "$actual" = "$2" ] || die "hash mismatch for $1: actual=$actual expected=$2"
}
exists_in_image() {
  ! "$DEBUGFS" -R "stat $2" "$1" 2>&1 | grep -q 'File not found'
}
inode_in_image() {
  "$DEBUGFS" -R "stat $2" "$1" 2>/dev/null | awk '$1 == "Inode:" {print $2; exit}'
}
dump_hash() {
  "$DEBUGFS" -R "dump $2 $3" "$1" >/dev/null 2>&1
  require_hash "$3" "$4"
}
cleanup() {
  if [ -n "$TEMP_WORK" ] && [ -d "$TEMP_WORK" ] && [[ "$(basename "$TEMP_WORK")" == smartisax-media1.* ]]; then
    find "$TEMP_WORK" -depth -delete
  fi
}
trap cleanup EXIT

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-verify-v0.media1-qcom-extractor-fallback.sh --offline-image
  tools/r2-verify-v0.media1-qcom-extractor-fallback.sh --read-only
USAGE
}

offline() {
  require_hash "$SOURCE_SPARSE" "$SOURCE_SPARSE_HASH"
  require_hash "$SOURCE_SYSTEM" "$SOURCE_SYSTEM_HASH"
  require_hash "$SYSTEM_EXT" "$SYSTEM_EXT_HASH"
  require_hash "$SPARSE" "$SPARSE_HASH"
  [ -f "$MANIFEST" ] || die "missing manifest: $MANIFEST"
  mkdir -p "$INSPECT_DIR"
  TEMP_WORK="$(mktemp -d /tmp/smartisax-media1.XXXXXX)"
  local source_part="$TEMP_WORK/source.img"
  local source_ext4="$TEMP_WORK/source-ext4.img"
  local candidate="$TEMP_WORK/candidate-ext4.img"
  local report="$INSPECT_DIR/verify-$VARIANT-offline-image-$(date '+%Y%m%d-%H%M%S').txt"
  {
    echo "# $VARIANT offline verification"
    echo "boundary=offline only; no adb, no fastboot, no flash, no reboot, no media restore, no /data mutation"
    "$SPARSE_TOOL" --source-sparse "$SOURCE_SPARSE" --extent system_ext_b=14524416:578352 \
      --extract-image "system_ext_b=$source_part"
    require_hash "$source_part" 3f994cb1a7f2e82af007969ce7035e0ded83da90a0bef20f6142ac7e303c4f6a
    cp -c "$source_part" "$source_ext4"
    python3 "$AVBTOOL" erase_footer --image "$source_ext4"
    require_hash "$source_ext4" a38c3b15b3551274bc2775f0d5389c68ef07a5d04502fee7b7e3e2a8adcdf706
    cp -c "$SYSTEM_EXT" "$candidate"
    python3 "$AVBTOOL" info_image --image "$candidate" > "$TEMP_WORK/avb.txt"
    grep -q 'FEC num roots:         2' "$TEMP_WORK/avb.txt" || die "FEC roots changed"
    grep -q 'Partition Name:        system_ext' "$TEMP_WORK/avb.txt" || die "AVB partition changed"
    python3 "$AVBTOOL" erase_footer --image "$candidate"
    require_hash "$candidate" "$SYSTEM_EXT_EXT4_HASH"
    "$E2FSCK" -fn "$candidate" > "$TEMP_WORK/e2fsck.txt"

    python3 - "$source_ext4" "$candidate" <<'PY'
import sys
expected = [1072, 1073, 1074, 1088, 1089, 1090, 1400, 134344757, 268550197]
changed, offset = [], 0
with open(sys.argv[1], "rb") as left, open(sys.argv[2], "rb") as right:
    while True:
        a, b = left.read(1048576), right.read(1048576)
        if not a and not b:
            break
        changed.extend(offset + i for i, pair in enumerate(zip(a, b)) if pair[0] != pair[1])
        offset += len(a)
if changed != expected:
    raise SystemExit(f"ext4 diff mismatch: {changed}")
print("final_ext4_changed_offsets=" + " ".join(map(str, changed)))
PY

    ! exists_in_image "$candidate" /lib/extractors/libmmparserextractor.so || die "32-bit public .so remains"
    ! exists_in_image "$candidate" /lib64/extractors/libmmparserextractor.so || die "64-bit public .so remains"
    exists_in_image "$candidate" /lib/extractors/libmmparserextractor.no || die "32-bit .no missing"
    exists_in_image "$candidate" /lib64/extractors/libmmparserextractor.no || die "64-bit .no missing"
    [ "$(inode_in_image "$candidate" /lib/extractors/libmmparserextractor.no)" = 579 ] || die "32-bit inode changed"
    [ "$(inode_in_image "$candidate" /lib64/extractors/libmmparserextractor.no)" = 851 ] || die "64-bit inode changed"
    [ "$(inode_in_image "$candidate" /lib/libmmparser_lite.so)" = 627 ] || die "32-bit lite inode changed"
    [ "$(inode_in_image "$candidate" /lib64/libmmparser_lite.so)" = 911 ] || die "64-bit lite inode changed"
    dump_hash "$candidate" /lib/extractors/libmmparserextractor.no "$TEMP_WORK/lib32" b088fd9d7af9b1848f1106c12a755eefea2f2d52997e46ea77896a197bf7eaf8
    dump_hash "$candidate" /lib64/extractors/libmmparserextractor.no "$TEMP_WORK/lib64" 3e5b83abaadd2a91fb597eef3e03e7610137abb0f9cda5f113cd749e05c473fe
    dump_hash "$candidate" /lib/libmmparser_lite.so "$TEMP_WORK/lite32" 392508f19d5a00ba0e62738042dd198cf02f95a17b1d150c1ae4377be82558ef
    dump_hash "$candidate" /lib64/libmmparser_lite.so "$TEMP_WORK/lite64" 76b36b78dc7673ec14b4c913fc4fb67507cea94bb1f212e49b97f8aa91d2d254
    "$DEBUGFS" -R stats "$candidate" 2>/dev/null | grep -q '^Free blocks:[[:space:]]*175$' || die "free blocks changed"
    "$DEBUGFS" -R stats "$candidate" 2>/dev/null | grep -q '^Free inodes:[[:space:]]*5$' || die "free inodes changed"
    echo "qcom_extractors=public_so_absent held_no_inodes_hashes_unchanged"
    echo "lite_libraries=paths_inodes_hashes_unchanged"
    echo "e2fsck_fn=clean"

    "$SPARSE_TOOL" --source-sparse "$SPARSE" --extent system_ext_b=14524416:578352 \
      --verify-image "system_ext_b=$SYSTEM_EXT"
    "$SPARSE_TOOL" --source-sparse "$SPARSE" --extent system_b=8306688:6217336 \
      --verify-image "system_b=$SOURCE_SYSTEM"
    logical="$("$SPARSE_EVIDENCE" --source-sparse "$SPARSE" --logical-sha256)"
    printf '%s\n' "$logical"
    grep -qx "logical_sha256=$RAW_HASH" <<<"$logical" || die "logical raw hash mismatch"
    require_hash "$SPARSE.lpdump-slot0.txt" 917f21938a2b4fe642a7b07f454115b72448f02979aeaca94714f02125530cf8
    require_hash "$SPARSE.lpdump-slot1.txt" 7d754c174a148afb79e2593b47ba3e5c3aeae1e03e9b2bc75a93cc45a31f47d7
    grep -q "super_sparse_sha256=$SPARSE_HASH" "$MANIFEST" || die "manifest sparse hash mismatch"
    grep -q "logical_raw_super_sha256=$RAW_HASH" "$MANIFEST" || die "manifest raw hash mismatch"
    echo "reproducible_build_hashes=ext4:$SYSTEM_EXT_EXT4_HASH system_ext:$SYSTEM_EXT_HASH sparse:$SPARSE_HASH logical_raw:$RAW_HASH"
    echo "quarantined_media_restore=not_performed"
    echo "result=PASS_OFFLINE_IMAGE_V0MEDIA1_QCOM_EXTRACTOR_FALLBACK"
  } 2>&1 | tee "$report"
  echo "Offline verify report: $report"
}

read_only() {
  command -v adb >/dev/null 2>&1 || die "missing adb"
  mkdir -p "$INSPECT_DIR"
  local report="$INSPECT_DIR/verify-$VARIANT-device-read-only-$(date '+%Y%m%d-%H%M%S').txt"
  local media_log="$INSPECT_DIR/verify-$VARIANT-device-media-log-$(date '+%Y%m%d-%H%M%S').txt"
  {
    echo "# $VARIANT device read-only verification"
    echo "boundary=read-only only; no flash, no reboot, no media restore, no /data mutation"
    "$KEYGUARD_VERIFIER" --read-only
    state="$("$ROOT_HELPER" cmd '
      test ! -e /system_ext/lib/extractors/libmmparserextractor.so;
      test ! -e /system_ext/lib64/extractors/libmmparserextractor.so;
      stat -c "lib32=%i:%s:%a:%u:%g" /system_ext/lib/extractors/libmmparserextractor.no;
      stat -c "lib64=%i:%s:%a:%u:%g" /system_ext/lib64/extractors/libmmparserextractor.no;
      stat -c "lite32=%i:%s:%a:%u:%g" /system_ext/lib/libmmparser_lite.so;
      stat -c "lite64=%i:%s:%a:%u:%g" /system_ext/lib64/libmmparser_lite.so;
      sha256sum /system_ext/lib/extractors/libmmparserextractor.no /system_ext/lib64/extractors/libmmparserextractor.no /system_ext/lib/libmmparser_lite.so /system_ext/lib64/libmmparser_lite.so;
      test ! -e /sdcard/Download/QuarkDownloads/IMG_1107.MOV;
      test ! -e /storage/emulated/0/Download/QuarkDownloads/IMG_1107.MOV;
      test ! -e /data/system/smartisax-media-quarantine/.IMG_1107.MOV.copying;
      stat -c "quarantine=%i:%s:%a:%u:%g:%C" /data/system/smartisax-media-quarantine/IMG_1107.MOV;
      sha256sum /data/system/smartisax-media-quarantine/IMG_1107.MOV;
      for P in media.extractor media.codec media.swcodec mediaserver; do printf "%s=" "$P"; pidof "$P"; done
    ')"
    printf '%s\n' "$state"
    grep -q 'lib32=579:75580:644:0:0' <<<"$state" || die "32-bit plugin metadata mismatch"
    grep -q 'lib64=851:121000:644:0:0' <<<"$state" || die "64-bit plugin metadata mismatch"
    grep -q 'lite32=627:915736:644:0:0' <<<"$state" || die "32-bit lite metadata mismatch"
    grep -q 'lite64=911:1393952:644:0:0' <<<"$state" || die "64-bit lite metadata mismatch"
    for hash in \
      b088fd9d7af9b1848f1106c12a755eefea2f2d52997e46ea77896a197bf7eaf8 \
      3e5b83abaadd2a91fb597eef3e03e7610137abb0f9cda5f113cd749e05c473fe \
      392508f19d5a00ba0e62738042dd198cf02f95a17b1d150c1ae4377be82558ef \
      76b36b78dc7673ec14b4c913fc4fb67507cea94bb1f212e49b97f8aa91d2d254; do
      grep -q "$hash" <<<"$state" || die "device library hash missing: $hash"
    done
    grep -Eq 'quarantine=[0-9]+:4918342:600:0:0:u:object_r:system_data_file:s0' <<<"$state" || die "quarantine metadata mismatch"
    grep -q 26668edca701334403dc19f377d811e8b2e4e4e1d375e8275635de8f6a667f7d <<<"$state" || die "quarantine hash mismatch"
    for process in media.extractor media.codec media.swcodec mediaserver; do
      grep -Eq "^$process=[0-9]+$" <<<"$state" || die "media process missing: $process"
    done
    adb -s "$SERIAL" logcat -d -v threadtime -b main -b system -b crash \
      | LC_ALL=C tr -d '\r' > "$media_log"
    local media_process_pattern='media\.extractor|media\.codec|media\.swcodec|mediaserver|mmparser'
    local crash_pattern='FATAL EXCEPTION|Fatal signal|tombstone|Scudo ERROR|abort message|has died|crash|killed'
    if grep -Ei \
      "(${media_process_pattern}).*(${crash_pattern})|(${crash_pattern}).*(${media_process_pattern})" \
      "$media_log" > "$media_log.matches"; then
      cat "$media_log.matches"
      die "media crash/reset evidence present in device log window"
    fi
    find "$media_log.matches" -delete
    echo "media_processes=present"
    echo "media_crash_log_window=clean"
    echo "media_log_evidence=$media_log"
    echo "culprit_media=quarantined_not_restored"
    echo "format_corpus=pending_separate_live_acceptance"
    echo "result=PASS_READ_ONLY_V0MEDIA1_QCOM_EXTRACTOR_FALLBACK"
  } 2>&1 | tee "$report"
  echo "Read-only verify report: $report"
}

case "${1:-}" in
  --offline-image) offline ;;
  --read-only) read_only ;;
  -h|--help|help|"") usage ;;
  *) usage >&2; exit 2 ;;
esac
