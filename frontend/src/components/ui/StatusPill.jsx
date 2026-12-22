import { CheckCircle2 } from 'lucide-react'

/**
 * Compact semantic status badge shared by dashboard tables.
 * Tones: success (green), warning (amber), error (red), neutral (gray).
 */
export default function StatusPill({ tone = 'neutral', children, dot = true, icon: Icon }) {
  const Mark = Icon || (tone === 'success' && dot ? CheckCircle2 : null)
  return (
    <span className={`ui-status-pill is-${tone}`}>
      {Mark ? (
        <Mark size={13} aria-hidden="true" />
      ) : dot ? (
        <i className="ui-status-dot" aria-hidden="true" />
      ) : null}
      <span>{children}</span>
    </span>
  )
}
