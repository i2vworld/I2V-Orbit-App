# Add Activity Implementation Report

Date: 2026-12-14

## Flow Implemented

```text
Dashboard
  Add activity
    -> Select activity (categories)
      -> Select activity / Farmer Engagement (items)
        -> Farmer meeting activity form
          -> save to GeneralActivities
```

## Screen 1 - Select Activity

- Black header with white back arrow and `Select activity`.
- Pink/off-white body.
- Outlined search field with search icon and `Search activity` placeholder.
- Four active category cards loaded from `LookupCategory`.
- Server-side search, loading, empty, no-results, error and retry states.
- Category card chevrons and multi-line support.

## Screen 2 - Farmer Engagement

- Black header with title and `Farmer Engagement` subtitle.
- Filled grey search field.
- Twelve active Farmer Engagement items loaded from `Lookup`.
- Cards expand naturally for two-line names.
- Search is scoped to the selected category and does not reset it.
- Database order is preserved with the numeric `LKP` sequence.

## Screen 3 - Scrolled Item List

- Fixed header and search field.
- Scrollable item list with the same card dimensions and four-card spacing.
- KIOSKs, Crop clinic, Product launch, Farmer field visit, Product
  demonstration and Others are all loaded from the database.

## Activity Form

Selecting an item opens the existing mobile activity form, reworked to show the
selected category/item and save through the existing
`POST /api/mobile/workspace/activities` workflow.

Fields:

- Farmer name (required)
- Farmer mobile
- Crop
- Brand
- Remarks

The save result is a real `GeneralActivities` row; no mock data is used.

## Files

Mobile:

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

Backend:

```text
controller/MobileActivityCatalogController.java
service/MobileActivityCatalogService.java
service/ActivityCatalogNames.java
dto/MobileActivityCatalogDto.java
dto/MobileWorkspaceDto.java (ActivityCreateRequest extended)
service/MobileWorkspaceService.java (selected item validation and write)
test/.../MobileActivityCatalogControllerTest.java
test/.../MobileActivityCatalogServiceTest.java
```

## Database

No migration. Existing `dbo.LookupCategory` and `dbo.Lookup` are used. Existing
`dbo.GeneralActivities` is the write target.

## RBAC

- Dashboard action remains gated by `FT0028`.
- Category, item and form routes are guarded by `FT0028`.
- API endpoints/enforcement independently require `FT0028` and the tenant.
- No role names or feature aliases are used in code.

## Verification

- TypeScript passed.
- Web export passed.
- Android Hermes export passed.
- Backend tests: 175 passed.
- API and UI flow verified with a temporary feature grant; the grant was
  removed after testing.