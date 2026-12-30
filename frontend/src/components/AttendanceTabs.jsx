import { NavLink } from 'react-router-dom'
import { canViewAttendanceReports, canViewNightHalt } from '../auth/roles'
import { useAuth } from '../context/AuthContext'

const tabs = [
  { label: 'Attendance', to: '/attendance', end: true, access: 'all' },
  { label: 'Attendance Corrections', to: '/attendance/corrections', access: 'reports' },
  { label: 'Leaves', to: '/attendance/leaves', access: 'reports' },
  { label: 'Night Halt', to: '/attendance/night-halt', access: 'night-halt' },
]

export default function AttendanceTabs() {
  const { user } = useAuth()
  const visibleTabs = tabs.filter((tab) => {
    if (tab.access === 'reports') {
      return canViewAttendanceReports(user?.role, user?.features)
    }
    if (tab.access === 'night-halt') {
      return canViewNightHalt(user?.role, user?.features)
    }
    return true
  })

  return (
    <nav className="sub-tabs" aria-label="Attendance sections">
      {visibleTabs.map((tab) => (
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
