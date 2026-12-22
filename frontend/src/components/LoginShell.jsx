import { ChartNoAxesCombined, MapPin, Users } from 'lucide-react'

const FEATURES = [
  {
    icon: Users,
    title: 'Manage Workforce',
    description: 'Attendance, teams and roles in one clear view.',
  },
  {
    icon: ChartNoAxesCombined,
    title: 'Track Performance',
    description: 'Live activity, demo and expense signals.',
  },
  {
    icon: MapPin,
    title: 'Drive Field Operations',
    description: 'Connected maps and field workflows.',
  },
]

/**
 * Shared split-screen authentication frame used by the sign-in page and the
 * SSO callback page. Authentication logic stays in the page components.
 */
export default function LoginShell({ labelledBy, children, minimal = false }) {
  return (
    <div className="login-page">
      <div className="login-background" aria-hidden="true">
        <img
          className="login-background-image"
          src="/login-field-hero.jpg?v=12"
          alt=""
          draggable="false"
        />
      </div>

      <svg
        className="login-decor"
        viewBox="0 0 1920 1080"
        preserveAspectRatio="none"
        aria-hidden="true"
      >
        <path
          d="M0 0 H 650 C 430 124, 195 268, 0 430 Z"
          fill="rgba(227, 24, 55, 0.075)"
        />
        <path
          d="M0 0 H 390 C 255 132, 120 238, 0 324 Z"
          fill="rgba(227, 24, 55, 0.055)"
        />
      </svg>

      <div className="login-shell">
        <section className="login-welcome" aria-labelledby="login-welcome-title">
          <div className="login-welcome-brand">
            <img
              className="login-welcome-logo"
              src="/i2v-logo.png"
              alt="I2V"
              draggable="false"
            />
            <span className="login-welcome-divider" aria-hidden="true" />
            <span className="login-welcome-wordmark" aria-label="Orbit">
              Orb
              <span className="orbit-wordmark-i">
                ı
                <span className="orbit-wordmark-i-dot" aria-hidden="true" />
              </span>
              t
            </span>
          </div>

          <div className="login-welcome-copy">
            <h1 id="login-welcome-title">
              <span className="login-welcome-line">Welcome to</span>
              <span className="login-welcome-line">
                <span className="login-welcome-red">Orbit.</span>
              </span>
            </h1>
            <p>
              Sign in to access your field operations dashboard and manage your
              workforce efficiently.
            </p>
          </div>

          <ul className="login-features" aria-label="I2V Orbit capabilities">
            {FEATURES.map((feature) => {
              const Icon = feature.icon
              return (
                <li className="login-feature" key={feature.title} title={feature.description}>
                  <span className="login-feature-icon" aria-hidden="true">
                    <Icon size={24} strokeWidth={2} />
                  </span>
                  <span className="login-feature-label">{feature.title}</span>
                  <span className="login-sr-only">{feature.description}</span>
                </li>
              )
            })}
          </ul>
        </section>

        <main
          className={`login-card ${minimal ? 'is-minimal' : ''}`.trim()}
          aria-labelledby={labelledBy}
        >
          {minimal ? null : (
            <div className="login-lockup" aria-label="I2V Orbit">
              <img src="/i2v-logo.png" alt="I2V" draggable="false" />
              <span className="login-lockup-divider" aria-hidden="true" />
              <span className="login-lockup-title">Orbit</span>
            </div>
          )}
          {children}
        </main>
      </div>
    </div>
  )
}
