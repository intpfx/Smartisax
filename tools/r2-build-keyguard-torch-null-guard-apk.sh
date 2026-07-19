#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JAVA_BIN="${JAVA_BIN:-/opt/homebrew/opt/openjdk/bin/java}"
APKTOOL="${APKTOOL:-${ROOT_DIR}/third_party/apktool/apktool_3.0.2.jar}"
PYTHON_BIN="${PYTHON_BIN:-python3}"
VERIFIER="${VERIFIER:-${ROOT_DIR}/tools/r2-verify-keyguard-torch-null-guard-apk.sh}"

BASE_APK="${BASE_APK:-${ROOT_DIR}/hard-rom/build/apk/KeyguardSmartisan-noop-on-agent016.apk}"
BASE_APK_SHA256="4344149d3bd89e298336adfcbe0b8d8b4ca978064612eaeae82abd58e12a8803"
OUT_DIR="${ROOT_DIR}/hard-rom/build/apk"
OUT_APK="${OUT_DIR}/KeyguardSmartisan-torch-observer-null-guard.apk"
MANIFEST="${OUT_DIR}/KeyguardSmartisan-torch-observer-null-guard.SHA256SUMS.txt"
WORK_DIR="${ROOT_DIR}/hard-rom/work/v0.kg2-torch-observer-null-guard/build-apk"
DECODED_DIR="${WORK_DIR}/decoded"
REBUILT_UNSIGNED="${WORK_DIR}/KeyguardSmartisan-torch-observer-null-guard-rebuilt-unsigned.apk"
TARGET_SMALI='smali_classes2/com/smartisanos/keyguard/KeyguardViewManager$4.smali'

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-build-keyguard-torch-null-guard-apk.sh

Offline-only builder for the Keyguard torch observer null guard. It starts
from the live-accepted no-op APK shell and changes only classes2.dex. The only
decoded smali change is an if-eqz guard before KeyguardHostView.setTorchState()
inside KeyguardViewManager$4.onChange().
USAGE
}

die() { echo "error: $*" >&2; exit 1; }
need_file() { [ -f "$1" ] || die "missing file: $1"; }
need_executable() { [ -x "$1" ] || die "missing executable: $1"; }
need_command() { command -v "$1" >/dev/null 2>&1 || die "missing command: $1"; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }

case "${1:-}" in
  "") ;;
  -h|--help|help) usage; exit 0 ;;
  *) usage >&2; exit 2 ;;
esac

need_file "$BASE_APK"
need_file "$APKTOOL"
need_executable "$JAVA_BIN"
need_command "$PYTHON_BIN"
need_executable "$VERIFIER"
need_command unzip
need_command zip
[ "$(sha256_one "$BASE_APK")" = "$BASE_APK_SHA256" ] \
  || die "live-accepted no-op APK hash mismatch"

rm -rf "$WORK_DIR"
mkdir -p "$WORK_DIR" "$OUT_DIR"
rm -f "$OUT_APK" "$MANIFEST"

"$JAVA_BIN" -jar "$APKTOOL" d -r -f -o "$DECODED_DIR" "$BASE_APK" >/dev/null
need_file "${DECODED_DIR}/${TARGET_SMALI}"

"$PYTHON_BIN" - "${DECODED_DIR}/${TARGET_SMALI}" <<'PY'
from __future__ import annotations

import sys
from pathlib import Path

path = Path(sys.argv[1])
text = path.read_text(encoding="utf-8")
old = """    .line 458
    iget-object v0, p0, Lcom/smartisanos/keyguard/KeyguardViewManager$4;->this$0:Lcom/smartisanos/keyguard/KeyguardViewManager;

    invoke-static {v0}, Lcom/smartisanos/keyguard/KeyguardViewManager;->access$900(Lcom/smartisanos/keyguard/KeyguardViewManager;)Landroid/content/Context;

    move-result-object v0

    invoke-virtual {v0}, Landroid/content/Context;->getContentResolver()Landroid/content/ContentResolver;

    move-result-object v0

    .line 459
    invoke-static {}, Lsmartisanos/api/SettingsSmt;->get_TORCH_STATE()Ljava/lang/String;

    move-result-object v1

    .line 458
    const/4 v2, 0x0

    invoke-static {v0, v1, v2}, Landroid/provider/Settings$System;->getInt(Landroid/content/ContentResolver;Ljava/lang/String;I)I

    move-result v0

    if-eqz v0, :cond_0

    const/4 v2, 0x1

    :cond_0
    move v0, v2

    .line 460
    .local v0, "isTorchOn":Z
    iget-object v1, p0, Lcom/smartisanos/keyguard/KeyguardViewManager$4;->this$0:Lcom/smartisanos/keyguard/KeyguardViewManager;

    invoke-static {v1}, Lcom/smartisanos/keyguard/KeyguardViewManager;->access$200(Lcom/smartisanos/keyguard/KeyguardViewManager;)Lcom/smartisanos/keyguard/KeyguardHostView;

    move-result-object v1

    invoke-virtual {v1, v0}, Lcom/smartisanos/keyguard/KeyguardHostView;->setTorchState(Z)V

    .line 461
    return-void
"""
new = """    .line 458
    iget-object v2, p0, Lcom/smartisanos/keyguard/KeyguardViewManager$4;->this$0:Lcom/smartisanos/keyguard/KeyguardViewManager;

    invoke-static {v2}, Lcom/smartisanos/keyguard/KeyguardViewManager;->access$900(Lcom/smartisanos/keyguard/KeyguardViewManager;)Landroid/content/Context;

    move-result-object v0

    invoke-virtual {v0}, Landroid/content/Context;->getContentResolver()Landroid/content/ContentResolver;

    move-result-object v0

    .line 459
    invoke-static {}, Lsmartisanos/api/SettingsSmt;->get_TORCH_STATE()Ljava/lang/String;

    move-result-object v1

    .line 458
    const/4 p1, 0x0

    invoke-static {v0, v1, p1}, Landroid/provider/Settings$System;->getInt(Landroid/content/ContentResolver;Ljava/lang/String;I)I

    move-result v0

    if-eqz v0, :cond_0

    const/4 p1, 0x1

    :cond_0
    move v0, p1

    .line 460
    .local v0, "isTorchOn":Z
    invoke-static {v2}, Lcom/smartisanos/keyguard/KeyguardViewManager;->access$200(Lcom/smartisanos/keyguard/KeyguardViewManager;)Lcom/smartisanos/keyguard/KeyguardHostView;

    move-result-object v1

    if-eqz v1, :cond_1

    invoke-virtual {v1, v0}, Lcom/smartisanos/keyguard/KeyguardHostView;->setTorchState(Z)V

    :cond_1
    .line 461
    return-void
"""
if text.count(old) != 1:
    raise SystemExit("target Keyguard torch callsite shape changed")
patched = text.replace(old, new, 1)
if patched.count("if-eqz v1, :cond_1") != 1:
    raise SystemExit("null guard insertion count mismatch")
path.write_text(patched, encoding="utf-8")
print("patched=KeyguardViewManager$4.onChange null guard")
PY

"$JAVA_BIN" -jar "$APKTOOL" b -o "$REBUILT_UNSIGNED" "$DECODED_DIR" >/dev/null
unzip -p "$BASE_APK" classes2.dex > "${WORK_DIR}/classes2-base.dex"
unzip -p "$REBUILT_UNSIGNED" classes2.dex > "${WORK_DIR}/classes2-rebuilt.dex"
need_file "${WORK_DIR}/classes2-base.dex"
need_file "${WORK_DIR}/classes2-rebuilt.dex"

"$PYTHON_BIN" - \
  "${WORK_DIR}/classes2-base.dex" \
  "${WORK_DIR}/classes2-rebuilt.dex" \
  "${WORK_DIR}/classes2-patched.dex" <<'PY'
from __future__ import annotations

import hashlib
import struct
import sys
import zlib
from pathlib import Path

TARGET_CLASS = "Lcom/smartisanos/keyguard/KeyguardViewManager$4;"
TARGET_METHOD = "onChange"
TARGET_PROTO = "(Z)V"


def uleb(data: bytes | bytearray, offset: int) -> tuple[int, int]:
    value = 0
    shift = 0
    while True:
        byte = data[offset]
        offset += 1
        value |= (byte & 0x7F) << shift
        if byte < 0x80:
            return value, offset
        shift += 7


def dex_tables(data: bytes | bytearray):
    string_count, string_off = struct.unpack_from("<II", data, 0x38)
    type_count, type_off = struct.unpack_from("<II", data, 0x40)
    proto_count, proto_off = struct.unpack_from("<II", data, 0x48)
    method_count, method_off = struct.unpack_from("<II", data, 0x58)
    class_count, class_off = struct.unpack_from("<II", data, 0x60)

    strings = []
    for index in range(string_count):
        value_off = struct.unpack_from("<I", data, string_off + index * 4)[0]
        _, cursor = uleb(data, value_off)
        end = data.index(0, cursor)
        strings.append(bytes(data[cursor:end]).decode("utf-8", errors="replace"))
    types = [strings[struct.unpack_from("<I", data, type_off + i * 4)[0]] for i in range(type_count)]

    def proto_descriptor(index: int) -> str:
        _, return_type_idx, parameters_off = struct.unpack_from("<III", data, proto_off + index * 12)
        params = []
        if parameters_off:
            size = struct.unpack_from("<I", data, parameters_off)[0]
            params = [types[struct.unpack_from("<H", data, parameters_off + 4 + i * 2)[0]] for i in range(size)]
        return "(" + "".join(params) + ")" + types[return_type_idx]

    methods = []
    for index in range(method_count):
        class_idx, proto_idx, name_idx = struct.unpack_from("<HHI", data, method_off + index * 8)
        methods.append((types[class_idx], strings[name_idx], proto_descriptor(proto_idx)))
    classes = []
    for index in range(class_count):
        class_idx = struct.unpack_from("<I", data, class_off + index * 32)[0]
        class_data_off = struct.unpack_from("<I", data, class_off + index * 32 + 24)[0]
        classes.append((types[class_idx], class_data_off))
    return methods, classes


def target_code_off(data: bytes | bytearray) -> int:
    methods, classes = dex_tables(data)
    class_data_off = next(off for name, off in classes if name == TARGET_CLASS)
    counts = []
    cursor = class_data_off
    for _ in range(4):
        value, cursor = uleb(data, cursor)
        counts.append(value)
    static_fields, instance_fields, direct_methods, virtual_methods = counts
    for _ in range(static_fields + instance_fields):
        _, cursor = uleb(data, cursor)
        _, cursor = uleb(data, cursor)
    for method_total in (direct_methods, virtual_methods):
        method_idx = 0
        for _ in range(method_total):
            diff, cursor = uleb(data, cursor)
            method_idx += diff
            _, cursor = uleb(data, cursor)
            code_off, cursor = uleb(data, cursor)
            if methods[method_idx] == (TARGET_CLASS, TARGET_METHOD, TARGET_PROTO):
                return code_off
    raise SystemExit("target method code item not found")


base = bytearray(Path(sys.argv[1]).read_bytes())
rebuilt = Path(sys.argv[2]).read_bytes()
base_off = target_code_off(base)
rebuilt_off = target_code_off(rebuilt)
base_header = struct.unpack_from("<HHHHII", base, base_off)
rebuilt_header = struct.unpack_from("<HHHHII", rebuilt, rebuilt_off)
if base_header[:4] != rebuilt_header[:4]:
    raise SystemExit(f"target code header shape changed: {base_header[:4]} != {rebuilt_header[:4]}")
base_units = base_header[5]
rebuilt_units = rebuilt_header[5]
if base_units != rebuilt_units:
    raise SystemExit(f"target instruction size changed: {base_units} != {rebuilt_units}")
size = base_units * 2
base_start = base_off + 16
rebuilt_start = rebuilt_off + 16
new_insns = rebuilt[rebuilt_start:rebuilt_start + size]
if base[base_start:base_start + size] == new_insns:
    raise SystemExit("target instructions did not change")
base[base_start:base_start + size] = new_insns

base[12:32] = hashlib.sha1(base[32:]).digest()
struct.pack_into("<I", base, 8, zlib.adler32(base[12:]) & 0xFFFFFFFF)
Path(sys.argv[3]).write_bytes(base)
print(f"target_code_off={base_off}")
print(f"target_insns_size={base_units}")
print("dex_patch=target instruction bytes plus header signature/checksum only")
PY

"$PYTHON_BIN" - "$BASE_APK" "${WORK_DIR}/classes2-patched.dex" "$OUT_APK" <<'PY'
from __future__ import annotations

import binascii
import shutil
import struct
import sys
import zipfile
from pathlib import Path

base = Path(sys.argv[1])
dex = Path(sys.argv[2]).read_bytes()
out = Path(sys.argv[3])
shutil.copyfile(base, out)

with zipfile.ZipFile(base) as zf:
    info = zf.getinfo("classes2.dex")
    start_dir = zf.start_dir
if info.compress_type != zipfile.ZIP_STORED:
    raise SystemExit("classes2.dex is not STORED")
if len(dex) != info.file_size or info.compress_size != info.file_size:
    raise SystemExit("patched classes2.dex size differs from base")

data = bytearray(out.read_bytes())
local = info.header_offset
if data[local:local + 4] != b"PK\x03\x04":
    raise SystemExit("classes2 local header missing")
name_len, extra_len = struct.unpack_from("<HH", data, local + 26)
name = bytes(data[local + 30:local + 30 + name_len])
if name != b"classes2.dex":
    raise SystemExit(f"unexpected local entry name: {name!r}")
payload = local + 30 + name_len + extra_len
data[payload:payload + len(dex)] = dex
crc = binascii.crc32(dex) & 0xFFFFFFFF
struct.pack_into("<I", data, local + 14, crc)

cursor = start_dir
central_found = False
while data[cursor:cursor + 4] == b"PK\x01\x02":
    central_name_len, central_extra_len, comment_len = struct.unpack_from("<HHH", data, cursor + 28)
    central_name = bytes(data[cursor + 46:cursor + 46 + central_name_len])
    local_off = struct.unpack_from("<I", data, cursor + 42)[0]
    if central_name == b"classes2.dex":
        if local_off != local:
            raise SystemExit("classes2 central/local header offset mismatch")
        struct.pack_into("<I", data, cursor + 16, crc)
        central_found = True
    cursor += 46 + central_name_len + central_extra_len + comment_len
if not central_found:
    raise SystemExit("classes2 central directory entry missing")

out.write_bytes(data)
with zipfile.ZipFile(out) as zf:
    if zf.read("classes2.dex") != dex:
        raise SystemExit("in-place APK classes2 payload mismatch")
print(f"classes2_data_offset={payload}")
print(f"classes2_crc32={crc:08x}")
print("apk_patch=in-place STORED payload plus local/central CRC only")
PY

rebuilt_dex_hash="$(shasum -a 256 "${WORK_DIR}/classes2-rebuilt.dex" | awk '{print $1}')"
output_dex_hash="$(unzip -p "$OUT_APK" classes2.dex | shasum -a 256 | awk '{print $1}')"
[ "$(stat -f %z "${WORK_DIR}/classes2-base.dex")" = "$(stat -f %z "${WORK_DIR}/classes2-patched.dex")" ] \
  || die "binary-patched classes2.dex size changed"

"$VERIFIER" >/dev/null

output_hash="$(sha256_one "$OUT_APK")"
output_size="$(stat -f %z "$OUT_APK" 2>/dev/null || stat -c %s "$OUT_APK")"
base_size="$(stat -f %z "$BASE_APK" 2>/dev/null || stat -c %s "$BASE_APK")"
{
  echo "variant=v0.kg2-torch-observer-null-guard-apk"
  echo "boundary=offline build only; independent exact confirmation required before behavior ROM flash"
  echo "base_apk=${BASE_APK}"
  echo "base_apk_sha256=${BASE_APK_SHA256}"
  echo "patched_apk=${OUT_APK}"
  echo "patched_apk_sha256=${output_hash}"
  echo "base_size=${base_size}"
  echo "patched_size=${output_size}"
  echo "changed_zip_payloads=classes2.dex"
  echo 'changed_smali=smali_classes2/com/smartisanos/keyguard/KeyguardViewManager$4.smali'
  echo "changed_method=onChange(Z)V"
  echo "patch=if-eqz v1 before KeyguardHostView.setTorchState"
  echo "classes2_dex_sha256=${output_dex_hash}"
  echo "built_at=$(date -u +%Y-%m-%dT%H:%M:%SZ)"
  echo
  shasum -a 256 "$OUT_APK" "$BASE_APK" "$REBUILT_UNSIGNED" "$APKTOOL"
} > "$MANIFEST"

echo "Built: ${OUT_APK}"
echo "Manifest: ${MANIFEST}"
echo "patched_apk_sha256=${output_hash}"
echo "result=PASS_BUILD_KEYGUARD_TORCH_NULL_GUARD_APK"
