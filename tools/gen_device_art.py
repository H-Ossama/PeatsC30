"""Update the shared fallback artwork index after changing the generic vectors."""
from pathlib import Path
import json

ROOT = Path(__file__).resolve().parents[1]
DRAWABLES = ROOT / "android/app/src/main/res/drawable"
GENERIC = {
    "earbuds": ["device_generic_bud", "device_generic_case"],
    "headphones": ["device_generic_headphones_bud", None],
    "speaker": ["device_generic_speaker_bud", None],
}

if __name__ == "__main__":
    for pair in GENERIC.values():
        for name in filter(None, pair):
            if not (DRAWABLES / (name + ".xml")).is_file():
                raise FileNotFoundError(name)
    index = {"_about": "Generic fallback drawings for shared screens.", "by_name": {}, "by_code": {}, "generic": GENERIC}
    (ROOT / "data/device_art_index.json").write_text(json.dumps(index, indent=2) + "\n", encoding="utf-8")
