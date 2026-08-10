#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
EXTENT_TOOL="${EXTENT_TOOL:-${ROOT_DIR}/tools/r2-sparse-extent-tool.py}"
GENERIC_BUILDER="${ROOT_DIR}/tools/r2-hardrom-build-sidebar-kotlin-rewrite.sh"

VARIANT="v0.sidebar-oem-restore"
SOURCE_VARIANT="v0.sidebar-kotlin-rewrite.5"
SOURCE_SPARSE="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.5.sparse.img"
SOURCE_SPARSE_SHA256="ddd55d57bc91c656d4ca0ca46560aab30181e588cf2d485273e96e276731c129"
SOURCE_SYSTEM_B_SHA256="e1cc0458ef7bc7be65bdd21d95d258d88f090f985615646fffb58062e9b1e21d"
SOURCE_SYSTEM_B_EXTENT="8306688:6348408"
SOURCE_APK_SHA256="54399ae9e132f16a1e3b380be78009d9e4d924073eab4d53429f3a0b30d69657"

OEM_APK="${ROOT_DIR}/hard-rom/work/sidebar-kotlin-rewrite.5/carrier/Sidebar-v0.kg2.apk"
OEM_APK_SHA256="2ceb4dca8d6e9b2c709cf19064b064d3376e24a12190592ca3cf969cdf6206af"

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-hardrom-build-sidebar-oem-restore.sh

Builds an offline-only sparse super from the current .5 image while replacing
only /system/priv-app/Sidebar/Sidebar.apk with the exact pre-Kotlin kg2 OEM
carrier. It never calls adb or fastboot and never flashes or reboots a device.
USAGE
}

die() { echo "error: $*" >&2; exit 1; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }

case "${1:-}" in
  "") ;;
  -h|--help|help) usage; exit 0 ;;
  *) usage >&2; exit 2 ;;
esac

[ -x "$EXTENT_TOOL" ] || die "missing extent tool: ${EXTENT_TOOL}"
[ -x "$GENERIC_BUILDER" ] || die "missing generic builder: ${GENERIC_BUILDER}"
[ -f "$SOURCE_SPARSE" ] || die "missing current .5 sparse: ${SOURCE_SPARSE}"
[ -f "$OEM_APK" ] || die "missing pre-Kotlin OEM Sidebar APK: ${OEM_APK}"
[ "$(sha256_one "$SOURCE_SPARSE")" = "$SOURCE_SPARSE_SHA256" ] \
  || die "current .5 sparse hash mismatch"
[ "$(sha256_one "$OEM_APK")" = "$OEM_APK_SHA256" ] \
  || die "pre-Kotlin OEM Sidebar APK hash mismatch"

RESTORE_TMP_DIR="$(mktemp -d /tmp/smartisax-sidebar-oem-restore.XXXXXX)"
cleanup() {
  case "$RESTORE_TMP_DIR" in
    /tmp/smartisax-sidebar-oem-restore.*) rm -rf -- "$RESTORE_TMP_DIR" ;;
    *) die "refusing to clean unexpected temporary path: ${RESTORE_TMP_DIR}" ;;
  esac
}
trap cleanup EXIT

SOURCE_SYSTEM_B="${RESTORE_TMP_DIR}/system_b.img"
"$EXTENT_TOOL" \
  --sparse "$SOURCE_SPARSE" \
  --extent "$SOURCE_SYSTEM_B_EXTENT" \
  --out "$SOURCE_SYSTEM_B"
[ "$(sha256_one "$SOURCE_SYSTEM_B")" = "$SOURCE_SYSTEM_B_SHA256" ] \
  || die "extracted .5 system_b hash mismatch"

VARIANT="$VARIANT" \
APK_ARTIFACT_TAG="sidebar-oem-restore" \
APK_BUILDER="/usr/bin/true" \
APK="$OEM_APK" \
APK_SHA256="$OEM_APK_SHA256" \
SOURCE_VARIANT="$SOURCE_VARIANT" \
SOURCE_SPARSE="$SOURCE_SPARSE" \
SOURCE_SPARSE_SHA256="$SOURCE_SPARSE_SHA256" \
SOURCE_SYSTEM_B="$SOURCE_SYSTEM_B" \
SOURCE_SYSTEM_B_SHA256="$SOURCE_SYSTEM_B_SHA256" \
SOURCE_SYSTEM_B_EXTENT="$SOURCE_SYSTEM_B_EXTENT" \
SOURCE_APK_SHA256="$SOURCE_APK_SHA256" \
SOURCE_SYSTEM_B_PARTITION_SIZE="3250384896" \
SOURCE_SYSTEM_B_EXT4_SIZE="3199012864" \
SYSTEM_B_GROWTH_BYTES="0" \
SOURCE_SYSTEM_EXT_B_START="14655488" \
SOURCE_PRODUCT_B_START="15235072" \
SOURCE_VENDOR_B_START="15570944" \
SOURCE_ODM_B_START="17268736" \
E2FSPROGS_FAKE_TIME="1786147200" \
FIXED_TIME_HEX="0x6a767180" \
MIN_FINAL_FREE_BLOCKS="12000" \
"$GENERIC_BUILDER"
