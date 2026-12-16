# Feature API Contract

Date: 2026-12-14

Base path:

```text
/api/mobile/workspace
```

Authentication: bearer token required. The employee identity is taken from the
token principal; no endpoint accepts an employee id.

## GET /demos

Query:

| Parameter | Required | Values |
|---|---|---|
| `source` | no | `CP` (default) or `SEED` |
| `search` | no | farmer, mobile, crop or brand text |

Feature gate: `FT0029` for CP, `FT0030` for SEED.

Response:

```json
{
  "source": "CP",
  "metrics": {
    "demos": 1,
    "observations": 0,
    "fieldDays": 0,
    "expense": 0.0
  },
  "content": [
    {
      "id": "179723240381457804",
      "farmerName": "Farmer",
      "farmerMobile": "9999999999",
      "crop": "Paddy",
      "brand": "Brand",
      "demoDate": "2026-12-14",
      "status": "DemoInitiated",
      "village": null,
      "acres": "1.5",
      "expense": "0.0",
      "createdBy": "RIslam"
    }
  ]
}
```

Rows are limited to the current user's `CreatedBy` and the latest 100 records.

## POST /demos

```json
{
  "source": "CP",
  "farmerName": "Farmer",
  "farmerMobile": "9999999999",
  "crop": "Paddy",
  "brand": "Brand",
  "acres": "1.5",
  "demoDate": "2026-12-14",
  "remarks": ""
}
```

Validation:

- source must be `CP` or `SEED`;
- farmer name and crop are required;
- date must use `yyyy-MM-dd`;
- acres must be numeric when supplied;
- write requires a non-read-only grant.

Response:

```json
{"id":"179723240381457804","message":"Demo saved successfully."}
```

## GET /expenses

Query: `tab=pending` or `tab=submitted` (default).

Feature gate: `FT0031`.

- `pending`: rows where `SupervisorUserName` equals the current user and
  `ExpenseApprovalstatus=0`;
- `submitted`: rows where `UserName` equals the current user.

Response rows contain `id`, `userName`, `employeeName`, `expenseType`,
`amount`, `claimedOn`, `status`, `statusLabel`, `remarks`.

## POST /expenses

```json
{
  "expenseType": "Travel",
  "amount": "321.50",
  "expenseDate": "2026-12-14",
  "remarks": "Field visit"
}
```

Amount must be greater than zero. The inserted row starts with
`ExpenseApprovalstatus=0`.

## POST /activities

```json
{
  "activityType": "Farmer meeting",
  "farmerName": "Farmer",
  "farmerMobile": "9999999999",
  "crop": "Paddy",
  "brand": "Brand",
  "remarks": "Details"
}
```

Feature gate: `FT0028`. Activity type and farmer name are required by the
mobile form; the backend requires activity type.

## POST /leaves

```json
{
  "fromDate": "2026-12-15",
  "toDate": "2026-12-16",
  "purpose": "Casual Leave",
  "remarks": "Details"
}
```

Feature gate: `FT0032`. Dates must use `yyyy-MM-dd`; the end date cannot be
before the start date. Rows are stored with `LeaveStatus=0`.

## Error Behaviour

| Status | Meaning |
|---|---|
| 401 | missing/invalid bearer token |
| 403 | feature missing, inactive or read-only |
| 400 | invalid source, date, number or required field |
| 500 | unexpected database/runtime error |

No endpoint returns another employee's demo, activity, expense or leave rows.