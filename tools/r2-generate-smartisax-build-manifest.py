#!/usr/bin/env python3
"""Generate the canonical SmartisaxShell build-input hash manifest."""

import argparse
import hashlib
import os
import pathlib
import re
import subprocess
import tempfile
import zipfile
from typing import Optional


SHA256_RE = re.compile(r"\A[0-9a-f]{64}\Z")
DEX_RE = re.compile(r"classes(?:\d+)?\.dex\Z")
SIGNER_RE = re.compile(
    r"^Signer #\d+ certificate SHA-256 digest:\s*([0-9a-fA-F]{64})\s*$",
    re.MULTILINE,
)
SIGNING_SCHEME_RE = re.compile(
    r"^Verified using (?P<scheme>v1|v2|v3|v3\.1|v4) scheme "
    r"\([^)]+\): (?P<verified>true|false)$",
    re.MULTILINE,
)
SIGNER_COUNT_RE = re.compile(r"^Number of signers:\s*(\d+)\s*$", re.MULTILINE)
GRADLE_RE = re.compile(r"gradle-([0-9]+(?:\.[0-9]+)+)-bin\.zip")
JDK_RE = re.compile(r'version\s+"([^"]+)"')
CATALOG_VERSION_RE = re.compile(r'^\s*([A-Za-z0-9_-]+)\s*=\s*"([^"]+)"\s*$', re.MULTILINE)

REQUIRED_REPO_INPUTS = (
    "apps/SmartisaxShell/AndroidManifest.xml",
    "apps/SmartisaxShell/privapp-permissions-com.smartisax.browser.xml",
    "apps/SmartisaxShell/assets-src/shell.ts",
    "apps/SmartisaxShell/build.gradle.kts",
    "apps/SmartisaxShell/gradle.lockfile",
    "apps/SmartisaxShell/lint-baseline.xml",
    "apps/SmartisaxShell/proguard-rules.pro",
    "apps/SmartisaxShell/src/gradle/AndroidManifest.xml",
    "build.gradle.kts",
    "gradle.properties",
    "gradle/libs.versions.toml",
    "gradle/verification-metadata.xml",
    "gradle/wrapper/gradle-wrapper.jar",
    "gradle/wrapper/gradle-wrapper.properties",
    "gradlew",
    "gradlew.bat",
    "settings.gradle.kts",
    "third_party/webrtc-sdk/android/125.6422.07/webrtc-sdk-android-125.6422.07.aar",
    "tools/r2-build-smartisax-shell-gradle.sh",
    "tools/r2-compare-smartisax-manifests.py",
    "tools/r2-generate-smartisax-build-manifest.py",
    "tools/r2-verify-smartisax-apk.py",
)
REQUIRED_TOOLS = ("aapt2", "apksigner", "bun", "jdk-java", "zipalign")
SIGNING_GATES = (
    (23, "v1"),
    (24, "v2"),
    (27, "v2"),
    (28, "v3"),
    (30, "v3"),
    (35, "v3"),
)
SIGNING_SCHEMES = ("v1", "v2", "v3", "v3.1", "v4")


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def sha256_file(path: pathlib.Path, label: str) -> str:
    if not path.is_file():
        raise ValueError(f"missing {label}: {path}")
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def hash_repo_inputs(
    repo: pathlib.Path, paths: tuple[str, ...] = REQUIRED_REPO_INPUTS
) -> dict[str, str]:
    result = {}
    for relative in paths:
        if pathlib.PurePosixPath(relative).is_absolute() or ".." in pathlib.PurePosixPath(relative).parts:
            raise ValueError(f"required repo input must be a stable relative path: {relative}")
        path = repo / pathlib.PurePosixPath(relative)
        if not path.is_file():
            raise ValueError(f"missing required repo input: {relative}")
        result["sha256.repo/" + relative] = sha256_file(path, "required repo input")
    if len(result) != len(paths):
        raise ValueError("duplicate required repo input")
    return result


def hash_apk_entries(apk: pathlib.Path) -> dict[str, str]:
    sha256_file(apk, "APK")
    with zipfile.ZipFile(apk) as archive:
        names = archive.namelist()
        if len(names) != len(set(names)):
            raise ValueError("APK contains duplicate ZIP entries")
        dex_entries = sorted(name for name in names if DEX_RE.fullmatch(name))
        shell_entries = sorted(
            name for name in names if name.startswith("assets/shell/") and not name.endswith("/")
        )
        if not dex_entries:
            raise ValueError("APK is missing packaged classes*.dex")
        if not shell_entries:
            raise ValueError("APK is missing packaged assets/shell/**")
        return {
            "sha256.zip/" + name: sha256_bytes(archive.read(name))
            for name in dex_entries + shell_entries
        }


def parse_signer_certificate_sha256(output: str) -> str:
    digests = SIGNER_RE.findall(output)
    if len(digests) != 1:
        raise ValueError("expected exactly one signer certificate SHA-256 digest")
    digest = digests[0].lower()
    if not SHA256_RE.fullmatch(digest):
        raise ValueError("invalid signer certificate SHA-256 digest")
    return digest


def parse_apksigner_verification(
    output: str, sdk: int, required_scheme: str
) -> str:
    if output.splitlines().count("Verifies") != 1:
        raise ValueError(f"invalid SDK {sdk} signing evidence: missing Verifies marker")
    relevant_lines = [
        line for line in output.splitlines() if line.startswith("Verified using ")
    ]
    parsed = list(SIGNING_SCHEME_RE.finditer(output))
    if len(parsed) != len(relevant_lines):
        raise ValueError(f"invalid SDK {sdk} signing evidence: malformed scheme record")
    states: dict[str, bool] = {}
    for match in parsed:
        scheme = match.group("scheme")
        if scheme in states:
            raise ValueError(
                f"invalid SDK {sdk} signing evidence: duplicate {scheme} record"
            )
        states[scheme] = match.group("verified") == "true"
    if set(states) != set(SIGNING_SCHEMES):
        missing = sorted(set(SIGNING_SCHEMES) - set(states))
        extra = sorted(set(states) - set(SIGNING_SCHEMES))
        raise ValueError(
            f"invalid SDK {sdk} signing evidence: scheme set missing={missing} extra={extra}"
        )
    if required_scheme not in {"v1", "v2", "v3"}:
        raise ValueError(f"invalid SDK {sdk} signing evidence: unsupported required scheme")
    expected = {scheme: scheme == required_scheme for scheme in SIGNING_SCHEMES}
    if states != expected:
        raise ValueError(
            f"invalid SDK {sdk} signing evidence: expected only {required_scheme}=true, "
            f"got {states}"
        )
    signer_counts = SIGNER_COUNT_RE.findall(output)
    if signer_counts != ["1"]:
        raise ValueError(
            f"invalid SDK {sdk} signing evidence: expected exactly one signer"
        )
    try:
        return parse_signer_certificate_sha256(output)
    except ValueError as error:
        raise ValueError(f"invalid SDK {sdk} signing evidence: {error}") from error


def _command_output(
    args: list[str], label: str, *, environment: Optional[dict[str, str]] = None
) -> str:
    try:
        return subprocess.check_output(
            args, text=True, stderr=subprocess.STDOUT, env=environment
        )
    except (OSError, subprocess.CalledProcessError) as error:
        output = getattr(error, "output", "")
        raise ValueError(f"{label} failed: {str(output).strip()}") from error


def verify_apk_signing_contract(
    apk: pathlib.Path, apksigner: pathlib.Path, java: pathlib.Path
) -> tuple[tuple[str, ...], str]:
    sha256_file(apk, "APK")
    if not apksigner.is_file() or not os.access(apksigner, os.X_OK):
        raise ValueError(f"missing executable apksigner: {apksigner}")
    if not java.is_file() or not os.access(java, os.X_OK):
        raise ValueError(f"missing executable JDK Java: {java}")
    environment = dict(os.environ)
    environment["JAVA_HOME"] = str(java.resolve().parent.parent)
    certificate_digest = None
    verified_schemes = set()
    for sdk, required_scheme in SIGNING_GATES:
        output = _command_output(
            [
                str(apksigner),
                "verify",
                "--verbose",
                "--print-certs",
                "--min-sdk-version",
                str(sdk),
                "--max-sdk-version",
                str(sdk),
                str(apk),
            ],
            f"SDK {sdk} signing verification",
            environment=environment,
        )
        digest = parse_apksigner_verification(output, sdk, required_scheme)
        if certificate_digest is None:
            certificate_digest = digest
        elif digest != certificate_digest:
            raise ValueError(
                f"SDK {sdk} signing verification returned a different signer certificate"
            )
        verified_schemes.add(required_scheme)
    if verified_schemes != {"v1", "v2", "v3"} or certificate_digest is None:
        raise ValueError("required signing schemes were not all independently verified")
    return tuple(sorted(verified_schemes)), certificate_digest


def _toolchain_versions(repo: pathlib.Path, java: pathlib.Path) -> dict[str, str]:
    wrapper = (repo / "gradle/wrapper/gradle-wrapper.properties").read_text("utf-8")
    gradle_match = GRADLE_RE.search(wrapper)
    if gradle_match is None:
        raise ValueError("cannot determine pinned Gradle version")
    catalog = (repo / "gradle/libs.versions.toml").read_text("utf-8")
    versions = dict(CATALOG_VERSION_RE.findall(catalog.split("[libraries]", 1)[0]))
    agp = versions.get("agp")
    kotlin = versions.get("kotlin")
    if agp is None or kotlin is None:
        raise ValueError("version catalog is missing AGP or Kotlin version")
    jdk_output = _command_output([str(java), "-version"], "selected JDK version probe")
    jdk_match = JDK_RE.search(jdk_output)
    if jdk_match is None:
        raise ValueError("cannot determine selected JDK version")
    return {
        "version.gradle": gradle_match.group(1),
        "version.agp": agp,
        "version.kotlin": kotlin,
        "version.jdk": jdk_match.group(1),
    }


def generate_manifest(
    repo: pathlib.Path,
    apk: pathlib.Path,
    tools: dict[str, pathlib.Path],
) -> dict[str, str]:
    repo = repo.resolve()
    if set(tools) != set(REQUIRED_TOOLS):
        missing = sorted(set(REQUIRED_TOOLS) - set(tools))
        extra = sorted(set(tools) - set(REQUIRED_TOOLS))
        raise ValueError(f"tool categories mismatch: missing={missing}, extra={extra}")
    for name, path in tools.items():
        if not path.is_file() or not os.access(path, os.X_OK):
            raise ValueError(f"missing executable tool {name}: {path}")

    values = {
        "manifest.format": "smartisax-shell-build-v1",
        "identity.build-backend": "gradle",
        "identity.signer-alias": "smartisax-apk",
        "sha256.apk": sha256_file(apk, "APK"),
    }
    values.update(hash_apk_entries(apk))
    values.update(hash_repo_inputs(repo))
    for name in REQUIRED_TOOLS:
        values["sha256.tool/" + name] = sha256_file(tools[name].resolve(), f"tool {name}")
    signing_schemes, signer_digest = verify_apk_signing_contract(
        apk,
        tools["apksigner"],
        tools["jdk-java"],
    )
    values["identity.signing-schemes"] = ",".join(signing_schemes)
    values["sha256.signer-certificate"] = signer_digest
    values.update(_toolchain_versions(repo, tools["jdk-java"]))

    for key, value in values.items():
        if key.startswith("sha256.") and not SHA256_RE.fullmatch(value):
            raise ValueError(f"invalid SHA-256 value for {key}")
        if "\n" in key or "=" in key or "\n" in value or "\r" in value:
            raise ValueError(f"unsafe build manifest value for {key}")
        if str(repo) in value:
            raise ValueError(f"absolute repo path leaked into build manifest value {key}")
    return dict(sorted(values.items()))


def write_manifest(path: pathlib.Path, values: dict[str, str]) -> None:
    if not values:
        raise ValueError("refusing to write empty build manifest")
    path.parent.mkdir(parents=True, exist_ok=True)
    text = "".join(f"{key}={value}\n" for key, value in sorted(values.items()))
    with tempfile.NamedTemporaryFile(
        mode="w", encoding="utf-8", dir=path.parent, prefix=path.name + ".", delete=False
    ) as stream:
        temporary = pathlib.Path(stream.name)
        stream.write(text)
    os.replace(temporary, path)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", type=pathlib.Path, required=True)
    parser.add_argument("--apk", type=pathlib.Path, required=True)
    parser.add_argument("--output", type=pathlib.Path, required=True)
    parser.add_argument("--bun", type=pathlib.Path, required=True)
    parser.add_argument("--aapt2", type=pathlib.Path, required=True)
    parser.add_argument("--zipalign", type=pathlib.Path, required=True)
    parser.add_argument("--apksigner", type=pathlib.Path, required=True)
    parser.add_argument("--java", type=pathlib.Path, required=True)
    args = parser.parse_args()
    tools = {
        "bun": args.bun,
        "aapt2": args.aapt2,
        "zipalign": args.zipalign,
        "apksigner": args.apksigner,
        "jdk-java": args.java,
    }
    write_manifest(args.output, generate_manifest(args.repo, args.apk, tools))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
