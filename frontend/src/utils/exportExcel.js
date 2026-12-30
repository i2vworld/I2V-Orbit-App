/**
 * Browser-side Excel reports using write-excel-file.
 *
 * Two entry points:
 *  - downloadXlsx(fileName, sheetData): raw compatibility helper.
 *  - downloadReport(fileName, options): a structured, formatted report with a
 *    title block, KPI section and one or more bordered tables.
 */

const BRAND = '#10382a'
const GREEN = '#2c7258'
const HEADER_BG = '#eaf3e9'
const SECTION_BG = '#f1f4ef'
const BORDER = '#dce6d5'
const MUTED = '#66736b'
const WHITE = '#ffffff'
const NEGATIVE = '#b42318'
const BAND_TITLE = '#10382a'
const BAND_SECTION = '#eaf3e9'
const BAND_HEADER = '#2c7258'

const INT_FORMAT = '#,##0'
const MONEY_FORMAT = '[$$-409]#,##0'
const DECIMAL_FORMAT = '#,##0.0'
const PERCENT_FORMAT = '0.0%'

const REPORT_NAME_ACRONYMS = {
  hr: 'HR',
  mis: 'MIS',
  kpi: 'KPI',
  fot: 'FOT',
  fots: 'FOTs',
  id: 'ID',
}

/**
 * Converts any report filename into a readable Init Cap name while keeping
 * date fragments such as 2026-12-28 intact:
 *   expense-mis-2026-01-01-to-2026-12-28.xlsx
 *     -> Expense MIS 2026-01-01 To 2026-12-28.xlsx
 *   hr-attendance-sheet-2026-12.xlsx
 *     -> HR Attendance Sheet 2026-12.xlsx
 */
export function initCapFileName(fileName) {
  if (fileName === null || fileName === undefined) return fileName
  const raw = String(fileName).trim()
  if (!raw) return raw
  const extensionMatch = raw.match(/\.[A-Za-z0-9]+$/)
  const extension = extensionMatch ? extensionMatch[0].toLowerCase() : ''
  const base = extensionMatch ? raw.slice(0, -extension.length) : raw
  const protectedDates = base.replace(/(\d{4}-\d{2}-\d{2}|\d{4}-\d{2})/g, (date) =>
    date.replaceAll('-', '\u0001'))
  return protectedDates
    .replace(/[-_]+/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
    .split(' ')
    .filter(Boolean)
    .map((token) => {
      if (/^\d{4}\u0001\d{2}(?:\u0001\d{2})?$/.test(token)) {
        return token.replaceAll('\u0001', '-')
      }
      const lower = token.toLowerCase()
      if (REPORT_NAME_ACRONYMS[lower]) return REPORT_NAME_ACRONYMS[lower]
      return lower.charAt(0).toUpperCase() + lower.slice(1)
    })
    .join(' ') + extension
}

export async function downloadXlsx(fileName, sheetData) {
  if (!sheetData || sheetData.length === 0) {
    throw new Error('There is nothing to export for the current filters.')
  }
  const { default: writeExcelFile } = await import('write-excel-file/browser')
  await writeExcelFile(sheetData).toFile(initCapFileName(fileName))
}

export function excelCell(value) {
  if (value === null || value === undefined) return ''
  return String(value)
}

/* ---------------- styled cell builders ---------------- */

function titleCell(value, span, variant) {
  if (variant === 'banded') {
    return {
      value,
      columnSpan: span,
      fontWeight: 'bold',
      fontSize: 16,
      textColor: WHITE,
      backgroundColor: BAND_TITLE,
      height: 30,
    }
  }
  return {
    value,
    columnSpan: span,
    fontWeight: 'bold',
    fontSize: 16,
    textColor: BRAND,
    height: 26,
  }
}

function metaCell(value, span) {
  return { value, columnSpan: span, fontSize: 10.5, textColor: MUTED }
}

function spacerCell(span) {
  return { value: '', columnSpan: span, height: 8 }
}

function sectionCell(value, span, variant) {
  if (variant === 'banded') {
    return {
      value,
      columnSpan: span,
      fontWeight: 'bold',
      fontSize: 12,
      textColor: BRAND,
      backgroundColor: BAND_SECTION,
      height: 22,
    }
  }
  return {
    value,
    columnSpan: span,
    fontWeight: 'bold',
    fontSize: 12,
    textColor: GREEN,
    backgroundColor: HEADER_BG,
    height: 22,
  }
}

function headerCell(value, align = 'left', variant) {
  if (variant === 'banded') {
    return {
      value,
      fontWeight: 'bold',
      textColor: WHITE,
      backgroundColor: BAND_HEADER,
      borderColor: BAND_HEADER,
      align,
      wrap: true,
    }
  }
  return {
    value,
    fontWeight: 'bold',
    backgroundColor: SECTION_BG,
    borderColor: BORDER,
    align,
    wrap: true,
  }
}

export function textCell(value, align) {
  return { value: value ?? '', borderColor: BORDER, align }
}

export function intCell(value) {
  return {
    value: Number(value) || 0,
    type: Number,
    format: INT_FORMAT,
    align: 'right',
    borderColor: BORDER,
  }
}

export function moneyCell(value) {
  return {
    value: Math.round(Number(value) || 0),
    type: Number,
    format: MONEY_FORMAT,
    align: 'right',
    borderColor: BORDER,
  }
}

/** Plain right-aligned amount used by the Finance reports; negatives are red. */
export function amountCell(value) {
  const amount = Math.round(Number(value) || 0)
  const cell = {
    value: amount,
    type: Number,
    format: INT_FORMAT,
    align: 'right',
    borderColor: BORDER,
  }
  if (amount < 0) {
    cell.textColor = NEGATIVE
  }
  return cell
}

/** Count column; a null/blank value leaves the cell empty like the reference file. */
export function countCell(value) {
  if (value === null || value === undefined || value === '') {
    return emptyCell()
  }
  return {
    value: Number(value) || 0,
    type: Number,
    format: INT_FORMAT,
    align: 'center',
    borderColor: BORDER,
  }
}

/** Fractional share (0.998) rendered as 99.8%. */
export function shareCell(value) {
  return {
    value: Number(value) || 0,
    type: Number,
    format: PERCENT_FORMAT,
    align: 'center',
    borderColor: BORDER,
  }
}

export function emptyCell() {
  return { value: '', borderColor: BORDER }
}

export function labelCell(value, { bold = false } = {}) {
  const cell = {
    value: value ?? '',
    borderColor: BORDER,
  }
  if (bold) {
    cell.fontWeight = 'bold'
  }
  return cell
}

export function decimalCell(value) {
  return {
    value: Number(value) || 0,
    type: Number,
    format: DECIMAL_FORMAT,
    align: 'right',
    borderColor: BORDER,
  }
}

/* ---------------- structured report ---------------- */

/**
 * options:
 *   title, subtitle?, columns: [widths], sections: [
 *     { type: 'kpi', rows: [[label, valueCell], ...] },
 *     { type: 'table', title?, header: [labels], rows: [[cell, ...], ...],
 *       variant?: 'banded' },
 *   ],
 *   variant?: 'banded', showGenerated?: boolean
 */
export async function downloadReport(fileName, options) {
  const { title, subtitle, columns, sections, variant, showGenerated = true } = options
  const span = Math.max(1, columns.length)
  const rows = []

  rows.push([titleCell(title, span, variant)])
  if (subtitle) {
    rows.push([metaCell(subtitle, span)])
  }
  if (showGenerated) {
    rows.push([
      metaCell(
        `Generated ${new Date().toLocaleString('en-GB', {
          day: '2-digit',
          month: 'short',
          year: 'numeric',
          hour: '2-digit',
          minute: '2-digit',
        })}`,
        span,
      ),
    ])
  }
  rows.push([spacerCell(span)])

  sections.forEach((section) => {
    const sectionVariant = section.variant || variant

    if (section.type === 'kpi') {
      rows.push([sectionCell('KPI', span, sectionVariant)])
      section.rows.forEach(([label, cell]) => {
        rows.push([
          { value: label, fontWeight: 'bold', borderColor: BORDER },
          cell,
        ])
      })
      rows.push([spacerCell(span)])
      return
    }

    if (section.type === 'table') {
      if (section.title) {
        rows.push([sectionCell(section.title, span, sectionVariant)])
      }
      rows.push(
        section.header.map((label) => headerCell(
          label,
          sectionVariant === 'banded' ? 'center' : 'left',
          sectionVariant,
        )),
      )
      section.rows.forEach((row) => rows.push(row))
      rows.push([spacerCell(span)])
    }
  })

  const { default: writeExcelFile } = await import('write-excel-file/browser')
  await writeExcelFile(rows, {
    columns: columns.map((width) => ({ width })),
  }).toFile(initCapFileName(fileName))
}

/* ---------------- Expense MIS workbook ---------------- */

const MIS_TITLE_BG = '#002060'
const MIS_HEADER_BG = '#0055a4'
const MIS_BORDER = '#a6a6a6'
const MIS_LEAP_VENDOR = 'I2V'

const MIS_COLUMNS = [
  { width: 14 }, // LEAP VENDOR
  { width: 18 }, // SQUAD
  { width: 18 }, // TERRITORY
  { width: 12 }, // DATE
  { width: 8 },  // MONTH
  { width: 8 },  // YEAR
  { width: 34 }, // CATEGORY
  { width: 34 }, // DESCRIPTION
  { width: 22 }, // VENDOR
  { width: 12 }, // AMOUNT
  { width: 8 },  // TAX
  { width: 13 }, // TOTAL AMT
]

const MIS_HEADERS = [
  'LEAP VENDOR',
  'SQUAD',
  'TERRITORY',
  'DATE',
  'MONTH',
  'YEAR',
  'CATEGORY',
  'DESCRIPTION',
  'VENDOR',
  'AMOUNT',
  'TAX',
  'TOTAL AMT',
]

function misText(value, align = 'left') {
  return {
    value: value ?? '',
    borderColor: MIS_BORDER,
    align,
  }
}

function misDate(value) {
  if (!value) return { value: '', borderColor: MIS_BORDER, align: 'center' }
  const [year, month, day] = String(value).split('-').map(Number)
  return {
    value: new Date(Date.UTC(year, (month || 1) - 1, day || 1, 0, 0, 0)),
    type: Date,
    format: 'm/d/yyyy',
    borderColor: MIS_BORDER,
    align: 'center',
  }
}

function misNumber(value) {
  return {
    value: Math.round(Number(value) || 0),
    type: Number,
    format: INT_FORMAT,
    borderColor: MIS_BORDER,
    align: 'right',
  }
}

function misSheet(monthRows) {
  const first = monthRows[0]
  const title = `EXPENSES DETAILS ${String(first.month).toUpperCase()}'${first.year}`
  const rows = [
    [{
      value: title,
      columnSpan: MIS_HEADERS.length,
      backgroundColor: MIS_TITLE_BG,
      textColor: WHITE,
      borderColor: MIS_BORDER,
      fontWeight: 'bold',
      fontSize: 14,
      height: 28,
      align: 'center',
      alignVertical: 'center',
    }],
    MIS_HEADERS.map((label) => ({
      value: label,
      backgroundColor: MIS_HEADER_BG,
      textColor: WHITE,
      borderColor: MIS_BORDER,
      fontWeight: 'bold',
      align: 'center',
      alignVertical: 'center',
      wrap: true,
    })),
    ...monthRows.map((row) => [
      misText(MIS_LEAP_VENDOR),
      misText(row.squad),
      misText(row.territory),
      misDate(row.date),
      misText(row.month, 'center'),
      misText(row.year, 'center'),
      misText(row.category),
      misText(row.description),
      misText(row.vendor),
      misNumber(row.amount),
      misText('-', 'right'),
      misNumber(row.amount),
    ]),
  ]

  return {
    data: rows,
    sheet: `${first.month} ${first.year}`,
    columns: MIS_COLUMNS,
    showGridLines: false,
    orientation: 'landscape',
    stickyRowsCount: 2,
  }
}

/**
 * Build the finance MIS workbook from the flat ExpenseTracker rows returned by
 * GET /api/expenses/mis. A multi-month filter gets one sheet per month.
 */
export async function downloadExpenseMis({
  rows = [],
  startDate = '',
  endDate = '',
} = {}) {
  if (!rows.length) {
    throw new Error('No expense tracker rows match the selected period.')
  }

  const groups = new Map()
  for (const row of rows) {
    const key = `${row.year}-${String(row.month).toUpperCase()}`
    if (!groups.has(key)) {
      groups.set(key, [])
    }
    groups.get(key).push(row)
  }

  const sheets = [...groups.values()]
    .sort((first, second) => String(first[0].date).localeCompare(String(second[0].date)))
    .map(misSheet)

  const first = rows[0]
  const fileName = sheets.length === 1
    ? `expense-mis-${String(first.month).toLowerCase()}-${first.year}.xlsx`
    : `expense-mis-${startDate || first.date}-to-${endDate || rows[rows.length - 1].date}.xlsx`

  const { default: writeExcelFile } = await import('write-excel-file/browser')
  await writeExcelFile(sheets, {
    fontFamily: 'Calibri',
    fontSize: 10,
  }).toFile(initCapFileName(fileName))
}

