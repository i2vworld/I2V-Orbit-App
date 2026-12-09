import {
  Activity,
  ArrowRight,
  CalendarCheck2,
  CheckCircle2,
  ClipboardList,
  Clock3,
  Database,
  Fingerprint,
  LockKeyhole,
  Map,
  Package,
  PlayCircle,
  Receipt,
  ShieldCheck,
  Users,
} from 'lucide-react'
import { Link } from 'react-router-dom'
import AnimatedNumber from '../components/AnimatedNumber'
import ErrorState from '../components/ErrorState'
import { isAdminRole, canViewFieldModules } from '../auth/roles'
import { activitiesApi, attendanceApi } from '../api/client'
import { useAuth } from '../context/AuthContext'
import { useMeta } from '../context/MetaContext'
import { useApiQuery } from '../hooks/useApiQuery'
import { formatDate, formatNumber, formatPercent } from '../utils/format'

const LIVE_MODULES = [
  {
    title: 'Attendance',
    description: 'Daily records, hierarchy drill-down, employee filters and exports.',
    to: '/attendance',
    icon: Fingerprint,
    tone: 'teal',
  },
  {
    title: 'Activities',
    description: 'Field activity feed with database photos, reach and analysis.',
    to: '/activities',
    icon: Activity,
    tone: 'blue',
  },
  {
    title: 'Demo',
    description: 'Demo coverage, efficacy and product performance by territory.',
    to: '/demo',
    icon: PlayCircle,
    tone: 'rose',
  },
  {
    title: 'Maps',
    description: 'Geographic activity map with spend, reach and territory filters.',
    to: '/map',
    icon: Map,
    tone: 'amber',
  },
  {
    title: 'Expense',
    description: 'Tracked field spend, approval pipeline and top claimant analysis.',
    to: '/expense',
    icon: Receipt,
    tone: 'rose',
  },
  {
    title: 'Admin',
    description: 'User directory, roles, products, geo, lookups and saved changes.',
    to: '/admin',
    icon: ShieldCheck,
    tone: 'violet',
  },
]

const PLANNED_MODULES = [
  { title: 'HO Supplies', to: '/hr-supplies', icon: Package },
]

function StatCard({ icon: Icon, label, value, note, tone, loading, isRange = false }) {
  return (
    <article className={`home-stat-card tone-${tone}`}>
      <span className="home-stat-icon"><Icon size={18} /></span>
      <span className="home-stat-label">{label}</span>
      {loading ? (
        <span className="skeleton skeleton-value" aria-label={`Loading ${label}`} />
      ) : (
        <strong className={isRange ? 'is-date-range' : undefined}>
          {typeof value === 'number' ? (
            <AnimatedNumber value={value} format={formatNumber} />
          ) : (
            value || '-'
          )}
        </strong>
      )}
      <span className="home-stat-note">{note}</span>
    </article>
  )
}

export default function HomePage() {
  const { user } = useAuth()
  const canViewAdmin = isAdminRole(user?.role)
  const canViewFieldData = canViewFieldModules(user?.role)
  const canViewAttendance = true
  const { meta, loading: metaLoading, error: metaError, reload: reloadMeta } = useMeta()
  const activityMetaQuery = useApiQuery(
    (signal) => activitiesApi.meta(signal),
    [],
    { enabled: canViewFieldData },
  )
  const activityMeta = activityMetaQuery.data

  const summaryQuery = useApiQuery(
    (signal) => attendanceApi.summary({}, signal),
    [],
    { enabled: canViewAttendance },
  )
  const summary = summaryQuery.data
  const presentPercent = summary?.presentPercent || 0
  const visibleModules = LIVE_MODULES.filter((module) => {
    if (module.to === '/admin') return canViewAdmin
    if (
      module.to === '/expense' ||
      module.to === '/activities' ||
      module.to === '/demo'
    ) {
      return canViewFieldData
    }
    return true
  })

  if (!canViewAttendance) {
    return (
      <div className="home-overview">
        <section className="home-hero-v2">
          <div className="home-hero-copy">
            <span className="home-kicker"><span /> GroundOps workspace</span>
            <h1>
              Welcome to
              <br />
              <em>GroundOps.</em>
            </h1>
            <p>
              You are signed in with your employee account. Choose a workspace module
              available to you from the sidebar.
            </p>
            <div className="home-hero-actions">
              {canViewFieldData ? (
                <Link to="/activities" className="home-primary-link">
                  Explore activities <ArrowRight size={17} />
                </Link>
              ) : (
                <Link to="/attendance" className="home-primary-link">
                  Open attendance <ArrowRight size={17} />
                </Link>
              )}
              {canViewFieldData ? (
                <Link to="/expense" className="home-secondary-link">
                  Open expense
                </Link>
              ) : (
                <Link to="/hr-supplies" className="home-secondary-link">
                  Open HO supplies
                </Link>
              )}
            </div>
          </div>

          <div className="home-snapshot-card" aria-label="Workspace access">
            <div className="home-snapshot-heading">
              <div>
                <span className="home-section-kicker">Workspace access</span>
                <h2>Signed in successfully</h2>
              </div>
              <span className="home-live-badge"><i /> Active</span>
            </div>
            <div className="home-snapshot-main">
              <div className="home-snapshot-copy">
                <strong>Your account is active</strong>
                <p>
                  Attendance is restricted to GroundOps administrators. Modules available
                  to your account are shown in the sidebar.
                </p>
              </div>
            </div>
          </div>
        </section>

        <section id="workspace-modules" className="home-section-block">
          <div className="home-section-heading">
            <div>
              <span className="home-section-kicker">Available now</span>
              <h2>Explore your workspace</h2>
            </div>
            <span className="home-section-note">Connected to GroundOps Azure SQL</span>
          </div>
          <div className="home-module-grid">
            {visibleModules.map((module) => {
              const Icon = module.icon
              return (
                <Link className={`home-module-card tone-${module.tone}`} to={module.to} key={module.to}>
                  <div className="home-module-top">
                    <span className="home-module-icon"><Icon size={19} /></span>
                    <span className="home-module-status"><i /> Live</span>
                  </div>
                  <h3>{module.title}</h3>
                  <p>{module.description}</p>
                  <span className="home-module-link">Open module <ArrowRight size={15} /></span>
                </Link>
              )
            })}
          </div>
        </section>

        <section className="home-pending-panel">
          <div className="home-section-heading">
            <div>
              <span className="home-section-kicker">On the roadmap</span>
              <h2>More modules coming next</h2>
            </div>
            <span className="home-pending-count">{PLANNED_MODULES.length} planned</span>
          </div>
          <div className="home-pending-grid">
            {PLANNED_MODULES.map((module) => {
              const Icon = module.icon
              return (
                <Link className="home-pending-card" to={module.to} key={module.to}>
                  <span className="home-pending-icon"><Icon size={17} /></span>
                  <span><strong>{module.title}</strong><small>Coming soon</small></span>
                  <ArrowRight size={15} />
                </Link>
              )
            })}
          </div>
        </section>
      </div>
    )
  }

  return (
    <div className="home-overview">
      <section className="home-hero-v2">
        <div className="home-hero-copy">
          <span className="home-kicker"><span /> GroundOps workspace</span>
          <h1>
            Your operations,
            <br />
            <em>in focus.</em>
          </h1>
          <p>
            {canViewFieldData
              ? 'Attendance, field activity, demos, expenses and administration—one connected workspace powered by your existing GroundOps data.'
              : 'Attendance, maps and administration—one connected workspace powered by your existing GroundOps data.'}
          </p>
          <div className="home-hero-actions">
            <a href="#workspace-modules" className="home-primary-link">
              Explore workspace <ArrowRight size={17} />
            </a>
            <Link to="/attendance" className="home-secondary-link">
              Open attendance
            </Link>
          </div>
          {meta?.latestDate ? (
            <div className="home-latest-date">
              <CalendarCheck2 size={15} />
              Latest attendance: <strong>{formatDate(meta.latestDate)}</strong>
            </div>
          ) : null}
        </div>

        <div className="home-snapshot-card" aria-label="Latest attendance snapshot">
          <div className="home-snapshot-heading">
            <div>
              <span className="home-section-kicker">Attendance snapshot</span>
              <h2>{meta?.latestDate ? formatDate(meta.latestDate) : 'Latest recorded day'}</h2>
            </div>
            <span className="home-live-badge"><i /> Live data</span>
          </div>

          {metaError && !meta ? (
            <ErrorState error={metaError} onRetry={reloadMeta} compact title="Database unavailable" />
          ) : (
            <>
              <div className="home-snapshot-main">
                <div
                  className="home-rate-ring"
                  style={{ '--home-rate': `${summary?.presentPercent || 0}%` }}
                >
                  <div>
                    {summaryQuery.loading && !summary ? '—' : formatPercent(presentPercent)}
                    <small>present</small>
                  </div>
                </div>
                <div className="home-snapshot-copy">
                  <strong>
                    {summaryQuery.loading && !summary
                      ? 'Loading attendance summary…'
                      : `${formatNumber(summary?.presentCount)} present records`}
                  </strong>
                  <p>
                    {summaryQuery.loading && !summary
                      ? 'Reading the latest day from Azure SQL.'
                      : `${formatNumber(summary?.employeeCount)} unique employees · ${formatNumber(summary?.recordCount)} records`}
                  </p>
                  {summary && !summaryQuery.loading ? (
                    <div className="home-snapshot-tags">
                      <span><CheckCircle2 size={13} /> {formatNumber(summary.presentCount)} present</span>
                      <span><Clock3 size={13} /> {formatNumber(summary.inProgressCount)} in progress</span>
                    </div>
                  ) : null}
                </div>
              </div>

              <div className="home-snapshot-foot">
                <span><Users size={14} /> {formatNumber(summary?.employeeCount)} employees</span>
                <span><ClipboardList size={14} /> {formatNumber(summary?.recordCount)} records</span>
                <span><ShieldCheck size={14} /> Attendance view</span>
              </div>
            </>
          )}
        </div>
      </section>

      <section className="home-stat-grid" aria-label="Workspace data summary">
        <StatCard
          icon={Database}
          label="Attendance records"
          value={meta?.recordCount}
          note="Stored employee-day records"
          tone="teal"
          loading={metaLoading && !meta}
        />
        <StatCard
          icon={Users}
          label="Employees"
          value={meta?.employeeCount}
          note="Distinct employee IDs"
          tone="blue"
          loading={metaLoading && !meta}
        />
        {canViewFieldData ? (
          <StatCard
            icon={Activity}
            label="Field activities"
            value={activityMeta?.totalRecords}
            note="Activities with source photos"
            tone="violet"
            loading={activityMetaQuery.loading && !activityMeta}
          />
        ) : null}
        <StatCard
          icon={CalendarCheck2}
          label="Attendance coverage"
          value={meta ? `${formatDate(meta.minDate)} – ${formatDate(meta.latestDate)}` : '—'}
          note="Earliest to latest recorded day"
          tone="amber"
          loading={metaLoading && !meta}
          isRange
        />
      </section>

      <section id="workspace-modules" className="home-section-block">
        <div className="home-section-heading">
          <div>
            <span className="home-section-kicker">Available now</span>
            <h2>Explore your workspace</h2>
          </div>
          <span className="home-section-note">Connected to GroundOps Azure SQL</span>
        </div>
        <div className="home-module-grid">
          {visibleModules.map((module) => {
            const Icon = module.icon
            return (
              <Link className={`home-module-card tone-${module.tone}`} to={module.to} key={module.to}>
                <div className="home-module-top">
                  <span className="home-module-icon"><Icon size={19} /></span>
                  <span className="home-module-status"><i /> Live</span>
                </div>
                <h3>{module.title}</h3>
                <p>{module.description}</p>
                <span className="home-module-link">Open module <ArrowRight size={15} /></span>
              </Link>
            )
          })}
        </div>
      </section>

      <section className="home-pending-panel">
        <div className="home-section-heading">
          <div>
            <span className="home-section-kicker">On the roadmap</span>
            <h2>More modules coming next</h2>
          </div>
          <span className="home-pending-count">{PLANNED_MODULES.length} planned</span>
        </div>
        <div className="home-pending-grid">
          {PLANNED_MODULES.map((module) => {
            const Icon = module.icon
            return (
              <Link className="home-pending-card" to={module.to} key={module.to}>
                <span className="home-pending-icon"><Icon size={17} /></span>
                <span><strong>{module.title}</strong><small>Coming soon</small></span>
                <ArrowRight size={15} />
              </Link>
            )
          })}
        </div>
      </section>

      <section className="home-data-note">
        <span className="home-data-icon"><LockKeyhole size={18} /></span>
        <div>
          <span className="home-section-kicker">Data &amp; access</span>
          <p>
            {canViewFieldData
              ? 'Attendance and activity records are viewed from the source database. Admin forms save user, role and catalog changes directly to Azure SQL.'
              : 'Attendance records are viewed from the source database. Admin forms save user, role and catalog changes directly to Azure SQL.'}
          </p>
        </div>
        {canViewAdmin ? (
          <Link to="/admin">Open Admin <ArrowRight size={15} /></Link>
        ) : null}
      </section>
    </div>
  )
}