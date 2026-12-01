# OAuth 2.0 / OpenID Connect Integration

## Endpoints

| Endpoint | Description |
|---|---|
| `/.well-known/openid-configuration` | OIDC discovery |
| `/.well-known/oauth-authorization-server` | OAuth authorization-server metadata |
| `/oauth2/authorize` | Authorization Code + PKCE (S256) |
| `/oauth2/token` | Code exchange, refresh rotation, client credentials |
| `/oauth2/jwks` | Public RSA signing keys |
| `/oauth2/revoke` | Token revocation |
| `/oauth2/introspect` | Token introspection |
| `/userinfo` | OIDC UserInfo |
| `/connect/logout` | RP-initiated logout |

The implicit flow and the resource-owner password flow are not enabled.

## Employee login behavior

The browser login accepts the existing GroundOps username and password. The credentials are
verified by the read-only GroundOps adapter; no employee password is stored in the SSO
database. After successful verification the SSO service creates a central session, then
continues with MFA if required and the standard authorization-code exchange.

## Claims

Access and ID tokens contain:

| Claim | Meaning |
|---|---|
| `iss` | Configured SSO issuer |
| `sub` | Immutable SSO user UUID |
| `aud` | OAuth client ID |
| `iat`, `exp`, `jti` | Standard JWT claims |
| `preferred_username` | GroundOps username |
| `name` | Display name |
| `email`, `email_verified` | When the employee has an email |
| `roles` | Current SSO role codes, including `GROUNDOPS_*` roles |
| `sid` | Central SSO session UUID |
| `scope` | Authorized scopes |

`UserInfo` returns the standard OIDC profile claims. Application role codes should be read
from the ID token or access token when role-based authorization is needed.

## Authorization Code + PKCE

```http
GET /oauth2/authorize?response_type=code
  &client_id=groundops
  &redirect_uri=http%3A%2F%2Flocalhost%3A5173%2Fcallback
  &scope=openid%20profile%20email%20offline_access
  &state=<random>
  &code_challenge=<S256 challenge>
  &code_challenge_method=S256
```

```http
POST /oauth2/token
Authorization: Basic base64(client_id:client_secret)
Content-Type: application/x-www-form-urlencoded

grant_type=authorization_code
&code=<authorization_code>
&redirect_uri=http%3A%2F%2Flocalhost%3A5173%2Fcallback
&code_verifier=<verifier>
```

The client must match the registered redirect URI exactly and must send the PKCE verifier.

## Refresh tokens

- Rotation is enabled (`reuseRefreshTokens=false`).
- The service tracks token families and hashes only the refresh token values.
- Reusing a rotated refresh token revokes the family, revokes the authorization and revokes the
  associated SSO session. The token endpoint returns `invalid_grant`.
- Access tokens are short-lived. Revocation after logout is immediate for this service's
  resource server because SSO sessions are checked online. Third-party resource servers that
  validate JWTs offline must honor a short access-token lifetime and/or use introspection.

## Single Sign-On and Single Logout

An existing browser session is reused when the same employee opens a second registered
application. The second application receives a new authorization code without a password
prompt.

- `/api/v1/auth/logout` revokes the current SSO session.
- `/api/v1/auth/logout-all` revokes all sessions, refresh tokens and authorizations.
- `/connect/logout` supports OIDC RP-initiated logout with registered post-logout redirect
  URIs.
- Back-channel logout attempts are sent only to clients with a registered back-channel URI.

## Registered client example

```json
{
  "applicationName": "GroundOps",
  "applicationCode": "GROUNDOPS",
  "applicationType": "CONFIDENTIAL_CLIENT",
  "redirectUris": ["https://groundops.example.com/callback"],
  "postLogoutRedirectUris": ["https://groundops.example.com/"],
  "scopes": ["openid", "profile", "email", "offline_access"],
  "grantTypes": ["authorization_code", "refresh_token"],
  "accessTokenTtlSeconds": 900,
  "refreshTokenTtlSeconds": 28800,
  "idTokenTtlSeconds": 900,
  "requireConsent": false
}
```

Public clients (React, React Native, mobile) must be registered as `PUBLIC_CLIENT`; no client
secret is issued and PKCE is mandatory.

## Verified live flow

The implementation test used a real active GroundOps account:

1. Login with the existing GroundOps password: succeeded.
2. Authorization code + PKCE + state: succeeded.
3. Token exchange: `200`, Bearer access token, refresh token and ID token issued.
4. UserInfo: `200`; `sub`, `preferred_username` and standard claims present.
5. Access token validated by `/api/v1/auth/me`: `200`.
6. A second registered application authorized with the same browser session: `200`, no
   password prompt.
7. Refresh token rotation: `200` with a new refresh token.
8. Old refresh token reuse: `400 invalid_grant`; the session access token then returned `401`.
