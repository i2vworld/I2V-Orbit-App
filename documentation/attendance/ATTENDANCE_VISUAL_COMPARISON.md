# Attendance Visual Comparison

Comparison date: 2026-12-11

## Reference Inputs

The supplied files use these actual names in the workspace:

```text
documentation/screenshots/attendence-1.jpeg    (945 x 2048) Not started
documentation/screenshots/attendence2.jpeg     (738 x 1600) Start confirmation
documentation/screenshots/attendence-3.jpeg    (945 x 2048) On duty
```

The task description names them `attendance-not-started.jpeg`,
`attendance-start-confirmation.jpeg` and `attendance-on-duty.jpeg`; the image
content matches the workspace files listed above.

## Implemented Captures

Captured through the React Native Web build of the same Expo components at
393 x 851 dp, deviceScaleFactor 2:

```text
documentation/attendance/captures/01-dashboard-not-started.png
documentation/attendance/captures/02-start-work-confirmation.png
documentation/attendance/captures/03-dashboard-on-duty.png
documentation/attendance/captures/04-dashboard-completed.png
documentation/attendance/captures/05-attendance-history.png
documentation/attendance/captures/06-leaves.png
documentation/attendance/captures/07-permission-hidden.png
```

The 786 x 1702 captures preserve the reference aspect ratio (945:2048). The
Android status bar and native navigation bar are not present in web captures.

## Element Comparison

| Element | Reference | Implementation |
|---|---|---|
| Header background | White, thin separation | White, hairline bottom border |
| Logo | Original I2V lockup | Original `src/assets/images/i2v-logo.png` |
| Cloud control | Grey rounded, upload outline | Grey rounded, Ionicons cloud upload |
| Weather | Blue pill, sun, 31° | Blue pill, sun, configurable 31° |
| Profile | Grey rounded, outline person | Grey rounded, outline person |
| Date card | Rounded, weekday/day/month | Device-local weekday/day/month; no hardcoded date |
| Attendance title | Grey spaced uppercase | Same |
| Not started pill | Grey dot/border/text | Same |
| On duty pill | Green dot/border/text | Same |
| Start work | Red rounded button | Red rounded button, 112 dp |
| End work | Black rounded button | Black rounded button |
| Time panel | Two equal sections, icons, divider | Two equal sections, icons, divider |
| Leaves card | Large white card, calendar-account icon | Large white card, icon at the reference's right-of-centre position |
| Footer | Black; identity and View History | Black; actual username/version and View History |
| Modal | Pale lavender, large rounded, title/message/two buttons | Same structure and copy |
| Modal buttons | White Cancel, black Start work | White Cancel, black confirm, loading state |

## Corrections Made During QC

- Fixed UTF-8 degree-symbol rendering in the weather pill (`31°`, not `31Â°`).
- Fixed the confirmation modal stacking so the title/buttons are not covered by
  the dim backdrop.
- Reduced the modal width/padding/buttons toward the reference proportions.
- Increased card top spacing and tightened card/date/time-panel height.
- Moved the header logo right to the reference margin.
- Moved the Leaves icon/label to the reference right-of-centre position.
- Verified the white/grey/green/red palette against the references.

## Remaining Differences / Limitations

1. **No physical Android screenshot.** This workstation has no Android SDK,
   `adb` executable, emulator, or connected debugging device. Expo Metro and the
   Android Hermes bundle were produced successfully, and the LAN Expo QR is
   available at `documentation/attendance/EXPO_GO_QR.png`, but an actual Expo Go
   device capture could not be made in this environment.
2. Web captures do not include the Android status bar/navigation bar. The
   native status bar remains handled by `expo-status-bar`; the footer sits above
   the device safe-area/navigation inset.
3. On-duty and completed captures use an isolated test fixture account so no
   fake attendance row is written for a real employee. The footer therefore
   shows the fixture username in those captures; the not-started reference-style
   capture uses the real restored `RIslam` account.
4. The weather value is configured, not live; the restored backend has no
   weather provider.
5. The Leaves icon is an available MaterialCommunityIcons calendar-account
   glyph, not a newly redrawn custom asset.
6. The completed state has no supplied reference; it displays the actual
   persisted backend status (`FullDay`/`HalfDay`) and both actual times.

## Verdict

The implemented not-started, start-confirmation and on-duty layouts match the
reference composition, proportions, palette and interaction hierarchy closely.
Physical-device pixel validation remains outstanding solely because no Android
device/debug bridge is available in this environment; this limitation is not
hidden in the test report.
