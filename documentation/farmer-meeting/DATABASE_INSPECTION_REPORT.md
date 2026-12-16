# Database Inspection Report

Date: 2026-12-14

## Conclusion

The existing database has photo **references**, but no binary or object-storage
upload path for Farmer Meeting photos in the current mobile backend. The live
Farmer Meeting flow writes activity records to `dbo.GeneralActivities`. That
table has five activity photo-reference columns, which are reused. Photo files
are stored on the backend filesystem and their metadata is stored in
`GeneralActivities.JsonData`.

No new table and no Flyway migration were added.

## Tables Investigated

| Table | Observation | Decision |
|---|---|---|
| `dbo.GeneralActivities` | 12,877 Farmer Meeting rows (`GeneralActivity=LKP0518`); current mobile activity target | Used |
| `dbo.DemoFarmerMeetings` | Farmer-meeting-shaped table, but only 1 row; `MeetingPhoto1..5` are empty | Not used |
| `dbo.FormSubmission` | 66,958 legacy form rows with many photo columns; not the current mobile API target | Not used |
| `dbo.UserAccessControlMapping` | Authoritative JSON `SalesArea` user assignment | Used |
| `dbo.L4` | FOT source used by the current flow and assignment join target | Used |
| `dbo.L5` | Village source, filtered by `L4Id` | Used |
| `dbo.Brand` | Brand master | Used |
| `dbo.Crop` | Crop master | Used |
| `dbo.LookupCategory` / `dbo.Lookup` | Category/item selection source | Used |

The lone `DemoFarmerMeetings` row has no populated meeting photos and the table
is not wired to the active mobile activity workflow. Writing to it would have
created a second Farmer Meeting persistence path without an existing consumer.
`FormSubmission` is historical data and is not used by the restored mobile API.

## Existing Photo Storage Finding

`GeneralActivities` stores photo values in text columns:

```text
GeneralActivityPhoto1 .. GeneralActivityPhoto5   nvarchar(max)
Photo1 .. Photo5                                 nvarchar(max)
```

Of the 12,877 Farmer Meeting rows:

```text
Rows with any existing photo reference: 12,549
Rows with GeneralActivityPhoto1 populated: 12,473
Rows with legacy Photo1 populated: 1
```

Sampled populated values are external URLs such as:

```text
https://tech.dibbleag.com/I2VGroundOpsPhotos/Photos/GeneralActivities/...
```

This confirms that existing Farmer Meeting photos are references to external
storage, not binary values in the database. No upload endpoint, credential or
local object-storage service for that host was available in the existing
backend. The implementation therefore adds local backend storage while keeping
the established reference columns.

## User FOT Assignment

User assignments are stored in `dbo.UserAccessControlMapping.SalesArea` as a
JSON array. The L4 element is joined to `dbo.L4.L4Id` and scoped by
`IsActive='1'` and tenant. `UserDetails.L4Id` is employee master data and is not
used as a fallback because it is stale or blank for many users.

```text
1WZ012 -> SalesArea.L4=L400134 -> L4Name=Akluj
I00627 -> SalesArea.L4=L400002 -> L4Name=BELLARY
BDB008 -> no active SalesArea assignment
TestFO -> no UserDetails or UserAccessControlMapping row
```

Full SQL and verification: `FOT_ASSIGNMENT_FIX.md`.

## Live Activity Mapping

The form writes one Farmer Meeting row using the same identity used by the
dynamic activity selection flow:

```text
Activity              = LC0043
ActivityValue         = Farmer Engagement
GeneralActivity       = LKP0518
GeneralActivityValue  = Farmer meeting
DateOfGeneralActivity = selected date (YYYY-MM-DD)
GeneralActivityFarmersCount = farmers attended
GeneralActivityRemarks       = optional remarks
CreatedBy             = authenticated username
TenantId              = authenticated tenant
Status / IsSync       = Completed / 0
```

The selected FOT is resolved from active `L4`; the village is an active `L5`
row belonging to that FOT. Brand and Crop are resolved against active tenant
brand/crop masters. Display names are taken from the database, not trusted from
the client.

## Five-photo Mapping

Each sequence is written to both reference column families:

```text
Photo 1 -> GeneralActivityPhoto1, Photo1
Photo 2 -> GeneralActivityPhoto2, Photo2
Photo 3 -> GeneralActivityPhoto3, Photo3
Photo 4 -> GeneralActivityPhoto4, Photo4
Photo 5 -> GeneralActivityPhoto5, Photo5
```

The values are backend API URLs:

```text
/api/mobile/farmer-meetings/photos/{storedName}
```

Each URL points to a file under the configured upload directory. Full metadata
(sequence, original name, stored name, content type, size, URL and upload time)
is written to `JsonData` under `FarmerMeeting.Photos`.

## Existing User Submission Verified

A real submission made through the running form was preserved:

```text
_id: 179724607000459059
CreatedBy: 1WZ012
CreatedDate: 2026-12-14T16:31:10.0049966+05:30
Activity: LC0043 / Farmer Engagement
GeneralActivity: LKP0518 / Farmer meeting
FOT: L400134 / Akluj
Brand: BR0001 / Acerbo
Crop: C0121 / AJWAIN
Village: L50510 / Akluj-1
Farmers: 2
Remarks: NA
ClientRequestId: FM1797245915776109548
```

Five `.jpeg` references and five files were verified. The files range from
745,316 to 1,236,898 bytes. See `DATABASE_VERIFICATION.md` for the detailed
verification output.

## Data Safety

- QA test activity rows were removed.
- QA photo files were removed.
- Temporary feature grant `QA_FARMER_TEMP` was removed.
- The real `1WZ012` submission and its files were retained.
- No test changes were made to `DemoFarmerMeetings`.
