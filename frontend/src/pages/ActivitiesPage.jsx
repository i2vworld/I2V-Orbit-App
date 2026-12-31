import { useEffect, useMemo, useRef, useState } from 'react'
import { useLocation, useSearchParams } from 'react-router-dom'
import { FileSpreadsheet, ListChecks } from 'lucide-react'
import ActivityFilters, { MultiSelect } from '../components/activities/ActivityFilters'
import ActivityCard from '../components/activities/ActivityCard'
import ActivityDetailModal from '../components/activities/ActivityDetailModal'
import ActivityAnalysis from '../components/activities/ActivityAnalysis'
import EmptyState from '../components/EmptyState'
import ErrorState from '../components/ErrorState'
import { activitiesApi, resolveMediaUrl } from '../api/client'
import { useApiQuery } from '../hooks/useApiQuery'
import {
  formatFeedDate,
  formatFeedTime,
  parseActivityDate,
  resolveRange,
} from '../data/activities'
import { downloadReport, intCell, moneyCell, textCell } from '../utils/exportExcel'
import '../styles-activities.css'

const PAGE_SIZE = 100

const DEFAULT_FILTERS = {
  customFrom: '',
  customTo: '',
  brands: [],
  crops: [],
  kinds: [],
  geo: { unit: '', squad: '', territory: '', fot: '' },
}

const TABS = [
  { key: 'feed', label: 'Activities' },
  { key: 'analysis', label: 'Activity analysis' },
]

export default function ActivitiesPage() {
  const [searchParams] = useSearchParams()
  const location = useLocation()
  const requestedTab = searchParams.get('tab')
  const [tab, setTab] = useState(() => (requestedTab === 'analysis' ? 'analysis' : 'feed'))
  const [presets, setPresets] = useState({ feed: 'today', analysis: 'mtd' })
  const [filters, setFilters] = useState(DEFAULT_FILTERS)
  const [openId, setOpenId] = useState(null)
  const [ratings, setRatings] = useState({})
  const [exporting, setExporting] = useState(false)

  const [extraRows, setExtraRows] = useState([])
  const [morePage, setMorePage] = useState(1)
  const [loadingMore, setLoadingMore] = useState(false)
  const [moreError, setMoreError] = useState(null)
  const optionsSeededRef = useRef(false)

  useEffect(() => {
    if (requestedTab === 'analysis' || requestedTab === 'feed') {
      setTab(requestedTab)
    }
  }, [requestedTab, location.key])

  const activePreset = presets[tab]
  const setPreset = (preset) => setPresets((value) => ({ ...value, [tab]: preset }))

  const metaQuery = useApiQuery((signal) => activitiesApi.meta(signal), [])
  const meta = metaQuery.data

  const range = useMemo(
    () =>
      resolveRange(
        activePreset,
        meta?.latestDate,
        filters.customFrom,
        filters.customTo,
      ),
    [activePreset, meta?.latestDate, filters.customFrom, filters.customTo],
  )

  const typeOptions = meta?.activityTypes || []
  const brandOptions = meta?.brands || []
  const cropOptions = meta?.crops || []

  // Seed "all selected" option lists once the metadata arrives.
  useEffect(() => {
    if (!meta || optionsSeededRef.current) return
    optionsSeededRef.current = true
    setFilters((current) => ({
      ...current,
      kinds: [...(meta.activityTypes || [])],
      brands: [...(meta.brands || [])],
      crops: [...(meta.crops || [])],
    }))
  }, [meta])

  const geo = filters.geo
  const kindsAll =
    typeOptions.length > 0 && filters.kinds.length === typeOptions.length
  const kindsParam = kindsAll ? undefined : filters.kinds

  const listKey = [
    range.startDate,
    range.endDate,
    geo.unit,
    geo.squad,
    geo.territory,
    geo.fot,
    JSON.stringify(filters.kinds),
  ]

  const listQuery = useApiQuery(
    (signal) =>
      activitiesApi.list(
        {
          startDate: range.startDate,
          endDate: range.endDate,
          unit: geo.unit,
          squad: geo.squad,
          territory: geo.territory,
          fot: geo.fot,
          activityTypes: kindsParam,
          page: 0,
          size: PAGE_SIZE,
        },
        signal,
      ),
    listKey,
    { enabled: Boolean(meta) },
  )

  const summaryQuery = useApiQuery(
    (signal) =>
      activitiesApi.summary(
        {
          startDate: range.startDate,
          endDate: range.endDate,
          unit: geo.unit,
          squad: geo.squad,
          territory: geo.territory,
          fot: geo.fot,
          activityTypes: kindsParam,
        },
        signal,
      ),
    listKey,
    // The expensive analysis scan only runs when its tab is visible.
    { enabled: Boolean(meta) && tab === 'analysis' },
  )

  // A new filter combination invalidates every accumulated page.
  useEffect(() => {
    setExtraRows([])
    setMorePage(1)
    setMoreError(null)
  }, [listKey.join('|')])

  const rows = useMemo(
    () => [...(listQuery.data?.content || []), ...extraRows],
    [listQuery.data, extraRows],
  )
  const total = listQuery.data?.totalElements ?? 0

  const loadMore = async () => {
    if (loadingMore || !listQuery.data) return
    setLoadingMore(true)
    setMoreError(null)
    try {
      const next = await activitiesApi.list({
        startDate: range.startDate,
        endDate: range.endDate,
        unit: geo.unit,
        squad: geo.squad,
        territory: geo.territory,
        fot: geo.fot,
        activityTypes: kindsParam,
        page: morePage,
        size: PAGE_SIZE,
      })
      setExtraRows((current) => [...current, ...(next.content || [])])
      setMorePage((page) => page + 1)
    } catch (error) {
      if (error.name !== 'AbortError') setMoreError(error)
    } finally {
      setLoadingMore(false)
    }
  }

  const openIndex = openId ? rows.findIndex((row) => row.id === openId) : -1
  const setRating = (id, value) =>
    setRatings((current) => ({ ...current, [id]: value }))

  const handleExportFeed = async () => {
    if (exporting || rows.length === 0) return
    setExporting(true)
    try {
      const today = new Date().toISOString().slice(0, 10)
      const rangeLabel =
        range.startDate && range.endDate
          ? range.startDate === range.endDate
            ? range.startDate
            : `${range.startDate} to ${range.endDate}`
          : 'All dates'
      await downloadReport(`activities-${today}.xlsx`, {
        title: 'Activities report',
        subtitle: `${rangeLabel} · ${rows.length} activities`,
        columns: [14, 12, 9, 24, 18, 16, 16, 14, 20, 10, 12, 26, 22, 12, 40],
        sections: [
          {
            type: 'table',
            header: [
              'Activity ID', 'Date', 'Time', 'Activity type', 'Unit', 'Squad',
              'Territory', 'FOT', 'Village', 'Growers', 'Expense', 'Remarks',
              'Officer', 'Officer ID', 'Photo',
            ],
            rows: rows.map((row) => {
              const when = parseActivityDate(row.activityDate)
              const createdAt = parseActivityDate(row.createdDate) || when
              const valid = when && !Number.isNaN(when.getTime())
              const validCreated = createdAt && !Number.isNaN(createdAt.getTime())
              return [
                textCell(row.id),
                textCell(valid ? formatFeedDate(when) : ''),
                textCell(validCreated ? formatFeedTime(createdAt) : ''),
                textCell(row.kind),
                textCell(row.unit),
                textCell(row.squad),
                textCell(row.territory),
                textCell(row.fot),
                textCell(row.village),
                intCell(row.growers),
                moneyCell(row.expense),
                textCell(row.remarks),
                textCell(row.officerName || row.officerId),
                textCell(row.officerId),
                textCell(resolveMediaUrl(row.photos?.[0] || '')),
              ]
            }),
          },
        ],
      })
    } finally {
      setExporting(false)
    }
  }

  const kindsLabelFor = (selected, allSelected) =>
    allSelected
      ? `All activities (${total})`
      : selected.length === 1
        ? selected[0]
        : `${selected.length} types`

  const filterRow = (
    <ActivityFilters
      filters={filters}
      onFiltersChange={setFilters}
      datePreset={activePreset}
      onDatePresetChange={setPreset}
      brandOptions={brandOptions}
      cropOptions={cropOptions}
      rows={rows}
    />
  )

  if (metaQuery.error) {
    return (
      <div className="activities-page">
        <ErrorState
          error={metaQuery.error}
          onRetry={metaQuery.reload}
          title="Unable to load activity metadata"
        />
      </div>
    )
  }

  return (
    <div className="activities-page">
      <nav className="sub-tabs activities-tabs" aria-label="Activities sections">
        {TABS.map((entry) => (
          <button
            key={entry.key}
            type="button"
            className={`sub-tab ${tab === entry.key ? 'is-active' : ''}`}
            aria-pressed={tab === entry.key}
            onClick={() => setTab(entry.key)}
          >
            {entry.label}
          </button>
        ))}
      </nav>

      {tab === 'feed' ? (
        <>
          {filterRow}

          <div className="act-feed-toolbar">
            <MultiSelect
              icon={ListChecks}
              options={typeOptions}
              selected={filters.kinds}
              onChange={(value) => setFilters({ ...filters, kinds: value })}
              allLabel="All activity types"
              searchPlaceholder="Search activity types..."
              labelFor={kindsLabelFor}
            />
            <button
              type="button"
              className="act-export-button"
              onClick={handleExportFeed}
              disabled={exporting || rows.length === 0}
              aria-label="Export activities to Excel"
              title="Export to Excel"
            >
              <FileSpreadsheet size={17} />
            </button>
          </div>

          {listQuery.error ? (
            <ErrorState
              error={listQuery.error}
              onRetry={listQuery.reload}
              title="Unable to load activities"
            />
          ) : rows.length === 0 && !listQuery.loading ? (
            <EmptyState
              title="No activities match"
              description="Try a different date range or clear the geography and activity-type filters."
            />
          ) : (
            <>
              <div className="act-grid">
                {rows.map((activity) => (
                  <ActivityCard
                    key={activity.id}
                    activity={activity}
                    onOpen={setOpenId}
                    rating={ratings[activity.id] ?? activity.rating ?? 0}
                    onRate={(value) => setRating(activity.id, value)}
                  />
                ))}
              </div>

              {rows.length < total && (
                <div className="act-load-more">
                  {moreError ? (
                    <ErrorState
                      error={moreError}
                      onRetry={loadMore}
                      title="Unable to load more activities"
                    />
                  ) : (
                    <button
                      type="button"
                      className="button button-primary"
                      onClick={loadMore}
                      disabled={loadingMore}
                    >
                      {loadingMore
                        ? 'Loading…'
                        : `Load more (${total - rows.length} remaining)`}
                    </button>
                  )}
                </div>
              )}
            </>
          )}
        </>
      ) : (
        <>
          {filterRow}
          {summaryQuery.error ? (
            <ErrorState
              error={summaryQuery.error}
              onRetry={summaryQuery.reload}
              title="Unable to load the activity analysis"
            />
          ) : summaryQuery.data ? (
            <ActivityAnalysis
              summary={summaryQuery.data}
              filters={filters}
              onFiltersChange={setFilters}
              typeOptions={typeOptions}
              datePreset={activePreset}
            />
          ) : (
            <div className="act-analysis-placeholder" />
          )}
        </>
      )}

      {openIndex >= 0 && (
        <ActivityDetailModal
          activity={rows[openIndex]}
          index={openIndex}
          total={rows.length}
          onPrev={() => setOpenId(rows[openIndex - 1].id)}
          onNext={() => setOpenId(rows[openIndex + 1].id)}
          onClose={() => setOpenId(null)}
          rating={ratings[rows[openIndex].id] ?? rows[openIndex].rating ?? 0}
          onRate={(value) => setRating(rows[openIndex].id, value)}
        />
      )}
    </div>
  )
}
