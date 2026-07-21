#!/usr/bin/env python3
import argparse
import hashlib
import json
import pathlib
import re
import xml.etree.ElementTree as ET


ANDROID = "{http://schemas.android.com/apk/res/android}"
INTERFACE = re.compile(r"@JavascriptInterface\s+public\s+(?:String|void)\s+(\w+)\s*\(")


def sha256(path: pathlib.Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def collect_baseline(repo: pathlib.Path) -> dict[str, object]:
    app = repo / "apps/SmartisaxShell"
    manifest_path = app / "AndroidManifest.xml"
    manifest = ET.parse(manifest_path).getroot()
    sdk = manifest.find("uses-sdk")
    if sdk is None:
        raise ValueError("manifest missing uses-sdk")
    java = sorted((app / "src").rglob("*.java"))
    bridge = (app / "src/com/smartisax/browser/ShellBridge.java").read_text("utf-8")
    inputs = [manifest_path, app / "assets-src/shell.ts", app / "assets/shell/index.html",
              app / "assets/shell/shell.css", *java]
    return {
        "manifest": {
            "package": manifest.attrib["package"],
            "version_name": manifest.attrib[ANDROID + "versionName"],
            "version_code": int(manifest.attrib[ANDROID + "versionCode"]),
            "min_sdk": int(sdk.attrib[ANDROID + "minSdkVersion"]),
            "target_sdk": int(sdk.attrib[ANDROID + "targetSdkVersion"]),
        },
        "java": {"file_count": len(java), "line_count": sum(
            len(path.read_text("utf-8").splitlines()) for path in java)},
        "javascript_interfaces": sorted(INTERFACE.findall(bridge)),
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
