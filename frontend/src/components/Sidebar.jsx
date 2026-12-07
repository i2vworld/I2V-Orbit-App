import {
  Activity,
  Fingerprint,
  Home,
  Map,
  Package,
  PlayCircle,
  Receipt,
  Settings,
  X,
} from 'lucide-react'
import { NavLink } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import { canViewFieldModules, isAdminRole } from '../auth/roles'

export const navigationItems = [
  { label: 'Home', to: '/', icon: Home, end: true },
  { label: 'Attendance', to: '/attendance', icon: Fingerprint },
  { label: 'Expense', to: '/expense', icon: Receipt },
  { label: 'HO Supplies', to: '/hr-supplies', icon: Package },
  { label: 'Activities', to: '/activities', icon: Activity },
  { label: 'Demo', to: '/demo', icon: PlayCircle },
  { label: 'Maps', to: '/map', icon: Map },
  { label: 'Admin', to: '/admin', icon: Settings },
]

export default function Sidebar({ open, onClose }) {
  const { user } = useAuth()
  const visibleItems = navigationItems.filter((item) => {
    if (item.to === '/admin') return isAdminRole(user?.role)
    if (item.to === '/expense' || item.to === '/activities' || item.to === '/demo') {
      return canViewFieldModules(user?.role)
    }
    return true
  })

  return (
    <aside
      id="primary-sidebar"
      className={`sidebar ${open ? 'is-open' : ''}`}
      aria-label="Primary navigation"
    >
      <div className="sidebar-brand">
        <span className="brand-logo" role="img" aria-label="i2v" />
        <button
          type="button"
          className="sidebar-close"
          onClick={onClose}
          aria-label="Close navigation"
        >
          <X size={20} />
        </button>
      </div>

      <div className="sidebar-section-label">Workspace</div>
      <nav className="sidebar-nav">
        {visibleItems.map((item) => {
          const Icon = item.icon
          return (
            <NavLink
              key={item.to}
              to={item.to}
              end={item.end}
              className={({ isActive }) => `nav-link ${isActive ? 'is-active' : ''}`}
            >
              <Icon size={19} strokeWidth={1.9} aria-hidden="true" />
              <span>{item.label}</span>
              {item.to === '/attendance' && <span className="nav-live-dot" title="Live module" />}
            </NavLink>
          )
        })}
      </nav>
    </aside>
  )
}
