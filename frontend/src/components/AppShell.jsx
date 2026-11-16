import { useEffect, useState } from 'react'
import { Outlet, useLocation } from 'react-router-dom'
import Sidebar from './Sidebar'
import Topbar from './Topbar'

const desktopQuery = '(min-width: 1025px)'

function isDesktopViewport() {
  return typeof window !== 'undefined' && window.matchMedia(desktopQuery).matches
}

export default function AppShell() {
  const [sidebarOpen, setSidebarOpen] = useState(isDesktopViewport)
  const location = useLocation()

  useEffect(() => {
    if (!isDesktopViewport()) setSidebarOpen(false)
  }, [location.pathname])

  useEffect(() => {
    const mediaQuery = window.matchMedia(desktopQuery)
    const handleViewportChange = (event) => setSidebarOpen(event.matches)
    mediaQuery.addEventListener('change', handleViewportChange)
    return () => mediaQuery.removeEventListener('change', handleViewportChange)
  }, [])

  useEffect(() => {
    if (!sidebarOpen) return undefined
    const handleKeyDown = (event) => {
      if (event.key === 'Escape') setSidebarOpen(false)
    }
    window.addEventListener('keydown', handleKeyDown)
    return () => window.removeEventListener('keydown', handleKeyDown)
  }, [sidebarOpen])

  const toggleSidebar = () => setSidebarOpen((open) => !open)

  return (
    <div className={`app-shell ${sidebarOpen ? '' : 'is-sidebar-closed'}`}>
      <Sidebar open={sidebarOpen} onClose={() => setSidebarOpen(false)} />
      <button
        type="button"
        className={`sidebar-backdrop ${sidebarOpen ? 'is-visible' : ''}`}
        aria-label="Close navigation"
        tabIndex={sidebarOpen ? 0 : -1}
        onClick={() => setSidebarOpen(false)}
      />
      <div className="app-body">
        <Topbar
          sidebarOpen={sidebarOpen}
          onToggleMenu={toggleSidebar}
        />
        <main className="page-container">
          <Outlet />
        </main>
      </div>
    </div>
  )
}
