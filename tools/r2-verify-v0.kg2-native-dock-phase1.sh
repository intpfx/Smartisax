#!/usr/bin/env bash
set -euo pipefail

# Offline verifier for the Native Dock kg2 derivative. Physical-device checks
# intentionally live in a separate post-flash verifier that is not introduced
# until this offline candidate has independent approval.

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TOOL_ROOT="${TOOL_ROOT:-${ROOT_DIR}}"
DEBUGFS="${DEBUGFS:-/opt/homebrew/opt/e2fsprogs/sbin/debugfs}"
E2FSCK="${E2FSCK:-/opt/homebrew/opt/e2fsprogs/sbin/e2fsck}"
AVBTOOL="${AVBTOOL:-${TOOL_ROOT}/hard-rom/tools/avbtool.py}"
LPDUMP="${LPDUMP:-${TOOL_ROOT}/third_party/lpunpack_and_lpmake_cmake/bin/lpdump}"
SIMG2IMG="${SIMG2IMG:-${TOOL_ROOT}/third_party/lpunpack_and_lpmake_cmake/bin/simg2img}"
SPARSE_TOOL="${SPARSE_TOOL:-${ROOT_DIR}/tools/r2-sparse-partition-patch.py}"
AAPT2="${AAPT2:-${ROOT_DIR}/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/aapt2}"
APKSIGNER="${APKSIGNER:-${TOOL_ROOT}/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/apksigner}"
JAVA="${JAVA:-/opt/homebrew/opt/openjdk@21/bin/java}"

VARIANT="${VARIANT:-v0.kg2-native-dock-phase1}"
RESULT_NAME="${RESULT_NAME:-PASS_OFFLINE_IMAGE_V0KG2_NATIVE_DOCK_PHASE1}"
SOURCE_VARIANT="v0.kg2-torch-observer-null-guard"
SOURCE_SYSTEM_B="${SOURCE_SYSTEM_B:-${ROOT_DIR}/hard-rom/build/system-otatrust-v0.kg2-torch-observer-null-guard.img}"
SOURCE_SYSTEM_B_SHA256="0efd2006a2569e1ddc4350aa18de162dfdb37d56ba3353557a5edb8b6771fffa"
SOURCE_SPARSE="${SOURCE_SPARSE:-${ROOT_DIR}/hard-rom/build/super-otatrust-v0.kg2-torch-observer-null-guard.sparse.img}"
SOURCE_SPARSE_SHA256="160ce0055b33517db545e0c653d456b313f92c4449d0d22d9df56ccb50806362"

OUT_DIR="${ROOT_DIR}/hard-rom/build"
SYSTEM_B_IMG="${OUT_DIR}/system-otatrust-${VARIANT}.img"
SUPER_SPARSE="${OUT_DIR}/super-otatrust-${VARIANT}.sparse.img"
MANIFEST="${OUT_DIR}/super-otatrust-${VARIANT}.SHA256SUMS.txt"
LOCAL_APK="${OUT_DIR}/apk/SmartisaxShell.apk"
INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
VERIFY_WORK_DIR="${ROOT_DIR}/hard-rom/work/${VARIANT}/verify-$(date '+%Y%m%d-%H%M%S')"

SYSTEM_B_PARTITION_SIZE=3250384896
SYSTEM_B_EXT4_SIZE=3199012864
SUPER_SIZE=10737418240
E2FSPROGS_FAKE_TIME=1784995200
PACKAGE_DIR="/system/priv-app/SmartisaxShell"
SMARTISAX_APK_PATH="${PACKAGE_DIR}/SmartisaxShell.apk"
HELD_STOCK_PATH="${PACKAGE_DIR}/.SmartisaxShell.apk.smartisax-v0kg2-native-dock-phase1-stock-held"
TEMP_APK_PATH="${PACKAGE_DIR}/.SmartisaxShell.apk.smartisax-v0kg2-native-dock-phase1-tmp"
PACKAGE_DIR_MTIME_HEX="0x6a64dd80"
EXPECTED_STOCK_SMARTISAX_SHA256="328ba67a238131bb22fa01521206df589fd86459e976735214b3b3e6ddd488a2"
EXPECTED_SMARTISAX_APK_SHA256="${EXPECTED_SMARTISAX_APK_SHA256:-2530b995fc2d0d17ea55a92e0d9bb71b4d9ea3ef1c06208aec19acb402c2f137}"
EXPECTED_SMARTISAX_SIGNER_SHA256="78d0cf96562b267e3498594278a9db14bdaa6d8e0b381a996f3b5729008af060"
SMARTISAX_VERSION_CODE="${SMARTISAX_VERSION_CODE:-70}"
SMARTISAX_VERSION_NAME="${SMARTISAX_VERSION_NAME:-0.7.19}"
EXPECTED_KEYGUARD_SHA256="e149b8b7ea7addad48d6df08484e4aff5fb9dcd5f407824667cb30e2b592d980"
EXPECTED_KEYGUARD_HELD_SHA256="a6d0763133926055d3703f4e9fcb7a2a0b7e73c88486e53e5f564bf906d7e051"
EXPECTED_SIDEBAR_SHA256="2ceb4dca8d6e9b2c709cf19064b064d3376e24a12190592ca3cf969cdf6206af"
EXPECTED_SERVICES_SHA256="3c2775dca94a7893901d89e095d2ac1932687e5b92795dc8b4dcb5d72b67f909"
KEYGUARD_PATH="/system/priv-app/KeyguardSmartisan/KeyguardSmartisan.apk"
KEYGUARD_HELD_PATH="/system/priv-app/KeyguardSmartisan/.KeyguardSmartisan.apk.smartisax-kg2-stock-held"
KEYGUARD_PUBLIC_INODE=4267
KEYGUARD_HELD_INODE=4374
KEYGUARD_PUBLIC_ETB=764723
KEYGUARD_HELD_ETB=631926
MIN_FREE_BYTES="${MIN_FREE_BYTES:-$((50 * 1024 * 1024 * 1024))}"
VERIFY_REQUIRED_FREE_BYTES=$((MIN_FREE_BYTES + 11 * 1024 * 1024 * 1024))
RAW_VERIFY_SUPER=""
SOURCE_RAW_VERIFY=""

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-verify-v0.kg2-native-dock-phase1.sh --offline-image

Verifies only local candidate inputs and generated images. It never touches a
physical device, does not flash or reboot, and does not mutate /data.
USAGE
}

describe() {
  cat <<EOF
variant=${VARIANT}
result=${RESULT_NAME}
smartisax_apk_sha256=${EXPECTED_SMARTISAX_APK_SHA256}
smartisax_version=${SMARTISAX_VERSION_CODE}/${SMARTISAX_VERSION_NAME}
min_free_bytes=${MIN_FREE_BYTES}
required_free_bytes=${VERIFY_REQUIRED_FREE_BYTES}
EOF
}

die() { echo "error: $*" >&2; exit 1; }
need_file() { [ -f "$1" ] || die "missing file: $1"; }
need_executable() { [ -x "$1" ] || die "missing executable: $1"; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }
size_bytes() { stat -f %z "$1" 2>/dev/null || stat -c %s "$1"; }
manifest_value() { awk -F= -v k="$2" '$1 == k {print substr($0, length(k) + 2); exit}' "$1"; }
read_u32_le() { od -An -tu4 -j "$2" -N 4 "$1" | tr -d '[:space:]'; }

require_hash() {
  local path="$1" expected="$2" actual
  need_file "$path"
  actual="$(sha256_one "$path")"
  [ "$actual" = "$expected" ] || die "hash mismatch for ${path}: actual=${actual} expected=${expected}"
}

debugfs_path_exists() {
  local output
  output="$("$DEBUGFS" -R "stat $2" "$1" 2>&1 || true)"
  ! grep -q 'File not found' <<<"$output"
}

debugfs_dump() {
  local image="$1" source="$2" output="$3"
  "$DEBUGFS" -R "dump ${source} ${output}" "$image" >/dev/null 2>&1
  need_file "$output"
}

debugfs_stat_value() {
  "$DEBUGFS" -R stats "$1" 2>/dev/null | awk -F: -v k="$2" '$1 == k {gsub(/^[ \t]+/, "", $2); print $2; exit}'
}

debugfs_inode() { "$DEBUGFS" -R "stat $2" "$1" 2>/dev/null | awk '$1 == "Inode:" {print $2; exit}'; }
debugfs_etb0() { "$DEBUGFS" -R "stat $2" "$1" 2>/dev/null | sed -n 's/.*(ETB0):\([0-9][0-9]*\).*/\1/p' | head -1; }
debugfs_mtime_hex() { "$DEBUGFS" -R "stat $2" "$1" 2>/dev/null | awk '$1 == "mtime:" {sub(/:.*/, "", $2); print $2; exit}'; }
debugfs_time_hex() { "$DEBUGFS" -R "stat $2" "$1" 2>/dev/null | awk -v field="$3:" '$1 == field {sub(/:.*/, "", $2); print $2; exit}'; }

verify_inode_times() {
  local image="$1" path="$2" label="$3" field actual
  for field in ctime atime mtime crtime; do
    actual="$(debugfs_time_hex "$image" "$path" "$field")"
    [ "$actual" = "$PACKAGE_DIR_MTIME_HEX" ] \
      || die "${label} inode time mismatch: ${field}=${actual}"
  done
}

verify_smartisax_identity() {
  local apk="$1" label="$2" certificate_report
  require_hash "$apk" "$EXPECTED_SMARTISAX_APK_SHA256"
  certificate_report="${VERIFY_WORK_DIR}/${label}-apksigner.txt"
  PATH="$(dirname "$JAVA"):${PATH}" "$APKSIGNER" verify --verbose --print-certs --min-sdk-version 30 "$apk" > "$certificate_report"
  grep -Fq 'Verified using v3 scheme (APK Signature Scheme v3): true' "$certificate_report" \
    || die "Smartisax APK is not verified with v3: ${label}"
  grep -Fq 'Number of signers: 1' "$certificate_report" \
    || die "Smartisax APK does not have exactly one signer: ${label}"
  grep -Fq "Signer #1 certificate SHA-256 digest: ${EXPECTED_SMARTISAX_SIGNER_SHA256}" "$certificate_report" \
    || die "Smartisax signer certificate mismatch: ${label}"
}

cleanup_raw_super() {
  [ -z "$RAW_VERIFY_SUPER" ] || rm -f "$RAW_VERIFY_SUPER"
  [ -z "$SOURCE_RAW_VERIFY" ] || rm -f "$SOURCE_RAW_VERIFY"
}

trap cleanup_raw_super EXIT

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
current = None
for line in open(sys.argv[1], encoding="utf-8"):
    name = re.match(r"\s+Name:\s+(\S+)$", line.rstrip())
    if name:
        current = name.group(1)
        continue
    extent = re.match(r"\s+0 \.\. (\d+) linear super (\d+)$", line.rstrip())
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

compare_source_file() {
  local path="$1" label="$2"
  local source_dump="${VERIFY_WORK_DIR}/source-${label}" candidate_dump="${VERIFY_WORK_DIR}/candidate-${label}"
  debugfs_dump "$SOURCE_SYSTEM_B" "$path" "$source_dump"
  debugfs_dump "$SYSTEM_B_IMG" "$path" "$candidate_dump"
  cmp -s "$source_dump" "$candidate_dump" || die "retained payload changed: ${path}"
  echo "retained_${label}_sha256=$(sha256_one "$candidate_dump")"
}

verify_manifest_hash_lines() {
  local sums="${VERIFY_WORK_DIR}/manifest-hash-lines.txt"
  grep -E '^[0-9a-f]{64}  ' "$MANIFEST" > "$sums"
  [ -s "$sums" ] || die "manifest contains no file hashes"
  shasum -a 256 -c "$sums" >/dev/null
}

run_offline_image() {
  mkdir -p "$VERIFY_WORK_DIR" "$INSPECT_DIR"
  local report="${INSPECT_DIR}/verify-${VARIANT}-offline-image-$(date '+%Y%m%d-%H%M%S').txt"
  local candidate_apk="${VERIFY_WORK_DIR}/SmartisaxShell-public.apk"
  local held_apk="${VERIFY_WORK_DIR}/SmartisaxShell-stock-held.apk"
  {
    echo "# ${VARIANT} offline image verification"
    echo "boundary=offline verification only; no flash, no reboot, no /data mutation"
    echo

    for path in "$DEBUGFS" "$E2FSCK" "$LPDUMP" "$SIMG2IMG" "$AAPT2" "$APKSIGNER" "$JAVA"; do need_executable "$path"; done
    for path in "$AVBTOOL" "$SPARSE_TOOL" "$MANIFEST"; do need_file "$path"; done
    require_hash "$SOURCE_SYSTEM_B" "$SOURCE_SYSTEM_B_SHA256"
    require_hash "$SOURCE_SPARSE" "$SOURCE_SPARSE_SHA256"
    require_hash "$SYSTEM_B_IMG" "$(manifest_value "$MANIFEST" system_b_sha256)"
    require_hash "$SUPER_SPARSE" "$(manifest_value "$MANIFEST" super_sparse_sha256)"
    [ "$(manifest_value "$MANIFEST" smartisax_apk_sha256)" = "$EXPECTED_SMARTISAX_APK_SHA256" ] || die "manifest Smartisax APK hash is not the reviewed release"
    [ "$(manifest_value "$MANIFEST" smartisax_signer_sha256)" = "$EXPECTED_SMARTISAX_SIGNER_SHA256" ] || die "manifest Smartisax signer is not the reviewed certificate"
    require_hash "$LOCAL_APK" "$EXPECTED_SMARTISAX_APK_SHA256"
    verify_smartisax_identity "$LOCAL_APK" "local-reviewed-release"
    [ "$(manifest_value "$MANIFEST" source_variant)" = "$SOURCE_VARIANT" ] || die "source variant mismatch"
    verify_manifest_hash_lines
    available_bytes=$(( $(df -k "$ROOT_DIR" | awk 'END {print $4}') * 1024 ))
    [ "$available_bytes" -ge "$VERIFY_REQUIRED_FREE_BYTES" ] \
      || die "insufficient free space for raw-super verification: ${available_bytes} < ${VERIFY_REQUIRED_FREE_BYTES}"

    echo "## filesystem and AVB/FEC"
    [ "$(size_bytes "$SYSTEM_B_IMG")" -eq "$SYSTEM_B_PARTITION_SIZE" ] || die "system_b partition size mismatch"
    "$E2FSCK" -fn "$SYSTEM_B_IMG" > "${VERIFY_WORK_DIR}/system-b-e2fsck-fn.txt" 2>&1
    [ "$(debugfs_stat_value "$SYSTEM_B_IMG" 'Block count')" -eq "$((SYSTEM_B_EXT4_SIZE / 4096))" ] || die "ext4 block-count mismatch"
    [ "$(debugfs_stat_value "$SYSTEM_B_IMG" 'Free blocks')" -gt 4096 ] || die "remaining free-block budget is too low"
    [ "$(read_u32_le "$SYSTEM_B_IMG" 1072)" = "$E2FSPROGS_FAKE_TIME" ] || die "wtime is not normalized"
    [ "$(read_u32_le "$SYSTEM_B_IMG" 1088)" = "$E2FSPROGS_FAKE_TIME" ] || die "lastcheck is not normalized"
    python3 "$AVBTOOL" info_image --image "$SYSTEM_B_IMG" > "${VERIFY_WORK_DIR}/system-b-avb-info.txt"
    grep -q "Image size:               ${SYSTEM_B_PARTITION_SIZE} bytes" "${VERIFY_WORK_DIR}/system-b-avb-info.txt" || die "AVB image size mismatch"
    grep -q "Original image size:      ${SYSTEM_B_EXT4_SIZE} bytes" "${VERIFY_WORK_DIR}/system-b-avb-info.txt" || die "AVB original-size mismatch"
    grep -q 'FEC num roots:         2' "${VERIFY_WORK_DIR}/system-b-avb-info.txt" || die "FEC roots missing"
    grep -q 'FEC offset:            [1-9]' "${VERIFY_WORK_DIR}/system-b-avb-info.txt" || die "FEC offset missing"
    echo "system_b_avb_fec=ok"

    echo "## SmartisaxShell replacement and four-ABI contract"
    for path in "$SMARTISAX_APK_PATH" "$HELD_STOCK_PATH" "$KEYGUARD_PATH" "$KEYGUARD_HELD_PATH"; do
      debugfs_path_exists "$SYSTEM_B_IMG" "$path" || die "missing path: $path"
    done
    debugfs_path_exists "$SYSTEM_B_IMG" "$TEMP_APK_PATH" && die "temporary Smartisax path remains"
    case "$HELD_STOCK_PATH" in *.apk) die "held stock APK is scan-visible";; esac
    debugfs_dump "$SYSTEM_B_IMG" "$SMARTISAX_APK_PATH" "$candidate_apk"
    debugfs_dump "$SYSTEM_B_IMG" "$HELD_STOCK_PATH" "$held_apk"
    require_hash "$candidate_apk" "$EXPECTED_SMARTISAX_APK_SHA256"
    verify_smartisax_identity "$candidate_apk" "candidate-public"
    require_hash "$held_apk" "$EXPECTED_STOCK_SMARTISAX_SHA256"
    cmp -s "$candidate_apk" "$LOCAL_APK" || die "system image APK differs from local release APK"
    unzip -t "$candidate_apk" >/dev/null
    python3 "${ROOT_DIR}/tools/r2-verify-smartisax-apk.py" "$candidate_apk" --aapt2 "$AAPT2" \
      --version-code "$SMARTISAX_VERSION_CODE" --version-name "$SMARTISAX_VERSION_NAME"
    for abi in arm64-v8a armeabi-v7a x86 x86_64; do
      unzip -Z -1 "$candidate_apk" | grep -Fx "lib/${abi}/libjingle_peerconnection_so.so" >/dev/null \
        || die "candidate APK missing ${abi} WebRTC ABI"
    done
    verify_inode_times "$SYSTEM_B_IMG" "$SMARTISAX_APK_PATH" "Smartisax public APK"
    verify_inode_times "$SYSTEM_B_IMG" "$HELD_STOCK_PATH" "Smartisax held stock APK"
    verify_inode_times "$SYSTEM_B_IMG" "$PACKAGE_DIR" "Smartisax package directory"
    echo "smartisax_native_dock_apk=ok"

    echo "## retained kg2 payloads"
    keyguard_dump="${VERIFY_WORK_DIR}/KeyguardSmartisan.apk"
    keyguard_held_dump="${VERIFY_WORK_DIR}/KeyguardSmartisan-stock-held.apk"
    sidebar_dump="${VERIFY_WORK_DIR}/Sidebar.apk"
    services_dump="${VERIFY_WORK_DIR}/services.jar"
    debugfs_dump "$SYSTEM_B_IMG" "$KEYGUARD_PATH" "$keyguard_dump"
    debugfs_dump "$SYSTEM_B_IMG" "$KEYGUARD_HELD_PATH" "$keyguard_held_dump"
    debugfs_dump "$SYSTEM_B_IMG" /system/priv-app/Sidebar/Sidebar.apk "$sidebar_dump"
    debugfs_dump "$SYSTEM_B_IMG" /system/framework/services.jar "$services_dump"
    require_hash "$keyguard_dump" "$EXPECTED_KEYGUARD_SHA256"
    require_hash "$keyguard_held_dump" "$EXPECTED_KEYGUARD_HELD_SHA256"
    require_hash "$sidebar_dump" "$EXPECTED_SIDEBAR_SHA256"
    require_hash "$services_dump" "$EXPECTED_SERVICES_SHA256"
    [ "$(debugfs_inode "$SYSTEM_B_IMG" "$KEYGUARD_PATH")" = "$KEYGUARD_PUBLIC_INODE" ] || die "Keyguard public inode changed"
    [ "$(debugfs_inode "$SYSTEM_B_IMG" "$KEYGUARD_HELD_PATH")" = "$KEYGUARD_HELD_INODE" ] || die "Keyguard held inode changed"
    [ "$(debugfs_etb0 "$SYSTEM_B_IMG" "$KEYGUARD_PATH")" = "$KEYGUARD_PUBLIC_ETB" ] || die "Keyguard public extent tree changed"
    [ "$(debugfs_etb0 "$SYSTEM_B_IMG" "$KEYGUARD_HELD_PATH")" = "$KEYGUARD_HELD_ETB" ] || die "Keyguard held extent tree changed"
    compare_source_file /system/etc/permissions/privapp-permissions-com.smartisax.browser.xml smartisax-privapp.xml
    compare_source_file /system/priv-app/SmartisaxShell/lib/arm64/libjingle_peerconnection_so.so smartisax-webrtc-arm64.so
    compare_source_file /system/priv-app/SmartisaxShell/lib/arm/libjingle_peerconnection_so.so smartisax-webrtc-arm.so
    echo "kg2_payloads_unchanged=ok"

    echo "## source-level Agent and Native Dock gates"
    python3 "${ROOT_DIR}/tools/r2-agent0-offline-tests.py"
    python3 -m unittest tests.test_r2_smartisax_native_dock_agent -v
    echo "agent_native_dock_semantics=ok"

    echo "## raw super metadata and system_b slice"
    RAW_VERIFY_SUPER="${VERIFY_WORK_DIR}/candidate-${VARIANT}-super.raw.img"
    "$SIMG2IMG" "$SUPER_SPARSE" "$RAW_VERIFY_SUPER"
    [ "$(size_bytes "$RAW_VERIFY_SUPER")" -eq "$SUPER_SIZE" ] || die "raw super size mismatch"
    [ "$(sha256_one "$RAW_VERIFY_SUPER")" = "$(manifest_value "$MANIFEST" raw_super_sha256)" ] || die "raw super hash mismatch"
    "$LPDUMP" -s 0 "$RAW_VERIFY_SUPER" > "${VERIFY_WORK_DIR}/candidate-lpdump-slot0.txt"
    "$LPDUMP" -s 1 "$RAW_VERIFY_SUPER" > "${VERIFY_WORK_DIR}/candidate-lpdump-slot1.txt"
    cat "${VERIFY_WORK_DIR}/candidate-lpdump-slot0.txt" "${VERIFY_WORK_DIR}/candidate-lpdump-slot1.txt" > "${VERIFY_WORK_DIR}/candidate-lpdump.txt"
    [ "$(sha256_one "${VERIFY_WORK_DIR}/candidate-lpdump-slot0.txt")" = "$(manifest_value "$MANIFEST" lpdump_slot0_sha256)" ] || die "slot0 lpdump hash mismatch"
    [ "$(sha256_one "${VERIFY_WORK_DIR}/candidate-lpdump-slot1.txt")" = "$(manifest_value "$MANIFEST" lpdump_slot1_sha256)" ] || die "slot1 lpdump hash mismatch"
    [ "$(sha256_one "${VERIFY_WORK_DIR}/candidate-lpdump.txt")" = "$(manifest_value "$MANIFEST" lpdump_all_sha256)" ] || die "combined lpdump hash mismatch"
    read -r start_sector sectors < <(parse_system_extent "${VERIFY_WORK_DIR}/candidate-lpdump-slot1.txt")
    [ "$start_sector" = "$(manifest_value "$MANIFEST" raw_system_b_start_sector)" ] || die "system_b start sector mismatch"
    [ "$sectors" = "$(manifest_value "$MANIFEST" raw_system_b_size_sectors)" ] || die "system_b sector count mismatch"
    "$SPARSE_TOOL" --source-sparse "$SUPER_SPARSE" --extent "system_b=${start_sector}:${sectors}" --verify-image "system_b=${SYSTEM_B_IMG}"
    raw_slice_hash="$(dd if="$RAW_VERIFY_SUPER" bs=512 skip="$start_sector" count="$sectors" status=none | shasum -a 256 | awk '{print $1}')"
    [ "$raw_slice_hash" = "$(manifest_value "$MANIFEST" raw_system_b_slice_sha256)" ] || die "raw system_b slice hash mismatch"
    [ "$raw_slice_hash" = "$(manifest_value "$MANIFEST" system_b_sha256)" ] || die "raw system_b does not match candidate image"
    echo "raw_system_b_slice_sha256=${raw_slice_hash}"
    retained_source_hashes="${VERIFY_WORK_DIR}/source_retained_partition_hashes.tsv"
    retained_raw_hashes="${VERIFY_WORK_DIR}/raw_retained_partition_hashes.tsv"
    : > "$retained_source_hashes"
    for name in system_a product_a vendor_a odm_a system_ext_b product_b vendor_b odm_b; do
      source_hash="$(manifest_value "$MANIFEST" "source_${name}_sha256")"
      raw_hash="$(manifest_value "$MANIFEST" "raw_${name}_slice_sha256")"
      [ -n "$source_hash" ] || die "manifest missing source_${name}_sha256"
      [ -n "$raw_hash" ] || die "manifest missing raw_${name}_slice_sha256"
      printf '%s\t%s\n' "$name" "$source_hash" >> "$retained_source_hashes"
    done
    verify_raw_retained_partition_hashes "$RAW_VERIFY_SUPER" "${VERIFY_WORK_DIR}/candidate-lpdump-slot1.txt" "$retained_source_hashes" \
      > "$retained_raw_hashes"
    while IFS=$'\t' read -r name raw_hash; do
      [ "$raw_hash" = "$(manifest_value "$MANIFEST" "raw_${name}_slice_sha256")" ] \
        || die "raw retained partition manifest mismatch: ${name}"
    done < "$retained_raw_hashes"
    echo "raw_retained_partitions=ok"
    rm -f "$RAW_VERIFY_SUPER"
    RAW_VERIFY_SUPER=""
    echo "## independently recompute frozen kg2 retained partitions"
    SOURCE_RAW_VERIFY="${VERIFY_WORK_DIR}/source-${SOURCE_VARIANT}-super.raw.img"
    "$SIMG2IMG" "$SOURCE_SPARSE" "$SOURCE_RAW_VERIFY"
    [ "$(size_bytes "$SOURCE_RAW_VERIFY")" -eq "$SUPER_SIZE" ] || die "frozen kg2 raw super size mismatch"
    "$LPDUMP" -s 1 "$SOURCE_RAW_VERIFY" > "${VERIFY_WORK_DIR}/source-retained-lpdump-slot1.txt"
    source_raw_retained_hashes="${VERIFY_WORK_DIR}/source_raw_retained_partition_hashes.tsv"
    verify_raw_retained_partition_hashes "$SOURCE_RAW_VERIFY" "${VERIFY_WORK_DIR}/source-retained-lpdump-slot1.txt" "$retained_source_hashes" \
      > "$source_raw_retained_hashes"
    while IFS=$'\t' read -r name source_hash; do
      [ "$source_hash" = "$(manifest_value "$MANIFEST" "source_${name}_sha256")" ] \
        || die "frozen kg2 source retained partition mismatch: ${name}"
    done < "$source_raw_retained_hashes"
    cmp -s "$source_raw_retained_hashes" "$retained_raw_hashes" \
      || die "candidate retained partitions differ from frozen kg2 source"
    echo "frozen_kg2_retained_partitions=ok"
    rm -f "$SOURCE_RAW_VERIFY"
    SOURCE_RAW_VERIFY=""
    echo "raw_layout=ok"
    echo "result=${RESULT_NAME}"
  } 2>&1 | tee "$report"
  echo "Offline verify report: $report"
}

case "${1:-}" in
  --describe) describe; exit 0 ;;
  --offline-image) run_offline_image ;;
  -h|--help|help|"") usage ;;
  *) usage >&2; exit 2 ;;
esac
