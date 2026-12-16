# Dashboard Difference Report

Date: 2026-12-14

## Source Images

Both images are 738 x 1600 pixels. The workspace files are `.jpeg` even though
the prompt refers to `.webp`.

```text
documentation/screenshots/original groundops screenshot.jpeg
documentation/screenshots/Exp go screenshot.jpeg
```

The original is the design source of truth. Measurements below are physical
pixels in the 738 x 1600 captures.

## Structural Differences

| Region | Original | Current | Required correction |
|---|---|---|---|
| Status bar | White | Light grey `#F5F6F7` | White status-bar area |
| Header | White, logo larger, cloud + muted weather + profile | White, smaller logo, bright blue sun pill, floating gear | Resize/reposition logo, weather cloud icon/colour, remove gear |
| Attendance card | x26-711, y220-531 | x29-708, y228-549 | Move up, increase height, resize internals |
| Date card | x48-155, y243-372 (107 x 129) | 54 x 60 dp, smaller | Increase to about 54 x 64.5 dp |
| Status badge | Green pill about 151 x 49 px | Taller/narrower badge | 25 dp high, wider |
| End work | x475-688, y266-353 (213 x 88) | x475-688, y290-369 (213 x 80) | Move up, height about 46 dp |
| Time panel | x49-691, about 59 dp high | Taller panel, lower position | 59 dp high, 6 dp top margin |
| Add activity | x209-531, y627-722 (323 x 96) | x239-498, y875-958 (260 x 84) | Wider/taller, move up, gradient, no plus icon |
| Feature container | x26-711, y1243-1479 (686 x 236) | 2 x 2 grid, y994-1399 | Single row of four, 118 dp high |
| Feature dividers | None | Vertical and horizontal dividers | Remove all internal dividers |
| Feature icons | Custom line art | Generic flask/leaf/wallet/calendar | Use original icon artwork |
| Footer | Dark charcoal y1509-1599, 91 px | Black y1430-1508 plus light nav bar | Charcoal footer, dark nav bar, original height/content |
| Android nav bar | Dark charcoal with light system icons | Light grey | Dark navigation-bar treatment |

## Header Measurements

| Element | Original bbox | Current bbox |
|---|---|---|
| Logo | (104, 88) - (202, 164) | (81, 113) - (166, 175) |
| Cloud button | (330, 107) - (468, 173) | (335, 108) - (467, 179) |
| Weather pill | (480, 103) - (626, 188) | (484, 106) - (617, 181) |
| Profile button | (639, 107) - (705, 173) | (635, 108) - (706, 179) |
| Floating gear | absent | (607, 202) - (705, 299) |

The original logo is about 98 x 76 px and starts at x=104. The current logo is
about 85 x 62 px and starts at x=81. The original weather pill is muted
blue-grey with a cloud; the current pill is bright blue with a sun.

## Attendance Measurements

| Element | Original bbox |
|---|---|
| Outer card | (26, 220) - (711, 531), shadow to about 536 |
| Date card | (48, 243) - (155, 372) |
| End work button | (475, 266) - (688, 353) |
| Green status area | (179, 302) - (329, 349) |
| Time panel | (49, 384) - (691, 502) |
| Started icon | (114, 400) - (180, 480) |

The current card is lower and its internal rows are taller. The original uses
roughly 11.5 dp card padding, a 64.5 dp date card, a 46 dp black button and a
59 dp time panel.

## Add Activity Measurements

Original:

```text
bbox:   (209, 627) - (531, 722)
size:   323 x 96 px
center: 370 px
```

Current:

```text
bbox:   (239, 875) - (498, 958)
size:   260 x 84 px
```

The original has a dark-red-to-red horizontal gradient, white bold text and no
plus icon. The current button is too small, too low and includes a plus icon.

## Feature Container Measurements

Original:

```text
container:  (26, 1243) - (711, 1479)   686 x 236
icon box 1: (76, 1288) - (175, 1388)   100 x 100
icon box 2: (240, 1288) - (340, 1388)
icon box 3: (406, 1288) - (505, 1388)
icon box 4: (562, 1288) - (661, 1388)
```

The original is one row, four equal columns, no dividers. Current is a 2 x 2
grid with dividers and generic icons. The reference labels are about 12.5 dp
bold and the icon boxes are 50 dp squares.

## Footer Measurements

Original dark footer:

```text
background: #323232
top:        1509 px
bottom:     1599 px
height:     91 px (about 45.5 dp)
```

Current app footer is black at y1430-1508, followed by a light Android
navigation bar. The original identity text and View History content sit in the
upper part of the charcoal footer; the system navigation buttons overlay the
lower part.

## Root Causes in the Existing Layout

1. `SafeAreaView` uses the workspace grey as its background, so the status-bar
   area is grey instead of white.
2. The header logo container is too small and vertically too low.
3. The attendance card uses a 22 dp top margin and 60 dp date card instead of
   the measured 13 dp top margin and 64.5 dp date card.
4. A flexible spacer is placed before Add activity, which pushes the button to
   the bottom of the content area.
5. The feature grid is a 2-column wrap with internal dividers.
6. The footer has a 50 dp black style plus a separate light system navigation
   bar; the original uses a 45.5 dp charcoal footer with dark navigation.
7. The current implementation has a floating gear not present in the original.
8. Generic vector icons are used instead of the original line-art icons.

## Acceptance Targets

- one-row feature container at the reference width;
- Add activity immediately after the attendance card;
- large empty flexible area between Add activity and the feature container;
- feature container above the footer;
- no gear;
- no feature-card dividers;
- dynamic feature count still driven by effective permissions.