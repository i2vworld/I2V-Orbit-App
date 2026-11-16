import { useEffect, useMemo, useState } from 'react'
import { createPortal } from 'react-dom'
import {
  CalendarDays,
  Inbox,
  RefreshCw,
  RotateCcw,
  ShieldCheck,
  X,
} from 'lucide-react'
import EmptyState from '../components/EmptyState'
import ErrorState from '../components/ErrorState'
import Pagination from '../components/Pagination'
import { attendanceApi } from '../api/client'
import { useApiQuery } from '../hooks/useApiQuery'
import { useDebouncedValue } from '../hooks/useDebouncedValue'
import { formatDdMmYyyy, formatNumber, pluralize } from '../utils/format'

const DEFAULT_PAGE_SIZE = 25

const EMPTY_FILTERS = {
  unit: '',
  squad: '',
  territory: '',
  fot: '',
  role: '',
  purpose: '',
  userId: '',
  employeeName: '',
  approvedBy: '',
  approvedDate: '',
  startDate: '',
  endDate: '',
}

const STATUS_TONES = {
  0: 'is-pending',
  1: 'is-supervisor',
  2: 'is-om',
  3: 'is-finance',
  4: 'is-rejected',
}

function LeaveStatusBadge({ record }) {
  const tone = STATUS_TONES[record.statusCode] || 'is-other'
  return (
    <span className={`leave-badge ${tone}`}>
      {record.statusLabel || 'Unknown'}
    </span>
  )
}

function LeaveTableSkeleton() {
  return (
    <tbody aria-label="Loading leave requests">
      {Array.from({ length: 7 }).map((_, index) => (
        <tr className="skeleton-row" key={index}>
          {Array.from({ length: 15 }).map((__, cellIndex) => (
            <td key={cellIndex}>
              <span
                className={`skeleton ${
                  cellIndex === 13 ? 'skeleton-pill' : 'skeleton-text'
                } ${cellIndex !== 2 && cellIndex !== 12 ? 'is-short' : ''}`}
              />
            </td>
          ))}
        </tr>
      ))}
    </tbody>
  )
}

function LeaveDetails({ row, onClose }) {
  useEffect(() => {
    const onKeyDown = (event) => {
      if (event.key === 'Escape') onClose()
    }
    window.addEventListener('keydown', onKeyDown)
    return () => window.removeEventListener('keydown', onKeyDown)
  }, [onClose])

  useEffect(() => {
    const previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      document.body.style.overflow = previousOverflow
    }
  }, [])

  const approvedBy = row.approvedByName || row.approvedById || '—'

  return createPortal(
    <div
      className="modal-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose()
      }}
    >
      <section
        className="record-modal leave-detail-modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="leave-detail-title"
      >
        <header className="record-modal-header">
          <div>
            <span className="eyebrow">Leave request detail</span>
            <h2 id="leave-detail-title">{row.employeeName || row.userId || 'Leave request'}</h2>
            <p>{row.userId || 'No employee ID'}</p>
          </div>
          <button
            type="button"
            className="icon-button"
            onClick={onClose}
            aria-label="Close leave details"
          >
            <X size={17} />
          </button>
        </header>

        <div className="record-modal-summary">
          <span>
            <small>Role</small>
            <strong>{row.roleName || '—'}</strong>
          </span>
          <span>
            <small>Unit</small>
            <strong>{row.unitName || '—'}</strong>
          </span>
          <span>
            <small>Squad</small>
            <strong>{row.squadName || '—'}</strong>
          </span>
          <span>
            <small>Leave days</small>
            <strong>{row.leaveDays || '—'}</strong>
          </span>
        </div>

        <div className="leave-detail-body">
          <div className="leave-detail-status">
            <LeaveStatusBadge record={row} />
            <span>
              <CalendarDays size={14} aria-hidden="true" />
              {formatDdMmYyyy(row.fromDate)} to {formatDdMmYyyy(row.toDate)}
            </span>
          </div>

          <dl className="leave-detail-grid">
            <div>
              <dt>Territory</dt>
              <dd>{row.territoryName || '—'}</dd>
            </div>
            <div>
              <dt>FOT</dt>
              <dd>{row.fotName || '—'}</dd>
            </div>
            <div>
              <dt>Purpose</dt>
              <dd>{row.purpose || '—'}</dd>
            </div>
            <div>
              <dt>Approved by</dt>
              <dd>
                {approvedBy}
                {row.approvedByName && row.approvedById ? (
                  <small>{row.approvedById}</small>
                ) : null}
              </dd>
            </div>
            <div>
              <dt>Approved on</dt>
              <dd>{formatDdMmYyyy(row.approvedDate)}</dd>
            </div>
            <div>
              <dt>Approval remarks</dt>
              <dd>{row.approvalRemarks || '—'}</dd>
            </div>
            <div className="is-wide">
              <dt>Employee remarks</dt>
              <dd>{row.remarks || '—'}</dd>
            </div>
          </dl>
        </div>

        <footer className="record-modal-footer">
          <span>
            <ShieldCheck size={14} aria-hidden="true" />
            Changes must be made in the source system.
          </span>
          <button type="button" className="button button-secondary button-small" onClick={onClose}>
            Close
          </button>
        </footer>
      </section>
    </div>,
    document.body,
  )
}

export default function LeavesPage() {
  const [filters, setFilters] = useState(EMPTY_FILTERS)
  const [status, setStatus] = useState('')
  const [page, setPage] = useState(0)
  const [pageSize, setPageSize] = useState(DEFAULT_PAGE_SIZE)
  const [refreshKey, setRefreshKey] = useState(0)
  const [selectedRow, setSelectedRow] = useState(null)
  const [lastSnapshot, setLastSnapshot] = useState({
    stats: {
      total: 0,
      notApprovedCount: 0,
      supervisorApprovedCount: 0,
      omApprovedCount: 0,
      financeApprovedCount: 0,
      rejectedCount: 0,
    },
    options: {
      units: [],
      squads: [],
      territories: [],
      fots: [],
      roles: [],
      purposes: [],
    },
    totalElements: 0,
  })

  const textFilters = useMemo(
    () => ({
      userId: filters.userId,
      employeeName: filters.employeeName,
      approvedBy: filters.approvedBy,
    }),
    [filters.userId, filters.employeeName, filters.approvedBy],
  )
  const debouncedTextFilters = useDebouncedValue(textFilters, 350)

  useEffect(() => {
    setPage(0)
  }, [
    filters.unit,
    filters.squad,
    filters.territory,
    filters.fot,
    filters.role,
    filters.purpose,
    filters.approvedDate,
    filters.startDate,
    filters.endDate,
    debouncedTextFilters,
    status,
    pageSize,
  ])

  const query = useApiQuery(
    (signal) =>
      attendanceApi.leaves(
        {
          unit: filters.unit,
          squad: filters.squad,
          territory: filters.territory,
          fot: filters.fot,
          role: filters.role,
          purpose: filters.purpose,
          userId: debouncedTextFilters.userId,
          employeeName: debouncedTextFilters.employeeName,
          approvedBy: debouncedTextFilters.approvedBy,
          approvedDate: filters.approvedDate,
          status,
          startDate: filters.startDate,
          endDate: filters.endDate,
          page,
          size: pageSize,
        },
        signal,
      ),
    [
      filters.unit,
      filters.squad,
      filters.territory,
      filters.fot,
      filters.role,
      filters.purpose,
      filters.approvedDate,
      filters.startDate,
      filters.endDate,
      debouncedTextFilters.userId,
      debouncedTextFilters.employeeName,
      debouncedTextFilters.approvedBy,
      status,
      page,
      pageSize,
      refreshKey,
    ],
  )

  useEffect(() => {
    if (!query.data) return
    setLastSnapshot({
      stats: query.data.stats,
      options: query.data.options,
      totalElements: query.data.totalElements,
    })
  }, [query.data])

  useEffect(() => {
    if (!query.data || query.loading) return
    const totalPages = query.data.totalPages || 0
    if (totalPages === 0 && page !== 0) {
      setPage(0)
    } else if (totalPages > 0 && page >= totalPages) {
      setPage(totalPages - 1)
    }
  }, [query.data, query.loading, page])

  const data = query.data
  const stats = data?.stats || lastSnapshot.stats
  const options = data?.options || lastSnapshot.options
  const records = data?.content || []
  const totalElements = data?.totalElements ?? lastSnapshot.totalElements
  const loading = query.loading

  const setFilter = (key, value) => {
    setFilters((current) => ({ ...current, [key]: value }))
  }

  const clearFilters = () => {
    setFilters(EMPTY_FILTERS)
    setStatus('')
    setPage(0)
  }

  const refresh = () => {
    setRefreshKey((key) => key + 1)
    if (query.error) query.reload()
  }

  const hasFilters = Boolean(
    filters.unit ||
      filters.squad ||
      filters.territory ||
      filters.fot ||
      filters.role ||
      filters.purpose ||
      filters.userId ||
      filters.employeeName ||
      filters.approvedBy ||
      filters.approvedDate ||
      filters.startDate ||
      filters.endDate ||
      status,
  )

  const statusTabs = [
    { value: '', label: 'All', count: stats.total, tone: 'is-all' },
    {
      value: '0',
      label: 'Not approved',
      count: stats.notApprovedCount,
      tone: 'is-not-approved',
    },
    {
      value: '1',
      label: 'Supervisor Approved',
      count: stats.supervisorApprovedCount,
      tone: 'is-supervisor',
    },
    {
      value: '2',
      label: 'OM Approved',
      count: stats.omApprovedCount,
      tone: 'is-om',
    },
    {
      value: '3',
      label: 'Finance Approved',
      count: stats.financeApprovedCount,
      tone: 'is-finance',
    },
    {
      value: '4',
      label: 'Rejected',
      count: stats.rejectedCount,
      tone: 'is-rejected',
    },
  ]

  const activeStatusLabel =
    statusTabs.find((tab) => tab.value === status)?.label || 'leave'
  const startIndex = page * pageSize

  return (
    <div className="attendance-workspace">
      <section className="queue-card" aria-labelledby="leaves-heading">
        <div className="queue-head">
          <div className="queue-heading">
            <span className="eyebrow">Attendance · leave register</span>
            <div className="queue-title-row">
              <h2 id="leaves-heading">Leaves</h2>
              <span className="queue-count is-muted">
                {pluralize(stats.total, 'request')}
              </span>
            </div>
            <p>
              Review leave requests, approval stages and approver details from the
              existing SQL Server leave table.
            </p>
          </div>

          <div className="queue-status-tabs leaves-status-tabs" role="group" aria-label="Leave status filter">
            {statusTabs.map((tab) => (
              <button
                key={tab.label}
                type="button"
                className={`queue-status-tab ${tab.tone} ${
                  status === tab.value ? 'is-active' : ''
                }`}
                onClick={() => setStatus(tab.value)}
                aria-pressed={status === tab.value}
              >
                <span>{tab.label}</span>
                <strong>{formatNumber(tab.count)}</strong>
              </button>
            ))}
          </div>
        </div>

        <div className="queue-toolbar">
          <label className="toolbar-field toolbar-field-date">
            <span>Leave period from</span>
            <input
              type="date"
              value={filters.startDate}
              max={filters.endDate || undefined}
              onChange={(event) => setFilter('startDate', event.target.value)}
            />
          </label>

          <label className="toolbar-field toolbar-field-date">
            <span>Leave period to</span>
            <input
              type="date"
              value={filters.endDate}
              min={filters.startDate || undefined}
              onChange={(event) => setFilter('endDate', event.target.value)}
            />
          </label>

          <div className="queue-toolbar-actions">
            <button
              type="button"
              className="text-button"
              onClick={clearFilters}
              disabled={!hasFilters}
            >
              <RotateCcw size={13} aria-hidden="true" />
              Clear filters
            </button>
            <button
              type="button"
              className="button button-secondary button-small"
              onClick={refresh}
              disabled={loading}
            >
              <RefreshCw size={14} className={loading ? 'is-spinning' : ''} aria-hidden="true" />
              Refresh
            </button>
          </div>
        </div>
      </section>

      <section className="records-card module-table-card">
        <div className="records-header">
          <div>
            <div className="records-title-row">
              <h2>Leave requests</h2>
              <span className="count-pill">
                {formatNumber(totalElements)} {totalElements === 1 ? 'request' : 'requests'}
              </span>
            </div>
            <p>
              {status
                ? `Showing ${activeStatusLabel} requests`
                : 'All leave requests stored in dbo.Leaves'}
            </p>
          </div>
          <div className="records-header-side">
            <span className="records-employee-pill">
              <ShieldCheck size={13} aria-hidden="true" />
              Data source: dbo.Leaves
            </span>
          </div>
        </div>

        {query.error ? (
          <div className="records-error-wrap">
            <ErrorState
              error={query.error}
              onRetry={query.reload}
              title="Unable to load leave requests"
            />
          </div>
        ) : null}

        <div className={`table-wrap ${loading ? 'is-loading' : ''}`}>
          {loading ? <div className="table-loading-bar" aria-hidden="true" /> : null}
          <table className="records-table leaves-table">
            <thead>
              <tr>
                <th>S No</th>
                <th>User id</th>
                <th>User name</th>
                <th>Role</th>
                <th>Unit</th>
                <th>Squad</th>
                <th>Territory</th>
                <th>FOT</th>
                <th>From</th>
                <th>To</th>
                <th>Purpose</th>
                <th>Approved by id</th>
                <th>Approved by name</th>
                <th>Leave status</th>
                <th>Approved date</th>
              </tr>
              <tr className="table-filter-row">
                <th aria-hidden="true" />
                <th>
                  <input
                    type="search"
                    aria-label="Search user ID"
                    placeholder="Search"
                    value={filters.userId}
                    onChange={(event) => setFilter('userId', event.target.value)}
                  />
                </th>
                <th>
                  <input
                    type="search"
                    aria-label="Search user name"
                    placeholder="Search"
                    value={filters.employeeName}
                    onChange={(event) => setFilter('employeeName', event.target.value)}
                  />
                </th>
                <th>
                  <select
                    aria-label="Filter by role"
                    value={filters.role}
                    onChange={(event) => setFilter('role', event.target.value)}
                  >
                    <option value="">All roles</option>
                    {options.roles.map((option) => (
                      <option key={option} value={option}>
                        {option}
                      </option>
                    ))}
                  </select>
                </th>
                <th>
                  <select
                    aria-label="Filter by unit"
                    value={filters.unit}
                    onChange={(event) => setFilter('unit', event.target.value)}
                  >
                    <option value="">All units</option>
                    {options.units.map((option) => (
                      <option key={option} value={option}>
                        {option}
                      </option>
                    ))}
                  </select>
                </th>
                <th>
                  <select
                    aria-label="Filter by squad"
                    value={filters.squad}
                    onChange={(event) => setFilter('squad', event.target.value)}
                  >
                    <option value="">All squads</option>
                    {options.squads.map((option) => (
                      <option key={option} value={option}>
                        {option}
                      </option>
                    ))}
                  </select>
                </th>
                <th>
                  <select
                    aria-label="Filter by territory"
                    value={filters.territory}
                    onChange={(event) => setFilter('territory', event.target.value)}
                  >
                    <option value="">All territories</option>
                    {options.territories.map((option) => (
                      <option key={option} value={option}>
                        {option}
                      </option>
                    ))}
                  </select>
                </th>
                <th>
                  <select
                    aria-label="Filter by FOT"
                    value={filters.fot}
                    onChange={(event) => setFilter('fot', event.target.value)}
                  >
                    <option value="">All FOTs</option>
                    {options.fots.map((option) => (
                      <option key={option} value={option}>
                        {option}
                      </option>
                    ))}
                  </select>
                </th>
                <th aria-hidden="true" />
                <th aria-hidden="true" />
                <th>
                  <select
                    aria-label="Filter by purpose"
                    value={filters.purpose}
                    onChange={(event) => setFilter('purpose', event.target.value)}
                  >
                    <option value="">All purposes</option>
                    {options.purposes.map((option) => (
                      <option key={option} value={option}>
                        {option}
                      </option>
                    ))}
                  </select>
                </th>
                <th colSpan={2}>
                  <input
                    type="search"
                    aria-label="Search approved by ID or name"
                    placeholder="Search approver ID or name"
                    value={filters.approvedBy}
                    onChange={(event) => setFilter('approvedBy', event.target.value)}
                  />
                </th>
                <th>
                  <select
                    aria-label="Filter leave status"
                    value={status}
                    onChange={(event) => setStatus(event.target.value)}
                  >
                    <option value="">All statuses</option>
                    {statusTabs.slice(1).map((tab) => (
                      <option key={tab.value} value={tab.value}>
                        {tab.label}
                      </option>
                    ))}
                  </select>
                </th>
                <th>
                  <input
                    type="date"
                    aria-label="Filter approved date"
                    value={filters.approvedDate}
                    onChange={(event) => setFilter('approvedDate', event.target.value)}
                  />
                </th>
              </tr>
            </thead>

            {query.loading && !data ? (
              <LeaveTableSkeleton />
            ) : (
              <tbody>
                {records.map((record, index) => (
                  <tr
                    key={record.id}
                    className="clickable-row"
                    tabIndex={0}
                    aria-label={`Open leave details for ${record.employeeName || record.userId}`}
                    onClick={() => setSelectedRow(record)}
                    onKeyDown={(event) => {
                      if (event.key === 'Enter' || event.key === ' ') {
                        event.preventDefault()
                        setSelectedRow(record)
                      }
                    }}
                  >
                    <td className="numeric-cell">{startIndex + index + 1}</td>
                    <td className="nowrap">{record.userId || '—'}</td>
                    <td>
                      <span className="table-primary">{record.employeeName || '—'}</span>
                    </td>
                    <td>{record.roleName || '—'}</td>
                    <td>{record.unitName || '—'}</td>
                    <td>{record.squadName || '—'}</td>
                    <td>{record.territoryName || '—'}</td>
                    <td>{record.fotName || '—'}</td>
                    <td className="nowrap">{formatDdMmYyyy(record.fromDate)}</td>
                    <td className="nowrap">{formatDdMmYyyy(record.toDate)}</td>
                    <td>{record.purpose || '—'}</td>
                    <td className="nowrap">{record.approvedById || '—'}</td>
                    <td>{record.approvedByName || '—'}</td>
                    <td>
                      <LeaveStatusBadge record={record} />
                    </td>
                    <td className="nowrap">{formatDdMmYyyy(record.approvedDate)}</td>
                  </tr>
                ))}
              </tbody>
            )}
          </table>
        </div>

        {!loading && !query.error && records.length === 0 ? (
          <EmptyState
            icon={Inbox}
            title="No leave requests match these filters"
            description="Try clearing the status, date range or text filters to see the full leave register."
          />
        ) : null}

        <Pagination
          page={page}
          size={pageSize}
          totalElements={totalElements}
          totalPages={data?.totalPages || 0}
          loading={loading}
          onPageChange={setPage}
          onPageSizeChange={setPageSize}
        />

        <p className="table-caption">
          Source data from <code>dbo.Leaves</code>. Dates use dd-MM-yyyy.
          Status labels map the stored workflow codes 0–4. Select a row to view
          remarks and approver details.
        </p>
      </section>

      {selectedRow ? (
        <LeaveDetails row={selectedRow} onClose={() => setSelectedRow(null)} />
      ) : null}
    </div>
  )
}
