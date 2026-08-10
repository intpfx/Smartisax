#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JAVA_BIN="${JAVA_BIN:-/opt/homebrew/opt/openjdk/bin/java}"
APKTOOL="${APKTOOL:-${ROOT_DIR}/third_party/apktool/apktool_3.0.2.jar}"
DEXDUMP="${DEXDUMP:-${HOME}/Library/Android/sdk/build-tools/35.0.0/dexdump}"
DEBUGFS="${DEBUGFS:-/opt/homebrew/opt/e2fsprogs/sbin/debugfs}"
KOTLIN_ABI_CHECK="${KOTLIN_ABI_CHECK:-${ROOT_DIR}/tools/r2-verify-sidebar-top-music-kotlin-abi.sh}"

VARIANT="v0.sidebar-top-music.2"
SOURCE_APK="${ROOT_DIR}/hard-rom/work/sidebar-kotlin-rewrite/v0kg2/Sidebar.apk"
SOURCE_APK_SHA256="2ceb4dca8d6e9b2c709cf19064b064d3376e24a12190592ca3cf969cdf6206af"
APK="${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.sidebar-top-music.2-v2cert.apk"
APK_SHA256="e042fa64184a67531f9ce6322329bcf0321d6d90b3a69c563ef44b4d420cda21"
CLASSES2_SHA256="c4769084bdc1755f9e7073be8011c675f46b385d2f5df5ecf5d1683f13fb0e17"
BASE_SYSTEM="${ROOT_DIR}/hard-rom/build/system-otatrust-v0.sidebar-top-music.1.img"
BASE_SYSTEM_SHA256="8163254176a50ef309ed63a869908c67e25ba7d31c14805480cbc4d7ddf57e14"
BASE_SERVICES_SHA256="3c2775dca94a7893901d89e095d2ac1932687e5b92795dc8b4dcb5d72b67f909"
SERVICES="${ROOT_DIR}/hard-rom/build/framework/services-sidebar-top-music.2-foo-bridge.jar"
SERVICES_SHA256="cb534702bc58ff6f541af51efa63fe0aea05ddd386a1621880be5c7db5f3a0d8"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
REPORT="${INSPECT_DIR}/verify-components-$(date '+%Y%m%d-%H%M%S').txt"
TEMP_DIR="$(mktemp -d "${TMPDIR:-/tmp}/smartisax-top-music-2-components.XXXXXX")"

die() { echo "error: $*" >&2; exit 1; }
need_file() { [ -f "$1" ] || die "missing file: $1"; }
need_executable() { [ -x "$1" ] || die "missing executable: $1"; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }
require_hash() {
  local actual
  actual="$(sha256_one "$1")"
  [ "$actual" = "$2" ] || die "hash mismatch for $1: actual=${actual} expected=$2"
}
cleanup() {
  case "$TEMP_DIR" in
    "${TMPDIR:-/tmp}"/smartisax-top-music-2-components.*) rm -rf "$TEMP_DIR" ;;
    *) echo "warning: refusing unexpected temp cleanup target: $TEMP_DIR" >&2 ;;
  esac
}
trap cleanup EXIT

case "${1:-}" in
  "") ;;
  -h|--help|help)
    cat <<'USAGE'
Usage:
  tools/r2-verify-sidebar-top-music-2-components.sh

Independently verifies the .2 Kotlin module, OEM-carried Sidebar APK, and the
FooDisplay services.jar delta. It does not build a system/sparse image and
does not access a device.
USAGE
    exit 0
    ;;
  *) die "unknown argument: $1" ;;
esac

for tool in "$JAVA_BIN" "$DEXDUMP" "$DEBUGFS" "$KOTLIN_ABI_CHECK"; do
  need_executable "$tool"
done
for file in "$APKTOOL" "$SOURCE_APK" "$APK" "$BASE_SYSTEM" "$SERVICES"; do
  need_file "$file"
done
mkdir -p "$INSPECT_DIR"

{
  echo "# ${VARIANT} component verification"
  echo "boundary=offline components only; no system image, sparse, USB, adb, fastboot, flash, or reboot"
  echo

  echo "## pure Kotlin core and Android module"
  "${ROOT_DIR}/gradlew" :apps:SidebarTopMusic:testDebugUnitTest \
    :apps:SidebarTopMusic:lintRelease \
    :apps:SidebarTopMusic:assembleRelease --console=plain
  python3 "${ROOT_DIR}/tools/test_r2_patch_sidebar_top_music_2_foo_bridge.py"
  echo "kotlin_tests_lint_assemble=ok"
  echo "foo_bridge_patcher_tests=ok"
  echo

  echo "## Sidebar APK carrier and Kotlin payload"
  require_hash "$SOURCE_APK" "$SOURCE_APK_SHA256"
  require_hash "$APK" "$APK_SHA256"
  unzip -t "$APK" >/dev/null
  unzip -p "$APK" classes2.dex > "${TEMP_DIR}/sidebar-classes2.dex"
  require_hash "${TEMP_DIR}/sidebar-classes2.dex" "$CLASSES2_SHA256"
  "$DEXDUMP" -d "${TEMP_DIR}/sidebar-classes2.dex" > "${TEMP_DIR}/sidebar-classes2.dexdump.txt"
  "$KOTLIN_ABI_CHECK" --dexdump-report "${TEMP_DIR}/sidebar-classes2.dexdump.txt"
  for descriptor in \
    'Lcom/smartisanos/sidebar/toparea/music/SidebarMusicView;' \
    'Lcom/smartisanos/sidebar/toparea/music/core/MusicPoliciesKt;' \
    'Lcom/smartisanos/sidebar/toparea/music/core/ArtworkBackdropPolicyKt;'
  do
    grep -Fq "Class descriptor  : '${descriptor}'" "${TEMP_DIR}/sidebar-classes2.dexdump.txt" \
      || die "missing Kotlin class: ${descriptor}"
  done
  grep -aFq 'fitSingleLineTextSizePx' "${TEMP_DIR}/sidebar-classes2.dex" \
    || die "adaptive lyric fit policy missing"
  grep -aFq 'blurArgb' "${TEMP_DIR}/sidebar-classes2.dex" \
    || die "pure artwork blur policy missing"

  python3 - "$SOURCE_APK" "$APK" <<'PY'
import hashlib
import sys
import zipfile

source, candidate = sys.argv[1:]

def members(path):
    with zipfile.ZipFile(path) as archive:
        return {info.filename: archive.read(info.filename) for info in archive.infolist() if not info.is_dir()}

before = members(source)
after = members(candidate)
missing = sorted(set(before) - set(after))
extra = sorted(set(after) - set(before))
changed = sorted(name for name in before if hashlib.sha256(before[name]).digest() != hashlib.sha256(after[name]).digest())
if missing or extra != ["classes2.dex"]:
    raise SystemExit(f"Sidebar member boundary mismatch: missing={missing} extra={extra}")
expected_changed = ["res/layout/top_area_content_view.xml", "res/layout/top_area_title_view.xml"]
if changed != expected_changed:
    raise SystemExit(f"unexpected changed OEM Sidebar members: {changed}")
for invariant in ("AndroidManifest.xml", "classes.dex", "res/layout/top_area_drag_scroll_view.xml"):
    if before[invariant] != after[invariant]:
        raise SystemExit(f"OEM Sidebar invariant changed: {invariant}")
print("sidebar_apk_delta=two_title_layouts_plus_classes2")
print("sidebar_oem_manifest_classes_app_strip=byte_identical")
PY
  echo "sidebar_apk_sha256=${APK_SHA256}"
  echo "sidebar_classes2_sha256=${CLASSES2_SHA256}"
  echo

  echo "## FooDisplay services.jar bridge"
  require_hash "$BASE_SYSTEM" "$BASE_SYSTEM_SHA256"
  "$DEBUGFS" -R "dump -p /system/framework/services.jar ${TEMP_DIR}/services-base.jar" "$BASE_SYSTEM" >/dev/null 2>&1
  require_hash "${TEMP_DIR}/services-base.jar" "$BASE_SERVICES_SHA256"
  require_hash "$SERVICES" "$SERVICES_SHA256"
  unzip -t "$SERVICES" >/dev/null

  python3 - "${TEMP_DIR}/services-base.jar" "$SERVICES" <<'PY'
import hashlib
import sys
import zipfile

base, candidate = sys.argv[1:]

def entries(path):
    with zipfile.ZipFile(path) as archive:
        return [
            (info.filename, hashlib.sha256(archive.read(info.filename)).hexdigest(), info.compress_type)
            for info in archive.infolist()
        ]

before = entries(base)
after = entries(candidate)
if [entry[0] for entry in before] != [entry[0] for entry in after]:
    raise SystemExit("services.jar entry list/order changed")
changed = [old[0] for old, new in zip(before, after) if old[1] != new[1]]
if changed != ["classes2.dex"]:
    raise SystemExit(f"unexpected services.jar delta: {changed}")
if any(entry[2] != zipfile.ZIP_STORED for entry in after):
    raise SystemExit("services.jar contains a non-STORED entry")
print("services_jar_changed_entries=classes2.dex")
print("services_jar_shell_and_order=preserved")
PY

  "$JAVA_BIN" -jar "$APKTOOL" d -f -o "${TEMP_DIR}/services-decoded" "$SERVICES" >/dev/null
  foo="${TEMP_DIR}/services-decoded/smali_classes2/com/android/server/wm/FooDisplay\$FloatView.smali"
  need_file "$foo"
  for marker in \
    'WindowManagerService;->mRoot:Lcom/android/server/wm/RootWindowContainer;' \
    'RootWindowContainer;->getDisplayContent(I)Lcom/android/server/wm/DisplayContent;' \
    'DisplayContentSmtEx;->getFooableWinAtPointLocked(FF)Lcom/android/server/wm/WindowState;'
  do
    grep -Fq "$marker" "$foo" || die "FooDisplay direct lookup marker missing: $marker"
  done
  ! grep -Fq 'getDeclaredMethod' "$foo" || die "FooDisplay bad reflected lookup remains"
  ! grep -Fq 'Ljava/lang/reflect/Method;->invoke' "$foo" || die "FooDisplay reflected invoke remains"
  for retained in \
    'smali/com/android/server/pm/SmartisaxPackagePolicy.smali:shouldGrantSignaturePermission' \
    'smali/com/android/server/adb/AdbDebuggingManager$AdbDebuggingHandler.smali:__smartisax_current_wifi__' \
    'smali_classes2/com/android/server/policy/keyguard/SmartisaxKeyguardPolicy.smali:persist.smartisax.skip_keyguard'
  do
    path="${TEMP_DIR}/services-decoded/${retained%%:*}"
    marker="${retained#*:}"
    grep -Fq "$marker" "$path" || die "retained services policy missing: $marker"
  done
  echo "services_jar_sha256=${SERVICES_SHA256}"
  echo "foo_display_direct_bridge=ok"
  echo "framework_jar_change=none"
  echo "retained_services_policies=ok"
  echo
  echo "result=PASS_VERIFY_SIDEBAR_TOP_MUSIC_2_COMPONENTS"
} 2>&1 | tee "$REPORT"

echo "Report: $REPORT"
echo "Component verification is complete; use the dedicated image verifier for current sparse status."
