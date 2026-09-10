#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
GENERIC_BUILDER="${ROOT_DIR}/tools/r2-hardrom-build-sidebar-kotlin-rewrite.sh"
GENERIC_VERIFIER="${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite.sh"
APK_VERIFIER="${ROOT_DIR}/tools/r2-verify-musicplayer-darkmode-apk.sh"
EXTENT_TOOL="${ROOT_DIR}/tools/r2-sparse-extent-tool.py"

VARIANT="v0.musicplayer-darkmode.0"
SOURCE_VARIANT="v0.sidebar-top-music.3.4"
SOURCE_SPARSE="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.3.4.sparse.img"
SOURCE_SPARSE_SHA256="8ebde0783efe531a859fca8c7a5c12ae7aa720fb2492b1b7f66e7869e3cfde15"
SOURCE_SYSTEM_B_SHA256="79a4c2ed60596bd89d6fee1b0e59222aa30c27d0e691d81ae431eca720e4ce87"
SOURCE_SYSTEM_B_EXTENT="8306688:6479480"
SOURCE_SYSTEM_B_PARTITION_SIZE="3317493760"
SOURCE_SYSTEM_B_EXT4_SIZE="3265060864"
APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.music-darkmode.0-v2cert.apk"
APK_SHA256="c743c33e379710a3e936c0ade22608148e1a905461aa167b37a186bd9919fb21"
SOURCE_APK_SHA256="736239dbce69a0eff00633e0b4cbf8b8ab2396dc2037e3f2e91dcc424892a42d"
CLASSES_DEX_SHA256="3c933d5a48022c4c4822b8c4706391dbb2906936fb23938c907977b4f970153d"
PACKAGE_DIR="/system/priv-app/MusicPlayer"
APK_PATH="${PACKAGE_DIR}/MusicPlayer.apk"
HELD_STOCK_TAG="v0musicdark0"
HELD_STOCK_PATH="${PACKAGE_DIR}/.MusicPlayer.apk.smartisax-${HELD_STOCK_TAG}-stock-held"
OUT_SYSTEM_B="${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.img"
OUT_SPARSE="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.sparse.img"
SYSTEM_MANIFEST="${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.SHA256SUMS.txt"

die() { echo "error: $*" >&2; exit 1; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }
manifest_value() { awk -F= -v key="$2" '$1 == key {print substr($0, length(key) + 2); exit}' "$1"; }

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-hardrom-build-musicplayer-darkmode-0.sh

Builds the offline v0.musicplayer-darkmode.0 sparse super from the current,
physical/live-proven v0.sidebar-top-music.3.4 baseline. Only system_b changes:
the reviewed MusicPlayer 8.1.0 night-resource APK is promoted at its existing
priv-app path. The stock inode is retained under a hidden, non-.apk filename so
the shared_blocks ext4 source is never destructively overwritten.

The candidate raw system_b exists only during build and independent offline
verification, then is retired. This script never accesses a device.
USAGE
}

case "${1:-}" in
  "") ;;
  -h|--help|help) usage; exit 0 ;;
  *) usage >&2; exit 2 ;;
esac

for executable in "$GENERIC_BUILDER" "$GENERIC_VERIFIER" "$APK_VERIFIER" "$EXTENT_TOOL"; do
  [ -x "$executable" ] || die "missing executable: $executable"
done

retained_image_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name '*.img' -print | wc -l | tr -d '[:space:]')"
if [ "$retained_image_count" -ge 3 ]; then
  find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name '*.img' -print | sort >&2
  die "local retained ROM image-body cap reached (${retained_image_count}/3); explicit user-selected retirement is required"
fi
[ ! -e "$OUT_SYSTEM_B" ] || die "refusing to overwrite existing output: $OUT_SYSTEM_B"
[ ! -e "$OUT_SPARSE" ] || die "refusing to overwrite existing output: $OUT_SPARSE"
[ -f "$SOURCE_SPARSE" ] || die "missing source sparse: $SOURCE_SPARSE"
[ "$(sha256_one "$SOURCE_SPARSE")" = "$SOURCE_SPARSE_SHA256" ] || die "source sparse hash mismatch"
[ -f "$APK" ] || die "missing MusicPlayer APK-only candidate: $APK"
[ "$(sha256_one "$APK")" = "$APK_SHA256" ] || die "MusicPlayer APK-only candidate hash mismatch"

SOURCE_TEMP_DIR="$(mktemp -d "${TMPDIR:-/tmp}/r2-musicplayer-darkmode-0.XXXXXX")"
SOURCE_SYSTEM_B="${SOURCE_TEMP_DIR}/system-otatrust-${SOURCE_VARIANT}.img"
BUILD_TEMP_PARENT="$(mktemp -d "${TMPDIR:-/tmp}/r2-musicplayer-darkmode-0-build.XXXXXX")"
BUILD_WORK_DIR="${BUILD_TEMP_PARENT}/rom"
BUILD_SUCCEEDED=0
cleanup_source() {
  rm -rf "$SOURCE_TEMP_DIR" "$BUILD_TEMP_PARENT"
  if [ "$BUILD_SUCCEEDED" -ne 1 ]; then
    rm -f "$OUT_SYSTEM_B" "$OUT_SPARSE"
  fi
}
trap cleanup_source EXIT

echo "Extracting and pinning current .3.4 system_b..."
"$EXTENT_TOOL" --sparse "$SOURCE_SPARSE" --extent "$SOURCE_SYSTEM_B_EXTENT" --out "$SOURCE_SYSTEM_B"
[ "$(stat -f %z "$SOURCE_SYSTEM_B")" -eq "$SOURCE_SYSTEM_B_PARTITION_SIZE" ] \
  || die "temporary source system_b size mismatch"
[ "$(sha256_one "$SOURCE_SYSTEM_B")" = "$SOURCE_SYSTEM_B_SHA256" ] \
  || die "temporary source system_b hash mismatch"

VARIANT="$VARIANT" \
APK_ARTIFACT_TAG="musicplayer-darkmode.0" \
PURPOSE="Promote reviewed MusicPlayer 8.1.0 night resources onto the physical v0.sidebar-top-music.3.4 baseline" \
BUILD_RESULT_TAG="MUSICPLAYER_DARKMODE_0" \
APK_BUILDER="$APK_VERIFIER" \
APK="$APK" \
APK_SHA256="$APK_SHA256" \
SOURCE_VARIANT="$SOURCE_VARIANT" \
SOURCE_SPARSE="$SOURCE_SPARSE" \
SOURCE_SPARSE_SHA256="$SOURCE_SPARSE_SHA256" \
SOURCE_SYSTEM_B="$SOURCE_SYSTEM_B" \
SOURCE_SYSTEM_B_SHA256="$SOURCE_SYSTEM_B_SHA256" \
SOURCE_SYSTEM_B_EXTENT="$SOURCE_SYSTEM_B_EXTENT" \
SOURCE_APK_SHA256="$SOURCE_APK_SHA256" \
ROM_WORK_DIR="$BUILD_WORK_DIR" \
SOURCE_SYSTEM_B_PARTITION_SIZE="$SOURCE_SYSTEM_B_PARTITION_SIZE" \
SOURCE_SYSTEM_B_EXT4_SIZE="$SOURCE_SYSTEM_B_EXT4_SIZE" \
SYSTEM_B_GROWTH_BYTES="0" \
SYSTEM_B_EXT4_SIZE="$SOURCE_SYSTEM_B_EXT4_SIZE" \
SOURCE_SYSTEM_EXT_B_START="14786560" \
SOURCE_PRODUCT_B_START="15366144" \
SOURCE_VENDOR_B_START="15702016" \
SOURCE_ODM_B_START="17399808" \
E2FSPROGS_FAKE_TIME="1786348800" \
FIXED_TIME_HEX="0x6a798500" \
MIN_FINAL_FREE_BLOCKS="13000" \
TARGET_LABEL="MusicPlayer" \
APK_MANIFEST_PREFIX="musicplayer" \
PACKAGE_DIR="$PACKAGE_DIR" \
APK_PATH="$APK_PATH" \
HELD_STOCK_TAG="$HELD_STOCK_TAG" \
HELD_STOCK_PATH="$HELD_STOCK_PATH" \
  "$GENERIC_BUILDER"

[ -f "$OUT_SYSTEM_B" ] || die "generic builder did not produce candidate raw system_b"
[ -f "$OUT_SPARSE" ] || die "generic builder did not produce candidate sparse super"
candidate_system_hash="$(sha256_one "$OUT_SYSTEM_B")"
candidate_sparse_hash="$(sha256_one "$OUT_SPARSE")"
grep -Fq "system_b_sha256=${candidate_system_hash}" "$SYSTEM_MANIFEST" \
  || die "candidate raw system_b hash is not pinned by the build manifest"
final_free_blocks="$(manifest_value "$SYSTEM_MANIFEST" final_free_blocks)"
[ -n "$final_free_blocks" ] || die "candidate free-block count is absent from the build manifest"

VARIANT="$VARIANT" \
RESULT_TAG="MUSICPLAYER_DARKMODE_0" \
APK_ARTIFACT_TAG="musicplayer-darkmode.0" \
SOURCE_VARIANT="$SOURCE_VARIANT" \
SOURCE_SYSTEM_B="$SOURCE_SYSTEM_B" \
SOURCE_SYSTEM_B_SHA256="$SOURCE_SYSTEM_B_SHA256" \
SOURCE_SPARSE="$SOURCE_SPARSE" \
SOURCE_SPARSE_SHA256="$SOURCE_SPARSE_SHA256" \
SOURCE_APK_SHA256="$SOURCE_APK_SHA256" \
SYSTEM_B_SHA256="$candidate_system_hash" \
SUPER_SPARSE_SHA256="$candidate_sparse_hash" \
LOCAL_APK="$APK" \
LOCAL_APK_SHA256="$APK_SHA256" \
CLASSES_DEX_SHA256="$CLASSES_DEX_SHA256" \
APK_DELTA_MODE="musicplayer-night-resources" \
CANDIDATE_SIGNATURE_LABEL="candidate_musicplayer_darkmode_0" \
SOURCE_SIGNATURE_MODE="valid" \
CANDIDATE_SIGNATURE_MODE="expected-invalid-carried-oem-block" \
VERIFY_REBUILT_COMPONENTS="0" \
SYSTEM_B_PARTITION_SIZE="$SOURCE_SYSTEM_B_PARTITION_SIZE" \
SYSTEM_B_EXT4_SIZE="$SOURCE_SYSTEM_B_EXT4_SIZE" \
SYSTEM_B_FREE_BLOCKS="$final_free_blocks" \
E2FSPROGS_FAKE_TIME="1786348800" \
TARGET_LABEL="MusicPlayer" \
PACKAGE_DIR="$PACKAGE_DIR" \
APK_PATH="$APK_PATH" \
HELD_STOCK_PATH="$HELD_STOCK_PATH" \
HELD_STOCK_SHA256="$SOURCE_APK_SHA256" \
  "$GENERIC_VERIFIER" --offline-image

rm -f "$OUT_SYSTEM_B"

retained_image_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name '*.img' -print | wc -l | tr -d '[:space:]')"
[ "$retained_image_count" -eq 2 ] \
  || die "retained image-body count after raw retirement is ${retained_image_count}, expected 2"
printf '%s\n' \
  "retired_raw_system_b=${OUT_SYSTEM_B}" \
  "retired_raw_system_b_sha256=${candidate_system_hash}" \
  "verified_sparse_sha256=${candidate_sparse_hash}" \
  "retained_image_body_count=${retained_image_count}" \
  "result=PASS_RETIRE_TRANSIENT_RAW_MUSICPLAYER_DARKMODE_0" \
  > "${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.retention.txt"

BUILD_SUCCEEDED=1
echo "result=PASS_BUILD_MUSICPLAYER_DARKMODE_0_WITH_TRANSIENT_RAW_RETIRED"
