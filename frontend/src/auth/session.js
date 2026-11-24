export const AUTH_STORAGE_KEY = 'groundops.auth.session.v2'
export const LEGACY_AUTH_STORAGE_KEY = 'groundops.auth.session'

export function readAuthSession() {
  if (typeof window === 'undefined') return null
  try {
    window.localStorage.removeItem(LEGACY_AUTH_STORAGE_KEY)
    const raw = window.localStorage.getItem(AUTH_STORAGE_KEY)
    if (!raw) return null
    const session = JSON.parse(raw)
    if (
      session?.id &&
      session?.username &&
      session?.role &&
      session?.accessToken &&
      Number(session?.expiresAt) > Date.now()
    ) {
      return session
    }
    window.localStorage.removeItem(AUTH_STORAGE_KEY)
  } catch {
    // Blocked or malformed storage should return the user to login.
  }
  return null
}

export function saveAuthSession(session) {
  try {
    window.localStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify(session))
  } catch {
    // The login remains active in memory if storage is unavailable.
  }
}

export function clearAuthSession() {
  try {
    window.localStorage.removeItem(AUTH_STORAGE_KEY)
    window.localStorage.removeItem(LEGACY_AUTH_STORAGE_KEY)
  } catch {
    // Ignore storage failures during logout.
  }
}

export function getAccessToken() {
  return readAuthSession()?.accessToken || null
}
