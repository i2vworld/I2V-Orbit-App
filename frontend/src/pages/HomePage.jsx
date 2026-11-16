import {
  ArrowRight,
  CalendarCheck2,
  CheckCircle2,
  ClipboardList,
  Clock3,
  Database,
  Layers3,
  MapPin,
  ShieldCheck,
  Users,
} from 'lucide-react'
import { Link } from 'react-router-dom'
import ErrorState from '../components/ErrorState'
import { attendanceApi } from '../api/client'
import { useMeta } from '../context/MetaContext'
import { useApiQuery } from '../hooks/useApiQuery'
import { formatDate, formatNumber, formatPercent } from '../utils/format'

export default function HomePage() {
  const { meta, loading: metaLoading, error: metaError, reload: reloadMeta } = useMeta()
  const summaryQuery = useApiQuery(
    (signal) =>
      attendanceApi.summary(
        { startDate: meta?.latestDate, endDate: meta?.latestDate },
        signal,
      ),
    [meta?.latestDate],
    { enabled: Boolean(meta?.latestDate) },
  )
  const summary = summaryQuery.data
  const presentPercent = summary?.presentPercent || 0

  return (
    <div className="home-page">
      <section className="home-hero">
        <div className="hero-copy">
          <span className="eyebrow">Attendance management</span>
          <h1>
            Every field team,
            <br />
            <span>accounted for.</span>
          </h1>
          <p>
            Explore stored attendance across units, squads and territories. This initial
            release views the existing SQL Server data — no records are edited, created
            or removed.
          </p>
          <div className="hero-actions">
            <Link to="/attendance" className="button button-primary button-large">
              Open attendance
              <ArrowRight size={17} />
            </Link>
            {meta && (
              <span className="hero-date">
                <CalendarCheck2 size={15} />
                Latest recorded day: {formatDate(meta.latestDate)}
              </span>
            )}
          </div>
        </div>

        <div className="hero-snapshot" aria-label="Latest attendance snapshot">
          <div className="hero-snapshot-top">
            <div>
              <span className="eyebrow">Latest recorded day</span>
              <strong>{meta?.latestDate ? formatDate(meta.latestDate) : 'Loading…'}</strong>
            </div>
          </div>

          {metaError && !meta ? (
            <ErrorState
              error={metaError}
              onRetry={reloadMeta}
              compact
              title="Database unavailable"
            />
          ) : (
            <>
              <div className="hero-rate">
                <div
                  className="rate-donut"
                  style={{
                    background: `conic-gradient(var(--green-600) ${presentPercent}%, #dfe9da ${presentPercent}% 100%)`,
                  }}
                >
                  <div className="rate-donut-inner">
                    <strong>{summaryQuery.loading && !summary ? '—' : formatPercent(presentPercent)}</strong>
                    <span>present</span>
                  </div>
                </div>
                <div className="hero-rate-copy">
                  <strong>
                    {summaryQuery.loading && !summary
                      ? 'Loading snapshot'
                      : `${formatNumber(summary?.presentCount)} present records`}
                  </strong>
                  <span>
                    {formatNumber(summary?.employeeCount)} unique employees across{' '}
                    {formatNumber(summary?.recordCount)} records.
                  </span>
                  <div className="hero-mini-stats">
                    <span>
                      <CheckCircle2 size={14} /> {formatNumber(summary?.presentCount)} present
                    </span>
                    <span>
                      <Clock3 size={14} /> {formatNumber(summary?.inProgressCount)} in progress
                    </span>
                  </div>
                </div>
              </div>
              <div className="hero-snapshot-foot">
                <span>
                  <Users size={14} />
                  {formatNumber(summary?.employeeCount)} employees
                </span>
                <span>
                  <ClipboardList size={14} />
                  {formatNumber(summary?.recordCount)} records
                </span>
                <span>
                  <ShieldCheck size={14} />
                  Snapshot only
                </span>
              </div>
            </>
          )}
        </div>
      </section>

      {metaLoading && !meta ? (
        <div className="home-stats" aria-label="Loading database summary">
          {[0, 1, 2, 3].map((item) => (
            <div className="stat-card" key={item}>
              <span className="skeleton skeleton-text is-short" />
              <span className="skeleton skeleton-value" />
              <span className="skeleton skeleton-text" style={{ width: '65%' }} />
            </div>
          ))}
        </div>
      ) : meta ? (
        <section className="home-stats" aria-label="Database summary">
          <div className="stat-card">
            <span className="stat-icon is-green">
              <Database size={17} />
            </span>
            <span className="stat-label">Stored records</span>
            <strong>{formatNumber(meta.recordCount)}</strong>
            <span className="stat-note">One row per attendance record</span>
          </div>
          <div className="stat-card">
            <span className="stat-icon is-blue">
              <Users size={17} />
            </span>
            <span className="stat-label">Unique employees</span>
            <strong>{formatNumber(meta.employeeCount)}</strong>
            <span className="stat-note">Counted by employee ID</span>
          </div>
          <div className="stat-card">
            <span className="stat-icon is-amber">
              <CalendarCheck2 size={17} />
            </span>
            <span className="stat-label">Data coverage</span>
            <strong className="stat-value-small">
              {formatDate(meta.minDate)} – {formatDate(meta.latestDate)}
            </strong>
            <span className="stat-note">Latest available day</span>
          </div>
          <div className="stat-card">
            <span className="stat-icon is-slate">
              <ClipboardList size={17} />
            </span>
            <span className="stat-label">Stored statuses</span>
            <strong>{formatNumber(meta.statuses?.length)}</strong>
            <span className="stat-note">Including “Not marked”</span>
          </div>
        </section>
      ) : null}

      <div className="home-columns">
        <section className="home-panel home-workspace-panel">
          <div className="home-panel-header">
            <div>
              <span className="eyebrow">Workspace</span>
              <h2>Your attendance workspace</h2>
            </div>
            <span className="module-chip is-green">
              <span className="status-dot is-ok" />
              Available now
            </span>
          </div>
          <p className="home-panel-lede">
            Start with the latest day, or choose any date range. Drill from a unit into its
            squads, select a territory, then filter the employee records.
          </p>
          <div className="home-feature-grid">
            <Link to="/attendance" className="home-feature-card is-primary">
              <span className="feature-icon">
                <Layers3 size={20} />
              </span>
              <div>
                <strong>Attendance explorer</strong>
                <p>Hierarchy, snapshot, territory tiles and records.</p>
              </div>
              <ArrowRight size={17} />
            </Link>
            <div className="home-feature-card is-muted">
              <span className="feature-icon">
                <MapPin size={20} />
              </span>
              <div>
                <strong>Territory focus</strong>
                <p>Select a territory to narrow the snapshot and table.</p>
              </div>
            </div>
            <div className="home-feature-card is-muted">
              <span className="feature-icon">
                <ClipboardList size={20} />
              </span>
              <div>
                <strong>Record-level detail</strong>
                <p>Punch times, duration, status and hierarchy context.</p>
              </div>
            </div>
          </div>
          <div className="home-coming-soon">
            <span>More modules</span>
            <p>
              Expense, HR Supplies, Activities, Demo, Map and Admin are visible in the
              sidebar and marked as coming soon.
            </p>
          </div>
        </section>

        <section className="home-panel home-hierarchy-panel">
          <div className="home-panel-header">
            <div>
              <span className="eyebrow">How it works</span>
              <h2>Follow the hierarchy</h2>
            </div>
          </div>
          <ol className="hierarchy-steps">
            <li>
              <span className="step-number">01</span>
              <div>
                <strong>Unit</strong>
                <p>Choose a unit on the left to see its squads and counts.</p>
              </div>
            </li>
            <li>
              <span className="step-number">02</span>
              <div>
                <strong>Squad</strong>
                <p>Select a squad to reveal its territories as tiles.</p>
              </div>
            </li>
            <li>
              <span className="step-number">03</span>
              <div>
                <strong>Territory & employees</strong>
                <p>Pick a territory to focus the snapshot, filters and record table.</p>
              </div>
            </li>
          </ol>
          <div className="hierarchy-note-card">
            <ShieldCheck size={18} />
            <p>
              Employee counts are unique employees. Present and absent values are record
              counts, so an employee can contribute more than once across a date range.
            </p>
          </div>
        </section>
      </div>

      <section className="data-integrity-card">
        <div>
          <span className="eyebrow">Data integrity</span>
          <h2>Built around the existing database</h2>
          <p>
            The application validates the real schema at startup and uses parameterized
            queries. It never creates, edits, deletes or re-imports attendance records.
          </p>
        </div>
        <ul>
          <li>
            <CheckCircle2 size={15} /> Exact legacy table and column names
          </li>
          <li>
            <CheckCircle2 size={15} /> <code>ddl-auto=validate</code>
          </li>
          <li>
            <CheckCircle2 size={15} /> Local CORS allow-list
          </li>
          <li>
            <CheckCircle2 size={15} /> No write operations
          </li>
        </ul>
      </section>
    </div>
  )
}
