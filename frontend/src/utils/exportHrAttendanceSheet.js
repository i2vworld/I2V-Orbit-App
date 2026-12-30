/**
 * Styled HR monthly attendance workbook.
 *
 * Layout mirrors the HR attendance register used as the reference:
 *   1. Employee / hierarchy metadata columns
 *   2. One column per calendar day, grouped by month with weekday + day headers
 *   3. Attendance summary columns
 *
 * Daily cells are colour-coded (P/H/A/L/OFF) and the sheet freezes the first
 * four columns and the three header rows. A second sheet documents the legend,
 * period totals and any unavailable payroll-only columns.
 */

import { initCapFileName } from './exportExcel'

const NAVY = '#1F3864'
const NAVY_BORDER = '#142846'
const GREEN = '#1E6B43'
const SUMMARY_GREEN = '#1E6B43'
const ORANGE = '#C55A11'
const WHITE = '#FFFFFF'
const DATA_BORDER = '#C5D5CB'
const HEADER_BORDER = '#37775A'
const STRIPE = '#F4FAF6'

const P_STYLE = { bg: '#8DE0A0', text: '#0B3D1E' }
const H_STYLE = { bg: '#FFD37A', text: '#5A3900' }
const A_STYLE = { bg: '#FF9B9B', text: '#6B0F0F' }
const L_STYLE = { bg: '#A9C8FF', text: '#17376B' }
const OFF_STYLE = { bg: '#D9DEDB', text: '#48534D' }
const NM_STYLE = { bg: '#F1F3F2', text: '#5B6B63' }

const META_HEADERS = [
  'S.No',
  'EMP ID',
  'GRETHR ID',
  'USER NAME',
  'DOJ\n(mm/dd/yyyy)',
  'UNIT',
  'SQUAD',
  'TERRITORY',
  'FOT',
  'EMP ROLE',
  'EMPLOYEE STATUS',
]

const SUMMARY_HEADERS = [
  'MONTHLY DAYS',
  'Total Days Present',
  'Approved Leaves',
  'ACTUAL PAYABLE DAYS',
  'LOP DAYS',
  'REIMBURSEMENT',
  'NIGHT HALT ALLOWANCE',
  'OTHER ALLOWANCE',
  'LWD',
  'REMARKS',
  'DATE OF RESIGN/BREAK',
]

const META_WIDTHS = [6, 12, 12, 27, 13, 16, 19, 20, 17, 23, 14]
const DAY_WIDTH = 4.7
const SUMMARY_WIDTHS = [10, 12, 11, 12, 9, 14, 14, 14, 8, 24, 15]

function normalizeName(value) {
  const text = String(value ?? '').trim()
  if (!text) return ''
  return text
    .toLowerCase()
    .replace(/\b([a-z])/g, (letter) => letter.toUpperCase())
}

function monthHeading(monthKey) {
  if (!monthKey) return ''
  const [year, month] = monthKey.split('-')
  const date = new Date(Date.UTC(Number(year), Number(month) - 1, 1))
  const label = new Intl.DateTimeFormat('en-GB', {
    month: 'short',
    timeZone: 'UTC',
  }).format(date)
  return `${label}-${String(year).slice(2)}`
}

function formatLongDate(iso) {
  if (!iso) return ''
  const [year, month, day] = String(iso).split('-').map(Number)
  if (!year || !month || !day) return String(iso)
  const date = new Date(Date.UTC(year, month - 1, day))
  return new Intl.DateTimeFormat('en-GB', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    timeZone: 'UTC',
  }).format(date)
}

function toExcelDate(iso) {
  if (!iso) return null
  const [year, month, day] = String(iso).split('-').map(Number)
  if (!year || !month || !day) return null
  // UTC midnight keeps the Excel serial an exact whole day; using local noon
  // added a 06:30 time fraction in IST and made the formula bar show a time.
  return new Date(Date.UTC(year, month - 1, day, 0, 0, 0))
}

function headerStyle(background, { span, rowSpan, border = HEADER_BORDER, wrap = true } = {}) {
  const cell = {
    fontWeight: 'bold',
    fontSize: 10,
    textColor: WHITE,
    backgroundColor: background,
    borderColor: border,
    borderStyle: 'thin',
    align: 'center',
    alignVertical: 'center',
    wrap,
  }
  if (span && span > 1) cell.columnSpan = span
  if (rowSpan) cell.rowSpan = rowSpan
  return cell
}

function dataCell(value, options = {}) {
  const {
    align = 'left',
    bold = false,
    fill = WHITE,
    color,
    wrap = false,
    fontSize = 10,
    border = DATA_BORDER,
    valueType,
    format,
  } = options
  const cell = {
    value: value ?? '',
    type: valueType || String,
    backgroundColor: fill,
    borderColor: border,
    borderStyle: 'thin',
    align,
    alignVertical: 'center',
    fontSize,
    wrap,
  }
  if (bold) cell.fontWeight = 'bold'
  if (color) cell.textColor = color
  if (format) cell.format = format
  return cell
}

function dateCell(iso, fill) {
  const date = toExcelDate(iso)
  if (!date) {
    return dataCell('', { align: 'center', fill })
  }
  return dataCell(date, {
    align: 'center',
    fill,
    valueType: Date,
    format: 'm/d/yyyy',
  })
}

function dailyCell(code) {
  const normalized = String(code || '').trim().toUpperCase()
  const style = normalized === 'P'
    ? P_STYLE
    : normalized === 'H'
      ? H_STYLE
      : normalized === 'A'
        ? A_STYLE
        : normalized === 'L'
          ? L_STYLE
          : normalized === 'OFF'
            ? OFF_STYLE
            : normalized === 'NM'
              ? NM_STYLE
              : null
  return {
    value: normalized,
    type: String,
    align: 'center',
    alignVertical: 'center',
    fontWeight: normalized && normalized !== 'NM' ? 'bold' : undefined,
    fontSize: 9.5,
    textColor: style ? style.text : '#6B776F',
    backgroundColor: style ? style.bg : WHITE,
    borderColor: '#BED2C5',
    borderStyle: 'thin',
  }
}

function summaryNumber(value, fill) {
  return dataCell(Number(value) || 0, {
    align: 'center',
    fill,
    valueType: Number,
    format: '#,##0',
    bold: true,
    color: '#173C2B',
  })
}

function blankSummary(fill) {
  return dataCell('', { align: 'center', fill })
}

function buildSheetRows(sheet, employees) {
  const days = sheet.days || []
  const totalCols = META_HEADERS.length + days.length + SUMMARY_HEADERS.length

  const row1 = []
  const row2 = []
  const row3 = []

  META_HEADERS.forEach((label) => {
    row1.push({
      value: label,
      rowSpan: 3,
      height: 26,
      ...headerStyle(NAVY, { rowSpan: 3, border: NAVY_BORDER }),
    })
    row2.push(null)
    row3.push(null)
  })

  const groups = []
  days.forEach((day, index) => {
    const last = groups[groups.length - 1]
    if (last && last.monthKey === day.monthKey) {
      last.days.push({ day, index })
      return
    }
    groups.push({ monthKey: day.monthKey, days: [{ day, index }] })
  })

  groups.forEach((group) => {
    row1.push({
      value: monthHeading(group.monthKey),
      height: 26,
      ...headerStyle(GREEN, { span: group.days.length }),
    })
    for (let i = 1; i < group.days.length; i += 1) row1.push(null)
  })

  SUMMARY_HEADERS.forEach((label) => {
    const background = label === 'LWD' ? ORANGE : SUMMARY_GREEN
    const border = label === 'LWD' ? '#9B4309' : HEADER_BORDER
    row1.push({
      value: label,
      rowSpan: 3,
      height: 26,
      ...headerStyle(background, { rowSpan: 3, border }),
    })
  })

  days.forEach((day) => {
    const sunday = Boolean(day.sunday)
    row2.push({
      value: String(day.weekday || '').toUpperCase(),
      height: 19,
      ...headerStyle(sunday ? '#285A45' : GREEN, { border: HEADER_BORDER, wrap: false }),
    })
    row3.push({
      value: Number(day.day) || '',
      type: Number,
      height: 21,
      ...headerStyle(sunday ? '#285A45' : GREEN, { border: HEADER_BORDER, wrap: false }),
    })
  })

  SUMMARY_HEADERS.forEach(() => {
    row2.push(null)
    row3.push(null)
  })

  if (row1.length !== totalCols) {
    throw new Error('Attendance sheet header columns are not aligned.')
  }

  const rows = [row1, row2, row3]

  employees.forEach((employee, index) => {
    const fill = index % 2 === 0 ? WHITE : STRIPE
    const status = String(employee.employeeStatus || '')
    const statusColor = status.toLowerCase() === 'active'
      ? '#16643B'
      : status
        ? '#9A3412'
        : undefined
    const row = [
      dataCell(index + 1, { align: 'center', fill, valueType: Number, format: '0' }),
      dataCell(employee.userId, { align: 'center', fill, bold: true }),
      dataCell(employee.greytHR, { align: 'center', fill }),
      dataCell(normalizeName(employee.employeeName), { fill, bold: true, wrap: true }),
      dateCell(employee.dateOfJoining, fill),
      dataCell(employee.unitName, { fill, wrap: true }),
      dataCell(employee.squadName, { fill, wrap: true }),
      dataCell(employee.territoryName, { fill, wrap: true }),
      dataCell(employee.fotName, { fill, wrap: true }),
      dataCell(employee.role, { fill, wrap: true }),
      dataCell(status, { align: 'center', fill, bold: Boolean(status), color: statusColor }),
    ]

    days.forEach((_, dayIndex) => {
      row.push(dailyCell(employee.dailyStatuses?.[dayIndex]))
    })

    row.push(
      summaryNumber(sheet.periodDays || days.length, '#EAF4EE'),
      summaryNumber(employee.presentDays, fill),
      summaryNumber(employee.approvedLeaves, fill),
      summaryNumber(employee.payableDays, '#E4F4E8'),
      blankSummary(fill),
      blankSummary(fill),
      summaryNumber(employee.nightHalts, fill),
      blankSummary(fill),
      blankSummary(fill),
      blankSummary(fill),
      dateCell(employee.dateOfResignOrBreak, fill),
    )

    if (row.length !== totalCols) {
      throw new Error('Attendance sheet data columns are not aligned.')
    }
    row[0].height = 25
    rows.push(row)
  })

  return rows
}

function buildSummarySheet(sheet, employees, filterSummary, exportedAt) {
  const totalCols = 5
  const totals = employees.reduce((accumulator, employee) => ({
    present: accumulator.present + (Number(employee.presentDays) || 0),
    leaves: accumulator.leaves + (Number(employee.approvedLeaves) || 0),
    payable: accumulator.payable + (Number(employee.payableDays) || 0),
    nightHalts: accumulator.nightHalts + (Number(employee.nightHalts) || 0),
    halfDays: accumulator.halfDays + (Number(employee.halfDays) || 0),
  }), { present: 0, leaves: 0, payable: 0, nightHalts: 0, halfDays: 0 })

  const title = `HR ATTENDANCE SHEET — ${formatLongDate(sheet.startDate)} to ${formatLongDate(sheet.endDate)}`
  const rows = []

  rows.push([
    {
      value: title,
      columnSpan: totalCols,
      backgroundColor: NAVY,
      textColor: WHITE,
      fontWeight: 'bold',
      fontSize: 14,
      height: 30,
      align: 'left',
      alignVertical: 'center',
    },
    null, null, null, null,
  ])

  rows.push([
    {
      value: `${employees.length} employees · ${sheet.periodDays} days · ${sheet.sundays} Sundays`,
      columnSpan: totalCols,
      textColor: '#4B5F55',
      fontSize: 10.5,
      align: 'left',
    },
    null, null, null, null,
  ])

  rows.push([
    {
      value: `Generated ${exportedAt}${filterSummary ? ` · ${filterSummary}` : ''}`,
      columnSpan: totalCols,
      textColor: '#6B7A72',
      fontSize: 9.5,
      align: 'left',
      wrap: true,
    },
    null, null, null, null,
  ])

  rows.push([dataCell('', { fill: WHITE }), dataCell('', { fill: WHITE }), dataCell('', { fill: WHITE }), dataCell('', { fill: WHITE }), dataCell('', { fill: WHITE })])

  rows.push([
    {
      value: 'DAILY STATUS LEGEND',
      columnSpan: totalCols,
      backgroundColor: GREEN,
      textColor: WHITE,
      fontWeight: 'bold',
      fontSize: 11,
      height: 22,
      align: 'left',
      alignVertical: 'center',
    },
    null, null, null, null,
  ])

  const legend = [
    ['P', P_STYLE, 'Present — Full day / Present / Started work'],
    ['H', H_STYLE, 'Half day'],
    ['A', A_STYLE, 'Absent'],
    ['L', L_STYLE, 'Approved leave (status 1, 2 or 3 in dbo.Leaves)'],
    ['OFF', OFF_STYLE, 'Weekly off — Sunday with no attendance or approved leave'],
    ['NM', NM_STYLE, 'Not marked — no attendance entry recorded for that day'],
  ]

  legend.forEach(([code, style, meaning]) => {
    rows.push([
      {
        value: code,
        type: String,
        align: 'center',
        alignVertical: 'center',
        fontWeight: 'bold',
        fontSize: 10,
        backgroundColor: style ? style.bg : WHITE,
        textColor: style ? style.text : '#6B776F',
        borderColor: DATA_BORDER,
        borderStyle: 'thin',
        height: 20,
      },
      {
        value: meaning,
        columnSpan: totalCols - 1,
        align: 'left',
        alignVertical: 'center',
        fontSize: 10,
        textColor: '#24372C',
        borderColor: DATA_BORDER,
        borderStyle: 'thin',
      },
      null, null, null,
    ])
  })

  rows.push([dataCell('', { fill: WHITE }), dataCell('', { fill: WHITE }), dataCell('', { fill: WHITE }), dataCell('', { fill: WHITE }), dataCell('', { fill: WHITE })])

  rows.push([
    {
      value: 'PERIOD TOTALS',
      columnSpan: totalCols,
      backgroundColor: GREEN,
      textColor: WHITE,
      fontWeight: 'bold',
      fontSize: 11,
      height: 22,
      align: 'left',
      alignVertical: 'center',
    },
    null, null, null, null,
  ])

  const kpis = [
    ['Employees in export', employees.length],
    ['Total present days', totals.present],
    ['Approved leave days', totals.leaves],
    ['Actual payable days', totals.payable],
    ['Half days', totals.halfDays],
    ['Night halts', totals.nightHalts],
  ]
  kpis.forEach(([label, value]) => {
    rows.push([
      {
        value: label,
        columnSpan: 3,
        fontWeight: 'bold',
        fontSize: 10,
        textColor: '#24372C',
        backgroundColor: STRIPE,
        borderColor: DATA_BORDER,
        borderStyle: 'thin',
        align: 'left',
        alignVertical: 'center',
        height: 20,
      },
      null, null,
      {
        value,
        type: Number,
        format: '#,##0',
        align: 'center',
        alignVertical: 'center',
        fontWeight: 'bold',
        fontSize: 10,
        textColor: '#173C2B',
        borderColor: DATA_BORDER,
        borderStyle: 'thin',
      },
      { value: '', borderColor: DATA_BORDER, borderStyle: 'thin' },
    ])
  })

  rows.push([dataCell('', { fill: WHITE }), dataCell('', { fill: WHITE }), dataCell('', { fill: WHITE }), dataCell('', { fill: WHITE }), dataCell('', { fill: WHITE })])

  rows.push([
    {
      value: 'NOTES',
      columnSpan: totalCols,
      backgroundColor: GREEN,
      textColor: WHITE,
      fontWeight: 'bold',
      fontSize: 11,
      height: 22,
      align: 'left',
      alignVertical: 'center',
    },
    null, null, null, null,
  ])

  const notes = [
    'Daily status cells come from dbo.Attendence for the selected period; approved leave overlays come from dbo.Leaves.',
    'NM means no attendance entry exists for that weekday in dbo.Attendence; it is not counted as present or absent.',
    'Employee ID, GreytHR ID, DOJ, role, active status and resignation date come from dbo.UserDetails.',
    'Payroll-only columns (LOP Days, Reimbursement, Other Allowance, LWD and Remarks) are left blank because those values are not stored in the attendance database.',
    'Night Halt Allowance shows the count of distinct attendance dates marked as a night halt.',
  ]
  notes.forEach((note) => {
    rows.push([
      {
        value: note,
        columnSpan: totalCols,
        align: 'left',
        alignVertical: 'center',
        wrap: true,
        fontSize: 9.5,
        textColor: '#415248',
        height: 28,
      },
      null, null, null, null,
    ])
  })

  return rows
}

function buildFileName(startDate, endDate) {
  const start = String(startDate || '').slice(0, 7)
  const end = String(endDate || '').slice(0, 7)
  if (start && start === end) {
    return `hr-attendance-sheet-${start}.xlsx`
  }
  return `hr-attendance-sheet-${startDate}-to-${endDate}.xlsx`
}

/**
 * @param {object} options
 * @param {object} options.sheet       Payload returned by GET /api/attendance/hr-sheet
 * @param {Array}  options.employees   Subset of sheet.employees to include (filters applied)
 * @param {string} [options.filterSummary]
 */
export async function downloadHrAttendanceSheet({
  sheet,
  employees = [],
  filterSummary = '',
} = {}) {
  if (!sheet || !Array.isArray(sheet.days) || sheet.days.length === 0) {
    throw new Error('The selected period has no attendance dates to export.')
  }
  if (!employees.length) {
    throw new Error('No employees match the current filters.')
  }

  const days = sheet.days
  const totalCols = META_HEADERS.length + days.length + SUMMARY_HEADERS.length
  const columns = [
    ...META_WIDTHS.map((width) => ({ width })),
    ...days.map(() => ({ width: DAY_WIDTH })),
    ...SUMMARY_WIDTHS.map((width) => ({ width })),
  ]
  const exportedAt = new Date().toLocaleString('en-GB', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  })
  const mainRows = buildSheetRows(sheet, employees)
  const summaryRows = buildSummarySheet(sheet, employees, filterSummary, exportedAt)
  const startKey = String(sheet.startDate || '').slice(0, 7)
  const sheetName = startKey === String(sheet.endDate || '').slice(0, 7)
    ? `Attendance ${monthHeading(startKey)}`
    : 'HR Attendance'

  const { default: writeExcelFile } = await import('write-excel-file/browser')
  await writeExcelFile([
    {
      data: mainRows,
      sheet: sheetName,
      columns,
      orientation: 'landscape',
      showGridLines: false,
      stickyRowsCount: 3,
      stickyColumnsCount: 4,
      zoomScale: 0.85,
    },
    {
      data: summaryRows,
      sheet: 'Summary & Legend',
      columns: [{ width: 12 }, { width: 30 }, { width: 24 }, { width: 14 }, { width: 14 }],
      showGridLines: false,
      zoomScale: 1,
    },
  ], {
    fontFamily: 'Calibri',
    fontSize: 10,
  }).toFile(initCapFileName(buildFileName(sheet.startDate, sheet.endDate)))
}
