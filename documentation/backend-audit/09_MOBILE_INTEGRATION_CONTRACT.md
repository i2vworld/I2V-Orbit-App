# 09 - Mobile Integration Contract

## Principles

- The Expo app talks only to the Spring Boot backend.
- The mobile app never connects to Azure SQL.
- The backend resolves the user, role, tenant and permissions from the existing
  live tables.
- FeatureId is the permission identity. AliasFeatureId is a display/navigation
  value and is **not unique** in the live data.
- The client uses permissions for navigation and screen gating. Server-side JWT
  and Admin-path authorization remain authoritative.

## Base URL

Existing mobile environment setting:

```env
EXPO_PUBLIC_API_BASE_URL=http://<LAN-IP>:8080/api
```

The local audited backend is running at:

```text
http://192.168.1.23:8080/api
```

Do not put database credentials or JWT secrets in Expo configuration.

## Authentication Sequence

1. `POST /auth/mobile/login` with username/password.
2. Store `accessToken` and `expiresAt` in Expo SecureStore.
3. Call `GET /auth/me` for the current profile.
4. Call `GET /mobile/permissions` for effective grants.
5. Call `GET /mobile/features` for the active navigation catalog.
6. Guard screens by `featureId` (preferred) or by the documented alias.
7. On 401 clear the session and return to Login.

The existing mobile app uses the legacy JWT and SecureStore from the prior
screen-01 implementation. These RBAC endpoints require that same Bearer token.

## Login

`POST /api/auth/mobile/login`

```json
{
  "username": "string",
  "password": "string"
}
```

Response:

```json
{
  "id": "string",
  "username": "string",
  "displayName": "string",
  "role": "Head Office",
  "accessToken": "<jwt>",
  "tokenType": "Bearer",
  "expiresAt": 1796981193627
}
```

Do not log the password, token or full response. Do not persist the password.

If the backend deployment is older and does not expose the mobile route, the app
falls back to the existing `/auth/login` route (Admin accounts only). The updated
backend exposes both.

## Current User

`GET /api/auth/me`

Authorization: `Bearer <jwt>`

```json
{
  "id": "string",
  "username": "string",
  "displayName": "string",
  "role": "Head Office",
  "roleId": "RL000020",
  "tenantId": "",
  "tenantName": "",
  "active": true,
  "superUser": false
}
```

The `tenantId`/`tenantName` in `/me` are the raw user-row values and may be
empty. Use the resolved tenant from the RBAC endpoints for permission logic.

## Effective Permissions

`GET /api/mobile/permissions`

Authorization: `Bearer <jwt>`

```json
{
  "id": "string",
  "username": "string",
  "displayName": "string",
  "roleId": "RL000020",
  "roleName": "Head Office",
  "tenantId": "TE000001",
  "tenantName": "DIBBLE TECH PVT LTD",
  "active": true,
  "superUser": false,
  "grantedCount": 23,
  "activeFeatures": 96,
  "permissions": [
    {
      "id": "string",
      "featureId": "FT0001",
      "aliasFeatureId": "ATTENDENCE",
      "featureName": "Attendence",
      "moduleId": "MO0001",
      "moduleName": "Mobile",
      "active": true,
      "granted": true,
      "readOnly": false,
      "source": "ROLE"
    }
  ]
}
```

- The array contains only **effective active grants**.
- `source` is `ROLE` or `USER_GRANT`.
- Inactive features never appear.
- The list is sorted by ModuleId then FeatureId.
- There is no username parameter; the server uses the token subject.
- The live Head Office verification returned 23 grants and 96 active features.
- No valid user overrides exist in the live database, so all live sources are
  currently `ROLE`.

## Active Feature/Module Catalog

`GET /api/mobile/features`

Optional query:

- `search` - matches feature name, alias or module name
- `moduleId` - exact module filter

Authorization: `Bearer <jwt>`

```json
{
  "username": "string",
  "roleId": "RL000020",
  "roleName": "Head Office",
  "tenantId": "TE000001",
  "tenantName": "DIBBLE TECH PVT LTD",
  "roleActive": true,
  "grantedCount": 23,
  "activeFeatures": 96,
  "modules": [
    {
      "id": "string",
      "moduleId": "MO0001",
      "moduleName": "Mobile",
      "active": true,
      "grantedCount": 6,
      "totalFeatures": 34,
      "activeFeatures": 34,
      "features": [
        {
          "id": "string",
          "featureId": "FT0001",
          "aliasFeatureId": "ATTENDENCE",
          "featureName": "Attendence",
          "moduleId": "MO0001",
          "moduleName": "Mobile",
          "active": true,
          "granted": true,
          "readOnly": false,
          "source": "ROLE"
        },
        {
          "id": "string",
          "featureId": "FT0036",
          "aliasFeatureId": "ATTENDANCECORRECTION",
          "featureName": "Attendance correction",
          "moduleId": "MO0001",
          "moduleName": "Mobile",
          "active": true,
          "granted": false,
          "readOnly": false,
          "source": null
        }
      ]
    }
  ]
}
```

- Only active modules and active features are returned.
- `grantedCount`/`totalFeatures`/`activeFeatures` are full catalog counts, not
  search-filtered counts.
- A search excludes modules with no matching features from the returned array.
- Use it to render role-aware navigation and permission-aware screens.
- Live result: 13 modules, 96 active features, 23 granted for Head Office.

## Feature Identity and Aliases

Live aliases are not unique. Examples include DEALERS, GROWERS, LOOKUPS and
NIGHTHALT in different modules. Use `featureId` as the stable permission key.
Use `aliasFeatureId` only for display or for compatibility with the original
app's navigation keys, and disambiguate with moduleId when necessary.

## Tenant and Role Resolution

- The user's `RoleId` is the assigned role source.
- The user's tenant is empty for all current active users.
- The backend resolves the effective tenant from the role registry.
- `/me` may show an empty tenant; the RBAC endpoints show the resolved tenant.
- Do not hardcode role names. A role can contain trailing spaces or mixed case.
  Use RoleId/returned role strings.
- The assigned role is singular in the current data. Multi-role UI is not
  supported.

## Recommended Mobile State

Store separately from the token:

```text
profile:             id, username, displayName, role, roleId, active
rbac:                tenantId, tenantName, roleActive, grantedCount,
                     activeFeatures
features:            featureId -> {alias, name, moduleId, moduleName,
                     granted, source}
modules:             moduleId -> {name, grantedCount, totalFeatures,
                     activeFeatures}
```

Do not store database credentials, SQL connection strings or JWT secrets.

## Error Handling

| Status | Meaning |
|---|---|
| 400 | Invalid filter or invalid permission save (Admin) |
| 401 | Missing/invalid token; inactive user; invalid current profile |
| 403 | Valid token but Admin-only endpoint |
| 404 | Role/user not found (Admin audit/role APIs) |
| 503 | JWT signing not configured on the backend |
| 5xx | Backend/database failure |

The mobile app should clear the session on 401 and show a retryable error on
network/5xx responses. It should never retry a 401 with the same credentials
automatically.

## Server-Side Gating

- `/api/mobile/**` is available to any valid active GroundOps token and returns
  only that user's data.
- `/api/admin/**` is Admin-only.
- Attendance/activity data APIs remain protected by the existing JWT and
  workspace data-scope filter. Feature-level checks are not retrofitted onto
  those APIs; the mobile app uses the permission payload for navigation.
- A future hardening task can map business endpoints to feature aliases and
  enforce them server-side.

## Admin APIs Not for Mobile

The following are for the Admin Panel/backend integration and must not be called
by the mobile app:

- `GET /api/admin/tenants`
- `GET/PUT /api/admin/roles/{roleId}/features`
- `GET /api/admin/users/{username}/features`
- Existing `/api/admin/**` catalog writes

They require an Admin JWT and are intentionally separate from the mobile
contract.

## Current Mobile Project Status

The Expo Screen 01 app currently implements login, `/api/auth/me`, secure token
storage and error handling. The new RBAC endpoints are ready for the next mobile
screens. No mobile RBAC UI was built as part of this backend audit.
