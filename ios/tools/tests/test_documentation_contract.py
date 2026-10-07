import unittest
from pathlib import Path


REPOSITORY_ROOT = Path(__file__).resolve().parents[3]
IOS_ROOT = REPOSITORY_ROOT / "ios"
DOCUMENTATION_ROOT = IOS_ROOT / "docs"
DOCC_ROOT = IOS_ROOT / "Aprendizaje Vial" / "Aprendizaje Vial" / "AprendizajeVial.docc"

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


class DocumentationContractTests(unittest.TestCase):
    def test_required_ios_guides_and_traceability_exist(self):
        missing = [name for name in REQUIRED_GUIDES if not (DOCUMENTATION_ROOT / name).is_file()]
        self.assertEqual(missing, [], "Missing required iOS documentation: {}".format(missing))

    def test_required_architecture_decisions_have_adrs(self):
        adr_root = DOCUMENTATION_ROOT / "adr"
        missing = [name for name in REQUIRED_ADRS if not (adr_root / name).is_file()]
        self.assertEqual(missing, [], "Missing required ADRs: {}".format(missing))

    def test_docc_catalog_documents_the_public_map_transform(self):
        catalog = DOCC_ROOT / "AprendizajeVial.md"
        self.assertTrue(catalog.is_file(), "The app target must have a DocC root article.")
        self.assertTrue((DOCC_ROOT / "Info.plist").is_file(), "The DocC bundle must declare its identity.")
        self.assertIn("IndividualMapWorldTransform", catalog.read_text())

    def test_readme_does_not_describe_removed_checkpoint_features_as_available(self):
        readme = (IOS_ROOT / "README.md").read_text()
        self.assertNotIn("Tienda, Guardar", readme)
        self.assertNotIn("configuración multijugador, selección de minijuegos y podio", readme)
        self.assertNotIn("Los cambios de esta plataforma deben usar ramas", readme)


if __name__ == "__main__":
    unittest.main()
