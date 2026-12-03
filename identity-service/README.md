# Organization SSO Identity Service

> **Embedded deployment:** This module is now compiled into the GroundOps backend and
> runs on the GroundOps port (local: `8080`). Do not start this folder as a separate
> application. The integration contract is documented in
> [`../docs/SSO_API.md`](../docs/SSO_API.md).

Spring Boot 3.5 / Java 21 OAuth 2.0 and OpenID Connect identity provider for the
organization. GroundOps employees authenticate with their existing GroundOps username and
password; OAuth clients, SSO sessions, roles, permissions and audit data live in the SSO
control-plane database.

## Architecture

```text
Browser / React / Mobile
        |
        v
SSO Identity Module (inside the GroundOps backend, port 8080)
  |-- Primary datasource: farmer-db-for-ground-ops
        New sso_* / oauth2_* tables and sso_flyway_schema_history
  |-- GroundOps employee lookups (read-only SQL, primary datasource)
        dbo.UserDetails (existing employee identity and legacy password)
```

The SSO control-plane tables were added to the existing GroundOps Azure SQL database as new,
prefixed tables in `dbo`. No existing GroundOps table, row, index or migration history was
modified. The dedicated `sso_flyway_schema_history` table prevents collisions with the
existing GroundOps `flyway_schema_history`.

The GroundOps employee directory is read through the primary Hikari datasource. The embedded
SSO module never writes to `dbo.UserDetails` or other GroundOps business tables, and it does
not open a second connection pool.

## Existing GroundOps compatibility

- The existing GroundOps login APIs and stored credentials are unchanged.
- No employee password is copied into `sso_users` or any SSO credential table.
- GroundOps creates the local SSO mapping only after a successful GroundOps credential check.
- `GroundOpsIdentityProvider` verifies the legacy password in SQL without selecting the
  plaintext password value into application memory.
- If the legacy column starts with a BCrypt or Argon2 prefix, the adapter verifies with the
  corresponding hash algorithm. The inspected GroundOps data is currently plaintext.

## Configuration

Copy `.env.example` to `.env` for local use (never commit `.env`). Required variables:

| Variable | Purpose |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | `farmer-db-for-ground-ops` control-plane connection (writes only SSO tables) |
| `FLYWAY_TABLE` | Must be `sso_flyway_schema_history` to avoid the GroundOps history table |
| `SSO_ISSUER` | Public issuer URL, e.g. `https://groundops.example.com` |
| `SSO_SECRETS_MASTER_KEY` | At least 32 characters; encrypts MFA/signing secrets at rest |
| `SSO_BOOTSTRAP_ADMIN_USERNAME`, `SSO_BOOTSTRAP_ADMIN_PASSWORD` | Initial local SSO administrator |
| `SSO_GROUNDOPS_CLIENT_SECRET` | Optional bootstrap secret for the GroundOps OIDC client |
| `CORS_ALLOWED_ORIGINS` | Browser origins allowed to call the OAuth/API endpoints |

GroundOps employee lookups are enabled with `GROUNDOPS_ENABLED=true`. They run read-only SQL
through the primary datasource; no second Hikari pool is created.

## Run

This module is embedded into the GroundOps backend. Start the backend instead:

```powershell
Set-Location ..\backend
powershell -ExecutionPolicy Bypass -File .\start-azure.ps1
```

The combined service listens on `http://localhost:8080` by default. Do not run this folder's
`start-azure.ps1` as a separate identity service.

## Endpoints

| Endpoint | Purpose |
|---|---|
| `/.well-known/openid-configuration` | OIDC discovery |
| `/oauth2/authorize` | Authorization code flow with PKCE (S256) |
| `/oauth2/token` | Code, refresh-token and client-credentials exchange |
| `/oauth2/jwks` | Public signing keys |
| `/oauth2/revoke`, `/oauth2/introspect` | Token revocation and introspection |
| `/userinfo` | OIDC UserInfo |
| `/connect/logout` | RP-initiated logout |
| `/login`, `/mfa`, `/mfa/setup` | Browser login and TOTP steps |
| `/api/v1/auth/*` | Current user, password, sessions, logout, MFA |
| `/api/v1/users`, `/applications`, `/roles`, `/audit-logs`, `/admin/*` | Administrative APIs |

Successful sign-in exposes the employee profile, roles, role ID and GroundOps L1–L5 GEO
hierarchy through `/api/v1/auth/me`, `/userinfo` and the ID/access token claims. GEO values
are returned when the GroundOps employee record contains them.

The authorization server uses RS256 JWT signing keys with rotation and a persistent key
metadata table. Refresh tokens rotate, families are tracked, and reuse revokes the family and
SSO session.

## Tests

The SSO module is tested as part of the GroundOps backend:

```powershell
Set-Location ..\backend
.\mvnw.cmd test
```

Live verification performed during implementation of the module:

- Azure DNS, TCP 1433 and SQL authentication succeeded with TLS certificate validation.
- 1,224 GroundOps employees discovered in `dbo.UserDetails`; 893 active.
- Existing employee credential check succeeded without reading the password value.
- Employee SSO login, OIDC code + PKCE, ID token, UserInfo, JWT validation and a second
  application reusing the SSO session all succeeded.
- Invalid password, unknown username, inactive employee and refresh-token reuse were
  exercised.
- No existing GroundOps table or record was changed. 26 additive `sso_*`/`oauth2_*` tables
  and `sso_flyway_schema_history` were created in the same Azure SQL database.

Developer integration guide: [`docs/APPLICATION_INTEGRATION_GUIDE.md`](docs/APPLICATION_INTEGRATION_GUIDE.md)

See `docs/` for the connectivity, integration, OIDC and compatibility reports.
