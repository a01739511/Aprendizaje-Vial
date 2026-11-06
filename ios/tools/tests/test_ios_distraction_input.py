import os
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from patch_godot_ios_pack import read_pack


REPOSITORY_ROOT = Path(__file__).resolve().parents[3]
OVERRIDE_ROOT = REPOSITORY_ROOT / "ios" / "tools" / "ios_pack_overrides"
GODOT_TEST = REPOSITORY_ROOT / "ios" / "tools" / "tests" / "godot_distraction_input_test.gd"
PROTOCOL_SCRIPT = REPOSITORY_ROOT / "ios" / "Aprendizaje Vial" / "Aprendizaje Vial" / "GodotProtocolBridge.gd"
SOURCE_PACK = REPOSITORY_ROOT / "android/app/src/main/assets/godot/la-ciudad-paciente.pck"


def find_godot() -> str:
    configured = os.environ.get("GODOT_EDITOR")
    candidates = [configured, shutil.which("godot")]
    candidates.extend(
        [
            "/Applications/Godot.app/Contents/MacOS/Godot",
            str(Path.home() / "Downloads/Godot-4.7.2-stable.app/Contents/MacOS/Godot"),
        ]
    )
    for candidate in candidates:
        if candidate and Path(candidate).is_file() and os.access(candidate, os.X_OK):
            return candidate
    raise AssertionError("Godot 4.7.2 editor is required; set GODOT_EDITOR to its executable.")


class IOSDistractionInputTests(unittest.TestCase):
    def test_ios_swipes_clear_accumulated_distractions_one_at_a_time(self):
        godot = find_godot()
        version = subprocess.run(
            [godot, "--version"], check=True, capture_output=True, text=True
        ).stdout.strip()
        self.assertTrue(version.startswith("4.7.2.stable."), version)

        with tempfile.TemporaryDirectory(prefix="ios-distraction-input-") as temporary:
            project = Path(temporary)
            script_directory = project / "minigames/puntos-calma/scripts"
            script_directory.mkdir(parents=True)
            shutil.copy2(
                OVERRIDE_ROOT / "minigames/puntos-calma/scripts/distraction.gd",
                script_directory / "distraction.gd",
            )
            shutil.copy2(
                OVERRIDE_ROOT / "minigames/puntos-calma/scripts/distraction.gd.uid",
                script_directory / "distraction.gd.uid",
            )
            shutil.copy2(GODOT_TEST, project / "test_runner.gd")
            (project / "scripts").mkdir()
            shutil.copy2(PROTOCOL_SCRIPT, project / "scripts/ios_protocol.gd")
            (project / "project.godot").write_text(
                "config_version=5\n\n"
                "[application]\nconfig/name=\"iOS Distraction Input Tests\"\n\n"
                "[autoload]\nAprendizajeVialProtocol=\"*res://scripts/ios_protocol.gd\"\n\n"
                "[display]\nwindow/size/viewport_width=1280\n"
                "window/size/viewport_height=720\n\n"
                "[rendering]\nrenderer/rendering_method=\"gl_compatibility\"\n",
                encoding="utf-8",
            )
            (project / "export_presets.cfg").write_text(
                "[preset.0]\nname=\"Web\"\nplatform=\"Web\"\nrunnable=false\n"
                "advanced_options=false\ndedicated_server=false\ncustom_features=\"\"\n"
                "export_filter=\"all_resources\"\ninclude_filter=\"\"\nexclude_filter=\"\"\n"
                "export_path=\"\"\nencryption_include_filters=\"\"\n"
                "encryption_exclude_filters=\"\"\nencrypt_pck=false\n"
                "encrypt_directory=false\nscript_export_mode=2\n\n[preset.0.options]\n",
                encoding="utf-8",
            )

            import_result = subprocess.run(
                [godot, "--headless", "--editor", "--path", str(project), "--import"],
                capture_output=True,
                text=True,
                timeout=120,
            )
            self.assertEqual(
                import_result.returncode,
                0,
                import_result.stdout + import_result.stderr,
            )

            override_pack = project / "ios_runtime_override.pck"
            export_result = subprocess.run(
                [godot, "--headless", "--path", str(project), "--export-pack", "Web", str(override_pack)],
                capture_output=True,
                text=True,
                timeout=120,
            )
            self.assertEqual(
                export_result.returncode,
                0,
                export_result.stdout + export_result.stderr,
            )

            prepared_pack = project / "ios_gameplay.pck"
            patch_result = subprocess.run(
                [
                    "python3",
                    str(REPOSITORY_ROOT / "ios/tools/patch_godot_ios_pack.py"),
                    str(SOURCE_PACK),
                    str(override_pack),
                    str(override_pack),
                    str(prepared_pack),
                ],
                capture_output=True,
                text=True,
                timeout=120,
            )
            self.assertEqual(
                patch_result.returncode,
                0,
                patch_result.stdout + patch_result.stderr,
            )
            self.assertIn("Puntos Calma touch fix", patch_result.stdout)
            _, _, source_entries = read_pack(SOURCE_PACK.read_bytes())
            _, _, prepared_entries = read_pack(prepared_pack.read_bytes())
            _, _, override_entries = read_pack(override_pack.read_bytes())
            source_distraction = next(
                entry.payload for entry in source_entries
                if entry.path == "minigames/puntos-calma/scripts/distraction.gdc"
            )
            prepared_distraction = next(
                entry.payload for entry in prepared_entries
                if entry.path == "minigames/puntos-calma/scripts/distraction.gdc"
            )
            override_distraction = next(
                entry.payload for entry in override_entries
                if entry.path == "minigames/puntos-calma/scripts/distraction.gdc"
            )
            self.assertNotEqual(source_distraction, prepared_distraction)
            self.assertEqual(prepared_distraction, override_distraction)

            test_result = subprocess.run(
                [godot, "--headless", "--path", str(project), "--script", "res://test_runner.gd"],
                capture_output=True,
                text=True,
                timeout=120,
            )
            self.assertEqual(
                test_result.returncode,
                0,
                test_result.stdout + test_result.stderr,
            )
            self.assertIn("PASS: 72 sequential distraction swipes", test_result.stdout)


if __name__ == "__main__":
    unittest.main()
