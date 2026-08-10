#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
GENERIC_VERIFIER="${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite.sh"

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-verify-sidebar-top-music-1.sh --offline-image

Independently verifies the v0.sidebar-top-music.1 Kotlin ABI repair, APK scope,
system_b ext4, AVB/FEC footer, sparse metadata, and nine logical partitions.
It never accesses a device.
USAGE
}

case "${1:-}" in
  --offline-image) ;;
  -h|--help|help|"") usage; exit 0 ;;
  *) usage >&2; exit 2 ;;
esac

VARIANT="v0.sidebar-top-music.1" \
RESULT_TAG="SIDEBAR_TOP_MUSIC_1" \
APK_ARTIFACT_TAG="sidebar-top-music.1" \
SOURCE_VARIANT="v0.sidebar-oem-restore" \
SOURCE_SYSTEM_B="${ROOT_DIR}/hard-rom/build/system-otatrust-v0.sidebar-oem-restore.img" \
SOURCE_SYSTEM_B_SHA256="e209c5353690284b873aacb671db81a431768ea2cd834f99b16e8a06ea273cbe" \
SOURCE_SPARSE="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-oem-restore.sparse.img" \
SOURCE_SPARSE_SHA256="67f14b2e06381395c0dd4d6337112687ac6f8a4322019c40533d011be7568437" \
SOURCE_APK_SHA256="2ceb4dca8d6e9b2c709cf19064b064d3376e24a12190592ca3cf969cdf6206af" \
SYSTEM_B_SHA256="8163254176a50ef309ed63a869908c67e25ba7d31c14805480cbc4d7ddf57e14" \
SUPER_SPARSE_SHA256="7236b37a0e5e89080b7b9344bf73a3c835c5fdd45ed7c4c70e033a478403d365" \
LOCAL_APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.1-v2cert.apk" \
LOCAL_APK_SHA256="e5b3a52cd4b597467abf0ecfff2ab235c5c3da0cb062bb8fbac5fd2107094d76" \
CLASSES_DEX_SHA256="14dead9ecd996f773bb0e4b4aa9601295221fd01d32616468d6deaa622aa20bb" \
CLASSES2_DEX_SHA256="34bbc65633ea2164047adf16f1c1206c4e08ff85ff705107ae4c16cdd649660b" \
APK_DELTA_MODE="top-music" \
CANDIDATE_SIGNATURE_LABEL="candidate_top_music_1_sidebar" \
VERIFY_REBUILT_COMPONENTS="0" \
SYSTEM_B_PARTITION_SIZE="3250384896" \
SYSTEM_B_EXT4_SIZE="3199012864" \
SYSTEM_B_FREE_BLOCKS="11344" \
E2FSPROGS_FAKE_TIME="1786176000" \
  "$GENERIC_VERIFIER" --offline-image
