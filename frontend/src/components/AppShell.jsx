import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Outlet, useLocation } from 'react-router-dom'
import {
  activitiesApi,
  advancesApi,
  attendanceApi,
  expensesApi,
  supplyRequestsApi,
} from '../api/client'
import { canViewFieldModules, isManagerRole } from '../auth/roles'
import { MotionReadyProvider } from '../context/MotionReadyContext'
import { useAuth } from '../context/AuthContext'
import { useMeta } from '../context/MetaContext'
import { useApiQuery } from '../hooks/useApiQuery'
import { formatLocalIsoDate } from '../utils/format'
import MotionExitGhosts from './MotionExitGhosts'
import Sidebar from './Sidebar'
import Topbar from './Topbar'
import { documentTitleFor } from '../utils/branding'

const desktopQuery = '(min-width: 1025px)'
const DASHBOARD_DATE_KEY = 'groundops.dashboard.date'
const ADVANCE_READ_KEY_PREFIX = 'groundops.advance-notifications.read.'

function storedReadKey(username) {
  return `${ADVANCE_READ_KEY_PREFIX}${String(username || '').trim().toLowerCase()}`
}

function readAdvanceReadIds(username) {
  if (!username) return new Set()
  try {
    const raw = window.localStorage.getItem(storedReadKey(username))
    const parsed = raw ? JSON.parse(raw) : []
    return new Set(Array.isArray(parsed) ? parsed.map(String) : [])
  } catch {
    return new Set()
  }
}

function saveAdvanceReadIds(username, ids) {
  if (!username) return
  try {
    window.localStorage.setItem(storedReadKey(username), JSON.stringify([...ids]))
  } catch {
    // Read state still works for this session if storage is blocked.
  }
}

function notificationSortTime(item) {
  const raw = item?.sortAt || item?.date
  if (!raw) return 0
  const parsed = Date.parse(raw)
  return Number.isNaN(parsed) ? 0 : parsed
}

function compareNotificationsNewestFirst(a, b) {
  const diff = notificationSortTime(b) - notificationSortTime(a)
  if (diff !== 0) return diff
  return String(b.date || '').localeCompare(String(a.date || ''))
}

function isDesktopViewport() {
  return typeof window !== 'undefined' && window.matchMedia(desktopQuery).matches
}

function readStoredDashboardDate() {
  try {
    const stored = window.localStorage.getItem(DASHBOARD_DATE_KEY)
    return stored && /^\d{4}-\d{2}-\d{2}$/.test(stored) ? stored : null
  } catch {
    return null
  }
}

function MotionPage({ children }) {
  return (
    <MotionReadyProvider ready>
      <div className="page-transition is-motion-ready">{children}</div>
    </MotionReadyProvider>
  )
}

export default function AppShell() {
  const [sidebarOpen, setSidebarOpen] = useState(isDesktopViewport)
  const [selectedDate, setSelectedDate] = useState(readStoredDashboardDate)
  const lastHomeAnchorRef = useRef(null)
  const location = useLocation()
  const { user } = useAuth()
  const { meta, loading: metaLoading } = useMeta()
  const isHomeRoute = location.pathname === '/'
  const canViewFieldData = canViewFieldModules(user?.role, user?.features)
  const [readUpdateIds, setReadUpdateIds] = useState(() =>
    readAdvanceReadIds(user?.username),
  )

  useEffect(() => {
    setReadUpdateIds(readAdvanceReadIds(user?.username))
  }, [user?.username])

  const advanceNotificationsQuery = useApiQuery(
    (signal) => advancesApi.notifications(signal),
    [user?.username, user?.role],
    { enabled: Boolean(user?.username), globalLoading: false, keepPreviousData: true },
  )
  const workflowNotificationsQuery = useApiQuery(
    async (signal) => {
      const role = String(user?.role || '').trim().toLowerCase()
      const manager = isManagerRole(role)
      const canField = canViewFieldModules(role, user?.features)
      const username = String(user?.username || '').trim()
      const items = []
      let pendingCount = 0
      const pushItem = (item) =>
        items.push({ actionable: true, source: 'workflow', ...item })

      if (manager) {
        const leaveData = await attendanceApi.leaveNotifications(signal)
        pendingCount += Number(leaveData?.count) || 0
        ;(leaveData?.items || []).forEach((row) => {
          pushItem({
            id: `wf-leave-${row.id || row.leaveId}`,
            typeKey: row.typeKey || 'leave',
            typeLabel: row.typeLabel || 'Leave approval required',
            requester: row.requester || 'Employee',
            date: row.date || null,
            sortAt: row.sortAt || row.date || null,
            statusLabel: row.statusLabel || 'Pending',
            to: '/attendance/leaves',
            actionable: row.actionable !== false,
          })
        })

        const corrections = await attendanceApi.corrections(
          { status: 'New', page: 0, size: 4, fresh: true },
          signal,
        )
        pendingCount += Number(corrections?.stats?.newCount ?? corrections?.totalElements) || 0
        ;(corrections?.content || []).forEach((row) => {
          const notificationDate = row.createdDate || row.correctionDate || null
          pushItem({
            id: `wf-correction-${row.id}`,
            typeKey: 'correction',
            typeLabel: 'Attendance correction required',
            requester: row.requesterName || row.requesterId || 'Employee',
            date: notificationDate,
            sortAt: row.sortAt || notificationDate,
            statusLabel: row.status || 'New',
            to: '/attendance/corrections',
          })
        })
      }

      if (canField) {
        const claimScope = manager ? {} : { userId: username }
        const [submittedData, opsData] = await Promise.all([
          expensesApi.claims(
            { status: 'submitted', ...claimScope, page: 0, size: 4, fresh: true },
            signal,
          ),
          expensesApi.claims(
            { status: 'ops', ...claimScope, page: 0, size: 4, fresh: true },
            signal,
          ),
        ])
        pendingCount +=
          (Number(submittedData?.totalElements) || 0) +
          (Number(opsData?.totalElements) || 0)
        const addClaims = (rows, stage) => {
          ;(rows || []).forEach((claim) => {
            const label = !manager
              ? 'Expense claim pending'
              : stage === 'submitted'
                ? 'Expense approval required'
                : 'Expense finance approval pending'
            pushItem({
              id: `wf-expense-${stage}-${claim.id}`,
              typeKey: 'expense',
              typeLabel: label,
              requester:
                `${claim.name || claim.userId || 'Employee'}` +
                (claim.activity || claim.type ? ` - ${claim.activity || claim.type}` : ''),
              date: claim.date || null,
              sortAt: claim.date || null,
              statusLabel: claim.status || 'Pending approval',
              to: '/expense?view=expense-review',
            })
          })
        }
        addClaims(submittedData?.content, 'submitted')
        addClaims(opsData?.content, 'ops')
      }

      if (manager) {
        const suppliesRows = await supplyRequestsApi.list({ fresh: true }, signal)
        const pendingSupplies = (Array.isArray(suppliesRows) ? suppliesRows : []).filter(
          (row) => String(row.status || '').trim().toLowerCase() === 'pending',
        )
        pendingCount += pendingSupplies.length
        pendingSupplies.slice(0, 5).forEach((row) => {
          pushItem({
            id: `wf-supply-${row.id}`,
            typeKey: 'supplies',
            typeLabel: 'HO Supplies request pending',
            requester: row.requestedBy || 'Employee',
            date: row.requestDate || null,
            sortAt: row.requestDate || null,
            statusLabel:
              `${row.suppliesType || 'Supplies'}` +
              (Number(row.totalQty) > 0 ? ` - Qty ${row.totalQty}` : ''),
            to: '/hr-supplies',
          })
        })
      }

      items.sort(compareNotificationsNewestFirst)
      return { items: items.slice(0, 20), pendingCount }
    },
    [user?.username, user?.role, user?.features],
    { enabled: Boolean(user?.username), globalLoading: false, keepPreviousData: true },
  )
  const reloadAdvanceNotifications = advanceNotificationsQuery.reload
  const reloadWorkflowNotifications = workflowNotificationsQuery.reload

  useEffect(() => {
    if (!user?.username) return undefined
    const refresh = () => {
      reloadAdvanceNotifications()
      reloadWorkflowNotifications()
    }
    const timer = window.setInterval(refresh, 15000)
    window.addEventListener('focus', refresh)
    window.addEventListener('i2v:advances-changed', refresh)
    window.addEventListener('i2v:workflow-changed', refresh)
    return () => {
      window.clearInterval(timer)
      window.removeEventListener('focus', refresh)
      window.removeEventListener('i2v:advances-changed', refresh)
      window.removeEventListener('i2v:workflow-changed', refresh)
    }
  }, [user?.username, reloadAdvanceNotifications, reloadWorkflowNotifications])

  const advanceNotifications = useMemo(
    () =>
      (advanceNotificationsQuery.data || []).map((item) => ({
        id: `adv-${item.id}`,
        notificationId: item.id,
        typeKey: item.type || 'advance',
        typeLabel: item.typeLabel || 'Advance update',
        requester: item.requester || '',
        date: item.onDate || null,
        sortAt: item.sortAt || item.onDate || null,
        statusLabel: item.statusLabel || '',
        to: `/advances/${item.eventId}`,
        actionable: Boolean(item.actionable),
        source: 'advance',
      })),
    [advanceNotificationsQuery.data],
  )

  const mergedNotifications = useMemo(() => {
    const workflowData = workflowNotificationsQuery.data || {
      items: [],
      pendingCount: 0,
    }
    const baseItems = Array.isArray(workflowData.items) ? workflowData.items : []
    const baseCount = Number(workflowData.pendingCount) || 0
    const pendingAdvances = advanceNotifications.filter((item) => item.actionable)
    const unreadUpdates = advanceNotifications.filter(
      (item) => !item.actionable && !readUpdateIds.has(item.notificationId),
    )
    const items = [
      ...baseItems,
      ...pendingAdvances,
      ...unreadUpdates,
    ].sort(compareNotificationsNewestFirst)
    const pendingCount = baseCount + pendingAdvances.length
    const count = pendingCount + unreadUpdates.length
    return { count, pendingCount, items }
  }, [workflowNotificationsQuery.data, advanceNotifications, readUpdateIds])

  const handleNotificationOpen = useCallback(
    (item) => {
      if (!item || item.actionable || item.source !== 'advance' || !item.notificationId) {
        return
      }
      setReadUpdateIds((current) => {
        if (current.has(item.notificationId)) return current
        const next = new Set(current)
        next.add(item.notificationId)
        saveAdvanceReadIds(user?.username, next)
        return next
      })
    },
    [user?.username],
  )

  const activityMetaQuery = useApiQuery(
    (signal) => activitiesApi.meta(signal),
    [isHomeRoute, canViewFieldData],
    { enabled: isHomeRoute && canViewFieldData, globalLoading: false },
  )
  const activityMeta = activityMetaQuery.data

  const attendanceLatest = meta?.latestDate || null
  const activityLatest = activityMeta?.latestDate || null
  let anchorDate = attendanceLatest || activityLatest || formatLocalIsoDate()
  if (attendanceLatest && activityLatest) {
    anchorDate = activityLatest < attendanceLatest ? activityLatest : attendanceLatest
  }

  const homeAnchorReady =
    isHomeRoute &&
    Boolean(meta) &&
    (!canViewFieldData || Boolean(activityMeta))
  if (homeAnchorReady) lastHomeAnchorRef.current = anchorDate
  const anchorAvailable = Boolean(meta) || Boolean(activityMeta)
  const homeAnchor = anchorAvailable
    ? anchorDate
    : lastHomeAnchorRef.current || anchorDate
  const stableAnchor = isHomeRoute
    ? homeAnchor
    : lastHomeAnchorRef.current || anchorDate
  const effectiveDate = selectedDate || stableAnchor
  const focusReady =
    Boolean(selectedDate) ||
    Boolean(lastHomeAnchorRef.current) ||
    (!(metaLoading && !meta) &&
      !(canViewFieldData && isHomeRoute && activityMetaQuery.loading && !activityMeta))

  const handleDateChange = useCallback((value) => {
    if (!value) return
    setSelectedDate(value)
    try {
      window.localStorage.setItem(DASHBOARD_DATE_KEY, value)
    } catch {
      // The selected date still works for this session if storage is blocked.
    }
  }, [])

  const outletContext = useMemo(
    () => ({
      focusDate: effectiveDate,
      focusReady,
      anchorDate,
      setFocusDate: handleDateChange,
      activityMeta,
      activityMetaLoading: activityMetaQuery.loading,
      activityMetaError: activityMetaQuery.error,
      reloadActivityMeta: activityMetaQuery.reload,
    }),
    [
      activityMeta,
      activityMetaQuery.error,
      activityMetaQuery.loading,
      activityMetaQuery.reload,
      anchorDate,
      effectiveDate,
      focusReady,
      handleDateChange,
    ],
  )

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

  useEffect(() => {
    document.title = documentTitleFor(location.pathname)
  }, [location.pathname])

  return (
    <div className={`app-shell ${sidebarOpen ? '' : 'is-sidebar-closed'}`}>
      <MotionExitGhosts />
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
          focusDate={effectiveDate}
          onDateChange={handleDateChange}
          notifications={mergedNotifications}
          onNotificationOpen={handleNotificationOpen}
        />
        <main className="page-container">
          <MotionPage key={location.pathname}>
            <Outlet context={outletContext} />
          </MotionPage>
          <footer className="app-footer">
            <span className="app-footer-copy">
              © {new Date().getFullYear()} I2V. All rights reserved.
            </span>
          </footer>
        </main>
      </div>
    </div>
  )
}
