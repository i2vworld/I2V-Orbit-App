# Pixel Difference Report

Date: 2026-12-14

## Method

Reference and corrected images were loaded at 738 x 1600 with Pillow. The
comparison computes:

- mean absolute error (MAE) over RGB channels;
- root mean square error (RMSE);
- percentage of pixels whose maximum channel difference exceeds 24.

The 50% overlay is `comparison/04-overlay-50-full.png` and the amplified
difference image is `comparison/06-diff-amplified.png`.

## Final Metrics

| Region | MAE | RMSE | Pixels > 24 |
|---|---:|---:|---:|
| Full image | 5.259 | 25.795 | 5.28% |
| App area (y84-1509) | 5.162 | 25.554 | 5.27% |
| Header | 14.089 | 45.840 | 10.68% |
| Attendance | 6.724 | 27.483 | 4.98% |
| Add activity | 3.860 | 18.123 | 13.33% |
| Feature container | 7.678 | 33.075 | 4.70% |
| Footer | 7.139 | 28.531 | 6.64% |

## Before vs After

| Region | Before MAE | Corrected MAE |
|---|---:|---:|
| Full image | 40.220 | 5.259 |
| App area | 33.141 | 5.162 |

The full-image error is reduced by about 87%.

## Why the Remaining Error Exists

1. The RN Web capture has no Android status-bar or navigation-bar icons.
2. The reference and corrected captures use different account names.
3. The started time differs (`10:29 AM` vs `01:38 PM`).
4. The reference is JPEG; the corrected capture is PNG.
5. Android and Chrome rasterise Roboto and vector icons with different
   anti-aliasing.
6. Feature labels and the dynamic account string are text, so subpixel
   differences remain even when the boxes align.

## Structural Result

The measured outer bounds of the attendance card, Add activity button, feature
container, feature labels and footer match the reference at the 738 x 1600
viewport. The corrected dashboard is not claimed to be 100% pixel-identical.