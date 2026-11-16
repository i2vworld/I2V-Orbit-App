import {
  createContext,
  useCallback,
  useContext,
  useMemo,
  useState,
} from 'react'

const AUTH_STORAGE_KEY = 'groundops.auth.session'
const ADMIN_USERNAME = 'Admin'
const ADMIN_PASSWORD = 'AdminI$V'
const ADMIN_USER = {
  username: ADMIN_USERNAME,
  displayName: 'Admin',
  role: 'Administrator',
}

const AuthContext = createContext(null)

function readStoredSession() {
  if (typeof window === 'undefined') return null
  try {
    const raw = window.localStorage.getItem(AUTH_STORAGE_KEY)
    if (!raw) return null
    const session = JSON.parse(raw)
    if (session?.username === ADMIN_USERNAME) return ADMIN_USER
    window.localStorage.removeItem(AUTH_STORAGE_KEY)
  } catch {
    // A blocked or malformed storage entry should not break the login page.
  }
  return null
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(readStoredSession)

  const login = useCallback((username, password) => {
    if (username.trim() !== ADMIN_USERNAME || password !== ADMIN_PASSWORD) {
      return false
    }

    try {
      window.localStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify(ADMIN_USER))
    } catch {
      // Keep the in-memory session even if storage is unavailable.
    }
    setUser(ADMIN_USER)
    return true
  }, [])

  const logout = useCallback(() => {
    try {
      window.localStorage.removeItem(AUTH_STORAGE_KEY)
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
