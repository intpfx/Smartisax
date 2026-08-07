#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PYTHON_BIN="${PYTHON_BIN:-python3}"
DEBUGFS="${DEBUGFS:-/opt/homebrew/opt/e2fsprogs/sbin/debugfs}"
DEXDUMP="${DEXDUMP:-${HOME}/Library/Android/sdk/build-tools/35.0.0/dexdump}"
V2_PRESERVER="${V2_PRESERVER:-${ROOT_DIR}/tools/r2-apk-preserve-v2-signing-block.py}"
SIGCHECK="${SIGCHECK:-${ROOT_DIR}/tools/r2-apk-signature-boundary-check.sh}"

SOURCE_SYSTEM_B="${SOURCE_SYSTEM_B:-${ROOT_DIR}/hard-rom/build/system-otatrust-v0.kg2-torch-observer-null-guard.img}"
SOURCE_SYSTEM_B_SHA256="0efd2006a2569e1ddc4350aa18de162dfdb37d56ba3353557a5edb8b6771fffa"
SIDEBAR_IMAGE_PATH="/system/priv-app/Sidebar/Sidebar.apk"

ARTIFACT_TAG="${ARTIFACT_TAG:-sidebar-kotlin-rewrite}"
WORK_DIR="${WORK_DIR:-${ROOT_DIR}/hard-rom/work/${ARTIFACT_TAG}/carrier}"
OUT_DIR="${OUT_DIR:-${ROOT_DIR}/hard-rom/build/apk}"
BASE_APK="${WORK_DIR}/Sidebar-v0.kg2.apk"
RELEASE_APK="${ROOT_DIR}/apps/SidebarRewrite/build/outputs/apk/release/SidebarRewrite-release-unsigned.apk"
RAW_APK="${OUT_DIR}/com.smartisanos.${ARTIFACT_TAG}.apk"
V2_APK="${OUT_DIR}/com.smartisanos.${ARTIFACT_TAG}-v2cert.apk"
REPORT="${OUT_DIR}/com.smartisanos.${ARTIFACT_TAG}.manifest.tsv"
SIG_REPORT="${OUT_DIR}/com.smartisanos.${ARTIFACT_TAG}.signature.txt"

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-build-sidebar-kotlin-rewrite-apk.sh

Build the Kotlin Sidebar dex, transplant only classes.dex into the exact live-
proven v0.kg2 OEM Sidebar carrier, and copy the original APK v2 signing block
back as the system-package certificate carrier. No device access or flashing.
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

need_executable "$DEBUGFS"
need_executable "$DEXDUMP"
need_executable "$V2_PRESERVER"
need_executable "$SIGCHECK"
need_file "$SOURCE_SYSTEM_B"
[ "$(sha256_one "$SOURCE_SYSTEM_B")" = "$SOURCE_SYSTEM_B_SHA256" ] \
  || die "source system_b hash mismatch"

mkdir -p "$WORK_DIR" "$OUT_DIR"
"${ROOT_DIR}/gradlew" :apps:SidebarRewrite:testDebugUnitTest \
  :apps:SidebarRewrite:assembleRelease --console=plain
need_file "$RELEASE_APK"

"$DEBUGFS" -R "dump ${SIDEBAR_IMAGE_PATH} ${BASE_APK}" "$SOURCE_SYSTEM_B" >/dev/null 2>&1
need_file "$BASE_APK"
unzip -t "$BASE_APK" >/dev/null

"$PYTHON_BIN" - "$BASE_APK" "$RELEASE_APK" "$RAW_APK" <<'PY'
from __future__ import annotations

import sys
import zipfile
from pathlib import Path

base_path, release_path, out_path = map(Path, sys.argv[1:])
with zipfile.ZipFile(release_path) as release:
    kotlin_dex = release.read("classes.dex")

with zipfile.ZipFile(base_path) as base, zipfile.ZipFile(out_path, "w") as out:
    for source_info in base.infolist():
        data = kotlin_dex if source_info.filename == "classes.dex" else base.read(source_info.filename)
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
PY

"$PYTHON_BIN" "$V2_PRESERVER" --stock "$BASE_APK" --edited "$RAW_APK" --out "$V2_APK"
unzip -t "$V2_APK" >/dev/null

"$PYTHON_BIN" - "$BASE_APK" "$V2_APK" <<'PY'
from __future__ import annotations

import hashlib
import sys
import zipfile

base, out = sys.argv[1:]

def members(path: str) -> dict[str, bytes]:
    with zipfile.ZipFile(path) as archive:
        return {
            info.filename: archive.read(info.filename)
            for info in archive.infolist()
            if not info.is_dir()
        }

before = members(base)
after = members(out)
if set(before) != set(after):
    raise SystemExit(
        f"member set changed missing={sorted(set(before) - set(after))[:10]} "
        f"extra={sorted(set(after) - set(before))[:10]}"
    )
changed = sorted(
    name for name in before
    if hashlib.sha256(before[name]).digest() != hashlib.sha256(after[name]).digest()
)
if changed != ["classes.dex"]:
    raise SystemExit(f"unexpected changed members: {changed}")
print("changed_members=classes.dex")
print(f"base_classes_sha256={hashlib.sha256(before['classes.dex']).hexdigest()}")
print(f"out_classes_sha256={hashlib.sha256(after['classes.dex']).hexdigest()}")
PY

DEX_FILE="${WORK_DIR}/classes.dex"
unzip -p "$V2_APK" classes.dex > "$DEX_FILE"
"$DEXDUMP" -d "$DEX_FILE" > "${WORK_DIR}/dexdump.txt"

required_classes=(
  'Lcom/smartisanos/sidebar/SidebarApplication;'
  'Lcom/smartisanos/sidebar/SidebarService;'
  'Lcom/smartisanos/sidebar/SidebarBackupAgent;'
  'Lcom/smartisanos/sidebar/DictionaryReceiver;'
  'Lcom/smartisanos/sidebar/comm/BootCompleteReceiver;'
  'Lcom/smartisanos/sidebar/comm/DingDingReceiver;'
  'Lcom/smartisanos/sidebar/toparea/receiver/ShortcutReceiver;'
  'Lcom/smartisanos/sidebar/toparea/receiver/SyncDataReceiver;'
  'Lcom/smartisanos/sidebar/toparea/receiver/PickedContactReceiver;'
  'Lcom/smartisanos/sidebar/toparea/receiver/FlightNumQueryResultReceiver;'
  'Lcom/smartisanos/sidebar/toparea/receiver/KeyguardReceiver;'
  'Lcom/smartisanos/sidebar/toparea/widget/receiver/MmsCardDataReceiver;'
  'Lcom/smartisanos/sidebar/storage/SidebarCallProvider;'
  'Lcom/smartisanos/sidebar/storage/db/SidebarSyncProvider;'
  'Lcom/smartisanos/sidebar/storage/db/IdeaPillsSyncProvider;'
  'Lcom/smartisanos/sidebar/storage/ForceTouchProvider;'
  'Lcom/smartisanos/sidebar/revone/ClipBordActivity;'
  'Lcom/smartisanos/sidebar/setting/SettingActivity;'
  'Lcom/smartisanos/sidebar/setting/RevOneSettingActivity;'
  'Lcom/smartisanos/sidebar/setting/AddContactActivity;'
  'Lcom/smartisanos/sidebar/setting/AddApplicationActivity;'
  'Lcom/smartisanos/sidebar/setting/AddResolveInfoGroupActivtiy;'
  'Lcom/smartisanos/sidebar/setting/ToolsSwitchActivity;'
  'Lcom/smartisanos/sidebar/setting/SectorItemSettingActivity;'
  'Lcom/smartisanos/sidebar/setting/ThumbTriggerAreaOptionsActivity;'
  'Lcom/smartisanos/sidebar/revone/sticky/RecentFileStickyActivity;'
  'Lcom/smartisanos/sidebar/revone/sticky/RecentPhotoStickyActivity;'
  'Lcom/smartisanos/sidebar/revone/sticky/ClipboardStickyActivity;'
  'Lcom/smartisanos/sidebar/revone/sticky/QuickSnippetStickActivity;'
  'Landroid/support/v4/app/CoreComponentFactory;'
  'Lcom/squareup/leakcanary/internal/DisplayLeakActivity;'
)
for descriptor in "${required_classes[@]}"; do
  grep -Fq "Class descriptor  : '${descriptor}'" "${WORK_DIR}/dexdump.txt" \
    || die "missing manifest component class: ${descriptor}"
done

for forbidden in \
  'Lsmartisanos/view/ActivityStackView;' \
  'Lsmartisanos/api/WindowManagerSmt;' \
  'Lsmartisanos/api/LayoutParamsSmt;' \
  'Landroid/view/WindowManagerGlobal;' \
  'Landroid/view/FooDisplayResultInfo;' \
  'Lcom/android/internal/sidebar/ISidebar;' \
  'Lcom/android/internal/sidebar/ISidebarService;' \
  'Lcom/android/internal/sidebar/ILauncher;'
do
  if grep -Fq "Class descriptor  : '${forbidden}'" "${WORK_DIR}/dexdump.txt"; then
    die "compile-only OEM stub leaked into production dex: ${forbidden}"
  fi
done

for reference in \
  'Lsmartisanos/view/ActivityStackView;' \
  'Lsmartisanos/api/WindowManagerSmt;' \
  'Landroid/view/WindowManagerGlobal;' \
  'Landroid/view/FooDisplayResultInfo;' \
  'Lcom/android/internal/sidebar/ISidebarService;'
do
  grep -aFq "$reference" "$DEX_FILE" || die "missing OEM method/class reference: $reference"
done

for compatibility_marker in \
  'enabled_accessibility_services' \
  'AccessibilityServicesChanged' \
  'FrameworkRegistrationPolicy'
do
  grep -aFq "$compatibility_marker" "$DEX_FILE" \
    || die "missing Sidebar .1 compatibility marker: ${compatibility_marker}"
done

if [ "$ARTIFACT_TAG" = "sidebar-kotlin-rewrite.2" ] \
  || [ "$ARTIFACT_TAG" = "sidebar-kotlin-rewrite.3" ] \
  || [ "$ARTIFACT_TAG" = "sidebar-kotlin-rewrite.4" ] \
  || [ "$ARTIFACT_TAG" = "sidebar-kotlin-rewrite.5" ]; then
  for interaction_marker in \
    'SidebarAppStripOrder' \
    'REJECT_LIMIT'
  do
    grep -aFq "$interaction_marker" "$DEX_FILE" \
      || die "missing Sidebar .2 interaction marker: ${interaction_marker}"
  done
fi

if [ "$ARTIFACT_TAG" = "sidebar-kotlin-rewrite.3" ] \
  || [ "$ARTIFACT_TAG" = "sidebar-kotlin-rewrite.4" ] \
  || [ "$ARTIFACT_TAG" = "sidebar-kotlin-rewrite.5" ]; then
  visual_history_marker="recent_history_icon"
  if [ "$ARTIFACT_TAG" = "sidebar-kotlin-rewrite.5" ]; then
    visual_history_marker="onestep_history_normal"
  fi
  for visual_marker in \
    'sidebar_topview_bottom_bg' \
    'task_view_bg' \
    "$visual_history_marker"
  do
    grep -aFq "$visual_marker" "$DEX_FILE" \
      || die "missing Sidebar .3 visual-parity marker: ${visual_marker}"
  done
fi

if [ "$ARTIFACT_TAG" = "sidebar-kotlin-rewrite.4" ] \
  || [ "$ARTIFACT_TAG" = "sidebar-kotlin-rewrite.5" ]; then
  for visual_contract_marker in \
    'side_area_item_width' \
    'side_area_item_height' \
    'task_view_item_margin'
  do
    grep -aFq "$visual_contract_marker" "$DEX_FILE" \
      || die "missing Sidebar .4 visual-contract marker: ${visual_contract_marker}"
  done
fi

if [ "$ARTIFACT_TAG" = "sidebar-kotlin-rewrite.5" ]; then
  for restored_tool_marker in \
    'pin_current_task' \
    'tnt_translate_mode' \
    'showFooDisplay' \
    'FooResultDisplay' \
    'onestep_history_down' \
    'onestep_dict_entry_down'
  do
    grep -aFq "$restored_tool_marker" "$DEX_FILE" \
      || die "missing Sidebar .5 restored-tool marker: ${restored_tool_marker}"
  done
fi

"$SIGCHECK" "$V2_APK" > "$SIG_REPORT"
grep -q 'apk_sig_block_magic=present' "$SIG_REPORT" \
  || die "APK v2 signing block carrier is missing"

{
  printf 'artifact_tag\t%s\n' "$ARTIFACT_TAG"
  printf 'source_system_b\t%s\t%s\n' "$SOURCE_SYSTEM_B_SHA256" "$SOURCE_SYSTEM_B"
  printf 'base_sidebar\t%s\t%s\n' "$(sha256_one "$BASE_APK")" "$BASE_APK"
  printf 'release_apk\t%s\t%s\n' "$(sha256_one "$RELEASE_APK")" "$RELEASE_APK"
  printf 'raw_apk\t%s\t%s\n' "$(sha256_one "$RAW_APK")" "$RAW_APK"
  printf 'v2_apk\t%s\t%s\n' "$(sha256_one "$V2_APK")" "$V2_APK"
  printf 'classes_dex\t%s\t%s\n' "$(sha256_one "$DEX_FILE")" "$DEX_FILE"
  printf 'changed_members\tclasses.dex\n'
  printf 'flash_gate\toffline-only-explicit-confirmation-required\n'
} > "$REPORT"

cat "$REPORT"
