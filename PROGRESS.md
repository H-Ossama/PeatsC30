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

## Phase 2 — Connected-device service

### Implementation

- `StatusService` holds the existing SPP connection through the shared hub. Its foreground service type is `connectedDevice`.
- The existing SOUNDPEATS conversation supplies the initial reads. The service requests telemetry on connection and after user commands, and every 90 seconds while the screen is interactive and the channel is connected. Screen-off and disconnect cancel the periodic loop. Explicit commands can still request a one-time refresh.
- `C30Repository.uiState` exposes `StateFlow<BudsUiState>`. The known C30 replies lack lid, insertion and ambient-volume data, so connected visual state is `UNKNOWN` and ambient volume is null. Disconnected uses `CLOSED` as a display fallback. Codec is reported when available. The notification can show LDAC enabled when the active codec is unavailable.
- Switching to Ambient through the shared connection dispatches media pause down/up events. Playback response depends on the active media session.
- The notification body opens the main activity with the placeholder `OPEN_C30_PANEL` action for future work.

### Notification channel

Channel `c30_connection` uses low importance, no badge, and a silent ongoing notification. The custom expanded view offers ANC, Ambient, Off and Reconnect. The notification requests public visibility. Android and the user’s lock-screen settings determine what is displayed. Notification permission is required for normal drawer visibility on Android 13 and later.

### Verification

`assembleDebug`, `:protocol:test` and `:app:testDebugUnitTest` passed. State-mapping tests cover reported values, unknown fields and disconnect clearing. Hardware and One UI behavior remain unverified.

### Manual S24 Ultra checklist

- [ ] Set the app’s Battery setting to **Unrestricted**.
- [ ] Grant Bluetooth and notification permissions, connect the C30 and confirm L / Case / R readings.
- [ ] Check the expanded notification’s ANC, Ambient, Off and Reconnect actions.
- [ ] Play media and verify Ambient pauses it from both the notification and app controls.
- [ ] Check the lock screen with public notifications enabled and tap the notification body.
- [ ] Turn the screen off and on, then disconnect and reconnect. Verify the notification and telemetry recover.

## Phase 3 — Companion presence and popup

- The Device screen offers C30 association through Android's confirmation dialog and a link to Display over other apps settings.
- The companion service observes the associated address and starts the connected-device service when it appears. Bluetooth ACL broadcasts are matched to the paired C30. Android controls background start eligibility.
- With overlay permission, the foreground service displays a bottom card on connection and on notification tap. It dismisses after 4.5 seconds or an outside touch. The card uses the C30 placeholder and shared controls.
- Without overlay permission, tapping the notification opens the transparent dialog activity. Android may prevent an automatic activity launch from the background, so the notification remains available for manual opening.
- The popup cannot determine lid state from the known C30 replies. It appears on connection, not on a confirmed lid-open event.

### Verification

`assembleDebug` passed. The merged manifest was checked for the companion service, overlay and presence permissions, and the connected-device service type.

### Manual S24 Ultra checklist

- [ ] Set Battery to **Unrestricted**, grant Nearby devices and notifications, and associate the C30 in Device settings.
- [ ] Allow Display over other apps. Connect the C30 and confirm the card appears over another app.
- [ ] Tap outside and check the 4.5-second dismissal. Test all four controls.
- [ ] Tap the persistent notification and confirm the same card opens.
- [ ] Lock and unlock the phone, reconnect the earbuds, and check the popup and notification.
- [ ] Revoke overlay permission and confirm the notification opens the dialog fallback.

## C30 Console redesign

- Added a single dashboard with a left navigation drawer, settings, battery diagrams, noise controls, EQ presets, connection toggles and optional media controls.
- Sound, touch and device options remain available through the existing PairFree control screens. The C30 Console appearance is available in the look picker and is the default for new installations.
- Optional media access opens Android's notification-access settings. Only active media session metadata and transport controls are used.
- Known C30 replies do not include lid or insertion state. Battery and ambient levels use reported values only.

### Verification and S24 Ultra checklist

`assembleDebug`, `:app:testDebugUnitTest`, `:protocol:test` and `:app:lintDebug` passed. Lint reports missing translations for the new English strings and existing upstream warnings. The merged manifest contains no internet, microphone or background-location permission. The debug APK was installed on the connected S24 Ultra. Physical UI and hardware verification remain pending.

- [ ] Check the dashboard and drawer with normal and large font sizes.
- [ ] Verify noise modes, game mode, ambient levels, EQ and touch controls on the C30.
- [ ] Verify LDAC and multipoint in both directions, including the phone's codec setting.
- [ ] Optionally enable media access and check track information and playback buttons.
- [ ] Check reconnection, notification actions and the popup with Battery set to **Unrestricted**.

## C30 artwork

- Optimized the supplied transparent PNGs into 896-pixel WebP assets. The three packaged files total approximately 190 KiB.
- The dashboard, device screens and popup share the artwork registry. The original PNGs remain local and are ignored by Git.
- Check artwork sharpness, sizing and transparency on the S24 Ultra dashboard and popup.

## C30 reference redesign

- Centered the header and aligned the artwork, noise controls, EQ graph, multipoint switch and media bar with the supplied reference.
- Added consistent line icons, compact card spacing, a system sans-serif default and matching popup styling.
- Ambient levels remain tied to reported device values.
- `assembleDebug`, app and protocol unit tests, and `:app:lintDebug` passed. Lint still emits upstream translation warnings and a translation quick-fix diagnostic.
- The debug build was installed on the connected S24 Ultra.
- [ ] Check the new layout, font sizing, media bar and popup on the S24 Ultra.

## Telemetry queue crash fix

- Repeated S24 Ultra crashes showed `ConcurrentModificationException` in `Conversation.send` during telemetry polling.
- The enqueue loop now uses a separate snapshot from the pending list. Queue claims, replacements and cancellation share a lock.
- Added regression tests for inline consumer resumption and concurrent replacements. The full protocol suite, app unit tests and debug build passed.
- The fixed debug build was installed on the S24 Ultra. Check extended use and reconnection on the phone.
