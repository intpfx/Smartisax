#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEBUGFS="${DEBUGFS:-/opt/homebrew/opt/e2fsprogs/sbin/debugfs}"
E2FSCK="${E2FSCK:-/opt/homebrew/opt/e2fsprogs/sbin/e2fsck}"
E2FSPROGS_FAKE_TIME="${E2FSPROGS_FAKE_TIME:-1784448000}"
export E2FSPROGS_FAKE_TIME
EXT4_FIXED_TIME_HEX="${EXT4_FIXED_TIME_HEX:-0x6a5c8400}"
AVBTOOL="${AVBTOOL:-${ROOT_DIR}/hard-rom/tools/avbtool.py}"
FEC="${FEC:-${ROOT_DIR}/third_party/aosp-system-extras-fec/bin/fec}"
SPARSE_TOOL="${SPARSE_TOOL:-${ROOT_DIR}/tools/r2-sparse-partition-patch.py}"
DIRENT_TOOL="${DIRENT_TOOL:-${ROOT_DIR}/tools/r2-ext4-rename-dirent.py}"
SPARSE_EVIDENCE="${SPARSE_EVIDENCE:-${ROOT_DIR}/tools/r2-sparse-logical-evidence.py}"
LPDUMP="${LPDUMP:-${ROOT_DIR}/third_party/lpunpack_and_lpmake_cmake/bin/lpdump}"

VARIANT="v0.media1-qcom-extractor-fallback"
SOURCE_VARIANT="v0.kg2-torch-observer-null-guard"
SOURCE_SPARSE="${SOURCE_SPARSE:-${ROOT_DIR}/hard-rom/build/super-otatrust-v0.kg2-torch-observer-null-guard.sparse.img}"
SOURCE_SPARSE_SHA256="160ce0055b33517db545e0c653d456b313f92c4449d0d22d9df56ccb50806362"
SOURCE_SYSTEM_B="${SOURCE_SYSTEM_B:-${ROOT_DIR}/hard-rom/build/system-otatrust-v0.kg2-torch-observer-null-guard.img}"
SOURCE_SYSTEM_B_SHA256="0efd2006a2569e1ddc4350aa18de162dfdb37d56ba3353557a5edb8b6771fffa"
SOURCE_SYSTEM_EXT_B_SHA256="3f994cb1a7f2e82af007969ce7035e0ded83da90a0bef20f6142ac7e303c4f6a"
SOURCE_SYSTEM_EXT_EXT4_SHA256="a38c3b15b3551274bc2775f0d5389c68ef07a5d04502fee7b7e3e2a8adcdf706"

SYSTEM_B_EXTENT="system_b=8306688:6217336"
SYSTEM_EXT_B_EXTENT="system_ext_b=14524416:578352"
SYSTEM_EXT_B_PARTITION_SIZE=296116224
SYSTEM_EXT_B_EXT4_SIZE=291360768
SYSTEM_EXT_B_SALT="fd64da91753a58a5c95717d8e67e8147f314f9635769d2b6983c01adb98797a6"
RAW_SUPER_SIZE=10737418240
EXPECTED_LPDUMP_SLOT0_SHA256="917f21938a2b4fe642a7b07f454115b72448f02979aeaca94714f02125530cf8"
EXPECTED_LPDUMP_SLOT1_SHA256="7d754c174a148afb79e2593b47ba3e5c3aeae1e03e9b2bc75a93cc45a31f47d7"

LIB32_OLD="/lib/extractors/libmmparserextractor.so"
LIB32_NEW="/lib/extractors/libmmparserextractor.no"
LIB32_INODE=579
LIB32_DIR="/lib/extractors"
LIB32_DIR_INODE=578
LIB32_DIR_BLOCK=32799
LIB32_SHA256="b088fd9d7af9b1848f1106c12a755eefea2f2d52997e46ea77896a197bf7eaf8"
LIB64_OLD="/lib64/extractors/libmmparserextractor.so"
LIB64_NEW="/lib64/extractors/libmmparserextractor.no"
LIB64_INODE=851
LIB64_DIR="/lib64/extractors"
LIB64_DIR_INODE=850
LIB64_DIR_BLOCK=65564
LIB64_SHA256="3e5b83abaadd2a91fb597eef3e03e7610137abb0f9cda5f113cd749e05c473fe"
LITE32="/lib/libmmparser_lite.so"
LITE32_INODE=627
LITE32_SHA256="392508f19d5a00ba0e62738042dd198cf02f95a17b1d150c1ae4377be82558ef"
LITE64="/lib64/libmmparser_lite.so"
LITE64_INODE=911
LITE64_SHA256="76b36b78dc7673ec14b4c913fc4fb67507cea94bb1f212e49b97f8aa91d2d254"
PRE_FSCK_CHANGED_OFFSETS="134344757 268550197"
FINAL_EXT4_CHANGED_OFFSETS="1072 1073 1074 1088 1089 1090 1400 134344757 268550197"

OUT_DIR="${ROOT_DIR}/hard-rom/build"
WORK_ROOT="${ROOT_DIR}/hard-rom/work/${VARIANT}"
WORK_DIR="${WORK_ROOT}/build"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
SYSTEM_EXT_B_IMG="${OUT_DIR}/system-ext-otatrust-${VARIANT}.img"
OUT_SPARSE="${OUT_DIR}/super-otatrust-${VARIANT}.sparse.img"
SYSTEM_EXT_MANIFEST="${OUT_DIR}/system-ext-otatrust-${VARIANT}.SHA256SUMS.txt"
MANIFEST="${OUT_DIR}/super-otatrust-${VARIANT}.SHA256SUMS.txt"
REPORT="${INSPECT_DIR}/build-${VARIANT}-$(date '+%Y%m%d-%H%M%S').txt"
RAW_SUPER="${WORK_DIR}/super-${VARIANT}.metadata-skeleton.raw.img"
SOURCE_PARTITION="${WORK_DIR}/system-ext-b-source.img"
SOURCE_EXT4="${WORK_DIR}/system-ext-b-source-ext4.img"

trap 'rm -f "${RAW_SUPER:-}"' EXIT

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-hardrom-build-v0.media1-qcom-extractor-fallback.sh

Builds an offline system_ext_b-only candidate. It renames the two public QCOM
extractor plugin entries from libmmparserextractor.so to the same-length
libmmparserextractor.no name, preserving both file inodes, extents, contents,
metadata, and the untouched libmmparser_lite.so files. It never uses adb or
fastboot and does not authorize flashing or restoring quarantined media.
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
  [ "$actual" = "$expected" ] || die "hash mismatch for ${path}: actual=${actual} expected=${expected}"
}

check_size() {
  local label="$1" path="$2" expected="$3" actual
  actual="$(size_bytes "$path")"
  [ "$actual" -eq "$expected" ] || die "${label} size mismatch: actual=${actual} expected=${expected}"
}

debugfs_stat() { "$DEBUGFS" -R "stat $2" "$1" 2>/dev/null; }
debugfs_inode() { debugfs_stat "$1" "$2" | awk '$1 == "Inode:" {print $2; exit}'; }
debugfs_blocks() { "$DEBUGFS" -R "blocks $2" "$1" 2>/dev/null | grep -v '^debugfs ' | tr -s '[:space:]' ' ' | sed 's/^ //;s/ $//'; }
debugfs_stat_value() {
  "$DEBUGFS" -R stats "$1" 2>/dev/null | awk -F: -v k="$2" '$1 == k {gsub(/^[ \t]+/, "", $2); print $2; exit}'
}
debugfs_path_exists() {
  local output
  output="$("$DEBUGFS" -R "stat $2" "$1" 2>&1 || true)"
  ! grep -q 'File not found' <<<"$output"
}
debugfs_dump() {
  rm -f "$3"
  "$DEBUGFS" -R "dump $2 $3" "$1" >/dev/null 2>&1
  need_file "$3"
}

fsck_rw() {
  local rc=0
  "$E2FSCK" -fy "$1" > "$2" 2>&1 || rc=$?
  [ "$rc" -le 1 ] || die "e2fsck -fy failed for $1 with exit code ${rc}"
}

fsck_ro() {
  local rc=0
  "$E2FSCK" -fn "$1" > "$2" 2>&1 || rc=$?
  [ "$rc" -eq 0 ] || die "e2fsck -fn failed for $1 with exit code ${rc}"
}

assert_dir_block_owner() {
  local image="$1" block="$2" expected_inode="$3" actual
  actual="$("$DEBUGFS" -R "icheck ${block}" "$image" 2>/dev/null | awk -v b="$block" '$1 == b {print $2; exit}')"
  [ "$actual" = "$expected_inode" ] || die "directory block ${block} owner mismatch: actual=${actual:-missing} expected=${expected_inode}"
}

assert_not_htree() {
  local output
  output="$("$DEBUGFS" -R "htree $2" "$1" 2>&1 || true)"
  grep -q 'Not a hash-indexed directory' <<<"$output" || die "$2 unexpectedly uses a hash-indexed directory"
}

read_u32_le() { od -An -tu4 -j "$2" -N 4 "$1" | tr -d '[:space:]'; }

normalize_ext4_super_times() {
  local cmd_file="${WORK_DIR}/normalize-ext4-super-times.debugfs"
  [ "$((EXT4_FIXED_TIME_HEX))" -eq "$E2FSPROGS_FAKE_TIME" ] || die "fixed ext4 hex/epoch mismatch"
  {
    echo "set_current_time ${E2FSPROGS_FAKE_TIME}"
    echo "set_super_value lastcheck ${EXT4_FIXED_TIME_HEX}"
    echo "set_super_value wtime ${EXT4_FIXED_TIME_HEX}"
  } > "$cmd_file"
  "$DEBUGFS" -w -f "$cmd_file" "$1" >/dev/null
  [ "$(read_u32_le "$1" 1072)" = "$E2FSPROGS_FAKE_TIME" ] || die "ext4 wtime normalization failed"
  [ "$(read_u32_le "$1" 1088)" = "$E2FSPROGS_FAKE_TIME" ] || die "ext4 lastcheck normalization failed"
}

byte_diff() {
  python3 - "$1" "$2" "$3" "$4" <<'PY'
import sys
from pathlib import Path

left = Path(sys.argv[1])
right = Path(sys.argv[2])
expected = [int(value) for value in sys.argv[3].split()]
report = Path(sys.argv[4])
changes = []
old_new = []
offset = 0
with left.open("rb") as lhs, right.open("rb") as rhs:
    while True:
        before = lhs.read(1024 * 1024)
        after = rhs.read(1024 * 1024)
        if not before and not after:
            break
        if len(before) != len(after):
            raise SystemExit("compared images have different sizes")
        for index, (old, new) in enumerate(zip(before, after)):
            if old != new:
                absolute = offset + index
                changes.append(absolute)
                old_new.append((absolute, old, new))
        offset += len(before)
if changes != expected:
    raise SystemExit(f"byte-diff mismatch: actual={changes} expected={expected}")
report.write_text(
    f"left={left}\nright={right}\nchanged_byte_count={len(changes)}\n"
    + "changed_offsets=" + " ".join(map(str, changes)) + "\n"
    + "".join(f"change={position}:0x{old:02x}->0x{new:02x}\n" for position, old, new in old_new),
    encoding="utf-8",
)
print(f"changed_byte_count={len(changes)}")
print("changed_offsets=" + " ".join(map(str, changes)))
PY
}

snapshot_inode() {
  local image="$1" path="$2" tag="$3"
  debugfs_stat "$image" "$path" > "${WORK_DIR}/${tag}.stat.txt"
  debugfs_blocks "$image" "$path" > "${WORK_DIR}/${tag}.blocks.txt"
}

verify_inode_snapshot() {
  local image="$1" path="$2" tag="$3" expected_inode="$4"
  [ "$(debugfs_inode "$image" "$path")" = "$expected_inode" ] || die "$path inode changed"
  debugfs_stat "$image" "$path" > "${WORK_DIR}/${tag}.after.stat.txt"
  debugfs_blocks "$image" "$path" > "${WORK_DIR}/${tag}.after.blocks.txt"
  cmp -s "${WORK_DIR}/${tag}.stat.txt" "${WORK_DIR}/${tag}.after.stat.txt" || die "$path inode metadata changed"
  cmp -s "${WORK_DIR}/${tag}.blocks.txt" "${WORK_DIR}/${tag}.after.blocks.txt" || die "$path extents changed"
}

verify_file_hash() {
  local image="$1" path="$2" expected="$3" tag="$4" dump
  dump="${WORK_DIR}/${tag}.dump"
  debugfs_dump "$image" "$path" "$dump"
  require_hash "$dump" "$expected"
}

rebuild_system_ext_footer() {
  PATH="$(dirname "$FEC"):${PATH}" python3 "$AVBTOOL" add_hashtree_footer \
    --image "$1" \
    --partition_size "$SYSTEM_EXT_B_PARTITION_SIZE" \
    --partition_name system_ext \
    --hash_algorithm sha1 \
    --salt "$SYSTEM_EXT_B_SALT" \
    --block_size 4096 \
    --fec_num_roots 2 \
    --prop com.android.build.system_ext.fingerprint:qti/aries/aries:11/RKQ1.201217.002/1658135499:user/dev-keys \
    --prop com.android.build.system_ext.os_version:11 \
    --prop com.android.build.system_ext.security_patch:2022-06-10
}

case "${1:-}" in
  "") ;;
  -h|--help|help) usage; exit 0 ;;
  *) usage >&2; exit 2 ;;
esac

need_executable "$DEBUGFS"
need_executable "$E2FSCK"
need_executable "$FEC"
need_executable "$SPARSE_TOOL"
need_executable "$DIRENT_TOOL"
need_executable "$SPARSE_EVIDENCE"
need_executable "$LPDUMP"
need_file "$AVBTOOL"
require_hash "$SOURCE_SPARSE" "$SOURCE_SPARSE_SHA256"
require_hash "$SOURCE_SYSTEM_B" "$SOURCE_SYSTEM_B_SHA256"

mkdir -p "$OUT_DIR" "$WORK_DIR" "$INSPECT_DIR"
rm -f "$SYSTEM_EXT_B_IMG" "$OUT_SPARSE" "$SYSTEM_EXT_MANIFEST" "$MANIFEST" \
  "${OUT_SPARSE}.SHA256SUMS.txt" "${OUT_SPARSE}.lpdump-slot0.txt" \
  "${OUT_SPARSE}.lpdump-slot1.txt" "${OUT_SPARSE}.lpdump.txt" "$RAW_SUPER"
find "$WORK_DIR" -mindepth 1 -maxdepth 1 -type f -delete

{
  echo "# ${VARIANT} offline build"
  echo "timestamp=$(date '+%Y-%m-%d %H:%M:%S')"
  echo "source_variant=${SOURCE_VARIANT}"
  echo "boundary=offline only; no adb, no fastboot, no flash, no reboot, no media restore, no /data mutation"
  echo

  echo "## extract and verify accepted system_ext_b"
  "$SPARSE_TOOL" \
    --source-sparse "$SOURCE_SPARSE" \
    --extent "$SYSTEM_EXT_B_EXTENT" \
    --extract-image "system_ext_b=${SOURCE_PARTITION}"
  require_hash "$SOURCE_PARTITION" "$SOURCE_SYSTEM_EXT_B_SHA256"
  cp -c "$SOURCE_PARTITION" "$SYSTEM_EXT_B_IMG"
  python3 "$AVBTOOL" erase_footer --image "$SYSTEM_EXT_B_IMG"
  check_size source_system_ext_ext4 "$SYSTEM_EXT_B_IMG" "$SYSTEM_EXT_B_EXT4_SIZE"
  require_hash "$SYSTEM_EXT_B_IMG" "$SOURCE_SYSTEM_EXT_EXT4_SHA256"
  cp -c "$SYSTEM_EXT_B_IMG" "$SOURCE_EXT4"
  fsck_ro "$SYSTEM_EXT_B_IMG" "${WORK_DIR}/source-e2fsck-fn.txt"
  [ "$(debugfs_stat_value "$SYSTEM_EXT_B_IMG" 'Filesystem volume name')" = system_ext ] || die "system_ext label changed"
  grep -qw shared_blocks <<<"$(debugfs_stat_value "$SYSTEM_EXT_B_IMG" 'Filesystem features')" || die "shared_blocks feature missing"
  source_free_blocks="$(debugfs_stat_value "$SYSTEM_EXT_B_IMG" 'Free blocks')"
  source_free_inodes="$(debugfs_stat_value "$SYSTEM_EXT_B_IMG" 'Free inodes')"
  [ "$source_free_blocks" -eq 175 ] || die "unexpected source free blocks: ${source_free_blocks}"
  [ "$source_free_inodes" -eq 5 ] || die "unexpected source free inodes: ${source_free_inodes}"

  echo "## source directory, inode, extent, and content gates"
  assert_dir_block_owner "$SYSTEM_EXT_B_IMG" "$LIB32_DIR_BLOCK" "$LIB32_DIR_INODE"
  assert_dir_block_owner "$SYSTEM_EXT_B_IMG" "$LIB64_DIR_BLOCK" "$LIB64_DIR_INODE"
  assert_not_htree "$SYSTEM_EXT_B_IMG" "$LIB32_DIR"
  assert_not_htree "$SYSTEM_EXT_B_IMG" "$LIB64_DIR"
  debugfs_path_exists "$SYSTEM_EXT_B_IMG" "$LIB32_OLD" || die "missing $LIB32_OLD"
  debugfs_path_exists "$SYSTEM_EXT_B_IMG" "$LIB64_OLD" || die "missing $LIB64_OLD"
  ! debugfs_path_exists "$SYSTEM_EXT_B_IMG" "$LIB32_NEW" || die "target $LIB32_NEW already exists"
  ! debugfs_path_exists "$SYSTEM_EXT_B_IMG" "$LIB64_NEW" || die "target $LIB64_NEW already exists"
  snapshot_inode "$SYSTEM_EXT_B_IMG" "$LIB32_OLD" lib32-plugin
  snapshot_inode "$SYSTEM_EXT_B_IMG" "$LIB64_OLD" lib64-plugin
  snapshot_inode "$SYSTEM_EXT_B_IMG" "$LITE32" lib32-lite
  snapshot_inode "$SYSTEM_EXT_B_IMG" "$LITE64" lib64-lite
  [ "$(debugfs_inode "$SYSTEM_EXT_B_IMG" "$LIB32_OLD")" = "$LIB32_INODE" ] || die "32-bit plugin inode changed"
  [ "$(debugfs_inode "$SYSTEM_EXT_B_IMG" "$LIB64_OLD")" = "$LIB64_INODE" ] || die "64-bit plugin inode changed"
  [ "$(debugfs_inode "$SYSTEM_EXT_B_IMG" "$LITE32")" = "$LITE32_INODE" ] || die "32-bit lite inode changed"
  [ "$(debugfs_inode "$SYSTEM_EXT_B_IMG" "$LITE64")" = "$LITE64_INODE" ] || die "64-bit lite inode changed"
  verify_file_hash "$SYSTEM_EXT_B_IMG" "$LIB32_OLD" "$LIB32_SHA256" source-lib32-plugin
  verify_file_hash "$SYSTEM_EXT_B_IMG" "$LIB64_OLD" "$LIB64_SHA256" source-lib64-plugin
  verify_file_hash "$SYSTEM_EXT_B_IMG" "$LITE32" "$LITE32_SHA256" source-lib32-lite
  verify_file_hash "$SYSTEM_EXT_B_IMG" "$LITE64" "$LITE64_SHA256" source-lib64-lite

  echo "## atomically rename exactly two ext4 directory entries"
  "$DIRENT_TOOL" \
    --image "$SYSTEM_EXT_B_IMG" \
    --rename "${LIB32_DIR_BLOCK}:${LIB32_INODE}:libmmparserextractor.so:libmmparserextractor.no" \
    --rename "${LIB64_DIR_BLOCK}:${LIB64_INODE}:libmmparserextractor.so:libmmparserextractor.no" \
    --report "${WORK_DIR}/dirent-patch.txt"
  byte_diff "$SOURCE_EXT4" "$SYSTEM_EXT_B_IMG" "$PRE_FSCK_CHANGED_OFFSETS" "${WORK_DIR}/pre-fsck-byte-diff.txt"
  ! debugfs_path_exists "$SYSTEM_EXT_B_IMG" "$LIB32_OLD" || die "32-bit public .so name remains"
  ! debugfs_path_exists "$SYSTEM_EXT_B_IMG" "$LIB64_OLD" || die "64-bit public .so name remains"
  debugfs_path_exists "$SYSTEM_EXT_B_IMG" "$LIB32_NEW" || die "32-bit held .no name missing"
  debugfs_path_exists "$SYSTEM_EXT_B_IMG" "$LIB64_NEW" || die "64-bit held .no name missing"
  verify_inode_snapshot "$SYSTEM_EXT_B_IMG" "$LIB32_NEW" lib32-plugin "$LIB32_INODE"
  verify_inode_snapshot "$SYSTEM_EXT_B_IMG" "$LIB64_NEW" lib64-plugin "$LIB64_INODE"

  echo "## deterministic fsck and final ext4 audit"
  fsck_rw "$SYSTEM_EXT_B_IMG" "${WORK_DIR}/candidate-e2fsck-fy.txt"
  normalize_ext4_super_times "$SYSTEM_EXT_B_IMG"
  fsck_ro "$SYSTEM_EXT_B_IMG" "${WORK_DIR}/candidate-e2fsck-fn.txt"
  byte_diff "$SOURCE_EXT4" "$SYSTEM_EXT_B_IMG" "$FINAL_EXT4_CHANGED_OFFSETS" "${WORK_DIR}/final-ext4-byte-diff.txt"
  [ "$(debugfs_stat_value "$SYSTEM_EXT_B_IMG" 'Free blocks')" -eq "$source_free_blocks" ] || die "free blocks changed"
  [ "$(debugfs_stat_value "$SYSTEM_EXT_B_IMG" 'Free inodes')" -eq "$source_free_inodes" ] || die "free inodes changed"
  assert_dir_block_owner "$SYSTEM_EXT_B_IMG" "$LIB32_DIR_BLOCK" "$LIB32_DIR_INODE"
  assert_dir_block_owner "$SYSTEM_EXT_B_IMG" "$LIB64_DIR_BLOCK" "$LIB64_DIR_INODE"
  assert_not_htree "$SYSTEM_EXT_B_IMG" "$LIB32_DIR"
  assert_not_htree "$SYSTEM_EXT_B_IMG" "$LIB64_DIR"
  verify_inode_snapshot "$SYSTEM_EXT_B_IMG" "$LIB32_NEW" lib32-plugin "$LIB32_INODE"
  verify_inode_snapshot "$SYSTEM_EXT_B_IMG" "$LIB64_NEW" lib64-plugin "$LIB64_INODE"
  verify_inode_snapshot "$SYSTEM_EXT_B_IMG" "$LITE32" lib32-lite "$LITE32_INODE"
  verify_inode_snapshot "$SYSTEM_EXT_B_IMG" "$LITE64" lib64-lite "$LITE64_INODE"
  verify_file_hash "$SYSTEM_EXT_B_IMG" "$LIB32_NEW" "$LIB32_SHA256" final-lib32-plugin
  verify_file_hash "$SYSTEM_EXT_B_IMG" "$LIB64_NEW" "$LIB64_SHA256" final-lib64-plugin
  verify_file_hash "$SYSTEM_EXT_B_IMG" "$LITE32" "$LITE32_SHA256" final-lib32-lite
  verify_file_hash "$SYSTEM_EXT_B_IMG" "$LITE64" "$LITE64_SHA256" final-lib64-lite
  final_ext4_hash="$(sha256_one "$SYSTEM_EXT_B_IMG")"
  echo "final_ext4_sha256=${final_ext4_hash}"
  echo "free_blocks=${source_free_blocks}"
  echo "free_inodes=${source_free_inodes}"

  echo "## rebuild system_ext_b AVB/FEC"
  rebuild_system_ext_footer "$SYSTEM_EXT_B_IMG"
  check_size system_ext_b "$SYSTEM_EXT_B_IMG" "$SYSTEM_EXT_B_PARTITION_SIZE"
  python3 "$AVBTOOL" info_image --image "$SYSTEM_EXT_B_IMG" > "${WORK_DIR}/system-ext-avb-info.txt"
  grep -q 'FEC num roots:         2' "${WORK_DIR}/system-ext-avb-info.txt" || die "system_ext lost FEC"
  grep -q 'Partition Name:        system_ext' "${WORK_DIR}/system-ext-avb-info.txt" || die "system_ext AVB partition name changed"
  grep -q "Salt:                  ${SYSTEM_EXT_B_SALT}" "${WORK_DIR}/system-ext-avb-info.txt" || die "system_ext AVB salt changed"
  system_ext_hash="$(sha256_one "$SYSTEM_EXT_B_IMG")"
  echo "system_ext_b_sha256=${system_ext_hash}"

  echo "## patch accepted sparse super and verify retained system_b"
  "$SPARSE_TOOL" \
    --source-sparse "$SOURCE_SPARSE" \
    --extent "$SYSTEM_EXT_B_EXTENT" \
    --out "$OUT_SPARSE" \
    --image "system_ext_b=${SYSTEM_EXT_B_IMG}" \
    --variant "$VARIANT"
  "$SPARSE_TOOL" \
    --source-sparse "$OUT_SPARSE" \
    --extent "$SYSTEM_EXT_B_EXTENT" \
    --verify-image "system_ext_b=${SYSTEM_EXT_B_IMG}"
  "$SPARSE_TOOL" \
    --source-sparse "$OUT_SPARSE" \
    --extent "$SYSTEM_B_EXTENT" \
    --verify-image "system_b=${SOURCE_SYSTEM_B}"
  sparse_hash="$(sha256_one "$OUT_SPARSE")"

  echo "## logical raw hash and low-space lpdump evidence"
  sparse_evidence="$("$SPARSE_EVIDENCE" \
    --source-sparse "$OUT_SPARSE" \
    --logical-sha256 \
    --metadata-skeleton "$RAW_SUPER" \
    --prefix-bytes 4194304)"
  printf '%s\n' "$sparse_evidence"
  raw_hash="$(awk -F= '$1 == "logical_sha256" {print $2; exit}' <<<"$sparse_evidence")"
  [ -n "$raw_hash" ] || die "logical raw super hash missing"
  check_size raw_super_metadata_skeleton "$RAW_SUPER" "$RAW_SUPER_SIZE"
  skeleton_blocks="$(stat -f %b "$RAW_SUPER")"
  [ "$skeleton_blocks" -le 16384 ] || die "metadata skeleton allocated too many 512-byte blocks: ${skeleton_blocks}"
  raw_system_ext_hash="$system_ext_hash"
  "$LPDUMP" -s 0 "$RAW_SUPER" > "${OUT_SPARSE}.lpdump-slot0.txt"
  "$LPDUMP" -s 1 "$RAW_SUPER" > "${OUT_SPARSE}.lpdump-slot1.txt"
  cat "${OUT_SPARSE}.lpdump-slot0.txt" "${OUT_SPARSE}.lpdump-slot1.txt" > "${OUT_SPARSE}.lpdump.txt"
  lpdump0_hash="$(sha256_one "${OUT_SPARSE}.lpdump-slot0.txt")"
  lpdump1_hash="$(sha256_one "${OUT_SPARSE}.lpdump-slot1.txt")"
  [ "$lpdump0_hash" = "$EXPECTED_LPDUMP_SLOT0_SHA256" ] || die "slot0 lpdump changed"
  [ "$lpdump1_hash" = "$EXPECTED_LPDUMP_SLOT1_SHA256" ] || die "slot1 lpdump changed"
  grep -q 'system_ext_b (578352 sectors)' "${OUT_SPARSE}.lpdump-slot1.txt" || die "system_ext_b extent changed"
  rm -f "$RAW_SUPER"
  echo "logical_raw_super_sha256=${raw_hash}"
  echo "metadata_skeleton_allocated_512_blocks=${skeleton_blocks}"
  echo "lpdump_slot0_sha256=${lpdump0_hash}"
  echo "lpdump_slot1_sha256=${lpdump1_hash}"

  {
    echo "variant=${VARIANT}"
    echo "source_variant=${SOURCE_VARIANT}"
    echo "boundary=offline system_ext_b build only; independent exact flash and media-restore confirmations required"
    echo "source_system_ext_b_sha256=${SOURCE_SYSTEM_EXT_B_SHA256}"
    echo "source_system_ext_ext4_sha256=${SOURCE_SYSTEM_EXT_EXT4_SHA256}"
    echo "system_ext_b_image=${SYSTEM_EXT_B_IMG}"
    echo "system_ext_b_sha256=${system_ext_hash}"
    echo "system_ext_ext4_sha256=${final_ext4_hash}"
    echo "pre_fsck_changed_offsets=${PRE_FSCK_CHANGED_OFFSETS}"
    echo "final_ext4_changed_offsets=${FINAL_EXT4_CHANGED_OFFSETS}"
    echo "qcom_lib32_held_path=${LIB32_NEW}"
    echo "qcom_lib32_inode=${LIB32_INODE}"
    echo "qcom_lib32_sha256=${LIB32_SHA256}"
    echo "qcom_lib64_held_path=${LIB64_NEW}"
    echo "qcom_lib64_inode=${LIB64_INODE}"
    echo "qcom_lib64_sha256=${LIB64_SHA256}"
    echo "lite32_path=${LITE32}"
    echo "lite32_inode=${LITE32_INODE}"
    echo "lite32_sha256=${LITE32_SHA256}"
    echo "lite64_path=${LITE64}"
    echo "lite64_inode=${LITE64_INODE}"
    echo "lite64_sha256=${LITE64_SHA256}"
    echo "free_blocks=${source_free_blocks}"
    echo "free_inodes=${source_free_inodes}"
    echo "fec_status=system_ext_b_generated_roots_2"
    echo "build_report=${REPORT}"
    echo
    shasum -a 256 "$SYSTEM_EXT_B_IMG" "$SOURCE_PARTITION" "$SOURCE_SPARSE"
  } > "$SYSTEM_EXT_MANIFEST"

  {
    echo "variant=${VARIANT}"
    echo "source_variant=${SOURCE_VARIANT}"
    echo "boundary=offline sparse build only; independent exact flash and media-restore confirmations required"
    echo "source_sparse=${SOURCE_SPARSE}"
    echo "source_sparse_sha256=${SOURCE_SPARSE_SHA256}"
    echo "system_ext_b_extent=${SYSTEM_EXT_B_EXTENT}"
    echo "system_ext_b_image=${SYSTEM_EXT_B_IMG}"
    echo "system_ext_b_sha256=${system_ext_hash}"
    echo "system_ext_ext4_sha256=${final_ext4_hash}"
    echo "super_sparse_image=${OUT_SPARSE}"
    echo "super_sparse_sha256=${sparse_hash}"
    echo "logical_raw_super_sha256=${raw_hash}"
    echo "logical_system_ext_b_slice_sha256=${raw_system_ext_hash}"
    echo "raw_hash_method=sparse chunk streaming over all 10737418240 logical bytes"
    echo "lpdump_method=4194304-byte metadata prefix in a sparse 10737418240-byte raw skeleton"
    echo "retained_system_b_sha256=${SOURCE_SYSTEM_B_SHA256}"
    echo "lpdump_slot0_sha256=${lpdump0_hash}"
    echo "lpdump_slot1_sha256=${lpdump1_hash}"
    echo "patched_partitions=system_ext_b"
    echo "retained_partitions_from_source=all_except_system_ext_b"
    echo "quarantined_media_restore=not_performed"
    echo "flash_gate=not_authorized"
    echo "system_ext_manifest=${SYSTEM_EXT_MANIFEST}"
    echo "build_report=${REPORT}"
    echo
    shasum -a 256 "$OUT_SPARSE" "$SYSTEM_EXT_B_IMG" "$SOURCE_SYSTEM_B" "$SOURCE_SPARSE"
  } > "$MANIFEST"
  cp "$MANIFEST" "${OUT_SPARSE}.SHA256SUMS.txt"

  echo "system_ext_b_sha256=${system_ext_hash}"
  echo "super_sparse_sha256=${sparse_hash}"
  echo "result=PASS_BUILD_V0MEDIA1_QCOM_EXTRACTOR_FALLBACK"
} 2>&1 | tee "$REPORT"

echo "Sparse super: ${OUT_SPARSE}"
echo "System_ext image: ${SYSTEM_EXT_B_IMG}"
echo "Manifest: ${MANIFEST}"
echo "Report: ${REPORT}"
echo "Flash gate: independent exact user confirmation required."
