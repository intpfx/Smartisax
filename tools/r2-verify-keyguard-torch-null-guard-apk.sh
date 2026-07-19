#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JAVA_BIN="${JAVA_BIN:-/opt/homebrew/opt/openjdk/bin/java}"
APKTOOL="${APKTOOL:-${ROOT_DIR}/third_party/apktool/apktool_3.0.2.jar}"
AAPT="${AAPT:-${HOME}/Library/Android/sdk/build-tools/36.0.0/aapt}"
SIGCHECK="${SIGCHECK:-${ROOT_DIR}/tools/r2-apk-signature-boundary-check.sh}"
KEYTOOL="${KEYTOOL:-/opt/homebrew/opt/openjdk/bin/keytool}"
PYTHON_BIN="${PYTHON_BIN:-python3}"

BASE_APK="${BASE_APK:-${ROOT_DIR}/hard-rom/build/apk/KeyguardSmartisan-noop-on-agent016.apk}"
PATCHED_APK="${PATCHED_APK:-${ROOT_DIR}/hard-rom/build/apk/KeyguardSmartisan-torch-observer-null-guard.apk}"
INSPECT_DIR="${INSPECT_DIR:-${ROOT_DIR}/hard-rom/inspect/v0.kg2-torch-observer-null-guard}"
EXPECTED_BASE_SHA256="4344149d3bd89e298336adfcbe0b8d8b4ca978064612eaeae82abd58e12a8803"
EXPECTED_PATCHED_SHA256="${EXPECTED_PATCHED_SHA256:-}"
SMARTISAN_CERT_SHA256="99:CB:9A:0E:CE:39:C4:30:1E:22:15:0E:5D:72:38:EE:9B:40:73:04:20:54:C6:0B:AA:FD:68:F3:A7:C5:75:74"
TARGET_REL='smali_classes2/com/smartisanos/keyguard/KeyguardViewManager$4.smali'

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-verify-keyguard-torch-null-guard-apk.sh

Offline integration verifier for the Keyguard torch-observer behavior APK.
It requires the no-op/live-accepted APK shell as the base, requires exactly
classes2.dex to change at ZIP-payload level, and proves the only decoded smali
change is an if-eqz guard before KeyguardHostView.setTorchState().
USAGE
}

die() { echo "error: $*" >&2; exit 1; }
need_file() { [ -f "$1" ] || die "missing file: $1"; }
need_executable() { [ -x "$1" ] || die "missing executable: $1"; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }

case "${1:-}" in
  "") ;;
  -h|--help|help) usage; exit 0 ;;
  *) usage >&2; exit 2 ;;
esac

need_file "$BASE_APK"
need_file "$PATCHED_APK"
need_file "$APKTOOL"
need_executable "$JAVA_BIN"
need_executable "$AAPT"
need_executable "$SIGCHECK"
need_executable "$KEYTOOL"
command -v "$PYTHON_BIN" >/dev/null 2>&1 || die "missing command: ${PYTHON_BIN}"

base_hash="$(sha256_one "$BASE_APK")"
patched_hash="$(sha256_one "$PATCHED_APK")"
[ "$base_hash" = "$EXPECTED_BASE_SHA256" ] \
  || die "accepted no-op base APK hash mismatch: ${base_hash}"
if [ -n "$EXPECTED_PATCHED_SHA256" ]; then
  [ "$patched_hash" = "$EXPECTED_PATCHED_SHA256" ] \
    || die "patched APK hash mismatch: ${patched_hash}"
fi

tmp="$(mktemp -d /tmp/r2-keyguard-torch-null-guard-verify.XXXXXX)"
trap 'rm -rf "$tmp"' EXIT

"$PYTHON_BIN" - "$BASE_APK" "$PATCHED_APK" <<'PY'
from __future__ import annotations

import sys
import zipfile
from pathlib import Path

base = Path(sys.argv[1])
patched = Path(sys.argv[2])
with zipfile.ZipFile(base) as a, zipfile.ZipFile(patched) as b:
    names_a = a.namelist()
    names_b = b.namelist()
    if names_a != names_b:
        raise SystemExit("ZIP entry order/set changed")
    changed = [name for name in names_a if a.read(name) != b.read(name)]
    if changed != ["classes2.dex"]:
        raise SystemExit(f"unexpected changed ZIP payloads: {changed}")
print("changed_zip_payloads=classes2.dex")
PY

unzip -t "$PATCHED_APK" >/dev/null
"$AAPT" dump badging "$BASE_APK" > "${tmp}/base.badging"
"$AAPT" dump badging "$PATCHED_APK" > "${tmp}/patched.badging"
cmp -s "${tmp}/base.badging" "${tmp}/patched.badging" \
  || die "aapt badging changed"
"$AAPT" dump xmltree "$BASE_APK" AndroidManifest.xml > "${tmp}/base.manifest"
"$AAPT" dump xmltree "$PATCHED_APK" AndroidManifest.xml > "${tmp}/patched.manifest"
cmp -s "${tmp}/base.manifest" "${tmp}/patched.manifest" \
  || die "AndroidManifest.xml identity changed"

"$SIGCHECK" "$PATCHED_APK" > "${tmp}/patched.signature"
unzip -p "$PATCHED_APK" META-INF/CERT.RSA > "${tmp}/CERT.RSA"
"$KEYTOOL" -printcert -file "${tmp}/CERT.RSA" > "${tmp}/cert.txt" 2>&1
grep -Fq "$SMARTISAN_CERT_SHA256" "${tmp}/cert.txt" \
  || die "patched APK CERT.RSA is not the original Smartisan certificate"
grep -q '^apk_sig_block_magic=absent$' "${tmp}/patched.signature" \
  || die "patched APK unexpectedly restored v2 signature magic"
if grep -q '^keytool_status=0$' "${tmp}/patched.signature"; then
  die "jarfile certificate scan unexpectedly accepted changed classes2.dex"
fi
grep -q 'digest error for classes2.dex' "${tmp}/patched.signature" \
  || die "keytool signature failure is not limited to classes2.dex"
if grep -q '^jarsigner_status=0$' "${tmp}/patched.signature"; then
  die "patched classes2.dex unexpectedly retained a valid v1/JAR digest"
fi
grep -q 'digest error for classes2.dex' "${tmp}/patched.signature" \
  || die "signature failure is not limited to classes2.dex"

"$JAVA_BIN" -jar "$APKTOOL" d -r -f -o "${tmp}/base" "$BASE_APK" >/dev/null
"$JAVA_BIN" -jar "$APKTOOL" d -r -f -o "${tmp}/patched" "$PATCHED_APK" >/dev/null

"$PYTHON_BIN" - "${tmp}/base" "${tmp}/patched" "$TARGET_REL" <<'PY'
from __future__ import annotations

import sys
from pathlib import Path

base_root = Path(sys.argv[1])
patched_root = Path(sys.argv[2])
target_rel = Path(sys.argv[3])

base_files = {path.relative_to(base_root) for path in base_root.rglob("*.smali")}
patched_files = {path.relative_to(patched_root) for path in patched_root.rglob("*.smali")}
if base_files != patched_files:
    raise SystemExit("decoded smali file set changed")
if target_rel not in base_files:
    raise SystemExit(f"target smali missing from classes2.dex: {target_rel}")

for rel in sorted(base_files - {target_rel}):
    if (base_root / rel).read_bytes() != (patched_root / rel).read_bytes():
        raise SystemExit(f"non-target smali changed: {rel}")

base_text = (base_root / target_rel).read_text(encoding="utf-8")
patched_text = (patched_root / target_rel).read_text(encoding="utf-8")
replacements = [
    (
        """    iget-object v0, p0, Lcom/smartisanos/keyguard/KeyguardViewManager$4;->this$0:Lcom/smartisanos/keyguard/KeyguardViewManager;

    invoke-static {v0}, Lcom/smartisanos/keyguard/KeyguardViewManager;->access$900(Lcom/smartisanos/keyguard/KeyguardViewManager;)Landroid/content/Context;
""",
        """    iget-object v2, p0, Lcom/smartisanos/keyguard/KeyguardViewManager$4;->this$0:Lcom/smartisanos/keyguard/KeyguardViewManager;

    invoke-static {v2}, Lcom/smartisanos/keyguard/KeyguardViewManager;->access$900(Lcom/smartisanos/keyguard/KeyguardViewManager;)Landroid/content/Context;
""",
    ),
    (
        """    const/4 v2, 0x0

    invoke-static {v0, v1, v2}, Landroid/provider/Settings$System;->getInt(Landroid/content/ContentResolver;Ljava/lang/String;I)I
""",
        """    const/4 p1, 0x0

    invoke-static {v0, v1, p1}, Landroid/provider/Settings$System;->getInt(Landroid/content/ContentResolver;Ljava/lang/String;I)I
""",
    ),
    (
        """    const/4 v2, 0x1

    :cond_0
    move v0, v2
""",
        """    const/4 p1, 0x1

    :cond_0
    move v0, p1
""",
    ),
    (
        """    .local v0, "isTorchOn":Z
    iget-object v1, p0, Lcom/smartisanos/keyguard/KeyguardViewManager$4;->this$0:Lcom/smartisanos/keyguard/KeyguardViewManager;

    invoke-static {v1}, Lcom/smartisanos/keyguard/KeyguardViewManager;->access$200(Lcom/smartisanos/keyguard/KeyguardViewManager;)Lcom/smartisanos/keyguard/KeyguardHostView;

    move-result-object v1

    invoke-virtual {v1, v0}, Lcom/smartisanos/keyguard/KeyguardHostView;->setTorchState(Z)V

    .line 461
    return-void
""",
        """    .local v0, "isTorchOn":Z
    invoke-static {v2}, Lcom/smartisanos/keyguard/KeyguardViewManager;->access$200(Lcom/smartisanos/keyguard/KeyguardViewManager;)Lcom/smartisanos/keyguard/KeyguardHostView;

    move-result-object v1

    if-eqz v1, :cond_1

    invoke-virtual {v1, v0}, Lcom/smartisanos/keyguard/KeyguardHostView;->setTorchState(Z)V

    .line 461
    :cond_1
    return-void
""",
    ),
]
expected = base_text
for old, new in replacements:
    if expected.count(old) != 1:
        raise SystemExit("stock target method shape changed")
    expected = expected.replace(old, new, 1)
if patched_text != expected:
    raise SystemExit("target smali differs beyond the same-size null-guard rewrite")
if patched_text.count("if-eqz v1, :cond_1") != 1:
    raise SystemExit("null guard count mismatch")
print("decoded_change=KeyguardViewManager$4.onChange null guard only")
PY

base_size="$(stat -f %z "$BASE_APK" 2>/dev/null || stat -c %s "$BASE_APK")"
patched_size="$(stat -f %z "$PATCHED_APK" 2>/dev/null || stat -c %s "$PATCHED_APK")"
changed_blocks="$($PYTHON_BIN - "$BASE_APK" "$PATCHED_APK" <<'PY'
import sys
from itertools import zip_longest

block = 4096
count = 0
with open(sys.argv[1], "rb") as a, open(sys.argv[2], "rb") as b:
    while True:
        left = a.read(block)
        right = b.read(block)
        if not left and not right:
            break
        if left != right:
            count += 1
print(count)
PY
)"

mkdir -p "$INSPECT_DIR"
timestamp="$(date +%Y%m%d-%H%M%S)"
report="${INSPECT_DIR}/verify-v0.kg2-torch-observer-null-guard-apk-${timestamp}.txt"
{
  echo "# v0.kg2-torch-observer-null-guard APK verification"
  echo "timestamp=${timestamp}"
  echo "base_apk=${BASE_APK}"
  echo "base_sha256=${base_hash}"
  echo "patched_apk=${PATCHED_APK}"
  echo "patched_sha256=${patched_hash}"
  echo "base_size=${base_size}"
  echo "patched_size=${patched_size}"
  echo "changed_4096_blocks=${changed_blocks}"
  echo "changed_zip_payloads=classes2.dex"
  echo 'changed_smali=smali_classes2/com/smartisanos/keyguard/KeyguardViewManager$4.smali'
  echo "changed_method=onChange(Z)V"
  echo "null_guard=if-eqz v1 before setTorchState"
  echo "manifest_identical=1"
  echo "other_zip_payloads_identical=1"
  echo "other_smali_identical=1"
  echo "smartisan_certificate_sha256=${SMARTISAN_CERT_SHA256}"
  echo "v2_magic=absent"
  echo "v1_digest_failure=classes2.dex only"
  echo "result=PASS_KEYGUARD_TORCH_NULL_GUARD_APK"
} | tee "$report"

echo "Report: ${report}"
