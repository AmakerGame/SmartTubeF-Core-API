#!/usr/bin/env python3
"""Dump the string table of every classes*.dex file in a folder.

No external libraries: the dex format is read directly.
The output is one UTF-8 text file with one string per line, so the result can
be searched with ripgrep or with code_search.

Usage:
    python tools/dump_dex_strings.py <folder with classes*.dex> <out.txt>
"""

import glob
import os
import sys


def uleb128(data, pos):
    """Read an unsigned LEB128 number. Return (value, new position)."""
    result = 0
    shift = 0
    while True:
        byte = data[pos]
        pos += 1
        result |= (byte & 0x7F) << shift
        if byte < 0x80:
            return result, pos
        shift += 7


def scan_dex(path, out):
    with open(path, "rb") as handle:
        data = handle.read()

    if data[:4] != b"dex\n":
        raise ValueError("not a dex file: " + path)

    string_ids_size = int.from_bytes(data[0x38:0x3C], "little")
    string_ids_off = int.from_bytes(data[0x3C:0x40], "little")

    for index in range(string_ids_size):
        offset = int.from_bytes(
            data[string_ids_off + index * 4: string_ids_off + index * 4 + 4], "little"
        )
        pos = offset
        _size, pos = uleb128(data, pos)
        end = data.find(b"\x00", pos)
        if end < 0:
            continue
        try:
            text = data[pos:end].decode("utf-8", "replace")
        except Exception:
            continue
        out.write(text)
        out.write("\n")


def main():
    if len(sys.argv) != 3:
        print(__doc__)
        return 1

    folder, output = sys.argv[1], sys.argv[2]
    files = sorted(glob.glob(os.path.join(folder, "classes*.dex")))
    if not files:
        print("no classes*.dex in " + folder)
        return 1

    with open(output, "w", encoding="utf-8", errors="replace") as out:
        for path in files:
            print("reading " + path)
            scan_dex(path, out)

    print("done: " + output)
    return 0


if __name__ == "__main__":
    sys.exit(main())
