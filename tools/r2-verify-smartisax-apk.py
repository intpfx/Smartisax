#!/usr/bin/env python3
import argparse
import json
import pathlib
import re
import struct
import subprocess
import zipfile


REQUIRED = {
    "classes.dex",
    "resources.arsc",
    "assets/shell/index.html",
    "assets/shell/shell.js",
    "lib/arm64-v8a/libjingle_peerconnection_so.so",
    "lib/armeabi-v7a/libjingle_peerconnection_so.so",
}


def data_offset(stream, info: zipfile.ZipInfo) -> int:
    stream.seek(info.header_offset)
    header = stream.read(30)
    if len(header) != 30:
        raise ValueError(f"truncated local header: {info.filename}")
    signature, _version, _flags, method, *_unused, name_len, extra_len = struct.unpack(
        "<IHHHHHIIIHH", header
    )
    if signature != 0x04034B50:
        raise ValueError(f"bad local header: {info.filename}")
    if method != zipfile.ZIP_STORED or method != info.compress_type:
        raise ValueError(
            f"{info.filename} local header compression method must be STORED "
            "and match the central directory"
        )
    return info.header_offset + 30 + name_len + extra_len


def verify_zip_contract(apk: pathlib.Path) -> dict[str, object]:
    with apk.open("rb") as stream, zipfile.ZipFile(apk) as archive:
        names = set(archive.namelist())
        missing = sorted(REQUIRED - names)
        if missing:
            raise ValueError("missing APK entries: " + ", ".join(missing))
        arsc = archive.getinfo("resources.arsc")
        if arsc.compress_type != zipfile.ZIP_STORED:
            raise ValueError("resources.arsc must be STORED")
        offset = data_offset(stream, arsc)
        if offset % 4:
            raise ValueError(f"resources.arsc must be 4-byte aligned: {offset}")
        return {"entry_count": len(names), "resources_arsc_offset": offset}


def verify_apk(apk: pathlib.Path, aapt2: pathlib.Path) -> dict[str, object]:
    result = verify_zip_contract(apk)
    badging = subprocess.check_output(
        [str(aapt2), "dump", "badging", str(apk)], text=True
    )
    patterns = [
        r"package: name='com\.smartisax\.browser' versionCode='70' versionName='0\.7\.19'",
        r"minSdkVersion:'30'",
        r"targetSdkVersion:'30'",
        r"launchable-activity: name='com\.smartisax\.browser\.ShellActivity'",
    ]
    for pattern in patterns:
        if re.search(pattern, badging) is None:
            raise ValueError(f"APK badging contract missing: {pattern}")
    result.update(
        package="com.smartisax.browser", version_code=70, version_name="0.7.19"
    )
    return result


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("apk", type=pathlib.Path)
    parser.add_argument("--aapt2", type=pathlib.Path, required=True)
    args = parser.parse_args()
    print(json.dumps(verify_apk(args.apk, args.aapt2), indent=2, sort_keys=True))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
