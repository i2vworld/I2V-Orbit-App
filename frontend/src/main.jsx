import ReactDOM from 'react-dom/client'
import { BrowserRouter } from 'react-router-dom'
import '@fontsource-variable/inter'
import App from './App'
import AppErrorBoundary from './components/AppErrorBoundary'
import LoadingOverlay from './components/LoadingOverlay'
import { AuthProvider } from './context/AuthContext'
import { LoadingProvider } from './context/LoadingContext'
import { ToastProvider } from './context/ToastContext'
import { ThemeProvider } from './context/ThemeContext'
import './styles.css'
import './styles-readability.css'
import './styles-polish.css'
import './styles-redesign.css'
import './styles-dashboard.css'
import './styles-login.css'
import './styles-motion.css'
import './styles-brand.css'
import './styles-cards.css'
import './styles-tabs.css'
import './styles-spacing.css'
import './styles-loading.css'
import './styles-titles.css'
import './styles-midnight.css'
import './styles-typography.css'

// StrictMode is intentionally not used in this data-heavy demo: its
// development-only double effect fires every expensive SQL Server scan twice.
ReactDOM.createRoot(document.getElementById('root')).render(
  <BrowserRouter>
    <AppErrorBoundary>
      <LoadingProvider>
        <AuthProvider>
          <ThemeProvider>
            <ToastProvider>
              <App />
            </ToastProvider>
          </ThemeProvider>
        </AuthProvider>
        <LoadingOverlay />
      </LoadingProvider>
    </AppErrorBoundary>
  </BrowserRouter>,
)
