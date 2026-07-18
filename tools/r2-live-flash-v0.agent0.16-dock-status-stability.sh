#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SERIAL="${SERIAL:-REDACTED_DEVICE_SERIAL}"
VARIANT="${VARIANT:-v0.agent0.16-dock-status-stability}"
RESULT_NAME="${RESULT_NAME:-PASS_FLASH_V0AGENT016_DOCK_STATUS_STABILITY}"
IMAGE="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.sparse.img"
EXPECTED_IMAGE_SHA256_FILE="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.SHA256SUMS.txt"
CONFIRM_PHRASE="${CONFIRM_PHRASE:-确认刷入 v0.agent0.16-dock-status-stability B 槽}"
FLASH_COMMAND="${FLASH_COMMAND:-tools/r2-live-flash-v0.agent0.16-dock-status-stability.sh}"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
VERIFY_SCRIPT="${VERIFY_SCRIPT:-${ROOT_DIR}/tools/r2-verify-v0.agent0.16-dock-status-stability.sh}"
PREFLIGHT_SCRIPT="${ROOT_DIR}/tools/r2-live-flash-preflight.sh"

usage() {
  cat <<USAGE
Usage:
  ${FLASH_COMMAND} --confirm "${CONFIRM_PHRASE}"

Mutating live-device helper. It refuses every confirmation except the exact
phrase above. A confirmed run re-runs read-only preflight, reboots to bootloader,
flashes super, erases misc, reboots, waits for boot, and runs the read-only
${VARIANT} verifier.
USAGE
}

die() { echo "error: $*" >&2; exit 1; }
need_executable() { command -v "$1" >/dev/null 2>&1 || die "missing executable: $1"; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }
expected_image_sha256() {
  [ -f "$EXPECTED_IMAGE_SHA256_FILE" ] || die "missing manifest: $EXPECTED_IMAGE_SHA256_FILE"
  awk -F= '$1 == "super_sparse_sha256" { print $2; found=1 } END { exit found ? 0 : 1 }' "$EXPECTED_IMAGE_SHA256_FILE"
}
wait_for_fastboot() {
  local deadline=$((SECONDS + 90))
  while [ "$SECONDS" -lt "$deadline" ]; do
    fastboot devices | awk '{print $1}' | grep -q "^${SERIAL}$" && return 0
    sleep 1
  done
  fastboot devices -l || true
  die "device ${SERIAL} did not enter fastboot"
}
assert_fastboot_var() {
  local name="$1" expected="$2" output
  output="$(fastboot -s "$SERIAL" getvar "$name" 2>&1)" \
    || die "fastboot getvar ${name} failed: ${output:-<no output>}"
  printf '%s\n' "$output"
  grep -Eq "(^|[[:space:]])${name}:[[:space:]]*${expected}([[:space:]]|$)" <<<"$output" \
    || die "fastboot ${name} is not ${expected}"
}
wait_for_adb_device() {
  local deadline=$((SECONDS + 180))
  while [ "$SECONDS" -lt "$deadline" ]; do
    adb devices | awk 'NR > 1 {print $1, $2}' | grep -q "^${SERIAL} device$" && return 0
    sleep 2
  done
  adb devices -l || true
  die "device ${SERIAL} did not return to adb"
}
wait_for_boot_completed() {
  local deadline=$((SECONDS + 240))
  while [ "$SECONDS" -lt "$deadline" ]; do
    local boot_completed slot bootanim verified
    boot_completed="$(adb -s "$SERIAL" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)"
    slot="$(adb -s "$SERIAL" shell getprop ro.boot.slot_suffix 2>/dev/null | tr -d '\r' || true)"
    bootanim="$(adb -s "$SERIAL" shell getprop init.svc.bootanim 2>/dev/null | tr -d '\r' || true)"
    verified="$(adb -s "$SERIAL" shell getprop ro.boot.verifiedbootstate 2>/dev/null | tr -d '\r' || true)"
    echo "boot_poll boot_completed=${boot_completed:-?} slot=${slot:-?} bootanim=${bootanim:-?} verified=${verified:-?}"
    [ "$boot_completed" = "1" ] && return 0
    sleep 5
  done
  die "device ${SERIAL} did not boot"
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

[ "$confirm" = "$CONFIRM_PHRASE" ] || { usage >&2; die "missing exact confirmation phrase"; }

need_executable adb
need_executable fastboot
need_executable shasum
[ -f "$IMAGE" ] || die "missing sparse image: $IMAGE"
expected_sha="$(expected_image_sha256)"
actual_sha="$(sha256_one "$IMAGE")"
[ "$actual_sha" = "$expected_sha" ] || die "sparse sha mismatch: actual=${actual_sha} expected=${expected_sha}"

mkdir -p "$INSPECT_DIR"
stamp="$(date +%Y%m%d-%H%M%S)"
flash_report="${INSPECT_DIR}/flash-${VARIANT}-${stamp}.txt"
boot_report="${INSPECT_DIR}/boot-wait-${VARIANT}-${stamp}.txt"

{
  echo "# ${VARIANT} live flash"
  echo "timestamp=$(date '+%Y-%m-%d %H:%M:%S')"
  echo "serial=${SERIAL}"
  echo "image=${IMAGE}"
  echo "image_sha256=${actual_sha}"
  echo "confirmation=${confirm}"
  echo
  echo "## preflight"
  "$PREFLIGHT_SCRIPT" "$VARIANT"
  echo
  echo "## reboot bootloader"
  adb -s "$SERIAL" reboot bootloader
  wait_for_fastboot
  assert_fastboot_var current-slot b
  assert_fastboot_var unlocked yes
  assert_fastboot_var is-userspace no
  echo
  echo "## flash super"
  fastboot -s "$SERIAL" flash super "$IMAGE"
  echo
  echo "## erase misc"
  fastboot -s "$SERIAL" erase misc
  echo
  echo "## reboot"
  fastboot -s "$SERIAL" reboot
  echo "result=${RESULT_NAME}"
} 2>&1 | tee "$flash_report"

{
  echo "# ${VARIANT} boot wait"
  echo "timestamp=$(date '+%Y-%m-%d %H:%M:%S')"
  wait_for_adb_device
  wait_for_boot_completed
  echo
  echo "## read-only verify"
  "$VERIFY_SCRIPT" --read-only
} 2>&1 | tee "$boot_report"

echo "Flash report: $flash_report"
echo "Boot report: $boot_report"
