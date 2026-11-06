#!/usr/bin/env python3
"""Adds iOS-only runtime support to the Android Godot pack without editing it."""

from __future__ import annotations

import argparse
import hashlib
import struct
from dataclasses import dataclass
from pathlib import Path


PCK_MAGIC = b"GDPC"
PCK_VERSION = 4
PROJECT_BINARY_PATH = "project.binary"
PROTOCOL_BYTECODE_PATH = "scripts/ios_protocol.gdc"
PROTOCOL_REMAP_PATH = "scripts/ios_protocol.gd.remap"
DISTRACTION_BYTECODE_PATH = "minigames/puntos-calma/scripts/distraction.gdc"
DISTRACTION_REMAP_PATH = "minigames/puntos-calma/scripts/distraction.gd.remap"
AUTOLOAD_SETTING = "autoload/AprendizajeVialProtocol"
AUTOLOAD_VALUE = "*res://scripts/ios_protocol.gd"


@dataclass
class PackEntry:
    path: str
    payload: bytes
    flags: int


def u32(data: bytes, offset: int) -> int:
    return struct.unpack_from("<I", data, offset)[0]


def u64(data: bytes, offset: int) -> int:
    return struct.unpack_from("<Q", data, offset)[0]


def pack_u32(value: int) -> bytes:
    return struct.pack("<I", value)


def pack_u64(value: int) -> bytes:
    return struct.pack("<Q", value)


def encode_project_string(value: str) -> bytes:
    encoded = value.encode("utf-8")
    result = pack_u32(4) + pack_u32(len(encoded)) + encoded
    return result + bytes((-len(result)) % 4)


def patch_project_binary(data: bytes) -> bytes:
    if data[:4] != b"ECFG":
        raise ValueError("Godot project.binary does not have an ECFG header")

    count = u32(data, 4)
    offset = 8
    entries: list[tuple[str, bytes]] = []
    for _ in range(count):
        key_length = u32(data, offset)
        offset += 4
        key = data[offset : offset + key_length].decode("utf-8")
        offset += key_length
        variant_length = u32(data, offset)
        offset += 4
        variant = data[offset : offset + variant_length]
        if len(variant) != variant_length:
            raise ValueError(f"Truncated Godot project setting: {key}")
        offset += variant_length
        entries.append((key, variant))

    if offset != len(data):
        raise ValueError("Unexpected trailing bytes in Godot project.binary")

    replacement = encode_project_string(AUTOLOAD_VALUE)
    replaced = False
    for index, (key, _) in enumerate(entries):
        if key == AUTOLOAD_SETTING:
            entries[index] = (key, replacement)
            replaced = True
            break
    if not replaced:
        entries.append((AUTOLOAD_SETTING, replacement))

    output = bytearray(b"ECFG" + pack_u32(len(entries)))
    for key, variant in entries:
        key_data = key.encode("utf-8")
        output.extend(pack_u32(len(key_data)))
        output.extend(key_data)
        output.extend(pack_u32(len(variant)))
        output.extend(variant)
    return bytes(output)


def read_pack(data: bytes) -> tuple[bytes, int, list[PackEntry]]:
    if data[:4] != PCK_MAGIC:
        raise ValueError("Input is not a Godot PCK")
    if u32(data, 4) != PCK_VERSION:
        raise ValueError("Expected Godot PCK format version 4")

    flags = u32(data, 20)
    file_base = u64(data, 24)
    directory_offset = u64(data, 32)
    if flags & 1:
        raise ValueError("Encrypted PCK directories are not supported")

    file_count = u32(data, directory_offset)
    cursor = directory_offset + 4
    entries: list[PackEntry] = []
    paths: set[str] = set()
    for _ in range(file_count):
        path_length = u32(data, cursor)
        cursor += 4
        # Godot aligns path byte strings to four bytes and includes the zero
        # padding in the stored length; String::utf8 stops at the first NUL.
        path = data[cursor : cursor + path_length].split(b"\0", 1)[0].decode("utf-8")
        cursor += path_length
        offset, size = struct.unpack_from("<QQ", data, cursor)
        cursor += 16
        checksum = data[cursor : cursor + 16]
        cursor += 16
        file_flags = u32(data, cursor)
        cursor += 4

        if path in paths:
            raise ValueError(f"Duplicate Godot PCK path: {path}")
        paths.add(path)
        payload_start = file_base + offset
        payload = data[payload_start : payload_start + size]
        if len(payload) != size:
            raise ValueError(f"Truncated Godot PCK payload: {path}")
        if not (file_flags & 1) and hashlib.md5(payload).digest() != checksum:
            raise ValueError(f"MD5 mismatch in source PCK: {path}")
        entries.append(PackEntry(path, payload, file_flags))

    if PROJECT_BINARY_PATH not in paths:
        raise ValueError("Godot PCK is missing res://project.binary")
    return data[:112], flags, entries


def build_pack(header: bytes, flags: int, entries: list[PackEntry]) -> bytes:
    if len(header) != 112:
        raise ValueError("Expected a 112-byte Godot PCK v4 header")

    output = bytearray(header)
    output[24:32] = pack_u64(112)
    updated_entries: list[tuple[str, int, int, bytes, int]] = []
    for entry in entries:
        while len(output) % 8:
            output.append(0)
        file_offset = len(output) - 112
        output.extend(entry.payload)
        updated_entries.append(
            (
                entry.path,
                file_offset,
                len(entry.payload),
                hashlib.md5(entry.payload).digest(),
                entry.flags,
            )
        )

    directory_offset = len(output)
    output.extend(pack_u32(len(updated_entries)))
    for path, file_offset, size, checksum, file_flags in updated_entries:
        path_data = path.encode("utf-8")
        output.extend(pack_u32(len(path_data)))
        output.extend(path_data)
        output.extend(pack_u64(file_offset))
        output.extend(pack_u64(size))
        output.extend(checksum)
        output.extend(pack_u32(file_flags))

    output[20:24] = pack_u32(flags)
    output[32:40] = pack_u64(directory_offset)
    return bytes(output)


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("source", type=Path)
    parser.add_argument("protocol_pack", type=Path)
    parser.add_argument("ios_override_pack", type=Path)
    parser.add_argument("destination", type=Path)
    args = parser.parse_args()

    header, flags, entries = read_pack(args.source.read_bytes())
    _, _, protocol_entries = read_pack(args.protocol_pack.read_bytes())
    _, _, ios_override_entries = read_pack(args.ios_override_pack.read_bytes())
    protocol_files = {
        entry.path: entry
        for entry in protocol_entries
        if entry.path in {PROTOCOL_BYTECODE_PATH, PROTOCOL_REMAP_PATH}
    }
    if set(protocol_files) != {PROTOCOL_BYTECODE_PATH, PROTOCOL_REMAP_PATH}:
        raise ValueError(
            "Compiled protocol pack must contain ios_protocol.gdc and its .gd.remap file"
        )
    ios_override_files = {
        entry.path: entry
        for entry in ios_override_entries
        if entry.path in {DISTRACTION_BYTECODE_PATH, DISTRACTION_REMAP_PATH}
    }
    if set(ios_override_files) != {DISTRACTION_BYTECODE_PATH, DISTRACTION_REMAP_PATH}:
        raise ValueError(
            "Compiled iOS override pack must contain the distraction runtime and its .gd.remap file"
        )

    source_by_path = {entry.path: entry for entry in entries}
    if DISTRACTION_BYTECODE_PATH not in source_by_path or DISTRACTION_REMAP_PATH not in source_by_path:
        raise ValueError("Source Godot pack is missing the Puntos Calma distraction runtime")
    if source_by_path[DISTRACTION_REMAP_PATH].payload != ios_override_files[DISTRACTION_REMAP_PATH].payload:
        raise ValueError("The iOS distraction override must retain the source script resource path")

    found_project = False
    existing_paths = {entry.path for entry in entries}
    for entry in entries:
        if entry.path == PROJECT_BINARY_PATH:
            entry.payload = patch_project_binary(entry.payload)
            found_project = True
    if not found_project:
        raise ValueError("Godot project.binary was not found in the pack")

    for path, protocol_entry in protocol_files.items():
        replacement = PackEntry(path, protocol_entry.payload, protocol_entry.flags)
        if path in existing_paths:
            entries = [replacement if entry.path == path else entry for entry in entries]
        else:
            entries.append(replacement)

    distraction_override = PackEntry(
        DISTRACTION_BYTECODE_PATH,
        ios_override_files[DISTRACTION_BYTECODE_PATH].payload,
        ios_override_files[DISTRACTION_BYTECODE_PATH].flags,
    )
    entries = [
        distraction_override if entry.path == DISTRACTION_BYTECODE_PATH else entry
        for entry in entries
    ]

    args.destination.parent.mkdir(parents=True, exist_ok=True)
    args.destination.write_bytes(build_pack(header, flags, entries))
    print(
        "Prepared Godot iOS PCK with protocol bridge and Puntos Calma touch fix: "
        f"{len(entries)} files, {args.destination.stat().st_size} bytes"
    )


if __name__ == "__main__":
    main()
