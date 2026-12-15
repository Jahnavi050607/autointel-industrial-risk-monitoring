import { useState } from 'react'
import { Download, FileBarChart, FileText } from 'lucide-react'
import { Bar, BarChart, CartesianGrid, Legend, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import ChartCard, { chartTheme } from '../../components/ChartCard'
import RiskBadge from '../../components/RiskBadge'
import { Button, DataTable, ErrorState, LoadingSkeleton, Notice, PageHeader, Panel } from '../../components/app/ui'
import { useApi } from '../../hooks/useApi'
import { useToast } from '../../context/ToastContext'
import { errorMessage } from '../../services/api'
import { reportApi } from '../../services/endpoints'
import { date, num, pct } from '../../utils/format'

function CsvButton({ name, label = 'CSV' }) {
  const toast = useToast()
  const [busy, setBusy] = useState(false)
  return (
    <Button size="sm" icon={Download} disabled={busy} onClick={async () => {
      setBusy(true)
      try { await reportApi.csv(name) } catch (e) { toast.error('Download failed', errorMessage(e)) } finally { setBusy(false) }
    }}>{busy ? '...' : label}</Button>
  )
}

export default function ReportsPage() {
  const toast = useToast()
  const { data, loading, error, reload } = useApi(() => reportApi.summary(), [])
  const [pdfBusy, setPdfBusy] = useState(false)
  const pdf = async () => {
    setPdfBusy(true)
    try { await reportApi.pdf(); toast.success('PDF report downloaded') } catch (e) { toast.error('Download failed', errorMessage(e)) } finally { setPdfBusy(false) }
  }
  return (
    <>
      <PageHeader label="Reports & history" icon={FileBarChart} title="Disruption history and performance" description="Trends from the factory data and the full alert history. Download any table as CSV, or everything as a PDF."
        actions={<Button variant="primary" icon={FileText} onClick={pdf} disabled={pdfBusy}>{pdfBusy ? 'Preparing PDF...' : 'Download PDF report'}</Button>} />
      {error && <ErrorState message={error} onRetry={reload} />}
      {loading && !data && <LoadingSkeleton rows={6} />}
      {data && (
        <>
          {data.note && <Notice>{data.note}</Notice>}
          <div className="grid gap-5 xl:grid-cols-2">
            <ChartCard title="Weekly production performance" subtitle="Achievement rate" actions={<CsvButton name="production" />}>
              <ResponsiveContainer>
                <LineChart data={data.production.map((r) => ({ ...r, week: r.week.slice(5), rate: +(r.achievement_rate * 100).toFixed(1) }))} margin={{ left: -10, right: 8 }}>
                  <CartesianGrid {...chartTheme.grid} />
                  <XAxis dataKey="week" {...chartTheme.axis} />
                  <YAxis {...chartTheme.axis} domain={[80, 100]} unit="%" />
                  <Tooltip {...chartTheme.tooltip} />
                  <Line dataKey="rate" name="Achievement %" stroke="var(--c2)" strokeWidth={2.5} dot={{ r: 3 }} />
                </LineChart>
              </ResponsiveContainer>
            </ChartCard>
            <ChartCard title="Daily risk signals" subtitle="Shortfall runs, defect rate and absence rate" actions={<CsvButton name="trends" />}>
              <ResponsiveContainer>
                <LineChart data={data.trends.map((r) => ({ ...r, date: r.date.slice(5), defect: r.defect_rate != null ? +(r.defect_rate * 100).toFixed(2) : null, absence: r.absence_rate != null ? +(r.absence_rate * 100).toFixed(2) : null }))} margin={{ left: -10, right: 8 }}>
                  <CartesianGrid {...chartTheme.grid} />
                  <XAxis dataKey="date" {...chartTheme.axis} minTickGap={24} />
                  <YAxis {...chartTheme.axis} />
                  <Tooltip {...chartTheme.tooltip} />
                  <Legend {...chartTheme.legend} />
                  <Line dataKey="shortfall_runs" name="Runs < 85% of plan" stroke="var(--risk-high-line)" dot={false} strokeWidth={2} />
                  <Line dataKey="defect" name="Defect rate %" stroke="var(--c3)" dot={false} strokeWidth={2} />
                  <Line dataKey="absence" name="Absence rate %" stroke="var(--risk-med-line)" dot={false} strokeWidth={2} />
                </LineChart>
              </ResponsiveContainer>
            </ChartCard>
            <ChartCard title="Machine downtime history" subtitle="Completed maintenance, by month" actions={<CsvButton name="downtime" />}>
              <ResponsiveContainer>
                <BarChart data={data.downtime.map((r) => ({ ...r, month: r.month.slice(0, 7) }))} margin={{ left: -10, right: 8 }}>
                  <CartesianGrid {...chartTheme.grid} />
                  <XAxis dataKey="month" {...chartTheme.axis} />
                  <YAxis {...chartTheme.axis} />
                  <Tooltip {...chartTheme.tooltip} />
                  <Bar dataKey="downtime_hours" name="Downtime hours" fill="var(--c1)" radius={[8, 8, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </ChartCard>
            <Panel title="Department performance" actions={<CsvButton name="departments" />}>
              <DataTable rowKey="department" rows={data.departments} dense columns={[
                { key: 'department', label: 'Department' },
                { key: 'actual', label: 'Built', align: 'right', render: num },
                { key: 'achievement_rate', label: 'Achievement', align: 'right', render: (v) => pct(v, 1, true) },
                { key: 'defect_rate', label: 'Defect rate', align: 'right', render: (v) => pct(v, 2, true) },
              ]} />
              <h3 className="mt-5 mb-2 text-sm font-bold text-ink">Alert handling by department</h3>
              <DataTable rowKey="department" rows={data.alert_department_performance} dense pageSize={6} columns={[
                { key: 'department', label: 'Department' },
                { key: 'total', label: 'Alerts', align: 'right' },
                { key: 'resolved', label: 'Resolved', align: 'right' },
                { key: 'open', label: 'Open', align: 'right' },
              ]} />
            </Panel>
          </div>
          <Panel className="mt-5" title={`Historical disruptions (${num(data.disruption_count)})`} subtitle="Runs below 85% of plan or logged with a machine or material problem" actions={<CsvButton name="disruptions" />}>
            <DataTable rowKey="production_id" rows={data.disruptions} columns={[
              { key: 'date', label: 'Date', render: (v) => date(v) },
              { key: 'production_line', label: 'Line' },
              { key: 'shift', label: 'Shift' },
              { key: 'planned_units', label: 'Planned', align: 'right' },
              { key: 'actual_units', label: 'Actual', align: 'right' },
              { key: 'achievement_rate', label: 'Achievement', render: (v) => <RiskBadge level={v < 0.85 ? 'high' : v < 0.95 ? 'medium' : 'low'}>{pct(v, 1, true)}</RiskBadge> },
              { key: 'remarks', label: 'Remarks' },
            ]} />
          </Panel>
          <Panel className="mt-5" title={`Resolved alerts (${data.resolved_alerts.length})`} actions={<div className="flex gap-2"><CsvButton name="resolved_alerts" /><CsvButton name="alerts" label="All alerts CSV" /></div>}>
            <DataTable rowKey="id" rows={data.resolved_alerts} empty="No alerts resolved yet. Resolve alerts in the Action Center." columns={[
              { key: 'title', label: 'Alert' },
              { key: 'severity', label: 'Severity', render: (v) => <RiskBadge level={v} /> },
              { key: 'assigned_department', label: 'Handled by', render: (v, r) => v ?? r.department },
              { key: 'created_at', label: 'Raised', render: (v) => date(v) },
              { key: 'resolved_at', label: 'Resolved', render: (v) => date(v) },
            ]} />
          </Panel>
        </>
      )}
    </>
  )
}
