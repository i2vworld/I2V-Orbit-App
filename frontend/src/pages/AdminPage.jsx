import { useMemo, useState } from 'react'
import { Layers3, List, Package, Settings, ShieldCheck, Users as UsersIcon } from 'lucide-react'
import EmptyState from '../components/EmptyState'
import ErrorState from '../components/ErrorState'
import AdminDirectoryPanel from '../components/admin/AdminDirectoryPanel'
import AdminGeoPanel from '../components/admin/AdminGeoPanel'
import AdminRolesPanel from '../components/admin/AdminRolesPanel'
import AdminUsersPanel from '../components/admin/AdminUsersPanel'
import RoleFormModal from '../components/admin/RoleFormModal'
import UserFormModal from '../components/admin/UserFormModal'
import { attendanceApi } from '../api/client'
import { useMeta } from '../context/MetaContext'
import { useApiQuery } from '../hooks/useApiQuery'
import useLeaveRoles from '../hooks/useLeaveRoles'
import { addIsoDays } from '../utils/format'
import '../styles-admin.css'

const TOP_TABS = [
  { key: 'management', label: 'User management' },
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

const EMPTY_SECTIONS = {
  modules: {
    icon: Layers3,
    title: 'No module registry in this database',
    description:
      'Modules are part of the application build, not the AttendanceManagementDB export.',
  },
  features: {
    icon: Settings,
    title: 'No feature flags in this database',
    description:
      'Feature configuration is part of the application build, not the AttendanceManagementDB export.',
  },
  roleFeatures: {
    icon: List,
    title: 'No role-feature mapping in this database',
    description:
      'The source export stores attendance, correction tickets and leaves only.',
  },
  products: {
    icon: Package,
    title: 'No product data in this database',
    description: 'Products are not part of the AttendanceManagementDB export.',
  },
  lookups: {
    icon: List,
    title: 'No lookup tables in this database',
    description: 'Lookups are not part of the AttendanceManagementDB export.',
  },
}

export default function AdminPage() {
  const {
    meta,
    error: metaError,
    reload: reloadMeta,
  } = useMeta()

  const [topTab, setTopTab] = useState('management')
  const [section, setSection] = useState('users')
  const [userModal, setUserModal] = useState(null)
  const [roleModal, setRoleModal] = useState(null)

  const needsUsers = topTab === 'management' || topTab === 'directory'
  const usersQuery = useApiQuery(
    (signal) => attendanceApi.users(signal),
    [],
    { enabled: needsUsers },
  )
  const { roles } = useLeaveRoles(needsUsers)

  const latestDate = meta?.latestDate || ''
  const activeCutoff = useMemo(
    () => (latestDate ? addIsoDays(latestDate, -30) : ''),
    [latestDate],
  )

  const rows = useMemo(
    () =>
      (usersQuery.data || []).map((user) => {
        const key = String(user.userId || '').trim()
        return {
          ...user,
          key,
          name: user.employeeName || key,
          role: roles.get(key.toLowerCase()) || '—',
          lastName: '—',
          mobile: '—',
          version: '—',
          doj: '—',
          resign: '—',
          greythr: '—',
          active: Boolean(user.lastDate && activeCutoff && user.lastDate >= activeCutoff),
        }
      }),
    [usersQuery.data, roles, activeCutoff],
  )

  const roleNames = useMemo(
    () => [...new Set(rows.map((row) => row.role).filter((role) => role && role !== '—'))]
      .sort((a, b) => a.localeCompare(b)),
    [rows],
  )

  if (metaError && !meta) {
    return (
      <div className="attendance-state-card">
        <ErrorState
          error={metaError}
          onRetry={reloadMeta}
          title="Unable to connect to the attendance database"
        />
      </div>
    )
  }

  const renderEmpty = (key) => {
    const config = EMPTY_SECTIONS[key]
    const Icon = config.icon
    return (
      <div className="admin-empty">
        <EmptyState icon={Icon} title={config.title} description={config.description} />
      </div>
    )
  }

  return (
    <div className="admin-page">
      <nav className="sub-tabs admin-tabs" aria-label="Admin sections">
        {TOP_TABS.map((tab) => (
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

      {topTab === 'management' ? (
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
              usersQuery.error ? (
                <ErrorState
                  error={usersQuery.error}
                  onRetry={usersQuery.reload}
                  title="Unable to load the employee directory"
                />
              ) : (
                <AdminUsersPanel
                  rows={rows}
                  roleNames={roleNames}
                  loading={usersQuery.loading && rows.length === 0}
                  latestDate={latestDate}
                  onAddUser={() => setUserModal({ mode: 'add', row: null })}
                  onEditUser={(row) => setUserModal({ mode: 'edit', row })}
                />
              )
            ) : section === 'roles' ? (
              <AdminRolesPanel
                rows={rows}
                loading={usersQuery.loading && rows.length === 0}
                onAddRole={() => setRoleModal({ mode: 'add', roleName: '' })}
                onEditRole={(roleName) => setRoleModal({ mode: 'edit', roleName })}
              />
            ) : (
              renderEmpty(section)
            )}
          </div>
        </div>
      ) : null}

      {topTab === 'directory' ? (
        usersQuery.error ? (
          <ErrorState
            error={usersQuery.error}
            onRetry={usersQuery.reload}
            title="Unable to load the employee directory"
          />
        ) : (
          <AdminDirectoryPanel rows={rows} loading={usersQuery.loading && rows.length === 0} />
        )
      ) : null}

      {topTab === 'geo' ? <AdminGeoPanel latestDate={latestDate} /> : null}

      {topTab === 'products' ? renderEmpty('products') : null}
      {topTab === 'lookups' ? renderEmpty('lookups') : null}

      {userModal ? (
        <UserFormModal
          mode={userModal.mode}
          row={userModal.row}
          roles={roleNames}
          onClose={() => setUserModal(null)}
        />
      ) : null}

      {roleModal ? (
        <RoleFormModal
          mode={roleModal.mode}
          roleName={roleModal.roleName}
          onClose={() => setRoleModal(null)}
        />
      ) : null}
    </div>
  )
}
