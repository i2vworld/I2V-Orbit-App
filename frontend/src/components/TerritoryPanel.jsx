import {
  ArrowUpRight,
  Building2,
  Check,
  ChevronRight,
  ClipboardList,
  Layers3,
  MapPin,
  Users,
} from 'lucide-react'
import EmptyState from './EmptyState'
import ErrorState from './ErrorState'
import { formatNumber, formatPercent, percentTone } from '../utils/format'

function TerritorySkeleton() {
  return (
    <div className="territory-grid" aria-label="Loading territories">
      {Array.from({ length: 4 }).map((_, index) => (
        <div className="territory-tile is-skeleton" key={index}>
          <div className="skeleton skeleton-title" />
          <div className="skeleton skeleton-line" />
          <div className="skeleton skeleton-progress" />
        </div>
      ))}
    </div>
  )
}

function ScopePrompt({ selectedUnit }) {
  if (!selectedUnit) {
    return (
      <section className="scope-prompt" aria-labelledby="scope-prompt-title">
        <div className="scope-prompt-icon">
          <Layers3 size={24} />
        </div>
        <div className="scope-prompt-copy">
          <span className="eyebrow">Organisation hierarchy</span>
          <h2 id="scope-prompt-title">Start with a unit</h2>
          <p>
            Pick a unit in the hierarchy to reveal its squads, then choose a squad to see
            territories and focus the attendance records.
          </p>
          <div className="scope-steps">
            <span>
              <strong>1</strong> Unit
            </span>
            <ChevronRight size={14} />
            <span>
              <strong>2</strong> Squad
            </span>
            <ChevronRight size={14} />
            <span>
              <strong>3</strong> Territory
            </span>
          </div>
        </div>
      </section>
    )
  }

  return (
    <section className="scope-prompt" aria-labelledby="scope-prompt-title">
      <div className="scope-prompt-icon is-unit">
        <Building2 size={24} />
      </div>
      <div className="scope-prompt-copy">
        <span className="eyebrow">Unit selected</span>
        <h2 id="scope-prompt-title">{selectedUnit.name}</h2>
        <p>
          This unit has {formatNumber(selectedUnit.employeeCount)} unique employees across{' '}
          {formatNumber(selectedUnit.recordCount)} records for the selected dates. Choose a
          squad in the hierarchy to see its territories.
        </p>
        <div className="scope-unit-stats">
          <span>
            <strong>{formatPercent(selectedUnit.presentPercent)}</strong> present rate
          </span>
          <span>
            <strong>{formatNumber(selectedUnit.presentCount)}</strong> present records
          </span>
          <span>
            <strong>{formatNumber(selectedUnit.absentCount)}</strong> absent records
          </span>
        </div>
      </div>
    </section>
  )
}

export default function TerritoryPanel({
  selectedUnit,
  selectedSquad,
  territoriesQuery,
  selectedTerritoryId,
  onSelectTerritory,
  onClearTerritory,
}) {
  if (!selectedUnit || !selectedSquad) {
    return <ScopePrompt selectedUnit={selectedUnit} />
  }

  const territories = territoriesQuery.data || []

  return (
    <section className="territories-card" aria-labelledby="territories-heading">
      <header className="territories-header">
        <div className="scope-heading">
          <span className="eyebrow">
            <MapPin size={13} aria-hidden="true" />
            Squad
          </span>
          <div className="scope-title-row">
            <h2 id="territories-heading">{selectedSquad.name}</h2>
            <span className="count-pill">
              <MapPin size={13} aria-hidden="true" />
              {formatNumber(territories.length)} territories
            </span>
          </div>
          <p>
            {formatNumber(selectedSquad.employeeCount)} employees ·{' '}
            {formatNumber(selectedSquad.presentCount)} present ·{' '}
            {formatNumber(selectedSquad.absentCount)} absent records
          </p>
        </div>
        {selectedTerritoryId && (
          <button type="button" className="button button-secondary button-small" onClick={onClearTerritory}>
            <Layers3 size={14} />
            All territories
          </button>
        )}
      </header>

      {territoriesQuery.loading && <TerritorySkeleton />}

      {territoriesQuery.error && (
        <ErrorState
          error={territoriesQuery.error}
          onRetry={territoriesQuery.reload}
          compact
          title="Unable to load territories"
        />
      )}

      {!territoriesQuery.loading &&
        !territoriesQuery.error &&
        territories.length === 0 && (
          <EmptyState
            icon={MapPin}
            title="No territories for this squad"
            description="No territory has an attendance record for the selected date range."
          />
        )}

      {!territoriesQuery.error && territories.length > 0 && (
        <div className="territory-grid">
          {territories.map((territory) => {
            const isSelected = territory.id === selectedTerritoryId
            return (
              <button
                type="button"
                className={`territory-tile ${isSelected ? 'is-selected' : ''}`}
                key={territory.id}
                onClick={() => onSelectTerritory(territory.id)}
                aria-pressed={isSelected}
              >
                <div className="territory-top">
                  <span className="territory-name">{territory.name}</span>
                  <span
                    className={`percent-pill is-${percentTone(territory.presentPercent)}`}
                  >
                    {formatPercent(territory.presentPercent)}
                  </span>
                  {isSelected && (
                    <span className="territory-selected-mark" title="Filtering records by this territory">
                      <Check size={13} />
                    </span>
                  )}
                </div>

                <div className="territory-stats">
                  <span>
                    <span className="territory-stat-label">
                      <Users size={12} /> Emp
                    </span>
                    <strong>{formatNumber(territory.employeeCount)}</strong>
                  </span>
                  <span>
                    <span className="territory-stat-label">Present</span>
                    <strong>{formatNumber(territory.presentCount)}</strong>
                  </span>
                  <span>
                    <span className="territory-stat-label">Absent</span>
                    <strong>{formatNumber(territory.absentCount)}</strong>
                  </span>
                </div>

                <div
                  className="progress-track"
                  role="img"
                  aria-label={`${formatPercent(territory.presentPercent)} present`}
                >
                  <span
                    className={`progress-fill is-${percentTone(territory.presentPercent)}`}
                    style={{ width: `${Math.max(0, Math.min(100, territory.presentPercent))}%` }}
                  />
                </div>

                <div className="territory-footer">
                  <span className="territory-records">
                    <ClipboardList size={13} />
                    {formatNumber(territory.recordCount)} records
                  </span>
                  <span className="territory-action">
                    {isSelected ? 'Filtering records' : 'View employees'}
                    {!isSelected && <ArrowUpRight size={13} />}
                  </span>
                </div>
              </button>
            )
          })}
        </div>
      )}
    </section>
  )
}
