#!/usr/bin/env python3

import hashlib
import struct
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
TOOL = ROOT / "tools" / "r2-ext4-rename-dirent.py"
BLOCK_SIZE = 4096


def dirent(inode: int, name: str, rec_len: int, file_type: int = 1) -> bytes:
    encoded = name.encode("ascii")
    minimum = 8 + len(encoded)
    if rec_len < minimum or rec_len % 4:
        raise ValueError("invalid record length")
    return (
        struct.pack("<IHBB", inode, rec_len, len(encoded), file_type)
        + encoded
        + bytes(rec_len - minimum)
    )


def make_image(path: Path) -> None:
    image = bytearray(BLOCK_SIZE * 4)
    struct.pack_into("<H", image, 1024 + 56, 0xEF53)
    struct.pack_into("<I", image, 1024 + 24, 2)
    image[BLOCK_SIZE : BLOCK_SIZE * 2] = (
        dirent(578, ".", 12, 2)
        + dirent(2, "..", 12, 2)
        + dirent(579, "libmmparserextractor.so", BLOCK_SIZE - 24)
    )
    image[BLOCK_SIZE * 2 : BLOCK_SIZE * 3] = (
        dirent(850, ".", 12, 2)
        + dirent(2, "..", 12, 2)
        + dirent(851, "libmmparserextractor.so", BLOCK_SIZE - 24)
    )
    path.write_bytes(image)


class Ext4RenameDirentTests(unittest.TestCase):
    def run_tool(self, image: Path, *renames: str) -> subprocess.CompletedProcess[str]:
        command = [sys.executable, str(TOOL), "--image", str(image)]
        for rename in renames:
            command.extend(["--rename", rename])
        return subprocess.run(command, text=True, capture_output=True)

    def test_renames_two_entries_and_only_two_bytes(self) -> None:
        with tempfile.TemporaryDirectory() as temp_dir:
            image = Path(temp_dir) / "system-ext.img"
            make_image(image)
            before = image.read_bytes()

            result = self.run_tool(
                image,
                "1:579:libmmparserextractor.so:libmmparserextractor.no",
                "2:851:libmmparserextractor.so:libmmparserextractor.no",
            )

            self.assertEqual(result.returncode, 0, result.stderr)
            after = image.read_bytes()
            changed = [index for index, pair in enumerate(zip(before, after)) if pair[0] != pair[1]]
            self.assertEqual(len(changed), 2)
            self.assertEqual([before[index] for index in changed], [ord("s"), ord("s")])
            self.assertEqual([after[index] for index in changed], [ord("n"), ord("n")])
            self.assertIn("changed_byte_count=2", result.stdout)
            self.assertIn("block=1 inode=579", result.stdout)
            self.assertIn("block=2 inode=851", result.stdout)

    def test_validation_failure_is_atomic(self) -> None:
        with tempfile.TemporaryDirectory() as temp_dir:
            image = Path(temp_dir) / "system-ext.img"
            make_image(image)
            before_hash = hashlib.sha256(image.read_bytes()).hexdigest()

            result = self.run_tool(
                image,
                "1:579:libmmparserextractor.so:libmmparserextractor.no",
                "2:999:libmmparserextractor.so:libmmparserextractor.no",
            )

            self.assertNotEqual(result.returncode, 0)
            self.assertIn("expected inode 999", result.stderr)
            self.assertEqual(hashlib.sha256(image.read_bytes()).hexdigest(), before_hash)

    def test_refuses_different_length_names(self) -> None:
        with tempfile.TemporaryDirectory() as temp_dir:
            image = Path(temp_dir) / "system-ext.img"
            make_image(image)

            result = self.run_tool(
                image,
                "1:579:libmmparserextractor.so:libmmparserextractor.disabled",
            )

            self.assertNotEqual(result.returncode, 0)
            self.assertIn("same byte length", result.stderr)


if __name__ == "__main__":
    unittest.main()
