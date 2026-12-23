# C30 dashboard images

The local transparent PNG originals go in this folder.

- `c30_left.png` — left earbud
- `c30_case_open.png` — open charging case
- `c30_right.png` — right earbud

The originals are ignored by Git. To regenerate the tracked Android WebP assets, install Pillow and run `python tools/prepare_c30_art.py` from the repository root. The script crops transparent margins and preserves aspect ratio and transparency.
