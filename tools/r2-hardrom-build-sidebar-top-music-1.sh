#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
GENERIC_BUILDER="${ROOT_DIR}/tools/r2-hardrom-build-sidebar-kotlin-rewrite.sh"

VARIANT="v0.sidebar-top-music.1"
SOURCE_VARIANT="v0.sidebar-oem-restore"
SOURCE_SPARSE="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-oem-restore.sparse.img"
SOURCE_SYSTEM_B="${ROOT_DIR}/hard-rom/build/system-otatrust-v0.sidebar-oem-restore.img"
APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.1-v2cert.apk"

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-hardrom-build-sidebar-top-music-1.sh

Builds the offline v0.sidebar-top-music.1 system_b and sparse super from the
live-proven OEM restore baseline. It keeps the .0 visual/music scope and removes
Kotlin callable-reference ABI dependencies. It never accesses a device.
USAGE
}

case "${1:-}" in
  "") ;;
  -h|--help|help) usage; exit 0 ;;
  *) usage >&2; exit 2 ;;
esac

VARIANT="$VARIANT" \
APK_ARTIFACT_TAG="sidebar-top-music.1" \
PURPOSE="Minimal top-music.1 repair: preserve the AMLL-inspired UI and pure core while removing OEM-incompatible Kotlin callable-reference ABI" \
BUILD_RESULT_TAG="SIDEBAR_TOP_MUSIC_1" \
APK_BUILDER="${ROOT_DIR}/tools/r2-build-sidebar-top-music-1-apk.sh" \
APK="$APK" \
APK_SHA256="e5b3a52cd4b597467abf0ecfff2ab235c5c3da0cb062bb8fbac5fd2107094d76" \
SOURCE_VARIANT="$SOURCE_VARIANT" \
SOURCE_SPARSE="$SOURCE_SPARSE" \
SOURCE_SPARSE_SHA256="67f14b2e06381395c0dd4d6337112687ac6f8a4322019c40533d011be7568437" \
SOURCE_SYSTEM_B="$SOURCE_SYSTEM_B" \
SOURCE_SYSTEM_B_SHA256="e209c5353690284b873aacb671db81a431768ea2cd834f99b16e8a06ea273cbe" \
SOURCE_SYSTEM_B_EXTENT="8306688:6348408" \
SOURCE_APK_SHA256="2ceb4dca8d6e9b2c709cf19064b064d3376e24a12190592ca3cf969cdf6206af" \
SOURCE_SYSTEM_B_PARTITION_SIZE="3250384896" \
SOURCE_SYSTEM_B_EXT4_SIZE="3199012864" \
SYSTEM_B_GROWTH_BYTES="0" \
SOURCE_SYSTEM_EXT_B_START="14655488" \
SOURCE_PRODUCT_B_START="15235072" \
SOURCE_VENDOR_B_START="15570944" \
SOURCE_ODM_B_START="17268736" \
E2FSPROGS_FAKE_TIME="1786176000" \
FIXED_TIME_HEX="0x6a76e200" \
MIN_FINAL_FREE_BLOCKS="10000" \
  "$GENERIC_BUILDER"
