const numberFormatter = new Intl.NumberFormat('en-US')
const currencyFormatter = new Intl.NumberFormat('en-IN', {
  style: 'currency',
  currency: 'INR',
  maximumFractionDigits: 0,
})

export function formatNumber(value) {
  const number = Number(value)
  return Number.isFinite(number) ? numberFormatter.format(number) : '0'
}

/** Local calendar date in ISO form; avoids UTC changing the day near midnight. */
export function formatLocalIsoDate(date = new Date()) {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

export function formatCurrency(value) {
  const number = Number(value)
  return Number.isFinite(number) ? currencyFormatter.format(number) : '₹0'
}

/**
 * Compact Indian currency label: ₹25.8 Cr, ₹4.2 L, ₹18K.
 * Used where a chart or KPI has no room for the full amount.
 */
export function formatCurrencyCompact(value) {
  const number = Number(value)
  if (!Number.isFinite(number)) return '₹0'
  const absolute = Math.abs(number)
  if (absolute >= 10_000_000) {
    return `₹${trimDecimal(number / 10_000_000, absolute >= 100_000_000 ? 1 : 2)} Cr`
  }
  if (absolute >= 100_000) {
    return `₹${trimDecimal(number / 100_000, absolute >= 1_000_000 ? 1 : 2)} L`
  }
  if (absolute >= 1_000) {
    return `₹${trimDecimal(number / 1_000, absolute >= 10_000 ? 0 : 1)}K`
  }
  return formatCurrency(number)
}

function trimDecimal(value, digits) {
  return value.toFixed(digits).replace(/\.0+$/, '').replace(/(\.\d*?)0+$/, '$1')
}

export function formatPercent(value) {
  const number = Number(value)
  return Number.isFinite(number) ? `${number}%` : '0%'
}

export function formatDate(value, options = {}) {
  if (!value) return '—'
  const parsed = new Date(`${value}T00:00:00`)
  if (Number.isNaN(parsed.getTime())) return value
  return new Intl.DateTimeFormat('en-GB', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    ...options,
  }).format(parsed)
}

export function formatShortDate(value) {
  return formatDate(value, { year: undefined })
}

export function formatDdMmYyyy(value) {
  if (!value) return '—'
  const match = /^(\d{4})-(\d{2})-(\d{2})/.exec(String(value))
  if (match) return `${match[3]}-${match[2]}-${match[1]}`
  const parsed = new Date(`${value}T00:00:00`)
  if (Number.isNaN(parsed.getTime())) return value
  return new Intl.DateTimeFormat('en-GB', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  })
    .format(parsed)
    .replaceAll('/', '-')
}

export function formatDateRange(startDate, endDate) {
  if (!startDate || !endDate) return '—'
  if (startDate === endDate) return formatDate(startDate)
  return `${formatDate(startDate)} – ${formatDate(endDate)}`
}

function parseIsoDate(isoDate) {
  const [year, month, day] = isoDate.split('-').map(Number)
  return new Date(Date.UTC(year, month - 1, day))
}

export function addIsoDays(isoDate, amount) {
  if (!isoDate) return ''
  const date = parseIsoDate(isoDate)
  date.setUTCDate(date.getUTCDate() + amount)
  return date.toISOString().slice(0, 10)
}

export function startOfWeek(isoDate) {
  if (!isoDate) return ''
  const date = parseIsoDate(isoDate)
  const mondayOffset = (date.getUTCDay() + 6) % 7
  return addIsoDays(isoDate, -mondayOffset)
}

export function endOfWeek(isoDate) {
  return addIsoDays(startOfWeek(isoDate), 6)
}

export function formatMonth(monthKey) {
  if (!monthKey) return '—'
  const [year, month] = monthKey.split('-').map(Number)
  const date = new Date(Date.UTC(year, month - 1, 1))
  if (Number.isNaN(date.getTime())) return monthKey
  return new Intl.DateTimeFormat('en-GB', {
    month: 'long',
    year: 'numeric',
    timeZone: 'UTC',
  }).format(date)
}

export function addDays(isoDate, amount) {
  return addIsoDays(isoDate, amount)
}

export function pluralize(count, singular, plural = `${singular}s`) {
  return `${formatNumber(count)} ${Number(count) === 1 ? singular : plural}`
}

export function percentTone(percent) {
  if (percent >= 80) return 'good'
  if (percent >= 60) return 'warn'
  return 'bad'
}

export function initials(name) {
  if (!name) return '?'
  return name
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0])
    .join('')
    .toUpperCase()
}

export function avatarTone(value) {
  const text = String(value || '')
  let hash = 0
  for (let index = 0; index < text.length; index += 1) {
    hash = (hash + text.charCodeAt(index)) % 6
  }
  return hash
}

export function titleCase(value) {
  if (!value) return ''
  return value
    .toLowerCase()
    .replace(/\b\w/g, (character) => character.toUpperCase())
}
