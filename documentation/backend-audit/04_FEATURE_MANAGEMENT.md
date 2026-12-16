# 04 - Feature Management

## Reference UI

The screenshot `user management features.png` shows the operational Feature
table:

| Column | Example |
|---|---|
| Module name | Mobile |
| Feature name | Attendence |
| Alias feature Id | ATTENDENCE |
| Status | green active dot |
| Actions | edit |
| Add feature | red FAB |

`usermanagement features.png` shows the Add Features modal with:

- Choose tenant
- Choose module
- Feature name
- Active toggle
- Save / Cancel

The new reference-matched Admin Dashboard in
`documentation/admin-dashboard/ADMIN_DASHBOARD_IMPLEMENTATION.md` implements the
tenant selector in `frontend/src/components/admin-dashboard/FeatureFormModal.jsx`.
The backend also writes resolved `TenantId`/`TenantName` values and can derive a
missing alias from the feature name. The older `AdminFeaturesPanel.jsx` remains
in the repository for reference and compatibility.

## Feature Storage

`dbo.Feature` (98 rows, all `TE000001`, 96 active):

```text
_id
FeatureId           business key FT####
AliasFeatureId      alias, not unique
FeatureName         display name
ModuleId            MO####
ModuleName
IsActive            1/0
TenantId, TenantName
CreatedBy, CreatedDate, UpdatedBy, UpdatedDate
IsSync, SyncDate, __mongo_raw
```

FeatureId is the permission identity used by role mappings and the new APIs.
AliasFeatureId is displayed for navigation but duplicates exist in live data:

- `ADDADVANCEAGAINSTACTIVITY` (FT0070 active, FT0071 inactive)
- `CREATESUPPLIESREQUEST` (FT0072, FT0073)
- `DEALERS` (FT0009, FT0033)
- `GROWERS` (FT0007, FT0093)
- `LOOKUPS` (FT0025, FT0082)
- `NIGHTHALT` (FT0037, FT0049)

There is no database uniqueness constraint and the existing Admin save does not
enforce alias uniqueness. This audit deliberately did not add a new uniqueness
rule that would diverge from the operational Admin Panel. Mobile clients should
identify features by FeatureId.

## Feature APIs

### Existing read APIs (working)

`GET /api/admin/features`

- Auth: Admin
- Query: optional `search`, optional `tenantId`, optional `moduleId`
- Response: `CatalogRowDto[]`
- Existing fields: `id`, `parent` (module name), `name`, `code` (alias),
  `active`
- Additive fields: `tenantId`, `tenantName`
- Search matches feature name, alias or module name; `moduleId` filters by module.
- Without parameters it preserves the old full-list behavior used by the React
  Admin Panel.

`GET /api/admin/modules`

- Auth: Admin
- Query: optional `search`, optional `tenantId`
- Response: `CatalogRowDto[]` with module id/name/active and tenant fields.

`GET /api/admin/tenants`

- Auth: Admin
- Response: `TenantDto[]` (`id`, `tenantId`, `tenantName`)
- New endpoint needed by the Add Feature tenant selector.

### Existing writes (working, now tenant-aware)

`POST /api/admin/features`

```json
{
  "parent": "Mobile",
  "name": "Feature name",
  "code": "ALIASFEATUREID",
  "active": true,
  "tenantId": "TE000001"
}
```

- `id` is absent for create.
- `tenantId` is optional for backward compatibility. If omitted, the tenant is
  resolved from the selected module (current React UI behavior).
- If multiple modules share the same name across tenants, the request is
  rejected and a tenant must be supplied.
- The insert now writes `TenantId` and `TenantName`; previously these were left
  NULL by this backend.

`PUT /api/admin/features/{_id}`

- Same body.
- The feature's existing tenant is preserved/matched; moving a feature between
  tenants is rejected.
- The update now also repairs missing `TenantId`/`TenantName`.
- There is intentionally no DELETE endpoint. Deactivation is done with
  `active:false`.

Module and role creation received the same tenant handling:

- `POST/PUT /api/admin/modules`
- `POST/PUT /api/admin/roles`

New modules and roles default to the single tenant currently used by existing
modules when the request omits a tenant, preserving the React Admin UI on the
current single-tenant operational data. If more than one tenant is actively
used, the caller must select a tenant.

## Status and Inactive Features

- Status is the `IsActive` text value (`1`/`0`, also accepts `true`/`yes`).
- Two live features are inactive: FT0071 and FT0086, both in FieldForce.
- The Admin role matrix includes inactive features with `active:false` so the UI
  can show them without allowing a grant.
- The mobile feature catalog exposes active features only.
- `PUT /api/admin/roles/{roleId}/features` rejects inactive feature IDs.
- Role/effective resolution intersects grants with active features.

## Tenant Rules

Verified live data:

- `TE000001` = DIBBLE TECH PVT LTD (all roles/modules/features)
- `TE000002` = DIBBLE AGRI (no roles/modules/features)

The Add Feature modal's tenant selection is supported by
`GET /api/admin/tenants`; the module selection can be scoped with
`GET /api/admin/modules?tenantId=...`. Feature creation validates that the
selected module belongs to the selected tenant.

## Feature Counts

| Module | Total | Active |
|---|---:|---:|
| Mobile | 34 | 34 |
| Attendance | 2 | 2 |
| Home | 1 | 1 |
| Dealers | 1 | 1 |
| Orders | 1 | 1 |
| Growers | 4 | 4 |
| Maps | 1 | 1 |
| FieldForce | 29 | 27 |
| Admin | 19 | 19 |
| General activities | 3 | 3 |
| ANALYTICS | 1 | 1 |
| HOSUPPLIES | 1 | 1 |
| INTELLIGENCE | 1 | 1 |
| **Total** | **98** | **96** |

The screenshots show 100 total features at capture time; the live catalog now
has 98 (two FieldForce features deactivated and other data changes). Grant
logic is unchanged.

## Source Files

- `backend/src/main/java/com/attendance/management/controller/AdminCatalogController.java`
- `backend/src/main/java/com/attendance/management/controller/AdminWriteController.java`
- `backend/src/main/java/com/attendance/management/service/AdminCatalogService.java`
- `backend/src/main/java/com/attendance/management/service/AdminWriteService.java`
- `backend/src/main/java/com/attendance/management/entity/Feature.java`
- `backend/src/main/java/com/attendance/management/entity/AppModule.java`
- `backend/src/main/java/com/attendance/management/dto/CatalogRowDto.java`
- `backend/src/main/java/com/attendance/management/dto/TenantDto.java`
- `frontend/src/components/admin/AdminFeaturesPanel.jsx`
- `frontend/src/components/admin/AdminModulesPanel.jsx`
