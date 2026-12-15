import { useState } from 'react'
import { motion } from 'framer-motion'
import { ArrowUpCircle, CheckCheck, CheckCircle2, ClipboardCheck, Eye, MessageSquare, RotateCcw, UserPlus } from 'lucide-react'
import { useSearchParams } from 'react-router-dom'
import AlertCard, { StatusPill } from '../../components/AlertCard'
import RiskBadge from '../../components/RiskBadge'
import { Button, ConfirmationDialog, EmptyState, ErrorState, LoadingSkeleton, PageHeader, Panel, Select } from '../../components/app/ui'
import { useApi } from '../../hooks/useApi'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { errorMessage } from '../../services/api'
import { alertApi } from '../../services/endpoints'
import { date } from '../../utils/format'

const DEPARTMENTS = ['Maintenance Team', 'Production Supervisor', 'Procurement & Supply Chain', 'Quality Control', 'Warehouse & Inventory', 'Production Planning', 'HR & Workforce', 'IT / OT', 'Sales & Customer Delivery', 'Plant Manager']
const ACTION_LABEL = { created: 'Alert created', acknowledge: 'Acknowledged', assign: 'Assigned', note: 'Note added', escalate: 'Escalated', status: 'Status changed', resolve: 'Resolved', reopen: 'Reopened' }

export default function ActionCenterPage() {
  const [params, setParams] = useSearchParams()
  const [filters, setFilters] = useState({ status: 'active', severity: '', category: '' })
  const list = useApi(() => alertApi.list(Object.fromEntries(Object.entries(filters).filter(([, v]) => v))), [filters])
  const selectedId = Number(params.get('alert')) || null
  const counts = list.data?.counts ?? {}
  const set = (k) => (e) => setFilters((f) => ({ ...f, [k]: e.target.value }))

  return (
    <>
      <PageHeader label="Action center" icon={ClipboardCheck} title="Manage alerts to resolution" description="Acknowledge, assign, add notes, escalate and resolve. Every step is saved to the alert's history." />
      <div className="mb-5 flex flex-wrap gap-2">
        {['Open', 'Acknowledged', 'Assigned', 'In Progress', 'Escalated', 'Resolved'].map((s) => (
          <button key={s} type="button" onClick={() => setFilters((f) => ({ ...f, status: f.status === s ? 'active' : s }))} aria-pressed={filters.status === s}
            className={`glass rounded-2xl px-4 py-2 text-sm font-semibold ${filters.status === s ? 'ring-2 ring-[var(--c2)] text-ink' : 'text-muted'}`}>
            {s} <span className="ml-1 font-extrabold text-ink">{counts[s] ?? 0}</span>
          </button>
        ))}
      </div>
      <div className="grid gap-5 xl:grid-cols-[420px_1fr]">
        <Panel title="Alerts" actions={
          <div className="grid grid-cols-3 gap-2">
            <Select id="a-status" aria-label="Status" value={filters.status} onChange={set('status')}>
              <option value="active">All active</option>
              <option value="">All</option>
              {list.data?.statuses.map((s) => <option key={s}>{s}</option>)}
            </Select>
            <Select id="a-sev" aria-label="Severity" value={filters.severity} onChange={set('severity')}>
              <option value="">Any severity</option>
              <option value="high">High</option>
              <option value="medium">Medium</option>
            </Select>
            <Select id="a-cat" aria-label="Category" value={filters.category} onChange={set('category')}>
              <option value="">Any category</option>
              <option value="machine">Machine</option>
              <option value="material">Material</option>
              <option value="quality">Quality</option>
              <option value="workforce">Workforce</option>
              <option value="demand">Demand</option>
            </Select>
          </div>
        }>
          {list.error && <ErrorState message={list.error} onRetry={list.reload} />}
          {list.loading && !list.data && <LoadingSkeleton rows={5} />}
          {list.data && (list.data.alerts.length ? (
            <div className="flex max-h-[70vh] flex-col gap-2 overflow-y-auto pr-1">
              {list.data.alerts.map((a) => (
                <AlertCard key={a.id} alert={a} active={a.id === selectedId} onClick={() => setParams({ alert: a.id })} />
              ))}
            </div>
          ) : <EmptyState title="No alerts here" message="Change the filters to see other alerts." />)}
        </Panel>
        {selectedId ? <AlertDetail id={selectedId} onChanged={list.reload} /> : (
          <Panel><EmptyState icon={ClipboardCheck} title="Select an alert" message="Choose an alert on the left to see its details, history and actions." /></Panel>
        )}
      </div>
    </>
  )
}

function AlertDetail({ id, onChanged }) {
  const { can } = useAuth()
  const toast = useToast()
  const { data: a, loading, error, reload, setData } = useApi(() => alertApi.detail(id), [id])
  const [note, setNote] = useState('')
  const [dept, setDept] = useState('')
  const [status, setStatus] = useState('')
  const [busy, setBusy] = useState(false)
  const [confirm, setConfirm] = useState(null)

  const act = async (action, body = {}, success) => {
    setBusy(true)
    try {
      const updated = await alertApi.act(id, action, body)
      setData(updated)
      setNote('')
      setConfirm(null)
      toast.success(success)
      onChanged()
    } catch (e) {
      toast.error('Action failed', errorMessage(e))
    } finally {
      setBusy(false)
    }
  }

  if (error) return <ErrorState message={error} onRetry={reload} />
  if (loading || !a) return <Panel><LoadingSkeleton rows={4} /></Panel>
  const resolved = a.status === 'Resolved'
  const op = can('operator')
  const mgr = can('manager')
  const noteText = note.trim() || undefined

  return (
    <Panel>
      <div className="flex flex-wrap items-center gap-2">
        <RiskBadge level={a.severity}>{a.severity === 'high' ? 'High' : 'Medium'} risk · {Math.round(a.risk_score)}</RiskBadge>
        <StatusPill status={a.status} />
        {a.escalated && <span className="risk-high anim-critical rounded-full px-2.5 py-1 text-[11px] font-bold">Escalated</span>}
        {!a.still_detected && <span className="risk-low rounded-full px-2.5 py-1 text-[11px] font-bold">No longer detected in latest data</span>}
      </div>
      <h2 className="mt-3 text-xl font-extrabold text-ink">{a.title}</h2>
      <p className="mt-2 text-sm text-muted">{a.reason}</p>
      <dl className="mt-4 grid grid-cols-2 gap-3 text-sm sm:grid-cols-4">
        {[['Department', a.department ?? '—'], ['Assigned to', a.assigned_department ?? 'Not assigned'], ['Created', date(a.created_at, true)], ['Affected', (a.affected || []).join(', ')]].map(([k, v]) => (
          <div key={k} className="rounded-2xl border border-line bg-surface p-3">
            <dt className="text-[11px] font-bold text-soft uppercase">{k}</dt>
            <dd className="mt-0.5 font-semibold break-words text-ink">{v}</dd>
          </div>
        ))}
      </dl>

      {!op && <p className="mt-4 text-xs text-soft">Your role is viewer, so actions are read-only.</p>}
      <div className="mt-5 grid gap-4 lg:grid-cols-2">
        <div className="flex flex-col gap-3">
          <label htmlFor="note" className="text-xs font-semibold text-muted">Action note</label>
          <textarea id="note" rows={3} maxLength={2000} value={note} onChange={(e) => setNote(e.target.value)} className="field resize-y" placeholder="What was done, or what should happen next" disabled={!op} />
          <div className="flex flex-wrap gap-2">
            <Button size="sm" icon={MessageSquare} disabled={!op || busy || !note.trim()} onClick={() => act('notes', { note: note.trim() }, 'Note added')}>Add note</Button>
            <Button size="sm" icon={Eye} disabled={!op || busy || a.status !== 'Open'} onClick={() => act('acknowledge', { note: noteText }, 'Alert acknowledged')}>Acknowledge</Button>
            {!resolved && <Button size="sm" icon={ArrowUpCircle} variant="danger" disabled={!mgr || busy || a.escalated} onClick={() => setConfirm('escalate')}>Escalate</Button>}
            {!resolved ? (
              <Button size="sm" icon={CheckCircle2} variant="primary" disabled={!mgr || busy} onClick={() => setConfirm('resolve')}>Resolve</Button>
            ) : (
              <Button size="sm" icon={RotateCcw} disabled={!mgr || busy} onClick={() => act('reopen', { note: noteText }, 'Alert reopened')}>Reopen</Button>
            )}
          </div>
          {!mgr && op && <p className="text-xs text-soft">Assign, escalate and resolve need the manager role.</p>}
        </div>
        <div className="flex flex-col gap-3">
          <div className="flex items-end gap-2">
            <Select id="dept" label="Assign to department" className="flex-1" value={dept} onChange={(e) => setDept(e.target.value)} disabled={!mgr || resolved}>
              <option value="">Choose department</option>
              {DEPARTMENTS.map((d) => <option key={d}>{d}</option>)}
            </Select>
            <Button icon={UserPlus} disabled={!mgr || !dept || busy || resolved} onClick={() => act('assign', { department: dept, note: noteText }, `Assigned to ${dept}`)}>Assign</Button>
          </div>
          <div className="flex items-end gap-2">
            <Select id="status" label="Update status" className="flex-1" value={status} onChange={(e) => setStatus(e.target.value)} disabled={!op}>
              <option value="">Choose status</option>
              {['Open', 'Acknowledged', 'In Progress'].concat(mgr ? ['Assigned', 'Escalated', 'Resolved'] : []).map((s) => <option key={s}>{s}</option>)}
            </Select>
            <Button icon={CheckCheck} disabled={!op || !status || status === a.status || busy} onClick={() => act('status', { status, note: noteText }, `Status set to ${status}`)}>Update</Button>
          </div>
        </div>
      </div>

      <h3 className="mt-7 mb-3 text-sm font-bold text-ink">History</h3>
      <ol className="relative ml-2 border-l border-line">
        {[...a.actions].reverse().map((x) => (
          <motion.li key={x.id} initial={{ opacity: 0, x: -6 }} animate={{ opacity: 1, x: 0 }} className="mb-4 ml-5">
            <span className="bg-brand absolute -left-[5px] mt-1.5 h-2.5 w-2.5 rounded-full" aria-hidden="true" />
            <p className="text-sm font-semibold text-ink">
              {ACTION_LABEL[x.action] ?? x.action}
              {x.department && ` to ${x.department}`}
              {x.action === 'status' && ` to ${x.to_status}`}
            </p>
            {x.note && <p className="text-sm text-muted">"{x.note}"</p>}
            <p className="text-xs text-soft">{x.user_name ?? 'System'} · {date(x.created_at, true)}</p>
          </motion.li>
        ))}
      </ol>

      <ConfirmationDialog open={confirm === 'escalate'} title="Escalate this alert?" message="Escalation flags the alert as critical for plant management." confirmLabel="Escalate" tone="danger" busy={busy} onConfirm={() => act('escalate', { note: noteText }, 'Alert escalated')} onCancel={() => setConfirm(null)} />
      <ConfirmationDialog open={confirm === 'resolve'} title="Resolve this alert?" message="Mark the disruption as resolved. It moves to Reports & History and can be reopened later." confirmLabel="Resolve" busy={busy} onConfirm={() => act('resolve', { note: noteText }, 'Alert resolved')} onCancel={() => setConfirm(null)} />
    </Panel>
  )
}
