import { useEffect, useRef, useState } from 'react'
import { Check, ChevronDown, Info, LogOut, Palette } from 'lucide-react'
import { useLocation } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import { useTheme } from '../context/ThemeContext'
import { usePresence } from '../hooks/usePresence'
import AboutOrbitModal from './AboutOrbitModal'

/**
 * Reusable profile control and dropdown, used in the top navigation bar and
 * in the bottom section of the sidebar. Handles theme selection and sign out.
 */
export default function ProfileMenu({ variant = 'topbar' }) {
  const { logout, user, avatarSrc } = useAuth()
  const { theme, setTheme } = useTheme()
  const location = useLocation()
  const [open, setOpen] = useState(false)
  const [aboutOpen, setAboutOpen] = useState(false)
  const presence = usePresence(open, 160)
  const anchorRef = useRef(null)
  const isSidebar = variant === 'sidebar'

  const displayName = user?.displayName || user?.username || 'User'
  const roleLabel = user?.role || 'User'
  const avatarText = displayName.trim().charAt(0).toUpperCase() || 'U'
  const [avatarFailed, setAvatarFailed] = useState(false)
  const avatarUrl = avatarSrc && !avatarFailed ? avatarSrc : null
  const menuId = isSidebar ? 'sidebar-profile-menu' : 'profile-menu'

  useEffect(() => {
    setAvatarFailed(false)
  }, [avatarSrc])

  useEffect(() => {
    setOpen(false)
  }, [location.pathname])

  useEffect(() => {
    if (!open) return undefined
    const handlePointerDown = (event) => {
      if (!anchorRef.current?.contains(event.target)) setOpen(false)
    }
    const handleKeyDown = (event) => {
      if (event.key === 'Escape') {
        event.stopPropagation()
        setOpen(false)
      }
    }
    document.addEventListener('pointerdown', handlePointerDown)
    document.addEventListener('keydown', handleKeyDown)
    return () => {
      document.removeEventListener('pointerdown', handlePointerDown)
      document.removeEventListener('keydown', handleKeyDown)
    }
  }, [open])

  const handleLogout = () => {
    setOpen(false)
    logout()
  }

  return (
    <div
      className={isSidebar ? 'sidebar-profile-anchor' : 'profile-menu-anchor'}
      ref={anchorRef}
    >
      <button
        type="button"
        className={
          isSidebar
            ? `sidebar-profile-button ${open ? 'is-open' : ''}`
            : `profile ${open ? 'is-open' : ''}`
        }
        onClick={() => setOpen((current) => !current)}
        aria-haspopup="menu"
        aria-expanded={open}
        aria-controls={menuId}
      >
        <span className="avatar" aria-hidden="true">
          {avatarUrl ? (
            <img
              className="avatar-image"
              src={avatarUrl}
              alt=""
              draggable="false"
              onError={() => setAvatarFailed(true)}
            />
          ) : (
            avatarText
          )}
        </span>
        <span className={isSidebar ? 'sidebar-profile-copy' : 'profile-copy'}>
          <strong>{displayName}</strong>
          <span>{roleLabel}</span>
        </span>
        <ChevronDown
          className={`profile-chevron ${open ? 'is-open' : ''}`}
          size={16}
          aria-hidden="true"
        />
      </button>

      {presence.mounted ? (
        <div
          className={`profile-menu ${isSidebar ? 'profile-menu-sidebar' : ''} ${
            presence.closing ? 'is-closing' : ''
          }`}
          id={menuId}
          role="menu"
        >
          <div className="profile-menu-header">
            <span className="profile-menu-avatar" aria-hidden="true">
              {avatarUrl ? (
                <img
                  className="avatar-image"
                  src={avatarUrl}
                  alt=""
                  draggable="false"
                  onError={() => setAvatarFailed(true)}
                />
              ) : (
                avatarText
              )}
            </span>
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
            <span className="profile-theme-label">I2V Light</span>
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
            <span className="profile-theme-label">I2V Midnight Graphite</span>
            {theme === 'graphite-teal' ? (
              <Check className="profile-theme-check" size={18} aria-hidden="true" />
            ) : null}
          </button>

          <div className="profile-menu-divider profile-menu-divider-bottom" />

          <button
            type="button"
            role="menuitem"
            className="profile-about-option"
            onClick={() => {
              setOpen(false)
              setAboutOpen(true)
            }}
          >
            <Info size={18} aria-hidden="true" />
            <span>About I2V Orbit</span>
          </button>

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

      <AboutOrbitModal open={aboutOpen} onClose={() => setAboutOpen(false)} />
    </div>
  )
}
