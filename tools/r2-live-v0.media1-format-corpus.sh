#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
SERIAL="${SERIAL:-REDACTED_DEVICE_SERIAL}"
VARIANT="v0.media1-qcom-extractor-fallback"
READ_ONLY_VERIFIER="$ROOT_DIR/tools/r2-verify-v0.media1-qcom-extractor-fallback.sh"
INSPECT_DIR="$ROOT_DIR/hard-rom/inspect/$VARIANT"
DEVICE_DIR="/sdcard/Download/SmartisaxMediaCorpus-v0.media1"
STAGE_CREATED=0
RESTORE_VIDEO_READ=0
RESTORE_VIDEO_WRITE=0
ACTIVE_MARKER=""
ACTIVE_LOG_DUMP=""

die() { echo "error: $*" >&2; exit 1; }
sha256_one() { shasum -a 256 "$1" | awk '{print $1}'; }

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-live-v0.media1-format-corpus.sh --run

Stages five fixed, stock-ROM media samples in an exact temporary shared-storage
directory, opens each through its installed VIEW handler, proves the Android
extractor selected it, and rejects media PID resets or crash/tombstone evidence.
The quarantined IMG_1107.MOV is never restored or opened.
USAGE
}

[ "${1:-}" = "--run" ] || { usage >&2; exit 2; }
[ "$DEVICE_DIR" = "/sdcard/Download/SmartisaxMediaCorpus-v0.media1" ] || \
  die "unexpected device staging directory"

common_git_dir="$(git -C "$ROOT_DIR" rev-parse --git-common-dir)"
if [[ "$common_git_dir" != /* ]]; then
  common_git_dir="$ROOT_DIR/$common_git_dir"
fi
common_git_dir="$(cd "$common_git_dir" && pwd)"
storage_root="$(dirname "$common_git_dir")"
static_jadx="${SMARTISAX_STATIC_JADX:-$storage_root/reverse/smartisan-8.5.3-rom-static/jadx}"

host_files=(
  "$static_jadx/system__system__app__TableSetupWizard__TableSetupWizard.apk/resources/res/raw/guide_window.mp4"
  "$static_jadx/system__system__priv-app__KeyguardSmartisan__KeyguardSmartisan.apk/resources/res/raw/charge_anim_2.mp4"
  "$static_jadx/system__system__app__Deltammi__Deltammi.apk/resources/res/raw/test_cbr.mp3"
  "$static_jadx/system__system__app__Deltammi__Deltammi.apk/resources/res/raw/zytest_44100.wav"
  "$static_jadx/system__system__priv-app__MusicPlayer__MusicPlayer.apk/resources/res/raw/a_19.ogg"
)
names=(
  guide_window.mp4
  charge_anim_2.mp4
  test_cbr.mp3
  zytest_44100.wav
  a_19.ogg
)
hashes=(
  89ad7b03b10b06642942062a63b629a905923f33c8fa45ca49e353d14bec54b7
  289625faca474034a7f744ba94c7f61db9164025d8a3196737f70721b349164c
  a7a1701c2bbb48ccb9bc5eeb36c156176831b16cc503e4737c98336ce1ce397a
  71a9ffb55b9134af88e5cd8058602f63eee4a6899efa384ba19bc50c46e0fc6a
  dd84531c7bf961654618136e303543a0a1c70b3cda6f121b54d11f7d914db169
)
mimes=(
  video/mp4
  video/mp4
  audio/mpeg
  audio/wav
  audio/ogg
)
components=(
  com.smartisanos.videoplayerproject/.MainActivity
  com.smartisanos.videoplayerproject/.MainActivity
  com.smartisanos.music/.activities.PlaybackActivity
  com.smartisanos.music/.activities.PlaybackActivity
  com.smartisanos.music/.activities.PlaybackActivity
)
activity_packages=(
  com.smartisanos.videoplayerproject
  com.smartisanos.videoplayerproject
  com.smartisanos.music
  com.smartisanos.music
  com.smartisanos.music
)
extractors=(
  "MP4 Extractor"
  "MP4 Extractor"
  "MP3 Extractor"
  "WAV Extractor"
  "Ogg Extractor"
)

cleanup_stage() {
  [ "$STAGE_CREATED" -eq 1 ] || return 0
  adb -s "$SERIAL" shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
  local name
  for name in "${names[@]}"; do
    adb -s "$SERIAL" shell rm -f "$DEVICE_DIR/$name" >/dev/null 2>&1 || true
  done
  adb -s "$SERIAL" shell rmdir "$DEVICE_DIR" >/dev/null 2>&1 || true
  STAGE_CREATED=0
}

cleanup_permissions() {
  if [ "$RESTORE_VIDEO_READ" -eq 1 ]; then
    adb -s "$SERIAL" shell pm revoke com.smartisanos.videoplayerproject \
      android.permission.READ_EXTERNAL_STORAGE >/dev/null 2>&1 || true
    RESTORE_VIDEO_READ=0
  fi
  if [ "$RESTORE_VIDEO_WRITE" -eq 1 ]; then
    adb -s "$SERIAL" shell pm revoke com.smartisanos.videoplayerproject \
      android.permission.WRITE_EXTERNAL_STORAGE >/dev/null 2>&1 || true
    RESTORE_VIDEO_WRITE=0
  fi
}

cleanup_all() {
  if [ -n "$ACTIVE_MARKER" ] && [ -n "$ACTIVE_LOG_DUMP" ]; then
    adb -s "$SERIAL" shell log -p e -t SmartisaxMedia1 "FAIL_$ACTIVE_MARKER" >/dev/null 2>&1 || true
    adb -s "$SERIAL" logcat -d -v threadtime -b main -b system -b crash \
      | LC_ALL=C tr -d '\r' \
      | awk -v begin="BEGIN_$ACTIVE_MARKER" -v end="FAIL_$ACTIVE_MARKER" '
          index($0, begin) {capture=1}
          capture {print}
          index($0, end) {exit}
        ' > "$ACTIVE_LOG_DUMP" || true
    echo "failure_log_evidence=$ACTIVE_LOG_DUMP"
    ACTIVE_MARKER=""
  fi
  cleanup_stage
  cleanup_permissions
}
trap cleanup_all EXIT INT TERM

mkdir -p "$INSPECT_DIR"
stamp="$(date '+%Y%m%d-%H%M%S')"
report="$INSPECT_DIR/verify-$VARIANT-format-corpus-$stamp.txt"
log_dump="$INSPECT_DIR/verify-$VARIANT-format-corpus-log-$stamp.txt"
extractor_dump="$INSPECT_DIR/verify-$VARIANT-format-corpus-extractors-$stamp.txt"
exec > >(tee "$report") 2>&1

echo "# $VARIANT fixed-format live acceptance"
echo "boundary=safe stock-ROM corpus only; no flash; no reboot; no misc erase; no IMG_1107.MOV restore or open"
echo "device_staging_dir=$DEVICE_DIR"

command -v adb >/dev/null 2>&1 || die "missing adb"
[ -x "$READ_ONLY_VERIFIER" ] || die "missing read-only verifier: $READ_ONLY_VERIFIER"
[ "$(adb -s "$SERIAL" get-state 2>/dev/null)" = device ] || die "device not online: $SERIAL"

for i in "${!host_files[@]}"; do
  [ -f "${host_files[$i]}" ] || die "missing corpus source: ${host_files[$i]}"
  actual_hash="$(sha256_one "${host_files[$i]}")"
  [ "$actual_hash" = "${hashes[$i]}" ] || \
    die "corpus source hash mismatch: ${names[$i]} actual=$actual_hash expected=${hashes[$i]}"
  echo "corpus_source=${names[$i]} sha256=$actual_hash mime=${mimes[$i]} extractor=${extractors[$i]}"
done

echo "pre_corpus_read_only_verifier=begin"
"$READ_ONLY_VERIFIER" --read-only
echo "pre_corpus_read_only_verifier=pass"

video_permissions="$(adb -s "$SERIAL" shell dumpsys package com.smartisanos.videoplayerproject \
  | LC_ALL=C tr -d '\r')"
if grep -q 'android.permission.READ_EXTERNAL_STORAGE: granted=false' <<<"$video_permissions"; then
  adb -s "$SERIAL" shell pm grant com.smartisanos.videoplayerproject \
    android.permission.READ_EXTERNAL_STORAGE
  RESTORE_VIDEO_READ=1
  echo "temporary_permission=READ_EXTERNAL_STORAGE granted_for_corpus restore_required=yes"
fi
if grep -q 'android.permission.WRITE_EXTERNAL_STORAGE: granted=false' <<<"$video_permissions"; then
  adb -s "$SERIAL" shell pm grant com.smartisanos.videoplayerproject \
    android.permission.WRITE_EXTERNAL_STORAGE
  RESTORE_VIDEO_WRITE=1
  echo "temporary_permission=WRITE_EXTERNAL_STORAGE granted_for_corpus restore_required=yes"
fi
adb -s "$SERIAL" shell input keyevent KEYCODE_HOME >/dev/null

if adb -s "$SERIAL" shell test -e "$DEVICE_DIR"; then
  die "refusing to reuse existing device staging directory: $DEVICE_DIR"
fi
adb -s "$SERIAL" shell mkdir "$DEVICE_DIR"
STAGE_CREATED=1

for i in "${!host_files[@]}"; do
  adb -s "$SERIAL" push "${host_files[$i]}" "$DEVICE_DIR/${names[$i]}"
done

device_hashes="$(adb -s "$SERIAL" shell sha256sum \
  "$DEVICE_DIR/guide_window.mp4" \
  "$DEVICE_DIR/charge_anim_2.mp4" \
  "$DEVICE_DIR/test_cbr.mp3" \
  "$DEVICE_DIR/zytest_44100.wav" \
  "$DEVICE_DIR/a_19.ogg" | LC_ALL=C tr -d '\r')"
printf '%s\n' "$device_hashes"
for expected_hash in "${hashes[@]}"; do
  grep -q "$expected_hash" <<<"$device_hashes" || die "staged corpus hash missing: $expected_hash"
done
echo "staged_corpus_hashes=pass"

pid_snapshot() {
  adb -s "$SERIAL" shell '
    for process in media.extractor media.codec media.swcodec mediaserver; do
      printf "%s=" "$process"
      pidof "$process"
    done
  ' | LC_ALL=C tr -d '\r'
}

before_pids="$(pid_snapshot)"
printf 'media_pids_before:\n%s\n' "$before_pids"
for process in media.extractor media.codec media.swcodec mediaserver; do
  grep -Eq "^$process=[0-9]+$" <<<"$before_pids" || die "media process missing before corpus: $process"
done

marker="SMARTISAX_MEDIA1_$stamp"
ACTIVE_MARKER="$marker"
ACTIVE_LOG_DUMP="$log_dump"
adb -s "$SERIAL" shell log -p i -t SmartisaxMedia1 "BEGIN_$marker"

for i in "${!names[@]}"; do
  name="${names[$i]}"
  start_output="$INSPECT_DIR/verify-$VARIANT-format-corpus-$stamp-${name}.start.txt"
  one_extractor_dump="$INSPECT_DIR/verify-$VARIANT-format-corpus-$stamp-${name}.extractors.txt"
  echo "sample_begin=$name"
  adb -s "$SERIAL" shell am start \
    --grant-read-uri-permission \
    -a android.intent.action.VIEW \
    -c android.intent.category.DEFAULT \
    -t "${mimes[$i]}" \
    -d "file://$DEVICE_DIR/$name" \
    -n "${components[$i]}" | LC_ALL=C tr -d '\r' | tee "$start_output"
  ! grep -q '^Error:' "$start_output" || die "VIEW handler did not start cleanly: $name"
  grep -q '^Starting: Intent' "$start_output" || die "VIEW handler start evidence missing: $name"
  sleep 4
  resumed="$(adb -s "$SERIAL" shell dumpsys activity activities \
    | LC_ALL=C tr -d '\r' \
    | grep -m 1 'mResumedActivity' || true)"
  echo "sample_resumed_activity=$resumed"
  grep -q "${activity_packages[$i]}" <<<"$resumed" || die "unexpected resumed activity for $name"
  adb -s "$SERIAL" shell dumpsys media.extractor | LC_ALL=C tr -d '\r' > "$one_extractor_dump"
  awk '/^Recent extractors/{recent=1; next} recent{print}' "$one_extractor_dump" > "$one_extractor_dump.recent"
  grep -q "${extractors[$i]}" "$one_extractor_dump.recent" || \
    die "expected recent extractor not observed for $name: ${extractors[$i]}"
  sample_pids="$(pid_snapshot)"
  [ "$sample_pids" = "$before_pids" ] || {
    printf 'media_pids_changed_after_%s:\n%s\n' "$name" "$sample_pids"
    die "media PID reset during corpus: $name"
  }
  echo "sample_extractor=${extractors[$i]}"
  echo "sample_media_pids=stable"
  adb -s "$SERIAL" shell input keyevent KEYCODE_MEDIA_PAUSE >/dev/null
  adb -s "$SERIAL" shell input keyevent KEYCODE_HOME >/dev/null
  sleep 1
  echo "sample_result=PASS $name"
done

adb -s "$SERIAL" shell log -p i -t SmartisaxMedia1 "END_$marker"
adb -s "$SERIAL" shell dumpsys media.extractor | LC_ALL=C tr -d '\r' > "$extractor_dump"
adb -s "$SERIAL" logcat -d -v threadtime -b main -b system -b crash \
  | LC_ALL=C tr -d '\r' \
  | awk -v begin="BEGIN_$marker" -v end="END_$marker" '
      index($0, begin) {capture=1}
      capture {print}
      index($0, end) {exit}
    ' > "$log_dump"
grep -q "BEGIN_$marker" "$log_dump" || die "corpus log begin marker missing"
grep -q "END_$marker" "$log_dump" || die "corpus log end marker missing"
ACTIVE_MARKER=""

crash_pattern='FATAL EXCEPTION|Fatal signal|tombstone|Scudo ERROR|Abort message|ANR in'
media_reset_pattern='media\.extractor|media\.codec|media\.swcodec|mediaserver|mmparser'
if grep -Ei "$crash_pattern" "$log_dump" > "$log_dump.matches"; then
  cat "$log_dump.matches"
  die "fatal/crash/tombstone evidence present in corpus window"
fi
if grep -Ei "(${media_reset_pattern}).*(has died|died|crash|killed|abort)|\
(has died|died|crash|killed|abort).*(${media_reset_pattern})" "$log_dump" > "$log_dump.media-reset-matches"; then
  cat "$log_dump.media-reset-matches"
  die "media process reset evidence present in corpus window"
fi
rm -f "$log_dump.matches" "$log_dump.media-reset-matches"

after_pids="$(pid_snapshot)"
printf 'media_pids_after:\n%s\n' "$after_pids"
[ "$after_pids" = "$before_pids" ] || die "media PID reset after fixed-format corpus"
echo "format_corpus=5_of_5_pass"
echo "media_pid_reset=none"
echo "crash_tombstone_window=clean"
echo "extractor_evidence=$extractor_dump"
echo "log_evidence=$log_dump"

cleanup_stage
adb -s "$SERIAL" shell test ! -e "$DEVICE_DIR" || die "device staging directory cleanup failed"
echo "staged_corpus_cleanup=complete"

cleanup_permissions
restored_video_permissions="$(adb -s "$SERIAL" shell dumpsys package com.smartisanos.videoplayerproject \
  | LC_ALL=C tr -d '\r')"
grep -q 'android.permission.READ_EXTERNAL_STORAGE: granted=false' <<<"$restored_video_permissions" || \
  die "VideoPlayer READ_EXTERNAL_STORAGE permission was not restored"
grep -q 'android.permission.WRITE_EXTERNAL_STORAGE: granted=false' <<<"$restored_video_permissions" || \
  die "VideoPlayer WRITE_EXTERNAL_STORAGE permission was not restored"
echo "temporary_permissions_restored=pass"

echo "post_corpus_read_only_verifier=begin"
"$READ_ONLY_VERIFIER" --read-only
echo "post_corpus_read_only_verifier=pass"
echo "culprit_media=quarantined_not_restored_not_opened"
echo "result=PASS_FORMAT_CORPUS_V0MEDIA1_QCOM_EXTRACTOR_FALLBACK"
echo "Format corpus report: $report"
