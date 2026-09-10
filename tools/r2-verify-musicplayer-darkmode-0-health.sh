#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SERIAL="${SERIAL:-REDACTED_DEVICE_SERIAL}"
ROOT_HELPER="${ROOT_HELPER:-${ROOT_DIR}/tools/r2-root.sh}"
EXPECTED_PATH="/system/priv-app/MusicPlayer/MusicPlayer.apk"
VARIANT="${VARIANT:-v0.musicplayer-darkmode.0}"
RESULT_TAG="${RESULT_TAG:-MUSICPLAYER_DARKMODE_0}"
EXPECTED_APK_SHA256="${EXPECTED_APK_SHA256:-c743c33e379710a3e936c0ade22608148e1a905461aa167b37a186bd9919fb21}"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
REPORT="${INSPECT_DIR}/health-${VARIANT}-$(date '+%Y%m%d-%H%M%S').txt"

die() { echo "error: $*" >&2; exit 1; }
adb_shell() { adb -s "$SERIAL" shell "$@" 2>&1 | tr -d '\r'; }

[ "${1:-}" = "--read-only" ] || {
  echo "Usage: tools/r2-verify-musicplayer-darkmode-0-health.sh --read-only" >&2
  exit 2
}
[ "$#" -eq 1 ] || die "unexpected arguments"
[ -x "$ROOT_HELPER" ] || die "missing root helper: ${ROOT_HELPER}"
adb -s "$SERIAL" get-state 2>/dev/null | grep -qx device \
  || die "device ${SERIAL} is not online"
mkdir -p "$INSPECT_DIR"

{
  echo "# ${VARIANT} post-flash read-only health"
  echo "timestamp=$(date '+%Y-%m-%d %H:%M:%S')"
  echo "boundary=read-only; no launch, input, unlock, setting write, /data mutation, reboot, erase, or flash"
  echo

  boot="$(adb_shell getprop sys.boot_completed | tail -n 1)"
  slot="$(adb_shell getprop ro.boot.slot_suffix | tail -n 1)"
  bootanim="$(adb_shell getprop init.svc.bootanim | tail -n 1)"
  verified="$(adb_shell getprop ro.boot.verifiedbootstate | tail -n 1)"
  printf 'boot=%s\nslot=%s\nbootanim=%s\nverified_boot=%s\n' "$boot" "$slot" "$bootanim" "$verified"
  [ "$boot" = "1" ] || die "boot is incomplete"
  [ "$slot" = "_b" ] || die "active slot is not B"
  [ "$bootanim" = "stopped" ] || die "boot animation is not stopped"

  root_state="$("$ROOT_HELPER" status)"
  printf '%s\n' "$root_state"
  grep -Fq 'uid=0' <<<"$root_state" || die "root uid 0 is unavailable"
  selinux="$("$ROOT_HELPER" cmd 'getenforce' | tail -n 1 | tr -d '\r')"
  echo "selinux=${selinux}"
  [ "$selinux" = "Enforcing" ] || die "SELinux is not Enforcing"
  echo

  window_dump="$(adb_shell "dumpsys window | grep -E 'mCurrentFocus|mFocusedApp|isKeyguardShowing' | head -40")"
  printf '%s\n' "$window_dump"
  if grep -Fq 'isKeyguardShowing=true' <<<"$window_dump"; then
    grep -Fq 'Keyguard' <<<"$window_dump" || die "Keyguard is showing but does not own focus"
    echo "keyguard_launcher_gate=keyguard_showing"
  else
    grep -Eq 'Launcher|com\.smartisanos\.home' <<<"$window_dump" \
      || die "neither Keyguard nor Launcher owns focus"
    echo "keyguard_launcher_gate=launcher_focused"
  fi
  echo

  package_paths="$(adb_shell pm path com.smartisanos.music)"
  printf '%s\n' "$package_paths"
  grep -Fxq "package:${EXPECTED_PATH}" <<<"$package_paths" \
    || die "MusicPlayer is not selected from the expected system path"
  ! grep -Fq '/data/app/' <<<"$package_paths" || die "MusicPlayer has a /data/app shadow"
  live_hash="$("$ROOT_HELPER" cmd "sha256sum '${EXPECTED_PATH}'" | awk 'NR == 1 {print $1}')"
  echo "musicplayer_apk_sha256=${live_hash}"
  [ "$live_hash" = "$EXPECTED_APK_SHA256" ] || die "MusicPlayer APK hash mismatch"
  musicplayer_pid_before="$(adb_shell 'pidof com.smartisanos.music 2>/dev/null || true' | awk '{print $1}')"
  echo "musicplayer_pid_before=${musicplayer_pid_before:-none}"
  sleep 10
  musicplayer_pid_after="$(adb_shell 'pidof com.smartisanos.music 2>/dev/null || true' | awk '{print $1}')"
  echo "musicplayer_pid_after=${musicplayer_pid_after:-none}"
  if [ -n "$musicplayer_pid_before" ]; then
    [ "$musicplayer_pid_after" = "$musicplayer_pid_before" ] \
      || die "MusicPlayer process changed during the health window"
    echo "musicplayer_process_stable=ok"
  else
    [ -z "$musicplayer_pid_after" ] || echo "musicplayer_process_started_during_window=observed"
    echo "musicplayer_process_stable=not-running-at-window-start"
  fi
  echo

  events="$(adb -s "$SERIAL" logcat -b events -d -v brief 2>/dev/null || true)"
  crash_buffer="$(adb -s "$SERIAL" logcat -b crash -d -v brief 2>/dev/null || true)"
  main_system="$(adb -s "$SERIAL" logcat -b main -b system -d -v brief 2>/dev/null || true)"
  crash_or_anr_count="$(printf '%s\n' "$events" | grep -Eic 'am_(crash|anr).*com\.smartisanos\.music' || true)"
  crash_buffer_target_count="$(printf '%s\n' "$crash_buffer" | grep -Eic 'com\.smartisanos\.music|MusicPlayer' || true)"
  package_parse_error_count="$(printf '%s\n' "$main_system" | grep -Eic '(PackageManager|PackageParser).*(com\.smartisanos\.music|MusicPlayer).*(fail|error|exception|parse)' || true)"
  echo "musicplayer_target_crash_or_anr_count=${crash_or_anr_count}"
  echo "musicplayer_crash_buffer_target_count=${crash_buffer_target_count}"
  echo "musicplayer_package_parse_error_count=${package_parse_error_count}"
  [ "$crash_or_anr_count" -eq 0 ] || die "MusicPlayer crash/ANR marker found"
  [ "$crash_buffer_target_count" -eq 0 ] || die "MusicPlayer target crash-buffer marker found"
  [ "$package_parse_error_count" -eq 0 ] || die "MusicPlayer package parse marker found"
  echo

  echo "manual_gate=night-mode launch and rendered library/playback/queue/search/settings/dialog/status-bar/icon/Keyguard inspection"
  echo "result=PASS_POST_FLASH_HEALTH_${RESULT_TAG}"
} 2>&1 | tee "$REPORT"

echo "Health report: ${REPORT}"
