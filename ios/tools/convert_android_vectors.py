#!/usr/bin/env python3
"""Convert the Android VectorDrawable resources used by the iOS target to SVG.

The source of truth remains android/app/src/main/res/drawable. SVG preserves the
original pathData, colors, alpha values, even-odd fills, and group translations
without replacing the Android artwork with SF Symbols or hand-drawn substitutes.
"""

from __future__ import annotations

import argparse
import json
import re
import xml.etree.ElementTree as ET
from pathlib import Path


ANDROID_NS = "http://schemas.android.com/apk/res/android"


def attr(element: ET.Element, name: str, default: str | None = None) -> str | None:
    return element.attrib.get(f"{{{ANDROID_NS}}}{name}", default)


def svg_color(value: str | None) -> tuple[str, float]:
    if not value:
        return "none", 1.0
    value = value.strip()
    if value.startswith("#"):
        raw = value[1:]
        if len(raw) == 8:  # Android is #AARRGGBB; SVG is #RRGGBB + opacity.
            return f"#{raw[2:]}", int(raw[:2], 16) / 255.0
        if len(raw) == 6:
            return f"#{raw}", 1.0
        if len(raw) == 3:
            return f"#{raw}", 1.0
    return value, 1.0


def number(value: str | None, fallback: float = 0.0) -> float:
    if value is None:
        return fallback
    match = re.match(r"[-+]?\d*\.?\d+(?:[eE][-+]?\d+)?", value.strip())
    return float(match.group(0)) if match else fallback


def format_number(value: float) -> str:
    return f"{value:.6f}".rstrip("0").rstrip(".") or "0"


def style_for_path(path: ET.Element) -> str:
    styles: list[str] = []
    fill, fill_alpha = svg_color(attr(path, "fillColor"))
    fill_alpha *= number(attr(path, "fillAlpha"), 1.0)
    styles.append(f'fill="{fill}"')
    if fill != "none" and fill_alpha < 0.999:
        styles.append(f'fill-opacity="{format_number(fill_alpha)}"')
    if attr(path, "fillType") == "evenOdd":
        styles.append('fill-rule="evenodd"')

    stroke, stroke_alpha = svg_color(attr(path, "strokeColor"))
    stroke_alpha *= number(attr(path, "strokeAlpha"), 1.0)
    if stroke != "none":
        styles.append(f'stroke="{stroke}"')
        if stroke_alpha < 0.999:
            styles.append(f'stroke-opacity="{format_number(stroke_alpha)}"')
        stroke_width = attr(path, "strokeWidth")
        if stroke_width:
            styles.append(f'stroke-width="{stroke_width}"')
        line_cap = attr(path, "strokeLineCap")
        if line_cap:
            styles.append(f'stroke-linecap="{line_cap}"')
        line_join = attr(path, "strokeLineJoin")
        if line_join:
            styles.append(f'stroke-linejoin="{line_join}"')
    return " ".join(styles)


def emit_element(element: ET.Element, output: list[str], indent: str = "  ") -> None:
    tag = element.tag.rsplit("}", 1)[-1]
    if tag == "group":
        transforms: list[str] = []
        translate_x = attr(element, "translateX")
        translate_y = attr(element, "translateY")
        if translate_x or translate_y:
            transforms.append(
                f"translate({translate_x or '0'} {translate_y or '0'})"
            )
        transform = f' transform="{" ".join(transforms)}"' if transforms else ""
        output.append(f"{indent}<g{transform}>")
        for child in list(element):
            emit_element(child, output, indent + "  ")
        output.append(f"{indent}</g>")
    elif tag == "path":
        path_data = attr(element, "pathData", "")
        output.append(
            f'{indent}<path d={json.dumps(path_data)} {style_for_path(element)}/>'
        )
    elif tag == "clip-path":
        # No current resource uses clip-path, but fail loudly if Android adds
        # one rather than silently producing artwork with different geometry.
        raise ValueError("clip-path is not supported by this converter: " + ET.tostring(element, encoding="unicode"))


def convert(source: Path, destination: Path) -> None:
    root = ET.parse(source).getroot()
    if root.tag.rsplit("}", 1)[-1] != "vector":
        raise ValueError(f"Expected VectorDrawable root: {source}")
    viewport_width = attr(root, "viewportWidth")
    viewport_height = attr(root, "viewportHeight")
    if not viewport_width or not viewport_height:
        raise ValueError(f"Missing viewport dimensions: {source}")

    lines = [
        '<?xml version="1.0" encoding="UTF-8"?>',
        '<svg xmlns="http://www.w3.org/2000/svg" '
        f'viewBox="0 0 {viewport_width} {viewport_height}" '
        'preserveAspectRatio="xMidYMid meet">',
    ]
    for child in list(root):
        emit_element(child, lines)
    lines.append("</svg>")
    destination.write_text("\n".join(lines) + "\n", encoding="utf-8")


def asset_name(resource_name: str) -> str:
    return "".join(part.capitalize() for part in resource_name.split("_"))


def write_asset_set(svg_path: Path, asset_root: Path) -> None:
    set_dir = asset_root / f"{svg_path.stem}.imageset"
    set_dir.mkdir(parents=True, exist_ok=True)
    destination_svg = set_dir / svg_path.name
    destination_svg.write_bytes(svg_path.read_bytes())
    (set_dir / "Contents.json").write_text(
        json.dumps(
            {
                "images": [{"filename": svg_path.name, "idiom": "universal"}],
                "info": {"author": "xcode", "version": 1},
            },
            indent=2,
        )
        + "\n",
        encoding="utf-8",
    )


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--android-drawable", type=Path, required=True)
    parser.add_argument("--asset-catalog", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()

    args.output.mkdir(parents=True, exist_ok=True)
    for source in sorted(args.android_drawable.glob("*.xml")):
        root = ET.parse(source).getroot()
        if root.tag.rsplit("}", 1)[-1] != "vector":
            print(f"skipped non-vector drawable {source.name}")
            continue
        destination = args.output / f"{asset_name(source.stem)}.svg"
        convert(source, destination)
        write_asset_set(destination, args.asset_catalog)
        print(f"converted {source.name} -> {destination.name}")


if __name__ == "__main__":
    main()
