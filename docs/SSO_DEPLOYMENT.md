# GroundOps SSO production deployment

Public base URL:

```text
https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net
```

## Before pushing to `main`

The Azure pipeline deploys `main` to the `groundops-i2v` App Service. Configure
the App Service first, then push the SSO branch.

### Azure App Service settings

Set these in Azure Portal -> App Service -> Environment variables. Keep secrets
in Azure App Service settings or Key Vault; never commit them.

```env
SSO_ISSUER=https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net
SSO_COOKIE_SECURE=true
SSO_COOKIE_SAME_SITE=lax

SSO_SECRETS_MASTER_KEY=<existing master key from backend/.env>
SSO_GROUNDOPS_CLIENT_ID=groundops
SSO_GROUNDOPS_CLIENT_SECRET=<existing GroundOps client secret>
SSO_GROUNDOPS_REDIRECT_URIS=https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net/callback,http://localhost:5173/callback,http://127.0.0.1:5173/callback
SSO_GROUNDOPS_POST_LOGOUT_URIS=https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net/,http://localhost:5173/,http://127.0.0.1:5173/
SSO_BOOTSTRAP_GROUNDOPS_ENABLED=true

GROUNDOPS_ENABLED=true
CORS_ALLOWED_ORIGINS=https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net
```

`SSO_BOOTSTRAP_GROUNDOPS_ENABLED=true` makes the application add the configured
redirect URIs to the existing GroundOps client at startup. It does not remove
existing local redirect URIs.

The existing `SSO_SECRETS_MASTER_KEY` must stay unchanged if the database already
contains encrypted SSO signing keys or MFA secrets. The GroundOps client secret
must match the secret stored for the `groundops` OAuth client.

### Pipeline

`azure-pipelines.yml` builds the frontend with:

```text
VITE_SSO_ISSUER=https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net
VITE_SSO_CLIENT_ID=groundops
VITE_SSO_REDIRECT_URI=https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net/callback
```

The React fallback also uses the browser origin in production, so the build does
not fall back to `localhost`.

### Database and runtime

- Back up the Azure SQL database before deployment.
- Confirm the App Service runtime is Java 25.
- Keep `FLYWAY_ENABLED=true` and `FLYWAY_TABLE=sso_flyway_schema_history`.
- Confirm `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `AUTH_JWT_SECRET`, and
  `AUTH_JWT_ENFORCE` are present in App Service settings.
- Review any test SSO users/sessions if the local and production databases are
  shared.

## Verify after deployment

```text
https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net/.well-known/openid-configuration
```

The response must contain:

```json
"issuer": "https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net"
```

Then verify:

1. Normal Admin login at the React `/login` page.
2. SSO Admin login at `/sso/login` with the `Admin` account.
3. Redirect back to `/callback` and access to the attendance workspace.
4. One external test application using its own registered callback.
5. Expense workspace and `/expense`.

## Share with other teams

```text
Issuer:
https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net

Discovery:
https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net/.well-known/openid-configuration
```

Register a separate OIDC client for each external website. Use `ALL_EMPLOYEES`
for an employee-wide website or `SELECTED_EMPLOYEES` for per-user grants.
The GroundOps SSO entry uses `ALL_EMPLOYEES`; the Attendance module remains
Admin-only.

Send client secrets separately through a secure channel. Never share the
`groundops` client secret, the SSO administrator token, database credentials, or
the `.env` file.
