# 03 - Authentication

## Authentication Planes

The backend has two independent authentication planes:

1. **GroundOps workspace JWT** - legacy username/password login for the Admin
   Panel and the new GroundOps mobile login.
2. **Embedded SSO / OpenID Connect** - Spring Authorization Server running in
   the same application under `/api/v1/**`, `/oauth2/**`, `/.well-known/**` and
   `/sso/**`.

The operational feature RBAC in this audit belongs to plane 1. The SSO RBAC
tables (`sso_roles`, `sso_permissions`, `sso_user_roles`) are not used for
GroundOps feature permissions.

## GroundOps Login APIs

### Existing Admin login

`POST /api/auth/login`

- Authorization: public
- Behavior: only active accounts whose role is `Admin` or `Administrator`
- Request:

```json
{
  "username": "string",
  "password": "string"
}
```

- Response:

```json
{
  "id": "string",
  "username": "string",
  "displayName": "string",
  "role": "string",
  "accessToken": "<jwt>",
  "tokenType": "Bearer",
  "expiresAt": 1796981193627
}
```

The existing Admin contract and authorization were not changed.

### Mobile employee login

`POST /api/auth/mobile/login`

- Authorization: public
- Behavior: any active employee with a matching legacy password
- Request/response: identical to the Admin login.
- Purpose: the existing Admin login is deliberately Admin-only; the mobile field
  app needs active non-Admin employees without changing the Admin endpoint.

Both endpoints use the same `AuthenticationService`, `dbo.UserDetails` query,
active check and `JwtService`. The mobile app tries the mobile route first and
falls back to the Admin route on an older deployment where the route is absent.

Passwords are compared with the stored legacy `Password` value using the same
byte equality as the existing implementation. No hash migration or password
rewrite is performed.

### Current user profile

`GET /api/auth/me`

- Authorization: valid GroundOps Bearer JWT
- Response (extended additively for RBAC):

```json
{
  "id": "420537771372775858",
  "username": "string",
  "displayName": "string",
  "role": "Head Office",
  "roleId": "RL000020",
  "tenantId": "",
  "tenantName": "",
  "active": true,
  "superUser": false
}
```

The legacy user row may have an empty tenant. `GET /api/mobile/permissions` and
`GET /api/mobile/features` resolve the tenant from the assigned role. Consumers
should use the resolved tenant from the RBAC endpoints for permission logic.

## JWT Implementation

| Item | Value |
|---|---|
| Algorithm | HS256 |
| Implementation | `com.attendance.management.security.JwtService` |
| Claims | `sub` (username), `uid`, `role`, `iat`, `exp` |
| Signing key | `AUTH_JWT_SECRET`, minimum 32 characters |
| Default lifetime | 4 hours (`AUTH_JWT_TTL_MS=14400000`) |
| Enforcement | `AUTH_JWT_ENFORCE=true` |
| Missing key with enforcement | HTTP 503 |
| Storage in mobile | Expo SecureStore; no password stored |

`BearerTokenInterceptor` protects `/api/**` except:

- `POST /api/auth/login`
- `POST /api/auth/mobile/login`
- `POST /api/auth/sso/exchange`
- CORS preflight

For a valid token it resolves the workspace role/scope and requires
Admin/Administrator for `/api/admin/**`.

## Authorization for the New APIs

| Endpoint group | Requirement | Non-authorized behavior |
|---|---|---|
| `/api/mobile/**` | Any valid active GroundOps JWT | 401 without/invalid token; inactive user is rejected |
| `/api/admin/tenants` | Admin/Administrator | 401 without token, 403 for non-Admin |
| `/api/admin/roles/{roleId}/features` GET/PUT | Admin/Administrator | 401 / 403 |
| `/api/admin/users/{username}/features` | Admin/Administrator | 401 / 403 |
| Existing `/api/admin/**` catalog writes | Admin/Administrator | unchanged |

The mobile endpoints never accept a username parameter; they use the
authenticated token subject so a user cannot request another user's permissions.

## SSO / OIDC Notes

- The embedded SSO provider remains in the application.
- The local audited backend was started with a generated development SSO master
  key and SSO bootstrap disabled. It must not be used as a production SSO
  deployment.
- The production Azure deployment retains its own SSO configuration.
- SSO is not used by the mobile username/password login.

## Live Authentication Verification

Read-only checks against the locally running backend:

- A real active Head Office account logged in through
  `POST /api/auth/mobile/login` successfully.
- `GET /api/auth/me` returned the same identity, `roleId`, active status and
  role.
- The same non-Admin token received **403** on `/api/admin/tenants`.
- No token received **401** on `/api/mobile/permissions` and
  `/api/admin/tenants`.
- Admin-path authorization was verified with a local test-only Admin JWT signed
  by the local development key; only GET APIs were called.
- No credentials or tokens are recorded in this audit.

## Unchanged Behavior

- Existing Admin login restriction remains intact.
- Existing password verification remains intact.
- Existing SSO login/page behavior was not modified.
- No password values or hashes are returned by any API.
