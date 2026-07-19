#!/usr/bin/env python3
"""Atomically rename fixed-length ext4 directory entries in known blocks."""

from __future__ import annotations

import argparse
import struct
import sys
from dataclasses import dataclass
from pathlib import Path


EXT4_SUPER_OFFSET = 1024
EXT4_MAGIC_OFFSET = EXT4_SUPER_OFFSET + 56
EXT4_LOG_BLOCK_SIZE_OFFSET = EXT4_SUPER_OFFSET + 24
EXT4_MAGIC = 0xEF53


@dataclass(frozen=True)
class Rename:
    block: int
    inode: int
    old_name: bytes
    new_name: bytes


@dataclass(frozen=True)
class Patch:
    rename: Rename
    name_offset: int
    changed_offsets: tuple[int, ...]


def parse_rename(value: str) -> Rename:
    parts = value.split(":", 3)
    if len(parts) != 4:
        raise argparse.ArgumentTypeError("expected BLOCK:INODE:OLD_NAME:NEW_NAME")
    block_raw, inode_raw, old_raw, new_raw = parts
    try:
        block = int(block_raw, 0)
        inode = int(inode_raw, 0)
    except ValueError as exc:
        raise argparse.ArgumentTypeError("block and inode must be integers") from exc
    if block < 0 or inode <= 0:
        raise argparse.ArgumentTypeError("block must be non-negative and inode must be positive")
    try:
        old_name = old_raw.encode("ascii")
        new_name = new_raw.encode("ascii")
    except UnicodeEncodeError as exc:
        raise argparse.ArgumentTypeError("directory names must be ASCII") from exc
    if not old_name or b"/" in old_name or b"\x00" in old_name:
        raise argparse.ArgumentTypeError("old directory name is invalid")
    if not new_name or b"/" in new_name or b"\x00" in new_name:
        raise argparse.ArgumentTypeError("new directory name is invalid")
    if len(old_name) != len(new_name):
        raise argparse.ArgumentTypeError("old and new names must have the same byte length")
    if old_name == new_name:
        raise argparse.ArgumentTypeError("old and new names must differ")
    if len(old_name) > 255:
        raise argparse.ArgumentTypeError("directory names must be at most 255 bytes")
    return Rename(block=block, inode=inode, old_name=old_name, new_name=new_name)


def read_exact(fh, offset: int, size: int, what: str) -> bytes:
    fh.seek(offset)
    data = fh.read(size)
    if len(data) != size:
        raise SystemExit(f"truncated image while reading {what}")
    return data


def ext4_block_size(fh) -> int:
    magic = struct.unpack("<H", read_exact(fh, EXT4_MAGIC_OFFSET, 2, "ext4 magic"))[0]
    if magic != EXT4_MAGIC:
        raise SystemExit(f"not an ext4 image: magic=0x{magic:04x}")
    log_size = struct.unpack(
        "<I", read_exact(fh, EXT4_LOG_BLOCK_SIZE_OFFSET, 4, "ext4 block-size exponent")
    )[0]
    if log_size > 6:
        raise SystemExit(f"unsupported ext4 block-size exponent: {log_size}")
    return 1024 << log_size


def parse_dir_block(block_data: bytes, block: int) -> list[tuple[int, int, bytes]]:
    entries: list[tuple[int, int, bytes]] = []
    offset = 0
    while offset < len(block_data):
        if len(block_data) - offset < 8:
            raise SystemExit(f"directory block {block} has a truncated header at offset {offset}")
        inode, rec_len, name_len, _file_type = struct.unpack_from("<IHBB", block_data, offset)
        if rec_len < 8 or rec_len % 4 or offset + rec_len > len(block_data):
            raise SystemExit(
                f"directory block {block} has invalid rec_len={rec_len} at offset {offset}"
            )
        if name_len > rec_len - 8:
            raise SystemExit(
                f"directory block {block} has invalid name_len={name_len} at offset {offset}"
            )
        if inode:
            entries.append((inode, offset + 8, block_data[offset + 8 : offset + 8 + name_len]))
        offset += rec_len
    if offset != len(block_data):
        raise SystemExit(f"directory block {block} does not end on its block boundary")
    return entries


def validate_renames(fh, block_size: int, renames: list[Rename]) -> tuple[list[Patch], dict[int, bytearray]]:
    block_buffers: dict[int, bytearray] = {}
    block_entries: dict[int, list[tuple[int, int, bytes]]] = {}
    patches: list[Patch] = []

    for rename in renames:
        if rename.block not in block_buffers:
            image_offset = rename.block * block_size
            block_data = read_exact(fh, image_offset, block_size, f"directory block {rename.block}")
            block_buffers[rename.block] = bytearray(block_data)
            block_entries[rename.block] = parse_dir_block(block_data, rename.block)

        entries = block_entries[rename.block]
        old_matches = [entry for entry in entries if entry[2] == rename.old_name]
        new_matches = [entry for entry in entries if entry[2] == rename.new_name]
        if new_matches:
            raise SystemExit(
                f"directory block {rename.block} already contains target name {rename.new_name.decode()}"
            )
        if not old_matches:
            raise SystemExit(
                f"directory block {rename.block} does not contain old name {rename.old_name.decode()}"
            )
        if len(old_matches) != 1:
            raise SystemExit(
                f"directory block {rename.block} contains old name {rename.old_name.decode()} "
                f"{len(old_matches)} times"
            )
        actual_inode, name_offset, _name = old_matches[0]
        if actual_inode != rename.inode:
            raise SystemExit(
                f"directory block {rename.block} old name belongs to inode {actual_inode}; "
                f"expected inode {rename.inode}"
            )
        changed_offsets = tuple(
            rename.block * block_size + name_offset + index
            for index, (old, new) in enumerate(zip(rename.old_name, rename.new_name))
            if old != new
        )
        if not changed_offsets:
            raise SystemExit("rename would not change any bytes")
        patches.append(Patch(rename=rename, name_offset=name_offset, changed_offsets=changed_offsets))

    all_offsets = [offset for patch in patches for offset in patch.changed_offsets]
    if len(all_offsets) != len(set(all_offsets)):
        raise SystemExit("rename specifications overlap")
    return patches, block_buffers


def apply_patches(fh, block_size: int, patches: list[Patch], block_buffers: dict[int, bytearray]) -> None:
    for patch in patches:
        buffer = block_buffers[patch.rename.block]
        start = patch.name_offset
        end = start + len(patch.rename.new_name)
        buffer[start:end] = patch.rename.new_name
    for block in sorted(block_buffers):
        fh.seek(block * block_size)
        fh.write(block_buffers[block])
    fh.flush()


def render_report(image: Path, block_size: int, patches: list[Patch]) -> str:
    lines = [
        f"image={image}",
        f"ext4_block_size={block_size}",
        f"rename_count={len(patches)}",
        f"changed_byte_count={sum(len(patch.changed_offsets) for patch in patches)}",
    ]
    for patch in patches:
        rename = patch.rename
        offsets = ",".join(str(offset) for offset in patch.changed_offsets)
        lines.append(
            f"block={rename.block} inode={rename.inode} "
            f"old={rename.old_name.decode()} new={rename.new_name.decode()} "
            f"changed_offsets={offsets}"
        )
    return "\n".join(lines) + "\n"


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--image", type=Path, required=True)
    parser.add_argument("--rename", action="append", type=parse_rename, required=True)
    parser.add_argument("--report", type=Path)
    args = parser.parse_args()

    if not args.image.is_file():
        raise SystemExit(f"missing image: {args.image}")
    if len(args.rename) != len(set(args.rename)):
        raise SystemExit("duplicate rename specification")

    with args.image.open("r+b") as fh:
        block_size = ext4_block_size(fh)
        patches, block_buffers = validate_renames(fh, block_size, args.rename)
        apply_patches(fh, block_size, patches, block_buffers)

    report = render_report(args.image, block_size, patches)
    if args.report:
        args.report.parent.mkdir(parents=True, exist_ok=True)
        args.report.write_text(report, encoding="utf-8")
    sys.stdout.write(report)


if __name__ == "__main__":
    main()
