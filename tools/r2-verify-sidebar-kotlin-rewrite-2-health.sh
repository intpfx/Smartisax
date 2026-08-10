#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SERIAL="${SERIAL:-REDACTED_DEVICE_SERIAL}"
VARIANT="${VARIANT:-v0.sidebar-kotlin-rewrite.2}"
RESULT_TAG="${RESULT_TAG:-SIDEBAR_KOTLIN_REWRITE_2}"
OPTIONAL_REGISTRATION_MODE="${OPTIONAL_REGISTRATION_MODE:-required}"
HEALTH_LOG_COUNTER="${HEALTH_LOG_COUNTER:-${ROOT_DIR}/tools/r2-sidebar-health-log-counts.py}"

usage() {
  cat <<'USAGE'
Usage: tools/r2-verify-sidebar-kotlin-rewrite-2-health.sh --read-only

Runs a short read-only post-flash health check for the physical
v0.sidebar-kotlin-rewrite.2 process. It does not inject input, write settings,
restart processes, reboot, flash, erase, or modify /data.
USAGE
}

die() { echo "error: $*" >&2; exit 1; }

[ "${1:-}" = "--read-only" ] || {
  usage >&2
  exit 2
}
[ "$#" -eq 1 ] || die "unexpected arguments"
case "$OPTIONAL_REGISTRATION_MODE" in
  required|absent) ;;
  *) die "OPTIONAL_REGISTRATION_MODE must be required or absent" ;;
esac

command -v adb >/dev/null || die "adb is unavailable"
[ -x "$HEALTH_LOG_COUNTER" ] || die "health log counter is unavailable: ${HEALTH_LOG_COUNTER}"
adb -s "$SERIAL" get-state 2>/dev/null | grep -qx device \
  || die "device ${SERIAL} is not online"

sidebar_pid_before="$(adb -s "$SERIAL" shell pidof com.smartisanos.sidebar | tr -d '\r')"
[ -n "$sidebar_pid_before" ] || die "Sidebar process is not running"
sleep 10
sidebar_pid_after="$(adb -s "$SERIAL" shell pidof com.smartisanos.sidebar | tr -d '\r')"
[ "$sidebar_pid_after" = "$sidebar_pid_before" ] \
  || die "Sidebar process changed during the health window"

sidebar_service_shell="$(adb -s "$SERIAL" shell service check sidebar 2>&1 | tr -d '\r')"
sidebar_service_root="$(${ROOT_DIR}/tools/r2-root.sh cmd 'service check sidebar' 2>&1 | tr -d '\r')"
sidebar_events="$(adb -s "$SERIAL" logcat -b events -d -v brief 2>/dev/null || true)"
sidebar_main="$(adb -s "$SERIAL" logcat -b main -b system -d -v brief 2>/dev/null || true)"

sidebar_crash_count="$(printf '%s\n' "$sidebar_events" | grep -Eic \
  'am_(crash|anr).*com\.smartisanos\.sidebar' || true)"
read -r sidebar_fatal_count sidebar_abi_error_count < <(
  printf '%s\n' "$sidebar_main" | "$HEALTH_LOG_COUNTER"
)
sidebar_retry_exhausted_count="$(printf '%s\n' "$sidebar_main" | grep -Ec \
  'Framework callback registration exhausted after 20 attempts' || true)"
sidebar_bound_count="$(printf '%s\n' "$sidebar_main" | grep -Ec \
  'onServiceConnected: ComponentInfo\{com\.smartisanos\.sidebar/com\.smartisanos\.sidebar\.SidebarService\}' || true)"

echo "# ${VARIANT} post-flash read-only health"
echo "timestamp=$(date '+%Y-%m-%d %H:%M:%S')"
echo "serial=${SERIAL}"
echo "sidebar_pid_before=${sidebar_pid_before}"
echo "sidebar_pid_after=${sidebar_pid_after}"
echo "sidebar_process_stable=ok"
echo "sidebar_target_crash_or_anr_count=${sidebar_crash_count}"
echo "sidebar_target_fatal_count=${sidebar_fatal_count}"
echo "sidebar_target_abi_error_count=${sidebar_abi_error_count}"
echo "framework_bound_service_marker_count=${sidebar_bound_count}"
echo "optional_registration_exhausted_marker_count=${sidebar_retry_exhausted_count}"
echo "shell_service_check=${sidebar_service_shell}"
echo "root_service_check=${sidebar_service_root}"

[ "$sidebar_crash_count" -eq 0 ] || die "Sidebar crash/ANR marker found"
[ "$sidebar_fatal_count" -eq 0 ] || die "Sidebar fatal marker found"
[ "$sidebar_abi_error_count" -eq 0 ] || die "Sidebar ABI marker found"
[ "$sidebar_bound_count" -ge 1 ] || die "framework-to-app binding marker is absent"
if [ "$OPTIONAL_REGISTRATION_MODE" = "required" ]; then
  [ "$sidebar_retry_exhausted_count" -ge 1 ] \
    || die "expected optional registration exhaustion marker is absent"
  result_suffix="_WITH_OPTIONAL_REGISTRATION_EXHAUSTED"
else
  [ "$sidebar_retry_exhausted_count" -eq 0 ] \
    || die "unexpected Kotlin optional registration exhaustion marker found"
  result_suffix=""
fi
grep -q 'not found' <<<"$sidebar_service_shell" \
  || die "shell unexpectedly sees a global sidebar service"
grep -q 'not found' <<<"$sidebar_service_root" \
  || die "root unexpectedly sees a global sidebar service"

echo "result=PASS_POST_FLASH_HEALTH_${RESULT_TAG}${result_suffix}"
