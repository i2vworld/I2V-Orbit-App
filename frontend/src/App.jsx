import { useEffect } from 'react'
import { Navigate, Outlet, Route, Routes, useLocation } from 'react-router-dom'
import AppShell from './components/AppShell'
import {
  canViewActivities,
  canViewAdvances,
  canViewAttendanceReports,
  canViewDemo,
  canViewExpenses,
  canViewNightHalt,
  isAdminRole,
  isOperationsManagerRole,
} from './auth/roles'
import { useAuth } from './context/AuthContext'
import { MetaProvider } from './context/MetaContext'
import AttendanceLayout from './pages/AttendanceLayout'
import AttendancePage from './pages/AttendancePage'
import CorrectionsPage from './pages/CorrectionsPage'
import DemoPage from './pages/DemoPage'
import ExpensePage from './pages/ExpensePage'
import AdvancesPage from './pages/AdvancesPage'
import AdvanceDetailPage from './pages/AdvanceDetailPage'
import AdvanceFormPage from './pages/AdvanceFormPage'
import HomePage from './pages/HomePage'
import LeavesPage from './pages/LeavesPage'
import LoginPage from './pages/LoginPage'
import HrSuppliesPage from './pages/HrSuppliesPage'
import SsoCallbackPage from './pages/SsoCallbackPage'
import ActivitiesPage from './pages/ActivitiesPage'
import AdminPage from './pages/AdminPage'
import MapPage from './pages/MapPage'
import NightHaltPage from './pages/NightHaltPage'
import NotFoundPage from './pages/NotFoundPage'

function RequireAuth() {
  const { isAuthenticated } = useAuth()
  const location = useLocation()

  if (!isAuthenticated) {
    return (
      <Navigate
        to="/login"
        replace
        state={{ from: `${location.pathname}${location.search}` }}
      />
    )
  }

  return <Outlet />
}

function RequireAdmin() {
  const { user } = useAuth()

  if (!isAdminRole(user?.role)) {
    return <Navigate to="/" replace />
  }

  return <Outlet />
}

function RequireVendorAccess() {
  const { user } = useAuth()

  if (!isAdminRole(user?.role) && !isOperationsManagerRole(user?.role)) {
    return <Navigate to="/" replace />
  }

  return <Outlet />
}

function RequireAttendanceReports() {
  const { user } = useAuth()

  if (!canViewAttendanceReports(user?.role, user?.features)) {
    return <Navigate to="/attendance" replace />
  }

  return <Outlet />
}

function RequireNightHalt() {
  const { user } = useAuth()

  if (!canViewNightHalt(user?.role, user?.features)) {
    return <Navigate to="/attendance" replace />
  }

  return <Outlet />
}

function RequireExpenses() {
  const { user } = useAuth()

  if (!canViewExpenses(user?.role, user?.features)) {
    return <Navigate to="/" replace />
  }

  return <Outlet />
}

function RequireActivities() {
  const { user } = useAuth()

  if (!canViewActivities(user?.role, user?.features)) {
    return <Navigate to="/" replace />
  }

  return <Outlet />
}

function RequireDemo() {
  const { user } = useAuth()

  if (!canViewDemo(user?.role, user?.features)) {
    return <Navigate to="/" replace />
  }

  return <Outlet />
}

function RequireAdvances() {
  const { user } = useAuth()

  if (!canViewAdvances(user?.role, user?.features)) {
    return <Navigate to="/" replace />
  }

  return <Outlet />
}

function AuthenticatedShell() {
  return (
    <MetaProvider>
      <AppShell />
    </MetaProvider>
  )
}

export default function App() {
  useEffect(() => {
    // Mouse-wheel scrolling must never edit a focused number/amount field.
    const handleWheel = (event) => {
      const target = event.target
      if (
        target instanceof HTMLInputElement &&
        target.type === 'number' &&
        document.activeElement === target
      ) {
        event.preventDefault()
        target.blur()
      }
    }
    document.addEventListener('wheel', handleWheel, { capture: true, passive: false })
    return () => document.removeEventListener('wheel', handleWheel, { capture: true })
  }, [])

  return (
    <Routes>
      <Route path="login" element={<LoginPage />} />
      <Route path="callback" element={<SsoCallbackPage />} />
      <Route path="auth/callback" element={<SsoCallbackPage />} />

      <Route element={<RequireAuth />}>
        <Route element={<AuthenticatedShell />}>
          <Route index element={<HomePage />} />

          <Route path="attendance" element={<AttendanceLayout />}>
            <Route index element={<AttendancePage />} />
            <Route element={<RequireAttendanceReports />}>
              <Route path="corrections" element={<CorrectionsPage />} />
              <Route path="leaves" element={<LeavesPage />} />
            </Route>
            <Route element={<RequireNightHalt />}>
              <Route path="night-halt" element={<NightHaltPage />} />
            </Route>
          </Route>

          <Route path="hr-supplies" element={<HrSuppliesPage />} />
          <Route element={<RequireExpenses />}>
            <Route path="expense" element={<ExpensePage />} />
          </Route>
          <Route element={<RequireActivities />}>
            <Route path="activities" element={<ActivitiesPage />} />
          </Route>
          <Route element={<RequireDemo />}>
            <Route path="demo" element={<DemoPage />} />
          </Route>
          <Route element={<RequireAdvances />}>
            <Route path="advances" element={<AdvancesPage />} />
            <Route path="advances/new" element={<AdvanceFormPage />} />
            <Route path="advances/:id" element={<AdvanceDetailPage />} />
            <Route path="advances/:id/edit" element={<AdvanceFormPage />} />
          </Route>
          <Route path="map" element={<MapPage />} />
          <Route element={<RequireAdmin />}>
            <Route path="admin" element={<AdminPage />} />
          </Route>
          <Route element={<RequireVendorAccess />}>
            <Route path="admin/vendors" element={<AdminPage />} />
          </Route>

          <Route path="*" element={<NotFoundPage />} />
        </Route>
      </Route>
    </Routes>
  )
}
