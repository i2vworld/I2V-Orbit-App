import { useMemo, useState } from 'react'
import {
  ArrowUpRight,
  CalendarDays,
  ChevronRight,
  Download,
  FileSpreadsheet,
  Receipt,
  RefreshCw,
  ShieldCheck,
  Sparkles,
  Wallet,
} from 'lucide-react'
import AnimatedNumber from '../components/AnimatedNumber'
import EmptyState from '../components/EmptyState'
import ErrorState from '../components/ErrorState'
import { expensesApi } from '../api/client'
import { useApiQuery } from '../hooks/useApiQuery'
import { downloadReport, downloadExpenseMis, amountCell, countCell, emptyCell, labelCell, shareCell } from '../utils/exportExcel'
import {
  avatarTone,
  formatCurrency,
  formatCurrencyCompact,
  formatDate,
  formatMonth,
  formatNumber,
  formatShortDate,
  initials,
} from '../utils/format'
import '../styles-expense.css'

const SEGMENT_COLORS = [
  'var(--i2v-red)',
  'var(--i2v-charcoal)',
  'var(--i2v-gray-500)',
  'var(--i2v-gray-400)',
  'var(--border-strong)',
  'var(--i2v-green)',
  'var(--i2v-red-hover)',
]

function share(value, total) {
  if (!total) return 0
  return Math.round((Number(value) / Number(total)) * 100)
}

/** 2026-08-01 -> 01-08-2026, matching the finance reference workbook. */
function periodLabel(value) {
  if (!value) return '—'
  const [year, month, day] = String(value).split('-')
  return year && month && day ? `${day}-${month}-${year}` : value
}

function shortDay(value) {
  if (!value) return ''
  const date = new Date(`${value}T00:00:00Z`)
  return new Intl.DateTimeFormat('en-GB', {
    day: '2-digit',
    month: 'short',
    timeZone: 'UTC',
  }).format(date)
}

function startOfIsoWeek(value) {
  const date = new Date(`${value}T00:00:00Z`)
  const offset = (date.getUTCDay() + 6) % 7
  date.setUTCDate(date.getUTCDate() - offset)
  return date.toISOString().slice(0, 10)
}

function aggregateWalletTrend(points = [], mode = 'day') {
  const buckets = new Map()
  for (const point of points) {
    const key = mode === 'month'
      ? point.date.slice(0, 7)
      : mode === 'week'
        ? startOfIsoWeek(point.date)
        : point.date
    const current = buckets.get(key) || {
      key,
      label: mode === 'month' ? monthLabel(key) : shortDay(key),
      pending: 0,
      approved: 0,
      rejected: 0,
      total: 0,
    }
    current.pending += point.pending || 0
    current.approved += point.approved || 0
    current.rejected += point.rejected || 0
    current.total += point.pending + point.approved + point.rejected
    buckets.set(key, current)
  }
  return [...buckets.values()]
}

function monthLabel(month) {
  if (!month) return '—'
  const [year, number] = month.split('-').map(Number)
  const date = new Date(Date.UTC(year, number - 1, 1))
  const label = new Intl.DateTimeFormat('en-GB', {
    month: 'short',
    timeZone: 'UTC',
  }).format(date)
  return number === 1 ? `${label} '${String(year).slice(2)}` : label
}

function niceCeil(value) {
  if (!Number.isFinite(value) || value <= 0) return 1
  const exponent = Math.floor(Math.log10(value))
  const fraction = value / 10 ** exponent
  const nice = fraction <= 1 ? 1 : fraction <= 2 ? 2 : fraction <= 5 ? 5 : 10
  return nice * 10 ** exponent
}

function PanelHead({ kicker, title, action }) {
  return (
    <div className="expense-panel-head">
      <div>
        <span className="expense-panel-kicker">{kicker}</span>
        <h2>{title}</h2>
      </div>
      {action}
    </div>
  )
}

function BarList({ items = [], total = 0, tone = 'green' }) {
  if (items.length === 0) {
    return <p className="expense-muted-note">No data in the selected period.</p>
  }
  return (
    <div className="expense-bar-list">
      {items.map((item, index) => {
        const percent = share(item.amount, total)
        return (
          <div className="expense-bar-row" key={`${item.label}-${index}`}>
            <div className="expense-bar-label">
              <span>{item.label}</span>
              <strong>{formatCurrency(item.amount)}</strong>
            </div>
            <div className={`expense-bar-track is-${tone}`}>
              <i style={{ width: `${Math.max(percent, item.amount > 0 ? 2 : 0)}%` }} />
            </div>
            <small>{percent}% · {formatNumber(item.count)} lines</small>
          </div>
        )
      })}
    </div>
  )
}

function walletAxis(maxValue, tickCount = 4) {
  const value = Math.max(Number(maxValue) || 0, 1)
  const rawStep = value / tickCount
  const magnitude = 10 ** Math.floor(Math.log10(rawStep))
  const normalized = rawStep / magnitude
  const niceStep = normalized <= 1 ? 1 : normalized <= 2 ? 2 : normalized <= 2.5 ? 2.5 : normalized <= 5 ? 5 : 10
  const step = niceStep * magnitude
  const max = Math.ceil(value / step) * step
  const ticks = []
  for (let tick = 0; tick <= max + step / 2; tick += step) ticks.push(tick)
  return { max, ticks }
}

function walletTickIndexes(count, maxTicks = 6) {
  if (count <= 0) return []
  if (count <= 8) return Array.from({ length: count }, (_, index) => index)
  return Array.from({ length: maxTicks }, (_, index) => Math.floor(((index + 0.5) * count) / maxTicks))
}

function walletBucketTitle(item, mode) {
  if (!item) return ''
  if (mode === 'month') return formatMonth(item.key)
  if (mode === 'week') return `Week of ${formatDate(item.key)}`
  return formatDate(item.key)
}

function walletPeakLabel(item, mode) {
  if (!item) return '—'
  if (mode === 'month') return formatMonth(item.key)
  if (mode === 'week') return `Week of ${formatShortDate(item.key)}`
  return formatDate(item.key, { year: undefined })
}

function WalletTrend({ points = [], mode, onModeChange, totalSpent, averagePerDay }) {
  const data = aggregateWalletTrend(points, mode)
  const peak = data.reduce((best, item) => (item.total > best.total ? item : best), data[0] || { total: 0, key: '', label: '—' })
  const axis = walletAxis(peak.total)
  const tickIndexes = walletTickIndexes(data.length)

  return (
    <>
      <div className="expense-chart-summary expense-wallet-summary">
        <span>
          <small>Total wallet spend</small>
          <strong>{formatCurrency(totalSpent)}</strong>
          <em>All wallet spends in this period</em>
        </span>
        <span>
          <small>Average / day</small>
          <strong>{formatCurrency(averagePerDay)}</strong>
          <em>Across the selected date range</em>
        </span>
        <span>
          <small>Peak {mode === 'day' ? 'day' : mode === 'week' ? 'week' : 'month'}</small>
          <strong>{formatCurrency(peak.total)}</strong>
          <em>{peak.total > 0 ? walletPeakLabel(peak, mode) : 'No spends recorded'}</em>
        </span>
      </div>
      <div className="expense-wallet-toolbar">
        <div className="expense-wallet-legend" aria-label="Wallet status legend">
          <span><i className="is-pending" /> Pending</span>
          <span><i className="is-approved" /> Approved</span>
          <span><i className="is-rejected" /> Rejected</span>
        </div>
        <div className="expense-toggle" role="group" aria-label="Wallet trend period">
          {['day', 'week', 'month'].map((value) => (
            <button
              key={value}
              type="button"
              className={mode === value ? 'is-active' : ''}
              aria-pressed={mode === value}
              onClick={() => onModeChange(value)}
            >
              {value === 'day' ? 'Day' : value === 'week' ? 'Week' : 'Month'}
            </button>
          ))}
        </div>
      </div>
      {data.length === 0 ? (
        <div className="expense-chart-empty expense-wallet-empty">No wallet spends in this period.</div>
      ) : (
        <>
          <div className="expense-wallet-chart-card">
            <div className="expense-wallet-chart">
              <div className="expense-wallet-yaxis" aria-hidden="true">
                {axis.ticks.map((tick) => (
                  <span
                    key={tick}
                    style={{ bottom: `${(tick / axis.max) * 100}%` }}
                  >
                    {formatCurrencyCompact(tick)}
                  </span>
                ))}
              </div>
              <div className="expense-wallet-plot">
                <div className="expense-wallet-grid" aria-hidden="true">
                  {axis.ticks.map((tick) => (
                    <i
                      key={tick}
                      className={tick === 0 ? 'is-base' : ''}
                      style={{ bottom: `${(tick / axis.max) * 100}%` }}
                    />
                  ))}
                </div>
                <div
                  className="expense-wallet-bars"
                  style={{ '--wallet-bar-count': data.length }}
                >
                  {data.map((item, index) => {
                    const heightPercent = item.total > 0 ? Math.max((item.total / axis.max) * 100, 1.25) : 0
                    const segmentHeight = (value) => (item.total > 0 ? `${(value / item.total) * 100}%` : '0%')
                    return (
                      <div
                        className={`expense-wallet-bar${data.length > 8 ? ' is-dense' : ''}${index === 0 ? ' is-first' : ''}${index === data.length - 1 ? ' is-last' : ''}`}
                        key={item.key}
                        role="img"
                        tabIndex={0}
                        style={{ '--wallet-bar-height': `${heightPercent}%` }}
                        aria-label={`${walletBucketTitle(item, mode)}: total ${formatCurrency(item.total)}, pending ${formatCurrency(item.pending)}, approved ${formatCurrency(item.approved)}, rejected ${formatCurrency(item.rejected)}`}
                      >
                        <div className="expense-wallet-bar-stack" style={{ height: `${heightPercent}%` }}>
                          {item.rejected > 0 && <span className="is-rejected" style={{ height: segmentHeight(item.rejected) }} />}
                          {item.approved > 0 && <span className="is-approved" style={{ height: segmentHeight(item.approved) }} />}
                          {item.pending > 0 && <span className="is-pending" style={{ height: segmentHeight(item.pending) }} />}
                        </div>
                        <div className="expense-wallet-tooltip" aria-hidden="true">
                          <div className="expense-wallet-tooltip-head">
                            <strong>{walletBucketTitle(item, mode)}</strong>
                            <span>{formatCurrency(item.total)}</span>
                          </div>
                          <div className="expense-wallet-tooltip-row">
                            <span><i className="is-pending" /> Pending</span>
                            <b>{formatCurrency(item.pending)}</b>
                          </div>
                          <div className="expense-wallet-tooltip-row">
                            <span><i className="is-approved" /> Approved</span>
                            <b>{formatCurrency(item.approved)}</b>
                          </div>
                          <div className="expense-wallet-tooltip-row">
                            <span><i className="is-rejected" /> Rejected</span>
                            <b>{formatCurrency(item.rejected)}</b>
                          </div>
                        </div>
                      </div>
                    )
                  })}
                </div>
              </div>
              <div className="expense-wallet-xaxis" aria-hidden="true">
                {tickIndexes.map((index) => (
                  <span
                    key={data[index].key}
                    style={{ left: `${((index + 0.5) / data.length) * 100}%` }}
                  >
                    {data[index].label}
                  </span>
                ))}
              </div>
            </div>
          </div>
          <div className="expense-chart-note expense-wallet-note">
            <span className="expense-trend-dot is-wallet" />
            Grouped by {mode === 'day' ? 'active day' : mode === 'week' ? 'week starting Monday' : 'month'} · Hover or focus a bar for the status breakdown.
          </div>
        </>
      )}
    </>
  )
}

function TrendChart({ points = [], mode = 'spend' }) {
  if (points.length === 0) {
    return <div className="expense-chart-empty">No monthly records in this range.</div>
  }

  const width = 760
  const height = 236
  const padding = { top: 18, right: 18, bottom: 38, left: 110 }
  const innerWidth = width - padding.left - padding.right
  const innerHeight = height - padding.top - padding.bottom
  const values = points.map((point) => (mode === 'spend' ? point.spend : point.claims))
  const axisMax = niceCeil(Math.max(...values, 0))
  const step = points.length > 1 ? innerWidth / (points.length - 1) : 0
  const x = (index) => padding.left + (points.length > 1 ? index * step : innerWidth / 2)
  const y = (value) => padding.top + innerHeight * (1 - value / axisMax)
  const line = points
    .map((point, index) => `${index === 0 ? 'M' : 'L'}${x(index)},${y(values[index])}`)
    .join(' ')
  const area = `${line} L${x(points.length - 1)},${height - padding.bottom} L${x(0)},${height - padding.bottom} Z`
  const stroke = mode === 'spend' ? 'var(--i2v-red)' : 'var(--i2v-charcoal)'
  const gradientId = `expense-trend-${mode}`
  const labelEvery = points.length > 9 ? Math.ceil(points.length / 6) : 1

  return (
    <div className="expense-chart">
      <svg
        viewBox={`0 0 ${width} ${height}`}
        role="img"
        aria-label={`${mode === 'spend' ? 'Tracked spend' : 'Claim value'} by month`}
      >
        <defs>
          <linearGradient id={gradientId} x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor={stroke} stopOpacity="0.24" />
            <stop offset="100%" stopColor={stroke} stopOpacity="0" />
          </linearGradient>
        </defs>
        {[0, 0.25, 0.5, 0.75, 1].map((fraction) => {
          const gridY = padding.top + innerHeight * (1 - fraction)
          return (
            <g key={fraction}>
              <line
                x1={padding.left}
                x2={width - padding.right}
                y1={gridY}
                y2={gridY}
                className="expense-chart-grid"
              />
              <text x={padding.left - 10} y={gridY + 4} className="expense-chart-axis" textAnchor="end">
                {formatCurrency(axisMax * fraction)}
              </text>
            </g>
          )
        })}
        <path d={area} fill={`url(#${gradientId})`} />
        <path
          d={line}
          className="expense-chart-line"
          pathLength="1"
          fill="none"
          stroke={stroke}
          strokeWidth="2.5"
          strokeLinecap="round"
          strokeLinejoin="round"
          vectorEffect="non-scaling-stroke"
        />
        {points.map((point, index) => (
          <g key={point.month}>
            <circle
              cx={x(index)}
              cy={y(values[index])}
              r="4"
              fill="var(--surface)"
              stroke={stroke}
              strokeWidth="2.5"
              vectorEffect="non-scaling-stroke"
            >
              <title>{`${monthLabel(point.month)} · ${formatCurrency(values[index])}`}</title>
            </circle>
            {(index % labelEvery === 0 || index === points.length - 1) && (
              <text
                x={x(index)}
                y={height - 12}
                className="expense-chart-axis"
                textAnchor="middle"
              >
                {monthLabel(point.month)}
              </text>
            )}
          </g>
        ))}
      </svg>
    </div>
  )
}

function Donut({ items = [], total = 0 }) {
  const visible = items.slice(0, 5)
  const otherAmount = items.slice(5).reduce((sum, item) => sum + item.amount, 0)
  const otherCount = items.slice(5).reduce((sum, item) => sum + item.count, 0)
  const slices = otherAmount > 0
    ? [...visible, { label: 'Other segments', amount: otherAmount, count: otherCount }]
    : visible

  let cursor = 0
  const stops = slices
    .map((item, index) => {
      const start = cursor
      const amount = total > 0 ? (item.amount / total) * 100 : 0
      cursor += amount
      return `${SEGMENT_COLORS[index % SEGMENT_COLORS.length]} ${start}% ${cursor}%`
    })
    .join(', ')

  if (total <= 0 || slices.length === 0) {
    return (
      <div className="expense-donut-wrap">
        <div className="expense-donut is-empty">
          <div className="expense-donut-hole">
            <strong>₹0</strong>
            <span>tracked</span>
          </div>
        </div>
        <p className="expense-muted-note">No segment split in this period.</p>
      </div>
    )
  }

  return (
    <div className="expense-donut-wrap">
      <div
        className="expense-donut"
        style={{ background: `conic-gradient(${stops})` }}
        role="img"
        aria-label="Tracked spend by segment"
      >
        <div className="expense-donut-hole">
          <strong>{formatCurrency(total)}</strong>
          <span>tracked</span>
        </div>
      </div>
      <ul className="expense-donut-legend">
        {slices.map((item, index) => (
          <li key={item.label}>
            <i style={{ background: SEGMENT_COLORS[index % SEGMENT_COLORS.length] }} />
            <span>{item.label}</span>
            <strong>{share(item.amount, total)}%</strong>
          </li>
        ))}
      </ul>
    </div>
  )
}

function StatusPill({ statusKey, children }) {
  return <span className={`expense-status is-${statusKey}`}>{children}</span>
}

function Avatar({ name, id }) {
  return (
    <span className={`expense-avatar tone-${avatarTone(id || name)}`}>
      {initials(name)}
    </span>
  )
}

function ExpenseSkeleton() {
  return (
    <div className="expense-loading">
      <div className="expense-kpi-grid">
        {[0, 1, 2, 3].map((key) => (
          <div className="expense-kpi is-skeleton" key={key}>
            <span className="skeleton skeleton-value" />
            <span className="skeleton skeleton-line" />
          </div>
        ))}
      </div>
      <div className="expense-grid">
        <div className="expense-panel expense-trend-panel is-skeleton">
          <span className="skeleton skeleton-title" />
          <span className="skeleton skeleton-block" />
        </div>
        <div className="expense-panel expense-approval-panel is-skeleton">
          <span className="skeleton skeleton-title" />
          <span className="skeleton skeleton-block" />
        </div>
        <div className="expense-panel is-skeleton">
          <span className="skeleton skeleton-title" />
          <span className="skeleton skeleton-block" />
        </div>
        <div className="expense-panel is-skeleton">
          <span className="skeleton skeleton-title" />
          <span className="skeleton skeleton-block" />
        </div>
      </div>
    </div>
  )
}

export default function ExpenseDashboard({ range, onNavigate, scopeMode = 'finance' }) {
  const personalWorkspace = scopeMode === 'personal'
  const teamWorkspace = scopeMode === 'team'
  const financeWorkspace = scopeMode === 'finance'
  const scopedWorkspace = !financeWorkspace
  const [trendMode, setTrendMode] = useState('spend')
  const [walletTrendMode, setWalletTrendMode] = useState('day')
  const [exporting, setExporting] = useState(false)
  const [misExporting, setMisExporting] = useState(false)
  const [misError, setMisError] = useState('')

  const query = useApiQuery(
    (signal) => expensesApi.dashboard(range, signal),
    [range.startDate, range.endDate],
  )
  const data = query.data
  const claims = data?.claims
  const spend = data?.spend
  const cashQuery = useApiQuery(
    (signal) => expensesApi.wallets(range, signal),
    [range.startDate, range.endDate],
  )
  const transactionQuery = useApiQuery(
    (signal) => expensesApi.transactions({ ...range, page: 0, size: 8 }, signal),
    [range.startDate, range.endDate],
  )
  const walletAnalyticsQuery = useApiQuery(
    (signal) => expensesApi.walletAnalytics(range, signal),
    [range.startDate, range.endDate],
  )
  const cash = cashQuery.data?.summary
  const allCashWallets = cashQuery.data?.wallets || []
  const cashOpening = allCashWallets.reduce((sum, wallet) => sum + wallet.openingBalance, 0)
  const cashDeposits = allCashWallets.reduce((sum, wallet) => sum + wallet.deposits, 0)
  const cashPulledBack = allCashWallets.reduce((sum, wallet) => sum + wallet.pulledBack, 0)
  const cashSpent = allCashWallets.reduce((sum, wallet) => sum + wallet.spent, 0)
  const dashboardCash = cashQuery.data
    ? {
        openingBalance: cashOpening,
        deposits: cashDeposits,
        pulledBack: cashPulledBack,
        spent: cashSpent,
        availableBalance: cashOpening + cashDeposits - cashPulledBack - cashSpent,
        advanceCount: cash.advanceCount,
        advancesIssued: cash.advancesIssued,
      }
    : null
  const walletAnalytics = walletAnalyticsQuery.data
  const walletMode = (walletAnalytics?.spendCount || 0) > 0
  const categoryItems = walletMode ? walletAnalytics.categories : data?.categories || []
  const activityItems = walletMode ? walletAnalytics.activities : data?.activities || []
  const productItems = walletMode ? walletAnalytics.products : data?.products || []
  const cropItems = walletMode ? walletAnalytics.crops : data?.crops || []
  const segmentItems = walletMode ? walletAnalytics.segments : data?.segments || []
  const territoryItems = walletMode ? walletAnalytics.territories : data?.territories || []
  const activityTerritoryColumns = walletMode
    ? walletAnalytics.activityTerritoryColumns
    : data?.activityTerritoryColumns || []
  const activityTerritoryRows = walletMode
    ? walletAnalytics.activityByTerritory
    : data?.activityByTerritory || []
  const bucketTotal = walletMode ? walletAnalytics.totalSpent : spend?.total || 0
  const walletDayCount = Math.max(
    1,
    Math.round(
      (new Date(`${range.endDate}T00:00:00Z`) - new Date(`${range.startDate}T00:00:00Z`)) / 86_400_000,
    ) + 1,
  )
  const walletAveragePerDay = walletMode ? walletAnalytics.totalSpent / walletDayCount : 0
  const walletStatuses = walletAnalytics?.statuses || []
  const walletPending = walletStatuses.find((item) => item.key === '0') || { count: 0, amount: 0 }
  const walletApproved = walletStatuses.find((item) => item.key === '2') || { count: 0, amount: 0 }
  const walletRejected = walletStatuses.find((item) => item.key === '3') || { count: 0, amount: 0 }
  const walletStatusTotal = walletStatuses.reduce((sum, item) => sum + item.amount, 0)
  const walletPendingShare = share(walletPending.amount, walletStatusTotal)
  const walletApprovedShare = share(walletApproved.amount, walletStatusTotal)
  const walletRejectedShare = share(walletRejected.amount, walletStatusTotal)
  const recentTransactions = transactionQuery.data?.content || []
  const activeSpenders = (cashQuery.data?.wallets || []).filter((wallet) => wallet.spendCount > 0).length
  const spendCount = (cashQuery.data?.wallets || []).reduce((count, wallet) => count + wallet.spendCount, 0)
  const averageSpend = spendCount > 0 ? (dashboardCash?.spent || 0) / spendCount : 0
  const averageSpender = activeSpenders > 0 ? (dashboardCash?.spent || 0) / activeSpenders : 0
  const employeeSpends = useMemo(
    () => [...(cashQuery.data?.wallets || [])]
      .sort((first, second) => second.spent - first.spent)
      .slice(0, 8),
    [cashQuery.data],
  )
  const attentionStatuses = (data?.statuses || [])
    .filter((status) => ['pending_submission', 'submitted', 'ops', 'rejected'].includes(status.key))
    .filter((status) => status.count > 0)

  const coverageLabel = useMemo(() => {
    if (!data) return 'Reading expense ledgers from Azure SQL…'
    if (!financeWorkspace) {
      const parts = []
      if (data.earliestClaimDate && data.latestClaimDate) {
        parts.push(`Claims ${formatDate(data.earliestClaimDate)} – ${formatDate(data.latestClaimDate)}`)
      }
      parts.push(personalWorkspace ? 'Scoped to your employee account' : 'Scoped to your team')
      return parts.join(' · ')
    }
    const parts = []
    if (data.earliestSpendDate && data.latestSpendDate) {
      parts.push(`Tracked spend ${formatDate(data.earliestSpendDate)} – ${formatDate(data.latestSpendDate)}`)
    }
    if (data.earliestClaimDate && data.latestClaimDate) {
      parts.push(`Claims ${formatDate(data.earliestClaimDate)} – ${formatDate(data.latestClaimDate)}`)
    }
    return parts.length > 0 ? parts.join(' · ') : 'No dated expense records found.'
  }, [data, financeWorkspace, personalWorkspace])

  // Non-finance scopes do not receive company-wide dbo.ExpenseTracker rows;
  // when no personal/team wallet spend exists, chart their claims instead.
  const effectiveTrendMode = scopedWorkspace ? 'claims' : trendMode
  const trendPoints = data?.monthlyTrend || []
  const trendValues = trendPoints.map((point) => (effectiveTrendMode === 'spend' ? point.spend : point.claims))
  const trendTotal = trendValues.reduce((sum, value) => sum + value, 0)
  const trendAverage = trendPoints.length > 0 ? trendTotal / trendPoints.length : 0
  const peakIndex = trendValues.length > 0 ? trendValues.indexOf(Math.max(...trendValues)) : -1
  const peak = peakIndex >= 0 ? trendPoints[peakIndex] : null

  const pendingShare = share(claims?.pending, claims?.total)
  const approvedShare = share(claims?.approved, claims?.total)
  const rejectedShare = share(claims?.rejected, claims?.total)
  const fundsBase = (dashboardCash?.openingBalance || 0) + (dashboardCash?.deposits || 0)
  const fundsUsedPercent = fundsBase > 0 ? (dashboardCash.spent / fundsBase) * 100 : 0

  const handleExport = async () => {
    if (!data || exporting) return
    setExporting(true)
    try {
      const statuses = data.statuses || []
      const categories = categoryItems

      const allOpening = allCashWallets.reduce((sum, wallet) => sum + wallet.openingBalance, 0)
      const allDeposits = allCashWallets.reduce((sum, wallet) => sum + wallet.deposits, 0)
      const allPulledBack = allCashWallets.reduce((sum, wallet) => sum + wallet.pulledBack, 0)
      const allSpent = allCashWallets.reduce((sum, wallet) => sum + wallet.spent, 0)
      const allClosing = allCashWallets.reduce((sum, wallet) => sum + wallet.closingBalance, 0)
      const allSpendCount = allCashWallets.reduce((sum, wallet) => sum + wallet.spendCount, 0)

      const walletTotal = walletPending.amount + walletApproved.amount + walletRejected.amount
      const claimTotal = claims?.total || 0
      const pendingSubmission = statuses.find((status) => status.key === 'pending_submission')
        || { count: 0, amount: 0 }
      const overdrawnWallets = allCashWallets.filter((wallet) => wallet.closingBalance < 0)
      const overdrawnAmount = overdrawnWallets.reduce(
        (sum, wallet) => sum + Math.abs(wallet.closingBalance),
        0,
      )

      const measure = (label, amount, count = null, shareValue = null) => [
        labelCell(label),
        amount === null || amount === undefined ? emptyCell() : amountCell(amount),
        count === null ? emptyCell() : countCell(count),
        shareValue === null ? emptyCell() : shareCell(shareValue),
      ]

      const approvalRows = walletMode
        ? [
            measure(
              'Finance approved',
              walletApproved.amount,
              walletApproved.count,
              walletTotal ? walletApproved.amount / walletTotal : 0,
            ),
            measure(
              'Pending',
              walletPending.amount,
              walletPending.count,
              walletTotal ? walletPending.amount / walletTotal : 0,
            ),
            measure(
              'Rejected',
              walletRejected.amount,
              walletRejected.count,
              walletTotal ? walletRejected.amount / walletTotal : 0,
            ),
            ...(walletAnalytics?.pendingCategories || []).map((item) => measure(
              `Pending - ${item.label}`,
              item.amount,
              item.count,
              walletPending.amount ? item.amount / walletPending.amount : 0,
            )),
          ]
        : [
            measure(
              'Finance approved',
              claims.approved,
              claims.approvedCount,
              claimTotal ? claims.approved / claimTotal : 0,
            ),
            measure(
              'Pending',
              claims.pending,
              claims.pendingCount,
              claimTotal ? claims.pending / claimTotal : 0,
            ),
            measure(
              'Rejected',
              claims.rejected,
              claims.rejectedCount,
              claimTotal ? claims.rejected / claimTotal : 0,
            ),
            ...statuses
              .filter((status) => ['pending_submission', 'submitted', 'ops'].includes(status.key))
              .map((status) => measure(
                `Pending - ${status.label}`,
                status.amount,
                status.count,
                claims.pending ? status.amount / claims.pending : 0,
              )),
          ]

      const walletTrendRows = (walletAnalytics?.trend || [])
        .map((point) => ({
          date: point.date,
          amount: (point.pending || 0) + (point.approved || 0) + (point.rejected || 0),
          count: point.count || 0,
        }))
        .filter((point) => point.amount !== 0 || point.count !== 0)

      await downloadReport(
        `expense-dashboard-${data.startDate}-to-${data.endDate}.xlsx`,
        {
          title: scopedWorkspace ? (personalWorkspace ? 'My Expense Snapshot' : 'Team Expense Snapshot') : 'Expense Dashboard',
          subtitle: `Period: ${periodLabel(data.startDate)} to ${periodLabel(data.endDate)}`
            + ` · ${allCashWallets.length} ${scopedWorkspace ? `wallet${allCashWallets.length === 1 ? '' : 's'}` : 'supervisor wallets'} · ${allSpendCount} spends`,
          columns: [42, 20, 10, 10],
          variant: 'banded',
          showGenerated: false,
          sections: [
            {
              type: 'table',
              title: 'Cash position',
              header: ['Measure', 'Amount', 'Count', 'Share'],
              rows: [
                measure('Opening balance', allOpening),
                measure('Money received (deposits)', allDeposits),
                measure('Pulled back', allPulledBack),
                measure('Total spent', allSpent, allSpendCount),
                measure('Available balance (closing)', allClosing, allCashWallets.length),
              ],
            },
            {
              type: 'table',
              title: 'Approval status',
              header: ['Measure', 'Amount', 'Count', 'Share'],
              rows: approvalRows,
            },
            {
              type: 'table',
              title: 'Needs attention',
              header: ['Measure', 'Amount', 'Count', 'Share'],
              rows: [
                measure('Wallets overdrawn (Critical)', overdrawnAmount, overdrawnWallets.length),
                measure(
                  'Pending over 7 days (Warning)',
                  walletMode ? walletPending.amount : claims.pending,
                  walletMode ? walletPending.count : claims.pendingCount,
                ),
                measure('Not yet submitted (Warning)', pendingSubmission.amount, pendingSubmission.count),
                measure(
                  'Rejected spends (Warning)',
                  walletMode ? walletRejected.amount : claims.rejected,
                  walletMode ? walletRejected.count : claims.rejectedCount,
                ),
                measure(
                  'Not fully tagged to activities (Review)',
                  walletMode ? walletAnalytics?.untaggedAmount || 0 : 0,
                  walletMode ? walletAnalytics?.untaggedCount || 0 : 0,
                ),
                measure(
                  'No receipt attached (Review)',
                  walletMode ? walletAnalytics?.noReceiptAmount || 0 : 0,
                  walletMode ? walletAnalytics?.noReceiptCount || 0 : 0,
                ),
              ],
            },
            {
              type: 'table',
              title: 'At a glance',
              header: ['Measure', 'Amount', 'Count', 'Share'],
              rows: [
                measure(scopedWorkspace ? 'Wallet accounts' : 'Supervisor wallets', null, allCashWallets.length),
                measure('Active spenders', null, activeSpenders),
                measure('Total spends', allSpent, allSpendCount),
                measure('Average / spend', averageSpend),
                measure('Average / spender', averageSpender),
              ],
            },
            ...(walletTrendRows.length > 0
              ? [{
                  type: 'table',
                  title: 'Spend trend (daily)',
                  header: ['Measure', 'Amount', 'Count', 'Share'],
                  rows: walletTrendRows.map((point) => measure(
                    formatDate(point.date),
                    point.amount,
                    point.count,
                    allSpent ? point.amount / allSpent : 0,
                  )),
                }]
              : []),
            {
              type: 'table',
              title: walletMode ? 'Wallet spend by category' : 'Tracked spend by category',
              header: ['Measure', 'Amount', 'Count', 'Share'],
              rows: categories.map((category) => [
                labelCell(category.label),
                amountCell(category.amount),
                countCell(category.count),
                shareCell(bucketTotal ? category.amount / bucketTotal : 0),
              ]),
            },
          ],
        },
      )
    } finally {
      setExporting(false)
    }
  }

  const handleMisExport = async () => {
    if (misExporting) return
    setMisExporting(true)
    setMisError('')
    try {
      const rows = await expensesApi.mis(range)
      await downloadExpenseMis({
        rows,
        startDate: range.startDate,
        endDate: range.endDate,
      })
    } catch (error) {
      setMisError(error?.message || 'The MIS report could not be generated.')
    } finally {
      setMisExporting(false)
    }
  }

  const isEmpty = Boolean(
    data &&
    claims?.count === 0 &&
    spend?.rows === 0 &&
    (!scopedWorkspace || (
      (walletAnalytics?.spendCount || 0) === 0 &&
      (cashQuery.data?.wallets?.length || 0) === 0
    )),
  )

  return (
    <div className="expense-page">
      <header className="expense-head">
        <div className="expense-head-copy">
          <span className="expense-kicker">
            <Receipt size={14} />
            {financeWorkspace ? 'Finance workspace' : teamWorkspace ? 'Team workspace' : 'My workspace'}
          </span>
          <h1>{financeWorkspace ? 'Expense pulse' : teamWorkspace ? 'Team expense pulse' : 'My expenses'}</h1>
          <p>
            {financeWorkspace
              ? 'Tracked field spend, reimbursement claims and the approvals still moving through the pipeline.'
              : teamWorkspace
                ? 'Reimbursement claims and wallet card spend for your team, with the approvals still in progress.'
                : 'Your reimbursement claims and wallet card spend, with the approvals still in progress.'}
          </p>
          <div className="expense-coverage">
            <span className="expense-live-dot" />
            {coverageLabel}
          </div>
        </div>
        <div className="expense-head-actions">
          <button
            type="button"
            className="expense-icon-button"
            onClick={query.reload}
            aria-label="Refresh expense dashboard"
            title="Refresh"
          >
            <RefreshCw size={17} className={query.loading ? 'is-spinning' : ''} />
          </button>
          <button
            type="button"
            className="expense-export-button"
            onClick={handleExport}
            disabled={!data || !cashQuery.data || !walletAnalyticsQuery.data || exporting}
          >
            <Download size={16} />
            {exporting ? 'Preparing…' : 'Export snapshot'}
          </button>
          {financeWorkspace && (
            <button
              type="button"
              className="expense-export-button expense-mis-button"
              onClick={handleMisExport}
              disabled={misExporting}
              aria-busy={misExporting}
              title="Download the selected period's MIS report"
            >
              <FileSpreadsheet size={16} />
              {misExporting ? 'Preparing MIS...' : 'Download MIS'}
            </button>
          )}
        </div>
      </header>

      {misError ? (
        <p className="expense-mis-error" role="alert">{misError}</p>
      ) : null}

      {query.error ? (
        <ErrorState
          error={query.error}
          onRetry={query.reload}
          title="Unable to load the expense dashboard"
        />
      ) : !data ? (
        <ExpenseSkeleton />
      ) : (
        <>
          {isEmpty && (
            <div className="expense-period-empty-note">
              <CalendarDays size={15} />
              No expense records match this period. The filter is active; source records currently end in September 2026.
            </div>
          )}
      <section className="expense-kpi-grid" aria-label="Expense summary">
            <article className="expense-kpi is-dark">
              <span className="expense-kpi-icon"><Wallet size={18} /></span>
              <span className="expense-kpi-label">{walletMode || scopedWorkspace ? 'Wallet card spend' : 'Tracked field spend'}</span>
              <strong><AnimatedNumber value={bucketTotal} format={formatCurrency} duration={720} /></strong>
              <span className="expense-kpi-note">
                {walletMode
                  ? `${formatNumber(walletAnalytics.spendCount)} card spends · ${formatNumber(walletAnalytics.activeSpenders)} ${walletAnalytics.activeSpenders === 1 ? 'spender' : 'spenders'}`
                  : scopedWorkspace
                    ? 'No card spends in this period'
                    : `${formatNumber(spend.rows)} lines · ${formatNumber(spend.categories)} categories`}
              </span>
              <span className="expense-kpi-foot">{formatCurrency(bucketTotal)}</span>
            </article>

            <article className="expense-kpi">
              <span className="expense-kpi-icon is-green"><Receipt size={18} /></span>
              <span className="expense-kpi-label">Reimbursement claims</span>
              <strong><AnimatedNumber value={claims.total} format={formatCurrency} duration={720} /></strong>
              <span className="expense-kpi-note">
                {formatNumber(claims.count)} claims · {formatNumber(claims.activeSpenders)} {claims.activeSpenders === 1 ? 'spender' : 'spenders'}
              </span>
              <span className="expense-kpi-foot">Average {formatCurrency(claims.average)}</span>
            </article>

            <article className="expense-kpi is-amber">
              <span className="expense-kpi-icon is-amber"><ArrowUpRight size={18} /></span>
              <span className="expense-kpi-label">Awaiting approval</span>
              <strong><AnimatedNumber value={claims.pending} format={formatCurrency} duration={720} /></strong>
              <span className="expense-kpi-note">
                {formatNumber(claims.pendingCount)} claims · {pendingShare}% of claimed value
              </span>
              <span className="expense-kpi-foot">Pending submission, submitted or with ops</span>
            </article>

            <article className="expense-kpi is-green">
              <span className="expense-kpi-icon is-green"><ShieldCheck size={18} /></span>
              <span className="expense-kpi-label">Finance approved</span>
              <strong><AnimatedNumber value={claims.approved} format={formatCurrency} duration={720} /></strong>
              <span className="expense-kpi-note">
                {formatNumber(claims.approvedCount)} claims · {approvedShare}% of claimed value
              </span>
              <span className="expense-kpi-foot">
                Rejected {formatCurrency(claims.rejected)} · {rejectedShare}%
              </span>
            </article>
        </section>

          <section className="expense-panel expense-cash-position-panel">
            <PanelHead
              kicker="Cash position"
              title="Wallet balance for the selected period"
              action={<span className="expense-pill">{personalWorkspace ? 'Your wallet for the period' : teamWorkspace ? 'Across team wallets for the period' : 'Across all supervisor wallets for the period'}</span>}
            />
            {cashQuery.error ? (
              <p className="expense-muted-note">Wallet cash position is currently unavailable.</p>
            ) : !cash ? (
              <div className="expense-cash-loading"><span className="expense-ops-spinner" /> Reading wallet transfers…</div>
            ) : (
              <div className="expense-cash-equation">
                <div><span>Opening balance</span><strong>{formatCurrency(dashboardCash.openingBalance)}</strong><small>Carried forward</small></div>
                <i>+</i>
                <div><span>Money received</span><strong>{formatCurrency(dashboardCash.deposits)}</strong><small>Deposits into wallets</small></div>
                <i>−</i>
                <div><span>Pulled back</span><strong>{formatCurrency(dashboardCash.pulledBack)}</strong><small>Returned to the company</small></div>
                <i>−</i>
                <div><span>Total spent</span><strong>{formatCurrency(dashboardCash.spent)}</strong><small>{formatNumber(spendCount)} spends</small></div>
                <i>=</i>
                <div className="is-available"><span>Available balance</span><strong>{formatCurrency(dashboardCash.availableBalance)}</strong><small>{personalWorkspace ? 'Available wallet balance' : teamWorkspace ? 'Cash with team now' : 'Cash with supervisors now'}</small></div>
              </div>
            )}
            {cash && (
              <div className="expense-funds-used">
                <div><span>Funds used</span><strong>{fundsUsedPercent.toFixed(1)}%</strong></div>
                <div className="expense-funds-track"><i style={{ width: `${Math.min(fundsUsedPercent, 100)}%` }} /></div>
                <small>{formatCurrency(dashboardCash.spent)} of {formatCurrency(fundsBase)} available</small>
              </div>
            )}
            {cash && (
              <div className="expense-cash-footnote">
                {personalWorkspace
                  ? 'Your wallet activity is matched to your employee ID; unmapped accounts are excluded.'
                  : teamWorkspace
                    ? 'Wallet activity is limited to your team and known employee roles; unmapped accounts are excluded.'
                    : 'Only wallets linked to a known employee role are included; unmapped accounts are excluded.'}{' '}
                Opening balance is reconstructed from available wallet history and may differ from the source wallet snapshot.
                Cash advances are tracked separately: {formatNumber(dashboardCash.advanceCount)} issued · {formatCurrency(dashboardCash.advancesIssued)}.
              </div>
            )}
          </section>

          {cash && (
            <section className="expense-panel expense-glance-panel">
              <PanelHead
                kicker="At a glance"
                title="Wallet activity in this period"
                action={<span className="expense-pill">{formatDate(data.startDate)} – {formatDate(data.endDate)}</span>}
              />
              <div className="expense-glance-grid">
                <div><span>Active wallet users</span><strong>{formatNumber(activeSpenders)}</strong></div>
                <div><span>Active spenders</span><strong>{formatNumber(activeSpenders)}</strong></div>
                <div><span>Card spends</span><strong>{formatNumber(spendCount)}</strong></div>
                <div><span>Average / spend</span><strong>{formatCurrency(averageSpend)}</strong></div>
                <div><span>Average / spender</span><strong>{formatCurrency(averageSpender)}</strong></div>
              </div>
            </section>
          )}

          {isEmpty && (
            <div className="expense-period-empty-note">
              <CalendarDays size={15} /> No expense records match this period. The filter is active; source records currently end in September 2026.
            </div>
          )}

          <div className="expense-grid">
            <section className="expense-panel expense-trend-panel">
              <PanelHead
                kicker={walletMode ? 'Wallet activity' : 'Momentum'}
                title={walletMode ? 'Wallet spend trend' : effectiveTrendMode === 'spend' ? 'Tracked spend rhythm' : 'Claim value rhythm'}
                action={walletMode || scopedWorkspace ? undefined : (
                  <div className="expense-toggle" role="group" aria-label="Trend series">
                    <button
                      type="button"
                      className={trendMode === 'spend' ? 'is-active' : ''}
                      onClick={() => setTrendMode('spend')}
                    >
                      Spend
                    </button>
                    <button
                      type="button"
                      className={trendMode === 'claims' ? 'is-active' : ''}
                      onClick={() => setTrendMode('claims')}
                    >
                      Claims
                    </button>
                  </div>
                )}
              />
              {walletMode ? (
                <WalletTrend
                  points={walletAnalytics.trend}
                  mode={walletTrendMode}
                  onModeChange={setWalletTrendMode}
                  totalSpent={walletAnalytics.totalSpent}
                  averagePerDay={walletAveragePerDay}
                />
              ) : (
                <>
                  <div className="expense-chart-summary">
                    <span>
                      <small>{effectiveTrendMode === 'spend' ? 'Tracked' : 'Claimed'}</small>
                      <strong>{formatCurrency(trendTotal)}</strong>
                    </span>
                    <span>
                      <small>Monthly average</small>
                      <strong>{formatCurrency(trendAverage)}</strong>
                    </span>
                    <span>
                      <small>Peak month</small>
                      <strong>{peak ? `${monthLabel(peak.month)} · ${formatCurrency(trendValues[peakIndex])}` : '—'}</strong>
                    </span>
                  </div>
                  <TrendChart points={trendPoints} mode={effectiveTrendMode} />
                  <div className="expense-chart-note">
                    <span className={`expense-trend-dot is-${effectiveTrendMode}`} />
                    {effectiveTrendMode === 'spend'
                      ? 'Tracked spend from dbo.ExpenseTracker, grouped by IST month.'
                      : personalWorkspace
                        ? 'Your reimbursement claims from dbo.Expense, grouped by IST month.'
                        : teamWorkspace
                          ? 'Team reimbursement claims from dbo.Expense, grouped by IST month.'
                          : 'Claim value from dbo.Expense, grouped by IST month.'}
                  </div>
                </>
              )}
            </section>

            <section className="expense-panel expense-approval-panel">
              <PanelHead
                kicker={walletMode ? 'Wallet spends' : 'Claims'}
                title={walletMode ? 'Approval status' : 'Claim approval status'}
                action={<span className="expense-pill">{formatNumber(walletMode ? walletAnalytics.spendCount : claims.count)} {walletMode ? 'spends' : 'claims'}</span>}
              />
              {walletMode ? (
                <>
                  <div className="expense-stackbar" aria-label="Wallet status value split">
                    <span className="is-pending" style={{ width: `${walletPendingShare}%` }} title={`Pending ${formatCurrency(walletPending.amount)}`} />
                    <span className="is-approved" style={{ width: `${walletApprovedShare}%` }} title={`Approved ${formatCurrency(walletApproved.amount)}`} />
                    <span className="is-rejected" style={{ width: `${walletRejectedShare}%` }} title={`Rejected ${formatCurrency(walletRejected.amount)}`} />
                  </div>
                  <div className="expense-pipeline-list">
                    <div className="expense-pipeline-row">
                      <span className="expense-pipeline-label"><i className="is-pending" /> Pending</span>
                      <strong>{formatCurrency(walletPending.amount)}</strong>
                      <small>{formatNumber(walletPending.count)} spends</small>
                    </div>
                    <div className="expense-pipeline-row">
                      <span className="expense-pipeline-label"><i className="is-approved" /> Approved</span>
                      <strong>{formatCurrency(walletApproved.amount)}</strong>
                      <small>{formatNumber(walletApproved.count)} spends</small>
                    </div>
                    <div className="expense-pipeline-row">
                      <span className="expense-pipeline-label"><i className="is-rejected" /> Rejected</span>
                      <strong>{formatCurrency(walletRejected.amount)}</strong>
                      <small>{formatNumber(walletRejected.count)} spends</small>
                    </div>
                  </div>
                  <div className="expense-stage-list">
                    <span className="expense-stage-caption">Where pending money is waiting</span>
                    {(walletAnalytics.pendingCategories || []).map((item) => (
                      <div className="expense-stage-row" key={item.label}>
                        <span className="expense-stage-dot is-submitted" />
                        <span>{item.label}</span>
                        <strong>{formatNumber(item.count)}</strong>
                        <em>{formatCurrency(item.amount)}</em>
                      </div>
                    ))}
                  </div>
                  <p className="expense-chart-note">
                    Source: wallet split status. Approval categories use the available source status codes.
                  </p>
                </>
              ) : (
                <>
                  <div className="expense-stackbar" aria-label="Approval value split">
                    <span className="is-pending" style={{ width: `${pendingShare}%` }} title={`Pending ${formatCurrency(claims.pending)}`} />
                    <span className="is-approved" style={{ width: `${approvedShare}%` }} title={`Approved ${formatCurrency(claims.approved)}`} />
                    <span className="is-rejected" style={{ width: `${rejectedShare}%` }} title={`Rejected ${formatCurrency(claims.rejected)}`} />
                  </div>
                  <div className="expense-pipeline-list">
                    <div className="expense-pipeline-row">
                      <span className="expense-pipeline-label"><i className="is-pending" /> Pending</span>
                      <strong>{formatCurrency(claims.pending)}</strong>
                      <small>{formatNumber(claims.pendingCount)} claims</small>
                    </div>
                    <div className="expense-pipeline-row">
                      <span className="expense-pipeline-label"><i className="is-approved" /> Approved</span>
                      <strong>{formatCurrency(claims.approved)}</strong>
                      <small>{formatNumber(claims.approvedCount)} claims</small>
                    </div>
                    <div className="expense-pipeline-row">
                      <span className="expense-pipeline-label"><i className="is-rejected" /> Rejected</span>
                      <strong>{formatCurrency(claims.rejected)}</strong>
                      <small>{formatNumber(claims.rejectedCount)} claims</small>
                    </div>
                  </div>
                  <div className="expense-stage-list">
                    <span className="expense-stage-caption">By stage</span>
                    {data.statuses.map((status) => (
                      <div className="expense-stage-row" key={status.key}>
                        <span className={`expense-stage-dot is-${status.key}`} />
                        <span>{status.label}</span>
                        <strong>{formatNumber(status.count)}</strong>
                        <em>{formatCurrency(status.amount)}</em>
                      </div>
                    ))}
                  </div>
                  <p className="expense-chart-note">
                    Source: dbo.Expense reimbursement claims. Wallet approval status is not present in this export.
                  </p>
                </>
              )}
            </section>

            <section className="expense-panel expense-recent-panel">
              <PanelHead
                kicker="Wallet activity"
                title="Recent transactions"
                action={<button type="button" className="expense-inline-link" onClick={() => onNavigate?.('spend-approvals')}>View all</button>}
              />
              {transactionQuery.error ? (
                <p className="expense-muted-note">Recent wallet transactions are currently unavailable.</p>
              ) : !transactionQuery.data ? (
                <div className="expense-cash-loading"><span className="expense-ops-spinner" /> Loading card spend…</div>
              ) : recentTransactions.length === 0 ? (
                <p className="expense-muted-note">No card transactions in this period.</p>
              ) : (
                <div className="expense-recent-list">
                  {recentTransactions.slice(0, 6).map((row) => (
                    <button type="button" key={row.id} onClick={() => onNavigate?.('spend-approvals')}>
                      <span className="expense-recent-icon"><Receipt size={14} /></span>
                      <span className="expense-recent-copy"><strong>{row.merchant}</strong><small>{row.employeeName} · {row.expenseType} · {formatDate(row.date)}</small></span>
                      <strong className="expense-recent-amount">{formatCurrency(row.amount)}</strong>
                    </button>
                  ))}
                </div>
              )}
            </section>

            <section className="expense-panel expense-attention-panel">
              <PanelHead
                kicker="Needs attention"
                title="Claims still in review"
                action={<button type="button" className="expense-inline-link" onClick={() => onNavigate?.('expense-review')}>Open claims</button>}
              />
              {attentionStatuses.length === 0 ? (
                <p className="expense-muted-note">No submitted, pending or rejected claims in this period.</p>
              ) : (
                <div className="expense-attention-list">
                  {attentionStatuses.map((status) => (
                    <div key={status.key} className={`expense-attention-row is-${status.key}`}>
                      <span className="expense-attention-dot" />
                      <div><strong>{status.label}</strong><small>{formatNumber(status.count)} claims</small></div>
                      <b>{formatCurrency(status.amount)}</b>
                      <ChevronRight size={14} />
                    </div>
                  ))}
                </div>
              )}
            </section>

            {(!scopedWorkspace || walletMode) && (
              <>
            <section className="expense-panel expense-category-panel">
              <PanelHead
                kicker="Category"
                title="Expense category"
                action={<span className="expense-pill">{formatNumber(categoryItems.length)} groups</span>}
              />
              <BarList items={categoryItems} total={bucketTotal} tone="green" />
            </section>

            <section className="expense-panel expense-activities-panel">
              <PanelHead kicker="Activity" title="Spend by activity / particular" />
              <BarList items={activityItems} total={bucketTotal} tone="amber" />
              <p className="expense-chart-note">
                {walletMode
                  ? 'Activity labels come from wallet transaction custom fields.'
                  : 'Activity labels use the source tracker’s Particular field.'}
              </p>
            </section>

            <section className="expense-panel expense-mix-panel">
              <PanelHead kicker="Portfolio" title={walletMode ? 'Squad mix' : 'Segment mix'} />
              <Donut items={segmentItems} total={bucketTotal} />
            </section>

            <section className="expense-panel expense-products-panel">
              <PanelHead kicker="Product" title="Product-linked spend" />
              <BarList items={productItems} total={bucketTotal} tone="green" />
              {!walletMode && <p className="expense-chart-note">ProductName is blank in the current expense tracker export.</p>}
            </section>

            <section className="expense-panel expense-crops-panel">
              <PanelHead kicker="Crop" title="Spend by crop" />
              <BarList items={cropItems} total={bucketTotal} tone="amber" />
            </section>

            <section className="expense-panel expense-territory-panel">
              <PanelHead
                kicker="Reach"
                title="Territory footprint"
                action={<span className="expense-pill">{formatNumber(territoryItems.length)} territories</span>}
              />
              <BarList items={territoryItems} total={bucketTotal} tone="amber" />
            </section>

            <section className="expense-panel expense-activity-territory-panel">
              <PanelHead
                kicker="Cross-tab analysis"
                title="Activity-wise spend by territory"
                action={<span className="expense-pill">{formatNumber(activityTerritoryRows.length)} territories</span>}
              />
              {activityTerritoryRows.length === 0 ? (
                <p className="expense-muted-note">No activity spend is available for this period.</p>
              ) : (
                <div className="expense-ops-table-scroll">
                  <table className="expense-ops-table expense-territory-matrix">
                    <thead><tr><th>Territory</th>{activityTerritoryColumns.map((activity) => <th key={activity} className="is-right">{activity}</th>)}<th className="is-right">Total spend</th></tr></thead>
                    <tbody>{activityTerritoryRows.map((row) => <tr key={row.territory}><td><strong>{row.territory}</strong><small className="expense-ops-secondary">{formatNumber(row.count)} spend lines</small></td>{row.activities.map((activity) => <td key={`${row.territory}-${activity.label}`} className="is-right">{activity.amount ? formatCurrency(activity.amount) : '—'}</td>)}<td className="is-right is-positive">{formatCurrency(row.total)}</td></tr>)}</tbody>
                  </table>
                </div>
              )}
            </section>
              </>
            )}

            <section className="expense-panel expense-claims-panel">
              <PanelHead
                kicker="Ledger"
                title="Latest claims"
                action={<span className="expense-readonly"><ShieldCheck size={13} /> Read-only</span>}
              />
              {data.recentClaims.length === 0 ? (
                <p className="expense-muted-note">No claims in this period.</p>
              ) : (
                <div className="expense-table-wrap">
                  <table className="expense-table">
                    <thead>
                      <tr>
                        <th>Employee</th>
                        <th>Territory</th>
                        <th>Expense type</th>
                        <th>Date</th>
                        <th className="is-right">Amount</th>
                        <th>Status</th>
                      </tr>
                    </thead>
                    <tbody>
                      {data.recentClaims.map((claim) => (
                        <tr key={claim.id || `${claim.userId}-${claim.date}-${claim.amount}`}>
                          <td>
                            <div className="expense-person">
                              <Avatar name={claim.name} id={claim.userId} />
                              <span>
                                <strong>{claim.name}</strong>
                                <small>{claim.userId || '—'}</small>
                              </span>
                            </div>
                          </td>
                          <td>{claim.territory}</td>
                          <td className="expense-type-cell">{claim.type}</td>
                          <td className="is-nowrap">{formatDate(claim.date)}</td>
                          <td className="is-right is-nowrap">{formatCurrency(claim.amount)}</td>
                          <td><StatusPill statusKey={claim.statusKey}>{claim.status}</StatusPill></td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </section>

            <section className="expense-panel expense-spenders-panel">
              <PanelHead
                kicker="People"
                title="Top claimants"
                action={<span className="expense-pill">{formatNumber(claims.activeSpenders)} active</span>}
              />
              {data.topSpenders.length === 0 ? (
                <p className="expense-muted-note">No claimants in this period.</p>
              ) : (
                <div className="expense-spender-list">
                  {data.topSpenders.map((spender, index) => (
                    <div className="expense-spender-row" key={spender.userId || spender.name}>
                      <span className={`expense-rank tone-${avatarTone(spender.userId || spender.name)}`}>
                        {index + 1}
                      </span>
                      <Avatar name={spender.name} id={spender.userId} />
                      <div className="expense-spender-copy">
                        <strong>{spender.name}</strong>
                        <small>{spender.territory} · {formatNumber(spender.count)} claims</small>
                      </div>
                      <strong className="expense-spender-amount">{formatCurrency(spender.amount)}</strong>
                    </div>
                  ))}
                </div>
              )}
              <div className="expense-spender-foot">
                <Sparkles size={14} />
                Average claim {formatCurrency(claims.average)}
              </div>
            </section>

            <section className="expense-panel expense-employee-panel">
              <PanelHead
                kicker="Employee-wise expenses"
                title="Top wallet spenders"
                action={<button type="button" className="expense-inline-link" onClick={() => onNavigate?.('wallets')}>Open cashbook</button>}
              />
              {!cashQuery.data ? (
                <p className="expense-muted-note">Loading employee wallet spends…</p>
              ) : employeeSpends.length === 0 ? (
                <p className="expense-muted-note">No employee wallet spends in this period.</p>
              ) : (
                <div className="expense-ops-table-scroll">
                  <table className="expense-ops-table expense-employee-table">
                    <thead><tr><th>Employee</th><th>Unit / squad</th><th>Territory</th><th className="is-right">Transactions</th><th className="is-right">Total spent</th><th className="is-right">Available</th></tr></thead>
                    <tbody>{employeeSpends.map((employee) => <tr key={employee.employeeId || employee.employeeName}><td><div className="expense-ops-person"><Avatar name={employee.employeeName} id={employee.employeeId} /><span><strong>{employee.employeeName}</strong><small>{employee.employeeId || 'ID unavailable'}</small></span></div></td><td>{employee.unit}<small className="expense-ops-secondary">{employee.squad}</small></td><td>{employee.territory}</td><td className="is-right">{formatNumber(employee.spendCount)}</td><td className="is-right is-positive">{formatCurrency(employee.spent)}</td><td className="is-right">{formatCurrency(employee.closingBalance)}</td></tr>)}</tbody>
                  </table>
                </div>
              )}
            </section>
          </div>

          <footer className="expense-data-note">
            <span className="expense-data-icon"><ShieldCheck size={17} /></span>
            <p>
              <strong>Read-only workspace.</strong>{' '}
              {personalWorkspace
                ? 'Your wallet card spend and reimbursement claims are shown for your employee account only.'
                : teamWorkspace
                  ? 'Wallet activity and reimbursement claims are limited to your team; claims and approval states come from dbo.Expense.'
                  : 'Tracked spend is read from dbo.ExpenseTracker; claims and approval states are read from dbo.Expense.'}{' '}
              No expense records are changed here.
            </p>
            <span className="expense-data-range">{coverageLabel}</span>
          </footer>
        </>
      )}
    </div>
  )
}
