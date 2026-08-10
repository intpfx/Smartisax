#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
COUNTER="${ROOT_DIR}/tools/r2-sidebar-health-log-counts.py"

die() { echo "error: $*" >&2; exit 1; }

target_abi="$(printf '%s\n' \
  '08-08 19:00:21.827 E AndroidRuntime: FATAL EXCEPTION: main' \
  '08-08 19:00:21.827 E AndroidRuntime: Process: com.smartisanos.sidebar, PID: 6155' \
  '08-08 19:00:21.827 E AndroidRuntime: java.lang.NoSuchMethodError: missing constructor' \
  '08-08 19:00:21.827 E AndroidRuntime: at com.smartisanos.sidebar.toparea.music.SidebarMusicView.onAttachedToWindow' \
  | "$COUNTER")"
[ "$target_abi" = "1 1" ] || die "target ABI fixture mismatch: ${target_abi}"

unrelated_abi="$(printf '%s\n' \
  '08-08 19:00:21.827 E AndroidRuntime: FATAL EXCEPTION: main' \
  '08-08 19:00:21.827 E AndroidRuntime: Process: com.example.unrelated, PID: 9999' \
  '08-08 19:00:21.827 E AndroidRuntime: java.lang.NoSuchMethodError: unrelated' \
  | "$COUNTER")"
[ "$unrelated_abi" = "0 0" ] || die "unrelated fixture mismatch: ${unrelated_abi}"

target_non_abi="$(printf '%s\n' \
  '08-08 19:00:21.827 E AndroidRuntime: FATAL EXCEPTION: main' \
  '08-08 19:00:21.827 E AndroidRuntime: Process: com.smartisanos.sidebar, PID: 6155' \
  '08-08 19:00:21.827 E AndroidRuntime: java.lang.IllegalStateException: target crash' \
  | "$COUNTER")"
[ "$target_non_abi" = "1 0" ] || die "target non-ABI fixture mismatch: ${target_non_abi}"

echo "result=PASS_SIDEBAR_HEALTH_LOG_COUNTS"
