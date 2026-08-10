#!/usr/bin/env bash
set -euo pipefail

# Post-flash, read-only acceptance gate for the Kotlin Sidebar rewrite.
# This file is prepared offline but must not be invoked until a separately
# confirmed flash has completed.

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SERIAL="${SERIAL:-REDACTED_DEVICE_SERIAL}"
ROOT_HELPER="${ROOT_HELPER:-${ROOT_DIR}/tools/r2-root.sh}"
VARIANT="${VARIANT:-v0.sidebar-kotlin-rewrite}"
RESULT_TAG="${RESULT_TAG:-SIDEBAR_KOTLIN_REWRITE}"
EXPECTED_APK_SHA256="${EXPECTED_APK_SHA256:-9dc5cf393e3985dd5f5c2b87e72f658229a6efac628192a5e44d9cb23e12969d}"
EXPECTED_SERVICES_JAR_SHA256="${EXPECTED_SERVICES_JAR_SHA256:-}"
EXPECTED_KEYGUARD_MODE="${EXPECTED_KEYGUARD_MODE:-hidden}"
SIDEBAR_WINDOW_MODE="${SIDEBAR_WINDOW_MODE:-required}"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
REPORT="${INSPECT_DIR}/verify-${VARIANT}-device-read-only-$(date '+%Y%m%d-%H%M%S').txt"

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-verify-sidebar-kotlin-rewrite-device.sh --read-only

Reads boot, package, process, service, provider, window, setting, root, and
SELinux state after a separately confirmed flash. It performs no input,
settings write, install, reboot, erase, or flash action.
USAGE
}

die() { echo "error: $*" >&2; exit 1; }
need_executable() { [ -x "$1" ] || die "missing executable: $1"; }
adb_shell() { adb -s "$SERIAL" shell "$@" 2>&1 | tr -d '\r'; }

adb_available() {
  adb devices | awk 'NR > 1 {print $1, $2}' | grep -q "^${SERIAL} device$"
}

require_contains() {
  local label="$1" value="$2" needle="$3"
  printf '%s:\n%s\n' "$label" "$value"
  grep -Fq "$needle" <<<"$value" || die "${label} missing: ${needle}"
}

case "${1:-}" in
  --read-only) ;;
  -h|--help|help|"") usage; exit 0 ;;
  *) usage >&2; exit 2 ;;
esac

need_executable "$ROOT_HELPER"
command -v adb >/dev/null || die "adb is unavailable"
adb_available || die "adb device ${SERIAL} is not online"
mkdir -p "$INSPECT_DIR"

{
  echo "# ${VARIANT} post-flash read-only verification"
  echo "boundary=read-only device observation; no input, settings write, install, reboot, erase, or flash"
  echo

  echo "## boot, root, and SELinux"
  boot="$(adb_shell 'getprop sys.boot_completed')"
  slot="$(adb_shell 'getprop ro.boot.slot_suffix')"
  bootanim="$(adb_shell 'getprop init.svc.bootanim')"
  verified="$(adb_shell 'getprop ro.boot.verifiedbootstate')"
  printf 'boot_completed=%s\nslot=%s\nbootanim=%s\nverified_boot=%s\n' "$boot" "$slot" "$bootanim" "$verified"
  [ "$boot" = "1" ] || die "system boot is incomplete"
  [ "$slot" = "_b" ] || die "active slot is not B"
  [ "$bootanim" = "stopped" ] || die "boot animation has not stopped"
  root_state="$("$ROOT_HELPER" status)"
  printf '%s\n' "$root_state"
  grep -Fq 'uid=0' <<<"$root_state" || die "root uid 0 is unavailable"
  selinux="$("$ROOT_HELPER" cmd 'getenforce' | tail -1 | tr -d '\r')"
  echo "selinux=${selinux}"
  [ "$selinux" = "Enforcing" ] || die "SELinux is not Enforcing"

  echo "## package identity and selected APK"
  package_paths="$(adb_shell 'pm path com.smartisanos.sidebar 2>/dev/null || true')"
  printf '%s\n' "$package_paths"
  grep -Fq 'package:/system/priv-app/Sidebar/Sidebar.apk' <<<"$package_paths" \
    || die "Sidebar is not selected from the system priv-app path"
  ! grep -Fq '/data/app/' <<<"$package_paths" || die "Sidebar has a /data/app shadow"
  live_apk_hash="$("$ROOT_HELPER" cmd 'sha256sum /system/priv-app/Sidebar/Sidebar.apk' | awk '{print $1}' | tail -1)"
  echo "sidebar_live_sha256=${live_apk_hash}"
  [ "$live_apk_hash" = "$EXPECTED_APK_SHA256" ] || die "live Sidebar APK hash mismatch"
  package_dump="$(adb_shell 'dumpsys package com.smartisanos.sidebar')"
  require_contains sidebar_package "$package_dump" 'versionCode=30'
  if ! grep -Eq 'userId=1000|sharedUser=.*android.uid.system|android.uid.system/1000' <<<"$package_dump"; then
    die "Sidebar system/shared UID marker is missing"
  fi
  for authority in \
    com.smartisanos.sidebar.call \
    com.smartisanos.sidebar.sync \
    com.smartisanos.sidebar.idea_pills_sync \
    com.smartisanos.sidebar.forcetouch
  do
    grep -Fq "$authority" <<<"$package_dump" || die "provider authority missing: ${authority}"
  done
  echo "sidebar_package_identity=ok"

  if [ -n "$EXPECTED_SERVICES_JAR_SHA256" ]; then
    echo "## system_server services.jar bridge"
    live_services_hash="$("$ROOT_HELPER" cmd 'sha256sum /system/framework/services.jar' | awk '{print $1}' | tail -1)"
    echo "services_live_sha256=${live_services_hash}"
    [ "$live_services_hash" = "$EXPECTED_SERVICES_JAR_SHA256" ] \
      || die "live services.jar hash mismatch"
    echo "services_jar_bridge=ok"
  fi

  echo "## process and framework binding"
  sidebar_pid="$(adb_shell 'pidof com.smartisanos.sidebar 2>/dev/null || true' | awk '{print $1}')"
  echo "sidebar_pid=${sidebar_pid:-none}"
  [ -n "$sidebar_pid" ] || die "Sidebar process is not running"
  process_uid="$("$ROOT_HELPER" cmd "awk '/^Uid:/{print \$2}' /proc/${sidebar_pid}/status" | tail -1 | tr -d '\r')"
  echo "sidebar_process_uid=${process_uid}"
  [ "$process_uid" = "1000" ] || die "Sidebar process is not uid 1000/system"
  service_dump="$(adb_shell 'dumpsys activity services com.smartisanos.sidebar')"
  require_contains sidebar_service "$service_dump" 'com.smartisanos.sidebar/.SidebarService'
  grep -Eq 'com.smartisanos.sidebar/.SidebarService:system|app=ProcessRecord\{.* 1000:' <<<"$service_dump" \
    || die "SidebarService system binding marker is missing"
  echo "sidebar_framework_binding=ok"

  echo "## windows and keyguard/launcher state"
  window_dump="$(adb_shell "dumpsys window | grep -E 'mCurrentFocus|mFocusedApp|isKeyguardShowing|sidebar_content_area|sidebar_top_area|sidebar_side_area_suck_view|sidebar_side_area_layout' | head -160")"
  printf '%s\n' "$window_dump"
  case "$SIDEBAR_WINDOW_MODE" in
    required)
      for marker in sidebar_content_area sidebar_top_area sidebar_side_area_suck_view sidebar_side_area_layout; do
        grep -Fq "$marker" <<<"$window_dump" || die "Sidebar window missing: ${marker}"
      done
      echo "sidebar_windows=ok"
      ;;
    optional)
      echo "sidebar_windows=deferred_until_manual_unlock_and_entry"
      ;;
    *) die "unknown SIDEBAR_WINDOW_MODE: ${SIDEBAR_WINDOW_MODE}" ;;
  esac
  case "$EXPECTED_KEYGUARD_MODE" in
    hidden)
      ! grep -Fq 'isKeyguardShowing=true' <<<"$window_dump" \
        || die "keyguard is showing; unlock before final interactive acceptance"
      echo "keyguard_mode=hidden"
      ;;
    showing)
      grep -Fq 'isKeyguardShowing=true' <<<"$window_dump" \
        || die "boot-time keyguard is not showing"
      grep -Fq 'Keyguard' <<<"$window_dump" || die "Keyguard does not own focus"
      echo "keyguard_mode=showing"
      ;;
    *) die "unknown EXPECTED_KEYGUARD_MODE: ${EXPECTED_KEYGUARD_MODE}" ;;
  esac

  echo "## settings and component resolution"
  settings_dump="$(adb_shell 'settings get global side_bar_mode; settings get global side_bar_zoom_type; settings get global sidebar_switch_status; settings get global squeeze_side_buttons')"
  printf '%s\n' "$settings_dump"
  setting_activity="$(adb_shell 'cmd package resolve-activity --brief -n com.smartisanos.sidebar/.setting.SettingActivity 2>/dev/null || true')"
  printf 'setting_activity=%s\n' "$setting_activity"
  grep -Fq 'com.smartisanos.sidebar/.setting.SettingActivity' <<<"$setting_activity" \
    || die "explicit Sidebar SettingActivity does not resolve"
  echo "sidebar_settings_and_components=ok"

  echo "result=PASS_READ_ONLY_${RESULT_TAG}"
} 2>&1 | tee "$REPORT"

echo "Device verify report: ${REPORT}"
echo "Manual One Step interaction checklist remains required for live acceptance."
