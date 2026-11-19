import { useMemo, useState } from 'react'
import { FileSpreadsheet, Plus } from 'lucide-react'
import ErrorState from '../ErrorState'
import CatalogFooter from './CatalogFooter'
import CatalogFormModal from './CatalogFormModal'
import CatalogTable from './CatalogTable'
import { adminApi } from '../../api/client'
import { useApiQuery } from '../../hooks/useApiQuery'
import { exportCatalogReport } from '../../utils/exportCatalogReport'

const COLUMNS = [
  { key: 'parent', label: 'Module name' },
  { key: 'name', label: 'Feature name' },
  { key: 'code', label: 'Alias feature Id' },
]

const EMPTY_SEARCH = { parent: '', name: '', code: '', active: '' }

function matches(row, search) {
  const contains = (value, needle) =>
    String(value || '').toLowerCase().includes(needle)
  if (search.parent && !contains(row.parent, search.parent.toLowerCase())) return false
  if (search.name && !contains(row.name, search.name.toLowerCase())) return false
  if (search.code && !contains(row.code, search.code.toLowerCase())) return false
  if (search.active) {
    const label = row.active ? 'active' : 'inactive'
    if (!label.includes(search.active.toLowerCase())) return false
  }
  return true
}

export default function AdminFeaturesPanel() {
  const query = useApiQuery((signal) => adminApi.features(signal), [])
  const modulesQuery = useApiQuery((signal) => adminApi.modules(signal), [])
  const [search, setSearch] = useState(EMPTY_SEARCH)
  const [page, setPage] = useState(0)
  const [pageSize, setPageSize] = useState(100)
  const [modal, setModal] = useState(null)

  const rows = useMemo(() => query.data || [], [query.data])
  const moduleNames = useMemo(
    () =>
      [...new Set((modulesQuery.data || []).map((row) => row.name).filter(Boolean))].sort(
        (a, b) => a.localeCompare(b),
      ),
    [modulesQuery.data],
  )

  const filtered = useMemo(
    () => rows.filter((row) => matches(row, search)),
    [rows, search],
  )
  const paged = filtered.slice(page * pageSize, (page + 1) * pageSize)

  const changeSearch = (key, value) => {
    setSearch((current) => ({ ...current, [key]: value }))
    setPage(0)
  }

  const handleExport = async () => {
    if (filtered.length === 0) return
    const today = new Date().toISOString().slice(0, 10)
    await exportCatalogReport({
      fileName: `admin-features-${today}.xlsx`,
      title: 'Features report',
      subtitle: `${filtered.length} features · ${moduleNames.length} modules`,
      header: ['#', 'Module name', 'Feature name', 'Alias feature Id', 'Status'],
      widths: [6, 20, 26, 22, 12],
      rows: filtered.map((row, index) => [
        index + 1,
        row.parent || '',
        row.name || '',
        row.code || '',
        row.active ? 'Active' : 'Inactive',
      ]),
    })
  }

  if (query.error) {
    return (
      <ErrorState
        error={query.error}
        onRetry={query.reload}
        title="Unable to load features"
      />
    )
  }

  const fields = [
    {
      key: 'parent',
      label: 'Module',
      required: true,
      type: 'select',
      options: moduleNames,
      placeholder: 'Select module',
      errorMessage: 'Please select a Module',
    },
    {
      key: 'name',
      label: 'Feature name',
      required: true,
      grow: true,
      errorMessage: 'Please enter Feature Name',
    },
    {
      key: 'code',
      label: 'Alias feature Id',
      required: true,
      grow: true,
      errorMessage: 'Please enter Alias Feature Id',
    },
    { key: 'active', label: 'Active', type: 'toggle' },
  ]

  return (
    <div className="admin-layout">
      <nav className="admin-sections" aria-label="Feature sections">
        <button type="button" className="admin-section is-active" aria-pressed="true">
          Features
        </button>
      </nav>

      <div className="admin-content">
        <div className="catalog-panel">
          <div className="catalog-topbar">
            <button
              type="button"
              className="catalog-export"
              onClick={handleExport}
              disabled={filtered.length === 0}
              title="Export to Excel"
              aria-label="Export features to Excel"
            >
              <FileSpreadsheet size={17} />
            </button>
          </div>

          <div className="catalog-body">
            <div className="catalog-main">
              <CatalogTable
                columns={COLUMNS}
                rows={paged}
                search={search}
                onSearchChange={changeSearch}
                onEdit={(row) => setModal({ mode: 'edit', row })}
                startIndex={page * pageSize}
                loading={query.loading && !query.data}
                emptyLabel="No features match"
              />
              <CatalogFooter
                total={filtered.length}
                page={page}
                pageSize={pageSize}
                onPageChange={setPage}
                onPageSizeChange={(size) => {
                  setPageSize(size)
                  setPage(0)
                }}
              />
            </div>

            <aside className="catalog-aside">
              <button
                type="button"
                className="catalog-fab"
                onClick={() => setModal({ mode: 'add', row: null })}
                aria-label="Add feature"
                title="Add feature"
              >
                <Plus size={22} />
              </button>
            </aside>
          </div>
        </div>
      </div>

      {modal ? (
        <CatalogFormModal
          title={modal.mode === 'add' ? 'New Feature' : 'Edit Feature'}
          fields={fields}
          initialValues={
            modal.row
              ? {
                  parent: modal.row.parent || '',
                  name: modal.row.name || '',
                  code: modal.row.code || '',
                  active: Boolean(modal.row.active),
                }
              : { active: true }
          }
          onSubmit={async (values) => {
            const payload = {
              parent: values.parent.trim(),
              name: values.name.trim(),
              code: values.code.trim(),
              active: Boolean(values.active),
            }
            if (modal.row) {
              await adminApi.updateFeature(modal.row.id, payload)
            } else {
              await adminApi.createFeature(payload)
            }
            query.reload()
            setModal(null)
          }}
          onClose={() => setModal(null)}
        />
      ) : null}
    </div>
  )
}
