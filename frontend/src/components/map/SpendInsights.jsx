import { useEffect, useMemo, useState } from 'react'
import {
  Activity,
  BarChart3,
  Lightbulb,
  PiggyBank,
  SlidersHorizontal,
  Tag,
  X,
} from 'lucide-react'
import AnimatedNumber from '../AnimatedNumber'
import ErrorState from '../ErrorState'
import { DATE_PRESETS, formatInr } from '../../data/activities'
import { usePresence } from '../../hooks/usePresence'
import { formatNumber } from '../../utils/format'

const LEVELS = [
  { key: 'unit', label: 'Unit', field: 'byUnit' },
  { key: 'squad', label: 'Squad', field: 'bySquad' },
  { key: 'territory', label: 'Territory', field: 'byTerritory' },
]

function formatCost(value) {
  const number = Number(value)
  if (!Number.isFinite(number)) return '₹0'
  return `₹${new Intl.NumberFormat('en-IN', { maximumFractionDigits: 1 }).format(number)}`
}

function formatEfficiency(value) {
  const number = Number(value)
  if (!Number.isFinite(number) || number <= 0) return '0.00'
  return number >= 0.01 ? number.toFixed(2) : number.toFixed(3)
}

function formatShare(expense, total) {
  const number = Number(total) > 0 ? (Number(expense) / Number(total)) * 100 : 0
  if (number >= 1) return `${number.toFixed(1)}%`
  return `${number.toFixed(2)}%`
}

function effectiveRows(rows) {
  return [...(rows || [])]
    .filter((row) => Number(row.expense) > 0 && Number(row.reach) > 0)
    .sort((a, b) => Number(a.costPerFarmer) - Number(b.costPerFarmer))
}

function BreakdownTable({ rows, label, totalExpense, showActs = true, showShare = true }) {
  const visible = useMemo(
    () =>
      [...(rows || [])]
        .filter((row) => Number(row.expense) > 0)
        .sort((a, b) => {
          const costA = Number(a.reach) > 0 ? Number(a.costPerFarmer) : Number.POSITIVE_INFINITY
          const costB = Number(b.reach) > 0 ? Number(b.costPerFarmer) : Number.POSITIVE_INFINITY
          return costA - costB
        })
        .slice(0, 12),
    [rows],
  )
  const maxCost = Math.max(
    ...visible
      .filter((row) => Number(row.reach) > 0)
      .map((row) => Number(row.costPerFarmer) || 0),
    1,
  )

  if (visible.length === 0) {
    return <p className="spend-empty">No expense recorded for this range.</p>
  }

  return (
    <div className="spend-table-wrap">
      <table className="spend-table">
        <thead>
          <tr>
            <th>#</th>
            <th>{label}</th>
            {showActs && <th>Acts</th>}
            <th>Expense</th>
            {showShare && <th>Share</th>}
            <th>Reach</th>
            <th>Cost/Farmer</th>
          </tr>
        </thead>
        <tbody>
          {visible.map((row, index) => (
            <tr key={row.key} className={index === 0 ? 'is-highlight' : ''}>
              <td className="spend-index">{index + 1}</td>
              <td className="spend-name">{row.key}</td>
              {showActs && <td>{formatNumber(row.activities)}</td>}
              <td>{formatInr(row.expense)}</td>
              {showShare && <td>{formatShare(row.expense, totalExpense)}</td>}
              <td>{formatNumber(Math.round(Number(row.reach) || 0))}</td>
              <td>
                {Number(row.reach) > 0 ? (
                  <span className="spend-cost">
                    <i
                      style={{
                        width: `${Math.max(4, (Number(row.costPerFarmer) / maxCost) * 100)}%`,
                      }}
                    />
                    <b>{formatCost(row.costPerFarmer)}</b>
                  </span>
                ) : (
                  <span className="spend-cost-empty">—</span>
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

export default function SpendInsights({
  open,
  data,
  loading,
  error,
  onRetry,
  onClose,
  preset,
  onPresetChange,
  filters,
  onFiltersChange,
  rangeLabel,
}) {
  const [level, setLevel] = useState('squad')
  const [budget, setBudget] = useState(50000)
  const [selectedSquad, setSelectedSquad] = useState('')
  const presence = usePresence(open, 190)

  const kpis = data?.kpis || {
    activities: 0,
    reach: 0,
    expense: 0,
    costPerFarmer: 0,
    growers: 0,
    retailers: 0,
  }
  const totalExpense = Number(kpis.expense) || 0

  const efficientSquads = useMemo(
    () => effectiveRows(data?.bySquad),
    [data],
  )
  const best = efficientSquads[0]
  const worst = efficientSquads[efficientSquads.length - 1]
  const bestEfficiency =
    best && Number(best.expense) > 0 ? Number(best.reach) / Number(best.expense) : 0
  const worstEfficiency =
    worst && Number(worst.expense) > 0 ? Number(worst.reach) / Number(worst.expense) : 0

  useEffect(() => {
    if (!open) return undefined
    const previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    const onKeyDown = (event) => {
      if (event.key === 'Escape') onClose()
    }
    window.addEventListener('keydown', onKeyDown)
    return () => {
      document.body.style.overflow = previousOverflow
      window.removeEventListener('keydown', onKeyDown)
    }
  }, [open, onClose])

  useEffect(() => {
    if (!best) return
    if (!efficientSquads.some((row) => row.key === selectedSquad)) {
      setSelectedSquad(best.key)
    }
  }, [best, efficientSquads, selectedSquad])

  if (!presence.mounted) return null

  const selected =
    efficientSquads.find((row) => row.key === selectedSquad) || best
  const budgetNumber = Math.max(Number(budget) || 0, 0)
  const selectedEfficiency =
    selected && Number(selected.expense) > 0
      ? Number(selected.reach) / Number(selected.expense)
      : 0
  const portfolioReach = efficientSquads.reduce(
    (sum, row) => sum + (Number(row.reach) || 0),
    0,
  )
  const portfolioExpense = efficientSquads.reduce(
    (sum, row) => sum + (Number(row.expense) || 0),
    0,
  )
  const portfolioEfficiency =
    portfolioExpense > 0 ? portfolioReach / portfolioExpense : 0
  const projected = budgetNumber * selectedEfficiency
  const even = budgetNumber * portfolioEfficiency
  const gain = projected - even
  const gainPercent = even > 0 ? (gain / even) * 100 : 0
  const projectedTotalReach = Math.round(
    (Number(selected?.reach) || 0) + projected,
  )
  const levelField = LEVELS.find((item) => item.key === level)?.field || 'bySquad'
  const levelLabel = LEVELS.find((item) => item.key === level)?.label || 'Squad'

  return (
    <div
      className={`spend-overlay ${presence.closing ? 'is-closing' : ''}`}
      role="dialog"
      aria-modal="true"
      aria-label="Spend Insights"
    >
      <div className="spend-shell">
        <header className="spend-header">
          <div className="spend-title">
            <PiggyBank size={24} className="spend-title-icon" />
            <h1>Spend Insights</h1>
          </div>
          <button type="button" className="spend-close" onClick={onClose} aria-label="Close spend insights">
            <X size={22} />
          </button>
        </header>

        <div className="spend-datebar">
          <div className="spend-date-presets" role="group" aria-label="Date range">
            {DATE_PRESETS.map((item) => (
              <button
                key={item.key}
                type="button"
                className={preset === item.key ? 'is-active' : ''}
                aria-pressed={preset === item.key}
                onClick={() => onPresetChange(item.key)}
              >
                {item.label}
              </button>
            ))}
          </div>

          {preset === 'custom' && (
            <div className="spend-custom-dates">
              <input
                type="date"
                value={filters.customFrom}
                aria-label="Start date"
                onChange={(event) => onFiltersChange({ customFrom: event.target.value })}
              />
              <span>–</span>
              <input
                type="date"
                value={filters.customTo}
                aria-label="End date"
                onChange={(event) => onFiltersChange({ customTo: event.target.value })}
              />
            </div>
          )}

          <span className="spend-range">{rangeLabel}</span>
        </div>

        {error && !data ? (
          <div className="spend-error">
            <ErrorState error={error} onRetry={onRetry} title="Unable to load spend insights" />
          </div>
        ) : loading && !data ? (
          <div className="spend-loading">
            <span className="mapv-spinner" />
            Loading spend insights…
          </div>
        ) : (
          <>
            {loading && <div className="spend-updating">Updating…</div>}

            <section className="spend-cards" aria-label="Spend summary">
              <article className="spend-metric">
                <span className="spend-metric-label">Cost per person</span>
                <strong><AnimatedNumber value={kpis.costPerFarmer ?? 0} format={formatCost} duration={680} round={false} /></strong>
                <small>spent to reach one grower/retailer</small>
              </article>
              <article className="spend-metric">
                <span className="spend-metric-label">Total expense</span>
                <strong><AnimatedNumber value={kpis.expense ?? 0} format={formatInr} duration={680} /></strong>
                <small>for the selected date range</small>
              </article>
              <article className="spend-metric">
                <span className="spend-metric-label">Total reach</span>
                <strong><AnimatedNumber value={kpis.reach ?? 0} format={formatNumber} duration={680} /></strong>
                <small>
                  {formatNumber(kpis.growers)} growers · {formatNumber(kpis.retailers)} retailers
                </small>
              </article>
              <article className="spend-metric">
                <span className="spend-metric-label">Activities</span>
                <strong><AnimatedNumber value={kpis.activities ?? 0} format={formatNumber} duration={680} /></strong>
                <small>matching records</small>
              </article>
            </section>

            {best && (
              <div className="spend-callout">
                <span className="spend-callout-icon"><Lightbulb size={20} /></span>
                <p>
                  <strong>Where to invest more next:</strong> {best.key} gives the best reach
                  per ₹ ({formatEfficiency(bestEfficiency)}) — each rupee here reaches the
                  most growers &amp; retailers.
                  <br />
                  <span>
                    Lowest: {worst.key} ({formatEfficiency(worstEfficiency)}) — review before
                    adding budget.
                  </span>
                </p>
              </div>
            )}

            <section className="spend-card spend-simulator">
              <header className="spend-card-head">
                <span><SlidersHorizontal size={18} /> Budget reallocation simulator</span>
                <small>Project added reach from extra budget — targeted vs spread evenly</small>
              </header>

              {efficientSquads.length === 0 ? (
                <p className="spend-empty">No squad expense data for this date range.</p>
              ) : (
                <>
                  <div className="spend-sim-controls">
                    <label>
                      <span>Extra budget (₹)</span>
                      <input
                        type="number"
                        min="0"
                        step="1000"
                        value={budget}
                        onChange={(event) => setBudget(event.target.value)}
                      />
                    </label>
                    <label>
                      <span>Invest in squad</span>
                      <select
                        value={selected?.key || ''}
                        onChange={(event) => setSelectedSquad(event.target.value)}
                      >
                        {efficientSquads.map((row) => (
                          <option key={row.key} value={row.key}>
                            {row.key} · {formatEfficiency(
                              Number(row.reach) / Number(row.expense),
                            )}/₹
                          </option>
                        ))}
                      </select>
                    </label>
                  </div>

                  <div className="spend-sim-results">
                    <article className="is-projected">
                      <span>Projected extra reach</span>
                      <strong>+{formatNumber(Math.round(projected))}</strong>
                      <small>
                        targeting {selected?.key} @ {formatEfficiency(selectedEfficiency)}/₹
                      </small>
                    </article>
                    <article>
                      <span>If spread evenly</span>
                      <strong>+{formatNumber(Math.round(even))}</strong>
                      <small>at portfolio rate {formatEfficiency(portfolioEfficiency)}/₹</small>
                    </article>
                    <article className="is-gain">
                      <span>Gain from targeting</span>
                      <strong>
                        {gain >= 0 ? '+' : ''}
                        {formatNumber(Math.round(gain))}
                      </strong>
                      <small>
                        {gainPercent >= 0 ? '+' : ''}
                        {gainPercent.toFixed(0)}% vs even split
                      </small>
                    </article>
                  </div>

                  <p className="spend-sim-foot">
                    {selected?.key} currently: <strong>{formatNumber(selected?.reach)}</strong> reach
                    from {formatInr(selected?.expense)}. Adding {formatInr(budgetNumber)} could lift
                    it to ~{formatNumber(projectedTotalReach)} reach · assumes
                    past efficiency holds
                  </p>
                </>
              )}
            </section>

            <section className="spend-card">
              <header className="spend-card-head spend-table-head">
                <span><BarChart3 size={18} /> By Squad</span>
                <div className="spend-segmented" role="group" aria-label="Breakdown level">
                  {LEVELS.map((item) => (
                    <button
                      key={item.key}
                      type="button"
                      className={level === item.key ? 'is-active' : ''}
                      aria-pressed={level === item.key}
                      onClick={() => setLevel(item.key)}
                    >
                      {item.label}
                    </button>
                  ))}
                </div>
              </header>
              <BreakdownTable
                rows={data?.[levelField]}
                label={levelLabel}
                totalExpense={totalExpense}
              />
            </section>

            <div className="spend-table-grid">
              <section className="spend-card">
                <header className="spend-card-head">
                  <span><Tag size={18} /> By Brand</span>
                </header>
                <BreakdownTable
                  rows={data?.byBrand}
                  label="Brand"
                  totalExpense={totalExpense}
                  showActs={false}
                />
              </section>

              <section className="spend-card">
                <header className="spend-card-head">
                  <span><Activity size={18} /> By Activity Type</span>
                </header>
                <BreakdownTable
                  rows={data?.byType}
                  label="Type"
                  totalExpense={totalExpense}
                  showShare={false}
                />
              </section>
            </div>
          </>
        )}
      </div>
    </div>
  )
}
