# Admin Dashboard - Test Report

Test date: 2026-12-11

## Environment

| Item | Value |
|---|---|
| OS | Windows |
| Backend | local Spring Boot on `http://localhost:8080` |
| Backend JDK | `C:\Java\jdk-25.0.1` |
| Database | local SQL Server `AttendanceManagementDB` |
| Frontend | existing React/Vite app at `backend/AttendanceManagementSystem/frontend` |
| Frontend dev URL | `http://127.0.0.1:5173` |
| Browser | Google Chrome 144 headless via Playwright |
| Node | v24.13.1 |
| Data | 2 tenants, 25 roles, 13 modules, 98 features (96 active) |

No Azure endpoint was used.

## Automated Backend Tests

Command:

```text
mvnw.cmd -q test
```

Result:

```text
REPORTS=35 TOTAL=166 FAILURES=0 ERRORS=0 SKIPPED=0
```

New regression coverage includes:

- `AdminWriteTenantTest.creatingAFeatureGeneratesAnAliasWhenTheCodeIsOmitted`
- `AdminCatalogControllerTest.rolesCanBeFilteredToActiveOnlyAndFetchedIndividually`
- `AdminCatalogControllerTest.moduleAndFeatureFiltersUseTheBackendQueryParameters`

The existing RbacService, controller, authentication and authorization suites
also passed.

## Frontend Build

Command:

```text
npm run build
```

Result: build succeeded (`vite build`, exit code 0). The only output was the
pre-existing large-chunk warning; there were no compile errors.

## API Verification

| Check | Result |
|---|---|
| Admin login through `/api/auth/login` | 200 |
| Static/no-token admin request | 401 |
| Head Office token on `/api/admin/roles` | 403 |
| Tenants | 200; 2 |
| Active roles | 200; 25 |
| Role detail `RL000020` | 200; Head Office |
| Modules | 200; 13 |
| Module search `Mobile` | 200; 1 |
| Features | 200; 98 |
| Features filtered by `MO0001` | 200; 34 |
| Feature search `night` | 200; 2 |
| Role matrix `RL000020` | 200; modules, counts, grants |
| Role matrix save | 200; persisted |
| User permission audit `RIslam` | 200 |
| Feature filter params | 200; additive filters returned expected subsets |

## Browser/UI Verification

The admin workspace was exercised in Chrome through Playwright:

### Authentication and authorization

- Real Admin login through the existing React login form succeeded.
- Admin page loaded with the new top navigation and active Admin item.
- A non-Admin Head Office session opening `/admin` was redirected to `/`.
- The backend independently rejected the non-Admin token with 403.

### Role Permissions screen

- The Role features section rendered the live role-card grid.
- Header showed the live count: 25 active roles.
- Four-column card layout rendered at 1920 px.
- Clicking Admin opened the assignment screen.
- Back returned to the grid and preserved the green selected-card highlight.
- Mobile layout collapsed to one card column with no horizontal page overflow
  at 390 px.

### Role feature assignment

- Selected role dropdown loaded active roles from the backend.
- Granted count was derived from live data.
- Module list and module counts loaded.
- Mobile module showed 22/34 for the tested Admin role.
- Feature checkbox grid rendered four columns with uppercase aliases.
- Search filtered the current module's features.
- Select all selected the eligible features in the selected module.
- Individual feature selection/deselection worked.
- Save returned a success state.
- Reloading the page and reopening the role showed the saved checkbox state.
- API re-fetch confirmed the granted feature.
- A subsequent individual uncheck plus Save revoked the grant, confirmed by API.
- Inactive feature checkboxes are disabled and cannot be granted.

### Feature management

- Table loaded 98 live features with the required columns.
- Column search filters worked; alias search for `NIGHTHALT` returned 2 rows.
- Pagination: 1-98 of 98 at 100/page; 1-50, then 51-98 at 50/page.
- Page-size selector worked.
- Green/red status dots rendered.
- Edit action opened the edit dialog.
- Add Feature action opened the reference-styled modal.

### Add/Edit Features

- Tenant selector loaded the real tenants.
- Module list was filtered by the selected tenant.
- A test feature was created through the UI with tenant `TE000001` and a test
  module; the backend generated its alias.
- The created row appeared in the table and was searchable.
- Editing the feature name through the modal persisted and reloaded.
- The modal displayed required-field validation and server API errors in the
  panel/form error area.
- Save is red, Cancel is white; the active toggle renders in the selected state.

### Existing admin sub-navigation

These tabs were clicked and loaded without page errors:

- User directory (1,219 rows)
- Products (83 rows)
- Geo
- Lookups

### Captures

Reference-comparison captures produced during this verification:

- `captures/01-role-permissions-list.png`
- `captures/02-role-feature-assignment.png`
- `captures/03-feature-management.png`
- `captures/04-add-feature-modal.png`

The supplied originals remain in `documentation/screenshots`.

## Test Data Isolation and Cleanup

Role-permission and feature-write tests used a generated fixture:

- test role: `QA Admin Role 20261211152651` (`RL000027`)
- test module: `QA Admin Module 20261211152651` (`MO0014`)
- test feature: `QA Admin Feature 20261211152651` plus its edited name

The test role had no employees. No existing employee permissions or role
mappings were modified. After testing, the fixture's role mapping, feature,
module and role rows were removed. The final live counts were verified:

```text
ROLES=25 FEATURES=98 MODULES=13
```

No business table was dropped, truncated or deleted. No source export was
modified.

## Known Limitations / Notes

- `FeatureId` is the permission identity; aliases are display labels and
  duplicates exist in live data. The UI keys selection by FeatureId.
- The backend derives a missing alias from the feature name using the live
  catalog convention. It does not create a random alias.
- There is intentionally no DELETE endpoint for features/roles; deactivation is
  the existing behavior.
- The admin workspace is state-driven under `/admin`; route aliases under
  `/admin/*` are accepted for the reference URL shape. Per-section URLs are not
  used by the original screen flow.
- The Users/Roles/Modules and directory/catalog panels reuse the existing admin
  components; the Role Permissions, assignment matrix and feature-management
  screens are the new reference-matched implementation.
- The frontend remains the existing JavaScript app; it was not duplicated or
  converted to TypeScript because the task explicitly preferred reuse.

## Verdict

The local Admin Dashboard is functional and connected to the local Spring Boot
backend and `AttendanceManagementDB`. All requested role-permission, feature
management and add-feature workflows passed API and browser verification.
