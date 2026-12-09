import { useEffect, useRef, useState } from 'react'
import { Outlet, useLocation } from 'react-router-dom'
import { useLoadingState } from '../context/LoadingContext'
import { MotionReadyProvider } from '../context/MotionReadyContext'
import Sidebar from './Sidebar'
import Topbar from './Topbar'

const desktopQuery = '(min-width: 1025px)'
const appMotionStartedAt = typeof performance === 'undefined' ? 0 : performance.now()
let appHasRevealedPage = false

function MotionPage({ children }) {
  const { isLoading } = useLoadingState()
  const [ready, setReady] = useState(false)
  const revealedRef = useRef(false)

  useEffect(() => {
    if (revealedRef.current || isLoading) return undefined

    const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches
    const delay = reducedMotion
      ? 0
      : appHasRevealedPage
        ? 90
        : Math.max(90, 520 - (performance.now() - appMotionStartedAt))

    const timer = window.setTimeout(() => {
      revealedRef.current = true
      appHasRevealedPage = true
      setReady(true)
    }, delay)

    return () => window.clearTimeout(timer)
  }, [isLoading])

  return (
    <MotionReadyProvider ready={ready}>
      <div className={`page-transition ${ready ? 'is-motion-ready' : ''}`}>
        {children}
      </div>
    </MotionReadyProvider>
  )
}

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
          <MotionPage key={location.pathname}>
            <Outlet />
          </MotionPage>
        </main>
      </div>
    </div>
  )
}
