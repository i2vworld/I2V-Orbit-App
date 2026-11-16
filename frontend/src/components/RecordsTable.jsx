import { ClipboardList, Users, X } from 'lucide-react'
import EmptyState from './EmptyState'
import ErrorState from './ErrorState'
import Pagination from './Pagination'
import StatusBadge from './StatusBadge'
import { formatDate, formatNumber, initials, avatarTone, pluralize } from '../utils/format'

function TableSkeleton({ rows = 8 }) {
  return (
    <tbody aria-label="Loading attendance records">
      {Array.from({ length: rows }).map((_, index) => (
        <tr key={index} className="skeleton-row">
          <td>
            <div className="employee-cell">
              <span className="skeleton skeleton-avatar" />
              <span className="employee-copy">
                <span className="skeleton skeleton-text" style={{ width: '150px' }} />
                <span className="skeleton skeleton-text is-short" />
              </span>
            </div>
          </td>
          <td><span className="skeleton skeleton-text is-short" /></td>
          <td><span className="skeleton skeleton-pill" /></td>
          <td><span className="skeleton skeleton-text is-short" /></td>
          <td><span className="skeleton skeleton-text is-short" /></td>
          <td><span className="skeleton skeleton-text is-short" /></td>
          <td><span className="skeleton skeleton-text" /></td>
        </tr>
      ))}
    </tbody>
  )
}

export default function RecordsTable({
  recordsQuery,
  summary,
  page,
  size,
  rangeLabel,
  selectedUnit,
  selectedSquad,
  selectedTerritory,
  activeChips,
  onClearAll,
  onPageChange,
  onPageSizeChange,
}) {
  const result = recordsQuery.data
  const records = result?.content || []
  const totalElements = result?.totalElements || 0
  const totalPages = result?.totalPages || 0
  const employeeCount = summary?.employeeCount
  const hasEmployeeCount = Number.isFinite(employeeCount)

  const scopeType = selectedTerritory
    ? 'Territory'
    : selectedSquad
      ? 'Squad'
      : selectedUnit
        ? 'Unit'
        : 'All units'
  const scopeName =
    selectedTerritory?.name || selectedSquad?.name || selectedUnit?.name || 'All units'

  const showSkeleton =
    recordsQuery.loading && !recordsQuery.data && !recordsQuery.error
  const showTable = !recordsQuery.error && (records.length > 0 || showSkeleton)
  const showEmpty =
    !recordsQuery.loading && !recordsQuery.error && result && records.length === 0

  return (
    <section className="records-card" aria-labelledby="records-heading">
      <header className="records-header">
        <div>
          <span className="eyebrow">{scopeType}</span>
          <div className="records-title-row">
            <h2 id="records-heading">{scopeName}</h2>
            <span className="count-pill">
              <ClipboardList size={13} aria-hidden="true" />
              {result ? `${formatNumber(totalElements)} records` : 'Loading records…'}
            </span>
          </div>
          <p>
            {rangeLabel} ·{' '}
            {hasEmployeeCount
              ? pluralize(employeeCount, 'unique employee')
              : recordsQuery.error
                ? 'Employee count unavailable'
                : 'Loading employee count…'}
          </p>
        </div>
        <div className="records-header-side">
          <span className="records-employee-pill">
            <Users size={14} aria-hidden="true" />
            {hasEmployeeCount ? `${formatNumber(employeeCount)} employees` : 'Employees —'}
          </span>
          {activeChips.length > 0 && (
            <button type="button" className="text-button" onClick={onClearAll}>
              Reset filters
            </button>
          )}
        </div>
      </header>

      {activeChips.length > 0 && (
        <div className="active-filters" aria-label="Active filters">
          {activeChips.map((chip) => (
            <button
              type="button"
              className="filter-chip"
              key={chip.key}
              onClick={chip.onRemove}
              title={`Remove ${chip.label} filter`}
            >
              {chip.label}
              <X size={12} aria-hidden="true" />
            </button>
          ))}
        </div>
      )}

      {recordsQuery.error && (
        <div className="records-error-wrap">
          <ErrorState
            error={recordsQuery.error}
            onRetry={recordsQuery.reload}
            title="Unable to load attendance records"
          />
        </div>
      )}

      {showEmpty && (
        <EmptyState
          icon={ClipboardList}
          title="No attendance records found"
          description="No stored record matches this date range, hierarchy scope, status or search. Try clearing a filter or choosing another date."
          action={
            <button type="button" className="button button-secondary button-small" onClick={onClearAll}>
              Clear all filters
            </button>
          }
        />
      )}

      {showTable && (
        <>
          <p className="table-scroll-hint">
            Swipe horizontally to see status, punches and territory →
          </p>
          <div className={`table-wrap ${recordsQuery.loading ? 'is-loading' : ''}`}>
            {recordsQuery.loading && <div className="table-loading-bar" />}
            <table className="records-table">
              <thead>
                <tr>
                  <th scope="col">Employee</th>
                  <th scope="col">Date</th>
                  <th scope="col">Status</th>
                  <th scope="col">Punch in</th>
                  <th scope="col">Punch out</th>
                  <th scope="col">Duration</th>
                  <th scope="col">Territory</th>
                </tr>
              </thead>
              {showSkeleton ? (
                <TableSkeleton rows={Math.min(10, size)} />
              ) : (
                <tbody>
                  {records.map((record) => (
                    <tr key={record.id}>
                      <td>
                        <div className="employee-cell">
                          <span
                            className={`employee-avatar avatar-tone-${avatarTone(
                              record.employeeId || record.id,
                            )}`}
                            aria-hidden="true"
                          >
                            {initials(record.employeeName)}
                          </span>
                          <span className="employee-copy">
                            <strong>{record.employeeName || 'Unnamed employee'}</strong>
                            <span>{record.employeeId || 'No employee ID'}</span>
                          </span>
                        </div>
                      </td>
                      <td className="nowrap">{formatDate(record.attendanceDate)}</td>
                      <td>
                        <StatusBadge
                          category={record.statusCategory}
                          label={record.statusLabel}
                        />
                      </td>
                      <td className="nowrap numeric-cell">{record.punchInTime || '—'}</td>
                      <td className="nowrap numeric-cell">{record.punchOutTime || '—'}</td>
                      <td className="nowrap numeric-cell">{record.duration || '—'}</td>
                      <td>
                        <div className="territory-cell">
                          <strong>{record.territoryName || '—'}</strong>
                          <span>
                            {[record.squadName, record.unitName].filter(Boolean).join(' · ') ||
                              'No hierarchy'}
                          </span>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              )}
            </table>
          </div>

          <p className="table-caption">
            One row per stored attendance record. Duplicate employee/date rows are preserved;
            employee counts above are unique employees.
          </p>

          {result && (
            <Pagination
              page={page}
              size={size}
              totalElements={totalElements}
              totalPages={totalPages}
              loading={recordsQuery.loading}
              onPageChange={onPageChange}
              onPageSizeChange={onPageSizeChange}
            />
          )}
        </>
      )}
    </section>
  )
}
