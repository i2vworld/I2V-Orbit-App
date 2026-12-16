# Build and Verification Report

Date: 2026-12-14

## Mobile

| Check | Result |
|---|---|
| TypeScript (`npx tsc --noEmit`) | passed |
| Expo config (`npx expo config --type public`) | passed |
| Web export | passed |
| Android Hermes export | passed |
| 738 x 1600 browser capture | passed |

Exports were run sequentially with `NODE_OPTIONS=--max-old-space-size=4096`.
An initial attempt to run web and Android exports simultaneously exhausted the
Node process memory; the sequential reruns completed successfully.

## New Mobile Dependencies

```text
expo-linear-gradient
expo-navigation-bar
```

These are used for the reference gradient Add activity button and Android
navigation-bar styling.

## Backend

No backend source file was changed in this correction.

Latest backend suite result remains:

```text
171 tests, 0 failures, 0 errors
```

Local API smoke checks passed for login, permissions, attendance, leaves and
feature denial (403) responses.

## Android Configuration

`app.json` now declares:

```text
androidStatusBar: white background, dark content
androidNavigationBar: #323232 background, light content
android.edgeToEdgeEnabled: true
```

`App.tsx` mounts `NavigationBar` with the dark style.

## Native Device Limitation

No physical Android device, adb or emulator is available in this environment.
The native system status/navigation bars could not be captured directly.
RN Web verification is used for the 738 x 1600 screenshots.