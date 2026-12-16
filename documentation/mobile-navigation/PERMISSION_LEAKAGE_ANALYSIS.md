# Permission Leakage Analysis

Date: 2026-12-14

## Reported Symptom

After signing in with a different role, the mobile menu could display options
from the previous role/session.

## Potential Causes Reviewed

1. Permissions fetched in a screen and retained after logout.
2. Permissions loaded before the authenticated identity was established.
3. Old user/session data retained in React state or storage.
4. Menu rendered from a static role array or default allow rule.
5. All features rendered instead of only granted features.
6. Alias-based matching with duplicate aliases.
7. Backend response ignored or stale.
8. Wrong user used for the permission lookup.
9. Async permission response from a previous login resolving after a new login.
10. Permissions persisted as local configuration.

## Root Cause in the Mobile Architecture

The previous mobile app had no central permission state. Authentication lived in
`AuthContext`, while attendance-specific permission fetching lived inside
`useAttendanceDashboard`. Any new navigation built from that pattern would be
able to retain per-screen state across a session change, and there was no
generation guard for an in-flight permissions request. There was also no
FeatureId-driven menu source.

## Fix

The new implementation makes `AuthContext` the single owner of:

```text
session
permissions
permissionLoading
permissionError
refreshPermissions
```

Key protections:

1. `signIn` immediately clears permissions and starts a new generation.
2. The login response is followed by `GET /api/auth/me`; the profile is the
   authoritative display name/role/roleId/tenant.
3. Permissions are fetched only after the new token is installed.
4. Every permission request captures a generation number.
5. Responses from an older generation are discarded.
6. `signOut` increments the generation, clears the token, session, permissions,
   permission error and loading state, then clears SecureStore.
7. Permissions are never written to AsyncStorage or hardcoded configuration.
8. The drawer derives items exclusively from the current
   `permissions.permissions` list.
9. Menu matching uses FeatureId, not alias or display name.
10. Missing feature means denied.
11. Permission loading/error states render no restricted feature items.
12. Logout remains available while permissions are loading or failed.

## Account Switch Test

The app was tested with four isolated users:

| Step | Result |
|---|---|
| Login Admin | Menu contains Attendance, Correction, Dealers, Farmers, Weather, Utilities, KYC, Change Password, Restore, Logout; no Tambola |
| Logout Admin | Login screen; token/session/permissions cleared |
| Login Field Officer | Menu contains the same plus Tambola; no Admin state remains |
| Logout Field Officer | Login screen |
| Login Head Office | Menu reduced to My Attendance, Weather, Utilities, Change Password, Logout |
| Logout Head Office | Login screen |
| Login CAM | Menu contains Weather, Utilities, Logout only |

No menu item from a prior role remained after switching.

## Note on Global Tools

Weather Details and Utilities have no dedicated FeatureId in the live catalog.
They are intentionally treated as authenticated-only global tools, not as
role-derived permissions. This is not leakage from a previous account; it is a
documented policy decision in `RBAC_MENU_MAPPING.md`.

## Residual Risk / Follow-up

- If product policy requires Weather/Utilities to be restricted, add a real
  FeatureId and mapping.
- Tambola and KYC Link are feature-gated but their local backend/URL is not
  available; their screens are explicit unavailable states.
- A physical Android process-death/relaunch test remains outstanding because
  this environment has no connected Android device.
