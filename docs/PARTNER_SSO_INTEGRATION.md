# GroundOps SSO - Partner integration guide

Use this document when another website or application needs to sign in
employees through GroundOps SSO.

> Production status: verify the discovery document responds with HTTPS before
> sending these instructions to a partner.

## 1. What GroundOps provides

| Item | Value |
|---|---|
| Issuer | `https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net` |
| Discovery document | `https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net/.well-known/openid-configuration` |
| Protocol | OpenID Connect Authorization Code flow |
| PKCE | Required (`S256`) |
| ID token signing | RS256 |
| Token format | JWT access token + JWT ID token |

The partner application must use the standard OIDC endpoints from the
discovery document. It must not access the GroundOps database or the internal
`/api/auth/sso/exchange` endpoint.

## 2. Information the partner must send to GroundOps

Ask the partner for:

```text
Application name:
Application code (uppercase, no spaces):
Client type: PUBLIC_CLIENT (browser/SPA) or CONFIDENTIAL_CLIENT (server-side)
Redirect URI(s):
Post-logout redirect URI(s):
Access mode: ALL_EMPLOYEES or SELECTED_EMPLOYEES
Environment: production / staging / local
Technical contact:
```

Redirect URIs must be exact. HTTPS is required for non-local URLs. Wildcards are
not allowed.

## 3. GroundOps administrator registers the application

Register through the SSO Swagger UI or the SSO application API.

```http
POST /api/v1/applications
Authorization: Bearer <SSO_ADMIN_TOKEN>
Content-Type: application/json
```

Example for a server-side website:

```json
{
  "applicationName": "Partner Website",
  "applicationCode": "PARTNER_WEBSITE",
  "applicationType": "CONFIDENTIAL_CLIENT",
  "accessMode": "ALL_EMPLOYEES",
  "description": "Partner employee portal",
  "redirectUris": [
    "https://partner.example.com/auth/callback"
  ],
  "postLogoutRedirectUris": [
    "https://partner.example.com/"
  ],
  "scopes": ["openid", "profile", "email", "offline_access"],
  "grantTypes": ["authorization_code", "refresh_token"],
  "accessTokenTtlSeconds": 900,
  "refreshTokenTtlSeconds": 2592000,
  "idTokenTtlSeconds": 900,
  "requireConsent": false
}
```

`PUBLIC_CLIENT` is for a browser-only SPA. It must use PKCE and must not receive
a client secret. `CONFIDENTIAL_CLIENT` is for a server-side application and
receives a client secret.

The response contains the `clientId` and `clientSecret` only once. Store the
secret on the partner server, never in browser JavaScript or Git.

### Access modes

| Mode | Meaning |
|---|---|
| `ALL_EMPLOYEES` | Any active employee can sign in |
| `SELECTED_EMPLOYEES` | Only users with an ACTIVE application grant can sign in |
| `ADMIN_ONLY` | GroundOps attendance only; not for partner applications |

For `SELECTED_EMPLOYEES`, grant access through:

```http
PUT /api/v1/users/{userId}/application-access
Authorization: Bearer <SSO_ADMIN_TOKEN>
Content-Type: application/json
```

```json
{
  "applicationId": "<application UUID>",
  "status": "ACTIVE"
}
```

## 4. Send the credentials to the partner

Send the non-secret integration details in one message:

```text
Issuer:
https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net

Discovery:
https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net/.well-known/openid-configuration

Client ID:
<client-id>

Redirect URI:
<exact-registered-redirect-uri>

Access mode:
ALL_EMPLOYEES

Scopes:
openid profile email offline_access
```

Send the `clientSecret` separately through a secure channel. Never send it in
the same message as the rest of the details.

## 5. OIDC endpoints

The partner should read these from discovery rather than hard-code them.

| Endpoint | URL |
|---|---|
| Authorization | `{issuer}/oauth2/authorize` |
| Token | `{issuer}/oauth2/token` |
| JWKS | `{issuer}/oauth2/jwks` |
| UserInfo | `{issuer}/userinfo` |
| Revocation | `{issuer}/oauth2/revoke` |
| Introspection | `{issuer}/oauth2/introspect` |
| End session / logout | `{issuer}/connect/logout` |

## 6. Authorization Code + PKCE flow

### Step 1 - create verifier, challenge and state

Generate a random `code_verifier`, a random `state`, and optionally a `nonce`.
Compute:

```text
code_challenge = BASE64URL(SHA256(ASCII(code_verifier)))
```

Store the verifier, state, and nonce in the session or server memory.

### Step 2 - redirect the browser

```text
{issuer}/oauth2/authorize
  ?response_type=code
  &client_id=<client-id>
  &redirect_uri=<registered-redirect-uri>
  &scope=openid%20profile%20email%20offline_access
  &state=<unguessable-state>
  &nonce=<unguessable-nonce>
  &code_challenge=<challenge>
  &code_challenge_method=S256
```

The user signs in at GroundOps SSO, including MFA if required, and returns to the
registered redirect URI with `code` and `state`.

### Step 3 - validate the callback

- Reject the callback if `state` does not match the value saved before redirect.
- Do not use a missing or unexpected `code`.
- Keep the same `redirect_uri` for the token request.

### Step 4 - exchange the code

Server-side confidential client:

```http
POST {issuer}/oauth2/token
Content-Type: application/x-www-form-urlencoded

grant_type=authorization_code
&code=<code>
&redirect_uri=<registered-redirect-uri>
&client_id=<client-id>
&client_secret=<client-secret>
&code_verifier=<original-verifier>
```

Public SPA client: omit `client_secret`.

The response contains:

```json
{
  "access_token": "...",
  "id_token": "...",
  "refresh_token": "...",
  "token_type": "Bearer",
  "expires_in": 900
}
```

### Step 5 - validate tokens

- Verify the ID token signature against `{issuer}/oauth2/jwks`.
- Verify `iss` equals the exact issuer.
- Verify `aud` contains the registered client ID.
- Verify `exp` and `iat`.
- Verify `nonce` if one was sent.
- Validate the access token before using it for protected resources.
- Call `/userinfo` with `Authorization: Bearer <access_token>` when fresh
  profile data is needed.

### Step 6 - refresh

```http
POST {issuer}/oauth2/token
Content-Type: application/x-www-form-urlencoded

grant_type=refresh_token
&refresh_token=<latest-refresh-token>
&client_id=<client-id>
&client_secret=<client-secret>
```

Refresh tokens rotate. Replace the stored refresh token with the newest token
returned by every refresh response.

### Step 7 - logout

Use the discovery `end_session_endpoint` and send the registered
`post_logout_redirect_uri`. Do not log the user out only from the partner
application; redirect to GroundOps logout when a global logout is intended.

## 7. Available claims

The ID/access tokens and `/userinfo` can contain:

```text
sub, preferred_username, name, given_name, family_name,
email, email_verified, phone_number,
employee_code, department, designation, role_name,
groundops_role_id, tenant_id, tenant_name,
l1_id/l1_name ... l5_id/l5_name,
roles, account_status, sid, updated_at
```

Use `sub` as the stable user identifier. Do not use `roles` alone for
authorization; map the partner application's own permissions explicitly.

## 8. CORS and browser applications

A browser SPA must have its exact origin added to the SSO CORS settings. The
authorization redirect itself is a normal browser navigation; the token and
UserInfo requests are API calls and may be subject to CORS.

Never put a confidential client secret in a browser application. Use a
`PUBLIC_CLIENT` with PKCE or route the code exchange through the partner's
server.

## 9. Test checklist

Before considering integration complete:

1. Discovery URL returns HTTPS URLs and the correct issuer.
2. Unauthenticated access redirects to GroundOps SSO login.
3. `state` is validated.
4. Authorization code exchange succeeds.
5. ID token signature, issuer and audience validate.
6. `/userinfo` returns the expected employee.
7. Refresh token rotation works.
8. Logout redirects to the registered post-logout URI.
9. An unauthorized user gets `access_denied`.
10. An authorized `ALL_EMPLOYEES` user can sign in.

## 10. Common errors

| Error | Meaning / fix |
|---|---|
| `invalid_client` | Wrong client ID or secret; check the environment |
| `invalid_grant` | Code expired, reused, or redirect URI/PKCE verifier mismatch |
| `invalid_scope` | Requested scope not allowed for the client |
| `access_denied` | User is not allowed by the application access mode or has no grant |
| `redirect_uri_mismatch` | The callback URL is not registered exactly |
| Login loop | Existing SSO session is for another user; sign out of SSO or use incognito |
| CORS error | Partner browser origin is missing from SSO CORS settings |

## 11. What GroundOps should never send

- Database credentials
- `SSO_SECRETS_MASTER_KEY`
- The `groundops` client secret
- SSO administrator tokens
- The `.env` file

Each partner must receive a separate client ID and, for confidential clients, a
separate client secret.
