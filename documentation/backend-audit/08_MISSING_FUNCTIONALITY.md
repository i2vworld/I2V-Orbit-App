# 08 - Missing Functionality

## Audit Result Summary

The existing backend had a working operational catalog and authentication but did
not expose the role-feature permission system used by the operational Admin
Panel. Mobile clients could log in but could not obtain effective permissions,
the feature/module catalog, or role-aware access data.

The RBAC assignment logic in the operational Admin Panel is not present in the
Spring Boot repository. The database tables and the four screenshots were used as
the authoritative behavior references. This is explicitly recorded for the parts
that could not be proven from Spring Boot source.

## What Was Missing Before This Audit

| Capability | Before | Now |
|---|---|---|
| Tenant list API | Missing | `GET /api/admin/tenants` |
| Tenant-aware feature create/update | Missing | Implemented from module tenant |
| Tenant-aware module/role create | Missing | Default/validated tenant |
| Feature search/filter on API | Client-side only | Optional `search`/`tenantId` on Admin features |
| Module tenant filter | Missing | Optional `tenantId` |
| Role permissions read | Missing | `GET /api/admin/roles/{roleId}/features` |
| Role permissions save | Missing | `PUT /api/admin/roles/{roleId}/features` |
| Role-wise feature counts | Missing | Included in role feature response |
| User permission audit | Missing | `GET /api/admin/users/{username}/features` |
| Effective user permissions | Missing | `GET /api/mobile/permissions` |
| Mobile feature/module catalog | Missing | `GET /api/mobile/features` |
| Profile role/tenant fields | Role only | `/api/auth/me` extended |
| Tenant fallback from role | Missing | Implemented (all users have empty tenant) |

## Implemented Functionality

### Tenant-aware catalog writes

`AdminWriteService` now resolves and persists `TenantId`/`TenantName` for:

- new/updated features (derived from and validated against the selected module)
- new/updated modules (request tenant or single used tenant)
- new/updated roles (request tenant or single used tenant)

Existing calls from the React Admin Panel omit tenant and continue to work on
the current single-tenant operational data.

The portable next-id generator replaced the SQL Server-specific `TRY_CAST`
sequence query with prefix parsing in Java. This preserves `BR####`, `L2####`,
`MO####`, `FT####`, `RL######` allocation and tolerates legacy non-numeric ids.
This change was needed to test writes against H2 without changing API behavior.

### RBAC read APIs

`RbacService` computes role grants and effective permissions from the existing
tables. It handles:

- active/inactive features
- missing mappings
- `IsActive` grant/revoke rows
- orphan/deleted-role mappings
- role tenant resolution
- inactive roles
- stale user override rows
- module/feature grouping and counts
- aliases and FeatureId identity

### Admin role permission save

Transactional save uses only `dbo.RoleFeatureMapping`:

- validates role, tenant, module and selected FeatureIds
- rejects inactive/unknown/cross-tenant features before writes
- revokes in scope by updating `IsActive='0'` (no deletes)
- grants by updating/inserting mapping rows
- reloads counts after save
- supports module-scoped select-all/save

### Authorization

- New Admin APIs inherit the existing Admin-only Bearer path rule.
- New mobile APIs use the token subject and never accept a username parameter.
- Inactive users are rejected by mobile permission APIs.
- Non-Admin tokens received 403 on Admin endpoints in live verification.

## Intentionally Not Implemented

### User override save

No save endpoint was added. The screenshot set does not include a user override
screen, the live `UserFeatureMapping` table contains only stale rows, and there
is no existing Spring Boot write path. Adding a save API without a confirmed
product workflow would risk creating a second RBAC UI/behavior. Read/audit is
available through the Admin user endpoint; effective resolution supports strict
valid overrides.

### Multi-role assignment

The operational user has a single `RoleId` in `UserDetails`. `UserRoleMapping`
contains one stale row and no current role. Multi-role semantics were not
invented. If GroundOps later requires multiple roles, the precedence and session
contract must be specified first.

### Feature alias uniqueness

The live Feature table has six duplicate alias values, has no DB unique
constraint and the existing Admin save does not enforce uniqueness. Adding a new
constraint would break existing data/Admin behavior. FeatureId is used as the
permission identity; aliases are display/navigation values only.

### Feature delete and explicit activate/deactivate routes

The Admin design is add/edit only; activation is the existing `IsActive` field
through `PUT`. No DELETE endpoint was added. Deactivating a feature removes it
from effective permissions and the mobile catalog automatically.

### Feature-level enforcement on all business APIs

The existing attendance/activity/demo APIs are protected by JWT and the
workspace data-scope filter, not by feature aliases. Retrofitting per-alias
checks across every endpoint would be a broad behavioral change and could break
the Admin Panel. The mobile app should use the server-issued effective
permissions for navigation/screen gating. This is a documented remaining gap for
a future hardening task.

### React Admin Role Features screen

The backend APIs are ready, but the React Admin UI in this repository does not
contain a Role Features screen. The operational Admin Panel at the external
Admin URL remains unchanged. Building that UI was outside this backend audit.

### Tenant CRUD

Only tenant read was added, for the Add Feature selector. Creating or editing
tenants is not present and was not needed for mobile permissions.

### KYC

No backend KYC feature exists. The KYC button on the mobile login screen remains
visual-only.

## Live Data Issues Found (Not Modified)

| Issue | Impact |
|---|---|
| All active users have empty `TenantId` | Resolved from Role; no production data change |
| 2 inactive features | Excluded from grants/mobile catalog |
| 6 duplicate aliases | FeatureId is the identity; aliases are display-only |
| 2 orphan mappings to FT0092 | Ignored by joins |
| 29 mappings for missing role RL000009 | Ignored |
| 5 stale user overrides | Strict validation rejects them; no effective impact |
| 1,218 UserAccessControlMapping rows with empty scope | Not used for feature permissions |
| 1 stale UserRoleMapping row | Not used; single RoleId is authoritative |
| Some role names have trailing spaces/mixed case | Use RoleId, never hardcode names |

No production data was cleaned up or migrated. Those are product/data decisions,
not audit changes.

## Deployment / Runtime Status

- The updated backend builds and all 163 tests pass.
- The local backend is running on port 8080 against the Azure database in
  read-only audit mode (Flyway disabled, SSO bootstrap/rotation disabled).
- The public Azure deployment was **not** deployed or changed.
- No commits or pushes were made.
- No production permission rows were written.
- The save/reload proof was performed only against isolated H2 fixtures.

## Risks and Follow-Ups

1. Confirm user-override precedence with the Admin Panel owner because no
   production source for that logic exists in this repository.
2. Decide whether aliases should be unique and whether duplicate live rows
   should be consolidated before enforcing uniqueness.
3. Decide whether multi-role assignment is required for mobile.
4. Add the Role Features screen to the new React Admin UI or keep using the
   operational panel.
5. Add feature-level enforcement to business endpoints only after mapping each
   endpoint to a feature alias and testing Admin regressions.
6. Keep the local backend off production writes or point it at a development
   database before using Admin edit screens.
