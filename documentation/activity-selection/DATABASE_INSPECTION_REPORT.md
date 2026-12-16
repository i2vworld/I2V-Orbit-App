# Database Inspection Report

Date: 2026-12-14

## Conclusion

The Add Activity category and sub-activity master data already exists in the
local `AttendanceManagementDB`. No new table or Flyway migration was required.

## Existing Source Tables

### dbo.LookupCategory

Active GO activity categories in tenant `TE000001`:

| LookupCategoryId | Stored name | Display name |
|---|---|---|
| `LC0043` | `GO_FarmerEngagement` | Farmer Engagement |
| `LC0044` | `GO_RetailerEngagement` | Retailer Engagement |
| `LC0045` | `GO_GeneralAdvertising` | General Advertising |
| `LC0046` | `GO_Training` | Training/Review |

The category master has a stale `GO_Training` name while its `Lookup` rows use
`GO_Training/Review`. The API prefers the longer active Lookup category name
for display, which reproduces the reference label without hardcoding it.

### dbo.Lookup

Active sub-activities:

| Category | Active item count |
|---|---:|
| `LC0043` Farmer Engagement | 12 |
| `LC0044` Retailer Engagement | 10 |
| `LC0045` General Advertising | 6 |
| `LC0046` Training/Review | 7 |

The item text is stored in `LangData` JSON (`$.en`), with the legacy `en` and
`ItemId` columns as fallbacks. The reference Farmer Engagement list matches the
database exactly:

```text
LKP0518 Farmer meeting
LKP0519 Charcha vedika / Panal
LKP0520 Village games(Snake and Ladder etc)
LKP0521 Rangoli / Kite / Slow cycling
LKP0522 Stick walkers / Puppet / Doll, Drummer
LKP0523 Special rally
LKP0524 KIOSKs / General campaign
LKP0525 Crop clinic
LKP0526 Product launch
LKP0527 Farmer field visit
LKP0528 Product demonstration
LKP0529 Others
```

## Relationships and Ordering

- Category key: `LookupCategory.LookupCategoryId`.
- Item key: `Lookup.ItemId`.
- Relationship: `Lookup.LookupCategoryId = LookupCategory.LookupCategoryId`.
- Tenant: both tables carry `TenantId`; the API filters by the authenticated
  user's resolved tenant.
- Active: `IsActive='1'` on both tables.
- Display order: numeric part of the legacy IDs (`LC0043` -> 43,
  `LKP0518` -> 518). This reproduces the reference order.

## Activity Write Target

The existing mobile activity form writes to `dbo.GeneralActivities`, which is
the same activity table used by the restored mobile data:

```text
Activity / ActivityValue                 -> category code / category name
GeneralActivity / GeneralActivityValue   -> item code / item name
```

The extended write now stores:

```text
Activity              = LC0043
ActivityValue         = Farmer Engagement
GeneralActivity       = LKP0518
GeneralActivityValue  = Farmer meeting
```

and includes the selected codes/names plus farmer fields in `JsonData`.

## Tables Investigated but Not Duplicated

- `FormSubmission` contains legacy form payloads but no current mobile API.
- `FarmerFieldVisit`, `DemoFarmerMeetings` and related tables exist but are not
  wired to the current mobile activity flow.
- `ActivityRequestHeaders/Details` are budget/request tables, not the activity
  selection master.

No rows were inserted into these tables and no table was recreated.

## Data Safety

- Inactive filtering was tested by temporarily setting `LC0045` and `LKP0529`
  inactive; both values were restored to `1`.
- No test activity rows remain.
- No temporary feature overrides remain.