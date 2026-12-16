# Admin Dashboard - API Mapping

Audit date: 2026-12-11

## Authentication

| Item | Value |
|---|---|
| Login | `POST /api/auth/login` |
| Mobile/login for non-Admin users | `POST /api/auth/mobile/login` |
| Token | GroundOps JWT, `Authorization: Bearer <token>` |
| Admin gate | `/api/admin/**` requires Admin/Administrator in `BearerTokenInterceptor` |
| Frontend route gate | `RequireAdmin` redirects non-Admin users away from `/admin` |
| Backend authorization test | Head Office token on `/api/admin/roles` returned 403 |
| Unauthenticated test | `/api/admin/roles` without a token returned 401 |

The frontend does not fabricate Admin privileges. All admin data and writes pass
through the existing backend authorization layer.

## A. Tenants

| Item | Value |
|---|---|
| Method / URL | `GET /api/admin/tenants` |
| Request | none |
| Response | `TenantDto[]`: `id`, `tenantId`, `tenantName` |
| Auth | Admin bearer token |
| Database | `dbo.Tenants` |
| Local verification | 200; 2 tenants (`TE000001`, `TE000002`) |
| Frontend use | Add Feature tenant selector |

## B. Roles

### Role list

| Item | Value |
|---|---|
| Method / URL | `GET /api/admin/roles?active=true` |
| Request | optional `active` filter; omitted for backward compatibility |
| Response | `RoleDto[]`: `id`, `roleId`, `name`, `geoLevel`, `active`, `employeeCount`, `tenantId`, `tenantName` |
| Auth | Admin |
| Database | `dbo.Role`; employee counts from `dbo.UserDetails` |
| Local verification | 200; 25 roles, all active |

### Role details

| Item | Value |
|---|---|
| Method / URL | `GET /api/admin/roles/{roleId}` |
| Request | business RoleId, e.g. `RL000020` |
| Response | one `RoleDto` |
| Auth | Admin |
| Database | `dbo.Role`, `dbo.UserDetails` |
| Local verification | 200; `RL000020` = Head Office |
| Compatibility | Additive endpoint; existing list behavior unchanged |

### Role writes (existing)

- `POST /api/admin/roles`
- `PUT /api/admin/roles/{_id}`

Request body: `name`, `geoLevel`, `active`, optional `tenantId`.
Existing tenant/role-write behavior is preserved.

## C. Modules

| Item | Value |
|---|---|
| Method / URL | `GET /api/admin/modules?search=&tenantId=` |
| Request | both filters optional |
| Response | `CatalogRowDto[]`: `id`, `parent`, `name`, `code` (ModuleId), `active`, `tenantId`, `tenantName` |
| Auth | Admin |
| Database | `dbo.Module` |
| Local verification | 200; 13 modules for `TE000001`; `search=Mobile` returned 1 |
| Compatibility | No-parameter call still returns the full module list |

Module writes (existing): `POST /api/admin/modules`, `PUT /api/admin/modules/{_id}`.

## D. Features

### Feature list/filter

| Item | Value |
|---|---|
| Method / URL | `GET /api/admin/features?search=&tenantId=&moduleId=` |
| Request | all filters optional; `search` matches feature name, alias or module name |
| Response | `CatalogRowDto[]`: `id`, `parent` (module name), `name`, `code` (alias), `active`, `tenantId`, `tenantName` |
| Auth | Admin |
| Database | `dbo.Feature` |
| Local verification | 200; 98 features; `moduleId=MO0001` returned 34; `search=night` returned 2 |
| Compatibility | `search` and `tenantId` behavior preserved; `moduleId` is additive |

### Feature create

| Item | Value |
|---|---|
| Method / URL | `POST /api/admin/features` |
| Request | `parent` (module name), `name`, `active`, optional `code`, optional `tenantId` |
| Response | `{ "saved": true }` |
| Auth | Admin |
| Database | `dbo.Feature`; module/tenant resolved from `dbo.Module` |
| Alias behavior | If `code` is omitted/blank, the backend derives it from the feature name using the live catalog convention: uppercase with whitespace removed |
| Local verification | 200; create through the Add Features modal produced a backend-generated alias |

The derivation was chosen only after checking the live data: all 98 existing
feature aliases equal `UPPER(REPLACE(FeatureName, ' ', ''))`. Aliases are not
unique in the live data, so `FeatureId` remains the permission identity.

### Feature update

| Item | Value |
|---|---|
| Method / URL | `PUT /api/admin/features/{_id}` |
| Request | same body; the existing alias is sent by the edit form when present |
| Response | `{ "saved": true }` |
| Auth | Admin |
| Database | `dbo.Feature` |
| Local verification | 200; feature name edit persisted and reloaded |
| Compatibility | Existing tenant-preservation and no-delete behavior unchanged |

The feature UI never uses alias as permission identity and never grants inactive
features.

## E. Role Features

### Read matrix

| Item | Value |
|---|---|
| Method / URL | `GET /api/admin/roles/{roleId}/features?search=&moduleId=` |
| Request | business RoleId; optional filters |
| Response | `RolePermissionsDto` |
| Auth | Admin |
| Database | `dbo.Role`, `dbo.Tenant`, `dbo.Module`, `dbo.Feature`, `dbo.RoleFeatureMapping` |
| Local verification | 200; `RL000020` Head Office matrix returned modules and grants |

`RolePermissionsDto` fields:

```text
roleId, roleName, tenantId, tenantName, active,
grantedCount, totalFeatures, activeFeatures,
modules[] {
  id, moduleId, moduleName, active,
  grantedCount, totalFeatures, activeFeatures,
  features[] {
    id, featureId, aliasFeatureId, featureName,
    moduleId, moduleName, active, granted, readOnly, source
  }
}
```

### Save matrix

| Item | Value |
|---|---|
| Method / URL | `PUT /api/admin/roles/{roleId}/features` |
| Request | `{ "featureIds": ["FT0027"], "moduleId": null }` |
| Response | reloaded `RolePermissionsDto` |
| Auth | Admin |
| Database | `dbo.RoleFeatureMapping`; uses FeatureId |
| Local verification | 200; selected grant persisted; unchecked feature was revoked after reload |
| Validation | unknown/inactive/cross-tenant feature IDs rejected before writes |
| Compatibility | Existing transactional full-role or module-scoped save behavior unchanged |

The frontend sends the complete selected active feature set with `moduleId:null`
when Save is pressed. This makes the UI state and persisted role state the same
across every module.

## F. User Features

| Item | Value |
|---|---|
| Method / URL | `GET /api/admin/users/{username}/features` |
| Request | username path variable |
| Response | `UserPermissionsAuditDto`: user identity, assigned role, role grant count, effective count, role grants, overrides, effective permissions |
| Auth | Admin |
| Database | `dbo.UserDetails`, `dbo.Role`, `dbo.Feature`, `dbo.RoleFeatureMapping`, `dbo.UserFeatureMapping` |
| Local verification | 200; `RIslam` audit returned role, counts, grants and overrides arrays |
| Frontend use | Available through the admin API client for audit workflows |

## Supporting Admin APIs Reused

| API | Purpose |
|---|---|
| `GET /api/admin/users` | Users table and user detail source |
| `GET /api/admin/user-roles` | Username-to-role lookup |
| `GET /api/admin/geo?level=` | User geo selectors |
| `GET /api/admin/products`, lookups, brands | Existing admin sub-tabs |
| `POST/PUT /api/admin/users` | Existing user writes |
| `PUT /api/admin/users/{_id}/password` | Existing password reset |

## Live Local Verification Summary

| Capability | Result |
|---|---|
| Tenants | 2 |
| Roles | 25 active |
| Modules | 13 (tenant `TE000001`) |
| Features | 98 total / 96 active |
| Role feature matrix | 200 with module and feature counts |
| Role feature save | 200; persisted and reloaded |
| Feature create | 200; alias generated and row visible |
| Feature update | 200; name/status persisted |
| Unauthorized admin API | 401 without token; 403 with Head Office token |
| Admin-only login | 200 with active Admin account |
