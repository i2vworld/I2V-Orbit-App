import { useEffect, useMemo, useState } from 'react'
import { createPortal } from 'react-dom'
import { Users, X } from 'lucide-react'
import EmptyState from './EmptyState'
import ErrorState from './ErrorState'
import useLeaveRoles from '../hooks/useLeaveRoles'
import { formatNumber } from '../utils/format'

function isPresentCategory(category) {
  return category === 'present' || category === 'half_day' || category === 'in_progress'
}

function groupEmployees(records, roles) {
  const byId = new Map()
  records.forEach((record) => {
    const key = String(record.employeeId || record.id || '').trim()
    if (!key) return
    const existing = byId.get(key)
    if (existing) {
      if (isPresentCategory(record.statusCategory)) existing.present = true
      return
    }
    byId.set(key, {
      id: key,
      name: record.employeeName || key,
      unit: record.unitName || '—',
      squad: record.squadName || '—',
      role: roles.get(key.toLowerCase()) || '—',
      present: isPresentCategory(record.statusCategory),
      absent: record.statusCategory === 'absent',
    })
  })
  return [...byId.values()]
}

export default function OtherEmployeesModal({ rows, loading, error, onRetry, onClose }) {
  const { roles } = useLeaveRoles(true)
  const [statusFilter, setStatusFilter] = useState('all')
  const [roleFilter, setRoleFilter] = useState('')

  useEffect(() => {
    const onKeyDown = (event) => {
      if (event.key === 'Escape') onClose()
    }
    window.addEventListener('keydown', onKeyDown)
    const previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      window.removeEventListener('keydown', onKeyDown)
      document.body.style.overflow = previousOverflow
    }
  }, [onClose])

  const employees = useMemo(() => groupEmployees(rows || [], roles), [rows, roles])

  const presentCount = employees.filter((employee) => employee.present).length
  const roleOptions = useMemo(
    () =>
      [...new Set(employees.map((employee) => employee.role).filter((role) => role && role !== '—'))]
        .sort((a, b) => a.localeCompare(b)),
    [employees],
  )

  const filtered = employees.filter((employee) => {
    if (statusFilter === 'present' && !employee.present) return false
    if (statusFilter === 'absent' && !(employee.absent && !employee.present)) return false
    if (roleFilter === '__none__' && employee.role !== '—') return false
    if (roleFilter && roleFilter !== '__none__' && employee.role !== roleFilter) return false
    return true
  })

  const shownPresent = filtered.filter((employee) => employee.present).length

  return createPortal(
    <div
      className="modal-backdrop other-employees-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose()
      }}
    >
      <section
        className="record-modal other-employees-modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="other-employees-title"
      >
        <header className="other-employees-header">
          <div>
            <h2 id="other-employees-title">
              Other employees · {formatNumber(presentCount)}/
              {formatNumber(employees.length)} present
            </h2>
            <p>
              Employees with no Unit/Squad row, so they do not appear in the squad table
              above. Roles come from the leave register and are unknown for most employees
              in this database.
            </p>
          </div>
          <button
            type="button"
            className="icon-button"
            onClick={onClose}
            aria-label="Close other employees"
          >
            <X size={17} />
          </button>
        </header>

        <div className="other-employees-controls">
          <label className="other-employees-role">
            <span>Role</span>
            <select value={roleFilter} onChange={(event) => setRoleFilter(event.target.value)}>
              <option value="">
                All roles ({formatNumber(presentCount)}/{formatNumber(employees.length)}{' '}
                present)
              </option>
              {roleOptions.map((role) => (
                <option key={role} value={role}>
                  {role}
                </option>
              ))}
              <option value="__none__">No role recorded</option>
            </select>
          </label>

          <div className="other-employees-status" role="group" aria-label="Attendance filter">
            {[
              { key: 'all', label: 'All' },
              { key: 'present', label: 'Present' },
              { key: 'absent', label: 'Absent' },
            ].map((option) => (
              <button
                key={option.key}
                type="button"
                className={statusFilter === option.key ? 'is-active' : ''}
                aria-pressed={statusFilter === option.key}
                onClick={() => setStatusFilter(option.key)}
              >
                {option.label}
              </button>
            ))}
          </div>

          <span className="other-employees-count">
            {formatNumber(filtered.length)} shown · {formatNumber(shownPresent)} present
          </span>
        </div>

        <div className="other-employees-table-wrap">
          {error ? (
            <ErrorState error={error} onRetry={onRetry} title="Unable to load these employees" />
          ) : loading && employees.length === 0 ? (
            <div className="all-emp-loading">
              <span>Reading employees outside the squad table…</span>
            </div>
          ) : filtered.length === 0 ? (
            <EmptyState
              icon={Users}
              title="No other employees match"
              description="Every employee in this scope has a Unit and Squad row."
            />
          ) : (
            <table className="records-table other-employees-table">
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Name</th>
                  <th>Role</th>
                  <th>Unit</th>
                  <th>Squad</th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((employee) => (
                  <tr key={employee.id}>
                    <td className="mono-text">{employee.id}</td>
                    <td>
                      <strong>{employee.name}</strong>
                    </td>
                    <td>{employee.role}</td>
                    <td>{employee.unit}</td>
                    <td>{employee.squad}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>

        <footer className="other-employees-footer">
          <Users size={14} aria-hidden="true" />
          <span>
            Rows without a Unit or Squad id cannot be grouped into the hierarchy, so they are
            listed here instead.
          </span>
        </footer>
      </section>
    </div>,
    document.body,
  )
}
