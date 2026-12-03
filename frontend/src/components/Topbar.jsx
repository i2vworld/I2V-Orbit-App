import { useEffect, useRef, useState } from 'react'
import {
  Check,
  ChevronDown,
  LogOut,
  Menu,
  Palette,
} from 'lucide-react'
import { useLocation } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import { navigationItems } from './Sidebar'

const pageTitles = {
  '/attendance': 'Attendance',
  '/attendance/corrections': 'Attendance Corrections',
  '/attendance/leaves': 'Leaves',
  '/attendance/night-halt': 'Night Halt',
  '/expense': 'Expense',
  '/hr-supplies': 'HO Supplies',
  '/activities': 'Activities',
  '/demo': 'Demo',
  '/map': 'Maps',
  '/admin': 'Admin',
}

const THEME_STORAGE_KEY = 'groundops.theme'

function currentTitle(pathname) {
  if (pathname === '/') return 'Home'
  return (
    pageTitles[pathname] ||
    navigationItems.find((item) => item.to !== '/' && pathname.startsWith(item.to))?.label ||
    'Workspace'
  )
}

function readTheme() {
  try {
    const saved = window.localStorage.getItem(THEME_STORAGE_KEY)
    // Migrate the previous dark-theme key to the updated graphite palette.
    if (saved === 'red-black') return 'graphite-teal'
    return saved || 'green'
  } catch {
    return 'green'
  }
}

export default function Topbar({ onToggleMenu, sidebarOpen }) {
  const location = useLocation()
  const { logout, user } = useAuth()
  const [profileOpen, setProfileOpen] = useState(false)
  const [theme, setTheme] = useState(readTheme)
  const profileAnchorRef = useRef(null)
  const title = currentTitle(location.pathname)
  const displayName = user?.displayName || user?.username || 'User'
  const roleLabel = user?.role || 'User'
  const avatarText = displayName.trim().charAt(0).toUpperCase() || 'U'

  useEffect(() => {
    document.documentElement.dataset.theme = theme
    try {
      window.localStorage.setItem(THEME_STORAGE_KEY, theme)
    } catch {
      // The selected theme still applies for this session if storage is blocked.
    }
  }, [theme])

  useEffect(() => {
    setProfileOpen(false)
  }, [location.pathname])

  useEffect(() => {
    if (!profileOpen) return undefined

    const handlePointerDown = (event) => {
      if (!profileAnchorRef.current?.contains(event.target)) {
        setProfileOpen(false)
      }
    }
    const handleKeyDown = (event) => {
      if (event.key === 'Escape') setProfileOpen(false)
    }

    document.addEventListener('pointerdown', handlePointerDown)
    document.addEventListener('keydown', handleKeyDown)
    return () => {
      document.removeEventListener('pointerdown', handlePointerDown)
      document.removeEventListener('keydown', handleKeyDown)
    }
  }, [profileOpen])

  const handleLogout = () => {
    setProfileOpen(false)
    logout()
  }

  return (
    <header className="topbar">
      <div className="topbar-left">
        <button
          type="button"
          className="icon-button menu-button"
          onClick={onToggleMenu}
          aria-label={sidebarOpen ? 'Close navigation' : 'Open navigation'}
          aria-expanded={sidebarOpen}
          aria-controls="primary-sidebar"
        >
          <Menu size={21} />
        </button>
        <div className="breadcrumb">
          <span>GroundOps</span>
          <span className="breadcrumb-separator">/</span>
          <strong>{title}</strong>
        </div>
      </div>

      <div className="topbar-actions">
        <div className="profile-menu-anchor" ref={profileAnchorRef}>
          <button
            type="button"
            className={`profile ${profileOpen ? 'is-open' : ''}`}
            onClick={() => setProfileOpen((open) => !open)}
            aria-haspopup="menu"
            aria-expanded={profileOpen}
            aria-controls="profile-menu"
          >
            <span className="avatar" aria-hidden="true">{avatarText}</span>
            <span className="profile-copy">
              <strong>{displayName}</strong>
              <span>{roleLabel}</span>
            </span>
            <ChevronDown
              className={`profile-chevron ${profileOpen ? 'is-open' : ''}`}
              size={16}
              aria-hidden="true"
            />
          </button>

          {profileOpen ? (
            <div className="profile-menu" id="profile-menu" role="menu">
              <div className="profile-menu-header">
                <span className="profile-menu-avatar" aria-hidden="true">{avatarText}</span>
                <span className="profile-menu-copy">
                  <strong>{displayName}</strong>
                  <span>{roleLabel}</span>
                </span>
              </div>

              <div className="profile-menu-divider" />

              <div className="profile-menu-section-label">
                <Palette size={16} aria-hidden="true" />
                <span>Theme</span>
              </div>

              <button
                type="button"
                role="menuitemradio"
                aria-checked={theme === 'green'}
                className={`profile-theme-option ${theme === 'green' ? 'is-selected' : ''}`}
                onClick={() => setTheme('green')}
              >
                <span className="theme-toggle theme-toggle-green" aria-hidden="true" />
                <span className="profile-theme-label">Green (default)</span>
                {theme === 'green' ? (
                  <Check className="profile-theme-check" size={18} aria-hidden="true" />
                ) : null}
              </button>

              <button
                type="button"
                role="menuitemradio"
                aria-checked={theme === 'graphite-teal'}
                className={`profile-theme-option ${theme === 'graphite-teal' ? 'is-selected' : ''}`}
                onClick={() => setTheme('graphite-teal')}
              >
                <span className="theme-toggle theme-toggle-graphite-teal" aria-hidden="true" />
                <span className="profile-theme-label">Graphite · Teal</span>
                {theme === 'graphite-teal' ? (
                  <Check className="profile-theme-check" size={18} aria-hidden="true" />
                ) : null}
              </button>

              <div className="profile-menu-divider profile-menu-divider-bottom" />

              <button
                type="button"
                role="menuitem"
                className="profile-signout"
                onClick={handleLogout}
              >
                <LogOut size={18} aria-hidden="true" />
                <span>Sign out</span>
              </button>
            </div>
          ) : null}
        </div>
      </div>
    </header>
  )
}
