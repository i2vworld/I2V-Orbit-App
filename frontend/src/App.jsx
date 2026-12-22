import { useEffect } from 'react'
import { Navigate, Outlet, Route, Routes, useLocation } from 'react-router-dom'
import AppShell from './components/AppShell'
import { canViewAdvances, canViewFieldModules, isAdminRole, isManagerRole } from './auth/roles'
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

function RequireManager() {
  const { user } = useAuth()

  if (!isManagerRole(user?.role)) {
    return <Navigate to="/attendance" replace />
  }

  return <Outlet />
}

function RequireFieldModules() {
  const { user } = useAuth()

  if (!canViewFieldModules(user?.role)) {
    return <Navigate to="/" replace />
  }

  return <Outlet />
}

function RequireAdvances() {
  const { user } = useAuth()

  if (!canViewAdvances(user?.role)) {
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
            <Route element={<RequireManager />}>
              <Route path="corrections" element={<CorrectionsPage />} />
              <Route path="leaves" element={<LeavesPage />} />
              <Route path="night-halt" element={<NightHaltPage />} />
            </Route>
          </Route>

          <Route path="hr-supplies" element={<HrSuppliesPage />} />
          <Route element={<RequireFieldModules />}>
            <Route path="expense" element={<ExpensePage />} />
            <Route path="activities" element={<ActivitiesPage />} />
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

          <Route path="*" element={<NotFoundPage />} />
        </Route>
      </Route>
    </Routes>
  )
}
