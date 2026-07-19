#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEBUGFS="${DEBUGFS:-/opt/homebrew/opt/e2fsprogs/sbin/debugfs}"
E2FSCK="${E2FSCK:-/opt/homebrew/opt/e2fsprogs/sbin/e2fsck}"
E2FSPROGS_FAKE_TIME="${E2FSPROGS_FAKE_TIME:-1784379600}"
export E2FSPROGS_FAKE_TIME
EXT4_FIXED_TIME_HEX="${EXT4_FIXED_TIME_HEX:-0x6a5b78d0}"
AVBTOOL="${AVBTOOL:-${ROOT_DIR}/hard-rom/tools/avbtool.py}"
FEC="${FEC:-${ROOT_DIR}/third_party/aosp-system-extras-fec/bin/fec}"
SPARSE_TOOL="${SPARSE_TOOL:-${ROOT_DIR}/tools/r2-sparse-partition-patch.py}"
SIMG2IMG="${SIMG2IMG:-${ROOT_DIR}/third_party/lpunpack_and_lpmake_cmake/bin/simg2img}"
LPDUMP="${LPDUMP:-${ROOT_DIR}/third_party/lpunpack_and_lpmake_cmake/bin/lpdump}"
APK_BUILDER="${APK_BUILDER:-${ROOT_DIR}/tools/r2-build-keyguard-noop-apk.sh}"
APK_VERIFIER="${APK_VERIFIER:-${ROOT_DIR}/tools/r2-verify-keyguard-noop-apk.sh}"

VARIANT="v0.kg2-keyguard-noop-on-agent016"
SOURCE_VARIANT="v0.agent0.16.1-portal-stop-status"
SOURCE_SYSTEM_B="${SOURCE_SYSTEM_B:-${ROOT_DIR}/hard-rom/build/system-otatrust-v0.agent0.16.1-portal-stop-status.img}"
SOURCE_SYSTEM_B_SHA256="${SOURCE_SYSTEM_B_SHA256:-177213addb030991a199cc1e1a3e143bc908c842aec8ac3dcfc478bd3ef71902}"
SOURCE_SPARSE="${SOURCE_SPARSE:-${ROOT_DIR}/hard-rom/build/super-otatrust-v0.agent0.16.1-portal-stop-status.sparse.img}"
SOURCE_SPARSE_SHA256="${SOURCE_SPARSE_SHA256:-cd917ecce2f03a453f963d35ddaff03a79497e0e226bae7a736473a8625c4d74}"
STOCK_APK="${ROOT_DIR}/hard-rom/build/apk/KeyguardSmartisan-stock-from-agent016.apk"
PROBE_APK="${ROOT_DIR}/hard-rom/build/apk/KeyguardSmartisan-noop-on-agent016.apk"
EXPECTED_STOCK_APK_SHA256="a6d0763133926055d3703f4e9fcb7a2a0b7e73c88486e53e5f564bf906d7e051"
EXPECTED_PROBE_APK_SHA256="4344149d3bd89e298336adfcbe0b8d8b4ca978064612eaeae82abd58e12a8803"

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
TEMP_APK_PATH="${KEYGUARD_DIR}/.KeyguardSmartisan.apk.smartisax-kg2-probe-tmp"
SYSTEM_SELABEL="u:object_r:system_file:s0"
PACKAGE_DIR_MTIME_HEX="${PACKAGE_DIR_MTIME_HEX:-0x6a5b78d0}"
PACKAGE_DIR_MTIME_NOTE="${PACKAGE_DIR_MTIME_NOTE:-2026-07-18 21:00:00 +0800; invalidates PackageManager scan cache for the Keyguard no-op gate}"
MAGIC="APK Sig Block 42"

trap 'rm -f "${RAW_SUPER:-}"' EXIT

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-hardrom-build-v0.kg2-keyguard-noop-on-agent016.sh

Build the KeyguardSmartisan original-certificate no-op ROM candidate from the
live-accepted v0.agent0.16.1 system_b and sparse super.

The accepted stock inode is retained at a hidden non-.apk path. Because this
shared_blocks filesystem has only 161 free blocks, the replacement inode
shares unchanged APK data extents with stock, clones the one external extent
tree, and allocates one new data block for the one-byte signing-magic change.
After replacement the script runs e2fsck -fy and e2fsck -fn, rebuilds AVB/FEC,
and patches only system_b into the accepted sparse super.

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

find_magic_offset() {
  perl -0777 -ne '
    my $magic = $ENV{MAGIC};
    my $i = index($_, $magic);
    die "magic not found\n" if $i < 0;
    my $j = index($_, $magic, $i + 1);
    die "magic appears more than once\n" if $j >= 0;
    print $i;
  ' "$1"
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
  grep -q 'Type: regular.*Mode:  0644' "$stat_file" \
    || die "${path} mode is not 0644"
  grep -q 'User:[[:space:]]*0[[:space:]]*Group:[[:space:]]*0' "$stat_file" \
    || die "${path} owner is not 0:0"
  grep -q 'Size: 40885858' "$stat_file" \
    || die "${path} size changed"
  grep -Fq 'security.selinux (26) = "u:object_r:system_file:s0' "$stat_file" \
    || die "${path} SELinux context changed"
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

  echo "## build and verify Keyguard no-op APK"
  "$APK_BUILDER"
  "$APK_VERIFIER"
  require_hash "$STOCK_APK" "$EXPECTED_STOCK_APK_SHA256"
  require_hash "$PROBE_APK" "$EXPECTED_PROBE_APK_SHA256"
  echo "stock_apk_sha256=${EXPECTED_STOCK_APK_SHA256}"
  echo "probe_apk_sha256=${EXPECTED_PROBE_APK_SHA256}"
  echo

  echo "## copy accepted system_b and remove AVB/FEC footer"
  cp -c "$SOURCE_SYSTEM_B" "$SYSTEM_B_IMG"
  python3 "$AVBTOOL" erase_footer --image "$SYSTEM_B_IMG"
  check_size system_b_pure_ext4 "$SYSTEM_B_IMG" "$SYSTEM_B_EXT4_SIZE"
  fsck_rw "$SYSTEM_B_IMG" "${WORK_DIR}/source-system-e2fsck-fy.txt"
  fsck_ro "$SYSTEM_B_IMG" "${WORK_DIR}/source-system-e2fsck-fn.txt"
  grep -qw shared_blocks <<<"$(debugfs_stat_value "$SYSTEM_B_IMG" 'Filesystem features')" \
    || die "system_b does not advertise shared_blocks"
  debugfs_path_exists "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" \
    || die "accepted Keyguard APK path is absent"
  if debugfs_path_exists "$SYSTEM_B_IMG" "$HELD_APK_PATH" \
    || debugfs_path_exists "$SYSTEM_B_IMG" "$TEMP_APK_PATH"; then
    die "Keyguard held/temp path already exists; refusing ambiguous rebuild"
  fi

  source_stock_dump="${WORK_DIR}/KeyguardSmartisan-source.apk"
  debugfs_dump "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" "$source_stock_dump"
  require_hash "$source_stock_dump" "$EXPECTED_STOCK_APK_SHA256"
  verify_regular_file_metadata "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" source-keyguard-before
  source_inode="$(debugfs_inode "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH")"
  source_etb="$(debugfs_etb0 "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH")"
  [ -n "$source_inode" ] || die "could not resolve accepted Keyguard inode"
  [ -n "$source_etb" ] || die "accepted Keyguard does not have the expected single external extent tree"
  [ "$(debugfs_stat "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" | grep -o '(ETB0):[0-9]*' | wc -l | tr -d ' ')" = "1" ] \
    || die "accepted Keyguard has an unsupported extent-tree shape"

  source_free_blocks="$(debugfs_stat_value "$SYSTEM_B_IMG" 'Free blocks')"
  source_free_inodes="$(debugfs_stat_value "$SYSTEM_B_IMG" 'Free inodes')"
  [ "$source_free_blocks" -ge 2 ] \
    || die "fewer than two free blocks; cannot create safe clone-inode no-op"
  [ "$source_free_inodes" -ge 1 ] \
    || die "no free inode; cannot create safe clone-inode no-op"
  echo "source_inode=${source_inode}"
  echo "source_extent_tree_block=${source_etb}"
  echo "source_free_blocks=${source_free_blocks}"
  echo "source_free_inodes=${source_free_inodes}"
  echo

  echo "## create held stock inode and clone-inode probe"
  setup_cmd="${WORK_DIR}/keyguard-clone-setup.debugfs"
  {
    echo "ln ${KEYGUARD_APK_PATH} ${HELD_APK_PATH}"
    echo "write /dev/null ${TEMP_APK_PATH}"
    echo "copy_inode ${KEYGUARD_APK_PATH} ${TEMP_APK_PATH}"
  } > "$setup_cmd"
  "$DEBUGFS" -w -f "$setup_cmd" "$SYSTEM_B_IMG" >/dev/null

  temp_inode="$(debugfs_inode "$SYSTEM_B_IMG" "$TEMP_APK_PATH")"
  [ -n "$temp_inode" ] || die "could not resolve probe inode"
  [ "$temp_inode" != "$source_inode" ] || die "probe inode unexpectedly equals stock inode"
  [ "$(debugfs_inode "$SYSTEM_B_IMG" "$HELD_APK_PATH")" = "$source_inode" ] \
    || die "held stock path does not reference the accepted stock inode"
  [ "$(debugfs_etb0 "$SYSTEM_B_IMG" "$TEMP_APK_PATH")" = "$source_etb" ] \
    || die "initial probe inode does not clone the stock extent tree"

  magic_offset="$(MAGIC="$MAGIC" find_magic_offset "$STOCK_APK")"
  magic_logical_block="$((magic_offset / 4096))"
  magic_block_offset="$((magic_offset % 4096))"
  stock_magic_physical="$(debugfs_bmap "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" "$magic_logical_block")"
  [ -n "$stock_magic_physical" ] || die "could not map stock Keyguard magic block"

  free_block_output="$("$DEBUGFS" -w -R 'ffb 2' "$SYSTEM_B_IMG" 2>&1)"
  read -r new_extent_block new_data_block \
    <<<"$(awk '/Free blocks found:/ {print $(NF-1), $NF; exit}' <<<"$free_block_output")"
  [ -n "${new_extent_block:-}" ] && [ -n "${new_data_block:-}" ] \
    || die "could not reserve two free blocks"
  [ "$new_extent_block" != "$new_data_block" ] || die "reserved blocks are not distinct"

  dd if="$SYSTEM_B_IMG" of="${WORK_DIR}/keyguard-stock-extent-tree.block" \
    bs=4096 skip="$source_etb" count=1 status=none
  dd if="${WORK_DIR}/keyguard-stock-extent-tree.block" of="$SYSTEM_B_IMG" \
    bs=4096 seek="$new_extent_block" conv=notrunc status=none
  "$DEBUGFS" -w -R "set_inode_field ${TEMP_APK_PATH} block[4] ${new_extent_block}" \
    "$SYSTEM_B_IMG" >/dev/null
  [ "$(debugfs_etb0 "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH")" = "$source_etb" ] \
    || die "stock inode extent tree changed while cloning"
  [ "$(debugfs_etb0 "$SYSTEM_B_IMG" "$TEMP_APK_PATH")" = "$new_extent_block" ] \
    || die "probe inode did not switch to the cloned extent tree"

  dd if="$PROBE_APK" of="${WORK_DIR}/keyguard-probe-magic.block" \
    bs=4096 skip="$magic_logical_block" count=1 status=none
  dd if="${WORK_DIR}/keyguard-probe-magic.block" of="$SYSTEM_B_IMG" \
    bs=4096 seek="$new_data_block" conv=notrunc status=none
  "$DEBUGFS" -w -R "bmap ${TEMP_APK_PATH} ${magic_logical_block} ${new_data_block}" \
    "$SYSTEM_B_IMG" >/dev/null

  [ "$(debugfs_bmap "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" "$magic_logical_block")" = "$stock_magic_physical" ] \
    || die "stock inode magic block changed"
  [ "$(debugfs_bmap "$SYSTEM_B_IMG" "$TEMP_APK_PATH" "$magic_logical_block")" = "$new_data_block" ] \
    || die "probe inode magic block did not switch"
  [ "$(debugfs_bmap "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" 0)" = "$(debugfs_bmap "$SYSTEM_B_IMG" "$TEMP_APK_PATH" 0)" ] \
    || die "unchanged APK data block was not shared"

  swap_cmd="${WORK_DIR}/keyguard-clone-swap.debugfs"
  {
    echo "unlink ${KEYGUARD_APK_PATH}"
    echo "ln ${TEMP_APK_PATH} ${KEYGUARD_APK_PATH}"
    echo "unlink ${TEMP_APK_PATH}"
  } > "$swap_cmd"
  "$DEBUGFS" -w -f "$swap_cmd" "$SYSTEM_B_IMG" >/dev/null
  set_keyguard_dir_time "$SYSTEM_B_IMG"
  debugfs_path_exists "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" \
    || die "replacement Keyguard path is absent"
  debugfs_path_exists "$SYSTEM_B_IMG" "$HELD_APK_PATH" \
    || die "held stock Keyguard path is absent"
  if debugfs_path_exists "$SYSTEM_B_IMG" "$TEMP_APK_PATH"; then
    die "temporary probe path remains after swap"
  fi

  echo "probe_inode=${temp_inode}"
  echo "held_stock_inode=${source_inode}"
  echo "held_stock_path=${HELD_APK_PATH}"
  echo "new_extent_tree_block=${new_extent_block}"
  echo "stock_magic_physical_block=${stock_magic_physical}"
  echo "new_magic_physical_block=${new_data_block}"
  echo "magic_logical_block=${magic_logical_block}"
  echo "magic_block_offset=${magic_block_offset}"
  echo

  echo "## fsck and post-fsck verification"
  fsck_rw "$SYSTEM_B_IMG" "${WORK_DIR}/candidate-system-e2fsck-fy.txt"
  normalize_ext4_super_times "$SYSTEM_B_IMG"
  fsck_ro "$SYSTEM_B_IMG" "${WORK_DIR}/candidate-system-e2fsck-fn.txt"

  probe_dump="${WORK_DIR}/KeyguardSmartisan-probe-postfsck.apk"
  held_dump="${WORK_DIR}/KeyguardSmartisan-stock-held-postfsck.apk"
  debugfs_dump "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" "$probe_dump"
  debugfs_dump "$SYSTEM_B_IMG" "$HELD_APK_PATH" "$held_dump"
  require_hash "$probe_dump" "$EXPECTED_PROBE_APK_SHA256"
  require_hash "$held_dump" "$EXPECTED_STOCK_APK_SHA256"
  unzip -t "$probe_dump" >/dev/null
  unzip -t "$held_dump" >/dev/null
  verify_regular_file_metadata "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH" probe-keyguard-postfsck
  verify_regular_file_metadata "$SYSTEM_B_IMG" "$HELD_APK_PATH" held-keyguard-postfsck
  [ "$(debugfs_inode "$SYSTEM_B_IMG" "$KEYGUARD_APK_PATH")" = "$temp_inode" ] \
    || die "replacement inode changed after fsck"
  [ "$(debugfs_inode "$SYSTEM_B_IMG" "$HELD_APK_PATH")" = "$source_inode" ] \
    || die "held stock inode changed after fsck"
  [ "$(debugfs_mtime_hex "$SYSTEM_B_IMG" "$KEYGUARD_DIR")" = "$PACKAGE_DIR_MTIME_HEX" ] \
    || die "Keyguard directory mtime cache bump was lost"
  final_free_blocks="$(debugfs_stat_value "$SYSTEM_B_IMG" 'Free blocks')"
  [ "$final_free_blocks" -eq "$((source_free_blocks - 2))" ] \
    || die "unexpected free-block delta: source=${source_free_blocks} final=${final_free_blocks}"
  echo "post_fsck_probe_sha256=${EXPECTED_PROBE_APK_SHA256}"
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
    echo "purpose=KeyguardSmartisan same-content original-certificate no-op replacement gate"
    echo "boundary=offline system_b build only; explicit user confirmation required before live flash"
    echo "source_variant=${SOURCE_VARIANT}"
    echo "source_system_b=${SOURCE_SYSTEM_B}"
    echo "source_system_b_sha256=${SOURCE_SYSTEM_B_SHA256}"
    echo "system_b_image=${SYSTEM_B_IMG}"
    echo "system_b_sha256=${final_system_hash}"
    echo "system_b_partition_size=${SYSTEM_B_PARTITION_SIZE}"
    echo "system_b_ext4_size=${SYSTEM_B_EXT4_SIZE}"
    echo "keyguard_apk_path=${KEYGUARD_APK_PATH}"
    echo "keyguard_probe_sha256=${EXPECTED_PROBE_APK_SHA256}"
    echo "held_stock_path=${HELD_APK_PATH}"
    echo "held_stock_sha256=${EXPECTED_STOCK_APK_SHA256}"
    echo "probe_inode=${temp_inode}"
    echo "held_stock_inode=${source_inode}"
    echo "source_extent_tree_block=${source_etb}"
    echo "probe_extent_tree_block=${new_extent_block}"
    echo "stock_magic_physical_block=${stock_magic_physical}"
    echo "probe_magic_physical_block=${new_data_block}"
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
    shasum -a 256 "$SYSTEM_B_IMG" "$PROBE_APK" "$STOCK_APK" "$SOURCE_SYSTEM_B" "$SOURCE_SPARSE"
  } > "$SYSTEM_MANIFEST"

  echo "## patch system_b into accepted sparse super"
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
  [ "$(size_bytes "$RAW_SUPER")" -eq 10737418240 ] \
    || die "raw super size mismatch"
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
    echo "purpose=KeyguardSmartisan same-content original-certificate no-op replacement gate"
    echo "boundary=offline sparse build only; explicit user confirmation required before live flash"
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
    echo "keyguard_probe_sha256=${EXPECTED_PROBE_APK_SHA256}"
    echo "held_stock_sha256=${EXPECTED_STOCK_APK_SHA256}"
    echo "patched_partitions=system_b"
    echo "system_manifest=${SYSTEM_MANIFEST}"
    echo "build_report=${REPORT}"
    echo "built_at=$(date -u +%Y-%m-%dT%H:%M:%SZ)"
    echo
    shasum -a 256 "$OUT_SPARSE" "$SYSTEM_B_IMG" "$PROBE_APK" "$STOCK_APK" "$SOURCE_SPARSE"
  } > "$MANIFEST"
  cp "$MANIFEST" "${OUT_SPARSE}.SHA256SUMS.txt"

  echo "super_sparse_image=${OUT_SPARSE}"
  echo "super_sparse_sha256=${sparse_hash}"
  echo "result=PASS_BUILD_V0KG2_KEYGUARD_NOOP_ON_AGENT016"
} 2>&1 | tee "$REPORT"

echo "Sparse super: ${OUT_SPARSE}"
echo "System image: ${SYSTEM_B_IMG}"
echo "Manifest: ${MANIFEST}"
echo "System manifest: ${SYSTEM_MANIFEST}"
echo "Report: ${REPORT}"
echo "Flash gate: explicit user confirmation required."
