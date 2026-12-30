import { useMemo, useState } from 'react'
import {
  ArrowLeft,
  CalendarDays,
  FileSpreadsheet,
  Info,
  LoaderCircle,
  Moon,
  Sun,
  Umbrella,
} from 'lucide-react'
import EmptyState from './EmptyState'
import ErrorState from './ErrorState'
import Pagination from './Pagination'
import { attendanceApi } from '../api/client'
import { useApiQuery } from '../hooks/useApiQuery'
import useLeaveStats from '../hooks/useLeaveStats'
import { downloadReport, intCell, textCell } from '../utils/exportExcel'
import { downloadHrAttendanceSheet } from '../utils/exportHrAttendanceSheet'
import { formatLocalIsoDate, formatNumber, formatShortDate } from '../utils/format'

const EMPTY_FILTERS = { country: '', unit: '', squad: '', territory: '', fot: '' }
const MAX_PERIOD_DAYS = 92

const HR_COLUMNS = [
  { key: 'id', label: 'ID' },
  { key: 'squad', label: 'Squad' },
  { key: 'territory', label: 'Territory' },
  { key: 'fot', label: 'FOT' },
  { key: 'name', label: 'Name' },
  { key: 'role', label: 'Role' },
  { key: 'sundays', label: 'Sundays', tip: 'Sundays inside the selected period' },
  { key: 'holidays', label: 'Holidays', tip: 'No holiday calendar exists in this database' },
  {
    key: 'presentDays',
    label: 'Total present days',
    info: 'Distinct dates with a present status (FullDay, Present, HalfDay, StartedWork)',
  },
  { key: 'approvedLeaves', label: 'Approved leaves', tip: 'Approved leave days inside the period (dbo.Leaves)' },
]

const ADMIN_COLUMNS = [
  { key: 'id', label: 'ID' },
  { key: 'squad', label: 'Squad' },
  { key: 'territory', label: 'Territory' },
  { key: 'fot', label: 'FOT' },
  { key: 'name', label: 'Name' },
  { key: 'fullDays', label: 'Full days' },
  { key: 'nightHalts', label: 'Night halts' },
  {
    key: 'kms',
    label: 'Travelled kms',
    tip: 'Sum of the stored ApprovedKilometers text field (the plain Kilometers field is 0 for almost every row of this export)',
  },
]

const BUCKETS = [
  { key: 'lt5', label: '<5 days', tone: 'green', test: (days) => days < 5 },
  { key: '5to10', label: '5–10 days', tone: 'orange', test: (days) => days >= 5 && days <= 10 },
  { key: '11to15', label: '11–15 days', tone: 'amber', test: (days) => days >= 11 && days <= 15 },
  { key: '16to20', label: '16–20 days', tone: 'blue', test: (days) => days >= 16 && days <= 20 },
  { key: '21to25', label: '21–25 days', tone: 'mint', test: (days) => days >= 21 && days <= 25 },
  { key: 'gt25', label: '>25 days', tone: 'emerald', test: (days) => days > 25 },
]

function uniqueSorted(values) {
  return [...new Set(values.filter(Boolean))].sort((a, b) => a.localeCompare(b))
}

function matchesLevel(value, applied) {
  return !applied || (value || '') === applied
}

function buildMonthOptions(minDate, todayDate) {
  if (!minDate || !todayDate) return []
  const min = new Date(`${minDate}T00:00:00Z`)
  const max = new Date(`${todayDate}T00:00:00Z`)
  const options = []
  const cursor = new Date(Date.UTC(max.getUTCFullYear(), max.getUTCMonth(), 1))
  const floor = new Date(Date.UTC(min.getUTCFullYear(), min.getUTCMonth(), 1))
  while (cursor >= floor && options.length < 24) {
    options.push({
      value: cursor.toISOString().slice(0, 7),
      label: cursor.toLocaleDateString('en-GB', {
        month: 'long',
        year: 'numeric',
        timeZone: 'UTC',
      }),
    })
    cursor.setUTCMonth(cursor.getUTCMonth() - 1)
  }
  return options
}

function daysBetween(start, end) {
  const from = new Date(`${start}T00:00:00Z`).getTime()
  const to = new Date(`${end}T00:00:00Z`).getTime()
  return Math.round((to - from) / 86_400_000) + 1
}

function FilterSelect({ label, value, options, onChange }) {
  return (
    <label className="all-emp-filter-field">
      <span>{label}</span>
      <select value={value} onChange={(event) => onChange(event.target.value)}>
        <option value="">All</option>
        {options.map((option) => (
          <option key={option} value={option}>
            {option}
          </option>
        ))}
      </select>
    </label>
  )
}

export default function PeriodSummaryView({ mode, meta, onSwitchView }) {
  const isHr = mode === 'hr'
  const todayDate = formatLocalIsoDate()
  const [periodMode, setPeriodMode] = useState('month')
  const [monthKey, setMonthKey] = useState(() => todayDate.slice(0, 7))
  const [customStart, setCustomStart] = useState(() => todayDate)
  const [customEnd, setCustomEnd] = useState(() => todayDate)
  const [draft, setDraft] = useState(EMPTY_FILTERS)
  const [applied, setApplied] = useState(EMPTY_FILTERS)
  const [columnSearch, setColumnSearch] = useState({})
  const [page, setPage] = useState(0)
  const [pageSize, setPageSize] = useState(100)
  const [refreshKey, setRefreshKey] = useState(0)
  const [exporting, setExporting] = useState(null)
  const [exportError, setExportError] = useState(null)

  const monthOptions = useMemo(
    () => buildMonthOptions(meta?.minDate, todayDate),
    [meta?.minDate, todayDate],
  )

  const period = useMemo(() => {
    if (periodMode === 'custom') {
      if (!customStart || !customEnd) return null
      if (customStart > customEnd) return { invalid: 'The start date must be on or before the end date.' }
      if (daysBetween(customStart, customEnd) > MAX_PERIOD_DAYS) {
        return { invalid: `Choose a period of ${MAX_PERIOD_DAYS} days or fewer.` }
      }
      return { start: customStart, end: customEnd }
    }

    if (!monthKey || !meta?.minDate) return null
    const [year, month] = monthKey.split('-').map(Number)
    const lastDay = new Date(Date.UTC(year, month, 0)).getUTCDate()
    const monthStart = `${monthKey}-01`
    const monthEnd = `${monthKey}-${String(lastDay).padStart(2, '0')}`
    const start = monthStart < meta.minDate ? meta.minDate : monthStart
    const end = monthEnd > todayDate ? todayDate : monthEnd
    if (start > end) {
      return { invalid: 'That month has no attendance records.' }
    }
    return { start, end }
  }, [periodMode, monthKey, customStart, customEnd, meta?.minDate, todayDate])

  const periodValid = Boolean(period && !period.invalid)

  const statsQuery = useApiQuery(
    (signal) =>
      attendanceApi.employeeStats(
        { startDate: period?.start, endDate: period?.end },
        signal,
      ),
    [period?.start, period?.end, refreshKey],
    { enabled: periodValid },
  )

  const { roles, approvedDays } = useLeaveStats(
    period?.start,
    period?.end,
    periodValid,
  )

  const rows = useMemo(() => {
    const employees = statsQuery.data?.employees || []
    return employees.map((employee) => {
      const key = String(employee.userId || '').trim()
      const lower = key.toLowerCase()
      return {
        key,
        id: key,
        name: employee.employeeName || key,
        country: employee.countryName || '—',
        unit: employee.unitName || '—',
        squad: employee.squadName || '—',
        territory: employee.territoryName || '—',
        fot: employee.fotName || '—',
        role: roles.get(lower) || '—',
        sundays: String(statsQuery.data?.sundays ?? 0),
        holidays: '—',
        presentDays: String(employee.presentDays ?? 0),
        approvedLeaves: String(approvedDays.get(lower) || 0),
        fullDays: String(employee.fullDays ?? 0),
        nightHalts: String(employee.nightHalts ?? 0),
        kms: String(employee.travelledKms ?? 0),
        presentDaysValue: employee.presentDays ?? 0,
      }
    })
  }, [statsQuery.data, roles, approvedDays])

  const options = useMemo(() => {
    const countries = uniqueSorted(rows.map((row) => row.country))
    const unitRows = rows.filter((row) => matchesLevel(row.country, applied.country))
    const units = uniqueSorted(unitRows.map((row) => row.unit))
    const squadRows = unitRows.filter((row) => matchesLevel(row.unit, applied.unit))
    const squads = uniqueSorted(squadRows.map((row) => row.squad))
    const territoryRows = squadRows.filter((row) => matchesLevel(row.squad, applied.squad))
    const territories = uniqueSorted(territoryRows.map((row) => row.territory))
    const fotRows = territoryRows.filter((row) => matchesLevel(row.territory, applied.territory))
    const fots = uniqueSorted(fotRows.map((row) => row.fot))
    return { countries, units, squads, territories, fots }
  }, [rows, applied])

  const columns = isHr ? HR_COLUMNS : ADMIN_COLUMNS

  const filteredRows = useMemo(() => {
    const searches = Object.entries(columnSearch)
      .map(([key, value]) => [key, String(value || '').trim().toLowerCase()])
      .filter(([, value]) => value)

    return rows.filter((row) => {
      const inScope =
        matchesLevel(row.country, applied.country) &&
        matchesLevel(row.unit, applied.unit) &&
        matchesLevel(row.squad, applied.squad) &&
        matchesLevel(row.territory, applied.territory) &&
        matchesLevel(row.fot, applied.fot)
      if (!inScope) return false
      return searches.every(([key, value]) =>
        String(row[key] ?? '').toLowerCase().includes(value),
      )
    })
  }, [rows, applied, columnSearch])

  const distribution = useMemo(() => {
    const counts = Object.fromEntries(BUCKETS.map((bucket) => [bucket.key, 0]))
    filteredRows.forEach((row) => {
      const bucket = BUCKETS.find((candidate) => candidate.test(row.presentDaysValue))
      if (bucket) counts[bucket.key] += 1
    })
    return counts
  }, [filteredRows])

  const totalPages = Math.max(Math.ceil(filteredRows.length / pageSize), 1)
  const safePage = Math.min(page, totalPages - 1)
  const pageRows = filteredRows.slice(safePage * pageSize, safePage * pageSize + pageSize)

  const hasPendingChanges = JSON.stringify(draft) !== JSON.stringify(applied)
  const hasActiveFilters =
    JSON.stringify(applied) !== JSON.stringify(EMPTY_FILTERS) ||
    Object.values(columnSearch).some((value) => String(value || '').trim())

  const setDraftValue = (key, value) => {
    setDraft((current) => {
      const next = { ...current, [key]: value }
      if (key === 'country') {
        next.unit = ''
        next.squad = ''
        next.territory = ''
        next.fot = ''
      } else if (key === 'unit') {
        next.squad = ''
        next.territory = ''
        next.fot = ''
      } else if (key === 'squad') {
        next.territory = ''
        next.fot = ''
      } else if (key === 'territory') {
        next.fot = ''
      }
      return next
    })
  }

  const applyFilters = () => {
    setApplied(draft)
    setPage(0)
  }

  const clearFilters = () => {
    setDraft(EMPTY_FILTERS)
    setApplied(EMPTY_FILTERS)
    setColumnSearch({})
    setPage(0)
  }

  const setColumnSearchValue = (key, value) => {
    setColumnSearch((current) => ({ ...current, [key]: value }))
    setPage(0)
  }

  const runExport = async (kind) => {
    setExporting(kind)
    setExportError(null)
    try {
      if (kind === 'rows') {
        if (isHr) {
          const sheet = await attendanceApi.hrSheet({
            startDate: period.start,
            endDate: period.end,
          })
          const byKey = new Map(
            (sheet.employees || []).map((employee) => [
              String(employee.userId || '').trim().toLowerCase(),
              employee,
            ]),
          )
          const orderedEmployees = filteredRows
            .map((row) => byKey.get(String(row.key || '').trim().toLowerCase()))
            .filter(Boolean)
          const activeFilters = []
          if (applied.country) activeFilters.push(`Country: ${applied.country}`)
          if (applied.unit) activeFilters.push(`Unit: ${applied.unit}`)
          if (applied.squad) activeFilters.push(`Squad: ${applied.squad}`)
          if (applied.territory) activeFilters.push(`Territory: ${applied.territory}`)
          if (applied.fot) activeFilters.push(`FOT: ${applied.fot}`)
          Object.entries(columnSearch).forEach(([key, value]) => {
            const search = String(value || '').trim()
            if (!search) return
            const label = columns.find((column) => column.key === key)?.label || key
            activeFilters.push(`${label}: ${search}`)
          })
          await downloadHrAttendanceSheet({
            sheet,
            employees: orderedEmployees,
            filterSummary: activeFilters.length
              ? `Filters — ${activeFilters.join(' · ')}`
              : 'All employees in view',
          })
          return
        }
        await downloadReport(
          `attendance-${mode}-${period.start}-to-${period.end}.xlsx`,
          {
            title: 'Attendance period report',
            subtitle: `${mode === 'hr' ? 'HR view' : 'Admin view'} · ${period.start} to ${period.end} · ${filteredRows.length} employees`,
            columns: [6, ...columns.map(() => 16)],
            sections: [
              {
                type: 'table',
                header: ['#', ...columns.map((column) => column.label)],
                rows: filteredRows.map((row, index) => [
                  intCell(index + 1),
                  ...columns.map((column) =>
                    typeof row[column.key] === 'number'
                      ? intCell(row[column.key])
                      : textCell(row[column.key]),
                  ),
                ]),
              },
            ],
          },
        )
      } else {
        await downloadReport(
          `attendance-${mode}-distribution-${period.start}.xlsx`,
          {
            title: 'Attendance distribution',
            subtitle: `${period.start} to ${period.end}`,
            columns: [28, 16],
            sections: [
              {
                type: 'kpi',
                rows: [
                  ['Period days', intCell(statsQuery.data?.periodDays ?? 0)],
                  ['Sundays', intCell(statsQuery.data?.sundays ?? 0)],
                  ['Holidays', textCell('Not available')],
                  ['Night halts', intCell(statsQuery.data?.nightHalts ?? 0)],
                  ['Employees', intCell(filteredRows.length)],
                ],
              },
              {
                type: 'table',
                title: 'Present days bucket',
                header: ['Bucket', 'Employees'],
                rows: BUCKETS.map((bucket) => [
                  textCell(bucket.label),
                  intCell(distribution[bucket.key]),
                ]),
              },
            ],
          },
        )
      }
    } catch (exportFailure) {
      setExportError(exportFailure.message || 'The export could not be created.')
    } finally {
      setExporting(null)
    }
  }

  const rangeLabel = period
    ? `${formatShortDate(period.start)} – ${formatShortDate(period.end)}`
    : '—'

  const loading = statsQuery.loading
  const error = statsQuery.error

  return (
    <div className="period-view">
      <aside className="all-emp-sidebar period-filters" aria-label="Employee filters">
        <span className="period-filters-title">
          <Info size={13} aria-hidden="true" />
          Filters
        </span>

        <FilterSelect
          label="Country"
          value={draft.country}
          options={options.countries}
          onChange={(value) => setDraftValue('country', value)}
        />
        <FilterSelect
          label="Unit"
          value={draft.unit}
          options={options.units}
          onChange={(value) => setDraftValue('unit', value)}
        />
        <FilterSelect
          label="Squad"
          value={draft.squad}
          options={options.squads}
          onChange={(value) => setDraftValue('squad', value)}
        />
        <FilterSelect
          label="Territory"
          value={draft.territory}
          options={options.territories}
          onChange={(value) => setDraftValue('territory', value)}
        />
        <FilterSelect
          label="FOT"
          value={draft.fot}
          options={options.fots}
          onChange={(value) => setDraftValue('fot', value)}
        />

        <button
          type="button"
          className={`apply-button ${hasPendingChanges ? 'has-changes' : ''}`}
          onClick={applyFilters}
          disabled={!hasPendingChanges}
        >
          APPLY
        </button>

        <button
          type="button"
          className="text-button all-emp-reset"
          onClick={clearFilters}
          disabled={!hasActiveFilters}
        >
          Reset filters
        </button>

        <p className="all-emp-sidebar-note">
          {formatNumber(filteredRows.length)} of {formatNumber(rows.length)} employees for{' '}
          {rangeLabel}.
        </p>
      </aside>

      <div className="period-content">
        <div className="period-toolbar">
          <div className="period-mode-toggle" role="group" aria-label="Period type">
            <button
              type="button"
              className={periodMode === 'month' ? 'is-active' : ''}
              aria-pressed={periodMode === 'month'}
              onClick={() => setPeriodMode('month')}
            >
              Month
            </button>
            <button
              type="button"
              className={periodMode === 'custom' ? 'is-active' : ''}
              aria-pressed={periodMode === 'custom'}
              onClick={() => setPeriodMode('custom')}
            >
              Custom
            </button>
          </div>

          {periodMode === 'month' ? (
            <label className="period-month">
              <select
                value={monthKey}
                onChange={(event) => setMonthKey(event.target.value)}
                aria-label="Month"
              >
                {monthOptions.map((option) => (
                  <option key={option.value} value={option.value}>
                    {option.label}
                  </option>
                ))}
              </select>
            </label>
          ) : (
            <div className={`period-custom ${period?.invalid ? 'has-error' : ''}`}>
              <input
                type="date"
                value={customStart}
                min={meta?.minDate || undefined}
                max={todayDate}
                onChange={(event) => setCustomStart(event.target.value)}
                aria-label="Period start date"
              />
              <span aria-hidden="true">→</span>
              <input
                type="date"
                value={customEnd}
                min={meta?.minDate || undefined}
                max={todayDate}
                onChange={(event) => setCustomEnd(event.target.value)}
                aria-label="Period end date"
              />
            </div>
          )}

          <span className="period-range">
            <Info size={15} aria-hidden="true" />
            {period?.invalid ? period.invalid : rangeLabel}
          </span>

          <div className="period-toolbar-right">
            <div className="view-switcher" role="group" aria-label="Attendance view mode">
              <button type="button" onClick={() => onSwitchView('day')}>
                Day view
              </button>
              <button
                type="button"
                className={mode === 'hr' ? 'is-active' : ''}
                aria-pressed={mode === 'hr'}
                onClick={() => onSwitchView('hr')}
              >
                HR view
              </button>
              <button
                type="button"
                className={mode === 'admin' ? 'is-active' : ''}
                aria-pressed={mode === 'admin'}
                onClick={() => onSwitchView('admin')}
              >
                Admin view
              </button>
            </div>

            <button
              type="button"
              className="excel-button"
              onClick={() => runExport('rows')}
              disabled={exporting !== null || filteredRows.length === 0 || !periodValid}
              title={isHr
                ? 'Download HR monthly attendance sheet as .xlsx'
                : 'Download the Admin employee table as .xlsx'}
              aria-label={isHr
                ? 'Download HR monthly attendance sheet as Excel'
                : 'Download employee table as Excel'}
            >
              {exporting === 'rows' ? (
                <LoaderCircle size={17} className="is-spinning" />
              ) : (
                <FileSpreadsheet size={17} />
              )}
            </button>

            {isHr ? (
              <button
                type="button"
                className="excel-button"
                onClick={() => runExport('summary')}
                disabled={exporting !== null || filteredRows.length === 0 || !periodValid}
                title="Download the attendance distribution as .xlsx"
                aria-label="Download attendance distribution as Excel"
              >
                {exporting === 'summary' ? (
                  <LoaderCircle size={17} className="is-spinning" />
                ) : (
                  <FileSpreadsheet size={17} />
                )}
              </button>
            ) : null}
          </div>
        </div>

        {exportError ? (
          <p className="all-emp-export-error" role="alert">
            {exportError}
          </p>
        ) : null}

        {!periodValid && period?.invalid ? (
          <div className="period-invalid" role="alert">
            {period.invalid}
          </div>
        ) : null}

        <div className="distribution-strip" aria-label="Attendance distribution">
          <span className="distribution-label">Attendance distribution</span>

          {isHr ? (
            <>
              <div className="period-stat">
                <CalendarDays size={15} aria-hidden="true" />
                <strong>{statsQuery.data?.periodDays ?? '—'}</strong>
                <span>Month days</span>
              </div>
              <div className="period-stat">
                <Sun size={15} aria-hidden="true" />
                <strong>{statsQuery.data?.sundays ?? '—'}</strong>
                <span>Sundays</span>
              </div>
              <div className="period-stat" title="No holiday calendar exists in this database">
                <Umbrella size={15} aria-hidden="true" />
                <strong>—</strong>
                <span>Holidays</span>
              </div>
            </>
          ) : null}

          <div className="period-stat is-night">
            <Moon size={15} aria-hidden="true" />
            <strong>{statsQuery.data?.nightHalts ?? '—'}</strong>
            <span>Night halts</span>
          </div>

          {BUCKETS.map((bucket) => (
            <div className={`bucket-card tone-${bucket.tone}`} key={bucket.key}>
              <span>{bucket.label}</span>
              <strong>{formatNumber(distribution[bucket.key])}</strong>
            </div>
          ))}
        </div>

        <section className="all-emp-table-card period-table-card" aria-label="Employee statistics">
          {error ? (
            <ErrorState
              error={error}
              onRetry={statsQuery.reload}
              title="Unable to load the attendance statistics"
            />
          ) : loading ? (
            <div className="all-emp-loading" aria-label="Loading statistics">
              <LoaderCircle size={20} className="is-spinning" />
              <span>Aggregating attendance for {rangeLabel}…</span>
            </div>
          ) : rows.length === 0 ? (
            <EmptyState
              icon={CalendarDays}
              title="No attendance rows in this period"
              description="Pick another month or a custom range with records."
            />
          ) : (
            <>
              <div className="table-wrap">
                <table className="records-table all-emp-table period-table">
                  <thead>
                    <tr>
                      <th className="all-emp-row-number">#</th>
                      {columns.map((column) => (
                        <th key={column.key}>
                          <div className="all-emp-col-head">
                            <span title={column.tip || undefined}>
                              {column.label}
                              {column.info ? <Info size={11} aria-hidden="true" /> : null}
                            </span>
                            <input
                              type="search"
                              placeholder="Search"
                              value={columnSearch[column.key] || ''}
                              onChange={(event) =>
                                setColumnSearchValue(column.key, event.target.value)
                              }
                              aria-label={`Search ${column.label}`}
                            />
                          </div>
                        </th>
                      ))}
                    </tr>
                  </thead>
                  <tbody>
                    {pageRows.map((row, index) => (
                      <tr key={row.key}>
                        <td className="all-emp-row-number">
                          {safePage * pageSize + index + 1}
                        </td>
                        {columns.map((column) => (
                          <td
                            key={column.key}
                            className={
                              column.key === 'id' || column.key === 'kms' ? 'mono-text' : ''
                            }
                          >
                            {column.key === 'name' ? (
                              <strong className="all-emp-name">{row[column.key]}</strong>
                            ) : (
                              row[column.key]
                            )}
                          </td>
                        ))}
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              {filteredRows.length === 0 ? (
                <EmptyState
                  icon={CalendarDays}
                  title="No employees match these filters"
                  description="Clear the sidebar filters or the column searches to see more rows."
                />
              ) : null}

              <Pagination
                page={safePage}
                size={pageSize}
                totalElements={filteredRows.length}
                totalPages={totalPages}
                loading={false}
                onPageChange={setPage}
                onPageSizeChange={(size) => {
                  setPageSize(size)
                  setPage(0)
                }}
              />
            </>
          )}
        </section>
      </div>
    </div>
  )
}
