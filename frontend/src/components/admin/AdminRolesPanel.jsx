import { useMemo, useState } from 'react'
import { LoaderCircle, Pencil, Plus } from 'lucide-react'
import EmptyState from '../EmptyState'
import { formatNumber } from '../../utils/format'

const COLUMNS = [
  { key: 'name', label: 'Role' },
  { key: 'geoLevel', label: 'Highest geo level access' },
  { key: 'statusLabel', label: 'Status' },
]

function matches(value, filter) {
  if (!filter) return true
  return String(value ?? '').toLowerCase().includes(String(filter).toLowerCase())
}

export default function AdminRolesPanel({ roles = [], loading, onAddRole, onEditRole }) {
  const [columnFilters, setColumnFilters] = useState({})

  const filtered = useMemo(
    () =>
      roles.filter((role) => {
        const row = {
          ...role,
          statusLabel: role.active ? 'Active' : 'Inactive',
        }
        return COLUMNS.every((column) =>
          matches(row[column.key], columnFilters[column.key]),
        )
      }),
    [roles, columnFilters],
  )

  const activeRoles = roles.filter((role) => role.active).length
  const totalEmployees = roles.reduce((sum, role) => sum + (role.employeeCount || 0), 0)

  if (loading) {
    return (
      <div className="admin-panel">
        <div className="all-emp-loading" aria-label="Loading roles">
          <LoaderCircle size={20} className="is-spinning" />
          <span>Reading roles from the role registry…</span>
        </div>
      </div>
    )
  }

  if (roles.length === 0) {
    return (
      <div className="admin-panel">
        <EmptyState
          icon={Pencil}
          title="No roles found"
          description="The source database does not contain any roles."
        />
      </div>
    )
  }

  return (
    <section className="admin-panel admin-roles-panel" aria-label="Roles">
      <div className="admin-panel-head">
        <div className="admin-users-title">
          <h2>Roles</h2>
          <span>
            {formatNumber(roles.length)} Roles · {formatNumber(totalEmployees)} employees
          </span>
        </div>

        <button
          type="button"
          className="admin-add-button is-square"
          onClick={onAddRole}
          aria-label="Add role"
        >
          <Plus size={18} aria-hidden="true" />
        </button>
      </div>

      <div className="admin-roles-table-wrap">
        <table className="admin-roles-compact-table">
          <thead>
            <tr>
              {COLUMNS.map((column) => (
                <th key={column.key}>{column.label}</th>
              ))}
              <th className="is-actions">Actions</th>
            </tr>
            <tr className="admin-roles-search-row">
              {COLUMNS.map((column) => (
                <th key={column.key}>
                  <input
                    type="search"
                    placeholder="Search"
                    value={columnFilters[column.key] || ''}
                    onChange={(event) =>
                      setColumnFilters((current) => ({
                        ...current,
                        [column.key]: event.target.value,
                      }))
                    }
                    aria-label={`Filter ${column.label}`}
                  />
                </th>
              ))}
              <th className="is-actions" />
            </tr>
          </thead>
          <tbody>
            {filtered.map((role) => (
              <tr key={role.id}>
                <td><strong className="admin-role-name">{role.name || '—'}</strong></td>
                <td>{role.geoLevel || '—'}</td>
                <td>
                  <span
                    className={`admin-status-dot ${role.active ? 'is-on' : 'is-off'}`}
                    aria-hidden="true"
                  />
                  <span className="admin-status-text">
                    {role.active ? 'Active' : 'Inactive'}
                  </span>
                </td>
                <td className="is-actions">
                  <button
                    type="button"
                    className="icon-button"
                    onClick={() => onEditRole(role)}
                    aria-label={`Edit role ${role.name}`}
                    title="Edit role"
                  >
                    <Pencil size={14} />
                  </button>
                </td>
              </tr>
            ))}
            {filtered.length === 0 ? (
              <tr>
                <td colSpan={4} className="admin-roles-empty">No roles match those filters.</td>
              </tr>
            ) : null}
          </tbody>
        </table>
      </div>

      <div className="admin-table-footer">
        <span><strong>{formatNumber(filtered.length)}</strong> roles shown</span>
        <span className="is-active-count">{formatNumber(activeRoles)} active</span>
        <span aria-hidden="true">·</span>
        <span className="is-inactive-count">
          {formatNumber(roles.length - activeRoles)} inactive
        </span>
      </div>
    </section>
  )
}
