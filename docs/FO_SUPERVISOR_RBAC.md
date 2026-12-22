# FO → Supervisor RBAC mapping

Source: `docs/FO and supervisor tagging.xlsx` (sheet **Tagged Correctly**).

The Excel maps active Field Officers (FOs) to the supervisor of their territory
(L4) or area (L5). The mapping is imported into `dbo.UserDetails.SupervisorId`
and `dbo.UserDetails.SupervisorName`; the RBAC layer then grants each supervisor
visibility of the FOs tagged to them.

## What changed in code

`WorkspaceAccessService` now accepts a comma-separated `SupervisorId`. An FO with
two supervisors is attached to both, so both supervisors see the FO. Unknown or
inactive supervisor IDs are ignored. `ReportManager1` and `ReportManager2` are
treated as additional hierarchy links, and the existing unique-territory
fallback is unchanged.

The change is covered by tests in
`backend/src/test/java/com/attendance/management/security/WorkspaceAccessServiceTest.java`.

## Import

The application database user (`groundops_friend`) is read-only. Run the import
as a database administrator:

1. Open the Azure SQL database `farmer-db-for-ground-ops`.
2. Open **Query editor** (or connect with SSMS/sqlcmd as an administrator).
3. Run `tools/rbac/apply-fo-supervisor-mapping.sql`.

The script:

- inserts all 479 tagged rows, so the script can be re-run when missing or
  inactive FOs are added/reactivated,
- updates only active rows that exist in `dbo.UserDetails` (457 today),
- prints the updated count and a supervisor fan-out summary,
- runs in a transaction and rolls back on error.

The admin version also creates
`dbo.UserDetails_SupervisorBackup_20261208` before updating. The app-user
variant does not create that table; the pre-import values are saved in
`reports/userdetails-supervisor-before-20261208.csv` instead.

After the import, wait up to two minutes for the RBAC directory cache to refresh,
or restart the backend.

## Applied result (2026-12-08)

- 457 active FOs updated; all 457 match the Excel exactly (0 mismatches).
- 466 active FOs now have a supervisor value (457 imported plus 9 that already
  had one and were not in the tagged sheet).
- 9 FOs have two supervisors.
- Supervisor `1WZ286` sees 10 employees (self + 9 tagged FOs).
- Both `1WZ376` and `1WZ578` see 6 employees and the same five Yavatmal FOs
  (`1WZ033`, `1WZ546`, `1WZ571`, `1WZ625`, `1WZ745`), confirming the
  Yavatmal two-supervisor rows work.
- Both `1WZ138` and `1WZ149` see 5 employees and the same four Harda FOs
  (`1WZ100`, `1WZ213`, `1WZ538`, `1WZ729`), confirming the Harda
  two-supervisor rows work.
- Supervisor `1WZ303` sees their own five-person team and does **not** see
  `1WZ033`, so unrelated supervisors remain isolated.
- An unmapped FO sees only themselves, and a Field Officer tagged as a
  supervisor does not receive manager scope.
- Admin still sees all 1,117 employees and 167,488 attendance records.

## Coverage

| Category | Count |
|---|---:|
| Tagged rows in the Excel | 479 |
| Tagged FOs found and active in the database | 457 |
| FOs with at least one valid active Supervisor | 425 |
| FOs whose tagged supervisor is missing, inactive, or not a Supervisor | 32 |
| Tagged FOs missing from the database | 20 |
| Tagged FOs inactive in the database | 2 |

The 32 FOs without a valid supervisor stay self-only until the supervisor record
is fixed. They are listed in
`reports/fo-supervisor-mapping-report.csv`.

## Exceptions

The live database differs from the Excel in these areas:

- 20 tagged FO IDs do not exist in `dbo.UserDetails`.
- 2 tagged FOs are inactive.
- 2 supervisor IDs do not exist (`1WZ803`, `I01046`).
- 1 supervisor is inactive (`I00775`).
- 5 users tagged as supervisors currently have the `Field Officer` role
  (`1WZ790`, `1WZ650`, `1WZ017`, `I00949`, `1WZ370`).
- 115 FOs listed on the Excel **Inactive - Not Touched** sheet are active in the
  database.

The full row-by-row comparison is in
`reports/fo-supervisor-excel-vs-db.csv`. The post-import result is in
`reports/fo-supervisor-import-result.csv` (457 exact matches, 20 not in the
database, 2 inactive).

If the five Field Officers should really be Supervisors, correct their role in
the Admin module (or with a controlled SQL update) and they will immediately see
their tagged FOs. Do not change the role until HR confirms it.

## Verify

Run `tools/rbac/verify-fo-supervisor-mapping.sql` after the import. It returns:

- active FOs with a supervisor,
- supervisor fan-out,
- FOs mapped to an invalid supervisor,
- FOs with two supervisors,
- the backup row count.
