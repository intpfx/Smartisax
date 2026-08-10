#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
GENERIC_BUILDER="${ROOT_DIR}/tools/r2-hardrom-build-sidebar-kotlin-rewrite.sh"
GENERIC_VERIFIER="${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite.sh"
EXTENT_TOOL="${ROOT_DIR}/tools/r2-sparse-extent-tool.py"

VARIANT="v0.sidebar-top-music.3"
SOURCE_VARIANT="v0.sidebar-top-music.2"
SOURCE_SPARSE="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.2.sparse.img"
SOURCE_SPARSE_SHA256="112a9be45bf025aeeea5cbaaa4504b43c6e74a90318a4e83bed72185ecf82219"
SOURCE_SYSTEM_B_SHA256="e0f3b387f4c6680c3e0ffcaa0303138c9b421a6b92ac82af99e03ce2eeeee85c"
SOURCE_SYSTEM_B_EXTENT="8306688:6348408"
SOURCE_SYSTEM_B_PARTITION_SIZE="3250384896"
SOURCE_SYSTEM_B_EXT4_SIZE="3199012864"
SYSTEM_B_GROWTH_BYTES="67108864"
CANDIDATE_SYSTEM_B_PARTITION_SIZE=$((SOURCE_SYSTEM_B_PARTITION_SIZE + SYSTEM_B_GROWTH_BYTES))
# avbtool's exact max image size for the 64 MiB larger partition. The larger
# hashtree/FEC footer consumes 1,060,864 bytes of the nominal growth.
CANDIDATE_SYSTEM_B_EXT4_SIZE="3265060864"
APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.3-v2cert.apk"
OUT_SYSTEM_B="${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.img"
OUT_SPARSE="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.sparse.img"
SYSTEM_MANIFEST="${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.SHA256SUMS.txt"

die() { echo "error: $*" >&2; exit 1; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }
manifest_value() { awk -F= -v key="$2" '$1 == key {print substr($0, length(key) + 2); exit}' "$1"; }

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-hardrom-build-sidebar-top-music-3.sh

Builds the offline v0.sidebar-top-music.3 system_b and sparse super from the
live-proven .2 sparse baseline. It replaces only Sidebar.apk and preserves the
already-live .2 services.jar dictionary bridge:

  - lyrics-first immersive presentation
  - tap-to-show 4.2-second control mode with blurred lyrics
  - large centered tactile transport glyphs without circular button plates
  - always-visible draggable progress track flush with the player bottom edge
  - radial pure-black punch-hole guard with a soft vinyl-like transition

The candidate grows system_b by 64 MiB so the larger UI carrier retains the
project's minimum free-block safety margin instead of weakening that gate.

The script refuses to extract the temporary source system_b while the local
three-image cap is full. The temporary source is removed on exit, and the
candidate raw system image is retired only after the generic builder and the
separate offline image verifier have both accepted the sparse candidate. This
script never accesses a device.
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

SOURCE_TEMP_DIR="$(mktemp -d "${TMPDIR:-/tmp}/r2-sidebar-top-music-3.XXXXXX")"
SOURCE_SYSTEM_B="${SOURCE_TEMP_DIR}/system-otatrust-${SOURCE_VARIANT}.img"
BUILD_TEMP_PARENT="$(mktemp -d "${TMPDIR:-/tmp}/r2-sidebar-top-music-3-build.XXXXXX")"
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
APK_ARTIFACT_TAG="sidebar-top-music.3" \
PURPOSE="Top music .3: lyrics-first immersive presentation, tactile temporary controls, and a flush draggable progress track" \
BUILD_RESULT_TAG="SIDEBAR_TOP_MUSIC_3" \
APK_BUILDER="${ROOT_DIR}/tools/r2-build-sidebar-top-music-3-apk.sh" \
APK="$APK" \
APK_SHA256="b90860e7df71d64d06b6c68b07145048c9c62b422339e5a0acb488bb9261b9ec" \
SOURCE_VARIANT="$SOURCE_VARIANT" \
SOURCE_SPARSE="$SOURCE_SPARSE" \
SOURCE_SPARSE_SHA256="$SOURCE_SPARSE_SHA256" \
SOURCE_SYSTEM_B="$SOURCE_SYSTEM_B" \
SOURCE_SYSTEM_B_SHA256="$SOURCE_SYSTEM_B_SHA256" \
SOURCE_SYSTEM_B_EXTENT="$SOURCE_SYSTEM_B_EXTENT" \
SOURCE_APK_SHA256="e042fa64184a67531f9ce6322329bcf0321d6d90b3a69c563ef44b4d420cda21" \
ROM_WORK_DIR="$BUILD_WORK_DIR" \
SOURCE_SYSTEM_B_PARTITION_SIZE="$SOURCE_SYSTEM_B_PARTITION_SIZE" \
SOURCE_SYSTEM_B_EXT4_SIZE="$SOURCE_SYSTEM_B_EXT4_SIZE" \
SYSTEM_B_GROWTH_BYTES="$SYSTEM_B_GROWTH_BYTES" \
SYSTEM_B_EXT4_SIZE="$CANDIDATE_SYSTEM_B_EXT4_SIZE" \
SOURCE_SYSTEM_EXT_B_START="14655488" \
SOURCE_PRODUCT_B_START="15235072" \
SOURCE_VENDOR_B_START="15570944" \
SOURCE_ODM_B_START="17268736" \
E2FSPROGS_FAKE_TIME="1786262400" \
FIXED_TIME_HEX="0x6a783380" \
MIN_FINAL_FREE_BLOCKS="9000" \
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
RESULT_TAG="SIDEBAR_TOP_MUSIC_3" \
APK_ARTIFACT_TAG="sidebar-top-music.3" \
SOURCE_VARIANT="$SOURCE_VARIANT" \
SOURCE_SYSTEM_B="$SOURCE_SYSTEM_B" \
SOURCE_SYSTEM_B_SHA256="$SOURCE_SYSTEM_B_SHA256" \
SOURCE_SPARSE="$SOURCE_SPARSE" \
SOURCE_SPARSE_SHA256="$SOURCE_SPARSE_SHA256" \
SOURCE_APK_SHA256="e042fa64184a67531f9ce6322329bcf0321d6d90b3a69c563ef44b4d420cda21" \
SYSTEM_B_SHA256="$candidate_system_hash" \
SUPER_SPARSE_SHA256="$candidate_sparse_hash" \
LOCAL_APK="$APK" \
LOCAL_APK_SHA256="b90860e7df71d64d06b6c68b07145048c9c62b422339e5a0acb488bb9261b9ec" \
CLASSES_DEX_SHA256="14dead9ecd996f773bb0e4b4aa9601295221fd01d32616468d6deaa622aa20bb" \
CLASSES2_DEX_SHA256="45a1e3f74fe7681f87654676c1ab46f526b87a121c0d012ab40d59a7ea7a2969" \
APK_DELTA_MODE="top-music-update" \
CANDIDATE_SIGNATURE_LABEL="candidate_top_music_3_sidebar" \
VERIFY_REBUILT_COMPONENTS="0" \
SYSTEM_B_PARTITION_SIZE="$CANDIDATE_SYSTEM_B_PARTITION_SIZE" \
SYSTEM_B_EXT4_SIZE="$CANDIDATE_SYSTEM_B_EXT4_SIZE" \
SYSTEM_B_FREE_BLOCKS="$final_free_blocks" \
E2FSPROGS_FAKE_TIME="1786262400" \
  "$GENERIC_VERIFIER" --offline-image

rm -f "$OUT_SYSTEM_B"

retained_image_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name '*.img' -print | wc -l | tr -d '[:space:]')"
[ "$retained_image_count" -le 3 ] \
  || die "retained image-body count exceeds cap after raw retirement: $retained_image_count"
printf '%s\n' \
  "retired_raw_system_b=${OUT_SYSTEM_B}" \
  "retired_raw_system_b_sha256=${candidate_system_hash}" \
  "verified_sparse_sha256=${candidate_sparse_hash}" \
  "retained_image_body_count=${retained_image_count}" \
  "result=PASS_RETIRE_TRANSIENT_RAW_SIDEBAR_TOP_MUSIC_3" \
  > "${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.retention.txt"

BUILD_SUCCEEDED=1
echo "result=PASS_BUILD_SIDEBAR_TOP_MUSIC_3_WITH_TRANSIENT_RAW_RETIRED"
