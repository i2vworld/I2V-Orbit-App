# RBAC Dashboard Mapping

Date: 2026-12-14

## Source of Truth

The mobile client never maps role names to dashboard items. The only source is
the effective FeatureId response:

```text
GET /api/mobile/permissions
```

Backend resolution uses:

```text
dbo.Feature.IsActive
dbo.RoleFeatureMapping.IsActive
dbo.UserDetails.RoleId
dbo.UserFeatureMapping (active user grants/revokes)
TenantId = TE000001
```

Aliases and display names are metadata only. `featureId` is the identity.

## Dashboard Feature Mapping

| UI item | FeatureId | Alias | Backend endpoint | Route |
|---|---|---|---|---|
| Add activity | `FT0028` | ADDACTIVITY | `POST /api/mobile/workspace/activities` | `AddActivity` |
| CP Demo | `FT0029` | CPDEMO | `GET/POST /api/mobile/workspace/demos` | `Cpdemos` |
| Seed Demo | `FT0030` | SEEDDEMO | `GET/POST /api/mobile/workspace/demos` | `SeedDemos` |
| Expenses | `FT0031` | EXPENSES | `GET/POST /api/mobile/workspace/expenses` | `Expenses` |
| Leaves | `FT0032` | LEAVES | `GET /api/attendance/leaves`, `POST /api/mobile/workspace/leaves` | `Leaves` |
| Attendance | `FT0027` | ATTENDANCE | existing mobile attendance APIs | `AttendanceHistory` |

## Rendering Rules

```text
permissionLoading -> do not render feature actions
permissionError   -> show access error and retry
granted=false     -> hide dashboard item and block route
granted=true      -> render item
readOnly=true     -> allow reads; reject writes on the server
```

The dashboard uses `grantedDashboardFeatures(permissions)`, which filters the
registry in stable order: CP Demo, Seed Demo, Expenses, Leaves.

The Add Activity button is rendered only when `FT0028` is granted.

## Current Role Grants for New Features

Live role grants from `dbo.RoleFeatureMapping`:

| Grant count | Roles |
|---:|---|
| 5 | Admin, Arize Development Officer, Business Development officer, Corn Field officer, CORN PROJECT OFFICER, Field Officer, FO CP, Horticulture PO, Project officer, Rice Project PO, SquadManager, SUPER SPECIALITY FIELD OF/ T2T, SUPER SPECIALITY FIELD OF/ T2T A, SUPER SPECIALITY FIELD OF/ T2T C, Supervisor, T2T |
| 4 | Operations Manager, Project manager, Unit head |
| 2 | CCM |
| 1 | Head Office |

The final Head Office verification account (`RIslam`, role Head Office) has 23
effective grants. Among the new dashboard features it has only `FT0032`
Leaves. The browser capture confirms that only the Leaves tile renders and the
Add Activity button is absent.

## Test Fixture

To verify all five new screens in one browser session, temporary
`UserFeatureMapping` rows for `RIslam` were used. They were deleted after the
run. The final database check returned zero temporary override rows.