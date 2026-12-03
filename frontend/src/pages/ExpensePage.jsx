import { useState } from 'react'
import {
  CalendarDays,
  ChartNoAxesCombined,
  ClipboardCheck,
  FileBarChart2,
  LayoutDashboard,
  Receipt,
  Wallet,
} from 'lucide-react'
import ExpenseDashboard from './ExpenseDashboard'
import ExpenseWorkspaceViews from './ExpenseWorkspaceViews'
import '../styles-expense-operations.css'
import '../styles-expense-readability.css'

const PRIMARY_TABS = [
  { key: 'operations', label: 'Expenses', icon: ChartNoAxesCombined, title: 'Expense operations' },
  { key: 'analysis', label: 'Expenses', icon: Receipt, title: 'Expense analysis' },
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
  const [period, setPeriod] = useState('mtd')
  const [range, setRange] = useState(() => presetRange('mtd'))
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

      {section !== 'report' && !queueUsesSidebar && dateControls}

      {section === 'operations' && operationsTab === 'dashboard' ? (
        <ExpenseDashboard
          range={range}
          onNavigate={(target) => {
            setSection('operations')
            setOperationsTab(target)
          }}
        />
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
