#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JAVA_BIN="${JAVA_BIN:-/opt/homebrew/opt/openjdk/bin/java}"
PYTHON_BIN="${PYTHON_BIN:-python3}"
APKTOOL="${APKTOOL:-${ROOT_DIR}/third_party/apktool/apktool_3.0.2.jar}"
AAPT="${AAPT:-${HOME}/Library/Android/sdk/build-tools/35.0.0/aapt}"
AAPT2="${AAPT2:-${HOME}/Library/Android/sdk/build-tools/35.0.0/aapt2}"
SOURCE_APK="${ROOT_DIR}/hard-rom/inspect/musicplayer-darkmode-apk-only/stock/MusicPlayer.apk"
DOT2_APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.music-darkmode.2-v2cert.apk"
APK="${APK:-${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.music-darkmode.3-v2cert.apk}"
REBUILT_APK="${REBUILT_APK:-${ROOT_DIR}/hard-rom/work/musicplayer-darkmode-3-apk-only/rebuilt.apk}"
RUNTIME_DEX="${RUNTIME_DEX:-${ROOT_DIR}/hard-rom/work/musicplayer-darkmode-3-apk-only/runtime-dex/classes2.dex}"
CLOSURE_TOOL="${ROOT_DIR}/tools/r2-musicplayer-resource-tree-closure.py"
FRAMEWORK_SOURCE_DIR="${ROOT_DIR}/hard-rom/inspect/v0.26a.1-launcher-entry-hide-v2cert/device-apktool-framework"
WORK_DIR="${ROOT_DIR}/hard-rom/work/musicplayer-darkmode-3-apk-only/verify"
FRAMEWORK_DIR="${WORK_DIR}/frameworks"
DECODED_DIR="${WORK_DIR}/decoded"
SOURCE_DECODED_DIR="${WORK_DIR}/source-decoded"
REPORT_DIR="${ROOT_DIR}/hard-rom/inspect/musicplayer-darkmode-3-apk-only"
STAMP="$(date +%Y%m%d-%H%M%S)"
REPORT="${REPORT_DIR}/verify-musicplayer-darkmode-3-apk-${STAMP}.txt"

die() { echo "error: $*" >&2; exit 1; }
need_file() { [ -f "$1" ] || die "missing file: $1"; }
need_executable() { [ -x "$1" ] || die "missing executable: $1"; }

for file in "$APK" "$SOURCE_APK" "$DOT2_APK" "$REBUILT_APK" "$RUNTIME_DEX" \
  "$APKTOOL" "$CLOSURE_TOOL" "${FRAMEWORK_SOURCE_DIR}/1.apk" \
  "${FRAMEWORK_SOURCE_DIR}/2.apk"; do
  need_file "$file"
done
for executable in "$JAVA_BIN" "$AAPT" "$AAPT2"; do
  need_executable "$executable"
done
command -v "$PYTHON_BIN" >/dev/null || die "missing command: $PYTHON_BIN"
mkdir -p "$FRAMEWORK_DIR" "$REPORT_DIR"
rm -rf "$DECODED_DIR" "$SOURCE_DECODED_DIR"

exec > >(tee "$REPORT") 2>&1
echo "variant=v0.musicplayer-darkmode.3"
SOURCE_SHA256="$(shasum -a 256 "$SOURCE_APK" | awk '{print $1}')"
[ "$SOURCE_SHA256" = "736239dbce69a0eff00633e0b4cbf8b8ab2396dc2037e3f2e91dcc424892a42d" ] \
  || die "unexpected MusicPlayer source APK"
echo "source_sha256=${SOURCE_SHA256}"
echo "candidate_sha256=$(shasum -a 256 "$APK" | awk '{print $1}')"
echo "runtime_dex_sha256=$(shasum -a 256 "$RUNTIME_DEX" | awk '{print $1}')"
unzip -t "$APK" >/dev/null
echo "zip_integrity=ok"

"$CLOSURE_TOOL" --reference "$REBUILT_APK" --candidate "$APK" \
  | tee "${WORK_DIR}/candidate-dot3-closure.txt"
grep -Fq 'resource_tree_closure=PASS' "${WORK_DIR}/candidate-dot3-closure.txt" \
  || die ".3 resource tree does not match its rebuilt reference"

set +e
"$CLOSURE_TOOL" --reference "$REBUILT_APK" --candidate "$DOT2_APK" \
  > "${WORK_DIR}/dot2-as-dot3-closure.txt" 2>&1
dot2_status=$?
set -e
[ "$dot2_status" -eq 1 ] || die ".2 unexpectedly matches the .3 resource tree"
grep -Fq 'resource_tree_closure=FAIL' "${WORK_DIR}/dot2-as-dot3-closure.txt" \
  || die ".2 regression closure failure marker missing"
echo "dot2_resource_tree=rejected_as_dot3"

"$JAVA_BIN" -jar "$APKTOOL" if -p "$FRAMEWORK_DIR" "${FRAMEWORK_SOURCE_DIR}/1.apk" >/dev/null
"$JAVA_BIN" -jar "$APKTOOL" if -p "$FRAMEWORK_DIR" "${FRAMEWORK_SOURCE_DIR}/2.apk" >/dev/null
"$JAVA_BIN" -jar "$APKTOOL" d -p "$FRAMEWORK_DIR" -f -o "$SOURCE_DECODED_DIR" "$SOURCE_APK" >/dev/null
"$JAVA_BIN" -jar "$APKTOOL" d -p "$FRAMEWORK_DIR" -f -o "$DECODED_DIR" "$APK" >/dev/null
"$AAPT2" dump resources "$APK" > "${WORK_DIR}/aapt2-resources.txt"

"$PYTHON_BIN" - "$SOURCE_APK" "$DOT2_APK" "$REBUILT_APK" "$RUNTIME_DEX" \
  "$APK" "$SOURCE_DECODED_DIR" "$DECODED_DIR" "${WORK_DIR}/aapt2-resources.txt" <<'PY'
from __future__ import annotations

import hashlib
import re
import struct
import sys
import xml.etree.ElementTree as ET
import zipfile
from pathlib import Path

source, dot2, rebuilt_path, runtime_dex, candidate, source_decoded, decoded, aapt_dump = map(
    Path, sys.argv[1:]
)
android = "{http://schemas.android.com/apk/res/android}"
runtime_package = "com.smartisanos.music.darkmode"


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


def resource_values(path: Path, tag: str) -> dict[str, str]:
    return {
        node.attrib["name"]: (node.text or "").strip()
        for node in ET.parse(path).getroot().findall(tag)
    }


before, _ = entries(source)
dot2_entries, _ = entries(dot2)
rebuilt, _ = entries(rebuilt_path)
after, after_modes = entries(candidate)

stock_names = set(before)
extra_non_resource = {
    name for name in set(after) - stock_names if not name.startswith("res/")
}
assert extra_non_resource == {"classes2.dex"}, extra_non_resource
for name in stock_names:
    if name == "resources.arsc" or name.startswith("res/"):
        continue
    assert before[name] == after[name], name
assert after["AndroidManifest.xml"] == before["AndroidManifest.xml"]
assert after["classes.dex"] == before["classes.dex"]
assert after["classes2.dex"] == runtime_dex.read_bytes()
assert after_modes["classes2.dex"] == zipfile.ZIP_DEFLATED
assert signing_block(source) == signing_block(candidate)

rebuilt_res = {name for name in rebuilt if name.startswith("res/")}
candidate_res = {name for name in after if name.startswith("res/")}
assert candidate_res == rebuilt_res
for name in rebuilt_res:
    assert after[name] == rebuilt[name], name
assert after["resources.arsc"] == rebuilt["resources.arsc"]
assert after_modes["resources.arsc"] == zipfile.ZIP_STORED

dot2_res = {name for name in dot2_entries if name.startswith("res/")}
dot2_to_dot3_changed = sum(
    dot2_entries.get(name) != after.get(name)
    for name in dot2_res | candidate_res
)
assert dot2_to_dot3_changed > 0

manifest = ET.parse(decoded / "AndroidManifest.xml").getroot()
assert manifest.attrib["package"] == "com.smartisanos.music"
assert manifest.attrib.get(android + "sharedUserId") is None
stock_public = public_ids(source_decoded / "res/values/public.xml")
candidate_public = public_ids(decoded / "res/values/public.xml")
assert not {key for key, value in stock_public.items() if candidate_public.get(key) != value}

night_colors = resource_values(decoded / "res/values-night/colors.xml", "color")
assert night_colors["playing_queue_color"] == "@color/music_dark_surface"
selector = ET.parse(decoded / "res/drawable/playing_queue_item_selector.xml").getroot()
defaults = [
    item for item in selector.findall("item")
    if item.attrib.get(android + "state_pressed") in {None, "false"}
    and item.attrib.get(android + "state_focused") in {None, "false"}
]
assert len(defaults) == 1
assert defaults[0].attrib[android + "drawable"] == "@color/playing_queue_color"

dump = aapt_dump.read_text(encoding="utf-8")
queue_block = re.search(
    r"resource 0x7f05003d color/playing_queue_color PUBLIC(?P<body>.*?)(?=\n    resource )",
    dump,
    flags=re.S,
)
assert queue_block, "playing_queue_color table block missing"
assert "() #ffffffff" in queue_block.group("body")
assert "(night) @color/music_dark_surface" in queue_block.group("body")

root_expectations = {
    "a_music_main.xml": "NightRelativeLayout",
    "a_playback.xml": "NightFrameLayout",
    "account_activity_layout.xml": "NightRelativeLayout",
    "account_activity_layout_tablet.xml": "NightRelativeLayout",
    "act_title.xml": "NightRelativeLayout",
    "album_detail_header.xml": "NightLinearLayout",
    "artist_detail_header.xml": "NightLinearLayout",
    "f_play_list.xml": "NightRelativeLayout",
    "local_song_action_more.xml": "NightLinearLayout",
    "more_action.xml": "NightLinearLayout",
    "more_local_action.xml": "NightLinearLayout",
    "now_playing_layout.xml": "NightLinearLayout",
    "play_back_more_action.xml": "NightLinearLayout",
    "settings_layout.xml": "NightScrollView",
}
for filename, class_name in root_expectations.items():
    root = ET.parse(decoded / "res/layout-night" / filename).getroot()
    assert root.tag == f"{runtime_package}.{class_name}", (filename, root.tag)

for filename in ("f_album_detail.xml", "f_artist_detail.xml"):
    root = ET.parse(decoded / "res/layout-night" / filename).getroot()
    assert root.tag == "merge"
    probes = [node for node in root if node.tag == f"{runtime_package}.NightProbeView"]
    assert len(probes) == 1, filename
    assert probes[0].attrib[android + "layout_width"] in {"0dp", "0.0dp"}
    assert probes[0].attrib[android + "layout_height"] in {"0dp", "0.0dp"}

primary_smali = decoded / "smali"
runtime_smali = decoded / "smali_classes2" / "com/smartisanos/music/darkmode"
assert runtime_smali.is_dir()


def declared_classes(root: Path) -> set[str]:
    result: set[str] = set()
    for path in root.rglob("*.smali"):
        first = next((line for line in path.read_text(encoding="utf-8").splitlines() if line.startswith(".class ")), "")
        match = re.search(r" (L[^;]+;)$", first)
        assert match, path
        result.add(match.group(1))
    return result


primary_classes = declared_classes(primary_smali)
runtime_classes = declared_classes(decoded / "smali_classes2")
assert not primary_classes & runtime_classes
expected_runtime = {
    "Lcom/smartisanos/music/darkmode/MusicNightAdapter;",
    "Lcom/smartisanos/music/darkmode/NightRolePolicy;",
    "Lcom/smartisanos/music/darkmode/NightFrameLayout;",
    "Lcom/smartisanos/music/darkmode/NightRelativeLayout;",
    "Lcom/smartisanos/music/darkmode/NightLinearLayout;",
    "Lcom/smartisanos/music/darkmode/NightScrollView;",
    "Lcom/smartisanos/music/darkmode/NightProbeView;",
}
assert expected_runtime <= runtime_classes
assert not any("kotlin/" in name for name in runtime_classes)

policy_text = (runtime_smali / "NightRolePolicy.smali").read_text(encoding="utf-8")
adapter_text = (runtime_smali / "MusicNightAdapter.smali").read_text(encoding="utf-8")
for marker in (
    "smartisanos.widget.TitleBar",
    "smartisanos.widget.ListContentItemSwitch",
    "smartisanos.widget.SwitchEx",
    "smartisanos.widget.TipsView",
):
    assert marker in policy_text
for marker in (
    "getConfiguration()Landroid/content/res/Configuration;",
    "setStatusBarColor(I)V",
    "setTextColor(I)V",
    "setTintList(Landroid/content/res/ColorStateList;)V",
    "postDelayed(Ljava/lang/Runnable;J)Z",
):
    assert marker in adapter_text
for forbidden in (
    "Landroid/provider/Settings;",
    "putString",
    "startActivity",
    "sendBroadcast",
    "Ljava/io/File;",
):
    assert forbidden not in adapter_text

print(f"promoted_rebuilt_resource_members={len(candidate_res)}")
print(f"dot2_to_dot3_changed_resource_members={dot2_to_dot3_changed}")
print(f"stock_public_ids_preserved={len(stock_public)}")
print(f"new_public_resources={len(set(candidate_public) - set(stock_public))}")
print(f"runtime_class_count={len(runtime_classes)}")
print("primary_dex_and_manifest=byte-identical")
print("runtime_dex_scope=isolated_classes2")
print("runtime_policy=night-only-titlebar-list-switch-tips")
print("queue_shared_color=default-white,night-dark-surface")
print("resources_arsc_and_res_tree=byte-identical-to-rebuilt")
print("resources_arsc=stored")
print("classes2_dex=deflated")
print("v2_signing_block=byte-identical")
PY

BADGING="$($AAPT dump badging "$APK" 2>/dev/null | head -n 1)"
printf '%s\n' "$BADGING" | grep -Fq "package: name='com.smartisanos.music' versionCode='80001' versionName='8.1.0'" \
  || die "package/version metadata changed"
echo "package_version=80001/8.1.0"

"${ROOT_DIR}/tools/r2-apk-signature-boundary-check.sh" "$APK" || true
echo "result=PASS_OFFLINE_APK_ONLY_MUSICPLAYER_DARKMODE_3_RUNTIME_ADAPTER"
echo "report=${REPORT}"
