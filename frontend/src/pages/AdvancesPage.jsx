import { useEffect, useMemo, useState } from 'react'
import {
  ArrowRight,
  ChevronLeft,
  ChevronRight,
  MapPin,
  Plus,
  Search,
  Wallet,
} from 'lucide-react'
import { Link, useNavigate } from 'react-router-dom'
import EmptyState from '../components/EmptyState'
import ErrorState from '../components/ErrorState'
import { advancesApi } from '../api/client'
import {
  canCreateAdvances,
  isAdminRole,
  isAdvanceApproverRole,
  isFinanceRole,
} from '../auth/roles'
import { useAuth } from '../context/AuthContext'
import { useApiQuery } from '../hooks/useApiQuery'
import {
  ADVANCE_STATUS_OPTIONS,
  advanceEventDateLabel,
  advanceStatusClass,
  advanceStatusDescription,
  advanceStatusLabel,
  formatAdvanceDateTime,
  formatAdvanceMoney,
} from '../utils/advances'
import '../styles-advances.css'

const PAGE_SIZE = 25

const SCOPE_CARDS = [
  { key: 'mine', countKey: 'myEvents', label: 'My events', note: 'Raised by you or paid to you' },
  { key: 'pendingApproval', countKey: 'pendingMyApproval', label: 'Pending my approval', note: 'Waiting for your decision' },
  { key: 'toDisburse', countKey: 'toDisburse', label: 'To disburse', note: 'Approved, not fully paid out' },
  { key: 'toReview', countKey: 'toReview', label: 'To review', note: 'Settlements to check and close' },
  { key: 'all', countKey: 'allEvents', label: 'All events', note: 'Everything in your area' },
]

function AdvancesSkeleton() {
  return (
    <div className="adv-loading-panel" role="status">
      <span className="adv-spinner" />
      Reading advance events…
    </div>
  )
}

export default function AdvancesPage() {
  const { user } = useAuth()
  const navigate = useNavigate()
  const canCreate = canCreateAdvances(user?.role)
  const isApprover = isAdvanceApproverRole(user?.role)
  const isFinance = isFinanceRole(user?.role)
  const isAdmin = isAdminRole(user?.role)
  const approverLabel = user?.role || 'Approver'
  const [scope, setScope] = useState(() =>
    isFinance ? 'toDisburse' : isApprover ? 'pendingApproval' : 'mine',
  )
  const [searchInput, setSearchInput] = useState('')
  const [search, setSearch] = useState('')
  const [status, setStatus] = useState('')
  const [fotId, setFotId] = useState('')
  const [fromDate, setFromDate] = useState('')
  const [toDate, setToDate] = useState('')
  const [page, setPage] = useState(1)

  useEffect(() => {
    const timer = window.setTimeout(() => setSearch(searchInput.trim()), 350)
    return () => window.clearTimeout(timer)
  }, [searchInput])

  useEffect(() => {
    setPage(1)
  }, [scope, search, status, fotId, fromDate, toDate])

  const countsQuery = useApiQuery(
    (signal) => advancesApi.counts(signal),
    [],
    { globalLoading: false },
  )
  const locationsQuery = useApiQuery(
    (signal) => advancesApi.locations(signal),
    [],
    { globalLoading: false },
  )
  const listQuery = useApiQuery(
    (signal) =>
      advancesApi.list(
        {
          scope,
          statuses: status ? [status] : undefined,
          fotId: fotId || undefined,
          fromDate: fromDate || undefined,
          toDate: toDate || undefined,
          search: search || undefined,
          page,
          pageSize: PAGE_SIZE,
        },
        signal,
      ),
    [scope, status, fotId, fromDate, toDate, search, page],
    { globalLoading: false },
  )

  const counts = countsQuery.data
  const pageData = listQuery.data
  const items = pageData?.items || []
  const total = Number(pageData?.totalCount) || 0
  const totalPages = Math.max(Math.ceil(total / PAGE_SIZE), 1)
  const locations = locationsQuery.data || []
  const filtered = useMemo(
    () => Boolean(search || status || fotId || fromDate || toDate),
    [search, status, fotId, fromDate, toDate],
  )

  const clearFilters = () => {
    setSearchInput('')
    setSearch('')
    setStatus('')
    setFotId('')
    setFromDate('')
    setToDate('')
  }

  const activeScope = SCOPE_CARDS.find((card) => card.key === scope) || SCOPE_CARDS[0]

  return (
    <div className="adv-page">
      <header className="adv-page-head">
        <div className="adv-page-head-copy">
          <span className="adv-kicker"><Wallet size={14} /> Field operations</span>
          <h1>Event advances</h1>
          <p>
            Cash advances for field events, from request and approval to vendor payments and settlement.
          </p>
        </div>
        <div className="adv-page-head-actions">
          {canCreate ? (
            <button
              type="button"
              className="adv-btn adv-btn-primary"
              onClick={() => navigate('/advances/new')}
            >
              <Plus size={17} />
              New advance event
            </button>
          ) : (
            <span className="adv-role-note">
              {isApprover
                ? `${approverLabel} - approve events waiting for your decision.`
                : isFinance
                  ? 'Finance - disburse approved events and close settlements.'
                  : isAdmin
                    ? 'Admin - view-only access to advance events.'
                    : 'View and track advance events.'}
            </span>
          )}
        </div>
      </header>

      <section className="adv-scope-grid" aria-label="Advance event scopes">
        {SCOPE_CARDS.map((card) => {
          const count = counts ? Number(counts[card.countKey]) || 0 : null
          return (
            <button
              key={card.key}
              type="button"
              className={`adv-scope-card ${scope === card.key ? 'is-active' : ''}`}
              onClick={() => setScope(card.key)}
              aria-pressed={scope === card.key}
            >
              <span className="adv-scope-label">{card.label}</span>
              <strong>{count === null ? '—' : count}</strong>
              <small>{card.note}</small>
            </button>
          )
        })}
      </section>

      <section className="adv-filters" aria-label="Advance event filters">
        <label className="adv-search">
          <Search size={16} aria-hidden="true" />
          <input
            type="search"
            value={searchInput}
            onChange={(event) => setSearchInput(event.target.value)}
            placeholder="Search code, title or FOT"
            aria-label="Search advance events"
          />
        </label>
        <label className="adv-filter-field">
          <span>Status</span>
          <select value={status} onChange={(event) => setStatus(event.target.value)}>
            <option value="">All statuses</option>
            {ADVANCE_STATUS_OPTIONS.map((option) => (
              <option key={option.value} value={option.value}>{option.label}</option>
            ))}
          </select>
        </label>
        <label className="adv-filter-field">
          <span>FOT</span>
          <select value={fotId} onChange={(event) => setFotId(event.target.value)}>
            <option value="">All FOTs</option>
            {locations.map((location) => (
              <option key={location.id} value={location.id}>
                {location.fotName} · {location.territoryName || location.squadName || location.unitName}
              </option>
            ))}
          </select>
        </label>
        <label className="adv-filter-field">
          <span>From</span>
          <input type="date" value={fromDate} max={toDate || undefined} onChange={(event) => setFromDate(event.target.value)} />
        </label>
        <label className="adv-filter-field">
          <span>To</span>
          <input type="date" value={toDate} min={fromDate || undefined} onChange={(event) => setToDate(event.target.value)} />
        </label>
        {filtered ? (
          <button type="button" className="adv-btn adv-btn-quiet adv-clear-filters" onClick={clearFilters}>
            Clear filters
          </button>
        ) : null}
      </section>

      <section className="adv-table-card">
        <div className="adv-table-head">
          <div>
            <span className="adv-eyebrow">{activeScope.label}</span>
            <h2>{activeScope.note}</h2>
          </div>
          <span className="adv-count-pill">{total} {total === 1 ? 'event' : 'events'}</span>
        </div>

        {listQuery.error ? (
          <ErrorState
            error={listQuery.error}
            onRetry={listQuery.reload}
            title="Unable to load advance events"
          />
        ) : listQuery.loading && !pageData ? (
          <AdvancesSkeleton />
        ) : items.length === 0 ? (
          <EmptyState
            icon={Wallet}
            title={filtered ? 'No advance events match these filters' : 'No advance events yet'}
            description={filtered
              ? 'Try another status, FOT, date range or search text.'
              : scope === 'pendingApproval'
                ? 'Events waiting for your approval will appear here.'
                : scope === 'toDisburse' || scope === 'toReview'
                  ? 'Nothing is waiting for Finance action right now.'
                  : canCreate
                    ? 'Create an event advance for your field activity, then track approval, disbursement and settlement.'
                    : 'Advance events raised for your team will appear here.'}
            action={!filtered && canCreate && (scope === 'mine' || scope === 'all') ? (
              <button type="button" className="adv-btn adv-btn-primary" onClick={() => navigate('/advances/new')}>
                <Plus size={16} /> New advance event
              </button>
            ) : null}
          />
        ) : (
          <>
            <div className="adv-table-scroll">
              <table className="adv-table">
                <thead>
                  <tr>
                    <th>Event</th>
                    <th>FOT</th>
                    <th>Event dates</th>
                    <th className="is-right">Advance</th>
                    <th className="is-right">Paid to vendors</th>
                    <th className="is-right">Balance</th>
                    <th>Status</th>
                    <th className="is-actions">Open</th>
                  </tr>
                </thead>
                <tbody>
                  {items.map((event) => (
                    <tr key={event.id}>
                      <td>
                        <Link to={`/advances/${event.id}`} className="adv-event-cell">
                          <strong>{event.title || 'Untitled event'}</strong>
                          <small><span className="adv-code">{event.eventCode}</span> · {event.createdByName || '—'}</small>
                        </Link>
                      </td>
                      <td>
                        <span className="adv-fot-cell">
                          <strong>{event.fotName || 'FOT not set'}</strong>
                          <small>
                            <MapPin size={12} aria-hidden="true" />
                            {[event.territoryName, event.squadName, event.unitName].filter(Boolean).join(' · ') || '—'}
                          </small>
                        </span>
                      </td>
                      <td>
                        <span className="adv-date-cell">
                          {advanceEventDateLabel(event.startDate, event.endDate)}
                          {event.createdOn ? <small>Raised {formatAdvanceDateTime(event.createdOn)}</small> : null}
                        </span>
                      </td>
                      <td className="is-right">
                        <span className="adv-money-cell">
                          <strong>{formatAdvanceMoney(event.approvedAmount ?? event.requestedAmount)}</strong>
                          <small>
                            {event.approvedAmount !== null && event.approvedAmount !== undefined
                              ? `Approved · requested ${formatAdvanceMoney(event.requestedAmount)}`
                              : event.requestedAmount !== null && event.requestedAmount !== undefined
                                ? 'Requested'
                                : 'Not set'}
                          </small>
                        </span>
                      </td>
                      <td className="is-right">
                        <span className="adv-money-cell">
                          <strong>{formatAdvanceMoney(event.totalPaidToVendors)}</strong>
                          <small>{event.totalDisbursed ? `of ${formatAdvanceMoney(event.totalDisbursed)} disbursed` : 'Not disbursed yet'}</small>
                        </span>
                      </td>
                      <td className="is-right">
                        <span className="adv-money-cell">
                          <strong>{formatAdvanceMoney(event.balance)}</strong>
                          <small>Balance in hand</small>
                        </span>
                      </td>
                      <td>
                        <span className={`adv-status ${advanceStatusClass(event.status)}`}>
                          {advanceStatusLabel(event.status)}
                        </span>
                        <small className="adv-status-note">{advanceStatusDescription(event.status)}</small>
                      </td>
                      <td className="is-actions">
                        <Link
                          to={`/advances/${event.id}`}
                          className="adv-open-link"
                          aria-label={`Open ${event.eventCode || event.title || 'advance event'}`}
                        >
                          <ArrowRight size={16} />
                        </Link>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <div className="adv-table-foot">
              <span>
                {total === 0 ? 'No events' : `Showing ${(page - 1) * PAGE_SIZE + 1}–${Math.min(page * PAGE_SIZE, total)} of ${total}`}
              </span>
              {totalPages > 1 ? (
                <div className="adv-pager">
                  <button
                    type="button"
                    className="adv-icon-btn"
                    onClick={() => setPage((current) => Math.max(1, current - 1))}
                    disabled={page <= 1}
                    aria-label="Previous page"
                  >
                    <ChevronLeft size={16} />
                  </button>
                  <span>Page {page} of {totalPages}</span>
                  <button
                    type="button"
                    className="adv-icon-btn"
                    onClick={() => setPage((current) => Math.min(totalPages, current + 1))}
                    disabled={page >= totalPages}
                    aria-label="Next page"
                  >
                    <ChevronRight size={16} />
                  </button>
                </div>
              ) : null}
            </div>
          </>
        )}
      </section>

      <footer className="adv-page-note">
        <strong>Workflow:</strong> Project Manager or Operations Manager approves → Finance disburses → you record vendor
        bills and tagged activities → submit settlement → Finance reviews and closes.
      </footer>
    </div>
  )
}
