import { downloadReport, intCell, textCell } from './exportExcel'

/** Standard structured export shared by Admin catalog tables. */
export async function exportCatalogReport({
  fileName,
  title,
  subtitle,
  header,
  rows,
  widths,
}) {
  const styledRows = rows.map((row) =>
    row.map((value) =>
      typeof value === 'number' ? intCell(value) : textCell(value),
    ),
  )
  await downloadReport(fileName, {
    title,
    subtitle,
    columns: widths,
    sections: [{ type: 'table', header, rows: styledRows }],
  })
}
