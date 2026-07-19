#!/usr/bin/env python3
"""Hash an Android sparse image logically and write a low-space raw skeleton."""

from __future__ import annotations

import argparse
import hashlib
import struct
from dataclasses import dataclass
from pathlib import Path


SPARSE_MAGIC = 0xED26FF3A
CHUNK_RAW = 0xCAC1
CHUNK_FILL = 0xCAC2
CHUNK_DONT_CARE = 0xCAC3
CHUNK_CRC32 = 0xCAC4


@dataclass(frozen=True)
class Header:
    file_header_size: int
    chunk_header_size: int
    block_size: int
    total_blocks: int
    total_chunks: int


@dataclass(frozen=True)
class Chunk:
    chunk_type: int
    logical_start_block: int
    block_count: int
    data_offset: int
    total_size: int


def parse_sparse(path: Path) -> tuple[Header, list[Chunk]]:
    chunks: list[Chunk] = []
    with path.open("rb") as fh:
        raw_header = fh.read(28)
        if len(raw_header) != 28:
            raise SystemExit(f"truncated sparse header: {path}")
        magic, major, _minor, file_size, chunk_size, block_size, blocks, count, _checksum = struct.unpack(
            "<IHHHHIIII", raw_header
        )
        if magic != SPARSE_MAGIC:
            raise SystemExit(f"not an Android sparse image: {path}")
        if major != 1 or file_size < 28 or chunk_size < 12:
            raise SystemExit("unsupported sparse image version or header size")
        fh.seek(file_size)
        logical = 0
        for index in range(count):
            header_offset = fh.tell()
            raw_chunk = fh.read(chunk_size)
            if len(raw_chunk) != chunk_size:
                raise SystemExit(f"truncated sparse chunk header {index}")
            chunk_type, _reserved, chunk_blocks, total_size = struct.unpack("<HHII", raw_chunk[:12])
            data_size = {
                CHUNK_RAW: chunk_blocks * block_size,
                CHUNK_FILL: 4,
                CHUNK_DONT_CARE: 0,
                CHUNK_CRC32: 4,
            }.get(chunk_type)
            if data_size is None:
                raise SystemExit(f"unsupported sparse chunk type 0x{chunk_type:04x}")
            if chunk_type == CHUNK_CRC32 and chunk_blocks != 0:
                raise SystemExit(f"CRC32 chunk {index} has non-zero block count")
            if total_size != chunk_size + data_size:
                raise SystemExit(f"sparse chunk {index} size mismatch")
            chunks.append(
                Chunk(
                    chunk_type=chunk_type,
                    logical_start_block=logical,
                    block_count=chunk_blocks,
                    data_offset=header_offset + chunk_size,
                    total_size=total_size,
                )
            )
            if chunk_type != CHUNK_CRC32:
                logical += chunk_blocks
            fh.seek(header_offset + total_size)
        if logical != blocks:
            raise SystemExit(f"logical block mismatch: actual={logical} expected={blocks}")
    return Header(file_size, chunk_size, block_size, blocks, count), chunks


def update_repeated(hasher: hashlib._Hash, block: bytes, count: int) -> None:
    batch_blocks = max(1, (1024 * 1024) // len(block))
    batch = block * batch_blocks
    while count >= batch_blocks:
        hasher.update(batch)
        count -= batch_blocks
    if count:
        hasher.update(block * count)


def logical_sha256(path: Path, header: Header, chunks: list[Chunk]) -> str:
    digest = hashlib.sha256()
    zero_block = bytes(header.block_size)
    with path.open("rb") as fh:
        for chunk in chunks:
            if chunk.chunk_type == CHUNK_CRC32:
                continue
            if chunk.chunk_type == CHUNK_RAW:
                fh.seek(chunk.data_offset)
                remaining = chunk.block_count * header.block_size
                while remaining:
                    data = fh.read(min(1024 * 1024, remaining))
                    if not data:
                        raise SystemExit("truncated RAW sparse chunk")
                    digest.update(data)
                    remaining -= len(data)
            elif chunk.chunk_type == CHUNK_FILL:
                fh.seek(chunk.data_offset)
                fill = fh.read(4)
                if len(fill) != 4:
                    raise SystemExit("truncated FILL sparse chunk")
                update_repeated(digest, fill * (header.block_size // 4), chunk.block_count)
            elif chunk.chunk_type == CHUNK_DONT_CARE:
                update_repeated(digest, zero_block, chunk.block_count)
    return digest.hexdigest()


def write_repeated(fh, data: bytes, size: int) -> None:
    batch_count = max(1, (1024 * 1024) // len(data))
    batch = data * batch_count
    while size >= len(batch):
        fh.write(batch)
        size -= len(batch)
    if size:
        repeats, remainder = divmod(size, len(data))
        fh.write(data * repeats + data[:remainder])


def write_skeleton(
    source: Path,
    out: Path,
    header: Header,
    chunks: list[Chunk],
    prefix_bytes: int,
) -> None:
    if out.exists():
        raise SystemExit(f"output already exists: {out}")
    logical_size = header.total_blocks * header.block_size
    if prefix_bytes <= 0 or prefix_bytes > logical_size:
        raise SystemExit(f"prefix bytes must be between 1 and {logical_size}")
    out.parent.mkdir(parents=True, exist_ok=True)
    with source.open("rb") as src, out.open("w+b") as dst:
        dst.truncate(logical_size)
        for chunk in chunks:
            if chunk.chunk_type == CHUNK_CRC32:
                continue
            logical_offset = chunk.logical_start_block * header.block_size
            if logical_offset >= prefix_bytes:
                break
            byte_count = min(chunk.block_count * header.block_size, prefix_bytes - logical_offset)
            if chunk.chunk_type == CHUNK_DONT_CARE:
                continue
            dst.seek(logical_offset)
            if chunk.chunk_type == CHUNK_RAW:
                src.seek(chunk.data_offset)
                remaining = byte_count
                while remaining:
                    data = src.read(min(1024 * 1024, remaining))
                    if not data:
                        raise SystemExit("truncated RAW sparse chunk while writing skeleton")
                    dst.write(data)
                    remaining -= len(data)
            elif chunk.chunk_type == CHUNK_FILL:
                src.seek(chunk.data_offset)
                fill = src.read(4)
                if len(fill) != 4:
                    raise SystemExit("truncated FILL sparse chunk while writing skeleton")
                write_repeated(dst, fill, byte_count)


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--source-sparse", type=Path, required=True)
    parser.add_argument("--logical-sha256", action="store_true")
    parser.add_argument("--metadata-skeleton", type=Path)
    parser.add_argument("--prefix-bytes", type=int, default=4 * 1024 * 1024)
    args = parser.parse_args()

    if not args.source_sparse.is_file():
        raise SystemExit(f"missing sparse image: {args.source_sparse}")
    if not args.logical_sha256 and not args.metadata_skeleton:
        raise SystemExit("request --logical-sha256 and/or --metadata-skeleton")

    header, chunks = parse_sparse(args.source_sparse)
    print(f"source_sparse={args.source_sparse}")
    print(f"logical_size={header.total_blocks * header.block_size}")
    if args.logical_sha256:
        print(f"logical_sha256={logical_sha256(args.source_sparse, header, chunks)}")
    if args.metadata_skeleton:
        write_skeleton(args.source_sparse, args.metadata_skeleton, header, chunks, args.prefix_bytes)
        print(f"metadata_skeleton={args.metadata_skeleton}")
        print(f"metadata_prefix_bytes={args.prefix_bytes}")


if __name__ == "__main__":
    main()
