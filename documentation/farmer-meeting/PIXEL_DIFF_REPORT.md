# Farmer Meeting Pixel Difference Report

> Historical initial-form comparison. The photo capture section is superseded by
> `PHOTO_CAPTURE_CORRECTION.md` (original reference, full-app MAE 3.042; photo
> sections 1.411-1.790; Save 2.595).

Date: 2026-12-14

## Method

- Reference: `documentation/screenshots/Farmer meeting.jpeg`, 738 x 1600.
- Corrected app capture: `documentation/screenshots/farmer-meeting-form-738x1600.png`.
- App comparison area: `y=80..1509`; reference system chrome is excluded.
- The corrected capture is composited with reference status/navigation chrome
  only for the overlaid visual captures.
- Metrics are per-channel absolute RGB differences.

Raw values: `pixel_metrics.json`.

## Metrics

| Region | MAE | RMSE | Pixels > 24 |
|---|---:|---:|---:|
| Full app area | 8.861 | 37.071 | 5.17% |
| Header | 29.154 | 75.690 | 15.20% |
| Fields | 6.263 | 27.369 | 4.27% |
| Photo / Save | 8.743 | 38.852 | 4.19% |

## Interpretation

- The field region is the closest large region (`MAE 6.263`), confirming the
  field geometry and surface treatment.
- Photo/Save is also close (`MAE 8.743`); the empty photo tile and fixed Save
  panel dominate the remaining difference.
- The header remains the largest fraction of difference (`MAE 29.154`), mainly
  because native Android text rasterization and Chromium text rasterization do
  not produce identical glyphs.
- The full-app result is within a small residual because the header is a
  limited band and the body fields are close.

## Sources of Difference

1. Android versus Chromium text rendering.
2. Native status/navigation bars absent from the raw web capture.
3. JPEG compression versus PNG.
4. Antialiasing at rounded corners, borders and icons.
5. Remaining header title/subtitle positioning.

No pixel-perfect claim is made.
