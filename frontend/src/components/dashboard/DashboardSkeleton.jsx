/** Reusable calm loading skeletons for dashboard cards and tables. */
export default function DashboardSkeleton({ rows = 4, variant = 'rows' }) {
  if (variant === 'chart') {
    return (
      <div className="dash-skeleton-chart" aria-label="Loading chart" role="status">
        <span className="skeleton dash-skeleton-chart-area" />
        <div className="dash-skeleton-chart-axis">
          {Array.from({ length: 6 }).map((_, index) => (
            <span className="skeleton" key={index} />
          ))}
        </div>
      </div>
    )
  }
  if (variant === 'donut') {
    return (
      <div className="dash-skeleton-donut" aria-label="Loading attendance breakdown" role="status">
        <span className="skeleton dash-skeleton-ring" />
        <div className="dash-skeleton-legend">
          {Array.from({ length: 3 }).map((_, index) => (
            <span className="skeleton" key={index} />
          ))}
        </div>
      </div>
    )
  }
  if (variant === 'metrics') {
    return (
      <div className="dash-skeleton-metrics" aria-label="Loading field operations" role="status">
        {Array.from({ length: 3 }).map((_, index) => (
          <div className="dash-skeleton-metric" key={index}>
            <span className="skeleton" />
            <span className="skeleton" />
            <span className="skeleton" />
          </div>
        ))}
      </div>
    )
  }
  return (
    <div className="dash-skeleton-rows" aria-label="Loading data" role="status">
      {Array.from({ length: rows }).map((_, index) => (
        <div className="dash-skeleton-row" key={index}>
          <span className="skeleton dash-skeleton-avatar" />
          <span className="skeleton dash-skeleton-line" />
          <span className="skeleton dash-skeleton-line is-short" />
          <span className="skeleton dash-skeleton-line is-tiny" />
        </div>
      ))}
    </div>
  )
}
