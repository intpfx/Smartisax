#!/usr/bin/env python3
"""Compare normalized compiled AndroidManifest semantics with pinned AAPT2."""

import argparse
import difflib
import hashlib
import json
import pathlib
import re
import subprocess
from typing import Any


ANDROID_URI = "http://schemas.android.com/apk/res/android:"
ALLOWED_MANIFEST_ATTRIBUTES = {
    "android:compileSdkVersion",
    "android:compileSdkVersionCodename",
    "platformBuildVersionCode",
    "platformBuildVersionName",
}
CLASS_NAME_ELEMENTS = {
    "activity",
    "activity-alias",
    "application",
    "instrumentation",
    "provider",
    "receiver",
    "service",
}
ELEMENT_RE = re.compile(r"^(?P<indent>\s*)E:\s+(?P<tag>\S+)(?:\s+\(line=\d+\))?$")
ATTRIBUTE_RE = re.compile(r"^(?P<indent>\s*)A:\s+(?P<left>.+?)=(?P<value>.*)$")
ATTRIBUTE_ID_RE = re.compile(r"\(0x[0-9a-fA-F]+\)$")
RAW_VALUE_RE = re.compile(r"^(?P<compiled>.*)\s+\(Raw:\s+(?P<raw>.*)\)$")
RESOURCE_RE = re.compile(r"^\s*resource\s+(?P<id>0x[0-9a-fA-F]+)\s+(?P<name>\S+)")
RESOURCE_REFERENCE_RE = re.compile(r"@(?P<id>0x[0-9a-fA-F]+)")


def _require_file(path: pathlib.Path, label: str, *, executable: bool = False) -> None:
    if not path.is_file():
        raise ValueError(f"missing {label}: {path}")
    if executable and not path.stat().st_mode & 0o111:
        raise ValueError(f"{label} is not executable: {path}")


def _resource_symbols(resources: str) -> dict[str, str]:
    symbols: dict[str, str] = {}
    for line in resources.splitlines():
        match = RESOURCE_RE.match(line)
        if match:
            symbols[match.group("id").lower()] = match.group("name")
    return symbols


def _attribute_name(raw: str) -> str:
    name = ATTRIBUTE_ID_RE.sub("", raw)
    if name.startswith(ANDROID_URI):
        return "android:" + name[len(ANDROID_URI):]
    return name


def _attribute_value(raw: str, symbols: dict[str, str]) -> str:
    raw_match = RAW_VALUE_RE.match(raw)
    value = raw_match.group("raw") if raw_match else raw
    if len(value) >= 2 and value[0] == value[-1] == '"':
        try:
            value = json.loads(value)
        except json.JSONDecodeError:
            value = value[1:-1]

    def replace_reference(match: re.Match[str]) -> str:
        resource_id = match.group("id").lower()
        symbol = symbols.get(resource_id)
        if symbol is None:
            raise ValueError(f"compiled manifest references unknown resource {resource_id}")
        return "@" + symbol

    return RESOURCE_REFERENCE_RE.sub(replace_reference, value)


def _qualified_class_name(value: str, package_name: str) -> str:
    if value.startswith("."):
        return package_name + value
    if "." not in value:
        return package_name + "." + value
    return value


def _canonicalize(node: dict[str, Any], package_name: str) -> dict[str, Any]:
    attributes = dict(node["attributes"])
    if node["tag"] == "manifest":
        for allowed in ALLOWED_MANIFEST_ATTRIBUTES:
            attributes.pop(allowed, None)
    if node["tag"] in CLASS_NAME_ELEMENTS and "android:name" in attributes:
        attributes["android:name"] = _qualified_class_name(
            attributes["android:name"], package_name
        )
    children = [_canonicalize(child, package_name) for child in node["children"]]
    children.sort(key=lambda child: json.dumps(child, sort_keys=True, separators=(",", ":")))
    return {
        "tag": node["tag"],
        "attributes": dict(sorted(attributes.items())),
        "children": children,
    }


def normalize_manifest_xmltree(xmltree: str, resources: str) -> dict[str, Any]:
    """Normalize AAPT2 xmltree output into order- and line-number-free semantics."""
    symbols = _resource_symbols(resources)
    roots: list[dict[str, Any]] = []
    stack: list[tuple[int, dict[str, Any]]] = []
    for line in xmltree.splitlines():
        element_match = ELEMENT_RE.match(line)
        if element_match:
            indent = len(element_match.group("indent"))
            node: dict[str, Any] = {
                "tag": element_match.group("tag"),
                "attributes": {},
                "children": [],
            }
            while stack and stack[-1][0] >= indent:
                stack.pop()
            if stack:
                stack[-1][1]["children"].append(node)
            else:
                roots.append(node)
            stack.append((indent, node))
            continue

        attribute_match = ATTRIBUTE_RE.match(line)
        if attribute_match:
            indent = len(attribute_match.group("indent"))
            while stack and stack[-1][0] >= indent:
                stack.pop()
            if not stack:
                raise ValueError(f"attribute has no parent element: {line}")
            name = _attribute_name(attribute_match.group("left"))
            value = _attribute_value(attribute_match.group("value"), symbols)
            attributes = stack[-1][1]["attributes"]
            if name in attributes:
                raise ValueError(f"duplicate manifest attribute {name}")
            attributes[name] = value

    manifests = [root for root in roots if root["tag"] == "manifest"]
    if len(manifests) != 1:
        raise ValueError(f"expected one compiled manifest root, found {len(manifests)}")
    package_name = manifests[0]["attributes"].get("package")
    if not package_name:
        raise ValueError("compiled manifest is missing package")
    return _canonicalize(manifests[0], package_name)


def _aapt2_output(aapt2: pathlib.Path, apk: pathlib.Path, command: str) -> str:
    _require_file(aapt2, "AAPT2", executable=True)
    _require_file(apk, "APK")
    args = [str(aapt2), "dump", command]
    if command == "xmltree":
        args.extend(["--file", "AndroidManifest.xml"])
    args.append(str(apk))
    try:
        return subprocess.check_output(args, text=True, stderr=subprocess.STDOUT)
    except subprocess.CalledProcessError as error:
        raise ValueError(
            f"AAPT2 {command} failed for {apk}: {error.output.strip()}"
        ) from error


def compiled_manifest_semantics(
    apk: pathlib.Path, aapt2: pathlib.Path
) -> dict[str, Any]:
    return normalize_manifest_xmltree(
        _aapt2_output(aapt2, apk, "xmltree"),
        _aapt2_output(aapt2, apk, "resources"),
    )


def compare_apks(
    reference_apk: pathlib.Path, candidate_apk: pathlib.Path, aapt2: pathlib.Path
) -> dict[str, str]:
    reference = compiled_manifest_semantics(reference_apk, aapt2)
    candidate = compiled_manifest_semantics(candidate_apk, aapt2)
    reference_json = json.dumps(reference, indent=2, sort_keys=True) + "\n"
    candidate_json = json.dumps(candidate, indent=2, sort_keys=True) + "\n"
    if reference != candidate:
        difference = "".join(
            difflib.unified_diff(
                reference_json.splitlines(keepends=True),
                candidate_json.splitlines(keepends=True),
                fromfile=str(reference_apk),
                tofile=str(candidate_apk),
            )
        )
        raise ValueError("compiled manifest semantics differ:\n" + difference)
    return {
        "status": "equal",
        "reference": str(reference_apk),
        "candidate": str(candidate_apk),
        "semantic_sha256": hashlib.sha256(reference_json.encode("utf-8")).hexdigest(),
    }


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("reference_apk", type=pathlib.Path)
    parser.add_argument("candidate_apk", type=pathlib.Path)
    parser.add_argument("--aapt2", type=pathlib.Path, required=True)
    args = parser.parse_args()
    print(
        json.dumps(
            compare_apks(args.reference_apk, args.candidate_apk, args.aapt2),
            indent=2,
            sort_keys=True,
        )
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
