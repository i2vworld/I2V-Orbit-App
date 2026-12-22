import { useEffect, useMemo, useState } from 'react'
import { CalendarX2, LoaderCircle } from 'lucide-react'
import AllEmployeesView from '../components/AllEmployeesView'
import DayViewHeader from '../components/DayViewHeader'
import ErrorState from '../components/ErrorState'
import EmptyState from '../components/EmptyState'
import FilterBar from '../components/FilterBar'
import HierarchyPanel from '../components/HierarchyPanel'
import OtherEmployeesModal from '../components/OtherEmployeesModal'
import PeriodSummaryView from '../components/PeriodSummaryView'
import RecordsTable from '../components/RecordsTable'
import SummaryStrip from '../components/SummaryStrip'
import TerritoryPanel from '../components/TerritoryPanel'
import { attendanceApi } from '../api/client'
import { isManagerRole } from '../auth/roles'
import { useAuth } from '../context/AuthContext'
import { useMeta } from '../context/MetaContext'
import { useApiQuery } from '../hooks/useApiQuery'
import { formatDate, formatDateRange, formatLocalIsoDate } from '../utils/format'

const DEFAULT_PAGE_SIZE = 20

export default function AttendancePage() {
  const { user } = useAuth()
  const {
    meta,
    loading: metaLoading,
    error: metaError,
    reload: reloadMeta,
  } = useMeta()

  const [range, setRange] = useState(null)
  const [rangeInitialized, setRangeInitialized] = useState(false)
  const [status, setStatus] = useState('')
  const [searchInput, setSearchInput] = useState('')
  const [search, setSearch] = useState('')
  const [unitId, setUnitId] = useState(null)
  const [squadId, setSquadId] = useState(null)
  const [territoryId, setTerritoryId] = useState(null)
  const [page, setPage] = useState(0)
  const [pageSize, setPageSize] = useState(DEFAULT_PAGE_SIZE)
  const [refreshKey, setRefreshKey] = useState(0)
  const [view, setView] = useState('day')
  const [showOtherEmployees, setShowOtherEmployees] = useState(false)

  useEffect(() => {
    if (!meta || rangeInitialized) return
    if (!meta.latestDate) {
      // An empty scope should render its empty state without triggering the
      // heavy units/summary/records requests against today's date.
      setRangeInitialized(true)
      return
    }
    // Open on the latest attendance date that exists for the signed-in
    // employee's workspace, rather than today's calendar date (which may have
    // no rows yet or may be after the latest uploaded attendance day).
    const initialDate = meta.latestDate
    setRange({ startDate: initialDate, endDate: initialDate })
    setRangeInitialized(true)
  }, [meta, rangeInitialized])

  useEffect(() => {
    const timer = window.setTimeout(() => setSearch(searchInput.trim()), 350)
    return () => window.clearTimeout(timer)
  }, [searchInput])

  useEffect(() => {
    setPage(0)
  }, [
    search,
    status,
    unitId,
    squadId,
    territoryId,
    range?.startDate,
    range?.endDate,
    pageSize,
  ])

  const hasCompleteRange = Boolean(range?.startDate && range?.endDate)
  const rangeValid =
    hasCompleteRange && range.startDate <= range.endDate
  const rangeError = !range
    ? null
    : !hasCompleteRange
      ? 'Choose both a start date and an end date.'
      : range.startDate > range.endDate
        ? 'The start date must be on or before the end date.'
        : null

  const unitsQuery = useApiQuery(
    (signal) =>
      attendanceApi.units(
        { startDate: range?.startDate, endDate: range?.endDate },
        signal,
      ),
    [range?.startDate, range?.endDate, refreshKey],
    { enabled: view === 'day' && rangeValid, globalLoading: false },
  )

  const squadsQuery = useApiQuery(
    (signal) =>
      attendanceApi.squads(
        {
          unitId,
          startDate: range?.startDate,
          endDate: range?.endDate,
        },
        signal,
      ),
    [unitId, range?.startDate, range?.endDate, refreshKey],
    { enabled: view === 'day' && rangeValid && Boolean(unitId), globalLoading: false },
  )

  const territoriesQuery = useApiQuery(
    (signal) =>
      attendanceApi.territories(
        {
          squadId,
          startDate: range?.startDate,
          endDate: range?.endDate,
        },
        signal,
      ),
    [squadId, range?.startDate, range?.endDate, refreshKey],
    { enabled: view === 'day' && rangeValid && Boolean(squadId), globalLoading: false },
  )

  const summaryQuery = useApiQuery(
    (signal) =>
      attendanceApi.summary(
        {
          startDate: range?.startDate,
          endDate: range?.endDate,
          unitId,
          squadId,
          territoryId,
          status,
          search,
        },
        signal,
      ),
    [
      range?.startDate,
      range?.endDate,
      unitId,
      squadId,
      territoryId,
      status,
      search,
      refreshKey,
    ],
    { enabled: view === 'day' && rangeValid, globalLoading: false },
  )

  const recordsQuery = useApiQuery(
    (signal) =>
      attendanceApi.records(
        {
          startDate: range?.startDate,
          endDate: range?.endDate,
          unitId,
          squadId,
          territoryId,
          status,
          search,
          page,
          size: pageSize,
        },
        signal,
      ),
    [
      range?.startDate,
      range?.endDate,
      unitId,
      squadId,
      territoryId,
      status,
      search,
      page,
      pageSize,
      refreshKey,
    ],
    { enabled: view === 'day' && rangeValid, globalLoading: false },
  )

  // Employees with no Unit/Squad row cannot appear in the hierarchy, so the
  // day header offers them as "other employees" (blank-hierarchy rows are a
  // tiny slice of any period; the request is capped at 200 rows).
  const otherEmployeesQuery = useApiQuery(
    (signal) =>
      attendanceApi.records(
        {
          startDate: range?.startDate,
          endDate: range?.endDate,
          unitId,
          squadId,
          territoryId,
          blankHierarchy: true,
          status,
          search,
          page: 0,
          size: 200,
        },
        signal,
      ),
    [
      range?.startDate,
      range?.endDate,
      unitId,
      squadId,
      territoryId,
      status,
      search,
      refreshKey,
    ],
    { enabled: view === 'day' && rangeValid, globalLoading: false },
  )

  const otherPresentCount = useMemo(() => {
    const ids = new Set()
    ;(otherEmployeesQuery.data?.content || []).forEach((record) => {
      const category = record.statusCategory
      if (
        category === 'present' ||
        category === 'half_day' ||
        category === 'in_progress'
      ) {
        const id = String(record.employeeId || '').trim()
        if (id) ids.add(id)
      }
    })
    return ids.size
  }, [otherEmployeesQuery.data])

  const selectedUnit = useMemo(
    () => unitsQuery.data?.find((unit) => unit.id === unitId) || null,
    [unitsQuery.data, unitId],
  )
  const selectedSquad = useMemo(
    () => squadsQuery.data?.find((squad) => squad.id === squadId) || null,
    [squadsQuery.data, squadId],
  )
  const selectedTerritory = useMemo(
    () => territoriesQuery.data?.find((territory) => territory.id === territoryId) || null,
    [territoriesQuery.data, territoryId],
  )

  useEffect(() => {
    if (!unitId || !unitsQuery.data) return
    if (!unitsQuery.data.some((unit) => unit.id === unitId)) {
      setUnitId(null)
      setSquadId(null)
      setTerritoryId(null)
    }
  }, [unitsQuery.data, unitId])

  useEffect(() => {
    if (!squadId || !squadsQuery.data) return
    if (!squadsQuery.data.some((squad) => squad.id === squadId)) {
      setSquadId(null)
      setTerritoryId(null)
    }
  }, [squadsQuery.data, squadId])

  useEffect(() => {
    if (!territoryId || !territoriesQuery.data) return
    if (!territoriesQuery.data.some((territory) => territory.id === territoryId)) {
      setTerritoryId(null)
    }
  }, [territoriesQuery.data, territoryId])

  useEffect(() => {
    if (!recordsQuery.data || recordsQuery.loading) return
    const totalPages = recordsQuery.data.totalPages || 0
    if (totalPages === 0 && page !== 0) {
      setPage(0)
    } else if (totalPages > 0 && page >= totalPages) {
      setPage(totalPages - 1)
    }
  }, [recordsQuery.data, recordsQuery.loading, page])

  const handleSelectUnit = (id) => {
    if (unitId !== id) setUnitId(id)
    setSquadId(null)
    setTerritoryId(null)
  }

  const handleSelectSquad = (id) => {
    if (squadId === id) {
      setSquadId(null)
      setTerritoryId(null)
    } else {
      setSquadId(id)
      setTerritoryId(null)
    }
  }

  const handleSelectTerritory = (id) => {
    setTerritoryId((current) => (current === id ? null : id))
  }

  const clearScope = () => {
    setUnitId(null)
    setSquadId(null)
    setTerritoryId(null)
  }

  const goToLatestDay = () => {
    if (!meta?.latestDate) return
    setRange({ startDate: meta.latestDate, endDate: meta.latestDate })
  }

  const setSingleDate = (value) => {
    setRange({ startDate: value, endDate: value })
    setPage(0)
  }

  const clearAll = () => {
    const resetDate = meta?.latestDate || formatLocalIsoDate()
    setRange({ startDate: resetDate, endDate: resetDate })
    setStatus('')
    setSearchInput('')
    setSearch('')
    clearScope()
    setPage(0)
  }

  const refresh = () => {
    setRefreshKey((key) => key + 1)
    if (metaError) reloadMeta()
  }

  const latestDate = meta?.latestDate || ''
  const todayDate = formatLocalIsoDate()
  const defaultDate = latestDate || todayDate
  const dateChanged =
    Boolean(range?.startDate) &&
    (range.startDate !== defaultDate || range.endDate !== defaultDate)
  const statusLabel =
    meta?.statuses?.find((option) => option.value === status)?.label || status
  const hasActiveFilters = Boolean(
    dateChanged ||
      status ||
      searchInput.trim() ||
      unitId ||
      squadId ||
      territoryId,
  )

  const activeChips = []
  if (dateChanged) {
    activeChips.push({
      key: 'date',
      label: `Dates: ${formatDateRange(range.startDate, range.endDate)}`,
      onRemove: goToLatestDay,
    })
  }
  if (unitId) {
    activeChips.push({
      key: 'unit',
      label: `Unit: ${selectedUnit?.name || unitId}`,
      onRemove: clearScope,
    })
  }
  if (squadId) {
    activeChips.push({
      key: 'squad',
      label: `Squad: ${selectedSquad?.name || squadId}`,
      onRemove: () => {
        setSquadId(null)
        setTerritoryId(null)
      },
    })
  }
  if (territoryId) {
    activeChips.push({
      key: 'territory',
      label: `Territory: ${selectedTerritory?.name || territoryId}`,
      onRemove: () => setTerritoryId(null),
    })
  }
  if (status) {
    activeChips.push({
      key: 'status',
      label: `Status: ${statusLabel}`,
      onRemove: () => setStatus(''),
    })
  }
  if (searchInput.trim()) {
    activeChips.push({
      key: 'search',
      label: `Search: “${searchInput.trim()}”`,
      onRemove: () => {
        setSearchInput('')
        setSearch('')
      },
    })
  }

  const isLoading =
    metaLoading ||
    unitsQuery.loading ||
    squadsQuery.loading ||
    territoriesQuery.loading ||
    summaryQuery.loading ||
    recordsQuery.loading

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

  if (!range && !(meta && !meta.latestDate)) {
    return (
      <div className="page-loading">
        <span className="loading-mark">
          <LoaderCircle size={24} className="is-spinning" />
        </span>
        <strong>Loading attendance workspace</strong>
        <p>Reading the latest attendance date from the database…</p>
      </div>
    )
  }

  if (!meta?.latestDate) {
    const isManager = isManagerRole(user?.role)
    const employeeLabel = String(user?.displayName || user?.username || 'your account').trim()
    return (
      <div className="attendance-state-card">
        <EmptyState
          icon={CalendarX2}
          title={isManager ? 'No attendance dates available' : 'No attendance records found for your account'}
          description={isManager
            ? 'No attendance records are linked to this workspace yet.'
            : `No attendance entries are mapped to ${employeeLabel} yet. If you expect attendance here, ask your supervisor or HR to verify your employee ID in the attendance register.`}
        />
      </div>
    )
  }

  if (view === 'all') {
    return (
      <div className="attendance-workspace">
        <AllEmployeesView
          date={range.startDate}
          minDate={meta.minDate}
          maxDate={todayDate}
          onDateChange={setSingleDate}
          onBack={() => setView('day')}
        />
      </div>
    )
  }

  if (view === 'hr' || view === 'admin') {
    return (
      <div className="attendance-workspace">
        <PeriodSummaryView mode={view} meta={meta} onSwitchView={setView} />
      </div>
    )
  }

  const rangeLabel = rangeValid
    ? formatDateRange(range.startDate, range.endDate)
    : 'Selected date range'

  return (
    <div className="attendance-workspace">
      <section className="day-view-card">
        <DayViewHeader
          date={range.startDate}
          minDate={meta.minDate}
          maxDate={todayDate}
          summary={summaryQuery.data}
          loading={summaryQuery.loading || metaLoading}
          otherPresentCount={otherPresentCount}
          onDateChange={setSingleDate}
          onOpenAllEmployees={() => setView('all')}
          onOpenOtherEmployees={() => setShowOtherEmployees(true)}
          onViewChange={setView}
        />

        <div className="day-view-filters">
          <FilterBar
            startDate={range.startDate}
            endDate={range.endDate}
            minDate={meta.minDate}
            maxDate={todayDate}
            latestDate={meta.latestDate}
            status={status}
            statuses={meta.statuses}
            search={searchInput}
            rangeError={rangeError}
            loading={isLoading}
            hasActiveFilters={hasActiveFilters}
            onStartDateChange={(value) =>
              setRange((current) => ({ ...current, startDate: value }))
            }
            onEndDateChange={(value) =>
              setRange((current) => ({ ...current, endDate: value }))
            }
            onStatusChange={setStatus}
            onSearchChange={setSearchInput}
            onLatestDay={goToLatestDay}
            onClear={clearAll}
            onRefresh={refresh}
          />
        </div>
      </section>

      {rangeError ? (
        <section className="range-blocked">
          <div className="range-blocked-icon">
            <CalendarX2 size={24} />
          </div>
          <div>
            <span className="eyebrow">Date range</span>
            <h2>The date range needs attention</h2>
            <p>
              {rangeError} No attendance data is requested until the range is valid, so the
              snapshot and records cannot show misleading values.
            </p>
            <div className="range-blocked-actions">
              <button
                type="button"
                className="button button-primary button-small"
                onClick={goToLatestDay}
              >
                Use latest day
              </button>
              <button
                type="button"
                className="button button-secondary button-small"
                onClick={clearAll}
              >
                Reset filters
              </button>
            </div>
          </div>
        </section>
      ) : (
        <>
          <SummaryStrip
            summary={summaryQuery.data}
            loading={summaryQuery.loading}
            error={summaryQuery.error}
            onRetry={summaryQuery.reload}
            rangeLabel={rangeLabel}
          />

          <div className="workspace-grid">
            <HierarchyPanel
              unitsQuery={unitsQuery}
              squadsQuery={squadsQuery}
              selectedUnitId={unitId}
              selectedSquadId={squadId}
              rangeLabel={rangeLabel}
              onSelectUnit={handleSelectUnit}
              onSelectSquad={handleSelectSquad}
              onClearScope={clearScope}
            />

            <div className="workspace-main">
              <TerritoryPanel
                selectedUnit={selectedUnit}
                selectedSquad={selectedSquad}
                territoriesQuery={territoriesQuery}
                selectedTerritoryId={territoryId}
                onSelectTerritory={handleSelectTerritory}
                onClearTerritory={() => setTerritoryId(null)}
              />

              <RecordsTable
                recordsQuery={recordsQuery}
                summary={summaryQuery.data}
                page={page}
                size={pageSize}
                rangeLabel={rangeLabel}
                selectedUnit={selectedUnit}
                selectedSquad={selectedSquad}
                selectedTerritory={selectedTerritory}
                activeChips={activeChips}
                onClearAll={clearAll}
                onPageChange={setPage}
                onPageSizeChange={setPageSize}
              />
            </div>
          </div>
        </>
      )}

      <p className="workspace-footnote">
        Snapshot taken from the SQL Server table <code>dbo.Attendence</code> ·{' '}
        {formatDate(meta.minDate)} to {formatDate(meta.latestDate)}
      </p>

      {showOtherEmployees ? (
        <OtherEmployeesModal
          rows={otherEmployeesQuery.data?.content || []}
          loading={otherEmployeesQuery.loading}
          error={otherEmployeesQuery.error}
          onRetry={otherEmployeesQuery.reload}
          onClose={() => setShowOtherEmployees(false)}
        />
      ) : null}
    </div>
  )
}
