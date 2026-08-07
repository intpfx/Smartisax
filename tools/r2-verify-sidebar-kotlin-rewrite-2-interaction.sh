#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SERIAL="${SERIAL:-REDACTED_DEVICE_SERIAL}"
EXPECTED_APK_SHA256="0d6566217c3d74239131e6844811d757827662ea917f221d93b1f9a3a49fd503"
APPS_DB="/data/user_de/0/com.smartisanos.sidebar/databases/apps"

usage() {
  cat <<'USAGE'
Usage: tools/r2-verify-sidebar-kotlin-rewrite-2-interaction.sh --read-only

Captures the completed manual .2 interaction gate without injecting input or
writing device state. It verifies the live package/process/windows, records
entry/exit modes from logcat, and copies the Sidebar apps DB read-only for a
local SQLite order/integrity check.
USAGE
}

die() { echo "error: $*" >&2; exit 1; }

[ "${1:-}" = "--read-only" ] || {
  usage >&2
  exit 2
}
[ "$#" -eq 1 ] || die "unexpected arguments"

command -v adb >/dev/null || die "adb is unavailable"
command -v sqlite3 >/dev/null || die "sqlite3 is unavailable"
adb -s "$SERIAL" get-state 2>/dev/null | grep -qx device \
  || die "device ${SERIAL} is not online"

interaction_db_tmp="$(mktemp -t sidebar-apps-interaction.XXXXXX)"
trap 'rm -f "$interaction_db_tmp"' EXIT

boot_completed="$(adb -s "$SERIAL" shell getprop sys.boot_completed | tr -d '\r')"
slot="$(adb -s "$SERIAL" shell getprop ro.boot.slot_suffix | tr -d '\r')"
sidebar_pid="$(adb -s "$SERIAL" shell pidof com.smartisanos.sidebar | tr -d '\r')"
sidebar_apk_path="$(adb -s "$SERIAL" shell pm path com.smartisanos.sidebar | tr -d '\r' | sed -n 's/^package://p' | head -1)"
sidebar_apk_sha256="$(${ROOT_DIR}/tools/r2-root.sh cmd "sha256sum '${sidebar_apk_path}'" | awk '{print $1}')"

side_bar_mode="$(adb -s "$SERIAL" shell settings get global side_bar_mode | tr -d '\r')"
side_bar_zoom_type="$(adb -s "$SERIAL" shell settings get global side_bar_zoom_type | tr -d '\r')"
sidebar_switch_status="$(adb -s "$SERIAL" shell settings get global sidebar_switch_status | tr -d '\r')"
physical_size="$(adb -s "$SERIAL" shell wm size | tr -d '\r' | sed -n 's/^Physical size: //p' | head -1)"
physical_width="${physical_size%x*}"
physical_height="${physical_size#*x}"

window_dump="$(adb -s "$SERIAL" shell dumpsys window windows | tr -d '\r')"
sidebar_top_visible_count="$(grep -A35 -m1 'Window{.*sidebar_top_area}' <<<"$window_dump" | grep -c 'isVisible=true' || true)"
sidebar_side_visible_count="$(grep -A35 -m1 'Window{.*sidebar_side_area_layout}' <<<"$window_dump" | grep -c 'isVisible=true' || true)"
keyguard_showing_count="$(grep -c 'isKeyguardShowing=true' <<<"$window_dump" || true)"

sidebar_log="$(adb -s "$SERIAL" logcat -b main -b system -d -v threadtime 2>/dev/null || true)"
sidebar_events="$(adb -s "$SERIAL" logcat -b events -d -v brief 2>/dev/null || true)"
right_entry_count="$(printf '%s\n' "$sidebar_log" | grep -Ec 'setMagnificationSpecSmt:.*<type:2scale' || true)"
left_entry_count="$(printf '%s\n' "$sidebar_log" | grep -Ec 'setMagnificationSpecSmt:.*<type:1scale' || true)"
exit_count="$(printf '%s\n' "$sidebar_log" | grep -Ec 'setMagnificationSpecSmt:.*<type:-1scale' || true)"
left_reason_100_count="$(printf '%s\n' "$sidebar_log" | grep -Ec 'SidebarHelper:.*requestZoomWithCheck : mode-1 reason-100' || true)"
left_spec_line="$(printf '%s\n' "$sidebar_log" | grep -E 'setMagnificationSpecSmt:.*<type:1scale' | tail -1 || true)"
left_scale_x="$(sed -n 's/.*type:1scaleX:\([^,]*\),scaleY:.*/\1/p' <<<"$left_spec_line")"
left_scale_y="$(sed -n 's/.*scaleY:\([^,]*\),offsetX:.*/\1/p' <<<"$left_spec_line")"
left_offset_x="$(sed -n 's/.*offsetX:\([^,]*\),offsetY:.*/\1/p' <<<"$left_spec_line")"
left_offset_y="$(sed -n 's/.*offsetY:\([^,]*\),anim:.*/\1/p' <<<"$left_spec_line")"
left_crop_width="$(sed -n 's/.*cropRect:Rect(0, 0 - \([0-9]*\), [0-9]*).*/\1/p' <<<"$left_spec_line")"
left_crop_height="$(sed -n 's/.*cropRect:Rect(0, 0 - [0-9]*, \([0-9]*\)).*/\1/p' <<<"$left_spec_line")"
left_scaled_width=""
left_scaled_height=""
left_sidebar_width=""
left_geometry_match=0
if [ -n "$left_scale_x" ] && [ -n "$left_scale_y" ] &&
   [ -n "$left_offset_x" ] && [ -n "$left_offset_y" ] &&
   [ -n "$physical_width" ] && [ -n "$physical_height" ]; then
  left_scaled_width="$(awk -v width="$physical_width" -v scale="$left_scale_x" 'BEGIN { printf "%.0f", width * scale }')"
  left_scaled_height="$(awk -v height="$physical_height" -v scale="$left_scale_y" 'BEGIN { printf "%.0f", height * scale }')"
  left_sidebar_width="$(awk -v width="$physical_width" -v scaled="$left_scaled_width" 'BEGIN { printf "%.0f", width - scaled }')"
  if awk \
    -v width="$physical_width" \
    -v height="$physical_height" \
    -v scale_x="$left_scale_x" \
    -v scale_y="$left_scale_y" \
    -v offset_x="$left_offset_x" \
    -v offset_y="$left_offset_y" \
    -v crop_width="$left_crop_width" \
    -v crop_height="$left_crop_height" \
    'function abs(value) { return value < 0 ? -value : value }
     BEGIN {
       right = offset_x + (width * scale_x)
       bottom = offset_y + (height * scale_y)
       ok = scale_x > 0 && scale_x < 1 &&
            abs(scale_x - scale_y) < 0.0001 &&
            offset_x > 0 && offset_y > 0 &&
            abs(right - width) < 1 && abs(bottom - height) < 1 &&
            crop_width == width && crop_height == height
       exit(ok ? 0 : 1)
     }'; then
    left_geometry_match=1
  fi
fi
sidebar_content_block="$(grep -A8 -m1 'Window{.*sidebar_content_area}' <<<"$window_dump" || true)"
sidebar_content_attrs="$(printf '%s\n' "$sidebar_content_block" | grep -m1 'mAttrs=' | sed 's/^[[:space:]]*//' || true)"
left_content_window_match=0
if [ -n "$left_scaled_width" ] && [ -n "$left_scaled_height" ] &&
   grep -Eq "mAttrs=.*\\(${left_scaled_width}x${left_scaled_height}\\) gr=BOTTOM RIGHT" <<<"$sidebar_content_attrs"; then
  left_content_window_match=1
fi
sidebar_crash_count="$(printf '%s\n' "$sidebar_events" | grep -Eic 'am_(crash|anr).*com\.smartisanos\.sidebar' || true)"
sidebar_abi_error_count="$(printf '%s\n' "$sidebar_log" | grep -Ei '(SidebarKotlin|tisanos\.sideba|system_server)' | grep -Eic 'NoSuchMethodError|AbstractMethodError|UnsatisfiedLinkError|VerifyError' || true)"

${ROOT_DIR}/tools/r2-root.sh cmd "base64 '${APPS_DB}'" | base64 -D > "$interaction_db_tmp"
db_integrity="$(sqlite3 "$interaction_db_tmp" 'pragma integrity_check;')"
active_count="$(sqlite3 "$interaction_db_tmp" 'select count(*) from apps where deleted=0;')"
weight_min="$(sqlite3 "$interaction_db_tmp" 'select min(weight) from apps where deleted=0;')"
weight_max="$(sqlite3 "$interaction_db_tmp" 'select max(weight) from apps where deleted=0;')"
distinct_weights="$(sqlite3 "$interaction_db_tmp" 'select count(distinct weight) from apps where deleted=0;')"
dirty_rows="$(sqlite3 "$interaction_db_tmp" 'select count(*) from apps where deleted=0 and dirty!=0;')"
active_order="$(sqlite3 "$interaction_db_tmp" "select group_concat(packagename,'>') from (select packagename from apps where deleted=0 order by weight desc,_id asc);")"
baseline_order='me.bmax.apatch>com.smartisanos.filemanager>com.smartisanos.security>com.smartisanos.music>com.android.mms>com.android.settings>com.android.gallery3d>com.android.contacts>com.android.browser>com.android.camera2>com.smartisanos.clock>com.android.calendar>com.smartisanos.weather>com.smartisanos.calculator'

echo "# v0.sidebar-kotlin-rewrite.2 manual interaction read-only verification"
echo "timestamp=$(date '+%Y-%m-%d %H:%M:%S')"
echo "boundary=no input, settings write, process restart, reboot, flash, erase, or device DB write"
echo "serial=${SERIAL}"
echo "boot_completed=${boot_completed}"
echo "slot=${slot}"
echo "sidebar_pid=${sidebar_pid}"
echo "sidebar_apk_path=${sidebar_apk_path}"
echo "sidebar_apk_sha256=${sidebar_apk_sha256}"
echo "side_bar_mode=${side_bar_mode}"
echo "side_bar_zoom_type=${side_bar_zoom_type}"
echo "sidebar_switch_status=${sidebar_switch_status}"
echo "physical_size=${physical_size}"
echo "sidebar_top_visible_count=${sidebar_top_visible_count}"
echo "sidebar_side_visible_count=${sidebar_side_visible_count}"
echo "keyguard_showing_count=${keyguard_showing_count}"
echo "right_entry_count=${right_entry_count}"
echo "left_entry_count=${left_entry_count}"
echo "exit_count=${exit_count}"
echo "left_reason_100_count=${left_reason_100_count}"
echo "left_scale_x=${left_scale_x}"
echo "left_scale_y=${left_scale_y}"
echo "left_offset_x=${left_offset_x}"
echo "left_offset_y=${left_offset_y}"
echo "left_crop=${left_crop_width}x${left_crop_height}"
echo "left_scaled_content=${left_scaled_width}x${left_scaled_height}"
echo "left_sidebar_width=${left_sidebar_width}"
echo "left_geometry_match=${left_geometry_match}"
echo "left_content_window_match=${left_content_window_match}"
echo "sidebar_content_attrs=${sidebar_content_attrs}"
echo "sidebar_crash_or_anr_count=${sidebar_crash_count}"
echo "sidebar_abi_error_count=${sidebar_abi_error_count}"
echo "db_integrity=${db_integrity}"
echo "active_count=${active_count}"
echo "weight_min=${weight_min}"
echo "weight_max=${weight_max}"
echo "distinct_weights=${distinct_weights}"
echo "dirty_rows=${dirty_rows}"
echo "baseline_order=${baseline_order}"
echo "active_order=${active_order}"

[ "$boot_completed" = "1" ] || die "boot is incomplete"
[ "$slot" = "_b" ] || die "device is not on B"
[ -n "$sidebar_pid" ] || die "Sidebar process is absent"
[ "$sidebar_apk_sha256" = "$EXPECTED_APK_SHA256" ] || die "Sidebar APK hash mismatch"
[ "$side_bar_mode" = "1" ] || die "One Step is disabled"
[ "$side_bar_zoom_type" = "1" ] || die "final One Step mode is not left/type 1"
[ "$sidebar_switch_status" = "1" ] || die "One Step is not open after re-entry"
[ "$sidebar_top_visible_count" -ge 1 ] || die "top window is not visible"
[ "$sidebar_side_visible_count" -ge 1 ] || die "side window is not visible"
[ "$keyguard_showing_count" -eq 0 ] || die "keyguard is showing"
[ "$right_entry_count" -ge 1 ] || die "right/type-2 entry is absent"
[ "$left_entry_count" -ge 1 ] || die "left/type-1 entry is absent"
[ "$exit_count" -ge 1 ] || die "exit marker is absent"
[ "$left_reason_100_count" -ge 1 ] || die "framework left-corner gesture reason-100 entry is absent"
[ "$left_geometry_match" -eq 1 ] || die "left magnification geometry is not bottom-right aligned"
[ "$left_content_window_match" -eq 1 ] || die "left content window geometry/gravity mismatch"
[ "$sidebar_crash_count" -eq 0 ] || die "Sidebar crash/ANR marker found"
[ "$sidebar_abi_error_count" -eq 0 ] || die "Sidebar ABI marker found"
[ "$db_integrity" = "ok" ] || die "apps DB integrity failed"
[ "$active_count" -eq 14 ] || die "unexpected active app count"
[ "$weight_min" -eq 0 ] || die "minimum active weight is not normalized"
[ "$weight_max" -eq 13 ] || die "maximum active weight is not normalized"
[ "$distinct_weights" -eq 14 ] || die "active weights are not unique"
[ "$active_order" != "$baseline_order" ] || die "active order did not change from baseline"

echo "reorder_persistence=PASS_USER_CONFIRMED_REOPEN_AND_DB_ORDER_CHANGED"
echo "right_entry_and_exit=PASS_LOG_HAS_TYPE_2_AND_EXIT"
echo "opposite_side_left_mode=PASS_FRAMEWORK_REASON_100_LOG_HAS_TYPE_1"
echo "left_window_geometry=PASS_BOTTOM_RIGHT_ALIGNED_CONTENT_LEFT_SIDEBAR"
echo "result=PASS_MANUAL_INTERACTION_SIDEBAR_KOTLIN_REWRITE_2"
