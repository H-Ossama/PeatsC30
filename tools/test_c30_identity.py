"""Keep the C30 package identity and artwork separate from the upstream app."""
import json
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "android/app"


class C30IdentityTest(unittest.TestCase):
    def test_application_id(self):
        build = (APP / "build.gradle.kts").read_text(encoding="utf-8")
        self.assertIn('applicationId = "io.github.hossama.peatsc30"', build)
        self.assertNotIn('applicationId = "io.github.omegadestroyer.pairfree"', build)

    def test_artwork_index_has_only_fallbacks(self):
        index = json.loads((ROOT / "data/device_art_index.json").read_text(encoding="utf-8"))
        self.assertEqual(index["by_name"], {})
        self.assertEqual(index["by_code"], {})
        drawables = APP / "src/main/res/drawable"
        for pair in index["generic"].values():
            for name in filter(None, pair):
                self.assertTrue((drawables / (name + ".xml")).is_file(), name)

    def test_c30_artwork_exists(self):
        drawables = APP / "src/main/res/drawable-nodpi"
        for name in ("c30_left.webp", "c30_right.webp", "c30_case_open.webp"):
            self.assertTrue((drawables / name).is_file(), name)


if __name__ == "__main__":
    unittest.main()
