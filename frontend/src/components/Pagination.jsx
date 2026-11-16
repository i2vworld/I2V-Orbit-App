import {
  ChevronLeft,
  ChevronRight,
  ChevronsLeft,
  ChevronsRight,
} from 'lucide-react'
import { formatNumber } from '../utils/format'

const PAGE_SIZES = [10, 20, 25, 50, 100]

function pageWindow(current, total) {
  const pages = new Set([0, total - 1, current - 1, current, current + 1])
  return [...pages].filter((page) => page >= 0 && page < total).sort((a, b) => a - b)
}

export default function Pagination({
  page,
  size,
  totalElements,
  totalPages,
  loading,
  onPageChange,
  onPageSizeChange,
}) {
  const safeTotalPages = Math.max(totalPages || 0, 0)
  const from = totalElements === 0 ? 0 : page * size + 1
  const to = Math.min((page + 1) * size, totalElements)
  const pages = pageWindow(page, safeTotalPages)
  let previousPage = null

  return (
    <div className="pagination">
      <div className="pagination-summary">
        <span>
          Showing <strong>{formatNumber(from)}</strong>–<strong>{formatNumber(to)}</strong> of{' '}
          <strong>{formatNumber(totalElements)}</strong> records
        </span>
        <label className="page-size-control">
          <span>Rows</span>
          <select
            value={size}
            onChange={(event) => onPageSizeChange(Number(event.target.value))}
            disabled={loading}
            aria-label="Rows per page"
          >
            {PAGE_SIZES.map((option) => (
              <option key={option} value={option}>
                {option}
              </option>
            ))}
          </select>
        </label>
      </div>

      {safeTotalPages > 1 && (
        <nav className="pagination-controls" aria-label="Record pagination">
          <button
            type="button"
            className="page-button"
            onClick={() => onPageChange(0)}
            disabled={loading || page === 0}
            aria-label="First page"
          >
            <ChevronsLeft size={16} />
          </button>
          <button
            type="button"
            className="page-button"
            onClick={() => onPageChange(page - 1)}
            disabled={loading || page === 0}
            aria-label="Previous page"
          >
            <ChevronLeft size={16} />
          </button>

          {pages.map((pageIndex) => {
            const showEllipsis = previousPage !== null && pageIndex - previousPage > 1
            previousPage = pageIndex
            return (
              <span className="page-number-wrap" key={pageIndex}>
                {showEllipsis && <span className="page-ellipsis">…</span>}
                <button
                  type="button"
                  className={`page-button ${pageIndex === page ? 'is-current' : ''}`}
                  onClick={() => onPageChange(pageIndex)}
                  disabled={loading}
                  aria-label={`Page ${pageIndex + 1}`}
                  aria-current={pageIndex === page ? 'page' : undefined}
                >
                  {pageIndex + 1}
                </button>
              </span>
            )
          })}

          <button
            type="button"
            className="page-button"
            onClick={() => onPageChange(page + 1)}
            disabled={loading || page >= safeTotalPages - 1}
            aria-label="Next page"
          >
            <ChevronRight size={16} />
          </button>
          <button
            type="button"
            className="page-button"
            onClick={() => onPageChange(safeTotalPages - 1)}
            disabled={loading || page >= safeTotalPages - 1}
            aria-label="Last page"
          >
            <ChevronsRight size={16} />
          </button>
        </nav>
      )}
    </div>
  )
}
