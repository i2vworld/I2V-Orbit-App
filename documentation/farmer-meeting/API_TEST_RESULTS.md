# API Test Results

Updated: 2026-12-16

## Environment

```text
Backend: http://localhost:8080
Database: local AttendanceManagementDB
Authentication: bearer token
Feature: FT0028
```

## Test Matrix

| # | Test | Result | Evidence |
|---:|---|---|---|
| 1 | Options for 1WZ012 | 200 | exactly `L400134 / Akluj`; `83` brands, `136` crops |
| 2 | Villages for assigned Akluj FOT | 200 | `7` active L5 villages |
| 2a | Villages for unassigned Bellary FOT | 403 | assignment enforcement |
| 2b | Options for 1WZ013 | 200 | exactly `L400117 / Nashik F&V` |
| 2c | Options for I00627 | 200 | exactly `L400002 / BELLARY` |
| 2d | Options for BDB008 | 200 | no FOT; clear assignment message |
| 2d-1 | `TestFO` lookup | absent | 0 UserDetails rows; 0 mapping rows |
| 2e | Submit as 1WZ012 with Bellary FOT | 403 | rejected before row/file write |
| 2f | Submit as BDB008 with any FOT | 403 | no assignment rejected |
| 3 | Submit all fields with five photos (maximum-photo run) | 200 | QA activity row created, detail and DB verified |
| 4 | Detail of submitted activity | 200 | five photo objects returned in the five-photo run |
| 5 | Retrieve stored photo | 200 | image bytes returned |
| 6 | Submit with zero photos (2026-12-16 rule) | 400 | `At least one photo is required.` |
| 6a | Submit with one photo (2026-12-16 rule) | 200 | `photoCount=1`; one photo reference; detail `photos=1`; photo GET `200`; QA row/file removed |
| 7 | Submit with six photos (2026-12-16 rule) | 400 | `A maximum of five photos is allowed.` |
| 8 | Submit with invalid MIME | 400 | invalid photo type |
| 9 | Submit with missing required fields | 400 | field validation |
| 10 | Submit with optional remarks absent | 200 | remarks optional path |
| 11 | Repeat same `clientRequestId` | 200 idempotent | existing id returned; no duplicate row |
| 12 | Missing bearer token | 401 | unauthenticated request rejected |
| 13 | Authenticated user without `FT0028` | 403 | feature gate enforced |
| 14 | Browser UI with five independent photos (historical maximum-photo run) | success | row `179740538305494999` created, verified, then deleted |
| 14a | Browser UI one-photo Save (2026-12-16 rule) | success | success modal and Add Expense prompt appeared; No cleared pending; QA row/file cleaned |
| 15 | Real app submission | persisted | row `179724607000459059` preserved |

## QA Row Cleanup

Rows created solely for verification:

```text
179724550454258819
179724557233566536
179724626223180624
179724906955562798 (FOT-assigned 5-photo QA)
179740538305494999 (vertical capture 5-photo QA)
```

All five listed rows and their test files were deleted. The later one-photo QA
rows/files from the API and browser UI checks were also removed. A post-cleanup
query returned:

```text
QA rows remaining: 0
Temporary feature overrides remaining: 0
Rows created since 2026-12-15: 0
Expense rows: 1476
Upload directory file count: 5
```

## Browser and Assignment Flow

### Initial five-photo run (historical maximum-photo coverage)

The browser path was exercised at the reference viewport through CDP:

1. Open the dashboard.
2. Add activity -> Farmer Engagement -> Farmer meeting.
3. Confirm the assigned FOT is auto-selected; 1WZ012 -> Akluj, I00627 -> Bellary, BDB008 -> no FOT.
4. The assigned FOT village list loads.
5. Capture five images independently through the available vertical camera inputs.
6. Confirm each captured image appears in its own section and retake photo 3.
7. Under the then-current exact-five rule, Save with four photos was rejected; capture the fifth and Save.
8. The API returns success and the app returns to the dashboard.
9. The database row has five photo URLs and five files exist.

That run created row `179740538305494999` with the assigned Akluj FOT.
Fresh-login detail and photo requests returned all five PNGs, with sequence 3
matching the retaken image and the other four matching their originals. The row
and files were then removed. See `PHOTO_CAPTURE_CORRECTION.md`.

### Latest one-photo run (2026-12-16 rule)

Under the current 1-5 photo rule, API checks returned 400 for zero photos and
six photos, and 200 for one photo (`photoCount=1`, one stored reference,
detail `photos=1`, photo GET 200). A browser UI run capturing only photo 1
saved successfully, showed the success modal and Add Expense prompt, and chose
No to clear the pending prompt. The QA row and file were removed.

Screenshots for the form states are in `captures/`.

## Real Submission

The real user row was verified directly in SQL Server and on disk:

```text
_id: 179724607000459059
CreatedBy: 1WZ012
FOT: L400134 / Akluj
Brand: BR0001 / Acerbo
Crop: C0121 / AJWAIN
Village: L50510 / Akluj-1
Farmers: 2
Photos: 5 JPEG files
```

The photo sizes range from 745,316 to 1,236,898 bytes. The row is intentionally
retained.

## Not Exercised Against the Running API

- file larger than 10 MB (validation is implemented, but no oversized file was
  sent to the live endpoint);
- deliberate mid-upload network failure and retry;
- native camera/gallery permissions and capture.

These are documented in `LIMITATIONS.md`.
