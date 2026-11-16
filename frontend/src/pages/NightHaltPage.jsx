import { useEffect, useMemo, useState } from 'react'
import { createPortal } from 'react-dom'
import {
  ArrowLeft,
  Check,
  HelpCircle,
  Moon,
  Pencil,
  RefreshCw,
  RotateCcw,
  ShieldCheck,
} from 'lucide-react'
import EmptyState from '../components/EmptyState'
import ErrorState from '../components/ErrorState'
import Pagination from '../components/Pagination'
import { attendanceApi } from '../api/client'
import { useMeta } from '../context/MetaContext'
import { useApiQuery } from '../hooks/useApiQuery'
import { useDebouncedValue } from '../hooks/useDebouncedValue'
import {
  addIsoDays,
  endOfWeek,
  formatDate,
  formatDdMmYyyy,
  formatMonth,
  formatNumber,
  startOfWeek,
} from '../utils/format'

const DEFAULT_PAGE_SIZE = 25
const PRESENT_CATEGORIES = new Set(['present', 'half_day', 'in_progress'])

const EMPTY_FILTERS = {
  squad: '',
  territory: '',
  fot: '',
  userId: '',
  name: '',
}

function NightHaltSkeleton() {
  return (
    <tbody aria-label="Loading night halt records">
      {Array.from({ length: 7 }).map((_, index) => (
        <tr className="skeleton-row" key={index}>
          {Array.from({ length: 9 }).map((__, cellIndex) => (
            <td key={cellIndex}>
              <span
                className={`skeleton ${
                  cellIndex === 7 ? 'skeleton-pill' : 'skeleton-text'
                } ${cellIndex !== 4 && cellIndex !== 5 ? 'is-short' : ''}`}
              />
            </td>
          ))}
        </tr>
      ))}
    </tbody>
  )
}

function NightHaltDetailSkeleton() {
  return (
    <tbody aria-label="Loading attendance days">
      {Array.from({ length: 7 }).map((_, index) => (
        <tr className="skeleton-row" key={index}>
          {Array.from({ length: 5 }).map((__, cellIndex) => (
            <td key={cellIndex}>
              <span className={`skeleton skeleton-text ${cellIndex < 3 ? 'is-short' : ''}`} />
            </td>
          ))}
        </tr>
      ))}
    </tbody>
  )
}

function buildMonthOptions(latestDate, activeMonth) {
  if (!latestDate) return []
  const latest = new Date(`${latestDate}T00:00:00Z`)
  const options = []
  for (let index = 0; index < 15; index += 1) {
    const date = new Date(
      Date.UTC(latest.getUTCFullYear(), latest.getUTCMonth() - index, 1),
    )
    const value = date.toISOString().slice(0, 7)
    options.push({ value, label: formatMonth(value) })
  }
  if (activeMonth && !options.some((option) => option.value === activeMonth)) {
    options.unshift({ value: activeMonth, label: formatMonth(activeMonth) })
  }
  return options
}

function formatDayLabel(isoDate) {
  const date = new Date(`${isoDate}T00:00:00Z`)
  if (Number.isNaN(date.getTime())) return '—'
  return date
    .toLocaleDateString('en-US', { weekday: 'short', timeZone: 'UTC' })
    .toUpperCase()
}

function normalizeId(value) {
  return String(value || '')
    .trim()
    .toLowerCase()
}

function buildDetailRows(range, employee, records) {
  if (!range || !employee) return []

  const haltDates = new Set(employee.haltDates || [])
  const recordsByDate = new Map()
  const employeeId = normalizeId(employee.userId)

  records.forEach((record) => {
    if (!record?.attendanceDate) return
    const recordId = normalizeId(record.employeeId)
    if (employeeId && recordId && employeeId !== recordId) return
    const dateKey = String(record.attendanceDate).slice(0, 10)
    if (!recordsByDate.has(dateKey)) recordsByDate.set(dateKey, record)
  })

  const rows = []
  let cursor = range.startDate
  while (cursor && cursor <= range.endDate) {
    const record = recordsByDate.get(cursor)
    const marked = haltDates.has(cursor)
    const category = record?.statusCategory || ''
    const present = PRESENT_CATEGORIES.has(category)
    rows.push({
      date: cursor,
      day: formatDayLabel(cursor),
      statusLabel: record
        ? record.statusLabel || record.status || '—'
        : 'No record',
      category,
      marked,
      eligible: !marked && present,
    })
    cursor = addIsoDays(cursor, 1)
  }
  return rows
}

function NightHaltConfirmModal({ date, onCancel, onConfirm }) {
  useEffect(() => {
    const onKeyDown = (event) => {
      if (event.key === 'Escape') onCancel()
    }
    window.addEventListener('keydown', onKeyDown)
    return () => window.removeEventListener('keydown', onKeyDown)
  }, [onCancel])

  return createPortal(
    <div
      className="modal-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onCancel()
      }}
    >
      <section
        className="record-modal night-halt-confirm-modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="night-halt-confirm-title"
      >
        <div className="night-halt-confirm-header">
          <span className="night-halt-confirm-icon" aria-hidden="true">
            <HelpCircle size={22} />
          </span>
          <h2 id="night-halt-confirm-title">Confirm Night Halt</h2>
        </div>
        <div className="night-halt-confirm-body">
          <p>Do you want to mark Night Halt for {formatDate(date)}?</p>
        </div>
        <footer className="night-halt-confirm-footer">
          <button type="button" className="button button-secondary" onClick={onCancel}>
            Cancel
          </button>
          <button type="button" className="button button-primary" onClick={onConfirm}>
            Mark
          </button>
        </footer>
      </section>
    </div>,
    document.body,
  )
}

function NightHaltDetailView({
  employee,
  range,
  rows,
  filter,
  onFilterChange,
  loading,
  error,
  onRetry,
  onBack,
  markNotice,
  onMark,
}) {
  const markedCount = rows.filter((row) => row.marked).length
  const unmarkedCount = rows.filter((row) => row.eligible).length
  const filteredRows = rows.filter((row) => {
    if (filter === 'marked') return row.marked
    if (filter === 'unmarked') return row.eligible
    return true
  })

  const statusTone = (row) => {
    if (row.category === 'absent') return 'is-absent'
    if (row.category === 'not_marked') return 'is-not-marked'
    return ''
  }

  return (
    <div className="attendance-workspace night-halt-detail-workspace">
      <section className="night-halt-detail-card" aria-labelledby="night-halt-detail-name">
        <header className="night-halt-detail-head">
          <button
            type="button"
            className="button button-secondary button-small night-halt-back-button"
            onClick={onBack}
          >
            <ArrowLeft size={15} aria-hidden="true" />
            Back
          </button>

          <div className="night-halt-employee">
            <strong id="night-halt-detail-name">
              {employee.employeeName}
              {employee.userId ? ` (${employee.userId})` : ''}
            </strong>
            <span>{employee.squadName || employee.unitName || '—'}</span>
          </div>

          <div className="night-halt-detail-filters" aria-label="Night halt date filters">
            <span className="night-halt-filter-label">Filters:</span>
            <button
              type="button"
              className={`night-halt-filter-chip ${filter === 'all' ? 'is-active' : ''}`}
              onClick={() => onFilterChange('all')}
              aria-pressed={filter === 'all'}
            >
              All <strong>{rows.length}</strong>
            </button>
            <button
              type="button"
              className={`night-halt-filter-chip ${filter === 'marked' ? 'is-active' : ''}`}
              onClick={() => onFilterChange('marked')}
              aria-pressed={filter === 'marked'}
            >
              Marked <strong>{markedCount}</strong>
            </button>
            <button
              type="button"
              className={`night-halt-filter-chip ${filter === 'unmarked' ? 'is-active' : ''}`}
              onClick={() => onFilterChange('unmarked')}
              aria-pressed={filter === 'unmarked'}
            >
              Unmarked <strong>{unmarkedCount}</strong>
            </button>
          </div>

          <div className="night-halt-detail-total">
            <span className="night-halt-total-badge">{markedCount}</span>
            <span>
              night halts / {rows.length} {rows.length === 1 ? 'day' : 'days'}
            </span>
          </div>
        </header>

        {markNotice ? (
          <div className="night-halt-notice" role="status">
            <ShieldCheck size={16} aria-hidden="true" />
            <span>
              Night halt marking is not enabled in this workspace. No change was saved.
            </span>
          </div>
        ) : null}

        {error ? (
          <div className="records-error-wrap">
            <ErrorState
              error={error}
              onRetry={onRetry}
              title="Unable to load attendance days"
            />
          </div>
        ) : (
          <div className={`table-wrap ${loading ? 'is-loading' : ''}`}>
            {loading ? <div className="table-loading-bar" aria-hidden="true" /> : null}
            <table className="records-table night-halt-detail-table">
              <thead>
                <tr>
                  <th>S No</th>
                  <th>Date</th>
                  <th>Day</th>
                  <th>Attendance Status</th>
                  <th>Action</th>
                </tr>
              </thead>
              {loading ? (
                <NightHaltDetailSkeleton />
              ) : (
                <tbody>
                  {filteredRows.map((row, index) => (
                    <tr key={row.date}>
                      <td className="numeric-cell">{index + 1}</td>
                      <td>{formatDate(row.date)}</td>
                      <td>
                        <span
                          className={`night-halt-day-cell ${
                            row.day === 'SUN' ? 'is-sunday' : ''
                          }`}
                        >
                          {row.day}
                        </span>
                      </td>
                      <td className={statusTone(row)}>{row.statusLabel}</td>
                      <td>
                        {row.marked ? (
                          <span className="night-halt-marked-pill">
                            <Check size={13} aria-hidden="true" />
                            Marked
                          </span>
                        ) : row.eligible ? (
                          <button
                            type="button"
                            className="night-halt-mark-button"
                            onClick={() => onMark(row.date)}
                          >
                            <Moon size={14} aria-hidden="true" />
                            Mark Night Halt
                          </button>
                        ) : (
                          <span className="muted-text">—</span>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              )}
            </table>
          </div>
        )}

        {!loading && !error && filteredRows.length === 0 ? (
          <EmptyState
            icon={Moon}
            title="No dates match this filter"
            description="Choose another filter to see the dates in this period."
          />
        ) : null}
      </section>

      <p className="table-caption night-halt-detail-caption">
        Attendance statuses are read from <code>dbo.Attendence</code> for{' '}
        {formatDdMmYyyy(range.startDate)} → {formatDdMmYyyy(range.endDate)}. Night halt
        flags are read from <code>dbo.Attendence.NightHalt</code>. This workspace never
        writes to the source table.
      </p>
    </div>
  )
}

export default function NightHaltPage() {
  const {
    meta,
    loading: metaLoading,
    error: metaError,
    reload: reloadMeta,
  } = useMeta()

  const [range, setRange] = useState(null)
  const [rangeInitialized, setRangeInitialized] = useState(false)
  const [filters, setFilters] = useState(EMPTY_FILTERS)
  const debouncedFilters = useDebouncedValue(filters, 350)
  const [page, setPage] = useState(0)
  const [pageSize, setPageSize] = useState(DEFAULT_PAGE_SIZE)
  const [refreshKey, setRefreshKey] = useState(0)
  const [selectedEmployee, setSelectedEmployee] = useState(null)
  const [detailFilter, setDetailFilter] = useState('all')
  const [confirmDate, setConfirmDate] = useState(null)
  const [markNotice, setMarkNotice] = useState(false)
  const [lastSnapshot, setLastSnapshot] = useState({
    options: { squads: [], territories: [], fots: [] },
    totalElements: 0,
    employeesWithHalts: 0,
    totalHaltDays: 0,
  })

  useEffect(() => {
    if (!meta || rangeInitialized) return
    if (!meta.latestDate) {
      setRangeInitialized(true)
      return
    }
    setRange({
      startDate: startOfWeek(meta.latestDate),
      endDate: endOfWeek(meta.latestDate),
    })
    setRangeInitialized(true)
  }, [meta, rangeInitialized])

  useEffect(() => {
    setPage(0)
  }, [
    range?.startDate,
    range?.endDate,
    debouncedFilters,
    pageSize,
  ])

  const query = useApiQuery(
    (signal) =>
      attendanceApi.nightHalt(
        {
          squad: debouncedFilters.squad,
          territory: debouncedFilters.territory,
          fot: debouncedFilters.fot,
          userId: debouncedFilters.userId,
          name: debouncedFilters.name,
          startDate: range?.startDate,
          endDate: range?.endDate,
          page,
          size: pageSize,
        },
        signal,
      ),
    [
      range?.startDate,
      range?.endDate,
      debouncedFilters.squad,
      debouncedFilters.territory,
      debouncedFilters.fot,
      debouncedFilters.userId,
      debouncedFilters.name,
      page,
      pageSize,
      refreshKey,
    ],
    { enabled: Boolean(range?.startDate && range?.endDate) },
  )

  const detailQuery = useApiQuery(
    (signal) =>
      attendanceApi.records(
        {
          startDate: range?.startDate,
          endDate: range?.endDate,
          search: selectedEmployee?.userId,
          page: 0,
          size: 200,
        },
        signal,
      ),
    [
      range?.startDate,
      range?.endDate,
      selectedEmployee?.userId,
    ],
    { enabled: Boolean(range && selectedEmployee) },
  )

  useEffect(() => {
    if (!query.data) return
    setLastSnapshot({
      options: query.data.options,
      totalElements: query.data.totalElements,
      employeesWithHalts: query.data.employeesWithHalts,
      totalHaltDays: query.data.totalHaltDays,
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
  const records = data?.content || []
  const totalElements = data?.totalElements ?? lastSnapshot.totalElements
  const loading = query.loading || metaLoading
  const activeMonth = range?.startDate ? range.startDate.slice(0, 7) : ''
  const monthOptions = useMemo(
    () => buildMonthOptions(meta?.latestDate, activeMonth),
    [meta?.latestDate, activeMonth],
  )
  const startIndex = page * pageSize

  const detailRows = useMemo(
    () =>
      buildDetailRows(
        range,
        selectedEmployee,
        detailQuery.data?.content || [],
      ),
    [range, selectedEmployee, detailQuery.data],
  )

  const setFilter = (key, value) => {
    setFilters((current) => ({ ...current, [key]: value }))
  }

  const changeMonth = (monthKey) => {
    if (!monthKey) return
    const [year, month] = monthKey.split('-').map(Number)
    const monthEnd = new Date(Date.UTC(year, month, 0)).toISOString().slice(0, 10)
    const anchor = meta?.latestDate && monthEnd > meta.latestDate
      ? meta.latestDate
      : monthEnd
    setRange({
      startDate: startOfWeek(anchor),
      endDate: endOfWeek(anchor),
    })
    setPage(0)
  }

  const clearFilters = () => {
    setFilters(EMPTY_FILTERS)
    setPage(0)
  }

  const refresh = () => {
    setRefreshKey((key) => key + 1)
    if (query.error) query.reload()
    if (metaError) reloadMeta()
  }

  const openDetail = (employee) => {
    setSelectedEmployee(employee)
    setDetailFilter('all')
    setConfirmDate(null)
    setMarkNotice(false)
  }

  const closeDetail = () => {
    setSelectedEmployee(null)
    setConfirmDate(null)
    setMarkNotice(false)
  }

  const confirmMark = () => {
    setConfirmDate(null)
    setMarkNotice(true)
  }

  const hasFilters = Object.values(filters).some(Boolean)

  if (metaError && !meta) {
    return (
      <div className="attendance-state-card">
        <ErrorState
          error={metaError}
          onRetry={reloadMeta}
          title="Unable to connect to the attendance database"
        />
      </div>
    )
  }

  if (!range) {
    return (
      <div className="page-loading">
        <span className="loading-mark">
          <Moon size={23} className="is-spinning" />
        </span>
        <strong>Loading night halt workspace</strong>
        <p>Finding the latest recorded week in the attendance table…</p>
      </div>
    )
  }

  if (!meta?.latestDate) {
    return (
      <div className="attendance-state-card">
        <EmptyState
          icon={Moon}
          title="No night halt data available"
          description="The attendance table does not contain any dated records."
        />
      </div>
    )
  }

  if (selectedEmployee) {
    return (
      <>
        <NightHaltDetailView
          employee={selectedEmployee}
          range={range}
          rows={detailRows}
          filter={detailFilter}
          onFilterChange={setDetailFilter}
          loading={detailQuery.loading}
          error={detailQuery.error}
          onRetry={detailQuery.reload}
          onBack={closeDetail}
          markNotice={markNotice}
          onMark={setConfirmDate}
        />
        {confirmDate ? (
          <NightHaltConfirmModal
            date={confirmDate}
            onCancel={() => setConfirmDate(null)}
            onConfirm={confirmMark}
          />
        ) : null}
      </>
    )
  }

  return (
    <div className="attendance-workspace night-halt-workspace">
      <section className="queue-card night-halt-list-card" aria-labelledby="night-halt-heading">
        <div className="night-halt-list-head">
          <div className="night-halt-title-row">
            <h2 id="night-halt-heading">Night Halt</h2>
            <span className="night-halt-count-pill">{formatNumber(totalElements)}</span>
            <span className="night-halt-records-label">records</span>
          </div>

          <div className="night-halt-period-controls">
            <label className="toolbar-field toolbar-field-month">
              <span>Month *</span>
              <select
                value={activeMonth}
                onChange={(event) => changeMonth(event.target.value)}
              >
                {monthOptions.map((option) => (
                  <option key={option.value} value={option.value}>
                    {option.label}
                  </option>
                ))}
              </select>
            </label>

            <span className="night-halt-range-chip">
              {formatDdMmYyyy(range.startDate)}
              <span aria-hidden="true">→</span>
              {formatDdMmYyyy(range.endDate)}
            </span>

            <div className="night-halt-quick-actions">
              <button
                type="button"
                className="icon-button"
                onClick={clearFilters}
                disabled={!hasFilters}
                aria-label="Clear night halt filters"
                title="Clear filters"
              >
                <RotateCcw size={14} />
              </button>
              <button
                type="button"
                className="icon-button"
                onClick={refresh}
                disabled={loading}
                aria-label="Refresh night halt records"
                title="Refresh"
              >
                <RefreshCw size={14} className={loading ? 'is-spinning' : ''} />
              </button>
            </div>
          </div>
        </div>
      </section>

      <section className="records-card module-table-card night-halt-list-table-card">
        {query.error ? (
          <div className="records-error-wrap">
            <ErrorState
              error={query.error}
              onRetry={query.reload}
              title="Unable to load night halt records"
            />
          </div>
        ) : null}

        <div className={`table-wrap ${loading ? 'is-loading' : ''}`}>
          {loading ? <div className="table-loading-bar" aria-hidden="true" /> : null}
          <table className="records-table records-table-wide night-halt-table">
            <thead>
              <tr>
                <th>S No</th>
                <th>Squad</th>
                <th>Territory</th>
                <th>FOT</th>
                <th>User ID</th>
                <th>Name</th>
                <th>Role</th>
                <th>Night Halt</th>
                <th>Actions</th>
              </tr>
              <tr className="table-filter-row">
                <th aria-hidden="true" />
                <th>
                  <input
                    type="search"
                    aria-label="Search night halt by squad"
                    placeholder="Search"
                    value={filters.squad}
                    onChange={(event) => setFilter('squad', event.target.value)}
                  />
                </th>
                <th>
                  <input
                    type="search"
                    aria-label="Search night halt by territory"
                    placeholder="Search"
                    value={filters.territory}
                    onChange={(event) => setFilter('territory', event.target.value)}
                  />
                </th>
                <th>
                  <input
                    type="search"
                    aria-label="Search night halt by FOT"
                    placeholder="Search"
                    value={filters.fot}
                    onChange={(event) => setFilter('fot', event.target.value)}
                  />
                </th>
                <th>
                  <input
                    type="search"
                    aria-label="Search night halt by user ID"
                    placeholder="Search"
                    value={filters.userId}
                    onChange={(event) => setFilter('userId', event.target.value)}
                  />
                </th>
                <th>
                  <input
                    type="search"
                    aria-label="Search night halt by name"
                    placeholder="Search"
                    value={filters.name}
                    onChange={(event) => setFilter('name', event.target.value)}
                  />
                </th>
                <th aria-hidden="true" />
                <th aria-hidden="true" />
                <th aria-hidden="true" />
              </tr>
            </thead>

            {query.loading && !data ? (
              <NightHaltSkeleton />
            ) : (
              <tbody>
                {records.map((record, index) => (
                  <tr key={record.userId}>
                    <td className="numeric-cell">{startIndex + index + 1}</td>
                    <td>
                      <span className="table-primary">{record.squadName || '—'}</span>
                    </td>
                    <td>{record.territoryName || '—'}</td>
                    <td>{record.fotName || '—'}</td>
                    <td>
                      <span className="mono-text">{record.userId}</span>
                    </td>
                    <td>
                      <div className="entity-cell">
                        <strong>{record.employeeName}</strong>
                        {record.unitName ? <span>{record.unitName}</span> : null}
                      </div>
                    </td>
                    <td>
                      <span
                        className="muted-text"
                        title="Role is not present in dbo.Attendence"
                      >
                        —
                      </span>
                    </td>
                    <td>
                      <span
                        className={`halt-count ${
                          record.nightHaltDays > 0 ? 'has-halts' : ''
                        }`}
                      >
                        <strong>{record.nightHaltDays}</strong>
                      </span>
                    </td>
                    <td>
                      <button
                        type="button"
                        className="icon-button night-halt-action-button"
                        onClick={() => openDetail(record)}
                        aria-label={`Open night halt dates for ${record.employeeName}`}
                        title="View and mark dates"
                      >
                        <Pencil size={15} />
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            )}
          </table>
        </div>

        {!loading && !query.error && records.length === 0 ? (
          <EmptyState
            icon={Moon}
            title="No night halts match this week and filters"
            description="Try another week or clear the squad, territory, FOT or employee filters."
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
          Weekly view derived from <code>dbo.Attendence.NightHalt</code>. Role information
          is not stored in this export, so it is shown as a dash. This workspace never
          writes to the source table.
        </p>
      </section>
    </div>
  )
}
