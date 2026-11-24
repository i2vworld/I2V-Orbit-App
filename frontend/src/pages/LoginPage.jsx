import { useState } from 'react'
import { ArrowRight, Eye, EyeOff } from 'lucide-react'
import { Navigate, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'

function LoginLandscape() {
  return <div className="login-background" aria-hidden="true" />
}

export default function LoginPage() {
  const { isAuthenticated, login } = useAuth()
  const location = useLocation()
  const navigate = useNavigate()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [submitting, setSubmitting] = useState(false)

  const requestedPath = location.state?.from
  const destination =
    typeof requestedPath === 'string' &&
    requestedPath.startsWith('/') &&
    requestedPath !== '/login'
      ? requestedPath
      : '/'

  if (isAuthenticated) {
    return <Navigate to={destination} replace />
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    setError('')

    if (!username.trim() || !password) {
      setError('Enter your username and password.')
      return
    }

    setSubmitting(true)
    try {
      await login(username, password)
      navigate(destination, { replace: true })
    } catch {
      setError('Invalid username or password.')
      setPassword('')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="login-page">
      <LoginLandscape />

      <main className="login-card" aria-labelledby="login-title">
        <div className="login-lockup" aria-label="i2v GroundOps">
          <img src="/i2v-logo.png" alt="i2v" />
          <span className="login-lockup-divider" aria-hidden="true" />
          <span className="login-lockup-title">GroundOps</span>
        </div>

        <div className="login-heading">
          <span className="login-kicker">FIELD OPERATIONS PLATFORM</span>
          <h1 id="login-title">Welcome back</h1>
          <p className="login-subtitle">Sign in to continue to your workspace.</p>
        </div>

        <form className="login-form" onSubmit={handleSubmit} noValidate>
          <div className={`login-field ${error ? 'has-error' : ''}`}>
            <label htmlFor="login-username">Username <span>*</span></label>
            <input
              id="login-username"
              name="username"
              type="text"
              autoComplete="username"
              autoCapitalize="none"
              spellCheck="false"
              value={username}
              onChange={(event) => {
                setUsername(event.target.value)
                if (error) setError('')
              }}
            />
          </div>

          <div className={`login-field login-password-field ${error ? 'has-error' : ''}`}>
            <label htmlFor="login-password">Password <span>*</span></label>
            <input
              id="login-password"
              name="password"
              type={showPassword ? 'text' : 'password'}
              autoComplete="current-password"
              value={password}
              onChange={(event) => {
                setPassword(event.target.value)
                if (error) setError('')
              }}
            />
            <button
              type="button"
              className="login-password-toggle"
              onClick={() => setShowPassword((visible) => !visible)}
              aria-label={showPassword ? 'Hide password' : 'Show password'}
              aria-pressed={showPassword}
            >
              {showPassword ? <EyeOff size={17} /> : <Eye size={17} />}
            </button>
          </div>

          {error ? (
            <p className="login-error" role="alert" aria-live="polite">
              {error}
            </p>
          ) : null}

          <button type="submit" className="login-button">
            {submitting ? 'Signing in…' : <>Sign in <ArrowRight size={17} aria-hidden="true" /></>}
          </button>
        </form>

      </main>
    </div>
  )
}
