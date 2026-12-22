import { ArrowRight, Compass } from 'lucide-react'
import { Link } from 'react-router-dom'

export default function NotFoundPage() {
  return (
    <section className="not-found">
      <span className="not-found-code">404</span>
      <div className="not-found-icon">
        <Compass size={30} />
      </div>
      <h1>This page is not on the route map</h1>
      <p>The page you requested does not exist in the I2V Orbit workspace.</p>
      <div className="not-found-actions">
        <Link to="/" className="button button-secondary">
          Go home
        </Link>
        <Link to="/attendance" className="button button-primary">
          Open attendance
          <ArrowRight size={16} />
        </Link>
      </div>
    </section>
  )
}
