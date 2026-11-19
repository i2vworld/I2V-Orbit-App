import { useMemo, useState } from 'react'
import { FileSpreadsheet, Plus } from 'lucide-react'
import ErrorState from '../ErrorState'
import CatalogFooter from './CatalogFooter'
import CatalogFormModal from './CatalogFormModal'
import CatalogTable from './CatalogTable'
import { adminApi } from '../../api/client'
import { useApiQuery } from '../../hooks/useApiQuery'
import { exportCatalogReport } from '../../utils/exportCatalogReport'

const COLUMNS = [{ key: 'name', label: 'Module name' }]
const EMPTY_SEARCH = { name: '', active: '' }

function matches(row, search) {
  if (search.name && !String(row.name || '').toLowerCase().includes(search.name.toLowerCase())) {
    return false
  }
  if (search.active) {
    const label = row.active ? 'active' : 'inactive'
    if (!label.includes(search.active.toLowerCase())) return false
  }
  return true
}

export default function AdminModulesPanel() {
  const query = useApiQuery((signal) => adminApi.modules(signal), [])
  const [search, setSearch] = useState(EMPTY_SEARCH)
  const [page, setPage] = useState(0)
  const [pageSize, setPageSize] = useState(100)
  const [modal, setModal] = useState(null)

  const rows = useMemo(() => query.data || [], [query.data])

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
      fileName: `admin-modules-${today}.xlsx`,
      title: 'Modules report',
      subtitle: `${filtered.length} modules`,
      header: ['#', 'Module name', 'Status'],
      widths: [6, 30, 12],
      rows: filtered.map((row, index) => [
        index + 1,
        row.name || '',
        row.active ? 'Active' : 'Inactive',
      ]),
    })
  }

  if (query.error) {
    return (
      <ErrorState
        error={query.error}
        onRetry={query.reload}
        title="Unable to load modules"
      />
    )
  }

  const fields = [
    {
      key: 'name',
      label: 'Module name',
      required: true,
      grow: true,
      errorMessage: 'Please enter Module Name',
    },
    { key: 'active', label: 'Active', type: 'toggle' },
  ]

  return (
    <div className="admin-layout">
      <nav className="admin-sections" aria-label="Module sections">
        <button type="button" className="admin-section is-active" aria-pressed="true">
          Modules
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
              aria-label="Export modules to Excel"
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
                emptyLabel="No modules match"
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
                aria-label="Add module"
                title="Add module"
              >
                <Plus size={22} />
              </button>
            </aside>
          </div>
        </div>
      </div>

      {modal ? (
        <CatalogFormModal
          title={modal.mode === 'add' ? 'New Module' : 'Edit Module'}
          fields={fields}
          initialValues={
            modal.row
              ? { name: modal.row.name || '', active: Boolean(modal.row.active) }
              : { active: true }
          }
          onSubmit={async (values) => {
            const payload = {
              name: values.name.trim(),
              active: Boolean(values.active),
            }
            if (modal.row) {
              await adminApi.updateModule(modal.row.id, payload)
            } else {
              await adminApi.createModule(payload)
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
