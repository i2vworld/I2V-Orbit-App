import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { authApi } from '../api/client'
import { saveAuthSession } from '../auth/session'
import { clearSsoPending, readSsoCallback } from '../auth/sso'

export default function SsoCallbackPage() {
  const started = useRef(false)
  const [error, setError] = useState('')

  useEffect(() => {
    if (started.current) return
    started.current = true

    const callback = readSsoCallback()
    if (callback.error) {
      clearSsoPending()
      setError(
        callback.errorDescription || 'GroundOps SSO did not authorize this sign-in.',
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
        setError(err?.message || 'GroundOps SSO sign-in could not be completed.')
      })
  }, [])

  return (
    <div className="login-page">
      <div className="login-background" aria-hidden="true" />
      <main className="login-card" aria-labelledby="sso-callback-title">
        <div className="login-lockup" aria-label="i2v GroundOps">
          <img src="/i2v-logo.png" alt="i2v" />
          <span className="login-lockup-divider" aria-hidden="true" />
          <span className="login-lockup-title">GroundOps</span>
        </div>
        <div className="login-heading">
          <span className="login-kicker">FIELD OPERATIONS PLATFORM</span>
          <h1 id="sso-callback-title">
            {error ? 'Sign-in failed' : 'Completing sign-in'}
          </h1>
          <p className="login-subtitle">
            {error
              ? 'GroundOps SSO could not complete the sign-in.'
              : 'Please wait while we connect your GroundOps session.'}
          </p>
        </div>
        {error ? (
          <>
            <p className="login-callback-error" role="alert" aria-live="polite">
              {error}
            </p>
            <Link className="login-button login-button-secondary" to="/login">
              Return to sign in
            </Link>
          </>
        ) : null}
      </main>
    </div>
  )
}
