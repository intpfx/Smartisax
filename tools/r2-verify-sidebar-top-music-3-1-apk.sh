#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
VARIANT="v0.sidebar-top-music.3.1"
ABI_CHECK="${ROOT_DIR}/tools/r2-verify-sidebar-top-music-kotlin-abi.sh"
OLD_APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.3-v2cert.apk"
NEW_APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.3.1-v2cert.apk"
OLD_DEX_REPORT="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.3.dexdump.txt"
NEW_DEX_REPORT="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.3.1.dexdump.txt"
MANIFEST="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.3.1.manifest.tsv"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
REPORT="${INSPECT_DIR}/verify-${VARIANT}-apk-$(date '+%Y%m%d-%H%M%S').txt"

die() { echo "error: $*" >&2; exit 1; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }

case "${1:-}" in
  "") ;;
  -h|--help|help)
    cat <<'USAGE'
Usage:
  tools/r2-verify-sidebar-top-music-3-1-apk.sh

Verifies the APK-only .3.1 compatibility repair. It proves the strengthened
Kotlin ABI gate rejects the known-bad .3 DEX, accepts .3.1, and that the OEM
APK carrier differs from .3 only in classes2.dex. No ROM image or device is
accessed or modified.
USAGE
    exit 0
    ;;
  *) die "unknown argument: $1" ;;
esac

for file in "$ABI_CHECK" "$OLD_APK" "$NEW_APK" "$OLD_DEX_REPORT" "$NEW_DEX_REPORT" "$MANIFEST"; do
  [ -f "$file" ] || die "missing input: $file"
done
[ -x "$ABI_CHECK" ] || die "ABI verifier is not executable: $ABI_CHECK"

TEMP_DIR="$(mktemp -d "${TMPDIR:-/tmp}/r2-sidebar-top-music-3-1-apk.XXXXXX")"
trap 'rm -rf "$TEMP_DIR"' EXIT
mkdir -p "$INSPECT_DIR"

{
  echo "# ${VARIANT} APK compatibility verification"
  echo "boundary=offline APK only; no ROM image build, USB, adb, fastboot, flash, reboot, erase, or /data mutation"
  echo

  [ "$(sha256_one "$OLD_APK")" = "b90860e7df71d64d06b6c68b07145048c9c62b422339e5a0acb488bb9261b9ec" ] \
    || die "known-bad .3 APK hash mismatch"
  [ "$(sha256_one "$NEW_APK")" = "222374848286db995e99c60ad24061f145bdb42303c601f3cf7c19b6e5813700" ] \
    || die ".3.1 APK hash mismatch"
  echo "known_bad_dot3_apk_sha256=$(sha256_one "$OLD_APK")"
  echo "candidate_dot3_1_apk_sha256=$(sha256_one "$NEW_APK")"

  if "$ABI_CHECK" --dexdump-report "$OLD_DEX_REPORT" > "${TEMP_DIR}/old-abi.txt" 2>&1; then
    die "strengthened ABI gate unexpectedly accepted known-bad .3"
  fi
  grep -Fq 'classes2.dex depends on Kotlin EnumEntries ABI' "${TEMP_DIR}/old-abi.txt" \
    || die "known-bad .3 was not rejected for EnumEntries"
  grep -Eq '^kotlin_enum_entries_count=[1-9][0-9]*$' "${TEMP_DIR}/old-abi.txt" \
    || die "known-bad .3 EnumEntries count is missing"
  sed -n '/^kotlin_callable_reference_count=/p;/^kotlin_enum_entries_count=/p' "${TEMP_DIR}/old-abi.txt"
  echo "known_bad_dot3_abi_gate=rejected_enum_entries"

  "$ABI_CHECK" --dexdump-report "$NEW_DEX_REPORT" | tee "${TEMP_DIR}/new-abi.txt"
  grep -Fq 'kotlin_callable_reference_count=0' "${TEMP_DIR}/new-abi.txt" \
    || die ".3.1 callable-reference ABI count is not zero"
  grep -Fq 'kotlin_enum_entries_count=0' "${TEMP_DIR}/new-abi.txt" \
    || die ".3.1 EnumEntries ABI count is not zero"

  python3 - "$OLD_APK" "$NEW_APK" <<'PY'
from __future__ import annotations

import hashlib
import sys
import zipfile

old_path, new_path = sys.argv[1:]

def members(path: str) -> dict[str, bytes]:
    with zipfile.ZipFile(path) as archive:
        return {
            info.filename: archive.read(info.filename)
            for info in archive.infolist()
            if not info.is_dir()
        }

old = members(old_path)
new = members(new_path)
if set(old) != set(new):
    raise SystemExit("APK member set changed")
changed = sorted(
    name for name in old
    if hashlib.sha256(old[name]).digest() != hashlib.sha256(new[name]).digest()
)
if changed != ["classes2.dex"]:
    raise SystemExit(f"unexpected .3 -> .3.1 member delta: {changed}")
for invariant in (
    "AndroidManifest.xml",
    "classes.dex",
    "res/layout/top_area_content_view.xml",
    "res/layout/top_area_title_view.xml",
    "res/layout/top_area_drag_scroll_view.xml",
):
    if old[invariant] != new[invariant]:
        raise SystemExit(f"carrier or visual invariant changed: {invariant}")
print("dot3_to_dot3_1_changed_members=classes2.dex")
print("oem_manifest_primary_dex_and_visual_layouts=byte_identical")
print(f"candidate_classes2_sha256={hashlib.sha256(new['classes2.dex']).hexdigest()}")
PY

  grep -Fq $'variant\tv0.sidebar-top-music.3.1' "$MANIFEST" \
    || die ".3.1 APK manifest variant mismatch"
  grep -Fq $'sparse_image\tnot-built-local-image-cap-preserved' "$MANIFEST" \
    || die ".3.1 APK manifest does not preserve the image-cap boundary"
  echo "local_image_body_count=$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name '*.img' -print | wc -l | tr -d '[:space:]')"
  echo "result=PASS_APK_SIDEBAR_TOP_MUSIC_3_1_ENUM_FREE_COMPATIBILITY"
} 2>&1 | tee "$REPORT"

echo "APK verification report: ${REPORT}"
