import { useMemo, useState } from 'react'
import { LoaderCircle, Search, Users } from 'lucide-react'
import EmptyState from '../EmptyState'
import { formatNumber, initials } from '../../utils/format'

export default function AdminDirectoryPanel({ rows, loading }) {
  const [search, setSearch] = useState('')

  const filtered = useMemo(() => {
    const needle = search.trim().toLowerCase()
    if (!needle) return rows
    return rows.filter((row) =>
      [row.userId, row.name, row.unitName, row.squadName, row.role]
        .some((value) => String(value || '').toLowerCase().includes(needle)),
    )
  }, [rows, search])

  if (loading) {
    return (
      <div className="admin-panel">
        <div className="all-emp-loading" aria-label="Loading directory">
          <LoaderCircle size={20} className="is-spinning" />
          <span>Building the employee directory…</span>
        </div>
      </div>
    )
  }

  if (rows.length === 0) {
    return (
      <div className="admin-panel">
        <EmptyState
          icon={Users}
          title="No employees found"
          description="The attendance table does not contain any employee rows."
        />
      </div>
    )
  }

  return (
    <section className="admin-panel" aria-label="User directory">
      <div className="admin-panel-head">
        <div className="admin-users-title">
          <h2>User directory</h2>
          <span>{formatNumber(rows.length)} employees</span>
        </div>

        <label className="admin-search">
          <Search size={16} aria-hidden="true" />
          <input
            type="search"
            placeholder="Search name, ID, unit or squad"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
            aria-label="Search the directory"
          />
        </label>
      </div>

      <div className="directory-grid">
        {filtered.map((row) => (
          <article className="directory-card" key={row.key}>
            <span className="directory-avatar" aria-hidden="true">
              {initials(row.name)}
            </span>
            <div className="directory-card-head">
              <strong title={row.name}>{row.name}</strong>
              <span className="mono-text">{row.userId}</span>
            </div>
            <div className="directory-meta">
              <span>
                {row.unitName || '—'}
                {row.squadName ? ` · ${row.squadName}` : ''}
              </span>
              <span className="directory-role">{row.role}</span>
            </div>
            <div className="directory-foot">
              <span
                className={`admin-status-pill ${row.active ? 'is-active' : 'is-inactive'}`}
              >
                <i aria-hidden="true" />
                {row.active ? 'Active' : 'Inactive'}
              </span>
              <span className="directory-last-seen">Last seen {row.lastDate || '—'}</span>
            </div>
          </article>
        ))}
      </div>

      {filtered.length === 0 ? (
        <EmptyState
          icon={Search}
          title="No employees match"
          description="Clear the search box to see the full directory."
        />
      ) : null}

      <div className="admin-table-footer">
        <span>
          Showing <strong>{formatNumber(filtered.length)}</strong> of{' '}
          {formatNumber(rows.length)} employees
        </span>
      </div>
    </section>
  )
}
