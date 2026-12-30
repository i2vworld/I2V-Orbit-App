import { Pencil } from 'lucide-react'

/**
 * Reference-styled catalog table: green header, one search input per column,
 * status dot and an edit action per row.
 *
 * columns: [{ key, label }] — the #, Status and Actions columns are added
 * automatically. `search` maps column keys to their filter text.
 */
export default function CatalogTable({
  columns,
  rows,
  rowKey = (row) => row.id,
  search,
  onSearchChange,
  onEdit,
  startIndex = 0,
  loading = false,
  emptyLabel = 'No records match',
  indexLabel = '#',
  className = '',
  showStatusText = true,
}) {
  const columnCount = columns.length + 3

  const renderSkeleton = () =>
    Array.from({ length: 5 }, (_, index) => (
      <tr key={`skeleton-${index}`} className="catalog-skeleton">
        <td />
        {columns.map((column) => (
          <td key={column.key}>
            <span className="skeleton skeleton-text" />
          </td>
        ))}
        <td />
        <td />
      </tr>
    ))

  return (
    <div className="catalog-table-wrap">
      <table className={`catalog-table ${className}`.trim()}>
        <thead>
          <tr>
            <th className="is-index">{indexLabel}</th>
            {columns.map((column) => (
              <th key={column.key}>{column.label}</th>
            ))}
            <th className="is-status">Status</th>
            <th className="is-actions">Actions</th>
          </tr>
          <tr className="catalog-search-row">
            <th />
            {columns.map((column) => (
              <th key={column.key}>
                <input
                  type="text"
                  placeholder="Search"
                  value={search[column.key] || ''}
                  onChange={(event) => onSearchChange(column.key, event.target.value)}
                  aria-label={`Filter ${column.label}`}
                />
              </th>
            ))}
            <th className="is-status">
              <input
                type="text"
                placeholder="Search"
                value={search.active || ''}
                onChange={(event) => onSearchChange('active', event.target.value)}
                aria-label="Filter status"
              />
            </th>
            <th className="is-actions" />
          </tr>
        </thead>
        <tbody>
          {loading ? (
            renderSkeleton()
          ) : rows.length === 0 ? (
            <tr>
              <td colSpan={columnCount} className="catalog-empty">
                {emptyLabel}
              </td>
            </tr>
          ) : (
            rows.map((row, index) => (
              <tr key={rowKey(row)}>
                <td className="is-index">{startIndex + index + 1}</td>
                {columns.map((column) => (
                  <td key={column.key}>{row[column.key] ?? '—'}</td>
                ))}
                <td className="is-status">
                  <span
                    className={`catalog-dot ${row.active ? 'is-active' : 'is-inactive'}`}
                    aria-hidden="true"
                  />
                  {showStatusText ? (
                    <span className="catalog-status-text">
                      {row.active ? 'Active' : 'Inactive'}
                    </span>
                  ) : null}
                </td>
                <td className="is-actions">
                  <button
                    type="button"
                    className="catalog-edit"
                    onClick={() => onEdit(row)}
                    aria-label="Edit row"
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
  )
}
