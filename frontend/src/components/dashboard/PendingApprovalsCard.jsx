import { useEffect, useState } from 'react'
import {
  ArrowRight,
  CalendarDays,
  CheckCircle2,
  ChevronRight,
  Clock3,
  Package,
  Receipt,
} from 'lucide-react'
import { Link } from 'react-router-dom'
import ErrorState from '../ErrorState'
import EmptyState from '../EmptyState'
import StatusPill from '../ui/StatusPill'
import DashboardCard from './DashboardCard'
import DashboardSkeleton from './DashboardSkeleton'
import { formatDate, formatNumber } from '../../utils/format'

const TYPE_ICONS = {
  leave: CalendarDays,
  expense: Receipt,
  supplies: Package,
}

export default function PendingApprovalsCard({ combined, loading, error, onRetry }) {
  const [expanded, setExpanded] = useState(false)
  const items = combined?.items || []
  const totalCount = combined?.count || 0
  const categories = combined?.categories || []
  const activeTypeCount = categories.filter((category) => category.count > 0).length
  const visibleItems = expanded ? items : items.slice(0, 5)
  const hasMore = items.length > 5

  useEffect(() => {
    setExpanded(false)
  }, [items.length])

  const subtitle = loading
    ? 'Loading pending approvals…'
    : totalCount > 0
      ? `${formatNumber(totalCount)} pending across ${activeTypeCount} request type${
          activeTypeCount === 1 ? '' : 's'
        }`
      : 'Approval queues'

  const headerAction = loading || error
    ? null
    : hasMore
      ? (
          <button
            type="button"
            className="dash-link-button"
            aria-expanded={expanded}
            onClick={() => setExpanded((current) => !current)}
          >
            {expanded ? 'Show less' : 'View all'}
          </button>
        )
      : items[0]?.to
        ? (
            <Link to={items[0].to} className="dash-link-button">
              View all
              <ArrowRight size={15} aria-hidden="true" />
            </Link>
          )
        : null

  return (
    <DashboardCard
      className="dash-approvals-card"
      title="Pending approvals"
      subtitle={subtitle}
      icon={Clock3}
      actions={headerAction}
    >
      {loading ? (
        <DashboardSkeleton rows={5} />
      ) : error ? (
        <ErrorState
          error={error}
          onRetry={onRetry}
          compact
          title="Unable to load pending approvals"
        />
      ) : !items.length ? (
        <EmptyState
          icon={CheckCircle2}
          title="No pending approvals"
          description="All approval queues are clear for your role right now."
        />
      ) : (
        <>
          <div className="dash-table-wrap">
            <table className="dash-table dash-approvals-table">
              <thead>
                <tr>
                  <th scope="col">Request Type</th>
                  <th scope="col">Requested By</th>
                  <th scope="col">Date</th>
                  <th scope="col">Action</th>
                </tr>
              </thead>
              <tbody>
                {visibleItems.map((item) => {
                  const Icon = TYPE_ICONS[item.typeKey] || Clock3
                  return (
                    <tr key={item.id}>
                      <td data-label="Request Type">
                        <div className="dash-request-type">
                          <span className="dash-type-icon" aria-hidden="true">
                            <Icon size={16} />
                          </span>
                          <div className="dash-cell-main">
                            <strong>{item.typeLabel}</strong>
                            {item.meta ? <small>{item.meta}</small> : null}
                          </div>
                        </div>
                      </td>
                      <td data-label="Requested By">
                        <div className="dash-cell-main">
                          <strong>{item.requester || 'Employee'}</strong>
                          <small className="dash-status-line">
                            <StatusPill tone="warning">
                              {item.statusLabel || 'Pending'}
                            </StatusPill>
                          </small>
                        </div>
                      </td>
                      <td data-label="Date">
                        <span className="dash-date">
                          {item.date ? formatDate(item.date) : '—'}
                        </span>
                      </td>
                      <td data-label="Action">
                        <Link
                          to={item.to || '/'}
                          className="dash-review-link"
                          aria-label={`Review ${item.typeLabel} from ${
                            item.requester || 'employee'
                          }`}
                        >
                          Review
                          <ChevronRight size={14} aria-hidden="true" />
                        </Link>
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>

          {expanded && items.length < totalCount ? (
            <p className="dash-table-note">
              Showing the latest {items.length} pending requests. Open each workflow to
              review the full queue.
            </p>
          ) : null}
        </>
      )}
    </DashboardCard>
  )
}
