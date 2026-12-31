import { useMemo, useState } from 'react'
import {
  ArrowDownToLine,
  ArrowUpFromLine,
  BadgeCheck,
  Banknote,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  Clock3,
  Download,
  ExternalLink,
  FileSpreadsheet,
  FileText,
  Filter,
  Landmark,
  ListChecks,
  MapPin,
  Network,
  PieChart,
  Receipt,
  RefreshCw,
  Search,
  ShieldCheck,
  Store,
  Tag,
  Users,
  Wallet,
} from 'lucide-react'
import EmptyState from '../components/EmptyState'
import ErrorState from '../components/ErrorState'
import { expensesApi, resolveMediaUrl } from '../api/client'
import { useApiQuery } from '../hooks/useApiQuery'
import { downloadReport, intCell, moneyCell, textCell } from '../utils/exportExcel'
import {
  avatarTone,
  formatCurrency,
  formatDate,
  formatLocalIsoDate,
  formatNumber,
  initials,
} from '../utils/format'

const PAGE_SIZE = 25
const CLAIM_STATUSES = [
  { key: 'all', label: 'All stages' },
  { key: 'pending_submission', label: 'Pending submission' },
  { key: 'submitted', label: 'Submitted' },
  { key: 'ops', label: 'Operations manager approved' },
  { key: 'finance', label: 'Finance approved' },
  { key: 'rejected', label: 'Rejected' },
]

function ReceiptProofPreview({ url, index }) {
  const [failed, setFailed] = useState(false)
  const source = resolveMediaUrl(url)
  const isImage = /\.(?:jpe?g|png|webp|gif|bmp)(?:[?#].*)?$/i.test(url || '')
  if (isImage && !failed) {
    return (
      <a
        className="expense-receipt-card is-image"
        href={source}
        target="_blank"
        rel="noreferrer"
        title={`Open proof ${index + 1}`}
      >
        <img
          src={source}
          alt={`Expense bill proof ${index + 1}`}
          loading="lazy"
          onError={() => setFailed(true)}
        />
        <span><ExternalLink size={12} /> Proof {index + 1}</span>
      </a>
    )
  }
  return (
    <a
      className="expense-receipt-card is-file"
      href={source}
      target="_blank"
      rel="noreferrer"
      title={`Open proof ${index + 1}`}
    >
      <FileText size={15} />
      <span>Open proof {index + 1}</span>
      <ExternalLink size={12} />
    </a>
  )
}

function SectionHeader({ eyebrow, title, note, action }) {
  return (
    <header className="expense-ops-heading">
      <div>
        <span>{eyebrow}</span>
        <h1>{title}</h1>
        {note && <p>{note}</p>}
      </div>
      {action}
    </header>
  )
}

function Metric({ label, value, note, icon: Icon, tone = 'green' }) {
  return (
    <article className={`expense-ops-metric tone-${tone}`}>
      <span className="expense-ops-metric-icon"><Icon size={17} /></span>
      <span className="expense-ops-metric-label">{label}</span>
      <strong>{value}</strong>
      {note && <small>{note}</small>}
    </article>
  )
}

function StagePill({ stage, label }) {
  return <span className={`expense-ops-stage is-${stage}`}>{label || stage.replaceAll(/[-_]/g, ' ')}</span>
}

function EmployeeAvatar({ name, id }) {
  return (
    <span className={`expense-ops-avatar tone-${avatarTone(id || name)}`}>
      {initials(name)}
    </span>
  )
}

function Pager({ page, pages, total, onChange }) {
  if (pages <= 1) return null
  return (
    <div className="expense-ops-pager">
      <span>{formatNumber(total)} records · Page {page + 1} of {pages}</span>
      <div>
        <button
          type="button"
          aria-label="Previous page"
          disabled={page <= 0}
          onClick={() => onChange(page - 1)}
        ><ChevronLeft size={16} /></button>
        <button
          type="button"
          aria-label="Next page"
          disabled={page + 1 >= pages}
          onClick={() => onChange(page + 1)}
        ><ChevronRight size={16} /></button>
      </div>
    </div>
  )
}

function SearchField({ value, onChange, placeholder = 'Search employee, merchant or ID' }) {
  return (
    <label className="expense-ops-search">
      <Search size={15} />
      <input
        value={value}
        onChange={(event) => onChange(event.target.value)}
        placeholder={placeholder}
      />
    </label>
  )
}

function LoadingPanel({ label = 'Loading expense records…' }) {
  return (
    <div className="expense-ops-loading" role="status">
      <span className="expense-ops-spinner" />
      {label}
    </div>
  )
}

function CashbookWallets({ range, scopeMode = 'finance' }) {
  const personalWorkspace = scopeMode === 'personal'
  const teamWorkspace = scopeMode === 'team'
  const [search, setSearch] = useState('')
  const [page, setPage] = useState(0)
  const [exporting, setExporting] = useState(false)
  const query = useApiQuery(
    (signal) => expensesApi.wallets(range || {}, signal),
    [range?.startDate, range?.endDate],
  )
  const data = query.data
  const filtered = useMemo(() => {
    const needle = search.trim().toLowerCase()
    if (!needle) return data?.wallets || []
    return (data?.wallets || []).filter((row) =>
      [row.employeeId, row.employeeName, row.phone, row.unit, row.squad, row.territory]
        .some((value) => String(value || '').toLowerCase().includes(needle)),
    )
  }, [data, search])
  const pageCount = Math.max(Math.ceil(filtered.length / PAGE_SIZE), 1)
  const pageRows = filtered.slice(page * PAGE_SIZE, (page + 1) * PAGE_SIZE)
  const exportWallets = async () => {
    if (!data || exporting) return
    setExporting(true)
    try {
      await downloadReport(`cashbook-wallets-${data.startDate}-to-${data.endDate}.xlsx`, {
        title: personalWorkspace ? 'My wallet balances' : teamWorkspace ? 'Team wallet balances' : 'Cashbook wallet balances',
        subtitle: `${data.startDate} to ${data.endDate} · ${filtered.length} employees`,
        columns: [28, 18, 17, 17, 20, 17, 17, 17, 17, 12],
        sections: [
          { type: 'kpi', rows: [
            ['Opening balance (₹)', intCell(data.summary.openingBalance)],
            ['Deposits (₹)', intCell(data.summary.deposits)],
            ['Pulled back (₹)', intCell(data.summary.pulledBack)],
            ['Card spend (₹)', intCell(data.summary.spent)],
            ['Available balance (₹)', intCell(data.summary.availableBalance)],
            ['Cash advances issued (₹)', intCell(data.summary.advancesIssued)],
          ] },
          { type: 'table', title: 'Wallet balances by employee', header: ['Employee', 'Employee ID', 'Unit', 'Squad', 'Territory', 'Opening (₹)', 'Deposits (₹)', 'Spent (₹)', 'Available (₹)', 'Card spends'], rows: filtered.map((row) => [textCell(row.employeeName), textCell(row.employeeId), textCell(row.unit), textCell(row.squad), textCell(row.territory), intCell(row.openingBalance), intCell(row.deposits), intCell(row.spent), intCell(row.closingBalance), intCell(row.spendCount)]) },
        ],
      })
    } finally {
      setExporting(false)
    }
  }

  if (query.error) {
    return <ErrorState error={query.error} onRetry={query.reload} title="Unable to load wallet activity" />
  }
  if (!data) return <LoadingPanel label="Reading wallet transfers and card spends…" />

  const summary = data.summary
  return (
    <div className="expense-ops-page">
      <SectionHeader
        eyebrow={personalWorkspace ? 'My wallet · read-only' : teamWorkspace ? 'Team cash position · read-only' : 'Cash position · read-only'}
        title={personalWorkspace ? 'My wallet' : teamWorkspace ? 'Team wallets' : 'Cashbook wallets'}
        note={personalWorkspace
          ? 'Your wallet funding and card activity for the selected period.'
          : teamWorkspace
            ? `${formatNumber(summary.walletCount)} team wallets with activity in this period. Unmapped accounts are excluded.`
            : `${formatNumber(summary.walletCount)} known-role wallets with activity in this period. Unmapped accounts are excluded.`}
        action={<div className="expense-ops-heading-actions"><SearchField value={search} onChange={(value) => { setSearch(value); setPage(0) }} /><button type="button" className="expense-ops-export-button" onClick={exportWallets} disabled={!data || exporting}><Download size={14} />{exporting ? 'Preparing…' : 'Export'}</button></div>}
      />

      <section className="expense-ops-metrics" aria-label="Wallet cash position">
        <Metric icon={Landmark} label="Opening balance" value={formatCurrency(summary.openingBalance)} note="Calculated from earlier transfers and card spend" tone="slate" />
        <Metric icon={ArrowDownToLine} label="Deposited to wallets" value={formatCurrency(summary.deposits)} note="Virtual-account transfers out" tone="blue" />
        <Metric icon={ArrowUpFromLine} label="Pulled back" value={formatCurrency(summary.pulledBack)} note="Virtual-account transfers in" tone="amber" />
        <Metric icon={Wallet} label="Card spend" value={formatCurrency(summary.spent)} note={`${formatNumber(data.wallets.reduce((count, row) => count + row.spendCount, 0))} card transactions`} tone="rose" />
        <Metric icon={Banknote} label="Available balance" value={formatCurrency(summary.availableBalance)} note="Opening + deposits − returns − spends" tone="green" />
      </section>

      <section className="expense-ops-panel">
        <div className="expense-ops-panel-head">
          <div>
            <span>Wallet ledger</span>
            <h2>{personalWorkspace ? 'My wallet balances' : teamWorkspace ? 'Team wallet balances' : 'Balances by employee'}</h2>
          </div>
          <span className="expense-ops-count">{formatNumber(filtered.length)} wallets</span>
        </div>
        {pageRows.length === 0 ? (
          <EmptyState title="No wallet records found" description="Try clearing your search or selecting a wider date range." />
        ) : (
          <div className="expense-ops-table-scroll">
            <table className="expense-ops-table">
              <thead>
                <tr>
                  <th>Employee</th><th>Unit / squad</th><th>Territory</th>
                  <th className="is-right">Opening</th><th className="is-right">Deposits</th>
                  <th className="is-right">Spent</th><th className="is-right">Available</th><th>Card spends</th>
                </tr>
              </thead>
              <tbody>
                {pageRows.map((row) => (
                  <tr key={row.employeeId || row.employeeName}>
                    <td><div className="expense-ops-person"><EmployeeAvatar name={row.employeeName} id={row.employeeId} /><span><strong>{row.employeeName}</strong><small>{row.employeeId || row.phone || 'ID unavailable'}</small></span></div></td>
                    <td>{row.unit}<small className="expense-ops-secondary">{row.squad}</small></td>
                    <td>{row.territory}</td>
                    <td className="is-right">{formatCurrency(row.openingBalance)}</td>
                    <td className="is-right is-positive">{formatCurrency(row.deposits)}</td>
                    <td className="is-right">{formatCurrency(row.spent)}</td>
                    <td className={`is-right ${row.closingBalance < 0 ? 'is-negative' : 'is-positive'}`}>{formatCurrency(row.closingBalance)}</td>
                    <td>{formatNumber(row.spendCount)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <Pager page={page} pages={pageCount} total={filtered.length} onChange={setPage} />
      </section>

      <section className="expense-ops-panel">
        <div className="expense-ops-panel-head">
          <div><span>Separate source ledger</span><h2>Cash advances</h2></div>
          <span className="expense-ops-count">{formatNumber(summary.advanceCount)} issued · {formatCurrency(summary.advancesIssued)}</span>
        </div>
        {data.advances.length === 0 ? (
          <p className="expense-ops-note">No cash advances were recorded in this period.</p>
        ) : (
          <div className="expense-ops-advance-strip">
            {data.advances.slice(0, 8).map((advance, index) => (
              <article key={`${advance.employeeId}-${advance.date}-${index}`}>
                <span>{formatDate(advance.date)}</span>
                <strong>{advance.employeeName}</strong>
                <small>{advance.territory} · {advance.type}</small>
                <b>{formatCurrency(advance.amount)}</b>
              </article>
            ))}
          </div>
        )}
      </section>
      <p className="expense-ops-data-note"><ShieldCheck size={14} /> Wallet balance is derived from the available source ledgers; cash advances are listed separately and are not added into virtual-wallet balances.</p>
    </div>
  )
}

function walletStatusLabel(status) {
  if (status === 0) return 'Pending submission'
  if (status === 2) return 'Approved'
  if (status === 3) return 'Rejected'
  return `Status ${status}`
}

function SpendApprovals({ range, periodControls }) {
  const [search, setSearch] = useState('')
  const [employeeSearch, setEmployeeSearch] = useState('')
  const [splitStatus, setSplitStatus] = useState('all')
  const [page, setPage] = useState(0)
  const [selectedId, setSelectedId] = useState('')
  const [collapsedEmployees, setCollapsedEmployees] = useState({})
  const [exporting, setExporting] = useState(false)
  const walletQuery = useApiQuery(
    (signal) => expensesApi.walletAnalytics(range || {}, signal),
    [range?.startDate, range?.endDate],
  )
  const query = useApiQuery(
    (signal) => expensesApi.transactions({
      ...(range || {}),
      search,
      splitStatus: splitStatus === 'all' ? undefined : Number(splitStatus),
      page,
      size: PAGE_SIZE,
    }, signal),
    [range?.startDate, range?.endDate, search, splitStatus, page],
  )
  const records = query.data?.content || []
  const selected = records.find((row) => row.id === selectedId) || records[0]
  const statusCounts = walletQuery.data?.statuses || []
  const statusOptions = [
    { key: 'all', label: 'All', count: walletQuery.data?.spendCount || 0 },
    ...statusCounts.map((item) => ({
      key: item.key,
      label: item.key === '0' ? 'Pending submission' : item.label,
      count: item.count,
    })),
  ]
  const visibleEmployees = (walletQuery.data?.employees || []).filter((employee) =>
    `${employee.name} ${employee.employeeId}`.toLowerCase().includes(employeeSearch.trim().toLowerCase()),
  )
  const employeeGroups = useMemo(() => {
    const groups = new Map()
    for (const row of records) {
      const key = row.employeeId || row.employeeName || row.id
      const group = groups.get(key) || {
        key,
        employeeId: row.employeeId,
        employeeName: row.employeeName,
        amount: 0,
        records: [],
      }
      group.amount += row.amount
      group.records.push(row)
      groups.set(key, group)
    }
    return [...groups.values()]
  }, [records])

  const exportTransactions = async (label = 'cashbook-spends') => {
    if (!query.data || exporting) return
    setExporting(true)
    try {
      await downloadReport(`${label}-${range?.startDate || 'all'}.xlsx`, {
        title: 'Cashbook spends',
        subtitle: `${query.data.totalElements} matching transactions · ${range?.startDate || ''} to ${range?.endDate || ''}`,
        columns: [15, 28, 16, 34, 24, 22, 18, 18],
        sections: [{ type: 'table', header: ['Date', 'Employee', 'Employee ID', 'Expense type', 'Activity', 'Merchant', 'Transaction ID', 'Amount (₹)'], rows: records.map((row) => [textCell(formatDate(row.date)), textCell(row.employeeName), textCell(row.employeeId), textCell(row.expenseType), textCell(row.activity), textCell(row.merchant), textCell(row.transactionId), moneyCell(row.amount)]) }],
      })
    } finally { setExporting(false) }
  }

  if (query.error) return <ErrorState error={query.error} onRetry={query.reload} title="Unable to load wallet spends" />

  return (
    <div className="expense-ops-page expense-cashbook-spends-page">
      <div className="expense-cashbook-spends-layout">
        <aside className="expense-queue-sidebar" aria-label="Cashbook spend filters">
          {periodControls}
          <section className="expense-queue-sidebar-section">
            <h2><Clock3 size={15} /> Status</h2>
            {statusOptions.map((item) => (
              <button
                key={item.key}
                type="button"
                className={`expense-queue-filter-option ${splitStatus === item.key ? 'is-active' : ''}`}
                onClick={() => { setSplitStatus(item.key); setPage(0); setSelectedId('') }}
              >
                <span><i className={`is-status-${item.key}`} />{item.label}</span>
                <strong>{formatNumber(item.count)}</strong>
              </button>
            ))}
          </section>
          <section className="expense-queue-sidebar-section">
            <h2><Users size={15} /> By employee</h2>
            <label className="expense-queue-employee-search">
              <Search size={14} />
              <input value={employeeSearch} onChange={(event) => setEmployeeSearch(event.target.value)} placeholder="Search employee…" />
            </label>
            <div className="expense-queue-employee-list">
              {(visibleEmployees || []).map((employee) => (
                <button
                  key={employee.employeeId || employee.name}
                  type="button"
                  className={search === employee.employeeId ? 'is-active' : ''}
                  onClick={() => { setSearch(employee.employeeId || employee.name); setPage(0); setSelectedId('') }}
                >
                  <EmployeeAvatar name={employee.name} id={employee.employeeId} />
                  <span><strong>{employee.name}</strong><small>{employee.employeeId}</small></span>
                  <b>{formatCurrency(employee.amount)}<small>({employee.count})</small></b>
                </button>
              ))}
            </div>
            <div className="expense-queue-sidebar-total">
              <span><small>Total</small><strong>{formatCurrency(walletQuery.data?.totalSpent || 0)}</strong></span>
              <span><small>Employees</small><strong>{formatNumber(walletQuery.data?.activeSpenders || 0)}</strong></span>
            </div>
          </section>
        </aside>

        <section className="expense-ops-panel expense-cashbook-spends-list">
          <div className="expense-cashbook-spends-toolbar">
            <strong>{formatNumber(query.data?.totalElements)} records</strong>
            <span className="expense-pill">{formatDate(range?.startDate)} → {formatDate(range?.endDate)}</span>
            <button type="button" className="expense-ops-export-button" onClick={() => exportTransactions('cashbook-finance')} disabled={!query.data || exporting}>
              <FileSpreadsheet size={15} /><span>Finance</span>
            </button>
            <button type="button" className="expense-ops-export-button" onClick={() => exportTransactions('cashbook-bayer')} disabled={!query.data || exporting}>
              <FileSpreadsheet size={15} /><span>Bayer</span>
            </button>
          </div>
          {query.loading && !query.data ? <LoadingPanel label="Reading cashbook spends…" /> : (
            <div className="expense-cashbook-group-list">
              {records.length === 0 ? (
                <EmptyState title="No cashbook spends found" description="Choose another date range or clear the employee and status filters." />
              ) : employeeGroups.map((group) => (
                <section className="expense-cashbook-employee-group" key={group.key}>
                  <button
                    type="button"
                    className="expense-cashbook-employee-head"
                    onClick={() => setCollapsedEmployees((current) => ({ ...current, [group.key]: !current[group.key] }))}
                  >
                    <ChevronDown size={16} className={collapsedEmployees[group.key] ? 'is-collapsed' : ''} />
                    <EmployeeAvatar name={group.employeeName} id={group.employeeId} />
                    <span><strong>{group.employeeName}</strong><small>{group.employeeId}</small></span>
                    <b>{formatCurrency(group.amount)}<small>{group.records.length} records</small></b>
                  </button>
                  {!collapsedEmployees[group.key] && group.records.map((row) => (
                    <button
                      key={row.id}
                      type="button"
                      className={`expense-cashbook-spend-card ${selected?.id === row.id ? 'is-selected' : ''}`}
                      onClick={() => setSelectedId(row.id)}
                    >
                      <div className="expense-cashbook-spend-top">
                        <span>{formatDate(row.date)}</span>
                        <span className="expense-ops-stage is-pending_submission">{walletStatusLabel(row.splitStatus)}</span>
                      </div>
                      <div className="expense-cashbook-spend-main">
                        <strong>{row.merchant || row.employeeName}</strong>
                        <b>{formatCurrency(row.amount)}</b>
                      </div>
                      <div className="expense-cashbook-spend-meta">
                        <span>{row.expenseType}</span><span>{row.territory}</span>
                        <small>{row.transactionId || row.id}</small>
                      </div>
                    </button>
                  ))}
                </section>
              ))}
              {query.data && <Pager page={page} pages={query.data.totalPages} total={query.data.totalElements} onChange={setPage} />}
            </div>
          )}
        </section>

        <section className="expense-ops-panel expense-transaction-detail expense-cashbook-spend-detail">
          {!selected ? <EmptyState title="Choose a cashbook spend" description="Select a transaction to see its employee, status and merchant details." /> : (
            <>
              <div className="expense-detail-topline">
                <span className="expense-ops-eyebrow">{selected.merchant || selected.employeeName}</span>
                <span className="expense-ops-stage is-pending_submission">{walletStatusLabel(selected.splitStatus)}</span>
                <strong>{formatCurrency(selected.amount)}</strong>
              </div>
              <h2>{selected.employeeName}</h2>
              <div className="expense-detail-grid">
                <div><span>Employee</span><strong>{selected.employeeName}</strong></div>
                <div><span>Employee ID</span><strong>{selected.employeeId || '—'}</strong></div>
                <div><span>Squad</span><strong>{selected.squad || '—'}</strong></div>
                <div><span>Territory</span><strong>{selected.territory || '—'}</strong></div>
                <div><span>Transaction date</span><strong>{formatDate(selected.date)}</strong></div>
                <div><span>Transaction ID</span><strong className="is-mono">{selected.transactionId || selected.id}</strong></div>
                <div><span>Merchant UPI</span><strong>{selected.merchantUpi || '—'}</strong></div>
                <div><span>Location</span><strong>{selected.location || '—'}</strong></div>
              </div>
              <p className="expense-ops-data-note">{walletStatusLabel(selected.splitStatus)} · No action required for this status.</p>
            </>
          )}
        </section>
      </div>
    </div>
  )
}

function ExpenseReview({ range, periodControls }) {
  const [search, setSearch] = useState('')
  const [status, setStatus] = useState('all')
  const [page, setPage] = useState(0)
  const [selectedId, setSelectedId] = useState('')
  const [exporting, setExporting] = useState(false)
  const summaryQuery = useApiQuery(
    (signal) => expensesApi.dashboard(range || {}, signal),
    [range?.startDate, range?.endDate],
  )
  const query = useApiQuery(
    (signal) => expensesApi.claims({
      ...(range || {}),
      status: status === 'all' ? undefined : status,
      search,
      page,
      size: PAGE_SIZE,
    }, signal),
    [range?.startDate, range?.endDate, status, search, page],
  )
  const records = query.data?.content || []
  const selected = records.find((row) => row.id === selectedId) || records[0]
  const stages = useMemo(() => CLAIM_STATUSES, [])
  const exportClaims = async () => {
    if (!query.data || exporting) return
    setExporting(true)
    try {
      await downloadReport('expense-review-page.xlsx', {
        title: 'Expense claims and approval history',
        subtitle: `${query.data.totalElements} matching claims · exporting this page (${records.length})`,
        columns: [28, 16, 20, 25, 18, 18, 28, 18],
        sections: [{ type: 'table', header: ['Employee', 'Employee ID', 'Date', 'Activity', 'Expense type', 'Approval stage', 'Territory', 'Amount (₹)'], rows: records.map((row) => [textCell(row.name), textCell(row.userId), textCell(formatDate(row.date)), textCell(row.activity), textCell(row.type), textCell(row.status), textCell(row.territory), moneyCell(row.amount)]) }],
      })
    } finally { setExporting(false) }
  }

  if (query.error) return <ErrorState error={query.error} onRetry={query.reload} title="Unable to load expense claims" />
  const statusCounts = summaryQuery.data?.statuses || []
  const countForStatus = (key) => statusCounts.find((item) => item.key === key) || { count: 0, amount: 0 }
  const allCount = statusCounts.reduce((sum, item) => sum + item.count, 0)
  const allAmount = statusCounts.reduce((sum, item) => sum + item.amount, 0)
  const statusOptions = [
    { key: 'all', label: 'All stages', count: allCount, amount: allAmount },
    ...CLAIM_STATUSES.filter((item) => item.key !== 'all').map((item) => ({
      ...item,
      ...countForStatus(item.key),
    })),
  ]

  return (
    <div className="expense-ops-page expense-approval-page">
      {query.loading && !query.data ? <LoadingPanel label="Reading claim approvals and history…" /> : (
        <div className="expense-approval-review-layout">
          <aside className="expense-queue-sidebar" aria-label="Expense review filters">
            {periodControls}
            <section className="expense-queue-sidebar-section">
              <h2><Clock3 size={15} /> Approval status</h2>
              <button type="button" className="expense-queue-select-all" onClick={() => { setStatus('all'); setPage(0) }}>
                Select all <span>{formatNumber(statusOptions.filter((item) => item.count > 0).length)}/{statusOptions.length - 1}</span>
              </button>
              {statusOptions.map((item) => (
                <button
                  key={item.key}
                  type="button"
                  className={`expense-queue-filter-option ${status === item.key ? 'is-active' : ''}`}
                  onClick={() => { setStatus(item.key); setPage(0); setSelectedId('') }}
                >
                  <span><i className={`is-claim-${item.key}`} />{item.label}</span>
                  <strong>{formatCurrency(item.amount)}</strong>
                </button>
              ))}
            </section>
            <div className="expense-queue-sidebar-total">
              <span><small>Total</small><strong>{formatCurrency(allAmount)}</strong></span>
              <span><small>Claims</small><strong>{formatNumber(allCount)}</strong></span>
            </div>
          </aside>

          <section className="expense-ops-panel expense-approval-claims-list">
            <div className="expense-approval-list-toolbar">
              <strong>{formatNumber(query.data?.totalElements)} records</strong>
              <span className="expense-pill">{formatDate(range?.startDate)} → {formatDate(range?.endDate)}</span>
              <SearchField value={search} onChange={(value) => { setSearch(value); setPage(0) }} placeholder="Search claims…" />
              <button type="button" className="expense-icon-button" aria-label="Approval filters" title="Approval status filters"><Filter size={16} /></button>
              <button type="button" className="expense-ops-export-button" onClick={exportClaims} disabled={!query.data || exporting}><Download size={14} />{exporting ? 'Preparing…' : 'Export'}</button>
            </div>
            <div className="expense-ops-queue-list">
              {records.length === 0 ? (
                <EmptyState title="No records found" description="Choose another approval status or reporting period." />
              ) : records.map((claim) => (
                <button key={claim.id} type="button" className={`expense-transaction-card ${selected?.id === claim.id ? 'is-selected' : ''}`} onClick={() => setSelectedId(claim.id)}>
                  <div className="expense-transaction-card-top"><span>{formatDate(claim.date)}</span><StagePill stage={claim.statusKey} label={claim.status} /></div>
                  <div className="expense-transaction-card-main"><span><strong>{claim.name}</strong><small>{claim.userId}</small></span><strong>{formatCurrency(claim.amount)}</strong></div>
                  <div className="expense-transaction-card-foot"><span>{claim.activity}</span><span>{claim.type}</span></div>
                  <small className="expense-transaction-id">{claim.territory} · {claim.id}</small>
                </button>
              ))}
            </div>
            {query.data && <Pager page={page} pages={query.data.totalPages} total={query.data.totalElements} onChange={setPage} />}
          </section>

          <section className="expense-ops-panel expense-transaction-detail expense-approval-claim-detail">
            {!selected ? <EmptyState title="No claim selected" description="Choose a claim to inspect its approval history and supporting receipts." /> : (
              <>
                <div className="expense-detail-topline"><span className="expense-ops-eyebrow">Claim · {formatDate(selected.date)}</span><strong>{formatCurrency(selected.amount)}</strong></div>
                <h2>{selected.name}</h2>
                <p className="expense-ops-detail-subtitle">{selected.activity} · {selected.type}</p>
                <StagePill stage={selected.statusKey} label={selected.status} />
                <div className="expense-detail-grid">
                  <div><span>Employee ID</span><strong>{selected.userId || '—'}</strong></div>
                  <div><span>Unit / squad</span><strong>{selected.unit} · {selected.squad}</strong></div>
                  <div><span>Territory / FOT</span><strong>{selected.territory} · {selected.fot}</strong></div>
                  <div><span>Claim ID</span><strong className="is-mono">{selected.id}</strong></div>
                  <div><span>Expense type</span><strong>{selected.type}</strong></div>
                  <div><span>Claimed amount</span><strong>{formatCurrency(selected.amount)}</strong></div>
                </div>
                {selected.remarks && <p className="expense-ops-remarks">{selected.remarks}</p>}
                <div className="expense-approval-history">
                  <div className="expense-receipt-heading"><BadgeCheck size={15} /><strong>Recorded approval history</strong><span>{selected.approvalHistory.length}</span></div>
                  {selected.approvalHistory.length === 0 ? <p className="expense-ops-note">No approval history is stored for this claim.</p> : selected.approvalHistory.map((step, index) => (
                    <div className="expense-history-step" key={`${step.status}-${step.date}-${index}`}>
                      <i />
                      <div><strong>{step.status}</strong><small>{step.approver} · {formatDate(step.date)}</small>{step.remarks && <p>{step.remarks}</p>}</div>
                    </div>
                  ))}
                </div>
                <div className="expense-receipt-section">
                  <div className="expense-receipt-heading"><Receipt size={15} /><strong>Receipts & proofs</strong><span>{selected.receipts.length}</span></div>
                  {selected.receipts.length === 0 ? <p className="expense-ops-note">No receipt link was supplied with this claim.</p> : (
                    <div className="expense-receipt-links">{selected.receipts.map((url, index) => <ReceiptProofPreview key={`${url}-${index}`} url={url} index={index} />)}</div>
                  )}
                </div>
                <p className="expense-ops-data-note"><ShieldCheck size={14} /> Review-only view: approval and claim values are read from the source database and cannot be edited here.</p>
              </>
            )}
          </section>
        </div>
      )}
    </div>
  )
}

function ExpensesAnalysis({ range }) {
  const [view, setView] = useState('month')
  const [page, setPage] = useState(0)
  const [search, setSearch] = useState('')
  const [unit, setUnit] = useState('')
  const [squad, setSquad] = useState('')
  const [territory, setTerritory] = useState('')
  const [fot, setFot] = useState('')
  const [exporting, setExporting] = useState(false)
  const viewTabs = [
    ['month', 'Month'],
    ['territory', 'Territory'],
    ['fot', 'FOT'],
    ['activity', 'Activity'],
    ['outliers', 'Outliers'],
    ['analysis', 'Expense analysis'],
  ]
  const query = useApiQuery(
    (signal) => expensesApi.analytics({
      ...(range || {}), view, unit, squad, territory, fot, search, page, size: 100,
    }, signal),
    [range?.startDate, range?.endDate, view, unit, squad, territory, fot, search, page],
  )
  const data = query.data
  const maxGroup = Math.max(...(data?.groups || []).map((row) => row.amount), 1)
  const rows = data?.rows || []
  const exportAnalysis = async () => {
    if (!data || exporting) return
    setExporting(true)
    try {
      await downloadReport(`expense-analysis-${view}.xlsx`, {
        title: `Expense analysis · ${view}`,
        subtitle: `${data.startDate} to ${data.endDate} · ${data.totalRows} matching rows`,
        columns: [14, 24, 20, 18, 18, 22, 22, 20, 18, 18, 26, 18],
        sections: [
          { type: 'kpi', rows: [['Tracked amount (₹)', intCell(data.totalAmount)], ['Matching rows', intCell(data.totalRows)]] },
          { type: 'table', title: 'Breakdown', header: ['Group', 'Rows', 'Amount (₹)'], rows: data.groups.map((item) => [textCell(item.label), intCell(item.rows), intCell(item.amount)]) },
          { type: 'table', title: 'Spend lines on this page', header: ['Date', 'Category', 'Segment', 'Unit', 'Squad', 'Territory', 'FOT', 'Activity', 'Product', 'Crop', 'Vendor', 'Amount (₹)'], rows: rows.map((row) => [textCell(formatDate(row.date)), textCell(row.category), textCell(row.segment), textCell(row.unit), textCell(row.squad), textCell(row.territory), textCell(row.fot), textCell(row.activity), textCell(row.product), textCell(row.crop), textCell(row.vendor), moneyCell(row.amount)]) },
        ],
      })
    } finally { setExporting(false) }
  }

  return (
    <div className="expense-ops-page">
      <SectionHeader
        eyebrow="Field spend · tracked ledger"
        title="Expenses"
        note="Explore the expense tracker by month, territory, field officer, activity or unusually large line items."
        action={<div className="expense-ops-heading-actions"><SearchField value={search} onChange={(value) => { setSearch(value); setPage(0) }} placeholder="Search category, vendor, product or territory" /><button type="button" className="expense-ops-export-button" onClick={exportAnalysis} disabled={!data || exporting}><Download size={14} />{exporting ? 'Preparing…' : 'Export view'}</button></div>}
      />
      <div className="expense-ops-filter-pills expense-analysis-tabs" role="tablist" aria-label="Expense analysis views">
        {viewTabs.map(([key, label]) => <button key={key} type="button" role="tab" aria-selected={view === key} className={view === key ? 'is-active' : ''} onClick={() => { setView(key); setPage(0) }}>{label}</button>)}
      </div>
      <div className="expense-analysis-filters">
        <label><span>Unit</span><select value={unit} onChange={(event) => { setUnit(event.target.value); setPage(0) }}><option value="">All units</option>{(data?.units || []).map((value) => <option key={value} value={value}>{value}</option>)}</select></label>
        <label><span>Squad</span><select value={squad} onChange={(event) => { setSquad(event.target.value); setPage(0) }}><option value="">All squads</option>{(data?.squads || []).map((value) => <option key={value} value={value}>{value}</option>)}</select></label>
        <label><span>Territory</span><select value={territory} onChange={(event) => { setTerritory(event.target.value); setPage(0) }}><option value="">All territories</option>{(data?.territories || []).map((value) => <option key={value} value={value}>{value}</option>)}</select></label>
        <label><span>FOT</span><select value={fot} onChange={(event) => { setFot(event.target.value); setPage(0) }}><option value="">All FOTs</option>{(data?.fots || []).map((value) => <option key={value} value={value}>{value}</option>)}</select></label>
      </div>
      {query.error ? <ErrorState error={query.error} onRetry={query.reload} title="Unable to load expense analysis" /> : !data ? <LoadingPanel label="Aggregating tracked field spend…" /> : (
        <>
          <section className="expense-analysis-summary">
            <div><span>Tracked amount</span><strong>{formatCurrency(data.totalAmount)}</strong></div>
            <div><span>Matching rows</span><strong>{formatNumber(data.totalRows)}</strong></div>
            <div><span>Breakdown</span><strong>{viewTabs.find(([key]) => key === view)?.[1]}</strong></div>
          </section>
          {view === 'outliers' ? (
            <section className="expense-ops-panel">
              <div className="expense-ops-panel-head"><div><span>High-value records</span><h2>Largest spend lines</h2></div><span className="expense-ops-count">Sorted by amount</span></div>
              <SpendLineTable rows={rows} />
              {rows.length > 0 && <Pager page={page} pages={Math.ceil(data.totalRows / 100)} total={data.totalRows} onChange={setPage} />}
            </section>
          ) : (
            <div className="expense-analysis-grid">
              <section className="expense-ops-panel expense-analysis-breakdown">
                <div className="expense-ops-panel-head"><div><span>Ranked allocation</span><h2>{viewTabs.find(([key]) => key === view)?.[1]} breakdown</h2></div><span className="expense-ops-count">{formatNumber(data.groups.length)} groups</span></div>
                {data.groups.length === 0 ? <EmptyState title="No expense rows in this period" description="Try a wider reporting range or clear the geography filters." /> : (
                  <div className="expense-analysis-bars">{data.groups.map((group, index) => <div className="expense-analysis-bar-row" key={`${group.label}-${index}`}><div><span>{group.label}</span><strong>{formatCurrency(group.amount)}</strong></div><i><b style={{ width: `${Math.max((group.amount / maxGroup) * 100, 1)}%` }} /></i><small>{formatNumber(group.rows)} rows</small></div>)}</div>
                )}
              </section>
              <section className="expense-ops-panel expense-analysis-lines">
                <div className="expense-ops-panel-head"><div><span>Source detail</span><h2>Tracked spend rows</h2></div><span className="expense-ops-count">{formatNumber(data.totalRows)} matched</span></div>
                <SpendLineTable rows={rows.slice(0, 20)} />
                {rows.length > 0 && <Pager page={page} pages={Math.ceil(data.totalRows / 100)} total={data.totalRows} onChange={setPage} />}
              </section>
            </div>
          )}
          <p className="expense-ops-data-note"><ShieldCheck size={14} /> Source: dbo.ExpenseTracker. Amounts and category values are read as stored.</p>
        </>
      )}
    </div>
  )
}

function SpendLineTable({ rows }) {
  if (!rows || rows.length === 0) return <p className="expense-ops-note">No matching spend rows.</p>
  return (
    <div className="expense-ops-table-scroll">
      <table className="expense-ops-table expense-spend-table">
        <thead><tr><th>Date</th><th>Category / activity</th><th>Segment</th><th>Territory</th><th>FOT</th><th>Vendor</th><th className="is-right">Amount</th></tr></thead>
        <tbody>{rows.map((row, index) => <tr key={`${row.date}-${row.vendor}-${index}`}><td>{formatDate(row.date)}</td><td><strong>{row.category}</strong><small className="expense-ops-secondary">{row.activity}</small></td><td>{row.segment}</td><td>{row.territory}</td><td>{row.fot}</td><td>{row.vendor}</td><td className="is-right is-positive">{formatCurrency(row.amount)}</td></tr>)}</tbody>
      </table>
    </div>
  )
}

function ReportWorkspace({ range }) {
  const [fileName, setFileName] = useState('')
  const [uploadedRows, setUploadedRows] = useState(null)
  const [uploadError, setUploadError] = useState('')
  const [uploading, setUploading] = useState(false)
  const [exporting, setExporting] = useState(false)
  const query = useApiQuery(
    (signal) => expensesApi.dashboard(range || {}, signal),
    [range?.startDate, range?.endDate],
  )
  const data = query.data

  const onFile = async (event) => {
    const file = event.target.files?.[0]
    event.target.value = ''
    if (!file) return
    setUploadError('')
    setUploading(true)
    try {
      if (/\.xls$/i.test(file.name)) {
        throw new Error('Legacy .xls files are not supported. Please save the workbook as .xlsx or .csv and try again.')
      }
      let grid
      if (/\.csv$/i.test(file.name)) {
        const text = await file.text()
        grid = parseCsv(text)
      } else {
        const { default: readXlsxFile } = await import('read-excel-file/browser')
        const workbook = await readXlsxFile(file)
        grid = Array.isArray(workbook?.[0])
          ? workbook
          : workbook?.[0]?.data || []
      }
      const rows = mapUploadRows(grid)
      if (rows.length === 0) throw new Error('The file has no rows with a readable amount column.')
      setUploadedRows(rows)
      setFileName(file.name)
    } catch (error) {
      setUploadError(error.message || 'This spreadsheet could not be read.')
    } finally {
      setUploading(false)
    }
  }

  const uploadedSummary = useMemo(() => {
    if (!uploadedRows) return null
    const groups = new Map()
    let total = 0
    for (const row of uploadedRows) {
      total += row.amount
      const key = row.category || 'Unspecified'
      const current = groups.get(key) || { label: key, amount: 0, rows: 0 }
      current.amount += row.amount
      current.rows += 1
      groups.set(key, current)
    }
    return {
      total,
      groups: [...groups.values()].sort((a, b) => b.amount - a.amount),
    }
  }, [uploadedRows])

  const exportReport = async () => {
    if (exporting) return
    setExporting(true)
    try {
      const usingUpload = Boolean(uploadedRows)
      const categories = usingUpload
        ? uploadedSummary.groups
        : data?.categories || []
      const rows = usingUpload
        ? uploadedRows.slice(0, 5000)
        : (data?.recentClaims || []).map((claim) => ({
            date: claim.date,
            category: claim.type,
            segment: '—',
            territory: claim.territory,
            amount: claim.amount,
            vendor: claim.name,
            activity: claim.status,
          }))
      if (!data && !usingUpload) return
      await downloadReport(`expense-report-${data?.startDate || 'uploaded'}.xlsx`, {
        title: 'I2V Orbit expense report',
        subtitle: usingUpload ? `${fileName} · ${uploadedRows.length} imported rows` : `${data.startDate} to ${data.endDate} · source report`,
        columns: [14, 30, 18, 24, 18, 26, 18],
        sections: [
          { type: 'kpi', rows: [[
            ['Tracked spend (₹)', intCell(usingUpload ? uploadedSummary.total : data.spend.total)],
            ['Rows', intCell(usingUpload ? uploadedRows.length : data.spend.rows)],
            ['Claim value (₹)', intCell(usingUpload ? 0 : data.claims.total)],
          ]] },
          { type: 'table', title: 'Spend by category', header: ['Category', 'Rows', 'Amount (₹)'], rows: categories.map((row) => [textCell(row.label), intCell(row.rows ?? row.count), intCell(row.amount)]) },
          { type: 'table', title: usingUpload ? 'Imported rows' : 'Latest claims in the selected period', header: ['Date', 'Category / type', 'Segment', 'Territory', 'Amount (₹)', 'Employee / vendor', 'Activity / status'], rows: rows.map((row) => [textCell(formatDate(row.date)), textCell(row.category), textCell(row.segment), textCell(row.territory), moneyCell(row.amount), textCell(row.vendor), textCell(row.activity)]) },
        ],
      })
    } finally {
      setExporting(false)
    }
  }

  const reportTotal = uploadedSummary?.total ?? data?.spend.total ?? 0
  const reportGroups = uploadedSummary?.groups ?? data?.categories ?? []
  const largest = Math.max(...reportGroups.map((row) => row.amount), 1)

  return (
    <div className="expense-ops-page">
      <SectionHeader
        eyebrow="Period close · report builder"
        title="Spend report"
        note={fileName ? `Imported locally from ${fileName}. This file has not been uploaded to a server.` : 'Explore tracked field spend for the selected period or read a LEAP spend workbook locally.'}
        action={<button type="button" className="expense-ops-primary-button" onClick={exportReport} disabled={exporting || (!data && !uploadedRows)}><Download size={15} />{exporting ? 'Preparing…' : 'Export report'}</button>}
      />
      <div className="expense-report-actions">
        <label className="expense-report-upload">
          <FileSpreadsheet size={17} />
          {uploading ? 'Reading file…' : 'Import Excel or CSV'}
          <input type="file" accept=".xlsx,.csv" onChange={onFile} disabled={uploading} />
        </label>
        {uploadedRows && <button type="button" className="expense-ops-quiet-button" onClick={() => { setUploadedRows(null); setFileName(''); setUploadError('') }}>Clear imported report</button>}
        <span className="expense-ops-local-note"><ShieldCheck size={13} /> Uploaded files are read in this browser only.</span>
      </div>
      {uploadError && <div className="expense-report-error" role="alert">{uploadError}</div>}
      {query.error && !uploadedRows ? <ErrorState error={query.error} onRetry={query.reload} title="Unable to load spend report" /> : !data && !uploadedRows ? <LoadingPanel label="Preparing the selected period report…" /> : (
        <>
          <section className="expense-report-kpis">
            <div><span>{uploadedRows ? 'Imported spend' : 'Tracked spend'}</span><strong>{formatCurrency(reportTotal)}</strong></div>
            <div><span>Rows in report</span><strong>{formatNumber(uploadedRows?.length ?? data?.spend.rows)}</strong></div>
            <div><span>Categories</span><strong>{formatNumber(reportGroups.length)}</strong></div>
            <div><span>Claim value</span><strong>{formatCurrency(uploadedRows ? 0 : data?.claims.total)}</strong></div>
          </section>
          <div className="expense-report-grid">
            <section className="expense-ops-panel">
              <div className="expense-ops-panel-head"><div><span>Cost composition</span><h2>Spend by category</h2></div></div>
              {reportGroups.length === 0 ? <p className="expense-ops-note">No categorized spend is available in this period.</p> : <div className="expense-analysis-bars">{reportGroups.slice(0, 16).map((row, index) => <div className="expense-analysis-bar-row" key={`${row.label}-${index}`}><div><span>{row.label}</span><strong>{formatCurrency(row.amount)}</strong></div><i><b style={{ width: `${Math.max((row.amount / largest) * 100, 1)}%` }} /></i><small>{formatNumber(row.rows ?? row.count)} rows</small></div>)}</div>}
            </section>
            <section className="expense-ops-panel">
              <div className="expense-ops-panel-head"><div><span>Period context</span><h2>Where the spend sits</h2></div></div>
              <div className="expense-report-facts">
                <div><span>Report period</span><strong>{uploadedRows ? 'Imported workbook' : `${formatDate(data?.startDate)} – ${formatDate(data?.endDate)}`}</strong></div>
                <div><span>Tracked source</span><strong>{uploadedRows ? fileName : 'dbo.ExpenseTracker'}</strong></div>
                <div><span>Claim source</span><strong>{uploadedRows ? 'Not included in workbook total' : 'dbo.Expense'}</strong></div>
                <div><span>Finance approved</span><strong>{formatCurrency(uploadedRows ? 0 : data?.claims.approved)}</strong></div>
                <div><span>Awaiting approval</span><strong>{formatCurrency(uploadedRows ? 0 : data?.claims.pending)}</strong></div>
              </div>
            </section>
          </div>
          {uploadedRows && <section className="expense-ops-panel"><div className="expense-ops-panel-head"><div><span>Local workbook preview</span><h2>First 100 imported lines</h2></div><span className="expense-ops-count">{formatNumber(uploadedRows.length)} rows</span></div><SpendLineTable rows={uploadedRows.slice(0, 100).map((row) => ({ ...row, segment: row.segment || '—', unit: '—', squad: '—', territory: row.territory || '—', fot: row.fot || '—', activity: row.activity || '—', product: row.product || '—', crop: row.crop || '—', vendor: row.vendor || '—' }))} /></section>}
        </>
      )}
    </div>
  )
}

function SpendReport() {
  const initialToday = formatLocalIsoDate()
  const initialYear = Number(initialToday.slice(0, 4))
  const initialMonth = Number(initialToday.slice(5, 7))
  const [mode, setMode] = useState('month')
  const [month, setMonth] = useState(initialMonth)
  const [year, setYear] = useState(initialYear)
  const [loaded, setLoaded] = useState({ mode: 'month', month: initialMonth, year: initialYear })
  const [fileName, setFileName] = useState('')
  const [uploadedSheets, setUploadedSheets] = useState([])
  const [uploadedRows, setUploadedRows] = useState(null)
  const [uploadError, setUploadError] = useState('')
  const [uploading, setUploading] = useState(false)
  const [exporting, setExporting] = useState(false)

  const query = useApiQuery(
    (signal) => expensesApi.report({
      year: loaded.year,
      month: loaded.mode === 'month' ? loaded.month : undefined,
      ytd: loaded.mode === 'ytd',
    }, signal),
    [loaded.year, loaded.month, loaded.mode],
  )

  const onFile = async (event) => {
    const file = event.target.files?.[0]
    event.target.value = ''
    if (!file) return
    setUploadError('')
    setUploading(true)
    try {
      if (/\.xls$/i.test(file.name)) {
        throw new Error('Legacy .xls files are not supported. Please save the workbook as .xlsx or .csv and try again.')
      }
      let sheets
      if (/\.csv$/i.test(file.name)) {
        sheets = [{ sheet: file.name, data: parseCsv(await file.text()) }]
      } else {
        const { default: readXlsxFile } = await import('read-excel-file/browser')
        const workbook = await readXlsxFile(file)
        sheets = Array.isArray(workbook?.[0]?.data)
          ? workbook
          : [{ sheet: file.name, data: Array.isArray(workbook?.[0]) ? workbook : [] }]
      }
      const parsed = mapUploadWorkbook(sheets)
      const rows = parsed.rows
      if (rows.length === 0) throw new Error('The file has no rows with a readable amount column.')
      setUploadedRows(rows)
      setFileName(file.name)
      setUploadedSheets(parsed.sheets)

      // Align the period controls with the month in the uploaded workbook.
      const monthCounts = new Map()
      for (const row of rows) {
        const key = String(row.date || '').slice(0, 7)
        if (/^\d{4}-\d{2}$/.test(key)) {
          monthCounts.set(key, (monthCounts.get(key) || 0) + 1)
        }
      }
      if (monthCounts.size > 0) {
        const [best] = [...monthCounts.entries()].sort((a, b) => b[1] - a[1])
        const [bestYear, bestMonth] = best[0].split('-').map(Number)
        if (bestYear && bestMonth) {
          setMode('month')
          setYear(bestYear)
          setMonth(bestMonth)
          setLoaded({ mode: 'month', month: bestMonth, year: bestYear })
        }
      }
    } catch (error) {
      setUploadError(error.message || 'This spreadsheet could not be read.')
    } finally {
      setUploading(false)
    }
  }

  const uploadedPeriodRows = useMemo(() => {
    if (!uploadedRows) return null
    const datedRows = uploadedRows.filter((row) => row.date)
    // If the workbook has no usable date column, keep all data visible and
    // tell the user that a date filter cannot be applied.
    if (datedRows.length === 0) {
      return { rows: uploadedRows, undatedCount: uploadedRows.length, dateFilterAvailable: false }
    }

    const startDate = loaded.mode === 'ytd'
      ? `${loaded.year}-01-01`
      : `${loaded.year}-${String(loaded.month).padStart(2, '0')}-01`
    const endDate = loaded.mode === 'ytd'
      ? `${loaded.year}-12-31`
      : new Date(Date.UTC(loaded.year, loaded.month, 0)).toISOString().slice(0, 10)
    const rows = datedRows.filter((row) => row.date >= startDate && row.date <= endDate)
    return {
      rows,
      undatedCount: uploadedRows.length - datedRows.length,
      dateFilterAvailable: true,
    }
  }, [uploadedRows, loaded])

  const uploaded = useMemo(() => {
    if (!uploadedRows) return null
    const aggregate = (key) => {
      const groups = new Map()
      for (const row of uploadedPeriodRows?.rows || []) {
        const label = String(row[key] || '').trim()
        if (!label) continue
        const current = groups.get(label) || { label, amount: 0, rows: 0 }
        current.amount += row.amount
        current.rows += 1
        groups.set(label, current)
      }
      return [...groups.values()].sort((a, b) => b.amount - a.amount)
    }
    const categories = aggregate('category')
    const segments = aggregate('segment')
    const squads = aggregate('squad')
    const territories = aggregate('territory')
    const particulars = aggregate('particular')
    const vendors = aggregate('vendor')
    const periodRows = uploadedPeriodRows?.rows || []
    return {
      totalSpend: periodRows.reduce((sum, row) => sum + row.amount, 0),
      rowCount: periodRows.length,
      fileRowCount: uploadedRows.length,
      undatedCount: uploadedPeriodRows?.undatedCount || 0,
      dateFilterAvailable: uploadedPeriodRows?.dateFilterAvailable ?? false,
      segmentAvailable: uploadedRows.some((row) => row.segmentAvailable),
      squadCount: new Set((uploadedPeriodRows?.rows || []).map((row) => row.squad).filter(Boolean)).size,
      territoryCount: new Set((uploadedPeriodRows?.rows || []).map((row) => row.territory).filter(Boolean)).size,
      categories,
      segments,
      squads,
      territories,
      particulars,
      vendors,
    }
  }, [uploadedRows, uploadedPeriodRows])

  const selectedPeriodLabel = loaded.mode === 'ytd'
      ? `YTD ${loaded.year}`
      : `${new Intl.DateTimeFormat('en-GB', { month: 'long' }).format(new Date(Date.UTC(loaded.year, loaded.month - 1, 1)))} ${loaded.year}`
  const periodLabel = selectedPeriodLabel
  const report = uploaded || query.data
  const totalSpend = report?.totalSpend || 0

  const exportReport = async () => {
    if (!report || exporting) return
    setExporting(true)
    try {
      await downloadReport(`spend-report-${periodLabel.replace(/\s+/g, '-').toLowerCase()}.xlsx`, {
        title: 'Spend Report',
        subtitle: periodLabel,
        columns: [28, 20, 20],
        sections: [
          { type: 'kpi', rows: [
            ['Total spend (₹)', intCell(report.totalSpend)],
            ['Squads', intCell(report.squadCount)],
            ['Territories', intCell(report.territoryCount)],
          ] },
          { type: 'table', title: 'By category', header: ['Category', 'Rows', 'Amount (₹)'], rows: report.categories.map((row) => [textCell(row.label), intCell(row.rows ?? row.count), intCell(row.amount)]) },
          { type: 'table', title: 'By segment', header: ['Segment', 'Rows', 'Amount (₹)'], rows: report.segments.map((row) => [textCell(row.label), intCell(row.rows ?? row.count), intCell(row.amount)]) },
          { type: 'table', title: 'By squad', header: ['Squad', 'Rows', 'Amount (₹)'], rows: report.squads.map((row) => [textCell(row.label), intCell(row.rows ?? row.count), intCell(row.amount)]) },
          { type: 'table', title: 'By territory', header: ['Territory', 'Rows', 'Amount (₹)'], rows: (report.territories || []).map((row) => [textCell(row.label), intCell(row.rows ?? row.count), intCell(row.amount)]) },
          { type: 'table', title: 'By particular', header: ['Particular', 'Rows', 'Amount (₹)'], rows: (report.particulars || []).map((row) => [textCell(row.label), intCell(row.rows ?? row.count), intCell(row.amount)]) },
          { type: 'table', title: 'Top vendors', header: ['Vendor', 'Rows', 'Amount (₹)'], rows: (report.vendors || []).map((row) => [textCell(row.label), intCell(row.rows ?? row.count), intCell(row.amount)]) },
        ],
      })
    } finally {
      setExporting(false)
    }
  }

  const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec']
  const maximum = (items) => Math.max(...items.map((item) => item.amount), 1)
  const reportBars = (items, { limit, scroll = false, tone = 'green' } = {}) => {
    const rows = limit ? items.slice(0, limit) : items
    const max = maximum(items)
    return (
      <div className={`spend-report-bars ${scroll ? 'is-scroll' : ''}`}>
        {rows.map((row, index) => (
          <div className="spend-report-bar-row" key={`${row.label}-${index}`}>
            <span className="spend-report-bar-label" title={row.label}>{row.label}</span>
            <i className={`spend-report-bar-track is-${tone}`}>
              <b style={{ width: `${Math.max((row.amount / max) * 100, 1)}%` }} />
            </i>
            <strong className="spend-report-bar-amount">{formatCurrency(row.amount)}</strong>
          </div>
        ))}
      </div>
    )
  }

  return (
    <div className="expense-ops-page spend-report-page">
      <header className="spend-report-head">
        <div className="spend-report-title">
          <span className="spend-report-icon"><FileSpreadsheet size={28} /></span>
          <div>
            <h1>Spend Report</h1>
            <p>Upload the LEAP spend Excel to visualise it</p>
          </div>
        </div>
        <div className="spend-report-file">
          {uploadedRows ? (
            <>
              <FileSpreadsheet size={16} />
              <span className="spend-report-file-name" title={fileName}>{fileName}</span>
              <span className="spend-report-file-rows">
                · {formatNumber(uploadedRows.length)} workbook rows
                {uploaded ? ` · ${formatNumber(uploaded.rowCount)} in period` : ''}
                {uploadedSheets.length > 1 ? ` · ${uploadedSheets.length} sheets` : ''}
              </span>
              {uploaded && <span className="spend-report-file-rows">· {formatNumber(uploaded.rowCount)} in period</span>}
              <label className="spend-report-replace">
                <FileSpreadsheet size={14} />
                {uploading ? 'Reading…' : 'Replace'}
                <input type="file" accept=".xlsx,.csv" onChange={onFile} disabled={uploading} />
              </label>
              <button
                type="button"
                className="spend-report-clear"
                onClick={() => { setUploadedRows(null); setFileName(''); setUploadedSheets([]); setUploadError('') }}
              >
                Clear
              </button>
            </>
          ) : (
            <label className="spend-report-replace">
              <FileSpreadsheet size={14} />
              {uploading ? 'Reading…' : 'Upload Excel'}
              <input type="file" accept=".xlsx,.csv" onChange={onFile} disabled={uploading} />
            </label>
          )}
        </div>
      </header>

      <div className="spend-report-period">
        <span className="spend-report-period-label">Period</span>
        <div className="expense-report-mode">
          <button type="button" className={mode === 'month' ? 'is-active' : ''} onClick={() => setMode('month')}>Month</button>
          <button type="button" className={mode === 'ytd' ? 'is-active' : ''} onClick={() => setMode('ytd')}>YTD</button>
        </div>
        {mode === 'month' && (
          <select value={month} onChange={(event) => setMonth(Number(event.target.value))} aria-label="Report month">
            {months.map((label, index) => <option key={label} value={index + 1}>{label}</option>)}
          </select>
        )}
        <select value={year} onChange={(event) => setYear(Number(event.target.value))} aria-label="Report year">
          {[2025, 2026, 2027].map((value) => <option key={value} value={value}>{value}</option>)}
        </select>
        <button type="button" className="expense-range-apply" onClick={() => setLoaded({ mode, month, year })}>
          <RefreshCw size={14} /> Load
        </button>
        <button type="button" className="expense-ops-export-button spend-report-export" onClick={exportReport} disabled={!report || exporting}>
          <Download size={14} />{exporting ? 'Preparing…' : 'Export'}
        </button>
      </div>
      <p className="expense-ops-local-note"><ShieldCheck size={13} />
        Uploaded files are read in this browser only.
      </p>
      {uploaded && (
        <p className="spend-report-filter-note">
          {uploaded.dateFilterAvailable
            ? `Showing ${formatNumber(uploaded.rowCount)} of ${formatNumber(uploaded.fileRowCount)} uploaded rows for ${periodLabel}.`
            : 'This workbook has no usable date column; all uploaded rows are shown.'}
          {uploaded.undatedCount > 0 && uploaded.dateFilterAvailable
            ? ` ${formatNumber(uploaded.undatedCount)} rows without a usable date are excluded.`
            : ''}
        </p>
      )}
      {uploadError && <div className="expense-report-error" role="alert">{uploadError}</div>}

      {query.error && !uploadedRows ? (
        <ErrorState error={query.error} onRetry={query.reload} title="Unable to load spend report" />
      ) : !report ? (
        <LoadingPanel label="Preparing the spend report…" />
      ) : totalSpend === 0 ? (
        <section className="expense-report-empty">
          <FileSpreadsheet size={34} />
          <h2>No spend found for {periodLabel}.</h2>
          <p>Upload an .xlsx or .csv workbook — columns like Squad, Territory, Category, Segment, Vendor, Amount, Tax, Total Amt. Or pick a period above and press Load.</p>
        </section>
      ) : (
        <>
          <section className="expense-report-kpis spend-report-kpis">
            <div className="is-total"><span>Total Spend</span><strong>{formatCurrency(totalSpend)}</strong></div>
            <div><span>Squads</span><strong>{formatNumber(report.squadCount)}</strong></div>
            <div><span>Territories</span><strong>{formatNumber(report.territoryCount)}</strong></div>
          </section>
          <div className="expense-report-panels spend-report-panels">
            <section className="expense-ops-panel spend-report-panel">
              <header className="spend-report-panel-head"><Tag size={18} /><h2>By category</h2></header>
              {report.categories.length === 0
                ? <p className="expense-ops-note">No category spend in this period.</p>
                : reportBars(report.categories, { scroll: true })}
            </section>
            <section className="expense-ops-panel spend-report-panel">
              <header className="spend-report-panel-head"><PieChart size={18} /><h2>By segment</h2></header>
              {report.segments.length === 0
                ? <p className="expense-ops-note">{uploaded && !report.segmentAvailable ? 'The uploaded workbook has no Segment column.' : 'No segment spend in this period.'}</p>
                : reportBars(report.segments, { scroll: true })}
            </section>
            <section className="expense-ops-panel spend-report-panel">
              <header className="spend-report-panel-head"><Network size={18} /><h2>By squad</h2></header>
              {report.squads.length === 0
                ? <p className="expense-ops-note">No squad spend in this period.</p>
                : reportBars(report.squads, { scroll: true })}
            </section>
            <section className="expense-ops-panel spend-report-panel">
              <header className="spend-report-panel-head"><MapPin size={18} /><h2>By territory</h2></header>
              {(report.territories || []).length === 0
                ? <p className="expense-ops-note">No territory spend in this period.</p>
                : reportBars(report.territories, { scroll: true })}
            </section>
            <section className="expense-ops-panel spend-report-panel">
              <header className="spend-report-panel-head"><ListChecks size={18} /><h2>By particular</h2></header>
              {(report.particulars || []).length === 0
                ? <p className="expense-ops-note">No particular spend in this period.</p>
                : reportBars(report.particulars, { scroll: true })}
            </section>
            <section className="expense-ops-panel spend-report-panel">
              <header className="spend-report-panel-head"><Store size={18} /><h2>Top vendors</h2></header>
              {(report.vendors || []).length === 0
                ? <p className="expense-ops-note">No vendor spend in this period.</p>
                : reportBars(report.vendors, { scroll: true, tone: 'orange' })}
            </section>
          </div>
        </>
      )}
    </div>
  )
}

function parseCsv(text) {
  const rows = []
  let row = []
  let cell = ''
  let quoted = false
  const source = text.replace(/^\uFEFF/, '')
  for (let i = 0; i < source.length; i += 1) {
    const char = source[i]
    if (char === '"') {
      if (quoted && source[i + 1] === '"') { cell += '"'; i += 1 } else quoted = !quoted
    } else if (char === ',' && !quoted) {
      row.push(cell); cell = ''
    } else if ((char === '\n' || char === '\r') && !quoted) {
      if (char === '\r' && source[i + 1] === '\n') i += 1
      row.push(cell); cell = ''
      if (row.some((value) => String(value).trim())) rows.push(row)
      row = []
    } else cell += char
  }
  row.push(cell)
  if (row.some((value) => String(value).trim())) rows.push(row)
  return rows
}

function mapUploadRows(grid) {
  if (!Array.isArray(grid) || grid.length < 2) return []

  const amountAliases = [
    'amount', 'splitamount', 'totalamount', 'totalamt', 'expenseamount',
    'amountinr', 'amountrs', 'amountin', 'totalspend', 'totalexpense',
    'totalexpenseamount', 'netamount', 'grossamount', 'claimamount',
    'spendamount', 'txnamount', 'total', 'value', 'spent', 'amt',
  ]
  const findColumnIn = (headers, ...aliases) =>
    headers.findIndex((header) =>
      aliases.includes(header)
      || header.includes('amount')
      || header === 'amt'
      || header === 'total'
      || header === 'spent'
      || header === 'spend'
      || header.startsWith('totalamt')
      || header.startsWith('totalexpense')
      || header.startsWith('totalspend'),
    )

  // The LEAP workbooks often have a title/period block above the real header.
  // Scan the first 30 rows instead of assuming the header is row 1.
  let headerIndex = -1
  let headers = []
  let amountIndex = -1
  let fallback = null
  const scanLimit = Math.min(grid.length, 30)
  for (let index = 0; index < scanLimit; index += 1) {
    const candidate = (grid[index] || []).map(normalizeHeader)
    const nonEmpty = candidate.filter(Boolean).length
    const found = findColumnIn(candidate, ...amountAliases)
    if (found < 0) continue
    if (nonEmpty >= 2) {
      headerIndex = index
      headers = candidate
      amountIndex = found
      break
    }
    if (!fallback) {
      fallback = { index, headers: candidate, amountIndex: found }
    }
  }
  if (headerIndex < 0 && fallback) {
    headerIndex = fallback.index
    headers = fallback.headers
    amountIndex = fallback.amountIndex
  }
  if (headerIndex < 0) {
    const firstRow = (grid[0] || [])
      .map((value) => String(value ?? '').trim())
      .filter(Boolean)
      .slice(0, 8)
      .join(' | ')
    throw new Error(
      `Could not find an Amount column in the first ${scanLimit} rows.`
      + (firstRow ? ` First row: ${firstRow}.` : '')
      + ' Expected a header like Amount, SplitAmount, ExpenseAmount, Total Amt or Total.',
    )
  }

  if (headers.includes('measure') && headers.includes('share')) {
    throw new Error(
      'This file is a generated Expense Dashboard report, not a LEAP spend workbook. '
      + 'Upload the source spend file with columns like Squad, Territory, Category, Vendor and Amount.',
    )
  }

  // Use exact matches for ordinary fields. The permissive amount matcher is
  // only for locating the amount column; otherwise an Amount header can be
  // incorrectly selected as Segment, Vendor or another missing field.
  const findColumn = (...aliases) => headers.findIndex((header) => aliases.includes(header))
  const totalAmountIndex = headers.findIndex((header) => [
    'totalamount', 'totalamt', 'totalspend', 'totalexpense',
    'totalexpenseamount', 'totalexpenseinr', 'totalamountinr',
    'netamount', 'grossamount',
  ].includes(header))
  if (totalAmountIndex >= 0) {
    amountIndex = totalAmountIndex
  }
  const dateIndex = findColumn('date', 'expensedate', 'dateofexpense', 'transactiondate', 'billdate')
  const monthIndex = findColumn('month', 'monthname')
  const monthYearIndex = findColumn('monthyear', 'period')
  const yearIndex = findColumn('year', 'financialyear')
  const categoryIndex = findColumn('category', 'expensecategory')
  const particularIndex = findColumn('particular', 'expenseparticular', 'particulars', 'item')
  const segmentIndex = findColumn('segment', 'businesssegment')
  const squadIndex = findColumn('squad', 'squadname', 'l3name')
  const territoryIndex = findColumn('territory', 'territoryname', 'l4name')
  const fotIndex = findColumn('fot', 'fieldofficer', 'fieldofficertag', 'l5name')
  const vendorIndex = findColumn('vendor', 'merchant', 'supplier')
  const activityIndex = findColumn('activity', 'activityname')
  const rows = []
  for (const source of grid.slice(headerIndex + 1)) {
    if (!Array.isArray(source) || !source.some((value) => String(value ?? '').trim())) {
      continue
    }
    const rawAmount = source[amountIndex]
    if (rawAmount === null || rawAmount === undefined || String(rawAmount).trim() === '') {
      continue
    }
    const amount = Number(String(rawAmount).replace(/[₹,\s]/g, ''))
    if (!Number.isFinite(amount)) continue
    const date = dateIndex >= 0
      ? normalizeUploadDate(source[dateIndex])
      : normalizeUploadMonthYear(
          monthYearIndex >= 0 ? source[monthYearIndex] : monthIndex >= 0 ? source[monthIndex] : '',
          yearIndex >= 0 ? source[yearIndex] : '',
        )
    const category = (categoryIndex >= 0 ? String(source[categoryIndex] ?? '').trim() : '')
      || (particularIndex >= 0 ? String(source[particularIndex] ?? '').trim() : '')
    const particular = particularIndex >= 0 ? String(source[particularIndex] ?? '').trim() : ''
    const segment = segmentIndex >= 0 ? String(source[segmentIndex] ?? '').trim() : ''
    const squad = squadIndex >= 0 ? String(source[squadIndex] ?? '').trim() : ''
    const territory = territoryIndex >= 0 ? String(source[territoryIndex] ?? '').trim() : ''
    const fot = fotIndex >= 0 ? String(source[fotIndex] ?? '').trim() : ''
    const vendor = vendorIndex >= 0 ? String(source[vendorIndex] ?? '').trim() : ''
    const activity = activityIndex >= 0 ? String(source[activityIndex] ?? '').trim() : ''

    // Spreadsheet total rows often have only a final amount and no date or
    // record dimensions. Their values duplicate the detail lines, so omit them.
    if (!date && !category && !particular && !segment
      && !squad && !territory && !fot && !vendor && !activity) {
      continue
    }

    rows.push({
      date,
      category: category || 'Unspecified',
      particular,
      segment,
      segmentAvailable: segmentIndex >= 0,
      squad,
      territory,
      fot,
      vendor,
      activity,
      amount,
    })
  }
  return rows
}

function normalizeHeader(value) {
  return String(value || '').trim().toLowerCase().replace(/[^a-z0-9]/g, '')
}

function mapUploadWorkbook(sheets) {
  const rows = []
  const importedSheets = []
  const sheetErrors = []

  for (const item of sheets || []) {
    const grid = Array.isArray(item?.data) ? item.data : []
    if (grid.length < 2) continue
    try {
      const sheetRows = mapUploadRows(grid)
      if (sheetRows.length > 0) {
        rows.push(...sheetRows)
        importedSheets.push(item.sheet || 'Sheet')
      }
    } catch (error) {
      sheetErrors.push({ sheet: item.sheet || 'Sheet', message: error.message || '' })
    }
  }

  if (rows.length === 0) {
    const dashboardError = sheetErrors.find((item) => item.message.includes('generated Expense Dashboard'))
    if (dashboardError) throw new Error(dashboardError.message)
    const names = sheetErrors.map((item) => item.sheet).filter(Boolean)
    throw new Error(
      names.length > 0
        ? `No worksheet contained spend rows with an Amount column. Checked: ${names.join(', ')}.`
        : 'The workbook has no spend rows with a readable amount column.',
    )
  }

  return { rows, sheets: importedSheets }
}

function normalizeUploadDate(value) {
  if (value instanceof Date && !Number.isNaN(value.getTime())) return value.toISOString().slice(0, 10)
  const text = String(value ?? '').trim()
  if (!text) return ''
  const iso = /^(\d{4})[-/](\d{1,2})[-/](\d{1,2})/.exec(text)
  if (iso) return `${iso[1]}-${String(iso[2]).padStart(2, '0')}-${String(iso[3]).padStart(2, '0')}`
  const dmy = /^(\d{1,2})[-/](\d{1,2})[-/](\d{4})/.exec(text)
  if (dmy) return `${dmy[3]}-${String(dmy[2]).padStart(2, '0')}-${String(dmy[1]).padStart(2, '0')}`
  return ''
}

function normalizeUploadMonthYear(monthValue, yearValue) {
  const directDate = normalizeUploadDate(monthValue)
  if (directDate) return directDate

  const monthText = String(monthValue ?? '').trim().toLowerCase()
  if (!monthText) return ''
  const yearMatch = String(yearValue ?? monthText).match(/(?:19|20)\d{2}/)
  const year = yearMatch?.[0]
  if (!year) return ''

  const monthNames = [
    'jan', 'feb', 'mar', 'apr', 'may', 'jun',
    'jul', 'aug', 'sep', 'oct', 'nov', 'dec',
  ]
  const numericMonth = /(?:^|\D)(\d{1,2})(?:\D|$)/.exec(monthText)?.[1]
  let month = numericMonth ? Number(numericMonth) : 0
  if (month < 1 || month > 12) {
    const nameIndex = monthNames.findIndex((name) => monthText.includes(name))
    month = nameIndex + 1
  }
  if (month < 1 || month > 12) return ''
  return `${year}-${String(month).padStart(2, '0')}-01`
}

export default function ExpenseWorkspaceViews({ activeTab, range, periodControls, scopeMode = 'finance' }) {
  if (activeTab === 'wallets') return <CashbookWallets range={range} scopeMode={scopeMode} />
  if (activeTab === 'spend-approvals') return <SpendApprovals range={range} periodControls={periodControls} />
  if (activeTab === 'expense-review') return <ExpenseReview range={range} periodControls={periodControls} />
  if (activeTab === 'expenses') return <ExpensesAnalysis range={range} />
  if (activeTab === 'report') return <SpendReport />
  return null
}
