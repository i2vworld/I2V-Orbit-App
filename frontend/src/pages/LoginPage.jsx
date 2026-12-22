import { useEffect, useRef, useState } from 'react'
import {
  AlertCircle,
  ArrowRight,
  Eye,
  EyeOff,
  LockKeyhole,
  RefreshCw,
  User,
} from 'lucide-react'
import { Navigate, useLocation, useNavigate } from 'react-router-dom'
import LoginShell from '../components/LoginShell'
import { useAuth } from '../context/AuthContext'

export default function LoginPage() {
  const { isAuthenticated, login } = useAuth()
  const location = useLocation()
  const navigate = useNavigate()
  const usernameRef = useRef(null)
  const passwordRef = useRef(null)
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [error, setError] = useState('')
  const [fieldErrors, setFieldErrors] = useState({})
  const [submitting, setSubmitting] = useState(false)

  useEffect(() => {
    document.title = 'Sign in | I2V Orbit'
  }, [])

  const requestedPath = location.state?.from
  const destination =
    typeof requestedPath === 'string' &&
    requestedPath.startsWith('/') &&
    requestedPath !== '/login' &&
    requestedPath !== '/callback'
      ? requestedPath
      : '/'
  if (isAuthenticated) {
    return <Navigate to={destination} replace />
  }

  const clearError = () => {
    if (error) setError('')
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    setError('')

    const nextFieldErrors = {}
    if (!username.trim()) nextFieldErrors.username = 'Username is required.'
    if (!password) nextFieldErrors.password = 'Password is required.'
    if (Object.keys(nextFieldErrors).length) {
      setFieldErrors(nextFieldErrors)
      setError('Enter your username and password.')
      if (nextFieldErrors.username) usernameRef.current?.focus()
      else passwordRef.current?.focus()
      return
    }

    setFieldErrors({})
    setSubmitting(true)
    try {
      await login(username, password)
      navigate(destination, { replace: true })
    } catch {
      setError('Invalid username or password.')
      setPassword('')
      passwordRef.current?.focus()
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <LoginShell labelledBy="login-welcome-title" minimal>
      {error ? (
        <div
          className="login-callback-error login-alert"
          id="login-error"
          role="alert"
          aria-live="polite"
        >
          <AlertCircle size={17} aria-hidden="true" />
          <span>{error}</span>
        </div>
      ) : null}

      <form
        className="login-form"
        onSubmit={handleSubmit}
        noValidate
        autoComplete="off"
        aria-label="Sign in"
      >
        <div
          className={`login-form-field ${
            fieldErrors.username || error ? 'has-error' : ''
          }`}
        >
          <label className="login-field-label" htmlFor="username">
            Username <span className="login-required" aria-hidden="true">*</span>
          </label>
          <div className="login-input-wrap">
            <User className="login-input-icon" size={18} aria-hidden="true" />
            <input
              ref={usernameRef}
              id="username"
              name="username"
              type="text"
              placeholder="Enter your username"
              autoComplete="off"
              autoCapitalize="none"
              spellCheck="false"
              value={username}
              onChange={(event) => {
                setUsername(event.target.value)
                clearError()
                if (fieldErrors.username) {
                  setFieldErrors((current) => ({ ...current, username: '' }))
                }
              }}
              aria-invalid={Boolean(fieldErrors.username || error)}
              aria-describedby={
                fieldErrors.username
                  ? 'username-error'
                  : error
                    ? 'login-error'
                    : undefined
              }
            />
          </div>
          {fieldErrors.username ? (
            <span className="login-field-error" id="username-error">
              {fieldErrors.username}
            </span>
          ) : null}
        </div>

        <div
          className={`login-form-field ${
            fieldErrors.password || error ? 'has-error' : ''
          }`}
        >
          <label className="login-field-label" htmlFor="password">
            Password <span className="login-required" aria-hidden="true">*</span>
          </label>
          <div className="login-input-wrap login-input-wrap-password">
            <LockKeyhole className="login-input-icon" size={18} aria-hidden="true" />
            <input
              ref={passwordRef}
              id="password"
              name="password"
              type={showPassword ? 'text' : 'password'}
              placeholder="Enter your password"
              autoComplete="new-password"
              value={password}
              onChange={(event) => {
                setPassword(event.target.value)
                clearError()
                if (fieldErrors.password) {
                  setFieldErrors((current) => ({ ...current, password: '' }))
                }
              }}
              aria-invalid={Boolean(fieldErrors.password || error)}
              aria-describedby={
                fieldErrors.password
                  ? 'password-error'
                  : error
                    ? 'login-error'
                    : undefined
              }
            />
            <button
              type="button"
              className="login-password-toggle"
              onClick={() => setShowPassword((visible) => !visible)}
              aria-label={showPassword ? 'Hide password' : 'Show password'}
              aria-pressed={showPassword}
            >
              {showPassword ? <EyeOff size={18} /> : <Eye size={18} />}
            </button>
          </div>
          {fieldErrors.password ? (
            <span className="login-field-error" id="password-error">
              {fieldErrors.password}
            </span>
          ) : null}
        </div>

        <button
          type="submit"
          className="login-button login-button-admin"
          disabled={submitting}
          aria-busy={submitting}
        >
          {submitting ? (
            <>
              <RefreshCw className="login-spinner" size={17} aria-hidden="true" />
              <span>Signing in…</span>
            </>
          ) : (
            <>
              <span>Sign in</span>
              <ArrowRight size={17} aria-hidden="true" />
            </>
          )}
        </button>
      </form>
    </LoginShell>
  )
}
