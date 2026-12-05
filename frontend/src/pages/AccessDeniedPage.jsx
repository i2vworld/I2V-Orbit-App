import { ArrowLeft, ShieldAlert } from 'lucide-react'
import { Link } from 'react-router-dom'

export default function AccessDeniedPage() {
  return (
    <section className="not-found">
      <span className="not-found-code">403</span>
      <div className="not-found-icon">
        <ShieldAlert size={30} />
      </div>
      <h1>Attendance is restricted</h1>
      <p>
        Your GroundOps account is signed in, but only GroundOps administrators can
        open the Attendance module.
      </p>
      <div className="not-found-actions">
        <Link to="/" className="button button-secondary">
          <ArrowLeft size={16} />
          Back to workspace
        </Link>
      </div>
    </section>
  )
}
