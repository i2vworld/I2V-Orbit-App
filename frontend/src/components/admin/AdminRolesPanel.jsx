import { useMemo, useState } from 'react'
import { LoaderCircle, Pencil, Plus } from 'lucide-react'
import EmptyState from '../EmptyState'
import { formatNumber } from '../../utils/format'

const COLUMNS = [
  { key: 'role', label: 'Role' },
  { key: 'geo', label: 'Highest geo level access', missing: true },
  { key: 'status', label: 'Status' },
]

function matches(value, filter) {
  if (!filter) return true
  return String(value ?? '').toLowerCase().includes(String(filter).toLowerCase())
}

export default function AdminRolesPanel({ rows, loading, onAddRole, onEditRole }) {
  const [columnFilters, setColumnFilters] = useState({})

  const roleStats = useMemo(() => {
    const byRole = new Map()
    rows.forEach((row) => {
      if (!row.role || row.role === '—') return
      const stat = byRole.get(row.role) || { role: row.role, employees: 0, active: 0 }
      stat.employees += 1
      if (row.active) stat.active += 1
      byRole.set(row.role, stat)
    })
    return [...byRole.values()].sort(
      (a, b) => b.employees - a.employees || a.role.localeCompare(b.role),
    )
  }, [rows])

  const viewRows = useMemo(
    () =>
      roleStats.map((stat) => ({
        key: stat.role,
        role: stat.role,
        geo: '—',
        employees: stat.employees,
        status: stat.active > 0 ? 'Active' : 'Inactive',
      })),
    [roleStats],
  )

  const filtered = viewRows.filter((row) =>
    COLUMNS.every((column) => matches(row[column.key], columnFilters[column.key])),
  )

  const activeRoles = viewRows.filter((row) => row.status === 'Active').length
  const totalEmployees = viewRows.reduce((sum, row) => sum + row.employees, 0)

  if (loading) {
    return (
      <div className="admin-panel">
        <div className="all-emp-loading" aria-label="Loading roles">
          <LoaderCircle size={20} className="is-spinning" />
          <span>Reading roles from the leave register…</span>
        </div>
      </div>
    )
  }

  if (viewRows.length === 0) {
    return (
      <div className="admin-panel">
        <EmptyState
          icon={Pencil}
          title="No roles found"
          description="Roles are read from the leave register; no leave records means no roles yet."
        />
      </div>
    )
  }

  return (
    <section className="admin-panel" aria-label="Roles">
      <div className="admin-panel-head">
        <div className="admin-users-title">
          <h2>Roles</h2>
          <span>
            {formatNumber(viewRows.length)} Roles · {formatNumber(totalEmployees)} employees
          </span>
        </div>

        <button type="button" className="admin-add-button is-square" onClick={onAddRole} aria-label="Add role">
          <Plus size={18} aria-hidden="true" />
        </button>
      </div>

      <div className="table-wrap">
        <table className="records-table all-emp-table admin-roles-table">
          <thead>
            <tr>
              {COLUMNS.map((column) => (
                <th key={column.key} title={column.missing ? 'Not present in this database export' : undefined}>
                  <div className="all-emp-col-head">
                    <span>{column.label}</span>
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
                  </div>
                </th>
              ))}
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            {filtered.map((row) => (
              <tr key={row.key}>
                <td>
                  <strong className="all-emp-name">{row.role}</strong>
                </td>
                <td>{row.geo}</td>
                <td>
                  <span className={`admin-status-dot ${row.status === 'Active' ? 'is-on' : 'is-off'}`} />
                  <span className="admin-status-text">{row.status}</span>
                </td>
                <td>
                  <button
                    type="button"
                    className="icon-button"
                    onClick={() => onEditRole(row.role)}
                    aria-label={`Edit role ${row.role}`}
                    title="Edit role"
                  >
                    <Pencil size={14} />
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="admin-table-footer">
        <span>
          <strong>{formatNumber(filtered.length)}</strong> roles shown
        </span>
        <span className="is-active-count">{formatNumber(activeRoles)} active</span>
        <span aria-hidden="true">·</span>
        <span className="is-inactive-count">
          {formatNumber(viewRows.length - activeRoles)} inactive
        </span>
      </div>
    </section>
  )
}
