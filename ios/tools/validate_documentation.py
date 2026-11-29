#!/usr/bin/env python3
"""Validate local iOS documentation, traceability, and checked-in art manifests."""

from __future__ import annotations

import hashlib
import json
import plistlib
import re
import struct
import sys
from collections import Counter
from pathlib import Path
from urllib.parse import unquote, urlsplit


REQUIRED_GUIDES = (
    "overview.md",
    "architecture.md",
    "screen-state-map.md",
    "domain-contracts.md",
    "responsive-layouts.md",
    "asset-pipeline.md",
    "audio-motion.md",
    "godot-boundary.md",
    "build-test.md",
    "manual-acceptance.md",
    "known-deviations.md",
    "traceability.md",
)
REQUIRED_ADRS = (
    "0001-native-swiftui-architecture.md",
    "0002-illustrated-map-assets.md",
    "0003-future-godot-seam.md",
    "0004-in-memory-landscape.md",
)
REQUIRED_TRACEABILITY_IDS = (
    "intro-motion",
    "home-info",
    "landscape",
    "map-assets-renderer",
    "map-geometry-interaction",
    "places-progression",
    "multiplayer-selection",
    "cup-protocol",
    "lifecycle-audio-state",
    "unimplemented-surfaces",
)
REQUIRED_ACCEPTANCE_IDS = (
    "process-defaults-and-routes",
    "intro-and-motion",
    "home-responsive-actions",
    "info-overlay-fallback",
    "music-and-effects",
    "landscape-device-layout",
    "map-package-integrity",
    "map-viewport-geometry",
    "map-gestures-lod-loading",
    "place-markers-and-popups",
    "individual-progression-results",
    "individual-gameplay",
    "multiplayer-defaults-and-config",
    "multiplayer-roster-seats-teams",
    "minigame-catalog-artwork",
    "minigame-selection-random",
    "back-navigation",
    "cup-start-context",
    "cup-result-advance",
    "cup-cancel-and-return",
    "lifecycle-state-audio",
    "reentry-single-host",
    "checkpoint-boundary",
)
TRACEABILITY_COLUMNS = (
    "Contrato",
    "Android fuente/prueba",
    "Comportamiento observado",
    "Tipo de prueba iOS",
    "Archivo/test iOS",
    "Documentación iOS",
    "Resultado",
)
ACCEPTANCE_COLUMNS = (
    "ID",
    "Contrato/plan",
    "Android fuente/prueba",
    "Comportamiento esperado/observado",
    "Prueba iOS (archivo/selector)",
    "Dueño iOS (archivo/símbolo)",
    "Documentación local",
    "Resultado/pendiente",
)
MARKDOWN_LINK = re.compile(
    r"(?<!!)\[[^\]]*\]\(\s*(<[^>]+>|[^)\s]+)(?:\s+[^)]*)?\)"
)
MARKDOWN_IMAGE = re.compile(
    r"!\[[^\]]*\]\(\s*(<[^>]+>|[^)\s]+)(?:\s+[^)]*)?\)"
)
IOS_FILE_IN_CODE = re.compile(r"(ios/.+?\.(?:swift|py|md|json|plist|xcodeproj))", re.I)
PUBLIC_TYPE = re.compile(r"\bpublic\s+(?:struct|enum|class|protocol)\s+(\w+)\b")
ACCEPTANCE_TEST_REFERENCE = re.compile(r"(ios/.+?\.swift)::(test[A-Z][A-Za-z0-9_]*)$")
ACCEPTANCE_OWNER_REFERENCE = re.compile(r"(ios/.+?\.(?:swift|pbxproj))::([A-Za-z_][A-Za-z0-9_]*)$")


def _sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def _png_dimensions(path: Path) -> tuple[int, int] | None:
    try:
        with path.open("rb") as stream:
            header = stream.read(24)
    except OSError:
        return None
    if len(header) != 24 or header[:8] != b"\x89PNG\r\n\x1a\n" or header[12:16] != b"IHDR":
        return None
    return struct.unpack(">II", header[16:24])


def _safe_inside(path: Path, root: Path) -> bool:
    try:
        path.resolve().relative_to(root.resolve())
        return True
    except ValueError:
        return False


def _heading_anchor_ids(markdown: str) -> set[str]:
    anchors = set(re.findall(r"\bid\s*=\s*['\"]([^'\"]+)['\"]", markdown, re.I))
    seen: Counter[str] = Counter()
    for line in markdown.splitlines():
        match = re.match(r"^\s{0,3}(#{1,6})\s+(.+?)\s*#*\s*$", line)
        if not match:
            continue
        heading = match.group(2)
        heading = re.sub(r"`([^`]*)`", r"\1", heading)
        heading = re.sub(r"\[([^\]]+)\]\([^)]*\)", r"\1", heading)
        heading = re.sub(r"<[^>]+>", "", heading)
        slug = heading.strip().lower()
        slug = re.sub(r"[^\w\- ]", "", slug, flags=re.UNICODE)
        slug = re.sub(r"[ ]+", "-", slug).strip("-")
        count = seen[slug]
        seen[slug] += 1
        anchors.add(slug if count == 0 else f"{slug}-{count}")
    return anchors


def check_markdown_links(source_file: Path, content: str, ios_root: Path) -> list[str]:
    """Return errors for broken local Markdown links/images and anchors."""
    errors: list[str] = []
    seen: set[tuple[int, str]] = set()
    for pattern in (MARKDOWN_LINK, MARKDOWN_IMAGE):
        for match in pattern.finditer(content):
            key = (match.start(), match.group(1))
            if key in seen:
                continue
            seen.add(key)
            destination = match.group(1).strip()
            if destination.startswith("<") and destination.endswith(">"):
                destination = destination[1:-1]
            parsed = urlsplit(destination)
            if parsed.scheme or parsed.netloc:
                continue
            if "android" in unquote(parsed.path).lower().split("/"):
                errors.append(f"{source_file}: link points into editable Android tree: {destination}")
                continue

            relative_path = unquote(parsed.path)
            target = source_file if not relative_path else source_file.parent / relative_path
            target = target.resolve()
            if not _safe_inside(target, ios_root):
                errors.append(f"{source_file}: local link escapes ios/: {destination}")
                continue
            if not target.exists():
                errors.append(f"{source_file}: missing local link target: {destination}")
                continue
            if parsed.fragment and target.is_file() and target.suffix.lower() in {".md", ".markdown"}:
                try:
                    target_text = target.read_text(encoding="utf-8")
                except (OSError, UnicodeError) as error:
                    errors.append(f"{source_file}: cannot read linked document {destination}: {error}")
                    continue
                anchors = _heading_anchor_ids(target_text)
                fragment = unquote(parsed.fragment)
                if fragment not in anchors:
                    errors.append(f"{source_file}: missing local anchor #{fragment} in {target}")
    return errors


def _check_exact_manifest_package(
    package_dir: Path,
    inventory_name: str,
    records: list[dict],
    *,
    path_key: str = "path",
    byte_key: str = "bytes",
    hash_key: str = "sha256",
    width_key: str = "pixelWidth",
    height_key: str = "pixelHeight",
) -> list[str]:
    errors: list[str] = []
    inventory_path = package_dir / inventory_name
    if not inventory_path.is_file():
        return [f"missing inventory: {inventory_path}"]

    expected: set[str] = {inventory_name}
    seen: set[str] = set()
    for record in records:
        relative = str(record.get(path_key, ""))
        if not relative:
            errors.append(f"{inventory_path}: record has no {path_key}")
            continue
        relative_path = Path(relative)
        if relative_path.is_absolute() or ".." in relative_path.parts:
            errors.append(f"{inventory_path}: unsafe resource path {relative!r}")
            continue
        normalized = relative_path.as_posix()
        if normalized in seen:
            errors.append(f"{inventory_path}: duplicate resource path {normalized}")
            continue
        seen.add(normalized)
        expected.add(normalized)
        path = package_dir / relative_path
        if not path.is_file():
            errors.append(f"{inventory_path}: listed resource is missing: {normalized}")
            continue
        actual_bytes = path.stat().st_size
        if record.get(byte_key) != actual_bytes:
            errors.append(
                f"{inventory_path}: byte count differs for {normalized}: "
                f"listed {record.get(byte_key)!r}, actual {actual_bytes}"
            )
        listed_hash = str(record.get(hash_key, "")).lower()
        actual_hash = _sha256(path)
        if listed_hash != actual_hash:
            errors.append(f"{inventory_path}: SHA-256 differs for {normalized}")
        if path.suffix.lower() == ".png":
            dimensions = _png_dimensions(path)
            if dimensions is None:
                errors.append(f"{inventory_path}: invalid PNG header for {normalized}")
            else:
                width, height = dimensions
                if record.get(width_key) != width or record.get(height_key) != height:
                    errors.append(
                        f"{inventory_path}: pixel dimensions differ for {normalized}: "
                        f"listed {record.get(width_key)}x{record.get(height_key)}, actual {width}x{height}"
                    )

    actual_files = {
        path.relative_to(package_dir).as_posix()
        for path in package_dir.rglob("*")
        if path.is_file()
    }
    for extra in sorted(actual_files - expected):
        errors.append(f"{inventory_path}: unlisted resource file: {extra}")
    for missing in sorted(expected - actual_files):
        errors.append(f"{inventory_path}: expected package file is missing: {missing}")
    return errors


def check_map_inventory(ios_root: Path) -> list[str]:
    package_dir = ios_root / "Aprendizaje Vial/Aprendizaje Vial/IndividualMapAssets"
    inventory_name = "ios-illustrated-map-integrity.json"
    inventory_path = package_dir / inventory_name
    errors: list[str] = []
    try:
        manifest = json.loads(inventory_path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as error:
        return [f"cannot read map inventory {inventory_path}: {error}"]

    artifacts = manifest.get("artifacts")
    if not isinstance(artifacts, list):
        return [f"{inventory_path}: artifacts is not an array"]
    errors.extend(_check_exact_manifest_package(package_dir, inventory_name, artifacts))

    roles = Counter(record.get("role") for record in artifacts)
    expected_roles = Counter(
        {
            "tile": 311,
            "android-manifest": 1,
            "overview": 1,
            "frame": 1,
            "place-front-artwork": 1,
            "place-front-pin": 1,
            "place-driving-track": 1,
        }
    )
    if roles != expected_roles:
        errors.append(f"{inventory_path}: roles/counts differ: {dict(roles)}")
    if manifest.get("tileCount") != 311 or len(artifacts) != 317:
        errors.append(
            f"{inventory_path}: expected 311 tiles and 317 artifacts; "
            f"found {manifest.get('tileCount')} tiles and {len(artifacts)} artifacts"
        )

    renderer_path = ios_root / "Aprendizaje Vial/Aprendizaje Vial/IllustratedMapRenderer.swift"
    try:
        renderer = renderer_path.read_text(encoding="utf-8")
    except OSError as error:
        return errors + [f"cannot read map renderer inventory pin {renderer_path}: {error}"]
    pin = re.search(r'expectedIntegrityManifestSHA256\s*=\s*"([0-9a-fA-F]{64})"', renderer)
    if not pin:
        errors.append(f"{renderer_path}: missing expected map inventory SHA-256 pin")
    else:
        actual_inventory_hash = _sha256(inventory_path)
        if pin.group(1).lower() != actual_inventory_hash:
            errors.append(
                f"map inventory pin differs: renderer lists {pin.group(1)}, "
                f"inventory is {actual_inventory_hash}"
            )
    return errors


def check_minigame_inventory(ios_root: Path) -> list[str]:
    package_dir = ios_root / "Aprendizaje Vial/Aprendizaje Vial/MiniGameAssets"
    inventory_name = "minigame-artwork-integrity.json"
    inventory_path = package_dir / inventory_name
    try:
        manifest = json.loads(inventory_path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as error:
        return [f"cannot read mini-game artwork inventory {inventory_path}: {error}"]
    artworks = manifest.get("artworks")
    if not isinstance(artworks, list) or len(artworks) != 5:
        return [f"{inventory_path}: expected five artwork records"]
    records = [
        {
            "path": artwork.get("file"),
            "bytes": artwork.get("bytes"),
            "sha256": artwork.get("sha256"),
            "pixelWidth": artwork.get("pixelWidth"),
            "pixelHeight": artwork.get("pixelHeight"),
        }
        for artwork in artworks
    ]
    return _check_exact_manifest_package(package_dir, inventory_name, records)


def _split_table_row(line: str) -> list[str]:
    return [cell.strip() for cell in line.strip().strip("|").split("|")]


def _is_declared_owner_symbol(source: str, symbol: str, suffix: str) -> bool:
    escaped = re.escape(symbol)
    if suffix == ".pbxproj":
        return re.search(r"\b" + escaped + r"\s*=", source) is not None
    declarations = (
        r"\b(?:struct|enum|class|protocol|actor|typealias)\s+" + escaped + r"\b",
        r"\bfunc\s+" + escaped + r"\b",
        r"\b(?:var|let)\s+" + escaped + r"\b",
    )
    return any(re.search(pattern, source) for pattern in declarations)


def check_traceability(ios_root: Path, traceability_path: Path | None = None) -> list[str]:
    path = traceability_path or (ios_root / "docs/traceability.md")
    try:
        contents = path.read_text(encoding="utf-8")
    except OSError as error:
        return [f"cannot read traceability matrix {path}: {error}"]
    errors: list[str] = []
    rows = [_split_table_row(line) for line in contents.splitlines() if line.strip().startswith("|")]
    if not rows:
        return [f"{path}: no Markdown table found"]
    if tuple(rows[0]) != TRACEABILITY_COLUMNS:
        errors.append(f"{path}: table columns do not match the required seven columns")
    body_rows = [row for row in rows[2:] if row]
    found: dict[str, list[str]] = {}
    for row_number, row in enumerate(body_rows, start=3):
        if len(row) != len(TRACEABILITY_COLUMNS):
            errors.append(f"{path}:{row_number}: expected seven columns, found {len(row)}")
            continue
        id_match = re.search(r"`([a-z0-9-]+)`", row[0])
        if not id_match:
            errors.append(f"{path}:{row_number}: contract cell has no stable ID")
            continue
        contract_id = id_match.group(1)
        if contract_id in found:
            errors.append(f"{path}:{row_number}: duplicate contract ID {contract_id}")
        found[contract_id] = row
        if not all(cell.strip() for cell in row):
            errors.append(f"{path}:{row_number}: row {contract_id} contains an empty cell")
        if "android/" not in row[1].lower():
            errors.append(f"{path}:{row_number}: Android source/test cell has no textual Android path")

        inline_code = re.findall(r"`([^`]+)`", row[4])
        ios_paths: list[Path] = []
        for span in inline_code:
            match = IOS_FILE_IN_CODE.search(span)
            if not match:
                continue
            repo_relative = Path(match.group(1))
            candidate = (ios_root.parent / repo_relative).resolve()
            if not _safe_inside(candidate, ios_root) or not candidate.exists():
                errors.append(f"{path}:{row_number}: missing or out-of-scope iOS path {repo_relative}")
                continue
            if candidate.is_file() and candidate.suffix.lower() == ".swift":
                ios_paths.append(candidate)
        if not ios_paths:
            errors.append(f"{path}:{row_number}: no existing iOS Swift test path is listed")
        test_names = set(re.findall(r"\btest[A-Z][A-Za-z0-9_]*\b", row[4]))
        if not test_names:
            errors.append(f"{path}:{row_number}: no iOS test selector is listed")
        else:
            sources = []
            for swift_path in ios_paths:
                try:
                    sources.append(swift_path.read_text(encoding="utf-8"))
                except OSError:
                    pass
            for test_name in sorted(test_names):
                if not any(test_name in source for source in sources):
                    errors.append(
                        f"{path}:{row_number}: selector {test_name} is absent from listed iOS test files"
                    )
        documentation_links = MARKDOWN_LINK.findall(row[5])
        if not documentation_links:
            errors.append(f"{path}:{row_number}: iOS documentation cell has no local Markdown link")
        for link in documentation_links:
            link_target = link.strip().strip("<>")
            if "android" in link_target.lower():
                errors.append(f"{path}:{row_number}: documentation link points to Android: {link_target}")

    missing = sorted(set(REQUIRED_TRACEABILITY_IDS) - set(found))
    for contract_id in missing:
        errors.append(f"{path}: missing required traceability row {contract_id}")
    return errors


def check_acceptance_matrix(ios_root: Path, matrix_path: Path | None = None) -> list[str]:
    """Validate every acceptance row across Android references, iOS tests/owners, and local docs."""
    ios_root = ios_root.resolve()
    path = matrix_path or (ios_root / "docs/acceptance-matrix.md")
    try:
        contents = path.read_text(encoding="utf-8")
    except OSError as error:
        return [f"cannot read acceptance matrix {path}: {error}"]

    errors: list[str] = []
    rows = [_split_table_row(line) for line in contents.splitlines() if line.strip().startswith("|")]
    if not rows:
        return [f"{path}: no Markdown table found"]
    if tuple(rows[0]) != ACCEPTANCE_COLUMNS:
        errors.append(f"{path}: table columns do not match the required eight columns")

    body_rows = [row for row in rows[2:] if row]
    found: dict[str, list[str]] = {}
    android_root = (ios_root.parent / "android").resolve()
    docs_source = ios_root / "docs/acceptance-matrix.md"

    for row_number, row in enumerate(body_rows, start=3):
        if len(row) != len(ACCEPTANCE_COLUMNS):
            errors.append(f"{path}:{row_number}: expected eight columns, found {len(row)}")
            continue
        if not all(cell.strip() for cell in row):
            errors.append(f"{path}:{row_number}: row contains an empty cell")

        id_match = re.fullmatch(r"`([a-z0-9-]+)`", row[0])
        if not id_match:
            errors.append(f"{path}:{row_number}: ID cell must contain one stable code-formatted ID")
            continue
        acceptance_id = id_match.group(1)
        if acceptance_id in found:
            errors.append(f"{path}:{row_number}: duplicate acceptance ID {acceptance_id}")
        found[acceptance_id] = row

        android_references = [
            span for span in re.findall(r"`([^`]+)`", row[2]) if span.startswith("android/")
        ]
        if not android_references:
            errors.append(f"{path}:{row_number}: Android source/test cell has no textual Android path")
        has_android_source = False
        has_android_test = False
        for reference in android_references:
            relative = Path(reference)
            candidate = (ios_root.parent / relative).resolve()
            if not _safe_inside(candidate, android_root) or not candidate.is_file():
                errors.append(f"{path}:{row_number}: missing Android path {reference}")
                continue
            normalized = relative.as_posix()
            has_android_source |= "/src/main/" in normalized
            has_android_test |= "/src/test/" in normalized or "/src/androidTest/" in normalized
        if android_references and not has_android_source:
            errors.append(f"{path}:{row_number}: Android references contain no source/resource path")
        if android_references and not has_android_test:
            errors.append(f"{path}:{row_number}: Android references contain no test path")

        test_references: list[tuple[Path, str]] = []
        for span in re.findall(r"`([^`]+)`", row[4]):
            if not span.startswith("ios/") or "::" not in span:
                continue
            match = ACCEPTANCE_TEST_REFERENCE.fullmatch(span)
            if not match:
                errors.append(f"{path}:{row_number}: malformed iOS test reference {span}")
                continue
            repo_relative = Path(match.group(1))
            candidate = (ios_root.parent / repo_relative).resolve()
            if not _safe_inside(candidate, ios_root) or not candidate.is_file():
                errors.append(f"{path}:{row_number}: missing or out-of-scope iOS test path {repo_relative}")
                continue
            if candidate.suffix.lower() != ".swift":
                errors.append(f"{path}:{row_number}: test reference is not a Swift test file: {repo_relative}")
                continue
            selector = match.group(2)
            try:
                source = candidate.read_text(encoding="utf-8")
            except (OSError, UnicodeError) as error:
                errors.append(f"{path}:{row_number}: cannot read iOS test file {repo_relative}: {error}")
                continue
            if not re.search(r"\bfunc\s+" + re.escape(selector) + r"\s*\(", source):
                errors.append(f"{path}:{row_number}: selector {selector} is absent from {repo_relative}")
                continue
            test_references.append((candidate, selector))
        if not test_references:
            errors.append(f"{path}:{row_number}: no existing iOS test selector is listed")

        owner_references = [
            span for span in re.findall(r"`([^`]+)`", row[5]) if span.startswith("ios/") and "::" in span
        ]
        if not owner_references:
            errors.append(f"{path}:{row_number}: iOS owner cell has no file/symbol reference")
        for reference in owner_references:
            match = ACCEPTANCE_OWNER_REFERENCE.fullmatch(reference)
            if not match:
                errors.append(f"{path}:{row_number}: malformed iOS owner reference {reference}")
                continue
            repo_relative = Path(match.group(1))
            candidate = (ios_root.parent / repo_relative).resolve()
            if not _safe_inside(candidate, ios_root) or not candidate.is_file():
                errors.append(f"{path}:{row_number}: missing or out-of-scope iOS owner path {repo_relative}")
                continue
            symbol = match.group(2)
            try:
                source = candidate.read_text(encoding="utf-8")
            except (OSError, UnicodeError) as error:
                errors.append(f"{path}:{row_number}: cannot read iOS owner file {repo_relative}: {error}")
                continue
            if not _is_declared_owner_symbol(source, symbol, candidate.suffix.lower()):
                if re.search(r"\b" + re.escape(symbol) + r"\b", source):
                    errors.append(f"{path}:{row_number}: owner symbol {symbol} is not declared in {repo_relative}")
                else:
                    errors.append(f"{path}:{row_number}: owner symbol {symbol} is absent from {repo_relative}")

        documentation_links = MARKDOWN_LINK.findall(row[6])
        if not documentation_links:
            errors.append(f"{path}:{row_number}: documentation cell has no local Markdown link")
        errors.extend(check_markdown_links(docs_source, row[6], ios_root))

        result = row[7].lower()
        if "aceptación física pendiente" not in result:
            errors.append(f"{path}:{row_number}: result must keep physical acceptance pending")
        if re.search(r"aceptación física\s+(?:completada|aprobada|aceptada|validada)", result):
            errors.append(f"{path}:{row_number}: matrix cannot claim physical acceptance")

    for acceptance_id in sorted(set(REQUIRED_ACCEPTANCE_IDS) - set(found)):
        errors.append(f"{path}: missing required acceptance row {acceptance_id}")
    return errors


def validate_repository(ios_root: Path) -> list[str]:
    ios_root = ios_root.resolve()
    errors: list[str] = []
    docs_dir = ios_root / "docs"
    for name in REQUIRED_GUIDES:
        if not (docs_dir / name).is_file():
            errors.append(f"missing required guide: {docs_dir / name}")
    adr_dir = docs_dir / "adr"
    for name in REQUIRED_ADRS:
        if not (adr_dir / name).is_file():
            errors.append(f"missing required ADR: {adr_dir / name}")

    docc_root = ios_root / "Aprendizaje Vial/Aprendizaje Vial/AprendizajeVial.docc"
    root_article = docc_root / "AprendizajeVial.md"
    info_plist = docc_root / "Info.plist"
    for required in (root_article, info_plist):
        if not required.is_file():
            errors.append(f"missing DocC catalog resource: {required}")
    try:
        with info_plist.open("rb") as stream:
            plist = plistlib.load(stream)
        if plist.get("CFBundlePackageType") != "XCDoc":
            errors.append(f"{info_plist}: CFBundlePackageType must be XCDoc")
    except (OSError, plistlib.InvalidFileException, ValueError) as error:
        errors.append(f"invalid DocC Info.plist {info_plist}: {error}")
    try:
        docc_markdown = root_article.read_text(encoding="utf-8")
    except OSError as error:
        docc_markdown = ""
        errors.append(f"cannot read DocC root article {root_article}: {error}")

    swift_sources = list((ios_root / "Aprendizaje Vial/Aprendizaje Vial").rglob("*.swift"))
    public_types: set[str] = set()
    for source in swift_sources:
        try:
            source_text = source.read_text(encoding="utf-8")
        except OSError:
            continue
        public_types.update(PUBLIC_TYPE.findall(source_text))
    for symbol in sorted(public_types):
        if symbol not in docc_markdown:
            errors.append(f"DocC root article does not document public symbol {symbol}")

    markdown_files = sorted(
        path
        for path in ios_root.rglob("*.md")
        if ".build" not in path.relative_to(ios_root).parts
    )
    for markdown_path in markdown_files:
        try:
            markdown_text = markdown_path.read_text(encoding="utf-8")
        except (OSError, UnicodeError) as error:
            errors.append(f"cannot read Markdown file {markdown_path}: {error}")
            continue
        errors.extend(check_markdown_links(markdown_path, markdown_text, ios_root))

    errors.extend(check_traceability(ios_root))
    errors.extend(check_acceptance_matrix(ios_root))
    errors.extend(check_map_inventory(ios_root))
    errors.extend(check_minigame_inventory(ios_root))
    return errors


def main(argv: list[str] | None = None) -> int:
    arguments = list(sys.argv[1:] if argv is None else argv)
    ios_root = Path(arguments[0]).resolve() if arguments else Path(__file__).resolve().parents[1]
    errors = validate_repository(ios_root)
    if errors:
        for error in errors:
            print(f"ERROR: {error}", file=sys.stderr)
        print(f"Documentation validation failed with {len(errors)} error(s).", file=sys.stderr)
        return 1
    print(
        "Documentation validation passed: 12 guides, 4 ADRs, DocC public-symbol "
        "coverage, local links/anchors, 10 traceability contracts, 23 acceptance routes, "
        "and resource inventories."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
