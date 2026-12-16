# API Inspection Report

Date: 2026-12-14

## Existing APIs

| Existing API | Finding | Action |
|---|---|---|
| `GET /api/activities` | Read-only GeneralActivities report | Reused concept; unchanged |
| `GET /api/activities/summary` | Read-only aggregation | Unchanged |
| `GET /api/activities/map` | Read-only map data | Unchanged |
| `GET /api/admin/lookup-categories` | Admin catalog over LookupCategory | Reference source; unchanged |
| `GET /api/admin/lookup-items` | Admin catalog over Lookup | Reference source; unchanged |
| `POST /api/mobile/workspace/activities` | Existing mobile write | Extended for category/item selection |

No existing mobile endpoint exposed the GO activity category/item tree.

## New Mobile APIs

### GET /api/mobile/activities/categories

```text
GET /api/mobile/activities/categories?search=farmer
```

Feature gate: `FT0028`, authenticated tenant only, active GO categories.

Response (project convention is a raw list):

```json
[
  {
    "id": "LC0043",
    "code": "LC0043",
    "name": "Farmer Engagement",
    "active": true,
    "displayOrder": 43
  }
]
```

### GET /api/mobile/activities/categories/{categoryId}/items

```text
GET /api/mobile/activities/categories/LC0043/items?search=meeting
```

Response:

```json
[
  {
    "categoryId": "LC0043",
    "categoryCode": "LC0043",
    "id": "LKP0518",
    "code": "LKP0518",
    "name": "Farmer meeting",
    "active": true,
    "displayOrder": 518
  }
]
```

Both searches are server-side. No pagination is required at the current data
volume (4 categories, at most 12 items per category).

## Extended Existing Write API

`POST /api/mobile/workspace/activities` now accepts:

```json
{
  "activityType": "Farmer meeting",
  "categoryId": "LC0043",
  "categoryCode": "LC0043",
  "categoryName": "Farmer Engagement",
  "itemId": "LKP0518",
  "itemCode": "LKP0518",
  "itemName": "Farmer meeting",
  "farmerName": "Farmer",
  "farmerMobile": "9999999999",
  "crop": "Paddy",
  "brand": "Brand",
  "remarks": "Remarks"
}
```

The backend validates that the item belongs to the category and tenant, is
active, and the category is a GO activity namespace. Client-supplied names are
not trusted for authorization or storage identity.

## Error Behaviour

| Status | Condition |
|---|---|
| 401 | Missing/invalid bearer token |
| 403 | `FT0028` missing or writes denied by read-only grant |
| 400 | Invalid category/item selection or required field |
| 404 | Category not found for the tenant |

No direct database access was added to React Native.