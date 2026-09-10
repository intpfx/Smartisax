#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TOOL_ROOT="${TOOL_ROOT:-${ROOT_DIR}}"
SERIAL="${SERIAL:-REDACTED_DEVICE_SERIAL}"
ROOT_HELPER="${ROOT_HELPER:-${ROOT_DIR}/tools/r2-root.sh}"

variant="${1:-v0.12-framework-res-noop}"
report_required_regex_extra=""
report_required_regex_extra2=""
report_required_regex_extra3=""
report_required_regex_extra4=""
report_required_regex_extra5=""
report_required_regex_extra6=""
report_required_regex_extra7=""
report_required_regex_extra8=""
report_required_regex_extra9=""

die() {
  echo "error: $*" >&2
  exit 1
}

warn() {
  echo "WARN: $*" >&2
}

need_file() {
  [ -f "$1" ] || die "missing file: $1"
}

need_executable() {
  [ -x "$1" ] || die "missing executable: $1"
}

sha256_one() {
  shasum -a 256 "$1" | awk '{print $1}'
}

check_hash() {
  local label="$1"
  local path="$2"
  local expected="$3"
  local actual
  need_file "$path"
  actual="$(sha256_one "$path")"
  if [ "$actual" != "$expected" ]; then
    die "${label} hash mismatch: actual=${actual} expected=${expected} path=${path}"
  fi
  printf 'OK   %-22s %s  %s\n' "$label" "$actual" "$path"
}

latest_report() {
  local dir="$1"
  local pattern="$2"
  find "$dir" -maxdepth 1 -type f -name "$pattern" -exec stat -f '%m %N' {} \; 2>/dev/null \
    | sort -rn \
    | sed -n '1s/^[0-9][0-9]* //p'
}

check_report() {
  local label="$1"
  local dir="$2"
  local pattern="$3"
  local required_regex="$4"
  local report
  report="$(latest_report "$dir" "$pattern")"
  if [ -z "$report" ]; then
    die "missing offline PASS report for ${label}: ${dir}/${pattern}"
  fi
  if ! grep -Eq "$required_regex" "$report"; then
    die "latest offline report is missing required evidence for ${label}: ${report}"
  fi
  if [ -n "${report_required_regex_extra:-}" ] && ! grep -Eq "$report_required_regex_extra" "$report"; then
    die "latest offline report is missing extra required evidence for ${label}: ${report}"
  fi
  if [ -n "${report_required_regex_extra2:-}" ] && ! grep -Eq "$report_required_regex_extra2" "$report"; then
    die "latest offline report is missing second extra required evidence for ${label}: ${report}"
  fi
  if [ -n "${report_required_regex_extra3:-}" ] && ! grep -Eq "$report_required_regex_extra3" "$report"; then
    die "latest offline report is missing third extra required evidence for ${label}: ${report}"
  fi
  if [ -n "${report_required_regex_extra4:-}" ] && ! grep -Eq "$report_required_regex_extra4" "$report"; then
    die "latest offline report is missing fourth extra required evidence for ${label}: ${report}"
  fi
  if [ -n "${report_required_regex_extra5:-}" ] && ! grep -Eq "$report_required_regex_extra5" "$report"; then
    die "latest offline report is missing fifth extra required evidence for ${label}: ${report}"
  fi
  if [ -n "${report_required_regex_extra6:-}" ] && ! grep -Eq "$report_required_regex_extra6" "$report"; then
    die "latest offline report is missing sixth extra required evidence for ${label}: ${report}"
  fi
  if [ -n "${report_required_regex_extra7:-}" ] && ! grep -Eq "$report_required_regex_extra7" "$report"; then
    die "latest offline report is missing seventh extra required evidence for ${label}: ${report}"
  fi
  if [ -n "${report_required_regex_extra8:-}" ] && ! grep -Eq "$report_required_regex_extra8" "$report"; then
    die "latest offline report is missing eighth extra required evidence for ${label}: ${report}"
  fi
  if [ -n "${report_required_regex_extra9:-}" ] && ! grep -Eq "$report_required_regex_extra9" "$report"; then
    die "latest offline report is missing ninth extra required evidence for ${label}: ${report}"
  fi
  printf 'OK   %-22s %s\n' "${label} evidence" "$report"
}

adb_available() {
  adb devices | awk 'NR > 1 {print $1, $2}' | grep -q "^${SERIAL} device$"
}

print_device_state() {
  echo
  echo "## live device read-only state"
  if adb_available; then
    adb -s "$SERIAL" shell \
      'getprop sys.boot_completed; getprop ro.boot.slot_suffix; getprop init.svc.bootanim; getprop ro.boot.verifiedbootstate; getprop ro.build.fingerprint' \
      | tr -d '\r'
    echo
    "$ROOT_HELPER" status || warn "root status command failed"
  else
    warn "adb device ${SERIAL} is not online; skipping live adb state"
    adb devices -l || true
  fi

  if fastboot devices | awk '{print $1}' | grep -q "^${SERIAL}$"; then
    echo
    echo "## fastboot read-only state"
    fastboot -s "$SERIAL" getvar current-slot 2>&1 || true
    fastboot -s "$SERIAL" getvar unlocked 2>&1 || true
    fastboot -s "$SERIAL" getvar is-userspace 2>&1 || true
  fi
}

usage() {
  cat <<'USAGE'
Usage:
  tools/r2-live-flash-preflight.sh [variant]

Variants:
  v0.12-framework-res-noop       next recommended framework-res no-op live gate
  v0.10-framework-locale-prune   language hard-prune candidate, only after v0.12 live PASS
  v0.11-native-darkmode          native Settings/SystemUI dark-mode behavior candidate
  v0.11.1-native-darkmode-settings-row native dark-mode candidate with reachable R2 Settings row
  v0.26a-launcher-entry-hide  hide VideoPlayer, ScreenRecorder, and QuickSearch launcher entries
  v0.26a.1-launcher-entry-hide-v2cert v2-cert fix after v0.26a package cert collection failure
  v0.26a.2-launcher-entry-hide-v2cert-cachebump v0.26a.1 plus package-cache invalidating directory mtimes
  v0.26b-sara-launcher-entry-hide-v2cert-cachebump hide Sara/VoiceAssistant launcher entry on top of v0.26a.2
  v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump hide Sidebar/One Step launcher entry on top of v0.26b
  v0.27-cloud-service-debloat hard-remove Smartisan cloud service ROM packages on top of v0.26c
  v0.28-wallet-handshaker-debloat hard-remove Wallet and HandShaker ROM packages on top of v0.27
  v0.29-sidebar-topbar-hide delete stock One Step topbar controls while preserving the blank topbar slot on top of v0.28
  v0.31-webview-stock-near-noop stock WebView provider near-noop gate on top of v0.29
  v0.32-browserchrome-stock-near-noop stock BrowserChrome near-noop gate on top of v0.29
  v0.33-system-b-grow-noop dynamic system_b partition/footer growth gate on top of v0.31
  v0.34-system-b-ext4-grow-fec FEC-preserving system_b ext4 capacity gate on top of v0.33
  v0.35-webview-m150-system-provider M150 WebView system-provider candidate on top of v0.34
  v0.35.1-webview-m150-browserchrome-deodex v0.35 follow-up removing BrowserChrome oat/vdex
  v0.35.2-webview-m150-clean-product-residue v0.35.1 follow-up removing old product WebView residue
  v0.36-smartisax-shell-debloat retired; flashed/booted but Smartisax APK failed Android 11 arsc alignment parse
  v0.36.1-smartisax-shell-debloat-arsc-align v0.36 follow-up with Smartisax resources.arsc stored and 4-byte aligned
  v0.37a-textboom-live-system-base TextBoom v3.2.2 live APK promoted byte-for-byte into /system for OCR-backend groundwork
  v0.37b-textboom-live-system-libs-deodex v0.37a follow-up adding TextBoom system libs and removing stale TextBoom oat/vdex
  v0.39-sidebar-font-ocr-deleted Sidebar/One Step font OCR code-deletion candidate on top of the live TextBoom/WebView baseline
  v0.40-textboom-ppocr-noop-adapter TextBoom LocalPpOcrApi no-op adapter gate on top of live-verified v0.39
  v0.41-textboom-ppocr-runtime-adapter TextBoom LocalPpOcrApi PP-OCRv6 small ONNX Runtime/OpenCV runtime adapter on top of v0.39
  v0.41.1-textboom-ppocr-runtime-arm32-libs v0.41 ABI fix adding 32-bit ORT/OpenCV libs for TextBoom app_process32
  v0.42-textboom-ppocr-preview-path v0.41.1 follow-up moving TextBoom preview image storage to app-specific external .boom
  v0.42.1-textboom-ppocr-preview-media-path v0.42 follow-up moving TextBoom preview image storage to Android/media after Android/data failed live
  v0.42.2-textboom-ppocr-preview-save-before-ocr v0.42.1 follow-up saving preview bitmap before PP-OCR starts
  v0.43a-textboom-csocr-intsig-delete v0.42.2 follow-up deleting TextBoom legacy CsOcr/Intsig/ocr_key
  v0.43b-textboom-csocr-intsig-delete-manifest-retained v0.43a repair retaining AndroidManifest.xml/ocr_key
  v0.43c-textboom-force-arm32-abi v0.43b ABI-control gate removing TextBoom APK/system arm64 libs
  v0.43d-textboom-codepath-arm32-abi v0.43c follow-up moving TextBoom to a fresh system app codePath to force ABI rescan
  v0.43e-textboom-codepath-arm64-runtime-repair v0.43d repair restoring target arm64 runtime libs
  v0.pm0-services-jar-noop PackageManager services.jar no-op framework gate on top of v0.43e
  v0.pm1-pms-cache-allowlist first narrow PackageManager policy: bypass package parser cache for Smartisax-managed system package paths
  v0.kg1-smartisax-skip-keyguard disable non-secure Keyguard after boot through services.jar on top of v0.pm1
  v0.usb1-no-smartisan-cdrom disable Smartisan transfer-tool virtual CD-ROM by removing mass_storage from vendor USB configs
  v0.usb2-physical-cdrom-iso-delete physically remove and free-only zero the inert Smartisan transfer-tool ISO
  v0.wadb1-smartisax-priv-wireless-adb move Smartisax to /system/priv-app and add the wireless ADB control permission whitelist
  v0.wadb2-smartisax-wireless-adb-current-wifi fix Smartisax wireless ADB by resolving the current Wi-Fi BSSID inside system_server
  v0.wadb2.1-smartisax-wireless-adb-reflection-pmcache repair Smartisax hidden-API reflection and priv-app PackageManager cache bypass
  v0.wadb2.2-smartisax-wireless-adb-binder-transact repair Smartisax wireless ADB with raw Binder transact calls instead of hidden API reflection
  v0.portal1-smartisax-lan-portal-noop Smartisax LAN Device Portal noop: pairing/status only, no file/screen APIs
  v0.portal2-smartisax-remote-screen-control Smartisax LAN Device Portal remote screen PNG stream plus pointer input control
  v0.portal2.1-smartisax-remote-screen-control-privapi repair portal screen/input with privileged SurfaceControl/InputManager APIs
  v0.portal2.2-smartisax-remote-screen-control-bufferfix repair portal screenshot by converting SurfaceControl ScreenshotGraphicBuffer to Bitmap
  v0.portal2.3-smartisax-framebuffer-grant narrow services.jar policy granting READ_FRAME_BUFFER only to Smartisax
  v0.portal3b-h264-http-stream-prototype Smartisax LAN Portal H.264 Annex-B HTTP stream prototype
  v0.portal3c-h264-webcodecs-playback Smartisax LAN Portal MP4/video browser playback plus WebCodecs diagnostic over H.264
  v0.portal4b-mp4-control-polish Smartisax LAN Portal Start Live MP4/control polish plus retained WebRTC/RTP diagnostics
  v0.portal4c-session-hardening Smartisax LAN Portal pairing/session hardening on top of the MP4 fallback baseline
  v0.portal5a-native-webrtc-runtime Smartisax LAN Portal native Android libwebrtc DTLS/SRTP runtime gate on top of v0.portal4c
  v0.portal5b-native-webrtc-system-libs Smartisax LAN Portal v0.portal5a repair installing libwebrtc as external system app native libraries
  v0.portal5c-webrtc-software-bitmap-frames Smartisax LAN Portal v0.portal5b repair converting HARDWARE screenshots to software I420 frames
  v0.portal5d-webrtc-bitmap-copy-frames Smartisax LAN Portal v0.portal5c repair using Bitmap.copy for HARDWARE screenshot frames
  v0.portal5e-webrtc-h264-session-control Smartisax LAN Portal v0.portal5d follow-up defaulting browser WebRTC to H264 and adding session cleanup
  v0.portal5f-webrtc-datachannel-input Smartisax LAN Portal v0.portal5e follow-up removing HTTP /api/input and moving remote input to WebRTC DataChannel
  v0.portal5g-webrtc-touch-quality Smartisax LAN Portal v0.portal5f follow-up mapping touch overlay input to display coordinates and raising WebRTC frame-pump quality
  v0.portal5h-webrtc-bitrate-quality Smartisax LAN Portal v0.portal5g follow-up defaulting Portal UI to WebRTC and setting explicit H264 sender bitrate
  v0.portal5i-webrtc-runtime-tuning Smartisax LAN Portal v0.portal5h follow-up adding browser-side runtime WebRTC width/fps/bitrate tuning up to 1080p/30fps
  v0.portal5j-projection-texture-probe Smartisax LAN Portal v0.portal5i follow-up adding MediaProjection texture capture probe and 1080p60 runtime tuning target
  v0.portal5j.1-projection-permission-grant v0.portal5j repair granting Smartisax-only MediaProjection signature permissions through services.jar policy
  v0.portal5j.2-projection-binder-transact v0.portal5j.1 repair replacing blocked IMediaProjectionManager Stub reflection with raw Binder transact token creation
  v0.portal5k-frame-pump-continuity v0.portal5j.2 repair driving SurfaceTextureHelper.forceFrame cadence for projection-texture continuity
  v0.portal5k.1-frame-timestamp-retain v0.portal5k repair wrapping retained texture frames with fresh timestamps before WebRTC capture
  v0.portal5l-touch-photon-move-stream v0.portal5k.1 follow-up adding touch-to-photon marker detection and down/move/up move-stream input
  v0.portal5m-latency-follow-rate v0.portal5l follow-up reducing touch-to-photon measurement skew, DataChannel ack jitter, and Chrome presentation gaps
  v0.portal5n-latency-budget-queue-collapse v0.portal5m follow-up collapsing projection/input queues toward lower touch-to-photon latency
  v0.portal5o-input-frame-boost v0.portal5n follow-up requesting urgent projection frames after touch marker draw and move input
  v0.portal5p-dual-phase-input-boost v0.portal5o follow-up requesting input boosts at injection and marker-draw time
  v0.portal5r-refresh-rate-60-90hz v0.portal5p follow-up moving Portal profiles to 1080/60 plus 1080/90 and retaining input boost tokens until capture
  v0.portal5s-event-time-input-priority v0.portal5p follow-up keeping 60/90Hz while preserving browser pointer event times and prioritizing input-triggered frames
  v0.portal5t-marker-burst-presentation v0.portal5s follow-up keeping a short marker-visible burst of input-priority frames for Chrome presentation/RVFC gap repair
  v0.portal5u-burst-reschedule-presentation v0.portal5s follow-up rescheduling marker-visible burst frames until accepted by the projection frame pump
  v0.portal5v-presentation-cadence v0.portal5u follow-up setting receiver playoutDelayHint=0, motion contentHint, and RTC playout diagnostics for Chrome presentation/RVFC gap repair
  v0.portal5w-quiet-presentation v0.portal5v follow-up suppressing browser DOM/log churn during WebRTC playback and adding RAF main-thread drift diagnostics beside RVFC cadence
  v0.portal5x-presenter-mode v0.portal5w follow-up adding video/canvas/dual presenter modes and canvas cadence diagnostics for Chrome presentation/RVFC gap repair
  v0.portal5y-presentation-transport-pacing v0.portal5x follow-up preserving 90Hz input semantics while pacing VirtualDisplay/WebRTC video transport at 60fps
  v0.portal5z-video-primary-roi-probe v0.portal5y follow-up keeping video as the primary visible presenter and sampling only a marker ROI for RAF touch-to-photon detection
  v0.portal6a-marker-draw-sync v0.portal5z follow-up triggering marker capture boost after the marker view reaches the Android draw pass
  v0.portal6b-draw-urgent-boost v0.portal6a follow-up letting draw-synced marker boosts bypass the normal half-frame input boost spacing
  v0.portal6c-visible-screenbox v0.portal6b follow-up repairing the real Portal page screenBox so WebRTC video is not clipped by size containment
  v0.portal6d-display-wake-guard v0.portal6c follow-up keeping the device display awake during real Portal WebRTC sessions so MediaProjection does not stream black frames
  v0.portal6e-encoder-transport-burst v0.portal6d follow-up clamping 1080p60/90 sender bitrate bursts and late-starting the frame pump after local SDP
  v0.portal6f-presentation-tail-cadence v0.portal6e follow-up repairing RVFC/presentation cadence and 1080/60 marker-visible touch-to-photon tail
  v0.portal6g-rvfc-media-tail v0.portal6f follow-up reducing 1080/60 RVFC/media callback tail clustering with sender dephase and full-frame continuity spacing
  v0.agent0-vision-loop on-device Smartisax Agent MVP with MiMo vision-first planner and DeepSeek text fallback on top of v0.portal6g
  v0.agent0.4-home-onestep-settings-guard v0.agent0.3 follow-up teaching Settings-open goals to use One Step from SmartisaxShell instead of repeated HOME
  v0.agent0.5-reobserve-on-screen-change v0.agent0.4 follow-up moving stale-coordinate recovery into runtime material screen-change reobserve/replan guards
  v0.agent0.6-accessibility-tree v0.agent0.5 follow-up adding compact Accessibility tree observations and a narrow click_node action
  v0.agent0.7-window-preflight v0.agent0.6 follow-up collecting active plus interactive-window Accessibility roots and surfacing provider network/timeout failures
  v0.agent0.8-onestep-a11y-nodes v0.agent0.7 follow-up adding One Step visible-state recovery and dynamic Sidebar app-strip Accessibility nodes
  v0.agent0.9-worker-a11y-targets v0.agent0.8 follow-up reconciling dead Agent workers and surfacing One Step/Settings Accessibility target counts
  v0.agent0.10-finish-target-verify v0.agent0.9 follow-up allowing Settings-open goals to finish when foreground/accessibility confirms Settings is visible
  v0.agent0.11-map-home-native-heading v0.agent0.10 follow-up shipping the MapLibre WebView map home and Native bridge heading provider
  v0.agent0.12-dock-settings-polish v0.agent0.11 follow-up folding Agent/Portal into Settings and polishing dock recenter/collapsed/drag/fullscreen behavior
  v0.agent0.13-dock-quick-toggles v0.agent0.12 follow-up adding a native Dock copy of Smartisan quick switches plus brightness control
  v0.agent0.15-lock-screen-restore v0.agent0.14 follow-up restoring normal lock-screen behavior by removing unconditional ShellActivity screen-on flags
  v0.agent0.16-dock-status-stability v0.agent0.15 follow-up repairing lifecycle status sync, Dock drag rendering, brightness labels, transcript visibility, and torch state ownership
  v0.agent0.16.1-portal-stop-status v0.agent0.16 correction rendering a normal Portal disable as Stopped instead of Error
  v0.kg2-keyguard-noop-on-agent016 KeyguardSmartisan original-certificate no-op boundary gate on live-proven agent0.16.1
  v0.kg2-torch-observer-null-guard KeyguardViewManager torch-observer null guard on live-proven kg2 no-op
  v0.kg2-native-dock-phase1 Kotlin Native Dock Phase 1 candidate on the accepted kg2 Keyguard baseline
  v0.kg2-native-dock-phase1-shadow-repair Native Dock 71/0.7.20 system-version repair for the rejected /data update shadow
  v0.kg2-native-dock-visual-restoration Native Dock visual restoration from current main
  v0.kg2-native-dock-visual-restoration-v74 Native Dock production visual restoration 74/0.7.23
  v0.sidebar-kotlin-rewrite complete Kotlin/functional-core Sidebar rewrite candidate on accepted kg2
  v0.sidebar-kotlin-rewrite.1 minimal observer-driven accessibility compatibility and framework registration retry repair
  v0.sidebar-kotlin-rewrite.2 application-strip reorder persistence and stock-compatible 20-app selection limit
  v0.sidebar-kotlin-rewrite.3 stock-shell visual restoration on top of the .2 interaction tranche
  v0.sidebar-kotlin-rewrite.4 minimal black-background, 5px-padding, and OEM task-cell geometry correction
  v0.sidebar-kotlin-rewrite.5 stock visual-gap correction and three top-tool behavior restoration
  v0.sidebar-oem-restore restore the exact pre-Kotlin kg2 OEM Sidebar APK on the current .5 carrier
  v0.sidebar-top-music.0 native top music player on the live-proven OEM restore carrier
  v0.sidebar-top-music.1 minimal Kotlin callable-reference ABI repair for top-music.0
  v0.sidebar-top-music.2 lyric geometry, blurred backdrop, and FooDisplay dictionary bridge repair
  v0.sidebar-top-music.3 lyrics-first immersive/control visual with bottom-flush draggable progress
  v0.sidebar-top-music.3.1 enum-free OEM Kotlin compatibility repair retaining the .3 visual contract
  v0.sidebar-top-music.3.2 real-device embedded-FLAC lyrics and Smartisan Binder seek bridge repair
  v0.sidebar-top-music.3.3 per-frame smoothstep lyric-motion repair on the physical .3.2 carrier
  v0.sidebar-top-music.3.4 thumb-free thicker backdrop-adaptive progress rail on the physical .3.3 carrier
  v0.musicplayer-darkmode.0 MusicPlayer 8.1.0 night-resource candidate on current physical .3.4
  v0.musicplayer-darkmode.1 MusicPlayer full rebuilt-resource-tree closure repair on live-proven .3.4
  v0.musicplayer-darkmode.2 MusicPlayer targeted queue/header/playback/icon night polish on current physical .1
  v0.musicplayer-darkmode.3 MusicPlayer queue shared color plus narrow night-only OEM runtime adaptation on current physical .2
  v0.media1-qcom-extractor-fallback disable public QCOM extractor plugin names while retaining byte-identical .no rollback payloads
  v0.24-cleaner-apk-only-locale-prune latest eleven APK-only language-prune candidate
  v0.25-settings-noop-on-v0.24  SettingsSmartisan no-op gate rebased on live-verified v0.24
  systemui-certprobe-noop-on-v0.24 SmartisanSystemUI no-op gate rebased on live-verified v0.24
  v0.22-all-apk-only-locale-prune combined ten APK-only language-prune candidate
  v0.6-settings-noop             SettingsSmartisan no-op live gate
  systemui-certprobe-noop        SmartisanSystemUI no-op live gate

This script is read-only. It checks expected sparse-image hashes, rollback
readiness, latest offline PASS reports, verifier scripts, and current adb or
fastboot state. It never flashes, reboots, erases misc, or changes /data.
USAGE
}

case "$variant" in
  -h|--help|help)
    usage
    exit 0
    ;;
  v0.12|v0.12-framework-res-noop)
    variant="v0.12-framework-res-noop"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.12-framework-res-noop-exact-current.sparse.img"
    image_hash="d5c63890f27f6609b09667cc0bee0dd4b55c5c335abeb530650c16fbce9d94d9"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.12-framework-res-noop.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.12-framework-res-noop"
    report_pattern="verify-v0.12-offline-image-*.txt"
    report_required_regex='system_b[[:space:]]+image=26c9255a0ec2b397b7c88292d82916ce611c5c08f60dd7a7305476f74bf77fa0[[:space:]]+sparse_slice=26c9255a0ec2b397b7c88292d82916ce611c5c08f60dd7a7305476f74bf77fa0'
    live_verify="tools/r2-verify-v0.12-framework-res-noop.sh --read-only"
    gate_note="recommended next live gate before any framework/product language hard-prune flash"
    ;;
  v0.10|v0.10-framework-locale-prune)
    variant="v0.10-framework-locale-prune"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.10-framework-locale-prune-exact-current.sparse.img"
    image_hash="62f5006f0c55c71bb405c0b300aa286579bb49a4687c5511a29bf85f98b28cae"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.10-framework-locale-prune.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.10-framework-locale-prune"
    report_pattern="verify-v0.10-offline-image-*.txt"
    report_required_regex='product_b[[:space:]]+image=78eb6f500ccf0a719629db206dd140aaf5dd45a5861caee5c829fe024ddd19b2[[:space:]]+sparse_slice=78eb6f500ccf0a719629db206dd140aaf5dd45a5861caee5c829fe024ddd19b2'
    live_verify="tools/r2-verify-v0.10-framework-locale-prune.sh --read-only"
    gate_note="RED language hard-prune candidate; use only after v0.12 live PASS"
    ;;
  v0.11|v0.11-native-darkmode|v0.11-native-darkmode-integration)
    variant="v0.11-native-darkmode"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.11-native-darkmode-exact-current.sparse.img"
    image_hash="a0afc5b979db769137a01d581848b3d30f653197665f5ce0958b4b2809a05ebb"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.11-native-darkmode.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.11-native-darkmode"
    report_pattern="verify-v0.11-native-darkmode-offline-image-*.txt"
    report_required_regex='system_ext_b[[:space:]]+image=0d5990969cf74e5c0073e1819862688bf20a406d4d41dd8242175f4ac5575aae[[:space:]]+sparse_slice=0d5990969cf74e5c0073e1819862688bf20a406d4d41dd8242175f4ac5575aae'
    live_verify="tools/r2-verify-v0.11-native-darkmode.sh --read-only"
    gate_note="native dark-mode behavior candidate; both SettingsSmartisan and SmartisanSystemUI no-op gates are live-proven, but this behavior image is not live-tested yet"
    ;;
  v0.11.1|v0.11.1-native-darkmode-settings-row)
    variant="v0.11.1-native-darkmode-settings-row"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.11.1-native-darkmode-settings-row-exact-current.sparse.img"
    image_hash="2f1a4d8b8579551bf04246d00099f15c5c5a42146336cd6a00d129bbcffb8fa0"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.11.1-native-darkmode-settings-row.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.11.1-native-darkmode-settings-row"
    report_pattern="verify-v0.11.1-native-darkmode-settings-row-offline-image-*.txt"
    report_required_regex='system_ext_b[[:space:]]+image=3f994cb1a7f2e82af007969ce7035e0ded83da90a0bef20f6142ac7e303c4f6a[[:space:]]+sparse_slice=3f994cb1a7f2e82af007969ce7035e0ded83da90a0bef20f6142ac7e303c4f6a'
    live_verify="tools/r2-verify-v0.11.1-native-darkmode-settings-row.sh --read-only"
    gate_note="native dark-mode follow-up candidate; fixes v0.11 SettingsSmartisan brightness-row reachability on Darwin/R2 while keeping the live-proven UiMode/SystemUI behavior"
    ;;
  v0.26a|v0.26a-launcher-entry-hide)
    variant="v0.26a-launcher-entry-hide"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.26a-launcher-entry-hide-exact-current.sparse.img"
    image_hash="8f540a3437f3b53e09b18bf0b69c29545e1ee7f5ae10385e184369131271df8e"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.26a-launcher-entry-hide.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.26a-launcher-entry-hide"
    report_pattern="verify-v0.26a-launcher-entry-hide-offline-image-*.txt"
    report_required_regex='system_b[[:space:]]+image=2d11d0fe070e0742cb78d5ed32c4a0a112dedfcaa258539852fa6e51c0450284[[:space:]]+sparse_slice=2d11d0fe070e0742cb78d5ed32c4a0a112dedfcaa258539852fa6e51c0450284'
    live_verify="tools/r2-verify-v0.26a-launcher-entry-hide.sh --read-only"
    gate_note="manifest-only launcher entry hide for VideoPlayer, ScreenRecorderSmartisan, and QuickSearchBoxSmartisan on top of live-verified v0.11.1; not flashed or live-verified yet"
    ;;
  v0.26a.1|v0.26a.1-launcher-entry-hide-v2cert)
    variant="v0.26a.1-launcher-entry-hide-v2cert"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.26a.1-launcher-entry-hide-v2cert-exact-current.sparse.img"
    image_hash="bf5d8aacddfc5a2844a00f05ea7ce905ef98cba58b53e6434bb63fb41bfe69d9"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.26a-launcher-entry-hide.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.26a.1-launcher-entry-hide-v2cert"
    report_pattern="verify-v0.26a.1-launcher-entry-hide-v2cert-offline-image-*.txt"
    report_required_regex='system_b[[:space:]]+image=92336395dea0f70b9c4252a963595aa4cef442945d633f69f75cf13e90df98e7[[:space:]]+sparse_slice=92336395dea0f70b9c4252a963595aa4cef442945d633f69f75cf13e90df98e7'
    live_verify="tools/r2-verify-v0.26a.1-launcher-entry-hide-v2cert.sh --read-only"
    gate_note="v2 signing-block carrier fix for the v0.26a manifest-only launcher entry hide; v0.26a booted but PackageManager rejected the edited APKs during certificate collection"
    ;;
  v0.26a.2|v0.26a.2-launcher-entry-hide-v2cert-cachebump)
    variant="v0.26a.2-launcher-entry-hide-v2cert-cachebump"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.26a.2-launcher-entry-hide-v2cert-cachebump-exact-current.sparse.img"
    image_hash="a96006fcd6c53b82aa3638411e01a36ce0bb92b02737aa5351fdd8827578e792"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.26a.2-launcher-entry-hide-v2cert-cachebump.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.26a.2-launcher-entry-hide-v2cert-cachebump"
    report_pattern="verify-v0.26a.2-launcher-entry-hide-v2cert-cachebump-offline-image-*.txt"
    report_required_regex='system_b[[:space:]]+image=5282661df53643800601e816882b31113b96991340d701c1598feefa89285ae7[[:space:]]+sparse_slice=5282661df53643800601e816882b31113b96991340d701c1598feefa89285ae7'
    live_verify="tools/r2-verify-v0.26a.2-launcher-entry-hide-v2cert-cachebump.sh --read-only"
    gate_note="v0.26a.1 v2 signing-block carrier fix plus package directory mtime bump so PackageCacher ignores stale pre-ROM ParsedPackage cache and reparses the launcher-hidden manifests"
    ;;
  v0.26b|v0.26b-sara-launcher-entry-hide-v2cert-cachebump)
    variant="v0.26b-sara-launcher-entry-hide-v2cert-cachebump"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.26b-sara-launcher-entry-hide-v2cert-cachebump-exact-current.sparse.img"
    image_hash="599578445026fbf8d35edffc014b71e7507eba9ce2921a82d0d298465e020ff1"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.26b-sara-launcher-entry-hide-v2cert-cachebump.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.26b-sara-launcher-entry-hide-v2cert-cachebump"
    report_pattern="verify-v0.26b-sara-launcher-entry-hide-v2cert-cachebump-offline-image-*.txt"
    report_required_regex='system_b[[:space:]]+image=59dfbf3e5c15f95ee15b32624dd6fd03efd38a0f35325611c63b66da473e5fca[[:space:]]+sparse_slice=59dfbf3e5c15f95ee15b32624dd6fd03efd38a0f35325611c63b66da473e5fca'
    live_verify="tools/r2-verify-v0.26b-sara-launcher-entry-hide-v2cert-cachebump.sh --read-only"
    gate_note="Sara/VoiceAssistant manifest-only launcher entry hide on top of live-verified v0.26a.2; keeps v2 signing-block carrier and bumps the VoiceAssistant package directory mtime for PackageCacher"
    ;;
  v0.26c|v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump)
    variant="v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump-exact-current.sparse.img"
    image_hash="fa78ad42e8e8e367a61339d7bf28e4b94dba402bdfb02a944c317a1eda76c5e1"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump"
    report_pattern="verify-v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump-offline-image-*.txt"
    report_required_regex='system_b[[:space:]]+image=c0aaf672f208cf11d8849d1459b5eef571a1710e21d8672e62c45725c012f945[[:space:]]+sparse_slice=c0aaf672f208cf11d8849d1459b5eef571a1710e21d8672e62c45725c012f945'
    live_verify="tools/r2-verify-v0.26c-sidebar-launcher-entry-hide-v2cert-cachebump.sh --read-only"
    gate_note="Sidebar/One Step manifest-only launcher entry hide on top of live-verified v0.26b; preserves SidebarService, providers, explicit SettingActivity resolution, and sidebar windows while bumping the Sidebar package directory mtime for PackageCacher"
    ;;
  v0.27|v0.27-cloud-service-debloat)
    variant="v0.27-cloud-service-debloat"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.27-cloud-service-debloat-exact-current.sparse.img"
    image_hash="11f5c3d74d2468270e06cb929ea9482f9af761c9275a074df5a78cc55fa13cb1"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.27-cloud-service-debloat.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.27-cloud-service-debloat"
    report_pattern="verify-v0.27-cloud-service-debloat-offline-image-*.txt"
    report_required_regex='system_b[[:space:]]+image=e81e02caa9009b74138860f5c8c51ef66401ad863c119572d5cb97a574038bad[[:space:]]+sparse_slice=e81e02caa9009b74138860f5c8c51ef66401ad863c119572d5cb97a574038bad'
    live_verify="tools/r2-verify-v0.27-cloud-service-debloat.sh --read-only"
    gate_note="Smartisan cloud service hard-ROM debloat on top of live-verified v0.26c; final live package absence may require a separate explicit /data cleanup because com.smartisanos.cloudsync is currently an updated-system /data/app package"
    ;;
  v0.28|v0.28-wallet-handshaker-debloat)
    variant="v0.28-wallet-handshaker-debloat"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.28-wallet-handshaker-debloat-exact-current.sparse.img"
    image_hash="705c42c5b639ed9f08e8555749e6b7abaf9d281a2f7f2324e2ef29ceec561728"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.28-wallet-handshaker-debloat.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.28-wallet-handshaker-debloat"
    report_pattern="verify-v0.28-wallet-handshaker-debloat-offline-image-*.txt"
    report_required_regex='system_b[[:space:]]+image=334f7e32491c2a43f524d3112807c19cf6f104a20fae2d2eb9f749aee9b73daf[[:space:]]+sparse_slice=334f7e32491c2a43f524d3112807c19cf6f104a20fae2d2eb9f749aee9b73daf'
    live_verify="tools/r2-verify-v0.28-wallet-handshaker-debloat.sh --read-only-pre-clean"
    gate_note="Wallet and HandShaker hard-ROM debloat on top of live-verified v0.27; final Wallet absence may require a separate explicit /data cleanup because com.smartisanos.wallet is currently an updated-system /data/app package"
    ;;
  v0.29|v0.29-sidebar-topbar-hide)
    variant="v0.29-sidebar-topbar-hide"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.29-sidebar-topbar-hide-exact-current.sparse.img"
    image_hash="a8207ee148946057fc2d9c00780b2939c8307f7b0b88ae2b4bc304cfb39892d9"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.29-sidebar-topbar-hide.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.29-sidebar-topbar-hide"
    report_pattern="verify-v0.29-sidebar-topbar-hide-offline-image-*.txt"
    report_required_regex='topbar_slot_preserved=ok'
    live_verify="tools/r2-verify-v0.29-sidebar-topbar-hide.sh --read-only"
    gate_note="Sidebar/One Step topbar cleanup on top of live-verified v0.28; deletes the stock topbar buttons/text and removes their code bindings while preserving the blank topbar slot and Sidebar drag/status switching surfaces"
    ;;
  v0.31|v0.31-webview-stock-near-noop)
    variant="v0.31-webview-stock-near-noop"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.31-webview-stock-near-noop-exact-current.sparse.img"
    image_hash="c187b050ced604d3ba52cee0dd36b4a8a17f9a0d1c8b4ae78b0fde0ea44384ae"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.31-webview-stock-near-noop.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.31-webview-stock-near-noop"
    report_pattern="verify-v0.31-webview-stock-near-noop-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE'
    live_verify="tools/r2-verify-v0.31-webview-stock-near-noop.sh --read-only"
    gate_note="stock WebView provider near-noop gate on top of live-verified v0.29; keeps /product/app/webview/webview.apk byte-identical and bumps only the WebView package directory mtime for PackageCacher/WebViewUpdateService validation"
    ;;
  v0.32|v0.32-browserchrome-stock-near-noop)
    variant="v0.32-browserchrome-stock-near-noop"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.32-browserchrome-stock-near-noop-exact-current.sparse.img"
    image_hash="7b2ce1ccdab66a303fffd54d2dff8f940851672a8a97936c51874a5c28cc9795"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.32-browserchrome-stock-near-noop.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.32-browserchrome-stock-near-noop"
    report_pattern="verify-v0.32-browserchrome-stock-near-noop-offline-image-*.txt"
    report_required_regex='browser_apk_bytes=stock'
    live_verify="tools/r2-verify-v0.32-browserchrome-stock-near-noop.sh --read-only"
    gate_note="stock BrowserChrome near-noop gate on top of live-verified v0.29; patches only system_b package directory mtime while keeping BrowserChrome.apk byte-identical. This is a no-op gate before any BrowserChrome behavior replacement."
    ;;
  v0.33|v0.33-system-b-grow-noop)
    variant="v0.33-system-b-grow-noop"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.33-system-b-grow-noop.sparse.img"
    image_hash="39e39965290b68a8980df8eaa090c2440000967f2f80648dc6a7316753165767"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.33-system-b-grow-noop.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.33-system-b-grow-noop"
    report_pattern="verify-v0.33-system-b-grow-noop-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE'
    live_verify="tools/r2-verify-v0.33-system-b-grow-noop.sh --read-only"
    gate_note="dynamic partition/footer no-content growth gate on top of live-verified v0.31; grows system_b by 128 MiB and moves the AVB footer while keeping ext4 block count, APKs, and critical files byte-identical. This does not yet make /system df larger."
    ;;
  v0.34|v0.34-system-b-ext4-grow-fec)
    variant="v0.34-system-b-ext4-grow-fec"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.34-system-b-ext4-grow-fec.sparse.img"
    image_hash="bd795e1a91e4e3d6108bb989cd03cc1511fa2487cde1bd28bb0e857148b99232"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.34-system-b-ext4-grow-fec.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.34-system-b-ext4-grow-fec"
    report_pattern="verify-v0.34-system-b-ext4-grow-fec-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_FEC'
    report_required_regex_extra='FEC num roots:[[:space:]]+2'
    live_verify="tools/r2-verify-v0.34-system-b-ext4-grow-fec.sh --read-only"
    gate_note="FEC-preserving ext4 capacity gate on top of live-verified v0.33; keeps system_b partition size at 3183276032 bytes, grows ext4 to 3132964864 bytes, and rebuilds the hashtree footer with Android FEC roots=2. This is the first /system df-capacity growth test and still requires explicit flash confirmation."
    ;;
  v0.35|v0.35-webview-m150-system-provider)
    variant="v0.35-webview-m150-system-provider"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.35-webview-m150-system-provider.sparse.img"
    image_hash="e3e122faec2c01e1c710e9ad4661bbfd2c072573aa0e398eeb7afb5fa57c06ed"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.35-webview-m150-system-provider.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.35-webview-m150-system-provider"
    report_pattern="verify-v0.35-webview-m150-system-provider-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V035_WEBVIEW_SYSTEM_PROVIDER'
    report_required_regex_extra='product_public_webview=absent'
    live_verify="tools/r2-verify-v0.35-webview-m150-system-provider.sh --read-only"
    gate_note="first donor-backed WebView modernization candidate on top of live-verified v0.34; installs source-built M150 stock-carrier com.android.webview under /system/app/webview, hides the old product WebView APK from scanning, keeps BrowserChrome/framework provider config unchanged, and rebuilds system_b/product_b FEC footers. High-risk provider replacement; explicit flash confirmation required."
    ;;
  v0.35.1|v0.35.1-webview-m150-browserchrome-deodex)
    variant="v0.35.1-webview-m150-browserchrome-deodex"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.35.1-webview-m150-browserchrome-deodex.sparse.img"
    image_hash="c86a1f734ebb243d279291023a2427c2c0d0cf183d99aec8e8bf6af8573e9559"
    verifier="${ROOT_DIR}/tools/r2-hardrom-build-v0.35.1-webview-m150-browserchrome-deodex.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.35.1-webview-m150-browserchrome-deodex"
    report_pattern="verify-v0.35.1-webview-m150-browserchrome-deodex-offline-manual-*.txt"
    report_required_regex='result=PASS_MANUAL_OFFLINE_V0351_BROWSERCHROME_DEODEX'
    report_required_regex_extra='BrowserChrome/oat: File not found|BrowserChrome/oat/arm64/BrowserChrome.odex: File not found'
    live_verify="tools/r2-verify-v0.35-webview-m150-system-provider.sh --read-only && tools/r2-browser-webview-live-state-audit.sh"
    gate_note="v0.35 follow-up candidate: keeps the M150 system WebView provider and stock BrowserChrome APK unchanged, removes BrowserChrome prebuilt oat/vdex that caused renderer SIGABRT/white-page loading, bumps the BrowserChrome package directory mtime, and rebuilds system_b FEC. BrowserChrome functional repro must be repeated after flash."
    ;;
  v0.35.2|v0.35.2-webview-m150-clean-product-residue)
    variant="v0.35.2-webview-m150-clean-product-residue"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.35.2-webview-m150-clean-product-residue.sparse.img"
    image_hash="977f753dee7b84adc7218f5f0f4a8fd7b4403e8e39b24c77da013c8c6b7ec2f5"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.35.2-webview-m150-clean-product-residue.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.35.2-webview-m150-clean-product-residue"
    report_pattern="verify-v0.35.2-webview-m150-clean-product-residue-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0352_WEBVIEW_PRODUCT_RESIDUE_CLEAN'
    report_required_regex_extra='product_webview_dir=absent'
    live_verify="tools/r2-verify-v0.35.2-webview-m150-clean-product-residue.sh --read-only && tools/r2-browser-webview-live-state-audit.sh"
    gate_note="v0.35.1 follow-up candidate: keeps the M150 system WebView provider and BrowserChrome deodex fix unchanged, removes the old /product/app/webview hidden stock backup plus stale oat/vdex tree, and rebuilds product_b FEC. After flash, repeat WebView provider, stock BrowserChrome, Big Bang, and third-party embedded WebView tests."
    ;;
  v0.36.1|v0.36.1-smartisax-shell-debloat-arsc-align)
    variant="v0.36.1-smartisax-shell-debloat-arsc-align"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.36.1-smartisax-shell-debloat-arsc-align.sparse.img"
    image_hash="1dc67299b86a4dde63dc44d2620ce1fe6b6421790bdec082fb12c4c32cc83c03"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.36-smartisax-shell-debloat.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.36.1-smartisax-shell-debloat-arsc-align"
    report_pattern="verify-v0.36.1-smartisax-shell-debloat-arsc-align-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V036_SMARTISAX_SHELL_DEBLOAT'
    report_required_regex_extra='smartisax_resources_arsc_layout=ok|removed_paths=ok count=19'
    live_verify="VARIANT=v0.36.1-smartisax-shell-debloat-arsc-align tools/r2-verify-v0.36-smartisax-shell-debloat.sh --read-only && tools/r2-browser-webview-live-state-audit.sh"
    gate_note="v0.36 follow-up: keeps the same Smartisax browser/Home system shell and user-selected debloat set, but fixes the target R+ PackageManager parse failure by storing and 4-byte aligning Smartisax resources.arsc. After flash, verify Smartisax PackageManager registration, resolver surfaces, stock BrowserChrome, Big Bang, and WebView."
    ;;
  v0.37a|v0.37a-textboom-live-system-base)
    variant="v0.37a-textboom-live-system-base"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.37a-textboom-live-system-base.sparse.img"
    image_hash="537774d5c54358c893c51d2d8c68e6ab93a6340ddf6b8faba9aba0630cb65bfa"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.37a-textboom-live-system-base.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.37a-textboom-live-system-base"
    report_pattern="verify-v0.37a-textboom-live-system-base-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V037A_TEXTBOOM_LIVE_SYSTEM_BASE'
    report_required_regex_extra='textboom_apk_contract=ok'
    live_verify="tools/r2-verify-v0.37a-textboom-live-system-base.sh --read-only-pre-clean"
    gate_note="TextBoom OCR groundwork on top of live-verified v0.36.1: promotes the live v3.2.2 TextBoom APK byte-for-byte into /system/app/TextBoom without manifest/code/resource edits, preserving its v1/JAR signature. The active /data/app updated-system shadow is expected to remain until a separate explicitly confirmed PackageManager cleanup."
    ;;
  v0.37b|v0.37b-textboom-live-system-libs-deodex)
    variant="v0.37b-textboom-live-system-libs-deodex"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.37b-textboom-live-system-libs-deodex.sparse.img"
    image_hash="f8569f4a2a878e7a31ffb54dc352d2a4ccbd304facbd14f3d0fbec7b06a60b04"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.37b-textboom-live-system-libs-deodex.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.37b-textboom-live-system-libs-deodex"
    report_pattern="verify-v0.37b-textboom-live-system-libs-deodex-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V037B_TEXTBOOM_LIVE_SYSTEM_LIBS_DEODEX'
    report_required_regex_extra='textboom_system_libs=ok count=13'
    live_verify="tools/r2-verify-v0.37b-textboom-live-system-libs-deodex.sh --read-only-pre-repair"
    gate_note="v0.37a follow-up: keeps the live TextBoom v3.2.2 system APK unchanged, adds its 13 32-bit native libraries under /system/app/TextBoom/lib/arm, removes stale stock TextBoom oat/vdex, and rebuilds system_b FEC. The active /data/app updated-system shadow is expected to remain until a separate explicitly confirmed shadow repair."
    ;;
  v0.39|v0.39-sidebar-font-ocr-deleted)
    variant="v0.39-sidebar-font-ocr-deleted"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.39-sidebar-font-ocr-deleted.sparse.img"
    image_hash="a3672c3d32e7acedaf83051b289df86c729e91eb3e24f4e958b3fa4b42560f79"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.39-sidebar-font-ocr-deleted.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.39-sidebar-font-ocr-deleted"
    report_pattern="verify-v0.39-sidebar-font-ocr-deleted-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V039_SIDEBAR_FONT_OCR_DELETED'
    report_required_regex_extra='sidebar_font_ocr_code_deleted=ok|textboom_lib_arm_retained=ok'
    live_verify="tools/r2-verify-v0.39-sidebar-font-ocr-deleted.sh --read-only && tools/r2-browser-webview-live-state-audit.sh"
    gate_note="Sidebar/One Step font OCR code-deletion candidate on top of the live TextBoom/WebView baseline: removes BoomFontActivity/FontResultActivity manifest declarations, Sidebar open/font classes, Sidebar-local Intsig SDK copy, IdentifyFontView, METHOD_FONT_REQUEST -> FontUtils reachability, and stale type=1 tool-button mapping while preserving TextBoom v3.2.2, M150 WebView, BrowserChrome, Smartisax, and Sidebar service/window contracts."
    ;;
  v0.40|v0.40-textboom-ppocr-noop-adapter)
    variant="v0.40-textboom-ppocr-noop-adapter"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.40-textboom-ppocr-noop-adapter.sparse.img"
    image_hash="e1dd20fb38d7e8e49b7e111d8a92c59e1142a1bd6fe992cb1fb752a51e54ab7b"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.40-textboom-ppocr-noop-adapter.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.40-textboom-ppocr-noop-adapter"
    report_pattern="verify-v0.40-textboom-ppocr-noop-adapter-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V040_TEXTBOOM_PPOCR_NOOP_ADAPTER'
    report_required_regex_extra='textboom_ppocr_noop_adapter_semantics=ok|textboom_lib_arm_retained=ok'
    live_verify="tools/r2-verify-v0.40-textboom-ppocr-noop-adapter.sh --read-only"
    gate_note="TextBoom PP-OCR integration package/cache gate on top of live-verified v0.39: switches BoomOcrActivity and BoomAccessOcrActivity from CsOcr to LocalPpOcrApi no-op while keeping legacy CsOcr/com.intsig present and preserving Sidebar/WebView/Smartisax."
    ;;
  v0.41|v0.41-textboom-ppocr-runtime-adapter)
    variant="v0.41-textboom-ppocr-runtime-adapter"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.41-textboom-ppocr-runtime-adapter.sparse.img"
    image_hash="f65fd372c8ac4642d8ed0ead7abe8535f904f740a6020b19019590ef3eacbce4"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.41-textboom-ppocr-runtime-adapter.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.41-textboom-ppocr-runtime-adapter"
    report_pattern="verify-v0.41-textboom-ppocr-runtime-adapter-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V041_TEXTBOOM_PPOCR_RUNTIME_ADAPTER'
    report_required_regex_extra='textboom_ppocr_runtime_adapter_semantics=ok|textboom_runtime_libs_in_image=ok count=4'
    live_verify="tools/r2-verify-v0.41-textboom-ppocr-runtime-adapter.sh --read-only"
    gate_note="TextBoom real local OCR runtime gate on top of live-proven v0.39: switches image OCR entry points to LocalPpOcrApi backed by official PP-OCRv6 small ONNX models, onnxruntime-android 1.21.1, and OpenCV 4.9.0 while still retaining legacy CsOcr/com.intsig/ocr_key until live OCR quality and stability pass."
    ;;
  v0.41.1|v0.41.1-textboom-ppocr-runtime-arm32-libs)
    variant="v0.41.1-textboom-ppocr-runtime-arm32-libs"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.41.1-textboom-ppocr-runtime-arm32-libs.sparse.img"
    image_hash="1517f5acc76554b8537938daf99938ad6d17916088c4e8e73c787fc1007eee58"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.41.1-textboom-ppocr-runtime-arm32-libs.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.41.1-textboom-ppocr-runtime-arm32-libs"
    report_pattern="verify-v0.41.1-textboom-ppocr-runtime-arm32-libs-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0411_TEXTBOOM_PPOCR_RUNTIME_ARM32_LIBS'
    report_required_regex_extra='arm32-libopencv_java4.so|arm32-libonnxruntime.so'
    live_verify="tools/r2-verify-v0.41.1-textboom-ppocr-runtime-arm32-libs.sh --read-only"
    gate_note="TextBoom PP-OCR runtime ABI fix on top of flashed v0.41: keeps the v0.41 TextBoom APK hash stable and adds 32-bit libonnxruntime, libonnxruntime4j_jni, and libopencv_java4 under /system/app/TextBoom/lib/arm for TextBoom's armeabi-v7a app_process32 runtime."
    ;;
  v0.42|v0.42-textboom-ppocr-preview-path)
    variant="v0.42-textboom-ppocr-preview-path"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.42-textboom-ppocr-preview-path.sparse.img"
    image_hash="8a1b8ade7eec8873f650c2257224493679f679cf3103c1bc0fadb458c7bb1722"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.42-textboom-preview-path.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.42-textboom-ppocr-preview-path"
    report_pattern="verify-v0.42-textboom-ppocr-preview-path-offline-image-*.txt"
    report_required_regex='PASS_OFFLINE_IMAGE_V042_TEXTBOOM_PPOCR_PREVIEW_PATH'
    live_verify="tools/r2-verify-v0.42-textboom-preview-path.sh --read-only"
    gate_note="v0.41.1 follow-up that moves TextBoom result-page preview storage from /sdcard/.boom to TextBoom app-specific external storage while retaining PP-OCR runtime/libs."
    ;;
  v0.42.1|v0.42.1-textboom-ppocr-preview-media-path)
    variant="v0.42.1-textboom-ppocr-preview-media-path"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.42.1-textboom-ppocr-preview-media-path.sparse.img"
    image_hash="27767d12828eaf0628290a49ca7391007f7fad6d631db97f3f345c8ed40260e1"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.42-textboom-preview-path.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.42.1-textboom-ppocr-preview-media-path"
    report_pattern="verify-v0.42.1-textboom-ppocr-preview-media-path-offline-image-*.txt"
    report_required_regex='PASS_OFFLINE_IMAGE_V0421_TEXTBOOM_PPOCR_PREVIEW_MEDIA_PATH'
    live_verify="VARIANT=v0.42.1-textboom-ppocr-preview-media-path NEW_OCR_DIR=/Android/media/com.smartisanos.textboom/.boom RESULT_READ_ONLY=PASS_READ_ONLY_V0421_TEXTBOOM_PPOCR_PREVIEW_MEDIA_PATH tools/r2-verify-v0.42-textboom-preview-path.sh --read-only"
    gate_note="v0.42 follow-up after live Android/data ENOENT: moves TextBoom result-page preview storage from /sdcard/.boom to /sdcard/Android/media/com.smartisanos.textboom/.boom while retaining the v0.41.1 PP-OCR runtime/libs."
    ;;
  v0.42.2|v0.42.2-textboom-ppocr-preview-save-before-ocr)
    variant="v0.42.2-textboom-ppocr-preview-save-before-ocr"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.42.2-textboom-ppocr-preview-save-before-ocr.sparse.img"
    image_hash="e74e76960e15eb9a608742cafdf1bbfda597b9277f922ed019c6b525f328cb40"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.42-textboom-preview-path.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.42.2-textboom-ppocr-preview-save-before-ocr"
    report_pattern="verify-v0.42.2-textboom-ppocr-preview-save-before-ocr-offline-image-*.txt"
    report_required_regex='PASS_OFFLINE_IMAGE_V0422_TEXTBOOM_PPOCR_PREVIEW_SAVE_BEFORE_OCR'
    live_verify="VARIANT=v0.42.2-textboom-ppocr-preview-save-before-ocr NEW_OCR_DIR=/Android/media/com.smartisanos.textboom/.boom RESULT_READ_ONLY=PASS_READ_ONLY_V0422_TEXTBOOM_PPOCR_PREVIEW_SAVE_BEFORE_OCR tools/r2-verify-v0.42-textboom-preview-path.sh --read-only"
    gate_note="v0.42.1 follow-up after live Android/media ENOENT: keeps the Android/media preview path and patches BoomOcrActivity.dealSaveBitmapResult to save imageboom.jpg before LocalPpOcrApi starts PP-OCR."
    ;;
  v0.43a|v0.43a-textboom-csocr-intsig-delete)
    variant="v0.43a-textboom-csocr-intsig-delete"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.43a-textboom-csocr-intsig-delete.sparse.img"
    image_hash="5384e2964de7105db2adbf26d42ae0529af26ce4d0666b97a062578762a7f097"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.42-textboom-preview-path.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.43a-textboom-csocr-intsig-delete"
    report_pattern="verify-v0.43a-textboom-csocr-intsig-delete-offline-image-*.txt"
    report_required_regex='PASS_OFFLINE_IMAGE_V043A_TEXTBOOM_CSOCR_INTSIG_DELETE'
    report_required_regex_extra='textboom.apk_preview_path=ok|system_b_avb_fec=ok'
    live_verify="VARIANT=v0.43a-textboom-csocr-intsig-delete NEW_OCR_DIR=/Android/media/com.smartisanos.textboom/.boom EXPECT_LEGACY_CSOCR_REMOVED=1 EXPECT_OCR_KEY_REMOVED=1 RESULT_READ_ONLY=PASS_READ_ONLY_V043A_TEXTBOOM_CSOCR_INTSIG_DELETE tools/r2-verify-v0.42-textboom-preview-path.sh --read-only"
    gate_note="v0.42.2 follow-up that keeps PP-OCR runtime and preview-save behavior while deleting TextBoom legacy CsOcr smali, TextBoom-local Intsig smali, manifest ocr_key, and the CSOCR error-log prefix."
    ;;
  v0.43b|v0.43b-textboom-csocr-intsig-delete-manifest-retained)
    variant="v0.43b-textboom-csocr-intsig-delete-manifest-retained"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.43b-textboom-csocr-intsig-delete-manifest-retained.sparse.img"
    image_hash="e88559e276cb9c4fec68f63687af90bee937dde04e05ec6a7320b6d0645e226c"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.42-textboom-preview-path.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.43b-textboom-csocr-intsig-delete-manifest-retained"
    report_pattern="verify-v0.43b-textboom-csocr-intsig-delete-manifest-retained-offline-image-*.txt"
    report_required_regex='PASS_OFFLINE_IMAGE_V043B_TEXTBOOM_CSOCR_INTSIG_DELETE_MANIFEST_RETAINED'
    report_required_regex_extra='textboom.apk_preview_path=ok|system_b_avb_fec=ok'
    live_verify="VARIANT=v0.43b-textboom-csocr-intsig-delete-manifest-retained NEW_OCR_DIR=/Android/media/com.smartisanos.textboom/.boom EXPECT_LEGACY_CSOCR_REMOVED=1 EXPECT_OCR_KEY_REMOVED=0 TEXTBOOM_PRIMARY_CPU_ABI=arm64-v8a RESULT_READ_ONLY=PASS_READ_ONLY_V043B_TEXTBOOM_CSOCR_INTSIG_DELETE_MANIFEST_RETAINED tools/r2-verify-v0.42-textboom-preview-path.sh --read-only"
    gate_note="v0.43a repair that keeps the original AndroidManifest.xml/ocr_key package parse boundary, changes only classes2.dex, and deletes TextBoom legacy CsOcr/Intsig code while preserving v0.42.2 PP-OCR preview-save behavior."
    ;;
  v0.43c|v0.43c-textboom-force-arm32-abi)
    variant="v0.43c-textboom-force-arm32-abi"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.43c-textboom-force-arm32-abi.sparse.img"
    image_hash="0b42d185cfdc187b1065be15a3b0cf897be85dd05dceac9569e03341dda9ace2"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.42-textboom-preview-path.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.43c-textboom-force-arm32-abi"
    report_pattern="verify-v0.43c-textboom-force-arm32-abi-offline-image-*.txt"
    report_required_regex='PASS_OFFLINE_IMAGE_V043C_TEXTBOOM_FORCE_ARM32_ABI'
    report_required_regex_extra='textboom.apk_preview_path=ok|system_b_avb_fec=ok|arm64-lib-dir[[:space:]]+absent'
    live_verify="VARIANT=v0.43c-textboom-force-arm32-abi NEW_OCR_DIR=/Android/media/com.smartisanos.textboom/.boom EXPECT_LEGACY_CSOCR_REMOVED=1 EXPECT_OCR_KEY_REMOVED=0 TEXTBOOM_ARM64_LIBS_EXPECTED=0 TEXTBOOM_PRIMARY_CPU_ABI=armeabi-v7a RESULT_READ_ONLY=PASS_READ_ONLY_V043C_TEXTBOOM_FORCE_ARM32_ABI tools/r2-verify-v0.42-textboom-preview-path.sh --read-only"
    gate_note="v0.43b ABI-control gate that removes APK-internal lib/arm64-v8a entries plus /system/app/TextBoom/lib/arm64 while retaining manifest ocr_key, CsOcr/Intsig deletion, and v0.42.2 PP-OCR preview-save behavior."
    ;;
  v0.43d|v0.43d-textboom-codepath-arm32-abi)
    variant="v0.43d-textboom-codepath-arm32-abi"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.43d-textboom-codepath-arm32-abi.sparse.img"
    image_hash="c9c2d6013a933f5fcf1374bcb0c1df6940c4110d3ae138192236cf5865801bc2"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.42-textboom-preview-path.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.43d-textboom-codepath-arm32-abi"
    report_pattern="verify-v0.43d-textboom-codepath-arm32-abi-offline-image-*.txt"
    report_required_regex='PASS_OFFLINE_IMAGE_V043D_TEXTBOOM_CODEPATH_ARM32_ABI'
    report_required_regex_extra='textboom-old-public-apk[[:space:]]+absent[[:space:]]+/system/app/TextBoom/TextBoom.apk'
    live_verify="VARIANT=v0.43d-textboom-codepath-arm32-abi NEW_OCR_DIR=/Android/media/com.smartisanos.textboom/.boom EXPECT_LEGACY_CSOCR_REMOVED=1 EXPECT_OCR_KEY_REMOVED=0 TEXTBOOM_ARM64_LIBS_EXPECTED=0 TEXTBOOM_PRIMARY_CPU_ABI=armeabi-v7a AUTO_DISMISS_KEYGUARD=1 RESULT_READ_ONLY=PASS_READ_ONLY_V043D_TEXTBOOM_CODEPATH_ARM32_ABI tools/r2-verify-v0.42-textboom-preview-path.sh --read-only"
    gate_note="v0.43b-derived ABI-control gate that moves com.smartisanos.textboom from /system/app/TextBoom to /system/app/TextBoomArm32, hides the old public TextBoom.apk behind a non-.apk held path, removes arm64 libs, and asks PackageManager to rescan the same package from a fresh system codePath."
    ;;
  v0.43e|v0.43e-textboom-codepath-arm64-runtime-repair)
    variant="v0.43e-textboom-codepath-arm64-runtime-repair"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.43e-textboom-codepath-arm64-runtime-repair.sparse.img"
    image_hash="d646db5c6462a80735327a3ba8bda2acc60b540df18f150c2d2cf70320f40863"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.42-textboom-preview-path.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.43e-textboom-codepath-arm64-runtime-repair"
    report_pattern="verify-v0.43e-textboom-codepath-arm64-runtime-repair-offline-image-*.txt"
    report_required_regex='PASS_OFFLINE_IMAGE_V043E_TEXTBOOM_CODEPATH_ARM64_RUNTIME_REPAIR'
    report_required_regex_extra='arm64-libopencv_java4\.so[[:space:]]+sha256=41b906e5a92bdde74c448fffcf71b8927ff77c0aa2f839d9a8e431feec985cc7'
    live_verify="VARIANT=v0.43e-textboom-codepath-arm64-runtime-repair NEW_OCR_DIR=/Android/media/com.smartisanos.textboom/.boom EXPECT_LEGACY_CSOCR_REMOVED=1 EXPECT_OCR_KEY_REMOVED=0 TEXTBOOM_ARM64_LIBS_EXPECTED=1 TEXTBOOM_APK_ARM64_LIBS_EXPECTED=0 TEXTBOOM_PRIMARY_CPU_ABI=arm64-v8a AUTO_DISMISS_KEYGUARD=1 RESULT_READ_ONLY=PASS_READ_ONLY_V043E_TEXTBOOM_CODEPATH_ARM64_RUNTIME_REPAIR tools/r2-verify-v0.42-textboom-preview-path.sh --read-only"
    gate_note="v0.43d repair candidate that keeps the new /system/app/TextBoomArm32 codePath, accepts PackageManager arm64-v8a, and restores arm64 ORT/OpenCV runtime libraries under /system/app/TextBoomArm32/lib/arm64 so BOOM_IMAGE can work again."
    ;;
  v0.pm0|v0.pm0-services-jar-noop)
    variant="v0.pm0-services-jar-noop"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.pm0-services-jar-noop.sparse.img"
    image_hash="4834d9d233e7243f61211b81b73e15fb3f293d45d80fcecbc7612bad6c4cf1c7"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.pm0-services-jar-noop.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.pm0-services-jar-noop"
    report_pattern="pack-super-v0.pm0-services-jar-noop-*.txt"
    report_required_regex='PASS_PACK_SUPER_V0PM0_SERVICES_JAR_NOOP'
    report_required_regex_extra='system_b[[:space:]]+8306688[[:space:]]+6217336[[:space:]]+3183276032[[:space:]]+e6341016f5f453f5734916c88fa3efaa51c937f9533f58b9e36cf36a3a43440e[[:space:]]+PASS'
    live_verify="tools/r2-verify-v0.pm0-services-jar-noop.sh --read-only"
    gate_note="PackageManager services.jar no-op framework boot gate on top of live-verified v0.43e; no real PMS behavior policy yet."
    ;;
  v0.pm1|v0.pm1-pms-cache-allowlist)
    variant="v0.pm1-pms-cache-allowlist"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.pm1-pms-cache-allowlist.sparse.img"
    image_hash="dd64f8a741dc434763bf6d9518bd0ee74c33cbcf3471121056883f591fc34f52"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.pm1-pms-cache-allowlist.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.pm1-pms-cache-allowlist"
    report_pattern="verify-v0.pm1-pms-cache-allowlist-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PM1_PMS_CACHE_ALLOWLIST'
    report_required_regex_extra='parallel_package_parser_policy_call=ok|pms_neighbor_classes_byte_identical_or_jumbo_equivalent=true'
    live_verify="tools/r2-verify-v0.pm1-pms-cache-allowlist.sh --read-only"
    gate_note="first narrow PackageManager behavior policy on top of live-proven v0.pm0; only allowlisted SmartisaxShell, TextBoomArm32/TextBoom, and Sidebar boot-scan paths bypass PackageParser cache reads."
    ;;
  v0.kg1|v0.kg1-smartisax-skip-keyguard)
    variant="v0.kg1-smartisax-skip-keyguard"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.kg1-smartisax-skip-keyguard.sparse.img"
    image_hash="450c5e1e34b20a7fd66422c96e359bf949e3968a62c3f6f73db81a229706518c"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.kg1-smartisax-skip-keyguard.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.kg1-smartisax-skip-keyguard"
    report_pattern="verify-v0.kg1-smartisax-skip-keyguard-offline-image-*.txt"
    report_required_regex='result=PASS_VERIFY_V0KG1_SMARTISAX_SKIP_KEYGUARD_OFFLINE_IMAGE'
    report_required_regex_extra='system_b[[:space:]]+image=fd88c39e3716dcd7f6d018b651ec69c3e2457995afb78a6bc6c5ae5a95c513b2[[:space:]]+sparse_slice=fd88c39e3716dcd7f6d018b651ec69c3e2457995afb78a6bc6c5ae5a95c513b2'
    live_verify="tools/r2-verify-v0.kg1-smartisax-skip-keyguard.sh --read-only"
    gate_note="Smartisax skip-keyguard behavior on top of live-proven v0.pm1; services.jar only, keeps pm1 PackageManager policy, and uses stock Keyguard setKeyguardEnabled(false) so secure keyguard/SIM PIN still refuse disabling."
    ;;
  v0.usb1|v0.usb1-no-smartisan-cdrom)
    variant="v0.usb1-no-smartisan-cdrom"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.usb1-no-smartisan-cdrom.sparse.img"
    image_hash="1608da03f036a4e9d4972d7c892fd018903e603a299040e5464a1512547829bc"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.usb1-no-smartisan-cdrom.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.usb1-no-smartisan-cdrom"
    report_pattern="verify-v0.usb1-no-smartisan-cdrom-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0USB1_NO_SMARTISAN_CDROM'
    report_required_regex_extra='vendor_usb_texts=ok|sparse_vendor_b_slice=ok'
    live_verify="tools/r2-verify-v0.usb1-no-smartisan-cdrom.sh --read-only"
    gate_note="vendor_b-only USB candidate on top of live-proven v0.kg1; keeps the ISO file inert, removes mass_storage.0 from active config symlinks, and preserves ADB/MTP paths."
    ;;
  v0.usb2|v0.usb2-physical-cdrom-iso-delete)
    variant="v0.usb2-physical-cdrom-iso-delete"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.usb2-physical-cdrom-iso-delete.sparse.img"
    image_hash="239b95b7ebbb467858c40b8e40a268cb1d83be145f5e9cddd8e2dc66a78153d0"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.usb2-physical-cdrom-iso-delete.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.usb2-physical-cdrom-iso-delete"
    report_pattern="verify-v0.usb2-physical-cdrom-iso-delete-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0USB2_PHYSICAL_CDROM_ISO_DELETE'
    report_required_regex_extra='cdrom_iso_absent=ok|cdrom_payload_strings=absent|sparse_vendor_b_slice=ok'
    live_verify="tools/r2-verify-v0.usb2-physical-cdrom-iso-delete.sh --read-only"
    gate_note="vendor_b-only physical cleanup on top of live-proven v0.usb1; removes /vendor/etc/cdrom_install.iso, zeroes old ISO blocks that remain free after deletion, preserves one reassigned shared block, and keeps ADB/MTP USB text."
    ;;
  v0.wadb1|v0.wadb1-smartisax-priv-wireless-adb)
    variant="v0.wadb1-smartisax-priv-wireless-adb"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.wadb1-smartisax-priv-wireless-adb.sparse.img"
    image_hash="12e0a42afe1a39fa63948568a7bce84804052019584eaacb46b37151c6ae18cc"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.wadb1-smartisax-priv-wireless-adb.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.wadb1-smartisax-priv-wireless-adb"
    report_pattern="verify-v0.wadb1-smartisax-priv-wireless-adb-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0WADB1_SMARTISAX_PRIV_WIRELESS_ADB'
    report_required_regex_extra='smartisax_apk_semantics=ok|sparse_system_b_slice=ok'
    live_verify="tools/r2-verify-v0.wadb1-smartisax-priv-wireless-adb.sh --read-only"
    gate_note="Smartisax priv-app promotion on top of live-proven v0.usb2; moves com.smartisax.browser from /system/app to /system/priv-app, adds privapp permissions for MANAGE_DEBUGGING/WRITE_SECURE_SETTINGS, and exposes a guarded wireless ADB control entry."
    ;;
  v0.wadb2|v0.wadb2-smartisax-wireless-adb-current-wifi)
    variant="v0.wadb2-smartisax-wireless-adb-current-wifi"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.wadb2-smartisax-wireless-adb-current-wifi.sparse.img"
    image_hash="a542b056b356112d8a5e8a5cc2ba90103d07c3f72f82ece6d9ff028cd676144a"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.wadb2-smartisax-wireless-adb-current-wifi.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.wadb2-smartisax-wireless-adb-current-wifi"
    report_pattern="verify-v0.wadb2-smartisax-wireless-adb-current-wifi-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0WADB2_SMARTISAX_WIRELESS_ADB_CURRENT_WIFI'
    report_required_regex_extra='smartisax_services_current_wifi_policy=ok|smartisax_apk_semantics=ok|sparse_system_b_slice=ok'
    live_verify="tools/r2-verify-v0.wadb2-smartisax-wireless-adb-current-wifi.sh --read-only"
    gate_note="Wireless ADB repair on top of live-proven v0.wadb1; Smartisax sends a current-Wi-Fi sentinel and services.jar resolves it inside system_server before calling addTrustedNetwork."
    ;;
  v0.wadb2.1|v0.wadb2.1-smartisax-wireless-adb-reflection-pmcache)
    variant="v0.wadb2.1-smartisax-wireless-adb-reflection-pmcache"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.wadb2.1-smartisax-wireless-adb-reflection-pmcache.sparse.img"
    image_hash="a2c9ed0d1ff66ab14827154f7347c91c30d3701136c02279649c70ccff09f4c7"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.wadb2.1-smartisax-wireless-adb-reflection-pmcache.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.wadb2.1-smartisax-wireless-adb-reflection-pmcache"
    report_pattern="verify-v0.wadb2.1-smartisax-wireless-adb-reflection-pmcache-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0WADB21_SMARTISAX_WIRELESS_ADB_REFLECTION_PMCACHE'
    report_required_regex_extra='smartisax_privapp_cache_bypass=ok|smartisax_apk_semantics=ok|sparse_system_b_slice=ok'
    live_verify="tools/r2-verify-v0.wadb2.1-smartisax-wireless-adb-reflection-pmcache.sh --read-only"
    gate_note="Repair candidate on top of live-tested v0.wadb2; fixes Smartisax IAdbManager hidden-API reflection with getDeclaredMethod/setAccessible and extends PackageManager cache bypass to /system/priv-app/SmartisaxShell."
    ;;
  v0.wadb2.2|v0.wadb2.2-smartisax-wireless-adb-binder-transact)
    variant="v0.wadb2.2-smartisax-wireless-adb-binder-transact"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.wadb2.2-smartisax-wireless-adb-binder-transact.sparse.img"
    image_hash="231b064ad45804483654a3ae4d629e83952f0518c941d9de4366fa3c1a7fdb01"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.wadb2.2-smartisax-wireless-adb-binder-transact.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.wadb2.2-smartisax-wireless-adb-binder-transact"
    report_pattern="verify-v0.wadb2.2-smartisax-wireless-adb-binder-transact-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0WADB22_SMARTISAX_WIRELESS_ADB_BINDER_TRANSACT'
    report_required_regex_extra='smartisax_apk_semantics=ok|smartisax_privapp_cache_bypass=ok|sparse_system_b_slice=ok'
    live_verify="tools/r2-verify-v0.wadb2.2-smartisax-wireless-adb-binder-transact.sh --read-only"
    gate_note="APK-only repair on top of v0.wadb2.1; Smartisax v0.2.3/versionCode 5 calls the adb service through raw Binder transact 4/5/10, while services.jar stays at the v0.wadb2.1 current-Wi-Fi plus priv-app cache policy."
    ;;
  v0.portal1|v0.portal1-smartisax-lan-portal-noop)
    variant="v0.portal1-smartisax-lan-portal-noop"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal1-smartisax-lan-portal-noop.sparse.img"
    image_hash="8af6630b1911e9c697b02b4cca458f0d6609f8900046063c4372494d4a1ddd76"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal1-smartisax-lan-portal-noop.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal1-smartisax-lan-portal-noop"
    report_pattern="verify-v0.portal1-smartisax-lan-portal-noop-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL1_SMARTISAX_LAN_PORTAL_NOOP'
    report_required_regex_extra='smartisax_apk_semantics=ok|smartisax_services_current_wifi_policy=ok|sparse_system_b_slice=ok'
    live_verify="tools/r2-verify-v0.portal1-smartisax-lan-portal-noop.sh --read-only"
    gate_note="Smartisax v0.3.0/versionCode 6 LAN Device Portal noop on top of live-proven v0.wadb2.2; services.jar retained, portal exposes only pairing/status in this gate."
    ;;
  v0.portal2|v0.portal2-smartisax-remote-screen-control)
    variant="v0.portal2-smartisax-remote-screen-control"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal2-smartisax-remote-screen-control.sparse.img"
    image_hash="24a2955b962595509e6799d79da299b068480815e81ddffa2a221b77a71a2cbc"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal2-smartisax-remote-screen-control.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal2-smartisax-remote-screen-control"
    report_pattern="verify-v0.portal2-smartisax-remote-screen-control-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL2_SMARTISAX_REMOTE_SCREEN_CONTROL'
    report_required_regex_extra='smartisax_apk_semantics=ok|root-screencap-png|root-input-command|sparse_system_b_slice=ok'
    live_verify="tools/r2-verify-v0.portal2-smartisax-remote-screen-control.sh --read-only"
    gate_note="Smartisax v0.4.0/versionCode 7 on top of live-proven v0.portal1; adds token-gated /api/screen.png PNG stream and /api/input tap/swipe control while retaining services.jar and portal pairing boundaries."
    ;;
  v0.portal2.1|v0.portal2.1-smartisax-remote-screen-control-privapi)
    variant="v0.portal2.1-smartisax-remote-screen-control-privapi"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal2.1-smartisax-remote-screen-control-privapi.sparse.img"
    image_hash="5a236cd8a63f4a2734a80efa5fbf733f8557371d97c3c0086a0a7be72279667e"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal2.1-smartisax-remote-screen-control-privapi.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal2.1-smartisax-remote-screen-control-privapi"
    report_pattern="verify-v0.portal2.1-smartisax-remote-screen-control-privapi-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL21_SMARTISAX_REMOTE_SCREEN_CONTROL_PRIVAPI'
    report_required_regex_extra='smartisax_apk_semantics=ok|privileged-surfacecontrol-png|privileged-inputmanager|sparse_system_b_slice=ok'
    live_verify="tools/r2-verify-v0.portal2.1-smartisax-remote-screen-control-privapi.sh --read-only"
    gate_note="Smartisax v0.4.1/versionCode 8 repair on top of v0.portal2; replaces app-internal kp screen/input calls with privileged SurfaceControl screenshot and InputManager injection APIs plus privapp permissions."
    ;;
  v0.portal2.2|v0.portal2.2-smartisax-remote-screen-control-bufferfix)
    variant="v0.portal2.2-smartisax-remote-screen-control-bufferfix"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal2.2-smartisax-remote-screen-control-bufferfix.sparse.img"
    image_hash="ae537afb619ff50b89885a06c9bfd623900f6e518ecfa1a6ad869b7ab19b8a2f"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal2.2-smartisax-remote-screen-control-bufferfix.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal2.2-smartisax-remote-screen-control-bufferfix"
    report_pattern="verify-v0.portal2.2-smartisax-remote-screen-control-bufferfix-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL22_SMARTISAX_REMOTE_SCREEN_CONTROL_BUFFERFIX'
    report_required_regex_extra='smartisax_apk_semantics=ok|wrapHardwareBuffer|privileged-inputmanager|sparse_system_b_slice=ok'
    live_verify="tools/r2-verify-v0.portal2.2-smartisax-remote-screen-control-bufferfix.sh --read-only"
    gate_note="Smartisax v0.4.2/versionCode 9 repair on top of v0.portal2.1; keeps working privileged input and converts SurfaceControl ScreenshotGraphicBuffer results to Bitmap for /api/screen.png."
    ;;
  v0.portal2.3|v0.portal2.3-smartisax-framebuffer-grant)
    variant="v0.portal2.3-smartisax-framebuffer-grant"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal2.3-smartisax-framebuffer-grant.sparse.img"
    image_hash="500b37a0e080b94dc50ae6d59c8265982998e4e6e8a3f98301e34472c347ef4b"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal2.3-smartisax-framebuffer-grant.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal2.3-smartisax-framebuffer-grant"
    report_pattern="verify-v0.portal2.3-smartisax-framebuffer-grant-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL23_SMARTISAX_FRAMEBUFFER_GRANT'
    report_required_regex_extra='smartisax_signature_permission_policy=ok|smartisax_signature_policy_scope=read_frame_buffer_only|sparse_system_b_slice=ok'
    live_verify="tools/r2-verify-v0.portal2.3-smartisax-framebuffer-grant.sh --read-only"
    gate_note="Narrow services.jar PackageManager policy on top of v0.portal2.2; grants only android.permission.READ_FRAME_BUFFER to com.smartisax.browser so the LAN portal SurfaceControl screenshot path can be tested without broad signature-permission bypass."
    ;;
  v0.portal3a|v0.portal3a-webrtc-capability-probe)
    variant="v0.portal3a-webrtc-capability-probe"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal3a-webrtc-capability-probe.sparse.img"
    image_hash="5f399322d4e5955edaeb4d1114b2e43384c86f45645e225c8873010fd435b820"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal3a-webrtc-capability-probe.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal3a-webrtc-capability-probe"
    report_pattern="verify-v0.portal3a-webrtc-capability-probe-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL3A_WEBRTC_CAPABILITY_PROBE'
    report_required_regex_extra='smartisax_apk_semantics=ok|/api/media/capabilities|smartisax_signature_policy_scope=read_frame_buffer_only|sparse_system_b_slice=ok'
    live_verify="tools/r2-verify-v0.portal3a-webrtc-capability-probe.sh --read-only"
    gate_note="Smartisax v0.5.0/versionCode 10 on top of live-proven v0.portal2.3; keeps PNG screen/input and framebuffer services.jar policy, adds token-gated /api/media/capabilities plus browser-side WebRTC/WebCodecs capability probe."
    ;;
  v0.portal3b|v0.portal3b-h264-http-stream-prototype)
    variant="v0.portal3b-h264-http-stream-prototype"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal3b-h264-http-stream-prototype.sparse.img"
    image_hash="6ca5e87676adebcfcf1cee26ad13403617bd40a7db4509bf84459adf88b22e07"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal3b-h264-http-stream-prototype.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal3b-h264-http-stream-prototype"
    report_pattern="verify-v0.portal3b-h264-http-stream-prototype-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL3B_H264_HTTP_STREAM_PROTOTYPE'
    report_required_regex_extra='smartisax_apk_semantics=ok|/api/video/h264|h264-http-prototype|smartisax_signature_policy_scope=read_frame_buffer_only|sparse_system_b_slice=ok'
    live_verify="tools/r2-verify-v0.portal3b-h264-http-stream-prototype.sh --read-only"
    gate_note="Smartisax v0.5.1/versionCode 11 on top of live-proven v0.portal3a; keeps PNG screen/input and framebuffer services.jar policy, adds token-gated /api/video/h264 H.264 Annex-B stream prototype."
    ;;
  v0.portal3c|v0.portal3c-h264-webcodecs-playback)
    variant="v0.portal3c-h264-webcodecs-playback"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal3c-h264-webcodecs-playback.sparse.img"
    image_hash="41f15da085dcbe272c990ccfff046931fd7adc00f31215e413a4d8267255827c"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal3c-h264-webcodecs-playback.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal3c-h264-webcodecs-playback"
    report_pattern="verify-v0.portal3c-h264-webcodecs-playback-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL3C_H264_WEBCODECS_PLAYBACK'
    report_required_regex_extra='smartisax_apk_semantics=ok|mp4-video-element|h264-mp4-browser-playback|MediaMuxer|smartisax_signature_policy_scope=read_frame_buffer_only|sparse_system_b_slice=ok'
    live_verify="tools/r2-verify-v0.portal3c-h264-webcodecs-playback.sh --read-only"
    gate_note="Smartisax v0.5.2/versionCode 12 on top of live-proven v0.portal3b; keeps PNG screen/input and framebuffer services.jar policy, moves the Portal page to an APK asset, adds /api/video/mp4 for direct-LAN HTTP browser playback, and keeps /api/video/h264 as raw stream plus WebCodecs diagnostic input."
    ;;
  v0.portal4a|v0.portal4a-webrtc-rtp-probe)
    variant="v0.portal4a-webrtc-rtp-probe"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal4a-webrtc-rtp-probe.sparse.img"
    image_hash="a1c24a085f604966ddd500a7cb88a26aad81697efc524fbe83d287fbb4243ae3"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal4a-webrtc-rtp-probe.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal4a-webrtc-rtp-probe"
    report_pattern="verify-v0.portal4a-webrtc-rtp-probe-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL4A_WEBRTC_RTP_PROBE'
    report_required_regex_extra='smartisax_apk_semantics=ok|/api/webrtc/offer|/api/rtp/h264|signaling-rtp-probe|smartisax_signature_policy_scope=read_frame_buffer_only|sparse_system_b_slice=ok'
    live_verify="tools/r2-verify-v0.portal4a-webrtc-rtp-probe.sh --read-only"
    gate_note="Smartisax v0.5.3/versionCode 13 on top of live-proven v0.portal3c; keeps MP4 browser playback, raw H.264, PNG/input, and framebuffer services.jar policy, adds WebRTC offer and H.264 RTP packetizer probe endpoints."
    ;;
  v0.portal4b|v0.portal4b-mp4-control-polish)
    variant="v0.portal4b-mp4-control-polish"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal4b-mp4-control-polish.sparse.img"
    image_hash="2a1b702184d351dc5b74b139f1b2961fb429702d7f857865a07680b3277d9fa6"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal4b-mp4-control-polish.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal4b-mp4-control-polish"
    report_pattern="verify-v0.portal4b-mp4-control-polish-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL4B_MP4_CONTROL_POLISH'
    report_required_regex_extra='smartisax_apk_semantics=ok|smartisax_signature_policy_scope=read_frame_buffer_only|sparse_system_b_slice=ok'
    live_verify="tools/r2-verify-v0.portal4b-mp4-control-polish.sh --read-only"
    gate_note="Smartisax v0.5.4/versionCode 14 on top of live-proven v0.portal4a; keeps WebRTC/RTP diagnostics and polishes direct-LAN Start Live MP4 loop playback, autoplay=live, pointer control, and live metrics."
    ;;
  v0.portal4c|v0.portal4c-session-hardening)
    variant="v0.portal4c-session-hardening"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal4c-session-hardening.sparse.img"
    image_hash="66693df65d84e4ef775ff5a2e8b364aa87a4bd6cb203934fa81226bf2146f672"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal4c-session-hardening.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal4c-session-hardening"
    report_pattern="verify-v0.portal4c-session-hardening-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL4C_SESSION_HARDENING'
    report_required_regex_extra='smartisax_apk_semantics=ok|bearer-token-pair-code-rotation|rotates-after-success|Content-Security-Policy|smartisax_signature_policy_scope=read_frame_buffer_only|sparse_system_b_slice=ok'
    live_verify="tools/r2-verify-v0.portal4c-session-hardening.sh --read-only"
    gate_note="Smartisax v0.5.5/versionCode 15 on top of live-proven v0.portal4b; keeps MP4/H.264/RTP/PNG/input diagnostics and hardens pairing/session behavior with code rotation, bad-pair lockout, session metadata, local-session clear UI, and security headers."
    ;;
  v0.portal5a|v0.portal5a-native-webrtc-runtime)
    variant="v0.portal5a-native-webrtc-runtime"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5a-native-webrtc-runtime.sparse.img"
    image_hash="c6b7f1d5605ff7e69a4d785bab91a10baa1af65d48b54d9c11bd9bb43061b814"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5a-native-webrtc-runtime.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5a-native-webrtc-runtime"
    report_pattern="verify-v0.portal5a-native-webrtc-runtime-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5A_NATIVE_WEBRTC_RUNTIME'
    report_required_regex_extra='smartisax_apk_semantics=ok|native-libwebrtc-dtls-srtp-screen|PeerConnectionFactory|libjingle_peerconnection_so|system_b_avb_fec=ok'
    live_verify="tools/r2-verify-v0.portal5a-native-webrtc-runtime.sh --read-only"
    gate_note="Smartisax v0.6.0/versionCode 17 on top of live-proven v0.portal4c; adds io.github.webrtc-sdk Android libwebrtc, native PeerConnection answer generation, ICE/DTLS/SRTP markers, and a Java screenshot-to-I420 frame pump while retaining MP4/PNG/input fallbacks."
    ;;
  v0.portal5b|v0.portal5b-native-webrtc-system-libs)
    variant="v0.portal5b-native-webrtc-system-libs"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5b-native-webrtc-system-libs.sparse.img"
    image_hash="39b7d30bb628671f82a1bd358c44d71e2b675f5cac843ba690141f1ffd567544"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5b-native-webrtc-system-libs.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5b-native-webrtc-system-libs"
    report_pattern="verify-v0.portal5b-native-webrtc-system-libs-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5B_NATIVE_WEBRTC_SYSTEM_LIBS'
    report_required_regex_extra='smartisax_system_webrtc_libs=ok'
    live_verify="tools/r2-verify-v0.portal5b-native-webrtc-system-libs.sh --read-only"
    gate_note="Smartisax v0.6.0/versionCode 17 on top of v0.portal5a; repairs native libwebrtc loading by installing libjingle_peerconnection_so.so under /system/priv-app/SmartisaxShell/lib/arm64 and lib/arm while retaining APK, permissions, services.jar, and Portal behavior."
    ;;
  v0.portal5c|v0.portal5c-webrtc-software-bitmap-frames)
    variant="v0.portal5c-webrtc-software-bitmap-frames"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5c-webrtc-software-bitmap-frames.sparse.img"
    image_hash="429816c1ebf2d8e0ea3e152d6b7a7d1d19dcddc9c12049ad990eff07c19652c9"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5c-webrtc-software-bitmap-frames.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5c-webrtc-software-bitmap-frames"
    report_pattern="verify-v0.portal5c-webrtc-software-bitmap-frames-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5C_WEBRTC_SOFTWARE_BITMAP_FRAMES'
    report_required_regex_extra='smartisax_system_webrtc_libs=ok|smartisax_apk_semantics=ok'
    live_verify="tools/r2-verify-v0.portal5c-webrtc-software-bitmap-frames.sh --read-only"
    gate_note="Smartisax v0.6.1/versionCode 18 on top of v0.portal5b; keeps external libwebrtc system libraries and repairs the WebRTC screen frame pump by converting SurfaceControl HARDWARE bitmaps to readable ARGB_8888 software bitmaps before I420 conversion."
    ;;
  v0.portal5d|v0.portal5d-webrtc-bitmap-copy-frames)
    variant="v0.portal5d-webrtc-bitmap-copy-frames"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5d-webrtc-bitmap-copy-frames.sparse.img"
    image_hash="c6e1d7107bce64fa647786aa8838a3e13f5996ac105494ee14a7666be31a71be"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5d-webrtc-bitmap-copy-frames.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5d-webrtc-bitmap-copy-frames"
    report_pattern="verify-v0.portal5d-webrtc-bitmap-copy-frames-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5D_WEBRTC_BITMAP_COPY_FRAMES'
    report_required_regex_extra='smartisax_system_webrtc_libs=ok|smartisax_apk_semantics=ok'
    live_verify="tools/r2-verify-v0.portal5d-webrtc-bitmap-copy-frames.sh --read-only"
    gate_note="Smartisax v0.6.2/versionCode 19 on top of v0.portal5c; keeps external libwebrtc system libraries and repairs the WebRTC screen frame pump by using Bitmap.copy(ARGB_8888,false), the same HARDWARE bitmap conversion route already proven by PNG/MP4."
    ;;
  v0.portal5e|v0.portal5e-webrtc-h264-session-control)
    variant="v0.portal5e-webrtc-h264-session-control"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5e-webrtc-h264-session-control.sparse.img"
    image_hash="d495f67bd1a342ae9ff063e8ffaa5730f5f041cb0dae45e5e9166ccf1cfe8666"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5e-webrtc-h264-session-control.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5e-webrtc-h264-session-control"
    report_pattern="verify-v0.portal5e-webrtc-h264-session-control-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5E_WEBRTC_H264_SESSION_CONTROL'
    report_required_regex_extra='smartisax_system_webrtc_libs=ok|smartisax_apk_semantics=ok'
    live_verify="tools/r2-verify-v0.portal5e-webrtc-h264-session-control.sh --read-only"
    gate_note="Smartisax v0.6.3/versionCode 20 on top of v0.portal5d; keeps Bitmap.copy frame pump and external libwebrtc system libraries while making Portal browser WebRTC prefer H264 and adding native WebRTC session status/cleanup APIs."
    ;;
  v0.portal5f|v0.portal5f-webrtc-datachannel-input)
    variant="v0.portal5f-webrtc-datachannel-input"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5f-webrtc-datachannel-input.sparse.img"
    image_hash="b3b633b97f218a713dd09980b85a8d566914c4ac604121214e1961e2b40a93a0"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5f-webrtc-datachannel-input.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5f-webrtc-datachannel-input"
    report_pattern="verify-v0.portal5f-webrtc-datachannel-input-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5F_WEBRTC_DATACHANNEL_INPUT'
    report_required_regex_extra='smartisax_apk_semantics=ok|smartisax_system_webrtc_libs=ok'
    live_verify="tools/r2-verify-v0.portal5f-webrtc-datachannel-input.sh --read-only"
    gate_note="Smartisax v0.6.4/versionCode 21 on top of v0.portal5e; removes token-gated HTTP /api/input and moves Portal remote control into the WebRTC smartisax-input RTCDataChannel while retaining default H264/session cleanup."
    ;;
  v0.portal5g|v0.portal5g-webrtc-touch-quality)
    variant="v0.portal5g-webrtc-touch-quality"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5g-webrtc-touch-quality.sparse.img"
    image_hash="cbe9d5ff93fcf1ab492dbf0a86ee3524daad72ec320f60c30a8588cb1db00cb0"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5g-webrtc-touch-quality.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5g-webrtc-touch-quality"
    report_pattern="verify-v0.portal5g-webrtc-touch-quality-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5G_WEBRTC_TOUCH_QUALITY'
    report_required_regex_extra='smartisax_apk_semantics=ok|smartisax_system_webrtc_libs=ok'
    live_verify="tools/r2-verify-v0.portal5g-webrtc-touch-quality.sh --read-only"
    gate_note="Smartisax v0.6.5/versionCode 22 on top of v0.portal5f; maps transparent touch overlay events to real display coordinates over smartisax-input RTCDataChannel and raises native WebRTC frame-pump defaults to 540px portrait width at 8fps."
    ;;
  v0.portal5h|v0.portal5h-webrtc-bitrate-quality)
    variant="v0.portal5h-webrtc-bitrate-quality"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5h-webrtc-bitrate-quality.sparse.img"
    image_hash="9d193755098feb70e283b445aa741412ce35017e28b12931be42015d045a17bd"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5h-webrtc-bitrate-quality.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5h-webrtc-bitrate-quality"
    report_pattern="verify-v0.portal5h-webrtc-bitrate-quality-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5H_WEBRTC_BITRATE_QUALITY'
    report_required_regex_extra='smartisax_apk_semantics=ok|smartisax_system_webrtc_libs=ok'
    live_verify="tools/r2-verify-v0.portal5h-webrtc-bitrate-quality.sh --read-only"
    gate_note="Smartisax v0.6.6/versionCode 23 on top of v0.portal5g; keeps DataChannel tap/swipe and 540x1170@8fps frame pump, removes visible legacy transport choices from the Portal UI, defaults pairing/status recovery to native WebRTC, and sets explicit H264 sender bitrate parameters at 1.2Mbps target."
    ;;
  v0.portal5i|v0.portal5i-webrtc-runtime-tuning)
    variant="v0.portal5i-webrtc-runtime-tuning"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5i-webrtc-runtime-tuning.sparse.img"
    image_hash="7461215ef7403d005be3fe3c13ec711e9129998d28f11736fd3e1474e304aaf7"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5i-webrtc-runtime-tuning.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5i-webrtc-runtime-tuning"
    report_pattern="verify-v0.portal5i-webrtc-runtime-tuning-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5I_WEBRTC_RUNTIME_TUNING'
    report_required_regex_extra='smartisax_apk_semantics=ok|smartisax_system_webrtc_libs=ok'
    live_verify="tools/r2-verify-v0.portal5i-webrtc-runtime-tuning.sh --read-only"
    gate_note="Smartisax v0.6.7/versionCode 24 on top of v0.portal5h; keeps WebRTC-only Portal UI and DataChannel control, adds token-gated /api/webrtc/config, and exposes runtime width/fps/bitrate tuning with stable defaults and an upper bound of 1080p/30fps."
    ;;
  v0.portal5j|v0.portal5j-projection-texture-probe)
    variant="v0.portal5j-projection-texture-probe"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5j-projection-texture-probe.sparse.img"
    image_hash="d51213324cebd9eca4b7dec58a509618949ebc598dcefa9aff6481f2e2921f28"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5j-projection-texture-probe.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5j-projection-texture-probe"
    report_pattern="verify-v0.portal5j-projection-texture-probe-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5J_PROJECTION_TEXTURE_PROBE'
    report_required_regex_extra='smartisax_apk_semantics=ok|smartisax_privapp_xml=ok|smartisax_system_webrtc_libs=ok'
    live_verify="tools/r2-verify-v0.portal5j-projection-texture-probe.sh --read-only"
    gate_note="Smartisax v0.6.8/versionCode 25 on top of v0.portal5i; adds MediaProjection/VirtualDisplay/SurfaceTextureHelper capture probe, exposes /api/webrtc/capture/probe, raises runtime WebRTC tuning to 1080p/60fps, and keeps Bitmap/I420 as projection-auto fallback."
    ;;
  v0.portal5j.1|v0.portal5j.1-projection-permission-grant)
    variant="v0.portal5j.1-projection-permission-grant"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5j.1-projection-permission-grant.sparse.img"
    image_hash="3a89aca9fb029cc8cddfeba78d163ad533a6578ae13b8c229e54f11daafa39bc"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5j.1-projection-permission-grant.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5j.1-projection-permission-grant"
    report_pattern="verify-v0.portal5j.1-projection-permission-grant-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5J1_PROJECTION_PERMISSION_GRANT'
    report_required_regex_extra='smartisax_projection_permission_policy=ok|smartisax_privapp_xml=ok|smartisax_system_webrtc_libs=ok'
    live_verify="tools/r2-verify-v0.portal5j.1-projection-permission-grant.sh --read-only"
    gate_note="Smartisax v0.6.8/versionCode 25 on top of v0.portal5j; keeps the projection texture probe APK unchanged and repairs services.jar policy to grant CAPTURE_VIDEO_OUTPUT/MANAGE_MEDIA_PROJECTION only to com.smartisax.browser."
    ;;
  v0.portal5j.2|v0.portal5j.2-projection-binder-transact)
    variant="v0.portal5j.2-projection-binder-transact"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5j.2-projection-binder-transact.sparse.img"
    image_hash="789bb849e7bc849271958b3b6dd6e01a7c707d06373f6d4d72e88564acd83b66"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5j.2-projection-binder-transact.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5j.2-projection-binder-transact"
    report_pattern="verify-v0.portal5j.2-projection-binder-transact-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5J2_PROJECTION_BINDER_TRANSACT'
    report_required_regex_extra='smartisax_apk_semantics=ok|smartisax_projection_permission_policy=ok|smartisax_system_webrtc_libs=ok'
    live_verify="tools/r2-verify-v0.portal5j.2-projection-binder-transact.sh --read-only"
    gate_note="Smartisax v0.6.9/versionCode 26 on top of v0.portal5j.1; keeps the Smartisax-only services.jar MediaProjection permission policy and replaces blocked IMediaProjectionManager Stub reflection with raw Binder transact token creation."
    ;;
  v0.portal5k|v0.portal5k-frame-pump-continuity)
    variant="v0.portal5k-frame-pump-continuity"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5k-frame-pump-continuity.sparse.img"
    image_hash="cc9f9921c510ce471d46a24ac786684b03b7e5bb5cf2d801865bd4d3f8dfe14a"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5k-frame-pump-continuity.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5k-frame-pump-continuity"
    report_pattern="verify-v0.portal5k-frame-pump-continuity-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5K_FRAME_PUMP_CONTINUITY'
    report_required_regex_extra='smartisax_apk_semantics=ok|smartisax_projection_permission_policy=ok|smartisax_system_webrtc_libs=ok'
    live_verify="tools/r2-verify-v0.portal5k-frame-pump-continuity.sh --read-only"
    gate_note="Smartisax v0.6.10/versionCode 27 on top of v0.portal5j.2; keeps raw Binder MediaProjection token creation and the Smartisax-only services.jar policy, then repairs projection-texture frame continuity by driving SurfaceTextureHelper.forceFrame cadence at the requested WebRTC fps."
    ;;
  v0.portal5k.1|v0.portal5k.1-frame-timestamp-retain)
    variant="v0.portal5k.1-frame-timestamp-retain"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5k.1-frame-timestamp-retain.sparse.img"
    image_hash="e60e756bc805190ea7e43244fac6c5701be2b4bf0891f3e90d20ac20b524d451"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5k.1-frame-timestamp-retain.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5k.1-frame-timestamp-retain"
    report_pattern="verify-v0.portal5k.1-frame-timestamp-retain-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5K1_FRAME_TIMESTAMP_RETAIN'
    report_required_regex_extra='smartisax_apk_semantics=ok|smartisax_projection_permission_policy=ok|smartisax_system_webrtc_libs=ok'
    live_verify="tools/r2-verify-v0.portal5k.1-frame-timestamp-retain.sh --read-only"
    gate_note="Smartisax v0.6.11/versionCode 28 on top of v0.portal5k; keeps forceFrame continuity and wraps retained projection texture frames with fresh System.nanoTime timestamps before WebRTC capture to repair the post-burst 1080/30 stall."
    ;;
  v0.portal5l|v0.portal5l-touch-photon-move-stream)
    variant="v0.portal5l-touch-photon-move-stream"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5l-touch-photon-move-stream.sparse.img"
    image_hash="680a8c78299706996a4a96ada98e4c24606d76df94e4683fadeb9ec8780886c9"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5l-touch-photon-move-stream.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5l-touch-photon-move-stream"
    report_pattern="verify-v0.portal5l-touch-photon-move-stream-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5L_TOUCH_PHOTON_MOVE_STREAM'
    report_required_regex_extra='smartisax_apk_semantics=ok|smartisax_system_webrtc_libs=ok'
    live_verify="tools/r2-verify-v0.portal5l-touch-photon-move-stream.sh --read-only"
    gate_note="Smartisax v0.6.12/versionCode 29 on top of live-proven v0.portal5k.1; adds a visible device-side touch-to-photon marker and upgrades Portal control from tap/swipe gestures to down/move/up move-stream injection for follow-rate validation."
    ;;
  v0.portal5m|v0.portal5m-latency-follow-rate)
    variant="v0.portal5m-latency-follow-rate"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5m-latency-follow-rate.sparse.img"
    image_hash="8ea6074817bd376ae0d2d17aeaf1ddd9432c3fb294d63f914d6bc02b06b564e8"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5m-latency-follow-rate.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5m-latency-follow-rate"
    report_pattern="verify-v0.portal5m-latency-follow-rate-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5M_LATENCY_FOLLOW_RATE'
    report_required_regex_extra='smartisax_apk_semantics=ok|smartisax_system_webrtc_libs=ok'
    live_verify="tools/r2-verify-v0.portal5m-latency-follow-rate.sh --read-only"
    gate_note="Smartisax v0.6.13/versionCode 30 on top of live-proven v0.portal5l; adds predictive touch-to-photon marker status, compact touchMoveBatch acks, frame-aligned Portal move batching, and throttled Chrome smoke logging for latency/follow-rate validation."
    ;;
  v0.portal5n|v0.portal5n-latency-budget-queue-collapse)
    variant="v0.portal5n-latency-budget-queue-collapse"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5n-latency-budget-queue-collapse.sparse.img"
    image_hash="639e7cfcb7ca8c4f7a4b55fba18335714c291a9fa828951adf1e9363c7b11339"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5n-latency-budget-queue-collapse.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5n-latency-budget-queue-collapse"
    report_pattern="verify-v0.portal5n-latency-budget-queue-collapse-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5N_LATENCY_BUDGET_QUEUE_COLLAPSE'
    report_required_regex_extra='smartisax_dual_move_channel=ok'
    report_required_regex_extra2='smartisax_latest_frame_queue=ok'
    live_verify="tools/r2-verify-v0.portal5n-latency-budget-queue-collapse.sh --read-only"
    gate_note="Smartisax v0.6.14/versionCode 31 on top of live-proven v0.portal5m; keeps H264-first WebRTC, adds latest-frame-only projection queue collapse, splits move input onto smartisax-input-move, and compacts move backpressure to the newest point."
    ;;
  v0.portal5o|v0.portal5o-input-frame-boost)
    variant="v0.portal5o-input-frame-boost"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5o-input-frame-boost.sparse.img"
    image_hash="1886be1676562e91e5860b14faeaf00d3cd4534b86b001596ff6a9638f60eec4"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5o-input-frame-boost.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5o-input-frame-boost"
    report_pattern="verify-v0.portal5o-input-frame-boost-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5O_INPUT_FRAME_BOOST'
    report_required_regex_extra='smartisax_input_frame_boost=ok'
    report_required_regex_extra2='smartisax_latest_frame_queue=ok'
    live_verify="tools/r2-verify-v0.portal5o-input-frame-boost.sh --read-only"
    gate_note="Smartisax v0.6.15/versionCode 32 on top of live-proven v0.portal5n; keeps latest-frame-only queue collapse and dual move channel, then requests urgent projection forceFrame boosts after touch marker draw and high-frequency move input to reduce touch-to-photon latency."
    ;;
  v0.portal5p|v0.portal5p-dual-phase-input-boost)
    variant="v0.portal5p-dual-phase-input-boost"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5p-dual-phase-input-boost.sparse.img"
    image_hash="4c7d83fbb34a5f9aa76edd65cc5088f9decb190d341f1b14f302f46f86d1c1ef"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5p-dual-phase-input-boost.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5p-dual-phase-input-boost"
    report_pattern="verify-v0.portal5p-dual-phase-input-boost-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5P_DUAL_PHASE_INPUT_BOOST'
    report_required_regex_extra='smartisax_dual_phase_input_boost=ok'
    report_required_regex_extra2='smartisax_input_frame_boost=ok'
    live_verify="tools/r2-verify-v0.portal5p-dual-phase-input-boost.sh --read-only"
    gate_note="Smartisax v0.6.16/versionCode 33 on top of live-proven/read-only v0.portal5o; keeps latest-frame-only queue collapse and dual move channel, requests input-frame boost immediately after marker-backed input injection, retains marker-drawn boost, and coalesces pending forceFrame work into the next continuity frame."
    ;;
  v0.portal5r|v0.portal5r-refresh-rate-60-90hz)
    variant="v0.portal5r-refresh-rate-60-90hz"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5r-refresh-rate-60-90hz.sparse.img"
    image_hash="157c4ebb19b5331b13492a464a0d15a0074f22af3b9ac8ff0894b48afeb6bfd7"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5r-refresh-rate-60-90hz.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5r-refresh-rate-60-90hz"
    report_pattern="verify-v0.portal5r-refresh-rate-60-90hz-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5R_REFRESH_RATE_60_90HZ'
    report_required_regex_extra='smartisax_boost_token_retain=ok'
    report_required_regex_extra2='smartisax_dual_phase_input_boost=ok'
    live_verify="tools/r2-verify-v0.portal5r-refresh-rate-60-90hz.sh --read-only"
    gate_note="Smartisax v0.6.18/versionCode 35 on top of current live/read-only v0.portal5p; changes Portal profiles from 1080/30 plus 1080/60 to hardware-aligned 1080/60 plus 1080/90, raises runtime maxFps to 90 and max bitrate to 18Mbps, keeps dual-phase input boost, and retains boost tokens until a frame is captured."
    ;;
  v0.portal5s|v0.portal5s-event-time-input-priority)
    variant="v0.portal5s-event-time-input-priority"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5s-event-time-input-priority.sparse.img"
    image_hash="b947a9456c11284810b1f976691c689d2158798c5c3ed504865bfaecb851a5f2"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5s-event-time-input-priority.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5s-event-time-input-priority"
    report_pattern="verify-v0.portal5s-event-time-input-priority-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5S_EVENT_TIME_INPUT_PRIORITY'
    report_required_regex_extra='smartisax_event_time_input=ok'
    report_required_regex_extra2='smartisax_input_priority_frame=ok'
    live_verify="tools/r2-verify-v0.portal5s-event-time-input-priority.sh --read-only"
    gate_note="Smartisax v0.6.19/versionCode 36 on top of current live/read-only v0.portal5p; keeps the 1080/60 plus 1080/90 Portal target, preserves browser pointer event timing through move-stream injection, and lets input-triggered projection frames use half-interval priority capture."
    ;;
  v0.portal5t|v0.portal5t-marker-burst-presentation)
    variant="v0.portal5t-marker-burst-presentation"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5t-marker-burst-presentation.sparse.img"
    image_hash="7417c6abcabca10dacf77d50e6dbdb84bf54414b074e23f7737c3ec929843bdd"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5t-marker-burst-presentation.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5t-marker-burst-presentation"
    report_pattern="verify-v0.portal5t-marker-burst-presentation-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5T_MARKER_BURST_PRESENTATION'
    report_required_regex_extra='smartisax_marker_burst_boost=ok'
    report_required_regex_extra2='smartisax_input_priority_frame=ok'
    live_verify="tools/r2-verify-v0.portal5t-marker-burst-presentation.sh --read-only"
    gate_note="Smartisax v0.6.20/versionCode 37 on top of live/read-only v0.portal5s; keeps 60/90Hz, event-time input, and input-priority capture, then adds a short marker-visible burst of input-priority frames to reduce Chrome presentation/RVFC gaps and marker tail latency."
    ;;
  v0.portal5u|v0.portal5u-burst-reschedule-presentation)
    variant="v0.portal5u-burst-reschedule-presentation"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5u-burst-reschedule-presentation.sparse.img"
    image_hash="4515ab16ff5dc443c91cd455c6361aeac3016fd728bc8abd9dbe70d3d7ac3db8"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5u-burst-reschedule-presentation.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5u-burst-reschedule-presentation"
    report_pattern="verify-v0.portal5u-burst-reschedule-presentation-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5U_BURST_RESCHEDULE_PRESENTATION'
    report_required_regex_extra='smartisax_marker_burst_reschedule=ok'
    report_required_regex_extra2='smartisax_input_priority_frame=ok'
    live_verify="tools/r2-verify-v0.portal5u-burst-reschedule-presentation.sh --read-only"
    gate_note="Smartisax v0.6.21/versionCode 38 on top of live/read-only v0.portal5s; keeps 60/90Hz, event-time input, boost-token-retain, input-priority capture, and marker-visible burst, then reschedules burst frames until each input-priority request is accepted by the projection frame pump."
    ;;
  v0.portal5v|v0.portal5v-presentation-cadence)
    variant="v0.portal5v-presentation-cadence"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5v-presentation-cadence.sparse.img"
    image_hash="9fbef52aee9ecffd146f0d949047107be6bbbfb1ca6ebb4762a00c7387742fff"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5v-presentation-cadence.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5v-presentation-cadence"
    report_pattern="verify-v0.portal5v-presentation-cadence-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5V_PRESENTATION_CADENCE'
    report_required_regex_extra='smartisax_presentation_cadence=ok'
    report_required_regex_extra2='smartisax_marker_burst_reschedule=ok'
    live_verify="tools/r2-verify-v0.portal5v-presentation-cadence.sh --read-only"
    gate_note="Smartisax v0.6.22/versionCode 39 on top of live/read-only v0.portal5s; keeps 60/90Hz, event-time input, boost-token-retain, marker-burst-reschedule, and adds browser receiver playoutDelayHint=0 plus motion contentHint and RTC playout/drop/freeze diagnostics for Chrome presentation/RVFC gap repair."
    ;;
  v0.portal5w|v0.portal5w-quiet-presentation)
    variant="v0.portal5w-quiet-presentation"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5w-quiet-presentation.sparse.img"
    image_hash="bf7145e79050d65cba96b1c0451c8b5c246957f8ef2fb9c513cc2966db77b593"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5w-quiet-presentation.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5w-quiet-presentation"
    report_pattern="verify-v0.portal5w-quiet-presentation-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5W_QUIET_PRESENTATION'
    report_required_regex_extra='smartisax_quiet_presentation=ok'
    report_required_regex_extra2='smartisax_presentation_cadence=ok'
    live_verify="tools/r2-verify-v0.portal5w-quiet-presentation.sh --read-only"
    gate_note="Smartisax v0.6.23/versionCode 40 on top of live/read-only v0.portal5s; keeps marker-burst-reschedule and receiver presentation cadence repair, then suppresses browser DOM/log churn during WebRTC playback and records RAF main-thread drift beside RVFC cadence."
    ;;
  v0.portal5x|v0.portal5x-presenter-mode)
    variant="v0.portal5x-presenter-mode"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5x-presenter-mode.sparse.img"
    image_hash="3d72fe25ae50542edca42edc0472f70f16deef320fc5dde0a8ecc6eebfad2f6d"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5x-presenter-mode.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5x-presenter-mode"
    report_pattern="verify-v0.portal5x-presenter-mode-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5X_PRESENTER_MODE'
    report_required_regex_extra='smartisax_presenter_mode=ok'
    report_required_regex_extra2='smartisax_quiet_presentation=ok'
    live_verify="tools/r2-verify-v0.portal5x-presenter-mode.sh --read-only"
    gate_note="Smartisax v0.6.24/versionCode 41 on top of live/read-only v0.portal5w; keeps quiet presentation and adds video/canvas/dual presenter modes so strict smoke can compare video RVFC, RAF, canvas draw cadence, canvas media-change cadence, and marker detection source."
    ;;
  v0.portal5y|v0.portal5y-presentation-transport-pacing)
    variant="v0.portal5y-presentation-transport-pacing"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5y-presentation-transport-pacing.sparse.img"
    image_hash="c20ad88972c3395b848f5941b5bf12f8b5674d00da3cf9ccd6fca673ca28e4dc"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5y-presentation-transport-pacing.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5y-presentation-transport-pacing"
    report_pattern="verify-v0.portal5y-presentation-transport-pacing-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5Y_PRESENTATION_TRANSPORT_PACING'
    report_required_regex_extra='smartisax_presentation_transport_pacing=ok'
    report_required_regex_extra2='smartisax_presenter_mode=ok'
    live_verify="tools/r2-verify-v0.portal5y-presentation-transport-pacing.sh --read-only"
    gate_note="Smartisax v0.6.25/versionCode 42 on top of live/read-only v0.portal5x; preserves 90Hz input semantics but paces VirtualDisplay/WebRTC video at 60fps with lower 1080/90 bitrate to reduce packet loss and RVFC/media cadence gaps."
    ;;
  v0.portal5z|v0.portal5z-video-primary-roi-probe)
    variant="v0.portal5z-video-primary-roi-probe"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal5z-video-primary-roi-probe.sparse.img"
    image_hash="3a622e32a540c077075d0e9259a6245338e38a24b65342a09c212a6032fda0df"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal5z-video-primary-roi-probe.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal5z-video-primary-roi-probe"
    report_pattern="verify-v0.portal5z-video-primary-roi-probe-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL5Z_VIDEO_PRIMARY_ROI_PROBE'
    report_required_regex_extra='smartisax_video_primary_roi_probe=ok'
    report_required_regex_extra2='smartisax_presentation_transport_pacing=ok'
    live_verify="tools/r2-verify-v0.portal5z-video-primary-roi-probe.sh --read-only"
    gate_note="Smartisax v0.6.26/versionCode 43 on top of live/read-only v0.portal5y; keeps video as the primary visible presenter, samples only the marker ROI for touch-to-photon detection, drives pending-marker detection from RAF, and preserves v0.portal5y transport pacing."
    ;;
  v0.portal6a|v0.portal6a-marker-draw-sync)
    variant="v0.portal6a-marker-draw-sync"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal6a-marker-draw-sync.sparse.img"
    image_hash="b8d2bbe12c3d889fa83963ea8d8e31e2a47b2a460c075d11b29ba4d1676fcc2a"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal6a-marker-draw-sync.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal6a-marker-draw-sync"
    report_pattern="verify-v0.portal6a-marker-draw-sync-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL6A_MARKER_DRAW_SYNC'
    report_required_regex_extra='smartisax_marker_draw_sync=ok'
    report_required_regex_extra2='smartisax_video_primary_roi_probe=ok'
    live_verify="tools/r2-verify-v0.portal6a-marker-draw-sync.sh --read-only"
    gate_note="Smartisax v0.6.27/versionCode 44 on top of live/read-only v0.portal5z; triggers marker capture boost and marker burst after the marker view participates in Android draw, preserving video-primary ROI probe and 60/90Hz transport pacing."
    ;;
  v0.portal6b|v0.portal6b-draw-urgent-boost)
    variant="v0.portal6b-draw-urgent-boost"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal6b-draw-urgent-boost.sparse.img"
    image_hash="057930f125ce07e5fc3c2940af4ac348102df7e8acbfe83d6a25467e4c3ee235"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal6b-draw-urgent-boost.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal6b-draw-urgent-boost"
    report_pattern="verify-v0.portal6b-draw-urgent-boost-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL6B_DRAW_URGENT_BOOST'
    report_required_regex_extra='smartisax_draw_urgent_boost=ok'
    report_required_regex_extra2='smartisax_marker_draw_sync=ok'
    live_verify="tools/r2-verify-v0.portal6b-draw-urgent-boost.sh --read-only"
    gate_note="Smartisax v0.6.28/versionCode 45 on top of live/read-only v0.portal6a; lets draw-synced marker boosts bypass normal half-frame input boost spacing while preserving 6a marker draw-sync telemetry."
    ;;
  v0.portal6c|v0.portal6c-visible-screenbox)
    variant="v0.portal6c-visible-screenbox"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal6c-visible-screenbox.sparse.img"
    image_hash="df7912827b4201bcff601edcc300fe79654ffdc571dda860272eb6485a247a9a"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal6c-visible-screenbox.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal6c-visible-screenbox"
    report_pattern="verify-v0.portal6c-visible-screenbox-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL6C_VISIBLE_SCREENBOX'
    report_required_regex_extra='smartisax_visible_screenbox=ok'
    report_required_regex_extra2='smartisax_draw_urgent_boost=ok'
    live_verify="tools/r2-verify-v0.portal6c-visible-screenbox.sh --read-only"
    gate_note="Smartisax v0.6.29/versionCode 46 on top of live/read-only v0.portal6b; repairs the real Portal screenBox by removing parent size containment and giving video a stable visible phone aspect box, while preserving 6b WebRTC draw-urgent/input paths."
    ;;
  v0.portal6d|v0.portal6d-display-wake-guard)
    variant="v0.portal6d-display-wake-guard"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal6d-display-wake-guard.sparse.img"
    image_hash="48f3329f3da1496e9c27ce3de7ff2f08fdd4d589f37ee5feaab74b8782bba0e4"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal6d-display-wake-guard.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal6d-display-wake-guard"
    report_pattern="verify-v0.portal6d-display-wake-guard-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL6D_DISPLAY_WAKE_GUARD'
    report_required_regex_extra='smartisax_display_wake_guard=ok'
    report_required_regex_extra2='smartisax_visible_screenbox=ok'
    live_verify="tools/r2-verify-v0.portal6d-display-wake-guard.sh --read-only"
    gate_note="Smartisax v0.6.30/versionCode 47 on top of live/read-only v0.portal6c; keeps the device display awake during real Portal WebRTC sessions so MediaProjection does not stream black frames after the phone sleeps, while preserving visible screenBox, H264 WebRTC, draw-urgent, and input paths."
    ;;
  v0.portal6e|v0.portal6e-encoder-transport-burst)
    variant="v0.portal6e-encoder-transport-burst"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal6e-encoder-transport-burst.sparse.img"
    image_hash="5c1a6d9885dcdff1f9ee0b7277419dc2280b4320cfe3551bd68e901eb4663f83"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal6e-encoder-transport-burst.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal6e-encoder-transport-burst"
    report_pattern="verify-v0.portal6e-encoder-transport-burst-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL6E_ENCODER_TRANSPORT_BURST'
    report_required_regex_extra='smartisax_encoder_transport_burst=ok'
    report_required_regex_extra2='system_b[[:space:]]+image=04cfe9746848f5daee752a13efb18ba3cb938d8c7969d5b48333c965f319a6b7[[:space:]]+sparse_slice=04cfe9746848f5daee752a13efb18ba3cb938d8c7969d5b48333c965f319a6b7'
    live_verify="tools/r2-verify-v0.portal6e-encoder-transport-burst.sh --read-only"
    gate_note="Smartisax v0.6.31/versionCode 48 on top of live/read-only v0.portal6d; clamps 1080p60/90 WebRTC sender bitrate bursts and late-starts the projection frame pump after local SDP to target 1080/60 packet loss and encoder/transport burst before RVFC/T2P work."
    ;;
  v0.portal6f|v0.portal6f-presentation-tail-cadence)
    variant="v0.portal6f-presentation-tail-cadence"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal6f-presentation-tail-cadence.sparse.img"
    image_hash="d0bd5eb4653d8e019fdfea6fbe7815895c9ab57b87bc441b38ed7b8112465d9a"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal6f-presentation-tail-cadence.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal6f-presentation-tail-cadence"
    report_pattern="verify-v0.portal6f-presentation-tail-cadence-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL6F_PRESENTATION_TAIL_CADENCE'
    report_required_regex_extra='smartisax_presentation_tail_cadence=ok'
    report_required_regex_extra2='system_b[[:space:]]+image=0cd94324a512d5cb1fd9eed87f7aa82b49e586062033c08a81a96e7c0ab937b2[[:space:]]+sparse_slice=0cd94324a512d5cb1fd9eed87f7aa82b49e586062033c08a81a96e7c0ab937b2'
    live_verify="tools/r2-verify-v0.portal6f-presentation-tail-cadence.sh --read-only"
    gate_note="Smartisax v0.6.32/versionCode 49 on top of live/read-only v0.portal6e; paces marker-visible tail boosts at full presentation-frame cadence, extends marker visibility for reliable 1080/60 T2P detection, and adds receiver jitter-buffer/RVFC cadence diagnostics while preserving encoder/transport burst behavior."
    ;;
  v0.portal6g|v0.portal6g-rvfc-media-tail)
    variant="v0.portal6g-rvfc-media-tail"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.portal6g-rvfc-media-tail.sparse.img"
    image_hash="d3a938546f197e54ea1f7c08bf300b8d61bf91b9c389bca92a9ddfa018a038fb"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.portal6g-rvfc-media-tail.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.portal6g-rvfc-media-tail"
    report_pattern="verify-v0.portal6g-rvfc-media-tail-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0PORTAL6G_RVFC_MEDIA_TAIL'
    report_required_regex_extra='smartisax_media_callback_tail_repair=ok'
    report_required_regex_extra2='system_b[[:space:]]+image=941c660259f32270eaf4e3a8a5778b8518d4035e0f5efb73a8b704fd7d4b4241[[:space:]]+sparse_slice=941c660259f32270eaf4e3a8a5778b8518d4035e0f5efb73a8b704fd7d4b4241'
    live_verify="tools/r2-verify-v0.portal6g-rvfc-media-tail.sh --read-only"
    gate_note="Smartisax v0.6.33/versionCode 50 on top of live/read-only v0.portal6f; keeps 1080/60 plus 1080/90 strict targets and specifically reduces 1080/60 RVFC/media callback tail clustering by making 60fps smoke preserve 90Hz input semantics, de-phasing the 1080p60 sender to 59fps, narrowing the 60Hz sender window to 7Mbps, and spacing continuity forceFrame cadence at a full media-frame interval."
    ;;
  v0.agent0|v0.agent0-vision-loop)
    variant="v0.agent0-vision-loop"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.agent0-vision-loop.sparse.img"
    image_hash="c4b757bf09edd043c932f76e978aeefe1a426bf57e5c4f8f078084a60dcdbb3f"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.agent0-vision-loop.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.agent0-vision-loop"
    report_pattern="verify-v0.agent0-vision-loop-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0AGENT0_VISION_LOOP'
    report_required_regex_extra='PASS_AGENT0_OFFLINE_TESTS|agent0_extra_offline_checks=ok|/api/agent/status|mimo-v2.5|deepseek-v4-flash'
    live_verify="tools/r2-verify-v0.agent0-vision-loop.sh --read-only"
    gate_note="Smartisax v0.7.0/versionCode 51 on top of live/read-only v0.portal6g; adds a local Shell-started on-device Agent runtime with MiMo V2.5 vision-first planner, DeepSeek text fallback, mock provider, JPEG/Base64 screen observation, and narrow tap/swipe/BACK/HOME/wait/finish/ask_user action surface. No remote HTTP Agent start/control; /api/input remains absent."
    ;;
  v0.agent0.1|v0.agent0.1-vision-guard)
    variant="v0.agent0.1-vision-guard"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.agent0.1-vision-guard.sparse.img"
    image_hash="4456d0b9e3d2b05a05bebfca08424a4ee4dd5f61d3240a83a93b2a7dfb9b6458"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.agent0.1-vision-guard.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.agent0.1-vision-guard"
    report_pattern="verify-v0.agent0.1-vision-guard-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0AGENT01_VISION_GUARD'
    report_required_regex_extra='PASS_AGENT0_OFFLINE_TESTS|agent01_extra_offline_checks=ok|postActionCheck|coordinate_edge_guard|finish_requires_verified_screen_change|repeated_tap_no_screen_change'
    live_verify="tools/r2-verify-v0.agent0.1-vision-guard.sh --read-only"
    gate_note="Smartisax v0.7.1/versionCode 52 on top of live/read-only v0.agent0; repairs the on-device Agent with post-action observation checks, finish gating after UI actions, coordinate edge guard, repeated no-change tap pause, screenshot fingerprints, and visible step transcript output while preserving the narrow action surface and no remote HTTP Agent start/control."
    ;;
  v0.agent0.2|v0.agent0.2-one-step)
    variant="v0.agent0.2-one-step"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.agent0.2-one-step.sparse.img"
    image_hash="b30c3d6a1ed6ba0c9f31ae722b77c869810be734f73db8131d3b6f5e63efc2a9"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.agent0.2-one-step.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.agent0.2-one-step"
    report_pattern="verify-v0.agent0.2-one-step-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0AGENT02_ONE_STEP'
    report_required_regex_extra='PASS_AGENT0_OFFLINE_TESTS|agent02_extra_offline_checks=ok|one_step|side_bar_zoom_type|IWindowManager.transact\(2001\)|right_edge_swipe|back_key'
    live_verify="tools/r2-verify-v0.agent0.2-one-step.sh --read-only"
    gate_note="Smartisax v0.7.2/versionCode 53 on top of live/read-only v0.agent0.1; teaches the on-device Agent a narrow one_step enter/exit action for Smartisan One Step mode, using programmatic WindowManager transact first and touch/key fallback second, while preserving post-action observation guards and no remote HTTP Agent start/control."
    ;;
  v0.agent0.3|v0.agent0.3-one-step-bind-wait)
    variant="v0.agent0.3-one-step-bind-wait"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.agent0.3-one-step-bind-wait.sparse.img"
    image_hash="afc2d90ceee5e59036c4f9dd4ae7e4096dd1284f5614f4e6afa5c7ad3c8ae056"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.agent0.3-one-step-bind-wait.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.agent0.3-one-step-bind-wait"
    report_pattern="verify-v0.agent0.3-one-step-bind-wait-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0AGENT03_ONE_STEP_BIND_WAIT'
    report_required_regex_extra='PASS_AGENT0_OFFLINE_TESTS|agent03_extra_offline_checks=ok|PROGRAMMATIC_WAIT_MS|programmaticRetry|one_step_state_guard|one_step_enter_not_visible'
    live_verify="tools/r2-verify-v0.agent0.3-one-step-bind-wait.sh --read-only"
    gate_note="Smartisax v0.7.3/versionCode 54 on top of live/read-only v0.agent0.2; repairs One Step Agent execution by waiting for async SidebarService binding after IWindowManager.transact(2001), retrying once, and pausing immediately if enter/exit does not reach the requested visible state."
    ;;
  v0.agent0.4|v0.agent0.4-home-onestep-settings-guard)
    variant="v0.agent0.4-home-onestep-settings-guard"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.agent0.4-home-onestep-settings-guard.sparse.img"
    image_hash="c3aa40da9294a3db7e28aa81e91bfd244b717d11a0c96fd71b1b1b28d2107fc5"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.agent0.4-home-onestep-settings-guard.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.agent0.4-home-onestep-settings-guard"
    report_pattern="verify-v0.agent0.4-home-onestep-settings-guard-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0AGENT04_HOME_ONESTEP_SETTINGS_GUARD'
    report_required_regex_extra='PASS_AGENT0_OFFLINE_TESTS|agent04_extra_offline_checks=ok|repeated_key_no_screen_change|foreground\.isSmartisaxShell|gear-shaped Settings icon'
    live_verify="tools/r2-verify-v0.agent0.4-home-onestep-settings-guard.sh --read-only"
    gate_note="Smartisax v0.7.4/versionCode 55 on top of live/read-only v0.agent0.3; fixes Settings-open planning from SmartisaxShell by avoiding repeated HOME loops and routing Settings through One Step's top app strip, while adding a repeated key no-screen-change guard and preserving no remote HTTP Agent start/control."
    ;;
  v0.agent0.5|v0.agent0.5-reobserve-on-screen-change)
    variant="v0.agent0.5-reobserve-on-screen-change"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.agent0.5-reobserve-on-screen-change.sparse.img"
    image_hash="09c157326d12dd95b5b0aaaa7783daebb0292e46cd1fb064923cd33654f17f47"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.agent0.5-reobserve-on-screen-change.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.agent0.5-reobserve-on-screen-change"
    report_pattern="verify-v0.agent0.5-reobserve-on-screen-change-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0AGENT05_REOBSERVE_ON_SCREEN_CHANGE'
    report_required_regex_extra='PASS_AGENT0_OFFLINE_TESTS|agent05_extra_offline_checks=ok|screen_freshness_guard|screen_changed_before_action|coordinate_guard_after_screen_change_reobserve|visualDistance|changedCells'
    live_verify="tools/r2-verify-v0.agent0.5-reobserve-on-screen-change.sh --read-only"
    gate_note="Smartisax v0.7.5/versionCode 56 on top of live/read-only v0.agent0.4; moves stale-coordinate recovery from prompt-only guidance into runtime material screen-change checks that skip stale UI actions and reobserve/replan before executing guarded edge taps."
    ;;
  v0.agent0.6|v0.agent0.6-accessibility-tree)
    variant="v0.agent0.6-accessibility-tree"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.agent0.6-accessibility-tree.sparse.img"
    image_hash="8f9c050815555ca38c0c7aa35fb3ed88497f4680e57ad8e15a3d75072c298fa7"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.agent0.6-accessibility-tree.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.agent0.6-accessibility-tree"
    report_pattern="verify-v0.agent0.6-accessibility-tree-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0AGENT06_ACCESSIBILITY_TREE'
    report_required_regex_extra='PASS_AGENT0_OFFLINE_TESTS|agent06_extra_offline_checks=ok|accessibilityTree|click_node|accessibility_action_guard|enabled_accessibility_services'
    live_verify="tools/r2-verify-v0.agent0.6-accessibility-tree.sh --read-only"
    gate_note="Smartisax v0.7.6/versionCode 57 on top of live/read-only v0.agent0.5; adds compact Accessibility tree observations and a narrow click_node action backed by AccessibilityNodeInfo.performAction(ACTION_CLICK), while preserving no shell/root/ADB/fastboot Agent actions."
    ;;
  v0.agent0.7|v0.agent0.7-window-preflight)
    variant="v0.agent0.7-window-preflight"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.agent0.7-window-preflight.sparse.img"
    image_hash="d16518056abea641cf51e8d944eb517a00dfdbd3d4ba7ef44a5cbad30400c7cc"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.agent0.7-window-preflight.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.agent0.7-window-preflight"
    report_pattern="verify-v0.agent0.7-window-preflight-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0AGENT07_WINDOW_PREFLIGHT'
    report_required_regex_extra='PASS_AGENT0_OFFLINE_TESTS|agent07_extra_offline_checks=ok|android_accessibility_active_plus_windows|getWindows|windowCount|provider_network_guard|paused_provider_error'
    live_verify="tools/r2-verify-v0.agent0.7-window-preflight.sh --read-only"
    gate_note="Smartisax v0.7.7/versionCode 58 on top of live/read-only v0.agent0.6; extends Accessibility observations and click_node lookup to active plus interactive window roots, adds visible provider planning/network/timeout transcript guards, and preserves no shell/root/ADB/fastboot Agent actions."
    ;;
  v0.agent0.8|v0.agent0.8-onestep-a11y-nodes)
    variant="v0.agent0.8-onestep-a11y-nodes"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.agent0.8-onestep-a11y-nodes.sparse.img"
    image_hash="3f0ea7fb8f3bed0dcf9e8c3582e40c02f0b2db59991ef606a887b8d7cd979f8b"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.agent0.8-onestep-a11y-nodes.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.agent0.8-onestep-a11y-nodes"
    report_pattern="verify-v0.agent0.8-onestep-a11y-nodes-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0AGENT08_ONESTEP_A11Y_NODES'
    report_required_regex_extra='PASS_AGENT0_OFFLINE_TESTS|agent08_extra_offline_checks=ok|sidebar_agent_onestep_a11y_nodes=ok|one_step_visibility_recovery_home_exit_enter|smartisax:onestep:app'
    live_verify="tools/r2-verify-v0.agent0.8-onestep-a11y-nodes.sh --read-only"
    gate_note="Smartisax v0.7.8/versionCode 59 on top of live/read-only v0.agent0.7; adds One Step enter visible-state recovery and patches Sidebar dynamic top app strip with Agent-friendly Accessibility nodes whose ACTION_CLICK opens the bound AppItem."
    ;;
  v0.agent0.9|v0.agent0.9-worker-a11y-targets)
    variant="v0.agent0.9-worker-a11y-targets"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.agent0.9-worker-a11y-targets.sparse.img"
    image_hash="648320622194a61fa0f4c4b9d30f5d395c6f20928e5c53bd98896c4a705a6cfc"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.agent0.9-worker-a11y-targets.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.agent0.9-worker-a11y-targets"
    report_pattern="verify-v0.agent0.9-worker-a11y-targets-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0AGENT09_WORKER_A11Y_TARGETS'
    report_required_regex_extra='PASS_AGENT0_OFFLINE_TESTS|agent09_extra_offline_checks=ok|agent_worker_not_alive|accessibilityTargets|oneStepAppNodeCount|settingsNodeCount|sidebar_agent_onestep_a11y_nodes=ok'
    live_verify="tools/r2-verify-v0.agent0.9-worker-a11y-targets.sh --read-only"
    gate_note="Smartisax v0.7.9/versionCode 60 on top of live/read-only v0.agent0.8; reconciles dead Agent worker status and surfaces Agent-visible One Step app/Settings Accessibility target counts while preserving the v0.8 Sidebar app-node patch."
    ;;
  v0.agent0.10|v0.agent0.10-finish-target-verify)
    variant="v0.agent0.10-finish-target-verify"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.agent0.10-finish-target-verify.sparse.img"
    image_hash="66ce7c3013138f05e7789d851ebadd8f5cb686b208084331270b11e82df0d8bc"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.agent0.10-finish-target-verify.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.agent0.10-finish-target-verify"
    report_pattern="verify-v0.agent0.10-finish-target-verify-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0AGENT010_FINISH_TARGET_VERIFY'
    report_required_regex_extra='PASS_AGENT0_OFFLINE_TESTS|agent010_extra_offline_checks=ok|finishTargetVerification|finish_target_verified|settings_target_visible|foregroundPackageMatched|accessibilityWindowMatched|accessibilityPackageNodeMatched|sidebar_agent_onestep_a11y_nodes=ok'
    live_verify="tools/r2-verify-v0.agent0.10-finish-target-verify.sh --read-only"
    gate_note="Smartisax v0.7.10/versionCode 61 on top of live/read-only v0.agent0.9; makes finish verification target-aware for Settings-open goals while preserving worker reconciliation, A11y target counts, click_node, and the Sidebar app-node patch."
    ;;
  v0.agent0.11|v0.agent0.11-map-home-native-heading)
    variant="v0.agent0.11-map-home-native-heading"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.agent0.11-map-home-native-heading.sparse.img"
    image_hash="3c41951b595adc53e457be2d55eacc512dffaa49aded058362302745ba2083c4"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.agent0.11-map-home-native-heading.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.agent0.11-map-home-native-heading"
    report_pattern="verify-v0.agent0.11-map-home-native-heading-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0AGENT011_MAP_HOME_NATIVE_HEADING'
    report_required_regex_extra='smartisax_apk_semantics=ok|Native bridge heading|MapLibre'
    live_verify="tools/r2-verify-v0.agent0.11-map-home-native-heading.sh --read-only"
    gate_note="Smartisax v0.7.12/versionCode 63 on top of live/read-only v0.agent0.10; ships the MapLibre WebView map home, LiveSystem-style dock, MapLibre vendor assets, and Native SensorManager heading bridge while preserving Agent/Portal/Wireless ADB plus the Sidebar app-node patch."
    ;;
  v0.agent0.12|v0.agent0.12-dock-settings-polish)
    variant="v0.agent0.12-dock-settings-polish"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.agent0.12-dock-settings-polish.sparse.img"
    image_hash="d25e67eb19cfc775b0083d315706ad95610d5b1c679a3a20f1fb4b4eb9d59066"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.agent0.12-dock-settings-polish.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.agent0.12-dock-settings-polish"
    report_pattern="verify-v0.agent0.12-dock-settings-polish-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0AGENT012_DOCK_SETTINGS_POLISH'
    report_required_regex_extra='smartisax_apk_semantics=ok|MapLibre|Native heading|/api/agent/status'
    live_verify="tools/r2-verify-v0.agent0.12-dock-settings-polish.sh --read-only"
    gate_note="Smartisax v0.7.13/versionCode 64 on top of live/read-only v0.agent0.11; folds Agent/Portal into Settings, removes separate Agent/Portal dock pages, adds recenter icon state, and polishes collapsed/realtime/fullscreen dock behavior while preserving MapLibre home, Native heading, Agent/Portal/Wireless ADB, and the Sidebar app-node patch."
    ;;
  v0.agent0.13|v0.agent0.13-dock-quick-toggles)
    variant="v0.agent0.13-dock-quick-toggles"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.agent0.13-dock-quick-toggles.sparse.img"
    image_hash="7c7e6c8bdedc57174c43fe9078cf242119d50ab85c23cedcf700839777fb2f98"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.agent0.13-dock-quick-toggles.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.agent0.13-dock-quick-toggles"
    report_pattern="verify-v0.agent0.13-dock-quick-toggles-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0AGENT013_DOCK_QUICK_TOGGLES'
    report_required_regex_extra='smartisax_apk_semantics=ok|getQuickToggleStatus|toggleQuickControl|setQuickBrightness|screen_off_timeout_back_up'
    live_verify="tools/r2-verify-v0.agent0.13-dock-quick-toggles.sh --read-only"
    gate_note="Smartisax v0.7.14/versionCode 65 on top of live/read-only v0.agent0.12; adds a native Dock copy of the current Smartisan quick switches and brightness slider while preserving MapLibre home, Native heading, Agent/Portal/Wireless ADB, and the Sidebar app-node patch."
    ;;
  v0.agent0.14|v0.agent0.14-dock-quick-toggles-scroll)
    variant="v0.agent0.14-dock-quick-toggles-scroll"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.agent0.14-dock-quick-toggles-scroll.sparse.img"
    image_hash="27873bb6a989371189e76cb73802b599fcf8431c2110565c7157488292f33d2c"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.agent0.14-dock-quick-toggles-scroll.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.agent0.14-dock-quick-toggles-scroll"
    report_pattern="verify-v0.agent0.14-dock-quick-toggles-scroll-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0AGENT014_DOCK_QUICK_TOGGLES_SCROLL'
    report_required_regex_extra='smartisax_apk_semantics=ok|touch-action: pan-y|-webkit-overflow-scrolling: touch|touchstart'
    live_verify="tools/r2-verify-v0.agent0.14-dock-quick-toggles-scroll.sh --read-only"
    gate_note="Smartisax v0.7.15/versionCode 66 on top of live/read-only v0.agent0.13; keeps the native Dock quick switches and fixes half-height dock reachability with a taller snap, compact quick grid, pan-y scrolling, and Android touch fallback for the dock handle."
    ;;
  v0.agent0.15|v0.agent0.15-lock-screen-restore)
    variant="v0.agent0.15-lock-screen-restore"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.agent0.15-lock-screen-restore.sparse.img"
    image_hash="5c4500fb5c95092887b5621a451f0f6277902b64ad416d1474f6f5106f349649"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.agent0.15-lock-screen-restore.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.agent0.15-lock-screen-restore"
    report_pattern="verify-v0.agent0.15-lock-screen-restore-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0AGENT015_LOCK_SCREEN_RESTORE'
    report_required_regex_extra='smartisax_apk_semantics=ok|lock_screen_restore_semantics=ok'
    live_verify="tools/r2-verify-v0.agent0.15-lock-screen-restore.sh --read-only"
    gate_note="Smartisax v0.7.16/versionCode 67 on top of live/read-only v0.agent0.14; restores normal lock-screen behavior by removing ShellActivity KEEP_SCREEN_ON/TURN_SCREEN_ON defaults and scheduling the Dock one-key lock through the stock goToSleep path with power-key fallback."
    ;;
  v0.agent0.16|v0.agent0.16-dock-status-stability)
    variant="v0.agent0.16-dock-status-stability"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.agent0.16-dock-status-stability.sparse.img"
    image_hash="c98f97cd5bb6001b35eb190aa27c0e73406eaf92cd1310193eda66e5fde21578"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.agent0.16-dock-status-stability.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.agent0.16-dock-status-stability"
    report_pattern="verify-v0.agent0.16-dock-status-stability-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0AGENT016_DOCK_STATUS_STABILITY'
    report_required_regex_extra='dock_status_stability_semantics=ok'
    report_required_regex_extra2='torch_callback_no_setting_write_semantics=ok'
    report_required_regex_extra3='exact_current_layout_semantics=ok'
    live_verify="tools/r2-verify-v0.agent0.16-dock-status-stability.sh --read-only"
    gate_note="Smartisax v0.7.17/versionCode 68 on top of live/read-only v0.agent0.15; adds guarded lifecycle status synchronization, deferred scoped refresh, running-only Agent/Portal polling, RAF-batched solid-surface Dock dragging, complete brightness labels, restored Agent transcript evidence, and CameraManager TorchCallback state without Smartisax torch_state setting writes. Candidate is offline/preflight only until the exact B-slot flash confirmation and post-boot acceptance."
    ;;
  v0.agent0.16.1|v0.agent0.16.1-portal-stop-status)
    variant="v0.agent0.16.1-portal-stop-status"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.agent0.16.1-portal-stop-status.sparse.img"
    image_hash="cd917ecce2f03a453f963d35ddaff03a79497e0e226bae7a736473a8625c4d74"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.agent0.16.1-portal-stop-status.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.agent0.16.1-portal-stop-status"
    report_pattern="verify-v0.agent0.16.1-portal-stop-status-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0AGENT0161_PORTAL_STOP_STATUS'
    report_required_regex_extra='dock_status_stability_semantics=ok'
    report_required_regex_extra2='torch_callback_no_setting_write_semantics=ok'
    report_required_regex_extra3='exact_current_layout_semantics=ok'
    live_verify="tools/r2-verify-v0.agent0.16.1-portal-stop-status.sh --read-only"
    gate_note="Smartisax v0.7.18/versionCode 69, rebuilt from the live-proven v0.agent0.15 rollback point with all v0.agent0.16 behavior plus a normal Portal-disable status correction. Candidate is offline/preflight only until the exact B-slot flash confirmation and post-boot acceptance."
    ;;
  v0.kg2|v0.kg2-keyguard-noop-on-agent016)
    variant="v0.kg2-keyguard-noop-on-agent016"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.kg2-keyguard-noop-on-agent016.sparse.img"
    image_hash="23785e8c540f80cf983269d9c3cd81a5584c3d0c59fa0a77644b81b52ffebec8"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.kg2-keyguard-noop-on-agent016.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.kg2-keyguard-noop-on-agent016"
    report_pattern="verify-v0.kg2-keyguard-noop-on-agent016-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0KG2_KEYGUARD_NOOP_ON_AGENT016'
    report_required_regex_extra='shared_blocks_clone_inode=ok'
    report_required_regex_extra2='package_manifest_shared_uid_certificate=unchanged'
    report_required_regex_extra3='raw_layout=ok'
    report_required_regex_extra4='ext4_super_times=normalized epoch=1784379600'
    live_verify="tools/r2-verify-v0.kg2-keyguard-noop-on-agent016.sh --read-only"
    gate_note="High-risk KeyguardSmartisan shared-UID no-op signature-boundary gate built only from live-accepted v0.agent0.16.1. The probe keeps every ZIP entry byte-identical and the original Smartisan v1 certificate, retains the stock inode at a hidden non-.apk path, and changes only one APK v2 magic byte. Flash only after the exact Keyguard no-op confirmation; behavior patch remains forbidden until this no-op passes live."
    ;;
  v0.kg2-torch|null-guard|v0.kg2-torch-observer-null-guard)
    variant="v0.kg2-torch-observer-null-guard"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.kg2-torch-observer-null-guard.sparse.img"
    image_hash="160ce0055b33517db545e0c653d456b313f92c4449d0d22d9df56ccb50806362"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.kg2-torch-observer-null-guard.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.kg2-torch-observer-null-guard"
    report_pattern="verify-v0.kg2-torch-observer-null-guard-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0KG2_TORCH_OBSERVER_NULL_GUARD'
    report_required_regex_extra='extra_isolated_logical_blocks=469 665 9932'
    report_required_regex_extra2='package_manifest_shared_uid_certificate=unchanged'
    report_required_regex_extra3='raw_layout=ok'
    report_required_regex_extra4='ext4_super_times=normalized epoch=1784440800'
    live_verify="tools/r2-verify-v0.kg2-torch-observer-null-guard.sh --read-only"
    gate_note="First Keyguard behavior candidate on top of the live-accepted v0.kg2 no-op. It changes only classes2.dex KeyguardViewManager\$4.onChange(Z)V, adding a null guard before setTorchState, while retaining the original Smartisan certificate shell, held stock inode, package/shared-UID identity, and every unrelated payload. Flash only after its independent exact B-slot confirmation."
    ;;
  v0.kg2-native-dock|v0.kg2-native-dock-phase1)
    die "v0.kg2-native-dock-phase1 is retired historical evidence. Use v0.sidebar-kotlin-rewrite.5."
    ;;
  v0.kg2-native-dock-phase1-shadow-repair)
    die "v0.kg2-native-dock-phase1-shadow-repair is retired historical evidence. Use v0.sidebar-kotlin-rewrite.5."
    ;;
  v0.kg2-native-dock-visual-restoration)
    die "v0.kg2-native-dock-visual-restoration is superseded and must not be flashed. Use v0.sidebar-kotlin-rewrite.5."
    ;;
  v0.kg2-native-dock-visual-restoration-v74)
    die "v0.kg2-native-dock-visual-restoration-v74 is retired historical evidence. Use v0.sidebar-kotlin-rewrite.5."
    ;;
  v0.sidebar-kotlin-rewrite)
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.sparse.img"
    image_hash="7c3aa9b707bf5cbf8f9716c998052e060e5d1034350fbfa69a6b8af4e1800eef"
    verifier="${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.sidebar-kotlin-rewrite"
    report_pattern="verify-v0.sidebar-kotlin-rewrite-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_SIDEBAR_KOTLIN_REWRITE'
    report_required_regex_extra='system_b_avb_fec_ext4=ok'
    report_required_regex_extra2='frozen_retained_partitions=ok'
    report_required_regex_extra3='candidate_kotlin_sidebar_signature_boundary=expected_invalid_carried_oem_block'
    report_required_regex_extra4='manifest_components_and_oem_abi=ok'
    live_verify="tools/r2-verify-sidebar-kotlin-rewrite-device.sh --read-only"
    gate_note="Complete Kotlin rewrite of Sidebar/One Step on the accepted kg2 baseline. The functional core is JVM-tested and the offline candidate preserves package/components/providers/windows plus all non-system_b partitions. Its copied 4096-byte OEM v2/v3 certificate block has the same known invalid content-integrity boundary as the accepted patched Sidebar, so boot/package parsing and all interactive behavior remain a high-risk live acceptance gate."
    ;;
  v0.sidebar-kotlin-rewrite.1)
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.1.sparse.img"
    image_hash="52d4694d5912d812935116ee13683536d64104714a21c37e06eb4452d6d5e344"
    verifier="${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-1.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.sidebar-kotlin-rewrite.1"
    report_pattern="verify-v0.sidebar-kotlin-rewrite.1-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_SIDEBAR_KOTLIN_REWRITE_1'
    report_required_regex_extra='system_b_avb_fec_ext4=ok'
    report_required_regex_extra2='frozen_retained_partitions=ok'
    report_required_regex_extra3='candidate_kotlin_sidebar_signature_boundary=expected_invalid_carried_oem_block'
    report_required_regex_extra4='manifest_components_and_oem_abi=ok'
    report_required_regex_extra5='accessibility_observer_and_registration_retry=ok'
    live_verify="tools/r2-verify-sidebar-kotlin-rewrite-1-device.sh --read-only"
    gate_note="Minimal Kotlin Sidebar compatibility repair on the accepted kg2 baseline. It preserves the functional core and OEM carrier while matching stock observer-driven accessibility startup semantics and adding a pure, bounded 20-attempt framework callback registration retry policy. Offline gates preserve all non-system_b partitions. The copied OEM v2/v3 certificate block keeps the known invalid content-integrity boundary; boot/package parsing and manual One Step entry remain separate live gates."
    ;;
  v0.sidebar-kotlin-rewrite.2)
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.2.sparse.img"
    image_hash="5be1000ed07277c7ab107efde706e17347b267f1093ddf6a7915f10a2df6b523"
    verifier="${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-2.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.sidebar-kotlin-rewrite.2"
    report_pattern="verify-v0.sidebar-kotlin-rewrite.2-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_SIDEBAR_KOTLIN_REWRITE_2'
    report_required_regex_extra='system_b_avb_fec_ext4=ok'
    report_required_regex_extra2='frozen_retained_partitions=ok'
    report_required_regex_extra3='candidate_kotlin_sidebar_signature_boundary=expected_invalid_carried_oem_block'
    report_required_regex_extra4='manifest_components_and_oem_abi=ok'
    report_required_regex_extra5='app_strip_reorder_and_selection_limit=ok'
    live_verify="tools/r2-verify-sidebar-kotlin-rewrite-2-device.sh --read-only"
    gate_note="Second-half Kotlin Sidebar interaction tranche on the live-accepted .1 behavior. It adds pure app-strip reordering with stock-compatible descending weights, batched Provider persistence, and a pure 20-app picker limit while retaining the observer and registration compatibility repair. Offline gates preserve all non-system_b partitions. Actual drag/drop persistence, app launch, visual parity, and repeated entry/exit remain separate live acceptance gates."
    ;;
  v0.sidebar-kotlin-rewrite.3)
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.3.sparse.img"
    image_hash="9376a83f033d9afc2d566fa1ece62c3e0ad1b3f9970d1791835f535a11584806"
    verifier="${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-3.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.sidebar-kotlin-rewrite.3"
    report_pattern="verify-v0.sidebar-kotlin-rewrite.3-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_SIDEBAR_KOTLIN_REWRITE_3'
    report_required_regex_extra='system_b_avb_fec_ext4=ok'
    report_required_regex_extra2='frozen_retained_partitions=ok'
    report_required_regex_extra3='candidate_kotlin_sidebar_signature_boundary=expected_invalid_carried_oem_block'
    report_required_regex_extra4='manifest_components_and_oem_abi=ok'
    report_required_regex_extra5='accessibility_observer_and_registration_retry=ok'
    report_required_regex_extra6='app_strip_reorder_and_selection_limit=ok'
    report_required_regex_extra7='stock_visual_shell_geometry_and_assets=ok'
    live_verify="tools/r2-verify-sidebar-kotlin-rewrite-3-device.sh --read-only"
    gate_note="Kotlin Sidebar visual-restoration candidate on top of the .2 interaction tranche. It restores the retained stock bottom strip, stock-height icon-only top tools, and three stock task-view cells through a pure visual planner while preserving the earlier functional core and compatibility policies. Offline evidence cannot establish pixel parity; live launch, screenshot comparison, drag/drop persistence, and repeated entry/exit remain separate acceptance gates."
    ;;
  v0.sidebar-kotlin-rewrite.4)
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.4.sparse.img"
    image_hash="e2c4f0e111800b713543da1b3bd23983e9dca575306eb16e7e3333eb5d42974a"
    verifier="${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-4.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.sidebar-kotlin-rewrite.4"
    report_pattern="verify-v0.sidebar-kotlin-rewrite.4-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_SIDEBAR_KOTLIN_REWRITE_4'
    report_required_regex_extra='system_b_avb_fec_ext4=ok'
    report_required_regex_extra2='frozen_retained_partitions=ok'
    report_required_regex_extra3='candidate_kotlin_sidebar_signature_boundary=expected_invalid_carried_oem_block'
    report_required_regex_extra4='manifest_components_and_oem_abi=ok'
    report_required_regex_extra5='accessibility_observer_and_registration_retry=ok'
    report_required_regex_extra6='app_strip_reorder_and_selection_limit=ok'
    report_required_regex_extra7='stock_visual_shell_geometry_and_assets=ok'
    report_required_regex_extra8='black_background_padding_and_oem_task_geometry=ok'
    live_verify="tools/r2-verify-sidebar-kotlin-rewrite-4-device.sh --read-only"
    gate_note="Minimal visual-contract correction on top of the live-launched .3 candidate. It changes only the black top background, retained 5px content padding, and stock 267x579px task cells with 6px spacing; the Kotlin functional core, accessibility compatibility, framework registration retry, app-strip persistence, and selection policy remain unchanged. Offline evidence cannot establish pixel parity; live launch and screenshot comparison remain separate acceptance gates."
    ;;
  v0.sidebar-kotlin-rewrite.5)
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.5.sparse.img"
    image_hash="ddd55d57bc91c656d4ca0ca46560aab30181e588cf2d485273e96e276731c129"
    verifier="${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-5.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.sidebar-kotlin-rewrite.5"
    report_pattern="verify-v0.sidebar-kotlin-rewrite.5-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_SIDEBAR_KOTLIN_REWRITE_5'
    report_required_regex_extra='system_b_avb_fec_ext4=ok'
    report_required_regex_extra2='frozen_retained_partitions=ok'
    report_required_regex_extra3='candidate_kotlin_sidebar_signature_boundary=expected_invalid_carried_oem_block'
    report_required_regex_extra4='manifest_components_and_oem_abi=ok'
    report_required_regex_extra5='accessibility_observer_and_registration_retry=ok'
    report_required_regex_extra6='app_strip_reorder_and_selection_limit=ok'
    report_required_regex_extra7='stock_visual_shell_geometry_and_assets=ok'
    report_required_regex_extra8='black_background_padding_and_oem_task_geometry=ok'
    report_required_regex_extra9='stock_icon_frame_gap_and_three_tool_contracts=ok'
    live_verify="tools/r2-verify-sidebar-kotlin-rewrite-5-device.sh --read-only"
    gate_note="Focused visual and behavior correction on top of .4. It paints the task-area underlay with the retained stock background so structural task-cell spacing does not render as dark seams, restores the stock 45dp slot/41dp frame/icon-content ratio for the app strip, and reconnects PIN, recent-photo, and dictionary tools through pure policies plus thin OEM boundary adapters. Offline evidence cannot establish pixel parity or live OEM Provider/WindowManager behavior; launch, screenshot comparison, and all three tools remain separate live acceptance gates."
    ;;
  v0.sidebar-oem-restore)
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-oem-restore.sparse.img"
    image_hash="67f14b2e06381395c0dd4d6337112687ac6f8a4322019c40533d011be7568437"
    verifier="${ROOT_DIR}/tools/r2-verify-sidebar-oem-restore.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.sidebar-oem-restore"
    report_pattern="verify-v0.sidebar-oem-restore-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_SIDEBAR_OEM_RESTORE'
    report_required_regex_extra='system_b_avb_fec_ext4=ok'
    report_required_regex_extra2='frozen_retained_partitions=ok'
    report_required_regex_extra3='candidate_oem_sidebar_signature_boundary=expected_invalid_carried_oem_block'
    report_required_regex_extra4='stock_oem_carrier_exact=ok'
    report_required_regex_extra5='sparse_system_b_slice=ok'
    live_verify="tools/r2-verify-sidebar-oem-restore-device.sh --read-only"
    gate_note="Minimal rollback from current .5: only system_b changes, and the selected Sidebar APK is restored byte-for-byte to the accepted pre-Kotlin kg2 carrier. All eight non-system_b partitions remain byte-identical to .5. The flash preserves /data; no Sidebar data clear or factory reset is part of this gate."
    ;;
  v0.sidebar-top-music.0)
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.0.sparse.img"
    image_hash="b7efa1be9ab581b03f185361f3bc9caf111d6ea1695c1dbb60e622626d20b0bc"
    verifier="${ROOT_DIR}/tools/r2-verify-sidebar-top-music.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.sidebar-top-music.0"
    report_pattern="verify-v0.sidebar-top-music.0-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_SIDEBAR_TOP_MUSIC_0'
    report_required_regex_extra='system_b_avb_fec_ext4=ok'
    report_required_regex_extra2='frozen_retained_partitions=ok'
    report_required_regex_extra3='candidate_top_music_sidebar_signature_boundary=expected_invalid_carried_oem_block'
    report_required_regex_extra4='apk_oem_manifest_classes_app_strip=byte_identical'
    report_required_regex_extra5='top_music_namespace_and_core=ok'
    report_required_regex_extra6='oem_manifest_classes_components_and_app_strip_preserved=ok'
    report_required_regex_extra7='sparse_system_b_slice=ok'
    live_verify="tools/r2-verify-sidebar-top-music-device.sh --read-only"
    gate_note="First native Sidebar top-music candidate on the live-proven OEM restore carrier. It changes only the existing title-slot layouts and adds isolated Kotlin code as classes2.dex; OEM manifest/classes.dex, app strip, task windows, providers, and framework binding remain unchanged. Offline evidence cannot establish live MediaSession/Binder behavior, transport controls, lyrics, punch-hole masking, visual parity, or regression-free One Step tools."
    ;;
  v0.sidebar-top-music.1)
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.1.sparse.img"
    image_hash="7236b37a0e5e89080b7b9344bf73a3c835c5fdd45ed7c4c70e033a478403d365"
    verifier="${ROOT_DIR}/tools/r2-verify-sidebar-top-music-1.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.sidebar-top-music.1"
    report_pattern="verify-v0.sidebar-top-music.1-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_SIDEBAR_TOP_MUSIC_1'
    report_required_regex_extra='system_b_avb_fec_ext4=ok'
    report_required_regex_extra2='frozen_retained_partitions=ok'
    report_required_regex_extra3='candidate_top_music_1_sidebar_signature_boundary=expected_invalid_carried_oem_block'
    report_required_regex_extra4='apk_oem_manifest_classes_app_strip=byte_identical'
    report_required_regex_extra5='kotlin_callable_reference_abi=ok'
    report_required_regex_extra6='top_music_namespace_and_core=ok'
    report_required_regex_extra7='sparse_system_b_slice=ok'
    live_verify="tools/r2-verify-sidebar-top-music-1-device.sh --read-only"
    gate_note="Minimal repair of the failed top-music.0 carrier. UI/layout/core behavior stays scoped to .0, while final classes2.dex is required to contain zero Kotlin callable-reference ABI classes. Boot-time Keyguard is now expected to show; four-window and music interaction acceptance remain post-unlock/manual gates."
    ;;
  v0.sidebar-top-music.2)
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.2.sparse.img"
    image_hash="112a9be45bf025aeeea5cbaaa4504b43c6e74a90318a4e83bed72185ecf82219"
    verifier="${ROOT_DIR}/tools/r2-verify-sidebar-top-music-2.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.sidebar-top-music.2"
    report_pattern="verify-v0.sidebar-top-music.2-complete-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_SIDEBAR_TOP_MUSIC_2_COMPLETE'
    report_required_regex_extra='system_b_avb_fec_ext4=ok'
    report_required_regex_extra2='frozen_retained_partitions=ok'
    report_required_regex_extra3='candidate_top_music_2_sidebar_signature_boundary=expected_invalid_carried_oem_block'
    report_required_regex_extra4='apk_changed_members=classes2.dex'
    report_required_regex_extra5='embedded_services_jar=reviewed_candidate_exact'
    report_required_regex_extra6='services_jar_manifest_contract=ok'
    report_required_regex_extra7='sparse_system_b_slice=ok'
    live_verify="tools/r2-verify-sidebar-top-music-2-device.sh --read-only"
    gate_note="Focused repair on the physical .1 baseline. Sidebar classes2.dex changes only the pure lyric/backdrop policy and Canvas shell; services.jar classes2.dex replaces FooDisplay's nonexistent reflected WMS method with the existing display-aware DisplayContentSmtEx lookup. framework.jar and all other logical partitions remain unchanged. Offline evidence cannot prove live word extraction/definition UI or final visual acceptance; those remain post-unlock interaction gates."
    ;;
  v0.sidebar-top-music.3)
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.3.sparse.img"
    image_hash="710136c17a172dec70fb6cc5b1cc71612955e6907d05cf01752d7443997f60d9"
    verifier="${ROOT_DIR}/tools/r2-verify-sidebar-top-music-3.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.sidebar-top-music.3"
    report_pattern="verify-v0.sidebar-top-music.3-flash-ready-*.txt"
    report_required_regex='result=PASS_OFFLINE_FLASH_READY_SIDEBAR_TOP_MUSIC_3'
    report_required_regex_extra='system_b_avb_fec_ext4=ok'
    report_required_regex_extra2='frozen_retained_partitions=ok'
    report_required_regex_extra3='candidate_top_music_3_sidebar_signature_boundary=expected_invalid_carried_oem_block'
    report_required_regex_extra4='apk_changed_members=classes2.dex'
    report_required_regex_extra5='kotlin_callable_reference_abi=ok'
    report_required_regex_extra6='partition_system_b=8306688:6479480 sha256=07901354c5704adc1b8f3009cca8bce1a8f0315c25285d8529048763b7425d07'
    report_required_regex_extra7='raw_image_count=0'
    live_verify="tools/r2-verify-sidebar-top-music-3-device.sh --read-only"
    gate_note="Lyrics-first visual update on the physical .2 baseline. Sidebar changes only classes2.dex, retains the .2 FooDisplay services.jar bridge, grows system_b by 64 MiB with AVB/FEC, and keeps all eight non-system_b logical partitions frozen. Offline evidence cannot prove final pixels, touch scrubbing, MediaSession transport, or One Step tools; those remain post-unlock interaction gates."
    ;;
  v0.sidebar-top-music.3.1)
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.3.1.sparse.img"
    image_hash="1677e1a3c80b8d3d70cd11277653cc064b9ced5ea6148abf5e821826b9e066c4"
    verifier="${ROOT_DIR}/tools/r2-verify-sidebar-top-music-3-1.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.sidebar-top-music.3.1"
    report_pattern="verify-v0.sidebar-top-music.3.1-flash-ready-*.txt"
    report_required_regex='result=PASS_OFFLINE_FLASH_READY_SIDEBAR_TOP_MUSIC_3_1'
    report_required_regex_extra='system_b_avb_fec_ext4=ok'
    report_required_regex_extra2='frozen_retained_partitions=ok'
    report_required_regex_extra3='candidate_top_music_3_1_sidebar_signature_boundary=expected_invalid_carried_oem_block'
    report_required_regex_extra4='apk_changed_members=classes2.dex'
    report_required_regex_extra5='kotlin_callable_reference_count=0'
    report_required_regex_extra6='kotlin_enum_entries_count=0'
    report_required_regex_extra7='partition_system_b=8306688:6479480 sha256=f74f225a301b2ae01d4361bc55a7d381c71c62919fa404139eff5735ff382bc6'
    live_verify="tools/r2-verify-sidebar-top-music-3-1-device.sh --read-only"
    gate_note="Minimal enum-free OEM Kotlin compatibility repair for the rejected physical .3 line. The candidate changes only Sidebar classes2.dex relative to .3, retains byte-identical visual layouts and the .2 FooDisplay services.jar bridge, and final-DEX verification rejects callable-reference plus EnumEntries runtime dependencies. Offline evidence cannot prove post-boot process stability, final pixels, touch scrubbing, MediaSession transport, or One Step tools; those remain separate live/manual gates."
    ;;
  v0.sidebar-top-music.3.2)
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.3.2.sparse.img"
    image_hash="4a17544c2857531a982a20458cc87925975c775e075bddc3a6e866aa366baa5a"
    verifier="${ROOT_DIR}/tools/r2-verify-sidebar-top-music-3-2.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.sidebar-top-music.3.2"
    report_pattern="verify-v0.sidebar-top-music.3.2-flash-ready-*.txt"
    report_required_regex='result=PASS_OFFLINE_FLASH_READY_SIDEBAR_TOP_MUSIC_3_2'
    report_required_regex_extra='system_b_avb_fec_ext4=ok'
    report_required_regex_extra2='frozen_retained_partitions=ok'
    report_required_regex_extra3='candidate_top_music_3_2_sidebar_signature_boundary=expected_invalid_carried_oem_block'
    report_required_regex_extra4='apk_changed_members=classes2.dex'
    report_required_regex_extra5='kotlin_callable_reference_count=0'
    report_required_regex_extra6='kotlin_enum_entries_count=0'
    report_required_regex_extra7='partition_system_b=8306688:6479480 sha256=b1209d42ee63a1b9bcfed296621543f1b90a7a04e2e333f992c6dbf12c09b3ae'
    report_required_regex_extra8='raw_image_count=0'
    report_required_regex_extra9='retired_dot2_sparse=absent'
    live_verify="tools/r2-verify-sidebar-top-music-3-2-device.sh --read-only"
    gate_note="Real-device bridge repair on the live-proven .3.1 line. The candidate changes only Sidebar classes2.dex relative to .3.1, retains byte-identical visual layouts and the existing FooDisplay services.jar bridge, adds bounded embedded-FLAC/adjacent-LRC resolution, same-track session merge, and Smartisan Binder seek routing, and introduces no new Kotlin runtime symbol. Offline evidence cannot prove post-boot stability, real lyric scrolling, touch scrubbing, MediaSession transport, or One Step tools; those remain separate live/manual gates."
    ;;
  v0.sidebar-top-music.3.3)
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.3.3.sparse.img"
    image_hash="a2b61d651ea6ddc10ae406f2c158f870b8f5973fe3c136c7dee30e0900ab7a7f"
    verifier="${ROOT_DIR}/tools/r2-verify-sidebar-top-music-3-3.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.sidebar-top-music.3.3"
    report_pattern="verify-v0.sidebar-top-music.3.3-flash-ready-*.txt"
    report_required_regex='result=PASS_OFFLINE_FLASH_READY_SIDEBAR_TOP_MUSIC_3_3'
    report_required_regex_extra='system_b_avb_fec_ext4=ok'
    report_required_regex_extra2='frozen_retained_partitions=ok'
    report_required_regex_extra3='candidate_top_music_3_3_sidebar_signature_boundary=expected_invalid_carried_oem_block'
    report_required_regex_extra4='apk_changed_members=classes2.dex'
    report_required_regex_extra5='kotlin_callable_reference_count=0'
    report_required_regex_extra6='kotlin_enum_entries_count=0'
    report_required_regex_extra7='partition_system_b=8306688:6479480 sha256=476e6bf5bb36c0962a1cbdf972e4938c59ea156c5ae0cd0611af5767a51975ce'
    report_required_regex_extra8='raw_image_count=0'
    report_required_regex_extra9='retired_dot31_sparse=absent'
    live_verify="tools/r2-verify-sidebar-top-music-3-3-device.sh --read-only"
    gate_note="Per-frame lyric-motion repair on the physical .3.2 line. The candidate changes only Sidebar classes2.dex relative to .3.2, retains byte-identical visual layouts and existing real-lyrics/Binder-seek/FooDisplay bridges, and adds frame-aligned 520 ms smoothstep translation, scaling, and crossfade without new Kotlin runtime symbols. Offline evidence cannot prove post-boot stability, repaired motion quality/frame timing, touch scrubbing, MediaSession transport, or One Step tools; those remain separate live/manual gates."
    ;;
  v0.sidebar-top-music.3.4)
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.sidebar-top-music.3.4.sparse.img"
    image_hash="8ebde0783efe531a859fca8c7a5c12ae7aa720fb2492b1b7f66e7869e3cfde15"
    verifier="${ROOT_DIR}/tools/r2-verify-sidebar-top-music-3-4.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.sidebar-top-music.3.4"
    report_pattern="verify-v0.sidebar-top-music.3.4-flash-ready-*.txt"
    report_required_regex='result=PASS_OFFLINE_FLASH_READY_SIDEBAR_TOP_MUSIC_3_4'
    report_required_regex_extra='system_b_avb_fec_ext4=ok'
    report_required_regex_extra2='frozen_retained_partitions=ok'
    report_required_regex_extra3='candidate_top_music_3_4_sidebar_signature_boundary=expected_invalid_carried_oem_block'
    report_required_regex_extra4='apk_changed_members=classes2.dex'
    report_required_regex_extra5='kotlin_callable_reference_count=0'
    report_required_regex_extra6='kotlin_enum_entries_count=0'
    report_required_regex_extra7='partition_system_b=8306688:6479480 sha256=79a4c2ed60596bd89d6fee1b0e59222aa30c27d0e691d81ae431eca720e4ce87'
    report_required_regex_extra8='raw_image_count=0'
    report_required_regex_extra9='retired_dot32_sparse=absent'
    live_verify="tools/r2-verify-sidebar-top-music-3-4-device.sh --read-only"
    gate_note="Progress-visual repair on the physical .3.3 line. The candidate changes only Sidebar classes2.dex relative to .3.3, retains byte-identical carrier/layout and existing real-lyrics/Binder-seek/lyric-motion/FooDisplay bridges, removes only the visible progress thumb, and installs the thicker backdrop-adaptive rail while retaining the 48dp touch target. Offline evidence cannot prove post-boot stability, physical touch scrubbing, transport, or One Step tools; those remain separate live/manual gates."
    ;;
  v0.musicplayer-darkmode.0)
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.musicplayer-darkmode.0.sparse.img"
    image_hash="7683ff3acbf612623306bd5fe491864445db84d49374954395e0c2e613b79e25"
    verifier="${ROOT_DIR}/tools/r2-verify-musicplayer-darkmode-0.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.musicplayer-darkmode.0"
    report_pattern="verify-v0.musicplayer-darkmode.0-flash-ready-*.txt"
    report_required_regex='result=PASS_OFFLINE_FLASH_READY_MUSICPLAYER_DARKMODE_0'
    report_required_regex_extra='system_b_avb_fec_ext4=ok'
    report_required_regex_extra2='frozen_retained_partitions=ok'
    report_required_regex_extra3='source_oem_carrier_signature_boundary=valid'
    report_required_regex_extra4='candidate_musicplayer_darkmode_0_signature_boundary=expected_invalid_carried_oem_block'
    report_required_regex_extra5='apk_changed_members=resources.arsc'
    report_required_regex_extra6='apk_added_night_members=94'
    report_required_regex_extra7='partition_system_b=8306688:6479480 sha256=fd83dca31244c21d5dc657a596c71008ca06afeb4fe168889c77a227a4bf1936'
    report_required_regex_extra8='raw_image_count=0'
    report_required_regex_extra9='retired_dot33_sparse=absent'
    live_verify="tools/r2-verify-musicplayer-darkmode-0-device.sh --read-only"
    gate_note="MusicPlayer 8.1.0 night-resource promotion on the current physical .3.4 line. Only system_b changes; AndroidManifest.xml and all dex are byte-identical, resources.arsc plus 94 night-qualified members are the APK payload delta, and the stock inode is retained at a hidden non-.apk held path. Offline evidence cannot prove PackageManager acceptance, boot stability, or real dark rendering across library/playback/queue/search/settings/dialog/status-bar/icon/Keyguard surfaces; those remain separate live/manual gates."
    ;;
  v0.musicplayer-darkmode.1)
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.musicplayer-darkmode.1.sparse.img"
    image_hash="c20a92f93713f404aab72556f1db239c2b9c7cdc8493f15e0a6a2e39c8944679"
    verifier="${ROOT_DIR}/tools/r2-verify-musicplayer-darkmode-1.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.musicplayer-darkmode.1"
    report_pattern="verify-v0.musicplayer-darkmode.1-flash-ready-*.txt"
    report_required_regex='result=PASS_OFFLINE_FLASH_READY_MUSICPLAYER_DARKMODE_1'
    report_required_regex_extra='system_b_avb_fec_ext4=ok'
    report_required_regex_extra2='frozen_retained_partitions=ok'
    report_required_regex_extra3='candidate_musicplayer_darkmode_1_signature_boundary=expected_invalid_carried_oem_block'
    report_required_regex_extra4='apk_resource_tree_closure=exact'
    report_required_regex_extra5='apk_promoted_rebuilt_resource_members=1645'
    report_required_regex_extra6='apk_manifest_and_dex=byte_identical'
    report_required_regex_extra7='partition_system_b=8306688:6479480 sha256=3c4d07f4e6161c0425306c61b9080ed5c9cdb99ebf3b0816a03dbea316a440ca'
    report_required_regex_extra8='raw_image_count=0'
    report_required_regex_extra9='local_sparse_count=3'
    live_verify="tools/r2-verify-musicplayer-darkmode-1-device.sh --read-only"
    gate_note="MusicPlayer .0 crash repair built from live-proven .3.4. It keeps Manifest, all dex, package identity, and the OEM signing carrier while promoting resources.arsc together with the exact complete 1645-member rebuilt res tree. The known-bad .0 hybrid is rejected by the 931-missing/931-extra closure regression. Offline evidence still cannot prove PackageManager acceptance, launch stability, or visual dark-mode behavior; those require a separately confirmed flash and manual launch/rendering gate."
    ;;
  v0.musicplayer-darkmode.2)
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.musicplayer-darkmode.2.sparse.img"
    image_hash="1eadf884cd52a0773df9eabafd3f118ddb2c975d899a0731211ec31f13d5f1ea"
    verifier="${ROOT_DIR}/tools/r2-verify-musicplayer-darkmode-2.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.musicplayer-darkmode.2"
    report_pattern="verify-v0.musicplayer-darkmode.2-flash-ready-*.txt"
    report_required_regex='result=PASS_OFFLINE_FLASH_READY_MUSICPLAYER_DARKMODE_2'
    report_required_regex_extra='system_b_avb_fec_ext4=ok'
    report_required_regex_extra2='frozen_retained_partitions=ok'
    report_required_regex_extra3='candidate_musicplayer_darkmode_2_signature_boundary=expected_invalid_carried_oem_block'
    report_required_regex_extra4='apk_resource_tree_closure=exact'
    report_required_regex_extra5='apk_promoted_rebuilt_resource_members=1656'
    report_required_regex_extra6='apk_manifest_and_dex=byte_identical'
    report_required_regex_extra7='partition_system_b=8306688:6479480 sha256=95278d2a128b1bb8fe7db4a2058666ac84875e47b31ab608a7e6c5757ec6168d'
    report_required_regex_extra8='raw_image_count=0'
    report_required_regex_extra9='retired_oldest_dot34=absent'
    live_verify="tools/r2-verify-musicplayer-darkmode-2-device.sh --read-only"
    gate_note="MusicPlayer targeted night polish built from current physical .1. It preserves Manifest, all dex, package identity, the OEM signing carrier, and exact rebuilt-resource closure while changing 102 resource members for queue, album/artist headers, playback text/TitleBar, and repeat/shuffle/overflow contrast. Offline evidence cannot prove PackageManager acceptance, launch stability, or visual correctness; those require a separately confirmed flash and manual rendering gate."
    ;;
  v0.musicplayer-darkmode.3)
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.musicplayer-darkmode.3.sparse.img"
    image_hash="f14972aca860d82333d24dce170fd3344365c2323df5741a3452eb5018e4424d"
    verifier="${ROOT_DIR}/tools/r2-verify-musicplayer-darkmode-3.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.musicplayer-darkmode.3"
    report_pattern="verify-v0.musicplayer-darkmode.3-flash-ready-*.txt"
    report_required_regex='result=PASS_OFFLINE_FLASH_READY_MUSICPLAYER_DARKMODE_3'
    report_required_regex_extra='system_b_avb_fec_ext4=ok'
    report_required_regex_extra2='frozen_retained_partitions=ok'
    report_required_regex_extra3='candidate_musicplayer_darkmode_3_signature_boundary=expected_invalid_carried_oem_block'
    report_required_regex_extra4='apk_resource_tree_closure=exact'
    report_required_regex_extra5='apk_promoted_rebuilt_resource_members=1662'
    report_required_regex_extra6='apk_manifest_and_primary_dex=byte_identical'
    report_required_regex_extra7='musicplayer_runtime_namespace_and_classes=ok'
    report_required_regex_extra8='partition_system_b=8306688:6479480 sha256=9271322a4405847933303e0ec4bbfdc7cc1ff9a3b00bd65af4df6a76d8fb24f7'
    report_required_regex_extra9='retired_oldest_dot0=absent'
    live_verify="tools/r2-verify-musicplayer-darkmode-3-device.sh --read-only"
    gate_note="MusicPlayer .3 is built from current physical .2. It fixes the queue shared-color path and adds one isolated Java classes2.dex for night-only Smartisan TitleBar/List/Switch/Tips runtime adaptation while keeping Manifest and primary dex byte-identical, exact rebuilt-resource closure, and the carried OEM signing block. Offline evidence cannot prove PackageManager acceptance, launch stability, or visual correctness; those require the separately confirmed flash and manual rendering gate."
    ;;
  v0.media1|v0.media1-qcom-extractor-fallback)
    variant="v0.media1-qcom-extractor-fallback"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.media1-qcom-extractor-fallback.sparse.img"
    image_hash="ba8e92b30ed2176bc397edab9a43ce02c8a64863d66ecf9bc8c9a1288b8e2906"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.media1-qcom-extractor-fallback.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.media1-qcom-extractor-fallback"
    report_pattern="verify-v0.media1-qcom-extractor-fallback-offline-image-*.txt"
    report_required_regex='result=PASS_OFFLINE_IMAGE_V0MEDIA1_QCOM_EXTRACTOR_FALLBACK'
    report_required_regex_extra='qcom_extractors=public_so_absent held_no_inodes_hashes_unchanged'
    report_required_regex_extra2='lite_libraries=paths_inodes_hashes_unchanged'
    report_required_regex_extra3='logical_sha256=840bc1180f1b877532fd47aed952639e358f5b5cb0fee47c4841641eeeab3d65'
    report_required_regex_extra4='quarantined_media_restore=not_performed'
    live_verify="tools/r2-verify-v0.media1-qcom-extractor-fallback.sh --read-only"
    gate_note="Optional media extractor fallback on the live-accepted Keyguard torch baseline. Only two same-length system_ext directory-entry bytes change: both QCOM libmmparserextractor.so names become .no while their original inodes, extents, contents, metadata, and both libmmparser_lite.so files remain unchanged. IMG_1107.MOV stays quarantined until its separate exact restore confirmation."
    ;;
  v0.36|v0.36-smartisax-shell-debloat)
    die "v0.36 is retired: it flashed and booted but Smartisax failed Android 11 target R+ resources.arsc alignment parsing. Use v0.36.1-smartisax-shell-debloat-arsc-align."
    ;;
  v0.6|v0.6-settings-noop)
    variant="v0.6-settings-noop"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.6-settings-noop-exact-current.sparse.img"
    image_hash="a06c2e81862c837bef53a4dc2f67c5dea7f0acf78dc7fbbecb6ae4ece26483db"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.6-settings-noop.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/settingssmartisan-offline"
    report_pattern="verify-settingssmartisan-offline-*.txt"
    report_required_regex='PASS'
    live_verify="tools/r2-verify-v0.6-settings-noop.sh --read-only"
    gate_note="SettingsSmartisan original-cert-preserving no-op gate before Settings behavior patches"
    ;;
  v0.25|v0.25-settings-noop|v0.25-settings-noop-on-v0.24)
    variant="v0.25-settings-noop-on-v0.24"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.25-settings-noop-on-v0.24-exact-current.sparse.img"
    image_hash="09fdd9c0ffe6184623938356ce2b837751079963c2d98990434eb708ecf69d88"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.6-settings-noop.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/settingssmartisan-offline"
    report_pattern="verify-settingssmartisan-offline-*.txt"
    report_required_regex='system_b[[:space:]]+image=ae6870e3d1109673fea6c8857d1c00bbf2866926d772e9bebb6218be1d4e4bbb[[:space:]]+sparse_slice=ae6870e3d1109673fea6c8857d1c00bbf2866926d772e9bebb6218be1d4e4bbb'
    live_verify="SETTINGS_NOOP_VARIANT=v0.25-settings-noop-on-v0.24 tools/r2-verify-v0.6-settings-noop.sh --read-only"
    gate_note="current v0.24-baseline SettingsSmartisan original-cert-preserving no-op gate before Settings/dark-mode behavior patches"
    ;;
  v0.24|v0.24-cleaner|v0.24-cleaner-apk-only-locale-prune)
    variant="v0.24-cleaner-apk-only-locale-prune"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.24-cleaner-apk-only-locale-prune-exact-current.sparse.img"
    image_hash="d3adbd29931a9a64f39c4f0cf57646736305ff839ff518369b835e89d1436b4e"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.24-cleaner-apk-only-locale-prune.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.24-cleaner-apk-only-locale-prune"
    report_pattern="verify-v0.24-offline-image-*.txt"
    report_required_regex='system_b[[:space:]]+image=4152f6c00d482b4d082f457831856f437b4afffccba112510ceed72d205d82c6[[:space:]]+sparse_slice=4152f6c00d482b4d082f457831856f437b4afffccba112510ceed72d205d82c6'
    live_verify="tools/r2-verify-v0.24-cleaner-apk-only-locale-prune.sh --read-only"
    gate_note="latest combined eleven APK-only language resource-prune candidate; offline proof only until flashed and boot-verified"
    ;;
  v0.22|v0.22-all|v0.22-all-apk-only-locale-prune)
    variant="v0.22-all-apk-only-locale-prune"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-v0.22-all-apk-only-locale-prune-exact-current.sparse.img"
    image_hash="bd1670d117b124aa70220068a031b2a608b2373fab149da5020b1a71bc312e86"
    verifier="${ROOT_DIR}/tools/r2-verify-v0.22-all-apk-only-locale-prune.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/v0.22-all-apk-only-locale-prune"
    report_pattern="verify-v0.22-all-offline-image-*.txt"
    report_required_regex='system_b[[:space:]]+image=ead66283f4273d1f0513d9daf3497028aaab5767a9d24041c58c61ff8e598316[[:space:]]+sparse_slice=ead66283f4273d1f0513d9daf3497028aaab5767a9d24041c58c61ff8e598316'
    live_verify="tools/r2-language-live-state-audit.sh"
    gate_note="combined ten APK-only language resource-prune candidate; offline proof only until flashed and boot-verified"
    ;;
  systemui-v0.24|systemui-certprobe-noop-on-v0.24)
    variant="systemui-certprobe-noop-on-v0.24"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-systemui-certprobe-noop-on-v0.24-exact-current.sparse.img"
    image_hash="0749a4f19c34fa4bc89bcf1ed9a65fe027fce32479ae9b37be7a40e7a9895bfc"
    verifier="${ROOT_DIR}/tools/r2-verify-systemui-certprobe-noop.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/systemui-certprobe-noop-on-v0.24"
    report_pattern="verify-systemui-certprobe-noop-on-v0.24-offline-*.txt"
    report_required_regex='system_ext_b[[:space:]]+image=133655b1b88440d942d473b1f14971acf657b379540fa12ca8fd5efe9c3d8f32[[:space:]]+sparse_slice=133655b1b88440d942d473b1f14971acf657b379540fa12ca8fd5efe9c3d8f32'
    live_verify="SYSTEMUI_NOOP_VARIANT=systemui-certprobe-noop-on-v0.24 tools/r2-verify-systemui-certprobe-noop.sh --read-only"
    gate_note="current v0.24-baseline SmartisanSystemUI original-cert-readable no-op gate before native toggleDarkMode SystemUI patches"
    ;;
  systemui|systemui-certprobe-noop)
    variant="systemui-certprobe-noop"
    image="${ROOT_DIR}/hard-rom/build/super-otatrust-systemui-certprobe-noop-exact-current.sparse.img"
    image_hash="836e8e7d2377580dc6237b617471084710d6b90c649f764b5f09681fd459cc60"
    verifier="${ROOT_DIR}/tools/r2-verify-systemui-certprobe-noop.sh"
    report_dir="${ROOT_DIR}/hard-rom/inspect/systemui-certprobe-noop"
    report_pattern="verify-systemui-certprobe-noop-offline-*.txt"
    report_required_regex='PASS'
    live_verify="tools/r2-verify-systemui-certprobe-noop.sh --read-only"
    gate_note="SmartisanSystemUI no-op gate before native toggleDarkMode SystemUI patches"
    ;;
  *)
    usage >&2
    die "unknown variant: ${variant}"
    ;;
esac

rollback="${TOOL_ROOT}/hard-rom/build/super-otatrust-v0.musicplayer-darkmode.1.sparse.img"
rollback_hash="c20a92f93713f404aab72556f1db239c2b9c7cdc8493f15e0a6a2e39c8944679"

echo "# R2 live flash preflight"
echo "variant=${variant}"
echo "serial=${SERIAL}"
echo "gate=${gate_note}"
echo

echo "## local image gates"
check_hash "candidate sparse" "$image" "$image_hash"
check_hash "rollback sparse" "$rollback" "$rollback_hash"
need_executable "$verifier"
printf 'OK   %-22s %s\n' "verifier" "$verifier"
check_report "$variant" "$report_dir" "$report_pattern" "$report_required_regex"

print_device_state

echo
echo "## explicit-confirmation boundary"
cat <<EOF
This script did not flash, reboot, erase misc, or change /data.

If this is the exact variant you want to test, the required confirmation is:

  确认刷入 ${variant} B 槽

After a confirmed flash and boot, run:

  ${live_verify}

Rollback image ready:

  fastboot -s ${SERIAL} flash super ${rollback#${ROOT_DIR}/}
  fastboot -s ${SERIAL} erase misc
  fastboot -s ${SERIAL} reboot
EOF
