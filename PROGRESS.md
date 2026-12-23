# SoundBeats progress

## Phase 1 — C30 baseline

The workspace was initially empty. The public PairFree upstream was cloned to establish the baseline and is retained as `upstream`. The supplied private repository URL, `https://github.com/H-Ossama/PeatsC30.git`, is configured as `origin`. Git could reach it and reported no branches. GitHub visibility could not be independently confirmed through the public API.

### Architecture

Paths below are relative to the repository root.

| Area | Files and role |
| --- | --- |
| Bluetooth | `android/app/src/main/kotlin/io/github/omegadestroyer/pairfree/bluetooth/SppLink.kt` owns the RFCOMM socket and I/O. `android/core/src/main/kotlin/io/github/omegadestroyer/pairfree/bluetooth/EarbudsConnection.kt` owns connection state, retry delays and reconnection. |
| C30 driver | `android/core/src/main/kotlin/io/github/omegadestroyer/pairfree/brands/Soundpeats.kt` connects the existing driver to the shared state. |
| Protocol | `android/protocol/src/main/kotlin/io/github/omegadestroyer/pairfree/protocol/` contains `SoundpeatsTalk.kt`, `Frame.kt`, `Replies.kt`, `EarbudState.kt`, `SoundpeatsSettings.kt` and EQ support. The existing packet parser remains unchanged. |
| State and UI | `PairFreeApplication.kt` provides the hub and filters bonded devices through `C30DeviceSelection.kt`. `AppViewModel.kt` exposes UI flows. `ui/PairFreeApp.kt` and `ui/ConnectedScreen.kt` host the existing Compose screens. `ui/C30MediaAssets.kt` holds placeholder artwork and reserved asset names. Other upstream protocol implementations remain in source. |
| Background | `status/StatusService.kt` and `ConnectionReceiver` manage the connected-device notification and connection events. |

### C30 telemetry baseline

Evidence comes from `data/soundpeats/reports/S22_0.7.5.txt`, the associated recordings and `docs/soundpeats/PROTOCOL.md`. These are upstream observations. Physical verification is pending.

| Field | GET | Recorded result |
| --- | --- | --- |
| Firmware | `0309` | `S22_20251209_v0.7.5`, printable text without a leading status byte |
| Left / right / case battery | `0306` / `0307` / `0323` | Separate percentages, all 100 in the report |
| ANC / ambient / off | `0310` | Mode value; ANC levels `0324` also answer |
| Ambient volume | `034C` | Transparency level did not answer; no confirmed ambient-volume control |
| Environment adaptive | `0364` | Switch answered |
| Game / multipoint / LDAC | `030E` / `0314` / `0338` | Switches answered |
| Touch | `0312` / `03AA` | Disable switch and gesture/action pairs; C30 pairs start at byte zero |
| EQ | `0E02` write | Nine-band writes, classic-band merge and master gain −4.5 dB in the upstream recording |
| Other | `0319`, `0321`, `0327`, `0350`, `034A`, `034B` | Prompt volume, language, movie mode, drainage and find responses |

No per-bud charging or in-case bits are exposed by the parsed C30 replies. In-ear detection (`030C`) and transparency level did not answer in the recording. Battery percentages alone cannot establish lid or insertion state. Do not infer these flags from the percentages.

### Manifest

The app manifest declares Bluetooth connect and scan, foreground service and connected-device service, and notifications. Scan is retained for upstream functionality. The playback service was removed from the manifest. The app manifest contains no internet, microphone or background-location permission declaration. Verify the merged manifest during the build.

### Verification

`assembleDebug`, `:protocol:test` and `:app:testDebugUnitTest` passed on Windows with `ANDROID_HOME` set to the installed SDK. The protocol suite ran 1,436 tests. The merged debug manifest was inspected and contains no internet, microphone or background-location permission. Both foreground services declare `connectedDevice`.

The first full test run exposed a Windows encoding issue in generated brand tables. The shared generator now reads its JSON as UTF-8, and the full suite passed on retry. Upstream Gradle deprecation warnings remain.

No screenshots or emulator tests were run. C30 firmware and hardware behavior still require the manual checks below.

### Manual S24 Ultra checklist

- [ ] Pair the C30 in Android Bluetooth settings and grant the app Bluetooth permission.
- [ ] Confirm only the C30 appears for connection, including when other audio devices are paired.
- [ ] Connect and check left, right and case percentages and firmware against the earbuds.
- [ ] Check ANC, ambient and off, game mode, touch mapping, EQ and LDAC/multipoint behavior.
- [ ] Disconnect and reconnect the earbuds; verify the app recovers and the notification behaves as expected.
- [ ] Confirm no microphone or background-location prompt appears.
