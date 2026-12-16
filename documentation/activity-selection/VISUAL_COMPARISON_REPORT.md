# Visual Comparison Report

Date: 2026-12-14

## References

Actual files in `documentation/screenshots`:

```text
after click add activity.jpeg
after click frmer engagement.jpeg
Farmerengamement2.jpeg
```

All are 738 x 1600. The prompt names `.webp`; the local files are `.jpeg`.

## Captures

```text
captures/screen1-select-activity.png
captures/screen2-farmer-engagement.png
captures/screen3-farmer-engagement-scrolled.png
captures/farmer-meeting-form.png
captures/dashboard-without-add-activity.png
```

Each comparison set contains:

```text
screenN-reference.png
screenN-current.png
screenN-current-with-system-chrome.png
screenN-overlay-50.png
screenN-diff-amplified.png
screenN-side-by-side.png
```

The `current-with-system-chrome` images paste the reference status-bar and
navigation-bar chrome onto the RN Web capture for visual comparison only.

## Layout Verification

| Element | Result |
|---|---|
| Header black height to y=200 | Matches |
| Back arrow x-position | Matches |
| Title width/position | Matches within a few pixels |
| Subtitle position on Screen 2 | Matches |
| Search field x/y/width/height | Matches |
| Category card margins/height | Matches |
| Item card margins/height | Matches |
| Multi-line card expansion | Matches |
| Body background `#FEF7FF` | Matches |
| Dark navigation area | Matches via system chrome |

## Remaining Differences

- RN Web does not render native Android time/wifi/battery icons or nav buttons;
  the system-chrome composite fills those areas for comparison.
- Screen 3 is a scrolled state. The implementation shows the preceding
  `Drummer` line under the fixed search while the reference shows only the
  previous card bottom. This is a scroll-offset/card-boundary difference, not
  missing content.
- Chromium/Roboto rasterisation differs slightly from the Android reference.
- JPEG compression adds edge noise to the reference.

No structural card/grid/header mismatch remains.