# API Inspection Report

Date: 2026-12-14
Updated: 2026-12-16 (photo count rule: 1-5, at least one required)

## Existing APIs

| Existing API | Finding | Action |
|---|---|---|
| `GET /api/mobile/workspace/features` | Existing feature dashboard | Unchanged |
| `GET /api/mobile/activities/categories` | Activity category catalog | Reused for `LC0043` |
| `GET /api/mobile/activities/categories/{id}/items` | Activity item catalog | Reused for `LKP0518` |
| `POST /api/mobile/workspace/activities` | Existing mobile activity write | Unchanged; Farmer Meeting has its own multipart endpoint |
| `GET /api/activities` | Read-only activity reports | Unchanged |

No existing backend endpoint accepted multipart photo files. Existing
Farmer Meeting photo columns contain external URL references only.

## New Farmer Meeting APIs

All endpoints require a valid bearer token. The authenticated user must have
the active `FT0028` feature with read access; submit additionally requires write
access. Tenant scope is resolved from the authenticated user.

### GET /api/mobile/farmer-meetings/options

Returns database-driven options filtered to the authenticated user's FOT
assignment:

```json
{
  "fots": [{ "id": "L400134", "name": "Akluj" }],
  "brands": [{ "id": "BR0001", "name": "Acerbo" }],
  "crops": [{ "id": "C0121", "name": "AJWAIN" }],
  "fotAssignmentMessage": null
}
```

FOT values are sourced from `dbo.UserAccessControlMapping.SalesArea` (`L4`)
joined to active `L4` master rows. Brand and Crop values are active tenant rows.
The mobile form title-cases all-uppercase FOT names for display.

Observed local option counts:

```text
Brands: 83
Crops: 136
FOTs: depends on assignment (1WZ012: Akluj; I00627: Bellary; BDB008: none)
```

With no assignment:

```json
{
  "fots": [],
  "fotAssignmentMessage": "No FOT is assigned to your account. Contact your administrator."
}
```

### GET /api/mobile/farmer-meetings/villages

```text
GET /api/mobile/farmer-meetings/villages?fotId=L400134&search=akluj
```

Returns active `L5` villages under the selected FOT. Search is server-side and
wildcarded safely. The selected FOT must be in the authenticated user's
assignment; an unassigned FOT returns `403`. Akluj returned 7 villages in the
live check.

### POST /api/mobile/farmer-meetings

Multipart form data:

| Field | Required | Notes |
|---|---|---|
| `activityId` | no (default `LKP0518`) | Eligible `LKP0518..LKP0527` shared-form ID |
| `fotId` | yes | Active `L4` id |
| `activityDate` | yes | `YYYY-MM-DD` |
| `brandId` | yes | Active Brand id |
| `cropId` | yes | Active Crop id |
| `locationVillage` | conditionally | Free-text Location/Village (new shared form) |
| `villageId` | legacy | Active `L5` id; accepted only as compatibility fallback |
| `farmersCount` | yes | Positive integer |
| `remarks` | no | Maximum 2,000 characters |
| `clientRequestId` | no | 1-100 safe idempotency key |
| `photos` | yes | 1-5 parts (at least one, maximum five); JPEG/PNG/WEBP; 10 MB each |

The client sends 1-5 `photos` parts in sequence order after filtering out
uncaptured optional sections. Server-side validation does not trust
client-supplied names or category values; it resolves the selection and all
display names against the database. It also verifies that `fotId` is part of the
authenticated user's assignment before writing anything.

Current photo-count validation (2026-12-16):

```text
0 photos    -> 400 At least one photo is required.
1 photo     -> accepted; photoCount is the actual submitted count (1-5)
6 photos    -> 400 A maximum of five photos is allowed.
empty part  -> 400 Each selected photo must contain an image.
```

Success response:

```json
{
  "id": "179724607000459059",
  "message": "Farmer meeting submitted successfully.",
  "photoCount": 5
}
```

A repeated `clientRequestId` for the same creator returns the existing activity
id and message without creating another row.

### GET /api/mobile/farmer-meetings/{activityId}

Returns the creator's activity detail, including the submitted photo objects
(1-5), selected `activityId`, `activityName`, `activityCategory` and free-text
`villageName`. Access is restricted by `CreatedBy` and `TenantId`.

### GET /api/mobile/farmer-meetings/photos/{fileName}

Streams a stored photo after checking:

- authenticated tenant;
- creator ownership of a `GeneralActivities` row referencing that URL;
- a sanitized stored filename;
- existence of the file beneath the configured upload root.

The endpoint is not a public static file route.

## Error Behaviour

| Status | Condition |
|---|---|
| 401 | Missing or invalid bearer token |
| 403 | `FT0028` missing; submit without write access; FOT not assigned to the user |
| 400 | Missing/invalid required field, invalid date/count, photo count outside 1-5, empty photo part, invalid MIME, too-large photo, invalid selection, or activity outside `LKP0518..LKP0527` |
| 404 | Unknown activity/photo, or photo not owned by the authenticated user |
| 415 | Not returned for valid multipart requests; `consumes` was intentionally left unconstrained for browser compatibility |

## Configuration

```properties
spring.servlet.multipart.max-file-size=10MB
spring.servlet.multipart.max-request-size=60MB
app.farmer-meeting.upload-dir=${FARMER_MEETING_UPLOAD_DIR:uploads/farmer-meetings}
```

No direct database access was added to React Native.
