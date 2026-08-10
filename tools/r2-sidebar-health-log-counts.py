#!/usr/bin/env python3
from __future__ import annotations

import re
import sys


TARGET = "com.smartisanos.sidebar"
ABI_PATTERN = re.compile(
    r"NoSuchMethodError|AbstractMethodError|UnsatisfiedLinkError|VerifyError"
)


def main() -> int:
    lines = sys.stdin.read().splitlines()
    fatal_count = 0
    abi_count = 0
    for index, line in enumerate(lines):
        context = "\n".join(lines[max(0, index - 8) : min(len(lines), index + 13)])
        if "FATAL EXCEPTION" in line and TARGET in context:
            fatal_count += 1
        if ABI_PATTERN.search(line) and TARGET in context:
            abi_count += 1
    print(f"{fatal_count} {abi_count}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
