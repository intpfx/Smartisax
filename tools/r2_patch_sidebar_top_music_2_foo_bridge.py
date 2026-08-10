#!/usr/bin/env python3
"""Patch FooDisplay's broken reflected window lookup with the OEM direct path."""

from __future__ import annotations

import argparse
from pathlib import Path


CLINIT_HEADER = ".method static constructor <clinit>()V"
LOOKUP_HEADER = ".method private getFooableWinAtPointLocked(FF)Lcom/android/server/wm/WindowState;"

CLINIT_REPLACEMENT = """.method static constructor <clinit>()V
    .locals 1

    const/4 v0, 0x0

    sput-object v0, Lcom/android/server/wm/FooDisplay$FloatView;->sGetFooWin:Ljava/lang/reflect/Method;

    new-instance v0, Lcom/android/server/wm/FooDisplay$FloatView$5;

    invoke-direct {v0}, Lcom/android/server/wm/FooDisplay$FloatView$5;-><init>()V

    sput-object v0, Lcom/android/server/wm/FooDisplay$FloatView;->CUBIC_OUT:Landroid/view/animation/Interpolator;

    new-instance v0, Lcom/android/server/wm/FooDisplay$FloatView$6;

    invoke-direct {v0}, Lcom/android/server/wm/FooDisplay$FloatView$6;-><init>()V

    sput-object v0, Lcom/android/server/wm/FooDisplay$FloatView;->BACK_OUT:Landroid/view/animation/Interpolator;

    return-void
.end method"""

LOOKUP_REPLACEMENT = """.method private getFooableWinAtPointLocked(FF)Lcom/android/server/wm/WindowState;
    .locals 2
    .param p1, "x"    # F
    .param p2, "y"    # F

    iget-object v0, p0, Lcom/android/server/wm/FooDisplay$FloatView;->mWms:Lcom/android/server/wm/WindowManagerService;

    iget-object v0, v0, Lcom/android/server/wm/WindowManagerService;->mRoot:Lcom/android/server/wm/RootWindowContainer;

    iget v1, p0, Lcom/android/server/wm/FooDisplay$FloatView;->mDisplayId:I

    invoke-virtual {v0, v1}, Lcom/android/server/wm/RootWindowContainer;->getDisplayContent(I)Lcom/android/server/wm/DisplayContent;

    move-result-object v0

    if-eqz v0, :no_display

    invoke-virtual {v0}, Lcom/android/server/wm/DisplayContent;->getSmtEx()Lcom/android/server/wm/DisplayContentSmtEx;

    move-result-object v0

    invoke-virtual {v0, p1, p2}, Lcom/android/server/wm/DisplayContentSmtEx;->getFooableWinAtPointLocked(FF)Lcom/android/server/wm/WindowState;

    move-result-object v0

    return-object v0

    :no_display
    const/4 v0, 0x0

    return-object v0
.end method"""


def extract_method(source: str, header: str) -> str:
    occurrences = source.count(header)
    if occurrences != 1:
        raise ValueError(f"expected exactly one {header!r}, found {occurrences}")
    start = source.index(header)
    end_marker = ".end method"
    end = source.find(end_marker, start)
    if end < 0:
        raise ValueError(f"missing {end_marker!r} after {header!r}")
    return source[start : end + len(end_marker)]


def replace_method(source: str, header: str, replacement: str) -> str:
    original = extract_method(source, header)
    return source.replace(original, replacement, 1)


def patch_foo_display_smali(source: str) -> str:
    patched = replace_method(source, CLINIT_HEADER, CLINIT_REPLACEMENT)
    patched = replace_method(patched, LOOKUP_HEADER, LOOKUP_REPLACEMENT)
    if "getDeclaredMethod" in extract_method(patched, CLINIT_HEADER):
        raise ValueError("broken reflected FooDisplay lookup remains in static constructor")
    if "Ljava/lang/reflect/Method;->invoke" in extract_method(patched, LOOKUP_HEADER):
        raise ValueError("reflected FooDisplay lookup remains in window lookup method")
    return patched


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("input", type=Path, help="decoded FooDisplay$FloatView.smali")
    parser.add_argument("--output", type=Path, help="output path; defaults to replacing input")
    args = parser.parse_args()

    output = args.output or args.input
    source = args.input.read_text(encoding="utf-8")
    patched = patch_foo_display_smali(source)
    output.write_text(patched, encoding="utf-8")
    print(f"patched FooDisplay direct lookup: {output}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
