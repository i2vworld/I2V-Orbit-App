# Attendance API Audit

Audit date: 2026-12-11

## Existing Backend Surface

The backend already provided read-only attendance/Admin APIs:

| Method | URL | Purpose | Auth |
|---|---|---|---|
| GET | `/api/attendance/meta` | Admin attendance metadata/counts | Bearer |
| GET | `/api/attendance/records` | Admin attendance rows | Bearer |
| GET | `/api/attendance/summary` | Admin attendance summary | Bearer |
| GET | `/api/attendance/units` | Admin hierarchy | Bearer |
| GET | `/api/attendance/squads` | Admin hierarchy | Bearer |
| GET | `/api/attendance/territories` | Admin hierarchy | Bearer |
| GET | `/api/attendance/employee-stats` | Admin employee stats | Bearer |
| GET | `/api/attendance/leaves` | Scoped leave reporting | Bearer |
| GET | `/api/attendance/user-roles` | Attendance role lookup | Bearer |
| GET | `/api/auth/me` | Current profile | Bearer |
| POST | `/api/auth/mobile/login` | Mobile employee login | Public |
| POST | `/api/auth/login` | Admin-only login | Public |
| GET | `/api/mobile/permissions` | Current effective feature permissions | Bearer |
| GET | `/api/mobile/features` | Current mobile feature catalog | Bearer |

The relevant Admin read paths are consumed by the existing Admin UI and were not
changed.

## What Was Missing

There were no mobile endpoints for:

- today's attendance for the authenticated employee;
- check-in / check-out;
- current-user attendance history;
- current-user attendance calendar.

The legacy table was explicitly documented as read-only in the existing
repository and entity. The mobile implementation adds a separate service and
controller; it does not change the existing Admin read model.

## New APIs Implemented

All paths are under the authenticated `/api/mobile/attendance` namespace.

| Method | URL | Purpose | Auth |
|---|---|---|---|
| GET | `/api/mobile/attendance/today` | Current user's today/active record | Bearer |
| POST | `/api/mobile/attendance/check-in` | Start work for current user | Bearer |
| POST | `/api/mobile/attendance/check-out` | End work for current user | Bearer |
| GET | `/api/mobile/attendance/history?limit=50` | Current user's attendance history | Bearer |
| GET | `/api/mobile/attendance/calendar?month=yyyy-MM` | Current user's attendance calendar | Bearer |

### Security model

- The employee is always derived from the `WorkspaceAccess` principal established
  by the existing `BearerTokenInterceptor`.
- No request accepts `username`, `userId` or `employeeId`.
- No endpoint bypasses the existing JWT interceptor.
- The attendance feature is looked up by **FeatureId `FT0027`** through
  `RbacService.effectivePermissions`.
- Missing/invalid token -> 401.
- Valid token without FT0027 -> 403.
- The app also hides the attendance card when FT0027 is not granted.

### DTOs

`MobileAttendanceDto`:

```text
username, employeeName, date, today,
state (not_started | on_duty | completed),
rawStatus, statusLabel,
startedAt, endedAt,
startedAtLabel, endedAtLabel,
duration, attendanceId, timeZone,
unitName, squadName, territoryName, fotName
```

`MobileAttendanceHistoryDto`:

```text
username, timeZone, count, records[MobileAttendanceDto]
```

`MobileAttendanceCalendarDto`:

```text
username, month, timeZone, count, records[MobileAttendanceDto]
```

`MobileAttendancePunchRequest`:

```text
latitude (optional), longitude (optional)
```

Coordinates are stored when supplied. No geofence/device rule exists in the
restored backend, so none was invented.

## Controller / Service

| File | Role |
|---|---|
| `controller/MobileAttendanceController.java` | Route definitions and JWT principal extraction |
| `service/MobileAttendanceService.java` | Permission check, state selection, transactions, app lock, timestamps, status/duration |
| `dto/MobileAttendanceDto.java` | Today/action response |
| `dto/MobileAttendanceHistoryDto.java` | History response |
| `dto/MobileAttendanceCalendarDto.java` | Calendar response |
| `dto/MobileAttendancePunchRequest.java` | Optional coordinates |
| `exception/ForbiddenException.java` | 403 mapping |
| `exception/AttendanceConflictException.java` | 409 mapping for duplicate/no-active actions |

## Compatibility

- Existing Admin reporting still reads the same `dbo.Attendence` table.
- Existing attendance read APIs were not modified.
- New attendance rows use the existing column names and are visible to Admin
  reporting.
- Backend full test suite remains green (166 tests at final run).
- No duplicate database or table was created.

## Live Audit Results

| Check | Result |
|---|---|
| Existing `/api/attendance/meta` with authenticated user | 200; 88 scoped records, 1 employee |
| `/api/mobile/permissions` for Head Office | 200; 23 grants; FT0027 granted |
| No-token mobile attendance | 401 |
| No-permission test user | 403 |
| Today before check-in | 200; `not_started` |
| Check-in | 200; `on_duty` |
| Duplicate check-in | 409 |
| Check-out | 200; `completed` |
| Duplicate/no-active check-out | 409 |
| Concurrent check-ins | one 200, one 409; exactly one row |
| History | 200 |
| Calendar | 200 |
| Old stale open snapshot (RIslam Sep 2026) | correctly ignored by today endpoint |
| Test data cleanup | restored 167,421 attendance / 1,219 user rows |
