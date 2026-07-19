#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEBUGFS="${DEBUGFS:-/opt/homebrew/opt/e2fsprogs/sbin/debugfs}"
E2FSCK="${E2FSCK:-/opt/homebrew/opt/e2fsprogs/sbin/e2fsck}"
E2FSPROGS_FAKE_TIME="${E2FSPROGS_FAKE_TIME:-1784440800}"
export E2FSPROGS_FAKE_TIME
EXT4_FIXED_TIME_HEX="${EXT4_FIXED_TIME_HEX:-0x6a5c67e0}"
AVBTOOL="${AVBTOOL:-${ROOT_DIR}/hard-rom/tools/avbtool.py}"
FEC="${FEC:-${ROOT_DIR}/third_party/aosp-system-extras-fec/bin/fec}"
SPARSE_TOOL="${SPARSE_TOOL:-${ROOT_DIR}/tools/r2-sparse-partition-patch.py}"
SIMG2IMG="${SIMG2IMG:-${ROOT_DIR}/third_party/lpunpack_and_lpmake_cmake/bin/simg2img}"
LPDUMP="${LPDUMP:-${ROOT_DIR}/third_party/lpunpack_and_lpmake_cmake/bin/lpdump}"
APK_BUILDER="${APK_BUILDER:-${ROOT_DIR}/tools/r2-build-keyguard-torch-null-guard-apk.sh}"
APK_VERIFIER="${APK_VERIFIER:-${ROOT_DIR}/tools/r2-verify-keyguard-torch-null-guard-apk.sh}"

VARIANT="v0.kg2-torch-observer-null-guard"
SOURCE_VARIANT="v0.kg2-keyguard-noop-on-agent016"
SOURCE_SYSTEM_B="${SOURCE_SYSTEM_B:-${ROOT_DIR}/hard-rom/build/system-otatrust-v0.kg2-keyguard-noop-on-agent016.img}"
SOURCE_SYSTEM_B_SHA256="${SOURCE_SYSTEM_B_SHA256:-aa58b256a3ea7fb5b4921cc51120d1ff1c80d41385980330204c89d6ab435ffc}"
SOURCE_SPARSE="${SOURCE_SPARSE:-${ROOT_DIR}/hard-rom/build/super-otatrust-v0.kg2-keyguard-noop-on-agent016.sparse.img}"
SOURCE_SPARSE_SHA256="${SOURCE_SPARSE_SHA256:-23785e8c540f80cf983269d9c3cd81a5584c3d0c59fa0a77644b81b52ffebec8}"
NOOP_APK="${ROOT_DIR}/hard-rom/build/apk/KeyguardSmartisan-noop-on-agent016.apk"
BEHAVIOR_APK="${ROOT_DIR}/hard-rom/build/apk/KeyguardSmartisan-torch-observer-null-guard.apk"
STOCK_APK="${ROOT_DIR}/hard-rom/build/apk/KeyguardSmartisan-stock-from-agent016.apk"
EXPECTED_NOOP_APK_SHA256="4344149d3bd89e298336adfcbe0b8d8b4ca978064612eaeae82abd58e12a8803"
EXPECTED_BEHAVIOR_APK_SHA256="e149b8b7ea7addad48d6df08484e4aff5fb9dcd5f407824667cb30e2b592d980"
EXPECTED_STOCK_APK_SHA256="a6d0763133926055d3703f4e9fcb7a2a0b7e73c88486e53e5f564bf906d7e051"
EXPECTED_CHANGED_LOGICAL_BLOCKS="469 665 9932"

WORK_DIR="${ROOT_DIR}/hard-rom/work/${VARIANT}"
OUT_DIR="${ROOT_DIR}/hard-rom/build"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
SYSTEM_B_IMG="${OUT_DIR}/system-otatrust-${VARIANT}.img"
OUT_SPARSE="${OUT_DIR}/super-otatrust-${VARIANT}.sparse.img"
SYSTEM_MANIFEST="${OUT_DIR}/system-otatrust-${VARIANT}.SHA256SUMS.txt"
MANIFEST="${OUT_DIR}/super-otatrust-${VARIANT}.SHA256SUMS.txt"
REPORT="${INSPECT_DIR}/build-${VARIANT}-$(date '+%Y%m%d-%H%M%S').txt"
RAW_SUPER="${WORK_DIR}/super-otatrust-${VARIANT}.raw.img"

SYSTEM_B_PARTITION_SIZE=3183276032
SYSTEM_B_EXT4_SIZE=3132964864
SYSTEM_B_EXTENT="system_b=8306688:6217336"
SYSTEM_B_SALT="fd64da91753a58a5c95717d8e67e8147f314f9635769d2b6983c01adb98797a6"
KEYGUARD_DIR="/system/priv-app/KeyguardSmartisan"
KEYGUARD_APK_PATH="${KEYGUARD_DIR}/KeyguardSmartisan.apk"
HELD_APK_PATH="${KEYGUARD_DIR}/.KeyguardSmartisan.apk.smartisax-kg2-stock-held"
SYSTEM_SELABEL="u:object_r:system_file:s0"
PACKAGE_DIR_MTIME_HEX="${PACKAGE_DIR_MTIME_HEX:-0x6a5c67e0}"
PACKAGE_DIR_MTIME_NOTE="${PACKAGE_DIR_MTIME_NOTE:-2026-07-19 14:00:00 +0800; invalidates PackageManager scan cache for the Keyguard behavior gate}"

trap 'rm -f "${RAW_SUPER:-}"' EXIT

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-hardrom-build-v0.kg2-torch-observer-null-guard.sh

Build the Keyguard torch-observer null-guard ROM from the live-accepted no-op
system_b. Only the three behavior-APK blocks that differ from the no-op APK are
copied on write; the held stock inode and every unchanged block remain intact.

This script is offline-only. It does not use adb or fastboot and does not
authorize flashing.
USAGE
}

die() { echo "error: $*" >&2; exit 1; }
need_file() { [ -f "$1" ] || die "missing file: $1"; }
need_executable() { [ -x "$1" ] || die "missing executable: $1"; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }
size_bytes() { stat -f %z "$1" 2>/dev/null || stat -c %s "$1"; }

require_hash() {
  local path="$1" expected="$2" actual
  need_file "$path"
  actual="$(sha256_one "$path")"
  [ "$actual" = "$expected" ] \
    || die "hash mismatch for ${path}: actual=${actual} expected=${expected}"
}

check_size() {
  local label="$1" path="$2" expected="$3" actual
  actual="$(size_bytes "$path")"
  [ "$actual" -eq "$expected" ] \
    || die "${label} size mismatch: actual=${actual} expected=${expected}"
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

fsck_rw() {
  local image="$1" report="$2" fsck_status=0
  "$E2FSCK" -fy "$image" > "$report" 2>&1 || fsck_status=$?
  [ "$fsck_status" -le 1 ] \
    || die "e2fsck -fy failed for ${image} with exit code ${fsck_status}"
}

fsck_ro() {
  local image="$1" report="$2" fsck_status=0
  "$E2FSCK" -fn "$image" > "$report" 2>&1 || fsck_status=$?
  [ "$fsck_status" -eq 0 ] \
    || die "e2fsck -fn failed for ${image} with exit code ${fsck_status}"
}

read_u32_le() {
  od -An -tu4 -j "$2" -N 4 "$1" | tr -d '[:space:]'
}

normalize_ext4_super_times() {
  local image="$1" cmd_file="${WORK_DIR}/normalize-ext4-super-times.debugfs"
  [ "$((EXT4_FIXED_TIME_HEX))" -eq "$E2FSPROGS_FAKE_TIME" ] \
    || die "fixed ext4 hex/epoch mismatch: hex=${EXT4_FIXED_TIME_HEX} epoch=${E2FSPROGS_FAKE_TIME}"
  {
    echo "set_current_time ${E2FSPROGS_FAKE_TIME}"
    echo "set_super_value lastcheck ${EXT4_FIXED_TIME_HEX}"
    echo "set_super_value wtime ${EXT4_FIXED_TIME_HEX}"
  } > "$cmd_file"
  "$DEBUGFS" -w -f "$cmd_file" "$image" >/dev/null
  [ "$(read_u32_le "$image" 1072)" = "$E2FSPROGS_FAKE_TIME" ] \
    || die "ext4 superblock wtime normalization failed"
  [ "$(read_u32_le "$image" 1088)" = "$E2FSPROGS_FAKE_TIME" ] \
    || die "ext4 superblock lastcheck normalization failed"
}

set_keyguard_dir_time() {
  local image="$1" cmd_file="${WORK_DIR}/keyguard-dir-mtime.debugfs"
  {
    echo "set_inode_field ${KEYGUARD_DIR} ctime ${PACKAGE_DIR_MTIME_HEX}"
    echo "set_inode_field ${KEYGUARD_DIR} atime ${PACKAGE_DIR_MTIME_HEX}"
    echo "set_inode_field ${KEYGUARD_DIR} mtime ${PACKAGE_DIR_MTIME_HEX}"
    echo "set_inode_field ${KEYGUARD_DIR} crtime ${PACKAGE_DIR_MTIME_HEX}"
  } > "$cmd_file"
  "$DEBUGFS" -w -f "$cmd_file" "$image" >/dev/null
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

changed_logical_blocks() {
  python3 - "$1" "$2" <<'PY'
import sys

changed = []
logical = 0
with open(sys.argv[1], "rb") as left, open(sys.argv[2], "rb") as right:
    while True:
        a = left.read(4096)
        b = right.read(4096)
        if not a and not b:
            break
        if a != b:
            changed.append(str(logical))
        logical += 1
print(" ".join(changed))
PY
}

rebuild_system_footer() {
  local image="$1"
  PATH="$(dirname "$FEC"):${PATH}" python3 "$AVBTOOL" add_hashtree_footer \
    --image "$image" \
    --partition_size "$SYSTEM_B_PARTITION_SIZE" \
    --partition_name system \
    --hash_algorithm sha1 \
    --salt "$SYSTEM_B_SALT" \
    --block_size 4096 \
    --fec_num_roots 2 \
    --prop com.android.build.system.fingerprint:qti/aries/aries:11/RKQ1.201217.002/1658135499:user/dev-keys \
    --prop com.android.build.system.os_version:11 \
    --prop com.android.build.system.security_patch:2022-06-10 \
    --prop com.android.build.system.security_patch:2022-06-10
}

case "${1:-}" in
  "") ;;
  -h|--help|help) usage; exit 0 ;;
  *) usage >&2; exit 2 ;;
esac

need_executable "$DEBUGFS"
need_executable "$E2FSCK"
need_executable "$FEC"
need_executable "$APK_BUILDER"
need_executable "$APK_VERIFIER"
need_executable "$SIMG2IMG"
need_executable "$LPDUMP"
need_file "$AVBTOOL"
need_file "$SPARSE_TOOL"
require_hash "$SOURCE_SYSTEM_B" "$SOURCE_SYSTEM_B_SHA256"
require_hash "$SOURCE_SPARSE" "$SOURCE_SPARSE_SHA256"

mkdir -p "$WORK_DIR" "$OUT_DIR" "$INSPECT_DIR"
rm -f "$SYSTEM_B_IMG" "$OUT_SPARSE" "$SYSTEM_MANIFEST" "$MANIFEST" \
  "${OUT_SPARSE}.SHA256SUMS.txt" "$RAW_SUPER" \
  "${OUT_SPARSE}.lpdump-slot0.txt" "${OUT_SPARSE}.lpdump-slot1.txt" \
  "${OUT_SPARSE}.lpdump.txt"

{
  echo "# ${VARIANT} offline build"
  echo "timestamp=$(date '+%Y-%m-%d %H:%M:%S')"
  echo "variant=${VARIANT}"
  echo "source_variant=${SOURCE_VARIANT}"
  echo "boundary=offline only; no adb, no fastboot, no flash, no reboot, no /data mutation"
  echo

  echo "## build and verify Keyguard behavior APK"
  "$APK_BUILDER"
  EXPECTED_PATCHED_SHA256="$EXPECTED_BEHAVIOR_APK_SHA256" "$APK_VERIFIER"
  require_hash "$NOOP_APK" "$EXPECTED_NOOP_APK_SHA256"
  require_hash "$BEHAVIOR_APK" "$EXPECTED_BEHAVIOR_APK_SHA256"
  require_hash "$STOCK_APK" "$EXPECTED_STOCK_APK_SHA256"
  changed_blocks="$(changed_logical_blocks "$NOOP_APK" "$BEHAVIOR_APK")"
  [ "$changed_blocks" = "$EXPECTED_CHANGED_LOGICAL_BLOCKS" ] \
    || die "unexpected behavior APK changed logical blocks: ${changed_blocks}"
  echo "noop_apk_sha256=${EXPECTED_NOOP_APK_SHA256}"
  echo "behavior_apk_sha256=${EXPECTED_BEHAVIOR_APK_SHA256}"
  echo "changed_logical_blocks=${changed_blocks}"
  echo

  echo "## copy accepted no-op system_b and remove AVB/FEC footer"
  cp -c "$SOURCE_SYSTEM_B" "$SYSTEM_B_IMG"
  python3 "$AVBTOOL" erase_footer --image "$SYSTEM_B_IMG"
  check_size system_b_pure_ext4 "$SYSTEM_B_IMG" "$SYSTEM_B_EXT4_SIZE"
  fsck_ro "$SYSTEM_B_IMG" "${WORK_DIR}/source-system-e2fsck-fn.txt"
  grep -qw shared_blocks <<<"$(debugfs_stat_value "$SYSTEM_B_IMG" 'Filesystem features')" \
    || die "system_b does not advertise shared_blocks"
  debugfs_path_exists "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" \
    || die "accepted no-op Keyguard path is absent"
  debugfs_path_exists "$SYSTEM_B_IMG" "$HELD_APK_PATH" \
    || die "held stock Keyguard path is absent"

  source_public_dump="${WORK_DIR}/KeyguardSmartisan-noop-source.apk"
  source_held_dump="${WORK_DIR}/KeyguardSmartisan-stock-held-source.apk"
  debugfs_dump "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" "$source_public_dump"
  debugfs_dump "$SYSTEM_B_IMG" "$HELD_APK_PATH" "$source_held_dump"
  require_hash "$source_public_dump" "$EXPECTED_NOOP_APK_SHA256"
  require_hash "$source_held_dump" "$EXPECTED_STOCK_APK_SHA256"
  verify_regular_file_metadata "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" source-public-before
  verify_regular_file_metadata "$SYSTEM_B_IMG" "$HELD_APK_PATH" source-held-before

  public_inode="$(debugfs_inode "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH")"
  held_inode="$(debugfs_inode "$SYSTEM_B_IMG" "$HELD_APK_PATH")"
  public_etb="$(debugfs_etb0 "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH")"
  held_etb="$(debugfs_etb0 "$SYSTEM_B_IMG" "$HELD_APK_PATH")"
  [ -n "$public_inode" ] && [ -n "$held_inode" ] && [ -n "$public_etb" ] && [ -n "$held_etb" ] \
    || die "could not resolve Keyguard inode or external extent tree"
  [ "$public_inode" != "$held_inode" ] || die "public and held Keyguard unexpectedly share one inode"
  [ "$public_etb" != "$held_etb" ] || die "public and held Keyguard unexpectedly share one extent tree"
  [ "$(debugfs_stat "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" | grep -o '(ETB0):[0-9]*' | wc -l | tr -d ' ')" = "1" ] \
    || die "public Keyguard has an unsupported extent-tree shape"
  [ "$(debugfs_stat "$SYSTEM_B_IMG" "$HELD_APK_PATH" | grep -o '(ETB0):[0-9]*' | wc -l | tr -d ' ')" = "1" ] \
    || die "held Keyguard has an unsupported extent-tree shape"

  source_free_blocks="$(debugfs_stat_value "$SYSTEM_B_IMG" 'Free blocks')"
  source_free_inodes="$(debugfs_stat_value "$SYSTEM_B_IMG" 'Free inodes')"
  [ "$source_free_blocks" -eq 159 ] \
    || die "accepted no-op free-block count changed: ${source_free_blocks}"
  [ "$source_free_inodes" -ge 1 ] || die "accepted no-op has no free inode"
  echo "public_inode=${public_inode}"
  echo "held_stock_inode=${held_inode}"
  echo "public_extent_tree_block=${public_etb}"
  echo "held_stock_extent_tree_block=${held_etb}"
  echo "source_free_blocks=${source_free_blocks}"
  echo "source_free_inodes=${source_free_inodes}"
  echo

  echo "## copy on write the three behavior blocks"
  for logical in $changed_blocks; do
    public_before="$(debugfs_bmap "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" "$logical")"
    held_before="$(debugfs_bmap "$SYSTEM_B_IMG" "$HELD_APK_PATH" "$logical")"
    [ -n "$public_before" ] && [ "$public_before" = "$held_before" ] \
      || die "logical block ${logical} was not shared before behavior CoW"
    eval "old_block_${logical}=${public_before}"
  done
  noop_magic_public="$(debugfs_bmap "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" 9931)"
  noop_magic_held="$(debugfs_bmap "$SYSTEM_B_IMG" "$HELD_APK_PATH" 9931)"
  [ -n "$noop_magic_public" ] && [ "$noop_magic_public" != "$noop_magic_held" ] \
    || die "accepted no-op signature-magic CoW block is missing"

  free_block_output="$("$DEBUGFS" -w -R 'ffb 3' "$SYSTEM_B_IMG" 2>&1)"
  free_blocks="$(awk '/Free blocks found:/ {for (i=4; i<=NF; i++) printf "%s%s", (i == 4 ? "" : " "), $i; exit}' <<<"$free_block_output")"
  [ "$(wc -w <<<"$free_blocks" | tr -d ' ')" -eq 3 ] \
    || die "could not find exactly three free blocks: ${free_block_output}"
  read -r new_block_469 new_block_665 new_block_9932 <<<"$free_blocks"
  [ "$new_block_469" != "$new_block_665" ] \
    && [ "$new_block_469" != "$new_block_9932" ] \
    && [ "$new_block_665" != "$new_block_9932" ] \
    || die "selected behavior data blocks are not distinct"

  for logical in $changed_blocks; do
    eval "new_physical=\${new_block_${logical}}"
    dd if="$BEHAVIOR_APK" of="${WORK_DIR}/keyguard-behavior-${logical}.block" \
      bs=4096 skip="$logical" count=1 status=none
    dd if="${WORK_DIR}/keyguard-behavior-${logical}.block" of="$SYSTEM_B_IMG" \
      bs=4096 seek="$new_physical" conv=notrunc status=none
    "$DEBUGFS" -w -R "bmap ${KEYGUARD_APK_PATH} ${logical} ${new_physical}" \
      "$SYSTEM_B_IMG" >/dev/null
    [ "$(debugfs_bmap "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" "$logical")" = "$new_physical" ] \
      || die "public Keyguard logical block ${logical} did not switch"
    eval "old_physical=\${old_block_${logical}}"
    [ "$(debugfs_bmap "$SYSTEM_B_IMG" "$HELD_APK_PATH" "$logical")" = "$old_physical" ] \
      || die "held stock logical block ${logical} changed"
    echo "logical_block_${logical}=old:${old_physical},new:${new_physical}"
  done
  [ "$(debugfs_bmap "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" 0)" = "$(debugfs_bmap "$SYSTEM_B_IMG" "$HELD_APK_PATH" 0)" ] \
    || die "known unchanged APK logical block 0 is no longer shared"
  [ "$(debugfs_bmap "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" 9931)" = "$noop_magic_public" ] \
    || die "accepted no-op signature-magic block changed"
  [ "$(debugfs_bmap "$SYSTEM_B_IMG" "$HELD_APK_PATH" 9931)" = "$noop_magic_held" ] \
    || die "held stock signature-magic block changed"
  set_keyguard_dir_time "$SYSTEM_B_IMG"
  echo

  echo "## fsck and post-fsck verification"
  fsck_rw "$SYSTEM_B_IMG" "${WORK_DIR}/candidate-system-e2fsck-fy.txt"
  normalize_ext4_super_times "$SYSTEM_B_IMG"
  fsck_ro "$SYSTEM_B_IMG" "${WORK_DIR}/candidate-system-e2fsck-fn.txt"

  behavior_dump="${WORK_DIR}/KeyguardSmartisan-behavior-postfsck.apk"
  held_dump="${WORK_DIR}/KeyguardSmartisan-stock-held-postfsck.apk"
  debugfs_dump "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" "$behavior_dump"
  debugfs_dump "$SYSTEM_B_IMG" "$HELD_APK_PATH" "$held_dump"
  require_hash "$behavior_dump" "$EXPECTED_BEHAVIOR_APK_SHA256"
  require_hash "$held_dump" "$EXPECTED_STOCK_APK_SHA256"
  unzip -t "$behavior_dump" >/dev/null
  unzip -t "$held_dump" >/dev/null
  PATCHED_APK="$behavior_dump" EXPECTED_PATCHED_SHA256="$EXPECTED_BEHAVIOR_APK_SHA256" "$APK_VERIFIER"
  verify_regular_file_metadata "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" behavior-keyguard-postfsck
  verify_regular_file_metadata "$SYSTEM_B_IMG" "$HELD_APK_PATH" held-keyguard-postfsck
  [ "$(debugfs_inode "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH")" = "$public_inode" ] \
    || die "public Keyguard inode changed"
  [ "$(debugfs_inode "$SYSTEM_B_IMG" "$HELD_APK_PATH")" = "$held_inode" ] \
    || die "held stock inode changed"
  [ "$(debugfs_etb0 "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH")" = "$public_etb" ] \
    || die "public Keyguard extent tree changed"
  [ "$(debugfs_etb0 "$SYSTEM_B_IMG" "$HELD_APK_PATH")" = "$held_etb" ] \
    || die "held stock extent tree changed"
  [ "$(debugfs_mtime_hex "$SYSTEM_B_IMG" "$KEYGUARD_DIR")" = "$PACKAGE_DIR_MTIME_HEX" ] \
    || die "Keyguard directory mtime cache bump was lost"
  final_free_blocks="$(debugfs_stat_value "$SYSTEM_B_IMG" 'Free blocks')"
  [ "$final_free_blocks" -eq "$((source_free_blocks - 3))" ] \
    || die "unexpected free-block delta: source=${source_free_blocks} final=${final_free_blocks}"
  echo "post_fsck_behavior_sha256=${EXPECTED_BEHAVIOR_APK_SHA256}"
  echo "post_fsck_held_stock_sha256=${EXPECTED_STOCK_APK_SHA256}"
  echo "package_dir_mtime=${PACKAGE_DIR_MTIME_HEX}"
  echo "package_dir_mtime_note=${PACKAGE_DIR_MTIME_NOTE}"
  echo "ext4_super_wtime_epoch=${E2FSPROGS_FAKE_TIME}"
  echo "ext4_super_lastcheck_epoch=${E2FSPROGS_FAKE_TIME}"
  echo "final_free_blocks=${final_free_blocks}"
  echo "e2fsck_fy=pass"
  echo "e2fsck_fn=clean"
  echo

  echo "## rebuild system_b AVB/FEC"
  rebuild_system_footer "$SYSTEM_B_IMG"
  check_size system_b_fec_image "$SYSTEM_B_IMG" "$SYSTEM_B_PARTITION_SIZE"
  python3 "$AVBTOOL" info_image --image "$SYSTEM_B_IMG" \
    > "${WORK_DIR}/system-b-${VARIANT}-avb-info.txt"
  grep -q "Image size:               ${SYSTEM_B_PARTITION_SIZE} bytes" \
    "${WORK_DIR}/system-b-${VARIANT}-avb-info.txt" || die "system_b AVB size mismatch"
  grep -q "Original image size:      ${SYSTEM_B_EXT4_SIZE} bytes" \
    "${WORK_DIR}/system-b-${VARIANT}-avb-info.txt" || die "system_b AVB original size mismatch"
  grep -q 'FEC num roots:         2' "${WORK_DIR}/system-b-${VARIANT}-avb-info.txt" \
    || die "system_b lost FEC roots"
  final_system_hash="$(sha256_one "$SYSTEM_B_IMG")"
  echo "system_b_sha256=${final_system_hash}"
  echo "system_b_fec=ok"
  echo

  {
    echo "variant=${VARIANT}"
    echo "purpose=KeyguardSmartisan torch observer null guard; target onChange only"
    echo "boundary=offline system_b build only; independent exact confirmation required before live flash"
    echo "source_variant=${SOURCE_VARIANT}"
    echo "source_system_b=${SOURCE_SYSTEM_B}"
    echo "source_system_b_sha256=${SOURCE_SYSTEM_B_SHA256}"
    echo "system_b_image=${SYSTEM_B_IMG}"
    echo "system_b_sha256=${final_system_hash}"
    echo "system_b_partition_size=${SYSTEM_B_PARTITION_SIZE}"
    echo "system_b_ext4_size=${SYSTEM_B_EXT4_SIZE}"
    echo "keyguard_apk_path=${KEYGUARD_APK_PATH}"
    echo "keyguard_behavior_sha256=${EXPECTED_BEHAVIOR_APK_SHA256}"
    echo "held_stock_path=${HELD_APK_PATH}"
    echo "held_stock_sha256=${EXPECTED_STOCK_APK_SHA256}"
    echo "public_inode=${public_inode}"
    echo "held_stock_inode=${held_inode}"
    echo "public_extent_tree_block=${public_etb}"
    echo "held_stock_extent_tree_block=${held_etb}"
    echo "changed_logical_blocks=${changed_blocks}"
    echo "package_dir_mtime_hex=${PACKAGE_DIR_MTIME_HEX}"
    echo "package_dir_mtime_note=${PACKAGE_DIR_MTIME_NOTE}"
    echo "ext4_super_wtime_epoch=${E2FSPROGS_FAKE_TIME}"
    echo "ext4_super_lastcheck_epoch=${E2FSPROGS_FAKE_TIME}"
    echo "source_free_blocks=${source_free_blocks}"
    echo "final_free_blocks=${final_free_blocks}"
    echo "fec_status=system_b_generated_roots_2"
    echo "build_report=${REPORT}"
    echo "built_at=$(date -u +%Y-%m-%dT%H:%M:%SZ)"
    echo
    shasum -a 256 "$SYSTEM_B_IMG" "$BEHAVIOR_APK" "$STOCK_APK" "$SOURCE_SYSTEM_B" "$SOURCE_SPARSE"
  } > "$SYSTEM_MANIFEST"

  echo "## patch system_b into accepted no-op sparse super"
  "$SPARSE_TOOL" \
    --source-sparse "$SOURCE_SPARSE" \
    --extent "$SYSTEM_B_EXTENT" \
    --out "$OUT_SPARSE" \
    --image "system_b=${SYSTEM_B_IMG}" \
    --variant "$VARIANT"
  "$SPARSE_TOOL" \
    --source-sparse "$OUT_SPARSE" \
    --extent "$SYSTEM_B_EXTENT" \
    --verify-image "system_b=${SYSTEM_B_IMG}"
  sparse_hash="$(sha256_one "$OUT_SPARSE")"

  echo "## raw super and lpdump evidence"
  "$SIMG2IMG" "$OUT_SPARSE" "$RAW_SUPER"
  [ "$(size_bytes "$RAW_SUPER")" -eq 10737418240 ] || die "raw super size mismatch"
  raw_super_hash="$(sha256_one "$RAW_SUPER")"
  "$LPDUMP" -s 0 "$RAW_SUPER" > "${OUT_SPARSE}.lpdump-slot0.txt"
  "$LPDUMP" -s 1 "$RAW_SUPER" > "${OUT_SPARSE}.lpdump-slot1.txt"
  cat "${OUT_SPARSE}.lpdump-slot0.txt" "${OUT_SPARSE}.lpdump-slot1.txt" \
    > "${OUT_SPARSE}.lpdump.txt"
  grep -q 'Name: system_b' "${OUT_SPARSE}.lpdump-slot1.txt" \
    || die "slot1 lpdump is missing system_b"
  grep -q 'system_b (6217336 sectors)' "${OUT_SPARSE}.lpdump-slot1.txt" \
    || die "slot1 lpdump system_b extent changed"
  raw_system_b_slice_hash="$(dd if="$RAW_SUPER" bs=512 skip=8306688 count=6217336 status=none \
    | shasum -a 256 | awk '{print $1}')"
  [ "$raw_system_b_slice_hash" = "$final_system_hash" ] \
    || die "raw super system_b slice does not match candidate image"
  lpdump_slot0_hash="$(sha256_one "${OUT_SPARSE}.lpdump-slot0.txt")"
  lpdump_slot1_hash="$(sha256_one "${OUT_SPARSE}.lpdump-slot1.txt")"
  lpdump_all_hash="$(sha256_one "${OUT_SPARSE}.lpdump.txt")"
  echo "raw_super_sha256=${raw_super_hash}"
  echo "raw_system_b_slice_sha256=${raw_system_b_slice_hash}"
  echo "lpdump_slot0_sha256=${lpdump_slot0_hash}"
  echo "lpdump_slot1_sha256=${lpdump_slot1_hash}"
  echo "lpdump_all_sha256=${lpdump_all_hash}"
  rm -f "$RAW_SUPER"

  {
    echo "variant=${VARIANT}"
    echo "purpose=KeyguardSmartisan torch observer null guard; target onChange only"
    echo "boundary=offline sparse build only; independent exact confirmation required before live flash"
    echo "source_variant=${SOURCE_VARIANT}"
    echo "source_sparse=${SOURCE_SPARSE}"
    echo "source_sparse_sha256=${SOURCE_SPARSE_SHA256}"
    echo "system_b_extent=${SYSTEM_B_EXTENT}"
    echo "system_b_image=${SYSTEM_B_IMG}"
    echo "system_b_sha256=${final_system_hash}"
    echo "super_sparse_image=${OUT_SPARSE}"
    echo "super_sparse_sha256=${sparse_hash}"
    echo "raw_super_sha256=${raw_super_hash}"
    echo "raw_system_b_slice_sha256=${raw_system_b_slice_hash}"
    echo "lpdump_slot0=${OUT_SPARSE}.lpdump-slot0.txt"
    echo "lpdump_slot0_sha256=${lpdump_slot0_hash}"
    echo "lpdump_slot1=${OUT_SPARSE}.lpdump-slot1.txt"
    echo "lpdump_slot1_sha256=${lpdump_slot1_hash}"
    echo "lpdump_all=${OUT_SPARSE}.lpdump.txt"
    echo "lpdump_all_sha256=${lpdump_all_hash}"
    echo "keyguard_behavior_sha256=${EXPECTED_BEHAVIOR_APK_SHA256}"
    echo "held_stock_sha256=${EXPECTED_STOCK_APK_SHA256}"
    echo "changed_logical_blocks=${changed_blocks}"
    echo "patched_partitions=system_b"
    echo "system_manifest=${SYSTEM_MANIFEST}"
    echo "build_report=${REPORT}"
    echo "built_at=$(date -u +%Y-%m-%dT%H:%M:%SZ)"
    echo
    shasum -a 256 "$OUT_SPARSE" "$SYSTEM_B_IMG" "$BEHAVIOR_APK" "$STOCK_APK" "$SOURCE_SPARSE"
  } > "$MANIFEST"
  cp "$MANIFEST" "${OUT_SPARSE}.SHA256SUMS.txt"

  echo "super_sparse_image=${OUT_SPARSE}"
  echo "super_sparse_sha256=${sparse_hash}"
  echo "result=PASS_BUILD_V0KG2_TORCH_OBSERVER_NULL_GUARD"
} 2>&1 | tee "$REPORT"

echo "Sparse super: ${OUT_SPARSE}"
echo "System image: ${SYSTEM_B_IMG}"
echo "Manifest: ${MANIFEST}"
echo "System manifest: ${SYSTEM_MANIFEST}"
echo "Report: ${REPORT}"
echo "Flash gate: independent exact user confirmation required."
