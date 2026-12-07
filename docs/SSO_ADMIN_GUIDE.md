# GroundOps SSO administrator guide

This is the internal guide for managing the embedded SSO service in the
GroundOps backend. Send `docs/SSO_INTEGRATION_GUIDE.md` to an application team;
keep this document for SSO administration and operations.

## 1. Current production endpoints

```text
GroundOps application:
https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net/

GroundOps React login:
https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net/login

Central SSO login:
https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net/sso/login

SSO account page:
https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net/sso

Issuer:
https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net

Discovery:
https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net/.well-known/openid-configuration

Swagger:
https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net/swagger-ui/index.html?urls.primaryName=sso
```

The SSO service is embedded in the GroundOps backend and shares its datasource.
Do not deploy `identity-service` separately.

## 2. Register an application

Ask the application team for:

```text
Application name:
Application code:
Client type: PUBLIC_CLIENT or CONFIDENTIAL_CLIENT
Redirect URI(s):
Post-logout redirect URI(s):
Access mode: ALL_EMPLOYEES or SELECTED_EMPLOYEES
Environment:
Technical contact:
```

Redirect URIs must be exact. HTTPS is required outside localhost. Wildcards are
not allowed.

Register through Swagger or:

```http
POST /api/v1/applications
Authorization: Bearer <SSO admin token>
Content-Type: application/json
```

```json
{
  "applicationName": "Example Website",
  "applicationCode": "EXAMPLE_WEBSITE",
  "applicationType": "CONFIDENTIAL_CLIENT",
  "accessMode": "ALL_EMPLOYEES",
  "description": "Employee website",
  "redirectUris": [
    "https://app.example.com/auth/callback"
  ],
  "postLogoutRedirectUris": [
    "https://app.example.com/"
  ],
  "scopes": ["openid", "profile", "email", "offline_access"],
  "grantTypes": ["authorization_code", "refresh_token"],
  "accessTokenTtlSeconds": 900,
  "refreshTokenTtlSeconds": 2592000,
  "idTokenTtlSeconds": 900,
  "requireConsent": false
}
```

The response contains `clientId` and `clientSecret`. The secret is returned only
once. Send it separately through a secure channel; never put it in the
integration guide, source control, or a browser application.

Use `PUBLIC_CLIENT` for a browser SPA. It uses PKCE and has no client secret.

## 3. Access modes

| Mode | Use |
|---|---|
| `ALL_EMPLOYEES` | Every active employee may sign in |
| `SELECTED_EMPLOYEES` | Only explicitly granted users may sign in |
| `ADMIN_ONLY` | Applications that should allow only Admin/Administrator roles |

For selected access:

```http
PUT /api/v1/users/{userId}/application-access
Authorization: Bearer <SSO admin token>
Content-Type: application/json
```

```json
{
  "applicationId": "<application UUID>",
  "status": "ACTIVE"
}
```

The GroundOps SSO entry uses `ALL_EMPLOYEES`, so every active employee can sign
in. The Attendance module itself remains Admin-only; a non-Admin employee who
opens an Attendance route receives the application access-denied page or an HTTP
403. This is expected, not a password failure.

## 4. Send to the application team

Send:

```text
Issuer
Discovery URL
Client ID
Registered redirect URI
Scopes
Access mode
docs/SSO_INTEGRATION_GUIDE.md
```

Send the client secret separately only for a confidential client.

Never send:

- the `groundops` client secret
- the SSO administrator token
- database credentials
- `SSO_SECRETS_MASTER_KEY`
- the `.env` file

## 5. Redirect URIs

The GroundOps client is seeded with local development URIs and the production
backup URI. The SSO bootstrap can add configured redirect URIs at startup when
`SSO_BOOTSTRAP_GROUNDOPS_ENABLED=true`.

For other applications, manage redirect URIs through:

```http
PUT /api/v1/applications/{applicationId}/redirect-uris
Authorization: Bearer <SSO admin token>
Content-Type: application/json
```

```json
{
  "redirectUris": [
    "https://app.example.com/auth/callback"
  ],
  "postLogoutRedirectUris": [
    "https://app.example.com/"
  ]
}
```

Keep every URI exact. Test both the authorization request and token exchange
with the same URI.

## 6. Azure App Service settings

Confirm these in App Service -> Environment variables:

```env
SSO_ISSUER=https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net
SSO_COOKIE_SECURE=true
SSO_COOKIE_SAME_SITE=lax
SSO_SECRETS_MASTER_KEY=<existing key>
SSO_GROUNDOPS_CLIENT_ID=groundops
SSO_GROUNDOPS_CLIENT_SECRET=<existing secret>
SSO_GROUNDOPS_REDIRECT_URIS=https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net/callback,http://localhost:5173/callback,http://127.0.0.1:5173/callback
SSO_GROUNDOPS_POST_LOGOUT_URIS=https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net/,http://localhost:5173/,http://127.0.0.1:5173/
SSO_BOOTSTRAP_GROUNDOPS_ENABLED=true
GROUNDOPS_ENABLED=true
CORS_ALLOWED_ORIGINS=https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net
```

Also keep the existing `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`,
`AUTH_JWT_SECRET`, and `AUTH_JWT_ENFORCE` settings.

Do not set `SPRING_DATASOURCE_URL`; it overrides `DB_URL` and previously caused a
managed-identity/password connection-string failure. Keep the clean JDBC URL in
`DB_URL` only.

The current App Service is Java 25. Startup can take about five minutes because
of metadata warm-up. Set:

```env
WEBSITES_CONTAINER_START_TIME_LIMIT=600
```

and enable **Always On** if the plan supports it. Do not repeatedly restart the
service during startup.

## 7. Deployment

`azure-pipelines.yml` triggers on `main`, builds the frontend, copies it into the
Spring Boot JAR, preserves the SSO login assets, packages the JAR, and deploys
to `groundops-i2v`.

The pipeline preserves:

```text
backend/src/main/resources/static/css/login.css
backend/src/main/resources/static/css/sso.css
backend/src/main/resources/static/js/login.js
```

The React app is served at `/`; SSO pages live under `/sso`.

## 8. Verify after deployment

```text
GET /login
GET /sso/login
GET /css/login.css
GET /js/login.js
GET /actuator/health
GET /.well-known/openid-configuration
```

All should return `200`. Discovery must show the public issuer, not localhost.

Test:

1. React Admin login at `/login` using the normal Admin form.
2. SSO Admin login at `/sso/login` using the `Admin` account.
3. Callback and GroundOps workspace.
4. Expense workspace.
5. One external test application.

Accounts such as `I00387`, `RIslam`, and `1WZ012` are non-Admin and can sign in
to GroundOps SSO, but they receive the access-denied page when opening the
Attendance module. To switch accounts, sign out at `/sso` or use incognito; the
callback error page's return button does not clear the SSO session.

Signing out from the GroundOps app clears both the local GroundOps token and the
shared SSO browser session. The next SSO sign-in therefore asks for credentials
again instead of silently reusing the previous SSO session.

## 9. Troubleshooting

### App returns 503 or times out

Check the latest App Service log after:

```text
Running STARTUP_COMMAND
```

Look for the first error after that line. A previous failure was caused by
`SPRING_DATASOURCE_URL` overriding `DB_URL` with
`Authentication=ActiveDirectoryManagedIdentity` while `DB_PASSWORD` was set.
Remove that override and keep `DB_URL` clean.

Startup time can exceed five minutes. Wait for:

```text
Site startup probe succeeded
Started AttendanceManagementApplication
```

If the service is stopped or blocked, use **Start** once and inspect the log.

### SSO page is unstyled

Check:

```text
/css/login.css
/js/login.js
```

If they return `404`, the deployment removed the backend SSO assets. Keep the
pipeline's preserve/restore step.

### access_denied

The authentication succeeded, but the account or application access policy
rejected authorization. Check:

- the account's SSO role
- the application access mode
- the user's application grant for `SELECTED_EMPLOYEES`
- the active SSO session (sign out or use incognito)

### Session duplicate error

`SsoSessionService.create()` uses a locked lookup by the current HTTP session ID
and rotates the HTTP session ID for expired, revoked, or different-user rows.
Keep the unique `spring_session_id` constraint.

## 10. Session and secret maintenance

- Back up `SSO_SECRETS_MASTER_KEY`; losing it makes encrypted signing keys and MFA
  secrets unreadable.
- The GroundOps client secret in Azure must match the database client secret.
- Rotate client secrets through the SSO application API when needed.
- Keep SSO administrator MFA enabled.
- Review `sso_audit_logs`, `sso_login_history`, and active sessions periodically.
- Use `/sso` to sign an administrator out of the SSO session.

## 11. Documentation map

| Document | Audience |
|---|---|
| `docs/SSO_INTEGRATION_GUIDE.md` | Send to an application integration team |
| `docs/SSO_ADMIN_GUIDE.md` | Internal SSO administration and operations |
| `docs/SSO_API.md` | Protocol and management API reference |
| `docs/SSO_DEPLOYMENT.md` | Azure deployment checklist |
