# Verification record

Verified on **3 November 2026** in Windows PowerShell against the local
`AttendanceManagementDB` and the actual React/Spring Boot applications. The
core attendance, correction and night halt browser/API checks were captured on
2 November 2026; the Leaves checks and final full test/build were verified on
3 November 2026.

## 1. Backend tests

Command:

```powershell
Set-Location "C:\Users\I2VDEV03\Desktop\Attendance Module\AttendanceManagementSystem\backend"
.\mvnw.cmd test --no-transfer-progress
```

Result:

```text
Tests run: 49, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

Breakdown:

| Test class | Tests |
|---|---:|
| `AttendanceControllerTest` | 8 |
| `AttendanceRepositoryTest` | 8 |
| `AttendanceServiceTest` | 6 |
| `AttendanceStatusClassifierTest` | 4 |
| `AttendanceTicketRepositoryTest` | 2 |
| `CorrectionServiceTest` | 2 |
| `EmployeeStatsControllerTest` | 2 |
| `EmployeeStatsServiceTest` | 4 |
| `LeaveControllerTest` | 2 |
| `LeaveRepositoryTest` | 1 |
| `LeaveServiceTest` | 4 |
| `NightHaltServiceTest` | 3 |
| `UserDirectoryControllerTest` | 1 |
| `UserDirectoryServiceTest` | 2 |

The controller tests use MockMvc and a mocked service. The repository tests use
in-memory H2 with `test-schema.sql`; they do not connect to SQL Server. The
production database was never used by the test run. The employee-stats tests
cover the HR/Admin aggregation (distinct present/full/night-halt days), the
kilometre parsing, the92-day range cap and the blank-hierarchy filter. The
user-directory tests cover the admin aggregation (min/max dates, row counts,
sorting and caching) and its controller.

## 2. Production frontend build

Command:

```powershell
Set-Location "C:\Users\I2VDEV03\Desktop\Attendance Module\AttendanceManagementSystem\frontend"
npm run build
```

Result: Vite 8.3.5 transformed 2,083 modules and completed successfully,
writing `dist/index.html`, a 120.04 kB CSS bundle, a 442.65 kB main JavaScript
bundle plus lazy chunks for the map (186.84 kB) and the Excel writer
(70.71 kB), and the Manrope font assets. The production preview server then
served the built app with HTTP 200. `npm audit` reports 0 vulnerabilities.

## 3. Real API verification

The backend started successfully against SQL Server. Hibernate schema
validation (`ddl-auto=validate`) passed because the application served API
requests.

| Check | Result |
|---|---|
| `/api/attendance/meta` | `minDate=2010-01-01`, `latestDate=2026-09-29`, `recordCount=167,421`, `employeeCount=1,111`, 6 status options |
| Latest-day records | 679 rows / 672 distinct employees |
| Latest-day units | West 1 336 employees / 338 records; SOUTH UNIT 1 190 / 192; WEST 2 139 / 142 |
| Zero-record hierarchy fix | West 1 now returns 8 squads and BHOPAL returns 8 latest-day territories instead of 20 historical empty territories |
| Detail end-to-end | West 1 → BHOPAL → Guna returned 13 records and 13 employees |
| Name search | `PAWAR` returned 8 matching rows on the latest day |
| ID search | `1WZ014` returned 1 row, PRAVIN PAWAR |
| Status filter | `Absent` returned only Absent rows; `__BLANK__` on 31 January 2026 returned 514 "Not marked" rows |
| Page size | 50 rows returned, summary text `Showing 1–50 of 679 records` |
| Pagination | page 2 returned `Showing 21–40 of 679 records` with default size 20 |
| Invalid range | UI blocked the request and showed `The start date must be on or before the end date.` |
| Latest-day recovery | Recovery button restored 2026-09-29 and reloaded data |
| Date range | 2026-09-23 to 2026-09-29 returned 4,466 records |
| CORS preflight | `http://localhost:5173` and `http://localhost:4173` allowed; methods GET/OPTIONS |
| Metadata cache | Warm-up completed in 17.1 s; the first cached API call returned in 435 ms, the second in 11 ms |
| Missing required parameter | HTTP 400 ProblemDetail with `Missing parameter` and `unitId` detail |
| Unknown route | HTTP 404 ProblemDetail |
| Corrections all | `totalElements=11,991`, stats `New=1,961`, `Completed=10,030`; 16 squad, 112 territory and 478 FOT options |
| Corrections filtered | `status=New&squad=BHOPAL` returned 116 requests; stats respected the squad filter (`total=1,285`, New 116, Completed 1,169) |
| Correction date + status | `correctionDate=2026-09-27&status=Completed` returned 1 request; stats for that date were 8 total / 7 New / 1 Completed |
| Correction requester search | `requestedBy=anil&status=New` returned 2 matching requests |
| Night halt week | Monday–Sunday 2026-09-28 to 2026-10-04 returned 715 employees, 69 employees with halts and 96 total halt days |
| Night halt search | `name=ravi` returned 12 matching employee rows |
| Night halt guard | A range longer than 62 days was rejected with an `InvalidFilterException` ProblemDetail |
| Leaves all | `totalElements=264`, `totalPages=11` at the default page size of 25; stats `Not approved=100`, `Supervisor Approved=114`, `OM Approved=33`, `Finance Approved=17`, `Rejected=0` |
| Leaves finance stage | `status=3` returned 17 requests, all labeled Finance Approved |
| Leaves rejected stage | `status=4` returned 0 requests, matching the source count |
| Leaves squad filter | `squad=RAYALASEEMA` returned 106 requests; stage counts were 20 / 53 / 25 / 8 / 0 |
| Leaves employee search | `userId=1WZ313` returned 1 matching request |
| Leaves date overlap | `startDate=2026-09-28&endDate=2026-10-01` returned 5 overlapping requests |
| Leaves approver search | `approvedBy=Hitesh` matched either approver ID or name and returned 3 requests |
| Leaves invalid range | HTTP 400 ProblemDetail: `startDate must be on or before endDate.` |
| Leaves source quality | All 264 `FromDate`/`ToDate` pairs parse with format 105; 0 invalid or reversed pairs; coverage 2026-03-14 to 2026-10-01 |

The leave source contains 100 / 114 / 33 / 17 rows for codes 0 / 1 / 2 / 3
and none for code 4. Hibernate validation passed against the real 32-column
`dbo.Leaves` heap. No write statement was executed.

## 4. Browser verification

The attendance workspace was exercised in installed Google Chrome through
Playwright on 27 October 2026, at 1920×1200 desktop and 390×844 mobile. The
correction and night halt pages were re-verified on 2 November 2026 with
headless Chrome driven over the DevTools Protocol at 1440×1150 and 390×844.
The Leaves page was verified on 3 November 2026 at the same sizes.

Final attendance-workspace checks:

```text
META_REQUESTS 1
UNITS WEST 1 | SOUTH UNIT 1 | WEST 2
ID_SEARCH_ROWS 1
BLANK_COUNT 514 records
BLANK_STATUS_LABELS Not marked
PAGE_SIZE_ROWS 50
PAGE_SIZE_LABEL Showing 1–50 of 679 records
EMPTY_STATE_TITLE No attendance records found
DRILL_CHIPS Unit: West 1 | Squad: BHOPAL | Territory: Guna
ALL_TERRITORIES_CHIPS Unit: West 1 | Squad: BHOPAL
ALL_UNITS_CHIPS 0
RECORD_ERROR_TITLE Unable to load attendance records
MOBILE_TABS all four labels fit; clientWidth=366, scrollWidth=366
MOBILE_OVERFLOW false
MOBILE_TABLE_HINT_VISIBLE true
MOBILE_NAV_OPEN 1 / closed 0 after Escape
NO_DESKTOP_WARNINGS
NO_MOBILE_WARNINGS
```

Additional route checks:

- Menu order: Home, Attendance, Expense, HR Supplies, Activities, Demo, Map, Admin.
- Attendance sub-tabs: Attendance, Attendance Corrections, Leaves, Night Halt.
- Remaining placeholder pages and the 404 page render their own content.
- Mobile sidebar opens with the menu button and closes with Escape.
- Desktop page has no horizontal overflow.
- Mobile page has no page-level horizontal overflow; the attendance table scrolls horizontally by design and displays a hint.
- Error/retry was tested by aborting only `/records`; the records area showed an error with Retry while the rest of the page stayed usable. After the route was restored, Retry returned HTTP 200 and rendered 20 actual rows with the error panel removed.

Correction and night halt checks on 2 November 2026:

```text
CORRECTIONS_ROWS 100 (default page size)
CORRECTIONS_COUNT 11,991 records
CORRECTIONS_TABS All 11,991 | New 1,961 | Completed 10,030
CORRECTIONS_STATUS_COLUMN visible
CORRECTIONS_HORIZONTAL_SCROLL false at 1440px
NIGHT_HALT_ROWS 25 (default page size)
NIGHT_HALT_COUNT 715 records
NIGHT_HALT_WEEK 28-09-2026 → 04-10-2026
NIGHT_HALT_STATS 69 employees with halts / 96 halt days
NIGHT_HALT_MODAL opened with employee hierarchy and read-only note (superseded by the 3 November inline detail view below)
NIGHT_HALT_MODAL_BOUNDS top 416 / bottom 734 inside 1150px viewport (superseded)
NIGHT_HALT_MODAL_BACKDROP covers the full viewport; body scroll locked (superseded)
NIGHT_HALT_ROLE shown as a dash with the source explanation
MOBILE_NIGHT_HALT_TABLE client 364 / scroll 905, contained in its card
MOBILE_TOOLBAR_DIRECTION column
NO_CORRECTIONS_WARNINGS
NO_NIGHT_HALT_WARNINGS
NO_MOBILE_WARNINGS
```

Leaves checks on 3 November 2026:

```text
LEAVES_ROWS 25 (default page size)
LEAVES_COUNT 264 requests
LEAVES_TABS All 264 | Not approved 100 | Supervisor Approved 114 | OM Approved 33 | Finance Approved 17 | Rejected 0
LEAVES_PAGINATION Showing 26–50 of 264 records after Next; first serial 26
LEAVES_FINANCE_TAB 17 rows, all Finance Approved
LEAVES_REJECTED_TAB 0 rows and "No leave requests match these filters"
LEAVES_SQUAD_FILTER RAYALASEEMA; 106 requests; tabs 20 / 53 / 25 / 8 / 0
LEAVES_APPROVER_FILTER spans the two approver columns
LEAVES_MODAL opened with hierarchy, leave period, purpose, approver fields, remarks and read-only note
LEAVES_MODAL_BOUNDS top 345 / bottom 805 inside 1150px viewport
LEAVES_MODAL_BACKDROP covers the full viewport; body overflow hidden
LEAVES_TABLE client 1107 / scroll 1780, contained in its card; page overflow false
MOBILE_LEAVE_TABLE client 364 / scroll 1742, contained in its card
MOBILE_PAGE_OVERFLOW false at 390px
MOBILE_LEAVE_TOOLBAR column
MOBILE_LEAVE_STATUS_TABS client 336 / scroll 336 (wrapped, all statuses visible)
NO_LEAVES_WARNINGS
NO_MOBILE_WARNINGS
```

The correction table fits its card at 1440 px without page or table overflow.
The Leaves table intentionally scrolls horizontally inside its card, while the
page itself does not. On mobile the toolbar stacks and the five leave-status
chips wrap so every stage remains visible.

Login gate checks on 3 November 2026, driven over the Chrome DevTools Protocol
at 1920×966 desktop and 390×844 mobile:

```text
LOGIN_ROUTE /login rendered the GroundOps card with Admin prefilled and 8 password bullets
LOGIN_FONTS h1 22px, subtitle 13px, input 14px, Login button 14px (compact sizing)
LOGIN_DESKTOP_CARD x 760 / y 271 / 400 × 443; username input y 475, password input y 557, Login button y 634
LOGIN_WRONG_PASSWORD stayed on /login with "Invalid username or password." and no session stored
LOGIN_PROTECTED_REDIRECT /attendance/leaves redirected an unauthenticated visitor to /login
LOGIN_SUCCESS Admin / AdminI$V returned to /attendance/leaves with the app shell and local session
LOGIN_PERSISTENCE reloading /attendance/leaves kept the authenticated shell
LOGIN_SIGN_OUT returned to /login and removed the stored session
LOGIN_MOBILE_CARD x 14 / y 237 / 362 × 369 (44px fields, 42px button); page scrollWidth 390 with no horizontal overflow
NO_LOGIN_WARNINGS
```

The login is a client-side access gate for the UI. The read-only REST API was
not given a server-side session or authorization layer.

Profile-menu checks on 3 November 2026 at 1920×966 and 390×844:

```text
PROFILE_TRIGGER topbar profile button exposes aria-haspopup=menu and aria-expanded
PROFILE_DESKTOP_MENU x 1610 / y 55 / 276 × 245; Admin header, THEME label, Green (default), Red · Black and Sign out visible
PROFILE_FONTS name 14px, role 10.5px, theme/sign-out labels 12px (compact sizing)
PROFILE_GREEN_SELECTED Green (default) row checked with the green checkmark
PROFILE_RED_THEME Red · Black set data-theme=red-black and kept the menu open
PROFILE_GREEN_RESTORE Green (default) restored data-theme=green
PROFILE_OUTSIDE_CLOSE pointerdown outside the menu removed the dropdown
PROFILE_MENU_SIGN_OUT returned to /login and cleared the stored session
PROFILE_MOBILE_MENU x 98 / y 56 / 280 × 226; page scrollWidth 390 with no horizontal overflow
NO_PROFILE_WARNINGS
```

Night Halt redesign checks on 3 November 2026 at 1920×1000 desktop and 390×844 mobile:

```text
NIGHT_HALT_LIST_TITLE Night Halt + red count pill 715 + records
NIGHT_HALT_LIST_PERIOD Month=2026-09; range chip 28-09-2026 → 04-10-2026
NIGHT_HALT_LIST_ROWS 25 rows at the default page size; S No through Actions columns and header search inputs visible
NIGHT_HALT_LIST_FONTS title 20px, table body 13px, table header 11px (normal sizing)
NIGHT_HALT_DETAIL Opens from the pencil action for Bhushan Bhaskar (1WZ770), squad Amravati
NIGHT_HALT_DETAIL_FILTERS All 7 | Marked 0 | Unmarked 2; total badge 0 night halts / 7 days
NIGHT_HALT_DETAIL_ROWS 7 dated rows with real statuses (FullDay, StartedWork, No record) and Sunday highlighted red
NIGHT_HALT_CONFIRM Modal title Confirm Night Halt; body asks about 28 Sept 2026; Cancel and Mark buttons present
NIGHT_HALT_NOTICE Mark closed the modal and showed "Night halt marking is not enabled in this workspace. No change was saved."; no POST was sent
NIGHT_HALT_BACK Back returned to the list without changing the route
MOBILE_NIGHT_HALT_LIST scrollWidth 390 / innerWidth 390; no horizontal page overflow
NO_NIGHT_HALT_WARNINGS
```

Global loading overlay checks on 7 November 2026, with a Night Halt API request
paused through the Chrome DevTools Protocol (the overlay was briefly removed in
error and restored at the user's request):

```text
BOOT_OVERLAY seen on the first paint with the text "Loading.."
OVERLAY_TRIGGER shown while an in-flight /api/attendance request was paused
OVERLAY_CONTENT i2v logo (/i2v-logo.png) + "LOADING.." inside the centered card
OVERLAY_CARD 152 × 140 px, 14px radius, white surface, soft shadow
OVERLAY_BACKDROP blurred page background: blur(8px) and rgba(255,255,255,0.74)
OVERLAY_A11Y role=status, aria-live=polite, aria-busy=true
OVERLAY_DISMISS removed automatically after the response continued; table rows rendered
NO_OVERLAY_WARNINGS
```

UI label checks on 3 November 2026 (the topbar date chip and status pill were removed):

```text
TOPBAR_CONTENT breadcrumb + profile only; no date chip and no status pill
ROUTES_SCANNED /, /attendance, /attendance/corrections, /attendance/leaves, /attendance/night-halt, /expense
LEGACY_LABEL_MATCHES 0 matches for the removed labels in the rendered page text on every route
TOPBAR_CHIPS 0 occurrences of .data-date-chip, .readonly-pill or .toolbar-readonly
LIVE_MODULE_PILL removed from the Attendance page header (0 .module-chip elements; no "live module" text on the page)
ATTENDANCE_HEADER_DESCRIPTION removed; the Attendance header now renders only the eyebrow and title (checked in the DOM on /attendance)
BROWSER_CONSOLE no errors or warnings during the scan
```

Day view, All employees, Excel and map checks on 6 November 2026 at 1920×1080
and 390×844, driven over the Chrome DevTools Protocol:

```text
DAY_HEADER 29-09-2026 · 664/679 Present · All employees button
VIEW_SWITCHER Day view active; HR view and Admin view rendered disabled ("Coming soon")
INSIGHTS_POPOVER opened with a 97% present rate and 7 metric tiles; closes on X/Escape/outside click
HIERARCHY_HEAD UNIT / SQUAD | EMP | PRESENT | ABSENT
HIERARCHY_SQUADS West 1 expanded: percent pills + territory pin badges (BHOPAL 8, PUNE 9, Chhindwara 7, Jabalpur 6)
ALL_EMPLOYEES_ROWS 679 rows loaded for 29-09-2026 in pages of 200; 25 shown per page
ALL_EMPLOYEES_COLUMNS #, Squad, Territory, FOT, User id, User name, Role name, Attendance Status, Duration, Sign-in, Sign-off — each with its own search box
COLUMN_SEARCH User-name search "a" narrowed679 →649 rows
SIDEBAR_FILTER Country = INDIA + APPLY narrowed to648 rows; APPLY disables when nothing changed
EXCEL_ROWS attendance-2026-09-29.xlsx downloaded (50,231 bytes, "PK" zip header)
MAP_OPEN Work-start mode showed679 locations with28 OpenStreetMap tiles, clusters, zoom and attribution
MAP_END_MODE Work-end mode showed430 locations (the rows with a captured punch-out coordinate)
MAP_SAFETY popups are built with textContent (no HTML injection); non-numeric/blank coordinates are skipped
MOBILE_DAY_VIEW scrollWidth390 / innerWidth390; header wraps to186 px; no page overflow
BROWSER_CONSOLE no errors or warnings in any step
```

Other-employees, HR view and Admin view checks on 6 November 2026 at 1920×1080
and 390×844, driven over the Chrome DevTools Protocol:

```text
OTHER_EMPLOYEES_PILL day header shows "plus 9 other employees present" with the explanatory tooltip and opens the list
OTHER_EMPLOYEES_MODAL "Other employees · 9/9 present"; Role select (All roles / No role recorded), All|Present|Absent tabs, "9 shown · 9 present", columns ID/Name/Role/Unit/Squad, 9 real rows
OTHER_EMPLOYEES_FILTER Absent → 0 rows + empty state; known roles come from dbo.Leaves (HIMANSHU: Project officer, RAKIBUL ISLAM: Head Office)
HR_VIEW switcher active; Month mode; September 2026 → 01 Sept – 29 Sept; 2 Excel buttons
HR_STATS Month days 29 · Sundays 4 · Holidays — · Night halts 1405; buckets 35 / 27 / 27 / 30 / 360 / 308 = 787 employees
HR_TABLE 11 columns (# … Approved leaves), each with its own search box; page size 100 → "Showing 1–100 of 787"
HR_SEARCH name search "ajay" → Showing 1–9 of 9
HR_EXPORT attendance-hr-2026-09-01-to-2026-09-29.xlsx downloaded
ADMIN_VIEW switcher active; 1 Excel button; no Month-days card; columns … Full days / Night halts / Travelled kms; first row Travelled kms 215
PERIOD_VALIDATION Custom 2026-01-01 → 2026-06-01 rejected with "Choose a period of 92 days or fewer."; 01–30 Sept loads rows
VIEW_SWITCH_BACK Day view restored the day header
MOBILE_HR_VIEW scrollWidth390 with no page overflow; the distribution strip scrolls inside its card
BROWSER_CONSOLE no errors or warnings
```

Notes on the HR/Admin columns: `SUNDAYS` is the number of Sundays inside the
selected period (identical on every row, as in the reference), `HOLIDAYS` shows
`—` because this database has no holiday calendar, `APPROVED LEAVES` sums
approved leave days from `dbo.Leaves` for the period, and `TRAVELLED KMS` sums
the stored `ApprovedKilometers` text (the plain `Kilometers` field is 0 for
almost every row of this export). Both views list the same population (787
employees in September) because this schema has no role column to split them.

Admin module checks on 6 November 2026 at 1920×1080 and 390×844, driven over
the Chrome DevTools Protocol (first `/users` load was a cold 53 s all-time scan,
then cached for 30 minutes):

```text
ADMIN_TABS User management · User directory · Products · Geo · Lookups
ADMIN_SECTIONS Users · Roles · Modules · Features · Role features
USERS_HEADER "Users" + "1,111 Users · 7 Roles"
USERS_CHIPS All 1,111 | Field Officer 67 | Supervisor 9 | Head Office 2
USERS_STATUS_SWITCH All / Active / Inactive → footer "792 active · 319 inactive"
USERS_CHECKS No role recorded 1,028 · No unit/squad 20 · Seen on latest day 672
USERS_COLUMNS #, User name, First name, Last name, Mobile, Role name, Version, DOJ, Resign date, Greythr, Status, Actions (100 rows per page)
USER_STATUS Active/Inactive derived from last attendance vs latest date −30 days (e.g. 1WZ011 last seen 2026-07-06 → Inactive)
FILTERS role chip Field Officer → 67 users; Inactive → 319; Role-name column filter → 67; clear restores1,111
EXCEL_USERS admin-users-2026-09-29.xlsx downloaded (57,417 bytes)
ADD_EDIT_USER modals open with all9 fields prefilled for edit; Save disabled; note "Saving is not enabled in this build — accounts are managed in the source system."; Cancel closes
ROLES "7 Roles · 83 employees"; columns Role / Highest geo level access / Status / Actions; 7 rows; red + button
EDIT_ROLE modal with Role + geo-level select (COUNTRY/UNITS/SQUADS/TERRITORIES/FOT); Save disabled; source-system note
DIRECTORY 1,111 employee cards with real unit · squad, role and last-seen dates
PRODUCTS/LOOKUPS empty states: "No product data in this database" / "No lookup tables in this database"
GEO Units (3) → click West 1 → Squads (8), breadcrumb "INDIA / West 1"
MOBILE_ADMIN scrollWidth390 / innerWidth390; section nav wraps to a row; no page overflow
BROWSER_CONSOLE no errors or warnings
```

### Performance note

`dbo.Attendence` is a 167,421-row, 64-column heap with no indexes. Cold full
scans can take several seconds. During rapid automated filter changes, the
server can briefly have multiple long-running read-only scans. To prevent the
original five-connection pool from timing out, Hikari was raised to 10
connections with a 30-second acquisition timeout. A read-only metadata warm-up
now runs after startup, caches the all-time metadata for five minutes and
populates the SQL Server buffer cache. Normal final runs completed without API
or console errors, but first-load speed still depends on SQL Server cache state.

`dbo.Leaves` is a 264-row heap with no indexes. Its single read-only `SELECT`
is filtered and sorted in memory to avoid relying on lexical ordering of
`dd-MM-yyyy` text. No index or schema change was made to the database.

## 5. Screenshots

Captured from the verified build:

- [Login, desktop](screenshots/login.png)
- [Mobile login](screenshots/login-mobile.png)
- [Profile menu](screenshots/profile-menu.png)
- [Mobile profile menu](screenshots/profile-menu-mobile.png)
- [Loading overlay](screenshots/loading-overlay.png)
- [Night Halt list](screenshots/night-halt-list.png)
- [Night Halt detail](screenshots/night-halt-detail.png)
- [Night Halt confirmation](screenshots/night-halt-confirm.png)
- [Mobile Night Halt list](screenshots/night-halt-list-mobile.png)
- [Home](screenshots/home.png)
- [Attendance, desktop](screenshots/attendance.png)
- [Attendance day view header](screenshots/attendance-day.png)
- [Other employees](screenshots/other-employees.png)
- [HR view](screenshots/attendance-hr.png)
- [Admin view](screenshots/attendance-admin.png)
- [Mobile HR view](screenshots/attendance-hr-mobile.png)
- [All employees](screenshots/all-employees.png)
- [Work locations map](screenshots/attendance-map.png)
- [Territory focus](screenshots/territory.png)
- [Mobile attendance](screenshots/mobile.png)
- [Attendance Corrections](screenshots/corrections.png)
- [Leaves](screenshots/leaves.png)
- [Leave request detail](screenshots/leaves-modal.png)
- [Mobile Leaves](screenshots/leaves-mobile.png)
- [Admin · Users](screenshots/admin-users.png)
- [Admin · Add user form](screenshots/admin-add-user.png)
- [Admin · Edit user form](screenshots/admin-user-form.png)
- [Admin · Roles](screenshots/admin-roles.png)
- [Admin · Edit role form](screenshots/admin-role-form.png)
- [Admin · User directory](screenshots/admin-directory.png)
- [Admin · Geo drill](screenshots/admin-geo.png)
- [Admin · Mobile users](screenshots/admin-users-mobile.png)

## 6. What was not tested

- Internet/public deployment and TLS termination.
- Server-side authentication or authorization; the verified login is a frontend access gate only.
- SQL Server login authentication; Windows Authentication was used.
- Very old browsers; current Chrome was used.
- Automated frontend unit tests; the frontend was verified through browser interaction and a production build.
- A full write path, because the application intentionally has none.
- The leave status labels cannot be independently confirmed from a source lookup table. The source stores numeric codes only; the screen applies the requested workflow labels. No source row currently uses code 4, so a non-empty Rejected rendering was not exercised.
- Night Halt roles, because the attendance source has no employee role column.
