# 02 - Database Schema

## Database

| Item | Value |
|---|---|
| Source | Existing online Azure SQL database |
| Database name | `farmer-db-for-ground-ops` |
| Schema | `dbo` |
| Connection configuration | Existing `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` environment variables (values not recorded) |
| Business schema policy | No tables, columns, keys or data were created, altered or deleted by this audit |

All RBAC tables are flattened legacy exports: almost every column is
`nvarchar(max)` and nullable. The PascalCase RBAC tables have **no primary keys,
foreign keys, unique constraints or indexes**. Relationships are logical and
enforced by the admin application and this service.

## Live Row Counts (Audit Date)

| Table | Rows | Notes |
|---|---:|---|
| `dbo.Tenants` | 2 | `TE000001` has all operational data; `TE000002` has no modules/features/roles |
| `dbo.Role` | 25 | All 25 are active and belong to `TE000001` |
| `dbo.Module` | 13 | All active, `TE000001` |
| `dbo.Feature` | 98 | 96 active, 2 inactive |
| `dbo.RoleFeatureMapping` | 1,215 | 603 active grants, 612 inactive/revoked rows |
| `dbo.UserFeatureMapping` | 5 | Legacy/stale rows; no valid override matches a current user |
| `dbo.UserAccessControlMapping` | 1,218 | Data-scope staging table; no non-empty L1-L5/tenant scope |
| `dbo.UserRoleMapping` | 1 | One stale row using an obsolete role id |
| `dbo.UserDetails` | 1,223 | 893 active users; all active users have a RoleId and RoleName |

## Tenant Table

`dbo.Tenants`

| Column | Notes |
|---|---|
| `_id` | Legacy document id |
| `TenantId` | `TE000001`, `TE000002` |
| `TenantName` | `DIBBLE TECH PVT LTD`, `DIBBLE AGRI` |
| `ContactPerson`, `Email`, `Mobile`, `WebSite` | Tenant metadata |
| `CreatedBy`, `CreatedDate`, `UpdatedBy`, `UpdatedDate` | Legacy audit fields |

## Role Table

`dbo.Role` - 25 rows, all `TE000001`.

| Column | Notes |
|---|---|
| `_id` | Legacy document id |
| `RoleId` | Business key, format `RL######` |
| `RoleName` | Display name (some have trailing spaces/case variation) |
| `HighestSalesAreaLevelAccessField` | `COUNTRY`, `UNITS`, `SQUADS`, `TERRITORIES`, `FOT` |
| `IsActive` | `1`/`0` |
| `TenantId`, `TenantName` | Role tenant |
| `Level` | Legacy field, not used by the RBAC service |
| `CreatedBy`, `CreatedDate`, `UpdatedBy`, `UpdatedDate` | Legacy audit |

No duplicate RoleId or RoleName exists in the current tenant.

## Module Table

`dbo.Module` - 13 rows, all active and `TE000001`.

| Column | Notes |
|---|---|
| `_id` | Legacy id |
| `ModuleId` | `MO0001` ... `MO0013` |
| `ModuleName` | Mobile, Attendance, Home, Dealers, Orders, Growers, Maps, FieldForce, Admin, General activities, ANALYTICS, HOSUPPLIES, INTELLIGENCE |
| `IsActive` | `1`/`0` |
| `TenantId`, `TenantName` | Module tenant |
| `CreatedBy`, `CreatedDate`, `UpdatedBy`, `UpdatedDate` | Legacy audit |

`General activities ` has a trailing space in the live data. Do not hardcode
module names in new integrations.

## Feature Table

`dbo.Feature` - 98 rows, all `TE000001`; 96 active and 2 inactive.

| Column | Notes |
|---|---|
| `_id` | Legacy id |
| `FeatureId` | Business key `FT####`; unique within the tenant |
| `AliasFeatureId` | Navigation/alias key; **not unique** in live data |
| `FeatureName` | Display name |
| `ModuleId`, `ModuleName` | Parent module |
| `IsActive` | `1`/`0`; inactive features cannot be granted |
| `TenantId`, `TenantName` | Feature tenant |
| `IsSync`, `SyncDate`, `__mongo_raw` | Legacy sync fields |

Inactive features:

| FeatureId | Alias | Module |
|---|---|---|
| `FT0071` | `ADDADVANCEAGAINSTACTIVITY` | FieldForce |
| `FT0086` | `UPLOADEXCEL` | FieldForce |

Duplicate aliases in the live data:

- `ADDADVANCEAGAINSTACTIVITY`
- `CREATESUPPLIESREQUEST`
- `DEALERS`
- `GROWERS`
- `LOOKUPS`
- `NIGHTHALT`

The API uses `FeatureId` as the permission identity. Aliases are included for
navigation compatibility but must not be assumed unique.

## Role Feature Mapping

`dbo.RoleFeatureMapping` - 1,215 rows.

| Column | Notes |
|---|---|
| `_id` | Legacy id |
| `RoleFeatureMappingId` | Business id `RFM####` |
| `RoleId` | Joins to `dbo.Role.RoleId` |
| `TenantId`, `TenantName` | Tenant scope |
| `FeatureId` | Joins to `dbo.Feature.FeatureId` |
| `AliasFeatureId`, `FeatureName`, `ModuleId`, `ModuleName` | Denormalized catalog copy |
| `IsActive` | **Grant flag**: `1` granted, `0` revoked/not granted |
| `Readonly` | Currently `0` for all live rows |
| `IsSync`, `SyncDate` | Legacy sync fields |
| `CreatedBy`, `CreatedDate`, `UpdatedBy`, `UpdatedDate` | Legacy audit |

Semantics verified from the live data and screenshot counts:

- A row exists only for a feature that was explicitly saved for that role.
- A missing row means **not granted**.
- `IsActive='0'` means the role explicitly does not have the feature.
- `IsActive='1'` is a grant only when the feature itself is active.
- The role permission matrix total comes from the feature catalog, not from the
  number of mapping rows.

Live example: Field Officer has 35 mapping rows (Mobile 34, Maps 1), of which
19 Mobile + 1 Maps = 20 are active. The live matrix is therefore 20 granted of
98 total features (96 active).

Data anomalies:

- 2 orphan mapping rows reference removed feature `FT0092`
  (`PENDINGEXPENSESSUMMARY`) and are inactive.
- 29 mapping rows reference role `RL000009`, which has no row in `dbo.Role`.
- No active mapping references an inactive feature.

## User Feature Mapping (Overrides)

`dbo.UserFeatureMapping` - 5 legacy rows.

| Column | Notes |
|---|---|
| `_id`, `UserFeatureMappingId` | Legacy ids |
| `UserName` | User identity |
| `RoleId`, `RoleName` | Denormalized context |
| `TenantId`, `TenantName` | Tenant scope |
| `FeatureId`, `AliasFeatureId`, `FeatureName` | Feature identity |
| `ModuleId`, `ModuleName` | Module identity |
| `IsActive` | `1` grant / `0` revoke |
| `CreatedBy`, `CreatedDate`, `UpdatedBy`, `UpdatedDate` | Legacy audit |

Current rows are stale/inconsistent:

- Most have an empty `FeatureId` and reference obsolete roles
  (`NSM`, `Zone Manager`, `Regional Manager`, `Territory Manager`).
- One row has `FeatureId=FT0001` but an alias/module that do not match the live
  feature catalog.
- No row passes strict validation for a current user/tenant/feature.
- No valid live override exists. The current effective permissions therefore
  equal role grants.

Override semantics could not be sourced from the Spring Boot backend because no
override logic existed there. See `06_RBAC_PERMISSION_LOGIC.md` for the
conservative, documented rule and its verification status.

## User Access Control Mapping

`dbo.UserAccessControlMapping` - 1,218 rows.

Columns include `UserName`, `RoleId`, `RoleName`, `TenantId`, `TenantName`,
`L1`-`L5`, `SalesArea`, `Tenants`, `IsActive` and legacy audit fields.

Every row has empty L1-L5/tenant scope in the live data. This table is a
data-scope staging table, not the feature permission source, and is not used by
the new RBAC APIs.

## User Role Mapping

`dbo.UserRoleMapping` - 1 row. It references obsolete role `RL0001` and is not
used. The operational assigned role is `dbo.UserDetails.RoleId` /
`UserDetails.RoleName`.

## UserDetails Identity Fields

`dbo.UserDetails` has 65 legacy columns. The RBAC service reads only:

- `_id`
- `UserName`
- `FirstName`, `LastName`
- `RoleId`, `RoleName`
- `TenantId`, `TenantName`
- `IsActive`
- `IsSuperUser`

The `Password` column exists but is not selected by any RBAC API and is never
returned. All 893 active users have a valid RoleId; **all active users currently
have an empty TenantId**, so tenant resolution falls back to the role's tenant.

## Lowercase Staging Tables

The database also contains empty lowercase tables:
`user_feature_mapping`, `user_access_control_mapping`, `user_role_mapping`.
They have primary keys but zero rows and are not the operational source. The
audit and new APIs use the populated PascalCase tables.

## SSO Tables

The embedded SSO module owns `sso_*` and `oauth2_*` tables, including
`sso_roles`, `sso_permissions`, `sso_role_permissions`, `sso_user_roles`,
`sso_signing_key_metadata` and `sso_flyway_schema_history`. These are a separate
identity/RBAC system and are not used for GroundOps feature permissions.

## Screenshot Cross-Check

| Screenshot value | Live value |
|---|---|
| 25 active roles | 25 roles, all active |
| 100 total features | 98 features (96 active) |
| Field Officer 20 of 100 | Field Officer 20 of 98 (96 active) |
| Mobile 19/35 | Mobile 19/34 |
| FieldForce 0/30 | FieldForce 0/29 (27 active) |
| Maps 1/1 | Maps 1/1 |

The differences are live-data changes since the screenshots, not permission
logic differences. The grant calculation matches the screenshot behavior.
