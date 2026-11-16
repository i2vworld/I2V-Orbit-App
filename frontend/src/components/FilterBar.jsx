import {
  CalendarRange,
  RefreshCw,
  RotateCcw,
  Search,
  SlidersHorizontal,
} from 'lucide-react'
import { formatDate } from '../utils/format'

export default function FilterBar({
  startDate,
  endDate,
  minDate,
  maxDate,
  latestDate,
  status,
  statuses,
  search,
  rangeError,
  loading,
  hasActiveFilters,
  onStartDateChange,
  onEndDateChange,
  onStatusChange,
  onSearchChange,
  onLatestDay,
  onClear,
  onRefresh,
}) {
  return (
    <section className="filter-card" aria-labelledby="attendance-filters-heading">
      <div className="filter-card-header">
        <div className="filter-card-title">
          <SlidersHorizontal size={16} aria-hidden="true" />
          <h2 id="attendance-filters-heading">Filters</h2>
        </div>
        <p>Date range drives the hierarchy. Status and search filter the snapshot and records.</p>
      </div>

      <div className="filter-grid">
        <div className="field date-field">
          <div className="field-label-row">
            <label className="field-label" htmlFor="start-date">
              <CalendarRange size={14} aria-hidden="true" />
              Date range
            </label>
            <button type="button" className="text-button" onClick={onLatestDay}>
              Latest day
            </button>
          </div>
          <div className={`date-range-control ${rangeError ? 'has-error' : ''}`}>
            <input
              id="start-date"
              type="date"
              value={startDate}
              min={minDate || undefined}
              max={maxDate || undefined}
              onChange={(event) => onStartDateChange(event.target.value)}
              aria-invalid={Boolean(rangeError)}
              aria-describedby={rangeError ? 'date-range-error' : undefined}
            />
            <span className="date-range-separator" aria-hidden="true">
              to
            </span>
            <input
              id="end-date"
              type="date"
              value={endDate}
              min={minDate || undefined}
              max={maxDate || undefined}
              onChange={(event) => onEndDateChange(event.target.value)}
              aria-invalid={Boolean(rangeError)}
              aria-describedby={rangeError ? 'date-range-error' : undefined}
            />
          </div>
          {rangeError ? (
            <span className="field-error" id="date-range-error" role="alert">
              {rangeError}
            </span>
          ) : (
            <span className="field-hint">
              Latest attendance date in the database: {formatDate(latestDate)}
            </span>
          )}
        </div>

        <div className="field">
          <label className="field-label" htmlFor="status-filter">
            Attendance status
          </label>
          <select
            id="status-filter"
            className="select-control"
            value={status}
            onChange={(event) => onStatusChange(event.target.value)}
          >
            <option value="">All statuses</option>
            {(statuses || []).map((option) => (
              <option key={option.value} value={option.value}>
                {option.label}
              </option>
            ))}
          </select>
          <span className="field-hint">Uses the exact values stored in SQL Server.</span>
        </div>

        <div className="field search-field">
          <label className="field-label" htmlFor="employee-search">
            Employee search
          </label>
          <div className="input-with-icon">
            <Search size={16} aria-hidden="true" />
            <input
              id="employee-search"
              type="search"
              value={search}
              placeholder="Search by name or employee ID"
              autoComplete="off"
              onChange={(event) => onSearchChange(event.target.value)}
            />
          </div>
          <span className="field-hint">Searches name and employee ID.</span>
        </div>

        <div className="filter-actions">
          <button
            type="button"
            className="button button-secondary"
            onClick={onClear}
            disabled={!hasActiveFilters}
          >
            <RotateCcw size={15} />
            Clear
          </button>
          <button
            type="button"
            className="button button-primary"
            onClick={onRefresh}
            disabled={loading}
            aria-busy={loading}
          >
            <RefreshCw size={15} className={loading ? 'is-spinning' : undefined} />
            Refresh
          </button>
        </div>
      </div>
    </section>
  )
}
