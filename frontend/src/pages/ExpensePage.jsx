import { useState } from 'react'
import {
  CalendarDays,
  ChartNoAxesCombined,
  ClipboardCheck,
  FileBarChart2,
  LayoutDashboard,
  Receipt,
  Sparkles,
  SlidersHorizontal,
  Wallet,
} from 'lucide-react'
import ExpenseDashboard from './ExpenseDashboard'
import ExpenseWorkspaceViews from './ExpenseWorkspaceViews'
import { expensesApi } from '../api/client'
import { useApiQuery } from '../hooks/useApiQuery'
import { formatCurrency, formatNumber } from '../utils/format'
import '../styles-expense-operations.css'
import '../styles-expense-readability.css'

const PRIMARY_TABS = [
  { key: 'operations', label: 'Expenses', icon: ChartNoAxesCombined, title: 'Expense operations' },
  { key: 'report', label: 'Report', icon: FileBarChart2, title: 'Spend report' },
]

const OPERATIONS_TABS = [
  { key: 'dashboard', label: 'Dashboard', icon: LayoutDashboard },
  { key: 'wallets', label: 'Cashbook wallets', icon: Wallet },
  { key: 'spend-approvals', label: 'Cashbook spends', icon: Receipt },
  { key: 'expense-review', label: 'Expense review & approval', icon: ClipboardCheck },
]

const DATE_PRESETS = [
  ['today', 'Today'],
  ['mtd', 'MTD'],
  ['ytd', 'YTD'],
  ['custom', 'Custom'],
]

function indiaToday() {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Kolkata',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).formatToParts(new Date())
  const value = Object.fromEntries(parts.map((part) => [part.type, part.value]))
  return `${value.year}-${value.month}-${value.day}`
}

function presetRange(preset) {
  const today = indiaToday()
  if (preset === 'today') return { startDate: today, endDate: today }
  if (preset === 'ytd') return { startDate: `${today.slice(0, 4)}-01-01`, endDate: today }
  return { startDate: `${today.slice(0, 7)}-01`, endDate: today }
}

function displayDate(isoDate) {
  if (!isoDate) return '—'
  const date = new Date(`${isoDate}T00:00:00Z`)
  if (Number.isNaN(date.getTime())) return isoDate
  return new Intl.DateTimeFormat('en-GB', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
    timeZone: 'UTC',
  }).format(date)
}

export default function ExpensePage() {
  const [section, setSection] = useState('operations')
  const [operationsTab, setOperationsTab] = useState('dashboard')
  const [period, setPeriod] = useState('ytd')
  const [range, setRange] = useState(() => presetRange('ytd'))
  const [customFrom, setCustomFrom] = useState('')
  const [customTo, setCustomTo] = useState('')
  const [rangeError, setRangeError] = useState('')

  const choosePeriod = (key) => {
    setPeriod(key)
    setRangeError('')
    if (key === 'custom') {
      setCustomFrom(range.startDate)
      setCustomTo(range.endDate)
      return
    }
    setRange(presetRange(key))
  }

  const applyCustomRange = () => {
    if (!customFrom || !customTo) {
      setRangeError('Choose both dates to apply the custom period.')
      return
    }
    if (customFrom > customTo) {
      setRangeError('The start date must be on or before the end date.')
      return
    }
    setRangeError('')
    setRange({ startDate: customFrom, endDate: customTo })
  }

  const dateControls = (
    <section className="expense-workspace-period" aria-label="Expense reporting period">
      <div className="expense-workspace-presets" role="group" aria-label="Period">
        {DATE_PRESETS.map(([key, label]) => (
          <button
            key={key}
            type="button"
            className={period === key ? 'is-active' : ''}
            aria-pressed={period === key}
            onClick={() => choosePeriod(key)}
          >
            {label}
          </button>
        ))}
      </div>
      {period === 'custom' ? (
        <div className="expense-workspace-custom">
          <label>
            <span>From</span>
            <input type="date" value={customFrom} max={customTo || undefined} onChange={(event) => setCustomFrom(event.target.value)} />
          </label>
          <label>
            <span>To</span>
            <input type="date" value={customTo} min={customFrom || undefined} max={indiaToday()} onChange={(event) => setCustomTo(event.target.value)} />
          </label>
          <button type="button" className="expense-range-apply" onClick={applyCustomRange}>Apply range</button>
          {rangeError && <span className="expense-range-error">{rangeError}</span>}
        </div>
      ) : (
        <button
          type="button"
          className="expense-workspace-range-display"
          aria-label="Choose a custom date range"
          onClick={() => choosePeriod('custom')}
        >
          <span>{displayDate(range.startDate)}</span>
          <em>to</em>
          <span>{displayDate(range.endDate)}</span>
          <CalendarDays size={17} aria-hidden="true" />
        </button>
      )}
    </section>
  )
  const queueUsesSidebar = section === 'operations'
    && ['spend-approvals', 'expense-review'].includes(operationsTab)
  const dashboardUsesSidebar = section === 'operations' && operationsTab === 'dashboard'
  const glanceQuery = useApiQuery(
    (signal) => expensesApi.wallets(range, signal),
    [range.startDate, range.endDate],
    { enabled: dashboardUsesSidebar },
  )
  const glanceWallets = glanceQuery.data?.wallets || []
  const glanceActiveSpenders = glanceWallets.filter((wallet) => wallet.spendCount > 0).length
  const glanceSpendCount = glanceWallets.reduce((sum, wallet) => sum + wallet.spendCount, 0)
  const glanceTotalSpent = glanceWallets.reduce((sum, wallet) => sum + wallet.spent, 0)
  const glanceAverageSpend = glanceSpendCount > 0 ? glanceTotalSpent / glanceSpendCount : 0
  const glanceAverageSpender = glanceActiveSpenders > 0 ? glanceTotalSpent / glanceActiveSpenders : 0
  const glanceReady = Boolean(glanceQuery.data)
  const glanceValue = (value, formatter = formatNumber) =>
    glanceReady ? formatter(value) : '—'

  return (
    <div className="expense-workspace">
      <nav className="expense-workspace-tabs" aria-label="Expense sections">
        {PRIMARY_TABS.map((tab) => {
          const Icon = tab.icon
          return (
            <button
              key={tab.key}
              type="button"
              className={section === tab.key ? 'is-active' : ''}
              aria-current={section === tab.key ? 'page' : undefined}
              aria-label={tab.title}
              title={tab.title}
              onClick={() => setSection(tab.key)}
            >
              <Icon size={15} aria-hidden="true" />
              {tab.label}
            </button>
          )
        })}
      </nav>

      {section === 'operations' && (
        <nav className="expense-workspace-subtabs" aria-label="Expense operations">
          {OPERATIONS_TABS.map((tab) => {
            const Icon = tab.icon
            return (
              <button
                key={tab.key}
                type="button"
                className={operationsTab === tab.key ? 'is-active' : ''}
                aria-pressed={operationsTab === tab.key}
                onClick={() => setOperationsTab(tab.key)}
              >
                <Icon size={16} aria-hidden="true" />
                {tab.label}
              </button>
            )
          })}
        </nav>
      )}

      {section !== 'report' && !queueUsesSidebar && !dashboardUsesSidebar && dateControls}

      {dashboardUsesSidebar ? (
        <div className="expense-dashboard-layout">
          <aside className="expense-filter-rail" aria-label="Expense filters and summary">
            <div className="expense-filter-rail-heading">
              <SlidersHorizontal size={15} />
              Filters
            </div>
            {dateControls}
            <section className="expense-glance-side" aria-label="Expense at a glance">
              <div className="expense-glance-side-heading">
                <Sparkles size={15} />
                At a glance
              </div>
              <dl>
                <div>
                  <dt>Supervisors</dt>
                  <dd>{glanceValue(glanceWallets.length, (value) => String(value))}</dd>
                </div>
                <div>
                  <dt>Active spenders</dt>
                  <dd>{glanceValue(glanceActiveSpenders, (value) => String(value))}</dd>
                </div>
                <div>
                  <dt>Spends</dt>
                  <dd>{glanceValue(glanceSpendCount, (value) => String(value))}</dd>
                </div>
                <div>
                  <dt>Avg / spend</dt>
                  <dd>{glanceValue(glanceAverageSpend, formatCurrency)}</dd>
                </div>
                <div>
                  <dt>Avg / spender</dt>
                  <dd>{glanceValue(glanceAverageSpender, formatCurrency)}</dd>
                </div>
              </dl>
              {glanceQuery.error ? (
                <p className="expense-glance-side-error">Summary unavailable.</p>
              ) : null}
            </section>
          </aside>
          <div className="expense-dashboard-main">
            <ExpenseDashboard
              range={range}
              onNavigate={(target) => {
                setSection('operations')
                setOperationsTab(target)
              }}
            />
          </div>
        </div>
      ) : section === 'operations' ? (
        <ExpenseWorkspaceViews
          activeTab={operationsTab}
          range={range}
          periodControls={queueUsesSidebar ? dateControls : null}
        />
      ) : section === 'analysis' ? (
        <ExpenseWorkspaceViews activeTab="expenses" range={range} />
      ) : (
        <ExpenseWorkspaceViews activeTab="report" range={range} />
      )}
    </div>
  )
}
