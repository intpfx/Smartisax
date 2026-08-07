#!/usr/bin/env python3
"""Hash or extract an arbitrary sector extent from an Android sparse image."""

from __future__ import annotations

import argparse
import hashlib
import struct
from dataclasses import dataclass
from pathlib import Path
from typing import BinaryIO, Iterator


SPARSE_MAGIC = 0xED26FF3A
CHUNK_RAW = 0xCAC1
CHUNK_FILL = 0xCAC2
CHUNK_DONT_CARE = 0xCAC3
CHUNK_CRC32 = 0xCAC4


@dataclass(frozen=True)
class SparseHeader:
    file_header_size: int
    chunk_header_size: int
    block_size: int
    total_blocks: int
    total_chunks: int


@dataclass(frozen=True)
class Chunk:
    kind: int
    start_block: int
    block_count: int
    data_offset: int

    @property
    def end_block(self) -> int:
        return self.start_block + self.block_count


def parse_extent(value: str) -> tuple[int, int]:
    try:
        start_raw, count_raw = value.split(":", 1)
        start, count = int(start_raw, 0), int(count_raw, 0)
    except (ValueError, TypeError) as error:
        raise argparse.ArgumentTypeError("extent must be START_SECTOR:SECTOR_COUNT") from error
    if start < 0 or count <= 0:
        raise argparse.ArgumentTypeError("extent values must be non-negative start and positive count")
    return start, count


def parse_sparse(path: Path) -> tuple[SparseHeader, list[Chunk]]:
    chunks: list[Chunk] = []
    with path.open("rb") as stream:
        raw_header = stream.read(28)
        if len(raw_header) != 28:
            raise SystemExit("truncated sparse header")
        magic, major, _minor, file_header_size, chunk_header_size, block_size, total_blocks, total_chunks, _checksum = struct.unpack(
            "<IHHHHIIII",
            raw_header,
        )
        if magic != SPARSE_MAGIC or major != 1:
            raise SystemExit("unsupported Android sparse image")
        stream.seek(file_header_size)
        logical_block = 0
        for index in range(total_chunks):
            raw_chunk = stream.read(chunk_header_size)
            if len(raw_chunk) != chunk_header_size:
                raise SystemExit(f"truncated sparse chunk {index}")
            kind, _reserved, block_count, total_size = struct.unpack("<HHII", raw_chunk[:12])
            data_size = total_size - chunk_header_size
            expected_size = {
                CHUNK_RAW: block_count * block_size,
                CHUNK_FILL: 4,
                CHUNK_DONT_CARE: 0,
                CHUNK_CRC32: 4,
            }.get(kind)
            if expected_size is None or data_size != expected_size:
                raise SystemExit(f"invalid sparse chunk {index}: kind={kind:#x} data={data_size}")
            chunks.append(Chunk(kind, logical_block, block_count, stream.tell()))
            stream.seek(data_size, 1)
            if kind != CHUNK_CRC32:
                logical_block += block_count
        if logical_block != total_blocks:
            raise SystemExit("sparse logical size mismatch")
    return SparseHeader(file_header_size, chunk_header_size, block_size, total_blocks, total_chunks), chunks


def overlap_chunks(
    header: SparseHeader,
    chunks: list[Chunk],
    start_sector: int,
    sector_count: int,
) -> Iterator[tuple[Chunk, int, int]]:
    byte_start = start_sector * 512
    byte_size = sector_count * 512
    if byte_start % header.block_size or byte_size % header.block_size:
        raise SystemExit("extent is not sparse-block aligned")
    start_block = byte_start // header.block_size
    end_block = start_block + byte_size // header.block_size
    cursor = start_block
    for chunk in chunks:
        if chunk.kind == CHUNK_CRC32 or chunk.end_block <= cursor:
            continue
        if chunk.start_block >= end_block:
            break
        overlap_start = max(cursor, chunk.start_block)
        overlap_end = min(end_block, chunk.end_block)
        if overlap_start != cursor or overlap_start >= overlap_end:
            raise SystemExit(f"logical gap before sparse block {overlap_start}")
        yield chunk, overlap_start, overlap_end
        cursor = overlap_end
    if cursor != end_block:
        raise SystemExit(f"extent ended early at sparse block {cursor}")


def emit_extent(
    sparse: BinaryIO,
    output: BinaryIO | None,
    hasher: "hashlib._Hash",
    header: SparseHeader,
    pieces: Iterator[tuple[Chunk, int, int]],
) -> None:
    zero_block = b"\0" * header.block_size
    for chunk, start_block, end_block in pieces:
        blocks = end_block - start_block
        if chunk.kind == CHUNK_RAW:
            sparse.seek(chunk.data_offset + (start_block - chunk.start_block) * header.block_size)
            remaining = blocks * header.block_size
            while remaining:
                data = sparse.read(min(1024 * 1024, remaining))
                if not data:
                    raise SystemExit("truncated RAW chunk")
                hasher.update(data)
                if output is not None:
                    output.write(data)
                remaining -= len(data)
        elif chunk.kind == CHUNK_FILL:
            sparse.seek(chunk.data_offset)
            fill = sparse.read(4)
            if len(fill) != 4:
                raise SystemExit("truncated FILL chunk")
            block = fill * (header.block_size // 4)
            for _ in range(blocks):
                hasher.update(block)
                if output is not None:
                    output.write(block)
        elif chunk.kind == CHUNK_DONT_CARE:
            for _ in range(blocks):
                hasher.update(zero_block)
                if output is not None:
                    output.write(zero_block)
        else:
            raise SystemExit(f"unsupported extent chunk kind: {chunk.kind:#x}")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--sparse", required=True, type=Path)
    parser.add_argument("--extent", required=True, type=parse_extent)
    parser.add_argument("--out", type=Path)
    args = parser.parse_args()
    if not args.sparse.is_file():
        raise SystemExit(f"missing sparse image: {args.sparse}")
    if args.out is not None and args.out.exists():
        raise SystemExit(f"refusing to overwrite output: {args.out}")

    header, chunks = parse_sparse(args.sparse)
    start_sector, sector_count = args.extent
    hasher = hashlib.sha256()
    if args.out is None:
        with args.sparse.open("rb") as sparse:
            emit_extent(
                sparse,
                None,
                hasher,
                header,
                overlap_chunks(header, chunks, start_sector, sector_count),
            )
    else:
        args.out.parent.mkdir(parents=True, exist_ok=True)
        with args.sparse.open("rb") as sparse, args.out.open("xb") as output:
            emit_extent(
                sparse,
                output,
                hasher,
                header,
                overlap_chunks(header, chunks, start_sector, sector_count),
            )
        expected_size = sector_count * 512
        if args.out.stat().st_size != expected_size:
            actual_size = args.out.stat().st_size
            args.out.unlink(missing_ok=True)
            raise SystemExit(f"output size mismatch: {actual_size} != {expected_size}")

    print(f"sha256={hasher.hexdigest()}")
    print(f"extent={start_sector}:{sector_count}")
    if args.out is not None:
        print(f"out={args.out}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
