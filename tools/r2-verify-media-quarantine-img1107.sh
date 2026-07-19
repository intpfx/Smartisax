#!/usr/bin/env bash
set -euo pipefail

SERIAL="${SERIAL:-REDACTED_DEVICE_SERIAL}"
EXPECTED_SIZE="4918342"
EXPECTED_SHA256="26668edca701334403dc19f377d811e8b2e4e4e1d375e8275635de8f6a667f7d"
SOURCE_PATH="/sdcard/Download/QuarkDownloads/IMG_1107.MOV"
SOURCE_ALIAS="/storage/emulated/0/Download/QuarkDownloads/IMG_1107.MOV"
QUARANTINE_DIR="/data/system/smartisax-media-quarantine"
QUARANTINE_PATH="$QUARANTINE_DIR/IMG_1107.MOV"
TEMP_PATH="$QUARANTINE_DIR/.IMG_1107.MOV.copying"
QUARANTINE_EPOCH="1784448032"
EXPECTED_PIDS=$'media.extractor=1205\nmedia.codec=1263\nmedia.swcodec=1294\nmediaserver=9537'

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ROOT_HELPER="$ROOT_DIR/tools/r2-root.sh"
REPORT_DIR="$ROOT_DIR/hard-rom/inspect/media-quarantine-img1107"
STAMP="$(date +%Y%m%d-%H%M%S)"
REPORT="$REPORT_DIR/verify-media-quarantine-img1107-device-read-only-$STAMP.txt"

mkdir -p "$REPORT_DIR"
exec > >(tee "$REPORT") 2>&1

remote() {
  "$ROOT_HELPER" cmd "$1"
}

remote_scalar() {
  remote "$1" | tr -d '\r\n'
}

media_pid_snapshot() {
  remote 'for P in media.extractor media.codec media.swcodec mediaserver; do printf "%s=" "$P"; pidof "$P" || true; done'
}

echo "# IMG_1107.MOV quarantine device read-only verification"
echo "timestamp=$(date '+%Y-%m-%d %H:%M:%S')"
echo "serial=$SERIAL"
echo "boundary=read-only only; no copy, remove, restore, flash, reboot, or ROM build"

if ! adb devices | awk 'NR > 1 {print $1, $2}' | grep -q "^${SERIAL} device$"; then
  echo "Device $SERIAL is not available over adb." >&2
  adb devices -l >&2
  exit 1
fi

BOOT_COMPLETED="$(adb -s "$SERIAL" shell getprop sys.boot_completed | tr -d '\r')"
SLOT_SUFFIX="$(adb -s "$SERIAL" shell getprop ro.boot.slot_suffix | tr -d '\r')"
BOOTANIM="$(adb -s "$SERIAL" shell getprop init.svc.bootanim | tr -d '\r')"
VERIFIED_BOOT="$(adb -s "$SERIAL" shell getprop ro.boot.verifiedbootstate | tr -d '\r')"
ROOT_ID="$(remote_scalar 'id')"
SELINUX="$(remote_scalar 'getenforce')"
printf 'boot_completed=%s\nslot=%s\nbootanim=%s\nverified_boot=%s\nroot=%s\nselinux=%s\n' \
  "$BOOT_COMPLETED" "$SLOT_SUFFIX" "$BOOTANIM" "$VERIFIED_BOOT" "$ROOT_ID" "$SELINUX"
[[ "$BOOT_COMPLETED" == "1" ]]
[[ "$SLOT_SUFFIX" == "_b" ]]
[[ "$BOOTANIM" == "stopped" ]]
[[ "$VERIFIED_BOOT" == "orange" ]]
[[ "$ROOT_ID" == uid=0* ]]
[[ "$SELINUX" == "Enforcing" ]]

remote "test ! -e '$SOURCE_PATH'; test ! -e '$SOURCE_ALIAS'; test ! -e '$TEMP_PATH'; test -f '$QUARANTINE_PATH'"
BACKUP_SIZE="$(remote_scalar "stat -c %s '$QUARANTINE_PATH'")"
BACKUP_SHA256="$(remote "sha256sum '$QUARANTINE_PATH'" | awk '{print $1}')"
BACKUP_MODE_OWNER="$(remote_scalar "stat -c '%a %u %g' '$QUARANTINE_PATH'")"
echo "source_path=absent"
echo "source_alias=absent"
echo "temp_path=absent"
echo "backup_size=$BACKUP_SIZE"
echo "backup_sha256=$BACKUP_SHA256"
echo "backup_mode_uid_gid=$BACKUP_MODE_OWNER"
remote "ls -ldZ '$QUARANTINE_DIR'; stat -c '%s %a %u %g %y %n' '$QUARANTINE_PATH'; ls -lZ '$QUARANTINE_PATH'"
[[ "$BACKUP_SIZE" == "$EXPECTED_SIZE" ]]
[[ "$BACKUP_SHA256" == "$EXPECTED_SHA256" ]]
[[ "$BACKUP_MODE_OWNER" == "600 0 0" ]]
remote "ls -lZ '$QUARANTINE_PATH'" | grep -q 'u:object_r:system_data_file:s0'

PIDS="$(media_pid_snapshot)"
printf 'media_pids=%s\n' "$PIDS"
[[ "$PIDS" == "$EXPECTED_PIDS" ]]
echo "media_pid_stability=PASS"

CRASH_MATCHES="$(adb -s "$SERIAL" logcat -d -v epoch \
  | awk -v start="$QUARANTINE_EPOCH" '$1 + 0 >= start' \
  | grep -Eai 'media\.extractor|mediaserver|mmparser|Fatal signal|tombstone|scudo|abort message' \
  || true)"
if [[ -n "$CRASH_MATCHES" ]]; then
  printf '%s\n' "$CRASH_MATCHES" >&2
  echo "Unexpected media crash-window matches after quarantine." >&2
  exit 1
fi
echo "media_crash_window_matches=0"
echo "result=PASS_READ_ONLY_MEDIA_QUARANTINE_IMG1107"
echo "Report: $REPORT"
