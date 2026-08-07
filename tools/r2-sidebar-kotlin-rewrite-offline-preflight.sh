#!/usr/bin/env bash
set -euo pipefail

# Local-only flash-readiness packet. Connected state remains a separate gate.

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
VARIANT="${VARIANT:-v0.sidebar-kotlin-rewrite}"
RESULT_TAG="${RESULT_TAG:-SIDEBAR_KOTLIN_REWRITE}"
APK_ARTIFACT_TAG="${APK_ARTIFACT_TAG:-sidebar-kotlin-rewrite}"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
CANDIDATE="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.sparse.img"
CANDIDATE_SHA256="${CANDIDATE_SHA256:-7c3aa9b707bf5cbf8f9716c998052e060e5d1034350fbfa69a6b8af4e1800eef}"
SYSTEM_B="${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.img"
SYSTEM_B_SHA256="${SYSTEM_B_SHA256:-92cbb921aa6880a07cacb91d8fce296a803e64ecce7f6c3f829b5b09e060d9c8}"
APK="${APK:-${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.${APK_ARTIFACT_TAG}-v2cert.apk}"
APK_SHA256="${APK_SHA256:-9dc5cf393e3985dd5f5c2b87e72f658229a6efac628192a5e44d9cb23e12969d}"
ACCEPTED_ROLLBACK="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.kg2-torch-observer-null-guard.sparse.img"
ACCEPTED_ROLLBACK_SHA256="160ce0055b33517db545e0c653d456b313f92c4449d0d22d9df56ccb50806362"
COLD_ROLLBACK="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.4-debloat-exact-current.sparse.img"
COLD_ROLLBACK_SHA256="313ec839f962a6ed5fddadc8c2180f40912b86da4c40f27f90bcb75e2fd4bfc5"
OFFLINE_VERIFIER="${OFFLINE_VERIFIER:-${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite.sh}"
DEVICE_VERIFIER="${DEVICE_VERIFIER:-${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-device.sh}"
POST_BOOT_VERIFY_COMMAND="${POST_BOOT_VERIFY_COMMAND:-tools/r2-verify-sidebar-kotlin-rewrite-device.sh --read-only}"
REPORT="${INSPECT_DIR}/preflight-${VARIANT}-offline-$(date '+%Y%m%d-%H%M%S').txt"

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-sidebar-kotlin-rewrite-offline-preflight.sh

Checks local candidate, rollback artifacts, and independent PASS evidence.
It does not inspect or touch a physical device.
USAGE
}

die() { echo "error: $*" >&2; exit 1; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }

check_hash() {
  local label="$1" path="$2" expected="$3" actual
  [ -f "$path" ] || die "missing ${label}: ${path}"
  actual="$(sha256_one "$path")"
  [ "$actual" = "$expected" ] \
    || die "${label} hash mismatch: actual=${actual} expected=${expected}"
  printf 'OK\t%s\t%s\t%s\n' "$label" "$actual" "$path"
}

latest_report() {
  find "$INSPECT_DIR" -maxdepth 1 -type f -name "$1" -exec stat -f '%m %N' {} \; \
    | sort -rn | sed -n '1s/^[0-9][0-9]* //p'
}

case "${1:-}" in
  "") ;;
  -h|--help|help) usage; exit 0 ;;
  *) usage >&2; exit 2 ;;
esac

mkdir -p "$INSPECT_DIR"
{
  echo "# ${VARIANT} offline flash preflight"
  echo "boundary=local artifacts only; no USB, no adb, no fastboot, no flash, no reboot, no erase"
  echo

  check_hash candidate_sparse "$CANDIDATE" "$CANDIDATE_SHA256"
  check_hash candidate_system_b "$SYSTEM_B" "$SYSTEM_B_SHA256"
  check_hash candidate_sidebar_apk "$APK" "$APK_SHA256"
  check_hash accepted_kg2_rollback "$ACCEPTED_ROLLBACK" "$ACCEPTED_ROLLBACK_SHA256"
  check_hash cold_v04_rollback "$COLD_ROLLBACK" "$COLD_ROLLBACK_SHA256"

  [ -x "$OFFLINE_VERIFIER" ] || die "offline verifier is unavailable"
  [ -x "$DEVICE_VERIFIER" ] || die "post-flash read-only verifier is unavailable"
  offline_report="$(latest_report "verify-${VARIANT}-offline-image-*.txt")"
  [ -n "$offline_report" ] || die "offline PASS report is missing"
  grep -Fq "result=PASS_OFFLINE_IMAGE_${RESULT_TAG}" "$offline_report" \
    || die "latest offline verification did not pass: ${offline_report}"
  grep -Fq 'frozen_retained_partitions=ok' "$offline_report" \
    || die "retained-partition evidence is missing"
  grep -Fq 'system_b_avb_fec_ext4=ok' "$offline_report" \
    || die "AVB/FEC/ext4 evidence is missing"
  grep -Fq 'candidate_kotlin_sidebar_signature_boundary=expected_invalid_carried_oem_block' "$offline_report" \
    || die "explicit APK signature-carrier risk boundary is missing"
  if [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_1" ] || \
    [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_2" ] || \
    [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_3" ] || \
    [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_4" ] || \
    [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_5" ]; then
    grep -Fq 'accessibility_observer_and_registration_retry=ok' "$offline_report" \
      || die "Sidebar .1 compatibility semantics evidence is missing"
  fi
  if [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_2" ] || \
    [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_3" ] || \
    [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_4" ] || \
    [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_5" ]; then
    grep -Fq 'app_strip_reorder_and_selection_limit=ok' "$offline_report" \
      || die "Sidebar .2 interaction-policy evidence is missing"
  fi
  if [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_3" ] || \
    [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_4" ] || \
    [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_5" ]; then
    grep -Fq 'stock_visual_shell_geometry_and_assets=ok' "$offline_report" \
      || die "Sidebar .3 visual-restoration evidence is missing"
  fi
  if [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_4" ] || \
    [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_5" ]; then
    grep -Fq 'black_background_padding_and_oem_task_geometry=ok' "$offline_report" \
      || die "Sidebar .4 visual-contract evidence is missing"
  fi
  if [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_5" ]; then
    grep -Fq 'stock_icon_frame_gap_and_three_tool_contracts=ok' "$offline_report" \
      || die "Sidebar .5 visual/tool evidence is missing"
  fi
  echo "OK\toffline_evidence\t${offline_report}"

  echo
  echo "result=PASS_OFFLINE_PREFLIGHT_${RESULT_TAG}"
  echo
  echo "connected_preflight=not_run_requires_explicit_device_access_confirmation"
  echo "flash=not_authorized"
  echo "required_exact_confirmation=确认刷入 ${VARIANT} B 槽"
  echo
  echo "future_fastboot_checks=fastboot -s REDACTED_DEVICE_SERIAL getvar current-slot; getvar unlocked; getvar is-userspace"
  echo "future_flash=fastboot -s REDACTED_DEVICE_SERIAL flash super hard-rom/build/super-otatrust-${VARIANT}.sparse.img"
  echo "future_misc_erase=fastboot -s REDACTED_DEVICE_SERIAL erase misc"
  echo "future_reboot=fastboot -s REDACTED_DEVICE_SERIAL reboot"
  echo "future_post_boot_verify=${POST_BOOT_VERIFY_COMMAND}"
  echo "accepted_rollback=hard-rom/build/super-otatrust-v0.kg2-torch-observer-null-guard.sparse.img"
} 2>&1 | tee "$REPORT"

echo "Offline preflight report: ${REPORT}"
