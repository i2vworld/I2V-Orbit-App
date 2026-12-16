# Visual Comparison Report

Date: 2026-12-14

## Reference Files Present

The actual local references are:

```text
documentation/screenshots/Addactivity.jpeg
documentation/screenshots/CP demo list.jpeg
documentation/screenshots/Seed Demo list.jpeg
documentation/screenshots/Expenses.jpeg
documentation/screenshots/Leaves.jpeg
```

The prompt also mentioned `.webp` names; those exact files are not present.
The `.jpeg` files above are authoritative.

## Implemented Captures

```text
captures/01-dashboard-all-features.png
captures/02-dashboard-head-office.png
captures/03-cp-demo-empty.png
captures/04-cp-demo-saved.png
captures/05-add-cp-demo.png
captures/06-add-activity.png
captures/07-expenses-empty.png
captures/08-expenses-saved.png
captures/09-add-expense.png
captures/10-leaves-list.png
captures/11-add-leave.png
captures/12-leaves-saved.png
captures/13-seed-demo-empty.png
```

Captures are RN Web renders at 430 x 932. Native Android status/navigation bars
are not included.

## Comparison

| Area | Reference intent | Implemented |
|---|---|---|
| Dashboard | Add activity action plus CP/Seed/Expense/Leaves feature tiles | Red Add activity button and 2-column permission grid |
| Permission variation | Only granted items visible | Head Office shows Leaves only; Add Activity absent |
| CP Demo | Summary metrics, search, Add Demo, list | Same structure with real backend metrics and empty state |
| Seed Demo | Same shared list pattern | Shared screen with `source=SEED` |
| Add Activity | Field activity form | Activity chips and farmer/crop/brand/remarks fields |
| Expenses | Two tabs, empty state, Add Expense | Pending/submitted tabs, empty state, create form |
| Leaves | Two tabs, empty state, New leave request | Real leave rows, tabs, empty state and create form |
| Branding | GroundOps red, black, white cards | Existing red/black/white design tokens retained |

## Known Visual Differences

- The reference screens are native Android captures; implementation captures
  are RN Web.
- Currency is shown as `INR` in the verification build rather than a rupee
  glyph.
- No native device was available for a physical Expo Go capture.