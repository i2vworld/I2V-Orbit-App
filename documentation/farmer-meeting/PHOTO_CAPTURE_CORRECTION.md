# Farmer Meeting Photo Capture Correction

Date: 2026-12-16

> Photo rule update (2026-12-16): the five vertical capture sections remain as the
> maximum layout, but five photos are no longer mandatory. At least one captured
> photo in any section is required; additional sections are optional up to a
> maximum of five.

## Reference Inspection

The reference files supplied were inspected before changing code. The actual
files in `documentation/screenshots` are JPEG files, not `.webp`:

```text
Farmermeeting upload picture original.jpeg   1080 x 2340  (source of truth)
farmermeetinguplad picture copy.jpeg          738 x 1600  (previous implementation)
```

The original shows five vertically stacked photo capture sections, each with
its own heading and large square capture area. The copy shows the removed
layout: one shared rectangular preview, a five-tile horizontal strip, and a
`0 of 5 photos added` hint.

## Layout Removed

The following were removed from the shared photo-capture form (originally `FarmerMeetingFormScreen.tsx`, now `FarmerEngagementActivityForm.tsx`):

- shared active-photo preview;
- five horizontal small slots;
- horizontal scrolling / grid rows;
- active-slot selection state;
- camera/gallery photo-options modal;
- automatic advance to the next empty slot;
- `0 of 5 photos added` count hint;
- gallery selection path.

No side-by-side photo arrangement remains.

## New Layout

One vertical `ScrollView` contains five independent sections:

```text
Photo *
[ square capture 1 ]

Photo
[ square capture 2 ]

Photo
[ square capture 3 ]

Photo
[ square capture 4 ]

Photo
[ square capture 5 ]

fixed white Save panel
```

The headings remain `Photo *` on the first section and `Photo` on the other
four. Client validation requires at least one captured photo in any section and
accepts up to five; uncaptured sections are skipped and captured photos are sent
in slot order. The backend receives the resulting 1-5 contiguous sequence.

Measured against the scaled reference at 738 x 1600 (`393dp` viewport):

| Element | Reference | Implementation |
|---|---|---|
| Square capture | 346 x 346 px | 184.31 x 184.31dp = 346 x 346 px |
| Capture left | x = 196 px | x = 196 px |
| First capture top | y = 319 px | y = 318-319 px |
| Vertical section pitch | 454 px | 454 px |
| Tile fill | `#F9FAFC` | `#F9FAFC` |
| Camera circle | 106 px | 56.5dp = 106 px |
| Circle fill | `#E0E1E3` | `#E0E1E3` |
| Heading | dark slate, `Photo *` then `Photo` | `#2B3749`, 15.5dp bold |
| Title | `Tap to capture` | 15dp bold, `#2B3749` |
| Subtitle | `Camera will open` | 12.5dp, `#68768A` |
| Corner indicators | light blue-grey L marks | `#C1CCD9`, four corners, 1.25dp |
| Save button | 676 x 103 px at x31, y1375 | 676 x 103 px at x32, y1375 |

The capture size is responsive: `min(windowWidth * 0.469, 300dp)`, preserving
the original screen proportion at other widths. At a 504px browser width the
tile measured 236.4dp square with no horizontal overflow.

## Capture Component

Each section renders one `Pressable` with its own `testID`:

```text
farmer-meeting-photo-1 .. farmer-meeting-photo-5
```

Empty state contains:

- centred circular light-grey camera background;
- Material Community `camera-plus-outline` icon;
- `Tap to capture`;
- `Camera will open`.

Filled state contains:

- the captured image in that section only;
- the same corner indicators;
- a subtle `Tap to retake` pill.

Tapping any section calls `ImagePicker.launchCameraAsync` directly. On web this
creates a file input with `capture="camera"`; on native it requests camera
permission and opens the device camera. No gallery picker is invoked.

## Independent Photo State

```ts
photos: Array<LocalFarmerMeetingPhoto | null> // length 5
```

Capturing index `i` updates only `updated[i]`. A retake at index `i` replaces
only that index. A capture lock prevents overlapping camera requests.

Live browser test:

```text
photo 1 -> capture-1
photo 2 -> capture-2
photo 3 -> capture-3
photo 4 -> capture-4
photo 3 retaken -> capture-3b
```

Result:

```text
photo 1 src unchanged: true
photo 2 src unchanged: true
photo 3 src changed:   true
photo 4 src unchanged: true
```

## Validation

The current rule (2026-12-16) requires at least one photo and allows at most
five. `validate()` checks all required fields, then:

```ts
const present = photos.filter(Boolean).length;
if (present < 1) {
  return 'Add at least one photo before saving.';
}
```

Uncaptured optional slots are filtered out before upload, and the captured
photos are sent in slot/sequence order. The backend independently enforces
`MIN_PHOTOS = 1` and `MAX_PHOTOS = 5`.

Live API checks after the update:

```text
0 photos -> 400 At least one photo is required.
6 photos -> 400 A maximum of five photos is allowed.
1 photo  -> 200, photoCount=1; row has only photo 1; detail photos=1; photo GET 200
```

Browser UI check after the update:

```text
Captured only photo 1, then Save
Save succeeded; success modal and Add Expense prompt appeared.
Chose No; pending prompt cleared. QA row/file were removed.
```

Historical exact-five test: an earlier browser run with four photos was rejected
with `Capture all five photos before saving (4/5 captured).`; after capturing
the fifth photo, the form saved and returned to the dashboard. That full
five-photo persistence run remains valid as maximum-photo coverage, but the
`4/5 captured` validation message no longer applies.

## Existing Photo Storage Reused

No schema or backend storage change was needed. The existing implementation
was inspected and reused:

- Activity master/transaction table: `dbo.GeneralActivities`.
- Existing photo references: `GeneralActivityPhoto1..5` and `Photo1..5`.
- Existing metadata: `JsonData.FarmerMeeting.Photos`.
- Existing storage: local files under `backend/uploads/farmer-meetings`.
- Existing API: multipart `POST /api/mobile/farmer-meetings`, detail
  `GET /api/mobile/farmer-meetings/{id}`, photo
  `GET /api/mobile/farmer-meetings/photos/{fileName}`.
- No new table or migration.

## Backend Persistence Verification

A fresh five-photo submission was made from the browser with `1WZ012`:

```text
Activity row: 179740538305494999
CreatedBy: 1WZ012
Activity: LC0043 / LKP0518
FOT: L400134 / Akluj
Brand: Acerbo
Crop: AJWAIN
Village: L50510 / Akluj-1
Farmers: 25
Photos: 5 PNG files
```

The activity was loaded after a fresh login:

```text
GET detail -> 200, 5 photo objects
GET photo 1..5 -> 200 image/png
```

Downloaded photo bytes matched the original uploads:

```text
sequence 1 == capture-1
sequence 2 == capture-2
sequence 3 == capture-3b (the retake)
sequence 4 == capture-4
sequence 5 == capture-5
sequence 3 != original capture-3
```

This confirms sequence 3 was replaced while the other four were preserved.
The QA row and five QA files were deleted after verification. The real row
`179724607000459059` and its five files remain untouched.

## Fixed Save Section

Save remains in the sibling panel below the single scroll container. It does
not scroll with the photo sections. At both the reference scroll position and
the bottom of the form:

```text
Save button y = 731.5dp (1375px at the 738px capture width)
```

The photo sections scroll behind the fixed panel without overlapping it.

## Visual Comparison

```text
documentation/screenshots/farmer-meeting-photo-capture-vertical-738x1600.png
documentation/farmer-meeting-photo-correction/captures/
```

Metrics (reference scaled to 738 x 1600; reference system chrome composited):

| Region | MAE | RMSE | Pixels > 24 |
|---|---:|---:|---:|
| Full app | 3.042 | 20.888 | 2.17% |
| Header | 18.247 | 55.916 | 10.15% |
| First photo section | 1.680 | 13.579 | 1.52% |
| Second photo section | 1.790 | 15.515 | 1.57% |
| Third photo section (visible) | 1.411 | 11.645 | 0.85% |
| Save section | 2.595 | 18.294 | 2.16% |

The photo and Save regions are close. The residual is primarily native versus
Chromium text antialiasing; the header retains its pre-existing font/chrome
difference.

Filled-state captures:

```text
documentation/screenshots/farmer-meeting-photo-capture-five-filled-vertical.png
documentation/screenshots/farmer-meeting-photo-capture-five-filled-vertical-bottom.png
```

## Acceptance Results

```text
1. Five photo sections vertical................ pass
2. No two photos side by side................. pass (same x, increasing y)
3. Each capture opens independent camera input pass (capture="camera" for all five available sections)
4. Captured image appears in its own section.. pass
5. Retake photo 3 preserves 1,2,4,5........... pass (src and stored bytes; initial five-photo run)
6. Zero and six photos rejected............... pass (client min-one validation; backend 400 for 0 and 6)
7. One photo saves and persists............... pass (photoCount=1, detail=1, photo GET 200; browser UI Save)
8. Five-photo run persists all five photos.... pass (row + five files; historical maximum run)
9. Previously saved images retrievable........ pass (detail + photo endpoints)
10. Save fixed during scrolling............... pass
11. Visual comparison at reference resolution. pass (photo MAE 1.4-1.8)
```

## Native Limit

No Android SDK, emulator, adb or physical device is available in this
environment. The fresh capture is from the RN Web build at the same 738 x 1600
reference resolution. Native Android camera capture was not physically
executed; the web path exercised the same `launchCameraAsync` code and the
browser input carried `capture="camera"`.
