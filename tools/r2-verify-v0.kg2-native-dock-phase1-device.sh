#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SERIAL="${SERIAL:-REDACTED_DEVICE_SERIAL}"
AAPT2="${AAPT2:-${ROOT_DIR}/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/aapt2}"
APKSIGNER="${APKSIGNER:-${ROOT_DIR}/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/apksigner}"
JAVA="${JAVA:-/opt/homebrew/opt/openjdk@21/bin/java}"
ROOT_HELPER="${ROOT_HELPER:-${ROOT_DIR}/tools/r2-root.sh}"

VARIANT="${VARIANT:-v0.kg2-native-dock-phase1}"
RESULT_NAME="${RESULT_NAME:-PASS_READ_ONLY_V0KG2_NATIVE_DOCK_PHASE1}"
EXPECTED_VERSION_CODE="${EXPECTED_VERSION_CODE:-70}"
EXPECTED_VERSION_NAME="${EXPECTED_VERSION_NAME:-0.7.19}"
EXPECTED_APK_SHA256="${EXPECTED_APK_SHA256:-2530b995fc2d0d17ea55a92e0d9bb71b4d9ea3ef1c06208aec19acb402c2f137}"
EXPECTED_SIGNER_SHA256="${EXPECTED_SIGNER_SHA256:-78d0cf96562b267e3498594278a9db14bdaa6d8e0b381a996f3b5729008af060}"
SMARTISAX_APK_PATH="${SMARTISAX_APK_PATH:-/system/priv-app/SmartisaxShell/SmartisaxShell.apk}"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
WORK_DIR="${ROOT_DIR}/hard-rom/work/${VARIANT}/device-read-only-$(date '+%Y%m%d-%H%M%S')"

usage() {
  cat <<USAGE
Usage:
  $(basename "$0") --read-only

Runs only after a separately confirmed ${VARIANT} B-slot flash. It
reads boot, slot, root/SELinux, launcher/keyguard, package, APK, signer, and
four-ABI evidence. It never flashes, reboots, erases misc, starts services, or
changes /data.
USAGE
}

die() { echo "error: $*" >&2; exit 1; }
need_executable() { [ -x "$1" ] || die "missing executable: $1"; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }

verify_device() {
  local report device_apk device_sha boot_completed slot_suffix bootanim
  mkdir -p "$WORK_DIR" "$INSPECT_DIR"
  report="${INSPECT_DIR}/verify-${VARIANT}-device-read-only-$(date '+%Y%m%d-%H%M%S').txt"

  {
    echo "# ${VARIANT} device read-only verification"
    echo "serial=${SERIAL}"
    echo "boundary=read-only device verification; no flash, no reboot, no misc erase, no /data mutation"
    echo

    command -v adb >/dev/null 2>&1 || die "missing adb"
    need_executable "$AAPT2"
    need_executable "$APKSIGNER"
    need_executable "$JAVA"
    need_executable "$ROOT_HELPER"

    adb -s "$SERIAL" wait-for-device
    boot_completed="$(adb -s "$SERIAL" shell getprop sys.boot_completed | tr -d '\r')"
    slot_suffix="$(adb -s "$SERIAL" shell getprop ro.boot.slot_suffix | tr -d '\r')"
    bootanim="$(adb -s "$SERIAL" shell getprop init.svc.bootanim | tr -d '\r')"
    printf 'sys.boot_completed=%s\nro.boot.slot_suffix=%s\ninit.svc.bootanim=%s\n' \
      "$boot_completed" "$slot_suffix" "$bootanim"
    [ "$boot_completed" = "1" ] || die "device boot is incomplete"
    [ "$slot_suffix" = "_b" ] || die "device is not booted from slot B"
    [ "$bootanim" = "stopped" ] || die "device boot animation is not stopped"

    "$ROOT_HELPER" cmd 'id; getenforce' | tr -d '\r' > "${WORK_DIR}/root-selinux.txt"
    cat "${WORK_DIR}/root-selinux.txt"
    grep -Eq '(^|[[:space:]])uid=0\(root\)' "${WORK_DIR}/root-selinux.txt" || die "root probe did not return uid=0"
    grep -qx 'Enforcing' "${WORK_DIR}/root-selinux.txt" || die "SELinux is not Enforcing"

    adb -s "$SERIAL" shell 'cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME' \
      | tr -d '\r' > "${WORK_DIR}/home.txt"
    cat "${WORK_DIR}/home.txt"
    grep -q 'com.smartisax.browser/.ShellActivity' "${WORK_DIR}/home.txt" || die "Smartisax ShellActivity is not HOME"

    adb -s "$SERIAL" shell dumpsys window | tr -d '\r' > "${WORK_DIR}/window.txt"
    grep -E '^[[:space:]]*mCurrentFocus=' "${WORK_DIR}/window.txt" > "${WORK_DIR}/window-current-focus.txt" \
      || die "window current-focus evidence missing"
    grep -Eq '^[[:space:]]*mCurrentFocus=.*com\.smartisax\.browser/(\.ShellActivity|com\.smartisax\.browser\.ShellActivity)([[:space:]}]|$)' "${WORK_DIR}/window-current-focus.txt" \
      || die "Smartisax ShellActivity is not the current foreground"
    grep -E 'isKeyguardShowing' "${WORK_DIR}/window.txt" > "${WORK_DIR}/keyguard.txt" \
      || die "keyguard evidence missing"
    grep -Eq 'isKeyguardShowing=true' "${WORK_DIR}/keyguard.txt" \
      && die "keyguard is showing"
    grep -Eq 'isKeyguardShowing=false' "${WORK_DIR}/keyguard.txt" \
      || die "keyguard non-showing state is absent"
    cat "${WORK_DIR}/window-current-focus.txt" "${WORK_DIR}/keyguard.txt"

    adb -s "$SERIAL" shell 'pm path com.smartisax.browser' | tr -d '\r' > "${WORK_DIR}/active-package-path.txt"
    cat "${WORK_DIR}/active-package-path.txt"
    grep -Fx "package:${SMARTISAX_APK_PATH}" "${WORK_DIR}/active-package-path.txt" >/dev/null \
      || die "Smartisax active base APK is not the expected system APK"

    adb -s "$SERIAL" shell 'dumpsys package com.smartisax.browser | grep -E "versionCode=|versionName=|codePath=|resourcePath=|nativeLibraryDir=|primaryCpuAbi=" | head -n 80' \
      | tr -d '\r' > "${WORK_DIR}/package.txt"
    cat "${WORK_DIR}/package.txt"
    grep -q "versionCode=${EXPECTED_VERSION_CODE}" "${WORK_DIR}/package.txt" || die "Smartisax versionCode mismatch"
    grep -q "versionName=${EXPECTED_VERSION_NAME}" "${WORK_DIR}/package.txt" || die "Smartisax versionName mismatch"
    grep -q '/system/priv-app/SmartisaxShell' "${WORK_DIR}/package.txt" || die "Smartisax is not active from the system path"

    device_apk="${WORK_DIR}/SmartisaxShell-device.apk"
    adb -s "$SERIAL" exec-out "cat ${SMARTISAX_APK_PATH}" > "$device_apk"
    device_sha="$(sha256_one "$device_apk")"
    [ "$device_sha" = "$EXPECTED_APK_SHA256" ] || die "device Smartisax APK hash mismatch: ${device_sha}"
    echo "device_smartisax_apk_sha256=${device_sha}"
    PATH="$(dirname "$JAVA"):${PATH}" "$APKSIGNER" verify --verbose --print-certs --min-sdk-version 30 "$device_apk" > "${WORK_DIR}/apksigner.txt"
    grep -Fq 'Verified using v3 scheme (APK Signature Scheme v3): true' "${WORK_DIR}/apksigner.txt" || die "device APK is not v3 verified"
    grep -Fq 'Number of signers: 1' "${WORK_DIR}/apksigner.txt" || die "device APK does not have exactly one signer"
    grep -Fq "Signer #1 certificate SHA-256 digest: ${EXPECTED_SIGNER_SHA256}" "${WORK_DIR}/apksigner.txt" || die "device APK signer mismatch"
    "$AAPT2" dump badging "$device_apk" > "${WORK_DIR}/aapt2-badging.txt"
    grep -q "package: name='com.smartisax.browser' versionCode='${EXPECTED_VERSION_CODE}' versionName='${EXPECTED_VERSION_NAME}'" "${WORK_DIR}/aapt2-badging.txt" || die "device APK package identity mismatch"
    unzip -t "$device_apk" >/dev/null
    for abi in arm64-v8a armeabi-v7a x86 x86_64; do
      unzip -Z -1 "$device_apk" | grep -Fx "lib/${abi}/libjingle_peerconnection_so.so" >/dev/null \
        || die "device APK missing ${abi} WebRTC ABI"
    done
    echo "device_smartisax_identity_and_four_abis=ok"
    echo "result=${RESULT_NAME}"
  } 2>&1 | tee "$report"
  echo "Read-only verify report: $report"
}

case "${1:-}" in
  --read-only) verify_device ;;
  -h|--help|help|"") usage ;;
  *) usage >&2; exit 2 ;;
esac
