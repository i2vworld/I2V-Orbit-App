# Business Rules and Assumptions

Date: 2026-12-14

## Confirmed Rules

1. Feature identity is `FeatureId`; aliases are never used for authorization.
2. A missing, inactive or wrong-tenant feature denies access.
3. A read-only grant allows list/detail reads and denies writes.
4. The authenticated token user is the only identity accepted by the new APIs.
5. Every new query is scoped to the current user's `CreatedBy` or `UserName`.
6. Tenant is taken from the authenticated user's resolved RBAC context.
7. No mobile request can pass another employee id or tenant id.
8. No fake data, synthetic role defaults or client-side allow rules are used.

## Demo Rules Implemented

- Source is `CP` or `SEED`.
- Farmer name and crop are required by the form.
- Demo date must be a valid `yyyy-MM-dd` value.
- Acres must be numeric if supplied.
- A new demo starts as `DemoInitiated`.
- New rows store the current user's hierarchy and tenant.
- Add Demo is available only with a non-read-only `FT0029`/`FT0030` grant.
- Lists show only the current user's records.

## Activity Rules Implemented

- Activity type and farmer name are required by the form.
- The current user, tenant, hierarchy, role and timestamp are stored.
- Add Activity is available only with non-read-only `FT0028`.
- This phase writes activities but does not add an activity history screen.

## Expense Rules Implemented

- Expense type is required.
- Amount must be greater than zero.
- New claims start with approval status `0` (Pending).
- `SupervisorUserName` is copied from `UserDetails.SupervisorId` when present;
  it is not invented.
- "My approval pending" reads only claims where the current user is the
  supervisor and status is `0`.
- "Expenses submitted" reads only claims owned by the current user.
- Approval/rejection actions are not implemented.

## Leave Rules Implemented

- Leave purpose defaults to `Casual Leave` if not supplied.
- Dates must use `yyyy-MM-dd`; the end date cannot precede the start date.
- New requests start at `LeaveStatus=0`.
- The existing scoped leave read API supplies the list.
- "To be approved" filters status `0`; "Approved / Rejected" filters all other
  statuses.
- Supervisor approval actions are not implemented.

## Explicit Assumptions

- The four demo summary cards use the documented conservative formulas in
  `DATABASE_ANALYSIS.md`; the legacy application does not expose a confirmed
  shared formula in this workspace.
- Expense approval status `1` is treated as Approved and `2` as Rejected based
  on the existing legacy values and labels.
- Expense proof upload, demo photos, geolocation capture and field-day creation
  are outside this phase.
- Activity history, demo detail/edit, expense detail/approval and leave approval
  are outside this phase.

## Data Preservation

- No destructive schema change.
- No delete of real rows.
- Verification rows were deleted by exact id after the tests.
- Temporary permission overrides were deleted after the tests.