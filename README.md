# PeatsC30

A companion app for SOUNDPEATS C30 earbuds on Android and Windows.

## Features

- View left, right and case battery levels.
- Select noise control modes and available ambient settings.
- Use EQ presets and custom equalization.
- Manage supported touch controls, game mode, LDAC and multipoint.
- Open the connection mini window and use the Windows tray controller.

Available controls depend on the earbuds and firmware.

## Android

Pair the earbuds in Android Bluetooth settings, then open the app and grant the requested Bluetooth permissions.

With the Android SDK and a compatible JDK installed, build a debug APK from the repository root.

```powershell
Set-Location android
.\gradlew.bat :app:assembleDebug
```

The Android application ID is `io.github.hossama.peatsc30`. It installs separately from PairFree. Existing PairFree app data remains in PairFree.

The APK is written to `android/app/build/outputs/apk/debug/` relative to the repository root.

## Windows

The native controller is in [desktop/c30-native](desktop/c30-native/README.md). With Visual Studio Build Tools and a Windows SDK installed, run the following from the repository root.

```powershell
Set-Location desktop/c30-native
.uild.bat
```

Pair the earbuds with Windows first. Close the phone companion if it is holding the control connection.

## Project layout

| Path | Contents |
| --- | --- |
| `android/app` | Android interface and platform integration |
| `android/core` | Application logic |
| `android/protocol` | Earbud protocol implementations |
| `desktop/c30-native` | Windows controller |
| `data/looks` | App themes |
| `docs` | Project documentation |

## License and credits

This project incorporates work from PairFree and is distributed under the [GNU GPL version 3](LICENSE). See [upstream credits](docs/UPSTREAM_CREDITS.md) and [contributors](CONTRIBUTORS.md) for attribution. SOUNDPEATS does not endorse this project.
