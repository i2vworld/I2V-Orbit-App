# GroundOps Backend - Source Code Inventory

Prepared: 2026-12-10
Scope: Original GroundOps backend source fetched from GitHub. No source files were modified.

## 1. Repository and Source Location

| Item | Value |
|---|---|
| Repository URL | https://github.com/i2vworld/AttendanceManagementSystem |
| Clone destination | `D:\i2v\Groundops\backend\AttendanceManagementSystem` |
| Repository visibility | Private |
| Remote name | `origin` |
| Working tree | Clean (verified after clone, fetch and build) |
| Local modifications | None |
| Commits pushed | None |

The repository is a monorepo. It contains the GroundOps backend, an embedded SSO
module, a standalone (non-deployed) identity-service module, a React/Vite frontend,
documentation and tools.

## 2. Git State

| Item | Value |
|---|---|
| Default branch | `main` |
| Checked-out branch | `main` |
| Latest commit (default branch) | `b198798d3ec5231b63bc0dd3c2f459b4643b30e8` |
| Short hash | `b198798` |
| Commit date | 2026-12-09T17:31:06+05:30 |
| Commit author | i2vworld |
| Commit message | Switch typography to Inter and polish login layout |
| Remote last push (GitHub API) | 2026-12-09T12:01:23Z |
| Tags | None |
| Total tracked files | 723 |
| Commit count on `main` | 55 |
| Git LFS files | None |
| Git submodules | None |

### Branches

| Remote branch | Head commit | Commit date | Subject |
|---|---|---|---|
| `origin/main` (default) | `b198798` | 2026-12-09 17:31:06 +05:30 | Switch typography to Inter and polish login layout |
| `origin/vijaya-dev` | `b198798` | 2026-12-09 17:31:06 +05:30 | Switch typography to Inter and polish login layout |
| `origin/rakib-dev` | `93afe27` | 2026-12-01 16:20:50 +05:30 | Add attendance GEO fallback for SSO user profiles |

All branches were fetched. `vijaya-dev` currently points to the same commit as
`main`. `rakib-dev` contains one older divergent commit.

## 3. Repository Modules

| Path | Description |
|---|---|
| `backend/` | Primary GroundOps Spring Boot application (REST API, embedded SSO/OIDC, Flyway) |
| `identity-service/` | Standalone SSO module source. Its README states it is compiled into the backend and must not be started separately. Not the runtime backend. |
| `frontend/` | React 19 + Vite admin/operations UI |
| `docs/` | Database, SSO, deployment and verification documentation |
| `tools/sso-test-client` | SSO test client tooling |
| `azure-pipelines.yml` | CI pipeline definition |
| `README.md` | Workspace-level architecture and run guide |

## 4. Technology Versions

| Item | Value |
|---|---|
| Backend Java version | 25 (`backend/pom.xml` -> `java.version=25`) |
| Backend Spring Boot | 3.5.16 (`spring-boot-starter-parent`) |
| Backend build tool | Maven Wrapper, Maven 3.10.0 (`backend/mvnw.cmd`, `.mvn/wrapper`) |
| Backend artifact | `com.attendance:attendance-management-backend:1.0.0` |
| Standalone identity-service Java | 21 |
| Standalone identity-service Spring Boot | 3.5.16 |
| Frontend | React 19 + Vite (per README and `frontend/package.json`) |
| Database | Microsoft SQL Server / Azure SQL via `mssql-jdbc 13.6.1.jre11` |
| OpenAPI | `springdoc-openapi-starter-webmvc-ui 2.8.17` |
| JWT (GroundOps workspace API) | Custom HS256 implementation |
| JWT (embedded SSO/OIDC) | RS256 via Spring Authorization Server |

Installed system Java on this machine was 21. The build was verified with a
temporary JDK 25.0.1 installation because the backend POM requires Java 25.

## 5. Backend Package Structure

Base package: `com.attendance.management` and `com.organization.sso`
(component scan covers both).

Main source files: 316 Java files. Test source files: 31 Java files.

### Main packages (`backend/src/main/java`)

| Package | Files |
|---|---|
| `com.attendance.management` | 1 |
| `com.attendance.management.config` | 3 |
| `com.attendance.management.controller` | 15 |
| `com.attendance.management.dto` | 44 |
| `com.attendance.management.entity` | 15 |
| `com.attendance.management.exception` | 4 |
| `com.attendance.management.repository` | 19 |
| `com.attendance.management.repository.projection` | 8 |
| `com.attendance.management.repository.specification` | 3 |
| `com.attendance.management.security` | 7 |
| `com.attendance.management.service` | 22 |
| `com.organization.sso.applications` | 14 |
| `com.organization.sso.applications.dto` | 6 |
| `com.organization.sso.audit` | 9 |
| `com.organization.sso.authentication` | 2 |
| `com.organization.sso.authentication.dto` | 4 |
| `com.organization.sso.authentication.groundops` | 7 |
| `com.organization.sso.common` | 7 |
| `com.organization.sso.common.persistence` | 1 |
| `com.organization.sso.config` | 8 |
| `com.organization.sso.exceptions` | 6 |
| `com.organization.sso.mfa` | 9 |
| `com.organization.sso.mfa.dto` | 3 |
| `com.organization.sso.migration` | 9 |
| `com.organization.sso.password` | 7 |
| `com.organization.sso.roles` | 15 |
| `com.organization.sso.roles.dto` | 6 |
| `com.organization.sso.security` | 26 |
| `com.organization.sso.sessions` | 8 |
| `com.organization.sso.tokens` | 16 |
| `com.organization.sso.users` | 7 |
| `com.organization.sso.users.dto` | 5 |

### Test packages (`backend/src/test/java`)

| Package | Files |
|---|---|
| `com.attendance.management.controller` | 10 |
| `com.attendance.management.repository` | 4 |
| `com.attendance.management.security` | 4 |
| `com.attendance.management.service` | 11 |
| `com.organization.sso.security` | 1 |
| `com.organization.sso.sessions` | 1 |

## 6. Main Application Class

`com.attendance.management.AttendanceManagementApplication`

- `@SpringBootApplication(scanBasePackages = {"com.attendance.management", "com.organization.sso"})`
- `@EnableConfigurationProperties(SsoProperties.class)`
- `@EnableScheduling`
- `@EnableAsync`

## 7. Available API Controllers

### GroundOps controllers

| Controller | Base path | Endpoints (GET/POST/PUT/DELETE) |
|---|---|---|
| `ActivityController` | `/api/activities` | 4/0/0/0 |
| `AdminCatalogController` | `/api/admin` | 9/0/0/0 |
| `AdminWriteController` | `/api/admin` | 0/8/9/0 |
| `AttendanceController` | `/api/attendance` | 6/0/0/0 |
| `AttendanceUserRoleController` | `/api/attendance/user-roles` | 1/0/0/0 |
| `AuthController` | `/api/auth` | 0/1/0/0 |
| `CorrectionController` | `/api/attendance/corrections` | 1/0/0/0 |
| `DemoController` | `/api/demos` | 1/0/0/0 |
| `EmployeeStatsController` | `/api/attendance` | 1/0/0/0 |
| `ExpenseController` | `/api/expenses` | 7/0/0/0 |
| `LeaveController` | `/api/attendance/leaves` | 1/0/0/0 |
| `NightHaltController` | `/api/attendance/night-halt` | 1/0/0/0 |
| `SsoLoginController` | `/api/auth/sso` | 0/1/0/0 |
| `UserDirectoryController` | `/api/attendance` | 1/0/0/0 |
| `SpaForwardController` | SPA route forwarding | page routes |

### Embedded SSO controllers

| Controller | Base path |
|---|---|
| `AuthApiController` | `/api/v1/auth` |
| `MfaApiController` | `/api/v1/auth/mfa` |
| `AdminUserController` | `/api/v1/users` |
| `AdminRoleController` | `/api/v1` |
| `AdminApplicationController` | `/api/v1/applications` |
| `AdminSessionController` | `/api/v1/admin` |
| `AdminAuditController` | `/api/v1` |
| `AdminPolicyController` | `/api/v1/admin/security-policies` |
| `AdminSigningKeyController` | `/api/v1/admin/signing-keys` |
| `AdminMigrationController` | `/api/v1/admin/migrations/groundops` |
| `GroundOpsDiagnosticsController` | `/api/v1/admin/integrations/groundops` |
| `PageController` | SSO HTML pages (`/sso/**`, reset password) |
| `MfaPageController` | MFA HTML pages (`/mfa`, `/mfa/setup`) |

## 8. Authentication Architecture

There are two authentication planes in the backend.

### 8.1 GroundOps workspace JWT

- `POST /api/auth/login` validates an active `Admin`/`Administrator` account against
  `dbo.UserDetails` through `AuthenticationService`.
- The legacy `Password` column is compared byte-for-byte with the supplied value.
  The code does not hash, migrate or rewrite the stored password.
- `JwtService` issues a custom HS256 JWT with claims `sub`, `uid`, `role`, `iat`
  and `exp`.
- Default token lifetime: 14,400,000 ms (4 hours), configurable with
  `AUTH_JWT_TTL_MS`.
- Signing secret: `AUTH_JWT_SECRET`, minimum 32 characters, supplied via
  environment/local `.env`. If enforcement is enabled and the secret is missing,
  protected calls and login return HTTP 503.
- Enforcement: `AUTH_JWT_ENFORCE=true` by default.
- `BearerTokenInterceptor` protects `/api/**` except `/api/v1/**`, login,
  SSO exchange and CORS preflight.
- `/api/admin/**` additionally requires the Admin role.
- CORS origins are restricted by `CORS_ALLOWED_ORIGINS`.

### 8.2 Embedded SSO / OpenID Connect

- Spring Boot OAuth2 Authorization Server and Resource Server are embedded in the
  same backend and port, using the same datasource.
- Three Spring Security filter chains (`com.organization.sso.config.SecurityConfig`):
  1. Authorization Server/OIDC endpoints.
  2. `/api/v1/**` stateless JWT resource server.
  3. Session-based web/form login, static assets, Swagger and actuator health.
- SSO sign-in page: `/sso/login`.
- Discovery: `/.well-known/openid-configuration`.
- Protocol endpoints: `/oauth2/**`, `/userinfo`, `/connect/**`.
- Browser authorization-code flow returns an SSO identity; the frontend exchanges
  it at `POST /api/auth/sso/exchange`, which returns the existing GroundOps JWT.
- RS256 signing keys are managed in the SSO control plane
  (`app.security.signing.algorithm=RS256`) with key metadata, rotation support and
  revocation services.
- SSO security includes MFA/TOTP, recovery codes, session idle/absolute timeouts,
  rate limiting, account lockout, password policy, password reset, audit logging,
  refresh-token reuse detection and back-channel logout.
- SSO credentials use a `DelegatingPasswordEncoder` with Argon2 as default and
  BCrypt (strength 12) as the fallback matcher.

## 9. Role and Permission Architecture

### 9.1 GroundOps workspace roles

- `WorkspaceRole`: `ADMIN`, `OPERATIONS_MANAGER`, `SUPERVISOR`, `EMPLOYEE`.
- `WorkspaceAccessService` resolves role and reporting scope from
  `dbo.UserDetails` (`RoleName`, `SupervisorId`, `ReportManager1/2`,
  `TerritoryName`).
- Admin aliases recognized: `admin`, `administrator`, `super_admin`,
  `groundops_admin`, `groundops_administrator`.
- Managers see their hierarchy descendants. Field officers with no explicit
  manager may fall back to the single active supervisor in the same territory.
- `WorkspaceScopeFilter` applies a Hibernate filter (`workspaceReadScope`) so
  non-admin users only read records for visible employees.
- Admin endpoints are restricted centrally in `BearerTokenInterceptor`.

### 9.2 SSO RBAC

- Tables/entities: `sso_roles`, `sso_permissions`, `sso_role_permissions`,
  `sso_user_roles`, `sso_user_application_access`.
- `RoleType`: `GLOBAL` or `APPLICATION`.
- Authorities: role codes become `ROLE_<code>`; permission codes are added as
  raw authorities.
- Application access modes support `ALL_EMPLOYEES` and `SELECTED_EMPLOYEES`.
- GroundOps SSO configuration uses the `GROUNDOPS_` role prefix and
  `GROUNDOPS_EMPLOYEE` default role.

## 10. Attendance Implementation Overview

- The attendance table `dbo.Attendence` is mapped by the immutable JPA entity
  `AttendanceRecord`. It is a flattened legacy export with no database primary
  key or indexes, all columns nullable `nvarchar(max)`, and dates/times stored
  as ISO-8601 text. `_id` is used as the JPA identifier.
- Attendance data is read-only. No insert/update/delete code exists for the
  legacy attendance table.
- Hierarchy dimensions:
  - L2 = unit
  - L3 = squad
  - L4 = territory
- Read APIs:
  - `GET /api/attendance/meta`
  - `GET /api/attendance/units`
  - `GET /api/attendance/squads`
  - `GET /api/attendance/territories`
  - `GET /api/attendance/records`
  - `GET /api/attendance/summary`
  - `GET /api/attendance/employee-stats`
  - `GET /api/attendance/users`
  - `GET /api/attendance/user-roles`
  - `GET /api/attendance/corrections`
  - `GET /api/attendance/leaves`
  - `GET /api/attendance/night-halt`
- Filtering supports hierarchy IDs, free-text search, status, date range and
  pagination; page size is capped at 200.
- `AttendanceStatusClassifier` groups legacy status text into present/absent
  categories for summaries.
- `SnapshotCache` caches expensive latest-day/legacy-heap reads, persists them
  under `.snapshots`, defaults to a 5-minute TTL and a 2-hour background refresh.
- Related read services: `CorrectionService`, `LeaveService`, `NightHaltService`,
  `EmployeeStatsService`, `UserDirectoryService`, `AttendanceUserRoleService`.
- `AdminWriteService`/`AdminWriteController` maintain existing admin user and
  catalog tables (users, roles, products, geo, lookups, modules, features).
  No schema changes are performed.
- User-change HR notification is asynchronous, disabled by default
  (`USER_CHANGE_EMAIL_ENABLED=false`), and never includes a password.

## 11. Database Configuration Overview

| Item | Value |
|---|---|
| Database | Microsoft SQL Server / Azure SQL |
| Driver | `com.microsoft.sqlserver:mssql-jdbc:13.6.1.jre11` |
| Connection pool | HikariCP, max 10, minimum idle 0 |
| Default URL | `jdbc:sqlserver://localhost:1433;databaseName=AttendanceManagementDB;integratedSecurity=true;...` |
| URL/user/password overrides | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` |
| Local auth | Windows integrated authentication with native DLL in `backend/native/x64` |
| Azure auth | `azure-identity` dependency and runtime configuration |
| JPA DDL mode | `validate` (never create/create-drop/update) |
| Open Session in View | Disabled |
| Naming strategy | `PhysicalNamingStrategyStandardImpl` (preserves legacy names) |
| Default schema | `dbo` |
| Time zone | `Asia/Kolkata` |
| Flyway enabled | `FLYWAY_ENABLED=true` by default |
| Flyway location | `classpath:db/sso-migration` |
| Flyway history table | `sso_flyway_schema_history` (separate from legacy GroundOps history) |
| Flyway baseline | `baseline-on-migrate=true`, baseline version 0 |

### Flyway migrations present

| File | Purpose |
|---|---|
| `V1__initial_schema.sql` | SSO/OAuth2 control-plane schema |
| `V2__seed_rbac_and_groundops.sql` | RBAC seed and GroundOps client |
| `V3__groundops_identity_alignment.sql` | GroundOps identity alignment |
| `V4__user_geo_and_external_role.sql` | User geo and external role |
| `V5__application_access_mode.sql` | Application access modes |
| `V6__groundops_all_employees.sql` | All-employees access mode |

The migrations only own `sso_*` / `oauth2_*` control-plane tables and their
separate Flyway history. GroundOps business tables are not migrated or altered.

No credentials are committed. Real values belong in `backend/.env` (gitignored),
environment variables or Azure App Settings.

## 12. API Documentation / Swagger

- Library: `springdoc-openapi-starter-webmvc-ui 2.8.17`.
- Swagger UI: `/swagger-ui/index.html`.
- OpenAPI JSON: `/v3/api-docs`.
- GroundOps group: `/v3/api-docs/groundops` (all `/api/**` except `/api/v1/**`).
- SSO group: `/v3/api-docs/sso` (configured by `SsoOpenApiConfig`).
- Security scheme: HTTP Bearer JWT.
- Swagger UI and API docs paths are permitted in the web security chain.

## 13. Build Verification

| Item | Result |
|---|---|
| Build command | `.\mvnw.cmd -B -DskipTests compile` (run in `backend/`) |
| Java used | JDK 25.0.1 (temporary install for verification) |
| Maven used | 3.10.0 via Maven Wrapper |
| Compilation | 316 main source files, `release 25` |
| Result | BUILD SUCCESS |
| Duration | 38.245 seconds |
| Tests | Skipped (`-DskipTests`) |
| Database migrations | Not executed (compile only; application not started) |
| Database connection | Not attempted |
| Deployment | Not performed |
| Working tree after build | Clean (`backend/target/` is gitignored) |

Warnings observed (non-fatal):

- Deprecated/removal-marked Spring Data and Spring Security APIs in
  `AdminAuditController` and `MfaEnforcementFilter`.
- Deprecated API usage noted in `ExpenseOperationsService`.
- One HTTP 401 warning while Maven probed Flyway community metadata from GitHub
  Packages; it did not block dependency resolution or the build.

Environment note: the machine's default `JAVA_HOME` is `C:\Java\jdk-21.0.12.1`.
A Java 25 JDK must be selected (`JAVA_HOME`) to build this backend.

## 14. Source Completeness

| Item | Value |
|---|---|
| Tracked files in HEAD | 723 |
| Files present after clone | 723 |
| Backend Java files | 347 (316 main + 31 test) |
| identity-service Java files | 177 |
| Frontend `src` files | 90 (66 `.jsx`, 14 `.js`, 10 `.css`) |
| Documentation files (`docs/`) | 39 |
| Tools files | 2 |
| Missing source files | None |
| Inaccessible source files | None |
| Truncated/LFS pointers | None |
| Submodules | None |

## 15. Final Status Summary

- GitHub authentication: verified as the locally stored Git Credential Manager
  identity `i2vworld`. The repository is private.
- GitHub CLI (`gh`) is not installed. A stale Git credential-helper entry points
  to a missing temporary `gh.exe`; it produced non-fatal warnings but did not
  block authentication or clone. This was not modified.
- Clone: successful.
- Destination: `D:\i2v\Groundops\backend\AttendanceManagementSystem`.
- Branch: `main` (default), tracking `origin/main`.
- Latest commit: `b198798d3ec5231b63bc0dd3c2f459b4643b30e8`.
- Commit date: 2026-12-09T17:31:06+05:30.
- Source files: 723 tracked files; 347 backend Java files; 524 Java files across
  the repository (backend + identity-service).
- Technology: Java 25, Spring Boot 3.5.16, Maven Wrapper 3.10.0, SQL Server/Azure
  SQL, Spring Authorization Server (embedded SSO), springdoc 2.8.17.
- Build: BUILD SUCCESS (`compile`, tests skipped, no migrations or database
  access).
- Original source: unmodified, no commits, no pushes, no deployment.
