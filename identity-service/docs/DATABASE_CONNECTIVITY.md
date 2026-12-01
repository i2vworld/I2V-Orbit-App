# GroundOps Azure SQL Connectivity and Discovery

Date of verification: 2026-12-01

## Target

| Setting | Value |
|---|---|
| Server | `groundops.database.windows.net` |
| Port | `1433` |
| Database | `farmer-db-for-ground-ops` |
| Authentication | SQL Server Authentication |
| Login | `groundops_friend` |
| Password | Supplied through `GROUNDOPS_DB_PASSWORD`; never stored in Git or application files |
| Encryption | `encrypt=true` |
| Certificate validation | `trustServerCertificate=false` |

## Connectivity results

| Check | Result |
|---|---|
| DNS resolution | Passed. Resolved through `dataslice2.indiasouth.database.windows.net` to `40.78.192.34` |
| TCP port 1433 | Passed |
| SQL authentication | Passed |
| Target database exists | Passed: `farmer-db-for-ground-ops` |
| `SELECT 1` | Passed |
| TLS certificate validation | Passed with `Encrypt=True;TrustServerCertificate=False` |
| JDBC driver | `com.microsoft.sqlserver.jdbc.SQLServerDriver` 13.6.1 |
| Hikari read-only pool used by the service | Passed (`groundops-identity-readonly`) |

No SQL Server connection error occurred after the correct login and database name were used.

## Permission findings

The service login currently has broad permissions:

| Permission on `dbo.UserDetails` | Result |
|---|---|
| SELECT | Granted |
| INSERT | Granted |
| UPDATE | Granted |
| DELETE | Granted |
| `db_owner` | Member |
| `sysadmin` | Not member |

The login is used for two connections:

- **Primary SSO connection:** writes only the new `sso_*` and `oauth2_*` tables.
- **GroundOps identity connection:** configured `readOnly=true`; all employee queries are
  `SELECT`.

No `INSERT`, `UPDATE`, `DELETE`, `CREATE`, `ALTER` or `DROP` was executed against the existing
GroundOps business tables. The only DDL was the additive creation of the SSO tables and the
dedicated `sso_flyway_schema_history` table.

Least-privilege recommendation to the database administrator:

1. Use one login with rights only on the SSO tables (`sso_*`, `oauth2_*` and
   `sso_flyway_schema_history`).
2. Use a second login that is a member of `db_datareader` for `dbo.UserDetails`.
3. Deny `INSERT`, `UPDATE` and `DELETE` on `dbo.UserDetails` and related GroundOps tables.
4. Rotate the current password after the dedicated logins are in place.
5. Do not grant `db_owner` or `sysadmin` to either SSO login.

This change was not made automatically because it modifies database security and requires
database-owner approval.

## Schema discovery (read-only)

Before the SSO control-plane tables were added, the database contained 97 tables, 1 view and
7 stored procedures. The 7 procedures are only the SQL Server diagram helpers
(`sp_helpdiagramdefinition`, `sp_creatediagram`, etc.). No employee login or
password-verification stored procedure exists.

The SSO service added 26 additive tables in `dbo`:

- `sso_users`, `sso_user_credentials`, `sso_sessions`, `sso_refresh_tokens`,
  `sso_login_history`, `sso_audit_logs`, `sso_password_history`,
  `sso_password_reset_tokens`, `sso_mfa_settings`, `sso_mfa_recovery_codes`
- `sso_applications`, `sso_oauth_clients`, `sso_client_redirect_uris`
- `sso_roles`, `sso_permissions`, `sso_role_permissions`, `sso_user_roles`,
  `sso_user_application_access`
- `sso_external_identity_mapping`, `sso_signing_key_metadata`, `sso_security_policies`,
  `sso_migration_runs`
- `oauth2_registered_client`, `oauth2_authorization`, `oauth2_authorization_consent`
- `sso_flyway_schema_history`

No existing GroundOps table name collided with these names.

### Relevant employee tables

| Table | Rows | Purpose |
|---|---:|---|
| `dbo.UserDetails` | 1,224 | Primary employee directory and the table used by the existing GroundOps code |
| `dbo.UserInfo` | 462 | Secondary/legacy subset; not the authoritative employee table |
| `dbo.userinfoData` | 10 | Legacy subset |
| `dbo.user_details` | 0 | Empty lowercase duplicate |
| `dbo.user_info` | 0 | Empty lowercase duplicate |
| `dbo.Role` | 25 | Role definitions |
| `dbo.UserRoleMapping` | 1 | Role mappings; effectively unused |
| `dbo.grethrid` | 109 | HR feed; not the login source |

### `dbo.UserDetails` findings

| Item | Value |
|---|---:|
| Total rows | 1,224 |
| Active rows (`IsActive` in `1`, `true`, `yes`) | 893 |
| Inactive rows | 330 |
| Non-standard `IsActive` value | 1 row (`string`) |
| Distinct `_id` values | 1,224 |
| Distinct usernames (case-insensitive) | 1,223 |
| Distinct `RoleName` values | 22 |
| Rows with a non-blank `GreytHR` | 579 |
| Rows with a non-blank `MailId` | 1 |
| Maximum username length | 11 |
| Maximum mobile length | 11 |
| Maximum role name length | 36 |

A username duplicate exists (2 rows, 1 active). Mobile numbers are not unique: 17 duplicate
groups covering 182 rows. `GreytHR` has one duplicate pair. SSO usernames remain unique; the
active duplicate is preferred for authentication. The duplicates are data-quality items that
belong to GroundOps and were not modified.

## Password format discovery

No hash prefixes were found:

| Format check | Rows |
|---|---:|
| Password prefix `$2a$`, `$2b$`, `$2y$` (BCrypt) | 0 |
| Password prefix `$argon2` | 0 |
| 32-character hexadecimal (MD5-like) | 0 |
| 40-character hexadecimal (SHA1-like) | 0 |
| 64-character hexadecimal (SHA256-like) | 0 |
| Non-blank values of 1–10 characters | 1,222 |
| Blank password | 2 |

The observed format and the existing GroundOps backend source (`dbo.UserDetails.Password`
compared directly with the supplied password) confirm a legacy plaintext comparison. No
password value was displayed, logged or copied to the SSO database.

## Schema comparison

| Measurement | Before integration | After integration |
|---|---:|---:|
| Existing GroundOps tables | 97 | 97 |
| Additive SSO tables | 0 | 26 |
| Total tables | 97 | 123 |
| GroundOps views | 1 | 1 |
| GroundOps stored procedures | 7 | 7 |
| GroundOps `flyway_schema_history` rows | 1 | 1 |
| SSO `sso_flyway_schema_history` rows | 0 | 4 |
| `dbo.UserDetails` rows | 1,224 | 1,224 |
| Active employees | 893 | 893 |
| Distinct `_id` values | 1,224 | 1,224 |
| `dbo.Role` rows | 25 | 25 |
| `dbo.UserRoleMapping` rows | 1 | 1 |

No existing GroundOps table, record, index or migration-history row was modified. The SSO
tables are additive and prefixed; the only schema changes were the new SSO tables.
