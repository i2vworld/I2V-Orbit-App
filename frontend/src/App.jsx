import { Navigate, Outlet, Route, Routes, useLocation } from 'react-router-dom'
import {
  Package,
} from 'lucide-react'
import AppShell from './components/AppShell'
import { canViewFieldModules, isAdminRole, isManagerRole } from './auth/roles'
import { useAuth } from './context/AuthContext'
import { MetaProvider } from './context/MetaContext'
import AttendanceLayout from './pages/AttendanceLayout'
import AttendancePage from './pages/AttendancePage'
import CorrectionsPage from './pages/CorrectionsPage'
import DemoPage from './pages/DemoPage'
import ExpensePage from './pages/ExpensePage'
import HomePage from './pages/HomePage'
import LeavesPage from './pages/LeavesPage'
import LoginPage from './pages/LoginPage'
import ModulePlaceholderPage from './pages/ModulePlaceholderPage'
import SsoCallbackPage from './pages/SsoCallbackPage'
import ActivitiesPage from './pages/ActivitiesPage'
import AdminDashboardPage from './pages/AdminDashboardPage'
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
        <Route element={<RequireAdmin />}>
          <Route path="admin" element={<AdminDashboardPage />} />
          <Route path="admin/*" element={<AdminDashboardPage />} />
        </Route>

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
          <Route element={<RequireFieldModules />}>
            <Route path="expense" element={<ExpensePage />} />
            <Route path="activities" element={<ActivitiesPage />} />
            <Route path="demo" element={<DemoPage />} />
          </Route>
          <Route path="map" element={<MapPage />} />

          <Route path="*" element={<NotFoundPage />} />
        </Route>
      </Route>
    </Routes>
  )
}
