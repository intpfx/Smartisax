#!/usr/bin/env bash
set -euo pipefail

# Independent offline verifier for the Kotlin rewrite of Smartisan One Step.
# It intentionally stops before every USB, adb, fastboot, reboot, and flash
# boundary.

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEBUGFS="${DEBUGFS:-/opt/homebrew/opt/e2fsprogs/sbin/debugfs}"
E2FSCK="${E2FSCK:-/opt/homebrew/opt/e2fsprogs/sbin/e2fsck}"
AVBTOOL="${AVBTOOL:-${ROOT_DIR}/hard-rom/tools/avbtool.py}"
LPDUMP="${LPDUMP:-${ROOT_DIR}/third_party/lpunpack_and_lpmake_cmake/bin/lpdump}"
EXTENT_TOOL="${EXTENT_TOOL:-${ROOT_DIR}/tools/r2-sparse-extent-tool.py}"
DEXDUMP="${DEXDUMP:-${HOME}/Library/Android/sdk/build-tools/35.0.0/dexdump}"
APKSIGNER="${APKSIGNER:-${ROOT_DIR}/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/apksigner}"
JAVA="${JAVA:-/opt/homebrew/opt/openjdk@21/bin/java}"
KOTLIN_ABI_CHECK="${KOTLIN_ABI_CHECK:-${ROOT_DIR}/tools/r2-verify-sidebar-top-music-kotlin-abi.sh}"

VARIANT="${VARIANT:-v0.sidebar-kotlin-rewrite}"
RESULT_TAG="${RESULT_TAG:-SIDEBAR_KOTLIN_REWRITE}"
APK_ARTIFACT_TAG="${APK_ARTIFACT_TAG:-sidebar-kotlin-rewrite}"
SOURCE_VARIANT="${SOURCE_VARIANT:-v0.kg2-torch-observer-null-guard}"
SOURCE_SYSTEM_B="${SOURCE_SYSTEM_B:-${ROOT_DIR}/hard-rom/build/system-otatrust-v0.kg2-torch-observer-null-guard.img}"
SOURCE_SYSTEM_B_SHA256="${SOURCE_SYSTEM_B_SHA256:-0efd2006a2569e1ddc4350aa18de162dfdb37d56ba3353557a5edb8b6771fffa}"
SOURCE_SPARSE="${SOURCE_SPARSE:-${ROOT_DIR}/hard-rom/build/super-otatrust-v0.kg2-torch-observer-null-guard.sparse.img}"
SOURCE_SPARSE_SHA256="${SOURCE_SPARSE_SHA256:-160ce0055b33517db545e0c653d456b313f92c4449d0d22d9df56ccb50806362}"
SOURCE_APK_SHA256="${SOURCE_APK_SHA256:-2ceb4dca8d6e9b2c709cf19064b064d3376e24a12190592ca3cf969cdf6206af}"

SYSTEM_B_IMG="${ROOT_DIR}/hard-rom/build/system-otatrust-${VARIANT}.img"
SYSTEM_B_SHA256="${SYSTEM_B_SHA256:-92cbb921aa6880a07cacb91d8fce296a803e64ecce7f6c3f829b5b09e060d9c8}"
SUPER_SPARSE="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.sparse.img"
SUPER_SPARSE_SHA256="${SUPER_SPARSE_SHA256:-7c3aa9b707bf5cbf8f9716c998052e060e5d1034350fbfa69a6b8af4e1800eef}"
MANIFEST="${ROOT_DIR}/hard-rom/build/super-otatrust-${VARIANT}.SHA256SUMS.txt"
LOCAL_APK="${LOCAL_APK:-${ROOT_DIR}/hard-rom/build/apk/com.smartisanos.${APK_ARTIFACT_TAG}-v2cert.apk}"
LOCAL_APK_SHA256="${LOCAL_APK_SHA256:-9dc5cf393e3985dd5f5c2b87e72f658229a6efac628192a5e44d9cb23e12969d}"
CLASSES_DEX_SHA256="${CLASSES_DEX_SHA256:-0780803cdd6ff51069d44883cfbeb8a886e9ae8b3d9b312e0036ac4f070c2afb}"
CLASSES2_DEX_SHA256="${CLASSES2_DEX_SHA256:-}"
APK_DELTA_MODE="${APK_DELTA_MODE:-classes-dex-only}"
REBUILT_RESOURCE_APK="${REBUILT_RESOURCE_APK:-}"
CANDIDATE_SIGNATURE_LABEL="${CANDIDATE_SIGNATURE_LABEL:-candidate_kotlin_sidebar}"
SOURCE_SIGNATURE_MODE="${SOURCE_SIGNATURE_MODE:-expected-invalid-carried-oem-block}"
CANDIDATE_SIGNATURE_MODE="${CANDIDATE_SIGNATURE_MODE:-expected-invalid-carried-oem-block}"
VERIFY_REBUILT_COMPONENTS="${VERIFY_REBUILT_COMPONENTS:-1}"

SYSTEM_B_PARTITION_SIZE="${SYSTEM_B_PARTITION_SIZE:-3250384896}"
SYSTEM_B_EXT4_SIZE="${SYSTEM_B_EXT4_SIZE:-3199012864}"
SYSTEM_B_FREE_BLOCKS="${SYSTEM_B_FREE_BLOCKS:-14992}"
E2FSPROGS_FAKE_TIME="${E2FSPROGS_FAKE_TIME:-1785600000}"
TARGET_LABEL="${TARGET_LABEL:-Sidebar}"
APK_PATH="${APK_PATH:-/system/priv-app/Sidebar/Sidebar.apk}"
PACKAGE_DIR="${PACKAGE_DIR:-/system/priv-app/Sidebar}"
HELD_STOCK_PATH="${HELD_STOCK_PATH:-}"
HELD_STOCK_SHA256="${HELD_STOCK_SHA256:-}"
RETIRED_HELD_STOCK_PATH="${RETIRED_HELD_STOCK_PATH:-}"
RETIRED_HELD_STOCK_SHA256="${RETIRED_HELD_STOCK_SHA256:-}"
SYSTEM_SELABEL="u:object_r:system_file:s0"

INSPECT_DIR="${ROOT_DIR}/hard-rom/inspect/${VARIANT}"
VERIFY_WORK_DIR="${ROOT_DIR}/hard-rom/work/${VARIANT}/verify-$(date '+%Y%m%d-%H%M%S')"
REPORT="${INSPECT_DIR}/verify-${VARIANT}-offline-image-$(date '+%Y%m%d-%H%M%S').txt"
PURE_EXT4="${VERIFY_WORK_DIR}/system-b-pure-ext4.img"
PREFIX_RAW="${VERIFY_WORK_DIR}/candidate-super-prefix.raw.img"

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-verify-sidebar-kotlin-rewrite.sh --offline-image

Independently verifies the local Kotlin Sidebar APK, system_b, and sparse super.
It never accesses a device and never calls adb or fastboot.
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
  awk -F= -v key="$2" '$1 == key {print substr($0, length(key) + 2); exit}' "$1"
}

debugfs_dump() {
  local image="$1" source="$2" output="$3"
  [ ! -e "$output" ] || die "refusing to overwrite dump: $output"
  "$DEBUGFS" -R "dump ${source} ${output}" "$image" >/dev/null 2>&1
  need_file "$output"
}

debugfs_path_exists() {
  local output
  output="$("$DEBUGFS" -R "stat $2" "$1" 2>&1 || true)"
  ! grep -q 'File not found' <<<"$output"
}

debugfs_stat_value() {
  "$DEBUGFS" -R stats "$1" 2>/dev/null \
    | awk -F: -v key="$2" '$1 == key {gsub(/^[ \t]+/, "", $2); print $2; exit}'
}

fsck_ro() {
  local image="$1" report="$2" result_code=0
  "$E2FSCK" -fn "$image" > "$report" 2>&1 || result_code=$?
  [ "$result_code" -eq 0 ] || die "e2fsck -fn failed with exit ${result_code}"
}

dump_sparse_prefix() {
  python3 - "$1" "$2" <<'PY'
import struct
import sys
from pathlib import Path

source, output = map(Path, sys.argv[1:])
limit = 8 * 1024 * 1024
with source.open("rb") as src, output.open("xb") as dst:
    header = src.read(28)
    magic, _major, _minor, file_header_size, chunk_header_size, block_size, _blocks, chunks, _checksum = struct.unpack("<IHHHHIIII", header)
    if magic != 0xED26FF3A or chunk_header_size != 12:
        raise SystemExit("unsupported Android sparse image")
    src.seek(file_header_size)
    written = 0
    for _ in range(chunks):
        kind, _reserved, blocks, total_size = struct.unpack("<HHII", src.read(12))
        data_size = total_size - chunk_header_size
        wanted = min(blocks * block_size, max(0, limit - written))
        if kind == 0xCAC1:
            data = src.read(data_size)
            dst.write(data[:wanted])
        elif kind == 0xCAC2:
            fill = src.read(4)
            if data_size > 4:
                src.seek(data_size - 4, 1)
            dst.write((fill * ((wanted + 3) // 4))[:wanted])
        elif kind == 0xCAC3:
            if data_size:
                src.seek(data_size, 1)
            dst.write(b"\0" * wanted)
        elif kind == 0xCAC4:
            src.seek(data_size, 1)
        else:
            raise SystemExit(f"unsupported sparse chunk: {kind:#x}")
        written += blocks * block_size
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
found = []
for line in open(path, encoding="utf-8"):
    match = re.match(r"\s*Name:\s+(\S+)", line)
    if match:
        current = match.group(1)
        continue
    match = re.match(r"\s*(\d+)\s+\.\.\s+(\d+)\s+linear\s+super\s+(\d+)", line)
    if match and current == wanted:
        found.append(tuple(map(int, match.groups())))
if len(found) != 1 or found[0][0] != 0:
    raise SystemExit(f"unexpected extent layout for {wanted}: {found}")
logical_start, logical_end, physical_start = found[0]
print(physical_start, logical_end - logical_start + 1)
PY
}

verify_sparse_extent() {
  local name="$1" expected_start="$2" expected_sectors="$3" expected_hash="$4"
  local actual_start actual_sectors actual_hash
  read -r actual_start actual_sectors < <(parse_partition_extent "${VERIFY_WORK_DIR}/lpdump-slot1.txt" "$name")
  [ "$actual_start" -eq "$expected_start" ] \
    || die "${name} start sector mismatch: ${actual_start} != ${expected_start}"
  [ "$actual_sectors" -eq "$expected_sectors" ] \
    || die "${name} sector count mismatch: ${actual_sectors} != ${expected_sectors}"
  actual_hash="$("$EXTENT_TOOL" --sparse "$SUPER_SPARSE" --extent "${actual_start}:${actual_sectors}" \
    | awk -F= '$1 == "sha256" {print $2; exit}')"
  [ "$actual_hash" = "$expected_hash" ] \
    || die "${name} extent hash mismatch: ${actual_hash} != ${expected_hash}"
  printf 'partition_%s=%s:%s sha256=%s\n' "$name" "$actual_start" "$actual_sectors" "$actual_hash"
}

verify_apk_delta_and_signing_block() {
  python3 - "$1" "$2" "$3" "$4" "$5" <<'PY'
import hashlib
import struct
import sys
import zipfile
from pathlib import Path

base_path, candidate_path = map(Path, sys.argv[1:3])
mode, expected_classes2_sha256, rebuilt_resource_apk = sys.argv[3:]

def members(path):
    with zipfile.ZipFile(path) as archive:
        return {info.filename: archive.read(info.filename) for info in archive.infolist() if not info.is_dir()}

def signing_block(path):
    data = path.read_bytes()
    eocd = data.rfind(b"PK\x05\x06")
    if eocd < 0:
        raise SystemExit(f"EOCD missing: {path}")
    central_offset = struct.unpack_from("<I", data, eocd + 16)[0]
    if data[central_offset - 16:central_offset] != b"APK Sig Block 42":
        raise SystemExit(f"APK signing block magic missing: {path}")
    block_size = struct.unpack_from("<Q", data, central_offset - 24)[0]
    block_start = central_offset - block_size - 8
    block = data[block_start:central_offset]
    if block_start < 0 or len(block) != block_size + 8:
        raise SystemExit(f"invalid APK signing block bounds: {path}")
    if struct.unpack_from("<Q", block, 0)[0] != block_size:
        raise SystemExit(f"APK signing block size mismatch: {path}")
    return block

before, after = members(base_path), members(candidate_path)
changed = sorted(name for name in before if name in after and hashlib.sha256(before[name]).digest() != hashlib.sha256(after[name]).digest())
if mode == "classes-dex-only":
    if set(before) != set(after):
        raise SystemExit("APK member set changed")
    if changed != ["classes.dex"]:
        raise SystemExit(f"unexpected APK member delta: {changed}")
    print("apk_changed_members=classes.dex")
elif mode == "top-music":
    missing = sorted(set(before) - set(after))
    extra = sorted(set(after) - set(before))
    expected_changed = [
        "res/layout/top_area_content_view.xml",
        "res/layout/top_area_title_view.xml",
    ]
    if missing or extra != ["classes2.dex"]:
        raise SystemExit(f"top-music member set mismatch: missing={missing} extra={extra}")
    if changed != expected_changed:
        raise SystemExit(f"unexpected top-music OEM member delta: {changed}")
    for invariant in (
        "AndroidManifest.xml",
        "classes.dex",
        "res/layout/top_area_drag_scroll_view.xml",
    ):
        if before[invariant] != after[invariant]:
            raise SystemExit(f"top-music carrier invariant changed: {invariant}")
    classes2_sha256 = hashlib.sha256(after["classes2.dex"]).hexdigest()
    if not expected_classes2_sha256 or classes2_sha256 != expected_classes2_sha256:
        raise SystemExit(
            f"classes2.dex hash mismatch: actual={classes2_sha256} expected={expected_classes2_sha256}"
        )
    print(f"apk_changed_oem_members={','.join(changed)}")
    print("apk_added_members=classes2.dex")
    print("apk_oem_manifest_classes_app_strip=byte_identical")
    print(f"classes2_dex_sha256={classes2_sha256}")
elif mode == "top-music-update":
    missing = sorted(set(before) - set(after))
    extra = sorted(set(after) - set(before))
    if missing or extra:
        raise SystemExit(f"top-music update member set mismatch: missing={missing} extra={extra}")
    if changed != ["classes2.dex"]:
        raise SystemExit(f"unexpected top-music update member delta: {changed}")
    for invariant in (
        "AndroidManifest.xml",
        "classes.dex",
        "res/layout/top_area_content_view.xml",
        "res/layout/top_area_title_view.xml",
        "res/layout/top_area_drag_scroll_view.xml",
    ):
        if before[invariant] != after[invariant]:
            raise SystemExit(f"top-music update carrier invariant changed: {invariant}")
    classes2_sha256 = hashlib.sha256(after["classes2.dex"]).hexdigest()
    if not expected_classes2_sha256 or classes2_sha256 != expected_classes2_sha256:
        raise SystemExit(
            f"classes2.dex hash mismatch: actual={classes2_sha256} expected={expected_classes2_sha256}"
        )
    print("apk_changed_members=classes2.dex")
    print("apk_oem_manifest_classes_layouts_app_strip=byte_identical")
    print(f"classes2_dex_sha256={classes2_sha256}")
elif mode == "musicplayer-night-resources":
    missing = sorted(set(before) - set(after))
    extra = sorted(set(after) - set(before))
    if missing:
        raise SystemExit(f"MusicPlayer stock members missing: {missing}")
    if changed != ["resources.arsc"]:
        raise SystemExit(f"unexpected MusicPlayer stock member delta: {changed}")
    prefixes = ("res/layout-night/", "res/drawable-night/", "res/color-night/")
    if not extra or any(not name.startswith(prefixes) for name in extra):
        raise SystemExit(f"unexpected MusicPlayer extra members: {extra}")
    for invariant in ("AndroidManifest.xml", "classes.dex"):
        if before[invariant] != after[invariant]:
            raise SystemExit(f"MusicPlayer carrier invariant changed: {invariant}")
    with zipfile.ZipFile(candidate_path) as archive:
        if archive.getinfo("resources.arsc").compress_type != zipfile.ZIP_STORED:
            raise SystemExit("MusicPlayer resources.arsc is not STORED")
    print("apk_changed_members=resources.arsc")
    print(f"apk_added_night_members={len(extra)}")
    print("apk_manifest_and_dex=byte_identical")
    print("apk_resources_arsc=stored")
elif mode in ("musicplayer-full-resource-tree", "musicplayer-full-resource-tree-runtime"):
    if not rebuilt_resource_apk:
        raise SystemExit("rebuilt resource reference APK is required")
    rebuilt_path = Path(rebuilt_resource_apk)
    if not rebuilt_path.is_file():
        raise SystemExit(f"rebuilt resource reference APK is missing: {rebuilt_path}")
    rebuilt = members(rebuilt_path)
    base_non_resources = {
        name for name in before if not name.startswith("res/") and name != "resources.arsc"
    }
    candidate_non_resources = {
        name for name in after if not name.startswith("res/") and name != "resources.arsc"
    }
    if mode == "musicplayer-full-resource-tree-runtime":
        if "classes2.dex" in base_non_resources:
            raise SystemExit("MusicPlayer source unexpectedly already contains classes2.dex")
        if candidate_non_resources != base_non_resources | {"classes2.dex"}:
            raise SystemExit("MusicPlayer runtime non-resource member set changed outside classes2.dex")
        classes2_sha256 = hashlib.sha256(after["classes2.dex"]).hexdigest()
        if not expected_classes2_sha256 or classes2_sha256 != expected_classes2_sha256:
            raise SystemExit(
                f"classes2.dex hash mismatch: actual={classes2_sha256} expected={expected_classes2_sha256}"
            )
    elif base_non_resources != candidate_non_resources:
        raise SystemExit("MusicPlayer non-resource member set changed")
    for name in base_non_resources:
        if before[name] != after[name]:
            raise SystemExit(f"MusicPlayer non-resource carrier changed: {name}")
    base_res = {name for name in before if name.startswith("res/")}
    rebuilt_res = {name for name in rebuilt if name.startswith("res/")}
    candidate_res = {name for name in after if name.startswith("res/")}
    if candidate_res != rebuilt_res:
        raise SystemExit(
            f"MusicPlayer resource path closure mismatch: "
            f"missing={sorted(rebuilt_res-candidate_res)} extra={sorted(candidate_res-rebuilt_res)}"
        )
    for name in rebuilt_res:
        if after[name] != rebuilt[name]:
            raise SystemExit(f"MusicPlayer rebuilt resource differs: {name}")
    if after["resources.arsc"] != rebuilt["resources.arsc"]:
        raise SystemExit("MusicPlayer resources.arsc differs from rebuilt reference")
    with zipfile.ZipFile(candidate_path) as archive:
        if archive.getinfo("resources.arsc").compress_type != zipfile.ZIP_STORED:
            raise SystemExit("MusicPlayer resources.arsc is not STORED")
    common_res = base_res & candidate_res
    print("apk_changed_scope=resources.arsc,complete-rebuilt-res-tree")
    print(f"apk_promoted_rebuilt_resource_members={len(candidate_res)}")
    print(f"apk_stock_resource_paths_removed={len(base_res-candidate_res)}")
    print(f"apk_rebuilt_resource_paths_added={len(candidate_res-base_res)}")
    print(f"apk_common_resource_paths_recompiled={sum(before[name] != after[name] for name in common_res)}")
    print("apk_resource_tree_closure=exact")
    if mode == "musicplayer-full-resource-tree-runtime":
        print("apk_added_members=classes2.dex")
        print(f"classes2_dex_sha256={classes2_sha256}")
        print("apk_manifest_and_primary_dex=byte_identical")
    else:
        print("apk_manifest_and_dex=byte_identical")
    print("apk_resources_arsc=stored")
else:
    raise SystemExit(f"unsupported APK delta mode: {mode}")
base_block, candidate_block = signing_block(base_path), signing_block(candidate_path)
if base_block != candidate_block or len(candidate_block) != 4096:
    raise SystemExit("OEM APK signing-block carrier differs")
print(f"apk_v2v3_carrier_bytes={len(candidate_block)}")
print(f"apk_v2v3_carrier_sha256={hashlib.sha256(candidate_block).hexdigest()}")
PY
}

verify_valid_signature() {
  local label="$1" apk="$2" output result_code=0
  output="${VERIFY_WORK_DIR}/${label}-apksigner.txt"
  PATH="$(dirname "$JAVA"):${PATH}" "$APKSIGNER" verify --verbose --print-certs \
    --min-sdk-version 25 "$apk" > "$output" 2>&1 || result_code=$?
  [ "$result_code" -eq 0 ] || die "${label} expected a valid APK signature"
  echo "${label}_signature_boundary=valid"
}

verify_signature_mode() {
  local label="$1" apk="$2" mode="$3"
  case "$mode" in
    valid) verify_valid_signature "$label" "$apk" ;;
    expected-invalid-carried-oem-block) verify_expected_invalid_signature "$label" "$apk" ;;
    *) die "unsupported signature mode for ${label}: ${mode}" ;;
  esac
}

verify_expected_invalid_signature() {
  local label="$1" apk="$2" output result_code=0
  output="${VERIFY_WORK_DIR}/${label}-apksigner.txt"
  PATH="$(dirname "$JAVA"):${PATH}" "$APKSIGNER" verify --verbose --print-certs \
    --min-sdk-version 25 "$apk" > "$output" 2>&1 || result_code=$?
  [ "$result_code" -ne 0 ] || die "${label} unexpectedly has a content-valid APK signature"
  grep -Fq 'DOES NOT VERIFY' "$output" || die "${label} signature failure boundary changed"
  grep -Fq 'CHUNKED_SHA256 digest mismatch' "$output" \
    || die "${label} signature failure is not the expected carried-block digest mismatch"
  echo "${label}_signature_boundary=expected_invalid_carried_oem_block"
}

cleanup() {
  rm -f "$PURE_EXT4" "$PREFIX_RAW"
}

case "${1:-}" in
  --offline-image) ;;
  -h|--help|help|"") usage; exit 0 ;;
  *) usage >&2; exit 2 ;;
esac

for tool in "$DEBUGFS" "$E2FSCK" "$LPDUMP" "$EXTENT_TOOL" "$DEXDUMP" "$APKSIGNER" "$JAVA" "$KOTLIN_ABI_CHECK"; do
  need_executable "$tool"
done
need_file "$AVBTOOL"
for file in "$SOURCE_SYSTEM_B" "$SOURCE_SPARSE" "$SYSTEM_B_IMG" "$SUPER_SPARSE" "$MANIFEST" "$LOCAL_APK"; do
  need_file "$file"
done

mkdir -p "$VERIFY_WORK_DIR" "$INSPECT_DIR"
trap cleanup EXIT
{
  echo "# ${VARIANT} independent offline verification"
  echo "boundary=offline only; no USB, no adb, no fastboot, no flash, no reboot, no /data mutation"
  echo

  echo "## frozen artifacts and manifest"
  require_hash "$SOURCE_SYSTEM_B" "$SOURCE_SYSTEM_B_SHA256"
  require_hash "$SOURCE_SPARSE" "$SOURCE_SPARSE_SHA256"
  require_hash "$SYSTEM_B_IMG" "$SYSTEM_B_SHA256"
  require_hash "$SUPER_SPARSE" "$SUPER_SPARSE_SHA256"
  require_hash "$LOCAL_APK" "$LOCAL_APK_SHA256"
  [ "$(manifest_value "$MANIFEST" source_variant)" = "$SOURCE_VARIANT" ] || die "manifest source variant mismatch"
  [ "$(manifest_value "$MANIFEST" system_b_sha256)" = "$SYSTEM_B_SHA256" ] || die "manifest system hash mismatch"
  [ "$(manifest_value "$MANIFEST" super_sparse_sha256)" = "$SUPER_SPARSE_SHA256" ] || die "manifest sparse hash mismatch"
  [ "$(manifest_value "$MANIFEST" changed_partitions)" = "system_b" ] || die "manifest changed partition boundary mismatch"
  echo "artifact_hashes=ok"

  echo "## AVB/FEC and ext4"
  [ "$(size_bytes "$SYSTEM_B_IMG")" -eq "$SYSTEM_B_PARTITION_SIZE" ] || die "system_b partition size mismatch"
  python3 "$AVBTOOL" info_image --image "$SYSTEM_B_IMG" > "${VERIFY_WORK_DIR}/system-b-avb-info.txt"
  grep -q "Image size:               ${SYSTEM_B_PARTITION_SIZE} bytes" "${VERIFY_WORK_DIR}/system-b-avb-info.txt" \
    || die "AVB image size mismatch"
  grep -q "Original image size:      ${SYSTEM_B_EXT4_SIZE} bytes" "${VERIFY_WORK_DIR}/system-b-avb-info.txt" \
    || die "AVB original image size mismatch"
  grep -q 'FEC num roots:         2' "${VERIFY_WORK_DIR}/system-b-avb-info.txt" || die "FEC roots missing"
  cp -c "$SYSTEM_B_IMG" "$PURE_EXT4"
  python3 "$AVBTOOL" erase_footer --image "$PURE_EXT4"
  [ "$(size_bytes "$PURE_EXT4")" -eq "$SYSTEM_B_EXT4_SIZE" ] || die "pure ext4 size mismatch"
  fsck_ro "$PURE_EXT4" "${VERIFY_WORK_DIR}/system-b-e2fsck-fn.txt"
  [ "$(debugfs_stat_value "$PURE_EXT4" 'Block count')" -eq "$((SYSTEM_B_EXT4_SIZE / 4096))" ] \
    || die "ext4 block count mismatch"
  [ "$(debugfs_stat_value "$PURE_EXT4" 'Free blocks')" -eq "$SYSTEM_B_FREE_BLOCKS" ] \
    || die "ext4 free block count mismatch"
  [ "$(read_u32_le "$PURE_EXT4" 1072)" = "$E2FSPROGS_FAKE_TIME" ] || die "ext4 wtime changed"
  [ "$(read_u32_le "$PURE_EXT4" 1088)" = "$E2FSPROGS_FAKE_TIME" ] || die "ext4 lastcheck changed"
  echo "system_b_avb_fec_ext4=ok"

  echo "## embedded ${TARGET_LABEL} and OEM carrier boundary"
  source_apk="${VERIFY_WORK_DIR}/target-source.apk"
  embedded_apk="${VERIFY_WORK_DIR}/target-candidate.apk"
  classes_dex="${VERIFY_WORK_DIR}/classes.dex"
  debugfs_dump "$SOURCE_SYSTEM_B" "$APK_PATH" "$source_apk"
  debugfs_dump "$PURE_EXT4" "$APK_PATH" "$embedded_apk"
  require_hash "$source_apk" "$SOURCE_APK_SHA256"
  require_hash "$embedded_apk" "$LOCAL_APK_SHA256"
  cmp -s "$embedded_apk" "$LOCAL_APK" || die "embedded APK differs from reviewed local carrier"
  unzip -t "$embedded_apk" >/dev/null
  unzip -p "$embedded_apk" classes.dex > "$classes_dex"
  require_hash "$classes_dex" "$CLASSES_DEX_SHA256"
  verify_apk_delta_and_signing_block "$source_apk" "$embedded_apk" "$APK_DELTA_MODE" "$CLASSES2_DEX_SHA256" "$REBUILT_RESOURCE_APK"
  verify_signature_mode source_oem_carrier "$source_apk" "$SOURCE_SIGNATURE_MODE"
  verify_signature_mode "$CANDIDATE_SIGNATURE_LABEL" "$embedded_apk" "$CANDIDATE_SIGNATURE_MODE"
  "$DEBUGFS" -R "stat ${APK_PATH}" "$PURE_EXT4" 2>/dev/null > "${VERIFY_WORK_DIR}/target.stat.txt"
  grep -q 'Type: regular.*Mode:  0644' "${VERIFY_WORK_DIR}/target.stat.txt" || die "${TARGET_LABEL} mode changed"
  grep -q 'User:[[:space:]]*0[[:space:]]*Group:[[:space:]]*0' "${VERIFY_WORK_DIR}/target.stat.txt" \
    || die "${TARGET_LABEL} owner changed"
  grep -Fq "security.selinux (25) = \"${SYSTEM_SELABEL}" "${VERIFY_WORK_DIR}/target.stat.txt" \
    || die "${TARGET_LABEL} SELinux label changed"
  if [ -n "$HELD_STOCK_PATH" ]; then
    [ -n "$HELD_STOCK_SHA256" ] || die "held-stock hash is required with held-stock path"
    case "$HELD_STOCK_PATH" in
      *.apk) die "held-stock path remains package-scan-visible: ${HELD_STOCK_PATH}" ;;
    esac
    debugfs_path_exists "$PURE_EXT4" "$HELD_STOCK_PATH" \
      || die "held-stock path is missing: ${HELD_STOCK_PATH}"
    held_stock_apk="${VERIFY_WORK_DIR}/target-stock-held.apk"
    debugfs_dump "$PURE_EXT4" "$HELD_STOCK_PATH" "$held_stock_apk"
    require_hash "$held_stock_apk" "$HELD_STOCK_SHA256"
    unzip -t "$held_stock_apk" >/dev/null
    echo "held_stock_path=${HELD_STOCK_PATH}"
    echo "held_stock_sha256=${HELD_STOCK_SHA256}"
  fi
  if [ -n "$RETIRED_HELD_STOCK_PATH" ]; then
    [ -n "$RETIRED_HELD_STOCK_SHA256" ] \
      || die "retired held-stock hash is required with retired path"
    case "$RETIRED_HELD_STOCK_PATH" in
      *.apk) die "retired held-stock path is package-scan-visible: ${RETIRED_HELD_STOCK_PATH}" ;;
    esac
    ! debugfs_path_exists "$PURE_EXT4" "$RETIRED_HELD_STOCK_PATH" \
      || die "retired held-stock path still exists: ${RETIRED_HELD_STOCK_PATH}"
    echo "retired_held_stock_source_path=${RETIRED_HELD_STOCK_PATH}"
    echo "retired_held_stock_sha256=${RETIRED_HELD_STOCK_SHA256}"
    echo "retired_held_stock_path=absent"
  fi
  echo "embedded_target_carrier=ok"

  echo "## manifest component and compile-only OEM ABI boundary"
  "$DEXDUMP" -d "$classes_dex" > "${VERIFY_WORK_DIR}/dexdump.txt"
  if [ "$APK_DELTA_MODE" = "top-music" ] || [ "$APK_DELTA_MODE" = "top-music-update" ]; then
    classes2_dex="${VERIFY_WORK_DIR}/classes2.dex"
    unzip -p "$embedded_apk" classes2.dex > "$classes2_dex"
    require_hash "$classes2_dex" "$CLASSES2_DEX_SHA256"
    "$DEXDUMP" -d "$classes2_dex" > "${VERIFY_WORK_DIR}/classes2-dexdump.txt"
    "$KOTLIN_ABI_CHECK" --dexdump-report "${VERIFY_WORK_DIR}/classes2-dexdump.txt"
    if grep -F 'Class descriptor' "${VERIFY_WORK_DIR}/classes2-dexdump.txt" \
      | grep -Fv 'Lcom/smartisanos/sidebar/toparea/music/' >/dev/null; then
      die "classes2.dex contains a class outside the isolated music namespace"
    fi
    for descriptor in \
      'Lcom/smartisanos/sidebar/toparea/music/SidebarMusicView;' \
      'Lcom/smartisanos/sidebar/toparea/music/SmartisanMusicBridge;' \
      'Lcom/smartisanos/sidebar/toparea/music/core/MusicPoliciesKt;' \
      'Lcom/smartisanos/sidebar/toparea/music/core/LrcParserKt;'
    do
      grep -Fq "Class descriptor  : '${descriptor}'" "${VERIFY_WORK_DIR}/classes2-dexdump.txt" \
        || die "missing top-music class: ${descriptor}"
    done
    echo "kotlin_callable_reference_abi=ok"
    echo "top_music_namespace_and_core=ok"
  elif [ "$APK_DELTA_MODE" = "musicplayer-full-resource-tree-runtime" ]; then
    classes2_dex="${VERIFY_WORK_DIR}/classes2.dex"
    unzip -p "$embedded_apk" classes2.dex > "$classes2_dex"
    require_hash "$classes2_dex" "$CLASSES2_DEX_SHA256"
    "$DEXDUMP" -d "$classes2_dex" > "${VERIFY_WORK_DIR}/classes2-dexdump.txt"
    if grep -F 'Class descriptor' "${VERIFY_WORK_DIR}/classes2-dexdump.txt" \
      | grep -Fv 'Lcom/smartisanos/music/darkmode/' >/dev/null; then
      die "MusicPlayer classes2.dex contains a class outside the isolated dark-mode namespace"
    fi
    for descriptor in \
      'Lcom/smartisanos/music/darkmode/MusicNightAdapter$ApplyRunnable;' \
      'Lcom/smartisanos/music/darkmode/MusicNightAdapter;' \
      'Lcom/smartisanos/music/darkmode/NightFrameLayout;' \
      'Lcom/smartisanos/music/darkmode/NightLinearLayout;' \
      'Lcom/smartisanos/music/darkmode/NightProbeView;' \
      'Lcom/smartisanos/music/darkmode/NightRelativeLayout;' \
      'Lcom/smartisanos/music/darkmode/NightRolePolicy;' \
      'Lcom/smartisanos/music/darkmode/NightScrollView;'
    do
      grep -Fq "Class descriptor  : '${descriptor}'" "${VERIFY_WORK_DIR}/classes2-dexdump.txt" \
        || die "missing MusicPlayer dark-mode runtime class: ${descriptor}"
    done
    ! grep -aFq 'Lkotlin/' "$classes2_dex" \
      || die "MusicPlayer dark-mode runtime unexpectedly references Kotlin"
    echo "musicplayer_runtime_namespace_and_classes=ok"
  fi
  if [ "$VERIFY_REBUILT_COMPONENTS" = "1" ]; then
  required_classes=(
    'Lcom/smartisanos/sidebar/SidebarApplication;'
    'Lcom/smartisanos/sidebar/SidebarService;'
    'Lcom/smartisanos/sidebar/SidebarBackupAgent;'
    'Lcom/smartisanos/sidebar/DictionaryReceiver;'
    'Lcom/smartisanos/sidebar/comm/BootCompleteReceiver;'
    'Lcom/smartisanos/sidebar/comm/DingDingReceiver;'
    'Lcom/smartisanos/sidebar/toparea/receiver/ShortcutReceiver;'
    'Lcom/smartisanos/sidebar/toparea/receiver/SyncDataReceiver;'
    'Lcom/smartisanos/sidebar/toparea/receiver/PickedContactReceiver;'
    'Lcom/smartisanos/sidebar/toparea/receiver/FlightNumQueryResultReceiver;'
    'Lcom/smartisanos/sidebar/toparea/receiver/KeyguardReceiver;'
    'Lcom/smartisanos/sidebar/toparea/widget/receiver/MmsCardDataReceiver;'
    'Lcom/smartisanos/sidebar/storage/SidebarCallProvider;'
    'Lcom/smartisanos/sidebar/storage/db/SidebarSyncProvider;'
    'Lcom/smartisanos/sidebar/storage/db/IdeaPillsSyncProvider;'
    'Lcom/smartisanos/sidebar/storage/ForceTouchProvider;'
    'Lcom/smartisanos/sidebar/revone/ClipBordActivity;'
    'Lcom/smartisanos/sidebar/setting/SettingActivity;'
    'Lcom/smartisanos/sidebar/setting/RevOneSettingActivity;'
    'Lcom/smartisanos/sidebar/setting/AddContactActivity;'
    'Lcom/smartisanos/sidebar/setting/AddApplicationActivity;'
    'Lcom/smartisanos/sidebar/setting/AddResolveInfoGroupActivtiy;'
    'Lcom/smartisanos/sidebar/setting/ToolsSwitchActivity;'
    'Lcom/smartisanos/sidebar/setting/SectorItemSettingActivity;'
    'Lcom/smartisanos/sidebar/setting/ThumbTriggerAreaOptionsActivity;'
    'Lcom/smartisanos/sidebar/revone/sticky/RecentFileStickyActivity;'
    'Lcom/smartisanos/sidebar/revone/sticky/RecentPhotoStickyActivity;'
    'Lcom/smartisanos/sidebar/revone/sticky/ClipboardStickyActivity;'
    'Lcom/smartisanos/sidebar/revone/sticky/QuickSnippetStickActivity;'
    'Landroid/support/v4/app/CoreComponentFactory;'
    'Lcom/squareup/leakcanary/internal/DisplayLeakActivity;'
  )
  for descriptor in "${required_classes[@]}"; do
    grep -Fq "Class descriptor  : '${descriptor}'" "${VERIFY_WORK_DIR}/dexdump.txt" \
      || die "missing manifest component class: ${descriptor}"
  done
  for descriptor in \
    'Lsmartisanos/view/ActivityStackView;' \
    'Lsmartisanos/api/WindowManagerSmt;' \
    'Lsmartisanos/api/LayoutParamsSmt;' \
    'Landroid/view/WindowManagerGlobal;' \
    'Landroid/view/FooDisplayResultInfo;' \
    'Lcom/android/internal/sidebar/ISidebar;' \
    'Lcom/android/internal/sidebar/ISidebarService;' \
    'Lcom/android/internal/sidebar/ILauncher;'
  do
    ! grep -Fq "Class descriptor  : '${descriptor}'" "${VERIFY_WORK_DIR}/dexdump.txt" \
      || die "compile-only OEM stub leaked into production dex: ${descriptor}"
  done
  for reference in \
    'Lsmartisanos/view/ActivityStackView;' \
    'Lsmartisanos/api/WindowManagerSmt;' \
    'Landroid/view/WindowManagerGlobal;' \
    'Landroid/view/FooDisplayResultInfo;' \
    'Lcom/android/internal/sidebar/ISidebarService;'
  do
    grep -aFq "$reference" "$classes_dex" || die "missing OEM runtime reference: ${reference}"
  done
  if [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_1" ] || \
    [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_2" ] || \
    [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_3" ] || \
    [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_4" ] || \
    [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_5" ]; then
    for compatibility_marker in \
      'enabled_accessibility_services' \
      'AccessibilityServicesChanged' \
      'FrameworkRegistrationPolicy'
    do
      grep -aFq "$compatibility_marker" "$classes_dex" \
        || die "missing Sidebar .1 compatibility marker: ${compatibility_marker}"
    done
    echo "accessibility_observer_and_registration_retry=ok"
  fi
  if [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_2" ] || \
    [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_3" ] || \
    [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_4" ] || \
    [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_5" ]; then
    for interaction_marker in \
      'SidebarAppStripOrder' \
      'REJECT_LIMIT'
    do
      grep -aFq "$interaction_marker" "$classes_dex" \
        || die "missing Sidebar .2 interaction marker: ${interaction_marker}"
    done
    echo "app_strip_reorder_and_selection_limit=ok"
  fi
  if [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_3" ] || \
    [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_4" ] || \
    [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_5" ]; then
    visual_history_marker="recent_history_icon"
    if [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_5" ]; then
      visual_history_marker="onestep_history_normal"
    fi
    for visual_marker in \
      'sidebar_topview_bottom_bg' \
      'task_view_bg' \
      "$visual_history_marker"
    do
      grep -aFq "$visual_marker" "$classes_dex" \
        || die "missing Sidebar .3 visual-restoration marker: ${visual_marker}"
    done
    echo "stock_visual_shell_geometry_and_assets=ok"
  fi
  if [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_4" ] || \
    [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_5" ]; then
    for visual_contract_marker in \
      'side_area_item_width' \
      'side_area_item_height' \
      'task_view_item_margin'
    do
      grep -aFq "$visual_contract_marker" "$classes_dex" \
        || die "missing Sidebar .4 visual-contract marker: ${visual_contract_marker}"
    done
    echo "black_background_padding_and_oem_task_geometry=ok"
  fi
  if [ "$RESULT_TAG" = "SIDEBAR_KOTLIN_REWRITE_5" ]; then
    for restored_tool_marker in \
      'pin_current_task' \
      'tnt_translate_mode' \
      'showFooDisplay' \
      'FooResultDisplay' \
      'onestep_history_down' \
      'onestep_dict_entry_down'
    do
      grep -aFq "$restored_tool_marker" "$classes_dex" \
        || die "missing Sidebar .5 restored-tool marker: ${restored_tool_marker}"
    done
    echo "stock_icon_frame_gap_and_three_tool_contracts=ok"
  fi
  echo "manifest_components_and_oem_abi=ok"
  else
    if [ "$APK_DELTA_MODE" = "top-music" ] || [ "$APK_DELTA_MODE" = "top-music-update" ]; then
      echo "oem_manifest_classes_components_and_app_strip_preserved=ok"
    elif [ "$APK_DELTA_MODE" = "musicplayer-full-resource-tree-runtime" ]; then
      echo "musicplayer_manifest_primary_dex_and_runtime_scope_preserved=ok"
    elif [ "$APK_DELTA_MODE" = "musicplayer-night-resources" ] || \
      [ "$APK_DELTA_MODE" = "musicplayer-full-resource-tree" ]; then
      echo "musicplayer_manifest_and_dex_preserved=ok"
    else
      echo "stock_oem_carrier_exact=ok"
    fi
  fi

  echo "## logical partition metadata and sparse extent hashes"
  dump_sparse_prefix "$SUPER_SPARSE" "$PREFIX_RAW"
  "$LPDUMP" -s 0 "$PREFIX_RAW" > "${VERIFY_WORK_DIR}/lpdump-slot0.txt"
  "$LPDUMP" -s 1 "$PREFIX_RAW" > "${VERIFY_WORK_DIR}/lpdump-slot1.txt"
  grep -q 'Metadata version: 10.0' "${VERIFY_WORK_DIR}/lpdump-slot1.txt" || die "metadata version changed"
  grep -q 'Metadata max size: 65536 bytes' "${VERIFY_WORK_DIR}/lpdump-slot1.txt" || die "metadata max size changed"
  grep -q 'Metadata slot count: 3' "${VERIFY_WORK_DIR}/lpdump-slot1.txt" || die "metadata slot count changed"
  [ "$(grep -c 'Maximum size: 5364514816 bytes' "${VERIFY_WORK_DIR}/lpdump-slot1.txt")" -eq 2 ] \
    || die "dynamic group limits changed"
  verify_sparse_extent system_a 2048 5961552 ed8dc9ba6a704f5cd9eb9fa812dbcfce860a219fe2d6c47404f06cd575a32108
  verify_sparse_extent product_a 5963776 499640 582138953c49dd7600e62c892ea238821aa9a81e96909c64746efee424a93a00
  verify_sparse_extent vendor_a 6463488 1839392 bd9be6dc075740e3e5ec214a617fddb54763d330a4ece3f3987c73e2097e344d
  verify_sparse_extent odm_a 8304640 1792 20103d3dde8c2085fc3d85b35f933bf0699371ae60a4e288b3e6c8ae51a559dd
  system_b_sectors=$((SYSTEM_B_PARTITION_SIZE / 512))
  system_b_growth_sectors=$((system_b_sectors - 6348408))
  [ "$system_b_growth_sectors" -ge 0 ] || die "candidate system_b is smaller than the frozen baseline"
  verify_sparse_extent system_b 8306688 "$system_b_sectors" "$SYSTEM_B_SHA256"
  verify_sparse_extent system_ext_b "$((14655488 + system_b_growth_sectors))" 578352 3f994cb1a7f2e82af007969ce7035e0ded83da90a0bef20f6142ac7e303c4f6a
  verify_sparse_extent product_b "$((15235072 + system_b_growth_sectors))" 334200 21757366972626221c8a1cb2c4492a4edc812f037814c94bebe5e127abc23b57
  verify_sparse_extent vendor_b "$((15570944 + system_b_growth_sectors))" 1696608 f97230d6c810f08008180b9e1a56ec95d51bf7cc63df78ceffec9e2a37dca44f
  verify_sparse_extent odm_b "$((17268736 + system_b_growth_sectors))" 2064 8ffd2ccb8585e8cfb6ea7bcd108057025e33d47da4a5992fdd3ad71eb515474b
  echo "frozen_retained_partitions=ok"
  echo "sparse_system_b_slice=ok"
  echo "raw_super_status=not_materialized_space_bounded"

  echo "result=PASS_OFFLINE_IMAGE_${RESULT_TAG}"
} 2>&1 | tee "$REPORT"

echo "Offline verify report: ${REPORT}"
echo "Flash gate: exact user confirmation remains required."
