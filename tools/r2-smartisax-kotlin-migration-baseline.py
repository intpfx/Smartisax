#!/usr/bin/env python3
import argparse
import hashlib
import json
import pathlib
import re
import xml.etree.ElementTree as ET


ANDROID = "{http://schemas.android.com/apk/res/android}"
JAVA_INTERFACE = re.compile(
    r"@JavascriptInterface\s+public\s+(?:String|void)\s+(\w+)\s*\("
)
KOTLIN_INTERFACE = re.compile(
    r"@JavascriptInterface\s+(?:public\s+)?fun\s+(\w+)\s*\("
)


def javascript_interfaces(source: str) -> list[str]:
    return sorted(JAVA_INTERFACE.findall(source) + KOTLIN_INTERFACE.findall(source))


def exactly_one_source(directory: pathlib.Path, stem: str) -> pathlib.Path:
    candidates = [directory / f"{stem}.java", directory / f"{stem}.kt"]
    existing = [path for path in candidates if path.is_file()]
    if len(existing) != 1:
        raise ValueError(f"expected exactly one source for {stem}, found {existing}")
    return existing[0]


def sha256(path: pathlib.Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def collect_baseline(repo: pathlib.Path) -> dict[str, object]:
    app = repo / "apps/SmartisaxShell"
    source = app / "src"
    manifest_path = app / "AndroidManifest.xml"
    manifest = ET.parse(manifest_path).getroot()
    sdk = manifest.find("uses-sdk")
    if sdk is None:
        raise ValueError("manifest missing uses-sdk")
    java = sorted(source.rglob("*.java"))
    kotlin = sorted(source.rglob("*.kt"))
    bridge_path = exactly_one_source(source / "com/smartisax/browser", "ShellBridge")
    bridge = bridge_path.read_text("utf-8")
    inputs = [
        manifest_path,
        app / "assets-src/shell.ts",
        app / "assets/shell/index.html",
        app / "assets/shell/shell.css",
        *java,
        *kotlin,
    ]
    return {
        "manifest": {
            "package": manifest.attrib["package"],
            "version_name": manifest.attrib[ANDROID + "versionName"],
            "version_code": int(manifest.attrib[ANDROID + "versionCode"]),
            "min_sdk": int(sdk.attrib[ANDROID + "minSdkVersion"]),
            "target_sdk": int(sdk.attrib[ANDROID + "targetSdkVersion"]),
        },
        "java": {
            "file_count": len(java),
            "line_count": sum(len(path.read_text("utf-8").splitlines()) for path in java),
        },
        "kotlin": {
            "file_count": len(kotlin),
            "line_count": sum(len(path.read_text("utf-8").splitlines()) for path in kotlin),
        },
        "javascript_interfaces": javascript_interfaces(bridge),
        "sha256": {str(path.relative_to(repo)): sha256(path) for path in inputs},
    }


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", type=pathlib.Path, default=pathlib.Path(__file__).parents[1])
    parser.add_argument("--output", type=pathlib.Path)
    args = parser.parse_args()
    text = json.dumps(collect_baseline(args.repo.resolve()), indent=2, sort_keys=True) + "\n"
    if args.output:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(text, "utf-8")
    else:
        print(text, end="")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
