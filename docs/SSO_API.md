# GroundOps Embedded SSO API

GroundOps now runs the SSO / OpenID Connect provider inside the existing Spring Boot
backend. There is **no separate identity-service deployment** and no second application
port. The SSO module shares the GroundOps datasource and owns only its `sso_*` and
`oauth2_*` tables.

This document is the integration contract for other websites and services. The live
OpenAPI document for the management/self-service APIs is available separately at:

- Swagger UI: `/swagger-ui/index.html?urls.primaryName=sso`
- OpenAPI JSON: `/v3/api-docs/sso`

The protocol endpoints below are implemented by Spring Authorization Server and are
best discovered from the live discovery document rather than hard-coded.

---

## 1. Base URL and issuer

| Environment | Issuer / Base URL |
| --- | --- |
| Local | `http://localhost:8080` |
| Production | The public HTTPS GroundOps URL, for example `https://groundops.example.com` |

Set `SSO_ISSUER` to the exact public base URL. The issuer value in tokens must match
the value used by clients when validating tokens.

---

## 2. Discovery

```http
GET {issuer}/.well-known/openid-configuration
```

This returns the authorization, token, JWKS, userinfo, revocation, introspection and
logout endpoints plus supported scopes, response types and signing algorithms.

JWKS:

```http
GET {issuer}/oauth2/jwks
```

Keys are RS256. Cache the JWKS and refresh it when an unknown `kid` is seen.

### Local test client

For a browser-based end-to-end test, run the included dependency-free OIDC test client:

```powershell
node tools/sso-test-client/server.js
```

Then open `http://localhost:5173`. It uses the existing `groundops` client and the
registered `http://localhost:5173/callback` redirect URI. See
[`tools/sso-test-client/README.md`](../tools/sso-test-client/README.md) for details.

---

## 3. OIDC / OAuth 2.0 protocol endpoints

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/oauth2/authorize` | Authorization Code flow; redirects to `/sso/login` when no SSO session exists |
| POST | `/oauth2/token` | Exchange authorization code or refresh token |
| GET | `/oauth2/jwks` | Public signing keys |
| POST | `/oauth2/revoke` | Revoke an access or refresh token |
| POST | `/oauth2/introspect` | Introspect a token (confidential clients) |
| GET | `/userinfo` | OIDC UserInfo; requires `Authorization: Bearer <access_token>` |
| GET/POST | `/connect/logout` | OIDC RP-initiated logout |
| GET | `/.well-known/openid-configuration` | Discovery document |

Browser login pages (used by the authorization flow):

| Method | Path | Purpose |
| --- | --- | --- |
| GET/POST | `/sso/login` | SSO sign-in form |
| GET | `/sso/logout` | Ends the SSO browser session and returns to a registered application post-logout URI |
| POST | `/logout` | Local SSO session logout |
| GET/POST | `/mfa` | TOTP verification |
| GET/POST | `/mfa/setup` | TOTP enrollment |
| GET/POST | `/sso/reset-password` | Password reset form |

### Supported client types

- **Browser / SPA**: Authorization Code + PKCE (`S256`), public or confidential client.
- **Server-side web app**: Authorization Code + PKCE (confidential client preferred).

Use scopes `openid profile email offline_access` for user-facing applications.
`offline_access` is required to receive a refresh token.

---

## 4. Registering an application

Applications are registered by an SSO administrator. The caller needs an SSO access
token with the relevant `SSO_APPLICATION_*` authority.

```http
POST /api/v1/applications
Authorization: Bearer <sso_access_token>
Content-Type: application/json
```

```json
{
  "applicationName": "My Website",
  "applicationCode": "MY_WEBSITE",
  "applicationType": "CONFIDENTIAL_CLIENT",
  "accessMode": "SELECTED_EMPLOYEES",
  "description": "Customer-facing website",
  "redirectUris": ["https://www.example.com/auth/callback"],
  "postLogoutRedirectUris": ["https://www.example.com/"],
  "scopes": ["openid", "profile", "email", "offline_access"],
  "grantTypes": ["authorization_code", "refresh_token"],
  "accessTokenTtlSeconds": 900,
  "refreshTokenTtlSeconds": 2592000,
  "idTokenTtlSeconds": 900,
  "requireConsent": false
}
```

`applicationType` is `CONFIDENTIAL_CLIENT` or `PUBLIC_CLIENT`. For a public browser
client, set `requirePkce` behavior through the client defaults and do not rely on a
client secret.

The create response contains the generated `clientId` and `clientSecret`. **The client
secret is returned only once.** Store it in the consuming application's secret store.
`PUBLIC_CLIENT` applications do not receive a client secret and must use PKCE.

To rotate a secret:

```http
POST /api/v1/applications/{applicationId}/rotate-secret
Authorization: Bearer <sso_access_token>
```

Existing authorizations for that client are revoked when the secret is rotated.

### Per-application access

Each application has an `accessMode`:

| Mode | Who can authorize |
|---|---|
| `ADMIN_ONLY` | `GROUNDOPS_ADMIN`, `GROUNDOPS_ADMINISTRATOR`, or `SUPER_ADMIN` |
| `ALL_EMPLOYEES` | Any active employee |
| `SELECTED_EMPLOYEES` | Only users with an ACTIVE `sso_user_application_access` grant |

The GroundOps SSO entry uses `ALL_EMPLOYEES`, so any active employee can sign in.
The Attendance module itself is Admin-only and enforces its own UI/API checks.
Use `SELECTED_EMPLOYEES` when an application should grant access per user.

Grant or revoke access with:

```http
PUT /api/v1/users/{userId}/application-access
Authorization: Bearer <sso_admin_access_token>
Content-Type: application/json
```

```json
{
  "applicationId": "<application UUID>",
  "status": "ACTIVE"
}
```

Use `INACTIVE` to revoke access. If the user does not have an active grant, the
authorization endpoint redirects back to the client with:

```text
error=access_denied&state=<original-state>
```

The `SUPER_ADMIN` role bypasses the per-application grant check for administration.

### Existing GroundOps client

The shared database already contains a `groundops` client:

| Setting | Value |
| --- | --- |
| Client ID | `groundops` |
| Redirect URI | `http://localhost:5173/callback` |
| Post-logout URI | `http://localhost:5173/` |
| PKCE | Required (`S256`) |
| Grant types | `authorization_code`, `refresh_token` |
| Scopes | `openid`, `profile`, `email`, `offline_access` |

Its client secret is stored in the ignored `backend/.env` file as
`SSO_GROUNDOPS_CLIENT_SECRET`. Change the redirect URI before using a non-local
frontend URL.

### Bootstrap administrator

On a fresh database, `sso.admin` is created from `SSO_BOOTSTRAP_ADMIN_USERNAME` and
`SSO_BOOTSTRAP_ADMIN_PASSWORD`. Because `SUPER_ADMIN` is a privileged role, the first
sign-in redirects to `/mfa/setup` by default. Enroll an authenticator there. Set
`SSO_MFA_REQUIRED_FOR_PRIVILEGED=false` only for local testing; leave it enabled in
production.

---

## 5. Authorization Code + PKCE example

### Step 1 — redirect the browser

```text
{issuer}/oauth2/authorize
  ?response_type=code
  &client_id=MY_WEBSITE
  &redirect_uri=https%3A%2F%2Fwww.example.com%2Fauth%2Fcallback
  &scope=openid%20profile%20email%20offline_access
  &state=<unguessable-state>
  &code_challenge=<BASE64URL-SHA256(code_verifier)>
  &code_challenge_method=S256
```

If the browser has no SSO session, the user is sent to `/sso/login`. After sign-in (and
MFA if required), the browser is redirected back to the exact registered redirect URI
with `code` and `state`.

### Step 2 — exchange the code

```http
POST /oauth2/token
Content-Type: application/x-www-form-urlencoded

grant_type=authorization_code
&code=<authorization_code>
&redirect_uri=https%3A%2F%2Fwww.example.com%2Fauth%2Fcallback
&client_id=MY_WEBSITE
&client_secret=<client_secret>
&code_verifier=<original-code-verifier>
```

The response contains `access_token`, `id_token`, `refresh_token` and `expires_in`.

### Step 3 — validate

- Verify the ID token signature against `{issuer}/oauth2/jwks`.
- Verify `iss`, `aud`, `exp` and, when supplied, `nonce`.
- Never trust an access token without validating it as a JWT (or by calling
  `/oauth2/introspect` for opaque tokens).
- Call `/userinfo` with the access token when the application needs fresh profile
  data.

### Step 4 — refresh

```http
POST /oauth2/token
Content-Type: application/x-www-form-urlencoded

grant_type=refresh_token
&refresh_token=<refresh_token>
&client_id=MY_WEBSITE
&client_secret=<client_secret>
```

Refresh tokens rotate. Store the newest refresh token returned by each response.

---

## 6. Token claims

The SSO access/ID tokens include, when available:

| Claim | Meaning |
| --- | --- |
| `sub` | Stable SSO user UUID |
| `preferred_username` | GroundOps / SSO username |
| `name` | Display name |
| `email`, `email_verified` | Email address and verification flag |
| `roles` | SSO role codes |
| `employee_code` | GroundOps employee code |
| `department`, `designation`, `role_name` | HR attributes |
| `groundops_role_id` | GroundOps role identifier |
| `tenant_id`, `tenant_name` | Tenant attributes |
| `l1_id`, `l1_name` ... `l5_id`, `l5_name` | Existing GroundOps geography fields |
| `phone_number` | Mobile number |
| `account_status` | SSO account status |
| `sid` | SSO session identifier (used for logout/session revocation) |

Do not use `roles` alone for authorization in a downstream application; map the
required role or permission explicitly.

---

## 7. SSO management and self-service APIs

All paths below are under the GroundOps backend and require an SSO Bearer access token
unless marked public. Authorities are enforced with `@PreAuthorize`.

### Authentication / profile

| Method | Path | Notes |
| --- | --- | --- |
| GET | `/api/v1/auth/me` | Current user, SSO session, MFA status |
| POST | `/api/v1/auth/change-password` | Current password + new password |
| POST | `/api/v1/auth/forgot-password` | Public; sends reset email when mail is configured |
| POST | `/api/v1/auth/reset-password` | Public; consumes reset token |
| POST | `/api/v1/auth/logout` | Revokes current SSO session |
| POST | `/api/v1/auth/logout-all` | Revokes all SSO sessions for the user |
| GET | `/api/v1/auth/sessions` | List the user's sessions |
| DELETE | `/api/v1/auth/sessions/{sessionId}` | Revoke one of the user's sessions |
| GET | `/api/v1/auth/mfa` | MFA status |
| POST | `/api/v1/auth/mfa/totp/enroll` | Start TOTP enrollment |
| POST | `/api/v1/auth/mfa/totp/confirm` | Confirm TOTP code |
| POST | `/api/v1/auth/mfa/disable` | Disable MFA |
| POST | `/api/v1/auth/mfa/recovery-codes/regenerate` | Regenerate recovery codes |

### Applications / OIDC clients

| Method | Path | Authority |
| --- | --- | --- |
| GET | `/api/v1/applications` | `SSO_APPLICATION_VIEW` |
| POST | `/api/v1/applications` | `SSO_APPLICATION_CREATE` |
| GET | `/api/v1/applications/{applicationId}` | `SSO_APPLICATION_VIEW` |
| PUT | `/api/v1/applications/{applicationId}` | `SSO_APPLICATION_UPDATE` |
| PUT | `/api/v1/applications/{applicationId}/redirect-uris` | `SSO_APPLICATION_UPDATE` |
| PATCH | `/api/v1/applications/{applicationId}/status` | `SSO_APPLICATION_UPDATE` |
| POST | `/api/v1/applications/{applicationId}/rotate-secret` | `SSO_APPLICATION_ROTATE_SECRET` |

### Users

| Method | Path | Authority |
| --- | --- | --- |
| GET | `/api/v1/users` | `SSO_USER_VIEW` |
| POST | `/api/v1/users` | `SSO_USER_CREATE` |
| GET | `/api/v1/users/{userId}` | `SSO_USER_VIEW` |
| PUT | `/api/v1/users/{userId}` | `SSO_USER_UPDATE` |
| POST | `/api/v1/users/{userId}/reset-password` | `SSO_USER_RESET_PASSWORD` |
| GET | `/api/v1/users/{userId}/roles` | `SSO_ROLE_VIEW` |
| POST | `/api/v1/users/{userId}/roles` | `SSO_ROLE_ASSIGN` |
| DELETE | `/api/v1/users/{userId}/roles/{roleId}` | `SSO_ROLE_ASSIGN` |
| PUT | `/api/v1/users/{userId}/application-access` | `SSO_ROLE_ASSIGN` |

### Roles and permissions

| Method | Path | Authority |
| --- | --- | --- |
| GET | `/api/v1/roles` | `SSO_ROLE_VIEW` |
| POST | `/api/v1/roles` | `SSO_ROLE_CREATE` |
| GET | `/api/v1/roles/{roleId}` | `SSO_ROLE_VIEW` |
| PUT | `/api/v1/roles/{roleId}` | `SSO_ROLE_UPDATE` |
| POST | `/api/v1/roles/{roleId}/permissions` | `SSO_ROLE_UPDATE` |
| GET | `/api/v1/permissions` | `SSO_ROLE_VIEW` |

### Sessions, audit, policies, signing keys

| Method | Path | Authority |
| --- | --- | --- |
| GET | `/api/v1/admin/sessions` | `SSO_SESSION_VIEW` |
| GET | `/api/v1/admin/users/{userId}/sessions` | `SSO_SESSION_VIEW` |
| DELETE | `/api/v1/admin/sessions/{sessionId}` | `SSO_SESSION_REVOKE` |
| GET | `/api/v1/audit-logs` | `SSO_AUDIT_VIEW` |
| GET | `/api/v1/audit-logs/users/{userId}` | `SSO_AUDIT_VIEW` |
| GET | `/api/v1/audit-logs/applications/{applicationId}` | `SSO_AUDIT_VIEW` |
| GET | `/api/v1/admin/login-history` | `SSO_AUDIT_VIEW` |
| GET | `/api/v1/admin/security-policies` | `SSO_POLICY_VIEW` |
| PUT | `/api/v1/admin/security-policies` | `SSO_POLICY_UPDATE` |
| GET | `/api/v1/admin/signing-keys` | `SSO_SIGNING_KEY_VIEW` |
| POST | `/api/v1/admin/signing-keys/rotate` | `SSO_SIGNING_KEY_ROTATE` |
| GET | `/api/v1/admin/integrations/groundops/connectivity` | `SSO_MIGRATION_RUN` |
| POST | `/api/v1/admin/migrations/groundops` | `SSO_MIGRATION_RUN` |
| GET | `/api/v1/admin/migrations/groundops/runs` | `SSO_MIGRATION_RUN` |

The bootstrap `SUPER_ADMIN` role has all of these authorities. Other roles can be
created through the role APIs and assigned to users.

---

## 8. Error format

SSO management/self-service endpoints return RFC 7807 `application/problem+json`:

```json
{
  "type": "about:blank",
  "title": "UNAUTHENTICATED",
  "status": 401,
  "detail": "Authentication is required.",
  "code": "UNAUTHENTICATED",
  "instance": "/api/v1/auth/me"
}
```

OAuth 2.0 protocol endpoints return standard OAuth error responses, for example:

```json
{
  "error": "invalid_grant",
  "error_description": "Invalid authorization code"
}
```

---

## 9. GroundOps coexistence

The existing GroundOps APIs remain at `/api/**` and continue to use the existing
GroundOps bearer JWT from `/api/auth/login`. That login endpoint and the GroundOps
workspace are restricted to the `Admin` / `Administrator` roles. The website login page
therefore offers two paths: GroundOps Admin SSO and a normal Admin username/password
form. Both paths produce the same restricted GroundOps session. The login endpoint is
intentionally in the **GroundOps Attendance API** Swagger group, not the SSO group. The
SSO browser login is the `/sso/login` page, and the OIDC protocol endpoints are not Swagger
operations.

The GroundOps React website uses an internal backend-for-frontend exchange at
`/api/auth/sso/exchange`; external client applications should use the standard
`/oauth2/token` endpoint instead. The exchange endpoint is restricted to the configured
GroundOps web redirect URI and never exposes the OIDC client secret to the browser.

The embedded SSO control plane is isolated under:

- `/api/v1/**`
- `/oauth2/**`
- `/.well-known/**`
- `/userinfo`
- `/connect/**`
- `/sso/login`, `/login` (React), `/logout`, `/mfa/**`, `/sso/reset-password`

This means adding SSO does not change the authentication contract of the existing
attendance, activity, demo, admin or expense endpoints.

---

## 10. Production checklist

See [`SSO_DEPLOYMENT.md`](SSO_DEPLOYMENT.md) for the concrete Azure deployment
checklist and the public issuer for this project.

1. Set `SSO_ISSUER` to the public HTTPS URL.
2. Set `SSO_COOKIE_SECURE=true` and keep `SSO_COOKIE_SAME_SITE=lax` (or `strict` if it
   does not break the login flow).
3. Set a strong, backed-up `SSO_SECRETS_MASTER_KEY`. Losing it makes encrypted signing
   keys and MFA secrets unreadable.
4. Replace the bootstrap admin password after first login and enroll MFA.
5. Keep the database login least-privileged. The embedded SSO reuses the primary
   connection, so the login needs `SELECT` on the GroundOps read tables and DML on the
   SSO tables only. The current shared GroundOps login is `db_owner`, which is broader
   than necessary.
6. GroundOps `dbo.UserDetails.Password` is currently plaintext. Migrate it to a hashed
   format before exposing SSO outside a trusted network.
7. Put the service behind HTTPS and a reverse proxy that forwards the public host and
   protocol (`server.forward-headers-strategy=framework` is enabled).
8. Restrict `CORS_ALLOWED_ORIGINS` to the real frontend origins.
9. Configure SMTP for password-reset email; `management.health.mail.enabled=false` keeps
   mail failures from marking the service down.
10. Monitor `sso_audit_logs`, `sso_login_history`, session revocation and signing-key
    rotation events.
