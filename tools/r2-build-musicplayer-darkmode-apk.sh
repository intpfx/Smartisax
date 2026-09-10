#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JAVA_BIN="${JAVA_BIN:-/opt/homebrew/opt/openjdk/bin/java}"
PYTHON_BIN="${PYTHON_BIN:-python3}"
APKTOOL="${APKTOOL:-${ROOT_DIR}/third_party/apktool/apktool_3.0.2.jar}"
AAPT="${AAPT:-${HOME}/Library/Android/sdk/build-tools/35.0.0/aapt}"
V2_PRESERVER="${V2_PRESERVER:-${ROOT_DIR}/tools/r2-apk-preserve-v2-signing-block.py}"
SIGCHECK="${SIGCHECK:-${ROOT_DIR}/tools/r2-apk-signature-boundary-check.sh}"
RESOURCE_PATCHER="${RESOURCE_PATCHER:-${ROOT_DIR}/tools/r2-musicplayer-darkmode-resources.py}"
RESOURCE_PROFILE="${RESOURCE_PROFILE:-baseline}"

SOURCE_APK="${SOURCE_APK:-${ROOT_DIR}/hard-rom/inspect/musicplayer-darkmode-apk-only/stock/MusicPlayer.apk}"
SOURCE_APK_SHA256="736239dbce69a0eff00633e0b4cbf8b8ab2396dc2037e3f2e91dcc424892a42d"
FRAMEWORK_SOURCE_DIR="${FRAMEWORK_SOURCE_DIR:-${ROOT_DIR}/hard-rom/inspect/v0.26a.1-launcher-entry-hide-v2cert/device-apktool-framework}"
FRAMEWORK_ANDROID="${FRAMEWORK_SOURCE_DIR}/1.apk"
FRAMEWORK_SMARTISAN="${FRAMEWORK_SOURCE_DIR}/2.apk"

VARIANT="${VARIANT:-v0.musicplayer-darkmode.0}"
WORK_DIR="${WORK_DIR:-${ROOT_DIR}/hard-rom/work/musicplayer-darkmode-apk-only}"
RESOURCE_MERGE_MODE="${RESOURCE_MERGE_MODE:-night-members-only}"
FRAMEWORK_DIR="${WORK_DIR}/frameworks"
DECODED_DIR="${WORK_DIR}/decoded-build"
CHECK_DIR="${WORK_DIR}/decoded-check"
REBUILT_APK="${WORK_DIR}/rebuilt.apk"
RAW_APK="${WORK_DIR}/musicplayer-darkmode-stock-shell.apk"
RESOURCE_REPORT="${WORK_DIR}/resource-report.json"
OUT_DIR="${OUT_DIR:-${ROOT_DIR}/hard-rom/build/apk}"
OUT_APK="${OUT_APK:-${OUT_DIR}/com.smartisanos.music-darkmode.0-v2cert.apk}"
REPORT="${REPORT:-${OUT_DIR}/com.smartisanos.music-darkmode.0.manifest.tsv}"
SIG_REPORT="${SIG_REPORT:-${OUT_DIR}/com.smartisanos.music-darkmode.0.signature.txt}"

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-build-musicplayer-darkmode-apk.sh

Build the APK-only Smartisan MusicPlayer night-resource candidate. The script
uses the exact current/stock MusicPlayer 8.1.0 carrier, keeps every dex and the
binary AndroidManifest.xml byte-identical, merges only resources.arsc plus new
night-qualified compiled XML members, and copies the original APK v2 signing
block as the PackageManager certificate carrier.

No ROM image is built and no device is accessed or modified. SOURCE_APK may be
overridden, but its SHA-256 must match the captured physical/stock baseline.
USAGE
}

die() { echo "error: $*" >&2; exit 1; }
need_file() { [ -f "$1" ] || die "missing file: $1"; }
need_executable() { [ -x "$1" ] || die "missing executable: $1"; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }

case "${1:-}" in
  "") ;;
  -h|--help|help) usage; exit 0 ;;
  *) usage >&2; exit 2 ;;
esac

for file in "$SOURCE_APK" "$FRAMEWORK_ANDROID" "$FRAMEWORK_SMARTISAN" "$APKTOOL"; do
  need_file "$file"
done
for executable in "$JAVA_BIN" "$AAPT" "$V2_PRESERVER" "$SIGCHECK" "$RESOURCE_PATCHER"; do
  need_executable "$executable"
done
[ "$(sha256_one "$SOURCE_APK")" = "$SOURCE_APK_SHA256" ] || die "MusicPlayer carrier hash mismatch"

mkdir -p "$OUT_DIR" "$WORK_DIR" "$FRAMEWORK_DIR"
rm -rf "$DECODED_DIR" "$CHECK_DIR"
rm -f "$REBUILT_APK" "$RAW_APK" "$OUT_APK" "$REPORT" "$SIG_REPORT" "$RESOURCE_REPORT"

echo "Installing captured R2 framework tables..."
"$JAVA_BIN" -jar "$APKTOOL" if -p "$FRAMEWORK_DIR" "$FRAMEWORK_ANDROID" >/dev/null
"$JAVA_BIN" -jar "$APKTOOL" if -p "$FRAMEWORK_DIR" "$FRAMEWORK_SMARTISAN" >/dev/null

echo "Decoding exact MusicPlayer carrier..."
"$JAVA_BIN" -jar "$APKTOOL" d -p "$FRAMEWORK_DIR" -f -o "$DECODED_DIR" "$SOURCE_APK" >/dev/null

echo "Generating night-qualified MusicPlayer resources..."
"$PYTHON_BIN" "$RESOURCE_PATCHER" "$DECODED_DIR" --report "$RESOURCE_REPORT" \
  --profile "$RESOURCE_PROFILE" >/dev/null

echo "Rebuilding resource table and night XML members..."
"$JAVA_BIN" -jar "$APKTOOL" b -p "$FRAMEWORK_DIR" -o "$REBUILT_APK" "$DECODED_DIR" >/dev/null
need_file "$REBUILT_APK"

echo "Merging resources into the stock APK shell..."
"$PYTHON_BIN" - "$SOURCE_APK" "$REBUILT_APK" "$RAW_APK" "$RESOURCE_MERGE_MODE" <<'PY'
from __future__ import annotations

import sys
import zipfile
from pathlib import Path

source_path, rebuilt_path, out_path = map(Path, sys.argv[1:4])
merge_mode = sys.argv[4]

def normalized_info(source: zipfile.ZipInfo) -> zipfile.ZipInfo:
    info = zipfile.ZipInfo(source.filename, (2009, 1, 1, 0, 0, 0))
    info.compress_type = source.compress_type
    info.comment = source.comment
    info.extra = source.extra
    info.internal_attr = source.internal_attr
    info.external_attr = source.external_attr
    info.create_system = source.create_system
    info.create_version = source.create_version
    info.extract_version = source.extract_version
    info.flag_bits = source.flag_bits
    return info

with zipfile.ZipFile(rebuilt_path) as rebuilt:
    replacement_names = {"resources.arsc"}
    if merge_mode == "night-members-only":
        replacement_names.update(
            info.filename
            for info in rebuilt.infolist()
            if info.filename.startswith(("res/layout-night/", "res/drawable-night/", "res/color-night/"))
            and not info.is_dir()
        )
    elif merge_mode == "full-resource-tree":
        replacement_names.update(
            info.filename
            for info in rebuilt.infolist()
            if info.filename.startswith("res/") and not info.is_dir()
        )
    else:
        raise SystemExit(f"unsupported resource merge mode: {merge_mode}")
    replacements = {name: (rebuilt.getinfo(name), rebuilt.read(name)) for name in replacement_names}

with zipfile.ZipFile(source_path) as source, zipfile.ZipFile(out_path, "w") as out:
    stock_names = {info.filename for info in source.infolist() if not info.is_dir()}
    for source_info in source.infolist():
        if source_info.is_dir():
            continue
        if source_info.filename in replacements:
            rebuilt_info, data = replacements.pop(source_info.filename)
            info = normalized_info(rebuilt_info)
        elif merge_mode == "full-resource-tree" and source_info.filename.startswith("res/"):
            continue
        else:
            data = source.read(source_info.filename)
            info = source_info
        out.writestr(info, data)
    for name in sorted(replacements):
        info, data = replacements[name]
        if name in stock_names:
            raise SystemExit(f"duplicate replacement member: {name}")
        out.writestr(normalized_info(info), data)
PY

"$PYTHON_BIN" "$V2_PRESERVER" --stock "$SOURCE_APK" --edited "$RAW_APK" --out "$OUT_APK" >/dev/null
unzip -t "$OUT_APK" >/dev/null

"$PYTHON_BIN" - "$SOURCE_APK" "$REBUILT_APK" "$OUT_APK" "$RESOURCE_REPORT" "$RESOURCE_MERGE_MODE" <<'PY'
from __future__ import annotations

import hashlib
import json
import struct
import sys
import zipfile
from pathlib import Path

source_path, rebuilt_path, out_path, resource_report_path = map(Path, sys.argv[1:5])
merge_mode = sys.argv[5]
report = json.loads(resource_report_path.read_text(encoding="utf-8"))

def members(path: Path) -> dict[str, bytes]:
    with zipfile.ZipFile(path) as archive:
        return {info.filename: archive.read(info.filename) for info in archive.infolist() if not info.is_dir()}

def signing_block(path: Path) -> bytes:
    data = path.read_bytes()
    eocd = data.rfind(b"PK\x05\x06")
    if eocd < 0:
        raise SystemExit(f"EOCD missing: {path}")
    cd_offset = struct.unpack_from("<I", data, eocd + 16)[0]
    magic = b"APK Sig Block 42"
    if data[cd_offset - len(magic):cd_offset] != magic:
        raise SystemExit(f"APK signing block missing: {path}")
    size = struct.unpack_from("<Q", data, cd_offset - len(magic) - 8)[0]
    start = cd_offset - size - 8
    return data[start:cd_offset]

before = members(source_path)
rebuilt = members(rebuilt_path)
after = members(out_path)
missing = sorted(set(before) - set(after))
extra = sorted(set(after) - set(before))
changed = sorted(
    name for name in set(before) & set(after)
    if hashlib.sha256(before[name]).digest() != hashlib.sha256(after[name]).digest()
)
if merge_mode == "night-members-only":
    if missing:
        raise SystemExit(f"stock members missing: {missing}")
    if changed != ["resources.arsc"]:
        raise SystemExit(f"unexpected changed stock members: {changed}")
    if not extra or any(not name.startswith(("res/layout-night/", "res/drawable-night/", "res/color-night/")) for name in extra):
        raise SystemExit(f"unexpected extra members: {extra}")
    print(f"changed_stock_members={','.join(changed)}")
    print(f"added_night_members={len(extra)}")
elif merge_mode == "full-resource-tree":
    stock_non_resources = {name for name in before if not name.startswith("res/") and name != "resources.arsc"}
    after_non_resources = {name for name in after if not name.startswith("res/") and name != "resources.arsc"}
    if stock_non_resources != after_non_resources:
        raise SystemExit("non-resource member set changed")
    for name in stock_non_resources:
        if before[name] != after[name]:
            raise SystemExit(f"non-resource carrier member changed: {name}")
    rebuilt_res = {name for name in rebuilt if name.startswith("res/")}
    after_res = {name for name in after if name.startswith("res/")}
    if after_res != rebuilt_res:
        raise SystemExit(
            f"compiled resource path closure mismatch: missing={sorted(rebuilt_res-after_res)} "
            f"extra={sorted(after_res-rebuilt_res)}"
        )
    for name in rebuilt_res:
        if rebuilt[name] != after[name]:
            raise SystemExit(f"compiled resource bytes differ from rebuilt tree: {name}")
    if after["resources.arsc"] != rebuilt["resources.arsc"]:
        raise SystemExit("resources.arsc differs from rebuilt table")
    stock_res = {name for name in before if name.startswith("res/")}
    common_res = stock_res & after_res
    print(f"stock_resource_paths_removed={len(stock_res-after_res)}")
    print(f"rebuilt_resource_paths_added={len(after_res-stock_res)}")
    print(f"common_resource_paths_recompiled={sum(before[name] != after[name] for name in common_res)}")
    print(f"promoted_rebuilt_resource_members={len(after_res)}")
    print("resource_tree_closure=exact")
else:
    raise SystemExit(f"unsupported resource merge mode: {merge_mode}")
for invariant in sorted(name for name in before if name == "AndroidManifest.xml" or (name.startswith("classes") and name.endswith(".dex"))):
    if before[invariant] != after[invariant]:
        raise SystemExit(f"carrier invariant changed: {invariant}")
if signing_block(source_path) != signing_block(out_path):
    raise SystemExit("copied v2 signing block differs from stock")
if report["dex_changed"] or report["manifest_changed"]:
    raise SystemExit("resource report crossed APK-only boundary")
print(f"night_layouts={report['night_layout_count']}")
print("v2_signing_block=byte-identical")
PY

rm -rf "$CHECK_DIR"
"$JAVA_BIN" -jar "$APKTOOL" d -p "$FRAMEWORK_DIR" -f -o "$CHECK_DIR" "$OUT_APK" >/dev/null
"$PYTHON_BIN" - "$CHECK_DIR" <<'PY'
from __future__ import annotations

import sys
import xml.etree.ElementTree as ET
from pathlib import Path

decoded = Path(sys.argv[1])
android = "{http://schemas.android.com/apk/res/android}"
manifest = ET.parse(decoded / "AndroidManifest.xml").getroot()
if manifest.attrib.get("package") != "com.smartisanos.music":
    raise SystemExit("package identity changed")
if manifest.attrib.get(android + "sharedUserId") is not None:
    raise SystemExit("unexpected sharedUserId")

night_colors = decoded / "res/values-night/colors.xml"
night_styles = decoded / "res/values-night/styles.xml"
required = [
    night_colors,
    night_styles,
    decoded / "res/layout-night/a_playback.xml",
    decoded / "res/layout-night/act_title.xml",
    decoded / "res/drawable-night/account_background.xml",
    decoded / "res/drawable-night/listview_selector.xml",
]
missing = [str(path) for path in required if not path.is_file()]
if missing:
    raise SystemExit(f"night resources missing after re-decode: {missing}")

styles = {node.attrib.get("name"): node for node in ET.parse(night_styles).getroot().findall("style")}
for style_name in ("ApplicationTheme", "BaseActivityTheme", "AodioActivityTheme"):
    if style_name not in styles:
        raise SystemExit(f"night style missing: {style_name}")
base = styles["BaseActivityTheme"]
if base.attrib.get("parent") != "@android:style/Theme.DeviceDefault.NoActionBar":
    raise SystemExit("BaseActivityTheme is still light in night resources")
items = {item.attrib.get("name"): (item.text or "").strip() for item in base.findall("item")}
if items.get("android:windowLightStatusBar") != "false":
    raise SystemExit("night status-bar icon policy missing")

playback = ET.parse(decoded / "res/layout-night/a_playback.xml").getroot()
containers = [node for node in playback.iter() if node.attrib.get(android + "id", "").endswith("/fl_album_track_container")]
if len(containers) != 1 or containers[0].attrib.get(android + "background") != "@color/music_dark_surface":
    raise SystemExit("playback night surface was not rewritten")
print("package_identity=preserved")
print("night_resource_redecode=ok")
print("night_theme_parent=dark")
print("playback_surface=dark")
PY

BADGING="$($AAPT dump badging "$OUT_APK" 2>/dev/null | head -n 1)"
printf '%s\n' "$BADGING" | grep -Fq "package: name='com.smartisanos.music' versionCode='80001' versionName='8.1.0'" \
  || die "package/version metadata changed"
echo "package_version=80001/8.1.0"

"$SIGCHECK" "$OUT_APK" > "$SIG_REPORT" || true
grep -q '^apk_sig_block_magic=present$' "$SIG_REPORT" || die "copied APK Sig Block 42 is missing"

{
  printf 'variant\t%s\n' "$VARIANT"
  printf 'source_apk\t%s\t%s\n' "$SOURCE_APK_SHA256" "$SOURCE_APK"
  printf 'output_apk\t%s\t%s\n' "$(sha256_one "$OUT_APK")" "$OUT_APK"
  printf 'resource_report\t%s\t%s\n' "$(sha256_one "$RESOURCE_REPORT")" "$RESOURCE_REPORT"
  printf 'resource_merge_mode\t%s\n' "$RESOURCE_MERGE_MODE"
  printf 'resource_profile\t%s\n' "$RESOURCE_PROFILE"
  if [ "$RESOURCE_MERGE_MODE" = "full-resource-tree" ]; then
    printf 'changed_resource_scope\tresources.arsc plus complete rebuilt res/* tree\n'
    printf 'unchanged_members\tAndroidManifest.xml,classes*.dex,assets/*,lib/*,all non-resource carrier members\n'
  else
    printf 'changed_stock_members\tresources.arsc\n'
    printf 'added_members\tres/layout-night/*,res/drawable-night/*,res/color-night/*\n'
    printf 'unchanged_members\tAndroidManifest.xml,classes*.dex,assets/*,lib/*,all stock binary XML\n'
  fi
  printf 'signature_carrier\tstock APK v2 block copied byte-identically; payload signature intentionally invalid\n'
  printf 'scope\tlocal-library-player-queue-search-settings-common-dialogs\n'
  printf 'known_residuals\tRadioFragment/SearchFragment/SearchTabletFragment/PlaybackSeekBar code-hardcoded colors; OEM status-bar flag; private OEM chrome and untargeted legacy raster icons\n'
  printf 'sparse_image\tnot-built-local-image-cap-preserved\n'
  printf 'flash_gate\toffline-only; MusicPlayer no-op ROM gate and explicit confirmation required\n'
} > "$REPORT"

cat "$REPORT"
echo "Signature report: ${SIG_REPORT}"
echo "Resource report: ${RESOURCE_REPORT}"
echo "APK-only MusicPlayer dark-mode candidate built; no image or device mutation was performed."
