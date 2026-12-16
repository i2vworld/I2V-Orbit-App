# Mobile UI Implementation

Date: 2026-12-14

## Dashboard

`DashboardScreen` keeps the existing attendance card and footer. The static
Leaves card was replaced by:

- a red centered `Add activity` button when `FT0028` is granted;
- a two-column white feature grid when at least one dashboard feature is
  granted;
- a full-width tile when only one feature is granted;
- no empty space or placeholder tile for features that are not granted.

The order is fixed: CP Demo, Seed Demo, Expenses, Leaves.

## Shared Components

| File | Purpose |
|---|---|
| `WorkspaceHeader.tsx` | Black workspace header with back arrow and centered title |
| `FormField.tsx` | Label, required marker and styled text input |
| `FeatureGuard.tsx` | Loading, error, denied and guarded-screen states |
| `DashboardFeatureGrid.tsx` | Dynamic 2-column grid with stable order |
| `AddActivityButton.tsx` | Red primary action used by the dashboard |

## CP Demo / Seed Demo

`DemoListScreen.tsx` is shared by both routes.

- Black header with CP Demo or Seed Demo title.
- Summary card with Demos, Observations, Field days and Expense.
- Search field for farmer, crop or brand.
- Red Add Demo button.
- Empty state text and pull-to-refresh.
- Row shows farmer, crop/brand, date, status and acres.
- Add Demo screen collects farmer name, mobile, crop, brand, acres and date.

## Add Activity

`AddActivityScreen.tsx` provides:

- activity type chips: Farmer meeting, Retailer visit, Field day, Training;
- farmer name (required), mobile, crop, brand and remarks;
- save button with in-flight state and global success/error toast.

## Expenses

`ExpensesScreen.tsx` provides:

- black header;
- two tabs: My approval pending and Expenses submitted;
- red Add Expense button;
- empty state per tab;
- row with type, amount, date and status label;
- Add Expense form with type chips, amount, date and remarks.

## Leaves

`LeavesScreen.tsx` was redesigned to match the supplied reference direction:

- black header;
- To be approved and Approved / Rejected tabs;
- red New leave request button;
- real current-user leave rows;
- empty state "No leave requests";
- New Leave Request form with purpose chips, start/end dates and remarks.

## Visual Notes

- Currency is displayed as `INR` rather than a Unicode rupee glyph to avoid
  legacy text-encoding issues in the RN Web verification build.
- The design uses the existing GroundOps red, black header, white cards and
  light grey workspace background.
- Browser captures are 430 x 932 RN Web renders, not native Android captures.