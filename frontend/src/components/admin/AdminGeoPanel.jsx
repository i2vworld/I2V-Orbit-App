import { useMemo, useState } from 'react'
import { ChevronLeft, ChevronRight, MapPin, RotateCcw } from 'lucide-react'
import ErrorState from '../ErrorState'
import { attendanceApi } from '../../api/client'
import { useApiQuery } from '../../hooks/useApiQuery'
import { formatNumber } from '../../utils/format'

function GeoLevel({ title, hint, items, selectedId, onSelect, loading, error, onBack }) {
  return (
    <section className="geo-level">
      <header className="geo-level-head">
        <div>
          <span className="geo-level-title">{title}</span>
          {hint ? <span className="geo-level-hint">{hint}</span> : null}
        </div>
        {onBack ? (
          <button type="button" className="text-button" onClick={onBack}>
            <ChevronLeft size={14} aria-hidden="true" />
            Back
          </button>
        ) : null}
      </header>

      {error ? (
        <ErrorState
          error={error}
          onRetry={onBack || (() => {})}
          compact
          title={`Unable to load ${title.toLowerCase()}`}
        />
      ) : loading ? (
        <div className="geo-level-loading">
          <span className="skeleton skeleton-text" />
          <span className="skeleton skeleton-text" />
          <span className="skeleton skeleton-text" />
        </div>
      ) : items.length === 0 ? (
        <p className="geo-empty">No {title.toLowerCase()} have records for the latest day.</p>
      ) : (
        <ul className="geo-list">
          {items.map((item) => (
            <li key={item.id}>
              <button
                type="button"
                className={`geo-item ${selectedId === item.id ? 'is-selected' : ''}`}
                onClick={() => onSelect(item.id)}
              >
                <span className="geo-name">{item.name}</span>
                <span className="geo-count">{formatNumber(item.count)}</span>
                <ChevronRight size={14} aria-hidden="true" />
              </button>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}

export default function AdminGeoPanel({ latestDate }) {
  const [unitId, setUnitId] = useState(null)
  const [squadId, setSquadId] = useState(null)
  const [territoryId, setTerritoryId] = useState(null)
  const [refreshKey, setRefreshKey] = useState(0)

  const unitsQuery = useApiQuery(
    (signal) => attendanceApi.units({ startDate: latestDate, endDate: latestDate }, signal),
    [latestDate, refreshKey],
    { enabled: Boolean(latestDate) },
  )

  const squadsQuery = useApiQuery(
    (signal) =>
      attendanceApi.squads({ unitId, startDate: latestDate, endDate: latestDate }, signal),
    [unitId, latestDate, refreshKey],
    { enabled: Boolean(unitId && latestDate) },
  )

  const territoriesQuery = useApiQuery(
    (signal) =>
      attendanceApi.territories({ squadId, startDate: latestDate, endDate: latestDate }, signal),
    [squadId, latestDate, refreshKey],
    { enabled: Boolean(squadId && latestDate) },
  )

  const fotsQuery = useApiQuery(
    (signal) =>
      attendanceApi.records(
        {
          territoryId,
          startDate: latestDate,
          endDate: latestDate,
          page: 0,
          size: 200,
        },
        signal,
      ),
    [territoryId, latestDate, refreshKey],
    { enabled: Boolean(territoryId && latestDate) },
  )

  const toItems = (nodes) =>
    (nodes || []).map((node) => ({
      id: node.id,
      name: node.name || node.id,
      count: node.employeeCount ?? 0,
    }))

  const fotItems = useMemo(() => {
    const counts = new Map()
    ;(fotsQuery.data?.content || []).forEach((record) => {
      const key = record.fotName || '—'
      counts.set(key, (counts.get(key) || 0) + 1)
    })
    return [...counts.entries()]
      .map(([name, count]) => ({ id: name, name, count }))
      .sort((a, b) => b.count - a.count || a.name.localeCompare(b.name))
  }, [fotsQuery.data])

  const selectedUnit = (unitsQuery.data || []).find((node) => node.id === unitId)
  const selectedSquad = (squadsQuery.data || []).find((node) => node.id === squadId)
  const selectedTerritory = (territoriesQuery.data || []).find(
    (node) => node.id === territoryId,
  )

  const breadcrumb = [
    'INDIA',
    selectedUnit?.name,
    selectedSquad?.name,
    selectedTerritory?.name,
  ].filter(Boolean)

  const clearAll = () => {
    setUnitId(null)
    setSquadId(null)
    setTerritoryId(null)
  }

  return (
    <section className="admin-panel" aria-label="Geo hierarchy">
      <div className="admin-panel-head">
        <div className="admin-users-title">
          <h2>Geo</h2>
          <span>{breadcrumb.join(' / ')}</span>
        </div>
        <button
          type="button"
          className="text-button"
          onClick={() => {
            clearAll()
            setRefreshKey((key) => key + 1)
          }}
        >
          <RotateCcw size={14} aria-hidden="true" />
          Reset
        </button>
      </div>

      <div className="geo-toolbar">
        <MapPin size={15} aria-hidden="true" />
        Drill from country into units, squads, territories and FOTs for{' '}
        <strong>{latestDate || '—'}</strong>. Counts are unique employees.
      </div>

      <div className="geo-grid">
        <GeoLevel
          title="Units"
          hint="Country: India"
          items={toItems(unitsQuery.data)}
          selectedId={unitId}
          onSelect={(id) => {
            setUnitId(id)
            setSquadId(null)
            setTerritoryId(null)
          }}
          loading={unitsQuery.loading && !unitsQuery.data}
          error={unitsQuery.error}
        />

        {unitId ? (
          <GeoLevel
            title="Squads"
            hint={selectedUnit?.name}
            items={toItems(squadsQuery.data)}
            selectedId={squadId}
            onSelect={(id) => {
              setSquadId(id)
              setTerritoryId(null)
            }}
            loading={squadsQuery.loading && !squadsQuery.data}
            error={squadsQuery.error}
            onBack={clearAll}
          />
        ) : null}

        {squadId ? (
          <GeoLevel
            title="Territories"
            hint={selectedSquad?.name}
            items={toItems(territoriesQuery.data)}
            selectedId={territoryId}
            onSelect={(id) => setTerritoryId(id)}
            loading={territoriesQuery.loading && !territoriesQuery.data}
            error={territoriesQuery.error}
            onBack={() => setSquadId(null)}
          />
        ) : null}

        {territoryId ? (
          <GeoLevel
            title="FOTs"
            hint={selectedTerritory?.name}
            items={fotItems}
            selectedId={null}
            onSelect={() => {}}
            loading={fotsQuery.loading && !fotsQuery.data}
            error={fotsQuery.error}
            onBack={() => setTerritoryId(null)}
          />
        ) : null}
      </div>
    </section>
  )
}
