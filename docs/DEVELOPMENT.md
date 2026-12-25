# Development

## Android

The Android app is in `android/app`, shared connection logic in `android/core`, and protocol implementations in `android/protocol`. The C30 interface is in `C30Console.kt`. Its artwork is exposed through `C30MediaAssets.kt`.

Build and test from `android` with `./gradlew :app:assembleDebug :app:testDebugUnitTest :core:test :protocol:test`. Use `gradlew.bat` on Windows.

## Windows

The C30 native tray controller and its build instructions are in [desktop/c30-native](../desktop/c30-native/README.md).

## Artwork

Tracked C30 images are in `android/app/src/main/res/drawable-nodpi`. Local originals and preparation are described in [assets/c30/README.md](../assets/c30/README.md). Shared screens retain four generic vector fallbacks. Their index is `data/device_art_index.json`.
