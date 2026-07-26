#!/usr/bin/env bash
set -euo pipefail

# Build an offline-only Native Dock candidate from the accepted kg2 system_b.
# The current four-ABI APK cannot fit in kg2's remaining 156 ext4 blocks, so
# this candidate extends the already live-proven system_b growth pattern by
# 64 MiB, keeps FEC, and retains the old public APK through a hidden hardlink.

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TOOL_ROOT="${TOOL_ROOT:-${ROOT_DIR}}"

SIMG2IMG="${SIMG2IMG:-${TOOL_ROOT}/third_party/lpunpack_and_lpmake_cmake/bin/simg2img}"
LPMAKE="${LPMAKE:-${TOOL_ROOT}/third_party/lpunpack_and_lpmake_cmake/bin/lpmake}"
LPDUMP="${LPDUMP:-${TOOL_ROOT}/third_party/lpunpack_and_lpmake_cmake/bin/lpdump}"
LPUNPACK="${LPUNPACK:-${TOOL_ROOT}/third_party/lpunpack_and_lpmake_cmake/bin/lpunpack}"
E2FSCK="${E2FSCK:-/opt/homebrew/opt/e2fsprogs/sbin/e2fsck}"
RESIZE2FS="${RESIZE2FS:-/opt/homebrew/opt/e2fsprogs/sbin/resize2fs}"
DEBUGFS="${DEBUGFS:-/opt/homebrew/opt/e2fsprogs/sbin/debugfs}"
AVBTOOL="${AVBTOOL:-${TOOL_ROOT}/hard-rom/tools/avbtool.py}"
FEC="${FEC:-${TOOL_ROOT}/third_party/aosp-system-extras-fec/bin/fec}"
SPARSE_TOOL="${SPARSE_TOOL:-${ROOT_DIR}/tools/r2-sparse-partition-patch.py}"
AAPT2="${AAPT2:-${ROOT_DIR}/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/aapt2}"
APKSIGNER="${APKSIGNER:-${TOOL_ROOT}/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/apksigner}"
JAVA="${JAVA:-/opt/homebrew/opt/openjdk@21/bin/java}"

VARIANT="${VARIANT:-v0.kg2-native-dock-phase1}"
RESULT_NAME="${RESULT_NAME:-PASS_BUILD_V0KG2_NATIVE_DOCK_PHASE1}"
SOURCE_VARIANT="v0.kg2-torch-observer-null-guard"
SOURCE_SYSTEM_B="${SOURCE_SYSTEM_B:-${ROOT_DIR}/hard-rom/build/system-otatrust-v0.kg2-torch-observer-null-guard.img}"
SOURCE_SYSTEM_B_SHA256="0efd2006a2569e1ddc4350aa18de162dfdb37d56ba3353557a5edb8b6771fffa"
SOURCE_SPARSE="${SOURCE_SPARSE:-${ROOT_DIR}/hard-rom/build/super-otatrust-v0.kg2-torch-observer-null-guard.sparse.img}"
SOURCE_SPARSE_SHA256="160ce0055b33517db545e0c653d456b313f92c4449d0d22d9df56ccb50806362"
SOURCE_SYSTEM_B_EXTENT="system_b=8306688:6217336"
SOURCE_SMARTISAX_APK_SHA256="328ba67a238131bb22fa01521206df589fd86459e976735214b3b3e6ddd488a2"
EXPECTED_SMARTISAX_APK_SHA256="${EXPECTED_SMARTISAX_APK_SHA256:-2530b995fc2d0d17ea55a92e0d9bb71b4d9ea3ef1c06208aec19acb402c2f137}"
EXPECTED_SMARTISAX_SIGNER_SHA256="78d0cf96562b267e3498594278a9db14bdaa6d8e0b381a996f3b5729008af060"
SMARTISAX_VERSION_CODE="${SMARTISAX_VERSION_CODE:-70}"
SMARTISAX_VERSION_NAME="${SMARTISAX_VERSION_NAME:-0.7.19}"

OUT_DIR="${ROOT_DIR}/hard-rom/build"
WORK_DIR="${ROOT_DIR}/hard-rom/work/${VARIANT}"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
APK="${OUT_DIR}/apk/SmartisaxShell.apk"
SYSTEM_B_IMG="${OUT_DIR}/system-otatrust-${VARIANT}.img"
OUT_SPARSE="${OUT_DIR}/super-otatrust-${VARIANT}.sparse.img"
SYSTEM_MANIFEST="${OUT_DIR}/system-otatrust-${VARIANT}.SHA256SUMS.txt"
SUPER_MANIFEST="${OUT_DIR}/super-otatrust-${VARIANT}.SHA256SUMS.txt"
REPORT="${INSPECT_DIR}/build-${VARIANT}-$(date '+%Y%m%d-%H%M%S').txt"
SOURCE_RAW="${WORK_DIR}/source-${SOURCE_VARIANT}-super.raw.img"
SOURCE_EXTRACT_DIR="${WORK_DIR}/source-kg2-slot1"
RAW_SUPER="${WORK_DIR}/candidate-${VARIANT}-super.raw.img"
SOURCE_PARTITION_HASHES="${WORK_DIR}/source_partition_hashes.tsv"
RAW_RETAINED_PARTITION_HASHES="${WORK_DIR}/raw_retained_partition_hashes.tsv"

SUPER_SIZE=10737418240
METADATA_SIZE=65536
METADATA_SLOTS=3
GROUP_A_MAX=5364514816
GROUP_B_MAX=5364514816
SYSTEM_A_SIZE=3052314624
PRODUCT_A_SIZE=255815680
VENDOR_A_SIZE=941768704
ODM_A_SIZE=917504
SYSTEM_B_SOURCE_PARTITION_SIZE=3183276032
SYSTEM_B_GROWTH_BYTES="${SYSTEM_B_GROWTH_BYTES:-67108864}"
SYSTEM_B_PARTITION_SIZE=$((SYSTEM_B_SOURCE_PARTITION_SIZE + SYSTEM_B_GROWTH_BYTES))
SYSTEM_B_SOURCE_EXT4_SIZE=3132964864
SYSTEM_B_SALT="fd64da91753a58a5c95717d8e67e8147f314f9635769d2b6983c01adb98797a6"
SYSTEM_EXT_B_SIZE=296116224
PRODUCT_B_SIZE=171110400
VENDOR_B_SIZE=868663296
ODM_B_SIZE=1056768
SYSTEM_SELABEL="u:object_r:system_file:s0"
PACKAGE_DIR="/system/priv-app/SmartisaxShell"
SMARTISAX_APK_PATH="${PACKAGE_DIR}/SmartisaxShell.apk"
HELD_STOCK_PATH="${PACKAGE_DIR}/.SmartisaxShell.apk.smartisax-v0kg2-native-dock-phase1-stock-held"
TEMP_APK_PATH="${PACKAGE_DIR}/.SmartisaxShell.apk.smartisax-v0kg2-native-dock-phase1-tmp"
PACKAGE_DIR_MTIME_HEX="0x6a64dd80"
E2FSPROGS_FAKE_TIME=1784995200
MIN_FREE_BYTES="${MIN_FREE_BYTES:-$((50 * 1024 * 1024 * 1024))}"
# The peak after lpmake is the fallback system-image copy, sparse super, and
# temporary raw super. Source extracts are deleted before that raw conversion.
# Keep a documented 22 GiB reserve above the 50 GiB project floor.
REQUIRED_FREE_BYTES=$((MIN_FREE_BYTES + 22 * 1024 * 1024 * 1024))

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-hardrom-build-v0.kg2-native-dock-phase1.sh

Builds an offline-only Native Dock ROM candidate. It never calls adb or
fastboot, never flashes/reboots, and never mutates /data. The kg2 inputs may
be supplied from a retained artifact checkout with SOURCE_SYSTEM_B,
SOURCE_SPARSE, and TOOL_ROOT overrides.
USAGE
}

describe() {
  cat <<EOF
variant=${VARIANT}
result=${RESULT_NAME}
smartisax_apk_sha256=${EXPECTED_SMARTISAX_APK_SHA256}
smartisax_version=${SMARTISAX_VERSION_CODE}/${SMARTISAX_VERSION_NAME}
min_free_bytes=${MIN_FREE_BYTES}
required_free_bytes=${REQUIRED_FREE_BYTES}
EOF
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
  [ "$actual" -eq "$expected" ] || die "${label} size mismatch: ${actual} != ${expected}"
}

debugfs_path_exists() {
  local output
  output="$("$DEBUGFS" -R "stat $2" "$1" 2>&1 || true)"
  ! grep -q 'File not found' <<<"$output"
}

debugfs_dump() {
  local image="$1" source="$2" output="$3"
  [ ! -e "$output" ] || die "refusing to overwrite dump: $output"
  "$DEBUGFS" -R "dump ${source} ${output}" "$image" >/dev/null 2>&1
  need_file "$output"
}

debugfs_stat_value() {
  "$DEBUGFS" -R stats "$1" 2>/dev/null | awk -F: -v k="$2" '$1 == k {gsub(/^[ \t]+/, "", $2); print $2; exit}'
}

debugfs_inode() { "$DEBUGFS" -R "stat $2" "$1" 2>/dev/null | awk '$1 == "Inode:" {print $2; exit}'; }
debugfs_etb0() { "$DEBUGFS" -R "stat $2" "$1" 2>/dev/null | sed -n 's/.*(ETB0):\([0-9][0-9]*\).*/\1/p' | head -1; }
debugfs_time_hex() { "$DEBUGFS" -R "stat $2" "$1" 2>/dev/null | awk -v field="$3:" '$1 == field {sub(/:.*/, "", $2); print $2; exit}'; }

verify_smartisax_identity() {
  local apk="$1" label="$2" certificate_report
  require_hash "$apk" "$EXPECTED_SMARTISAX_APK_SHA256"
  certificate_report="${WORK_DIR}/${label}-apksigner.txt"
  PATH="$(dirname "$JAVA"):${PATH}" "$APKSIGNER" verify --verbose --print-certs --min-sdk-version 30 "$apk" > "$certificate_report"
  grep -Fq 'Verified using v3 scheme (APK Signature Scheme v3): true' "$certificate_report" \
    || die "Smartisax APK is not verified with v3: ${label}"
  grep -Fq 'Number of signers: 1' "$certificate_report" \
    || die "Smartisax APK does not have exactly one signer: ${label}"
  grep -Fq "Signer #1 certificate SHA-256 digest: ${EXPECTED_SMARTISAX_SIGNER_SHA256}" "$certificate_report" \
    || die "Smartisax signer certificate mismatch: ${label}"
}

verify_inode_times() {
  local image="$1" path="$2" label="$3" field actual
  for field in ctime atime mtime crtime; do
    actual="$(debugfs_time_hex "$image" "$path" "$field")"
    [ "$actual" = "$PACKAGE_DIR_MTIME_HEX" ] \
      || die "${label} inode time mismatch: ${field}=${actual}"
  done
}

verify_smartisax_inode_times() {
  verify_inode_times "$1" "$SMARTISAX_APK_PATH" "Smartisax public APK"
}

fsck_rw() {
  local status=0
  "$E2FSCK" -fy "$1" > "$2" 2>&1 || status=$?
  [ "$status" -le 1 ] || die "e2fsck -fy failed for $1 with exit ${status}"
}

fsck_ro() {
  local status=0
  "$E2FSCK" -fn "$1" > "$2" 2>&1 || status=$?
  [ "$status" -eq 0 ] || die "e2fsck -fn failed for $1 with exit ${status}"
}

read_u32_le() { od -An -tu4 -j "$2" -N 4 "$1" | tr -d '[:space:]'; }

normalize_ext4_super_times() {
  local image="$1" command_file="${WORK_DIR}/normalize-ext4-times.debugfs"
  {
    echo "set_current_time ${E2FSPROGS_FAKE_TIME}"
    echo "set_super_value lastcheck $(printf '0x%x' "${E2FSPROGS_FAKE_TIME}")"
    echo "set_super_value wtime $(printf '0x%x' "${E2FSPROGS_FAKE_TIME}")"
  } > "$command_file"
  "$DEBUGFS" -w -f "$command_file" "$image" >/dev/null
  [ "$(read_u32_le "$image" 1072)" = "$E2FSPROGS_FAKE_TIME" ] || die "ext4 wtime normalization failed"
  [ "$(read_u32_le "$image" 1088)" = "$E2FSPROGS_FAKE_TIME" ] || die "ext4 lastcheck normalization failed"
}

replace_smartisax_apk() {
  local image="$1" source_hash held_hash public_hash
  debugfs_path_exists "$image" "$PACKAGE_DIR" || die "missing package directory"
  debugfs_path_exists "$image" "$SMARTISAX_APK_PATH" || die "missing source Smartisax APK"
  if debugfs_path_exists "$image" "$HELD_STOCK_PATH" || debugfs_path_exists "$image" "$TEMP_APK_PATH"; then
    die "ambiguous existing Smartisax hidden path"
  fi
  source_hash="$(sha256_one "$APK")"
  {
    echo "ln ${SMARTISAX_APK_PATH} ${HELD_STOCK_PATH}"
    echo "write ${APK} ${TEMP_APK_PATH}"
    echo "set_inode_field ${TEMP_APK_PATH} mode 0100644"
    echo "set_inode_field ${TEMP_APK_PATH} uid 0"
    echo "set_inode_field ${TEMP_APK_PATH} gid 0"
    echo "ea_set ${TEMP_APK_PATH} security.selinux ${SYSTEM_SELABEL}"
    echo "unlink ${SMARTISAX_APK_PATH}"
    echo "ln ${TEMP_APK_PATH} ${SMARTISAX_APK_PATH}"
    echo "unlink ${TEMP_APK_PATH}"
    echo "set_inode_field ${SMARTISAX_APK_PATH} ctime ${PACKAGE_DIR_MTIME_HEX}"
    echo "set_inode_field ${SMARTISAX_APK_PATH} atime ${PACKAGE_DIR_MTIME_HEX}"
    echo "set_inode_field ${SMARTISAX_APK_PATH} mtime ${PACKAGE_DIR_MTIME_HEX}"
    echo "set_inode_field ${SMARTISAX_APK_PATH} crtime ${PACKAGE_DIR_MTIME_HEX}"
    echo "set_inode_field ${HELD_STOCK_PATH} ctime ${PACKAGE_DIR_MTIME_HEX}"
    echo "set_inode_field ${HELD_STOCK_PATH} atime ${PACKAGE_DIR_MTIME_HEX}"
    echo "set_inode_field ${HELD_STOCK_PATH} mtime ${PACKAGE_DIR_MTIME_HEX}"
    echo "set_inode_field ${HELD_STOCK_PATH} crtime ${PACKAGE_DIR_MTIME_HEX}"
    echo "set_inode_field ${PACKAGE_DIR} ctime ${PACKAGE_DIR_MTIME_HEX}"
    echo "set_inode_field ${PACKAGE_DIR} atime ${PACKAGE_DIR_MTIME_HEX}"
    echo "set_inode_field ${PACKAGE_DIR} mtime ${PACKAGE_DIR_MTIME_HEX}"
    echo "set_inode_field ${PACKAGE_DIR} crtime ${PACKAGE_DIR_MTIME_HEX}"
  } > "${WORK_DIR}/replace-smartisax.debugfs"
  "$DEBUGFS" -w -f "${WORK_DIR}/replace-smartisax.debugfs" "$image" >/dev/null

  debugfs_path_exists "$image" "$SMARTISAX_APK_PATH" || die "new Smartisax APK path missing"
  debugfs_path_exists "$image" "$HELD_STOCK_PATH" || die "held stock Smartisax APK path missing"
  debugfs_path_exists "$image" "$TEMP_APK_PATH" && die "temporary Smartisax APK path remains"
  verify_smartisax_inode_times "$image"
  verify_inode_times "$image" "$HELD_STOCK_PATH" "Smartisax held stock APK"
  verify_inode_times "$image" "$PACKAGE_DIR" "Smartisax package directory"
  debugfs_dump "$image" "$SMARTISAX_APK_PATH" "${WORK_DIR}/SmartisaxShell-public.apk"
  debugfs_dump "$image" "$HELD_STOCK_PATH" "${WORK_DIR}/SmartisaxShell-stock-held.apk"
  public_hash="$(sha256_one "${WORK_DIR}/SmartisaxShell-public.apk")"
  held_hash="$(sha256_one "${WORK_DIR}/SmartisaxShell-stock-held.apk")"
  [ "$source_hash" = "$EXPECTED_SMARTISAX_APK_SHA256" ] || die "reviewed Smartisax APK hash mismatch"
  [ "$public_hash" = "$EXPECTED_SMARTISAX_APK_SHA256" ] || die "new Smartisax APK dump hash mismatch"
  [ "$held_hash" = "$SOURCE_SMARTISAX_APK_SHA256" ] || die "held stock Smartisax APK hash mismatch"
  verify_smartisax_identity "${WORK_DIR}/SmartisaxShell-public.apk" "candidate-public"
  unzip -t "${WORK_DIR}/SmartisaxShell-public.apk" >/dev/null
  python3 "${ROOT_DIR}/tools/r2-verify-smartisax-apk.py" "${WORK_DIR}/SmartisaxShell-public.apk" --aapt2 "$AAPT2" \
    --version-code "$SMARTISAX_VERSION_CODE" --version-name "$SMARTISAX_VERSION_NAME" >/dev/null
  for abi in arm64-v8a armeabi-v7a x86 x86_64; do
    unzip -Z -1 "${WORK_DIR}/SmartisaxShell-public.apk" | grep -Fx "lib/${abi}/libjingle_peerconnection_so.so" >/dev/null \
      || die "candidate APK is missing ${abi} WebRTC ABI"
  done
  printf 'smartisax_apk_sha256=%s\nsmartisax_stock_held_sha256=%s\n' "$public_hash" "$held_hash"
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
    --prop com.android.build.system.security_patch:2022-06-10
}

sparse_prefix() {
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
        if len(raw_header) != 12:
            raise SystemExit("truncated sparse chunk header")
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

parse_system_extent() {
  python3 - "$1" <<'PY'
import re
import sys
text = open(sys.argv[1], encoding="utf-8").read().splitlines()
current = None
for line in text:
    name = re.match(r"\s+Name:\s+(\S+)$", line)
    if name:
        current = name.group(1)
        continue
    extent = re.match(r"\s+0 \.\. (\d+) linear super (\d+)$", line)
    if extent and current == "system_b":
        print(extent.group(2), int(extent.group(1)) + 1)
        raise SystemExit(0)
raise SystemExit("system_b extent missing from lpdump")
PY
}

verify_raw_retained_partition_hashes() {
  local raw_super="$1" lpdump_slot1="$2" source_hashes="$3"
  python3 - "$raw_super" "$lpdump_slot1" "$source_hashes" <<'PY'
import hashlib
import re
import sys
from pathlib import Path

raw_super, lpdump_path, source_hashes_path = map(Path, sys.argv[1:])
expected = {}
for line in source_hashes_path.read_text(encoding="utf-8").splitlines():
    name, digest = line.split("\t", 1)
    if not re.fullmatch(r"[a-z0-9_]+", name) or not re.fullmatch(r"[0-9a-f]{64}", digest):
        raise SystemExit(f"invalid retained-partition source record: {line!r}")
    if name in expected:
        raise SystemExit(f"duplicate retained-partition source record: {name}")
    expected[name] = digest

extents = {name: [] for name in expected}
current = None
for line in lpdump_path.read_text(encoding="utf-8").splitlines():
    name_match = re.match(r"\s+Name:\s+(\S+)$", line)
    if name_match:
        current = name_match.group(1)
        continue
    extent_match = re.match(r"\s+(\d+) \.\. (\d+) linear super (\d+)$", line)
    if extent_match and current in extents:
        logical_start, logical_end, physical_start = map(int, extent_match.groups())
        extents[current].append((logical_start, logical_end, physical_start))

for name, digest in expected.items():
    partition_extents = sorted(extents[name])
    if not partition_extents:
        raise SystemExit(f"retained partition missing from lpdump: {name}")
    next_logical_sector = 0
    hasher = hashlib.sha256()
    with raw_super.open("rb") as image:
        for logical_start, logical_end, physical_start in partition_extents:
            if logical_start != next_logical_sector or logical_end < logical_start:
                raise SystemExit(f"invalid retained partition extent layout: {name}")
            remaining = (logical_end - logical_start + 1) * 512
            image.seek(physical_start * 512)
            while remaining:
                chunk = image.read(min(1024 * 1024, remaining))
                if not chunk:
                    raise SystemExit(f"truncated raw super while hashing: {name}")
                hasher.update(chunk)
                remaining -= len(chunk)
            next_logical_sector = logical_end + 1
    actual = hasher.hexdigest()
    if actual != digest:
        raise SystemExit(f"retained partition hash mismatch: {name}: actual={actual} expected={digest}")
    print(f"{name}\t{actual}")
PY
}

cleanup() {
  rm -f "$SOURCE_RAW" "$RAW_SUPER"
  rm -rf "$SOURCE_EXTRACT_DIR"
}

case "${1:-}" in
  "") ;;
  --describe) describe; exit 0 ;;
  -h|--help|help) usage; exit 0 ;;
  *) usage >&2; exit 2 ;;
esac

for path in "$SIMG2IMG" "$LPMAKE" "$LPDUMP" "$LPUNPACK" "$E2FSCK" "$RESIZE2FS" "$DEBUGFS" "$FEC" "$AAPT2" "$APKSIGNER" "$JAVA"; do
  need_executable "$path"
done
for path in "$AVBTOOL" "$SPARSE_TOOL"; do need_file "$path"; done
require_hash "$SOURCE_SYSTEM_B" "$SOURCE_SYSTEM_B_SHA256"
require_hash "$SOURCE_SPARSE" "$SOURCE_SPARSE_SHA256"
[ $((SYSTEM_B_GROWTH_BYTES % 4096)) -eq 0 ] || die "SYSTEM_B_GROWTH_BYTES must be 4096-byte aligned"
[ "$SYSTEM_B_PARTITION_SIZE" -le "$GROUP_B_MAX" ] || die "grown system_b exceeds B-slot dynamic group"
[ ! -e "$WORK_DIR" ] || die "work directory already exists: $WORK_DIR"
for path in "$SYSTEM_B_IMG" "$OUT_SPARSE" "$SYSTEM_MANIFEST" "$SUPER_MANIFEST" "${OUT_SPARSE}.SHA256SUMS.txt"; do
  [ ! -e "$path" ] || die "refusing to overwrite candidate output: $path"
done
available_bytes=$(( $(df -k "$ROOT_DIR" | awk 'END {print $4}') * 1024 ))
[ "$available_bytes" -ge "$REQUIRED_FREE_BYTES" ] \
  || die "insufficient free space for the bounded build: ${available_bytes} < ${REQUIRED_FREE_BYTES}"

mkdir -p "$WORK_DIR" "$OUT_DIR" "$INSPECT_DIR"
trap cleanup EXIT

{
  echo "# ${VARIANT} offline build"
  echo "variant=${VARIANT}"
  echo "source_variant=${SOURCE_VARIANT}"
  echo "boundary=offline only; no adb, no fastboot, no flash, no reboot, no /data mutation"
  echo "system_b_growth_bytes=${SYSTEM_B_GROWTH_BYTES}"
  echo

  echo "## build current reviewed SmartisaxShell APK"
  "${ROOT_DIR}/tools/r2-build-smartisax-shell-gradle.sh"
  need_file "$APK"
  verify_smartisax_identity "$APK" "reviewed-release"
  echo "apk_source_sha256=${EXPECTED_SMARTISAX_APK_SHA256}"
  echo "apk_signer_sha256=${EXPECTED_SMARTISAX_SIGNER_SHA256}"

  echo "## verify frozen kg2 inputs"
  "$SPARSE_TOOL" --source-sparse "$SOURCE_SPARSE" --extent "$SOURCE_SYSTEM_B_EXTENT" --verify-image "system_b=${SOURCE_SYSTEM_B}"
  python3 "$AVBTOOL" info_image --image "$SOURCE_SYSTEM_B" > "${WORK_DIR}/source-system-b-avb-info.txt"
  grep -q 'FEC num roots:         2' "${WORK_DIR}/source-system-b-avb-info.txt" || die "kg2 source lost FEC"
  check_size source_system_b "$SOURCE_SYSTEM_B" "$SYSTEM_B_SOURCE_PARTITION_SIZE"

  echo "## extract frozen kg2 partition inputs"
  "$SIMG2IMG" "$SOURCE_SPARSE" "$SOURCE_RAW"
  check_size source_raw_super "$SOURCE_RAW" "$SUPER_SIZE"
  mkdir -p "$SOURCE_EXTRACT_DIR"
  "$LPUNPACK" --slot=1 "$SOURCE_RAW" "$SOURCE_EXTRACT_DIR" >/dev/null
  : > "$SOURCE_PARTITION_HASHES"
  for pair in \
    "system_a:${SYSTEM_A_SIZE}" "product_a:${PRODUCT_A_SIZE}" "vendor_a:${VENDOR_A_SIZE}" "odm_a:${ODM_A_SIZE}" \
    "system_b:${SYSTEM_B_SOURCE_PARTITION_SIZE}" "system_ext_b:${SYSTEM_EXT_B_SIZE}" "product_b:${PRODUCT_B_SIZE}" \
    "vendor_b:${VENDOR_B_SIZE}" "odm_b:${ODM_B_SIZE}"; do
    name="${pair%%:*}"; expected="${pair##*:}"
    check_size "source_${name}" "${SOURCE_EXTRACT_DIR}/${name}.img" "$expected"
    source_hash="$(sha256_one "${SOURCE_EXTRACT_DIR}/${name}.img")"
    echo "source_${name}_sha256=${source_hash}"
    if [ "$name" != "system_b" ]; then
      printf '%s\t%s\n' "$name" "$source_hash" >> "$SOURCE_PARTITION_HASHES"
    fi
  done
  rm -f "$SOURCE_RAW"

  echo "## grow ext4 and replace SmartisaxShell through a held stock inode"
  if cp -c "${SOURCE_EXTRACT_DIR}/system_b.img" "$SYSTEM_B_IMG" 2>/dev/null; then :; else cp "${SOURCE_EXTRACT_DIR}/system_b.img" "$SYSTEM_B_IMG"; fi
  python3 "$AVBTOOL" erase_footer --image "$SYSTEM_B_IMG"
  check_size system_b_pure_ext4 "$SYSTEM_B_IMG" "$SYSTEM_B_SOURCE_EXT4_SIZE"
  fsck_rw "$SYSTEM_B_IMG" "${WORK_DIR}/system-b-before-grow-e2fsck-fy.txt"
  max_ext4_size="$(PATH="$(dirname "$FEC"):${PATH}" python3 "$AVBTOOL" add_hashtree_footer --partition_size "$SYSTEM_B_PARTITION_SIZE" --partition_name system --hash_algorithm sha1 --salt "$SYSTEM_B_SALT" --block_size 4096 --fec_num_roots 2 --calc_max_image_size)"
  [ "$max_ext4_size" -eq 3199012864 ] || die "unexpected FEC max ext4 size: $max_ext4_size"
  truncate -s "$max_ext4_size" "$SYSTEM_B_IMG"
  "$RESIZE2FS" -f "$SYSTEM_B_IMG" "$((max_ext4_size / 4096))" >/dev/null
  fsck_rw "$SYSTEM_B_IMG" "${WORK_DIR}/system-b-after-grow-e2fsck-fy.txt"
  source_free_blocks="$(debugfs_stat_value "$SYSTEM_B_IMG" 'Free blocks')"
  echo "grown_ext4_size=${max_ext4_size}"
  echo "grown_free_blocks_before_apk=${source_free_blocks}"
  replace_smartisax_apk "$SYSTEM_B_IMG"
  fsck_rw "$SYSTEM_B_IMG" "${WORK_DIR}/system-b-after-apk-e2fsck-fy.txt"
  normalize_ext4_super_times "$SYSTEM_B_IMG"
  fsck_ro "$SYSTEM_B_IMG" "${WORK_DIR}/system-b-after-apk-e2fsck-fn.txt"
  verify_smartisax_inode_times "$SYSTEM_B_IMG"
  verify_inode_times "$SYSTEM_B_IMG" "$HELD_STOCK_PATH" "Smartisax held stock APK"
  verify_inode_times "$SYSTEM_B_IMG" "$PACKAGE_DIR" "Smartisax package directory"
  final_free_blocks="$(debugfs_stat_value "$SYSTEM_B_IMG" 'Free blocks')"
  [ "$final_free_blocks" -gt 4096 ] || die "unsafe low remaining free-block budget: ${final_free_blocks}"
  check_size system_b_ext4_before_footer "$SYSTEM_B_IMG" "$max_ext4_size"
  rebuild_system_footer
  check_size system_b_fec "$SYSTEM_B_IMG" "$SYSTEM_B_PARTITION_SIZE"
  python3 "$AVBTOOL" info_image --image "$SYSTEM_B_IMG" > "${WORK_DIR}/candidate-system-b-avb-info.txt"
  grep -q "Original image size:      ${max_ext4_size} bytes" "${WORK_DIR}/candidate-system-b-avb-info.txt" || die "candidate AVB original-size mismatch"
  grep -q 'FEC num roots:         2' "${WORK_DIR}/candidate-system-b-avb-info.txt" || die "candidate lost FEC roots"
  echo "final_free_blocks=${final_free_blocks}"

  echo "## rebuild sparse super with the grown system_b metadata"
  "$LPMAKE" \
    --metadata-size="$METADATA_SIZE" --metadata-slots="$METADATA_SLOTS" --super-name=super --device="super:${SUPER_SIZE}" \
    --group="qti_dynamic_partitions_a:${GROUP_A_MAX}" --group="qti_dynamic_partitions_b:${GROUP_B_MAX}" \
    --partition="system_a:readonly:${SYSTEM_A_SIZE}:qti_dynamic_partitions_a" \
    --partition="product_a:readonly:${PRODUCT_A_SIZE}:qti_dynamic_partitions_a" \
    --partition="vendor_a:readonly:${VENDOR_A_SIZE}:qti_dynamic_partitions_a" \
    --partition="odm_a:readonly:${ODM_A_SIZE}:qti_dynamic_partitions_a" \
    --partition="system_b:readonly:${SYSTEM_B_PARTITION_SIZE}:qti_dynamic_partitions_b" \
    --partition="system_ext_b:readonly:${SYSTEM_EXT_B_SIZE}:qti_dynamic_partitions_b" \
    --partition="product_b:readonly:${PRODUCT_B_SIZE}:qti_dynamic_partitions_b" \
    --partition="vendor_b:readonly:${VENDOR_B_SIZE}:qti_dynamic_partitions_b" \
    --partition="odm_b:readonly:${ODM_B_SIZE}:qti_dynamic_partitions_b" \
    --image="system_a=${SOURCE_EXTRACT_DIR}/system_a.img" --image="product_a=${SOURCE_EXTRACT_DIR}/product_a.img" \
    --image="vendor_a=${SOURCE_EXTRACT_DIR}/vendor_a.img" --image="odm_a=${SOURCE_EXTRACT_DIR}/odm_a.img" \
    --image="system_b=${SYSTEM_B_IMG}" --image="system_ext_b=${SOURCE_EXTRACT_DIR}/system_ext_b.img" \
    --image="product_b=${SOURCE_EXTRACT_DIR}/product_b.img" --image="vendor_b=${SOURCE_EXTRACT_DIR}/vendor_b.img" \
    --image="odm_b=${SOURCE_EXTRACT_DIR}/odm_b.img" --block-size=4096 --sparse --output="$OUT_SPARSE"
  rm -rf "$SOURCE_EXTRACT_DIR"
  "$SIMG2IMG" "$OUT_SPARSE" "$RAW_SUPER"
  check_size candidate_raw_super "$RAW_SUPER" "$SUPER_SIZE"
  "$LPDUMP" -s 0 "$RAW_SUPER" > "${OUT_SPARSE}.lpdump-slot0.txt"
  "$LPDUMP" -s 1 "$RAW_SUPER" > "${OUT_SPARSE}.lpdump-slot1.txt"
  cat "${OUT_SPARSE}.lpdump-slot0.txt" "${OUT_SPARSE}.lpdump-slot1.txt" > "${OUT_SPARSE}.lpdump.txt"
  read -r candidate_system_start candidate_system_sectors < <(parse_system_extent "${OUT_SPARSE}.lpdump-slot1.txt")
  [ "$candidate_system_sectors" -eq "$((SYSTEM_B_PARTITION_SIZE / 512))" ] || die "candidate system_b sector size mismatch"
  "$SPARSE_TOOL" --source-sparse "$OUT_SPARSE" --extent "system_b=${candidate_system_start}:${candidate_system_sectors}" --verify-image "system_b=${SYSTEM_B_IMG}"
  raw_super_hash="$(sha256_one "$RAW_SUPER")"
  raw_system_b_slice_hash="$(dd if="$RAW_SUPER" bs=512 skip="$candidate_system_start" count="$candidate_system_sectors" status=none | shasum -a 256 | awk '{print $1}')"
  [ "$raw_system_b_slice_hash" = "$(sha256_one "$SYSTEM_B_IMG")" ] || die "raw super system_b slice mismatch"
  verify_raw_retained_partition_hashes "$RAW_SUPER" "${OUT_SPARSE}.lpdump-slot1.txt" "$SOURCE_PARTITION_HASHES" \
    > "$RAW_RETAINED_PARTITION_HASHES"
  rm -f "$RAW_SUPER"

  system_hash="$(sha256_one "$SYSTEM_B_IMG")"
  sparse_hash="$(sha256_one "$OUT_SPARSE")"
  slot0_hash="$(sha256_one "${OUT_SPARSE}.lpdump-slot0.txt")"
  slot1_hash="$(sha256_one "${OUT_SPARSE}.lpdump-slot1.txt")"
  combined_hash="$(sha256_one "${OUT_SPARSE}.lpdump.txt")"
  smartisax_hash="$(sha256_one "$APK")"
  {
    echo "variant=${VARIANT}"
    echo "source_variant=${SOURCE_VARIANT}"
    echo "source_system_b=${SOURCE_SYSTEM_B}"
    echo "source_system_b_sha256=${SOURCE_SYSTEM_B_SHA256}"
    echo "source_sparse=${SOURCE_SPARSE}"
    echo "source_sparse_sha256=${SOURCE_SPARSE_SHA256}"
    echo "system_b_image=${SYSTEM_B_IMG}"
    echo "system_b_sha256=${system_hash}"
    echo "system_b_partition_size=${SYSTEM_B_PARTITION_SIZE}"
    echo "system_b_ext4_size=${max_ext4_size}"
    echo "system_b_free_blocks=${final_free_blocks}"
    echo "smartisax_apk_sha256=${smartisax_hash}"
    echo "smartisax_signer_sha256=${EXPECTED_SMARTISAX_SIGNER_SHA256}"
    echo "smartisax_stock_held_sha256=${SOURCE_SMARTISAX_APK_SHA256}"
    echo "smartisax_public_path=${SMARTISAX_APK_PATH}"
    echo "smartisax_stock_held_path=${HELD_STOCK_PATH}"
    echo "ext4_super_wtime_epoch=${E2FSPROGS_FAKE_TIME}"
    echo "ext4_super_lastcheck_epoch=${E2FSPROGS_FAKE_TIME}"
    echo "fec_status=generated_roots_2"
    echo "super_sparse_image=${OUT_SPARSE}"
    echo "super_sparse_sha256=${sparse_hash}"
    echo "raw_super_sha256=${raw_super_hash}"
    echo "raw_system_b_start_sector=${candidate_system_start}"
    echo "raw_system_b_size_sectors=${candidate_system_sectors}"
    echo "raw_system_b_slice_sha256=${raw_system_b_slice_hash}"
    echo "lpdump_slot0_sha256=${slot0_hash}"
    echo "lpdump_slot1_sha256=${slot1_hash}"
    echo "lpdump_all_sha256=${combined_hash}"
    while IFS=$'\t' read -r name source_hash; do
      echo "source_${name}_sha256=${source_hash}"
    done < "$SOURCE_PARTITION_HASHES"
    while IFS=$'\t' read -r name raw_hash; do
      echo "raw_${name}_slice_sha256=${raw_hash}"
    done < "$RAW_RETAINED_PARTITION_HASHES"
    echo "build_report=${REPORT}"
    echo
    shasum -a 256 "$SYSTEM_B_IMG" "$OUT_SPARSE" "$APK" "$SOURCE_SYSTEM_B" "$SOURCE_SPARSE"
  } > "$SYSTEM_MANIFEST"
  cp "$SYSTEM_MANIFEST" "$SUPER_MANIFEST"
  cp "$SYSTEM_MANIFEST" "${OUT_SPARSE}.SHA256SUMS.txt"
  echo "result=${RESULT_NAME}"
} 2>&1 | tee "$REPORT"

echo "Sparse super: ${OUT_SPARSE}"
echo "System image: ${SYSTEM_B_IMG}"
echo "Manifest: ${SUPER_MANIFEST}"
echo "Report: ${REPORT}"
echo "Flash gate: independent exact user confirmation remains required."
