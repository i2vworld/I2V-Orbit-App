import {
  AlertTriangle,
  CheckCircle2,
  ClipboardList,
  Clock3,
  Hourglass,
  MinusCircle,
  Users,
  XCircle,
} from 'lucide-react'
import AnimatedNumber from './AnimatedNumber'
import ErrorState from './ErrorState'
import { formatNumber, formatPercent } from '../utils/format'

export default function SummaryStrip({
  summary,
  loading,
  error,
  onRetry,
  rangeLabel,
}) {
  if (error) {
    return (
      <section className="summary-card summary-card-error" aria-label="Attendance snapshot">
        <ErrorState
          error={error}
          onRetry={onRetry}
          compact
          title="Unable to load the attendance snapshot"
        />
      </section>
    )
  }

  const presentPercent = summary?.presentPercent ?? 0
  const unknownCount = summary?.unknownCount ?? 0

  const metrics = [
    {
      key: 'employees',
      label: 'Employees',
      hint: 'Unique employees',
      value: summary?.employeeCount,
      icon: Users,
      tone: 'blue',
    },
    {
      key: 'records',
      label: 'Records',
      hint: 'Employee-day rows',
      value: summary?.recordCount,
      icon: ClipboardList,
      tone: 'neutral',
    },
    {
      key: 'present',
      label: 'Present',
      hint: 'Incl. half day & in progress',
      value: summary?.presentCount,
      icon: CheckCircle2,
      tone: 'green',
    },
    {
      key: 'absent',
      label: 'Absent',
      hint: 'Marked absent',
      value: summary?.absentCount,
      icon: XCircle,
      tone: 'red',
    },
    {
      key: 'half-day',
      label: 'Half day',
      hint: 'Subset of present',
      value: summary?.halfDayCount,
      icon: Hourglass,
      tone: 'amber',
    },
    {
      key: 'in-progress',
      label: 'In progress',
      hint: 'Started work',
      value: summary?.inProgressCount,
      icon: Clock3,
      tone: 'blue',
    },
    {
      key: 'not-marked',
      label: 'Not marked',
      hint: 'Blank status',
      value: summary?.notMarkedCount,
      icon: MinusCircle,
      tone: 'slate',
    },
  ]

  if (unknownCount > 0) {
    metrics.push({
      key: 'unknown',
      label: 'Unknown',
      hint: 'Status not classified',
      value: unknownCount,
      icon: AlertTriangle,
      tone: 'red',
    })
  }

  return (
    <section
      className={`summary-card ${loading ? 'is-loading' : ''}`}
      aria-label="Attendance snapshot"
      aria-busy={loading}
    >
      <div className="summary-intro">
        <div className="summary-intro-top">
          <span className="eyebrow">Snapshot</span>
          <span className="summary-range">{rangeLabel}</span>
        </div>
        <div className="present-rate">
          {loading && !summary ? (
            <span className="skeleton skeleton-rate" />
          ) : (
            <strong>
              <AnimatedNumber
                value={presentPercent}
                format={formatPercent}
                duration={650}
                round={false}
              />
            </strong>
          )}
          <span>present rate</span>
        </div>
        <p>
          Present includes FullDay, Present, HalfDay and StartedWork records. Unknown status
          values are never reclassified.
        </p>
      </div>

      <div className="summary-metrics">
        {metrics.map((metric) => {
          const Icon = metric.icon
          return (
            <div className={`summary-metric tone-${metric.tone}`} key={metric.key}>
              <span className="metric-icon" aria-hidden="true">
                <Icon size={16} />
              </span>
              <div className="metric-copy">
                <span className="metric-label">{metric.label}</span>
                {loading && summary == null ? (
                  <span className="skeleton skeleton-value" />
                ) : (
                  <strong>
                    <AnimatedNumber
                      value={metric.value ?? 0}
                      format={formatNumber}
                      duration={650}
                    />
                  </strong>
                )}
                <span className="metric-hint">{metric.hint}</span>
              </div>
            </div>
          )
        })}
      </div>
    </section>
  )
}
