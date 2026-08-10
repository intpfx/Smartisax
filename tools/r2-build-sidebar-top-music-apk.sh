#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JAVA_BIN="${JAVA_BIN:-/opt/homebrew/opt/openjdk/bin/java}"
PYTHON_BIN="${PYTHON_BIN:-python3}"
APKTOOL="${APKTOOL:-${ROOT_DIR}/third_party/apktool/apktool_3.0.2.jar}"
DEXDUMP="${DEXDUMP:-${HOME}/Library/Android/sdk/build-tools/35.0.0/dexdump}"
ANDROID_JAR="${ANDROID_JAR:-${HOME}/Library/Android/sdk/platforms/android-35/android.jar}"
V2_PRESERVER="${V2_PRESERVER:-${ROOT_DIR}/tools/r2-apk-preserve-v2-signing-block.py}"
SIGCHECK="${SIGCHECK:-${ROOT_DIR}/tools/r2-apk-signature-boundary-check.sh}"
KOTLIN_ABI_CHECK="${KOTLIN_ABI_CHECK:-${ROOT_DIR}/tools/r2-verify-sidebar-top-music-kotlin-abi.sh}"

SOURCE_APK="${SOURCE_APK:-${ROOT_DIR}/hard-rom/work/sidebar-kotlin-rewrite/v0kg2/Sidebar.apk}"
SOURCE_APK_SHA256="2ceb4dca8d6e9b2c709cf19064b064d3376e24a12190592ca3cf969cdf6206af"
FRAMEWORK_SOURCE_DIR="${FRAMEWORK_SOURCE_DIR:-${ROOT_DIR}/hard-rom/inspect/v0.26a.1-launcher-entry-hide-v2cert/device-apktool-framework}"
FRAMEWORK_ANDROID="${FRAMEWORK_SOURCE_DIR}/1.apk"
FRAMEWORK_SMARTISAN="${FRAMEWORK_SOURCE_DIR}/2.apk"

VARIANT="${VARIANT:-v0.sidebar-top-music.0}"
APK_ARTIFACT_TAG="${APK_ARTIFACT_TAG:-sidebar-top-music.0}"
WORK_DIR="${WORK_DIR:-${ROOT_DIR}/hard-rom/work/${APK_ARTIFACT_TAG}-apk}"
FRAMEWORK_DIR="${WORK_DIR}/frameworks"
DECODED_DIR="${WORK_DIR}/decoded"
CHECK_DIR="${WORK_DIR}/check"
DEX_DIR="${WORK_DIR}/dex"
OUT_DIR="${OUT_DIR:-${ROOT_DIR}/hard-rom/build/apk}"
AAR="${ROOT_DIR}/apps/SidebarTopMusic/build/outputs/aar/SidebarTopMusic-release.aar"
CLASSES_JAR="${WORK_DIR}/classes.jar"
CLASSES2_DEX="${DEX_DIR}/classes.dex"
REBUILT_APK="${WORK_DIR}/rebuilt.apk"
RAW_APK="${OUT_DIR}/com.smartisanos.${APK_ARTIFACT_TAG}.apk"
V2_APK="${OUT_DIR}/com.smartisanos.${APK_ARTIFACT_TAG}-v2cert.apk"
REPORT="${OUT_DIR}/com.smartisanos.${APK_ARTIFACT_TAG}.manifest.tsv"
SIG_REPORT="${OUT_DIR}/com.smartisanos.${APK_ARTIFACT_TAG}.signature.txt"
DEX_REPORT="${OUT_DIR}/com.smartisanos.${APK_ARTIFACT_TAG}.dexdump.txt"

CONTENT_LAYOUT="res/layout/top_area_content_view.xml"
TITLE_LAYOUT="res/layout/top_area_title_view.xml"
MUSIC_VIEW="com.smartisanos.sidebar.toparea.music.SidebarMusicView"

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-build-sidebar-top-music-apk.sh

Build the APK-only Sidebar top-music candidate selected by VARIANT and
APK_ARTIFACT_TAG. By default this reproduces v0.sidebar-top-music.0. The exact OEM-restored
Sidebar remains the carrier: its AndroidManifest.xml and classes.dex stay byte
identical, two existing title-slot layouts are changed, and the isolated
Kotlin player is appended as classes2.dex. No sparse image is built and no
device is accessed or modified.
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

need_file "$SOURCE_APK"
need_file "$FRAMEWORK_ANDROID"
need_file "$FRAMEWORK_SMARTISAN"
need_file "$APKTOOL"
need_file "$ANDROID_JAR"
need_executable "$JAVA_BIN"
need_executable "$DEXDUMP"
need_executable "$V2_PRESERVER"
need_executable "$SIGCHECK"
need_executable "$KOTLIN_ABI_CHECK"
[ "$(sha256_one "$SOURCE_APK")" = "$SOURCE_APK_SHA256" ] || die "OEM Sidebar carrier hash mismatch"

R8_BUILDER_JAR="$(find "${HOME}/.gradle/caches/modules-2/files-2.1/com.android.tools.build/builder/8.13.2" -type f -name 'builder-8.13.2.jar' -print -quit)"
need_file "$R8_BUILDER_JAR"

mkdir -p "$OUT_DIR" "$WORK_DIR" "$FRAMEWORK_DIR" "$DEX_DIR"
rm -rf "$DECODED_DIR" "$CHECK_DIR"
rm -f "$REBUILT_APK" "$RAW_APK" "$V2_APK" "$REPORT" "$SIG_REPORT" "$DEX_REPORT" "$CLASSES_JAR"
rm -f "${DEX_DIR}/classes.dex"

"${ROOT_DIR}/gradlew" :apps:SidebarTopMusic:testDebugUnitTest \
  :apps:SidebarTopMusic:assembleRelease --console=plain
need_file "$AAR"
unzip -p "$AAR" classes.jar > "$CLASSES_JAR"

echo "Dexing the isolated Kotlin module with AGP 8.13 D8..."
"$JAVA_BIN" -cp "$R8_BUILDER_JAR" com.android.tools.r8.D8 \
  --release \
  --min-api 24 \
  --lib "$ANDROID_JAR" \
  --output "$DEX_DIR" \
  "$CLASSES_JAR"
need_file "$CLASSES2_DEX"
"$DEXDUMP" -d "$CLASSES2_DEX" > "$DEX_REPORT"
"$KOTLIN_ABI_CHECK" --dexdump-report "$DEX_REPORT"

if grep -F "Class descriptor" "$DEX_REPORT" | grep -Fv "Lcom/smartisanos/sidebar/toparea/music/" >/dev/null; then
  grep -F "Class descriptor" "$DEX_REPORT" | grep -Fv "Lcom/smartisanos/sidebar/toparea/music/" >&2
  die "classes2.dex contains a class outside the isolated music namespace"
fi
for marker in \
  'Lcom/smartisanos/sidebar/toparea/music/SidebarMusicView;' \
  'Lcom/smartisanos/sidebar/toparea/music/SmartisanMusicBridge;' \
  'Lcom/smartisanos/sidebar/toparea/music/core/MusicPoliciesKt;' \
  'Lcom/smartisanos/sidebar/toparea/music/core/LrcParserKt;'
do
  grep -Fq "Class descriptor  : '${marker}'" "$DEX_REPORT" || die "missing dex marker: ${marker}"
done

echo "Installing the captured device framework table..."
"$JAVA_BIN" -jar "$APKTOOL" if -p "$FRAMEWORK_DIR" "$FRAMEWORK_ANDROID" >/dev/null
"$JAVA_BIN" -jar "$APKTOOL" if -p "$FRAMEWORK_DIR" "$FRAMEWORK_SMARTISAN" >/dev/null

echo "Decoding the exact OEM-restored Sidebar..."
"$JAVA_BIN" -jar "$APKTOOL" d -p "$FRAMEWORK_DIR" -f -o "$DECODED_DIR" "$SOURCE_APK" >/dev/null

"$PYTHON_BIN" - "${DECODED_DIR}/${CONTENT_LAYOUT}" "${DECODED_DIR}/${TITLE_LAYOUT}" "$MUSIC_VIEW" <<'PY'
from __future__ import annotations

import sys
import xml.etree.ElementTree as ET
from pathlib import Path

content_path = Path(sys.argv[1])
title_path = Path(sys.argv[2])
music_view = sys.argv[3]
ANDROID_NS = "http://schemas.android.com/apk/res/android"
ET.register_namespace("android", ANDROID_NS)
ATTR = lambda name: f"{{{ANDROID_NS}}}{name}"

content_tree = ET.parse(content_path)
content_root = content_tree.getroot()
matches = [
    node for node in content_root
    if node.tag == "include" and node.attrib.get(ATTR("id"), "").endswith("/id_top_area_title_view")
]
if len(matches) != 1:
    raise SystemExit(f"title include match count={len(matches)}")
if matches[0].attrib.get(ATTR("visibility")) != "gone":
    raise SystemExit("OEM title include was not hidden before patch")
matches[0].set(ATTR("visibility"), "visible")
content_tree.write(content_path, encoding="utf-8", xml_declaration=True)

title_tree = ET.parse(title_path)
title_root = title_tree.getroot()
if title_root.tag != "LinearLayout":
    raise SystemExit(f"unexpected OEM title root={title_root.tag}")
if list(title_root):
    raise SystemExit("OEM title slot unexpectedly has children")
if title_root.attrib.get(ATTR("layout_above"), "").split("/")[-1] != "drag_scroll_view_root":
    raise SystemExit("OEM title slot is no longer anchored above app strip")
title_root.tag = music_view
title_root.set(ATTR("background"), "#000000")
title_root.set(ATTR("paddingBottom"), "0dp")
title_root.attrib.pop(ATTR("gravity"), None)
title_root.attrib.pop(ATTR("orientation"), None)
title_tree.write(title_path, encoding="utf-8", xml_declaration=True)

print("title_include=visible")
print(f"title_root={music_view}")
print("app_strip_anchor=preserved")
PY

echo "Compiling the two patched binary XML members..."
"$JAVA_BIN" -jar "$APKTOOL" b -p "$FRAMEWORK_DIR" -o "$REBUILT_APK" "$DECODED_DIR" >/dev/null
need_file "$REBUILT_APK"

echo "Merging two layouts plus classes2.dex into the OEM APK shell..."
"$PYTHON_BIN" - "$SOURCE_APK" "$REBUILT_APK" "$CLASSES2_DEX" "$RAW_APK" "$CONTENT_LAYOUT" "$TITLE_LAYOUT" <<'PY'
from __future__ import annotations

import sys
import zipfile
from pathlib import Path

source_path, rebuilt_path, dex_path, out_path = map(Path, sys.argv[1:5])
content_layout, title_layout = sys.argv[5:7]

with zipfile.ZipFile(rebuilt_path) as rebuilt:
    replacements = {
        content_layout: rebuilt.read(content_layout),
        title_layout: rebuilt.read(title_layout),
    }

with zipfile.ZipFile(source_path) as source, zipfile.ZipFile(out_path, "w") as out:
    for source_info in source.infolist():
        data = replacements.get(source_info.filename, source.read(source_info.filename))
        info = zipfile.ZipInfo(source_info.filename, source_info.date_time)
        info.compress_type = source_info.compress_type
        info.comment = source_info.comment
        info.extra = source_info.extra
        info.internal_attr = source_info.internal_attr
        info.external_attr = source_info.external_attr
        info.create_system = source_info.create_system
        info.create_version = source_info.create_version
        info.extract_version = source_info.extract_version
        info.flag_bits = source_info.flag_bits
        out.writestr(info, data)
    dex_info = zipfile.ZipInfo("classes2.dex", (2009, 1, 1, 0, 0, 0))
    dex_info.compress_type = zipfile.ZIP_DEFLATED
    dex_info.external_attr = 0o644 << 16
    out.writestr(dex_info, dex_path.read_bytes())
PY

"$PYTHON_BIN" "$V2_PRESERVER" --stock "$SOURCE_APK" --edited "$RAW_APK" --out "$V2_APK" >/dev/null
unzip -t "$V2_APK" >/dev/null

"$PYTHON_BIN" - "$SOURCE_APK" "$V2_APK" "$CONTENT_LAYOUT" "$TITLE_LAYOUT" <<'PY'
from __future__ import annotations

import hashlib
import sys
import zipfile

source, out, content_layout, title_layout = sys.argv[1:]

def members(path: str) -> dict[str, bytes]:
    with zipfile.ZipFile(path) as archive:
        return {info.filename: archive.read(info.filename) for info in archive.infolist() if not info.is_dir()}

before = members(source)
after = members(out)
missing = sorted(set(before) - set(after))
extra = sorted(set(after) - set(before))
if missing or extra != ["classes2.dex"]:
    raise SystemExit(f"member set mismatch missing={missing} extra={extra}")
changed = sorted(
    name for name in before
    if hashlib.sha256(before[name]).digest() != hashlib.sha256(after[name]).digest()
)
expected = sorted([content_layout, title_layout])
if changed != expected:
    raise SystemExit(f"unexpected changed OEM members: {changed}")
for invariant in ("AndroidManifest.xml", "classes.dex", "res/layout/top_area_drag_scroll_view.xml"):
    if before[invariant] != after[invariant]:
        raise SystemExit(f"carrier invariant changed: {invariant}")
print(f"changed_oem_members={','.join(changed)}")
print("added_members=classes2.dex")
print(f"manifest_sha256={hashlib.sha256(after['AndroidManifest.xml']).hexdigest()}")
print(f"classes_sha256={hashlib.sha256(after['classes.dex']).hexdigest()}")
print(f"classes2_sha256={hashlib.sha256(after['classes2.dex']).hexdigest()}")
PY

rm -rf "$CHECK_DIR"
"$JAVA_BIN" -jar "$APKTOOL" d -p "$FRAMEWORK_DIR" -f -o "$CHECK_DIR" "$V2_APK" >/dev/null
"$PYTHON_BIN" - "${CHECK_DIR}/AndroidManifest.xml" "${CHECK_DIR}/${CONTENT_LAYOUT}" "${CHECK_DIR}/${TITLE_LAYOUT}" "$MUSIC_VIEW" <<'PY'
from __future__ import annotations

import sys
import xml.etree.ElementTree as ET

manifest_path, content_path, title_path, music_view = sys.argv[1:]
ANDROID_NS = "http://schemas.android.com/apk/res/android"
ATTR = lambda name: f"{{{ANDROID_NS}}}{name}"

manifest = ET.parse(manifest_path).getroot()
if manifest.attrib.get("package") != "com.smartisanos.sidebar":
    raise SystemExit("package identity changed")
if manifest.attrib.get(ATTR("sharedUserId")) != "android.uid.system":
    raise SystemExit("shared UID changed")

content = ET.parse(content_path).getroot()
title_includes = [
    node for node in content
    if node.tag == "include" and node.attrib.get(ATTR("id"), "").endswith("/id_top_area_title_view")
]
if len(title_includes) != 1 or title_includes[0].attrib.get(ATTR("visibility")) != "visible":
    raise SystemExit("music title include is not visible")

title = ET.parse(title_path).getroot()
if title.tag != music_view:
    raise SystemExit(f"music view root mismatch: {title.tag}")
if title.attrib.get(ATTR("layout_above"), "").split("/")[-1] != "drag_scroll_view_root":
    raise SystemExit("music view crossed the app-strip geometry boundary")
if list(title):
    raise SystemExit("music title root unexpectedly has child views")

print("package_identity=preserved")
print("shared_uid=preserved")
print("music_view_mount=ok")
print("app_strip_boundary=preserved")
PY

"$SIGCHECK" "$V2_APK" > "$SIG_REPORT"
grep -q '^apk_sig_block_magic=present$' "$SIG_REPORT" || die "copied APK Sig Block 42 is missing"
grep -q '^keytool_status=1$' "$SIG_REPORT" || die "unexpected signature digest-boundary status"

{
  printf 'variant\t%s\n' "$VARIANT"
  printf 'source_sidebar\t%s\t%s\n' "$SOURCE_APK_SHA256" "$SOURCE_APK"
  printf 'aar\t%s\t%s\n' "$(sha256_one "$AAR")" "$AAR"
  printf 'classes2_dex\t%s\t%s\n' "$(sha256_one "$CLASSES2_DEX")" "$CLASSES2_DEX"
  printf 'raw_apk\t%s\t%s\n' "$(sha256_one "$RAW_APK")" "$RAW_APK"
  printf 'v2_apk\t%s\t%s\n' "$(sha256_one "$V2_APK")" "$V2_APK"
  printf 'changed_oem_members\t%s,%s\n' "$CONTENT_LAYOUT" "$TITLE_LAYOUT"
  printf 'added_members\tclasses2.dex\n'
  printf 'unchanged_members\tAndroidManifest.xml,classes.dex,res/layout/top_area_drag_scroll_view.xml\n'
  printf 'sparse_image\tnot-built-local-image-cap-preserved\n'
  printf 'flash_gate\toffline-only-explicit-confirmation-required\n'
} > "$REPORT"

cat "$REPORT"
echo "Signature report: ${SIG_REPORT}"
echo "Dex report: ${DEX_REPORT}"
echo "APK-only candidate built; no sparse image or device mutation was performed."
