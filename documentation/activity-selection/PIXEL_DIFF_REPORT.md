# Pixel Difference Report

Date: 2026-12-14

## Method

The actual RN Web captures are 738 x 1600. Reference status/nav chrome was
composited only for comparison. Metrics are computed on the app area
`y=80..1509`; the status bar and system navigation icons are excluded from the
comparison.

## Metrics

| Screen | Region | MAE | RMSE | Pixels > 24 |
|---|---|---:|---:|---:|
| 1 | Full app area | 8.488 | 37.785 | 6.07% |
| 1 | Header | 18.683 | 64.712 | 9.48% |
| 1 | Search | 12.136 | 40.679 | 10.53% |
| 1 | List | 7.048 | 33.492 | 5.23% |
| 2 | Full app area | 13.921 | 49.729 | 9.16% |
| 2 | Header | 28.237 | 79.200 | 14.72% |
| 2 | Search | 7.445 | 33.052 | 4.80% |
| 2 | List | 13.178 | 47.312 | 9.08% |
| 3 | Full app area | 12.828 | 44.937 | 8.96% |
| 3 | Header | 34.928 | 79.134 | 15.01% |
| 3 | Search | 11.388 | 43.094 | 6.76% |
| 3 | List | 10.737 | 40.068 | 8.59% |

Raw values: `pixel_metrics.json`.

## Sources of Difference

1. Native system chrome is absent from RN Web and was composited from the
   reference for comparison.
2. Android and Chromium render the same Roboto weights differently.
3. Screen 3 is at a different scroll offset by one partially visible line.
4. JPEG artefacts and rounded-corner antialiasing.
5. Dynamic list text/line wrapping at the reference width.

The comparison is not claimed to be 100% pixel-identical.