import { useEffect, useRef, useState } from 'react'
import { Bell, ChevronRight, Menu } from 'lucide-react'
import { Link, useLocation } from 'react-router-dom'
import { usePresence } from '../hooks/usePresence'
import { formatNumber, formatShortDate } from '../utils/format'
import DateSelector from './DateSelector'
import GlobalSearch from './GlobalSearch'
import ProfileMenu from './ProfileMenu'
import { currentPageTitle } from '../utils/branding'

export default function Topbar({
  onToggleMenu,
  sidebarOpen,
  focusDate,
  onDateChange,
  notifications = { count: 0, items: [] },
  onNotificationOpen,
}) {
  const location = useLocation()
  const [notificationsOpen, setNotificationsOpen] = useState(false)
  const notificationPresence = usePresence(notificationsOpen, 160)
  const notificationAnchorRef = useRef(null)
  const title = currentPageTitle(location.pathname)
  const totalCount = Number(notifications?.count) || 0
  const pendingCount = Number(notifications?.pendingCount ?? totalCount) || 0
  const updateCount = Math.max(0, totalCount - pendingCount)
  const pendingItems = notifications?.items || []

  useEffect(() => {
    setNotificationsOpen(false)
  }, [location.pathname])

  useEffect(() => {
    if (!notificationsOpen) return undefined
    const handlePointerDown = (event) => {
      if (!notificationAnchorRef.current?.contains(event.target)) {
        setNotificationsOpen(false)
      }
    }
    const handleKeyDown = (event) => {
      if (event.key === 'Escape') {
        event.stopPropagation()
        setNotificationsOpen(false)
      }
    }
    document.addEventListener('pointerdown', handlePointerDown)
    document.addEventListener('keydown', handleKeyDown)
    return () => {
      document.removeEventListener('pointerdown', handlePointerDown)
      document.removeEventListener('keydown', handleKeyDown)
    }
  }, [notificationsOpen])

  const badgeLabel = totalCount > 99 ? '99+' : String(totalCount)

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
        <div className="topbar-left-context">
          {!sidebarOpen ? (
            <div className="topbar-brand" role="img" aria-label="I2V Orbit">
              <span className="brand-logo topbar-brand-logo" aria-hidden="true" />
              <strong aria-hidden="true">Orbit</strong>
            </div>
          ) : null}
          <div className="breadcrumb" aria-label="Breadcrumb">
            <strong>{title}</strong>
          </div>
        </div>
      </div>

      <div className="topbar-center">
        <GlobalSearch />
      </div>

      <div className="topbar-actions">
        <DateSelector value={focusDate} onChange={onDateChange} />

        <div className="notification-anchor" ref={notificationAnchorRef}>
          <button
            type="button"
            className={`icon-button topbar-icon-button notification-button ${
              notificationsOpen ? 'is-open' : ''
            }`}
            onClick={() => setNotificationsOpen((open) => !open)}
            aria-label={
              totalCount > 0
                ? pendingCount > 0 && updateCount === 0
                  ? `Notifications, ${pendingCount} pending approvals`
                  : `Notifications, ${totalCount} new`
                : 'Notifications'
            }
            aria-haspopup="menu"
            aria-expanded={notificationsOpen}
            aria-controls="notification-menu"
            title="Notifications"
          >
            <Bell size={18} aria-hidden="true" />
            {totalCount > 0 ? (
              <span className="notification-badge" aria-hidden="true">{badgeLabel}</span>
            ) : null}
          </button>

          {notificationPresence.mounted ? (
            <div
              className={`notification-menu ${notificationPresence.closing ? 'is-closing' : ''}`}
              id="notification-menu"
              role="menu"
            >
              <div className="notification-menu-head">
                <strong>Notifications</strong>
                <span>
                  {totalCount > 0
                    ? pendingCount > 0 && updateCount === 0
                      ? `${formatNumber(pendingCount)} pending`
                      : `${formatNumber(totalCount)} new`
                    : 'I2V Orbit'}
                </span>
              </div>

              {pendingItems.length ? (
                <div className="notification-list">
                  {pendingItems.slice(0, 10).map((item) => (
                    <Link
                      key={item.id}
                      to={item.to || '/'}
                      className="notification-item"
                      role="menuitem"
                      onClick={() => {
                        onNotificationOpen?.(item)
                        setNotificationsOpen(false)
                      }}
                    >
                      <span className="notification-item-icon" aria-hidden="true">
                        <Bell size={15} />
                      </span>
                      <span className="notification-item-copy">
                        <strong>{item.typeLabel}</strong>
                        <span>{item.requester}</span>
                        <small>
                          {(item.date ? formatShortDate(item.date) : 'No date') +
                            (item.statusLabel ? ` · ${item.statusLabel}` : '')}
                        </small>
                      </span>
                      <ChevronRight size={15} aria-hidden="true" />
                    </Link>
                  ))}
                </div>
              ) : (
                <div className="notification-menu-empty">
                  <span className="notification-menu-icon" aria-hidden="true">
                    <Bell size={16} />
                  </span>
                  <strong>You&apos;re all caught up</strong>
                  <p>No new I2V Orbit notifications right now.</p>
                </div>
              )}

              {totalCount > 0 ? (
                <Link
                  to={pendingItems[0]?.to || '/'}
                  className="notification-menu-footer"
                  onClick={() => {
                    if (pendingItems[0]) onNotificationOpen?.(pendingItems[0])
                    setNotificationsOpen(false)
                  }}
                >
                  {pendingCount > 0 ? 'Open pending approvals' : 'Open updates'}
                  <ChevronRight size={15} aria-hidden="true" />
                </Link>
              ) : null}
            </div>
          ) : null}
        </div>

        <ProfileMenu variant="topbar" />
      </div>
    </header>
  )
}
