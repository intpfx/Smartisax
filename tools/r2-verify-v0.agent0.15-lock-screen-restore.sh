#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SERIAL="${SERIAL:-REDACTED_DEVICE_SERIAL}"
DEBUGFS="${DEBUGFS:-/opt/homebrew/opt/e2fsprogs/sbin/debugfs}"
AVBTOOL="${AVBTOOL:-${ROOT_DIR}/hard-rom/tools/avbtool.py}"
SPARSE_TOOL="${SPARSE_TOOL:-${ROOT_DIR}/tools/r2-sparse-partition-patch.py}"
APKTOOL="${APKTOOL:-${ROOT_DIR}/third_party/apktool/apktool_3.0.2.jar}"
JAVA="${JAVA:-/opt/homebrew/opt/openjdk/bin/java}"
AAPT="${AAPT:-${ROOT_DIR}/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/aapt}"
ROOT_HELPER="${ROOT_HELPER:-${ROOT_DIR}/tools/r2-root.sh}"

VARIANT="v0.agent0.15-lock-screen-restore"
EXPECTED_VERSION_CODE="67"
EXPECTED_VERSION_NAME="0.7.16"
OFFLINE_RESULT_NAME="PASS_OFFLINE_IMAGE_V0AGENT015_LOCK_SCREEN_RESTORE"
READ_ONLY_RESULT_NAME="PASS_READ_ONLY_V0AGENT015_LOCK_SCREEN_RESTORE"

SYSTEM_B_EXTENT="system_b=8306688:6217336"
SYSTEM_B_PARTITION_SIZE=3183276032
SYSTEM_B_EXT4_SIZE=3132964864
SMARTISAX_APK_PATH="/system/priv-app/SmartisaxShell/SmartisaxShell.apk"
PRIVAPP_XML_PATH="/system/etc/permissions/privapp-permissions-com.smartisax.browser.xml"
WEBRTC_ARM64_SO_PATH="/system/priv-app/SmartisaxShell/lib/arm64/libjingle_peerconnection_so.so"
WEBRTC_ARM_SO_PATH="/system/priv-app/SmartisaxShell/lib/arm/libjingle_peerconnection_so.so"
SIDEBAR_IMAGE_PATH="/system/priv-app/Sidebar/Sidebar.apk"
SERVICES_JAR_PATH="/system/framework/services.jar"

INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
WORK_DIR="${ROOT_DIR}/hard-rom/work/${VARIANT}/verify"
SUPER_MANIFEST="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.SHA256SUMS.txt"
SYSTEM_MANIFEST="${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.SHA256SUMS.txt"
SUPER_SPARSE="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.sparse.img"
SYSTEM_B_IMG="${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.img"
LOCAL_SMARTISAX_APK="${ROOT_DIR}/hard-rom/build/apk/SmartisaxShell.apk"

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-verify-v0.agent0.15-lock-screen-restore.sh --offline-image
  tools/r2-verify-v0.agent0.15-lock-screen-restore.sh --read-only

--offline-image verifies the built sparse/system_b image and dumped Smartisax
APK. It does not touch a device.

--read-only verifies the flashed device package state without changing /data,
rebooting, or starting Portal.
USAGE
}

die() { echo "error: $*" >&2; exit 1; }
need_file() { [ -f "$1" ] || die "missing file: $1"; }
need_executable() { [ -x "$1" ] || die "missing executable: $1"; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }

manifest_value() {
  local manifest="$1" key="$2"
  awk -F= -v k="$key" '$1 == k {print substr($0, length(k) + 2); exit}' "$manifest"
}

check_manifest_hash() {
  local manifest="$1" label="$2" path="$3" key="$4" expected actual
  need_file "$manifest"
  expected="$(manifest_value "$manifest" "$key")"
  [ -n "$expected" ] || die "manifest missing ${key}: ${manifest}"
  need_file "$path"
  actual="$(sha256_one "$path")"
  [ "$actual" = "$expected" ] || die "${label} hash mismatch: actual=${actual} expected=${expected}"
  printf '%s\tsha256=%s\t%s\n' "$label" "$actual" "$path"
}

debugfs_path_exists() {
  local image="$1" path="$2" output
  output="$("$DEBUGFS" -R "stat ${path}" "$image" 2>&1 || true)"
  ! grep -q "File not found" <<<"$output"
}

debugfs_dump() {
  local image="$1" src="$2" dst="$3"
  rm -f "$dst"
  "$DEBUGFS" -R "dump ${src} ${dst}" "$image" >/dev/null 2>&1
  need_file "$dst"
}

verify_avb_fec() {
  local image="$1" info="${WORK_DIR}/system-b-avb-info.txt"
  python3 "$AVBTOOL" info_image --image "$image" > "$info"
  grep -q "Image size:               ${SYSTEM_B_PARTITION_SIZE} bytes" "$info" || die "system_b AVB image size mismatch"
  grep -q "Original image size:      ${SYSTEM_B_EXT4_SIZE} bytes" "$info" || die "system_b AVB original image size mismatch"
  grep -q "FEC num roots:         2" "$info" || die "system_b lost FEC roots"
  echo "system_b_avb_fec=ok"
}

verify_apk() {
  local apk="$1" decode_dir="$2"
  rm -rf "$decode_dir"
  mkdir -p "$(dirname "$decode_dir")"

  "$AAPT" dump badging "$apk" > "${WORK_DIR}/smartisax-aapt-badging.txt"
  grep -q "package: name='com.smartisax.browser' versionCode='${EXPECTED_VERSION_CODE}' versionName='${EXPECTED_VERSION_NAME}'" "${WORK_DIR}/smartisax-aapt-badging.txt" \
    || die "Smartisax package identity mismatch"
  grep -q "native-code: 'arm64-v8a' 'armeabi-v7a'" "${WORK_DIR}/smartisax-aapt-badging.txt" \
    || die "Smartisax native-code ABI mismatch"

  unzip -t "$apk" >/dev/null
  unzip -l "$apk" > "${WORK_DIR}/smartisax-zip-list.txt"
  grep -q 'assets/shell/index.html' "${WORK_DIR}/smartisax-zip-list.txt" || die "missing shell index"
  grep -q 'assets/shell/shell.css' "${WORK_DIR}/smartisax-zip-list.txt" || die "missing shell css"
  grep -q 'assets/shell/shell.js' "${WORK_DIR}/smartisax-zip-list.txt" || die "missing shell js"
  grep -q 'assets/shell/vendor/maplibre-gl.js' "${WORK_DIR}/smartisax-zip-list.txt" || die "missing MapLibre JS vendor asset"
  grep -q 'assets/shell/vendor/maplibre-gl.css' "${WORK_DIR}/smartisax-zip-list.txt" || die "missing MapLibre CSS vendor asset"
  grep -q 'lib/arm64-v8a/libjingle_peerconnection_so.so' "${WORK_DIR}/smartisax-zip-list.txt" || die "missing arm64 WebRTC lib"
  grep -q 'lib/armeabi-v7a/libjingle_peerconnection_so.so' "${WORK_DIR}/smartisax-zip-list.txt" || die "missing arm WebRTC lib"

  PATH="$(dirname "$JAVA"):${PATH}" "$JAVA" -jar "$APKTOOL" d -f "$apk" -o "$decode_dir" >/dev/null
  grep -q 'android:hardwareAccelerated="true"' "${decode_dir}/AndroidManifest.xml" || die "hardware acceleration missing"
  grep -q 'android.permission.ACCESS_FINE_LOCATION' "${decode_dir}/AndroidManifest.xml" || die "fine location permission missing"
  for permission in \
    CHANGE_WIFI_STATE \
    CHANGE_NETWORK_STATE \
    BLUETOOTH_ADMIN \
    CAMERA \
    MODIFY_PHONE_STATE \
    TETHER_PRIVILEGED \
    DEVICE_POWER \
    CONTROL_WIFI_DISPLAY \
    CONFIGURE_DISPLAY_BRIGHTNESS \
    WRITE_SETTINGS \
    WRITE_SECURE_SETTINGS \
    INJECT_EVENTS; do
    grep -q "android.permission.${permission}" "${decode_dir}/AndroidManifest.xml" \
      || die "quick toggle permission missing: ${permission}"
  done

  grep -q '0.7.16 / 67' "${decode_dir}/assets/shell/shell.js" || die "Shell settings version readout mismatch"
  grep -q 'getQuickToggleStatus' "${decode_dir}/assets/shell/shell.js" || die "Shell JS does not call quick toggle status bridge"
  grep -q 'toggleQuickControl' "${decode_dir}/assets/shell/shell.js" || die "Shell JS does not call quick toggle action bridge"
  grep -q 'setQuickBrightness' "${decode_dir}/assets/shell/shell.js" || die "Shell JS does not call quick brightness bridge"
  grep -q 'quick-toggle-grid' "${decode_dir}/assets/shell/shell.css" || die "quick toggle grid CSS missing"
  grep -q 'quick-brightness-slider' "${decode_dir}/assets/shell/shell.css" || die "quick brightness slider CSS missing"
  grep -q 'touch-action: pan-y' "${decode_dir}/assets/shell/shell.css" || die "quick toggle Android pan-y scroll CSS missing"
  grep -q -- '-webkit-overflow-scrolling: touch' "${decode_dir}/assets/shell/shell.css" || die "quick toggle momentum scroll CSS missing"
  grep -q 'touchstart' "${decode_dir}/assets/shell/shell.js" || die "dock handle touch fallback missing"
  grep -q 'settings.section.quick' "${decode_dir}/assets/shell/index.html" || die "quick switch section missing"
  for key in \
    wifi \
    mobileData \
    bluetooth \
    location \
    autoBrightness \
    keepScreenOn \
    protectEyes \
    readingMode \
    hotspot \
    wirelessTnt \
    autoRotate \
    dnd \
    powerSave \
    vibrate \
    mute \
    flashlight \
    airplane \
    recordScreen \
    screenshot \
    lockScreen; do
    grep -q "key: \"${key}\"" "${decode_dir}/assets/shell/shell.js" || die "quick toggle JS key missing: ${key}"
    grep -R -q "\"${key}\"" "${decode_dir}/smali" || die "quick toggle native key missing: ${key}"
  done
  for label in \
    '5R Wi-Fi' \
    '蜂窝移动数据' \
    '蓝牙' \
    '定位服务' \
    '自动亮度' \
    '屏幕常亮' \
    '夜间护眼' \
    '阅读模式' \
    '个人热点' \
    '无线 TNT' \
    '自动旋转屏幕' \
    '防打扰模式' \
    '省电模式' \
    '振动' \
    '静音' \
    '手电筒' \
    '飞行模式' \
    '录屏模式' \
    '屏幕截图' \
    '一键锁屏'; do
    grep -q "$label" "${decode_dir}/assets/shell/shell.js" || die "quick toggle label missing: ${label}"
  done
  grep -q 'getHeadingStatus' "${decode_dir}/assets/shell/shell.js" || die "Shell JS does not call Native heading bridge"
  grep -q 'user-location-marker' "${decode_dir}/assets/shell/shell.css" || die "location marker CSS missing"
  grep -q 'user-location-bearing::before' "${decode_dir}/assets/shell/shell.css" || die "heading bearing CSS missing"
  grep -q 'linear-gradient' "${decode_dir}/assets/shell/shell.css" || die "heading bearing gradient missing"
  grep -q 'maplibregl' "${decode_dir}/assets/shell/shell.js" || die "MapLibre runtime reference missing"
  grep -q 'OpenFreeMap / OpenStreetMap' "${decode_dir}/assets/shell/shell.js" || die "map attribution footer missing"
  if grep -q 'deviceorientation' "${decode_dir}/assets/shell/shell.js"; then
    die "Web deviceorientation listener regressed"
  fi
  if grep -q 'webkitCompassHeading' "${decode_dir}/assets/shell/shell.js"; then
    die "WebKit compass heading path regressed"
  fi

  grep -R -q 'getHeadingStatus' "${decode_dir}/smali" || die "Native bridge getHeadingStatus missing"
  grep -R -q 'getQuickToggleStatus' "${decode_dir}/smali" || die "Native bridge getQuickToggleStatus missing"
  grep -R -q 'toggleQuickControl' "${decode_dir}/smali" || die "Native bridge toggleQuickControl missing"
  grep -R -q 'setQuickBrightness' "${decode_dir}/smali" || die "Native bridge setQuickBrightness missing"
  grep -R -q 'screen_brightness_float' "${decode_dir}/smali" || die "native brightness setting bridge missing"
  grep -R -q 'screen_brightness_mode' "${decode_dir}/smali" || die "native auto-brightness setting bridge missing"
  grep -R -q 'screen_off_timeout_back_up' "${decode_dir}/smali" || die "native keep-screen-on timeout backup marker missing"
  grep -R -q 'com.android.internal.view.RotationPolicy' "${decode_dir}/smali" || die "native rotation policy bridge missing"
  grep -R -q 'airplane_mode_on' "${decode_dir}/smali" || die "native airplane-mode state bridge missing"
  grep -R -q 'setWifiEnabled' "${decode_dir}/smali" || die "native Wi-Fi bridge missing"
  grep -R -q 'svc wifi' "${decode_dir}/smali" || die "native Wi-Fi root fallback missing"
  grep -R -q 'setDataEnabled' "${decode_dir}/smali" || die "native mobile-data bridge missing"
  grep -R -q 'svc data' "${decode_dir}/smali" || die "native mobile-data root fallback missing"
  grep -R -q 'setBluetoothEnabled' "${decode_dir}/smali" || die "native Bluetooth bridge missing"
  grep -R -q 'location_mode' "${decode_dir}/smali" || die "native location setting bridge missing"
  grep -R -q 'protect_eyes_enable' "${decode_dir}/smali" || die "native protect-eyes state bridge missing"
  grep -R -q 'com.smartisanos.action.PROTECT_EYES_TIMER' "${decode_dir}/smali" || die "native protect-eyes service bridge missing"
  grep -R -q 'read_mode_enable' "${decode_dir}/smali" || die "native reading-mode setting bridge missing"
  grep -R -q 'setReadMode' "${decode_dir}/smali" || die "native reading-mode provider bridge missing"
  grep -R -q 'getWifiApState' "${decode_dir}/smali" || die "native hotspot state bridge missing"
  grep -R -q 'startTetheredHotspot' "${decode_dir}/smali" || die "native hotspot enable bridge missing"
  grep -R -q 'stopSoftAp' "${decode_dir}/smali" || die "native hotspot disable bridge missing"
  grep -R -q 'wifi_display_on' "${decode_dir}/smali" || die "native wireless TNT setting bridge missing"
  grep -R -q 'WifiDisplaySettingsActivity' "${decode_dir}/smali" || die "native wireless TNT settings bridge missing"
  grep -R -q 'disconnectWifiDisplay' "${decode_dir}/smali" || die "native wireless TNT disconnect bridge missing"
  grep -R -q 'accelerometer_rotation' "${decode_dir}/smali" || die "native auto-rotate fallback missing"
  grep -R -q 'NoDisturbOn' "${decode_dir}/smali" || die "native DND setting bridge missing"
  grep -R -q 'com.smartisanos.disturbbutton.update' "${decode_dir}/smali" || die "native DND broadcast missing"
  grep -R -q 'setPowerSaveModeEnabled' "${decode_dir}/smali" || die "native power-save bridge missing"
  grep -R -q 'global_vibration_enabled' "${decode_dir}/smali" || die "native vibrate setting bridge missing"
  grep -R -q 'com.smartisanos.statusbar.switch_mobile_mode' "${decode_dir}/smali" || die "native mobile-data keyguard broadcast missing"
  grep -R -q 'com.smartisanos.statusbar.switch_airplane_mode' "${decode_dir}/smali" || die "native airplane keyguard broadcast missing"
  grep -q 'Smartisax 快捷开关' "${decode_dir}/res/values/strings.xml" || die "quick notification channel string missing"
  grep -R -q 'volume_panel_mute_enable' "${decode_dir}/smali" || die "native mute setting bridge missing"
  grep -R -q 'setTorchMode' "${decode_dir}/smali" || die "native flashlight bridge missing"
  grep -R -q 'torch_state' "${decode_dir}/smali" || die "native flashlight state bridge missing"
  grep -R -q 'screen_recorder_show_status' "${decode_dir}/smali" || die "native screen recorder status bridge missing"
  grep -R -q 'screen_recorder_show_in_ext' "${decode_dir}/smali" || die "native screen recorder ext-mode guard missing"
  grep -R -q 'isUserUnlocked' "${decode_dir}/smali" || die "native user-unlocked quick action guard missing"
  grep -R -q 'screenshot_chord_scheduled' "${decode_dir}/smali" || die "native screenshot action bridge missing"
  grep -R -q 'screenshot_already_running' "${decode_dir}/smali" || die "native screenshot duplicate guard missing"
  grep -R -q 'lock_screen_scheduled' "${decode_dir}/smali" || die "native lock-screen scheduled action missing"
  grep -R -q 'lock_screen=go_to_sleep' "${decode_dir}/smali" || die "native lock-screen goToSleep marker missing"
  grep -R -q 'goToSleep' "${decode_dir}/smali" || die "native lock-screen PowerManager path missing"
  grep -R -q 'input keyevent 26' "${decode_dir}/smali" || die "native lock-screen power-key root fallback missing"
  if grep -R -q 'setTurnScreenOn' "${decode_dir}/smali"; then
    die "ShellActivity turn-screen-on flag regressed"
  fi
  if grep -R -q 'keepShellVisibleDuringPortal' "${decode_dir}/smali"; then
    die "ShellActivity unconditional keep-screen-on helper regressed"
  fi
  echo "lock_screen_restore_semantics=ok"
  grep -R -q 'startHeadingProvider' "${decode_dir}/smali" || die "Native heading provider start missing"
  grep -R -q 'stopHeadingProvider' "${decode_dir}/smali" || die "Native heading provider stop missing"
  grep -R -q 'onSensorChanged' "${decode_dir}/smali" || die "SensorEventListener path missing"
  grep -R -q 'heading_sensor_unavailable' "${decode_dir}/smali" || die "heading unavailable JSON marker missing"
  grep -R -q 'native-libwebrtc-dtls-srtp-screen' "${decode_dir}/smali" || die "Portal native WebRTC marker missing"
  grep -R -q '/api/agent/status' "${decode_dir}/smali" || die "Agent status route missing"
  if grep -R -q '/api/input' "${decode_dir}/smali"; then
    die "forbidden HTTP input route regressed"
  fi

  echo "smartisax_apk_semantics=ok"
}

verify_offline() {
  mkdir -p "$WORK_DIR" "$INSPECT_DIR"
  local report="${INSPECT_DIR}/verify-${VARIANT}-offline-image-$(date '+%Y%m%d-%H%M%S').txt"
  {
    echo "# ${VARIANT} offline image verify"
    echo "timestamp=$(date '+%Y-%m-%d %H:%M:%S')"
    echo "boundary=offline verify only; no adb, no fastboot, no flash, no reboot, no /data mutation"
    echo
    need_executable "$DEBUGFS"
    need_file "$AVBTOOL"
    need_file "$SPARSE_TOOL"
    need_file "$APKTOOL"
    need_executable "$JAVA"
    need_executable "$AAPT"

    check_manifest_hash "$SUPER_MANIFEST" super_sparse "$SUPER_SPARSE" super_sparse_sha256
    check_manifest_hash "$SYSTEM_MANIFEST" system_b "$SYSTEM_B_IMG" system_b_sha256
    check_manifest_hash "$SYSTEM_MANIFEST" local_smartisax_apk "$LOCAL_SMARTISAX_APK" smartisax_apk_sha256
    "$SPARSE_TOOL" --source-sparse "$SUPER_SPARSE" --extent "$SYSTEM_B_EXTENT" --verify-image "system_b=${SYSTEM_B_IMG}"
    verify_avb_fec "$SYSTEM_B_IMG"

    for path in "$SMARTISAX_APK_PATH" "$PRIVAPP_XML_PATH" "$WEBRTC_ARM64_SO_PATH" "$WEBRTC_ARM_SO_PATH" "$SIDEBAR_IMAGE_PATH" "$SERVICES_JAR_PATH"; do
      debugfs_path_exists "$SYSTEM_B_IMG" "$path" || die "missing image path: ${path}"
      echo "image_path_present=${path}"
    done

    dumped_apk="${WORK_DIR}/SmartisaxShell-from-system.img.apk"
    debugfs_dump "$SYSTEM_B_IMG" "$SMARTISAX_APK_PATH" "$dumped_apk"
    expected_apk_sha="$(manifest_value "$SYSTEM_MANIFEST" smartisax_apk_sha256)"
    dumped_apk_sha="$(sha256_one "$dumped_apk")"
    [ "$dumped_apk_sha" = "$expected_apk_sha" ] || die "dumped Smartisax APK hash mismatch: ${dumped_apk_sha} expected ${expected_apk_sha}"
    echo "dumped_smartisax_apk_sha256=${dumped_apk_sha}"
    verify_apk "$dumped_apk" "${WORK_DIR}/smartisax-apk-decoded"

    echo "result=${OFFLINE_RESULT_NAME}"
  } 2>&1 | tee "$report"
  echo "Offline verify report: $report"
}

verify_read_only() {
  mkdir -p "$WORK_DIR" "$INSPECT_DIR"
  local report="${INSPECT_DIR}/verify-${VARIANT}-device-read-only-$(date '+%Y%m%d-%H%M%S').txt"
  {
    echo "# ${VARIANT} device read-only verify"
    echo "timestamp=$(date '+%Y-%m-%d %H:%M:%S')"
    echo "serial=${SERIAL}"
    echo "boundary=read-only device verify; no flash, no reboot, no /data mutation"
    echo
    command -v adb >/dev/null 2>&1 || die "missing adb"
    need_executable "$AAPT"
    need_executable "$JAVA"
    need_file "$APKTOOL"

    adb -s "$SERIAL" wait-for-device
    adb -s "$SERIAL" shell 'getprop sys.boot_completed; getprop ro.boot.slot_suffix; getprop init.svc.bootanim; getprop ro.boot.verifiedbootstate' | tr -d '\r'
    adb -s "$SERIAL" shell 'pm path com.smartisax.browser; dumpsys package com.smartisax.browser | grep -E "versionCode=|versionName=|codePath=|resourcePath=|nativeLibraryDir=|primaryCpuAbi=|pkgFlags=|privateFlags=" | head -n 80' | tr -d '\r' > "${WORK_DIR}/device-package.txt"
    cat "${WORK_DIR}/device-package.txt"
    grep -q "versionCode=${EXPECTED_VERSION_CODE}" "${WORK_DIR}/device-package.txt" || die "device Smartisax versionCode is not ${EXPECTED_VERSION_CODE}"
    grep -q "versionName=${EXPECTED_VERSION_NAME}" "${WORK_DIR}/device-package.txt" || die "device Smartisax versionName is not ${EXPECTED_VERSION_NAME}"
    grep -q "/system/priv-app/SmartisaxShell" "${WORK_DIR}/device-package.txt" || die "device is not using system SmartisaxShell path; an updated-system /data shadow may still be active"

    device_apk="${WORK_DIR}/SmartisaxShell-device.apk"
    adb -s "$SERIAL" exec-out "cat ${SMARTISAX_APK_PATH}" > "$device_apk"
    need_file "$device_apk"
    expected_apk_sha="$(manifest_value "$SYSTEM_MANIFEST" smartisax_apk_sha256)"
    device_apk_sha="$(sha256_one "$device_apk")"
    [ "$device_apk_sha" = "$expected_apk_sha" ] || die "device Smartisax system APK hash mismatch: ${device_apk_sha} expected ${expected_apk_sha}"
    echo "device_smartisax_apk_sha256=${device_apk_sha}"
    verify_apk "$device_apk" "${WORK_DIR}/smartisax-device-apk-decoded"

    if [ -x "$ROOT_HELPER" ]; then
      "$ROOT_HELPER" status || true
    fi
    echo "result=${READ_ONLY_RESULT_NAME}"
  } 2>&1 | tee "$report"
  echo "Read-only verify report: $report"
}

case "${1:-}" in
  --offline-image)
    verify_offline
    ;;
  --read-only)
    verify_read_only
    ;;
  -h|--help|help|"")
    usage
    ;;
  *)
    usage >&2
    exit 2
    ;;
esac
