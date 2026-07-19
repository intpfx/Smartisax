#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SIGCHECK="${SIGCHECK:-${ROOT_DIR}/tools/r2-apk-signature-boundary-check.sh}"
AAPT="${AAPT:-${HOME}/Library/Android/sdk/build-tools/36.0.0/aapt}"

STOCK_APK="${STOCK_APK:-${ROOT_DIR}/hard-rom/build/apk/KeyguardSmartisan-stock-from-agent016.apk}"
PROBE_APK="${PROBE_APK:-${ROOT_DIR}/hard-rom/build/apk/KeyguardSmartisan-noop-on-agent016.apk}"
INSPECT_DIR="${INSPECT_DIR:-${ROOT_DIR}/hard-rom/inspect/v0.kg2-keyguard-noop-on-agent016}"

EXPECTED_STOCK_SHA256="a6d0763133926055d3703f4e9fcb7a2a0b7e73c88486e53e5f564bf906d7e051"
EXPECTED_PROBE_SHA256="4344149d3bd89e298336adfcbe0b8d8b4ca978064612eaeae82abd58e12a8803"
EXPECTED_PACKAGE="com.smartisanos.keyguard"
EXPECTED_VERSION_CODE="30"
EXPECTED_VERSION_NAME="11"
EXPECTED_SHARED_UID="android.uid.system"
SMARTISAN_CERT_SHA256="99:CB:9A:0E:CE:39:C4:30:1E:22:15:0E:5D:72:38:EE:9B:40:73:04:20:54:C6:0B:AA:FD:68:F3:A7:C5:75:74"
MAGIC="APK Sig Block 42"

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-verify-keyguard-noop-apk.sh

Read-only offline verifier for the KeyguardSmartisan no-op signing-boundary
APK. It proves that the accepted agent0.16.1 stock APK and the probe have the
same size and ZIP entry contents, and that the only whole-file difference is
the first byte of the APK Signature Scheme v2 magic.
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

need_file "$STOCK_APK"
need_file "$PROBE_APK"
need_executable "$SIGCHECK"
need_executable "$AAPT"

stock_hash="$(sha256_one "$STOCK_APK")"
probe_hash="$(sha256_one "$PROBE_APK")"
[ "$stock_hash" = "$EXPECTED_STOCK_SHA256" ] \
  || die "accepted stock APK hash mismatch: ${stock_hash}"
[ "$probe_hash" = "$EXPECTED_PROBE_SHA256" ] \
  || die "no-op probe APK hash mismatch: ${probe_hash}"
[ "$(size_bytes "$STOCK_APK")" = "$(size_bytes "$PROBE_APK")" ] \
  || die "probe APK size differs from accepted stock"

magic_offset="$(MAGIC="$MAGIC" find_magic_offset "$STOCK_APK")"
if MAGIC="$MAGIC" find_magic_offset "$PROBE_APK" >/dev/null 2>&1; then
  die "probe APK still contains intact APK Sig Block magic"
fi

diff_output="$(cmp -l "$STOCK_APK" "$PROBE_APK" || true)"
diff_count="$(printf '%s\n' "$diff_output" | sed '/^$/d' | wc -l | tr -d ' ')"
[ "$diff_count" = "1" ] || die "expected exactly one changed byte, got ${diff_count}"
read -r diff_offset_1based diff_from_octal diff_to_octal \
  <<<"$(printf '%s\n' "$diff_output" | awk 'NR == 1 {print $1, $2, $3}')"
[ "$diff_offset_1based" = "$((magic_offset + 1))" ] \
  || die "unexpected changed byte offset: ${diff_offset_1based}"
[ "$diff_from_octal" = "101" ] || die "unexpected source byte: ${diff_from_octal}"
[ "$diff_to_octal" = "130" ] || die "unexpected probe byte: ${diff_to_octal}"

tmp="$(mktemp -d /tmp/r2-keyguard-noop-apk-verify.XXXXXX)"
trap 'rm -rf "$tmp"' EXIT
mkdir -p "${tmp}/stock" "${tmp}/probe"

zipinfo -1 "$STOCK_APK" | LC_ALL=C sort > "${tmp}/stock.entries"
zipinfo -1 "$PROBE_APK" | LC_ALL=C sort > "${tmp}/probe.entries"
cmp -s "${tmp}/stock.entries" "${tmp}/probe.entries" \
  || die "ZIP entry set differs from accepted stock"
unzip -q "$STOCK_APK" -d "${tmp}/stock"
unzip -q "$PROBE_APK" -d "${tmp}/probe"
while IFS= read -r member; do
  case "$member" in
    */) continue ;;
  esac
  cmp -s "${tmp}/stock/${member}" "${tmp}/probe/${member}" \
    || die "ZIP member changed: ${member}"
done < "${tmp}/stock.entries"

"$AAPT" dump badging "$STOCK_APK" > "${tmp}/stock.badging"
"$AAPT" dump badging "$PROBE_APK" > "${tmp}/probe.badging"
cmp -s "${tmp}/stock.badging" "${tmp}/probe.badging" \
  || die "aapt badging differs from accepted stock"
"$AAPT" dump xmltree "$STOCK_APK" AndroidManifest.xml > "${tmp}/stock.manifest"
"$AAPT" dump xmltree "$PROBE_APK" AndroidManifest.xml > "${tmp}/probe.manifest"
cmp -s "${tmp}/stock.manifest" "${tmp}/probe.manifest" \
  || die "decoded manifest differs from accepted stock"

grep -Fq "package: name='${EXPECTED_PACKAGE}' versionCode='${EXPECTED_VERSION_CODE}' versionName='${EXPECTED_VERSION_NAME}'" \
  "${tmp}/probe.badging" || die "package/version identity mismatch"
grep -Fq "android:sharedUserId(0x0101000b)=\"${EXPECTED_SHARED_UID}\"" \
  "${tmp}/probe.manifest" || die "shared UID identity mismatch"

"$SIGCHECK" "$STOCK_APK" > "${tmp}/stock.signature"
"$SIGCHECK" "$PROBE_APK" > "${tmp}/probe.signature"
for report in "${tmp}/stock.signature" "${tmp}/probe.signature"; do
  grep -Fq "$SMARTISAN_CERT_SHA256" "$report" \
    || die "signature report missing Smartisan certificate: ${report}"
  grep -q '^keytool_status=0$' "$report" \
    || die "keytool did not read certificate: ${report}"
  grep -q '^jarsigner_status=0$' "$report" \
    || die "v1/JAR signature verification failed: ${report}"
done
grep -q '^apk_sig_block_magic=present$' "${tmp}/stock.signature" \
  || die "accepted stock does not expose the expected v2 magic"
grep -q '^apk_sig_block_magic=absent$' "${tmp}/probe.signature" \
  || die "probe still exposes the v2 magic"

mkdir -p "$INSPECT_DIR"
timestamp="$(date +%Y%m%d-%H%M%S)"
report="${INSPECT_DIR}/verify-v0.kg2-keyguard-noop-on-agent016-apk-${timestamp}.txt"
entry_count="$(wc -l < "${tmp}/stock.entries" | tr -d ' ')"

{
  echo "# v0.kg2-keyguard-noop-on-agent016 APK verification"
  echo "timestamp=${timestamp}"
  echo "stock_apk=${STOCK_APK}"
  echo "stock_sha256=${stock_hash}"
  echo "probe_apk=${PROBE_APK}"
  echo "probe_sha256=${probe_hash}"
  echo "same_size=1"
  echo "changed_bytes=${diff_count}"
  echo "changed_offset=${magic_offset}"
  echo "changed_from=A"
  echo "changed_to=X"
  echo "zip_entry_set_identical=1"
  echo "zip_entry_contents_identical=1"
  echo "zip_entries_verified=${entry_count}"
  echo "manifest_identical=1"
  echo "other_dex_identical=1"
  echo "resources_identical=1"
  echo "certificate_entries_identical=1"
  echo "package=${EXPECTED_PACKAGE}"
  echo "version_code=${EXPECTED_VERSION_CODE}"
  echo "version_name=${EXPECTED_VERSION_NAME}"
  echo "shared_uid=${EXPECTED_SHARED_UID}"
  echo "smartisan_certificate_sha256=${SMARTISAN_CERT_SHA256}"
  echo "stock_v2_magic=present"
  echo "probe_v2_magic=absent"
  echo "keytool_status=0"
  echo "jarsigner_status=0"
  echo "result=PASS_KEYGUARD_NOOP_APK"
} | tee "$report"

echo "Report: ${report}"
