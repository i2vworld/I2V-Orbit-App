# 01 - Project Architecture

## Source Control

| Item | Value |
|---|---|
| Repository | `https://github.com/i2vworld/AttendanceManagementSystem` |
| Default branch | `main` |
| Latest fetched commit | `b198798d3ec5231b63bc0dd3c2f459b4643b30e8` |
| Commit date | 2026-12-09T17:31:06+05:30 |
| Local repo root | `D:\i2v\Groundops\backend\AttendanceManagementSystem` |
| Fetch result | `origin/main` equals local `HEAD`; no upstream changes to merge |
| Local work | Preserved. Existing authentication changes and this audit remain uncommitted. |

The four Admin Panel reference screenshots are in
`D:\i2v\Groundops\documentation\screenshots`:

- `user management features.png`
- `usermanagement features.png`
- `Role features.png`
- `rolefeatures.png`

## Workspace Layout

```text
D:\i2v\Groundops
  backend\AttendanceManagementSystem        GroundOps monorepo
    backend\                                Spring Boot API (the audited backend)
    frontend\                               React/Vite Admin and operations UI
    identity-service\                       Embedded SSO source; not a separate deployment
    docs\                                   Existing backend documentation
    azure-pipelines.yml
  mobile\groundops-mobile\                  New Expo app (not part of this audit)
  documentation\backend-audit\              This audit
```

## Backend Technology

| Item | Value |
|---|---|
| Language | Java 25 |
| Framework | Spring Boot 3.5.16 |
| Build | Maven Wrapper 3.10.0 (`backend/mvnw.cmd`) |
| API | Spring MVC REST controllers |
| Persistence | Spring Data JPA + `JdbcTemplate` for legacy flattened tables |
| Database | Azure SQL `farmer-db-for-ground-ops` |
| Authentication | Custom HS256 GroundOps JWT + embedded Spring Authorization Server (SSO/OIDC) |
| API docs | springdoc-openapi 2.8.17 |
| Migrations | Flyway for `sso_*` / `oauth2_*` only; business tables are validated, not migrated |

## Runtime Architecture

```text
Expo / React / Swagger
        |
        v
Spring Boot backend :8080
  |-- GroundOps API plane
  |     /api/auth/**, /api/attendance/**, /api/admin/**,
  |     /api/mobile/**
  |     Custom BearerTokenInterceptor + legacy JWT
  |
  |-- Embedded SSO/OIDC control plane
  |     /api/v1/**, /oauth2/**, /.well-known/**, /sso/**
  |
  +-- Primary Hikari datasource
        dbo.UserDetails, dbo.Attendence, dbo.Role, dbo.Feature,
        dbo.Module, dbo.RoleFeatureMapping, dbo.UserFeatureMapping,
        dbo.UserAccessControlMapping, SSO tables
```

## Backend Packages

| Package | Responsibility |
|---|---|
| `com.attendance.management.controller` | GroundOps REST APIs, Admin APIs, mobile RBAC APIs |
| `com.attendance.management.service` | Attendance, Admin catalog/write, authentication, new `RbacService` |
| `com.attendance.management.repository` | JPA repositories for legacy read models |
| `com.attendance.management.entity` | Read-only JPA mappings for legacy tables |
| `com.attendance.management.dto` | API and catalog DTO records |
| `com.attendance.management.security` | Legacy JWT, Bearer interceptor, workspace scope |
| `com.organization.sso.*` | Embedded SSO/OIDC, separate SSO RBAC |

## RBAC Architecture Decision

The operational Admin Panel RBAC is stored in the flattened legacy tables
`dbo.Role`, `dbo.Feature`, `dbo.Module`, `dbo.RoleFeatureMapping` and
`dbo.UserFeatureMapping`. The existing Spring Boot backend exposed catalog CRUD
but no role-feature/permission APIs and no tenant-aware feature writes.

This audit added a database-backed RBAC layer that:

- Uses the existing tables and does not add or migrate any business table.
- Reuses the existing login/JWT and Admin-path authorization.
- Adds read APIs for the mobile app:
  - effective permissions
  - active feature/module catalog
- Adds Admin read/save APIs for:
  - tenants
  - role features/permission matrix
  - user permission audit
- Makes feature/module/role creation tenant-aware so new records remain visible
  to the existing RBAC queries.

No second RBAC system, no new database and no new schema were introduced.

## New and Modified Source Files

New:

- `backend/src/main/java/com/attendance/management/service/RbacService.java`
- `backend/src/main/java/com/attendance/management/controller/MobileRbacController.java`
- `backend/src/main/java/com/attendance/management/controller/AdminRbacController.java`
- `backend/src/main/java/com/attendance/management/dto/RbacFeatureDto.java`
- `backend/src/main/java/com/attendance/management/dto/RbacModuleDto.java`
- `backend/src/main/java/com/attendance/management/dto/RbacUserOverrideDto.java`
- `backend/src/main/java/com/attendance/management/dto/RolePermissionsDto.java`
- `backend/src/main/java/com/attendance/management/dto/EffectivePermissionsDto.java`
- `backend/src/main/java/com/attendance/management/dto/MobileFeatureCatalogDto.java`
- `backend/src/main/java/com/attendance/management/dto/UserPermissionsAuditDto.java`
- `backend/src/main/java/com/attendance/management/dto/RolePermissionSaveRequest.java`
- `backend/src/main/java/com/attendance/management/dto/TenantDto.java`
- `backend/src/main/java/com/attendance/management/exception/ResourceNotFoundException.java`

Modified:

- `backend/src/main/java/com/attendance/management/service/AdminCatalogService.java`
- `backend/src/main/java/com/attendance/management/service/AdminWriteService.java`
- `backend/src/main/java/com/attendance/management/service/AuthenticationService.java`
- `backend/src/main/java/com/attendance/management/controller/AdminCatalogController.java`
- `backend/src/main/java/com/attendance/management/controller/AuthController.java` (prior task)
- `backend/src/main/java/com/attendance/management/security/BearerTokenInterceptor.java` (prior task)
- `backend/src/main/java/com/attendance/management/entity/AppModule.java`
- `backend/src/main/java/com/attendance/management/entity/AppRole.java`
- `backend/src/main/java/com/attendance/management/entity/Feature.java`
- `backend/src/main/java/com/attendance/management/dto/CatalogRowDto.java`
- `backend/src/main/java/com/attendance/management/dto/RoleDto.java`
- `backend/src/main/java/com/attendance/management/dto/UserProfileDto.java`
- `backend/src/main/java/com/attendance/management/exception/ApiExceptionHandler.java`

New tests:

- `backend/src/test/java/com/attendance/management/service/RbacServiceTest.java`
- `backend/src/test/java/com/attendance/management/service/AdminWriteTenantTest.java`
- `backend/src/test/java/com/attendance/management/controller/MobileRbacControllerTest.java`
- `backend/src/test/java/com/attendance/management/controller/AdminRbacControllerTest.java`
- `backend/src/test/resources/rbac-test-schema.sql`

## Local Runtime

The local backend is running at `http://localhost:8080` (LAN
`http://192.168.1.23:8080`) using the gitignored `backend/.env` for the Azure
SQL connection. Local configuration keeps:

- `FLYWAY_ENABLED=false`
- SSO bootstrap disabled
- signing-key auto-rotation disabled

The production database was used read-only for the audit. The transactional
permission-save behavior was tested only against isolated H2 fixtures.

No credentials are recorded in this document.

## Security Boundaries

- `/api/admin/**` is Admin-only through the existing Bearer interceptor.
- `/api/mobile/**` requires a valid GroundOps token and returns only the
  authenticated user's own effective permissions/catalog.
- The mobile app never connects to Azure SQL.
- No password or password hash is exposed by the new APIs.
- The embedded SSO plane remains separate from the operational feature RBAC.
