import { Building2, ChevronRight, MapPin } from 'lucide-react'
import EmptyState from './EmptyState'
import ErrorState from './ErrorState'
import { formatNumber, formatPercent, percentTone } from '../utils/format'

function LoadingRows({ count = 4 }) {
  return (
    <div className="hierarchy-loading" aria-label="Loading hierarchy">
      {Array.from({ length: count }).map((_, index) => (
        <div className="hierarchy-skeleton-row" key={index}>
          <span className="skeleton skeleton-text" style={{ width: `${40 + index * 8}%` }} />
          <span className="skeleton skeleton-count" />
          <span className="skeleton skeleton-count" />
          <span className="skeleton skeleton-count" />
        </div>
      ))}
    </div>
  )
}

export default function HierarchyPanel({
  unitsQuery,
  squadsQuery,
  selectedUnitId,
  selectedSquadId,
  rangeLabel,
  onSelectUnit,
  onSelectSquad,
  onClearScope,
}) {
  const units = unitsQuery.data || []
  const squads = squadsQuery.data || []
  const hasSelection = Boolean(selectedUnitId)

  return (
    <aside className="hierarchy-card" aria-labelledby="hierarchy-heading">
      <h2 id="hierarchy-heading" className="visually-hidden">
        Units and squads
      </h2>

      <div className="hierarchy-column-head" aria-hidden="true">
        <span>Unit / squad</span>
        <span title="Unique employees">Emp</span>
        <span title="Present records">Present</span>
        <span title="Absent records">Absent</span>
      </div>

      <div className="hierarchy-list">
        {unitsQuery.loading && units.length === 0 && <LoadingRows count={5} />}

        {unitsQuery.error && (
          <ErrorState
            error={unitsQuery.error}
            onRetry={unitsQuery.reload}
            compact
            title="Unable to load units"
          />
        )}

        {!unitsQuery.loading && !unitsQuery.error && units.length === 0 && (
          <EmptyState
            icon={Building2}
            title="No units for this date"
            description="There are no attendance records for the selected date range."
          />
        )}

        {units.map((unit) => {
          const isActiveUnit = unit.id === selectedUnitId
          return (
            <div className={`unit-group ${isActiveUnit ? 'is-active' : ''}`} key={unit.id}>
              <button
                type="button"
                className={`hierarchy-row unit-row ${isActiveUnit ? 'is-selected' : ''}`}
                onClick={() => onSelectUnit(unit.id)}
                aria-expanded={isActiveUnit}
                title={`${unit.name} — ${formatNumber(unit.employeeCount)} employees`}
              >
                <span className="hierarchy-name">
                  <span className="hierarchy-name-text">{unit.name}</span>
                  <span className="all-chip">All</span>
                </span>
                <span className="hierarchy-count">{formatNumber(unit.employeeCount)}</span>
                <span className="hierarchy-count">{formatNumber(unit.presentCount)}</span>
                <span className="hierarchy-count">{formatNumber(unit.absentCount)}</span>
              </button>

              {isActiveUnit && (
                <div className="squad-list" aria-label={`Squads in ${unit.name}`}>
                  {squadsQuery.loading && <LoadingRows count={4} />}

                  {squadsQuery.error && (
                    <ErrorState
                      error={squadsQuery.error}
                      onRetry={squadsQuery.reload}
                      compact
                      title="Unable to load squads"
                    />
                  )}

                  {!squadsQuery.loading &&
                    !squadsQuery.error &&
                    squads.length === 0 && (
                      <p className="hierarchy-empty">No squads have records for this date.</p>
                    )}

                  {squads.map((squad) => {
                    const isActiveSquad = squad.id === selectedSquadId
                    return (
                      <button
                        type="button"
                        className={`hierarchy-row squad-row ${
                          isActiveSquad ? 'is-selected' : ''
                        }`}
                        key={squad.id}
                        onClick={() => onSelectSquad(squad.id)}
                        title={`${squad.name} — ${formatNumber(squad.employeeCount)} employees`}
                      >
                        <span className="hierarchy-name">
                          <span
                            className={`percent-pill is-${percentTone(squad.presentPercent)}`}
                          >
                            {formatPercent(squad.presentPercent)}
                          </span>
                          <span className="hierarchy-name-text">{squad.name}</span>
                          <span
                            className="pin-badge"
                            title="Distinct territories with records (map locations)"
                          >
                            <MapPin size={11} aria-hidden="true" />
                            {formatNumber(squad.locationCount || 0)}
                          </span>
                          {isActiveSquad && <ChevronRight size={14} aria-hidden="true" />}
                        </span>
                        <span className="hierarchy-count">
                          {formatNumber(squad.employeeCount)}
                        </span>
                        <span className="hierarchy-count">{formatNumber(squad.presentCount)}</span>
                        <span className="hierarchy-count">{formatNumber(squad.absentCount)}</span>
                      </button>
                    )
                  })}
                </div>
              )}
            </div>
          )
        })}
      </div>

      <div className="hierarchy-footer">
        <MapPin size={14} aria-hidden="true" />
        <span>
          {hasSelection
            ? 'Territories for the selected squad open on the right.'
            : 'Counts cover the selected date range. Pin badges show distinct territories.'}
        </span>
        {hasSelection && (
          <button type="button" className="text-button" onClick={onClearScope}>
            All units
          </button>
        )}
      </div>
      <div className="hierarchy-caption">
        Counts for {rangeLabel}. Employees are unique; present and absent are records. Rows
        with a blank hierarchy ID remain in the snapshot and table but are not shown here.
      </div>
    </aside>
  )
}
