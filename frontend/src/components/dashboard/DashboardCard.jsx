/**
 * Shared surface for dashboard cards: restrained border, 16px title, optional
 * icon, subtitle and header actions. Keeps spacing consistent across widgets.
 */
export default function DashboardCard({
  kicker,
  title,
  subtitle,
  icon: Icon,
  actions,
  children,
  className = '',
  bodyClassName = '',
  id,
}) {
  const hasHeader = Boolean(kicker || title || subtitle || actions)
  return (
    <section id={id} className={`dash-card ${className}`.trim()}>
      {hasHeader ? (
        <header className="dash-card-head">
          <div className="dash-card-heading">
            {kicker ? <span className="dash-card-kicker">{kicker}</span> : null}
            {title ? (
              <div className="dash-card-title-row">
                {Icon ? (
                  <span className="dash-card-icon" aria-hidden="true">
                    <Icon size={18} />
                  </span>
                ) : null}
                <h2 className="dash-card-title">{title}</h2>
              </div>
            ) : null}
            {subtitle ? <p className="dash-card-subtitle">{subtitle}</p> : null}
          </div>
          {actions ? <div className="dash-card-actions">{actions}</div> : null}
        </header>
      ) : null}
      <div className={`dash-card-body ${bodyClassName}`.trim()}>{children}</div>
    </section>
  )
}
