#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SERIAL="${SERIAL:-REDACTED_DEVICE_SERIAL}"
DEBUGFS="${DEBUGFS:-/opt/homebrew/opt/e2fsprogs/sbin/debugfs}"
E2FSCK="${E2FSCK:-/opt/homebrew/opt/e2fsprogs/sbin/e2fsck}"
AVBTOOL="${AVBTOOL:-${ROOT_DIR}/hard-rom/tools/avbtool.py}"
SPARSE_TOOL="${SPARSE_TOOL:-${ROOT_DIR}/tools/r2-sparse-partition-patch.py}"
SIMG2IMG="${SIMG2IMG:-${ROOT_DIR}/third_party/lpunpack_and_lpmake_cmake/bin/simg2img}"
LPDUMP="${LPDUMP:-${ROOT_DIR}/third_party/lpunpack_and_lpmake_cmake/bin/lpdump}"
AAPT="${AAPT:-${HOME}/Library/Android/sdk/build-tools/36.0.0/aapt}"
SIGCHECK="${SIGCHECK:-${ROOT_DIR}/tools/r2-apk-signature-boundary-check.sh}"
KEYTOOL="${KEYTOOL:-/opt/homebrew/opt/openjdk/bin/keytool}"
APK_VERIFIER="${APK_VERIFIER:-${ROOT_DIR}/tools/r2-verify-keyguard-noop-apk.sh}"
ROOT_HELPER="${ROOT_HELPER:-${ROOT_DIR}/tools/r2-root.sh}"

VARIANT="${VARIANT:-v0.kg2-keyguard-noop-on-agent016}"
SOURCE_VARIANT="${SOURCE_VARIANT:-v0.agent0.16.1-portal-stop-status}"
SOURCE_SYSTEM_B="${SOURCE_SYSTEM_B:-${ROOT_DIR}/hard-rom/build/system-otatrust-v0.agent0.16.1-portal-stop-status.img}"
SOURCE_SYSTEM_B_SHA256="${SOURCE_SYSTEM_B_SHA256:-177213addb030991a199cc1e1a3e143bc908c842aec8ac3dcfc478bd3ef71902}"
SOURCE_SPARSE="${SOURCE_SPARSE:-${ROOT_DIR}/hard-rom/build/super-otatrust-v0.agent0.16.1-portal-stop-status.sparse.img}"
SOURCE_SPARSE_SHA256="${SOURCE_SPARSE_SHA256:-cd917ecce2f03a453f963d35ddaff03a79497e0e226bae7a736473a8625c4d74}"
SYSTEM_B_IMG="${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.img"
SYSTEM_B_SHA256="${SYSTEM_B_SHA256:-aa58b256a3ea7fb5b4921cc51120d1ff1c80d41385980330204c89d6ab435ffc}"
SUPER_SPARSE="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.sparse.img"
SUPER_SPARSE_SHA256="${SUPER_SPARSE_SHA256:-23785e8c540f80cf983269d9c3cd81a5584c3d0c59fa0a77644b81b52ffebec8}"
RAW_SUPER_SHA256="${RAW_SUPER_SHA256:-9ff6a7be61b5ac056c8b5ba607d023c45e2fb1034d8567d4e58c0a6a8edd8718}"
LPDUMP_SLOT0_SHA256="917f21938a2b4fe642a7b07f454115b72448f02979aeaca94714f02125530cf8"
LPDUMP_SLOT1_SHA256="7d754c174a148afb79e2593b47ba3e5c3aeae1e03e9b2bc75a93cc45a31f47d7"
SYSTEM_MANIFEST="${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.SHA256SUMS.txt"
SUPER_MANIFEST="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.SHA256SUMS.txt"
STOCK_APK="${ROOT_DIR}/hard-rom/build/apk/KeyguardSmartisan-stock-from-agent016.apk"
PROBE_APK="${PROBE_APK:-${ROOT_DIR}/hard-rom/build/apk/KeyguardSmartisan-noop-on-agent016.apk}"

EXPECTED_STOCK_APK_SHA256="a6d0763133926055d3703f4e9fcb7a2a0b7e73c88486e53e5f564bf906d7e051"
EXPECTED_PROBE_APK_SHA256="${EXPECTED_PROBE_APK_SHA256:-4344149d3bd89e298336adfcbe0b8d8b4ca978064612eaeae82abd58e12a8803}"
EXPECTED_SMARTISAX_APK_SHA256="328ba67a238131bb22fa01521206df589fd86459e976735214b3b3e6ddd488a2"
EXPECTED_SIDEBAR_APK_SHA256="2ceb4dca8d6e9b2c709cf19064b064d3376e24a12190592ca3cf969cdf6206af"
EXPECTED_SERVICES_JAR_SHA256="3c2775dca94a7893901d89e095d2ac1932687e5b92795dc8b4dcb5d72b67f909"
SMARTISAN_CERT_SHA256="99:CB:9A:0E:CE:39:C4:30:1E:22:15:0E:5D:72:38:EE:9B:40:73:04:20:54:C6:0B:AA:FD:68:F3:A7:C5:75:74"

SYSTEM_B_EXTENT="system_b=8306688:6217336"
SYSTEM_B_PARTITION_SIZE=3183276032
SYSTEM_B_EXT4_SIZE=3132964864
KEYGUARD_DIR="/system/priv-app/KeyguardSmartisan"
KEYGUARD_APK_PATH="${KEYGUARD_DIR}/KeyguardSmartisan.apk"
HELD_APK_PATH="${KEYGUARD_DIR}/.KeyguardSmartisan.apk.smartisax-kg2-stock-held"
TEMP_APK_PATH="${KEYGUARD_DIR}/.KeyguardSmartisan.apk.smartisax-kg2-probe-tmp"
PACKAGE_DIR_MTIME_HEX="${PACKAGE_DIR_MTIME_HEX:-0x6a5b78d0}"
EXT4_FIXED_TIME_EPOCH="${EXT4_FIXED_TIME_EPOCH:-1784379600}"
MAGIC_LOGICAL_BLOCK=9931
KEYGUARD_MANIFEST_HASH_KEY="${KEYGUARD_MANIFEST_HASH_KEY:-keyguard_probe_sha256}"
EXPECTED_FREE_BLOCKS="${EXPECTED_FREE_BLOCKS:-159}"
EXPECTED_PUBLIC_INODE="${EXPECTED_PUBLIC_INODE:-}"
EXPECTED_HELD_INODE="${EXPECTED_HELD_INODE:-}"
EXPECTED_PUBLIC_ETB="${EXPECTED_PUBLIC_ETB:-}"
EXPECTED_HELD_ETB="${EXPECTED_HELD_ETB:-}"
EXTRA_ISOLATED_LOGICAL_BLOCKS="${EXTRA_ISOLATED_LOGICAL_BLOCKS:-}"
EXPECTED_JAR_SIGNATURE_MODE="${EXPECTED_JAR_SIGNATURE_MODE:-valid}"
OFFLINE_RESULT="${OFFLINE_RESULT:-PASS_OFFLINE_IMAGE_V0KG2_KEYGUARD_NOOP_ON_AGENT016}"
READ_ONLY_RESULT="${READ_ONLY_RESULT:-PASS_READ_ONLY_V0KG2_KEYGUARD_NOOP_ON_AGENT016}"

INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
WORK_DIR="${ROOT_DIR}/hard-rom/work/${VARIANT}/verify"
RAW_SUPER_VERIFY=""

trap 'rm -f "${RAW_SUPER_VERIFY:-}"' EXIT

usage() {
  cat <<'USAGE'
Usage:
  Keyguard verifier wrapper --offline-apk
  Keyguard verifier wrapper --offline-image
  Keyguard verifier wrapper --read-only

The two offline modes do not access the phone. --read-only is only for use
after a separately confirmed flash and does not reboot or modify /data.
USAGE
}

die() { echo "error: $*" >&2; exit 1; }
need_file() { [ -f "$1" ] || die "missing file: $1"; }
need_executable() { [ -x "$1" ] || die "missing executable: $1"; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }
size_bytes() { stat -f %z "$1" 2>/dev/null || stat -c %s "$1"; }
read_u32_le() { od -An -tu4 -j "$2" -N 4 "$1" | tr -d '[:space:]'; }

require_hash() {
  local path="$1" expected="$2" actual
  need_file "$path"
  actual="$(sha256_one "$path")"
  [ "$actual" = "$expected" ] \
    || die "hash mismatch for ${path}: actual=${actual} expected=${expected}"
}

manifest_value() {
  awk -F= -v k="$2" '$1 == k {print substr($0, length(k) + 2); exit}' "$1"
}

debugfs_path_exists() {
  local image="$1" path="$2" output
  output="$("$DEBUGFS" -R "stat ${path}" "$image" 2>&1 || true)"
  ! grep -q 'File not found' <<<"$output"
}

debugfs_stat() { "$DEBUGFS" -R "stat $2" "$1" 2>/dev/null; }
debugfs_inode() { debugfs_stat "$1" "$2" | awk '$1 == "Inode:" {print $2; exit}'; }
debugfs_etb0() {
  debugfs_stat "$1" "$2" | sed -n 's/.*(ETB0):\([0-9][0-9]*\).*/\1/p' | head -1
}
debugfs_bmap() {
  "$DEBUGFS" -R "bmap $2 $3" "$1" 2>/dev/null | awk '/^[0-9]+$/ {print; exit}'
}
debugfs_stat_value() {
  "$DEBUGFS" -R stats "$1" 2>/dev/null \
    | awk -F: -v k="$2" '$1 == k {gsub(/^[ \t]+/, "", $2); print $2; exit}'
}
debugfs_mtime_hex() {
  debugfs_stat "$1" "$2" | awk '$1 == "mtime:" {sub(/:.*/, "", $2); print $2; exit}'
}
debugfs_dump() {
  local image="$1" path="$2" out="$3"
  rm -f "$out"
  "$DEBUGFS" -R "dump ${path} ${out}" "$image" >/dev/null 2>&1
  need_file "$out"
}

verify_regular_file_metadata() {
  local image="$1" path="$2" label="$3"
  local stat_file="${WORK_DIR}/${label}.stat.txt"
  debugfs_stat "$image" "$path" > "$stat_file"
  grep -q 'Type: regular.*Mode:  0644' "$stat_file" || die "${path} mode is not 0644"
  grep -q 'User:[[:space:]]*0[[:space:]]*Group:[[:space:]]*0' "$stat_file" \
    || die "${path} owner is not 0:0"
  grep -q 'Size: 40885858' "$stat_file" || die "${path} size changed"
  grep -Fq 'security.selinux (26) = "u:object_r:system_file:s0' "$stat_file" \
    || die "${path} SELinux context changed"
}

verify_image_hash() {
  local image="$1" path="$2" expected="$3" label="$4"
  local dumped="${WORK_DIR}/${label}"
  debugfs_dump "$image" "$path" "$dumped"
  require_hash "$dumped" "$expected"
  echo "${label}_sha256=${expected}"
}

compare_source_file() {
  local path="$1" label="$2"
  local source_dump="${WORK_DIR}/source-${label}"
  local candidate_dump="${WORK_DIR}/candidate-${label}"
  debugfs_dump "$SOURCE_SYSTEM_B" "$path" "$source_dump"
  debugfs_dump "$SYSTEM_B_IMG" "$path" "$candidate_dump"
  cmp -s "$source_dump" "$candidate_dump" || die "retained file changed: ${path}"
  echo "retained_${label}_sha256=$(sha256_one "$candidate_dump")"
}

verify_manifest_hash_lines() {
  local manifest="$1" label="$2"
  local sums="${WORK_DIR}/${label}.sha256-lines"
  grep -E '^[0-9a-f]{64}  ' "$manifest" > "$sums"
  [ -s "$sums" ] || die "manifest contains no sha256 lines: ${manifest}"
  shasum -a 256 -c "$sums" >/dev/null
  echo "${label}_hash_lines=ok"
}

verify_avb_fec() {
  local info="${WORK_DIR}/system-b-avb-info.txt"
  python3 "$AVBTOOL" info_image --image "$SYSTEM_B_IMG" > "$info"
  grep -q "Image size:               ${SYSTEM_B_PARTITION_SIZE} bytes" "$info" \
    || die "system_b AVB image size mismatch"
  grep -q "Original image size:      ${SYSTEM_B_EXT4_SIZE} bytes" "$info" \
    || die "system_b AVB original image size mismatch"
  grep -q 'FEC num roots:         2' "$info" || die "system_b lost FEC roots"
  echo "system_b_avb_fec=ok"
}

verify_candidate_signature() {
  local apk="$1" output="$2"
  local cert_rsa="${output}.CERT.RSA" cert_text="${output}.cert.txt"
  need_executable "$KEYTOOL"
  "$SIGCHECK" "$apk" > "$output"
  unzip -p "$apk" META-INF/CERT.RSA > "$cert_rsa"
  "$KEYTOOL" -printcert -file "$cert_rsa" > "$cert_text" 2>&1
  grep -Fq "$SMARTISAN_CERT_SHA256" "$cert_text" \
    || die "candidate lost the original Smartisan certificate"
  case "$EXPECTED_JAR_SIGNATURE_MODE" in
    valid)
      grep -q '^jarsigner_status=0$' "$output" \
        || die "candidate v1/JAR signature verification failed"
      ;;
    classes2-digest-invalid)
      if grep -q '^jarsigner_status=0$' "$output"; then
        die "behavior APK unexpectedly retained a valid classes2.dex digest"
      fi
      grep -q 'digest error for classes2.dex' "$output" \
        || die "behavior APK signature failure is not limited to classes2.dex"
      ;;
    *) die "unsupported EXPECTED_JAR_SIGNATURE_MODE: ${EXPECTED_JAR_SIGNATURE_MODE}" ;;
  esac
}

verify_raw_layout() {
  local built_slot0="${SUPER_SPARSE}.lpdump-slot0.txt"
  local built_slot1="${SUPER_SPARSE}.lpdump-slot1.txt"
  local built_all="${SUPER_SPARSE}.lpdump.txt"
  local verify_slot0="${WORK_DIR}/candidate-lpdump-slot0.txt"
  local verify_slot1="${WORK_DIR}/candidate-lpdump-slot1.txt"
  local verify_all="${WORK_DIR}/candidate-lpdump.txt"
  local raw_hash raw_slice_hash

  for path in "$built_slot0" "$built_slot1" "$built_all"; do need_file "$path"; done
  [ "$(sha256_one "$built_slot0")" = "$(manifest_value "$SUPER_MANIFEST" lpdump_slot0_sha256)" ] \
    || die "built slot0 lpdump hash mismatch"
  [ "$(sha256_one "$built_slot1")" = "$(manifest_value "$SUPER_MANIFEST" lpdump_slot1_sha256)" ] \
    || die "built slot1 lpdump hash mismatch"
  [ "$(sha256_one "$built_all")" = "$(manifest_value "$SUPER_MANIFEST" lpdump_all_sha256)" ] \
    || die "built combined lpdump hash mismatch"

  RAW_SUPER_VERIFY="${WORK_DIR}/super-${VARIANT}-verify.raw.img"
  rm -f "$RAW_SUPER_VERIFY" "$verify_slot0" "$verify_slot1" "$verify_all"
  "$SIMG2IMG" "$SUPER_SPARSE" "$RAW_SUPER_VERIFY"
  [ "$(size_bytes "$RAW_SUPER_VERIFY")" -eq 10737418240 ] || die "raw super size mismatch"
  raw_hash="$(sha256_one "$RAW_SUPER_VERIFY")"
  [ "$raw_hash" = "$RAW_SUPER_SHA256" ] || die "raw super fixed hash mismatch"
  [ "$raw_hash" = "$(manifest_value "$SUPER_MANIFEST" raw_super_sha256)" ] \
    || die "raw super hash mismatch"

  "$LPDUMP" -s 0 "$RAW_SUPER_VERIFY" > "$verify_slot0"
  "$LPDUMP" -s 1 "$RAW_SUPER_VERIFY" > "$verify_slot1"
  cat "$verify_slot0" "$verify_slot1" > "$verify_all"
  cmp -s "$verify_slot0" "$built_slot0" || die "slot0 lpdump is not reproducible"
  cmp -s "$verify_slot1" "$built_slot1" || die "slot1 lpdump is not reproducible"
  cmp -s "$verify_all" "$built_all" || die "combined lpdump is not reproducible"
  [ "$(sha256_one "$verify_slot0")" = "$LPDUMP_SLOT0_SHA256" ] \
    || die "slot0 lpdump fixed hash mismatch"
  [ "$(sha256_one "$verify_slot1")" = "$LPDUMP_SLOT1_SHA256" ] \
    || die "slot1 lpdump fixed hash mismatch"
  grep -q 'Name: system_b' "$verify_slot1" || die "slot1 lpdump missing system_b"
  grep -q 'system_b (6217336 sectors)' "$verify_slot1" || die "system_b extent changed"

  raw_slice_hash="$(dd if="$RAW_SUPER_VERIFY" bs=512 skip=8306688 count=6217336 status=none \
    | shasum -a 256 | awk '{print $1}')"
  [ "$raw_slice_hash" = "$SYSTEM_B_SHA256" ] || die "raw system_b slice hash mismatch"
  [ "$raw_slice_hash" = "$(manifest_value "$SUPER_MANIFEST" raw_system_b_slice_sha256)" ] \
    || die "raw system_b slice manifest mismatch"
  echo "raw_super_sha256=${raw_hash}"
  echo "raw_system_b_slice_sha256=${raw_slice_hash}"
  echo "lpdump_slot0_sha256=$(sha256_one "$verify_slot0")"
  echo "lpdump_slot1_sha256=$(sha256_one "$verify_slot1")"
  echo "raw_layout=ok"
  rm -f "$RAW_SUPER_VERIFY"
  RAW_SUPER_VERIFY=""
}

verify_offline_image() {
  mkdir -p "$WORK_DIR" "$INSPECT_DIR"
  local report="${INSPECT_DIR}/verify-${VARIANT}-offline-image-$(date '+%Y%m%d-%H%M%S').txt"
  {
    echo "# ${VARIANT} offline image verification"
    echo "timestamp=$(date '+%Y-%m-%d %H:%M:%S')"
    echo "boundary=offline verification only; no adb, no fastboot, no flash, no reboot, no /data mutation"
    echo

    for path in "$DEBUGFS" "$E2FSCK" "$SIMG2IMG" "$LPDUMP" "$AAPT" "$SIGCHECK" "$APK_VERIFIER"; do
      need_executable "$path"
    done
    for path in "$AVBTOOL" "$SPARSE_TOOL" "$SYSTEM_MANIFEST" "$SUPER_MANIFEST"; do need_file "$path"; done
    require_hash "$SOURCE_SYSTEM_B" "$SOURCE_SYSTEM_B_SHA256"
    require_hash "$SOURCE_SPARSE" "$SOURCE_SPARSE_SHA256"
    require_hash "$SYSTEM_B_IMG" "$SYSTEM_B_SHA256"
    require_hash "$SUPER_SPARSE" "$SUPER_SPARSE_SHA256"
    require_hash "$STOCK_APK" "$EXPECTED_STOCK_APK_SHA256"
    require_hash "$PROBE_APK" "$EXPECTED_PROBE_APK_SHA256"
    verify_manifest_hash_lines "$SYSTEM_MANIFEST" system_manifest
    verify_manifest_hash_lines "$SUPER_MANIFEST" super_manifest
    [ "$(manifest_value "$SUPER_MANIFEST" source_variant)" = "$SOURCE_VARIANT" ] \
      || die "super manifest source variant mismatch"
    [ "$(manifest_value "$SUPER_MANIFEST" patched_partitions)" = "system_b" ] \
      || die "candidate changes partitions beyond system_b"
    [ "$(manifest_value "$SYSTEM_MANIFEST" held_stock_sha256)" = "$EXPECTED_STOCK_APK_SHA256" ] \
      || die "system manifest held-stock hash mismatch"
    [ "$(manifest_value "$SYSTEM_MANIFEST" "$KEYGUARD_MANIFEST_HASH_KEY")" = "$EXPECTED_PROBE_APK_SHA256" ] \
      || die "system manifest Keyguard hash mismatch"

    "$APK_VERIFIER"
    "$SPARSE_TOOL" --source-sparse "$SUPER_SPARSE" --extent "$SYSTEM_B_EXTENT" \
      --verify-image "system_b=${SYSTEM_B_IMG}"
    verify_avb_fec
    fsck_status=0
    "$E2FSCK" -fn "$SYSTEM_B_IMG" > "${WORK_DIR}/system-b-e2fsck-fn.txt" 2>&1 || fsck_status=$?
    [ "$fsck_status" -eq 0 ] || die "system_b e2fsck -fn failed: ${fsck_status}"
    echo "system_b_e2fsck_fn=clean"
    [ "$(read_u32_le "$SYSTEM_B_IMG" 1072)" = "$EXT4_FIXED_TIME_EPOCH" ] \
      || die "ext4 superblock wtime is not normalized"
    [ "$(read_u32_le "$SYSTEM_B_IMG" 1088)" = "$EXT4_FIXED_TIME_EPOCH" ] \
      || die "ext4 superblock lastcheck is not normalized"
    [ "$(manifest_value "$SYSTEM_MANIFEST" ext4_super_wtime_epoch)" = "$EXT4_FIXED_TIME_EPOCH" ] \
      || die "system manifest ext4 wtime mismatch"
    [ "$(manifest_value "$SYSTEM_MANIFEST" ext4_super_lastcheck_epoch)" = "$EXT4_FIXED_TIME_EPOCH" ] \
      || die "system manifest ext4 lastcheck mismatch"
    echo "ext4_super_times=normalized epoch=${EXT4_FIXED_TIME_EPOCH}"

    for path in "$KEYGUARD_APK_PATH" "$HELD_APK_PATH"; do
      debugfs_path_exists "$SYSTEM_B_IMG" "$path" || die "missing candidate path: ${path}"
    done
    if debugfs_path_exists "$SYSTEM_B_IMG" "$TEMP_APK_PATH"; then
      die "temporary Keyguard path remains"
    fi
    case "$HELD_APK_PATH" in
      *.apk) die "held stock path is publicly scan-visible as an APK" ;;
    esac
    verify_regular_file_metadata "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" candidate-keyguard
    verify_regular_file_metadata "$SYSTEM_B_IMG" "$HELD_APK_PATH" held-keyguard
    verify_image_hash "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" "$EXPECTED_PROBE_APK_SHA256" keyguard-probe.apk
    verify_image_hash "$SYSTEM_B_IMG" "$HELD_APK_PATH" "$EXPECTED_STOCK_APK_SHA256" keyguard-held-stock.apk

    probe_inode="$(debugfs_inode "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH")"
    held_inode="$(debugfs_inode "$SYSTEM_B_IMG" "$HELD_APK_PATH")"
    probe_etb="$(debugfs_etb0 "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH")"
    held_etb="$(debugfs_etb0 "$SYSTEM_B_IMG" "$HELD_APK_PATH")"
    [ "$probe_inode" != "$held_inode" ] || die "probe and held stock share one inode"
    [ "$probe_etb" != "$held_etb" ] \
      || die "probe did not clone the external extent tree"
    [ -z "$EXPECTED_PUBLIC_INODE" ] || [ "$probe_inode" = "$EXPECTED_PUBLIC_INODE" ] \
      || die "public Keyguard inode mismatch"
    [ -z "$EXPECTED_HELD_INODE" ] || [ "$held_inode" = "$EXPECTED_HELD_INODE" ] \
      || die "held Keyguard inode mismatch"
    [ -z "$EXPECTED_PUBLIC_ETB" ] || [ "$probe_etb" = "$EXPECTED_PUBLIC_ETB" ] \
      || die "public Keyguard extent-tree block mismatch"
    [ -z "$EXPECTED_HELD_ETB" ] || [ "$held_etb" = "$EXPECTED_HELD_ETB" ] \
      || die "held Keyguard extent-tree block mismatch"
    [ "$(debugfs_bmap "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" 0)" = "$(debugfs_bmap "$SYSTEM_B_IMG" "$HELD_APK_PATH" 0)" ] \
      || die "unchanged APK block is not shared"
    [ "$(debugfs_bmap "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" "$MAGIC_LOGICAL_BLOCK")" != "$(debugfs_bmap "$SYSTEM_B_IMG" "$HELD_APK_PATH" "$MAGIC_LOGICAL_BLOCK")" ] \
      || die "mutated APK block is not isolated"
    for logical_block in $EXTRA_ISOLATED_LOGICAL_BLOCKS; do
      [ "$(debugfs_bmap "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" "$logical_block")" != "$(debugfs_bmap "$SYSTEM_B_IMG" "$HELD_APK_PATH" "$logical_block")" ] \
        || die "behavior APK logical block ${logical_block} is not isolated"
    done
    [ "$(debugfs_stat_value "$SYSTEM_B_IMG" 'Free blocks')" = "$EXPECTED_FREE_BLOCKS" ] \
      || die "candidate free-block count mismatch"
    grep -qw shared_blocks <<<"$(debugfs_stat_value "$SYSTEM_B_IMG" 'Filesystem features')" \
      || die "candidate lost shared_blocks"
    [ "$(debugfs_mtime_hex "$SYSTEM_B_IMG" "$KEYGUARD_DIR")" = "$PACKAGE_DIR_MTIME_HEX" ] \
      || die "Keyguard directory cache-bump mtime mismatch"
    echo "probe_inode=${probe_inode}"
    echo "held_stock_inode=${held_inode}"
    echo "probe_extent_tree_block=${probe_etb}"
    echo "held_stock_extent_tree_block=${held_etb}"
    echo "held_stock_path=${HELD_APK_PATH}"
    echo "extra_isolated_logical_blocks=${EXTRA_ISOLATED_LOGICAL_BLOCKS:-none}"
    echo "filesystem_mode_owner_selinux=unchanged"
    echo "shared_blocks_clone_inode=ok"

    "$AAPT" dump badging "${WORK_DIR}/keyguard-probe.apk" > "${WORK_DIR}/keyguard-probe.badging.txt"
    "$AAPT" dump xmltree "${WORK_DIR}/keyguard-probe.apk" AndroidManifest.xml > "${WORK_DIR}/keyguard-probe.manifest.txt"
    grep -Fq "package: name='com.smartisanos.keyguard' versionCode='30' versionName='11'" \
      "${WORK_DIR}/keyguard-probe.badging.txt" || die "candidate package/version identity mismatch"
    grep -Fq 'android:sharedUserId(0x0101000b)="android.uid.system"' \
      "${WORK_DIR}/keyguard-probe.manifest.txt" || die "candidate shared UID mismatch"
    verify_candidate_signature "${WORK_DIR}/keyguard-probe.apk" \
      "${WORK_DIR}/keyguard-probe.signature.txt"
    echo "package_manifest_shared_uid_certificate=unchanged"

    verify_image_hash "$SYSTEM_B_IMG" /system/priv-app/SmartisaxShell/SmartisaxShell.apk \
      "$EXPECTED_SMARTISAX_APK_SHA256" retained-smartisax.apk
    verify_image_hash "$SYSTEM_B_IMG" /system/priv-app/Sidebar/Sidebar.apk \
      "$EXPECTED_SIDEBAR_APK_SHA256" retained-sidebar.apk
    verify_image_hash "$SYSTEM_B_IMG" /system/framework/services.jar \
      "$EXPECTED_SERVICES_JAR_SHA256" retained-services.jar
    compare_source_file "${KEYGUARD_DIR}/oat/arm64/KeyguardSmartisan.odex" keyguard.odex
    compare_source_file "${KEYGUARD_DIR}/oat/arm64/KeyguardSmartisan.vdex" keyguard.vdex
    compare_source_file /system/build.prop system-build.prop
    echo "retained_payloads=ok"

    verify_raw_layout
    echo "result=${OFFLINE_RESULT}"
  } 2>&1 | tee "$report"
  echo "Offline verify report: ${report}"
}

verify_read_only() {
  mkdir -p "$WORK_DIR" "$INSPECT_DIR"
  local report="${INSPECT_DIR}/verify-${VARIANT}-device-read-only-$(date '+%Y%m%d-%H%M%S').txt"
  local package_dump="${WORK_DIR}/device-keyguard-package.txt"
  local device_apk="${WORK_DIR}/KeyguardSmartisan-device.apk"
  local device_sig="${WORK_DIR}/KeyguardSmartisan-device.signature.txt"
  {
    echo "# ${VARIANT} device read-only verification"
    echo "timestamp=$(date '+%Y-%m-%d %H:%M:%S')"
    echo "serial=${SERIAL}"
    echo "boundary=read-only only; no flash, no reboot, no /data mutation"
    echo
    command -v adb >/dev/null 2>&1 || die "missing adb"
    need_executable "$ROOT_HELPER"
    need_executable "$AAPT"
    need_executable "$SIGCHECK"
    require_hash "$PROBE_APK" "$EXPECTED_PROBE_APK_SHA256"
    adb -s "$SERIAL" wait-for-device
    adb -s "$SERIAL" shell 'getprop sys.boot_completed; getprop ro.boot.slot_suffix; getprop init.svc.bootanim; getprop ro.boot.verifiedbootstate' \
      | tr -d '\r' > "${WORK_DIR}/device-boot-state.txt"
    cat "${WORK_DIR}/device-boot-state.txt"
    sed -n '1p' "${WORK_DIR}/device-boot-state.txt" | grep -qx 1 || die "device boot incomplete"
    sed -n '2p' "${WORK_DIR}/device-boot-state.txt" | grep -qx _b || die "device not on slot B"
    sed -n '3p' "${WORK_DIR}/device-boot-state.txt" | grep -qx stopped || die "boot animation not stopped"
    sed -n '4p' "${WORK_DIR}/device-boot-state.txt" | grep -qx orange || die "verified boot state is not orange"

    "$ROOT_HELPER" cmd 'id; getenforce; getprop ro.boot.slot_suffix' | tr -d '\r' \
      > "${WORK_DIR}/device-root-selinux.txt"
    cat "${WORK_DIR}/device-root-selinux.txt"
    grep -Eq 'uid=0\(root\)' "${WORK_DIR}/device-root-selinux.txt" || die "root uid 0 unavailable"
    grep -qx Enforcing "${WORK_DIR}/device-root-selinux.txt" || die "SELinux is not Enforcing"

    launcher_path="$(adb -s "$SERIAL" shell 'pm path com.smartisax.browser' | tr -d '\r' | sed 's/^package://')"
    [ "$launcher_path" = "/system/priv-app/SmartisaxShell/SmartisaxShell.apk" ] \
      || die "unexpected Smartisax launcher package path: ${launcher_path}"
    adb -s "$SERIAL" shell \
      'cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME' \
      | tr -d '\r' > "${WORK_DIR}/device-home-resolution.txt"
    cat "${WORK_DIR}/device-home-resolution.txt"
    grep -Fq 'com.smartisax.browser/.ShellActivity' "${WORK_DIR}/device-home-resolution.txt" \
      || die "Smartisax is not the resolved HOME activity"
    adb -s "$SERIAL" exec-out "cat ${launcher_path}" > "${WORK_DIR}/SmartisaxShell-device.apk"
    require_hash "${WORK_DIR}/SmartisaxShell-device.apk" "$EXPECTED_SMARTISAX_APK_SHA256"

    pm_path="$(adb -s "$SERIAL" shell 'pm path com.smartisanos.keyguard' | tr -d '\r' | sed 's/^package://')"
    [ "$pm_path" = "$KEYGUARD_APK_PATH" ] || die "unexpected Keyguard package path: ${pm_path}"
    adb -s "$SERIAL" shell 'dumpsys package com.smartisanos.keyguard' | tr -d '\r' > "$package_dump"
    rg -n 'Package \[com.smartisanos.keyguard\]|codePath=|resourcePath=|versionCode=|versionName=|sharedUser|userId=|signatures' "$package_dump" || true
    grep -q 'versionCode=30' "$package_dump" || die "device Keyguard versionCode mismatch"
    grep -q 'versionName=11' "$package_dump" || die "device Keyguard versionName mismatch"
    grep -Eq 'sharedUser=.*android.uid.system|SharedUser.*android.uid.system' "$package_dump" \
      || die "device Keyguard shared UID evidence missing"

    adb -s "$SERIAL" exec-out "cat ${KEYGUARD_APK_PATH}" > "$device_apk"
    require_hash "$device_apk" "$EXPECTED_PROBE_APK_SHA256"
    verify_candidate_signature "$device_apk" "$device_sig"
    "$AAPT" dump badging "$device_apk" > "${WORK_DIR}/device-keyguard.badging.txt"
    grep -Fq "package: name='com.smartisanos.keyguard' versionCode='30' versionName='11'" \
      "${WORK_DIR}/device-keyguard.badging.txt" || die "device Keyguard package identity mismatch"

    "$ROOT_HELPER" cmd "ls -lZ ${KEYGUARD_APK_PATH} ${HELD_APK_PATH}; sha256sum ${KEYGUARD_APK_PATH} ${HELD_APK_PATH}" \
      | tr -d '\r' > "${WORK_DIR}/device-keyguard-files.txt"
    cat "${WORK_DIR}/device-keyguard-files.txt"
    grep -Fq "$EXPECTED_PROBE_APK_SHA256" "${WORK_DIR}/device-keyguard-files.txt" \
      || die "device Keyguard probe hash missing"
    grep -Fq "$EXPECTED_STOCK_APK_SHA256" "${WORK_DIR}/device-keyguard-files.txt" \
      || die "device held stock hash missing"
    grep -Fq 'u:object_r:system_file:s0' "${WORK_DIR}/device-keyguard-files.txt" \
      || die "device Keyguard SELinux file context missing"

    adb -s "$SERIAL" shell dumpsys window | tr -d '\r' > "${WORK_DIR}/device-window.txt"
    rg -n 'mCurrentFocus|mFocusedApp|isKeyguardShowing' "${WORK_DIR}/device-window.txt" || true
    grep -Eq 'mCurrentFocus=|mFocusedApp=' "${WORK_DIR}/device-window.txt" \
      || die "launcher/Keyguard focus evidence is missing"
    grep -Eq 'isKeyguardShowing=(true|false)' "${WORK_DIR}/device-window.txt" \
      || die "Keyguard showing state is missing"

    adb -s "$SERIAL" shell 'cmd lock_settings get-disabled 2>&1' | tr -d '\r' \
      > "${WORK_DIR}/device-lockscreen-disabled.txt"
    adb -s "$SERIAL" shell dumpsys lock_settings | tr -d '\r' \
      > "${WORK_DIR}/device-lock-settings.txt"
    adb -s "$SERIAL" shell dumpsys fingerprint | tr -d '\r' \
      > "${WORK_DIR}/device-fingerprint.txt"
    adb -s "$SERIAL" shell 'dumpsys face 2>&1' | tr -d '\r' \
      > "${WORK_DIR}/device-face.txt"
    adb -s "$SERIAL" shell \
      'service check face; service check fingerprint; service check biometric; service check auth' \
      | tr -d '\r' > "${WORK_DIR}/device-biometric-services.txt"
    adb -s "$SERIAL" shell \
      'echo "init.svc.biometrics_face_service=$(getprop init.svc.biometrics_face_service)"; ps -A -o USER,PID,PPID,NAME | grep -Ei "face|biometric" || true' \
      | tr -d '\r' > "${WORK_DIR}/device-face-runtime.txt"
    adb -s "$SERIAL" shell dumpsys package com.smartisan.facerecognition | tr -d '\r' \
      > "${WORK_DIR}/device-face-package.txt"
    adb -s "$SERIAL" shell \
      'echo "faceid_enable=$(settings get global faceid_enable)"; echo "lockscreen.options=$(settings get secure lockscreen.options)"; echo "stay_in_locked_screen_when_face_recognized=$(settings get global stay_in_locked_screen_when_face_recognized)"' \
      | tr -d '\r' > "${WORK_DIR}/device-face-settings.txt"
    for path in \
      "${WORK_DIR}/device-lockscreen-disabled.txt" \
      "${WORK_DIR}/device-lock-settings.txt" \
      "${WORK_DIR}/device-fingerprint.txt"; do
      [ -s "$path" ] || die "lock/PIN/biometric evidence is empty: ${path}"
      if grep -Fq "Can't find service" "$path"; then
        die "lock/PIN/biometric service evidence is unavailable: ${path}"
      fi
    done
    [ -s "${WORK_DIR}/device-face.txt" ] \
      || die "face status evidence is empty"
    if grep -Fq "Can't find service: face" "${WORK_DIR}/device-face.txt"; then
      if ! grep -qx 'Service face: not found' \
        "${WORK_DIR}/device-biometric-services.txt"; then
        die "standard face Binder is registered but dumpsys face is unavailable"
      fi
      grep -qx 'init.svc.biometrics_face_service=running' \
        "${WORK_DIR}/device-face-runtime.txt" \
        || die "Smartisan face HAL init service is not running"
      grep -Fq 'android.hardware.biometrics.face@1.0-service' \
        "${WORK_DIR}/device-face-runtime.txt" \
        || die "Smartisan face HAL process is missing"
      grep -Fq 'com.smartisan.facerecognition' \
        "${WORK_DIR}/device-face-runtime.txt" \
        || die "Smartisan face recognition process is missing"
      grep -Fq 'Package [com.smartisan.facerecognition]' \
        "${WORK_DIR}/device-face-package.txt" \
        || die "Smartisan face recognition package is missing"
      grep -Fq 'codePath=/system/priv-app/FaceRecognition' \
        "${WORK_DIR}/device-face-package.txt" \
        || die "unexpected Smartisan face recognition package path"
      grep -Eq '^faceid_enable=(0|1)$' "${WORK_DIR}/device-face-settings.txt" \
        || die "Smartisan face enablement state is unavailable"
      face_status_source="smartisan_oem"
    elif grep -Fq "Can't find service" "${WORK_DIR}/device-face.txt"; then
      die "unexpected face service failure"
    else
      face_status_source="android_standard"
    fi
    echo "## lock/PIN status evidence"
    cat "${WORK_DIR}/device-lockscreen-disabled.txt"
    rg -n -i 'password|credential|secure|synthetic|user 0|quality|length' \
      "${WORK_DIR}/device-lock-settings.txt" | head -80 || true
    echo "## fingerprint status evidence"
    rg -n -i 'fingerprint|enroll|authenticator|user 0|sensor' \
      "${WORK_DIR}/device-fingerprint.txt" | head -80 || true
    echo "## face status evidence"
    echo "face_status_source=${face_status_source}"
    if [ "$face_status_source" = "smartisan_oem" ]; then
      cat "${WORK_DIR}/device-biometric-services.txt"
      cat "${WORK_DIR}/device-face-runtime.txt"
      rg -n 'Package \[com\.smartisan\.facerecognition\]|codePath=|versionCode=|versionName=|User 0:' \
        "${WORK_DIR}/device-face-package.txt" | head -80 || true
      cat "${WORK_DIR}/device-face-settings.txt"
    else
      rg -n -i 'face|enroll|authenticator|user 0|sensor' \
        "${WORK_DIR}/device-face.txt" | head -80 || true
    fi
    echo "lock_pin_fingerprint_face_status_evidence=present"

    adb -s "$SERIAL" shell logcat -d -v threadtime \
      | LC_ALL=C tr -d '\r' > "${WORK_DIR}/device-logcat.txt"
    if rg -i 'PackageManager.*(keyguard|shared user|sharedUser|signature).*(fail|reject|error)|PackageManager.*(fail|reject|error).*(com\.smartisanos\.keyguard|android\.uid\.system)|com\.smartisanos\.keyguard.*(FATAL EXCEPTION|has died|ANR)|KeyguardViewManager\$4.*NullPointerException' \
      "${WORK_DIR}/device-logcat.txt"; then
      die "device log contains Keyguard/PackageManager failure evidence"
    fi
    echo "launcher_home_resolution=com.smartisax.browser/.ShellActivity"
    echo "device_apk_sha256=${EXPECTED_PROBE_APK_SHA256}"
    echo "device_held_stock_sha256=${EXPECTED_STOCK_APK_SHA256}"
    echo "result=${READ_ONLY_RESULT}"
  } 2>&1 | tee "$report"
  echo "Read-only verify report: ${report}"
}

case "${1:-}" in
  --offline-apk) "$APK_VERIFIER" ;;
  --offline-image) verify_offline_image ;;
  --read-only) verify_read_only ;;
  -h|--help|help|"") usage ;;
  *) usage >&2; exit 2 ;;
esac
