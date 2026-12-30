# I2V Orbit (Mobile)

I2V Orbit is a field operations mobile application (Expo / React Native, `com.groundops`) backed by a Spring Boot API and the existing Azure SQL database. This workspace contains only the mobile app and the backend API it uses — there is no web/website app in this project.

## Workspace layout

| Path | What it is |
|---|---|
| `mobile/groundops-mobile/` | I2V Orbit mobile app (Expo SDK 58, React Native 0.88, TypeScript) |
| `backend/` | Spring Boot 3.5 / Java 25 API used by the mobile app (also serves the embedded SSO login pages) |

## Mobile app features

- **Login** — username/password (`POST /api/auth/mobile/login`), JWT stored in secure storage, change password, KYC button opens the I2V KYC page.
- **Dashboard** — Start work / End work attendance card, cloud sync indicator, Add activity, permission-driven tiles (CP Demo, Seed Demo, Expenses, Leaves), View History, profile drawer.
- **Attendance** — check-in/out, history, month calendar (`FT0035`), correction requests (`FT0036`).
- **Leaves** — list, new leave request, supervisor/manager approvals (`FT0006`).
- **Activities** — category/item picker, Farmer Engagement form with FOT assignment, village, brands/crops, up to 5 watermarked photos with GPS/time; My Activities history (`FT0041`).
- **CP Demo / Seed Demo** — list with metrics, search, add demo.
- **Expenses** — claim list, detail/approval screen (approve/reject), redesigned Add Expense with multiple line items, bill photos (required from ₹500, max 3), amount checks, edit within the admin-configured window.
- **Directory** — Growers, Dealers, Farmers.
- **Grievance** — Raise Grievance from the side menu (`FT0100`) with status filters.
- **Offline-first** — local outbox + auto-sync (attendance, leaves, demos, activities, expenses), cached reads for attendance/expenses/demos, cached permissions for offline start.
- **Tools** — Weather details, Utilities, Tambola, KYC link, Restore Data.

## Run the backend (Windows PowerShell)

1. Copy `backend/.env.example` to `backend/.env` and set:
   - `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` — SQL Server / Azure SQL connection
   - `AUTH_JWT_SECRET` — random value of at least 32 characters, `AUTH_JWT_ENFORCE=true`
   - optional embedded SSO settings (`SSO_*`, `GROUNDOPS_ENABLED=true`)
2. Start the API (listens on `http://localhost:8080`):

```powershell
Set-Location .\backend
.\mvnw.cmd test
powershell -ExecutionPolicy Bypass -File .\start-azure.ps1
```

Swagger UI: `http://localhost:8080/swagger-ui/index.html`.

One-time DB note: the Grievance API needs the `dbo.Grievance` table. If the runtime DB user cannot create tables, run `backend/sql/grievance_table.sql` once with a DBA/admin login.

## Run the mobile app (Expo Go)

1. Configure `mobile/groundops-mobile/.env`:

```text
EXPO_PUBLIC_API_BASE_URL=http://<LAN-IP-of-this-PC>:8080/api   # Android emulator: http://10.0.2.2:8080/api
EXPO_PUBLIC_API_TIMEOUT_MS=60000
EXPO_PUBLIC_KYC_URL=https://i2v-adhyhgbnargpfegb.southindia-01.azurewebsites.net/careers/kyc
```

2. Install dependencies and start Metro in LAN mode:

```powershell
Set-Location .\mobile\groundops-mobile
npm ci
npx expo start --lan
```

3. On the phone (same Wi-Fi) open **Expo Go** and scan the QR code, or enter `exp://<LAN-IP>:8081`. Android emulator: `npx expo start --android` or open the same URL in Expo Go.

## Backend mobile APIs (overview)

| Area | Endpoints |
|---|---|
| Auth | `POST /api/auth/mobile/login`, `POST /api/auth/login`, `GET /api/auth/me` |
| Permissions | `GET /api/mobile/permissions`, `GET /api/mobile/features` |
| Attendance | `/api/mobile/attendance/{today,check-in,check-out,history,calendar,corrections}` |
| Activities | `/api/mobile/activities/categories[/items]`, `/api/mobile/farmer-meetings/**`, `/api/mobile/workspace/activities` |
| Demos | `/api/mobile/workspace/demos` |
| Expenses | `/api/mobile/workspace/expenses`, `/options`, `/settings`, `/{id}`, `/submit`, `/{id}/approve`, `/{id}/reject`, `/proofs/{fileName}` |
| Leaves | `/api/mobile/workspace/leaves`, `/leaves/approvals`, `/leaves/{id}/approve`, `/leaves/{id}/reject` |
| Grievance | `/api/mobile/workspace/grievances`, `/{id}` |
| Directory | `/api/mobile/growers`, `/api/mobile/dealers`, `/api/mobile/farmers` |
| Profile | `POST /api/mobile/profile/change-password` |
| Admin | `GET/PUT /api/admin/expense-window` (or Admin Lookups `GO_ExpenseWindow`) |

Expense add/edit window defaults to 7 days each (`ADD_WINDOW_DAYS` / `EDIT_WINDOW_DAYS` lookups, 0–365). Bill photos are stored under `backend/uploads/expense-proofs`.

## Checks

```powershell
# Backend tests (H2, no DB/email needed)
Set-Location .\backend; .\mvnw.cmd test

# Mobile typecheck
Set-Location .\mobile\groundops-mobile; npx tsc --noEmit
```
