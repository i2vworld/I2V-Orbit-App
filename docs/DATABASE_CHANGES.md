# Database Changes & Production Dump Guide

Last audited: **24 December 2026**  
Target database: **`farmer-db-for-ground-ops`** (Azure SQL)  
Application login used by backend: **`groundops_friend`**

This document lists every database object, data change, permission and query needed so a production database dump can be restored and used without errors.

> **Important**
> - No existing legacy table columns were altered or dropped.
> - The new feature schema is additive: **Advance workflow tables**, **SupplyRequests** and the **SSO/OAuth tables**.
> - Vendor extended details are **not new columns** — they are stored as JSON in the existing `dbo.Vendors.__mongo_raw` column.
> - The application login `groundops_friend` **cannot CREATE/ALTER tables** (`HAS_PERMS_BY_NAME(...,'CREATE TABLE') = 0`). Run schema scripts as a database administrator / DDL-capable login.
> - Take a backup before running any script.

---

## 1. Quick summary of database changes

| # | Object / change | Type | Required for | Current dev DB | Script / SQL |
|---|---|---|---|---|---|
| 1 | `dbo.AdvanceEvents`, `dbo.AdvanceVendors`, `dbo.AdvanceEventFiles`, `dbo.AdvanceEventActions`, `dbo.AdvanceEventDisbursements`, `dbo.AdvanceVendorPayments`, `dbo.AdvanceVendorPaymentActivities` | **New tables + indexes + permissions** | Advances module | Created 21-Dec-2026 | `tools/advances/apply-advances-schema.sql` (full DDL in Appendix A) |
| 2 | `dbo.SupplyRequests` | **New table + index + check constraint + permissions** | HO Supplies module | Created 15-Dec-2026 | Section 3.3 below |
| 3 | `sso_*`, `oauth2_*` tables and `dbo.sso_flyway_schema_history` | **New tables managed by Flyway** | Embedded SSO / SSO login | Created 01-Dec-2026 – 05-Dec-2026 | `backend/src/main/resources/db/sso-migration/V1`–`V6` |
| 4 | `dbo.Vendors` extended vendor profile | **No schema change** — structured JSON in existing `__mongo_raw` | Admin / Operations Manager → Vendors | 311 legacy rows, 0 extended profiles at audit time | Section 3.4 |
| 5 | `dbo.UserAccessControlMapping.SalesArea` + `dbo.UserDetails` geo columns | **No schema change** — read-only lookup for Operations Manager vendor location scope | Vendors location auto-fill | Existing data (`SalesArea` mapped for OMs; no OM territory mapped) | Section 3.5 |
| 6 | FO → Supervisor mapping in `dbo.UserDetails.SupervisorId` / `SupervisorName` | **Data update** (not DDL) | Supervisor team visibility, leave/correction scopes, notifications | Applied in current DB | `tools/rbac/apply-fo-supervisor-mapping.sql` or `-appuser.sql` |
| 7 | `dbo.UserDetails_SupervisorBackup_20261208` | Optional backup table created only by the DBA RBAC script | Backup before RBAC mapping import | Not present in current DB | `tools/rbac/apply-fo-supervisor-mapping.sql` |
| 8 | Admin, Attendance, Expense, Activities, Demo, Maps tables | **No schema change** — existing tables only | Existing modules | Existing source dump | Section 3.7 |
| 9 | Test data currently in dev DB | **Optional cleanup before production dump** | Clean production data | 4 test AdvanceEvents, 1 test SupplyRequests | Section 5 |
| 10 | `dbo.FarmerDbChangeLog` + recorded change rows | **New audit table** (run as DBA) | Keeping a queryable record of DB changes inside `farmer-db-for-ground-ops` | Script ready; **not yet created** in dev DB (app login cannot CREATE TABLE) | `tools/db/apply-database-change-log.sql` (Section 3.8) |
| 11 | Other non-baseline objects already in dev DB (`UserDetails_*Backup_*`, 5 empty lowercase mirror tables, `sysdiagrams`) | **Not used by current runtime** | Cleanup review only | Present; not referenced by current app code | Section 5.4 |
| 12 | `dbo.RoleFeatureMapping` / `dbo.Feature` (Role features) | **Existing shared permission table — no schema change** | Admin → Role features; feature-gated attendance reports | 1,215 existing rows; 9 features added for `Hrmanager` (`RL000027`) and 9 for `Hrexecutive` (`RL000028`) on 24-Dec-2026 | Section 3.9 |

> `dbo.Advances` (131 rows) is an **existing legacy table** and is **not** part of the new Advances module schema. The new module uses the seven `dbo.Advance*` tables listed in item 1.
>
> To keep the change record **inside the database**, run `tools/db/apply-database-change-log.sql` once as a DBA/DDL login; it creates `dbo.FarmerDbChangeLog`, inserts the change history from this guide and grants `SELECT` to `groundops_friend`.

---

## 2. Restore / production dump checklist

Run in this order on the target database after restoring the dump.

### Step 0 — Backup
Take a full backup/snapshot of the target database before making changes.

### Step 1 — Verify the legacy tables exist
The application relies on these existing source tables/columns:

- `dbo.Vendors` — including `_id, VendorId, VendorName, Description, L1Id, L1Name, L2Id, L2Name, L3Id, L3Name, L4Id, L4Name, L5Id, L5Name, IsActive, CreatedBy, CreatedDate, UpdatedBy, UpdatedDate, __mongo_raw`
- `dbo.UserDetails` — including `UserName, RoleName, IsActive, SupervisorId, SupervisorName, ReportManager1, ReportManager2, L2Name, L3Name, L4Name, L5Name`
- `dbo.UserAccessControlMapping` — including `UserName, RoleName, SalesArea, IsActive`
- `dbo.L1`, `dbo.L2`, `dbo.L3`, `dbo.L4`, `dbo.L5`
- `dbo.Role`, `dbo.Brand`, `dbo.ProductCategory`, `dbo.LookupCategory`, `dbo.Lookup`, `dbo.Module`, `dbo.Feature`
- Attendance/Expense/Activities/Demo/Maps source tables

### Step 2 — Apply Advances schema if missing
Run as DBA/DDL login:

```powershell
sqlcmd -S <server> -d farmer-db-for-ground-ops -U <dba-login> -P <password> -C -i tools/advances/apply-advances-schema.sql
```

Or execute the full SQL in [Appendix A](#appendix-a--advances-schema).

The script is idempotent (`IF OBJECT_ID(...) IS NULL`) and grants CRUD on all seven Advance tables to `groundops_friend`. If the production application login has a different name, replace `groundops_friend` in the grant section.

### Step 3 — Create `dbo.SupplyRequests` if missing
Run the DDL in [Section 3.3](#33-dbosupplyrequests--new-table).

### Step 4 — Ensure SSO/OAuth schema is present
The embedded SSO module uses Flyway with:

- location: `classpath:db/sso-migration`
- history table: `dbo.sso_flyway_schema_history`
- `baseline-on-migrate=true`, `baseline-version=0`, `validate-on-migrate=true`

**Preferred method:** restore a dump that already contains the SSO tables, or start the backend once with a DDL-capable database login and `FLYWAY_ENABLED=true`. Flyway applies V1–V6 automatically.

Do **not** manually run V1–V6 without Flyway history unless you also handle `sso_flyway_schema_history`; Flyway will otherwise try to re-apply them and fail on existing objects.

Expected Flyway state:

```sql
SELECT installed_rank, version, description, script, success, installed_on
FROM dbo.sso_flyway_schema_history
ORDER BY installed_rank;
```

Expected: **7 rows** — baseline version `0` plus versions `1` through `6`, all `success = 1`.

SSO/OAuth objects created by those migrations:

```text
sso_users, sso_user_credentials, sso_applications, sso_oauth_clients,
sso_client_redirect_uris, sso_roles, sso_permissions, sso_role_permissions,
sso_user_roles, sso_user_application_access, sso_sessions, sso_refresh_tokens,
sso_login_history, sso_audit_logs, sso_password_history,
sso_password_reset_tokens, sso_mfa_settings, sso_mfa_recovery_codes,
sso_external_identity_mapping, sso_signing_key_metadata,
sso_security_policies, sso_migration_runs, oauth2_registered_client,
oauth2_authorization, oauth2_authorization_consent,
sso_flyway_schema_history
```

Verification query:

```sql
SELECT COUNT(*) AS sso_oauth_object_count
FROM INFORMATION_SCHEMA.TABLES
WHERE TABLE_NAME LIKE 'sso_%'
   OR TABLE_NAME LIKE 'oauth2_%'
   OR TABLE_NAME = 'sso_flyway_schema_history';
```

Expected current count: **26**.

### Step 5 — Apply FO → Supervisor RBAC mapping if missing
If the production dump is from an older/base database that does not already contain the SupervisorId mapping, run one of:

- **DBA variant** (creates backup table `dbo.UserDetails_SupervisorBackup_20261208` if missing):
  `tools/rbac/apply-fo-supervisor-mapping.sql`
- **Application-user variant** (requires `UPDATE` on `dbo.UserDetails`; no backup table):
  `tools/rbac/apply-fo-supervisor-mapping-appuser.sql`

Both scripts only update active Field Officer rows with values from the 479-row mapping table inside the script. Existing dev DB already has the mapping applied.

Quick verification (full verification is in `tools/rbac/verify-fo-supervisor-mapping.sql`):

```sql
SELECT COUNT(*) AS active_fos_with_supervisor
FROM dbo.UserDetails
WHERE LTRIM(RTRIM(ISNULL(IsActive, ''))) IN ('1', 'true', 'yes')
  AND LTRIM(RTRIM(ISNULL(RoleName, ''))) = 'Field Officer'
  AND NULLIF(LTRIM(RTRIM(SupervisorId)), '') IS NOT NULL;
```

### Step 6 — Verify vendor table (no ALTER required)
Run the checks in [Section 3.4](#34-dbovendors--extended-profile-no-schema-change). Do **not** add service/bank/tax columns; the application reads/writes them as JSON in `__mongo_raw`.

### Step 7 — Verify permissions for the application login
Run [Section 4](#4-permission-verification) using the same login the backend uses. Grant any missing permission on the target DB. Scripts for new tables include their grants.

### Step 8 — Optional test data cleanup
Review and, if desired, remove the test rows listed in [Section 5](#5-test-data-in-current-dev-database) before taking the production dump.

### Step 9 — Keep the change record inside the database (recommended)
After the restore/migration checks pass, run this once as a **DBA/DDL-capable login**:

```powershell
sqlcmd -S <server> -d farmer-db-for-ground-ops -U <dba-login> -P <password> -C -i tools/db/apply-database-change-log.sql
```

This creates `dbo.FarmerDbChangeLog`, records every change from this guide with its verification query and a `TablesAdded` list, and grants `SELECT` on the log to `groundops_friend`. It is idempotent per change key. The normal application login cannot run it because it cannot `CREATE TABLE`. See [Section 3.8](#38-dbofarmerdbchangelog--persistent-in-database-change-record) and [Section 7](#7-executed-database-change-history-observed-in-current-dev-db).

---

## 3. Change details and verification queries

### 3.1 SSO / OAuth tables (Flyway migrations)
- Scripts: `backend/src/main/resources/db/sso-migration/V1__initial_schema.sql` through `V6__groundops_all_employees.sql`
- Owned by the embedded SSO module; app business tables are not touched.
- History table: `dbo.sso_flyway_schema_history` (separate from the legacy `dbo.flyway_schema_history` table, which has one old V1 row and is not used by the SSO module).
- Current dev DB versions: `1` initial schema, `2` seed RBAC/GroundOps, `3` GroundOps identity alignment, `4` user geo/external role, `5` application access mode, `6` GroundOps all employees.
- Flyway configuration is in `backend/src/main/resources/application.properties`.

### 3.2 Advances workflow tables
Seven new tables, created by `tools/advances/apply-advances-schema.sql`:

1. `dbo.AdvanceEvents`
2. `dbo.AdvanceVendors`
3. `dbo.AdvanceEventFiles`
4. `dbo.AdvanceEventActions`
5. `dbo.AdvanceEventDisbursements`
6. `dbo.AdvanceVendorPayments`
7. `dbo.AdvanceVendorPaymentActivities`

The script is idempotent, creates the indexes, grants `SELECT, INSERT, UPDATE, DELETE` on all seven tables to `groundops_friend`, and ends with a row-count verification.

Verification after running:

```sql
SELECT name
FROM sys.tables
WHERE name IN (
    'AdvanceEvents', 'AdvanceVendors', 'AdvanceEventFiles',
    'AdvanceEventActions', 'AdvanceEventDisbursements',
    'AdvanceVendorPayments', 'AdvanceVendorPaymentActivities'
)
ORDER BY name;
```

Expected: **7 rows**.

```sql
SELECT
    OBJECT_NAME(p.major_id) AS table_name,
    p.permission_name
FROM sys.database_permissions p
WHERE p.major_id IN (
    OBJECT_ID('dbo.AdvanceEvents'),
    OBJECT_ID('dbo.AdvanceVendors'),
    OBJECT_ID('dbo.AdvanceEventFiles'),
    OBJECT_ID('dbo.AdvanceEventActions'),
    OBJECT_ID('dbo.AdvanceEventDisbursements'),
    OBJECT_ID('dbo.AdvanceVendorPayments'),
    OBJECT_ID('dbo.AdvanceVendorPaymentActivities')
)
AND USER_NAME(p.grantee_principal_id) = 'groundops_friend'
ORDER BY table_name, permission_name;
```

Expected: each table has `SELECT`, `INSERT`, `UPDATE`, `DELETE`.

### 3.3 `dbo.SupplyRequests` — new table
This table backs **HO Supplies**. It is not managed by Flyway in the current repo; create it with this DDL if missing.

```sql
IF OBJECT_ID('dbo.SupplyRequests', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.SupplyRequests (
        id BIGINT IDENTITY(1,1) NOT NULL
            CONSTRAINT PK_SupplyRequests PRIMARY KEY,
        request_date DATE NOT NULL,
        squad NVARCHAR(120) NOT NULL,
        supplies_type NVARCHAR(160) NOT NULL,
        brand NVARCHAR(120) NULL,
        total_qty INT NOT NULL
            CONSTRAINT CK_SupplyRequests_total_qty CHECK (total_qty > 0),
        status NVARCHAR(30) NOT NULL,
        requested_by NVARCHAR(120) NULL,
        created_at DATETIME2 NOT NULL
    );

    CREATE INDEX IX_SupplyRequests_request_date
        ON dbo.SupplyRequests (request_date DESC, id DESC);
END;
GO

IF DATABASE_PRINCIPAL_ID('groundops_friend') IS NOT NULL
BEGIN
    GRANT SELECT, INSERT, UPDATE ON dbo.SupplyRequests TO groundops_friend;
END;
GO
```

Notes:
- `DELETE` is intentionally **not** required for the application.
- Current dev DB permissions for `groundops_friend`: `SELECT = 1`, `INSERT = 1`, `UPDATE = 1`, `DELETE = 0`.

Verification:

```sql
SELECT COLUMN_NAME, DATA_TYPE, CHARACTER_MAXIMUM_LENGTH, IS_NULLABLE
FROM INFORMATION_SCHEMA.COLUMNS
WHERE TABLE_NAME = 'SupplyRequests'
ORDER BY ORDINAL_POSITION;
```

Expected columns: `id, request_date, squad, supplies_type, brand, total_qty, status, requested_by, created_at`.

```sql
SELECT i.name AS index_name, i.type_desc
FROM sys.indexes i
WHERE i.object_id = OBJECT_ID('dbo.SupplyRequests')
  AND i.name IS NOT NULL;
```

Expected: `PK_SupplyRequests` (clustered) and `IX_SupplyRequests_request_date` (nonclustered).

### 3.4 `dbo.Vendors` — extended profile (no schema change)
The Add/Edit Vendor dialog stores service, contact, bank and tax details in the existing `__mongo_raw` column as versioned JSON.

**Do not run `ALTER TABLE dbo.Vendors` for these fields.** No new columns are expected by the application.

JSON format for new/edited vendors:

```json
{
  "__vendorProfileVersion": 1,
  "serviceTypeName": "Catering",
  "mobile": "9876543210",
  "address": "Main Road, Pune",
  "bankAccountNumber": "123456789012",
  "ifscCode": "SBIN0001234",
  "bankName": "State Bank of India",
  "panNumber": "ABCDE1234F",
  "gstNumber": "36ABCDE1234F1Z5",
  "legacyRaw": "<original legacy raw text, preserved only when editing a legacy row>",
  "bills": [
    {
      "id": "BILL-A1B2C3D4",
      "fileName": "Sales-158.pdf",
      "mimeType": "application/pdf",
      "sizeBytes": 547229,
      "amount": 169920.0,
      "uploadedAt": "2026-12-28T12:45:00.000+0530",
      "contentBase64": "<base64 file bytes; omitted for manual amount entries>"
    }
  ]
}
```

Vendor bills and amounts are stored in the same `__mongo_raw` JSON profile (no new
table/columns). Each bill file is capped at 10 MB; the list API returns only bill
metadata (`bills`, `totalBillAmount`), while the file is streamed by
`GET /api/admin/vendors/{vendorId}/bills/{billId}/file`. Manual amount entries have
no `contentBase64` and are listed as amount-only entries.

Required existing columns used by the vendor module:

```sql
SELECT COLUMN_NAME
FROM INFORMATION_SCHEMA.COLUMNS
WHERE TABLE_NAME = 'Vendors'
  AND COLUMN_NAME IN (
    '_id','VendorId','VendorName','Description','IsActive',
    'L1Id','L1Name','L2Id','L2Name','L3Id','L3Name','L4Id','L4Name',
    'L5Id','L5Name','CreatedBy','CreatedDate','UpdatedBy','UpdatedDate',
    '__mongo_raw'
  )
ORDER BY COLUMN_NAME;
```

Expected: **20 columns**.

Current state check:

```sql
SELECT
    COUNT(*) AS total_vendors,
    SUM(CASE
        WHEN ISJSON(__mongo_raw) = 1
         AND JSON_VALUE(__mongo_raw, '$."__vendorProfileVersion"') IS NOT NULL
        THEN 1 ELSE 0 END) AS extended_profiles
FROM dbo.Vendors;
```

At audit time: `total_vendors = 311`, `extended_profiles = 0`.

Read extended profiles:

```sql
SELECT TOP 20
    _id,
    VendorId,
    VendorName,
    JSON_VALUE(__mongo_raw, '$.serviceTypeName') AS ServiceTypeName,
    JSON_VALUE(__mongo_raw, '$.mobile') AS Mobile,
    JSON_VALUE(__mongo_raw, '$.address') AS Address,
    JSON_VALUE(__mongo_raw, '$.bankAccountNumber') AS BankAccountNumber,
    JSON_VALUE(__mongo_raw, '$.ifscCode') AS IfscCode,
    JSON_VALUE(__mongo_raw, '$.bankName') AS BankName,
    JSON_VALUE(__mongo_raw, '$.panNumber') AS PanNumber,
    JSON_VALUE(__mongo_raw, '$.gstNumber') AS GstNumber
FROM dbo.Vendors
WHERE ISJSON(__mongo_raw) = 1
  AND JSON_VALUE(__mongo_raw, '$."__vendorProfileVersion"') IS NOT NULL;
```

Required permissions for the app login on `dbo.Vendors`: `SELECT`, `INSERT`, `UPDATE`. `DELETE` is not used.

**Application-enforced uniqueness rule (no schema change):**

- The combination of **normalized Bank Account Number + uppercase IFSC Code** must be unique across `dbo.Vendors`, including inactive vendors.
- On add or edit, the backend rejects a duplicate pair with an error that names the existing vendor and Vendor ID and returns `existingVendorId`, `existingVendorCode` and `existingVendorName` in the ProblemDetail response.
- In Add mode, the UI detects the duplicate and automatically switches to the existing vendor's Edit dialog with an "Existing vendor opened" notice instead of storing a new row. If the frontend list is stale, the backend's structured duplicate response provides the same redirect. In Edit mode, the conflict stays visible on the bank fields.
- On edit, the vendor's own row is excluded from the check.
- Check for duplicate bank pairs in a dump:

```sql
SELECT
    LTRIM(RTRIM(JSON_VALUE(__mongo_raw, '$.bankAccountNumber'))) AS BankAccountNumber,
    UPPER(LTRIM(RTRIM(JSON_VALUE(__mongo_raw, '$.ifscCode')))) AS IfscCode,
    COUNT(*) AS VendorCount
FROM dbo.Vendors
WHERE ISJSON(__mongo_raw) = 1
  AND NULLIF(LTRIM(RTRIM(JSON_VALUE(__mongo_raw, '$.bankAccountNumber'))), '') IS NOT NULL
  AND NULLIF(LTRIM(RTRIM(JSON_VALUE(__mongo_raw, '$.ifscCode'))), '') IS NOT NULL
GROUP BY
    LTRIM(RTRIM(JSON_VALUE(__mongo_raw, '$.bankAccountNumber'))),
    UPPER(LTRIM(RTRIM(JSON_VALUE(__mongo_raw, '$.ifscCode'))))
HAVING COUNT(*) > 1;
```

Expected: **0 rows**.

> Legacy vendor rows keep their original Mongo-shell text in `__mongo_raw`; `ISJSON()` returns `0` for them, which is expected. The app treats those as rows with no extended profile until they are edited/saved once.

### 3.5 Operations Manager vendor location scope (no schema change)
The Vendors page reads the signed-in user's scope via:

- `dbo.UserDetails.L2Name / L3Name / L4Name` (primary location if populated)
- Otherwise active rows in `dbo.UserAccessControlMapping.SalesArea` JSON (L1–L5 ID mappings)

Verify an Operations Manager's mapping:

```sql
SELECT UserName, L2Name, L3Name, L4Name, IsActive
FROM dbo.UserDetails
WHERE LTRIM(RTRIM(RoleName)) = 'Operations Manager'
ORDER BY UserName;
```

```sql
SELECT UserName, IsActive, RoleName, SalesArea
FROM dbo.UserAccessControlMapping
WHERE LTRIM(RTRIM(RoleName)) = 'Operations Manager'
ORDER BY UserName;
```

At audit time:
- All Operations Managers had empty `L2Name/L3Name/L4Name` in `UserDetails`.
- No Operations Manager `SalesArea` contained an `L4` territory ID; Unit/Squad mappings exist for most OMs.
- This is a **data maintenance** matter, not a schema issue. If you want auto-filled Territory for an OM, populate `L4` in their `SalesArea` JSON (valid `dbo.L4.L4Id`) or populate `L4Name` in `UserDetails`. A single mapped Unit/Squad/Territory is auto-selected and locked; multiple mapped squads/territories are offered as restricted choices.

### 3.6 FO → Supervisor RBAC mapping (data update)
- Scripts:
  - DBA: `tools/rbac/apply-fo-supervisor-mapping.sql` (also creates `dbo.UserDetails_SupervisorBackup_20261208` if missing)
  - App-user: `tools/rbac/apply-fo-supervisor-mapping-appuser.sql`
  - Verification: `tools/rbac/verify-fo-supervisor-mapping.sql`
- Affected columns: `dbo.UserDetails.SupervisorId`, `SupervisorName`, `UpdatedBy`, `UpdatedDate` for active Field Officer rows.
- No table/column schema changes.
- Current dev DB already has the mapping applied; the optional backup table is not present.

### 3.7 Existing tables written by Admin / other modules (no schema change)
Admin user management and catalog forms write to existing tables:

- `dbo.UserDetails` (`INSERT`, `UPDATE`)
- `dbo.Role` (`INSERT`, `UPDATE`)
- `dbo.Brand` (`INSERT`, `UPDATE`)
- `dbo.L2`, `dbo.L3`, `dbo.L4`, `dbo.L5` (`INSERT`, `UPDATE`)
- `dbo.LookupCategory`, `dbo.Lookup` (`INSERT`, `UPDATE`)
- `dbo.Module`, `dbo.Feature` (`INSERT`, `UPDATE`)

No DDL is required for these tables; they exist in the source/production dump. Just ensure the app login has `SELECT, INSERT, UPDATE` permissions on them.

### 3.8 `dbo.FarmerDbChangeLog` — persistent in-database change record
Script: `tools/db/apply-database-change-log.sql`  
Run as a DBA/DDL-capable login (idempotent; safe to re-run).

The script creates the audit table and records one row per change key:

| Column | Type | Purpose |
|---|---|---|
| `ChangeId` | `INT IDENTITY` PK | Row number |
| `ChangeKey` | `NVARCHAR(120)` UNIQUE | Stable key, e.g. `ADVANCE_TABLES_V1` |
| `RecordedOn` | `DATETIME2(0)` default UTC now | When the log row was written |
| `RecordedBy` | `NVARCHAR(128)` default `SUSER_SNAME()` | DBA login that wrote the log row |
| `ChangeType` | `NVARCHAR(40)` | `SCHEMA_ADDITIVE`, `SCHEMA_FLYWAY`, `DATA_UPDATE`, `DATA_FORMAT_NO_DDL`, `READ_ONLY_SOURCE`, `SCHEMA_AUDIT`, `TEST_DATA_REVIEW` |
| `ObjectName` | `NVARCHAR(240)` | Table / column / object affected |
| `TablesAdded` | `NVARCHAR(2000)` | Comma-separated list of tables added by that change (`NULL` when no table was added) |
| `ChangeDescription` | `NVARCHAR(1200)` | What changed |
| `ScriptPath` | `NVARCHAR(400)` | Script/document to reproduce it |
| `VerificationQuery` | `NVARCHAR(MAX)` | Ready-to-run query to verify the change |
| `Status` | `NVARCHAR(30)` | `APPLIED`, `ACTIVE`, `READ_ONLY`, `OPTIONAL_REVIEW` |
| `Notes` | `NVARCHAR(1200)` | Permissions, warnings, follow-up |

Recorded change keys on first run:

1. `SSO_FLYWAY_V1_V6`
2. `ADVANCE_TABLES_V1`
3. `SUPPLY_REQUESTS_V1`
4. `VENDOR_PROFILE_JSON_V1`
5. `VENDOR_OM_LOCATION_SCOPE_V1`
6. `RBAC_FO_SUPERVISOR_MAPPING_20261208`
7. `FARMERDB_CHANGE_LOG_TABLE_V1`
8. `TEST_DATA_REVIEW_20261223`

Inspect the record (works as the app login after the script has run):

```sql
SELECT ChangeId, ChangeKey, ChangeType, ObjectName, TablesAdded, Status, RecordedOn, RecordedBy
FROM dbo.FarmerDbChangeLog
ORDER BY ChangeId;
```

List only the tables added:

```sql
SELECT ChangeKey, ChangeType, TablesAdded, Status
FROM dbo.FarmerDbChangeLog
WHERE TablesAdded IS NOT NULL
ORDER BY ChangeId;
```

Expected `TablesAdded` entries: the 26 SSO/OAuth tables, 7 `Advance*` tables, `dbo.SupplyRequests`, and `dbo.FarmerDbChangeLog` itself. `NULL` for vendor JSON, OM scope, RBAC data update and test-data review rows.

Read the description and verification query for one change:

```sql
SELECT ChangeKey, ChangeDescription, ScriptPath, VerificationQuery, Notes
FROM dbo.FarmerDbChangeLog
WHERE ChangeKey = N'ADVANCE_TABLES_V1';
```

Run all stored verification queries as needed, for example:

```sql
SELECT VerificationQuery
FROM dbo.FarmerDbChangeLog
WHERE ChangeKey = N'SUPPLY_REQUESTS_V1';
```

The script grants only `SELECT` on the log to `groundops_friend`; only a DBA runs the script to add rows. **Current status:** the script is ready in the repository, but `dbo.FarmerDbChangeLog` is not yet created in the dev database because `groundops_friend` lacks `CREATE TABLE` permission. Run the `sqlcmd` command from Step 9 once with DBA credentials.

### 3.9 `dbo.RoleFeatureMapping` — Role features permissions
- **No schema change.** `dbo.RoleFeatureMapping` already exists in the database and is shared with `log.i2vworld.com` (Angular GroundOps).
- App login permissions verified: `SELECT`, `INSERT`, `UPDATE` on `dbo.RoleFeatureMapping`; `DELETE` is not used (unchecking a feature sets `IsActive = '0'`).
- Admin → Role features reads active roles from `dbo.Role`, active features grouped by module from `dbo.Feature`, and writes mappings keyed by `RoleId` + `FeatureId`.
- The new role rows inserted on **24 December 2026** for attendance report access:

```sql
SELECT RoleId, FeatureId, AliasFeatureId, IsActive, RoleFeatureMappingId
FROM dbo.RoleFeatureMapping
WHERE RoleId IN ('RL000027', 'RL000028')
ORDER BY RoleId, FeatureId;
```

- `Hrmanager` (`RL000027`) and `Hrexecutive` (`RL000028`) each have 9 active mappings: `FT0001 ATTENDENCE`, `FT0008 HOME`, `FT0011 MAPS`, `FT0012 FIELDFORCE`, `FT0027 ATTENDANCE`, `FT0032 LEAVES`, `FT0035 ATTENDANCECALENDARVIEW`, `FT0039 CHANGEPASSWORD`, `FT0085 EXCELDOWNLOAD`.
- `FIELDFORCE` maps to all-employee, read-only attendance reports and the Attendance Corrections/Leaves tabs in the new React app.
- More features can be added or removed per role from **Admin → Role features** in the UI; users receive changed permissions on refresh or next sign-in.

---

### 3.10 Rayalaseema Squad split - Anantapur / Kurnool (data update, no DDL)

Applied **30-Dec-2026** on `farmer-db-for-ground-ops`; script:
`tools/db/apply-rayalaseema-squad-split.sql`
(rollback: `tools/db/rollback-rayalaseema-squad-split.sql`).

- Existing squad `L30003 RAYALASEEMA` under `L2001 SOUTH UNIT 1` was retained for history and set `IsActive='0'`.
- New squads inserted into `dbo.L3`: `L30018 Anantapur` (`_id 340915842211681346`) and `L30019 Kurnool` (`_id 340915842211681347`), both under `L2001 SOUTH UNIT 1`; `L3ErpCode` left blank because no ERP code was provided.
- `dbo.L4` territories reassigned (`L3Id` / `L3Name`):
  - Anantapur: `L400012 ANANTAPUR`, `L400010 ADONI`, `L400145 DHARMAVARAM`, `L400014 GUNTAKAL`, `L400018 YEMMIGANUR`
  - Kurnool: `L400011 ALLAGADDA`, `L400013 GADWAL`, `L400015 KURNOOL`, `L400016 NANDYALA`, `L400017 PRODDATUR`
- `dbo.L5` FOT rows under those 10 territories: 73 rows had denormalized `L3Id`/`L3Name` updated (30 Anantapur, 43 Kurnool).
- `dbo.UserAccessControlMapping`: 64 active single-entry territory-specific `SalesArea` mappings updated (28 Anantapur, 36 Kurnool); `__mongo_raw` left unchanged as the legacy audit snapshot.
- **Pending manual review:** 3 active L3-only mappings (`B0008`, `Swami`, `TestOM`), 34 inactive mappings, 0 `UserDetails`/`Vendors` mappings. Historical `Attendence` (14,297), `ExpenseTracker` (1,822), `GeneralActivities` (10,411), `Leaves` (106), `Demos` (131), `SeedDemos` (4), and `grethrid` (11) rows referencing Rayalaseema were not modified.
- Pre-change snapshots: `reports/rayalaseema_split_backup_20261230/` (L3, L4, L5, UAM JSON exports).
- No schema, table, column, foreign-key, Flyway SSO migration, role or permission change. Geo tables have no SQL FKs/PKs; relationships are application-driven and denormalized.
- Frontend dropdowns now exclude inactive geo rows from new selections while preserving current values when editing historical records.

## 4. Permission verification

Run this as the **application login** (`groundops_friend` or the production equivalent) after restoring the dump:

```sql
SELECT v.table_name,
       HAS_PERMS_BY_NAME('dbo.' + v.table_name, 'OBJECT', 'SELECT') AS can_select,
       HAS_PERMS_BY_NAME('dbo.' + v.table_name, 'OBJECT', 'INSERT') AS can_insert,
       HAS_PERMS_BY_NAME('dbo.' + v.table_name, 'OBJECT', 'UPDATE') AS can_update,
       HAS_PERMS_BY_NAME('dbo.' + v.table_name, 'OBJECT', 'DELETE') AS can_delete
FROM (VALUES
    ('Vendors'),
    ('UserAccessControlMapping'),
    ('UserDetails'),
    ('Role'),
    ('Brand'),
    ('L2'), ('L3'), ('L4'), ('L5'),
    ('LookupCategory'), ('Lookup'),
    ('Module'), ('Feature'),
    ('AdvanceEvents'),
    ('AdvanceVendors'),
    ('AdvanceEventFiles'),
    ('AdvanceEventActions'),
    ('AdvanceEventDisbursements'),
    ('AdvanceVendorPayments'),
    ('AdvanceVendorPaymentActivities'),
    ('SupplyRequests')
) AS v(table_name)
ORDER BY v.table_name;
```

Expected for the features we added/changed:

| Table group | Required |
|---|---|
| `Vendors` | SELECT, INSERT, UPDATE |
| `UserAccessControlMapping` | SELECT |
| `Advance*` (7 tables) | SELECT, INSERT, UPDATE, DELETE |
| `SupplyRequests` | SELECT, INSERT, UPDATE |
| Admin tables (`UserDetails`, `Role`, `Brand`, `L2`–`L5`, `LookupCategory`, `Lookup`, `Module`, `Feature`) | SELECT, INSERT, UPDATE (existing grants) |

If any new-table permission is missing, run the grant block from the corresponding script (or for an existing table, ask the DBA to grant the missing operation to the application user).

Check database-level DDL permission (should be `0` for the normal application login, by design):

```sql
SELECT HAS_PERMS_BY_NAME(DB_NAME(), 'DATABASE', 'CREATE TABLE') AS app_can_create_table;
```

---

## 5. Test data in current dev database

Use this section only if you want a clean production dump from the current dev database. Review first; do not run cleanup blindly on production data.

### 5.1 Known test rows at audit time

`dbo.SupplyRequests`:

| id | request_date | squad | supplies_type | brand | status | requested_by |
|---:|---|---|---|---|---|---|
| 1 | 2026-12-15 | ANANTHAPUR | Banner | EverGol | Pending | admin |
| 2 | 2026-12-22 | Notification Test Squad | Banner | NotifyBrand | Completed | NULL |

Row `id = 2` was created during notification testing and later marked Completed because the app login cannot DELETE from `SupplyRequests`. Row 1 is a normal request.

`dbo.AdvanceEvents` (4 test-titled events):

| EventCode | Title | Status | CreatedBy | CreatedOn |
|---|---|---|---|---|
| ADV-2026-00001 | TestEvent | Closed | admin | 2026-12-21 |
| ADV-2026-00002 | TestEvent 2 | Closed | 1wz012 | 2026-12-22 |
| ADV-2026-00003 | Test | SentBack | 1wz012 | 2026-12-22 |
| ADV-2026-00004 | TestEvent | Rejected | ajay | 2026-12-22 |

At audit time `dbo.Vendors` had **311 rows and 0 extended profiles**; no vendor test row was left behind.

### 5.2 Review queries

```sql
SELECT id, request_date, squad, supplies_type, brand, total_qty, status, requested_by, created_at
FROM dbo.SupplyRequests
ORDER BY id;

SELECT _id, EventCode, Title, Status, CreatedBy, CreatedOn
FROM dbo.AdvanceEvents
ORDER BY CreatedOn;
```

### 5.3 Optional cleanup — run in a transaction and inspect before COMMIT

```sql
BEGIN TRANSACTION;

-- Remove the known notification-test supply request only.
-- Run as a DBA or a login with DELETE permission on dbo.SupplyRequests.
DELETE FROM dbo.SupplyRequests
WHERE id = 2
  AND squad = N'Notification Test Squad'
  AND supplies_type = N'Banner'
  AND brand = N'NotifyBrand';

-- Remove the known test advance events and all of their child rows.
DECLARE @TestEvents TABLE (EventId NVARCHAR(64) NOT NULL PRIMARY KEY);

INSERT INTO @TestEvents (EventId)
SELECT _id
FROM dbo.AdvanceEvents
WHERE EventCode IN ('ADV-2026-00001', 'ADV-2026-00002', 'ADV-2026-00003', 'ADV-2026-00004')
  AND Title LIKE N'Test%';

DELETE a FROM dbo.AdvanceVendorPaymentActivities a
JOIN @TestEvents t ON t.EventId = a.EventId;

DELETE f FROM dbo.AdvanceEventFiles f
JOIN @TestEvents t ON t.EventId = f.EventId;

DELETE ac FROM dbo.AdvanceEventActions ac
JOIN @TestEvents t ON t.EventId = ac.EventId;

DELETE d FROM dbo.AdvanceEventDisbursements d
JOIN @TestEvents t ON t.EventId = d.EventId;

DELETE p FROM dbo.AdvanceVendorPayments p
JOIN @TestEvents t ON t.EventId = p.EventId;

DELETE e FROM dbo.AdvanceEvents e
JOIN @TestEvents t ON t.EventId = e._id;

-- Review counts before committing.
SELECT COUNT(*) AS remaining_test_events
FROM dbo.AdvanceEvents
WHERE EventCode IN ('ADV-2026-00001', 'ADV-2026-00002', 'ADV-2026-00003', 'ADV-2026-00004');

SELECT COUNT(*) AS remaining_test_supply_requests
FROM dbo.SupplyRequests
WHERE id = 2 AND squad = N'Notification Test Squad';

-- Change to COMMIT TRANSACTION; only after confirming 0 / 0.
ROLLBACK TRANSACTION;
```

### 5.4 Other non-baseline objects found in current dev DB

These objects were created after the 14-Nov-2026 source import but are **not required by the current application runtime**. They were observed during the 23-Dec-2026 metadata audit; review before dropping anything.

| Object | Created in dev DB | Rows | Assessment |
|---|---|---:|---|
| `dbo.UserDetails_MobileFixBackup_20261202` | 01-Dec-2026 22:26 | 4 | Backup from an earlier mobile-number fix; not used by the app |
| `dbo.UserDetails_JunkBackup_20261202` | 01-Dec-2026 22:54 | 1 | Backup from an earlier data cleanup; not used by the app |
| `user_access_control_mapping`, `user_details`, `user_feature_mapping`, `user_info`, `user_role_mapping` | 24-Nov-2026 12:22 | 0 each | Empty lowercase mirror tables; not referenced by current code |
| `dbo.sysdiagrams` | 20-Nov-2026 11:46 | — | SQL Server Management Studio diagram metadata; not application data |

Inspect these objects:

```sql
SELECT t.name AS table_name,
       p.rows AS row_count,
       t.create_date,
       t.modify_date
FROM sys.tables t
JOIN sys.partitions p
  ON p.object_id = t.object_id
 AND p.index_id IN (0, 1)
WHERE t.name IN (
    'UserDetails_MobileFixBackup_20261202',
    'UserDetails_JunkBackup_20261202',
    'user_access_control_mapping',
    'user_details',
    'user_feature_mapping',
    'user_info',
    'user_role_mapping',
    'sysdiagrams'
)
ORDER BY t.create_date;
```

They can remain in the dump; leaving them causes no application error. Dropping backup/mirror tables requires a DBA and should only be done after confirming nobody needs the backups.

---

## 6. Final pre-dump / post-restore sanity check

Run as the app login after all migrations:

```sql
SELECT 'Advance tables' AS check_name,
       CASE WHEN COUNT(*) = 7 THEN 'OK' ELSE 'MISSING ' + CAST(7 - COUNT(*) AS VARCHAR(10)) END AS result
FROM sys.tables
WHERE name IN (
    'AdvanceEvents','AdvanceVendors','AdvanceEventFiles','AdvanceEventActions',
    'AdvanceEventDisbursements','AdvanceVendorPayments','AdvanceVendorPaymentActivities'
)
UNION ALL
SELECT 'SupplyRequests table',
       CASE WHEN OBJECT_ID('dbo.SupplyRequests','U') IS NOT NULL THEN 'OK' ELSE 'MISSING' END
UNION ALL
SELECT 'SupplyRequests columns',
       CASE WHEN COUNT(*) = 9 THEN 'OK' ELSE 'MISSING/EXTRA' END
FROM INFORMATION_SCHEMA.COLUMNS
WHERE TABLE_NAME = 'SupplyRequests'
UNION ALL
SELECT 'Vendor required columns',
       CASE WHEN COUNT(*) = 20 THEN 'OK' ELSE 'MISSING ' + CAST(20 - COUNT(*) AS VARCHAR(10)) END
FROM INFORMATION_SCHEMA.COLUMNS
WHERE TABLE_NAME = 'Vendors'
  AND COLUMN_NAME IN (
    '_id','VendorId','VendorName','Description','IsActive',
    'L1Id','L1Name','L2Id','L2Name','L3Id','L3Name','L4Id','L4Name',
    'L5Id','L5Name','CreatedBy','CreatedDate','UpdatedBy','UpdatedDate','__mongo_raw'
  )
UNION ALL
SELECT 'Change log table',
       CASE WHEN OBJECT_ID('dbo.FarmerDbChangeLog','U') IS NOT NULL THEN 'OK'
            ELSE 'OPTIONAL - run tools/db/apply-database-change-log.sql as DBA' END
UNION ALL
SELECT 'SSO/OAuth tables',
       CASE WHEN COUNT(*) >= 25 THEN 'OK-ish (' + CAST(COUNT(*) AS VARCHAR(10)) + ')' ELSE 'MISSING' END
FROM INFORMATION_SCHEMA.TABLES
WHERE TABLE_NAME LIKE 'sso_%'
   OR TABLE_NAME LIKE 'oauth2_%'
   OR TABLE_NAME = 'sso_flyway_schema_history'
UNION ALL
SELECT 'SSO Flyway versions',
       CASE WHEN COUNT(*) = 7 THEN 'OK' ELSE 'CHECK HISTORY' END
FROM dbo.sso_flyway_schema_history
WHERE success = 1;
```

---

## 7. Executed database change history (observed in current dev DB)

This is the chronological record reconstructed from `sys.tables.create_date`, `dbo.sso_flyway_schema_history` and read-only counts on **23 December 2026**. No database writes were made during the audit (all checks were `SELECT`; one check-constraint test ran in a transaction and was rolled back).

| Created / observed | Change | Evidence in current dev DB | Status |
|---|---|---|---|
| 14-Nov-2026 | Initial legacy database import (not changed by this work) | Original source tables, including `dbo.Vendors`, `dbo.UserDetails`, `dbo.UserAccessControlMapping`, `dbo.Advances`, `dbo.NotificationLog` | Baseline |
| 20-Nov-2026 11:46 | `dbo.sysdiagrams` created | `sys.tables` | SSMS tooling artifact; not app |
| 24-Nov-2026 12:22 | Five empty lowercase mirror tables created (`user_access_control_mapping`, `user_details`, `user_feature_mapping`, `user_info`, `user_role_mapping`) | `sys.tables`, 0 rows each | Non-runtime artifacts |
| 01-Dec-2026 08:36 | Flyway baseline + SSO migrations V1–V3 applied | `sso_flyway_schema_history`: ranks 1–4, all `success = 1` | APPLIED |
| 01-Dec-2026 10:31 | SSO migration V4 applied | history rank 5, `success = 1` | APPLIED |
| 01-Dec-2026 22:26 / 22:54 | Earlier cleanup backups created: `UserDetails_MobileFixBackup_20261202` (4 rows), `UserDetails_JunkBackup_20261202` (1 row) | `sys.tables` + row counts | Backup artifacts; not runtime |
| 03-Dec-2026 07:41 | SSO migration V5 applied | history rank 6, `success = 1` | APPLIED |
| 05-Dec-2026 14:13 | SSO migration V6 applied | history rank 7, `success = 1` | APPLIED |
| 08-Dec-2026 (script date) | FO → Supervisor RBAC mapping applied to `dbo.UserDetails` | Audit: 466 of 622 active Field Officers have a `SupervisorId`; optional backup table absent | APPLIED |
| 15-Dec-2026 | `dbo.SupplyRequests` created for HO Supplies | Table exists; 2 rows currently (row 2 is a notification test) | APPLIED |
| 21-Dec-2026 | Seven `dbo.Advance*` tables + indexes + permissions created | 7 tables exist; `AdvanceEvents` has 4 test-titled rows | APPLIED |
| 23-Dec-2026 | Vendor profile JSON format and Operations Manager location scope verified; full DB audit performed | `Vendors`: 311 rows, 0 extended profiles; OM scope reads existing tables only; DB permissions verified | READ-ONLY AUDIT |
| Pending | Create `dbo.FarmerDbChangeLog` and write in-database record | Run `tools/db/apply-database-change-log.sql` as DBA | READY TO RUN |

Re-check metadata history with:

```sql
SELECT name, create_date, modify_date
FROM sys.tables
ORDER BY create_date DESC;

SELECT installed_rank, version, description, script, installed_on, success
FROM dbo.sso_flyway_schema_history
ORDER BY installed_rank;
```

For the authoritative list of changes and their verification queries after the DBA script is run, query `dbo.FarmerDbChangeLog` as described in [Section 3.8](#38-dbofarmerdbchangelog--persistent-in-database-change-record).

---

## Appendix A — Advances schema

Complete executable source: `tools/advances/apply-advances-schema.sql`.  
Run as DBA/DDL login; replace `groundops_friend` in the grants if the production app login differs.

```sql
SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF OBJECT_ID('dbo.AdvanceEvents', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.AdvanceEvents (
        _id NVARCHAR(64) NOT NULL PRIMARY KEY,
        EventCode NVARCHAR(32) NOT NULL,
        Title NVARCHAR(200) NOT NULL,
        Purpose NVARCHAR(1000) NULL,
        FotId NVARCHAR(120) NULL,
        FotName NVARCHAR(200) NULL,
        TerritoryName NVARCHAR(200) NULL,
        SquadName NVARCHAR(200) NULL,
        UnitName NVARCHAR(200) NULL,
        StartDate DATE NULL,
        EndDate DATE NULL,
        RequestedAmount DECIMAL(18, 2) NULL,
        ApprovedAmount DECIMAL(18, 2) NULL,
        TotalDisbursed DECIMAL(18, 2) NOT NULL CONSTRAINT DF_AdvanceEvents_TotalDisbursed DEFAULT (0),
        TotalPaidToVendors DECIMAL(18, 2) NOT NULL CONSTRAINT DF_AdvanceEvents_TotalPaid DEFAULT (0),
        Status NVARCHAR(32) NOT NULL,
        CreatedBy NVARCHAR(120) NOT NULL,
        CreatedByName NVARCHAR(200) NOT NULL,
        CreatedOn DATETIME2 NOT NULL,
        SubmittedOn DATETIME2 NULL,
        ApprovedOn DATETIME2 NULL,
        ApprovedBy NVARCHAR(120) NULL,
        ApprovedByName NVARCHAR(200) NULL,
        SettlementSubmittedOn DATETIME2 NULL,
        SettlementRemarks NVARCHAR(1000) NULL,
        ClosedOn DATETIME2 NULL,
        ClosedBy NVARCHAR(120) NULL,
        ClosedByName NVARCHAR(200) NULL,
        UpdatedOn DATETIME2 NULL,
        UpdatedBy NVARCHAR(120) NULL
    );

    CREATE UNIQUE INDEX UX_AdvanceEvents_EventCode ON dbo.AdvanceEvents (EventCode);
    CREATE INDEX IX_AdvanceEvents_CreatedBy_Status ON dbo.AdvanceEvents (CreatedBy, Status);
    CREATE INDEX IX_AdvanceEvents_Status ON dbo.AdvanceEvents (Status);
END;

IF OBJECT_ID('dbo.AdvanceVendors', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.AdvanceVendors (
        _id NVARCHAR(64) NOT NULL PRIMARY KEY,
        Name NVARCHAR(200) NOT NULL,
        Mobile NVARCHAR(30) NULL,
        Gstin NVARCHAR(40) NULL,
        CreatedBy NVARCHAR(120) NOT NULL,
        CreatedOn DATETIME2 NOT NULL,
        IsActive BIT NOT NULL CONSTRAINT DF_AdvanceVendors_IsActive DEFAULT (1)
    );

    CREATE INDEX IX_AdvanceVendors_Name ON dbo.AdvanceVendors (Name);
END;

IF OBJECT_ID('dbo.AdvanceEventFiles', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.AdvanceEventFiles (
        _id NVARCHAR(64) NOT NULL PRIMARY KEY,
        EventId NVARCHAR(64) NOT NULL,
        PaymentId NVARCHAR(64) NULL,
        Kind NVARCHAR(20) NOT NULL,
        FileName NVARCHAR(260) NOT NULL,
        ContentType NVARCHAR(120) NOT NULL,
        SizeBytes BIGINT NOT NULL,
        FileData VARBINARY(MAX) NOT NULL,
        UploadedBy NVARCHAR(120) NOT NULL,
        UploadedOn DATETIME2 NOT NULL
    );

    CREATE INDEX IX_AdvanceEventFiles_EventId ON dbo.AdvanceEventFiles (EventId, Kind);
    CREATE INDEX IX_AdvanceEventFiles_PaymentId ON dbo.AdvanceEventFiles (PaymentId);
END;

IF OBJECT_ID('dbo.AdvanceEventActions', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.AdvanceEventActions (
        _id NVARCHAR(64) NOT NULL PRIMARY KEY,
        ActionSeq BIGINT IDENTITY(1,1) NOT NULL,
        EventId NVARCHAR(64) NOT NULL,
        Action NVARCHAR(40) NOT NULL,
        FromStatus NVARCHAR(32) NULL,
        ToStatus NVARCHAR(32) NULL,
        ByUserName NVARCHAR(120) NOT NULL,
        ByName NVARCHAR(200) NOT NULL,
        OnDate DATETIME2 NOT NULL,
        Remarks NVARCHAR(1000) NULL
    );

    CREATE INDEX IX_AdvanceEventActions_EventId ON dbo.AdvanceEventActions (EventId, ActionSeq);
END;

IF OBJECT_ID('dbo.AdvanceEventDisbursements', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.AdvanceEventDisbursements (
        _id NVARCHAR(64) NOT NULL PRIMARY KEY,
        EventId NVARCHAR(64) NOT NULL,
        Amount DECIMAL(18, 2) NOT NULL,
        DisbursedOn DATE NOT NULL,
        PaymentMode NVARCHAR(40) NOT NULL,
        ReferenceNo NVARCHAR(120) NULL,
        ReceivedBy NVARCHAR(120) NOT NULL,
        ReceivedByName NVARCHAR(200) NOT NULL,
        Remarks NVARCHAR(500) NULL,
        RecordedBy NVARCHAR(120) NOT NULL,
        RecordedByName NVARCHAR(200) NOT NULL,
        RecordedOn DATETIME2 NOT NULL
    );

    CREATE INDEX IX_AdvanceEventDisbursements_EventId ON dbo.AdvanceEventDisbursements (EventId, RecordedOn);
END;

IF OBJECT_ID('dbo.AdvanceVendorPayments', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.AdvanceVendorPayments (
        _id NVARCHAR(64) NOT NULL PRIMARY KEY,
        EventId NVARCHAR(64) NOT NULL,
        VendorId NVARCHAR(64) NULL,
        VendorName NVARCHAR(200) NOT NULL,
        VendorMobile NVARCHAR(30) NULL,
        VendorGstin NVARCHAR(40) NULL,
        Amount DECIMAL(18, 2) NOT NULL,
        PaymentDate DATE NOT NULL,
        PaymentMode NVARCHAR(40) NOT NULL,
        ReferenceNo NVARCHAR(120) NULL,
        BillNumber NVARCHAR(120) NOT NULL,
        BillDate DATE NOT NULL,
        GstIncluded BIT NOT NULL CONSTRAINT DF_AdvanceVendorPayments_Gst DEFAULT (0),
        Remarks NVARCHAR(500) NULL,
        RecordedBy NVARCHAR(120) NOT NULL,
        RecordedByName NVARCHAR(200) NOT NULL,
        RecordedOn DATETIME2 NOT NULL
    );

    CREATE INDEX IX_AdvanceVendorPayments_EventId ON dbo.AdvanceVendorPayments (EventId, RecordedOn);
END;

IF OBJECT_ID('dbo.AdvanceVendorPaymentActivities', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.AdvanceVendorPaymentActivities (
        PaymentId NVARCHAR(64) NOT NULL,
        EventId NVARCHAR(64) NOT NULL,
        ActivityId NVARCHAR(64) NOT NULL,
        ActivityDate DATE NULL,
        ActivityLabel NVARCHAR(300) NOT NULL,
        ActivityDetail NVARCHAR(500) NULL,
        CONSTRAINT PK_AdvanceVendorPaymentActivities PRIMARY KEY (PaymentId, ActivityId)
    );

    CREATE INDEX IX_AdvanceVendorPaymentActivities_EventId ON dbo.AdvanceVendorPaymentActivities (EventId);
END;

IF DATABASE_PRINCIPAL_ID('groundops_friend') IS NOT NULL
BEGIN
    GRANT SELECT, INSERT, UPDATE, DELETE ON dbo.AdvanceEvents TO groundops_friend;
    GRANT SELECT, INSERT, UPDATE, DELETE ON dbo.AdvanceVendors TO groundops_friend;
    GRANT SELECT, INSERT, UPDATE, DELETE ON dbo.AdvanceEventFiles TO groundops_friend;
    GRANT SELECT, INSERT, UPDATE, DELETE ON dbo.AdvanceEventActions TO groundops_friend;
    GRANT SELECT, INSERT, UPDATE, DELETE ON dbo.AdvanceEventDisbursements TO groundops_friend;
    GRANT SELECT, INSERT, UPDATE, DELETE ON dbo.AdvanceVendorPayments TO groundops_friend;
    GRANT SELECT, INSERT, UPDATE, DELETE ON dbo.AdvanceVendorPaymentActivities TO groundops_friend;
END;

COMMIT TRANSACTION;
```

---

## Appendix B — Files in the repository that belong to these DB changes

| File | Purpose |
|---|---|
| `tools/advances/apply-advances-schema.sql` | Advances tables/indexes/grants |
| `tools/db/apply-database-change-log.sql` | Creates `dbo.FarmerDbChangeLog` and records the change history inside FarmerDB |
| `tools/rbac/apply-fo-supervisor-mapping.sql` | DBA FO→Supervisor data import + backup table |
| `tools/rbac/apply-fo-supervisor-mapping-appuser.sql` | App-user FO→Supervisor data import |
| `tools/rbac/verify-fo-supervisor-mapping.sql` | Read-only RBAC verification |
| `backend/src/main/resources/db/sso-migration/V1__initial_schema.sql` | SSO/OAuth base tables |
| `backend/src/main/resources/db/sso-migration/V2__seed_rbac_and_groundops.sql` | SSO RBAC seed + GroundOps application |
| `backend/src/main/resources/db/sso-migration/V3__groundops_identity_alignment.sql` | SSO index adjustments |
| `backend/src/main/resources/db/sso-migration/V4__user_geo_and_external_role.sql` | SSO user geo columns |
| `backend/src/main/resources/db/sso-migration/V5__application_access_mode.sql` | SSO application access mode |
| `backend/src/main/resources/db/sso-migration/V6__groundops_all_employees.sql` | GroundOps SSO all-employees mode |
| `backend/src/main/java/com/attendance/management/service/AdminVendorService.java` | Reads/writes `dbo.Vendors` + `__mongo_raw` JSON; reads OM scope |
| `backend/src/main/java/com/attendance/management/security/BearerTokenInterceptor.java` | Allows Operations Manager on `/api/admin/vendors*` and GET `/api/admin/geo` |
