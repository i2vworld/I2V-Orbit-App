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

const INT_FORMAT = '#,##0'
const MONEY_FORMAT = '[$$-409]#,##0'
const DECIMAL_FORMAT = '#,##0.0'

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

function titleCell(value, span) {
  return {
    value,
    columnSpan: span,
    fontWeight: 'bold',
    fontSize: 16,
    color: BRAND,
    height: 26,
  }
}

function metaCell(value, span) {
  return { value, columnSpan: span, fontSize: 10.5, color: MUTED }
}

function spacerCell(span) {
  return { value: '', columnSpan: span, height: 8 }
}

function sectionCell(value, span) {
  return {
    value,
    columnSpan: span,
    fontWeight: 'bold',
    fontSize: 12,
    color: GREEN,
    backgroundColor: HEADER_BG,
    height: 22,
  }
}

function headerCell(value, align = 'left') {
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
 *     { type: 'table', title?, header: [labels], rows: [[cell, ...], ...] },
 *   ]
 */
export async function downloadReport(fileName, options) {
  const { title, subtitle, columns, sections } = options
  const span = Math.max(1, columns.length)
  const rows = []

  rows.push([titleCell(title, span)])
  if (subtitle) {
    rows.push([metaCell(subtitle, span)])
  }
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
  rows.push([spacerCell(span)])

  sections.forEach((section) => {
    if (section.type === 'kpi') {
      rows.push([sectionCell('KPI', span)])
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
        rows.push([sectionCell(section.title, span)])
      }
      rows.push(
        section.header.map((label) => headerCell(label)),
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
