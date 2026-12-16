# API and Test Report

Date: 2026-12-14

## Environment

| Item | Value |
|---|---|
| Backend | `http://localhost:8080` |
| Mobile API base | `http://192.168.1.24:8080/api` |
| Expo web | `http://localhost:8084` |
| Database | local `AttendanceManagementDB` |
| Java | 25.0.1 |
| Backend tests | 171, 0 failures, 0 errors |
| TypeScript | passed |
| Web export | passed |
| Android Hermes export | passed |

## Backend Test Additions

| Test class | Tests |
|---|---:|
| `MobileWorkspaceServiceTest` | 3 |
| `MobileWorkspaceControllerTest` | 2 |

Covered cases:

- missing feature denies demo read;
- read-only feature denies demo write;
- invalid demo source is rejected;
- controller passes the authenticated user to the service;
- activity create uses the authenticated identity.

## Endpoint Verification

All calls used a real bearer token and the temporary full-feature fixture.

| Method | Endpoint | Result |
|---|---|---|
| GET | `/api/mobile/permissions` | 200, effective grants |
| GET | `/api/mobile/workspace/demos?source=CP` | 200 |
| GET | `/api/mobile/workspace/demos?source=SEED` | 200 |
| GET | `/api/mobile/workspace/expenses?tab=pending` | 200 |
| GET | `/api/mobile/workspace/expenses?tab=submitted` | 200 |
| POST | `/api/mobile/workspace/demos` CP | 200, id returned |
| POST | `/api/mobile/workspace/demos` SEED | 200, id returned |
| POST | `/api/mobile/workspace/expenses` | 200, id returned |
| POST | `/api/mobile/workspace/activities` | 200, id returned |
| POST | `/api/mobile/workspace/leaves` | 200, id returned |

## Browser Verification

RN Web was driven through Chrome DevTools at 430 x 932.

Verified:

- all-feature dashboard and single-feature dashboard;
- CP Demo empty state and Add Demo save;
- Seed Demo empty state;
- CP Demo list refresh and metrics update;
- Add Activity form save;
- Expenses empty state, Add Expense save and submitted tab;
- Leaves real rows, empty state and New leave request save;
- success toast on write;
- feature-gated dashboard after the temporary grants were removed.

## Data Cleanup

Deleted by exact id after verification:

- 1 CP demo;
- 1 Seed demo;
- 1 activity;
- 1 expense;
- 1 leave.

Final marker checks:

```text
QA UI demos: 0
QA UI activities: 0
QA UI expenses: 0
QA UI leaves: 0
QA_RBAC_TEMP overrides: 0
```

## Issues Found and Fixed

1. `LocalDate.atStartOfDay()` was formatted with an offset pattern, causing
   `UnsupportedTemporalTypeException` on demo/expense writes. Replaced with an
   explicit ISO date + time string.
2. Demo inserts had one missing bound parameter (`CreatedBy`), causing
   "value is not set for parameter number 29". Added the authenticated username.
3. Single dashboard tile rendered at 50% width. Added a full-width odd/last tile
   rule.
4. Unicode currency/separator characters rendered incorrectly in RN Web.
   Replaced them with ASCII `INR`, `/` and `-` labels.