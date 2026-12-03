/** Activities workspace date presets and formatting helpers. */

export const DATE_PRESETS = [
  { key: 'today', label: 'Today' },
  { key: 'yesterday', label: 'Yesterday' },
  { key: 'last7', label: 'Last 7d' },
  { key: 'mtd', label: 'MTD' },
  { key: 'ytd', label: 'YTD' },
  { key: 'custom', label: 'Custom' },
]

export function formatIsoDay(date) {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

/**
 * Resolves a preset to an inclusive { startDate, endDate } ISO pair using the
 * browser's local calendar date. `latestDate` is retained for call-site
 * compatibility but is only a data-coverage value, not today's date.
 */
export function resolveRange(preset, _latestDate, customFrom, customTo) {
  const base = new Date()

  switch (preset) {
    case 'today': {
      const day = formatIsoDay(base)
      return { startDate: day, endDate: day }
    }
    case 'yesterday': {
      const day = formatIsoDay(
        new Date(base.getFullYear(), base.getMonth(), base.getDate() - 1),
      )
      return { startDate: day, endDate: day }
    }
    case 'last7': {
      const from = formatIsoDay(
        new Date(base.getFullYear(), base.getMonth(), base.getDate() - 6),
      )
      return { startDate: from, endDate: formatIsoDay(base) }
    }
    case 'mtd': {
      const from = formatIsoDay(new Date(base.getFullYear(), base.getMonth(), 1))
      return { startDate: from, endDate: formatIsoDay(base) }
    }
    case 'ytd': {
      const from = formatIsoDay(new Date(base.getFullYear(), 0, 1))
      return { startDate: from, endDate: formatIsoDay(base) }
    }
    case 'custom':
      return { startDate: customFrom || undefined, endDate: customTo || undefined }
    default: {
      const day = formatIsoDay(base)
      return { startDate: day, endDate: day }
    }
  }
}

/**
 * Parses the stored ISO text (``2026-09-29T04:11:35.157+0000``). The offset
 * is normalised because the legacy export omits the colon in ``+0000``.
 */
export function parseActivityDate(text) {
  if (!text) return null
  const normalised = String(text).trim().replace(/([+-]\d{2})(\d{2})$/, '$1:$2')
  const parsed = new Date(normalised)
  return Number.isNaN(parsed.getTime()) ? null : parsed
}

const inrFormatter = new Intl.NumberFormat('en-US')

export function formatInr(value) {
  return `₹${inrFormatter.format(Math.round(Number(value) || 0))}`
}

export function formatLakh(value) {
  const number = Number(value) || 0
  if (number >= 100000) {
    const lakhs = number / 100000
    return `${Number.isInteger(lakhs) ? lakhs : lakhs.toFixed(1)}L`
  }
  if (number >= 1000) return `${(number / 1000).toFixed(number >= 10000 ? 0 : 1)}K`
  return String(Math.round(number))
}

export function formatFeedDate(date) {
  return new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'short' }).format(date)
}

export function formatFeedTime(date) {
  return new Intl.DateTimeFormat('en-US', {
    hour: 'numeric',
    minute: '2-digit',
    hour12: true,
  }).format(date)
}

export function formatFullDate(date) {
  return new Intl.DateTimeFormat('en-GB', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
  }).format(date)
}

export function formatMonthKey(monthKey) {
  if (!monthKey || monthKey === 'unknown') return 'Unknown'
  const [year, month] = monthKey.split('-').map(Number)
  if (!year || !month) return monthKey
  const date = new Date(Date.UTC(year, month - 1, 1))
  const label = new Intl.DateTimeFormat('en-US', {
    month: 'short',
    year: '2-digit',
    timeZone: 'UTC',
  }).format(date)
  // "Nov 26" → "Nov '26"
  return label.replace(/(\d{2})$/, "'$1")
}
