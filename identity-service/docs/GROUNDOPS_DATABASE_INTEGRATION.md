# GroundOps Employee Identity Integration

## Design

GroundOps remains the source of truth for employee identity and credentials. The SSO service
does not copy, migrate or reset GroundOps passwords.

Two datasources are configured against the same Azure SQL database:

| Datasource | Database | Access | Purpose |
|---|---|---|---|
| Primary (`spring.datasource`) | `farmer-db-for-ground-ops` | Read/write, Flyway with `sso_flyway_schema_history` | New `sso_*` / `oauth2_*` tables for OAuth clients, authorization state, SSO sessions, roles, permissions, audit, MFA and signing keys |
| GroundOps (`app.groundops`) | `farmer-db-for-ground-ops` | Read-only, no Flyway | Employee lookup and legacy password verification from `dbo.UserDetails` |

The SSO tables are additive and prefixed. Existing GroundOps tables, records, indexes and the
GroundOps `flyway_schema_history` are untouched. The local `SSOIdentityDB` from the earlier
implementation is no longer used by the Azure deployment.

## Authentication flow

1. GroundOps redirects the employee to `/oauth2/authorize`.
2. The SSO login page collects the existing GroundOps username and password.
3. `GroundOpsAuthenticationProvider` runs before local SSO authentication:
   - `JdbcGroundOpsIdentityProvider.findByUsername` reads only profile/status/role metadata.
   - Active duplicate usernames are preferred deterministically.
   - `verifyPassword` performs a parameterized SQL equality check for plaintext values; it
     does not select the password value. If a BCrypt or Argon2 prefix is ever detected, the
     corresponding hash verifier is used instead.
   - Inactive, non-standard status, or locally locked accounts are rejected.
   - The employee is provisioned/mapped to a local `sso_users` row with no local password.
   - GroundOps `RoleName` is mapped to a `GROUNDOPS_*` application role and application access.
4. The existing SSO session, MFA, OIDC authorization code and token lifecycle continue.
5. If the username is not present in GroundOps, the adapter falls back to a local SSO account
   (used for the bootstrap/SSO administrator only).

## Local identity mapping

`GroundOpsUserProvisioningService` creates or updates:

- `sso_users` — profile mirror, status, external identifier, GroundOps role and L1–L5 GEO
  hierarchy (IDs and names), no GroundOps password. If the employee-master GEO fields are
  blank, the latest `dbo.Attendence` hierarchy for the employee is used as a read-only
  fallback.
- `sso_user_credentials` — no password hash; `password_algorithm = EXTERNAL_GROUNDOPS`.
- `sso_external_identity_mapping` — provider `GROUNDOPS`, external `_id`, username and GroundOps
  employee code.
- `sso_user_roles` / `sso_roles` — application roles derived from GroundOps `RoleName`.
- `sso_user_application_access` — access to the registered `GROUNDOPS` application.

The mapping is created only after the GroundOps password has been verified. A local account
with the same username is linked, but its local password is never overwritten.

## SSO administrator username collision

GroundOps contains an employee named `admin`. The initial SSO administrator is therefore named
`sso.admin` in the Azure SSO tables to avoid a credential-source collision. Use
`SSO_BOOTSTRAP_ADMIN_USERNAME=sso.admin` for future installs. A local SSO administrator
username must not be the same as a GroundOps employee username because GroundOps takes
precedence for that name.

## Role mapping

Examples:

| GroundOps `RoleName` | SSO application role |
|---|---|
| `Field Officer` | `GROUNDOPS_FIELD_OFFICER` |
| `Supervisor` | `GROUNDOPS_SUPERVISOR` |
| `CORN PROJECT OFFICER` | `GROUNDOPS_CORN_PROJECT_OFFICER` |
| blank | `GROUNDOPS_EMPLOYEE` |

Roles are reconciled on each successful employee login: GroundOps application roles that no
longer apply are removed, current roles are added, and application access is granted. Global
SSO administrator roles and non-GroundOps application roles are not touched.

## Status and lock handling

- GroundOps `IsActive` values `1`, `true` and `yes` are active.
- `0`, `string` and any other value are inactive.
- An inactive GroundOps employee is rejected before password verification.
- A locally `LOCKED`/`SUSPENDED` SSO account remains locked/suspended even if GroundOps is
  active. This preserves SSO administrative control.
- Failed GroundOps logins increment the local credential counter and use the same temporary
  lockout policy; IP rate limiting also applies.

## Configuration

```properties
spring.datasource.url=${DB_URL:jdbc:sqlserver://groundops.database.windows.net:1433;database=farmer-db-for-ground-ops;encrypt=true;trustServerCertificate=false;hostNameInCertificate=*.database.windows.net;loginTimeout=30}
spring.flyway.table=${FLYWAY_TABLE:sso_flyway_schema_history}

app.groundops.enabled=${GROUNDOPS_ENABLED:true}
app.groundops.url=${GROUNDOPS_DB_URL:jdbc:sqlserver://groundops.database.windows.net:1433;database=farmer-db-for-ground-ops;encrypt=true;trustServerCertificate=false;loginTimeout=30;applicationName=SSO-Identity-Service}
app.groundops.username=${GROUNDOPS_DB_USERNAME:}
app.groundops.password=${GROUNDOPS_DB_PASSWORD:}
app.groundops.employee-table=dbo.UserDetails
app.groundops.role-prefix=GROUNDOPS_
app.groundops.default-role=GROUNDOPS_EMPLOYEE
```

`spring.flyway.table` is intentionally separate from the existing GroundOps
`flyway_schema_history`. Do not change it to `flyway_schema_history` on this database.

The GroundOps pool is created only when `GROUNDOPS_ENABLED=true` and both the URL and username
are non-blank. It uses Hikari `readOnly=true`, a maximum of 3 connections, a 15-second
connection timeout and a `SELECT 1` validation query.

## Diagnostics

- `GET /actuator/health` includes a `groundOps` health indicator when configured.
- `GET /api/v1/admin/integrations/groundops/connectivity` (permission
  `SSO_MIGRATION_RUN`) returns database name, login, server version, employee count, read
  permission and write-permission flags. It never returns credentials.

## Operational notes

- If the GroundOps database is unavailable, employee authentication fails closed with an
  authentication service error. Local SSO administrators cannot authenticate while the
  adapter is configured but unreachable; this is deliberate fail-closed behavior.
- Deactivating an employee in GroundOps prevents a new SSO login but does not immediately
  revoke an existing central SSO session. Use the SSO admin session/logout APIs to revoke it.
  A future synchronization job can automate deactivation propagation.
- Legacy plaintext passwords are a material security risk. GroundOps should plan a controlled
  hash upgrade to BCrypt/Argon2. This integration does not modify those values.
- The GroundOps database login currently has write permissions; a read-only database login is
  recommended. See `DATABASE_CONNECTIVITY.md`.
