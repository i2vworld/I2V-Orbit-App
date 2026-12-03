# GroundOps SSO test client

A dependency-free local OIDC client for testing the embedded SSO provider. It performs
the real Authorization Code + PKCE flow and then calls `/userinfo`.

This is a local development tool. Do not deploy it. It reads the existing `groundops`
client secret from `backend/.env`; no secret is stored in this folder.

## Prerequisites

- Backend running on `http://localhost:8080`.
- Node.js 18 or newer.
- Port `5173` available. The registered redirect URI for the existing `groundops`
  client is `http://localhost:5173/callback`.

## Run

From the repository root:

```powershell
node tools/sso-test-client/server.js
```

Then open:

```text
http://localhost:5173
```

Click **Sign in with GroundOps SSO**.

## What to use for sign-in

- Username: `sso.admin`
- Password: the value of `SSO_BOOTSTRAP_ADMIN_PASSWORD` in `backend/.env`
- On the first sign-in, the SSO provider requires MFA enrollment because `sso.admin`
  has the privileged `SUPER_ADMIN` role:
  1. Add the displayed setup key to an authenticator app.
  2. Enter the current 6-digit code.
  3. Save the recovery codes if you want to use them later.

After the callback, the test client displays:

- `/userinfo` response
- ID token claims
- Access/ID/refresh token values in a collapsible section for local inspection

## Quick checks without the test client

```powershell
# OIDC discovery
curl.exe http://localhost:8080/.well-known/openid-configuration

# Public signing keys
curl.exe http://localhost:8080/oauth2/jwks

# SSO login page
start http://localhost:8080/login

# SSO management API should return 401 without a token
curl.exe -i http://localhost:8080/api/v1/auth/me

# Existing GroundOps API should still return 401 without a GroundOps token
curl.exe -i http://localhost:8080/api/attendance/meta
```

## If port 5173 is busy

The frontend normally uses port 5173. Stop the frontend, or register another redirect
URI for the client before changing the port. For example, a test client on port 5174
needs `http://localhost:5174/callback` added to the `groundops` client.

## Notes

- The test client uses the existing `groundops` client ID.
- The client secret is loaded from `SSO_GROUNDOPS_CLIENT_SECRET` in `backend/.env`.
- Tokens are kept in memory for the current request only; the raw token display is for
  local testing and should not be used in production.
