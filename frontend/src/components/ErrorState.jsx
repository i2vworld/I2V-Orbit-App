import { AlertTriangle, RotateCcw } from 'lucide-react'

export default function ErrorState({ error, onRetry, compact = false, title }) {
  const message =
    error?.message ||
    'Something went wrong while loading attendance data. Please try again.'
  return (
    <div className={`error-state ${compact ? 'is-compact' : ''}`} role="alert">
      <div className="state-icon is-error">
        <AlertTriangle size={compact ? 17 : 22} />
      </div>
      <div className="state-copy">
        <strong>{title || 'Unable to load this section'}</strong>
        <p>{message}</p>
      </div>
      {onRetry && (
        <button type="button" className="button button-secondary button-small" onClick={onRetry}>
          <RotateCcw size={14} />
          Retry
        </button>
      )}
    </div>
  )
}
