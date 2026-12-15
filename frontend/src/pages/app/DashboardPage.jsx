import { motion } from 'framer-motion'
import { Activity, AlertTriangle, Cpu, Factory, Gauge, IndianRupee, LayoutDashboard, PackageX, RefreshCw, ShieldAlert } from 'lucide-react'
import { useNavigate } from 'react-router-dom'
import { Area, AreaChart, Bar, BarChart, CartesianGrid, Cell, Legend, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import StatCard from '../../components/StatCard'
import ChartCard, { chartTheme } from '../../components/ChartCard'
import AlertCard from '../../components/AlertCard'
import { Button, EmptyState, ErrorState, Notice, PageHeader, Panel, StatSkeletons } from '../../components/app/ui'
import { useApi } from '../../hooks/useApi'
import { dashboardApi } from '../../services/endpoints'
import { stagger } from '../../animations/variants'
import { date, money, num, pct } from '../../utils/format'

const HEALTH_COLORS = { Running: 'var(--risk-low-line)', Idle: 'var(--steel-dark)', Warning: 'var(--risk-med-line)', Down: 'var(--risk-high-line)' }

export default function DashboardPage() {
  const { data, loading, error, reload } = useApi(() => dashboardApi.get(), [])
  const navigate = useNavigate()
  const k = data?.kpis
  const synthetic = data && Object.values(data.data_sources).some((s) => s.synthetic)

  return (
    <>
      <PageHeader
        label="Dashboard"
        icon={LayoutDashboard}
        title="Factory overview"
        description={data ? `Data up to ${date(data.reference_date)}. Every figure below is calculated by the backend from the CSV files.` : 'Live figures from your factory data.'}
        actions={<Button icon={RefreshCw} onClick={reload} disabled={loading}>Refresh</Button>}
      />
      {error && <ErrorState message={error} onRetry={reload} />}
      {!error && synthetic && (
        <Notice>
          Production figures come from your uploaded production log. Machine, maintenance, supplier, inventory, quality, workforce and order data are <b>synthetic</b> until you upload real files on the Data Management page.
        </Notice>
      )}
      {loading && !data && <StatSkeletons count={8} />}
      {data && (
        <>
          <motion.div initial="hidden" animate="show" variants={stagger(0.05)} className="grid grid-cols-2 gap-4 lg:grid-cols-4">
            <StatCard icon={Factory} label="Total production" value={num(k.total_production)} hint={k.production_period} kind="measured" />
            <StatCard icon={Gauge} label="Production efficiency" value={pct(k.efficiency)} hint={`Last 7 days: ${pct(k.last_7_days_efficiency)}`} tone={k.efficiency >= 95 ? 'low' : k.efficiency >= 85 ? 'medium' : 'high'} kind="measured" />
            <StatCard icon={Cpu} label="Active machines" value={`${num(k.active_machines)} / ${num(k.total_machines)}`} hint="Status Running" kind="measured" />
            <StatCard icon={Activity} label="Machines at risk" value={num(k.machines_at_risk)} tone={k.machines_at_risk ? 'medium' : 'low'} hint="Medium or high machine risk" />
            <StatCard icon={ShieldAlert} label="High-risk alerts" value={num(k.high_risk_alerts)} tone={k.high_risk_alerts ? 'high' : 'low'} hint="Across all 5 categories" />
            <StatCard icon={PackageX} label="Orders at risk" value={num(k.orders_at_risk)} tone={k.orders_at_risk ? 'medium' : 'low'} hint="Open orders flagged" />
            <StatCard icon={IndianRupee} label="Estimated financial impact" value={money(data.financial_impact.value, data.currency)} hint="From the Business Impact assumptions" kind="estimate" />
            <StatCard icon={Factory} label="Last 7 days output" value={num(k.last_7_days_production)} hint="Vehicles built" kind="measured" />
          </motion.div>

          <div className="mt-5 grid gap-5 xl:grid-cols-3">
            <ChartCard title="Production trend" subtitle="Planned vs actual vehicles, last 30 days" className="xl:col-span-2">
              <ResponsiveContainer>
                <AreaChart data={data.production_trend} margin={{ left: -10, right: 8, top: 8 }}>
                  <defs>
                    <linearGradient id="gActual" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="0" stopColor="var(--c2)" stopOpacity={0.35} />
                      <stop offset="1" stopColor="var(--c2)" stopOpacity={0} />
                    </linearGradient>
                  </defs>
                  <CartesianGrid {...chartTheme.grid} />
                  <XAxis dataKey="date" {...chartTheme.axis} minTickGap={20} />
                  <YAxis {...chartTheme.axis} />
                  <Tooltip {...chartTheme.tooltip} />
                  <Legend {...chartTheme.legend} />
                  <Area type="monotone" dataKey="planned" name="Planned" stroke="var(--steel-dark)" strokeDasharray="5 4" fill="none" strokeWidth={2} />
                  <Area type="monotone" dataKey="actual" name="Actual" stroke="var(--c2)" fill="url(#gActual)" strokeWidth={2.5} />
                </AreaChart>
              </ResponsiveContainer>
            </ChartCard>
            <ChartCard title="Machine health" subtitle="Machines by current status">
              {data.machine_health.length ? (
                <ResponsiveContainer>
                  <BarChart data={data.machine_health} layout="vertical" margin={{ left: 10, right: 16 }}>
                    <CartesianGrid {...chartTheme.grid} horizontal={false} vertical />
                    <XAxis type="number" {...chartTheme.axis} allowDecimals={false} />
                    <YAxis type="category" dataKey="status" {...chartTheme.axis} width={70} />
                    <Tooltip {...chartTheme.tooltip} />
                    <Bar dataKey="count" name="Machines" radius={[0, 8, 8, 0]} barSize={22}>
                      {data.machine_health.map((h) => (
                        <Cell key={h.status} fill={HEALTH_COLORS[h.status] ?? 'var(--c1)'} />
                      ))}
                    </Bar>
                  </BarChart>
                </ResponsiveContainer>
              ) : (
                <EmptyState title="No machine data" message="Upload Machine_Status.csv on the Data Management page." />
              )}
            </ChartCard>
          </div>

          <div className="mt-5 grid gap-5 xl:grid-cols-3">
            <ChartCard title="Risks by category" subtitle="Detected risks by severity">
              <ResponsiveContainer>
                <BarChart data={data.risk_by_category.map((r) => ({ ...r, short: r.category.split(' ')[0] }))} margin={{ left: -20, right: 8 }}>
                  <CartesianGrid {...chartTheme.grid} />
                  <XAxis dataKey="short" {...chartTheme.axis} />
                  <YAxis {...chartTheme.axis} allowDecimals={false} />
                  <Tooltip {...chartTheme.tooltip} labelFormatter={(_, p) => p?.[0]?.payload?.category} />
                  <Legend {...chartTheme.legend} />
                  <Bar dataKey="high" name="High" stackId="a" fill="var(--risk-high-line)" />
                  <Bar dataKey="medium" name="Medium" stackId="a" fill="var(--risk-med-line)" />
                  <Bar dataKey="low" name="Low" stackId="a" fill="var(--risk-low-line)" radius={[6, 6, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </ChartCard>
            <ChartCard title="Department efficiency" subtitle="Actual as % of planned, whole period">
              <ResponsiveContainer>
                <BarChart data={data.department_efficiency} margin={{ left: -20, right: 8 }}>
                  <CartesianGrid {...chartTheme.grid} />
                  <XAxis dataKey="department" {...chartTheme.axis} tickFormatter={(d) => d.split(' ')[0]} />
                  <YAxis {...chartTheme.axis} domain={[80, 100]} />
                  <Tooltip {...chartTheme.tooltip} formatter={(v) => `${v}%`} />
                  <Bar dataKey="efficiency" name="Efficiency" fill="var(--c1)" radius={[8, 8, 0, 0]} barSize={28} />
                </BarChart>
              </ResponsiveContainer>
            </ChartCard>
            <Panel title="Recent alerts" subtitle="Highest open risks" actions={<Button size="sm" onClick={() => navigate('/app/actions')}>Open Action Center</Button>}>
              {data.recent_alerts.length ? (
                <div className="flex flex-col gap-2">
                  {data.recent_alerts.slice(0, 4).map((a) => (
                    <AlertCard key={a.id} alert={a} onClick={() => navigate(`/app/actions?alert=${a.id}`)} />
                  ))}
                </div>
              ) : (
                <EmptyState icon={AlertTriangle} title="No open alerts" message="Nothing needs attention right now." />
              )}
            </Panel>
          </div>
        </>
      )}
    </>
  )
}
