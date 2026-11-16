import { useEffect, useMemo, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { Search, X } from 'lucide-react'
import L from 'leaflet'
import 'leaflet/dist/leaflet.css'
import 'leaflet.markercluster'
import 'leaflet.markercluster/dist/MarkerCluster.css'
import 'leaflet.markercluster/dist/MarkerCluster.Default.css'

const INDIA_CENTER = [20.59, 78.96]

function parseCoord(value) {
  if (value === null || value === undefined) return null
  const text = String(value).trim()
  if (!text) return null
  const number = Number(text)
  return Number.isFinite(number) ? number : null
}

function createPinIcon() {
  return L.divIcon({
    className: 'map-pin-icon',
    html: '<span class="map-pin-shape"></span>',
    iconSize: [22, 28],
    iconAnchor: [11, 26],
    popupAnchor: [1, -24],
  })
}

function buildPopupContent(name, stamp) {
  const container = document.createElement('div')
  container.className = 'map-popup'

  const title = document.createElement('strong')
  title.textContent = name

  const time = document.createElement('span')
  time.textContent = stamp

  container.append(title, time)
  return container
}

function formatStamp(date, time) {
  if (!date && !time) return ''
  const parts = []
  if (date) {
    const [year, month, day] = String(date).slice(0, 10).split('-')
    if (year && month && day) parts.push(`${day}-${month}-${year}`)
  }
  if (time) parts.push(time)
  return parts.join(' ')
}

export default function LocationMapModal({ records, date, onClose }) {
  const [mode, setMode] = useState('start')
  const [query, setQuery] = useState('')
  const containerRef = useRef(null)
  const mapRef = useRef(null)
  const clusterRef = useRef(null)

  const points = useMemo(() => {
    const needle = query.trim().toLowerCase()
    return records
      .map((record) => {
        const lat = parseCoord(mode === 'start' ? record.punchInLatitude : record.punchOutLatitude)
        const lng = parseCoord(mode === 'start' ? record.punchInLongitude : record.punchOutLongitude)
        if (lat === null || lng === null) return null
        if (Math.abs(lat) > 90 || Math.abs(lng) > 180) return null
        const name = record.employeeName || record.employeeId || 'Employee'
        const stamp = formatStamp(
          record.attendanceDate,
          mode === 'start' ? record.punchInTime : record.punchOutTime,
        )
        return {
          key: `${record.id}-${mode}`,
          lat,
          lng,
          name,
          stamp,
          haystack: `${name} ${record.employeeId || ''}`.toLowerCase(),
        }
      })
      .filter((point) => point !== null)
      .filter((point) => !needle || point.haystack.includes(needle))
  }, [records, mode, query])

  useEffect(() => {
    const onKeyDown = (event) => {
      if (event.key === 'Escape') onClose()
    }
    window.addEventListener('keydown', onKeyDown)
    const previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      window.removeEventListener('keydown', onKeyDown)
      document.body.style.overflow = previousOverflow
    }
  }, [onClose])

  useEffect(() => {
    if (!containerRef.current || mapRef.current) return undefined

    const map = L.map(containerRef.current, {
      center: INDIA_CENTER,
      zoom: 5,
      zoomControl: true,
      attributionControl: true,
      worldCopyJump: true,
    })

    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; OpenStreetMap contributors',
    }).addTo(map)

    const cluster = L.markerClusterGroup({
      showCoverageOnHover: false,
      spiderfyOnMaxZoom: true,
      maxClusterRadius: 55,
    })
    map.addLayer(cluster)

    mapRef.current = map
    clusterRef.current = cluster

    const invalidateTimer = window.setTimeout(() => map.invalidateSize(), 160)

    return () => {
      window.clearTimeout(invalidateTimer)
      map.remove()
      mapRef.current = null
      clusterRef.current = null
    }
  }, [])

  useEffect(() => {
    const cluster = clusterRef.current
    const map = mapRef.current
    if (!cluster || !map) return

    cluster.clearLayers()
    const pinIcon = createPinIcon()
    const markers = points.map((point) =>
      L.marker([point.lat, point.lng], {
        icon: pinIcon,
        title: point.name,
        riseOnHover: true,
      }).bindPopup(buildPopupContent(point.name, point.stamp)),
    )

    if (markers.length > 0) {
      cluster.addLayers(markers)
      const bounds = cluster.getBounds()
      if (bounds.isValid()) {
        map.fitBounds(bounds, { padding: [36, 36], maxZoom: 12 })
      }
    }
  }, [points])

  return createPortal(
    <div
      className="modal-backdrop map-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose()
      }}
    >
      <section
        className="map-modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="work-locations-title"
      >
        <h2 id="work-locations-title" className="visually-hidden">
          Employee work locations
        </h2>

        <header className="map-modal-head">
          <div className="map-mode-toggle" role="group" aria-label="Location type">
            <button
              type="button"
              className={mode === 'start' ? 'is-active' : ''}
              aria-pressed={mode === 'start'}
              onClick={() => setMode('start')}
            >
              Work start locations
            </button>
            <button
              type="button"
              className={mode === 'end' ? 'is-active' : ''}
              aria-pressed={mode === 'end'}
              onClick={() => setMode('end')}
            >
              Work end locations
            </button>
          </div>

          <label className="map-search">
            <Search size={15} aria-hidden="true" />
            <input
              type="search"
              placeholder="Search"
              value={query}
              onChange={(event) => setQuery(event.target.value)}
              aria-label="Search employees on the map"
            />
          </label>

          <span className="map-count">
            {points.length} {points.length === 1 ? 'location' : 'locations'}
            {date ? ` · ${date.split('-').reverse().join('-')}` : ''}
          </span>

          <button
            type="button"
            className="map-close"
            onClick={onClose}
            aria-label="Close map"
          >
            <X size={20} />
          </button>
        </header>

        <div className="map-canvas" ref={containerRef} />

        {points.length === 0 ? (
          <div className="map-empty" role="status">
            No captured {mode === 'start' ? 'work-start' : 'work-end'} locations for these
            employees.
          </div>
        ) : null}
      </section>
    </div>,
    document.body,
  )
}
