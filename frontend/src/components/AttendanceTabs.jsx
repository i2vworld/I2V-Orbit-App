import { NavLink } from 'react-router-dom'
import { isManagerRole } from '../auth/roles'
import { useAuth } from '../context/AuthContext'

const tabs = [
  { label: 'Attendance', to: '/attendance', end: true },
  { label: 'Attendance Corrections', to: '/attendance/corrections', managerOnly: true },
  { label: 'Leaves', to: '/attendance/leaves', managerOnly: true },
  { label: 'Night Halt', to: '/attendance/night-halt', managerOnly: true },
]

export default function AttendanceTabs() {
  const { user } = useAuth()
  const visibleTabs = tabs.filter(
    (tab) => !tab.managerOnly || isManagerRole(user?.role),
  )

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
