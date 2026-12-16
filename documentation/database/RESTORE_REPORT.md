# GroundOps Local Database Restore Report

Restore date: 2026-12-11

## Executive Summary

The complete `FarmerDB` export script was restored into a local SQL Server
database named `AttendanceManagementDB`. The restore loaded all 90 business
tables and 523,015 rows with no missing or extra tables. Integrity checks
reported no constraint violations and no database corruption.

The local Spring Boot backend was configured to use the restored database with
the `local` profile. Mobile login, workspace RBAC, admin role/feature reads, and
attendance metadata/records/summary reads were verified against the local
database. Azure was not contacted, modified, or deployed to.

One local-only SQL Server performance setting was applied to make the legacy
unindexed attendance heap usable: database scoped `MAXDOP = 1`. This setting is
not part of the restored schema or data and is not applied to Azure.

## Source and Target

| Item | Value |
|---|---|
| Source script | `D:\i2v\farmerDB\script.sql` |
| Source script modified? | No |
| Source database | `FarmerDB` (legacy export) |
| Target SQL Server | Microsoft SQL Server 2022 Developer Edition, 16.0.1000.6 |
| Target host / instance | `I2VLTP06` / default instance `MSSQLSERVER` |
| Authentication used | Windows Authentication |
| Target database | `AttendanceManagementDB` |
| Target data file | `D:\i2v\Groundops\database\sql-data\AttendanceManagementDB.mdf` |
| Target log file | `D:\i2v\Groundops\database\sql-data\AttendanceManagementDB_log.ldf` |
| Initial data size | 8,192 MB |
| Initial log size | 1,280 MB |
| Used data at verification | 3,911.5 MB |
| Used log at verification | 38.9 MB |
| Recovery model | `SIMPLE` |
| Compatibility level | 160 |
| Collation | `SQL_Latin1_General_CP1_CI_AS` |
| Current state | `ONLINE` |

## Restore Method

A temporary streaming restore utility split the UTF-16 script on `GO` batch
boundaries and executed the batches through .NET `System.Data.SqlClient`.
`sqlcmd` was not used because the installed SQLCMD/ODBC 17 client could not
resolve a data source on this workstation.

Adaptations applied only to the restore stream:

1. Skipped the source `CREATE DATABASE [FarmerDB]` batch.
2. Replaced `[FarmerDB]` with `[AttendanceManagementDB]`.
3. Set compatibility level from 170 to 160.
4. Set recovery model from `FULL` to `SIMPLE`.
5. Skipped SQL Server 2025-only database options:
   `OPTIMIZED_LOCKING`, `ACCELERATED_DATABASE_RECOVERY`, `QUERY_STORE`, and
   `WAIT_STATS_CAPTURE_MODE`.
6. Skipped `ALTER DATABASE ... FILENAME` statements pointing at source
   `MSSQL17` paths.
7. Kept all business `CREATE TABLE` and `INSERT` statements unchanged.

No other database was created. The original `script.sql` was not modified.

## Restore Result

| Metric | Result |
|---|---:|
| Restore batches executed | 5,605 |
| Script lines processed | 28,039,134 |
| Elapsed restore time | 892 seconds (14 minutes 52 seconds) |
| Business tables expected | 90 |
| Business tables restored | 90 |
| Missing tables | 0 |
| Extra business tables | 0 |
| Business rows restored | 523,015 |
| Row-count mismatches | 0 |

Key table counts:

| Table | Rows |
|---|---:|
| `UserDetails` | 1,219 |
| `Attendence` | 167,421 |
| `Role` | 25 |
| `Feature` | 98 |
| `Module` | 13 |
| `RoleFeatureMapping` | 1,215 |
| `UserFeatureMapping` | 5 |
| `UserAccessControlMapping` | 1,218 |
| `UserRoleMapping` | 1 |
| `Tenants` | 2 |
| `MongoMigration_Collections` | 96 |

The complete per-table verification is in `farmerdb_restore_verification.txt`
in the temporary operational workspace.

## Schema Verification

| Item | Business-table result |
|---|---|
| Primary keys | 1: `dbo.MongoMigration_Collections.CollectionName` |
| Foreign keys | 0 |
| User-defined secondary indexes | 0 |
| Identity columns | 0 |
| Default constraints | 1 |
| Views / procedures / functions / triggers | 0 |
| `dbo.Attendence` storage | Heap, about 1,370 MB, 167,421 rows |
| `dbo.Attendence` secondary indexes | 0 |

An unfiltered catalog query can report internal SQL Server system index and
identity rows (for example 78 index rows and 5 identity rows in the raw restore
verification query). These are not user business objects. A join against
`sys.tables` confirmed that the 90 restored business tables have no secondary
indexes and no identity columns.

## Integrity Checks

| Check | Result |
|---|---|
| `DBCC CHECKCONSTRAINTS WITH ALL_CONSTRAINTS` | 0 rows |
| `DBCC CHECKDB (... ) WITH NO_INFOMSGS, ALL_ERRORMSGS, MAXDOP = 4` | 0 errors, 0 repairs, 17 seconds |
| Database state after checks | `ONLINE` |
| Corruption found | None |

Operational note: an initial `CHECKDB` attempt without an explicit `MAXDOP`
was terminated by the client timeout after 14:59 (error state 6). The database
was not damaged; the successful rerun above completed normally.

## SSO / Flyway Additions

The source script has no SSO or OAuth tables. The local backend's Flyway
migrations created the additive authentication schema on first local startup:

| Item | Result |
|---|---|
| Flyway migrations applied | 6 (`V1` through `V6`) |
| Additive SSO/OAuth tables | 26 |
| Total user tables now in target | 116 (90 business + 26 SSO/OAuth) |
| Business tables changed by Flyway | 0 |
| SSO signing key metadata rows | 1 |

These tables are local runtime additions, not replacements for the 90 restored
business tables. Examples include `sso_users`, `sso_roles`,
`sso_signing_key_metadata`, `sso_flyway_schema_history`, and the
`oauth2_*` tables.

## Local Backend Configuration

| Item | Value |
|---|---|
| Backend source | `D:\i2v\Groundops\backend\AttendanceManagementSystem\backend` |
| Local profile | `src/main/resources/application-local.properties` |
| Local environment file | `.env.local` (gitignored) |
| Startup script | `start-local.ps1` |
| JDK | `C:\Java\jdk-25.0.1` |
| Local API URL | `http://localhost:8080` |
| Local database URL | JDBC SQL Server, database `AttendanceManagementDB`, Windows integrated security |
| Flyway | Enabled for the local profile |
| Startup warmups | Disabled locally through `APP_WARMUP_ENABLED=false` |
| Snapshot directory | `C:/Users/i2vlt/AppData/Local/Temp/opencode/groundops-local-snapshots` |
| Snapshot TTL | 300,000 ms |

The Azure `.env` was preserved. `start-local.ps1` removes inherited Azure
database variables and refuses to start unless the local URL targets
`AttendanceManagementDB`.

## Local Verification Results

### Health and authentication

| Check | Result |
|---|---|
| `GET /actuator/health` | `UP` |
| Readiness group | `UP` |
| `POST /api/auth/mobile/login` with restored Head Office account | 200; role `Head Office`, roleId `RL000020` |
| `GET /api/auth/me` | 200; active Head Office profile |
| `GET /api/mobile/permissions` | Role `Head Office`, tenant `TE000001`, granted 23, active features 96 |
| `GET /api/mobile/features` | 13 modules |

`POST /api/auth/login` is intentionally administrator-only and returns 401 for
a Head Office account. The mobile app uses `POST /api/auth/mobile/login`; the
admin console uses `/api/auth/login` with an Admin account.

### Admin role and feature reads

A local-only, GET-only admin test JWT was minted from the local signing secret
to verify administrator reads without recording credentials. Results:

| Endpoint | Result |
|---|---|
| `GET /api/admin/roles` | 25 roles |
| `GET /api/admin/features` | 98 features |
| `GET /api/admin/roles/RL000020/features` | Head Office: granted 23 of 98; 96 active features; 13 modules |
| `GET /api/admin/users/RIslam/features` | User permission audit returned role grants, effective permissions, and overrides structure |
| `GET /api/admin/tenants` | 2 tenants |

The admin test token was not stored in the repository or documentation.

### Attendance reads

| Endpoint | Result |
|---|---|
| `GET /api/attendance/meta` | 200; 1.8 seconds; 88 records, 1 employee; range 2026-04-14 to 2026-09-29 |
| `GET /api/attendance/records?page=0&size=10` | 200; 1.0 second; page returned a restored attendance row |
| `GET /api/attendance/summary` | 200; 2.3 seconds; 1 employee, 1 record, 1 in-progress status |

The metadata values are scoped to the signed-in Head Office account, not the
entire 167,421-row attendance table.

## Local SQL Server Performance Note

`dbo.Attendence` is an unindexed heap. On SQL Server 2022, the backend's first
parallel metadata query hung in a parallel exchange wait (`CXSYNC_PORT`) for
over 19 minutes, even though the client had already timed out. Stopping the
backend released the query and the database recovered.

To make the local legacy heap usable without changing the restored schema, the
local database was configured with:

```sql
ALTER DATABASE SCOPED CONFIGURATION SET MAXDOP = 1;
```

After this local setting:

- A serial all-user meta scan equivalent to the backend query completed in
  about 39 seconds.
- The scoped Head Office metadata request completed in 1.8 seconds through the
  backend cache/query path.
- Attendance records and summary requests completed in seconds.

This is a local database scoped configuration only. It is not part of the
restored business schema and was not applied to Azure. The `Attendence` heap
was left unmodified and no local performance indexes were added.

## Safety and Scope

| Requirement | Status |
|---|---|
| Azure database contacted for restore | No |
| Azure database modified | No |
| Deployment performed | No |
| Push performed | No |
| Git commit created | No |
| Original `script.sql` modified | No |
| Additional database created | No; only `AttendanceManagementDB` |
| Local backend and data left available | Yes |

The backend source changes for the local profile, startup helper, and warmup
guards remain uncommitted local development work. No secrets or credentials
were added to the repository documentation.

## Reproduction / Runbook

1. Confirm the target database is online:
   `AttendanceManagementDB` on local `MSSQLSERVER`.
2. Confirm the local database scoped configuration remains `MAXDOP = 1`.
3. Start the backend:
   `powershell -ExecutionPolicy Bypass -File backend\AttendanceManagementSystem\backend\start-local.ps1`
4. Use `POST /api/auth/mobile/login` for the mobile/Head Office flow.
5. Verify health at `http://localhost:8080/actuator/health`.
6. Verify metadata at `GET /api/attendance/meta` with a valid Bearer token.

## Limitations / Follow-ups

- The restored database is a local development copy. It is not a production
  backup and must not be treated as the current source of truth.
- The business tables remain intentionally unindexed, matching the export.
  Local `MAXDOP = 1` is a workaround, not a query-plan fix for production.
- The SSO tables are additive local Flyway state; they do not exist in the
  source script.
- If a full all-employee admin metadata scan is needed frequently, index the
  legacy attendance heap locally in a separate performance change after
  approval; it was not added as part of this restore.

## Completion Checklist

1. Source script identified, measured, and left unmodified.
2. Source schema analyzed: 90 business tables; no views/procedures/functions/triggers/FKs.
3. Source data analyzed: 523,015 rows and per-table counts.
4. Target SQL Server and `AttendanceManagementDB` created locally.
5. Restore adaptations documented and applied without changing the source.
6. All 5,605 batches executed; 90/90 tables restored.
7. All 523,015 business rows restored with no missing or extra tables.
8. Key constraints, business index, and identity inventory verified.
9. `DBCC CHECKCONSTRAINTS` and `DBCC CHECKDB` passed.
10. Additive SSO Flyway schema applied; signing key persisted.
11. Local backend profile, environment, startup script, and JDK configured.
12. Local health, mobile login, and `/api/auth/me` verified.
13. Mobile RBAC, admin roles/features, and attendance meta/records/summary verified.
14. Azure untouched; no deploy, push, commit, or source-script modification; report and analysis saved.
