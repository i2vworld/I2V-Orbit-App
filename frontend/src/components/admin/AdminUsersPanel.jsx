import { useMemo, useState } from 'react'
import { FileSpreadsheet, LoaderCircle, Lock, Pencil, Plus, Search, Users } from 'lucide-react'
import EmptyState from '../EmptyState'
import Pagination from '../Pagination'
import { downloadXlsx, excelCell } from '../../utils/exportExcel'
import { formatNumber } from '../../utils/format'

const COLUMNS = [
  { key: 'userId', label: 'User name' },
  { key: 'name', label: 'First name' },
  { key: 'lastName', label: 'Last name', missing: true },
  { key: 'mobile', label: 'Mobile', missing: true },
  { key: 'role', label: 'Role name' },
  { key: 'version', label: 'Version', missing: true },
  { key: 'doj', label: 'DOJ', missing: true },
  { key: 'resign', label: 'Resign date', missing: true },
  { key: 'greythr', label: 'Greythr', missing: true },
  { key: 'status', label: 'Status' },
]

function matches(value, filter) {
  if (!filter) return true
  return String(value ?? '').toLowerCase().includes(String(filter).toLowerCase())
}

export default function AdminUsersPanel({
  rows,
  roleNames,
  loading,
  latestDate,
  onAddUser,
  onEditUser,
}) {
  const [roleChip, setRoleChip] = useState('')
  const [status, setStatus] = useState('all')
  const [search, setSearch] = useState('')
  const [columnFilters, setColumnFilters] = useState({})
  const [page, setPage] = useState(0)
  const [pageSize, setPageSize] = useState(100)
  const [exporting, setExporting] = useState(false)
  const [exportError, setExportError] = useState(null)

  const totals = useMemo(() => {
    const active = rows.filter((row) => row.active).length
    return { active, inactive: rows.length - active }
  }, [rows])

  const roleChips = useMemo(() => {
    const counts = new Map()
    rows.forEach((row) => {
      if (!row.role || row.role === '—') return
      counts.set(row.role, (counts.get(row.role) || 0) + 1)
    })
    return [...counts.entries()]
      .map(([role, count]) => ({ role, count }))
      .sort((a, b) => b.count - a.count || a.role.localeCompare(b.role))
      .slice(0, 3)
  }, [rows])

  const checks = useMemo(
    () => [
      {
        key: 'no-role',
        label: 'No role recorded',
        count: rows.filter((row) => row.role === '—').length,
        tone: 'warn',
      },
      {
        key: 'no-hierarchy',
        label: 'No unit/squad',
        count: rows.filter((row) => !row.unitName || !row.squadName).length,
        tone: 'warn',
      },
      {
        key: 'seen-latest',
        label: 'Seen on latest day',
        count: rows.filter((row) => row.lastDate === latestDate).length,
        tone: 'ok',
      },
    ],
    [rows, latestDate],
  )

  const filteredRows = useMemo(
    () =>
      rows.filter((row) => {
        if (roleChip && row.role !== roleChip) return false
        if (status === 'active' && !row.active) return false
        if (status === 'inactive' && row.active) return false
        if (
          search &&
          !matches(row.userId, search) &&
          !matches(row.name, search) &&
          !matches(row.unitName, search) &&
          !matches(row.squadName, search)
        ) {
          return false
        }
        return COLUMNS.every((column) => matches(row[column.key], columnFilters[column.key]))
      }),
    [rows, roleChip, status, search, columnFilters],
  )

  const totalPages = Math.max(Math.ceil(filteredRows.length / pageSize), 1)
  const safePage = Math.min(page, totalPages - 1)
  const pageRows = filteredRows.slice(safePage * pageSize, safePage * pageSize + pageSize)

  const hasFilters =
    Boolean(roleChip || status !== 'all' || search) ||
    Object.values(columnFilters).some((value) => String(value || '').trim())

  const setColumnFilter = (key, value) => {
    setColumnFilters((current) => ({ ...current, [key]: value }))
    setPage(0)
  }

  const runExport = async () => {
    setExporting(true)
    setExportError(null)
    try {
      const header = ['#', 'User name', 'First name', 'Last name', 'Mobile', 'Role name',
        'Version', 'DOJ', 'Resign date', 'Greythr', 'Status']
      const data = [
        header,
        ...filteredRows.map((row, index) => [
          index + 1,
          excelCell(row.userId),
          excelCell(row.name),
          excelCell(row.lastName),
          excelCell(row.mobile),
          excelCell(row.role),
          excelCell(row.version),
          excelCell(row.doj),
          excelCell(row.resign),
          excelCell(row.greythr),
          row.active ? 'Active' : 'Inactive',
        ]),
      ]
      await downloadXlsx(`admin-users-${latestDate || 'all'}.xlsx`, data)
    } catch (error) {
      setExportError(error.message || 'The export could not be created.')
    } finally {
      setExporting(false)
    }
  }

  return (
    <section className="admin-panel" aria-label="Users">
      <div className="admin-users-header">
        <div className="admin-users-title">
          <h2>Users</h2>
          <span>
            {formatNumber(rows.length)} Users · {formatNumber(roleNames.length)} Roles
          </span>
        </div>

        <div className="admin-chips" role="group" aria-label="Role filter">
          <button
            type="button"
            className={`admin-chip ${roleChip === '' ? 'is-active' : ''}`}
            aria-pressed={roleChip === ''}
            onClick={() => setRoleChip('')}
          >
            All <strong>{formatNumber(rows.length)}</strong>
          </button>
          {roleChips.map((chip) => (
            <button
              key={chip.role}
              type="button"
              className={`admin-chip ${roleChip === chip.role ? 'is-active' : ''}`}
              aria-pressed={roleChip === chip.role}
              onClick={() => setRoleChip(chip.role === roleChip ? '' : chip.role)}
            >
              {chip.role} <strong>{formatNumber(chip.count)}</strong>
            </button>
          ))}
        </div>

        <div className="admin-status-switch" role="group" aria-label="Status filter">
          {[
            { key: 'all', label: 'All' },
            { key: 'active', label: 'Active' },
            { key: 'inactive', label: 'Inactive' },
          ].map((option) => (
            <button
              key={option.key}
              type="button"
              className={status === option.key ? 'is-active' : ''}
              aria-pressed={status === option.key}
              onClick={() => {
                setStatus(option.key)
                setPage(0)
              }}
            >
              {option.label}
            </button>
          ))}
        </div>

        <div className="admin-header-actions">
          <button
            type="button"
            className="excel-button"
            onClick={runExport}
            disabled={exporting || filteredRows.length === 0}
            title="Download the filtered users as .xlsx"
            aria-label="Download users as Excel"
          >
            {exporting ? (
              <LoaderCircle size={17} className="is-spinning" />
            ) : (
              <FileSpreadsheet size={17} />
            )}
          </button>
          <button type="button" className="admin-add-button" onClick={onAddUser}>
            <Plus size={17} aria-hidden="true" />
            Add User
          </button>
        </div>
      </div>

      <div className="admin-toolbar">
        <label className="admin-search">
          <Search size={16} aria-hidden="true" />
          <input
            type="search"
            placeholder="Search username, name, unit or squad"
            value={search}
            onChange={(event) => {
              setSearch(event.target.value)
              setPage(0)
            }}
            aria-label="Search users"
          />
        </label>
      </div>

      <div className="admin-checks">
        <span className="admin-checks-label">Checks</span>
        {checks.map((check) => (
          <span className={`admin-check-pill tone-${check.tone}`} key={check.key}>
            {check.label} <strong>{formatNumber(check.count)}</strong>
          </span>
        ))}
        {hasFilters ? (
          <button
            type="button"
            className="text-button"
            onClick={() => {
              setRoleChip('')
              setStatus('all')
              setSearch('')
              setColumnFilters({})
              setPage(0)
            }}
          >
            Clear filters
          </button>
        ) : null}
      </div>

      {exportError ? (
        <p className="all-emp-export-error" role="alert">
          {exportError}
        </p>
      ) : null}

      {loading ? (
        <div className="all-emp-loading" aria-label="Loading users">
          <LoaderCircle size={20} className="is-spinning" />
          <span>Reading employees from the attendance table…</span>
        </div>
      ) : filteredRows.length === 0 ? (
        <EmptyState
          icon={Users}
          title="No users match"
          description="Clear the filters to see every employee in the directory."
        />
      ) : (
        <>
          <div className="table-wrap">
            <table className="records-table all-emp-table admin-users-table">
              <thead>
                <tr>
                  <th className="all-emp-row-number">#</th>
                  {COLUMNS.map((column) => (
                    <th key={column.key} title={column.missing ? 'Not present in this database export' : undefined}>
                      <div className="all-emp-col-head">
                        <span>{column.label}</span>
                        <input
                          type="search"
                          placeholder="filter"
                          value={columnFilters[column.key] || ''}
                          onChange={(event) => setColumnFilter(column.key, event.target.value)}
                          aria-label={`Filter ${column.label}`}
                        />
                      </div>
                    </th>
                  ))}
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {pageRows.map((row, index) => (
                  <tr key={row.key}>
                    <td className="all-emp-row-number">{safePage * pageSize + index + 1}</td>
                    <td className="mono-text admin-user-id">{row.userId}</td>
                    <td>
                      <strong className="all-emp-name">{row.name}</strong>
                    </td>
                    <td>{row.lastName}</td>
                    <td className="mono-text">{row.mobile}</td>
                    <td>
                      {row.role === '—' ? (
                        <span className="muted-text">—</span>
                      ) : (
                        <span className="admin-role-badge">{row.role}</span>
                      )}
                    </td>
                    <td>{row.version}</td>
                    <td className="mono-text">{row.doj}</td>
                    <td className="mono-text">{row.resign}</td>
                    <td>{row.greythr}</td>
                    <td>
                      <span
                        className={`admin-status-pill ${row.active ? 'is-active' : 'is-inactive'}`}
                      >
                        <i aria-hidden="true" />
                        {row.active ? 'Active' : 'Inactive'}
                      </span>
                    </td>
                    <td>
                      <div className="admin-row-actions">
                        <button
                          type="button"
                          className="icon-button"
                          onClick={() => onEditUser(row)}
                          aria-label={`Edit ${row.name}`}
                          title="Edit user"
                        >
                          <Pencil size={14} />
                        </button>
                        <button
                          type="button"
                          className="icon-button"
                          disabled
                          title="Account access is managed in the source system"
                          aria-label={`Account access for ${row.name} is managed in the source system`}
                        >
                          <Lock size={14} />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <div className="admin-table-footer">
            <span>
              Showing <strong>{formatNumber(filteredRows.length)}</strong> users
            </span>
            <span className="is-active-count">
              {formatNumber(totals.active)} active
            </span>
            <span aria-hidden="true">·</span>
            <span className="is-inactive-count">
              {formatNumber(totals.inactive)} inactive
            </span>
          </div>

          <Pagination
            page={safePage}
            size={pageSize}
            totalElements={filteredRows.length}
            totalPages={totalPages}
            loading={false}
            onPageChange={setPage}
            onPageSizeChange={(size) => {
              setPageSize(size)
              setPage(0)
            }}
          />
        </>
      )}
    </section>
  )
}
