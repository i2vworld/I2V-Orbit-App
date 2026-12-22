# Document 2 — Global Typography Standards

## 1. Audit conclusion

- **Inter Variable is the correct primary typeface.** It is already loaded via `@fontsource-variable/inter`, used by every page and component, and matches the I2V Orbit brand. No new font is introduced.
- **Cascadia Code is reserved for machine-readable values** such as advance codes and transaction IDs. It must never be used for body copy, labels or buttons.
- The rendered primary stack is `"Inter Variable", Inter, "Segoe UI", sans-serif`. The fallback stack is sufficient for all browsers and devices.
- Inter Variable provides continuous weights; the design system standardizes **only four weights: 400, 500, 600 and 700**. Intermediate CSS declarations (450, 550, 650, 750, 800, etc.) are retired.
- Typography consistency is applied through CSS tokens and a single final stylesheet: `frontend/src/styles-typography.css` (loaded after `styles-midnight.css`). No business logic, routes, APIs, layout structure or colors are changed.

## 2. Font family standards

| Role | Font Family | Usage |
|---|---|---|
| Primary UI / body | `"Inter Variable", Inter, "Segoe UI", sans-serif` | All headings, navigation, tables, forms, buttons, dropdowns, modals, notifications, charts and messages |
| Monospace | `"Cascadia Code", Consolas, monospace` | Advance codes, transaction IDs and technical identifiers only |
| Fallback | `Segoe UI`, system `sans-serif` | Used only if Inter fails to load |

## 3. Centralized typography tokens

```css
:root {
  /* Font families */
  --font-family-primary: 'Inter Variable', 'Inter', 'Segoe UI', Arial, sans-serif;
  --font-family-mono: 'Cascadia Code', 'Consolas', 'SFMono-Regular', monospace;

  /* Font size scale */
  --font-size-2xs: 11px;   /* overlines, badges, metadata micro text */
  --font-size-xs: 12px;    /* captions, table headings, helpers */
  --font-size-sm: 13px;    /* compact UI, table cells, secondary text */
  --font-size-base: 14px;  /* body, inputs, buttons, navigation, tabs */
  --font-size-md: 15px;    /* compact modal / search display text */
  --font-size-lg: 16px;    /* card and panel headings */
  --font-size-xl: 20px;    /* section headings, KPI values */
  --font-size-2xl: 24px;   /* queue / page-section headings */
  --font-size-3xl: 32px;   /* page titles */
  --font-size-display: clamp(36px, 4.45vw, 64px); /* login hero display */

  /* Font weights */
  --font-weight-regular: 400;
  --font-weight-medium: 500;
  --font-weight-semibold: 600;
  --font-weight-bold: 700;

  /* Line heights */
  --line-height-tight: 1.15;
  --line-height-snug: 1.3;
  --line-height-ui: 1.4;
  --line-height-normal: 1.45;
  --line-height-body: 1.5;
  --line-height-relaxed: 1.55;

  /* Letter spacing */
  --letter-spacing-tight: -0.025em;
  --letter-spacing-snug: -0.015em;
  --letter-spacing-normal: 0em;
  --letter-spacing-label: 0.01em;
  --letter-spacing-overline: 0.08em;
  --letter-spacing-body: -0.002em;

  /* Compatibility aliases used by existing stylesheets */
  --font: var(--font-family-primary);
  --mono: var(--font-family-mono);
}
```

## 4. Size and weight scale

| Token | Value | Primary usage |
|---|---:|---|
| `--font-size-2xs` | 11px | Eyebrows, overlines, badges, status labels, timestamps, helper metadata |
| `--font-size-xs` | 12px | Captions, table headings, form labels, compact toolbar labels, footnotes |
| `--font-size-sm` | 13px | Table cells, secondary descriptions, compact buttons, dropdowns, notifications |
| `--font-size-base` | 14px | Body text, inputs, primary buttons, navigation items, tabs, page descriptions |
| `--font-size-md` | 15px | Compact prominent headings, search/menu emphasis |
| `--font-size-lg` | 16px | Card titles, modal section headings |
| `--font-size-xl` | 20px | Panel/section headings, KPI numbers |
| `--font-size-2xl` | 24px | Queue titles and major page-section headings |
| `--font-size-3xl` | 32px | Main page titles |
| `--font-size-display` | `clamp(36px, 4.45vw, 64px)` | Login hero heading only |
| `--font-weight-regular` | 400 | Body, descriptions, input values, table cells |
| `--font-weight-medium` | 500 | Navigation, tabs, secondary controls, dropdown items |
| `--font-weight-semibold` | 600 | Buttons, labels, table headers, cards, headings, badges |
| `--font-weight-bold` | 700 | Login display heading and rare high-emphasis branding values |

## 5. Semantic hierarchy & global element specification

| Element | Font Family | Size | Weight | Line Height | Letter Spacing | Color / Theme Token |
|---|---|---:|---:|---:|---:|---|
| H1 — Main page title | Inter Variable | 32px | 600 | 1.2 | -0.025em | `--ink` |
| H1 — Home greeting | Inter Variable | 32px | 600 | 1.2 | -0.025em | `--ink` |
| H1 — Login hero display | Inter Variable | `clamp(36px, 4.45vw, 64px)` | 700 | 1.02 | -0.052em | `--ink`; accent `--i2v-red` |
| H2 — Queue / page-section title | Inter Variable | 24px | 600 | 1.25 | -0.02em | `--ink` |
| H3 — Panel / category section title | Inter Variable | 20px | 600 | 1.3 | -0.015em | `--ink` |
| Card title / subsection heading | Inter Variable | 16px | 600 | 1.3 | -0.015em | `--ink` |
| Page description / subtitle | Inter Variable | 14px | 400 | 1.55 | -0.002em | `--ink-soft` |
| Card description / secondary body | Inter Variable | 13px | 400 | 1.5 | -0.002em | `--muted` |
| Body copy | Inter Variable | 14px | 400 | 1.5 | -0.002em | `--ink` / `--ink-soft` |
| Eyebrow / overline / kicker | Inter Variable | 11px | 600 | 1.4 | 0.08em | `--ink` (existing title color tokens preserved) |
| Helper text / field hint | Inter Variable | 12px | 400 | 1.45 | -0.002em | `--muted` |
| Caption / footnote / timestamp | Inter Variable | 12px | 400 | 1.45 | -0.002em | `--muted` |
| Micro metadata | Inter Variable | 11px | 400 | 1.4 | 0.01em | `--muted` / `--ink-soft` |
| Brand wordmark "Orbit" | Inter Variable | 16px | 600 | 1 | -0.025em | `--i2v-red` |
| Sidebar section label | Inter Variable | 11px | 600 | 1.4 | 0.1em | `--muted`; uppercase |
| Sidebar navigation item | Inter Variable | 14px | 500 | 1.45 | -0.002em | `--ink-soft`; active `--ink` |
| Sidebar active item | Inter Variable | 14px | 600 | 1.45 | -0.002em | `--ink`, icon `--i2v-red` |
| Topbar breadcrumb / page label | Inter Variable | 14px | 600 | 1.4 | -0.002em | `--ink` |
| Global search input / placeholder | Inter Variable | 13px | 400 | 1.45 | normal | `--ink` / `--muted` |
| Global search shortcut key | Inter Variable | 11px | 500 | 1.35 | normal | `--muted` |
| Search result title | Inter Variable | 13px | 500 | 1.4 | normal | `--ink` |
| Search result description | Inter Variable | 12px | 400 | 1.35 | normal | `--muted` |
| Topbar date input | Inter Variable | 13px | 500 | 1.2 | normal | `--ink` |
| Notification badge count | Inter Variable | 11px | 600 | 1.2 | -0.01em | `#FFFFFF` on `--i2v-red` |
| Notification menu heading | Inter Variable | 15px | 600 | 1.35 | -0.01em | `--ink` |
| Notification item title | Inter Variable | 13px | 600 | 1.35 | -0.002em | `--ink` |
| Notification requester | Inter Variable | 12px | 400 | 1.35 | -0.002em | `--ink-soft` |
| Notification meta | Inter Variable | 11px | 400 | 1.35 | -0.002em | `--muted` |
| Notification footer action | Inter Variable | 13px | 600 | 1.4 | -0.002em | `--i2v-red` / link accent |
| Profile trigger name | Inter Variable | 14px | 600 | 1.35 | -0.002em | `--ink` |
| Profile trigger role | Inter Variable | 12px | 400 | 1.35 | normal | `--muted` |
| Profile menu section label | Inter Variable | 11px | 600 | 1.4 | 0.1em | `--muted`; uppercase |
| Theme option label | Inter Variable | 13px | 600 | 1.4 | -0.005em | `--ink-soft`; selected `--ink` |
| Profile menu action | Inter Variable | 13px | 500 | 1.45 | normal | `--ink-soft`; sign out uses error color |
| Footer copyright | Inter Variable | 12px | 400 | 1.4 | -0.002em | `--muted` |
| Primary tab | Inter Variable | 14px | 500 | 1.4 | -0.002em | `--muted`; active 600 + `--ink` + red underline |
| Compact tab / segmented control | Inter Variable | 13px | 500 | 1.35 | -0.002em | `--muted`; active 600 + `--ink` |
| Filter chip / status tab | Inter Variable | 12px | 500 | 1.35 | normal | `--ink-soft`; active 600 + `--ink` |
| Filter section overline label | Inter Variable | 11px | 600 | 1.4 | 0.06em | `--muted`; uppercase |
| Form label | Inter Variable | 13px | 600 | 1.4 | 0.01em | `--ink-soft` |
| Required-field asterisk | Inter Variable | inherit | 600 | inherit | normal | `--i2v-red` |
| Input / select / textarea value | Inter Variable | 14px | 400 | 1.45 | normal | `--ink` |
| Input placeholder | Inter Variable | 14px | 400 | 1.45 | normal | `--muted` |
| Table / compact filter input | Inter Variable | 12px | 400 | 1.4 | normal | `--ink` |
| Helper text / field hint | Inter Variable | 12px | 400 | 1.45 | -0.002em | `--muted` |
| Error message | Inter Variable | 12px | 500 | 1.4 | -0.002em | `--i2v-error` / error ink |
| Success message | Inter Variable | 12px | 500 | 1.4 | -0.002em | `--i2v-green` |
| Primary button | Inter Variable | 14px | 600 | 1.25 | -0.002em | `#FFFFFF` on `--i2v-red` |
| Secondary button | Inter Variable | 14px | 600 | 1.25 | -0.002em | `--ink` on elevated graphite |
| Tertiary / text button | Inter Variable | 13px | 500 | 1.35 | -0.002em | link accent / `--ink-soft` |
| Compact / table action button | Inter Variable | 13px | 600 | 1.25 | -0.002em | varies by variant |
| Dropdown option | Inter Variable | 13px | 500 | 1.4 | normal | `--ink-soft`; hover/active `--ink` |
| Table column heading | Inter Variable | 12px | 600 | 1.4 | 0.06em | `--ink-soft`; uppercase |
| Table cell | Inter Variable | 13px | 400 | 1.45 | -0.002em | `--ink-soft` / `--ink` |
| Table primary value | Inter Variable | 13px | 600 | 1.45 | -0.002em | `--ink` |
| Table secondary value | Inter Variable | 12px | 400 | 1.4 | -0.002em | `--muted` |
| Table caption / footer | Inter Variable | 12px | 400 | 1.45 | -0.002em | `--muted` |
| Pagination button | Inter Variable | 13px | 500 | 1.35 | normal | `--ink-soft`; current 600 + accent |
| Badge / status pill | Inter Variable | 11px | 600 | 1.3 | 0.02em | semantic token (success/warning/error/neutral) |
| Count pill | Inter Variable | 12px | 600 | 1.35 | 0.01em | `--ink-soft` / semantic token |
| KPI label | Inter Variable | 12px | 600 | 1.35 | 0.03em | `--ink-soft` |
| KPI value | Inter Variable | 20px | 600 | 1.15 | -0.02em | `--ink` |
| Large display metric (donut / advance amount) | Inter Variable | 28px | 600 | 1.15 | -0.025em | `--ink` |
| Hero rate metric (attendance snapshot) | Inter Variable | 32px | 600 | 1.1 | -0.03em | `--ink` |
| Modal title | Inter Variable | 18px | 600 | 1.3 | -0.015em | `--ink` |
| Modal description | Inter Variable | 13px | 400 | 1.45 | -0.002em | `--muted` |
| Modal field label | Inter Variable | 13px | 600 | 1.4 | 0.01em | `--ink-soft` |
| Detail label (definition term) | Inter Variable | 11px | 600 | 1.4 | 0.06em | `--muted` |
| Detail value | Inter Variable | 13px | 400 | 1.45 | -0.002em | `--ink-soft`; strong 600 |
| Tooltip title / date | Inter Variable | 12px | 600 | 1.35 | -0.002em | `--ink-soft` |
| Tooltip label | Inter Variable | 12px | 400 | 1.4 | -0.002em | `--muted` |
| Tooltip value | Inter Variable | 12px | 600 | 1.4 | -0.002em | `--ink` |
| Empty state heading | Inter Variable | 16px | 600 | 1.3 | -0.015em | `--ink` |
| Empty state description | Inter Variable | 13px | 400 | 1.5 | -0.002em | `--muted` |
| Toast message | Inter Variable | 13px | 500 | 1.45 | -0.002em | `--ink` |
| Code / identifier (`.adv-code`, transaction IDs) | Cascadia Code | 11px | 600 | 1.4 | 0.01em | accent / `--muted` |
| 404 / 403 secondary description | Inter Variable | 14px | 400 | 1.55 | -0.002em | `--muted` |
| 404 / 403 title | Inter Variable | 28px | 600 | 1.25 | -0.025em | `--ink` |

## 6. Theme-aware text color tokens (existing palette preserved)

No new brand colors are introduced. Typography uses the existing semantic text tokens, so both themes remain consistent.

| Semantic role | Light theme token/value | Dark theme token/value |
|---|---|---|
| Primary text (`--ink`) | `#151923` | `#F4F5F7` |
| Secondary text (`--ink-soft`) | `#343B4A` | `#B4BAC4` |
| Muted text (`--muted`) | `#697386` | `#858C98` |
| Subtle / disabled text (`--muted-2`) | `#98A0B0` | `#6F7784` |
| Brand red accent (`--i2v-red`) | `#E31837` | `#E63950` |
| Success (`--i2v-green`) | `#159B62` | `#35C99A` |
| Warning (`--i2v-amber`) | `#E99A36` | `#F3B64B` |
| Error (`--i2v-error`) | `#DC3545` | `#F06A6A` |
| Info (`--i2v-info` / blue tokens) | `#4B5870` (dark blue-700) | `#67A8F5` |
| Text on brand / primary action (`--i2v-on-brand`) | `#FFFFFF` | `#FFFFFF` |

**Usage guardrails**
- `--ink` is for headings, primary values, active navigation and primary labels.
- `--ink-soft` is for body copy, table cells, form labels and secondary controls.
- `--muted` is for descriptions, captions, placeholders and footnotes.
- `--muted-2` is only for decorative/disabled or non-essential metadata; it is not used for essential body text or critical labels.
- Red is reserved for primary actions, active accents, links, required marks and error/status semantics.

## 7. Implementation rules

- All standardized rules live in one final CSS layer (`styles-typography.css`), using tokens above.
- Legacy component styles continue to control layout, spacing, colors and theme behavior.
- Existing `--font` and `--mono` variables are aliased to the new family tokens.
- No component-specific hardcoded font sizes below `11px` remain after standardization.
- No font weights other than 400, 500, 600 and 700 remain in the rendered UI.
- Responsive adjustments are defined in Document 3 and implemented with three media queries: `max-width: 1439px`, `max-width: 1023px`, `max-width: 767px`.

## 8. Implementation status

| Item | Status |
|---|---|
| `frontend/src/styles-typography.css` created with token scale, hierarchy and responsive rules | ✅ Implemented |
| Imported last in `frontend/src/main.jsx`, after `styles-midnight.css` | ✅ Implemented |
| Primary font stack aliased to `--font`; mono aliased to `--mono` | ✅ Implemented |
| Nonstandard CSS font weights normalized to 400 / 500 / 600 / 700 | ✅ 458 weight declarations normalized across 23 stylesheets |
| Sub-11px literal font sizes promoted to `var(--font-size-2xs)` or clamp minimum 11px | ✅ 391 font-size declarations + 54 clamp minimums normalized |
| Core hierarchy, tables, forms, buttons, badges, modals, dropdowns, notifications, tooltips and empty states covered by semantic rules | ✅ Implemented |
| Table headers allowed to wrap in dense grids to prevent column-label overlap | ✅ Implemented |
| Map third-party controls (Leaflet attribution / zoom glyphs) | ℹ️ Remain in Leaflet’s native fonts; third-party library UI is excluded from brand typography |
| Loading overlay display wordmark and 404 decorative numeral | ℹ️ Documented display exceptions; not body/UI text |
