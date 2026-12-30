import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from 'react'
import { authApi, clearApiGetCache } from '../api/client'
import { clearAuthSession, readAuthSession, saveAuthSession } from '../auth/session'
import { beginSsoLogout } from '../auth/sso'

const AuthContext = createContext(null)

function normalizeFeatures(list) {
  if (!Array.isArray(list)) return []
  const seen = new Set()
  const result = []
  list.forEach((item) => {
    const value = String(item || '').trim().toUpperCase()
    if (!value || seen.has(value)) return
    seen.add(value)
    result.push(value)
  })
  return result
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(readAuthSession)
  const [avatarSrc, setAvatarSrc] = useState(null)
  const avatarCheckedTokenRef = useRef(null)
  const featuresCheckedTokenRef = useRef(null)

  useEffect(() => {
    const current = user
    if (!current || current.avatarResolved === 2) {
      return undefined
    }
    if (avatarCheckedTokenRef.current === current.accessToken) {
      return undefined
    }
    avatarCheckedTokenRef.current = current.accessToken
    const controller = new AbortController()
    authApi
      .me(controller.signal)
      .then((profile) => {
        if (!profile) return
        setUser((previous) => {
          if (!previous || previous.accessToken !== current.accessToken) return previous
          const next = {
            ...previous,
            displayName: profile.displayName || previous.displayName,
            role: profile.role || previous.role,
            avatarUrl: profile.avatarUrl || previous.avatarUrl || null,
            avatarResolved: 2,
          }
          saveAuthSession(next)
          return next
        })
      })
      .catch((error) => {
        if (error?.name === 'AbortError') return
        setUser((previous) => {
          if (!previous || previous.accessToken !== current.accessToken) return previous
          const next = {
            ...previous,
            avatarUrl: previous.avatarUrl || null,
            avatarResolved: 2,
          }
          saveAuthSession(next)
          return next
        })
      })
    return () => controller.abort()
  }, [user])

  useEffect(() => {
    const token = user?.accessToken
    if (!token || featuresCheckedTokenRef.current === token) {
      return undefined
    }
    featuresCheckedTokenRef.current = token
    const controller = new AbortController()
    authApi
      .features(controller.signal)
      .then((list) => {
        if (controller.signal.aborted) return
        const features = normalizeFeatures(list)
        setUser((previous) => {
          if (!previous || previous.accessToken !== token) return previous
          const next = { ...previous, features, featuresResolved: true }
          saveAuthSession(next)
          return next
        })
      })
      .catch((error) => {
        if (error?.name === 'AbortError') return
        setUser((previous) => {
          if (!previous || previous.accessToken !== token) return previous
          const next = {
            ...previous,
            features: Array.isArray(previous.features) ? previous.features : [],
            featuresResolved: true,
          }
          saveAuthSession(next)
          return next
        })
      })
    return () => controller.abort()
  }, [user?.accessToken])

  useEffect(() => {
    const avatarUrl = user?.avatarUrl
    const accessToken = user?.accessToken
    if (!avatarUrl || !accessToken) {
      setAvatarSrc(null)
      return undefined
    }
    const controller = new AbortController()
    let objectUrl = null
    authApi
      .avatar(controller.signal)
      .then((blob) => {
        if (controller.signal.aborted || !blob || blob.size === 0) return
        objectUrl = URL.createObjectURL(blob)
        setAvatarSrc(objectUrl)
      })
      .catch((error) => {
        if (error?.name !== 'AbortError') setAvatarSrc(null)
      })
    return () => {
      controller.abort()
      if (objectUrl) URL.revokeObjectURL(objectUrl)
    }
  }, [user?.avatarUrl, user?.accessToken])

  const login = useCallback(async (username, password) => {
    const session = await authApi.login({ username: username.trim(), password })
    const resolved = { ...session, avatarResolved: 2 }
    clearApiGetCache()
    saveAuthSession(resolved)
    setUser(resolved)
    return resolved
  }, [])

  const logout = useCallback(() => {
    clearAuthSession()
    clearApiGetCache()
    setAvatarSrc(null)
    setUser(null)
    beginSsoLogout()
  }, [])

  const value = useMemo(
    () => ({
      user,
      isAuthenticated: Boolean(user),
      avatarSrc,
      login,
      logout,
    }),
    [avatarSrc, login, logout, user],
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
