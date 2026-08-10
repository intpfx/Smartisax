#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEXDUMP="${DEXDUMP:-${HOME}/Library/Android/sdk/build-tools/35.0.0/dexdump}"

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-verify-sidebar-top-music-kotlin-abi.sh --dex classes.dex
  tools/r2-verify-sidebar-top-music-kotlin-abi.sh --dexdump-report report.txt

Rejects Kotlin runtime classes that are ABI-incompatible with the older
Kotlin runtime embedded in the OEM Sidebar carrier. This includes callable
references and the EnumEntries API generated for modern Kotlin enum classes.
USAGE
}

die() { echo "error: $*" >&2; exit 1; }

case "${1:-}" in
  --dex)
    [ "$#" -eq 2 ] || die "--dex requires exactly one path"
    [ -f "$2" ] || die "missing dex: $2"
    [ -x "$DEXDUMP" ] || die "missing dexdump: $DEXDUMP"
    report="$(mktemp -t sidebar-top-music-abi.XXXXXX)"
    trap 'rm -f "$report"' EXIT
    "$DEXDUMP" -d "$2" > "$report"
    ;;
  --dexdump-report)
    [ "$#" -eq 2 ] || die "--dexdump-report requires exactly one path"
    [ -f "$2" ] || die "missing dexdump report: $2"
    report="$2"
    ;;
  -h|--help|help|"")
    usage
    exit 0
    ;;
  *)
    usage >&2
    exit 2
    ;;
esac

callable_reference_pattern='Lkotlin/jvm/internal/(FunctionReference[^;]*|PropertyReference[^;]*|CallableReference[^;]*|AdaptedFunctionReference[^;]*);'
enum_entries_pattern='Lkotlin/enums/EnumEntries(Kt)?;'
callable_reference_matches="$(grep -E "$callable_reference_pattern" "$report" || true)"
enum_entries_matches="$(grep -E "$enum_entries_pattern" "$report" || true)"
callable_reference_count="$(printf '%s\n' "$callable_reference_matches" | grep -Ec "$callable_reference_pattern" || true)"
enum_entries_count="$(printf '%s\n' "$enum_entries_matches" | grep -Ec "$enum_entries_pattern" || true)"

echo "kotlin_callable_reference_count=${callable_reference_count}"
if [ "$callable_reference_count" -ne 0 ]; then
  printf '%s\n' "$callable_reference_matches" | sort -u >&2
  die "classes2.dex depends on Kotlin callable-reference ABI"
fi

echo "kotlin_enum_entries_count=${enum_entries_count}"
if [ "$enum_entries_count" -ne 0 ]; then
  printf '%s\n' "$enum_entries_matches" | sort -u >&2
  die "classes2.dex depends on Kotlin EnumEntries ABI"
fi

echo "result=PASS_SIDEBAR_TOP_MUSIC_KOTLIN_ABI"
