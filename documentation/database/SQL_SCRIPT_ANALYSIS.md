# SQL Script Analysis - FarmerDB Export

Analysis date: 2026-12-11

## Summary

| Item | Value |
|---|---|
| Source script | `D:\i2v\farmerDB\script.sql` |
| Original script modified? | No |
| Size | 4,671,303,514 bytes (4.35 GiB / 4.67 GB) |
| Encoding | UTF-16 LE with BOM |
| Line count | 28,039,134 |
| Character count | 2,279,573,693 |
| Longest line | 392,776 characters (line 11,805,708) |
| Lines over 1 MiB | 0 |
| Batch separator count | 5,605 `GO` batches |
| INSERT statement lines | 523,015 |
| Source database name | `FarmerDB` |
| Declared compatibility level | 170 |
| Declared recovery model | `FULL` |
| Source file paths | `MSSQL17` paths |
| Analysis method | Streaming C# analyzer; the 4.67 GB file was never loaded whole into memory |

The script is a legacy data export plus compact table DDL. It contains 90 user
tables and 523,015 rows of data. It contains no views, stored procedures,
functions, triggers, foreign keys, or user-defined secondary indexes. Business
referential integrity is therefore enforced by the application, not by the
database.

## Script Structure

| Statement category | Count |
|---|---:|
| `CREATE DATABASE` | 1 |
| `ALTER DATABASE` | 35 |
| `USE` | 2 (`master`, `FarmerDB`) |
| `CREATE TABLE` | 90 |
| `ALTER TABLE` | 1 |
| `CREATE VIEW` | 0 |
| `CREATE PROCEDURE` | 0 |
| `CREATE FUNCTION` | 0 |
| `CREATE TRIGGER` | 0 |
| `CREATE INDEX` | 0 |
| `CREATE UNIQUE INDEX` | 0 |
| Primary key clauses | 1 |
| Foreign key clauses | 0 |
| `CREATE DEFAULT` | 0 |
| `CREATE SCHEMA` | 0 |
| `CREATE STATISTICS` | 0 |
| `CREATE SEQUENCE` | 0 |
| `CREATE USER` / `CREATE LOGIN` / `CREATE ROLE` | 0 |

All business tables are in the `dbo` schema.

### Column types

| Declared type | Count |
|---|---:|
| `nvarchar` (mostly `nvarchar(max)`) | 3,129 |
| `sysname` | 1 |
| `bigint` | 2 |
| `datetime2` | 1 |

The business data model is a flattened MongoDB-style export. Most business
columns are nullable `nvarchar(max)`. Multiple rows contain a `__mongo_raw`
column with source JSON.

## Table Inventory

The script creates exactly these 90 user tables:

```text
dbo.ActivityRequestDetails
dbo.ActivityRequestHeaders
dbo.ActivityWalletMapping
dbo.Advances
dbo.Attendence
dbo.AttendenceTickets
dbo.AuditLog
dbo.Brand
dbo.CashBookWebhookRaw
dbo.Crop
dbo.CropActivitiesDueDates
dbo.CropCategory
dbo.Dealer
dbo.Dealers
dbo.DealerVisit
dbo.DemoFarmerMeetings
dbo.Demos
dbo.Expense
dbo.ExpenseMaster
dbo.ExpenseTracker
dbo.Farm
dbo.FarmerCrop
dbo.FarmerCropActivity
dbo.FarmerCropBoundaries
dbo.FarmerFieldVisit
dbo.FarmerRegistration
dbo.FastMoving
dbo.Feature
dbo.FieldDays
dbo.FieldVisit
dbo.FieldVisitChildFields
dbo.FieldVisitFields
dbo.FieldVisitSection
dbo.FinYear
dbo.Flagging
dbo.Form
dbo.FormFields
dbo.FormSection
dbo.FormSubmission
dbo.GeneralActivities
dbo.GeneralTrade
dbo.grethrid
dbo.Holidays
dbo.HSNCodes
dbo.Hybrid
dbo.Icons
dbo.JournalsCollection
dbo.L1
dbo.L2
dbo.L3
dbo.L4
dbo.L5
dbo.Leaves
dbo.Lookup
dbo.LookupCategory
dbo.Module
dbo.Molecule
dbo.MongoMigration_Collections
dbo.new
dbo.NotificationLog
dbo.ObservationForms
dbo.Organiser
dbo.Pack
dbo.PODetails
dbo.POHeader
dbo.Product
dbo.ProductCategory
dbo.Role
dbo.RoleFeatureMapping
dbo.RoleValues
dbo.Seasons
dbo.SectionQuestionsModel
dbo.SeedDemos
dbo.SeedObservationForms
dbo.SeedType
dbo.SoilTests
dbo.Tenants
dbo.Testmonials
dbo.TranslationResource
dbo.Travel
dbo.UserAccessControlMapping
dbo.UserDetails
dbo.UserFeatureMapping
dbo.UserInfo
dbo.userinfoData
dbo.UserRoleMapping
dbo.UserSyncDetails
dbo.Vendors
dbo.VirtualAccountTransactions
dbo.WalletTransactions
```

## Key Constraints

| Item | Result |
|---|---|
| Primary keys | 1: `dbo.MongoMigration_Collections.CollectionName` |
| Foreign keys | 0 |
| User-defined secondary indexes | 0 |
| Identity columns | 0 |
| Default constraints | 1 (declared inline; no `CREATE DEFAULT`) |
| `_id` column behavior | Unique in the inspected data; used by the backend as a JPA identifier |

The SQL Server catalog can show internal/system index and identity rows when
queried without filtering to user tables. Those are not user-created business
objects. The restored target database was verified with user-table joins: the
90 business tables have no secondary indexes and no identity columns.

## Data Inventory

Total business rows: **523,015** across 90 tables.

Largest tables:

| Table | Rows |
|---|---:|
| `Attendence` | 167,421 |
| `NotificationLog` | 164,012 |
| `FormSubmission` | 66,958 |
| `GeneralActivities` | 60,929 |
| `ExpenseTracker` | 33,029 |
| `AttendenceTickets` | 11,991 |
| `UserDetails` | 1,219 |
| `RoleFeatureMapping` | 1,215 |
| `UserAccessControlMapping` | 1,218 |
| `UserRoleMapping` | 1 |
| `Role` | 25 |
| `Feature` | 98 |
| `Module` | 13 |
| `Tenants` | 2 |

Full row counts are listed in Appendix A.

## Schema Characteristics and Application Impact

- `dbo.Attendence` is the central read model. It is a heap with no primary key
  and no secondary indexes. Its 167,421 rows occupied about 1,370 MB in the
  restored local database. The backend maps `_id` as the JPA identifier even
  though the table has no database PK.
- Most query filters use `lower(UserName)`, status grouping, and date ranges.
  Without indexes these operations scan the heap. The backend uses a snapshot
  cache for metadata and warmups in production, but the first scan remains
  expensive on an unindexed local SQL Server.
- The script has no foreign keys, procedures, or triggers, so there is no
  database-side business logic to restore.
- `dbo.UserDetails.Password` is a legacy plain-text comparison field in this
  export. Authentication code compares the supplied password byte-for-byte.
  This is existing legacy behavior and was not changed by the local setup.
- The export contains user identifiers and employee data. Do not publish the
  restored database or the script outside the approved local environment.

## Compatibility Findings

The source metadata targets a newer SQL Server than the local SQL Server 2022
installation:

| Source setting | Local target handling |
|---|---|
| Compatibility level 170 | Changed to 160 (SQL Server 2022 maximum) |
| Recovery model `FULL` | Changed to `SIMPLE` for local development |
| `OPTIMIZED_LOCKING` | Skipped; SQL Server 2022 does not support the option |
| `ACCELERATED_DATABASE_RECOVERY` | Skipped |
| `QUERY_STORE` with `WAIT_STATS_CAPTURE_MODE` | Skipped; not required for restore |
| `ALTER DATABASE ... FILENAME` to `MSSQL17` paths | Skipped; target files were created locally |
| `CREATE DATABASE [FarmerDB]` | Skipped; target database was created explicitly |
| `[FarmerDB]` references | Replaced with `[AttendanceManagementDB]` |

The original source file was never edited. All transformations were applied to
an in-memory/temporary stream during restore.

## Restore Strategy Derived From Analysis

- Split the UTF-16 script on `GO` batch boundaries, not on semicolons.
- Stream batches to SQL Server; do not load the whole file into memory.
- Skip the source `CREATE DATABASE` and source file path statements.
- Keep the original table DDL and INSERT statements.
- Apply the target database name and compatibility/recovery substitutions.
- Verify table count, row count, key constraints, and row equality after load.
- Run `DBCC CHECKCONSTRAINTS` and `DBCC CHECKDB` after restore.

This strategy was used successfully. See `RESTORE_REPORT.md` for results.

## Analysis Limitations

- The analyzer is a streaming text scanner, not a full T-SQL parser. Counts were
  cross-checked against the restored catalog; object counts and table names
  matched.
- The source is a snapshot export. Local row counts are not expected to match
  the current Azure database; Azure was deliberately not queried or modified.
- SQL Server internal catalog rows for indexes and identities are not business
  objects. User-table-filtered verification is reported in the restore report.

## Appendix A - Full Business Row Counts

| Table | Rows |
|---|---:|
| ActivityRequestDetails | 1 |
| ActivityRequestHeaders | 1 |
| ActivityWalletMapping | 47 |
| Advances | 131 |
| Attendence | 167,421 |
| AttendenceTickets | 11,991 |
| AuditLog | 18 |
| Brand | 83 |
| CashBookWebhookRaw | 1,511 |
| Crop | 136 |
| CropActivitiesDueDates | 393 |
| CropCategory | 3 |
| Dealer | 66 |
| Dealers | 95 |
| DealerVisit | 2 |
| DemoFarmerMeetings | 1 |
| Demos | 866 |
| Expense | 1,476 |
| ExpenseMaster | 3 |
| ExpenseTracker | 33,029 |
| Farm | 1 |
| FarmerCrop | 1,749 |
| FarmerCropActivity | 425 |
| FarmerCropBoundaries | 8 |
| FarmerFieldVisit | 32 |
| FarmerRegistration | 1,868 |
| FastMoving | 1 |
| Feature | 98 |
| FieldDays | 9 |
| FieldVisit | 2 |
| FieldVisitChildFields | 1 |
| FieldVisitFields | 12 |
| FieldVisitSection | 2 |
| FinYear | 4 |
| Flagging | 395 |
| Form | 28 |
| FormFields | 312 |
| FormSection | 28 |
| FormSubmission | 66,958 |
| GeneralActivities | 60,929 |
| GeneralTrade | 23 |
| grethrid | 109 |
| Holidays | 12 |
| HSNCodes | 15 |
| Hybrid | 3 |
| Icons | 7 |
| JournalsCollection | 268 |
| L1 | 1 |
| L2 | 3 |
| L3 | 15 |
| L4 | 123 |
| L5 | 850 |
| Leaves | 264 |
| Lookup | 162 |
| LookupCategory | 32 |
| Module | 13 |
| Molecule | 410 |
| MongoMigration_Collections | 96 |
| new | 80 |
| NotificationLog | 164,012 |
| ObservationForms | 84 |
| Organiser | 2 |
| Pack | 106 |
| PODetails | 26 |
| POHeader | 14 |
| Product | 37 |
| ProductCategory | 12 |
| Role | 25 |
| RoleFeatureMapping | 1,215 |
| RoleValues | 132 |
| Seasons | 2 |
| SectionQuestionsModel | 25 |
| SeedDemos | 649 |
| SeedObservationForms | 22 |
| SeedType | 1 |
| SoilTests | 3 |
| Tenants | 2 |
| Testmonials | 2 |
| TranslationResource | 262 |
| Travel | 9 |
| UserAccessControlMapping | 1,218 |
| UserDetails | 1,219 |
| UserFeatureMapping | 5 |
| UserInfo | 462 |
| userinfoData | 10 |
| UserRoleMapping | 1 |
| UserSyncDetails | 1 |
| Vendors | 311 |
| VirtualAccountTransactions | 150 |
| WalletTransactions | 374 |
| **Total** | **523,015** |
