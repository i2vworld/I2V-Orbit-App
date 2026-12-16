# RBAC Test Results

Date: 2026-12-14

## Permission Identity

`FT0028` is the only identity used for Add Activity visibility and protection.

- Dashboard check: effective `FT0028` grant.
- Route guards: `AddActivity`, `ActivityItems`, `ActivityForm`.
- Catalog endpoints: effective `FT0028` grant + tenant.
- Write endpoint: effective non-read-only `FT0028` grant.

No role-name or alias checks exist in the new code.

## Head Office Test

The available local test account `RIslam` is Head Office and does not have
`FT0028` in its permanent role grants.

Temporary `UserFeatureMapping` row:

```text
FT0028 -> active
```

With the fixture:

- Add activity appeared on the dashboard.
- Category and item screens loaded.
- The form saved a real activity.

After deleting the fixture:

- Add activity disappeared from the dashboard.
- `GET /api/mobile/activities/categories` returned 403.
- `GET /api/mobile/activities/categories/LC0043/items` returned 403.
- `POST /api/mobile/workspace/activities` returned 403.
- The existing Leaves tile remained visible.

Final cleanup:

```text
QA_ACTIVITY_TEMP rows: 0
```

## Tenant Boundary

Category and item queries use the authenticated user's resolved tenant
(`TE000001`) and both Lookup tables are tenant-filtered. No category from
another tenant was returned.

## Regression

The existing attendance dashboard, feature grid, Leaves route and other
feature routes were not changed by the RBAC correction.