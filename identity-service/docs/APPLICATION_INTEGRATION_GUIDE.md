# SSO Developer API and Application Integration Guide

> **Embedded deployment:** The SSO provider now runs inside the GroundOps backend on the
> GroundOps port. Use `http://localhost:8080` locally. The concise endpoint/API contract is
> [`../../docs/SSO_API.md`](../../docs/SSO_API.md).

This guide is for teams connecting a web, mobile or backend application to the organization's
central SSO service. Applications must use OpenID Connect. They must not ask for or store
employee GroundOps passwords.

## 1. Environment URLs

| Environment | Issuer / base URL |
|---|---|
| Local development | `http://localhost:8080` |
| Production | `https://groundops.example.com` (replace with the approved organization host) |

Always obtain endpoint URLs from the discovery document at runtime:

```http
GET {issuer}/.well-known/openid-configuration
```

Example local discovery:

```http
GET http://localhost:8080/.well-known/openid-configuration
```

Do not hardcode authorization, token or JWKS URLs in application code if discovery is
available. Production applications must use HTTPS.

## 2. Endpoint summary

| Method | Endpoint | Use |
|---|---|---|
| GET | `/.well-known/openid-configuration` | OIDC discovery metadata |
| GET | `/.well-known/oauth-authorization-server` | OAuth server metadata |
| GET | `/oauth2/authorize` | Start browser authorization |
| POST | `/oauth2/token` | Exchange code or refresh token |
| GET | `/oauth2/jwks` | Public JWT signing keys |
| POST | `/oauth2/revoke` | Revoke an access or refresh token |
| POST | `/oauth2/introspect` | Introspect a token |
| GET | `/userinfo` | OIDC UserInfo (Bearer access token) |
| GET/POST | `/connect/logout` | RP-initiated logout |
| GET | `/api/v1/auth/me` | Current authenticated user (Bearer access token) |
| GET | `/api/v1/auth/sessions` | Current user's active sessions |
| POST | `/api/v1/auth/logout` | Revoke the current SSO session |
| POST | `/api/v1/auth/logout-all` | Revoke all sessions and tokens |
| GET | `/v3/api-docs`, `/swagger-ui.html` | Admin/self-service API documentation |

The authorization endpoint supports the **Authorization Code flow with PKCE (S256)**.
The implicit flow and Resource Owner Password Credentials flow are disabled.

## 3. Registering an application

Your SSO administrator registers the application and provides:

- `client_id`
- `client_secret` only for a **confidential** client; public/browser clients get no secret
- Exact redirect URI(s)
- Approved scopes
- Application type (`PUBLIC_CLIENT` or `CONFIDENTIAL_CLIENT`)

Example registration request (administrator API):

```http
POST /api/v1/applications
Authorization: Bearer {administrator-access-token}
Content-Type: application/json

{
  "applicationName": "Campaign Builder",
  "applicationCode": "CAMPAIGN_BUILDER",
  "applicationType": "CONFIDENTIAL_CLIENT",
  "description": "Campaign planning application",
  "redirectUris": ["https://campaigns.example.com/login/oauth2/code/sso"],
  "postLogoutRedirectUris": ["https://campaigns.example.com/"],
  "scopes": ["openid", "profile", "email", "offline_access"],
  "grantTypes": ["authorization_code", "refresh_token"],
  "accessTokenTtlSeconds": 900,
  "refreshTokenTtlSeconds": 28800,
  "idTokenTtlSeconds": 900,
  "requireConsent": false
}
```

The client secret is returned only once at creation or rotation. Store it in the application's
secret manager. Never put a confidential client secret in a browser, mobile app, React bundle,
React Native bundle or public repository.

Available scopes:

| Scope | Purpose |
|---|---|
| `openid` | Required for OIDC |
| `profile` | Name and profile claims |
| `email` | Email claim when available |
| `offline_access` | Refresh token issuance |
| `roles` | Application role claim support |
| `api.read`, `api.write` | Reserved API scopes |

## 4. Authorization Code flow with PKCE

### Step 1 — Generate PKCE values

Create a random verifier and send its S256 challenge. Never use `plain`.

```text
code_verifier  = random 43–128 character URL-safe string
code_challenge = BASE64URL(SHA-256(code_verifier))
```

### Step 2 — Redirect the browser

```http
GET {issuer}/oauth2/authorize
    ?response_type=code
    &client_id={client_id}
    &redirect_uri={registered_redirect_uri}
    &scope=openid%20profile%20email%20offline_access
    &state={unguessable_state}
    &code_challenge={code_challenge}
    &code_challenge_method=S256
```

The user logs in with their existing GroundOps username and password on the SSO page. The SSO
service returns:

```http
HTTP/1.1 302 Found
Location: {registered_redirect_uri}?code={authorization_code}&state={state}
```

Validate `state` before continuing. The authorization code is single-use and short-lived.

### Step 3 — Exchange the code

```http
POST {issuer}/oauth2/token
Authorization: Basic base64({client_id}:{client_secret})
Content-Type: application/x-www-form-urlencoded

grant_type=authorization_code
&code={authorization_code}
&redirect_uri={registered_redirect_uri}
&code_verifier={code_verifier}
```

Public clients omit the `Authorization` header and send `client_id` in the form body.
The redirect URI must exactly match the registered value.

Example response (token values shortened):

```json
{
  "access_token": "eyJraWQiOi...",
  "refresh_token": "3f...",
  "id_token": "eyJraWQiOi...",
  "token_type": "Bearer",
  "expires_in": 900,
  "scope": "openid profile email offline_access"
}
```

## 5. Tokens and claims

Access tokens and ID tokens are signed RS256 JWTs. Validate them with the public keys from
`/oauth2/jwks`.

| Claim | Meaning |
|---|---|
| `iss` | SSO issuer; reject a different issuer |
| `sub` | Immutable SSO user UUID; use this as the primary local mapping key |
| `aud` | OAuth client ID; validate it for your application |
| `iat`, `exp`, `jti` | Standard JWT claims |
| `preferred_username` | GroundOps username |
| `name` | Display name |
| `email`, `email_verified` | When the employee has an email |
| `roles` | SSO role codes, including `GROUNDOPS_*` application roles |
| `sid` | Central SSO session UUID |
| `scope` | Authorized scopes |
| `employee_code` | GroundOps GreytHR/employee code when present |
| `department` | GroundOps unit/L2 name |
| `designation` / `role_name` | GroundOps role name |
| `groundops_role_id` | GroundOps `RoleId` |
| `tenant_id`, `tenant_name` | GroundOps tenant values when present |
| `l1_id`, `l1_name` … `l5_id`, `l5_name` | GroundOps GEO hierarchy |
| `phone_number` | Mobile number when present |
| `account_status` | SSO account status |

`GET /userinfo` returns the full profile, roles and GEO hierarchy. `GET /api/v1/auth/me`
returns the same information in a structured JSON object. GEO values are present when they
exist in the GroundOps employee record; they are omitted/empty when GroundOps has no value.

Never use `preferred_username` as an immutable database key. Use `sub`, and keep a mapping to
the GroundOps employee identifier if needed.

## 6. Refresh tokens

Request `offline_access` and use the refresh token grant:

```http
POST {issuer}/oauth2/token
Authorization: Basic base64({client_id}:{client_secret})
Content-Type: application/x-www-form-urlencoded

grant_type=refresh_token
&refresh_token={refresh_token}
```

Refresh tokens rotate. Store only the latest returned refresh token. Reusing an old rotated
refresh token is treated as a security incident: the token family and the user's SSO session
are revoked.

## 7. UserInfo

```http
GET {issuer}/userinfo
Authorization: Bearer {access_token}
```

Example response:

```json
{
  "sub": "5b2c...",
  "preferred_username": "employee001",
  "name": "Employee One",
  "roles": ["GROUNDOPS_FIELD_OFFICER"],
  "employee_code": "GH123",
  "department": "West 1",
  "designation": "Field Officer",
  "groundops_role_id": "RL000002",
  "l1_id": "L1001",
  "l1_name": "India",
  "l2_id": "L2002",
  "l2_name": "West 1",
  "l3_id": "L30009",
  "l3_name": "Indore",
  "l4_id": "L400071",
  "l4_name": "Biaora",
  "l5_id": "L50362",
  "l5_name": "BIAORA",
  "tenant_id": "...",
  "tenant_name": "...",
  "sid": "..."
}
```

Values such as email, mobile, tenant and GEO nodes are included when GroundOps contains them.
When the employee-master GEO fields are blank, the service falls back to the latest attendance
record for that employee. For example, `RIslam` has a role and designation and only L1 `INDIA`
in the latest attendance data; L2-L5 are empty.

## 8. Logout

### Browser / RP-initiated logout

Redirect the browser to:

```http
GET {issuer}/connect/logout
    ?id_token_hint={id_token}
    &post_logout_redirect_uri={registered_post_logout_uri}
    &state={optional_state}
```

The post-logout URI must have been registered. The SSO session and refresh tokens are revoked.
Back-channel logout is attempted for registered clients that supply a back-channel logout URI.

### API logout

```http
POST {issuer}/api/v1/auth/logout
Authorization: Bearer {access_token}
```

This revokes the current central SSO session and associated refresh tokens. Use
`POST /api/v1/auth/logout-all` to revoke every session for the user.

Already-issued self-contained JWTs may remain valid for their short remaining lifetime on
resource servers that do not perform an online session check. Configure a short access-token
TTL and/or use introspection for sensitive APIs.

## 9. Current-user API

```http
GET {issuer}/api/v1/auth/me
Authorization: Bearer {access_token}
```

Example response (abridged):

```json
{
  "user": {
    "id": "5b2c...",
    "username": "employee001",
    "displayName": "Employee One",
    "status": "ACTIVE",
    "roles": ["GROUNDOPS_FIELD_OFFICER"],
    "employeeCode": "GH123",
    "department": "West 1",
    "designation": "Field Officer",
    "groundopsRoleId": "RL000002",
    "tenantId": "...",
    "tenantName": "...",
    "l1Id": "L1001", "l1Name": "India",
    "l2Id": "L2002", "l2Name": "West 1",
    "l3Id": "L30009", "l3Name": "Indore",
    "l4Id": "L400071", "l4Name": "Biaora",
    "l5Id": "L50362", "l5Name": "BIAORA"
  },
  "sessionId": "b8e1...",
  "mfa": {
    "enabled": false,
    "locked": false,
    "remainingRecoveryCodes": 10
  }
}
```

## 10. Spring Boot resource server

For a REST API that accepts SSO access tokens:

```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: https://groundops.example.com
```

If discovery must not be resolved at startup:

```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          jwk-set-uri: https://groundops.example.com/oauth2/jwks
          issuer-uri: https://groundops.example.com
```

Map the `roles` claim to authorities according to your application's authorization model.
Validate the audience when the resource server is intended for one client only.

## 11. Spring Boot OIDC web application

```yaml
spring:
  security:
    oauth2:
      client:
        registration:
          sso:
            client-id: ${SSO_CLIENT_ID}
            client-secret: ${SSO_CLIENT_SECRET}
            authorization-grant-type: authorization_code
            redirect-uri: "{baseUrl}/login/oauth2/code/sso"
            scope: openid,profile,email,offline_access
        provider:
          sso:
            issuer-uri: https://groundops.example.com
```

Spring Security generates the PKCE verifier/challenge and state values for the authorization
code flow.

## 12. React / browser applications

Preferred production design: use a secure backend-for-frontend (BFF) that keeps tokens in
HttpOnly, Secure, SameSite cookies. The browser must not hold a confidential client secret.

If the React application is registered as a `PUBLIC_CLIENT`:

- Use a maintained OIDC client library that implements Authorization Code + PKCE.
- Store the PKCE verifier and state in a short-lived, protected storage location.
- Keep the access token in memory where possible.
- Do not use localStorage as the default token store.
- Use the exact registered redirect URI; fragments are not allowed.
- Send the access token only to resource servers over HTTPS.

The SSO service's CORS allowlist must contain the application origin before direct browser
calls are permitted. Do not use wildcard origins with credentials.

## 13. Mobile and React Native

Register the application as a `PUBLIC_CLIENT` with a custom or universal redirect URI supported
by your platform's OIDC library. PKCE is mandatory. Do not ship a client secret. Store refresh
tokens in the platform secure storage (Keychain/Keystore), not in plain preferences or
JavaScript storage.

## 14. Token validation checklist

- [ ] Fetch keys only from the configured issuer's JWKS endpoint.
- [ ] Require RS256; reject unexpected algorithms.
- [ ] Validate `iss`, `exp`, signature and, where applicable, `aud`.
- [ ] Map the stable `sub` claim to the local user record.
- [ ] Treat `preferred_username` as display/login information, not the primary key.
- [ ] Reject inactive or locally suspended users when the application maintains local state.
- [ ] Handle key rotation by refreshing JWKS when an unknown `kid` is seen.
- [ ] Do not log access tokens, refresh tokens, ID tokens, authorization codes or passwords.

## 15. Common OAuth errors

| Error | Meaning |
|---|---|
| `invalid_request` | Missing/invalid parameter, redirect URI or PKCE values |
| `invalid_client` | Bad client credentials or an inactive client |
| `invalid_grant` | Bad/expired/used code or refresh token |
| `invalid_scope` | Scope not registered for the client |
| `invalid_token` | Bearer token invalid or session revoked |
| `unauthorized_client` | Client is not allowed to use that grant |

API errors use RFC 7807 Problem Details with `title`, `status`, `detail`, `code` and
`instance`.

## 16. Verified behavior

The following have been exercised against the running service:

- Authorization Code + PKCE with a public/confidential client
- ID token and access token issuance
- RS256 validation through JWKS
- UserInfo
- Token refresh with rotation
- Refresh-token reuse rejection and session revocation
- Second application reusing an existing SSO session without a password prompt
- Existing GroundOps employee credentials authenticating successfully
- Invalid password, unknown username and inactive employee rejection
