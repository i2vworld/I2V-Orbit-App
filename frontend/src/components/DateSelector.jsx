import { CalendarDays } from 'lucide-react'

/** Compact topbar date selector for the dashboard reporting date. */
export default function DateSelector({ value, onChange }) {
  return (
    <label className="topbar-date" title="Dashboard reporting date">
      <CalendarDays size={16} aria-hidden="true" />
      <input
        type="date"
        value={value || ''}
        onChange={(event) => {
          if (event.target.value) onChange(event.target.value)
        }}
        aria-label="Dashboard reporting date"
      />
    </label>
  )
}
