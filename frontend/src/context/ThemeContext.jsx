import {
  createContext,
  useContext,
  useEffect,
  useMemo,
  useState,
} from 'react'

const THEME_STORAGE_KEY = 'groundops.theme'
const ThemeContext = createContext(null)

function readTheme() {
  try {
    const saved = window.localStorage.getItem(THEME_STORAGE_KEY)
    // Keep the existing storage value for compatibility. The dark theme is
    // presented in the UI as "I2V Midnight Graphite".
    if (saved === 'red-black') return 'graphite-teal'
    return saved || 'green'
  } catch {
    return 'green'
  }
}

/**
 * Shared theme state for the topbar and sidebar profile menus so both
 * controls always reflect the same selected theme.
 */
export function ThemeProvider({ children }) {
  const [theme, setTheme] = useState(readTheme)

  useEffect(() => {
    document.documentElement.dataset.theme = theme
    try {
      window.localStorage.setItem(THEME_STORAGE_KEY, theme)
    } catch {
      // The selected theme still applies for this session if storage is blocked.
    }
  }, [theme])

  const value = useMemo(() => ({ theme, setTheme }), [theme])

  return <ThemeContext.Provider value={value}>{children}</ThemeContext.Provider>
}

export function useTheme() {
  const context = useContext(ThemeContext)
  if (!context) {
    throw new Error('useTheme must be used inside ThemeProvider')
  }
  return context
}
