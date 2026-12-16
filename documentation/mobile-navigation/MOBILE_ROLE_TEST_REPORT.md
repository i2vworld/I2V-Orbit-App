# Mobile Role Test Report

Date: 2026-12-14

## Environment

| Item | Value |
|---|---|
| Backend | `http://localhost:8080` |
| Database | local `AttendanceManagementDB` |
| Mobile | existing Expo project, RN Web verification at 393 x 851 dp |
| Expo Go | `exp://192.168.1.24:8084` |
| Android export | passed (Hermes bundle) |
| Backend tests | 166 tests, 0 failures |
| TypeScript | passed |
| No Azure | confirmed |

## Backend Permission Results

Verified with isolated users:

| Role | Granted count | Relevant feature IDs |
|---|---:|---|
| Admin | 56 | FT0027, FT0033, FT0034, FT0036, FT0038, FT0039, FT0040 |
| Field Officer | 20 | FT0027, FT0033, FT0034, FT0036, FT0038, FT0039, FT0040, FT0099 |
| Head Office | 23 | FT0027, FT0039 |
| CAM | 0 | none |

Feature endpoints:

| Endpoint | Admin | Field Officer | Head Office | CAM |
|---|---:|---:|---:|---:|
| `/api/mobile/dealers` | 200 (66) | 200 (0 scoped) | 403 | 403 |
| `/api/mobile/farmers` | 200 (1,868) | 200 (0 scoped) | 403 | 403 |
| `/api/mobile/attendance/corrections` | 200 | 200 | 403 | 403 |
| `/api/mobile/profile/change-password` | allowed | 200 tested | allowed | 403 |
| Attendance feature | FT0027 | FT0027 | FT0027 | absent |

## Account Switch Test

Four isolated users were used:

```text
Admin -> Field Officer -> Head Office -> CAM
```

Each transition used the drawer Logout confirmation, returned to Login, and
then signed in with the next account. Menu labels were rebuilt from the fresh
permission response.

### Admin menu

```text
ATTENDANCE
  My Attendance
  Attendance Correction
CONTACTS & STAYS
  Dealers
  Farmers
WEATHER
  Weather Details
TOOLS
  Utilities
ACCOUNT
  KYC Link
  Change Password
  Restore Data
  Logout
```

No Tambola.

### Field Officer menu

```text
ATTENDANCE
  My Attendance
  Attendance Correction
CONTACTS & STAYS
  Dealers
  Farmers
WEATHER
  Weather Details
TOOLS
  Utilities
ACCOUNT
  Tambola
  KYC Link
  Change Password
  Restore Data
  Logout
```

### Head Office menu

```text
ATTENDANCE
  My Attendance
WEATHER
  Weather Details
TOOLS
  Utilities
ACCOUNT
  Change Password
  Logout
```

### CAM menu

```text
WEATHER
  Weather Details
TOOLS
  Utilities
ACCOUNT
  Logout
```

No feature item from a previous account remained after switching. Weather and
Utilities are the documented authenticated-only global tools with no FeatureId
in the live catalog.

## Drawer Tests

| Test | Result |
|---|---|
| Open from profile button | pass |
| Right-side slide-in | pass |
| Backdrop dim and tap-outside close | implemented |
| Android back close | implemented via Modal onRequestClose |
| Header shows actual `/auth/me` display name | pass |
| Signed-in badge | pass |
| Section ordering and headings | pass |
| Scroll with fixed header | pass |
| Logout confirmation | pass |
| Logout clears token/session/permissions | pass |
| Account switch without leakage | pass |

## Route Tests

| Menu item | Destination result |
|---|---|
| My Attendance | Attendance History with actual record |
| Attendance Correction | scoped correction list; 0 requests for fixture |
| Dealers | scoped dealer list; empty for fixture |
| Farmers | scoped farmer list; empty for fixture |
| Weather Details | configured weather screen |
| Utilities | API/session/permission diagnostics |
| Tambola | explicit unavailable state |
| KYC Link | explicit no-URL state |
| Change Password | current/new/confirm form |
| Restore Data | server refresh screen |
| Logout | confirmation, then Login |

## Toast Tests

| Test | Result |
|---|---|
| Success after real check-in | pass: `Started work successfully!` |
| Success after real check-out | pass: `Ended work successfully!` |
| Auto-dismiss ~3 seconds | pass |
| Error/network failure | pass: `Unable to start work` + network message |
| No success before backend response | confirmed by code path and error test |
| Toast visual width/bottom | 94% width, above footer |
| Duplicate suppression | implemented (1.2 s same-message window) |

## Cleanup

All QA navigation users and their attendance rows were removed. No `QA_NAV%`
users or attendance rows remain. No real user permissions were changed.

## Limitations

- No Android SDK/adb/emulator/connected device is available, so an actual Expo
  Go device screenshot could not be captured. Expo Android bundling and the LAN
  Metro server/QR are ready.
- Tambola and KYC Link have no usable local backend data/URL and intentionally
  show unavailable states.
- Attendance Correction, Dealers and Farmers are read-only views because the
  restored backend does not expose safe create/update contracts for those
  modules.
