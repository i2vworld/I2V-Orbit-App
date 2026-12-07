const localDevelopment =
  typeof window !== 'undefined' &&
  (import.meta.env.DEV ||
    window.location.hostname === 'localhost' ||
    window.location.hostname === '127.0.0.1')
const browserOrigin =
  typeof window === 'undefined' ? 'http://localhost:8080' : window.location.origin
const SSO_ISSUER = (
  import.meta.env.VITE_SSO_ISSUER ||
  (localDevelopment ? 'http://localhost:8080' : browserOrigin)
).replace(/\/+$/, '')
const SSO_CLIENT_ID = import.meta.env.VITE_SSO_CLIENT_ID || 'groundops'
const SSO_REDIRECT_URI =
  import.meta.env.VITE_SSO_REDIRECT_URI ||
  `${window.location.origin}/callback`

const VERIFIER_KEY = 'groundops.sso.code_verifier'
const STATE_KEY = 'groundops.sso.state'
const REDIRECT_KEY = 'groundops.sso.redirect_uri'
const RETURN_TO_KEY = 'groundops.sso.return_to'

function base64Url(bytes) {
  let binary = ''
  bytes.forEach((byte) => {
    binary += String.fromCharCode(byte)
  })
  return btoa(binary).replaceAll('+', '-').replaceAll('/', '_').replaceAll('=', '')
}

function randomBase64Url(size = 48) {
  const bytes = new Uint8Array(size)
  crypto.getRandomValues(bytes)
  return base64Url(bytes)
}

function safeReturnTo(value) {
  const path = typeof value === 'string' ? value : '/'
  if (!path.startsWith('/') || path.startsWith('//') || path.startsWith('/login') || path.startsWith('/callback')) {
    return '/'
  }
  return path
}

async function challengeFor(verifier) {
  const digest = await crypto.subtle.digest(
    'SHA-256',
    new TextEncoder().encode(verifier),
  )
  return base64Url(new Uint8Array(digest))
}

export async function beginSsoLogin(returnTo = '/') {
  if (!crypto?.subtle) {
    throw new Error('SSO requires a secure browser context (HTTPS or localhost).')
  }

  const verifier = randomBase64Url()
  const state = randomBase64Url(24)
  const challenge = await challengeFor(verifier)

  sessionStorage.setItem(VERIFIER_KEY, verifier)
  sessionStorage.setItem(STATE_KEY, state)
  sessionStorage.setItem(REDIRECT_KEY, SSO_REDIRECT_URI)
  sessionStorage.setItem(RETURN_TO_KEY, safeReturnTo(returnTo))

  const url = new URL(`${SSO_ISSUER}/oauth2/authorize`)
  url.searchParams.set('response_type', 'code')
  url.searchParams.set('client_id', SSO_CLIENT_ID)
  url.searchParams.set('redirect_uri', SSO_REDIRECT_URI)
  url.searchParams.set('scope', 'openid profile email offline_access')
  url.searchParams.set('state', state)
  url.searchParams.set('code_challenge', challenge)
  url.searchParams.set('code_challenge_method', 'S256')

  window.location.assign(url.toString())
}

export function beginSsoLogout() {
  const url = new URL(`${SSO_ISSUER}/sso/logout`)
  url.searchParams.set('post_logout_redirect_uri', `${window.location.origin}/`)
  window.location.assign(url.toString())
}

export function readSsoCallback() {
  return {
    code: new URLSearchParams(window.location.search).get('code') || '',
    state: new URLSearchParams(window.location.search).get('state') || '',
    error: new URLSearchParams(window.location.search).get('error') || '',
    errorDescription:
      new URLSearchParams(window.location.search).get('error_description') || '',
    verifier: sessionStorage.getItem(VERIFIER_KEY) || '',
    expectedState: sessionStorage.getItem(STATE_KEY) || '',
    redirectUri: sessionStorage.getItem(REDIRECT_KEY) || SSO_REDIRECT_URI,
    returnTo: sessionStorage.getItem(RETURN_TO_KEY) || '/',
  }
}

export function clearSsoPending() {
  sessionStorage.removeItem(VERIFIER_KEY)
  sessionStorage.removeItem(STATE_KEY)
  sessionStorage.removeItem(REDIRECT_KEY)
  sessionStorage.removeItem(RETURN_TO_KEY)
}
