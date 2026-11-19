import { lazy, Suspense, useEffect, useMemo, useState } from 'react'
import {
  ArrowLeft,
  FileSpreadsheet,
  LoaderCircle,
  Map as MapIcon,
} from 'lucide-react'
import EmptyState from './EmptyState'
import ErrorState from './ErrorState'
import Pagination from './Pagination'
import useAllDayRecords from '../hooks/useAllDayRecords'
import useLeaveRoles from '../hooks/useLeaveRoles'
import { downloadReport, intCell, textCell } from '../utils/exportExcel'
import { formatDdMmYyyy, formatNumber } from '../utils/format'

const LocationMapModal = lazy(() => import('./LocationMapModal'))

const PAGE_SIZE = 25
const EMPTY_FILTERS = { country: '', unit: '', squad: '', territory: '', fot: '' }

const COLUMNS = [
  { key: 'squad', label: 'Squad' },
  { key: 'territory', label: 'Territory' },
  { key: 'fot', label: 'FOT' },
  { key: 'userId', label: 'User id' },
  { key: 'userName', label: 'User name' },
  { key: 'role', label: 'Role name' },
  { key: 'status', label: 'Attendance Status' },
  { key: 'duration', label: 'Duration' },
  { key: 'signIn', label: 'Sign-in' },
  { key: 'signOff', label: 'Sign-off' },
]

function uniqueSorted(values) {
  return [...new Set(values.filter(Boolean))].sort((a, b) => a.localeCompare(b))
}

function matchesLevel(value, applied) {
  return !applied || (value || '') === applied
}

function passesFilters(record, filters) {
  return (
    matchesLevel(record.countryName, filters.country) &&
    matchesLevel(record.unitName, filters.unit) &&
    matchesLevel(record.squadName, filters.squad) &&
    matchesLevel(record.territoryName, filters.territory) &&
    matchesLevel(record.fotName, filters.fot)
  )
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

export default function AllEmployeesView({ date, minDate, maxDate, onDateChange, onBack }) {
  const { records, loading, error, reload } = useAllDayRecords(date, Boolean(date))
  const { roles, loading: rolesLoading, error: rolesError } = useLeaveRoles(Boolean(date))

  const [draft, setDraft] = useState(EMPTY_FILTERS)
  const [applied, setApplied] = useState(EMPTY_FILTERS)
  const [columnSearch, setColumnSearch] = useState({})
  const [page, setPage] = useState(0)
  const [pageSize, setPageSize] = useState(PAGE_SIZE)
  const [mapOpen, setMapOpen] = useState(false)
  const [exporting, setExporting] = useState(null)
  const [exportError, setExportError] = useState(null)

  useEffect(() => {
    setDraft(EMPTY_FILTERS)
    setApplied(EMPTY_FILTERS)
    setColumnSearch({})
    setPage(0)
  }, [date])

  const rows = useMemo(
    () =>
      records.map((record) => {
        const employeeId = String(record.employeeId || '').trim()
        return {
          key: record.id,
          country: record.countryName || '—',
          unit: record.unitName || '—',
          squad: record.squadName || '—',
          territory: record.territoryName || '—',
          fot: record.fotName || '—',
          userId: employeeId || '—',
          userName: record.employeeName || '—',
          role:
            roles.get(employeeId.toLowerCase()) ||
            (rolesLoading ? 'Loading…' : rolesError ? 'Unavailable' : '—'),
          status: record.statusLabel || '—',
          duration: record.duration || '—',
          signIn: record.punchInTime || '—',
          signOff: record.punchOutTime || '—',
          present:
            record.statusCategory === 'present' ||
            record.statusCategory === 'half_day' ||
            record.statusCategory === 'in_progress',
          absent: record.statusCategory === 'absent',
          hasLocation: Boolean(
            record.punchInLatitude && record.punchInLongitude,
          ),
          record,
        }
      }),
    [records, roles, rolesLoading, rolesError],
  )

  const options = useMemo(() => {
    const countries = uniqueSorted(records.map((record) => record.countryName))
    const unitRows = records.filter((record) =>
      matchesLevel(record.countryName, applied.country),
    )
    const units = uniqueSorted(unitRows.map((record) => record.unitName))
    const squadRows = unitRows.filter((record) =>
      matchesLevel(record.unitName, applied.unit),
    )
    const squads = uniqueSorted(squadRows.map((record) => record.squadName))
    const territoryRows = squadRows.filter((record) =>
      matchesLevel(record.squadName, applied.squad),
    )
    const territories = uniqueSorted(territoryRows.map((record) => record.territoryName))
    const fotRows = territoryRows.filter((record) =>
      matchesLevel(record.territoryName, applied.territory),
    )
    const fots = uniqueSorted(fotRows.map((record) => record.fotName))
    return { countries, units, squads, territories, fots }
  }, [records, applied])

  const filteredRows = useMemo(() => {
    const searches = Object.entries(columnSearch)
      .map(([key, value]) => [key, String(value || '').trim().toLowerCase()])
      .filter(([, value]) => value)

    return rows.filter((row) => {
      if (!passesFilters(row.record, applied)) return false
      return searches.every(([key, value]) =>
        String(row[key] ?? '').toLowerCase().includes(value),
      )
    })
  }, [rows, applied, columnSearch])

  const presentCount = filteredRows.filter((row) => row.present).length
  const absentCount = filteredRows.filter((row) => row.absent).length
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
        const presentCount = filteredRows.filter((row) => row.present).length
        await downloadReport(`attendance-${date}.xlsx`, {
          title: 'Attendance report',
          subtitle: `${date} · ${filteredRows.length} employees · ${presentCount} present`,
          columns: [6, 16, 18, 18, 12, 26, 16, 14, 12, 10, 10],
          sections: [
            {
              type: 'table',
              header: ['#', ...COLUMNS.map((column) => column.label)],
              rows: filteredRows.map((row, index) => [
                intCell(index + 1),
                textCell(row.squad),
                textCell(row.territory),
                textCell(row.fot),
                textCell(row.userId),
                textCell(row.userName),
                textCell(row.role),
                textCell(row.status),
                textCell(row.duration),
                textCell(row.signIn),
                textCell(row.signOff),
              ]),
            },
          ],
        })
      } else {
        const bySquad = new Map()
        filteredRows.forEach((row) => {
          const key = row.squad || '—'
          const bucket = bySquad.get(key) || {
            squad: key,
            employees: new Set(),
            present: 0,
            absent: 0,
            records: 0,
            withLocation: 0,
          }
          if (row.userId && row.userId !== '—') bucket.employees.add(row.userId)
          if (row.present) bucket.present += 1
          if (row.absent) bucket.absent += 1
          bucket.records += 1
          if (row.hasLocation) bucket.withLocation += 1
          bySquad.set(key, bucket)
        })

        await downloadReport(`attendance-${date}-squad-summary.xlsx`, {
          title: 'Attendance squad summary',
          subtitle: `${date} · ${bySquad.size} squads`,
          columns: [22, 14, 12, 12, 12, 20],
          sections: [
            {
              type: 'table',
              header: [
                'Squad', 'Employees', 'Present', 'Absent', 'Records',
                'With work-start location',
              ],
              rows: [...bySquad.values()]
                .sort((a, b) => b.records - a.records)
                .map((bucket) => [
                  textCell(bucket.squad),
                  intCell(bucket.employees.size),
                  intCell(bucket.present),
                  intCell(bucket.absent),
                  intCell(bucket.records),
                  intCell(bucket.withLocation),
                ]),
            },
          ],
        })
      }
    } catch (exportFailure) {
      setExportError(exportFailure.message || 'The export could not be created.')
    } finally {
      setExporting(null)
    }
  }

  return (
    <div className="all-employees-view">
      <header className="all-emp-topbar">
        <div className="all-emp-topbar-left">
          <button type="button" className="back-button" onClick={onBack}>
            <ArrowLeft size={15} aria-hidden="true" />
            Day view
          </button>

          <label className="all-emp-date">
            <span>Date</span>
            <input
              type="date"
              value={date || ''}
              min={minDate || undefined}
              max={maxDate || undefined}
              onChange={(event) => event.target.value && onDateChange(event.target.value)}
              aria-label="Attendance date"
            />
          </label>

          <span className="all-emp-stat is-present">
            <i aria-hidden="true" />
            Present: <strong>{formatNumber(presentCount)}</strong>
          </span>
          <span className="all-emp-stat is-absent">
            <i aria-hidden="true" />
            Absent: <strong>{formatNumber(absentCount)}</strong>
          </span>
        </div>

        <div className="all-emp-topbar-right">
          <button
            type="button"
            className="view-map-link"
            onClick={() => setMapOpen(true)}
            disabled={loading}
          >
            <MapIcon size={15} aria-hidden="true" />
            View on map
          </button>

          <button
            type="button"
            className="excel-button"
            onClick={() => runExport('rows')}
            disabled={exporting !== null || filteredRows.length === 0}
            title="Download the filtered rows as .xlsx"
            aria-label="Download filtered rows as Excel"
          >
            {exporting === 'rows' ? (
              <LoaderCircle size={17} className="is-spinning" />
            ) : (
              <FileSpreadsheet size={17} />
            )}
          </button>
          <button
            type="button"
            className="excel-button"
            onClick={() => runExport('summary')}
            disabled={exporting !== null || filteredRows.length === 0}
            title="Download the squad summary as .xlsx"
            aria-label="Download squad summary as Excel"
          >
            {exporting === 'summary' ? (
              <LoaderCircle size={17} className="is-spinning" />
            ) : (
              <FileSpreadsheet size={17} />
            )}
          </button>
        </div>
      </header>

      {exportError ? (
        <p className="all-emp-export-error" role="alert">
          {exportError}
        </p>
      ) : null}

      <div className="all-emp-layout">
        <aside className="all-emp-sidebar" aria-label="Employee filters">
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
            Showing {formatNumber(filteredRows.length)} of{' '}
            {formatNumber(rows.length)} employees for {formatDdMmYyyy(date)}.
          </p>
        </aside>

        <section className="all-emp-table-card" aria-label="All employees">
          {error ? (
            <ErrorState
              error={error}
              onRetry={reload}
              title="Unable to load the day's attendance rows"
            />
          ) : loading ? (
            <div className="all-emp-loading" aria-label="Loading employees">
              <LoaderCircle size={20} className="is-spinning" />
              <span>Reading every row for {formatDdMmYyyy(date)}…</span>
            </div>
          ) : rows.length === 0 ? (
            <EmptyState
              icon={MapIcon}
              title="No attendance rows for this date"
              description="Pick another date to list employees."
            />
          ) : (
            <>
              <div className="table-wrap">
                <table className="records-table all-emp-table">
                  <thead>
                    <tr>
                      <th className="all-emp-row-number">#</th>
                      {COLUMNS.map((column) => (
                        <th key={column.key}>
                          <div className="all-emp-col-head">
                            <span>{column.label}</span>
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
                        <td>{row.squad}</td>
                        <td>{row.territory}</td>
                        <td>{row.fot}</td>
                        <td className="mono-text">{row.userId}</td>
                        <td>
                          <strong className="all-emp-name">{row.userName}</strong>
                        </td>
                        <td>{row.role}</td>
                        <td>
                          <span
                            className={`status-cell is-${row.record.statusCategory || 'unknown'}`}
                          >
                            {row.status}
                          </span>
                        </td>
                        <td>{row.duration}</td>
                        <td className="mono-text">{row.signIn}</td>
                        <td className="mono-text">{row.signOff}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              {filteredRows.length === 0 ? (
                <EmptyState
                  icon={MapIcon}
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

      {mapOpen ? (
        <Suspense fallback={null}>
          <LocationMapModal
            records={filteredRows.map((row) => row.record)}
            date={date}
            onClose={() => setMapOpen(false)}
          />
        </Suspense>
      ) : null}
    </div>
  )
}
