# SoundBeats design

## Direction

The Wearable look uses a near-white canvas, soft gray surfaces, blue selection indicators, and the Android system sans-serif. The C30 artwork overlaps the battery surface. Controls use a shared set of line icons on a 24-unit grid. The reference image informs the hierarchy and rounded surfaces.

## Dashboard

The header opens navigation and settings. The product artwork sits above the device name, connection status, and battery indicators. Noise modes use a connected row of selectable icons. Ambient volume appears when supported and selected. The media surface provides playback controls when Android notification access is available. Sound, touch, and device settings remain accessible below.

## Behavior

- Unknown battery values use a dash.
- Noise controls are disabled while disconnected.
- LDAC and multipoint retain their existing conflict handling.
- The system font scales with Android accessibility settings.
- The Wearable palette includes light and dark variants. Other available looks remain selectable.

## Verification

- Build the Android app and check the dashboard on a connected device.
- Verify noise modes, ambient volume, equalizer, touch controls, and settings with connected C30 earbuds.
