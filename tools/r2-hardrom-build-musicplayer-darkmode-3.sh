#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
GENERIC_BUILDER="${ROOT_DIR}/tools/r2-hardrom-build-sidebar-kotlin-rewrite.sh"
GENERIC_VERIFIER="${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite.sh"
APK_VERIFIER="${ROOT_DIR}/tools/r2-verify-musicplayer-darkmode-3-apk.sh"
EXTENT_TOOL="${ROOT_DIR}/tools/r2-sparse-extent-tool.py"

VARIANT="v0.musicplayer-darkmode.3"
SOURCE_VARIANT="v0.musicplayer-darkmode.2"
SOURCE_SPARSE="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.musicplayer-darkmode.2.sparse.img"
SOURCE_SPARSE_SHA256="1eadf884cd52a0773df9eabafd3f118ddb2c975d899a0731211ec31f13d5f1ea"
SOURCE_SYSTEM_B_SHA256="95278d2a128b1bb8fe7db4a2058666ac84875e47b31ab608a7e6c5757ec6168d"
SOURCE_SYSTEM_B_EXTENT="8306688:6479480"
SOURCE_SYSTEM_B_PARTITION_SIZE="3317493760"
SOURCE_SYSTEM_B_EXT4_SIZE="3265060864"
APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.music-darkmode.3-v2cert.apk"
APK_SHA256="6e83c3ad5cbf17e0a42699e0adae9eac886f4013d7934ed397a49d25b49e5299"
REBUILT_RESOURCE_APK="${ROOT_DIR}/hard-rom/work/musicplayer-darkmode-3-apk-only/rebuilt.apk"
SOURCE_APK_SHA256="aab408c3cf5b5b6e6b78a8b5cbfa86be95518c692fbc1fe7dea616eae18c2e05"
CLASSES_DEX_SHA256="3c933d5a48022c4c4822b8c4706391dbb2906936fb23938c907977b4f970153d"
CLASSES2_DEX_SHA256="fc279db929c2f3848e642684b20cb0463bbb03e0cf2b03073b1b1ab75210321c"
PACKAGE_DIR="/system/priv-app/MusicPlayer"
APK_PATH="${PACKAGE_DIR}/MusicPlayer.apk"
RETIRE_EXISTING_HELD_PATH="${PACKAGE_DIR}/.MusicPlayer.apk.smartisax-v0musicdark2-stock-held"
RETIRE_EXISTING_HELD_SHA256="70fe7e478974ab94520b0eb5f4ad9438d0d56d51864219fc0112fa7bd1c4f4ee"
OUT_SYSTEM_B="${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.img"
OUT_SPARSE="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.sparse.img"
SYSTEM_MANIFEST="${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.SHA256SUMS.txt"

die() { echo "error: $*" >&2; exit 1; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }
manifest_value() { awk -F= -v key="$2" '$1 == key {print substr($0, length(key) + 2); exit}' "$1"; }

case "${1:-}" in
  "") ;;
  -h|--help|help)
    echo "Build offline ${VARIANT} from current physical .2; no device access."
    exit 0
    ;;
  *) die "unknown argument: $1" ;;
esac

for executable in "$GENERIC_BUILDER" "$GENERIC_VERIFIER" "$APK_VERIFIER" "$EXTENT_TOOL"; do
  [ -x "$executable" ] || die "missing executable: $executable"
done

retained_image_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name '*.img' -print | wc -l | tr -d '[:space:]')"
if [ "$retained_image_count" -ge 3 ]; then
  find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name '*.img' -print | sort >&2
  die "local retained ROM image-body cap reached (${retained_image_count}/3); guarded oldest-body retirement must run first"
fi
[ "$retained_image_count" -eq 2 ] \
  || die "expected rollback .1 plus current physical .2 before .3 build, found ${retained_image_count} bodies"
[ ! -e "$OUT_SYSTEM_B" ] || die "refusing to overwrite existing output: $OUT_SYSTEM_B"
[ ! -e "$OUT_SPARSE" ] || die "refusing to overwrite existing output: $OUT_SPARSE"
[ -f "$SOURCE_SPARSE" ] || die "missing source sparse: $SOURCE_SPARSE"
[ "$(sha256_one "$SOURCE_SPARSE")" = "$SOURCE_SPARSE_SHA256" ] || die "source sparse hash mismatch"
[ -f "$APK" ] || die "missing MusicPlayer .3 APK-only candidate: $APK"
[ "$(sha256_one "$APK")" = "$APK_SHA256" ] || die "MusicPlayer .3 APK hash mismatch"
[ -f "$REBUILT_RESOURCE_APK" ] || die "missing rebuilt resource reference APK"

SOURCE_TEMP_DIR="$(mktemp -d "${TMPDIR:-/tmp}/r2-musicplayer-darkmode-3.XXXXXX")"
SOURCE_SYSTEM_B="${SOURCE_TEMP_DIR}/system-otatrust-${SOURCE_VARIANT}.img"
BUILD_TEMP_PARENT="$(mktemp -d "${TMPDIR:-/tmp}/r2-musicplayer-darkmode-3-build.XXXXXX")"
BUILD_WORK_DIR="${BUILD_TEMP_PARENT}/rom"
BUILD_SUCCEEDED=0
cleanup_source() {
  rm -rf "$SOURCE_TEMP_DIR" "$BUILD_TEMP_PARENT"
  if [ "$BUILD_SUCCEEDED" -ne 1 ]; then
    rm -f "$OUT_SYSTEM_B" "$OUT_SPARSE"
  fi
}
trap cleanup_source EXIT

echo "Extracting and pinning current physical .2 system_b..."
"$EXTENT_TOOL" --sparse "$SOURCE_SPARSE" --extent "$SOURCE_SYSTEM_B_EXTENT" --out "$SOURCE_SYSTEM_B"
[ "$(stat -f %z "$SOURCE_SYSTEM_B")" -eq "$SOURCE_SYSTEM_B_PARTITION_SIZE" ] \
  || die "temporary source system_b size mismatch"
[ "$(sha256_one "$SOURCE_SYSTEM_B")" = "$SOURCE_SYSTEM_B_SHA256" ] \
  || die "temporary source system_b hash mismatch"

VARIANT="$VARIANT" \
APK_ARTIFACT_TAG="musicplayer-darkmode.3" \
PURPOSE="Promote MusicPlayer .3 queue shared color and narrow night-only OEM TitleBar/List/Switch/Tips runtime adaptation on current physical .2" \
BUILD_RESULT_TAG="MUSICPLAYER_DARKMODE_3" \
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
MIN_FINAL_FREE_BLOCKS="8000" \
TARGET_LABEL="MusicPlayer" \
APK_MANIFEST_PREFIX="musicplayer" \
PACKAGE_DIR="$PACKAGE_DIR" \
APK_PATH="$APK_PATH" \
HELD_STOCK_TAG="" \
RETIRE_EXISTING_HELD_PATH="$RETIRE_EXISTING_HELD_PATH" \
RETIRE_EXISTING_HELD_SHA256="$RETIRE_EXISTING_HELD_SHA256" \
  "$GENERIC_BUILDER"

[ -f "$OUT_SYSTEM_B" ] || die "generic builder did not produce candidate raw system_b"
[ -f "$OUT_SPARSE" ] || die "generic builder did not produce candidate sparse super"
candidate_system_hash="$(sha256_one "$OUT_SYSTEM_B")"
candidate_sparse_hash="$(sha256_one "$OUT_SPARSE")"
grep -Fq "system_b_sha256=${candidate_system_hash}" "$SYSTEM_MANIFEST" \
  || die "candidate system_b hash is not pinned by the build manifest"
final_free_blocks="$(manifest_value "$SYSTEM_MANIFEST" final_free_blocks)"
[ -n "$final_free_blocks" ] || die "candidate free-block count is absent from the build manifest"

VARIANT="$VARIANT" \
RESULT_TAG="MUSICPLAYER_DARKMODE_3" \
APK_ARTIFACT_TAG="musicplayer-darkmode.3" \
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
CLASSES2_DEX_SHA256="$CLASSES2_DEX_SHA256" \
APK_DELTA_MODE="musicplayer-full-resource-tree-runtime" \
REBUILT_RESOURCE_APK="$REBUILT_RESOURCE_APK" \
CANDIDATE_SIGNATURE_LABEL="candidate_musicplayer_darkmode_3" \
SOURCE_SIGNATURE_MODE="expected-invalid-carried-oem-block" \
CANDIDATE_SIGNATURE_MODE="expected-invalid-carried-oem-block" \
VERIFY_REBUILT_COMPONENTS="0" \
SYSTEM_B_PARTITION_SIZE="$SOURCE_SYSTEM_B_PARTITION_SIZE" \
SYSTEM_B_EXT4_SIZE="$SOURCE_SYSTEM_B_EXT4_SIZE" \
SYSTEM_B_FREE_BLOCKS="$final_free_blocks" \
E2FSPROGS_FAKE_TIME="1786348800" \
TARGET_LABEL="MusicPlayer" \
PACKAGE_DIR="$PACKAGE_DIR" \
APK_PATH="$APK_PATH" \
HELD_STOCK_PATH="" \
HELD_STOCK_SHA256="" \
RETIRED_HELD_STOCK_PATH="$RETIRE_EXISTING_HELD_PATH" \
RETIRED_HELD_STOCK_SHA256="$RETIRE_EXISTING_HELD_SHA256" \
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
  "result=PASS_RETIRE_TRANSIENT_RAW_MUSICPLAYER_DARKMODE_3" \
  > "${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.retention.txt"

BUILD_SUCCEEDED=1
echo "result=PASS_BUILD_MUSICPLAYER_DARKMODE_3_WITH_TRANSIENT_RAW_RETIRED"
