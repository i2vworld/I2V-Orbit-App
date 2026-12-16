# Farmer Meeting RBAC Test Results

Date: 2026-12-14

## Gate

Farmer Meeting uses the existing `FT0028` feature identity. No role name is
hardcoded in the new backend or mobile code.

```text
Read:  FT0028 active for the authenticated user
Write: FT0028 active with write permission
```

## Checks

| Check | Result |
|---|---|
| Dashboard Add Activity visibility follows feature grants | Pass |
| Farmer Meeting route is behind the existing feature guard | Pass |
| Options endpoint without authentication | `401` |
| Options endpoint with user lacking `FT0028` | `403` |
| Submit endpoint requires write permission | Enforced by service |
| Tenant filtering on options, village and detail | Enforced |
| Photo retrieval checks tenant and creator ownership | Enforced |
| Direct API cannot bypass the feature gate | Enforced |
| Authenticated FOT assignment is enforced on options, villages and submit | Enforced |
| Unassigned FOT submit/village lookup | `403` |
| User with no FOT assignment | Clear message; submit `403` |
| Assignment changes do not rely on role name or Bellary hardcode | Enforced |
| QA feature override removed after testing | Pass |

## Temporary Test Grant

A temporary `FT0028` mapping (`QA_FARMER_TEMP`) was used to exercise the
browser flow for a test user. It was deleted after verification. The final
authenticated check without that grant returned `403` for
`/api/mobile/farmer-meetings/options`.

## Data Scope

The real submission belongs to user `1WZ012`; no RBAC fixture or test grant was
used to alter that row. Test rows were deleted.

## Remaining Note

The photo endpoint is creator/tenant-scoped. A different authorized user cannot
retrieve another user's Farmer Meeting photo through the current endpoint. This
is deliberate ownership protection, not a feature bypass.
