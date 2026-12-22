import AnimatedNumber from '../AnimatedNumber'
import { formatNumber } from '../../utils/format'

export default function KpiCard({
  label,
  value,
  note,
  icon: Icon,
  tone = 'red',
  loading = false,
  restricted = false,
  error = false,
  format = formatNumber,
  round = true,
  duration = 760,
}) {
  const numeric = typeof value === 'number' && Number.isFinite(value)
  return (
    <article className={`dash-kpi tone-${tone}`}>
      <div className="dash-kpi-head">
        <span className="dash-kpi-label">{label}</span>
        <span className="dash-kpi-icon" aria-hidden="true">
          <Icon size={19} strokeWidth={1.9} />
        </span>
      </div>
      <div className="dash-kpi-value-row">
        {loading ? (
          <span className="skeleton dash-kpi-skeleton" aria-label={`Loading ${label}`} />
        ) : restricted ? (
          <strong className="dash-kpi-value">—</strong>
        ) : numeric ? (
          <strong className="dash-kpi-value">
            <AnimatedNumber value={value} format={format} round={round} duration={duration} />
          </strong>
        ) : (
          <strong className="dash-kpi-value">{value ?? '—'}</strong>
        )}
      </div>
      {note ? (
        <p className={`dash-kpi-note ${error ? 'is-error' : ''}`}>
          {loading ? 'Loading live data...' : note}
        </p>
      ) : null}
    </article>
  )
}
