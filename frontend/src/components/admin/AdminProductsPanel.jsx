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
  { key: 'name', label: 'Brand' },
  { key: 'category', label: 'Category' },
  { key: 'segment', label: 'Product segment' },
]

const EMPTY_SEARCH = { name: '', category: '', segment: '', active: '' }

function matches(row, search) {
  const contains = (value, needle) =>
    String(value || '').toLowerCase().includes(needle)
  if (search.name && !contains(row.name, search.name.toLowerCase())) return false
  if (search.category && !contains(row.category, search.category.toLowerCase())) {
    return false
  }
  if (search.segment && !contains(row.segment, search.segment.toLowerCase())) {
    return false
  }
  if (search.active) {
    const label = row.active ? 'active' : 'inactive'
    if (!label.includes(search.active.toLowerCase())) return false
  }
  return true
}

export default function AdminProductsPanel() {
  const query = useApiQuery((signal) => adminApi.brands(signal), [])
  const categoriesQuery = useApiQuery(
    (signal) => adminApi.productCategories(signal),
    [],
  )
  const [search, setSearch] = useState(EMPTY_SEARCH)
  const [page, setPage] = useState(0)
  const [pageSize, setPageSize] = useState(100)
  const [modal, setModal] = useState(null)

  const rows = useMemo(() => query.data || [], [query.data])

  const categories = useMemo(() => {
    const names = new Set(categoriesQuery.data || [])
    rows.forEach((row) => {
      if (row.category) names.add(row.category)
    })
    return [...names]
      .filter(Boolean)
      .sort((a, b) => a.localeCompare(b))
  }, [categoriesQuery.data, rows])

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
      fileName: `admin-brands-${today}.xlsx`,
      title: 'Brands report',
      subtitle: `${filtered.length} brands · ${categories.length} categories`,
      header: ['#', 'Brand', 'Category', 'Product segment', 'Status'],
      widths: [6, 28, 18, 20, 12],
      rows: filtered.map((row, index) => [
        index + 1,
        row.name || '',
        row.category || '',
        row.segment || '',
        row.active ? 'Active' : 'Inactive',
      ]),
    })
  }

  if (query.error) {
    return (
      <ErrorState
        error={query.error}
        onRetry={query.reload}
        title="Unable to load brands"
      />
    )
  }

  const fields = [
    {
      key: 'name',
      label: 'Brand',
      required: true,
      grow: true,
      errorMessage: 'Please enter Brand Name',
    },
    {
      key: 'category',
      label: 'Category',
      required: true,
      type: 'select',
      options: categories,
      placeholder: 'Select category',
      errorMessage: 'Please select a Category',
    },
    { key: 'segment', label: 'Product segment', grow: true },
    { key: 'active', label: 'Active', type: 'toggle' },
  ]

  return (
    <div className="admin-layout">
      <nav className="admin-sections" aria-label="Products sections">
        <button type="button" className="admin-section is-active" aria-pressed="true">
          Brands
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
              aria-label="Export brands to Excel"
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
                emptyLabel="No brands match"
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
                aria-label="Add brand"
                title="Add brand"
              >
                <Plus size={22} />
              </button>
            </aside>
          </div>
        </div>
      </div>

      {modal ? (
        <CatalogFormModal
          title={modal.mode === 'add' ? 'New Brand' : 'Edit Brand'}
          fields={fields}
          initialValues={
            modal.row
              ? {
                  name: modal.row.name || '',
                  category: modal.row.category || '',
                  segment: modal.row.segment || '',
                  active: Boolean(modal.row.active),
                }
              : { active: true }
          }
          onSubmit={async (values) => {
            const payload = {
              name: values.name.trim(),
              category: values.category.trim(),
              segment: (values.segment || '').trim(),
              active: Boolean(values.active),
            }
            if (modal.row) {
              await adminApi.updateBrand(modal.row.id, payload)
            } else {
              await adminApi.createBrand(payload)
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
