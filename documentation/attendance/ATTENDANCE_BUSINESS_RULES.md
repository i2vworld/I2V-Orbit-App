# Attendance Business Rules

Implementation date: 2026-12-11

## Identity and Permissions

- Identity comes only from the validated GroundOps JWT.
- The backend derives the employee from `WorkspaceAccess.username()`.
- The mobile client never supplies an employee id or username to attendance
  operations.
- The attendance feature identity is `FT0027` (`ATTENDANCE`) from the live
  `dbo.Feature` catalog. Alias strings are not used for permission decisions.
- A valid token without the active FT0027 grant receives 403 on mobile
  attendance endpoints.
- The dashboard hides attendance controls when the permissions response does not
  contain FT0027.

## Display States

| Persisted state | Mobile state | Status pill |
|---|---|---|
| No recorded row/today blank | `not_started` | Not started |
| `PunchInTime` present, `PunchOutTime` blank | `on_duty` | On duty |
| Closed or otherwise recorded row | `completed` | Actual backend status (`FullDay`, `HalfDay`, `Absent`, etc.) |

The date card uses the device-local current date, not a hardcoded reference
date.

## Check-In Rules

1. Acquire the per-employee SQL Server transaction application lock.
2. Reject if an active open row exists (today or yesterday) -> 409.
3. Reject if today already has a recorded row/punch/status -> 409.
4. If a blank draft row for today exists, update it instead of inserting a
   duplicate.
5. Otherwise insert a new row with a generated `_id`, preserving the existing
   legacy schema.
6. Generate all timestamps on the server in `Asia/Kolkata`.
7. Set `AttendenceStatus = StartedWork`, `Duration = 00:00`, `Source = Mobile`,
   current hierarchy/tenant fields and `CreatedBy = JWT username`.
8. Return the freshly loaded `today` state.

No optimistic UI state is applied; the modal updates the screen only after the
server success response.

## Check-Out Rules

1. Acquire the same per-employee transaction lock.
2. Find the latest active open row (today or yesterday).
3. If none exists -> 409; a second checkout cannot succeed.
4. Generate the checkout timestamp on the server.
5. Compute duration in `HH:mm` from the stored punch-in.
6. Set `FullDay` when duration is at least **6 hours**; otherwise `HalfDay`.
   The threshold is derived from the live data distribution and documented as
   an inference in the database analysis.
7. Set `UpdatedBy`/`UpdatedDate` with the authenticated username and UTC
   timestamp representation used by the legacy export.
8. Return the updated persisted state.

## Concurrency and Duplicate Protection

The legacy table has no primary key or unique index, and 2,723 duplicate
user/date groups already exist in the restored snapshot. The implementation
therefore uses:

- `sp_getapplock` with `@LockOwner='Transaction'` keyed to the authenticated
  username;
- a transactional re-read of open/today rows under that lock;
- server-side conflict exceptions.

A concurrent check-in test produced exactly one 200 response, one 409 response
and one persisted row.

## Timestamps and Time Zone

- Server authority: `Asia/Kolkata`.
- Punch values: local ISO text (`yyyy-MM-dd'T'HH:mm:ss.SSSSSS`).
- Response display: `hh:mm a`, matching the existing Admin convention.
- `CreatedDate`: UTC representation of local start-of-day, matching legacy data.
- The device's clock is not used for persisted punch timestamps.

## Stale Open Rows

The restored export contains 54,536 open punch-in rows, many from years ago.
Only an open row whose `Date` is today or yesterday is considered active. This
allows an overnight shift to be ended while preventing old historical snapshots
from showing the employee as on duty today. RIslam's 2026-09-29 open row was
verified to be ignored by `/api/mobile/attendance/today`.

## Location / Device Rules

The restored backend has no geofence or device-attestation rule. The mobile
service accepts optional latitude/longitude and stores them when supplied, but
does not require or fabricate location. Attendance is not blocked on location.

## Leaves

The Leaves card uses the existing scoped `GET /api/attendance/leaves` endpoint
with the authenticated username. It displays real leave rows or an empty state;
no balance or leave record is invented.

## History / Calendar

History and calendar are current-user scoped. They include actual legacy rows,
including historical open rows. The dashboard uses the active-window rule; the
history screen is a historical record and may show an old `StartedWork` row as
historical `On duty`.

## Decisions Requiring Product Confirmation

The following were not explicitly discoverable from the restored application:

1. **End Work modal visual.** No reference screenshot exists. A modal consistent
   with the Start Work reference is used with title `Confirm End Work` and
   message `Are you sure you want to end work?`.
2. **6-hour FullDay threshold.** Derived from live status/duration data, not from
   source code. If the original business policy differs, only the completion
   status threshold should be adjusted.
3. **Active overnight window.** A one-day grace window is used for open rows.
   The original app source did not define this policy.
4. **Cloud upload.** No upload/sync endpoint exists in the restored backend.
   The cloud button shows an explicit "unavailable" message rather than
   displaying a fake success.
5. **Weather.** No weather provider exists. The blue pill uses a configurable
   design-time temperature (`EXPO_PUBLIC_WEATHER_TEMPERATURE_C`, default 31°)
   and is not presented as a live reading.
