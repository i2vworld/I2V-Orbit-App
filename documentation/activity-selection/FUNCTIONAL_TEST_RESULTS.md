# Functional Test Results

Date: 2026-12-14

## UI Flow

| Step | Result |
|---|---|
| Login with local account | Passed |
| Dashboard loads | Passed |
| Add activity visible with FT0028 | Passed |
| Add activity hidden without FT0028 | Passed |
| Category list loads from backend | Passed |
| Category search (`advert`) | Passed: General Advertising only |
| Select Farmer Engagement | Passed |
| Item list loads | Passed: 12 database rows |
| Item search (`meeting`) | Passed: Farmer meeting only |
| Select Farmer meeting | Passed |
| Activity form opens | Passed |
| Save activity | Passed |
| Back navigation | Passed |
| Dashboard after save | Passed |
| Existing attendance functionality | Unchanged |

## Actual Saved Form Values

UI form save produced a `GeneralActivities` row with:

```text
Activity = LC0043
ActivityValue = Farmer Engagement
GeneralActivity = LKP0518
GeneralActivityValue = Farmer meeting
Farmer name = QA UI Farmer Meeting
Crop = Paddy
Tenant = TE000001
```

The row was deleted after the test. No test rows remain.

## Loading and Empty States

The screens implement:

- loading spinner;
- error text plus retry;
- no-results message when search is non-empty;
- empty message when no active records exist;
- pull-free scrolling with the search field fixed.

## Duplicate Navigation

Both category and item selection use a short navigation lock so repeated taps
cannot open duplicate screens.

## Selection Preservation

Back navigation returns to the still-mounted category/item screen, preserving
the selected category and its search state.

## API/UI Alignment

The UI displays only active records returned by the API. The inactive category
and item verification proved both server-side filtering and UI absence.