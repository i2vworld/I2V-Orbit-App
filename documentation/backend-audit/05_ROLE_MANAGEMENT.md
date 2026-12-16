# 05 - Role Management

## Reference UI

`Role features.png` shows the operational Role Permissions overview:

- Heading: “Role Permissions 25 active roles”
- Role cards: Unit head, Field Officer, Supervisor, Operations Manager,
  SquadManager, Admin, CCM, CAM, Head Office, Finance, Project manager, etc.
- Selecting a role opens the feature permission matrix.

`rolefeatures.png` shows the Field Officer matrix:

- Role selector: Field Officer
- “20 of 100 granted”
- Module-wise counts and feature checkboxes
- Search features
- Select all
- Save

The live database is the source of truth. The count denominator is the live
feature catalog, currently 98 total / 96 active.

## Role Storage

`dbo.Role` has 25 rows, all active and all `TE000001`:

| RoleId | RoleName | Geo access | Active |
|---|---|---|---|
| RL000001 | Unit head | UNITS | yes |
| RL000002 | Field Officer | FOT | yes |
| RL000003 | Supervisor | TERRITORIES | yes |
| RL000004 | Operations Manager | SQUADS | yes |
| RL000005 | SquadManager | SQUADS | yes |
| RL000006 | Admin | COUNTRY | yes |
| RL000007 | CCM | TERRITORIES | yes |
| RL000008 | CAM | SQUADS | yes |
| RL000010 | Rice Project PO | FOT | yes |
| RL000011 | Arize Development Officer | FOT | yes |
| RL000012 | Business Development officer | FOT | yes |
| RL000013 | CORN PROJECT OFFICER | FOT | yes |
| RL000014 | SUPER SPECIALITY FIELD OF/ T2T A | FOT | yes |
| RL000015 | SUPER SPECIALITY FIELD OF/ T2T C | FOT | yes |
| RL000016 | SUPER SPECIALITY FIELD OF/ T2T | FOT | yes |
| RL000017 | Corn Field officer | FOT | yes |
| RL000018 | Horticulture PO | FOT | yes |
| RL000019 | T2T | FOT | yes |
| RL000020 | Head Office | COUNTRY | yes |
| RL000021 | MArketing champion | SQUADS | yes |
| RL000022 | Project officer | COUNTRY | yes |
| RL000023 | FO CP | COUNTRY | yes |
| RL000024 | Finance  | COUNTRY | yes |
| RL000025 | Project manager | UNITS | yes |
| RL000026 | Marketing and transformation partner | UNITS | yes |

Notes:

- `RoleId` is the stable business identity. Role feature mappings use RoleId,
  not the display name.
- `Finance ` has a trailing space; `MArketing champion` has mixed case. Do not
  hardcode role names for authorization.
- There is no `RL000009`; 29 mapping rows reference this deleted role and are
  ignored by the RBAC service.
- All operational roles belong to `TE000001`.
- All active users have a valid RoleId; all active users have an empty
  UserDetails.TenantId, so the role tenant is used.

## Role APIs

### Existing role listing

`GET /api/admin/roles`

- Auth: Admin
- Source: `dbo.Role`
- Response: `RoleDto[]`
  - `id` (legacy `_id`)
  - `roleId` (business id)
  - `name`
  - `geoLevel`
  - `active`
  - `employeeCount` (computed from UserDetails.RoleName)
  - additive `tenantId`, `tenantName`

The React `AdminRolesPanel.jsx` consumes name/geoLevel/active/employeeCount; the
extra tenant fields are ignored by the existing UI.

### Existing role create/update

`POST /api/admin/roles`

`PUT /api/admin/roles/{_id}`

Request:

```json
{
  "name": "Role name",
  "geoLevel": "COUNTRY",
  "active": true,
  "tenantId": "TE000001"
}
```

- `tenantId` is optional for backward compatibility.
- New roles default to the single tenant currently used by modules/roles when
  the React form omits tenant.
- A role update preserves its tenant; moving a role between tenants is rejected.
- Renaming a role also updates the denormalized `UserDetails.RoleName` copy,
  matching the existing behavior. RoleFeatureMapping joins by RoleId, so role
  mappings remain attached.
- No DELETE endpoint; deactivation uses `active:false`.

### New role feature matrix

`GET /api/admin/roles/{roleId}/features`

- Auth: Admin
- Path `roleId` = business id such as `RL000002`.
- Optional query: `search`, `moduleId`.
- Response: `RolePermissionsDto`:

```json
{
  "roleId": "RL000002",
  "roleName": "Field Officer",
  "tenantId": "TE000001",
  "tenantName": "DIBBLE TECH PVT LTD",
  "active": true,
  "grantedCount": 20,
  "totalFeatures": 98,
  "activeFeatures": 96,
  "modules": [
    {
      "moduleId": "MO0001",
      "moduleName": "Mobile",
      "active": true,
      "grantedCount": 19,
      "totalFeatures": 34,
      "activeFeatures": 34,
      "features": [
        {
          "featureId": "FT0027",
          "aliasFeatureId": "ATTENDANCE",
          "featureName": "Attendance",
          "moduleId": "MO0001",
          "moduleName": "Mobile",
          "active": true,
          "granted": true,
          "readOnly": false,
          "source": "ROLE"
        }
      ]
    }
  ]
}
```

`grantedCount` is the count of active role mappings joined to active features.
`totalFeatures` is the full tenant feature catalog; `activeFeatures` excludes
inactive features. Module counts use the same rule. Inactive features are
included in the Admin matrix with `active:false` but can never be granted.

### New role feature save

`PUT /api/admin/roles/{roleId}/features`

Request:

```json
{
  "featureIds": ["FT0027", "FT0032"],
  "moduleId": null
}
```

- `featureIds` are `dbo.Feature.FeatureId` values.
- `moduleId` optional: when supplied only that module's mappings are replaced.
- `null`/absent module replaces the whole role.
- Empty list revokes all grants in the selected scope.
- The operation is transactional:
  1. Validate role exists/active and has a tenant.
  2. Validate module belongs to the role tenant (if supplied).
  3. Validate every selected feature exists in that tenant, is active, and is in
     the requested module.
  4. Set `IsActive='0'` for existing mappings in scope (no deletes).
  5. Set selected mappings to `IsActive='1'`, inserting missing rows with the
     real Feature/Module/Tenant denormalized fields.
  6. Return the reloaded role matrix.
- Inactive, cross-tenant and unknown feature IDs are rejected before any writes.
- `RoleFeatureMappingId` follows the existing `RFM` prefix; new ids are generated
  additively. Existing `Readonly` values are preserved on updates; new rows use
  `Readonly='0'`.
- This API was tested only against isolated H2 fixtures; no production role
  permissions were changed.

## Live Grant Counts

From the live database (mapping rows / active grants):

| Role | Mapping rows | Active grants |
|---|---:|---:|
| Admin | 93 | 56 |
| Field Officer | 35 | 20 |
| Head Office | 86 | 23 |
| Supervisor | 70 | 30 |
| Operations Manager | 93 | 49 |
| SquadManager | 68 | 24 |
| Unit head | 93 | 41 |
| CCM | 74 | 32 |
| Finance | 54 | 33 |
| Project manager | 92 | 44 |
| CAM | 0 | 0 |
| Other roles | 29-40 | 12-18 |

The live Field Officer matrix returned exactly:

- Mobile 19 granted / 34 total / 34 active
- Maps 1 / 1 / 1
- All other modules 0 granted
- Total 20 granted / 98 total / 96 active

This matches the screenshot behavior; the screenshot's 100/35/30 denominators
reflect older catalog data.

## Authorization

- All `/api/admin/**` role APIs require Admin/Administrator through the existing
  Bearer interceptor.
- A valid non-Admin Head Office token received 403 on `/api/admin/tenants`.
- The mobile app does not call the Admin role APIs.
- Inactive roles produce no effective permissions and cannot be saved.

## Current Frontend Status

The reference-matched Role Permissions and Role Features screens are now
implemented in `documentation/admin-dashboard/`:

- `RolePermissionsPanel.jsx` renders the live role-card overview and assignment
  matrix.
- The screen uses FeatureId as the checkbox identity.
- It saves through `PUT /api/admin/roles/{roleId}/features` and reloads the
  persisted matrix.

A role-details endpoint `GET /api/admin/roles/{roleId}` and an optional
`active=true` role-list filter were added as backward-compatible API
capabilities.

## Remaining Gaps

- No role deletion (intentional; preserve existing Admin behavior).
- Multi-role assignment is not implemented. `dbo.UserRoleMapping` has one stale
  row; the operational source is the single `UserDetails.RoleId`.
- Inactive roles can be read but cannot be saved.

## Source Files

- `backend/src/main/java/com/attendance/management/controller/AdminCatalogController.java`
- `backend/src/main/java/com/attendance/management/controller/AdminWriteController.java`
- `backend/src/main/java/com/attendance/management/controller/AdminRbacController.java`
- `backend/src/main/java/com/attendance/management/service/AdminCatalogService.java`
- `backend/src/main/java/com/attendance/management/service/AdminWriteService.java`
- `backend/src/main/java/com/attendance/management/service/RbacService.java`
- `backend/src/main/java/com/attendance/management/entity/AppRole.java`
- `backend/src/main/java/com/attendance/management/dto/RoleDto.java`
- `backend/src/main/java/com/attendance/management/dto/RolePermissionsDto.java`
- `frontend/src/components/admin/AdminRolesPanel.jsx`
