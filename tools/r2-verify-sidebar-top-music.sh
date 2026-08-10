#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
GENERIC_VERIFIER="${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite.sh"

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-verify-sidebar-top-music.sh --offline-image

Independently verifies the v0.sidebar-top-music.0 APK scope, system_b ext4,
AVB/FEC footer, sparse metadata, and all nine logical partition hashes. It
never accesses a device.
USAGE
}

case "${1:-}" in
  --offline-image) ;;
  -h|--help|help|"") usage; exit 0 ;;
  *) usage >&2; exit 2 ;;
esac

VARIANT="v0.sidebar-top-music.0" \
RESULT_TAG="SIDEBAR_TOP_MUSIC_0" \
APK_ARTIFACT_TAG="sidebar-top-music.0" \
SOURCE_VARIANT="v0.sidebar-oem-restore" \
SOURCE_SYSTEM_B="${ROOT_DIR}/hard-rom/build/system-otatrust-v0.sidebar-oem-restore.img" \
SOURCE_SYSTEM_B_SHA256="e209c5353690284b873aacb671db81a431768ea2cd834f99b16e8a06ea273cbe" \
SOURCE_SPARSE="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-oem-restore.sparse.img" \
SOURCE_SPARSE_SHA256="67f14b2e06381395c0dd4d6337112687ac6f8a4322019c40533d011be7568437" \
SOURCE_APK_SHA256="2ceb4dca8d6e9b2c709cf19064b064d3376e24a12190592ca3cf969cdf6206af" \
SYSTEM_B_SHA256="ca39f3a1b93c07e456596aaf437e797651153c54888c3524a2f988fc01232e6d" \
SUPER_SPARSE_SHA256="b7efa1be9ab581b03f185361f3bc9caf111d6ea1695c1dbb60e622626d20b0bc" \
LOCAL_APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.0-v2cert.apk" \
LOCAL_APK_SHA256="c33476c911a5593e01de91701a23ded207dedf6925052db24ba911fdf191d111" \
CLASSES_DEX_SHA256="14dead9ecd996f773bb0e4b4aa9601295221fd01d32616468d6deaa622aa20bb" \
CLASSES2_DEX_SHA256="1c5be8e2ad47f5cf18d1fd8fe736b526ca1b99d2792037871144e65c798096e7" \
APK_DELTA_MODE="top-music" \
CANDIDATE_SIGNATURE_LABEL="candidate_top_music_sidebar" \
VERIFY_REBUILT_COMPONENTS="0" \
SYSTEM_B_PARTITION_SIZE="3250384896" \
SYSTEM_B_EXT4_SIZE="3199012864" \
SYSTEM_B_FREE_BLOCKS="11344" \
E2FSPROGS_FAKE_TIME="1786176000" \
  "$GENERIC_VERIFIER" --offline-image
