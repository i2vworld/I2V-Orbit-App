# Farmer Meeting Implementation Report

Updated: 2026-12-16

> The single Farmer Meeting form has been generalized into the shared
> `FarmerEngagementActivityForm`. See `FARMER_ENGAGEMENT_SHARED_FORM.md` for
> the ten-activity routing, text Location/Village field, backend activity ID
> persistence and latest test results.
>
> Latest photo rule update (2026-12-16): submission requires at least one
> captured photo and accepts up to five. Five capture sections remain; any one
> section is sufficient and the others are optional. See
> `PHOTO_CAPTURE_CORRECTION.md` and
> `../activity-success-expense/ACTIVITY_SUCCESS_EXPENSE_FLOW.md`.

## Backend

New classes:

```text
MobileFarmerMeetingController.java
MobileFarmerMeetingService.java
MobileFarmerMeetingDto.java
MobileFarmerMeetingControllerTest.java
```

The controller exposes options, villages, multipart submit, detail and photo
retrieval. `MobileFotAssignmentService` resolves the authenticated user from
`UserAccessControlMapping.SalesArea` and is the single FOT source used by the
Farmer Meeting endpoints. The service:

- resolves the authenticated `FT0028` context;
- loads only the authenticated user's assigned L4 FOTs, brands from `Brand`,
  crops from `Crop`, and villages from active `L5` under the selected FOT;
- resolves the activity identity through the existing `LookupCategory` /
  `Lookup` selection service (`LC0043` / `LKP0518`);
- validates all required values and 1-5 photos (at least one, maximum five);
- writes the existing `GeneralActivities` row;
- stores the submitted 1-5 files under the configured upload directory;
- writes both photo reference column families and full photo metadata to
  `JsonData` for the submitted sequences (uncaptured optional slots remain empty);
- rejects unassigned FOTs before writing a row or file;
- supports idempotent `clientRequestId` retries;
- returns activity detail and creator-scoped photo streams.

The controller does not declare a restrictive `consumes` media type, avoiding
the browser/multipart 415 issue encountered during integration.

Multipart configuration:

```properties
spring.servlet.multipart.max-file-size=10MB
spring.servlet.multipart.max-request-size=60MB
app.farmer-meeting.upload-dir=${FARMER_MEETING_UPLOAD_DIR:uploads/farmer-meetings}
```

## Mobile

Shared component and container:

```text
src/components/farmerEngagement/FarmerEngagementActivityForm.tsx
src/screens/activities/FarmerEngagementFormScreen.tsx
```

New reusable modal:

```text
src/components/farmerMeeting/FarmerOptionModal.tsx
```

The screen provides:

- only the assigned FOT list; one assignment is auto-selected;
- a no-assignment banner with disabled FOT/Save controls;
- centered compact header (`Farmer meeting` / `Farmer Engagement`);
- FOT picker, populated from the live options endpoint;
- native date picker and a web date input modal;
- searchable Brand, Crop and Village pickers;
- village options reloaded whenever FOT changes;
- farmers-attended numeric validation;
- optional remarks;
- five independent vertically stacked photo capture sections (maximum; at least one captured photo required, additional sections optional);
- direct camera capture via `expo-image-picker` `launchCameraAsync`;
- per-section retake/replace with no cross-slot overwrite;
- minimum-one client validation before save (up to five photos);
- photo-capture layout corrected on 2026-12-16 to the original reference; see
  `PHOTO_CAPTURE_CORRECTION.md`;
- upload progress state and success/error toasts;
- fixed Save panel and Android navigation-area treatment;
- navigation back to the dashboard after a successful submission.

Routing:

```text
ActivityItemScreen: LKP0518..LKP0527 -> FarmerEngagementForm
AppNavigator: FarmerEngagementForm route
```

The shared `ActivityHeader` now accepts optional `centered` and `compact`
props. Existing activity screens are unaffected when the props are omitted.

## Form Styling

The final browser capture matches the reference field geometry closely:

```text
Field height: 58
Field gap: 9
Form horizontal inset: 17.5
Body top inset: 14.5
Photo capture square: 184.31 x 184.31dp at 393dp width
Photo section pitch: 241.81dp
Photo capture gap after tile: 26.5dp
Save button height: 55
Save panel horizontal padding: 16.5
```

The compact header uses a 19px title, 15px grey subtitle, 60px minimum height
and a small top correction so its vertical center is closer to the reference.

## Dependencies

Added to the Expo app:

```text
expo-image-picker  ~58.0.10
@react-native-community/datetimepicker  9.2.1
```

`app.json` includes the image-picker permission copy and the datetimepicker
plugin. The previous `expo-navigation-bar` and status/navigation settings are
preserved.

## UX and Validation

- A missing field produces an error toast and does not submit.
- No photos are rejected client-side with `Add at least one photo before saving.`
  The backend requires at least one photo (`At least one photo is required.`) and
  rejects more than five (`A maximum of five photos is allowed.`).
- Each photo section opens the camera directly and replaces only its own index.
- The Save button remains fixed while the form scrolls, matching the reference.
- An initial browser five-photo run produced a `GeneralActivities` row with five
  retained PNGs. After the 1-5 rule update, live API checks accepted one photo
  (`photoCount=1`, detail `photos=1`, photo GET `200`) and the browser one-photo
  Save succeeded. All QA rows/files were removed; the real JPEG submission
  remains retained.

## Regression Scope

The dashboard, RBAC feature rendering, attendance card, activity category/item
selection and the existing generic Add Activity form were not replaced. The
Farmer Meeting route is additive. The header props are opt-in.

## Known Technical Notes

- Photo metadata is written after file copies and a row update, not in one
  database statement.
- The `JsonData` photo array is the canonical sequence metadata; the five
  reference columns are the canonical lookup used by the photo endpoint.
- The form's remarks field is a fixed-height multiline input; longer text
  scrolls inside the field rather than expanding the page.
- Native camera and date pickers were not exercised because no Android device,
  emulator or adb is available in this environment.
