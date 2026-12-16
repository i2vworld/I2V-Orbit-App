# Farmer Meeting Changed Files

Updated: 2026-12-16

## Backend

```text
backend/AttendanceManagementSystem/backend/src/main/java/com/attendance/management/controller/MobileFarmerMeetingController.java
backend/AttendanceManagementSystem/backend/src/main/java/com/attendance/management/service/MobileFarmerMeetingService.java
backend/AttendanceManagementSystem/backend/src/main/java/com/attendance/management/service/MobileFotAssignmentService.java
backend/AttendanceManagementSystem/backend/src/main/java/com/attendance/management/service/FarmerEngagementActivities.java
backend/AttendanceManagementSystem/backend/src/main/java/com/attendance/management/dto/MobileFarmerMeetingDto.java
backend/AttendanceManagementSystem/backend/src/main/resources/application.properties
backend/AttendanceManagementSystem/backend/src/test/java/com/attendance/management/controller/MobileFarmerMeetingControllerTest.java
backend/AttendanceManagementSystem/backend/src/test/java/com/attendance/management/service/MobileFotAssignmentServiceTest.java
backend/AttendanceManagementSystem/backend/src/test/java/com/attendance/management/service/FarmerEngagementActivitiesTest.java
```

## Mobile

```text
mobile/groundops-mobile/src/components/farmerEngagement/FarmerEngagementActivityForm.tsx
mobile/groundops-mobile/src/screens/activities/FarmerEngagementFormScreen.tsx
mobile/groundops-mobile/src/constants/farmerEngagementActivities.ts
mobile/groundops-mobile/src/components/farmerMeeting/FarmerOptionModal.tsx
mobile/groundops-mobile/src/components/activities/ActivityHeader.tsx
mobile/groundops-mobile/src/screens/activities/ActivityItemScreen.tsx
mobile/groundops-mobile/src/components/navigation/ProfileDrawer.tsx
mobile/groundops-mobile/src/navigation/AppNavigator.tsx
mobile/groundops-mobile/src/services/api/workspaceService.ts
mobile/groundops-mobile/src/types/workspace.types.ts
mobile/groundops-mobile/src/components/farmerEngagement/ActivitySavingOverlay.tsx
mobile/groundops-mobile/src/components/farmerEngagement/ActivitySuccessModal.tsx
mobile/groundops-mobile/src/components/expenses/AddExpensePromptModal.tsx
mobile/groundops-mobile/src/services/storage/pendingExpensePromptStorage.ts
mobile/groundops-mobile/src/screens/expenses/AddExpenseScreen.tsx
mobile/groundops-mobile/src/screens/dashboard/DashboardScreen.tsx
mobile/groundops-mobile/app.json
mobile/groundops-mobile/package.json
mobile/groundops-mobile/package-lock.json

Removed:
mobile/groundops-mobile/src/screens/activities/FarmerMeetingFormScreen.tsx
```

## Database

No new table. No migration file.

Existing tables used:

```text
dbo.GeneralActivities
dbo.LookupCategory
dbo.Lookup
dbo.L4
dbo.L5
dbo.Brand
dbo.Crop
```

Existing columns written:

```text
GeneralActivities.GeneralActivityPhoto1..5
GeneralActivities.Photo1..5
GeneralActivities.JsonData
```

## Runtime Files

```text
backend/AttendanceManagementSystem/backend/uploads/farmer-meetings/
```

This directory contains the retained real `1WZ012` photos and is not a source
artifact. QA files were removed.

## Documentation

```text
documentation/farmer-meeting/SUMMARY.md
documentation/farmer-meeting/DATABASE_INSPECTION_REPORT.md
documentation/farmer-meeting/DATABASE_VERIFICATION.md
documentation/farmer-meeting/API_INSPECTION_REPORT.md
documentation/farmer-meeting/PHOTO_STORAGE_DESIGN.md
documentation/farmer-meeting/FOT_ASSIGNMENT_FIX.md
documentation/farmer-meeting/PHOTO_CAPTURE_CORRECTION.md
documentation/farmer-meeting/FARMER_ENGAGEMENT_SHARED_FORM.md
documentation/activity-success-expense/ACTIVITY_SUCCESS_EXPENSE_FLOW.md
documentation/farmer-meeting/IMPLEMENTATION_REPORT.md
documentation/farmer-meeting/API_TEST_RESULTS.md
documentation/farmer-meeting/RBAC_TEST_RESULTS.md
documentation/farmer-meeting/FUNCTIONAL_TEST_RESULTS.md
documentation/farmer-meeting/VISUAL_COMPARISON_REPORT.md
documentation/farmer-meeting/PIXEL_DIFF_REPORT.md
documentation/farmer-meeting/BUILD_REPORT.md
documentation/farmer-meeting/CHANGED_FILES.md
documentation/farmer-meeting/LIMITATIONS.md
documentation/farmer-meeting/pixel_metrics.json
documentation/farmer-meeting/captures/
```

## Screenshots

```text
documentation/screenshots/Farmer meeting.jpeg
documentation/screenshots/farmer-meeting-form-738x1600.png
documentation/screenshots/farmer-meeting-photos-5-scrolled-738x1600.png
documentation/screenshots/farmer-meeting-photos-5-top-738x1600.png
documentation/screenshots/farmer-meeting-assigned-fot-1wz012.png
documentation/screenshots/farmer-meeting-assigned-fot-i00627.png
documentation/screenshots/farmer-meeting-no-fot-assignment-bdb008.png
documentation/screenshots/farmer-meeting-photo-capture-vertical-738x1600.png
documentation/screenshots/farmer-meeting-photo-capture-five-filled-vertical.png
documentation/screenshots/farmer-meeting-photo-capture-five-filled-vertical-bottom.png
documentation/farmer-meeting-photo-correction/captures/
documentation/screenshots/farmer-engagement-farmer-meeting-photo-738x1600.png
documentation/screenshots/farmer-engagement-charcha-vedika-panal-photo-738x1600.png
documentation/screenshots/farmer-engagement-farmer-field-visit-photo-738x1600.png
documentation/screenshots/farmer-engagement-stick-walkers-top.png
documentation/screenshots/farmer-engagement-product-demonstration-existing.png
```

## Not Changed

- Existing dashboard feature ordering and RBAC behavior.
- Existing attendance card.
- Existing activity category/item screens except the stable shared-form routing
  for the ten eligible IDs.
- Existing Product demonstration and Others forms (`AddActivityScreen`).
- `DemoFarmerMeetings`.
- Existing external photo-host references.
