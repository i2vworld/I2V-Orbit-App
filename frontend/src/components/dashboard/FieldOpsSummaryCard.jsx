import { Activity, MapPin, Users } from 'lucide-react'
import ErrorState from '../ErrorState'
import DashboardCard from './DashboardCard'
import DashboardSkeleton from './DashboardSkeleton'
import {
  formatDate,
  formatNumber,
  formatShortDate,
  startOfWeek,
} from '../../utils/format'

const PERIODS = [
  { key: 'today', label: 'Today' },
  { key: 'week', label: 'This Week' },
  { key: 'month', label: 'This Month' },
]

function periodRange(focusDate, period) {
  if (!focusDate) return { start: '', end: '' }
  if (period === 'today') return { start: focusDate, end: focusDate }
  if (period === 'week') return { start: startOfWeek(focusDate), end: focusDate }
  return { start: `${focusDate.slice(0, 7)}-01`, end: focusDate }
}

export default function FieldOpsSummaryCard({
  period,
  onPeriodChange,
  data,
  loading,
  error,
  onRetry,
  successRate,
  successRateLoading,
  successRateError = false,
  focusDate,
}) {
  const { start, end } = periodRange(focusDate, period)
  const rangeLabel = start && end
    ? start === end
      ? formatDate(start)
      : `${formatShortDate(start)} – ${formatShortDate(end)}`
    : 'Selected period'

  const normalizedSuccessRate =
    successRate === null || successRate === undefined ? null : successRate
  const metrics = [
    {
      key: 'regions',
      label: 'Active Regions',
      value: formatNumber(data?.activeRegions ?? 0),
      note: 'Territories with field activity',
      icon: MapPin,
    },
    {
      key: 'staff',
      label: 'Field Staff',
      value: formatNumber(data?.fieldStaff ?? 0),
      note: 'Officers active in period',
      icon: Users,
    },
    {
      key: 'success',
      label: 'Field Activity Success Rate',
      value: successRateLoading
        ? null
        : normalizedSuccessRate === null
          ? '—'
          : `${normalizedSuccessRate.toFixed(1)}%`,
      note: successRateLoading
        ? 'Loading attendance rate'
        : normalizedSuccessRate === null
          ? successRateError
            ? 'Attendance data unavailable'
            : 'No attendance records in period'
          : 'Present attendance over records',
      icon: Activity,
    },
  ]

  return (
    <DashboardCard
      className="dash-fieldops-card"
      title="Field operations summary"
      subtitle="Operational coverage for the selected period"
      icon={MapPin}
    >
      <div className="dash-fieldops-toolbar">
        <span className="dash-fieldops-range">{rangeLabel}</span>
        <div className="dash-segmented" role="group" aria-label="Field operations period">
          {PERIODS.map((item) => (
            <button
              key={item.key}
              type="button"
              className={period === item.key ? 'is-active' : ''}
              aria-pressed={period === item.key}
              onClick={() => onPeriodChange(item.key)}
            >
              {item.label}
            </button>
          ))}
        </div>
      </div>

      {loading ? (
        <DashboardSkeleton variant="metrics" />
      ) : error ? (
        <ErrorState
          error={error}
          onRetry={onRetry}
          compact
          title="Unable to load field operations summary"
        />
      ) : (
        <>
          <div className="dash-fieldops-grid">
            {metrics.map((metric) => {
              const Icon = metric.icon
              return (
                <article className="dash-fieldops-metric" key={metric.key}>
                  <div className="dash-fieldops-metric-head">
                    <span className="dash-fieldops-icon" aria-hidden="true">
                      <Icon size={16} />
                    </span>
                    <span className="dash-fieldops-label">{metric.label}</span>
                  </div>
                  {metric.value === null ? (
                    <span
                      className="skeleton dash-fieldops-value-skeleton"
                      aria-label={`Loading ${metric.label}`}
                    />
                  ) : (
                    <strong className="dash-fieldops-value">{metric.value}</strong>
                  )}
                  <small className="dash-fieldops-note">{metric.note}</small>
                </article>
              )
            })}
          </div>
          <p className="dash-fieldops-foot">
            Success rate reflects present attendance over recorded attendance for this period.
          </p>
        </>
      )}
    </DashboardCard>
  )
}
