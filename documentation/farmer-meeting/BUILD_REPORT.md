# Farmer Meeting Build and Test Report

Updated: 2026-12-16

## Backend

The project declares Java 25 in `pom.xml`. The local shell's default Maven
wrapper JVM was Java 21, which cannot load the existing Java 25 test classes.
The successful run used:

```powershell
$env:JAVA_HOME='C:\Java\jdk-25.0.1'
.\mvnw.cmd test
```

Result:

```text
Tests run: 184, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

The three Farmer Meeting controller tests, two FOT assignment service tests and two Farmer Engagement activity allow-list tests were included in that total.

## Mobile TypeScript

```text
npx tsc --noEmit: passed
```

## Expo Exports

```text
npx expo export --platform web --output-dir dist-web-min-photo-final
npx expo export --platform android --output-dir dist-android-min-photo-final
```

Both completed successfully for the final photo-count update. The Android
export was re-run to confirm exit code 0 and produced a Hermes `.hbc` bundle
(`index-8d3b763e3a1b5dc165d22a54f79b4e9b.hbc`); the web export produced the
expected static bundle and assets.

These output directories are build artifacts and were removed after
verification.

## Local Runtime

```text
Backend: http://localhost:8080
Expo Metro: http://localhost:8084
Database: local AttendanceManagementDB
```

## Environment

No Android SDK, emulator, adb, Azure connection or production deployment was
used. No commit or push was performed.

## Validation Already Established

- Farmer Meeting controller tests: 3 passing.
- Full backend suite: 184 passing after the 1-5 photo rule update.
- FOT assignment live checks: 1WZ012 -> Akluj; I00627 -> Bellary; BDB008 -> no assignment.
- Photo count rule: 0 photos and 6 photos rejected; 1 photo accepted with `photoCount=1`, detail `photos=1` and photo GET `200`; browser UI one-photo Save passed. Initial five-photo browser flow (retake independence and five-photo persistence) also passed.
- All ten eligible activities: live API insert/retrieve pass; all ten shared-form UI route/layout checks pass.
- Product demonstration and Others: confirmed on the existing separate form.
- Photo capture visual comparison: full-app MAE 3.042; photo regions 1.680-1.790.
- Success/expense workflow verified: loading, animated success modal, pending-prompt restore, Yes/No, linked expense, idempotent duplicate checks.
- Real five-photo user submission: retained and verified.
