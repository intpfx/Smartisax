#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JAVA_BIN="${JAVA_BIN:-/opt/homebrew/opt/openjdk/bin/java}"
PYTHON_BIN="${PYTHON_BIN:-python3}"
APKTOOL="${APKTOOL:-${ROOT_DIR}/third_party/apktool/apktool_3.0.2.jar}"
AAPT="${AAPT:-${HOME}/Library/Android/sdk/build-tools/35.0.0/aapt}"
SOURCE_APK="${SOURCE_APK:-${ROOT_DIR}/hard-rom/inspect/musicplayer-darkmode-apk-only/stock/MusicPlayer.apk}"
APK="${APK:-${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.music-darkmode.0-v2cert.apk}"
WORK_DIR="${WORK_DIR:-${ROOT_DIR}/hard-rom/work/musicplayer-darkmode-apk-only/verify}"
FRAMEWORK_SOURCE_DIR="${FRAMEWORK_SOURCE_DIR:-${ROOT_DIR}/hard-rom/inspect/v0.26a.1-launcher-entry-hide-v2cert/device-apktool-framework}"
FRAMEWORK_DIR="${WORK_DIR}/frameworks"
DECODED_DIR="${WORK_DIR}/decoded"
SOURCE_DECODED_DIR="${WORK_DIR}/source-decoded"
REPORT_DIR="${REPORT_DIR:-${ROOT_DIR}/hard-rom/inspect/musicplayer-darkmode-apk-only}"
STAMP="$(date +%Y%m%d-%H%M%S)"
REPORT="${REPORT_DIR}/verify-musicplayer-darkmode-apk-${STAMP}.txt"

die() { echo "error: $*" >&2; exit 1; }
need_file() { [ -f "$1" ] || die "missing file: $1"; }

for file in "$APK" "$SOURCE_APK" "$APKTOOL" "$AAPT" "${FRAMEWORK_SOURCE_DIR}/1.apk" "${FRAMEWORK_SOURCE_DIR}/2.apk"; do
  need_file "$file"
done
mkdir -p "$FRAMEWORK_DIR" "$REPORT_DIR"
rm -rf "$DECODED_DIR" "$SOURCE_DECODED_DIR"

exec > >(tee "$REPORT") 2>&1
echo "variant=v0.musicplayer-darkmode.0"
SOURCE_SHA256="$(shasum -a 256 "$SOURCE_APK" | awk '{print $1}')"
echo "source_sha256=${SOURCE_SHA256}"
[ "$SOURCE_SHA256" = "736239dbce69a0eff00633e0b4cbf8b8ab2396dc2037e3f2e91dcc424892a42d" ] \
  || die "unexpected MusicPlayer source APK"
echo "candidate_sha256=$(shasum -a 256 "$APK" | awk '{print $1}')"
unzip -t "$APK" >/dev/null
echo "zip_integrity=ok"

"$JAVA_BIN" -jar "$APKTOOL" if -p "$FRAMEWORK_DIR" "${FRAMEWORK_SOURCE_DIR}/1.apk" >/dev/null
"$JAVA_BIN" -jar "$APKTOOL" if -p "$FRAMEWORK_DIR" "${FRAMEWORK_SOURCE_DIR}/2.apk" >/dev/null
"$JAVA_BIN" -jar "$APKTOOL" d -p "$FRAMEWORK_DIR" -f -o "$SOURCE_DECODED_DIR" "$SOURCE_APK" >/dev/null
"$JAVA_BIN" -jar "$APKTOOL" d -p "$FRAMEWORK_DIR" -f -o "$DECODED_DIR" "$APK" >/dev/null

"$PYTHON_BIN" - "$SOURCE_APK" "$APK" "$SOURCE_DECODED_DIR" "$DECODED_DIR" <<'PY'
from __future__ import annotations

import hashlib
import struct
import sys
import xml.etree.ElementTree as ET
import zipfile
from pathlib import Path

source, candidate, source_decoded, decoded = map(Path, sys.argv[1:])

def entries(path: Path) -> tuple[dict[str, bytes], dict[str, int]]:
    with zipfile.ZipFile(path) as archive:
        return (
            {info.filename: archive.read(info.filename) for info in archive.infolist() if not info.is_dir()},
            {info.filename: info.compress_type for info in archive.infolist() if not info.is_dir()},
        )

def signing_block(path: Path) -> bytes:
    data = path.read_bytes()
    eocd = data.rfind(b"PK\x05\x06")
    cd_offset = struct.unpack_from("<I", data, eocd + 16)[0]
    magic = b"APK Sig Block 42"
    if data[cd_offset - len(magic):cd_offset] != magic:
        raise SystemExit("APK signing block missing")
    size = struct.unpack_from("<Q", data, cd_offset - len(magic) - 8)[0]
    return data[cd_offset - size - 8:cd_offset]

before, before_modes = entries(source)
after, after_modes = entries(candidate)
missing = sorted(set(before) - set(after))
extra = sorted(set(after) - set(before))
changed = sorted(name for name in before if hashlib.sha256(before[name]).digest() != hashlib.sha256(after[name]).digest())
assert not missing, missing
assert changed == ["resources.arsc"], changed
assert extra and all(name.startswith(("res/layout-night/", "res/drawable-night/", "res/color-night/")) for name in extra), extra
assert before["AndroidManifest.xml"] == after["AndroidManifest.xml"]
for name in sorted(n for n in before if n.startswith("classes") and n.endswith(".dex")):
    assert before[name] == after[name], name
assert after_modes["resources.arsc"] == zipfile.ZIP_STORED
assert signing_block(source) == signing_block(candidate)

android = "{http://schemas.android.com/apk/res/android}"
manifest = ET.parse(decoded / "AndroidManifest.xml").getroot()
assert manifest.attrib["package"] == "com.smartisanos.music"
assert manifest.attrib.get(android + "sharedUserId") is None

def public_ids(path: Path) -> dict[tuple[str, str], str]:
    root = ET.parse(path).getroot()
    return {
        (node.attrib["type"], node.attrib["name"]): node.attrib["id"]
        for node in root.findall("public")
    }

stock_public = public_ids(source_decoded / "res/values/public.xml")
candidate_public = public_ids(decoded / "res/values/public.xml")
changed_ids = {
    key: (value, candidate_public.get(key))
    for key, value in stock_public.items()
    if candidate_public.get(key) != value
}
assert not changed_ids, changed_ids
new_public = sorted(set(candidate_public) - set(stock_public))
assert new_public, "new night palette/drawable resources were not published"

night_colors = ET.parse(decoded / "res/values-night/colors.xml").getroot()
colors = {node.attrib["name"]: (node.text or "").strip() for node in night_colors.findall("color")}
for name in ("music_dark_surface", "list_item_first_line", "status_bar_color_music_main", "lrc_normal_color"):
    assert name in colors, name

night_layouts = list((decoded / "res/layout-night").glob("*.xml"))
night_drawables = list((decoded / "res/drawable-night").glob("*.xml"))
assert len(night_layouts) >= 10, len(night_layouts)
assert len(night_drawables) >= 20, len(night_drawables)
print(f"changed_stock_members={','.join(changed)}")
print(f"night_extra_members={len(extra)}")
print(f"night_layout_count={len(night_layouts)}")
print(f"night_drawable_count={len(night_drawables)}")
print(f"stock_public_ids_preserved={len(stock_public)}")
print(f"new_public_resources={len(new_public)}")
print("manifest_and_dex=byte-identical")
print("resources_arsc=stored")
print("v2_signing_block=byte-identical")
PY

BADGING="$($AAPT dump badging "$APK" 2>/dev/null | head -n 1)"
printf '%s\n' "$BADGING" | grep -Fq "package: name='com.smartisanos.music' versionCode='80001' versionName='8.1.0'" \
  || die "package/version metadata changed"
echo "package_version=80001/8.1.0"

"${ROOT_DIR}/tools/r2-apk-signature-boundary-check.sh" "$APK" || true
echo "result=PASS_OFFLINE_APK_ONLY_MUSICPLAYER_DARKMODE_0"
echo "report=${REPORT}"
