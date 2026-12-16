# Unified Farmer Engagement Activity Form

Date: 2026-12-16

> Photo rule update (2026-12-16): at least one captured photo is required and up
> to five are accepted. All five capture sections remain available; any one
> section is sufficient and the remaining sections are optional.

## Delivered

One reusable `FarmerEngagementActivityForm` is used by all ten eligible Farmer
Engagement activities:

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
```

Excluded and left on the existing separate `AddActivityScreen`:

```text
LKP0528 Product demonstration
LKP0529 Others
```

No lookup rows, master data, or schema tables were duplicated.

## Reusable Architecture

New shared component:

```text
src/components/farmerEngagement/FarmerEngagementActivityForm.tsx
```

Props passed by the container:

```text
activityId, activityName, activityCategory,
loggedInUser, assignedFOT, availableFots,
availableBrands, availableCrops,
optionsLoading, optionsError, fotAssignmentMessage,
onReloadOptions, onBack, onSaved
```

Container:

```text
src/screens/activities/FarmerEngagementFormScreen.tsx
```

The container loads assigned FOTs, Brands, and Crops through the existing
options endpoint, passes the authenticated username from `useAuth()`, and maps
the route values into the shared component.

Routing constant:

```text
src/constants/farmerEngagementActivities.ts
```

`ActivityItemScreen` uses the stable database item code:

```text
LKP0518..LKP0527 -> FarmerEngagementForm
LKP0528, LKP0529 -> existing ActivityForm
```

The old `FarmerMeetingFormScreen.tsx` was removed. The navigation route
`FarmerMeetingForm` was replaced by `FarmerEngagementForm`.

## Form Fields

Order is fixed for every activity:

```text
FOT *
Date of activity *
Brand *
Crop *
Location/Village *    (text input, not a dropdown)
Number of farmers attended *
Remarks               (optional)
Photo *
```

- FOT comes from the authenticated user's assigned FOT; `1WZ012` auto-selects
  `Akluj` (`L400134`). No FOT is hardcoded.
- Date uses the existing native/web date picker.
- Brand and Crop use database-backed options from `/api/mobile/farmer-meetings/options`.
- Location/Village is a free-text `TextInput` with `maxLength=200`.
- Farmer count accepts positive integers only.
- Remarks is optional.
- Five independent vertically stacked photo sections and direct camera capture
  remain exactly as corrected previously. At least one captured photo is
  required; additional photos are optional up to a maximum of five.

The title displays the selected activity name; the subtitle always displays
`Farmer Engagement` from the database category.

## Backend

The existing contract is extended, not replaced:

```text
GET  /api/mobile/farmer-meetings/options
GET  /api/mobile/farmer-meetings/{id}
GET  /api/mobile/farmer-meetings/photos/{fileName}
POST /api/mobile/farmer-meetings   multipart
```

New submit fields:

```text
activityId       selected LKP code (defaults to LKP0518 for old clients)
locationVillage  free-text Location/Village
```

Legacy `villageId` remains accepted for backward compatibility.

`FarmerEngagementActivities` is the single backend allow-list of the ten
eligible IDs. Submit rejects `LKP0528`, `LKP0529`, or any unknown ID with:

```json
{
  "status": 400,
  "detail": "This activity does not use the shared Farmer Engagement form."
}
```

The selected activity is resolved through the existing
`MobileActivityCatalogService.resolveSelection(tenantId, LC0043, activityId)`.
The submitted selection is persisted as:

```text
GeneralActivities.Activity              = LC0043
GeneralActivities.ActivityValue         = Farmer Engagement
GeneralActivities.GeneralActivity       = selected LKP code
GeneralActivities.GeneralActivityValue  = selected database display name
GeneralActivities.GeneralActivityVillage = locationVillage text
GeneralActivities.L4Id / L4Name         = assigned FOT
```

For new text-location submissions, `L5Id` and `L5Name` remain empty. Detail
returns `villageName` text and nullable `villageId`. The detail DTO also now
returns `activityId`, `activityName`, and `activityCategory`.

Photo persistence reuses the existing architecture:

```text
dbo.GeneralActivities
GeneralActivityPhoto1..5
Photo1..5
JsonData.FarmerMeeting.Photos
backend/uploads/farmer-meetings
```

The metadata key `FarmerMeeting` is retained for compatibility with existing
rows and parsing code; it now also carries `ActivityId`, `ActivityName`,
`ActivityCategory`, and `LocationVillage`. Files are stored with activity id,
sequence 1-N (N is the submitted photo count, 1-5), and a UUID name.
Uncaptured optional slot columns remain empty.

Existing tables inspected:

```text
dbo.GeneralActivities
dbo.LookupCategory / dbo.Lookup
dbo.UserAccessControlMapping / dbo.L4
dbo.Brand / dbo.Crop
```

No new table and no migration were added.

## RBAC

- Category, item, form and options access remain protected by the existing
  dynamic `FT0028` feature mapping.
- The shared form route is wrapped with `withFeatureGuard(..., 'FT0028')`.
- No Head Office, Field Officer or other role name is hardcoded.
- Options return only the authenticated user's assigned FOTs.
- Existing legacy Product demonstration/Others routes remain behind `FT0028`
  and use the unchanged generic activity write.

## Verification

### Backend

```text
Full Maven suite: 184 tests, 0 failures, 0 errors (after 1-5 photo rule update)
Mobile TypeScript: passed
Expo web export: passed
Expo Android Hermes export: passed (final exit code 0 re-check)
```

New/changed backend tests:

```text
MobileFarmerMeetingControllerTest   shared activityId + locationVillage request
FarmerEngagementActivitiesTest      ten eligible IDs, exclusions, normalization
```

### Live All-Ten API Verification

Each of the ten eligible IDs was submitted with five photos (the maximum under
the current 1-5 rule), brand/crop IDs, text location, assigned FOT, and verified
against SQL Server and the detail endpoint:

```text
LKP0518 Farmer meeting                          PASS  row=Farmer meeting                          5 photos
LKP0519 Charcha vedika / Panal                  PASS  row=Charcha vedika / Panal                  5 photos
LKP0520 Village games(Snake and Ladder etc)     PASS  row=Village games(Snake and Ladder etc)     5 photos
LKP0521 Rangoli / Kite / Slow cycling           PASS  row=Rangoli / Kite / Slow cycling           5 photos
LKP0522 Stick walkers / Puppet / Doll, Drummer  PASS  row=Stick walkers / Puppet / Doll, Drummer  5 photos
LKP0523 Special rally                           PASS  row=Special rally                           5 photos
LKP0524 KIOSKs / General campaign               PASS  row=KIOSKs / General campaign               5 photos
LKP0525 Crop clinic                             PASS  row=Crop clinic                             5 photos
LKP0526 Product launch                          PASS  row=Product launch                          5 photos
LKP0527 Farmer field visit                      PASS  row=Farmer field visit                      5 photos
```

Each row was checked for `Activity=LC0043`, selected `GeneralActivity` ID,
database display name, `GeneralActivityVillage='Akluj-1 Shared Test'`,
`L4Id=L400134`, empty L5 link, detail fields, five photos, and HTTP 200 photo
retrieval. All QA rows and files were deleted; `leftover_shared_rows=0`.

Excluded IDs against the shared endpoint:

```text
LKP0528 -> 400 This activity does not use the shared Farmer Engagement form.
LKP0529 -> 400 This activity does not use the shared Farmer Engagement form.
```

### Mobile All-Ten UI Verification

At 738 x 1600 reference resolution, all ten items were opened from the live
activity items list. Each showed:

```text
shared form testID                 true
subtitle                           Farmer Engagement
title                              selected DB activity name
Location/Village element           INPUT, placeholder "Location/Village *"
five photo sections                true
same x, increasing y               true (vertical)
header height                      60dp for all ten
first photo top                    634.5dp for all ten
five-photo section pitch           241.8dp for all ten
Save y                             731.5dp for all ten
FOT                                Akluj (1WZ012 auto-assigned)
```

Long titles (`Village games(Snake and Ladder etc)`,
`Stick walkers / Puppet / Doll, Drummer`) fit a single line using the compact
header's length-aware title size; header height and all body geometry remain
identical.

Product demonstration and Others checks:

```text
LKP0528 -> legacy form, shared=false, save-activity-button=true, title correct
LKP0529 -> legacy form, shared=false, save-activity-button=true, title correct
```

### End-to-End Shared Form Submission

A browser submission was made through the shared form for
`Farmer field visit` (`LKP0527`):

```text
FOT: Akluj (auto)
Brand: Acerbo
Crop: AJWAIN
Location/Village: Ward No 5, Ballari (text input)
Farmers: 18
Photos: 5 camera inputs (capture="camera")
Result: Farmer field visit submitted successfully.
```

Database/API verification before cleanup:

```text
_id: 179740752470997706
GeneralActivity: LKP0527
GeneralActivityValue: Farmer field visit
Activity: LC0043 / Farmer Engagement
L4Id: L400134 / Akluj
GeneralActivityVillage: Ward No 5, Ballari
L5Id: (empty)
BrandValue: Acerbo
CropValue: AJWAIN
GeneralActivityFarmersCount: 18
Detail: activityId=LKP0527, activityName=Farmer field visit,
        activityCategory=Farmer Engagement, villageName=Ward No 5, Ballari,
        photos=5
Photo GET 1..5: 200, PNG bytes returned
```

The QA row and five files were deleted. The retained real row
`179724607000459059` and its five JPEGs remain untouched.

## Latest Photo-Count Verification (2026-12-16)

The photo rule was changed from mandatory-five to minimum-one, maximum-five.
The five capture sections remain; at least one captured photo in any section is
required.

```text
Backend live checks:
0 photos -> 400 At least one photo is required.
6 photos -> 400 A maximum of five photos is allowed.
1 photo  -> 200, photoCount=1; row has only photo 1; detail photos=1; photo GET 200

Browser UI check:
Captured only photo 1 -> Save succeeded -> success modal -> Add Expense prompt.
Chose No -> pending prompt cleared. QA row and file removed.

Build/tests after the rule update:
Maven full suite: 184 tests, 0 failures, 0 errors
Mobile TypeScript: passed
Expo web export: passed
Expo Android Hermes export: passed (exit code 0 re-check)
```

## Visual Acceptance

Fresh captures at the same 738 x 1600 reference resolution:

```text
documentation/screenshots/farmer-engagement-farmer-meeting-photo-738x1600.png
documentation/screenshots/farmer-engagement-charcha-vedika-panal-photo-738x1600.png
documentation/screenshots/farmer-engagement-farmer-field-visit-photo-738x1600.png
documentation/screenshots/farmer-engagement-stick-walkers-top.png
documentation/screenshots/farmer-engagement-product-demonstration-existing.png
```

At the same scroll position:

```text
body MAE: Farmer meeting vs Charcha vedika / Panal = 0.000
body MAE: Farmer meeting vs Farmer field visit     = 0.000
```

Only the header title text differs between the shared-form captures. The
Farmer meeting capture compared with the original reference:

```text
full app MAE         3.042
first photo MAE      1.680
second photo MAE     1.790
third photo MAE      1.411
Save section MAE     2.595
header MAE          18.247 (native/Chromium text rasterization)
```

## Files Changed

Backend:

```text
FarmerEngagementActivities.java              new allow-list
MobileFarmerMeetingService.java              shared activity resolution, text location, detail fields
MobileFarmerMeetingDto.java                  detail activity fields
MobileFarmerMeetingController.java           activityId + locationVillage request params
MobileFarmerMeetingControllerTest.java       shared request contract
FarmerEngagementActivitiesTest.java          new
```

Mobile:

```text
src/components/farmerEngagement/FarmerEngagementActivityForm.tsx   new shared component
src/screens/activities/FarmerEngagementFormScreen.tsx             new container
src/screens/activities/FarmerMeetingFormScreen.tsx                removed
src/screens/activities/ActivityItemScreen.tsx                     stable routing
src/navigation/AppNavigator.tsx                                   shared route
src/components/navigation/ProfileDrawer.tsx                       route exclusion update
src/components/activities/ActivityHeader.tsx                      compact title fit
src/constants/farmerEngagementActivities.ts                      new 10-ID allow-list
src/services/api/workspaceService.ts                              shared options/submit
src/types/workspace.types.ts                                      detail fields
```

Latest photo-count rule update (2026-12-16):

```text
MobileFarmerMeetingService.java               MIN_PHOTOS=1, MAX_PHOTOS=5, actual photoCount
FarmerEngagementActivityForm.tsx              minimum-one client validation, optional-slot filtering
```

## Limitations

- No Android SDK, emulator, adb or physical device is available; the fresh
  captures are RN Web at the reference 738 x 1600 resolution. Native Android
  camera UI was not physically exercised.
- Long activity titles use 15dp/17dp compact title sizes to stay on one line and
  preserve identical form height; short titles keep the reference 19dp size.
- Free-text Location/Village is stored in `GeneralActivityVillage` and is not
  linked to an L5 row for new submissions.
- Product demonstration and Others were intentionally not redirected and were
  verified on their existing screen, not on the shared form.
