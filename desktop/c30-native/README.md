# Peats C30 for Windows

A small native Win32 controller for **SOUNDPEATS C30** earbuds. It lives in the tray, shows a phone-style popup when the earbuds connect, and opens a compact control window for the features the C30 exposes over its Bluetooth SPP channel.

It is written in plain C++20 with the Win32 and GDI+ APIs, links the C runtime statically, and ships as a single executable (about 0.55 MB). No installer, no background services, no telemetry.

## Features

- **Connection popup** – appears in the bottom-right corner when Windows reports the C30 connected (also on launch if they are already connected). Shows Left / Right / Case battery with rings, live connection state, Off / Ambient / ANC tiles, and a Reconnect button while offline.
- **Global shortcuts** – `Ctrl+1` opens the control window and `Ctrl+0` shows the connection popup, even when the app is only running in the tray. Both shortcuts can be changed or disabled from **Device → Global shortcuts**.
- **Home** – battery card, noise control (Off / Ambient / ANC + scene chips for ANC), quick toggles for game mode, multipoint and LDAC, connection shortcut.
- **Sound** – EQ presets and a 9-band custom EQ, environment-adaptive noise control, movie mode, water drain, voice prompt volume.
- **Controls** – disable touch controls, remap the eight touch gestures (custom keys), reset them to defaults.
- **Device** – connection details, reconnect / open Windows Bluetooth settings, popup-on-connect and start-with-Windows switches, popup preview, find left / right earbud.
- Rows for features the earbuds do not answer are hidden, because the C30 ignores unsupported reads and writes.

## Requirements

- Windows 10 or 11 (x64).
- SOUNDPEATS C30 paired with Windows.
- The earbuds must not be held by the phone's companion app while using this app; the C30 control channel is single-connection. Close the phone app or disconnect it if the control channel reports busy.

## Build

Install Visual Studio Build Tools with the C++ workload and a Windows SDK, then from this folder:

```bat
build.bat
```

The script calls `vcvars64.bat`, compiles with `cl /std:c++20 /O2 /MT /W4`, embeds the icon and artwork with `rc`, and writes `build\SoundBeatsC30.exe`. Adjust the `VCVARS` path at the top of `build.bat` if your Build Tools live elsewhere.

To regenerate the artwork and EQ tables from the repository's web assets:

```bat
python tools\generate.py
```

## Running

- Start `SoundBeatsC30.exe` to open the control window.
- Start it with `--tray` to stay in the notification area only (used by autostart).
- Starting a second instance brings the existing window to the front.
- Closing the window hides it to the tray; **Exit** in the tray menu quits.
- Tray left-click / double-click opens the controls; right-click opens the menu (Open, Show popup, popup on connect, Start with Windows, Exit).
- To change a shortcut, open **Device → Global shortcuts**, click the shortcut pill, then press the new combination (hold `Ctrl`, `Alt` or `Win`, or use a function key). `Backspace` clears it, `Esc` cancels. If a combination is already used by another app, the row says so in red.

Settings and saved EQ live in `%APPDATA%\PeatsC30\settings.ini`:

```ini
[app]
popupOnConnect=1
hotkeyOpen=Ctrl+1
hotkeyPopup=Ctrl+0
[eq]
mode=1
custom1=0
...
custom9=0
```

`mode` is the selected EQ preset index, or `12` for the custom curve. Custom gains are whole-dB offsets (±6 dB) applied on top of the earbuds' base curve. Because the C30 does not report its current EQ, the saved EQ is re-sent after every connection.

"Start with Windows" writes `HKCU\Software\Microsoft\Windows\CurrentVersion\Run\PeatsC30` pointing at the executable with `--tray`.

## Source layout

| File | Purpose |
| --- | --- |
| `src/main.cpp` | Entry point, DPI awareness, single instance, GDI+/engine/UI lifecycle |
| `src/engine.*` | Worker thread: paired-device lookup, non-blocking RFCOMM connect, 50 ms send pacing, reply reassembly, optimistic SET state |
| `src/protocol.*` | SPP framing (`FF 04 00 len 00 0A cmd payload`), GET/SET probes, reply decoding, labels, EQ frames |
| `src/eq_data.inc` | Generated preset table and frequency bands |
| `src/settings.*` | INI persistence and Run-key autostart |
| `src/ui.*` | Window plumbing, tray icon/menu, hit testing, input, actions |
| `src/ui_draw.cpp`, `src/ui_draw2.cpp` | Main window rendering (header, tabs, scrollable cards) |
| `src/ui_popup.cpp` | Layered per-pixel-alpha popup window |
| `src/theme.h` | GDI+ palette and drawing helpers |
| `src/app.rc`, `src/resource.h`, `assets/` | Icon and embedded PNG artwork |
| `tools/generate.py` | Builds the PNG assets, `.ico`, and `eq_data.inc` |

## Protocol notes

The app mirrors the C30 support in the Android app in this repository:

- Service: RFCOMM SPP (`00001101-0000-1000-8000-00805F9B34FB`), falling back to channel 1.
- Frame: `FF 04 00 LEN 00 0A CMD PAYLOAD`, with GET commands `03 xx` and SET commands `03 yy`; replies arrive as `83 xx` frames (masked with `0x8000`) and are reassembled by the length byte.
- Battery: `0306`/`0307`/`0323`. ANC mode: `0310`/`0311`. Scenes: `0324`/`0325`. Environment adaptive: `0364`. Game mode: `030E`. Multipoint: `0314`. LDAC: `0338`. Touch disable: `0312`. Custom keys: `03AA`/`03AB` (`{gesture, action}`), reset `03AC`. Prompt volume: `0319`/`0320`. Movie mode: `0327`/`0328`. Water drain: `0350`/`033E`. Find left/right: `034A`/`033A`, `034B`/`033B`.
- SET payloads are a single value byte unless noted above. Optimistic UI updates are followed by a read-back GET after about 2.2 s to pick up what the earbuds actually applied.

