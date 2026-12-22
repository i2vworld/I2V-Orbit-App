# Document 3 — Responsive Typography Standards

## 1. Breakpoints audited

| Tier | Width range | Verification viewport |
|---|---|---:|
| Desktop | 1440px and above | 1440 × 950 |
| Laptop | 1024px–1439px | 1024 × 800 |
| Tablet | 768px–1023px | 768 × 1024 |
| Mobile | 320px–767px | 390 × 844 and 320 × 700 |

## 2. Baseline measurements before standardization

Values captured live with `getComputedStyle()` on the running application.

| Element | Desktop 1440 | Laptop 1024 | Tablet 768 | Mobile 390 | Mobile min 320 |
|---|---|---|---|---|---|
| Home greeting | 32px / 600 / lh 37.76 / ls -0.864 | 28px / 600 / lh 33.04 / ls -0.756 | 28px / 600 / lh 33.04 / ls -0.756 | 25px / 600 / lh 29.5 / ls -0.675 | 25px / 600 / lh 29.5 / ls -0.675 |
| Page H1 (Attendance / Night Halt / Expense) | 32px / 600 / lh 38.4 / ls -0.768 | 32px / 600 / lh 38.4 / ls -0.768 | 32px / 600 / lh 38.4 / ls -0.768 | 32px / 600 / lh 38.4 / ls -0.768 | 32px / 600 / lh 38.4 / ls -0.768 |
| Section title (Night Halt) | 20px / 650 / lh 23 / ls -0.4 | 20px / 650 / lh 23 / ls -0.4 | 20px / 650 / lh 23 / ls -0.4 | 18px / 650 / lh 20.7 / ls -0.36 | 18px / 650 / lh 20.7 / ls -0.36 |
| Card title (Home) | 16px / 600 / lh 20.8 / ls -0.24 | 16px / 600 / lh 20.8 / ls -0.24 | 16px / 600 / lh 20.8 / ls -0.24 | 15.5px / 600 / lh 20.15 / ls -0.2325 | 15.5px / 600 / lh 20.15 / ls -0.2325 |
| Card subtitle | 13px / 400 / lh 18.85 | 13px / 400 / lh 18.85 | 13px / 400 / lh 18.85 | 13px / 400 / lh 18.85 | 13px / 400 / lh 18.85 |
| KPI value (Home / Expense) | 20px / 600 (Home), 18px / 600 (Expense) | same | same | same | same |
| Table heading | 12px / 600 / lh 16.8 / ls 0.42 | same | same | same | same |
| Table cell | 13.5px / 400 / lh 19.575 (Home 13px) | same | same | 13.5px / 400 | 13.5px / 400 |
| Table filter input (Night Halt / Corrections / Leaves) | 10px / 600 | 10px / 600 | 10px / 600 | 10px / 600 | 10px / 600 |
| Tab active | 14px / 600 / lh 21 / ls -0.042 | same | same | same | same |
| Expense workspace tab | 13px / 650 / lh 16.25 | same | same | same | same |
| Primary button (Expense) | 14px / 500 / lh 21 | same | same | same | same |
| Sidebar nav item | 13.5px / 600 (active) / lh 20.25 | same | same | same (drawer) | same (drawer) |
| Topbar search input | 13px / 400 / lh 19.5 | same | same | same | same |
| Breadcrumb current | 13px / 600 / lh 19.5 | same | same | 12.5px / 600 | 12.5px / 600 |
| Login hero heading | 64px / 700 / lh 65.28 / ls -3.328 | — | — | — | — |

**Observed responsive weaknesses**
- Page H1 remains `32px` from desktop all the way down to `320px`; only Home greeting and Night Halt section title scale.
- Filter inputs inside tables remain `10px / 600` at every viewport, including mobile.
- Many modules (`Expense`, `Advances`, `Admin`, `Supplies`, `Maps`, `Demo`) use fixed sizes with no typography breakpoint adjustments.
- Login hero uses `clamp(36px, 7.1vh, 64px)` (height-driven), so it can become too large on short laptop/tablet landscapes.

## 3. Final responsive standards

### 3.1 Global type scale by breakpoint

| Role | Desktop ≥1440 | Laptop 1024–1439 | Tablet 768–1023 | Mobile ≤767 |
|---|---:|---:|---:|---:|
| Page H1 (all pages) | 32px | 32px | 28px | 26px |
| Home greeting H1 | 32px | 28px | 28px | 26px |
| Login hero display | `clamp(36px, 4.45vw, 64px)` → 64px max | 45–64px | 36–45px | 36px |
| Page-section / queue H2 | 24px | 24px | 22px | 20px |
| Panel / category section H3 | 20px | 20px | 18px | 18px |
| Card title | 16px | 16px | 15px | 15px |
| Page description / lead | 14px | 14px | 14px | 14px |
| Body / input / button / nav | 14px | 14px | 14px | 14px |
| Card / secondary description | 13px | 13px | 13px | 13px |
| Table cell | 13px | 13px | 13px | 13px |
| Table heading | 12px | 12px | 12px | 12px |
| Table / compact filter input | 12px | 12px | 12px | 12px |
| Caption / helper | 12px | 12px | 12px | 12px |
| Badge / overline / micro | 11px | 11px | 11px | 11px |
| Primary tab | 14px | 14px | 14px | 14px |
| Compact tab / segmented control | 13px | 13px | 13px | 13px |
| KPI value | 20px | 20px | 20px | 20px |
| Large display metric (donut / advance amount) | 28px | 28px | 24px | 24px |
| Hero rate metric (attendance snapshot) | 32px | 30px | 28px | 26px |
| Modal title | 18px | 18px | 18px | 17px |
| Empty-state title | 16px | 16px | 16px | 15px |

### 3.2 Rules and safeguards

- **No text below 11px** at any viewport. All former 7–10.5px rules are promoted to `--font-size-2xs` (11px) or larger.
- **No heading above 32px** at mobile except the Login hero display (36px minimum, clamped) and the decorative 404 numeral.
- **Page titles** use `text-wrap: balance` and natural wrapping; no fixed height or clipping. On mobile they remain 26px, never 32px.
- **Descriptions** never drop below 13px; helper/caption text never below 12px; badges/meta never below 11px.
- **Table headings, filter inputs and buttons** keep readable sizes at every viewport; tables remain horizontally scrollable inside their wrappers, with no page-level horizontal overflow.
- **Inputs and buttons** keep 14px text on mobile to stay tappable and readable; compact table filters stay 12px and are not reduced further.
- **Sidebar drawer** navigation remains 14px / 500 with 44px touch-friendly item height target (existing), section label 11px / 600.
- **Topbar** search, date and profile controls remain 13–14px; breadcrumb stays 14px on tablet/desktop and 13px on mobile.
- **Modals/dropdowns** stay readable at mobile widths; modal titles 17px on mobile, theme dropdown labels 13px.
- **Login** hero heading uses width-driven clamp (not height-driven) so short landscape screens do not oversize the heading; description 16px on desktop/tablet, 14px mobile; inputs and button 14px.
- **Line height** increases only via tokens (1.5 body, 1.55/1.6 long descriptions) to avoid clipped ascenders/descenders.
- **Letter spacing** reduces on smaller headings through tokens; mobile H1 tracking stays -0.02em to avoid cramped letters.
- **Long IDs / codes** use `overflow-wrap: anywhere`/ellipsis only where already present; monospace text is 11px minimum.
- **Reduced motion:** typography introduces no animations, so `prefers-reduced-motion` behavior is unaffected.

### 3.3 Media query implementation

```css
/* Standard desktop tokens apply at 1440px+ */

@media (max-width: 1439px) {
  /* Laptop: Home greeting 28px; display metric 28px; hero rate 30px */
}

@media (max-width: 1023px) {
  /* Tablet: H1 28px, H2 22px, H3 18px, card title 15px;
     display metric 24px, hero rate 28px, login display min 36px */
}

@media (max-width: 767px) {
  /* Mobile: H1 26px, H2 20px, H3 18px, card title 15px;
     modal title 17px, hero rate 26px, login display 36px
     (buttons/inputs/body remain 14px; captions 12px; micro 11px) */
}
```

## 4. Responsive verification requirements

After implementation, re-run the viewport audit and confirm:
1. No body text below 11px at 320px–1440px.
2. No document-level horizontal overflow on Home, Attendance, Night Halt, Expense, Advances, Supplies, Activities, Demo, Maps, Admin or Login.
3. Profile and notification dropdowns remain inside the viewport.
4. Page/user/queue titles wrap without clipping.
5. Buttons, tabs, table filters and form inputs remain readable at 320px and 390px.
6. Light and dark themes share identical typography metrics.

## 5. Post-implementation verification (22 Dec 2026)

Final computed-style audit after `styles-typography.css` was applied. Tested routes: Home, Attendance, Attendance Corrections, Leaves, Night Halt, Expense, HO Supplies, Activities, Demo, Maps, Advances (list/detail/form), Admin (Users / Directory / Products), NotFound, Login, profile/search/notification dropdowns and key modals.

### 5.1 Final computed heading scale

| Element | Desktop 1440 | Laptop 1024 | Tablet 768 | Mobile 390 / 320 |
|---|---|---|---|---|
| Home greeting | 32px / 600 / lh 38.4px / ls -0.8px | 28px / 600 / lh 33.6px / ls -0.7px | 28px / 600 / lh 33.6px / ls -0.7px | 26px / 600 / lh 31.72px / ls -0.65px |
| Page H1 | 32px / 600 / lh 38.4px / ls -0.8px | 32px / 600 / lh 38.4px / ls -0.8px | 28px / 600 / lh 33.6px / ls -0.7px | 26px / 600 / lh 31.72px / ls -0.65px |
| Panel / section H3 | 20px / 600 / lh 26px / ls -0.3px | 20px / 600 / lh 26px / ls -0.3px | 18px / 600 / lh 23.4px / ls -0.27px | 18px / 600 / lh 23.4px / ls -0.27px |
| Card title | 16px / 600 / lh 20.8px / ls -0.24px | 16px / 600 / lh 20.8px / ls -0.24px | 15px / 600 / lh 19.5px / ls -0.225px | 15px / 600 / lh 19.5px / ls -0.225px |
| Table heading | 12px / 600 / lh 16.8px / ls 0.72px | same | same | same |
| Compact table filter input | 12px / 400 / lh 16.8px | same | same | same |
| Topbar search input | 13px / 400 | same | same | same |
| Topbar date input | 13px / 500 | same | same | same |
| Queue section title | 24px / 600 | 24px / 600 | 22px / 600 | 20px / 600 |
| Large display metric | 28px / 600 | 28px / 600 | 24px / 600 | 24px / 600 |
| Attendance hero rate | 32px / 600 | 30px / 600 | 28px / 600 | 26px / 600 |
| Login display hero | clamp 36–64px (64px at 1440) | clamp 36–64px | clamp 36–64px | 36px |
| Modal title | 18px / 600 | 18px / 600 | 18px / 600 | 17px / 600 |

### 5.2 Automated audit results

| Viewport | Routes checked | Text below 11px | Non-standard weights | Document horizontal overflow | Largest visible heading |
|---|---:|---:|---:|---|---:|
| Desktop 1440×950 | 11 | 0 | none | none | 32px |
| Laptop 1024×800 | 11 | 0 | none | none | 32px |
| Tablet 768×1024 | 11 | 0 | none | none | 28px |
| Mobile 390×844 | 11 | 0 | none | none | 26px |
| Mobile min 320×700 | 11 | 0 | none | none | 26px |

Additional checks:
- Login page: computed sizes `13 / 14 / 16 / 40 / 64px`; weights `400 / 600 / 700`; no text below 11px; no overflow.
- Profile dropdown box at 1440, 1024, 768 and 390px remains within the viewport; height reduced slightly from 300.5px to ~299.4px with standardized theme labels.
- Corrections table header collision resolved by allowing table headings to wrap; header row scroll widths equal column widths and document width shows no overflow.
- Light theme verified: `data-theme="green"`, white cards `#FFFFFF`, light canvas `#F6F7FA`, ink `#151923`, same standardized type metrics; palette unchanged.
- Dark theme verified: all existing Midnight Graphite surfaces and color tokens remain intact.
- No backend/API/database/auth/route or permission files were changed for this typography work.
