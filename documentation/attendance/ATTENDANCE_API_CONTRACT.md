# Attendance API Contract

Date: 2026-12-11

## Base

```text
Local backend:      http://localhost:8080/api
Physical device:    http://192.168.1.24:8080/api
Authentication:     Authorization: Bearer <GroundOps JWT>
Employee identity:  derived from JWT; never sent by the client
Time zone:          Asia/Kolkata (backend authority)
```

## GET /api/mobile/attendance/today

Returns the authenticated employee's current mobile attendance state.

### Response 200 - not started

```json
{
  "username": "RIslam",
  "employeeName": "RAKIBUL ISLAM",
  "date": "2026-12-11",
  "today": true,
  "state": "not_started",
  "rawStatus": null,
  "statusLabel": "Not started",
  "startedAt": null,
  "endedAt": null,
  "startedAtLabel": null,
  "endedAtLabel": null,
  "duration": "00:00",
  "attendanceId": null,
  "timeZone": "Asia/Kolkata",
  "unitName": null,
  "squadName": null,
  "territoryName": null,
  "fotName": null
}
```

### Response 200 - on duty

```json
{
  "username": "I00601",
  "employeeName": "Test Employee",
  "date": "2026-12-11",
  "today": true,
  "state": "on_duty",
  "rawStatus": "StartedWork",
  "statusLabel": "On duty",
  "startedAt": "2026-12-11T15:56:32.269891",
  "endedAt": null,
  "startedAtLabel": "03:56 PM",
  "endedAtLabel": null,
  "duration": "00:00",
  "attendanceId": "179699052426487784",
  "timeZone": "Asia/Kolkata",
  "unitName": "WEST 1",
  "squadName": "PUNE",
  "territoryName": "Solapur",
  "fotName": null
}
```

### Response 200 - completed

```json
{
  "state": "completed",
  "rawStatus": "HalfDay",
  "statusLabel": "HalfDay",
  "startedAtLabel": "05:43 PM",
  "endedAtLabel": "05:43 PM",
  "duration": "00:00"
}
```

A closed row with `duration >= 06:00` returns `rawStatus: "FullDay"`.
Historical open rows older than yesterday are ignored for the dashboard state.

## POST /api/mobile/attendance/check-in

Optional body:

```json
{
  "latitude": "17.4175859",
  "longitude": "78.3662772"
}
```

The body may be omitted or empty. Coordinates are stored if supplied; they are
not required.

### Response 200

Returns the newly persisted on-duty `MobileAttendanceDto` (same shape as
`today`).

### Errors

| HTTP | Meaning |
|---:|---|
| 401 | Missing/invalid JWT |
| 403 | FT0027 attendance feature not granted |
| 409 | Active check-in exists, or today's attendance is already recorded |
| 500 | Database/write failure |

Example conflict:

```json
{
  "type": "https://attendance.local/problems/409",
  "title": "Attendance conflict",
  "status": 409,
  "detail": "An active check-in already exists.",
  "instance": "/api/mobile/attendance/check-in"
}
```

## POST /api/mobile/attendance/check-out

Request body is the same optional coordinate body as check-in.

### Response 200

Returns the closed persisted record, for example:

```json
{
  "state": "completed",
  "statusLabel": "FullDay",
  "duration": "07:00",
  "startedAtLabel": "10:32 AM",
  "endedAtLabel": "05:32 PM"
}
```

### Errors

| HTTP | Meaning |
|---:|---|
| 401 | Missing/invalid JWT |
| 403 | FT0027 attendance feature not granted |
| 409 | No active check-in, or already checked out |
| 500 | Database/write failure |

## GET /api/mobile/attendance/history?limit=50

- `limit` is constrained to 1..100.
- Returns only the authenticated user's records, newest first.

```json
{
  "username": "RIslam",
  "timeZone": "Asia/Kolkata",
  "count": 2,
  "records": [
    {
      "date": "2026-12-11",
      "state": "completed",
      "statusLabel": "FullDay",
      "startedAtLabel": "10:32 AM",
      "endedAtLabel": "05:32 PM",
      "duration": "07:00"
    },
    {
      "date": "2026-09-29",
      "state": "on_duty",
      "statusLabel": "On duty",
      "startedAtLabel": "10:32 AM",
      "endedAtLabel": null,
      "duration": "00:00"
    }
  ]
}
```

History includes actual legacy rows; the dashboard active-window rule is only
for today/active state.

## GET /api/mobile/attendance/calendar?month=2026-12

- `month` is `yyyy-MM`; omitted means the current month in IST.
- Returns a deduplicated set of dated attendance records for the month.

```json
{
  "username": "RIslam",
  "month": "2026-12",
  "timeZone": "Asia/Kolkata",
  "count": 1,
  "records": [
    {
      "date": "2026-12-11",
      "state": "completed",
      "statusLabel": "HalfDay",
      "startedAtLabel": "05:43 PM",
      "endedAtLabel": "05:43 PM"
    }
  ]
}
```

Invalid month format -> 400 `Invalid filter`.

## GET /api/mobile/permissions (existing)

The mobile app checks this response before showing attendance:

```json
{
  "grantedCount": 23,
  "activeFeatures": 96,
  "permissions": [
    {
      "featureId": "FT0027",
      "aliasFeatureId": "ATTENDANCE",
      "featureName": "Attendance",
      "granted": true
    }
  ]
}
```

The app checks `featureId === "FT0027" && granted === true`. The backend checks
the same effective permission.

## DTO Field Semantics

| Field | Meaning |
|---|---|
| `date` | Attendance row date, or current local date for not started |
| `today` | Whether the row date equals the current IST date |
| `state` | `not_started`, `on_duty`, `completed` |
| `rawStatus` | Stored `AttendenceStatus` |
| `statusLabel` | `Not started`, `On duty`, or stored completed status |
| `startedAt` | Raw stored `PunchInTime` |
| `endedAt` | Raw stored `PunchOutTime` |
| `startedAtLabel` | Authoritative 12-hour server display |
| `endedAtLabel` | Authoritative 12-hour server display |
| `duration` | Stored `Duration` / computed `HH:mm` |
| `attendanceId` | Legacy `_id` of the selected row |
| `timeZone` | `Asia/Kolkata` |

## Error Body Convention

Errors use the existing Spring `ProblemDetail` format:

```json
{
  "type": "https://attendance.local/problems/<status>",
  "title": "...",
  "status": 409,
  "detail": "...",
  "instance": "/api/mobile/attendance/check-in"
}
```

The mobile API client surfaces `detail` to the dashboard/modal.
