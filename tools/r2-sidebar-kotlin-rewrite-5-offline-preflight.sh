#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.sidebar-kotlin-rewrite.5"
export RESULT_TAG="SIDEBAR_KOTLIN_REWRITE_5"
export APK_ARTIFACT_TAG="sidebar-kotlin-rewrite.5"
export CANDIDATE_SHA256="ddd55d57bc91c656d4ca0ca46560aab30181e588cf2d485273e96e276731c129"
export SYSTEM_B_SHA256="e1cc0458ef7bc7be65bdd21d95d258d88f090f985615646fffb58062e9b1e21d"
export APK_SHA256="54399ae9e132f16a1e3b380be78009d9e4d924073eab4d53429f3a0b30d69657"
export OFFLINE_VERIFIER="${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-5.sh"
export DEVICE_VERIFIER="${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite-5-device.sh"
export POST_BOOT_VERIFY_COMMAND="tools/r2-verify-sidebar-kotlin-rewrite-5-device.sh --read-only"

exec "${ROOT_DIR}/tools/r2-sidebar-kotlin-rewrite-offline-preflight.sh" "$@"
