#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
VARIANT="v0.sidebar-top-music.3.4"
ABI_CHECK="${ROOT_DIR}/tools/r2-verify-sidebar-top-music-kotlin-abi.sh"
OLD_APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.3.3-v2cert.apk"
NEW_APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.3.4-v2cert.apk"
OLD_DEX_REPORT="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.3.3.dexdump.txt"
NEW_DEX_REPORT="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.3.4.dexdump.txt"
MANIFEST="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.3.4.manifest.tsv"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
REPORT="${INSPECT_DIR}/verify-${VARIANT}-apk-$(date '+%Y%m%d-%H%M%S').txt"

die() { echo "error: $*" >&2; exit 1; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }

case "${1:-}" in
  "") ;;
  -h|--help|help)
    cat <<'USAGE'
Usage:
  tools/r2-verify-sidebar-top-music-3-4-apk.sh

Verifies the APK-only .3.4 thumb-free, thicker, backdrop-adaptive progress
track against the physical .3.3 carrier. It also proves that the large touch
target and seek path remain in classes2.dex. It does not build a ROM image and
never accesses a device.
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
  echo "boundary=offline APK only; no ROM image build, USB, adb, fastboot, flash, reboot, erase, or physical /data mutation"
  echo

  [ "$(sha256_one "$OLD_APK")" = "0dfb91af85cf4c92f5db6e5028598eb1f1b5a02933f148ccb10e00645743cf67" ] \
    || die ".3.3 APK hash mismatch"
  [ "$(sha256_one "$NEW_APK")" = "54c27d35de7624f6ef8ff202658b4039e2770f99fcb31c8f40b0da904d47fa0b" ] \
    || die ".3.4 APK hash mismatch"
  echo "source_dot3_3_apk_sha256=$(sha256_one "$OLD_APK")"
  echo "candidate_dot3_4_apk_sha256=$(sha256_one "$NEW_APK")"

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
    raise SystemExit(f"unexpected .3.3 -> .3.4 member delta: {changed}")
for invariant in (
    "AndroidManifest.xml",
    "classes.dex",
    "res/layout/top_area_content_view.xml",
    "res/layout/top_area_title_view.xml",
    "res/layout/top_area_drag_scroll_view.xml",
):
    if old[invariant] != new[invariant]:
        raise SystemExit(f"carrier or visual mount invariant changed: {invariant}")

pattern = re.compile(r"Lkotlin/[^; ]+;")
old_symbols = set(pattern.findall(open(old_dex_path, encoding="utf-8", errors="replace").read()))
new_text = open(new_dex_path, encoding="utf-8", errors="replace").read()
new_symbols = set(pattern.findall(new_text))
added_symbols = sorted(new_symbols - old_symbols)
if added_symbols:
    raise SystemExit(f"new Kotlin runtime symbols: {added_symbols}")

for marker in (
    "Lcom/smartisanos/sidebar/toparea/music/core/ProgressVisualPolicyKt;",
    "sidebarProgressVisualStyle",
    "thumbVisible",
    "progressTouchBounds",
    "ScrubStarted",
    "seekPositionMs",
):
    if marker not in new_text:
        raise SystemExit(f"missing .3.4 DEX marker: {marker}")

method_match = re.search(
    r"name\s+: 'drawProgress'.*?(?=\n    #[0-9]+\s+: \(in Lcom/smartisanos/sidebar/toparea/music/SidebarMusicView;\)\n      name\s+:)",
    new_text,
    flags=re.S,
)
if method_match is None:
    raise SystemExit("drawProgress DEX body not found")
draw_progress = method_match.group(0)
if ".drawCircle:" in draw_progress:
    raise SystemExit("drawProgress still renders a thumb circle")
if draw_progress.count(".drawRoundRect:") < 3:
    raise SystemExit("drawProgress is missing layered rounded-track draws")

print("dot3_3_to_dot3_4_changed_members=classes2.dex")
print("oem_manifest_primary_dex_and_mount_layouts=byte_identical")
print("new_kotlin_runtime_symbols=0")
print("progress_thumb_draw_calls=0")
print("layered_rounded_track_draw_calls=3")
print("seek_touch_and_mapping_markers=ok")
print(f"candidate_classes2_sha256={hashlib.sha256(new['classes2.dex']).hexdigest()}")
PY

  grep -Fq $'variant\tv0.sidebar-top-music.3.4' "$MANIFEST" \
    || die ".3.4 APK manifest variant mismatch"
  grep -Fq $'sparse_image\tnot-built-local-image-cap-preserved' "$MANIFEST" \
    || die ".3.4 APK manifest does not preserve the image-cap boundary"
  image_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name '*.img' -print | wc -l | tr -d '[:space:]')"
  sparse_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name 'super-*.sparse.img' -print | wc -l | tr -d '[:space:]')"
  raw_count="$(find "${ROOT_DIR}/hard-rom/build" -maxdepth 1 -type f -name '*.img' ! -name 'super-*.sparse.img' -print | wc -l | tr -d '[:space:]')"
  current_sparse="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.3.4.sparse.img"
  pending_music_sparse="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.musicplayer-darkmode.0.sparse.img"
  if [ -e "$pending_music_sparse" ]; then
    [ "${image_count}:${sparse_count}:${raw_count}" = "2:2:0" ] \
      || die "unexpected post-ROM image inventory: bodies=${image_count} sparse=${sparse_count} raw=${raw_count}"
    echo "musicplayer_rom_candidate_inventory=present"
  else
    [ "${image_count}:${sparse_count}:${raw_count}" = "1:1:0" ] \
      || die "unexpected APK-stage image inventory: bodies=${image_count} sparse=${sparse_count} raw=${raw_count}"
    echo "musicplayer_rom_candidate_inventory=not_built"
  fi
  [ -f "$current_sparse" ] || die "missing current physical .3.4 image"
  [ ! -e "${ROOT_DIR}/hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img" ] \
    || die "retired v0.4 sparse unexpectedly present"
  [ ! -e "${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.3.3.sparse.img" ] \
    || die "retired .3.3 sparse unexpectedly present"
  [ ! -e "${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.3.2.sparse.img" ] \
    || die "retired .3.2 sparse unexpectedly present"
  echo "local_image_body_count=${image_count}"
  echo "local_sparse_count=${sparse_count}"
  echo "raw_image_count=${raw_count}"
  echo "result=PASS_APK_SIDEBAR_TOP_MUSIC_3_4_PROGRESS_VISUAL"
} 2>&1 | tee "$REPORT"

echo "APK verification report: ${REPORT}"
