import { useEffect, useRef, useState } from 'react'
import {
  CalendarDays,
  CheckCircle2,
  ClipboardList,
  Clock3,
  Maximize2,
  TrendingUp,
  Users,
  XCircle,
} from 'lucide-react'
import { formatNumber, formatPercent } from '../utils/format'

function usePopoverDismiss(open, onClose) {
  const anchorRef = useRef(null)

  useEffect(() => {
    if (!open) return undefined

    const handlePointerDown = (event) => {
      if (anchorRef.current && !anchorRef.current.contains(event.target)) {
        onClose()
      }
    }
    const handleKeyDown = (event) => {
      if (event.key === 'Escape') onClose()
    }

    document.addEventListener('pointerdown', handlePointerDown)
    document.addEventListener('keydown', handleKeyDown)
    return () => {
      document.removeEventListener('pointerdown', handlePointerDown)
      document.removeEventListener('keydown', handleKeyDown)
    }
  }, [open, onClose])

  return anchorRef
}

export default function DayViewHeader({
  date,
  minDate,
  maxDate,
  summary,
  loading,
  otherPresentCount = 0,
  onDateChange,
  onOpenAllEmployees,
  onOpenOtherEmployees,
  onViewChange,
}) {
  const [insightsOpen, setInsightsOpen] = useState(false)
  const insightsRef = usePopoverDismiss(insightsOpen, () => setInsightsOpen(false))

  const presentCount = summary?.presentCount ?? 0
  const recordCount = summary?.recordCount ?? 0

  const insights = [
    { key: 'present', label: 'Present', value: summary?.presentCount, icon: CheckCircle2 },
    { key: 'absent', label: 'Absent', value: summary?.absentCount, icon: XCircle },
    { key: 'in-progress', label: 'In progress', value: summary?.inProgressCount, icon: Clock3 },
    { key: 'half-day', label: 'Half day', value: summary?.halfDayCount, icon: Clock3 },
    { key: 'not-marked', label: 'Not marked', value: summary?.notMarkedCount, icon: ClipboardList },
    { key: 'employees', label: 'Employees', value: summary?.employeeCount, icon: Users },
    { key: 'records', label: 'Records', value: summary?.recordCount, icon: ClipboardList },
  ]

  return (
    <section className="day-view-header" aria-label="Day view controls">
      <div className="day-view-header-left">
        <label className="day-date-picker" title="Attendance day">
          <input
            type="date"
            value={date || ''}
            min={minDate || undefined}
            max={maxDate || undefined}
            onChange={(event) => event.target.value && onDateChange(event.target.value)}
            aria-label="Attendance date"
          />
          <CalendarDays size={15} aria-hidden="true" />
        </label>

        <div className="day-present-count" aria-live="polite">
          {loading && !summary ? (
            <span className="skeleton skeleton-text" style={{ width: '96px' }} />
          ) : (
            <>
              <span className="day-present-fraction">
                {formatNumber(presentCount)}/{formatNumber(recordCount)}
              </span>
              <span className="day-present-word">Present</span>
            </>
          )}
        </div>

        {otherPresentCount > 0 ? (
          <button
            type="button"
            className="other-employees-pill"
            onClick={onOpenOtherEmployees}
            title="Employees with no Unit/Squad row, so they are not counted in the squad table above. Roles other than Supervisor/Field Officer cannot be identified in this database. Click to view the list."
          >
            plus <strong>{formatNumber(otherPresentCount)}</strong> other employees present
          </button>
        ) : null}

        <button type="button" className="all-employees-link" onClick={onOpenAllEmployees}>
          All employees
        </button>
      </div>

      <div className="day-view-header-right">
        <div className="view-switcher" role="group" aria-label="Attendance view mode">
          <button
            type="button"
            className="is-active"
            aria-pressed="true"
            onClick={() => onViewChange && onViewChange('day')}
          >
            Day view
          </button>
          <button type="button" onClick={() => onViewChange && onViewChange('hr')}>
            HR view
          </button>
          <button type="button" onClick={() => onViewChange && onViewChange('admin')}>
            Admin view
          </button>
        </div>

        <div className="insights-anchor" ref={insightsRef}>
          <button
            type="button"
            className="header-button"
            aria-expanded={insightsOpen}
            aria-haspopup="dialog"
            onClick={() => setInsightsOpen((open) => !open)}
          >
            <TrendingUp size={15} aria-hidden="true" />
            Insights
          </button>

          {insightsOpen ? (
            <div className="insights-popover" role="dialog" aria-label="Day insights">
              <div className="insights-popover-head">
                <span className="eyebrow">Day insights</span>
                <button
                  type="button"
                  className="icon-button"
                  onClick={() => setInsightsOpen(false)}
                  aria-label="Close insights"
                >
                  ×
                </button>
              </div>

              <div className="insights-rate">
                <strong>{formatPercent(summary?.presentPercent ?? 0)}</strong>
                <span>present rate</span>
              </div>

              <div className="insights-grid">
                {insights.map((item) => {
                  const Icon = item.icon
                  return (
                    <div className="insights-item" key={item.key}>
                      <Icon size={14} aria-hidden="true" />
                      <span>{item.label}</span>
                      <strong>{formatNumber(item.value)}</strong>
                    </div>
                  )
                })}
              </div>

              <p className="insights-note">
                Present includes FullDay, Present, HalfDay and StartedWork records. Unknown
                statuses are never reclassified.
              </p>
            </div>
          ) : null}
        </div>

        <button type="button" className="header-button" onClick={onOpenAllEmployees}>
          <Maximize2 size={15} aria-hidden="true" />
          Full view
        </button>
      </div>
    </section>
  )
}
