import { useMemo, useState } from 'react'
import { Activity, Filter, RotateCcw } from 'lucide-react'
import { Bar, BarChart, CartesianGrid, Legend, Line, LineChart, ResponsiveContainer, Scatter, ScatterChart, Tooltip, XAxis, YAxis, ZAxis, ReferenceLine } from 'recharts'
import ChartCard, { chartTheme } from '../../components/ChartCard'
import RiskBadge from '../../components/RiskBadge'
import { Button, DataTable, ErrorState, LoadingSkeleton, Notice, PageHeader, Panel, Select, Input } from '../../components/app/ui'
import { useApi } from '../../hooks/useApi'
import { factoryApi } from '../../services/endpoints'
import { date, num, pct } from '../../utils/format'

const STATUS_LEVEL = { Running: 'low', Idle: 'low', Warning: 'medium', Down: 'high' }
const TABS = ['Production', 'Machines', 'Maintenance', 'Materials', 'Quality', 'Workforce']

export default function MonitoringPage() {
  const filters = useApi(() => factoryApi.filters(), [])
  const [f, setF] = useState({ department: '', line: '', start: '', end: '' })
  const [tab, setTab] = useState('Production')
  const params = useMemo(() => Object.fromEntries(Object.entries(f).filter(([, v]) => v)), [f])
  const { data, loading, error, reload } = useApi(() => factoryApi.overview(params), [params])
  const lines = (filters.data?.lines ?? []).filter((l) => !f.department || l.department === f.department)
  const dateError = f.start && f.end && f.start > f.end ? 'Start date must be before end date.' : null

  const set = (k) => (e) => setF((s) => ({ ...s, [k]: e.target.value, ...(k === 'department' ? { line: '' } : {}) }))

  return (
    <>
      <PageHeader label="Factory monitoring" icon={Activity} title="Live view of the shop floor" description="Production, machines, maintenance, materials, quality and staffing. Filter by department, line and date." />
      <Panel className="mb-5">
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-[1fr_1fr_1fr_1fr_auto] lg:items-end">
          <Select id="f-dept" label="Department" value={f.department} onChange={set('department')}>
            <option value="">All departments</option>
            {filters.data?.departments.map((d) => (
              <option key={d}>{d}</option>
            ))}
          </Select>
          <Select id="f-line" label="Production line" value={f.line} onChange={set('line')}>
            <option value="">All lines</option>
            {lines.map((l) => (
              <option key={l.production_line}>{l.production_line}</option>
            ))}
          </Select>
          <Input id="f-start" type="date" label="From" value={f.start} min={filters.data?.min_date} max={filters.data?.max_date} onChange={set('start')} error={dateError} />
          <Input id="f-end" type="date" label="To" value={f.end} min={filters.data?.min_date} max={filters.data?.max_date} onChange={set('end')} />
          <Button icon={RotateCcw} onClick={() => setF({ department: '', line: '', start: '', end: '' })}>Reset</Button>
        </div>
        <p className="mt-3 flex items-center gap-1.5 text-xs text-soft">
          <Filter size={12} aria-hidden="true" /> Data covers {date(filters.data?.min_date)} to {date(filters.data?.max_date)}. Machine, inventory and workforce data are synthetic.
        </p>
      </Panel>

      <div className="mb-5 flex gap-1 overflow-x-auto rounded-2xl border border-line bg-surface p-1" role="tablist">
        {TABS.map((t) => (
          <button key={t} role="tab" aria-selected={tab === t} type="button" onClick={() => setTab(t)}
            className={`shrink-0 rounded-xl px-4 py-2 text-sm font-semibold transition ${tab === t ? 'bg-surface-strong text-ink shadow-sm ring-1 ring-line' : 'text-muted hover:text-ink'}`}>
            {t}
          </button>
        ))}
      </div>

      {error && <ErrorState message={error} onRetry={reload} />}
      {loading && !data && <LoadingSkeleton rows={5} />}
      {data && !dateError && (
        <div className={loading ? 'opacity-60 transition-opacity' : ''}>
          {tab === 'Production' && <Production data={data} />}
          {tab === 'Machines' && <Machines data={data} />}
          {tab === 'Maintenance' && (
            <Panel title="Maintenance history" subtitle="Most recent first">
              <DataTable rowKey="maintenance_id" rows={data.maintenance} columns={[
                { key: 'maintenance_date', label: 'Date', render: (v) => date(v) },
                { key: 'machine_id', label: 'Machine' },
                { key: 'maintenance_type', label: 'Type' },
                { key: 'downtime_hours', label: 'Downtime (h)', align: 'right' },
                { key: 'maintenance_status', label: 'Status', render: (v) => <RiskBadge level={v === 'Overdue' ? 'high' : v === 'Scheduled' ? 'medium' : 'low'}>{v}</RiskBadge> },
              ]} />
            </Panel>
          )}
          {tab === 'Materials' && <Materials data={data} />}
          {tab === 'Quality' && <Quality data={data} />}
          {tab === 'Workforce' && (
            <Panel title="Workforce availability" subtitle="Required vs available workers, by department and shift">
              <DataTable rows={data.workforce} columns={[
                { key: 'department', label: 'Department' },
                { key: 'shift', label: 'Shift' },
                { key: 'required', label: 'Required', align: 'right', render: num },
                { key: 'available', label: 'Available', align: 'right', render: num },
                { key: 'absent', label: 'Absent', align: 'right', render: num },
                { key: 'availability', label: 'Availability', render: (v) => <RiskBadge level={v < 0.9 ? 'high' : v < 0.95 ? 'medium' : 'low'}>{pct(v, 1, true)}</RiskBadge> },
              ]} />
            </Panel>
          )}
        </div>
      )}
      {dateError && <Notice tone="warning">{dateError}</Notice>}
    </>
  )
}

function Production({ data }) {
  return (
    <div className="grid gap-5 xl:grid-cols-2">
      <ChartCard title="Daily production" subtitle="Planned vs actual vehicles">
        <ResponsiveContainer>
          <LineChart data={data.daily_production} margin={{ left: -10, right: 8 }}>
            <CartesianGrid {...chartTheme.grid} />
            <XAxis dataKey="date" {...chartTheme.axis} tickFormatter={(d) => d.slice(5)} minTickGap={20} />
            <YAxis {...chartTheme.axis} />
            <Tooltip {...chartTheme.tooltip} />
            <Legend {...chartTheme.legend} />
            <Line dataKey="planned" name="Planned" stroke="var(--steel-dark)" strokeDasharray="5 4" dot={false} strokeWidth={2} />
            <Line dataKey="actual" name="Actual" stroke="var(--c2)" dot={false} strokeWidth={2.5} />
          </LineChart>
        </ResponsiveContainer>
      </ChartCard>
      <ChartCard title="Output by shift" subtitle="Planned vs actual">
        <ResponsiveContainer>
          <BarChart data={data.shift_production} margin={{ left: -10, right: 8 }}>
            <CartesianGrid {...chartTheme.grid} />
            <XAxis dataKey="shift" {...chartTheme.axis} />
            <YAxis {...chartTheme.axis} />
            <Tooltip {...chartTheme.tooltip} />
            <Legend {...chartTheme.legend} />
            <Bar dataKey="planned" name="Planned" fill="var(--steel)" radius={[6, 6, 0, 0]} />
            <Bar dataKey="actual" name="Actual" fill="var(--c1)" radius={[6, 6, 0, 0]} />
          </BarChart>
        </ResponsiveContainer>
      </ChartCard>
      <Panel title="Production line performance" subtitle="Lowest achievement first" className="xl:col-span-2">
        <DataTable rowKey="production_line" rows={data.line_performance} columns={[
          { key: 'production_line', label: 'Line' },
          { key: 'department', label: 'Department' },
          { key: 'runs', label: 'Runs', align: 'right' },
          { key: 'planned', label: 'Planned', align: 'right', render: num },
          { key: 'actual', label: 'Actual', align: 'right', render: num },
          { key: 'achievement_rate', label: 'Achievement', render: (v) => <RiskBadge level={v < 0.88 ? 'high' : v < 0.95 ? 'medium' : 'low'}>{pct(v, 1, true)}</RiskBadge> },
        ]} />
      </Panel>
    </div>
  )
}

function Machines({ data }) {
  return (
    <div className="grid gap-5">
      <ChartCard title="Temperature vs vibration" subtitle="Each dot is a machine. Dashed lines are the warning limits (85°C, 6 mm/s)." height={320}>
        <ResponsiveContainer>
          <ScatterChart margin={{ left: -10, right: 16, top: 10 }}>
            <CartesianGrid {...chartTheme.grid} vertical />
            <XAxis type="number" dataKey="temperature" name="Temperature" unit="°C" {...chartTheme.axis} domain={['dataMin - 5', 'dataMax + 5']} />
            <YAxis type="number" dataKey="vibration" name="Vibration" unit=" mm/s" {...chartTheme.axis} />
            <ZAxis range={[60, 60]} />
            <Tooltip {...chartTheme.tooltip} cursor={{ strokeDasharray: '3 3' }} formatter={(v, n) => [v, n]} labelFormatter={() => ''} />
            <ReferenceLine x={85} stroke="var(--risk-high-line)" strokeDasharray="4 4" />
            <ReferenceLine y={6} stroke="var(--risk-med-line)" strokeDasharray="4 4" />
            <Scatter name="Normal" data={data.machines.filter((m) => !m.is_anomaly)} fill="var(--c1)" />
            <Scatter name="Isolation Forest anomaly" data={data.machines.filter((m) => m.is_anomaly)} fill="var(--risk-high-line)" />
            <Legend {...chartTheme.legend} />
          </ScatterChart>
        </ResponsiveContainer>
      </ChartCard>
      <Panel title="Machines" subtitle="Status, sensor readings and maintenance">
        <DataTable rowKey="machine_id" rows={data.machines} columns={[
          { key: 'machine_id', label: 'Machine' },
          { key: 'machine_type', label: 'Type' },
          { key: 'temperature', label: 'Temp °C', align: 'right', render: (v) => <span className={v > 85 ? 'font-bold text-[var(--risk-high-line)]' : ''}>{v}</span> },
          { key: 'vibration', label: 'Vib mm/s', align: 'right', render: (v) => <span className={v > 6 ? 'font-bold text-[var(--risk-med-line)]' : ''}>{v}</span> },
          { key: 'operating_hours', label: 'Hours', align: 'right', render: num },
          { key: 'machine_status', label: 'Status', render: (v) => <RiskBadge level={STATUS_LEVEL[v] ?? 'medium'}>{v}</RiskBadge> },
          { key: 'days_overdue', label: 'Maint. overdue', align: 'right', render: (v) => (v > 0 ? `${v} d` : '—') },
          { key: 'anomaly_score', label: 'Anomaly', align: 'right', render: (v, r) => (v == null ? '—' : <span className={r.is_anomaly ? 'font-bold text-[var(--risk-high-line)]' : ''}>{Math.round(v)}</span>) },
        ]} />
      </Panel>
    </div>
  )
}

function Materials({ data }) {
  return (
    <div className="grid gap-5 xl:grid-cols-2">
      <Panel title="Inventory levels" subtitle="Free stock = available - reserved">
        <DataTable rowKey="inventory_id" rows={data.inventory} columns={[
          { key: 'material_name', label: 'Material' },
          { key: 'free_stock', label: 'Free', align: 'right', render: num },
          { key: 'minimum_stock_level', label: 'Minimum', align: 'right', render: num },
          { key: 'below_minimum', label: 'Status', render: (v) => <RiskBadge level={v ? 'high' : 'low'}>{v ? 'Below minimum' : 'OK'}</RiskBadge> },
        ]} />
      </Panel>
      <Panel title="Supplier delivery status">
        <div className="mb-4 flex flex-wrap gap-2">
          {data.delivery_status.map((s) => (
            <RiskBadge key={s.status} level={s.status === 'Delayed' ? 'high' : s.status === 'Pending' ? 'medium' : 'low'}>{s.status}: {s.count}</RiskBadge>
          ))}
        </div>
        <DataTable rowKey="delivery_id" rows={data.deliveries} pageSize={8} columns={[
          { key: 'material_name', label: 'Material' },
          { key: 'supplier_id', label: 'Supplier' },
          { key: 'expected_delivery_date', label: 'Expected', render: (v) => date(v) },
          { key: 'actual_delivery_date', label: 'Received', render: (v) => (v ? date(v) : 'Not yet') },
          { key: 'supplier_status', label: 'Status', render: (v) => <RiskBadge level={v === 'Delayed' ? 'high' : v === 'Pending' ? 'medium' : 'low'}>{v}</RiskBadge> },
        ]} />
      </Panel>
    </div>
  )
}

function Quality({ data }) {
  return (
    <div className="grid gap-5 xl:grid-cols-2">
      <ChartCard title="Defect rate by line" subtitle="Threshold 3%">
        <ResponsiveContainer>
          <BarChart data={data.quality_by_line.slice(0, 12).map((q) => ({ ...q, rate: +(q.defect_rate * 100).toFixed(2) }))} margin={{ left: -10, right: 8 }}>
            <CartesianGrid {...chartTheme.grid} />
            <XAxis dataKey="production_line" {...chartTheme.axis} />
            <YAxis {...chartTheme.axis} unit="%" />
            <Tooltip {...chartTheme.tooltip} formatter={(v) => `${v}%`} />
            <ReferenceLine y={3} stroke="var(--risk-high-line)" strokeDasharray="4 4" />
            <Bar dataKey="rate" name="Defect rate" fill="var(--c3)" radius={[6, 6, 0, 0]} />
          </BarChart>
        </ResponsiveContainer>
      </ChartCard>
      <ChartCard title="Defects by type">
        <ResponsiveContainer>
          <BarChart data={data.defect_types} layout="vertical" margin={{ left: 40, right: 16 }}>
            <CartesianGrid {...chartTheme.grid} horizontal={false} vertical />
            <XAxis type="number" {...chartTheme.axis} />
            <YAxis type="category" dataKey="defect_type" {...chartTheme.axis} width={120} />
            <Tooltip {...chartTheme.tooltip} />
            <Bar dataKey="defective_units" name="Defective units" fill="var(--c2)" radius={[0, 6, 6, 0]} barSize={18} />
          </BarChart>
        </ResponsiveContainer>
      </ChartCard>
      <Panel title="Quality inspection results" className="xl:col-span-2">
        <DataTable rowKey="production_line" rows={data.quality_by_line} columns={[
          { key: 'production_line', label: 'Line' },
          { key: 'inspected', label: 'Inspected', align: 'right', render: num },
          { key: 'defective', label: 'Defective', align: 'right', render: num },
          { key: 'defect_rate', label: 'Defect rate', render: (v) => <RiskBadge level={v > 0.05 ? 'high' : v > 0.03 ? 'medium' : 'low'}>{pct(v, 2, true)}</RiskBadge> },
        ]} />
      </Panel>
    </div>
  )
}
