# Database Analysis

Date: 2026-12-14

Database: local SQL Server `AttendanceManagementDB`. All business values are
legacy text columns; no schema migration was applied for this phase.

## Tables Used

### Demos

Relevant columns:

```text
_id, DemoLocalId, FarmerName, FarmerMobile, MobileNumber, Crop, CropValue,
BrandName, SelectBrandForDemo, SelectBrandForDemoValue, DemoDetails, JsonData,
DateOfDemoActivity, DemoStatus, TotalAcres, Expense, IsActive,
CreatedBy, CreatedDate, LocalCreatedDate, L1..L5, TenantId, TenantName
```

### SeedDemos

Same shape with `SeedDemoLocalId`, `SeedDemoDetails` and `SeedDemoStatus`.

### Expense

Relevant columns:

```text
_id, ExpenseLocalId, UserName, FirstName, ExpenseType, ExpenseAmount,
TotalExpenseAmount, ExpenseClaimedOn, ExpenseApprovalstatus, ExpenseRemarks,
SupervisorUserName, CreatedBy, CreatedDate, L1..L5, TenantId, TenantName
```

### GeneralActivities

Relevant columns:

```text
_id, GeneralActivityId, GeneralLocalId, GeneralActivity, Activity,
GeneralActivityValue, ActivityValue, GeneralActivityFarmerName,
GeneralActivityFarmerMobile, CropValue, BrandValue, GeneralActivityRemarks,
DateOfGeneralActivity, Status, IsSync, Expense, ExpenseRequired,
FirstName, RoleId, RoleName, CreatedBy, CreatedDate, L1..L5,
TenantId, TenantName
```

### Leaves

Relevant columns:

```text
_id, UserName, UserFirstName, LeavePurpose, FromDate, ToDate, LeaveStatus,
Remarks, CreatedBy, CreatedDate, RoleId, RoleName, L1..L5,
TenantId, TenantName
```

### FieldDays

Used only for the demo summary metric. Relevant columns include
`DemoLocalId`, `DateOfFieldDay`, `CreatedBy`, `Expense`, `NoOfFarmers`,
`NoOfRetailers`, hierarchy and tenant fields.

## Live Snapshot

| Table | Rows at verification |
|---|---:|
| UserDetails | 1,219 |
| Attendence | 167,425 |
| Demos | 866 |
| SeedDemos | 649 |
| Expense | 1,476 |
| GeneralActivities | 60,929 |
| Leaves | 264 |
| FieldDays | 9 |

Counts are live and can change as real users continue to work.

## Metric Definitions Used

The legacy data does not provide a single authoritative formula for the four
demo summary cards. The implementation uses these explicit, documented
definitions:

| Card | Definition |
|---|---|
| Demos | Count of the current user's rows in `Demos` or `SeedDemos` |
| Observations | CP: rows with non-empty `EfficacyValue` or a status other than `DemoInitiated`; Seed: rows with `SeedDemoStatus` other than `DemoInitiated` |
| Field days | Count of `FieldDays` rows created by the current user |
| Expense | Sum of `Expense` text values on the current user's demo rows |

These definitions are deliberately conservative and are not presented as a
replacement for a future confirmed business rule.

## Data Integrity

- New demo rows are inserted as `DemoInitiated`.
- New expenses start at approval status `0`.
- New leaves start at leave status `0`.
- Activity rows are inserted with `Status=Completed` and `IsSync=0`.
- All writes use the authenticated username and tenant.
- Test rows were removed after verification.