# Farmer Meeting Functional Test Results

Updated: 2026-12-16

## Navigation

| Step | Result |
|---|---|
| Dashboard -> Add activity | Pass |
| Add activity -> Farmer Engagement | Pass |
| Farmer Engagement -> Farmer meeting | Pass |
| Route resolves to `FarmerEngagementFormScreen` (shared form) | Pass |
| Back navigation returns to the activity item screen | Pass |

## Form

| Test | Result |
|---|---|
| Options load from backend | Pass |
| Options return only the authenticated assignment | Pass |
| Single assignment auto-selects | Pass (1WZ012 -> Akluj; I00627 -> Bellary) |
| No assignment shows clear message and disables FOT/Save | Pass (BDB008) |
| FOT displays title-cased database name | Pass |
| Location/Village is an editable free-text input | Pass |
| Brand and Crop pickers open and select | Pass |
| Village picker opens and selects | Pass |
| Native/web date selection sets the chosen date | Web pass; native not exercised |
| Farmers count accepts digits and rejects zero/blank | Pass by validation |
| Remarks can be omitted | Pass by successful API path |
| Five independent vertical photo sections render | Pass |
| No two capture sections share a row | Pass (same x, increasing y) |
| Each section opens its own camera input | Pass in browser (`capture="camera"` on all five) |
| Captured image appears in its own section | Pass |
| Retaking photo 3 preserves 1, 2, 4, 5 | Pass (DOM src and stored bytes) |
| Save rejects zero photos | Pass (client validation returns `Add at least one photo before saving.`; live backend returns 400) |
| One photo saves and reaches the success/prompt flow | Pass (live shared form; success modal + Add Expense prompt; No cleared pending) |
| All five photos save (maximum-photo run) | Pass (shared form, Farmer field visit) |
| All ten eligible items open the same shared form | Pass |
| All ten show correct title and Farmer Engagement subtitle | Pass |
| All ten have identical header/photo/Save geometry | Pass (header 60dp, photo1 y634.5dp, Save y731.5dp) |
| LKP0528 Product demonstration stays on existing form | Pass |
| LKP0529 Others stays on existing form | Pass |
| Backend stores the submitted 1-5 files for the row | Pass (one-photo API/UI run and five-photo run) |
| Detail/photo retrieval returns all submitted photos | Pass (one-photo API detail=1 + GET 200; five-photo fresh-login run) |
| Save remains fixed while scrolling | Pass (same y at reference scroll and bottom) |

## Browser Evidence — Vertical Photo Correction

```text
User: 1WZ012
FOT: Akluj (auto-selected)
Brand: Acerbo
Crop: AJWAIN
Village: Akluj-1
Farmers: 25
Photos: 1, 2, 3, 4, 5 captured independently
Retake: photo 3 replaced; photos 1, 2, 4, 5 unchanged
```

The activity row `179740538305494999` was created after the fifth photo was
captured. The row and five PNG files were verified through fresh-login API
detail/photo responses, then deleted. The retained real user row
`179724607000459059` remains untouched.

## Latest Minimum-Photo Verification (2026-12-16)

API tests against the running backend:

```text
0 photos -> 400 At least one photo is required.
6 photos -> 400 A maximum of five photos is allowed.
1 photo  -> 200 photoCount=1; row has only photo 1; detail photos=1; photo GET 200
```

The QA row and one stored file from the one-photo API run were removed; the
zero-photo and six-photo attempts created no row or file.

Browser UI test:

```text
Captured only photo 1, filled the remaining required fields, pressed Save.
Success modal appeared, followed by the Add Expense prompt.
Chose No; prompt closed and pending prompt was cleared.
QA row and one file were removed.
```

## Visual Evidence

```text
../screenshots/farmer-engagement-farmer-meeting-photo-738x1600.png
../screenshots/farmer-engagement-charcha-vedika-panal-photo-738x1600.png
../screenshots/farmer-engagement-farmer-field-visit-photo-738x1600.png
../screenshots/farmer-engagement-stick-walkers-top.png
../screenshots/farmer-engagement-product-demonstration-existing.png
../screenshots/farmer-meeting-photo-capture-vertical-738x1600.png
../farmer-meeting-photo-correction/captures/side-by-side.png
../farmer-meeting-photo-correction/captures/overlay-50.png
../farmer-meeting-photo-correction/captures/diff-amplified.png
../screenshots/farmer-meeting-photo-capture-five-filled-vertical.png
../screenshots/farmer-meeting-photo-capture-five-filled-vertical-bottom.png
../screenshots/farmer-meeting-assigned-fot-1wz012.png
../screenshots/farmer-meeting-assigned-fot-i00627.png
../screenshots/farmer-meeting-no-fot-assignment-bdb008.png
```

## Native Limitations

There is no Android SDK, emulator, adb or physical device in this environment.
The latest capture is RN Web at the reference 738 x 1600 resolution. Native
camera UI, native permission prompts and native date picker were not physically
executed. The web path used the production `launchCameraAsync` code and browser
file inputs carrying `capture="camera"`.
