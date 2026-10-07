from __future__ import annotations

import sys
import tempfile
import unittest
from pathlib import Path


IOS_ROOT = Path(__file__).resolve().parents[2]
MATRIX_PATH = IOS_ROOT / "docs/acceptance-matrix.md"
sys.path.insert(0, str(IOS_ROOT / "tools"))
import validate_documentation as validator


def _table_cells(line: str) -> list[str]:
    return [cell.strip() for cell in line.strip().strip("|").split("|")]


class AcceptanceMatrixTests(unittest.TestCase):
    def _check_mutated_matrix(self, transform) -> list[str]:
        matrix = MATRIX_PATH.read_text(encoding="utf-8")
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary) / "acceptance-matrix.md"
            path.write_text(transform(matrix), encoding="utf-8")
            return validator.check_acceptance_matrix(IOS_ROOT, path)

    def test_individual_gameplay_route_is_cross_referenced_end_to_end(self):
        matrix = MATRIX_PATH.read_text(encoding="utf-8") if MATRIX_PATH.is_file() else ""
        table_rows = [_table_cells(line) for line in matrix.splitlines() if line.strip().startswith("|")]
        contract_ids = {
            cells[0].strip("`")
            for cells in table_rows[2:]
            if cells
        }
        self.assertIn(
            "individual-gameplay",
            contract_ids,
            "The implemented Individual gameplay route has no acceptance row to cross-check its Android contract, iOS test, owner, and local documentation.",
        )

        header = table_rows[0]
        row = next(cells for cells in table_rows[2:] if cells[0].strip("`") == "individual-gameplay")
        self.assertEqual(
            header,
            [
                "ID",
                "Contrato/plan",
                "Android fuente/prueba",
                "Comportamiento esperado/observado",
                "Prueba iOS (archivo/selector)",
                "Dueño iOS (archivo/símbolo)",
                "Documentación local",
                "Resultado/pendiente",
            ],
        )
        self.assertIn("GameplayTemporaryExitNavigationContractTest.kt", row[2])
        self.assertIn("testIndividualLevelSelectionHostsGameplayAndTemporaryExitPreservesSessionWithoutProgress", row[4])
        self.assertIn("IndividualGameplayPlaceholderView.swift", row[5])
        self.assertIn("AppComposition.swift", row[5])
        self.assertIn("[", row[6])
        self.assertIn("aceptación física", row[7])

    def test_checked_in_matrix_resolves_android_ios_owners_selectors_and_docs(self):
        errors = validator.check_acceptance_matrix(IOS_ROOT)
        self.assertEqual([], errors, "\n".join(errors))

    def test_validator_rejects_a_missing_acceptance_route(self):
        errors = self._check_mutated_matrix(
            lambda matrix: "\n".join(
                line for line in matrix.splitlines() if not line.startswith("| `individual-gameplay` |")
            )
            + "\n"
        )
        self.assertTrue(any("missing required acceptance row individual-gameplay" in error for error in errors), errors)

    def test_validator_rejects_a_missing_android_source_or_test_path(self):
        errors = self._check_mutated_matrix(
            lambda matrix: matrix.replace(
                "android/app/src/main/java/mx/tec/a01739511/aprendizajevial/core/runtime/AppExecutionState.kt",
                "android/app/src/main/java/mx/tec/a01739511/aprendizajevial/core/runtime/Absent.kt",
                1,
            )
        )
        self.assertTrue(any("missing Android path" in error for error in errors), errors)

    def test_validator_rejects_a_missing_ios_selector(self):
        errors = self._check_mutated_matrix(
            lambda matrix: matrix.replace(
                "testIndividualLevelSelectionHostsGameplayAndTemporaryExitPreservesSessionWithoutProgress",
                "testMissingIndividualGameplaySelector",
                1,
            )
        )
        self.assertTrue(any("selector testMissingIndividualGameplaySelector is absent" in error for error in errors), errors)

    def test_validator_rejects_a_missing_ios_owner_symbol(self):
        errors = self._check_mutated_matrix(
            lambda matrix: matrix.replace(
                "AppComposition.swift::launchIndividualGameplay",
                "AppComposition.swift::missingGameplayOwner",
                1,
            )
        )
        self.assertTrue(any("owner symbol missingGameplayOwner is absent" in error for error in errors), errors)

    def test_validator_rejects_a_reference_that_is_not_an_ios_owner_declaration(self):
        errors = self._check_mutated_matrix(
            lambda matrix: matrix.replace(
                "HomeScreen.swift::HomeScreen",
                "HomeScreen.swift::View",
                1,
            )
        )
        self.assertTrue(any("owner symbol View is not declared" in error for error in errors), errors)

    def test_validator_rejects_a_broken_local_documentation_anchor(self):
        errors = self._check_mutated_matrix(
            lambda matrix: matrix.replace(
                "[Límite Godot](godot-boundary.md)",
                "[Límite Godot](godot-boundary.md#missing-anchor)",
                1,
            )
        )
        self.assertTrue(any("missing local anchor #missing-anchor" in error for error in errors), errors)

    def test_validator_rejects_a_physical_acceptance_claim(self):
        errors = self._check_mutated_matrix(
            lambda matrix: matrix.replace(
                "aceptación física pendiente del director",
                "aceptación física completada por el director",
                1,
            )
        )
        self.assertTrue(any("must keep physical acceptance pending" in error for error in errors), errors)


if __name__ == "__main__":
    unittest.main()
