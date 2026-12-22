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
  { key: 'units', label: 'Units', singular: 'Unit', parentLabel: 'Country' },
  { key: 'squads', label: 'Squads', singular: 'Squad', parentLabel: 'Unit' },
  {
    key: 'territories',
    label: 'Territories',
    singular: 'Territory',
    parentLabel: 'Squad',
  },
  { key: 'fots', label: 'FOT', singular: 'FOT', parentLabel: 'Territory' },
]

const PARENT_SECTIONS = {
  units: null,
  squads: 'units',
  territories: 'squads',
  fots: 'territories',
}

const CODE_LABELS = {
  units: 'Short code',
  squads: 'Code',
  territories: 'Code',
  fots: 'Code',
}

const EMPTY_SEARCH = {
  country: '',
  unit: '',
  squad: '',
  parent: '',
  name: '',
  code: '',
  active: '',
}

function matches(row, search) {
  const contains = (value, needle) =>
    String(value || '').toLowerCase().includes(needle)
  if (search.country && !contains(row.country, search.country.toLowerCase())) return false
  if (search.unit && !contains(row.unit, search.unit.toLowerCase())) return false
  if (search.squad && !contains(row.squad, search.squad.toLowerCase())) return false
  if (search.parent && !contains(row.parent, search.parent.toLowerCase())) return false
  if (search.name && !contains(row.name, search.name.toLowerCase())) return false
  if (search.code && !contains(row.code, search.code.toLowerCase())) return false
  if (search.active) {
    const label = row.active ? 'active' : 'inactive'
    if (!label.includes(search.active.toLowerCase())) return false
  }
  return true
}

export default function AdminGeoPanel() {
  const [section, setSection] = useState('units')
  const [search, setSearch] = useState(EMPTY_SEARCH)
  const [page, setPage] = useState(0)
  const [pageSize, setPageSize] = useState(100)
  const [modal, setModal] = useState(null)

  const unitsQuery = useApiQuery((signal) => adminApi.geo('units', signal), [], {
    enabled: section === 'units' || section === 'squads',
  })
  const squadsQuery = useApiQuery((signal) => adminApi.geo('squads', signal), [], {
    enabled: section === 'squads' || section === 'territories',
  })
  const territoriesQuery = useApiQuery(
    (signal) => adminApi.geo('territories', signal),
    [],
    { enabled: section === 'territories' || section === 'fots' },
  )
  const fotsQuery = useApiQuery((signal) => adminApi.geo('fots', signal), [], {
    enabled: section === 'fots',
  })

  const sectionQueries = {
    units: unitsQuery,
    squads: squadsQuery,
    territories: territoriesQuery,
    fots: fotsQuery,
  }
  const activeQuery = sectionQueries[section]

  const config = SECTIONS.find((item) => item.key === section)
  const rows = useMemo(() => activeQuery.data || [], [activeQuery.data])

  const parentSection = PARENT_SECTIONS[section]
  const parentRows = parentSection ? sectionQueries[parentSection].data : null
  const parents = useMemo(() => {
    const names = new Set()
    if (parentSection) {
      const availableParents = parentRows || []
      availableParents.forEach((row) => {
        if (row.name) names.add(row.name)
      })
    }
    rows.forEach((row) => {
      if (row.parent) names.add(row.parent)
    })
    return [...names].sort((a, b) => a.localeCompare(b))
  }, [parentSection, parentRows, rows])

  const filtered = useMemo(
    () => rows.filter((row) => matches(row, search)),
    [rows, search],
  )
  const paged = filtered.slice(page * pageSize, (page + 1) * pageSize)

  const columns =
    section === 'fots'
      ? [
          { key: 'country', label: 'Country' },
          { key: 'unit', label: 'Unit' },
          { key: 'squad', label: 'Squad' },
          { key: 'parent', label: 'Territory' },
          { key: 'name', label: 'FOT' },
          { key: 'code', label: 'Code' },
        ]
      : [
          { key: 'parent', label: config.parentLabel },
          { key: 'name', label: config.singular },
          { key: 'code', label: CODE_LABELS[section] },
        ]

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
    await exportCatalogReport({
      fileName: `admin-geo-${section}-${today}.xlsx`,
      title: `${config.label} report`,
      subtitle: `${filtered.length} ${config.label.toLowerCase()} · grouped by ${config.parentLabel.toLowerCase()}`,
      header: ['#', ...columns.map((column) => column.label), 'Status'],
      widths: section === 'fots'
        ? [6, 18, 18, 18, 18, 22, 14, 12]
        : [6, 20, 26, 14, 12],
      rows: filtered.map((row, index) => [
        index + 1,
        ...columns.map((column) => row[column.key] || ''),
        row.active ? 'Active' : 'Inactive',
      ]),
    })
  }

  if (activeQuery.error) {
    return (
      <ErrorState
        error={activeQuery.error}
        onRetry={activeQuery.reload}
        title={`Unable to load ${config.label.toLowerCase()}`}
      />
    )
  }

  const fields = [
    {
      key: 'parent',
      label: config.parentLabel,
      required: true,
      type: 'select',
      options: parents,
      placeholder: `Select ${config.parentLabel.toLowerCase()}`,
      grow: true,
      errorMessage: `Please select ${config.parentLabel}`,
    },
    {
      key: 'name',
      label: config.singular,
      required: true,
      grow: true,
      errorMessage: `Please enter ${config.singular} Name`,
    },
    {
      key: 'code',
      label: CODE_LABELS[section],
      required: true,
      errorMessage: `Please enter ${CODE_LABELS[section]}`,
    },
    { key: 'active', label: 'Active', type: 'toggle' },
  ]

  return (
    <div className="admin-layout">
      <nav className="admin-sections" aria-label="Geo sections">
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
              aria-label="Export geo rows to Excel"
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
                emptyLabel={`No ${config.label.toLowerCase()} match`}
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
                aria-label={`Add ${config.singular.toLowerCase()}`}
                title={`Add ${config.singular}`}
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
              ? `Add ${config.singular}`
              : `Edit ${config.singular}`
          }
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
              code: (values.code || '').trim(),
              active: Boolean(values.active),
            }
            if (modal.row) {
              await adminApi.updateGeo(section, modal.row.id, payload)
            } else {
              await adminApi.createGeo(section, payload)
            }
            activeQuery.reload()
            setModal(null)
          }}
          onClose={() => setModal(null)}
        />
      ) : null}
    </div>
  )
}
