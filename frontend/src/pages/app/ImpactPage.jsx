import { useState } from 'react'
import { motion } from 'framer-motion'
import { Clock, Factory, IndianRupee, Info, PackageX, Save, Truck, Gauge } from 'lucide-react'
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import StatCard from '../../components/StatCard'
import ChartCard, { chartTheme } from '../../components/ChartCard'
import RiskBadge from '../../components/RiskBadge'
import { Button, DataTable, ErrorState, Input, KindBadge, Notice, PageHeader, Panel, StatSkeletons } from '../../components/app/ui'
import { useApi } from '../../hooks/useApi'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { errorMessage } from '../../services/api'
import { riskApi } from '../../services/endpoints'
import { stagger } from '../../animations/variants'
import { money, num, pct } from '../../utils/format'

export default function ImpactPage() {
  const { data, loading, error, reload } = useApi(() => riskApi.impact(), [])
  const t = data?.totals
  const cur = data?.assumptions.currency
  return (
    <>
      <PageHeader label="Business impact" icon={IndianRupee} title="What the current risks could cost" description="Calculated by the backend for medium and high risks. Each figure is marked as measured (from the data), estimate (data + assumptions) or assumption (a setting you control)." />
      {error && <ErrorState message={error} onRetry={reload} />}
      {loading && !data && <StatSkeletons count={6} />}
      {data && (
        <>
          <Notice icon={Info}>
            <span className="inline-flex flex-wrap items-center gap-1.5">Legend: <KindBadge kind="measured" /> read directly from the data, <KindBadge kind="estimate" /> calculated with assumptions, <KindBadge kind="assumption" /> a setting below. Totals can double count where risks overlap.</span>
          </Notice>
          <motion.div initial="hidden" animate="show" variants={stagger(0.05)} className="grid grid-cols-2 gap-4 lg:grid-cols-3">
            <StatCard icon={Factory} label="Units potentially affected" value={num(t.units_affected.value)} kind={t.units_affected.kind} hint={t.units_affected.note} />
            <StatCard icon={Clock} label="Estimated downtime" value={`${num(t.downtime_hours.value, 1)} h`} kind={t.downtime_hours.kind} hint={t.downtime_hours.note} />
            <StatCard icon={PackageX} label="Orders at risk" value={num(t.orders_at_risk.value)} kind={t.orders_at_risk.kind} hint={t.orders_at_risk.note} tone="medium" />
            <StatCard icon={Truck} label="Average delivery delay" value={`${num(t.avg_delivery_delay_days.value, 1)} days`} kind={t.avg_delivery_delay_days.kind} />
            <StatCard icon={Gauge} label="Production capacity affected" value={pct(t.capacity_affected_pct.value)} kind={t.capacity_affected_pct.kind} hint={t.capacity_affected_pct.note} />
            <StatCard icon={IndianRupee} label="Estimated financial impact" value={money(t.financial_impact.value, cur)} kind={t.financial_impact.kind} hint={t.financial_impact.note} tone="high" />
          </motion.div>
          <div className="mt-5 grid gap-5 xl:grid-cols-[1fr_380px]">
            <ChartCard title="Financial impact by category" subtitle="Estimate, in lakh rupees">
              <ResponsiveContainer>
                <BarChart data={data.by_category.map((c) => ({ ...c, lakh: +(c.financial_impact / 1e5).toFixed(1), short: c.category.split(' ')[0] }))} margin={{ left: -6, right: 8 }}>
                  <CartesianGrid {...chartTheme.grid} />
                  <XAxis dataKey="short" {...chartTheme.axis} />
                  <YAxis {...chartTheme.axis} />
                  <Tooltip {...chartTheme.tooltip} formatter={(v) => [`₹${v} L`, 'Impact']} labelFormatter={(_, p) => p?.[0]?.payload?.category} />
                  <Bar dataKey="lakh" fill="var(--c3)" radius={[8, 8, 0, 0]} barSize={36} />
                </BarChart>
              </ResponsiveContainer>
            </ChartCard>
            <AssumptionsForm data={data} onSaved={reload} />
          </div>
          <Panel title="Impact per risk" className="mt-5">
            <DataTable rowKey="key" rows={data.risks.map((r) => ({ ...r, fin: r.impact.financial_impact?.value, units: r.impact.units_affected?.value, down: r.impact.downtime_hours?.value, delay: r.impact.delivery_delay_days?.value }))} columns={[
              { key: 'title', label: 'Risk' },
              { key: 'severity', label: 'Severity', render: (v) => <RiskBadge level={v} /> },
              { key: 'units', label: 'Units', align: 'right', render: (v) => num(v) },
              { key: 'down', label: 'Downtime h', align: 'right', render: (v) => num(v, 1) },
              { key: 'delay', label: 'Delay days', align: 'right', render: (v) => num(v, 1) },
              { key: 'fin', label: 'Impact', align: 'right', render: (v) => money(v, cur) },
            ]} />
          </Panel>
        </>
      )}
    </>
  )
}

function AssumptionsForm({ data, onSaved }) {
  const { can } = useAuth()
  const toast = useToast()
  const [values, setValues] = useState(data.assumptions)
  const [busy, setBusy] = useState(false)
  const editable = can('manager')
  const keys = Object.keys(data.assumption_labels)
  const invalid = keys.some((k) => values[k] === '' || Number(values[k]) < 0 || Number.isNaN(Number(values[k])))

  const save = async (e) => {
    e.preventDefault()
    if (invalid) return
    setBusy(true)
    try {
      await riskApi.saveAssumptions(Object.fromEntries(keys.map((k) => [k, Number(values[k])])))
      toast.success('Assumptions saved', 'Impact figures were recalculated.')
      onSaved()
    } catch (err) {
      toast.error('Could not save', errorMessage(err))
    } finally {
      setBusy(false)
    }
  }
  return (
    <Panel title="Assumptions" subtitle={editable ? 'Adjust to match your plant. Values in INR.' : 'Managers and admins can edit these.'}>
      <form onSubmit={save} className="flex flex-col gap-3">
        {keys.map((k) => (
          <Input key={k} id={`as-${k}`} type="number" min="0" step="any" label={data.assumption_labels[k]} value={values[k]} disabled={!editable}
            onChange={(e) => setValues({ ...values, [k]: e.target.value })} error={values[k] === '' || Number(values[k]) < 0 ? 'Enter 0 or more' : null} />
        ))}
        {editable && <Button type="submit" variant="primary" icon={Save} disabled={busy || invalid}>{busy ? 'Saving...' : 'Save and recalculate'}</Button>}
      </form>
    </Panel>
  )
}
