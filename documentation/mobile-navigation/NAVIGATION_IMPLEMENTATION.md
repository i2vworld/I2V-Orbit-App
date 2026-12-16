# Navigation Implementation

Date: 2026-12-14

## Overview

The existing Expo/React Native app was extended with:

- a right-side profile drawer;
- a central session/permission provider;
- FeatureId-driven menu rendering;
- reusable success/error notifications;
- functional drawer destinations and backend contracts where the local backend
  supports them.

No second mobile project was created. React Navigation remains the existing
navigation architecture.

## State Flow

```text
AuthProvider
  signIn
    -> /api/auth/mobile/login
    -> /api/auth/me (authoritative identity)
    -> /api/mobile/permissions
    -> session + effectivePermissions
  signOut
    -> generation++
    -> clear token, session, permissions, errors
    -> clear SecureStore
    -> Login
```

The `permissionLoading` state prevents restricted menu items from rendering
before the effective permission response is available.

## Files Added / Changed

| File | Purpose |
|---|---|
| `src/contexts/AuthContext.tsx` | Central session + permissions, generation guard, refresh |
| `src/contexts/ToastContext.tsx` | Reusable success/error notification service |
| `src/components/common/ToastHost.tsx` | Global toast rendering, auto-dismiss |
| `src/components/navigation/ProfileDrawer.tsx` | Right-side drawer, RBAC menu, logout confirmation |
| `src/components/dashboard/ProfileButton.tsx` | Opens drawer |
| `src/screens/dashboard/DashboardScreen.tsx` | Drawer integration and toast calls |
| `src/hooks/useAttendanceDashboard.ts` | Uses central permissions; resets state on account change |
| `src/screens/attendance/CorrectionsScreen.tsx` | Feature-gated correction view |
| `src/screens/directory/DealersScreen.tsx` | Dealer directory |
| `src/screens/directory/FarmersScreen.tsx` | Farmer directory |
| `src/components/directory/DirectoryListScreen.tsx` | Shared directory UI |
| `src/screens/tools/WeatherDetailsScreen.tsx` | Configured weather details |
| `src/screens/tools/UtilitiesScreen.tsx` | Local app/API diagnostics |
| `src/screens/tools/TambolaScreen.tsx` | Honest unavailable state |
| `src/screens/tools/KycLinkScreen.tsx` | Optional configured KYC link |
| `src/screens/account/ChangePasswordScreen.tsx` | Current-password-verified password change |
| `src/screens/account/RestoreDataScreen.tsx` | Server refresh/restore |
| `src/services/api/directoryService.ts` | Dealer/farmer mobile APIs |
| `src/services/api/userService.ts` | Profile + change password |
| `src/types/attendance.types.ts` | Directory/correction/notification types |
| `src/navigation/AppNavigator.tsx` | New stack routes |

## Routes

| Route | Screen | Source |
|---|---|---|
| Home | Dashboard | existing/updated |
| AttendanceHistory | History | existing |
| Leaves | Leaves | existing |
| Corrections | Correction read-only | new |
| Dealers | Dealer directory | new |
| Farmers | Farmer directory | new |
| WeatherDetails | Configured weather | new |
| Utilities | Diagnostics | new |
| Tambola | Unavailable state | new |
| KycLink | Optional external KYC | new |
| ChangePassword | Password change | new |
| RestoreData | Refresh from server | new |

## Backend APIs Added / Used

| API | Purpose |
|---|---|
| `GET /api/mobile/permissions` | Effective FeatureId permissions |
| `GET /api/auth/me` | Authoritative identity |
| `GET /api/mobile/attendance/history` | My Attendance |
| `GET /api/mobile/attendance/today` | Dashboard |
| `GET /api/mobile/attendance/corrections` | Correction view, FT0036 |
| `GET /api/mobile/dealers` | Dealer directory, FT0033 |
| `GET /api/mobile/farmers` | Farmer directory, FT0034 |
| `POST /api/mobile/profile/change-password` | Password change, FT0039 |
| `GET /api/attendance/leaves` | Existing leaves screen |

The dealer/farmer endpoints apply the authenticated user's existing workspace
scope to `CreatedBy`; Admin sees all, managers see their hierarchy scope, and a
Field Officer sees their own records.

## Functional Status

| Menu item | Status |
|---|---|
| My Attendance | Functional actual history |
| Attendance Correction | Functional read-only scoped view |
| Dealers | Functional read-only scoped view |
| Farmers | Functional read-only scoped view |
| Weather Details | Configured display; no live provider |
| Utilities | Functional local diagnostics |
| Tambola | Feature-gated; no local backend |
| KYC Link | Feature-gated; optional configured URL |
| Change Password | Functional real backend update |
| Restore Data | Functional server refresh |
| Logout | Functional, clears session/permissions |

## Networking / Expo

Local backend and Expo were verified at:

```text
Backend:  http://192.168.1.24:8080
Expo Go:  exp://192.168.1.24:8084
QR:       documentation/screenshots/expo-go-qr.png
```

The machine LAN IP has changed during development. If it changes again, update
`EXPO_PUBLIC_API_BASE_URL` in `mobile/groundops-mobile/.env` and restart Expo
with `--clear`.

## Build / Validation

```text
npx tsc --noEmit                     passed
npx expo export --platform web       passed
npx expo export --platform android   passed
Backend Maven suite                  166 tests, 0 failures
```

## Safety

- Local `AttendanceManagementDB` only.
- No Azure.
- No deploy, push or commit.
- No test user/attendance fixtures left behind.
- No production permissions changed.
