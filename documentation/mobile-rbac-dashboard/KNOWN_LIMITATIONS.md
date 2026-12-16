# Known Limitations and Blockers

Date: 2026-12-14

## Functional Limitations

1. Demo approval/observation completion workflows are not implemented. New
   demos start as `DemoInitiated`.
2. Demo detail, edit, delete, photo upload and geolocation capture are not
   implemented.
3. Field-day creation/editing is not implemented; Field days is a summary
   metric only.
4. Add Activity writes a row but there is no activity history/list screen.
5. Expense approval/rejection, proof upload and corrected amount workflow are
   not implemented. Pending claims are read-only.
6. Leave approval/rejection is not implemented. The New Leave Request flow only
   submits a pending request.
7. The four demo metrics use documented conservative formulas because no single
   authoritative formula is exposed by the legacy data/API.
8. Lists return the latest 100 rows for the current user; no paging UI is
   exposed.
9. Search is farmer/mobile/crop/brand text search, not a full query language.
10. No offline queue or retry-after-network-loss workflow was added.

## Environment Limitations

- No physical Android device or adb/emulator was available. Visual verification
  used the RN Web build at 430 x 932.
- The LAN IP can change. Current API base is `http://192.168.1.24:8080/api`;
  changing Wi-Fi requires updating `.env` and restarting Expo.
- The browser CORS origin for port 8084 was added to local `.env.local` only.

## Business Decisions Needed

The following require product/owner confirmation before expanding the feature:

- exact definition of demo "Observations" and "Field days";
- expense status mapping and approval permissions;
- leave approval hierarchy;
- required fields for production demo/activity/expense/leave forms;
- whether mobile should expose tenant-wide or hierarchy-wide lists rather than
  current-user-only lists.

## Verification Status

- Backend tests: 171 passed.
- TypeScript: passed.
- Expo web export: passed.
- Android Hermes export: passed.
- Browser end-to-end writes: passed and cleaned.
- Final permission fixture: removed.