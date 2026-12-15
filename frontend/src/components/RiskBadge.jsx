const LEVELS = {
  low: { label: 'Low risk', className: 'risk-low', dot: 'var(--risk-low-line)' },
  medium: { label: 'Medium risk', className: 'risk-medium', dot: 'var(--risk-med-line)' },
  high: { label: 'High risk', className: 'risk-high anim-critical', dot: 'var(--risk-high-line)' },
}

/** Green / amber / red risk pill. High risk gets a gentle pulse (off in reduced motion). */
export default function RiskBadge({ level = 'low', children, className = '' }) {
  const cfg = LEVELS[level] ?? LEVELS.low
  return (
    <span className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-bold ${cfg.className} ${className}`}>
      <span className="h-1.5 w-1.5 rounded-full" style={{ background: cfg.dot }} aria-hidden="true" />
      {children ?? cfg.label}
    </span>
  )
}
