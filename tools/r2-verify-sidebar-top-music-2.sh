#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
GENERIC_VERIFIER="${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite.sh"
COMPONENT_VERIFIER="${ROOT_DIR}/tools/r2-verify-sidebar-top-music-2-components.sh"
DEBUGFS="${DEBUGFS:-/opt/homebrew/opt/e2fsprogs/sbin/debugfs}"

VARIANT="v0.sidebar-top-music.2"
SOURCE_SYSTEM="${ROOT_DIR}/hard-rom/build/system-otatrust-v0.sidebar-top-music.1.img"
SYSTEM_IMAGE="${ROOT_DIR}/hard-rom/build/system-otatrust-v0.sidebar-top-music.2.img"
SPARSE_IMAGE="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.2.sparse.img"
MANIFEST="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.2.SHA256SUMS.txt"
SYSTEM_MANIFEST="${ROOT_DIR}/hard-rom/build/system-otatrust-v0.sidebar-top-music.2.SHA256SUMS.txt"
SERVICES="${ROOT_DIR}/hard-rom/build/framework/services-sidebar-top-music.2-foo-bridge.jar"
SERVICES_SHA256="cb534702bc58ff6f541af51efa63fe0aea05ddd386a1621880be5c7db5f3a0d8"
SOURCE_SERVICES_SHA256="3c2775dca94a7893901d89e095d2ac1932687e5b92795dc8b4dcb5d72b67f909"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
REPORT="${INSPECT_DIR}/verify-${VARIANT}-complete-$(date '+%Y%m%d-%H%M%S').txt"
TEMP_DIR="$(mktemp -d "${TMPDIR:-/tmp}/smartisax-top-music-2-image.XXXXXX")"

die() { echo "error: $*" >&2; exit 1; }
need_file() { [ -f "$1" ] || die "missing file: $1"; }
need_executable() { [ -x "$1" ] || die "missing executable: $1"; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }
manifest_value() { awk -F= -v key="$2" '$1 == key {print substr($0, length(key) + 2); exit}' "$1"; }
cleanup() {
  case "$TEMP_DIR" in
    "${TMPDIR:-/tmp}"/smartisax-top-music-2-image.*) rm -r -- "$TEMP_DIR" ;;
    *) echo "warning: refusing unexpected temp cleanup target: $TEMP_DIR" >&2 ;;
  esac
}
trap cleanup EXIT

case "${1:-}" in
  --offline-image) ;;
  -h|--help|help|"")
    cat <<'USAGE'
Usage:
  tools/r2-verify-sidebar-top-music-2.sh --offline-image

Independently verifies the frozen .2 APK/services components, system_b ext4,
AVB/FEC, sparse metadata, embedded artifacts, and all nine logical extents.
It never accesses a device.
USAGE
    exit 0
    ;;
  *) die "unknown argument: $1" ;;
esac

for tool in "$GENERIC_VERIFIER" "$COMPONENT_VERIFIER" "$DEBUGFS"; do
  need_executable "$tool"
done
for file in "$SOURCE_SYSTEM" "$SYSTEM_IMAGE" "$SPARSE_IMAGE" "$MANIFEST" "$SYSTEM_MANIFEST" "$SERVICES"; do
  need_file "$file"
done
mkdir -p "$INSPECT_DIR"

{
  echo "# ${VARIANT} independent complete offline verification"
  echo "boundary=offline only; no USB, adb, fastboot, flash, reboot, misc erase, or /data mutation"
  echo

  echo "## independently verify Kotlin/APK/services components"
  "$COMPONENT_VERIFIER"
  echo

  echo "## independently verify system_b, AVB/FEC, sparse, and nine extents"
  VARIANT="$VARIANT" \
  RESULT_TAG="SIDEBAR_TOP_MUSIC_2" \
  APK_ARTIFACT_TAG="sidebar-top-music.2" \
  SOURCE_VARIANT="v0.sidebar-top-music.1" \
  SOURCE_SYSTEM_B="$SOURCE_SYSTEM" \
  SOURCE_SYSTEM_B_SHA256="8163254176a50ef309ed63a869908c67e25ba7d31c14805480cbc4d7ddf57e14" \
  SOURCE_SPARSE="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.1.sparse.img" \
  SOURCE_SPARSE_SHA256="7236b37a0e5e89080b7b9344bf73a3c835c5fdd45ed7c4c70e033a478403d365" \
  SOURCE_APK_SHA256="e5b3a52cd4b597467abf0ecfff2ab235c5c3da0cb062bb8fbac5fd2107094d76" \
  SYSTEM_B_SHA256="e0f3b387f4c6680c3e0ffcaa0303138c9b421a6b92ac82af99e03ce2eeeee85c" \
  SUPER_SPARSE_SHA256="112a9be45bf025aeeea5cbaaa4504b43c6e74a90318a4e83bed72185ecf82219" \
  LOCAL_APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.2-v2cert.apk" \
  LOCAL_APK_SHA256="e042fa64184a67531f9ce6322329bcf0321d6d90b3a69c563ef44b4d420cda21" \
  CLASSES_DEX_SHA256="14dead9ecd996f773bb0e4b4aa9601295221fd01d32616468d6deaa622aa20bb" \
  CLASSES2_DEX_SHA256="c4769084bdc1755f9e7073be8011c675f46b385d2f5df5ecf5d1683f13fb0e17" \
  APK_DELTA_MODE="top-music-update" \
  CANDIDATE_SIGNATURE_LABEL="candidate_top_music_2_sidebar" \
  VERIFY_REBUILT_COMPONENTS="0" \
  SYSTEM_B_PARTITION_SIZE="3250384896" \
  SYSTEM_B_EXT4_SIZE="3199012864" \
  SYSTEM_B_FREE_BLOCKS="9518" \
  E2FSPROGS_FAKE_TIME="1786176000" \
    "$GENERIC_VERIFIER" --offline-image
  echo

  echo "## independently verify embedded services.jar and manifest contract"
  "$DEBUGFS" -R "dump -p /system/framework/services.jar ${TEMP_DIR}/services-source.jar" "$SOURCE_SYSTEM" >/dev/null 2>&1
  "$DEBUGFS" -R "dump -p /system/framework/services.jar ${TEMP_DIR}/services-embedded.jar" "$SYSTEM_IMAGE" >/dev/null 2>&1
  [ "$(sha256_one "${TEMP_DIR}/services-source.jar")" = "$SOURCE_SERVICES_SHA256" ] \
    || die "source .1 services.jar hash mismatch"
  [ "$(sha256_one "${TEMP_DIR}/services-embedded.jar")" = "$SERVICES_SHA256" ] \
    || die "embedded .2 services.jar hash mismatch"
  cmp -s "${TEMP_DIR}/services-embedded.jar" "$SERVICES" \
    || die "embedded services.jar differs from reviewed local candidate"
  unzip -t "${TEMP_DIR}/services-embedded.jar" >/dev/null

  [ "$(manifest_value "$MANIFEST" services_jar_candidate_sha256)" = "$SERVICES_SHA256" ] \
    || die "sparse manifest services.jar hash mismatch"
  [ "$(manifest_value "$MANIFEST" services_jar_changed_entries)" = "classes2.dex" ] \
    || die "sparse manifest services.jar delta mismatch"
  [ "$(manifest_value "$SYSTEM_MANIFEST" source_services_jar_sha256)" = "$SOURCE_SERVICES_SHA256" ] \
    || die "system manifest source services.jar hash mismatch"
  [ "$(manifest_value "$SYSTEM_MANIFEST" services_jar_candidate_sha256)" = "$SERVICES_SHA256" ] \
    || die "system manifest candidate services.jar hash mismatch"
  [ "$(manifest_value "$SYSTEM_MANIFEST" services_jar_delete_boundary)" = "unique_block_owner_audited" ] \
    || die "system manifest services.jar deletion audit boundary mismatch"
  echo "embedded_services_jar=reviewed_candidate_exact"
  echo "services_jar_manifest_contract=ok"
  echo "framework_jar_change=none"
  echo
  echo "system_b_sha256=e0f3b387f4c6680c3e0ffcaa0303138c9b421a6b92ac82af99e03ce2eeeee85c"
  echo "super_sparse_sha256=112a9be45bf025aeeea5cbaaa4504b43c6e74a90318a4e83bed72185ecf82219"
  echo "result=PASS_OFFLINE_IMAGE_SIDEBAR_TOP_MUSIC_2_COMPLETE"
} 2>&1 | tee "$REPORT"

echo "Complete offline verify report: $REPORT"
echo "Flash gate: exact user confirmation remains required."
