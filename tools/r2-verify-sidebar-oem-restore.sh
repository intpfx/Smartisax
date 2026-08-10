#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
EXTENT_TOOL="${EXTENT_TOOL:-${ROOT_DIR}/tools/r2-sparse-extent-tool.py}"
GENERIC_VERIFIER="${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite.sh"

SOURCE_SPARSE="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.5.sparse.img"
SOURCE_SYSTEM_B_EXTENT="8306688:6348408"
OEM_APK="${ROOT_DIR}/hard-rom/work/sidebar-kotlin-rewrite.5/carrier/Sidebar-v0.kg2.apk"

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-verify-sidebar-oem-restore.sh --offline-image

Independently verifies that v0.sidebar-oem-restore changes only system_b from
the current .5 sparse and embeds the exact pre-Kotlin kg2 OEM Sidebar carrier.
It never accesses a device and never calls adb or fastboot.
USAGE
}

die() { echo "error: $*" >&2; exit 1; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }

case "${1:-}" in
  --offline-image) ;;
  -h|--help|help|"") usage; exit 0 ;;
  *) usage >&2; exit 2 ;;
esac

[ -x "$EXTENT_TOOL" ] || die "missing extent tool: ${EXTENT_TOOL}"
[ -x "$GENERIC_VERIFIER" ] || die "missing generic verifier: ${GENERIC_VERIFIER}"
[ -f "$SOURCE_SPARSE" ] || die "missing current .5 sparse: ${SOURCE_SPARSE}"
[ -f "$OEM_APK" ] || die "missing pre-Kotlin OEM Sidebar APK: ${OEM_APK}"
[ "$(sha256_one "$SOURCE_SPARSE")" = "ddd55d57bc91c656d4ca0ca46560aab30181e588cf2d485273e96e276731c129" ] \
  || die "current .5 sparse hash mismatch"
[ "$(sha256_one "$OEM_APK")" = "2ceb4dca8d6e9b2c709cf19064b064d3376e24a12190592ca3cf969cdf6206af" ] \
  || die "pre-Kotlin OEM Sidebar APK hash mismatch"

VERIFY_TMP_DIR="$(mktemp -d /tmp/smartisax-sidebar-oem-verify.XXXXXX)"
cleanup() {
  case "$VERIFY_TMP_DIR" in
    /tmp/smartisax-sidebar-oem-verify.*) rm -rf -- "$VERIFY_TMP_DIR" ;;
    *) die "refusing to clean unexpected temporary path: ${VERIFY_TMP_DIR}" ;;
  esac
}
trap cleanup EXIT

SOURCE_SYSTEM_B="${VERIFY_TMP_DIR}/system_b.img"
"$EXTENT_TOOL" \
  --sparse "$SOURCE_SPARSE" \
  --extent "$SOURCE_SYSTEM_B_EXTENT" \
  --out "$SOURCE_SYSTEM_B"
[ "$(sha256_one "$SOURCE_SYSTEM_B")" = "e1cc0458ef7bc7be65bdd21d95d258d88f090f985615646fffb58062e9b1e21d" ] \
  || die "extracted .5 system_b hash mismatch"

VARIANT="v0.sidebar-oem-restore" \
RESULT_TAG="SIDEBAR_OEM_RESTORE" \
SOURCE_VARIANT="v0.sidebar-kotlin-rewrite.5" \
SOURCE_SYSTEM_B="$SOURCE_SYSTEM_B" \
SOURCE_SYSTEM_B_SHA256="e1cc0458ef7bc7be65bdd21d95d258d88f090f985615646fffb58062e9b1e21d" \
SOURCE_SPARSE="$SOURCE_SPARSE" \
SOURCE_SPARSE_SHA256="ddd55d57bc91c656d4ca0ca46560aab30181e588cf2d485273e96e276731c129" \
SOURCE_APK_SHA256="54399ae9e132f16a1e3b380be78009d9e4d924073eab4d53429f3a0b30d69657" \
SYSTEM_B_SHA256="e209c5353690284b873aacb671db81a431768ea2cd834f99b16e8a06ea273cbe" \
SUPER_SPARSE_SHA256="67f14b2e06381395c0dd4d6337112687ac6f8a4322019c40533d011be7568437" \
LOCAL_APK="$OEM_APK" \
LOCAL_APK_SHA256="2ceb4dca8d6e9b2c709cf19064b064d3376e24a12190592ca3cf969cdf6206af" \
CLASSES_DEX_SHA256="14dead9ecd996f773bb0e4b4aa9601295221fd01d32616468d6deaa622aa20bb" \
CANDIDATE_SIGNATURE_LABEL="candidate_oem_sidebar" \
VERIFY_REBUILT_COMPONENTS="0" \
SYSTEM_B_FREE_BLOCKS="13169" \
E2FSPROGS_FAKE_TIME="1786147200" \
"$GENERIC_VERIFIER" --offline-image
