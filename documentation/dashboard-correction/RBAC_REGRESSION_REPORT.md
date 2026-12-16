# RBAC Regression Report

Date: 2026-12-14

## Dynamic Rendering

The dashboard still uses effective FeatureIds from:

```text
GET /api/mobile/permissions
```

The feature registry and `grantedDashboardFeatures()` filter the one-row grid.
No role name or alias is used for authorization.

## Four-Feature Verification

A temporary test fixture granted the test account:

```text
FT0028 Add activity
FT0029 CP Demo
FT0030 Seed Demo
FT0031 Expenses
FT0032 Leaves
```

Result: four feature tiles rendered in one row and the Add activity action was
visible. This fixture was removed after the capture.

## Final Head Office Result

After removing the fixture:

```text
Effective grants: 23
New dashboard features granted: FT0032 Leaves only
```

Result:

```text
Dashboard tiles: Leaves only
Add activity button: absent
Other feature tiles: absent
```

Capture: `captures/after-head-office-rbac.png`.

## Backend Enforcement

With the final Head Office account:

| Request | Result |
|---|---|
| `GET /api/mobile/workspace/demos?source=CP` | 403 |
| `GET /api/mobile/workspace/expenses?tab=submitted` | 403 |
| `POST /api/mobile/workspace/activities` | 403 |
| `GET /api/attendance/leaves` | 200 |

The server does not trust the dashboard visibility decision.

## Route Protection

- Leaves and Add Leave are guarded by `FT0032`.
- Add Activity is guarded by `FT0028`.
- CP Demo is guarded by `FT0029`.
- Seed Demo is guarded by `FT0030`.
- Expenses and Add Expense are guarded by `FT0031`.
- Add Demo applies the source-specific CP/Seed feature gate.

## Cleanup

```text
UserFeatureMapping rows with CreatedBy = QA_RBAC_TEMP: 0
```

No cross-account permission data was left behind.