# Development

## Android

The Android app is in `android/app`, shared connection logic in `android/core`, and protocol implementations in `android/protocol`. The C30 interface is in `C30Console.kt`. Its artwork is exposed through `C30MediaAssets.kt`.

Build and test from `android` with `./gradlew :app:assembleDebug :app:testDebugUnitTest :core:test :protocol:test`. Use `gradlew.bat` on Windows.

## Windows

The C30 native tray controller and its build instructions are in [desktop/c30-native](../desktop/c30-native/README.md).

## Artwork

Tracked C30 images are in `android/app/src/main/res/drawable-nodpi`. To regenerate them, place local `c30_left.png`, `c30_right.png` and `c30_case_open.png` in `assets/c30/` and run `python tools/prepare_c30_art.py` with Pillow installed. Shared screens retain four generic vector fallbacks. Their index is `data/device_art_index.json`.
