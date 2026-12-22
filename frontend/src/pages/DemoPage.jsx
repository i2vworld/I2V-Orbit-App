import { useEffect, useMemo, useRef, useState } from 'react'
import { useLocation, useSearchParams } from 'react-router-dom'
import {
  ArrowUpRight,
  CalendarDays,
  FileSpreadsheet,
  Filter,
  LayoutGrid,
  Leaf,
  LineChart,
  MapPin,
  Maximize2,
  Minimize2,
  Package,
  Search,
  Sprout,
  Tag,
  User,
  Users,
} from 'lucide-react'
import ActivityFilters from '../components/activities/ActivityFilters'
import AnimatedNumber from '../components/AnimatedNumber'
import ErrorState from '../components/ErrorState'
import { activitiesApi, demosApi } from '../api/client'
import { useApiQuery } from '../hooks/useApiQuery'
import { formatDate, formatDdMmYyyy, formatNumber } from '../utils/format'
import { resolveRange } from '../data/activities'
import {
  decimalCell,
  downloadReport,
  intCell,
  textCell,
} from '../utils/exportExcel'
import '../styles-activities.css'
import '../styles-demo.css'

const EMPTY_FILTERS = {
  customFrom: '',
  customTo: '',
  brands: [],
  crops: [],
  kinds: [],
  geo: { unit: '', squad: '', territory: '', fot: '' },
}

const SUB_TABS = [
  { key: 'demos', label: 'Demos' },
  { key: 'growers', label: 'Growers list' },
  { key: 'crops', label: 'Crops' },
]

const SOURCES = [
  { key: '', label: 'All' },
  { key: 'CP', label: 'CP' },
  { key: 'Seed', label: 'Seed' },
]

const STATUS_TONES = {
  'Demo initiated': 'blue',
  'Field day': 'green',
  'Repeat application': 'orange',
  Terminated: 'red',
}

const GEO_LEVELS = [
  { key: 'unit', label: 'Unit', field: 'byUnit' },
  { key: 'squad', label: 'Squad', field: 'bySquad' },
  { key: 'territory', label: 'Territory', field: 'byTerritory' },
  { key: 'fot', label: 'FOT', field: 'byFot' },
]

function statusTone(status) {
  return STATUS_TONES[status] || 'gray'
}

function demoStatusKey(label) {
  return String(label || '').trim().toLowerCase().replace(/\s+/g, '-')
}

function formatAcres(value) {
  const acres = Number(value)
  if (!Number.isFinite(acres)) return '—'
  return new Intl.NumberFormat('en-IN', { maximumFractionDigits: 2 }).format(acres)
}

function formatQuantity(value) {
  const text = String(value ?? '').trim()
  if (!text) return ''
  return /[a-z]/i.test(text) ? text.toUpperCase() : `${text}PC`
}

function rangeLabelOf(range) {
  if (!range.startDate || !range.endDate) return 'Choose both dates'
  return range.startDate === range.endDate
    ? formatDate(range.startDate)
    : `${formatDate(range.startDate)} – ${formatDate(range.endDate)}`
}

/* ------------------------------------------------------------------ */
/* Shared bits                                                         */
/* ------------------------------------------------------------------ */

function KpiCard({
  label,
  value,
  note,
  primary,
  loading,
  format = formatNumber,
  round = true,
}) {
  return (
    <article className={`demo-kpi ${primary ? 'is-primary' : ''}`}>
      <span className="demo-kpi-label">{label}</span>
      {loading ? (
        <span className="skeleton skeleton-value" />
      ) : (
        <strong>
          {typeof value === 'number' && Number.isFinite(value) ? (
            <AnimatedNumber value={value} format={format} round={round} duration={680} />
          ) : (
            value
          )}
        </strong>
      )}
      {note ? <small>{note}</small> : null}
    </article>
  )
}

function BarRow({ label, value, max, tone = 'green', onClick }) {
  const width = max > 0 ? Math.max(2, (value / max) * 100) : 0
  return (
    <button
      type="button"
      className={`demo-bar-row ${onClick ? 'is-action' : ''}`}
      onClick={onClick}
      disabled={!onClick}
    >
      <span className="demo-bar-label">{label}</span>
      <span className={`demo-bar-track is-${tone}`}>
        <i style={{ width: `${width}%` }} />
      </span>
      <strong>{formatNumber(value)}</strong>
    </button>
  )
}

function DemoPanel({ icon: Icon, title, note, action, rows, tone = 'green', onSelect }) {
  const max = Math.max(...(rows || []).map((row) => row.count), 1)
  return (
    <article className="demo-panel">
      <header>
        <div>
          <span className="demo-panel-title"><Icon size={17} /> {title}</span>
          {note ? <small>{note}</small> : null}
        </div>
        {action}
      </header>
      <div className="demo-panel-body">
        {(rows || []).length === 0 ? (
          <p className="demo-empty">No demos for these filters.</p>
        ) : (
          rows.map((row) => (
            <BarRow
              key={row.key}
              label={row.key}
              value={row.count}
              max={max}
              tone={tone}
              onClick={onSelect ? () => onSelect(row.key) : undefined}
            />
          ))
        )}
      </div>
    </article>
  )
}

function ProgressByStage({ statuses, total }) {
  const maximum = Math.max(...statuses.map((item) => item.count), 1)
  return (
    <section className="demo-stage-board" aria-label="Demo progress by stage">
      <header className="demo-section-heading">
        <div>
          <span className="demo-section-kicker">Portfolio flow</span>
          <h2>Progress by stage</h2>
        </div>
        <span className="demo-stage-total">{formatNumber(total)} records</span>
      </header>
      <div className="demo-stage-grid">
        {statuses.map((item) => (
          <article className={`demo-stage-card is-${statusTone(item.label)}`} key={item.key}>
            <div className="demo-stage-top">
              <span className="demo-stage-mark" />
              <span>{item.label}</span>
            </div>
            <strong>{formatNumber(item.count)}</strong>
            <span className="demo-stage-track">
              <i style={{ width: `${total > 0 ? (item.count / total) * 100 : 0}%` }} />
            </span>
            <small>{maximum > 0 ? `${Math.round((item.count / maximum) * 100)}% of leading stage` : 'No records'}</small>
          </article>
        ))}
      </div>
    </section>
  )
}

function EfficacyBar({ row }) {
  const total = Number(row.demos) || 0
  const rated = row.good + row.average + row.bad
  if (total <= 0) return <span className="demo-eff-empty">—</span>
  return (
    <span className="demo-efficacy">
      <span className="demo-eff-bar" aria-hidden="true">
        {row.good > 0 && <i className="is-good" style={{ width: `${(row.good / total) * 100}%` }} />}
        {row.average > 0 && <i className="is-average" style={{ width: `${(row.average / total) * 100}%` }} />}
        {row.bad > 0 && <i className="is-bad" style={{ width: `${(row.bad / total) * 100}%` }} />}
        {row.pending > 0 && <i className="is-pending" style={{ width: `${(row.pending / total) * 100}%` }} />}
      </span>
    </span>
  )
}

function ProductsTable({ products, onFocus }) {
  return (
    <div className="demo-table-wrap">
      <table className="demo-table demo-products-table">
        <thead>
          <tr>
            <th>Product</th>
            <th>Demos</th>
            <th>Acres</th>
            <th>Growers</th>
            <th className="demo-eff-col">Efficacy</th>
            <th>% Good</th>
          </tr>
        </thead>
        <tbody>
          {products.map((row) => (
            <tr
              key={row.product}
              onClick={() => onFocus?.(row.product)}
              title="Filter by this product"
            >
              <td className="demo-product-name">{row.product}</td>
              <td>{formatNumber(row.demos)}</td>
              <td>{formatNumber(Math.round(row.acres))}</td>
              <td>{formatNumber(row.growers)}</td>
              <td className="demo-eff-col"><EfficacyBar row={row} /></td>
              <td>
                {row.good + row.average + row.bad > 0
                  ? `${row.goodPercent}%`
                  : '—'}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

function GrowersTable({ rows }) {
  return (
    <div className="demo-table-wrap demo-table-scroll">
      <table className="demo-table">
        <thead>
          <tr>
            <th>Farmer</th>
            <th>Mobile</th>
            <th>Village</th>
            <th>FOT</th>
            <th>Demos</th>
            <th>Acres</th>
            <th>Brands</th>
            <th>Crops</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={row.key}>
              <td className="demo-product-name">{row.name || '—'}</td>
              <td>{row.mobile || '—'}</td>
              <td>{row.village || '—'}</td>
              <td>{row.fot || '—'}</td>
              <td>{formatNumber(row.demos)}</td>
              <td>{formatNumber(Math.round(row.acres))}</td>
              <td>{row.brands || '—'}</td>
              <td>{row.crops || '—'}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

function CropsTable({ rows }) {
  return (
    <div className="demo-table-wrap demo-table-scroll">
      <table className="demo-table">
        <thead>
          <tr>
            <th>Crop</th>
            <th>Demos</th>
            <th>Acres</th>
            <th>Growers</th>
            <th>Efficacy</th>
            <th>% Good</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={row.crop}>
              <td className="demo-product-name">{row.crop}</td>
              <td>{formatNumber(row.demos)}</td>
              <td>{formatNumber(Math.round(row.acres))}</td>
              <td>{formatNumber(row.growers)}</td>
              <td><EfficacyBar row={row} /></td>
              <td>
                {row.good + row.average + row.bad > 0
                  ? `${row.goodPercent}%`
                  : '—'}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

function DemoCard({ demo }) {
  // Completed demos are shown in green in the reference card view.
  const tone = String(demo.status || '').toLowerCase() === 'terminated'
    ? 'green'
    : statusTone(demo.status)
  const quantity = formatQuantity(demo.quantity)
  const location = demo.village || demo.fot || demo.territory || demo.squad || '—'
  return (
    <article className={`demo-card is-${tone}`}>
      <div className="demo-card-head">
        <h3>{demo.product || 'Unbranded'}</h3>
        <span className={`demo-card-status is-${tone}`}>
          {String(demo.status || '—').toUpperCase()}
        </span>
      </div>
      {quantity ? <span className="demo-card-quantity">{quantity}</span> : null}
      <div className="demo-card-meta">
        <span className="demo-card-crop">{String(demo.crop || '—').toUpperCase()}</span>
        <span className="demo-card-acres">· {formatAcres(demo.acres)} ac</span>
        {demo.efficacy ? (
          <span className={`demo-card-efficacy is-${String(demo.efficacy).toLowerCase()}`}>
            {demo.efficacy}
          </span>
        ) : null}
      </div>
      <div className="demo-card-divider" />
      <div className="demo-card-foot">
        <span title={demo.farmer || ''}><User size={14} /> {demo.farmer || '—'}</span>
        <span title={location}><MapPin size={14} /> {location}</span>
        <span><CalendarDays size={14} /> {demo.date ? formatDdMmYyyy(demo.date) : '—'}</span>
      </div>
    </article>
  )
}

function DemoCardGrid({ rows }) {
  if (rows.length === 0) {
    return <p className="demo-empty">No demos match these filters.</p>
  }
  return (
    <div className="demo-card-grid">
      {rows.map((demo) => (
        <DemoCard key={`${demo.source}-${demo.id}`} demo={demo} />
      ))}
    </div>
  )
}

/* ------------------------------------------------------------------ */
/* Page                                                                */
/* ------------------------------------------------------------------ */

export default function DemoPage() {
  const [searchParams] = useSearchParams()
  const location = useLocation()
  const requestedTab = searchParams.get('tab')
  const requestedView = searchParams.get('view')
  const [subTab, setSubTab] = useState(() =>
    ['demos', 'growers', 'crops'].includes(requestedTab) ? requestedTab : 'demos',
  )
  const [view, setView] = useState(() => (requestedView === 'demos' ? 'demos' : 'summary'))
  const [source, setSource] = useState('')
  const [preset, setPreset] = useState('mtd')
  const [filters, setFilters] = useState(EMPTY_FILTERS)
  const [demoSearch, setDemoSearch] = useState('')
  const [demoStatus, setDemoStatus] = useState('')
  const [geoLevel, setGeoLevel] = useState('squad')
  const [exporting, setExporting] = useState(false)
  const [fullscreen, setFullscreen] = useState(false)
  const pageRef = useRef(null)

  useEffect(() => {
    if (['demos', 'growers', 'crops'].includes(requestedTab)) setSubTab(requestedTab)
    if (requestedView === 'demos' || requestedView === 'summary') setView(requestedView)
  }, [requestedTab, requestedView, location.key])

  const metaQuery = useApiQuery((signal) => activitiesApi.meta(signal), [])
  const meta = metaQuery.data

  const range = useMemo(
    () => resolveRange(preset, meta?.latestDate, filters.customFrom, filters.customTo),
    [preset, meta?.latestDate, filters.customFrom, filters.customTo],
  )
  const rangeReady = Boolean(range.startDate && range.endDate)

  const queryKey = [
    range.startDate,
    range.endDate,
    source,
    filters.geo.unit,
    filters.geo.squad,
    filters.geo.territory,
    filters.geo.fot,
    JSON.stringify(filters.brands),
    JSON.stringify(filters.crops),
  ]

  const demosQuery = useApiQuery(
    (signal) =>
      demosApi.summary(
        {
          ...range,
          source: source || undefined,
          unit: filters.geo.unit,
          squad: filters.geo.squad,
          territory: filters.geo.territory,
          fot: filters.geo.fot,
          brands: filters.brands.length > 0 ? filters.brands : undefined,
          crops: filters.crops.length > 0 ? filters.crops : undefined,
        },
        signal,
      ),
    queryKey,
    { enabled: Boolean(meta) && rangeReady },
  )

  const data = demosQuery.data
  const kpis = data?.kpis || {
    totalDemos: 0,
    cpDemos: 0,
    seedDemos: 0,
    growers: 0,
    fots: 0,
    brands: 0,
    rated: 0,
    good: 0,
    goodPercent: 0,
  }
  const products = data?.products || []
  const demos = data?.demos || []
  const growers = data?.growers || []
  const cropRows = data?.cropRows || []
  const statuses = data?.statuses || []
  const rangeLabel = rangeLabelOf(range)
  const loading = demosQuery.loading

  const visibleDemos = useMemo(() => {
    const term = demoSearch.trim().toLowerCase()
    return demos.filter((row) => {
      if (demoStatus && demoStatusKey(row.status) !== demoStatus) return false
      if (!term) return true
      return [
        row.product, row.crop, row.farmer, row.fot, row.village,
        row.territory, row.squad, row.unit, row.status, row.efficacy, row.source,
      ].some((value) => String(value || '').toLowerCase().includes(term))
    })
  }, [demos, demoSearch, demoStatus])

  const summaryFiltersActive = filters.brands.length > 0
    || filters.crops.length > 0
    || Boolean(filters.geo.unit || filters.geo.squad || filters.geo.territory || filters.geo.fot)

  const summaryFilterText = [
    ...filters.brands,
    ...filters.crops,
    [filters.geo.unit, filters.geo.squad, filters.geo.territory, filters.geo.fot]
      .filter(Boolean)
      .join(' › '),
  ].filter(Boolean).join(' · ')

  const clearSummaryFilters = () => {
    patchFilters({ brands: [], crops: [], geo: { unit: '', squad: '', territory: '', fot: '' } })
    setSource('')
    setDemoSearch('')
    setDemoStatus('')
  }

  const patchFilters = (values) =>
    setFilters((current) => ({ ...current, ...values }))

  const geoField = GEO_LEVELS.find((item) => item.key === geoLevel)?.field || 'bySquad'

  useEffect(() => {
    const onChange = () => setFullscreen(Boolean(document.fullscreenElement))
    document.addEventListener('fullscreenchange', onChange)
    return () => document.removeEventListener('fullscreenchange', onChange)
  }, [])

  const toggleFullscreen = () => {
    if (!document.fullscreenElement) {
      pageRef.current?.requestFullscreen?.()
    } else {
      document.exitFullscreen?.()
    }
  }

  const focusProduct = (product) => {
    patchFilters({ brands: [product] })
    setView('demos')
  }

  const exportSummary = async () => {
    if (exporting || !data) return
    setExporting(true)
    try {
      const today = new Date().toISOString().slice(0, 10)
      await downloadReport(`demos-summary-${today}.xlsx`, {
        title: 'Demos summary',
        subtitle: `${rangeLabel} · ${formatNumber(kpis.totalDemos)} demos`,
        columns: [24, 10, 10, 10, 36, 10],
        sections: [
          {
            type: 'kpi',
            rows: [
              ['Total demos', intCell(kpis.totalDemos)],
              ['CP demos', intCell(kpis.cpDemos)],
              ['Seed demos', intCell(kpis.seedDemos)],
              ['Growers', intCell(kpis.growers)],
              ['FOTs', intCell(kpis.fots)],
              ['Brands', intCell(kpis.brands)],
              ['Efficacy', textCell(`${kpis.goodPercent}% good · ${kpis.rated} rated`)],
            ],
          },
          {
            type: 'table',
            title: 'Products',
            header: ['Product', 'Demos', 'Acres', 'Growers', 'Efficacy', '% good'],
            rows: products.map((row) => [
              textCell(row.product),
              intCell(row.demos),
              decimalCell(row.acres),
              intCell(row.growers),
              textCell(
                `${row.good} good · ${row.average} average · ${row.bad} bad · ${row.pending} pending`,
              ),
              textCell(row.good + row.average + row.bad > 0 ? `${row.goodPercent}%` : '—'),
            ]),
          },
        ],
      })
    } finally {
      setExporting(false)
    }
  }

  const exportDemos = async () => {
    if (exporting || visibleDemos.length === 0) return
    setExporting(true)
    try {
      const today = new Date().toISOString().slice(0, 10)
      await downloadReport(`demos-${today}.xlsx`, {
        title: 'Demos',
        subtitle: `${rangeLabel} · ${formatNumber(visibleDemos.length)} rows`,
        columns: [20, 20, 12, 10, 12, 12, 12, 10, 16, 8],
        sections: [
          {
            type: 'table',
            header: [
              'Farmer', 'Product', 'Crop', 'Quantity', 'Date', 'Status',
              'Efficacy', 'Acres', 'FOT', 'Source',
            ],
            rows: visibleDemos.map((row) => [
              textCell(row.farmer),
              textCell(row.product),
              textCell(row.crop),
              textCell(formatQuantity(row.quantity)),
              textCell(row.date ? formatDdMmYyyy(row.date) : ''),
              textCell(row.status),
              textCell(row.efficacy || 'Pending'),
              decimalCell(row.acres),
              textCell(row.fot),
              textCell(row.source),
            ]),
          },
        ],
      })
    } finally {
      setExporting(false)
    }
  }

  if (metaQuery.error && !meta) {
    return (
      <div className="demo-page">
        <ErrorState
          error={metaQuery.error}
          onRetry={metaQuery.reload}
          title="Unable to load demo data"
        />
      </div>
    )
  }

  return (
    <div className="demo-page" ref={pageRef}>
      <nav className="demo-subtabs" aria-label="Demo sections">
        {SUB_TABS.map((item) => (
          <button
            key={item.key}
            type="button"
            className={subTab === item.key ? 'is-active' : ''}
            aria-pressed={subTab === item.key}
            onClick={() => setSubTab(item.key)}
          >
            {item.label}
          </button>
        ))}
      </nav>

      <div className="demo-toolbar">
        <ActivityFilters
          filters={filters}
          onFiltersChange={patchFilters}
          datePreset={preset}
          onDatePresetChange={setPreset}
          brandOptions={data?.brands || []}
          cropOptions={data?.cropOptions || []}
          rows={data?.geo || []}
        />

        <div className="demo-toolbar-right">
          {subTab === 'demos' && view === 'demos' && (
            <div className="demo-source-chips">
              <button
                type="button"
                className={`demo-source-chip is-cp ${source === 'CP' ? 'is-active' : ''}`}
                aria-pressed={source === 'CP'}
                onClick={() => setSource(source === 'CP' ? '' : 'CP')}
              >
                CP Demo <span>{formatNumber(kpis.cpDemos)}</span>
              </button>
              <button
                type="button"
                className={`demo-source-chip is-seed ${source === 'Seed' ? 'is-active' : ''}`}
                aria-pressed={source === 'Seed'}
                onClick={() => setSource(source === 'Seed' ? '' : 'Seed')}
              >
                Seed Demo <span>{formatNumber(kpis.seedDemos)}</span>
              </button>
            </div>
          )}
          {subTab === 'demos' && (
            <div className="demo-view-toggle">
              <button
                type="button"
                className={view === 'summary' ? 'is-active' : ''}
                aria-pressed={view === 'summary'}
                onClick={() => setView('summary')}
              >
                <LineChart size={15} /> Summary
              </button>
              <button
                type="button"
                className={view === 'demos' ? 'is-active' : ''}
                aria-pressed={view === 'demos'}
                onClick={() => setView('demos')}
              >
                <LayoutGrid size={15} /> Demos
              </button>
            </div>
          )}
          <button
            type="button"
            className="demo-export"
            onClick={exportSummary}
            disabled={exporting || !data}
            aria-label="Export demos summary"
            title="Export demos summary"
          >
            <FileSpreadsheet size={17} />
          </button>
          <button
            type="button"
            className="demo-export"
            onClick={exportDemos}
            disabled={exporting || visibleDemos.length === 0}
            aria-label="Export demo rows"
            title="Export demo rows"
          >
            <FileSpreadsheet size={17} />
          </button>
        </div>
      </div>

      {demosQuery.error && !data ? (
        <ErrorState
          error={demosQuery.error}
          onRetry={demosQuery.reload}
          title="Unable to load demos"
        />
      ) : loading && !data ? (
        <div className="demo-loading">
          <span className="mapv-spinner" />
          Loading demos…
        </div>
      ) : subTab === 'growers' ? (
        <section className="demo-table-card">
          <header className="demo-table-head">
            <span><Users size={18} /> Growers list</span>
            <small>{formatNumber(growers.length)} growers · {rangeLabel}</small>
          </header>
          {growers.length > 0 ? (
            <GrowersTable rows={growers} />
          ) : (
            <p className="demo-empty">No growers for these filters.</p>
          )}
        </section>
      ) : subTab === 'crops' ? (
        <section className="demo-table-card">
          <header className="demo-table-head">
            <span><Leaf size={18} /> Crops</span>
            <small>{formatNumber(cropRows.length)} crops · {rangeLabel}</small>
          </header>
          {cropRows.length > 0 ? (
            <CropsTable rows={cropRows} />
          ) : (
            <p className="demo-empty">No crops for these filters.</p>
          )}
        </section>
      ) : view === 'demos' ? (
        <>
          {summaryFiltersActive && (
            <div className="demo-filter-banner">
              <span><Filter size={15} /> Filtered from summary:</span>
              {summaryFilterText ? <em>{summaryFilterText}</em> : null}
              <button type="button" onClick={clearSummaryFilters}>Show all demos</button>
            </div>
          )}
          <section className="demo-all-tools" aria-label="Demo filters">
            <label className="demo-all-search">
              <Search size={16} />
              <input
                type="search"
                value={demoSearch}
                onChange={(event) => setDemoSearch(event.target.value)}
                placeholder="Search by crop, brand, farmer, FOT, status..."
                aria-label="Search demos"
              />
            </label>
            <div className="demo-status-row">
              {statuses.map((item) => (
                <button
                  key={item.key}
                  type="button"
                  className={`demo-status-chip is-${statusTone(item.label)} ${demoStatus === item.key ? 'is-active' : ''}`}
                  aria-pressed={demoStatus === item.key}
                  onClick={() => setDemoStatus(demoStatus === item.key ? '' : item.key)}
                >
                  <i className={`demo-dot is-${statusTone(item.label)}`} />
                  {item.label}
                  <strong>{formatNumber(item.count)}</strong>
                </button>
              ))}
            </div>
            <span className="demo-all-count">{formatNumber(visibleDemos.length)} demos</span>
          </section>
          <DemoCardGrid rows={visibleDemos} />
        </>
      ) : (
        <>
          <section className="demo-hero">
            <div className="demo-hero-copy">
              <span className="demo-section-kicker">FIELD TRIALS / PERFORMANCE</span>
              <h1>Field trial intelligence</h1>
              <p>Product adoption, grower coverage and efficacy across your demo portfolio.</p>
              <span className="demo-range-badge"><CalendarDays size={14} /> {rangeLabel}</span>
            </div>
            <div className="demo-hero-controls">
              <span className="demo-control-label">SOURCE</span>
              <div className="demo-source-toggle" role="group" aria-label="Demo source">
                {SOURCES.map((item) => (
                  <button
                    key={item.key || 'all'}
                    type="button"
                    className={source === item.key ? 'is-active' : ''}
                    aria-pressed={source === item.key}
                    onClick={() => setSource(item.key)}
                  >
                    {item.label}
                  </button>
                ))}
              </div>
              <button
                type="button"
                className="demo-view-demos"
                onClick={() => setView('demos')}
              >
                <LayoutGrid size={15} /> All demos
              </button>
              <button
                type="button"
                className="demo-fullscreen"
                onClick={toggleFullscreen}
                aria-label={fullscreen ? 'Exit fullscreen' : 'Enter fullscreen'}
              >
                {fullscreen ? <Minimize2 size={18} /> : <Maximize2 size={18} />}
              </button>
            </div>
          </section>

          <div className="demo-kpis">
            <KpiCard
              label="Total demos"
              value={kpis.totalDemos}
              note={`${formatNumber(kpis.cpDemos)} CP · ${formatNumber(kpis.seedDemos)} Seed`}
              primary
              loading={loading && !data}
            />
            <KpiCard
              label="Growers"
              value={kpis.growers}
              note="distinct farmers"
              loading={loading && !data}
            />
            <KpiCard
              label="FOTs"
              value={kpis.fots}
              note="field officer teams"
              loading={loading && !data}
            />
            <KpiCard
              label="Brands"
              value={kpis.brands}
              note="distinct brands"
              loading={loading && !data}
            />
            <KpiCard
              label="Efficacy"
              value={kpis.goodPercent}
              format={(number) => `${number}%`}
              round={false}
              note={`rated good · ${formatNumber(kpis.rated)} rated`}
              loading={loading && !data}
            />
          </div>

          <ProgressByStage statuses={statuses} total={kpis.totalDemos} />

          <div className="demo-insight-grid">
            <div className="demo-insight-main">
              <DemoPanel
                icon={Tag}
                title="Product adoption"
                note="Select a product to filter this report"
                rows={(data?.byBrand || []).slice(0, 8)}
                tone="brand"
                onSelect={focusProduct}
              />

              <section className="demo-table-card demo-products-card">
                <header className="demo-table-head">
                  <div className="demo-table-heading-copy">
                    <span><Package size={18} /> Product performance</span>
                    <small>Coverage and reported efficacy by product</small>
                  </div>
                  <div className="demo-legend">
                    <span><i className="demo-dot is-green" /> Good</span>
                    <span><i className="demo-dot is-amber" /> Average</span>
                    <span><i className="demo-dot is-red" /> Bad</span>
                    <span><i className="demo-dot is-gray" /> Pending</span>
                  </div>
                </header>
                {products.length > 0 ? (
                  <ProductsTable products={products} onFocus={focusProduct} />
                ) : (
                  <p className="demo-empty">No product demos for these filters.</p>
                )}
              </section>
            </div>

            <aside className="demo-insight-side">
              <DemoPanel
                icon={MapPin}
                title="Geographic coverage"
                rows={(data?.[geoField] || []).slice(0, 8)}
                tone="green"
                action={
                  <div className="demo-geo-toggle" role="group" aria-label="Geography level">
                    {GEO_LEVELS.map((item) => (
                      <button
                        key={item.key}
                        type="button"
                        className={geoLevel === item.key ? 'is-active' : ''}
                        aria-pressed={geoLevel === item.key}
                        onClick={() => setGeoLevel(item.key)}
                      >
                        {item.label}
                      </button>
                    ))}
                  </div>
                }
              />
              <DemoPanel
                icon={Leaf}
                title="Crop mix"
                note="Demos by recorded crop"
                rows={(data?.byCrop || []).slice(0, 7)}
                tone="green"
              />
              <section className="demo-quality-note">
                <span className="demo-quality-icon"><Sprout size={17} /></span>
                <div>
                  <strong>{formatNumber(kpis.rated)} efficacy reports</strong>
                  <small>{formatNumber(kpis.good)} rated good · {formatNumber(kpis.goodPercent)}% of rated trials</small>
                </div>
                <ArrowUpRight size={16} />
              </section>
            </aside>
          </div>
        </>
      )}
    </div>
  )
}
