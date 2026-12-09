import { useMemo, useState } from 'react'
import { Eye, FileSpreadsheet, LoaderCircle, Search, Users } from 'lucide-react'
import EmptyState from '../EmptyState'
import CatalogFooter from './CatalogFooter'
import { downloadReport, intCell, textCell } from '../../utils/exportExcel'
import { formatNumber } from '../../utils/format'

const MASK = '••••••••'

function percent(part, total) {
  return total > 0 ? Math.round((part / total) * 100) : 0
}

export default function AdminDirectoryPanel({ rows, loading }) {
  const [view, setView] = useState('directory')
  const [groupBy, setGroupBy] = useState('role')
  const [search, setSearch] = useState('')
  const [showPasswords, setShowPasswords] = useState(false)
  const [revealed, setRevealed] = useState(() => new Set())
  const [page, setPage] = useState(0)
  const [pageSize, setPageSize] = useState(50)

  const activeCount = useMemo(
    () => rows.filter((row) => row.active).length,
    [rows],
  )

  const filtered = useMemo(() => {
    const needle = search.trim().toLowerCase()
    if (!needle) return rows
    return rows.filter((row) =>
      [
        row.name,
        row.lastName,
        row.userId,
        row.mobile,
        row.role,
        row.unitName,
        row.squadName,
        row.territoryName,
        row.fotName,
      ].some((value) => String(value || '').toLowerCase().includes(needle)),
    )
  }, [rows, search])

  const paged = filtered.slice(page * pageSize, (page + 1) * pageSize)

  const GROUP_DIMENSIONS = [
    { key: 'role', label: 'Role', field: 'role' },
    { key: 'unit', label: 'Unit', field: 'unitName' },
    { key: 'squad', label: 'Squad', field: 'squadName' },
    { key: 'territory', label: 'Territory', field: 'territoryName' },
    { key: 'fot', label: 'FOT', field: 'fotName' },
  ]

  const groups = useMemo(() => {
    const dimension =
      GROUP_DIMENSIONS.find((entry) => entry.key === groupBy) || GROUP_DIMENSIONS[0]
    const map = new Map()
    filtered.forEach((row) => {
      const raw = row[dimension.field]
      const name = raw && raw !== '—' ? raw : `No ${dimension.label.toLowerCase()}`
      const entry = map.get(name) || { name, active: 0, inactive: 0 }
      if (row.active) {
        entry.active += 1
      } else {
        entry.inactive += 1
      }
      map.set(name, entry)
    })
    return [...map.values()].sort(
      (a, b) =>
        b.active + b.inactive - (a.active + a.inactive) || a.name.localeCompare(b.name),
    )
  }, [filtered, groupBy])

  const groupTotals = useMemo(
    () =>
      groups.reduce(
        (totals, group) => ({
          active: totals.active + group.active,
          inactive: totals.inactive + group.inactive,
        }),
        { active: 0, inactive: 0 },
      ),
    [groups],
  )

  const isRevealed = (row) => showPasswords || revealed.has(row.key)

  const toggleReveal = (key) =>
    setRevealed((current) => {
      const next = new Set(current)
      if (next.has(key)) {
        next.delete(key)
      } else {
        next.add(key)
      }
      return next
    })

  const changeSearch = (value) => {
    setSearch(value)
    setPage(0)
  }

  const handleExport = async () => {
    if (filtered.length === 0) return
    const today = new Date().toISOString().slice(0, 10)
    await downloadReport(`admin-directory-${today}.xlsx`, {
      title: 'User directory report',
      subtitle: `${formatNumber(filtered.length)} users · ${formatNumber(filtered.filter((row) => row.active).length)} active · search: ${search.trim() || 'none'}`,
      columns: [6, 14, 26, 14, 22, 12, 14, 16, 16, 16, 12],
      sections: [
        {
          type: 'table',
          header: [
            '#', 'Username', 'Name', 'Mobile', 'Role', 'Unit', 'Squad',
            'Territory', 'FOT', 'Password', 'Status',
          ],
          rows: filtered.map((row, index) => [
            intCell(index + 1),
            textCell(row.userId),
            textCell(
              [row.name, row.lastName]
                .filter((value) => value && value !== '—')
                .join(' '),
            ),
            textCell(row.mobile),
            textCell(row.role),
            textCell(row.unitName),
            textCell(row.squadName),
            textCell(row.territoryName),
            textCell(row.fotName),
            textCell(row.password),
            textCell(row.active ? 'Active' : 'Inactive'),
          ]),
        },
      ],
    })
  }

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
          description="The database does not contain any employee rows."
        />
      </div>
    )
  }

  return (
    <section className="admin-panel" aria-label="User directory">
      <div className="directory-head">
        <div className="directory-title">
          <Users size={21} aria-hidden="true" />
          <h2>User Directory</h2>
          <span className="directory-chip">
            {formatNumber(rows.length)} users · {formatNumber(activeCount)} active
          </span>
        </div>

        <div className="directory-segment" role="group" aria-label="Directory view">
          <button
            type="button"
            className={view === 'directory' ? 'is-active' : ''}
            aria-pressed={view === 'directory'}
            onClick={() => setView('directory')}
          >
            Directory
          </button>
          <button
            type="button"
            className={view === 'counts' ? 'is-active' : ''}
            aria-pressed={view === 'counts'}
            onClick={() => setView('counts')}
          >
            User counts
          </button>
        </div>

        <label className="directory-search">
          <Search size={16} aria-hidden="true" />
          <input
            type="search"
            placeholder="Search name, username, role, geo..."
            value={search}
            onChange={(event) => changeSearch(event.target.value)}
            aria-label="Search the directory"
          />
        </label>

        <button
          type="button"
          className="directory-reveal"
          aria-pressed={showPasswords}
          onClick={() => setShowPasswords((value) => !value)}
        >
          <Eye size={16} aria-hidden="true" />
          {showPasswords ? 'Hide passwords' : 'Show passwords'}
        </button>

        <button
          type="button"
          className="catalog-export"
          onClick={handleExport}
          disabled={filtered.length === 0}
          title="Export to Excel"
          aria-label="Export directory to Excel"
        >
          <FileSpreadsheet size={17} />
        </button>
      </div>

      {view === 'directory' ? (
        <>
          <div className="directory-table-wrap">
            <table className="directory-table">
              <thead>
                <tr>
                  <th className="is-index">#</th>
                  <th>Username</th>
                  <th>Name</th>
                  <th>Mobile</th>
                  <th>Role</th>
                  <th>Unit</th>
                  <th>Squad</th>
                  <th>Territory</th>
                  <th>FOT</th>
                  <th>Password</th>
                  <th>Status</th>
                </tr>
              </thead>
              <tbody>
                {paged.map((row, index) => (
                  <tr key={row.key}>
                    <td className="is-index">{page * pageSize + index + 1}</td>
                    <td>
                      <strong className="directory-username">{row.userId}</strong>
                    </td>
                    <td className="directory-name">
                      {[row.name, row.lastName]
                        .filter((value) => value && value !== '—')
                        .join(' ')}
                    </td>
                    <td>{row.mobile || '—'}</td>
                    <td>
                      {row.role && row.role !== '—' ? (
                        <span className="directory-role-badge">{row.role}</span>
                      ) : (
                        '—'
                      )}
                    </td>
                    <td>{row.unitName || '—'}</td>
                    <td>{row.squadName || '—'}</td>
                    <td>{row.territoryName || '—'}</td>
                    <td>{row.fotName || '—'}</td>
                    <td>
                      <span className="directory-password">
                        {isRevealed(row) ? row.password || '—' : MASK}
                        <button
                          type="button"
                          className="directory-eye"
                          onClick={() => toggleReveal(row.key)}
                          aria-label={`Toggle password visibility for ${row.name}`}
                        >
                          <Eye size={13} />
                        </button>
                      </span>
                    </td>
                    <td>
                      <span
                        className={`admin-status-pill ${row.active ? 'is-active' : 'is-inactive'}`}
                      >
                        <i aria-hidden="true" />
                        {row.active ? 'Active' : 'Inactive'}
                      </span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <CatalogFooter
            total={filtered.length}
            page={page}
            pageSize={pageSize}
            onPageChange={setPage}
            onPageSizeChange={(size) => {
              setPageSize(size)
              setPage(0)
            }}
            pageSizes={[50, 100, 200]}
          />
        </>
      ) : (
        <>
          <div className="directory-groupby">
            <span className="directory-groupby-label">Group by</span>
            <div className="directory-segment" role="group" aria-label="Group by">
              {GROUP_DIMENSIONS.map((dimension) => (
                <button
                  key={dimension.key}
                  type="button"
                  className={groupBy === dimension.key ? 'is-active' : ''}
                  aria-pressed={groupBy === dimension.key}
                  onClick={() => setGroupBy(dimension.key)}
                >
                  {dimension.label}
                </button>
              ))}
            </div>
          </div>

          <div className="directory-counts-table-wrap">
            <table className="directory-counts-table">
              <thead>
                <tr>
                  <th>
                    {(GROUP_DIMENSIONS.find((entry) => entry.key === groupBy) || GROUP_DIMENSIONS[0]).label}
                  </th>
                  <th>Active</th>
                  <th>Inactive</th>
                  <th>Total</th>
                  <th>% Active</th>
                </tr>
              </thead>
              <tbody>
                {groups.map((group) => {
                  const total = group.active + group.inactive
                  return (
                    <tr key={group.name}>
                      <td>{group.name}</td>
                      <td className="is-active-count">{formatNumber(group.active)}</td>
                      <td
                        className={
                          group.inactive > 0 ? 'is-inactive-count' : 'is-zero'
                        }
                      >
                        {formatNumber(group.inactive)}
                      </td>
                      <td className="is-total">{formatNumber(total)}</td>
                      <td>
                        <span className="directory-percent">
                          {percent(group.active, total)}%
                        </span>
                      </td>
                    </tr>
                  )
                })}
                {groups.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="is-zero">
                      No users match the current search.
                    </td>
                  </tr>
                ) : null}
              </tbody>
              {groups.length > 0 ? (
                <tfoot aria-label="Column totals">
                  <tr className="directory-counts-total">
                    <td>Total</td>
                    <td className="is-active-count">{formatNumber(groupTotals.active)}</td>
                    <td
                      className={
                        groupTotals.inactive > 0
                          ? 'is-inactive-count'
                          : 'is-zero'
                      }
                    >
                      {formatNumber(groupTotals.inactive)}
                    </td>
                    <td className="is-total">
                      {formatNumber(groupTotals.active + groupTotals.inactive)}
                    </td>
                    <td>
                      <span className="directory-percent">
                        {percent(
                          groupTotals.active,
                          groupTotals.active + groupTotals.inactive,
                        )}
                        %
                      </span>
                    </td>
                  </tr>
                </tfoot>
              ) : null}
            </table>
          </div>
        </>
      )}

      {view === 'directory' && filtered.length === 0 ? (
        <EmptyState
          icon={Search}
          title="No employees match"
          description="Clear the search box to see the full directory."
        />
      ) : null}
    </section>
  )
}
