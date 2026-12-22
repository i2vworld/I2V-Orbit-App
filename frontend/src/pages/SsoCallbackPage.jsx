import { useEffect, useRef, useState } from 'react'
import { AlertCircle, ArrowRight, Shield } from 'lucide-react'
import { Link } from 'react-router-dom'
import { authApi } from '../api/client'
import { saveAuthSession } from '../auth/session'
import { clearSsoPending, readSsoCallback } from '../auth/sso'
import LoginShell from '../components/LoginShell'

export default function SsoCallbackPage() {
  const started = useRef(false)
  const [error, setError] = useState('')

  useEffect(() => {
    if (started.current) return
    started.current = true
    document.title = 'Signing in | I2V Orbit'

    const callback = readSsoCallback()
    if (callback.error) {
      clearSsoPending()
      setError(
        callback.errorDescription || 'I2V Orbit SSO did not authorize this sign-in.',
      )
      return
    }
    if (!callback.code || !callback.verifier) {
      clearSsoPending()
      setError('The SSO callback is missing its authorization code or verifier.')
      return
    }
    if (!callback.expectedState || callback.state !== callback.expectedState) {
      clearSsoPending()
      setError('The SSO state check failed. Please start the sign-in again.')
      return
    }

    authApi
      .ssoExchange({
        code: callback.code,
        codeVerifier: callback.verifier,
        redirectUri: callback.redirectUri,
      })
      .then((session) => {
        const target =
          callback.returnTo?.startsWith('/') &&
          !callback.returnTo.startsWith('//') &&
          !callback.returnTo.startsWith('/login') &&
          !callback.returnTo.startsWith('/callback')
            ? callback.returnTo
            : '/'
        clearSsoPending()
        saveAuthSession(session)
        window.location.replace(target)
      })
      .catch((err) => {
        clearSsoPending()
        setError(err?.message || 'I2V Orbit SSO sign-in could not be completed.')
      })
  }, [])

  return (
    <LoginShell labelledBy="sso-callback-title">
      <div className="login-heading">
        <span className="login-kicker">I2V ORBIT</span>
        <h1 id="sso-callback-title">
          {error ? 'Sign-in failed' : 'Completing sign-in'}
        </h1>
        <p className="login-subtitle">
          {error
            ? 'I2V Orbit SSO could not complete the sign-in.'
            : 'Please wait while we connect your I2V Orbit session.'}
        </p>
      </div>

      {error ? (
        <>
          <div className="login-callback-error login-alert" role="alert" aria-live="polite">
            <AlertCircle size={17} aria-hidden="true" />
            <span>{error}</span>
          </div>
          <Link className="login-button login-button-admin" to="/login">
            <span>Return to sign in</span>
            <ArrowRight size={17} aria-hidden="true" />
          </Link>
        </>
      ) : (
        <div className="login-sso-loading" role="status" aria-live="polite">
          <span className="login-sso-spinner" aria-hidden="true" />
          <span>Connecting your I2V Orbit session…</span>
        </div>
      )}

      <p className="login-security-note">
        <Shield size={16} aria-hidden="true" />
        <span>
          Employee access uses I2V Orbit SSO. The Admin form is for administrators only.
        </span>
      </p>
    </LoginShell>
  )
}
