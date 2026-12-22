import { useRef, useState } from 'react'
import {
  Calendar,
  FileSpreadsheet,
  ListChecks,
  Tag,
  TrendingUp,
  Users,
} from 'lucide-react'
import AnimatedNumber from '../AnimatedNumber'
import { downloadReport, decimalCell, intCell, moneyCell, textCell } from '../../utils/exportExcel'
import { formatInr, formatMonthKey } from '../../data/activities'
import { formatNumber } from '../../utils/format'
import { MultiSelect } from './ActivityFilters'

/** Rounds a scale up to clean, evenly spaced ticks (0, 5K, 10K …). */
function niceScale(max, targetTicks = 5) {
  if (!(max > 0)) return { max: 1, ticks: [0, 1] }
  const roughStep = max / targetTicks
  const magnitude = 10 ** Math.floor(Math.log10(roughStep))
  const candidates = [1, 2, 2.5, 5, 10]
  const normalised = roughStep / magnitude
  const step = (candidates.find((value) => value >= normalised) || 10) * magnitude
  const niceMax = Math.ceil(max / step) * step
  const ticks = []
  for (let value = 0; value <= niceMax + step / 2; value += step) {
    ticks.push(Number(value.toFixed(6)))
  }
  return { max: niceMax, ticks }
}

function formatAxis(value) {
  const number = Number(value) || 0
  if (number >= 100000) return `${+(number / 100000).toFixed(1)}L`
  if (number >= 1000) return `${+(number / 1000).toFixed(1)}K`
  return String(Math.round(number))
}

function KpiCard({
  label,
  value,
  tone,
  format = formatNumber,
  round = true,
  fallback = '—',
}) {
  return (
    <div className={`act-kpi is-${tone}`}>
      <span className="act-kpi-label">{label}</span>
      <strong className="act-kpi-value">
        {typeof value === 'number' && Number.isFinite(value) ? (
          <AnimatedNumber value={value} format={format} round={round} duration={680} />
        ) : (
          fallback
        )}
      </strong>
    </div>
  )
}

function BreakdownPanel({ icon: Icon, title, rows }) {
  const max = Math.max(1, ...rows.map((row) => row.expense))
  return (
    <section className="act-breakdown">
      <h3><Icon size={16} /> {title}</h3>
      <div className="act-breakdown-list">
        {rows.length === 0 && (
          <p className="act-breakdown-empty">No data for these filters.</p>
        )}
        {rows.map((row) => (
          <div key={row.key} className="act-breakdown-row">
            <div className="act-breakdown-head">
              <strong>{row.key}</strong>
              <em>{formatInr(row.expense)}</em>
            </div>
            <div className="act-breakdown-bar">
              <span
                style={{
                  width: `${Math.max(2, (row.expense / max) * 100)}%`,
                }}
              />
            </div>
            <p>
              {row.activities} act · {row.reach.toLocaleString('en-US')} reach ·{' '}
              {row.reach > 0 ? `₹${(row.expense / row.reach).toFixed(1)}/reach` : '₹0/reach'}
            </p>
          </div>
        ))}
      </div>
    </section>
  )
}

function MonthChart({ months, kpis }) {
  // Three bars (Activities, Reach, Expense) per period on one clean axis —
  // all three series live in the same thousands range, so a single scale
  // keeps the chart readable without a second axis.
  const singleMonth = months.length <= 1
  const width = singleMonth ? 640 : 980
  const height = 330
  const padLeft = 64
  const padRight = 24
  const padTop = 48
  const padBottom = 48

  const plotWidth = width - padLeft - padRight
  const plotHeight = height - padTop - padBottom

  const maxValue = Math.max(
    0,
    ...months.flatMap((month) => [month.activities, month.reach, month.expense]),
  )
  const scale = niceScale(maxValue)
  const yFor = (value) => padTop + plotHeight - (value / scale.max) * plotHeight

  const reachActive = kpis.reach > 0
  const activitiesActive = kpis.activities > 0

  const series = [
    { key: 'activities', label: 'Activities', color: 'var(--i2v-charcoal)' },
    { key: 'reach', label: 'Reach', color: 'var(--i2v-red)' },
    { key: 'expense', label: 'Expense', color: 'var(--i2v-gray-500)' },
  ]

  const band = months.length > 0 ? plotWidth / months.length : plotWidth
  const groupGap = 14
  const barWidth = Math.min(58, Math.max(18, (band * 0.62 - groupGap * 2) / 3))
  const groupWidth = barWidth * 3 + groupGap * 2
  const showValueLabels = months.length > 0 && months.length <= 3 && barWidth >= 44

  const groupCenter = (index) => padLeft + band * index + band / 2
  const barX = (monthIndex, seriesIndex) =>
    groupCenter(monthIndex) - groupWidth / 2 + seriesIndex * (barWidth + groupGap)

  const chartRef = useRef(null)
  const [tooltip, setTooltip] = useState(null)

  const showTooltip = (event, content) => {
    const container = chartRef.current
    if (!container) return
    const target = event.currentTarget.getBoundingClientRect()
    const bounds = container.getBoundingClientRect()
    setTooltip({
      ...content,
      left: target.left - bounds.left + target.width / 2,
      top: target.top - bounds.top,
    })
  }
  const hideTooltip = () => setTooltip(null)

  return (
    <div className="act-chart" ref={chartRef}>
      <div className="act-chart-legend">
        <span className={activitiesActive ? '' : 'is-empty'}>
          <i className="is-activities" /> Activities{' '}
          <b>{kpis.activities.toLocaleString('en-US')}</b>
        </span>
        <span className={reachActive ? '' : 'is-empty'}>
          <i className="is-reach" /> Reach{' '}
          <b>{reachActive ? kpis.reach.toLocaleString('en-US') : 'no data'}</b>
        </span>
        <span>
          <i className="is-expense" /> Expense <b>{formatInr(kpis.expense)}</b>
        </span>
      </div>

      <svg
        viewBox={`0 0 ${width} ${height}`}
        className="act-chart-svg"
        style={{ maxWidth: `${width}px` }}
        role="img"
        aria-label="Month on month activity, reach and expense"
      >
        <defs>
          <filter id="act-bar-shadow" x="-60%" y="-60%" width="220%" height="220%">
            <feDropShadow
              dx="0"
              dy="4"
              stdDeviation="5"
              floodColor="#202124"
              floodOpacity="0.16"
            />
          </filter>
          <filter id="act-pill-shadow" x="-60%" y="-60%" width="220%" height="220%">
            <feDropShadow
              dx="0"
              dy="2"
              stdDeviation="3"
              floodColor="#202124"
              floodOpacity="0.12"
            />
          </filter>
        </defs>

        {/* Gridlines with clean, rounded axis labels. */}
        {scale.ticks.map((tick) => (
          <g key={`grid-${tick}`}>
            <line
              x1={padLeft}
              x2={width - padRight}
              y1={yFor(tick)}
              y2={yFor(tick)}
              className="act-chart-grid"
            />
            <text
              x={padLeft - 10}
              y={yFor(tick) + 4}
              textAnchor="end"
              className="act-chart-axis"
            >
              {formatAxis(tick)}
            </text>
          </g>
        ))}

        {/* Grouped bars: Activities · Reach · Expense for each period. */}
        {months.map((month, index) => {
          const monthLabel = formatMonthKey(month.key)
          const monthPillWidth = monthLabel.length * 7.6 + 24
          return (
            <g key={month.key}>
              {series.map((entry, seriesIndex) => {
                const value = month[entry.key]
                if (!(value > 0)) return null
                const x = barX(index, seriesIndex)
                const top = yFor(value)
                const label =
                  entry.key === 'expense'
                    ? formatInr(value)
                    : value.toLocaleString('en-US')
                const pillWidth = label.length * 7.1 + 16
                return (
                  <g
                    key={entry.key}
                    onMouseEnter={(event) =>
                      showTooltip(event, {
                        month: monthLabel,
                        label: entry.label,
                        value: label,
                        color: entry.color,
                      })
                    }
                    onMouseLeave={hideTooltip}
                  >
                    <rect
                      x={x}
                      y={top}
                      width={barWidth}
                      height={Math.max(2, padTop + plotHeight - top)}
                      rx={7}
                      className={`act-chart-bar is-${entry.key}`}
                      fill={entry.color}
                      filter="url(#act-bar-shadow)"
                    />
                    {showValueLabels && (
                      <g filter="url(#act-pill-shadow)">
                        <rect
                          x={x + barWidth / 2 - pillWidth / 2}
                          y={top - 32}
                          width={pillWidth}
                          height={25}
                          rx={12.5}
                          className="act-chart-pill"
                        />
                        <text
                          x={x + barWidth / 2}
                          y={top - 14.5}
                          textAnchor="middle"
                          className="act-chart-value"
                        >
                          {label}
                        </text>
                      </g>
                    )}
                  </g>
                )
              })}
              <rect
                x={groupCenter(index) - monthPillWidth / 2}
                y={height - padBottom + 9}
                width={monthPillWidth}
                height={25}
                rx={12.5}
                className="act-chart-month-pill"
              />
              <text
                x={groupCenter(index)}
                y={height - padBottom + 25}
                textAnchor="middle"
                className="act-chart-x"
              >
                {monthLabel}
              </text>
            </g>
          )
        })}
      </svg>

      {tooltip && (
        <div
          className="act-chart-tooltip"
          style={{ left: tooltip.left, top: tooltip.top }}
          role="status"
        >
          <span
            className="act-chart-tooltip-dot"
            style={{ background: tooltip.color }}
          />
          <span className="act-chart-tooltip-month">{tooltip.month}</span>
          <strong>{tooltip.value}</strong>
          <em>{tooltip.label}</em>
        </div>
      )}
    </div>
  )
}

export default function ActivityAnalysis({
  summary,
  filters,
  onFiltersChange,
  typeOptions,
  datePreset,
}) {
  const [exporting, setExporting] = useState(false)

  const { kpis, byKind, byBrand, bySquad, byMonth } = summary
  const maxMonthExpense = Math.max(1, ...byMonth.map((month) => month.expense))

  const handleExport = async () => {
    if (exporting) return
    setExporting(true)
    try {
      const today = new Date().toISOString().slice(0, 10)
      const perReach = (expense, reach) =>
        Number((reach > 0 ? expense / reach : 0).toFixed(1))
      const breakdown = (title, rows) => ({
        type: 'table',
        title,
        header: ['Name', 'Activities', 'Reach', 'Expense', 'Cost / Reach'],
        rows: rows.map((row) => [
          textCell(row.key),
          intCell(row.activities),
          intCell(row.reach),
          moneyCell(row.expense),
          decimalCell(perReach(row.expense, row.reach)),
        ]),
      })

      await downloadReport(`activity-analysis-${today}.xlsx`, {
        title: 'Activity Analysis',
        subtitle: `Date preset: ${datePreset} · ${kpis.activities.toLocaleString('en-US')} activities · ${kpis.types} activity types`,
        columns: [34, 14, 14, 18, 14],
        sections: [
          {
            type: 'kpi',
            rows: [
              ['Activities', intCell(kpis.activities)],
              ['Reach', intCell(kpis.reach)],
              ['Expense', moneyCell(kpis.expense)],
              ['Cost / Reach', decimalCell(kpis.costPerReach)],
              ['Brands', intCell(kpis.brands)],
              ['Activity types', intCell(kpis.types)],
            ],
          },
          breakdown('By Activity Type', byKind),
          breakdown('By Brand', byBrand),
          breakdown('By Squad', bySquad),
          {
            type: 'table',
            title: 'Month-on-month',
            header: ['Month', 'Activities', 'Reach', 'Expense', 'Cost / Reach'],
            rows: byMonth.map((month) => [
              textCell(formatMonthKey(month.key)),
              intCell(month.activities),
              intCell(month.reach),
              moneyCell(month.expense),
              decimalCell(perReach(month.expense, month.reach)),
            ]),
          },
        ],
      })
    } finally {
      setExporting(false)
    }
  }

  return (
    <div className="act-analysis">
      <div className="act-analysis-toolbar">
        <MultiSelect
          icon={ListChecks}
          options={typeOptions}
          selected={filters.kinds}
          onChange={(value) => onFiltersChange({ ...filters, kinds: value })}
          allLabel="All activity types"
          searchPlaceholder="Search activity types..."
          labelFor={(selected, allSelected) =>
            allSelected
              ? 'Activity types'
              : selected.length === 1
                ? selected[0]
                : `${selected.length} types`
          }
        />

        <h2 className="act-analysis-title">
          <TrendingUp size={19} /> Activity Analysis
        </h2>

        <button
          type="button"
          className="act-export-button"
          onClick={handleExport}
          disabled={exporting || kpis.activities === 0}
          aria-label="Export analysis to Excel"
          title="Export to Excel"
        >
          <FileSpreadsheet size={17} />
        </button>
      </div>

      <div className="act-kpi-grid">
        <KpiCard
          label="Activities"
          value={kpis.activities}
          tone="green"
        />
        <KpiCard label="Reach" value={kpis.reach} tone="blue" />
        <KpiCard label="Expense" value={kpis.expense} format={formatInr} tone="orange" />
        <KpiCard
          label="Cost / Reach"
          value={kpis.reach > 0 ? kpis.costPerReach : null}
          format={(number) => `₹${Number(number).toFixed(1)}`}
          round={false}
          tone="purple"
        />
        <KpiCard label="Brands" value={kpis.brands} tone="teal" />
        <KpiCard label="Activity types" value={kpis.types} tone="indigo" />
      </div>

      <div className="act-breakdown-grid">
        <BreakdownPanel icon={ListChecks} title="By Activity Type" rows={byKind} />
        <BreakdownPanel icon={Tag} title="By Brand" rows={byBrand} />
        <BreakdownPanel icon={Users} title="By Squad" rows={bySquad} />
      </div>

      <section className="act-mom">
        <h3><Calendar size={16} /> Month-on-month</h3>
        {byMonth.length === 0 ? (
          <p className="act-breakdown-empty">No data for these filters.</p>
        ) : (
          <MonthChart months={byMonth} kpis={kpis} />
        )}
      </section>

      <div className="act-mom-table-wrap">
        <table className="act-mom-table">
          <thead>
            <tr>
              <th>Month</th>
              <th>Activities</th>
              <th>Reach</th>
              <th>Expense</th>
              <th>Cost/Reach</th>
              <th>Spend trend</th>
              <th>MoM spend</th>
            </tr>
          </thead>
          <tbody>
            {byMonth.map((month, index) => {
              const previous = index > 0 ? byMonth[index - 1].expense : null
              const delta = previous ? ((month.expense - previous) / previous) * 100 : null
              return (
                <tr key={month.key}>
                  <td><strong>{formatMonthKey(month.key)}</strong></td>
                  <td>{month.activities.toLocaleString('en-US')}</td>
                  <td>{month.reach.toLocaleString('en-US')}</td>
                  <td>{formatInr(month.expense)}</td>
                  <td>
                    {month.reach > 0
                      ? `₹${(month.expense / month.reach).toFixed(1)}`
                      : '₹0'}
                  </td>
                  <td>
                    <span className="act-trend-bar">
                      <span
                        style={{
                          width: `${Math.max(3, (month.expense / maxMonthExpense) * 100)}%`,
                        }}
                      />
                    </span>
                  </td>
                  <td>
                    {delta === null ? (
                      '—'
                    ) : (
                      <span className={delta >= 0 ? 'is-up' : 'is-down'}>
                        {delta >= 0 ? '▲' : '▼'} {Math.abs(delta).toFixed(1)}%
                      </span>
                    )}
                  </td>
                </tr>
              )
            })}
            {byMonth.length === 0 && (
              <tr>
                <td colSpan={7} className="act-mom-empty">No rows for these filters.</td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
    </div>
  )
}
