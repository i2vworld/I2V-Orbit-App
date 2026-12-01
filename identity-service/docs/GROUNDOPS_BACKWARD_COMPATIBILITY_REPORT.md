# GroundOps Backward-Compatibility Report

## Summary

The SSO service now authenticates existing GroundOps employees against the existing Azure SQL
employee table. The GroundOps application, login APIs, employee records, password values and
database schema were not modified.

## Validation matrix

| Test | Method | Result |
|---|---|---|
| Azure DNS resolution | `Resolve-DnsName` | Passed |
| TCP 1433 | `Test-NetConnection` | Passed |
| SQL Server authentication | .NET SQL client and Hikari/JDBC | Passed |
| Target database exists | `DB_NAME()` | `farmer-db-for-ground-ops` |
| `SELECT 1` | SQL query | Passed |
| Employee table accessible | `dbo.UserDetails` | Passed |
| Existing legacy credential check | Read-only `UserName`/`Password`/`IsActive` query | Passed (including the requested `RIslam` account) |
| `RIslam` SSO login | Live SSO login | Passed; redirected to `/`; home `200` |
| Invalid GroundOps password | SSO login | Rejected |
| Unknown username | SSO login | Rejected |
| Inactive GroundOps employee | SSO login | Rejected |
| Local SSO lock enforcement | Unit test | Passed |
| Existing GroundOps login mechanism | Source + database inspection | Unchanged; still compares `dbo.UserDetails.Password` |
| SSO authorization code + PKCE | Live HTTP flow | Passed |
| ID token generated | Live token response | Passed; `iss`, `sub`, `aud`, `sid`, `roles` present |
| Access token validation | `/api/v1/auth/me` and `/userinfo` | Passed |
| Second application reusing SSO session | Live second client registration and authorize | Passed with no password prompt |
| Refresh token rotation | Live token refresh | Passed; new refresh token issued |
| Refresh token reuse detection | Reuse of old rotated token | `400`, family and session revoked |
| Employee credentials changed | Before/after password-format aggregates | None |
| Existing GroundOps records changed | Before/after counts | None |
| Existing GroundOps tables/indexes changed | Before/after object counts | None |
| Additive SSO tables created | Schema inventory | 26 new tables |

Automated tests also used legacy accounts whose stored password equals the username. The
requested `RIslam` account was tested explicitly and successfully. The SSO integration never
selected the password value for plaintext verification; it used a parameterized equality
predicate in SQL. Passwords are not written to project files or reports.

## Before/after database comparison

| Measurement | Before | After |
|---|---:|---:|
| Existing GroundOps tables | 97 | 97 |
| Additive SSO tables | 0 | 26 |
| Total tables | 97 | 123 |
| Views | 1 | 1 |
| Stored procedures | 7 | 7 |
| GroundOps `flyway_schema_history` rows | 1 | 1 |
| SSO `sso_flyway_schema_history` rows | 0 | 5 |
| `dbo.UserDetails` rows | 1,224 | 1,224 |
| Active employees | 893 | 893 |
| Distinct `_id` | 1,224 | 1,224 |
| Distinct usernames | 1,223 | 1,223 |
| Password values in BCrypt/Argon2/hash formats | 0 | 0 |
| `dbo.Role` rows | 25 | 25 |
| `dbo.UserRoleMapping` rows | 1 | 1 |

## Changes made

### GroundOps Azure SQL

The SSO control-plane tables were added to the same Azure SQL database as **new, prefixed
tables**. No existing GroundOps table, row, index or GroundOps migration-history row was
modified.

- 26 additive tables: `sso_*`, `oauth2_*` and `sso_flyway_schema_history`.
- `V1__initial_schema.sql`, `V2__seed_rbac_and_groundops.sql` and
  `V3__groundops_identity_alignment.sql` were applied.
- `V3` relaxed two SSO-only unique indexes (`sso_users.mobile_number` and
  `sso_users.employee_code`) because GroundOps contains duplicate mobile numbers and
  `GreytHR` values. This affects only the new SSO tables.
- The GroundOps `flyway_schema_history` table was not used or changed; the SSO service uses
  `sso_flyway_schema_history`.
- The SSO administrator is `sso.admin` because a GroundOps employee already uses the username
  `admin`.
- Employee SSO mappings and roles were created only after successful GroundOps
  authentication.

## Risks and limitations

1. **Legacy plaintext passwords.** The existing GroundOps password column is plaintext. This is
   a material security weakness. It cannot be fixed without a GroundOps-managed password
   upgrade; the SSO integration does not alter those values.
2. **Broad GroundOps database login.** `groundops_friend` is currently `db_owner` and has
   write permissions. The application enforces read-only behavior and uses only SELECT, but a
   dedicated read-only database login is strongly recommended.
3. **Duplicate usernames.** GroundOps has one duplicated username (one active row and one
   inactive row). SSO prefers the active row. The duplicate should be cleaned up in GroundOps.
4. **Deactivation propagation.** A GroundOps deactivation blocks new SSO logins but does not
   automatically revoke an already-created SSO session. An approved synchronization job or
   admin logout can complete this.
5. **Availability coupling.** If the GroundOps database is unavailable, SSO employee login
   fails closed. GroundOps itself is unaffected.
6. **Local administrator username collision.** Local SSO administrator usernames must not equal
   a GroundOps employee username. GroundOps takes precedence for employee authentication.
7. **Shared database, additive SSO tables.** The SSO tables are prefixed and use a separate
   Flyway history, but future GroundOps schema changes must avoid the `sso_*` and `oauth2_*`
   namespaces. Keep database backups that include both GroundOps and SSO tables.

## Approval status

The integration is technically verified. Switching the GroundOps frontend from its existing
login to SSO remains a separate, explicit approval and rollout decision. The legacy GroundOps
login has not been removed or disabled.
