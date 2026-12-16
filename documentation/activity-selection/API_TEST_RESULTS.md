# API Test Results

Date: 2026-12-14

## Categories

Authenticated tenant `TE000001`:

```text
GET /api/mobile/activities/categories -> 200
Count: 4
```

Returned:

```text
LC0043 Farmer Engagement
LC0044 Retailer Engagement
LC0045 General Advertising
LC0046 Training/Review
```

Search:

```text
GET /api/mobile/activities/categories?search=advert
Count: 1
Result: General Advertising
```

## Farmer Engagement Items

```text
GET /api/mobile/activities/categories/LC0043/items -> 200
Count: 12
```

Search:

```text
GET /api/mobile/activities/categories/LC0043/items?search=meeting
Count: 1
Result: LKP0518 Farmer meeting
```

The full item order matches the reference list.

## Write Verification

`POST /api/mobile/workspace/activities` returned 200 and created a temporary
activity row. Stored values:

```text
Activity              = LC0043
ActivityValue         = Farmer Engagement
GeneralActivity       = LKP0518
GeneralActivityValue  = Farmer meeting
TenantId              = TE000001
TenantName            = DIBBLE TECH PVT LTD
```

The row was deleted by exact id after verification.

A subsequent UI save also created a row through the form and was deleted.

## Inactive Filtering

Temporary toggles:

```text
LC0045 IsActive=0 -> categories count 3; General Advertising absent
LKP0529 IsActive=0 -> items count 11; Others absent
```

Both records were restored to `IsActive=1`.

## Security

| Request | Result |
|---|---|
| Categories without token | 401 |
| Categories without `FT0028` | 403 |
| Items without `FT0028` | 403 |
| Activity POST without `FT0028` | 403 |
| Activity POST with invalid category/item | 400 |
| Cross-tenant category | 404/empty result; no tenant bypass |

## Backend Tests

```text
175 tests, 0 failures, 0 errors
```

New test classes cover the catalog controller contract, display-name
conversion and feature denial.