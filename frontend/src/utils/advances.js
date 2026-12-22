export const ADVANCE_STATUS_LABELS = {
  Draft: 'Draft',
  PendingApproval: 'Pending approval',
  SentBack: 'Sent back',
  Rejected: 'Rejected',
  Approved: 'Approved',
  PartlyDisbursed: 'Partly disbursed',
  Disbursed: 'Disbursed',
  SettlementSubmitted: 'Settlement submitted',
  Closed: 'Closed',
}

export const ADVANCE_STATUS_OPTIONS = Object.entries(ADVANCE_STATUS_LABELS).map(
  ([value, label]) => ({ value, label }),
)

export const PAYMENT_MODE_OPTIONS = [
  { value: 'BankTransfer', label: 'Bank transfer' },
  { value: 'UPI', label: 'UPI' },
  { value: 'Cash', label: 'Cash' },
  { value: 'Cheque', label: 'Cheque' },
  { value: 'Card', label: 'Card' },
  { value: 'Other', label: 'Other' },
]

export const MAX_ADVANCE_FILE_BYTES = 5 * 1024 * 1024
export const MAX_ADVANCE_FILES = 5
export const ADVANCE_FILE_ACCEPT = '.jpg,.jpeg,.png,.pdf,image/jpeg,image/png,application/pdf'

const ALLOWED_EXTENSIONS = ['.jpg', '.jpeg', '.png', '.pdf']
const ALLOWED_TYPES = ['image/jpeg', 'image/jpg', 'image/png', 'application/pdf']

export function advanceStatusLabel(status) {
  return ADVANCE_STATUS_LABELS[status] || status || 'Unknown'
}

export function advanceStatusClass(status) {
  switch (status) {
    case 'Draft':
      return 'is-draft'
    case 'PendingApproval':
      return 'is-pending'
    case 'SentBack':
      return 'is-sentback'
    case 'Rejected':
      return 'is-rejected'
    case 'Approved':
      return 'is-approved'
    case 'PartlyDisbursed':
      return 'is-partial'
    case 'Disbursed':
      return 'is-disbursed'
    case 'SettlementSubmitted':
      return 'is-settlement'
    case 'Closed':
      return 'is-closed'
    default:
      return 'is-draft'
  }
}

export function paymentModeLabel(mode) {
  const found = PAYMENT_MODE_OPTIONS.find((option) => option.value === mode)
  return found?.label || mode || '—'
}

export function formatAdvanceMoney(value) {
  if (value === null || value === undefined || value === '') return '—'
  const number = Number(value)
  if (!Number.isFinite(number)) return '—'
  const hasPaise = Math.abs(number % 1) > 0.0001
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    minimumFractionDigits: hasPaise ? 2 : 0,
    maximumFractionDigits: 2,
  }).format(number)
}

export function formatAdvanceDate(value) {
  if (!value) return '—'
  const date = new Date(String(value).length <= 10 ? `${value}T00:00:00` : value)
  if (Number.isNaN(date.getTime())) return String(value)
  return new Intl.DateTimeFormat('en-GB', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
  }).format(date)
}

export function formatAdvanceDateTime(value) {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  return new Intl.DateTimeFormat('en-GB', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  }).format(date)
}

export function advanceEventDateLabel(startDate, endDate) {
  if (!startDate && !endDate) return 'Dates not set'
  const start = formatAdvanceDate(startDate)
  const end = formatAdvanceDate(endDate)
  let days = ''
  if (startDate && endDate) {
    const startMs = new Date(`${startDate}T00:00:00Z`).getTime()
    const endMs = new Date(`${endDate}T00:00:00Z`).getTime()
    if (Number.isFinite(startMs) && Number.isFinite(endMs)) {
      const count = Math.round((endMs - startMs) / 86_400_000) + 1
      days = ` · ${count} day${count === 1 ? '' : 's'}`
    }
  }
  return startDate === endDate ? `${start}${days}` : `${start} – ${end}${days}`
}

export function validateAdvanceFiles(fileList, existingCount = 0) {
  const files = Array.from(fileList || [])
  if (!files.length) return null
  if (existingCount + files.length > MAX_ADVANCE_FILES) {
    return `You can attach up to ${MAX_ADVANCE_FILES} files.`
  }
  for (const file of files) {
    if (!file) continue
    const name = String(file.name || '').toLowerCase()
    const extensionOk = ALLOWED_EXTENSIONS.some((ext) => name.endsWith(ext))
    const typeOk = !file.type || ALLOWED_TYPES.includes(String(file.type).toLowerCase())
    if (!extensionOk && !typeOk) {
      return `"${file.name}" is not supported. Use JPG, PNG or PDF files.`
    }
    if (file.size > MAX_ADVANCE_FILE_BYTES) {
      return `"${file.name}" is larger than 5 MB.`
    }
    if (file.size === 0) {
      return `"${file.name}" is empty.`
    }
  }
  return null
}

export function fileSizeLabel(bytes) {
  const value = Number(bytes)
  if (!Number.isFinite(value) || value <= 0) return ''
  if (value < 1024) return `${value} B`
  if (value < 1024 * 1024) return `${Math.round(value / 1024)} KB`
  return `${(value / (1024 * 1024)).toFixed(1)} MB`
}

export function advanceStatusDescription(status) {
  switch (status) {
    case 'Draft':
      return 'Draft — not submitted yet'
    case 'PendingApproval':
      return 'Waiting for Project Manager or Operations Manager approval'
    case 'SentBack':
      return 'Sent back for changes'
    case 'Rejected':
      return 'Rejected'
    case 'Approved':
      return 'Approved — waiting for Finance to disburse'
    case 'PartlyDisbursed':
      return 'Partly disbursed — Finance is releasing the balance'
    case 'Disbursed':
      return 'Fully disbursed — record vendor bills and settle'
    case 'SettlementSubmitted':
      return 'Settlement submitted — waiting for Finance review'
    case 'Closed':
      return 'Closed'
    default:
      return ''
  }
}
