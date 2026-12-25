# SoundBeats C30

An independent Android and Windows companion for SOUNDPEATS C30 earbuds.

## Features

- View left, right and case battery levels.
- Change noise control modes and available ambient settings.
- Select EQ presets or adjust a custom equalizer.
- Manage supported touch controls, game mode, LDAC and multipoint.
- Use the Android connection popup or Windows tray controller.

Available controls depend on the earbuds and firmware.

## Screenshots

### Android

| Home | Mini window | Usage statistics |
| --- | --- | --- |
| <img src="docs/screenshots/soundbeats-android-home.png" alt="Android home" width="220"> | <img src="docs/screenshots/soundbeats-android-mini-window.png" alt="Android mini window preview" width="220"> | <img src="docs/screenshots/soundbeats-android-usage.png" alt="Android usage statistics" width="220"> |

### Windows

| Home | Sound |
| --- | --- |
| <img src="docs/screenshots/soundbeats-windows-home.png" alt="Windows home" width="260"> | <img src="docs/screenshots/soundbeats-windows-sound.png" alt="Windows sound" width="260"> |
## Android

Pair the C30 in Android Bluetooth settings, open SoundBeats C30 and grant the requested Bluetooth permissions.

To build a debug APK with the Android SDK and a compatible JDK installed, run from the repository root.

```powershell
Set-Location android
.\gradlew.bat :app:assembleDebug
```

The named APK is in `android/app/build/outputs/apk/debug/`. The application ID is `io.github.hossama.peatsc30`.

For a GitHub release, run `.\gradlew.bat :app:assembleRelease` from `android` with the release signing properties configured. The APK is written to `android/app/build/outputs/apk/release/`. Without a configured release key, Gradle produces an unsigned APK.

The Android app checks [GitHub releases](https://github.com/H-Ossama/PeatsC30/releases) when opened or resumed, at most once every 24 hours. Published releases with an APK and a version tag such as `v0.6.8-beta` can appear as an update on the dashboard. The update button opens the release page.

## Windows

Pair the C30 with Windows. Close the phone companion if it is holding the earbuds' control connection.

Install Visual Studio Build Tools with the C++ workload and a Windows SDK. From the repository root, run

```powershell
Set-Location desktop/c30-native
.\build.bat
.\build\SoundBeatsC30.exe
```

The controller runs in the notification area when its window is closed. See the [Windows guide](desktop/c30-native/README.md) for shortcuts and controls.

## Project layout

| Path | Contents |
| --- | --- |
| `android/app` | Android interface and platform integration |
| `android/core` | Shared application logic |
| `android/protocol` | Earbud protocol implementations |
| `desktop/c30-native` | Native Windows controller |
| `data/looks` | App themes |

## License and credits

SoundBeats C30 was built using [PairFree](https://github.com/Omega-Destroyer/PairFree) by Omega-Destroyer and contributors as a base. The project is distributed under the [GNU GPL version 3](LICENSE). See [upstream credits](docs/UPSTREAM_CREDITS.md) for attribution.

SOUNDPEATS does not endorse this independent project.
