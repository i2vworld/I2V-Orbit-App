# GroundOps SSO Integration - Implementation Report

## Scope completed

- Added the SSO control-plane tables to the existing GroundOps Azure SQL database as new
  prefixed tables, with a dedicated `sso_flyway_schema_history`.
- Added a dedicated read-only GroundOps datasource to the same database for employee identity.
- Added `GroundOpsIdentityProvider` and `JdbcGroundOpsIdentityProvider`.
- Added a GroundOps credential-verification adapter that preserves the legacy verification
  mechanism and never copies passwords into SSO tables.
- Added `GroundOpsAuthenticationProvider` before local SSO authentication.
- Added just-in-time SSO user mapping, role synchronization and application access.
- Preserved local SSO administrator login as a fallback for usernames not present in GroundOps.
- Added GroundOps health and connectivity diagnostics.
- Added unit tests and a live Azure SQL Server integration test.
- Added database-connectivity, integration, OIDC and backward-compatibility documentation.

## Azure connectivity status

| Item | Result |
|---|---|
| Server | `groundops.database.windows.net:1433` |
| Database | `farmer-db-for-ground-ops` |
| SQL authentication | Successful |
| TLS/certificate validation | Successful (`encrypt=true`, `trustServerCertificate=false`) |
| DB user | `groundops_friend` (currently `db_owner`; read-only login recommended) |
| Existing employees | 1,224 rows in `dbo.UserDetails`, 893 active, 1,223 distinct usernames |
| Existing password format | Legacy plaintext, no hash prefixes detected |
| Authentication stored procedures | None |
| SSO control-plane tables | 26 additive `sso_*` / `oauth2_*` tables created in `dbo` |
| Flyway isolation | SSO uses `sso_flyway_schema_history`; GroundOps history untouched |
| RIslam / supplied password | Active Head Office employee; login succeeded |
| Existing GroundOps tables changed | None |

## Employee table and verification mechanism

- Employee/user table: `dbo.UserDetails`.
- Username column: `UserName`.
- Password column: `Password`.
- Status column: `IsActive` (`1`, `true`, `yes` treated as active).
- Employee identifier: `_id` (1,224 distinct values).
- Roles: `RoleName` (22 distinct values); `dbo.UserRoleMapping` is effectively unused (1 row).
- Existing GroundOps login source confirms direct plaintext comparison. The SSO adapter uses
  a parameterized SQL equality predicate for plaintext values and does not retrieve the
  password value. BCrypt/Argon2 branches are implemented for future compatibility.
- No password reset was forced. No password was migrated. No existing employee record was
  modified.

## SSO login test results

| Test | Result |
|---|---|
| Existing GroundOps employee login | Passed |
| Invalid password | Rejected |
| Unknown username | Rejected |
| Inactive employee | Rejected |
| GroundOps credential check without SSO | Passed via read-only legacy query |
| SSO authorization code + PKCE | Passed |
| ID token | Issued with `iss`, `sub`, `aud`, `sid`, `roles` and standard profile claims |
| Access token validation | Passed (`/api/v1/auth/me`, `/userinfo`) |
| UserInfo | `200` |
| Second application SSO session reuse | `200`, no password prompt |
| Refresh token rotation | `200` with a new refresh token |
| Refresh token reuse | `400`; token family and session revoked |
| Admin diagnostics API | `200` |
| Admin user API | `200` |
| Azure SQL integration test | `Tests run: 1, Failures: 0, Errors: 0` |
| Unit tests | `Tests run: 9, Failures: 0, Errors: 0` |
| SSO tables created in Azure | 26 tables; existing GroundOps tables 97 -> 97 |
| OIDC flow after Azure migration | `200`; refresh rotation and reuse protection passed |
| RIslam login after Azure migration | `302` to `/`; authenticated home `200` |
| Roles in `/api/v1/auth/me` | Returned (e.g. `GROUNDOPS_HEAD_OFFICE`) |
| GEO in sign-in output | L1–L5 returned when present in GroundOps |
| Roles/GEO in `/userinfo` and ID token | Returned |

## Database changes

### GroundOps Azure SQL

The SSO control-plane tables were added to the same Azure SQL database. The changes are
additive only:

- 26 new tables: `sso_*`, `oauth2_*` and `sso_flyway_schema_history`.
- No existing GroundOps table, row, index or `flyway_schema_history` row was modified.
- GroundOps `dbo.UserDetails` remains the employee source; no employee password was copied.
- The local `SSOIdentityDB` is no longer used by this deployment.

### SSO schema

- `V1__initial_schema.sql`, `V2__seed_rbac_and_groundops.sql`,
  `V3__groundops_identity_alignment.sql` and
  `V4__user_geo_and_external_role.sql` were applied.
- Two SSO-only unique indexes were replaced with non-unique indexes because GroundOps
  contains duplicate mobile numbers and employee codes.
- The SSO administrator username is `sso.admin` to avoid colliding with a GroundOps employee
  username.

## Configuration required in production

```text
DB_URL=jdbc:sqlserver://groundops.database.windows.net:1433;database=farmer-db-for-ground-ops;encrypt=true;trustServerCertificate=false;hostNameInCertificate=*.database.windows.net;loginTimeout=30
DB_USERNAME=<SSO control-plane user>
DB_PASSWORD=<SSO control-plane secret>
FLYWAY_TABLE=sso_flyway_schema_history

GROUNDOPS_ENABLED=true
GROUNDOPS_DB_URL=jdbc:sqlserver://groundops.database.windows.net:1433;database=farmer-db-for-ground-ops;encrypt=true;trustServerCertificate=false;hostNameInCertificate=*.database.windows.net;loginTimeout=30
GROUNDOPS_DB_USERNAME=<read-only GroundOps employee login>
GROUNDOPS_DB_PASSWORD=<secret>

SSO_ISSUER=https://<sso-host>
SSO_SECRETS_MASTER_KEY=<at least 32 characters of entropy>
SSO_BOOTSTRAP_ADMIN_USERNAME=sso.admin
SSO_BOOTSTRAP_ADMIN_PASSWORD=<initial administrator secret>
```

`FLYWAY_TABLE` must remain `sso_flyway_schema_history`; changing it to
`flyway_schema_history` would collide with the existing GroundOps migration history.

## Remaining recommendations

1. Use one database login limited to the SSO tables and one read-only login for the GroundOps
   employee tables; rotate the current `db_owner` password after the split.
2. Treat the legacy plaintext GroundOps password column as a critical remediation item.
3. Clean up the duplicate GroundOps username and duplicate mobile/employee-code data in
   GroundOps.
4. Add an approved GroundOps-to-SSO deactivation synchronization process.
5. Obtain explicit approval before changing the GroundOps frontend to use SSO. The legacy
   GroundOps login remains operational.
6. Treat the new SSO tables in the shared Azure database as part of the backup/restore and
   change-management process.
