# Activity Submission Success Flow & Add Expense Prompt

Date: 2026-12-16

> Photo rule update (2026-12-16): submission now requires at least one captured
> photo and accepts up to five. All five vertical capture sections remain
> available; any one section is sufficient and the others are optional.

## References Inspected

The actual files in `documentation/screenshots` are JPEGs (not `.webp`):

```text
after click save button original.jpeg       1080 x 2340  Saving... loading state
after reloading happens original.jpeg       1080 x 2340  success stage 1 (no checkmark)
after reloading happens original2.jpeg       738 x 1600  success stage 2 (checkmark)
addexpensepopuporiginal.jpeg                 738 x 1600  Add Expense confirmation
```

## Implemented Workflow

1. Save validates fields and at least one photo (maximum five).
2. Save is locked immediately using both React state and a synchronous ref lock.
3. The existing multipart activity API is called; no success is shown before the
   backend confirms persistence.
4. While in flight:
   - Save button turns grey `#757575` and displays a white 3/4-arc spinner and
     exact text `Saving...`;
   - the form/scroll position stays unchanged;
   - a centered white rounded loading card with a teal rotating arc is shown
     (matching the loading reference);
   - Save is disabled and duplicate taps are ignored.
5. After backend success:
   - the pending expense decision is persisted under the authenticated user;
   - `ActivitySuccessModal` runs one continuous animation:
     - card/overlay fade and scale in;
     - stage 1: light-green outer ring with smaller green inner circle;
     - ring/inner circles expand;
     - stage 2: white rounded checkmark appears;
     - exact message `Activity saved and sent successfully`.
6. On animation completion:
   - modal and loading overlay close;
   - navigation pops to `ActivityItems` (`Select activity` / `Farmer Engagement`);
   - search is reset and the list scrolls to the top, preserving the original
     activity order and cards;
   - the saved activity is already in SQL Server; no resubmission occurs.
7. `ActivityItemScreen` reads the persisted pending expense decision and shows
   `AddExpensePromptModal` over the activity selection screen.
8. `No` clears the pending decision and stays on the activity list.
9. `Yes, Add Expense` clears the pending decision and opens the existing
   `AddExpenseScreen` with the saved activity id, name and category.

## Persistence and Duplicate Handling

### Pending expense decision

```text
mobile/groundops-mobile/src/services/storage/pendingExpensePromptStorage.ts
```

- Native: `expo-secure-store`.
- Web: `localStorage`.
- Key is per authenticated username:
  `groundops.mobile.pendingExpensePrompt.v1.<username>`.
- Stored after backend success, before the success modal begins.
- `DashboardScreen` restores an unanswered decision after app/session restart by
  navigating to `ActivityItems`; `ActivityItemScreen` then loads it on focus.
- `No` and `Yes` both clear the record before continuing. Reloading after either
  decision does not show the prompt again.
- The prompt is associated with the exact saved activity transaction id.

### Activity submission

- `POST /api/mobile/farmer-meetings` uses existing `clientRequestId` idempotency
  stored in `JsonData` and queried by `CreatedBy + GeneralActivity`.
- `submitLockRef` blocks rapid duplicate Save taps before React re-renders.
- After success, the form is popped and is not auto-resubmitted on reload.
- The backend returns the existing row/id for a repeated request id.

### Expense submission

- `Expense.ActivityLocalId = GeneralActivities.GeneralLocalId` is the
  relationship key.
- The backend derives the activity local id, display name, codes and details from
  the saved activity after checking `_id + CreatedBy + TenantId + Status`.
- Another user's activity id is rejected with `403`.
- An existing expense for the same activity returns the existing expense id with
  `Expense already added for this activity.` and inserts no second row.

## Backend and Database

### Tables reused

```text
dbo.GeneralActivities   activity transaction + up to five photo references
dbo.Expense             expense transaction + activity relationship
dbo.ExpenseMaster       database-backed expense type/subtype categories
```

No new table, migration or parallel expense module was created.

### APIs

Reused:

```text
POST /api/mobile/farmer-meetings                    multipart activity + 1-5 photos
GET  /api/mobile/farmer-meetings/options
GET  /api/mobile/farmer-meetings/{id}
GET  /api/mobile/farmer-meetings/photos/{fileName}
GET  /api/mobile/workspace/expenses
POST /api/mobile/workspace/expenses
```

Added extension:

```text
GET /api/mobile/workspace/expenses/options
```

Returns `ExpenseMaster` types grouped with their subtypes for the authenticated
tenant. Current local data:

```text
Others      -> hdhhjd
Stationary  -> PENS
Hamali      -> Transportation
```

`POST /api/mobile/workspace/expenses` accepts optional `expenseTypeId`,
`expenseSubTypeId`, and `activityId` while retaining legacy `expenseType` string
support. When activity-linked, the server stores:

```text
Expense.Activity             = GeneralActivities.Activity (LC0043)
Expense.ActivityValue        = GeneralActivities.ActivityValue (Farmer Engagement)
Expense.GeneralActivity      = selected activity code (e.g. LKP0527)
Expense.GeneralActivityValue = selected activity display name
Expense.ActivityLocalId      = GeneralActivities.GeneralLocalId
Expense.ActivityType         = selected activity display name
Expense.ActivityDetails      = saved activity JsonData
Expense.DateOfGeneralActivity, GeneralActivityVillage,
GeneralActivityFarmersCount, GeneralActivityRemarks,
BrandValue, CropValue
Expense.ExpenseType, ExpenseTypeId, ExpenseList, ExpenseAmount,
TotalExpenseAmount, ExpenseClaimedOn, ExpenseApprovalstatus='0',
ExpenseRemarks, Month, Year, MonthYear, SupervisorUserName,
UserName, CreatedBy, TenantId, L1..L5
```

`ExpenseMaster` selection is validated against tenant, type id and subtype id;
names are resolved from the database, not trusted from the client.

### Existing relationships confirmed

```text
GeneralActivities.CreatedBy / TenantId  -> owner scope
Expense.CreatedBy / TenantId           -> owner scope
Expense.ActivityLocalId                -> GeneralActivities.GeneralLocalId
```

## Add Expense Screen Reuse

`AddExpenseScreen` is the existing screen, extended rather than replaced:

- loads types/subtypes from `/api/mobile/workspace/expenses/options`;
- shows a `LINKED ACTIVITY` card when opened from the completed activity;
- preserves amount, date and remarks fields;
- submits through existing `createExpense`;
- displays backend errors and preserves inputs for retry;
- succeeds and returns to the activity selection screen.

The standalone Expenses -> Add Expense path uses the same database-backed
options.

## Test Results

### Backend / build

```text
Maven full suite: 184 tests, 0 failures, 0 errors
Mobile TypeScript: passed
Expo web export: passed
Expo Android Hermes export: passed
```

### Live workflow tests

| Test | Result |
|---|---|
| Submit Farmer meeting and show loading/success | Pass (Flow A/D) |
| Submit Farmer field visit and Yes -> Add Expense | Pass (Flow B) |
| Submit Charcha vedika / Panal and reload while pending | Pass (Flow C) |
| All ten eligible shared-form activities submit + 5 photos + retrieval (maximum-photo run) | Pass (10/10) |
| Submit with one photo (2026-12-16 rule) | Pass: `200`, `photoCount=1`; one photo reference; detail `photos=1`; photo GET `200` |
| Submit with zero photos (2026-12-16 rule) | Pass: `400 At least one photo is required.` |
| Submit with six photos (2026-12-16 rule) | Pass: `400 A maximum of five photos is allowed.` |
| Browser UI one-photo Save (2026-12-16 rule) | Pass: success modal and Add Expense prompt appeared; No cleared pending; QA row/file cleaned |
| Product demonstration stays on existing form | Pass (unchanged) |
| Others stays on existing form | Pass (unchanged) |
| Yes opens AddExpense linked to saved activity id | Pass |
| No closes prompt, creates no expense, clears pending | Pass |
| Reload after No does not show prompt | Pass |
| Reload/login during unanswered pending restores prompt on Select activity | Pass |
| Rapid Save taps create only one activity | Pass |
| Backend duplicate activity request is idempotent | Pass (existing mechanism) |
| Duplicate expense request returns same id and inserts no second row | Pass |
| Other user's activity cannot be linked | `403` |
| Submitted photos (1-5) remain linked/retrievable | Pass (one-photo and five-photo runs) |
| Network failure on activity save | Blocked API -> error toast, no modal, `Save` restored, fields + 5 photos preserved; retry succeeded |
| Expense API failure | Blocked endpoint -> error toast, form stayed, amount preserved, button restored |
| Pending storage clean after No/Yes | Pass (`pendingKeys=[]`) |
| QA rows/files cleanup | Pass (0 test activities/expenses; real row/files retained) |

### End-to-end database evidence

Farmer field visit Yes flow (cleaned after verification):

```text
Activity: 179741109628265631
  GeneralActivity=LKP0527, GeneralLocalId=c267262e-2c04-4591-92e7-f9ceb9b48d90
Expense: 179741110517628892
  ExpenseType=Stationary, ExpenseTypeId=LKP0402
  Amount=275.5, ActivityLocalId=c267262e-2c04-4591-92e7-f9ceb9b48d90
  GeneralActivity=LKP0527, ActivityType=Farmer field visit
  TenantId=TE000001, MonthYear=DEC-26
Duplicate request -> same expense id, message "Expense already added for this activity."
```

Backend repair path also verified with Charcha vedika / Panal and Stationary/PENS,
including Plan `ExpenseList` JSON and duplicate prevention. All test rows/files
were removed. The retained real activity `179724607000459059` has no linked
expense and its five JPEGs remain.

## Visual Comparison

Files in `documentation/activity-success-expense/captures/` and
`pixel_metrics.json`. Region metrics compare the actual dialog/modal crops against
the original screenshots:

| Region | MAE | RMSE | Pixels > 24 |
|---|---:|---:|---:|
| Success stage 1 modal | 5.766 | 27.005 | 5.16% |
| Success stage 2 modal | 6.526 | 27.916 | 6.41% |
| Add Expense dialog | 10.604 | 37.358 | 8.34% |
| Loading Save button | 5.958 | 26.692 | 5.74% |

Geometry checks:

```text
Success modal: reference x78..659/y500..1095; corrected x77..660/y502..1097
Stage-2 ring: reference x239..498/y579..839; corrected x239..498/y580..838
Stage-2 inner: reference x250..487/y591..827; corrected x250..487/y592..829
Add dialog: reference x77..660/y557..1038; corrected x77..660/y560..1039
Loading button grey: rgb(117,117,117); rounded button height matches
```

Screenshots:

```text
documentation/screenshots/activity-save-loading-clean-738x1600.png
documentation/screenshots/activity-success-modal-stage1-clean-738x1600.png
documentation/screenshots/activity-success-modal-stage2-clean-738x1600.png
documentation/screenshots/add-expense-prompt-clean-738x1600.png
documentation/screenshots/add-expense-linked-form-738x1600.png
documentation/screenshots/add-expense-prompt-restored-after-reload-738x1600.png
documentation/screenshots/activity-save-failure-738x1600.png
documentation/screenshots/add-expense-api-failure-738x1600.png
```

## Files Changed

Mobile:

```text
src/components/farmerEngagement/FarmerEngagementActivityForm.tsx
src/components/farmerEngagement/ActivitySavingOverlay.tsx          new
src/components/farmerEngagement/ActivitySuccessModal.tsx           new
src/components/expenses/AddExpensePromptModal.tsx                  new
src/services/storage/pendingExpensePromptStorage.ts                new
src/screens/activities/ActivityItemScreen.tsx
src/screens/activities/FarmerEngagementFormScreen.tsx
src/screens/dashboard/DashboardScreen.tsx
src/screens/expenses/AddExpenseScreen.tsx
src/navigation/AppNavigator.tsx
src/constants/farmerEngagementActivities.ts
src/services/api/workspaceService.ts
src/types/workspace.types.ts
```

Backend:

```text
src/main/java/com/attendance/management/service/MobileWorkspaceService.java
src/main/java/com/attendance/management/dto/MobileWorkspaceDto.java
src/main/java/com/attendance/management/controller/MobileWorkspaceController.java
src/test/java/com/attendance/management/controller/MobileWorkspaceControllerTest.java
```

## Limitations

- No Android SDK, emulator, adb or physical device is available. Fresh captures
  are RN Web at the 738 x 1600 reference viewport; native Android status bar and
  camera were not physically captured.
- Web reload loses the in-memory auth session, so the reload-restore test logs in
  again before restoring the pending decision. Native persistence uses
  `expo-secure-store` for both session and pending decision.
- A mid-upload partial-file failure was not induced live; backend copy failure
  cleanup/transaction rollback is implemented and existing tests pass.
- The expense categories shown are the current local `ExpenseMaster` rows,
  including the existing `hdhhjd` subtype name.
