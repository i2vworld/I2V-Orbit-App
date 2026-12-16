# Dashboard Correction Summary

Date: 2026-12-14

## Objective

Replace the redesigned dashboard with the original I2V dashboard structure from
`documentation/screenshots/original groundops screenshot.jpeg`.

The corrected implementation now has:

- original white header with I2V logo, cloud control, muted weather pill and
  profile button;
- no floating settings gear;
- corrected attendance card geometry and internals;
- centered gradient Add activity button without the plus icon;
- one horizontal row of four feature tiles;
- original line-art feature icons derived from the reference screenshot;
- charcoal footer and Android navigation-bar configuration;
- dynamic permission-driven feature count.

## Final Layout

Measured on the 738 x 1600 verification capture:

| Region | Reference | Corrected |
|---|---|---|
| Attendance card | x26-711, y220-531 | x26-711, y220-531 |
| Add activity | x209-531, y627-722 | x209-531, y627-722 |
| Feature container | x26-711, y1243-1479 | x26-711, y1243-1479 |
| Feature labels | y1412 baseline region | y1412 baseline region |
| Footer | y1509-1599 | y1509-1599 |

## Feature Grid

The grid is now one row with equal-width children:

```text
CP Demo | Seed Demo | Expenses | Leaves
```

The feature list is still generated from `GET /api/mobile/permissions`.
Four, three, two or one granted features produce four, three, two or one
equal-width cells. Denied features are never rendered as placeholders.

The four icon files are transparent crops of the original reference artwork:

```text
src/assets/images/feature-cp-demo.png
src/assets/images/feature-seed-demo.png
src/assets/images/feature-expenses.png
src/assets/images/feature-leaves.png
```

## System Chrome

The RN Web capture does not render Android status-bar icons or system
navigation buttons. The app configuration now requests:

- white status bar with dark content;
- charcoal navigation bar with light content;
- edge-to-edge Android layout.

`captures/after-with-reference-system-chrome.png` is a comparison composite
using the reference system chrome. It is not a native device capture.