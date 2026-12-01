import { useMemo, useState } from 'react'
import {
  FileSpreadsheet,
  Filter,
  LoaderCircle,
  Lock,
  Pencil,
  Plus,
  Search,
  Users,
} from 'lucide-react'
import EmptyState from '../EmptyState'
import Pagination from '../Pagination'
import { downloadReport, intCell, textCell } from '../../utils/exportExcel'
import { formatNumber } from '../../utils/format'

function compareVersions(a, b) {
  const left = String(a || '').split('.').map(Number)
  const right = String(b || '').split('.').map(Number)
  const length = Math.max(left.length, right.length)
  for (let index = 0; index < length; index += 1) {
    const one = Number.isFinite(left[index]) ? left[index] : 0
    const two = Number.isFinite(right[index]) ? right[index] : 0
    if (one !== two) return one - two
  }
  return 0
}

const LATEST_FIRST = (a, b) => compareVersions(b, a)

const COLUMNS = [
  { key: 'userId', label: 'User name' },
  { key: 'name', label: 'First name' },
  { key: 'lastName', label: 'Last name' },
  { key: 'mobile', label: 'Mobile' },
  { key: 'role', label: 'Role name' },
  { key: 'unitName', label: 'Unit' },
  { key: 'squadName', label: 'Squad' },
  { key: 'territoryName', label: 'Territory' },
  { key: 'fotName', label: 'FOT' },
  { key: 'version', label: 'Version' },
  { key: 'doj', label: 'DOJ' },
  { key: 'resign', label: 'Resign date' },
  { key: 'greythr', label: 'Greythr' },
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
  onResetPassword,
}) {
  const [roleChip, setRoleChip] = useState('')
  const [status, setStatus] = useState('all')
  const [search, setSearch] = useState('')
  const [columnFilters, setColumnFilters] = useState({})
  const [versionFilter, setVersionFilter] = useState('')
  const [joinedFilter, setJoinedFilter] = useState('')
  const [showFilters, setShowFilters] = useState(true)
  const [page, setPage] = useState(0)
  const [pageSize, setPageSize] = useState(100)
  const [exporting, setExporting] = useState(false)
  const [exportError, setExportError] = useState(null)

  const versions = useMemo(
    () =>
      [...new Set(rows.map((row) => row.version).filter((value) => value && value !== '—'))]
        .sort(LATEST_FIRST),
    [rows],
  )
  const latestVersion = versions[0] || ''

  const joinedYears = useMemo(() => {
    const years = new Set()
    rows.forEach((row) => {
      const match = /^(\d{2})-(\d{2})-(\d{4})$/.exec(row.doj || '')
      if (match) years.add(match[3])
    })
    return [...years].sort((a, b) => b.localeCompare(a))
  }, [rows])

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

  const checks = useMemo(() => {
    const mobileCounts = new Map()
    rows.forEach((row) => {
      if (row.mobile && row.mobile !== '—') {
        mobileCounts.set(row.mobile, (mobileCounts.get(row.mobile) || 0) + 1)
      }
    })
    const resigned = rows.filter((row) => row.resign && row.resign !== '—').length
    return [
      { key: 'resigned', label: 'Resigned', count: resigned, tone: 'warn' },
      {
        key: 'resigned-active',
        label: 'Resigned but active',
        count: rows.filter(
          (row) => row.resign && row.resign !== '—' && row.active,
        ).length,
        tone: 'warn',
      },
      {
        key: 'outdated-app',
        label: 'Outdated app',
        count: rows.filter(
          (row) =>
            row.version &&
            row.version !== '—' &&
            latestVersion &&
            compareVersions(row.version, latestVersion) < 0,
        ).length,
        tone: 'warn',
      },
      {
        key: 'no-version',
        label: 'No app version',
        count: rows.filter((row) => !row.version || row.version === '—').length,
        tone: 'warn',
      },
      {
        key: 'no-greythr',
        label: 'No GreytHR',
        count: rows.filter((row) => !row.greythr || row.greythr === '—').length,
        tone: 'warn',
      },
      {
        key: 'duplicate-mobile',
        label: 'Duplicate mobile',
        count: rows.filter(
          (row) =>
            row.mobile &&
            row.mobile !== '—' &&
            (mobileCounts.get(row.mobile) || 0) > 1,
        ).length,
        tone: 'warn',
      },
    ]
  }, [rows, latestVersion])

  const filteredRows = useMemo(
    () =>
      rows.filter((row) => {
        if (roleChip && row.role !== roleChip) return false
        if (status === 'active' && !row.active) return false
        if (status === 'inactive' && row.active) return false
        if (versionFilter && (row.version || '—') !== versionFilter) return false
        if (joinedFilter) {
          if (joinedFilter === '__none__') {
            if (row.doj && row.doj !== '—') return false
          } else if (!String(row.doj || '').endsWith(joinedFilter)) {
            return false
          }
        }
        if (
          search &&
          !matches(row.userId, search) &&
          !matches(row.name, search) &&
          !matches(row.lastName, search) &&
          !matches(row.mobile, search) &&
          !matches(row.greythr, search) &&
          !matches(row.unitName, search) &&
          !matches(row.squadName, search) &&
          !matches(row.territoryName, search) &&
          !matches(row.fotName, search)
        ) {
          return false
        }
        return COLUMNS.every((column) => {
          if (column.key === 'status') {
            const label = row.active ? 'Active' : 'Inactive'
            return matches(label, columnFilters.status)
          }
          return matches(row[column.key], columnFilters[column.key])
        })
      }),
    [rows, roleChip, status, search, columnFilters, versionFilter, joinedFilter],
  )

  const totalPages = Math.max(Math.ceil(filteredRows.length / pageSize), 1)
  const safePage = Math.min(page, totalPages - 1)
  const pageRows = filteredRows.slice(safePage * pageSize, safePage * pageSize + pageSize)

  const hasFilters =
    Boolean(roleChip || status !== 'all' || search || versionFilter || joinedFilter) ||
    Object.values(columnFilters).some((value) => String(value || '').trim())

  const setColumnFilter = (key, value) => {
    setColumnFilters((current) => ({ ...current, [key]: value }))
    setPage(0)
  }

  const runExport = async () => {
    setExporting(true)
    setExportError(null)
    try {
      await downloadReport(`admin-users-${latestDate || 'all'}.xlsx`, {
        title: 'User management report',
        subtitle: `${latestDate ? `Latest attendance day: ${latestDate} · ` : ''}${formatNumber(filteredRows.length)} users · ${formatNumber(totals.active)} active · ${formatNumber(totals.inactive)} inactive`,
        columns: [6, 14, 22, 10, 14, 20, 14, 16, 14, 12, 10, 12, 12, 10, 12],
        sections: [
          {
            type: 'table',
            header: [
              '#', 'User name', 'First name', 'Last name', 'Mobile',
              'Role name', 'Unit', 'Squad', 'Territory', 'FOT',
              'Version', 'DOJ', 'Resign date', 'Greythr', 'Status',
            ],
            rows: filteredRows.map((row, index) => [
              intCell(index + 1),
              textCell(row.userId),
              textCell(row.name),
              textCell(row.lastName),
              textCell(row.mobile),
              textCell(row.role),
              textCell(row.unitName),
              textCell(row.squadName),
              textCell(row.territoryName),
              textCell(row.fotName),
              textCell(row.version),
              textCell(row.doj),
              textCell(row.resign),
              textCell(row.greythr),
              textCell(row.active ? 'Active' : 'Inactive'),
            ]),
          },
        ],
      })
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
            placeholder="Search username, name, mobile, GreytHR"
            value={search}
            onChange={(event) => {
              setSearch(event.target.value)
              setPage(0)
            }}
            aria-label="Search users"
          />
        </label>

        {showFilters ? (
          <>
            <label className="admin-select">
              <span>App version</span>
              <select
                value={versionFilter}
                onChange={(event) => {
                  setVersionFilter(event.target.value)
                  setPage(0)
                }}
              >
                <option value="">All versions</option>
                {versions.map((version) => (
                  <option key={version} value={version}>
                    {version}
                  </option>
                ))}
              </select>
            </label>

            <label className="admin-select">
              <span>Joined</span>
              <select
                value={joinedFilter}
                onChange={(event) => {
                  setJoinedFilter(event.target.value)
                  setPage(0)
                }}
              >
                <option value="">Any time</option>
                {joinedYears.map((year) => (
                  <option key={year} value={year}>
                    {year}
                  </option>
                ))}
                <option value="__none__">No DOJ</option>
              </select>
            </label>
          </>
        ) : null}

        <button
          type="button"
          className="admin-filter-toggle"
          aria-pressed={showFilters}
          title="Toggle filters"
          aria-label="Toggle filters"
          onClick={() => setShowFilters((value) => !value)}
        >
          <Filter size={16} />
        </button>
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
              setVersionFilter('')
              setJoinedFilter('')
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
          <span>Reading users from the directory…</span>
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
                    <td>{row.unitName || '—'}</td>
                    <td>{row.squadName || '—'}</td>
                    <td>{row.territoryName || '—'}</td>
                    <td>{row.fotName || '—'}</td>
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
                          onClick={() => onResetPassword(row)}
                          title="Reset password"
                          aria-label={`Reset the password for ${row.name}`}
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
