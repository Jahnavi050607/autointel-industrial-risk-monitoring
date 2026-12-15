const nf = new Intl.NumberFormat('en-IN')

export const num = (v, digits = 0) => {
  if (v == null || Number.isNaN(Number(v))) return '—'
  const d = Number.isInteger(digits) && digits >= 0 && digits <= 6 ? digits : 0 // also safe when used as a table render(value, row)
  return new Intl.NumberFormat('en-IN', { maximumFractionDigits: d }).format(v)
}

export const pct = (v, digits = 1, isRatio = false) => (v == null ? '—' : `${(isRatio ? v * 100 : v).toFixed(digits)}%`)

/** Indian currency, compact: ₹1.2 Cr, ₹4.5 L. */
export function money(v, currency = 'INR') {
  if (v == null) return '—'
  if (currency !== 'INR') return `${currency} ${nf.format(Math.round(v))}`
  const a = Math.abs(v)
  if (a >= 1e7) return `₹${(v / 1e7).toFixed(2)} Cr`
  if (a >= 1e5) return `₹${(v / 1e5).toFixed(2)} L`
  return `₹${nf.format(Math.round(v))}`
}

export function date(v, withTime = false) {
  if (!v) return '—'
  const d = new Date(v.length === 10 ? `${v}T00:00:00` : v.endsWith('Z') || v.includes('+') ? v : `${v}Z`)
  if (Number.isNaN(d.getTime())) return v
  return d.toLocaleString('en-IN', withTime ? { dateStyle: 'medium', timeStyle: 'short' } : { dateStyle: 'medium' })
}

export const titleCase = (s) => (s ? s.replace(/_/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase()) : '')
