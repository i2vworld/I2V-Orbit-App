# Attendance Mobile Implementation

Implementation date: 2026-12-11

## Project

The existing Expo project was reused:

```text
D:\i2v\Groundops\mobile\groundops-mobile
Expo SDK 58.1
React Native 0.88
TypeScript strict
React Navigation native stack (existing architecture)
Axios + Expo SecureStore (existing)
```

A second mobile project was not created. Expo Router was not introduced because
the existing app uses React Navigation; the task required following the existing
architecture.

## App Flow

```text
LoginScreen
  -> /api/auth/mobile/login
  -> AuthContext session
  -> DashboardScreen (Home)
       -> permissions: /api/mobile/permissions
       -> attendance: /api/mobile/attendance/today
       -> Start/End confirmation modal
       -> /api/mobile/attendance/check-in or /check-out
       -> Leaves -> LeavesScreen (existing scoped leave API)
       -> View History -> AttendanceHistoryScreen
```

## Files Added

| File | Responsibility |
|---|---|
| `src/types/attendance.types.ts` | Attendance, permission and leave types; FT0027 identity |
| `src/services/api/attendanceService.ts` | Today/check-in/check-out/history/calendar/permissions |
| `src/services/api/leaveService.ts` | Current user's scoped leave rows |
| `src/hooks/useAttendanceDashboard.ts` | Permission gate, initial load, refresh, actions |
| `src/utils/dateTime.ts` | Device-local date card and legacy date display |
| `src/components/dashboard/DashboardHeader.tsx` | Logo/cloud/weather/profile header |
| `src/components/dashboard/CloudSyncButton.tsx` | Reference cloud control |
| `src/components/dashboard/WeatherPill.tsx` | Configurable weather display |
| `src/components/dashboard/ProfileButton.tsx` | Authenticated profile control |
| `src/components/dashboard/LeavesCard.tsx` | Large bottom Leaves card |
| `src/components/dashboard/DashboardFooter.tsx` | Username/version and View History |
| `src/components/attendance/AttendanceDateCard.tsx` | FRI / 11 / DEC device date card |
| `src/components/attendance/AttendanceStatus.tsx` | Not started / On duty / completed pill |
| `src/components/attendance/AttendanceActionButton.tsx` | Red Start work / black End work |
| `src/components/attendance/AttendanceTimePanel.tsx` | Started/Ended at, icons, divider |
| `src/components/attendance/AttendanceCard.tsx` | Reference attendance card |
| `src/components/attendance/AttendanceConfirmationModal.tsx` | Start/End confirmation modal |
| `src/screens/dashboard/DashboardScreen.tsx` | Dashboard composition and actions |
| `src/screens/attendance/AttendanceHistoryScreen.tsx` | Actual current-user history |
| `src/screens/attendance/LeavesScreen.tsx` | Actual current-user leave rows |
| `src/navigation/AppNavigator.tsx` | Added History and Leaves stack routes |

`src/screens/app/HomeScreen.tsx` remains in the repository but is no longer the
initial route.

## Dashboard Design

- White header with actual `src/assets/images/i2v-logo.png`.
- Cloud upload control in a light rounded container.
- Blue weather pill with sun icon and configured temperature.
- Outlined profile control in a light rounded container.
- Light grey workspace background.
- Date card always uses the device-local current date.
- Attendance title, status pill and reference action button.
- Rounded Started At / Ended At panel with icons and vertical divider.
- Large whitespace before the Leaves card.
- Leaves card with calendar-account icon and label.
- Black footer with `<username> - 2.1.4` and View History.

The component styling uses dp-style sizes and flex layout; the verified web
render at 393x851 has the same aspect ratio as the 945x2048 reference.

## State and Actions

- `not_started`: grey pill, red Start work.
- `on_duty`: green pill, actual started time, black End work.
- `completed`: backend status label, actual start/end, no action button.
- Start/End actions open a confirmation modal.
- Cancel closes without an API call.
- Confirm disables buttons, shows a spinner, calls the real endpoint, and updates
  only after the response.
- Server conflict/errors are displayed in the modal.
- Duplicate taps are blocked by local submitting state and by the backend
  transaction/app lock.

## Permission Behaviour

The app checks `/api/mobile/permissions` and looks for the FeatureId
`FT0027`. If it is absent, the attendance card/actions are not displayed. The
backend independently rejects attendance API calls with 403.

## Weather and Cloud

- Weather has no provider in the restored backend. `WeatherPill` reads a
  configurable design-time value:
  `EXPO_PUBLIC_WEATHER_TEMPERATURE_C` (default 31°).
  It is not represented as live data.
- The restored backend has no upload/sync endpoint. The cloud control displays an
  explicit "Cloud upload unavailable" message and does not fake a successful
  upload.
- The profile control shows the authenticated session and offers sign out.

## Leaves and History

- Leaves uses the existing scoped `GET /api/attendance/leaves?userId=...` API.
  It displays actual rows or an empty state; no leave balances are invented.
- History uses the new `/api/mobile/attendance/history` endpoint and displays
  actual persisted rows.
- Calendar is implemented in the backend contract for future UI use.

## Networking

`.env` for physical Android:

```text
EXPO_PUBLIC_API_BASE_URL=http://192.168.1.24:8080/api
EXPO_PUBLIC_API_TIMEOUT_MS=20000
```

The backend local profile binds `server.address=0.0.0.0` on port 8080. The LAN
host `192.168.1.24:8080` was reachable during verification. Do not use
`localhost` from a physical Android device.

Expo development server in this session:

```text
http://192.168.1.24:8084
exp://192.168.1.24:8084
QR: documentation/attendance/EXPO_GO_QR.png
```

## Build Verification

- `npx tsc --noEmit`: passed.
- `npx expo export --platform web`: passed.
- `npx expo export --platform android`: passed (Hermes bundle generated).
- Expo Metro server started on port 8084 for Expo Go/LAN access.
- No new native module was added; Expo Go compatibility is preserved.

## Scope / Safety

- Local profile only.
- No Azure connection.
- No deploy, push or commit.
- No database recreation or truncation.
- Test users and attendance fixtures were removed after verification.
