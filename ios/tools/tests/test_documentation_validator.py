from __future__ import annotations

import hashlib
import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import validate_documentation as validator


IOS_ROOT = Path(__file__).resolve().parents[2]


class DocumentationValidatorTests(unittest.TestCase):
    def test_markdown_links_require_existing_local_target_and_anchor(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            source = root / "source.md"
            target = root / "target.md"
            target.write_text("# Existing section\n", encoding="utf-8")
            errors = validator.check_markdown_links(
                source,
                "[missing file](absent.md) and [missing anchor](target.md#not-here)",
                root,
            )
        self.assertTrue(any("missing local link target" in error for error in errors), errors)
        self.assertTrue(any("missing local anchor #not-here" in error for error in errors), errors)

    def test_artifact_inventory_requires_matching_hash_and_exact_package_files(self):
        with tempfile.TemporaryDirectory() as temporary:
            package = Path(temporary)
            asset = package / "asset.bin"
            asset.write_bytes(b"actual")
            (package / "inventory.json").write_text("{}", encoding="utf-8")
            errors = validator._check_exact_manifest_package(
                package,
                "inventory.json",
                [
                    {
                        "path": "asset.bin",
                        "bytes": len(b"actual"),
                        "sha256": hashlib.sha256(b"stale").hexdigest(),
                    }
                ],
            )
            (package / "unlisted.bin").write_bytes(b"extra")
            errors = validator._check_exact_manifest_package(
                package,
                "inventory.json",
                [
                    {
                        "path": "asset.bin",
                        "bytes": len(b"actual"),
                        "sha256": hashlib.sha256(b"stale").hexdigest(),
                    }
                ],
            )
        self.assertTrue(any("SHA-256 differs" in error for error in errors), errors)
        self.assertTrue(any("unlisted resource file" in error for error in errors), errors)

    def test_traceability_rejects_missing_required_rows_and_malformed_table(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            trace = root / "traceability.md"
            trace.write_text(
                "| Contrato | Android fuente/prueba | Comportamiento observado | Tipo de prueba iOS | Archivo/test iOS | Documentación iOS | Resultado |\n"
                "| --- | --- | --- | --- | --- | --- | --- |\n"
                "| `intro-motion` | Android fuente | conducta | XCTest | `ios/Missing.swift`: `testAbsent` | [guía](overview.md) | pendiente |\n",
                encoding="utf-8",
            )
            errors = validator.check_traceability(root, trace)
        self.assertTrue(any("missing required traceability row" in error for error in errors), errors)
        self.assertTrue(any("missing or out-of-scope iOS path" in error for error in errors), errors)
        self.assertTrue(any("selector testAbsent is absent" in error for error in errors), errors)

    def test_checked_in_documentation_contract_passes(self):
        errors = validator.validate_repository(IOS_ROOT)
        self.assertEqual([], errors, "\n".join(errors))


if __name__ == "__main__":
    unittest.main()
