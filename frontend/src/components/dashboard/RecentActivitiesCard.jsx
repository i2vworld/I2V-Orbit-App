import {
  Activity,
  ArrowRight,
  ChevronLeft,
  ChevronRight,
  LockKeyhole,
} from 'lucide-react'
import { Link } from 'react-router-dom'
import ErrorState from '../ErrorState'
import EmptyState from '../EmptyState'
import StatusPill from '../ui/StatusPill'
import DashboardCard from './DashboardCard'
import DashboardSkeleton from './DashboardSkeleton'
import { formatDate, formatNumber, initials } from '../../utils/format'

function activityLocation(row) {
  return row.territory || row.village || row.squad || row.unit || '—'
}

function activityLocationDetail(row) {
  return [
    row.village && row.territory ? row.village : null,
    row.squad || row.unit || null,
  ]
    .filter(Boolean)
    .join(' · ')
}

export default function RecentActivitiesCard({
  query,
  page,
  onPageChange,
  canView,
  activityMeta,
}) {
  const rows = query?.data?.content || []
  const total = query?.data?.totalElements ?? 0
  const totalPages = query?.data?.totalPages ?? 0
  const pageSize = query?.data?.size || 5
  const pageNumber = query?.data?.page ?? page
  const start = total > 0 && rows.length > 0 ? pageNumber * pageSize + 1 : 0
  const end = start > 0 ? Math.min(total, start + rows.length - 1) : 0
  const loading = query?.loading
  const error = query?.error
  const latestActivityDate = activityMeta?.latestDate

  const subtitle = latestActivityDate
    ? `Latest field activity feed · ${formatDate(latestActivityDate)}`
    : 'Latest field activity feed from dbo.GeneralActivities'

  return (
    <DashboardCard
      className="dash-activities-card"
      title="Recent activities"
      subtitle={subtitle}
      icon={Activity}
      actions={
        canView ? (
          <Link to="/activities" className="dash-link-button">
            View all
            <ArrowRight size={15} aria-hidden="true" />
          </Link>
        ) : null
      }
    >
      {!canView ? (
        <EmptyState
          icon={LockKeyhole}
          title="Activities are not available for your role"
          description="Your account does not include access to the field activities workspace."
        />
      ) : loading ? (
        <DashboardSkeleton rows={5} />
      ) : error ? (
        <ErrorState
          error={error}
          onRetry={query?.reload}
          compact
          title="Unable to load recent activities"
        />
      ) : !rows.length ? (
        <EmptyState
          icon={Activity}
          title="No recent activities"
          description="No field activities were recorded on the latest activity day."
        />
      ) : (
        <>
          <div className="dash-table-wrap">
            <table className="dash-table dash-activities-table">
              <thead>
                <tr>
                  <th scope="col">Employee</th>
                  <th scope="col">Activity</th>
                  <th scope="col">Location</th>
                  <th scope="col">Date</th>
                  <th scope="col">Status</th>
                </tr>
              </thead>
              <tbody>
                {rows.map((row) => {
                  const officerName = row.officerName || row.officerId || 'Field officer'
                  const activityTitle = row.kind || row.generalActivityValue || 'Field activity'
                  const activityDetail = [row.brands?.join(', '), row.crops?.join(', ')]
                    .filter(Boolean)
                    .join(' · ')
                  const location = activityLocation(row)
                  const locationDetail = activityLocationDetail(row)
                  const activityDate = row.activityDate
                    ? String(row.activityDate).slice(0, 10)
                    : ''
                  return (
                    <tr key={row.id || `${activityDate}-${officerName}-${activityTitle}`}>
                      <td data-label="Employee">
                        <div className="dash-person">
                          <span className="dash-avatar" aria-hidden="true">
                            {initials(officerName)}
                          </span>
                          <div className="dash-cell-main">
                            <strong>{officerName}</strong>
                            <small>{row.officerId || 'Field staff'}</small>
                          </div>
                        </div>
                      </td>
                      <td data-label="Activity">
                        <div className="dash-cell-main">
                          <strong>{activityTitle}</strong>
                          {activityDetail ? <small>{activityDetail}</small> : null}
                        </div>
                      </td>
                      <td data-label="Location">
                        <div className="dash-cell-main">
                          <span className="dash-cell-plain">{location}</span>
                          {locationDetail ? <small>{locationDetail}</small> : null}
                        </div>
                      </td>
                      <td data-label="Date">
                        <span className="dash-date">
                          {activityDate ? formatDate(activityDate) : '—'}
                        </span>
                      </td>
                      <td data-label="Status">
                        <StatusPill tone="success">Completed</StatusPill>
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>

          <footer className="dash-table-footer">
            <span className="dash-table-summary">
              Showing {formatNumber(start)}–{formatNumber(end)} of {formatNumber(total)}
            </span>
            <div className="dash-pager" aria-label="Recent activities pagination">
              <button
                type="button"
                className="dash-pager-button"
                aria-label="Previous page"
                disabled={loading || pageNumber <= 0}
                onClick={() => onPageChange(Math.max(0, pageNumber - 1))}
              >
                <ChevronLeft size={16} aria-hidden="true" />
              </button>
              <span className="dash-pager-status">
                Page {pageNumber + 1} of {Math.max(totalPages, 1)}
              </span>
              <button
                type="button"
                className="dash-pager-button"
                aria-label="Next page"
                disabled={loading || pageNumber + 1 >= totalPages}
                onClick={() => onPageChange(pageNumber + 1)}
              >
                <ChevronRight size={16} aria-hidden="true" />
              </button>
            </div>
          </footer>
        </>
      )}
    </DashboardCard>
  )
}
