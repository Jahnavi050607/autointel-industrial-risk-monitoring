import { Panel } from './app/ui'

/** Glass panel sized for a Recharts chart. */
export default function ChartCard({ title, subtitle, actions, height = 280, children, className = '' }) {
  return (
    <Panel title={title} subtitle={subtitle} actions={actions} className={className}>
      <div style={{ height }} className="w-full">
        {children}
      </div>
    </Panel>
  )
}

export const chartTheme = {
  grid: { stroke: 'var(--border)', strokeDasharray: '3 4', vertical: false },
  axis: { stroke: 'var(--soft)', fontSize: 11, tickLine: false, axisLine: false },
  tooltip: {
    contentStyle: { background: 'var(--surface-strong)', border: '1px solid var(--border)', borderRadius: 14, color: 'var(--text)', fontSize: 12, boxShadow: 'var(--shadow)' },
    labelStyle: { color: 'var(--text)', fontWeight: 700 },
    itemStyle: { color: 'var(--text)' },
    cursor: { fill: 'color-mix(in srgb, var(--c1) 8%, transparent)' },
  },
  legend: { wrapperStyle: { fontSize: 12, color: 'var(--muted)' } },
}
