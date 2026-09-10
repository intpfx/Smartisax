#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SERIAL="${SERIAL:-REDACTED_DEVICE_SERIAL}"
ROOT_HELPER="${ROOT_HELPER:-${ROOT_DIR}/tools/r2-root.sh}"
PACKAGE="com.smartisanos.music"
EXPECTED_PATH="/system/priv-app/MusicPlayer/MusicPlayer.apk"
VARIANT="${VARIANT:-v0.musicplayer-darkmode.0}"
RESULT_TAG="${RESULT_TAG:-MUSICPLAYER_DARKMODE_0}"
EXPECTED_APK_SHA256="${EXPECTED_APK_SHA256:-c743c33e379710a3e936c0ade22608148e1a905461aa167b37a186bd9919fb21}"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
REPORT="${INSPECT_DIR}/verify-${VARIANT}-device-read-only-$(date '+%Y%m%d-%H%M%S').txt"

die() { echo "error: $*" >&2; exit 1; }
adb_shell() { adb -s "$SERIAL" shell "$@" 2>&1 | tr -d '\r'; }

case "${1:-}" in
  --read-only) ;;
  -h|--help|help|"")
    cat <<'USAGE'
Usage:
  tools/r2-verify-musicplayer-darkmode-0-device.sh --read-only

Checks boot/slot/root state and verifies that PackageManager resolves the
MusicPlayer system path, version, and exact candidate APK hash without a
/data/app shadow. It does not launch MusicPlayer, touch the screen, write a
setting, clear data, reboot, or flash. Visual dark-mode acceptance remains a
separate manual gate.
USAGE
    exit 0
    ;;
  *) die "unknown argument: $1" ;;
esac

[ -x "$ROOT_HELPER" ] || die "missing root helper: $ROOT_HELPER"
adb devices | awk 'NR > 1 {print $1, $2}' | grep -q "^${SERIAL} device$" \
  || die "adb device ${SERIAL} is not online"
mkdir -p "$INSPECT_DIR"

exec > >(tee "$REPORT") 2>&1
echo "# ${VARIANT} device read-only verification"
echo "boundary=read-only; no flash, reboot, misc erase, settings write, /data mutation, launch, unlock, or touch input"
echo

echo "## boot and root state"
boot_completed="$(adb_shell getprop sys.boot_completed | tail -n 1)"
slot_suffix="$(adb_shell getprop ro.boot.slot_suffix | tail -n 1)"
bootanim="$(adb_shell getprop init.svc.bootanim | tail -n 1)"
verified_boot="$(adb_shell getprop ro.boot.verifiedbootstate | tail -n 1)"
printf 'sys.boot_completed=%s\nro.boot.slot_suffix=%s\ninit.svc.bootanim=%s\nro.boot.verifiedbootstate=%s\n' \
  "$boot_completed" "$slot_suffix" "$bootanim" "$verified_boot"
[ "$boot_completed" = "1" ] || die "sys.boot_completed is not 1"
[ "$slot_suffix" = "_b" ] || die "device is not booted from B slot"
[ "$bootanim" = "stopped" ] || die "boot animation is not stopped"
"$ROOT_HELPER" status
echo

echo "## PackageManager and system APK state"
pm_paths="$(adb_shell pm path "$PACKAGE")"
printf '%s\n' "$pm_paths"
case "$pm_paths" in
  *'/data/app/'*) die "updated-system /data/app shadow is present for ${PACKAGE}" ;;
esac
resolved_path="$(printf '%s\n' "$pm_paths" | sed -n '1s/^package://p')"
[ "$resolved_path" = "$EXPECTED_PATH" ] \
  || die "unexpected MusicPlayer code path: ${resolved_path}"
device_hash="$(adb_shell "sha256sum '${EXPECTED_PATH}'" | awk 'NR == 1 {print $1}')"
[ "$device_hash" = "$EXPECTED_APK_SHA256" ] \
  || die "MusicPlayer device APK hash mismatch: ${device_hash}"
echo "musicplayer_apk_sha256=${device_hash}"

package_dump="$(adb_shell dumpsys package "$PACKAGE")"
grep -Eq 'versionCode=80001([[:space:]]|$)' <<<"$package_dump" \
  || die "MusicPlayer versionCode is not 80001"
grep -Fq 'versionName=8.1.0' <<<"$package_dump" \
  || die "MusicPlayer versionName is not 8.1.0"
echo "package_version=80001/8.1.0"
echo "updated_system_shadow=absent"
echo

echo "manual_gate=launch and inspect local library, playback, queue, search, settings, dialogs, status bar, raster icons, and Keyguard widget under night mode"
echo "result=PASS_READ_ONLY_PACKAGE_${RESULT_TAG}"
echo "report=${REPORT}"
