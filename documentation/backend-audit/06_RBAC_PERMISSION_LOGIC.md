# 06 - RBAC Permission Logic

## Source of Truth

Operational feature RBAC is stored in:

- `dbo.Role` - roles
- `dbo.Module` - modules
- `dbo.Feature` - active/inactive features
- `dbo.RoleFeatureMapping` - role grants
- `dbo.UserFeatureMapping` - legacy user overrides
- `dbo.UserDetails` - the user's assigned RoleId/RoleName and tenant fallback
- `dbo.Tenants` - tenant registry

`dbo.UserAccessControlMapping` is a data-scope staging table and is **not** a
feature permission source. `dbo.UserRoleMapping` is not used (one stale row).
The SSO tables are a separate RBAC system.

## Grant Semantics Verified From Live Data

For a role and tenant:

```text
granted feature = Feature.IsActive = true
                  AND RoleFeatureMapping.IsActive = true
                  AND RoleFeatureMapping.RoleId  = user's RoleId
                  AND RoleFeatureMapping.TenantId = resolved tenant
                  AND RoleFeatureMapping.FeatureId = Feature.FeatureId
```

Confirmed rules:

1. A mapping row with `IsActive='1'` grants the feature.
2. A mapping row with `IsActive='0'` does not grant it.
3. A missing mapping row means the role does not have the feature.
4. A feature with `Feature.IsActive='0'` is never granted, even if a mapping is
   active. The live database currently has no active mapping to an inactive
   feature.
5. Mapping rows whose FeatureId no longer exists (2 orphan rows) are ignored.
6. Mapping rows for a role that no longer exists (29 rows for `RL000009`) are
   ignored.
7. Multiple mapping rows for the same role/feature are resolved as grant if any
   row is active; the live data has no duplicates.

Verified live example:

| Role | Mapping rows | Active grants | Active catalog |
|---|---:|---:|---:|
| Field Officer | 35 | 20 | 98 total / 96 active |
| Head Office | 86 | 23 | 98 total / 96 active |

Field Officer module counts from the API match the screenshot logic:

- Mobile 19 granted / 34 total / 34 active
- Maps 1 / 1 / 1
- Other modules 0 granted

The screenshot says Mobile 19/35 and 20/100 because the catalog had 100 features
at capture time. The live catalog is 98 / 96.

## Tenant Resolution

All active users currently have an empty `UserDetails.TenantId`. The resolver:

1. Resolves the role by `UserDetails.RoleId` (fallback by role name when RoleId
   is missing).
2. Uses the role's `TenantId` as the effective tenant.
3. Falls back to the user's tenant only if the role tenant is blank.
4. Resolves the role name from the role registry, not a hardcoded list.

Live result for the Head Office test account: role `RL000020`, effective tenant
`TE000001`, even though the user row has an empty tenant.

## Effective Permission Algorithm

The implemented `RbacService` performs:

```text
resolve user (active, RoleId, RoleName)
resolve role by RoleId
resolve tenant from role, fallback to user
load tenant modules
load tenant features (all, then filter active)
load role mappings for RoleId + tenant
build role grants:
    for each active feature:
        if mapping exists and mapping.IsActive:
            grant with source ROLE and mapping.Readonly
load user overrides for UserName + tenant
build valid user overrides:
    FeatureId must exist in the tenant
    feature must be active
    override alias (if present) must match Feature.AliasFeatureId
    override module (if present) must match Feature.ModuleId
apply overrides:
    valid IsActive=1 -> grant with source USER_GRANT
    valid IsActive=0 -> revoke role grant
    if both exist for the same feature, the active grant wins
filter to active features and deduplicate by FeatureId
sort by ModuleId then FeatureId
```

An inactive role is treated as no role grants. The user can still have a profile
and a role name, but effective permissions are empty and the mobile role-active
flag is false.

## User Override Precedence - Verification Status

`dbo.UserFeatureMapping` behaves like a user-level override table: it carries
UserName, TenantId, FeatureId, Alias, Module, IsActive and denormalized role
fields. The Spring Boot backend had no existing override-resolution code, so the
rule was reconstructed from the table schema and usage:

- Valid user override wins over the role mapping.
- `IsActive=1` grants the feature.
- `IsActive=0` revokes the role grant.
- If both an active grant and a revoke exist for one feature, the active grant
  wins.
- `RoleId` is treated as denormalized context; matching is by user, tenant and
  feature identity.

**Verification status: requires product confirmation.** The live table has only
5 stale rows and **no valid override for a current user/tenant/feature**:

- Most rows have an empty FeatureId and obsolete role names.
- One row references FT0001 with alias `FEATUREB` and module `Module B`, which do
  not match the live catalog.
- No current user's effective permissions change because of overrides.

The conservative validation means stale rows cannot accidentally grant a live
feature. The mobile Head Office test account has 23 role grants, 23 effective
permissions and 0 override rows.

## Inactive and Stale Data Handling

- Inactive features are shown in the Admin role matrix with `active:false` but
  cannot be granted and are excluded from effective permissions and the mobile
  catalog.
- Orphan mappings and deleted-role mappings are ignored.
- Duplicate aliases do not affect permission identity; FeatureId is used.
- Empty `UserAccessControlMapping` scope is not used for features.
- No production permission row was changed during the audit.

## Role Permission Matrix Contract

`GET /api/admin/roles/{roleId}/features` returns:

- `grantedCount` - active mappings joined to active features
- `totalFeatures` - full tenant catalog (currently 98)
- `activeFeatures` - active catalog (currently 96)
- `modules[]` - module id/name/status and counts
- `features[]` - feature id, alias, name, module, active, granted, readOnly,
  source

Inactive features are included in this Admin response but have `active:false`
and `granted:false`. `source` is `ROLE` for role grants and `USER_GRANT` for
valid user override grants; ungranted features have no source.

`search` and `moduleId` filter the displayed features while the header counts
remain the full role/catalog counts.

## Role Permission Save Contract

`PUT /api/admin/roles/{roleId}/features`

```json
{
  "featureIds": ["FT0027", "FT0032"],
  "moduleId": "MO0001"
}
```

Transactional behavior:

1. Validate role exists, is active and has a tenant.
2. If `moduleId` is supplied, validate it belongs to the role tenant.
3. Validate every FeatureId exists in the tenant, is active, and belongs to the
   requested module.
4. Revoke existing mappings in scope by setting `IsActive='0'` (no deletes).
5. Grant selected features:
   - update existing rows to `IsActive='1'`
   - insert missing rows with catalog denormalization, `Readonly='0'`,
     `IsSync='0'`, CreatedBy='Admin', CreatedDate
6. Reload and return the role matrix.

`moduleId=null` replaces the whole role. An empty `featureIds` list revokes the
selected scope. Unknown, cross-tenant or inactive features fail before any
write. New `RoleFeatureMappingId` values use the existing `RFM` prefix style.
Existing mapping rows are preserved; there is no delete.

This path was exercised only with isolated H2 fixtures, including save/reload,
module scoping, inactive/unknown rejection and inactive roles. It was not called
against production data.

## Mobile Effective Permission Contract

`GET /api/mobile/permissions` returns only the authenticated user's effective
grants with source ROLE or USER_GRANT. `GET /api/mobile/features` returns the
active catalog with `granted` flags and module grouping.

Because aliases are not unique, mobile navigation should use `featureId` as the
permission identity and may display alias/name/module. The API includes both.

## Source Files

- `backend/src/main/java/com/attendance/management/service/RbacService.java`
- `backend/src/main/java/com/attendance/management/controller/MobileRbacController.java`
- `backend/src/main/java/com/attendance/management/controller/AdminRbacController.java`
- `backend/src/main/java/com/attendance/management/dto/RolePermissionsDto.java`
- `backend/src/main/java/com/attendance/management/dto/EffectivePermissionsDto.java`
- `backend/src/main/java/com/attendance/management/dto/MobileFeatureCatalogDto.java`
- `backend/src/main/java/com/attendance/management/dto/UserPermissionsAuditDto.java`
- `backend/src/main/java/com/attendance/management/dto/RbacFeatureDto.java`
- `backend/src/main/java/com/attendance/management/dto/RbacModuleDto.java`
- `backend/src/main/java/com/attendance/management/dto/RbacUserOverrideDto.java`
- `backend/src/main/java/com/attendance/management/dto/RolePermissionSaveRequest.java`
- `backend/src/test/java/com/attendance/management/service/RbacServiceTest.java`
- `backend/src/test/resources/rbac-test-schema.sql`
