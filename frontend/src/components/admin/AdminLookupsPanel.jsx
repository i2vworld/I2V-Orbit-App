import { useMemo, useState } from 'react'
import { FileSpreadsheet, Plus } from 'lucide-react'
import ErrorState from '../ErrorState'
import CatalogFooter from './CatalogFooter'
import CatalogFormModal from './CatalogFormModal'
import CatalogTable from './CatalogTable'
import { adminApi } from '../../api/client'
import { useApiQuery } from '../../hooks/useApiQuery'
import { exportCatalogReport } from '../../utils/exportCatalogReport'

const SECTIONS = [
  { key: 'category', label: 'Lookup category' },
  { key: 'values', label: 'Lookup values' },
]

const CATEGORY_COLUMNS = [{ key: 'name', label: 'Lookup category' }]
const VALUE_COLUMNS = [
  { key: 'parent', label: 'Category' },
  { key: 'config', label: 'Config' },
  { key: 'name', label: 'Lookup name' },
  { key: 'expenseThreshold', label: 'Expense threshold' },
]

const EMPTY_SEARCH = {
  name: '',
  parent: '',
  config: '',
  expenseThreshold: '',
  code: '',
  active: '',
}

function matches(row, search) {
  const contains = (value, needle) =>
    String(value ?? '').toLowerCase().includes(needle)
  if (search.name && !contains(row.name, search.name.toLowerCase())) return false
  if (search.parent && !contains(row.parent, search.parent.toLowerCase())) return false
  if (search.config && !contains(row.config, search.config.toLowerCase())) return false
  if (
    search.expenseThreshold &&
    !contains(row.expenseThreshold, search.expenseThreshold.toLowerCase())
  ) {
    return false
  }
  if (search.code && !contains(row.code, search.code.toLowerCase())) return false
  if (search.active) {
    const label = row.active ? 'active' : 'inactive'
    if (!label.includes(search.active.toLowerCase())) return false
  }
  return true
}

export default function AdminLookupsPanel() {
  const [section, setSection] = useState('values')
  const categoriesQuery = useApiQuery((signal) => adminApi.lookupCategories(signal), [])
  const valuesQuery = useApiQuery((signal) => adminApi.lookupItems(signal), [])
  const [search, setSearch] = useState(EMPTY_SEARCH)
  const [page, setPage] = useState(0)
  const [pageSize, setPageSize] = useState(100)
  const [modal, setModal] = useState(null)

  const activeQuery = section === 'category' ? categoriesQuery : valuesQuery
  const rows = useMemo(() => activeQuery.data || [], [activeQuery.data])

  const categoryNames = useMemo(
    () =>
      [...new Set((categoriesQuery.data || []).map((row) => row.name).filter(Boolean))].sort(
        (a, b) => a.localeCompare(b),
      ),
    [categoriesQuery.data],
  )

  const filtered = useMemo(
    () => rows.filter((row) => matches(row, search)),
    [rows, search],
  )
  const paged = filtered.slice(page * pageSize, (page + 1) * pageSize)

  const changeSection = (key) => {
    setSection(key)
    setSearch(EMPTY_SEARCH)
    setPage(0)
  }

  const changeSearch = (key, value) => {
    setSearch((current) => ({ ...current, [key]: value }))
    setPage(0)
  }

  const handleExport = async () => {
    if (filtered.length === 0) return
    const today = new Date().toISOString().slice(0, 10)
    const isCategory = section === 'category'
    await exportCatalogReport({
      fileName: `${isCategory ? 'admin-lookup-categories' : 'admin-lookup-values'}-${today}.xlsx`,
      title: isCategory ? 'Lookup categories report' : 'Lookup values report',
      subtitle: `${filtered.length} ${isCategory ? 'categories' : 'values'}`,
      header: isCategory
        ? ['S No', 'Lookup category', 'Status']
        : [
            'S No',
            'Category',
            'Config',
            'Lookup name',
            'Expense threshold',
            'Status',
          ],
      widths: isCategory ? [6, 28, 12] : [6, 24, 18, 34, 18, 12],
      rows: filtered.map((row, index) =>
        isCategory
          ? [index + 1, row.name || '', row.active ? 'Active' : 'Inactive']
          : [
              index + 1,
              row.parent || '',
              row.config || '',
              row.name || '',
              row.expenseThreshold || '',
              row.active ? 'Active' : 'Inactive',
            ],
      ),
    })
  }

  if (categoriesQuery.error || valuesQuery.error) {
    const error = categoriesQuery.error || valuesQuery.error
    const reload =
      categoriesQuery.error ? categoriesQuery.reload : valuesQuery.reload
    return (
      <ErrorState
        error={error}
        onRetry={reload}
        title="Unable to load lookups"
      />
    )
  }

  const fields =
    section === 'category'
      ? [
          {
            key: 'name',
            label: 'Lookup category',
            required: true,
            grow: true,
            errorMessage: 'Please enter Lookup Category Name',
          },
          { key: 'active', label: 'Active', type: 'toggle' },
        ]
      : [
          {
            key: 'parent',
            label: 'Category',
            required: true,
            type: 'select',
            options: categoryNames,
            placeholder: 'Select category',
            errorMessage: 'Please select a Category',
          },
          {
            key: 'name',
            label: 'Lookup name',
            required: true,
            grow: true,
            errorMessage: 'Please enter Lookup name',
          },
          {
            key: 'config',
            label: 'Config',
            placeholder: 'Optional',
          },
          {
            key: 'expenseThreshold',
            label: 'Expense threshold',
            placeholder: 'e.g. 90',
          },
          { key: 'code', label: 'Item id' },
          { key: 'active', label: 'Active', type: 'toggle' },
        ]

  const columns = section === 'category' ? CATEGORY_COLUMNS : VALUE_COLUMNS

  return (
    <div className="admin-layout">
      <nav className="admin-sections" aria-label="Lookup sections">
        {SECTIONS.map((item) => (
          <button
            key={item.key}
            type="button"
            className={`admin-section ${section === item.key ? 'is-active' : ''}`}
            aria-pressed={section === item.key}
            onClick={() => changeSection(item.key)}
          >
            {item.label}
          </button>
        ))}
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
              aria-label="Export lookups to Excel"
            >
              <FileSpreadsheet size={17} />
            </button>
          </div>

          <div className="catalog-body">
            <div className="catalog-main">
              <CatalogTable
                columns={columns}
                rows={paged}
                search={search}
                onSearchChange={changeSearch}
                onEdit={(row) => setModal({ mode: 'edit', row })}
                startIndex={page * pageSize}
                loading={activeQuery.loading && !activeQuery.data}
                emptyLabel={
                  section === 'category'
                    ? 'No lookup categories match'
                    : 'No lookup values match'
                }
                indexLabel="S No"
                className={section === 'values' ? 'is-lookup-values' : ''}
                showStatusText={section !== 'values'}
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
                aria-label="Add record"
                title="Add record"
              >
                <Plus size={22} />
              </button>
            </aside>
          </div>
        </div>
      </div>

      {modal ? (
        <CatalogFormModal
          title={
            modal.mode === 'add'
              ? section === 'category'
                ? 'New Lookup category'
                : 'New Lookup value'
              : section === 'category'
                ? 'Edit Lookup category'
                : 'Edit Lookup value'
          }
          fields={fields}
          initialValues={
            modal.row
              ? {
                  name: modal.row.name || '',
                  parent: modal.row.parent || '',
                  config: modal.row.config || '',
                  expenseThreshold: modal.row.expenseThreshold || '',
                  code: modal.row.code || '',
                  active: Boolean(modal.row.active),
                }
              : { active: true }
          }
          onSubmit={async (values) => {
            if (section === 'category') {
              const payload = {
                name: values.name.trim(),
                active: Boolean(values.active),
              }
              if (modal.row) {
                await adminApi.updateLookupCategory(modal.row.id, payload)
              } else {
                await adminApi.createLookupCategory(payload)
              }
              categoriesQuery.reload()
            } else {
              const payload = {
                parent: values.parent.trim(),
                name: values.name.trim(),
                config: (values.config || '').trim(),
                expenseThreshold: (values.expenseThreshold || '').trim(),
                code: (values.code || '').trim(),
                active: Boolean(values.active),
              }
              if (modal.row) {
                await adminApi.updateLookupItem(modal.row.id, payload)
              } else {
                await adminApi.createLookupItem(payload)
              }
              valuesQuery.reload()
            }
            setModal(null)
          }}
          onClose={() => setModal(null)}
        />
      ) : null}
    </div>
  )
}
