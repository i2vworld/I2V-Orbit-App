import { Navigate, Outlet, Route, Routes, useLocation } from 'react-router-dom'
import {
  Activity,
  Map,
  Package,
  PlayCircle,
  Receipt,
} from 'lucide-react'
import AppShell from './components/AppShell'
import { useAuth } from './context/AuthContext'
import { MetaProvider } from './context/MetaContext'
import AttendanceLayout from './pages/AttendanceLayout'
import AttendancePage from './pages/AttendancePage'
import CorrectionsPage from './pages/CorrectionsPage'
import HomePage from './pages/HomePage'
import LeavesPage from './pages/LeavesPage'
import LoginPage from './pages/LoginPage'
import ModulePlaceholderPage from './pages/ModulePlaceholderPage'
import AdminPage from './pages/AdminPage'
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
                title="HR Supplies"
                eyebrow="People operations"
                description="Equipment, uniforms and field supplies issued to teams will live here."
                icon={Package}
              />
            }
          />
          <Route
            path="activities"
            element={
              <ModulePlaceholderPage
                title="Activities"
                eyebrow="Field operations"
                description="Planned field activities and visit coverage will live here."
                icon={Activity}
              />
            }
          />
          <Route
            path="demo"
            element={
              <ModulePlaceholderPage
                title="Demo"
                eyebrow="Workspace"
                description="Recorded product walkthroughs and training material will live here."
                icon={PlayCircle}
              />
            }
          />
          <Route
            path="map"
            element={
              <ModulePlaceholderPage
                title="Map"
                eyebrow="Field operations"
                description="A live map of units, territories and employee activity will live here."
                icon={Map}
              />
            }
          />
          <Route path="admin" element={<AdminPage />} />

          <Route path="*" element={<NotFoundPage />} />
        </Route>
      </Route>
    </Routes>
  )
}
