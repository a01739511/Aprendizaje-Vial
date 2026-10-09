#!/usr/bin/env python3
"""Copy Android's illustrated map bundle into the iOS app with a hashed inventory."""

import argparse
import hashlib
import json
import os
import shutil
import struct
import sys
import tempfile
from pathlib import Path


ANDROID_BUNDLE_RELATIVE = Path(
    "android/app/src/main/assets/individual-map/tiles/illustrated/illustrated"
)
ANDROID_FRAME_RELATIVE = Path(
    "android/app/src/main/res/drawable-nodpi/individual_map_outer_frame.png"
)
ANDROID_POPUP_ARTWORK_DIRECTORY_RELATIVE = Path(
    "android/app/src/main/res/drawable-nodpi"
)
POPUP_ARTWORKS = (
    ("escuela_frontal.png", "place-front-artwork"),
    ("individual_place_front_pin.png", "place-front-pin"),
    ("escuela_manejo_pista.webp", "place-driving-track"),
)
OUTPUT_RELATIVE = Path(
    "ios/Aprendizaje Vial/Aprendizaje Vial/IndividualMapAssets"
)
ANDROID_MANIFEST_NAME = "illustrated-map-manifest.json"
INTEGRITY_MANIFEST_NAME = "ios-illustrated-map-integrity.json"
EXPECTED_FRAME_SHA256 = "a788357855ecb868ed9d13eb30323c4903c9dd9c13272eebb2f9a3e6904daf29"


def sha256_file(path):
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def webp_dimensions(path):
    data = path.read_bytes()
    if len(data) < 12 or data[:4] != b"RIFF" or data[8:12] != b"WEBP":
        raise ValueError("not a RIFF WebP image: {}".format(path))

    offset = 12
    while offset + 8 <= len(data):
        chunk_type = data[offset : offset + 4]
        chunk_size = struct.unpack_from("<I", data, offset + 4)[0]
        payload = data[offset + 8 : offset + 8 + chunk_size]

        if len(payload) != chunk_size:
            raise ValueError("truncated WebP chunk in {}".format(path))
        if chunk_type == b"VP8X" and chunk_size >= 10:
            width = 1 + int.from_bytes(payload[4:7], "little")
            height = 1 + int.from_bytes(payload[7:10], "little")
            return width, height
        if chunk_type == b"VP8L" and chunk_size >= 5 and payload[0] == 0x2F:
            b1, b2, b3, b4 = payload[1:5]
            width = 1 + b1 + ((b2 & 0x3F) << 8)
            height = 1 + ((b2 & 0xC0) >> 6) + (b3 << 2) + ((b4 & 0x0F) << 10)
            return width, height
        if chunk_type == b"VP8 " and chunk_size >= 10 and payload[3:6] == b"\x9d\x01\x2a":
            width = struct.unpack_from("<H", payload, 6)[0] & 0x3FFF
            height = struct.unpack_from("<H", payload, 8)[0] & 0x3FFF
            return width, height

        offset += 8 + chunk_size + (chunk_size & 1)

    raise ValueError("no supported VP8 dimension chunk in {}".format(path))


def png_dimensions(path):
    data = path.read_bytes()
    if len(data) < 24 or data[:8] != b"\x89PNG\r\n\x1a\n" or data[12:16] != b"IHDR":
        raise ValueError("not a PNG with an IHDR chunk: {}".format(path))
    return struct.unpack_from(">II", data, 16)


def artifact_record(source, destination_path, role, pixel_dimensions=None, **extra):
    record = {
        "path": destination_path.as_posix(),
        "role": role,
        "bytes": source.stat().st_size,
        "sha256": sha256_file(source),
        "pixelWidth": pixel_dimensions[0] if pixel_dimensions else None,
        "pixelHeight": pixel_dimensions[1] if pixel_dimensions else None,
    }
    record.update(extra)
    return record


def expected_illustrated_files(android_root, source_manifest):
    expected = {ANDROID_MANIFEST_NAME, source_manifest["overview"]["file"]}
    for lod in source_manifest["lods"]:
        for row in range(lod["rows"]):
            for column in range(lod["columns"]):
                expected.add(
                    "lod-{}/tile-c{:04d}-r{:04d}.webp".format(
                        lod["lod"], column, row
                    )
                )
    actual = {
        path.relative_to(android_root).as_posix()
        for path in android_root.rglob("*")
        if path.is_file()
    }
    if actual != expected:
        missing = sorted(expected - actual)
        unexpected = sorted(actual - expected)
        raise ValueError(
            "Android illustrated bundle path mismatch; missing={}, unexpected={}".format(
                missing[:5], unexpected[:5]
            )
        )
    return expected


def build_inventory(repo_root, staging_directory, android_root=None):
    android_root = android_root or repo_root
    android_bundle_root = android_root / ANDROID_BUNDLE_RELATIVE
    frame_source = android_root / ANDROID_FRAME_RELATIVE
    source_manifest_path = android_bundle_root / ANDROID_MANIFEST_NAME
    source_manifest_bytes = source_manifest_path.read_bytes()
    source_manifest = json.loads(source_manifest_bytes)

    if source_manifest.get("schemaVersion") != 1:
        raise ValueError("unsupported illustrated-map manifest schema")
    if source_manifest.get("mapVersion") != "individual-terra-illustrated-v4":
        raise ValueError("unexpected illustrated map version")
    if (source_manifest.get("worldWidth"), source_manifest.get("worldHeight")) != (19456, 12288):
        raise ValueError("unexpected illustrated world dimensions")
    if source_manifest.get("tilePixelSize") != 512 or source_manifest.get("paddingWorld") != 64:
        raise ValueError("unexpected illustrated tile geometry")
    if (source_manifest.get("minimumLod"), source_manifest.get("maximumLod")) != (-4, 0):
        raise ValueError("unexpected illustrated LOD range")

    source_paths = expected_illustrated_files(android_bundle_root, source_manifest)
    if frame_source.is_symlink() or not frame_source.is_file():
        raise ValueError("the Android outer frame must be a regular file")

    copied_artifacts = []

    def add_copy(source, relative_path, role, dimensions=None, **extra):
        destination = staging_directory / relative_path
        destination.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(source, destination)
        record = artifact_record(source, relative_path, role, dimensions, **extra)
        if destination.stat().st_size != record["bytes"] or sha256_file(destination) != record["sha256"]:
            raise ValueError("copied bytes differ from source: {}".format(relative_path))
        copied_artifacts.append(record)
        return record

    source_manifest_record = add_copy(
        source_manifest_path,
        Path(ANDROID_MANIFEST_NAME),
        "android-manifest",
    )

    overview_relative = Path(source_manifest["overview"]["file"])
    overview_source = android_bundle_root / overview_relative
    overview_dimensions = webp_dimensions(overview_source)
    if list(overview_dimensions) != source_manifest["overview"]["size"]:
        raise ValueError("overview dimensions do not match the Android manifest")
    overview_record = add_copy(
        overview_source,
        overview_relative,
        "overview",
        overview_dimensions,
    )
    if overview_record["bytes"] != source_manifest["overview"]["totalBytes"]:
        raise ValueError("overview byte count does not match the Android manifest")

    lod_records = []
    expected_tile_total = 0
    expected_tile_payload_bytes = 0
    for lod in source_manifest["lods"]:
        if lod["tileCount"] != lod["columns"] * lod["rows"]:
            raise ValueError("LOD tile count does not match rows × columns")
        if lod["tilePixelSize"] != source_manifest["tilePixelSize"]:
            raise ValueError("LOD tile size does not match the bundle")
        if lod["paddingWorld"] != source_manifest["paddingWorld"]:
            raise ValueError("LOD padding does not match the bundle")

        tile_paths = []
        lod_bytes = 0
        for row in range(lod["rows"]):
            for column in range(lod["columns"]):
                relative = Path(
                    "lod-{}/tile-c{:04d}-r{:04d}.webp".format(
                        lod["lod"], column, row
                    )
                )
                source = android_bundle_root / relative
                dimensions = webp_dimensions(source)
                expected_pixels = lod["tilePixelSize"] + 2 * lod["haloPixels"]
                if dimensions != (expected_pixels, expected_pixels):
                    raise ValueError(
                        "unexpected LOD {} tile dimensions {} for {}".format(
                            lod["lod"], dimensions, relative
                        )
                    )
                record = add_copy(
                    source,
                    relative,
                    "tile",
                    dimensions,
                    lod=lod["lod"],
                    column=column,
                    row=row,
                )
                tile_paths.append(record["path"])
                lod_bytes += record["bytes"]

        if lod_bytes != lod["totalBytes"]:
            raise ValueError("LOD {} byte count does not match the Android manifest".format(lod["lod"]))
        expected_tile_total += len(tile_paths)
        expected_tile_payload_bytes += lod_bytes
        lod_records.append(
            {
                "lod": lod["lod"],
                "columns": lod["columns"],
                "rows": lod["rows"],
                "tilePixelSize": lod["tilePixelSize"],
                "paddingWorld": lod["paddingWorld"],
                "haloPixels": lod["haloPixels"],
                "tileCount": lod["tileCount"],
                "totalBytes": lod_bytes,
                "indexSha256": lod["indexSha256"],
                "tilePaths": tile_paths,
            }
        )

    if expected_tile_total != source_manifest["tileCount"]:
        raise ValueError("tile count does not match the Android manifest")
    if expected_tile_payload_bytes != source_manifest["totalBytes"]:
        raise ValueError("tile byte count does not match the Android manifest")
    if {record["path"] for record in copied_artifacts if record["role"] in ("android-manifest", "overview", "tile")} != source_paths:
        raise ValueError("the copied illustrated bundle paths changed during inventory generation")

    frame_dimensions = png_dimensions(frame_source)
    frame_record = add_copy(
        frame_source,
        Path("individual_map_outer_frame.png"),
        "frame",
        frame_dimensions,
    )
    if frame_record["sha256"] != EXPECTED_FRAME_SHA256:
        raise ValueError("the Android outer frame SHA-256 differs from the audited source")

    for filename, role in POPUP_ARTWORKS:
        popup_artwork_source = android_root / ANDROID_POPUP_ARTWORK_DIRECTORY_RELATIVE / filename
        if popup_artwork_source.is_symlink() or not popup_artwork_source.is_file():
            raise ValueError("Android popup artwork must be a regular file: {}".format(filename))
        add_copy(
            popup_artwork_source,
            Path(filename),
            role,
            webp_dimensions(popup_artwork_source)
            if popup_artwork_source.suffix.lower() == ".webp"
            else png_dimensions(popup_artwork_source),
        )

    inventory = {
        "schemaVersion": 1,
        "generator": "ios/tools/copy_illustrated_map_assets.py",
        "source": {
            "androidBundle": ANDROID_BUNDLE_RELATIVE.as_posix(),
            "androidFrame": ANDROID_FRAME_RELATIVE.as_posix(),
        },
        "integrityManifestPath": INTEGRITY_MANIFEST_NAME,
        "mapVersion": source_manifest["mapVersion"],
        "worldWidth": source_manifest["worldWidth"],
        "worldHeight": source_manifest["worldHeight"],
        "baseTileWorldSize": source_manifest["baseTileWorldSize"],
        "tilePixelSize": source_manifest["tilePixelSize"],
        "paddingWorld": source_manifest["paddingWorld"],
        "containerPaddingWorld": 1780,
        "minimumLod": source_manifest["minimumLod"],
        "maximumLod": source_manifest["maximumLod"],
        "tileCount": expected_tile_total,
        "tilePayloadBytes": expected_tile_payload_bytes,
        "overviewBytes": overview_record["bytes"],
        "illustratedImagePayloadBytes": expected_tile_payload_bytes + overview_record["bytes"],
        "sourceManifest": source_manifest_record,
        "overview": overview_record,
        "frame": frame_record,
        "lods": lod_records,
        "artifacts": copied_artifacts,
    }
    manifest_bytes = (json.dumps(inventory, ensure_ascii=False, indent=2, sort_keys=True) + "\n").encode("utf-8")
    (staging_directory / INTEGRITY_MANIFEST_NAME).write_bytes(manifest_bytes)
    return inventory, len(manifest_bytes)


def file_map(directory):
    return {
        path.relative_to(directory).as_posix(): path.read_bytes()
        for path in directory.rglob("*")
        if path.is_file()
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--check",
        action="store_true",
        help="generate a temporary inventory and compare it byte-for-byte without changing the iOS bundle",
    )
    parser.add_argument(
        "--android-root",
        type=Path,
        help="read Android source assets from a separate checkout while writing to this iOS checkout",
    )
    args = parser.parse_args()

    repo_root = Path(__file__).resolve().parents[2]
    output_directory = repo_root / OUTPUT_RELATIVE
    output_directory.parent.mkdir(parents=True, exist_ok=True)

    with tempfile.TemporaryDirectory(prefix="av-illustrated-map-", dir=str(output_directory.parent)) as temporary:
        staging_directory = Path(temporary) / "IndividualMapAssets"
        staging_directory.mkdir()
        inventory, inventory_bytes = build_inventory(
            repo_root,
            staging_directory,
            args.android_root.expanduser().resolve() if args.android_root else None,
        )

        if args.check:
            if not output_directory.is_dir():
                raise ValueError("iOS illustrated map assets are missing; run the generator without --check")
            generated = file_map(staging_directory)
            checked_in = file_map(output_directory)
            if generated != checked_in:
                missing = sorted(set(generated) - set(checked_in))
                extra = sorted(set(checked_in) - set(generated))
                changed = sorted(
                    path for path in set(generated) & set(checked_in) if generated[path] != checked_in[path]
                )
                raise ValueError(
                    "iOS assets differ from Android source: missing={}, extra={}, changed={}".format(
                        missing[:5], extra[:5], changed[:5]
                    )
                )
        else:
            if output_directory.exists():
                shutil.rmtree(output_directory)
            os.replace(staging_directory, output_directory)

    print("mapVersion={}".format(inventory["mapVersion"]))
    print("tiles={} lodCounts={}".format(
        inventory["tileCount"],
        ",".join("{}:{}".format(lod["lod"], lod["tileCount"]) for lod in inventory["lods"]),
    ))
    print("tilePayloadBytes={} overviewBytes={} illustratedImagePayloadBytes={} copiedArtifactBytes={} integrityManifestBytes={}".format(
        inventory["tilePayloadBytes"],
        inventory["overviewBytes"],
        inventory["illustratedImagePayloadBytes"],
        sum(artifact["bytes"] for artifact in inventory["artifacts"]),
        inventory_bytes,
    ))
    print("integrityManifestSha256={}".format(
        sha256_file(output_directory / INTEGRITY_MANIFEST_NAME)
        if not args.check
        else hashlib.sha256((json.dumps(inventory, ensure_ascii=False, indent=2, sort_keys=True) + "\n").encode("utf-8")).hexdigest()
    ))
    print("frame={}x{} sha256={}".format(
        inventory["frame"]["pixelWidth"],
        inventory["frame"]["pixelHeight"],
        inventory["frame"]["sha256"],
    ))
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except (OSError, ValueError, KeyError, TypeError, json.JSONDecodeError) as error:
        print("error: {}".format(error), file=sys.stderr)
        sys.exit(1)
