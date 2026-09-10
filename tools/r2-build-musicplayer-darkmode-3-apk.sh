#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JAVA_HOME_BIN="${JAVA_HOME_BIN:-/opt/homebrew/opt/openjdk/bin}"
JAVAC_BIN="${JAVAC_BIN:-${JAVA_HOME_BIN}/javac}"
JAR_BIN="${JAR_BIN:-${JAVA_HOME_BIN}/jar}"
D8_BIN="${D8_BIN:-${ROOT_DIR}/third_party/android-sdk/build-tools/35.0.1/d8}"
ANDROID_JAR="${ANDROID_JAR:-${ROOT_DIR}/third_party/android-sdk/platforms/android-35/android.jar}"
V2_PRESERVER="${V2_PRESERVER:-${ROOT_DIR}/tools/r2-apk-preserve-v2-signing-block.py}"
SIGCHECK="${SIGCHECK:-${ROOT_DIR}/tools/r2-apk-signature-boundary-check.sh}"
BASE_BUILDER="${ROOT_DIR}/tools/r2-build-musicplayer-darkmode-apk.sh"
SOURCE_APK="${ROOT_DIR}/hard-rom/inspect/musicplayer-darkmode-apk-only/stock/MusicPlayer.apk"
SOURCE_APK_SHA256="736239dbce69a0eff00633e0b4cbf8b8ab2396dc2037e3f2e91dcc424892a42d"
RUNTIME_SOURCE_DIR="${ROOT_DIR}/apps/MusicPlayerDarkModeRuntime/src"

VARIANT="v0.musicplayer-darkmode.3"
WORK_DIR="${ROOT_DIR}/hard-rom/work/musicplayer-darkmode-3-apk-only"
RESOURCE_SHELL="${WORK_DIR}/musicplayer-darkmode-3-resource-shell.apk"
RAW_APK="${WORK_DIR}/musicplayer-darkmode-3-runtime-stock-shell.apk"
RUNTIME_CLASSES_DIR="${WORK_DIR}/runtime-classes"
RUNTIME_DEX_DIR="${WORK_DIR}/runtime-dex"
RUNTIME_JAR="${WORK_DIR}/musicplayer-darkmode-runtime.jar"
RUNTIME_DEX="${RUNTIME_DEX_DIR}/classes2.dex"
OUT_DIR="${ROOT_DIR}/hard-rom/build/apk"
OUT_APK="${OUT_DIR}/com.smartisanos.music-darkmode.3-v2cert.apk"
REPORT="${OUT_DIR}/com.smartisanos.music-darkmode.3.manifest.tsv"
SIG_REPORT="${OUT_DIR}/com.smartisanos.music-darkmode.3.signature.txt"

die() { echo "error: $*" >&2; exit 1; }
need_file() { [ -f "$1" ] || die "missing file: $1"; }
need_dir() { [ -d "$1" ] || die "missing directory: $1"; }
need_executable() { [ -x "$1" ] || die "missing executable: $1"; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }

case "${1:-}" in
  "") ;;
  -h|--help|help)
    echo "Build the APK-only v0.musicplayer-darkmode.3 resource + narrow runtime candidate."
    exit 0
    ;;
  *) die "unexpected argument: $1" ;;
esac

for file in "$SOURCE_APK" "$ANDROID_JAR" "$BASE_BUILDER"; do
  need_file "$file"
done
need_dir "$RUNTIME_SOURCE_DIR"
for executable in "$JAVAC_BIN" "$JAR_BIN" "$D8_BIN" "$V2_PRESERVER" "$SIGCHECK"; do
  need_executable "$executable"
done
[ "$(sha256_one "$SOURCE_APK")" = "$SOURCE_APK_SHA256" ] || die "MusicPlayer carrier hash mismatch"

mkdir -p "$WORK_DIR" "$OUT_DIR"
rm -rf "$RUNTIME_CLASSES_DIR" "$RUNTIME_DEX_DIR"
rm -f "$RESOURCE_SHELL" "$RAW_APK" "$RUNTIME_JAR" "$OUT_APK" "$REPORT" "$SIG_REPORT"

echo "Building the .3 night resource closure from the pinned stock carrier..."
VARIANT="$VARIANT" \
WORK_DIR="$WORK_DIR" \
RESOURCE_MERGE_MODE="full-resource-tree" \
RESOURCE_PROFILE="musicplayer-darkmode.3" \
OUT_APK="$RESOURCE_SHELL" \
REPORT="${WORK_DIR}/resource-shell.manifest.tsv" \
SIG_REPORT="${WORK_DIR}/resource-shell.signature.txt" \
"$BASE_BUILDER"

echo "Compiling the narrow night runtime into an isolated secondary DEX..."
mkdir -p "$RUNTIME_CLASSES_DIR" "$RUNTIME_DEX_DIR"
runtime_sources=()
while IFS= read -r -d '' source; do
  runtime_sources+=("$source")
done < <(find "$RUNTIME_SOURCE_DIR" -type f -name '*.java' -print0 | sort -z)
[ "${#runtime_sources[@]}" -gt 0 ] || die "no runtime Java sources found"
"$JAVAC_BIN" --release 8 -encoding UTF-8 -classpath "$ANDROID_JAR" \
  -d "$RUNTIME_CLASSES_DIR" "${runtime_sources[@]}"
"$JAR_BIN" cf "$RUNTIME_JAR" -C "$RUNTIME_CLASSES_DIR" .
"$D8_BIN" --min-api 24 --output "$RUNTIME_DEX_DIR" "$RUNTIME_JAR"
need_file "${RUNTIME_DEX_DIR}/classes.dex"
mv "${RUNTIME_DEX_DIR}/classes.dex" "$RUNTIME_DEX"

echo "Adding only classes2.dex to the verified .3 resource shell..."
python3 - "$RESOURCE_SHELL" "$RUNTIME_DEX" "$RAW_APK" <<'PY'
from __future__ import annotations

import sys
import zipfile
from pathlib import Path

resource_shell, runtime_dex, output = map(Path, sys.argv[1:])
with zipfile.ZipFile(resource_shell) as source:
    names = {info.filename for info in source.infolist() if not info.is_dir()}
    if "classes2.dex" in names:
        raise SystemExit("resource shell unexpectedly already contains classes2.dex")
    with zipfile.ZipFile(output, "w") as target:
        for info in source.infolist():
            if not info.is_dir():
                target.writestr(info, source.read(info.filename))
        runtime_info = zipfile.ZipInfo("classes2.dex", (2009, 1, 1, 0, 0, 0))
        runtime_info.compress_type = zipfile.ZIP_DEFLATED
        runtime_info.create_system = 3
        runtime_info.external_attr = 0o100644 << 16
        target.writestr(runtime_info, runtime_dex.read_bytes())
PY

python3 "$V2_PRESERVER" --stock "$SOURCE_APK" --edited "$RAW_APK" --out "$OUT_APK" >/dev/null
unzip -t "$OUT_APK" >/dev/null

python3 - "$SOURCE_APK" "$RESOURCE_SHELL" "$RUNTIME_DEX" "$OUT_APK" <<'PY'
from __future__ import annotations

import struct
import sys
import zipfile
from pathlib import Path

stock_path, shell_path, dex_path, candidate_path = map(Path, sys.argv[1:])


def entries(path: Path) -> tuple[dict[str, bytes], dict[str, int]]:
    with zipfile.ZipFile(path) as archive:
        return (
            {info.filename: archive.read(info.filename) for info in archive.infolist() if not info.is_dir()},
            {info.filename: info.compress_type for info in archive.infolist() if not info.is_dir()},
        )


def signing_block(path: Path) -> bytes:
    data = path.read_bytes()
    eocd = data.rfind(b"PK\x05\x06")
    if eocd < 0:
        raise SystemExit(f"EOCD missing: {path}")
    cd_offset = struct.unpack_from("<I", data, eocd + 16)[0]
    magic = b"APK Sig Block 42"
    if data[cd_offset - len(magic):cd_offset] != magic:
        raise SystemExit(f"APK signing block missing: {path}")
    size = struct.unpack_from("<Q", data, cd_offset - len(magic) - 8)[0]
    return data[cd_offset - size - 8:cd_offset]


stock, _ = entries(stock_path)
shell, _ = entries(shell_path)
candidate, modes = entries(candidate_path)
if set(candidate) != set(shell) | {"classes2.dex"}:
    raise SystemExit("final member set differs from resource shell plus classes2.dex")
for name, contents in shell.items():
    if candidate[name] != contents:
        raise SystemExit(f"resource-shell member changed during runtime injection: {name}")
if candidate["classes2.dex"] != dex_path.read_bytes():
    raise SystemExit("classes2.dex payload mismatch")
if modes["classes2.dex"] != zipfile.ZIP_DEFLATED:
    raise SystemExit("classes2.dex should be deflated to avoid uncompressed alignment ambiguity")
for invariant in ("AndroidManifest.xml", "classes.dex"):
    if candidate[invariant] != stock[invariant]:
        raise SystemExit(f"stock invariant changed: {invariant}")
if signing_block(stock_path) != signing_block(candidate_path):
    raise SystemExit("copied APK v2 block differs from stock")
print("primary_dex_and_manifest=byte-identical")
print("runtime_dex_scope=classes2.dex-only")
print("v2_signing_block=byte-identical")
PY

"$SIGCHECK" "$OUT_APK" > "$SIG_REPORT" || true
grep -q '^apk_sig_block_magic=present$' "$SIG_REPORT" || die "copied APK Sig Block 42 is missing"

{
  printf 'variant\t%s\n' "$VARIANT"
  printf 'source_apk\t%s\t%s\n' "$SOURCE_APK_SHA256" "$SOURCE_APK"
  printf 'output_apk\t%s\t%s\n' "$(sha256_one "$OUT_APK")" "$OUT_APK"
  printf 'resource_report\t%s\t%s\n' "$(sha256_one "${WORK_DIR}/resource-report.json")" "${WORK_DIR}/resource-report.json"
  printf 'runtime_dex\t%s\t%s\n' "$(sha256_one "$RUNTIME_DEX")" "$RUNTIME_DEX"
  printf 'resource_scope\tresources.arsc plus complete rebuilt res/* tree\n'
  printf 'dex_scope\tstock classes.dex byte-identical; one new classes2.dex containing only the night adapter\n'
  printf 'unchanged_members\tAndroidManifest.xml,classes.dex,assets/*,lib/*,all stock non-resource carrier members\n'
  printf 'signature_carrier\tstock APK v2 block copied byte-identically; payload signature intentionally invalid\n'
  printf 'scope\tplaying queue shared color plus night-only TitleBar/List/Switch/Tips runtime adaptation\n'
  printf 'known_residuals\tSmartisan TabSwitcher/BottomBar, keyboard, code-hardcoded Radio/Search/PlaybackSeekBar colors, and untargeted legacy rasters\n'
  printf 'sparse_image\tnot-built-local-image-cap-preserved\n'
  printf 'flash_gate\toffline-only; ROM build and flash require separate authorization\n'
} > "$REPORT"

cat "$REPORT"
echo "Signature report: ${SIG_REPORT}"
echo "APK-only MusicPlayer .3 built; no ROM image or device mutation was performed."
