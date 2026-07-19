#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEBUGFS="${DEBUGFS:-/opt/homebrew/opt/e2fsprogs/sbin/debugfs}"
SIGCHECK="${SIGCHECK:-${ROOT_DIR}/tools/r2-apk-signature-boundary-check.sh}"
VERIFIER="${VERIFIER:-${ROOT_DIR}/tools/r2-verify-keyguard-noop-apk.sh}"

SOURCE_SYSTEM_B="${SOURCE_SYSTEM_B:-${ROOT_DIR}/hard-rom/build/system-otatrust-v0.agent0.16.1-portal-stop-status.img}"
SOURCE_SYSTEM_B_SHA256="${SOURCE_SYSTEM_B_SHA256:-177213addb030991a199cc1e1a3e143bc908c842aec8ac3dcfc478bd3ef71902}"
APK_PATH="/system/priv-app/KeyguardSmartisan/KeyguardSmartisan.apk"
OUT_DIR="${ROOT_DIR}/hard-rom/build/apk"
WORK_DIR="${ROOT_DIR}/hard-rom/work/v0.kg2-keyguard-noop-on-agent016"
STOCK_APK="${OUT_DIR}/KeyguardSmartisan-stock-from-agent016.apk"
PROBE_APK="${OUT_DIR}/KeyguardSmartisan-noop-on-agent016.apk"
STOCK_SIG_REPORT="${OUT_DIR}/KeyguardSmartisan-stock-from-agent016.signature.txt"
PROBE_SIG_REPORT="${OUT_DIR}/KeyguardSmartisan-noop-on-agent016.signature.txt"
MANIFEST="${OUT_DIR}/KeyguardSmartisan-noop-on-agent016.SHA256SUMS.txt"

EXPECTED_STOCK_SHA256="a6d0763133926055d3703f4e9fcb7a2a0b7e73c88486e53e5f564bf906d7e051"
EXPECTED_PROBE_SHA256="4344149d3bd89e298336adfcbe0b8d8b4ca978064612eaeae82abd58e12a8803"
SMARTISAN_CERT_SHA256="99:CB:9A:0E:CE:39:C4:30:1E:22:15:0E:5D:72:38:EE:9B:40:73:04:20:54:C6:0B:AA:FD:68:F3:A7:C5:75:74"
MAGIC="APK Sig Block 42"

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-build-keyguard-noop-apk.sh

Extract the original KeyguardSmartisan.apk only from the accepted
v0.agent0.16.1 system_b image, verify its fixed hash and original Smartisan
certificate, then build the deterministic no-op signing-boundary APK.

The no-op APK has the same size and byte-identical ZIP/JAR entries. Its only
whole-file mutation is:

  APK Sig Block 42 -> XPK Sig Block 42

This is an offline build only and does not authorize a device write.
USAGE
}

die() { echo "error: $*" >&2; exit 1; }
need_file() { [ -f "$1" ] || die "missing file: $1"; }
need_executable() { [ -x "$1" ] || die "missing executable: $1"; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }
size_bytes() { stat -f %z "$1" 2>/dev/null || stat -c %s "$1"; }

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

case "${1:-}" in
  "") ;;
  -h|--help|help) usage; exit 0 ;;
  *) usage >&2; exit 2 ;;
esac

need_file "$SOURCE_SYSTEM_B"
need_executable "$DEBUGFS"
need_executable "$SIGCHECK"
need_executable "$VERIFIER"
[ "$(sha256_one "$SOURCE_SYSTEM_B")" = "$SOURCE_SYSTEM_B_SHA256" ] \
  || die "accepted source system_b hash mismatch"

mkdir -p "$OUT_DIR" "$WORK_DIR"
rm -f "$STOCK_APK" "$PROBE_APK" "$STOCK_SIG_REPORT" "$PROBE_SIG_REPORT" "$MANIFEST"

"$DEBUGFS" -R "stat ${APK_PATH}" "$SOURCE_SYSTEM_B" \
  > "${WORK_DIR}/source-keyguard-stat.txt" 2>&1
grep -q 'Inode: .*Type: regular.*Mode:  0644' "${WORK_DIR}/source-keyguard-stat.txt" \
  || die "accepted Keyguard file mode is not 0644"
grep -q 'User:[[:space:]]*0[[:space:]]*Group:[[:space:]]*0' "${WORK_DIR}/source-keyguard-stat.txt" \
  || die "accepted Keyguard owner is not 0:0"
grep -q 'Size: 40885858' "${WORK_DIR}/source-keyguard-stat.txt" \
  || die "accepted Keyguard size changed"
grep -Fq 'security.selinux (26) = "u:object_r:system_file:s0' "${WORK_DIR}/source-keyguard-stat.txt" \
  || die "accepted Keyguard SELinux context changed"

"$DEBUGFS" -R "dump ${APK_PATH} ${STOCK_APK}" "$SOURCE_SYSTEM_B" >/dev/null 2>&1
need_file "$STOCK_APK"
stock_hash="$(sha256_one "$STOCK_APK")"
[ "$stock_hash" = "$EXPECTED_STOCK_SHA256" ] \
  || die "accepted Keyguard APK hash mismatch: ${stock_hash}"
unzip -t "$STOCK_APK" >/dev/null
"$SIGCHECK" "$STOCK_APK" > "$STOCK_SIG_REPORT"
grep -Fq "$SMARTISAN_CERT_SHA256" "$STOCK_SIG_REPORT" \
  || die "accepted Keyguard APK lost the Smartisan certificate"
grep -q '^keytool_status=0$' "$STOCK_SIG_REPORT" \
  || die "keytool could not read accepted Keyguard certificate"
grep -q '^jarsigner_status=0$' "$STOCK_SIG_REPORT" \
  || die "accepted Keyguard v1/JAR signature verification failed"
grep -q '^apk_sig_block_magic=present$' "$STOCK_SIG_REPORT" \
  || die "accepted Keyguard APK lacks the v2 block magic"

magic_offset="$(MAGIC="$MAGIC" find_magic_offset "$STOCK_APK")"
cp "$STOCK_APK" "$PROBE_APK"
printf 'X' | dd of="$PROBE_APK" bs=1 seek="$magic_offset" conv=notrunc status=none

[ "$(size_bytes "$PROBE_APK")" = "$(size_bytes "$STOCK_APK")" ] \
  || die "probe APK size differs from accepted stock"
diff_output="$(cmp -l "$STOCK_APK" "$PROBE_APK" || true)"
diff_count="$(printf '%s\n' "$diff_output" | sed '/^$/d' | wc -l | tr -d ' ')"
[ "$diff_count" = "1" ] || die "expected exactly one changed byte, got ${diff_count}"
probe_hash="$(sha256_one "$PROBE_APK")"
[ "$probe_hash" = "$EXPECTED_PROBE_SHA256" ] \
  || die "deterministic probe hash mismatch: ${probe_hash}"
unzip -t "$PROBE_APK" >/dev/null

"$SIGCHECK" "$PROBE_APK" > "$PROBE_SIG_REPORT"
grep -Fq "$SMARTISAN_CERT_SHA256" "$PROBE_SIG_REPORT" \
  || die "probe APK lost the Smartisan certificate"
grep -q '^keytool_status=0$' "$PROBE_SIG_REPORT" \
  || die "keytool could not read probe certificate"
grep -q '^jarsigner_status=0$' "$PROBE_SIG_REPORT" \
  || die "probe v1/JAR signature verification failed"
grep -q '^apk_sig_block_magic=absent$' "$PROBE_SIG_REPORT" \
  || die "probe still exposes APK v2 block magic"

"$VERIFIER" >/dev/null

{
  echo "variant=v0.kg2-keyguard-noop-on-agent016-apk"
  echo "purpose=KeyguardSmartisan same-size original-certificate no-op signing-boundary gate"
  echo "boundary=offline APK build only; explicit user confirmation required before any flash"
  echo "source_system_b=${SOURCE_SYSTEM_B}"
  echo "source_system_b_sha256=${SOURCE_SYSTEM_B_SHA256}"
  echo "source_apk_path=${APK_PATH}"
  echo "stock_apk=${STOCK_APK}"
  echo "stock_apk_sha256=${stock_hash}"
  echo "probe_apk=${PROBE_APK}"
  echo "probe_apk_sha256=${probe_hash}"
  echo "same_size=1"
  echo "mutation=apk_sig_block_magic_first_byte"
  echo "mutation_offset=${magic_offset}"
  echo "mutation_from=A"
  echo "mutation_to=X"
  echo "changed_bytes=${diff_count}"
  echo "zip_entry_contents=byte-identical"
  echo "certificate=original Smartisan Android"
  echo "built_at=$(date -u +%Y-%m-%dT%H:%M:%SZ)"
  echo
  shasum -a 256 "$PROBE_APK" "$STOCK_APK" "$SOURCE_SYSTEM_B"
} > "$MANIFEST"

echo "Built: ${PROBE_APK}"
echo "Accepted stock: ${STOCK_APK}"
echo "Manifest: ${MANIFEST}"
echo "result=PASS_BUILD_KEYGUARD_NOOP_APK"
