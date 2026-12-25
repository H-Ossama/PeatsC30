# Contributing

PeatsC30 focuses on SOUNDPEATS C30 earbuds. Changes to the Android dashboard, controls, widgets and Windows tray controller are welcome.

## Development

Build the Android app from `android` with `./gradlew :app:assembleDebug :app:testDebugUnitTest` (use `gradlew.bat` on Windows). The native Windows controller lives in `desktop/c30-native`.

C30 artwork used by the app is in `android/app/src/main/res/drawable-nodpi`. The local originals and preparation script are described in [assets/c30/README.md](assets/c30/README.md).

For changes to device behavior, include the observed firmware and a reproducible test where possible. Avoid posting personal Bluetooth addresses or unredacted reports.

## Attribution

See [upstream credits](docs/UPSTREAM_CREDITS.md) and [LICENSE](LICENSE) for the project's licensing and attribution.
