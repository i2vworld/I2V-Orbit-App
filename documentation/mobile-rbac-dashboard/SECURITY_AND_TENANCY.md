# Security and Tenancy

Date: 2026-12-14

## Identity

The new controller reads the authenticated principal from the Spring Security
context. It never accepts a username, employee id or tenant id from the
request. The service then resolves the user's active RBAC context.

## Authorization

Every read/write calls the effective permission resolver and checks:

```text
feature exists
feature is active
feature is granted
write is not read-only when the operation mutates data
```

Role names and aliases are not used for authorization.

## Tenant

Tenant is resolved from the authenticated user/role through the existing RBAC
service. New rows store that tenant id/name. Query scoping uses the current
user, which is stricter than tenant-wide visibility and prevents cross-user
leakage.

## Data Scope

| Feature | Read scope | Write scope |
|---|---|---|
| CP Demo | `Demos.CreatedBy = current user` | current user and hierarchy |
| Seed Demo | `SeedDemos.CreatedBy = current user` | current user and hierarchy |
| Expenses submitted | `Expense.UserName = current user` | current user |
| Expenses pending | `Expense.SupervisorUserName = current user` | current user |
| Leaves | existing scoped leave API | current user and hierarchy |

## Validation

- Required fields are validated server-side.
- Dates must use `yyyy-MM-dd`.
- Amount must be greater than zero.
- Leave end date cannot precede start date.
- Source must be `CP` or `SEED`.
- Invalid/unknown feature grants return 403.

## Local CORS

The local `.env.local` was extended with the Expo web origin
`http://localhost:8084` and `http://127.0.0.1:8084` so the RN Web verification
build could call the backend. This is a local-only configuration change; no
production origin or secret was added.

## No Azure

All verification used the local SQL Server database and local backend. No Azure
deployment, cloud write, commit or push was performed.