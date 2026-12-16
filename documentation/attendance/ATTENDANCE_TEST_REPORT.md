# Attendance Test Report

Test date: 2026-12-11

## Environment

| Item | Value |
|---|---|
| Backend | local Spring Boot `http://localhost:8080` |
| JDK | `C:\Java\jdk-25.0.1` |
| Database | local `AttendanceManagementDB` |
| Mobile | existing Expo project `mobile/groundops-mobile` |
| Mobile verification | Expo web/React Native Web at 393 x 851 dp, deviceScaleFactor 2 |
| Android bundle | Expo Android Hermes export passed |
| Expo dev server | `http://192.168.1.24:8084` |
| No Azure | confirmed |

## Backend Automated Suite

Command:

```text
mvnw.cmd -q test
```

Final result:

```text
REPORTS=35 TOTAL=166 FAILURES=0 ERRORS=0 SKIPPED=0
```

This includes the existing authentication, RBAC, Admin attendance reporting and
all prior backend suites. The new mobile attendance controller/service compiled
and ran under the local profile.

Android/TypeScript verification:

```text
npx tsc --noEmit                       -> passed
npx expo export --platform web         -> passed
npx expo export --platform android     -> passed
```

## Live Backend Integration Tests

Tests used isolated temporary Head Office and no-permission users. The users and
all attendance rows were removed afterward.

| Test | Result |
|---|---|
| Unauthenticated `/api/mobile/attendance/today` | 401 |
| CAM/no-permission user attendance request | 403 |
| Head Office `GET today` before check-in | 200 `not_started` |
| Head Office (RIslam) old open Sep-2026 row | correctly ignored; `not_started` today |
| `POST check-in` | 200 `on_duty`, server timestamp persisted |
| Duplicate check-in | 409; no second row |
| Concurrent check-ins | one 200, one 409; exactly one row |
| Checkout without an active check-in | 409 |
| `POST check-out` | 200 `completed` |
| Duplicate check-out | 409 |
| Full-day threshold test (open row backdated 7 hours) | 200 `FullDay`, duration `07:00` |
| Today re-fetch after checkout | 200 completed with started/ended labels |
| History | 200, current user's records only |
| Calendar | 200, current month |
| Admin `/api/attendance/meta` after implementation | 200; existing reporting compatible |
| Existing leave reporting for real user | 200; 3 scoped leave rows |
| Database timestamp persistence | confirmed by SQL query |

Sample persisted test row after check-in:

```text
Date=2026-12-11
AttendenceStatus=StartedWork
PunchInTime=2026-12-11T16:33:46.401956
PunchOutTime=blank
Duration=00:00
Source=Mobile
```

## Browser Integration Tests

The final exported RN Web build was exercised with Chrome/Playwright against the
real local backend:

| Test | Result |
|---|---|
| Dashboard load | pass |
| Not started screen | pass |
| Start Work modal opens | pass |
| Modal Cancel | closed; no database row written |
| Confirm Start Work | pass; spinner/disabled state path exercised |
| On duty screen | pass; actual server time shown |
| End Work modal | pass |
| Confirm End Work | pass; completed state |
| Ended At value | actual server value shown |
| App reload/re-login after check-in | `On duty` restored with same start time |
| App reload/re-login after checkout | completed state restored with same times |
| Leaves card | actual RIslam leave rows displayed |
| View History | actual persisted history displayed |
| Permission-hidden account | attendance controls hidden; message shown |
| Network failure | server-unreachable message and Retry shown |
| Admin reporting after action | remains readable |

The restart checks used a real browser reload plus login because RN Web stores the
session in memory. On Android, SecureStore persists the session, and the same API
state is reloaded from SQL Server.

## Fixture Cleanup

Temporary test fixtures included test Head Office users, a no-permission CAM user,
and test attendance rows. Cleanup was verified:

```text
dbo.Attendence rows = 167,421
dbo.UserDetails rows = 1,219
```

No real employee attendance was created or changed for testing. RIslam was used
only for read-only dashboard/history/leave verification.

## Required Test Matrix

### Backend cases

1. Unauthenticated attendance request -> **401 pass**
2. Unauthorized feature access -> **403 pass**
3. Current user attendance retrieval -> **200 pass**
4. Successful check-in -> **200 pass**
5. Duplicate check-in rejected -> **409 pass**
6. Successful check-out -> **200 pass**
7. Checkout without check-in rejected -> **409 pass**
8. Duplicate checkout rejected -> **409 pass**
9. No cross-user access path: no employee id is accepted; history is JWT-scoped
10. Timestamp persistence -> **verified in SQL Server**
11. History retrieval -> **200 pass**
12. Existing Admin reporting regression -> **200; full suite pass**
13. Existing authentication regression -> **full suite pass**

### Mobile cases

1. Dashboard loading -> pass
2. Not started state -> pass
3. Start Work modal -> pass
4. Cancel without write -> pass
5. Confirm Start Work -> pass
6. Loading/disabled state -> implemented and exercised
7. On duty state -> pass
8. Correct Started At -> pass
9. End Work action -> pass
10. Completed state -> pass
11. Correct Ended At -> pass
12. App state after restart/reload -> pass (server reload; physical SecureStore not re-tested on hardware)
13. Network failure handling -> pass (UI error + Retry)
14. Permission-based visibility -> pass (attendance hidden, backend 403)

## Known Verification Limitations

- No Android SDK/adb/emulator or connected device is available in this
  environment. Expo Android bundling passed and Expo Go Metro is running on
  `exp://192.168.1.24:8084` with QR at
  `documentation/attendance/EXPO_GO_QR.png`, but an actual physical-device
  screenshot could not be captured here.
- RN Web captures omit Android system status/navigation bars.
- The completion threshold (6h) and one-day active-open window are documented
  business inferences; see `ATTENDANCE_BUSINESS_RULES.md`.
- No production deployment, push or Azure operation was performed.
