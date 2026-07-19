#!/usr/bin/env bash
set -euo pipefail

SERIAL="${SERIAL:-REDACTED_DEVICE_SERIAL}"
EXPECTED_CONFIRMATION="确认隔离 IMG_1107.MOV 到 Smartisax 回滚备份目录"
EXPECTED_SIZE="4918342"
EXPECTED_SHA256="26668edca701334403dc19f377d811e8b2e4e4e1d375e8275635de8f6a667f7d"
SOURCE_PATH="/sdcard/Download/QuarkDownloads/IMG_1107.MOV"
QUARANTINE_DIR="/data/system/smartisax-media-quarantine"
QUARANTINE_PATH="$QUARANTINE_DIR/IMG_1107.MOV"
TEMP_PATH="$QUARANTINE_DIR/.IMG_1107.MOV.copying"

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ROOT_HELPER="$ROOT_DIR/tools/r2-root.sh"
REPORT_DIR="$ROOT_DIR/hard-rom/inspect/media-quarantine-img1107"
STAMP="$(date +%Y%m%d-%H%M%S)"
REPORT="$REPORT_DIR/quarantine-img1107-$STAMP.txt"

usage() {
  cat <<EOF
Usage:
  tools/r2-live-quarantine-img1107.sh --confirm '$EXPECTED_CONFIRMATION'

This helper does not flash, reboot, erase misc, restore media, or build a ROM.
It verifies the fixed source file, creates a protected byte-identical backup,
and removes only the verified source path after the backup passes all gates.
EOF
}

if [[ "$#" -ne 2 || "$1" != "--confirm" || "$2" != "$EXPECTED_CONFIRMATION" ]]; then
  usage >&2
  exit 2
fi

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

echo "# IMG_1107.MOV Smartisax quarantine"
echo "timestamp=$(date '+%Y-%m-%d %H:%M:%S')"
echo "serial=$SERIAL"
echo "confirmation=$2"
echo "source=$SOURCE_PATH"
echo "quarantine=$QUARANTINE_PATH"
echo "expected_size=$EXPECTED_SIZE"
echo "expected_sha256=$EXPECTED_SHA256"
echo "boundary=file quarantine only; no flash, no reboot, no restore, no ROM build"

if ! adb devices | awk 'NR > 1 {print $1, $2}' | grep -q "^${SERIAL} device$"; then
  echo "Device $SERIAL is not available over adb." >&2
  adb devices -l >&2
  exit 1
fi

echo
echo "## live preflight"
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

echo
echo "## source and destination preflight"
remote "test -f '$SOURCE_PATH'"
SOURCE_SIZE="$(remote_scalar "stat -c %s '$SOURCE_PATH'")"
SOURCE_SHA256="$(remote "sha256sum '$SOURCE_PATH'" | awk '{print $1}')"
echo "source_size=$SOURCE_SIZE"
echo "source_sha256=$SOURCE_SHA256"
remote "stat -c '%s %a %u %g %y %n' '$SOURCE_PATH'; ls -lZ '$SOURCE_PATH'"
[[ "$SOURCE_SIZE" == "$EXPECTED_SIZE" ]]
[[ "$SOURCE_SHA256" == "$EXPECTED_SHA256" ]]

if remote "test -e '$QUARANTINE_PATH'"; then
  echo "Refusing to overwrite existing quarantine file: $QUARANTINE_PATH" >&2
  remote "stat -c '%s %a %u %g %y %n' '$QUARANTINE_PATH'; sha256sum '$QUARANTINE_PATH'; ls -lZ '$QUARANTINE_PATH'" >&2
  exit 1
fi
if remote "test -e '$TEMP_PATH'"; then
  echo "Refusing to overwrite existing quarantine temporary file: $TEMP_PATH" >&2
  remote "stat -c '%s %a %u %g %y %n' '$TEMP_PATH'; sha256sum '$TEMP_PATH'; ls -lZ '$TEMP_PATH'" >&2
  exit 1
fi
echo "quarantine_destination=absent"
echo "quarantine_temp=absent"
remote 'df -k /data /sdcard'

START_EPOCH="$(adb -s "$SERIAL" shell date +%s | tr -d '\r')"
PRE_PIDS="$(media_pid_snapshot)"
echo "pre_media_pids=$PRE_PIDS"

echo
echo "## protected copy"
remote "set -eu; umask 077; mkdir -p '$QUARANTINE_DIR'; chmod 0700 '$QUARANTINE_DIR'; chown 0:0 '$QUARANTINE_DIR'; restorecon '$QUARANTINE_DIR'; cp -p '$SOURCE_PATH' '$TEMP_PATH'; chown 0:0 '$TEMP_PATH'; chmod 0600 '$TEMP_PATH'; restorecon '$TEMP_PATH'; sync"

TEMP_SIZE="$(remote_scalar "stat -c %s '$TEMP_PATH'")"
TEMP_SHA256="$(remote "sha256sum '$TEMP_PATH'" | awk '{print $1}')"
echo "temp_size=$TEMP_SIZE"
echo "temp_sha256=$TEMP_SHA256"
remote "stat -c '%s %a %u %g %y %n' '$TEMP_PATH'; ls -lZ '$TEMP_PATH'"
[[ "$TEMP_SIZE" == "$EXPECTED_SIZE" ]]
[[ "$TEMP_SHA256" == "$EXPECTED_SHA256" ]]

remote "set -eu; mv '$TEMP_PATH' '$QUARANTINE_PATH'; restorecon '$QUARANTINE_PATH'; sync"

BACKUP_SIZE="$(remote_scalar "stat -c %s '$QUARANTINE_PATH'")"
BACKUP_SHA256="$(remote "sha256sum '$QUARANTINE_PATH'" | awk '{print $1}')"
BACKUP_MODE_OWNER="$(remote_scalar "stat -c '%a %u %g' '$QUARANTINE_PATH'")"
echo "backup_size=$BACKUP_SIZE"
echo "backup_sha256=$BACKUP_SHA256"
echo "backup_mode_uid_gid=$BACKUP_MODE_OWNER"
remote "ls -ldZ '$QUARANTINE_DIR'; stat -c '%s %a %u %g %y %n' '$QUARANTINE_PATH'; ls -lZ '$QUARANTINE_PATH'"
[[ "$BACKUP_SIZE" == "$EXPECTED_SIZE" ]]
[[ "$BACKUP_SHA256" == "$EXPECTED_SHA256" ]]
[[ "$BACKUP_MODE_OWNER" == "600 0 0" ]]
remote "ls -lZ '$QUARANTINE_PATH'" | grep -q 'u:object_r:system_data_file:s0'

echo
echo "## remove verified MediaStore-visible source path"
remote "set -eu; test \"\$(stat -c %s '$QUARANTINE_PATH')\" = '$EXPECTED_SIZE'; printf '%s  %s\n' '$EXPECTED_SHA256' '$QUARANTINE_PATH' | sha256sum -c -; rm -f '$SOURCE_PATH'; sync; test ! -e '$SOURCE_PATH'"

if remote "test -e '$SOURCE_PATH'"; then
  echo "Source path still exists after quarantine." >&2
  exit 1
fi
FINAL_SIZE="$(remote_scalar "stat -c %s '$QUARANTINE_PATH'")"
FINAL_SHA256="$(remote "sha256sum '$QUARANTINE_PATH'" | awk '{print $1}')"
[[ "$FINAL_SIZE" == "$EXPECTED_SIZE" ]]
[[ "$FINAL_SHA256" == "$EXPECTED_SHA256" ]]
echo "source_path=absent"
echo "final_backup_size=$FINAL_SIZE"
echo "final_backup_sha256=$FINAL_SHA256"
remote "stat -c '%s %a %u %g %y %n' '$QUARANTINE_PATH'; ls -lZ '$QUARANTINE_PATH'"

sleep 5
POST_PIDS="$(media_pid_snapshot)"
echo "post_media_pids=$POST_PIDS"
if [[ "$POST_PIDS" == "$PRE_PIDS" ]]; then
  echo "media_pid_stability=PASS"
else
  echo "media_pid_stability=CHANGED"
fi

echo
echo "## media crash-window scan"
adb -s "$SERIAL" logcat -d -v epoch \
  | awk -v start="$START_EPOCH" '$1 + 0 >= start' \
  | grep -Eai 'media\.extractor|mediaserver|mmparser|Fatal signal|tombstone|scudo|abort message' \
  || true

echo
echo "result=PASS_QUARANTINE_IMG1107"
echo "restore_requires=确认临时恢复 IMG_1107.MOV 进行媒体解析测试"
echo "Report: $REPORT"
