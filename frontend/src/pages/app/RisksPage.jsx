import { useState } from 'react'
import { motion } from 'framer-motion'
import { Bot, BrainCircuit, Radar, RefreshCw } from 'lucide-react'
import { useNavigate } from 'react-router-dom'
import RiskBadge from '../../components/RiskBadge'
import RiskScoreRing from '../../components/RiskScoreRing'
import { Button, EmptyState, ErrorState, KindBadge, LoadingSkeleton, Modal, Notice, PageHeader, Panel, Select, SyntheticBadge } from '../../components/app/ui'
import { useApi } from '../../hooks/useApi'
import { riskApi } from '../../services/endpoints'
import { fadeUp, stagger } from '../../animations/variants'
import { date, money, num, titleCase } from '../../utils/format'

const METHOD_LABEL = { rules: 'Rule-based', isolation_forest: 'Isolation Forest', random_forest: 'Random Forest', xgboost: 'XGBoost' }
const VERDICT = { useful: ['low', 'Useful'], weak: ['medium', 'Weak signal'], no_better_than_baseline: ['high', 'Not better than baseline'], insufficient_data: ['medium', 'Too little data'] }

const IMPACT_LABEL = { units_affected: 'Units potentially affected', downtime_hours: 'Estimated downtime', orders_at_risk: 'Orders at risk', delivery_delay_days: 'Delivery delay', capacity_affected_pct: 'Capacity affected', financial_impact: 'Financial impact' }

const methodText = (m) => m.split(' + ').map((x) => METHOD_LABEL[x] ?? x).join(' + ')

export default function RisksPage() {
  const [category, setCategory] = useState('')
  const [severity, setSeverity] = useState('')
  const [selected, setSelected] = useState(null)
  const { data, loading, error, reload } = useApi(() => riskApi.list({ category: category || undefined, severity: severity || undefined }), [category, severity])

  return (
    <>
      <PageHeader label="AI risk detection" icon={Radar} title="Detected disruption risks" description="Rules and machine learning check every dataset for early signs of the five disruption types. Each risk says why it was flagged." actions={<Button icon={RefreshCw} onClick={reload}>Refresh</Button>} />
      {error && <ErrorState message={error} onRetry={reload} />}
      {data && (
        <>
          <div className="mb-5 grid grid-cols-2 gap-3 md:grid-cols-3 xl:grid-cols-5">
            {Object.entries(data.counts).map(([key, c]) => (
              <button key={key} type="button" onClick={() => setCategory(category === key ? '' : key)} aria-pressed={category === key}
                className={`glass rounded-3xl p-4 text-left transition ${category === key ? 'ring-2 ring-[var(--c2)]' : 'hover:-translate-y-0.5'}`}>
                <p className="text-xs font-bold text-muted">{c.label}</p>
                <p className="mt-1 text-2xl font-extrabold text-ink">{c.high + c.medium + c.low}</p>
                <div className="mt-2 flex gap-1.5 text-[10px] font-bold">
                  <span className="risk-high rounded-full px-1.5">{c.high} high</span>
                  <span className="risk-medium rounded-full px-1.5">{c.medium} med</span>
                </div>
              </button>
            ))}
          </div>
          <div className="grid gap-5 xl:grid-cols-[1fr_360px]">
            <Panel title={`${data.risks.length} risks`} subtitle={`Detected on data up to ${date(data.reference_date)}`}
              actions={
                <div className="flex gap-2">
                  <Select id="sev" aria-label="Severity" value={severity} onChange={(e) => setSeverity(e.target.value)}>
                    <option value="">All severities</option>
                    <option value="high">High</option>
                    <option value="medium">Medium</option>
                    <option value="low">Low</option>
                  </Select>
                </div>
              }>
              {loading ? <LoadingSkeleton rows={4} /> : data.risks.length === 0 ? (
                <EmptyState title="No risks match these filters" message="Try another category or severity." />
              ) : (
                <motion.ul initial="hidden" animate="show" variants={stagger(0.03)} className="flex flex-col gap-3">
                  {data.risks.map((r) => (
                    <motion.li variants={fadeUp} key={r.key}>
                      <button type="button" onClick={() => setSelected(r.key)} className="flex w-full items-start gap-4 rounded-2xl border border-line bg-surface p-4 text-left transition hover:bg-surface-strong">
                        <div className="hidden sm:block">
                          <RiskScoreRing score={Math.round(r.score)} size={76} label="Score" />
                        </div>
                        <div className="min-w-0 flex-1">
                          <div className="flex flex-wrap items-center gap-2">
                            <RiskBadge level={r.severity}>{titleCase(r.severity)} <span className="sm:hidden">· {Math.round(r.score)}</span></RiskBadge>
                            <span className="text-xs font-semibold text-soft">{r.category_label}</span>
                            {r.synthetic_data && <SyntheticBadge />}
                          </div>
                          <p className="mt-1.5 font-bold text-ink">{r.title}</p>
                          <p className="mt-1 line-clamp-2 text-sm text-muted">{r.reason}</p>
                          <p className="mt-2 text-xs text-soft">
                            {methodText(r.method)} · {r.department ?? 'Plant-wide'} · {r.confidence != null ? `Confidence ${Math.round(r.confidence * 100)}%` : 'Rule match'}
                          </p>
                        </div>
                      </button>
                    </motion.li>
                  ))}
                </motion.ul>
              )}
            </Panel>
            <ModelsPanel models={data.models} />
          </div>
        </>
      )}
      {loading && !data && <LoadingSkeleton rows={6} />}
      <RiskDetail riskKey={selected} onClose={() => setSelected(null)} />
    </>
  )
}

function ModelsPanel({ models }) {
  return (
    <Panel title="Model transparency" subtitle="How each model performed on held-out data">
      <div className="flex flex-col gap-3">
        {Object.values(models).map((m) => {
          const v = m.metrics ? VERDICT[m.metrics.verdict] : null
          return (
            <div key={m.model} className="rounded-2xl border border-line bg-surface p-4">
              <div className="flex items-center justify-between gap-2">
                <p className="flex items-center gap-2 font-bold text-ink">
                  <BrainCircuit size={16} className="text-[var(--label)]" aria-hidden="true" />
                  {m.model}
                </p>
                {v ? <RiskBadge level={v[0]}>{v[1]}</RiskBadge> : <span className="text-xs font-semibold text-soft">{m.status === 'trained' ? 'Unsupervised' : 'Skipped'}</span>}
              </div>
              {m.target && <p className="mt-2 text-xs text-muted">Target: {m.target}</p>}
              {m.metrics && (
                <dl className="mt-2 grid grid-cols-2 gap-x-3 gap-y-1 text-xs">
                  <dt className="text-soft">Accuracy</dt><dd className="text-right font-semibold text-ink">{m.metrics.accuracy} (baseline {m.metrics.baseline_accuracy})</dd>
                  <dt className="text-soft">Macro F1</dt><dd className="text-right font-semibold text-ink">{m.metrics.macro_f1} (baseline {m.metrics.baseline_macro_f1})</dd>
                  {m.metrics.roc_auc != null && (<><dt className="text-soft">ROC AUC</dt><dd className="text-right font-semibold text-ink">{m.metrics.roc_auc}</dd></>)}
                  <dt className="text-soft">Evaluated on</dt><dd className="text-right font-semibold text-ink">{m.metrics.test_size} rows · {m.split}</dd>
                </dl>
              )}
              {m.flagged != null && <p className="mt-2 text-xs text-muted">{m.flagged} of {m.machines} machines flagged as unusual.</p>}
              <p className="mt-2 text-xs text-soft">{m.verdict_text || m.note || m.reason}</p>
              {m.synthetic_labels && <p className="mt-1 text-xs font-semibold text-[var(--label)]">Trained on synthetic order labels.</p>}
            </div>
          )
        })}
        <p className="text-xs text-soft">Alerts use an ML model only when it beats its baseline. Otherwise the rules decide, and the model output is shown for information.</p>
      </div>
    </Panel>
  )
}

function RiskDetail({ riskKey, onClose }) {
  const navigate = useNavigate()
  const { data, loading, error } = useApi(() => (riskKey ? riskApi.detail(riskKey) : Promise.resolve(null)), [riskKey])
  return (
    <Modal open={Boolean(riskKey)} onClose={onClose} title="Risk details" wide>
      {loading && <LoadingSkeleton rows={3} />}
      {error && <Notice tone="error">{error}</Notice>}
      {data && !loading && (
        <div className="grid gap-6 md:grid-cols-[200px_1fr]">
          <div className="flex flex-col items-center gap-3">
            <RiskScoreRing score={Math.round(data.score)} confidence={data.confidence != null ? Math.round(data.confidence * 100) : undefined} size={170} />
            <RiskBadge level={data.severity} />
            {data.synthetic_data && <SyntheticBadge />}
          </div>
          <div>
            <p className="text-xs font-bold tracking-wider text-soft uppercase">{data.category_label}</p>
            <h3 className="mt-1 text-xl font-extrabold text-ink">{data.title}</h3>
            <p className="mt-3 text-sm text-muted"><b className="text-ink">Why it was flagged: </b>{data.reason}</p>
            <dl className="mt-4 grid grid-cols-2 gap-3 text-sm sm:grid-cols-3">
              {[
                ['Detection method', methodText(data.method)],
                ['Department', data.department ?? '—'],
                ['Responsible team', data.responsible_department],
                ['Affected', data.affected.filter(Boolean).join(', ')],
                ['Detected', date(data.detected_at)],
                ['Confidence', data.confidence != null ? `${Math.round(data.confidence * 100)}% (model probability)` : 'Rule match (no probability)'],
              ].map(([k, v]) => (
                <div key={k} className="rounded-2xl border border-line bg-surface p-3">
                  <dt className="text-[11px] font-bold text-soft uppercase">{k}</dt>
                  <dd className="mt-0.5 font-semibold break-words text-ink">{v}</dd>
                </div>
              ))}
            </dl>
            <h4 className="mt-5 text-sm font-bold text-ink">Estimated impact</h4>
            <div className="mt-2 grid grid-cols-1 gap-2 sm:grid-cols-2">
              {Object.entries(data.impact).filter(([, v]) => v && v.value != null).map(([k, v]) => (
                <div key={k} className="flex items-start justify-between gap-2 rounded-2xl border border-line bg-surface p-3">
                  <div>
                    <p className="text-xs text-soft">{IMPACT_LABEL[k] ?? titleCase(k)}</p>
                    <p className="font-bold text-ink">{v.unit === 'INR' ? money(v.value) : v.unit === '%' ? `${num(v.value, 1)}%` : `${num(v.value, 1)} ${v.unit ?? ''}`}</p>
                    {v.note && <p className="text-[11px] text-soft">{v.note}</p>}
                  </div>
                  <KindBadge kind={v.kind} />
                </div>
              ))}
            </div>
            <div className="mt-6 flex flex-wrap gap-2">
              <Button variant="primary" icon={Bot} onClick={() => navigate(`/app/assistant?risk=${encodeURIComponent(data.key)}`)}>Get AI recommendation</Button>
              <Button onClick={() => navigate('/app/actions')}>Go to Action Center</Button>
            </div>
          </div>
        </div>
      )}
    </Modal>
  )
}
