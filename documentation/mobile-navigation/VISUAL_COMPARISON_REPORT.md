# Visual Comparison Report

Date: 2026-12-14

## Reference Files

The workspace contains these actual reference files:

```text
documentation/screenshots/attendence-4.jpg  (success toast)
documentation/screenshots/screen1.jpg       (drawer top)
documentation/screenshots/screen2.jpg       (drawer scrolled)
```

The prompt names `.jpeg`/`.webp` variants; those exact names are not present.

## Implemented Captures

```text
documentation/mobile-navigation/captures/01-profile-drawer-top.png
documentation/mobile-navigation/captures/02-profile-drawer-bottom.png
documentation/mobile-navigation/captures/03-attendance-success-toast.png
documentation/mobile-navigation/captures/04-attendance-error-toast.png
documentation/mobile-navigation/captures/05-admin-menu.png
documentation/mobile-navigation/captures/06-head-office-menu.png
documentation/mobile-navigation/captures/07-cam-menu.png
```

Captures use the React Native Web build of the same components at 393 x 851 dp
with deviceScaleFactor 2. The Android status/navigation bars are not included.

## Drawer Comparison

| Element | Reference | Implementation |
|---|---|---|
| Direction | Right to left | Right to left |
| Width | ~82.5% of image | 89% (within requested 88–90%) |
| Backdrop | Dark dim | Black 46% |
| Header | Dark teal gradient | Solid `#133F47` closest local color |
| Logo | White circle with I2V | 88 dp white circle with original asset |
| Display name | TestFO | Actual `/auth/me` display name |
| Signed in | Grey pill | Translucent white pill, no extra dot |
| Section headings | Uppercase grey | Uppercase grey-blue, letter-spaced |
| Rows | Icon tile, label, chevron | 42 dp tile, 60 dp row, chevron |
| Logout | Red text/icon/pale-red tile | Same |
| Header scroll | Fixed | Fixed; menu ScrollView below |
| Bottom | Content scrolls to Logout | Content scrolls to Logout |
| Safe area | Status/nav respected | Header top inset; scroll bottom inset |

The capture `01-profile-drawer-top.png` shows the reference composition; the
capture `02-profile-drawer-bottom.png` shows the Account/Logout area after
scrolling.

## Toast Comparison

| Element | Reference | Implementation |
|---|---|---|
| Background | Black | Black `#000000` |
| Width | ~94–96% | 94% (12 dp margins at 393 dp) |
| Position | Above footer/nav | Above footer, 70 dp bottom offset |
| Corner radius | Rounded | 12 dp |
| Icon | Circular grey check | 30 dp grey circle with check |
| Title | Success | Success, white bold 21 dp |
| Message | Started work successfully! | Exact message |
| Duration | ~3 seconds | 3 seconds |
| Error style | Same visual language | Black toast, pale-red close icon, error title |

The final measured success toast box was `x=12`, `width=369` on a 393 dp
viewport.

## Corrections Made During QC

- Removed the extra green dot from the Signed in badge.
- Reduced the drawer logo circle from an oversized draft to 88 dp.
- Moved drawer close/login state to a testable custom confirmation because
  React Native Web's `Alert` is a no-op.
- Fixed toast horizontal positioning: it was initially left-aligned at x=0;
  now centered with 12 dp margins.
- Moved toast bottom position above the footer.
- Closed the attendance confirmation modal before showing an error toast so
  the toast is not dimmed by the modal overlay.
- Added the account/permission reset so menu captures reflect the current role.

## Remaining Differences / Limitations

1. No physical Android Expo Go screenshot was possible because no Android SDK,
   adb, emulator or connected device is available in this environment.
2. The drawer header uses a solid dark teal rather than a pixel-identical
   gradient.
3. Drawer width is 89%, matching the task's 88–90% direction but slightly wider
   than the reference image's apparent 82.5%.
4. Web captures omit Android system status/navigation bars.
5. Test fixture usernames appear in drawer captures; production uses the actual
   `/auth/me` display name.
6. Tambola/KYC are unavailable local states; no fake records or links are shown.
7. Weather/Utilities are authenticated global tools without FeatureIds; this is
   documented policy, not a role leak.

## Verdict

The drawer composition, typography hierarchy, icons, section grouping, dynamic
RBAC filtering and logout styling closely match the reference. The success and
error toast composition matches the reference visual language and measured
position. Physical-device validation remains outstanding only because no
Android device/debug bridge is available.
