# Profile Drawer Design

Implementation date: 2026-12-14

## Reference Inputs

The workspace reference files are:

```text
documentation/screenshots/screen1.jpg      (drawer top)
documentation/screenshots/screen2.jpg      (drawer scrolled/bottom)
documentation/screenshots/attendence-4.jpg (success toast)
```

The prompt also refers to `profile-drawer-top.jpeg`, `profile-drawer-bottom.jpeg`,
`attendance-success-toast.jpeg` and webp variants; those names are not present in
the workspace. The three files above are the authoritative visual references
available locally.

Implemented captures:

```text
documentation/mobile-navigation/captures/01-profile-drawer-top.png
documentation/mobile-navigation/captures/02-profile-drawer-bottom.png
documentation/mobile-navigation/captures/03-attendance-success-toast.png
documentation/mobile-navigation/captures/04-attendance-error-toast.png
documentation/mobile-navigation/captures/05-admin-menu.png
documentation/mobile-navigation/captures/06-head-office-menu.png
documentation/mobile-navigation/captures/07-cam-menu.png
```

## Drawer Structure

The profile button in the dashboard header opens a right-side drawer.

| Property | Implementation |
|---|---|
| Direction | Right to left |
| Width | 89% of screen, capped at 430 dp |
| Backdrop | Black at 46% opacity |
| Open animation | 250 ms translate + backdrop fade |
| Close animation | 220 ms slide out |
| Shape | Rounded top-left/bottom-left 24 dp |
| Height | Full screen, including status-bar area |
| Header | Fixed dark teal header |
| Menu | ScrollView below fixed header |
| Safe area | Top inset in header; bottom inset in scroll content |
| Back button | Android Modal `onRequestClose` |
| Outside tap | Closes the drawer |
| Logout | Confirmation card, then session clear |

## Header

| Item | Implementation |
|---|---|
| Background | `#133F47` dark teal (closest local solid to reference gradient) |
| Logo container | White circle, 88 dp, 5 dp light border |
| Logo | Original `src/assets/images/i2v-logo.png`, 55 x 43 dp contain |
| Display name | `session.displayName` from authenticated profile |
| Identity source | `GET /api/auth/me` after login and on restore |
| Status | `Signed in` pill with translucent white background |
| Alignment | Center |

The header is not hardcoded to TestFO, RIslam or Admin. TestFO appears only in
the test captures because that is the isolated test account used for the visual
run.

## Menu Sections

| Section | Items |
|---|---|
| ATTENDANCE | My Attendance, Attendance Correction |
| CONTACTS & STAYS | Dealers, Farmers |
| WEATHER | Weather Details |
| TOOLS | Utilities |
| ACCOUNT | Tambola, KYC Link, Change Password, Restore Data, Logout |

Section labels are uppercase, grey-blue, letter-spaced, and separated by thin
horizontal dividers.

Each row uses:

- 42 x 42 dp light-grey icon container;
- dark menu label;
- right chevron;
- 60 dp row height;
- 14 dp icon-to-label gap;
- white background.

Logout uses red text, a pale-red icon container, red logout icon and the same
chevron alignment.

## Scroll Behaviour

The dark header stays fixed. Only the section menu scrolls. The Account section
and Logout are reachable by scrolling, matching `screen2.jpg`. Bottom padding
includes the Android safe-area inset.

## Dynamic Permission Rendering

The drawer is not a static menu. It derives items from the authenticated user's
effective permissions returned by `GET /api/mobile/permissions`:

- Feature items render only when the exact FeatureId is present and granted.
- Loading permissions shows a loader and no restricted menu items.
- A permission error shows the error, Retry and Logout.
- Logout remains available in loading/error states.
- Global tools without a dedicated FeatureId are documented separately in
  `RBAC_MENU_MAPPING.md`.

## Logout

Logout opens an in-app confirmation card:

```text
Logout
Are you sure you want to logout?
Cancel / Logout
```

Confirming calls `signOut()`, which clears the token, session, permissions,
permission error and SecureStore session. The navigation stack returns to Login.

A custom confirmation was used instead of `Alert` because React Native Web's
Alert implementation is a no-op; the custom card works on both web verification
and native Android.

## Accessibility / Device Handling

- Menu rows have button roles and labels.
- Drawer closes with Android back via `onRequestClose`.
- Backdrop is a full-screen accessible close button.
- Menu uses `allowFontScaling={false}` for the reference layout; system safe
  areas are respected.
- Content scrolls rather than clipping on shorter devices.

## Visual Differences From Reference

- The reference header has a subtle gradient; the implementation uses the
  closest solid dark teal.
- Drawer width is 89% (within the requested 88–90%); the reference image appears
  slightly narrower.
- Native Android status/navigation bars are not present in the web captures.
- Test capture names are fixture accounts; actual login names are dynamic.
