import {
  createContext,
  useCallback,
  useContext,
  useMemo,
  useState,
} from 'react'
import { authApi, clearApiGetCache } from '../api/client'
import { clearAuthSession, readAuthSession, saveAuthSession } from '../auth/session'
import { beginSsoLogout } from '../auth/sso'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(readAuthSession)

  const login = useCallback(async (username, password) => {
    const session = await authApi.login({ username: username.trim(), password })
    saveAuthSession(session)
    setUser(session)
    return session
  }, [])

  const logout = useCallback(() => {
    clearAuthSession()
    clearApiGetCache()
    setUser(null)
    beginSsoLogout()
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
