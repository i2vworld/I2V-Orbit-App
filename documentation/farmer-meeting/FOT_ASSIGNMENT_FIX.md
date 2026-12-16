# Field Officer to FOT Assignment Fix

Date: 2026-12-14

## Summary

The Farmer Meeting form previously loaded every active `dbo.L4` row as a FOT.
That allowed a user to select another Field Officer's FOT. The form now loads
only the FOT assignments for the authenticated user, auto-selects the assignment
when there is exactly one, shows a clear message when there is none, and the
backend independently rejects unassigned FOTs on both village lookup and submit.

The corrected test case is:

```text
1WZ012 -> Akluj (L400134)
```

The stated `1WZ012 -> Bellary` expectation was confirmed to be a mistake. The
username `TestFO` does not exist in the database. The real Bellary Field Officer
used for verification is `I00627` -> `BELLARY` / `L400002`.

## Authoritative Mapping

### Table

```text
dbo.UserAccessControlMapping
```

### Columns

```text
UserName     nvarchar
SalesArea    nvarchar(max) JSON array
IsActive     nvarchar
RoleId       nvarchar
RoleName     nvarchar
AccessMappingId nvarchar
```

`SalesArea` contains the assigned sales hierarchy:

```json
[{"L1":"L1001","L2":"L2002","L3":"L30015","L4":"L400134","L5":"L50510"}]
```

`UserDetails` is not used as the assignment source: 428 active Field Officer
rows differ from their `UserAccessControlMapping` L4 assignment, several have
blank L4 master data, and 1WZ012 already has an inconsistent L5Id/L5Name in
UserDetails. The user-access mapping is the complete current assignment (`844`
single-L4 users, one admin/demo multi-area row, five active FOs with no row).

The current Farmer Meeting screen labels the L4 territory as FOT, so the
assignment fix joins `SalesArea.L4` to `dbo.L4`. This preserves the existing
screen level as requested. The role hierarchy still calls L5 the FOT
(`Role.HighestSalesAreaLevelAccessField = 'FOT'`, and `LeaveRecord.L5Name` is
mapped as `fotName`); that L5 domain mapping was not changed.

### FOT master

```text
dbo.L4
L4Id      primary business key
L4Name    display name
L1Id/L1Name
L2Id/L2Name
L3Id/L3Name
IsActive
TenantId
```

### Display-name join

```sql
SELECT DISTINCT
       l4.L4Id, l4.L4Name,
       l4.L1Id, l4.L1Name,
       l4.L2Id, l4.L2Name,
       l4.L3Id, l4.L3Name
FROM dbo.UserAccessControlMapping uacm
CROSS APPLY OPENJSON(uacm.SalesArea)
    WITH (L4 nvarchar(50) '$.L4') area
JOIN dbo.L4 l4
  ON l4.L4Id = area.L4
WHERE uacm.IsActive = '1'
  AND LOWER(LTRIM(RTRIM(uacm.UserName))) = LOWER(@username)
  AND l4.IsActive = '1'
  AND l4.TenantId = @tenantId
ORDER BY l4.L4Name;
```

There are no foreign keys or indexes on these legacy tables. The relationship
is the business-key `SalesArea.L4 = L4.L4Id`, scoped by active flags and tenant.

### Actual database result

```sql
-- 1WZ012
UserName  SalesArea.L4  L4Name  L4 tenant
1WZ012    L400134       Akluj   TE000001

-- I00627
I00627    L400002       BELLARY TE000001
```

`TestFO` query result:

```text
dbo.UserDetails: 0 rows
dbo.UserAccessControlMapping: 0 rows
```

## Why No Existing Service Was Reused

No existing endpoint exposed the authenticated user's assigned FOT:

- `MobileWorkspaceService.loadActor` reads `UserDetails` L4/L5 but does not
  restrict FOT authorization.
- `JdbcGroundOpsIdentityProvider` reads employee geo for login and an optional
  attendance fallback; it does not define FOT permission.
- `LeaveService` maps `L5Name` to a display FOT but is an admin report filter,
  not a user assignment resolver.
- The Farmer Meeting options endpoint was itself loading every `L4`.

A single new `MobileFotAssignmentService` is now the authoritative resolver used
by both Farmer Meeting options and every FOT authorization check.

## API Behaviour

### GET /api/mobile/farmer-meetings/options

Returns only assigned FOTs for the authenticated user.

`1WZ012`:

```json
{
  "fots": [
    {
      "id": "L400134",
      "name": "Akluj",
      "l1Id": "L1001",
      "l1Name": "INDIA",
      "l2Id": "L2002",
      "l2Name": "WEST 1",
      "l3Id": "L30015",
      "l3Name": "SOLAPUR",
      "l4Id": "L400134",
      "l4Name": "Akluj"
    }
  ],
  "brands": [],
  "crops": [],
  "fotAssignmentMessage": null
}
```

`I00627` returns only `L400002 / BELLARY`.

`BDB008` returns:

```json
{
  "fots": [],
  "fotAssignmentMessage": "No FOT is assigned to your account. Contact your administrator."
}
```

### GET /api/mobile/farmer-meetings/villages

Assigned FOT -> `200`.
Unassigned FOT -> `403`:

```json
{
  "title": "Forbidden",
  "status": 403,
  "detail": "The selected FOT is not assigned to your account."
}
```

### POST /api/mobile/farmer-meetings

The backend resolves the authenticated assignment independently of the request.
An unassigned FOT is rejected with `403` before any activity row or photo is
written.

A valid assigned submission was verified with `1WZ012`:

```text
QA row: 179724906955562798
L4Id: L400134
L4Name: Akluj
L5Id: L50510
L5Name: Akluj-1
CreatedBy: 1WZ012
Photos: 5
```

The QA row and files were deleted after verification.

## Mobile Behaviour

- FOT options come only from the assigned list.
- Exactly one assignment is auto-selected and its villages load automatically.
- Multiple assignments are all returned; none is arbitrarily selected.
- No assignment displays a warning banner and `No FOT assigned`; the FOT field
  and Save action are disabled.
- A tampered request is still rejected server-side.

Screenshots:

```text
documentation/screenshots/farmer-meeting-assigned-fot-1wz012.png  -> Akluj
documentation/screenshots/farmer-meeting-assigned-fot-i00627.png -> Bellary
documentation/screenshots/farmer-meeting-no-fot-assignment-bdb008.png
```

## Tests

```text
Full backend suite: 180 tests, 0 failures, 0 errors
Farmer Meeting controller tests: 3
FOT assignment service tests: 2
Mobile TypeScript: passed
Expo web export: passed
Expo Android Hermes export: passed
```

Live API checks:

| User | Expected/actual assignment | Result |
|---|---|---|
| `1WZ012` | Akluj / L400134 | one FOT returned; auto-selected; persistence verified |
| `1WZ013` | Nashik F&V / L400117 | one FOT returned |
| `I00627` | BELLARY / L400002 | one FOT returned; mobile displayed Bellary |
| `BDB008` | none | zero FOTs; clear message; submit 403 |
| `TestFO` | not present | no UserDetails or mapping row |
| `1WZ012` + Bellary ID | unauthorized | submit 403; no row |
| `1WZ012` + unassigned villages | unauthorized | villages 403 |
| `1WZ012` + Akluj | assigned | 5-photo submit 200; row persisted then cleaned |

The existing real submission `179724607000459059` was not modified.

## Files Changed

Backend:

```text
MobileFotAssignmentService.java            new
MobileFarmerMeetingService.java            assigned-FOT options + enforcement
MobileFarmerMeetingDto.java                options assignment message
MobileFarmerMeetingControllerTest.java     assignment response tests
MobileFotAssignmentServiceTest.java        new
```

Mobile:

```text
FarmerMeetingFormScreen.tsx                auto-select, no-assignment UI, Save guard
workspace.types.ts                         assignment message field
```

No database rows, schema objects, roles, or mappings were changed.
