import { ArrowLeft, Check, Construction } from 'lucide-react'
import { Link } from 'react-router-dom'

export default function AttendanceFeaturePlaceholder({ title, description, icon, points }) {
  const Icon = icon || Construction
  return (
    <section className="placeholder-card is-attendance">
      <div className="placeholder-art">
        <span className="placeholder-ring" />
        <span className="placeholder-icon">
          <Icon size={32} />
        </span>
      </div>
      <div className="placeholder-copy">
        <span className="eyebrow">Attendance · planned</span>
        <h2>{title}</h2>
        <p>{description}</p>
        <ul className="planned-list">
          {points.map((point) => (
            <li key={point}>
              <Check size={15} />
              {point}
            </li>
          ))}
        </ul>
        <p className="placeholder-note">
          This tab is a placeholder. It has no connected controls in the initial release.
        </p>
        <Link to="/attendance" className="button button-secondary">
          <ArrowLeft size={16} />
          Back to Attendance
        </Link>
      </div>
    </section>
  )
}
