# Database Verification

Date: 2026-12-14
Updated: 2026-12-16 (photo count rule: 1-5, at least one required)

> The current submission rule requires at least one photo and allows up to five.
> This retained real row predates that rule and still holds its five JPEGs; no
> existing data was changed.

## Scope

Verification was performed against the local SQL Server database
`AttendanceManagementDB` and the local upload directory
`backend/uploads/farmer-meetings`.

## Real Submission Preserved

The following row was created by an actual app user and was **not** removed:

```text
GeneralActivities._id        179724607000459059
Activity                    LC0043
ActivityValue               Farmer Engagement
GeneralActivity             LKP0518
GeneralActivityValue        Farmer meeting
L2Name / L3Name / L4Name    WEST 1 / SOLAPUR / Akluj
GeneralActivityVillage      Akluj-1
BrandValue                  Acerbo
CropValue                   AJWAIN
GeneralActivityFarmersCount 2
GeneralActivityRemarks      NA
CreatedBy                   1WZ012
CreatedDate                 2026-12-14T16:31:10.0049966+05:30
```

JSON metadata verified:

```text
FarmerMeeting.FotId          L400134
FarmerMeeting.BrandId        BR0001
FarmerMeeting.CropId         C0121
FarmerMeeting.VillageId      L50510
FarmerMeeting.FarmersCount   2
FarmerMeeting.Remarks        NA
FarmerMeeting.ActivityDate   2026-12-14
ClientRequestId              FM1797245915776109548
```

## Five Photo References

| Sequence | Stored name | Bytes |
|---:|---|---:|
| 1 | `179724607000459059_1_3dc60c418bd244038290f35c9a132565.jpeg` | 1,091,470 |
| 2 | `179724607000459059_2_86e4efa2d73246d79c74f4c2d18dd6be.jpeg` | 745,316 |
| 3 | `179724607000459059_3_1dcc477129c74fe68ffa83b44977adc6.jpeg` | 1,084,084 |
| 4 | `179724607000459059_4_f863a94a0a694ca08a437d500531027e.jpeg` | 1,223,539 |
| 5 | `179724607000459059_5_ec61a1a295bb4d09af28de35573c5cb2.jpeg` | 1,236,898 |

All five files exist under `backend/uploads/farmer-meetings`. The row has five
API references in `GeneralActivityPhoto1..5`, five matching legacy references
in `Photo1..5`, and a five-entry `FarmerMeeting.Photos` array in `JsonData`.

## QA Cleanup

The following QA rows were removed after their checks:

```text
179724550454258819
179724557233566536
179724626223180624
```

Verification after cleanup:

```text
QA rows remaining: 0
Temporary feature overrides remaining: 0
Real submission remaining: 1
```

QA photo files were deleted. Real files belonging to row `179724607000459059`
were retained.

## Notes

- `DemoFarmerMeetings` was not modified.
- No migration was executed.
- The actual file system and the database references were both checked; the
  row was not considered successful based on the API response alone.
