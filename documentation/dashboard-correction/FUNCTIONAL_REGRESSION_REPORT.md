# Functional Regression Report

Date: 2026-12-14

## Login

- Local mobile login succeeded with the existing test account.
- `/api/auth/mobile/login` returned a bearer token.
- `/api/auth/me` and `/api/mobile/permissions` loaded normally.

## Attendance

| Action | Result |
|---|---|
| Load today's status | Passed: On duty / Not started states rendered |
| Start work | Passed: confirmation opened, state changed to On duty |
| End work | Passed: confirmation opened, state changed to completed/HalfDay |
| Timestamps | Passed: start and end labels came from the backend |
| Error toast | Existing error path retained |

The temporary attendance rows created for these checks were deleted by exact id.

## Navigation

| Destination | Result |
|---|---|
| Add Activity | Opened form; back navigation worked |
| CP Demo | Opened summary/list; back navigation worked |
| Seed Demo | Opened summary/list; back navigation worked |
| Expenses | Opened tabs/list; back navigation worked |
| Leaves | Opened real leave rows; back navigation worked |
| View History | Opened attendance history; back navigation worked |
| Profile drawer | Opened with real account and feature-filtered menu |
| Logout | Confirmation opened and returned to Login |

## Dashboard Actions

- Add activity button opens the Add Activity screen.
- Feature tiles open their feature routes.
- One-row feature container does not clip or overlap the footer.
- No floating gear appears in the corrected RN Web capture.

## Data Safety

No mock API was introduced. All checks used the existing local backend and
database. Test attendance, demo, activity, expense and leave rows were cleaned
up. Temporary feature overrides were removed.