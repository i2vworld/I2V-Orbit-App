import { useMemo, useState } from 'react'
import { NavLink } from 'react-router-dom'
import {
  Activity,
  Fingerprint,
  Home,
  List,
  Map,
  Package,
  PlayCircle,
  Receipt,
  Settings,
  ShieldCheck,
  Users as UsersIcon,
} from 'lucide-react'
import { useAuth } from '../context/AuthContext'
import { adminApi } from '../api/client'
import { useApiQuery } from '../hooks/useApiQuery'
import ErrorState from '../components/ErrorState'
import AdminDirectoryPanel from '../components/admin/AdminDirectoryPanel'
import AdminGeoPanel from '../components/admin/AdminGeoPanel'
import AdminLookupsPanel from '../components/admin/AdminLookupsPanel'
import AdminModulesPanel from '../components/admin/AdminModulesPanel'
import AdminProductsPanel from '../components/admin/AdminProductsPanel'
import AdminRolesPanel from '../components/admin/AdminRolesPanel'
import AdminUsersPanel from '../components/admin/AdminUsersPanel'
import PasswordFormModal from '../components/admin/PasswordFormModal'
import RoleFormModal from '../components/admin/RoleFormModal'
import UserFormModal from '../components/admin/UserFormModal'
import FeatureManagementPanel from '../components/admin-dashboard/FeatureManagementPanel'
import RolePermissionsPanel from '../components/admin-dashboard/RolePermissionsPanel'
import '../styles-admin.css'
import '../styles-admin-dashboard.css'

const TOP_NAV = [
  { label: 'Home', to: '/', icon: Home, end: true },
  { label: 'Attend.', to: '/attendance', icon: Fingerprint },
  { label: 'Expense', to: '/expense', icon: Receipt },
  { label: 'HO Supplies', to: '/hr-supplies', icon: Package },
  { label: 'Activities', to: '/activities', icon: Activity },
  { label: 'Demo', to: '/demo', icon: PlayCircle },
  { label: 'Maps', to: '/map', icon: Map },
  { label: 'Admin', to: '/admin', icon: Settings, end: true },
]

const SUB_TABS = [
  { key: 'management', label: 'User management' },
  { key: 'directory', label: 'User directory' },
  { key: 'products', label: 'Products' },
  { key: 'geo', label: 'Geo' },
  { key: 'lookups', label: 'Lookups' },
]

const SECTIONS = [
  { key: 'users', label: 'Users' },
  { key: 'roles', label: 'Roles' },
  { key: 'modules', label: 'Modules' },
  { key: 'features', label: 'Features' },
  { key: 'roleFeatures', label: 'Role features' },
]

export default function AdminDashboardPage() {
  const { user } = useAuth()
  const [topTab, setTopTab] = useState('management')
  const [section, setSection] = useState('users')
  const [userModal, setUserModal] = useState(null)
  const [roleModal, setRoleModal] = useState(null)
  const [passwordModal, setPasswordModal] = useState(null)

  const needsUsers = topTab === 'management' || topTab === 'directory'
  const adminUsersQuery = useApiQuery(
    (signal) => adminApi.users(signal),
    [],
    { enabled: needsUsers },
  )
  const rolesQuery = useApiQuery((signal) => adminApi.roles(signal), [], {
    enabled: topTab === 'management',
  })
  const unitsQuery = useApiQuery((signal) => adminApi.geo('units', signal), [], {
    enabled: Boolean(userModal),
  })
  const squadsQuery = useApiQuery((signal) => adminApi.geo('squads', signal), [], {
    enabled: Boolean(userModal),
  })
  const territoriesQuery = useApiQuery(
    (signal) => adminApi.geo('territories', signal),
    [],
    { enabled: Boolean(userModal) },
  )
  const fotsQuery = useApiQuery((signal) => adminApi.geo('fots', signal), [], {
    enabled: Boolean(userModal),
  })

  const rows = useMemo(
    () =>
      (adminUsersQuery.data || []).map((item) => ({
        key: item.id,
        userId: item.userName || '-',
        name: item.firstName || item.userName || '-',
        lastName: item.lastName || '-',
        mobile: item.mobile || '-',
        role: item.role || '-',
        version: item.version || '-',
        doj: item.doj || '-',
        resign: item.resignDate || '-',
        greythr: item.greytHR || '-',
        active: Boolean(item.active),
        unitName: item.unitName || '',
        squadName: item.squadName || '',
        territoryName: item.territoryName || '',
        fotName: item.fotName || '',
        password: item.password || '',
        lastDate: null,
      })),
    [adminUsersQuery.data],
  )

  const roleNames = useMemo(
    () =>
      [...new Set(rows.map((row) => row.role).filter((role) => role && role !== '-'))].sort(
        (a, b) => a.localeCompare(b),
      ),
    [rows],
  )

  const geoOptions = {
    units: unitsQuery.data || [],
    squads: squadsQuery.data || [],
    territories: territoriesQuery.data || [],
    fots: fotsQuery.data || [],
  }

  const displayName = user?.displayName || user?.username || 'Admin'
  const avatarText = displayName.trim().charAt(0).toUpperCase() || 'A'
  const roleLabel = user?.role || 'Admin'

  const renderManagementContent = () => {
    if (section === 'users') {
      if (adminUsersQuery.error) {
        return (
          <ErrorState
            error={adminUsersQuery.error}
            onRetry={adminUsersQuery.reload}
            title="Unable to load the employee directory"
          />
        )
      }
      return (
        <AdminUsersPanel
          rows={rows}
          roleNames={roleNames}
          loading={adminUsersQuery.loading && rows.length === 0}
          latestDate=""
          onAddUser={() => setUserModal({ mode: 'add', row: null })}
          onEditUser={(row) => setUserModal({ mode: 'edit', row })}
          onResetPassword={(row) => setPasswordModal(row)}
        />
      )
    }
    if (section === 'roles') {
      if (rolesQuery.error) {
        return (
          <ErrorState
            error={rolesQuery.error}
            onRetry={rolesQuery.reload}
            title="Unable to load roles"
          />
        )
      }
      return (
        <AdminRolesPanel
          roles={rolesQuery.data || []}
          loading={rolesQuery.loading && !rolesQuery.data}
          onAddRole={() =>
            setRoleModal({
              mode: 'add',
              role: { name: '', geoLevel: '', active: true },
            })
          }
          onEditRole={(role) => setRoleModal({ mode: 'edit', role })}
        />
      )
    }
    if (section === 'modules') return <AdminModulesPanel />
    if (section === 'features') return <FeatureManagementPanel />
    return (
      <RolePermissionsPanel
        roles={rolesQuery.data || []}
        rolesLoading={rolesQuery.loading && !rolesQuery.data}
        rolesError={rolesQuery.error}
      />
    )
  }

  const renderSubPage = () => {
    if (topTab === 'directory') {
      if (adminUsersQuery.error) {
        return (
          <ErrorState
            error={adminUsersQuery.error}
            onRetry={adminUsersQuery.reload}
            title="Unable to load the employee directory"
          />
        )
      }
      return (
        <AdminDirectoryPanel
          rows={rows}
          loading={adminUsersQuery.loading && rows.length === 0}
        />
      )
    }
    if (topTab === 'products') return <AdminProductsPanel />
    if (topTab === 'geo') return <AdminGeoPanel />
    if (topTab === 'lookups') return <AdminLookupsPanel />
    return null
  }

  return (
    <div className="ga-shell">
      <header className="ga-topnav">
        <NavLink to="/admin" className="ga-logo" aria-label="GroundOps Admin">
          <img src="/i2v-logo-red-black.png" alt="i2v" />
        </NavLink>

        <nav className="ga-primary-nav" aria-label="GroundOps primary navigation">
          {TOP_NAV.map((item) => {
            const Icon = item.icon
            return (
              <NavLink
                key={item.to}
                to={item.to}
                end={item.end}
                className={({ isActive }) =>
                  `ga-nav-item ${isActive ? 'is-active' : ''}`
                }
              >
                <Icon size={19} strokeWidth={1.8} aria-hidden="true" />
                <span>{item.label}</span>
              </NavLink>
            )
          })}
        </nav>

        <div className="ga-profile" aria-label="Signed-in administrator">
          <span className="ga-avatar" aria-hidden="true">
            {avatarText}
          </span>
          <span className="ga-profile-copy">
            <strong>{displayName}</strong>
            <span>{roleLabel}</span>
          </span>
          <span className="ga-profile-caret" aria-hidden="true">
            ▾
          </span>
        </div>
      </header>

      <nav className="ga-subnav" aria-label="Admin sections">
        {SUB_TABS.map((tab) => (
          <button
            key={tab.key}
            type="button"
            className={`ga-subnav-item ${topTab === tab.key ? 'is-active' : ''}`}
            onClick={() => setTopTab(tab.key)}
            aria-pressed={topTab === tab.key}
          >
            {tab.label}
          </button>
        ))}
      </nav>

      <div className={`ga-dashboard-body ${topTab === 'management' ? '' : 'is-subpage'}`}>
        {topTab === 'management' ? (
          <aside className="ga-admin-sidebar" aria-label="Admin management sections">
            {SECTIONS.map((item) => {
              const Icon =
                item.key === 'users'
                  ? UsersIcon
                  : item.key === 'roles'
                    ? ShieldCheck
                    : item.key === 'modules'
                      ? List
                      : item.key === 'features'
                        ? Settings
                        : List
              return (
                <button
                  key={item.key}
                  type="button"
                  className={`ga-sidebar-item ${
                    section === item.key ? 'is-active' : ''
                  }`}
                  onClick={() => setSection(item.key)}
                  aria-pressed={section === item.key}
                >
                  <Icon size={15} aria-hidden="true" />
                  <span>{item.label}</span>
                </button>
              )
            })}
          </aside>
        ) : null}

        <main className={`ga-admin-content ${topTab === 'management' ? '' : 'is-subpage'}`}>
          {topTab === 'management' ? renderManagementContent() : renderSubPage()}
        </main>
      </div>

      {userModal ? (
        <UserFormModal
          mode={userModal.mode}
          row={userModal.row}
          roles={roleNames}
          geoOptions={geoOptions}
          onClose={() => setUserModal(null)}
          onSaved={() => {
            adminUsersQuery.reload()
            setUserModal(null)
          }}
        />
      ) : null}

      {roleModal ? (
        <RoleFormModal
          mode={roleModal.mode}
          role={roleModal.role}
          onClose={() => setRoleModal(null)}
          onSaved={() => {
            adminUsersQuery.reload()
            rolesQuery.reload()
            setRoleModal(null)
          }}
        />
      ) : null}

      {passwordModal ? (
        <PasswordFormModal
          row={passwordModal}
          onClose={() => setPasswordModal(null)}
          onSaved={() => {
            adminUsersQuery.reload()
            setPasswordModal(null)
          }}
        />
      ) : null}
    </div>
  )
}
