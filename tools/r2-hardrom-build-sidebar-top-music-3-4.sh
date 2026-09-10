#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
GENERIC_BUILDER="${ROOT_DIR}/tools/r2-hardrom-build-sidebar-kotlin-rewrite.sh"
GENERIC_VERIFIER="${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite.sh"
EXTENT_TOOL="${ROOT_DIR}/tools/r2-sparse-extent-tool.py"

VARIANT="v0.sidebar-top-music.3.4"
SOURCE_VARIANT="v0.sidebar-top-music.3.3"
SOURCE_SPARSE="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.3.3.sparse.img"
SOURCE_SPARSE_SHA256="a2b61d651ea6ddc10ae406f2c158f870b8f5973fe3c136c7dee30e0900ab7a7f"
SOURCE_SYSTEM_B_SHA256="476e6bf5bb36c0962a1cbdf972e4938c59ea156c5ae0cd0611af5767a51975ce"
SOURCE_SYSTEM_B_EXTENT="8306688:6479480"
SOURCE_SYSTEM_B_PARTITION_SIZE="3317493760"
SOURCE_SYSTEM_B_EXT4_SIZE="3265060864"
SYSTEM_B_GROWTH_BYTES="0"
CANDIDATE_SYSTEM_B_PARTITION_SIZE="$SOURCE_SYSTEM_B_PARTITION_SIZE"
CANDIDATE_SYSTEM_B_EXT4_SIZE="$SOURCE_SYSTEM_B_EXT4_SIZE"
APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.3.4-v2cert.apk"
APK_SHA256="54c27d35de7624f6ef8ff202658b4039e2770f99fcb31c8f40b0da904d47fa0b"
CLASSES2_DEX_SHA256="228b83730a6c7c6e422ac55c43eec7cb85018865d37638c78837b55fa0839a5a"
OUT_SYSTEM_B="${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.img"
OUT_SPARSE="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.sparse.img"
SYSTEM_MANIFEST="${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.SHA256SUMS.txt"

die() { echo "error: $*" >&2; exit 1; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }
manifest_value() { awk -F= -v key="$2" '$1 == key {print substr($0, length(key) + 2); exit}' "$1"; }

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-hardrom-build-sidebar-top-music-3-4.sh

Builds the offline v0.sidebar-top-music.3.4 system_b and sparse super from the
physical/live-proven .3.3 sparse baseline. The candidate preserves the .3.3
real-lyrics, Binder-seek, lyric-motion, visual-layout, and OEM Kotlin ABI
boundaries while removing the visible progress thumb and installing the
thicker backdrop-adaptive progress rail.

The script refuses to begin when the local three-image cap is full. Temporary
source and candidate raw system images are removed after the generic builder
and separate offline verifier accept the sparse candidate. This script never
accesses a device.
USAGE
}

case "${1:-}" in
  "") ;;
  -h|--help|help) usage; exit 0 ;;
  *) usage >&2; exit 2 ;;
esac

[ -x "$GENERIC_BUILDER" ] || die "missing executable: $GENERIC_BUILDER"
[ -x "$GENERIC_VERIFIER" ] || die "missing executable: $GENERIC_VERIFIER"
[ -x "$EXTENT_TOOL" ] || die "missing executable: $EXTENT_TOOL"

retained_image_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name '*.img' -print | wc -l | tr -d '[:space:]')"
if [ "$retained_image_count" -ge 3 ]; then
  find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name '*.img' -print | sort >&2
  die "local retained ROM image-body cap reached (${retained_image_count}/3); explicit user-selected archive or deletion is required before building ${VARIANT}"
fi
[ ! -e "$OUT_SYSTEM_B" ] || die "refusing to overwrite existing output: $OUT_SYSTEM_B"
[ ! -e "$OUT_SPARSE" ] || die "refusing to overwrite existing output: $OUT_SPARSE"
[ -f "$SOURCE_SPARSE" ] || die "missing source sparse: $SOURCE_SPARSE"
[ "$(sha256_one "$SOURCE_SPARSE")" = "$SOURCE_SPARSE_SHA256" ] \
  || die "source sparse hash mismatch"
[ -f "$APK" ] || die "missing APK-only candidate: $APK"
[ "$(sha256_one "$APK")" = "$APK_SHA256" ] || die "APK-only candidate hash mismatch"

SOURCE_TEMP_DIR="$(mktemp -d "${TMPDIR:-/tmp}/r2-sidebar-top-music-3-4.XXXXXX")"
SOURCE_SYSTEM_B="${SOURCE_TEMP_DIR}/system-otatrust-${SOURCE_VARIANT}.img"
BUILD_TEMP_PARENT="$(mktemp -d "${TMPDIR:-/tmp}/r2-sidebar-top-music-3-4-build.XXXXXX")"
BUILD_WORK_DIR="${BUILD_TEMP_PARENT}/rom"
BUILD_SUCCEEDED=0
cleanup_source() {
  rm -rf "$SOURCE_TEMP_DIR" "$BUILD_TEMP_PARENT"
  if [ "$BUILD_SUCCEEDED" -ne 1 ]; then
    rm -f "$OUT_SYSTEM_B" "$OUT_SPARSE"
  fi
}
trap cleanup_source EXIT

"$EXTENT_TOOL" \
  --sparse "$SOURCE_SPARSE" \
  --extent "$SOURCE_SYSTEM_B_EXTENT" \
  --out "$SOURCE_SYSTEM_B"
[ "$(stat -f %z "$SOURCE_SYSTEM_B")" -eq "$SOURCE_SYSTEM_B_PARTITION_SIZE" ] \
  || die "temporary source system_b size mismatch"
[ "$(sha256_one "$SOURCE_SYSTEM_B")" = "$SOURCE_SYSTEM_B_SHA256" ] \
  || die "temporary source system_b hash mismatch"

VARIANT="$VARIANT" \
APK_ARTIFACT_TAG="sidebar-top-music.3.4" \
PURPOSE="Top music .3.4: thumb-free thicker backdrop-adaptive progress rail on the physical .3.3 lyric-motion baseline" \
BUILD_RESULT_TAG="SIDEBAR_TOP_MUSIC_3_4" \
APK_BUILDER="${ROOT_DIR}/tools/r2-build-sidebar-top-music-3-4-apk.sh" \
APK="$APK" \
APK_SHA256="$APK_SHA256" \
SOURCE_VARIANT="$SOURCE_VARIANT" \
SOURCE_SPARSE="$SOURCE_SPARSE" \
SOURCE_SPARSE_SHA256="$SOURCE_SPARSE_SHA256" \
SOURCE_SYSTEM_B="$SOURCE_SYSTEM_B" \
SOURCE_SYSTEM_B_SHA256="$SOURCE_SYSTEM_B_SHA256" \
SOURCE_SYSTEM_B_EXTENT="$SOURCE_SYSTEM_B_EXTENT" \
SOURCE_APK_SHA256="0dfb91af85cf4c92f5db6e5028598eb1f1b5a02933f148ccb10e00645743cf67" \
ROM_WORK_DIR="$BUILD_WORK_DIR" \
SOURCE_SYSTEM_B_PARTITION_SIZE="$SOURCE_SYSTEM_B_PARTITION_SIZE" \
SOURCE_SYSTEM_B_EXT4_SIZE="$SOURCE_SYSTEM_B_EXT4_SIZE" \
SYSTEM_B_GROWTH_BYTES="$SYSTEM_B_GROWTH_BYTES" \
SYSTEM_B_EXT4_SIZE="$CANDIDATE_SYSTEM_B_EXT4_SIZE" \
SOURCE_SYSTEM_EXT_B_START="14786560" \
SOURCE_PRODUCT_B_START="15366144" \
SOURCE_VENDOR_B_START="15702016" \
SOURCE_ODM_B_START="17399808" \
E2FSPROGS_FAKE_TIME="1786348800" \
FIXED_TIME_HEX="0x6a798500" \
MIN_FINAL_FREE_BLOCKS="18000" \
  "$GENERIC_BUILDER"

[ -f "$OUT_SYSTEM_B" ] || die "generic builder did not produce candidate raw system_b"
[ -f "$OUT_SPARSE" ] || die "generic builder did not produce candidate sparse super"
candidate_system_hash="$(sha256_one "$OUT_SYSTEM_B")"
candidate_sparse_hash="$(sha256_one "$OUT_SPARSE")"
grep -Fq "system_b_sha256=${candidate_system_hash}" \
  "$SYSTEM_MANIFEST" \
  || die "candidate raw system_b hash is not pinned by the build manifest"
final_free_blocks="$(manifest_value "$SYSTEM_MANIFEST" final_free_blocks)"
[ -n "$final_free_blocks" ] || die "candidate free-block count is absent from the build manifest"

VARIANT="$VARIANT" \
RESULT_TAG="SIDEBAR_TOP_MUSIC_3_4" \
APK_ARTIFACT_TAG="sidebar-top-music.3.4" \
SOURCE_VARIANT="$SOURCE_VARIANT" \
SOURCE_SYSTEM_B="$SOURCE_SYSTEM_B" \
SOURCE_SYSTEM_B_SHA256="$SOURCE_SYSTEM_B_SHA256" \
SOURCE_SPARSE="$SOURCE_SPARSE" \
SOURCE_SPARSE_SHA256="$SOURCE_SPARSE_SHA256" \
SOURCE_APK_SHA256="0dfb91af85cf4c92f5db6e5028598eb1f1b5a02933f148ccb10e00645743cf67" \
SYSTEM_B_SHA256="$candidate_system_hash" \
SUPER_SPARSE_SHA256="$candidate_sparse_hash" \
LOCAL_APK="$APK" \
LOCAL_APK_SHA256="$APK_SHA256" \
CLASSES_DEX_SHA256="14dead9ecd996f773bb0e4b4aa9601295221fd01d32616468d6deaa622aa20bb" \
CLASSES2_DEX_SHA256="$CLASSES2_DEX_SHA256" \
APK_DELTA_MODE="top-music-update" \
CANDIDATE_SIGNATURE_LABEL="candidate_top_music_3_4_sidebar" \
VERIFY_REBUILT_COMPONENTS="0" \
SYSTEM_B_PARTITION_SIZE="$CANDIDATE_SYSTEM_B_PARTITION_SIZE" \
SYSTEM_B_EXT4_SIZE="$CANDIDATE_SYSTEM_B_EXT4_SIZE" \
SYSTEM_B_FREE_BLOCKS="$final_free_blocks" \
E2FSPROGS_FAKE_TIME="1786348800" \
  "$GENERIC_VERIFIER" --offline-image

rm -f "$OUT_SYSTEM_B"

retained_image_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name '*.img' -print | wc -l | tr -d '[:space:]')"
[ "$retained_image_count" -eq 3 ] \
  || die "retained image-body count after raw retirement is ${retained_image_count}, expected 3"
printf '%s\n' \
  "retired_raw_system_b=${OUT_SYSTEM_B}" \
  "retired_raw_system_b_sha256=${candidate_system_hash}" \
  "verified_sparse_sha256=${candidate_sparse_hash}" \
  "retained_image_body_count=${retained_image_count}" \
  "result=PASS_RETIRE_TRANSIENT_RAW_SIDEBAR_TOP_MUSIC_3_4" \
  > "${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.retention.txt"

BUILD_SUCCEEDED=1
echo "result=PASS_BUILD_SIDEBAR_TOP_MUSIC_3_4_WITH_TRANSIENT_RAW_RETIRED"
