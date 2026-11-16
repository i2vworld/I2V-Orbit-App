/**
 * Browser-side Excel export using write-excel-file (SheetML/xlsx).
 * Sheet data is an array of rows; each row is an array of cells
 * (string | number | boolean | Date | null).
 */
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
