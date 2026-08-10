#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SERIAL="${SERIAL:-REDACTED_DEVICE_SERIAL}"
VARIANT="${VARIANT:-v0.sidebar-kotlin-rewrite.5}"
RESULT_TAG="${RESULT_TAG:-SIDEBAR_KOTLIN_REWRITE_5}"
IMAGE="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.sparse.img"
EXPECTED_IMAGE_SHA256="${EXPECTED_IMAGE_SHA256:-ddd55d57bc91c656d4ca0ca46560aab30181e588cf2d485273e96e276731c129}"
CONFIRM_PHRASE="${CONFIRM_PHRASE:-确认刷入 v0.sidebar-kotlin-rewrite.5 B 槽}"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
PREFLIGHT="${ROOT_DIR}/tools/r2-live-flash-preflight.sh"
VERIFY="${VERIFY:-${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-5-device.sh}"
POST_VERIFY_DELAY_SECONDS="${POST_VERIFY_DELAY_SECONDS:-0}"

usage() {
  cat <<USAGE
Usage:
  tools/r2-live-flash-sidebar-kotlin-rewrite-5.sh --confirm "${CONFIRM_PHRASE}"

Runs the exact-variant connected preflight, requires the B/unlocked/non-
fastbootd guard, flashes super, erases misc, reboots, waits for boot, and runs
the dedicated read-only verifier.
USAGE
}

die() { echo "error: $*" >&2; exit 1; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }

wait_for_fastboot() {
  local deadline=$((SECONDS + 90))
  while [ "$SECONDS" -lt "$deadline" ]; do
    if fastboot devices | awk '{print $1}' | grep -q "^${SERIAL}$"; then
      return 0
    fi
    sleep 1
  done
  fastboot devices -l || true
  die "device ${SERIAL} did not enter bootloader fastboot"
}

wait_for_adb() {
  local deadline=$((SECONDS + 180))
  while [ "$SECONDS" -lt "$deadline" ]; do
    if adb devices | awk 'NR > 1 {print $1, $2}' | grep -q "^${SERIAL} device$"; then
      return 0
    fi
    sleep 2
  done
  adb devices -l || true
  die "device ${SERIAL} did not return to adb"
}

wait_for_boot() {
  local deadline=$((SECONDS + 240))
  while [ "$SECONDS" -lt "$deadline" ]; do
    local boot slot bootanim verified
    boot="$(adb -s "$SERIAL" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)"
    slot="$(adb -s "$SERIAL" shell getprop ro.boot.slot_suffix 2>/dev/null | tr -d '\r' || true)"
    bootanim="$(adb -s "$SERIAL" shell getprop init.svc.bootanim 2>/dev/null | tr -d '\r' || true)"
    verified="$(adb -s "$SERIAL" shell getprop ro.boot.verifiedbootstate 2>/dev/null | tr -d '\r' || true)"
    echo "boot_poll=${boot:-?}|${slot:-?}|${bootanim:-?}|${verified:-?}"
    if [ "$boot" = "1" ] && [ "$slot" = "_b" ] && [ "$bootanim" = "stopped" ]; then
      echo "result=PASS_BOOT_WAIT_${RESULT_TAG}"
      return 0
    fi
    sleep 5
  done
  die "device ${SERIAL} did not reach the B-slot boot gate"
}

fastboot_value() {
  local name="$1" output
  output="$(fastboot -s "$SERIAL" getvar "$name" 2>&1)"
  printf '%s\n' "$output" >&2
  awk -F': ' -v key="$name" '$0 ~ key ":" {value=$NF; gsub(/[[:space:]]/, "", value); print value; exit}' <<<"$output"
}

confirm=""
while [ "$#" -gt 0 ]; do
  case "$1" in
    --confirm)
      shift
      [ "$#" -gt 0 ] || die "--confirm requires a value"
      confirm="$1"
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *) die "unknown argument: $1" ;;
  esac
  shift
done

[ "$confirm" = "$CONFIRM_PHRASE" ] || {
  usage >&2
  die "missing exact confirmation phrase"
}

command -v adb >/dev/null || die "adb is unavailable"
command -v fastboot >/dev/null || die "fastboot is unavailable"
[ -x "$PREFLIGHT" ] || die "preflight helper is unavailable"
[ -x "$VERIFY" ] || die "device verifier is unavailable"
[ -f "$IMAGE" ] || die "candidate sparse is unavailable"
[ "$(sha256_one "$IMAGE")" = "$EXPECTED_IMAGE_SHA256" ] \
  || die "candidate sparse hash mismatch"

mkdir -p "$INSPECT_DIR"
stamp="$(date '+%Y%m%d-%H%M%S')"
flash_report="${INSPECT_DIR}/flash-${VARIANT}-${stamp}.txt"
boot_report="${INSPECT_DIR}/boot-wait-${VARIANT}-${stamp}.txt"

{
  echo "# ${VARIANT} confirmed live flash"
  echo "timestamp=$(date '+%Y-%m-%d %H:%M:%S')"
  echo "serial=${SERIAL}"
  echo "image=${IMAGE}"
  echo "image_sha256=${EXPECTED_IMAGE_SHA256}"
  echo "confirmation=${confirm}"
  echo
  echo "## connected preflight"
  "$PREFLIGHT" "$VARIANT"
  echo
  echo "## bootloader guard"
  adb -s "$SERIAL" reboot bootloader
  wait_for_fastboot
  current_slot="$(fastboot_value current-slot)"
  unlocked="$(fastboot_value unlocked)"
  is_userspace="$(fastboot_value is-userspace)"
  echo "current-slot=${current_slot}"
  echo "unlocked=${unlocked}"
  echo "is-userspace=${is_userspace}"
  [ "$current_slot" = "b" ] || die "active fastboot slot is not B"
  [ "$unlocked" = "yes" ] || die "bootloader is not unlocked"
  [ "$is_userspace" = "no" ] || die "device is in fastbootd/userspace"
  echo "result=PASS_FASTBOOT_GUARD_${RESULT_TAG}"
  echo
  echo "## flash super"
  fastboot -s "$SERIAL" flash super "$IMAGE"
  echo
  echo "## erase misc"
  fastboot -s "$SERIAL" erase misc
  echo
  echo "## reboot"
  fastboot -s "$SERIAL" reboot
  echo "result=PASS_FLASH_COMMANDS_${RESULT_TAG}"
} 2>&1 | tee "$flash_report"

{
  echo "# ${VARIANT} boot wait and read-only verification"
  echo "timestamp=$(date '+%Y-%m-%d %H:%M:%S')"
  wait_for_adb
  wait_for_boot
  if [ "$POST_VERIFY_DELAY_SECONDS" -gt 0 ]; then
    echo "sidebar_window_readiness_delay_seconds=${POST_VERIFY_DELAY_SECONDS}"
    sleep "$POST_VERIFY_DELAY_SECONDS"
  fi
  echo
  echo "## dedicated read-only verifier"
  "$VERIFY" --read-only
} 2>&1 | tee "$boot_report"

echo "Flash report: ${flash_report}"
echo "Boot report: ${boot_report}"
