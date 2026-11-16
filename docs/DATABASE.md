# Database inspection and mapping

Inspection date: **3 November 2026**  
Database: `AttendanceManagementDB`  
Server: local SQL Server 2025 Express (`localhost:1433`)  
Access: Windows Authentication, read-only

No `INSERT`, `UPDATE`, `DELETE`, `CREATE`, `ALTER`, `DROP`, `TRUNCATE` or
bulk-import statement was run against this database during development.
Only metadata reads and `SELECT` queries were used.

## Tables

| Table | Rows | Notes |
|---|---:|---|
| `dbo.Attendence` | 167,421 | 64 columns; all `nvarchar(max)` and nullable |
| `dbo.AttendenceTickets` | 11,991 | 17 columns; read-only source for the correction queue |
| `dbo.Leaves` | 264 | 32 columns; read-only source for the leave register |

`dbo.Attendence` is a **heap**:

- No database primary key.
- No indexes (`sys.indexes` returned only the heap row).
- `_id` has 167,421 distinct, non-blank values, so it is safe to use as the JPA identifier for this snapshot.
- There are **2,723 employee/date groups with more than one row**.

`dbo.Leaves` is also a heap: no primary key and no indexes. It is small enough
(264 rows) for the leave service to load, filter and sort in memory, but that
choice should be revisited if the table grows substantially.

The missing indexes matter for performance: every filtered query is a table
scan. The application warms the SQL Server cache in the background and shows
loading states, but cold reads can still take several seconds. No index or
schema change was made because the brief requires the database to remain
untouched.

## Relevant columns (exact legacy names)

All of these are `nvarchar(max)` and nullable:

| Column | Meaning used by the app |
|---|---|
| `_id` | Unique record identifier used as the JPA `@Id` |
| `Date` | ISO date text, e.g. `2026-09-29` |
| `AttendenceStatus` | Stored attendance status (spelled `Attendence`, not `Attendance`) |
| `PunchInTime`, `PunchOutTime` | ISO local date-time text; the UI shows `HH:mm` |
| `Duration` | Stored duration text |
| `UserName` | Employee identifier used for distinct employee counts |
| `UserFirstName` | Employee display name (fallback: `UserName`) |
| `AttendenceLocalId` | Local employee ID searched by the UI |
| `L1Id`, `L1Name` | Country level; inspected values include `INDIA` and NULL |
| `L2Id`, `L2Name` | Unit |
| `L3Id`, `L3Name` | Squad |
| `L4Id`, `L4Name` | Territory |
| `L5Id`, `L5Name` | Beat/sub-territory; exposed as FOT in the records API and the All employees table |
| `NightHalt` | Stored halt marker; blank, `0` or `1`. Nonzero values are counted as night halt dates |
| `PunchInLatitude`, `PunchInLongitude` | Work-start GPS coordinate; plotted by the work-locations map |
| `PunchOutLatitude`, `PunchOutLongitude` | Work-end GPS coordinate; on 29 September 2026, 432 of 679 rows had a punch-out coordinate (430 passed range validation) |

The table still has no role column (checked across all 64 columns and the raw
`JsonData`/`__mongo_raw` payloads). Employee roles shown anywhere in the app are
read from `dbo.Leaves.RoleName`, so they only exist for employees that have a
leave record.

The table also contains unrelated export fields such as `JsonData`,
`AuditLogs`, punch photo references, travel fields, `WorkMode` and tenant
fields. They are not mapped because the attendance UI does not need them.

## Correction ticket columns

`dbo.AttendenceTickets` is mapped read-only for Attendance Corrections. It has
no declared primary key, but `_id` is unique in the inspected snapshot and is
used only as the JPA identifier. All columns are nullable legacy text.

| Column | Screen meaning |
|---|---|
| `_id` | Synthetic record identifier used for React keys only |
| `L3Name` | Squad |
| `L4Name` | Territory |
| `L5Name` | FOT |
| `UserFirstName`, `UserName` | Requested by name and employee ID |
| `Problem` | Reason |
| `Date` | Correction for date (`yyyy-MM-ddTHH:mm:ss.SSS` text) |
| `ApprovedByFirstName`, `ApprovedBy` | Approved by name and ID |
| `Status` | Ticket status |
| `L2Name`, `L2Id`, `L3Id`, `L4Id`, `L5Id`, `CreatedDate` | Retained in the entity, not shown as separate columns |

Captured ticket state:

| Value | Result |
|---|---|
| Total tickets | 11,991 |
| Status `New` | 1,961 |
| Status `Completed` | 10,030 |
| Minimum correction date | 2025-07-21 |
| Maximum correction date | 2026-09-28 |
| Distinct squads / territories / FOTs | 16 / 112 / 478 |

The correction API filters by exact hierarchy value, partial requester/reason/
approver text, correction date and status. The status chips and option lists
are read from the same table; nothing is hard-coded.

## Night Halt coverage

| Value | Result |
|---|---|
| Nonzero `NightHalt` rows | 8,490 |
| Distinct employees with a halt | 467 |
| Minimum halt date | 2026-03-19 |
| Maximum halt date | 2026-09-29 |

A night halt day is a distinct dated attendance row per employee where
`NightHalt` is nonzero. The weekly register groups by `UserName`, keeps the
stored hierarchy/name values and exposes the distinct halt dates. The source
does not contain a role column, so Role is shown as `—`.

## Leaves

`dbo.Leaves` is mapped read-only for the Leaves tab. It has no declared primary
key; `_id` is unique in the inspected snapshot and is used only as the JPA
identifier. All 32 source columns are nullable text.

| Source column | Screen meaning |
|---|---|
| `_id` | Synthetic record identifier used for React keys |
| `UserName` / `UserFirstName` | Employee ID / name |
| `RoleName` | Employee role |
| `L2Name` / `L3Name` / `L4Name` / `L5Name` | Unit / squad / territory / FOT |
| `FromDate` / `ToDate` | Leave period, stored as `dd-MM-yyyy` |
| `LeavePurpose` | Purpose |
| `ApprovedBy` / `ApprovedFirstName` | Approver ID / name |
| `LeaveStatus` | Workflow status code |
| `ApprovedDate` | Approval date-time (`0001-01-01...` means not approved) |
| `Remarks` | Employee remarks |
| `ApprovalRemarks` | Approver remarks |
| `LeaveApprovedHistory`, `__mongo_raw` | Retained in the source; not parsed or displayed |

Captured leave state:

| Value | Result |
|---|---|
| Total leave requests | 264 |
| Distinct `_id` values | 264 |
| Distinct employees | 83 |
| Distinct approvers | 18 (100 pending requests have no approver) |
| Distinct roles | 7 |
| Date range (parsed with format 105) | 2026-03-14 to 2026-10-01 |
| Invalid or reversed date pairs | 0 |
| Status 0 / 1 / 2 / 3 | 100 / 114 / 33 / 17 |
| Status 4 | 0 |
| Purpose `Casual Leave` / `Vacation` | 235 / 29 |
| Blank employee remarks | 33 |
| Blank approval remarks | 246 |

The source stores only the numeric workflow code. The screen maps the observed
progression to the requested workflow labels:

| Code | Label |
|---:|---|
| `0` | Not approved |
| `1` | Supervisor Approved |
| `2` | OM Approved |
| `3` | Finance Approved |
| `4` | Rejected |

No row currently uses code 4. The source has no status-label lookup table, so
these labels are an application convention based on the requested workflow,
not source metadata. The mapping is applied read-only and is never written
back. Code 4 (Rejected) has no captured rows, so its tab is verified only as a
zero-count state. Leave date filtering uses overlap semantics: a request is
included when its `FromDate`/`ToDate` range intersects the selected
`startDate`/`endDate` range.

## Date coverage

| Value | Result |
|---|---|
| Minimum `Date` | `2010-01-01` |
| Maximum `Date` | `2026-09-29` |
| Default UI day | Latest database date: `2026-09-29` |

The application never substitutes today's date. When no date is supplied it
queries the maximum non-blank `Date` value.

## All-time status values

Captured from `GET /api/attendance/meta`:

| Stored value | Records | UI category |
|---|---:|---|
| `FullDay` | 102,532 | Present |
| `Present` | 9,819 | Present |
| `HalfDay` | 2,669 | Present + half-day subset |
| `StartedWork` | 35,359 | Present + in-progress subset |
| `Absent` | 7,851 | Absent |
| NULL / blank | 9,191 | Not marked |
| **Total** | **167,421** | |

There is no `Leave` value in this snapshot. Unknown values are exposed as
`unknown`; the application does not invent a category.

## Employees and duplicates

- Distinct non-null `UserName` values: **1,111**.
- The latest day, 29 September 2026, has **679 rows** and **672 distinct employees**.
- Examples of duplicate employee/day rows on the latest day:
  - `BHOPAL` squad: 60 employees / 60 records.
  - `Indore` squad: 59 employees / 60 records.
  - `Chhindwara` squad: 50 employees / 51 records.
- Duplicate rows are preserved intentionally. The API exposes both a distinct
  employee count and a record count.

## Admin user directory

`GET /api/attendance/users` groups the same table by `UserName` and returns,
per employee: `userId`, `employeeName`, country/unit/squad names, first and
last attendance date and the row count (1,111 employees in the inspected
snapshot; the all-time aggregation is cached for 30 minutes).

- **Role name** is joined in the browser from `dbo.Leaves.RoleName` — only
  employees with a leave record have one (7 roles, 83 employees).
- **Active / Inactive** is derived from `lastDate` against the latest
  attendance date minus 30 days (792 active / 319 inactive in the snapshot).
- Mobile, app version, date of joining, resign date and GreytHR columns do
  not exist in this export and render as `—`.

## Hierarchy values on the latest day

`GET /api/attendance/units?startDate=2026-09-29&endDate=2026-09-29`:

| Unit ID | Unit | Employees | Present records | Absent records | Records |
|---|---|---:|---:|---:|---:|
| `L2002` | West 1 | 336 | 329 | 9 | 338 |
| `L2001` | SOUTH UNIT 1 | 190 | 189 | 3 | 192 |
| `L2003` | WEST 2 | 139 | 139 | 3 | 142 |

The sum of hierarchy unit records is 672, while the all-units snapshot has 679
records. The difference is rows with a blank unit ID (see below). The same
kind of gap can occur at squad and territory levels. The UI explicitly states
that blank-hierarchy rows remain in the snapshot/table but are not shown as
hierarchy nodes.

Recent squads under **West 1**:

| Squad ID | Squad | Employees | Records |
|---|---|---:|---:|
| `L30008` | BHOPAL | 60 | 60 |
| `L30009` | Indore | 59 | 60 |
| `L30014` | PUNE | 51 | 51 |
| `L30017` | Chhindwara | 50 | 51 |
| `L30016` | Jabalpur | 42 | 42 |
| `L30013` | Nashik | 42 | 42 |
| `L30015` | Solapur | 31 | 31 |
| `L30010` | Jalgaon | 1 | 1 |

Historical squads/territories with zero rows for the selected range are
excluded. Before that service fix, BHOPAL displayed 20 all-time territory
names; the latest-day view now shows the 8 territories that actually have rows.

## Rows with blank hierarchy IDs

| Scope | Total rows | Blank unit ID | Blank squad ID | Blank territory ID |
|---|---:|---:|---:|---:|
| Latest day (`2026-09-29`) | 679 | 7 | 9 | 10 |
| All time | 167,421 | 1,061 | 1,281 | 2,659 |

The API filters blank hierarchy IDs out of hierarchy nodes. Those rows remain
visible in:

- the summary cards (unless another filter excludes them), and
- the records table when the scope is `All units`.

This is a data-quality limitation, not an app-created change. The app does not
invent an "Unassigned" hierarchy node because it would require guessing how
those rows should be grouped at the next level.

## Read-only evidence

- `AttendanceRecord`, `AttendanceTicket` and `LeaveRecord` are annotated `@Immutable`.
- `AttendanceRepository`, `AttendanceTicketRepository` and `LeaveRepository` contain no custom write operations beyond the inherited Spring Data base. No controller or service calls save/delete/update.
- Every endpoint is `@GetMapping`.
- Hibernate is configured with `ddl-auto=validate`.
- Night halt data is aggregated in memory from `SELECT` results; no derived table is created.
- Tests run against in-memory H2, never SQL Server.
- No index or schema statement is included in the project.

## Useful read-only inspection queries

Run these only if you need to re-check the environment. They are `SELECT`
queries and do not change data.

```sql
-- Row count, identifier uniqueness
SELECT COUNT(*) AS total_rows,
       COUNT(DISTINCT _id) AS distinct_ids
FROM dbo.Attendence;

-- Date coverage
SELECT MIN([Date]) AS min_date, MAX([Date]) AS max_date
FROM dbo.Attendence;

-- Index inventory
SELECT i.name, i.type_desc
FROM sys.indexes i
WHERE i.object_id = OBJECT_ID('dbo.Attendence');

-- Status counts
SELECT AttendenceStatus, COUNT(*) AS records
FROM dbo.Attendence
GROUP BY AttendenceStatus
ORDER BY records DESC;

-- Night halt distribution
SELECT NightHalt, COUNT(*) AS records
FROM dbo.Attendence
GROUP BY NightHalt
ORDER BY records DESC;

-- Correction ticket status counts
SELECT Status, COUNT(*) AS records
FROM dbo.AttendenceTickets
GROUP BY Status
ORDER BY records DESC;

-- Leave counts and workflow stages
SELECT LeaveStatus, COUNT(*) AS records
FROM dbo.Leaves
GROUP BY LeaveStatus
ORDER BY LeaveStatus;

-- Leave date coverage (dates are stored as dd-MM-yyyy)
SELECT MIN(TRY_CONVERT(date, FromDate, 105)) AS min_from,
       MAX(TRY_CONVERT(date, ToDate, 105)) AS max_to,
       SUM(CASE WHEN TRY_CONVERT(date, FromDate, 105) IS NULL
                  OR TRY_CONVERT(date, ToDate, 105) IS NULL THEN 1 ELSE 0 END)
           AS invalid_date_pairs
FROM dbo.Leaves;

-- Blank hierarchy rows on the latest day
SELECT
    SUM(CASE WHEN L2Id IS NULL OR LTRIM(RTRIM(L2Id)) = '' THEN 1 ELSE 0 END) AS blank_unit,
    SUM(CASE WHEN L3Id IS NULL OR LTRIM(RTRIM(L3Id)) = '' THEN 1 ELSE 0 END) AS blank_squad,
    SUM(CASE WHEN L4Id IS NULL OR LTRIM(RTRIM(L4Id)) = '' THEN 1 ELSE 0 END) AS blank_territory
FROM dbo.Attendence
WHERE [Date] = '2026-09-29';
```

For a SQL Server connection from `sqlcmd`, use `-E` for Windows auth and
`-C` to trust the local development certificate:

```powershell
sqlcmd -S localhost -d AttendanceManagementDB -E -C -Q "SELECT COUNT(*) FROM dbo.Attendence;"
```
