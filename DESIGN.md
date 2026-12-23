# SoundBeats design

## Direction

The C30 Console look uses light gray surfaces, slate accents and clear typography. The dashboard keeps connection status and battery readings above noise control, equalizer, connection settings and media controls. The menu opens from the left. Device settings retain the existing PairFree screens for sound, touch controls and device options.

## Behavior

- Battery values and available controls come from the shared connection state. Unknown values appear as a dash.
- The C30 does not report lid or insertion state in the known replies. The dashboard uses diagram placeholders from `C30MediaAssets` until artwork is supplied.
- Ambient levels use the device's reported choices. LDAC and multipoint are switched off in the required order when enabling the other.
- The optional media card reads active media sessions after the user grants Android notification access. The app does not read notification contents.
- The C30 Console is the default look. The existing appearance and language selectors remain available in app settings.

## Physical verification

- [ ] Check the dashboard, menu and settings at the phone's normal and large font sizes.
- [ ] Connect and verify battery values, ANC, Ambient, Off and Game Mode.
- [ ] Check ambient levels, EQ presets and custom EQ, touch controls and device settings.
- [ ] Check the LDAC and multipoint conflict in both directions.
- [ ] Optionally grant notification access and check track information, play/pause and next.
- [ ] Check reconnect and the persistent notification and popup from earlier phases.
