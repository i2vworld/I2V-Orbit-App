# Role and Permission Test Report

Date: 2026-12-14

## Test Account

| Item | Value |
|---|---|
| User | `RIslam` |
| Role | Head Office (`RL000020`) |
| Tenant | `TE000001` |
| Effective grants | 23 |
| Final new-feature grants | `FT0032` Leaves only |

The account was used because it has a real non-admin role with a small,
verifiable grant set.

## Final Head Office Result

`GET /api/mobile/permissions` returned 23 grants. Among the new feature ids:

| Feature | Granted |
|---|---|
| `FT0027` Attendance | yes |
| `FT0028` Add activity | no |
| `FT0029` CP demo | no |
| `FT0030` Seed demo | no |
| `FT0031` Expenses | no |
| `FT0032` Leaves | yes |

Browser result:

```text
Dashboard tiles: Leaves only
Add activity button: absent
```

Capture: `captures/02-dashboard-head-office.png`.

## Backend 403 Check

Before adding any temporary test grant, all new workspace endpoints returned
403 for this Head Office account:

```text
GET /api/mobile/workspace/demos?source=CP      403
GET /api/mobile/workspace/demos?source=SEED    403
GET /api/mobile/workspace/expenses?tab=pending 403
GET /api/mobile/workspace/expenses?tab=submitted 403
```

This confirms the server does not trust dashboard/menu rendering.

## Full Feature Fixture

To exercise every new screen in one session, five temporary
`UserFeatureMapping` rows were added for `RIslam`:

```text
FT0028, FT0029, FT0030, FT0031, FT0032
```

The fixture was used only for browser verification. It was removed after the
run. Final database check:

```text
UserFeatureMapping rows with CreatedBy = QA_RBAC_TEMP: 0
```

## Role Grant Matrix for New Features

Live role mapping (number of the five new features granted):

| Count | Roles |
|---:|---|
| 5 | Admin, Arize Development Officer, Business Development officer, Corn Field officer, CORN PROJECT OFFICER, Field Officer, FO CP, Horticulture PO, Project officer, Rice Project PO, SquadManager, SUPER SPECIALITY FIELD OF/ T2T, SUPER SPECIALITY FIELD OF/ T2T A, SUPER SPECIALITY FIELD OF/ T2T C, Supervisor, T2T |
| 4 | Operations Manager, Project manager, Unit head |
| 2 | CCM |
| 1 | Head Office |

The exact role-by-role counts are stored in
`RBAC_DASHBOARD_MAPPING.md`; they are read from the database, not hardcoded in
the client.

## Guard Verification

- The dashboard hides every non-granted feature.
- The Add Activity button is absent without `FT0028`.
- The navigator wraps feature routes with `withFeatureGuard`.
- AddDemo applies a dynamic `FeatureGate` for `FT0029` or `FT0030`.
- The backend re-checks permissions and read-only flags on every request.