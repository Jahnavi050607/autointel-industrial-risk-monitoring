import { createContext, useCallback, useContext, useMemo, useState } from 'react'
import ToastNotification from '../components/ToastNotification'

const ToastContext = createContext(null)

export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([])
  const dismiss = useCallback((id) => setToasts((all) => all.filter((t) => t.id !== id)), [])
  const push = useCallback(
    (toast) => {
      const id = `${Date.now()}-${Math.random()}`
      setToasts((all) => [...all.slice(-3), { id, type: 'success', ...toast }])
      setTimeout(() => dismiss(id), toast.type === 'error' ? 7000 : 4500)
    },
    [dismiss],
  )
  const value = useMemo(() => ({ success: (title, message) => push({ type: 'success', title, message }), error: (title, message) => push({ type: 'error', title, message }) }), [push])
  return (
    <ToastContext.Provider value={value}>
      {children}
      <ToastNotification toasts={toasts} onDismiss={dismiss} />
    </ToastContext.Provider>
  )
}

export function useToast() {
  return useContext(ToastContext)
}
