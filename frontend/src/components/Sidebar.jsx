import { useLayoutEffect, useRef, useState } from 'react'
import {
  Activity,
  Fingerprint,
  Home,
  Map,
  Package,
  PlayCircle,
  Receipt,
  Settings,
  Store,
  Wallet,
  X,
} from 'lucide-react'
import { NavLink, useLocation } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import {
  canViewActivities,
  canViewAdvances,
  canViewDemo,
  canViewExpenses,
  isAdminRole,
  isOperationsManagerRole,
} from '../auth/roles'

export const navigationItems = [
  { label: 'Home', to: '/', icon: Home, end: true },
  { label: 'Attendance', to: '/attendance', icon: Fingerprint },
  { label: 'Expense', to: '/expense', icon: Receipt },
  { label: 'Advances', to: '/advances', icon: Wallet },
  { label: 'HO Supplies', to: '/hr-supplies', icon: Package },
  { label: 'Activities', to: '/activities', icon: Activity },
  { label: 'Demo', to: '/demo', icon: PlayCircle },
  { label: 'Maps', to: '/map', icon: Map },
  { label: 'Vendors', to: '/admin/vendors', icon: Store, vendorManagerOnly: true, end: true },
  { label: 'Admin', to: '/admin', icon: Settings },
]

function isRouteActive(pathname, item) {
  if (item.end) return pathname === item.to
  return pathname === item.to || pathname.startsWith(`${item.to}/`)
}

export default function Sidebar({ open, onClose }) {
  const { user } = useAuth()
  const location = useLocation()
  const navRef = useRef(null)
  const linkRefs = useRef([])
  const [indicator, setIndicator] = useState({ top: 0, height: 0, visible: false })

  const visibleItems = navigationItems.filter((item) => {
    if (item.vendorManagerOnly) return isOperationsManagerRole(user?.role)
    if (item.to === '/admin') return isAdminRole(user?.role)
    if (item.to === '/advances') return canViewAdvances(user?.role, user?.features)
    if (item.to === '/expense') return canViewExpenses(user?.role, user?.features)
    if (item.to === '/activities') return canViewActivities(user?.role, user?.features)
    if (item.to === '/demo') return canViewDemo(user?.role, user?.features)
    return true
  })
  const activeIndex = visibleItems.findIndex((item) => isRouteActive(location.pathname, item))

  useLayoutEffect(() => {
    const updateIndicator = () => {
      const nav = navRef.current
      const link = activeIndex >= 0 ? linkRefs.current[activeIndex] : null
      if (!nav || !link) {
        setIndicator((current) => (current.visible ? { ...current, visible: false } : current))
        return
      }
      const navRect = nav.getBoundingClientRect()
      const linkRect = link.getBoundingClientRect()
      setIndicator({
        top: linkRect.top - navRect.top + nav.scrollTop,
        height: linkRect.height,
        visible: true,
      })
    }

    updateIndicator()
    window.addEventListener('resize', updateIndicator)
    let observer
    if (typeof ResizeObserver !== 'undefined' && navRef.current) {
      observer = new ResizeObserver(updateIndicator)
      observer.observe(navRef.current)
    }
    return () => {
      window.removeEventListener('resize', updateIndicator)
      if (observer) observer.disconnect()
    }
  }, [activeIndex, open, visibleItems.length, location.pathname, user?.role, user?.features])

  return (
    <aside
      id="primary-sidebar"
      className={`sidebar ${open ? 'is-open' : ''}`}
      aria-label="Primary navigation"
    >
      <div className="sidebar-brand">
        <span className="brand-logo" role="img" aria-label="i2v" />
        <span className="brand-copy">
          <strong>Orbit</strong>
        </span>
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
      <nav className="sidebar-nav" ref={navRef}>
        <span
          className={`nav-active-indicator ${indicator.visible ? 'is-visible' : ''}`}
          aria-hidden="true"
          style={{
            height: `${indicator.height}px`,
            transform: `translate3d(0, ${indicator.top}px, 0)`,
          }}
        />
        {visibleItems.map((item, index) => {
          const Icon = item.icon
          return (
            <NavLink
              key={item.to}
              to={item.to}
              end={item.end}
              ref={(node) => {
                linkRefs.current[index] = node
              }}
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
