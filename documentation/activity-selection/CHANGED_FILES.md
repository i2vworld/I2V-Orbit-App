# Changed Files

Date: 2026-12-14

## Backend

```text
src/main/java/com/attendance/management/controller/MobileActivityCatalogController.java
src/main/java/com/attendance/management/service/MobileActivityCatalogService.java
src/main/java/com/attendance/management/service/ActivityCatalogNames.java
src/main/java/com/attendance/management/dto/MobileActivityCatalogDto.java
src/main/java/com/attendance/management/dto/MobileWorkspaceDto.java
src/main/java/com/attendance/management/service/MobileWorkspaceService.java
src/test/java/com/attendance/management/controller/MobileActivityCatalogControllerTest.java
src/test/java/com/attendance/management/service/MobileActivityCatalogServiceTest.java
```

## Mobile

```text
src/screens/activities/ActivityCategoryScreen.tsx
src/screens/activities/ActivityItemScreen.tsx
src/screens/activities/AddActivityScreen.tsx
src/components/activities/ActivityHeader.tsx
src/components/activities/ActivitySearchField.tsx
src/components/activities/ActivitySelectCard.tsx
src/navigation/AppNavigator.tsx
src/features/featureRegistry.ts
src/components/navigation/ProfileDrawer.tsx
src/services/api/workspaceService.ts
src/types/workspace.types.ts
```

## Database

No new tables and no Flyway migration. Existing tables:

```text
dbo.LookupCategory
dbo.Lookup
dbo.GeneralActivities
```

## Screenshots

```text
documentation/screenshots/activity-select-categories-738x1600.png
documentation/screenshots/activity-select-farmer-engagement-738x1600.png
documentation/screenshots/activity-select-farmer-engagement-scrolled-738x1600.png
documentation/screenshots/activity-form-farmer-meeting-738x1600.png
documentation/screenshots/activity-rbac-head-office.png
documentation/activity-selection/captures/
```

## Notes

- Activity category/item master data was not duplicated.
- Existing attendance and other feature screens were not replaced.
- No commit or push was made.