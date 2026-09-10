#!/usr/bin/env python3
"""Verify that an APK's compiled resource tree matches a reference APK."""

from __future__ import annotations

import argparse
import hashlib
import zipfile
from pathlib import Path


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser()
    parser.add_argument("--reference", required=True, type=Path)
    parser.add_argument("--candidate", required=True, type=Path)
    return parser.parse_args()


def resource_members(path: Path) -> dict[str, bytes]:
    with zipfile.ZipFile(path) as archive:
        return {
            info.filename: archive.read(info.filename)
            for info in archive.infolist()
            if not info.is_dir() and info.filename.startswith("res/")
        }


def main() -> int:
    args = parse_args()
    for path in (args.reference, args.candidate):
        if not path.is_file():
            raise SystemExit(f"missing APK: {path}")

    reference = resource_members(args.reference)
    candidate = resource_members(args.candidate)
    reference_names = set(reference)
    candidate_names = set(candidate)
    missing = sorted(reference_names - candidate_names)
    extra = sorted(candidate_names - reference_names)
    common_mismatch = sorted(
        name
        for name in reference_names & candidate_names
        if hashlib.sha256(reference[name]).digest()
        != hashlib.sha256(candidate[name]).digest()
    )

    print(f"reference_resource_members={len(reference)}")
    print(f"candidate_resource_members={len(candidate)}")
    print(f"reference_paths_missing_from_candidate={len(missing)}")
    print(f"candidate_paths_absent_from_reference={len(extra)}")
    print(f"common_resource_byte_mismatch={len(common_mismatch)}")
    if missing:
        print(f"first_missing_path={missing[0]}")
    if extra:
        print(f"first_extra_path={extra[0]}")
    if common_mismatch:
        print(f"first_byte_mismatch_path={common_mismatch[0]}")

    if missing or extra or common_mismatch:
        print("resource_tree_closure=FAIL")
        return 1
    print("resource_tree_closure=PASS")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
