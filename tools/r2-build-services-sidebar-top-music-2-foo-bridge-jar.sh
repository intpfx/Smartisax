#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

VARIANT="${VARIANT:-v0.sidebar-top-music.2}"
JAVA_BIN="${JAVA_BIN:-/opt/homebrew/opt/openjdk/bin/java}"
APKTOOL="${APKTOOL:-${ROOT_DIR}/third_party/apktool/apktool_3.0.2.jar}"
ZIPALIGN="${ZIPALIGN:-${ROOT_DIR}/third_party/android-sdk/build-tools/35.0.1/zipalign}"
DEBUGFS="${DEBUGFS:-/opt/homebrew/opt/e2fsprogs/sbin/debugfs}"
PATCHER="${PATCHER:-${ROOT_DIR}/tools/r2_patch_sidebar_top_music_2_foo_bridge.py}"

BASE_SYSTEM_IMAGE="${BASE_SYSTEM_IMAGE:-${ROOT_DIR}/hard-rom/build/system-otatrust-v0.sidebar-top-music.1.img}"
BASE_SYSTEM_IMAGE_SHA256="8163254176a50ef309ed63a869908c67e25ba7d31c14805480cbc4d7ddf57e14"
BASE_SERVICES_SHA256="3c2775dca94a7893901d89e095d2ac1932687e5b92795dc8b4dcb5d72b67f909"
SERVICES_PATH="/system/framework/services.jar"

WORK_DIR="${WORK_DIR:-${ROOT_DIR}/hard-rom/work/${VARIANT}/services-foo-bridge}"
OUT_DIR="${OUT_DIR:-${ROOT_DIR}/hard-rom/build/framework}"
INSPECT_DIR="${INSPECT_DIR:-${ROOT_DIR}/hard-rom/inspect/${VARIANT}}"
BASE_SERVICES="${WORK_DIR}/services-sidebar-top-music.1-base.jar"
DECODED_DIR="${WORK_DIR}/decoded"
VERIFY_DECODED_DIR="${WORK_DIR}/verify-decoded"
REBUILT_JAR="${WORK_DIR}/services-apktool-foo-bridge.jar"
MERGED_JAR="${WORK_DIR}/services-foo-bridge-base-shell-dex.jar"
OUT_JAR="${OUT_JAR:-${OUT_DIR}/services-sidebar-top-music.2-foo-bridge.jar}"
REPORT="${INSPECT_DIR}/services-foo-bridge-report.txt"
FOO_RELATIVE="smali_classes2/com/android/server/wm/FooDisplay\$FloatView.smali"

die() { echo "error: $*" >&2; exit 1; }
need_file() { [ -f "$1" ] || die "missing file: $1"; }
need_executable() { [ -x "$1" ] || die "missing executable: $1"; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }

case "${1:-}" in
  "") ;;
  -h|--help|help)
    cat <<'USAGE'
Usage:
  tools/r2-build-services-sidebar-top-music-2-foo-bridge-jar.sh

Build the offline v0.sidebar-top-music.2 services.jar candidate. The builder
dumps the exact services.jar from the retained .1 system image, replaces only
FooDisplay$FloatView's broken reflected window lookup with the existing
display-aware DisplayContentSmtEx path, rebuilds classes2.dex, and preserves
the .1 jar shell and all other entries. No sparse image or device is modified.
USAGE
    exit 0
    ;;
  *) die "unknown argument: $1" ;;
esac

need_file "$BASE_SYSTEM_IMAGE"
need_file "$APKTOOL"
need_executable "$JAVA_BIN"
need_executable "$ZIPALIGN"
need_executable "$DEBUGFS"
need_executable "$PATCHER"

[ "$(sha256_one "$BASE_SYSTEM_IMAGE")" = "$BASE_SYSTEM_IMAGE_SHA256" ] \
  || die "base .1 system image hash mismatch"

rm -rf "$WORK_DIR"
mkdir -p "$WORK_DIR" "$OUT_DIR" "$INSPECT_DIR"
rm -f "$OUT_JAR" "$REPORT"

echo "Dumping exact .1 services.jar from retained system image..."
"$DEBUGFS" -R "dump -p ${SERVICES_PATH} ${BASE_SERVICES}" "$BASE_SYSTEM_IMAGE" >/dev/null 2>&1
need_file "$BASE_SERVICES"
[ "$(sha256_one "$BASE_SERVICES")" = "$BASE_SERVICES_SHA256" ] \
  || die "base .1 services.jar hash mismatch"
unzip -t "$BASE_SERVICES" >/dev/null

echo "Decoding .1 services.jar and patching FooDisplay direct lookup..."
"$JAVA_BIN" -jar "$APKTOOL" d -f -o "$DECODED_DIR" "$BASE_SERVICES" >/dev/null
need_file "${DECODED_DIR}/${FOO_RELATIVE}"
"$PATCHER" "${DECODED_DIR}/${FOO_RELATIVE}"

echo "Rebuilding services.jar..."
"$JAVA_BIN" -jar "$APKTOOL" b -f -o "$REBUILT_JAR" "$DECODED_DIR" >/dev/null

echo "Merging rebuilt dex into the exact .1 services.jar shell..."
python3 - "$BASE_SERVICES" "$REBUILT_JAR" "$MERGED_JAR" <<'PY'
import sys
import zipfile
from pathlib import Path

base, rebuilt, output = map(Path, sys.argv[1:4])
dex_entries = {"classes2.dex"}

with zipfile.ZipFile(base, "r") as base_zip, zipfile.ZipFile(rebuilt, "r") as rebuilt_zip:
    base_infos = base_zip.infolist()
    rebuilt_names = set(rebuilt_zip.namelist())
    missing = sorted(dex_entries - rebuilt_names)
    if missing:
        raise SystemExit(f"rebuilt jar missing dex entries: {missing}")
    with zipfile.ZipFile(output, "w") as output_zip:
        for info in base_infos:
            data = rebuilt_zip.read(info.filename) if info.filename in dex_entries else base_zip.read(info.filename)
            copied = zipfile.ZipInfo(info.filename, info.date_time)
            copied.comment = info.comment
            copied.extra = info.extra
            copied.internal_attr = info.internal_attr
            copied.external_attr = info.external_attr
            copied.create_system = info.create_system
            copied.compress_type = zipfile.ZIP_STORED
            output_zip.writestr(copied, data)

with zipfile.ZipFile(output, "r") as output_zip:
    if [info.filename for info in output_zip.infolist()] != [info.filename for info in base_infos]:
        raise SystemExit("merged jar entry order does not match .1 shell")
PY

"$ZIPALIGN" -f -p 4 "$MERGED_JAR" "$OUT_JAR" >/dev/null
unzip -t "$OUT_JAR" >/dev/null
"$ZIPALIGN" -c -p 4 "$OUT_JAR" >/dev/null

echo "Decoding final services.jar for semantic verification..."
"$JAVA_BIN" -jar "$APKTOOL" d -f -o "$VERIFY_DECODED_DIR" "$OUT_JAR" >/dev/null

python3 - "$BASE_SERVICES" "$OUT_JAR" "$VERIFY_DECODED_DIR" "$REPORT" "$VARIANT" <<'PY'
import hashlib
import sys
import zipfile
from pathlib import Path

base, output, decoded, report = map(Path, sys.argv[1:5])
variant = sys.argv[5]

def file_sha(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()

def entry_map(path: Path):
    with zipfile.ZipFile(path, "r") as archive:
        return {
            info.filename: {
                "sha256": hashlib.sha256(archive.read(info.filename)).hexdigest(),
                "compress_type": info.compress_type,
            }
            for info in archive.infolist()
        }

def find_one(relative_tail: str) -> Path:
    matches = [path for path in decoded.rglob(Path(relative_tail).name) if str(path).endswith(relative_tail)]
    if len(matches) != 1:
        raise SystemExit(f"expected one {relative_tail}, found {len(matches)}")
    return matches[0]

base_entries = entry_map(base)
output_entries = entry_map(output)
if list(base_entries) != list(output_entries):
    raise SystemExit("services.jar entry list or order changed")
changed = [name for name in base_entries if base_entries[name]["sha256"] != output_entries[name]["sha256"]]
if changed != ["classes2.dex"]:
    raise SystemExit(f"unexpected changed entries: {changed}")
for name, metadata in output_entries.items():
    if metadata["compress_type"] != zipfile.ZIP_STORED:
        raise SystemExit(f"services.jar entry is not STORED: {name}")

foo = find_one("com/android/server/wm/FooDisplay$FloatView.smali")
foo_text = foo.read_text(encoding="utf-8")
required_foo = [
    "WindowManagerService;->mRoot:Lcom/android/server/wm/RootWindowContainer;",
    "RootWindowContainer;->getDisplayContent(I)Lcom/android/server/wm/DisplayContent;",
    "DisplayContent;->getSmtEx()Lcom/android/server/wm/DisplayContentSmtEx;",
    "DisplayContentSmtEx;->getFooableWinAtPointLocked(FF)Lcom/android/server/wm/WindowState;",
]
for marker in required_foo:
    if marker not in foo_text:
        raise SystemExit(f"FooDisplay direct lookup marker missing: {marker}")
for forbidden in ("getDeclaredMethod", "Ljava/lang/reflect/Method;->invoke"):
    if forbidden in foo_text:
        raise SystemExit(f"FooDisplay broken reflection remains: {forbidden}")

retained_checks = [
    ("com/android/server/pm/SmartisaxPackagePolicy.smali", "shouldBypassPackageCache"),
    ("com/android/server/pm/SmartisaxPackagePolicy.smali", "shouldGrantSignaturePermission"),
    ("com/android/server/adb/AdbDebuggingManager$AdbDebuggingHandler.smali", "__smartisax_current_wifi__"),
    ("com/android/server/policy/keyguard/SmartisaxKeyguardPolicy.smali", "persist.smartisax.skip_keyguard"),
]
for relative_tail, marker in retained_checks:
    path = find_one(relative_tail)
    if marker not in path.read_text(encoding="utf-8"):
        raise SystemExit(f"retained policy marker missing: {marker}")

report.parent.mkdir(parents=True, exist_ok=True)
report.write_text(
    "\n".join(
        [
            f"variant={variant}",
            f"base_services={base}",
            f"base_services_sha256={file_sha(base)}",
            f"out_services={output}",
            f"out_services_sha256={file_sha(output)}",
            "changed_entries=classes2.dex",
            "all_entries_stored=true",
            "manifest_retained=true",
            "foo_display_reflection_removed=true",
            "foo_display_display_aware_direct_lookup=true",
            "framework_jar_change=none",
            "retained_smartisax_policies=package_cache,signature_permission,current_wifi,keyguard_property",
            "result=PASS_BUILD_SERVICES_SIDEBAR_TOP_MUSIC_2_FOO_BRIDGE",
            "",
        ]
    ),
    encoding="utf-8",
)
PY

cat "$REPORT"
echo "Built: $OUT_JAR"
echo "Report: $REPORT"
echo "services.jar-only candidate built; no sparse image or device mutation was performed."
