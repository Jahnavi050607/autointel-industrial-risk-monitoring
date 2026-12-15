import { AnimatePresence, motion } from 'framer-motion'
import { CheckCircle2, AlertTriangle, X } from 'lucide-react'

/** Small toast stack. `toasts` is [{ id, type: 'success'|'error', title, message }]. */
export default function ToastNotification({ toasts, onDismiss }) {
  return (
    <div className="pointer-events-none fixed right-4 bottom-4 left-4 z-50 flex flex-col items-end gap-3 sm:left-auto" aria-live="polite" role="status">
      <AnimatePresence>
        {toasts.map((t) => {
          const Icon = t.type === 'error' ? AlertTriangle : CheckCircle2
          return (
            <motion.div
              key={t.id}
              layout
              initial={{ opacity: 0, y: 20, scale: 0.96 }}
              animate={{ opacity: 1, y: 0, scale: 1 }}
              exit={{ opacity: 0, x: 40 }}
              className="glass-strong pointer-events-auto flex w-full max-w-sm items-start gap-3 rounded-3xl p-4"
            >
              <span className={`grid h-9 w-9 shrink-0 place-items-center rounded-2xl ${t.type === 'error' ? 'risk-high' : 'risk-low'}`}>
                <Icon size={18} aria-hidden="true" />
              </span>
              <div className="min-w-0 flex-1">
                <p className="text-sm font-bold text-ink">{t.title}</p>
                {t.message && <p className="mt-0.5 text-sm text-muted">{t.message}</p>}
              </div>
              <button type="button" onClick={() => onDismiss(t.id)} aria-label="Dismiss notification" className="rounded-lg p-1 text-soft hover:text-ink">
                <X size={16} />
              </button>
            </motion.div>
          )
        })}
      </AnimatePresence>
    </div>
  )
}
