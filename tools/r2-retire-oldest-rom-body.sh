#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BUILD_DIR="${ROOT_DIR}/hard-rom/build"
REPORT_DIR="${ROOT_DIR}/hard-rom/inspect/image-retention"
CAP=3
CURRENT_VARIANT=""
EXECUTE=0

usage() {
  printf '%s\n' \
    "Usage: tools/r2-retire-oldest-rom-body.sh --current-physical <variant> [--execute]" \
    "" \
    "Dry-run by default. With --execute, permanently delete only the oldest" \
    "local sparse ROM body that is not the current physical image." \
    "The guard requires a full cap, zero raw intermediates, one unique oldest" \
    "candidate, and a matching super_sparse_sha256 in its retained manifest."
}

die() { echo "error: $*" >&2; exit 1; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }

while [ "$#" -gt 0 ]; do
  case "$1" in
    --current-physical)
      [ "$#" -ge 2 ] || die "--current-physical requires a variant"
      CURRENT_VARIANT="$2"
      shift 2
      ;;
    --execute)
      EXECUTE=1
      shift
      ;;
    -h|--help|help)
      usage
      exit 0
      ;;
    *) die "unknown argument: $1" ;;
  esac
done

[ -n "$CURRENT_VARIANT" ] || die "--current-physical is required"
CURRENT_BODY="${BUILD_DIR}/super-otatrust-${CURRENT_VARIANT}.sparse.img"
[ -f "$CURRENT_BODY" ] || die "current physical sparse is missing: $CURRENT_BODY"

raw_count="$(find "$BUILD_DIR" -maxdepth 1 -type f -name '*.img' ! -name 'super-*.sparse.img' -print | wc -l | tr -d '[:space:]')"
[ "$raw_count" -eq 0 ] || die "raw image intermediates are present (${raw_count}); refusing retention cleanup"

body_count="$(find "$BUILD_DIR" -maxdepth 1 -type f -name 'super-*.sparse.img' -print | wc -l | tr -d '[:space:]')"
if [ "$body_count" -lt "$CAP" ]; then
  echo "result=NO_RETIREMENT_NEEDED image_body_count=${body_count} cap=${CAP}"
  exit 0
fi
[ "$body_count" -eq "$CAP" ] \
  || die "retained sparse count is ${body_count}, expected exactly ${CAP}; manual audit required"

oldest_epoch=""
oldest_body=""
oldest_ties=0
for candidate in "$BUILD_DIR"/super-*.sparse.img; do
  [ -f "$candidate" ] || continue
  [ "$candidate" = "$CURRENT_BODY" ] && continue
  candidate_epoch="$(stat -f %B "$candidate")"
  [ "$candidate_epoch" -gt 0 ] || die "invalid birth time for $candidate"
  if [ -z "$oldest_epoch" ] || [ "$candidate_epoch" -lt "$oldest_epoch" ]; then
    oldest_epoch="$candidate_epoch"
    oldest_body="$candidate"
    oldest_ties=1
  elif [ "$candidate_epoch" -eq "$oldest_epoch" ]; then
    oldest_ties=$((oldest_ties + 1))
  fi
done

[ -n "$oldest_body" ] || die "no non-current retained sparse is eligible"
[ "$oldest_ties" -eq 1 ] || die "oldest retained sparse is ambiguous (${oldest_ties} equal birth times)"
[ "$oldest_body" != "$CURRENT_BODY" ] || die "refusing to retire current physical sparse"

manifest="${oldest_body%.sparse.img}.SHA256SUMS.txt"
[ -f "$manifest" ] || die "matching sparse manifest is missing: $manifest"
expected_hash="$(awk -F= '$1 == "super_sparse_sha256" {print $2; exit}' "$manifest")"
[ -n "$expected_hash" ] || die "super_sparse_sha256 is missing from $manifest"
actual_hash="$(sha256_one "$oldest_body")"
[ "$actual_hash" = "$expected_hash" ] \
  || die "oldest sparse hash mismatch: actual=${actual_hash} expected=${expected_hash}"

printf '%s\n' \
  "current_physical=${CURRENT_BODY}" \
  "oldest_candidate=${oldest_body}" \
  "oldest_birth_epoch=${oldest_epoch}" \
  "oldest_sha256=${actual_hash}" \
  "manifest=${manifest}" \
  "pre_retirement_image_body_count=${body_count}" \
  "raw_image_count=${raw_count}"

if [ "$EXECUTE" -ne 1 ]; then
  echo "result=PASS_DRY_RUN_OLDEST_ROM_BODY_RETIREMENT"
  exit 0
fi

mkdir -p "$REPORT_DIR"
report="${REPORT_DIR}/retire-oldest-rom-body-$(date '+%Y%m%d-%H%M%S').txt"
{
  printf '%s\n' \
    "boundary=offline local retention only; no USB, adb, fastboot, reboot, settings, or /data action" \
    "current_physical=${CURRENT_BODY}" \
    "retired_body=${oldest_body}" \
    "retired_birth_epoch=${oldest_epoch}" \
    "retired_sha256=${actual_hash}" \
    "preserved_manifest=${manifest}" \
    "deletion_mode=permanent"
} > "$report"

rm -- "$oldest_body"
[ ! -e "$oldest_body" ] || die "retired body still exists after deletion"
post_count="$(find "$BUILD_DIR" -maxdepth 1 -type f -name 'super-*.sparse.img' -print | wc -l | tr -d '[:space:]')"
[ "$post_count" -eq $((CAP - 1)) ] \
  || die "post-retirement sparse count is ${post_count}, expected $((CAP - 1))"
{
  printf '%s\n' \
    "post_retirement_image_body_count=${post_count}" \
    "result=PASS_PERMANENT_RETIRE_OLDEST_ROM_BODY"
} >> "$report"

echo "report=${report}"
echo "result=PASS_PERMANENT_RETIRE_OLDEST_ROM_BODY"
