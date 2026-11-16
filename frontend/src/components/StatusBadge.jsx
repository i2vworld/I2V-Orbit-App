const fallbackLabels = {
  present: 'Present',
  half_day: 'Half day',
  in_progress: 'In progress',
  absent: 'Absent',
  not_marked: 'Not marked',
  unknown: 'Unknown',
}

export default function StatusBadge({ category, label }) {
  const tone = ['present', 'half_day', 'in_progress', 'absent', 'not_marked', 'unknown'].includes(
    category,
  )
    ? category
    : 'unknown'
  return (
    <span className={`status-badge status-${tone}`}>
      <span className="status-badge-dot" aria-hidden="true" />
      {label || fallbackLabels[tone]}
    </span>
  )
}
