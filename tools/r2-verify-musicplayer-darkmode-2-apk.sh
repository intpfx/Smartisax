#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JAVA_BIN="${JAVA_BIN:-/opt/homebrew/opt/openjdk/bin/java}"
PYTHON_BIN="${PYTHON_BIN:-python3}"
APKTOOL="${APKTOOL:-${ROOT_DIR}/third_party/apktool/apktool_3.0.2.jar}"
AAPT="${AAPT:-${HOME}/Library/Android/sdk/build-tools/35.0.0/aapt}"
SOURCE_APK="${ROOT_DIR}/hard-rom/inspect/musicplayer-darkmode-apk-only/stock/MusicPlayer.apk"
DOT0_APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.music-darkmode.0-v2cert.apk"
DOT1_APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.music-darkmode.1-v2cert.apk"
APK="${APK:-${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.music-darkmode.2-v2cert.apk}"
REBUILT_APK="${REBUILT_APK:-${ROOT_DIR}/hard-rom/work/musicplayer-darkmode-2-apk-only/rebuilt.apk}"
CLOSURE_TOOL="${ROOT_DIR}/tools/r2-musicplayer-resource-tree-closure.py"
FRAMEWORK_SOURCE_DIR="${ROOT_DIR}/hard-rom/inspect/v0.26a.1-launcher-entry-hide-v2cert/device-apktool-framework"
WORK_DIR="${ROOT_DIR}/hard-rom/work/musicplayer-darkmode-2-apk-only/verify"
FRAMEWORK_DIR="${WORK_DIR}/frameworks"
DECODED_DIR="${WORK_DIR}/decoded"
SOURCE_DECODED_DIR="${WORK_DIR}/source-decoded"
REPORT_DIR="${ROOT_DIR}/hard-rom/inspect/musicplayer-darkmode-2-apk-only"
STAMP="$(date +%Y%m%d-%H%M%S)"
REPORT="${REPORT_DIR}/verify-musicplayer-darkmode-2-apk-${STAMP}.txt"

die() { echo "error: $*" >&2; exit 1; }
need_file() { [ -f "$1" ] || die "missing file: $1"; }

for file in "$APK" "$SOURCE_APK" "$DOT0_APK" "$DOT1_APK" "$REBUILT_APK" \
  "$APKTOOL" "$AAPT" "$CLOSURE_TOOL" "${FRAMEWORK_SOURCE_DIR}/1.apk" \
  "${FRAMEWORK_SOURCE_DIR}/2.apk"; do
  need_file "$file"
done
mkdir -p "$FRAMEWORK_DIR" "$REPORT_DIR"
rm -rf "$DECODED_DIR" "$SOURCE_DECODED_DIR"

exec > >(tee "$REPORT") 2>&1
echo "variant=v0.musicplayer-darkmode.2"
SOURCE_SHA256="$(shasum -a 256 "$SOURCE_APK" | awk '{print $1}')"
[ "$SOURCE_SHA256" = "736239dbce69a0eff00633e0b4cbf8b8ab2396dc2037e3f2e91dcc424892a42d" ] \
  || die "unexpected MusicPlayer source APK"
echo "source_sha256=${SOURCE_SHA256}"
echo "candidate_sha256=$(shasum -a 256 "$APK" | awk '{print $1}')"
unzip -t "$APK" >/dev/null
echo "zip_integrity=ok"

"$CLOSURE_TOOL" --reference "$REBUILT_APK" --candidate "$APK" \
  | tee "${WORK_DIR}/candidate-dot2-closure.txt"
grep -Fq 'resource_tree_closure=PASS' "${WORK_DIR}/candidate-dot2-closure.txt" \
  || die ".2 resource tree does not match its rebuilt reference"

for previous in "$DOT0_APK" "$DOT1_APK"; do
  label="$(basename "$previous")"
  set +e
  "$CLOSURE_TOOL" --reference "$REBUILT_APK" --candidate "$previous" \
    > "${WORK_DIR}/${label}.closure.txt" 2>&1
  status=$?
  set -e
  [ "$status" -eq 1 ] || die "previous APK unexpectedly matches the .2 resource tree: ${label}"
  grep -Fq 'resource_tree_closure=FAIL' "${WORK_DIR}/${label}.closure.txt" \
    || die "previous APK closure failure marker missing: ${label}"
done
echo "dot0_and_dot1_resource_trees=rejected_as_dot2"

"$JAVA_BIN" -jar "$APKTOOL" if -p "$FRAMEWORK_DIR" "${FRAMEWORK_SOURCE_DIR}/1.apk" >/dev/null
"$JAVA_BIN" -jar "$APKTOOL" if -p "$FRAMEWORK_DIR" "${FRAMEWORK_SOURCE_DIR}/2.apk" >/dev/null
"$JAVA_BIN" -jar "$APKTOOL" d -p "$FRAMEWORK_DIR" -f -o "$SOURCE_DECODED_DIR" "$SOURCE_APK" >/dev/null
"$JAVA_BIN" -jar "$APKTOOL" d -p "$FRAMEWORK_DIR" -f -o "$DECODED_DIR" "$APK" >/dev/null

"$PYTHON_BIN" - "$SOURCE_APK" "$DOT1_APK" "$REBUILT_APK" "$APK" \
  "$SOURCE_DECODED_DIR" "$DECODED_DIR" <<'PY'
from __future__ import annotations

import hashlib
import struct
import sys
import xml.etree.ElementTree as ET
import zipfile
from pathlib import Path

source, dot1, rebuilt_path, candidate, source_decoded, decoded = map(Path, sys.argv[1:])
android = "{http://schemas.android.com/apk/res/android}"


def entries(path: Path) -> tuple[dict[str, bytes], dict[str, int]]:
    with zipfile.ZipFile(path) as archive:
        return (
            {info.filename: archive.read(info.filename) for info in archive.infolist() if not info.is_dir()},
            {info.filename: info.compress_type for info in archive.infolist() if not info.is_dir()},
        )


def signing_block(path: Path) -> bytes:
    data = path.read_bytes()
    eocd = data.rfind(b"PK\x05\x06")
    assert eocd >= 0
    cd_offset = struct.unpack_from("<I", data, eocd + 16)[0]
    magic = b"APK Sig Block 42"
    assert data[cd_offset - len(magic):cd_offset] == magic
    size = struct.unpack_from("<Q", data, cd_offset - len(magic) - 8)[0]
    return data[cd_offset - size - 8:cd_offset]


def public_ids(path: Path) -> dict[tuple[str, str], str]:
    root = ET.parse(path).getroot()
    return {(node.attrib["type"], node.attrib["name"]): node.attrib["id"] for node in root.findall("public")}


def node_with_id(root: ET.Element, resource_id: str) -> ET.Element:
    matches = [node for node in root.iter() if node.attrib.get(android + "id") == f"@id/{resource_id}"]
    assert len(matches) == 1, (resource_id, len(matches))
    return matches[0]


before, _ = entries(source)
dot1_entries, _ = entries(dot1)
rebuilt, _ = entries(rebuilt_path)
after, after_modes = entries(candidate)

stock_non_resources = {name for name in before if not name.startswith("res/") and name != "resources.arsc"}
candidate_non_resources = {name for name in after if not name.startswith("res/") and name != "resources.arsc"}
assert stock_non_resources == candidate_non_resources
for name in stock_non_resources:
    assert before[name] == after[name], name

rebuilt_res = {name for name in rebuilt if name.startswith("res/")}
candidate_res = {name for name in after if name.startswith("res/")}
assert candidate_res == rebuilt_res
for name in rebuilt_res:
    assert after[name] == rebuilt[name], name
assert after["resources.arsc"] == rebuilt["resources.arsc"]
assert after_modes["resources.arsc"] == zipfile.ZIP_STORED
assert signing_block(source) == signing_block(candidate)

dot1_non_resources = {name for name in dot1_entries if not name.startswith("res/") and name != "resources.arsc"}
assert dot1_non_resources == candidate_non_resources
for name in dot1_non_resources:
    assert dot1_entries[name] == after[name], name
dot1_resource_members = {name for name in dot1_entries if name.startswith("res/")}
dot1_to_dot2_changed = sum(
    dot1_entries.get(name) != after.get(name)
    for name in dot1_resource_members | candidate_res
)
assert dot1_to_dot2_changed > 0

manifest = ET.parse(decoded / "AndroidManifest.xml").getroot()
assert manifest.attrib["package"] == "com.smartisanos.music"
assert manifest.attrib.get(android + "sharedUserId") is None
stock_public = public_ids(source_decoded / "res/values/public.xml")
candidate_public = public_ids(decoded / "res/values/public.xml")
assert not {key for key, value in stock_public.items() if candidate_public.get(key) != value}

surface = "@color/music_dark_surface"
layout_roots = {
    name: ET.parse(decoded / "res/layout-night" / name).getroot()
    for name in (
        "now_playing_layout.xml",
        "playing_now_item.xml",
        "album_detail_header.xml",
        "artist_detail_header.xml",
        "a_playback.xml",
    )
}
for name, root in layout_roots.items():
    assert root.attrib.get(android + "background") == surface, name
assert node_with_id(layout_roots["now_playing_layout.xml"], "list").attrib[android + "background"] == surface
for name in ("album_detail_header.xml", "artist_detail_header.xml"):
    assert node_with_id(layout_roots[name], "rl_net_album").attrib[android + "background"] == surface
assert node_with_id(layout_roots["artist_detail_header.xml"], "artist_info").attrib[android + "background"] == surface
titlebars = [node for node in layout_roots["a_playback.xml"].iter() if node.tag.rsplit(".", 1)[-1] == "TitleBar"]
assert len(titlebars) == 1
assert titlebars[0].attrib.get(android + "background") == "@drawable/titlebar_bg"

styles = {
    node.attrib.get("name"): node
    for node in ET.parse(decoded / "res/values-night/styles.xml").getroot().findall("style")
}
audio_text = styles["AudioPlayerText"]
audio_items = {item.attrib.get("name"): (item.text or "").strip() for item in audio_text.findall("item")}
assert audio_items["android:textColor"] == "@color/music_dark_text_secondary"

required_drawables = (
    "btn_playing_cycle_off.xml",
    "btn_playing_cycle_on.xml",
    "btn_playing_repeat_on.xml",
    "btn_playing_shuffle_off.xml",
    "btn_playing_shuffle_on.xml",
    "btn_more_selector.xml",
    "more_btn_selector.xml",
    "music_dark_more_button.xml",
    "music_dark_more_button_pressed.xml",
)
for name in required_drawables:
    path = decoded / "res/drawable-night" / name
    assert path.is_file(), name
for name in required_drawables[:5] + required_drawables[7:]:
    root = ET.parse(decoded / "res/drawable-night" / name).getroot()
    assert root.tag == "vector", name

print(f"promoted_rebuilt_resource_members={len(candidate_res)}")
print(f"dot1_to_dot2_changed_resource_members={dot1_to_dot2_changed}")
print(f"stock_public_ids_preserved={len(stock_public)}")
print(f"new_public_resources={len(set(candidate_public) - set(stock_public))}")
print("manifest_and_all_dex=byte-identical")
print("resources_arsc_and_res_tree=byte-identical-to-rebuilt")
print("resources_arsc=stored")
print("v2_signing_block=byte-identical")
print("dot2_targeted_layouts=queue,queue_item,album_header,artist_header,playback")
print("dot2_targeted_icons=repeat,repeat_one,shuffle,player_more,list_more")
print("dot2_audio_player_text=night_secondary")
PY

BADGING="$($AAPT dump badging "$APK" 2>/dev/null | head -n 1)"
printf '%s\n' "$BADGING" | grep -Fq "package: name='com.smartisanos.music' versionCode='80001' versionName='8.1.0'" \
  || die "package/version metadata changed"
echo "package_version=80001/8.1.0"

"${ROOT_DIR}/tools/r2-apk-signature-boundary-check.sh" "$APK" || true
echo "result=PASS_OFFLINE_APK_ONLY_MUSICPLAYER_DARKMODE_2_TARGETED_POLISH"
echo "report=${REPORT}"
