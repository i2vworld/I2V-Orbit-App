import { useEffect, useMemo, useRef, useState } from 'react'
import { useOutletContext } from 'react-router-dom'
import {
  CalendarDays,
  CheckCircle2,
  ClipboardCheck,
  Clock3,
  RefreshCw,
  Users,
} from 'lucide-react'
import {
  activitiesApi,
  attendanceApi,
  clearApiGetCache,
  dashboardApi,
  expensesApi,
  supplyRequestsApi,
} from '../api/client'
import { canViewFieldModules, isManagerRole } from '../auth/roles'
import { useAuth } from '../context/AuthContext'
import { useMeta } from '../context/MetaContext'
import { useToast } from '../context/ToastContext'
import { useApiQuery } from '../hooks/useApiQuery'
import {
  addIsoDays,
  formatCurrency,
  formatDate,
  formatLocalIsoDate,
  formatNumber,
  formatShortDate,
  startOfWeek,
} from '../utils/format'
import AttendanceBreakdown from '../components/dashboard/AttendanceBreakdown'
import AttendanceTrendChart from '../components/dashboard/AttendanceTrendChart'
import FieldOpsSummaryCard from '../components/dashboard/FieldOpsSummaryCard'
import KpiCard from '../components/dashboard/KpiCard'
import PendingApprovalsCard from '../components/dashboard/PendingApprovalsCard'
import RecentActivitiesCard from '../components/dashboard/RecentActivitiesCard'

const INDIA_TIME_ZONE = 'Asia/Kolkata'

function getIndiaNowParts(date = new Date()) {
  const parts = new Intl.DateTimeFormat('en-GB', {
    timeZone: INDIA_TIME_ZONE,
    weekday: 'long',
    day: 'numeric',
    month: 'long',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  }).formatToParts(date)
  return Object.fromEntries(parts.map((part) => [part.type, part.value]))
}

function greetingForHour(hour) {
  const numericHour = Number(hour)
  if (numericHour < 12) return 'Good morning'
  if (numericHour < 17) return 'Good afternoon'
  return 'Good evening'
}

function formatProfileName(value) {
  const raw = String(value || '').replace(/\s+/g, ' ').trim()
  if (!raw) return ''
  const words = raw.split(' ').map((word) => {
    if (!word) return ''
    if (word === word.toUpperCase() || word === word.toLowerCase()) {
      return word.charAt(0).toUpperCase() + word.slice(1).toLowerCase()
    }
    return word.charAt(0).toUpperCase() + word.slice(1)
  }).filter(Boolean)
  const formatted = words.join(' ')
  if (!formatted) return ''
  const first = words[0]
  // Long full names make the welcome heading unwieldy; use the first real
  // name when available, while keeping initial-based names complete.
  if (formatted.length > 22 && first.length >= 2 && /^[A-Za-z][A-Za-z'’-]*$/.test(first)) {
    return first
  }
  return formatted
}

function formatIndiaTime(date) {
  return new Intl.DateTimeFormat('en-GB', {
    timeZone: INDIA_TIME_ZONE,
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  }).format(date)
}

export default function HomePage() {
  const { user } = useAuth()
  const toast = useToast()
  const outlet = useOutletContext() || {}
  const {
    focusDate: contextFocusDate,
    focusReady = true,
    activityMeta,
    activityMetaLoading = false,
    activityMetaError = null,
    reloadActivityMeta,
  } = outlet
  const {
    meta,
    loading: metaLoading,
    error: metaError,
    reload: reloadMeta,
  } = useMeta()

  const canViewFieldData = canViewFieldModules(user?.role, user?.features)
  const canReviewLeaves = isManagerRole(user?.role)
  const currentUsername = String(user?.username || '').trim()
  const currentUsernameKey = currentUsername.toLowerCase()
  const fallbackDate = formatLocalIsoDate()
  const focusDate = contextFocusDate || fallbackDate
  const focusEnabled = Boolean(focusReady && focusDate)

  const [activityPage, setActivityPage] = useState(0)
  const [fieldPeriod, setFieldPeriod] = useState('today')
  const [lastUpdated, setLastUpdated] = useState(() => new Date())
  const [refreshing, setRefreshing] = useState(false)
  const refreshSawLoadingRef = useRef(false)
  const initialLoadedRef = useRef(false)

  const trendStart = addIsoDays(focusDate, -55)

  const trendQuery = useApiQuery(
    (signal) =>
      dashboardApi.attendanceTrend(
        { startDate: trendStart, endDate: focusDate },
        signal,
      ),
    [trendStart, focusDate],
    { enabled: focusEnabled, globalLoading: false },
  )

  const approvedLeavesQuery = useApiQuery(
    (signal) =>
      attendanceApi.leaves(
        {
          status: 3,
          startDate: focusDate,
          endDate: focusDate,
          page: 0,
          size: 1,
        },
        signal,
      ),
    [focusDate],
    { enabled: focusEnabled, globalLoading: false },
  )

  const recentActivitiesQuery = useApiQuery(
    (signal) => activitiesApi.list({ page: activityPage, size: 5 }, signal),
    [activityPage],
    { enabled: canViewFieldData, globalLoading: false },
  )

  const pendingApprovalsQuery = useApiQuery(
    async (signal) => {
      const leaveRequest = canReviewLeaves
        ? attendanceApi.leaves({ status: 0, page: 0, size: 2 }, signal)
        : Promise.resolve(null)
      const claimScope = canReviewLeaves ? {} : { userId: currentUsername }
      const submittedClaims = canViewFieldData
        ? expensesApi.claims({ status: 'submitted', ...claimScope, page: 0, size: 2 }, signal)
        : Promise.resolve(null)
      const opsClaims = canViewFieldData
        ? expensesApi.claims({ status: 'ops', ...claimScope, page: 0, size: 2 }, signal)
        : Promise.resolve(null)
      const suppliesRequest = currentUsername
        ? supplyRequestsApi.list({}, signal)
        : Promise.resolve([])

      const [leaveData, submittedData, opsData, suppliesData] = await Promise.all([
        leaveRequest,
        submittedClaims,
        opsClaims,
        suppliesRequest,
      ])

      const leaveCount = canReviewLeaves
        ? Number(leaveData?.stats?.notApprovedCount) || 0
        : 0
      const expenseCount = canViewFieldData
        ? (Number(submittedData?.totalElements) || 0) +
          (Number(opsData?.totalElements) || 0)
        : 0
      const suppliesRows = Array.isArray(suppliesData) ? suppliesData : []
      // Notifications only show supply requests submitted by the signed-in employee.
      const ownSupplies = suppliesRows.filter(
        (row) =>
          currentUsernameKey &&
          String(row.requestedBy || '').trim().toLowerCase() === currentUsernameKey,
      )
      const pendingSupplies = ownSupplies.filter(
        (row) => String(row.status || '').trim().toLowerCase() === 'pending',
      )
      const suppliesCount = pendingSupplies.length

      const items = []

      if (canReviewLeaves) {
        ;(leaveData?.content || []).forEach((row) => {
          const days = Number(row.leaveDays) || 0
          const metaText = [
            row.purpose || null,
            days > 0 ? `${formatNumber(days)} day${days === 1 ? '' : 's'}` : null,
          ]
            .filter(Boolean)
            .join(' · ')
          items.push({
            id: `leave-${row.id}`,
            typeKey: 'leave',
            typeLabel: 'Leave Request',
            requester: row.employeeName || row.userId || 'Employee',
            date: row.fromDate || null,
            statusLabel: row.statusLabel || 'Not approved',
            to: '/attendance/leaves',
            meta: metaText || 'Leave request',
          })
        })
      }

      if (canViewFieldData) {
        ;[...(submittedData?.content || []), ...(opsData?.content || [])].forEach((claim) => {
          const amount = Number(claim.amount) || 0
          const metaText = [
            claim.activity || claim.type || null,
            amount > 0 ? formatCurrency(amount) : null,
          ]
            .filter(Boolean)
            .join(' · ')
          items.push({
            id: `expense-${claim.id}`,
            typeKey: 'expense',
            typeLabel: 'Expense Claim',
            requester: claim.name || claim.userId || 'Employee',
            date: claim.date || null,
            statusLabel: claim.status || 'Pending approval',
            to: '/expense?view=expense-review',
            meta: metaText || 'Expense claim',
          })
        })
      }

      pendingSupplies.forEach((row) => {
        const metaText = [
          row.suppliesType || null,
          Number(row.totalQty) > 0 ? `Qty ${formatNumber(row.totalQty)}` : null,
        ]
          .filter(Boolean)
          .join(' · ')
        items.push({
          id: `supplies-${row.id}`,
          typeKey: 'supplies',
          typeLabel: 'HO Supplies',
          requester: row.requestedBy || 'Employee',
          date: row.requestDate || null,
          statusLabel: row.status || 'Pending',
          to: '/hr-supplies',
          meta: metaText || 'Supply request',
        })
      })

      items.sort((a, b) => String(b.date || '').localeCompare(String(a.date || '')))

      return {
        items,
        count: leaveCount + expenseCount + suppliesCount,
        categories: [
          { key: 'leave', label: 'Leave Requests', count: leaveCount },
          { key: 'expense', label: 'Expense Claims', count: expenseCount },
          { key: 'supplies', label: 'HO Supplies', count: suppliesCount },
        ],
      }
    },
    [canReviewLeaves, canViewFieldData, currentUsername, currentUsernameKey],
    { enabled: true, globalLoading: false },
  )

  const fieldOpsRange = useMemo(() => {
    if (!focusDate) return { startDate: '', endDate: '' }
    if (fieldPeriod === 'today') return { startDate: focusDate, endDate: focusDate }
    if (fieldPeriod === 'week') {
      return { startDate: startOfWeek(focusDate), endDate: focusDate }
    }
    return { startDate: `${focusDate.slice(0, 7)}-01`, endDate: focusDate }
  }, [fieldPeriod, focusDate])

  const fieldOpsQuery = useApiQuery(
    (signal) => dashboardApi.fieldOps(fieldOpsRange, signal),
    [fieldOpsRange.startDate, fieldOpsRange.endDate],
    { enabled: focusEnabled, globalLoading: false },
  )

  const anyLoading = Boolean(
    metaLoading ||
      activityMetaLoading ||
      trendQuery.loading ||
      approvedLeavesQuery.loading ||
      recentActivitiesQuery.loading ||
      pendingApprovalsQuery.loading ||
      fieldOpsQuery.loading,
  )

  const trendPoints = trendQuery.data || []
  const focusPoint = useMemo(
    () => trendPoints.find((point) => point.date === focusDate) || null,
    [focusDate, trendPoints],
  )

  const fieldSuccessRate = useMemo(() => {
    if (!Array.isArray(trendQuery.data)) return null
    const points = trendQuery.data.filter(
      (point) =>
        point.date >= fieldOpsRange.startDate &&
        point.date <= fieldOpsRange.endDate &&
        point.recordCount > 0,
    )
    const records = points.reduce((sum, point) => sum + point.recordCount, 0)
    const present = points.reduce((sum, point) => sum + point.presentCount, 0)
    return records > 0 ? Math.round((present * 1000) / records) / 10 : null
  }, [fieldOpsRange.endDate, fieldOpsRange.startDate, trendQuery.data])

  const pendingData = pendingApprovalsQuery.data
  const pendingCount = pendingData?.count || 0

  useEffect(() => {
    if (initialLoadedRef.current) return
    if (!focusEnabled || anyLoading) return
    initialLoadedRef.current = true
    setLastUpdated(new Date())
  }, [anyLoading, focusEnabled])

  useEffect(() => {
    if (!refreshing) {
      refreshSawLoadingRef.current = false
      return
    }
    if (anyLoading) {
      refreshSawLoadingRef.current = true
      return
    }
    if (!refreshSawLoadingRef.current) return
    refreshSawLoadingRef.current = false
    setRefreshing(false)
    setLastUpdated(new Date())

    const failed = Boolean(
      trendQuery.error ||
        pendingApprovalsQuery.error ||
        fieldOpsQuery.error ||
        recentActivitiesQuery.error ||
        (metaError && !meta) ||
        (canViewFieldData && activityMetaError && !activityMeta),
    )
    if (failed) {
      toast.error('Some dashboard data could not be refreshed. Please try again.')
    } else {
      toast.success('Dashboard refreshed with the latest live data.')
    }
  }, [
    activityMeta,
    activityMetaError,
    anyLoading,
    canViewFieldData,
    fieldOpsQuery.error,
    meta,
    metaError,
    pendingApprovalsQuery.error,
    recentActivitiesQuery.error,
    refreshing,
    toast,
    trendQuery.error,
  ])

  const handleRefresh = () => {
    if (refreshing) return
    clearApiGetCache()
    refreshSawLoadingRef.current = false
    setRefreshing(true)
    reloadMeta()
    if (reloadActivityMeta) reloadActivityMeta()
    trendQuery.reload()
    approvedLeavesQuery.reload()
    recentActivitiesQuery.reload()
    pendingApprovalsQuery.reload()
    fieldOpsQuery.reload()
  }

  const nowParts = getIndiaNowParts()
  const greeting = greetingForHour(nowParts.hour)
  const currentUsernameValue = String(user?.username || '').trim()
  const rawDisplayName = String(user?.displayName || '').trim()
  const profileName =
    rawDisplayName && rawDisplayName.toLowerCase() !== currentUsernameValue.toLowerCase()
      ? formatProfileName(rawDisplayName)
      : ''
  const profileRole = String(user?.role || '').trim()
  const greetingName = profileName || profileRole || 'there'
  const currentDateLabel = `${nowParts.weekday}, ${nowParts.day} ${nowParts.month} ${nowParts.year}`
  const lastUpdatedLabel = formatIndiaTime(lastUpdated)
  const lastUpdatedTitle = lastUpdated.toLocaleString()

  const totalEmployees = meta?.employeeCount
  const totalEmployeesLoading = metaLoading && !meta
  const totalEmployeesError = Boolean(metaError && !meta)

  const presentLoading = trendQuery.loading || !focusEnabled
  const presentError = Boolean(trendQuery.error)
  let presentNote = 'No attendance records for this date'
  if (presentError) {
    presentNote = 'Unable to load attendance'
  } else if (focusPoint) {
    presentNote = `${focusPoint.presentPercent}% attendance rate · ${formatShortDate(focusDate)}`
  }

  const activitiesLoading =
    canViewFieldData && activityMetaLoading && !activityMeta
  const activitiesError = Boolean(
    canViewFieldData && activityMetaError && !activityMeta,
  )
  const latestActivityDayCount = recentActivitiesQuery.data?.totalElements
  let activitiesNote = 'Total recorded field activities'
  if (!canViewFieldData) {
    activitiesNote = 'Role access required'
  } else if (activitiesError) {
    activitiesNote = 'Activity data unavailable'
  } else if (latestActivityDayCount !== undefined && latestActivityDayCount !== null) {
    activitiesNote = `${formatNumber(latestActivityDayCount)} logged on latest activity day`
  }

  const pendingLoading = pendingApprovalsQuery.loading
  const pendingError = Boolean(pendingApprovalsQuery.error)
  const pendingNote = pendingError
    ? 'Unable to load approvals'
    : pendingCount > 0
      ? 'Requires attention'
      : 'All caught up'

  const breakdownLoading =
    trendQuery.loading || (approvedLeavesQuery.loading && !approvedLeavesQuery.error)

  return (
    <div className="dash-page">
      <section className="dash-welcome" aria-labelledby="dash-welcome-title">
        <div className="dash-welcome-copy">
          <h1 id="dash-welcome-title">{greeting}, {greetingName}</h1>
        </div>
        <div className="dash-welcome-meta">
          <span className="dash-date-pill">
            <CalendarDays size={15} aria-hidden="true" />
            {currentDateLabel}
          </span>
          <span className="dash-live-status">
            <i aria-hidden="true" />
            Live data
          </span>
          <span className="dash-updated" title={lastUpdatedTitle}>
            Last updated {lastUpdatedLabel} IST
          </span>
          <button
            type="button"
            className="button button-secondary dash-refresh-button"
            onClick={handleRefresh}
            disabled={refreshing}
          >
            <RefreshCw
              size={15}
              className={refreshing ? 'is-spinning' : undefined}
              aria-hidden="true"
            />
            {refreshing ? 'Refreshing…' : 'Refresh'}
          </button>
        </div>
      </section>

      <section className="dash-kpi-grid" aria-label="Operational summary">
        <KpiCard
          label="Total Employees"
          value={totalEmployees}
          icon={Users}
          tone="red"
          loading={totalEmployeesLoading}
          error={totalEmployeesError}
          format={formatNumber}
        />
        <KpiCard
          label="Present Today"
          value={
            presentLoading || presentError
              ? null
              : focusPoint
                ? focusPoint.presentCount
                : 0
          }
          icon={CheckCircle2}
          tone="green"
          loading={presentLoading}
          error={presentError}
          format={formatNumber}
        />
        <KpiCard
          label="Activities Completed"
          value={canViewFieldData ? activityMeta?.totalRecords ?? null : null}
          icon={ClipboardCheck}
          tone="neutral"
          loading={activitiesLoading}
          restricted={!canViewFieldData}
          error={activitiesError}
          format={formatNumber}
        />
        <KpiCard
          label="Pending Approvals"
          value={pendingData ? pendingCount : null}
          icon={Clock3}
          tone="amber"
          loading={pendingLoading}
          error={pendingError}
          format={formatNumber}
        />
      </section>

      <div className="dash-grid">
        <div className="dash-span-8">
          <AttendanceTrendChart
            dailyPoints={trendPoints}
            loading={trendQuery.loading}
            error={trendQuery.error}
            onRetry={trendQuery.reload}
            focusDate={focusDate}
          />
        </div>

        <div className="dash-span-4">
          <AttendanceBreakdown
            point={focusPoint}
            onLeaveCount={approvedLeavesQuery.data?.totalElements ?? 0}
            loading={breakdownLoading}
            error={trendQuery.error}
            onRetry={() => {
              trendQuery.reload()
              approvedLeavesQuery.reload()
            }}
            leaveError={approvedLeavesQuery.error}
            focusDate={focusDate}
          />
        </div>

        <div className="dash-span-12">
          <RecentActivitiesCard
            query={recentActivitiesQuery}
            page={activityPage}
            onPageChange={setActivityPage}
            canView={canViewFieldData}
            activityMeta={activityMeta}
          />
        </div>

        <div className="dash-span-7">
          <PendingApprovalsCard
            combined={pendingData}
            loading={pendingLoading}
            error={pendingApprovalsQuery.error}
            onRetry={pendingApprovalsQuery.reload}
          />
        </div>

        <div className="dash-span-5">
          <FieldOpsSummaryCard
            period={fieldPeriod}
            onPeriodChange={setFieldPeriod}
            data={fieldOpsQuery.data}
            loading={fieldOpsQuery.loading}
            error={fieldOpsQuery.error}
            onRetry={fieldOpsQuery.reload}
            successRate={fieldSuccessRate}
            successRateLoading={trendQuery.loading && fieldSuccessRate === null}
            successRateError={Boolean(trendQuery.error)}
            focusDate={focusDate}
          />
        </div>
      </div>
    </div>
  )
}
