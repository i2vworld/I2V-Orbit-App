# Attendance Database Analysis

Analysis date: 2026-12-11

## Scope

This analysis covers the local SQL Server database used by the GroundOps mobile
attendance implementation:

```text
Database: AttendanceManagementDB
Engine:   Microsoft SQL Server 2022 Developer
Instance: MSSQLSERVER (local)
Profile:  backend/src/main/resources/application-local.properties
```

Azure was not queried or modified.

## dbo.Attendence

The operational attendance table is a legacy flattened export.

| Property | Value |
|---|---|
| Rows | 167,421 |
| Distinct UserName values | 1,111 |
| Date range | 2010-01-01 through 2026-09-29 |
| Columns | 64 |
| Storage | B-tree heap; approximately 1,370.5 MB |
| Primary key | None |
| User secondary indexes | None |
| `_id` uniqueness | 167,421 distinct nonblank values |
| Duplicate `(UserName, Date)` groups | 2,723 |
| Rows with an open punch-in | 54,536 |
| Rows with a punch-out | 111,903 |
| All column types | `nvarchar(max)`/`nvarchar` (legacy export) |

The heap has no unique constraint or database-enforced attendance rule. The
mobile write path must therefore protect against duplicates in application
transactions.

### Relevant columns

| Group | Columns |
|---|---|
| Identity | `_id`, `AttendenceLocalId`, `AppId` |
| Employee | `UserName`, `UserFirstName` |
| Calendar | `[Date]`, `Day`, `Month`, `Year`, `FinYear` |
| Status | `AttendenceStatus`, `Status`, `Regularization`, `Source` |
| Time | `PunchInTime`, `PunchOutTime`, `Duration` |
| Location | `PunchInLatitude`, `PunchInLongitude`, `PunchOutLatitude`, `PunchOutLongitude`, `lat`, `lon`, `TravelCoOrdinates` |
| Hierarchy | `L1Id/L1Name`, `L2Id/L2Name`, `L3Id/L3Name`, `L4Id/L4Name`, `L5Id/L5Name` |
| Tenant | `TenantId`, `TenantName` |
| Distance | `Kilometers`, `ApprovedKilometers` |
| Audit | `CreatedBy`, `CreatedDate`, `UpdatedBy`, `UpdatedDate`, `AuditLogs` |
| Source document | `__mongo_raw` |

The backend maps a read-only entity with the fields needed by Admin reporting.
The new mobile service uses JDBC for writes because the legacy table has no
primary key and uses `nvarchar` timestamps.

## Stored Date and Time Format

Observed values:

```text
Date          2026-09-29
PunchInTime   2026-09-29T10:32:32.269891
PunchOutTime  2026-09-29T19:28:35.563351
CreatedDate   2026-09-28T18:30:00.000+0000
UpdatedDate   2026-09-29T13:58:37.376+0000
```

The punch timestamps are local `Asia/Kolkata` wall-clock values without an
offset. `CreatedDate` is the UTC representation of the start of the local
attendance date (for example 2026-09-29 00:00 IST is
2026-09-28T18:30:00.000+0000). Mobile responses expose:

- raw local timestamps;
- `startedAtLabel`/`endedAtLabel` in the existing 12-hour `hh:mm a` display
  convention;
- `timeZone: Asia/Kolkata`.

The device clock is not used as the authoritative check-in/out timestamp.

## Status Distribution

| Status | Rows |
|---|---:|
| FullDay | 102,532 |
| StartedWork | 35,359 |
| Present | 9,819 |
| blank | 9,191 |
| Absent | 7,851 |
| HalfDay | 2,669 |

Existing backend classification:

- `FullDay`, `Present` -> present
- `HalfDay` -> half day
- `StartedWork` -> in progress
- `Absent` -> absent
- blank/NULL -> not marked
- anything else -> unknown

The mobile implementation uses:

- `StartedWork` for check-in;
- `FullDay` when checkout duration is at least 6 hours;
- `HalfDay` when checkout duration is below 6 hours.

This 6-hour boundary was derived from live rows: every normal HalfDay row is
below 06:00 and the dominant FullDay distribution is at or above 06:00. The
dataset has a small number of anomalous FullDay rows with short stored
durations (for example cross-midnight rows), which are treated as legacy data
anomalies rather than a different policy.

## Stale Open Rows

The export has 54,536 rows with a punch-in and no punch-out. Many are months or
years old (including RIslam's last open row on 2026-09-29). These are historical
snapshots, not current shift state.

The mobile service therefore treats an open row as active only when its
attendance date is today or yesterday. Older open rows remain untouched in the
legacy table and remain visible to history/Admin reporting. This prevents an
old snapshot from showing the user as "On duty" today.

## Related Tables

| Table | Role |
|---|---|
| `dbo.UserDetails` | JWT user, display name, role id/name, active state, hierarchy |
| `dbo.Role` | Role identity used for effective permissions |
| `dbo.Feature` | Feature identity catalog |
| `dbo.RoleFeatureMapping` | Role grants; active rows are permissions |
| `dbo.Tenants` | Tenant metadata |
| `dbo.Leaves` | Existing scoped leave records used by the mobile Leaves screen |

### Attendance feature identity

The live catalog contains both `FT0001` (`ATTENDENCE`, legacy) and `FT0027`
(`ATTENDANCE`, Mobile). The correct operational feature identity for this mobile
attendance screen is **`FT0027`**:

- `FT0027` is active and granted to Head Office, Field Officer and Supervisor.
- `FT0001` is inactive for Field Officer and Supervisor.
- The UI must not identify the feature by alias, because duplicate attendance
  aliases exist.

The mobile app checks `FT0027` in `/api/mobile/permissions`, and the backend
enforces the same feature id before any attendance read/write.

## Data Integrity Decisions

- No schema migration, column rename, table drop or data truncation was made.
- New mobile rows preserve the existing denormalized hierarchy/tenant columns.
- Check-in/out operations run in a transaction and use a SQL Server application
  lock keyed by username to serialize concurrent actions.
- Test users and test attendance rows were removed after verification.
- Final restored counts remain 167,421 attendance rows and 1,219 UserDetails
  rows.

## Source Paths

- `backend/src/main/java/com/attendance/management/entity/AttendanceRecord.java`
- `backend/src/main/java/com/attendance/management/repository/AttendanceRepository.java`
- `backend/src/main/java/com/attendance/management/service/AttendanceService.java`
- `backend/src/main/java/com/attendance/management/service/AttendanceStatusClassifier.java`
- `backend/src/main/java/com/attendance/management/service/MobileAttendanceService.java`
- `backend/src/main/java/com/attendance/management/dto/MobileAttendanceDto.java`
- `backend/src/main/resources/application-local.properties`
