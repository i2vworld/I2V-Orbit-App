import { useEffect, useMemo, useState } from 'react'
import { useLocation, useSearchParams } from 'react-router-dom'
import { Layers3, List, Settings, ShieldCheck, Users as UsersIcon } from 'lucide-react'
import ErrorState from '../components/ErrorState'
import AdminDirectoryPanel from '../components/admin/AdminDirectoryPanel'
import AdminFeaturesPanel from '../components/admin/AdminFeaturesPanel'
import AdminGeoPanel from '../components/admin/AdminGeoPanel'
import AdminLookupsPanel from '../components/admin/AdminLookupsPanel'
import AdminModulesPanel from '../components/admin/AdminModulesPanel'
import AdminProductsPanel from '../components/admin/AdminProductsPanel'
import AdminRoleFeaturesPanel from '../components/admin/AdminRoleFeaturesPanel'
import AdminRolesPanel from '../components/admin/AdminRolesPanel'
import AdminUsersPanel from '../components/admin/AdminUsersPanel'
import AdminVendorsPanel from '../components/admin/AdminVendorsPanel'
import PasswordFormModal from '../components/admin/PasswordFormModal'
import RoleFormModal from '../components/admin/RoleFormModal'
import UserFormModal from '../components/admin/UserFormModal'
import { adminApi } from '../api/client'
import { isAdminRole, isOperationsManagerRole } from '../auth/roles'
import { useAuth } from '../context/AuthContext'
import { useApiQuery } from '../hooks/useApiQuery'
import '../styles-admin.css'

const TOP_TABS = [
  { key: 'management', label: 'User management' },
  { key: 'vendors', label: 'Vendors' },
  { key: 'directory', label: 'User directory' },
  { key: 'products', label: 'Products' },
  { key: 'geo', label: 'Geo' },
  { key: 'lookups', label: 'Lookups' },
]

const SECTIONS = [
  { key: 'users', label: 'Users', icon: UsersIcon },
  { key: 'roles', label: 'Roles', icon: ShieldCheck },
  { key: 'modules', label: 'Modules', icon: Layers3 },
  { key: 'features', label: 'Features', icon: Settings },
  { key: 'roleFeatures', label: 'Role features', icon: List },
]

export default function AdminPage() {
  const { user } = useAuth()
  const vendorOnly =
    isOperationsManagerRole(user?.role) && !isAdminRole(user?.role)
  const visibleTabs = vendorOnly
    ? TOP_TABS.filter((tab) => tab.key === 'vendors')
    : TOP_TABS
  const [searchParams] = useSearchParams()
  const location = useLocation()
  const requestedTopTab = searchParams.get('tab')
  const requestedSection = searchParams.get('section')
  const requestedVendorsRoute = /^\/admin\/vendors\/?$/.test(location.pathname)
  const [topTab, setTopTab] = useState(() =>
    vendorOnly || requestedVendorsRoute
      ? 'vendors'
      : TOP_TABS.some((tab) => tab.key === requestedTopTab)
        ? requestedTopTab
        : 'management',
  )
  const [section, setSection] = useState(() =>
    SECTIONS.some((item) => item.key === requestedSection) ? requestedSection : 'users',
  )
  const [userModal, setUserModal] = useState(null)

  useEffect(() => {
    if (vendorOnly) {
      setTopTab('vendors')
      return
    }
    if (requestedVendorsRoute) {
      setTopTab('vendors')
    } else if (TOP_TABS.some((tab) => tab.key === requestedTopTab)) {
      setTopTab(requestedTopTab)
    }
    if (SECTIONS.some((item) => item.key === requestedSection)) setSection(requestedSection)
  }, [requestedTopTab, requestedSection, requestedVendorsRoute, location.key, vendorOnly])
  const [roleModal, setRoleModal] = useState(null)
  const [passwordModal, setPasswordModal] = useState(null)

  const needsUsers =
    !vendorOnly && (topTab === 'management' || topTab === 'directory')
  const adminUsersQuery = useApiQuery(
    (signal) => adminApi.users(signal),
    [],
    { enabled: needsUsers },
  )
  const rolesQuery = useApiQuery((signal) => adminApi.roles(signal), [], {
    enabled: !vendorOnly && topTab === 'management',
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
  const geoOptions = {
    units: unitsQuery.data || [],
    squads: squadsQuery.data || [],
    territories: territoriesQuery.data || [],
    fots: fotsQuery.data || [],
  }

  const latestDate = ''

  const rows = useMemo(() => {
    return (adminUsersQuery.data || []).map((user) => ({
      key: user.id,
      userId: user.userName || '—',
      name: user.firstName || user.userName || '—',
      lastName: user.lastName || '—',
      mobile: user.mobile || '—',
      role: user.role || '—',
      version: user.version || '—',
      doj: user.doj || '—',
      resign: user.resignDate || '—',
      greythr: user.greytHR || '—',
      active: Boolean(user.active),
      unitName: user.unitName || '',
      squadName: user.squadName || '',
      territoryName: user.territoryName || '',
      fotName: user.fotName || '',
      password: user.password || '',
      lastDate: null,
    }))
  }, [adminUsersQuery.data])

  const roleNames = useMemo(() => {
    const names = new Set(
      (rolesQuery.data || [])
        .filter((role) => role.active !== false)
        .map((role) => String(role.name || '').trim())
        .filter(Boolean),
    )
    rows.forEach((row) => {
      if (row.role && row.role !== '—') names.add(row.role)
    })
    return [...names].sort((a, b) => a.localeCompare(b))
  }, [rolesQuery.data, rows])

  const renderEmpty = () => null

  return (
    <div className="admin-page">
      <nav className="sub-tabs admin-tabs" aria-label="Admin sections">
        {visibleTabs.map((tab) => (
          <button
            key={tab.key}
            type="button"
            className={`sub-tab ${topTab === tab.key ? 'is-active' : ''}`}
            aria-pressed={topTab === tab.key}
            onClick={() => setTopTab(tab.key)}
          >
            {tab.label}
          </button>
        ))}
      </nav>

      {!vendorOnly && topTab === 'management' ? (
        <div className="admin-layout">
          <nav className="admin-sections" aria-label="Admin sub-sections">
            {SECTIONS.map((item) => {
              const Icon = item.icon
              return (
                <button
                  key={item.key}
                  type="button"
                  className={`admin-section ${section === item.key ? 'is-active' : ''}`}
                  aria-pressed={section === item.key}
                  onClick={() => setSection(item.key)}
                >
                  <Icon size={15} aria-hidden="true" />
                  {item.label}
                </button>
              )
            })}
          </nav>

          <div className="admin-content">
            {section === 'users' ? (
              adminUsersQuery.error ? (
                <ErrorState
                  error={adminUsersQuery.error}
                  onRetry={adminUsersQuery.reload}
                  title="Unable to load the employee directory"
                />
              ) : (
                <AdminUsersPanel
                  rows={rows}
                  roleNames={roleNames}
                  loading={adminUsersQuery.loading && rows.length === 0}
                  latestDate={latestDate}
                  onAddUser={() => setUserModal({ mode: 'add', row: null })}
                  onEditUser={(row) => setUserModal({ mode: 'edit', row })}
                  onResetPassword={(row) => setPasswordModal(row)}
                />
              )
            ) : section === 'roles' ? (
              rolesQuery.error ? (
                <ErrorState
                  error={rolesQuery.error}
                  onRetry={rolesQuery.reload}
                  title="Unable to load roles"
                />
              ) : (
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
            ) : section === 'modules' ? (
              <AdminModulesPanel />
            ) : section === 'features' ? (
              <AdminFeaturesPanel />
            ) : section === 'roleFeatures' ? (
              <AdminRoleFeaturesPanel />
            ) : (
              renderEmpty(section)
            )}
          </div>
        </div>
      ) : null}

      {!vendorOnly && topTab === 'directory' ? (
        adminUsersQuery.error ? (
          <ErrorState
            error={adminUsersQuery.error}
            onRetry={adminUsersQuery.reload}
            title="Unable to load the employee directory"
          />
        ) : (
          <AdminDirectoryPanel rows={rows} loading={adminUsersQuery.loading && rows.length === 0} />
        )
      ) : null}

      {topTab === 'vendors' ? <AdminVendorsPanel /> : null}

      {!vendorOnly && topTab === 'geo' ? <AdminGeoPanel /> : null}

      {!vendorOnly && topTab === 'products' ? <AdminProductsPanel /> : null}
      {!vendorOnly && topTab === 'lookups' ? <AdminLookupsPanel /> : null}

      {!vendorOnly && userModal ? (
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

      {!vendorOnly && roleModal ? (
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

      {!vendorOnly && passwordModal ? (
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
