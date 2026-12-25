"""Prepare local assets/c30/c30_{left,right,case_open}.png originals for Android. Requires Pillow."""

from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "assets" / "c30"
OUTPUT = ROOT / "android" / "app" / "src" / "main" / "res" / "drawable-nodpi"
NAMES = ("c30_left", "c30_case_open", "c30_right")


def prepare(name: str) -> None:
    with Image.open(SOURCE / f"{name}.png") as source:
        image = source.convert("RGBA")
    # Ignore nearly invisible pixels when finding the subject, retaining a margin.
    bounds = image.getchannel("A").point(lambda a: 255 if a > 4 else 0).getbbox()
    if bounds is None:
        raise ValueError(f"{name} has no visible pixels")
    left, top, right, bottom = bounds
    margin = round(max(right - left, bottom - top) * 0.04)
    image = image.crop((
        max(0, left - margin), max(0, top - margin),
        min(image.width, right + margin), min(image.height, bottom + margin),
    ))
    image.thumbnail((896, 896), Image.Resampling.LANCZOS)
    OUTPUT.mkdir(parents=True, exist_ok=True)
    target = OUTPUT / f"{name}.webp"
    image.save(target, "WEBP", quality=94, method=6)
    print(f"{target.name}: {image.width} × {image.height}, {target.stat().st_size // 1024} KiB")


if __name__ == "__main__":
    for item in NAMES:
        prepare(item)
