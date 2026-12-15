import { ChevronRight } from 'lucide-react'
import RiskBadge from './RiskBadge'
import { date } from '../utils/format'

const STATUS_CLS = {
  Open: 'risk-high',
  Acknowledged: 'risk-medium',
  Assigned: 'risk-medium',
  'In Progress': 'risk-medium',
  Escalated: 'risk-high',
  Resolved: 'risk-low',
}

export function StatusPill({ status }) {
  return <span className={`rounded-full px-2.5 py-1 text-[11px] font-bold ${STATUS_CLS[status] ?? 'risk-medium'}`}>{status}</span>
}

export default function AlertCard({ alert, onClick, active = false }) {
  return (
    <button
      type="button"
      onClick={onClick}
      className={`flex w-full items-start gap-3 rounded-2xl border p-4 text-left transition ${
        active ? 'border-[color-mix(in_srgb,var(--c2)_60%,transparent)] bg-surface-strong' : 'border-line bg-surface hover:bg-surface-strong'
      }`}
    >
      <div className="min-w-0 flex-1">
        <div className="flex flex-wrap items-center gap-2">
          <RiskBadge level={alert.severity}>{alert.severity === 'high' ? 'High' : alert.severity === 'medium' ? 'Medium' : 'Low'} · {Math.round(alert.risk_score)}</RiskBadge>
          <StatusPill status={alert.status} />
          {alert.escalated && <span className="risk-high rounded-full px-2 py-0.5 text-[10px] font-bold uppercase">Escalated</span>}
        </div>
        <p className="mt-2 truncate text-sm font-bold text-ink">{alert.title}</p>
        <p className="mt-0.5 text-xs text-soft">
          {alert.assigned_department ? `Assigned to ${alert.assigned_department}` : alert.department || 'No department'} · {date(alert.created_at)}
        </p>
      </div>
      <ChevronRight size={16} className="mt-1 shrink-0 text-soft" aria-hidden="true" />
    </button>
  )
}
