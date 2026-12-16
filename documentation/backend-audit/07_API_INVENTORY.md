# 07 - API Inventory

Legend:

- **WORKING** - implemented and verified.
- **EXTENDED** - existing contract preserved with additive fields/filters.
- **NEW** - added by this audit.
- **INCOMPLETE** - partially available or requires product confirmation.
- **MISSING** - not implemented.

All `/api/admin/**` endpoints require an Admin/Administrator GroundOps JWT.
All `/api/mobile/**` endpoints require any valid active GroundOps JWT and are
scoped to the token subject.

## Authentication and Profile

| Status | Method | URL | Request | Response | Tables |
|---|---|---|---|---|---|
| WORKING (unchanged) | POST | `/api/auth/login` | `{username,password}` | `LoginUserDto` | UserDetails |
| WORKING (prior) | POST | `/api/auth/mobile/login` | `{username,password}` | `LoginUserDto` | UserDetails |
| EXTENDED | GET | `/api/auth/me` | Bearer | `{id,username,displayName,role,roleId,tenantId,tenantName,active,superUser}` | UserDetails |
| WORKING (separate) | POST | `/api/auth/sso/exchange` | SSO code payload | GroundOps JWT | SSO tables |
| WORKING (separate) | various | `/oauth2/**`, `/.well-known/**`, `/userinfo` | OIDC | OIDC | SSO tables |

`LoginUserDto`:

```json
{
  "id": "string",
  "username": "string",
  "displayName": "string",
  "role": "string",
  "accessToken": "<jwt>",
  "tokenType": "Bearer",
  "expiresAt": 0
}
```

## Tenant APIs

| Status | Method | URL | Request | Response | Tables |
|---|---|---|---|---|---|
| NEW | GET | `/api/admin/tenants` | none | `TenantDto[]` | Tenants |

`TenantDto`: `{id, tenantId, tenantName}`.

## Feature APIs

| Status | Method | URL | Request | Response | Tables |
|---|---|---|---|---|---|
| EXTENDED | GET | `/api/admin/features?search=&tenantId=` | optional filters | `CatalogRowDto[]` | Feature |
| WORKING | POST | `/api/admin/features` | CatalogRowDto | `{saved:true}` | Feature, Module, Tenants |
| WORKING | PUT | `/api/admin/features/{_id}` | CatalogRowDto | `{saved:true}` | Feature, Module, Tenants |
| EXTENDED | GET | `/api/admin/modules?tenantId=` | optional tenant | `CatalogRowDto[]` | Module |
| WORKING | POST/PUT | `/api/admin/modules`, `/api/admin/modules/{_id}` | CatalogRowDto | `{saved:true}` | Module, Tenants |

Feature request (tenant optional because the module tenant is used):

```json
{
  "parent": "Mobile",
  "name": "Feature name",
  "code": "ALIASFEATUREID",
  "active": true,
  "tenantId": "TE000001"
}
```

`CatalogRowDto` includes `id`, `parent`, `name`, `code`, `active` and additive
`tenantId`, `tenantName`. Module and feature rows are tenant-scoped.

## Role APIs

| Status | Method | URL | Request | Response | Tables |
|---|---|---|---|---|---|
| EXTENDED | GET | `/api/admin/roles` | none | `RoleDto[]` | Role, UserDetails |
| WORKING | POST | `/api/admin/roles` | RoleDto | `{saved:true}` | Role, Tenants |
| WORKING | PUT | `/api/admin/roles/{_id}` | RoleDto | `{saved:true}` | Role, UserDetails, Tenants |
| NEW | GET | `/api/admin/roles/{roleId}/features?search=&moduleId=` | optional filters | `RolePermissionsDto` | Role, Module, Feature, RoleFeatureMapping |
| NEW | PUT | `/api/admin/roles/{roleId}/features` | `{featureIds:[], moduleId}` | reloaded `RolePermissionsDto` | RoleFeatureMapping, Role, Feature |

`RoleDto` includes `id`, `roleId`, `name`, `geoLevel`, `active`,
`employeeCount` and additive `tenantId`, `tenantName`.

## User Permission Audit

| Status | Method | URL | Request | Response | Tables |
|---|---|---|---|---|---|
| NEW | GET | `/api/admin/users/{username}/features` | path username | `UserPermissionsAuditDto` | UserDetails, Role, RoleFeatureMapping, UserFeatureMapping, Feature |

The audit response includes:

- user/role/tenant identity and active flags
- `roleGrantedCount`
- `effectiveCount`
- `roleGrants[]`
- `overrides[]` with `valid` and a non-secret `reason`
- `effectivePermissions[]`

There is no Admin save endpoint for user overrides. The current override table is
stale and has no valid live rows.

## Mobile RBAC APIs

| Status | Method | URL | Request | Response | Tables |
|---|---|---|---|---|---|
| NEW | GET | `/api/mobile/permissions` | Bearer | `EffectivePermissionsDto` | UserDetails, Role, Feature, RoleFeatureMapping, UserFeatureMapping |
| NEW | GET | `/api/mobile/features?search=&moduleId=` | Bearer + optional filters | `MobileFeatureCatalogDto` | same as above + Module |

`EffectivePermissionsDto`:

```json
{
  "id": "string",
  "username": "string",
  "displayName": "string",
  "roleId": "RL000020",
  "roleName": "Head Office",
  "tenantId": "TE000001",
  "tenantName": "DIBBLE TECH PVT LTD",
  "active": true,
  "superUser": false,
  "grantedCount": 23,
  "activeFeatures": 96,
  "permissions": [
    {
      "id": "string",
      "featureId": "FT0001",
      "aliasFeatureId": "ATTENDENCE",
      "featureName": "Attendence",
      "moduleId": "MO0001",
      "moduleName": "Mobile",
      "active": true,
      "granted": true,
      "readOnly": false,
      "source": "ROLE"
    }
  ]
}
```

`MobileFeatureCatalogDto` returns the active catalog grouped by module with
`granted` flags, module counts and `roleActive`.

`RolePermissionsDto` returns the Admin matrix with all tenant features, including
inactive features marked `active:false`.

## Other Existing Admin APIs (Unchanged)

| Method | URL | Notes |
|---|---|---|
| GET | `/api/admin/brands` | Read-only |
| POST/PUT | `/api/admin/brands` | Add/edit only |
| GET | `/api/admin/lookup-categories`, `/api/admin/lookup-items` | Read-only |
| POST/PUT | `/api/admin/lookup-categories`, `/api/admin/lookup-items` | Add/edit only |
| GET | `/api/admin/geo?level=` | Read-only L2-L5 |
| POST/PUT | `/api/admin/geo/{level}` | Add/edit only |
| GET | `/api/admin/users` | User directory |
| POST/PUT | `/api/admin/users`, `/api/admin/users/{id}` | Add/edit |
| PUT | `/api/admin/users/{id}/password` | Admin password reset |
| GET | `/api/admin/user-roles` | Minimal user/role list |

These were not changed except for tenant-aware module/feature/role writes and
additive tenant fields.

## Missing / Not Implemented

| Capability | Status | Notes |
|---|---|---|
| User override save API | MISSING | No Admin UI/source evidence; live override table is stale |
| Multi-role assignment | MISSING | UserDetails has one RoleId; UserRoleMapping is stale |
| Feature alias uniqueness enforcement | MISSING | Live duplicates exist; no DB constraint; not invented |
| Feature delete | MISSING (intentional) | Existing Admin design is add/edit/activate only |
| Feature-level enforcement on every attendance endpoint | MISSING | Existing JWT/workspace scopes protect data; mobile gates UI from permissions |
| Tenant CRUD | MISSING | Only tenant read for the Add Feature selector |
| Role Features React Admin screen | MISSING | Backend API ready; operational panel is external |
| KYC | MISSING | Screenshot KYC button has no backend feature |
| Per-user permission override precedence confirmation | REQUIRES VERIFICATION | Conservative resolver implemented; no valid live rows |

## Authorization Matrix

| Caller | `/api/mobile/**` | `/api/admin/**` |
|---|---|---|
| No token | 401 | 401 |
| Valid non-Admin token | 200 (own data) | 403 |
| Valid Admin token | 200 (own data) | 200 |

Live verification: Head Office token returned 200 on mobile permissions and 403
on Admin tenants; no token returned 401 on both. A local test-only Admin JWT was
used for Admin GET verification.
