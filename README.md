# PeatsC30

A companion app for **SOUNDPEATS C30** earbuds on Android and Windows.

PeatsC30 builds on [PairFree](https://github.com/Omega-Destroyer/PairFree), an open-source earbud controller. This project focuses on the C30 experience, with a redesigned Android interface and a native Windows tray controller.

## Features

- View left, right and case battery levels.
- Switch noise control modes and adjust available ANC scenes.
- Use EQ presets and create a custom 9-band EQ.
- Manage touch controls, game mode, multipoint and LDAC where supported.
- Access a connection popup and configurable Windows shortcuts.

Available controls depend on the earbuds and firmware.

## Android

The Android app uses Kotlin and Jetpack Compose. Pair your C30 in Android Bluetooth settings, then open the app and grant the Bluetooth permissions it requests.

To build a debug APK from the repository root on Windows:

```powershell
Set-Location android
.\gradlew.bat :app:assembleDebug
```

The app requires Android 12 or newer. Android builds require the Android SDK and a compatible JDK.

## Windows

The native Win32 controller lives in [desktop/c30-native](desktop/c30-native/README.md). It can run in the system tray and show a popup when the earbuds connect.

With Visual Studio Build Tools (C++ workload) and a Windows SDK installed, run:

```powershell
Set-Location desktop/c30-native
.\build.bat
```

The executable is written to `build/PeatsC30.exe` in that directory. Pair the earbuds with Windows first. Close the phone companion app if it is holding the C30 control connection.

## Project layout

| Path | Contents |
| --- | --- |
| `android/app` | Android screens and platform integration |
| `android/core` | Shared application logic |
| `android/protocol` | Earbud protocol implementations |
| `desktop/c30-native` | Native Windows C30 controller |
| `docs` | Project documentation |

## Upstream attribution

PeatsC30 retains the history and GPL licensing of PairFree by Omega-Destroyer and its contributors. The inherited project includes support for other brands and platforms. See [CONTRIBUTORS.md](CONTRIBUTORS.md) and the upstream credits below. SOUNDPEATS does not endorse this independent project.

## Credits

- [LibreBuds](https://github.com/librebuds/librebuds), [HuaweiPods](https://github.com/Nshpiter/HuaweiPods) (both GPL-3.0-or-later) and
  [OpenFreebuds](https://github.com/melianmiko/OpenFreebuds) by MelianMiko (GPL-3.0; facts only): the settings of the newer Huawei earbuds.
- [OpenSCQ30](https://github.com/Oppzippy/OpenSCQ30) by Kyle Scheuing (GPL-3.0-or-later): the
  Soundcore protocol, model list and per-model features that PairFree's Soundcore support is
  ported from. Code ported from it says so where it is.
- [FFmpeg](https://ffmpeg.org) (LGPL-2.1-or-later), whose SBC encoder (from BlueZ's SBC codec) PairFree's
  mono SBC encoder for the Soundcore Sleep A30's sounds is ported from (`SbcEncoder.kt`).
- [GalaxyBudsClient](https://github.com/timschneeb/GalaxyBudsClient) by Tim Schneeberger (GPLv3):
  the Galaxy Buds protocol, model list, per-model features and state layouts that PairFree's
  Samsung support is ported from. Code ported from it says so where it is.
- [Gadgetbridge](https://codeberg.org/Freeyourgadget/Gadgetbridge) (AGPL-3.0): its Sony support,
  used with real headphones, confirms the Sony messages PairFree reads from Sony's app, and its
  notes give the Sony model names and table sets. Facts only; none of its code is in PairFree.
- [bosectl](https://github.com/aaronsb/bosectl) by aaronsb (MIT): what works on Bose headphones
  without Bose's cloud, the payload layouts and real replies from seven Bose models, which PairFree's
  Bose support checks against Bose's own app.
- [JblTray](https://github.com/emperorbug46/JblTray) by emperorbug46 (MIT): the noise control,
  battery and feature frames it recorded from a JBL Tune Flex 2, and that its Bluetooth LE side
  answers on the classic address, which PairFree's JBL support checks against JBL's own app.
- [JBL-Headphones-App](https://github.com/FajkPes/JBL-Headphones-App) by FajkPes: the replies it
  recorded from a JBL Tune 720BT. Facts only; it has no licence, and none of its code is in PairFree.
- [LibrePods](https://github.com/kavishdevar/librepods) by LibrePods contributors (GPL-3.0-or-later):
  Apple's accessory protocol, the AirPods models and how to open their channel on Android, which
  PairFree's AirPods support is ported from. Code ported from it says so where it is.
- [MagicPodsCore](https://github.com/steam3d/MagicPodsCore) by Aleksandr Maslov and Andrei Litvintsev
  (GPL-3.0): the AirPods setting values it confirms, and the Beats and AirPods Max models. Facts only;
  none of its code is in PairFree.
- [nada](https://github.com/chukfinley/nada) by chukfinley and [nadamas](https://github.com/ezvk/nadamas)
  by ezvk, a fork of [something-x](https://github.com/SoaOaoS/something-x) by SoaOaoS (all MIT): the
  Nothing and CMF protocol as they read it from Nothing X and tried it on real earbuds, which PairFree's
  Nothing support checks against Nothing X itself.
- [pbpctrl](https://github.com/qzed/pbpctrl) by Maximilian Luz (MIT or Apache-2.0): the Pixel Buds Pro's
  Maestro service, its framing and channels, as used with a Pixel Buds Pro. PairFree's HDLC framing
  follows its code.
- [OpenControl for Pixel Buds Pro 2](https://github.com/tedsluis/opencontrolpixelbudspro2) by tedsluis
  (AGPL-3.0): what recordings of a Pixel Buds Pro 2 show, such as the EQ write and the RPC ids. Facts
  only; none of its code is in PairFree.
- [OpenQCY-Desktop](https://github.com/GiorgioRafael/OpenQCY-Desktop) by GiorgioRafael (MIT): the
  messages it recorded from a QCY MeloBuds N70, which PairFree's QCY support checks against QCY's own
  app.
- [Quicky](https://github.com/hui1601/Quicky) by hui1601: QCY's product list and the features of each
  model, and its protocol notes. Facts only; it has no licence, and none of its code is in PairFree.
- [IBM Plex](https://github.com/IBM/plex) fonts, and for the Sketchbook look [Fredoka](https://github.com/hafontia/Fredoka-One) and [Nunito](https://github.com/googlefonts/nunito) (all SIL Open Font License 1.1).

## License

GNU General Public License, version 3 or (at your option) any later version
(GPL-3.0-or-later). See `LICENSE`.

The Galaxy Buds code in `android/protocol/src/main/kotlin/io/github/omegadestroyer/pairfree/protocol/samsung/`
is ported from GalaxyBudsClient, which is licensed under version 3 of the GPL only, so those
files are GPL-3.0-only. The app built with them is shared under version 3.

The Linux tarball links to GTK 4, GLib, Cairo, Pango and BlueZ's library, which your system provides; PairFree does not ship them. The AppImage
bundles those libraries, each under its own license.

The Android app uses one library besides AndroidX and Kotlin: [hiddenapibypass](https://github.com/LSPosed/AndroidHiddenApiBypass) by LSPosed (Apache-2.0),
which lets it open the AirPods' Bluetooth channel on phones where Android hides the needed socket (see the note under the
[AirPods and Beats table](docs/devices/apple.md)).
