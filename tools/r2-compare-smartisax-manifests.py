#!/usr/bin/env python3
"""Compare normalized compiled AndroidManifest semantics with pinned AAPT2."""

import argparse
import difflib
import hashlib
import json
import pathlib
import re
import subprocess
import zipfile
from typing import Any, Optional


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
RESOURCE_REFERENCE_RE = re.compile(
    r"@(?:(?P<id>0x[0-9a-fA-F]+)|"
    r"(?P<symbol>(?:[A-Za-z0-9_.-]+:)?[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+))"
)
BARE_RESOURCE_ID_RE = re.compile(
    r"(?<![@0-9A-Fa-f])(?P<id>0x[0-9A-Fa-f]{8})(?![0-9A-Fa-f])"
)
NAMESPACE_RE = re.compile(
    r"^\s*N:\s+(?P<prefix>\S+)=(?P<uri>\S+)(?:\s+\(line=\d+\))?$"
)
FILE_VALUE_RE = re.compile(
    r"^(?P<config>\([^)]*\))\s+\(file\)\s+(?P<path>\S+)\s+type=(?P<type>\S+)$"
)


def _require_file(path: pathlib.Path, label: str, *, executable: bool = False) -> None:
    if not path.is_file():
        raise ValueError(f"missing {label}: {path}")
    if executable and not path.stat().st_mode & 0o111:
        raise ValueError(f"{label} is not executable: {path}")


class ResourceResolver:
    """Resolve referenced resources to their complete packaged semantics."""

    def __init__(self, resources: str) -> None:
        self.symbols: dict[str, str] = {}
        self.ids_by_symbol: dict[str, str] = {}
        self.records: dict[str, list[str]] = {}
        self.file_identity = None
        self._cache: dict[str, dict[str, Any]] = {}
        self._parse(resources)

    def _parse(self, resources: str) -> None:
        current_id: Optional[str] = None
        current_indent = -1
        for line in resources.splitlines():
            match = RESOURCE_RE.match(line)
            if match:
                current_id = match.group("id").lower()
                name = match.group("name")
                if current_id in self.symbols or name in self.ids_by_symbol:
                    raise ValueError(f"duplicate AAPT2 resource record: {line.strip()}")
                self.symbols[current_id] = name
                self.ids_by_symbol[name] = current_id
                self.records[current_id] = []
                current_indent = len(line) - len(line.lstrip())
                continue
            if current_id is None or not line.strip():
                continue
            indent = len(line) - len(line.lstrip())
            if indent <= current_indent:
                current_id = None
                current_indent = -1
                continue
            self.records[current_id].append(line[current_indent + 1 :])

    def reference(self, resource_id: str) -> dict[str, Any]:
        resource_id = resource_id.lower()
        if resource_id not in self.symbols:
            raise ValueError(f"compiled XML references unknown resource {resource_id}")
        return self._canonical_resource(resource_id, set())

    def symbolic_reference(
        self, symbol: str, active: Optional[set[str]] = None
    ) -> Any:
        resource_id = self.ids_by_symbol.get(symbol)
        if resource_id is not None:
            return self._canonical_resource(resource_id, active or set())
        if ":" in symbol:
            return {"framework-resource": symbol}
        raise ValueError(f"compiled XML references unknown symbolic resource {symbol}")

    def _canonical_resource(
        self, resource_id: str, active: set[str]
    ) -> dict[str, Any]:
        cached = self._cache.get(resource_id)
        if cached is not None:
            return cached
        name = self.symbols[resource_id]
        if resource_id in active:
            return {"resource": name, "cycle": True}
        records = self.records.get(resource_id, [])
        if not records:
            raise ValueError(f"referenced resource {name} has no value/configuration records")
        active = set(active)
        active.add(resource_id)
        canonical = {
            "resource": name,
            "records": [self._canonical_record(line, active) for line in records],
        }
        self._cache[resource_id] = canonical
        return canonical

    def _canonical_record(self, line: str, active: set[str]) -> Any:
        stripped = line.strip()
        file_match = FILE_VALUE_RE.match(stripped)
        if file_match:
            if self.file_identity is None:
                return {
                    "configuration": file_match.group("config"),
                    "file-type": file_match.group("type"),
                    "packaged-file": file_match.group("path"),
                }
            return {
                "configuration": file_match.group("config"),
                "file-type": file_match.group("type"),
                "packaged-identity": self.file_identity(
                    file_match.group("path"), file_match.group("type")
                ),
            }

        def replace_reference(match: re.Match[str]) -> str:
            resource_id = match.group("id")
            if resource_id is not None:
                referenced_id = resource_id.lower()
                if referenced_id not in self.symbols:
                    raise ValueError(
                        f"resource table references unknown resource {referenced_id}"
                    )
                nested = self._canonical_resource(referenced_id, active)
            else:
                nested = self.symbolic_reference(match.group("symbol"), active)
            return "@" + json.dumps(nested, sort_keys=True, separators=(",", ":"))

        def replace_bare_reference(match: re.Match[str]) -> str:
            resource_id = match.group("id").lower()
            if resource_id not in self.symbols:
                return match.group(0)
            nested = self._canonical_resource(resource_id, active)
            return "@" + json.dumps(nested, sort_keys=True, separators=(",", ":"))

        normalized = BARE_RESOURCE_ID_RE.sub(replace_bare_reference, stripped)
        normalized = RESOURCE_REFERENCE_RE.sub(replace_reference, normalized)
        return {
            "indent": len(line) - len(line.lstrip()),
            "value": normalized,
        }


def _attribute_name(raw: str) -> str:
    name = ATTRIBUTE_ID_RE.sub("", raw)
    if name.startswith(ANDROID_URI):
        return "android:" + name[len(ANDROID_URI):]
    return name


def _attribute_value(raw: str, resolver: ResourceResolver) -> Any:
    raw_match = RAW_VALUE_RE.match(raw)
    value = raw_match.group("raw") if raw_match else raw
    if len(value) >= 2 and value[0] == value[-1] == '"':
        try:
            value = json.loads(value)
        except json.JSONDecodeError:
            value = value[1:-1]

    entire_reference = RESOURCE_REFERENCE_RE.fullmatch(value)
    if entire_reference:
        resource_id = entire_reference.group("id")
        if resource_id is not None:
            return resolver.reference(resource_id)
        return resolver.symbolic_reference(entire_reference.group("symbol"))

    def replace_reference(match: re.Match[str]) -> str:
        resource_id = match.group("id")
        if resource_id is not None:
            canonical = resolver.reference(resource_id)
        else:
            canonical = resolver.symbolic_reference(match.group("symbol"))
        return "@" + json.dumps(canonical, sort_keys=True, separators=(",", ":"))

    return RESOURCE_REFERENCE_RE.sub(replace_reference, value)


def _qualified_class_name(value: str, package_name: str) -> str:
    if value.startswith("."):
        return package_name + value
    if "." not in value:
        return package_name + "." + value
    return value


def _canonicalize(
    node: dict[str, Any], package_name: Optional[str], *, sort_children: bool
) -> dict[str, Any]:
    attributes = dict(node["attributes"])
    if node["tag"] == "manifest":
        for allowed in ALLOWED_MANIFEST_ATTRIBUTES:
            attributes.pop(allowed, None)
    if (
        package_name is not None
        and node["tag"] in CLASS_NAME_ELEMENTS
        and isinstance(attributes.get("android:name"), str)
    ):
        attributes["android:name"] = _qualified_class_name(
            attributes["android:name"], package_name
        )
    children = [
        _canonicalize(child, package_name, sort_children=sort_children)
        for child in node["children"]
    ]
    if sort_children:
        children.sort(
            key=lambda child: json.dumps(child, sort_keys=True, separators=(",", ":"))
        )
    return {
        "tag": node["tag"],
        "attributes": dict(sorted(attributes.items())),
        "children": children,
    }


def _normalize_xmltree(
    xmltree: str,
    resolver: ResourceResolver,
    *,
    require_manifest: bool,
) -> dict[str, Any]:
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
            value = _attribute_value(attribute_match.group("value"), resolver)
            attributes = stack[-1][1]["attributes"]
            if name in attributes:
                raise ValueError(f"duplicate manifest attribute {name}")
            attributes[name] = value
            continue

        if not line.strip() or NAMESPACE_RE.match(line):
            continue
        record = line.strip()
        if record.startswith(("A:", "E:")):
            raise ValueError(f"unrecognized malformed AAPT2 xmltree record: {record}")
        raise ValueError(f"unrecognized AAPT2 xmltree record: {record}")

    if not require_manifest:
        if len(roots) != 1:
            raise ValueError(f"expected one compiled XML root, found {len(roots)}")
        return _canonicalize(roots[0], None, sort_children=False)
    manifests = [root for root in roots if root["tag"] == "manifest"]
    if len(manifests) != 1:
        raise ValueError(f"expected one compiled manifest root, found {len(manifests)}")
    package_name = manifests[0]["attributes"].get("package")
    if not package_name:
        raise ValueError("compiled manifest is missing package")
    return _canonicalize(manifests[0], package_name, sort_children=True)


def normalize_manifest_xmltree(xmltree: str, resources: str) -> dict[str, Any]:
    """Normalize AAPT2 xmltree output into strict compiled semantics."""
    return _normalize_xmltree(
        xmltree, ResourceResolver(resources), require_manifest=True
    )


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


def _aapt2_xmltree_file(
    aapt2: pathlib.Path, apk: pathlib.Path, packaged_path: str
) -> str:
    _require_file(aapt2, "AAPT2", executable=True)
    _require_file(apk, "APK")
    try:
        return subprocess.check_output(
            [
                str(aapt2),
                "dump",
                "xmltree",
                "--file",
                packaged_path,
                str(apk),
            ],
            text=True,
            stderr=subprocess.STDOUT,
        )
    except subprocess.CalledProcessError as error:
        raise ValueError(
            f"AAPT2 xmltree failed for {apk}!{packaged_path}: {error.output.strip()}"
        ) from error


def compiled_manifest_semantics(
    apk: pathlib.Path, aapt2: pathlib.Path
) -> dict[str, Any]:
    resources = _aapt2_output(aapt2, apk, "resources")
    resolver = ResourceResolver(resources)

    def packaged_file_identity(path: str, resource_type: str) -> dict[str, Any]:
        with zipfile.ZipFile(apk) as archive:
            if archive.namelist().count(path) != 1:
                raise ValueError(
                    f"expected exactly one packaged resource entry {path} in {apk}"
                )
            data = archive.read(path)
        if resource_type == "XML":
            xmltree = _aapt2_xmltree_file(aapt2, apk, path)
            return {
                "kind": "compiled-xml",
                "semantics": _normalize_xmltree(
                    xmltree, resolver, require_manifest=False
                ),
            }
        return {"kind": "bytes", "sha256": hashlib.sha256(data).hexdigest()}

    resolver.file_identity = packaged_file_identity
    return _normalize_xmltree(
        _aapt2_output(aapt2, apk, "xmltree"),
        resolver,
        require_manifest=True,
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
