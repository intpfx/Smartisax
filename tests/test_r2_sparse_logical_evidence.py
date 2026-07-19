#!/usr/bin/env python3

import hashlib
import struct
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
TOOL = ROOT / "tools" / "r2-sparse-logical-evidence.py"
BLOCK_SIZE = 4096


def write_sparse(path: Path) -> bytes:
    raw_block = b"A" * BLOCK_SIZE
    fill = b"\x12\x34\x56\x78"
    header = struct.pack("<IHHHHIIII", 0xED26FF3A, 1, 0, 28, 12, BLOCK_SIZE, 4, 3, 0)
    raw_chunk = struct.pack("<HHII", 0xCAC1, 0, 1, 12 + BLOCK_SIZE) + raw_block
    fill_chunk = struct.pack("<HHII", 0xCAC2, 0, 1, 16) + fill
    skip_chunk = struct.pack("<HHII", 0xCAC3, 0, 2, 12)
    path.write_bytes(header + raw_chunk + fill_chunk + skip_chunk)
    return raw_block + fill * (BLOCK_SIZE // 4) + bytes(BLOCK_SIZE * 2)


class SparseLogicalEvidenceTests(unittest.TestCase):
    def test_hashes_full_logical_image_and_writes_prefix_skeleton(self) -> None:
        with tempfile.TemporaryDirectory() as temp_dir:
            sparse = Path(temp_dir) / "super.sparse.img"
            skeleton = Path(temp_dir) / "super.raw.skeleton.img"
            logical = write_sparse(sparse)

            result = subprocess.run(
                [
                    sys.executable,
                    str(TOOL),
                    "--source-sparse",
                    str(sparse),
                    "--logical-sha256",
                    "--metadata-skeleton",
                    str(skeleton),
                    "--prefix-bytes",
                    str(BLOCK_SIZE * 2),
                ],
                text=True,
                capture_output=True,
            )

            self.assertEqual(result.returncode, 0, result.stderr)
            self.assertIn(f"logical_sha256={hashlib.sha256(logical).hexdigest()}", result.stdout)
            self.assertEqual(skeleton.stat().st_size, len(logical))
            self.assertEqual(skeleton.read_bytes(), logical)

    def test_refuses_existing_skeleton(self) -> None:
        with tempfile.TemporaryDirectory() as temp_dir:
            sparse = Path(temp_dir) / "super.sparse.img"
            skeleton = Path(temp_dir) / "super.raw.skeleton.img"
            write_sparse(sparse)
            skeleton.write_bytes(b"held")

            result = subprocess.run(
                [
                    sys.executable,
                    str(TOOL),
                    "--source-sparse",
                    str(sparse),
                    "--metadata-skeleton",
                    str(skeleton),
                ],
                text=True,
                capture_output=True,
            )

            self.assertNotEqual(result.returncode, 0)
            self.assertIn("output already exists", result.stderr)
            self.assertEqual(skeleton.read_bytes(), b"held")


if __name__ == "__main__":
    unittest.main()
