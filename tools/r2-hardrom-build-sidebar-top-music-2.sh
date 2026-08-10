#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
GENERIC_BUILDER="${ROOT_DIR}/tools/r2-hardrom-build-sidebar-kotlin-rewrite.sh"

VARIANT="v0.sidebar-top-music.2"
SOURCE_VARIANT="v0.sidebar-top-music.1"
SOURCE_SPARSE="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.1.sparse.img"
SOURCE_SYSTEM_B="${ROOT_DIR}/hard-rom/build/system-otatrust-v0.sidebar-top-music.1.img"
APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.2-v2cert.apk"
SERVICES_JAR="${ROOT_DIR}/hard-rom/build/framework/services-sidebar-top-music.2-foo-bridge.jar"

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-hardrom-build-sidebar-top-music-2.sh

Builds the offline v0.sidebar-top-music.2 system_b and sparse super from the
live-proven .1 baseline. It replaces only Sidebar.apk and services.jar:

  - one-line adaptive lyric geometry above the transport controls
  - deterministic blurred artwork backdrop with the black punch-hole mask
  - display-aware FooDisplay dictionary target lookup without reflection

The generic builder enforces the local three-sparse cap before creating any
ROM output. This script never accesses a device.
USAGE
}

case "${1:-}" in
  "") ;;
  -h|--help|help) usage; exit 0 ;;
  *) usage >&2; exit 2 ;;
esac

VARIANT="$VARIANT" \
APK_ARTIFACT_TAG="sidebar-top-music.2" \
PURPOSE="Top music .2: deterministic lyric geometry and blurred artwork plus display-aware FooDisplay dictionary target bridging" \
BUILD_RESULT_TAG="SIDEBAR_TOP_MUSIC_2" \
APK_BUILDER="${ROOT_DIR}/tools/r2-build-sidebar-top-music-2-apk.sh" \
APK="$APK" \
APK_SHA256="e042fa64184a67531f9ce6322329bcf0321d6d90b3a69c563ef44b4d420cda21" \
SERVICES_JAR_BUILDER="${ROOT_DIR}/tools/r2-build-services-sidebar-top-music-2-foo-bridge-jar.sh" \
SERVICES_JAR_CANDIDATE="$SERVICES_JAR" \
SERVICES_JAR_CANDIDATE_SHA256="cb534702bc58ff6f541af51efa63fe0aea05ddd386a1621880be5c7db5f3a0d8" \
SOURCE_SERVICES_JAR_SHA256="3c2775dca94a7893901d89e095d2ac1932687e5b92795dc8b4dcb5d72b67f909" \
SOURCE_VARIANT="$SOURCE_VARIANT" \
SOURCE_SPARSE="$SOURCE_SPARSE" \
SOURCE_SPARSE_SHA256="7236b37a0e5e89080b7b9344bf73a3c835c5fdd45ed7c4c70e033a478403d365" \
SOURCE_SYSTEM_B="$SOURCE_SYSTEM_B" \
SOURCE_SYSTEM_B_SHA256="8163254176a50ef309ed63a869908c67e25ba7d31c14805480cbc4d7ddf57e14" \
SOURCE_SYSTEM_B_EXTENT="8306688:6348408" \
SOURCE_APK_SHA256="e5b3a52cd4b597467abf0ecfff2ab235c5c3da0cb062bb8fbac5fd2107094d76" \
ROM_WORK_DIR="${ROOT_DIR}/hard-rom/work/v0.sidebar-top-music.2/rom" \
SOURCE_SYSTEM_B_PARTITION_SIZE="3250384896" \
SOURCE_SYSTEM_B_EXT4_SIZE="3199012864" \
SYSTEM_B_GROWTH_BYTES="0" \
SOURCE_SYSTEM_EXT_B_START="14655488" \
SOURCE_PRODUCT_B_START="15235072" \
SOURCE_VENDOR_B_START="15570944" \
SOURCE_ODM_B_START="17268736" \
E2FSPROGS_FAKE_TIME="1786176000" \
FIXED_TIME_HEX="0x6a76e200" \
MIN_FINAL_FREE_BLOCKS="9000" \
  "$GENERIC_BUILDER"
