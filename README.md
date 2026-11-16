# GroundOps — Attendance Management System

A complete, **read-only** attendance workspace built on the existing
`AttendanceManagementDB` SQL Server database. The backend is Spring Boot 3.5 on
Java 25; the frontend is React 19 + Vite.

The Attendance workspace, its Correction queue, the Night Halt weekly register
and the leave register are functional and backed by the existing read-only
tables. A GroundOps login screen gates the workspace for this local demo. Every
other menu item remains an intentional, clearly labelled placeholder.

![Attendance workspace](docs/screenshots/attendance.png)

## What is included

- GroundOps login at `/login`: sign in with the supplied local demo credentials (`Admin` / `AdminI$V`), protected workspace routes and a topbar sign-out control.
- Topbar profile menu: Admin identity, Green/Red · Black theme selection, outside-click/Escape dismissal and red Sign out action.
- Exact sidebar order: **Home, Attendance, Expense, HR Supplies, Activities, Demo, Map, Admin**.
- Collapsible sidebar: close it with the sidebar **X** or the topbar menu button, then reopen it with the menu button. On mobile it opens as an overlay and closes automatically after navigation.
- Clean topbar: only the breadcrumb and the profile menu — the previous date/status chips are gone.
- Attendance sub-tabs: **Attendance**, **Attendance Corrections**, **Leaves** and **Night Halt** are functional and backed by the existing SQL Server tables.
- Correction queue backed by the real `dbo.AttendenceTickets` table: status chips, hierarchy/text/date filters, latest-first ordering, paging and read-only rows.
- Night Halt register derived from the real `dbo.Attendence.NightHalt` field: month and week range header, employee/hierarchy search, paging and an employee date-detail view with real attendance statuses, Marked/Unmarked filters and a read-only Mark Night Halt confirmation.
- Leave register backed by the real `dbo.Leaves` table: 264 requests, status-stage chips, hierarchy/role/purpose/text/date filters, paging and a read-only request-detail dialog with remarks and approver information.
- Day view header with a single date, a live `present/total Present` counter, a **“plus N other employees present”** pill (employees with no Unit/Squad row) that opens the Other employees list, an **All employees** shortcut, the Day/HR/Admin view switcher, an **Insights** popover with the snapshot metrics and a **Full view** action.
- **HR view**: Month/Custom period, attendance-distribution cards (period days, Sundays, night halts and present-day buckets) and a table of ID, squad, territory, FOT, name, role, Sundays, holidays, total present days and approved leave days — with per-column search, paging and two Excel exports.
- **Admin view**: the same period controls with full-days, night-halts and travelled-kms columns and one Excel export.
- All employees view: Country / Unit / Squad / Territory / FOT sidebar with APPLY, a search box on every column, live Present/Absent counts and pagination over every row of the day.
- Excel export: two `.xlsx` downloads (the filtered rows and a squad summary), generated in the browser with `write-excel-file` — no server round trip.
- Work-locations map: Leaflet + OpenStreetMap modal with Work start / Work end toggles, employee search, clustered markers and name/time popups built from the real `PunchInLatitude`/`PunchOutLatitude` columns.
- **Admin module** at `/admin`: **User management** (1,111 employees from the attendance table, role chips, All/Active/Inactive switch, data-quality checks, search and per-column filters, Excel export, Add/Edit User forms), **Roles** (7 real roles with employee counts plus Add/Edit Role forms), a card-based **User directory**, and a **Geo** drill from units → squads → territories → FOTs. Products and Lookups show honest “no data in this database” states, and every Save action is disabled because accounts are managed in the source system.
- Real hierarchy: **Unit → Squad → Territory → records**, with employee, present and absent counts.
- Date-range and single-day filtering, employee name/ID search, real status values, paging and page size.
- Summary snapshot, unit/squad/territory tiles, record table, filter chips, clear, refresh and latest-day reset.
- Loading skeletons, empty states, API error states with retry, invalid-date protection and responsive/mobile layout.
- Global loading overlay: any in-flight API query or the initial app boot shows the blurred-page state with the centered i2v `LOADING..` card, then clears automatically when the data arrives.
- Read-only REST API, DTOs, constructor injection, Bean Validation, parameterized queries and localhost-only CORS.
- JUnit 5, Mockito and H2 repository tests. The tests never connect to the production database.

## Read-only safety

This is the most important design rule in the project.

- The app only exposes `GET` endpoints. There is no create, update, delete or import feature.
- The JPA entities are annotated with `@Immutable`; the read-only service layer never calls a save, delete or update operation.
- Hibernate runs with `spring.jpa.hibernate.ddl-auto=validate`. It validates the existing table and never creates or changes it.
- No SQL script in this project modifies `AttendanceManagementDB`. Do not run write SQL against it.
- The test repository uses an isolated in-memory H2 database and its own test schema.
- CORS allows only local frontend origins: `http://localhost:5173`, `http://127.0.0.1:5173`, `http://localhost:4173` and `http://127.0.0.1:4173`, for `GET` and `OPTIONS`.

The database was inspected and used read-only during development. Existing
duplicate employee/day rows, unusual names, NULL statuses and blank hierarchy
IDs are preserved rather than cleaned or "fixed" by the application.

## Verified environment

This build was verified locally on **3 November 2026** with:

| Tool | Version |
|---|---|
| Windows | Windows 10/11, PowerShell |
| Java | 25.0.4.1 LTS |
| Maven | 3.10.0 (via the included Maven wrapper) |
| Node.js | 24.21.0 |
| npm | 11.19.0 |
| SQL Server | Local `AttendanceManagementDB` |
| Browser tests | Headless Chrome, desktop 1440×1150 and mobile 390×844 |

The database contains **167,421 attendance rows**, **11,991 ticket rows**,
**264 leave rows**, **1,111 distinct employee IDs**, and attendance dates from
**1 January 2010** to **29 September 2026**. Correction tickets contain
**1,961 New** and **10,030 Completed** requests. Night Halt data contains
**8,490 nonzero rows** across **467 employees**, from **19 March 2026** to
**29 September 2026**. Leave requests cover **14 March 2026** to
**1 October 2026**: 100 not approved, 114 supervisor approved, 33 OM approved,
17 finance approved and 0 rejected in the inspected snapshot.

## Quick start (Windows PowerShell)

Open PowerShell and use the commands below in this order. Keep the backend and
frontend terminals open while using the app.

### 1. Check the prerequisites

```powershell
java -version
node --version
npm --version
```

Java must be 25 (the project targets Java 25). SQL Server must be running and
`AttendanceManagementDB` must already exist.

### 2. Start the backend

```powershell
Set-Location "C:\Users\I2VDEV03\Desktop\Attendance Module\AttendanceManagementSystem\backend"
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

The backend starts on `http://localhost:8080`. Wait for the log line that shows
the application has started. After startup a background warm-up scans the
legacy table once and caches the all-time metadata (latest date, total counts
and status list) for up to five minutes. Filtered attendance data is never
cached.

Check it in a second terminal:

```powershell
Invoke-RestMethod "http://localhost:8080/api/attendance/meta"
```

The defaults use **Windows Authentication** and the included native SQL Server
authentication DLL:

```text
backend\native\x64\mssql-jdbc_auth-13.6.1.x64.dll
```

The Maven configuration adds that path to `java.library.path` automatically
when the app is started with `spring-boot:run`.

### 3. Start the frontend

Open a **second PowerShell window**:

```powershell
Set-Location "C:\Users\I2VDEV03\Desktop\Attendance Module\AttendanceManagementSystem\frontend"
Copy-Item .env.example .env -ErrorAction SilentlyContinue
npm install
npm run dev
```

Open **http://localhost:5173**. Sign in with `Admin` / `AdminI$V`; unauthenticated
workspace URLs redirect back to `/login`, and the topbar sign-out control returns
to the login screen.

`npm install` is only needed the first time (or after changing dependencies).
The frontend falls back to `http://localhost:8080/api` even when `.env` is
absent.

### 4. Stop the app

Press `Ctrl+C` in each terminal.

## Configuration

### Backend environment variables

Spring Boot reads these as normal environment variables. It does **not**
automatically load `backend/.env.example`; the file documents the names and
default values. Set values in PowerShell before starting Maven:

```powershell
$env:DB_URL = "jdbc:sqlserver://localhost:1433;databaseName=AttendanceManagementDB;integratedSecurity=true;encrypt=true;trustServerCertificate=true;loginTimeout=15"
$env:SERVER_PORT = "8080"
$env:CORS_ALLOWED_ORIGINS = "http://localhost:5173,http://127.0.0.1:5173,http://localhost:4173,http://127.0.0.1:4173"
```

| Variable | Default | Meaning |
|---|---|---|
| `DB_URL` | Local SQL Server + Windows auth | JDBC URL |
| `DB_USERNAME` | empty | SQL login, if not using Windows auth |
| `DB_PASSWORD` | empty | SQL password, if not using Windows auth |
| `SERVER_PORT` | `8080` | Backend HTTP port |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,http://127.0.0.1:5173,http://localhost:4173,http://127.0.0.1:4173` | Comma-separated allowed frontend origins |

For SQL Server authentication, provide a URL without `integratedSecurity` and
set both credentials in the current PowerShell session:

```powershell
$env:DB_URL = "jdbc:sqlserver://localhost:1433;databaseName=AttendanceManagementDB;encrypt=true;trustServerCertificate=true;loginTimeout=15"
$env:DB_USERNAME = "your_sql_user"
$env:DB_PASSWORD = "your_sql_password"
.\mvnw.cmd spring-boot:run
```

Never put a real password in `application.properties` or a committed file.
`backend/.env.example` and `frontend/.env.example` are safe templates.

### Switching to an Azure SQL database

No code changes are needed for the move to Azure — only configuration. Point the
same three variables at your Azure server:

```powershell
$env:DB_URL = "jdbc:sqlserver://<server>.database.windows.net:1433;databaseName=<database>;encrypt=true;loginTimeout=15"
$env:DB_USERNAME = "<sql-user>"
$env:DB_PASSWORD = "<password>"
.\mvnw.cmd spring-boot:run
```

What the swap requires:

- The same legacy tables and columns must exist: `dbo.Attendence` (all 64
  columns), `dbo.AttendenceTickets` and `dbo.Leaves`. Hibernate runs
  `ddl-auto=validate`, so the app refuses to start instead of silently
  mismatching a column.
- This application is read-only: it never creates, alters or writes to the
  database.
- Keep the credentials in environment variables — never in
  `application.properties` or a committed file.
- Update `CORS_ALLOWED_ORIGINS` if the frontend origin changes.
- Cold-start note: Azure SQL can add latency to the first scans of the unindexed
  heap; the read-only metadata warm-up and the per-page loading states cover
  that while the data arrives.

### Frontend environment

Copy `frontend/.env.example` to `frontend/.env` only if you need to override
the API location:

```dotenv
VITE_API_URL=http://localhost:8080/api
```

If you change the frontend port, add that exact origin to
`CORS_ALLOWED_ORIGINS` and restart the backend.

### Where the main settings live

- Backend database/schema/CORS settings: `backend/src/main/resources/application.properties`
- Backend dependencies and native JVM arguments: `backend/pom.xml`
- Frontend API URL: `frontend/.env` or `frontend/src/api/client.js`
- Vite dev-server proxy/config: `frontend/vite.config.js`

## Project structure

```text
AttendanceManagementSystem/
├─ backend/
│  ├─ .env.example
│  ├─ native/x64/                       # SQL Server Windows-auth DLL
│  ├─ src/main/java/com/attendance/management/
│  │  ├─ controller/                    # GET-only REST API
│  │  ├─ dto/                           # API response DTOs
│  │  ├─ entity/                        # @Immutable legacy table mapping
│  │  ├─ exception/                     # ProblemDetail error handling
│  │  ├─ repository/                    # JPQL + Specifications
│  │  └─ service/                       # date rules, classification, mapping
│  ├─ src/test/                         # JUnit, Mockito and H2 tests
│  ├─ mvnw, mvnw.cmd                    # Maven wrapper
│  └─ pom.xml
├─ frontend/
│  ├─ .env.example
│  ├─ src/api/                          # GET client and ApiError
│  ├─ src/components/                   # sidebar, filters, hierarchy, table...
│  ├─ src/context/                      # auth/session, loading state and shared database metadata
│  ├─ src/hooks/useApiQuery.js          # abort + stale-data safety
│  ├─ src/pages/                        # login, Home, attendance, corrections, leaves, night halt
│  └─ src/styles.css                    # complete responsive design system
├─ docs/
│  ├─ DATABASE.md                       # verified schema and mapping notes
│  ├─ VERIFICATION.md                   # test and browser evidence
│  └─ screenshots/
├─ .gitignore
└─ README.md
```

## Pages and routes

| Route | Status |
|---|---|
| `/login` | GroundOps login gate, functional |
| `/` | Home dashboard, functional read-only overview |
| `/attendance` | Attendance workspace, functional |
| `/attendance/corrections` | Correction queue backed by `dbo.AttendenceTickets`, functional |
| `/attendance/leaves` | Leave register backed by `dbo.Leaves`, functional |
| `/attendance/night-halt` | Night halt list and employee date-detail view, functional |
| `/expense` | Placeholder |
| `/hr-supplies` | Placeholder |
| `/activities` | Placeholder |
| `/demo` | Placeholder |
| `/map` | Placeholder |
| `/admin` | Admin workspace: user management, roles, directory, geo — forms are UI-only (Save disabled) |
| Anything else | 404 page |

The exact sidebar labels and sub-tab labels requested are present. The
Attendance base workspace, correction queue, leave register and night halt
register are implemented. Every table remains a read-only view of the existing
database.

## Data mapping and rules

The database is a legacy, flattened export. The app maps the real names rather
than inventing clean names:

- Table: `dbo.Attendence`
- Identifier: `_id` (unique in the inspected data, but the table has no database primary key)
- Employee: `UserName` and `UserFirstName`
- Local employee ID: `AttendenceLocalId`
- Date: `Date` (ISO `yyyy-MM-dd` text)
- Status: `AttendenceStatus`
- Punch times: `PunchInTime`, `PunchOutTime`
- Work duration: `Duration`
- Hierarchy levels: `L1Id/L1Name` (country), `L2Id/L2Name` (unit), `L3Id/L3Name` (squad), `L4Id/L4Name` (territory), `L5Id/L5Name` (beat/sub-territory)
- Night halt flag: `NightHalt` (blank, `0` or `1`; nonzero marks a halt)

### Correction queue mapping

`dbo.AttendenceTickets` is mapped read-only for the Attendance Corrections tab:

| Screen field | Source |
|---|---|
| Squad | `L3Name` |
| Territory | `L4Name` |
| FOT | `L5Name` |
| Request by | `UserFirstName` / `UserName` |
| Reason | `Problem` |
| Correction for date | `Date` |
| Approved by | `ApprovedByFirstName` / `ApprovedBy` |
| Ticket status | `Status` |

The queue shows the real **1,961 New** and **10,030 Completed** tickets. Status
counts respect the current hierarchy/text/date filters. Empty source values are
shown as `—` or `Not approved`; no value is invented.

### Leave register mapping

`dbo.Leaves` is mapped read-only for the Leaves tab. The source table has no
declared primary key and stores every field as nullable text, including the
dates and workflow code.

| Screen field | Source |
|---|---|
| User ID / user name | `UserName` / `UserFirstName` |
| Role | `RoleName` |
| Unit / squad / territory / FOT | `L2Name` / `L3Name` / `L4Name` / `L5Name` |
| From / to | `FromDate` / `ToDate` (stored as `dd-MM-yyyy`) |
| Purpose | `LeavePurpose` |
| Approved by ID / name | `ApprovedBy` / `ApprovedFirstName` |
| Leave status | `LeaveStatus` (stored numeric text) |
| Approved date | `ApprovedDate` (ISO date-time text) |
| Employee remarks | `Remarks` |
| Approval remarks | `ApprovalRemarks` |

Status codes are mapped to the workflow labels shown in the requested leave
register:

| Stored code | Label | Rows |
|---:|---|---:|
| `0` | Not approved | 100 |
| `1` | Supervisor Approved | 114 |
| `2` | OM Approved | 33 |
| `3` | Finance Approved | 17 |
| `4` | Rejected | 0 |

The source stores only the numeric code; it has no status-label lookup table.
The labels are an application convention based on the requested workflow and
are never written back. Code 4 (Rejected) has no captured rows. The leave
period filter uses overlap semantics: a request is returned when its date range
intersects the selected start/end range. Text filters are case-insensitive and
approver search matches either ID or name.

### Night Halt mapping

A night halt day is a distinct attendance date in the selected period where
`dbo.Attendence.NightHalt` is a nonzero value. The register groups those dates by
`UserName` and displays the stored hierarchy and employee name. The source does
not contain an employee role, so the Role column deliberately shows `—` with an
explanatory note.

### Date behavior

- If no dates are supplied, the API uses the **latest date in the database**, not today's date.
- The frontend initialises its date fields to that latest date.
- The latest date at verification time was **29 September 2026**.
- A single-day filter sends the same start and end date.
- Start after end is rejected and the UI shows a recovery panel instead of misleading zeros.
- Page size is capped at 200 by both validation and the service.

### Status classification

Stored values are preserved. The summary groups known values as follows:

| Stored status | Category |
|---|---|
| `FullDay` | Present |
| `Present` | Present |
| `HalfDay` | Present (also counted as a half-day subset) |
| `StartedWork` | Present (also counted as in-progress subset) |
| `Absent` | Absent |
| `NULL` / blank | Not marked |

Unknown values are returned as `unknown` and are **never silently reclassified**
as present or absent. There is no Leave category in the attendance table. The
separate Leaves tab reads leave requests from `dbo.Leaves`; it does not mix
leave rows into attendance counts.

### Counts

- `employeeCount` is the number of **distinct employees** matching the scope/filter.
- `recordCount`, `presentCount` and `absentCount` are **employee-day record counts**.
- One employee can contribute more than one record across a date range.
- Duplicate employee/date rows are deliberately preserved and visible.
- A row with a blank unit/squad/territory ID remains in the summary and records table, but cannot appear as a hierarchy node. The hierarchy footer states this. This explains why a hierarchy count can be smaller than the all-units snapshot.

The hierarchy counts follow the selected **date range** only. Status and search
filter the snapshot and records. The filter card states this explicitly, so
users are not misled into thinking the hierarchy is status-filtered.

All-time metadata (the latest date, total record/employee counts and status
list) is cached in memory for up to five minutes because the source heap has
no indexes and that one scan is expensive. The cache is primed at startup.
Summary, hierarchy and record queries still run against the current database
state on every filter change.

## REST API

All endpoints are read-only `GET` requests under `http://localhost:8080/api/attendance`.

| Endpoint | Parameters |
|---|---|
| `/meta` | none |
| `/units` | `startDate`, `endDate` (both optional; default to latest date) |
| `/squads` | `unitId` (required), `startDate`, `endDate` |
| `/territories` | `squadId` (required), `startDate`, `endDate` |
| `/records` | `startDate`, `endDate`, `unitId`, `squadId`, `territoryId`, `status`, `search`, `page` (default 0), `size` (default 20, max 200) |
| `/summary` | `startDate`, `endDate`, `unitId`, `squadId`, `territoryId`, `status`, `search` |
| `/corrections` | `squad`, `territory`, `fot`, `requestedBy`, `reason`, `correctionDate`, `approvedBy`, `status`, `page` (default 0), `size` (default 100, max 200) |
| `/leaves` | `unit`, `squad`, `territory`, `fot`, `role`, `purpose`, `userId`, `employeeName`, `approvedBy`, `status` (0-4), `startDate`, `endDate`, `approvedDate`, `page` (default 0), `size` (default 25, max 200) |
| `/night-halt` | `squad`, `territory`, `fot`, `userId`, `name`, `startDate`, `endDate`, `page` (default 0), `size` (default 25, max 200) |
| `/employee-stats` | `startDate`, `endDate` (max 92 days; defaults to the latest date) — per-employee aggregates for the HR/Admin views |
| `/users` | none — the admin user directory (one row per employee, cached 30 minutes) |

Dates use `yyyy-MM-dd`. Status and search matching are case-insensitive. The
blank-status filter is sent as `__BLANK__`.

Examples:

```powershell
Invoke-RestMethod "http://localhost:8080/api/attendance/meta"
Invoke-RestMethod "http://localhost:8080/api/attendance/records?startDate=2026-09-29&endDate=2026-09-29&page=0&size=20"
Invoke-RestMethod "http://localhost:8080/api/attendance/units?startDate=2026-09-23&endDate=2026-09-29"
Invoke-RestMethod "http://localhost:8080/api/attendance/corrections?status=New&squad=BHOPAL&page=0&size=25"
Invoke-RestMethod "http://localhost:8080/api/attendance/leaves?status=3&page=0&size=25"
Invoke-RestMethod "http://localhost:8080/api/attendance/leaves?startDate=2026-09-28&endDate=2026-10-01&page=0&size=25"
Invoke-RestMethod "http://localhost:8080/api/attendance/night-halt?startDate=2026-09-28&endDate=2026-10-04&page=0&size=25"
```

The night-halt API rejects a range longer than **62 days** so the unindexed
legacy table is not scanned without a bound.

Validation and API errors are returned as Spring `ProblemDetail` JSON.

## Tests and builds

Run the backend tests:

```powershell
Set-Location "C:\Users\I2VDEV03\Desktop\Attendance Module\AttendanceManagementSystem\backend"
.\mvnw.cmd test
```

Expected result: **49 tests, 0 failures, 0 errors**. The suite covers:

- Spring MVC parameter validation, ProblemDetail responses, CORS and the 404 route.
- Unit/summary/status mapping with mocked services.
- Status classification, including unknown and blank values.
- Correction stats, filter options, row mapping and filter specifications.
- Leave status mapping, overlapping date filters, stats, options, paging and invalid ranges.
- Night halt aggregation, deduplication, hierarchy search, pagination bounds and the 62-day range guard.
- Employee statistics for the HR/Admin views (distinct present/full/night-halt days, kilometre parsing, the 92-day range guard) and the blank-hierarchy record filter.
- The admin user directory (aggregation, date parsing, sorting, caching) against H2 and its MockMvc controller.
- Repository filters, paging, hierarchy projections, leave mappings, night halt projections and employee-stats aggregation using H2 with a dedicated test schema.

The tests never use SQL Server or the production database.

Build the frontend:

```powershell
Set-Location "C:\Users\I2VDEV03\Desktop\Attendance Module\AttendanceManagementSystem\frontend"
npm run build
```

Expected result: Vite completes successfully and writes `frontend/dist/`.

Run the production preview after a build:

```powershell
npm run preview
```

Open `http://localhost:4173`. The default CORS list already includes this preview origin. If you use a different port, update `CORS_ALLOWED_ORIGINS` and restart the backend.

Build the backend jar:

```powershell
Set-Location "C:\Users\I2VDEV03\Desktop\Attendance Module\AttendanceManagementSystem\backend"
.\mvnw.cmd clean package
```

To run the resulting jar with Windows auth, include the same native arguments:

```powershell
java -Djava.library.path="native\x64" --enable-native-access=ALL-UNNAMED -jar "target\attendance-management-backend-1.0.0.jar"
```

## Verification summary

Full results and commands are in [docs/VERIFICATION.md](docs/VERIFICATION.md).
Highlights from the final verification:

- `.\mvnw.cmd test`: 49 tests passed.
- `npm run build`: production build passed.
- Login gate verified at 1920×966 and 390×844: wrong credentials stayed on `/login` with an error, `Admin` / `AdminI$V` restored the requested protected route, reload persisted the session and sign-out returned to `/login` with the session cleared.
- Profile menu verified: opening the topbar profile showed the Admin header, THEME options and Sign out; outside click closed it, Red · Black updated the theme, Green restored the default and menu sign-out returned to `/login`.
- Real SQL Server API calls returned 167,421 attendance rows all-time, 11,991 correction tickets (1,961 New / 10,030 Completed) and a night halt week covering 715 employees, 69 with halts and 96 halt days.
- The live leave register returned 264 requests (100 not approved / 114 supervisor / 33 OM / 17 finance / 0 rejected); squad `RAYALASEEMA` returned 106 and `status=3` returned 17.
- Correction filtering by status and squad was exercised against live data; BHOPAL + New returned 116 requests.
- Hierarchy drill-down tested through **West 1 → BHOPAL → Guna**; 13 Guna records loaded with filter chips.
- Search by name and employee ID, `Absent` and `Not marked` status filters, page size 50, pagination, empty state, error/retry, date validation and latest-day recovery were tested.
- The Leaves route rendered 25 live rows, the five status tabs, finance filtering (17 rows), squad filtering (`RAYALASEEMA`, 106 rows), the request-detail dialog and the mobile layout. Night Halt rendered the latest Monday–Sunday week without inventing a role.
- Night Halt was redesigned to the requested list/detail flow: the list header shows the red record count, Month and range chip; the action opens an employee date table with All/Marked/Unmarked filters; the confirmation modal appears for Mark Night Halt and the read-only notice is shown instead of writing.
- The global loading overlay is active: it was verified during initial boot and during a paused Night Halt API request (blurred page, centered 152×140 i2v `LOADING..` card, automatic dismissal when the response arrived).
- The topbar date/status chips were removed; six routes were scanned for the removed labels with 0 matches and no browser console errors.
- Day view header verified: `664/679 Present`, Day/HR/Admin switcher with all three views clickable, Insights popover with a 97% present rate and 7 metrics, and the `UNIT / SQUAD · EMP · PRESENT · ABSENT` hierarchy with percent pills plus territory pin badges (BHOPAL 8, PUNE 9, Chhindwara 7, Jabalpur 6).
- Other employees: the pill shows `plus 9 other employees present` (blank Unit/Squad rows) and opens a list with the role/status filters — `Other employees · 9/9 present`, 9 real rows, Absent filter → empty state.
- HR view: September 2026 → `01 Sept – 29 Sept`, 29 month days / 4 Sundays / 1,405 night halts, present-day buckets summing to 787 employees, 11 searchable columns, `Showing 1–100 of 787`, name search `ajay` → 9 rows, and `attendance-hr-2026-09-01-to-2026-09-29.xlsx` downloaded.
- Admin view: same period with Full days / Night halts / Travelled kms columns (first row 215 km), one Excel export, and no Month-days card.
- Period validation: a custom range longer than 92 days is rejected with a clear message; 01–30 Sept loads normally. Mobile HR view has no page overflow.
- Admin module verified end to end: the tabs (User management / User directory / Products / Geo / Lookups) and the left sections (Users / Roles / Modules / Features / Role features) render; the Users header shows `1,111 Users · 7 Roles` with chips (Field Officer 67, Supervisor 9, Head Office 2), the status switch (792 active · 319 inactive) and checks (No role 1,028 · No unit/squad 20 · Seen on latest day 672); role chip → 67 rows, Inactive → 319, Role-name column filter → 67; Excel exported `admin-users-2026-09-29.xlsx` (57,417 bytes); Add/Edit User and Add/Edit Role modals open with **Save disabled** and the source-system note; Roles shows 7 roles / 83 employees; the directory renders 1,111 cards; Products and Lookups show their empty states; Geo drilled Units →8 squads with the `INDIA / West 1` breadcrumb; mobile390 has no page overflow; 0 console errors.
- All employees view verified for 29 Sept 2026: 679 rows, all 11 columns with per-column search (search `a` → 649 rows), Country filter + APPLY (648 rows), Present 664 / Absent 15.
- Excel export verified: `attendance-2026-09-29.xlsx` downloaded (50,231 bytes, valid `PK` zip header); the squad-summary export uses the same path.
- Work-location map verified: 679 work-start and 430 work-end coordinates, 28 OpenStreetMap tiles, clustered markers, zoom/attribution controls and safe popups; the modal closes cleanly and the 390 px layout has no page overflow.
- Placeholder routes, 404, keyboard/mobile navigation and responsive layout were tested.
- Mobile page overflow: none. Tables scroll inside their card; the Night Halt table measured 905 px and the Leaves table 1,742 px inside a 364 px viewport.
- Browser console: no application warnings or errors in the final desktop/mobile runs.

## Screenshots

| Desktop | Mobile |
|---|---|
| ![Login](docs/screenshots/login.png) | ![Mobile login](docs/screenshots/login-mobile.png) |
| ![Profile menu](docs/screenshots/profile-menu.png) | ![Loading overlay](docs/screenshots/loading-overlay.png) |
| ![Attendance](docs/screenshots/attendance.png) | ![Mobile attendance](docs/screenshots/mobile.png) |
| ![Other employees](docs/screenshots/other-employees.png) | ![HR view](docs/screenshots/attendance-hr.png) |
| ![Admin view](docs/screenshots/attendance-admin.png) | ![Mobile HR view](docs/screenshots/attendance-hr-mobile.png) |
| ![All employees](docs/screenshots/all-employees.png) | ![Work locations map](docs/screenshots/attendance-map.png) |
| ![Correction queue](docs/screenshots/corrections.png) | ![Night halt list](docs/screenshots/night-halt-list.png) |
| ![Night halt detail](docs/screenshots/night-halt-detail.png) | ![Night halt confirmation](docs/screenshots/night-halt-confirm.png) |
| ![Leave register](docs/screenshots/leaves.png) | ![Leave request detail](docs/screenshots/leaves-modal.png) |
| ![Admin users](docs/screenshots/admin-users.png) | ![Admin users mobile](docs/screenshots/admin-users-mobile.png) |
| ![Add user form](docs/screenshots/admin-add-user.png) | ![Edit role form](docs/screenshots/admin-role-form.png) |
| ![Admin roles](docs/screenshots/admin-roles.png) | ![Admin directory](docs/screenshots/admin-directory.png) |

More images: [Home](docs/screenshots/home.png) · [Territory focus](docs/screenshots/territory.png) · [Mobile profile menu](docs/screenshots/profile-menu-mobile.png) · [Mobile leave register](docs/screenshots/leaves-mobile.png) · [Mobile night halt list](docs/screenshots/night-halt-list-mobile.png) · [Admin geo](docs/screenshots/admin-geo.png) · [Edit user form](docs/screenshots/admin-user-form.png)

The screenshots show rows from the supplied database and therefore contain
real employee names. Review or replace them before publishing the repository
outside your organisation.

## Troubleshooting

### Port already in use

```powershell
Get-NetTCPConnection -LocalPort 8080 -State Listen | Select-Object LocalAddress,LocalPort,OwningProcess
Get-NetTCPConnection -LocalPort 5173 -State Listen | Select-Object LocalAddress,LocalPort,OwningProcess
```

Stop only the process you started:

```powershell
Stop-Process -Id <PID>
```

### Windows authentication / native DLL error

If the backend reports that integrated authentication is unavailable, confirm
that `backend\native\x64\mssql-jdbc_auth-13.6.1.x64.dll` exists and that the app
was started from the `backend` directory with `.\mvnw.cmd spring-boot:run`.
The `pom.xml` adds the DLL directory automatically. If you run the jar manually,
include `-Djava.library.path="native\x64"` as shown above.

Check that the SQL Server service is running and that Windows Authentication
can read `AttendanceManagementDB`.

### SSL / certificate error

The default URL includes `trustServerCertificate=true` for the local server.
For a different server, use your organisation's certificate policy rather than
disabling trust checks in production.

### Schema validation error

The app validates the real table names, column names and types at startup. If
Hibernate reports a missing table or column, verify that `DB_URL` points at the
correct database. This project intentionally cannot create or repair the
schema.

### CORS error

The backend only allows local frontend origins on ports 5173 and 4173. If Vite
prints a different port, add the exact origin:

```powershell
$env:CORS_ALLOWED_ORIGINS = "http://localhost:5173,http://127.0.0.1:5173,http://localhost:4173,http://127.0.0.1:4173,http://localhost:5174"
.\mvnw.cmd spring-boot:run
```

### First request is slow

`dbo.Attendence` is a 64-column heap with **no indexes** (verified with
`sys.indexes`). The read-only constraint for this project meant no indexes were
created. The first cold scan can take several seconds; a background warm-up
runs after startup and primes a five-minute in-memory metadata cache. The UI
shows loading states while filtered queries run. Warm requests are much
faster. If indexes are approved later, that is a separate DBA change and must
not be done by this application.

### `npm.ps1 cannot be loaded` execution-policy error

Use the Windows command shim:

```powershell
npm.cmd install
npm.cmd run dev
```

### API is unreachable

Check that the backend terminal is still running and open
`http://localhost:8080/api/attendance/meta` in a browser. The frontend error
state has a **Retry** button after the backend is available.

## Limitations

- Only the Attendance module is functional; Expense, HR Supplies, Activities, Demo, Map and Admin are placeholders by design.
- `dbo.Leaves` stores the workflow stage as a numeric code. The screen maps codes 0–4 to the requested workflow labels; no labels are stored in or written to the source table.
- Night Halt Role is shown as `—` because the attendance export contains no employee role field.
- The login is a frontend access gate only: it protects the workspace UI and persists a local session, but the read-only API remains reachable without logging in. There is no server-side authentication or role management; do not expose the app publicly without adding security.
- No database write, edit, delete or bulk-import operations. Excel downloads are generated in the browser from data that is already loaded.
- The Admin Add/Edit User and Add/Edit Role forms are UI-only: Save is disabled because accounts and roles are managed in the source system.
- No database indexes or schema changes; cold reads depend on SQL Server caching. All-time metadata and night halt periods are cached in memory for up to five minutes; attendance records and correction summaries are always re-queried.
- Blank-hierarchy rows cannot be reached through the hierarchy, although they are included in the snapshot and table. The UI explains this.
- Legacy data anomalies (duplicate rows, mixed-case names, blank statuses, inconsistent hierarchy names) are preserved.
- The frontend has no unit test suite; the API, service and repository layers are covered by JUnit/Mockito/H2, and the UI was verified end-to-end in Chrome.
- The summary/hierarchy classification intentionally does not invent a Leave category or silently guess unknown statuses. Leave requests remain in their own dedicated tab.
- Leave records are loaded and filtered in memory because `dbo.Leaves` has only 264 rows and no usable date type or index. If that source grows substantially, a native SQL Server date conversion/index review would be appropriate.

No Git commit or push was made as part of this work. Use `git status` before
committing if you initialise a repository in this folder.
