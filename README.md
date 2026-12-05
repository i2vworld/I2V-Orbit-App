# GroundOps Field Operations Management System

A multi-module GroundOps operations system—not an attendance-only application. It brings together Attendance, Activities, Demos, Maps, Admin and related field workflows in one workspace. The React 19/Vite frontend is backed by a Spring Boot 3.5/Java 25 API and the existing Azure SQL database configured at runtime. GroundOps business tables are not migrated; the embedded SSO module owns only its additive `sso_*` / `oauth2_*` tables and a separate Flyway history table.

## Workspace features

- **Home** — live attendance and activity overview, snapshot and module links.
- **Attendance** — day view, hierarchy, employee filters, summaries and Excel exports.
- **Corrections, Leaves and Night Halt** — date/search filters, detail views and paging over the existing SQL tables.
- **Activities** — activity feed and analysis with date, type, brand, crop and geography filters.
- **Demo** — CP and Seed demo portfolio, status and efficacy summaries, product/crop/geography breakdowns, Growers list and Excel exports.
- **Maps** — date-filtered CP demo, Seed demo, Activities and Growers layers; clusters, source filters, spend/reach insights and budget simulator.
- **Admin** — user management, roles, directory, products, geo, lookups, modules and features. User/catalog saves update existing tables; the project does not change the schema.
- **Expense and HO Supplies** — currently placeholders.

### Page routes

| Route | Page |
|---|---|
| `/login` | GroundOps admin sign-in (React) |
| `/sso/login` | Central SSO sign-in form |
| `/sso` | SSO account page |
| `/` | Home overview |
| `/attendance` | Daily attendance and hierarchy |
| `/attendance/corrections` | Attendance correction queue |
| `/attendance/leaves` | Leave register |
| `/attendance/night-halt` | Night halt register |
| `/activities` | Activity feed and analysis |
| `/demo` | Field Trial Intelligence, demo records, growers and crops |
| `/map` | Activity/demo/grower map and Spend Insights |
| `/admin` | User management and admin catalogs |
| `/expense`, `/hr-supplies` | Placeholders |

Attendance, activity, demo and map reporting data are read-only. Admin user and catalog forms use the existing Admin write endpoints.

## Authentication and API security

The GroundOps SSO entry is available to every active employee. The Attendance and Admin modules are Admin-only; non-Admin users can sign in but receive an access-denied page or HTTP 403 when they open those modules. The login page offers GroundOps SSO for employees and a normal Admin username/password form. The `POST /api/auth/login` endpoint remains Admin-only for API/Swagger sign-in. The password is not returned. The current legacy `Password` column is compared using its stored format; this feature does not migrate or rewrite passwords.

When `AUTH_JWT_ENFORCE=true` (the default), all `/api/**` endpoints except login and CORS preflight require `Authorization: Bearer <token>`. Attendance and Admin APIs additionally require the `Admin` or `Administrator` role. The JWT lifetime defaults to four hours. The frontend stores the token with the profile and attaches it to API requests.

**JWT signing key is required.** Set `AUTH_JWT_SECRET` to a random value of at least 32 characters. If enforcement is on and the key is missing, login and protected API calls return HTTP 503 rather than running without token validation. Never commit the signing key.

### Swagger / OpenAPI

With the backend running, open **http://localhost:8080/swagger-ui/index.html**. Use the group selector at the top:

- **GroundOps Attendance API** — `http://localhost:8080/swagger-ui/index.html?urls.primaryName=groundops`
  This contains `POST /api/auth/login` and the existing GroundOps endpoints.
- **SSO / Identity API** — `http://localhost:8080/swagger-ui/index.html?urls.primaryName=sso`
  This contains the `/api/v1/**` SSO management and self-service endpoints.

To try protected GroundOps APIs:

1. Call `POST /api/auth/login` with a database username and password.
2. Copy `accessToken` from the response.
3. Click **Authorize** and paste the token without the `Bearer ` prefix; Swagger adds it.
4. Try the protected endpoints.

OpenAPI JSON for the GroundOps group is at `/v3/api-docs/groundops`; the combined document is still at `/v3/api-docs`. The GroundOps login operation is public; all other GroundOps API operations document Bearer authentication.

For the embedded SSO control plane, open `http://localhost:8080/swagger-ui/index.html?urls.primaryName=sso` or fetch `/v3/api-docs/sso`. The standard OIDC endpoints are documented in [`docs/SSO_API.md`](docs/SSO_API.md) and in the discovery document.

## Embedded SSO / OpenID Connect

The SSO / OIDC provider runs inside this backend on the same port and datasource as
GroundOps. There is no separate identity-service process to deploy.

- SSO sign-in page: `http://localhost:8080/sso/login`
- Discovery: `http://localhost:8080/.well-known/openid-configuration`
- SSO Swagger group: `http://localhost:8080/swagger-ui/index.html?urls.primaryName=sso`
- SSO OpenAPI JSON: `http://localhost:8080/v3/api-docs/sso`
- Application integration guide: [`docs/SSO_INTEGRATION_GUIDE.md`](docs/SSO_INTEGRATION_GUIDE.md)
- SSO administrator guide: [`docs/SSO_ADMIN_GUIDE.md`](docs/SSO_ADMIN_GUIDE.md)
- Full integration contract: [`docs/SSO_API.md`](docs/SSO_API.md)

The React website SSO settings are `VITE_SSO_ISSUER`, `VITE_SSO_CLIENT_ID` and
`VITE_SSO_REDIRECT_URI`. The existing GroundOps login (`POST /api/auth/login`) and `/api/**` JWT enforcement are
unchanged. The website also shows **Sign in with GroundOps SSO**; the browser uses the
authorization-code flow and the backend exchanges the one-time code at
`/api/auth/sso/exchange`, returning the existing GroundOps JWT. The OIDC client secret
stays on the backend. SSO management APIs live under `/api/v1/**`, and protocol endpoints
live under `/oauth2/**`, `/.well-known/**`, `/userinfo` and `/connect/**`.

The GroundOps SSO application uses `ALL_EMPLOYEES` access, while the Attendance and
Admin modules enforce Admin-only authorization inside the application. Other registered
OIDC applications can use `SELECTED_EMPLOYEES` when access must be granted user by user.
Unauthorized application requests return `error=access_denied`.

## HR user-change email

After a user insert or update commits successfully, the backend asynchronously sends a standard notification to the configured recipient. The message contains the user’s name, username, action and changed fields; it never includes a password.

- `POST /api/admin/users` — user added.
- `PUT /api/admin/users/{id}` — user edited, activated or deactivated.
- `PUT /api/admin/users/{id}/password` — password reset; does not trigger a notification.

Email is sent through SMTP with STARTTLS. `USER_CHANGE_EMAIL_ENABLED` defaults to `false`; set it to `true` only when SMTP is configured. The current recipient default is `hr@i2vworld.com`. SMTP credentials belong in a local ignored `.env` or Azure App Settings, never in Git.

## Run locally (Windows PowerShell)

### Backend

1. Copy `backend/.env.example` to `backend/.env`.
2. Configure `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` for your SQL Server/Azure SQL connection. `backend/start-azure.ps1` loads this file.
3. Generate a random JWT signing key (at least 32 characters) and set `AUTH_JWT_SECRET` in `backend/.env`. Leave `AUTH_JWT_ENFORCE=true`.
   For embedded SSO, also set `SSO_ISSUER=http://localhost:8080`, a backed-up
   `SSO_SECRETS_MASTER_KEY` (at least 32 characters), the bootstrap admin
   username/password, and `GROUNDOPS_ENABLED=true`. The SSO module reuses `DB_URL`
   and the primary connection pool; do not start `identity-service` separately.
4. For local user-change email, configure SMTP settings in `backend/.env`; set `USER_CHANGE_EMAIL_ENABLED=true` after the mail service is ready. Use an app password or SMTP secret, not a normal account password when the provider requires app passwords.
5. Start the backend:

```powershell
Set-Location "C:\Users\I2VDEV03\Desktop\Attendance Module\AttendanceManagementSystem\backend"
.\mvnw.cmd test
powershell -ExecutionPolicy Bypass -File .\start-azure.ps1
```

The backend listens on `http://localhost:8080`.

### Frontend

In a second terminal:

```powershell
Set-Location "C:\Users\I2VDEV03\Desktop\Attendance Module\AttendanceManagementSystem\frontend"
npm ci
npm run dev
```

Open **http://localhost:5173**. The login screen uses `frontend/public/login_bg.jpg`; the rest of the workspace uses the selected theme background.

## Environment settings

### Backend / Azure App Service

Add these in Azure Portal → **App Services** → `groundops-i2v` → **Settings → Environment variables → App settings**. Save and restart the App Service after changes.

| Setting | Purpose |
|---|---|
| `DB_URL` | Azure SQL JDBC URL |
| `DB_USERNAME`, `DB_PASSWORD` | SQL credentials (if not using managed identity) |
| `AUTH_JWT_SECRET` | Random JWT signing key, minimum 32 characters |
| `AUTH_JWT_ENFORCE` | `true` to require Bearer JWT on API requests |
| `USER_CHANGE_EMAIL_ENABLED` | `true` to send HR mail after user changes |
| `USER_CHANGE_EMAIL_RECIPIENT` | Recipient; defaults to `hr@i2vworld.com` |
| `USER_CHANGE_EMAIL_FROM` | Sender address; defaults to `SMTP_USER` |
| `SMTP_HOST`, `SMTP_PORT` | SMTP server; for Gmail, `smtp.gmail.com` and `587` |
| `SMTP_USER`, `SMTP_PASS` | SMTP mailbox and secret/app password |
| `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS` | SMTP authentication and STARTTLS; normally both `true` |
| `CORS_ALLOWED_ORIGINS` | Allowed browser origins when frontend and backend use different origins |
| `SSO_ISSUER` | Public HTTPS issuer, exactly `https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net` |
| `SSO_COOKIE_SECURE` | `true` on HTTPS |
| `SSO_COOKIE_SAME_SITE` | `lax` |
| `SSO_SECRETS_MASTER_KEY` | Existing backed-up SSO master key (required to read encrypted signing keys/MFA secrets) |
| `SSO_GROUNDOPS_CLIENT_ID` | `groundops` |
| `SSO_GROUNDOPS_CLIENT_SECRET` | Existing GroundOps OIDC client secret |
| `SSO_GROUNDOPS_REDIRECT_URIS` | `https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net/callback` plus any local callback URIs you want to keep |
| `SSO_GROUNDOPS_POST_LOGOUT_URIS` | `https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net/` |
| `GROUNDOPS_ENABLED` | `true` |
| `SNAPSHOT_DIR`, `SNAPSHOT_TTL_MS`, `SNAPSHOT_REFRESH_MS` | Snapshot cache folder, lifetime and refresh interval |

Do not put passwords, SMTP secrets or `AUTH_JWT_SECRET` in this README, `.env.example`, application properties, or pipeline YAML. Keep secrets in ignored `backend/.env` for local use and Azure App Settings/Key Vault for deployment.

The Azure pipeline is in `azure-pipelines.yml`. It triggers on **`main`**, builds the frontend, packages it into the Spring Boot JAR and deploys to the `groundops-i2v` App Service. Configure the Azure JWT, SMTP and SSO App Settings before deploying this version. The pipeline builds the frontend with the public issuer `https://groundops-i2v-dmeycteahfa6hqfs.southindia-01.azurewebsites.net`; keep that value in sync with `SSO_ISSUER`.

## API overview

Base URL locally: `http://localhost:8080/api`. Except `POST /auth/login` and CORS preflight, endpoints require a Bearer token when JWT enforcement is enabled.

| Area | Endpoints |
|---|---|
| Authentication | `POST /auth/login` |
| Attendance | `/attendance/meta`, `/units`, `/squads`, `/territories`, `/records`, `/summary`, `/employee-stats`, `/users`, `/user-roles` |
| Attendance requests | `/attendance/corrections`, `/attendance/leaves`, `/attendance/night-halt` |
| Activities | `/activities/meta`, `/activities`, `/activities/summary`, `/activities/map` |
| Demo | `/demos/summary` |
| Admin reads | `/admin/brands`, `/lookup-categories`, `/lookup-items`, `/users`, `/user-roles`, `/roles`, `/modules`, `/features`, `/geo` |
| Admin writes | `POST`/`PUT` under `/admin/users`, `/roles`, `/brands`, `/geo`, `/lookup-categories`, `/lookup-items`, `/modules`, `/features` |

Dates use `yyyy-MM-dd`. The API returns validation and application errors as Problem Details JSON.

## Data and performance

- Reporting reads from the existing `dbo.Attendence`, `dbo.AttendenceTickets`, `dbo.Leaves`, `dbo.GeneralActivities`, `dbo.Demos`, `dbo.SeedDemos` and `dbo.FarmerRegistration` tables.
- The map aggregates four sources into CP demo, Seed demo, Activities and Growers layers.
- Read-only snapshots and common default map/feed views are cached in the backend. `SNAPSHOT_REFRESH_MS` defaults to ten minutes; `SNAPSHOT_TTL_MS` defaults to five minutes.
- The legacy reporting tables are unindexed text exports. Uncached arbitrary date/filter combinations can take longer than cached default views.
- No schema or index changes are made by this application. Admin forms only write to the existing tables they manage.

## Tests and builds

```powershell
# Backend tests
Set-Location "C:\Users\I2VDEV03\Desktop\Attendance Module\AttendanceManagementSystem\backend"
.\mvnw.cmd test

# Frontend production build
Set-Location "C:\Users\I2VDEV03\Desktop\Attendance Module\AttendanceManagementSystem\frontend"
npm ci
npm run build
```

Backend tests use H2 and do not connect to Azure SQL or send email. The frontend build emits a Vite warning about the main JavaScript chunk exceeding 500 kB; the build still completes successfully.
