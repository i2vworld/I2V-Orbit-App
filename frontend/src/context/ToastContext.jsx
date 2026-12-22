import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from 'react'
import { createPortal } from 'react-dom'
import { AlertCircle, CheckCircle2, Info, X } from 'lucide-react'

const ToastContext = createContext(null)

const ICONS = {
  success: CheckCircle2,
  error: AlertCircle,
  info: Info,
}

export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([])
  const timersRef = useRef(new Map())
  const nextIdRef = useRef(1)

  const dismiss = useCallback((id) => {
    setToasts((current) =>
      current.map((toast) => (toast.id === id ? { ...toast, closing: true } : toast)),
    )
    const timer = window.setTimeout(() => {
      setToasts((current) => current.filter((toast) => toast.id !== id))
      timersRef.current.delete(`remove-${id}`)
    }, 180)
    timersRef.current.set(`remove-${id}`, timer)
  }, [])

  const push = useCallback(
    (type, message, options = {}) => {
      const id = nextIdRef.current
      nextIdRef.current += 1
      const duration = options.duration ?? 3400
      setToasts((current) => [...current.slice(-3), { id, type, message, closing: false }])
      const timer = window.setTimeout(() => dismiss(id), duration)
      timersRef.current.set(`auto-${id}`, timer)
      return id
    },
    [dismiss],
  )

  useEffect(
    () => () => {
      timersRef.current.forEach((timer) => window.clearTimeout(timer))
      timersRef.current.clear()
    },
    [],
  )

  const value = useMemo(
    () => ({
      push,
      success: (message, options) => push('success', message, options),
      error: (message, options) => push('error', message, options),
      info: (message, options) => push('info', message, options),
      dismiss,
    }),
    [dismiss, push],
  )

  return (
    <ToastContext.Provider value={value}>
      {children}
      {typeof document !== 'undefined'
        ? createPortal(
            <div className="toast-viewport" aria-live="polite" aria-atomic="false">
              {toasts.map((toast) => {
                const Icon = ICONS[toast.type] || Info
                return (
                  <div
                    key={toast.id}
                    className={`toast toast-${toast.type} ${toast.closing ? 'is-closing' : ''}`}
                    role={toast.type === 'error' ? 'alert' : 'status'}
                  >
                    <span className="toast-icon" aria-hidden="true">
                      <Icon size={18} />
                    </span>
                    <span className="toast-message">{toast.message}</span>
                    <button
                      type="button"
                      className="toast-close"
                      aria-label="Dismiss notification"
                      onClick={() => dismiss(toast.id)}
                    >
                      <X size={15} aria-hidden="true" />
                    </button>
                  </div>
                )
              })}
            </div>,
            document.body,
          )
        : null}
    </ToastContext.Provider>
  )
}

export function useToast() {
  const context = useContext(ToastContext)
  if (!context) {
    throw new Error('useToast must be used inside ToastProvider')
  }
  return context
}
