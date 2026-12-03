import { useEffect } from 'react'
import { Navigate, Outlet, Route, Routes, useLocation } from 'react-router-dom'
import {
  Package,
  Receipt,
} from 'lucide-react'
import AppShell from './components/AppShell'
import { isAdminRole } from './auth/roles'
import { useAuth } from './context/AuthContext'
import { MetaProvider } from './context/MetaContext'
import AttendanceLayout from './pages/AttendanceLayout'
import AttendancePage from './pages/AttendancePage'
import CorrectionsPage from './pages/CorrectionsPage'
import DemoPage from './pages/DemoPage'
import HomePage from './pages/HomePage'
import LeavesPage from './pages/LeavesPage'
import LoginPage from './pages/LoginPage'
import ModulePlaceholderPage from './pages/ModulePlaceholderPage'
import SsoCallbackPage from './pages/SsoCallbackPage'
import ActivitiesPage from './pages/ActivitiesPage'
import AdminPage from './pages/AdminPage'
import MapPage from './pages/MapPage'
import NightHaltPage from './pages/NightHaltPage'
import NotFoundPage from './pages/NotFoundPage'

function RequireAuth() {
  const { isAuthenticated, user, logout } = useAuth()
  const location = useLocation()
  const allowed = isAuthenticated && isAdminRole(user?.role)

  useEffect(() => {
    if (isAuthenticated && !allowed) {
      logout()
    }
  }, [allowed, isAuthenticated, logout])

  if (!allowed) {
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

function AuthenticatedShell() {
  return (
    <MetaProvider>
      <AppShell />
    </MetaProvider>
  )
}

export default function App() {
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
            <Route path="corrections" element={<CorrectionsPage />} />
            <Route path="leaves" element={<LeavesPage />} />
            <Route path="night-halt" element={<NightHaltPage />} />
          </Route>

          <Route
            path="expense"
            element={
              <ModulePlaceholderPage
                title="Expense"
                eyebrow="Finance"
                description="Field expense claims, approvals and reimbursements will live here."
                icon={Receipt}
              />
            }
          />
          <Route
            path="hr-supplies"
            element={
              <ModulePlaceholderPage
                title="HO Supplies"
                eyebrow="People operations"
                description="Equipment, uniforms and field supplies issued to teams will live here."
                icon={Package}
              />
            }
          />
          <Route path="activities" element={<ActivitiesPage />} />
          <Route path="demo" element={<DemoPage />} />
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
