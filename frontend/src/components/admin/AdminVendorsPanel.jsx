import { useMemo, useRef, useState } from 'react'
import { ArrowDown, ArrowUp, Pencil, Plus, Search, Store, X } from 'lucide-react'
import ErrorState from '../ErrorState'
import CatalogFooter from './CatalogFooter'
import VendorFormModal from './VendorFormModal'
import { adminApi } from '../../api/client'
import { useApiQuery } from '../../hooks/useApiQuery'

const EMPTY_VALUE = '\u2014'
const PAGE_SIZES = [25, 50, 100, 200]
const DEFAULT_PAGE_SIZE = 50

function normalise(value) {
  return String(value || '').trim().toUpperCase()
}

function hasValue(value) {
  return String(value || '').trim().length > 0
}

function vendorInitial(name) {
  const value = String(name || '').trim()
  return value ? value.charAt(0).toUpperCase() : '?'
}

function matchesVendor(row, needle) {
  if (!needle) return true
  const supplies = Array.isArray(row.supplies) ? row.supplies : []
  const haystack = [
    row.vendorName,
    row.serviceTypeName,
    row.mobile,
    row.address,
    row.unit,
    row.squad,
    row.territory,
    row.vendorId,
    row.panNumber,
    row.gstNumber,
    ...supplies,
  ]
  return haystack.some((value) => String(value || '').toLowerCase().includes(needle))
}

function SuppliesCell({ supplies }) {
  const items = Array.isArray(supplies)
    ? supplies.filter((item) => hasValue(item))
    : []
  if (items.length === 0) {
    return <span className="vendors-muted">{EMPTY_VALUE}</span>
  }
  const visible = items.slice(0, 3)
  const overflow = items.slice(3)
  return (
    <div className="vendors-tags" title={items.join(', ')}>
      {visible.map((item, index) => (
        <span key={`${item}-${index}`} className="vendors-tag">
          {item}
        </span>
      ))}
      {overflow.length > 0 ? (
        <span className="vendors-tag is-more" title={overflow.join(', ')}>
          +{overflow.length}
        </span>
      ) : null}
    </div>
  )
}

function SkeletonRows() {
  return Array.from({ length: 8 }, (_, index) => (
    <tr key={`vendors-skeleton-${index}`} className="vendors-skeleton-row" aria-hidden="true">
      <td>
        <div className="vendors-vendor">
          <span className="skeleton vendors-skeleton-avatar" />
          <span className="skeleton skeleton-text" />
        </div>
      </td>
      {Array.from({ length: 6 }, (__, cellIndex) => (
        <td key={cellIndex}>
          <span className="skeleton skeleton-text" />
        </td>
      ))}
      <td />
    </tr>
  ))
}

export default function AdminVendorsPanel() {
  const query = useApiQuery((signal) => adminApi.vendors(signal), [], {
    keepPreviousData: true,
  })
  // Tiny geo catalogs power the dependent Unit / Squad / Territory selects
  // in the Add/Edit dialog.
  const unitsQuery = useApiQuery((signal) => adminApi.geo('units', signal), [], {
    globalLoading: false,
  })
  const squadsQuery = useApiQuery((signal) => adminApi.geo('squads', signal), [], {
    globalLoading: false,
  })
  const territoriesQuery = useApiQuery(
    (signal) => adminApi.geo('territories', signal),
    [],
    { globalLoading: false },
  )
  const vendorContextQuery = useApiQuery(
    (signal) => adminApi.vendorContext(signal),
    [],
    { globalLoading: false, keepPreviousData: true },
  )

  const [searchText, setSearchText] = useState('')
  const [squadFilter, setSquadFilter] = useState('')
  const [statusFilter, setStatusFilter] = useState('all')
  const [sortDirection, setSortDirection] = useState('asc')
  const [page, setPage] = useState(0)
  const [pageSize, setPageSize] = useState(DEFAULT_PAGE_SIZE)
  const [modal, setModal] = useState(null)
  const searchInputRef = useRef(null)

  const rows = useMemo(() => query.data || [], [query.data])

  const geoOptions = useMemo(
    () => ({
      units: unitsQuery.data || [],
      squads: squadsQuery.data || [],
      territories: territoriesQuery.data || [],
    }),
    [unitsQuery.data, squadsQuery.data, territoriesQuery.data],
  )
  const geoError = unitsQuery.error || squadsQuery.error || territoriesQuery.error || null
  const geoLoading = unitsQuery.loading || squadsQuery.loading || territoriesQuery.loading

  const counts = useMemo(() => {
    const active = rows.filter((row) => row.active).length
    return { all: rows.length, active, inactive: rows.length - active }
  }, [rows])

  const squadOptions = useMemo(() => {
    const names = new Set()
    rows.forEach((row) => {
      const name = normalise(row.squad)
      if (name) names.add(name)
    })
    return [...names].sort((a, b) => a.localeCompare(b))
  }, [rows])

  const filtered = useMemo(() => {
    const needle = searchText.trim().toLowerCase()
    return rows.filter((row) => {
      if (statusFilter === 'active' && !row.active) return false
      if (statusFilter === 'inactive' && row.active) return false
      if (squadFilter && normalise(row.squad) !== squadFilter) return false
      return matchesVendor(row, needle)
    })
  }, [rows, searchText, squadFilter, statusFilter])

  const sorted = useMemo(() => {
    const copy = [...filtered]
    copy.sort((left, right) => {
      const byName = String(left.vendorName || '').localeCompare(
        String(right.vendorName || ''),
        undefined,
        { sensitivity: 'base', numeric: true },
      )
      if (byName !== 0) return sortDirection === 'asc' ? byName : -byName
      return String(left.vendorId || '').localeCompare(String(right.vendorId || ''), undefined, {
        numeric: true,
      })
    })
    return copy
  }, [filtered, sortDirection])

  const pageCount = Math.max(1, Math.ceil(sorted.length / pageSize))
  const safePage = Math.min(page, pageCount - 1)
  const paged = sorted.slice(safePage * pageSize, (safePage + 1) * pageSize)
  const hasFilters = Boolean(
    searchText.trim() || squadFilter || statusFilter !== 'all',
  )
  const loading = query.loading && !query.data

  const clearFilters = () => {
    setSearchText('')
    setSquadFilter('')
    setStatusFilter('all')
    setPage(0)
    searchInputRef.current?.focus()
  }

  const openEdit = (row) => setModal({ mode: 'edit', row })
  const openExistingVendor = (vendor, notice, carry = null) => {
    if (!vendor) return
    setModal({ mode: 'edit', row: vendor, notice: notice || null, carry })
  }

  const toggleSort = () => {
    setSortDirection((current) => (current === 'asc' ? 'desc' : 'asc'))
    setPage(0)
  }

  if (query.error) {
    return (
      <ErrorState
        error={query.error}
        onRetry={query.reload}
        title="Unable to load vendors"
      />
    )
  }

  return (
    <div className="admin-layout vendors-layout">
      <div className="admin-content">
        <section className="vendors-page" aria-label="Vendors">
          <div className="vendors-toolbar">
            <h2 className="vendors-title">Vendors</h2>

            <label className="vendors-search">
              <Search size={16} aria-hidden="true" />
              <input
                ref={searchInputRef}
                type="search"
                autoComplete="off"
                value={searchText}
                placeholder="Search vendor, service, place, supplies, PAN or GST"
                aria-label="Search vendors"
                onChange={(event) => {
                  setSearchText(event.target.value)
                  setPage(0)
                }}
              />
              {searchText ? (
                <button
                  type="button"
                  className="vendors-search-clear"
                  onClick={() => {
                    setSearchText('')
                    setPage(0)
                    searchInputRef.current?.focus()
                  }}
                  aria-label="Clear search"
                >
                  <X size={15} aria-hidden="true" />
                </button>
              ) : null}
            </label>

            <label className="vendors-select">
              <span className="vendors-select-label">Squad</span>
              <select
                value={squadFilter}
                aria-label="Filter by squad"
                onChange={(event) => {
                  setSquadFilter(event.target.value)
                  setPage(0)
                }}
              >
                <option value="">All</option>
                {squadOptions.map((squad) => (
                  <option key={squad} value={squad}>
                    {squad}
                  </option>
                ))}
              </select>
            </label>

            <div className="vendors-segment" role="group" aria-label="Status">
              {[
                ['all', 'All', counts.all],
                ['active', 'Active', counts.active],
                ['inactive', 'Inactive', counts.inactive],
              ].map(([value, label, count]) => (
                <button
                  key={value}
                  type="button"
                  className={statusFilter === value ? 'is-on' : ''}
                  aria-pressed={statusFilter === value}
                  onClick={() => {
                    setStatusFilter(value)
                    setPage(0)
                  }}
                >
                  {label} <strong>{count}</strong>
                </button>
              ))}
            </div>

            {hasFilters ? (
              <button
                type="button"
                className="vendors-clear-filters"
                onClick={clearFilters}
              >
                Clear filters
              </button>
            ) : null}

            <button
              type="button"
              className="vendors-add"
              onClick={() => setModal({ mode: 'add', row: null })}
            >
              <Plus size={17} aria-hidden="true" />
              Add vendor
            </button>
          </div>

          <div className="vendors-card">
            <div className="vendors-scroll">
              <table className="vendors-table">
                <thead>
                  <tr>
                    <th
                      className="vendors-col-vendor"
                      aria-sort={sortDirection === 'asc' ? 'ascending' : 'descending'}
                    >
                      <button
                        type="button"
                        className="vendors-sort"
                        onClick={toggleSort}
                        title={`Sort by vendor ${
                          sortDirection === 'asc' ? 'descending' : 'ascending'
                        }`}
                      >
                        Vendor
                        {sortDirection === 'asc' ? (
                          <ArrowUp size={14} aria-hidden="true" />
                        ) : (
                          <ArrowDown size={14} aria-hidden="true" />
                        )}
                      </button>
                    </th>
                    <th className="vendors-col-service">Service</th>
                    <th className="vendors-col-unit">Unit</th>
                    <th className="vendors-col-squad">Squad</th>
                    <th className="vendors-col-territory">Territory</th>
                    <th className="vendors-col-supplies">Supplies</th>
                    <th className="vendors-col-status">Status</th>
                    <th className="vendors-col-actions" aria-label="Actions" />
                  </tr>
                </thead>
                <tbody>
                  {loading ? (
                    <SkeletonRows />
                  ) : paged.length === 0 ? (
                    <tr>
                      <td colSpan={8}>
                        <div className="vendors-empty">
                          <span className="vendors-empty-icon" aria-hidden="true">
                            <Store size={22} />
                          </span>
                          {rows.length === 0 ? (
                            <>
                              <strong>No vendors yet</strong>
                              <p>
                                Add one with <b>Add vendor</b>.
                              </p>
                            </>
                          ) : (
                            <>
                              <strong>No vendors match these filters.</strong>
                              <button
                                type="button"
                                className="vendors-empty-clear"
                                onClick={clearFilters}
                              >
                                Clear filters
                              </button>
                            </>
                          )}
                        </div>
                      </td>
                    </tr>
                  ) : (
                    paged.map((row) => (
                      <tr
                        key={row.id || row.vendorId}
                        className={row.active ? '' : 'is-inactive'}
                        onClick={() => openEdit(row)}
                      >
                        <td className="vendors-col-vendor">
                          <div className="vendors-vendor">
                            <span className="vendors-avatar" aria-hidden="true">
                              {vendorInitial(row.vendorName)}
                            </span>
                            <strong
                              className="vendors-vendor-name"
                              title={row.vendorName || undefined}
                            >
                              {row.vendorName || EMPTY_VALUE}
                            </strong>
                          </div>
                        </td>
                        <td className="vendors-col-service">
                          {hasValue(row.serviceTypeName) ? (
                            row.serviceTypeName
                          ) : (
                            <span className="vendors-muted">{EMPTY_VALUE}</span>
                          )}
                        </td>
                        <td
                          className="vendors-col-unit"
                          title={hasValue(row.unit) ? row.unit : undefined}
                        >
                          {hasValue(row.unit) ? (
                            row.unit
                          ) : (
                            <span className="vendors-muted">{EMPTY_VALUE}</span>
                          )}
                        </td>
                        <td
                          className="vendors-col-squad"
                          title={hasValue(row.squad) ? row.squad : undefined}
                        >
                          {hasValue(row.squad) ? (
                            row.squad
                          ) : (
                            <span className="vendors-muted">{EMPTY_VALUE}</span>
                          )}
                        </td>
                        <td
                          className="vendors-col-territory"
                          title={hasValue(row.territory) ? row.territory : undefined}
                        >
                          {hasValue(row.territory) ? (
                            row.territory
                          ) : (
                            <span className="vendors-muted">{EMPTY_VALUE}</span>
                          )}
                        </td>
                        <td className="vendors-col-supplies">
                          <SuppliesCell supplies={row.supplies} />
                        </td>
                        <td className="vendors-col-status">
                          <span
                            className={`vendors-status ${
                              row.active ? 'is-active' : 'is-inactive'
                            }`}
                          >
                            <span className="vendors-status-dot" aria-hidden="true" />
                            {row.active ? 'Active' : 'Inactive'}
                          </span>
                        </td>
                        <td className="vendors-col-actions">
                          <button
                            type="button"
                            className="vendors-edit"
                            title="Edit vendor"
                            aria-label={`Edit ${row.vendorName || 'vendor'}`}
                            onClick={(event) => {
                              event.stopPropagation()
                              openEdit(row)
                            }}
                          >
                            <Pencil size={15} aria-hidden="true" />
                          </button>
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>

            {!loading && sorted.length > 25 ? (
              <div className="vendors-card-footer">
                <CatalogFooter
                  total={sorted.length}
                  page={safePage}
                  pageSize={pageSize}
                  pageSizes={PAGE_SIZES}
                  onPageChange={setPage}
                  onPageSizeChange={(size) => {
                    setPageSize(size)
                    setPage(0)
                  }}
                />
              </div>
            ) : null}
          </div>
        </section>
      </div>

      {modal ? (
        <VendorFormModal
          key={`${modal.mode}-${modal.row?.id ?? 'new'}`}
          mode={modal.mode}
          row={modal.row}
          vendors={rows}
          carry={modal.carry || null}
          vendorScope={vendorContextQuery.data}
          geoOptions={geoOptions}
          geoLoading={geoLoading}
          geoError={geoError}
          notice={modal.notice || null}
          onExistingVendor={openExistingVendor}
          onRetryGeo={() => {
            unitsQuery.reload()
            squadsQuery.reload()
            territoriesQuery.reload()
          }}
          onClose={() => setModal(null)}
          onSubmit={async (payload) => {
            if (modal.mode === 'edit') {
              await adminApi.updateVendor(modal.row.id, payload)
            } else {
              await adminApi.createVendor(payload)
              setPage(0)
            }
            query.reload()
            setModal(null)
          }}
        />
      ) : null}
    </div>
  )
}
