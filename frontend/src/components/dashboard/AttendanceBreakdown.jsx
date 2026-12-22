import { PieChart, Users } from 'lucide-react'
import ErrorState from '../ErrorState'
import EmptyState from '../EmptyState'
import DashboardCard from './DashboardCard'
import DashboardSkeleton from './DashboardSkeleton'
import { formatDate, formatNumber } from '../../utils/format'

const SEGMENTS = [
  { key: 'present', label: 'Present', color: 'var(--i2v-green)' },
  { key: 'absent', label: 'Absent', color: 'var(--i2v-error)' },
  { key: 'onLeave', label: 'On Leave', color: '#c3c9d4' },
]

export default function AttendanceBreakdown({
  point,
  onLeaveCount,
  loading,
  error,
  onRetry,
  leaveError,
  focusDate,
}) {
  const radius = 68
  const present = Number(point?.presentCount) || 0
  const absent = Number(point?.absentCount) || 0
  const onLeave = Number(onLeaveCount) || 0
  const values = { present, absent, onLeave }
  const total = present + absent + onLeave
  const attendancePercent = total > 0 ? (present * 100) / total : 0

  const circumference = 2 * Math.PI * radius
  let offsetAccumulator = 0
  const arcs = SEGMENTS.map((segment) => {
    const value = values[segment.key]
    const fraction = total > 0 ? value / total : 0
    const length = fraction * circumference
    const arc = {
      ...segment,
      value,
      fraction,
      length,
      offset: -offsetAccumulator * circumference,
    }
    offsetAccumulator += fraction
    return arc
  })

  return (
    <DashboardCard
      className="dash-breakdown-card"
      title="Attendance breakdown"
      subtitle={
        focusDate
          ? `Employee attendance split · ${formatDate(focusDate)}`
          : 'Employee attendance split'
      }
      icon={PieChart}
    >
      {loading ? (
        <DashboardSkeleton variant="donut" />
      ) : error ? (
        <ErrorState
          error={error}
          onRetry={onRetry}
          compact
          title="Unable to load attendance breakdown"
        />
      ) : total <= 0 ? (
        <EmptyState
          icon={Users}
          title="No attendance recorded"
          description={`There are no present, absent or approved leave records for ${
            focusDate ? formatDate(focusDate) : 'this date'
          }.`}
        />
      ) : (
        <div className="dash-breakdown-layout">
          <div className="dash-donut-wrap" aria-label={`Attendance breakdown for ${formatDate(focusDate)}`}>
            <svg viewBox="0 0 184 184" className="dash-donut" role="img" aria-hidden="true">
              <circle
                cx="92"
                cy="92"
                r={radius}
                fill="none"
                stroke="var(--surface-muted)"
                strokeWidth="18"
              />
              <g className="dash-donut-ring">
                {arcs.map((arc, index) => {
                  if (arc.fraction <= 0) return null
                  return (
                    <circle
                      key={arc.key}
                      cx="92"
                      cy="92"
                      r={radius}
                      fill="none"
                      stroke={arc.color}
                      strokeWidth="18"
                      strokeLinecap="butt"
                      strokeDasharray={`${arc.length} ${circumference - arc.length}`}
                      strokeDashoffset={arc.offset}
                      transform="rotate(-90 92 92)"
                      className="dash-donut-segment"
                      style={{ '--segment-index': index }}
                    />
                  )
                })}
              </g>
            </svg>
            <div className="dash-donut-center">
              <strong>{attendancePercent.toFixed(1)}%</strong>
              <span>attendance</span>
              <small>{formatNumber(total)} total</small>
            </div>
          </div>

          <ul className="dash-donut-legend" aria-label="Attendance breakdown legend">
            {arcs.map((arc) => (
              <li key={arc.key}>
                <span className="dash-donut-legend-label">
                  <i style={{ backgroundColor: arc.color }} aria-hidden="true" />
                  {arc.label}
                </span>
                <span className="dash-donut-legend-values">
                  <strong>{formatNumber(arc.value)}</strong>
                  <small>{(arc.fraction * 100).toFixed(1)}%</small>
                </span>
              </li>
            ))}
          </ul>

          <div className="dash-breakdown-foot">
            <span>Total employees in breakdown: {formatNumber(total)}</span>
            {leaveError ? (
              <span className="dash-breakdown-warning">
                Leave records could not be loaded; showing attendance records only.
              </span>
            ) : null}
          </div>
        </div>
      )}
    </DashboardCard>
  )
}
