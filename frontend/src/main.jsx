import ReactDOM from 'react-dom/client'
import { BrowserRouter } from 'react-router-dom'
import '@fontsource-variable/manrope'
import App from './App'
import AppErrorBoundary from './components/AppErrorBoundary'
import LoadingOverlay from './components/LoadingOverlay'
import { AuthProvider } from './context/AuthContext'
import { LoadingProvider } from './context/LoadingContext'
import './styles.css'
import './styles-readability.css'
import './styles-motion.css'

// StrictMode is intentionally not used in this data-heavy demo: its
// development-only double effect fires every expensive SQL Server scan twice.
ReactDOM.createRoot(document.getElementById('root')).render(
  <BrowserRouter>
    <AppErrorBoundary>
      <LoadingProvider>
        <AuthProvider>
          <App />
        </AuthProvider>
        <LoadingOverlay />
      </LoadingProvider>
    </AppErrorBoundary>
  </BrowserRouter>,
)
