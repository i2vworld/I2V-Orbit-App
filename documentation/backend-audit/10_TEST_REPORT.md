# 10 - Test Report

## Scope

Verification covered:

- existing Admin/login regression
- feature/module/role catalog reads
- tenant-aware feature/module/role writes (isolated H2)
- role-feature matrix read
- role-feature save/reload transaction (isolated H2)
- effective permission resolution
- user override handling
- inactive feature handling
- inactive user/role handling
- unauthorized access
- live read-only Azure SQL integration

No production permission row was written or changed.

## Environment

| Item | Value |
|---|---|
| Backend | `D:\i2v\Groundops\backend\AttendanceManagementSystem\backend` |
| Java under test | JDK 25.0.1 |
| Build | Maven Wrapper 3.10.0 |
| Live backend | Local Spring Boot on port 8080 |
| Live database | Existing Azure SQL `farmer-db-for-ground-ops` |
| Unit/slice database | H2, in-memory, `rbac-test-schema.sql` |
| Local backend safeguards | Flyway disabled, SSO bootstrap/rotation disabled, scheduling setting disabled |
| Deployment/push | None |

## Build

Command:

```powershell
.\mvnw.cmd -B test
```

Result:

```text
Tests run: 163, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

Compilation is part of the test run. The backend was then restarted locally and
reported `Started AttendanceManagementApplication` with Tomcat on port 8080 and
`GET /actuator/health` returned HTTP 200.

## Automated Tests Added

### `RbacServiceTest` (9 tests, H2)

File:
`backend/src/test/java/com/attendance/management/service/RbacServiceTest.java`

Cases:

1. Role permission matrix reflects stored mappings and inactive features.
2. Effective permissions apply valid user overrides and ignore stale rows.
3. Mobile catalog uses active features only and marks effective grants.
4. Save role permissions is transactional and reloads the new grants.
5. Module-scoped save only replaces that module.
6. Inactive or unknown features cannot be granted.
7. Inactive role and missing role are handled.
8. Inactive users cannot use mobile permissions; Admin audit can inspect them.
9. Inactive role produces no effective permissions.

Assertions include:

- Field Officer fixture: 1 granted of 4 total / 3 active (controlled fixture, not
  the production role).
- inactive feature with an active mapping is excluded.
- valid user revoke + valid user grant + stale invalid override.
- save/reload counts and mapping rows.
- no duplicate inserted row.
- inactive/unknown feature rejection before writes.
- tenant fallback from role when the user tenant is blank.

### `AdminWriteTenantTest` (3 tests, H2)

File:
`backend/src/test/java/com/attendance/management/service/AdminWriteTenantTest.java`

Cases:

1. Creating a feature writes the module tenant.
2. Creating a module uses the single active tenant.
3. Creating a role uses the single active tenant.

### `MobileRbacControllerTest` (2 tests)

File:
`backend/src/test/java/com/attendance/management/controller/MobileRbacControllerTest.java`

Cases:

1. `/api/mobile/permissions` returns the authenticated user's effective features.
2. `/api/mobile/features` supports search/module filters.

### `AdminRbacControllerTest` (4 tests)

File:
`backend/src/test/java/com/attendance/management/controller/AdminRbacControllerTest.java`

Cases:

1. `/api/admin/tenants` returns tenant options.
2. `/api/admin/roles/{roleId}/features` returns role counts/modules.
3. `PUT /api/admin/roles/{roleId}/features` delegates selected feature IDs.
4. `/api/admin/users/{username}/features` exposes the audit view.

### Existing tests

All 145 pre-existing tests still pass, including Admin catalog/write, login,
Bearer interceptor, attendance, repository and SSO application tests.

## Isolated H2 Schema

File:
`backend/src/test/resources/rbac-test-schema.sql`

Creates only test tables for:

- Tenants
- Role
- Module
- Feature
- RoleFeatureMapping
- UserFeatureMapping
- UserDetails

The H2 URL uses `MODE=MSSQLServer;NON_KEYWORDS=ROLE,DATE`. The schema is isolated
from production and does not affect the running Azure database. No production
schema or data is touched.

## Live Read-Only Verification

The local backend was pointed at the existing Azure SQL database and the audit
ran only GET/login operations.

### Authentication

- `POST /api/auth/mobile/login` succeeded for a real active Head Office account.
- `/api/auth/me` returned the same identity, role, roleId, active status and
  superUser flag.
- The same token received **403** on `/api/admin/tenants`.
- `/api/mobile/permissions` and `/api/admin/tenants` without a token returned
  **401**.
- A local test-only Admin JWT was generated from the local development signing
  key for Admin GET verification. It was used only for GET requests and was not
  stored or printed.

### Mobile RBAC

Live Head Office result:

```text
role           Head Office
roleId         RL000020
tenant         TE000001 / DIBBLE TECH PVT LTD
granted        23
active features 96
modules        13
overrides      0
```

Module catalog (granted/total/active):

| Module | Granted | Total | Active |
|---|---:|---:|---:|
| Mobile | 6 | 34 | 34 |
| Attendance | 0 | 2 | 2 |
| Home | 1 | 1 | 1 |
| Dealers | 0 | 1 | 1 |
| Orders | 0 | 1 | 1 |
| Growers | 0 | 4 | 4 |
| Maps | 1 | 1 | 1 |
| FieldForce | 2 | 29 | 27 |
| Admin | 11 | 19 | 19 |
| General activities | 2 | 3 | 3 |
| ANALYTICS | 0 | 1 | 1 |
| HOSUPPLIES | 0 | 1 | 1 |
| INTELLIGENCE | 0 | 1 | 1 |

Search verification: `GET /api/mobile/features?search=attend&moduleId=MO0001`
returned 6 attendance-family features, correctly marking the three granted
features and the three not granted features.

### Admin RBAC (read-only)

| Check | Result |
|---|---|
| `GET /api/admin/tenants` | 200, 2 tenants |
| `GET /api/admin/roles/RL000002/features` | 200, Field Officer, 20 granted / 98 total / 96 active |
| Field Officer Mobile module | 19 granted / 34 total / 34 active |
| Field Officer Maps module | 1 / 1 / 1 |
| `GET /api/admin/users/{HeadOffice}/features` | 200, roleGranted=23, effective=23, overrides=0 |
| `GET /api/admin/features?search=attend&tenantId=TE000001` | 200, 8 results, tenant fields present |
| `GET /api/admin/modules?tenantId=TE000001` | 200, 13 modules |

No PUT/Admin write endpoint was called against production.

## Production Data Unchanged

Read-only queries after the live verification:

| Table | Count |
|---|---:|
| `dbo.Role` | 25 |
| `dbo.Module` | 13 |
| `dbo.Feature` | 98 |
| active features | 96 |
| `dbo.RoleFeatureMapping` | 1,215 |
| active role mappings | 603 |
| `dbo.UserFeatureMapping` | 5 |
| `dbo.UserAccessControlMapping` | 1,218 |
| `dbo.UserDetails` | 1,223 |

These match the pre-audit counts. No production permission save occurred.

## Existing Admin Regression

- Existing Admin login contract tests pass.
- Existing Admin catalog/write controller tests pass.
- Existing Bearer Admin-path tests pass.
- The live non-Admin Head Office token correctly receives 403 on Admin APIs.
- Existing feature/module/role writes remain available to Admin callers and now
  persist tenant context.

## Test Limitations

1. User-override precedence could not be confirmed from production source. It is
   implemented conservatively and covered by H2 tests; the live override table
   has no valid rows.
2. The production Admin role-feature save was deliberately not executed. It was
   exercised only in H2, including save/reload and rejection paths.
3. The Admin GET verification used a local test Admin JWT because no production
   Admin password was available. No real Admin user was created or modified.
4. The mobile RBAC UI screens were not built; all backend contracts were tested.
5. The local backend is connected to the shared Azure database. It must not be
   left running for production Admin writes; use a development database for
   further write testing.
6. No deployment, commit, push or database migration was performed.

## Final Status

- Backend buildable: yes.
- Full test suite: 163/163.
- Local backend restarted and healthy.
- Mobile and Admin RBAC read APIs verified live.
- Role-permission save verified in isolation only.
- Production RBAC data unchanged.
- Documentation complete under `D:\i2v\Groundops\documentation\backend-audit`.
