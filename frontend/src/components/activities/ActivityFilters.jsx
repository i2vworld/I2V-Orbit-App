import { useEffect, useMemo, useRef, useState } from 'react'
import {
  Calendar,
  Check,
  ChevronDown,
  ChevronUp,
  MapPin,
  Search,
} from 'lucide-react'
import { DATE_PRESETS } from '../../data/activities'
import { usePresence } from '../../hooks/usePresence'

/* ------------------------------------------------------------------ */
/* Searchable multi-select (Brands / Crops / Activity types)           */
/* ------------------------------------------------------------------ */

export function MultiSelect({
  icon: Icon,
  options,
  selected,
  onChange,
  allLabel,
  labelFor,
  searchPlaceholder,
}) {
  const [open, setOpen] = useState(false)
  const presence = usePresence(open, 150)
  const [query, setQuery] = useState('')
  const containerRef = useRef(null)

  useEffect(() => {
    if (!open) return undefined
    const handleMouseDown = (event) => {
      if (containerRef.current && !containerRef.current.contains(event.target)) {
        setOpen(false)
      }
    }
    const handleKeyDown = (event) => {
      if (event.key === 'Escape') setOpen(false)
    }
    document.addEventListener('mousedown', handleMouseDown)
    document.addEventListener('keydown', handleKeyDown)
    return () => {
      document.removeEventListener('mousedown', handleMouseDown)
      document.removeEventListener('keydown', handleKeyDown)
    }
  }, [open])

  const allSelected = options.length > 0 && selected.length === options.length
  const visible = useMemo(() => {
    const needle = query.trim().toLowerCase()
    if (!needle) return options
    return options.filter((option) => option.toLowerCase().includes(needle))
  }, [options, query])

  const toggleOption = (option) => {
    if (selected.includes(option)) {
      onChange(selected.filter((value) => value !== option))
    } else {
      onChange([...selected, option])
    }
  }

  const label = labelFor
    ? labelFor(selected, allSelected)
    : allSelected
      ? allLabel
      : selected.length === 0
        ? 'None'
        : selected.length === 1
          ? selected[0]
          : `${selected.length} selected`

  return (
    <div className={`act-dropdown ${open ? 'is-open' : ''}`} ref={containerRef}>
      <button
        type="button"
        className={`act-dropdown-trigger ${open ? 'is-active' : ''} ${
          !allSelected ? 'has-selection' : ''
        }`}
        onClick={() => setOpen((value) => !value)}
        aria-expanded={open}
        aria-haspopup="listbox"
      >
        {Icon && <Icon size={15} className="act-dropdown-icon" />}
        <span className="act-dropdown-label">{label}</span>
        {open ? <ChevronUp size={15} /> : <ChevronDown size={15} />}
      </button>

      {presence.mounted && (
        <div
          className={`act-dropdown-panel ${presence.closing ? 'is-closing' : ''}`}
          role="listbox"
        >
          <label className="act-dropdown-search">
            <Search size={14} />
            <input
              type="text"
              autoFocus
              placeholder={searchPlaceholder}
              value={query}
              onChange={(event) => setQuery(event.target.value)}
            />
          </label>

          <div className="act-dropdown-options">
            <button
              type="button"
              className={`act-option is-all ${allSelected ? 'is-checked' : ''}`}
              onClick={() => onChange(allSelected ? [] : [...options])}
            >
              <span className={`act-checkbox ${allSelected ? 'is-checked' : ''}`}>
                {allSelected && <Check size={12} strokeWidth={3} />}
              </span>
              {allLabel}
            </button>

            {visible.map((option) => {
              const checked = selected.includes(option)
              return (
                <button
                  key={option}
                  type="button"
                  role="option"
                  aria-selected={checked}
                  className={`act-option ${checked ? 'is-checked' : ''}`}
                  onClick={() => toggleOption(option)}
                >
                  <span className={`act-checkbox ${checked ? 'is-checked' : ''}`}>
                    {checked && <Check size={12} strokeWidth={3} />}
                  </span>
                  {option}
                </button>
              )
            })}

            {visible.length === 0 && <p className="act-dropdown-empty">No matches</p>}
          </div>
        </div>
      )}
    </div>
  )
}

/* ------------------------------------------------------------------ */
/* Geo panel — options are derived from the loaded activity rows       */
/* ------------------------------------------------------------------ */

function buildGeoTree(rows) {
  const units = new Map()
  rows.forEach((row) => {
    if (!row.unit) return
    if (!units.has(row.unit)) units.set(row.unit, new Map())
    const squads = units.get(row.unit)
    if (!row.squad) return
    if (!squads.has(row.squad)) squads.set(row.squad, new Map())
    const territories = squads.get(row.squad)
    if (!row.territory) return
    if (!territories.has(row.territory)) territories.set(row.territory, new Set())
    if (row.fot) territories.get(row.territory).add(row.fot)
  })
  return units
}

function GeoFilter({ geo, onChange, rows }) {
  const [open, setOpen] = useState(false)
  const presence = usePresence(open, 150)
  const containerRef = useRef(null)

  useEffect(() => {
    if (!open) return undefined
    const handleMouseDown = (event) => {
      if (containerRef.current && !containerRef.current.contains(event.target)) {
        setOpen(false)
      }
    }
    const handleKeyDown = (event) => {
      if (event.key === 'Escape') setOpen(false)
    }
    document.addEventListener('mousedown', handleMouseDown)
    document.addEventListener('keydown', handleKeyDown)
    return () => {
      document.removeEventListener('mousedown', handleMouseDown)
      document.removeEventListener('keydown', handleKeyDown)
    }
  }, [open])

  const tree = useMemo(() => buildGeoTree(rows), [rows])

  const units = [...tree.keys()].sort()
  const squads = [...(tree.get(geo.unit)?.keys() || [])].sort()
  const territories = [...(tree.get(geo.unit)?.get(geo.squad)?.keys() || [])].sort()
  const fots = geo.unit && geo.squad && geo.territory
    ? [...(tree.get(geo.unit)?.get(geo.squad)?.get(geo.territory) || [])].sort()
    : []

  const patch = (values) => onChange({ ...geo, ...values })

  const activeCount = [geo.unit, geo.squad, geo.territory, geo.fot].filter(Boolean).length
  const summary = activeCount === 0
    ? 'All geo'
    : [geo.unit, geo.squad, geo.territory, geo.fot].filter(Boolean).slice(-1)[0]

  return (
    <div className={`act-dropdown act-geo ${open ? 'is-open' : ''}`} ref={containerRef}>
      <button
        type="button"
        className={`act-dropdown-trigger ${open ? 'is-active' : ''} ${
          activeCount > 0 ? 'has-selection' : ''
        }`}
        onClick={() => setOpen((value) => !value)}
        aria-expanded={open}
        aria-haspopup="dialog"
      >
        <MapPin size={15} className="act-geo-pin" />
        <span className="act-dropdown-label">{summary}</span>
        {open ? <ChevronUp size={15} /> : <ChevronDown size={15} />}
      </button>

      {presence.mounted && (
        <div
          className={`act-geo-panel ${presence.closing ? 'is-closing' : ''}`}
          role="dialog"
          aria-label="Filter by geography"
        >
          <span className="act-geo-title">Filter by geography</span>
          <div className="act-geo-grid">
            <label>
              <select
                value={geo.unit}
                onChange={(event) =>
                  patch({ unit: event.target.value, squad: '', territory: '', fot: '' })
                }
              >
                <option value="">All Unit</option>
                {units.map((unit) => (
                  <option key={unit} value={unit}>{unit}</option>
                ))}
              </select>
            </label>
            <label>
              <select
                value={geo.squad}
                disabled={!geo.unit && units.length === 0}
                onChange={(event) =>
                  patch({ squad: event.target.value, territory: '', fot: '' })
                }
              >
                <option value="">All Squad</option>
                {squads.map((squad) => (
                  <option key={squad} value={squad}>{squad}</option>
                ))}
              </select>
            </label>
            <label>
              <select
                value={geo.territory}
                onChange={(event) => patch({ territory: event.target.value, fot: '' })}
              >
                <option value="">All Territory</option>
                {territories.map((territory) => (
                  <option key={territory} value={territory}>{territory}</option>
                ))}
              </select>
            </label>
            <label>
              <select
                value={geo.fot}
                disabled={fots.length === 0}
                onChange={(event) => patch({ fot: event.target.value })}
              >
                <option value="">All FOT</option>
                {fots.map((fot) => (
                  <option key={fot} value={fot}>{fot}</option>
                ))}
              </select>
            </label>
          </div>
          {activeCount > 0 && (
            <button
              type="button"
              className="act-geo-clear"
              onClick={() => patch({ unit: '', squad: '', territory: '', fot: '' })}
            >
              Clear geography
            </button>
          )}
        </div>
      )}
    </div>
  )
}

/* ------------------------------------------------------------------ */
/* Filter row                                                          */
/* ------------------------------------------------------------------ */

export default function ActivityFilters({
  filters,
  onFiltersChange,
  datePreset,
  onDatePresetChange,
  brandOptions = [],
  cropOptions = [],
  rows = [],
}) {
  const patch = (values) => onFiltersChange({ ...filters, ...values })
  const showCustomRange = datePreset === 'custom'

  return (
    <div className="act-filter-row">
      <div className="act-date-chips" role="group" aria-label="Date range">
        {DATE_PRESETS.map((preset) => (
          <button
            key={preset.key}
            type="button"
            className={datePreset === preset.key ? 'is-active' : ''}
            aria-pressed={datePreset === preset.key}
            onClick={() => onDatePresetChange(preset.key)}
          >
            {preset.key === 'custom' && <Calendar size={14} />}
            {preset.label}
          </button>
        ))}
      </div>

      {showCustomRange && (
        <div className="act-custom-range">
          <input
            type="date"
            value={filters.customFrom}
            onChange={(event) => patch({ customFrom: event.target.value })}
            aria-label="Custom start date"
          />
          <span>–</span>
          <input
            type="date"
            value={filters.customTo}
            onChange={(event) => patch({ customTo: event.target.value })}
            aria-label="Custom end date"
          />
        </div>
      )}

      <div className="act-filter-dropdowns">
        {brandOptions.length > 0 && (
          <MultiSelect
            options={brandOptions}
            selected={filters.brands}
            onChange={(value) => patch({ brands: value })}
            allLabel="All Brands"
            searchPlaceholder="Search brands..."
            labelFor={(selected, allSelected) =>
              allSelected || selected.length === 0
                ? 'All Brands'
                : selected.length === 1
                  ? selected[0]
                  : `${selected.length} brands`
            }
          />
        )}
        {cropOptions.length > 0 && (
          <MultiSelect
            options={cropOptions}
            selected={filters.crops}
            onChange={(value) => patch({ crops: value })}
            allLabel="All Crops"
            searchPlaceholder="Search crops..."
            labelFor={(selected, allSelected) =>
              allSelected || selected.length === 0
                ? 'All Crops'
                : selected.length === 1
                  ? selected[0]
                  : `${selected.length} crops`
            }
          />
        )}
        <GeoFilter geo={filters.geo} onChange={(value) => patch({ geo: value })} rows={rows} />
      </div>
    </div>
  )
}
