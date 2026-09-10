#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEBUGFS="${DEBUGFS:-/opt/homebrew/opt/e2fsprogs/sbin/debugfs}"
E2FSCK="${E2FSCK:-/opt/homebrew/opt/e2fsprogs/sbin/e2fsck}"
RESIZE2FS="${RESIZE2FS:-/opt/homebrew/opt/e2fsprogs/sbin/resize2fs}"
AVBTOOL="${AVBTOOL:-${ROOT_DIR}/hard-rom/tools/avbtool.py}"
FEC="${FEC:-${ROOT_DIR}/third_party/aosp-system-extras-fec/bin/fec}"
LPMAKE="${LPMAKE:-${ROOT_DIR}/third_party/lpunpack_and_lpmake_cmake/bin/lpmake}"
LPDUMP="${LPDUMP:-${ROOT_DIR}/third_party/lpunpack_and_lpmake_cmake/bin/lpdump}"
EXTENT_TOOL="${EXTENT_TOOL:-${ROOT_DIR}/tools/r2-sparse-extent-tool.py}"
APK_BUILDER="${APK_BUILDER:-${ROOT_DIR}/tools/r2-build-sidebar-kotlin-rewrite-apk.sh}"

VARIANT="${VARIANT:-v0.sidebar-kotlin-rewrite}"
APK_ARTIFACT_TAG="${APK_ARTIFACT_TAG:-sidebar-kotlin-rewrite}"
PURPOSE="${PURPOSE:-Kotlin rewrite of Smartisan One Step Sidebar with functional pure core and observer-driven accessibility compatibility}"
BUILD_RESULT_TAG="${BUILD_RESULT_TAG:-SIDEBAR_KOTLIN_REWRITE}"
SOURCE_VARIANT="${SOURCE_VARIANT:-v0.kg2-torch-observer-null-guard}"
SOURCE_SYSTEM_B="${SOURCE_SYSTEM_B:-${ROOT_DIR}/hard-rom/build/system-otatrust-v0.kg2-torch-observer-null-guard.img}"
SOURCE_SYSTEM_B_SHA256="${SOURCE_SYSTEM_B_SHA256:-0efd2006a2569e1ddc4350aa18de162dfdb37d56ba3353557a5edb8b6771fffa}"
SOURCE_SPARSE="${SOURCE_SPARSE:-${ROOT_DIR}/hard-rom/build/super-otatrust-v0.kg2-torch-observer-null-guard.sparse.img}"
SOURCE_SPARSE_SHA256="${SOURCE_SPARSE_SHA256:-160ce0055b33517db545e0c653d456b313f92c4449d0d22d9df56ccb50806362}"
SOURCE_SYSTEM_B_EXTENT="${SOURCE_SYSTEM_B_EXTENT:-8306688:6217336}"

APK="${APK:-${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.${APK_ARTIFACT_TAG}-v2cert.apk}"
if [ "$APK_ARTIFACT_TAG" = "sidebar-kotlin-rewrite" ]; then
  DEFAULT_APK_SHA256="9dc5cf393e3985dd5f5c2b87e72f658229a6efac628192a5e44d9cb23e12969d"
else
  DEFAULT_APK_SHA256=""
fi
APK_SHA256="${APK_SHA256:-$DEFAULT_APK_SHA256}"
SOURCE_APK_SHA256="${SOURCE_APK_SHA256:-2ceb4dca8d6e9b2c709cf19064b064d3376e24a12190592ca3cf969cdf6206af}"
SERVICES_JAR_BUILDER="${SERVICES_JAR_BUILDER:-}"
SERVICES_JAR_CANDIDATE="${SERVICES_JAR_CANDIDATE:-}"
SERVICES_JAR_CANDIDATE_SHA256="${SERVICES_JAR_CANDIDATE_SHA256:-}"
SOURCE_SERVICES_JAR_SHA256="${SOURCE_SERVICES_JAR_SHA256:-}"

OUT_DIR="${ROOT_DIR}/hard-rom/build"
WORK_DIR="${ROM_WORK_DIR:-${ROOT_DIR}/hard-rom/work/${VARIANT}}"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
SYSTEM_B_IMG="${OUT_DIR}/system-otatrust-${VARIANT}.img"
OUT_SPARSE="${OUT_DIR}/super-otatrust-${VARIANT}.sparse.img"
SYSTEM_MANIFEST="${OUT_DIR}/system-otatrust-${VARIANT}.SHA256SUMS.txt"
SUPER_MANIFEST="${OUT_DIR}/super-otatrust-${VARIANT}.SHA256SUMS.txt"
REPORT="${INSPECT_DIR}/build-${VARIANT}-$(date '+%Y%m%d-%H%M%S').txt"
PREFIX_RAW="${WORK_DIR}/candidate-super-prefix.raw.img"
SOURCE_EXTRACT_DIR="${WORK_DIR}/source-partitions"
SOURCE_PARTITION_HASHES="${WORK_DIR}/source-partition-hashes.tsv"
CANDIDATE_PARTITION_HASHES="${WORK_DIR}/candidate-partition-hashes.tsv"

SUPER_SIZE=10737418240
METADATA_SIZE=65536
METADATA_SLOTS=3
GROUP_A_MAX=5364514816
GROUP_B_MAX=5364514816
SYSTEM_A_SIZE=3052314624
PRODUCT_A_SIZE=255815680
VENDOR_A_SIZE=941768704
ODM_A_SIZE=917504
SOURCE_SYSTEM_B_PARTITION_SIZE="${SOURCE_SYSTEM_B_PARTITION_SIZE:-3183276032}"
SOURCE_SYSTEM_B_EXT4_SIZE="${SOURCE_SYSTEM_B_EXT4_SIZE:-3132964864}"
SYSTEM_B_GROWTH_BYTES="${SYSTEM_B_GROWTH_BYTES:-67108864}"
SYSTEM_B_PARTITION_SIZE=$((SOURCE_SYSTEM_B_PARTITION_SIZE + SYSTEM_B_GROWTH_BYTES))
SYSTEM_B_EXT4_SIZE="${SYSTEM_B_EXT4_SIZE:-$((SOURCE_SYSTEM_B_EXT4_SIZE + SYSTEM_B_GROWTH_BYTES))}"
SYSTEM_EXT_B_SIZE=296116224
PRODUCT_B_SIZE=171110400
VENDOR_B_SIZE=868663296
ODM_B_SIZE=1056768
SYSTEM_B_SALT="fd64da91753a58a5c95717d8e67e8147f314f9635769d2b6983c01adb98797a6"
SYSTEM_SELABEL="u:object_r:system_file:s0"
TARGET_LABEL="${TARGET_LABEL:-Sidebar}"
APK_MANIFEST_PREFIX="${APK_MANIFEST_PREFIX:-sidebar}"
PACKAGE_DIR="${PACKAGE_DIR:-/system/priv-app/Sidebar}"
APK_PATH="${APK_PATH:-${PACKAGE_DIR}/Sidebar.apk}"
HELD_STOCK_TAG="${HELD_STOCK_TAG:-}"
APK_BASENAME="$(basename "$APK_PATH")"
HELD_STOCK_PATH="${HELD_STOCK_PATH:-${PACKAGE_DIR}/.${APK_BASENAME}.smartisax-${HELD_STOCK_TAG}-stock-held}"
TEMP_APK_PATH="${TEMP_APK_PATH:-${PACKAGE_DIR}/.${APK_BASENAME}.smartisax-${HELD_STOCK_TAG}-tmp}"
RETIRE_EXISTING_HELD_PATH="${RETIRE_EXISTING_HELD_PATH:-}"
RETIRE_EXISTING_HELD_SHA256="${RETIRE_EXISTING_HELD_SHA256:-}"
SERVICES_JAR_PATH="/system/framework/services.jar"
SERVICES_JAR_DIR="/system/framework"
E2FSPROGS_FAKE_TIME="${E2FSPROGS_FAKE_TIME:-1785600000}"
FIXED_TIME_HEX="${FIXED_TIME_HEX:-0x6a6e1800}"
MIN_FINAL_FREE_BLOCKS="${MIN_FINAL_FREE_BLOCKS:-14000}"
SOURCE_SYSTEM_EXT_B_START="${SOURCE_SYSTEM_EXT_B_START:-14524416}"
SOURCE_PRODUCT_B_START="${SOURCE_PRODUCT_B_START:-15104000}"
SOURCE_VENDOR_B_START="${SOURCE_VENDOR_B_START:-15439872}"
SOURCE_ODM_B_START="${SOURCE_ODM_B_START:-17137664}"
export E2FSPROGS_FAKE_TIME

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-hardrom-build-sidebar-kotlin-rewrite.sh

Build an offline-only system_b and sparse super containing the selected Sidebar
carrier. The selected source system/super pair remains untouched.
This script never calls adb or fastboot and never flashes or reboots a device.
USAGE
}

die() { echo "error: $*" >&2; exit 1; }
need_file() { [ -f "$1" ] || die "missing file: $1"; }
need_executable() { [ -x "$1" ] || die "missing executable: $1"; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }
size_bytes() { stat -f %z "$1" 2>/dev/null || stat -c %s "$1"; }

check_size() {
  local label="$1" path="$2" expected="$3" actual
  need_file "$path"
  actual="$(size_bytes "$path")"
  [ "$actual" -eq "$expected" ] \
    || die "${label} size mismatch: actual=${actual} expected=${expected}"
}

require_hash() {
  local path="$1" expected="$2" actual
  need_file "$path"
  actual="$(sha256_one "$path")"
  [ "$actual" = "$expected" ] \
    || die "hash mismatch for ${path}: actual=${actual} expected=${expected}"
}

debugfs_path_exists() {
  local output
  output="$("$DEBUGFS" -R "stat $2" "$1" 2>&1 || true)"
  ! grep -q 'File not found' <<<"$output"
}

debugfs_stat_value() {
  "$DEBUGFS" -R stats "$1" 2>/dev/null \
    | awk -F: -v k="$2" '$1 == k {gsub(/^[ \t]+/, "", $2); print $2; exit}'
}

debugfs_dump() {
  local image="$1" source="$2" output="$3"
  [ ! -e "$output" ] || die "refusing to overwrite dump: $output"
  "$DEBUGFS" -R "dump ${source} ${output}" "$image" >/dev/null 2>&1
  need_file "$output"
}

read_u32_le() { od -An -tu4 -j "$2" -N 4 "$1" | tr -d '[:space:]'; }

fsck_rw() {
  local image="$1" report="$2" status=0
  "$E2FSCK" -fy "$image" > "$report" 2>&1 || status=$?
  [ "$status" -le 1 ] || die "e2fsck -fy failed with exit ${status}"
}

fsck_ro() {
  local image="$1" report="$2" status=0
  "$E2FSCK" -fn "$image" > "$report" 2>&1 || status=$?
  [ "$status" -eq 0 ] || die "e2fsck -fn failed with exit ${status}"
}

normalize_ext4_times() {
  local command_file="${WORK_DIR}/normalize-ext4-times.debugfs"
  {
    echo "set_current_time ${E2FSPROGS_FAKE_TIME}"
    echo "set_super_value lastcheck ${FIXED_TIME_HEX}"
    echo "set_super_value wtime ${FIXED_TIME_HEX}"
  } > "$command_file"
  "$DEBUGFS" -w -f "$command_file" "$SYSTEM_B_IMG" >/dev/null
  [ "$(read_u32_le "$SYSTEM_B_IMG" 1072)" = "$E2FSPROGS_FAKE_TIME" ] \
    || die "ext4 wtime normalization failed"
  [ "$(read_u32_le "$SYSTEM_B_IMG" 1088)" = "$E2FSPROGS_FAKE_TIME" ] \
    || die "ext4 lastcheck normalization failed"
}

replace_sidebar_apk() {
  local command_file="${WORK_DIR}/replace-sidebar.debugfs"
  debugfs_path_exists "$SYSTEM_B_IMG" "$APK_PATH" || die "source Sidebar APK missing"
  if [ -n "$HELD_STOCK_TAG" ]; then
    debugfs_path_exists "$SYSTEM_B_IMG" "$HELD_STOCK_PATH" \
      && die "held-stock path already exists: ${HELD_STOCK_PATH}"
    debugfs_path_exists "$SYSTEM_B_IMG" "$TEMP_APK_PATH" \
      && die "temporary APK path already exists: ${TEMP_APK_PATH}"
    {
      echo "ln ${APK_PATH} ${HELD_STOCK_PATH}"
      echo "write ${APK} ${TEMP_APK_PATH}"
      echo "set_inode_field ${TEMP_APK_PATH} mode 0100644"
      echo "set_inode_field ${TEMP_APK_PATH} uid 0"
      echo "set_inode_field ${TEMP_APK_PATH} gid 0"
      echo "ea_set ${TEMP_APK_PATH} security.selinux ${SYSTEM_SELABEL}"
      echo "unlink ${APK_PATH}"
      echo "ln ${TEMP_APK_PATH} ${APK_PATH}"
      echo "unlink ${TEMP_APK_PATH}"
      for field in ctime atime mtime crtime; do
        echo "set_inode_field ${APK_PATH} ${field} ${FIXED_TIME_HEX}"
        echo "set_inode_field ${PACKAGE_DIR} ${field} ${FIXED_TIME_HEX}"
      done
    } > "$command_file"
    "$DEBUGFS" -w -f "$command_file" "$SYSTEM_B_IMG" >/dev/null
    debugfs_path_exists "$SYSTEM_B_IMG" "$APK_PATH" \
      || die "replacement APK is missing: ${APK_PATH}"
    debugfs_path_exists "$SYSTEM_B_IMG" "$HELD_STOCK_PATH" \
      || die "held-stock APK is missing: ${HELD_STOCK_PATH}"
    return
  fi
  assert_unique_blocks_for_delete "$SYSTEM_B_IMG" "$APK_PATH" "target-apk-replacement"
  "$DEBUGFS" -w -R "rm ${APK_PATH}" "$SYSTEM_B_IMG" >/dev/null
  fsck_rw "$SYSTEM_B_IMG" "${WORK_DIR}/candidate-system-after-unlink-e2fsck-fy.txt"
  debugfs_path_exists "$SYSTEM_B_IMG" "$APK_PATH" \
    && die "public APK path remains after guarded removal: ${APK_PATH}"
  reclaimed_free_blocks="$(debugfs_stat_value "$SYSTEM_B_IMG" 'Free blocks')"
  echo "reclaimed_free_blocks=${reclaimed_free_blocks}"
  [ "$reclaimed_free_blocks" -gt 1400 ] \
    || die "shared ext4 blocks prevent in-place replacement: free=${reclaimed_free_blocks}; use grown system_b"
  {
    echo "write ${APK} ${APK_PATH}"
    echo "set_inode_field ${APK_PATH} mode 0100644"
    echo "set_inode_field ${APK_PATH} uid 0"
    echo "set_inode_field ${APK_PATH} gid 0"
    echo "ea_set ${APK_PATH} security.selinux ${SYSTEM_SELABEL}"
    for field in ctime atime mtime crtime; do
      echo "set_inode_field ${APK_PATH} ${field} ${FIXED_TIME_HEX}"
      echo "set_inode_field ${PACKAGE_DIR} ${field} ${FIXED_TIME_HEX}"
    done
  } > "$command_file"
  "$DEBUGFS" -w -f "$command_file" "$SYSTEM_B_IMG" >/dev/null
}

assert_unique_blocks_for_delete() {
  local image="$1" public_path="$2" tag="$3" audit_report
  audit_report="${WORK_DIR}/${tag}-unique-block-audit.txt"
  python3 - "$DEBUGFS" "$image" "$public_path" "$tag" "$audit_report" <<'PY'
import re
import subprocess
import sys
from pathlib import Path

debugfs, image, public_path, tag, report = sys.argv[1:6]

def run_debugfs(command: str) -> str:
    return subprocess.check_output(
        [debugfs, "-R", command, image],
        text=True,
        stderr=subprocess.STDOUT,
    )

stat_output = run_debugfs(f"stat {public_path}")
inode_match = re.search(r"Inode:\s+(\d+)", stat_output)
if not inode_match:
    raise SystemExit(f"could not read inode for {public_path}")
expected_inode = inode_match.group(1)

blocks_output = run_debugfs(f"blocks {public_path}")
block_text = "\n".join(
    line for line in blocks_output.splitlines()
    if not line.startswith("debugfs ")
)
blocks = [int(value) for value in re.findall(r"\b\d+\b", block_text)]
if not blocks:
    raise SystemExit(f"no blocks found for {public_path}")

bad = []
for index in range(0, len(blocks), 256):
    batch = blocks[index:index + 256]
    icheck_output = run_debugfs("icheck " + " ".join(str(block) for block in batch))
    for line in icheck_output.splitlines():
        match = re.match(r"^(\d+)\s+(\d+)$", line.strip())
        if not match:
            continue
        block, inode = match.groups()
        if inode != expected_inode:
            bad.append((block, inode))

Path(report).write_text(
    f"tag={tag}\n"
    f"path={public_path}\n"
    f"inode={expected_inode}\n"
    f"block_count={len(blocks)}\n"
    f"bad_owner_count={len(bad)}\n"
    + "".join(f"bad_owner={block}:{inode}\n" for block, inode in bad[:20]),
    encoding="utf-8",
)
if bad:
    raise SystemExit(f"{public_path} has non-unique block owners; see {report}")
print(f"{tag}_unique_blocks=ok inode={expected_inode} blocks={len(blocks)}")
PY
}

replace_services_jar() {
  local command_file="${WORK_DIR}/replace-services-jar.debugfs"
  debugfs_path_exists "$SYSTEM_B_IMG" "$SERVICES_JAR_PATH" || die "source services.jar missing"
  assert_unique_blocks_for_delete "$SYSTEM_B_IMG" "$SERVICES_JAR_PATH" "services-jar"
  {
    echo "rm ${SERVICES_JAR_PATH}"
    echo "write ${SERVICES_JAR_CANDIDATE} ${SERVICES_JAR_PATH}"
    echo "set_inode_field ${SERVICES_JAR_PATH} mode 0100644"
    echo "set_inode_field ${SERVICES_JAR_PATH} uid 0"
    echo "set_inode_field ${SERVICES_JAR_PATH} gid 0"
    echo "ea_set ${SERVICES_JAR_PATH} security.selinux ${SYSTEM_SELABEL}"
    for field in ctime atime mtime crtime; do
      echo "set_inode_field ${SERVICES_JAR_PATH} ${field} ${FIXED_TIME_HEX}"
      echo "set_inode_field ${SERVICES_JAR_DIR} ${field} ${FIXED_TIME_HEX}"
    done
  } > "$command_file"
  "$DEBUGFS" -w -f "$command_file" "$SYSTEM_B_IMG" >/dev/null
}

verify_sidebar_file() {
  local dump="$1" stat_report="$2"
  debugfs_dump "$SYSTEM_B_IMG" "$APK_PATH" "$dump"
  require_hash "$dump" "$APK_SHA256"
  unzip -t "$dump" >/dev/null
  "$DEBUGFS" -R "stat ${APK_PATH}" "$SYSTEM_B_IMG" 2>/dev/null > "$stat_report"
  grep -q 'Type: regular.*Mode:  0644' "$stat_report" || die "Sidebar mode is not 0644"
  grep -q 'User:[[:space:]]*0[[:space:]]*Group:[[:space:]]*0' "$stat_report" \
    || die "Sidebar owner is not 0:0"
  grep -Fq 'security.selinux (25) = "u:object_r:system_file:s0' "$stat_report" \
    || die "Sidebar SELinux label changed"
}

verify_services_file() {
  local dump="$1" stat_report="$2"
  debugfs_dump "$SYSTEM_B_IMG" "$SERVICES_JAR_PATH" "$dump"
  require_hash "$dump" "$SERVICES_JAR_CANDIDATE_SHA256"
  unzip -t "$dump" >/dev/null
  "$DEBUGFS" -R "stat ${SERVICES_JAR_PATH}" "$SYSTEM_B_IMG" 2>/dev/null > "$stat_report"
  grep -q 'Type: regular.*Mode:  0644' "$stat_report" || die "services.jar mode is not 0644"
  grep -q 'User:[[:space:]]*0[[:space:]]*Group:[[:space:]]*0' "$stat_report" \
    || die "services.jar owner is not 0:0"
  grep -Fq 'security.selinux (25) = "u:object_r:system_file:s0' "$stat_report" \
    || die "services.jar SELinux label changed"
}

rebuild_system_footer() {
  PATH="$(dirname "$FEC"):${PATH}" python3 "$AVBTOOL" add_hashtree_footer \
    --image "$SYSTEM_B_IMG" \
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

dump_sparse_prefix() {
  python3 - "$1" "$2" <<'PY'
import struct
import sys
from pathlib import Path

source = Path(sys.argv[1])
output = Path(sys.argv[2])
limit = 8 * 1024 * 1024
with source.open("rb") as src, output.open("xb") as dst:
    header = src.read(28)
    magic, _major, _minor, file_header_size, chunk_header_size, block_size, _blocks, chunks, _checksum = struct.unpack("<IHHHHIIII", header)
    if magic != 0xED26FF3A:
        raise SystemExit("not an Android sparse image")
    if file_header_size > 28:
        src.read(file_header_size - 28)
    written = 0
    for _ in range(chunks):
        raw_header = src.read(12)
        chunk_type, _reserved, chunk_blocks, total_size = struct.unpack("<HHII", raw_header)
        data_size = total_size - chunk_header_size
        wanted = min(chunk_blocks * block_size, max(0, limit - written))
        if chunk_type == 0xCAC1:
            data = src.read(data_size)
            if wanted:
                dst.write(data[:wanted])
        elif chunk_type == 0xCAC2:
            fill = src.read(4)
            if data_size > 4:
                src.read(data_size - 4)
            if wanted:
                dst.write((fill * ((wanted + 3) // 4))[:wanted])
        elif chunk_type == 0xCAC3:
            if data_size:
                src.read(data_size)
            if wanted:
                dst.write(b"\0" * wanted)
        elif chunk_type == 0xCAC4:
            if data_size:
                src.read(data_size)
        else:
            raise SystemExit(f"unknown sparse chunk type: {chunk_type:#x}")
        written += chunk_blocks * block_size
        if written >= limit:
            break
PY
}

parse_partition_extent() {
  python3 - "$1" "$2" <<'PY'
import re
import sys

path, wanted = sys.argv[1:]
current = None
extents = []
with open(path, encoding="utf-8") as stream:
    for raw in stream:
        match = re.match(r"\s*Name:\s+(\S+)", raw)
        if match:
            current = match.group(1)
            continue
        if current == wanted:
            match = re.match(r"\s*(\d+)\s+\.\.\s+(\d+)\s+linear\s+super\s+(\d+)", raw)
            if match:
                logical_start, logical_end, physical_start = map(int, match.groups())
                extents.append((logical_start, logical_end, physical_start))
if len(extents) != 1:
    raise SystemExit(f"expected one linear extent for {wanted}, found {len(extents)}")
logical_start, logical_end, physical_start = extents[0]
if logical_start != 0 or logical_end < logical_start:
    raise SystemExit(f"invalid logical extent for {wanted}: {extents[0]}")
print(physical_start, logical_end - logical_start + 1)
PY
}

extent_hash() {
  "$EXTENT_TOOL" --sparse "$1" --extent "$2" \
    | awk -F= '$1 == "sha256" {print $2; exit}'
}

extract_source_partition() {
  local name="$1" start="$2" sectors="$3" expected_size="$4" output actual_hash
  output="${SOURCE_EXTRACT_DIR}/${name}.img"
  "$EXTENT_TOOL" --sparse "$SOURCE_SPARSE" --extent "${start}:${sectors}" --out "$output" \
    > "${WORK_DIR}/extract-${name}.txt"
  check_size "source_${name}" "$output" "$expected_size"
  actual_hash="$(sha256_one "$output")"
  printf '%s\t%s\n' "$name" "$actual_hash" >> "$SOURCE_PARTITION_HASHES"
  echo "source_${name}_sha256=${actual_hash}"
}

verify_candidate_partition() {
  local name="$1" expected_hash="$2" expected_sectors="$3" start sectors actual_hash
  read -r start sectors < <(parse_partition_extent "${OUT_SPARSE}.lpdump-slot1.txt" "$name")
  [ "$sectors" -eq "$expected_sectors" ] \
    || die "candidate ${name} sector mismatch: actual=${sectors} expected=${expected_sectors}"
  actual_hash="$(extent_hash "$OUT_SPARSE" "${start}:${sectors}")"
  [ "$actual_hash" = "$expected_hash" ] \
    || die "candidate ${name} hash mismatch: actual=${actual_hash} expected=${expected_hash}"
  printf '%s\t%s\t%s\t%s\n' "$name" "$start" "$sectors" "$actual_hash" \
    >> "$CANDIDATE_PARTITION_HASHES"
}

cleanup_temporary_inputs() {
  rm -f "$PREFIX_RAW"
  rm -rf "$SOURCE_EXTRACT_DIR"
}

case "${1:-}" in
  "") ;;
  -h|--help|help) usage; exit 0 ;;
  *) usage >&2; exit 2 ;;
esac

for tool in "$DEBUGFS" "$E2FSCK" "$RESIZE2FS" "$FEC" "$LPMAKE" "$LPDUMP" "$EXTENT_TOOL" "$APK_BUILDER"; do
  need_executable "$tool"
done
if [ -n "$SERVICES_JAR_CANDIDATE" ]; then
  [ -n "$SERVICES_JAR_BUILDER" ] || die "SERVICES_JAR_BUILDER is required with SERVICES_JAR_CANDIDATE"
  [ -n "$SERVICES_JAR_CANDIDATE_SHA256" ] || die "SERVICES_JAR_CANDIDATE_SHA256 is required"
  [ -n "$SOURCE_SERVICES_JAR_SHA256" ] || die "SOURCE_SERVICES_JAR_SHA256 is required"
  need_executable "$SERVICES_JAR_BUILDER"
elif [ -n "$SERVICES_JAR_BUILDER$SERVICES_JAR_CANDIDATE_SHA256$SOURCE_SERVICES_JAR_SHA256" ]; then
  die "incomplete optional services.jar replacement configuration"
fi
if [ -n "$RETIRE_EXISTING_HELD_PATH$RETIRE_EXISTING_HELD_SHA256" ]; then
  [ -n "$RETIRE_EXISTING_HELD_PATH" ] \
    || die "RETIRE_EXISTING_HELD_PATH is required with RETIRE_EXISTING_HELD_SHA256"
  [ -n "$RETIRE_EXISTING_HELD_SHA256" ] \
    || die "RETIRE_EXISTING_HELD_SHA256 is required with RETIRE_EXISTING_HELD_PATH"
  case "$RETIRE_EXISTING_HELD_PATH" in
    *.apk) die "existing held path remains package-scan-visible: ${RETIRE_EXISTING_HELD_PATH}" ;;
  esac
fi

retained_image_count="$(find "$OUT_DIR" -maxdepth 1 -type f -name '*.img' -print | wc -l | tr -d '[:space:]')"
if [ "$retained_image_count" -ge 3 ]; then
  find "$OUT_DIR" -maxdepth 1 -type f -name '*.img' -print | sort >&2
  die "local retained ROM image-body cap reached (${retained_image_count}/3, sparse and raw counted together); explicit user-selected archive or deletion is required before building ${VARIANT}"
fi

need_file "$AVBTOOL"
require_hash "$SOURCE_SYSTEM_B" "$SOURCE_SYSTEM_B_SHA256"
require_hash "$SOURCE_SPARSE" "$SOURCE_SPARSE_SHA256"
[ $((SYSTEM_B_GROWTH_BYTES % 4096)) -eq 0 ] || die "system_b growth must be 4096-byte aligned"
[ "$SYSTEM_B_PARTITION_SIZE" -le "$GROUP_B_MAX" ] || die "grown system_b exceeds B-slot group maximum"

for output in "$WORK_DIR" "$SYSTEM_B_IMG" "$OUT_SPARSE" "$SYSTEM_MANIFEST" "$SUPER_MANIFEST" "${OUT_SPARSE}.SHA256SUMS.txt"; do
  [ ! -e "$output" ] || die "refusing to overwrite existing output: $output"
done

available_bytes=$(( $(df -k "$ROOT_DIR" | awk 'END {print $4}') * 1024 ))
[ "$available_bytes" -ge $((20 * 1024 * 1024 * 1024)) ] \
  || die "less than 20 GiB free before ROM build"

mkdir -p "$WORK_DIR" "$OUT_DIR" "$INSPECT_DIR"
trap cleanup_temporary_inputs EXIT
{
  echo "# ${VARIANT} offline build"
  echo "variant=${VARIANT}"
  echo "source_variant=${SOURCE_VARIANT}"
  echo "boundary=offline only; no adb, no fastboot, no flash, no reboot, no /data mutation"
  echo "system_b_growth_bytes=${SYSTEM_B_GROWTH_BYTES}"
  echo

  echo "## prepare and verify ${TARGET_LABEL} carrier"
  ARTIFACT_TAG="$APK_ARTIFACT_TAG" "$APK_BUILDER"
  actual_apk_sha256="$(sha256_one "$APK")"
  if [ -n "$APK_SHA256" ] && [ "$actual_apk_sha256" != "$APK_SHA256" ]; then
    die "hash mismatch for ${APK}: actual=${actual_apk_sha256} expected=${APK_SHA256}"
  fi
  APK_SHA256="$actual_apk_sha256"
  echo "sidebar_apk_sha256=${APK_SHA256}"
  if [ -n "$SERVICES_JAR_CANDIDATE" ]; then
    echo
    echo "## prepare and verify services.jar candidate"
    "$SERVICES_JAR_BUILDER"
    require_hash "$SERVICES_JAR_CANDIDATE" "$SERVICES_JAR_CANDIDATE_SHA256"
    unzip -t "$SERVICES_JAR_CANDIDATE" >/dev/null
    echo "services_jar_candidate_sha256=${SERVICES_JAR_CANDIDATE_SHA256}"
  fi

  echo "## verify frozen source logical partition and extract retained partitions"
  source_extent_hash="$(extent_hash "$SOURCE_SPARSE" "$SOURCE_SYSTEM_B_EXTENT")"
  [ "$source_extent_hash" = "$SOURCE_SYSTEM_B_SHA256" ] \
    || die "source sparse system_b extent differs from accepted system image"
  mkdir -p "$SOURCE_EXTRACT_DIR"
  : > "$SOURCE_PARTITION_HASHES"
  extract_source_partition system_a 2048 5961552 "$SYSTEM_A_SIZE"
  extract_source_partition product_a 5963776 499640 "$PRODUCT_A_SIZE"
  extract_source_partition vendor_a 6463488 1839392 "$VENDOR_A_SIZE"
  extract_source_partition odm_a 8304640 1792 "$ODM_A_SIZE"
  extract_source_partition system_ext_b "$SOURCE_SYSTEM_EXT_B_START" 578352 "$SYSTEM_EXT_B_SIZE"
  extract_source_partition product_b "$SOURCE_PRODUCT_B_START" 334200 "$PRODUCT_B_SIZE"
  extract_source_partition vendor_b "$SOURCE_VENDOR_B_START" 1696608 "$VENDOR_B_SIZE"
  extract_source_partition odm_b "$SOURCE_ODM_B_START" 2064 "$ODM_B_SIZE"

  echo "## clone source system_b, remove footer, and resize ext4"
  cp -c "$SOURCE_SYSTEM_B" "$SYSTEM_B_IMG"
  python3 "$AVBTOOL" erase_footer --image "$SYSTEM_B_IMG"
  check_size source_system_b_pure_ext4 "$SYSTEM_B_IMG" "$SOURCE_SYSTEM_B_EXT4_SIZE"
  fsck_ro "$SYSTEM_B_IMG" "${WORK_DIR}/source-system-e2fsck-fn.txt"
  source_dump="${WORK_DIR}/target-source.apk"
  debugfs_dump "$SYSTEM_B_IMG" "$APK_PATH" "$source_dump"
  require_hash "$source_dump" "$SOURCE_APK_SHA256"
  if [ -n "$RETIRE_EXISTING_HELD_PATH" ]; then
    debugfs_path_exists "$SYSTEM_B_IMG" "$RETIRE_EXISTING_HELD_PATH" \
      || die "existing held APK is missing: ${RETIRE_EXISTING_HELD_PATH}"
    retired_held_dump="${WORK_DIR}/retired-existing-held.apk"
    debugfs_dump "$SYSTEM_B_IMG" "$RETIRE_EXISTING_HELD_PATH" "$retired_held_dump"
    require_hash "$retired_held_dump" "$RETIRE_EXISTING_HELD_SHA256"
    retired_held_links="$("$DEBUGFS" -R "stat ${RETIRE_EXISTING_HELD_PATH}" "$SYSTEM_B_IMG" 2>/dev/null | awk '$1 == "Links:" {print $2; exit}')"
    [ "$retired_held_links" = "1" ] \
      || die "existing held APK inode is shared; refusing retirement"
    assert_unique_blocks_for_delete "$SYSTEM_B_IMG" "$RETIRE_EXISTING_HELD_PATH" "retired-existing-held"
    "$DEBUGFS" -w -R "rm ${RETIRE_EXISTING_HELD_PATH}" "$SYSTEM_B_IMG" >/dev/null
    fsck_rw "$SYSTEM_B_IMG" "${WORK_DIR}/candidate-system-after-held-retirement-e2fsck-fy.txt"
    debugfs_path_exists "$SYSTEM_B_IMG" "$RETIRE_EXISTING_HELD_PATH" \
      && die "retired existing held APK remains: ${RETIRE_EXISTING_HELD_PATH}"
    echo "retired_existing_held_path=${RETIRE_EXISTING_HELD_PATH}"
    echo "retired_existing_held_sha256=${RETIRE_EXISTING_HELD_SHA256}"
    echo "retired_existing_held_unique_inode_and_blocks=ok"
  fi
  if [ -n "$SERVICES_JAR_CANDIDATE" ]; then
    source_services_dump="${WORK_DIR}/services-source.jar"
    debugfs_dump "$SYSTEM_B_IMG" "$SERVICES_JAR_PATH" "$source_services_dump"
    require_hash "$source_services_dump" "$SOURCE_SERVICES_JAR_SHA256"
    source_services_links="$("$DEBUGFS" -R "stat ${SERVICES_JAR_PATH}" "$SYSTEM_B_IMG" 2>/dev/null | awk '$1 == "Links:" {print $2; exit}')"
    [ "$source_services_links" = "1" ] || die "public services.jar inode is shared; refusing replacement"
    echo "source_services_jar_sha256=${SOURCE_SERVICES_JAR_SHA256}"
    echo "source_services_public_links=${source_services_links}"
  fi
  source_free_blocks="$(debugfs_stat_value "$SYSTEM_B_IMG" 'Free blocks')"
  source_links="$("$DEBUGFS" -R "stat ${APK_PATH}" "$SYSTEM_B_IMG" 2>/dev/null | awk '$1 == "Links:" {print $2; exit}')"
  [ "$source_links" = "1" ] || die "public Sidebar inode is shared; refusing replacement"
  echo "source_free_blocks=${source_free_blocks}"
  echo "source_public_links=${source_links}"
  fsck_rw "$SYSTEM_B_IMG" "${WORK_DIR}/candidate-system-before-grow-e2fsck-fy.txt"
  max_ext4_size="$(PATH="$(dirname "$FEC"):${PATH}" python3 "$AVBTOOL" add_hashtree_footer \
    --partition_size "$SYSTEM_B_PARTITION_SIZE" \
    --partition_name system \
    --hash_algorithm sha1 \
    --salt "$SYSTEM_B_SALT" \
    --block_size 4096 \
    --fec_num_roots 2 \
    --calc_max_image_size)"
  [ "$max_ext4_size" -eq "$SYSTEM_B_EXT4_SIZE" ] \
    || die "unexpected max ext4 size: actual=${max_ext4_size} expected=${SYSTEM_B_EXT4_SIZE}"
  truncate -s "$SYSTEM_B_EXT4_SIZE" "$SYSTEM_B_IMG"
  "$RESIZE2FS" -f "$SYSTEM_B_IMG" "$((SYSTEM_B_EXT4_SIZE / 4096))" \
    > "${WORK_DIR}/candidate-system-resize2fs.txt" 2>&1
  fsck_rw "$SYSTEM_B_IMG" "${WORK_DIR}/candidate-system-after-grow-e2fsck-fy.txt"
  grown_free_blocks="$(debugfs_stat_value "$SYSTEM_B_IMG" 'Free blocks')"
  [ "$grown_free_blocks" -gt "$MIN_FINAL_FREE_BLOCKS" ] \
    || die "ext4 resize did not preserve expected space: ${grown_free_blocks}"
  echo "grown_ext4_size=${SYSTEM_B_EXT4_SIZE}"
  echo "grown_free_blocks=${grown_free_blocks}"

  echo "## replace public ${TARGET_LABEL} APK and validate ext4"
  replace_sidebar_apk
  fsck_rw "$SYSTEM_B_IMG" "${WORK_DIR}/candidate-system-e2fsck-fy.txt"
  if [ -n "$SERVICES_JAR_CANDIDATE" ]; then
    echo "## replace FooDisplay services.jar bridge"
    replace_services_jar
    fsck_rw "$SYSTEM_B_IMG" "${WORK_DIR}/candidate-system-after-services-e2fsck-fy.txt"
  fi
  normalize_ext4_times
  fsck_ro "$SYSTEM_B_IMG" "${WORK_DIR}/candidate-system-e2fsck-fn.txt"
  candidate_dump="${WORK_DIR}/target-candidate.apk"
  verify_sidebar_file "$candidate_dump" "${WORK_DIR}/target-candidate.stat.txt"
  if [ -n "$HELD_STOCK_TAG" ]; then
    held_dump="${WORK_DIR}/target-stock-held.apk"
    debugfs_dump "$SYSTEM_B_IMG" "$HELD_STOCK_PATH" "$held_dump"
    require_hash "$held_dump" "$SOURCE_APK_SHA256"
    case "$HELD_STOCK_PATH" in
      *.apk) die "held-stock path remains package-scan-visible: ${HELD_STOCK_PATH}" ;;
    esac
    echo "held_stock_path=${HELD_STOCK_PATH}"
    echo "held_stock_sha256=${SOURCE_APK_SHA256}"
  fi
  if [ -n "$SERVICES_JAR_CANDIDATE" ]; then
    services_dump="${WORK_DIR}/services-candidate.jar"
    verify_services_file "$services_dump" "${WORK_DIR}/services-candidate.stat.txt"
  fi
  final_free_blocks="$(debugfs_stat_value "$SYSTEM_B_IMG" 'Free blocks')"
  [ "$final_free_blocks" -gt "$MIN_FINAL_FREE_BLOCKS" ] \
    || die "unsafe remaining free blocks: ${final_free_blocks}"
  echo "final_free_blocks=${final_free_blocks}"

  echo "## rebuild grown system_b AVB/FEC"
  rebuild_system_footer
  check_size candidate_system_b "$SYSTEM_B_IMG" "$SYSTEM_B_PARTITION_SIZE"
  python3 "$AVBTOOL" info_image --image "$SYSTEM_B_IMG" \
    > "${WORK_DIR}/candidate-system-b-avb-info.txt"
  grep -q "Original image size:      ${SYSTEM_B_EXT4_SIZE} bytes" \
    "${WORK_DIR}/candidate-system-b-avb-info.txt" || die "AVB original size mismatch"
  grep -q 'FEC num roots:         2' "${WORK_DIR}/candidate-system-b-avb-info.txt" \
    || die "candidate lost FEC roots"
  system_hash="$(sha256_one "$SYSTEM_B_IMG")"
  echo "system_b_sha256=${system_hash}"

  echo "## rebuild sparse super with grown system_b metadata"
  "$LPMAKE" \
    --metadata-size="$METADATA_SIZE" \
    --metadata-slots="$METADATA_SLOTS" \
    --super-name=super \
    --device="super:${SUPER_SIZE}" \
    --group="qti_dynamic_partitions_a:${GROUP_A_MAX}" \
    --group="qti_dynamic_partitions_b:${GROUP_B_MAX}" \
    --partition="system_a:readonly:${SYSTEM_A_SIZE}:qti_dynamic_partitions_a" \
    --partition="product_a:readonly:${PRODUCT_A_SIZE}:qti_dynamic_partitions_a" \
    --partition="vendor_a:readonly:${VENDOR_A_SIZE}:qti_dynamic_partitions_a" \
    --partition="odm_a:readonly:${ODM_A_SIZE}:qti_dynamic_partitions_a" \
    --partition="system_b:readonly:${SYSTEM_B_PARTITION_SIZE}:qti_dynamic_partitions_b" \
    --partition="system_ext_b:readonly:${SYSTEM_EXT_B_SIZE}:qti_dynamic_partitions_b" \
    --partition="product_b:readonly:${PRODUCT_B_SIZE}:qti_dynamic_partitions_b" \
    --partition="vendor_b:readonly:${VENDOR_B_SIZE}:qti_dynamic_partitions_b" \
    --partition="odm_b:readonly:${ODM_B_SIZE}:qti_dynamic_partitions_b" \
    --image="system_a=${SOURCE_EXTRACT_DIR}/system_a.img" \
    --image="product_a=${SOURCE_EXTRACT_DIR}/product_a.img" \
    --image="vendor_a=${SOURCE_EXTRACT_DIR}/vendor_a.img" \
    --image="odm_a=${SOURCE_EXTRACT_DIR}/odm_a.img" \
    --image="system_b=${SYSTEM_B_IMG}" \
    --image="system_ext_b=${SOURCE_EXTRACT_DIR}/system_ext_b.img" \
    --image="product_b=${SOURCE_EXTRACT_DIR}/product_b.img" \
    --image="vendor_b=${SOURCE_EXTRACT_DIR}/vendor_b.img" \
    --image="odm_b=${SOURCE_EXTRACT_DIR}/odm_b.img" \
    --block-size=4096 \
    --sparse \
    --output="$OUT_SPARSE"

  echo "## derive logical-partition metadata from an 8 MiB raw prefix"
  dump_sparse_prefix "$OUT_SPARSE" "$PREFIX_RAW"
  "$LPDUMP" -s 0 "$PREFIX_RAW" > "${OUT_SPARSE}.lpdump-slot0.txt"
  "$LPDUMP" -s 1 "$PREFIX_RAW" > "${OUT_SPARSE}.lpdump-slot1.txt"
  cat "${OUT_SPARSE}.lpdump-slot0.txt" "${OUT_SPARSE}.lpdump-slot1.txt" \
    > "${OUT_SPARSE}.lpdump.txt"
  grep -q 'Metadata max size: 65536 bytes' "${OUT_SPARSE}.lpdump-slot1.txt" \
    || die "candidate metadata max size changed"
  grep -q 'Metadata slot count: 3' "${OUT_SPARSE}.lpdump-slot1.txt" \
    || die "candidate metadata slot count changed"
  [ "$(grep -c 'Maximum size: 5364514816 bytes' "${OUT_SPARSE}.lpdump-slot1.txt")" -eq 2 ] \
    || die "candidate dynamic group maximum changed"

  echo "## hash candidate sparse extents without materializing 10 GiB raw super"
  : > "$CANDIDATE_PARTITION_HASHES"
  verify_candidate_partition system_b "$system_hash" "$((SYSTEM_B_PARTITION_SIZE / 512))"
  while IFS=$'\t' read -r name source_hash; do
    case "$name" in
      system_a) expected_sectors=$((SYSTEM_A_SIZE / 512)) ;;
      product_a) expected_sectors=$((PRODUCT_A_SIZE / 512)) ;;
      vendor_a) expected_sectors=$((VENDOR_A_SIZE / 512)) ;;
      odm_a) expected_sectors=$((ODM_A_SIZE / 512)) ;;
      system_ext_b) expected_sectors=$((SYSTEM_EXT_B_SIZE / 512)) ;;
      product_b) expected_sectors=$((PRODUCT_B_SIZE / 512)) ;;
      vendor_b) expected_sectors=$((VENDOR_B_SIZE / 512)) ;;
      odm_b) expected_sectors=$((ODM_B_SIZE / 512)) ;;
      *) die "unexpected retained partition: ${name}" ;;
    esac
    verify_candidate_partition "$name" "$source_hash" "$expected_sectors"
  done < "$SOURCE_PARTITION_HASHES"
  [ "$(wc -l < "$CANDIDATE_PARTITION_HASHES" | tr -d '[:space:]')" -eq 9 ] \
    || die "candidate partition verification count mismatch"
  sparse_hash="$(sha256_one "$OUT_SPARSE")"

  {
    echo "variant=${VARIANT}"
    echo "purpose=${PURPOSE}"
    echo "boundary=offline only; exact user confirmation required before live flash"
    echo "source_variant=${SOURCE_VARIANT}"
    echo "source_system_b=${SOURCE_SYSTEM_B}"
    echo "source_system_b_sha256=${SOURCE_SYSTEM_B_SHA256}"
    echo "system_b_image=${SYSTEM_B_IMG}"
    echo "system_b_sha256=${system_hash}"
    echo "system_b_partition_size=${SYSTEM_B_PARTITION_SIZE}"
    echo "system_b_ext4_size=${SYSTEM_B_EXT4_SIZE}"
    echo "system_b_growth_bytes=${SYSTEM_B_GROWTH_BYTES}"
    echo "source_free_blocks=${source_free_blocks}"
    echo "grown_free_blocks=${grown_free_blocks}"
    echo "final_free_blocks=${final_free_blocks}"
    echo "${APK_MANIFEST_PREFIX}_apk_path=${APK_PATH}"
    echo "${APK_MANIFEST_PREFIX}_apk_sha256=${APK_SHA256}"
    if [ -n "$HELD_STOCK_TAG" ]; then
      echo "held_stock_path=${HELD_STOCK_PATH}"
      echo "held_stock_sha256=${SOURCE_APK_SHA256}"
    fi
    if [ -n "$RETIRE_EXISTING_HELD_PATH" ]; then
      echo "retired_existing_held_path=${RETIRE_EXISTING_HELD_PATH}"
      echo "retired_existing_held_sha256=${RETIRE_EXISTING_HELD_SHA256}"
    fi
    if [ -n "$SERVICES_JAR_CANDIDATE" ]; then
      echo "services_jar_path=${SERVICES_JAR_PATH}"
      echo "source_services_jar_sha256=${SOURCE_SERVICES_JAR_SHA256}"
      echo "services_jar_candidate=${SERVICES_JAR_CANDIDATE}"
      echo "services_jar_candidate_sha256=${SERVICES_JAR_CANDIDATE_SHA256}"
      echo "services_jar_delete_boundary=unique_block_owner_audited"
    fi
    echo "fec_status=generated_roots_2"
    echo "build_report=${REPORT}"
    echo
    shasum -a 256 "$SYSTEM_B_IMG" "$APK" "$SOURCE_SYSTEM_B"
    if [ -n "$SERVICES_JAR_CANDIDATE" ]; then
      shasum -a 256 "$SERVICES_JAR_CANDIDATE"
    fi
  } > "$SYSTEM_MANIFEST"

  {
    echo "variant=${VARIANT}"
    echo "purpose=${PURPOSE}"
    echo "boundary=offline only; exact user confirmation required before live flash"
    echo "source_variant=${SOURCE_VARIANT}"
    echo "source_sparse=${SOURCE_SPARSE}"
    echo "source_sparse_sha256=${SOURCE_SPARSE_SHA256}"
    echo "system_b_image=${SYSTEM_B_IMG}"
    echo "system_b_sha256=${system_hash}"
    echo "super_sparse_image=${OUT_SPARSE}"
    echo "super_sparse_sha256=${sparse_hash}"
    echo "changed_partitions=system_b"
    echo "retained_partition_verification=sparse_extent_sha256_match"
    echo "raw_super_status=not_materialized_space_bounded"
    echo "${APK_MANIFEST_PREFIX}_apk_sha256=${APK_SHA256}"
    if [ -n "$HELD_STOCK_TAG" ]; then
      echo "held_stock_path=${HELD_STOCK_PATH}"
      echo "held_stock_sha256=${SOURCE_APK_SHA256}"
    fi
    if [ -n "$RETIRE_EXISTING_HELD_PATH" ]; then
      echo "retired_existing_held_path=${RETIRE_EXISTING_HELD_PATH}"
      echo "retired_existing_held_sha256=${RETIRE_EXISTING_HELD_SHA256}"
    fi
    if [ -n "$SERVICES_JAR_CANDIDATE" ]; then
      echo "services_jar_candidate_sha256=${SERVICES_JAR_CANDIDATE_SHA256}"
      echo "services_jar_changed_entries=classes2.dex"
    fi
    echo "lpdump_slot0=${OUT_SPARSE}.lpdump-slot0.txt"
    echo "lpdump_slot1=${OUT_SPARSE}.lpdump-slot1.txt"
    echo "lpdump_all=${OUT_SPARSE}.lpdump.txt"
    echo "system_manifest=${SYSTEM_MANIFEST}"
    echo "build_report=${REPORT}"
    while IFS=$'\t' read -r name start sectors digest; do
      echo "candidate_${name}_start_sector=${start}"
      echo "candidate_${name}_sectors=${sectors}"
      echo "candidate_${name}_sha256=${digest}"
    done < "$CANDIDATE_PARTITION_HASHES"
    echo
    shasum -a 256 "$OUT_SPARSE" "$SYSTEM_B_IMG" "$APK" "$SOURCE_SPARSE"
    if [ -n "$SERVICES_JAR_CANDIDATE" ]; then
      shasum -a 256 "$SERVICES_JAR_CANDIDATE"
    fi
  } > "$SUPER_MANIFEST"
  cp "$SUPER_MANIFEST" "${OUT_SPARSE}.SHA256SUMS.txt"

  echo "super_sparse_sha256=${sparse_hash}"
  echo "result=PASS_BUILD_${BUILD_RESULT_TAG}"
} 2>&1 | tee "$REPORT"

echo "Sparse super: ${OUT_SPARSE}"
echo "System image: ${SYSTEM_B_IMG}"
echo "Manifest: ${SUPER_MANIFEST}"
echo "Report: ${REPORT}"
echo "Flash gate: independent exact user confirmation remains required."
