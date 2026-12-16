import {
  createContext,
  useCallback,
  useContext,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from 'react';

export type ToastKind = 'success' | 'error';

export interface ToastPayload {
  id: number;
  kind: ToastKind;
  title: string;
  message: string;
}

interface ToastContextValue {
  toast: ToastPayload | null;
  showSuccess: (message: string) => void;
  showError: (message: string, title?: string) => void;
  clearToast: () => void;
}

const ToastContext = createContext<ToastContextValue | null>(null);

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toast, setToast] = useState<ToastPayload | null>(null);
  const idRef = useRef(0);
  const lastRef = useRef<{ key: string; at: number } | null>(null);

  const show = useCallback((kind: ToastKind, title: string, message: string) => {
    const key = `${kind}:${title}:${message}`;
    const now = Date.now();
    if (lastRef.current?.key === key && now - lastRef.current.at < 1200) {
      return;
    }
    lastRef.current = { key, at: now };
    idRef.current += 1;
    setToast({ id: idRef.current, kind, title, message });
  }, []);

  const showSuccess = useCallback(
    (message: string) => show('success', 'Success', message),
    [show],
  );

  const showError = useCallback(
    (message: string, title = 'Error') => show('error', title, message),
    [show],
  );

  const clearToast = useCallback(() => setToast(null), []);

  const value = useMemo<ToastContextValue>(
    () => ({ toast, showSuccess, showError, clearToast }),
    [toast, showSuccess, showError, clearToast],
  );

  return <ToastContext.Provider value={value}>{children}</ToastContext.Provider>;
}

export function useToast(): ToastContextValue {
  const context = useContext(ToastContext);
  if (!context) {
    throw new Error('useToast must be used inside ToastProvider');
  }
  return context;
}
