# RBAC Menu Mapping

Date: 2026-12-14

## Source of Truth

The live local database is the source of truth:

```text
dbo.Feature
dbo.Module
dbo.RoleFeatureMapping
dbo.Role
dbo.UserDetails
```

The effective permission response is:

```text
GET /api/mobile/permissions
```

Only features with `granted=true` are rendered. Aliases are display metadata,
never permission identity. The implementation compares `featureId`.

## Verified Menu Mapping

| Menu item | FeatureId | Module | Route | Backend dependency | Status |
|---|---|---|---|---|---|
| My Attendance | `FT0027` | `MO0001` Mobile | AttendanceHistory | `GET /api/mobile/attendance/history`, `/today` | Working |
| Attendance Correction | `FT0036` | `MO0001` Mobile | Corrections | `GET /api/mobile/attendance/corrections` | Working read-only |
| Dealers | `FT0033` | `MO0001` Mobile | Dealers | `GET /api/mobile/dealers` | Working read-only |
| Farmers | `FT0034` | `MO0001` Mobile | Farmers | `GET /api/mobile/farmers` | Working read-only |
| Weather Details | none | none | WeatherDetails | local configured weather value | Global authenticated tool; no feature in catalog |
| Utilities | none | none | Utilities | local diagnostics + permission refresh | Global authenticated tool; no feature in catalog |
| Tambola | `FT0099` | `MO0001` Mobile | Tambola | none in restored backend | Feature-gated; unavailable state |
| KYC Link | `FT0038` | `MO0001` Mobile | KycLink | `EXPO_PUBLIC_KYC_URL` optional | Feature-gated; unavailable locally when URL is unset |
| Change Password | `FT0039` | `MO0001` Mobile | ChangePassword | `POST /api/mobile/profile/change-password` | Working |
| Restore Data | `FT0040` | `MO0001` Mobile | RestoreData | refresh permissions + today endpoint | Working read/refresh |
| Logout | none | none | Login | local session clear | Always available |

### Why Dealers uses FT0033

The live catalog contains both:

- `FT0009` — `DEALERS`, module `MO0004` Dealers
- `FT0033` — `DEALERS`, module `MO0001` Mobile

The Field Officer and Supervisor role mappings grant `FT0033`, not `FT0009`.
The mobile drawer uses the Mobile feature identity `FT0033`.

### Why My Attendance uses FT0027

`FT0027` is `ATTENDANCE` in Mobile and is granted to Admin, Field Officer,
Supervisor and Head Office. `FT0001` is the legacy misspelled `ATTENDENCE`
feature and is inactive for Field Officer/Supervisor. The attendance backend
also enforces `FT0027`.

## Feature Visibility Policy

The drawer uses this filter:

```text
if item.logout -> always visible
else if item.featureId -> visible only when permissions.permissions contains
                          the same featureId with granted=true
else if item.global -> visible after permissions load, with no error
else -> hidden
```

No role-name switch, hardcoded role array, alias comparison or default-allow
rule exists.

## Global Tools Policy

`Weather Details` and `Utilities` have **no FeatureId** in the live
`dbo.Feature` catalog. The reference drawer shows them for TestFO. They are
implemented as authenticated-only, non-role tools:

- Weather Details displays the configured weather value and explicitly states
  that no live provider exists.
- Utilities displays local app/API diagnostics and a permission refresh action.

This policy is documented rather than silently default-allowing an unknown
permission. If product policy later requires these to be restricted, a FeatureId
must be added to the catalog and mapped in the drawer.

## Unavailable Modules

The restored backend has no Tambola API/data store and no KYC URL by default.
The menu items remain feature-gated, but their screens intentionally show an
unavailable state rather than fabricating games, records or KYC results.

## Role Grant Matrix (Drawer-Relevant Features)

| Feature | Admin | Field Officer | Head Office | CAM |
|---|---:|---:|---:|---:|
| FT0027 Attendance | yes | yes | yes | no |
| FT0036 Correction | yes | yes | no | no |
| FT0033 Dealers | yes | yes | no | no |
| FT0034 Farmers | yes | yes | no | no |
| FT0038 KYC | yes | yes | no | no |
| FT0039 Change Password | yes | yes | yes | no |
| FT0040 Restore | yes | yes | no | no |
| FT0099 Tambola | no | yes | no | no |

The resulting menu labels are verified in `MOBILE_ROLE_TEST_REPORT.md`.

## Backend Enforcement

| Endpoint | Feature enforcement |
|---|---|
| `/api/mobile/attendance/**` | FT0027 |
| `/api/mobile/attendance/corrections` | FT0036 |
| `/api/mobile/dealers` | FT0033 |
| `/api/mobile/farmers` | FT0034 |
| `/api/mobile/profile/change-password` | FT0039 |
| `/api/mobile/permissions` | authenticated token only |

Restore/Weather/Utilities are client-side read/refresh actions; no restricted
business write is exposed.
