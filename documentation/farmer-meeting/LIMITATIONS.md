# Farmer Meeting Limitations

Updated: 2026-12-16

## Storage

- Photos are stored on the backend filesystem, not in SQL Server binary
  columns and not in the unavailable external photo host.
- The default path is local. A multi-instance or container deployment must set
  `FARMER_MEETING_UPLOAD_DIR` to a persistent shared volume or an equivalent
  mounted object store.
- Existing Farmer Meeting URLs point to `tech.dibbleag.com`; no upload
  credentials or API contract for that service were available, so those
  references were not reused.
- There is no scheduled orphan-file cleanup. The normal failure paths clean
  copied files and roll back the row, but a process crash can leave an orphan
  file.
- Photo validation checks count, content type and size. It does not decode the
  image, scan for malware or generate thumbnails.

## Data Model

- The current live mobile flow uses `GeneralActivities`. The unused
  `DemoFarmerMeetings` table was not repurposed; changing to it later would
  require a mapping/consumer decision.
- The API stores photos as tenant/creator-scoped references. Other users,
  including some administrative/reporting users, cannot retrieve another
  creator's photo through the current endpoint.
- Existing historical activity photos remain external URLs; this change does
  not migrate or rewrite them.

## FOT Mapping

- The current Farmer Meeting screen labels L4 territory values as FOT. The assignment fix joins `SalesArea.L4` and preserves that screen level as requested. The domain role hierarchy separately names L5 as FOT (`Role.HighestSalesAreaLevelAccessField`), so a future migration to L5 would require a deliberate form/query change.
- Users without an active `UserAccessControlMapping.SalesArea` L4 assignment are blocked. `UserDetails` is not used as a fallback.
- The username `TestFO` does not exist in this database; `I00627` is the real Bellary verification user.

## Mobile/Native Verification

- No Android SDK, emulator, adb or physical device is available.
- Native camera capture, permission dialogs, native date picker and native
  system chrome were not physically tested.
- Browser verification used the Expo web build; each camera press produced a
  file input with `capture="camera"`. Native picker behavior is implemented
  with `launchCameraAsync` but needs device-level verification.
- The reference/corrected comparison is RN Web versus a native Android
  screenshot; exact text rasterization cannot match.

## Visual

- The latest photo-capture comparison has full-app MAE 3.042, photo-region MAE
  1.411-1.790 and Save-region MAE 2.595. The header band remains at 18.247 due
  to native versus Chromium rasterization and chrome.
- The original reference only shows the empty capture state; filled-state
  screenshots use generated test images.
- The latest capture is RN Web at the reference resolution, not a physical
  Android screenshot.

## API and UX

- Oversized-file rejection and retry-after-network-failure were not separately
  exercised against the running API. Photo-count validation was exercised live
  (0 and 6 rejected; 1 accepted), along with MIME and required-field validation.
- The remarks input is fixed-height and scrolls internally for long text rather
  than expanding the page.
- Pagination is not implemented for options; FOTs are restricted to the
  authenticated assignment. Observed brand/crop volumes are 83 and 136.
- The browser form's date modal uses `YYYY-MM-DD`; native uses the platform date
  picker.

## Test Data

- QA rows and QA photo files were removed, including the vertical-capture QA row
  `179740538305494999` and the later one-photo API/UI QA rows under the 1-5 rule.
- Final local database check: no `GeneralActivities` rows created since
  2026-12-15; `Expense` row count `1476`; upload directory file count `5`.
- The real user row `179724607000459059` and its five JPEG files were retained.
- The retained photos are user data and were not copied into the documentation.
