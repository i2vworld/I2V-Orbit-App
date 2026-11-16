import { ArrowLeft, Construction } from 'lucide-react'
import { Link } from 'react-router-dom'
import PageHeader from '../components/PageHeader'

export default function ModulePlaceholderPage({ eyebrow, title, description, icon }) {
  const Icon = icon || Construction
  return (
    <>
      <PageHeader
        eyebrow={eyebrow}
        title={title}
        description="This module is visible for navigation but is not part of the initial attendance release."
        actions={<span className="module-chip is-muted">Coming soon</span>}
      />
      <section className="placeholder-card">
        <div className="placeholder-art">
          <span className="placeholder-ring" />
          <span className="placeholder-icon">
            <Icon size={32} />
          </span>
        </div>
        <div className="placeholder-copy">
          <span className="eyebrow">Planned module</span>
          <h2>{title} is not available yet</h2>
          <p>{description}</p>
          <p>
            The current release focuses on the attendance workspace only. No placeholder
            controls in this module read from or write to the database.
          </p>
          <Link to="/attendance" className="button button-primary">
            <ArrowLeft size={16} />
            Go to Attendance
          </Link>
        </div>
      </section>
    </>
  )
}
