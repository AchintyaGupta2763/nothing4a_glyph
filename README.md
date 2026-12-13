# Glyph Equalizer — Nothing Phone (4a)

A music-reactive equalizer for the Nothing Phone (4a)'s Glyph Bar. Splits live audio
into 6 frequency bands and maps them to the Nothing Phone (4a) Glyph Bar's A1-A6 channels.

## Status

**Audio pipeline: complete and functional.**
FFT capture, band-splitting, smoothing, and sensitivity control are all implemented
and don't depend on anything Nothing-specific — this part will work as-is.

**Glyph hardware binding: wired to the official Nothing Glyph SDK.**
`GlyphController.kt` now uses `GlyphManager`, registers `Glyph.DEVICE_25111`, opens a Glyph session, and toggles the Phone (4a) A1-A6 channel indexes from the live FFT levels. The SDK exposes channel on/off frames rather than per-channel analog brightness, so the equalizer maps brightness to active zones and pulse timing.

## Minimal home-screen widget

The app includes a compact 2x2 Android home-screen widget with:

- Start/stop controls for the same foreground service used by the app.
- Six live audio-band meters driven by the service FFT pipeline.
- A status label that reflects whether the visualizer service initialized successfully.
- Monochrome styling intended to fit the Nothing OS home screen.

### Add and use the widget

1. Install and open Glyph Equalizer once.
2. Grant the requested audio permission from the app and enable Glyph access as required by the Nothing SDK.
3. Long-press the home screen, open Widgets, and add **Glyph Equalizer**.
4. Tap **START** to run the service; tap **STOP** to release the Glyph session and turn the Glyph channels off.

The widget does not create its own audio capture session. It controls the app's existing foreground service and displays the service's six FFT levels. Meter updates are throttled to roughly three times per second to reduce home-screen host work. A widget tap opens the app when audio permission has not yet been granted.

The app uses Android's global playback-mix Visualizer approach. Whether a given music app's audio is exposed to that API depends on the device firmware and audio policy, so YouTube Music playback must be verified on the target phone.

## Permissions explained

- **RECORD_AUDIO**: Required by Android's `Visualizer` API even though this app never
  records or stores audio — it only reads playback data from the system audio mix
  (`Visualizer(0)`). This is explained to the user in-app.
- **FOREGROUND_SERVICE / FOREGROUND_SERVICE_MEDIA_PLAYBACK**: Required to keep the
  visualizer running reliably while the screen is off or another app is in the
  foreground.
- **BIND_NOTIFICATION_LISTENER_SERVICE**: Only needed if you extend this to detect
  *which* app is playing via `MediaSessionManager`. Not currently used by the
  `Visualizer(0)` global-mix approach, but declared for future use. This permission
  can't be requested via a runtime dialog — users must enable it manually under
  Settings > Apps > Special access > Notification access.

## Nothing SDK setup

The app expects the official AAR from Nothing's Glyph Developer Kit at:

```
app/libs/glyph-matrix-sdk-2.0.aar
```

Download it from `Nothing-Developer-Programme/Glyph-Developer-Kit` and keep the manifest `NothingKey` meta-data set. Debug builds use `android:value="test"`; on-device debug mode can be enabled with:

```
adb shell settings put global nt_glyph_interface_debug_enable 1
```

## Known limitations

- Glyph must be enabled in system settings (Settings > Glyph Interface) for anything
  to light up, regardless of what this app does.
- The visualizer auto-stops below 15% battery (configurable in
  `GlyphVisualizerService.LOW_BATTERY_CUTOFF_PERCENT`).
- Color is not adjustable — the Glyph Bar's LEDs are white-only by hardware design
  (plus one fixed red status LED), so only brightness/pattern is controllable.
- `captureSize` is set to the device's max supported value; if this proves too
  CPU-heavy on the Snapdragon 7s Gen 4, drop to a mid-range fixed size (e.g. 1024)
  instead of `getCaptureSizeRange()[1]`.

## Project structure

```
app/src/main/java/com/example/glyphequalizer/
  MainActivity.kt            - toggle + sensitivity UI
  GlyphVisualizerService.kt  - foreground service and Visualizer lifecycle
  BandMapper.kt               - FFT -> six-band brightness mapping
  GlyphController.kt          - official Nothing Glyph SDK wrapper
  GlyphWidgetProvider.kt      - home-screen controls and live band meters
app/src/main/res/layout/
  activity_main.xml
  widget_glyph_equalizer.xml
app/src/main/res/drawable/
  widget_glyph_background.xml
  widget_glyph_button.xml
app/src/main/res/xml/
  glyph_equalizer_widget_info.xml
app/src/main/AndroidManifest.xml
app/build.gradle.kts
```
