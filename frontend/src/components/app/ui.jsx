// Small shared building blocks for the application pages.
import { AnimatePresence, motion } from 'framer-motion'
import { AlertTriangle, ChevronLeft, ChevronRight, Database, Inbox, RefreshCw, X } from 'lucide-react'
import { useEffect, useMemo, useState } from 'react'

export function PageHeader({ label, title, description, actions, icon: Icon }) {
  return (
    <div className="mb-6 flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
      <div>
        {label && (
          <span className="section-label mb-3">
            {Icon && <Icon size={13} aria-hidden="true" />}
            {label}
          </span>
        )}
        <h1 className="text-2xl font-extrabold tracking-tight text-ink sm:text-3xl">{title}</h1>
        {description && <p className="mt-1.5 max-w-3xl text-sm text-muted sm:text-base">{description}</p>}
      </div>
      {actions && <div className="flex flex-wrap gap-2">{actions}</div>}
    </div>
  )
}

export function Panel({ title, subtitle, actions, children, className = '', bodyClass = '' }) {
  return (
    <section className={`glass min-w-0 rounded-3xl p-5 sm:p-6 ${className}`}>
      {(title || actions) && (
        <div className="mb-4 flex flex-wrap items-start justify-between gap-3">
          <div>
            {title && <h2 className="text-base font-bold text-ink">{title}</h2>}
            {subtitle && <p className="mt-0.5 text-xs text-soft">{subtitle}</p>}
          </div>
          {actions}
        </div>
      )}
      <div className={bodyClass}>{children}</div>
    </section>
  )
}

export function Button({ variant = 'secondary', icon: Icon, children, className = '', size = 'md', ...rest }) {
  const sizes = size === 'sm' ? 'px-3 py-2 text-xs rounded-xl' : 'px-4 py-2.5 text-sm rounded-2xl'
  const styles = {
    primary: 'btn-shine bg-brand text-white shadow-[0_10px_24px_-12px_var(--glow)]',
    secondary: 'glass text-ink hover:border-[color-mix(in_srgb,var(--c2)_45%,transparent)]',
    danger: 'risk-high hover:brightness-95',
    ghost: 'text-muted hover:text-ink hover:bg-surface',
  }
  return (
    <motion.button
      whileTap={{ scale: 0.97 }}
      type={rest.type ?? 'button'}
      className={`inline-flex items-center justify-center gap-2 font-bold transition disabled:cursor-not-allowed disabled:opacity-50 ${sizes} ${styles[variant]} ${className}`}
      {...rest}
    >
      {Icon && <Icon size={size === 'sm' ? 14 : 16} aria-hidden="true" />}
      {children}
    </motion.button>
  )
}

export function LoadingSkeleton({ rows = 3, className = '' }) {
  return (
    <div className={`flex flex-col gap-3 ${className}`} role="status" aria-label="Loading">
      {Array.from({ length: rows }).map((_, i) => (
        <div key={i} className="h-16 animate-pulse rounded-2xl bg-[color-mix(in_srgb,var(--steel)_45%,transparent)]" />
      ))}
      <span className="sr-only">Loading...</span>
    </div>
  )
}

export function StatSkeletons({ count = 4 }) {
  return (
    <div className="grid grid-cols-2 gap-4 lg:grid-cols-4">
      {Array.from({ length: count }).map((_, i) => (
        <div key={i} className="glass h-[118px] animate-pulse rounded-3xl" />
      ))}
    </div>
  )
}

export function EmptyState({ icon: Icon = Inbox, title = 'Nothing here yet', message, action }) {
  return (
    <div className="flex flex-col items-center gap-3 px-4 py-10 text-center">
      <span className="icon-tile h-12 w-12">
        <Icon size={22} aria-hidden="true" />
      </span>
      <p className="font-bold text-ink">{title}</p>
      {message && <p className="max-w-md text-sm text-muted">{message}</p>}
      {action}
    </div>
  )
}

export function ErrorState({ message, onRetry }) {
  return (
    <div className="glass flex flex-col items-center gap-3 rounded-3xl px-4 py-10 text-center" role="alert">
      <span className="risk-high grid h-12 w-12 place-items-center rounded-2xl">
        <AlertTriangle size={22} aria-hidden="true" />
      </span>
      <p className="font-bold text-ink">Could not load this page</p>
      <p className="max-w-md text-sm text-muted">{message}</p>
      {onRetry && (
        <Button icon={RefreshCw} onClick={onRetry}>
          Try again
        </Button>
      )}
    </div>
  )
}

const KIND = {
  measured: { label: 'Measured', cls: 'risk-low' },
  estimate: { label: 'Estimate', cls: 'risk-medium' },
  assumption: { label: 'Assumption', cls: 'bg-[color-mix(in_srgb,var(--c3)_16%,transparent)] text-[var(--label)]' },
}
export function KindBadge({ kind }) {
  const k = KIND[kind] ?? KIND.estimate
  return <span className={`rounded-full px-2 py-0.5 text-[10px] font-bold tracking-wide uppercase ${k.cls}`}>{k.label}</span>
}

export function SyntheticBadge({ synthetic = true }) {
  if (!synthetic) return <span className="risk-low rounded-full px-2 py-0.5 text-[10px] font-bold tracking-wide uppercase">Uploaded data</span>
  return (
    <span className="rounded-full bg-[color-mix(in_srgb,var(--c3)_16%,transparent)] px-2 py-0.5 text-[10px] font-bold tracking-wide text-[var(--label)] uppercase">
      Synthetic
    </span>
  )
}

export function Notice({ children, tone = 'info', icon: Icon = Database }) {
  const cls = tone === 'warning' ? 'risk-medium' : tone === 'error' ? 'risk-high' : 'bg-[color-mix(in_srgb,var(--c1)_12%,transparent)] text-ink'
  return (
    <div className={`mb-5 flex items-start gap-3 rounded-2xl border border-line px-4 py-3 text-sm ${cls}`}>
      <Icon size={16} className="mt-0.5 shrink-0" aria-hidden="true" />
      <div>{children}</div>
    </div>
  )
}

export function Select({ label, id, children, className = '', ...rest }) {
  return (
    <label htmlFor={id} className={`flex flex-col gap-1.5 text-xs font-semibold text-muted ${className}`}>
      {label}
      <select id={id} className="field py-2.5" {...rest}>
        {children}
      </select>
    </label>
  )
}

export function Input({ label, id, className = '', error, ...rest }) {
  return (
    <label htmlFor={id} className={`flex flex-col gap-1.5 text-xs font-semibold text-muted ${className}`}>
      {label}
      <input id={id} className="field py-2.5" aria-invalid={error ? 'true' : 'false'} {...rest} />
      {error && <span style={{ color: 'var(--risk-high-line)' }}>{error}</span>}
    </label>
  )
}

/** Modal dialog with backdrop, Escape to close and focus on open. */
export function Modal({ open, onClose, title, children, wide = false }) {
  useEffect(() => {
    if (!open) return
    const onKey = (e) => e.key === 'Escape' && onClose()
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [open, onClose])
  return (
    <AnimatePresence>
      {open && (
        <motion.div className="fixed inset-0 z-50 grid place-items-center p-4" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }}>
          <div className="absolute inset-0 bg-navy/40 backdrop-blur-sm" onClick={onClose} aria-hidden="true" />
          <motion.div
            role="dialog"
            aria-modal="true"
            aria-label={title}
            initial={{ y: 20, scale: 0.97 }}
            animate={{ y: 0, scale: 1 }}
            exit={{ y: 20, scale: 0.97 }}
            className={`glass-strong relative max-h-[88vh] w-full overflow-y-auto rounded-3xl p-6 ${wide ? 'max-w-5xl' : 'max-w-lg'}`}
          >
            <div className="mb-4 flex items-start justify-between gap-4">
              <h2 className="text-lg font-bold text-ink">{title}</h2>
              <button type="button" onClick={onClose} aria-label="Close" className="rounded-xl p-1.5 text-soft hover:bg-surface hover:text-ink" autoFocus>
                <X size={18} />
              </button>
            </div>
            {children}
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  )
}

export function ConfirmationDialog({ open, title, message, confirmLabel = 'Confirm', tone = 'primary', onConfirm, onCancel, busy, children }) {
  return (
    <Modal open={open} onClose={onCancel} title={title}>
      <p className="text-sm text-muted">{message}</p>
      {children}
      <div className="mt-6 flex justify-end gap-2">
        <Button onClick={onCancel}>Cancel</Button>
        <Button variant={tone === 'danger' ? 'danger' : 'primary'} onClick={onConfirm} disabled={busy}>
          {busy ? 'Working...' : confirmLabel}
        </Button>
      </div>
    </Modal>
  )
}

/** Sortable, paginated table. columns: [{ key, label, render?, align? }] */
export function DataTable({ columns, rows, pageSize = 10, empty = 'No records match.', rowKey, onRowClick, dense = false }) {
  const [sort, setSort] = useState({ key: null, dir: 1 })
  const [page, setPage] = useState(0)
  const sorted = useMemo(() => {
    if (!sort.key) return rows
    return [...rows].sort((a, b) => {
      const x = a[sort.key]
      const y = b[sort.key]
      if (x == null) return 1
      if (y == null) return -1
      return (typeof x === 'number' ? x - y : String(x).localeCompare(String(y))) * sort.dir
    })
  }, [rows, sort])
  const pages = Math.max(1, Math.ceil(sorted.length / pageSize))
  const current = Math.min(page, pages - 1)
  const view = sorted.slice(current * pageSize, current * pageSize + pageSize)
  if (!rows.length) return <EmptyState title={empty} />
  return (
    <div>
      <div className="-mx-1 overflow-x-auto px-1">
        <table className="w-full min-w-[560px] text-left text-sm">
          <thead>
            <tr className="border-b border-line text-[11px] tracking-wider text-soft uppercase">
              {columns.map((c) => (
                <th key={c.key} className={`px-3 py-2.5 font-bold ${c.align === 'right' ? 'text-right' : ''}`} scope="col">
                  <button
                    type="button"
                    className="inline-flex items-center gap-1 uppercase hover:text-ink"
                    onClick={() => setSort((s) => ({ key: c.key, dir: s.key === c.key ? -s.dir : 1 }))}
                    aria-label={`Sort by ${c.label}`}
                  >
                    {c.label}
                    {sort.key === c.key && <span aria-hidden="true">{sort.dir > 0 ? '▲' : '▼'}</span>}
                  </button>
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {view.map((r, i) => (
              <tr
                key={rowKey ? r[rowKey] : i}
                onClick={onRowClick ? () => onRowClick(r) : undefined}
                className={`border-b border-line/60 last:border-0 ${onRowClick ? 'cursor-pointer hover:bg-surface' : ''}`}
              >
                {columns.map((c) => (
                  <td key={c.key} className={`px-3 ${dense ? 'py-2' : 'py-3'} text-ink ${c.align === 'right' ? 'text-right tabular-nums' : ''}`}>
                    {c.render ? c.render(r[c.key], r) : (r[c.key] ?? '—')}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {pages > 1 && (
        <div className="mt-3 flex items-center justify-between text-xs text-soft">
          <span>
            {current * pageSize + 1}–{Math.min((current + 1) * pageSize, sorted.length)} of {sorted.length}
          </span>
          <div className="flex gap-1">
            <Button size="sm" icon={ChevronLeft} onClick={() => setPage(current - 1)} disabled={current === 0} aria-label="Previous page" />
            <Button size="sm" icon={ChevronRight} onClick={() => setPage(current + 1)} disabled={current >= pages - 1} aria-label="Next page" />
          </div>
        </div>
      )}
    </div>
  )
}
