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

export async function downloadXlsx(fileName, sheetData) {
  if (!sheetData || sheetData.length === 0) {
    throw new Error('There is nothing to export for the current filters.')
  }
  const { default: writeExcelFile } = await import('write-excel-file/browser')
  await writeExcelFile(sheetData).toFile(fileName)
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
  }).toFile(fileName)
}

