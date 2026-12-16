import { useMemo, useState } from 'react'
import {
  ChevronLeft,
  ChevronRight,
  ChevronsLeft,
  ChevronsRight,
  LoaderCircle,
  Pencil,
  Plus,
} from 'lucide-react'
import ErrorState from '../ErrorState'
import { adminApi } from '../../api/client'
import { useApiQuery } from '../../hooks/useApiQuery'
import FeatureFormModal from './FeatureFormModal'

const SEARCH_KEYS = {
  module: '',
  feature: '',
  alias: '',
  status: '',
}

function matchesRow(row, search) {
  const contains = (value, needle) =>
    String(value ?? '').toLowerCase().includes(String(needle).toLowerCase())
  if (search.module && !contains(row.parent, search.module)) return false
  if (search.feature && !contains(row.name, search.feature)) return false
  if (search.alias && !contains(row.code, search.alias)) return false
  if (search.status) {
    const status = row.active ? 'active' : 'inactive'
    if (!status.includes(search.status.toLowerCase())) return false
  }
  return true
}

export default function FeatureManagementPanel() {
  const featuresQuery = useApiQuery((signal) => adminApi.features(signal), [])
  const modulesQuery = useApiQuery((signal) => adminApi.modules(signal), [])
  const tenantsQuery = useApiQuery((signal) => adminApi.tenants(signal), [])
  const [search, setSearch] = useState(SEARCH_KEYS)
  const [page, setPage] = useState(0)
  const [pageSize, setPageSize] = useState(100)
  const [modal, setModal] = useState(null)

  const rows = useMemo(() => featuresQuery.data || [], [featuresQuery.data])
  const filtered = useMemo(() => rows.filter((row) => matchesRow(row, search)), [rows, search])
  const pageCount = Math.max(1, Math.ceil(filtered.length / pageSize))
  const safePage = Math.min(page, pageCount - 1)
  const paged = filtered.slice(safePage * pageSize, (safePage + 1) * pageSize)
  const start = filtered.length === 0 ? 0 : safePage * pageSize + 1
  const end = Math.min(filtered.length, (safePage + 1) * pageSize)

  const changeSearch = (key, value) => {
    setSearch((current) => ({ ...current, [key]: value }))
    setPage(0)
  }

  const saveFeature = async (values) => {
    const payload = {
      tenantId: values.tenantId,
      parent: values.parent,
      name: values.name,
      code: values.code,
      active: values.active,
    }
    if (modal?.row) {
      await adminApi.updateFeature(modal.row.id, payload)
    } else {
      await adminApi.createFeature(payload)
    }
    featuresQuery.reload()
    setModal(null)
  }

  if (featuresQuery.error) {
    return (
      <ErrorState
        error={featuresQuery.error}
        onRetry={featuresQuery.reload}
        title="Unable to load features"
      />
    )
  }

  return (
    <section className="ga-feature-management" aria-label="Features">
      <div className="ga-feature-table-shell">
        <div className="ga-feature-table-main">
          <div className="ga-feature-table-wrap">
            <table className="ga-feature-table">
              <thead>
                <tr>
                  <th>Module name</th>
                  <th>Feature name</th>
                  <th>Alias feature Id</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
                <tr className="ga-feature-search-row">
                  <th>
                    <input
                      type="search"
                      value={search.module}
                      onChange={(event) => changeSearch('module', event.target.value)}
                      placeholder="Search"
                      aria-label="Search module name"
                    />
                  </th>
                  <th>
                    <input
                      type="search"
                      value={search.feature}
                      onChange={(event) => changeSearch('feature', event.target.value)}
                      placeholder="Search"
                      aria-label="Search feature name"
                    />
                  </th>
                  <th>
                    <input
                      type="search"
                      value={search.alias}
                      onChange={(event) => changeSearch('alias', event.target.value)}
                      placeholder="Search"
                      aria-label="Search alias feature Id"
                    />
                  </th>
                  <th>
                    <input
                      type="search"
                      value={search.status}
                      onChange={(event) => changeSearch('status', event.target.value)}
                      placeholder="Search"
                      aria-label="Search status"
                    />
                  </th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {featuresQuery.loading && !featuresQuery.data ? (
                  <tr>
                    <td colSpan={5} className="ga-table-loading">
                      <LoaderCircle size={19} className="is-spinning" />
                      <span>Loading features...</span>
                    </td>
                  </tr>
                ) : paged.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="ga-table-empty">
                      No features match those filters.
                    </td>
                  </tr>
                ) : (
                  paged.map((row) => (
                    <tr key={row.id}>
                      <td>{row.parent || '-'}</td>
                      <td>{row.name || '-'}</td>
                      <td className="ga-alias-cell">
                        {String(row.code || '').toUpperCase() || '-'}
                      </td>
                      <td className="ga-status-cell">
                        <span
                          className={`ga-status-dot ${row.active ? 'is-active' : 'is-inactive'}`}
                          aria-hidden="true"
                        />
                        <span className="ga-visually-hidden">
                          {row.active ? 'Active' : 'Inactive'}
                        </span>
                      </td>
                      <td className="ga-actions-cell">
                        <button
                          type="button"
                          className="ga-edit-button"
                          onClick={() => setModal({ mode: 'edit', row })}
                          aria-label={`Edit ${row.name || 'feature'}`}
                          title="Edit feature"
                        >
                          <Pencil size={15} />
                        </button>
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>

          <footer className="ga-table-footer">
            <label className="ga-page-size">
              Items per page:
              <select
                value={pageSize}
                onChange={(event) => {
                  setPageSize(Number(event.target.value))
                  setPage(0)
                }}
              >
                {[50, 100, 200].map((size) => (
                  <option key={size} value={size}>
                    {size}
                  </option>
                ))}
              </select>
            </label>
            <span className="ga-page-range">
              {start} - {end} of {filtered.length}
            </span>
            <div className="ga-pager">
              <button
                type="button"
                onClick={() => setPage(0)}
                disabled={safePage === 0}
                aria-label="First page"
              >
                <ChevronsLeft size={16} />
              </button>
              <button
                type="button"
                onClick={() => setPage((current) => Math.max(0, current - 1))}
                disabled={safePage === 0}
                aria-label="Previous page"
              >
                <ChevronLeft size={16} />
              </button>
              <button
                type="button"
                onClick={() => setPage((current) => Math.min(pageCount - 1, current + 1))}
                disabled={safePage >= pageCount - 1}
                aria-label="Next page"
              >
                <ChevronRight size={16} />
              </button>
              <button
                type="button"
                onClick={() => setPage(pageCount - 1)}
                disabled={safePage >= pageCount - 1}
                aria-label="Last page"
              >
                <ChevronsRight size={16} />
              </button>
            </div>
          </footer>
        </div>

        <aside className="ga-feature-add-rail">
          <button
            type="button"
            className="ga-add-feature"
            onClick={() => setModal({ mode: 'add', row: null })}
            aria-label="Add feature"
            title="Add feature"
          >
            <Plus size={22} />
          </button>
        </aside>
      </div>

      {modal ? (
        <FeatureFormModal
          mode={modal.mode}
          row={modal.row}
          tenants={tenantsQuery.data || []}
          modules={modulesQuery.data || []}
          onSubmit={saveFeature}
          onClose={() => setModal(null)}
        />
      ) : null}
    </section>
  )
}