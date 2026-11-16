import { NavLink } from 'react-router-dom'

const tabs = [
  { label: 'Attendance', to: '/attendance', end: true },
  { label: 'Attendance Corrections', to: '/attendance/corrections' },
  { label: 'Leaves', to: '/attendance/leaves' },
  { label: 'Night Halt', to: '/attendance/night-halt' },
]

export default function AttendanceTabs() {
  return (
    <nav className="sub-tabs" aria-label="Attendance sections">
      {tabs.map((tab) => (
        <NavLink
          key={tab.to}
          to={tab.to}
          end={tab.end}
          className={({ isActive }) => `sub-tab ${isActive ? 'is-active' : ''}`}
        >
          {tab.label}
        </NavLink>
      ))}
    </nav>
  )
}
