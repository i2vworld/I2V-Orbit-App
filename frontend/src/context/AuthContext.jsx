import {
  createContext,
  useCallback,
  useContext,
  useMemo,
  useState,
} from 'react'
import { authApi } from '../api/client'

const AUTH_STORAGE_KEY = 'groundops.auth.session.v2'
const LEGACY_AUTH_STORAGE_KEY = 'groundops.auth.session'

const AuthContext = createContext(null)

function readStoredSession() {
  if (typeof window === 'undefined') return null
  try {
    // Discard the former client-side hard-coded Admin session. A valid session
    // now comes only from a successful database-backed login response.
    window.localStorage.removeItem(LEGACY_AUTH_STORAGE_KEY)
    const raw = window.localStorage.getItem(AUTH_STORAGE_KEY)
    if (!raw) return null
    const session = JSON.parse(raw)
    if (session?.id && session?.username && session?.role) return session
    window.localStorage.removeItem(AUTH_STORAGE_KEY)
  } catch {
    // A blocked or malformed storage entry should not break the login page.
  }
  return null
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(readStoredSession)

  const login = useCallback(async (username, password) => {
    const session = await authApi.login({ username: username.trim(), password })
    try {
      window.localStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify(session))
    } catch {
      // Keep the in-memory session even if storage is unavailable.
    }
    setUser(session)
    return session
  }, [])

  const logout = useCallback(() => {
    try {
      window.localStorage.removeItem(AUTH_STORAGE_KEY)
      window.localStorage.removeItem(LEGACY_AUTH_STORAGE_KEY)
    } catch {
      // Ignore storage failures during logout.
    }
    setUser(null)
  }, [])

  const value = useMemo(
    () => ({
      user,
      isAuthenticated: Boolean(user),
      login,
      logout,
    }),
    [login, logout, user],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) {
    throw new Error('useAuth must be used inside AuthProvider')
  }
  return context
}
