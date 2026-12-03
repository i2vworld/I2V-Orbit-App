import { useEffect, useState } from 'react'
import { ArrowRight, Eye, EyeOff } from 'lucide-react'
import { Navigate, useLocation, useNavigate } from 'react-router-dom'
import { isAdminRole } from '../auth/roles'
import { beginSsoLogin } from '../auth/sso'
import { useAuth } from '../context/AuthContext'

export default function LoginPage() {
  const { isAuthenticated, user, logout, login } = useAuth()
  const location = useLocation()
  const navigate = useNavigate()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [ssoSubmitting, setSsoSubmitting] = useState(false)

  const requestedPath = location.state?.from
  const destination =
    typeof requestedPath === 'string' &&
    requestedPath.startsWith('/') &&
    requestedPath !== '/login' &&
    requestedPath !== '/callback'
      ? requestedPath
      : '/'
  const allowed = isAuthenticated && isAdminRole(user?.role)

  useEffect(() => {
    if (isAuthenticated && !allowed) {
      logout()
    }
  }, [allowed, isAuthenticated, logout])

  if (allowed) {
    return <Navigate to={destination} replace />
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    setError('')

    if (!username.trim() || !password) {
      setError('Enter your Admin username and password.')
      return
    }

    setSubmitting(true)
    try {
      await login(username, password)
      navigate(destination, { replace: true })
    } catch {
      setError('Invalid Admin username or password.')
      setPassword('')
    } finally {
      setSubmitting(false)
    }
  }

  const handleSsoLogin = async () => {
    setError('')
    setSsoSubmitting(true)
    try {
      await beginSsoLogin(destination)
    } catch (ssoError) {
      setError(ssoError?.message || 'GroundOps SSO could not be started.')
      setSsoSubmitting(false)
    }
  }

  return (
    <div className="login-page">
      <div className="login-background" aria-hidden="true" />

      <main className="login-card" aria-labelledby="login-title">
        <div className="login-lockup" aria-label="i2v GroundOps">
          <img src="/i2v-logo.png" alt="i2v" />
          <span className="login-lockup-divider" aria-hidden="true" />
          <span className="login-lockup-title">GroundOps</span>
        </div>

        <div className="login-heading">
          <span className="login-kicker">FIELD OPERATIONS PLATFORM</span>
          <h1 id="login-title">Welcome back</h1>
          <p className="login-subtitle">
            Sign in with GroundOps SSO, or use an Admin username and password.
          </p>
        </div>

        {error ? (
          <p className="login-callback-error" role="alert" aria-live="polite">
            {error}
          </p>
        ) : null}

        <button
          type="button"
          className="login-button login-sso-button"
          onClick={handleSsoLogin}
          disabled={ssoSubmitting}
        >
          {ssoSubmitting ? 'Connecting to SSO…' : (
            <>Sign in with GroundOps SSO <ArrowRight size={17} aria-hidden="true" /></>
          )}
        </button>

        <div className="login-divider" aria-hidden="true">
          <span>or use an Admin username</span>
        </div>

        <form className="login-form" onSubmit={handleSubmit} noValidate autoComplete="off">
          <div className={`login-field ${error ? 'has-error' : ''}`}>
            <label htmlFor="username">Username <span>*</span></label>
            <input
              id="username"
              type="text"
              autoComplete="off"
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
            <label htmlFor="password">Password <span>*</span></label>
            <input
              id="password"
              type={showPassword ? 'text' : 'password'}
              autoComplete="new-password"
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

          <button
            type="submit"
            className="login-button login-button-secondary"
            disabled={submitting}
          >
            {submitting ? 'Signing in…' : <>Sign in <ArrowRight size={17} aria-hidden="true" /></>}
          </button>
        </form>

        <p className="login-subtitle login-admin-note">
          GroundOps attendance access is limited to Admin and Administrator roles.
        </p>
      </main>
    </div>
  )
}
