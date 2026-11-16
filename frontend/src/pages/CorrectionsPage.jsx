import { useEffect, useMemo, useState } from 'react'
import { Inbox, RefreshCw, RotateCcw, ShieldCheck } from 'lucide-react'
import EmptyState from '../components/EmptyState'
import ErrorState from '../components/ErrorState'
import Pagination from '../components/Pagination'
import { attendanceApi } from '../api/client'
import { useApiQuery } from '../hooks/useApiQuery'
import { useDebouncedValue } from '../hooks/useDebouncedValue'
import { formatDdMmYyyy, formatNumber, pluralize } from '../utils/format'

const DEFAULT_PAGE_SIZE = 100

const EMPTY_FILTERS = {
  squad: '',
  territory: '',
  fot: '',
  requestedBy: '',
  reason: '',
  correctionDate: '',
  approvedBy: '',
}

function CorrectionTableSkeleton() {
  return (
    <tbody aria-label="Loading attendance corrections">
      {Array.from({ length: 7 }).map((_, index) => (
        <tr className="skeleton-row" key={index}>
          {Array.from({ length: 9 }).map((__, cellIndex) => (
            <td key={cellIndex}>
              <span
                className={`skeleton ${
                  cellIndex === 7 ? 'skeleton-pill' : 'skeleton-text'
                } ${cellIndex !== 3 && cellIndex !== 5 ? 'is-short' : ''}`}
              />
            </td>
          ))}
        </tr>
      ))}
    </tbody>
  )
}

function TicketStatus({ status }) {
  const normalized = String(status || '').toLowerCase()
  const className =
    normalized === 'new'
      ? 'is-new'
      : normalized === 'completed'
        ? 'is-completed'
        : 'is-other'
  return <span className={`ticket-badge ${className}`}>{status || 'Unknown'}</span>
}

export default function CorrectionsPage() {
  const [filters, setFilters] = useState(EMPTY_FILTERS)
  const [status, setStatus] = useState('')
  const [page, setPage] = useState(0)
  const [pageSize, setPageSize] = useState(DEFAULT_PAGE_SIZE)
  const [refreshKey, setRefreshKey] = useState(0)
  const [lastSnapshot, setLastSnapshot] = useState({
    stats: { total: 0, newCount: 0, completedCount: 0 },
    options: { squads: [], territories: [], fots: [] },
    totalElements: 0,
  })

  const textFilters = useMemo(
    () => ({
      requestedBy: filters.requestedBy,
      reason: filters.reason,
      approvedBy: filters.approvedBy,
    }),
    [filters.requestedBy, filters.reason, filters.approvedBy],
  )
  const debouncedTextFilters = useDebouncedValue(textFilters, 350)

  useEffect(() => {
    setPage(0)
  }, [
    filters.squad,
    filters.territory,
    filters.fot,
    filters.correctionDate,
    debouncedTextFilters,
    status,
    pageSize,
  ])

  const query = useApiQuery(
    (signal) =>
      attendanceApi.corrections(
        {
          squad: filters.squad,
          territory: filters.territory,
          fot: filters.fot,
          requestedBy: debouncedTextFilters.requestedBy,
          reason: debouncedTextFilters.reason,
          correctionDate: filters.correctionDate,
          approvedBy: debouncedTextFilters.approvedBy,
          status,
          page,
          size: pageSize,
        },
        signal,
      ),
    [
      filters.squad,
      filters.territory,
      filters.fot,
      filters.correctionDate,
      debouncedTextFilters.requestedBy,
      debouncedTextFilters.reason,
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
    filters.squad ||
      filters.territory ||
      filters.fot ||
      filters.requestedBy ||
      filters.reason ||
      filters.correctionDate ||
      filters.approvedBy ||
      status,
  )

  const statusTabs = [
    { value: '', label: 'All', count: stats.total, tone: 'is-all' },
    { value: 'New', label: 'New', count: stats.newCount, tone: 'is-new' },
    {
      value: 'Completed',
      label: 'Completed',
      count: stats.completedCount,
      tone: 'is-completed',
    },
  ]

  const startIndex = page * pageSize

  return (
    <div className="attendance-workspace">
      <section className="queue-card" aria-labelledby="corrections-heading">
        <div className="queue-head">
          <div className="queue-heading">
            <span className="eyebrow">Attendance · correction queue</span>
            <div className="queue-title-row">
              <h2 id="corrections-heading">Attendance Corrections</h2>
              <span className="queue-count is-red">
                {pluralize(stats.total, 'record')}
              </span>
            </div>
            <p>
              Review correction requests raised by field staff. The queue reflects the
              existing SQL Server ticket table.
            </p>
          </div>

          <div className="queue-status-tabs" role="group" aria-label="Ticket status filter">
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
            <span>Correction date</span>
            <input
              type="date"
              value={filters.correctionDate}
              onChange={(event) => setFilter('correctionDate', event.target.value)}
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
              <h2>Correction requests</h2>
              <span className="count-pill">
                {formatNumber(totalElements)} {totalElements === 1 ? 'request' : 'requests'}
              </span>
            </div>
            <p>
              {status
                ? `Showing ${status.toLowerCase()} requests`
                : 'New and completed requests from the legacy ticket table'}
            </p>
          </div>
          <div className="records-header-side">
            <span className="records-employee-pill">
              <ShieldCheck size={13} aria-hidden="true" />
              Data source: dbo.AttendenceTickets
            </span>
          </div>
        </div>

        {query.error ? (
          <div className="records-error-wrap">
            <ErrorState
              error={query.error}
              onRetry={query.reload}
              title="Unable to load correction requests"
            />
          </div>
        ) : null}

        <div className={`table-wrap ${loading ? 'is-loading' : ''}`}>
          {loading ? <div className="table-loading-bar" aria-hidden="true" /> : null}
          <table className="records-table records-table-wide corrections-table">
            <thead>
              <tr>
                <th>S No</th>
                <th>Squad</th>
                <th>Territory</th>
                <th>FOT</th>
                <th>Request by</th>
                <th>Reason</th>
                <th>Correction for date</th>
                <th>Approved by</th>
                <th>Ticket status</th>
              </tr>
              <tr className="table-filter-row">
                <th aria-hidden="true" />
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
                <th>
                  <input
                    type="search"
                    aria-label="Search request by"
                    placeholder="Search"
                    value={filters.requestedBy}
                    onChange={(event) => setFilter('requestedBy', event.target.value)}
                  />
                </th>
                <th>
                  <input
                    type="search"
                    aria-label="Search reason"
                    placeholder="Search"
                    value={filters.reason}
                    onChange={(event) => setFilter('reason', event.target.value)}
                  />
                </th>
                <th>
                  <input
                    type="date"
                    aria-label="Filter correction date"
                    value={filters.correctionDate}
                    onChange={(event) => setFilter('correctionDate', event.target.value)}
                  />
                </th>
                <th>
                  <input
                    type="search"
                    aria-label="Search approved by"
                    placeholder="Search"
                    value={filters.approvedBy}
                    onChange={(event) => setFilter('approvedBy', event.target.value)}
                  />
                </th>
                <th>
                  <select
                    aria-label="Filter ticket status"
                    value={status}
                    onChange={(event) => setStatus(event.target.value)}
                  >
                    <option value="">All statuses</option>
                    <option value="New">New</option>
                    <option value="Completed">Completed</option>
                  </select>
                </th>
              </tr>
            </thead>

            {query.loading && !data ? (
              <CorrectionTableSkeleton />
            ) : (
              <tbody>
                {records.map((record, index) => (
                  <tr key={record.id}>
                    <td className="numeric-cell">{startIndex + index + 1}</td>
                    <td>
                      <span className="table-primary">{record.squadName || '—'}</span>
                    </td>
                    <td>{record.territoryName || '—'}</td>
                    <td>{record.fotName || '—'}</td>
                    <td>
                      <div className="entity-cell">
                        <strong>{record.requesterName || record.requesterId || '—'}</strong>
                        {record.requesterName && record.requesterId ? (
                          <span>{record.requesterId}</span>
                        ) : null}
                      </div>
                    </td>
                    <td>
                      <span className="reason-text" title={record.reason || ''}>
                        {record.reason || '—'}
                      </span>
                    </td>
                    <td className="nowrap">{formatDdMmYyyy(record.correctionDate)}</td>
                    <td>
                      {record.approvedByName || record.approvedById ? (
                        <div className="entity-cell">
                          <strong>{record.approvedByName || record.approvedById}</strong>
                          {record.approvedByName && record.approvedById ? (
                            <span>{record.approvedById}</span>
                          ) : null}
                        </div>
                      ) : (
                        <span className="muted-text">Not approved</span>
                      )}
                    </td>
                    <td>
                      <TicketStatus status={record.status} />
                    </td>
                  </tr>
                ))}
              </tbody>
            )}
          </table>
        </div>

        {!loading && !query.error && records.length === 0 ? (
          <EmptyState
            icon={Inbox}
            title="No correction requests match these filters"
            description="Try clearing the status, date or text filters to see the full correction queue."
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
          Source data from <code>dbo.AttendenceTickets</code>. Ticket status values are
          displayed exactly as stored. Approved-by names are shown from the ticket record.
        </p>
      </section>
    </div>
  )
}
