#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

export VARIANT="v0.sidebar-kotlin-rewrite.5"
export RESULT_TAG="SIDEBAR_KOTLIN_REWRITE_5"
export APK_ARTIFACT_TAG="sidebar-kotlin-rewrite.5"
export SYSTEM_B_SHA256="e1cc0458ef7bc7be65bdd21d95d258d88f090f985615646fffb58062e9b1e21d"
export SUPER_SPARSE_SHA256="ddd55d57bc91c656d4ca0ca46560aab30181e588cf2d485273e96e276731c129"
export LOCAL_APK_SHA256="54399ae9e132f16a1e3b380be78009d9e4d924073eab4d53429f3a0b30d69657"
export CLASSES_DEX_SHA256="f486f6996c23e9f52214a0871e4630f30c2eae1c265db45d13e008b126ece7e0"
export SYSTEM_B_FREE_BLOCKS="14987"

exec "${ROOT_DIR}/tools/r2-verify-sidebar-kotlin-rewrite.sh" "$@"
