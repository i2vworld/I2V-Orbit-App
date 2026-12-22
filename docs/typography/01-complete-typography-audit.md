# Document 1 — Complete Typography Audit

> **Status:** This document records the **baseline audit captured before standardization** (22 Dec 2026). Final standardized values, token definitions and implementation rules are in Documents 2 and 3. The inconsistency analysis and resolutions are in Document 4.

## Audit method & environment

- **Application:** I2V Orbit (`AttendanceManagementSystem/frontend`).
- **Date captured:** 22 Dec 2026.
- **Browser/viewport:** Chromium (Playwright), desktop `1440 × 950`; responsive measurements captured separately at `1024×800`, `768×1024`, `390×844`, `320×700` (see Document 3).
- **Theme audited:** `graphite-teal` (I2V Midnight Graphite). Light-theme values are identical in structure and documented through shared semantic color tokens in Document 2. Login is intentionally rendered in its light auth shell.
- **Method:** Values below were read from `getComputedStyle()` on rendered DOM elements in the running application. Entries in the final appendix marked **CSS** were read directly from stylesheet rules because those states were not present on the captured route (loading overlay, toast, module placeholders).
- **Font loading:** `@fontsource-variable/inter` is imported in `frontend/src/main.jsx`; rendered family resolves to `"Inter Variable", Inter, "Segoe UI", sans-serif`. Monospace elements use `"Cascadia Code", Consolas, monospace`.
- **Tables:** Colors are reported as computed RGB converted to hex for the dark theme. Light theme uses the existing semantic CSS tokens (`--ink`, `--muted`, etc.).

## Login & Authentication

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Welcome heading | Inter Variable, Inter, Segoe UI, sans-serif | 64px | 700 | 65.28px | -3.328px | #17191F |
| Welcome accent ("Orbit.") | Inter Variable, Inter, Segoe UI, sans-serif | 64px | 700 | 65.28px | -3.328px | #E31837 |
| Welcome description | Inter Variable, Inter, Segoe UI, sans-serif | 17px | 400 | 26.86px | -0.028px | #343B48 |
| Brand lockup wordmark | Inter Variable, Inter, Segoe UI, sans-serif | 40px | 600 | 40px | -1.6px | #17191F |
| Feature label | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 700 | 17.92px | -0.14px | #17191F |
| Form label | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 600 | 18.9px | -0.028px | #20242C |
| Required mark | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 600 | 18.9px | -0.028px | #E31837 |
| Input placeholder/value | Inter Variable, Inter, Segoe UI, sans-serif | 14.5px | 400 | 17.4px | normal | #17191F |
| Password visibility toggle | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 400 | 21px | normal | #5B6472 |
| Primary button (Sign in) | Inter Variable, Inter, Segoe UI, sans-serif | 15px | 600 | 15px | -0.075px | #FFFFFF |
| Alert error | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 500 | 18.2px | -0.028px | #B4232D |
| Field error | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 400 | 16.8px | -0.028px | #C82333 |
| Card body / default | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 400 | 21px | -0.028px | #17191F |

## Global Shell — Sidebar, Topbar, Search, Notifications, Profile, Footer

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Brand Orbit | Inter Variable, Inter, Segoe UI, sans-serif | 16px | 600 | 16px | -0.4px | rgb(230, 57, 80) |
| Nav section label | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 600 | 18px | 0.72px | rgb(115, 123, 136) |
| Nav item inactive | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 500 | 20.25px | -0.0405px | rgb(167, 174, 186) |
| Nav item active | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 600 | 20.25px | -0.0405px | #F4F5F7 |
| Breadcrumb current | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 600 | 19.5px | -0.065px | #F4F5F7 |
| Search placeholder | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 400 | 19.5px | normal | #F4F5F7 |
| Date input | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 500 | 12.5px | normal | #F4F5F7 |
| Profile name | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 500 | 17.5px | -0.042px | #F4F5F7 |
| Profile role | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 400 | 15px | normal | #858C98 |
| Notification badge | Inter Variable, Inter, Segoe UI, sans-serif | 10.5px | 600 | 10.5px | -0.21px | #FFFFFF |
| Footer copyright | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 400 | 16.1px | -0.028px | #6F7784 |

## Notification Center

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Menu heading | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 600 | 21px | -0.112px | #F4F5F7 |
| Menu count pill | Inter Variable, Inter, Segoe UI, sans-serif | 11px | 500 | 16.5px | normal | #F7A3AE |
| Item title | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 600 | 17.55px | -0.028px | #F4F5F7 |
| Item requester | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 400 | 16.2px | -0.028px | #B4BAC4 |
| Item meta | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 400 | 15.525px | -0.028px | #858C98 |
| Menu footer | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 600 | 18.75px | -0.028px | #F78392 |

## Global Search Dropdown

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Search input | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 400 | 19.5px | normal | #F4F5F7 |
| Search shortcut | Inter Variable, Inter, Segoe UI, sans-serif | 10.5px | 500 | 14.7px | -0.028px | #858C98 |
| Panel heading | Inter Variable, Inter, Segoe UI, sans-serif | 11px | 600 | 16.5px | 0.88px | #858C98 |
| Panel count | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 500 | 16.675px | normal | #858C98 |
| Result title | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 500 | 18.225px | normal | #F4F5F7 |
| Result meta | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 400 | 14.95px | normal | #858C98 |

## User Profile & Theme Menu

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Profile name | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 600 | 16.1px | -0.42px | #F4F5F7 |
| Profile role | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 500 | 18px | -0.18px | #858C98 |
| Section label | Inter Variable, Inter, Segoe UI, sans-serif | 10.5px | 600 | 15.75px | 1.155px | #858C98 |
| Theme option | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 600 | 19.5px | -0.065px | #B4BAC4 |
| Selected theme | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 600 | 19.5px | -0.065px | #F4F5F7 |
| About option | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 500 | 19.5px | normal | #B4BAC4 |
| Sign out | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 500 | 19.5px | -0.26px | #F48787 |

## Chart Tooltip (hover state)

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Chart tooltip date | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 500 | 16.2px | -0.028px | #B4BAC4 |
| Chart tooltip label | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 400 | 16.8px | -0.028px | #858C98 |
| Chart tooltip value | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 500 | 17.5px | -0.028px | #F4F5F7 |

## Home Dashboard

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Page greeting | Inter Variable, Inter, Segoe UI, sans-serif | 32px | 600 | 37.76px | -0.864px | #F4F5F7 |
| Date pill | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 500 | 18.75px | -0.028px | #B4BAC4 |
| Live status | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 500 | 18px | -0.028px | #35C99A |
| Updated meta | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 400 | 18px | -0.028px | #B4BAC4 |
| Refresh button | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 500 | 13px | -0.039px | #F4F5F7 |
| KPI label | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 700 | 14.375px | -0.028px | #B4BAC4 |
| KPI value | Inter Variable, Inter, Segoe UI, sans-serif | 20px | 600 | 20px | -0.5px | #F4F5F7 |
| Card title | Inter Variable, Inter, Segoe UI, sans-serif | 16px | 600 | 20.8px | -0.24px | #F4F5F7 |
| Card subtitle | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 400 | 18.85px | -0.028px | #858C98 |
| Segmented control | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 500 | 12.5px | normal | #F4F5F7 |
| Text link | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 500 | 12.5px | -0.028px | #F78392 |
| Chart legend | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 500 | 18.75px | -0.028px | #B4BAC4 |
| Chart stat value | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 600 | 18.2px | -0.028px | #F4F5F7 |
| Chart axis label | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 400 | 18px | -0.028px | #F4F5F7 |
| Chart x-axis label | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 400 | 18px | -0.028px | #F4F5F7 |
| Donut center value | Inter Variable, Inter, Segoe UI, sans-serif | 27px | 600 | 31.05px | -0.675px | #F4F5F7 |
| Donut center label | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 500 | 14.95px | -0.028px | #858C98 |
| Donut legend label | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 500 | 19.5px | -0.028px | #B4BAC4 |
| Donut legend value | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 400 | 21px | -0.028px | #F4F5F7 |
| Breakdown footnote | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 400 | 17.4px | -0.028px | #B4BAC4 |
| Table heading | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 600 | 16.1px | 0.5175px | #B4BAC4 |
| Table body cell | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 400 | 18.85px | -0.028px | #D7DCE3 |
| Table strong | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 500 | 17.55px | -0.028px | #F4F5F7 |
| Table small | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 400 | 16.2px | -0.028px | #858C98 |
| Table action link | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 500 | 12.5px | -0.028px | #F78392 |

## Attendance — Main / Day View

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Page eyebrow | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 600 | 16.8px | 0.96px | #F4F5F7 |
| Page title | Inter Variable, Inter, Segoe UI, sans-serif | 32px | 600 | 38.4px | -0.768px | #F4F5F7 |
| Tab active | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 600 | 21px | -0.042px | #F4F5F7 |
| Tab inactive | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 500 | 21px | -0.042px | #858C98 |
| Filter title | Inter Variable, Inter, Segoe UI, sans-serif | 16px | 600 | 24px | -0.16px | #F4F5F7 |
| Filter description | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 400 | 19.5px | -0.028px | #858C98 |
| Field label | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 500 | 18.2px | normal | #B4BAC4 |
| Date/value input | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 400 | 21px | -0.042px | #F4F5F7 |
| Button secondary | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 500 | 14px | -0.042px | #F4F5F7 |
| Button primary | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 500 | 14px | -0.042px | #FFFFFF |
| Segmented active | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 500 | 19.5px | normal | #F4F5F7 |
| Segmented inactive | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 500 | 19.5px | normal | #858C98 |
| Snapshot rate value | Inter Variable, Inter, Segoe UI, sans-serif | 38px | 600 | 38px | -0.95px | #F4F5F7 |
| Snapshot note | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 400 | 20.15px | -0.028px | #B4BAC4 |
| Metric label | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 700 | 14.375px | normal | #B4BAC4 |
| Metric value | Inter Variable, Inter, Segoe UI, sans-serif | 19px | 600 | 19px | -0.475px | #F4F5F7 |
| Metric hint | Inter Variable, Inter, Segoe UI, sans-serif | 10.5px | 400 | 15.75px | -0.028px | #B4BAC4 |
| Scope prompt title | Inter Variable, Inter, Segoe UI, sans-serif | 18px | 600 | 27px | -0.27px | #F4F5F7 |
| Scope prompt text | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 400 | 21.7px | -0.028px | #B4BAC4 |
| Scope step | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 700 | 17.4px | -0.028px | #B4BAC4 |
| Table heading | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 600 | 16.8px | 0.42px | #B4BAC4 |
| Table cell | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 400 | 19.575px | -0.028px | #B4BAC4 |
| Table caption | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 400 | 18.75px | -0.028px | #858C98 |
| Hierarchy heading | Inter Variable, Inter, Segoe UI, sans-serif | 9.5px | 800 | 14.25px | 0.475px | #B4BAC4 |

## Attendance → Corrections

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Page title | Inter Variable, Inter, Segoe UI, sans-serif | 32px | 600 | 38.4px | -0.768px | #F4F5F7 |
| Tab active | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 600 | 21px | -0.042px | #F4F5F7 |
| Tab inactive | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 500 | 21px | -0.042px | #858C98 |
| Queue title | Inter Variable, Inter, Segoe UI, sans-serif | 24px | 650 | 26.4px | -0.48px | #F4F5F7 |
| Queue count pill | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 500 | 18px | 0.12px | #F7A3AE |
| Queue description | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 400 | 20.15px | -0.028px | #858C98 |
| Status tab active | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 500 | 18.75px | normal | #F4F5F7 |
| Status tab inactive | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 500 | 18.75px | normal | #B4BAC4 |
| Status tab count | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 500 | 18px | normal | #FFB8C1 |
| Toolbar label | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 800 | 18.75px | 1px | #858C98 |
| Toolbar input | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 600 | 18.75px | normal | #F4F5F7 |
| Clear link | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 500 | 19.5px | 0.13px | #F78392 |
| Table filter placeholder | Inter Variable, Inter, Segoe UI, sans-serif | 10px | 600 | 14px | normal | #F4F5F7 |
| Status badge new | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 500 | 15.525px | -0.028px | #F7C873 |
| Status badge neutral | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 500 | 15.525px | -0.028px | #35C99A |
| Data source pill | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 500 | 18px | normal | #B4BAC4 |
| Table heading | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 600 | 16.8px | 0.42px | #B4BAC4 |
| Table cell | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 400 | 19.575px | -0.028px | #B4BAC4 |
| Table primary | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 750 | 19.575px | -0.028px | #F4F5F7 |
| Table filter input | Inter Variable, Inter, Segoe UI, sans-serif | 10px | 600 | normal | normal | #F4F5F7 |

## Attendance → Leaves

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Page title | Inter Variable, Inter, Segoe UI, sans-serif | 32px | 600 | 38.4px | -0.768px | #F4F5F7 |
| Tab active | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 600 | 21px | -0.042px | #F4F5F7 |
| Queue title | Inter Variable, Inter, Segoe UI, sans-serif | 24px | 650 | 26.4px | -0.48px | #F4F5F7 |
| Queue count pill | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 500 | 18px | 0.12px | #B4BAC4 |
| Queue description | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 400 | 20.15px | -0.028px | #858C98 |
| Status tab active | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 500 | 18.75px | normal | #F4F5F7 |
| Status tab count | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 500 | 18px | normal | #FFB8C1 |
| Toolbar label | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 800 | 18.75px | 1px | #858C98 |
| Table heading | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 600 | 16.8px | 0.42px | #B4BAC4 |
| Table cell | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 400 | 19.575px | -0.028px | #B4BAC4 |
| Table primary | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 750 | 19.575px | -0.028px | #F4F5F7 |
| Table filter input | Inter Variable, Inter, Segoe UI, sans-serif | 10px | 600 | 14px | normal | #F4F5F7 |

## Attendance → Leaves Detail Modal

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| _No elements captured in this state_ | — | — | — | — | — | — |

## Attendance → Night Halt

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Page title | Inter Variable, Inter, Segoe UI, sans-serif | 32px | 600 | 38.4px | -0.768px | #F4F5F7 |
| Page eyebrow | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 600 | 16.8px | 0.96px | #F4F5F7 |
| Tab active | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 600 | 21px | -0.042px | #F4F5F7 |
| Section title | Inter Variable, Inter, Segoe UI, sans-serif | 20px | 650 | 23px | -0.4px | #F4F5F7 |
| Count pill | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 700 | 18px | 0.12px | #F4F5F7 |
| Count label | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 550 | 19.5px | -0.028px | #858C98 |
| Range chip | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 650 | 18.75px | -0.028px | #858C98 |
| Table heading | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 600 | 16.8px | 0.42px | #B4BAC4 |
| Table filter input | Inter Variable, Inter, Segoe UI, sans-serif | 10px | 600 | 14px | normal | #F4F5F7 |
| Table cell | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 400 | 19.575px | -0.028px | #B4BAC4 |
| Table strong | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 500 | 18.9px | -0.028px | #F4F5F7 |
| Table caption | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 400 | 18.75px | -0.028px | #858C98 |
| Pagination summary | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 750 | 18.75px | -0.028px | #B4BAC4 |
| Page size select | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 650 | normal | normal | #F4F5F7 |
| Filter label | Inter Variable, Inter, Segoe UI, sans-serif | 11px | 650 | 16.5px | 0.22px | #6F7784 |
| Month select | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 600 | normal | normal | #F4F5F7 |
| Icon button | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 650 | 21px | -0.07px | #B4BAC4 |

## Expense — Dashboard

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Workspace tab active | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 650 | 16.25px | -0.039px | #F4F5F7 |
| Workspace tab inactive | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 550 | 16.25px | -0.039px | #858C98 |
| Preset active | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 500 | 19.5px | normal | #F4F5F7 |
| Preset inactive | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 500 | 19.5px | normal | #858C98 |
| Range display | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 500 | 19.5px | normal | #F4F5F7 |
| Kicker | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 600 | 16.8px | 0.96px | #F4F5F7 |
| Page title | Inter Variable, Inter, Segoe UI, sans-serif | 32px | 600 | 38.4px | -0.768px | #F4F5F7 |
| Page description | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 400 | 21.7px | -0.028px | #B4BAC4 |
| Filter/range meta | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 500 | 19.5px | normal | #F4F5F7 |
| KPI label | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 700 | 14.375px | normal | #B4BAC4 |
| KPI value | Inter Variable, Inter, Segoe UI, sans-serif | 18px | 600 | 18px | -0.45px | #F4F5F7 |
| KPI note | Inter Variable, Inter, Segoe UI, sans-serif | 10.5px | 600 | 15.75px | -0.028px | #B4BAC4 |
| KPI foot | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 650 | 19.5px | -0.028px | #B4BAC4 |
| KPI pill | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 500 | 18px | normal | #B4BAC4 |
| Primary button | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 500 | 21px | -0.042px | #FFFFFF |
| Secondary button | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 500 | 21px | -0.042px | #F4F5F7 |
| Panel kicker | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 600 | 16.8px | 0.96px | #F4F5F7 |
| Panel title | Inter Variable, Inter, Segoe UI, sans-serif | 18px | 600 | 24.3px | -0.324px | #F4F5F7 |
| Panel lead | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 600 | 18px | -0.028px | #858C98 |
| Table heading | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 600 | 16.8px | 0.42px | #B4BAC4 |
| Table cell | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 400 | 19.575px | -0.028px | #D7DCE3 |
| Amount cell | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 500 | 19.575px | -0.028px | #F4F5F7 |
| Primary section tab | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 600 | 18.2px | -0.042px | #F4F5F7 |
| Primary section tab active | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 600 | 18.2px | -0.042px | #F4F5F7 |
| KPI amount | Inter Variable, Inter, Segoe UI, sans-serif | 18px | 600 | 18px | -0.45px | #F4F5F7 |
| Cash equation label | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 500 | 18px | 0.24px | #858C98 |
| Cash equation value | Inter Variable, Inter, Segoe UI, sans-serif | 16px | 600 | 24px | -0.64px | #F4F5F7 |
| Cash equation note | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 400 | 17.4px | -0.028px | #6F7784 |
| Cash footnote | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 400 | 17.4px | -0.028px | #6F7784 |
| Primary nav tab active | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 600 | 18.2px | -0.042px | #F4F5F7 |
| Primary nav tab inactive | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 500 | 18.2px | -0.042px | #858C98 |

## Expense — Cashbook Wallets Subview

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Workspace tab active | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 650 | 16.25px | -0.039px | #F4F5F7 |
| Panel title | Inter Variable, Inter, Segoe UI, sans-serif | 18px | 600 | 24.3px | -0.324px | #F4F5F7 |
| Table heading | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 600 | 16.8px | 0.42px | #B4BAC4 |
| Table cell | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 400 | 19.575px | -0.028px | #D7DCE3 |
| Table cell strong | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 500 | 19.575px | -0.028px | #F4F5F7 |
| Table cell small | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 400 | 16.8px | -0.028px | #858C98 |

## HO Supplies — Request Supplies

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Top tab active | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 600 | 21px | -0.042px | #F4F5F7 |
| Top tab inactive | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 500 | 21px | -0.042px | #858C98 |
| Page title | Inter Variable, Inter, Segoe UI, sans-serif | 32px | 600 | 38.4px | -0.768px | #F4F5F7 |
| Count pill | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 500 | 12px | normal | #858C98 |
| Search input | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 400 | 21px | -0.042px | #F4F5F7 |
| Primary button | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 500 | 14px | -0.042px | #FFFFFF |
| Table heading | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 600 | 16.8px | 0.42px | #B4BAC4 |
| Table cell | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 400 | 19.575px | -0.028px | #D7DCE3 |

## HO Supplies — Add Request Modal

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Modal kicker | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 400 | 21px | -0.028px | rgb(230, 57, 80) |
| Modal title | Inter Variable, Inter, Segoe UI, sans-serif | 16px | 600 | 21.6px | -0.288px | #F4F5F7 |
| Modal label | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 500 | 18.2px | normal | #B4BAC4 |
| Input value/placeholder | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 550 | 21px | normal | #F4F5F7 |
| Modal required note | Inter Variable, Inter, Segoe UI, sans-serif | 10px | 400 | 15px | -0.028px | #6F7784 |
| Modal primary button | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 500 | 14px | -0.042px | #FFFFFF |
| Modal secondary button | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 500 | 14px | -0.042px | #F4F5F7 |

## Activities

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Tab active | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 600 | 21px | -0.042px | #F4F5F7 |
| Tab inactive | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 500 | 21px | -0.042px | #858C98 |
| Date chip active | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 500 | 20.25px | normal | #F4F5F7 |
| Date chip inactive | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 500 | 20.25px | normal | #B4BAC4 |
| Dropdown trigger | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 400 | 21px | -0.042px | #F4F5F7 |
| Empty state description | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 400 | 17.825px | -0.028px | #858C98 |

## Demo

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Date chip active | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 500 | 20.25px | normal | #F4F5F7 |
| Date chip inactive | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 500 | 20.25px | normal | #B4BAC4 |
| Hero kicker | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 600 | 16.8px | 0.96px | #F4F5F7 |
| Page title | Inter Variable, Inter, Segoe UI, sans-serif | 32px | 600 | 38.4px | -0.768px | #F4F5F7 |
| Page description | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 400 | 21.7px | -0.028px | #B4BAC4 |
| Source label | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 500 | 16.8px | normal | #858C98 |
| Toggle active | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 700 | 17.25px | normal | #F4F5F7 |
| Toggle inactive | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 700 | 17.25px | normal | #858C98 |
| KPI label | Inter Variable, Inter, Segoe UI, sans-serif | 11px | 700 | 13.75px | normal | #858C98 |
| KPI value | Inter Variable, Inter, Segoe UI, sans-serif | 20px | 600 | 20px | -0.5px | #F0F4F2 |
| KPI note | Inter Variable, Inter, Segoe UI, sans-serif | 10.5px | 400 | 15.75px | -0.028px | #9EADA7 |
| Panel subtitle | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 400 | 19.2px | -0.028px | #9EADA7 |
| Panel title | Inter Variable, Inter, Segoe UI, sans-serif | 15px | 600 | 21px | -0.18px | #F0F4F2 |
| Panel body | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 400 | 21px | -0.028px | #F4F5F7 |
| Section heading | Inter Variable, Inter, Segoe UI, sans-serif | 20px | 600 | 26px | -0.36px | #E8EFEB |

## Maps

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Date chip active | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 500 | 20.25px | normal | #F4F5F7 |
| Category chip active | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 500 | 18px | normal | #F4F5F7 |
| Category chip inactive | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 500 | 18px | normal | #B4BAC4 |
| Category chip count | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 500 | 17.25px | 0.115px | #858C98 |
| KPI label/value | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 500 | 18px | normal | #858C98 |
| KPI value strong | Inter Variable, Inter, Segoe UI, sans-serif | 22px | 600 | 27.5px | -0.55px | #F4F5F7 |
| Insights button | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 500 | 21px | normal | #FFFFFF |
| Map empty title | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 700 | 21px | -0.028px | #F4F5F7 |
| Map empty description | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 400 | 21px | -0.028px | #B4BAC4 |

## Advances — Event Listing

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Kicker | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 700 | 17.25px | 0.92px | #F4F5F7 |
| Page title | Inter Variable, Inter, Segoe UI, sans-serif | 34px | 700 | 37.4px | -1.19px | #F4F5F7 |
| Page description | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 400 | 21.7px | -0.028px | #B4BAC4 |
| Role note | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 500 | 18px | -0.028px | #858C98 |
| Scope label | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 700 | 14.375px | 0.1725px | #F4F5F7 |
| Scope value | Inter Variable, Inter, Segoe UI, sans-serif | 21px | 700 | 21px | -0.63px | #F4F5F7 |
| Scope note | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 400 | 16.25px | normal | rgb(214, 184, 191) |
| Filter label | Inter Variable, Inter, Segoe UI, sans-serif | 11px | 650 | 16.5px | 0.44px | #858C98 |
| Search input | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 400 | 19.5px | normal | #F4F5F7 |
| Select value | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 400 | normal | normal | #F4F5F7 |
| Eyebrow | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 700 | 17.25px | 0.92px | #F4F5F7 |
| Count pill | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 600 | 18px | -0.028px | #B4BAC4 |
| Table heading | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 600 | 16.8px | 0.42px | #B4BAC4 |
| Table cell | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 400 | 19.575px | -0.028px | #F4F5F7 |
| Event title | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 700 | 19.575px | -0.028px | #F4F5F7 |
| Event meta | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 400 | 17.4px | -0.028px | #858C98 |
| Event code | Cascadia Code, Consolas, monospace | 11px | 600 | 15.95px | -0.028px | #F04C62 |
| FOT title | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 650 | 18.85px | -0.028px | #F4F5F7 |
| FOT meta | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 400 | 17.4px | -0.028px | #858C98 |
| Date cell | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 500 | 19.575px | -0.028px | #F4F5F7 |
| Money value | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 700 | 18.85px | -0.028px | #F4F5F7 |
| Money meta | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 400 | 17.4px | -0.028px | #858C98 |
| Status badge | Inter Variable, Inter, Segoe UI, sans-serif | 11px | 700 | 11px | -0.028px | #B4BAC4 |
| Status note | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 400 | 17.4px | -0.028px | #858C98 |
| Open link/button | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 400 | 19.575px | -0.028px | #B4BAC4 |
| Table footer | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 400 | 18px | -0.028px | #858C98 |
| Page note | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 400 | 18px | -0.028px | #858C98 |

## Advances — Event Detail

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Page title | Inter Variable, Inter, Segoe UI, sans-serif | 34px | 700 | 37.4px | -1.19px | #F4F5F7 |
| Status badge | Inter Variable, Inter, Segoe UI, sans-serif | 11px | 700 | 11px | -0.028px | #B4BAC4 |
| Detail location | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 400 | 18.85px | -0.028px | #B4BAC4 |
| Detail dates | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 400 | 18.85px | -0.028px | #B4BAC4 |
| Amount label | Inter Variable, Inter, Segoe UI, sans-serif | 11px | 650 | 16.5px | 0.66px | #858C98 |
| Amount value | Inter Variable, Inter, Segoe UI, sans-serif | 27px | 700 | 31.05px | -0.81px | #F4F5F7 |
| Amount note | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 400 | 18.125px | -0.028px | #858C98 |
| Stepper title | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 650 | 15.6px | -0.028px | #F4F5F7 |
| Stepper meta | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 400 | 16.875px | -0.028px | #858C98 |
| Tab active | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 600 | 19.5px | normal | #F4F5F7 |
| Tab inactive | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 600 | 19.5px | normal | #858C98 |
| Card heading | Inter Variable, Inter, Segoe UI, sans-serif | 16px | 700 | 24px | -0.24px | #F4F5F7 |
| Fact label | Inter Variable, Inter, Segoe UI, sans-serif | 11px | 600 | 16.5px | -0.028px | #858C98 |
| Fact value | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 650 | 20.25px | -0.028px | #F4F5F7 |
| Section label | Inter Variable, Inter, Segoe UI, sans-serif | 11px | 700 | 16.5px | 0.66px | #858C98 |
| Body text | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 400 | 22.275px | -0.028px | #B4BAC4 |
| Details label | Inter Variable, Inter, Segoe UI, sans-serif | 11px | 600 | 16.5px | -0.028px | #858C98 |
| Details value | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 550 | 18.125px | -0.028px | #B4BAC4 |
| Money label | Inter Variable, Inter, Segoe UI, sans-serif | 10.5px | 650 | 15.75px | 0.315px | #858C98 |
| Money value | Inter Variable, Inter, Segoe UI, sans-serif | 15px | 700 | 22.5px | -0.3px | #F4F5F7 |
| Attachment name | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 600 | 18.75px | -0.028px | #F4F5F7 |
| Attachment meta | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 400 | 18.125px | -0.028px | #858C98 |

## Advances — Create / Edit Form (Operations Manager)

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Back link | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 600 | 19.5px | -0.028px | #858C98 |
| Kicker | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 700 | 17.25px | 0.92px | #F4F5F7 |
| Page title | Inter Variable, Inter, Segoe UI, sans-serif | 34px | 700 | 37.4px | -1.19px | #F4F5F7 |
| Page description | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 400 | 21.7px | -0.028px | #B4BAC4 |
| Section number | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 700 | 18px | -0.028px | #F04C62 |
| Section title | Inter Variable, Inter, Segoe UI, sans-serif | 16px | 700 | 24px | -0.24px | #F4F5F7 |
| Section description | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 400 | 18.75px | -0.028px | #858C98 |
| Field label | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 650 | 18px | -0.028px | #B4BAC4 |
| Input placeholder | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 400 | 18.9px | normal | #F4F5F7 |
| Field counter | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 500 | 18.125px | -0.028px | #858C98 |
| Upload title | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 650 | 19.5px | -0.028px | #F4F5F7 |
| Upload meta | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 400 | 18.125px | -0.028px | #858C98 |
| Aside card title | Inter Variable, Inter, Segoe UI, sans-serif | 21px | 700 | 31.5px | -0.63px | #F4F5F7 |
| Readiness value | Inter Variable, Inter, Segoe UI, sans-serif | 21px | 700 | 31.5px | -0.63px | #F4F5F7 |
| Checklist item | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 400 | 18.75px | -0.028px | #858C98 |
| Aside note | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 400 | 18px | -0.028px | #858C98 |
| Next steps | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 400 | 18px | -0.028px | #858C98 |
| Form action primary | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 600 | 13px | normal | #FFFFFF |
| Form action secondary | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 600 | 13px | normal | #F4F5F7 |

## Admin — User Management

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Top tab active | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 600 | 21px | -0.042px | #F4F5F7 |
| Top tab inactive | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 500 | 21px | -0.042px | #858C98 |
| Workspace tab active | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 600 | 21px | -0.042px | #F4F5F7 |
| Workspace tab inactive | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 500 | 21px | -0.042px | #858C98 |
| Panel title | Inter Variable, Inter, Segoe UI, sans-serif | 20px | 600 | 26px | -0.36px | #F4F5F7 |
| Panel count | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 600 | 19.5px | -0.028px | #F4F5F7 |
| Filter chip | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 500 | 18px | normal | #F4F5F7 |
| Filter chip active | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 500 | 18px | normal | #F4F5F7 |
| Filter chip strong | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 500 | 18.75px | normal | #B4BAC4 |
| Status switch active | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 500 | 19.5px | normal | #F4F5F7 |
| Search input | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 400 | 21px | -0.042px | #F4F5F7 |
| Filter select | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 400 | normal | -0.042px | rgb(242, 242, 242) |
| Check pill | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 650 | 17.25px | -0.028px | #DEDEDE |
| Add button | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 500 | 21px | -0.042px | #FFFFFF |
| Table heading | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 600 | 16.8px | 0.42px | #B4BAC4 |
| Table cell | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 400 | 19.575px | -0.028px | #B4BAC4 |
| Role badge | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 500 | 16.675px | -0.028px | #F3B64B |
| Table footer | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 750 | 18px | 0.6px | #858C98 |
| Pagination summary | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 750 | 18.75px | -0.028px | #B4BAC4 |
| Page size select | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 650 | normal | normal | #F4F5F7 |

## Admin — Add / Edit User Modal

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Modal title | Inter Variable, Inter, Segoe UI, sans-serif | 15px | 600 | 21px | -0.27px | #F4F5F7 |
| Form label | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 400 | 21px | -0.028px | #F4F5F7 |
| Input/select | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 400 | 21px | -0.042px | #F4F5F7 |
| Modal cancel | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 500 | 14px | -0.042px | #F4F5F7 |

## Admin — User Directory

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Section title | Inter Variable, Inter, Segoe UI, sans-serif | 20px | 600 | 26px | -0.36px | #F4F5F7 |
| Search input | Inter Variable, Inter, Segoe UI, sans-serif | 13px | 400 | 19.5px | normal | #F4F5F7 |
| Segment active | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 700 | 18.75px | normal | #F4F5F7 |
| Segment inactive | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 700 | 18.75px | normal | #858C98 |
| Table heading | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 600 | 16.8px | 0.42px | #B4BAC4 |
| Table cell | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 650 | 19.575px | -0.028px | #B4BAC4 |
| Table cell strong | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 500 | 19.575px | -0.028px | #F4F5F7 |
| Role badge | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 500 | 16.1px | -0.028px | #F3B64B |

## Admin — Products

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Table heading | Inter Variable, Inter, Segoe UI, sans-serif | 12px | 600 | 16.8px | 0.42px | #B4BAC4 |
| Table cell | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 650 | 19.575px | -0.028px | #F4F5F7 |
| Search input | Inter Variable, Inter, Segoe UI, sans-serif | 12.5px | 600 | 17.5px | normal | #F4F5F7 |
| Add/Export button | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 600 | 21px | -0.07px | #FFFFFF |
| Status dot/label | Inter Variable, Inter, Segoe UI, sans-serif | 13.5px | 650 | 19.575px | -0.028px | #F4F5F7 |

## Not Found (404) / Access Denied shell

| Element | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color |
|---|---|---:|---:|---:|---:|---|
| Page title | Inter Variable, Inter, Segoe UI, sans-serif | 25px | 800 | 37.5px | -1px | #F4F5F7 |
| Description | Inter Variable, Inter, Segoe UI, sans-serif | 11.5px | 400 | 18.4px | -0.028px | #858C98 |
| Action button | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 500 | 14px | -0.042px | #F4F5F7 |
| 404 code | Inter Variable, Inter, Segoe UI, sans-serif | 100px | 800 | 100px | -8px | #DFE8D9 |
| Title | Inter Variable, Inter, Segoe UI, sans-serif | 25px | 800 | 37.5px | -1px | #F4F5F7 |
| Primary button | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 500 | 14px | -0.042px | #FFFFFF |
| Secondary button | Inter Variable, Inter, Segoe UI, sans-serif | 14px | 500 | 14px | -0.042px | #F4F5F7 |

## Appendix — Shared states & overlays (CSS-verified)

These elements were inspected directly in the stylesheets because their state was not visible in the captured route. They are included for completeness and are standardized in the implementation.

| Element / Selector | Font Family | Approx. Size | Weight | Line Height | Letter Spacing | Text Color | Source |
|---|---|---:|---:|---:|---:|---|---|
| Empty state heading (`.empty-state strong`) | Inter Variable | 15px | 500 | normal | normal | var(--ink) | styles-redesign.css:2043 |
| Empty state description (`.empty-state p`) | Inter Variable | 11.5px | 400 | 1.55 | -0.002em | var(--muted) | styles.css:910 |
| Error state copy (`.error-state .state-copy`) | Inter Variable | 14px (inherited) | 400 | 1.5 | -0.002em | var(--ink-soft) | styles.css / styles-redesign.css |
| Toast message (`.toast`) | Inter Variable | 13.5px | 400 | 1.45 | -0.002em | var(--ink) | styles-dashboard.css:657 |
| Loading tagline (`.global-loading-tagline`) | Inter Variable | clamp(13px, 1.05vw, 16px) | 500 | 1.45 | 0.01em | #1D1F24 token | styles-loading.css:178 |
| Loading status text (`.global-loading-text`) | Inter Variable | clamp(21px, 2.35vw, 34px) | 450 | 1.3 | -0.015em | loading text token | styles-loading.css:198 |
| Loading footer (`.global-loading-footer`) | Inter Variable | clamp(12px, 1.1vw, 16px) | 500 | 1.4 | 0.005em | loading text token | styles-loading.css:246 |
| Module placeholder heading (`.placeholder-copy h2`) | Inter Variable | 27px | 800 | 1.15 | -0.045em | var(--ink) | styles.css:3342 |
| Module placeholder note (`.placeholder-note`) | Inter Variable | 9.5px | inherited | 1.6 | -0.002em | var(--muted) | styles.css:3385 |
| Module status chip (`.module-chip`) | Inter Variable | 10px | 600 (CSS) | 1.4 | 0.02em | var(--green-700) | styles.css:727 |
| Global search empty state (`.global-search-empty`) | Inter Variable | 13px | 400 | 1.5 | -0.002em | var(--muted) | styles-dashboard.css:455 |
| Form input placeholder (generic) | Inter Variable | inherited from input | 400 | inherited | normal | var(--muted) | styles-redesign.css / styles-midnight.css |
| Navigation tooltip / title attribute | System browser tooltip | Browser default | Browser default | Browser default | Browser default | Browser default | Native `title` attribute |

### Notes on omitted / state-dependent elements

- **Chart SVG labels:** computed `color` is inherited body color; visible SVG text uses `fill: #858C98` (axis labels) and `#F4F5F7` / inherited ink for values. They are listed under Home as `Chart axis label` and `Chart x-axis label`.
- **Hidden/empty-state content:** Activities feed and Demo tabular grids were empty for the captured date/geography filters, so their table row typography is governed by the shared `.demo-table` / `.empty-state` rules recorded above and in Document 4. Earlier populated table captures confirmed `12px/600` headers and `13px–13.5px/400` body cells.
- **Theme scope:** The Light theme shares component markup/classes but resolves color tokens from `:root`; dark color values above correspond to I2V Midnight Graphite. Color is not changed by the typography standardization layer.
