#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
VARIANT="v0.sidebar-top-music.3.2"
ABI_CHECK="${ROOT_DIR}/tools/r2-verify-sidebar-top-music-kotlin-abi.sh"
OLD_APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.3.1-v2cert.apk"
NEW_APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.3.2-v2cert.apk"
OLD_DEX_REPORT="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.3.1.dexdump.txt"
NEW_DEX_REPORT="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.3.2.dexdump.txt"
MANIFEST="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.3.2.manifest.tsv"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
REPORT="${INSPECT_DIR}/verify-${VARIANT}-apk-$(date '+%Y%m%d-%H%M%S').txt"

die() { echo "error: $*" >&2; exit 1; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }

case "${1:-}" in
  "") ;;
  -h|--help|help)
    cat <<'USAGE'
Usage:
  tools/r2-verify-sidebar-top-music-3-2-apk.sh

Verifies the APK-only .3.2 embedded-FLAC-lyrics and Smartisan Binder-seek
repair. It does not build a ROM image and never accesses a device.
USAGE
    exit 0
    ;;
  *) die "unknown argument: $1" ;;
esac

for file in "$ABI_CHECK" "$OLD_APK" "$NEW_APK" "$OLD_DEX_REPORT" "$NEW_DEX_REPORT" "$MANIFEST"; do
  [ -f "$file" ] || die "missing input: $file"
done
[ -x "$ABI_CHECK" ] || die "ABI verifier is not executable: $ABI_CHECK"
mkdir -p "$INSPECT_DIR"

{
  echo "# ${VARIANT} APK-only verification"
  echo "boundary=offline APK only; no ROM image build, USB, adb, fastboot, flash, reboot, erase, or /data mutation"
  echo

  [ "$(sha256_one "$OLD_APK")" = "222374848286db995e99c60ad24061f145bdb42303c601f3cf7c19b6e5813700" ] \
    || die ".3.1 APK hash mismatch"
  [ "$(sha256_one "$NEW_APK")" = "3855e4171b209b3076aef7072e65547e774d45b6d4e4122dcf5d8366211c6ed8" ] \
    || die ".3.2 APK hash mismatch"
  echo "source_dot3_1_apk_sha256=$(sha256_one "$OLD_APK")"
  echo "candidate_dot3_2_apk_sha256=$(sha256_one "$NEW_APK")"

  "$ABI_CHECK" --dexdump-report "$NEW_DEX_REPORT"

  python3 - "$OLD_APK" "$NEW_APK" "$OLD_DEX_REPORT" "$NEW_DEX_REPORT" <<'PY'
from __future__ import annotations

import hashlib
import re
import sys
import zipfile

old_path, new_path, old_dex_path, new_dex_path = sys.argv[1:]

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
    raise SystemExit(f"unexpected .3.1 -> .3.2 member delta: {changed}")
for invariant in (
    "AndroidManifest.xml",
    "classes.dex",
    "res/layout/top_area_content_view.xml",
    "res/layout/top_area_title_view.xml",
    "res/layout/top_area_drag_scroll_view.xml",
):
    if old[invariant] != new[invariant]:
        raise SystemExit(f"carrier or visual invariant changed: {invariant}")

pattern = re.compile(r"Lkotlin/[^; ]+;")
old_symbols = set(pattern.findall(open(old_dex_path, encoding="utf-8", errors="replace").read()))
new_text = open(new_dex_path, encoding="utf-8", errors="replace").read()
new_symbols = set(pattern.findall(new_text))
added_symbols = sorted(new_symbols - old_symbols)
if added_symbols:
    raise SystemExit(f"new Kotlin runtime symbols: {added_symbols}")
for marker in (
    "Lcom/smartisanos/sidebar/toparea/music/core/FlacLyricsKt;",
    "mergeCompatibleSession",
    "TRANSACTION_SEEK_TO",
):
    if marker not in new_text:
        raise SystemExit(f"missing .3.2 DEX marker: {marker}")

print("dot3_1_to_dot3_2_changed_members=classes2.dex")
print("oem_manifest_primary_dex_and_visual_layouts=byte_identical")
print("new_kotlin_runtime_symbols=0")
print(f"candidate_classes2_sha256={hashlib.sha256(new['classes2.dex']).hexdigest()}")
PY

  grep -Fq $'variant\tv0.sidebar-top-music.3.2' "$MANIFEST" \
    || die ".3.2 APK manifest variant mismatch"
  grep -Fq $'sparse_image\tnot-built-local-image-cap-preserved' "$MANIFEST" \
    || die ".3.2 APK manifest does not preserve the image-cap boundary"
  retained_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name '*.img' -print | wc -l | tr -d '[:space:]')"
  [ "$retained_count" -eq 3 ] || die "unexpected retained image-body count: $retained_count"
  echo "local_image_body_count=${retained_count}"
  echo "result=PASS_APK_SIDEBAR_TOP_MUSIC_3_2_REAL_DEVICE_BRIDGES"
} 2>&1 | tee "$REPORT"

echo "APK verification report: ${REPORT}"
