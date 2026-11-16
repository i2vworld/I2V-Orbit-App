import { SearchX } from 'lucide-react'

export default function EmptyState({
  icon: Icon = SearchX,
  title = 'No records found',
  description = 'Try a different date range or clear the current filters.',
  action,
}) {
  return (
    <div className="empty-state">
      <div className="state-icon">
        <Icon size={22} />
      </div>
      <strong>{title}</strong>
      <p>{description}</p>
      {action}
    </div>
  )
}
