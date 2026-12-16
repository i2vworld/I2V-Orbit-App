# Build and Test Report

Date: 2026-12-14

## Backend

```text
Maven compile: passed
Full test suite: 175 tests, 0 failures, 0 errors
```

New tests:

```text
MobileActivityCatalogControllerTest: categories + items contracts
MobileActivityCatalogServiceTest: display names + FT0028 denial
```

## Mobile

```text
npx tsc --noEmit: passed
expo export --platform web: passed
expo export --platform android: passed
```

The final Android bundle is Hermes `.hbc`; the final web bundle is generated in
the temporary export directory under `%TEMP%\opencode`.

## Local Runtime

- Backend: `http://localhost:8080`
- Expo Metro: `http://localhost:8084`
- Database: local `AttendanceManagementDB`

No Azure connection, commit or push was performed.

## Native Device

No Android SDK, emulator or adb is available. Visual verification uses RN Web
at a 738 x 1600 output viewport. System chrome is composited for comparison
only; native status/navigation bars were not captured directly.