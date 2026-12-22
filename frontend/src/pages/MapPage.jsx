import { useEffect, useMemo, useRef, useState } from 'react'
import {
  Crosshair,
  IndianRupee,
  Layers,
  Leaf,
  MapPin,
  Package,
  Sprout,
  Tag,
  TrendingUp,
  Users,
  X,
} from 'lucide-react'
import L from 'leaflet'
import 'leaflet/dist/leaflet.css'
import 'leaflet.markercluster'
import 'leaflet.markercluster/dist/MarkerCluster.css'
import 'leaflet.markercluster/dist/MarkerCluster.Default.css'
import ActivityFilters, { MultiSelect } from '../components/activities/ActivityFilters'
import AnimatedNumber from '../components/AnimatedNumber'
import ErrorState from '../components/ErrorState'
import SpendInsights from '../components/map/SpendInsights'
import { activitiesApi } from '../api/client'
import { useApiQuery } from '../hooks/useApiQuery'
import { usePresence } from '../hooks/usePresence'
import { formatDate, formatNumber } from '../utils/format'
import { formatInr, resolveRange } from '../data/activities'
import '../styles-activities.css'
import '../styles-map.css'

const INDIA_CENTER = [21.8, 79.5]

const BASEMAPS = {
  street: {
    url: 'https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png',
    attribution: '&copy; OpenStreetMap contributors',
    maxZoom: 19,
  },
  satellite: {
    url: 'https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}',
    attribution: 'Tiles &copy; Esri',
    maxZoom: 18,
  },
}

const EMPTY_FILTERS = {
  customFrom: '',
  customTo: '',
  brands: [],
  crops: [],
  kinds: [],
  geo: { unit: '', squad: '', territory: '', fot: '' },
}

const CHIP_TONES = ['violet', 'amber', 'teal', 'teal']

function formatDecimalInr(value) {
  const number = Number(value)
  if (!Number.isFinite(number)) return '₹0'
  return `₹${new Intl.NumberFormat('en-IN', { maximumFractionDigits: 1 }).format(number)}`
}

function compactNumber(value) {
  const number = Number(value) || 0
  if (number >= 100000) return `${Math.round(number / 1000)}k`
  if (number >= 1000) {
    const thousands = number / 1000
    return `${thousands >= 10 ? Math.round(thousands) : thousands.toFixed(1)}k`
  }
  return String(Math.round(number))
}

function bubbleTone(value) {
  if (value >= 150) return 'high'
  if (value >= 25) return 'mid'
  return 'low'
}

function bubbleIcon(value, isCluster) {
  const number = Number(value) || 0
  const size = number >= 500 ? 58 : number >= 150 ? 50 : number >= 50 ? 42 : number >= 10 ? 34 : 28
  const tone = bubbleTone(number)
  return L.divIcon({
    className: 'mapv-bubble-wrap',
    html: `<span class="mapv-bubble mapv-bubble-${tone}${isCluster ? ' is-cluster' : ''}" style="width:${size}px;height:${size}px">${compactNumber(number)}</span>`,
    iconSize: [size, size],
    iconAnchor: [size / 2, size / 2],
    popupAnchor: [0, -size / 2],
  })
}

function buildPointPopup(point) {
  const container = document.createElement('div')
  container.className = 'mapv-popup'

  const type = document.createElement('span')
  type.className = 'mapv-popup-type'
  type.textContent = point.type || 'Mixed'

  const title = document.createElement('strong')
  title.textContent = point.village || point.territory || point.squad || 'Activity location'

  const subtitle = document.createElement('span')
  subtitle.className = 'mapv-popup-sub'
  subtitle.textContent = [point.territory, point.squad, point.fot]
    .filter(Boolean)
    .join(' · ') || point.unit || ''

  const stats = document.createElement('div')
  stats.className = 'mapv-popup-stats'
  const rows = [
    ['Activities', formatNumber(point.activities)],
    ['Reach', formatNumber(point.reach)],
    ['Expense', formatInr(point.expense)],
  ]
  rows.forEach(([label, value]) => {
    const row = document.createElement('div')
    const name = document.createElement('span')
    name.textContent = label
    const strong = document.createElement('strong')
    strong.textContent = value
    row.append(name, strong)
    stats.append(row)
  })

  container.append(type, title)
  if (subtitle.textContent) container.append(subtitle)
  container.append(stats)
  return container
}

function ActivityLeafletMap({ points, basemap, loading, fitSignal }) {
  const containerRef = useRef(null)
  const mapRef = useRef(null)
  const clusterRef = useRef(null)
  const tileRef = useRef(null)
  const [ready, setReady] = useState(false)

  useEffect(() => {
    if (!containerRef.current || mapRef.current) return undefined

    const map = L.map(containerRef.current, {
      center: INDIA_CENTER,
      zoom: 5,
      minZoom: 4,
      maxZoom: 19,
      zoomControl: false,
      attributionControl: true,
      worldCopyJump: true,
    })

    const cluster = L.markerClusterGroup({
      showCoverageOnHover: false,
      spiderfyOnMaxZoom: true,
      maxClusterRadius: 54,
      iconCreateFunction: (group) => {
        const total = group
          .getAllChildMarkers()
          .reduce((sum, marker) => sum + (marker.options.mapMetric || 0), 0)
        return bubbleIcon(total, true)
      },
    })

    map.addLayer(cluster)
    L.control.zoom({ position: 'bottomright' }).addTo(map)

    mapRef.current = map
    clusterRef.current = cluster
    setReady(true)

    const resize = () => map.invalidateSize()
    const timer = window.setTimeout(resize, 180)
    window.addEventListener('resize', resize)

    return () => {
      window.clearTimeout(timer)
      window.removeEventListener('resize', resize)
      map.remove()
      mapRef.current = null
      clusterRef.current = null
      tileRef.current = null
    }
  }, [])

  useEffect(() => {
    const map = mapRef.current
    if (!map || !ready) return
    if (tileRef.current) {
      map.removeLayer(tileRef.current)
    }
    const config = BASEMAPS[basemap] || BASEMAPS.street
    tileRef.current = L.tileLayer(config.url, {
      maxZoom: config.maxZoom,
      attribution: config.attribution,
    }).addTo(map)
    tileRef.current.bringToBack()
  }, [basemap, ready])

  useEffect(() => {
    const cluster = clusterRef.current
    const map = mapRef.current
    if (!cluster || !map || !ready) return

    cluster.clearLayers()

    if (points.length === 0) {
      map.setView(INDIA_CENTER, 5)
      return
    }

    const markers = points.map((point) => {
      const value = point.activities
      const marker = L.marker([point.latitude, point.longitude], {
        icon: bubbleIcon(value, false),
        mapMetric: value,
        title: `${point.village || point.territory || point.squad || 'Activity'} · ${formatNumber(point.activities)} activities`,
        riseOnHover: true,
      })
      marker.bindPopup(() => buildPointPopup(point))
      return marker
    })

    cluster.addLayers(markers)
  }, [points, ready])

  useEffect(() => {
    const map = mapRef.current
    if (!map || !ready) return
    if (points.length === 0) {
      map.setView(INDIA_CENTER, 5)
      return
    }
    const bounds = L.latLngBounds(points.map((point) => [point.latitude, point.longitude]))
    if (bounds.isValid()) {
      map.fitBounds(bounds, { padding: [34, 34], maxZoom: 11 })
    }
  }, [points, ready, fitSignal])

  return (
    <div className="mapv-canvas-wrap">
      <div ref={containerRef} className="mapv-canvas" aria-label="Activity map" />
      {loading && (
        <div className="mapv-map-status">
          <span className="mapv-spinner" />
          Updating map…
        </div>
      )}
      {!loading && points.length === 0 && (
        <div className="mapv-map-empty">
          <MapPin size={22} />
          <strong>No mapped activities</strong>
          <span>Try a different date range or clear the geography and brand filters.</span>
        </div>
      )}
    </div>
  )
}

export default function MapPage() {
  const [preset, setPreset] = useState('mtd')
  const [filters, setFilters] = useState(EMPTY_FILTERS)
  const [category, setCategory] = useState('Activities')
  const [basemap, setBasemap] = useState('street')
  const [layersOpen, setLayersOpen] = useState(false)
  const [insightsOpen, setInsightsOpen] = useState(false)
  const [fitSignal, setFitSignal] = useState(0)
  const layersPresence = usePresence(layersOpen, 150)

  const metaQuery = useApiQuery((signal) => activitiesApi.meta(signal), [])
  const meta = metaQuery.data

  const range = useMemo(
    () => resolveRange(preset, meta?.latestDate, filters.customFrom, filters.customTo),
    [preset, meta?.latestDate, filters.customFrom, filters.customTo],
  )

  const rangeReady = Boolean(range.startDate && range.endDate)
  const mapKey = [
    range.startDate,
    range.endDate,
    filters.geo.unit,
    filters.geo.squad,
    filters.geo.territory,
    filters.geo.fot,
    category,
    JSON.stringify(filters.kinds),
    JSON.stringify(filters.brands),
    JSON.stringify(filters.crops),
  ]

  const mapQuery = useApiQuery(
    (signal) =>
      activitiesApi.map(
        {
          ...range,
          unit: filters.geo.unit,
          squad: filters.geo.squad,
          territory: filters.geo.territory,
          fot: filters.geo.fot,
          category: category || undefined,
          activityTypes: filters.kinds.length > 0 ? filters.kinds : undefined,
          brands: filters.brands.length > 0 ? filters.brands : undefined,
          crops: filters.crops.length > 0 ? filters.crops : undefined,
        },
        signal,
      ),
    mapKey,
    { enabled: Boolean(meta) && rangeReady },
  )

  const data = mapQuery.data
  const kpis = data?.kpis || {
    activities: 0,
    reach: 0,
    expense: 0,
    costPerFarmer: 0,
    growers: 0,
    retailers: 0,
  }
  const categories = data?.categories || []
  const points = useMemo(() => data?.points || [], [data])
  const brandOptions = data?.brands || []
  const cropOptions = data?.crops || []
  const typeOptions = meta?.activityTypes || []
  const allCount = categories.reduce((sum, category) => sum + category.activities, 0)
  const totalExpense = Number(kpis.expense) || 0

  const rangeLabel = rangeReady
    ? range.startDate === range.endDate
      ? formatDate(range.startDate)
      : `${formatDate(range.startDate)} – ${formatDate(range.endDate)}`
    : 'Choose both dates'

  const patchFilters = (values) => setFilters((current) => ({ ...current, ...values }))

  if (metaQuery.error && !meta) {
    return (
      <div className="mapv-page">
        <ErrorState
          error={metaQuery.error}
          onRetry={metaQuery.reload}
          title="Unable to load activity data"
        />
      </div>
    )
  }

  return (
    <div className="mapv-page">
      <ActivityFilters
        filters={filters}
        onFiltersChange={patchFilters}
        datePreset={preset}
        onDatePresetChange={setPreset}
        brandOptions={brandOptions}
        cropOptions={cropOptions}
        rows={points}
      />

      <div className="mapv-toolbar">
        <MultiSelect
          icon={Tag}
          options={typeOptions}
          selected={filters.kinds}
          onChange={(value) => patchFilters({ kinds: value })}
          allLabel="Type: All"
          searchPlaceholder="Search activity types..."
          labelFor={(selected, allSelected) =>
            allSelected || selected.length === 0
              ? 'Type: All'
              : selected.length === 1
                ? selected[0]
                : `${selected.length} types`
          }
        />
        <MultiSelect
          icon={Package}
          options={brandOptions}
          selected={filters.brands}
          onChange={(value) => patchFilters({ brands: value })}
          allLabel="Brand: All"
          searchPlaceholder="Search brands..."
          labelFor={(selected) =>
            selected.length === 0
              ? 'Brand: All'
              : selected.length === 1
                ? selected[0]
                : `${selected.length} brands`
          }
        />
        <MultiSelect
          icon={Leaf}
          options={cropOptions}
          selected={filters.crops}
          onChange={(value) => patchFilters({ crops: value })}
          allLabel="Crop: All"
          searchPlaceholder="Search crops..."
          labelFor={(selected) =>
            selected.length === 0
              ? 'Crop: All'
              : selected.length === 1
                ? selected[0]
                : `${selected.length} crops`
          }
        />
        <span className="mapv-range-note">{rangeLabel}</span>
      </div>

      <div className="mapv-chip-row" role="group" aria-label="Activity categories">
        <button
          type="button"
          className={`mapv-chip ${category === '' ? 'is-active' : ''}`}
          aria-pressed={category === ''}
          onClick={() => setCategory('')}
        >
          <i className="mapv-dot is-all" />
          All <strong>{formatNumber(allCount)}</strong>
        </button>

        {categories.map((item, index) => (
          <button
            key={item.value}
            type="button"
            className={`mapv-chip ${category === item.value ? 'is-active' : ''}`}
            aria-pressed={category === item.value}
            onClick={() => setCategory(item.value)}
          >
            <i className={`mapv-dot is-${CHIP_TONES[index % CHIP_TONES.length]}`} />
            {item.value} <strong>{formatNumber(item.activities)}</strong>
          </button>
        ))}
      </div>

      <div className="mapv-kpi-bar">
        <span className="mapv-kpi">
          <IndianRupee size={15} />
          <span>Expense</span>
          <strong><AnimatedNumber value={kpis.expense ?? 0} format={formatInr} duration={680} /></strong>
        </span>
        <span className="mapv-kpi">
          <Users size={15} />
          <span>Reach</span>
          <strong><AnimatedNumber value={kpis.reach ?? 0} format={formatNumber} duration={680} /></strong>
        </span>
        <span className="mapv-kpi">
          <Sprout size={15} />
          <span>Cost / farmer</span>
          <strong>
            <AnimatedNumber
              value={kpis.costPerFarmer ?? 0}
              format={formatDecimalInr}
              duration={680}
              round={false}
            />
          </strong>
        </span>
        <button
          type="button"
          className={`mapv-insights-toggle ${insightsOpen ? 'is-active' : ''}`}
          onClick={() => setInsightsOpen((value) => !value)}
          aria-expanded={insightsOpen}
        >
          <TrendingUp size={16} />
          Spend Insights
        </button>
      </div>

      <div className="mapv-map-wrap">
        {mapQuery.error ? (
          <div className="mapv-map-error">
            <ErrorState
              error={mapQuery.error}
              onRetry={mapQuery.reload}
              title="Unable to load the map"
            />
          </div>
        ) : (
          <>
            <ActivityLeafletMap
              points={points}
              basemap={basemap}
              loading={mapQuery.loading}
              fitSignal={fitSignal}
            />

            <div className="mapv-map-controls">
              <button
                type="button"
                className="mapv-map-button"
                aria-label="Map layers"
                aria-expanded={layersOpen}
                onClick={() => setLayersOpen((value) => !value)}
              >
                <Layers size={18} />
              </button>
              <button
                type="button"
                className="mapv-map-button"
                aria-label="Reset map view"
                onClick={() => setFitSignal((value) => value + 1)}
              >
                <Crosshair size={18} />
              </button>

              {layersPresence.mounted && (
                <div
                  className={`mapv-layers-panel ${layersPresence.closing ? 'is-closing' : ''}`}
                  role="dialog"
                  aria-label="Map layers"
                >
                  <span className="mapv-layers-title">Base map</span>
                  <button
                    type="button"
                    className={basemap === 'street' ? 'is-active' : ''}
                    onClick={() => {
                      setBasemap('street')
                      setLayersOpen(false)
                    }}
                  >
                    Street map
                  </button>
                  <button
                    type="button"
                    className={basemap === 'satellite' ? 'is-active' : ''}
                    onClick={() => {
                      setBasemap('satellite')
                      setLayersOpen(false)
                    }}
                  >
                    Satellite
                  </button>
                </div>
              )}
            </div>

            <aside className="mapv-insights" aria-hidden="true">
              <header>
                <div>
                  <span className="mapv-eyebrow">Spend insights</span>
                  <h2>{rangeLabel}</h2>
                </div>
                <button
                  type="button"
                  className="mapv-insights-close"
                  onClick={() => setInsightsOpen(false)}
                  aria-label="Close spend insights"
                >
                  <X size={17} />
                </button>
              </header>

              <div className="mapv-insights-totals">
                <span><small>Expense</small><strong><AnimatedNumber value={kpis.expense ?? 0} format={formatInr} duration={680} /></strong></span>
                <span><small>Reach</small><strong><AnimatedNumber value={kpis.reach ?? 0} format={formatNumber} duration={680} /></strong></span>
                <span><small>Cost / farmer</small><strong><AnimatedNumber value={kpis.costPerFarmer ?? 0} format={formatDecimalInr} duration={680} round={false} /></strong></span>
              </div>

              <section>
                <h3>Spend by activity</h3>
                {categories.length === 0 ? (
                  <p className="mapv-insights-empty">No expense recorded for this selection.</p>
                ) : (
                  [...categories]
                    .sort((a, b) => b.expense - a.expense)
                    .map((category) => (
                      <div className="mapv-insights-row" key={category.value}>
                        <div className="mapv-insights-row-head">
                          <span>{category.value}</span>
                          <strong>{formatInr(category.expense)}</strong>
                        </div>
                        <div className="mapv-insights-track">
                          <span
                            style={{
                              width: `${totalExpense > 0 ? (category.expense / totalExpense) * 100 : 0}%`,
                            }}
                          />
                        </div>
                      </div>
                    ))
                )}
              </section>

              <section>
                <h3>Top squads</h3>
                {(data?.bySquad || []).length === 0 ? (
                  <p className="mapv-insights-empty">No squad spend for this selection.</p>
                ) : (
                  (data.bySquad || []).slice(0, 8).map((squad) => (
                    <div className="mapv-insights-row" key={squad.key}>
                      <div className="mapv-insights-row-head">
                        <span>{squad.key}</span>
                        <strong>{formatInr(squad.expense)}</strong>
                      </div>
                      <div className="mapv-insights-track">
                        <span
                          style={{
                            width: `${totalExpense > 0 ? (squad.expense / totalExpense) * 100 : 0}%`,
                          }}
                        />
                      </div>
                      <small>
                        {formatNumber(squad.activities)} activities · {formatNumber(squad.reach)} reach
                      </small>
                    </div>
                  ))
                )}
              </section>
            </aside>
          </>
        )}
      </div>

      <SpendInsights
        open={insightsOpen}
        data={data}
        loading={mapQuery.loading}
        error={mapQuery.error}
        onRetry={mapQuery.reload}
        onClose={() => setInsightsOpen(false)}
        preset={preset}
        onPresetChange={setPreset}
        filters={filters}
        onFiltersChange={patchFilters}
        rangeLabel={rangeLabel}
      />
    </div>
  )
}
