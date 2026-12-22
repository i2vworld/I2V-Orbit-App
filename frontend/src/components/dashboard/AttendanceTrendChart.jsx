import { useEffect, useId, useMemo, useState } from 'react'
import { ChartNoAxesCombined } from 'lucide-react'
import ErrorState from '../ErrorState'
import EmptyState from '../EmptyState'
import DashboardCard from './DashboardCard'
import DashboardSkeleton from './DashboardSkeleton'
import {
  addIsoDays,
  formatDate,
  formatNumber,
  formatShortDate,
  startOfWeek,
} from '../../utils/format'

function buildDailySeries(points, focusDate) {
  const start = addIsoDays(focusDate, -13)
  return (points || [])
    .filter((point) => point.date >= start && point.date <= focusDate && point.recordCount > 0)
    .sort((a, b) => a.date.localeCompare(b.date))
    .map((point) => ({
      key: point.date,
      date: point.date,
      label: formatShortDate(point.date),
      value: point.presentCount,
      total: point.employeeCount,
      present: point.presentCount,
      absent: point.absentCount,
      records: point.recordCount,
      employees: point.employeeCount,
      percent: point.presentPercent,
      rangeLabel: formatDate(point.date),
      metricLabel: 'Present employees',
    }))
}

function buildWeeklySeries(points, focusDate) {
  const currentWeekStart = startOfWeek(focusDate)
  const firstWeekStart = addIsoDays(currentWeekStart, -49)
  const buckets = new Map()

  ;(points || []).forEach((point) => {
    if (
      point.recordCount <= 0 ||
      point.date < firstWeekStart ||
      point.date > focusDate
    ) {
      return
    }
    const weekStart = startOfWeek(point.date)
    const bucket = buckets.get(weekStart) || {
      key: weekStart,
      weekStart,
      lastDate: point.date,
      present: 0,
      absent: 0,
      records: 0,
      employeeSum: 0,
      activeDays: 0,
    }
    bucket.present += point.presentCount
    bucket.absent += point.absentCount
    bucket.records += point.recordCount
    bucket.employeeSum += point.employeeCount
    bucket.activeDays += 1
    if (point.date > bucket.lastDate) bucket.lastDate = point.date
    buckets.set(weekStart, bucket)
  })

  return [...buckets.values()]
    .sort((a, b) => a.key.localeCompare(b.key))
    .map((bucket) => {
      const avgPresent = Math.round(bucket.present / bucket.activeDays)
      const avgEmployees = Math.round(bucket.employeeSum / bucket.activeDays)
      const total = bucket.employeeSum
      const percent = total > 0
        ? Math.round((bucket.present * 100) / total)
        : 0
      return {
        key: bucket.key,
        date: bucket.weekStart,
        label: formatShortDate(bucket.weekStart),
        value: avgPresent,
        total,
        present: bucket.present,
        absent: bucket.absent,
        records: bucket.records,
        employees: avgEmployees,
        percent,
        rangeLabel: `${formatShortDate(bucket.weekStart)} – ${formatShortDate(bucket.lastDate)}`,
        metricLabel: 'Avg. daily present',
      }
    })
}

function buildPoints(series, width, height, padding) {
  if (!series.length) return { points: [], yMax: 4 }
  const plotWidth = width - padding.left - padding.right
  const plotHeight = height - padding.top - padding.bottom
  const maxValue = Math.max(...series.map((item) => item.value), 1)
  let yMax
  if (maxValue <= 4) {
    yMax = 4
  } else {
    const rough = maxValue / 4
    const pow = 10 ** Math.floor(Math.log10(rough))
    const step = Math.ceil(rough / pow) * pow
    yMax = step * 4
  }
  const baselineY = padding.top + plotHeight
  const points = series.map((item, index) => {
    const x = series.length === 1
      ? padding.left + plotWidth / 2
      : padding.left + (index / (series.length - 1)) * plotWidth
    const y = baselineY - (item.value / yMax) * plotHeight
    return { ...item, x, y }
  })
  return { points, yMax }
}

function smoothLine(points) {
  if (!points.length) return ''
  if (points.length === 1) return `M ${points[0].x} ${points[0].y}`
  let path = `M ${points[0].x} ${points[0].y}`
  for (let index = 0; index < points.length - 1; index += 1) {
    const p0 = points[index - 1] || points[index]
    const p1 = points[index]
    const p2 = points[index + 1]
    const p3 = points[index + 2] || p2
    const cp1x = p1.x + (p2.x - p0.x) / 6
    const cp1y = p1.y + (p2.y - p0.y) / 6
    const cp2x = p2.x - (p3.x - p1.x) / 6
    const cp2y = p2.y - (p3.y - p1.y) / 6
    path += ` C ${cp1x} ${cp1y}, ${cp2x} ${cp2y}, ${p2.x} ${p2.y}`
  }
  return path
}

function formatAxisValue(value) {
  if (Number.isInteger(value)) return formatNumber(value)
  return value.toFixed(1)
}

export default function AttendanceTrendChart({
  dailyPoints,
  loading,
  error,
  onRetry,
  focusDate,
}) {
  const [mode, setMode] = useState('daily')
  const [activeIndex, setActiveIndex] = useState(null)
  const [chartWidth, setChartWidth] = useState(720)
  const [chartCanvas, setChartCanvas] = useState(null)
  const gradientId = useId().replace(/:/g, '')

  useEffect(() => {
    if (!chartCanvas) return undefined
    const updateWidth = () => {
      const measured = Math.round(chartCanvas.getBoundingClientRect().width)
      if (measured > 0) setChartWidth(Math.min(720, Math.max(280, measured)))
    }
    updateWidth()
    if (typeof ResizeObserver === 'undefined') {
      window.addEventListener('resize', updateWidth)
      return () => window.removeEventListener('resize', updateWidth)
    }
    const observer = new ResizeObserver(updateWidth)
    observer.observe(chartCanvas)
    return () => observer.disconnect()
  }, [chartCanvas])

  const series = useMemo(() => {
    if (!focusDate) return []
    return mode === 'daily'
      ? buildDailySeries(dailyPoints, focusDate)
      : buildWeeklySeries(dailyPoints, focusDate)
  }, [dailyPoints, focusDate, mode])

  const isCompact = chartWidth < 520
  const width = chartWidth
  const height = isCompact ? 246 : 268
  const padding = useMemo(
    () =>
      isCompact
        ? { top: 16, right: 12, bottom: 34, left: 40 }
        : { top: 18, right: 18, bottom: 36, left: 50 },
    [isCompact],
  )
  const chart = useMemo(
    () => buildPoints(series, width, height, padding),
    [height, padding, series, width],
  )
  const { points = [], yMax = 4 } = chart
  const baselineY = height - padding.bottom
  const linePath = useMemo(() => smoothLine(points), [points])
  const areaPath = points.length
    ? `${linePath} L ${points[points.length - 1].x} ${baselineY} L ${points[0].x} ${baselineY} Z`
    : ''

  const summary = useMemo(() => {
    if (!series.length) return { avgPresent: 0, avgRate: 0, avgEmployees: 0 }
    const present = series.reduce((sum, item) => sum + item.present, 0)
    const total = series.reduce((sum, item) => sum + (item.total ?? item.records), 0)
    const employees = series.reduce((sum, item) => sum + item.employees, 0)
    return {
      avgPresent: Math.round(series.reduce((sum, item) => sum + item.value, 0) / series.length),
      avgRate: total > 0 ? Math.round((present * 100) / total) : 0,
      avgEmployees: Math.round(employees / series.length),
    }
  }, [series])

  const safeIndex = activeIndex !== null && activeIndex < points.length ? activeIndex : null
  const activePoint = safeIndex !== null ? points[safeIndex] : null
  const ticks = [0, 0.25, 0.5, 0.75, 1].map((fraction) => ({
    value: yMax * fraction,
    y: baselineY - fraction * (height - padding.top - padding.bottom),
  }))

  const tickCount = Math.min(5, points.length)
  const labelIndices = new Set(
    Array.from({ length: tickCount }, (_, index) =>
      Math.round((index * (points.length - 1)) / Math.max(1, tickCount - 1)),
    ),
  )
  const chartKey = `${mode}-${focusDate}-${series.length}-${series[0]?.key || 'none'}`
  const rangeSubtitle = series.length
    ? mode === 'daily'
      ? `Daily present employees · ${formatShortDate(series[0].date)} – ${formatShortDate(series[series.length - 1].date)}`
      : `Weekly average daily present employees · last ${series.length} week${series.length === 1 ? '' : 's'}`
    : mode === 'daily'
      ? 'Daily present employees · last 14 days'
      : 'Weekly average daily present employees · last 8 weeks'

  const handlePointerMove = (event) => {
    if (!points.length) return
    const rect = event.currentTarget.getBoundingClientRect()
    if (!rect.width) return
    const pointerX = ((event.clientX - rect.left) / rect.width) * width
    let nearest = 0
    let smallest = Infinity
    points.forEach((point, index) => {
      const distance = Math.abs(point.x - pointerX)
      if (distance < smallest) {
        smallest = distance
        nearest = index
      }
    })
    setActiveIndex(nearest)
  }

  const tooltipLeft = activePoint
    ? Math.min(84, Math.max(16, (activePoint.x / width) * 100))
    : 50

  return (
    <DashboardCard
      className="dash-trend-card"
      title="Attendance analytics"
      subtitle={rangeSubtitle}
      icon={ChartNoAxesCombined}
      actions={
        <div className="dash-segmented" role="group" aria-label="Attendance chart interval">
          <button
            type="button"
            className={mode === 'daily' ? 'is-active' : ''}
            aria-pressed={mode === 'daily'}
            onClick={() => {
              setMode('daily')
              setActiveIndex(null)
            }}
          >
            Daily
          </button>
          <button
            type="button"
            className={mode === 'weekly' ? 'is-active' : ''}
            aria-pressed={mode === 'weekly'}
            onClick={() => {
              setMode('weekly')
              setActiveIndex(null)
            }}
          >
            Weekly
          </button>
        </div>
      }
    >
      {loading ? (
        <DashboardSkeleton variant="chart" />
      ) : error ? (
        <ErrorState error={error} onRetry={onRetry} compact title="Unable to load attendance trend" />
      ) : !points.length ? (
        <EmptyState
          icon={ChartNoAxesCombined}
          title="No attendance trend data"
          description="There are no attendance records for the selected reporting period. Pick another date in the top bar or retry."
        />
      ) : (
        <>
          <div className="dash-chart-meta">
            <span className="dash-chart-legend">
              <i aria-hidden="true" />
              {mode === 'daily' ? 'Present employees' : 'Avg. daily present employees'}
            </span>
            <div className="dash-chart-stats">
              <span className="dash-chart-stat">
                <small>Avg. present</small>
                <strong>{formatNumber(summary.avgPresent)}</strong>
              </span>
              <span className="dash-chart-stat">
                <small>Attendance rate</small>
                <strong>{summary.avgRate}%</strong>
              </span>
              <span className="dash-chart-stat">
                <small>Avg. employees</small>
                <strong>{formatNumber(summary.avgEmployees)}</strong>
              </span>
            </div>
          </div>

          <div className="dash-chart-canvas" ref={setChartCanvas}>
            <svg
              className="dash-chart-svg"
              viewBox={`0 0 ${width} ${height}`}
              role="img"
              aria-label={`Attendance trend chart. ${rangeSubtitle}. Use the daily and weekly buttons to switch interval.`}
              onPointerMove={handlePointerMove}
              onPointerLeave={() => setActiveIndex(null)}
              onPointerCancel={() => setActiveIndex(null)}
            >
              <defs>
                <linearGradient id={gradientId} x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor="#e31837" stopOpacity="0.17" />
                  <stop offset="100%" stopColor="#e31837" stopOpacity="0.01" />
                </linearGradient>
              </defs>

              <g className="dash-chart-grid" aria-hidden="true">
                {ticks.map((tick) => (
                  <g key={tick.value}>
                    <line
                      x1={padding.left}
                      x2={width - padding.right}
                      y1={tick.y}
                      y2={tick.y}
                    />
                    <text
                      x={padding.left - 10}
                      y={tick.y + 4}
                      textAnchor="end"
                      className="dash-chart-y-label"
                    >
                      {formatAxisValue(tick.value)}
                    </text>
                  </g>
                ))}
              </g>

              <g key={chartKey}>
                <path
                  d={areaPath}
                  fill={`url(#${gradientId})`}
                  className="dash-chart-area"
                />
                <path
                  d={linePath}
                  fill="none"
                  stroke="var(--i2v-red)"
                  strokeWidth="2.4"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  pathLength="1"
                  className="dash-chart-line"
                />
              </g>

              <g aria-hidden="true">
                {points.map((point, index) => {
                  if (!labelIndices.has(index)) return null
                  const anchor =
                    index === 0
                      ? 'start'
                      : index === points.length - 1
                        ? 'end'
                        : 'middle'
                  return (
                    <text
                      key={`x-${point.key}`}
                      x={point.x}
                      y={height - 10}
                      textAnchor={anchor}
                      className="dash-chart-x-label"
                    >
                      {point.label}
                    </text>
                  )
                })}
              </g>

              {activePoint ? (
                <line
                  x1={activePoint.x}
                  x2={activePoint.x}
                  y1={padding.top}
                  y2={baselineY}
                  className="dash-chart-hover-line"
                  aria-hidden="true"
                />
              ) : null}

              <g>
                {points.map((point, index) => {
                  const active = safeIndex === index
                  return (
                    <circle
                      key={point.key}
                      cx={point.x}
                      cy={point.y}
                      r={active ? 5 : 3}
                      className={`dash-chart-point ${active ? 'is-active' : ''}`}
                      tabIndex={0}
                      role="button"
                      aria-label={`${point.rangeLabel}: ${formatNumber(point.value)} ${
                        mode === 'daily' ? 'present employees' : 'average daily present employees'
                      }, ${point.percent}% attendance rate`}
                      onFocus={() => setActiveIndex(index)}
                      onBlur={() => setActiveIndex(null)}
                    />
                  )
                })}
              </g>
            </svg>

            {activePoint ? (
              <div
                className="dash-chart-tooltip"
                role="status"
                style={{ left: `${tooltipLeft}%` }}
              >
                <span className="dash-chart-tooltip-date">{activePoint.rangeLabel}</span>
                <div className="dash-chart-tooltip-grid">
                  <span>Total</span>
                  <strong>{formatNumber(activePoint.total)}</strong>
                  <span>Present</span>
                  <strong>{formatNumber(activePoint.present)}</strong>
                  <span>Absent</span>
                  <strong>{formatNumber(activePoint.absent)}</strong>
                  <span>Percentage</span>
                  <strong>{activePoint.percent}%</strong>
                </div>
              </div>
            ) : null}
          </div>
        </>
      )}
    </DashboardCard>
  )
}
