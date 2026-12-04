# GroundOps SSO integration guide

This guide is for the team connecting a website or application to GroundOps SSO.
It covers the information you will receive, the OIDC flow, token validation,
claims, access rules, and testing.

## 1. Information you will receive

Your GroundOps SSO administrator registers your application and sends you:

```text
Issuer:
https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net

Discovery:
https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net/.well-known/openid-configuration

Client ID:
<your application client ID>

Redirect URI:
<your exact registered callback URL>

Scopes:
openid profile email offline_access
```

If your application is a server-side/confidential client, the client secret is
sent separately through a secure channel. A browser-only application uses a
public client with PKCE and must not receive a client secret.

The `groundops` client is reserved for the GroundOps website. Every external
application receives its own client ID and, when applicable, its own secret.

## 2. Discovery and endpoints

Read the endpoints from the discovery document:

| Endpoint | URL |
|---|---|
| Authorization | `{issuer}/oauth2/authorize` |
| Token | `{issuer}/oauth2/token` |
| JWKS | `{issuer}/oauth2/jwks` |
| UserInfo | `{issuer}/userinfo` |
| Revocation | `{issuer}/oauth2/revoke` |
| Introspection | `{issuer}/oauth2/introspect` |
| End session / logout | `{issuer}/connect/logout` |

Use the exact issuer returned by discovery. Do not use an IP address, a
different hostname, or a URL with a trailing slash.

## 3. Client type

### Browser SPA

Use a public client:

- Authorization Code flow
- PKCE with `S256`
- No client secret in browser code
- Add your exact origin to the SSO CORS configuration

### Server-side application

Use a confidential client:

- Authorization Code flow with PKCE
- Keep the client secret on the server
- Exchange the code from the server whenever possible

## 4. Authorization Code + PKCE flow

### Step 1 — Generate state and PKCE values

Generate a random:

```text
state
nonce
code_verifier
```

Compute:

```text
code_challenge = BASE64URL(SHA256(ASCII(code_verifier)))
```

Store `state`, `nonce`, and `code_verifier` in the browser session or server
session. Do not expose the verifier in the callback URL.

### Step 2 — Redirect the browser

```text
{issuer}/oauth2/authorize
  ?response_type=code
  &client_id=<your-client-id>
  &redirect_uri=<your-registered-redirect-uri>
  &scope=openid%20profile%20email%20offline_access
  &state=<state>
  &nonce=<nonce>
  &code_challenge=<challenge>
  &code_challenge_method=S256
```

GroundOps sends the browser to its central SSO login page. After login and any
required MFA, it returns to the exact registered redirect URI.

### Step 3 — Validate the callback

- Reject the callback when `state` does not match the saved value.
- Confirm `error` is absent.
- Confirm `code` is present.
- Use the same `redirect_uri` for the token request.

If the result is:

```text
error=access_denied
```

the account authenticated successfully but is not allowed by the application
access policy. Do not retry the token exchange; no code was issued.

### Step 4 — Exchange the code

Confidential client:

```http
POST {issuer}/oauth2/token
Content-Type: application/x-www-form-urlencoded

grant_type=authorization_code
&code=<code>
&redirect_uri=<registered-redirect-uri>
&client_id=<client-id>
&client_secret=<client-secret>
&code_verifier=<code-verifier>
```

Public SPA client:

```text
Omit client_secret.
```

Example response:

```json
{
  "access_token": "...",
  "id_token": "...",
  "refresh_token": "...",
  "token_type": "Bearer",
  "expires_in": 900
}
```

### Step 5 — Validate tokens

- Verify the ID token signature using `{issuer}/oauth2/jwks`.
- Verify the issuer is exactly `{issuer}`.
- Verify the audience contains your client ID.
- Verify `exp`, `iat`, and `nonce`.
- Validate the access token before using it.
- Call `/userinfo` with `Authorization: Bearer <access_token>` when you need
  current profile data.

### Step 6 — Refresh tokens

```http
POST {issuer}/oauth2/token
Content-Type: application/x-www-form-urlencoded

grant_type=refresh_token
&refresh_token=<latest-refresh-token>
&client_id=<client-id>
&client_secret=<client-secret>
```

Refresh tokens rotate. Replace the stored token with the newest token from every
refresh response.

### Step 7 — Logout

Use the discovery `end_session_endpoint`. Send a registered
`post_logout_redirect_uri` when you want to return the user to your application.

## 5. Claims

The ID token, access token, and `/userinfo` can contain:

```text
sub, preferred_username, name, given_name, family_name,
email, email_verified, phone_number,
employee_code, department, designation, role_name,
groundops_role_id, tenant_id, tenant_name,
l1_id/l1_name ... l5_id/l5_name,
roles, account_status, sid, updated_at
```

Use `sub` as the stable employee identifier. Map the application's own
authorization from the claims; do not use `roles` alone as the only access
control.

## 6. Application access modes

The GroundOps SSO administrator configures one of these modes:

| Mode | Behavior |
|---|---|
| `ALL_EMPLOYEES` | Any active employee can sign in |
| `SELECTED_EMPLOYEES` | Only users with an active application grant can sign in |
| `ADMIN_ONLY` | Only GroundOps Admin/Administrator roles; used by the attendance workspace |

An employee who is not allowed by the configured mode receives
`error=access_denied` on the callback.

## 7. CORS

For a browser SPA, the exact application origin must be allowed by the SSO CORS
configuration. The authorization redirect is a normal browser navigation, but
the token and UserInfo calls are API requests.

Never put a confidential client secret in browser JavaScript.

## 8. Common errors

| Error | Meaning |
|---|---|
| `invalid_client` | Wrong client ID or secret |
| `invalid_grant` | Expired/reused code, wrong redirect URI, or PKCE mismatch |
| `invalid_scope` | Scope not allowed for the client |
| `redirect_uri_mismatch` | Callback is not registered exactly |
| `access_denied` | Account is not allowed by the application access mode |
| CORS error | Browser origin is missing from the SSO CORS configuration |
| Login loop | An existing SSO session is signed in as another user; sign out or use incognito |

## 9. Test checklist

1. Discovery returns the correct public HTTPS issuer.
2. Authorization redirects to the GroundOps SSO login page.
3. Callback contains `code` and the same `state`.
4. Token exchange succeeds.
5. ID token signature, issuer, audience, and expiry validate.
6. `/userinfo` returns the expected employee.
7. Refresh rotation works.
8. Logout returns to the registered post-logout URI.
9. An unauthorized account receives `access_denied`.
10. An authorized `ALL_EMPLOYEES` account signs in successfully.

## 10. Security rules

- Keep the client secret out of source control, chat, and browser code.
- Use HTTPS for every non-local redirect URI.
- Do not add wildcard redirect URIs.
- Do not access the GroundOps database directly.
- Do not use the GroundOps website endpoint `/api/auth/sso/exchange`; it is a
  backend-for-frontend endpoint for the GroundOps website only.
- Use the standard `/oauth2/token` endpoint from discovery.
