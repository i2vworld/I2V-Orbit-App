# Admin Dashboard - Frontend Audit

Audit date: 2026-12-11

## Scope

The workspace was searched for React, Angular, admin dashboard, navigation and
API-integration code before any frontend change was made. The supplied reference
screenshots were inspected:

- `documentation/screenshots/Role features.png`
- `documentation/screenshots/rolefeatures.png`
- `documentation/screenshots/user management features.png`
- `documentation/screenshots/usermanagement features.png`

## Search Result

| Area | Finding |
|---|---|
| Angular application | None found; no `angular.json` or `@angular/core` application |
| Standalone admin app | None found |
| Existing React application | `backend/AttendanceManagementSystem/frontend` |
| Mobile application | `mobile/groundops-mobile` (Expo/React Native; not an admin UI) |
| Existing admin components | `frontend/src/components/admin` |
| Existing admin page | `frontend/src/pages/AdminPage.jsx` |
| Existing API client | `frontend/src/api/client.js` |
| Existing auth/session | `frontend/src/context/AuthContext.jsx`, `frontend/src/auth/session.js` |

The existing React app is React 19.3.1 with Vite 8.3.5 and React Router 7. It is
JavaScript/JSX, not TypeScript. It already contains the broader GroundOps
workspace (Home, Attendance, Expense, HO Supplies, Activities, Demo, Maps and
Admin) and the shared authentication client.

## Existing Admin UI

The existing Admin page was partially implemented:

| Area | Existing behavior |
|---|---|
| Top tabs | User management, User directory, Products, Geo, Lookups |
| Left sections | Users, Roles, Modules, Features, Role features |
| Users | Dense directory table with filters and form modals |
| Roles | Compact role table with add/edit |
| Modules | Catalog table with add/edit |
| Features | Catalog table with add/edit and export |
| Role features | Placeholder only; no role-card or feature-matrix screen |
| Navigation style | Vertical app shell/sidebar, not the reference top navigation |
| Add feature form | Module, feature name, alias and active; no tenant selector |
| Role permission save | Backend existed; no frontend screen called it |

The existing app therefore was not a complete reproduction of the reference
Admin Dashboard. It was reusable, but the screenshots required a dedicated
admin workspace.

## Reference Screens vs. Existing UI

| Reference requirement | Existing state | Decision |
|---|---|---|
| Role Permissions role-card overview | Missing; Role features was a placeholder | Build with live `/api/admin/roles` data |
| Role feature assignment matrix | Missing | Build with live role-feature APIs |
| Features table with tenant-aware Add modal | Partial; no tenant field and required alias | Rebuild feature management panel and form |
| Horizontal GroundOps top navigation | Existing app uses vertical app shell | Add a dedicated admin shell matching the reference |
| Red active navigation indicator | Not in the existing admin layout | Add scoped admin design |
| Green selected permission states | Missing | Add role-card and checkbox states |
| Existing users/roles/modules/admin tabs | Present but embedded in the old app shell | Reuse in the new admin shell |

## Reuse Decision

A new project was **not** created at `D:\i2v\Groundops\admin-dashboard` because a
functional React application and admin components already exist. Creating a
second app would duplicate authentication, routing, API clients and static
assets.

Instead, the existing app was extended:

- The `/admin` route now renders a dedicated admin workspace outside the normal
  app shell.
- Existing users, roles, modules and directory/catalog components are reused.
- New reference-matched components were added under
  `frontend/src/components/admin-dashboard`.
- The existing authentication, JWT storage and API client remain the only
  authentication/data path.

## Local Sources of Truth

| Item | Value |
|---|---|
| Backend | `http://localhost:8080` |
| Frontend dev server | `http://localhost:5173` |
| Database | local SQL Server `AttendanceManagementDB` |
| Admin login | existing `/api/auth/login` with an active Admin account |
| Reference data | 2 tenants, 25 active roles, 13 modules, 98 features (96 active) |

No Azure hostname, Azure database or production frontend is used by the new
development flow.

## Screenshot Fidelity Notes

The new admin shell follows the reference composition:

- white header with `i2v` logo and horizontal module navigation;
- pale-red active Admin item and red sub-navigation underline;
- white admin sidebar with a red active bar;
- light grey workspace background;
- green role selection and granted-permission states;
- green active table dots;
- red Add Feature action and red Save buttons;
- underline form controls and the pink Active toggle in the feature dialog.

The existing data is live: role names, cards, counts, modules and aliases are
all loaded from the backend rather than hardcoded. The reference screenshots
show a slightly older catalog (for example 100 total features); the local
catalog is 98 total / 96 active.

## Audit Conclusion

The existing app was the correct frontend to reuse. The missing role-permission
screens and tenant-aware feature workflow were implemented inside it, while the
existing backend and authentication model were preserved.
