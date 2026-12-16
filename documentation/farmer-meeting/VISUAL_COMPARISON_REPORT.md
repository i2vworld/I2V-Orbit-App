# Farmer Meeting Visual Comparison Report

> Historical initial-form comparison. The photo capture section is superseded by
> `PHOTO_CAPTURE_CORRECTION.md` (original reference, full-app MAE 3.042; photo
> sections 1.411-1.790; Save 2.595).

Date: 2026-12-14

## Reference and Capture

```text
Reference: documentation/screenshots/Farmer meeting.jpeg
Viewport:  738 x 1600
Current:   documentation/screenshots/farmer-meeting-form-738x1600.png
```

The current capture shows the form after the final header correction: FOT
`Bellary`, date `Dec 14, 2026`, empty five-slot photo section.

## Comparison Set

```text
captures/form-reference.png
captures/form-current.png
captures/form-current-with-system-chrome.png
captures/form-side-by-side.png
captures/form-overlay-50.png
captures/form-diff-amplified.png
```

The system-chrome composite uses the reference status bar (`y=0..79`) and
navigation bar (`y=1509..1599`) only for side-by-side presentation. Those
regions are excluded from the pixel metrics.

## Matching Points

- White status area and black header band.
- Centered `Farmer meeting` title and `Farmer Engagement` subtitle.
- Header starts at the same vertical region.
- Light grey body background.
- Field horizontal inset, 58px field height and 9px vertical gaps.
- White rounded field surfaces, subtle borders and dark caret/icon treatment.
- FOT and date field positions.
- Photo title, active tile geometry and centered five-slot strip.
- Fixed white Save panel with black rounded button above the dark navigation
  area.
- The corrected title is now visually close to the reference width; the
  compact subtitle is grey rather than white.

## Remaining Differences

- The reference uses native Android rendering; the corrected capture is RN Web
  in Chromium. Roboto hinting and glyph antialiasing differ.
- The reference header title/subtitle occupy their own native raster; exact
  text bounds still differ slightly.
- The reference photo area is partly hidden behind its overlay/save treatment;
  the corrected five-photo state is shown separately.
- The reference has a native status/navigation chrome; the raw app capture
  does not.
- JPEG artifacts in the reference versus PNG output.
- The content scroll offset differs between the empty-form and five-photo
  captures.

The comparison is a close visual reconstruction, not a claim of pixel-perfect
identity.

## Five-photo State

```text
captures/form-five-photos-scrolled.png
captures/form-five-photos-top.png
```

These captures use local test images only to exercise the five slots and do not
represent a submitted production meeting. They show all five numbered slots,
the active large preview, the `5 of 5 photos added` state and the fixed Save
panel.
